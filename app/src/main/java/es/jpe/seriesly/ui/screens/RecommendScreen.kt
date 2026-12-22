package es.jpe.seriesly.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.items
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.ui.components.MediaItemCard
import es.jpe.seriesly.ui.components.ScrollProgressTopBar
import es.jpe.seriesly.ui.components.SingleClearTextField
import es.jpe.seriesly.ui.theme.SerieslyThemeDefaults
import es.jpe.seriesly.ui.theme.SerieslyTypography
import es.jpe.seriesly.ui.viewmodel.MainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecommendScreen(
    viewModel: MainViewModel,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val prompt by viewModel.recommendPrompt.collectAsState()
    val result by viewModel.recommendResult.collectAsState()
    val isLoading by viewModel.recommendIsLoading.collectAsState()
    val myMediaItems by viewModel.mediaItems.collectAsState()

    val lazyListState = rememberLazyListState()
    val colorScheme = MaterialTheme.colorScheme
    val extended = SerieslyThemeDefaults.extendedColors

    val examplePrompts = listOf(
        "Una película de ciencia ficción sobre viajes en el tiempo, de menos de dos horas, con nota de al menos 7,5 y que esté en Netflix",
        "Una serie corta sobre riesgos catastróficos para la humanidad, sin zombis",
        "Una comedia brillante de menos de hora y media para ver hoy",
        "Película sobre inteligencia artificial o futuro cercano con buena nota"
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                state = lazyListState,
                contentPadding = PaddingValues(bottom = 88.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. Cabecera y Campo de texto libre en español
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Recomiéndame",
                                style = SerieslyTypography.headlineMedium,
                                color = colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Asistente inteligente determinista 100 % local. Escribe tus preferencias en lenguaje natural.",
                            style = SerieslyTypography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        SingleClearTextField(
                            value = prompt,
                            onValueChange = { viewModel.recommendPrompt.value = it },
                            placeholder = "Ej. Una película de ciencia ficción sin zombis...",
                            onSearch = { viewModel.performRecommend() }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = { viewModel.performRecommend() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analizar preferencias y recomendar")
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Chips de ejemplo pulsables
                        Text(
                            text = "Ejemplos rápidos:",
                            style = SerieslyTypography.labelLarge,
                            color = colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            examplePrompts.forEach { ex ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colorScheme.surfaceContainerHigh)
                                        .border(
                                            width = 1.dp,
                                            color = colorScheme.outlineVariant.copy(alpha = 0.4f),
                                            shape = CircleShape
                                        )
                                        .clickable { viewModel.performRecommend(ex) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = ex,
                                        style = SerieslyTypography.labelSmall,
                                        color = colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Carga / Resultados
                if (isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Evaluando restricciones y cruzando bases de datos...",
                                    style = SerieslyTypography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else if (result != null) {
                    val res = result!!

                    // Chips de restricciones interpretadas y obras descartadas
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            if (res.interpretedChips.isNotEmpty()) {
                                Text(
                                    text = "Criterios interpretados:",
                                    style = SerieslyTypography.titleSmall,
                                    color = colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    res.interpretedChips.forEach { chip ->
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(colorScheme.primaryContainer)
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = chip,
                                                style = SerieslyTypography.labelMedium,
                                                color = colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            Text(
                                text = "Se descartaron ${res.discardedCount} obras por no cumplir estrictamente todos los criterios.",
                                style = SerieslyTypography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )

                            if (res.unfulfillableNote != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerHigh),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = res.unfulfillableNote,
                                            style = SerieslyTypography.bodyMedium,
                                            color = colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Lista de recomendaciones
                    if (res.recommendations.isNotEmpty()) {
                        items(res.recommendations, key = { it.mediaItem.id }) { recItem ->
                            val item = recItem.mediaItem
                            val existingInMyList = myMediaItems.firstOrNull {
                                it.dedupKey == item.dedupKey || it.titleKey == item.titleKey
                            }
                            val displayItem = existingInMyList ?: item

                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                Column {
                                    // Tarjeta con explicación breve sin spoilers
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = colorScheme.secondaryContainer.copy(alpha = 0.6f)),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 6.dp)
                                    ) {
                                        Text(
                                            text = recItem.explanation,
                                            style = SerieslyTypography.labelMedium,
                                            color = colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }

                                    MediaItemCard(
                                        item = displayItem,
                                        inListStatus = existingInMyList?.status,
                                        onStatusSelected = { newStatus ->
                                            if (existingInMyList != null) {
                                                viewModel.updateStatus(existingInMyList, newStatus)
                                            } else {
                                                viewModel.addMediaItem(item.copy(status = newStatus))
                                            }
                                        },
                                        onClick = {
                                            if (existingInMyList != null) {
                                                onItemClick(existingInMyList)
                                            } else {
                                                viewModel.addMediaItem(item)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ScrollProgressTopBar(
                lazyListState = lazyListState,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }
}
