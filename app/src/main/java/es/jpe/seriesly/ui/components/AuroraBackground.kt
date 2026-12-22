package es.jpe.seriesly.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val c1 = colorScheme.primaryContainer.copy(alpha = 0.28f)
    val c2 = colorScheme.secondaryContainer.copy(alpha = 0.24f)
    val c3 = colorScheme.tertiaryContainer.copy(alpha = 0.22f)
    val bg = colorScheme.background

    val transition = rememberInfiniteTransition(label = "aurora")
    val progress1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(18000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "p1"
    )

    val progress2 by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(22000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "p2"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = bg)

        val w = size.width
        val h = size.height

        val x1 = w * (0.2f + 0.6f * progress1)
        val y1 = h * (0.15f + 0.4f * progress2)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c1, Color.Transparent),
                center = Offset(x1, y1),
                radius = (w.coerceAtLeast(h)) * 0.75f
            )
        )

        val x2 = w * (0.8f - 0.5f * progress2)
        val y2 = h * (0.6f + 0.35f * progress1)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2, Color.Transparent),
                center = Offset(x2, y2),
                radius = (w.coerceAtLeast(h)) * 0.7f
            )
        )

        val x3 = w * (0.5f + 0.3f * progress2)
        val y3 = h * (0.85f - 0.4f * progress1)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c3, Color.Transparent),
                center = Offset(x3, y3),
                radius = (w.coerceAtLeast(h)) * 0.65f
            )
        )
    }

    content()
}
