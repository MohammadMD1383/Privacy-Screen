package com.example.ui

import android.content.Context
import android.graphics.PixelFormat
import android.os.Looper
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.PinSecurityManager
import com.example.data.UnlockTrigger
import com.example.service.OverlayPinPadView
import com.example.ui.overlay.BlurZoneView
import com.example.ui.overlay.LockHudView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Runs the overlay views the way the shield does: in a bare window with no activity behind it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 30, 36], qualifiers = "w412dp-h915dp-xhdpi")
class OverlayViewsTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val windows = context.getSystemService(WindowManager::class.java)
    private val root = FrameLayout(context)

    private fun openWindow() = rule.runOnUiThread {
        windows.addView(
            root,
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            )
        )
    }

    @Test
    fun `sign explains how to unlock when a touch is blocked`() {
        lateinit var hud: LockHudView
        openWindow()
        rule.runOnUiThread {
            hud = LockHudView(context, UnlockTrigger.DOUBLE_TAP, stealth = false) {}
            root.addView(hud, FrameLayout.LayoutParams(-2, -2))
        }
        rule.onNodeWithTag("lock_hud").assertIsDisplayed()
        rule.runOnUiThread { hud.flash() }
        rule.waitUntil(5_000) {
            runCatching {
                rule.onNodeWithText("برای باز کردن، دو ضربه بزنید").assertIsDisplayed()
            }.isSuccess
        }
    }

    @Test
    fun `views keep working after the shield takes its window down and puts it back`() {
        openWindow()
        rule.runOnUiThread {
            root.addView(LockHudView(context, UnlockTrigger.DOUBLE_TAP, stealth = false) {}, FrameLayout.LayoutParams(-2, -2))
        }
        rule.onNodeWithTag("lock_hud").assertIsDisplayed()
        repeat(2) {
            rule.runOnUiThread { windows.removeViewImmediate(root) }
            openWindow()
            rule.onNodeWithTag("lock_hud").assertIsDisplayed()
        }
    }

    @Test
    fun `only the beacon sign takes touches from the shield`() {
        openWindow()
        UnlockTrigger.entries.forEach { trigger ->
            lateinit var hud: LockHudView
            rule.runOnUiThread {
                root.removeAllViews()
                hud = LockHudView(context, trigger, stealth = false) {}
                root.addView(hud, FrameLayout.LayoutParams(-2, -2))
            }
            rule.onNodeWithTag("lock_hud").assertIsDisplayed()
            val taken = rule.runOnUiThread {
                val down = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, hud.width / 2f, hud.height / 2f, 0)
                hud.dispatchTouchEvent(down)
            }
            assertEquals("$trigger", trigger == UnlockTrigger.FLOATING_BEACON, taken)
        }
    }

    @Test
    fun `right pin unlocks and wrong pin does not`() {
        var unlocks = 0
        openWindow()
        rule.runOnUiThread {
            root.addView(BlurZoneView(context), FrameLayout.LayoutParams(300, 200))
            root.addView(
                OverlayPinPadView(
                    context = context,
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
                    storedPinHash = PinSecurityManager.hashPin("4826"),
                    hasBiometricOption = true,
                    onUnlocked = { unlocks++ },
                    onRequestBiometric = {},
                    onDismiss = {}
                )
            )
        }
        enter("1111")
        waitFor {
            runCatching {
                rule.onNodeWithText("رمز درست نبود. دوباره امتحان کنید.").assertIsDisplayed()
            }.isSuccess
        }
        assertEquals(0, unlocks)
        enter("4826")
        waitFor { unlocks == 1 }
    }

    /** The PIN check runs on a real background thread, and its result comes back on this looper. */
    private fun waitFor(condition: () -> Boolean) = rule.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
        condition()
    }

    private fun enter(pin: String) {
        pin.forEach { rule.onNodeWithTag("pin_key_$it").performClick() }
        rule.onNodeWithTag("pin_submit").performClick()
    }
}
