package es.jpe.seriesly.data.remote

import es.jpe.seriesly.domain.model.MediaType
import es.jpe.seriesly.domain.recommendation.AiCandidate
import es.jpe.seriesly.domain.recommendation.AiRecommendationProvider
import es.jpe.seriesly.domain.recommendation.ParsedConstraints
import es.jpe.seriesly.util.AiLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiAiClient(
    private val apiKeySupplier: () -> String = { es.jpe.seriesly.BuildConfig.GEMINI_API_KEY }
) : AiRecommendationProvider {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    override suspend fun getRecommendations(
        prompt: String,
        constraints: ParsedConstraints,
        count: Int
    ): Result<List<AiCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = apiKeySupplier()
            AiLog.d("Iniciando GeminiAiClient. Key configurada: ${apiKey.isNotBlank()}, Longitud: ${apiKey.length}")

            if (apiKey.isBlank()) {
                val err = "AI Logic Gemini API key no configurada en BuildConfig (GEMINI_API_KEY vacía)"
                AiLog.e(err)
                return@withContext Result.failure(IllegalStateException(err))
            }

            val systemInstruction = """
                Eres el motor de recomendación temática de Seriesly, una app de cine y series en España.
                Genera candidatos de calidad y reales basados en la temática o estilo pedido por el usuario.
                Responde ÚNICAMENTE con un array JSON de objetos con el formato exacto:
                [
                  {
                    "title": "Nombre original IMDb en inglés",
                    "titleEs": "Nombre en español si difiere",
                    "year": 2021,
                    "type": "MOVIE" o "SERIES",
                    "reason": "Explicación breve de 1 frase de por qué encaja"
                  }
                ]
                Reglas obligatorias:
                1. Devuelve exactamente $count candidatos reales.
                2. NUNCA incluyas la obra de referencia ("${constraints.referenceTitle ?: ""}") entre los resultados.
                3. Devuelve solo el JSON válido sin texto alrededor ni bloques ```.
            """.trimIndent()

            val userMessage = "Recomiéndame $count obras para: \"$prompt\""
            val fullText = "$systemInstruction\n\n$userMessage"
            val safeText = fullText.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")

            val jsonString = """{"contents":[{"role":"user","parts":[{"text":"$safeText"}]}]}"""
            val body = jsonString.toRequestBody("application/json; charset=utf-8".toMediaType())

            val modelsToTry = listOf("gemini-2.5-flash", "gemini-2.0-flash", "gemini-1.5-flash")
            var lastErrorMessage = ""

            for (model in modelsToTry) {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
                AiLog.d("Intentando Gemini API con modelo $model: ${url.replace(apiKey, "HIDDEN_KEY")}")

                for (attempt in 1..2) {
                    val request = Request.Builder()
                        .url(url)
                        .post(body)
                        .build()

                    val (respCode, respStr) = try {
                        val response = client.newCall(request).execute()
                        response.use { resp ->
                            Pair(resp.code, resp.body?.string() ?: "")
                        }
                    } catch (e: Exception) {
                        AiLog.w("Excepción de red llamando a $model (intento $attempt): ${e.message}")
                        lastErrorMessage = "Excepción de red ($model): ${e.message}"
                        if (attempt < 2) kotlinx.coroutines.delay(300L)
                        continue
                    }

                    AiLog.d("Gemini [$model] HTTP Response Code: $respCode")

                    if (respCode == 200) {
                        val root = JSONObject(respStr)
                        val candidatesArr = root.optJSONArray("candidates")
                        if (candidatesArr == null || candidatesArr.length() == 0) {
                            lastErrorMessage = "Respuesta de Gemini sin campo 'candidates' válido: $respStr"
                            AiLog.w(lastErrorMessage)
                            break
                        }

                        val firstCand = candidatesArr.optJSONObject(0)
                        val content = firstCand?.optJSONObject("content")
                        val parts = content?.optJSONArray("parts")
                        val text = parts?.optJSONObject(0)?.optString("text")

                        if (text.isNullOrBlank()) {
                            lastErrorMessage = "Respuesta de Gemini sin texto en el primer candidato: $respStr"
                            AiLog.w(lastErrorMessage)
                            break
                        }

                        AiLog.d("Texto extraído del modelo Gemini [$model]:\n$text")

                        val parsed = parseAiCandidatesJson(text)
                        AiLog.d("Candidatos IA parseados correctamente (${parsed.size}): ${parsed.map { "${it.title} (${it.year})" }}")

                        if (parsed.isEmpty()) {
                            lastErrorMessage = "No se pudieron parsear candidatos válidos del JSON devuelto por Gemini"
                            AiLog.w(lastErrorMessage)
                            break
                        }

                        return@runCatching parsed
                    }

                    lastErrorMessage = "Gemini API error HTTP $respCode: $respStr"
                    AiLog.w("Error HTTP $respCode con modelo $model (intento $attempt): $respStr")

                    if ((respCode == 503 || respCode == 429 || respCode == 504) && attempt < 2) {
                        AiLog.d("Reintentando modelo $model tras HTTP $respCode en 400ms...")
                        kotlinx.coroutines.delay(400L)
                    } else {
                        break
                    }
                }
            }

            val errMsg = "Todos los modelos de Gemini fallaron. Último error: $lastErrorMessage"
            AiLog.e(errMsg)
            throw IllegalStateException(errMsg)
        }.onFailure { ex ->
            AiLog.e("Error o excepción en GeminiAiClient: ${ex.message}", ex)
        }
    }

    companion object {
        fun parseAiCandidatesJson(jsonString: String): List<AiCandidate> {
            val cleanJson = jsonString
                .replace(Regex("""^```json\s*""", RegexOption.MULTILINE), "")
                .replace(Regex("""^```\s*""", RegexOption.MULTILINE), "")
                .replace(Regex("""```\s*$""", RegexOption.MULTILINE), "")
                .trim()

            val array = try {
                JSONArray(cleanJson)
            } catch (e: Exception) {
                val start = cleanJson.indexOf('[')
                val end = cleanJson.lastIndexOf(']')
                if (start >= 0 && end > start) {
                    try {
                        JSONArray(cleanJson.substring(start, end + 1))
                    } catch (ex: Exception) {
                        return emptyList()
                    }
                } else {
                    return emptyList()
                }
            }

            val result = mutableListOf<AiCandidate>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").ifBlank { obj.optString("name", "") }
                if (title.isBlank()) continue

                val titleEs = obj.optString("titleEs", "").ifBlank { null }
                val year = if (obj.has("year") && !obj.isNull("year")) obj.optInt("year") else null
                val typeStr = obj.optString("type", "").uppercase()
                val type = when {
                    typeStr.contains("MOVIE") || typeStr.contains("PELICULA") -> MediaType.MOVIE
                    typeStr.contains("SERIES") || typeStr.contains("SHOW") || typeStr.contains("TV") -> MediaType.SERIES
                    else -> null
                }
                val reason = obj.optString("reason", "").ifBlank { null }

                result.add(
                    AiCandidate(
                        title = title,
                        titleEs = titleEs,
                        year = if (year != null && year > 1800) year else null,
                        type = type,
                        reason = reason
                    )
                )
            }
            return result
        }
    }
}
