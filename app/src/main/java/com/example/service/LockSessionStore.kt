package com.example.service

import android.content.Context
import android.provider.Settings
import androidx.core.content.edit

/** Times are elapsedRealtime, so they only mean something within the boot they were saved in. */
data class LockSession(val startedAtMs: Long, val deadlineMs: Long?) {
    fun elapsedSeconds(nowMs: Long): Long = ((nowMs - startedAtMs) / 1000L).coerceAtLeast(0L)

    fun remainingSeconds(nowMs: Long): Long? =
        deadlineMs?.let { ((it - nowMs + 999L) / 1000L).coerceAtLeast(0L) }
}

/**
 * Keeps the active lock on disk so that it comes back if Android restarts the app's process.
 * A reboot ends the lock, because the phone's own lock screen takes over there.
 */
class LockSessionStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("lock_session", Context.MODE_PRIVATE)

    fun save(session: LockSession) = prefs.edit(commit = true) {
        putInt(KEY_BOOT, bootCount())
        putLong(KEY_STARTED, session.startedAtMs)
        putLong(KEY_DEADLINE, session.deadlineMs ?: NO_DEADLINE)
    }

    fun load(): LockSession? {
        if (!prefs.contains(KEY_STARTED)) return null
        val boot = bootCount()
        if (boot == UNKNOWN_BOOT || prefs.getInt(KEY_BOOT, UNKNOWN_BOOT) != boot) {
            clear()
            return null
        }
        return LockSession(
            startedAtMs = prefs.getLong(KEY_STARTED, 0L),
            deadlineMs = prefs.getLong(KEY_DEADLINE, NO_DEADLINE).takeIf { it != NO_DEADLINE }
        )
    }

    fun clear() = prefs.edit(commit = true) { clear() }

    private fun bootCount(): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, UNKNOWN_BOOT)

    private companion object {
        const val KEY_BOOT = "boot_count"
        const val KEY_STARTED = "started_at"
        const val KEY_DEADLINE = "deadline"
        const val NO_DEADLINE = -1L
        const val UNKNOWN_BOOT = -1
    }
}
