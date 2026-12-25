package es.jpe.seriesly.domain.recommendation

import es.jpe.seriesly.data.local.ReferenceBank
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PlatformDef(
    val name: String,
    val packages: List<String>,
    val pattern: Regex
)

data class GenreDef(
    val pattern: Regex,
    val cinemetaGenre: String?,
    val justWatchCode: String?,
    val labelEs: String
)

data class ParsedConstraints(
    val exclusions: List<String> = emptyList(),
    val targetType: MediaType? = null,
    val requestedGenres: List<String> = emptyList(),
    val cinemetaGenres: List<String> = emptyList(),
    val justWatchGenres: List<String> = emptyList(),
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
    val targetPlatformPackages: List<String> = emptyList(),
    val targetPlatformJustWatchCode: String? = null,
    val excludedPlatforms: List<String> = emptyList(),
    val freeOnly: Boolean = false,
    val isThematic: Boolean = false,
    val hardConstraintsCount: Int = 0,
    val poolUseful: Boolean = false,
    val poolOnlyCandidate: Boolean = false,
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
        "cine", "una", "uno", "unas", "unos", "algo", "quiero", "quieres", "busco", "buscar", "recomienda", "recomiendame",
        "apetece", "ver", "vea", "para", "con", "sin", "que", "este", "esta", "esten", "estar", "sea", "sean", "tenga", "tengan",
        "dure", "dura", "duracion", "menos", "mas", "hora", "horas", "minuto", "minutos", "nota", "notas", "imdb",
        "puntuacion", "valoracion", "anos", "ano", "decada", "los", "las", "del", "por", "como", "pero", "buena", "bueno",
        "buen", "alta", "alto", "plataforma", "netflix", "hbo", "max", "prime", "video", "amazon", "disney", "movistar",
        "filmin", "apple", "skyshowtime", "atresplayer", "rtve", "pelicula", "peliculas", "peli", "pelis", "serie",
        "series", "film", "films", "titulo", "titulos", "corta", "corto", "larga", "largo", "media", "entre", "desde",
        "hasta", "antes", "despues", "minimo", "minima", "encima", "superior", "igual", "cuando", "donde", "porque", "muy",
        "bien", "otra", "otro", "otras", "otros", "esto", "eso", "esa", "ese", "esas", "esos", "tambien", "solo", "solamente",
        "nada", "ningun", "ninguna", "sobre", "dos", "tres", "cuatro", "noventa", "ochenta", "setenta", "sesenta",
        "comedia", "romantica", "romantico", "romance", "amor", "terror", "miedo", "horror", "thriller", "suspense",
        "suspenso", "accion", "drama", "dramatica", "crimen", "policiaca", "policial", "animacion", "animada",
        "animado", "dibujos", "documental", "fantasia", "aventura", "aventuras", "familiar", "historica",
        "historico", "epoca", "belica", "guerra", "western", "oeste", "vaqueros", "deportiva", "deportes",
        "biografica", "biopic", "misterio", "musical", "europea", "europeo", "ciencia", "ficcion",
        "humanidad", "mundo", "gente", "personas", "persona", "vida", "adulto", "adultos"
    )

    val PLATFORM_DEFS: List<PlatformDef> = listOf(
        PlatformDef("Netflix", listOf("nfx", "nfa"), Regex("""\bnetflix\b""")),
        PlatformDef("HBO Max", listOf("mxx"), Regex("""\b(hbo|max)\b""")),
        PlatformDef("Prime Video", listOf("prv", "pva"), Regex("""\b(prime video|amazon prime|amazon)\b""")),
        PlatformDef("Disney+", listOf("dnp"), Regex("""\bdisney\b""")),
        PlatformDef("Movistar Plus+", listOf("mp9", "mvs"), Regex("""\bmovistar\b""")),
        PlatformDef("Filmin", listOf("fil", "fip"), Regex("""\bfilmin\b""")),
        PlatformDef("Apple TV+", listOf("atp"), Regex("""\bapple tv\b""")),
        PlatformDef("SkyShowtime", listOf("sst"), Regex("""\bsky ?showtime\b""")),
        PlatformDef("Atresplayer", listOf("atr"), Regex("""\batres ?player\b""")),
        PlatformDef("RTVE Play", listOf("rtv"), Regex("""\brtve\b"""))
    )

    val GENRE_DEFS: List<GenreDef> = listOf(
        GenreDef(Regex("""\b(ciencia ficcion|sci-?fi|scifi)\b"""), "Sci-Fi", "scf", "ciencia ficción"),
        GenreDef(Regex("""\b(comedia|comica|comico)\b"""), "Comedy", "cmy", "comedia"),
        GenreDef(Regex("""\b(romantica|romantico|romance|de amor)\b"""), "Romance", "rma", "romántica"),
        GenreDef(Regex("""\b(terror|de miedo|horror)\b"""), "Horror", "hrr", "terror"),
        GenreDef(Regex("""\b(thriller|suspense|suspenso)\b"""), "Thriller", "trl", "thriller"),
        GenreDef(Regex("""\b(accion)\b"""), "Action", "act", "acción"),
        GenreDef(Regex("""\b(drama|dramatica|dramatico)\b"""), "Drama", "drm", "drama"),
        GenreDef(Regex("""\b(crimen|policiaca|policial)\b"""), "Crime", "crm", "crimen"),
        GenreDef(Regex("""\b(animacion|animada|animado|dibujos animados)\b"""), "Animation", "ani", "animación"),
        GenreDef(Regex("""\b(documental)\b"""), "Documentary", "doc", "documental"),
        GenreDef(Regex("""\b(fantasia)\b"""), "Fantasy", "fnt", "fantasía"),
        GenreDef(Regex("""\b(aventuras?)\b"""), "Adventure", null, "aventura"),
        GenreDef(Regex("""\b(familiar|para toda la familia)\b"""), "Family", "fml", "familiar"),
        GenreDef(Regex("""\b(historica|historico|de epoca)\b"""), "History", "hst", "histórica"),
        GenreDef(Regex("""\b(belica|de guerra)\b"""), "War", "war", "bélica"),
        GenreDef(Regex("""\b(western|del oeste|vaqueros)\b"""), "Western", "wsn", "western"),
        GenreDef(Regex("""\b(deportiva|de deportes)\b"""), "Sport", "spt", "deportiva"),
        GenreDef(Regex("""\b(biografica|biopic)\b"""), "Biography", null, "biográfica"),
        GenreDef(Regex("""\b(misterio)\b"""), "Mystery", null, "misterio"),
        GenreDef(Regex("""\b(musical)\b"""), null, "msc", "musical"),
        GenreDef(Regex("""\b(cine europeo|europea|europeo)\b"""), null, "eur", "cine europeo")
    )

    val NEGATION_REGEX = Regex("""\b(sin|nada de|no quiero|no me apetece|no me gusta|evitar|evita|que no sea|no sea|excepto|fuera de)\b[^,;]*$""")

    fun normalizeForDetection(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("[\\u0300-\\u036F]"), "")
            .lowercase()

    fun isNegated(normalized: String, matchStart: Int): Boolean {
        val window = normalized.substring(maxOf(0, matchStart - 32), matchStart)
        return NEGATION_REGEX.containsMatchIn(window)
    }

    fun interpretPrompt(rawPrompt: String): ParsedConstraints {
        val norm = normalizeForDetection(rawPrompt)
        if (norm.isBlank()) return ParsedConstraints()

        var residualText = norm
        val exclusions = mutableListOf<String>()
        val chips = mutableListOf<String>()
        val requestedGenres = mutableListOf<String>()
        val cinemetaGenres = mutableListOf<String>()
        val justWatchGenres = mutableListOf<String>()
        val requestedWithoutGenres = mutableListOf<String>()
        val requestedThemes = mutableListOf<String>()

        // Exclusiones explícitas de subgéneros (ej. animación para adultos)
        val adultAnimationRegex = Regex("""\b(animacion para adultos|animacion adulta|animada para adultos|dibujos para adultos|anime adulto|adult animation)\b""")
        if (adultAnimationRegex.containsMatchIn(residualText)) {
            requestedGenres.add("Animation")
            cinemetaGenres.add("Animation")
            justWatchGenres.add("ani")
            requestedWithoutGenres.add("Family")
            requestedThemes.add("animación para adultos")
            chips.add("Animación para adultos 🔞")
            residualText = residualText.replace(adultAnimationRegex, " ")
        }

        // Extracción de obra de referencia (ej. "estilo Dark", "como Primer", "parecidas a The Boys")
        var referenceTitle: String? = null
        val refRegex = Regex("""(?:estilo|parecid[oas]{1,2}\s+a|como|similar a|al estilo de)\s+([a-z0-9\s]{2,30})(?=[,;.?!]|\s+pero\b|\s+que\b|$)""", RegexOption.IGNORE_CASE)
        val refMatch = refRegex.find(norm)
        if (refMatch != null) {
            val rawRef = refMatch.groupValues[1].trim()
            val refVal = rawRef.replace(Regex("""^(the|el|la|los|las|un|una)\s+""", RegexOption.IGNORE_CASE), "").trim()
            if (refVal.isNotBlank() && !SPANISH_STOPWORDS.contains(refVal)) {
                referenceTitle = rawRef
                chips.add("Estilo: $rawRef")
                residualText = residualText.replace(refMatch.value, " ")
            }
        }

        // Reconocimiento de origen español
        var isSpanishRequested = false
        val spanishRegex = Regex("""\b(espanol|espanola|espanoles|espanolas|espana|cine espanol|serie espanola|produccion espanola)\b""")
        if (spanishRegex.containsMatchIn(residualText)) {
            isSpanishRequested = true
            chips.add("Origen: España 🇪🇸")
            residualText = residualText.replace(spanishRegex, " ")
        }

        // 3.1 Plataformas y Negaciones (32 chars)
        var targetPlatform: String? = null
        var targetPlatformPackages: List<String> = emptyList()
        val excludedPlatforms = mutableListOf<String>()

        PLATFORM_DEFS.forEach { pDef ->
            val match = pDef.pattern.find(residualText)
            if (match != null) {
                if (isNegated(residualText, match.range.first)) {
                    excludedPlatforms.add(pDef.name)
                    chips.add("Sin ${pDef.name}")
                } else if (targetPlatform == null) {
                    targetPlatform = pDef.name
                    targetPlatformPackages = pDef.packages
                    chips.add("Plataforma: ${pDef.name}")
                }
                residualText = residualText.replace(match.value, " ")
            }
        }

        // 3.4 Tipo
        var targetType: MediaType? = null
        val mentionsMovie = Regex("""\b(peliculas?|pelis?|films?)\b""").containsMatchIn(residualText)
        val mentionsSeries = Regex("""\bseries?\b""").containsMatchIn(residualText)

        if (mentionsMovie && !mentionsSeries) {
            targetType = MediaType.MOVIE
            chips.add("Tipo: Película")
            residualText = residualText.replace(Regex("""\b(peliculas?|pelis?|films?)\b"""), " ")
        } else if (mentionsSeries && !mentionsMovie) {
            targetType = MediaType.SERIES
            chips.add("Tipo: Serie")
            residualText = residualText.replace(Regex("""\bseries?\b"""), " ")
        }

        // 3.2 Géneros
        GENRE_DEFS.forEach { gDef ->
            val match = gDef.pattern.find(residualText)
            if (match != null) {
                if (isNegated(residualText, match.range.first)) {
                    gDef.cinemetaGenre?.let { requestedWithoutGenres.add(it) }
                    chips.add("Sin ${gDef.labelEs}")
                } else {
                    if (!requestedGenres.contains(gDef.labelEs)) {
                        requestedGenres.add(gDef.labelEs)
                        gDef.cinemetaGenre?.let { cinemetaGenres.add(it) }
                        gDef.justWatchCode?.let { justWatchGenres.add(it) }
                        chips.add("Género: ${gDef.labelEs}")
                    }
                }
                residualText = residualText.replace(match.value, " ")
            }
        }

        // 3.5 Época
        var minYear: Int? = null
        var maxYear: Int? = null

        val decadeMatch = Regex("""(?:anos|los|decada de los|de los)\s*(50|60|70|80|90|2000|2010|2020|cincuenta|sesenta|setenta|ochenta|noventa)\b""").find(residualText)
        if (decadeMatch != null) {
            val decStr = decadeMatch.groupValues[1]
            val yr = when (decStr) {
                "50", "cincuenta" -> 1950
                "60", "sesenta" -> 1960
                "70", "setenta" -> 1970
                "80", "ochenta" -> 1980
                "90", "noventa" -> 1990
                "2000" -> 2000
                "2010" -> 2010
                "2020" -> 2020
                else -> 1990
            }
            minYear = yr
            maxYear = yr + 9
            chips.add("Época: $minYear-$maxYear")
            residualText = residualText.replace(decadeMatch.value, " ")
        }

        val betweenYearsMatch = Regex("""entre (19\d\d|20\d\d) y (19\d\d|20\d\d)""").find(residualText)
        if (betweenYearsMatch != null) {
            minYear = betweenYearsMatch.groupValues[1].toIntOrNull()
            maxYear = betweenYearsMatch.groupValues[2].toIntOrNull()
            chips.add("Entre $minYear y $maxYear")
            residualText = residualText.replace(betweenYearsMatch.value, " ")
        }

        val beforeYearMatch = Regex("""(?:antes de|anterior a|anteriores a)\s*(19\d\d|20\d\d)""").find(residualText)
        if (beforeYearMatch != null) {
            val yVal = beforeYearMatch.groupValues[1].toIntOrNull() ?: 2000
            maxYear = yVal - 1
            chips.add("Antes de $yVal")
            residualText = residualText.replace(beforeYearMatch.value, " ")
        }

        val afterYearMatch = Regex("""(?:despues de|posterior a|posteriores a|desde)\s*(19\d\d|20\d\d)""").find(residualText)
        if (afterYearMatch != null) {
            minYear = afterYearMatch.groupValues[1].toIntOrNull() ?: 2020
            chips.add("Desde $minYear")
            residualText = residualText.replace(afterYearMatch.value, " ")
        }

        // 3.7 Duración máxima
        var maxDuration: Int? = null

        if (residualText.contains("menos de hora y media")) {
            maxDuration = 89
            chips.add("Duración < 1.5 h")
            residualText = residualText.replace("menos de hora y media", " ")
        } else if (residualText.contains("hora y media como maximo") || residualText.contains("maximo hora y media")) {
            maxDuration = 90
            chips.add("Duración ≤ 90 min")
            residualText = residualText.replace("hora y media como maximo", " ").replace("maximo hora y media", " ")
        } else {
            val lessHoursMatch = Regex("""menos de\s*(\d+|una|un|dos|tres|cuatro)\s*horas?""").find(residualText)
            if (lessHoursMatch != null) {
                val hStr = lessHoursMatch.groupValues[1]
                val hVal = when (hStr) {
                    "una", "un" -> 1
                    "dos" -> 2
                    "tres" -> 3
                    "cuatro" -> 4
                    else -> hStr.toIntOrNull() ?: 2
                }
                val mins = hVal * 60 - 1
                if (mins in 20..600) {
                    maxDuration = mins
                    chips.add("Duración < $hVal h")
                    residualText = residualText.replace(lessHoursMatch.value, " ")
                }
            } else {
                val maxHoursMatch = Regex("""(?:maximo|maxima|no mas de|hasta|que no pase de|no supere las?|como mucho)\s*(\d+|una|un|dos|tres|cuatro)\s*horas?""").find(residualText)
                if (maxHoursMatch != null) {
                    val hStr = maxHoursMatch.groupValues[1]
                    val hVal = when (hStr) {
                        "una", "un" -> 1
                        "dos" -> 2
                        "tres" -> 3
                        "cuatro" -> 4
                        else -> hStr.toIntOrNull() ?: 2
                    }
                    val mins = hVal * 60
                    if (mins in 20..600) {
                        maxDuration = mins
                        chips.add("Duración ≤ $hVal h")
                        residualText = residualText.replace(maxHoursMatch.value, " ")
                    }
                }
            }
        }

        if (maxDuration == null) {
            val lessMinsMatch = Regex("""menos de\s*(\d{2,3})\s*(?:minutos|min)""").find(residualText)
            if (lessMinsMatch != null) {
                val mins = lessMinsMatch.groupValues[1].toIntOrNull()
                if (mins != null && mins in 20..600) {
                    maxDuration = mins - 1
                    chips.add("Duración < $mins min")
                    residualText = residualText.replace(lessMinsMatch.value, " ")
                }
            } else {
                val maxMinsMatch = Regex("""(?:maximo|maxima|no mas de|hasta|que no pase de|como mucho)\s*(\d{2,3})\s*(?:minutos|min)""").find(residualText)
                if (maxMinsMatch != null) {
                    val mins = maxMinsMatch.groupValues[1].toIntOrNull()
                    if (mins != null && mins in 20..600) {
                        maxDuration = mins
                        chips.add("Duración ≤ $mins min")
                        residualText = residualText.replace(maxMinsMatch.value, " ")
                    }
                }
            }
        }

        // 3.6 Nota mínima
        var minRating: Double? = null
        val ratingMatch = Regex("""(?:nota|puntuacion|valoracion)\s*(?:de\s*)?(?:al menos|minimo|minima|mayor que|mayor o igual que|mayor a|mas de|superior a|de al menos)?\s*(\d(?:[.,]\d)?)\s*(?:o mas|o superior|\+)?\b""").find(residualText)
        if (ratingMatch != null) {
            val rVal = ratingMatch.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (rVal != null && rVal in 0.1..10.0) {
                minRating = rVal
                chips.add("Nota IMDb ≥ $rVal")
                residualText = residualText.replace(ratingMatch.value, " ")
            }
        }

        if (minRating == null) {
            val ratingWithDecimalMatch = Regex("""(?:al menos|como minimo|minimo de|>=|≥)\s*(\d[.,]\d)""").find(residualText)
            if (ratingWithDecimalMatch != null) {
                val rVal = ratingWithDecimalMatch.groupValues[1].replace(',', '.').toDoubleOrNull()
                if (rVal != null && rVal in 0.1..10.0) {
                    minRating = rVal
                    chips.add("Nota IMDb ≥ $rVal")
                    residualText = residualText.replace(ratingWithDecimalMatch.value, " ")
                }
            }
        }

        var freeOnly = false
        if (residualText.contains("gratis") || residualText.contains("gratuita")) {
            freeOnly = true
            chips.add("Acceso gratis")
            residualText = residualText.replace("gratis", " ").replace("gratuita", " ")
        }

        // 3.8 Residuo temático y Decisiones de vía
        val hardCount = (if (targetPlatform != null) 1 else 0) +
                (if (maxDuration != null) 1 else 0) +
                (if (minRating != null) 1 else 0) +
                (if (minYear != null || maxYear != null) 1 else 0)

        val residueWords = residualText
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .split(Regex("""\s+"""))
            .map { it.trim() }
            .filter { it.length >= 3 && !it.all { char -> char.isDigit() } && !SPANISH_STOPWORDS.contains(it) }

        val isThematic = residueWords.size > 1 ||
                referenceTitle != null ||
                Regex("""\b(sobre|como|ambientad\w*|trate de|parecid\w* a)\b""").containsMatchIn(norm)

        val poolUseful = hardCount >= 2 ||
                (targetPlatform != null && (requestedGenres.isNotEmpty() || targetType != null)) ||
                (requestedGenres.isNotEmpty() && hardCount >= 1)

        val poolOnlyCandidate = poolUseful && !isThematic && (hardCount >= 2 || targetPlatform != null || requestedGenres.isNotEmpty())

        return ParsedConstraints(
            exclusions = exclusions,
            targetType = targetType,
            requestedGenres = requestedGenres.distinct(),
            cinemetaGenres = cinemetaGenres.distinct(),
            justWatchGenres = justWatchGenres.distinct(),
            requestedWithoutGenres = requestedWithoutGenres.distinct(),
            requestedThemes = requestedThemes.distinct(),
            referenceTitle = referenceTitle,
            isSpanishRequested = isSpanishRequested,
            maxDuration = maxDuration,
            minDuration = null,
            shortPreferred = false,
            minRating = minRating,
            minYear = minYear,
            maxYear = maxYear,
            targetPlatform = targetPlatform,
            targetPlatformPackages = targetPlatformPackages,
            targetPlatformJustWatchCode = targetPlatformPackages.firstOrNull(),
            excludedPlatforms = excludedPlatforms,
            freeOnly = freeOnly,
            isThematic = isThematic,
            hardConstraintsCount = hardCount,
            poolUseful = poolUseful,
            poolOnlyCandidate = poolOnlyCandidate,
            residualKeywords = residueWords.distinct(),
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
            val haystack = normalizeForDetection("${item.title} ${item.genres.joinToString(" ")} ${item.themeTags.joinToString(" ")} ${item.synopsis}")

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

            if (constraints.requestedWithoutGenres.isNotEmpty()) {
                val hasForbiddenGenre = item.genres.any { g ->
                    constraints.requestedWithoutGenres.any { wg -> normalizeForDetection(wg) == normalizeForDetection(g) }
                }
                if (hasForbiddenGenre) {
                    failureCounts["Exclusión de género"] = (failureCounts["Exclusión de género"] ?: 0) + 1
                    continue
                }
            }

            if (constraints.excludedPlatforms.isNotEmpty()) {
                val hasExcludedPlatform = constraints.excludedPlatforms.any { exP -> item.hasPlatform(exP) }
                if (hasExcludedPlatform) {
                    failureCounts["Plataforma excluida"] = (failureCounts["Plataforma excluida"] ?: 0) + 1
                    continue
                }
            }

            if (constraints.targetType != null && item.type != constraints.targetType) {
                failureCounts["Tipo (${constraints.targetType.label})"] = (failureCounts["Tipo (${constraints.targetType.label})"] ?: 0) + 1
                continue
            }

            if (constraints.minRating != null && (item.imdbRating == null || item.imdbRating < constraints.minRating)) {
                failureCounts["Nota mínima (≥ ${constraints.minRating})"] = (failureCounts["Nota mínima (≥ ${constraints.minRating})"] ?: 0) + 1
                continue
            }

            if (constraints.minYear != null && (item.year == null || item.year < constraints.minYear)) {
                failureCounts["Año mínimo (${constraints.minYear})"] = (failureCounts["Año mínimo (${constraints.minYear})"] ?: 0) + 1
                continue
            }
            if (constraints.maxYear != null && (item.year == null || item.year > constraints.maxYear)) {
                failureCounts["Año máximo (${constraints.maxYear})"] = (failureCounts["Año máximo (${constraints.maxYear})"] ?: 0) + 1
                continue
            }

            if (constraints.maxDuration != null && item.durationMinutes != null && item.durationMinutes > constraints.maxDuration) {
                failureCounts["Duración máxima (< ${constraints.maxDuration + 1} min)"] = (failureCounts["Duración máxima (< ${constraints.maxDuration + 1} min)"] ?: 0) + 1
                continue
            }

            if (constraints.targetPlatform != null && !item.hasPlatform(constraints.targetPlatform)) {
                failureCounts["Plataforma en España (${constraints.targetPlatform})"] = (failureCounts["Plataforma en España (${constraints.targetPlatform})"] ?: 0) + 1
                continue
            }

            var matchedGenreCount = 0
            if (constraints.requestedGenres.isNotEmpty()) {
                val matchesGenre = constraints.requestedGenres.any { g ->
                    val normG = normalizeForDetection(g)
                    val genreMatched = item.genres.any { normalizeForDetection(it) == normG }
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
        if (constraints.cinemetaGenres.contains("Animation") && constraints.requestedWithoutGenres.contains("Family")) {
            details.add("Animación para adultos 🔞")
        } else if (constraints.requestedGenres.isNotEmpty()) {
            val matched = item.genres.filter { g -> constraints.requestedGenres.any { normalizeForDetection(it) == normalizeForDetection(g) } }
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
