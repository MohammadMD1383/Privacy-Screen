package com.example.ui.overlay

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.example.ui.components.LockGlyph

/**
 * The frosted panel over one hidden area. It shows a quiet padlock and never the area's name,
 * because a label such as "private messages" gives away what is being hidden.
 */
@SuppressLint("ViewConstructor")
class BlurZoneView(context: Context, private val frostOpacity: Float) :
    OverlayComposeHost(context, fillsParent = true) {

    @Composable
    override fun Content() = BlurZone(frostOpacity)
}

@Composable
internal fun BlurZone(frostOpacity: Float) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(
                colors.surfaceContainerHighest.copy(alpha = frostOpacity),
                RoundedCornerShape(18.dp)
            )
    ) {
        if (maxHeight >= 48.dp && maxWidth >= 48.dp) {
            Box(Modifier.alpha(0.5f)) {
                LockGlyph(
                    locked = true,
                    color = colors.onSurfaceVariant,
                    keyholeColor = colors.surfaceContainerHighest,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
