package com.example.service

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.hardware.biometrics.BiometricManager
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.BlurMode
import com.example.data.PrivacyPreferencesRepository
import com.example.data.PrivacySettings
import com.example.data.ScreenTimeoutOption
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowBiometricManager
import org.robolectric.shadows.ShadowWindowManagerImpl

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36])
class PrivacyLockServiceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val keyguard = app.getSystemService(KeyguardManager::class.java)
    private val repository = PrivacyPreferencesRepository(app)
    private lateinit var controller: ServiceController<PrivacyLockService>

    @Before
    fun setUp() {
        shadowOf(keyguard).setIsDeviceSecure(true)
        Shadow.extract<ShadowBiometricManager>(app.getSystemService(BiometricManager::class.java))
            .setCanAuthenticate(false)
        setBootCount(7)
        runBlocking {
            repository.setBlurMode(BlurMode.TRANSPARENT)
            repository.setTimeoutOption(ScreenTimeoutOption.UNLIMITED)
        }
        connect()
    }

    @After
    fun tearDown() {
        controller.destroy()
        LockSessionStore(app).clear()
    }

    @Test
    fun `the shield is an accessibility overlay over the whole screen that keeps it on`() {
        assertEquals(PrivacyLockService.StartResult.LOCKED, lock())

        val params = windows().single().layoutParams as WindowManager.LayoutParams
        assertEquals(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, params.type)
        assertEquals(0, params.fitInsetsTypes)
        assertTrue(params has WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        assertFalse(params has WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        val bounds = windowManager().maximumWindowMetrics.bounds
        assertEquals(bounds.width(), params.width)
        assertEquals(bounds.height(), params.height)
        assertTrue(isLocked())
    }

    @Test
    fun `locking is refused when nobody could unlock again`() {
        shadowOf(keyguard).setIsDeviceSecure(false)

        assertEquals(PrivacyLockService.StartResult.NO_CREDENTIAL, lock())
        assertTrue(windows().isEmpty())
        assertFalse(isLocked())
    }

    @Test
    fun `running out of time locks the phone and never just opens it`() {
        runBlocking {
            repository.setTimeoutOption(ScreenTimeoutOption.CUSTOM)
            repository.setCustomTimeoutMinutes(1)
        }
        lock()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(62))

        assertTrue(isLocked())
        val params = windows().single().layoutParams as WindowManager.LayoutParams
        assertFalse(params has WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        assertTrue(
            shadowOf(controller.get()).globalActionsPerformed
                .contains(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
        )
    }

    @Test
    fun `the phone's own lock screen takes over and unlocking it ends the lock`() {
        lock()
        shadowOf(keyguard).setKeyguardLocked(true)
        shadowOf(keyguard).setIsDeviceLocked(true)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        idle()

        assertTrue("the shield must not cover the lock screen", windows().isEmpty())
        assertTrue(isLocked())

        shadowOf(keyguard).setKeyguardLocked(false)
        shadowOf(keyguard).setIsDeviceLocked(false)
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        idle()

        assertFalse(isLocked())
    }

    @Test
    fun `turning the screen off and on without the lock screen keeps the shield`() {
        lock()
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        app.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT))
        idle()

        assertTrue(isLocked())
        assertEquals(1, windows().size)
    }

    @Test
    fun `the prompt leaves only the status bar covered and verification unlocks`() {
        lock()
        val host = Robolectric.buildActivity(BiometricUnlockActivity::class.java).get()

        assertTrue(PrivacyLockService.beginPrompt(host))
        val params = windows().single().layoutParams as WindowManager.LayoutParams
        assertTrue(params.height < windowManager().maximumWindowMetrics.bounds.height() / 4)

        PrivacyLockService.endPrompt(host)
        val restored = windows().single().layoutParams as WindowManager.LayoutParams
        assertEquals(windowManager().maximumWindowMetrics.bounds.height(), restored.height)

        // A host whose prompt was closed can no longer unlock anything.
        PrivacyLockService.onOwnerVerified(host)
        assertTrue(isLocked())

        PrivacyLockService.beginPrompt(host)
        PrivacyLockService.onOwnerVerified(host)
        assertFalse(isLocked())
        assertTrue(windows().isEmpty())
    }

    @Test
    fun `each blurred zone gets its own window under the shield`() {
        runBlocking { repository.setBlurMode(BlurMode.PARTIAL_BLUR) }
        lock()

        val zones = PrivacySettings().blurRegions.count { it.isEnabled }
        assertEquals(zones + 1, windows().size)
        windows().dropLast(1).forEach {
            val params = it.layoutParams as WindowManager.LayoutParams
            assertEquals(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, params.type)
            assertTrue(params has WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
            assertFalse(params has WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
    }

    @Test
    fun `without blur support hidden content is covered completely`() {
        val settings = PrivacySettings(frostOpacity = 0.2f)
        assertEquals(255, Color.alpha(ShieldWindows.frostColor(settings, blurAvailable = false)))
        assertTrue(Color.alpha(ShieldWindows.frostColor(settings, blurAvailable = true)) < 255)
    }

    @Test
    fun `a lock comes back when the process restarts`() {
        lock()
        val saved = LockSessionStore(app).load()!!
        controller.destroy()
        assertFalse(isLocked())

        LockSessionStore(app).save(saved)
        connect()
        idleUntil { isLocked() }

        assertTrue(isLocked())
        assertEquals(1, windows().size)
    }

    @Test
    fun `a reboot ends the lock`() {
        LockSessionStore(app).save(LockSession(startedAtMs = 0L, deadlineMs = null))
        setBootCount(8)

        assertNull(LockSessionStore(app).load())
    }

    private fun setBootCount(count: Int) =
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, count)

    private fun connect() {
        controller = Robolectric.buildService(PrivacyLockService::class.java).create()
        AccessibilityService::class.java.getDeclaredMethod("onServiceConnected").run {
            isAccessible = true
            invoke(controller.get())
        }
    }

    private fun lock(): PrivacyLockService.StartResult = runBlocking { PrivacyLockService.startLock() }

    private fun isLocked() = OverlayRuntimeState.state.value.isLocked

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun idleUntil(condition: () -> Boolean) {
        repeat(100) {
            idle()
            if (condition()) return
            Thread.sleep(20)
        }
    }

    private fun windowManager() =
        controller.get().getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private fun windows(): List<View> =
        Shadow.extract<ShadowWindowManagerImpl>(windowManager()).views

    private infix fun WindowManager.LayoutParams.has(flag: Int) = flags and flag == flag
}
