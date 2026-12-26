package es.jpe.seriesly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.ui.theme.SerieslyThemeDefaults
import es.jpe.seriesly.ui.theme.SerieslyTypography
import es.jpe.seriesly.util.formatDuration
import es.jpe.seriesly.util.formatRating

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaItemCard(
    item: MediaItem,
    onStatusSelected: (WatchStatus) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    inListStatus: WatchStatus? = null,
    cachedPlatforms: List<es.jpe.seriesly.domain.model.PlatformEntry> = emptyList()
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = SerieslyThemeDefaults.extendedColors

    BlurredPosterCard(
        posterUrl = item.posterUrl,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Carátula / Portada compacta
                Box(
                    modifier = Modifier
                        .width(70.dp)
                        .height(102.dp)
                        .clip(MaterialTheme.shapes.medium)
                ) {
                    PosterImage(
                        posterUrl = item.posterUrl,
                        title = item.title,
                        year = item.year,
                        type = item.type,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(102.dp)
                    )
                }

                // Información del título ajustada exactamente al contenido
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    if (inListStatus != null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(extended.inListBg)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Bookmark,
                                    contentDescription = null,
                                    tint = extended.inListFg,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "En tu lista · ${inListStatus.label}",
                                    style = SerieslyTypography.labelSmall.copy(fontSize = 10.5.sp),
                                    color = extended.inListFg
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                    }

                    Text(
                        text = item.title,
                        style = SerieslyTypography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp
                        ),
                        color = colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = item.type.label,
                            style = SerieslyTypography.labelSmall,
                            color = colorScheme.primary
                        )
                        if (item.year != null) {
                            Text(
                                text = "·",
                                style = SerieslyTypography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = item.year.toString(),
                                style = SerieslyTypography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.durationMinutes != null && item.durationMinutes > 0) {
                            Text(
                                text = "·",
                                style = SerieslyTypography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatDuration(item.durationMinutes),
                                style = SerieslyTypography.labelSmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Nota IMDb
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Nota IMDb",
                            tint = extended.ratingAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${formatRating(item.imdbRating)} IMDb",
                            style = SerieslyTypography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            color = colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Plataformas disponibles siempre visibles
                    val activePlatforms = item.platforms.ifEmpty { cachedPlatforms }
                    val displaySummary = if (activePlatforms.isNotEmpty()) {
                        activePlatforms.joinToString(", ") { it.name }
                    } else {
                        "Sin datos"
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Plataformas: ",
                            style = SerieslyTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
                            color = colorScheme.primary
                        )
                        Text(
                            text = displaySummary,
                            style = SerieslyTypography.bodySmall.copy(fontSize = 11.sp),
                            color = if (activePlatforms.isNotEmpty()) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(
                                alpha = 0.75f
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (item.genres.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            maxItemsInEachRow = 2
                        ) {
                            item.genres.take(2).forEach { genre ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colorScheme.surfaceContainerHighest.copy(alpha = 0.6f))
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = genre,
                                        style = SerieslyTypography.labelSmall.copy(fontSize = 10.sp),
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Grupo de botones conectado Pendiente / Viendo / Vista
            // Si el item NO está en la lista guardada (inListStatus == null), NINGUNO de los 3 segmentos está seleccionado
            val activeStatus = if (inListStatus != null) item.status else null
            StatusButtonGroup(
                currentStatus = activeStatus,
                onStatusSelected = onStatusSelected
            )
        }
    }
}
