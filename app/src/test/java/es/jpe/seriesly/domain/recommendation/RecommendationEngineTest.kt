package es.jpe.seriesly.domain.recommendation

import es.jpe.seriesly.data.local.ReferenceBank
import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.PlatformCategory
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.domain.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private fun p(name: String, cat: PlatformCategory = PlatformCategory.SUSCRIPCION) = PlatformEntry(name, cat)

    private val sampleUserList: List<MediaItem> = listOf(
        MediaItem(
            id = 1L,
            title = "Primer",
            year = 2004,
            type = MediaType.MOVIE,
            status = WatchStatus.VIENDO,
            imdbRating = 6.7,
            genres = listOf("Drama", "Ciencia ficción", "Thriller"),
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
            genres = listOf("Comedia", "Drama", "Familia"),
            durationMinutes = 124,
            synopsis = "Un entrenador profesional de baloncesto es condenado a realizar servicios comunitarios dirigiendo a un equipo.",
            platforms = listOf(p("Netflix"), p("RTVE Play", PlatformCategory.GRATIS)),
            themeTags = listOf("baloncesto", "superacion", "comedia espanola", "familia")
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
        )
    )

    @Test
    fun testCase1_SciFiTimeTravelMovieUnderTwoHoursNetflix() {
        val prompt = "Una película de ciencia ficción sobre viajes en el tiempo, de menos de dos horas, con nota de al menos 7,5 y que esté en Netflix"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertEquals(MediaType.MOVIE, constraints.targetType)
        assertTrue(constraints.requestedGenres.contains("Ciencia ficción"))
        assertTrue(constraints.requestedThemes.contains("viajes en el tiempo"))
        assertEquals(119, constraints.maxDuration)
        assertEquals(7.5, constraints.minRating ?: 0.0, 0.01)
        assertEquals("Netflix", constraints.targetPlatform)

        val outcome = RecommendationEngine.runRecommendation(prompt, sampleUserList, ReferenceBank.ITEMS)

        assertNotNull(outcome)
        assertTrue(outcome.totalEvaluated > 0)
        assertTrue(outcome.discardedCount >= 0)
    }

    @Test
    fun testCase2_ShortCatastrophicSeriesWithoutZombies() {
        val prompt = "Una serie corta sobre riesgos catastróficos para la humanidad, sin zombis"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertEquals(MediaType.SERIES, constraints.targetType)
        assertTrue(constraints.exclusions.any { it.contains("zombi") })
        assertTrue(constraints.shortPreferred)
        assertTrue(constraints.requestedThemes.contains("riesgos catastróficos"))

        val outcome = RecommendationEngine.runRecommendation(prompt, sampleUserList, ReferenceBank.ITEMS)

        val matchedTitles = outcome.matches.map { it.mediaItem.title }

        // DEBE incluir Chernobyl o Estación Once o Years and Years
        val containsValidCatastrophe = matchedTitles.any { it.contains("Chernobyl") || it.contains("Estación Once") || it.contains("Years and Years") }
        assertTrue("Debe incluir alguna serie catastrófica no zombi", containsValidCatastrophe)

        // DEBE EXCLUIR The Walking Dead y The Last of Us
        assertFalse("No debe incluir The Walking Dead", matchedTitles.contains("The Walking Dead"))
        assertFalse("No debe incluir The Last of Us", matchedTitles.contains("The Last of Us"))
    }

    @Test
    fun testCase3_SeriesAboutDoctors() {
        val prompt = "Una serie sobre médicos"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertEquals(MediaType.SERIES, constraints.targetType)
        assertTrue(constraints.residualKeywords.contains("medicos") || constraints.residualKeywords.contains("medico") || constraints.residualKeywords.contains("hospital"))

        val outcome = RecommendationEngine.runRecommendation(prompt, sampleUserList, ReferenceBank.ITEMS)

        val matchedTitles = outcome.matches.map { it.mediaItem.title }
        assertTrue("Debe encontrar New Amsterdam", matchedTitles.contains("New Amsterdam"))
    }

    @Test
    fun testCase4_HistoryMovieNoFalsePositiveIA() {
        val prompt = "Una película de historia"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertEquals(MediaType.MOVIE, constraints.targetType)
        assertTrue(constraints.requestedGenres.contains("Historia"))

        // NO DEBE DISPARAR FALSO POSITIVO DE "ia" gracias a Regex("\bia\b")
        assertFalse("No debe detectar la IA de la palabra historia", constraints.requestedThemes.contains("inteligencia artificial"))
    }
}
