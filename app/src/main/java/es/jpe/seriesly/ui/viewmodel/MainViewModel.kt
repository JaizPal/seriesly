package es.jpe.seriesly.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import es.jpe.seriesly.data.remote.TmdbRecommendationService
import es.jpe.seriesly.data.repository.MediaRepository
import es.jpe.seriesly.domain.model.AppearanceMode
import es.jpe.seriesly.domain.model.MediaFilter
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.OnlineMediaResult
import es.jpe.seriesly.domain.model.SideNote
import es.jpe.seriesly.domain.model.SortOption
import es.jpe.seriesly.domain.model.ThemePaletteId
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.domain.recommendation.CinemetaJustWatchEngine
import es.jpe.seriesly.domain.recommendation.RecommendationOutcome
import es.jpe.seriesly.util.normalizeText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: MediaRepository
) : ViewModel() {

    private val tmdbRecommendationService = TmdbRecommendationService()

    val mediaItems: StateFlow<List<MediaItem>> = repository.allMediaItemsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sideNotes: StateFlow<List<SideNote>> = repository.allSideNotesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val paletteId: StateFlow<ThemePaletteId> = repository.paletteIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemePaletteId.ORIGINAL)

    val appearanceMode: StateFlow<AppearanceMode> = repository.appearanceModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppearanceMode.SYSTEM)

    // Estado para "Mi lista"
    val myListSearchQuery = MutableStateFlow("")
    val myListFilter = MutableStateFlow(MediaFilter())
    val myListSortOption = MutableStateFlow(SortOption.ADDED_AT)
    val selectedCounterStatus = MutableStateFlow<WatchStatus?>(null)
    val showAddMediaDialog = MutableStateFlow(false)

    // Título en la ficha de detalle
    val detailItem = MutableStateFlow<MediaItem?>(null)

    // Estado para "Descubrir"
    val discoverSearchQuery = MutableStateFlow("")
    val discoverFilter = MutableStateFlow(MediaFilter())

    private val _discoverResults = MutableStateFlow<List<OnlineMediaResult>>(emptyList())
    val discoverResults: StateFlow<List<OnlineMediaResult>> = _discoverResults.asStateFlow()

    private val _discoverIsLoading = MutableStateFlow(false)
    val discoverIsLoading: StateFlow<Boolean> = _discoverIsLoading.asStateFlow()

    private val _discoverError = MutableStateFlow<String?>(null)
    val discoverError: StateFlow<String?> = _discoverError.asStateFlow()

    // Estado para "Recomiéndame" con Paginación
    val recommendPrompt = MutableStateFlow("")
    private val _recommendResult = MutableStateFlow<RecommendationOutcome?>(null)
    val recommendResult: StateFlow<RecommendationOutcome?> = _recommendResult.asStateFlow()

    private val _recommendIsLoading = MutableStateFlow(false)
    val recommendIsLoading: StateFlow<Boolean> = _recommendIsLoading.asStateFlow()

    private val _isRecommendLoadingMore = MutableStateFlow(false)
    val isRecommendLoadingMore: StateFlow<Boolean> = _isRecommendLoadingMore.asStateFlow()

    val recommendPage = MutableStateFlow(1)

    // Sugerencias Destacadas TMDB - Múltiples Secciones
    val tmdbFilterType = MutableStateFlow<MediaType?>(null)
    val tmdbFilterPlatform = MutableStateFlow<String?>(null)
    val tmdbFilterGenre = MutableStateFlow<String?>(null)

    private val _trendingWeekly = MutableStateFlow<List<OnlineMediaResult>>(emptyList())
    val trendingWeekly: StateFlow<List<OnlineMediaResult>> = _trendingWeekly.asStateFlow()

    private val _topRatedTmdb = MutableStateFlow<List<OnlineMediaResult>>(emptyList())
    val topRatedTmdb: StateFlow<List<OnlineMediaResult>> = _topRatedTmdb.asStateFlow()

    private val _spanishFeatured = MutableStateFlow<List<OnlineMediaResult>>(emptyList())
    val spanishFeatured: StateFlow<List<OnlineMediaResult>> = _spanishFeatured.asStateFlow()

    private val _streamingSpain = MutableStateFlow<List<OnlineMediaResult>>(emptyList())
    val streamingSpain: StateFlow<List<OnlineMediaResult>> = _streamingSpain.asStateFlow()

    private val _genreCarousel = MutableStateFlow<List<OnlineMediaResult>>(emptyList())
    val genreCarousel: StateFlow<List<OnlineMediaResult>> = _genreCarousel.asStateFlow()

    private val _tmdbSuggestionsLoading = MutableStateFlow(false)
    val tmdbSuggestionsLoading: StateFlow<Boolean> = _tmdbSuggestionsLoading.asStateFlow()

    // Mensajes de Copia de Seguridad
    private val _backupStatusMessage = MutableStateFlow<String?>(null)
    val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

    private val _isRefreshingPlatforms = MutableStateFlow(false)
    val isRefreshingPlatforms: StateFlow<Boolean> = _isRefreshingPlatforms.asStateFlow()

    private val _platformsCache =
        MutableStateFlow<Map<String, List<es.jpe.seriesly.domain.model.PlatformEntry>>>(emptyMap())
    val platformsCache: StateFlow<Map<String, List<es.jpe.seriesly.domain.model.PlatformEntry>>> =
        _platformsCache.asStateFlow()

    private var discoverJob: Job? = null

    init {
        loadTmdbFeaturedSuggestions()
        repository.resolveMissingPostersInBackground()
        repository.resolveMissingPlatformsInBackground()

        viewModelScope.launch {
            repository.allMediaItemsFlow.collect { items ->
                val newEntries = items.filter { it.platforms.isNotEmpty() }
                    .associate { it.dedupKey to it.platforms }
                if (newEntries.isNotEmpty()) {
                    _platformsCache.value = _platformsCache.value + newEntries
                }
            }
        }
    }

    // Lista filtrada y ordenada de "Mi lista"
    val filteredMyList: StateFlow<List<MediaItem>> = combine(
        mediaItems,
        myListSearchQuery,
        myListFilter,
        myListSortOption,
        selectedCounterStatus
    ) { items, query, filter, sort, counterStatus ->
        var list = items

        if (counterStatus != null) {
            list = list.filter { it.status == counterStatus }
        }

        if (query.isNotBlank()) {
            val target = normalizeText(query)
            list = list.filter { it.titleKey.contains(target) }
        }

        if (filter.hasAnyFilter) {
            list = list.filter { filter.matches(it, includeStatus = (counterStatus == null)) }
        }

        when (sort) {
            SortOption.ADDED_AT -> list.sortedByDescending { it.addedAt }
            SortOption.TITLE -> list.sortedBy { normalizeText(it.title) }
            SortOption.YEAR -> list.sortedByDescending { it.year ?: 0 }
            SortOption.RATING -> list.sortedByDescending { it.imdbRating ?: 0.0 }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun loadTmdbFeaturedSuggestions() {
        viewModelScope.launch {
            _tmdbSuggestionsLoading.value = true
            val type = tmdbFilterType.value
            val platform = tmdbFilterPlatform.value
            val genre = tmdbFilterGenre.value

            runCatching {
                val trending = tmdbRecommendationService.getTrendingWeek(type)
                val topRated = tmdbRecommendationService.getTopRated(type)
                val spanish = tmdbRecommendationService.getSpanishFeatured(type)
                val streaming = tmdbRecommendationService.getStreamingSpain(type, platform)
                val genreList = if (genre != null) tmdbRecommendationService.getGenreCarousel(genre, type) else emptyList()

                _trendingWeekly.value = trending
                _topRatedTmdb.value = topRated
                _spanishFeatured.value = spanish
                _streamingSpain.value = streaming
                _genreCarousel.value = genreList
            }
            _tmdbSuggestionsLoading.value = false
        }
    }

    fun updateStatus(item: MediaItem, newStatus: WatchStatus) {
        viewModelScope.launch {
            repository.updateStatus(item.id, newStatus)
            if (detailItem.value?.id == item.id) {
                detailItem.value = detailItem.value?.copy(status = newStatus)
            }
        }
    }

    fun addMediaItem(item: MediaItem) {
        viewModelScope.launch {
            val newId = repository.addMediaItem(item)
            val created = item.copy(id = newId)
            detailItem.value = created
        }
    }

    fun updateMediaItem(item: MediaItem) {
        viewModelScope.launch {
            repository.updateMediaItem(item)
            if (detailItem.value?.id == item.id) {
                detailItem.value = item
            }
        }
    }

    fun refreshPlatformsForMediaItem(item: MediaItem) {
        viewModelScope.launch {
            _isRefreshingPlatforms.value = true
            val updatedPlatforms = repository.fetchPlatformsForMediaItem(item)
            if (updatedPlatforms.isNotEmpty()) {
                val dateStr =
                    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                        .format(java.util.Date())
                val updatedItem = item.copy(
                    platforms = updatedPlatforms,
                    platformsCheckedDate = dateStr
                )
                if (detailItem.value?.id == item.id || (detailItem.value != null && detailItem.value?.titleKey == item.titleKey)) {
                    detailItem.value = updatedItem
                }
            }
            _isRefreshingPlatforms.value = false
        }
    }

    fun deleteMediaItem(id: Long) {
        viewModelScope.launch {
            repository.deleteMediaItem(id)
            if (detailItem.value?.id == id) {
                detailItem.value = null
            }
        }
    }

    fun addSideNote(note: SideNote) {
        viewModelScope.launch {
            repository.addSideNote(note)
        }
    }

    fun updateSideNote(note: SideNote) {
        viewModelScope.launch {
            repository.updateSideNote(note)
        }
    }

    fun deleteSideNote(id: Long) {
        viewModelScope.launch {
            repository.deleteSideNote(id)
        }
    }

    fun setPaletteId(id: ThemePaletteId) {
        viewModelScope.launch {
            repository.setPaletteId(id)
        }
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        viewModelScope.launch {
            repository.setAppearanceMode(mode)
        }
    }

    fun onDiscoverQueryChange(newQuery: String) {
        discoverSearchQuery.value = newQuery
        discoverJob?.cancel()

        if (newQuery.trim().length < 2) {
            _discoverResults.value = emptyList()
            _discoverError.value = null
            _discoverIsLoading.value = false
            return
        }

        discoverJob = viewModelScope.launch {
            delay(400)
            performDiscoverSearch(newQuery)
        }
    }

    fun performDiscoverSearch(query: String = discoverSearchQuery.value) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return

        viewModelScope.launch {
            _discoverIsLoading.value = true
            _discoverError.value = null

            val results = repository.searchOnline(
                query = trimmed,
                strictMovieOnly = (discoverFilter.value.type == MediaType.MOVIE)
            )

            _discoverIsLoading.value = false
            if (results.isEmpty()) {
                _discoverError.value = "No se encontraron resultados para «$trimmed». Revisa la ortografía o intenta con otro término."
            } else {
                _discoverResults.value = results
            }
        }
    }

    fun performRecommend(prompt: String = recommendPrompt.value) {
        if (prompt.isBlank()) return
        recommendPrompt.value = prompt
        recommendPage.value = 1

        viewModelScope.launch {
            _recommendIsLoading.value = true

            val outcome = CinemetaJustWatchEngine.executeSearch(prompt, mediaItems.value, page = 1)
            _recommendResult.value = outcome

            _recommendIsLoading.value = false
        }
    }

    fun loadMoreRecommend() {
        val currentOutcome = _recommendResult.value ?: return
        if (_isRecommendLoadingMore.value || _recommendIsLoading.value) return

        val nextPage = recommendPage.value + 1
        recommendPage.value = nextPage

        viewModelScope.launch {
            _isRecommendLoadingMore.value = true

            val nextOutcome = CinemetaJustWatchEngine.executeSearch(recommendPrompt.value, mediaItems.value, page = nextPage)
            if (nextOutcome.matches.isNotEmpty()) {
                val existingKeys = currentOutcome.matches.map { it.mediaItem.titleKey }.toSet()
                val newUnique = nextOutcome.matches.filter { !existingKeys.contains(it.mediaItem.titleKey) }

                _recommendResult.value = currentOutcome.copy(
                    matches = currentOutcome.matches + newUnique,
                    totalEvaluated = currentOutcome.totalEvaluated + nextOutcome.totalEvaluated
                )
            }

            _isRecommendLoadingMore.value = false
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = repository.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(json.toByteArray(Charsets.UTF_8))
                }
                _backupStatusMessage.value = "Copia de seguridad exportada con éxito."
            }.onFailure {
                _backupStatusMessage.value = "Error al exportar la copia de seguridad: ${it.localizedMessage}"
            }
        }
    }

    fun importBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.use { isStream ->
                    isStream.bufferedReader(Charsets.UTF_8).readText()
                } ?: return@launch

                val success = repository.importBackupJson(json)
                if (success) {
                    _backupStatusMessage.value = "Copia de seguridad importada con éxito. Datos restaurados."
                } else {
                    _backupStatusMessage.value = "Error: El archivo JSON seleccionado no es válido."
                }
            }.onFailure {
                _backupStatusMessage.value = "Error al importar la copia de seguridad: ${it.localizedMessage}"
            }
        }
    }

    fun clearBackupStatusMessage() {
        _backupStatusMessage.value = null
    }

    class Factory(private val repository: MediaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
