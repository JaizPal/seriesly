package es.jpe.seriesly.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.ui.components.FilterBarRow
import es.jpe.seriesly.ui.components.MediaItemCard
import es.jpe.seriesly.ui.components.ScrollProgressTopBar
import es.jpe.seriesly.ui.components.SingleClearTextField
import es.jpe.seriesly.ui.theme.SerieslyTypography
import es.jpe.seriesly.ui.viewmodel.MainViewModel

@Composable
fun DiscoverScreen(
    viewModel: MainViewModel,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val query by viewModel.discoverSearchQuery.collectAsState()
    val filter by viewModel.discoverFilter.collectAsState()
    val results by viewModel.discoverResults.collectAsState()
    val isLoading by viewModel.discoverIsLoading.collectAsState()
    val errorMsg by viewModel.discoverError.collectAsState()
    val myMediaItems by viewModel.mediaItems.collectAsState()

    val lazyListState = rememberLazyListState()
    val colorScheme = MaterialTheme.colorScheme

    // Filtrar resultados online locales
    val filteredResults = results.filter { filter.matchesOnline(it) }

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
                // 1. Buscador online
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Descubrir",
                            style = SerieslyTypography.headlineMedium,
                            color = colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Busca películas y series online sin API keys",
                            style = SerieslyTypography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        SingleClearTextField(
                            value = query,
                            onValueChange = { viewModel.onDiscoverQueryChange(it) },
                            placeholder = "Buscar películas o series online...",
                            onSearch = { viewModel.performDiscoverSearch() }
                        )
                    }
                }

                // 2. Filtros combinables
                if (results.isNotEmpty() || query.isNotEmpty()) {
                    item {
                        FilterBarRow(
                            filter = filter,
                            sortOption = es.jpe.seriesly.domain.model.SortOption.RATING,
                            onFilterChange = { viewModel.discoverFilter.value = it },
                            onSortChange = { },
                            showStatusFilter = false
                        )
                    }
                }

                // 3. Estado Inicial / Carga / Error / Resultados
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
                                    text = "Buscando en IMDb y TVMaze...",
                                    style = SerieslyTypography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else if (errorMsg != null) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = errorMsg!!,
                                    style = SerieslyTypography.bodyLarge,
                                    color = colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(onClick = { viewModel.performDiscoverSearch() }) {
                                    Text("Reintentar")
                                }
                            }
                        }
                    }
                } else if (query.trim().isEmpty()) {
                    // PANTALLA INICIAL VACÍA (MANDATORIO SEGÚN LA ESPECIFICACIÓN)
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                                Text(
                                    text = "Explora el catálogo global",
                                    style = SerieslyTypography.titleLarge,
                                    color = colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Escribe el título de cualquier película o serie arriba para buscar carátulas, detalles y añadirla al instante a tu lista.",
                                    style = SerieslyTypography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else if (filteredResults.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sin coincidencias con los filtros aplicados.",
                                style = SerieslyTypography.bodyLarge,
                                color = colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filteredResults, key = { it.key }) { onlineResult ->
                        // Comprobar si ya existe en la lista del usuario
                        val existingInMyList = myMediaItems.firstOrNull {
                            it.dedupKey == onlineResult.dedupKey || it.titleKey == onlineResult.titleKey
                        }

                        val itemForCard = existingInMyList ?: onlineResult.toMediaItem(WatchStatus.PENDIENTE)

                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            MediaItemCard(
                                item = itemForCard,
                                inListStatus = existingInMyList?.status,
                                onStatusSelected = { newStatus ->
                                    if (existingInMyList != null) {
                                        viewModel.updateStatus(existingInMyList, newStatus)
                                    } else {
                                        viewModel.addMediaItem(onlineResult.toMediaItem(newStatus))
                                    }
                                },
                                onClick = {
                                    if (existingInMyList != null) {
                                        onItemClick(existingInMyList)
                                    } else {
                                        viewModel.addMediaItem(onlineResult.toMediaItem(WatchStatus.PENDIENTE))
                                    }
                                }
                            )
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
