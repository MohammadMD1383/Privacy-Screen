package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BlurMode
import com.example.data.ScreenTimeoutOption
import com.example.ui.PrivacyUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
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
    modifier: Modifier = Modifier
) {
    val isLocked = uiState.runtime.isLocked
    val lockServiceEnabled = uiState.capabilities.isLockServiceEnabled
    val colorScheme = MaterialTheme.colorScheme

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            HeroShieldCard(
                uiState = uiState,
                onPrimaryAction = {
                    when {
                        !lockServiceEnabled -> onOpenAccessibilitySettings()
                        isLocked -> onUnlockShield()
                        else -> onActivateShield()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            )
        }

        // Quick Settings Control Center Tile Card
        item {
            QuickSettingsTileCard(
                supportsOneTapPrompt = uiState.capabilities.supportsAddTilePrompt,
                onAddTileClick = onRequestAddQuickTile,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            )
        }

        // System Permissions & Hardware Readiness
        item {
            ReadinessSectionCard(
                uiState = uiState,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onOpenAppInfo = onOpenAppInfo,
                onOpenSecuritySettings = onOpenSecuritySettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            )
        }

        // Keep-Screen-Awake Timeout Selector
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                border = BorderStroke(1.dp, colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "مدت روشن ماندن صفحه",
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "صفحه در طول آپلود یا فعالیت‌های طولانی خاموش نمی‌شود",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScreenTimeoutOption.entries.forEach { option ->
                            val selected = uiState.settings.timeoutOption == option
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectTimeout(option) },
                                label = {
                                    Text(
                                        text = if (option == ScreenTimeoutOption.CUSTOM && selected) {
                                            "${uiState.settings.customTimeoutMinutes} دقیقه"
                                        } else {
                                            option.labelFa
                                        },
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colorScheme.primaryContainer,
                                    selectedLabelColor = colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("timeout_chip_${option.name.lowercase()}")
                            )
                        }
                    }

                    AnimatedVisibility(visible = uiState.settings.timeoutOption == ScreenTimeoutOption.CUSTOM) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colorScheme.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "زمان دلخواه (دقیقه):",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        onChangeCustomMinutes((uiState.settings.customTimeoutMinutes - 5).coerceAtLeast(5))
                                    },
                                    modifier = Modifier.testTag("custom_timeout_minus")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "کاهش ۵ دقیقه",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = "${uiState.settings.customTimeoutMinutes}m",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                IconButton(
                                    onClick = {
                                        onChangeCustomMinutes((uiState.settings.customTimeoutMinutes + 5).coerceAtMost(480))
                                    },
                                    modifier = Modifier.testTag("custom_timeout_plus")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "افزایش ۵ دقیقه",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Blur Mode Quick Selector
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                border = BorderStroke(1.dp, colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BlurOn,
                                contentDescription = null,
                                tint = colorScheme.tertiary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "حالت نمایش و محو کردن صفحه",
                                style = MaterialTheme.typography.titleMedium,
                                color = colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BlurMode.entries.forEach { mode ->
                            val selected = uiState.settings.blurMode == mode
                            val icon = when (mode) {
                                BlurMode.TRANSPARENT -> Icons.Rounded.Visibility
                                BlurMode.FULL_BLUR -> Icons.Outlined.BlurOn
                                BlurMode.PARTIAL_BLUR -> Icons.Rounded.Layers
                            }
                            Surface(
                                onClick = { onSelectBlurMode(mode) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) colorScheme.primary else colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("blur_mode_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mode.titleFa,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colorScheme.onSurface
                                        )
                                        Text(
                                            text = mode.subtitleFa,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "انتخاب شده",
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.settings.blurMode != BlurMode.TRANSPARENT) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onOpenBlurZonesStudio,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_blur_studio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تنظیم نواحی و شدت محو در استودیو")
                        }
                    }
                }
            }
        }

        // Native Screen Pinning Companion Tip
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = colorScheme.secondaryContainer.copy(alpha = 0.35f)
                ),
                border = BorderStroke(1.dp, colorScheme.secondary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PushPin,
                            contentDescription = null,
                            tint = colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "محافظت بیشتر: پین کردن صفحه اندروید (App Pinning)",
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "برای قفل کامل دکمه Home، سوایپ خروج و نوار کنترل سنتر بدون نیاز به سرویس‌های حساس، می‌توانید «App Pinning» را در تنظیمات امنیت اندروید روشن کرده و همراه با Privacy Screen استفاده کنید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onOpenSecuritySettings,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colorScheme.secondary.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_screen_pinning_settings_button")
                    ) {
                        Text(
                            text = "باز کردن تنظیمات امنیت اندروید",
                            color = colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun HeroShieldCard(
    uiState: PrivacyUiState,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLocked = uiState.runtime.isLocked
    val lockServiceEnabled = uiState.capabilities.isLockServiceEnabled
    val colorScheme = MaterialTheme.colorScheme

    val pulseTransition = rememberInfiniteTransition(label = "shield_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(
            width = 1.2.dp,
            color = if (isLocked) colorScheme.secondary else colorScheme.primary.copy(alpha = 0.45f)
        ),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(256.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_shield_1798037466143),
                contentDescription = stringResource(id = R.string.cd_hero_backdrop),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Scrim for crisp high-contrast Persian typography
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colorScheme.background.copy(alpha = 0.55f),
                                colorScheme.background.copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Privacy Screen",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(id = R.string.hero_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    // Live status badge with pulsing ring
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .scale(if (isLocked) pulseScale else 1f)
                            .clip(CircleShape)
                            .background(
                                if (isLocked) {
                                    colorScheme.secondaryContainer.copy(alpha = 0.9f)
                                } else {
                                    colorScheme.primaryContainer.copy(alpha = 0.85f)
                                }
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (isLocked) colorScheme.secondary else colorScheme.primary,
                                shape = CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.Shield,
                            contentDescription = stringResource(id = R.string.cd_lock_status_icon),
                            tint = if (isLocked) colorScheme.secondary else colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Live status chips row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statusText = when {
                        !lockServiceEnabled -> stringResource(id = R.string.status_needs_permission)
                        isLocked -> stringResource(id = R.string.status_locked)
                        else -> stringResource(id = R.string.status_ready)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isLocked) {
                            colorScheme.secondaryContainer
                        } else if (!lockServiceEnabled) {
                            colorScheme.errorContainer
                        } else {
                            colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isLocked) {
                                colorScheme.onSecondaryContainer
                            } else if (!lockServiceEnabled) {
                                colorScheme.onErrorContainer
                            } else {
                                colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    if (isLocked) {
                        val timeText = uiState.runtime.remainingSeconds?.let {
                            formatClock(it)
                        } ?: "∞ ${formatClock(uiState.runtime.elapsedSeconds)}"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.surfaceVariant.copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = onPrimaryAction,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isLocked) colorScheme.secondary else colorScheme.primary,
                        contentColor = if (isLocked) colorScheme.onSecondary else colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("master_shield_button")
                ) {
                    Icon(
                        imageVector = when {
                            !lockServiceEnabled -> Icons.Rounded.Layers
                            isLocked -> Icons.Rounded.LockOpen
                            else -> Icons.Rounded.Lock
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = when {
                            !lockServiceEnabled -> stringResource(id = R.string.action_grant_overlay)
                            isLocked -> stringResource(id = R.string.action_unlock_shield)
                            else -> stringResource(id = R.string.action_activate_shield)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSettingsTileCard(
    supportsOneTapPrompt: Boolean,
    onAddTileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colorScheme.primaryContainer)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "تایل کنترل سنتر (Quick Settings)",
                    style = MaterialTheme.typography.titleSmall,
                    color = colorScheme.onSurface
                )
                Text(
                    text = if (supportsOneTapPrompt) {
                        "تایل قفل را مستقیماً به نوار بالای اندروید اضافه کنید تا روی هر اپی با یک لمس قفل شود."
                    } else {
                        "نوار بالای گوشی را پایین بکشید، دکمه ویرایش را بزنید و تایل Privacy Screen را اضافه کنید."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
            if (supportsOneTapPrompt) {
                Button(
                    onClick = onAddTileClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_qs_tile_button")
                ) {
                    Text(
                        text = "افزودن",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadinessSectionCard(
    uiState: PrivacyUiState,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val caps = uiState.capabilities

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(1.dp, colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "وضعیت مجوزها و سخت‌افزار",
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurface
            )

            ReadinessRow(
                icon = Icons.Rounded.Layers,
                title = "سرویس دسترس‌پذیری (قفل کامل)",
                subtitle = if (caps.isLockServiceEnabled) "فعال است" else "برای مسدود کردن لمس، نوار بالا و کنترل سنتر الزامی است",
                isReady = caps.isLockServiceEnabled,
                actionLabel = "فعال‌سازی",
                onClick = onOpenAccessibilitySettings,
                tag = "readiness_overlay_row"
            )

            if (!caps.isLockServiceEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ReadinessRow(
                    icon = Icons.Outlined.Info,
                    title = "گزینه سرویس خاکستری است؟",
                    subtitle = "در صفحه اطلاعات برنامه، منوی سه‌نقطه و سپس «Allow restricted settings» را بزنید.",
                    isReady = false,
                    actionLabel = "باز کردن",
                    onClick = onOpenAppInfo,
                    tag = "readiness_restricted_settings_row"
                )
            }

            val authReady = caps.hasBiometricEnrolled || caps.isDeviceSecure || uiState.settings.hasCustomPin
            ReadinessRow(
                icon = Icons.Outlined.Fingerprint,
                title = "بیومتریک / قفل گوشی",
                subtitle = when {
                    caps.hasBiometricEnrolled -> "اثر انگشت / چهره آماده است"
                    caps.isDeviceSecure -> "قفل گوشی فعال است (بدون بیومتریک)"
                    uiState.settings.hasCustomPin -> "رمز داخلی برنامه فعال است"
                    else -> "برای قفل کردن، اثر انگشت، قفل گوشی یا رمز برنامه لازم است"
                },
                isReady = authReady,
                actionLabel = "تنظیمات",
                onClick = onOpenSecuritySettings,
                tag = "readiness_biometric_row"
            )
        }
    }
}

@Composable
private fun ReadinessRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isReady: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
    tag: String
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isReady) colorScheme.primary else colorScheme.secondary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
        if (isReady) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "آماده",
                tint = colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

private fun formatClock(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) {
        String.format("%02d:%02d:%02d", h, m, s)
    } else {
        String.format("%02d:%02d", m, s)
    }
}
