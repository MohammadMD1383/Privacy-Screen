@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

const val MIN_PIN_LENGTH = 4
const val MAX_PIN_LENGTH = 8

/** The status line above the keypad. [errorCount] grows on each new error, which shakes the dots. */
data class PinMessage(val text: String, val isError: Boolean = false, val errorCount: Int = 0)

/**
 * The keypad used both to set the app PIN and to unlock with it. It holds no state: the caller
 * owns the digits. Each digit appears as a different shape, so progress is easy to see and the
 * digits stay hidden.
 */
@Composable
fun PinEntry(
    length: Int,
    message: PinMessage,
    checking: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (message.isError) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            minLines = 1,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        PinShapes(length, message.errorCount, checking)
        Keypad(
            enabled = enabled && !checking,
            canSubmit = length >= MIN_PIN_LENGTH,
            onDigit = onDigit,
            onBackspace = onBackspace,
            onSubmit = onSubmit
        )
    }
}

@Composable
private fun PinShapes(length: Int, errorCount: Int, checking: Boolean) {
    val shake = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(errorCount) {
        if (errorCount > 0) {
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
            shake.animateTo(
                0f,
                keyframes {
                    durationMillis = 420
                    -18f at 60
                    16f at 140
                    -11f at 220
                    7f at 300
                }
            )
        }
    }
    val shapes = listOf(
        MaterialShapes.Clover4Leaf,
        MaterialShapes.Sunny,
        MaterialShapes.Gem,
        MaterialShapes.Cookie4Sided,
        MaterialShapes.Flower,
        MaterialShapes.Pentagon,
        MaterialShapes.Cookie9Sided,
        MaterialShapes.Heart
    )
    val colors = MaterialTheme.colorScheme
    AnimatedContent(targetState = checking, label = "pin_checking") { busy ->
        Box(Modifier.height(80.dp), contentAlignment = Alignment.Center) {
            if (busy) {
                LoadingIndicator(Modifier.size(56.dp))
            } else {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .graphicsLayer { translationX = shake.value * density }
                            .semantics {
                                contentDescription = "رمز"
                                stateDescription = "${length.fa()} رقم وارد شده"
                            }
                    ) {
                        repeat(maxOf(length, MIN_PIN_LENGTH)) { i ->
                            key(i) {
                                val filled = i < length
                                val size by animateDpAsState(
                                    if (filled) 26.dp else 12.dp,
                                    MaterialTheme.motionScheme.fastSpatialSpec(),
                                    label = "pin_shape"
                                )
                                Box(
                                    Modifier
                                        .size(size.coerceAtLeast(1.dp))
                                        .background(
                                            if (filled) colors.primary else colors.outlineVariant,
                                            if (filled) shapes[i % shapes.size].toShape() else CircleShape
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Keypad(
    enabled: Boolean,
    canSubmit: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    // Phone keypads run left to right in Persian too.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .widthIn(max = 288.dp)
                .alpha(if (enabled) 1f else 0.5f)
        ) {
            listOf("123", "456", "789").forEach { row ->
                KeyRow {
                    row.forEach { digit -> DigitKey(digit, enabled, onDigit) }
                }
            }
            KeyRow {
                Key(
                    onClick = onBackspace,
                    enabled = enabled,
                    container = colors.secondaryContainer,
                    content = colors.onSecondaryContainer,
                    label = "پاک کردن رقم",
                    tag = "pin_backspace"
                ) { Icon(Icons.AutoMirrored.Rounded.Backspace, null, Modifier.size(28.dp)) }
                DigitKey('0', enabled, onDigit)
                Key(
                    onClick = onSubmit,
                    enabled = enabled && canSubmit,
                    container = if (canSubmit) colors.primary else colors.surfaceContainerHighest,
                    content = if (canSubmit) colors.onPrimary else colors.outline,
                    label = "تأیید رمز",
                    tag = "pin_submit"
                ) { Icon(Icons.Rounded.Check, null, Modifier.size(32.dp)) }
            }
        }
    }
}

@Composable
private fun KeyRow(content: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

@Composable
private fun RowScope.DigitKey(digit: Char, enabled: Boolean, onDigit: (Char) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = digit.toString().toPersianDigits()
    Key(
        onClick = { onDigit(digit) },
        enabled = enabled,
        container = colors.surfaceContainerHighest,
        content = colors.onSurface,
        label = text,
        tag = "pin_key_$digit"
    ) { Text(text, style = MaterialTheme.typography.headlineLargeEmphasized) }
}

/** A round key that squares off and lights up under the finger. */
@Composable
private fun RowScope.Key(
    onClick: () -> Unit,
    enabled: Boolean,
    container: Color,
    content: Color,
    label: String,
    tag: String,
    face: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val motion = MaterialTheme.motionScheme
    val corner by animateDpAsState(
        if (pressed) 18.dp else 36.dp, motion.fastSpatialSpec(), label = "key_corner"
    )
    val color by animateColorAsState(container, motion.fastEffectsSpec(), label = "key_color")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(1f)
            .height(72.dp)
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(color)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                enabled = enabled,
                role = Role.Button
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                onClick()
            }
            .semantics { contentDescription = label }
            .testTag(tag)
    ) {
        CompositionLocalProvider(LocalContentColor provides content) { face() }
    }
}
