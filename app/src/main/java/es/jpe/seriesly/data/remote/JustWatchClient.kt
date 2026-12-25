package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.PlatformCategory
import es.jpe.seriesly.domain.model.PlatformEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class JustWatchTitleOffer(
    val titleEs: String,
    val year: Int?,
    val imdbId: String?,
    val imdbScore: Double?,
    val runtimeMinutes: Int?,
    val objectType: String?,
    val offers: List<PlatformEntry>
)

class JustWatchClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun getOffersForImdbId(
        titleQuery: String,
        targetImdbId: String
    ): List<PlatformEntry> = withContext(Dispatchers.IO) {
        val graphQlQuery = """
            query GetOffers(${'$'}title: String!) {
              popularTitles(country: "ES", first: 10, searchFilter: { query: ${'$'}title }) {
                edges {
                  node {
                    id
                    objectType
                    content(country: "ES", language: "es") {
                      title
                      originalReleaseYear
                      externalIds {
                        imdbId
                      }
                    }
                    offers(country: "ES", platform: WEB) {
                      monetizationType
                      standardWebURL
                      package {
                        clearName
                        shortName
                      }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val safeQuery = graphQlQuery.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")
        val safeTitle = titleQuery.replace("\\", "\\\\").replace("\"", "\\\"")
        val jsonBody = """{"query":"$safeQuery","variables":{"title":"$safeTitle"}}"""

        val request = Request.Builder()
            .url("https://apis.justwatch.com/graphql")
            .header("Origin", "https://www.justwatch.com")
            .header("Referer", "https://www.justwatch.com/")
            .header("User-Agent", USER_AGENT)
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
            .build()

        return@withContext runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<PlatformEntry>()
                val bodyStr = runCatching { response.body?.string() }.getOrNull()
                if (bodyStr.isNullOrBlank()) return@use emptyList<PlatformEntry>()
                parseOffersForImdbIdJson(bodyStr, targetImdbId)
            }
        }.getOrDefault(emptyList())
    }

    suspend fun getPopularTitlesPool(
        type: MediaType?,
        requiredPackages: List<String> = emptyList(),
        genreCodes: List<String> = emptyList(),
        minYear: Int?,
        maxYear: Int?,
        minImdbScore: Double?,
        maxRuntimeMinutes: Int?,
        first: Int = 30,
        offset: Int = 0
    ): List<JustWatchTitleOffer> = withContext(Dispatchers.IO) {
        val objectTypeStr = when (type) {
            MediaType.MOVIE -> "MOVIE"
            MediaType.SERIES -> "SHOW"
            null -> null
        }

        val packagesJson = if (requiredPackages.isNotEmpty()) requiredPackages.joinToString(prefix = "[", postfix = "]") { "\"$it\"" } else "null"
        val genresJson = if (genreCodes.isNotEmpty()) genreCodes.joinToString(prefix = "[", postfix = "]") { "\"$it\"" } else "null"

        val graphQlQuery = """
            query GetPopularPool {
              popularTitles(
                country: "ES",
                first: $first,
                offset: $offset,
                searchFilter: {
                  objectTypes: ${if (objectTypeStr != null) "[$objectTypeStr]" else "null"},
                  packages: $packagesJson,
                  genres: $genresJson,
                  releaseYear: ${if (minYear != null || maxYear != null) "{ min: ${minYear ?: 1900}, max: ${maxYear ?: 2030} }" else "null"}
                }
              ) {
                edges {
                  node {
                    id
                    objectType
                    content(country: "ES", language: "es") {
                      title
                      originalReleaseYear
                      runtime
                      scoring {
                        imdbScore
                      }
                      externalIds {
                        imdbId
                      }
                    }
                    offers(country: "ES", platform: WEB) {
                      monetizationType
                      standardWebURL
                      package {
                        clearName
                        shortName
                      }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val safeQuery = graphQlQuery.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")
        val jsonBody = """{"query":"$safeQuery"}"""

        val request = Request.Builder()
            .url("https://apis.justwatch.com/graphql")
            .header("Origin", "https://www.justwatch.com")
            .header("Referer", "https://www.justwatch.com/")
            .header("User-Agent", USER_AGENT)
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull()))
            .build()

        return@withContext runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<JustWatchTitleOffer>()
                val bodyStr = runCatching { response.body?.string() }.getOrNull()
                if (bodyStr.isNullOrBlank()) return@use emptyList<JustWatchTitleOffer>()
                parsePopularPoolJson(bodyStr, minImdbScore, maxRuntimeMinutes)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseOffersForImdbIdJson(json: String, targetImdbId: String): List<PlatformEntry> {
        val platforms = mutableListOf<PlatformEntry>()
        runCatching {
            val root = JSONObject(json)
            val data = root.optJSONObject("data") ?: return emptyList()
            val pop = data.optJSONObject("popularTitles") ?: return emptyList()
            val edges = pop.optJSONArray("edges") ?: return emptyList()

            for (i in 0 until edges.length()) {
                val edge = edges.optJSONObject(i) ?: continue
                val node = edge.optJSONObject("node") ?: continue
                val content = node.optJSONObject("content") ?: continue
                val extIds = content.optJSONObject("externalIds")
                val imdbId = extIds?.optString("imdbId", "") ?: ""

                if (imdbId == targetImdbId) {
                    val offersArr = node.optJSONArray("offers")
                    if (offersArr != null) {
                        platforms.addAll(parseOffersArray(offersArr))
                    }
                    break
                }
            }
        }
        return platforms.distinctBy { Pair(it.name, it.category) }
    }

    private fun parsePopularPoolJson(
        json: String,
        minImdbScore: Double?,
        maxRuntimeMinutes: Int?
    ): List<JustWatchTitleOffer> {
        val list = mutableListOf<JustWatchTitleOffer>()
        runCatching {
            val root = JSONObject(json)
            val data = root.optJSONObject("data") ?: return emptyList()
            val pop = data.optJSONObject("popularTitles") ?: return emptyList()
            val edges = pop.optJSONArray("edges") ?: return emptyList()

            for (i in 0 until edges.length()) {
                val edge = edges.optJSONObject(i) ?: continue
                val node = edge.optJSONObject("node") ?: continue
                val objectType = node.optString("objectType", "MOVIE")
                val content = node.optJSONObject("content") ?: continue

                val titleEs = content.optString("title", "")
                val year = content.optInt("originalReleaseYear", 0).takeIf { it > 1900 }
                val runtime = content.optInt("runtime", 0).takeIf { it > 0 }

                val scoring = content.optJSONObject("scoring")
                val imdbScore = scoring?.optDouble("imdbScore")?.takeIf { !it.isNaN() && it > 0 }

                val extIds = content.optJSONObject("externalIds")
                val imdbId = extIds?.optString("imdbId", "")?.takeIf { it.startsWith("tt") }

                if (imdbId.isNullOrBlank()) continue

                if (minImdbScore != null && (imdbScore == null || imdbScore < minImdbScore)) continue
                if (maxRuntimeMinutes != null && runtime != null && runtime > maxRuntimeMinutes) continue

                val offersArr = node.optJSONArray("offers")
                val offers = if (offersArr != null) parseOffersArray(offersArr) else emptyList()

                list.add(
                    JustWatchTitleOffer(
                        titleEs = titleEs,
                        year = year,
                        imdbId = imdbId,
                        imdbScore = imdbScore,
                        runtimeMinutes = runtime,
                        objectType = objectType,
                        offers = offers
                    )
                )
            }
        }
        return list.distinctBy { it.imdbId }
    }

    private fun parseOffersArray(offersArr: JSONArray): List<PlatformEntry> {
        val list = mutableListOf<PlatformEntry>()
        for (i in 0 until offersArr.length()) {
            val offer = offersArr.optJSONObject(i) ?: continue
            val monType = offer.optString("monetizationType", "")
            val pkg = offer.optJSONObject("package") ?: continue
            val rawName = pkg.optString("clearName", "")

            val category = when (monType) {
                "FLATRATE" -> PlatformCategory.SUSCRIPCION
                "FREE", "ADS" -> PlatformCategory.GRATIS
                "RENT" -> PlatformCategory.ALQUILER
                "BUY" -> PlatformCategory.COMPRA
                "CINEMA" -> PlatformCategory.CINE
                else -> null
            } ?: continue

            val normName = normalizePlatformName(rawName, category)
            if (normName.isNotBlank()) {
                list.add(PlatformEntry(normName, category))
            }
        }
        return list
    }

    private fun normalizePlatformName(rawName: String, category: PlatformCategory): String {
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
            lower.contains("apple tv") -> if (category == PlatformCategory.SUSCRIPCION) "Apple TV+" else "Apple Store"
            else -> clean
        }
    }
}
