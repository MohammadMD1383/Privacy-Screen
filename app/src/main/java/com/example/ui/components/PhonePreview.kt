package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.BlurMode
import com.example.data.BlurRegion
import com.example.data.PrivacySettings
import com.example.service.ShieldWindows

/**
 * A phone showing a video upload, with the chosen blur applied to it for real. Works at any size,
 * from the small mode cards to the full blur editor.
 *
 * Coordinates are physical (left is left), whatever the language direction is.
 */
@Composable
fun PhonePreview(
    mode: BlurMode,
    regions: List<BlurRegion>,
    blurIntensityPx: Int,
    frostOpacity: Float,
    modifier: Modifier = Modifier,
    blurSupported: Boolean = true,
    cornerRadius: Dp = 32.dp,
    borderWidth: Dp = 4.dp,
    overlay: @Composable BoxWithConstraintsScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(cornerRadius)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier
                .clip(shape)
                .background(colors.surfaceContainerLowest)
        ) {
            val screenW = maxWidth
            val screenH = maxHeight
            // The setting is in pixels of a real screen, about 400 dp wide. Scale it to this one.
            val blur = (blurIntensityPx / 2.6f * (screenW / 400.dp)).coerceAtLeast(1.5f).dp

            SampleApp(Modifier.fillMaxSize())

            when (mode) {
                BlurMode.TRANSPARENT -> Unit
                BlurMode.FULL_BLUR -> Frosted(
                    blur, frostOpacity, blurSupported, screenW, screenH, 0.dp, 0.dp, Modifier.fillMaxSize()
                )
                BlurMode.PARTIAL_BLUR -> regions.filter { it.isEnabled }.forEach { r ->
                    val x = screenW * r.left
                    val y = screenH * r.top
                    Frosted(
                        blur, frostOpacity, blurSupported, screenW, screenH, x, y,
                        Modifier
                            .offset(x, y)
                            .size(screenW * (r.right - r.left), screenH * (r.bottom - r.top))
                            .clip(RoundedCornerShape(screenW * 0.045f))
                    )
                }
            }
            overlay()
            Box(Modifier.fillMaxSize().border(borderWidth, colors.outlineVariant, shape))
        }
    }
}

/** The part of the sample screen under this box, with the same blur and tint the lock uses. */
@Composable
private fun Frosted(
    blur: Dp,
    frostOpacity: Float,
    blurSupported: Boolean,
    screenW: Dp,
    screenH: Dp,
    x: Dp,
    y: Dp,
    modifier: Modifier
) {
    val canBlur = blurSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Box(modifier) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest))
        if (canBlur) {
            SampleApp(
                Modifier
                    .placedAt(-x, -y, screenW, screenH)
                    .blur(blur, BlurredEdgeTreatment.Rectangle)
            )
        }
        val settings = PrivacySettings(frostOpacity = frostOpacity)
        Box(Modifier.fillMaxSize().background(Color(ShieldWindows.frostColor(settings, canBlur))))
    }
}

/** Lays this out at a fixed size and position, ignoring how small the parent is. */
private fun Modifier.placedAt(x: Dp, y: Dp, width: Dp, height: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(
            Constraints.fixed(width.roundToPx(), height.roundToPx())
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place(x.roundToPx(), y.roundToPx())
        }
    }

/** Stand-in app content: an account header, a video being uploaded, and a private chat. */
@Composable
private fun SampleApp(modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val u = w / 100f
        fun bar(x: Float, y: Float, width: Float, height: Float, color: Color, r: Float = height / 2) =
            drawRoundRect(color, Offset(x * u, y), Size(width * u, height * u), CornerRadius(r * u))

        // Account header
        val top = h * 0.075f
        drawCircle(c.tertiary, 6f * u, Offset(13f * u, top + 6f * u))
        bar(23f, top + 1.5f * u, 40f, 4f, c.onSurface)
        bar(23f, top + 7.5f * u, 26f, 3f, c.outline)

        // Video
        val videoTop = h * 0.18f
        val videoH = h * 0.24f
        drawRoundRect(
            c.primaryContainer, Offset(6f * u, videoTop), Size(88f * u, videoH), CornerRadius(6f * u)
        )
        val cx = 50f * u
        val cy = videoTop + videoH / 2
        drawCircle(c.primary, 10f * u, Offset(cx, cy))
        drawPath(
            Path().apply {
                moveTo(cx - 3f * u, cy - 4.5f * u)
                lineTo(cx + 5f * u, cy)
                lineTo(cx - 3f * u, cy + 4.5f * u)
                close()
            },
            c.onPrimary
        )

        // Upload progress
        val upTop = h * 0.45f
        bar(6f, upTop, 88f, 3f, c.secondaryContainer)
        bar(6f, upTop, 58f, 3f, c.primary)
        bar(6f, upTop + 7f * u, 34f, 3f, c.outline)

        // Chat
        var y = h * 0.55f
        val step = h * 0.085f
        listOf(Triple(6f, 52f, false), Triple(40f, 54f, true), Triple(6f, 38f, false), Triple(28f, 66f, true))
            .forEach { (x, width, mine) ->
                bar(x, y, width, 11f, if (mine) c.secondaryContainer else c.surfaceContainerHighest, 5f)
                bar(x + 5f, y + 4f * u, width - 14f, 3f, if (mine) c.onSecondaryContainer else c.onSurfaceVariant)
                y += step
            }
        bar(35f, h - 5f * u, 30f, 1.6f, c.onSurface)
    }
}
