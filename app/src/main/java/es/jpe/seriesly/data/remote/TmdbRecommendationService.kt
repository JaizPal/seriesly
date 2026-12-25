package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.OnlineMediaResult
import es.jpe.seriesly.util.firstAlphanumericChar
import es.jpe.seriesly.util.normalizeText
import es.jpe.seriesly.util.resolveSearchAliases
import es.jpe.seriesly.util.stripHtml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * NOTA DE SEGURIDAD: La clave de API de TMDB expuesta anteriormente debe ser revocada
 * desde la consola de desarrollador de TMDB. No se deben incluir claves privadas ni secretos
 * en el APK o repositorio de cliente.
 */
class TmdbRecommendationService(
    private val apiKey: String = es.jpe.seriesly.BuildConfig.TMDB_API_KEY
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    val isAvailable: Boolean
        get() = apiKey.isNotBlank()

    // 1. Tendencias de la semana
    suspend fun getTrendingWeek(type: MediaType? = null): List<OnlineMediaResult> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptyList()
        val endpoint = when (type) {
            MediaType.MOVIE -> "movie"
            MediaType.SERIES -> "tv"
            null -> "all"
        }
        val url = "https://api.themoviedb.org/3/trending/$endpoint/week?language=es-ES&api_key=$apiKey"
        fetchAndParseListUrl(url)
    }

    // 2. Obras mejor valoradas de la historia
    suspend fun getTopRated(type: MediaType? = null): List<OnlineMediaResult> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptyList()
        val results = mutableListOf<OnlineMediaResult>()

        if (type == null || type == MediaType.MOVIE) {
            val moviesUrl = "https://api.themoviedb.org/3/movie/top_rated?language=es-ES&page=1&api_key=$apiKey"
            results.addAll(fetchAndParseListUrl(moviesUrl, forcedType = MediaType.MOVIE))
        }
        if (type == null || type == MediaType.SERIES) {
            val seriesUrl = "https://api.themoviedb.org/3/tv/top_rated?language=es-ES&page=1&api_key=$apiKey"
            results.addAll(fetchAndParseListUrl(seriesUrl, forcedType = MediaType.SERIES))
        }

        results.sortedByDescending { it.imdbRating ?: 0.0 }
    }

    // 3. Producciones Españolas destacadas
    suspend fun getSpanishFeatured(type: MediaType? = null): List<OnlineMediaResult> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptyList()
        discoverMedia(
            type = type,
            isSpanishOnly = true,
            minRating = 7.0
        )
    }

    // 4. Éxitos en Streaming en España
    suspend fun getStreamingSpain(type: MediaType? = null, platformName: String? = null): List<OnlineMediaResult> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptyList()
        discoverMedia(
            type = type,
            targetPlatform = platformName ?: "Netflix",
            minRating = 6.8
        )
    }

    // 5. Carrusel por categoría / género específico
    suspend fun getGenreCarousel(genreName: String, type: MediaType? = null): List<OnlineMediaResult> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptyList()
        discoverMedia(
            type = type,
            withGenreName = genreName,
            minRating = 6.5
        )
    }

    // 6. Recomendaciones por obra de referencia
    suspend fun getSimilarToTitle(referenceTitle: String): List<OnlineMediaResult> = withContext(Dispatchers.IO) {
        if (!isAvailable || referenceTitle.isBlank()) return@withContext emptyList()

        val encoded = runCatching { URLEncoder.encode(referenceTitle, "UTF-8") }.getOrDefault(referenceTitle)
        val searchUrl = "https://api.themoviedb.org/3/search/multi?query=$encoded&language=es-ES&api_key=$apiKey"

        val searchResults = fetchAndParseListUrl(searchUrl)
        val topMatch = searchResults.firstOrNull() ?: return@withContext emptyList()

        val matchId = topMatch.key.split("_").lastOrNull() ?: return@withContext emptyList()
        val endpoint = if (topMatch.type == MediaType.SERIES) "tv" else "movie"

        val recUrl = "https://api.themoviedb.org/3/$endpoint/$matchId/recommendations?language=es-ES&page=1&api_key=$apiKey"
        val recResults = fetchAndParseListUrl(recUrl, forcedType = topMatch.type)

        if (recResults.isNotEmpty()) return@withContext recResults

        val simUrl = "https://api.themoviedb.org/3/$endpoint/$matchId/similar?language=es-ES&page=1&api_key=$apiKey"
        fetchAndParseListUrl(simUrl, forcedType = topMatch.type)
    }

    // 7. Búsqueda avanzada con TMDB Discover API
    suspend fun discoverMedia(
        type: MediaType?,
        withGenreName: String? = null,
        withoutGenreName: String? = null,
        minRating: Double? = null,
        maxRuntime: Int? = null,
        minRuntime: Int? = null,
        targetPlatform: String? = null,
        isSpanishOnly: Boolean = false
    ): List<OnlineMediaResult> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptyList()

        val results = mutableListOf<OnlineMediaResult>()
        val endpoints = when (type) {
            MediaType.MOVIE -> listOf("movie")
            MediaType.SERIES -> listOf("tv")
            null -> listOf("movie", "tv")
        }

        val providerId = getProviderIdForPlatform(targetPlatform)

        for (endpoint in endpoints) {
            val isMovie = endpoint == "movie"
            val currentType = if (isMovie) MediaType.MOVIE else MediaType.SERIES
            val genreId = getGenreId(withGenreName, isMovie)
            val withoutGenreId = getGenreId(withoutGenreName, isMovie)

            val builder = StringBuilder("https://api.themoviedb.org/3/discover/$endpoint?language=es-ES&sort_by=popularity.desc&vote_count.gte=30&api_key=$apiKey")

            if (isSpanishOnly) {
                builder.append("&with_origin_country=ES&with_original_language=es")
            }
            if (genreId != null) builder.append("&with_genres=$genreId")
            if (withoutGenreId != null) builder.append("&without_genres=$withoutGenreId")
            if (minRating != null) builder.append("&vote_average.gte=$minRating")
            if (maxRuntime != null && isMovie) builder.append("&with_runtime.lte=$maxRuntime")
            if (minRuntime != null && isMovie) builder.append("&with_runtime.gte=$minRuntime")
            if (providerId != null) {
                builder.append("&with_watch_providers=$providerId&watch_region=ES")
            }

            val list = fetchAndParseListUrl(builder.toString(), forcedType = currentType)
            results.addAll(list)
        }

        results.distinctBy { Pair(normalizeText(it.title), it.type) }
    }

    private fun fetchAndParseListUrl(url: String, forcedType: MediaType? = null): List<OnlineMediaResult> {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "SerieslyApp/1.0")
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                parseTmdbJsonList(body, forcedType)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseTmdbJsonList(json: String, forcedType: MediaType? = null): List<OnlineMediaResult> {
        val list = mutableListOf<OnlineMediaResult>()
        runCatching {
            val root = JSONObject(json)
            val array = root.optJSONArray("results") ?: return emptyList()

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val mediaTypeRaw = item.optString("media_type", "")

                val type = when {
                    forcedType != null -> forcedType
                    mediaTypeRaw == "tv" -> MediaType.SERIES
                    mediaTypeRaw == "movie" -> MediaType.MOVIE
                    else -> if (item.has("title")) MediaType.MOVIE else MediaType.SERIES
                }

                val title = if (item.has("title")) item.optString("title", "") else item.optString("name", "")
                if (title.isBlank()) continue

                val originalTitle = if (item.has("original_title")) item.optString("original_title", title) else item.optString("original_name", title)
                val dateStr = if (item.has("release_date")) item.optString("release_date", "") else item.optString("first_air_date", "")
                val year = if (dateStr.length >= 4) dateStr.substring(0, 4).toIntOrNull() else null

                val rating = item.optDouble("vote_average", 0.0).takeIf { it > 0 }
                val overview = item.optString("overview", "")
                val posterPath = if (item.has("poster_path") && !item.isNull("poster_path")) item.optString("poster_path", "") else null
                val posterUrl = if (!posterPath.isNullOrBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else null
                val id = item.optLong("id", 0L)

                list.add(
                    OnlineMediaResult(
                        key = "tmdb_${type.name.lowercase()}_$id",
                        title = title,
                        originalTitle = originalTitle,
                        year = year,
                        type = type,
                        imdbRating = rating,
                        genres = emptyList(),
                        durationMinutes = null,
                        synopsis = stripHtml(overview),
                        posterUrl = posterUrl,
                        themeTags = emptyList(),
                        source = "TMDB"
                    )
                )
            }
        }
        return list
    }

    private fun getGenreId(genreName: String?, isMovie: Boolean): Int? {
        if (genreName == null) return null
        val norm = normalizeText(genreName)
        return when {
            norm.contains("animac") -> 16
            norm.contains("ciencia ficcion") || norm.contains("sci fi") -> if (isMovie) 878 else 10765
            norm.contains("comedia") -> 35
            norm.contains("drama") -> 18
            norm.contains("terror") || norm.contains("miedo") -> 27
            norm.contains("accion") -> if (isMovie) 28 else 10759
            norm.contains("aventura") -> if (isMovie) 12 else 10759
            norm.contains("crimen") -> 80
            norm.contains("misterio") -> 9648
            norm.contains("romance") -> 10749
            norm.contains("fantasia") -> if (isMovie) 14 else 10765
            norm.contains("historia") -> 36
            norm.contains("familia") -> 10751
            norm.contains("deporte") -> 10770
            else -> null
        }
    }

    private fun getProviderIdForPlatform(platformName: String?): String? {
        if (platformName == null) return null
        val norm = normalizeText(platformName)
        return when {
            norm.contains("netflix") -> "8"
            norm.contains("prime") || norm.contains("amazon") -> "119"
            norm.contains("hbo") || norm.contains("max") -> "384"
            norm.contains("disney") -> "337"
            norm.contains("movistar") -> "149"
            norm.contains("apple") -> "350"
            norm.contains("filmin") -> "63"
            norm.contains("skyshowtime") -> "1773"
            norm.contains("rtve") -> "541"
            else -> null
        }
    }
}
