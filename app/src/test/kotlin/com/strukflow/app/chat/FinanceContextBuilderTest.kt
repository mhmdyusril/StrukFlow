package com.strukflow.app.chat

import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.Transaction
import com.strukflow.core.model.TransactionType
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class FinanceContextBuilderTest {

    @Test
    fun buildContextPrompt_includesTotalsCategoriesAndTransactions() {
        val prompt = FinanceContextBuilder.buildContextPrompt(
            month = YearMonth.of(2026, 11),
            monthlyBudget = 3_500_000L,
            currentTransactions = listOf(
                Transaction(
                    id = "1",
                    merchantName = "Kopi Tuku",
                    amount = 46_000L,
                    type = TransactionType.EXPENSE,
                    category = ExpenseCategory.FOOD,
                    transactionDate = 1_764_200_000_000L
                ),
                Transaction(
                    id = "2",
                    merchantName = "Gaji",
                    amount = 5_000_000L,
                    type = TransactionType.INCOME,
                    category = ExpenseCategory.OTHER,
                    transactionDate = 1_764_100_000_000L
                )
            ),
            previousTransactions = emptyList()
        )

        assertTrue(prompt.contains("Kopi Tuku"))
        assertTrue(prompt.contains("Rp 46.000"))
        assertTrue(prompt.contains("Rp 5.000.000"))
        assertTrue(prompt.contains("Makan & Minum"))
    }
}
