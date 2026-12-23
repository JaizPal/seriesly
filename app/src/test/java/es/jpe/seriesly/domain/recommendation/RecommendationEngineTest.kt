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
            genres = listOf("Ciencia ficción", "Aventura"),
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
            genres = listOf("Animación", "Acción", "Ciencia ficción"),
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
            genres = listOf("Animación", "Familia"),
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
        assertTrue(constraints.requestedGenres.contains("Sci-Fi"))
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
        assertTrue(constraints.requestedGenres.contains("Thriller"))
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
        assertTrue(constraints.requestedGenres.contains("Animación"))
        assertTrue(constraints.requestedWithoutGenres.contains("Familia"))
    }

    @Test
    fun testCase7_NonMovieQuery() {
        val prompt = "Receta de paella valenciana"
        val constraints = RecommendationEngine.interpretPrompt(prompt)

        assertNotNull(constraints)
    }
}
