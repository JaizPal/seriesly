package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TmdbRecommendationServiceTest {

    @Test
    fun isAvailable_emptyApiKey_returnsFalse() {
        val service = TmdbRecommendationService(apiKey = "")
        assertFalse(service.isAvailable)
    }

    @Test
    fun isAvailable_validApiKey_returnsTrue() {
        val service = TmdbRecommendationService(apiKey = "dummy_key")
        assertTrue(service.isAvailable)
    }

    @Test
    fun getTrendingWeek_emptyApiKey_returnsEmptyList() = runBlocking {
        val service = TmdbRecommendationService(apiKey = "")
        val result = service.getTrendingWeek()
        assertTrue(result.isEmpty())
    }

    @Test
    fun getTopRated_emptyApiKey_returnsEmptyList() = runBlocking {
        val service = TmdbRecommendationService(apiKey = "")
        val result = service.getTopRated(MediaType.MOVIE)
        assertTrue(result.isEmpty())
    }

    @Test
    fun tmdbMetadataProvider_emptyApiKey_returnsFalse() {
        val provider = TmdbMetadataProvider(apiKey = "")
        assertFalse(provider.isAvailable)
    }
}
