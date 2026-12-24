@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BlurMode
import com.example.data.DefaultBlurRegions
import com.example.data.PrivacySettings
import com.example.data.ScreenTimeoutOption
import com.example.ui.DeviceCapabilitiesState
import com.example.ui.PrivacyUiState
import com.example.ui.components.ListGroup
import com.example.ui.components.LockEmblem
import com.example.ui.components.LockGlyph
import com.example.ui.components.PageColumn
import com.example.ui.components.PhonePreview
import com.example.ui.components.Section
import com.example.ui.components.ShapedIcon
import com.example.ui.components.clockFa
import com.example.ui.components.durationFa
import com.example.ui.components.fa
import com.example.ui.components.groupRowColors

private val DeviceCapabilitiesState.hasUnlockMethod: Boolean
    get() = isDeviceSecure || hasBiometricEnrolled

@Composable
fun HomeScreen(
    uiState: PrivacyUiState,
    onActivateShield: () -> Unit,
    onUnlockShield: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onRequestAddQuickTile: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onSelectTimeout: (ScreenTimeoutOption) -> Unit,
    onChangeCustomMinutes: (Int) -> Unit,
    onSelectBlurMode: (BlurMode) -> Unit,
    onOpenBlurZonesStudio: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val caps = uiState.capabilities
    val canUnlock = caps.hasUnlockMethod || uiState.settings.hasCustomPin
    val ready = caps.isLockServiceEnabled && canUnlock

    PageColumn(
        modifier = modifier,
        bottomPadding = contentPadding.calculateBottomPadding()
    ) {
        Hero(
            uiState = uiState,
            ready = ready,
            onAction = {
                when {
                    uiState.runtime.isLocked -> onUnlockShield()
                    !caps.isLockServiceEnabled -> onOpenAccessibilitySettings()
                    !canUnlock -> onOpenSecuritySettings()
                    else -> onActivateShield()
                }
            },
            modifier = Modifier.padding(
                top = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
            )
        )

        AnimatedVisibility(
            visible = !ready,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            SetupSection(
                serviceEnabled = caps.isLockServiceEnabled,
                canUnlock = canUnlock,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenAppInfo = onOpenAppInfo,
                onOpenSecuritySettings = onOpenSecuritySettings
            )
        }

        Section(title = "چه چیزی دیده شود؟") {
            ViewModePicker(uiState.settings, onSelectBlurMode)
            AnimatedVisibility(visible = uiState.settings.blurMode != BlurMode.TRANSPARENT) {
                FilledTonalButton(
                    onClick = onOpenBlurZonesStudio,
                    shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                    contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .heightIn(min = ButtonDefaults.MediumContainerHeight)
                        .testTag("open_blur_studio_button")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (uiState.settings.blurMode == BlurMode.PARTIAL_BLUR) {
                            "انتخاب بخش‌های محو"
                        } else {
                            "تنظیم شدت محو"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        Section(title = "صفحه چقدر روشن بماند؟") {
            TimeoutPicker(uiState.settings, onSelectTimeout, onChangeCustomMinutes)
        }

        TileCard(onRequestAddQuickTile)
    }
}

@Composable
private fun Hero(
    uiState: PrivacyUiState,
    ready: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val locked = uiState.runtime.isLocked
    val effects = MaterialTheme.motionScheme.slowEffectsSpec<Color>()
    val container by animateColorAsState(
        if (locked) colors.tertiaryContainer else colors.primaryContainer, effects, label = "hero"
    )
    val onContainer by animateColorAsState(
        if (locked) colors.onTertiaryContainer else colors.onPrimaryContainer, effects, label = "on_hero"
    )
    val emblem by animateColorAsState(
        if (locked) colors.tertiary else colors.primary, effects, label = "emblem"
    )
    val onEmblem by animateColorAsState(
        if (locked) colors.onTertiary else colors.onPrimary, effects, label = "on_emblem"
    )

    Surface(
        color = container,
        contentColor = onContainer,
        shape = MaterialTheme.shapes.extraExtraLarge,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 24.dp)
        ) {
            LockEmblem(
                locked = locked,
                alive = locked,
                containerColor = emblem,
                contentColor = onEmblem,
                modifier = Modifier.size(176.dp)
            )
            Spacer(Modifier.height(20.dp))
            AnimatedContent(
                targetState = when {
                    locked -> HeroText.Locked
                    ready -> HeroText.Ready
                    else -> HeroText.Setup
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "hero_text",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            ) { state ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.displaySmallEmphasized,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = state.body,
                        style = MaterialTheme.typography.bodyLarge.copy(lineBreak = LineBreak.Heading),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 340.dp)
                    )
                }
            }
            if (locked) {
                val remaining = uiState.runtime.remainingSeconds
                Text(
                    text = remaining?.let { "${clockFa(it)} مانده" }
                        ?: "${clockFa(uiState.runtime.elapsedSeconds)} گذشته",
                    style = MaterialTheme.typography.headlineMediumEmphasized.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Spacer(Modifier.height(24.dp))
            val height = ButtonDefaults.LargeContainerHeight
            Button(
                onClick = onAction,
                shapes = ButtonDefaults.shapesFor(height),
                colors = ButtonDefaults.buttonColors(containerColor = emblem, contentColor = onEmblem),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = height)
                    .testTag("master_shield_button")
            ) {
                Text(
                    text = when {
                        locked -> "باز کردن قفل"
                        ready -> "قفل کردن صفحه"
                        !uiState.capabilities.isLockServiceEnabled -> "روشن کردن قفل"
                        else -> "تنظیم قفل گوشی"
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized
                )
            }
        }
    }
}

private enum class HeroText(val title: String, val body: String) {
    Setup("اول راه‌اندازی", "چند ثانیه وقت می‌گیرد و فقط یک بار لازم است."),
    Ready("آماده‌ی قفل", "صفحه روشن می‌ماند، ولی به هیچ لمسی جواب نمی‌دهد."),
    Locked("قفل است", "فقط با اثر انگشت، چهره یا رمز باز می‌شود.")
}

@Composable
private fun SetupSection(
    serviceEnabled: Boolean,
    canUnlock: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenSecuritySettings: () -> Unit
) {
    val done = listOf(serviceEnabled, canUnlock).count { it }
    Section(title = "راه‌اندازی", supporting = "${done.fa()} از ۲ انجام شد") {
        LinearWavyProgressIndicator(
            progress = { done / 2f },
            modifier = Modifier
                .padding(bottom = 16.dp)
                .fillMaxWidth()
        )
        ListGroup {
            SetupStep(
                icon = Icons.Rounded.TouchApp,
                title = "اجازه‌ی قفل کردن لمس",
                body = "در فهرست دسترس‌پذیری، Privacy Screen را روشن کنید. " +
                    "بدون آن نوار بالای صفحه باز می‌شود.",
                done = serviceEnabled,
                index = 0,
                onClick = onOpenAccessibilitySettings,
                tag = "setup_lock_service"
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Text(
                        text = "اگر خاکستری بود: اطلاعات برنامه را باز کنید، سه‌نقطه را بزنید و " +
                            "«اجازه‌ی تنظیمات محدودشده» را انتخاب کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    TextButton(
                        onClick = onOpenAppInfo,
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 0.dp),
                        modifier = Modifier.testTag("setup_app_info")
                    ) { Text("اطلاعات برنامه") }
                }
            }
            SetupStep(
                icon = Icons.Rounded.Fingerprint,
                title = "راهی برای باز کردن",
                body = "قفل صفحه‌ی گوشی یا اثر انگشت. رمز جدا هم در تنظیمات برنامه می‌شود گذاشت.",
                done = canUnlock,
                index = 1,
                onClick = onOpenSecuritySettings,
                tag = "setup_unlock_method"
            )
        }
    }
}

@Composable
private fun SetupStep(
    icon: ImageVector,
    title: String,
    body: String,
    done: Boolean,
    index: Int,
    onClick: () -> Unit,
    tag: String,
    extra: @Composable () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    SegmentedListItem(
        onClick = onClick,
        enabled = !done,
        shapes = ListItemDefaults.segmentedShapes(index, 2),
        colors = groupRowColors(),
        verticalAlignment = Alignment.Top,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag(tag),
        leadingContent = {
            ShapedIcon(
                icon = if (done) Icons.Rounded.Check else icon,
                shape = (if (done) MaterialShapes.Cookie9Sided else MaterialShapes.Cookie4Sided).toShape(),
                containerColor = if (done) colors.primary else colors.tertiaryContainer,
                contentColor = if (done) colors.onPrimary else colors.onTertiaryContainer
            )
        },
        supportingContent = {
            Column {
                Text(if (done) "انجام شد" else body, style = MaterialTheme.typography.bodyMedium)
                if (!done) extra()
            }
        }
    ) { Text(title, style = MaterialTheme.typography.titleMedium) }
}

private val BlurMode.shortTitle: String
    get() = when (this) {
        BlurMode.TRANSPARENT -> "همه‌چیز"
        BlurMode.PARTIAL_BLUR -> "بخشی محو"
        BlurMode.FULL_BLUR -> "همه محو"
    }

@Composable
private fun ViewModePicker(settings: PrivacySettings, onSelect: (BlurMode) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
    ) {
        listOf(BlurMode.TRANSPARENT, BlurMode.PARTIAL_BLUR, BlurMode.FULL_BLUR).forEach { mode ->
            ModeCard(
                mode = mode,
                settings = settings,
                selected = settings.blurMode == mode,
                onClick = { onSelect(mode) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ModeCard(
    mode: BlurMode,
    settings: PrivacySettings,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val corner by animateDpAsState(
        if (selected) 36.dp else 16.dp, motion.defaultSpatialSpec(), label = "corner"
    )
    val container by animateColorAsState(
        if (selected) colors.primary else colors.surfaceContainer,
        motion.defaultEffectsSpec(),
        label = "container"
    )
    Surface(
        selected = selected,
        onClick = onClick,
        color = container,
        contentColor = if (selected) colors.onPrimary else colors.onSurface,
        shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
        modifier = modifier
            .semantics { role = Role.RadioButton }
            .testTag("blur_mode_${mode.name.lowercase()}")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 16.dp, bottom = 12.dp, start = 8.dp, end = 8.dp)
        ) {
            PhonePreview(
                mode = mode,
                // Always show an example, even when the person has not picked any area yet.
                regions = settings.blurRegions.ifEmpty { DefaultBlurRegions },
                blurIntensityPx = settings.blurIntensityPx.coerceAtLeast(48),
                frostOpacity = settings.frostOpacity,
                cornerRadius = 14.dp,
                borderWidth = 2.dp,
                modifier = Modifier
                    .width(68.dp)
                    .aspectRatio(9f / 18f)
            )
            Text(
                text = mode.shortTitle,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

@Composable
private fun TimeoutPicker(
    settings: PrivacySettings,
    onSelect: (ScreenTimeoutOption) -> Unit,
    onChangeCustomMinutes: (Int) -> Unit
) {
    val rows = ScreenTimeoutOption.entries.chunked(3)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.selectableGroup()
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                row.forEachIndexed { i, option ->
                    ToggleButton(
                        checked = settings.timeoutOption == option,
                        onCheckedChange = { onSelect(option) },
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            row.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .semantics { role = Role.RadioButton }
                            .testTag("timeout_chip_${option.name.lowercase()}")
                    ) {
                        Text(option.labelFa, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                }
            }
        }
    }
    AnimatedVisibility(visible = settings.timeoutOption == ScreenTimeoutOption.CUSTOM) {
        CustomMinutes(settings.customTimeoutMinutes, onChangeCustomMinutes)
    }
}

@Composable
private fun CustomMinutes(minutes: Int, onChange: (Int) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            StepButton(Icons.Rounded.Remove, "پنج دقیقه کمتر", minutes > 5, "custom_timeout_minus") {
                onChange((minutes - 5).coerceAtLeast(5))
            }
            Text(
                text = durationFa(minutes),
                style = MaterialTheme.typography.titleLargeEmphasized,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
            StepButton(Icons.Rounded.Add, "پنج دقیقه بیشتر", minutes < 480, "custom_timeout_plus") {
                onChange((minutes + 5).coerceAtMost(480))
            }
        }
    }
}

@Composable
private fun StepButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier
            .size(56.dp)
            .testTag(tag)
    ) { Icon(icon, contentDescription = description) }
}

/** A picture of the Quick Settings tile next to the button that adds it. */
@Composable
private fun TileCard(onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
        shape = MaterialTheme.shapes.extraLargeIncreased,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(24.dp)) {
            TilePicture()
            Text("از هر برنامه‌ای، با یک ضربه", style = MaterialTheme.typography.titleLargeEmphasized)
            Text(
                "دکمه‌ی قفل را به تنظیمات سریع گوشی اضافه کنید.",
                style = MaterialTheme.typography.bodyMedium
            )
            FilledTonalButton(
                onClick = onAdd,
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.secondary, contentColor = colors.onSecondary
                ),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                modifier = Modifier
                    .padding(top = 16.dp)
                    .heightIn(min = ButtonDefaults.MediumContainerHeight)
                    .testTag("add_qs_tile_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("اضافه کردن دکمه", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** The Quick Settings panel with the app's tile switched on, between two blank ones. */
@Composable
private fun TilePicture() {
    val colors = MaterialTheme.colorScheme
    val blank = colors.onSecondaryContainer.copy(alpha = 0.12f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .padding(bottom = 20.dp)
            .fillMaxWidth()
            .height(64.dp)
            .clearAndSetSemantics {}
    ) {
        Box(Modifier.size(64.dp).background(blank, CircleShape))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(colors.primary, MaterialTheme.shapes.largeIncreased)
                .padding(horizontal = 16.dp)
        ) {
            LockGlyph(
                locked = true,
                color = colors.onPrimary,
                keyholeColor = colors.primary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                stringResource(R.string.qs_tile_label),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(Modifier.size(64.dp).background(blank, CircleShape))
    }
}
