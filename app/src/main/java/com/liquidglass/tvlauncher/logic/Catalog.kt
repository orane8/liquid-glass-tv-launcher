package com.liquidglass.tvlauncher.logic

import kotlin.math.roundToInt

enum class Art { Rain, Space, City, Nature, Corridor, Peaks, Ember, Ocean }

enum class Genre(val label: String) {
    Trending("Trending"),
    SciFi("Sci-Fi"),
    Thriller("Thriller"),
    Action("Action"),
    Hdr("4K HDR"),
}

data class TitleCard(
    val id: String,
    val name: String,
    val kind: String,
    val tags: Set<String>,
    val trending: Boolean,
    val hdr: Boolean,
    val meta: String,
    val synopsis: String,
    val art: Art,
    val ambient: Int,
    val kicker: String,
    val posterUri: String? = null,
    val backgroundUri: String? = null,
    val imdbId: String? = null,
    val deeplinkType: String = "movie",
    val intentUri: String? = null,
)

data class CwItem(
    val id: String,
    val title: String,
    val synopsis: String,
    val genreLine: String,
    val subtitle: String,
    val progress: Float,
    val source: String,
    val art: Art,
    val ambient: Int,
    val intentUri: String?,
    val watchNextId: Long?,
    val percentLabel: String,
    val providerPackage: String? = null,
    val programTable: String = "",
    val engagement: Long = 0L,
    val channelId: Long = -1L,
    val programType: Int = -1,
    val posterUri: String? = null,
    val backgroundUri: String? = null,
    val imdbId: String? = null,
    val logoUri: String? = null,
    val remainingMs: Long? = null,
)

fun filterTitles(items: List<TitleCard>, genre: Genre): List<TitleCard> = when (genre) {
    Genre.Trending -> items.filter { it.trending }
    Genre.SciFi -> items.filter { "Sci-Fi" in it.tags }
    Genre.Thriller -> items.filter { "Thriller" in it.tags }
    Genre.Action -> items.filter { "Action" in it.tags }
    Genre.Hdr -> items.filter { it.hdr }
}

private val ambients = intArrayOf(
    0x3AA8C4, 0xFFB054, 0x40C4C4, 0x487CFF, 0xC45CFF, 0x34D6A0, 0xFF9A4A, 0x7A8CFF,
)

fun artForTitle(title: String): Art {
    val values = Art.entries
    return values[(title.hashCode() and Int.MAX_VALUE) % values.size]
}

fun ambientForTitle(title: String): Int = ambients[(title.hashCode() and Int.MAX_VALUE) % ambients.size]

object Catalog {
    val nightAgent = cw(
        id = "feature:night-agent",
        title = "The Night Agent",
        synopsis = "One midnight call pulls a low-level FBI agent into a deadly conspiracy.",
        genreLine = "Action  ·  Thriller  ·  Drama  ·  TV-MA  ·  2025",
        subtitle = "S2 · E4 · 24m left",
        progress = 0.46f,
        source = "Netflix",
        art = Art.Rain,
        ambient = 0x3AA8C4,
        imdbId = "tt13918776",
    )

    val starterRow = listOf(
        cw(
            id = "cw:foundation",
            title = "Foundation",
            synopsis = "The fate of the galaxy hangs on a plan set in motion centuries ago.",
            genreLine = "Sci-Fi  ·  Drama  ·  TV-14  ·  2023",
            subtitle = "S2 · E4 · 18m left",
            progress = 0.62f,
            source = "Apple TV+",
            art = Art.Space,
            ambient = 0xFFB054,
            imdbId = "tt0804484",
        ),
        cw(
            id = "cw:slow-horses",
            title = "Slow Horses",
            synopsis = "A team of washed-up MI5 agents stumbles onto a conspiracy.",
            genreLine = "Spy  ·  Thriller  ·  Drama  ·  TV-MA  ·  2024",
            subtitle = "S4 · E2 · 31m left",
            progress = 0.38f,
            source = "Plex",
            art = Art.Corridor,
            ambient = 0x40C4C4,
            imdbId = "tt5875444",
        ),
        cw(
            id = "cw:night-manager",
            title = "The Night Manager",
            synopsis = "A hotel night manager is pulled back into a deadly world of arms dealing.",
            genreLine = "Thriller  ·  Drama  ·  TV-MA  ·  2026",
            subtitle = "S2 · E3 · 12m left",
            progress = 0.78f,
            source = "Prime Video",
            art = Art.City,
            ambient = 0x487CFF,
            imdbId = "tt1399664",
        ),
        cw(
            id = "cw:arcane",
            title = "Arcane",
            synopsis = "Two sisters find themselves on opposite sides of a brewing war.",
            genreLine = "Animation  ·  Action  ·  Fantasy  ·  TV-14  ·  2024",
            subtitle = "S2 · E5 · 27m left",
            progress = 0.24f,
            source = "Netflix",
            art = Art.Peaks,
            ambient = 0xC45CFF,
            imdbId = "tt11126994",
        ),
        cw(
            id = "cw:our-planet",
            title = "Our Planet II",
            synopsis = "Wildlife journeys across the planet's most extreme mountain habitats.",
            genreLine = "Documentary  ·  Nature  ·  TV-PG  ·  2023",
            subtitle = "E3 · Mountains · 41m left",
            progress = 0.15f,
            source = "YouTube",
            art = Art.Nature,
            ambient = 0x34D6A0,
            imdbId = "tt14688458",
        ),
    )

    val movies = listOf(
        movie("movie:dune-2", "Dune: Part Two", setOf("Sci-Fi", "Action"), true, true, "2024 · Sci-Fi · Adventure · 2h 46m · PG-13", "Paul Atreides unites with the Fremen to wage war on Arrakis.", Art.Space, 0x7A8CFF, "FEATURED · 4K HDR · DOLBY ATMOS"),
        movie("movie:oppenheimer", "Oppenheimer", setOf("Thriller"), true, true, "2023 · Drama · 3h 0m · R", "The story of the man who became death, the destroyer of worlds.", Art.Ember, 0xFF9A4A, "FEATURED · 4K HDR"),
        movie("movie:batman", "The Batman", setOf("Thriller", "Action"), true, true, "2022 · Thriller · 2h 56m · PG-13", "A vigilante uncovers corruption that reaches the top of Gotham.", Art.Corridor, 0x8AA0C0, "4K HDR"),
        movie("movie:spiderverse", "Across the Spider-Verse", setOf("Action"), true, true, "2023 · Animation · 2h 20m · PG", "Miles Morales catapults across the multiverse.", Art.Peaks, 0xFF5AD0, "4K"),
        movie("movie:avatar", "Avatar: The Way of Water", setOf("Sci-Fi", "Action"), true, true, "2022 · Sci-Fi · 3h 12m · PG-13", "The Sully family fights to stay together on Pandora.", Art.Ocean, 0x3EC8FF, "4K HDR"),
        movie("movie:dune", "Dune", setOf("Sci-Fi"), true, true, "2021 · Sci-Fi · 2h 35m · PG-13", "A gifted young man must travel to the most dangerous planet in the universe.", Art.Space, 0x6C7CFF, "4K HDR"),
        movie("movie:bladerunner", "Blade Runner 2049", setOf("Sci-Fi", "Thriller"), false, true, "2017 · Sci-Fi · 2h 44m · R", "A new blade runner unearths a long-buried secret.", Art.Ember, 0xE07A45, "4K HDR"),
        movie("movie:mad-max", "Mad Max: Fury Road", setOf("Action"), true, true, "2015 · Action · 2h 0m · R", "A desert chase becomes a fight for freedom.", Art.Ember, 0xFF7A3C, "4K HDR"),
        movie("movie:interstellar", "Interstellar", setOf("Sci-Fi"), true, true, "2014 · Sci-Fi · 2h 49m · PG-13", "Explorers travel through a wormhole in search of a new home.", Art.Space, 0x89B0FF, "4K HDR"),
        movie("movie:arrival", "Arrival", setOf("Sci-Fi", "Thriller"), false, false, "2016 · Sci-Fi · 1h 56m · PG-13", "A linguist is asked to communicate with a visiting spacecraft.", Art.Ocean, 0x67C8C0, "FEATURED"),
        movie("movie:wick", "John Wick: Chapter 4", setOf("Action", "Thriller"), true, true, "2023 · Action · 2h 49m · R", "John Wick faces the High Table one last time.", Art.Corridor, 0xD4B46A, "4K HDR"),
    )

    val shows = listOf(
        show("show:night-agent", "The Night Agent", setOf("Thriller", "Action"), true, true, "2025 · Thriller · TV-MA", "A low-level FBI agent answers a midnight call that rewrites his life.", Art.Rain, 0x3AA8C4, "FEATURED · 4K HDR"),
        show("show:foundation", "Foundation", setOf("Sci-Fi"), true, true, "2023 · Sci-Fi · TV-14", "A mathematician builds a plan to shorten a dark age.", Art.Space, 0xFFB054, "4K HDR"),
        show("show:slow-horses", "Slow Horses", setOf("Thriller"), true, false, "2024 · Thriller · TV-MA", "MI5's misfits keep stumbling into the real work.", Art.Corridor, 0x40C4C4, "FEATURED"),
        show("show:night-manager", "The Night Manager", setOf("Thriller"), true, true, "2026 · Thriller · TV-MA", "A hotel night manager returns to a world of arms deals.", Art.City, 0x487CFF, "4K HDR"),
        show("show:arcane", "Arcane", setOf("Action"), true, true, "2024 · Animation · TV-14", "Two sisters are pulled to opposite sides of a war.", Art.Peaks, 0xC45CFF, "4K HDR"),
        show("show:our-planet", "Our Planet II", setOf("Nature"), true, true, "2023 · Documentary · TV-PG", "Wildlife crosses the planet's most extreme habitats.", Art.Nature, 0x34D6A0, "4K HDR"),
        show("show:shogun", "Shogun", setOf("Action", "Thriller"), true, true, "2024 · Drama · TV-MA", "A shipwrecked sailor is drawn into a struggle for Japan.", Art.Ember, 0xE07040, "4K HDR"),
        show("show:fallout", "Fallout", setOf("Sci-Fi", "Action"), true, true, "2024 · Sci-Fi · TV-MA", "Survivors navigate the wasteland of a future Los Angeles.", Art.Ember, 0xC6D86A, "4K HDR"),
        show("show:silo", "Silo", setOf("Sci-Fi", "Thriller"), true, false, "2023 · Sci-Fi · TV-MA", "The last society lives underground, and the rules are a lie.", Art.Corridor, 0x8FB4C8, "FEATURED"),
        show("show:the-bear", "The Bear", setOf("Drama"), true, false, "2024 · Drama · TV-MA", "A fine-dining chef comes home to run the family sandwich shop.", Art.City, 0xF0C36A, "FEATURED"),
    )

    fun searchTitles(): List<SearchTitle> {
        val fromHubs = (movies + shows).map { SearchTitle(it.id, it.name, it.meta) }
        val fromRow = (listOf(nightAgent) + starterRow).map { SearchTitle(it.id, it.title, it.subtitle) }
        return fromHubs + fromRow
    }
}

private fun cw(
    id: String,
    title: String,
    synopsis: String,
    genreLine: String,
    subtitle: String,
    progress: Float,
    source: String,
    art: Art,
    ambient: Int,
    imdbId: String,
) = CwItem(
    id = id,
    title = title,
    synopsis = synopsis,
    genreLine = genreLine,
    subtitle = subtitle,
    progress = progress.coerceIn(0f, 1f),
    source = source,
    art = art,
    ambient = ambient,
    intentUri = null,
    watchNextId = null,
    percentLabel = "${(progress.coerceIn(0f, 1f) * 100).roundToInt()}% watched",
    imdbId = imdbId,
    posterUri = "https://images.metahub.space/poster/large/$imdbId/img",
    backgroundUri = "https://images.metahub.space/background/large/$imdbId/img",
    logoUri = "https://images.metahub.space/logo/medium/$imdbId/img",
)

private fun movie(
    id: String,
    name: String,
    tags: Set<String>,
    trending: Boolean,
    hdr: Boolean,
    meta: String,
    synopsis: String,
    art: Art,
    ambient: Int,
    kicker: String,
) = TitleCard(id, name, "Movie", tags, trending, hdr, meta, synopsis, art, ambient, kicker)

private fun show(
    id: String,
    name: String,
    tags: Set<String>,
    trending: Boolean,
    hdr: Boolean,
    meta: String,
    synopsis: String,
    art: Art,
    ambient: Int,
    kicker: String,
) = TitleCard(id, name, "Show", tags, trending, hdr, meta, synopsis, art, ambient, kicker)
