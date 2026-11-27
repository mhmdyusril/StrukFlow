package com.strukflow.app.scanner

import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.ReceiptLineItem

object LocalReceiptRegexParser {

    private val totalKeywords = listOf(
        "GRAND TOTAL", "TOTAL BAYAR", "TOTAL BELANJA", "TOTAL HARGA",
        "NET TOTAL", "AMOUNT DUE", "TOTAL"
    )
    private val skipMerchantKeywords = listOf(
        "NPWP", "JL.", "JALAN", "TELP", "FAX", "STRUK", "INVOICE", "RECEIPT", "TGL", "DATE", "KASIR"
    )
    private val pricePattern = Regex("""(?:Rp\.?\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{4,9})(?:[.,]00)?\b""", RegexOption.IGNORE_CASE)
    private val itemLinePattern = Regex("""^([A-Za-z][A-Za-z0-9\s/.\-&]{2,32}?)\s+(?:Rp\.?\s*)?(\d{1,3}(?:[.,]\d{3})+|\d{4,7})\s*$""")

    fun parse(rawText: String, receiptLocalPath: String? = null): ParsedReceipt {
        val lines = rawText
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val merchant = extractMerchant(lines)
        val total = extractTotal(lines)
        val items = extractLineItems(lines)
        val finalTotal = if (total > 0L) total else items.sumOf { it.price * it.quantity }
        val category = inferCategory(merchant, rawText)

        return ParsedReceipt(
            merchantName = merchant,
            amount = finalTotal,
            category = category,
            items = items,
            rawText = rawText,
            source = ParseSource.OFFLINE_REGEX,
            receiptLocalPath = receiptLocalPath
        )
    }

    private fun extractMerchant(lines: List<String>): String {
        val candidate = lines.take(5).firstOrNull { line ->
            val upper = line.uppercase()
            line.length in 3..40 &&
                line.any { it.isLetter() } &&
                skipMerchantKeywords.none { upper.contains(it) } &&
                !line.matches(Regex("""^[\d\s/:-]+$"""))
        }
        return candidate
            ?.replace(Regex("""\s+"""), " ")
            ?.trim()
            ?: "Transaksi Struk"
    }

    private fun extractTotal(lines: List<String>): Long {
        // Search from bottom up since totals usually appear near the bottom of a receipt
        for (keyword in totalKeywords) {
            for (i in lines.indices.reversed()) {
                val upper = lines[i].uppercase()
                if (upper.contains(keyword) && !upper.contains("SUBTOTAL") && !upper.contains("DISKON") && !upper.contains("KEMBALI")) {
                    val onSameLine = extractLargestPrice(lines[i])
                    if (onSameLine > 0L) return onSameLine
                    val onNextLine = lines.getOrNull(i + 1)?.let { extractLargestPrice(it) } ?: 0L
                    if (onNextLine > 0L) return onNextLine
                }
            }
        }
        // Fallback: largest price in the receipt (excluding phone numbers / long IDs)
        return lines.mapNotNull { extractLargestPrice(it).takeIf { p -> p in 1_000L..50_000_000L } }
            .maxOrNull() ?: 0L
    }

    private fun extractLineItems(lines: List<String>): List<ReceiptLineItem> {
        val ignored = listOf("TOTAL", "SUBTOTAL", "TUNAI", "CASH", "KEMBALI", "CHANGE", "PPN", "TAX", "DISKON", "DISC", "QRIS", "DEBIT", "CREDIT")
        return lines.mapNotNull { line ->
            val upper = line.uppercase()
            if (ignored.any { upper.contains(it) }) return@mapNotNull null
            val match = itemLinePattern.find(line) ?: return@mapNotNull null
            val name = match.groupValues[1].trim()
            val price = parseRupiahDigits(match.groupValues[2])
            if (name.length >= 2 && price in 500L..20_000_000L) {
                ReceiptLineItem(name = name, price = price)
            } else null
        }.take(15)
    }

    private fun extractLargestPrice(line: String): Long =
        pricePattern.findAll(line)
            .map { parseRupiahDigits(it.groupValues[1]) }
            .filter { it in 500L..50_000_000L }
            .maxOrNull() ?: 0L

    private fun parseRupiahDigits(raw: String): Long =
        raw.replace(".", "").replace(",", "").toLongOrNull() ?: 0L

    fun inferCategory(merchant: String, fullText: String): ExpenseCategory {
        val hay = "$merchant $fullText".uppercase()
        return when {
            listOf("INDOMARET", "ALFAMART", "ALFAMIDI", "SUPERINDO", "HERO", "HYPERMART", "TRANSMART", "LOTTEMART", "MINIMARKET")
                .any { hay.contains(it) } -> ExpenseCategory.GROCERY
            listOf("KOPI", "CAFE", "COFFEE", "STARBUCKS", "KENANGAN", "TUKU", "WARTEG", "RESTO", "BAKSO", "MIE", "KFC", "MCD", "HOKBEN", "SOLARIA", "BAKERY", "ROTI")
                .any { hay.contains(it) } -> ExpenseCategory.FOOD
            listOf("GOJEK", "GRAB", "PERTAMINA", "SHELL", "BP ", "PARKIR", "PARKING", "TOL ", "KAI", "MRT", "TRANSJAKARTA", "BENSIN")
                .any { hay.contains(it) } -> ExpenseCategory.TRANSPORT
            listOf("PLN", "PDAM", "TELKOM", "INDIHOME", "BPJS", "LISTRIK", "PULSA", "INTERNET", "WIFI")
                .any { hay.contains(it) } -> ExpenseCategory.BILLS
            listOf("APOTEK", "KIMIA FARMA", "K24", "GUARDIAN", "WATSONS", "KLINIK", "RS ", "HOSPITAL", "DOKTER")
                .any { hay.contains(it) } -> ExpenseCategory.HEALTH
            listOf("UNIQLO", "H&M", "ZARA", "ACE HARDWARE", "MR DIY", "MINISO", "SHOPEE", "TOKOPEDIA")
                .any { hay.contains(it) } -> ExpenseCategory.SHOPPING
            else -> ExpenseCategory.OTHER
        }
    }
}
