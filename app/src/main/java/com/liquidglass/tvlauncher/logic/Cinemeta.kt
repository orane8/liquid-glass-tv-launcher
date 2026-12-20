package com.liquidglass.tvlauncher.logic

data class CinemetaMeta(
    val id: String,
    val type: String,
    val name: String,
    val releaseInfo: String,
    val description: String,
    val poster: String,
    val background: String,
    val genres: List<String>,
    val imdbRating: String,
    val runtime: String = "",
)

fun parseCinemeta(json: String, fallbackType: String, limit: Int = 24): List<CinemetaMeta> {
    val metasKey = json.indexOf("\"metas\"")
    if (metasKey < 0) return emptyList()
    val arrayStart = json.indexOf('[', metasKey)
    if (arrayStart < 0) return emptyList()
    val out = ArrayList<CinemetaMeta>(limit)
    for (obj in topLevelObjects(json, arrayStart)) {
        if (out.size >= limit) break
        val name = jsonString(obj, "name")
        val id = jsonString(obj, "id")
        if (name.isBlank() || id.isBlank()) continue
        out += CinemetaMeta(
            id = id,
            type = jsonString(obj, "type").ifBlank { fallbackType },
            name = name,
            releaseInfo = jsonString(obj, "releaseInfo"),
            description = jsonString(obj, "description").take(320),
            poster = jsonString(obj, "poster"),
            background = jsonString(obj, "background"),
            genres = jsonStringList(obj, "genres"),
            imdbRating = jsonScalar(obj, "imdbRating"),
            runtime = jsonScalar(obj, "runtime"),
        )
    }
    return out
}

fun CinemetaMeta.toCard(): TitleCard {
    val series = type.equals("series", ignoreCase = true)
    val posterUrl = crispPosterUrl(poster)
    val backdropUrl = background.trim()
    return TitleCard(
        id = "cinemeta:$type:$id",
        name = name,
        kind = if (series) "Show" else "Movie",
        tags = genreTags(genres),
        trending = true,
        hdr = false,
        meta = titleMeta(releaseInfo, genres, imdbRating, runtime).ifBlank { if (series) "Series" else "Movie" },
        synopsis = description.ifBlank { name },
        art = artForTitle(name),
        ambient = ambientForTitle(name),
        kicker = if (series) "SERIES" else "MOVIE",
        posterUri = posterUrl.ifBlank { null },
        backgroundUri = crispBackdropUrl(backdropUrl).ifBlank { null },
        imdbId = id,
        deeplinkType = if (series) "series" else "movie",
    )
}

private val posterSize = Regex("""/poster/(?:small|medium)/""", RegexOption.IGNORE_CASE)
private val backdropSize = Regex("""/background/(?:small|medium)/""", RegexOption.IGNORE_CASE)

fun crispPosterUrl(url: String): String = url.replace(posterSize, "/poster/large/")

fun crispBackdropUrl(url: String): String = url.replace(backdropSize, "/background/large/")

fun formatRuntime(raw: String): String {
    val text = raw.trim()
    if (text.isEmpty() || text.equals("null", ignoreCase = true)) return ""
    if (text.contains("h") && text.contains("m")) return text
    val minutes = Regex("""\d+""").find(text)?.value?.toIntOrNull() ?: return ""
    if (minutes <= 0 || minutes > 1000) return ""
    val hours = minutes / 60
    val mins = minutes % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}

fun titleMeta(releaseInfo: String, genres: List<String>, rating: String, runtime: String): String {
    val year = Regex("""\d{4}""").find(releaseInfo)?.value ?: releaseInfo.trim()
    val parts = ArrayList<String>()
    if (year.isNotBlank() && !year.equals("null", ignoreCase = true)) parts += year
    genres.map { it.trim() }.filter { it.isNotEmpty() }.take(2).forEach { parts += it }
    val score = rating.trim()
    if (score.isNotBlank() && !score.equals("null", ignoreCase = true)) {
        parts += if (score.startsWith("IMDb")) score else "IMDb $score"
    }
    val run = formatRuntime(runtime)
    if (run.isNotBlank()) parts += run
    return parts.joinToString(" · ")
}

fun genreTags(genres: List<String>): Set<String> {
    val tags = HashSet<String>()
    for (genre in genres) {
        val name = genre.lowercase()
        if ("sci" in name) tags += "Sci-Fi"
        if ("thriller" in name) tags += "Thriller"
        if ("action" in name) tags += "Action"
    }
    return tags
}

fun cinemetaGenreUrl(type: String, genre: String): String {
    val kind = if (type == "series") "series" else "movie"
    return "https://v3-cinemeta.strem.io/catalog/$kind/top/genre=$genre.json"
}

fun cinemetaMetaUrl(type: String, imdbId: String): String =
    "https://v3-cinemeta.strem.io/meta/$type/$imdbId.json"

fun cinemetaLogo(json: String): String? {
    val logo = jsonString(json, "logo").trim()
    return logo.ifBlank { null }
}

fun cinemetaUrl(type: String, query: String? = null): String {
    val kind = if (type == "series") "series" else "movie"
    val search = query?.trim().orEmpty()
    return if (search.isEmpty()) {
        "https://v3-cinemeta.strem.io/catalog/$kind/top.json"
    } else {
        val encoded = java.net.URLEncoder.encode(search, Charsets.UTF_8.name()).replace("+", "%20")
        "https://v3-cinemeta.strem.io/catalog/$kind/top/search=$encoded.json"
    }
}

private fun topLevelObjects(json: String, arrayStart: Int): List<String> {
    val out = ArrayList<String>()
    var index = arrayStart + 1
    while (index < json.length) {
        val char = json[index]
        if (char == ']') break
        if (char == '{') {
            val end = matchObject(json, index)
            if (end < 0) break
            out += json.substring(index, end + 1)
            index = end + 1
        } else {
            index++
        }
    }
    return out
}

private fun matchObject(json: String, start: Int): Int {
    var depth = 0
    var inString = false
    var escaped = false
    for (index in start until json.length) {
        val char = json[index]
        if (inString) {
            if (escaped) escaped = false
            else if (char == '\\') escaped = true
            else if (char == '"') inString = false
            continue
        }
        when (char) {
            '"' -> inString = true
            '{' -> depth++
            '}' -> {
                depth--
                if (depth == 0) return index
            }
        }
    }
    return -1
}

private fun jsonString(obj: String, key: String): String {
    val raw = jsonRaw(obj, key) ?: return ""
    if (raw.length < 2 || raw.first() != '"') return ""
    return unescape(raw.substring(1, raw.length - 1))
}

private fun jsonScalar(obj: String, key: String): String {
    val raw = jsonRaw(obj, key) ?: return ""
    return if (raw.startsWith("\"")) unescape(raw.substring(1, raw.length - 1)) else raw
}

private fun jsonStringList(obj: String, key: String): List<String> {
    val raw = jsonRaw(obj, key) ?: return emptyList()
    if (!raw.startsWith("[")) return emptyList()
    val values = ArrayList<String>()
    var index = 1
    while (index < raw.length) {
        if (raw[index] == '"') {
            val end = matchString(raw, index)
            if (end < 0) break
            values += unescape(raw.substring(index + 1, end))
            index = end + 1
        } else {
            index++
        }
    }
    return values
}

private fun jsonRaw(obj: String, key: String): String? {
    val token = "\"$key\""
    var from = 0
    while (from < obj.length) {
        val at = obj.indexOf(token, from)
        if (at < 0) return null
        var index = at + token.length
        while (index < obj.length && obj[index].isWhitespace()) index++
        if (index >= obj.length || obj[index] != ':') {
            from = at + token.length
            continue
        }
        index++
        while (index < obj.length && obj[index].isWhitespace()) index++
        if (index >= obj.length) return null
        return when (obj[index]) {
            '"' -> {
                val end = matchString(obj, index)
                if (end < 0) null else obj.substring(index, end + 1)
            }
            '[' -> {
                val end = matchBracket(obj, index, '[', ']')
                if (end < 0) null else obj.substring(index, end + 1)
            }
            '{' -> {
                val end = matchObject(obj, index)
                if (end < 0) null else obj.substring(index, end + 1)
            }
            else -> {
                val end = obj.indexOfAny(charArrayOf(',', '}', ']'), index).let { if (it < 0) obj.length else it }
                obj.substring(index, end).trim()
            }
        }
    }
    return null
}

private fun matchString(json: String, start: Int): Int {
    var escaped = false
    for (index in start + 1 until json.length) {
        val char = json[index]
        if (escaped) escaped = false
        else if (char == '\\') escaped = true
        else if (char == '"') return index
    }
    return -1
}

private fun matchBracket(json: String, start: Int, open: Char, close: Char): Int {
    var depth = 0
    var inString = false
    var escaped = false
    for (index in start until json.length) {
        val char = json[index]
        if (inString) {
            if (escaped) escaped = false
            else if (char == '\\') escaped = true
            else if (char == '"') inString = false
            continue
        }
        when (char) {
            '"' -> inString = true
            open -> depth++
            close -> {
                depth--
                if (depth == 0) return index
            }
        }
    }
    return -1
}

private fun unescape(value: String): String = buildString(value.length) {
    var index = 0
    while (index < value.length) {
        val char = value[index]
        if (char != '\\' || index + 1 >= value.length) {
            append(char)
            index++
            continue
        }
        when (val next = value[index + 1]) {
            'n' -> append('\n')
            't' -> append('\t')
            'u' -> if (index + 5 < value.length) {
                val hex = value.substring(index + 2, index + 6)
                append(hex.toIntOrNull(16)?.toChar() ?: '?')
                index += 6
                continue
            } else {
                append(next)
            }
            else -> append(next)
        }
        index += 2
    }
}
