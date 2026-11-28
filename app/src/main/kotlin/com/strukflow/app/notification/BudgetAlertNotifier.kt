package com.strukflow.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.strukflow.app.MainActivity
import com.strukflow.app.R
import com.strukflow.core.database.dao.TransactionDao
import com.strukflow.core.database.preferences.UserPreferencesRepository
import com.strukflow.core.ui.util.formatRupiah
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetAlertNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: TransactionDao,
    private val preferencesRepository: UserPreferencesRepository
) {
    suspend fun checkAndNotifyCurrentMonth() {
        val prefs = preferencesRepository.userPreferences.first()
        if (!prefs.budgetAlertsEnabled || prefs.monthlyBudget <= 0L) return

        val ym = YearMonth.now()
        val zone = ZoneId.systemDefault()
        val start = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val monthlyExpense = dao.observeByDateRange(start, end).first()
            .filter { it.type != "INCOME" }
            .sumOf { it.amount }

        val pct = ((monthlyExpense.toDouble() / prefs.monthlyBudget.toDouble()) * 100.0).toInt()
        val threshold = when {
            pct >= 100 -> 100
            pct >= 80 -> 80
            else -> 0
        }
        if (threshold == 0) return

        val monthKey = ym.toString()
        if (prefs.lastAlertMonthKey == monthKey && prefs.lastAlertThreshold >= threshold) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannel()
        val title = if (threshold >= 100) {
            "Budget Bulanan Terlampaui ($pct%)"
        } else {
            "Peringatan Budget ($pct% terpakai)"
        }
        val body = "Pengeluaran bulan ini mencapai ${formatRupiah(monthlyExpense)} dari batas ${formatRupiah(prefs.monthlyBudget)}."

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            preferencesRepository.markBudgetAlertSent(monthKey, threshold)
        }
    }

    private fun ensureChannel() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Peringatan Budget",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifikasi saat pengeluaran bulanan mencapai 80% atau 100% batas budget."
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "strukflow_budget_alerts"
        private const val NOTIFICATION_ID = 2001
    }
}
