package com.strukflow.app.chat

import android.util.Log
import com.strukflow.core.model.Transaction
import com.strukflow.core.model.TransactionType
import com.strukflow.core.ui.util.formatFullDate
import com.strukflow.core.ui.util.formatRupiah
import com.strukflow.core.ui.util.formatYearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.YearMonth
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class ChatRole { USER, ASSISTANT }

data class ChatMessage(
    val id: String,
    val role: ChatRole,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

object FinanceContextBuilder {
    fun buildContextPrompt(
        month: YearMonth,
        monthlyBudget: Long,
        currentTransactions: List<Transaction>,
        previousTransactions: List<Transaction>
    ): String {
        val expenses = currentTransactions.filter { it.type == TransactionType.EXPENSE }
        val incomes = currentTransactions.filter { it.type == TransactionType.INCOME }
        val totalExpense = expenses.sumOf { it.amount }
        val totalIncome = incomes.sumOf { it.amount }
        val prevExpense = previousTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val remaining = (monthlyBudget - totalExpense).coerceAtLeast(0L)

        val categoryLines = expenses
            .groupBy { it.category }
            .map { (cat, list) -> cat.label to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
            .joinToString("\n") { (label, sum) -> "- $label: ${formatRupiah(sum)}" }
            .ifBlank { "- Belum ada pengeluaran" }

        val recentLines = currentTransactions
            .sortedByDescending { it.transactionDate }
            .take(25)
            .joinToString("\n") { tx ->
                val sign = if (tx.type == TransactionType.INCOME) "+" else "-"
                val notePart = tx.note?.let { " (${it.take(30)})" }.orEmpty()
                "- ${formatFullDate(tx.transactionDate)} | ${tx.merchantName} | ${tx.category.label} | $sign${formatRupiah(tx.amount)}$notePart"
            }
            .ifBlank { "- Belum ada transaksi bulan ini" }

        return """
            Kamu adalah asisten keuangan pribadi di dalam aplikasi Android StrukFlow.
            Jawablah dalam bahasa Indonesia yang ramah, ringkas, konkret, berbasis angka nyata di bawah ini, dan tanpa emoji berlebihan.
            Jika pengguna menanyakan angka atau transaksi, hitung langsung dari data berikut:

            RINGKASAN ${formatYearMonth(month).uppercase()}:
            - Total Pengeluaran: ${formatRupiah(totalExpense)}
            - Total Pemasukan: ${formatRupiah(totalIncome)}
            - Batas Budget Bulanan: ${formatRupiah(monthlyBudget)}
            - Sisa Budget: ${formatRupiah(remaining)}
            - Pengeluaran Bulan Lalu: ${formatRupiah(prevExpense)}

            PENGELUARAN PER KATEGORI:
            $categoryLines

            DAFTAR TRANSAKSI TERBARU (maks 25):
            $recentLines
        """.trimIndent()
    }
}

@Singleton
class GeminiFinanceChatClient @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Volatile
    private var cachedModel: String? = null

    suspend fun sendMessage(
        systemContext: String,
        history: List<ChatMessage>,
        apiKey: String
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext "Gemini API Key belum diatur. Tambahkan API key di tab Setelan agar bisa berdiskusi dengan asisten AI."
        }

        val bodyJson = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemContext) })
                })
            })
            put("contents", buildJsonArray {
                history.takeLast(12).forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.role == ChatRole.USER) "user" else "model")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", msg.text) })
                        })
                    })
                }
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.4)
                put("maxOutputTokens", 512)
            })
        }.toString()

        runCatching {
            var model = cachedModel ?: DEFAULT_MODEL
            var result = callModelSafe(model, cleanKey, bodyJson)

            if (result.code in listOf(404, 429, 503, 504)) {
                val candidates = discoverFlashModels(cleanKey).filterNot { it == model }.take(3)
                for (candidate in candidates) {
                    val attempt = callModelSafe(candidate, cleanKey, bodyJson)
                    model = candidate
                    result = attempt
                    if (attempt.isSuccessful) break
                }
            }

            if (!result.isSuccessful) {
                error("Server AI sedang sibuk (HTTP ${result.code}). Coba kirim ulang sebentar lagi.")
            }

            cachedModel = model
            val parts = json.parseToJsonElement(result.body).jsonObject["candidates"]
                ?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")
                ?.jsonObject?.get("parts")
                ?.jsonArray ?: error("Respons AI kosong.")

            parts.mapNotNull { it as? JsonObject }
                .lastOrNull { it["thought"]?.jsonPrimitive?.contentOrNull != "true" && it["text"] != null }
                ?.get("text")?.jsonPrimitive?.contentOrNull
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: error("Asisten belum dapat merespons pertanyaan ini.")
        }.getOrElse { err ->
            Log.e(TAG, "Finance chat failed", err)
            when (err) {
                is UnknownHostException -> "Perangkat sedang offline. Sambungkan internet untuk berdiskusi dengan asisten AI."
                is SocketTimeoutException -> "Koneksi ke asisten AI timeout. Coba kirim ulang ya."
                else -> err.message ?: "Gagal menghubungi asisten AI."
            }
        }
    }

    private data class HttpResult(val code: Int, val isSuccessful: Boolean, val body: String)

    private fun callModelSafe(modelName: String, apiKey: String, bodyJson: String): HttpResult =
        try {
            val cleanModel = modelName.removePrefix("models/")
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                HttpResult(resp.code, resp.isSuccessful, resp.body?.string().orEmpty())
            }
        } catch (e: SocketTimeoutException) {
            HttpResult(504, false, "timeout")
        }

    private fun discoverFlashModels(apiKey: String): List<String> {
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
            .get()
            .build()
        return client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val models = json.parseToJsonElement(resp.body?.string().orEmpty())
                .jsonObject["models"]?.jsonArray ?: return emptyList()
            val eligible = models.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/") ?: return@mapNotNull null
                val methods = obj["supportedGenerationMethods"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                if ("generateContent" in methods && name.startsWith("gemini-") &&
                    !name.contains("image") && !name.contains("tts") && !name.contains("embedding")
                ) name else null
            }
            val flashLite = eligible.filter { it.contains("flash-lite") }
            val flash = eligible.filter { it.contains("flash") && !it.contains("flash-lite") && !it.contains("thinking") }
            (flashLite + flash + eligible).distinct()
        }
    }

    companion object {
        private const val TAG = "GeminiFinanceChat"
        private const val DEFAULT_MODEL = "gemini-flash-lite-latest"
    }
}
