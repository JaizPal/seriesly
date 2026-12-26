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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.OnlineMediaResult
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.ui.components.BlurredPosterCard
import es.jpe.seriesly.ui.components.MediaItemCard
import es.jpe.seriesly.ui.components.PosterImage
import es.jpe.seriesly.ui.components.SingleClearTextField
import es.jpe.seriesly.ui.theme.SerieslyThemeDefaults
import es.jpe.seriesly.ui.theme.SerieslyTypography
import es.jpe.seriesly.ui.viewmodel.MainViewModel
import es.jpe.seriesly.util.formatRating

@OptIn(
    ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun RecommendScreen(
    viewModel: MainViewModel,
    onItemClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val prompt by viewModel.recommendPrompt.collectAsState()
    val outcome by viewModel.recommendResult.collectAsState()
    val isLoading by viewModel.recommendIsLoading.collectAsState()
    val isLoadingMore by viewModel.isRecommendLoadingMore.collectAsState()
    val myMediaItems by viewModel.mediaItems.collectAsState()
    val platformsCache by viewModel.platformsCache.collectAsState()

    val trendingWeekly by viewModel.trendingWeekly.collectAsState()
    val topRatedTmdb by viewModel.topRatedTmdb.collectAsState()
    val spanishFeatured by viewModel.spanishFeatured.collectAsState()
    val streamingSpain by viewModel.streamingSpain.collectAsState()
    val genreCarousel by viewModel.genreCarousel.collectAsState()
    val tmdbLoading by viewModel.tmdbSuggestionsLoading.collectAsState()

    val tmdbType by viewModel.tmdbFilterType.collectAsState()
    val tmdbPlatform by viewModel.tmdbFilterPlatform.collectAsState()
    val tmdbGenre by viewModel.tmdbFilterGenre.collectAsState()

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var selectedTab by remember { mutableIntStateOf(0) }
    val lazyListState = rememberLazyListState()
    val colorScheme = MaterialTheme.colorScheme

    val moodPrompts = listOf(
        "Series españolas" to "Series españolas galardonadas",
        "Intriga y giros inesperados" to "Una serie de misterio con giros imprevistos",
        "Miniseries breves" to "Una miniserie corta de alta calidad",
        "Películas (< 90 min)" to "Una película entretenida de menos de 90 minutos",
        "Suspenso y cine negro" to "Una película o serie de suspenso y cine negro",
        "Ciencia ficción y tecnología" to "Película sobre futuro cercano e inteligencia artificial"
    )

    val platformsList = listOf("Netflix", "Prime Video", "HBO Max", "Disney+", "Movistar Plus+", "Apple TV+", "Filmin", "SkyShowtime", "RTVE Play")
    val genresList = listOf("Acción", "Animación", "Ciencia ficción", "Comedia", "Crimen", "Drama", "Terror", "Thriller", "Romance")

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
                contentPadding = PaddingValues(bottom = 100.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Cabecera Principal y Selector de Pestañas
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
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Recomendaciones",
                                style = SerieslyTypography.headlineMedium,
                                color = colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Sugerencias personalizadas y catálogo destacado por categorías y plataformas",
                            style = SerieslyTypography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                            ) {
                                Text("Búsqueda por preferencias")
                            }
                            SegmentedButton(
                                selected = selectedTab == 1,
                                onClick = {
                                    selectedTab = 1
                                    if (trendingWeekly.isEmpty()) viewModel.loadTmdbFeaturedSuggestions()
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                            ) {
                                Text("Títulos destacados")
                            }
                        }
                    }
                }

                // PESTAÑA 0: ASISTENTE NATURAL
                if (selectedTab == 0) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            SingleClearTextField(
                                value = prompt,
                                onValueChange = { viewModel.recommendPrompt.value = it },
                                placeholder = "Ej.: Series españolas de intriga, miniseries dramáticas...",
                                onSearch = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    viewModel.performRecommend()
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Button(
                                onClick = {
                                    keyboardController?.hide()
                                    focusManager.clearFocus()
                                    viewModel.performRecommend()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Obtener recomendaciones")
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Sugerencias por temática:",
                                style = SerieslyTypography.labelLarge,
                                color = colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                moodPrompts.forEach { (label, textPrompt) ->
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colorScheme.surfaceContainerHigh)
                                            .border(
                                                width = 1.dp,
                                                color = colorScheme.outlineVariant.copy(alpha = 0.4f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                keyboardController?.hide()
                                                focusManager.clearFocus()
                                                viewModel.performRecommend(textPrompt)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = SerieslyTypography.labelMedium,
                                            color = colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isLoading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    LoadingIndicator(
                                        color = colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Buscando recomendaciones...",
                                        style = SerieslyTypography.bodyMedium,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else if (outcome != null) {
                        val res = outcome!!
                        val chips = res.constraints.interpretedChips

                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                if (chips.isNotEmpty()) {
                                    Text(
                                        text = "Criterios de búsqueda:",
                                        style = SerieslyTypography.titleSmall,
                                        color = colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        chips.forEach { chip ->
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
                                    text = "Títulos recomendados (${res.matches.size}):",
                                    style = SerieslyTypography.bodySmall,
                                    color = colorScheme.onSurfaceVariant
                                )

                                if (res.failureSummary != null && res.matches.isEmpty()) {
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
                                                text = res.failureSummary,
                                                style = SerieslyTypography.bodyMedium,
                                                color = colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (res.matches.isNotEmpty()) {
                            items(res.matches, key = { if (it.mediaItem.id != 0L) "id_${it.mediaItem.id}" else it.mediaItem.dedupKey }) { recItem ->
                                val item = recItem.mediaItem
                                val existingInMyList = myMediaItems.firstOrNull {
                                    it.dedupKey == item.dedupKey || it.titleKey == item.titleKey
                                }
                                val displayItem = existingInMyList ?: item

                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                    Column {
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = colorScheme.secondaryContainer.copy(alpha = 0.7f)),
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(colorScheme.primary)
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = "${recItem.affinityPercentage}% afinidad",
                                                        style = SerieslyTypography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = colorScheme.onPrimary
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = recItem.reason,
                                                    style = SerieslyTypography.labelMedium,
                                                    color = colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }

                                        MediaItemCard(
                                            item = displayItem,
                                            inListStatus = existingInMyList?.status,
                                            cachedPlatforms = platformsCache[displayItem.dedupKey]
                                                ?: emptyList(),
                                            onStatusSelected = { chosenStatus ->
                                                if (existingInMyList != null) {
                                                    viewModel.updateStatus(existingInMyList, chosenStatus)
                                                } else {
                                                    viewModel.addMediaItem(item.copy(status = chosenStatus))
                                                }
                                            },
                                            onClick = {
                                                val previewItem = existingInMyList ?: item.copy(id = 0L)
                                                onItemClick(previewItem)
                                            }
                                        )
                                    }
                                }
                            }

                            // Botón o cargador de Paginación
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLoadingMore) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            LoadingIndicator(
                                                color = colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "Buscando más títulos verificados...",
                                                style = SerieslyTypography.bodyMedium,
                                                color = colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { viewModel.loadMoreRecommend() },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Cargar más sugerencias verificadas")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // PESTAÑA 1: SUGERENCIAS TMDB MULTISECCIÓN CON FILTROS INTERACTIVOS
                if (selectedTab == 1) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Filtros rápidos de sugerencias:",
                                style = SerieslyTypography.labelLarge,
                                color = colorScheme.primary
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            // Filtro Tipo
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = tmdbType == null,
                                        onClick = {
                                            viewModel.tmdbFilterType.value = null
                                            viewModel.loadTmdbFeaturedSuggestions()
                                        },
                                        label = { Text("Todas") }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = tmdbType == MediaType.MOVIE,
                                        onClick = {
                                            viewModel.tmdbFilterType.value = MediaType.MOVIE
                                            viewModel.loadTmdbFeaturedSuggestions()
                                        },
                                        label = { Text("Películas") },
                                        leadingIcon = { Icon(Icons.Default.Movie, null, Modifier.size(16.dp)) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = tmdbType == MediaType.SERIES,
                                        onClick = {
                                            viewModel.tmdbFilterType.value = MediaType.SERIES
                                            viewModel.loadTmdbFeaturedSuggestions()
                                        },
                                        label = { Text("Series") },
                                        leadingIcon = { Icon(Icons.Default.Tv, null, Modifier.size(16.dp)) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Filtro Plataforma
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = tmdbPlatform == null,
                                        onClick = {
                                            viewModel.tmdbFilterPlatform.value = null
                                            viewModel.loadTmdbFeaturedSuggestions()
                                        },
                                        label = { Text("Todas las plataformas") }
                                    )
                                }
                                items(platformsList) { platform ->
                                    FilterChip(
                                        selected = tmdbPlatform == platform,
                                        onClick = {
                                            viewModel.tmdbFilterPlatform.value = if (tmdbPlatform == platform) null else platform
                                            viewModel.loadTmdbFeaturedSuggestions()
                                        },
                                        label = { Text(platform) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Filtro Género
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    FilterChip(
                                        selected = tmdbGenre == null,
                                        onClick = {
                                            viewModel.tmdbFilterGenre.value = null
                                            viewModel.loadTmdbFeaturedSuggestions()
                                        },
                                        label = { Text("Todos los géneros") }
                                    )
                                }
                                items(genresList) { genre ->
                                    FilterChip(
                                        selected = tmdbGenre == genre,
                                        onClick = {
                                            viewModel.tmdbFilterGenre.value = if (tmdbGenre == genre) null else genre
                                            viewModel.loadTmdbFeaturedSuggestions()
                                        },
                                        label = { Text(genre) }
                                    )
                                }
                            }
                        }
                    }

                    if (tmdbLoading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                LoadingIndicator(
                                    color = colorScheme.primary
                                )
                            }
                        }
                    } else if (trendingWeekly.isEmpty() && spanishFeatured.isEmpty() && streamingSpain.isEmpty() && topRatedTmdb.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No se pudieron obtener sugerencias de TMDB.",
                                    style = SerieslyTypography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(onClick = { viewModel.loadTmdbFeaturedSuggestions() }) {
                                    Icon(
                                        Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Reintentar")
                                }
                            }
                        }
                    } else {
                        // Sección 1: Tendencias semanales
                        item {
                            TmdbCarouselSection(
                                title = "🔥 Tendencias de la semana",
                                items = trendingWeekly,
                                onItemClick = { onItemClick(it.toMediaItem(WatchStatus.PENDIENTE)) },
                                onRefresh = { viewModel.loadTmdbFeaturedSuggestions() }
                            )
                        }

                        // Sección 2: Producciones Españolas Destacadas
                        item {
                            TmdbCarouselSection(
                                title = "🇪🇸 Lo mejor del cine y series españolas",
                                items = spanishFeatured,
                                onItemClick = { onItemClick(it.toMediaItem(WatchStatus.PENDIENTE)) }
                            )
                        }

                        // Sección 3: Éxitos en Streaming en España
                        item {
                            TmdbCarouselSection(
                                title = "🍿 Éxitos en ${tmdbPlatform ?: "Streaming en España"}",
                                items = streamingSpain,
                                onItemClick = { onItemClick(it.toMediaItem(WatchStatus.PENDIENTE)) }
                            )
                        }

                        // Sección 4: Carrusel por género específico si hay filtro
                        if (tmdbGenre != null && genreCarousel.isNotEmpty()) {
                            item {
                                TmdbCarouselSection(
                                    title = "🎬 Destacadas de $tmdbGenre",
                                    items = genreCarousel,
                                    onItemClick = { onItemClick(it.toMediaItem(WatchStatus.PENDIENTE)) }
                                )
                            }
                        }

                        // Sección 5: Imprescindibles de la historia
                        item {
                            TmdbCarouselSection(
                                title = "⭐ Imprescindibles de la historia",
                                items = topRatedTmdb,
                                onItemClick = { onItemClick(it.toMediaItem(WatchStatus.PENDIENTE)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TmdbCarouselSection(
    title: String,
    items: List<OnlineMediaResult>,
    onItemClick: (OnlineMediaResult) -> Unit,
    onRefresh: (() -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme

    if (items.isEmpty()) return

    Column(modifier = Modifier.padding(vertical = 10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = SerieslyTypography.titleLarge,
                color = colorScheme.onSurface
            )
            if (onRefresh != null) {
                IconButton(onClick = onRefresh) {
                    Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refrescar")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { it.key }) { res ->
                TmdbFeaturedCard(
                    result = res,
                    onItemClick = { onItemClick(res) }
                )
            }
        }
    }
}

@Composable
private fun TmdbFeaturedCard(
    result: OnlineMediaResult,
    onItemClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = SerieslyThemeDefaults.extendedColors

    Card(
        modifier = Modifier
            .width(145.dp)
            .height(215.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable { onItemClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainer)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Póster limpio de alta definición sin velo borroso
            PosterImage(
                posterUrl = result.posterUrl,
                title = result.title,
                type = result.type,
                modifier = Modifier.fillMaxSize()
            )

            // Velo con gradiente oscuro en la parte inferior para dar máximo contraste y legibilidad al texto
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f),
                                androidx.compose.ui.graphics.Color.Transparent,
                                androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.85f)
                            ),
                            startY = 0f,
                            endY = Float.POSITIVE_INFINITY
                        )
                    )
            )

            // Badge de Tipo arriba a la izquierda
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(colorScheme.surface.copy(alpha = 0.85f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = result.type.label,
                    style = SerieslyTypography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = colorScheme.primary
                )
            }

            // Título, Año y Puntuación abajo
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = result.title,
                    style = SerieslyTypography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 12.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (result.year != null || result.imdbRating != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (result.imdbRating != null) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = extended.ratingAccent,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "${formatRating(result.imdbRating)} TMDB",
                                style = SerieslyTypography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = androidx.compose.ui.graphics.Color.White,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
