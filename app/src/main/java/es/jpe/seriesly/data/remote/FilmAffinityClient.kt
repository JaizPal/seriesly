package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.PlatformCategory
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.util.normalizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class FilmAffinityClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    suspend fun getPlatformsForTitle(
        title: String,
        year: Int? = null,
        type: MediaType? = null
    ): List<PlatformEntry> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return@withContext emptyList()

        val encodedQuery =
            runCatching { URLEncoder.encode(cleanTitle, "UTF-8") }.getOrDefault(cleanTitle)
        val searchUrl = "https://www.filmaffinity.com/es/search.php?stext=$encodedQuery"

        val request = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", userAgent)
            .header("Accept-Language", "es-ES,es;q=0.9")
            .build()

        return@withContext runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<PlatformEntry>()

                val html = response.body?.string() ?: return@use emptyList<PlatformEntry>()
                val finalUrl = response.request.url.toString()

                if (finalUrl.contains("film") && finalUrl.contains(".html")) {
                    // Redirigido directamente a la ficha de la película/serie
                    return@use parseFilmAffinityHtml(html)
                } else {
                    // Página con lista de resultados de búsqueda
                    val filmUrl = extractBestFilmUrlFromSearchResults(html, cleanTitle, year)
                    if (filmUrl != null) {
                        return@use fetchFilmPageAndParse(filmUrl)
                    }
                }
                emptyList<PlatformEntry>()
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchFilmPageAndParse(filmUrl: String): List<PlatformEntry> {
        val request = Request.Builder()
            .url(filmUrl)
            .header("User-Agent", userAgent)
            .header("Accept-Language", "es-ES,es;q=0.9")
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val html = response.body?.string() ?: return emptyList()
                parseFilmAffinityHtml(html)
            }
        }.getOrDefault(emptyList())
    }

    private fun extractBestFilmUrlFromSearchResults(
        html: String,
        targetTitle: String,
        targetYear: Int?
    ): String? {
        val normTarget = normalizeText(targetTitle)

        // Regex para buscar bloques de resultados: <a href="(/es/film\d+\.html)" ...>Title</a> ... <div class="year">YEAR</div>
        val titleLinkRegex = Regex(
            """<a\s+href="(/es/film\d+\.html)"[^>]*title="([^"]+)"[^>]*>""",
            RegexOption.IGNORE_CASE
        )
        val matches = titleLinkRegex.findAll(html).toList()

        if (matches.isEmpty()) {
            // Intentar buscar links por patrón genérico href="/es/film123456.html"
            val altLinkRegex =
                Regex("""href="(https?://www\.filmaffinity\.com/es/film\d+\.html|/es/film\d+\.html)"""")
            val match = altLinkRegex.find(html) ?: return null
            val rawPath = match.groupValues[1]
            return if (rawPath.startsWith("http")) rawPath else "https://www.filmaffinity.com$rawPath"
        }

        for (m in matches) {
            val href = m.groupValues[1]
            val titleFound = m.groupValues[2]
            val normFound = normalizeText(titleFound)

            if (normFound == normTarget || normFound.contains(normTarget) || normTarget.contains(
                    normFound
                )
            ) {
                return "https://www.filmaffinity.com$href"
            }
        }

        val firstHref = matches.first().groupValues[1]
        return "https://www.filmaffinity.com$firstHref"
    }

    private fun parseFilmAffinityHtml(html: String): List<PlatformEntry> {
        val result = mutableListOf<PlatformEntry>()

        // 1. Extraer bloques de streaming
        // FilmAffinity estructura proveedores en contenedores como <div class="buy-rent">, <div class="sub-stream">, <li class="st-provider">
        val providerImgRegex = Regex(
            """<(?:img|a|span)[^>]*?(?:alt|title|data-provider-name)="([^"]+)"[^>]*?>""",
            RegexOption.IGNORE_CASE
        )
        val streamSectionRegex = Regex(
            """(?:justwatch|buy-rent|sub-stream|rent-stream|buy-stream|st-provider|streaming-providers)[^>]*>(.*?)</div>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        val streamSections =
            streamSectionRegex.findAll(html).map { matchResult -> matchResult.groupValues[1] }
                .toList()
        val searchScope =
            if (streamSections.isNotEmpty()) streamSections.joinToString("\n") else html

        for (m in providerImgRegex.findAll(searchScope)) {
            val rawName = m.groupValues[1].trim()
            if (rawName.isBlank() || rawName.length > 40) continue

            val lower = rawName.lowercase()
            if (lower.contains("filmaffinity") || lower.contains("poster") || lower.contains("justwatch")) continue

            val category = determineCategoryFromContext(m.value, rawName)
            val normalized = normalizePlatformName(rawName)

            if (normalized != null) {
                result.add(PlatformEntry(name = normalized, category = category))
            }
        }

        // Búsqueda directa por palabras clave de proveedores populares en el área de streaming del HTML
        if (result.isEmpty()) {
            val knownPlatforms = listOf(
                "Netflix" to PlatformCategory.SUSCRIPCION,
                "Movistar Plus+" to PlatformCategory.SUSCRIPCION,
                "HBO Max" to PlatformCategory.SUSCRIPCION,
                "Max" to PlatformCategory.SUSCRIPCION,
                "Prime Video" to PlatformCategory.SUSCRIPCION,
                "Disney+" to PlatformCategory.SUSCRIPCION,
                "Filmin" to PlatformCategory.SUSCRIPCION,
                "SkyShowtime" to PlatformCategory.SUSCRIPCION,
                "Apple TV+" to PlatformCategory.SUSCRIPCION,
                "RTVE Play" to PlatformCategory.GRATIS,
                "Atresplayer" to PlatformCategory.SUSCRIPCION,
                "FlixOlé" to PlatformCategory.SUSCRIPCION,
                "Pluto TV" to PlatformCategory.GRATIS
            )

            for ((pName, pCat) in knownPlatforms) {
                val pNorm = normalizeText(pName)
                if (normalizeText(searchScope).contains(pNorm)) {
                    val finalName = if (pName == "Max") "HBO Max" else pName
                    result.add(PlatformEntry(name = finalName, category = pCat))
                }
            }
        }

        return result.distinctBy { Pair(it.name, it.category) }
    }

    private fun determineCategoryFromContext(snippet: String, name: String): PlatformCategory {
        val lower = snippet.lowercase()
        return when {
            lower.contains("rent") || lower.contains("alquiler") -> PlatformCategory.ALQUILER
            lower.contains("buy") || lower.contains("compra") -> PlatformCategory.COMPRA
            lower.contains("free") || lower.contains("gratis") -> PlatformCategory.GRATIS
            else -> PlatformCategory.SUSCRIPCION
        }
    }

    private fun normalizePlatformName(rawName: String): String? {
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
            clean.length in 3..25 && !lower.contains("jpg") && !lower.contains("png") -> clean
            else -> null
        }
    }
}
