package com.strukflow.app.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.strukflow.core.model.Transaction
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object CsvExporter {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun buildCsv(
        transactions: List<Transaction>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Tanggal,Merchant,Kategori,Nominal (Rp),Catatan,Status Sync")
        transactions.forEach { tx ->
            val date = Instant.ofEpochMilli(tx.transactionDate).atZone(zoneId).format(dateFormatter)
            sb.append(escape(date)).append(',')
            sb.append(escape(tx.merchantName)).append(',')
            sb.append(escape(tx.category.label)).append(',')
            sb.append(tx.amount).append(',')
            sb.append(escape(tx.note.orEmpty())).append(',')
            sb.append(tx.syncStatus.name)
            sb.appendLine()
        }
        return sb.toString()
    }

    fun exportAndShare(context: Context, transactions: List<Transaction>): Boolean {
        if (transactions.isEmpty()) return false
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, "strukflow_export_${System.currentTimeMillis()}.csv")
        file.writeText(buildCsv(transactions), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Laporan Pengeluaran StrukFlow")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Bagikan Laporan CSV").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return true
    }

    private fun escape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }
}

