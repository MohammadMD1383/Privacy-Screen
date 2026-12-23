package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.privacyDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "privacy_screen_preferences"
)

class PrivacyPreferencesRepository(private val context: Context) {

    private object Keys {
        val BLUR_MODE = stringPreferencesKey("blur_mode")
        val BLUR_INTENSITY = intPreferencesKey("blur_intensity_px")
        val FROST_OPACITY = floatPreferencesKey("frost_opacity")
        val TIMEOUT_OPTION = stringPreferencesKey("timeout_option")
        val CUSTOM_TIMEOUT_MINUTES = intPreferencesKey("custom_timeout_minutes")
        val UNLOCK_TRIGGER = stringPreferencesKey("unlock_trigger")
        val SEAMLESS_BIOMETRIC = booleanPreferencesKey("seamless_biometric")
        val STEALTH_INDICATOR = booleanPreferencesKey("stealth_indicator")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val BLUR_REGIONS_RAW = stringPreferencesKey("blur_regions_raw")
    }

    val settingsFlow: Flow<PrivacySettings> = context.privacyDataStore.data.map { prefs ->
        val blurMode = prefs[Keys.BLUR_MODE]
            ?.let { runCatching { BlurMode.valueOf(it) }.getOrNull() }
            ?: BlurMode.TRANSPARENT

        val timeoutOption = prefs[Keys.TIMEOUT_OPTION]
            ?.let { runCatching { ScreenTimeoutOption.valueOf(it) }.getOrNull() }
            ?: ScreenTimeoutOption.UNLIMITED

        val unlockTrigger = prefs[Keys.UNLOCK_TRIGGER]
            ?.let { runCatching { UnlockTrigger.valueOf(it) }.getOrNull() }
            ?: UnlockTrigger.DOUBLE_TAP

        val pinHash = prefs[Keys.PIN_HASH].orEmpty()
        val parsedRegions = prefs[Keys.BLUR_REGIONS_RAW]?.let(::decodeRegions) ?: DefaultBlurRegions

        PrivacySettings(
            blurMode = blurMode,
            blurIntensityPx = (prefs[Keys.BLUR_INTENSITY] ?: 52).coerceIn(12, 120),
            frostOpacity = (prefs[Keys.FROST_OPACITY] ?: 0.55f).coerceIn(0.15f, 0.92f),
            timeoutOption = timeoutOption,
            customTimeoutMinutes = (prefs[Keys.CUSTOM_TIMEOUT_MINUTES] ?: 45).coerceIn(1, 480),
            unlockTrigger = unlockTrigger,
            seamlessBiometric = prefs[Keys.SEAMLESS_BIOMETRIC] ?: true,
            stealthIndicator = prefs[Keys.STEALTH_INDICATOR] ?: true,
            hasCustomPin = pinHash.isNotBlank(),
            pinHash = pinHash,
            blurRegions = parsedRegions
        )
    }

    suspend fun getCurrentSettings(): PrivacySettings = settingsFlow.first()

    suspend fun setBlurMode(mode: BlurMode) {
        context.privacyDataStore.edit { it[Keys.BLUR_MODE] = mode.name }
    }

    suspend fun setBlurIntensity(intensityPx: Int) {
        context.privacyDataStore.edit { it[Keys.BLUR_INTENSITY] = intensityPx.coerceIn(12, 120) }
    }

    suspend fun setFrostOpacity(opacity: Float) {
        context.privacyDataStore.edit { it[Keys.FROST_OPACITY] = opacity.coerceIn(0.15f, 0.92f) }
    }

    suspend fun setTimeoutOption(option: ScreenTimeoutOption) {
        context.privacyDataStore.edit { it[Keys.TIMEOUT_OPTION] = option.name }
    }

    suspend fun setCustomTimeoutMinutes(minutes: Int) {
        context.privacyDataStore.edit { it[Keys.CUSTOM_TIMEOUT_MINUTES] = minutes.coerceIn(1, 480) }
    }

    suspend fun setUnlockTrigger(trigger: UnlockTrigger) {
        context.privacyDataStore.edit { it[Keys.UNLOCK_TRIGGER] = trigger.name }
    }

    suspend fun setSeamlessBiometric(enabled: Boolean) {
        context.privacyDataStore.edit { it[Keys.SEAMLESS_BIOMETRIC] = enabled }
    }

    suspend fun setStealthIndicator(enabled: Boolean) {
        context.privacyDataStore.edit { it[Keys.STEALTH_INDICATOR] = enabled }
    }

    suspend fun saveCustomPin(pin: String): Boolean {
        if (!PinSecurityManager.isValidPinFormat(pin)) return false
        val hashed = PinSecurityManager.hashPin(pin)
        context.privacyDataStore.edit { it[Keys.PIN_HASH] = hashed }
        return true
    }

    suspend fun clearCustomPin() {
        context.privacyDataStore.edit { it.remove(Keys.PIN_HASH) }
    }

    suspend fun saveBlurRegions(regions: List<BlurRegion>) {
        val sanitized = regions.take(8).map { it.normalized() }
        context.privacyDataStore.edit { it[Keys.BLUR_REGIONS_RAW] = encodeRegions(sanitized) }
    }

    private fun encodeRegions(regions: List<BlurRegion>): String {
        return regions.joinToString(separator = "\n") { region ->
            val safeId = region.id.replace("|", "").replace("\n", "")
            val safeLabel = region.label.replace("|", " ").replace("\n", " ").take(48)
            listOf(
                safeId,
                safeLabel,
                region.left.toString(),
                region.top.toString(),
                region.right.toString(),
                region.bottom.toString(),
                region.isEnabled.toString()
            ).joinToString("|")
        }
    }

    private fun decodeRegions(raw: String): List<BlurRegion> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size < 7) return@mapNotNull null
                val left = parts[2].toFloatOrNull() ?: return@mapNotNull null
                val top = parts[3].toFloatOrNull() ?: return@mapNotNull null
                val right = parts[4].toFloatOrNull() ?: return@mapNotNull null
                val bottom = parts[5].toFloatOrNull() ?: return@mapNotNull null
                val enabled = parts[6].toBooleanStrictOrNull() ?: true
                BlurRegion(
                    id = parts[0],
                    label = parts[1],
                    left = left,
                    top = top,
                    right = right,
                    bottom = bottom,
                    isEnabled = enabled
                ).normalized()
            }
            .toList()
    }
}
