package com.liquidglass.tvlauncher.logic

object Packages {
    const val SELF = "com.liquidglass.tvlauncher"
    const val CINE_LIVE = "tv.onnliv.tv"
    const val CINE_LIVE_ACTIVITY = "com.nuvio.tv.launcher.AppIconDefault"
    const val CINE_LIVE_MAIN = "com.nuvio.tv.MainActivity"
}

object Sounds {
    const val NAV_TICK = "nav_tick"
    const val NAV_ROW = "nav_row"
    const val SELECT = "select_launch"
    const val IDLE_ENTER = "idle_enter"
    const val IDLE_WAKE = "idle_wake"
    const val KEY_TAP = "key_tap"
    const val DRAWER_OPEN = "drawer_open"
    const val DRAWER_CLOSE = "drawer_close"
    const val TOGGLE = "toggle"
    val all = listOf(
        NAV_TICK, NAV_ROW, SELECT, IDLE_ENTER, IDLE_WAKE,
        KEY_TAP, DRAWER_OPEN, DRAWER_CLOSE, TOGGLE,
    )
}

enum class GlassTheme(val id: String, val label: String) {
    Clear("clear", "Clear Glass"),
    Obsidian("obsidian", "Midnight Glass"),
    Warm("warm", "Warm Cinema"),
    Aurora("aurora", "Aurora");

    companion object {
        fun fromId(id: String?): GlassTheme = entries.firstOrNull { it.id == id } ?: Clear
    }
}

enum class HomeBackground(val id: String, val label: String) {
    Scenic("scenic", "Crisp 4K Scenic Wallpaper"),
    Mesh("mesh", "Adaptive Color Mesh"),
    Oled("oled", "Deep OLED Obsidian"),
    Show("show", "Sharp Dimmed Show Backdrop");

    companion object {
        fun fromId(id: String?): HomeBackground = entries.firstOrNull { it.id == id } ?: Scenic
    }
}

enum class WallpaperPack(val id: String, val label: String) {
    All("all", "All Packs"),
    Nature("nature", "Nature"),
    City("city", "City Skylines"),
    Space("space", "Space");

    companion object {
        fun fromId(id: String?): WallpaperPack = entries.firstOrNull { it.id == id } ?: All
    }
}

enum class Scene(
    val drawable: String,
    val pack: WallpaperPack,
    val pill: String,
    val credit: String,
) {
    Nature(
        "wp_nature",
        WallpaperPack.Nature,
        "Pack: Nature · Dolomites, Italy",
        "Eric Kilby · CC BY-SA 2.0",
    ),
    City(
        "wp_city",
        WallpaperPack.City,
        "Pack: City Skylines · New York",
        "Superbass · CC BY-SA 4.0",
    ),
    Space(
        "wp_space",
        WallpaperPack.Space,
        "Pack: Space · La Silla, Chile",
        "ESO/H. Dahle · CC BY 4.0",
    ),
}

fun scenesFor(pack: WallpaperPack): List<Scene> = when (pack) {
    WallpaperPack.All -> Scene.entries
    WallpaperPack.Nature -> listOf(Scene.Nature)
    WallpaperPack.City -> listOf(Scene.City)
    WallpaperPack.Space -> listOf(Scene.Space)
}

enum class IdleTimeout(val id: String, val label: String, val millis: Long?) {
    S30("30s", "30s", 30_000L),
    M1("1m", "1m", 60_000L),
    M2("2m", "2m", 120_000L),
    M5("5m", "5m", 300_000L),
    Off("off", "Off", null);

    fun next(): IdleTimeout = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: String?): IdleTimeout = entries.firstOrNull { it.id == id } ?: M5
    }
}

enum class QuickKind(val label: String) {
    Resume("Resume"),
    CineLive("Open in CineLive"),
    Remove("Remove from row"),
}

object Pins {
    val families: List<List<String>> = listOf(
        listOf(Packages.CINE_LIVE),
        listOf("com.google.android.youtube.tv", "com.google.android.youtube"),
        listOf("com.netflix.ninja", "com.netflix.mediaclient"),
        listOf("com.plexapp.android"),
        listOf("com.stremio.tv", "com.stremio.one"),
        listOf(
            "com.amazon.amazonvideo.livingroom",
            "com.amazon.avod.thirdpartyclient",
            "com.amazon.amazonvideo",
        ),
        listOf("com.disney.disneyplus"),
        listOf("com.spotify.tv.android", "com.spotify.music"),
        listOf("com.android.tv.settings", "com.android.settings"),
    )

    fun isTizenTube(packageName: String, label: String = ""): Boolean = tizenRank(packageName, label) < 9

    fun tizenRank(packageName: String, label: String = ""): Int {
        val pkg = packageName.lowercase()
        val text = label.lowercase()
        return when {
            "tizentube" in pkg || "tizentube" in text -> 0
            "smarttube" in pkg || "smarttube" in text -> 1
            "cobalt" in pkg -> 2
            else -> 9
        }
    }

    private fun firstTizen(available: List<String>, labels: Map<String, String>): String? {
        return available
            .asSequence()
            .filter { isTizenTube(it, labels[it].orEmpty()) }
            .minByOrNull { tizenRank(it, labels[it].orEmpty()) }
    }

    fun isCineLive(packageName: String?, label: String = ""): Boolean {
        if (packageName == Packages.CINE_LIVE) return true
        val text = label.lowercase()
        return "cinelive" in text || "nuvio" in text
    }

    fun defaultPins(
        installedInOrder: List<String>,
        self: String = Packages.SELF,
        labels: Map<String, String> = emptyMap(),
    ): List<String> {
        val available = installedInOrder.filter { it != self }
        val have = available.toSet()
        val pins = mutableListOf<String>()
        val cine = available.firstOrNull { it == Packages.CINE_LIVE }
        if (cine != null) pins += cine
        val tizen = firstTizen(available, labels)
        if (tizen != null && tizen !in pins) pins += tizen
        for (family in families) {
            val hit = family.firstOrNull { it in have } ?: continue
            if (hit !in pins) pins += hit
        }
        for (pkg in available) {
            if (pins.size >= 9) break
            if (pkg !in pins) pins += pkg
        }
        return pins
    }

    fun resolveDock(
        installedInOrder: List<String>,
        saved: List<String>?,
        cineUnpinned: Boolean,
        self: String = Packages.SELF,
        labels: Map<String, String> = emptyMap(),
        tizenUnpinned: Boolean = false,
    ): List<String> {
        val available = installedInOrder.filter { it != self }
        val have = available.toSet()
        val base = (saved?.filter { it in have } ?: defaultPins(available, self, labels)).toMutableList()
        val tizen = firstTizen(available, labels)
        if (tizen != null && !tizenUnpinned && tizen !in base) {
            val afterCine = base.indexOf(Packages.CINE_LIVE)
            base.add(if (afterCine >= 0) afterCine + 1 else 0, tizen)
        }
        if (Packages.CINE_LIVE in have && !cineUnpinned && Packages.CINE_LIVE !in base) {
            base.add(0, Packages.CINE_LIVE)
        }
        return base.distinct()
    }
}

data class SyncReport(
    val restricted: Boolean,
    val cineCount: Int,
    val total: Int,
)

fun syncStatusLine(report: SyncReport): String = when {
    report.restricted -> "Watch Next Sync: Restricted by Android TV"
    report.cineCount > 0 -> "Synced ${report.cineCount} items from CineLive"
    report.total > 0 -> "Synced ${report.total} items"
    else -> "Watch Next Sync: No programs published yet"
}

const val READ_TV_LISTINGS = "android.permission.READ_TV_LISTINGS"

const val LISTINGS_NEEDED =
    "Grant TV Listings permission to sync CineLive's Watch Next & Continue Watching channel directly."

const val LISTINGS_EMPTY =
    "Permission granted — no items in CineLive's Watch Next/Channels yet (make sure Continue Watching channel is enabled in CineLive settings)."

fun syncDialogMessage(granted: Boolean, count: Int, playerLabel: String, fromCineLive: Boolean): String = when {
    !granted -> LISTINGS_NEEDED
    count > 0 && fromCineLive -> "Synced $count items from CineLive!"
    count > 0 -> "Synced $count items from $playerLabel!"
    fromCineLive || playerLabel.equals("CineLive", ignoreCase = true) -> LISTINGS_EMPTY
    else -> "Permission granted — no items in $playerLabel's Watch Next/Channels yet (make sure Continue Watching channel is enabled in $playerLabel settings)."
}

fun chooseWatchRows(rows: List<CwItem>, packageName: String): List<CwItem> {
    if (packageName.isBlank()) return rows
    val matched = rows.filter { matchesPlayer(it, packageName, "") }
    return if (matched.isNotEmpty()) matched else rows
}

fun channelBelongs(packageName: String?, displayName: String?, selectedPackage: String): Boolean {
    if (selectedPackage.isBlank()) return true
    if (packageName == selectedPackage) return true
    if (Pins.isCineLive(selectedPackage, "") && Pins.isCineLive(packageName, displayName.orEmpty())) return true
    val named = displayName?.contains("continue", ignoreCase = true) == true ||
        displayName?.contains("watch", ignoreCase = true) == true
    return named && Pins.isCineLive(selectedPackage, "") &&
        (packageName.isNullOrBlank() || Pins.isCineLive(packageName, displayName.orEmpty()))
}

data class LocalPlay(
    val id: String,
    val title: String,
    val meta: String,
    val synopsis: String,
    val ambient: Int,
    val art: String,
    val at: Long,
    val posterUri: String? = null,
    val backgroundUri: String? = null,
    val imdbId: String? = null,
    val logoUri: String? = null,
)

fun bumpLocalPlay(existing: List<LocalPlay>, play: LocalPlay, limit: Int = 12): List<LocalPlay> {
    val rest = existing.filter { it.id != play.id && !it.title.equals(play.title, ignoreCase = true) }
    return (listOf(play) + rest).take(limit)
}

fun encodeLocalPlays(items: List<LocalPlay>): String = items.joinToString("\n") { play ->
    listOf(
        play.id, play.title, play.meta, play.synopsis, play.ambient.toString(), play.art, play.at.toString(),
        play.posterUri.orEmpty(), play.backgroundUri.orEmpty(), play.imdbId.orEmpty(), play.logoUri.orEmpty(),
    ).joinToString("\u001f") { field -> field.replace('\n', ' ').replace('\u001f', ' ') }
}

fun decodeLocalPlays(raw: String): List<LocalPlay> = raw.lineSequence().mapNotNull { line ->
    if (line.isBlank()) return@mapNotNull null
    val parts = line.split('\u001f')
    if (parts.size < 7) return@mapNotNull null
    LocalPlay(
        id = parts[0],
        title = parts[1],
        meta = parts[2],
        synopsis = parts[3],
        ambient = parts[4].toIntOrNull() ?: 0x3AA8C4,
        art = parts[5],
        at = parts[6].toLongOrNull() ?: 0L,
        posterUri = parts.getOrNull(7)?.ifBlank { null },
        backgroundUri = parts.getOrNull(8)?.ifBlank { null },
        imdbId = parts.getOrNull(9)?.ifBlank { null },
        logoUri = parts.getOrNull(10)?.ifBlank { null },
    )
}.toList()

fun LocalPlay.asContinue(): CwItem = CwItem(
    id = id,
    title = title,
    synopsis = synopsis.ifBlank { meta },
    genreLine = meta,
    subtitle = meta,
    progress = 0f,
    source = "Launched",
    art = Art.entries.firstOrNull { it.name == art } ?: Art.Rain,
    ambient = ambient,
    intentUri = null,
    watchNextId = null,
    percentLabel = "Opened in player",
    providerPackage = null,
    programTable = "local",
    engagement = at,
    posterUri = posterUri,
    backgroundUri = backgroundUri,
    imdbId = imdbId ?: imdbKey(id),
    logoUri = logoUri ?: logoUrl(imdbId ?: imdbKey(id)),
)

fun CwItem.asTitle(kind: String): TitleCard = TitleCard(
    id = id,
    name = title,
    kind = if (kind == "series") "Show" else "Movie",
    tags = emptySet(),
    trending = true,
    hdr = false,
    meta = subtitle.ifBlank { source },
    synopsis = synopsis,
    art = art,
    ambient = ambient,
    kicker = source,
    posterUri = posterUri,
    backgroundUri = backgroundUri ?: posterUri,
    deeplinkType = kind,
    intentUri = intentUri,
)

fun mergeContinue(local: List<CwItem>, remote: List<CwItem>, limit: Int = 12): List<CwItem> {
    val remoteByTitle = LinkedHashMap<String, CwItem>()
    for (item in remote) remoteByTitle.putIfAbsent(item.title.lowercase(), item)
    val used = HashSet<String>()
    val out = ArrayList<CwItem>(limit)
    for (item in local) {
        val key = item.title.lowercase()
        if (!used.add(key)) continue
        val provider = remoteByTitle[key]
        out += if (provider != null && !provider.intentUri.isNullOrBlank()) provider else item
        if (out.size == limit) return out
    }
    for ((key, item) in remoteByTitle) {
        if (!used.add(key)) continue
        out += item
        if (out.size == limit) break
    }
    return out
}

fun matchesPlayer(item: CwItem, packageName: String, label: String): Boolean {
    if (packageName.isNotBlank() && item.providerPackage == packageName) return true
    if (Pins.isCineLive(packageName, label) && Pins.isCineLive(item.providerPackage, item.source)) return true
    if (label.isNotBlank() && item.source.contains(label, ignoreCase = true)) return true
    val uri = item.intentUri?.lowercase().orEmpty()
    return packageName.isNotBlank() && packageName.lowercase() in uri
}

fun selectForPlayer(items: List<CwItem>, packageName: String, label: String): List<CwItem> {
    if (packageName.isBlank()) return items
    return items.filter { matchesPlayer(it, packageName, label) }
}

const val CONTINUE_LIMIT = 30

/**
 * Real Continue Watching only. Starter cards are used when nothing has been
 * synced, launched, or returned by Trakt — never as padding behind real rows.
 */
fun fillContinue(
    launched: List<CwItem>,
    remote: List<CwItem>,
    starters: List<CwItem>,
    limit: Int = CONTINUE_LIMIT,
): List<CwItem> {
    val real = mergeRealContinue(launched, remote, limit)
    if (real.isNotEmpty()) return real
    return starters.take(limit)
}

fun mergeRealContinue(launched: List<CwItem>, remote: List<CwItem>, limit: Int = CONTINUE_LIMIT): List<CwItem> {
    val sorted = (launched + remote).sortedByDescending { it.engagement }
    val out = ArrayList<CwItem>(limit)
    for (item in sorted) {
        val index = out.indexOfFirst { sameContinue(it, item) }
        if (index >= 0) {
            val kept = out[index]
            val providerProgress = kept.programTable == "local" && item.programTable != "local" &&
                item.remainingMs != null
            if (providerProgress || (kept.intentUri.isNullOrBlank() && !item.intentUri.isNullOrBlank())) {
                out[index] = item.copy(
                    engagement = maxOf(kept.engagement, item.engagement),
                    imdbId = item.imdbId ?: kept.imdbId,
                    posterUri = item.posterUri ?: kept.posterUri,
                )
            }
            continue
        }
        if (out.size >= limit) continue
        out += item
    }
    return out
}

fun sameContinue(left: CwItem, right: CwItem): Boolean {
    val a = imdbKey(left.id,left.imdbId)
    val b = imdbKey(right.id,right.imdbId)
    if (a != null && b != null && a != b) return false
    val first = episodeHint(left.subtitle)
    val second = episodeHint(right.subtitle)
    if (first.season != null && second.season != null && first.season != second.season) return false
    if (first.episode != null && second.episode != null && first.episode != second.episode) return false
    if (a != null && a == b && first == second && (first.episode != null ||
            (continueMediaType(left) == "movie" && continueMediaType(right) == "movie"))) return true
    val leftUri = left.intentUri?.trim()?.lowercase().orEmpty()
    val rightUri = right.intentUri?.trim()?.lowercase().orEmpty()
    if (leftUri.isNotBlank() && leftUri == rightUri) return true
    if (!left.title.trim().equals(right.title.trim(), ignoreCase = true)) return false
    val leftSub = left.subtitle.substringBeforeLast(" · ", left.subtitle).takeIf { left.subtitle.endsWith("m left") }
        ?.trim() ?: left.subtitle.trim()
    val rightSub = right.subtitle.substringBeforeLast(" · ", right.subtitle).takeIf { right.subtitle.endsWith("m left") }
        ?.trim() ?: right.subtitle.trim()
    return leftSub.isBlank() || rightSub.isBlank() || leftSub.equals(rightSub, ignoreCase = true)
}

const val TYPE_MOVIE = 0
const val TYPE_TV_SERIES = 1
const val TYPE_TV_SEASON = 2
const val TYPE_TV_EPISODE = 3

fun programBucket(programType: Int, channelName: String?, progress: Float, engagement: Long): String {
    val name = channelName.orEmpty().lowercase()
    val continueName = "continue" in name || "watch" in name
    val movieName = "movie" in name
    val showName = "series" in name || "show" in name || "episode" in name
    if (continueName) return "continue"
    if (programType == TYPE_MOVIE || (movieName && programType !in TYPE_TV_SERIES..TYPE_TV_EPISODE)) return "movie"
    if (programType in TYPE_TV_SERIES..TYPE_TV_EPISODE || showName) return "show"
    if (progress > 0f || engagement > 0L) return "continue"
    return "continue"
}

data class TraktPick(val title: String, val subtitle: String, val kind: String)

fun parseTraktHistory(json: String): List<TraktPick> {
    val picks = ArrayList<TraktPick>()
    var index = 0
    while (index < json.length && picks.size < 12) {
        val typeAt = json.indexOf("\"type\"", index)
        if (typeAt < 0) break
        val slice = json.substring(typeAt, minOf(json.length, typeAt + 1400))
        val type = Regex(""""type"\s*:\s*"(\w+)"""").find(slice)?.groupValues?.getOrNull(1)
        when (type) {
            "movie" -> {
                val title = titleNear(slice, "\"movie\"") ?: titleNear(slice, "\"title\"")
                val year = Regex(""""year"\s*:\s*(\d{4})""").find(slice)?.groupValues?.getOrNull(1).orEmpty()
                if (!title.isNullOrBlank()) {
                    picks += TraktPick(title, if (year.isBlank()) "Movie" else "Movie · $year", "movie")
                }
            }
            "episode" -> {
                val show = titleNear(slice, "\"show\"")
                val season = Regex(""""season"\s*:\s*(\d+)""").find(slice)?.groupValues?.getOrNull(1)
                val number = Regex(""""number"\s*:\s*(\d+)""").find(slice)?.groupValues?.getOrNull(1)
                if (!show.isNullOrBlank()) {
                    val subtitle = if (season != null && number != null) "S$season · E$number" else "Episode"
                    picks += TraktPick(show, subtitle, "episode")
                }
            }
        }
        index = typeAt + 6
    }
    return picks.distinctBy { it.title.lowercase() }
}

private fun titleNear(slice: String, marker: String): String? {
    val at = slice.indexOf(marker)
    if (at < 0) return null
    val region = slice.substring(at, minOf(slice.length, at + 600))
    return Regex(""""title"\s*:\s*"([^"\\]+)"""").find(region)?.groupValues?.getOrNull(1)
}

data class SearchTitle(val id: String, val name: String, val meta: String)

data class AppRef(val label: String, val packageName: String)

sealed interface SearchHit {
    data class TitleHit(
        val id: String,
        val name: String,
        val meta: String,
        val posterUri: String? = null,
        val kind: String = "movie",
        val synopsis: String = "",
        val imdbId: String? = null,
    ) : SearchHit
    data class AppHit(val label: String, val packageName: String) : SearchHit
    data class CineLiveQuery(val query: String) : SearchHit
}

fun search(query: String, titles: List<SearchTitle>, apps: List<AppRef>): List<SearchHit> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) {
        return apps.take(8).map { SearchHit.AppHit(it.label, it.packageName) }
    }
    val needle = trimmed.lowercase()
    val titleHits = titles.asSequence()
        .filter { it.name.lowercase().contains(needle) }
        .sortedWith(compareBy({ if (it.name.lowercase().startsWith(needle)) 0 else 1 }, { it.name.lowercase() }))
        .distinctBy { it.name.lowercase() }
        .take(6)
        .map { SearchHit.TitleHit(it.id, it.name, it.meta) }
        .toList()
    val appHits = apps.asSequence()
        .filter { it.label.lowercase().contains(needle) }
        .distinctBy { it.packageName }
        .take(6)
        .map { SearchHit.AppHit(it.label, it.packageName) }
        .toList()
    return titleHits + SearchHit.CineLiveQuery(trimmed) + appHits
}

// Only the provider knows the playback position. A local launch is not progress.
fun remainingPlaybackMs(durationMs: Long, positionMs: Long): Long? =
    if (positionMs > 0 && durationMs > positionMs) durationMs - positionMs else null

fun remainingLabel(durationMs: Long, positionMs: Long): String? {
    if (durationMs <= 0L) return null
    val left = (durationMs - positionMs).coerceAtLeast(0L)
    val mins = ((left + 59_999L) / 60_000L).toInt()
    return if (mins <= 0) "Done" else "${mins}m left"
}

fun progressFraction(durationMs: Long, positionMs: Long): Float {
    if (durationMs <= 0L) return 0f
    return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

fun episodeSubtitle(season: String?, episode: String?, remaining: String?): String {
    fun part(prefix: Char, raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        return if (value[0].equals(prefix, ignoreCase = true)) value.uppercase() else "$prefix$value"
    }
    return listOfNotNull(part('S', season), part('E', episode), remaining?.takeIf { it.isNotBlank() })
        .joinToString(" · ")
}
