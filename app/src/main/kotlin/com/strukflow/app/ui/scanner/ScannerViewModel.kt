package com.strukflow.app.ui.scanner

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.strukflow.app.data.TransactionRepository
import com.strukflow.app.scanner.GeminiReceiptParser
import com.strukflow.app.scanner.ParsedReceipt
import com.strukflow.app.scanner.ReceiptOcrProcessor
import com.strukflow.core.database.preferences.UserPreferencesRepository
import com.strukflow.core.model.ExpenseCategory
import com.strukflow.core.model.ReceiptLineItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

sealed interface ScannerStage {
    data object Camera : ScannerStage
    data object Processing : ScannerStage
    data class Review(val parsed: ParsedReceipt) : ScannerStage
}

data class ScannerUiState(
    val stage: ScannerStage = ScannerStage.Camera,
    val flashEnabled: Boolean = false,
    val hasGeminiKey: Boolean = false,
    val merchantName: String = "",
    val amountInput: String = "",
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val transactionDate: Long = System.currentTimeMillis(),
    val editableItems: List<ReceiptLineItem> = emptyList(),
    val note: String = "",
    val errorMessage: String? = null,
    val isSaved: Boolean = false
)

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val ocrProcessor: ReceiptOcrProcessor,
    private val geminiParser: GeminiReceiptParser,
    private val transactionRepository: TransactionRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.userPreferences.first()
            _uiState.update { it.copy(hasGeminiKey = prefs.geminiApiKey.isNotBlank()) }
        }
    }

    fun toggleFlash() {
        _uiState.update { it.copy(flashEnabled = !it.flashEnabled) }
    }

    fun processImageUri(uri: Uri, localFilePath: String? = null) {
        _uiState.update { it.copy(stage = ScannerStage.Processing, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                val rawText = ocrProcessor.extractText(uri)
                if (rawText.isBlank()) {
                    error("Teks tidak terbaca pada foto. Pastikan struk terang dan fokus.")
                }
                val apiKey = preferencesRepository.userPreferences.first().geminiApiKey
                geminiParser.parseWithFallback(
                    rawText = rawText,
                    apiKey = apiKey,
                    receiptLocalPath = localFilePath ?: uri.toString()
                )
            }.onSuccess { parsed ->
                _uiState.update {
                    it.copy(
                        stage = ScannerStage.Review(parsed),
                        merchantName = parsed.merchantName,
                        amountInput = if (parsed.amount > 0L) parsed.amount.toString() else "",
                        category = parsed.category,
                        transactionDate = System.currentTimeMillis(),
                        editableItems = parsed.items,
                        note = "",
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        stage = ScannerStage.Camera,
                        errorMessage = err.message ?: "Gagal membaca struk. Silakan coba lagi."
                    )
                }
            }
        }
    }

    fun retake() {
        _uiState.update {
            it.copy(
                stage = ScannerStage.Camera,
                errorMessage = null
            )
        }
    }

    fun onMerchantChange(value: String) {
        _uiState.update { it.copy(merchantName = value, errorMessage = null) }
    }

    fun onAmountChange(value: String) {
        _uiState.update { it.copy(amountInput = value.filter(Char::isDigit).take(12), errorMessage = null) }
    }

    fun onCategorySelect(category: ExpenseCategory) {
        _uiState.update { it.copy(category = category) }
    }

    fun onDateSelect(epochMillis: Long) {
        _uiState.update { it.copy(transactionDate = epochMillis) }
    }

    fun removeItemAt(index: Int) {
        _uiState.update { state ->
            if (index !in state.editableItems.indices) state
            else state.copy(editableItems = state.editableItems.toMutableList().apply { removeAt(index) })
        }
    }

    fun addItem(name: String, price: Long) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || price <= 0L) return
        _uiState.update { state ->
            state.copy(editableItems = state.editableItems + ReceiptLineItem(name = cleanName, price = price))
        }
    }

    fun onNoteChange(value: String) {
        _uiState.update { it.copy(note = value) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun saveReviewedReceipt() {
        val current = _uiState.value
        val merchant = current.merchantName.trim()
        val amount = current.amountInput.toLongOrNull() ?: 0L
        if (merchant.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Nama merchant wajib diisi.") }
            return
        }
        if (amount <= 0L) {
            _uiState.update { it.copy(errorMessage = "Nominal harus lebih dari Rp 0.") }
            return
        }

        val parsed = (current.stage as? ScannerStage.Review)?.parsed
        val itemsJson = current.editableItems.takeIf { it.isNotEmpty() }?.let { Json.encodeToString(it) }

        viewModelScope.launch {
            transactionRepository.saveTransaction(
                merchantName = merchant,
                amount = amount,
                category = current.category,
                transactionDate = current.transactionDate,
                itemsJson = itemsJson,
                note = current.note,
                receiptLocalPath = parsed?.receiptLocalPath
            )
            _uiState.update { it.copy(isSaved = true) }
        }
    }
}
