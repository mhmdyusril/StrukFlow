package com.strukflow.core.model

import kotlinx.serialization.Serializable

enum class TransactionType(val label: String) {
    EXPENSE("Pengeluaran"),
    INCOME("Pemasukan")
}

enum class ExpenseCategory(val label: String) {
    FOOD("Makan & Minum"),
    GROCERY("Groceries"),
    TRANSPORT("Transportasi"),
    BILLS("Tagihan"),
    SHOPPING("Belanja"),
    HEALTH("Kesehatan"),
    OTHER("Lainnya")
}

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED
}

enum class ThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Terang"),
    DARK("Gelap")
}

@Serializable
data class ReceiptLineItem(
    val name: String,
    val price: Long,
    val quantity: Int = 1
)

data class Transaction(
    val id: String,
    val userId: String? = null,
    val merchantName: String,
    val amount: Long,
    val type: TransactionType = TransactionType.EXPENSE,
    val category: ExpenseCategory,
    val transactionDate: Long,
    val itemsJson: String? = null,
    val note: String? = null,
    val receiptLocalPath: String? = null,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
