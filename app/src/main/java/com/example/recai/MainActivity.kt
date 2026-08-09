package com.example.recai

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.recai.data.local.preferences.SettingsRepository
import com.example.recai.presentation.common.AppNavigation
import com.example.recai.theme.RecAITheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Stan bramki uwierzytelniania przy starcie aplikacji. */
private enum class AuthState { CHECKING, PROMPTING, GRANTED, DENIED }

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            RecAITheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // rememberSaveable, zeby zmiana konfiguracji nie kasowala
                    // udanego uwierzytelnienia i nie pokazywala promptu od nowa.
                    var authState by rememberSaveable { mutableStateOf(AuthState.CHECKING) }
                    // Licznik wymusza ponowne uruchomienie LaunchedEffect po "Sprobuj ponownie".
                    var attempt by rememberSaveable { mutableIntStateOf(0) }

                    LaunchedEffect(attempt) {
                        if (authState == AuthState.GRANTED) return@LaunchedEffect
                        authState = AuthState.CHECKING

                        val requireBiometrics = withContext(Dispatchers.IO) {
                            settingsRepository.getRequireBiometrics()
                        }
                        if (!requireBiometrics) {
                            authState = AuthState.GRANTED
                            return@LaunchedEffect
                        }

                        val manager = BiometricManager.from(this@MainActivity)
                        val canAuthenticate = manager.canAuthenticate(ALLOWED_AUTHENTICATORS)
                        if (canAuthenticate == BiometricManager.BIOMETRIC_SUCCESS) {
                            authState = AuthState.PROMPTING
                            showBiometricPrompt(
                                onSuccess = { authState = AuthState.GRANTED },
                                onFailure = { authState = AuthState.DENIED }
                            )
                        } else {
                            // Wczesniej ta galaz przepuszczala uzytkownika dalej
                            // ("isAuthenticated = true"), wiec wylaczenie odcisku
                            // w ustawieniach systemu calkowicie omijalo blokade.
                            // Teraz brak dostepnej metody uwierzytelnienia = brak dostepu.
                            authState = AuthState.DENIED
                        }
                    }

                    when (authState) {
                        AuthState.CHECKING, AuthState.PROMPTING -> LoadingGate()
                        AuthState.GRANTED -> AppNavigation()
                        AuthState.DENIED -> LockedGate(onRetry = { attempt++ })
                    }
                }
            }
        }
    }

    /**
     * Prompt biometryczny z fallbackiem do blokady ekranu (PIN/wzor/haslo).
     *
     * Zmiany wzgledem poprzedniej wersji:
     * - onAuthenticationFailed() (pojedyncza nieudana proba, np. mokry palec)
     *   NIE konczy juz sesji. Wczesniej pierwszy nietrafiony odcisk trwale
     *   blokowal aplikacje bez mozliwosci ponowienia.
     * - Bledy odwolywalne (przycisk Anuluj, uzytkownik wyszedl) sa rozrozniane
     *   od trwalych blokad (zbyt wiele prob).
     */
    private fun showBiometricPrompt(onSuccess: () -> Unit, onFailure: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFailure()
                }

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationFailed() {
                    // Celowo puste - system sam pokazuje komunikat i pozwala
                    // sprobowac ponownie w tym samym oknie.
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.biometric_title))
            .setSubtitle(getString(R.string.biometric_subtitle))
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .build()

        prompt.authenticate(promptInfo)
    }

    companion object {
        /**
         * BIOMETRIC_WEAK z fallbackiem do poswiadczen urzadzenia. Poprzednio
         * uzywano "BIOMETRIC_WEAK or BIOMETRIC_STRONG", co po zlozeniu bitow
         * i tak dawalo sam BIOMETRIC_WEAK, a prompt budowano bez
         * setAllowedAuthenticators - sprawdzenie i faktyczne okno mogly
         * dotyczyc innych metod.
         */
        private const val ALLOWED_AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }
}

@Composable
private fun LoadingGate() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun LockedGate(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.biometric_locked),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text(stringResource(R.string.biometric_retry))
        }
    }
}
