@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LockPerson
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.UnlockTrigger
import com.example.ui.PrivacyUiState
import com.example.ui.components.ListGroup
import com.example.ui.components.MAX_PIN_LENGTH
import com.example.ui.components.PinEntry
import com.example.ui.components.PinMessage
import com.example.ui.components.Section
import com.example.ui.components.ShapedIcon
import com.example.ui.components.TitledPage
import com.example.ui.components.groupRowColors
import com.example.ui.theme.Appearance
import com.example.ui.theme.AppearanceStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    uiState: PrivacyUiState,
    appearance: Appearance,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleWallpaperColors: (Boolean) -> Unit,
    onSelectUnlockTrigger: (UnlockTrigger) -> Unit,
    onToggleSeamlessBiometric: (Boolean) -> Unit,
    onToggleStealthIndicator: (Boolean) -> Unit,
    onSaveCustomPin: (String) -> Unit,
    onClearCustomPin: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    var showPinSheet by rememberSaveable { mutableStateOf(false) }
    var confirmPinRemoval by rememberSaveable { mutableStateOf(false) }

    TitledPage(
        title = "تنظیمات",
        subtitle = "قفل چطور باز شود و چه شکلی باشد",
        contentPadding = contentPadding,
        modifier = modifier
    ) {
        Section(title = "شروع باز کردن", supporting = "روی صفحه‌ی قفل‌شده چه کار کنید تا قفل باز شود") {
            ListGroup(Modifier.selectableGroup()) {
                UnlockTrigger.entries.forEachIndexed { i, trigger ->
                    val selected = settings.unlockTrigger == trigger
                    SegmentedListItem(
                        selected = selected,
                        onClick = { onSelectUnlockTrigger(trigger) },
                        shapes = ListItemDefaults.segmentedShapes(i, UnlockTrigger.entries.size),
                        colors = groupRowColors(selectedHighlight = true),
                        modifier = Modifier
                            .semantics { role = Role.RadioButton }
                            .testTag("trigger_${trigger.name.lowercase()}"),
                        leadingContent = { RadioButton(selected = selected, onClick = null) },
                        supportingContent = { Supporting(trigger.explanation) }
                    ) { Headline(trigger.title) }
                }
            }
        }

        Section(title = "باز کردن") {
            val rows = if (settings.hasCustomPin) 3 else 2
            ListGroup {
                SwitchRow(
                    icon = Icons.Rounded.Fingerprint,
                    title = "باز شدن بدون تأیید",
                    body = "همین که چهره یا اثر انگشت شناخته شد، قفل باز می‌شود.",
                    checked = settings.seamlessBiometric,
                    onChange = onToggleSeamlessBiometric,
                    index = 0,
                    count = rows,
                    tag = "switch_seamless_biometric"
                )
                ActionRow(
                    icon = Icons.Rounded.Password,
                    title = if (settings.hasCustomPin) "تغییر رمز برنامه" else "گذاشتن رمز برنامه",
                    body = "رمزی جدا از رمز گوشی، برای وقتی که حسگر جواب نمی‌دهد.",
                    onClick = { showPinSheet = true },
                    index = 1,
                    count = rows,
                    tag = "configure_pin_button"
                )
                if (settings.hasCustomPin) {
                    ActionRow(
                        icon = Icons.Rounded.Delete,
                        title = "حذف رمز برنامه",
                        body = null,
                        onClick = { confirmPinRemoval = true },
                        index = 2,
                        count = rows,
                        tag = "clear_pin_button",
                        opensPage = false
                    )
                }
            }
        }

        Section(title = "ظاهر") {
            ThemePicker(appearance.themeMode, onSelectThemeMode)
            val rows = if (AppearanceStore.supportsWallpaperColors) 2 else 1
            ListGroup(Modifier.padding(top = 12.dp)) {
                if (AppearanceStore.supportsWallpaperColors) {
                    SwitchRow(
                        icon = Icons.Rounded.Palette,
                        title = "رنگ‌های پس‌زمینه‌ی گوشی",
                        body = "رنگ برنامه و قفل از تصویر زمینه گرفته می‌شود.",
                        checked = appearance.useWallpaperColors,
                        onChange = onToggleWallpaperColors,
                        index = 0,
                        count = rows,
                        tag = "switch_wallpaper_colors"
                    )
                }
                SwitchRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "پنهان بودن نشان قفل",
                    body = "نشان قفل فقط وقتی دیده می‌شود که کسی صفحه را لمس کند.",
                    checked = settings.stealthIndicator,
                    onChange = onToggleStealthIndicator,
                    index = rows - 1,
                    count = rows,
                    tag = "switch_stealth_indicator"
                )
            }
        }

        Section(title = "تنظیمات اندروید") {
            ListGroup {
                ActionRow(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "دسترس‌پذیری",
                    body = "روشن یا خاموش کردن اجازه‌ی قفل لمس",
                    onClick = onOpenAccessibilitySettings,
                    index = 0,
                    count = 2,
                    tag = "open_lock_service_settings"
                )
                ActionRow(
                    icon = Icons.Rounded.LockPerson,
                    title = "امنیت گوشی",
                    body = "قفل صفحه، اثر انگشت و چهره",
                    onClick = onOpenSecuritySettings,
                    index = 1,
                    count = 2,
                    tag = "open_security_settings"
                )
            }
        }
    }

    if (showPinSheet) {
        PinSheet(
            onDismiss = { showPinSheet = false },
            onSave = onSaveCustomPin
        )
    }
    if (confirmPinRemoval) {
        AlertDialog(
            onDismissRequest = { confirmPinRemoval = false },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
            title = { Text("رمز برنامه حذف شود؟") },
            text = { Text("بعد از این، قفل فقط با اثر انگشت، چهره یا رمز گوشی باز می‌شود.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmPinRemoval = false
                        onClearCustomPin()
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.testTag("clear_pin_confirm")
                ) { Text("حذف رمز") }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmPinRemoval = false },
                    shapes = ButtonDefaults.shapes()
                ) { Text("انصراف") }
            }
        )
    }
}

private val UnlockTrigger.title: String
    get() = when (this) {
        UnlockTrigger.DOUBLE_TAP -> "دو ضربه"
        UnlockTrigger.LONG_PRESS -> "نگه داشتن انگشت"
        UnlockTrigger.FLOATING_BEACON -> "زدن نشان قفل"
    }

private val UnlockTrigger.explanation: String
    get() = when (this) {
        UnlockTrigger.DOUBLE_TAP -> "هر جای صفحه، پشت سر هم"
        UnlockTrigger.LONG_PRESS -> "حدود یک ثانیه، تا اتفاقی باز نشود"
        UnlockTrigger.FLOATING_BEACON -> "نشان کوچک قفل همیشه پایین صفحه می‌ماند"
    }

@Composable
private fun Headline(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Supporting(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    body: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    tag: String
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onChange,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        // The switch already shows the state, so the row keeps one colour.
        colors = groupRowColors(),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .semantics { role = Role.Switch }
            .testTag(tag),
        leadingContent = { ShapedIcon(icon, shape = MaterialShapes.Cookie4Sided.toShape()) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        supportingContent = { Supporting(body) }
    ) { Headline(title) }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    body: String?,
    onClick: () -> Unit,
    index: Int,
    count: Int,
    tag: String,
    opensPage: Boolean = true
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        colors = groupRowColors(),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.testTag(tag),
        leadingContent = { ShapedIcon(icon, shape = MaterialShapes.Cookie4Sided.toShape()) },
        trailingContent = {
            if (opensPage) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            }
        },
        supportingContent = body?.let { { Supporting(it) } }
    ) { Headline(title) }
}

@Composable
private fun ThemePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val modes = listOf(
        ThemeMode.SYSTEM to "مثل گوشی",
        ThemeMode.LIGHT to "روشن",
        ThemeMode.DARK to "تیره"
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
                    .testTag("theme_${mode.name.lowercase()}")
            ) { Text(label, style = MaterialTheme.typography.titleSmall) }
        }
    }
}

/** Enter a new PIN, then the same one again, on the keypad that later unlocks the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinSheet(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Kept out of saved state on purpose: a half-typed PIN should not be written to disk.
    var first by remember { mutableStateOf<String?>(null) }
    var typed by remember { mutableStateOf("") }
    var mismatches by remember { mutableStateOf(0) }
    var showMismatch by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp)
        ) {
            Text(
                text = if (first == null) "رمز تازه" else "دوباره همان رمز",
                style = MaterialTheme.typography.headlineMediumEmphasized
            )
            PinEntry(
                length = typed.length,
                message = PinMessage(
                    text = when {
                        showMismatch -> "دو رمز یکی نبودند. از اول وارد کنید."
                        first == null -> "۴ تا ۸ رقم انتخاب کنید."
                        else -> "برای اطمینان یک بار دیگر وارد کنید."
                    },
                    isError = showMismatch,
                    errorCount = mismatches
                ),
                checking = false,
                onDigit = {
                    showMismatch = false
                    if (typed.length < MAX_PIN_LENGTH) typed += it
                },
                onBackspace = { typed = typed.dropLast(1) },
                onSubmit = {
                    when (first) {
                        null -> first = typed
                        typed -> {
                            onSave(typed)
                            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                        }
                        else -> {
                            first = null
                            showMismatch = true
                            mismatches++
                        }
                    }
                    typed = ""
                }
            )
        }
    }
}
