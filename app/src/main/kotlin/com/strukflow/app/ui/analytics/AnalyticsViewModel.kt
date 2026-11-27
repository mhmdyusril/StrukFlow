package com.strukflow.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.strukflow.app.data.TransactionRepository
import com.strukflow.core.model.ExpenseCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class CategoryBreakdown(
    val category: ExpenseCategory,
    val totalAmount: Long,
    val percentage: Float
)

data class AnalyticsUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val totalSpent: Long = 0L,
    val dailyAverage: Long = 0L,
    val breakdowns: List<CategoryBreakdown> = emptyList(),
    val selectedIndex: Int = 0
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val repository: TransactionRepository
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val selectedIndex = MutableStateFlow(0)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AnalyticsUiState> = combine(
        selectedMonth,
        selectedMonth.flatMapLatest { repository.observeMonthlyTransactions(it) },
        selectedIndex
    ) { month, transactions, activeIdx ->
        val total = transactions.sumOf { it.amount }
        val daysElapsed = if (month == YearMonth.now()) {
            LocalDate.now().dayOfMonth.coerceAtLeast(1)
        } else {
            month.lengthOfMonth()
        }
        val breakdowns = transactions
            .groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                CategoryBreakdown(
                    category = cat,
                    totalAmount = sum,
                    percentage = if (total > 0) (sum.toFloat() / total.toFloat()) else 0f
                )
            }
            .sortedByDescending { it.totalAmount }

        AnalyticsUiState(
            selectedMonth = month,
            totalSpent = total,
            dailyAverage = total / daysElapsed,
            breakdowns = breakdowns,
            selectedIndex = activeIdx.coerceIn(0, (breakdowns.size - 1).coerceAtLeast(0))
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AnalyticsUiState()
    )

    fun previousMonth() {
        selectedMonth.update { it.minusMonths(1) }
        selectedIndex.value = 0
    }

    fun nextMonth() {
        selectedMonth.update { it.plusMonths(1) }
        selectedIndex.value = 0
    }

    fun selectCategoryIndex(index: Int) {
        selectedIndex.value = index
    }
}
