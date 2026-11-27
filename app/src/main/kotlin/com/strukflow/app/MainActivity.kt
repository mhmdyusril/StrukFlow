package com.strukflow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.strukflow.app.ui.navigation.StrukFlowNavRoot
import com.strukflow.core.database.preferences.UserPreferences
import com.strukflow.core.database.preferences.UserPreferencesRepository
import com.strukflow.core.ui.theme.StrukFlowTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by preferencesRepository.userPreferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            StrukFlowTheme(themeMode = prefs.themeMode) {
                StrukFlowNavRoot()
            }
        }
    }
}
