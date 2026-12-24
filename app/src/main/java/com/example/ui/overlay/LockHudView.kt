package com.example.ui.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.data.UnlockTrigger
import com.example.ui.components.LockEmblem
import kotlinx.coroutines.delay

/**
 * The small sign on the locked screen. At rest it is a padlock emblem, or nothing in stealth mode.
 * When a touch is blocked it opens into a pill that says how to unlock, then folds away again.
 *
 * Nothing here animates while resting, because the screen may stay locked for hours.
 */
@SuppressLint("ViewConstructor")
class LockHudView(
    context: Context,
    private val trigger: UnlockTrigger,
    private val stealth: Boolean,
    private val onBeaconTap: () -> Unit
) : OverlayComposeHost(context, fillsParent = false) {

    private var flashes by mutableIntStateOf(0)

    /** Call when a touch was blocked. */
    fun flash() {
        flashes++
    }

    /**
     * Compose reports a touch as handled whenever it lands on a surface. Only the beacon may do
     * that, or a double tap or hold that starts on the sign would never reach the shield.
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean =
        trigger == UnlockTrigger.FLOATING_BEACON && super.dispatchTouchEvent(event)

    @Composable
    override fun Content() {
        LockHud(
            trigger = trigger,
            stealth = stealth,
            flashes = flashes,
            onBeaconTap = onBeaconTap
        )
    }
}

private const val HINT_MS = 2_400L

@Composable
internal fun LockHud(
    trigger: UnlockTrigger,
    stealth: Boolean,
    flashes: Int,
    onBeaconTap: () -> Unit
) {
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    var hinting by remember { mutableStateOf(false) }
    val nudge = remember { Animatable(0f) }

    LaunchedEffect(flashes) {
        if (flashes == 0) return@LaunchedEffect
        hinting = true
        nudge.animateTo(
            0f,
            keyframes {
                durationMillis = 380
                -9f at 60
                8f at 140
                -5f at 220
                3f at 300
            }
        )
        delay(HINT_MS)
        hinting = false
    }

    val open = hinting
    val restingAlpha = when {
        trigger == UnlockTrigger.FLOATING_BEACON -> if (stealth) 0.45f else 0.9f
        stealth -> 0f
        else -> 0.75f
    }
    val alpha by animateFloatAsState(
        if (open) 1f else restingAlpha, motion.defaultEffectsSpec(), label = "hud_alpha"
    )
    val container by animateColorAsState(
        if (open) colors.inverseSurface else colors.inverseSurface.copy(alpha = 0f),
        motion.defaultEffectsSpec(),
        label = "hud_container"
    )
    val beacon = trigger == UnlockTrigger.FLOATING_BEACON

    Surface(
        color = container,
        contentColor = colors.inverseOnSurface,
        shape = CircleShape,
        modifier = Modifier
            .graphicsLayer {
                this.alpha = alpha
                translationX = nudge.value * density
            }
            .clip(CircleShape)
            .then(
                if (beacon) {
                    Modifier.clickable(role = Role.Button, onClickLabel = "باز کردن قفل", onClick = onBeaconTap)
                } else {
                    Modifier
                }
            )
            .testTag("lock_hud")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(6.dp)) {
            LockEmblem(
                locked = true,
                containerColor = colors.tertiary,
                contentColor = colors.onTertiary,
                modifier = Modifier.size(52.dp)
            )
            AnimatedVisibility(
                visible = open,
                enter = expandHorizontally(motion.fastSpatialSpec()) + fadeIn(),
                exit = shrinkHorizontally(motion.fastSpatialSpec()) + fadeOut()
            ) {
                Text(
                    text = when (trigger) {
                        UnlockTrigger.DOUBLE_TAP -> "برای باز کردن، دو ضربه بزنید"
                        UnlockTrigger.LONG_PRESS -> "برای باز کردن، انگشت را نگه دارید"
                        UnlockTrigger.FLOATING_BEACON -> "برای باز کردن، همین‌جا بزنید"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 12.dp, end = 18.dp)
                )
            }
        }
    }
}
