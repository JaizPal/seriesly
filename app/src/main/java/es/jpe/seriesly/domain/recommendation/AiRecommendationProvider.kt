package es.jpe.seriesly.domain.recommendation

import es.jpe.seriesly.domain.model.MediaType

data class AiCandidate(
    val title: String,
    val titleEs: String? = null,
    val year: Int? = null,
    val type: MediaType? = null,
    val reason: String? = null
)

interface AiRecommendationProvider {
    suspend fun getRecommendations(
        prompt: String,
        constraints: ParsedConstraints,
        count: Int
    ): Result<List<AiCandidate>>
}
