package com.strukflow.app.data

import com.strukflow.app.notification.BudgetAlertNotifier
import com.strukflow.app.sync.SyncScheduler
import com.strukflow.app.sync.SyncTrigger
import com.strukflow.app.widget.StrukFlowWidgetUpdater
import com.strukflow.core.database.dao.TransactionDao
import com.strukflow.core.database.entity.toDomain
import com.strukflow.core.database.entity.toEntity
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.SyncStatus
import com.strukflow.core.model.Transaction
import com.strukflow.core.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepository(
    private val dao: TransactionDao,
    private val syncTrigger: SyncTrigger? = null,
    private val budgetAlertNotifier: BudgetAlertNotifier? = null,
    private val widgetUpdater: StrukFlowWidgetUpdater? = null
) {
    @Inject
    constructor(
        dao: TransactionDao,
        syncScheduler: SyncScheduler,
        budgetAlertNotifier: BudgetAlertNotifier,
        widgetUpdater: StrukFlowWidgetUpdater
    ) : this(
        dao = dao,
        syncTrigger = syncScheduler,
        budgetAlertNotifier = budgetAlertNotifier,
        widgetUpdater = widgetUpdater
    )

    fun observeMonthlyTransactions(
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Flow<List<Transaction>> {
        val startMillis = yearMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return dao.observeByDateRange(startMillis, endMillis).map { list ->
            list.map { it.toDomain() }
        }
    }

    fun observePendingSyncCount(): Flow<Int> = dao.observePendingSyncCount()

    suspend fun getAllActiveOnce(): List<Transaction> =
        dao.getAllActiveOnce().map { it.toDomain() }

    suspend fun getById(id: String): Transaction? = dao.getById(id)?.toDomain()

    suspend fun saveTransaction(
        id: String? = null,
        merchantName: String,
        amount: Long,
        type: TransactionType = TransactionType.EXPENSE,
        category: ExpenseCategory,
        transactionDate: Long = System.currentTimeMillis(),
        itemsJson: String? = null,
        note: String? = null,
        receiptLocalPath: String? = null
    ): String {
        val txId = id ?: UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val tx = Transaction(
            id = txId,
            merchantName = merchantName.trim(),
            amount = amount,
            type = type,
            category = category,
            transactionDate = transactionDate,
            itemsJson = itemsJson,
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            receiptLocalPath = receiptLocalPath,
            syncStatus = SyncStatus.PENDING,
            isDeleted = false,
            updatedAt = now
        )
        dao.upsert(tx.toEntity())
        syncTrigger?.scheduleSync()
        if (type == TransactionType.EXPENSE) {
            budgetAlertNotifier?.checkAndNotifyCurrentMonth()
        }
        widgetUpdater?.updateAll()
        return txId
    }

    suspend fun softDelete(id: String) {
        dao.softDelete(id = id, updatedAt = System.currentTimeMillis())
        syncTrigger?.scheduleSync()
        widgetUpdater?.updateAll()
    }

    suspend fun restore(id: String) {
        dao.restore(id = id, updatedAt = System.currentTimeMillis())
        syncTrigger?.scheduleSync()
        widgetUpdater?.updateAll()
    }

    fun triggerSyncNow() {
        syncTrigger?.scheduleSync()
    }
}
