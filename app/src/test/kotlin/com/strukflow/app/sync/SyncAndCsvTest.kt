package com.strukflow.app.sync

import com.strukflow.app.export.CsvExporter
import com.strukflow.core.database.entity.TransactionEntity
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.SyncStatus
import com.strukflow.core.model.Transaction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class SyncAndCsvTest {

    @Test
    fun syncConflictResolver_usesLastWriteWins() {
        val local = TransactionEntity(
            id = "tx-1",
            merchantName = "Indomaret",
            amount = 50_000L,
            category = "GROCERY",
            transactionDate = 1_700_000_000_000L,
            syncStatus = "SYNCED",
            updatedAt = 2000L
        )
        assertTrue(SyncConflictResolver.shouldAcceptRemote(null, 1000L))
        assertTrue(SyncConflictResolver.shouldAcceptRemote(local, 2500L))
        assertFalse(SyncConflictResolver.shouldAcceptRemote(local, 2000L))
        assertFalse(SyncConflictResolver.shouldAcceptRemote(local, 1500L))
    }

    @Test
    fun csvExporter_escapesCommasAndFormatsRows() {
        val csv = CsvExporter.buildCsv(
            transactions = listOf(
                Transaction(
                    id = "tx-1",
                    merchantName = "Kopi, Roti & Teh",
                    amount = 42_000L,
                    category = ExpenseCategory.FOOD,
                    transactionDate = 1_700_000_000_000L,
                    note = "Rapat \"tim\"",
                    syncStatus = SyncStatus.PENDING
                )
            ),
            zoneId = ZoneId.of("Asia/Jakarta")
        )
        assertTrue(csv.contains("\"Kopi, Roti & Teh\""))
        assertTrue(csv.contains(",42000,"))
        assertTrue(csv.contains("\"Rapat \"\"tim\"\"\""))
    }
}

