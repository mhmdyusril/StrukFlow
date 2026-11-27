package com.strukflow.core.database.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
    val geminiApiKey: String = "",
    val supabaseUrl: String = "",
    val supabaseAnonKey: String = "",
    val supabaseAccessToken: String = "",
    val supabaseUserId: String = "",
    val supabaseUserEmail: String = "",
    val lastSyncedAt: Long = 0L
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
    private val keySupabaseUserId = stringPreferencesKey("supabase_user_id")
    private val keySupabaseEmail = stringPreferencesKey("supabase_user_email")
    private val keyLastSyncedAt = longPreferencesKey("last_synced_at")

    val userPreferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            monthlyBudget = prefs[keyBudget] ?: UserPreferences.DEFAULT_MONTHLY_BUDGET,
            themeMode = prefs[keyTheme]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            geminiApiKey = prefs[keyGeminiApiKey].orEmpty(),
            supabaseUrl = prefs[keySupabaseUrl].orEmpty(),
            supabaseAnonKey = prefs[keySupabaseAnonKey].orEmpty(),
            supabaseAccessToken = prefs[keySupabaseToken].orEmpty(),
            supabaseUserId = prefs[keySupabaseUserId].orEmpty(),
            supabaseUserEmail = prefs[keySupabaseEmail].orEmpty(),
            lastSyncedAt = prefs[keyLastSyncedAt] ?: 0L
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

    suspend fun saveSupabaseSession(accessToken: String, userId: String, email: String) {
        context.dataStore.edit { prefs ->
            prefs[keySupabaseToken] = accessToken
            prefs[keySupabaseUserId] = userId
            prefs[keySupabaseEmail] = email
        }
    }

    suspend fun clearSupabaseSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(keySupabaseToken)
            prefs.remove(keySupabaseUserId)
            prefs.remove(keySupabaseEmail)
        }
    }

    suspend fun setLastSyncedAt(epochMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[keyLastSyncedAt] = epochMillis
        }
    }
}
