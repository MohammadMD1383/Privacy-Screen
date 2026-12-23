package com.example.service

import com.example.data.BlurMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.SecureRandom

data class OverlayRuntimeSnapshot(
    val isLocked: Boolean = false,
    val lockedSinceEpochMs: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val remainingSeconds: Long? = null,
    val activeBlurMode: BlurMode = BlurMode.TRANSPARENT,
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilEpochMs: Long = 0L
)

/**
 * In-process reactive state & cryptographic session token linking PrivacyOverlayService,
 * PrivacyTileService, BiometricUnlockActivity, and the Compose UI.
 */
object OverlayRuntimeState {
    private val _state = MutableStateFlow(OverlayRuntimeSnapshot())
    val state: StateFlow<OverlayRuntimeSnapshot> = _state.asStateFlow()

    @Volatile
    private var activeUnlockToken: String? = null

    private val secureRandom = SecureRandom()

    fun issueSessionToken(): String {
        val bytes = ByteArray(24)
        secureRandom.nextBytes(bytes)
        val token = bytes.joinToString("") { "%02x".format(it) }
        activeUnlockToken = token
        return token
    }

    fun getCurrentToken(): String? = activeUnlockToken

    fun consumeAndVerifyToken(candidate: String?): Boolean {
        val current = activeUnlockToken ?: return false
        if (candidate.isNullOrBlank() || candidate != current) return false
        activeUnlockToken = null
        return true
    }

    fun markLocked(blurMode: BlurMode, totalTimeoutSeconds: Long?) {
        issueSessionToken()
        _state.value = OverlayRuntimeSnapshot(
            isLocked = true,
            lockedSinceEpochMs = System.currentTimeMillis(),
            elapsedSeconds = 0L,
            remainingSeconds = totalTimeoutSeconds,
            activeBlurMode = blurMode,
            failedPinAttempts = 0,
            pinLockoutUntilEpochMs = 0L
        )
    }

    fun tick(elapsedSec: Long, remainingSec: Long?) {
        _state.update { current ->
            if (!current.isLocked) current
            else current.copy(elapsedSeconds = elapsedSec, remainingSeconds = remainingSec)
        }
    }

    fun markUnlocked() {
        activeUnlockToken = null
        _state.value = OverlayRuntimeSnapshot(isLocked = false)
    }

    fun recordFailedPinAttempt(): Long {
        var lockoutUntil = 0L
        _state.update { current ->
            val attempts = current.failedPinAttempts + 1
            lockoutUntil = if (attempts >= 5) {
                System.currentTimeMillis() + 30_000L
            } else {
                0L
            }
            current.copy(
                failedPinAttempts = if (attempts >= 5) 0 else attempts,
                pinLockoutUntilEpochMs = lockoutUntil
            )
        }
        return lockoutUntil
    }

    fun remainingPinLockoutSeconds(): Long {
        val until = _state.value.pinLockoutUntilEpochMs
        val diff = until - System.currentTimeMillis()
        return if (diff > 0L) (diff + 999L) / 1000L else 0L
    }
}
