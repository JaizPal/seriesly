package es.jpe.seriesly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.ui.theme.SerieslyTypography

@Composable
fun PosterImage(
    posterUrl: String?,
    title: String,
    year: Int? = null,
    type: MediaType = MediaType.MOVIE,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    if (!posterUrl.isNullOrBlank()) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(posterUrl)
                .crossfade(true)
                .build(),
            contentDescription = "Póster de $title",
            contentScale = contentScale,
            modifier = modifier,
            error = {
                FallbackPosterCover(
                    title = title,
                    year = year,
                    type = type,
                    modifier = Modifier.fillMaxSize()
                )
            },
            loading = {
                FallbackPosterCover(
                    title = title,
                    year = year,
                    type = type,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    } else {
        FallbackPosterCover(
            title = title,
            year = year,
            type = type,
            modifier = modifier
        )
    }
}

@Composable
fun FallbackPosterCover(
    title: String,
    year: Int? = null,
    type: MediaType = MediaType.MOVIE,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme

    val hash = title.hashCode()
    val c1 = when (Math.abs(hash) % 4) {
        0 -> colorScheme.primaryContainer
        1 -> colorScheme.secondaryContainer
        2 -> colorScheme.tertiaryContainer
        else -> colorScheme.surfaceContainerHigh
    }
    val c2 = colorScheme.surfaceContainerHighest

    Box(
        modifier = modifier
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(c1, c2)
                )
            )
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            Spacer(modifier = Modifier.weight(1f))

            Icon(
                imageVector = if (type == MediaType.SERIES) Icons.Default.Tv else Icons.Default.Movie,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(28.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = title,
                style = SerieslyTypography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (year != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = year.toString(),
                    style = SerieslyTypography.labelSmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
