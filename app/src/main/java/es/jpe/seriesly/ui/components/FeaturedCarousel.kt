package es.jpe.seriesly.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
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
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.ui.theme.SerieslyThemeDefaults
import es.jpe.seriesly.ui.theme.SerieslyTypography
import es.jpe.seriesly.util.formatRating

@Composable
fun FeaturedCarousel(
    items: List<MediaItem>,
    onStatusSelected: (MediaItem, WatchStatus) -> Unit,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    cachedPlatformsMap: Map<String, List<PlatformEntry>> = emptyMap()
) {
    if (items.isEmpty()) return

    val seeingItems = items.filter { it.status == WatchStatus.VIENDO }
    val isSeeing = seeingItems.isNotEmpty()
    val displayItems = if (isSeeing) seeingItems else items.sortedByDescending { it.imdbRating ?: 0.0 }.take(6)
    val sectionTitle = if (isSeeing) "Sigues viendo" else "Imprescindibles"

    val colorScheme = MaterialTheme.colorScheme
    val extended = SerieslyThemeDefaults.extendedColors
    val lazyListState = rememberLazyListState()
    val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = lazyListState)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = if (isSeeing) Icons.Default.PlayCircle else Icons.Default.Star,
                contentDescription = null,
                tint = if (isSeeing) extended.statusViendoFg else extended.ratingAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = sectionTitle,
                style = SerieslyTypography.titleLarge,
                color = colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            state = lazyListState,
            flingBehavior = snapFlingBehavior,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(displayItems, key = { if (it.id != 0L) it.id else it.dedupKey }) { item ->
                BlurredPosterCard(
                    posterUrl = item.posterUrl,
                    modifier = Modifier
                        .width(280.dp)
                        .clip(MaterialTheme.shapes.large)
                        .clickable { onItemClick(item) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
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

                            Column(modifier = Modifier.weight(1f)) {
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

                                Text(
                                    text = "${item.type.label} · ${item.year ?: ""}",
                                    style = SerieslyTypography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )

                                Spacer(modifier = Modifier.height(2.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = extended.ratingAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "${formatRating(item.imdbRating)} IMDb",
                                        style = SerieslyTypography.labelMedium.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                        color = colorScheme.onSurface
                                    )
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                val activePlatforms = item.platforms.ifEmpty {
                                    cachedPlatformsMap[item.dedupKey] ?: emptyList()
                                }
                                val displaySummary = if (activePlatforms.isNotEmpty()) {
                                    activePlatforms.joinToString(", ") { it.name }
                                } else {
                                    "Sin datos"
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Plataformas: ",
                                        style = SerieslyTypography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
                                        color = colorScheme.primary
                                    )
                                    Text(
                                        text = displaySummary,
                                        style = SerieslyTypography.bodySmall.copy(fontSize = 10.5.sp),
                                        color = if (activePlatforms.isNotEmpty()) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(
                                            alpha = 0.75f
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        StatusButtonGroup(
                            currentStatus = item.status,
                            onStatusSelected = { newStatus -> onStatusSelected(item, newStatus) }
                        )
                    }
                }
            }
        }
    }
}
