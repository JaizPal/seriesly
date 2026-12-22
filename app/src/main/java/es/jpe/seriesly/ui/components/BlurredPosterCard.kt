package es.jpe.seriesly.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
fun BlurredPosterCard(
    posterUrl: String?,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    veilAlpha: Float = 0.85f,
    content: @Composable BoxScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val surfaceLow = colorScheme.surfaceContainerLow

    Box(
        modifier = modifier
            .clip(shape)
            .background(colorScheme.surfaceContainerLow)
            .border(
                width = 1.dp,
                color = colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = shape
            )
    ) {
        // Fondo difuminado basado en la carátula ajustado con matchParentSize para la altura exacta del contenido
        if (!posterUrl.isNullOrBlank()) {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(26.dp)
            } else {
                Modifier
            }

            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(posterUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .then(blurModifier)
            )
        } else {
            // Fallback limpio derivado del tema
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                colorScheme.primaryContainer.copy(alpha = 0.35f),
                                colorScheme.surfaceContainerLow
                            )
                        )
                    )
            )
        }

        // Velo de oscurecimiento + tinte para garantizar legibilidad impecable (WCAG AA)
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.52f),
                            Color.Black.copy(alpha = 0.68f),
                            surfaceLow.copy(alpha = (veilAlpha * 0.92f).coerceIn(0.7f, 1.0f))
                        )
                    )
                )
        )

        // Contenido frontal que define la altura exacta de la tarjeta (incluye StatusButtonGroup)
        content()
    }
}
