package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiAiClientTest {

    @Test
    fun parseAiCandidatesJson_validJson_parsesCorrectly() {
        val rawJson = """
            [
              {
                "title": "The Boys",
                "titleEs": "The Boys",
                "year": 2019,
                "type": "SERIES",
                "reason": "Sátira oscura de superhéroes"
              },
              {
                "title": "Watchmen",
                "titleEs": null,
                "year": 2009,
                "type": "MOVIE",
                "reason": "Cine de superhéroes desmitificador"
              }
            ]
        """.trimIndent()

        val result = GeminiAiClient.parseAiCandidatesJson(rawJson)

        assertEquals(2, result.size)
        assertEquals("The Boys", result[0].title)
        assertEquals(2019, result[0].year)
        assertEquals(MediaType.SERIES, result[0].type)
        assertEquals("Sátira oscura de superhéroes", result[0].reason)

        assertEquals("Watchmen", result[1].title)
        assertEquals(2009, result[1].year)
        assertEquals(MediaType.MOVIE, result[1].type)
    }

    @Test
    fun parseAiCandidatesJson_markdownCodeBlock_parsesCorrectly() {
        val markdownJson = """
            ```json
            [
              {
                "title": "Invincible",
                "year": 2021,
                "type": "SERIES",
                "reason": "Violencia y deconstrucción de superhéroes"
              }
            ]
            ```
        """.trimIndent()

        val result = GeminiAiClient.parseAiCandidatesJson(markdownJson)

        assertEquals(1, result.size)
        assertEquals("Invincible", result[0].title)
        assertEquals(2021, result[0].year)
        assertEquals(MediaType.SERIES, result[0].type)
    }

    @Test
    fun parseAiCandidatesJson_truncatedJsonArray_repairsAndParsesCompletedItems() {
        val truncatedJson = """
            [
              {
                "title": "BoJack Horseman",
                "titleEs": "BoJack Horseman",
                "year": 2014,
                "type": "SERIES",
                "reason": "Una mirada satírica a la depresión"
              },
              {
                "title": "Rick and Morty",
                "titleEs": "Rick y Morty",
                "year": 2013,
                "type": "SERIES",
                "reason": "Aventuras interdimensionales"
              },
              {
                "title": "Harley Quinn",
                "titleEs": "Harley Quinn",
        """.trimIndent()

        val result = GeminiAiClient.parseAiCandidatesJson(truncatedJson)

        assertEquals(2, result.size)
        assertEquals("BoJack Horseman", result[0].title)
        assertEquals("Rick and Morty", result[1].title)
    }

    @Test
    fun parseAiCandidatesJson_malformedString_returnsEmptyList() {
        val invalidJson = "This is not json"
        val result = GeminiAiClient.parseAiCandidatesJson(invalidJson)
        assertTrue(result.isEmpty())
    }
}
