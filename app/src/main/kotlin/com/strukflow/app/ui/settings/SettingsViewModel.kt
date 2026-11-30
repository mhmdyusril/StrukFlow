package com.strukflow.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.strukflow.app.BuildConfig
import com.strukflow.app.data.TransactionRepository
import com.strukflow.app.export.CsvExporter
import com.strukflow.app.sync.SupabaseSyncClient
import com.strukflow.app.update.AppUpdateChecker
import com.strukflow.app.update.AvailableUpdate
import com.strukflow.core.database.preferences.UserPreferences
import com.strukflow.core.database.preferences.UserPreferencesRepository
import com.strukflow.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val monthlyBudget: Long = UserPreferences.DEFAULT_MONTHLY_BUDGET,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val geminiApiKey: String = "",
    val supabaseUrl: String = "",
    val supabaseAnonKey: String = "",
    val isSupabaseConfigured: Boolean = false,
    val isSignedIn: Boolean = false,
    val userEmail: String = "",
    val lastSyncedAt: Long = 0L,
    val biometricLockEnabled: Boolean = false,
    val budgetAlertsEnabled: Boolean = true,
    val pendingSyncCount: Int = 0,
    val isAuthLoading: Boolean = false,
    val statusMessage: String? = null,
    val availableUpdate: AvailableUpdate? = null,
    val currentVersion: String = BuildConfig.VERSION_NAME
) {
    val hasGeminiKey: Boolean get() = geminiApiKey.isNotBlank()
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    private val transactionRepository: TransactionRepository,
    private val supabaseClient: SupabaseSyncClient,
    private val updateChecker: AppUpdateChecker
) : ViewModel() {

    private val isAuthLoading = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val availableUpdate = MutableStateFlow<AvailableUpdate?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.userPreferences,
        transactionRepository.observePendingSyncCount(),
        isAuthLoading,
        statusMessage,
        availableUpdate
    ) { prefs, pendingCount, loading, message, update ->
        SettingsUiState(
            monthlyBudget = prefs.monthlyBudget,
            themeMode = prefs.themeMode,
            geminiApiKey = prefs.geminiApiKey,
            supabaseUrl = prefs.supabaseUrl,
            supabaseAnonKey = prefs.supabaseAnonKey,
            isSupabaseConfigured = prefs.isSupabaseConfigured,
            isSignedIn = prefs.isSignedIn,
            userEmail = prefs.supabaseUserEmail,
            lastSyncedAt = prefs.lastSyncedAt,
            biometricLockEnabled = prefs.biometricLockEnabled,
            budgetAlertsEnabled = prefs.budgetAlertsEnabled,
            pendingSyncCount = pendingCount,
            isAuthLoading = loading,
            statusMessage = message,
            availableUpdate = update
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun checkForUpdates() {
        viewModelScope.launch {
            statusMessage.value = "Memeriksa pembaruan..."
            val update = updateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
            if (update != null) {
                availableUpdate.value = update
                statusMessage.value = null
            } else {
                statusMessage.value = "StrukFlow v${BuildConfig.VERSION_NAME} sudah versi terbaru."
            }
        }
    }

    fun dismissUpdateDialog() {
        availableUpdate.value = null
    }

    fun updateBudget(amount: Long) {
        viewModelScope.launch { preferencesRepository.setMonthlyBudget(amount) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun updateGeminiApiKey(apiKey: String) {
        viewModelScope.launch { preferencesRepository.setGeminiApiKey(apiKey) }
    }

    fun updateBiometricLock(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBiometricLockEnabled(enabled) }
    }

    fun updateBudgetAlerts(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBudgetAlertsEnabled(enabled) }
    }

    fun updateSupabaseConfig(url: String, anonKey: String) {
        viewModelScope.launch {
            preferencesRepository.setSupabaseConfig(url, anonKey)
            statusMessage.value = "Konfigurasi Supabase tersimpan."
        }
    }

    fun authenticate(email: String, password: String, isSignUp: Boolean) {
        if (email.isBlank() || password.length < 6) {
            statusMessage.value = "Email valid dan password minimal 6 karakter."
            return
        }
        viewModelScope.launch {
            val prefs = preferencesRepository.userPreferences.first()
            if (!prefs.isSupabaseConfigured) {
                statusMessage.value = "Atur URL & Anon Key Supabase dulu."
                return@launch
            }
            isAuthLoading.value = true
            runCatching {
                if (isSignUp) {
                    supabaseClient.signUp(prefs.supabaseUrl, prefs.supabaseAnonKey, email, password)
                } else {
                    supabaseClient.signIn(prefs.supabaseUrl, prefs.supabaseAnonKey, email, password)
                }
            }.onSuccess { session ->
                preferencesRepository.saveSupabaseSession(
                    accessToken = session.accessToken,
                    refreshToken = session.refreshToken,
                    userId = session.userId,
                    email = session.email
                )
                transactionRepository.triggerSyncNow()
                statusMessage.value = "Masuk sebagai ${session.email}. Sinkronisasi dimulai."
            }.onFailure { err ->
                statusMessage.value = err.message ?: "Autentikasi gagal."
            }
            isAuthLoading.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            preferencesRepository.clearSupabaseSession()
            statusMessage.value = "Keluar dari akun cloud. Data lokal tetap aman."
        }
    }

    fun syncNow() {
        val current = uiState.value
        if (!current.isSignedIn) {
            statusMessage.value = "Masuk ke akun Supabase dulu untuk sinkronisasi cloud."
            return
        }
        transactionRepository.triggerSyncNow()
        statusMessage.value = "Sinkronisasi dijadwalkan di background."
    }

    fun exportCsv(context: Context) {
        viewModelScope.launch {
            val list = transactionRepository.getAllActiveOnce()
            if (list.isEmpty()) {
                statusMessage.value = "Belum ada transaksi untuk diekspor."
            } else {
                CsvExporter.exportAndShare(context, list)
            }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}
