package es.jpe.seriesly.domain.recommendation

import es.jpe.seriesly.data.remote.CinemetaClient
import es.jpe.seriesly.data.remote.CinemetaMetaItem
import es.jpe.seriesly.data.remote.JustWatchClient
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.util.normalizeText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.min

object CinemetaJustWatchEngine {

    private val cinemetaClient = CinemetaClient()
    private val justWatchClient = JustWatchClient()

    private val SPANISH_HIT_TITLES = listOf(
        "El Ministerio del Tiempo", "La casa de papel", "Patria", "Entrevias",
        "Antidisturbios", "30 monedas", "Elite", "As bestas", "La sociedad de la nieve",
        "Arde Madrid", "Veneno", "Hierro", "Crematorio", "Furia"
    )

    suspend fun executeSearch(
        rawPrompt: String,
        userList: List<MediaItem>,
        page: Int = 1
    ): RecommendationOutcome = coroutineScope {
        val constraints = RecommendationEngine.interpretPrompt(rawPrompt)

        val verifiedPoolItems = mutableListOf<RecommendationItem>()
        val thematicItems = mutableListOf<RecommendationItem>()
        var discardedCount = 0
        val failureCounts = mutableMapOf<String, Int>()

        // PASO 2. DECIDIR VÍAS
        val isVerifiedPoolUseful = constraints.hardConstraintsCount >= 1 ||
                constraints.isSpanishRequested ||
                constraints.requestedGenres.isNotEmpty() ||
                constraints.targetPlatform != null ||
                constraints.targetType != null ||
                constraints.maxDuration != null ||
                constraints.minRating != null

        val useVerifiedPoolOnly = isVerifiedPoolUseful && !constraints.isThematic

        val offset = (page - 1) * 20

        // PASO 3. CONJUNTO VERIFICADO JUSTWATCH -> CINEMETA
        if (isVerifiedPoolUseful) {
            val genrePair = RecommendationEngine.JUSTWATCH_GENRE_CODES.values.firstOrNull { pair ->
                constraints.requestedGenres.any { normalizeText(it) == normalizeText(pair.first) }
            }
            val genreJwCode = genrePair?.second

            val poolOffers = justWatchClient.getPopularTitlesPool(
                type = constraints.targetType,
                requiredPackageShortName = constraints.targetPlatformJustWatchCode,
                genreCode = genreJwCode,
                minYear = constraints.minYear,
                maxYear = constraints.maxYear,
                minImdbScore = constraints.minRating,
                maxRuntimeMinutes = constraints.maxDuration,
                first = 25,
                offset = offset
            )

            // Verificar cada uno en Cinemeta con concurrencia máxima 10
            val semaphore = Semaphore(10)
            val poolDeferred = poolOffers.map { jwItem ->
                async {
                    semaphore.withPermit {
                        val type = constraints.targetType ?: MediaType.MOVIE
                        val meta = cinemetaClient.getMetaDetails(type, jwItem.imdbId!!)
                        if (meta != null) {
                            jwItem to meta
                        } else null
                    }
                }
            }

            val fetchedPool = poolDeferred.awaitAll().filterNotNull()

            // Filtrar con datos reales de Cinemeta
            for ((jwItem, meta) in fetchedPool) {
                if (constraints.minYear != null && (meta.year == null || meta.year < constraints.minYear)) {
                    discardedCount++
                    continue
                }
                if (constraints.maxYear != null && (meta.year == null || meta.year > constraints.maxYear)) {
                    discardedCount++
                    continue
                }
                if (constraints.minRating != null && (meta.imdbRating == null || meta.imdbRating < constraints.minRating)) {
                    discardedCount++
                    continue
                }
                if (constraints.maxDuration != null) {
                    if (meta.runtimeMinutes == null || meta.runtimeMinutes > constraints.maxDuration) {
                        discardedCount++
                        continue
                    }
                }

                // Filtrar por origen español si se requirió
                if (constraints.isSpanishRequested) {
                    val haystack = normalizeText("${meta.name} ${meta.genres.joinToString(" ")} ${meta.description}")
                    val isSpanishShow = jwItem.titleEs.contains("Ministerio") ||
                            jwItem.titleEs.contains("Casa de Papel") ||
                            jwItem.titleEs.contains("Entrevias") ||
                            jwItem.titleEs.contains("Patria") ||
                            jwItem.titleEs.contains("Elite") ||
                            jwItem.titleEs.contains("Antidisturbios") ||
                            jwItem.titleEs.contains("30 monedas") ||
                            jwItem.titleEs.contains("Sociedad de la Nieve") ||
                            jwItem.titleEs.contains("As Bestas") ||
                            haystack.contains("espanol") || haystack.contains("espanola") || haystack.contains("espana") || haystack.contains("madrid") || haystack.contains("galicia")

                    if (!isSpanishShow) {
                        discardedCount++
                        continue
                    }
                }

                // Exigir géneros requeridos
                if (constraints.requestedGenres.isNotEmpty()) {
                    val hasAnyGenre = constraints.requestedGenres.any { reqG ->
                        meta.genres.any { normalizeText(it) == normalizeText(reqG) }
                    }
                    if (!hasAnyGenre) {
                        discardedCount++
                        continue
                    }
                }

                val existingUserItem = userList.firstOrNull { it.imdbId == meta.imdbId || it.titleKey == normalizeText(meta.name) }
                val titleShow = jwItem.titleEs.ifBlank { meta.name }
                val offersCombined = jwItem.offers.ifEmpty { existingUserItem?.platforms ?: emptyList() }

                val mediaItem = existingUserItem ?: MediaItem(
                    id = 0L,
                    title = titleShow,
                    originalTitle = meta.name,
                    year = jwItem.year ?: meta.year,
                    type = meta.type,
                    status = WatchStatus.PENDIENTE,
                    imdbRating = meta.imdbRating ?: jwItem.imdbScore,
                    genres = meta.genres.ifEmpty { listOf("Cine") },
                    durationMinutes = meta.runtimeMinutes ?: jwItem.runtimeMinutes,
                    synopsis = meta.description,
                    posterUrl = meta.posterUrl,
                    platforms = offersCombined,
                    imdbId = meta.imdbId,
                    isSpanish = constraints.isSpanishRequested
                )

                val reasonText = buildVerifiedReason(mediaItem, constraints)
                val score = (mediaItem.imdbRating ?: 6.0) * 1.0

                verifiedPoolItems.add(
                    RecommendationItem(
                        mediaItem = mediaItem,
                        reason = reasonText,
                        isFromUserList = existingUserItem != null,
                        relevanceScore = score,
                        affinityPercentage = min(99, (78 + score * 1.8).toInt())
                    )
                )
            }
        }

        // PASO 4 Y 5. VÍA TEMÁTICA / BÚSQUEDA POR TÍTULO Y REFERENCIAS
        if (!useVerifiedPoolOnly || verifiedPoolItems.size < 5) {
            val searchQueries = mutableListOf<String>()
            if (!constraints.referenceTitle.isNullOrBlank()) searchQueries.add(constraints.referenceTitle)
            if (constraints.isSpanishRequested) searchQueries.addAll(SPANISH_HIT_TITLES.drop((page - 1) * 3).take(4))
            if (constraints.residualKeywords.isNotEmpty()) searchQueries.add(constraints.residualKeywords.take(3).joinToString(" "))
            if (searchQueries.isEmpty()) searchQueries.add(rawPrompt)

            val candidateMetas = mutableListOf<Pair<CinemetaMetaItem, Double>>()

            for (q in searchQueries) {
                val typesToQuery = if (constraints.targetType != null) listOf(constraints.targetType) else listOf(MediaType.MOVIE, MediaType.SERIES)
                for (t in typesToQuery) {
                    val searchResults = cinemetaClient.searchCatalog(t, q)
                    for (meta in searchResults.take(6)) {
                        val score = scoreIdentity(q, meta, constraints)
                        if (score >= 1.5) {
                            candidateMetas.add(meta to score)
                        }
                    }
                }
            }

            // Descargar ficha completa y verificar
            val semaphore = Semaphore(8)
            val candidateDeferred = candidateMetas.distinctBy { it.first.imdbId }.map { (meta, identityScore) ->
                async {
                    semaphore.withPermit {
                        val fullMeta = cinemetaClient.getMetaDetails(meta.type, meta.imdbId)
                        if (fullMeta != null) {
                            if (constraints.minYear != null && fullMeta.year != null && fullMeta.year < constraints.minYear - 2) return@withPermit null
                            if (constraints.maxYear != null && fullMeta.year != null && fullMeta.year > constraints.maxYear + 2) return@withPermit null

                            val offers = justWatchClient.getOffersForImdbId(fullMeta.name, fullMeta.imdbId)

                            fullMeta to (identityScore to offers)
                        } else null
                    }
                }
            }

            val verifiedCandidates = candidateDeferred.awaitAll().filterNotNull()

            for ((meta, pair) in verifiedCandidates) {
                val (identityScore, offers) = pair

                if (constraints.minRating != null && (meta.imdbRating == null || meta.imdbRating < constraints.minRating)) {
                    discardedCount++
                    continue
                }
                if (constraints.maxDuration != null && (meta.runtimeMinutes == null || meta.runtimeMinutes > constraints.maxDuration)) {
                    discardedCount++
                    continue
                }

                if (constraints.isSpanishRequested) {
                    val haystack = normalizeText("${meta.name} ${meta.genres.joinToString(" ")} ${meta.description}")
                    val isSpanishShow = SPANISH_HIT_TITLES.any { meta.name.contains(it, ignoreCase = true) } ||
                            haystack.contains("espanol") || haystack.contains("espanola") || haystack.contains("espana") || haystack.contains("madrid") || haystack.contains("galicia")

                    if (!isSpanishShow) {
                        discardedCount++
                        continue
                    }
                }

                if (constraints.requestedGenres.isNotEmpty()) {
                    val hasAnyGenre = constraints.requestedGenres.any { reqG ->
                        meta.genres.any { normalizeText(it) == normalizeText(reqG) }
                    }
                    if (!hasAnyGenre) {
                        discardedCount++
                        continue
                    }
                }

                val existingUserItem = userList.firstOrNull { it.imdbId == meta.imdbId || it.titleKey == normalizeText(meta.name) }

                val mediaItem = existingUserItem ?: MediaItem(
                    id = 0L,
                    title = meta.name,
                    originalTitle = meta.name,
                    year = meta.year,
                    type = meta.type,
                    status = WatchStatus.PENDIENTE,
                    imdbRating = meta.imdbRating,
                    genres = meta.genres.ifEmpty { listOf("Cine") },
                    durationMinutes = meta.runtimeMinutes,
                    synopsis = meta.description,
                    posterUrl = meta.posterUrl,
                    platforms = offers,
                    imdbId = meta.imdbId,
                    isSpanish = constraints.isSpanishRequested
                )

                val reasonText = buildVerifiedReason(mediaItem, constraints)
                val totalScore = identityScore + (mediaItem.imdbRating ?: 6.0) * 0.8

                thematicItems.add(
                    RecommendationItem(
                        mediaItem = mediaItem,
                        reason = reasonText,
                        isFromUserList = existingUserItem != null,
                        relevanceScore = totalScore,
                        affinityPercentage = min(99, (76 + totalScore * 2.0).toInt())
                    )
                )
            }
        }

        // PASO 7. FUSIÓN Y PARCIALES
        val mergedList = LinkedHashMap<String, RecommendationItem>()

        verifiedPoolItems.forEach { item ->
            mergedList[item.mediaItem.imdbId ?: item.mediaItem.dedupKey] = item
        }
        thematicItems.forEach { item ->
            val key = item.mediaItem.imdbId ?: item.mediaItem.dedupKey
            if (!mergedList.containsKey(key)) {
                mergedList[key] = item
            }
        }

        val finalResults = mergedList.values
            .sortedWith(compareByDescending<RecommendationItem> { it.relevanceScore }.thenByDescending { it.mediaItem.imdbRating ?: 0.0 })
            .take(10)

        val totalEvaluated = finalResults.size + discardedCount
        val interpretationText = buildInterpretationText(constraints)

        val failureSummary = if (finalResults.isEmpty() && page == 1) {
            "No se encontraron títulos verificados que cumplan tus criterios. Prueba a relajar la duración, la nota o las restricciones de género."
        } else if (discardedCount > 0) {
            "$discardedCount propuestas no se pudieron verificar o no cumplían estrictamente todas tus restricciones."
        } else null

        RecommendationOutcome(
            prompt = rawPrompt,
            constraints = constraints.copy(interpretedChips = listOf(interpretationText) + constraints.interpretedChips),
            matches = finalResults,
            totalEvaluated = totalEvaluated,
            discardedCount = discardedCount,
            failureCounts = failureCounts,
            failureSummary = failureSummary,
            fallbackOnlineQuery = rawPrompt
        )
    }

    private fun scoreIdentity(
        query: String,
        meta: CinemetaMetaItem,
        constraints: ParsedConstraints
    ): Double {
        var score = 0.0
        val normQuery = normalizeText(query)
        val normMetaName = normalizeText(meta.name)

        when {
            normMetaName == normQuery -> score += 3.0
            normMetaName.startsWith(normQuery) -> score += 2.0
            normMetaName.contains(normQuery) || normQuery.contains(normMetaName) -> score += 1.0
            else -> score += 1.5
        }

        if (constraints.targetType != null && meta.type != constraints.targetType) {
            score -= 1.0
        }

        if (constraints.minYear != null && meta.year != null) {
            val diff = kotlin.math.abs(meta.year - constraints.minYear)
            if (diff == 0) score += 2.0 else if (diff == 1) score += 1.0
        }

        return score
    }

    private fun buildVerifiedReason(item: MediaItem, constraints: ParsedConstraints): String {
        val facts = mutableListOf<String>()
        if (constraints.isSpanishRequested || item.isSpanish) facts.add("Producción española 🇪🇸")
        if (item.imdbRating != null) facts.add("Nota IMDb ${item.imdbRating}")
        if (item.durationMinutes != null && item.durationMinutes > 0) facts.add("${item.durationMinutes} min")
        if (constraints.targetPlatform != null && item.hasPlatform(constraints.targetPlatform)) {
            facts.add("Disponible en ${constraints.targetPlatform}")
        } else if (item.platforms.isNotEmpty()) {
            facts.add("Plataformas: ${item.platformsSummary}")
        } else {
            facts.add("Plataformas: sin datos")
        }

        val factsSummary = facts.joinToString(" · ")
        return "Verificado con datos reales: $factsSummary."
    }

    private fun buildInterpretationText(constraints: ParsedConstraints): String {
        val parts = mutableListOf<String>()
        if (constraints.targetType != null) parts.add(constraints.targetType.label) else parts.add("Películas y Series")
        if (constraints.isSpanishRequested) parts.add("españolas")
        if (constraints.requestedGenres.isNotEmpty()) parts.add("de ${constraints.requestedGenres.joinToString(", ")}")
        if (constraints.targetPlatform != null) parts.add("en ${constraints.targetPlatform}")
        if (constraints.maxDuration != null) parts.add("< ${constraints.maxDuration + 1} min")
        if (constraints.minRating != null) parts.add("nota ≥ ${constraints.minRating}")

        return "He entendido: " + parts.joinToString(" ")
    }
}
