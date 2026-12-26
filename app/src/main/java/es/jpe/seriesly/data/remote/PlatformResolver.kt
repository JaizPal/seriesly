package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.util.normalizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

class PlatformResolver(
    private val tmdbProvider: TmdbMetadataProvider = TmdbMetadataProvider(),
    private val filmAffinityClient: FilmAffinityClient = FilmAffinityClient(),
    private val justWatchClient: JustWatchClient = JustWatchClient()
) {

    suspend fun resolvePlatforms(
        title: String,
        year: Int? = null,
        imdbId: String? = null,
        type: MediaType = MediaType.MOVIE
    ): List<PlatformEntry> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return@withContext emptyList()

        val platforms = mutableListOf<PlatformEntry>()

        // 1. Intentar obtener plataformas mediante TMDB Watch Providers
        if (tmdbProvider.isAvailable) {
            runCatching {
                val tmdbId = resolveTmdbId(cleanTitle, year, type)
                if (!tmdbId.isNullOrBlank()) {
                    val tmdbPlatforms = tmdbProvider.fetchDetailedPlatforms(tmdbId, type)
                    if (tmdbPlatforms.isNotEmpty()) {
                        platforms.addAll(tmdbPlatforms)
                    }
                }
            }
        }

        // 2. Si TMDB no devolvió plataformas, intentar con FilmAffinity Scraper
        if (platforms.isEmpty()) {
            runCatching {
                val faPlatforms = filmAffinityClient.getPlatformsForTitle(cleanTitle, year, type)
                if (faPlatforms.isNotEmpty()) {
                    platforms.addAll(faPlatforms)
                }
            }
        }

        // 3. Si aún está vacío, intentar con JustWatch
        if (platforms.isEmpty()) {
            runCatching {
                val targetImdbId = imdbId ?: ""
                val jwPlatforms = justWatchClient.getOffersForImdbId(cleanTitle, targetImdbId)
                if (jwPlatforms.isNotEmpty()) {
                    platforms.addAll(jwPlatforms)
                }
            }
        }

        return@withContext normalizeAndDeduplicate(platforms)
    }

    private suspend fun resolveTmdbId(
        title: String,
        year: Int?,
        type: MediaType
    ): String? {
        val searchResults =
            tmdbProvider.searchMetadata(title, strictMovieOnly = (type == MediaType.MOVIE))
        if (searchResults.isEmpty()) return null

        val normTarget = normalizeText(title)

        val bestMatch = searchResults.firstOrNull { res ->
            val normResTitle = normalizeText(res.title)
            val typeMatches = res.type == type
            val yearMatches = year == null || res.year == null || abs(res.year - year) <= 1
            typeMatches && (normResTitle == normTarget || normResTitle.contains(normTarget) || normTarget.contains(
                normResTitle
            )) && yearMatches
        } ?: searchResults.firstOrNull { it.type == type } ?: searchResults.first()

        val rawId = bestMatch.key.substringAfterLast("_")
        return rawId.takeIf { id -> id.all { char -> char.isDigit() } }
    }

    private fun normalizeAndDeduplicate(list: List<PlatformEntry>): List<PlatformEntry> {
        val normalizedList = list.map { entry ->
            val cleanName = normalizeName(entry.name)
            entry.copy(name = cleanName)
        }
        return normalizedList.distinctBy { Pair(it.name, it.category) }
    }

    private fun normalizeName(rawName: String): String {
        val clean = rawName.replace(Regex("with Ads", RegexOption.IGNORE_CASE), "").trim()
        val lower = clean.lowercase()
        return when {
            lower.contains("netflix") -> "Netflix"
            lower.contains("prime video") || lower.contains("amazon") -> "Prime Video"
            lower.contains("hbo") || lower.contains("max") -> "HBO Max"
            lower.contains("disney") -> "Disney+"
            lower.contains("movistar") -> "Movistar Plus+"
            lower.contains("skyshowtime") -> "SkyShowtime"
            lower.contains("filmin") -> "Filmin"
            lower.contains("rtve") -> "RTVE Play"
            lower.contains("atresplayer") -> "Atresplayer"
            lower.contains("apple tv") -> "Apple TV+"
            lower.contains("flixol") -> "FlixOlé"
            lower.contains("pluto") -> "Pluto TV"
            lower.contains("rakuten") -> "Rakuten TV"
            else -> clean
        }
    }
}
