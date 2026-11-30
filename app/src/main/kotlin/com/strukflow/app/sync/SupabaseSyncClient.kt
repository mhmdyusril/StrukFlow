package com.strukflow.app.sync

import com.strukflow.core.database.entity.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class SupabaseSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String
)

class SupabaseUnauthorizedException(message: String) : IllegalStateException(message)

@Serializable
data class RemoteTransactionDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("merchant_name") val merchantName: String,
    val amount: Long,
    val type: String = "EXPENSE",
    val category: String,
    @SerialName("transaction_date") val transactionDate: Long,
    @SerialName("items_json") val itemsJson: String? = null,
    val note: String? = null,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("updated_at") val updatedAt: Long
)

object SyncConflictResolver {
    /**
     * Last-Write-Wins (LWW) based on UTC updatedAt timestamp.
     * Returns true if remote should overwrite local.
     */
    fun shouldAcceptRemote(local: TransactionEntity?, remoteUpdatedAt: Long): Boolean {
        if (local == null) return true
        return remoteUpdatedAt > local.updatedAt
    }
}

@Singleton
class SupabaseSyncClient @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun signIn(
        baseUrl: String,
        anonKey: String,
        email: String,
        password: String
    ): SupabaseSession = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("email", email.trim())
            put("password", password)
        }.toString()

        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/auth/v1/token?grant_type=password")
            .header("apikey", anonKey)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error(extractAuthError(text) ?: "Login gagal (HTTP ${resp.code})")
            }
            parseAuthSession(text, email.trim())
        }
    }

    suspend fun signUp(
        baseUrl: String,
        anonKey: String,
        email: String,
        password: String
    ): SupabaseSession = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("email", email.trim())
            put("password", password)
        }.toString()

        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/auth/v1/signup")
            .header("apikey", anonKey)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error(extractAuthError(text) ?: "Daftar akun gagal (HTTP ${resp.code})")
            }
            parseAuthSession(text, email.trim())
        }
    }

    suspend fun refreshSession(
        baseUrl: String,
        anonKey: String,
        refreshToken: String,
        fallbackEmail: String
    ): SupabaseSession = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("refresh_token", refreshToken)
        }.toString()

        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/auth/v1/token?grant_type=refresh_token")
            .header("apikey", anonKey)
            .header("Content-Type", "application/json")
            .post(body.toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw SupabaseUnauthorizedException("Refresh token gagal (HTTP ${resp.code})")
            }
            parseAuthSession(text, fallbackEmail)
        }
    }

    suspend fun upsertTransactions(
        baseUrl: String,
        anonKey: String,
        accessToken: String,
        items: List<RemoteTransactionDto>
    ) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val payload = json.encodeToString(items)
        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/rest/v1/transactions?on_conflict=id")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(payload.toRequestBody(jsonMedia))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty().take(80)
                if (resp.code == 401) throw SupabaseUnauthorizedException("Upload sync 401: $errBody")
                error("Upload sync gagal (HTTP ${resp.code}): $errBody")
            }
        }
    }

    suspend fun fetchUserTransactions(
        baseUrl: String,
        anonKey: String,
        accessToken: String,
        userId: String
    ): List<RemoteTransactionDto> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/rest/v1/transactions?user_id=eq.$userId&select=*")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                if (resp.code == 401) throw SupabaseUnauthorizedException("Fetch sync 401")
                error("Fetch sync gagal (HTTP ${resp.code})")
            }
            json.decodeFromString<List<RemoteTransactionDto>>(text)
        }
    }

    private fun parseAuthSession(body: String, fallbackEmail: String): SupabaseSession {
        val obj = json.parseToJsonElement(body).jsonObject
        val token = obj["access_token"]?.jsonPrimitive?.contentOrNull
            ?: error("Konfirmasi email diperlukan di inbox sebelum login.")
        val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val userObj = obj["user"]?.jsonObject ?: error("Data user tidak ditemukan.")
        val userId = userObj["id"]?.jsonPrimitive?.contentOrNull ?: error("User ID kosong.")
        val email = userObj["email"]?.jsonPrimitive?.contentOrNull ?: fallbackEmail
        return SupabaseSession(accessToken = token, refreshToken = refresh, userId = userId, email = email)
    }

    private fun extractAuthError(body: String): String? = runCatching {
        val obj = json.parseToJsonElement(body).jsonObject
        obj["error_description"]?.jsonPrimitive?.contentOrNull
            ?: obj["msg"]?.jsonPrimitive?.contentOrNull
            ?: obj["message"]?.jsonPrimitive?.contentOrNull
    }.getOrNull()
}

