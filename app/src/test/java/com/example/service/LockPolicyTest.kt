package com.example.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockPolicyTest {
    private val launchable = setOf("youtube", "chrome")::contains

    @Test
    fun `biometric comes first, then the app pin, then the phone credential`() {
        assertEquals(UnlockRoute.SYSTEM_PROMPT, UnlockRoute.decide(true, true, true))
        assertEquals(UnlockRoute.APP_PIN, UnlockRoute.decide(false, true, true))
        assertEquals(UnlockRoute.APP_PIN, UnlockRoute.decide(false, false, true))
        assertEquals(UnlockRoute.SYSTEM_PROMPT, UnlockRoute.decide(false, true, false))
        assertEquals(UnlockRoute.NONE, UnlockRoute.decide(false, false, false))
    }

    @Test
    fun `the app behind the shade is the protected one`() {
        val guard = ReturnGuard()
        listOf("launcher", "youtube", "keyboard", "com.android.systemui").forEach(guard::onWindowChanged)
        guard.onLocked("launcher", launchable)

        assertEquals("youtube", guard.protectedPackage)
        assertTrue(guard.isHome("launcher"))
        assertTrue(guard.shouldReturn(0L))
    }

    @Test
    fun `locking on the home screen never launches anything`() {
        val guard = ReturnGuard()
        listOf("youtube", "launcher", "com.android.systemui").forEach(guard::onWindowChanged)
        guard.onLocked("launcher", launchable)

        assertEquals("launcher", guard.protectedPackage)
        assertFalse(guard.shouldReturn(0L))
    }

    @Test
    fun `an unknown foreground app is left alone`() {
        val guard = ReturnGuard()
        guard.onLocked("launcher", launchable)

        assertNull(guard.protectedPackage)
        assertFalse(guard.shouldReturn(0L))
    }

    @Test
    fun `returning is limited and then allowed again`() {
        val guard = ReturnGuard(maxReturns = 2, windowMs = 1_000L)
        guard.onWindowChanged("youtube")
        guard.onLocked("launcher", launchable)

        assertTrue(guard.shouldReturn(0L))
        assertTrue(guard.shouldReturn(100L))
        assertFalse(guard.shouldReturn(200L))
        assertTrue(guard.shouldReturn(1_050L))
    }

    @Test
    fun `remaining time counts down to zero and stays there`() {
        val session = LockSession(startedAtMs = 1_000L, deadlineMs = 61_000L)

        assertEquals(60L, session.remainingSeconds(1_000L))
        assertEquals(1L, session.remainingSeconds(60_500L))
        assertEquals(0L, session.remainingSeconds(61_000L))
        assertEquals(0L, session.remainingSeconds(99_000L))
        assertNull(LockSession(0L, null).remainingSeconds(99_000L))
    }
}
