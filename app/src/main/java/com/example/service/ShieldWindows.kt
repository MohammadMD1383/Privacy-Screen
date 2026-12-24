package com.example.service

import android.accessibilityservice.AccessibilityService
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.BlurMode
import com.example.data.BlurRegion
import com.example.data.PrivacySettings
import com.example.data.UnlockTrigger
import java.util.function.Consumer
import kotlin.math.hypot

/**
 * The windows that make up the shield.
 *
 * They are accessibility overlays. Android draws those above the status bar, the notification shade
 * and the navigation bar, whereas an ordinary "display over other apps" window sits below all three.
 */
class ShieldWindows(
    private val service: AccessibilityService,
    private val onUnlockGesture: () -> Unit
) {
    private val windowManager =
        service.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var settings = PrivacySettings()
    private var root: ShieldRoot? = null
    private var hud: View? = null
    private var pinPad: View? = null
    private var keepAwake = true
    private var promptMode = false
    private val zoneDialogs = mutableListOf<Dialog>()
    private val zoneViews = mutableListOf<View>()
    private var blurListener: Consumer<Boolean>? = null

    private val fadeHud = Runnable { hud?.animate()?.alpha(hudRestAlpha())?.setDuration(350)?.start() }

    /** @throws RuntimeException when the system refuses the window. */
    fun show(settings: PrivacySettings, keepAwake: Boolean) {
        hide()
        this.settings = settings
        this.keepAwake = keepAwake
        val view = buildRoot()
        root = view
        attachAll(view)
        observeBlurSupport()
    }

    fun hide() {
        stopObservingBlurSupport()
        removeZones()
        hud?.removeCallbacks(fadeHud)
        root?.let { view ->
            view.cancelPendingUnlock()
            runCatching { windowManager.removeViewImmediate(view) }
        }
        root = null
        hud = null
        pinPad = null
        promptMode = false
    }

    /** Re-measures everything, for a rotation, a fold or a change in blur support. */
    fun relayout() {
        val view = root ?: return
        if (promptMode) {
            windowManager.updateViewLayout(view, shieldParams())
            return
        }
        removeZones()
        runCatching { windowManager.removeViewImmediate(view) }
        attachAll(view)
    }

    fun setKeepAwake(enabled: Boolean) {
        if (keepAwake == enabled) return
        keepAwake = enabled
        root?.let { windowManager.updateViewLayout(it, shieldParams()) }
    }

    /**
     * Makes way for the system's unlock prompt, which is drawn below accessibility overlays. Only a
     * strip over the status bar stays, so that the shade cannot be pulled down meanwhile.
     */
    fun setPromptMode(enabled: Boolean) {
        val view = root ?: return
        if (promptMode == enabled) return
        promptMode = enabled
        if (enabled) {
            dismissPinPad()
            removeZones()
        }
        hud?.visibility = if (enabled) View.GONE else View.VISIBLE
        applyRootBackground(view)
        if (enabled) windowManager.updateViewLayout(view, shieldParams()) else relayout()
    }

    fun showPinPad(pad: View) {
        val view = root ?: return
        dismissPinPad()
        view.addView(pad, FrameLayout.LayoutParams(MATCH, MATCH))
        pinPad = pad
    }

    fun dismissPinPad() {
        pinPad?.let { root?.removeView(it) }
        pinPad = null
    }

    /** Feeds a touch that the accessibility service took from the system into the shield's views. */
    fun dispatchTouch(event: MotionEvent) {
        root?.dispatchTouchEvent(event)
    }

    fun flashHud() {
        val pill = hud ?: return
        pill.removeCallbacks(fadeHud)
        pill.animate().alpha(0.95f).setDuration(140).start()
        pill.postDelayed(fadeHud, 2200L)
    }

    // Windows

    private fun attachAll(view: ShieldRoot) {
        applyRootBackground(view)
        val params = shieldParams()
        windowManager.addView(view, params)
        if (settings.blurMode != BlurMode.PARTIAL_BLUR) return

        settings.blurRegions.filter { it.isEnabled }.forEach { attachZone(it, params) }
        // Windows of one type stack in the order they were added. Adding the shield again puts the
        // hint and the PIN pad above the zones.
        windowManager.removeViewImmediate(view)
        windowManager.addView(view, shieldParams())
    }

    private fun shieldParams(): WindowManager.LayoutParams {
        val (width, height) = screenSize()
        var flags = BASE_FLAGS
        // From Android 14 the service receives touches before any window does. Older versions need
        // the shield to hold focus, because the back gesture goes to the focused window.
        if (promptMode || Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        if (keepAwake) flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        val blurAll = settings.blurMode == BlurMode.FULL_BLUR && !promptMode && isBlurAvailable()
        if (blurAll) flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND

        return WindowManager.LayoutParams(
            width,
            if (promptMode) statusBarHeight() else height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            coverSystemBars()
            if (blurAll && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = settings.blurIntensityPx
            }
        }
    }

    private fun attachZone(region: BlurRegion, shield: WindowManager.LayoutParams) {
        val (screenW, screenH) = screenSize()
        val x = (region.left * screenW).toInt()
        val y = (region.top * screenH).toInt()
        val width = ((region.right - region.left) * screenW).toInt()
        val height = ((region.bottom - region.top) * screenH).toInt()
        val content = buildZoneContent(region)
        val flags = BASE_FLAGS or
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            attachBlurredZone(content, shield, flags, x, y, width, height)
        } else {
            content.background = zoneBackground()
            val params = WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
            ).apply {
                coverSystemBars()
                this.x = x
                this.y = y
            }
            windowManager.addView(content, params)
            zoneViews.add(content)
        }
    }

    /**
     * A dialog, because only a Window can blur just the area it covers. The blur-behind flag that a
     * plain view is limited to blurs the entire screen.
     */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun attachBlurredZone(
        content: View,
        shield: WindowManager.LayoutParams,
        zoneFlags: Int,
        x: Int,
        y: Int,
        width: Int,
        height: Int
    ) {
        val dialog = Dialog(service, R.style.Theme_PrivacyScreen_BlurZone)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setContentView(content, ViewGroup.LayoutParams(MATCH, MATCH))
        dialog.window?.apply {
            setBackgroundDrawable(zoneBackground())
            setBackgroundBlurRadius(settings.blurIntensityPx)
            decorView.setPadding(0, 0, 0, 0)
            attributes = attributes.apply {
                type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                // A window with its own Window object does not pick up the service's token by itself.
                token = shield.token
                flags = zoneFlags
                this.width = width
                this.height = height
                coverSystemBars()
                this.x = x
                this.y = y
            }
        }
        dialog.show()
        zoneDialogs.add(dialog)
    }

    private fun removeZones() {
        zoneDialogs.forEach { runCatching { it.dismiss() } }
        zoneDialogs.clear()
        zoneViews.forEach { runCatching { windowManager.removeViewImmediate(it) } }
        zoneViews.clear()
    }

    private fun WindowManager.LayoutParams.coverSystemBars() {
        gravity = Gravity.TOP or Gravity.LEFT
        windowAnimations = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    // Blur

    private fun isBlurAvailable(): Boolean = isBlurAvailable(windowManager)

    /** Battery saver, for one, turns blur off while the shield is up. */
    private fun observeBlurSupport() {
        if (settings.blurMode == BlurMode.TRANSPARENT) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        var known = isBlurAvailable()
        val listener = Consumer<Boolean> { enabled ->
            if (enabled != known) {
                known = enabled
                relayout()
            }
        }
        blurListener = listener
        windowManager.addCrossWindowBlurEnabledListener(
            ContextCompat.getMainExecutor(service),
            listener
        )
    }

    private fun stopObservingBlurSupport() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        blurListener?.let(windowManager::removeCrossWindowBlurEnabledListener)
        blurListener = null
    }

    private fun applyRootBackground(view: View) {
        view.setBackgroundColor(
            if (settings.blurMode == BlurMode.FULL_BLUR && !promptMode) {
                frostColor(settings, isBlurAvailable())
            } else {
                Color.TRANSPARENT
            }
        )
    }

    private fun zoneBackground() = GradientDrawable().apply {
        setColor(frostColor(settings, isBlurAvailable()))
        cornerRadius = dp(18).toFloat()
        setStroke(dp(1), Color.argb(95, 44, 229, 198))
    }

    // Views

    private fun buildRoot(): ShieldRoot {
        val view = ShieldRoot()
        val pill = buildHud()
        view.addView(
            pill,
            FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                .apply { bottomMargin = dp(46) }
        )
        hud = pill
        return view
    }

    private fun buildHud(): View = TextView(service).apply {
        text = when (settings.unlockTrigger) {
            UnlockTrigger.DOUBLE_TAP -> "🔒 قفل فعال • دو ضربه برای بازگشایی"
            UnlockTrigger.LONG_PRESS -> "🔒 قفل فعال • ۱ ثانیه نگه دارید"
            UnlockTrigger.FLOATING_BEACON -> "🔒 لمس برای بازگشایی"
        }
        setTextColor(Color.parseColor("#E6F4F1"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        typeface = vazirFont()
        gravity = Gravity.CENTER
        minimumHeight = dp(48)
        setPadding(dp(18), dp(12), dp(18), dp(12))
        background = GradientDrawable().apply {
            setColor(Color.argb(205, 11, 19, 27))
            cornerRadius = dp(28).toFloat()
            setStroke(dp(1), Color.argb(120, 44, 229, 198))
        }
        alpha = hudRestAlpha()
        if (settings.unlockTrigger == UnlockTrigger.FLOATING_BEACON) {
            setOnClickListener { onUnlockGesture() }
        }
    }

    private fun hudRestAlpha(): Float = when {
        !settings.stealthIndicator -> 0.85f
        settings.unlockTrigger == UnlockTrigger.FLOATING_BEACON -> 0.28f
        else -> 0f
    }

    private fun buildZoneContent(region: BlurRegion): View = TextView(service).apply {
        text = "🔒 ${region.label}"
        setTextColor(Color.argb(175, 226, 238, 248))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = vazirFont()
        gravity = Gravity.CENTER
    }

    private fun vazirFont(): Typeface =
        runCatching { ResourcesCompat.getFont(service, R.font.vazirmatn) }.getOrNull()
            ?: Typeface.DEFAULT

    /** Swallows every touch and key, and recognises the gesture that asks to unlock. */
    private inner class ShieldRoot : FrameLayout(service) {
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private val holdToUnlock = Runnable { onUnlockGesture() }

        private val taps = GestureDetector(
            context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    flashHud()
                    return true
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    if (settings.unlockTrigger == UnlockTrigger.DOUBLE_TAP) {
                        onUnlockGesture()
                    } else {
                        flashHud()
                    }
                    return true
                }
            }
        )

        init {
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            isFocusableInTouchMode = true
        }

        fun cancelPendingUnlock() {
            removeCallbacks(holdToUnlock)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (promptMode || pinPad != null) return true
            taps.onTouchEvent(event)
            if (settings.unlockTrigger == UnlockTrigger.LONG_PRESS) trackHold(event)
            return true
        }

        private fun trackHold(event: MotionEvent) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    postDelayed(holdToUnlock, HOLD_MS)
                }
                MotionEvent.ACTION_MOVE ->
                    if (hypot(event.x - downX, event.y - downY) > touchSlop) cancelPendingUnlock()
                else -> cancelPendingUnlock()
            }
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean = true
    }

    // Measurements

    private fun screenSize(): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }

    private fun statusBarHeight(): Int {
        val measured = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.statusBars() or WindowInsets.Type.displayCutout()
            ).top
        } else {
            val id = service.resources.getIdentifier("status_bar_height", "dimen", "android")
            if (id != 0) service.resources.getDimensionPixelSize(id) else 0
        }
        return measured.coerceAtLeast(dp(24))
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        service.resources.displayMetrics
    ).toInt()

    companion object {
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private const val HOLD_MS = 1000L
        private const val BASE_FLAGS =
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        fun isBlurAvailable(windowManager: WindowManager): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                windowManager.isCrossWindowBlurEnabled

        /** Without real blur a see-through tint would leave text readable, so it turns solid. */
        fun frostColor(settings: PrivacySettings, blurAvailable: Boolean): Int {
            val alpha =
                if (blurAvailable) (settings.frostOpacity * 255).toInt().coerceIn(70, 240) else 255
            return Color.argb(alpha, 8, 14, 21)
        }
    }
}
