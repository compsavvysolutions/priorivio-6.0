package com.compsavvy.comprioz

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.compsavvy.comprioz.ui.AppRoot
import com.compsavvy.comprioz.ui.ComPrioZTheme
import com.compsavvy.comprioz.ui.MainViewModel

class MainActivity : FragmentActivity() {

    private val locked = mutableStateOf(true)
    private val sharedText = mutableStateOf<String?>(null)
    private var backgroundAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState != null) locked.value = savedInstanceState.getBoolean(KEY_LOCKED, true)
        handleShare(intent)

        setContent {
            val vm: MainViewModel = viewModel()
            val profile by vm.profile.collectAsStateWithLifecycle()
            ComPrioZTheme(profile?.theme ?: "SYSTEM") {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot(
                        vm = vm,
                        profile = profile,
                        locked = locked.value,
                        sharedText = sharedText.value,
                        onShareConsumed = { sharedText.value = null },
                        onUnlocked = { locked.value = false },
                        biometric = { onSuccess -> showBiometric(onSuccess) },
                    )
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_LOCKED, locked.value)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    override fun onStop() {
        super.onStop()
        backgroundAt = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        // Re-lock after one minute in the background.
        if (backgroundAt > 0 && System.currentTimeMillis() - backgroundAt > 60_000L) locked.value = true
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            sharedText.value = intent.getStringExtra(Intent.EXTRA_TEXT)
        }
    }

    private fun showBiometric(onSuccess: () -> Unit) {
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ComPrioZ")
            .setSubtitle("Use your fingerprint or face")
            .setNegativeButtonText("Use PIN or pattern")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build()
        prompt.authenticate(info)
    }

    companion object {
        private const val KEY_LOCKED = "locked"
    }
}
