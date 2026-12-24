package com.example.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.example.data.BlurMode
import com.example.data.BlurRegion
import com.example.data.PrivacySettings
import com.example.ui.screens.BlurZonesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.Appearance
import com.example.ui.theme.PrivacyScreenTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [24, 30, 36], qualifiers = "w412dp-h915dp-xhdpi")
class ScreensTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()

    private fun show(content: @Composable () -> Unit) =
        rule.setContent { PrivacyScreenTheme(content = content) }

    private fun showHome(state: PrivacyUiState) = show {
        HomeScreen(
            uiState = state,
            onActivateShield = { events += "lock" },
            onUnlockShield = { events += "unlock" },
            onOpenAccessibilitySettings = { events += "service" },
            onOpenAppInfo = { events += "app_info" },
            onRequestAddQuickTile = { events += "tile" },
            onOpenSecuritySettings = { events += "security" },
            onSelectTimeout = { events += it.name },
            onChangeCustomMinutes = { events += "$it" },
            onSelectBlurMode = { events += it.name },
            onOpenBlurZonesStudio = { events += "studio" },
            contentPadding = PaddingValues()
        )
    }

    @Test
    fun `main button walks through setup before it locks`() {
        var caps by mutableStateOf(DeviceCapabilitiesState())
        show {
            HomeScreen(
                uiState = PrivacyUiState(capabilities = caps),
                onActivateShield = { events += "lock" },
                onUnlockShield = {},
                onOpenAccessibilitySettings = { events += "service" },
                onOpenAppInfo = {},
                onRequestAddQuickTile = {},
                onOpenSecuritySettings = { events += "security" },
                onSelectTimeout = {},
                onChangeCustomMinutes = {},
                onSelectBlurMode = {},
                onOpenBlurZonesStudio = {},
                contentPadding = PaddingValues()
            )
        }
        val button = rule.onNodeWithTag("master_shield_button")
        button.performClick()
        caps = caps.copy(isLockServiceEnabled = true)
        rule.waitForIdle()
        button.performClick()
        caps = caps.copy(isDeviceSecure = true)
        rule.waitForIdle()
        button.performClick()
        rule.waitForIdle()
        assertEquals(listOf("service", "security", "lock"), events)
        rule.onNodeWithTag("setup_lock_service").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [33, 36]) // Restricted settings arrived in Android 13.
    fun `restricted settings help opens app info`() {
        showHome(PrivacyUiState())
        rule.onNodeWithTag("setup_app_info").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(listOf("app_info"), events)
    }

    @Test
    fun `dragging a zone moves it and saves once`() {
        val zone = BlurRegion("z", "zone", left = 0.1f, top = 0.1f, right = 0.5f, bottom = 0.4f)
        val saved = mutableListOf<BlurRegion>()
        show {
            BlurZonesScreen(
                uiState = PrivacyUiState(
                    PrivacySettings(blurMode = BlurMode.PARTIAL_BLUR, blurRegions = listOf(zone))
                ),
                onSelectBlurMode = {},
                onBlurIntensityChange = {},
                onFrostOpacityChange = {},
                onAddRegion = {},
                onUpdateRegion = { saved += it },
                onToggleRegion = { _, _ -> },
                onDeleteRegion = {},
                onApplyPreset = {},
                contentPadding = PaddingValues()
            )
        }
        rule.onNodeWithTag("zone_box_z").performScrollTo().performTouchInput {
            down(center)
            // The first move only gets past the touch slop.
            repeat(8) { moveBy(Offset(10f, 0f)) }
            up()
        }
        rule.waitForIdle()
        assertEquals(1, saved.size)
        val moved = saved.single()
        assertTrue("moved right: $moved", moved.left > zone.left)
        assertEquals("same width", zone.right - zone.left, moved.right - moved.left, 0.001f)
        assertEquals("same height", zone.top, moved.top, 0.001f)
    }

    @Test
    fun `pin is saved only when both entries match`() {
        var pin: String? = null
        show {
            SettingsScreen(
                uiState = PrivacyUiState(),
                appearance = Appearance(),
                onSelectThemeMode = {},
                onToggleWallpaperColors = {},
                onSelectUnlockTrigger = {},
                onToggleSeamlessBiometric = {},
                onToggleStealthIndicator = {},
                onSaveCustomPin = { pin = it },
                onClearCustomPin = {},
                onOpenAccessibilitySettings = {},
                onOpenSecuritySettings = {},
                contentPadding = PaddingValues()
            )
        }
        rule.onNodeWithTag("configure_pin_button").performScrollTo().performClick()
        enter("1234")
        enter("1235")
        rule.waitForIdle()
        assertEquals(null, pin)
        enter("4826")
        enter("4826")
        rule.waitForIdle()
        assertEquals("4826", pin)
    }

    private fun enter(digits: String) {
        digits.forEach { rule.onNodeWithTag("pin_key_$it").performScrollTo().performClick() }
        rule.onNodeWithTag("pin_submit").assertIsDisplayed().performClick()
    }
}
