package com.example.recai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.recai.theme.RecAITheme
import com.example.recai.presentation.settings.SettingsScreen
import dagger.hilt.android.AndroidEntryPoint

import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.example.recai.data.local.preferences.SettingsRepository
import javax.inject.Inject
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    
    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            com.example.recai.theme.RecAITheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var isAuthenticated by remember { mutableStateOf(false) }
                    var authAttempted by remember { mutableStateOf(false) }
                    var isChecking by remember { mutableStateOf(true) }

                    LaunchedEffect(Unit) {
                        val requireBiometrics = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            settingsRepository.getRequireBiometrics()
                        }

                        if (requireBiometrics) {
                            val biometricManager = androidx.biometric.BiometricManager.from(this@MainActivity)
                            val canAuthenticate = biometricManager.canAuthenticate(
                                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
                            )
                            if (canAuthenticate == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS) {
                                showBiometricPrompt { success ->
                                    isAuthenticated = success
                                    authAttempted = true
                                    isChecking = false
                                }
                            } else {
                                // Biometria wyłączona w systemie lub niedostępna - pomijamy blokadę
                                isAuthenticated = true
                                authAttempted = true
                                isChecking = false
                            }
                        } else {
                            isAuthenticated = true
                            authAttempted = true
                            isChecking = false
                        }
                    }

                    if (isChecking) {
                        Box(contentAlignment = androidx.compose.ui.Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            androidx.compose.material3.CircularProgressIndicator()
                        }
                    } else if (isAuthenticated) {
                        com.example.recai.presentation.common.AppNavigation()
                    } else if (authAttempted) {
                        // Nie udało się zalogować odciskiem
                        Box(contentAlignment = androidx.compose.ui.Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            androidx.compose.material3.Text("Dostęp zablokowany. Wymagane uwierzytelnienie.")
                        }
                    }
                }
            }
        }
    }

    private fun showBiometricPrompt(onResult: (Boolean) -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = BiometricPrompt(this, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onResult(false)
                }

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onResult(true)
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onResult(false)
                }
            })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Odblokuj RecAI")
            .setSubtitle("Zaloguj się przy użyciu danych biometrycznych")
            .setNegativeButtonText("Anuluj")
            .build()

        biometricPrompt.authenticate(promptInfo)
    }
}
