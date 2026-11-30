package com.strukflow.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.strukflow.app.ui.navigation.StrukFlowNavRoot
import com.strukflow.app.update.AppUpdateChecker
import com.strukflow.app.update.AvailableUpdate
import com.strukflow.core.database.preferences.UserPreferences
import com.strukflow.core.database.preferences.UserPreferencesRepository
import com.strukflow.core.ui.theme.StrukFlowTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var appUpdateChecker: AppUpdateChecker

    private var openScannerRequested by mutableStateOf(false)
    private var isUnlocked by mutableStateOf(false)
    private var biometricError by mutableStateOf<String?>(null)
    private var availableUpdate by mutableStateOf<AvailableUpdate?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openScannerRequested = intent?.getBooleanExtra(EXTRA_OPEN_SCANNER, false) == true
        enableEdgeToEdge()
        setContent {
            val prefs by preferencesRepository.userPreferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            val needsLock = prefs.biometricLockEnabled && !isUnlocked

            LaunchedEffect(needsLock) {
                if (needsLock) {
                    launchBiometricPrompt()
                }
            }

            LaunchedEffect(Unit) {
                availableUpdate = appUpdateChecker.checkLatestRelease(BuildConfig.VERSION_NAME)
            }

            StrukFlowTheme(themeMode = prefs.themeMode) {
                if (needsLock) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Fingerprint,
                            contentDescription = "Kunci Biometrik",
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "StrukFlow Terkunci",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = biometricError ?: "Verifikasi sidik jari atau kunci layar untuk membuka catatan keuanganmu.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { launchBiometricPrompt() },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Buka Kunci")
                        }
                    }
                } else {
                    StrukFlowNavRoot(
                        openScannerOnStart = openScannerRequested,
                        onScannerDeepLinkConsumed = { openScannerRequested = false }
                    )

                    availableUpdate?.let { update ->
                        AlertDialog(
                            onDismissRequest = { availableUpdate = null },
                            title = { Text("StrukFlow v${update.versionName} Tersedia") },
                            text = { Text(update.releaseNotes) },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        availableUpdate = null
                                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl)))
                                    }
                                ) { Text("Unduh Update") }
                            },
                            dismissButton = {
                                TextButton(onClick = { availableUpdate = null }) { Text("Nanti") }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_SCANNER, false)) {
            openScannerRequested = true
        }
    }

    private fun launchBiometricPrompt() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        val canAuth = BiometricManager.from(this).canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            isUnlocked = true
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    biometricError = null
                    isUnlocked = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    biometricError = errString.toString()
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Buka StrukFlow")
            .setSubtitle("Gunakan sidik jari atau kunci perangkat")
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(info)
    }

    companion object {
        const val EXTRA_OPEN_SCANNER = "extra_open_scanner"
    }
}
