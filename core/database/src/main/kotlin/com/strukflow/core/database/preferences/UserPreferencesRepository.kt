package com.strukflow.core.database.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.strukflow.core.database.BuildConfig
import com.strukflow.core.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "strukflow_prefs")

data class UserPreferences(
    val monthlyBudget: Long = DEFAULT_MONTHLY_BUDGET,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val geminiApiKey: String = BuildConfig.DEFAULT_GEMINI_API_KEY,
    val supabaseUrl: String = BuildConfig.DEFAULT_SUPABASE_URL,
    val supabaseAnonKey: String = BuildConfig.DEFAULT_SUPABASE_ANON_KEY,
    val supabaseAccessToken: String = "",
    val supabaseRefreshToken: String = "",
    val supabaseUserId: String = "",
    val supabaseUserEmail: String = "",
    val lastSyncedAt: Long = 0L,
    val biometricLockEnabled: Boolean = false,
    val budgetAlertsEnabled: Boolean = true,
    val lastAlertMonthKey: String = "",
    val lastAlertThreshold: Int = 0
) {
    val isSupabaseConfigured: Boolean
        get() = supabaseUrl.isNotBlank() && supabaseAnonKey.isNotBlank()

    val isSignedIn: Boolean
        get() = isSupabaseConfigured && supabaseAccessToken.isNotBlank() && supabaseUserId.isNotBlank()

    companion object {
        const val DEFAULT_MONTHLY_BUDGET = 3_500_000L
    }
}

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val keyBudget = longPreferencesKey("monthly_budget")
    private val keyTheme = stringPreferencesKey("theme_mode")
    private val keyGeminiApiKey = stringPreferencesKey("gemini_api_key")
    private val keySupabaseUrl = stringPreferencesKey("supabase_url")
    private val keySupabaseAnonKey = stringPreferencesKey("supabase_anon_key")
    private val keySupabaseToken = stringPreferencesKey("supabase_access_token")
    private val keySupabaseRefreshToken = stringPreferencesKey("supabase_refresh_token")
    private val keySupabaseUserId = stringPreferencesKey("supabase_user_id")
    private val keySupabaseEmail = stringPreferencesKey("supabase_user_email")
    private val keyLastSyncedAt = longPreferencesKey("last_synced_at")
    private val keyBiometricLock = booleanPreferencesKey("biometric_lock_enabled")
    private val keyBudgetAlerts = booleanPreferencesKey("budget_alerts_enabled")
    private val keyLastAlertMonth = stringPreferencesKey("last_alert_month")
    private val keyLastAlertThreshold = intPreferencesKey("last_alert_threshold")

    val userPreferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            monthlyBudget = prefs[keyBudget] ?: UserPreferences.DEFAULT_MONTHLY_BUDGET,
            themeMode = prefs[keyTheme]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            geminiApiKey = prefs[keyGeminiApiKey]?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_GEMINI_API_KEY,
            supabaseUrl = prefs[keySupabaseUrl]?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_SUPABASE_URL,
            supabaseAnonKey = prefs[keySupabaseAnonKey]?.takeIf { it.isNotBlank() } ?: BuildConfig.DEFAULT_SUPABASE_ANON_KEY,
            supabaseAccessToken = prefs[keySupabaseToken].orEmpty(),
            supabaseRefreshToken = prefs[keySupabaseRefreshToken].orEmpty(),
            supabaseUserId = prefs[keySupabaseUserId].orEmpty(),
            supabaseUserEmail = prefs[keySupabaseEmail].orEmpty(),
            lastSyncedAt = prefs[keyLastSyncedAt] ?: 0L,
            biometricLockEnabled = prefs[keyBiometricLock] ?: false,
            budgetAlertsEnabled = prefs[keyBudgetAlerts] ?: true,
            lastAlertMonthKey = prefs[keyLastAlertMonth].orEmpty(),
            lastAlertThreshold = prefs[keyLastAlertThreshold] ?: 0
        )
    }

    suspend fun setMonthlyBudget(amount: Long) {
        context.dataStore.edit { prefs ->
            prefs[keyBudget] = amount.coerceAtLeast(100_000L)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[keyTheme] = mode.name
        }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        context.dataStore.edit { prefs ->
            prefs[keyGeminiApiKey] = apiKey.trim()
        }
    }

    suspend fun setSupabaseConfig(url: String, anonKey: String) {
        val cleanUrl = url.trim()
            .removeSuffix("/")
            .removeSuffix("/rest/v1")
            .removeSuffix("/auth/v1")
            .removeSuffix("/")
        context.dataStore.edit { prefs ->
            prefs[keySupabaseUrl] = cleanUrl
            prefs[keySupabaseAnonKey] = anonKey.trim()
        }
    }

    suspend fun saveSupabaseSession(
        accessToken: String,
        refreshToken: String,
        userId: String,
        email: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[keySupabaseToken] = accessToken
            prefs[keySupabaseRefreshToken] = refreshToken
            prefs[keySupabaseUserId] = userId
            prefs[keySupabaseEmail] = email
        }
    }

    suspend fun clearSupabaseSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(keySupabaseToken)
            prefs.remove(keySupabaseRefreshToken)
            prefs.remove(keySupabaseUserId)
            prefs.remove(keySupabaseEmail)
        }
    }

    suspend fun setLastSyncedAt(epochMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[keyLastSyncedAt] = epochMillis
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[keyBiometricLock] = enabled
        }
    }

    suspend fun setBudgetAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[keyBudgetAlerts] = enabled
        }
    }

    suspend fun markBudgetAlertSent(monthKey: String, threshold: Int) {
        context.dataStore.edit { prefs ->
            prefs[keyLastAlertMonth] = monthKey
            prefs[keyLastAlertThreshold] = threshold
        }
    }
}
