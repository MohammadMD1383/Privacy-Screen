package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BlurMode
import com.example.data.BlurRegion
import com.example.ui.PrivacyUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlurZonesScreen(
    uiState: PrivacyUiState,
    onSelectBlurMode: (BlurMode) -> Unit,
    onBlurIntensityChange: (Int) -> Unit,
    onFrostOpacityChange: (Float) -> Unit,
    onAddRegion: () -> Unit,
    onUpdateRegion: (BlurRegion) -> Unit,
    onToggleRegion: (String, Boolean) -> Unit,
    onDeleteRegion: (String) -> Unit,
    onApplyPreset: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val colorScheme = MaterialTheme.colorScheme

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Text(
                    text = "استودیو محو کردن و حریم خصوصی",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colorScheme.onBackground
                )
                Text(
                    text = "بخش‌های حساس صفحه را با کشیدن و تغییر اندازه روی پیش‌نمایش زیر مشخص کنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }

        // Interactive Live Phone Preview Canvas
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                border = BorderStroke(1.dp, colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "پیش‌نمایش زنده صفحه",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colorScheme.primaryContainer
                        ) {
                            Text(
                                text = settings.blurMode.titleFa,
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    InteractivePhoneBlurCanvas(
                        blurMode = settings.blurMode,
                        blurIntensityPx = settings.blurIntensityPx,
                        frostOpacity = settings.frostOpacity,
                        regions = settings.blurRegions,
                        onUpdateRegion = onUpdateRegion,
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .fillMaxWidth(0.76f)
                            .aspectRatio(9f / 16f)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = when (settings.blurMode) {
                            BlurMode.TRANSPARENT -> "در حالت شفاف، محتوای صفحه کاملاً دیده می‌شود و فقط لمس قفل است."
                            BlurMode.FULL_BLUR -> "در حالت محو کامل، کل صفحه زیر شیشه مات و بلر سخت‌افزاری مخفی می‌شود."
                            BlurMode.PARTIAL_BLUR -> "کادرهای فیروزه‌ای را بکشید تا جابه‌جا شوند؛ گوشه پایین-راست کادر را برای تغییر اندازه بکشید."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Blur Intensity & Opacity Sliders
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                border = BorderStroke(1.dp, colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BlurOn,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "شدت محو (Blur Radius)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${settings.blurIntensityPx}px",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = colorScheme.primary
                        )
                    }

                    Slider(
                        value = settings.blurIntensityPx.toFloat(),
                        onValueChange = { onBlurIntensityChange(it.roundToInt()) },
                        valueRange = 12f..120f,
                        colors = SliderDefaults.colors(
                            thumbColor = colorScheme.primary,
                            activeTrackColor = colorScheme.primary
                        ),
                        modifier = Modifier.testTag("blur_intensity_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تیرگی شیشه مات (Frost Tint)",
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "${(settings.frostOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = colorScheme.tertiary
                        )
                    }

                    Slider(
                        value = settings.frostOpacity,
                        onValueChange = onFrostOpacityChange,
                        valueRange = 0.15f..0.92f,
                        colors = SliderDefaults.colors(
                            thumbColor = colorScheme.tertiary,
                            activeTrackColor = colorScheme.tertiary
                        ),
                        modifier = Modifier.testTag("frost_opacity_slider")
                    )

                    if (!uiState.capabilities.supportsCrossWindowBlur) {
                        Text(
                            text = "توجه: در این دستگاه یا نسخه اندروید، بلر سخت‌افزاری پنجره فعال نیست و لایه شیشه مات جایگزین می‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.secondary
                        )
                    }
                }
            }
        }

        // Quick 1-Tap Presets + Add Zone Action
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
                border = BorderStroke(1.dp, colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "الگوهای آماده محو انتخابی",
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                        Button(
                            onClick = onAddRegion,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("add_blur_zone_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(id = R.string.cd_add_zone),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ناحیه جدید", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = { onApplyPreset("header") },
                            label = { Text("نوار بالا (هدر)") },
                            modifier = Modifier.testTag("preset_header_chip")
                        )
                        AssistChip(
                            onClick = { onApplyPreset("middle") },
                            label = { Text("بخش میانی") },
                            modifier = Modifier.testTag("preset_middle_chip")
                        )
                        AssistChip(
                            onClick = { onApplyPreset("bottom") },
                            label = { Text("نوار پایین / چت") },
                            modifier = Modifier.testTag("preset_bottom_chip")
                        )
                        AssistChip(
                            onClick = { onApplyPreset("top_half") },
                            label = { Text("نیمه بالایی صفحه") },
                            modifier = Modifier.testTag("preset_top_half_chip")
                        )
                    }
                }
            }
        }

        // Saved Blur Zones List
        if (settings.blurRegions.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BlurOn,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "هیچ ناحیه محوی تعریف نشده است",
                            style = MaterialTheme.typography.titleSmall,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = "از دکمه «ناحیه جدید» یا الگوهای آماده بالا استفاده کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(settings.blurRegions, key = { it.id }) { region ->
                BlurRegionRowCard(
                    region = region,
                    onToggle = { enabled ->
                        onToggleRegion(region.id, enabled)
                        if (enabled && settings.blurMode != BlurMode.PARTIAL_BLUR) {
                            onSelectBlurMode(BlurMode.PARTIAL_BLUR)
                        }
                    },
                    onDelete = { onDeleteRegion(region.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun InteractivePhoneBlurCanvas(
    blurMode: BlurMode,
    blurIntensityPx: Int,
    frostOpacity: Float,
    regions: List<BlurRegion>,
    onUpdateRegion: (BlurRegion) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val blurDp = (blurIntensityPx / 4.5f).coerceIn(3f, 24f).dp

    // Use LTR inside the coordinate canvas so [left..right] normalized coords match physical screen
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .clip(RoundedCornerShape(28.dp))
                .background(colorScheme.background)
                .border(2.dp, colorScheme.outline, RoundedCornerShape(28.dp))
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            // Simulated underlying app content (e.g. YouTube long video upload + sensitive title)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (blurMode == BlurMode.FULL_BLUR) Modifier.blur(blurDp) else Modifier
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status bar pill
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(56.dp)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colorScheme.outline)
                )

                // Simulated top header with private account/chat info
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primary.copy(alpha = 0.35f))
                        )
                        Column {
                            Text(
                                text = "حساب شخصی • پروژه محرمانه",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurface
                            )
                            Text(
                                text = "Studio Upload • Private",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Simulated video upload card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CloudUpload,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "در حال آپلود ویدیو 4K...",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurface
                            )
                        }
                        LinearProgressIndicator(
                            progress = { 0.64f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = colorScheme.primary,
                            trackColor = colorScheme.outlineVariant
                        )
                        Text(
                            text = "64% • 2.4 GB / 3.8 GB • 14m left",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Simulated preview video thumbnail
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    colorScheme.tertiaryContainer.copy(alpha = 0.7f)
                                )
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        tint = colorScheme.onSurface.copy(alpha = 0.75f),
                        modifier = Modifier.size(42.dp)
                    )
                }

                // Simulated sensitive bottom note
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "پیام خصوصی: رمز فایل 48291 است",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Full blur translucent frost scrim
            if (blurMode == BlurMode.FULL_BLUR) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colorScheme.background.copy(alpha = frostOpacity))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colorScheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            // Interactive draggable/resizable Partial Blur Regions
            if (blurMode == BlurMode.PARTIAL_BLUR) {
                regions.filter { it.isEnabled }.forEach { region ->
                    DraggableBlurBox(
                        region = region,
                        canvasWidthPx = widthPx,
                        canvasHeightPx = heightPx,
                        frostOpacity = frostOpacity,
                        onUpdateRegion = onUpdateRegion
                    )
                }
            }
        }
    }
}

@Composable
private fun DraggableBlurBox(
    region: BlurRegion,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
    frostOpacity: Float,
    onUpdateRegion: (BlurRegion) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    var localRegion by remember(region.id, region.left, region.top, region.right, region.bottom) {
        mutableStateOf(region)
    }

    val leftPx = (localRegion.left * canvasWidthPx).roundToInt()
    val topPx = (localRegion.top * canvasHeightPx).roundToInt()
    val boxWidthDp = with(density) { ((localRegion.right - localRegion.left) * canvasWidthPx).toDp() }
    val boxHeightDp = with(density) { ((localRegion.bottom - localRegion.top) * canvasHeightPx).toDp() }

    Box(
        modifier = Modifier
            .offset { IntOffset(leftPx, topPx) }
            .width(boxWidthDp)
            .height(boxHeightDp)
            .clip(RoundedCornerShape(14.dp))
            .background(colorScheme.surface.copy(alpha = (frostOpacity + 0.25f).coerceAtMost(0.95f)))
            .border(1.5.dp, colorScheme.primary, RoundedCornerShape(14.dp))
            .pointerInput(region.id, canvasWidthPx, canvasHeightPx) {
                detectDragGestures(
                    onDragEnd = { onUpdateRegion(localRegion) },
                    onDragCancel = { onUpdateRegion(localRegion) }
                ) { change, dragAmount ->
                    change.consume()
                    val dx = dragAmount.x / canvasWidthPx
                    val dy = dragAmount.y / canvasHeightPx
                    val widthFrac = localRegion.right - localRegion.left
                    val heightFrac = localRegion.bottom - localRegion.top
                    val newLeft = (localRegion.left + dx).coerceIn(0f, 1f - widthFrac)
                    val newTop = (localRegion.top + dy).coerceIn(0f, 1f - heightFrac)
                    localRegion = localRegion.copy(
                        left = newLeft,
                        top = newTop,
                        right = newLeft + widthFrac,
                        bottom = newTop + heightFrac
                    )
                }
            }
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = region.label,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurface,
                maxLines = 1
            )
        }

        // Bottom-right resize handle (48dp touch area via outer box, compact visual corner)
        Box(
            contentAlignment = Alignment.BottomEnd,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(48.dp)
                .pointerInput("resize_${region.id}", canvasWidthPx, canvasHeightPx) {
                    detectDragGestures(
                        onDragEnd = { onUpdateRegion(localRegion) },
                        onDragCancel = { onUpdateRegion(localRegion) }
                    ) { change, dragAmount ->
                        change.consume()
                        val dx = dragAmount.x / canvasWidthPx
                        val dy = dragAmount.y / canvasHeightPx
                        val newRight = (localRegion.right + dx).coerceIn(localRegion.left + 0.18f, 1f)
                        val newBottom = (localRegion.bottom + dy).coerceIn(localRegion.top + 0.10f, 1f)
                        localRegion = localRegion.copy(right = newRight, bottom = newBottom)
                    }
                }
                .padding(4.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primary)
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = "تغییر اندازه ناحیه",
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun BlurRegionRowCard(
    region: BlurRegion,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (region.isEnabled) colorScheme.primary.copy(alpha = 0.4f) else colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.DragIndicator,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = region.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = colorScheme.onSurface
                )
                val wPct = ((region.right - region.left) * 100).roundToInt()
                val hPct = ((region.bottom - region.top) * 100).roundToInt()
                Text(
                    text = "اندازه: ${wPct}% × ${hPct}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = region.isEnabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("toggle_zone_${region.id}")
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_zone_${region.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(id = R.string.cd_delete_zone),
                    tint = colorScheme.error,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
