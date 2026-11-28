package com.strukflow.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.strukflow.app.data.TransactionRepository
import com.strukflow.app.scanner.GeminiInsightGenerator
import com.strukflow.core.database.preferences.UserPreferencesRepository
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.TransactionType
import com.strukflow.core.ui.util.formatYearMonth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    val totalIncome: Long = 0L,
    val dailyAverage: Long = 0L,
    val breakdowns: List<CategoryBreakdown> = emptyList(),
    val selectedIndex: Int = 0,
    val insightText: String? = null,
    val isGeneratingInsight: Boolean = false
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val repository: TransactionRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val insightGenerator: GeminiInsightGenerator
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(YearMonth.now())
    private val selectedIndex = MutableStateFlow(0)
    private val insightText = MutableStateFlow<String?>(null)
    private val isGeneratingInsight = MutableStateFlow(false)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AnalyticsUiState> = combine(
        selectedMonth,
        selectedMonth.flatMapLatest { repository.observeMonthlyTransactions(it) },
        selectedIndex,
        insightText,
        isGeneratingInsight
    ) { month, transactions, activeIdx, insight, loadingInsight ->
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }
        val total = expenses.sumOf { it.amount }
        val totalIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val daysElapsed = if (month == YearMonth.now()) {
            LocalDate.now().dayOfMonth.coerceAtLeast(1)
        } else {
            month.lengthOfMonth()
        }
        val breakdowns = expenses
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
            totalIncome = totalIncome,
            dailyAverage = total / daysElapsed,
            breakdowns = breakdowns,
            selectedIndex = activeIdx.coerceIn(0, (breakdowns.size - 1).coerceAtLeast(0)),
            insightText = insight,
            isGeneratingInsight = loadingInsight
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AnalyticsUiState()
    )

    fun previousMonth() {
        selectedMonth.update { it.minusMonths(1) }
        selectedIndex.value = 0
        insightText.value = null
    }

    fun nextMonth() {
        selectedMonth.update { it.plusMonths(1) }
        selectedIndex.value = 0
        insightText.value = null
    }

    fun selectCategoryIndex(index: Int) {
        selectedIndex.value = index
    }

    fun generateInsight() {
        if (isGeneratingInsight.value) return
        viewModelScope.launch {
            isGeneratingInsight.value = true
            val month = selectedMonth.value
            val currentList = repository.observeMonthlyTransactions(month).first()
            val prevList = repository.observeMonthlyTransactions(month.minusMonths(1)).first()
            val apiKey = preferencesRepository.userPreferences.first().geminiApiKey
            insightText.value = insightGenerator.generateMonthlyInsight(
                monthLabel = formatYearMonth(month),
                currentTransactions = currentList,
                previousTransactions = prevList,
                apiKey = apiKey
            )
            isGeneratingInsight.value = false
        }
    }
}
