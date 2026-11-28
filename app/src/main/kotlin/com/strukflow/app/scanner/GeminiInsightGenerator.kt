package com.strukflow.app.scanner

import com.strukflow.core.model.Transaction
import com.strukflow.core.model.TransactionType
import com.strukflow.core.ui.util.formatRupiah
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
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeminiInsightGenerator @Inject constructor() {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun generateMonthlyInsight(
        monthLabel: String,
        currentTransactions: List<Transaction>,
        previousTransactions: List<Transaction>,
        apiKey: String
    ): String {
        val currentExpenses = currentTransactions.filter { it.type == TransactionType.EXPENSE }
        if (currentExpenses.isEmpty()) {
            return "Belum ada pengeluaran tercatat pada $monthLabel untuk dianalisis."
        }
        val prevTotal = previousTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val curTotal = currentExpenses.sumOf { it.amount }
        val topCategory = currentExpenses.groupBy { it.category }
            .maxByOrNull { (_, list) -> list.sumOf { it.amount } }
        val topMerchant = currentExpenses.groupBy { it.merchantName }
            .maxByOrNull { (_, list) -> list.size }

        val offlineSummary = buildOfflineSummary(
            monthLabel = monthLabel,
            curTotal = curTotal,
            prevTotal = prevTotal,
            topCategoryName = topCategory?.key?.label ?: "Lainnya",
            topCategoryAmount = topCategory?.value?.sumOf { it.amount } ?: 0L,
            topMerchantName = topMerchant?.key.orEmpty(),
            topMerchantCount = topMerchant?.value?.size ?: 0
        )

        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return offlineSummary

        return runCatching {
            fetchGeminiInsight(cleanKey, monthLabel, curTotal, prevTotal, offlineSummary)
        }.getOrElse { offlineSummary }
    }

    private suspend fun fetchGeminiInsight(
        apiKey: String,
        monthLabel: String,
        curTotal: Long,
        prevTotal: Long,
        statsContext: String
    ): String = withContext(Dispatchers.IO) {
        val prompt = """
            Buat ringkasan keuangan singkat (maksimal 2-3 kalimat, bahasa Indonesia natural, tanpa emoji, tanpa markdown) untuk bulan $monthLabel berdasarkan data berikut:
            - Total bulan ini: ${formatRupiah(curTotal)}
            - Total bulan lalu: ${formatRupiah(prevTotal)}
            - Ringkasan fakta: $statsContext
            Berikan 1 saran praktis singkat di akhir.
        """.trimIndent()

        val body = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", prompt) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.3)
                put("maxOutputTokens", 180)
            })
        }.toString()

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-lite-latest:generateContent?key=$apiKey"
        val req = Request.Builder()
            .url(url)
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val text = resp.body?.string().orEmpty()
            val parts = json.parseToJsonElement(text).jsonObject["candidates"]
                ?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")
                ?.jsonObject?.get("parts")
                ?.jsonArray ?: error("Empty parts")

            parts.mapNotNull { it as? JsonObject }
                .lastOrNull { it["thought"]?.jsonPrimitive?.contentOrNull != "true" && it["text"] != null }
                ?.get("text")?.jsonPrimitive?.contentOrNull
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: error("Empty insight")
        }
    }

    private fun buildOfflineSummary(
        monthLabel: String,
        curTotal: Long,
        prevTotal: Long,
        topCategoryName: String,
        topCategoryAmount: Long,
        topMerchantName: String,
        topMerchantCount: Int
    ): String {
        val deltaText = when {
            prevTotal <= 0L -> "Total pengeluaran $monthLabel sebesar ${formatRupiah(curTotal)}."
            curTotal > prevTotal -> {
                val pct = (((curTotal - prevTotal).toDouble() / prevTotal) * 100).toInt()
                "Pengeluaran $monthLabel naik $pct% dibanding bulan lalu (${formatRupiah(curTotal)})."
            }
            curTotal < prevTotal -> {
                val pct = (((prevTotal - curTotal).toDouble() / prevTotal) * 100).toInt()
                "Pengeluaran $monthLabel lebih hemat $pct% dibanding bulan lalu (${formatRupiah(curTotal)})."
            }
            else -> "Pengeluaran $monthLabel sama persis dengan bulan lalu (${formatRupiah(curTotal)})."
        }
        val merchantPart = if (topMerchantName.isNotBlank() && topMerchantCount > 1) {
            " Merchant paling sering dikunjungi adalah $topMerchantName (${topMerchantCount}x)."
        } else ""
        return "$deltaText Pos terbesar ada di $topCategoryName (${formatRupiah(topCategoryAmount)}).$merchantPart"
    }
}
