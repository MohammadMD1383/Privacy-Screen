package com.example.ui

import android.Manifest
import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BlurMode
import com.example.data.BlurRegion
import com.example.data.PrivacyPreferencesRepository
import com.example.data.PrivacySettings
import com.example.data.ScreenTimeoutOption
import com.example.data.UnlockTrigger
import com.example.service.BiometricUnlockActivity
import com.example.service.OverlayRuntimeSnapshot
import com.example.service.OverlayRuntimeState
import com.example.service.PrivacyOverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class DeviceCapabilitiesState(
    val isLockServiceEnabled: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val hasBiometricEnrolled: Boolean = false,
    val isDeviceSecure: Boolean = false,
    val supportsCrossWindowBlur: Boolean = false,
    val supportsAddTilePrompt: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
)

data class PrivacyUiState(
    val settings: PrivacySettings = PrivacySettings(),
    val runtime: OverlayRuntimeSnapshot = OverlayRuntimeSnapshot(),
    val capabilities: DeviceCapabilitiesState = DeviceCapabilitiesState(),
    val snackbarMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PrivacyPreferencesRepository(application.applicationContext)
    private val capabilitiesFlow = MutableStateFlow(readDeviceCapabilities(application))
    private val snackbarFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<PrivacyUiState> = combine(
        repository.settingsFlow,
        OverlayRuntimeState.state,
        capabilitiesFlow,
        snackbarFlow
    ) { settings, runtime, caps, message ->
        PrivacyUiState(
            settings = settings,
            runtime = runtime,
            capabilities = caps,
            snackbarMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PrivacyUiState(capabilities = readDeviceCapabilities(application))
    )

    fun refreshCapabilities() {
        capabilitiesFlow.value = readDeviceCapabilities(getApplication())
    }

    fun consumeSnackbar() {
        snackbarFlow.value = null
    }

    fun postMessage(message: String) {
        snackbarFlow.value = message
    }

    fun activateShield() {
        val context = getApplication<Application>()
        refreshCapabilities()
        if (!Settings.canDrawOverlays(context)) {
            postMessage("ابتدا مجوز نمایش روی سایر برنامه‌ها را فعال کنید.")
            return
        }
        PrivacyOverlayService.startLock(context)
    }

    fun requestUnlock() {
        val context = getApplication<Application>()
        if (!OverlayRuntimeState.state.value.isLocked) return
        val intent = Intent(context, BiometricUnlockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
        }
        context.startActivity(intent)
    }

    fun setBlurMode(mode: BlurMode) {
        viewModelScope.launch { repository.setBlurMode(mode) }
    }

    fun setBlurIntensity(px: Int) {
        viewModelScope.launch { repository.setBlurIntensity(px) }
    }

    fun setFrostOpacity(opacity: Float) {
        viewModelScope.launch { repository.setFrostOpacity(opacity) }
    }

    fun setTimeoutOption(option: ScreenTimeoutOption) {
        viewModelScope.launch { repository.setTimeoutOption(option) }
    }

    fun setCustomTimeoutMinutes(minutes: Int) {
        viewModelScope.launch { repository.setCustomTimeoutMinutes(minutes) }
    }

    fun setUnlockTrigger(trigger: UnlockTrigger) {
        viewModelScope.launch { repository.setUnlockTrigger(trigger) }
    }

    fun setSeamlessBiometric(enabled: Boolean) {
        viewModelScope.launch { repository.setSeamlessBiometric(enabled) }
    }

    fun setStealthIndicator(enabled: Boolean) {
        viewModelScope.launch { repository.setStealthIndicator(enabled) }
    }

    fun saveCustomPin(pin: String) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.Default) {
                repository.saveCustomPin(pin)
            }
            if (saved) {
                postMessage("رمز پشتیبان برنامه با موفقیت ذخیره شد.")
            } else {
                postMessage("رمز باید بین ۴ تا ۸ رقم عددی باشد.")
            }
        }
    }

    fun clearCustomPin() {
        viewModelScope.launch {
            repository.clearCustomPin()
            postMessage("رمز پشتیبان برنامه حذف شد.")
        }
    }

    fun addBlurRegion(
        label: String = "ناحیه محو جدید",
        left: Float = 0.08f,
        top: Float = 0.24f,
        right: Float = 0.92f,
        bottom: Float = 0.44f
    ) {
        viewModelScope.launch {
            val current = uiState.value.settings.blurRegions
            if (current.size >= 6) {
                postMessage("حداکثر ۶ ناحیه محو همزمان پشتیبانی می‌شود.")
                return@launch
            }
            val newRegion = BlurRegion(
                id = "zone_${UUID.randomUUID().toString().take(8)}",
                label = label,
                left = left,
                top = top,
                right = right,
                bottom = bottom,
                isEnabled = true
            ).normalized()
            repository.saveBlurRegions(current + newRegion)
            if (uiState.value.settings.blurMode != BlurMode.PARTIAL_BLUR) {
                repository.setBlurMode(BlurMode.PARTIAL_BLUR)
            }
        }
    }

    fun updateBlurRegion(updated: BlurRegion) {
        viewModelScope.launch {
            val current = uiState.value.settings.blurRegions
            val next = current.map { if (it.id == updated.id) updated.normalized() else it }
            repository.saveBlurRegions(next)
        }
    }

    fun toggleBlurRegion(id: String, enabled: Boolean) {
        viewModelScope.launch {
            val current = uiState.value.settings.blurRegions
            val next = current.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
            repository.saveBlurRegions(next)
        }
    }

    fun deleteBlurRegion(id: String) {
        viewModelScope.launch {
            val current = uiState.value.settings.blurRegions
            repository.saveBlurRegions(current.filterNot { it.id == id })
        }
    }

    fun applyRegionPreset(presetKey: String) {
        val preset = when (presetKey) {
            "header" -> BlurRegion(
                id = "preset_header_${System.currentTimeMillis() % 1000}",
                label = "نوار بالای صفحه / هدر",
                left = 0.03f, top = 0.04f, right = 0.97f, bottom = 0.18f, isEnabled = true
            )
            "middle" -> BlurRegion(
                id = "preset_mid_${System.currentTimeMillis() % 1000}",
                label = "بخش میانی صفحه",
                left = 0.04f, top = 0.30f, right = 0.96f, bottom = 0.64f, isEnabled = true
            )
            "bottom" -> BlurRegion(
                id = "preset_bot_${System.currentTimeMillis() % 1000}",
                label = "نوار پایین / چت و کلیدها",
                left = 0.03f, top = 0.72f, right = 0.97f, bottom = 0.92f, isEnabled = true
            )
            else -> BlurRegion(
                id = "preset_top_half_${System.currentTimeMillis() % 1000}",
                label = "نیمه بالایی صفحه",
                left = 0.03f, top = 0.04f, right = 0.97f, bottom = 0.50f, isEnabled = true
            )
        }
        viewModelScope.launch {
            repository.saveBlurRegions(listOf(preset))
            repository.setBlurMode(BlurMode.PARTIAL_BLUR)
            postMessage("الگوی «${preset.label}» اعمال شد.")
        }
    }

    private fun readDeviceCapabilities(app: Application): DeviceCapabilitiesState {
        val canOverlay = Settings.canDrawOverlays(app)
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                app,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val bioManager = BiometricManager.from(app)
        val hasBio = bioManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS

        val keyguard = app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val isSecure = keyguard.isDeviceSecure

        val crossWindowBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val wm = app.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.isCrossWindowBlurEnabled
            }.getOrDefault(true)
        } else {
            false
        }

        return DeviceCapabilitiesState(
            isLockServiceEnabled = canOverlay,
            hasNotificationPermission = hasNotif,
            hasBiometricEnrolled = hasBio,
            isDeviceSecure = isSecure,
            supportsCrossWindowBlur = crossWindowBlur
        )
    }
}
