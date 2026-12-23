package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.util.stripHtml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

const val USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120 Safari/537.36"

data class CinemetaMetaItem(
    val imdbId: String,
    val name: String,
    val type: MediaType,
    val year: Int?,
    val genres: List<String>,
    val imdbRating: Double?,
    val description: String,
    val runtimeMinutes: Int?,
    val cast: List<String>,
    val director: List<String>,
    val posterUrl: String?
)

class CinemetaClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun searchCatalog(
        type: MediaType,
        query: String
    ): List<CinemetaMetaItem> = withContext(Dispatchers.IO) {
        val typeStr = if (type == MediaType.SERIES) "series" else "movie"
        val encoded = runCatching { URLEncoder.encode(query, "UTF-8") }.getOrDefault(query)
        val url = "https://v3-cinemeta.strem.io/catalog/$typeStr/top/search=$encoded.json"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()

        return@withContext runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<CinemetaMetaItem>()
                val body = response.body?.string() ?: return@use emptyList<CinemetaMetaItem>()
                parseCatalogJson(body, type)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun getMetaDetails(
        type: MediaType,
        imdbId: String
    ): CinemetaMetaItem? = withContext(Dispatchers.IO) {
        if (!imdbId.startsWith("tt")) return@withContext null
        val typeStr = if (type == MediaType.SERIES) "series" else "movie"
        val url = "https://v3-cinemeta.strem.io/meta/$typeStr/$imdbId.json"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()

        return@withContext runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                parseMetaJson(body, type)
            }
        }.getOrNull()
    }

    private fun parseCatalogJson(json: String, fallbackType: MediaType): List<CinemetaMetaItem> {
        val list = mutableListOf<CinemetaMetaItem>()
        runCatching {
            val root = JSONObject(json)
            val metas = root.optJSONArray("metas") ?: return emptyList()

            for (i in 0 until metas.length()) {
                val item = metas.optJSONObject(i) ?: continue
                val id = item.optString("id", "")
                if (!id.startsWith("tt")) continue

                val name = item.optString("name", "")
                if (name.isBlank()) continue

                val typeStr = item.optString("type", "")
                val type = if (typeStr == "series") MediaType.SERIES else fallbackType
                val yearStr = item.optString("year", "")
                val year = yearStr.take(4).toIntOrNull()
                val poster = if (item.has("poster") && !item.isNull("poster")) item.optString("poster", "") else null

                list.add(
                    CinemetaMetaItem(
                        imdbId = id,
                        name = name,
                        type = type,
                        year = year,
                        genres = emptyList(),
                        imdbRating = item.optDouble("imdbRating", 0.0).takeIf { it > 0 },
                        description = "",
                        runtimeMinutes = null,
                        cast = emptyList(),
                        director = emptyList(),
                        posterUrl = poster
                    )
                )
            }
        }
        return list
    }

    private fun parseMetaJson(json: String, fallbackType: MediaType): CinemetaMetaItem? {
        return runCatching {
            val root = JSONObject(json)
            val meta = root.optJSONObject("meta") ?: return null
            val id = meta.optString("id", "")
            if (!id.startsWith("tt")) return null

            val name = meta.optString("name", "")
            if (name.isBlank()) return null

            val typeStr = meta.optString("type", "")
            val type = if (typeStr == "series") MediaType.SERIES else fallbackType

            val yearRaw = meta.optString("year", "")
            val year = yearRaw.take(4).toIntOrNull() ?: meta.optString("releaseInfo", "").take(4).toIntOrNull()

            val genresArr = meta.optJSONArray("genres")
            val genres = mutableListOf<String>()
            if (genresArr != null) {
                for (g in 0 until genresArr.length()) {
                    genres.add(genresArr.optString(g, ""))
                }
            }

            val rating = meta.optDouble("imdbRating", 0.0).takeIf { it > 0 }
            val description = stripHtml(meta.optString("description", ""))

            val runtimeRaw = meta.optString("runtime", "")
            val runtimeMins = parseRuntimeToMinutes(runtimeRaw)

            val castArr = meta.optJSONArray("cast")
            val cast = mutableListOf<String>()
            if (castArr != null) {
                for (c in 0 until castArr.length()) {
                    cast.add(castArr.optString(c, ""))
                }
            }

            val dirArr = meta.optJSONArray("director")
            val directors = mutableListOf<String>()
            if (dirArr != null) {
                for (d in 0 until dirArr.length()) {
                    directors.add(dirArr.optString(d, ""))
                }
            }

            val poster = if (meta.has("poster") && !meta.isNull("poster")) meta.optString("poster", "") else null

            CinemetaMetaItem(
                imdbId = id,
                name = name,
                type = type,
                year = year,
                genres = genres,
                imdbRating = rating,
                description = description,
                runtimeMinutes = runtimeMins,
                cast = cast,
                director = directors,
                posterUrl = poster
            )
        }.getOrNull()
    }

    private fun parseRuntimeToMinutes(raw: String): Int? {
        if (raw.isBlank()) return null
        val clean = raw.lowercase().trim()
        clean.toIntOrNull()?.let { return it }

        val minsMatch = Regex("(\\d+)\\s*min").find(clean)
        if (minsMatch != null) return minsMatch.groupValues[1].toIntOrNull()

        val hoursMatch = Regex("(\\d+)\\s*h(?:our)?s?\\s*(?:(\\d+)\\s*m)?").find(clean)
        if (hoursMatch != null) {
            val h = hoursMatch.groupValues[1].toIntOrNull() ?: 0
            val m = hoursMatch.groupValues[2].toIntOrNull() ?: 0
            return h * 60 + m
        }

        return null
    }
}
