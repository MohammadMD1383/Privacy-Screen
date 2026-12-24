package com.example.service

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.doOnPreDraw
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.example.R
import com.example.data.BlurMode
import com.example.data.PrivacyPreferencesRepository
import com.example.data.PrivacySettings
import kotlinx.coroutines.launch

/**
 * An invisible host for Android's biometric prompt, which only an activity can show.
 *
 * The shield steps aside while the prompt is up. If the content was blurred, this activity keeps
 * the whole screen covered in the meantime.
 */
class BiometricUnlockActivity : FragmentActivity() {

    private var promptStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Never restore the prompt's fragments. A recreated activity starts over.
        super.onCreate(null)
        disableTransitions()

        if (!OverlayRuntimeState.state.value.isLocked) {
            finish()
            return
        }
        lifecycleScope.launch {
            val settings = PrivacyPreferencesRepository(applicationContext).getCurrentSettings()
            coverContent(settings)
            window.decorView.doOnPreDraw { view ->
                // Leaves time for this window to reach the screen before the shield clears.
                view.postDelayed({ showPrompt(settings) }, COVER_DELAY_MS)
            }
            window.decorView.invalidate()
        }
    }

    private fun coverContent(settings: PrivacySettings) {
        if (settings.blurMode == BlurMode.TRANSPARENT) {
            window.decorView.setBackgroundColor(Color.TRANSPARENT)
            return
        }
        val blur = ShieldWindows.isBlurAvailable(windowManager)
        if (blur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = settings.blurIntensityPx }
        }
        window.decorView.setBackgroundColor(ShieldWindows.frostColor(settings, blur))
    }

    private fun showPrompt(settings: PrivacySettings) {
        if (isFinishing || promptStarted) return
        if (!PrivacyLockService.beginPrompt(this)) {
            finish()
            return
        }
        promptStarted = true

        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    PrivacyLockService.onOwnerVerified(this@BiometricUnlockActivity)
                    finish()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val wantsPin = errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_LOCKOUT ||
                        errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT
                    if (wantsPin && settings.hasCustomPin) {
                        PrivacyLockService.switchToAppPin(this@BiometricUnlockActivity)
                    } else {
                        PrivacyLockService.endPrompt(this@BiometricUnlockActivity)
                    }
                    finish()
                }
            }
        )

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.bio_title))
            .setConfirmationRequired(!settings.seamlessBiometric)
            .apply {
                if (settings.hasCustomPin) {
                    setAllowedAuthenticators(BIOMETRIC_WEAK)
                    setNegativeButtonText(getString(R.string.bio_negative_pin))
                } else {
                    setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
                }
            }
            .build()

        runCatching { prompt.authenticate(info) }.onFailure {
            PrivacyLockService.fallBackFromPrompt(this)
            finish()
        }
    }

    override fun onStop() {
        super.onStop()
        // Something else came to the front, so the shield must return at once. Before Android 11
        // the phone's PIN screen is an activity of its own, and stopping is part of the flow.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !isChangingConfigurations) {
            finish()
            PrivacyLockService.endPrompt(this)
        }
    }

    override fun onDestroy() {
        PrivacyLockService.endPrompt(this)
        super.onDestroy()
    }

    override fun finish() {
        super.finish()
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

    private companion object {
        const val COVER_DELAY_MS = 60L
    }
}
