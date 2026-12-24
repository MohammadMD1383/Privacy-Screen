@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BlurMode
import com.example.data.BlurRegion
import com.example.ui.PrivacyUiState
import com.example.ui.components.ListGroup
import com.example.ui.components.PhonePreview
import com.example.ui.components.Section
import com.example.ui.components.TitledPage
import com.example.ui.components.fa
import com.example.ui.components.groupRowColors
import kotlin.math.roundToInt

private const val MIN_ZONE_WIDTH = 0.12f
private const val MIN_ZONE_HEIGHT = 0.08f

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
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    // Sliders follow the finger here and are saved once, when the finger lifts.
    var intensity by remember(settings.blurIntensityPx) {
        mutableFloatStateOf(settings.blurIntensityPx.toFloat())
    }
    var opacity by remember(settings.frostOpacity) { mutableFloatStateOf(settings.frostOpacity) }
    // The area under the finger, until its new place is saved.
    var dragged by remember(settings.blurRegions) { mutableStateOf<BlurRegion?>(null) }
    val regions = settings.blurRegions.map { r -> dragged?.takeIf { it.id == r.id } ?: r }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }

    TitledPage(
        title = "محو کردن",
        subtitle = "چیزهای خصوصی را روی صفحه‌ی قفل‌شده پنهان کنید",
        contentPadding = contentPadding,
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ModeSwitcher(settings.blurMode, onSelectBlurMode)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.extraExtraLarge,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp)
                ) {
                    val window = LocalWindowInfo.current.containerSize
                    // Same proportions as this phone, so areas land where they are drawn.
                    val ratio = (minOf(window.width, window.height).toFloat() /
                        maxOf(window.width, window.height).coerceAtLeast(1)).coerceIn(0.42f, 0.8f)
                    PhonePreview(
                        mode = settings.blurMode,
                        regions = regions,
                        blurIntensityPx = intensity.roundToInt(),
                        frostOpacity = opacity,
                        blurSupported = uiState.capabilities.supportsCrossWindowBlur,
                        modifier = Modifier
                            .width(232.dp)
                            .aspectRatio(ratio)
                    ) {
                        if (settings.blurMode == BlurMode.PARTIAL_BLUR) {
                            regions.forEachIndexed { index, region ->
                                if (region.isEnabled) {
                                    ZoneHandle(
                                        region = region,
                                        number = index + 1,
                                        selected = region.id == selectedId,
                                        canvasWidth = maxWidth,
                                        canvasHeight = maxHeight,
                                        onSelect = { selectedId = region.id },
                                        onDrag = { dragged = it },
                                        onDrop = { dragged?.let(onUpdateRegion) }
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = when (settings.blurMode) {
                            BlurMode.TRANSPARENT -> "همه‌چیز دیده می‌شود و فقط لمس قفل است."
                            BlurMode.FULL_BLUR -> "کل صفحه پشت شیشه‌ی مات می‌رود."
                            BlurMode.PARTIAL_BLUR ->
                                "کادر را بکشید تا جابه‌جا شود. از گوشه‌اش اندازه را عوض کنید."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 20.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = settings.blurMode == BlurMode.PARTIAL_BLUR) {
            ZonesSection(
                regions = settings.blurRegions,
                onAddRegion = onAddRegion,
                onToggleRegion = onToggleRegion,
                onDeleteRegion = onDeleteRegion,
                onApplyPreset = onApplyPreset
            )
        }

        AnimatedVisibility(visible = settings.blurMode != BlurMode.TRANSPARENT) {
            Section(title = "ظاهر شیشه") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Column(Modifier.padding(20.dp)) {
                        LabeledSlider(
                            label = "شدت محو",
                            valueText = "${(((intensity - 12f) / 108f) * 100).roundToInt().fa()}٪",
                            value = intensity,
                            range = 12f..120f,
                            onChange = { intensity = it },
                            onDone = { onBlurIntensityChange(intensity.roundToInt()) },
                            tag = "blur_intensity_slider"
                        )
                        Spacer(Modifier.size(16.dp))
                        LabeledSlider(
                            label = "پررنگی شیشه",
                            valueText = "${(opacity * 100).roundToInt().fa()}٪",
                            value = opacity,
                            range = 0.15f..0.92f,
                            onChange = { opacity = it },
                            onDone = { onFrostOpacityChange(opacity) },
                            tag = "frost_opacity_slider"
                        )
                        if (!uiState.capabilities.supportsCrossWindowBlur) {
                            Text(
                                text = "محو کردن زنده الان در این گوشی کار نمی‌کند، " +
                                    "مثلاً چون ذخیره‌ی باتری روشن است. به جای آن یک لایه‌ی کاملاً تیره کشیده می‌شود.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(top = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSwitcher(selected: BlurMode, onSelect: (BlurMode) -> Unit) {
    val modes = listOf(
        BlurMode.TRANSPARENT to "بدون محو",
        BlurMode.PARTIAL_BLUR to "بخشی",
        BlurMode.FULL_BLUR to "همه"
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = Modifier.selectableGroup()
    ) {
        modes.forEachIndexed { i, (mode, label) ->
            ToggleButton(
                checked = selected == mode,
                onCheckedChange = { onSelect(mode) },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .semantics { role = Role.RadioButton }
                    .testTag("studio_mode_${mode.name.lowercase()}")
            ) { Text(label, style = MaterialTheme.typography.titleSmall) }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onDone: () -> Unit,
    tag: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(
            valueText,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.primary
        )
    }
    Slider(
        value = value,
        onValueChange = onChange,
        onValueChangeFinished = onDone,
        valueRange = range,
        modifier = Modifier
            .testTag(tag)
            .semantics { contentDescription = label }
    )
}

@Composable
private fun ZonesSection(
    regions: List<BlurRegion>,
    onAddRegion: () -> Unit,
    onToggleRegion: (String, Boolean) -> Unit,
    onDeleteRegion: (String) -> Unit,
    onApplyPreset: (String) -> Unit
) {
    Section(title = "بخش‌های محو") {
        if (regions.isEmpty()) {
            Text(
                text = "هنوز بخشی انتخاب نشده. یکی اضافه کنید یا از الگوها شروع کنید.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            ListGroup {
                regions.forEachIndexed { i, region ->
                    ZoneRow(
                        region = region,
                        number = i + 1,
                        count = regions.size,
                        onToggle = { onToggleRegion(region.id, it) },
                        onDelete = { onDeleteRegion(region.id) }
                    )
                }
            }
        }
        FilledTonalButton(
            onClick = onAddRegion,
            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
            modifier = Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .heightIn(min = ButtonDefaults.MediumContainerHeight)
                .testTag("add_blur_zone_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("بخش تازه", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            text = "یا با یک الگو از نو شروع کنید",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 20.dp, bottom = 4.dp)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "header" to "بالای صفحه",
                "middle" to "وسط",
                "bottom" to "پایین",
                "top_half" to "نیمه‌ی بالا"
            ).forEach { (key, label) ->
                SuggestionChip(
                    onClick = { onApplyPreset(key) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("preset_${key}_chip")
                )
            }
        }
    }
}

@Composable
private fun ZoneRow(
    region: BlurRegion,
    number: Int,
    count: Int,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    SegmentedListItem(
        checked = region.isEnabled,
        onCheckedChange = onToggle,
        shapes = ListItemDefaults.segmentedShapes(number - 1, count),
        colors = groupRowColors(),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag("zone_row_${region.id}"),
        leadingContent = { ZoneNumber(number, region.isEnabled, 40.dp) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onDelete,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.testTag("delete_zone_${region.id}")
                ) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "${stringResource(R.string.cd_delete_zone)}: ${region.label}"
                    )
                }
                // The whole row is the switch, so this one only shows the state.
                Switch(checked = region.isEnabled, onCheckedChange = null)
            }
        }
    ) { Text(region.label, style = MaterialTheme.typography.titleMedium) }
}

/** The number that ties a row in the list to its box on the preview. */
@Composable
private fun ZoneNumber(number: Int, active: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .background(
                if (active) colors.primary else colors.surfaceContainerHighest,
                MaterialShapes.Cookie7Sided.toShape()
            )
    ) {
        Text(
            number.fa(),
            style = if (size < 32.dp) {
                MaterialTheme.typography.labelMediumEmphasized
            } else {
                MaterialTheme.typography.titleMediumEmphasized
            },
            color = if (active) colors.onPrimary else colors.onSurfaceVariant
        )
    }
}

@Composable
private fun ZoneHandle(
    region: BlurRegion,
    number: Int,
    selected: Boolean,
    canvasWidth: Dp,
    canvasHeight: Dp,
    onSelect: () -> Unit,
    onDrag: (BlurRegion) -> Unit,
    onDrop: () -> Unit
) {
    val density = LocalDensity.current
    val widthPx = with(density) { canvasWidth.toPx() }.coerceAtLeast(1f)
    val heightPx = with(density) { canvasHeight.toPx() }.coerceAtLeast(1f)
    val current by rememberUpdatedState(region)
    val move by rememberUpdatedState(onDrag)
    val drop by rememberUpdatedState(onDrop)
    val select by rememberUpdatedState(onSelect)
    val colors = MaterialTheme.colorScheme

    Box(
        Modifier
            .offset {
                IntOffset((region.left * widthPx).roundToInt(), (region.top * heightPx).roundToInt())
            }
            .size(canvasWidth * (region.right - region.left), canvasHeight * (region.bottom - region.top))
            .border(
                width = if (selected) 3.dp else 2.dp,
                color = colors.primary,
                shape = RoundedCornerShape(canvasWidth * 0.045f)
            )
            .pointerInput(region.id) { detectTapGestures(onPress = { select() }) }
            .pointerInput(region.id, widthPx, heightPx) {
                // Tracked here, since several moves can arrive before the next recomposition.
                var r = current
                detectDragGestures(
                    onDragStart = { r = current },
                    onDragEnd = { drop() },
                    onDragCancel = { drop() }
                ) { change, drag ->
                    change.consume()
                    val w = r.right - r.left
                    val h = r.bottom - r.top
                    val left = (r.left + drag.x / widthPx).coerceIn(0f, 1f - w)
                    val top = (r.top + drag.y / heightPx).coerceIn(0f, 1f - h)
                    r = r.copy(left = left, top = top, right = left + w, bottom = top + h)
                    move(r)
                }
            }
            .testTag("zone_box_${region.id}")
    ) {
        ZoneNumber(number, active = true, size = 28.dp, modifier = Modifier.align(Alignment.Center))
        Box(
            contentAlignment = Alignment.BottomEnd,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(48.dp)
                .pointerInput(region.id, widthPx, heightPx) {
                    var r = current
                    detectDragGestures(
                        onDragStart = {
                            r = current
                            select()
                        },
                        onDragEnd = { drop() },
                        onDragCancel = { drop() }
                    ) { change, drag ->
                        change.consume()
                        r = r.copy(
                            right = (r.right + drag.x / widthPx)
                                .coerceIn((r.left + MIN_ZONE_WIDTH).coerceAtMost(1f), 1f),
                            bottom = (r.bottom + drag.y / heightPx)
                                .coerceIn((r.top + MIN_ZONE_HEIGHT).coerceAtMost(1f), 1f)
                        )
                        move(r)
                    }
                }
                .testTag("zone_resize_${region.id}")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .padding(4.dp)
                    .size(24.dp)
                    .background(colors.primary, CircleShape)
            ) {
                Icon(
                    Icons.Rounded.OpenInFull,
                    contentDescription = null,
                    tint = colors.onPrimary,
                    // Mirrored to point at the corner it sits in.
                    modifier = Modifier
                        .size(14.dp)
                        .graphicsLayer { scaleX = -1f }
                )
            }
        }
    }
}
