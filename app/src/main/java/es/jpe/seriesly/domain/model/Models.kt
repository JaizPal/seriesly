package es.jpe.seriesly.domain.model

import es.jpe.seriesly.util.normalizeText

enum class MediaType(val label: String) {
    MOVIE("Película"),
    SERIES("Serie");

    companion object {
        fun fromRaw(raw: String): MediaType {
            val norm = normalizeText(raw)
            return when {
                norm.contains("serie") || norm == "series" || norm == "tvseries" || norm == "tvminiseries" -> SERIES
                else -> MOVIE
            }
        }
    }
}

enum class WatchStatus(val label: String, val pluralLabel: String) {
    PENDIENTE("Pendiente", "Pendientes"),
    VIENDO("Viendo", "Viendo"),
    VISTA("Vista", "Vistas");

    companion object {
        fun fromRaw(raw: String): WatchStatus {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: PENDIENTE
        }
    }
}

enum class PlatformCategory(val label: String) {
    GRATIS("Gratis"),
    SUSCRIPCION("Suscripción"),
    ALQUILER("Alquiler"),
    COMPRA("Compra"),
    CINE("Cine");

    companion object {
        fun fromRaw(raw: String): PlatformCategory {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: SUSCRIPCION
        }
    }
}

data class PlatformEntry(
    val name: String,
    val category: PlatformCategory
)

enum class NoteType(val label: String) {
    LIBRO("Libro"),
    TEMA("Tema"),
    OTRO("Otro");

    companion object {
        fun fromRaw(raw: String): NoteType {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true) }
                ?: OTRO
        }
    }
}

data class MediaItem(
    val id: Long = 0L,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val type: MediaType = MediaType.MOVIE,
    val status: WatchStatus = WatchStatus.PENDIENTE,
    val imdbRating: Double? = null,
    val genres: List<String> = emptyList(),
    val durationMinutes: Int? = null,
    val synopsis: String = "",
    val posterUrl: String? = null,
    val platforms: List<PlatformEntry> = emptyList(),
    val platformsCheckedDate: String = DEFAULT_PLATFORMS_CHECKED_DATE,
    val personalRating: Int? = null,
    val personalNotes: String = "",
    val themeTags: List<String> = emptyList(),
    val addedAt: Long = System.currentTimeMillis(),
    val isSpanish: Boolean = false,
    val imdbId: String? = null
) {
    val dedupKey: String
        get() = "${normalizeText(title)}|${year ?: 0}|${type.name}"

    val titleKey: String
        get() = normalizeText(title)

    val platformsSummary: String
        get() {
            if (platforms.isEmpty()) return "Sin datos"
            return platforms.map { it.name }.distinct().joinToString(", ")
        }

    fun hasPlatform(platformName: String): Boolean {
        val target = normalizeText(platformName)
        return platforms.any { normalizeText(it.name) == target || normalizeText(it.name).contains(target) }
    }

    val hasFreePlatform: Boolean
        get() = platforms.any { it.category == PlatformCategory.GRATIS }

    companion object {
        const val DEFAULT_PLATFORMS_CHECKED_DATE = "2026-12-17"
    }
}

data class SideNote(
    val id: Long = 0L,
    val type: NoteType = NoteType.OTRO,
    val title: String,
    val detail: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class OnlineMediaResult(
    val key: String,
    val title: String,
    val originalTitle: String? = null,
    val year: Int? = null,
    val type: MediaType,
    val imdbRating: Double? = null,
    val genres: List<String> = emptyList(),
    val durationMinutes: Int? = null,
    val synopsis: String = "",
    val posterUrl: String? = null,
    val themeTags: List<String> = emptyList(),
    val source: String = ""
) {
    val dedupKey: String
        get() = "${normalizeText(title)}|${year ?: 0}|${type.name}"

    val titleKey: String
        get() = normalizeText(title)

    fun toMediaItem(status: WatchStatus): MediaItem {
        return MediaItem(
            title = title,
            year = year,
            type = type,
            status = status,
            imdbRating = imdbRating,
            genres = genres,
            durationMinutes = durationMinutes,
            synopsis = synopsis,
            posterUrl = posterUrl,
            platforms = emptyList(),
            platformsCheckedDate = MediaItem.DEFAULT_PLATFORMS_CHECKED_DATE,
            personalRating = null,
            personalNotes = "",
            themeTags = themeTags,
            addedAt = System.currentTimeMillis(),
            isSpanish = false
        )
    }
}

enum class SortOption(val label: String) {
    ADDED_AT("Fecha de añadido"),
    TITLE("Título"),
    YEAR("Año"),
    RATING("Nota IMDb")
}

data class MediaFilter(
    val status: WatchStatus? = null,
    val type: MediaType? = null,
    val genre: String? = null,
    val minYear: Int? = null,
    val maxYear: Int? = null,
    val minRating: Double? = null,
    val platform: String? = null,
    val freeOnly: Boolean = false
) {
    val activeCount: Int
        get() = listOfNotNull(
            status,
            type,
            genre,
            minYear,
            maxYear,
            minRating,
            platform,
            if (freeOnly) true else null
        ).size

    val hasAnyFilter: Boolean
        get() = activeCount > 0

    fun matches(
        item: MediaItem,
        includeStatus: Boolean = true
    ): Boolean {
        if (includeStatus && status != null && item.status != status) return false
        if (type != null && item.type != type) return false
        if (!genre.isNullOrBlank()) {
            val target = normalizeText(genre)
            if (item.genres.none { normalizeText(it) == target }) return false
        }
        if (minYear != null) {
            if (item.year == null || item.year < minYear) return false
        }
        if (maxYear != null) {
            if (item.year == null || item.year > maxYear) return false
        }
        if (minRating != null) {
            if (item.imdbRating == null || item.imdbRating < minRating) return false
        }
        if (!platform.isNullOrBlank()) {
            if (!item.hasPlatform(platform)) return false
        }
        if (freeOnly && !item.hasFreePlatform) return false
        return true
    }

    fun matchesOnline(result: OnlineMediaResult): Boolean {
        if (type != null && result.type != type) return false
        if (!genre.isNullOrBlank()) {
            val target = normalizeText(genre)
            if (result.genres.none { normalizeText(it) == target }) return false
        }
        if (minYear != null) {
            if (result.year == null || result.year < minYear) return false
        }
        if (maxYear != null) {
            if (result.year == null || result.year > maxYear) return false
        }
        if (minRating != null) {
            if (result.imdbRating == null || result.imdbRating < minRating) return false
        }
        // Online sin API keys no verifica plataformas en España: si el usuario filtra por plataforma, no pasa
        if (!platform.isNullOrBlank() || freeOnly) return false
        return true
    }
}

enum class AppearanceMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Oscuro");

    companion object {
        fun fromRaw(raw: String?): AppearanceMode {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
        }
    }
}

enum class ThemePaletteId(
    val displayName: String,
    val description: String
) {
    ORIGINAL("Original", "Índigo cinematográfico equilibrado"),
    CIRUELA("Ciruela", "Púrpura profundo y orquídea cálida"),
    DRACULA("Drácula", "Violeta nocturno con acento rosado"),
    NORD("Nord", "Azul glaciar y pizarra ártica"),
    SOLARIZADO("Solarizado", "Pergamino cálido con azul cian"),
    BOSQUE("Bosque", "Verde musgo y salvia orgánica"),
    OCEANO("Océano", "Azul profundo y turquesa marino"),
    ATARDECER("Atardecer", "Ámbar dorado y coral cálido"),
    GRAFITO("Grafito", "Monocromo sobrio de alto contraste");

    companion object {
        fun fromRaw(raw: String?): ThemePaletteId {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ORIGINAL
        }
    }
}

val KNOWN_PLATFORMS_ES: List<String> = listOf(
    "Netflix",
    "Prime Video",
    "HBO Max",
    "Disney+",
    "Movistar Plus+",
    "Apple TV+",
    "Filmin",
    "SkyShowtime",
    "RTVE Play"
)

val KNOWN_GENRES_ES: List<String> = listOf(
    "Acción",
    "Animación",
    "Aventura",
    "Biografía",
    "Ciencia ficción",
    "Comedia",
    "Crimen",
    "Deporte",
    "Documental",
    "Drama",
    "Familia",
    "Fantasía",
    "Historia",
    "Misterio",
    "Música",
    "Romance",
    "Terror",
    "Thriller"
)
