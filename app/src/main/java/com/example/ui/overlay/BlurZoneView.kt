package com.example.ui.overlay

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.ui.components.LockGlyph

/**
 * What a hidden area shows on top of its frosted fill, which the window itself draws: a quiet
 * padlock. Never the area's name, because a label such as "private messages" gives away what is
 * being hidden.
 */
@SuppressLint("ViewConstructor")
class BlurZoneView(context: Context) : OverlayComposeHost(context, fillsParent = true) {
    @Composable
    override fun Content() = ZoneLock()
}

@Composable
private fun ZoneLock() {
    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        if (maxHeight >= 48.dp && maxWidth >= 48.dp) {
            // The fill behind is always dark, in both themes.
            LockGlyph(
                locked = true,
                color = Color.White,
                keyholeColor = Color.Black,
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { alpha = 0.45f }
            )
        }
    }
}
