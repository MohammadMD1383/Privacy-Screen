package com.example.service

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.example.R
import com.example.data.PrivacyPreferencesRepository
import com.example.data.PrivacySettings
import kotlinx.coroutines.launch

/**
 * Transparent, dim-free, zero-animation FragmentActivity that invokes Android's hardware
 * BiometricPrompt seamlessly (with setConfirmationRequired(false) for instant unlock)
 * and falls back gracefully to Device Credential or the in-overlay frosted PIN pad.
 */
class BiometricUnlockActivity : FragmentActivity() {

    companion object {
        const val EXTRA_COLLAPSE_ONLY = "extra_collapse_only"
    }

    private var promptLaunched = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableTransitions()

        if (intent.getBooleanExtra(EXTRA_COLLAPSE_ONLY, false)) {
            finishSilently()
            return
        }

        if (!OverlayRuntimeState.state.value.isLocked) {
            finishSilently()
            return
        }

        if (!promptLaunched) {
            promptLaunched = true
            lifecycleScope.launch {
                val repo = PrivacyPreferencesRepository(applicationContext)
                val settings = repo.getCurrentSettings()
                startAuthenticationFlow(settings)
            }
        }
    }

    private fun startAuthenticationFlow(settings: PrivacySettings) {
        val biometricManager = BiometricManager.from(this)
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

        val canUseStrongOrWeakBio = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS

        val isDeviceSecure = keyguardManager.isDeviceSecure

        // Case 1: Neither biometrics nor device lock is enrolled -> use App PIN or safe unlock fallback
        if (!canUseStrongOrWeakBio && !isDeviceSecure) {
            if (settings.hasCustomPin) {
                PrivacyOverlayService.requestInOverlayPinPad(
                    context = this,
                    hasBiometric = false,
                    emergencyNoSecurity = false
                )
            } else {
                PrivacyOverlayService.requestInOverlayPinPad(
                    context = this,
                    hasBiometric = false,
                    emergencyNoSecurity = true
                )
            }
            finishSilently()
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val token = OverlayRuntimeState.getCurrentToken()
                    if (token != null) {
                        PrivacyOverlayService.sendVerifiedUnlock(applicationContext, token)
                    }
                    finishSilently()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON && settings.hasCustomPin) {
                        PrivacyOverlayService.requestInOverlayPinPad(
                            context = applicationContext,
                            hasBiometric = canUseStrongOrWeakBio || isDeviceSecure,
                            emergencyNoSecurity = false
                        )
                    }
                    finishSilently()
                }

                override fun onAuthenticationFailed() {
                    // Keep prompt open for retry
                }
            }
        )

        val promptInfoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.bio_title))
            .setSubtitle(getString(R.string.bio_subtitle))
            .setConfirmationRequired(!settings.seamlessBiometric)

        if (canUseStrongOrWeakBio && settings.hasCustomPin) {
            // Biometric first, with one-tap switch to the sleek in-overlay App PIN pad
            promptInfoBuilder
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
                .setNegativeButtonText(getString(R.string.bio_negative_pin))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // API 30+: Biometric (fingerprint/face) + OS Device Credential (PIN/Pattern/Password)
            promptInfoBuilder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            // API 24-29: Biometric + legacy device credential flag
            @Suppress("DEPRECATION")
            promptInfoBuilder.setDeviceCredentialAllowed(true)
        }

        runCatching {
            prompt.authenticate(promptInfoBuilder.build())
        }.onFailure {
            PrivacyOverlayService.requestInOverlayPinPad(
                context = applicationContext,
                hasBiometric = false,
                emergencyNoSecurity = !settings.hasCustomPin
            )
            finishSilently()
        }
    }

    private fun finishSilently() {
        finish()
        disableTransitions()
    }

    private fun disableTransitions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
