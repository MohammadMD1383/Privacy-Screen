package com.example.data

enum class BlurMode(val titleFa: String, val subtitleFa: String) {
    TRANSPARENT(
        titleFa = "شفاف کامل",
        subtitleFa = "نمایش کامل برنامه زیرین • فقط قفل لمس"
    ),
    FULL_BLUR(
        titleFa = "محو کل صفحه",
        subtitleFa = "مخفی‌سازی کل محتوا با شیشه مات و بلر"
    ),
    PARTIAL_BLUR(
        titleFa = "محو بخش‌های انتخابی",
        subtitleFa = "مخفی کردن نواحی حساس و نمایش بقیه صفحه"
    )
}

enum class ScreenTimeoutOption(val minutes: Int?, val labelFa: String) {
    UNLIMITED(null, "نامحدود"),
    MIN_15(15, "۱۵ دقیقه"),
    MIN_30(30, "۳۰ دقیقه"),
    MIN_60(60, "۱ ساعت"),
    MIN_120(120, "۲ ساعت"),
    CUSTOM(45, "دلخواه")
}

enum class UnlockTrigger(val titleFa: String, val subtitleFa: String) {
    DOUBLE_TAP(
        titleFa = "دو ضربه سریع روی صفحه",
        subtitleFa = "دو بار لمس روی صفحه قفل، حسگر بیومتریک را فعال می‌کند"
    ),
    LONG_PRESS(
        titleFa = "نگه داشتن انگشت (۱ ثانیه)",
        subtitleFa = "جلوگیری از فعال شدن تصادفی پنجره بازگشایی"
    ),
    FLOATING_BEACON(
        titleFa = "آیکون محو اثر انگشت",
        subtitleFa = "فقط با لمس دکمه کوچک قفل در پایین صفحه بازگشایی آغاز می‌شود"
    )
}

/**
 * Normalized [0f..1f] rectangle on screen so privacy blur regions adapt to any display resolution.
 */
data class BlurRegion(
    val id: String,
    val label: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val isEnabled: Boolean = true
) {
    fun normalized(): BlurRegion {
        val clampedLeft = left.coerceIn(0f, 0.85f)
        val clampedTop = top.coerceIn(0f, 0.85f)
        val clampedRight = right.coerceIn(clampedLeft + 0.12f, 1f)
        val clampedBottom = bottom.coerceIn(clampedTop + 0.08f, 1f)
        return copy(
            left = clampedLeft,
            top = clampedTop,
            right = clampedRight,
            bottom = clampedBottom
        )
    }
}

data class PrivacySettings(
    val blurMode: BlurMode = BlurMode.TRANSPARENT,
    val blurIntensityPx: Int = 52,
    val frostOpacity: Float = 0.55f,
    val timeoutOption: ScreenTimeoutOption = ScreenTimeoutOption.UNLIMITED,
    val customTimeoutMinutes: Int = 45,
    val unlockTrigger: UnlockTrigger = UnlockTrigger.DOUBLE_TAP,
    val seamlessBiometric: Boolean = true,
    val stealthIndicator: Boolean = true,
    val hasCustomPin: Boolean = false,
    val pinHash: String = "",
    val blurRegions: List<BlurRegion> = DefaultBlurRegions
) {
    fun effectiveTimeoutSeconds(): Long? {
        return when (timeoutOption) {
            ScreenTimeoutOption.UNLIMITED -> null
            ScreenTimeoutOption.CUSTOM -> customTimeoutMinutes.coerceIn(1, 480) * 60L
            else -> (timeoutOption.minutes ?: 30) * 60L
        }
    }
}

val DefaultBlurRegions: List<BlurRegion> = listOf(
    BlurRegion(
        id = "zone_header",
        label = "نوار بالای صفحه / نام مخاطب",
        left = 0.04f,
        top = 0.05f,
        right = 0.96f,
        bottom = 0.19f,
        isEnabled = true
    ),
    BlurRegion(
        id = "zone_center",
        label = "بخش میانی / پیام‌ها",
        left = 0.05f,
        top = 0.34f,
        right = 0.95f,
        bottom = 0.64f,
        isEnabled = false
    )
)
