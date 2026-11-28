package com.strukflow.app.ui.addedit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.strukflow.app.data.TransactionRepository
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddEditUiState(
    val transactionId: String? = null,
    val merchantName: String = "",
    val amountInput: String = "",
    val type: TransactionType = TransactionType.EXPENSE,
    val category: ExpenseCategory = ExpenseCategory.FOOD,
    val note: String = "",
    val transactionDate: Long = System.currentTimeMillis(),
    val errorMessage: String? = null,
    val isSaved: Boolean = false
) {
    val isEditing: Boolean get() = transactionId != null
}

@HiltViewModel
class AddEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: TransactionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddEditUiState())
    val uiState: StateFlow<AddEditUiState> = _uiState.asStateFlow()

    init {
        val editId = savedStateHandle.get<String>("transactionId")
        if (!editId.isNullOrBlank()) {
            viewModelScope.launch {
                repository.getById(editId)?.let { tx ->
                    _uiState.update {
                        it.copy(
                            transactionId = tx.id,
                            merchantName = tx.merchantName,
                            amountInput = tx.amount.toString(),
                            type = tx.type,
                            category = tx.category,
                            note = tx.note.orEmpty(),
                            transactionDate = tx.transactionDate
                        )
                    }
                }
            }
        }
    }

    fun onMerchantChange(value: String) {
        _uiState.update { it.copy(merchantName = value, errorMessage = null) }
    }

    fun onAmountChange(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(12)
        _uiState.update { it.copy(amountInput = digitsOnly, errorMessage = null) }
    }

    fun onTypeSelect(type: TransactionType) {
        _uiState.update { it.copy(type = type) }
    }

    fun onCategorySelect(category: ExpenseCategory) {
        _uiState.update { it.copy(category = category) }
    }

    fun onDateSelect(epochMillis: Long) {
        _uiState.update { it.copy(transactionDate = epochMillis) }
    }

    fun onNoteChange(value: String) {
        _uiState.update { it.copy(note = value) }
    }

    fun save() {
        val current = _uiState.value
        val merchant = current.merchantName.trim()
        val amount = current.amountInput.toLongOrNull() ?: 0L

        if (merchant.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Nama merchant / sumber wajib diisi.") }
            return
        }
        if (amount <= 0L) {
            _uiState.update { it.copy(errorMessage = "Nominal harus lebih dari Rp 0.") }
            return
        }

        viewModelScope.launch {
            repository.saveTransaction(
                id = current.transactionId,
                merchantName = merchant,
                amount = amount,
                type = current.type,
                category = current.category,
                transactionDate = current.transactionDate,
                note = current.note
            )
            _uiState.update { it.copy(isSaved = true) }
        }
    }
}
