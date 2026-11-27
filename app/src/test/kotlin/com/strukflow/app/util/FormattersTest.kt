package com.strukflow.app.util

import com.strukflow.core.ui.util.formatDateGroupLabel
import com.strukflow.core.ui.util.formatRupiah
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class FormattersTest {

    @Test
    fun formatRupiah_formatsIndonesianThousands() {
        assertEquals("Rp 0", formatRupiah(0L))
        assertEquals("Rp 67.500", formatRupiah(67_500L))
        assertEquals("Rp 3.500.000", formatRupiah(3_500_000L))
    }

    @Test
    fun formatDateGroupLabel_returnsHariIniAndKemarin() {
        val zone = ZoneId.of("Asia/Jakarta")
        val today = LocalDate.of(2026, 11, 27)
        val todayMillis = today.atTime(14, 0).atZone(zone).toInstant().toEpochMilli()
        val yesterdayMillis = today.minusDays(1).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

        assertEquals("Hari ini", formatDateGroupLabel(todayMillis, today = today, zoneId = zone))
        assertEquals("Kemarin", formatDateGroupLabel(yesterdayMillis, today = today, zoneId = zone))
    }
}
