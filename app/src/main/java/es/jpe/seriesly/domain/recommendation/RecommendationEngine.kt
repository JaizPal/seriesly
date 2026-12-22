package es.jpe.seriesly.domain.recommendation

import es.jpe.seriesly.data.local.ReferenceBank
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import java.text.Normalizer
import kotlin.math.roundToInt

data class ParsedConstraints(
    val exclusions: List<String> = emptyList(),
    val targetType: MediaType? = null,
    val requestedGenres: List<String> = emptyList(),
    val requestedThemes: List<String> = emptyList(),
    val maxDuration: Int? = null,
    val minDuration: Int? = null,
    val shortPreferred: Boolean = false,
    val minRating: Double? = null,
    val minYear: Int? = null,
    val maxYear: Int? = null,
    val targetPlatform: String? = null,
    val freeOnly: Boolean = false,
    val residualKeywords: List<String> = emptyList(),
    val interpretedChips: List<String> = emptyList()
)

data class RecommendationItem(
    val mediaItem: MediaItem,
    val reason: String,
    val isFromUserList: Boolean,
    val relevanceScore: Double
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
        "humanidad", "mundo", "gente", "personas", "persona", "vida"
    )

    val EXTRA_TOPIC_STEMS: Map<String, List<String>> = mapOf(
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

        // a) Exclusiones primero
        val exclusionRegex = Regex("(?:sin|nada de|evita|evitando|que no tenga|que no sea de|menos)\\s+([a-z0-9\\s]+?)(?=,|\\.|;| y | o | con | de | en |$)", RegexOption.IGNORE_CASE)
        exclusionRegex.findAll(norm).forEach { match ->
            val fullMatch = match.value
            val groupVal = match.groupValues[1].trim()

            // Si empieza por "menos" y el grupo empieza por "de " o contiene dígitos, NO es exclusión
            val isLessDurationOrRating = fullMatch.startsWith("menos") && (groupVal.startsWith("de ") || groupVal.any { it.isDigit() })
            if (!isLessDurationOrRating && groupVal.isNotBlank()) {
                val cleanFrase = groupVal.split(" ").take(2).joinToString(" ")
                exclusions.add(cleanFrase)
                chips.add("Sin «$cleanFrase»")
                residualText = residualText.replace(fullMatch, " ")
            }
        }

        // b) Tipo
        var targetType: MediaType? = null
        if (Regex("\\b(pelicula|peliculas|peli|pelis|film|largometraje)\\b").containsMatchIn(residualText)) {
            targetType = MediaType.MOVIE
            chips.add("Tipo: Película")
            residualText = residualText.replace(Regex("\\b(pelicula|peliculas|peli|pelis|film|largometraje)\\b"), " ")
        } else if (Regex("\\b(serie|series|miniserie|miniseries)\\b").containsMatchIn(residualText)) {
            targetType = MediaType.SERIES
            chips.add("Tipo: Serie")
            residualText = residualText.replace(Regex("\\b(serie|series|miniserie|miniseries)\\b"), " ")
        }

        // c) Géneros
        val requestedGenres = mutableListOf<String>()
        val genreDict = mapOf(
            "Ciencia ficción" to listOf("ciencia ficcion", "sci-fi", "scifi", "futurista", "espacial"),
            "Drama" to listOf("drama", "dramatica", "triste", "emotiva"),
            "Comedia" to listOf("comedia", "humor", "divertida", "graciosa"),
            "Thriller" to listOf("thriller", "suspense", "intriga", "tension"),
            "Crimen" to listOf("crimen", "policiaca", "mafia", "detectives"),
            "Terror" to listOf("terror", "miedo", "horror"),
            "Misterio" to listOf("misterio", "enigma"),
            "Aventura" to listOf("aventura"),
            "Acción" to listOf("accion"),
            "Romance" to listOf("romance", "romantica", "amor", "pareja"),
            "Fantasía" to listOf("fantasia", "magia", "mitologia"),
            "Historia" to listOf("historia", "historica", "hechos reales"),
            "Animación" to listOf("animacion", "animada", "anime"),
            "Familia" to listOf("familia", "familiar"),
            "Deporte" to listOf("deporte", "futbol", "baloncesto")
        )

        genreDict.forEach { (genreLabel, keywords) ->
            for (kw in keywords) {
                if (residualText.contains(kw)) {
                    if (!requestedGenres.contains(genreLabel)) {
                        requestedGenres.add(genreLabel)
                        chips.add("Género: $genreLabel")
                    }
                    residualText = residualText.replace(kw, " ")
                    break
                }
            }
        }

        // d) Temas con Regex
        val requestedThemes = mutableListOf<String>()
        val themeDict = mapOf(
            "viajes en el tiempo" to listOf("viaje en el tiempo", "viajes en el tiempo", "bucle temporal", "paradoja temporal"),
            "riesgos catastróficos" to listOf("riesgos catastroficos", "catastrofe", "fin del mundo", "apocalipsis", "postapocalipsis", "colapso civilizatorio", "colapso social", "extincion", "amenaza global", "nuclear", "desastre natural"),
            "espacio" to listOf("espacio", "astronauta", "marte", "luna", "planeta", "galaxia", "cosmos"),
            "inteligencia artificial" to listOf("inteligencia artificial", "robot", "robots", "replicantes"),
            "pandemia" to listOf("pandemia", "virus", "contagio", "epidemia"),
            "supervivencia" to listOf("supervivencia"),
            "espionaje" to listOf("espionaje", "espia", "espias", "mi5"),
            "memoria" to listOf("memoria", "amnesia", "alzheimer", "recuerdos"),
            "cine o serie española" to listOf("espanola", "espanol", "cine espanol", "serie espanola", "madrid", "galicia"),
            "zombis" to listOf("zombi", "zombis", "zombie", "muertos vivientes", "infectados"),
            "distopía" to listOf("distopia", "distopica", "futuro cercano"),
            "familia" to listOf("familia", "familiar")
        )

        // Verificación crítica para inteligencia artificial usando \bia\b
        if (Regex("\\bia\\b").containsMatchIn(residualText) || themeDict["inteligencia artificial"]!!.any { residualText.contains(it) }) {
            requestedThemes.add("inteligencia artificial")
            chips.add("Tema: inteligencia artificial")
            themeDict["inteligencia artificial"]!!.forEach { residualText = residualText.replace(it, " ") }
            residualText = residualText.replace(Regex("\\bia\\b"), " ")
        }

        themeDict.forEach { (themeLabel, keywords) ->
            if (themeLabel != "inteligencia artificial") {
                for (kw in keywords) {
                    if (residualText.contains(kw)) {
                        if (!requestedThemes.contains(themeLabel)) {
                            requestedThemes.add(themeLabel)
                            chips.add("Tema: $themeLabel")
                        }
                        residualText = residualText.replace(kw, " ")
                        break
                    }
                }
            }
        }

        // e) Duración
        var maxDuration: Int? = null
        var minDuration: Int? = null
        var shortPreferred = false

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

        val minDigitsMatch = Regex("(?:menos de|maximo|hasta|de menos de)\\s*(\\d{2,3})\\s*(?:min|minutos)").find(residualText)
        if (minDigitsMatch != null) {
            val mins = minDigitsMatch.groupValues[1].toIntOrNull()
            if (mins != null) {
                maxDuration = mins - 1
                chips.add("Duración < $mins min")
                residualText = residualText.replace(minDigitsMatch.value, " ")
            }
        }

        val hoursMatch = Regex("(?:menos de|maximo|hasta)\\s*(\\d(?:\\.\\d)?)\\s*h(?:oras?)?").find(residualText)
        if (hoursMatch != null) {
            val h = hoursMatch.groupValues[1].toDoubleOrNull()
            if (h != null) {
                maxDuration = (h * 60).roundToInt() - 1
                chips.add("Duración < ${h} h")
                residualText = residualText.replace(hoursMatch.value, " ")
            }
        }

        if (Regex("\\b(corta|corto|cortas|breves|miniserie)\\b").containsMatchIn(residualText)) {
            shortPreferred = true
            chips.add("Formato corto")
            residualText = residualText.replace(Regex("\\b(corta|corto|cortas|breves|miniserie)\\b"), " ")
        }

        if (Regex("\\b(larga|largo|epica)\\b").containsMatchIn(residualText)) {
            minDuration = 130
            chips.add("Larga / Épica")
            residualText = residualText.replace(Regex("\\b(larga|largo|epica)\\b"), " ")
        }

        // f) Nota mínima
        var minRating: Double? = null
        val ratingMatch = Regex("(?:nota|puntuacion|imdb|valoracion|calificacion)?\\s*(?:de\\s*)?(?:al menos|minimo|minima|mayor que|mayor de|mayor a|mas de|superior a|>=)\\s*(\\d(?:[.,]\\d)?)").find(residualText)
        if (ratingMatch != null) {
            val rVal = ratingMatch.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (rVal != null && rVal in 1.0..10.0) {
                minRating = rVal
                chips.add("Nota IMDb ≥ $rVal")
                residualText = residualText.replace(ratingMatch.value, " ")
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

        // g) Año / época
        var minYear: Int? = null
        var maxYear: Int? = null
        val betweenYearsMatch = Regex("entre (19\\d\\d|20\\d\\d) y (19\\d\\d|20\\d\\d)").find(residualText)
        if (betweenYearsMatch != null) {
            minYear = betweenYearsMatch.groupValues[1].toIntOrNull()
            maxYear = betweenYearsMatch.groupValues[2].toIntOrNull()
            chips.add("Entre $minYear y $maxYear")
            residualText = residualText.replace(betweenYearsMatch.value, " ")
        }

        if (residualText.contains("anos 80")) {
            minYear = 1980; maxYear = 1989
            chips.add("Años 80")
            residualText = residualText.replace("anos 80", " ")
        } else if (residualText.contains("anos 90")) {
            minYear = 1990; maxYear = 1999
            chips.add("Años 90")
            residualText = residualText.replace("anos 90", " ")
        } else if (residualText.contains("anos 2000")) {
            minYear = 2000; maxYear = 2009
            chips.add("Años 2000")
            residualText = residualText.replace("anos 2000", " ")
        } else if (residualText.contains("reciente") || residualText.contains("actual")) {
            minYear = 2020
            chips.add("Reciente (≥ 2020)")
            residualText = residualText.replace("reciente", " ").replace("actual", " ")
        } else if (residualText.contains("clasica") || residualText.contains("antigua")) {
            maxYear = 2000
            chips.add("Clásica (≤ 2000)")
            residualText = residualText.replace("clasica", " ").replace("antigua", " ")
        }

        // h) Plataforma en España
        var targetPlatform: String? = null
        var freeOnly = false
        when {
            residualText.contains("netflix") -> { targetPlatform = "Netflix"; residualText = residualText.replace("netflix", " ") }
            residualText.contains("prime") || residualText.contains("amazon") -> { targetPlatform = "Prime Video"; residualText = residualText.replace("prime", " ").replace("amazon", " ") }
            residualText.contains("hbo") || residualText.contains("max") -> { targetPlatform = "HBO Max"; residualText = residualText.replace("hbo", " ").replace("max", " ") }
            residualText.contains("disney") -> { targetPlatform = "Disney+"; residualText = residualText.replace("disney", " ") }
            residualText.contains("movistar") -> { targetPlatform = "Movistar Plus+"; residualText = residualText.replace("movistar", " ") }
            residualText.contains("apple") -> { targetPlatform = "Apple TV+"; residualText = residualText.replace("apple", " ") }
            residualText.contains("filmin") -> { targetPlatform = "Filmin"; residualText = residualText.replace("filmin", " ") }
            residualText.contains("skyshowtime") || residualText.contains("sky") -> { targetPlatform = "SkyShowtime"; residualText = residualText.replace("skyshowtime", " ").replace("sky", " ") }
            residualText.contains("rtve") -> { targetPlatform = "RTVE Play"; residualText = residualText.replace("rtve", " ") }
        }

        if (residualText.contains("gratis") || residualText.contains("gratuita")) {
            freeOnly = true
            chips.add("Acceso gratis")
            residualText = residualText.replace("gratis", " ").replace("gratuita", " ")
        } else if (targetPlatform != null) {
            chips.add("Plataforma: $targetPlatform")
        }

        // i) Palabras clave residuales (residualKeywords)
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
            requestedGenres = requestedGenres,
            requestedThemes = requestedThemes,
            maxDuration = maxDuration,
            minDuration = minDuration,
            shortPreferred = shortPreferred,
            minRating = minRating,
            minYear = minYear,
            maxYear = maxYear,
            targetPlatform = targetPlatform,
            freeOnly = freeOnly,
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

        // Combina myList + referenceCatalog deduplicando por (tituloNormalizado, año, tipo) y dando prioridad a la versión guardada en myList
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
            if (constraints.minDuration != null && item.durationMinutes != null && item.durationMinutes < constraints.minDuration) {
                failureCounts["Duración mínima (≥ ${constraints.minDuration} min)"] = (failureCounts["Duración mínima (≥ ${constraints.minDuration} min)"] ?: 0) + 1
                continue
            }
            if (constraints.shortPreferred) {
                val isShortMovie = item.type == MediaType.MOVIE && (item.durationMinutes ?: 120) <= 105
                val isShortSeries = item.type == MediaType.SERIES && ((item.durationMinutes ?: 60) <= 50 || item.themeTags.contains("miniserie") || item.themeTags.contains("corta") || item.genres.contains("Miniserie"))
                if (!isShortMovie && !isShortSeries) {
                    failureCounts["Formato corto"] = (failureCounts["Formato corto"] ?: 0) + 1
                    continue
                }
            }

            // 6. Plataforma en España
            if (constraints.targetPlatform != null && !item.hasPlatform(constraints.targetPlatform)) {
                failureCounts["Plataforma en España (${constraints.targetPlatform})"] = (failureCounts["Plataforma en España (${constraints.targetPlatform})"] ?: 0) + 1
                continue
            }
            if (constraints.freeOnly && !item.hasFreePlatform) {
                failureCounts["Plataforma gratuita"] = (failureCounts["Plataforma gratuita"] ?: 0) + 1
                continue
            }

            // 7. Géneros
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

            // 8. Temas
            var matchedThemeCount = 0
            if (constraints.requestedThemes.isNotEmpty()) {
                val allThemesMatched = constraints.requestedThemes.all { theme ->
                    val themeMatched = when (theme) {
                        "inteligencia artificial" -> Regex("\\bia\\b").containsMatchIn(haystack) || haystack.contains("robot") || haystack.contains("inteligencia artificial")
                        else -> haystack.contains(normalizeString(theme))
                    }
                    if (themeMatched) matchedThemeCount++
                    themeMatched
                }
                if (!allThemesMatched) {
                    failureCounts["Temáticas (${constraints.requestedThemes.joinToString()})"] = (failureCounts["Temáticas (${constraints.requestedThemes.joinToString()})"] ?: 0) + 1
                    continue
                }
            }

            // 9. Palabras clave residuales
            var matchedKeywordCount = 0
            if (constraints.residualKeywords.isNotEmpty()) {
                val matchesKeyword = constraints.residualKeywords.any { kw ->
                    val normKw = normalizeString(kw)
                    val kwMatched = haystack.contains(normKw) || (normKw.length >= 5 && haystack.contains(normKw.substring(0, normKw.length - 1)))
                    if (kwMatched) matchedKeywordCount++
                    kwMatched
                }
                if (!matchesKeyword) {
                    failureCounts["Palabras clave coincidente"] = (failureCounts["Palabras clave coincidente"] ?: 0) + 1
                    continue
                }
            }

            // Puntuación de relevancia
            val score = matchedGenreCount * 3.0 + matchedThemeCount * 4.0 + matchedKeywordCount * 3.0 + (item.imdbRating ?: 6.0) * 0.5
            val reason = buildReasonText(item, constraints)

            matches.add(
                RecommendationItem(
                    mediaItem = item,
                    reason = reason,
                    isFromUserList = isFromList,
                    relevanceScore = score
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

        val fallbackOnlineQuery = if (sortedMatches.isEmpty() && constraints.targetPlatform == null && !constraints.freeOnly && (constraints.residualKeywords.isNotEmpty() || constraints.requestedThemes.isNotEmpty())) {
            rawPrompt
        } else null

        return RecommendationOutcome(
            prompt = rawPrompt,
            constraints = constraints,
            matches = sortedMatches,
            totalEvaluated = totalEvaluated,
            discardedCount = discarded,
            failureCounts = failureCounts,
            failureSummary = failureSummary,
            fallbackOnlineQuery = fallbackOnlineQuery
        )
    }

    private fun buildReasonText(item: MediaItem, constraints: ParsedConstraints): String {
        val details = mutableListOf<String>()
        if (constraints.requestedGenres.isNotEmpty()) {
            val matched = item.genres.filter { g -> constraints.requestedGenres.any { normalizeString(it) == normalizeString(g) } }
            if (matched.isNotEmpty()) details.add("Género: ${matched.joinToString(", ")}")
        }
        if (item.imdbRating != null) {
            details.add("Nota IMDb ${item.imdbRating}")
        }
        if (constraints.targetPlatform != null && item.hasPlatform(constraints.targetPlatform)) {
            details.add("Disponible en ${constraints.targetPlatform}")
        } else if (item.platforms.isNotEmpty()) {
            details.add("Plataformas: ${item.platformsSummary}")
        }

        val summary = if (details.isNotEmpty()) details.joinToString(" · ") else "Cumple todos los criterios de la búsqueda"
        return "Coincide con tu petición: $summary."
    }
}
