package com.strukflow.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.strukflow.core.database.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query(
        """
        SELECT * FROM transactions
        WHERE is_deleted = 0
          AND transaction_date >= :startMillis
          AND transaction_date < :endMillis
        ORDER BY transaction_date DESC, updated_at DESC
        """
    )
    fun observeByDateRange(startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE is_deleted = 0 ORDER BY transaction_date DESC")
    fun observeAllActive(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TransactionEntity)

    @Query("UPDATE transactions SET is_deleted = 1, sync_status = 'PENDING', updated_at = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)

    @Query("UPDATE transactions SET is_deleted = 0, sync_status = 'PENDING', updated_at = :updatedAt WHERE id = :id")
    suspend fun restore(id: String, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE sync_status != 'SYNCED'")
    fun observePendingSyncCount(): Flow<Int>

    @Query("SELECT * FROM transactions WHERE sync_status != 'SYNCED'")
    suspend fun getPendingSync(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE is_deleted = 0 ORDER BY transaction_date DESC")
    suspend fun getAllActiveOnce(): List<TransactionEntity>

    @Query("UPDATE transactions SET sync_status = :status, user_id = :userId WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: String, userId: String?)
}
