package com.strukflow.app.scanner

import android.util.Log
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.ReceiptLineItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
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
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeminiReceiptParser @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    @Volatile
    private var cachedModelName: String? = null

    suspend fun parseWithFallback(
        rawText: String,
        apiKey: String,
        receiptLocalPath: String?
    ): ParsedReceipt {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return LocalReceiptRegexParser.parse(rawText, receiptLocalPath)
        }
        return runCatching {
            parseViaGemini(rawText, cleanKey, receiptLocalPath)
        }.getOrElse { error ->
            Log.e(TAG, "Gemini receipt parsing failed, falling back to offline regex", error)
            val reason = when (error) {
                is UnknownHostException -> "tidak ada internet"
                is SocketTimeoutException -> "timeout"
                else -> error.message?.take(36) ?: "error jaringan"
            }
            LocalReceiptRegexParser.parse(rawText, receiptLocalPath)
                .copy(fallbackReason = reason)
        }
    }

    private suspend fun parseViaGemini(
        rawText: String,
        apiKey: String,
        receiptLocalPath: String?
    ): ParsedReceipt = withContext(Dispatchers.IO) {
        val prompt = """
            Ekstrak informasi dari teks OCR struk belanja berikut menjadi JSON valid tanpa markdown.
            Skema JSON:
            {"merchantName":"string","amount":0,"category":"FOOD|GROCERY|TRANSPORT|BILLS|SHOPPING|HEALTH|OTHER","items":[{"name":"string","price":0,"quantity":1}]}
            Aturan:
            - amount dan price adalah angka Rupiah bulat (integer, tanpa titik/koma/Rp).
            - Jika ada total akhir / grand total, gunakan itu untuk amount.
            - Teks OCR:
            $rawText
        """.trimIndent()

        val bodyJson = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject {
                            put("text", prompt)
                        })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("responseMimeType", "application/json")
                put("temperature", 0.1)
                put("maxOutputTokens", 512)
            })
        }.toString()

        var model = cachedModelName ?: DEFAULT_MODEL
        var result = executeGenerateContentSafe(model, apiKey, bodyJson)

        if (result.code in listOf(404, 429, 503, 504)) {
            Log.w(TAG, "Model $model returned HTTP ${result.code}, trying fallback Gemini models...")
            val candidates = discoverAvailableModels(apiKey).filterNot { it == model }.take(3)
            for (candidate in candidates) {
                val attempt = executeGenerateContentSafe(candidate, apiKey, bodyJson)
                model = candidate
                result = attempt
                if (attempt.isSuccessful) break
            }
        }

        if (!result.isSuccessful) {
            val apiMsg = runCatching {
                json.parseToJsonElement(result.body)
                    .jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            }.getOrNull()
            Log.e(TAG, "Gemini HTTP ${result.code} ($model): $apiMsg")
            error("HTTP ${result.code}${apiMsg?.let { " (${it.take(22)})" }.orEmpty()}")
        }

        cachedModelName = model
        val root = json.parseToJsonElement(result.body).jsonObject
        val parts = root["candidates"]
            ?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("content")
            ?.jsonObject?.get("parts")
            ?.jsonArray
            ?: error("Respons AI kosong")

        val candidateText = parts
            .mapNotNull { it as? JsonObject }
            .lastOrNull { it["thought"]?.jsonPrimitive?.contentOrNull != "true" && it["text"] != null }
            ?.get("text")?.jsonPrimitive?.contentOrNull
            ?.trim()
            ?.removePrefix("```json")
            ?.removePrefix("```")
            ?.removeSuffix("```")
            ?.trim()
            ?: error("Teks JSON AI tidak ditemukan")

        val payloadObj = json.parseToJsonElement(candidateText).jsonObject
        val fallback = LocalReceiptRegexParser.parse(rawText, receiptLocalPath)

        val merchant = payloadObj["merchantName"]?.asCleanString().orEmpty().ifEmpty { fallback.merchantName }
        val amount = payloadObj["amount"]?.asRupiahLong()?.takeIf { it > 0L } ?: fallback.amount
        val categoryStr = payloadObj["category"]?.asCleanString().orEmpty().uppercase()
        val category = runCatching { ExpenseCategory.valueOf(categoryStr) }.getOrElse { fallback.category }

        val items = (payloadObj["items"] as? JsonArray)?.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val name = obj["name"]?.asCleanString().orEmpty()
            val price = obj["price"]?.asRupiahLong() ?: 0L
            val qty = obj["quantity"]?.jsonPrimitive?.intOrNull?.coerceAtLeast(1) ?: 1
            if (name.isNotBlank() && price > 0L) ReceiptLineItem(name = name, price = price, quantity = qty) else null
        }.orEmpty().ifEmpty { fallback.items }

        ParsedReceipt(
            merchantName = merchant,
            amount = amount,
            category = category,
            items = items,
            rawText = rawText,
            source = ParseSource.GEMINI_AI,
            receiptLocalPath = receiptLocalPath
        )
    }

    private data class HttpResult(val code: Int, val isSuccessful: Boolean, val body: String)

    private fun executeGenerateContentSafe(modelName: String, apiKey: String, bodyJson: String): HttpResult =
        try {
            executeGenerateContent(modelName, apiKey, bodyJson)
        } catch (e: SocketTimeoutException) {
            Log.w(TAG, "Timeout calling $modelName", e)
            HttpResult(504, false, "timeout")
        }

    private fun executeGenerateContent(modelName: String, apiKey: String, bodyJson: String): HttpResult {
        val cleanModel = modelName.removePrefix("models/")
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        return client.newCall(request).execute().use { resp ->
            HttpResult(resp.code, resp.isSuccessful, resp.body?.string().orEmpty())
        }
    }

    private fun discoverAvailableModels(apiKey: String): List<String> {
        val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey"
        val request = Request.Builder().url(url).get().build()
        return client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string().orEmpty()
            val models = json.parseToJsonElement(body).jsonObject["models"]?.jsonArray ?: return emptyList()
            val eligible = models.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val name = obj["name"]?.asCleanString()?.removePrefix("models/") ?: return@mapNotNull null
                val methods = obj["supportedGenerationMethods"]?.jsonArray
                    ?.mapNotNull { it.asCleanString() }.orEmpty()
                if ("generateContent" in methods && name.startsWith("gemini-") &&
                    !name.contains("image") && !name.contains("tts") && !name.contains("embedding")
                ) name else null
            }
            val flashLite = eligible.filter { it.contains("flash-lite") }
            val flash = eligible.filter { it.contains("flash") && !it.contains("flash-lite") && !it.contains("thinking") }
            val others = eligible.filterNot { it in flashLite || it in flash }
            (flashLite + flash + others).distinct()
        }
    }

    private fun JsonElement.asCleanString(): String? =
        (this as? JsonPrimitive)?.contentOrNull?.trim()

    private fun JsonElement.asRupiahLong(): Long? {
        val prim = this as? JsonPrimitive ?: return null
        prim.doubleOrNull?.let { return it.toLong() }
        val digits = prim.contentOrNull?.replace(Regex("[^0-9]"), "") ?: return null
        return digits.toLongOrNull()
    }

    companion object {
        private const val TAG = "GeminiReceiptParser"
        private const val DEFAULT_MODEL = "gemini-flash-lite-latest"
    }
}
