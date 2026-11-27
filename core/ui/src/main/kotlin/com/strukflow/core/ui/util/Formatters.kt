package com.strukflow.core.ui.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.strukflow.core.model.ExpenseCategory
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val IndonesiaLocale = Locale("id", "ID")
private val TimeFormatter = DateTimeFormatter.ofPattern("HH:mm", IndonesiaLocale)
private val ShortDateFormatter = DateTimeFormatter.ofPattern("d MMM", IndonesiaLocale)
private val MonthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", IndonesiaLocale)

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(IndonesiaLocale)
    return "Rp ${formatter.format(amount)}"
}

fun formatTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(TimeFormatter)

fun formatDateGroupLabel(
    epochMillis: Long,
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault()
): String {
    val date = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
    return when (date) {
        today -> "Hari ini"
        today.minusDays(1) -> "Kemarin"
        else -> date.format(ShortDateFormatter)
    }
}

fun formatYearMonth(yearMonth: YearMonth): String =
    yearMonth.format(MonthYearFormatter).replaceFirstChar { it.titlecase(IndonesiaLocale) }

fun ExpenseCategory.icon(): ImageVector = when (this) {
    ExpenseCategory.FOOD -> Icons.Outlined.LocalCafe
    ExpenseCategory.GROCERY -> Icons.Outlined.ShoppingCart
    ExpenseCategory.TRANSPORT -> Icons.Outlined.DirectionsBus
    ExpenseCategory.BILLS -> Icons.Outlined.Bolt
    ExpenseCategory.SHOPPING -> Icons.Outlined.ShoppingBag
    ExpenseCategory.HEALTH -> Icons.Outlined.MedicalServices
    ExpenseCategory.OTHER -> Icons.Outlined.Category
}

fun ExpenseCategory.chartColor(): Color = when (this) {
    ExpenseCategory.FOOD -> Color(0xFF1D4ED8)
    ExpenseCategory.GROCERY -> Color(0xFF0F766E)
    ExpenseCategory.BILLS -> Color(0xFFB45309)
    ExpenseCategory.TRANSPORT -> Color(0xFF475569)
    ExpenseCategory.SHOPPING -> Color(0xFF6D28D9)
    ExpenseCategory.HEALTH -> Color(0xFFBE123C)
    ExpenseCategory.OTHER -> Color(0xFF64748B)
}
