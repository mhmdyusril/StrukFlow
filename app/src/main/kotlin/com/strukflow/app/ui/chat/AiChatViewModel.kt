package com.strukflow.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.strukflow.app.chat.ChatMessage
import com.strukflow.app.chat.ChatRole
import com.strukflow.app.chat.FinanceContextBuilder
import com.strukflow.app.chat.GeminiFinanceChatClient
import com.strukflow.app.data.TransactionRepository
import com.strukflow.core.database.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject

data class AiChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val isSending: Boolean = false
)

@HiltViewModel
class AiChatViewModel @Inject constructor(
    private val repository: TransactionRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val chatClient: GeminiFinanceChatClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    fun onInputChange(value: String) {
        _uiState.update { it.copy(inputText = value) }
    }

    fun clearChat() {
        _uiState.update { it.copy(messages = emptyList()) }
    }

    fun sendQuickPrompt(prompt: String) {
        if (_uiState.value.isSending) return
        sendMessageInternal(prompt)
    }

    fun sendCurrentInput() {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty() || _uiState.value.isSending) return
        _uiState.update { it.copy(inputText = "") }
        sendMessageInternal(text)
    }

    private fun sendMessageInternal(userText: String) {
        val userMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = ChatRole.USER,
            text = userText
        )
        val updatedHistory = _uiState.value.messages + userMessage
        _uiState.update { it.copy(messages = updatedHistory, isSending = true) }

        viewModelScope.launch {
            val nowMonth = YearMonth.now()
            val prefs = preferencesRepository.userPreferences.first()
            val currentTx = repository.observeMonthlyTransactions(nowMonth).first()
            val prevTx = repository.observeMonthlyTransactions(nowMonth.minusMonths(1)).first()

            val contextPrompt = FinanceContextBuilder.buildContextPrompt(
                month = nowMonth,
                monthlyBudget = prefs.monthlyBudget,
                currentTransactions = currentTx,
                previousTransactions = prevTx
            )

            val replyText = chatClient.sendMessage(
                systemContext = contextPrompt,
                history = updatedHistory,
                apiKey = prefs.geminiApiKey
            )

            val aiMessage = ChatMessage(
                id = UUID.randomUUID().toString(),
                role = ChatRole.ASSISTANT,
                text = replyText
            )
            _uiState.update { state ->
                state.copy(
                    messages = state.messages + aiMessage,
                    isSending = false
                )
            }
        }
    }
}
