package es.jpe.seriesly.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
import es.jpe.seriesly.domain.recommendation.ParsedConstraints
import es.jpe.seriesly.domain.recommendation.RecommendationEngine
import es.jpe.seriesly.domain.recommendation.RecommendationItem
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

    // Estado para "Descubrir" (EMPIEZA VACÍO)
    val discoverSearchQuery = MutableStateFlow("")
    val discoverFilter = MutableStateFlow(MediaFilter())

    private val _discoverResults = MutableStateFlow<List<OnlineMediaResult>>(emptyList())
    val discoverResults: StateFlow<List<OnlineMediaResult>> = _discoverResults.asStateFlow()

    private val _discoverIsLoading = MutableStateFlow(false)
    val discoverIsLoading: StateFlow<Boolean> = _discoverIsLoading.asStateFlow()

    private val _discoverError = MutableStateFlow<String?>(null)
    val discoverError: StateFlow<String?> = _discoverError.asStateFlow()

    // Estado para "Recomiéndame"
    val recommendPrompt = MutableStateFlow("")
    private val _recommendResult = MutableStateFlow<RecommendationOutcome?>(null)
    val recommendResult: StateFlow<RecommendationOutcome?> = _recommendResult.asStateFlow()

    private val _recommendIsLoading = MutableStateFlow(false)
    val recommendIsLoading: StateFlow<Boolean> = _recommendIsLoading.asStateFlow()

    // Mensajes de Copia de Seguridad
    private val _backupStatusMessage = MutableStateFlow<String?>(null)
    val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

    private var discoverJob: Job? = null

    // Lista filtrada y ordenada de "Mi lista"
    val filteredMyList: StateFlow<List<MediaItem>> = combine(
        mediaItems,
        myListSearchQuery,
        myListFilter,
        myListSortOption,
        selectedCounterStatus
    ) { items, query, filter, sort, counterStatus ->
        var list = items

        // Filtro por contador rápido
        if (counterStatus != null) {
            list = list.filter { it.status == counterStatus }
        }

        // Buscador por título (con normalización)
        if (query.isNotBlank()) {
            val target = normalizeText(query)
            list = list.filter { it.titleKey.contains(target) }
        }

        // Filtros combinables
        if (filter.hasAnyFilter) {
            list = list.filter { filter.matches(it, includeStatus = (counterStatus == null)) }
        }

        // Ordenación
        when (sort) {
            SortOption.ADDED_AT -> list.sortedByDescending { it.addedAt }
            SortOption.TITLE -> list.sortedBy { normalizeText(it.title) }
            SortOption.YEAR -> list.sortedByDescending { it.year ?: 0 }
            SortOption.RATING -> list.sortedByDescending { it.imdbRating ?: 0.0 }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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
            delay(400) // Debounce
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

        viewModelScope.launch {
            _recommendIsLoading.value = true
            val initialOutcome = RecommendationEngine.runRecommendation(prompt, mediaItems.value)

            val updatedMatches = initialOutcome.matches.map { recItem ->
                var item = recItem.mediaItem
                if (item.posterUrl.isNullOrBlank()) {
                    val resolved = repository.searchOnline(item.title).firstOrNull { !it.posterUrl.isNullOrBlank() }?.posterUrl
                    if (!resolved.isNullOrBlank()) {
                        item = item.copy(posterUrl = resolved)
                    }
                }
                recItem.copy(mediaItem = item)
            }

            val outcome = initialOutcome.copy(matches = updatedMatches)

            if (outcome.matches.isEmpty() && outcome.fallbackOnlineQuery != null) {
                // Búsqueda online de apoyo si no hay candidatos locales
                val onlineResults = repository.searchOnline(prompt)
                val fallbackItems = onlineResults.take(4).map { res ->
                    RecommendationItem(
                        mediaItem = res.toMediaItem(WatchStatus.PENDIENTE),
                        reason = "Búsqueda online de apoyo: plataformas en España: Sin datos.",
                        isFromUserList = false,
                        relevanceScore = 5.0
                    )
                }

                _recommendResult.value = outcome.copy(
                    matches = fallbackItems,
                    failureSummary = (outcome.failureSummary ?: "No hay coincidencias locales.") + " (Hemos añadido sugerencias online de apoyo; plataformas en España: Sin datos)."
                )
            } else {
                _recommendResult.value = outcome
            }

            _recommendIsLoading.value = false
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
