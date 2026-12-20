package com.liquidglass.tvlauncher

import com.liquidglass.tvlauncher.logic.BackPolicy
import com.liquidglass.tvlauncher.logic.BackResult
import com.liquidglass.tvlauncher.logic.Art
import com.liquidglass.tvlauncher.logic.Catalog
import com.liquidglass.tvlauncher.logic.CineLiveLaunch
import com.liquidglass.tvlauncher.logic.CineLiveLinks
import com.liquidglass.tvlauncher.logic.ArtFocusGate
import com.liquidglass.tvlauncher.logic.HeroArtKind
import com.liquidglass.tvlauncher.logic.heroArtSources
import com.liquidglass.tvlauncher.logic.highResBackdropUrl
import com.liquidglass.tvlauncher.logic.landscapeArtUrl
import com.liquidglass.tvlauncher.logic.HomeBackground
import com.liquidglass.tvlauncher.logic.UpNextQueue
import com.liquidglass.tvlauncher.logic.continueDeepLink
import com.liquidglass.tvlauncher.logic.exactTitleMatch
import com.liquidglass.tvlauncher.logic.homeMetaLine
import com.liquidglass.tvlauncher.logic.posterUrl
import com.liquidglass.tvlauncher.logic.CwItem
import com.liquidglass.tvlauncher.logic.Dir
import com.liquidglass.tvlauncher.logic.FocusNav
import com.liquidglass.tvlauncher.logic.FocusPos
import com.liquidglass.tvlauncher.logic.Genre
import com.liquidglass.tvlauncher.logic.GlassTheme
import com.liquidglass.tvlauncher.logic.HeroSync
import com.liquidglass.tvlauncher.logic.IdleTimeout
import com.liquidglass.tvlauncher.logic.NavContext
import com.liquidglass.tvlauncher.logic.Packages
import com.liquidglass.tvlauncher.logic.Pins
import com.liquidglass.tvlauncher.logic.Scene
import com.liquidglass.tvlauncher.logic.SearchHit
import com.liquidglass.tvlauncher.logic.SearchTitle
import com.liquidglass.tvlauncher.logic.FocusSlots
import com.liquidglass.tvlauncher.logic.Sounds
import com.liquidglass.tvlauncher.logic.SyncReport
import com.liquidglass.tvlauncher.logic.LocalPlay
import com.liquidglass.tvlauncher.logic.asContinue
import com.liquidglass.tvlauncher.logic.bumpLocalPlay
import com.liquidglass.tvlauncher.logic.decodeLocalPlays
import com.liquidglass.tvlauncher.logic.encodeLocalPlays
import com.liquidglass.tvlauncher.logic.LISTINGS_EMPTY
import com.liquidglass.tvlauncher.logic.LISTINGS_NEEDED
import com.liquidglass.tvlauncher.logic.channelBelongs
import com.liquidglass.tvlauncher.logic.chooseWatchRows
import com.liquidglass.tvlauncher.logic.fillContinue
import com.liquidglass.tvlauncher.logic.mergeRealContinue
import com.liquidglass.tvlauncher.logic.parseCinemeta
import com.liquidglass.tvlauncher.logic.FocusRoute
import com.liquidglass.tvlauncher.logic.TvFocusRouter
import com.liquidglass.tvlauncher.logic.DEFAULT_UPDATE_REPO
import com.liquidglass.tvlauncher.logic.GithubRelease
import com.liquidglass.tvlauncher.logic.HERO_MAX_H
import com.liquidglass.tvlauncher.logic.HERO_MAX_W
import com.liquidglass.tvlauncher.logic.POSTER_MAX_H
import com.liquidglass.tvlauncher.logic.POSTER_MAX_W
import com.liquidglass.tvlauncher.logic.CW_MAX_H
import com.liquidglass.tvlauncher.logic.CW_MAX_W
import com.liquidglass.tvlauncher.logic.UpdateSource
import com.liquidglass.tvlauncher.logic.BITMAP_CACHE_CAP
import com.liquidglass.tvlauncher.logic.CHOICE_FOCUS_SCALE
import com.liquidglass.tvlauncher.logic.CHOICE_FOCUS_STROKE
import com.liquidglass.tvlauncher.logic.CHOICE_FOCUS_STROKE_DP
import com.liquidglass.tvlauncher.logic.CHOICE_IDLE_FILL
import com.liquidglass.tvlauncher.logic.CHOICE_SELECTED_FILL
import com.liquidglass.tvlauncher.logic.CHOICE_SELECTED_TEXT
import com.liquidglass.tvlauncher.logic.HERO_PREVIEW_DEBOUNCE_MS
import com.liquidglass.tvlauncher.logic.HeroPreview
import com.liquidglass.tvlauncher.logic.POSTER_CARD_H_DP
import com.liquidglass.tvlauncher.logic.POSTER_CARD_W_DP
import com.liquidglass.tvlauncher.logic.bitmapCacheBytes
import com.liquidglass.tvlauncher.logic.choiceStyles
import com.liquidglass.tvlauncher.logic.crispPlan
import com.liquidglass.tvlauncher.logic.crispPosterUrl
import com.liquidglass.tvlauncher.logic.crispSample
import com.liquidglass.tvlauncher.logic.formatRuntime
import com.liquidglass.tvlauncher.logic.persistedChoiceIndex
import com.liquidglass.tvlauncher.logic.titleMeta
import com.liquidglass.tvlauncher.logic.cinemetaGenreUrl
import com.liquidglass.tvlauncher.logic.cinemetaUrl
import com.liquidglass.tvlauncher.logic.classifyUpdateSource
import com.liquidglass.tvlauncher.logic.inSampleSize
import com.liquidglass.tvlauncher.logic.isNewerVersion
import com.liquidglass.tvlauncher.logic.parseGithubRelease
import com.liquidglass.tvlauncher.logic.programBucket
import com.liquidglass.tvlauncher.logic.toCard
import com.liquidglass.tvlauncher.logic.mergeContinue
import com.liquidglass.tvlauncher.logic.parseTraktHistory
import com.liquidglass.tvlauncher.logic.selectForPlayer
import com.liquidglass.tvlauncher.logic.syncDialogMessage
import com.liquidglass.tvlauncher.logic.syncStatusLine
import com.liquidglass.tvlauncher.logic.Tab
import com.liquidglass.tvlauncher.logic.WallpaperPack
import com.liquidglass.tvlauncher.logic.WeatherJson
import com.liquidglass.tvlauncher.logic.Zone
import com.liquidglass.tvlauncher.logic.episodeSubtitle
import com.liquidglass.tvlauncher.logic.filterTitles
import com.liquidglass.tvlauncher.logic.progressFraction
import com.liquidglass.tvlauncher.logic.remainingLabel
import com.liquidglass.tvlauncher.logic.scenesFor
import com.liquidglass.tvlauncher.logic.search
import com.liquidglass.tvlauncher.logic.syncHero
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test
    fun homeWalksFromRowToDockAndBackWithoutTraps() {
        val ctx = NavContext(tab = Tab.Home, cwCount = 5, dockCount = 4)
        var pos = FocusPos(Zone.Row, 0)
        pos = FocusNav.move(ctx, pos, Dir.Right)
        assertEquals(FocusPos(Zone.Row, 1), pos)
        pos = FocusNav.move(ctx, pos, Dir.Down)
        assertEquals(FocusPos(Zone.Dock, 1), pos)
        pos = FocusNav.move(ctx, pos, Dir.Right)
        assertEquals(FocusPos(Zone.Dock, 2), pos)
        pos = FocusNav.move(ctx, pos, Dir.Right)
        pos = FocusNav.move(ctx, pos, Dir.Right)
        assertEquals(FocusPos(Zone.Dock, 3), pos)
        pos = FocusNav.move(ctx, pos, Dir.Up)
        assertEquals(Zone.Row, pos.zone)
        pos = FocusNav.move(ctx, FocusPos(Zone.Row, 0), Dir.Up)
        assertEquals(FocusPos(Zone.Hero, 0), pos)
        pos = FocusNav.move(ctx, pos, Dir.Right)
        assertEquals(FocusPos(Zone.Hero, 1), pos)
        pos = FocusNav.move(ctx, pos, Dir.Up)
        assertEquals(FocusPos(Zone.Nav, 0), pos)
        pos = FocusNav.move(ctx, pos, Dir.Right)
        assertEquals(1, pos.index)
    }

    @Test
    fun emptyContinueWatchingSkipsTheRow() {
        val ctx = NavContext(tab = Tab.Home, cwCount = 0, dockCount = 2)
        val down = FocusNav.move(ctx, FocusPos(Zone.Hero, 0), Dir.Down)
        assertEquals(FocusPos(Zone.Dock, 0), down)
        assertFalse(FocusNav.isLegal(ctx, FocusPos(Zone.Row, 0)))
    }

    @Test
    fun appsGridDoesNotWrapTheRightEdge() {
        val ctx = NavContext(tab = Tab.Apps, appCount = 7, appColumns = 5)
        val edge = FocusNav.move(ctx, FocusPos(Zone.Apps, 4), Dir.Right)
        assertEquals(4, edge.index)
        val nextRow = FocusNav.move(ctx, FocusPos(Zone.Apps, 0), Dir.Down)
        assertEquals(5, nextRow.index)
        val partial = FocusNav.move(ctx, FocusPos(Zone.Apps, 1), Dir.Down)
        assertEquals(6, partial.index)
        val up = FocusNav.move(ctx, FocusPos(Zone.Apps, 1), Dir.Up)
        assertEquals(FocusPos(Zone.Nav, FocusNav.tabIndex(Tab.Apps)), up)
    }

    @Test
    fun overlaysTakePriorityAndDrawerGridMoves() {
        val drawer = NavContext(drawerOpen = true)
        val right = FocusNav.move(drawer, FocusPos(Zone.Drawer, FocusNav.drawerIndex(2, 0)), Dir.Right)
        assertEquals(FocusNav.drawerIndex(2, 1), right.index)
        val down = FocusNav.move(drawer, FocusPos(Zone.Drawer, FocusNav.drawerIndex(3, 2)), Dir.Down)
        assertEquals(FocusNav.drawerIndex(4, 2), down.index)
        val search = NavContext(searchOpen = true, hitCount = 3, drawerOpen = true, quickOpen = true)
        val quick = FocusNav.move(search, FocusPos(Zone.Search, 0), Dir.Down)
        assertEquals(Zone.Quick, quick.zone)
    }

    @Test
    fun backPolicyOrder() {
        assertEquals(BackResult.Wake, BackPolicy.decide(Tab.Apps, Zone.Apps, true, true, true, true))
        assertEquals(BackResult.CloseQuick, BackPolicy.decide(Tab.Home, Zone.Row, true, true, true, false))
        assertEquals(BackResult.CloseSearch, BackPolicy.decide(Tab.Home, Zone.Nav, true, true, false, false))
        assertEquals(BackResult.CloseDrawer, BackPolicy.decide(Tab.Home, Zone.Nav, true, false, false, false))
        assertEquals(BackResult.GoHome, BackPolicy.decide(Tab.Movies, Zone.Genres, false, false, false, false))
        assertEquals(BackResult.ToNav, BackPolicy.decide(Tab.Home, Zone.Dock, false, false, false, false))
        assertEquals(BackResult.Exit, BackPolicy.decide(Tab.Home, Zone.Nav, false, false, false, false))
    }

    @Test
    fun heroStaysOnNightAgentUntilTheRowMoves() {
        val start = HeroSync(overrideIndex = null, armed = false)
        val entered = syncHero(start, FocusPos(Zone.Hero, 0), FocusPos(Zone.Row, 0), 5)
        assertNull(entered.overrideIndex)
        assertTrue(entered.armed)
        val moved = syncHero(entered, FocusPos(Zone.Row, 0), FocusPos(Zone.Row, 2), 5)
        assertEquals(2, moved.overrideIndex)
        val back = syncHero(moved, FocusPos(Zone.Dock, 0), FocusPos(Zone.Row, 1), 5)
        assertEquals(1, back.overrideIndex)
    }

    @Test
    fun weatherUrlAndParse() {
        assertTrue(WeatherJson.URL.contains("latitude=40.9126"))
        assertTrue(WeatherJson.URL.contains("longitude=-73.8371"))
        assertTrue(WeatherJson.URL.contains("temperature_unit=fahrenheit"))
        assertTrue(WeatherJson.URL.contains("America%2FNew_York"))
        val json = """
            {"current":{"temperature_2m":35.4,"weather_code":0},
             "daily":{"time":["2026-12-17","2026-12-18","2026-12-19"],
             "weather_code":[0,1,3],"temperature_2m_max":[42.2,44.4,39.1],
             "temperature_2m_min":[33.2,33.4,30.2]}}
        """.trimIndent()
        val parsed = WeatherJson.parse(json)!!
        assertEquals(35, parsed.tempF)
        assertEquals("Clear", parsed.condition)
        assertEquals(3, parsed.days.size)
        assertEquals("Thu", parsed.days[0].label)
        assertEquals(42, parsed.days[0].high)
        assertEquals(33, parsed.days[0].low)
        assertEquals("Mostly Clear", parsed.days[1].condition)
        assertNull(WeatherJson.parse("{}"))
    }

    @Test
    fun pinsPreferCineLiveThenFill() {
        val installed = listOf(
            "com.netflix.ninja",
            Packages.CINE_LIVE,
            "com.spotify.music",
            "com.example.extra",
        )
        val defaults = Pins.defaultPins(installed)
        assertEquals(Packages.CINE_LIVE, defaults.first())
        assertTrue("com.netflix.ninja" in defaults)
        val saved = Pins.resolveDock(installed, saved = listOf("com.spotify.music"), cineUnpinned = false)
        assertEquals(Packages.CINE_LIVE, saved.first())
        val unpinned = Pins.resolveDock(installed, saved = listOf("com.spotify.music"), cineUnpinned = true)
        assertFalse(Packages.CINE_LIVE in unpinned)
    }

    @Test
    fun pinsPlaceTizenTubeBesideCineLive() {
        val installed = listOf("com.netflix.ninja", "com.example.tizentube", Packages.CINE_LIVE, "org.smarttube.tv")
        val labels = mapOf("com.foo.player" to "TizenTube Next")
        assertTrue(Pins.isTizenTube("com.example.tizentube", ""))
        assertTrue(Pins.isTizenTube("org.smarttube.tv", ""))
        assertTrue(Pins.isTizenTube("com.cobalt.browser", "Browser"))
        assertTrue(Pins.isTizenTube("com.foo.player", labels.getValue("com.foo.player")))
        val defaults = Pins.defaultPins(
            listOf("com.cobalt.browser", "com.example.tizentube", Packages.CINE_LIVE),
            labels = mapOf("com.example.tizentube" to "TizenTube"),
        )
        assertEquals(Packages.CINE_LIVE, defaults[0])
        assertEquals("com.example.tizentube", defaults[1])
        val saved = Pins.resolveDock(
            installed,
            saved = listOf("com.netflix.ninja"),
            cineUnpinned = false,
            labels = mapOf("com.example.tizentube" to "TizenTube"),
            tizenUnpinned = false,
        )
        assertEquals(Packages.CINE_LIVE, saved[0])
        assertEquals("com.example.tizentube", saved[1])
        val hidden = Pins.resolveDock(
            installed,
            saved = listOf("com.netflix.ninja"),
            cineUnpinned = false,
            labels = mapOf("com.example.tizentube" to "TizenTube"),
            tizenUnpinned = true,
        )
        assertFalse(hidden.any { Pins.isTizenTube(it, "") })
    }

    @Test
    fun focusSlotsOnlyFlipThePreviousAndNextSlot() {
        val slots = FocusSlots()
        assertTrue(slots.isFocused(Zone.Row, 0))
        slots.select(Zone.Row, 2)
        assertFalse(slots.isFocused(Zone.Row, 0))
        assertTrue(slots.isFocused(Zone.Row, 2))
        assertFalse(slots.isFocused(Zone.Dock, 0))
        slots.select(Zone.Dock, 1)
        assertFalse(slots.isFocused(Zone.Row, 2))
        assertTrue(slots.isFocused(Zone.Dock, 1))
    }

    @Test
    fun syncStatusExplainsRestrictionAndCineLive() {
        assertEquals(
            "Watch Next Sync: Restricted by Android TV",
            syncStatusLine(SyncReport(restricted = true, cineCount = 0, total = 0)),
        )
        assertEquals(
            "Synced 3 items from CineLive",
            syncStatusLine(SyncReport(restricted = false, cineCount = 3, total = 4)),
        )
        assertEquals(
            "Synced 4 items",
            syncStatusLine(SyncReport(restricted = false, cineCount = 0, total = 4)),
        )
        assertEquals(
            "Watch Next Sync: No programs published yet",
            syncStatusLine(SyncReport(restricted = false, cineCount = 0, total = 0)),
        )
    }

    @Test
    fun searchOffersTitlesAppsAndCineLive() {
        val titles = listOf(SearchTitle("1", "Dune: Part Two", "2024"))
        val apps = listOf(com.liquidglass.tvlauncher.logic.AppRef("Netflix", "com.netflix.ninja"))
        val blank = search("", titles, apps)
        assertTrue(blank.first() is SearchHit.AppHit)
        val hits = search("dune", titles, apps)
        assertTrue(hits[0] is SearchHit.TitleHit)
        assertTrue(hits.any { it is SearchHit.CineLiveQuery })
    }

    @Test
    fun catalogFiltersAndStarterCardsLaunchCineLive() {
        assertEquals("The Night Agent", Catalog.nightAgent.title)
        assertTrue(Catalog.starterRow.all { it.intentUri == null })
        assertEquals(5, Catalog.starterRow.size)
        val hdr = filterTitles(Catalog.movies, Genre.Hdr)
        assertTrue(hdr.all { it.hdr })
        assertTrue(filterTitles(Catalog.movies, Genre.SciFi).any { it.name.startsWith("Dune") })
        assertEquals(5, Genre.entries.size)
        assertEquals(GlassTheme.Clear, GlassTheme.fromId(null))
        assertEquals(WallpaperPack.All, WallpaperPack.fromId("missing"))
        assertEquals(IdleTimeout.M5, IdleTimeout.fromId(null))
        assertEquals(IdleTimeout.Off, IdleTimeout.M5.next())
    }

    @Test
    fun labelsScenesAndSounds() {
        assertEquals("18m left", remainingLabel(20 * 60_000L, 2 * 60_000L))
        assertEquals(0.5f, progressFraction(10_000L, 5_000L))
        assertEquals("S2 · E4 · 12m left", episodeSubtitle("2", "e4", "12m left"))
        assertEquals(3, scenesFor(WallpaperPack.All).size)
        assertEquals(listOf(Scene.Nature), scenesFor(WallpaperPack.Nature))
        assertEquals(9, Sounds.all.size)
        assertFalse(Sounds.all.any { it.contains("ambient") || it.contains("loop") })
        assertEquals(13, FocusNav.DRAWER_COUNT)
    }

    @Test
    fun launchedTitlesJumpToTheFrontOfContinueWatching() {
        val first = LocalPlay("movie:dune", "Dune", "2021", "Desert", 0x112233, "Space", 10L)
        val second = LocalPlay("movie:wick", "John Wick", "2023", "Action", 0x332211, "Corridor", 20L)
        val bumped = bumpLocalPlay(listOf(first), second)
        assertEquals("John Wick", bumped[0].title)
        assertEquals("Dune", bumped[1].title)
        val again = bumpLocalPlay(bumped, first.copy(at = 30L))
        assertEquals("Dune", again[0].title)
        assertEquals(2, again.size)
        val decoded = decodeLocalPlays(encodeLocalPlays(again))
        assertEquals(again, decoded)
        val merged = mergeContinue(
            local = listOf(again[0].asContinue()),
            remote = listOf(again[1].asContinue(), again[0].asContinue()),
        )
        assertEquals(listOf("Dune", "John Wick"), merged.map { it.title })
    }

    @Test
    fun syncDialogTellsTheTruthAboutCineLive() {
        assertEquals(
            LISTINGS_NEEDED,
            syncDialogMessage(granted = false, count = 0, playerLabel = "CineLive", fromCineLive = true),
        )
        assertEquals(
            "Synced 4 items from CineLive!",
            syncDialogMessage(granted = true, count = 4, playerLabel = "CineLive", fromCineLive = true),
        )
        assertEquals(
            LISTINGS_EMPTY,
            syncDialogMessage(granted = true, count = 0, playerLabel = "CineLive", fromCineLive = true),
        )
        assertFalse(LISTINGS_NEEDED.contains("hides other apps"))
        assertFalse(LISTINGS_EMPTY.contains("hides other apps"))
        val netflix = CwItem(
            id = "other",
            title = "Other",
            synopsis = "",
            genreLine = "",
            subtitle = "",
            progress = 0f,
            source = "Netflix",
            art = com.liquidglass.tvlauncher.logic.Art.Space,
            ambient = 0,
            intentUri = null,
            watchNextId = null,
            percentLabel = "",
            providerPackage = "com.netflix.ninja",
        )
        val cineRow = netflix.copy(id = "cine", title = "Dune", source = "CineLive", providerPackage = "tv.onnliv.tv")
        assertEquals(listOf("Dune"), chooseWatchRows(listOf(cineRow, netflix), "tv.onnliv.tv").map { it.title })
        assertEquals(listOf("Other"), chooseWatchRows(listOf(netflix), "tv.onnliv.tv").map { it.title })
        assertTrue(channelBelongs("tv.onnliv.tv", "Continue Watching", "tv.onnliv.tv"))
        assertTrue(channelBelongs(null, "Continue Watching", "tv.onnliv.tv"))
        assertFalse(channelBelongs("com.netflix.ninja", "Continue Watching", "tv.onnliv.tv"))
        val cine = CwItem(
            id = "p1",
            title = "Dune",
            synopsis = "",
            genreLine = "",
            subtitle = "",
            progress = 0.2f,
            source = "CineLive",
            art = com.liquidglass.tvlauncher.logic.Art.Space,
            ambient = 1,
            intentUri = null,
            watchNextId = 3L,
            percentLabel = "",
            providerPackage = Packages.CINE_LIVE,
        )
        val other = cine.copy(id = "p2", title = "Other", source = "Netflix", providerPackage = "com.netflix.ninja")
        val picked = selectForPlayer(listOf(other, cine), Packages.CINE_LIVE, "CineLive")
        assertEquals(listOf("Dune"), picked.map { it.title })
    }

    @Test
    fun oneLaunchKeepsTheArtworkRowFull() {
        val arrival = Catalog.movies.first { it.name == "Arrival" }
        val launched = CwItem(
            id = arrival.id,
            title = arrival.name,
            synopsis = arrival.synopsis,
            genreLine = arrival.meta,
            subtitle = arrival.meta,
            progress = 0.12f,
            source = "Launched",
            art = arrival.art,
            ambient = arrival.ambient,
            intentUri = null,
            watchNextId = null,
            percentLabel = "Opened in player",
        )
        val row = fillContinue(listOf(launched), emptyList(), Catalog.starterRow, limit = 30)
        assertEquals(listOf("Arrival"), row.map { it.title })
        assertTrue(row.none { it.title == "Foundation" })
        val synced = (1..6).map { index ->
            launched.copy(
                id = "watch:$index",
                title = "Synced $index",
                intentUri = "intent://item/$index",
                engagement = index * 1000L,
                programTable = "watch",
            )
        }
        val real = fillContinue(emptyList(), synced, Catalog.starterRow, 30)
        assertEquals(6, real.size)
        assertEquals("Synced 6", real.first().title)
        assertTrue(real.none { it.id.startsWith("cw:") })
        val duplicate = synced.first().copy(id = "preview:1", programTable = "preview")
        val merged = mergeRealContinue(emptyList(), listOf(duplicate) + synced, 30)
        assertEquals(6, merged.size)
        assertEquals(0, merged.map { it.title.lowercase() }.distinct().size - merged.size)
    }

    @Test
    fun tvFocusRouterClampsBandsAndSkipsEmptyRows() {
        val home = intArrayOf(6, 3, 8, 5)
        val homeMemory = IntArray(TvFocusRouter.HOME_BANDS)
        homeMemory[TvFocusRouter.CONTINUE] = 3
        assertTrue(TvFocusRouter.route(TvFocusRouter.CONTINUE, 0, home, homeMemory, Dir.Left, 0) is FocusRoute.Consume)
        assertTrue(TvFocusRouter.route(TvFocusRouter.CONTINUE, 7, home, homeMemory, Dir.Right, 0) is FocusRoute.Consume)
        assertEquals(FocusRoute.Move(TvFocusRouter.CONTINUE, 2), TvFocusRouter.route(TvFocusRouter.CONTINUE, 1, home, homeMemory, Dir.Right, 0))
        assertEquals(FocusRoute.Move(TvFocusRouter.DOCK, 0), TvFocusRouter.route(TvFocusRouter.CONTINUE, 1, home, homeMemory, Dir.Down, 0))
        assertTrue(TvFocusRouter.route(TvFocusRouter.DOCK, 4, home, homeMemory, Dir.Down, 0) is FocusRoute.Consume)
        assertEquals(FocusRoute.Move(TvFocusRouter.NAV, 0), TvFocusRouter.route(TvFocusRouter.HERO, 2, home, homeMemory, Dir.Up, 0))
        assertTrue(TvFocusRouter.route(TvFocusRouter.NAV, 2, home, homeMemory, Dir.Up, 0) is FocusRoute.Consume)
        assertEquals(
            FocusRoute.Move(TvFocusRouter.CONTINUE, 3),
            TvFocusRouter.route(TvFocusRouter.HERO, 1, home, homeMemory, Dir.Down, 0),
        )

        val hub = intArrayOf(6, 10, 0, 8, 4, 0, 6)
        val hubMemory = IntArray(TvFocusRouter.HUB_BANDS)
        hubMemory[3] = 5
        assertEquals(FocusRoute.Move(3, 5), TvFocusRouter.route(1, 0, hub, hubMemory, Dir.Down, 1))
        assertEquals(FocusRoute.Move(0, 1), TvFocusRouter.route(1, 2, hub, hubMemory, Dir.Up, 1))
        assertEquals(FocusRoute.Move(1, 0), TvFocusRouter.route(3, 1, hub, hubMemory, Dir.Up, 2))
        assertTrue(TvFocusRouter.route(1, 0, hub, hubMemory, Dir.Left, 1) is FocusRoute.Consume)
        assertTrue(TvFocusRouter.route(6, 5, hub, hubMemory, Dir.Right, 2) is FocusRoute.Consume)
        assertTrue(TvFocusRouter.route(6, 0, hub, hubMemory, Dir.Down, 2) is FocusRoute.Consume)
        assertEquals(FocusRoute.Move(1, 4), TvFocusRouter.route(1, 3, hub, hubMemory, Dir.Right, 1))
        assertTrue(TvFocusRouter.hubBack(0, 10, 2) is TvFocusRouter.HubBack.Home)
        assertTrue(TvFocusRouter.hubBack(1, 10, 2) is TvFocusRouter.HubBack.Home)
        assertEquals(TvFocusRouter.HubBack.Row(4), TvFocusRouter.hubBack(4, 10, 4))
        assertTrue(TvFocusRouter.hubBack(5, 0, 0) is TvFocusRouter.HubBack.Nav)

        val top = TvFocusRouter.routeGrid(2, 12, 5, Dir.Up, 3)
        assertTrue(top.toNav)
        assertEquals(3, top.position)
        val lower = TvFocusRouter.routeGrid(6, 12, 5, Dir.Up, 3)
        assertFalse(lower.toNav)
        assertEquals(1, lower.position)
        assertTrue(TvFocusRouter.routeGrid(5, 12, 5, Dir.Left, 3).consumed)
        assertTrue(TvFocusRouter.routeGrid(4, 12, 5, Dir.Right, 3).consumed)
        assertTrue(TvFocusRouter.routeGrid(11, 12, 5, Dir.Right, 3).consumed)
    }

    @Test
    fun cinemetaCatalogParsesRealTitles() {
        val json = """
            {"metas":[
              {"id":"tt0816692","type":"movie","name":"Interstellar","releaseInfo":"2014","description":"A team travels through a wormhole.","poster":"https://images.example/poster.jpg","background":"https://images.example/bg.jpg","genres":["Adventure","Sci-Fi"],"imdbRating":"8.7"},
              {"id":"tt0903747","type":"series","name":"Breaking Bad","releaseInfo":"2008","description":"A chemistry teacher.","poster":"https://images.example/bb.jpg","genres":["Crime","Thriller"],"imdbRating":9.5}
            ]}
        """.trimIndent()
        val movies = parseCinemeta(json, "movie")
        assertEquals(2, movies.size)
        assertEquals("Interstellar", movies[0].name)
        assertEquals("https://images.example/poster.jpg", movies[0].poster)
        val card = movies[0].toCard()
        assertEquals("tt0816692", card.imdbId)
        assertEquals("movie", card.deeplinkType)
        assertTrue("Sci-Fi" in card.tags)
        assertTrue(cinemetaUrl("movie").endsWith("/catalog/movie/top.json"))
        assertTrue(cinemetaUrl("series", "the bear").contains("search=the%20bear.json"))
        assertEquals(
            "https://v3-cinemeta.strem.io/catalog/movie/top/genre=Sci-Fi.json",
            cinemetaGenreUrl("movie", "Sci-Fi"),
        )
        assertTrue(cinemetaGenreUrl("series", "Comedy").endsWith("/catalog/series/top/genre=Comedy.json"))
        assertTrue(cinemetaGenreUrl("movie", "Thriller").endsWith("/genre=Thriller.json"))
        assertTrue(cinemetaGenreUrl("movie", "Animation").endsWith("/catalog/movie/top/genre=Animation.json"))
        assertTrue(cinemetaGenreUrl("series", "Action").endsWith("/catalog/series/top/genre=Action.json"))
        assertEquals("movie", programBucket(0, "New Movies", 0f, 0L))
        assertEquals("show", programBucket(3, "Continue Watching", 0.2f, 10L).let { ignored ->
            programBucket(3, "Series", 0f, 0L)
        })
        assertEquals("continue", programBucket(0, "Continue Watching", 0.4f, 9L))
    }

    @Test
    fun traktHistoryParserReadsMoviesAndEpisodes() {
        val json = """
            [{"type":"movie","movie":{"title":"Arrival","year":2016}},
             {"type":"episode","episode":{"season":2,"number":4,"title":"The Counsel"},"show":{"title":"Foundation","year":2021}}]
        """.trimIndent()
        val picks = parseTraktHistory(json)
        assertEquals(listOf("Arrival", "Foundation"), picks.map { it.title })
        assertEquals("Movie · 2016", picks[0].subtitle)
        assertEquals("S2 · E4", picks[1].subtitle)
    }

    @Test
    fun sampleSizeKeepsPostersAndHeroesSmall() {
        assertEquals(1, inSampleSize(200, 100, POSTER_MAX_W, POSTER_MAX_H))
        assertEquals(4, inSampleSize(1920, 1080, POSTER_MAX_W, POSTER_MAX_H))
        assertEquals(4, inSampleSize(3840, 2160, HERO_MAX_W, HERO_MAX_H))
        assertTrue(1920 / inSampleSize(1920, 1080, POSTER_MAX_W, POSTER_MAX_H) <= POSTER_MAX_W)
        assertTrue(1080 / inSampleSize(1920, 1080, POSTER_MAX_W, POSTER_MAX_H) <= POSTER_MAX_H)
        assertTrue(bitmapCacheBytes() <= BITMAP_CACHE_CAP)
        assertEquals(minOf(BITMAP_CACHE_CAP, (Runtime.getRuntime().maxMemory() / 8).toInt()), bitmapCacheBytes())
    }

    @Test
    fun githubReleaseParserAndVersionCompare() {
        val json = """
            {"tag_name":"v0.10","assets":[
              {"name":"notes.txt","browser_download_url":"https://example.com/notes.txt"},
              {"name":"LiquidGlass.apk","browser_download_url":"https://example.com/LiquidGlass.apk"}
            ]}
        """.trimIndent()
        assertEquals(GithubRelease("v0.10", "https://example.com/LiquidGlass.apk"), parseGithubRelease(json))
        assertTrue(isNewerVersion("v0.10", "0.9"))
        assertTrue(isNewerVersion("v1.0", "0.9"))
        assertFalse(isNewerVersion("v0.9", "0.9"))
        assertFalse(isNewerVersion("v0.8", "0.9"))
        assertEquals(
            UpdateSource.Github("orane8", "liquid-glass-tv-launcher"),
            classifyUpdateSource(DEFAULT_UPDATE_REPO),
        )
        assertEquals(
            UpdateSource.Github("orane8", "liquid-glass-tv-launcher"),
            classifyUpdateSource("https://github.com/orane8/liquid-glass-tv-launcher"),
        )
        assertTrue(classifyUpdateSource("https://example.com/app.apk") is UpdateSource.Direct)
    }

    @Test
    fun controlCenterSelectionFollowsPersistedThemeAndWallpaper() {
        val themes = GlassTheme.entries.map { it.id }
        val packs = WallpaperPack.entries.map { it.id }
        assertEquals(0, persistedChoiceIndex(themes, null))
        assertEquals(GlassTheme.Warm.ordinal, persistedChoiceIndex(themes, "warm"))
        assertEquals(GlassTheme.Obsidian.ordinal, persistedChoiceIndex(themes, "obsidian"))
        assertEquals(WallpaperPack.City.ordinal, persistedChoiceIndex(packs, "city"))
        assertEquals(WallpaperPack.Nature.ordinal, persistedChoiceIndex(packs, "nature"))
        assertEquals(WallpaperPack.Space.ordinal, persistedChoiceIndex(packs, "space"))
        assertEquals(0, persistedChoiceIndex(packs, "all"))
        val styles = choiceStyles(GlassTheme.entries.map { it.label }, persistedChoiceIndex(themes, "warm"))
        assertEquals("✓  Warm Cinema", styles[2].label)
        assertEquals(CHOICE_SELECTED_FILL, styles[2].fill)
        assertEquals(CHOICE_SELECTED_TEXT, styles[2].textColor)
        assertTrue(styles[2].selected)
        assertEquals("Clear Glass", styles[0].label)
        assertEquals(CHOICE_IDLE_FILL, styles[0].fill)
        assertFalse(styles[0].selected)
        assertFalse(styles[1].selected)
        assertEquals(0xFF67E8F9.toInt(), CHOICE_FOCUS_STROKE)
        assertEquals(2.5f, CHOICE_FOCUS_STROKE_DP)
        assertEquals(1.03f, CHOICE_FOCUS_SCALE)
        assertTrue(CHOICE_FOCUS_STROKE != CHOICE_SELECTED_FILL)
    }

    @Test
    fun postersStayCrispTwoByThreeWithoutUpscale() {
        assertEquals(132, POSTER_CARD_W_DP)
        assertEquals(198, POSTER_CARD_H_DP)
        assertEquals(POSTER_CARD_H_DP * 2, POSTER_CARD_W_DP * 3)
        assertEquals(POSTER_MAX_H * 2, POSTER_MAX_W * 3)
        assertEquals(500, POSTER_MAX_W)
        assertEquals(750, POSTER_MAX_H)
        assertEquals(780, CW_MAX_W)
        assertEquals(439, CW_MAX_H)
        assertEquals(1280, HERO_MAX_W)
        assertEquals(720, HERO_MAX_H)
        val sharp = crispPlan(2000, 3000, POSTER_MAX_W, POSTER_MAX_H)
        assertEquals(POSTER_MAX_W, sharp.outWidth)
        assertEquals(POSTER_MAX_H, sharp.outHeight)
        val small = crispPlan(200, 300, POSTER_MAX_W, POSTER_MAX_H)
        assertEquals(200, small.outWidth)
        assertEquals(300, small.outHeight)
        val hero = crispPlan(3840, 2160, HERO_MAX_W, HERO_MAX_H)
        assertEquals(HERO_MAX_W, hero.outWidth)
        assertEquals(HERO_MAX_H, hero.outHeight)
        val sample = crispSample(1920, 2880, POSTER_MAX_W, POSTER_MAX_H)
        assertTrue(1920 / sample >= POSTER_MAX_W)
        assertTrue(2880 / sample >= POSTER_MAX_H)
        assertEquals("2h 35m", formatRuntime("155 min"))
        assertEquals(
            "2021 · Action · Adventure · IMDb 8.0 · 2h 35m",
            titleMeta("2021", listOf("Action", "Adventure", "Drama"), "8.0", "155 min"),
        )
        assertEquals(
            "https://images.metahub.space/poster/large/tt0816692/img",
            crispPosterUrl("https://images.metahub.space/poster/medium/tt0816692/img"),
        )
    }

    @Test
    fun heroPreviewDebounceCollapsesRapidFocus() {
        assertEquals(180L, HERO_PREVIEW_DEBOUNCE_MS)
        val hero = HeroPreview()
        hero.focus("a", 0)
        hero.focus("b", 50)
        hero.focus("c", 100)
        assertFalse(hero.tick(100))
        assertFalse(hero.tick(279))
        assertTrue(hero.tick(280))
        assertEquals("c", hero.shownId)
        assertEquals(1, hero.loads)
        hero.focus("d", 300)
        assertFalse(hero.tick(479))
        assertTrue(hero.tick(480))
        assertEquals("d", hero.shownId)
        assertEquals(2, hero.loads)
        hero.focus("d", 500)
        assertFalse(hero.tick(800))
        assertEquals(2, hero.loads)
    }

    @Test
    fun cineLiveDeepLinkUsesTypeThenIdAndPrefersContentId() {
        assertEquals("nuvio://detail/movie/tt1160419", CineLiveLinks.nuvioDetail("tt1160419", "movie"))
        assertEquals("nuvio://detail/series/tt0944947", CineLiveLinks.nuvioDetail("tt0944947", "series"))
        assertEquals("nuvio://detail/series/tt0944947", CineLiveLinks.nuvioDetail("tt0944947", "show"))
        assertEquals("stremio:///detail/movie/tt1160419", CineLiveLinks.stremioDetail("tt1160419", "movie"))
        assertEquals("stremio:///detail/series/tt0944947", CineLiveLinks.stremioDetail("tt0944947", "series"))
        val stored = "intent://play#Intent;package=com.netflix.ninja;end"
        val watching = CwItem(
            id = "watch-next-row",
            title = "Dune",
            synopsis = "Spice.",
            genreLine = "Movie",
            subtitle = "2021",
            progress = 0.4f,
            source = "CineLive",
            art = Art.Ocean,
            ambient = 0x112233,
            intentUri = stored,
            watchNextId = 9L,
            percentLabel = "40%",
        )
        assertEquals(CineLiveLaunch.ExactIntent(stored), CineLiveLinks.plan(watching.intentUri, watching.id, "movie"))
        val withId = CineLiveLinks.plan(stored, "tt1160419", "movie", stream = true, subtitle = "S2 · E4 · 12m left")
        val direct = withId as CineLiveLaunch.Direct
        assertEquals("tt1160419", direct.itemId)
        assertEquals("movie", direct.contentType)
        assertTrue(direct.stream)
        assertEquals("nuvio://detail/movie/tt1160419", direct.nuvio)
        assertEquals(2, direct.season)
        assertEquals(4, direct.episode)
        val details = CineLiveLinks.plan(stored, "cinemeta:series:tt0944947", "series", stream = false)
        val detail = details as CineLiveLaunch.Direct
        assertFalse(detail.stream)
        assertEquals("series", detail.contentType)
        assertEquals("nuvio://detail/series/tt0944947", detail.nuvio)
        assertEquals("2026 · Drama · Romance", homeMetaLine("Drama · Romance · 2026", "Launched"))
        assertEquals("2025 · Action · Thriller", homeMetaLine("Launched · 2025 · Action · Thriller", "Launched · 2025 · Action · Thriller"))
    }

    @Test
    fun hoverArtworkUsesRealBackdropThenOwnPosterNeverSynthetic() {
        val full = heroArtSources(
            "https://images.example/bg.jpg",
            "https://images.example/poster.jpg",
            "tt0816692",
        )
        assertEquals(
            listOf(
                "https://images.example/bg.jpg",
                "https://images.metahub.space/background/large/tt0816692/img",
                "https://images.metahub.space/background/medium/tt0816692/img",
                "https://images.example/poster.jpg",
                "https://images.metahub.space/poster/large/tt0816692/img",
            ),
            full.map { it.url },
        )
        assertEquals(HeroArtKind.BACKDROP, full[0].kind)
        assertEquals(HeroArtKind.BACKDROP, full[2].kind)
        assertEquals(HeroArtKind.POSTER, full[3].kind)
        assertEquals(HeroArtKind.POSTER, full[4].kind)

        val missingBackdrop = heroArtSources("  ", "https://cdn.example/p.jpg", "cinemeta:movie:tt0903747")
        assertEquals("https://images.metahub.space/background/large/tt0903747/img", missingBackdrop[0].url)
        assertEquals("https://images.metahub.space/background/medium/tt0903747/img", missingBackdrop[1].url)
        assertEquals("https://cdn.example/p.jpg", missingBackdrop[2].url)
        assertEquals(HeroArtKind.POSTER, missingBackdrop[2].kind)
        assertEquals("https://images.metahub.space/poster/large/tt0903747/img", missingBackdrop[3].url)

        val watchNext = heroArtSources("content://tv/watch_next/12", "content://tv/watch_next/12/poster", "tt0816692")
        assertEquals("https://images.metahub.space/background/large/tt0816692/img", watchNext.first().url)
        assertEquals(HeroArtKind.BACKDROP, watchNext.first().kind)
        assertTrue(watchNext.any { it.url == "content://tv/watch_next/12" })
        assertEquals(
            "https://image.tmdb.org/t/p/w1280/abc.jpg",
            highResBackdropUrl("https://image.tmdb.org/t/p/w300/abc.jpg", "w1280"),
        )
        assertEquals(
            "https://images.metahub.space/background/large/tt0816692/img",
            landscapeArtUrl("content://tv/watch_next/12", null, "tt0816692"),
        )
        val played = LocalPlay(
            "local:wildwood", "Wildwood", "2026", "Forest", 0x112233, "Nature", 40L,
            "https://cdn.example/wildwood.jpg", "https://cdn.example/wildwood-bg.jpg", "tt1234567",
        )
        val restored = decodeLocalPlays(encodeLocalPlays(listOf(played))).single().asContinue()
        assertEquals("https://cdn.example/wildwood-bg.jpg", restored.backgroundUri)
        assertEquals("https://cdn.example/wildwood.jpg", restored.posterUri)
        assertEquals("tt1234567", restored.imdbId)
        assertEquals(
            "https://cdn.example/wildwood-bg.jpg",
            heroArtSources(restored.backgroundUri, restored.posterUri, restored.imdbId).first().url,
        )

        val posterOnly = heroArtSources(null, "https://cdn.example/only.jpg", "feature:night-agent")
        assertEquals(1, posterOnly.size)
        assertEquals(HeroArtKind.POSTER, posterOnly[0].kind)
        assertTrue(heroArtSources(null, "", "feature:night-agent").isEmpty())
        assertEquals("https://cdn.example/only.jpg", posterUrl("https://cdn.example/only.jpg", null))
        assertEquals(
            "https://images.metahub.space/poster/large/tt0816692/img",
            posterUrl(null, "tt0816692"),
        )
        val joined = full.joinToString(" ") { it.url }
        assertFalse(joined.contains("wp_"))
        assertFalse(joined.contains("drawable"))
        assertFalse(joined.contains("thumb_"))

        val card = parseCinemeta(
            """{"metas":[{"id":"tt0903747","type":"series","name":"Breaking Bad","poster":"https://images.example/bb.jpg","background":""}]}""",
            "series",
        ).first().toCard()
        assertEquals(null, card.backgroundUri)
        assertEquals("https://images.example/bb.jpg", card.posterUri)
        val resolved = heroArtSources(card.backgroundUri, card.posterUri, card.imdbId)
        assertEquals(HeroArtKind.BACKDROP, resolved.first().kind)
        assertTrue(resolved.any { it.kind == HeroArtKind.POSTER && it.url == "https://images.example/bb.jpg" })
        assertTrue(resolved.none { it.url.contains("wp_") || it.url.contains("thumb_") })
    }

    @Test
    fun upNextSelectionKeepsOrderAndLaunchesTheFocusedCard() {
        val queue = UpNextQueue()
        val row = Catalog.starterRow
        queue.replace(row)
        val before = queue.ids()
        assertEquals(row.take(4).map { it.id }, before)
        for (index in before.indices) {
            val selected = queue.select(index)
            assertEquals(before, queue.ids())
            assertEquals(row[index].id, selected?.id)
            assertEquals(row[index].title, queue.itemAt(index)?.title)
            val launch = continueDeepLink(queue.itemAt(index)!!) as CineLiveLaunch.Direct
            assertEquals(row[index].imdbId, launch.itemId)
            assertEquals("series", launch.contentType)
            assertEquals("nuvio://detail/series/${row[index].imdbId}", launch.nuvio)
        }
        queue.replace(row)
        assertEquals(before, queue.ids())
        assertEquals(3, queue.selectedIndex)
        assertTrue(exactTitleMatch("Foundation", "foundation"))
        assertFalse(exactTitleMatch("Foundation", "Foundation and Empire"))
    }

    @Test
    fun rapidHoverIgnoresStaleArtwork() {
        val gate = ArtFocusGate()
        val first = gate.begin("tt0816692")
        val second = gate.begin("tt0903747")
        val third = gate.begin("tt1160419")
        assertFalse(gate.current("tt0816692", first))
        assertFalse(gate.current("tt0903747", second))
        assertFalse(gate.current("tt0816692", third))
        assertTrue(gate.current("tt1160419", third))
        assertFalse(gate.current("tt1160419", second))
    }
}
