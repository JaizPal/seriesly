package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.OnlineMediaResult
import es.jpe.seriesly.domain.model.PlatformCategory
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.util.stripHtml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

interface MediaMetadataProvider {
    suspend fun searchMetadata(query: String, strictMovieOnly: Boolean = false): List<OnlineMediaResult>
    suspend fun fetchDetailedPlatforms(id: String, type: MediaType): List<PlatformEntry>
}

class TmdbMetadataProvider(
    private val apiKey: String = es.jpe.seriesly.BuildConfig.TMDB_API_KEY
) : MediaMetadataProvider {

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    val isAvailable: Boolean
        get() = apiKey.isNotBlank()

    override suspend fun searchMetadata(
        query: String,
        strictMovieOnly: Boolean
    ): List<OnlineMediaResult> = withContext(Dispatchers.IO) {
        if (!isAvailable) return@withContext emptyList()

        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query)
        val url = "https://api.themoviedb.org/3/search/multi?query=$encoded&language=es-ES&api_key=$apiKey"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "SerieslyApp/1.0")
            .build()

        return@withContext runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<OnlineMediaResult>()
                val body = response.body?.string() ?: return@use emptyList<OnlineMediaResult>()
                parseTmdbSearchJson(body, strictMovieOnly)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseTmdbSearchJson(json: String, strictMovieOnly: Boolean): List<OnlineMediaResult> {
        val results = mutableListOf<OnlineMediaResult>()
        runCatching {
            val root = JSONObject(json)
            val array = root.optJSONArray("results") ?: return emptyList()

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val mediaTypeRaw = item.optString("media_type", "")
                if (mediaTypeRaw !in listOf("movie", "tv")) continue
                if (strictMovieOnly && mediaTypeRaw != "movie") continue

                val type = if (mediaTypeRaw == "tv") MediaType.SERIES else MediaType.MOVIE
                val title = if (mediaTypeRaw == "movie") item.optString("title", "") else item.optString("name", "")
                if (title.isBlank()) continue

                val originalTitle = if (mediaTypeRaw == "movie") item.optString("original_title", title) else item.optString("original_name", title)
                val dateStr = if (mediaTypeRaw == "movie") item.optString("release_date", "") else item.optString("first_air_date", "")
                val year = if (dateStr.length >= 4) dateStr.substring(0, 4).toIntOrNull() else null

                val rating = item.optDouble("vote_average", 0.0).takeIf { it > 0 }
                val overview = item.optString("overview", "")
                val posterPath = if (item.has("poster_path") && !item.isNull("poster_path")) item.optString("poster_path", "") else null
                val posterUrl = if (!posterPath.isNullOrBlank()) "https://image.tmdb.org/t/p/w500$posterPath" else null
                val id = item.optLong("id", 0L)

                results.add(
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
        return results
    }

    override suspend fun fetchDetailedPlatforms(
        id: String,
        type: MediaType
    ): List<PlatformEntry> = withContext(Dispatchers.IO) {
        if (!isAvailable || id.isBlank()) return@withContext emptyList()

        val cleanId = id.replace(Regex("[^0-9]"), "")
        if (cleanId.isBlank()) return@withContext emptyList()

        val endpoint = if (type == MediaType.SERIES) "tv" else "movie"
        val url = "https://api.themoviedb.org/3/$endpoint/$cleanId?language=es-ES&append_to_response=watch/providers&api_key=$apiKey"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "SerieslyApp/1.0")
            .build()

        return@withContext runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<PlatformEntry>()
                val body = response.body?.string() ?: return@use emptyList<PlatformEntry>()
                parseTmdbProvidersJson(body)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseTmdbProvidersJson(json: String): List<PlatformEntry> {
        val platforms = mutableListOf<PlatformEntry>()
        runCatching {
            val root = JSONObject(json)
            val watchObj = root.optJSONObject("watch/providers") ?: return emptyList()
            val resultsObj = watchObj.optJSONObject("results") ?: return emptyList()
            val esObj = resultsObj.optJSONObject("ES") ?: return emptyList()

            // Flatrate (Suscripción)
            esObj.optJSONArray("flatrate")?.let { array ->
                for (i in 0 until array.length()) {
                    val p = array.getJSONObject(i)
                    val name = p.optString("provider_name", "")
                    if (name.isNotBlank()) {
                        platforms.add(PlatformEntry(name, PlatformCategory.SUSCRIPCION))
                    }
                }
            }

            // Free (Gratis)
            esObj.optJSONArray("free")?.let { array ->
                for (i in 0 until array.length()) {
                    val p = array.getJSONObject(i)
                    val name = p.optString("provider_name", "")
                    if (name.isNotBlank()) {
                        platforms.add(PlatformEntry(name, PlatformCategory.GRATIS))
                    }
                }
            }

            // Rent (Alquiler)
            esObj.optJSONArray("rent")?.let { array ->
                for (i in 0 until array.length()) {
                    val p = array.getJSONObject(i)
                    val name = p.optString("provider_name", "")
                    if (name.isNotBlank()) {
                        platforms.add(PlatformEntry(name, PlatformCategory.ALQUILER))
                    }
                }
            }

            // Buy (Compra)
            esObj.optJSONArray("buy")?.let { array ->
                for (i in 0 until array.length()) {
                    val p = array.getJSONObject(i)
                    val name = p.optString("provider_name", "")
                    if (name.isNotBlank()) {
                        platforms.add(PlatformEntry(name, PlatformCategory.COMPRA))
                    }
                }
            }
        }
        return platforms.distinctBy { Pair(it.name, it.category) }
    }
}
