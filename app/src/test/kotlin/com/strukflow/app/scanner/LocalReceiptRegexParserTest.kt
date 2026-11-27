package com.strukflow.app.scanner

import com.strukflow.core.model.ExpenseCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalReceiptRegexParserTest {

    @Test
    fun parseIndonesianMinimarketReceipt_extractsMerchantTotalItemsAndCategory() {
        val sample = """
            ALFAMART SUDIRMAN 04
            JL. JEND SUDIRMAN NO 12
            27/11/2026 20:41
            SUSU UHT 1L 21.500
            ROTI TAWAR 18.000
            AIR MINERAL X2 12.000
            KOPI BOTOL 16.000
            TOTAL 67.500
            TUNAI 100.000
            KEMBALI 32.500
        """.trimIndent()

        val parsed = LocalReceiptRegexParser.parse(sample)

        assertEquals("ALFAMART SUDIRMAN 04", parsed.merchantName)
        assertEquals(67_500L, parsed.amount)
        assertEquals(ExpenseCategory.GROCERY, parsed.category)
        assertEquals(ParseSource.OFFLINE_REGEX, parsed.source)
        assertTrue(parsed.items.size >= 3)
    }

    @Test
    fun parseCoffeeShopReceipt_infersFoodCategoryAndGrandTotal() {
        val sample = """
            KOPI TUKU KEMANG
            Es Kopi Susu Tetangga 23.000
            Donat Kampung 12.000
            SUBTOTAL 35.000
            GRAND TOTAL Rp 35.000
        """.trimIndent()

        val parsed = LocalReceiptRegexParser.parse(sample)

        assertEquals("KOPI TUKU KEMANG", parsed.merchantName)
        assertEquals(35_000L, parsed.amount)
        assertEquals(ExpenseCategory.FOOD, parsed.category)
    }
}
