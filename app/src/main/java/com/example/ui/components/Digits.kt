package com.example.ui.components

/** Shows western digits as Persian ones, so numbers match the text around them. */
fun String.toPersianDigits(): String = buildString(length) {
    for (c in this@toPersianDigits) append(if (c in '0'..'9') '۰' + (c - '0') else c)
}

fun Int.fa(): String = toString().toPersianDigits()

/** "1:04:09" or "04:09", in Persian digits. */
fun clockFa(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    fun two(v: Long) = v.toString().padStart(2, '0')
    return (if (h > 0) "$h:${two(m)}:${two(s)}" else "${two(m)}:${two(s)}").toPersianDigits()
}

/** "۴۵ دقیقه", "۲ ساعت" or "۱ ساعت و ۳۰ دقیقه". */
fun durationFa(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "${m.fa()} دقیقه"
        m == 0 -> "${h.fa()} ساعت"
        else -> "${h.fa()} ساعت و ${m.fa()} دقیقه"
    }
}
