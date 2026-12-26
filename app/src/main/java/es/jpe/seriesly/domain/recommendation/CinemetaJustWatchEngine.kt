package es.jpe.seriesly.domain.recommendation

import es.jpe.seriesly.data.remote.CinemetaClient
import es.jpe.seriesly.data.remote.CinemetaMetaItem
import es.jpe.seriesly.data.remote.GeminiAiClient
import es.jpe.seriesly.data.remote.JustWatchClient
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.PlatformCategory
import es.jpe.seriesly.domain.model.WatchStatus
import es.jpe.seriesly.util.AiLog
import es.jpe.seriesly.util.normalizeText
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.min

object CinemetaJustWatchEngine {

    private val cinemetaClient = CinemetaClient()
    private val justWatchClient = JustWatchClient()
    private val platformResolver = es.jpe.seriesly.data.remote.PlatformResolver()
    var defaultAiProvider: AiRecommendationProvider = GeminiAiClient()

    private val SPANISH_HIT_TITLES = listOf(
        "El Ministerio del Tiempo", "La casa de papel", "Patria", "Entrevias",
        "Antidisturbios", "30 monedas", "Elite", "As bestas", "La sociedad de la nieve",
        "Arde Madrid", "Veneno", "Hierro", "Crematorio", "Furia"
    )

    fun normTitle(text: String): String =
        RecommendationEngine.normalizeForDetection(text)
            .replace(Regex("""[^a-z0-9]+"""), " ")
            .trim()
            .replace(Regex("""^(the|el|la|los|las|un|una)\s+"""), "")

    fun identityScore(query: String, meta: CinemetaMetaItem, candidateType: MediaType, candidateYear: Int?): Double {
        val wanted = normTitle(query)
        val found = normTitle(meta.name)
        var score = when {
            wanted == found -> 3.0
            found.length >= 4 && (wanted.startsWith(found) || found.startsWith(wanted)) -> 2.0
            found.length >= 5 && (wanted.contains(found) || found.contains(wanted)) -> 1.0
            else -> 0.0
        }
        if (meta.type != candidateType) score -= 1.0
        if (candidateYear != null && meta.year != null) {
            val diff = abs(candidateYear - meta.year)
            if (diff > 2) return 0.0
            score += when (diff) {
                0 -> 2.0
                1 -> 1.0
                else -> 0.0
            }
        }
        return score
    }

    var customCinemetaVerifier: (suspend (AiCandidate, MediaType?) -> CinemetaMetaItem?)? = null

    private suspend fun verifyCandidateInCinemeta(
        candidate: AiCandidate,
        defaultType: MediaType?
    ): CinemetaMetaItem? {
        customCinemetaVerifier?.let { verifier ->
            return verifier(candidate, defaultType)
        }
        val searchType = candidate.type ?: defaultType ?: MediaType.SERIES
        val queries = mutableListOf<String>()
        if (candidate.title.isNotBlank()) queries.add(candidate.title)
        if (!candidate.titleEs.isNullOrBlank() && candidate.titleEs != candidate.title) {
            queries.add(candidate.titleEs)
        }

        var bestMeta: CinemetaMetaItem? = null
        var bestScore = 0.0

        for (q in queries) {
            val results = cinemetaClient.searchCatalog(searchType, q)
            for (meta in results.take(6)) {
                val score = identityScore(q, meta, searchType, candidate.year)
                if (score > bestScore) {
                    bestScore = score
                    bestMeta = meta
                }
                if (score >= 4.0) break
            }
            if (bestScore >= 4.0) break

            val oppositeType = if (searchType == MediaType.SERIES) MediaType.MOVIE else MediaType.SERIES
            val oppResults = cinemetaClient.searchCatalog(oppositeType, q)
            for (meta in oppResults.take(6)) {
                val score = identityScore(q, meta, oppositeType, candidate.year)
                if (score > bestScore) {
                    bestScore = score
                    bestMeta = meta
                }
                if (score >= 4.0) break
            }
            if (bestScore >= 4.0) break
        }

        return if (bestMeta != null && bestScore >= 2.0) {
            cinemetaClient.getMetaDetails(bestMeta.type, bestMeta.imdbId)
        } else {
            null
        }
    }

    suspend fun executeSearch(
        rawPrompt: String,
        userList: List<MediaItem>,
        page: Int = 1,
        aiProvider: AiRecommendationProvider = defaultAiProvider
    ): RecommendationOutcome = coroutineScope {
        val constraints = RecommendationEngine.interpretPrompt(rawPrompt)
        val normRef = constraints.referenceTitle?.let { normTitle(it) }

        AiLog.d("Iniciando executeSearch para prompt: \"$rawPrompt\"")
        AiLog.d("ParsedConstraints -> isThematic: ${constraints.isThematic}, poolUseful: ${constraints.poolUseful}, referenceTitle: ${constraints.referenceTitle}")

        val verifiedPoolItems = mutableListOf<RecommendationItem>()
        val aiItems = mutableListOf<RecommendationItem>()
        var discardedCount = 0
        val failureCounts = mutableMapOf<String, Int>()
        var aiNotice: String? = null

        val isVerifiedPoolUseful = constraints.poolUseful
        val isThematic = constraints.isThematic
        val offset = (page - 1) * 20

        // PASO A. VÍA IA DE RECOMENDACIÓN TEMÁTICA
        val shouldRunAi = isThematic || !isVerifiedPoolUseful
        if (shouldRunAi) {
            val candidateCount = if (isVerifiedPoolUseful) 12 else 15
            val effectivePrompt = if (page > 1) {
                "$rawPrompt (página $page: sugiere $candidateCount recomendaciones adicionales, variadas y diferentes a las anteriores)"
            } else {
                rawPrompt
            }
            AiLog.d("Vía IA activa (página $page). Pidiendo $candidateCount candidatos a aiProvider...")
            val aiResult = withTimeoutOrNull(20000L) {
                aiProvider.getRecommendations(effectivePrompt, constraints, candidateCount)
            }

            if (aiResult == null || aiResult.isFailure) {
                val errReason = aiResult?.exceptionOrNull()?.message ?: "Timeout de 20s superado"
                AiLog.e("Resultado de IA fallido o nulo: $errReason")
                aiNotice = "La IA de recomendaciones no está disponible en este momento. Se muestran alternativas según tus filtros mecánicos."
            } else {
                val candidates = aiResult.getOrDefault(emptyList())
                AiLog.d("IA devolvió ${candidates.size} candidatos: ${candidates.map { it.title }}")

                if (candidates.isEmpty()) {
                    aiNotice = "La IA de recomendaciones no devolvió resultados para esta búsqueda."
                } else {
                    for (cand in candidates) {
                        AiLog.d("Procesando candidato IA: '${cand.title}' (año: ${cand.year}, tipo: ${cand.type})")

                        // Exclusión por título de referencia exacto
                        if (normRef != null) {
                            val candTitleNorm = normTitle(cand.title)
                            val candTitleEsNorm = cand.titleEs?.let { normTitle(it) }
                            if (candTitleNorm == normRef || candTitleEsNorm == normRef) {
                                AiLog.d("Candidato '${cand.title}' descartado por coincidir con la obra de referencia '$normRef'")
                                discardedCount++
                                failureCounts["Obra de referencia excluida"] = (failureCounts["Obra de referencia excluida"] ?: 0) + 1
                                continue
                            }
                        }

                        // Verificar en Cinemeta
                        val verifiedMeta = verifyCandidateInCinemeta(cand, constraints.targetType)
                        if (verifiedMeta == null) {
                            AiLog.d("Candidato '${cand.title}' descartado: No verificado/encontrado en Cinemeta")
                            discardedCount++
                            failureCounts["Sin verificar en Cinemeta"] = (failureCounts["Sin verificar en Cinemeta"] ?: 0) + 1
                            continue
                        }

                        AiLog.d("Candidato '${cand.title}' verificado en Cinemeta -> '${verifiedMeta.name}' (IMDb: ${verifiedMeta.imdbId}, Nota: ${verifiedMeta.imdbRating})")

                        // Reverificar si la ficha de Cinemeta coincide con el título de referencia
                        if (normRef != null && normTitle(verifiedMeta.name) == normRef) {
                            discardedCount++
                            failureCounts["Obra de referencia excluida"] = (failureCounts["Obra de referencia excluida"] ?: 0) + 1
                            continue
                        }

                        // Filtrado de tipo
                        if (constraints.targetType != null && verifiedMeta.type != constraints.targetType) {
                            discardedCount++
                            failureCounts["Tipo (${constraints.targetType.label})"] = (failureCounts["Tipo (${constraints.targetType.label})"] ?: 0) + 1
                            continue
                        }

                        // Época (tolerancia ±2 para candidatos IA)
                        if (constraints.minYear != null && verifiedMeta.year != null && verifiedMeta.year < constraints.minYear - 2) {
                            discardedCount++
                            failureCounts["Época"] = (failureCounts["Época"] ?: 0) + 1
                            continue
                        }
                        if (constraints.maxYear != null && verifiedMeta.year != null && verifiedMeta.year > constraints.maxYear + 2) {
                            discardedCount++
                            failureCounts["Época"] = (failureCounts["Época"] ?: 0) + 1
                            continue
                        }

                        // Nota mínima IMDb
                        if (constraints.minRating != null && (verifiedMeta.imdbRating == null || verifiedMeta.imdbRating < constraints.minRating)) {
                            discardedCount++
                            failureCounts["Nota mínima"] = (failureCounts["Nota mínima"] ?: 0) + 1
                            continue
                        }

                        // Duración máxima
                        if (constraints.maxDuration != null && (verifiedMeta.runtimeMinutes == null || verifiedMeta.runtimeMinutes > constraints.maxDuration)) {
                            discardedCount++
                            failureCounts["Duración máxima"] = (failureCounts["Duración máxima"] ?: 0) + 1
                            continue
                        }

                        // Producción española
                        if (constraints.isSpanishRequested) {
                            val haystack = normalizeText("${verifiedMeta.name} ${verifiedMeta.genres.joinToString(" ")} ${verifiedMeta.description}")
                            val isSpanishShow = SPANISH_HIT_TITLES.any { verifiedMeta.name.contains(it, ignoreCase = true) } ||
                                    haystack.contains("espanol") || haystack.contains("espanola") || haystack.contains("espana") || haystack.contains("madrid") || haystack.contains("galicia")
                            if (!isSpanishShow) {
                                discardedCount++
                                failureCounts["Origen español"] = (failureCounts["Origen español"] ?: 0) + 1
                                continue
                            }
                        }

                        // Exclusión de géneros
                        if (constraints.requestedWithoutGenres.isNotEmpty()) {
                            val hasForbidden = verifiedMeta.genres.any { g ->
                                constraints.requestedWithoutGenres.any { wg -> RecommendationEngine.normalizeForDetection(wg) == RecommendationEngine.normalizeForDetection(g) }
                            }
                            if (hasForbidden) {
                                discardedCount++
                                failureCounts["Exclusión de género"] = (failureCounts["Exclusión de género"] ?: 0) + 1
                                continue
                            }
                        }

                        // Consultar ofertas mediante PlatformResolver (TMDB + FilmAffinity + JustWatch)
                        val offers = platformResolver.resolvePlatforms(
                            title = verifiedMeta.name,
                            year = cand.year ?: verifiedMeta.year,
                            imdbId = verifiedMeta.imdbId,
                            type = cand.type ?: verifiedMeta.type
                        )

                        // Exclusión de plataformas
                        if (constraints.excludedPlatforms.isNotEmpty()) {
                            val hasExcludedP = offers.any { off ->
                                constraints.excludedPlatforms.any { exP -> RecommendationEngine.normalizeForDetection(exP) == RecommendationEngine.normalizeForDetection(off.name) }
                            }
                            if (hasExcludedP) {
                                discardedCount++
                                failureCounts["Plataforma excluida"] = (failureCounts["Plataforma excluida"] ?: 0) + 1
                                continue
                            }
                        }

                        // Acceso gratis
                        if (constraints.freeOnly && offers.none { it.category == PlatformCategory.GRATIS }) {
                            discardedCount++
                            failureCounts["Plataforma gratuita"] = (failureCounts["Plataforma gratuita"] ?: 0) + 1
                            continue
                        }

                        val existingUserItem = userList.firstOrNull { it.imdbId == verifiedMeta.imdbId || it.titleKey == normalizeText(verifiedMeta.name) }
                        val titleShow = cand.titleEs?.ifBlank { null } ?: verifiedMeta.name
                        val mediaItem = existingUserItem ?: MediaItem(
                            id = 0L,
                            title = titleShow,
                            originalTitle = verifiedMeta.name,
                            year = cand.year ?: verifiedMeta.year,
                            type = cand.type ?: verifiedMeta.type,
                            status = WatchStatus.PENDIENTE,
                            imdbRating = verifiedMeta.imdbRating,
                            genres = verifiedMeta.genres.ifEmpty { listOf("Cine") },
                            durationMinutes = verifiedMeta.runtimeMinutes,
                            synopsis = cand.reason ?: verifiedMeta.description,
                            posterUrl = verifiedMeta.posterUrl,
                            platforms = offers,
                            imdbId = verifiedMeta.imdbId,
                            isSpanish = constraints.isSpanishRequested
                        )

                        val reasonText = cand.reason?.ifBlank { null } ?: buildVerifiedReason(mediaItem, constraints)
                        val score = 10.0 - aiItems.size

                        aiItems.add(
                            RecommendationItem(
                                mediaItem = mediaItem,
                                reason = reasonText,
                                isFromUserList = existingUserItem != null,
                                relevanceScore = score,
                                affinityPercentage = min(99, 95 - aiItems.size * 2)
                            )
                        )
                    }
                }
            }
        }

        // PASO B. CONJUNTO VERIFICADO JUSTWATCH -> CINEMETA
        if (isVerifiedPoolUseful) {
            val poolOffers = justWatchClient.getPopularTitlesPool(
                type = constraints.targetType,
                requiredPackages = constraints.targetPlatformPackages,
                genreCodes = constraints.justWatchGenres,
                minYear = constraints.minYear,
                maxYear = constraints.maxYear,
                minImdbScore = constraints.minRating,
                maxRuntimeMinutes = constraints.maxDuration,
                first = 30,
                offset = offset
            )

            val semaphore = Semaphore(10)
            val poolDeferred = poolOffers.map { jwItem ->
                async {
                    semaphore.withPermit {
                        val type = if (jwItem.objectType == "SHOW") MediaType.SERIES else (constraints.targetType ?: MediaType.MOVIE)
                        val meta = cinemetaClient.getMetaDetails(type, jwItem.imdbId!!)
                        if (meta != null) {
                            jwItem to meta
                        } else null
                    }
                }
            }

            val fetchedPool = poolDeferred.awaitAll().filterNotNull()

            for ((jwItem, meta) in fetchedPool) {
                // Exclusión de obra de referencia
                if (normRef != null && (normTitle(meta.name) == normRef || normTitle(jwItem.titleEs) == normRef)) {
                    discardedCount++
                    failureCounts["Obra de referencia excluida"] = (failureCounts["Obra de referencia excluida"] ?: 0) + 1
                    continue
                }

                if (constraints.minYear != null && (meta.year == null || meta.year < constraints.minYear)) {
                    discardedCount++
                    failureCounts["Época"] = (failureCounts["Época"] ?: 0) + 1
                    continue
                }
                if (constraints.maxYear != null && (meta.year == null || meta.year > constraints.maxYear)) {
                    discardedCount++
                    failureCounts["Época"] = (failureCounts["Época"] ?: 0) + 1
                    continue
                }
                if (constraints.minRating != null && (meta.imdbRating == null || meta.imdbRating < constraints.minRating)) {
                    discardedCount++
                    failureCounts["Nota mínima"] = (failureCounts["Nota mínima"] ?: 0) + 1
                    continue
                }
                if (constraints.maxDuration != null && (meta.runtimeMinutes == null || meta.runtimeMinutes > constraints.maxDuration)) {
                    discardedCount++
                    failureCounts["Duración máxima"] = (failureCounts["Duración máxima"] ?: 0) + 1
                    continue
                }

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
                        failureCounts["Origen español"] = (failureCounts["Origen español"] ?: 0) + 1
                        continue
                    }
                }

                if (constraints.requestedWithoutGenres.isNotEmpty()) {
                    val hasForbidden = meta.genres.any { g ->
                        constraints.requestedWithoutGenres.any { wg -> RecommendationEngine.normalizeForDetection(wg) == RecommendationEngine.normalizeForDetection(g) }
                    }
                    if (hasForbidden) {
                        discardedCount++
                        failureCounts["Exclusión de género"] = (failureCounts["Exclusión de género"] ?: 0) + 1
                        continue
                    }
                }

                if (constraints.excludedPlatforms.isNotEmpty()) {
                    val hasExcludedP = jwItem.offers.any { off ->
                        constraints.excludedPlatforms.any { exP -> RecommendationEngine.normalizeForDetection(exP) == RecommendationEngine.normalizeForDetection(off.name) }
                    }
                    if (hasExcludedP) {
                        discardedCount++
                        failureCounts["Plataforma excluida"] = (failureCounts["Plataforma excluida"] ?: 0) + 1
                        continue
                    }
                }

                if (constraints.freeOnly && jwItem.offers.none { it.category == PlatformCategory.GRATIS }) {
                    discardedCount++
                    failureCounts["Plataforma gratuita"] = (failureCounts["Plataforma gratuita"] ?: 0) + 1
                    continue
                }

                if (constraints.cinemetaGenres.isNotEmpty()) {
                    val allGenresMatched = constraints.cinemetaGenres.all { reqG ->
                        meta.genres.any { RecommendationEngine.normalizeForDetection(it) == RecommendationEngine.normalizeForDetection(reqG) }
                    }
                    if (!allGenresMatched) {
                        discardedCount++
                        failureCounts["Géneros (AND)"] = (failureCounts["Géneros (AND)"] ?: 0) + 1
                        continue
                    }
                }

                val existingUserItem = userList.firstOrNull { it.imdbId == meta.imdbId || it.titleKey == normalizeText(meta.name) }
                val titleShow = jwItem.titleEs.ifBlank { meta.name }
                val offersCombined = if (jwItem.offers.isNotEmpty()) {
                    jwItem.offers
                } else if (!existingUserItem?.platforms.isNullOrEmpty()) {
                    existingUserItem.platforms
                } else {
                    platformResolver.resolvePlatforms(
                        title = meta.name,
                        year = jwItem.year ?: meta.year,
                        imdbId = meta.imdbId,
                        type = meta.type
                    )
                }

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

            verifiedPoolItems.sortWith(
                compareByDescending<RecommendationItem> { it.mediaItem.imdbRating ?: -1.0 }
                    .thenByDescending { it.mediaItem.year ?: 0 }
            )
        }

        // PASO C. FUSIÓN DE RESULTADOS
        // Mantener las propuestas de la vía IA en su orden.
        // Completar con el conjunto verificado sólo si la búsqueda no era temática o la IA dio 0 resultados.
        val mergedList = LinkedHashMap<String, RecommendationItem>()

        aiItems.forEach { item ->
            val key = item.mediaItem.imdbId ?: item.mediaItem.dedupKey
            mergedList[key] = item
        }

        if (!isThematic || aiItems.isEmpty()) {
            verifiedPoolItems.forEach { item ->
                val key = item.mediaItem.imdbId ?: item.mediaItem.dedupKey
                if (!mergedList.containsKey(key)) {
                    mergedList[key] = item
                }
            }
        }

        val finalResults = mergedList.values.take(20).toList()

        val totalEvaluated = finalResults.size + discardedCount
        val interpretationText = buildInterpretationText(constraints)

        val failureSummary = when {
            finalResults.isEmpty() && page == 1 -> {
                aiNotice ?: "No se encontraron títulos verificados que cumplan tus criterios. Prueba a relajar la duración, la nota o las restricciones de género."
            }
            aiNotice != null -> aiNotice
            discardedCount > 0 -> "$discardedCount propuestas no se pudieron verificar o no cumplían estrictamente todas tus restricciones."
            else -> null
        }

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
