package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.service.quicksettings.TileService
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import com.example.data.PrivacyPreferencesRepository
import com.example.data.PrivacySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Locks the phone's input while leaving the screen on and visible.
 *
 * This is an accessibility service because nothing else available to an ordinary app reaches far
 * enough. Its windows sit above the status bar and shade on every version, it can filter hardware
 * keys, and from Android 14 it takes touches out of the input stream before the system's own
 * gesture detectors see them, which stops the home, recents and back gestures as well.
 *
 * On Android 13 and older the home gesture cannot be stopped. The shield stays in place over the
 * launcher, and the app that was open is brought back.
 */
class PrivacyLockService : AccessibilityService() {

    enum class StartResult { LOCKED, SERVICE_DISABLED, NO_CREDENTIAL, FAILED }

    private enum class Phase {
        UNLOCKED,

        /** The shield is up and takes all input. */
        SHIELDED,

        /** The system's unlock prompt is showing, so it has to receive touches. */
        PROMPT,

        /** The phone's own lock screen took over, for example after the power button was pressed. */
        KEYGUARD
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val returnGuard = ReturnGuard()
    private lateinit var repository: PrivacyPreferencesRepository
    private lateinit var sessionStore: LockSessionStore
    private lateinit var keyguard: KeyguardManager
    private lateinit var shield: ShieldWindows

    private var phase = Phase.UNLOCKED
    private var settings = PrivacySettings()
    private var session: LockSession? = null
    private var expired = false
    private var promptStartedAtMs = 0L
    private var promptHost: BiometricUnlockActivity? = null
    private var ticker: Job? = null
    private var returnJob: Job? = null
    private var receiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_USER_PRESENT -> if (phase == Phase.KEYGUARD) unlock()
                else -> followKeyguard()
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = PrivacyPreferencesRepository(applicationContext)
        sessionStore = LockSessionStore(applicationContext)
        keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        shield = ShieldWindows(this, onUnlockGesture = ::requestUnlock)
        if (!receiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                screenReceiver,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_USER_PRESENT)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
        setInputCapture(keys = false, touches = false)
        instance = this
        OverlayRuntimeState.setServiceConnected(true)

        // The process was restarted in the middle of a lock.
        sessionStore.load()?.let { saved ->
            scope.launch { engage(repository.getCurrentSettings(), saved) }
        }
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        if (phase != Phase.UNLOCKED) unlock()
        OverlayRuntimeState.setServiceConnected(false)
        if (receiverRegistered) unregisterReceiver(screenReceiver)
        scope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    // Locking

    private suspend fun lock(): StartResult {
        if (phase != Phase.UNLOCKED) return StartResult.LOCKED
        val current = repository.getCurrentSettings()
        if (unlockRoute(current) == UnlockRoute.NONE) return StartResult.NO_CREDENTIAL
        val now = SystemClock.elapsedRealtime()
        val timeoutMs = current.effectiveTimeoutSeconds()?.times(1000L)
        return engage(current, LockSession(now, timeoutMs?.let { now + it }))
    }

    private fun engage(current: PrivacySettings, newSession: LockSession): StartResult {
        if (phase != Phase.UNLOCKED) return StartResult.LOCKED
        val now = SystemClock.elapsedRealtime()
        val remaining = newSession.remainingSeconds(now)
        expired = remaining == 0L
        try {
            shield.show(current, keepAwake = !expired)
        } catch (e: RuntimeException) {
            Log.e(TAG, "The system refused the shield window", e)
            shield.hide()
            sessionStore.clear()
            return StartResult.FAILED
        }
        settings = current
        session = newSession
        phase = Phase.SHIELDED
        returnGuard.onLocked(homePackage()) {
            packageManager.getLaunchIntentForPackage(it) != null
        }
        setInputCapture(keys = true, touches = true)
        collapseShade()
        sessionStore.save(newSession)
        OverlayRuntimeState.markLocked(current.blurMode, newSession.elapsedSeconds(now), remaining)
        refreshTile()
        vibrate()
        startTicker()
        return StartResult.LOCKED
    }

    private fun unlock() {
        if (phase == Phase.UNLOCKED) return
        phase = Phase.UNLOCKED
        session = null
        ticker?.cancel()
        returnJob?.cancel()
        setInputCapture(keys = false, touches = false)
        shield.hide()
        sessionStore.clear()
        closePrompt()
        OverlayRuntimeState.markUnlocked()
        refreshTile()
        vibrate()
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                delay(1000L)
                onTick()
            }
        }
    }

    private fun onTick() {
        val current = session ?: return
        val now = SystemClock.elapsedRealtime()
        val remaining = current.remainingSeconds(now)
        OverlayRuntimeState.tick(current.elapsedSeconds(now), remaining)
        followKeyguard()
        if (phase == Phase.PROMPT && now - promptStartedAtMs > PROMPT_LIMIT_MS) endPrompt()
        if (remaining == 0L && !expired) onTimeUp()
    }

    /**
     * The end of the chosen time must not hand an unlocked phone to whoever is nearby. The phone is
     * locked for real where possible. Otherwise the shield stays and the screen may turn off.
     */
    private fun onTimeUp() {
        expired = true
        shield.setKeepAwake(false)
        if (keyguard.isDeviceSecure) lockPhone()
    }

    private fun lockPhone(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)

    /**
     * The shield would cover the phone's lock screen too, so it steps aside once that is locked.
     * Getting past it takes the owner's own credential, which then ends this lock as well.
     */
    private fun followKeyguard() {
        when (phase) {
            Phase.SHIELDED, Phase.PROMPT -> if (keyguard.isDeviceLocked && keyguard.isKeyguardLocked) {
                phase = Phase.KEYGUARD
                returnJob?.cancel()
                setInputCapture(keys = false, touches = false)
                shield.hide()
                closePrompt()
            }
            Phase.KEYGUARD ->
                if (!keyguard.isKeyguardLocked && !keyguard.isDeviceLocked) unlock()
            Phase.UNLOCKED -> Unit
        }
    }

    // Unlocking

    private fun requestUnlock() {
        if (phase != Phase.SHIELDED) return
        vibrate()
        when (unlockRoute(settings)) {
            UnlockRoute.SYSTEM_PROMPT -> openPrompt()
            UnlockRoute.APP_PIN -> showPinPad()
            // Locking needs a credential, so this means it was removed since. Nothing could ever
            // verify the owner now, and staying locked would only force a restart.
            UnlockRoute.NONE -> unlock()
        }
    }

    private fun unlockRoute(current: PrivacySettings) = UnlockRoute.decide(
        canUseBiometric = canUseBiometric(),
        isDeviceSecure = keyguard.isDeviceSecure,
        hasAppPin = current.hasCustomPin
    )

    private fun canUseBiometric(): Boolean = BiometricManager.from(this)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
        BiometricManager.BIOMETRIC_SUCCESS

    private fun openPrompt() {
        startActivity(
            Intent(this, BiometricUnlockActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
        )
    }

    private fun showPinPad() {
        if (phase != Phase.SHIELDED) return
        shield.showPinPad(
            OverlayPinPadView(
                context = this,
                scope = scope,
                storedPinHash = settings.pinHash,
                hasBiometricOption = canUseBiometric(),
                isEmergencyNoSecurityMode = false,
                onUnlocked = ::unlock,
                onRequestBiometric = {
                    shield.dismissPinPad()
                    openPrompt()
                },
                onDismiss = shield::dismissPinPad
            )
        )
    }

    private fun beginPrompt(host: BiometricUnlockActivity): Boolean {
        if (phase != Phase.SHIELDED) return false
        phase = Phase.PROMPT
        promptHost = host
        promptStartedAtMs = SystemClock.elapsedRealtime()
        returnJob?.cancel()
        setInputCapture(keys = true, touches = false)
        shield.setPromptMode(true)
        return true
    }

    private fun endPrompt() {
        if (phase == Phase.PROMPT) {
            phase = Phase.SHIELDED
            setInputCapture(keys = true, touches = true)
            shield.setPromptMode(false)
        }
        closePrompt()
    }

    private fun closePrompt() {
        val host = promptHost
        promptHost = null
        host?.finish()
    }

    // Input

    private fun setInputCapture(keys: Boolean, touches: Boolean) {
        val info = serviceInfo ?: return
        info.flags = if (keys) {
            info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        } else {
            info.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS.inv()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            info.motionEventSources = if (touches) CAPTURED_SOURCES else 0
        }
        serviceInfo = info
    }

    /** Android 14 and later: events that arrive here have been taken away from everything else. */
    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onMotionEvent(event: MotionEvent) {
        if (phase != Phase.SHIELDED) return
        if (event.isFromSource(InputDevice.SOURCE_TOUCHSCREEN) ||
            event.isFromSource(InputDevice.SOURCE_STYLUS)
        ) {
            shield.dispatchTouch(event)
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = when (phase) {
        Phase.SHIELDED -> true
        Phase.PROMPT -> event.keyCode in LEAVING_KEYS
        else -> false
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (phase == Phase.SHIELDED || phase == Phase.PROMPT) shield.relayout()
    }

    // Keeping the locked app in front

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val source = event.packageName?.toString() ?: return
        when (phase) {
            Phase.UNLOCKED -> returnGuard.onWindowChanged(source)
            Phase.SHIELDED -> when {
                returnGuard.isHome(source) -> returnToProtectedApp()
                source == SYSTEM_UI -> collapseShade()
            }
            Phase.PROMPT -> if (returnGuard.isHome(source) &&
                returnGuard.protectedPackage != source
            ) {
                endPrompt()
                returnToProtectedApp()
            }
            Phase.KEYGUARD -> Unit
        }
    }

    private fun returnToProtectedApp() {
        if (returnJob?.isActive == true) return
        returnJob = scope.launch {
            delay(RETURN_DELAY_MS)
            if (!returnGuard.shouldReturn(SystemClock.elapsedRealtime())) return@launch
            val target = returnGuard.protectedPackage ?: return@launch
            val launch = packageManager.getLaunchIntentForPackage(target) ?: return@launch
            runCatching {
                startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
            }.onFailure { Log.w(TAG, "Could not bring $target back", it) }
        }
    }

    private fun homePackage(): String? {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    }

    // The broadcast needs no permission on the versions it is used on.
    @SuppressLint("MissingPermission")
    private fun collapseShade() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        } else {
            @Suppress("DEPRECATION")
            runCatching { sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS)) }
        }
    }

    private fun refreshTile() {
        runCatching {
            TileService.requestListeningState(
                this,
                ComponentName(this, PrivacyTileService::class.java)
            )
        }
    }

    private fun vibrate() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(24L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(24L)
            }
        }
    }

    companion object {
        private const val TAG = "PrivacyLock"
        private const val SYSTEM_UI = "com.android.systemui"
        private const val RETURN_DELAY_MS = 250L
        private const val PROMPT_LIMIT_MS = 90_000L

        private const val CAPTURED_SOURCES = InputDevice.SOURCE_TOUCHSCREEN or
            InputDevice.SOURCE_STYLUS or
            InputDevice.SOURCE_MOUSE

        /** Keys that would leave the unlock prompt. Digits and back still have to work there. */
        private val LEAVING_KEYS = setOf(
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_ASSIST,
            KeyEvent.KEYCODE_NOTIFICATION
        )

        /** Only touched on the main thread, where the service's callbacks run. */
        private var instance: PrivacyLockService? = null

        suspend fun startLock(): StartResult =
            instance?.lock() ?: StartResult.SERVICE_DISABLED

        fun requestUnlock() {
            instance?.requestUnlock()
        }

        /** Returns false when there is nothing to unlock, in which case [host] should close. */
        fun beginPrompt(host: BiometricUnlockActivity): Boolean =
            instance?.beginPrompt(host) ?: false

        fun endPrompt(host: BiometricUnlockActivity) {
            instance?.takeIf { it.promptHost === host }?.endPrompt()
        }

        fun onOwnerVerified(host: BiometricUnlockActivity) {
            instance?.takeIf { it.phase == Phase.PROMPT && it.promptHost === host }?.unlock()
        }

        fun switchToAppPin(host: BiometricUnlockActivity) {
            endPrompt(host)
            instance?.showPinPad()
        }

        /** For a phone where the prompt cannot be shown: its own lock screen verifies the owner. */
        fun fallBackFromPrompt(host: BiometricUnlockActivity) {
            endPrompt(host)
            val service = instance ?: return
            if (service.settings.hasCustomPin) service.showPinPad() else service.lockPhone()
        }
    }
}
