package es.jpe.seriesly.domain.recommendation

import es.jpe.seriesly.data.local.ReferenceBank
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ParsedConstraints(
    val exclusions: List<String> = emptyList(),
    val targetType: MediaType? = null,
    val requestedGenres: List<String> = emptyList(),
    val requestedWithoutGenres: List<String> = emptyList(),
    val requestedThemes: List<String> = emptyList(),
    val referenceTitle: String? = null,
    val isSpanishRequested: Boolean = false,
    val maxDuration: Int? = null,
    val minDuration: Int? = null,
    val shortPreferred: Boolean = false,
    val minRating: Double? = null,
    val minYear: Int? = null,
    val maxYear: Int? = null,
    val targetPlatform: String? = null,
    val targetPlatformJustWatchCode: String? = null,
    val excludedPlatforms: List<String> = emptyList(),
    val freeOnly: Boolean = false,
    val isThematic: Boolean = false,
    val hardConstraintsCount: Int = 0,
    val residualKeywords: List<String> = emptyList(),
    val interpretedChips: List<String> = emptyList()
)

data class RecommendationItem(
    val mediaItem: MediaItem,
    val reason: String,
    val isFromUserList: Boolean,
    val relevanceScore: Double,
    val affinityPercentage: Int = 85
)

data class RecommendationOutcome(
    val prompt: String,
    val constraints: ParsedConstraints,
    val matches: List<RecommendationItem>,
    val totalEvaluated: Int,
    val discardedCount: Int,
    val failureCounts: Map<String, Int>,
    val failureSummary: String? = null,
    val fallbackOnlineQuery: String? = null
)

object RecommendationEngine {

    val SPANISH_STOPWORDS: Set<String> = setOf(
        "una", "unos", "unas", "para", "sobre", "quiero", "busca", "algo", "entre", "donde",
        "tenga", "como", "estilo", "tipo", "buena", "mejor", "nota", "imdb", "menos", "horas",
        "minutos", "pelicula", "peliculas", "peli", "pelis", "serie", "series", "miniserie",
        "corta", "larga", "reciente", "clasica", "anos", "minimo", "maximo", "gratis",
        "netflix", "prime", "hbo", "disney", "movistar", "filmin", "skyshowtime", "rtve",
        "apple", "plus", "video", "play", "show", "obra", "obras", "titulos", "titulo",
        "ver", "dame", "recomiendame", "por", "favor", "este", "esta", "estos", "estas",
        "humanidad", "mundo", "gente", "personas", "persona", "vida", "adulto", "adultos"
    )

    val EXTRA_TOPIC_STEMS: Map<String, List<String>> = mapOf(
        "espanolas" to listOf("espanol", "espanola", "espanoles", "espanolas", "espana"),
        "espanoles" to listOf("espanol", "espanola", "espanoles", "espanolas", "espana"),
        "espanola" to listOf("espanol", "espanola", "espanoles", "espanolas", "espana"),
        "espanol" to listOf("espanol", "espanola", "espanoles", "espanolas", "espana"),
        "medicos" to listOf("hospital", "medicina", "medico", "sanitario", "doctor", "salud"),
        "medico" to listOf("hospital", "medicina", "medico", "sanitario", "doctor", "salud"),
        "medicina" to listOf("hospital", "medicina", "medico", "sanitario", "doctor", "salud"),
        "abogados" to listOf("abogado", "juicio", "tribunal", "ley", "defensor"),
        "abogado" to listOf("abogado", "juicio", "tribunal", "ley", "defensor"),
        "cocina" to listOf("cocina", "chef", "restaurante", "comida", "cocinero"),
        "chef" to listOf("cocina", "chef", "restaurante", "comida", "cocinero"),
        "japon" to listOf("japon", "fukushima", "shogun", "chihiro", "tokio", "samurai", "japonesa"),
        "japonesa" to listOf("japon", "fukushima", "shogun", "chihiro", "tokio", "samurai", "japonesa"),
        "corea" to listOf("corea", "seul", "parasitos", "surcoreana"),
        "coreana" to listOf("corea", "seul", "parasitos", "surcoreana"),
        "robos" to listOf("robos", "ladron", "louvre", "lupin", "atraco", "estafa"),
        "ladron" to listOf("robos", "ladron", "louvre", "lupin", "atraco", "estafa"),
        "futbol" to listOf("futbol", "baloncesto", "deporte", "equipo", "entrenador"),
        "zombis" to listOf("zombi", "zombis", "caminantes", "infectados", "muertos vivientes"),
        "zombi" to listOf("zombi", "zombis", "caminantes", "infectados", "muertos vivientes")
    )

    val JUSTWATCH_PLATFORM_CODES: Map<String, Pair<String, String>> = mapOf(
        "netflix" to ("Netflix" to "nfx"),
        "hbo" to ("HBO Max" to "mxx"),
        "max" to ("HBO Max" to "mxx"),
        "prime" to ("Prime Video" to "prv"),
        "amazon" to ("Prime Video" to "prv"),
        "disney" to ("Disney+" to "dnp"),
        "movistar" to ("Movistar Plus+" to "mp9"),
        "filmin" to ("Filmin" to "fil"),
        "apple" to ("Apple TV+" to "atp"),
        "skyshowtime" to ("SkyShowtime" to "sst"),
        "sky" to ("SkyShowtime" to "sst"),
        "atresplayer" to ("Atresplayer" to "atr"),
        "rtve" to ("RTVE Play" to "rtv")
    )

    val JUSTWATCH_GENRE_CODES: Map<String, Pair<String, String?>> = mapOf(
        "ciencia ficcion" to ("Sci-Fi" to "scf"),
        "sci-fi" to ("Sci-Fi" to "scf"),
        "scifi" to ("Sci-Fi" to "scf"),
        "comedia" to ("Comedy" to "cmy"),
        "romance" to ("Romance" to "rma"),
        "terror" to ("Horror" to "hrr"),
        "miedo" to ("Horror" to "hrr"),
        "suspense" to ("Thriller" to "trl"),
        "thriller" to ("Thriller" to "trl"),
        "accion" to ("Action" to "act"),
        "drama" to ("Drama" to "drm"),
        "crimen" to ("Crime" to "crm"),
        "animacion" to ("Animation" to "ani"),
        "documental" to ("Documentary" to "doc"),
        "fantasia" to ("Fantasy" to "fnt"),
        "aventura" to ("Adventure" to null),
        "familiar" to ("Family" to "fml"),
        "familia" to ("Family" to "fml"),
        "historia" to ("History" to "hst"),
        "historica" to ("History" to "hst"),
        "belica" to ("War" to "war"),
        "guerra" to ("War" to "war"),
        "western" to ("Western" to "wsn"),
        "deporte" to ("Sport" to "spt"),
        "biografica" to ("Biography" to null),
        "misterio" to ("Mystery" to null),
        "musical" to ("Music" to "msc"),
        "cine europeo" to ("European" to "eur")
    )

    private fun normalizeString(s: String): String {
        return Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .trim()
    }

    fun interpretPrompt(rawPrompt: String): ParsedConstraints {
        val norm = normalizeString(rawPrompt)
        if (norm.isBlank()) return ParsedConstraints()

        var residualText = norm
        val exclusions = mutableListOf<String>()
        val chips = mutableListOf<String>()
        val requestedGenres = mutableListOf<String>()
        val requestedWithoutGenres = mutableListOf<String>()
        val requestedThemes = mutableListOf<String>()

        // a) Exclusiones primero
        val exclusionRegex = Regex("(?:sin|nada de|evita|evitando|que no tenga|que no sea de|menos)\\s+([a-z0-9\\s]+?)(?=,|\\.|;| y | o | con | de | en |$)", RegexOption.IGNORE_CASE)
        exclusionRegex.findAll(norm).forEach { match ->
            val fullMatch = match.value
            val groupVal = match.groupValues[1].trim()

            val isLessDurationOrRating = fullMatch.startsWith("menos") && (groupVal.startsWith("de ") || groupVal.any { it.isDigit() })
            if (!isLessDurationOrRating && groupVal.isNotBlank()) {
                val cleanFrase = groupVal.split(" ").take(2).joinToString(" ")
                exclusions.add(cleanFrase)
                chips.add("Sin «$cleanFrase»")
                residualText = residualText.replace(fullMatch, " ")
            }
        }

        // Extracción de subgéneros y tropos complejos
        val adultAnimationRegex = Regex("\\b(animacion para adultos|animacion adulta|animada para adultos|dibujos para adultos|anime adulto|adult animation)\\b")
        if (adultAnimationRegex.containsMatchIn(residualText)) {
            requestedGenres.add("Animación")
            requestedWithoutGenres.add("Familia")
            requestedThemes.add("animación para adultos")
            chips.add("Animación para adultos 🔞")
            residualText = residualText.replace(adultAnimationRegex, " ")
        }

        // Extracción de obra de referencia (ej. "estilo Dark", "parecida a Interstellar", "como Memento", "como Primer")
        var referenceTitle: String? = null
        val refRegex = Regex("(?:estilo|parecid[aa] a|como|similar a|al estilo de)\\s+([a-z0-9\\s]{3,25})", RegexOption.IGNORE_CASE)
        val refMatch = refRegex.find(norm)
        if (refMatch != null) {
            val refVal = refMatch.groupValues[1].trim()
            if (refVal.isNotBlank() && !SPANISH_STOPWORDS.contains(refVal)) {
                referenceTitle = refVal
                chips.add("Estilo: $refVal")
                residualText = residualText.replace(refMatch.value, " ")
            }
        }

        // Reconocimiento de origen español
        var isSpanishRequested = false
        val spanishRegex = Regex("\\b(espanol|espanola|espanoles|espanolas|espana|cine espanol|serie espanola|produccion espanola)\\b")
        if (spanishRegex.containsMatchIn(residualText)) {
            isSpanishRequested = true
            chips.add("Origen: España 🇪🇸")
            residualText = residualText.replace(spanishRegex, " ")
        }

        // Plataformas con ventana de negación (32 caracteres antes)
        var targetPlatform: String? = null
        var targetPlatformCode: String? = null
        val excludedPlatforms = mutableListOf<String>()

        val negationPrefixes = listOf("sin", "nada de", "no quiero", "no me apetece", "no me gusta", "evitar", "evita", "que no sea", "no sea", "excepto", "fuera de")

        JUSTWATCH_PLATFORM_CODES.forEach { (keyword, info) ->
            val idx = residualText.indexOf(keyword)
            if (idx >= 0) {
                val windowStart = max(0, idx - 32)
                val windowText = residualText.substring(windowStart, idx)
                val isNegated = negationPrefixes.any { windowText.contains(it) }

                if (isNegated) {
                    excludedPlatforms.add(info.first)
                    chips.add("Sin ${info.first}")
                } else if (targetPlatform == null) {
                    targetPlatform = info.first
                    targetPlatformCode = info.second
                    chips.add("Plataforma: ${info.first}")
                }
                residualText = residualText.replace(keyword, " ")
            }
        }

        // b) Tipo (película / serie solo si se menciona uno)
        var targetType: MediaType? = null
        val hasMovie = Regex("\\b(pelicula|peliculas|peli|pelis|film|largometraje)\\b").containsMatchIn(residualText)
        val hasSeries = Regex("\\b(serie|series|miniserie|miniseries)\\b").containsMatchIn(residualText)

        if (hasMovie && !hasSeries) {
            targetType = MediaType.MOVIE
            chips.add("Tipo: Película")
            residualText = residualText.replace(Regex("\\b(pelicula|peliculas|peli|pelis|film|largometraje)\\b"), " ")
        } else if (hasSeries && !hasMovie) {
            targetType = MediaType.SERIES
            chips.add("Tipo: Serie")
            residualText = residualText.replace(Regex("\\b(serie|series|miniserie|miniseries)\\b"), " ")
        }

        // c) Géneros
        JUSTWATCH_GENRE_CODES.forEach { (keyword, pair) ->
            if (residualText.contains(keyword)) {
                val genreName = pair.first
                if (!requestedGenres.contains(genreName)) {
                    requestedGenres.add(genreName)
                    chips.add("Género: $genreName")
                }
                residualText = residualText.replace(keyword, " ")
            }
        }

        // e) Duración exacta en minutos
        var maxDuration: Int? = null

        if (residualText.contains("menos de dos horas") || residualText.contains("menos de 2 horas") || residualText.contains("menos de 120 min")) {
            maxDuration = 119
            chips.add("Duración < 2 h")
            residualText = residualText.replace("menos de dos horas", " ").replace("menos de 2 horas", " ").replace("menos de 120 min", " ")
        } else if (residualText.contains("menos de hora y media") || residualText.contains("menos de 90 min")) {
            maxDuration = 89
            chips.add("Duración < 1.5 h")
            residualText = residualText.replace("menos de hora y media", " ").replace("menos de 90 min", " ")
        } else if (residualText.contains("menos de una hora") || residualText.contains("menos de 60 min")) {
            maxDuration = 59
            chips.add("Duración < 1 h")
            residualText = residualText.replace("menos de una hora", " ").replace("menos de 60 min", " ")
        }

        val minDigitsMatch = Regex("(?:menos de|maximo|hasta|como mucho|no mas de)\\s*(\\d{2,3})\\s*(?:min|minutos)").find(residualText)
        if (minDigitsMatch != null) {
            val mins = minDigitsMatch.groupValues[1].toIntOrNull()
            if (mins != null && mins in 20..600) {
                maxDuration = mins - 1
                chips.add("Duración ≤ $mins min")
                residualText = residualText.replace(minDigitsMatch.value, " ")
            }
        }

        val hoursMatch = Regex("(?:menos de|maximo|hasta)\\s*(\\d(?:\\.\\d)?)\\s*h(?:oras?)?").find(residualText)
        if (hoursMatch != null) {
            val h = hoursMatch.groupValues[1].toDoubleOrNull()
            if (h != null) {
                val totalMins = (h * 60).roundToInt() - 1
                if (totalMins in 20..600) {
                    maxDuration = totalMins
                    chips.add("Duración < ${h} h")
                    residualText = residualText.replace(hoursMatch.value, " ")
                }
            }
        }

        var shortPreferred = false
        if (Regex("\\b(corta|corto|cortas|breves|miniserie)\\b").containsMatchIn(residualText)) {
            shortPreferred = true
            chips.add("Formato corto")
            residualText = residualText.replace(Regex("\\b(corta|corto|cortas|breves|miniserie)\\b"), " ")
        }

        // g) Época / Años (Extraer años primero para que los años 80/90 no pisen la nota)
        var minYear: Int? = null
        var maxYear: Int? = null

        val decadeMatch = Regex("anos (50|60|70|80|90|2000|2010|2020)|los (sesenta|setenta|ochenta|noventa)").find(residualText)
        if (decadeMatch != null) {
            val decStr = decadeMatch.groupValues[1].ifBlank { decadeMatch.groupValues[2] }
            when (decStr) {
                "50", "sesenta" -> { minYear = 1950; maxYear = 1959; chips.add("Años 50") }
                "60" -> { minYear = 1960; maxYear = 1969; chips.add("Años 60") }
                "70", "setenta" -> { minYear = 1970; maxYear = 1979; chips.add("Años 70") }
                "80", "ochenta" -> { minYear = 1980; maxYear = 1989; chips.add("Años 80") }
                "90", "noventa" -> { minYear = 1990; maxYear = 1999; chips.add("Años 90") }
                "2000" -> { minYear = 2000; maxYear = 2009; chips.add("Años 2000") }
                "2010" -> { minYear = 2010; maxYear = 2019; chips.add("Años 2010") }
                "2020" -> { minYear = 2020; maxYear = 2029; chips.add("Años 2020") }
            }
            residualText = residualText.replace(decadeMatch.value, " ")
        }

        val betweenYearsMatch = Regex("entre (19\\d\\d|20\\d\\d) y (19\\d\\d|20\\d\\d)").find(residualText)
        if (betweenYearsMatch != null) {
            minYear = betweenYearsMatch.groupValues[1].toIntOrNull()
            maxYear = betweenYearsMatch.groupValues[2].toIntOrNull()
            chips.add("Entre $minYear y $maxYear")
            residualText = residualText.replace(betweenYearsMatch.value, " ")
        }

        val beforeYearMatch = Regex("antes de (19\\d\\d|20\\d\\d)").find(residualText)
        if (beforeYearMatch != null) {
            val yVal = beforeYearMatch.groupValues[1].toIntOrNull() ?: 2000
            maxYear = yVal - 1
            chips.add("Antes de $yVal")
            residualText = residualText.replace(beforeYearMatch.value, " ")
        }

        val afterYearMatch = Regex("(?:despues de|desde) (19\\d\\d|20\\d\\d)").find(residualText)
        if (afterYearMatch != null) {
            minYear = afterYearMatch.groupValues[1].toIntOrNull() ?: 2020
            chips.add("Desde $minYear")
            residualText = residualText.replace(afterYearMatch.value, " ")
        }

        // f) Nota mínima (después de extraer los años)
        var minRating: Double? = null
        val ratingMatch = Regex("(?:nota|puntuacion|imdb|valoracion|calificacion)\\s*(?:de\\s*)?(?:al menos|minimo|minima|mayor que|mayor o igual que|mayor a|mas de|superior a|>=)?\\s*(\\d(?:[.,]\\d)?)\\s*(?:o mas|\\+)?").find(residualText)
        if (ratingMatch != null) {
            val rVal = ratingMatch.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (rVal != null && rVal in 1.0..10.0) {
                minRating = rVal
                chips.add("Nota IMDb ≥ $rVal")
                residualText = residualText.replace(ratingMatch.value, " ")
            }
        }

        if (minRating == null) {
            val ratingWithDecimalMatch = Regex("(?:al menos|minimo|>=)\\s*(\\d[.,]\\d)").find(residualText)
            if (ratingWithDecimalMatch != null) {
                val rVal = ratingWithDecimalMatch.groupValues[1].replace(',', '.').toDoubleOrNull()
                if (rVal != null && rVal in 1.0..10.0) {
                    minRating = rVal
                    chips.add("Nota IMDb ≥ $rVal")
                    residualText = residualText.replace(ratingWithDecimalMatch.value, " ")
                }
            }
        }

        if (minRating == null) {
            if (residualText.contains("muy buena") || residualText.contains("excelente") || residualText.contains("imprescindible") || residualText.contains("obra maestra")) {
                minRating = 8.0
                chips.add("Nota IMDb ≥ 8,0")
                residualText = residualText.replace("muy buena", " ").replace("excelente", " ").replace("imprescindible", " ").replace("obra maestra", " ")
            } else if (residualText.contains("buena nota") || residualText.contains("bien valorada")) {
                minRating = 7.5
                chips.add("Nota IMDb ≥ 7,5")
                residualText = residualText.replace("buena nota", " ").replace("bien valorada", " ")
            }
        }

        var freeOnly = false
        if (residualText.contains("gratis") || residualText.contains("gratuita")) {
            freeOnly = true
            chips.add("Acceso gratis")
            residualText = residualText.replace("gratis", " ").replace("gratuita", " ")
        }

        // Conteo de restricciones duras e inferencia temática
        val hardCount = (if (targetPlatform != null) 1 else 0) +
                (if (maxDuration != null) 1 else 0) +
                (if (minRating != null) 1 else 0) +
                (if (minYear != null || maxYear != null) 1 else 0)

        val isThematic = referenceTitle != null ||
                residualText.contains("sobre") ||
                residualText.contains("como") ||
                residualText.contains("ambientada en") ||
                residualText.contains("trate de") ||
                residualText.contains("parecido a") ||
                residualText.split(" ").count { it.length >= 4 && !SPANISH_STOPWORDS.contains(it) } >= 2

        // Palabras clave residuales
        val cleanedResidualWords = residualText
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.length >= 4 && !it.all { char -> char.isDigit() } && !SPANISH_STOPWORDS.contains(it) }

        val expandedKeywords = mutableListOf<String>()
        cleanedResidualWords.forEach { word ->
            expandedKeywords.add(word)
            EXTRA_TOPIC_STEMS[word]?.let { expandedKeywords.addAll(it) }
        }

        return ParsedConstraints(
            exclusions = exclusions,
            targetType = targetType,
            requestedGenres = requestedGenres.distinct(),
            requestedWithoutGenres = requestedWithoutGenres.distinct(),
            requestedThemes = requestedThemes.distinct(),
            referenceTitle = referenceTitle,
            isSpanishRequested = isSpanishRequested,
            maxDuration = maxDuration,
            minDuration = null,
            shortPreferred = shortPreferred,
            minRating = minRating,
            minYear = minYear,
            maxYear = maxYear,
            targetPlatform = targetPlatform,
            targetPlatformJustWatchCode = targetPlatformCode,
            excludedPlatforms = excludedPlatforms,
            freeOnly = freeOnly,
            isThematic = isThematic,
            hardConstraintsCount = hardCount,
            residualKeywords = expandedKeywords.distinct(),
            interpretedChips = chips
        )
    }

    fun runRecommendation(
        rawPrompt: String,
        myList: List<MediaItem>,
        referenceCatalog: List<MediaItem> = ReferenceBank.ITEMS
    ): RecommendationOutcome {
        val constraints = interpretPrompt(rawPrompt)

        val combinedMap = LinkedHashMap<String, Pair<MediaItem, Boolean>>()
        myList.forEach { item ->
            val key = item.dedupKey
            combinedMap[key] = item to true
        }
        referenceCatalog.forEach { item ->
            val key = item.dedupKey
            if (!combinedMap.containsKey(key)) {
                combinedMap[key] = item to false
            }
        }

        val totalEvaluated = combinedMap.size
        val failureCounts = mutableMapOf<String, Int>()
        val matches = mutableListOf<RecommendationItem>()

        for ((item, isFromList) in combinedMap.values) {
            val haystack = normalizeString("${item.title} ${item.genres.joinToString(" ")} ${item.themeTags.joinToString(" ")} ${item.synopsis}")

            // 0. Filtro estricto por origen español
            if (constraints.isSpanishRequested) {
                val isSpanishMatch = item.isSpanish ||
                        haystack.contains("espanol") || haystack.contains("espanola") ||
                        haystack.contains("espanoles") || haystack.contains("espanolas") ||
                        haystack.contains("espana") || haystack.contains("madrid") ||
                        haystack.contains("galicia") || haystack.contains("barcelona")

                if (!isSpanishMatch) {
                    failureCounts["Origen español"] = (failureCounts["Origen español"] ?: 0) + 1
                    continue
                }
            }

            // Exclusión de géneros no deseados
            if (constraints.requestedWithoutGenres.isNotEmpty()) {
                val hasForbiddenGenre = item.genres.any { g ->
                    constraints.requestedWithoutGenres.any { wg -> normalizeString(wg) == normalizeString(g) }
                }
                if (hasForbiddenGenre) {
                    failureCounts["Exclusión de género"] = (failureCounts["Exclusión de género"] ?: 0) + 1
                    continue
                }
            }

            // Exclusión de plataformas no deseadas
            if (constraints.excludedPlatforms.isNotEmpty()) {
                val hasExcludedPlatform = constraints.excludedPlatforms.any { exP -> item.hasPlatform(exP) }
                if (hasExcludedPlatform) {
                    failureCounts["Plataforma excluida"] = (failureCounts["Plataforma excluida"] ?: 0) + 1
                    continue
                }
            }

            // 1. Exclusiones
            if (constraints.exclusions.isNotEmpty()) {
                val hasExclusion = constraints.exclusions.any { ex ->
                    val cleanEx = normalizeString(ex)
                    if (cleanEx.length >= 4) {
                        haystack.contains(cleanEx)
                    } else false
                }
                if (hasExclusion) {
                    failureCounts["Exclusión"] = (failureCounts["Exclusión"] ?: 0) + 1
                    continue
                }
            }

            // 2. Tipo exacto
            if (constraints.targetType != null && item.type != constraints.targetType) {
                failureCounts["Tipo (${constraints.targetType.label})"] = (failureCounts["Tipo (${constraints.targetType.label})"] ?: 0) + 1
                continue
            }

            // 3. Nota mínima
            if (constraints.minRating != null && (item.imdbRating == null || item.imdbRating < constraints.minRating)) {
                failureCounts["Nota mínima (≥ ${constraints.minRating})"] = (failureCounts["Nota mínima (≥ ${constraints.minRating})"] ?: 0) + 1
                continue
            }

            // 4. Rango de años
            if (constraints.minYear != null && (item.year == null || item.year < constraints.minYear)) {
                failureCounts["Año mínimo (${constraints.minYear})"] = (failureCounts["Año mínimo (${constraints.minYear})"] ?: 0) + 1
                continue
            }
            if (constraints.maxYear != null && (item.year == null || item.year > constraints.maxYear)) {
                failureCounts["Año máximo (${constraints.maxYear})"] = (failureCounts["Año máximo (${constraints.maxYear})"] ?: 0) + 1
                continue
            }

            // 5. Duración
            if (constraints.maxDuration != null && item.durationMinutes != null && item.durationMinutes > constraints.maxDuration) {
                failureCounts["Duración máxima (< ${constraints.maxDuration + 1} min)"] = (failureCounts["Duración máxima (< ${constraints.maxDuration + 1} min)"] ?: 0) + 1
                continue
            }

            // 6. Plataforma en España
            if (constraints.targetPlatform != null && !item.hasPlatform(constraints.targetPlatform)) {
                failureCounts["Plataforma en España (${constraints.targetPlatform})"] = (failureCounts["Plataforma en España (${constraints.targetPlatform})"] ?: 0) + 1
                continue
            }

            // 7. Géneros (En conjunto verificado local exige al menos coincidencia en géneros)
            var matchedGenreCount = 0
            if (constraints.requestedGenres.isNotEmpty()) {
                val matchesGenre = constraints.requestedGenres.any { g ->
                    val normG = normalizeString(g)
                    val genreMatched = item.genres.any { normalizeString(it) == normG }
                    if (genreMatched) {
                        matchedGenreCount++
                        true
                    } else haystack.contains(normG)
                }
                if (!matchesGenre) {
                    val genreLabelStr = constraints.requestedGenres.joinToString()
                    failureCounts["Género ($genreLabelStr)"] = (failureCounts["Género ($genreLabelStr)"] ?: 0) + 1
                    continue
                }
            }

            // Puntuación de relevancia y porcentaje de afinidad
            val rawScore = matchedGenreCount * 3.5 + (item.imdbRating ?: 6.0) * 0.5
            val affinityPct = min(99, (75 + (rawScore * 1.5)).toInt())

            val reason = buildReasonText(item, constraints)

            matches.add(
                RecommendationItem(
                    mediaItem = item,
                    reason = reason,
                    isFromUserList = isFromList,
                    relevanceScore = rawScore,
                    affinityPercentage = affinityPct
                )
            )
        }

        val sortedMatches = matches.sortedWith(
            compareByDescending<RecommendationItem> { it.relevanceScore }
                .thenByDescending { it.mediaItem.imdbRating ?: 0.0 }
        )

        val discarded = totalEvaluated - sortedMatches.size

        val failureSummary = if (sortedMatches.isEmpty()) {
            val topFailures = failureCounts.entries.sortedByDescending { it.value }.take(2)
            val reasonsText = topFailures.joinToString(" y ") { "${it.key} (${it.value} descartadas)" }
            "No hay coincidencias en tu lista ni en el catálogo de referencia. Los principales motivos de descarte fueron: $reasonsText."
        } else null

        return RecommendationOutcome(
            prompt = rawPrompt,
            constraints = constraints,
            matches = sortedMatches,
            totalEvaluated = totalEvaluated,
            discardedCount = discarded,
            failureCounts = failureCounts,
            failureSummary = failureSummary,
            fallbackOnlineQuery = rawPrompt
        )
    }

    private fun buildReasonText(item: MediaItem, constraints: ParsedConstraints): String {
        val details = mutableListOf<String>()
        if (constraints.isSpanishRequested) {
            details.add("Producción española 🇪🇸")
        }
        if (constraints.requestedGenres.contains("Animación") && constraints.requestedWithoutGenres.contains("Familia")) {
            details.add("Animación para adultos 🔞")
        } else if (constraints.requestedGenres.isNotEmpty()) {
            val matched = item.genres.filter { g -> constraints.requestedGenres.any { normalizeString(it) == normalizeString(g) } }
            if (matched.isNotEmpty()) details.add("Género: ${matched.joinToString(", ")}")
        }
        if (item.imdbRating != null) {
            details.add("Nota ${item.imdbRating}")
        }
        if (constraints.targetPlatform != null && item.hasPlatform(constraints.targetPlatform)) {
            details.add("Disponible en ${constraints.targetPlatform}")
        } else if (item.platforms.isNotEmpty()) {
            details.add("Plataformas: ${item.platformsSummary}")
        }

        val summary = if (details.isNotEmpty()) details.joinToString(" · ") else "Cumple los criterios de tu búsqueda"
        return "Coincide con tu petición: $summary."
    }
}
