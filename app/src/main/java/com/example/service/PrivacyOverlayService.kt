package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.service.quicksettings.TileService
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.BlurMode
import com.example.data.BlurRegion
import com.example.data.PrivacyPreferencesRepository
import com.example.data.PrivacySettings
import com.example.data.UnlockTrigger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service managing the full-screen transparent/blurred touch-blocking shield
 * and optional partial hardware-blurred privacy zone overlays while keeping the display awake.
 */
class PrivacyOverlayService : Service() {

    companion object {
        const val ACTION_START_LOCK = "com.example.action.START_LOCK"
        const val ACTION_UNLOCK_VERIFIED = "com.example.action.UNLOCK_VERIFIED"
        const val ACTION_SHOW_PIN_PAD = "com.example.action.SHOW_PIN_PAD"
        const val EXTRA_UNLOCK_TOKEN = "extra_unlock_token"
        const val EXTRA_EMERGENCY_NO_SECURITY = "extra_emergency_no_security"
        const val EXTRA_HAS_BIOMETRIC = "extra_has_biometric"

        private const val CHANNEL_ID = "privacy_screen_shield_channel"
        private const val NOTIFICATION_ID = 4102

        fun startLock(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, PrivacyOverlayService::class.java).apply {
                action = ACTION_START_LOCK
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun sendVerifiedUnlock(context: Context, token: String) {
            val intent = Intent(context, PrivacyOverlayService::class.java).apply {
                action = ACTION_UNLOCK_VERIFIED
                putExtra(EXTRA_UNLOCK_TOKEN, token)
            }
            context.startService(intent)
        }

        fun requestInOverlayPinPad(
            context: Context,
            hasBiometric: Boolean,
            emergencyNoSecurity: Boolean = false
        ) {
            val intent = Intent(context, PrivacyOverlayService::class.java).apply {
                action = ACTION_SHOW_PIN_PAD
                putExtra(EXTRA_HAS_BIOMETRIC, hasBiometric)
                putExtra(EXTRA_EMERGENCY_NO_SECURITY, emergencyNoSecurity)
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var repository: PrivacyPreferencesRepository

    private var mainShieldView: FrameLayout? = null
    private var hudPillView: LinearLayout? = null
    private var hudStatusText: TextView? = null
    private var pinPadContainer: OverlayPinPadView? = null
    private val partialBlurViews = mutableListOf<View>()

    private var timerJob: Job? = null
    private var hudFadeJob: Job? = null
    private var activeSettings: PrivacySettings = PrivacySettings()

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = PrivacyPreferencesRepository(applicationContext)
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_LOCK -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundWithNotification(remainingLabel = null)
                serviceScope.launch {
                    val settings = repository.getCurrentSettings()
                    activeSettings = settings
                    engageShield(settings)
                }
            }
            ACTION_UNLOCK_VERIFIED -> {
                val token = intent.getStringExtra(EXTRA_UNLOCK_TOKEN)
                if (OverlayRuntimeState.consumeAndVerifyToken(token)) {
                    triggerSubtleHaptic()
                    teardownAndStop()
                }
            }
            ACTION_SHOW_PIN_PAD -> {
                val hasBio = intent.getBooleanExtra(EXTRA_HAS_BIOMETRIC, false)
                val emergency = intent.getBooleanExtra(EXTRA_EMERGENCY_NO_SECURITY, false)
                showInOverlayPinPad(hasBiometric = hasBio, emergencyNoSecurity = emergency)
            }
        }
        return START_NOT_STICKY
    }

    private fun engageShield(settings: PrivacySettings) {
        removeAllOverlays()

        // 1. Attach partial blur windows UNDER the main touch-blocking shield when PARTIAL_BLUR is active.
        if (settings.blurMode == BlurMode.PARTIAL_BLUR) {
            val enabledZones = settings.blurRegions.filter { it.isEnabled }
            enabledZones.forEach { zone ->
                attachPartialBlurWindow(zone, settings)
            }
        }

        // 2. Attach the full-screen touch-blocking & keep-screen-on shield window.
        attachMainShieldWindow(settings)

        val timeoutSec = settings.effectiveTimeoutSeconds()
        OverlayRuntimeState.markLocked(settings.blurMode, timeoutSec)
        requestQuickSettingsTileRefresh()
        triggerSubtleHaptic()

        // 3. Start keep-awake elapsed & countdown timer.
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            val startMs = System.currentTimeMillis()
            while (isActive) {
                val elapsed = (System.currentTimeMillis() - startMs) / 1000L
                val remaining = timeoutSec?.let { (it - elapsed).coerceAtLeast(0L) }
                OverlayRuntimeState.tick(elapsed, remaining)

                if (remaining != null) {
                    val formatted = formatDuration(remaining)
                    updateNotification(formatted)
                    if (remaining <= 0L) {
                        teardownAndStop()
                        break
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun attachPartialBlurWindow(region: BlurRegion, settings: PrivacySettings) {
        val (screenW, screenH) = getScreenDimensions()
        val rectLeft = (region.left * screenW).toInt()
        val rectTop = (region.top * screenH).toInt()
        val rectWidth = ((region.right - region.left) * screenW).toInt().coerceAtLeast(dp(64))
        val rectHeight = ((region.bottom - region.top) * screenH).toInt().coerceAtLeast(dp(48))

        val alphaInt = (settings.frostOpacity * 255).toInt().coerceIn(85, 245)
        val zoneView = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(alphaInt, 10, 16, 24))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(95, 44, 229, 198))
            }
            val badge = TextView(context).apply {
                text = "🔒 ${region.label}"
                setTextColor(Color.argb(175, 226, 238, 248))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = runCatching {
                    ResourcesCompat.getFont(context, R.font.vazirmatn)
                }.getOrNull() ?: Typeface.DEFAULT
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(4), dp(10), dp(4))
            }
            addView(
                badge,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
            )
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        }

        val params = WindowManager.LayoutParams(
            rectWidth,
            rectHeight,
            rectLeft,
            rectTop,
            overlayType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = settings.blurIntensityPx
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            windowManager.addView(zoneView, params)
            partialBlurViews.add(zoneView)
        }
    }

    private fun attachMainShieldWindow(settings: PrivacySettings) {
        val vazirFont = runCatching {
            ResourcesCompat.getFont(this, R.font.vazirmatn)
        }.getOrNull()

        val root = object : FrameLayout(this) {
            override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                super.onLayout(changed, left, top, right, bottom)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val edgeWidth = dp(48)
                    val h = height
                    val w = width
                    // Request exclusion from edge back-swipe gestures along middle bands
                    val bandHeight = (h / 3).coerceAtMost(dp(200))
                    val startY = (h - bandHeight) / 2
                    systemGestureExclusionRects = listOf(
                        Rect(0, startY, edgeWidth, startY + bandHeight),
                        Rect((w - edgeWidth).coerceAtLeast(0), startY, w, startY + bandHeight)
                    )
                }
            }
        }.apply {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            keepScreenOn = true
            isClickable = true
            isFocusable = false

            if (settings.blurMode == BlurMode.FULL_BLUR) {
                val frostAlpha = (settings.frostOpacity * 255).toInt().coerceIn(70, 240)
                setBackgroundColor(Color.argb(frostAlpha, 8, 14, 21))
            } else {
                setBackgroundColor(Color.TRANSPARENT)
            }
        }

        // Minimal, sleek unlock HUD pill near the bottom
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(12))
            minimumHeight = dp(48)
            background = GradientDrawable().apply {
                setColor(Color.argb(205, 11, 19, 27))
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.argb(120, 44, 229, 198))
            }
            alpha = if (settings.stealthIndicator) {
                if (settings.unlockTrigger == UnlockTrigger.FLOATING_BEACON) 0.28f else 0.0f
            } else {
                0.88f
            }
        }

        val hintMessage = when (settings.unlockTrigger) {
            UnlockTrigger.DOUBLE_TAP -> "🔒 قفل فعال • دو ضربه برای بازگشایی"
            UnlockTrigger.LONG_PRESS -> "🔒 قفل فعال • ۱ ثانیه نگه دارید"
            UnlockTrigger.FLOATING_BEACON -> "🔒 لمس برای بازگشایی"
        }

        val label = TextView(this).apply {
            text = hintMessage
            setTextColor(Color.parseColor("#E6F4F1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = vazirFont ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        pill.addView(label)

        val pillParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply {
            bottomMargin = dp(46)
        }
        root.addView(pill, pillParams)

        hudPillView = pill
        hudStatusText = label

        if (settings.unlockTrigger == UnlockTrigger.FLOATING_BEACON) {
            pill.setOnClickListener {
                launchUnlockFlow()
            }
        }

        val gestureDetector = GestureDetector(
            this,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    flashHudPill()
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (settings.unlockTrigger == UnlockTrigger.DOUBLE_TAP) {
                        launchUnlockFlow()
                    } else {
                        flashHudPill()
                    }
                    return true
                }

                override fun onLongPress(e: MotionEvent) {
                    if (settings.unlockTrigger == UnlockTrigger.LONG_PRESS) {
                        launchUnlockFlow()
                    } else {
                        flashHudPill()
                    }
                }
            }
        )

        root.setOnTouchListener { _, event ->
            if (pinPadContainer != null) {
                return@setOnTouchListener false
            }
            gestureDetector.onTouchEvent(event)
            true
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        if (settings.blurMode == BlurMode.FULL_BLUR && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (settings.blurMode == BlurMode.FULL_BLUR && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = settings.blurIntensityPx
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        windowManager.addView(root, params)
        mainShieldView = root
    }

    private fun flashHudPill() {
        val pill = hudPillView ?: return
        hudFadeJob?.cancel()
        pill.animate().alpha(0.95f).setDuration(140).start()
        hudFadeJob = serviceScope.launch {
            delay(2200L)
            val restAlpha = if (activeSettings.stealthIndicator) {
                if (activeSettings.unlockTrigger == UnlockTrigger.FLOATING_BEACON) 0.25f else 0.0f
            } else {
                0.82f
            }
            pill.animate().alpha(restAlpha).setDuration(350).start()
        }
    }

    private fun launchUnlockFlow() {
        triggerSubtleHaptic()
        val intent = Intent(this, BiometricUnlockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
        }
        startActivity(intent)
    }

    private fun showInOverlayPinPad(hasBiometric: Boolean, emergencyNoSecurity: Boolean) {
        val root = mainShieldView ?: return
        dismissInOverlayPinPad()

        val pad = OverlayPinPadView(
            context = this,
            scope = serviceScope,
            storedPinHash = activeSettings.pinHash,
            hasBiometricOption = hasBiometric,
            isEmergencyNoSecurityMode = emergencyNoSecurity,
            onUnlocked = {
                val token = OverlayRuntimeState.getCurrentToken()
                if (token != null && OverlayRuntimeState.consumeAndVerifyToken(token)) {
                    triggerSubtleHaptic()
                    teardownAndStop()
                }
            },
            onRequestBiometric = {
                dismissInOverlayPinPad()
                launchUnlockFlow()
            },
            onDismiss = {
                dismissInOverlayPinPad()
            }
        )

        root.addView(
            pad,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        pinPadContainer = pad
    }

    private fun dismissInOverlayPinPad() {
        val root = mainShieldView
        val pad = pinPadContainer
        if (root != null && pad != null) {
            root.removeView(pad)
        }
        pinPadContainer = null
    }

    private fun removeAllOverlays() {
        dismissInOverlayPinPad()
        mainShieldView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        mainShieldView = null
        hudPillView = null
        hudStatusText = null

        partialBlurViews.forEach { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        partialBlurViews.clear()
    }

    private fun teardownAndStop() {
        timerJob?.cancel()
        hudFadeJob?.cancel()
        removeAllOverlays()
        OverlayRuntimeState.markUnlocked()
        requestQuickSettingsTileRefresh()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun requestQuickSettingsTileRefresh() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(
                    this,
                    ComponentName(this, PrivacyTileService::class.java)
                )
            }
        }
    }

    private fun startForegroundWithNotification(remainingLabel: String?) {
        val notification = buildNotification(remainingLabel)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(remainingLabel: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(remainingLabel))
    }

    private fun buildNotification(remainingLabel: String?): Notification {
        val unlockIntent = Intent(this, BiometricUnlockActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }
        val unlockPendingIntent = PendingIntent.getActivity(
            this,
            101,
            unlockIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (remainingLabel != null) {
            getString(R.string.notif_body_timed, remainingLabel)
        } else {
            getString(R.string.notif_body_unlimited)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_privacy_lock)
            .setContentTitle(getString(R.string.notif_title_locked))
            .setContentText(contentText)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(unlockPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun getScreenDimensions(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
    }

    private fun triggerSubtleHaptic() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(24L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(24L)
            }
        }
    }

    private fun formatDuration(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val secs = totalSeconds % 60
        return if (hours > 0) {
            String.format("%02d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format("%02d:%02d", minutes, secs)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    override fun onDestroy() {
        timerJob?.cancel()
        hudFadeJob?.cancel()
        removeAllOverlays()
        OverlayRuntimeState.markUnlocked()
        requestQuickSettingsTileRefresh()
        serviceScope.cancel()
        super.onDestroy()
    }
}
