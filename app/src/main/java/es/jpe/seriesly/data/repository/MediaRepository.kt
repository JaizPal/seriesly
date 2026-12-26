package es.jpe.seriesly.data.repository

import es.jpe.seriesly.data.datastore.UserPreferencesRepository
import es.jpe.seriesly.data.local.MediaItemDao
import es.jpe.seriesly.data.local.MediaItemEntity
import es.jpe.seriesly.data.local.SideNoteDao
import es.jpe.seriesly.data.local.SideNoteEntity
import es.jpe.seriesly.data.remote.OnlineMediaService
import es.jpe.seriesly.domain.model.AppearanceMode
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.OnlineMediaResult
import es.jpe.seriesly.domain.model.SideNote
import es.jpe.seriesly.domain.model.ThemePaletteId
import es.jpe.seriesly.domain.model.WatchStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONArray
import org.json.JSONObject

class MediaRepository(
    private val mediaItemDao: MediaItemDao,
    private val sideNoteDao: SideNoteDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val onlineMediaService: OnlineMediaService
) {
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val allMediaItemsFlow: Flow<List<MediaItem>> = mediaItemDao.getAllMediaItemsFlow().map { entities ->
        entities.map { it.toDomain() }
    }

    val allSideNotesFlow: Flow<List<SideNote>> = sideNoteDao.getAllSideNotesFlow().map { entities ->
        entities.map { it.toDomain() }
    }

    val paletteIdFlow: Flow<ThemePaletteId> = preferencesRepository.paletteIdFlow
    val appearanceModeFlow: Flow<AppearanceMode> = preferencesRepository.appearanceModeFlow

    suspend fun updateStatus(id: Long, newStatus: WatchStatus) {
        mediaItemDao.updateStatus(id, newStatus.name)
    }

    suspend fun addMediaItem(item: MediaItem): Long {
        val entity = MediaItemEntity.fromDomain(item)
        val newId = mediaItemDao.insert(entity)
        repositoryScope.launch {
            if (item.posterUrl.isNullOrBlank()) {
                val poster = onlineMediaService.resolvePosterForTitle(item.title, item.year, item.type)
                if (!poster.isNullOrBlank()) {
                    mediaItemDao.updatePosterUrl(newId, poster)
                }
            }
            if (item.platforms.isEmpty()) {
                val resolvedPlatforms = onlineMediaService.resolvePlatformsForTitle(
                    title = item.title,
                    year = item.year,
                    imdbId = item.imdbId,
                    type = item.type
                )
                if (resolvedPlatforms.isNotEmpty()) {
                    val dateStr =
                        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                            .format(java.util.Date())
                    val jsonStr = serializePlatformsToJson(resolvedPlatforms)
                    mediaItemDao.updatePlatforms(newId, jsonStr, dateStr)
                }
            }
        }
        return newId
    }

    suspend fun updateMediaItem(item: MediaItem) {
        val entity = MediaItemEntity.fromDomain(item)
        mediaItemDao.update(entity)
    }

    suspend fun deleteMediaItem(id: Long) {
        mediaItemDao.deleteById(id)
    }

    suspend fun addSideNote(note: SideNote): Long {
        val entity = SideNoteEntity.fromDomain(note)
        return sideNoteDao.insert(entity)
    }

    suspend fun updateSideNote(note: SideNote) {
        val entity = SideNoteEntity.fromDomain(note)
        sideNoteDao.update(entity)
    }

    suspend fun deleteSideNote(id: Long) {
        sideNoteDao.deleteById(id)
    }

    suspend fun setPaletteId(id: ThemePaletteId) {
        preferencesRepository.setPaletteId(id)
    }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        preferencesRepository.setAppearanceMode(mode)
    }

    suspend fun searchOnline(query: String, strictMovieOnly: Boolean = false): List<OnlineMediaResult> {
        return onlineMediaService.searchOnline(query, strictMovieOnly)
    }

    /**
     * Resuelve las carátulas faltantes con una concurrencia máxima de 4 peticiones simultáneas.
     */
    fun resolveMissingPostersInBackground() {
        repositoryScope.launch {
            kotlinx.coroutines.delay(1200)
            val itemsWithoutPoster = mediaItemDao.getItemsWithoutPoster()
            if (itemsWithoutPoster.isEmpty()) return@launch

            val semaphore = Semaphore(4)
            itemsWithoutPoster.forEach { entity ->
                launch {
                    semaphore.withPermit {
                        val domain = entity.toDomain()
                        val poster = onlineMediaService.resolvePosterForTitle(
                            title = domain.title,
                            year = domain.year,
                            type = domain.type
                        )
                        if (!poster.isNullOrBlank()) {
                            mediaItemDao.updatePosterUrl(entity.id, poster)
                        }
                    }
                }
            }
        }
    }

    /**
     * Resuelve las plataformas faltantes en segundo plano con concurrencia máxima de 3 peticiones.
     */
    fun resolveMissingPlatformsInBackground() {
        repositoryScope.launch {
            kotlinx.coroutines.delay(1500)
            val itemsWithoutPlatforms = mediaItemDao.getItemsWithoutPlatforms()
            if (itemsWithoutPlatforms.isEmpty()) return@launch

            val semaphore = Semaphore(3)
            itemsWithoutPlatforms.forEach { entity ->
                launch {
                    semaphore.withPermit {
                        val domain = entity.toDomain()
                        val platforms = onlineMediaService.resolvePlatformsForTitle(
                            title = domain.title,
                            year = domain.year,
                            imdbId = domain.imdbId,
                            type = domain.type
                        )
                        if (platforms.isNotEmpty()) {
                            val dateStr = java.text.SimpleDateFormat(
                                "yyyy-MM-dd",
                                java.util.Locale.getDefault()
                            ).format(java.util.Date())
                            val jsonStr = serializePlatformsToJson(platforms)
                            mediaItemDao.updatePlatforms(entity.id, jsonStr, dateStr)
                        }
                    }
                }
            }
        }
    }

    suspend fun fetchPlatformsForMediaItem(item: MediaItem): List<es.jpe.seriesly.domain.model.PlatformEntry> {
        val platforms = onlineMediaService.resolvePlatformsForTitle(
            title = item.title,
            year = item.year,
            imdbId = item.imdbId,
            type = item.type
        )
        if (platforms.isNotEmpty() && item.id != 0L) {
            val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                .format(java.util.Date())
            val jsonStr = serializePlatformsToJson(platforms)
            mediaItemDao.updatePlatforms(item.id, jsonStr, dateStr)
        }
        return platforms
    }

    private fun serializePlatformsToJson(platforms: List<es.jpe.seriesly.domain.model.PlatformEntry>): String {
        val array = JSONArray()
        platforms.forEach { p ->
            val obj = JSONObject()
            obj.put("name", p.name)
            obj.put("category", p.category.name)
            array.put(obj)
        }
        return array.toString()
    }

    suspend fun exportBackupJson(): String {
        val items = mediaItemDao.getAllMediaItems().map { it.toDomain() }
        val notes = sideNoteDao.getAllSideNotes().map { it.toDomain() }

        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val itemsArray = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("title", item.title)
            obj.put("year", item.year ?: JSONObject.NULL)
            obj.put("type", item.type.name)
            obj.put("status", item.status.name)
            obj.put("imdbRating", item.imdbRating ?: JSONObject.NULL)
            obj.put("genres", JSONArray(item.genres))
            obj.put("durationMinutes", item.durationMinutes ?: JSONObject.NULL)
            obj.put("synopsis", item.synopsis)
            obj.put("posterUrl", item.posterUrl ?: JSONObject.NULL)

            val platformsArray = JSONArray()
            item.platforms.forEach { p ->
                val pObj = JSONObject()
                pObj.put("name", p.name)
                pObj.put("category", p.category.name)
                platformsArray.put(pObj)
            }
            obj.put("platforms", platformsArray)
            obj.put("platformsCheckedDate", item.platformsCheckedDate)
            obj.put("personalRating", item.personalRating ?: JSONObject.NULL)
            obj.put("personalNotes", item.personalNotes)
            obj.put("themeTags", JSONArray(item.themeTags))
            obj.put("addedAt", item.addedAt)
            obj.put("isSpanish", item.isSpanish)
            itemsArray.put(obj)
        }
        root.put("mediaItems", itemsArray)

        val notesArray = JSONArray()
        notes.forEach { note ->
            val nObj = JSONObject()
            nObj.put("id", note.id)
            nObj.put("type", note.type.name)
            nObj.put("title", note.title)
            nObj.put("detail", note.detail)
            nObj.put("updatedAt", note.updatedAt)
            notesArray.put(nObj)
        }
        root.put("sideNotes", notesArray)

        return root.toString(2)
    }

    suspend fun importBackupJson(jsonStr: String): Boolean {
        return runCatching {
            val root = JSONObject(jsonStr)
            val itemsArray = root.optJSONArray("mediaItems") ?: return false
            val newItems = mutableListOf<MediaItemEntity>()

            for (i in 0 until itemsArray.length()) {
                val obj = itemsArray.getJSONObject(i)
                val item = MediaItem(
                    id = obj.optLong("id", 0L),
                    title = obj.getString("title"),
                    year = if (obj.isNull("year")) null else obj.optInt("year"),
                    type = es.jpe.seriesly.domain.model.MediaType.fromRaw(obj.optString("type", "MOVIE")),
                    status = WatchStatus.fromRaw(obj.optString("status", "PENDIENTE")),
                    imdbRating = if (obj.isNull("imdbRating")) null else obj.optDouble("imdbRating"),
                    genres = jsonArrayToStringList(obj.optJSONArray("genres")),
                    durationMinutes = if (obj.isNull("durationMinutes")) null else obj.optInt("durationMinutes"),
                    synopsis = obj.optString("synopsis", ""),
                    posterUrl = if (obj.isNull("posterUrl")) null else obj.optString("posterUrl"),
                    platforms = parsePlatformsJson(obj.optJSONArray("platforms")),
                    platformsCheckedDate = obj.optString("platformsCheckedDate", MediaItem.DEFAULT_PLATFORMS_CHECKED_DATE),
                    personalRating = if (obj.isNull("personalRating")) null else obj.optInt("personalRating"),
                    personalNotes = obj.optString("personalNotes", ""),
                    themeTags = jsonArrayToStringList(obj.optJSONArray("themeTags")),
                    addedAt = obj.optLong("addedAt", System.currentTimeMillis()),
                    isSpanish = obj.optBoolean("isSpanish", false)
                )
                newItems.add(MediaItemEntity.fromDomain(item))
            }

            val notesArray = root.optJSONArray("sideNotes") ?: JSONArray()
            val newNotes = mutableListOf<SideNoteEntity>()
            for (i in 0 until notesArray.length()) {
                val obj = notesArray.getJSONObject(i)
                val note = SideNote(
                    id = obj.optLong("id", 0L),
                    type = es.jpe.seriesly.domain.model.NoteType.fromRaw(obj.optString("type", "OTRO")),
                    title = obj.getString("title"),
                    detail = obj.optString("detail", ""),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
                newNotes.add(SideNoteEntity.fromDomain(note))
            }

            mediaItemDao.deleteAll()
            mediaItemDao.insertAll(newItems)

            sideNoteDao.deleteAll()
            sideNoteDao.insertAll(newNotes)

            true
        }.getOrDefault(false)
    }

    private fun jsonArrayToStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until array.length()) {
            list.add(array.getString(i))
        }
        return list
    }

    private fun parsePlatformsJson(array: JSONArray?): List<es.jpe.seriesly.domain.model.PlatformEntry> {
        if (array == null) return emptyList()
        val list = mutableListOf<es.jpe.seriesly.domain.model.PlatformEntry>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                es.jpe.seriesly.domain.model.PlatformEntry(
                    name = obj.getString("name"),
                    category = es.jpe.seriesly.domain.model.PlatformCategory.fromRaw(obj.optString("category", "SUSCRIPCION"))
                )
            )
        }
        return list
    }
}
