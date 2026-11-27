package com.strukflow.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.strukflow.app.data.TransactionRepository
import com.strukflow.core.database.preferences.UserPreferences
import com.strukflow.core.database.preferences.UserPreferencesRepository
import com.strukflow.core.model.Transaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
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
    val transactions: List<Transaction> = emptyList(),
    val totalSpent: Long = 0L,
    val monthlyBudget: Long = UserPreferences.DEFAULT_MONTHLY_BUDGET,
    val pendingSyncCount: Int = 0,
    val last7Days: List<DailyBarPoint> = emptyList()
) {
    val remainingBudget: Long get() = (monthlyBudget - totalSpent).coerceAtLeast(0L)
    val budgetProgress: Float get() = if (monthlyBudget > 0) (totalSpent.toFloat() / monthlyBudget).coerceIn(0f, 1f) else 0f
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: TransactionRepository,
    preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val currentMonth = MutableStateFlow(YearMonth.now())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = combine(
        currentMonth,
        currentMonth.flatMapLatest { repository.observeMonthlyTransactions(it) },
        preferencesRepository.userPreferences,
        repository.observePendingSyncCount()
    ) { month, transactions, prefs, pendingCount ->
        HomeUiState(
            currentMonth = month,
            transactions = transactions,
            totalSpent = transactions.sumOf { it.amount },
            monthlyBudget = prefs.monthlyBudget,
            pendingSyncCount = pendingCount,
            last7Days = buildLast7Days(transactions)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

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
}
