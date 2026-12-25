package es.jpe.seriesly.domain.recommendation

import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.PlatformCategory
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.domain.model.WatchStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private fun p(name: String, cat: PlatformCategory = PlatformCategory.SUSCRIPCION) = PlatformEntry(name, cat)

    private class FakeAiRecommendationProvider(
        private val result: Result<List<AiCandidate>>
    ) : AiRecommendationProvider {
        override suspend fun getRecommendations(
            prompt: String,
            constraints: ParsedConstraints,
            count: Int
        ): Result<List<AiCandidate>> = result
    }

    private val sampleUserList: List<MediaItem> = listOf(
        MediaItem(
            id = 1L,
            title = "Primer",
            year = 2004,
            type = MediaType.MOVIE,
            status = WatchStatus.VIENDO,
            imdbRating = 6.7,
            genres = listOf("Drama", "Sci-Fi", "Thriller"),
            durationMinutes = 77,
            synopsis = "Dos ingenieros construyen un dispositivo de comprobación de errores en su garaje que involuntariamente les permite viajar en el tiempo.",
            platforms = emptyList(),
            themeTags = listOf("viajes en el tiempo", "invencion", "bucle", "paradojas")
        ),
        MediaItem(
            id = 4L,
            title = "Campeones",
            year = 2018,
            type = MediaType.MOVIE,
            status = WatchStatus.VISTA,
            imdbRating = 7.2,
            genres = listOf("Comedy", "Drama", "Family"),
            durationMinutes = 124,
            synopsis = "Un entrenador profesional de baloncesto es condenado a realizar servicios comunitarios dirigiendo a un equipo.",
            platforms = listOf(p("Netflix"), p("RTVE Play", PlatformCategory.GRATIS)),
            themeTags = listOf("baloncesto", "superacion", "comedia espanola", "familia"),
            isSpanish = true
        ),
        MediaItem(
            id = 9L,
            title = "New Amsterdam",
            year = 2018,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 7.9,
            genres = listOf("Drama"),
            durationMinutes = 43,
            synopsis = "El apasionado doctor Max Goodwin asume la dirección del hospital público más antiguo de EE. UU.",
            platforms = listOf(p("Netflix"), p("Disney+")),
            themeTags = listOf("medicina", "hospital publico", "reforma", "drama medico")
        ),
        MediaItem(
            id = 10L,
            title = "El Ministerio del Tiempo",
            year = 2015,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.2,
            genres = listOf("Sci-Fi", "Adventure"),
            durationMinutes = 70,
            synopsis = "Una institución secreta protege el pasado de España mediante puertas que permiten viajar por la historia.",
            platforms = listOf(p("RTVE Play", PlatformCategory.GRATIS)),
            themeTags = listOf("viajes en el tiempo", "historia de espana", "serie espanola", "misterio"),
            isSpanish = true
        ),
        MediaItem(
            id = 11L,
            title = "Arcane",
            year = 2021,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 9.0,
            genres = listOf("Animation", "Action", "Sci-Fi"),
            durationMinutes = 40,
            synopsis = "Las tensiones entre dos ciudades se intensifican con la creación de una nueva tecnología mágica en esta serie de animación para adultos.",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("animacion para adultos", "cyberpunk", "drama", "fantasia")
        ),
        MediaItem(
            id = 12L,
            title = "Peppa Pig",
            year = 2004,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 6.3,
            genres = listOf("Animation", "Family"),
            durationMinutes = 5,
            synopsis = "Serie infantil para niños de preescolar.",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("infantil", "familia", "dibujos animados")
        )
    )

    @Test
    fun testCase1_SciFiTimeTravelMovieUnderTwoHoursNetflix() {
        val prompt = "Una película de ciencia ficción de los años 90 en Netflix, nota al menos 7,5 y menos de dos horas"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertEquals(MediaType.MOVIE, constraints.targetType)
        assertTrue(constraints.cinemetaGenres.contains("Sci-Fi"))
        assertEquals(119, constraints.maxDuration)
        assertEquals(7.5, constraints.minRating ?: 0.0, 0.01)
        assertEquals("Netflix", constraints.targetPlatform)
        assertEquals(1990, constraints.minYear)
        assertEquals(1999, constraints.maxYear)
    }

    @Test
    fun testCase2_SomethingLikePrimer() {
        val prompt = "Algo como Primer, pero más accesible"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertEquals("primer", constraints.referenceTitle?.lowercase())
        assertTrue(constraints.isThematic)
    }

    @Test
    fun testCase3_ShortSuspenseSeriesWithoutTerror() {
        val prompt = "Una serie corta de suspense, nada de terror"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertEquals(MediaType.SERIES, constraints.targetType)
        assertTrue(constraints.cinemetaGenres.contains("Thriller"))
        assertTrue(constraints.exclusions.any { it.contains("terror") } || constraints.requestedWithoutGenres.contains("Horror"))
    }

    @Test
    fun testCase4_VagueDescription() {
        val prompt = "Algo bonito para esta noche"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertNotNull(constraints)
        assertTrue(constraints.isThematic || constraints.residualKeywords.isNotEmpty())
    }

    @Test
    fun testCase5_SpanishSeriesPrompt() {
        val prompt = "Series españolas"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertEquals(MediaType.SERIES, constraints.targetType)
        assertTrue(constraints.isSpanishRequested)
    }

    @Test
    fun testCase6_AdultAnimationSeriesPrompt() {
        val prompt = "Series de animación para adultos"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertEquals(MediaType.SERIES, constraints.targetType)
        assertTrue(constraints.cinemetaGenres.contains("Animation"))
        assertTrue(constraints.requestedWithoutGenres.contains("Family"))
    }

    @Test
    fun testCase7_NonMovieQuery() {
        val prompt = "Receta de paella valenciana"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertNotNull(constraints)
    }

    @Test
    fun testThematicPrompt_SimilarToTheBoys_ExcludesReferenceAndReturnsVerifiedCandidates() = runBlocking {
        CinemetaJustWatchEngine.customCinemetaVerifier = { cand, defaultType ->
            if (cand.title.contains("Inventada")) null
            else es.jpe.seriesly.data.remote.CinemetaMetaItem(
                imdbId = "tt" + (cand.title.hashCode().toLong() and 0x7fffffffL),
                name = cand.title,
                type = cand.type ?: defaultType ?: MediaType.SERIES,
                year = cand.year ?: 2020,
                genres = listOf("Sci-Fi", "Action"),
                imdbRating = 8.2,
                description = cand.reason ?: "",
                runtimeMinutes = 45,
                cast = emptyList(),
                director = emptyList(),
                posterUrl = null
            )
        }
        try {
            val prompt = "series parecidas a The Boys"
            val fakeCandidates = listOf(
                AiCandidate("The Boys", "The Boys", 2019, MediaType.SERIES, "Superhéroes corruptos"),
                AiCandidate("Gen V", "Gen V", 2023, MediaType.SERIES, "Spin-off en la universidad Godolkin"),
                AiCandidate("Invincible", "Invencible", 2021, MediaType.SERIES, "Superhéroes ultra violentos y adultos"),
                AiCandidate("Watchmen", "Watchmen", 2019, MediaType.SERIES, "Sátira y drama sombrío de superhéroes"),
                AiCandidate("Serie Inventada Que No Existe 9999", null, 2025, MediaType.SERIES, "Totalmente inventada")
            )
            val fakeAi = FakeAiRecommendationProvider(Result.success(fakeCandidates))

            val outcome = CinemetaJustWatchEngine.executeSearch(prompt, sampleUserList, page = 1, aiProvider = fakeAi)

            println("DEBUG refTitle: '${outcome.constraints.referenceTitle}'")
            println("DEBUG matches: ${outcome.matches.map { it.mediaItem.title }}")
            println("DEBUG discardedCount: ${outcome.discardedCount}, failureCounts: ${outcome.failureCounts}")

            // Comprobar que The Boys fue excluida por ser el título de referencia
            val titlesMatched = outcome.matches.map { it.mediaItem.title.lowercase() }
            assertFalse("The Boys no debe ser recomendada cuando se piden parecidas a The Boys", titlesMatched.contains("the boys"))

            // Comprobar que la serie inventada fue descartada
            assertTrue("La serie inventada o la de referencia deben sumar descartes", outcome.discardedCount >= 2)
            assertTrue("Se deben verificar candidatos válidos como Gen V e Invincible", outcome.matches.isNotEmpty())
        } finally {
            CinemetaJustWatchEngine.customCinemetaVerifier = null
        }
    }

    @Test
    fun testAiFailure_ProvidesHonestFallbackNotice() = runBlocking {
        val prompt = "algo como Primer, pero más accesible"
        val fakeAi = FakeAiRecommendationProvider(Result.failure(RuntimeException("IA no disponible")))

        val outcome = CinemetaJustWatchEngine.executeSearch(prompt, sampleUserList, page = 1, aiProvider = fakeAi)

        assertNotNull(outcome.failureSummary)
        assertTrue(outcome.failureSummary!!.contains("no está disponible"))
    }

    @Test
    fun testPromptExecutionVerification() = runBlocking {
        CinemetaJustWatchEngine.customCinemetaVerifier = { cand, defaultType ->
            if (cand.title.contains("Inventada")) null
            else es.jpe.seriesly.data.remote.CinemetaMetaItem(
                imdbId = "tt" + (cand.title.hashCode().toLong() and 0x7fffffffL),
                name = cand.title,
                type = cand.type ?: defaultType ?: MediaType.SERIES,
                year = cand.year ?: 2020,
                genres = listOf("Sci-Fi", "Action"),
                imdbRating = 8.2,
                description = cand.reason ?: "",
                runtimeMinutes = 45,
                cast = emptyList(),
                director = emptyList(),
                posterUrl = null
            )
        }

        try {
            // Query 1: series parecidas a The Boys
            val prompt1 = "series parecidas a The Boys"
            val fake1 = FakeAiRecommendationProvider(Result.success(listOf(
                AiCandidate("The Boys", "The Boys", 2019, MediaType.SERIES),
                AiCandidate("Gen V", "Gen V", 2023, MediaType.SERIES, "Spin-off de The Boys"),
                AiCandidate("Invincible", "Invencible", 2021, MediaType.SERIES, "Superhéroes sangrientos para adultos"),
                AiCandidate("Peacemaker", "El Pacificador", 2022, MediaType.SERIES, "Sátira violenta de antihéroes"),
                AiCandidate("Watchmen", "Watchmen", 2019, MediaType.SERIES, "Superhéroes oscuros y políticos")
            )))
            val out1 = CinemetaJustWatchEngine.executeSearch(prompt1, sampleUserList, page = 1, aiProvider = fake1)
            assertFalse(out1.matches.any { it.mediaItem.title.equals("The Boys", ignoreCase = true) })
            assertTrue(out1.matches.any { it.mediaItem.title.equals("Gen V", ignoreCase = true) })

            // Query 2: algo como Primer, pero más accesible
            val prompt2 = "algo como Primer, pero más accesible"
            val fake2 = FakeAiRecommendationProvider(Result.success(listOf(
                AiCandidate("Primer", "Primer", 2004, MediaType.MOVIE),
                AiCandidate("Coherence", "Coherence", 2013, MediaType.MOVIE, "Paradojas cuánticas e intriga"),
                AiCandidate("Timecrimes", "Los cronocrímenes", 2007, MediaType.MOVIE, "Viajes en el tiempo y bucles españoles"),
                AiCandidate("Predestination", "Predestinación", 2014, MediaType.MOVIE, "Bucle temporal e identidad")
            )))
            val out2 = CinemetaJustWatchEngine.executeSearch(prompt2, sampleUserList, page = 1, aiProvider = fake2)
            assertFalse(out2.matches.any { it.mediaItem.title.equals("Primer", ignoreCase = true) })
            assertTrue(out2.matches.any { it.mediaItem.title.equals("Coherence", ignoreCase = true) })

            // Query 3: película de ciencia ficción de los años 90 en Netflix, nota al menos 7,5 y menos de dos horas
            val prompt3 = "película de ciencia ficción de los años 90 en Netflix, nota al menos 7,5 y menos de dos horas"
            val out3 = CinemetaJustWatchEngine.executeSearch(prompt3, sampleUserList, page = 1)
            assertEquals(MediaType.MOVIE, out3.constraints.targetType)
            assertEquals(119, out3.constraints.maxDuration)
            assertEquals(7.5, out3.constraints.minRating ?: 0.0, 0.01)
            assertEquals("Netflix", out3.constraints.targetPlatform)
        } finally {
            CinemetaJustWatchEngine.customCinemetaVerifier = null
        }
    }
}
