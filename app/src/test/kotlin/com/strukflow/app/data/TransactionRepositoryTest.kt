package com.strukflow.app.data

import com.strukflow.core.database.dao.TransactionDao
import com.strukflow.core.database.entity.TransactionEntity
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.YearMonth

class TransactionRepositoryTest {

    private class FakeTransactionDao : TransactionDao {
        private val items = MutableStateFlow<Map<String, TransactionEntity>>(emptyMap())

        override fun observeByDateRange(startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>> =
            items.map { map ->
                map.values.filter { !it.isDeleted && it.transactionDate in startMillis until endMillis }
            }

        override fun observeAllActive(): Flow<List<TransactionEntity>> =
            items.map { map -> map.values.filter { !it.isDeleted } }

        override suspend fun getById(id: String): TransactionEntity? = items.value[id]

        override suspend fun upsert(entity: TransactionEntity) {
            items.value = items.value + (entity.id to entity)
        }

        override suspend fun softDelete(id: String, updatedAt: Long) {
            items.value[id]?.let {
                items.value = items.value + (id to it.copy(isDeleted = true, syncStatus = "PENDING", updatedAt = updatedAt))
            }
        }

        override suspend fun restore(id: String, updatedAt: Long) {
            items.value[id]?.let {
                items.value = items.value + (id to it.copy(isDeleted = false, syncStatus = "PENDING", updatedAt = updatedAt))
            }
        }

        override fun observePendingSyncCount(): Flow<Int> =
            items.map { map -> map.values.count { it.syncStatus != "SYNCED" } }

        override suspend fun getPendingSync(): List<TransactionEntity> =
            items.value.values.filter { it.syncStatus != "SYNCED" }

        override suspend fun getAllActiveOnce(): List<TransactionEntity> =
            items.value.values.filter { !it.isDeleted }

        override suspend fun updateSyncStatus(id: String, status: String, userId: String?) {
            items.value[id]?.let {
                items.value = items.value + (id to it.copy(syncStatus = status, userId = userId))
            }
        }
    }

    @Test
    fun saveSoftDeleteAndRestoreTransaction_updatesOfflineFirstState() = runTest {
        val dao = FakeTransactionDao()
        val repo = TransactionRepository(dao)

        val id = repo.saveTransaction(
            merchantName = "  Alfamart Sudirman ",
            amount = 67_500L,
            category = ExpenseCategory.GROCERY
        )

        val saved = repo.getById(id)
        assertNotNull(saved)
        assertEquals("Alfamart Sudirman", saved?.merchantName)
        assertEquals(SyncStatus.PENDING, saved?.syncStatus)
        assertEquals(1, repo.observeMonthlyTransactions(YearMonth.now()).first().size)

        repo.softDelete(id)
        assertEquals(0, repo.observeMonthlyTransactions(YearMonth.now()).first().size)

        repo.restore(id)
        assertEquals(1, repo.observeMonthlyTransactions(YearMonth.now()).first().size)
    }
}
