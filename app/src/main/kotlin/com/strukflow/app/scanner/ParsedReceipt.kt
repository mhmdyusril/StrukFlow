package com.strukflow.app.scanner

import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.ReceiptLineItem

enum class ParseSource {
    GEMINI_AI,
    OFFLINE_REGEX
}

data class ParsedReceipt(
    val merchantName: String,
    val amount: Long,
    val category: ExpenseCategory,
    val items: List<ReceiptLineItem>,
    val rawText: String,
    val source: ParseSource,
    val receiptLocalPath: String? = null,
    val fallbackReason: String? = null
)
