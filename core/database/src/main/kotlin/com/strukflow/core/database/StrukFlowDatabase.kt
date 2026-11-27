package com.strukflow.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.strukflow.core.database.dao.TransactionDao
import com.strukflow.core.database.entity.TransactionEntity

@Database(
    entities = [TransactionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class StrukFlowDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
}
