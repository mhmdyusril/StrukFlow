package com.strukflow.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.strukflow.app.data.TransactionRepository
import com.strukflow.core.database.preferences.UserPreferences
import com.strukflow.core.database.preferences.UserPreferencesRepository
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.Transaction
import com.strukflow.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class DailyBarPoint(
    val dayLabel: String,
    val totalAmount: Long,
    val isToday: Boolean
)

data class HomeUiState(
    val currentMonth: YearMonth = YearMonth.now(),
    val allTransactions: List<Transaction> = emptyList(),
    val filteredTransactions: List<Transaction> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: ExpenseCategory? = null,
    val totalSpent: Long = 0L,
    val totalIncome: Long = 0L,
    val monthlyBudget: Long = UserPreferences.DEFAULT_MONTHLY_BUDGET,
    val pendingSyncCount: Int = 0,
    val isSignedIn: Boolean = false,
    val last7Days: List<DailyBarPoint> = emptyList()
) {
    val remainingBudget: Long get() = (monthlyBudget - totalSpent).coerceAtLeast(0L)
    val netCashflow: Long get() = totalIncome - totalSpent
    val budgetProgress: Float get() = if (monthlyBudget > 0) (totalSpent.toFloat() / monthlyBudget).coerceIn(0f, 1f) else 0f
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: TransactionRepository,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val currentMonth = MutableStateFlow(YearMonth.now())
    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<ExpenseCategory?>(null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val baseData = combine(
        currentMonth,
        currentMonth.flatMapLatest { repository.observeMonthlyTransactions(it) },
        preferencesRepository.userPreferences,
        repository.observePendingSyncCount()
    ) { month, transactions, prefs, pendingCount ->
        Quad(month, transactions, prefs, pendingCount)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        baseData,
        searchQuery,
        selectedCategory
    ) { (month, transactions, prefs, pendingCount), query, category ->
        val trimmed = query.trim().lowercase()
        val filtered = transactions.filter { tx ->
            val matchesCat = category == null || tx.category == category
            val matchesQuery = trimmed.isEmpty() ||
                tx.merchantName.lowercase().contains(trimmed) ||
                tx.note.orEmpty().lowercase().contains(trimmed) ||
                tx.category.label.lowercase().contains(trimmed)
            matchesCat && matchesQuery
        }

        val expenseTransactions = transactions.filter { it.type == TransactionType.EXPENSE }
        val totalExpense = expenseTransactions.sumOf { it.amount }
        val totalIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }

        HomeUiState(
            currentMonth = month,
            allTransactions = transactions,
            filteredTransactions = filtered,
            searchQuery = query,
            selectedCategory = category,
            totalSpent = totalExpense,
            totalIncome = totalIncome,
            monthlyBudget = prefs.monthlyBudget,
            pendingSyncCount = pendingCount,
            isSignedIn = prefs.isSignedIn,
            last7Days = buildLast7Days(expenseTransactions)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun previousMonth() {
        currentMonth.update { it.minusMonths(1) }
    }

    fun nextMonth() {
        currentMonth.update { it.plusMonths(1) }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onCategoryFilterChange(category: ExpenseCategory?) {
        selectedCategory.value = if (selectedCategory.value == category) null else category
    }

    fun triggerSyncNow() {
        repository.triggerSyncNow()
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            repository.softDelete(id)
        }
    }

    fun restoreTransaction(id: String) {
        viewModelScope.launch {
            repository.restore(id)
        }
    }

    private fun buildLast7Days(transactions: List<Transaction>): List<DailyBarPoint> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val dayLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
        val groupedByDate = transactions.groupBy {
            Instant.ofEpochMilli(it.transactionDate).atZone(zone).toLocalDate()
        }
        return (6L downTo 0L).map { offset ->
            val date = today.minusDays(offset)
            val total = groupedByDate[date]?.sumOf { it.amount } ?: 0L
            DailyBarPoint(
                dayLabel = dayLabels[(date.dayOfWeek.value - 1) % 7],
                totalAmount = total,
                isToday = date == today
            )
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
