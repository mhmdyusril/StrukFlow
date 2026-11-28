package com.strukflow.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.SyncStatus
import com.strukflow.core.model.Transaction
import com.strukflow.core.model.TransactionType

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "user_id")
    val userId: String? = null,
    @ColumnInfo(name = "merchant_name")
    val merchantName: String,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "type", defaultValue = "EXPENSE")
    val type: String = "EXPENSE",
    @ColumnInfo(name = "category")
    val category: String,
    @ColumnInfo(name = "transaction_date")
    val transactionDate: Long,
    @ColumnInfo(name = "items_json")
    val itemsJson: String? = null,
    @ColumnInfo(name = "note")
    val note: String? = null,
    @ColumnInfo(name = "receipt_local_path")
    val receiptLocalPath: String? = null,
    @ColumnInfo(name = "sync_status")
    val syncStatus: String,
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    userId = userId,
    merchantName = merchantName,
    amount = amount,
    type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    category = runCatching { ExpenseCategory.valueOf(category) }.getOrDefault(ExpenseCategory.OTHER),
    transactionDate = transactionDate,
    itemsJson = itemsJson,
    note = note,
    receiptLocalPath = receiptLocalPath,
    syncStatus = runCatching { SyncStatus.valueOf(syncStatus) }.getOrDefault(SyncStatus.PENDING),
    isDeleted = isDeleted,
    updatedAt = updatedAt
)

fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    userId = userId,
    merchantName = merchantName,
    amount = amount,
    type = type.name,
    category = category.name,
    transactionDate = transactionDate,
    itemsJson = itemsJson,
    note = note,
    receiptLocalPath = receiptLocalPath,
    syncStatus = syncStatus.name,
    isDeleted = isDeleted,
    updatedAt = updatedAt
)
