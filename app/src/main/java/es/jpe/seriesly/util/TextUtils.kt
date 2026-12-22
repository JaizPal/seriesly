package es.jpe.seriesly.util

import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
private val nonAlnumRegex = Regex("[^a-z0-9\\s]+")
private val multiSpaceRegex = Regex("\\s+")
private val parentheticalRegex = Regex("\\(([^)]+)\\)")
private val htmlTagRegex = Regex("<[^>]+>")

val SPANISH_LOCALE: Locale = Locale("es", "ES")

fun normalizeText(input: String): String {
    if (input.isBlank()) return ""
    val decomposed = Normalizer.normalize(input.lowercase(SPANISH_LOCALE), Normalizer.Form.NFD)
    val withoutAccents = combiningMarksRegex.replace(decomposed, "")
    val cleaned = nonAlnumRegex.replace(withoutAccents, " ")
    return multiSpaceRegex.replace(cleaned, " ").trim()
}

fun stripHtml(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    return htmlTagRegex.replace(raw, "")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")
        .replace(multiSpaceRegex, " ")
        .trim()
}

fun extractParenthetical(title: String): String? {
    val match = parentheticalRegex.find(title)?.groupValues?.getOrNull(1)?.trim()
    return if (!match.isNullOrBlank() && match.length >= 2) match else null
}

/**
 * Mapa de alias español -> inglés para mejorar la resolución de carátulas y búsquedas online.
 */
val SPANISH_TO_ENGLISH_ALIASES: Map<String, String> = mapOf(
    "el pinguino" to "The Penguin",
    "la odisea" to "The Odyssey",
    "buena suerte pasalo bien no mueras" to "Good Luck Have Fun Dont Die",
    "el color del espacio exterior" to "Color Out of Space",
    "el diario de noa" to "The Notebook",
    "caballos lentos" to "Slow Horses",
    "parasitos" to "Parasite",
    "el padrino" to "The Godfather",
    "stargate puerta a las estrellas" to "Stargate",
    "regreso al futuro" to "Back to the Future",
    "no mires arriba" to "Dont Look Up",
    "hijos de los hombres" to "Children of Men",
    "el viaje de chihiro" to "Spirited Away",
    "el problema de los 3 cuerpos" to "3 Body Problem",
    "la llegada" to "Arrival",
    "una cuestion de tiempo" to "About Time",
    "12 monos" to "12 Monkeys",
    "doce monos" to "12 Monkeys",
    "estacion once" to "Station Eleven",
    "los dias" to "The Days",
    "cinco dias en el memorial" to "Five Days at Memorial",
    "separacion" to "Severance",
    "contagio" to "Contagion",
    "la empleada" to "The Housemaid",
    "marte" to "The Martian",
    "la sociedad de la nieve" to "Society of the Snow",
    "dune parte dos" to "Dune Part Two",
    "el ministerio del tiempo" to "El Ministerio del Tiempo",
    "se tiene que morir mucha gente" to "Se tiene que morir mucha gente",
    "30 monedas" to "30 Coins"
)

fun resolveSearchAliases(title: String): List<String> {
    val result = LinkedHashSet<String>()
    val cleanTitle = title.trim()
    val norm = normalizeText(cleanTitle)

    // Priorizar el alias en inglés si existe para obtener mejores pósters en IMDb/TVMaze
    SPANISH_TO_ENGLISH_ALIASES[norm]?.let { result.add(it) }

    // Extraer texto entre paréntesis, p.ej. "Marte (The Martian)" -> "The Martian"
    val parenthetical = extractParenthetical(cleanTitle)
    if (parenthetical != null) {
        result.add(parenthetical)
    }

    // Título sin paréntesis
    val withoutParens = parentheticalRegex.replace(cleanTitle, "").replace(multiSpaceRegex, " ").trim()
    val normWithoutParens = normalizeText(withoutParens)
    SPANISH_TO_ENGLISH_ALIASES[normWithoutParens]?.let { result.add(it) }

    if (cleanTitle.isNotBlank()) result.add(cleanTitle)
    if (withoutParens.isNotBlank() && withoutParens != cleanTitle) result.add(withoutParens)

    return result.toList()
}

fun formatRating(rating: Double?): String {
    if (rating == null) return "Sin datos"
    return String.format(SPANISH_LOCALE, "%.1f", rating)
}

fun formatDuration(minutes: Int?): String {
    if (minutes == null || minutes <= 0) return "Sin datos"
    return "$minutes min"
}

fun formatDurationLong(minutes: Int?): String {
    if (minutes == null || minutes <= 0) return "Sin datos"
    return if (minutes >= 60) {
        val h = minutes / 60
        val m = minutes % 60
        if (m == 0) "${h} h" else "${h} h ${m} min"
    } else {
        "$minutes min"
    }
}

fun formatSpanishDate(isoDate: String): String {
    return runCatching {
        val date = LocalDate.parse(isoDate)
        val formatter = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", SPANISH_LOCALE)
        date.format(formatter)
    }.getOrElse { isoDate }
}

fun formatTimestampShort(epochMillis: Long): String {
    return runCatching {
        val date = Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        date.format(DateTimeFormatter.ofPattern("d MMM yyyy", SPANISH_LOCALE))
    }.getOrElse { "" }
}

fun firstAlphanumericChar(input: String): Char {
    val norm = normalizeText(input)
    return norm.firstOrNull { it.isLetterOrDigit() } ?: 'a'
}
