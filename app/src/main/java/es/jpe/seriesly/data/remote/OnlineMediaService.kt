package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.OnlineMediaResult
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.util.firstAlphanumericChar
import es.jpe.seriesly.util.normalizeText
import es.jpe.seriesly.util.resolveSearchAliases
import es.jpe.seriesly.util.stripHtml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class OnlineMediaService(
    private val tmdbProvider: TmdbMetadataProvider = TmdbMetadataProvider(),
    private val platformResolver: PlatformResolver = PlatformResolver(tmdbProvider = tmdbProvider)
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // Caché en memoria para búsquedas online y carátulas
    private val searchCache = ConcurrentHashMap<String, List<OnlineMediaResult>>()
    private val posterCache = ConcurrentHashMap<String, String>()

    suspend fun searchOnline(
        query: String,
        strictMovieOnly: Boolean = false
    ): List<OnlineMediaResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val cacheKey = "${normalizeText(trimmed)}|$strictMovieOnly"
        searchCache[cacheKey]?.let { return@withContext it }

        val combinedResults = mutableListOf<OnlineMediaResult>()

        // 1. Si la API de TMDB está disponible, buscar en TMDB primero
        if (tmdbProvider.isAvailable) {
            val tmdbResults = tmdbProvider.searchMetadata(trimmed, strictMovieOnly)
            combinedResults.addAll(tmdbResults)
        }

        // 2. Si no hay resultados de TMDB o como fuente primaria/secundaria, buscar en IMDb + TVMaze
        val aliases = resolveSearchAliases(trimmed)
        for (term in aliases) {
            val imdbResults = fetchImdbSuggestions(term)
            combinedResults.addAll(imdbResults)

            if (!strictMovieOnly) {
                val tvMazeResults = fetchTvMazeShows(term)
                combinedResults.addAll(tvMazeResults)
            }

            if (combinedResults.isNotEmpty() && tmdbProvider.isAvailable) break
        }

        val merged = mergeAndDeduplicate(combinedResults)
        if (merged.isNotEmpty()) {
            searchCache[cacheKey] = merged
        }
        return@withContext merged
    }

    suspend fun resolvePosterForTitle(
        title: String,
        year: Int? = null,
        type: MediaType = MediaType.MOVIE
    ): String? = withContext(Dispatchers.IO) {
        val cacheKey = "${normalizeText(title)}|${year ?: 0}|${type.name}"
        posterCache[cacheKey]?.let { return@withContext it }

        val candidates = searchOnline(title)
        if (candidates.isEmpty()) return@withContext null

        val normTargetTitle = normalizeText(title)

        // Algoritmo de puntuación de candidatos para carátulas:
        // +30 mismo tipo, +45 mismo año (+25 ±1 año, +8 ±3 años, -10 resto), +35 título exacto (+18 parcial), +5 fuente IMDb
        val bestCandidate = candidates.maxByOrNull { res ->
            var score = 0

            if (!res.posterUrl.isNullOrBlank()) score += 50 else score -= 100

            if (res.type == type) score += 30

            if (year != null && res.year != null) {
                val diff = abs(res.year - year)
                when {
                    diff == 0 -> score += 45
                    diff == 1 -> score += 25
                    diff <= 3 -> score += 8
                    else -> score -= 10
                }
            }

            val normResTitle = res.titleKey
            when {
                normResTitle == normTargetTitle -> score += 35
                normResTitle.contains(normTargetTitle) || normTargetTitle.contains(normResTitle) -> score += 18
            }

            if (res.source == "IMDb") score += 5

            score
        }

        val foundPoster = bestCandidate?.posterUrl
        if (!foundPoster.isNullOrBlank()) {
            posterCache[cacheKey] = foundPoster
        }
        return@withContext foundPoster
    }

    suspend fun resolvePlatformsForTitle(
        title: String,
        year: Int? = null,
        imdbId: String? = null,
        type: MediaType = MediaType.MOVIE
    ): List<PlatformEntry> = withContext(Dispatchers.IO) {
        platformResolver.resolvePlatforms(
            title = title,
            year = year,
            imdbId = imdbId,
            type = type
        )
    }

    private fun fetchImdbSuggestions(query: String): List<OnlineMediaResult> {
        val firstChar = firstAlphanumericChar(query)
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query)
        val url = "https://v3.sg.media-imdb.com/suggestion/$firstChar/$encoded.json"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "SerieslyApp/1.0 (Mozilla/5.0 Android)")
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                parseImdbJson(body)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseImdbJson(json: String): List<OnlineMediaResult> {
        val list = mutableListOf<OnlineMediaResult>()
        runCatching {
            val root = JSONObject(json)
            val d = root.optJSONArray("d") ?: return emptyList()

            for (i in 0 until d.length()) {
                val item = d.optJSONObject(i) ?: continue
                val qid = item.optString("qid", "")
                if (qid !in listOf("movie", "tvMovie", "tvSeries", "tvMiniSeries")) continue

                val title = item.optString("l", "")
                if (title.isBlank()) continue

                val id = item.optString("id", "")
                val year = item.optInt("y", 0).takeIf { it > 1900 }
                val mediaType = if (qid.contains("Series")) MediaType.SERIES else MediaType.MOVIE

                var rawPoster: String? = null
                val iObj = item.optJSONObject("i")
                if (iObj != null && iObj.has("imageUrl")) {
                    rawPoster = iObj.optString("imageUrl", "")
                }

                val resizedPoster = if (!rawPoster.isNullOrBlank()) {
                    rawPoster.replace(Regex("\\._V1_.*\\.jpg$"), "._V1_UX420_.jpg")
                } else null

                val stars = item.optString("s", "")
                val synopsis = if (stars.isNotBlank()) "Reparto: $stars" else ""

                list.add(
                    OnlineMediaResult(
                        key = "imdb_$id",
                        title = title,
                        originalTitle = title,
                        year = year,
                        type = mediaType,
                        imdbRating = null,
                        genres = emptyList(),
                        durationMinutes = null,
                        synopsis = synopsis,
                        posterUrl = resizedPoster,
                        themeTags = emptyList(),
                        source = "IMDb"
                    )
                )
            }
        }
        return list
    }

    private fun fetchTvMazeShows(query: String): List<OnlineMediaResult> {
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query)
        val url = "https://api.tvmaze.com/search/shows?q=$encoded"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "SerieslyApp/1.0")
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string() ?: return emptyList()
                parseTvMazeJson(body)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseTvMazeJson(json: String): List<OnlineMediaResult> {
        val list = mutableListOf<OnlineMediaResult>()
        runCatching {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val wrapper = array.optJSONObject(i) ?: continue
                val show = wrapper.optJSONObject("show") ?: continue

                val title = show.optString("name", "")
                if (title.isBlank()) continue

                val id = show.optInt("id", 0)
                val premiered = show.optString("premiered", "")
                val year = if (premiered.length >= 4) premiered.substring(0, 4).toIntOrNull() else null

                val ratingObj = show.optJSONObject("rating")
                val rating = ratingObj?.optDouble("average")?.takeIf { !it.isNaN() && it > 0 }

                val genresArray = show.optJSONArray("genres")
                val genres = mutableListOf<String>()
                if (genresArray != null) {
                    for (g in 0 until genresArray.length()) {
                        val genreEn = genresArray.optString(g, "")
                        genres.add(translateGenreToSpanish(genreEn))
                    }
                }

                val runtime = show.optInt("runtime", 0).takeIf { it > 0 }
                    ?: show.optInt("averageRuntime", 0).takeIf { it > 0 }

                val summaryRaw = show.optString("summary", "")
                val cleanSummary = stripHtml(summaryRaw)

                var posterUrl: String? = null
                val imageObj = show.optJSONObject("image")
                if (imageObj != null) {
                    posterUrl = imageObj.optString("medium", null) ?: imageObj.optString("original", null)
                }

                list.add(
                    OnlineMediaResult(
                        key = "tvmaze_$id",
                        title = title,
                        originalTitle = title,
                        year = year,
                        type = MediaType.SERIES,
                        imdbRating = rating,
                        genres = genres,
                        durationMinutes = runtime,
                        synopsis = cleanSummary,
                        posterUrl = posterUrl,
                        themeTags = emptyList(),
                        source = "TVMaze"
                    )
                )
            }
        }
        return list
    }

    private fun translateGenreToSpanish(genre: String): String {
        return when (genre.trim().lowercase()) {
            "science-fiction", "sci-fi" -> "Ciencia ficción"
            "comedy" -> "Comedia"
            "crime" -> "Crimen"
            "mystery" -> "Misterio"
            "action" -> "Acción"
            "adventure" -> "Aventura"
            "fantasy" -> "Fantasía"
            "horror" -> "Terror"
            "family" -> "Familia"
            "history" -> "Historia"
            "sports" -> "Deporte"
            "anime" -> "Animación"
            "animation" -> "Animación"
            "drama" -> "Drama"
            "thriller" -> "Thriller"
            "romance" -> "Romance"
            "music" -> "Música"
            "biography" -> "Biografía"
            "documentary" -> "Documental"
            else -> genre
        }
    }

    private fun mergeAndDeduplicate(results: List<OnlineMediaResult>): List<OnlineMediaResult> {
        val mergedList = mutableListOf<OnlineMediaResult>()

        for (item in results) {
            val normTitleNew = item.titleKey
            val yearNew = item.year

            val existingIndex = mergedList.indexOfFirst { existing ->
                val normTitleExisting = existing.titleKey
                val typeMatches = (existing.type == item.type)

                val titleMatches = normTitleExisting == normTitleNew ||
                        (normTitleExisting.isNotBlank() && normTitleNew.isNotBlank() &&
                                (normTitleExisting.contains(normTitleNew) || normTitleNew.contains(normTitleExisting)))

                val yearMatches = existing.year == null || yearNew == null || abs(existing.year - yearNew) <= 1

                typeMatches && titleMatches && yearMatches
            }

            if (existingIndex < 0) {
                mergedList.add(item)
            } else {
                val existing = mergedList[existingIndex]
                val bestPoster = if (!existing.posterUrl.isNullOrBlank()) existing.posterUrl else item.posterUrl
                val bestRating = existing.imdbRating ?: item.imdbRating
                val bestYear = existing.year ?: item.year
                val bestGenres = if (existing.genres.isNotEmpty()) existing.genres else item.genres
                val bestDuration = existing.durationMinutes ?: item.durationMinutes
                val bestSynopsis = if (existing.synopsis.isNotBlank() && existing.synopsis.length > item.synopsis.length) {
                    existing.synopsis
                } else {
                    item.synopsis.ifBlank { existing.synopsis }
                }

                mergedList[existingIndex] = existing.copy(
                    posterUrl = bestPoster,
                    imdbRating = bestRating,
                    year = bestYear,
                    genres = bestGenres,
                    durationMinutes = bestDuration,
                    synopsis = bestSynopsis
                )
            }
        }

        return mergedList
    }
}
