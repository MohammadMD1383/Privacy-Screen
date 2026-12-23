package com.example.service

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.PinSecurityManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Sleek frosted obsidian in-overlay PIN pad (and no-biometric safety unlock dialog)
 * rendered directly inside the overlay window without launching a separate full-screen activity.
 */
class OverlayPinPadView(
    context: Context,
    private val scope: CoroutineScope,
    private val storedPinHash: String,
    private val hasBiometricOption: Boolean,
    private val isEmergencyNoSecurityMode: Boolean,
    private val onUnlocked: () -> Unit,
    private val onRequestBiometric: () -> Unit,
    private val onDismiss: () -> Unit
) : FrameLayout(context) {

    private val entered = StringBuilder()
    private val dotsText: TextView
    private val statusText: TextView
    private var verifying = false

    private val vazirFont: Typeface? = runCatching {
        ResourcesCompat.getFont(context, R.font.vazirmatn)
    }.getOrNull()

    private val monoFont: Typeface? = runCatching {
        ResourcesCompat.getFont(context, R.font.jetbrains_mono)
    }.getOrNull()

    init {
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        setBackgroundColor(Color.argb(215, 8, 13, 18))
        isClickable = true
        isFocusable = true

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(26), dp(24), dp(22))
            background = GradientDrawable().apply {
                setColor(Color.argb(242, 16, 25, 35))
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), Color.argb(95, 44, 229, 198))
            }
        }

        val title = TextView(context).apply {
            text = if (isEmergencyNoSecurityMode) {
                "بازگشایی اضطراری Privacy Screen"
            } else {
                "ورود رمز Privacy Screen"
            }
            setTextColor(Color.parseColor("#F1F5F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = vazirFont ?: Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        card.addView(title)

        statusText = TextView(context).apply {
            text = if (isEmergencyNoSecurityMode) {
                "هیچ قفل بیومتریک، رمز گوشی یا رمز برنامه‌ای تنظیم نشده است."
            } else {
                "رمز ۴ تا ۸ رقمی خود را وارد کنید"
            }
            setTextColor(Color.parseColor("#94A8BD"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = vazirFont ?: Typeface.DEFAULT
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(14))
        }
        card.addView(statusText)

        dotsText = TextView(context).apply {
            text = "○ ○ ○ ○"
            setTextColor(Color.parseColor("#2CE5C6"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = monoFont ?: Typeface.MONOSPACE
            gravity = Gravity.CENTER
            letterSpacing = 0.2f
            setPadding(0, dp(4), 0, dp(18))
            visibility = if (isEmergencyNoSecurityMode) View.GONE else View.VISIBLE
        }
        card.addView(dotsText)

        if (isEmergencyNoSecurityMode) {
            val unlockBtn = createActionPill(
                label = "بازگشایی صفحه",
                bgColor = Color.parseColor("#2CE5C6"),
                textColor = Color.parseColor("#00382F")
            ) {
                onUnlocked()
            }
            card.addView(
                unlockBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(52)
                ).apply { topMargin = dp(8) }
            )
        } else {
            val keypad = buildKeypadGrid()
            card.addView(keypad)
        }

        val footerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        }

        if (hasBiometricOption && !isEmergencyNoSecurityMode) {
            val bioBtn = createActionPill(
                label = "اثر انگشت / چهره",
                bgColor = Color.argb(45, 44, 229, 198),
                textColor = Color.parseColor("#9DF7E6")
            ) {
                onRequestBiometric()
            }
            footerRow.addView(
                bioBtn,
                LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) }
            )
        }

        val cancelBtn = createActionPill(
            label = "بستن",
            bgColor = Color.argb(40, 148, 168, 189),
            textColor = Color.parseColor("#CBD5E1")
        ) {
            onDismiss()
        }
        footerRow.addView(
            cancelBtn,
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )
        card.addView(
            footerRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val cardParams = LayoutParams(
            dp(320),
            LayoutParams.WRAP_CONTENT,
            Gravity.CENTER
        )
        addView(card, cardParams)
    }

    private fun buildKeypadGrid(): GridLayout {
        val grid = GridLayout(context).apply {
            columnCount = 3
            rowCount = 4
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }

        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "✓")
        keys.forEach { key ->
            val btn = TextView(context).apply {
                text = key
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (key == "✓" || key == "⌫") 20f else 22f)
                typeface = monoFont ?: Typeface.DEFAULT_BOLD
                setTextColor(
                    when (key) {
                        "✓" -> Color.parseColor("#00382F")
                        "⌫" -> Color.parseColor("#F5A623")
                        else -> Color.parseColor("#F1F5F9")
                    }
                )
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(
                        when (key) {
                            "✓" -> Color.parseColor("#2CE5C6")
                            "⌫" -> Color.argb(38, 245, 166, 35)
                            else -> Color.argb(42, 255, 255, 255)
                        }
                    )
                    if (key != "✓") {
                        setStroke(dp(1), Color.argb(40, 255, 255, 255))
                    }
                }
                isClickable = true
                contentDescription = when (key) {
                    "⌫" -> "پاک کردن رقم"
                    "✓" -> "تأیید رمز"
                    else -> "عدد $key"
                }
                setOnClickListener { handleKeyPress(key) }
            }

            val params = GridLayout.LayoutParams().apply {
                width = dp(68)
                height = dp(68)
                setMargins(dp(8), dp(6), dp(8), dp(6))
            }
            grid.addView(btn, params)
        }
        return grid
    }

    private fun handleKeyPress(key: String) {
        if (verifying) return
        val lockoutSec = OverlayRuntimeState.remainingPinLockoutSeconds()
        if (lockoutSec > 0L) {
            statusText.text = "تلاش زیاد! لطفاً $lockoutSec ثانیه صبر کنید"
            statusText.setTextColor(Color.parseColor("#FF6B7A"))
            return
        }

        when (key) {
            "⌫" -> {
                if (entered.isNotEmpty()) {
                    entered.deleteCharAt(entered.length - 1)
                    refreshDots()
                }
            }
            "✓" -> submitPin()
            else -> {
                if (entered.length < 8) {
                    entered.append(key)
                    refreshDots()
                }
            }
        }
    }

    private fun refreshDots() {
        val count = entered.length
        dotsText.text = if (count == 0) {
            "○ ○ ○ ○"
        } else {
            val filled = "● ".repeat(count).trim()
            val empty = if (count < 4) " " + "○ ".repeat(4 - count).trim() else ""
            filled + empty
        }
        statusText.text = "رمز ۴ تا ۸ رقمی خود را وارد کنید"
        statusText.setTextColor(Color.parseColor("#94A8BD"))
    }

    private fun submitPin() {
        val candidate = entered.toString()
        if (!PinSecurityManager.isValidPinFormat(candidate)) {
            statusText.text = "رمز باید بین ۴ تا ۸ رقم باشد"
            statusText.setTextColor(Color.parseColor("#F5A623"))
            return
        }
        verifying = true
        statusText.text = "در حال بررسی..."
        statusText.setTextColor(Color.parseColor("#2CE5C6"))

        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                PinSecurityManager.verifyPin(candidate, storedPinHash)
            }
            verifying = false
            if (ok) {
                entered.clear()
                onUnlocked()
            } else {
                entered.clear()
                refreshDots()
                val lockoutUntil = OverlayRuntimeState.recordFailedPinAttempt()
                if (lockoutUntil > 0L) {
                    statusText.text = "۵ تلاش ناموفق! قفل موقت ۳۰ ثانیه‌ای فعال شد"
                } else {
                    statusText.text = "رمز نادرست است. دوباره تلاش کنید"
                }
                statusText.setTextColor(Color.parseColor("#FF6B7A"))
            }
        }
    }

    private fun createActionPill(
        label: String,
        bgColor: Int,
        textColor: Int,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = vazirFont ?: Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dp(24).toFloat()
            }
            isClickable = true
            setOnClickListener { onClick() }
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
