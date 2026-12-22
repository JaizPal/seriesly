package es.jpe.seriesly.data.local

import es.jpe.seriesly.domain.model.MediaItem
import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.model.PlatformCategory
import es.jpe.seriesly.domain.model.PlatformEntry
import es.jpe.seriesly.domain.model.WatchStatus

object ReferenceBank {

    private fun p(name: String, cat: PlatformCategory = PlatformCategory.SUSCRIPCION) = PlatformEntry(name, cat)

    val ITEMS: List<MediaItem> = listOf(
        // Series de Animación para Adultos y Anime
        MediaItem(
            id = -201L,
            title = "Arcane",
            year = 2021,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 9.0,
            genres = listOf("Animación", "Acción", "Aventura"),
            durationMinutes = 40,
            synopsis = "En medio del conflicto entre las ciudades de Piltover y Zaun, dos hermanas luchan en lados opuestos de una guerra de tecnologías mágicas.",
            posterUrl = "https://m.media-amazon.com/images/M/MVB3ZTk3OTAtYjMwYy00YjBhLTlhNGMtYTBmOGVmYjFmNmRiXkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("animacion", "animacion para adultos", "adultos", "dibujos", "steampunk", "hermanas", "league of legends")
        ),
        MediaItem(
            id = -202L,
            title = "Rick y Morty",
            year = 2013,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.7,
            genres = listOf("Animación", "Comedia", "Ciencia ficción"),
            durationMinutes = 23,
            synopsis = "Las extravagantes y peligrosas aventuras intergalácticas del científico sociópata Rick Sánchez y su tímido nieto Morty.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BZjRjOTFkOTktZWFiYi00NGJhLWEzMWQtNTI2N2RhOWAxNzA3XkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("HBO Max"), p("Netflix")),
            themeTags = listOf("animacion", "animacion para adultos", "adultos", "dibujos", "comedia negra", "multiverso", "ciencia ficcion")
        ),
        MediaItem(
            id = -203L,
            title = "Love, Death & Robots",
            year = 2019,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.4,
            genres = listOf("Animación", "Ciencia ficción", "Terror"),
            durationMinutes = 15,
            synopsis = "Colección antológica de relatos animados para adultos que abarcan ciencia ficción, fantasía, horror y comedia satírica.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMTc1YTFkYjQtOTY4NS00MTdhLTg4MjItMDZhMzczZDI5NDNhXkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("animacion", "animacion para adultos", "adultos", "dibujos", "antologia", "robots", "futuro", "violencia")
        ),
        MediaItem(
            id = -204L,
            title = "Cyberpunk: Edgerunners",
            year = 2022,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.3,
            genres = listOf("Animación", "Acción", "Ciencia ficción"),
            durationMinutes = 24,
            synopsis = "Un chico de la calle intenta sobrevivir en Night City, una metrópoli obsesionada con la tecnología y la modificación corporal, convirtiéndose en un mercenario edgerunner.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BNDE1NDQ1NDUtZDA3OC00Yzc5LWI4YTYtNTA1Mzk5OWI4YWE2XkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("animacion", "animacion para adultos", "adultos", "anime", "cyberpunk", "tecnologia", "accion")
        ),
        MediaItem(
            id = -205L,
            title = "BoJack Horseman",
            year = 2014,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.8,
            genres = listOf("Animación", "Comedia", "Drama"),
            durationMinutes = 25,
            synopsis = "BoJack, un caballo antropomórfico antigua estrella de una telecomedia de los 90, intenta volver al estrellato mientras lidia con la depresión y las adicciones.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BYWQwMDNkM2MtODU4OS00OTY3LTgxN2UtNV42NmI0OTAyYzA4XkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("animacion", "animacion para adultos", "adultos", "dibujos", "comedia negra", "salud mental", "hollywood")
        ),
        MediaItem(
            id = -206L,
            title = "Invencible",
            year = 2021,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.7,
            genres = listOf("Animación", "Acción", "Aventura"),
            durationMinutes = 45,
            synopsis = "Mark Grayson es un chico normal salvo por el hecho de que su padre es el superhéroe más poderoso del planeta. Tras cumplir 17 años desarrolla sus propios poderes.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMGIzY2IzM2ItNjc3YS00MWI4LTkyYWEtZDlhNWJhMThjMDA1XkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Prime Video")),
            themeTags = listOf("animacion", "animacion para adultos", "adultos", "superheroes", "violencia", "gore", "accion")
        ),
        MediaItem(
            id = -207L,
            title = "Ataque a los titanes (Shingeki no Kyojin)",
            year = 2013,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 9.1,
            genres = listOf("Animación", "Acción", "Aventura"),
            durationMinutes = 24,
            synopsis = "Tras ser destruida su ciudad natal y morir su madre, Eren Jaeger jura limpiar la Tierra de los gigantescos Titanes antropófagos que han llevado a la humanidad al borde de la extinción.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMTY5ODk1NzUyMl5BMl5BanBnXkFtZTgwMjUyNjEyMDE@._V1_UX420_.jpg",
            platforms = listOf(p("Prime Video"), p("Crunchyroll")),
            themeTags = listOf("animacion", "animacion para adultos", "adultos", "anime", "titanes", "supervivencia", "guerra")
        ),

        // Catástrofes, Riesgos Catastróficos y Colapso
        MediaItem(
            id = -101L,
            title = "Chernobyl",
            year = 2019,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 9.4,
            genres = listOf("Drama", "Historia"),
            durationMinutes = 60,
            synopsis = "Dramatización sobre el desastre nuclear de Chernóbil de 1986 y los extraordinarios esfuerzos de científicos y ciudadanos por contener la radiación.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BNzA1Njg4NzYxOV5BMl5BanBnXkFtZTgwODk5NjU3NzM@._V1_UX420_.jpg",
            platforms = listOf(p("HBO Max")),
            themeTags = listOf("catastrofe", "riesgos catastroficos", "radiacion", "colapso", "historia real", "miniserie", "urss")
        ),
        MediaItem(
            id = -102L,
            title = "Estación Once",
            year = 2021,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 7.7,
            genres = listOf("Drama", "Ciencia ficción"),
            durationMinutes = 48,
            synopsis = "Supervivientes de una gripe devastadora intentan reconstruir el mundo tras el colapso civilizatorio a través del arte y el teatro.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMTY5ODk1NzUyMl5BMl5BanBnXkFtZTgwMjUyNjEyMDE@._V1_UX420_.jpg",
            platforms = listOf(p("HBO Max")),
            themeTags = listOf("pandemia", "colapso civilizatorio", "riesgos catastroficos", "supervivencia", "teatro", "miniserie")
        ),

        // Ciencia Ficción y Viajes en el tiempo
        MediaItem(
            id = -105L,
            title = "Dark",
            year = 2017,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.7,
            genres = listOf("Ciencia ficción", "Misterio", "Drama"),
            durationMinutes = 60,
            synopsis = "La desaparición de dos niños en un pueblo alemán destapa conexiones temporales a lo largo de cuatro generaciones.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BOTk2NzUyOTctZDdlMS00MDJlLTg3NTEtNQ@@._V1_UX420_.jpg",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("viajes en el tiempo", "bucle", "paradoja", "misterio", "apocalipsis", "alemana")
        ),
        MediaItem(
            id = -106L,
            title = "Separación",
            year = 2022,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.7,
            genres = listOf("Ciencia ficción", "Drama", "Misterio"),
            durationMinutes = 55,
            synopsis = "Empleados de Lumon Industries someten su cerebro a un procedimiento que separa por completo sus recuerdos laborales de sus recuerdos personales.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BOThjM2M4MjItYWNmOS00NDJiLWE3NzctNWJiM2Y2ZTgyM2EwXkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Apple TV+")),
            themeTags = listOf("inteligencia artificial", "memoria", "distopia", "trabajo", "misterio", "ia")
        ),
        MediaItem(
            id = -107L,
            title = "Interstellar",
            year = 2014,
            type = MediaType.MOVIE,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.7,
            genres = listOf("Aventura", "Drama", "Ciencia ficción"),
            durationMinutes = 169,
            synopsis = "Un equipo de exploradores viaja a través de un agujero de gusano en el espacio en un intento por garantizar la supervivencia de la humanidad.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BYzdjMDAxZGItMTI2My00M2VlLTlkMmMtM2IyMzA4ZDk5YmY3XkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("HBO Max"), p("Movistar Plus+")),
            themeTags = listOf("espacio", "agujero de gusano", "relatividad", "viajes en el tiempo", "supervivencia", "riesgos catastroficos")
        ),
        MediaItem(
            id = -108L,
            title = "La llegada",
            year = 2016,
            type = MediaType.MOVIE,
            status = WatchStatus.PENDIENTE,
            imdbRating = 7.9,
            genres = listOf("Drama", "Misterio", "Ciencia ficción"),
            durationMinutes = 116,
            synopsis = "Una lingüista es reclutada por las fuerzas armadas para comunicarse con unos extraterrestres que han llegado a la Tierra.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMTI5MTU3MjE2Ml5BMl5BanBnXkFtZTgwNTM3NjM4OTE@._V1_UX420_.jpg",
            platforms = listOf(p("Netflix"), p("Prime Video")),
            themeTags = listOf("lenguaje", "alienigenas", "tiempo", "viajes en el tiempo", "espacio", "contacto")
        ),
        MediaItem(
            id = -110L,
            title = "Regreso al futuro",
            year = 1985,
            type = MediaType.MOVIE,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.5,
            genres = listOf("Aventura", "Comedia", "Ciencia ficción"),
            durationMinutes = 116,
            synopsis = "Marty McFly es enviado accidentalmente 30 años atrás al pasado en un automóvil DeLorean modificado que viaja en el tiempo.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMTY2MTk2NDA3MV5BMl5BanBnXkFtZTgwODE3MTM0MDE@._V1_UX420_.jpg",
            platforms = listOf(p("Prime Video"), p("SkyShowtime")),
            themeTags = listOf("viajes en el tiempo", "delorean", "clasico", "80s", "comedia")
        ),
        MediaItem(
            id = -113L,
            title = "Ex Machina",
            year = 2014,
            type = MediaType.MOVIE,
            status = WatchStatus.PENDIENTE,
            imdbRating = 7.7,
            genres = listOf("Drama", "Misterio", "Ciencia ficción"),
            durationMinutes = 108,
            synopsis = "Un joven programador es seleccionado para participar en una prueba de Turing aplicada a un robot androide dotado de una avanzada inteligencia artificial.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMTUxNzc0OTIxMV5BMl5BanBnXkFtZTgwNDI3NzU2NDE@._V1_UX420_.jpg",
            platforms = listOf(p("Movistar Plus+")),
            themeTags = listOf("inteligencia artificial", "ia", "androide", "manipulacion", "robot", "tecnologia")
        ),
        MediaItem(
            id = -115L,
            title = "El problema de los 3 cuerpos",
            year = 2024,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 7.6,
            genres = listOf("Aventura", "Drama", "Ciencia ficción"),
            durationMinutes = 55,
            synopsis = "Decisiones tomadas en la China de los sesenta resuenan en el presente cuando un grupo de científicos descubre una amenaza alienígena inminente.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMWRiMzhiYmItNzA3Ni00YTU3LTk0Y2UtNWU2YjFlODFiODJmXkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("alienigenas", "espacio", "fisica", "amenaza global", "riesgos catastroficos", "ia")
        ),
        MediaItem(
            id = -120L,
            title = "The Walking Dead",
            year = 2010,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.1,
            genres = listOf("Drama", "Terror", "Thriller"),
            durationMinutes = 44,
            synopsis = "El oficial de policía Rick Grimes despierta de un coma en un mundo invadido por zombis caminantes y lidera a un grupo de supervivientes.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BYzA2N2U5Y2QtOTI1NC00OTI3LWI2OTItNWQ3MTMyYmJhYmRlXkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Disney+"), p("Netflix")),
            themeTags = listOf("zombis", "caminantes", "postapocalipsis", "supervivencia", "terror")
        ),
        MediaItem(
            id = -122L,
            title = "El Ministerio del Tiempo",
            year = 2015,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.2,
            genres = listOf("Aventura", "Comedia", "Ciencia ficción"),
            durationMinutes = 70,
            synopsis = "Una patrulla secreta del gobierno español viaja por puertas del tiempo a través de la historia para impedir que viajeros del pasado o futuro alteren el presente.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMTgzYTYyMGUtOWMwOC00Y2NhLTk3NWItMTllOWVlMmQ1ZjRjXkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("RTVE Play", PlatformCategory.GRATIS), p("HBO Max")),
            themeTags = listOf("viajes en el tiempo", "serie espanola", "historia de españa", "puertas del tiempo", "patrulla")
        ),
        MediaItem(
            id = -126L,
            title = "Silo",
            year = 2023,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.1,
            genres = listOf("Drama", "Misterio", "Ciencia ficción"),
            durationMinutes = 50,
            synopsis = "En un futuro tóxico y ruinoso, diez mil personas viven dentro de un silo gigante bajo tierra con reglas estrictas que creen que las protegen.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BYzJkYzg3NDctY2U3YS00M2YzLWE2ZTMtOTAwYTA3MGZjNzMwXkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Apple TV+")),
            themeTags = listOf("distopia", "silo", "subterraneo", "misterio", "postapocalipsis", "supervivencia")
        ),
        MediaItem(
            id = -135L,
            title = "Breaking Bad",
            year = 2008,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 9.5,
            genres = listOf("Crimen", "Drama", "Thriller"),
            durationMinutes = 49,
            synopsis = "Un profesor de química de instituto diagnosticado con cáncer inoperable se asocia con un antiguo alumno para fabricar metanfetamina y asegurar el futuro de su familia.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BMzU5ZGYzNmQtMTdhYy00OGRiLTg0NmQtYjVjNzliZTg1ZGE4XkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("drogas", "quimica", "walter white", "albuquerque", "metanfetamina", "crimen")
        ),
        MediaItem(
            id = -137L,
            title = "Black Mirror",
            year = 2011,
            type = MediaType.SERIES,
            status = WatchStatus.PENDIENTE,
            imdbRating = 8.7,
            genres = listOf("Drama", "Misterio", "Ciencia ficción"),
            durationMinutes = 60,
            synopsis = "Serie antológica que explora un futuro próximo inquietante donde las mayores innovaciones de la humanidad chocan con sus instintos más oscuros.",
            posterUrl = "https://m.media-amazon.com/images/M/MV5BYzA2N2U5Y2QtOTI1NC00OTI3LWI2OTItNWQ3MTMyYmJhYmRlXkEyXkFqcGc@._V1_UX420_.jpg",
            platforms = listOf(p("Netflix")),
            themeTags = listOf("tecnologia", "distopia", "antologia", "pantalla negra", "inteligencia artificial", "ia", "futuro")
        )
    )
}
