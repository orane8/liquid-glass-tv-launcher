package com.liquidglass.tvlauncher.logic

/** How a title should be handed to CineLive. */
sealed class CineLiveLaunch {
    data class ExactIntent(val uri: String) : CineLiveLaunch()
    data class Direct(
        val itemId: String,
        val contentType: String,
        val stream: Boolean,
        val nuvio: String,
        val stremio: String,
        val season: Int? = null,
        val episode: Int? = null,
    ) : CineLiveLaunch()
    data object PlayerHome : CineLiveLaunch()
}

data class EpisodeHint(val season: Int?, val episode: Int?)

object CineLiveLinks {
    fun mediaType(kind: String?): String {
        val value = kind?.trim()?.lowercase().orEmpty()
        return if (value == "series" || value == "show" || value == "tv") "series" else "movie"
    }

    /** CineLive reads segment 0 as type and segment 1 as the id. */
    fun nuvioDetail(itemId: String, kind: String?): String {
        val type = mediaType(kind)
        return "nuvio://detail/$type/${encodePath(itemId)}"
    }

    fun stremioDetail(itemId: String, kind: String?): String {
        val type = mediaType(kind)
        return "stremio:///detail/$type/${encodePath(itemId)}"
    }

    /**
     * A real content id wins, even when Watch Next also stored an intent.
     * The stored intent is used only when no id can be extracted.
     */
    fun plan(
        intentUri: String?,
        itemId: String?,
        kind: String?,
        stream: Boolean = true,
        subtitle: String? = null,
    ): CineLiveLaunch {
        val id = imdbKey(itemId, null)
        if (id != null) {
            val hint = episodeHint(subtitle.orEmpty())
            return CineLiveLaunch.Direct(
                itemId = id,
                contentType = mediaType(kind),
                stream = stream,
                nuvio = nuvioDetail(id, kind),
                stremio = stremioDetail(id, kind),
                season = hint.season,
                episode = hint.episode,
            )
        }
        val stored = intentUri?.trim().orEmpty()
        if (stored.isNotEmpty()) return CineLiveLaunch.ExactIntent(stored)
        return CineLiveLaunch.PlayerHome
    }
}

fun imdbKey(id: String?, explicit: String? = null): String? {
    val direct = explicit?.trim().orEmpty()
    if (direct.startsWith("tt") && direct.none { it.isWhitespace() }) return direct
    return Regex("""tt\d{5,}""").find(id.orEmpty())?.value
}

fun watchMediaType(id: String, programType: Int): String = when (programType) {
    TYPE_TV_SERIES, TYPE_TV_SEASON, TYPE_TV_EPISODE -> "series"
    else -> if (":series:" in id) "series" else "movie"
}

fun episodeHint(subtitle: String): EpisodeHint {
    val season = Regex("""(?i)\bS(\d{1,3})\b""").find(subtitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
    val episode = Regex("""(?i)\bE(\d{1,4})\b""").find(subtitle)?.groupValues?.getOrNull(1)?.toIntOrNull()
    return EpisodeHint(season, episode)
}

/** One hero line, year first, with source stickers such as Launched removed. */
fun homeMetaLine(genreLine: String, subtitle: String): String {
    fun tokens(value: String) = value.split('·').map { it.trim() }.filter { part ->
        val key = part.lowercase()
        part.isNotEmpty() && key != "launched" && key != "cinelive" && key != "opened in player"
    }
    val chosen = tokens(genreLine).ifEmpty { tokens(subtitle) }
    val year = chosen.find { it.length == 4 && it.all(Char::isDigit) }
    val rest = chosen.filter { it != year }
    return (listOfNotNull(year) + rest).joinToString(" · ")
}

private fun encodePath(value: String): String = buildString(value.length) {
    for (byte in value.toByteArray(Charsets.UTF_8)) {
        val code = byte.toInt() and 0xFF
        val ch = code.toChar()
        if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '-' || ch == '_' || ch == '.' || ch == '~') {
            append(ch)
        } else {
            append('%')
            append("0123456789ABCDEF"[code shr 4])
            append("0123456789ABCDEF"[code and 0xF])
        }
    }
}
