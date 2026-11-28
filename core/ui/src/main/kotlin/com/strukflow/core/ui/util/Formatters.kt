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
private val FullDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", IndonesiaLocale)
private val MonthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", IndonesiaLocale)

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(IndonesiaLocale)
    return "Rp ${formatter.format(amount)}"
}

fun formatTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(TimeFormatter)

fun formatFullDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(FullDateFormatter)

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
    ExpenseCategory.FOOD -> Color(0xFF2563EB)
    ExpenseCategory.GROCERY -> Color(0xFF0D9488)
    ExpenseCategory.BILLS -> Color(0xFFD97706)
    ExpenseCategory.TRANSPORT -> Color(0xFF4F46E5)
    ExpenseCategory.SHOPPING -> Color(0xFF7C3AED)
    ExpenseCategory.HEALTH -> Color(0xFFE11D48)
    ExpenseCategory.OTHER -> Color(0xFF64748B)
}

fun ExpenseCategory.badgeContainerColor(darkTheme: Boolean): Color = when (this) {
    ExpenseCategory.FOOD -> if (darkTheme) Color(0xFF172554) else Color(0xFFDBEAFE)
    ExpenseCategory.GROCERY -> if (darkTheme) Color(0xFF134E4A) else Color(0xFFCCFBF1)
    ExpenseCategory.BILLS -> if (darkTheme) Color(0xFF451A03) else Color(0xFFFEF3C7)
    ExpenseCategory.TRANSPORT -> if (darkTheme) Color(0xFF1E1B4B) else Color(0xFFE0E7FF)
    ExpenseCategory.SHOPPING -> if (darkTheme) Color(0xFF2E1065) else Color(0xFFEDE9FE)
    ExpenseCategory.HEALTH -> if (darkTheme) Color(0xFF4C0519) else Color(0xFFFFE4E6)
    ExpenseCategory.OTHER -> if (darkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
}

fun ExpenseCategory.badgeIconColor(darkTheme: Boolean): Color = when (this) {
    ExpenseCategory.FOOD -> if (darkTheme) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
    ExpenseCategory.GROCERY -> if (darkTheme) Color(0xFF5EEAD4) else Color(0xFF0F766E)
    ExpenseCategory.BILLS -> if (darkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
    ExpenseCategory.TRANSPORT -> if (darkTheme) Color(0xFFA5B4FC) else Color(0xFF4338CA)
    ExpenseCategory.SHOPPING -> if (darkTheme) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
    ExpenseCategory.HEALTH -> if (darkTheme) Color(0xFFFDA4AF) else Color(0xFFBE123C)
    ExpenseCategory.OTHER -> if (darkTheme) Color(0xFFCBD5E1) else Color(0xFF475569)
}
