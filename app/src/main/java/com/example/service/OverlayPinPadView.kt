package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.PinSecurityManager
import com.example.ui.components.MAX_PIN_LENGTH
import com.example.ui.components.PinMessage
import com.example.ui.components.fa
import com.example.ui.overlay.OverlayComposeHost
import com.example.ui.overlay.UnlockPanel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The PIN pad (and the no-security unlock dialog) shown inside the overlay window, without
 * launching an activity. This class checks the PIN; [UnlockPanel] draws it.
 */
@SuppressLint("ViewConstructor")
class OverlayPinPadView(
    context: Context,
    private val scope: CoroutineScope,
    private val storedPinHash: String,
    private val hasBiometricOption: Boolean,
    private val isEmergencyNoSecurityMode: Boolean,
    private val onUnlocked: () -> Unit,
    private val onRequestBiometric: () -> Unit,
    private val onDismiss: () -> Unit
) : OverlayComposeHost(context, fillsParent = true) {

    private var entered by mutableStateOf("")
    private var message by mutableStateOf(PROMPT)
    private var checking by mutableStateOf(false)
    private var unlocked by mutableStateOf(false)
    private var errors = 0

    init {
        isClickable = true
        isFocusable = true
    }

    @Composable
    override fun Content() {
        UnlockPanel(
            pinLength = entered.length,
            message = message,
            checking = checking,
            unlocked = unlocked,
            showKeypad = !isEmergencyNoSecurityMode,
            showBiometric = hasBiometricOption && !isEmergencyNoSecurityMode,
            onDigit = ::addDigit,
            onBackspace = {
                entered = entered.dropLast(1)
                message = PROMPT
            },
            onSubmit = ::submit,
            onUnlockWithoutPin = ::finishUnlocked,
            onBiometric = onRequestBiometric,
            onDismiss = onDismiss
        )
    }

    private fun addDigit(digit: Char) {
        if (checking || unlocked || isLockedOut()) return
        if (entered.length < MAX_PIN_LENGTH) entered += digit
        message = PROMPT
    }

    private fun submit() {
        if (checking || unlocked || isLockedOut()) return
        val candidate = entered
        if (!PinSecurityManager.isValidPinFormat(candidate)) {
            showError("رمز باید ۴ تا ۸ رقم باشد.")
            return
        }
        checking = true
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                PinSecurityManager.verifyPin(candidate, storedPinHash)
            }
            checking = false
            entered = ""
            if (ok) {
                finishUnlocked()
            } else if (OverlayRuntimeState.recordFailedPinAttempt() > 0L) {
                errors++
                countDownLockout()
            } else {
                showError("رمز درست نبود. دوباره امتحان کنید.")
            }
        }
    }

    private fun finishUnlocked() {
        if (unlocked) return
        unlocked = true
        scope.launch {
            // Long enough to see the padlock open.
            delay(UNLOCK_ANIMATION_MS)
            onUnlocked()
        }
    }

    private fun isLockedOut(): Boolean {
        if (OverlayRuntimeState.remainingPinLockoutSeconds() <= 0L) return false
        countDownLockout()
        return true
    }

    private var countingDown = false

    private fun countDownLockout() {
        if (countingDown) return
        countingDown = true
        scope.launch {
            var left = OverlayRuntimeState.remainingPinLockoutSeconds()
            while (left > 0L && isAttachedToWindow) {
                message = PinMessage(
                    "رمز چند بار اشتباه بود. ${left.toInt().fa()} ثانیه صبر کنید.",
                    isError = true,
                    errorCount = errors
                )
                delay(1_000L)
                left = OverlayRuntimeState.remainingPinLockoutSeconds()
            }
            countingDown = false
            message = PROMPT
        }
    }

    private fun showError(text: String) {
        errors++
        message = PinMessage(text, isError = true, errorCount = errors)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Closing and reopening the pad must not hide a lockout that is still running.
        isLockedOut()
    }

    private companion object {
        const val UNLOCK_ANIMATION_MS = 420L
        val PROMPT = PinMessage("رمز برنامه را وارد کنید.")
    }
}
