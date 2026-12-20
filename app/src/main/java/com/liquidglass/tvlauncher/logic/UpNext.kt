package com.liquidglass.tvlauncher.logic

/**
 * Home Up Next is a fixed window. Selecting or previewing a card changes
 * [selectedIndex] only. The card order and ids stay put.
 */
class UpNextQueue(private val limit: Int = 4) {
    private val items = ArrayList<CwItem>()
    var selectedIndex: Int = 0
        private set

    fun snapshot(): List<CwItem> = items.toList()

    fun ids(): List<String> = items.map { it.id }

    fun itemAt(index: Int): CwItem? = items.getOrNull(index)

    fun replace(next: List<CwItem>): Boolean {
        val shown = next.take(limit)
        val sameOrder = items.map { it.id } == shown.map { it.id }
        items.clear()
        items.addAll(shown)
        if (items.isEmpty()) selectedIndex = 0
        else selectedIndex = selectedIndex.coerceIn(0, items.lastIndex)
        return !sameOrder
    }

    fun select(index: Int): CwItem? {
        if (index !in items.indices) return null
        selectedIndex = index
        return items[index]
    }

    fun selectId(id: String): CwItem? {
        val index = items.indexOfFirst { it.id == id }
        return if (index < 0) null else select(index)
    }
}

fun continueMediaType(item: CwItem): String {
    when (item.programType) {
        TYPE_TV_SERIES, TYPE_TV_SEASON, TYPE_TV_EPISODE -> return "series"
        TYPE_MOVIE -> return "movie"
    }
    val id = item.id.lowercase()
    if (":series:" in id || id.startsWith("series:") || "show:" in id) return "series"
    if (episodeHint(item.subtitle).season != null || episodeHint(item.genreLine).season != null) return "series"
    return "movie"
}

fun continueDeepLink(item: CwItem, stream: Boolean = true): CineLiveLaunch =
    CineLiveLinks.plan(
        item.intentUri,
        imdbKey(item.id, item.imdbId),
        continueMediaType(item),
        stream,
        item.subtitle,
    )

fun exactTitleMatch(query: String, candidate: String): Boolean =
    query.trim().equals(candidate.trim(), ignoreCase = true)
