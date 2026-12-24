package com.example.service

import android.os.SystemClock
import com.example.data.BlurMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class OverlayRuntimeSnapshot(
    /** True while the accessibility service is connected, which is what makes locking possible. */
    val isServiceConnected: Boolean = false,
    val isLocked: Boolean = false,
    val lockedSinceEpochMs: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val remainingSeconds: Long? = null,
    val activeBlurMode: BlurMode = BlurMode.TRANSPARENT,
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilElapsedMs: Long = 0L
)

/** In-process state shared by [PrivacyLockService], [PrivacyTileService] and the Compose UI. */
object OverlayRuntimeState {
    private const val MAX_PIN_ATTEMPTS = 5
    private const val PIN_LOCKOUT_MS = 30_000L

    private val _state = MutableStateFlow(OverlayRuntimeSnapshot())
    val state: StateFlow<OverlayRuntimeSnapshot> = _state.asStateFlow()

    fun setServiceConnected(connected: Boolean) {
        _state.update { it.copy(isServiceConnected = connected) }
    }

    fun markLocked(blurMode: BlurMode, elapsedSeconds: Long, remainingSeconds: Long?) {
        _state.update {
            OverlayRuntimeSnapshot(
                isServiceConnected = it.isServiceConnected,
                isLocked = true,
                lockedSinceEpochMs = System.currentTimeMillis() - elapsedSeconds * 1000L,
                elapsedSeconds = elapsedSeconds,
                remainingSeconds = remainingSeconds,
                activeBlurMode = blurMode
            )
        }
    }

    fun tick(elapsedSec: Long, remainingSec: Long?) {
        _state.update { current ->
            if (!current.isLocked) current
            else current.copy(elapsedSeconds = elapsedSec, remainingSeconds = remainingSec)
        }
    }

    fun markUnlocked() {
        _state.update { OverlayRuntimeSnapshot(isServiceConnected = it.isServiceConnected) }
    }

    /** Returns the elapsedRealtime at which the lockout started by this failure ends, or 0 if none. */
    fun recordFailedPinAttempt(): Long {
        var lockoutUntil = 0L
        _state.update { current ->
            val attempts = current.failedPinAttempts + 1
            lockoutUntil = if (attempts >= MAX_PIN_ATTEMPTS) {
                SystemClock.elapsedRealtime() + PIN_LOCKOUT_MS
            } else {
                0L
            }
            current.copy(
                failedPinAttempts = if (attempts >= MAX_PIN_ATTEMPTS) 0 else attempts,
                pinLockoutUntilElapsedMs = lockoutUntil
            )
        }
        return lockoutUntil
    }

    fun remainingPinLockoutSeconds(): Long {
        val diff = _state.value.pinLockoutUntilElapsedMs - SystemClock.elapsedRealtime()
        return if (diff > 0L) (diff + 999L) / 1000L else 0L
    }
}
