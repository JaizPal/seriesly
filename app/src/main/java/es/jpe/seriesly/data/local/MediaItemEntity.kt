package es.jpe.seriesly.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.PlatformCategory
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.domain.model.WatchStatus
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val year: Int? = null,
    val type: String,
    val status: String,
    val imdbRating: Double? = null,
    val genresRaw: String = "",
    val durationMinutes: Int? = null,
    val synopsis: String = "",
    val posterUrl: String? = null,
    val platformsJson: String = "[]",
    val platformsCheckedDate: String = MediaItem.DEFAULT_PLATFORMS_CHECKED_DATE,
    val personalRating: Int? = null,
    val personalNotes: String = "",
    val themeTagsRaw: String = "",
    val addedAt: Long = System.currentTimeMillis(),
    val isSpanish: Boolean = false
) {
    fun toDomain(): MediaItem {
        val genresList = if (genresRaw.isBlank()) emptyList() else genresRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val themeTagsList = if (themeTagsRaw.isBlank()) emptyList() else themeTagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }

        val platformList = mutableListOf<PlatformEntry>()
        runCatching {
            val array = JSONArray(platformsJson)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val name = obj.optString("name", "")
                val categoryRaw = obj.optString("category", PlatformCategory.SUSCRIPCION.name)
                if (name.isNotBlank()) {
                    platformList.add(
                        PlatformEntry(
                            name = name,
                            category = PlatformCategory.fromRaw(categoryRaw)
                        )
                    )
                }
            }
        }

        return MediaItem(
            id = id,
            title = title,
            year = year,
            type = MediaType.fromRaw(type),
            status = WatchStatus.fromRaw(status),
            imdbRating = imdbRating,
            genres = genresList,
            durationMinutes = durationMinutes,
            synopsis = synopsis,
            posterUrl = posterUrl,
            platforms = platformList,
            platformsCheckedDate = platformsCheckedDate,
            personalRating = personalRating,
            personalNotes = personalNotes,
            themeTags = themeTagsList,
            addedAt = addedAt,
            isSpanish = isSpanish
        )
    }

    companion object {
        fun fromDomain(domain: MediaItem): MediaItemEntity {
            val platformsArray = JSONArray()
            domain.platforms.forEach { p ->
                val obj = JSONObject()
                obj.put("name", p.name)
                obj.put("category", p.category.name)
                platformsArray.put(obj)
            }

            return MediaItemEntity(
                id = domain.id,
                title = domain.title,
                year = domain.year,
                type = domain.type.name,
                status = domain.status.name,
                imdbRating = domain.imdbRating,
                genresRaw = domain.genres.joinToString(","),
                durationMinutes = domain.durationMinutes,
                synopsis = domain.synopsis,
                posterUrl = domain.posterUrl,
                platformsJson = platformsArray.toString(),
                platformsCheckedDate = domain.platformsCheckedDate,
                personalRating = domain.personalRating,
                personalNotes = domain.personalNotes,
                themeTagsRaw = domain.themeTags.joinToString(","),
                addedAt = domain.addedAt,
                isSpanish = domain.isSpanish
            )
        }
    }
}
