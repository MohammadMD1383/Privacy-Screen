@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph

/** One frame of a morph between two [MaterialShapes], stretched to fill its bounds. */
data class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        // Springs overshoot. A morph is only defined from 0 to 1.
        morph.toPath(progress.coerceIn(0f, 1f), path)
        path.transform(Matrix().apply { scale(size.width, size.height) })
        return Outline.Generic(path)
    }
}

/**
 * The app's signature: a padlock in a soft cookie that blooms into a sunny shape when it locks.
 * While [alive], the shape turns slowly to show the lock is holding.
 */
@Composable
fun LockEmblem(
    locked: Boolean,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    alive: Boolean = false
) {
    val motion = MaterialTheme.motionScheme
    val morph = remember { Morph(MaterialShapes.Cookie6Sided, MaterialShapes.Sunny) }
    val progress by animateFloatAsState(
        targetValue = if (locked) 1f else 0f,
        animationSpec = motion.slowSpatialSpec(),
        label = "emblem_shape"
    )
    val turn = if (alive) {
        rememberInfiniteTransition(label = "emblem").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing)),
            label = "emblem_turn"
        )
    } else {
        null
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = (turn?.value ?: 0f) + progress * 45f }
                .background(containerColor, MorphShape(morph, progress))
        )
        LockGlyph(
            locked = locked,
            color = contentColor,
            keyholeColor = containerColor,
            modifier = Modifier.fillMaxSize(0.42f)
        )
    }
}

/** A padlock whose shackle really closes. */
@Composable
fun LockGlyph(
    locked: Boolean,
    color: Color,
    keyholeColor: Color,
    modifier: Modifier = Modifier
) {
    val open by animateFloatAsState(
        targetValue = if (locked) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "shackle"
    )
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val left = (size.width - 24f * u) / 2f
        val top = (size.height - 24f * u) / 2f
        fun p(x: Float, y: Float) = Offset(left + x * u, top + y * u)

        val shackle = Path().apply {
            val a = p(7.5f, 12f)
            moveTo(a.x, a.y)
            p(7.5f, 7f).let { lineTo(it.x, it.y) }
            val c1 = p(7.5f, 1f); val c2 = p(16.5f, 1f); val e = p(16.5f, 7f)
            cubicTo(c1.x, c1.y, c2.x, c2.y, e.x, e.y)
            p(16.5f, 12f - 4f * open.coerceIn(0f, 1f)).let { lineTo(it.x, it.y) }
        }
        rotate(degrees = -14f * open, pivot = p(7.5f, 12f)) {
            drawPath(shackle, color, style = Stroke(width = 2.8f * u, cap = StrokeCap.Round))
        }
        drawRoundRect(
            color = color,
            topLeft = p(3.5f, 10f),
            size = Size(17f * u, 13f * u),
            cornerRadius = CornerRadius(4.4f * u)
        )
        drawCircle(keyholeColor, radius = 1.9f * u, center = p(12f, 15.4f))
        drawLine(keyholeColor, p(12f, 16f), p(12f, 18.8f), 1.9f * u, StrokeCap.Round)
    }
}
