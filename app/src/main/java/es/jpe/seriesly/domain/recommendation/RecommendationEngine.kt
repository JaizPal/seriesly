package es.jpe.seriesly.domain.recommendation

import es.jpe.seriesly.data.local.ReferenceBank
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.util.normalizeText

data class RecommendationItem(
    val mediaItem: MediaItem,
    val explanation: String,
    val isFromUserList: Boolean
)

data class RecommendationResult(
    val prompt: String,
    val interpretedChips: List<String>,
    val discardedCount: Int,
    val recommendations: List<RecommendationItem>,
    val unfulfillableNote: String? = null,
    val fallbackOnlineQuery: String? = null
)

object RecommendationEngine {

    fun evaluate(prompt: String, userList: List<MediaItem>): RecommendationResult {
        val normPrompt = normalizeText(prompt)
        if (normPrompt.isBlank()) {
            return RecommendationResult(
                prompt = prompt,
                interpretedChips = emptyList(),
                discardedCount = 0,
                recommendations = emptyList(),
                unfulfillableNote = "Introduce una petición en lenguaje natural para recibir recomendaciones personalizadas."
            )
        }

        val chips = mutableListOf<String>()
        val excludedKeywords = mutableListOf<String>()

        // 1. Detección de exclusiones: sin X, nada de X, evita X, que no tenga X
        val exclusionRegex = Regex("(?:sin|nada de|evita|que no tenga|no tenga)\\s+([a-z0-9áéíóúñ\\s]{2,20})", RegexOption.IGNORE_CASE)
        exclusionRegex.findAll(prompt).forEach { match ->
            val extracted = normalizeText(match.groupValues[1]).trim()
            if (extracted.isNotBlank()) {
                val cleanKw = when {
                    extracted.contains("zombi") -> "zombi"
                    extracted.contains("terror") -> "terror"
                    extracted.contains("sangre") -> "sangre"
                    extracted.contains("violencia") -> "violencia"
                    else -> extracted.split(" ").firstOrNull() ?: extracted
                }
                excludedKeywords.add(cleanKw)
                chips.add("Excluye: ${match.groupValues[1].trim()}")
            }
        }

        // 2. Tipo
        var targetType: MediaType? = null
        when {
            normPrompt.contains("pelicula") || normPrompt.contains("peli") || normPrompt.contains("film") || normPrompt.contains("largometraje") -> {
                targetType = MediaType.MOVIE
                chips.add("Tipo: Película")
            }
            normPrompt.contains("serie") || normPrompt.contains("miniserie") || normPrompt.contains("show") -> {
                targetType = MediaType.SERIES
                chips.add("Tipo: Serie")
            }
        }

        // 3. Duración
        var maxDuration: Int? = null
        var minDuration: Int? = null
        when {
            normPrompt.contains("menos de dos horas") || normPrompt.contains("menos de 2 horas") || normPrompt.contains("menos de 120 min") -> {
                maxDuration = 119
                chips.add("Duración: < 2 horas")
            }
            normPrompt.contains("menos de hora y media") || normPrompt.contains("menos de 1,5 horas") || normPrompt.contains("menos de 90 min") -> {
                maxDuration = 89
                chips.add("Duración: < 1 h 30 min")
            }
            normPrompt.contains("menos de una hora") || normPrompt.contains("menos de 1 hora") || normPrompt.contains("menos de 60 min") -> {
                maxDuration = 59
                chips.add("Duración: < 1 hora")
            }
            normPrompt.contains("corta") || normPrompt.contains("cortas") -> {
                maxDuration = 60
                chips.add("Formato: Corta / Miniserie")
            }
            normPrompt.contains("larga") || normPrompt.contains("epica") -> {
                minDuration = 125
                chips.add("Formato: Largo / Épico")
            }
        }

        // Extraer "menos de X min"
        val minMatch = Regex("menos de (\\d+) min").find(normPrompt)
        if (minMatch != null) {
            val mins = minMatch.groupValues[1].toIntOrNull()
            if (mins != null) {
                maxDuration = mins - 1
                chips.add("Duración: < $mins min")
            }
        }

        // 4. Nota mínima
        var minRating: Double? = null
        val ratingMatch = Regex("(?:nota|minimo|al menos|puntuacion|valoracion)\\s*(?:de)?\\s*(\\d+[.,]?\\d*)").find(normPrompt)
        if (ratingMatch != null) {
            val rVal = ratingMatch.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (rVal != null && rVal in 1.0..10.0) {
                minRating = rVal
                chips.add("Nota IMDb ≥ $rVal")
            }
        } else if (normPrompt.contains("muy buena") || normPrompt.contains("excelente") || normPrompt.contains("obra maestra")) {
            minRating = 8.0
            chips.add("Nota IMDb ≥ 8,0")
        } else if (normPrompt.contains("buena nota") || normPrompt.contains("bien valorada")) {
            minRating = 7.5
            chips.add("Nota IMDb ≥ 7,5")
        }

        // 5. Plataformas en España
        var targetPlatform: String? = null
        var targetFree = false
        when {
            normPrompt.contains("netflix") -> targetPlatform = "Netflix"
            normPrompt.contains("prime") || normPrompt.contains("amazon") -> targetPlatform = "Prime Video"
            normPrompt.contains("hbo") || normPrompt.contains("max") -> targetPlatform = "HBO Max"
            normPrompt.contains("disney") -> targetPlatform = "Disney+"
            normPrompt.contains("movistar") -> targetPlatform = "Movistar Plus+"
            normPrompt.contains("apple") -> targetPlatform = "Apple TV+"
            normPrompt.contains("filmin") -> targetPlatform = "Filmin"
            normPrompt.contains("skyshowtime") || normPrompt.contains("sky") -> targetPlatform = "SkyShowtime"
            normPrompt.contains("rtve") || normPrompt.contains("rtve play") -> targetPlatform = "RTVE Play"
            normPrompt.contains("gratis") || normPrompt.contains("gratuita") -> targetFree = true
        }

        if (targetPlatform != null) {
            chips.add("Plataforma: $targetPlatform")
        }
        if (targetFree) {
            chips.add("Acceso: Gratis")
        }

        // 6. Temas y conceptos clave
        val detectedThemes = mutableListOf<String>()
        val themeMap = mapOf(
            "viajes en el tiempo" to listOf("viajes en el tiempo", "tiempo", "bucle", "delorean", "paradoja"),
            "riesgos catastróficos" to listOf("riesgos catastroficos", "catastrofe", "colapso", "ameneza global", "radiacion", "fukushima", "chernobyl"),
            "espacio" to listOf("espacio", "astronauta", "marte", "orbita", "sistema solar", "alienigenas", "agujero de gusano"),
            "inteligencia artificial" to listOf("inteligencia artificial", "ia", "robot", "androide", "sistema operativo"),
            "pandemia" to listOf("pandemia", "virus", "epidemia", "hongo", "infectados"),
            "supervivencia" to listOf("supervivencia", "postapocalipsis", "yermo", "refugio", "andes"),
            "espionaje" to listOf("espionaje", "mi5", "agentes", "secreto", "investigacion"),
            "memoria" to listOf("memoria", "amnesia", "recuerdos", "alzheimer"),
            "cine o serie española" to listOf("espanola", "madrid", "galicia", "espana"),
            "zombis" to listOf("zombi", "zombis", "caminantes"),
            "distopía" to listOf("distopia", "futuro", "silo", "pantalla negra"),
            "familia" to listOf("familia", "hijos", "padre", "hermanas")
        )

        themeMap.forEach { (label, keywords) ->
            if (keywords.any { kw ->
                    if (kw == "ia") Regex("\\bia\\b").containsMatchIn(normPrompt)
                    else normPrompt.contains(kw)
                }) {
                detectedThemes.add(label)
                chips.add("Tema: $label")
            }
        }

        // Fusionar Mi lista + Banco de referencia sin duplicados por titulo
        val combinedCandidates = mutableListOf<Pair<MediaItem, Boolean>>()
        val seenTitles = mutableSetOf<String>()

        userList.forEach { item ->
            val key = item.dedupKey
            if (seenTitles.add(key)) {
                combinedCandidates.add(item to true)
            }
        }

        ReferenceBank.ITEMS.forEach { item ->
            val key = item.dedupKey
            if (seenTitles.add(key)) {
                combinedCandidates.add(item to false)
            }
        }

        var discarded = 0
        val matches = mutableListOf<Pair<MediaItem, Boolean>>()

        for ((item, isFromList) in combinedCandidates) {
            // Exclusiones
            if (excludedKeywords.isNotEmpty()) {
                val itemText = normalizeText("${item.title} ${item.synopsis} ${item.genres.joinToString(" ")} ${item.themeTags.joinToString(" ")}")
                if (excludedKeywords.any { kw -> itemText.contains(kw) }) {
                    discarded++
                    continue
                }
            }

            // Tipo
            if (targetType != null && item.type != targetType) {
                discarded++
                continue
            }

            // Duración
            if (maxDuration != null && item.durationMinutes != null && item.durationMinutes > maxDuration) {
                discarded++
                continue
            }
            if (minDuration != null && item.durationMinutes != null && item.durationMinutes < minDuration) {
                discarded++
                continue
            }

            // Nota
            if (minRating != null && (item.imdbRating == null || item.imdbRating < minRating)) {
                discarded++
                continue
            }

            // Plataforma
            if (targetPlatform != null && !item.hasPlatform(targetPlatform)) {
                discarded++
                continue
            }
            if (targetFree && !item.hasFreePlatform) {
                discarded++
                continue
            }

            // Tema/palabras clave residuales
            if (detectedThemes.isNotEmpty()) {
                val itemText = normalizeText("${item.title} ${item.synopsis} ${item.genres.joinToString(" ")} ${item.themeTags.joinToString(" ")}")
                val matchesAnyTheme = detectedThemes.any { themeLabel ->
                    themeMap[themeLabel]?.any { kw -> itemText.contains(kw) } == true
                }
                if (!matchesAnyTheme) {
                    discarded++
                    continue
                }
            }

            matches.add(item to isFromList)
        }

        if (matches.isEmpty()) {
            val note = if (targetPlatform != null) {
                "No hemos encontrado títulos en $targetPlatform que cumplan estrictamente todas las restricciones. Prueba a quitar la restricción de plataforma o ajustar la duración/nota."
            } else {
                "Ningún título de tu lista ni del banco local cumple todas las restricciones indicadas."
            }

            return RecommendationResult(
                prompt = prompt,
                interpretedChips = chips,
                discardedCount = discarded,
                recommendations = emptyList(),
                unfulfillableNote = note,
                fallbackOnlineQuery = prompt
            )
        }

        // Generar explicaciones sin spoilers
        val recommendations = matches.take(6).map { (item, isFromList) ->
            val explanation = buildExplanation(item, chips, targetPlatform)
            RecommendationItem(
                mediaItem = item,
                explanation = explanation,
                isFromUserList = isFromList
            )
        }

        return RecommendationResult(
            prompt = prompt,
            interpretedChips = chips,
            discardedCount = discarded,
            recommendations = recommendations
        )
    }

    private fun buildExplanation(
        item: MediaItem,
        chips: List<String>,
        targetPlatform: String?
    ): String {
        val parts = mutableListOf<String>()
        if (item.imdbRating != null) {
            parts.add("Nota de ${item.imdbRating} en IMDb")
        }
        if (item.durationMinutes != null) {
            parts.add("${item.durationMinutes} min de duración")
        }
        if (targetPlatform != null && item.hasPlatform(targetPlatform)) {
            parts.add("Disponible en $targetPlatform")
        } else if (item.platforms.isNotEmpty()) {
            parts.add("Disponible en ${item.platformsSummary}")
        }
        if (item.genres.isNotEmpty()) {
            parts.add("Género ${item.genres.first()}")
        }

        val base = if (parts.isNotEmpty()) parts.joinToString(" · ") else "Cumple los criterios solicitados"
        return "Encaja perfectamente: $base."
    }
}
