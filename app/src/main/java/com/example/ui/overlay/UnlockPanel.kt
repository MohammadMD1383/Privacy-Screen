@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.ui.overlay

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.LockEmblem
import com.example.ui.components.PinEntry
import com.example.ui.components.PinMessage

@Composable
internal fun UnlockPanel(
    pinLength: Int,
    message: PinMessage,
    checking: Boolean,
    unlocked: Boolean,
    showKeypad: Boolean,
    showBiometric: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    onUnlockWithoutPin: () -> Unit,
    onBiometric: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim.copy(alpha = 0.55f))
            .padding(16.dp)
    ) {
        AnimatedVisibility(
            visibleState = shown,
            enter = scaleIn(motion.defaultSpatialSpec(), initialScale = 0.85f) +
                fadeIn(motion.defaultEffectsSpec())
        ) {
            Surface(
                color = colors.surfaceContainerLow,
                shape = MaterialTheme.shapes.extraExtraLarge,
                modifier = Modifier.widthIn(max = 380.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 28.dp)
                ) {
                    LockEmblem(
                        locked = !unlocked,
                        containerColor = if (unlocked) colors.primary else colors.tertiary,
                        contentColor = if (unlocked) colors.onPrimary else colors.onTertiary,
                        modifier = Modifier.size(84.dp)
                    )
                    Text(
                        text = if (unlocked) "باز شد" else "باز کردن قفل",
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = colors.onSurface,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    if (showKeypad) {
                        PinEntry(
                            length = pinLength,
                            message = message,
                            checking = checking,
                            enabled = !unlocked,
                            onDigit = onDigit,
                            onBackspace = onBackspace,
                            onSubmit = onSubmit
                        )
                    } else {
                        Text(
                            text = "روی این گوشی قفل یا رمزی تنظیم نشده است.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onUnlockWithoutPin,
                            shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                            modifier = Modifier
                                .padding(top = 24.dp)
                                .fillMaxWidth()
                                .heightIn(min = ButtonDefaults.MediumContainerHeight)
                                .testTag("unlock_without_pin")
                        ) { Text("باز کردن صفحه", style = MaterialTheme.typography.titleMedium) }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        itemVerticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 20.dp)
                    ) {
                        if (showBiometric) {
                            FilledTonalButton(
                                onClick = onBiometric,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("unlock_biometric")
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("اثر انگشت یا چهره")
                            }
                        }
                        TextButton(
                            onClick = onDismiss,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("بستن") }
                    }
                }
            }
        }
    }
}
