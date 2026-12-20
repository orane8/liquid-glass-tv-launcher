package com.liquidglass.tvlauncher.logic

enum class Tab { Home, Movies, Shows, Apps }

enum class Zone { Nav, Hero, Genres, Feature, Row, Dock, Apps, Drawer, Search, Quick }

enum class Dir { Left, Right, Up, Down }

data class FocusPos(val zone: Zone, val index: Int)

data class NavContext(
    val tab: Tab = Tab.Home,
    val cwCount: Int = 0,
    val dockCount: Int = 0,
    val hubCount: Int = 0,
    val appCount: Int = 0,
    val appColumns: Int = 5,
    val hitCount: Int = 0,
    val quickCount: Int = 3,
    val genreIndex: Int = 0,
    val drawerOpen: Boolean = false,
    val searchOpen: Boolean = false,
    val quickOpen: Boolean = false,
)

object FocusNav {
    const val NAV_COUNT = 6
    const val HERO_COUNT = 2
    const val GENRE_COUNT = 5
    const val FEATURE_COUNT = 2
    val DRAWER_ROWS = intArrayOf(1, 1, 3, 3, 4, 1)
    val DRAWER_COUNT = DRAWER_ROWS.sum()

    fun tabIndex(tab: Tab): Int = when (tab) {
        Tab.Home -> 0
        Tab.Movies -> 1
        Tab.Shows -> 2
        Tab.Apps -> 3
    }

    fun move(ctx: NavContext, pos: FocusPos, dir: Dir): FocusPos {
        val legal = coerce(ctx, pos)
        val next = when {
            ctx.quickOpen -> moveLinear(Zone.Quick, ctx.quickCount.coerceAtLeast(1), legal.index, dir)
            ctx.drawerOpen -> moveDrawer(legal.index, dir)
            ctx.searchOpen -> moveSearch(ctx.hitCount, legal.index, dir)
            ctx.tab == Tab.Home -> moveHome(ctx, legal, dir)
            ctx.tab == Tab.Apps -> moveApps(ctx, legal, dir)
            else -> moveHub(ctx, legal, dir)
        }
        return coerce(ctx, next)
    }

    fun isLegal(ctx: NavContext, pos: FocusPos): Boolean {
        val max = maxIndex(ctx, pos.zone)
        return max >= 0 && pos.index in 0..max
    }

    fun maxIndex(ctx: NavContext, zone: Zone): Int = when {
        ctx.quickOpen -> if (zone == Zone.Quick) ctx.quickCount.coerceAtLeast(1) - 1 else -1
        ctx.drawerOpen -> if (zone == Zone.Drawer) DRAWER_COUNT - 1 else -1
        ctx.searchOpen -> if (zone == Zone.Search) ctx.hitCount.coerceAtLeast(0) else -1
        else -> when (zone) {
            Zone.Nav -> NAV_COUNT - 1
            Zone.Hero -> if (ctx.tab == Tab.Home) HERO_COUNT - 1 else -1
            Zone.Genres -> if (ctx.tab == Tab.Movies || ctx.tab == Tab.Shows) GENRE_COUNT - 1 else -1
            Zone.Feature -> if ((ctx.tab == Tab.Movies || ctx.tab == Tab.Shows) && ctx.hubCount > 0) FEATURE_COUNT - 1 else -1
            Zone.Row -> rowCount(ctx) - 1
            Zone.Dock -> if (ctx.tab == Tab.Home && ctx.dockCount > 0) ctx.dockCount - 1 else -1
            Zone.Apps -> if (ctx.tab == Tab.Apps && ctx.appCount > 0) ctx.appCount - 1 else -1
            Zone.Drawer, Zone.Search, Zone.Quick -> -1
        }
    }

    fun coerce(ctx: NavContext, pos: FocusPos): FocusPos {
        val max = maxIndex(ctx, pos.zone)
        if (max >= 0) return pos.copy(index = pos.index.coerceIn(0, max))
        return fallback(ctx)
    }

    fun fallback(ctx: NavContext): FocusPos = when {
        ctx.quickOpen -> FocusPos(Zone.Quick, 0)
        ctx.drawerOpen -> FocusPos(Zone.Drawer, 0)
        ctx.searchOpen -> FocusPos(Zone.Search, 0)
        ctx.tab == Tab.Home && ctx.cwCount > 0 -> FocusPos(Zone.Row, 0)
        ctx.tab == Tab.Home -> FocusPos(Zone.Hero, 0)
        ctx.tab == Tab.Apps && ctx.appCount > 0 -> FocusPos(Zone.Apps, 0)
        ctx.tab == Tab.Apps -> FocusPos(Zone.Nav, tabIndex(Tab.Apps))
        else -> FocusPos(Zone.Genres, ctx.genreIndex.coerceIn(0, GENRE_COUNT - 1))
    }

    fun drawerIndex(row: Int, col: Int): Int {
        var index = 0
        for (r in 0 until row) index += DRAWER_ROWS[r]
        return index + col
    }

    fun drawerRowCol(index: Int): Pair<Int, Int> {
        var left = index.coerceIn(0, DRAWER_COUNT - 1)
        for (row in DRAWER_ROWS.indices) {
            if (left < DRAWER_ROWS[row]) return row to left
            left -= DRAWER_ROWS[row]
        }
        return DRAWER_ROWS.lastIndex to 0
    }

    private fun rowCount(ctx: NavContext): Int = when (ctx.tab) {
        Tab.Home -> ctx.cwCount
        Tab.Movies, Tab.Shows -> ctx.hubCount
        Tab.Apps -> 0
    }

    private fun moveHome(ctx: NavContext, pos: FocusPos, dir: Dir): FocusPos = when (pos.zone) {
        Zone.Nav -> when (dir) {
            Dir.Left -> pos.copy(index = (pos.index - 1).coerceAtLeast(0))
            Dir.Right -> pos.copy(index = (pos.index + 1).coerceAtMost(NAV_COUNT - 1))
            Dir.Down -> FocusPos(Zone.Hero, 0)
            Dir.Up -> pos
        }
        Zone.Hero -> when (dir) {
            Dir.Left -> pos.copy(index = (pos.index - 1).coerceAtLeast(0))
            Dir.Right -> pos.copy(index = (pos.index + 1).coerceAtMost(HERO_COUNT - 1))
            Dir.Up -> FocusPos(Zone.Nav, tabIndex(Tab.Home))
            Dir.Down -> when {
                ctx.cwCount > 0 -> FocusPos(Zone.Row, 0)
                ctx.dockCount > 0 -> FocusPos(Zone.Dock, 0)
                else -> pos
            }
        }
        Zone.Row -> when (dir) {
            Dir.Left -> pos.copy(index = (pos.index - 1).coerceAtLeast(0))
            Dir.Right -> pos.copy(index = (pos.index + 1).coerceAtMost((ctx.cwCount - 1).coerceAtLeast(0)))
            Dir.Up -> FocusPos(Zone.Hero, 0)
            Dir.Down -> if (ctx.dockCount > 0) {
                FocusPos(Zone.Dock, pos.index.coerceAtMost(ctx.dockCount - 1))
            } else {
                pos
            }
        }
        Zone.Dock -> when (dir) {
            Dir.Left -> pos.copy(index = (pos.index - 1).coerceAtLeast(0))
            Dir.Right -> pos.copy(index = (pos.index + 1).coerceAtMost((ctx.dockCount - 1).coerceAtLeast(0)))
            Dir.Up -> if (ctx.cwCount > 0) {
                FocusPos(Zone.Row, pos.index.coerceAtMost(ctx.cwCount - 1))
            } else {
                FocusPos(Zone.Hero, 0)
            }
            Dir.Down -> pos
        }
        else -> fallback(ctx)
    }

    private fun moveHub(ctx: NavContext, pos: FocusPos, dir: Dir): FocusPos {
        val genre = ctx.genreIndex.coerceIn(0, GENRE_COUNT - 1)
        return when (pos.zone) {
            Zone.Nav -> when (dir) {
                Dir.Left -> pos.copy(index = (pos.index - 1).coerceAtLeast(0))
                Dir.Right -> pos.copy(index = (pos.index + 1).coerceAtMost(NAV_COUNT - 1))
                Dir.Down -> FocusPos(Zone.Genres, genre)
                Dir.Up -> pos
            }
            Zone.Genres -> when (dir) {
                Dir.Left -> pos.copy(index = (pos.index - 1).coerceAtLeast(0))
                Dir.Right -> pos.copy(index = (pos.index + 1).coerceAtMost(GENRE_COUNT - 1))
                Dir.Up -> FocusPos(Zone.Nav, tabIndex(ctx.tab))
                Dir.Down -> if (ctx.hubCount > 0) FocusPos(Zone.Feature, 0) else pos
            }
            Zone.Feature -> when (dir) {
                Dir.Left -> pos.copy(index = (pos.index - 1).coerceAtLeast(0))
                Dir.Right -> pos.copy(index = (pos.index + 1).coerceAtMost(FEATURE_COUNT - 1))
                Dir.Up -> FocusPos(Zone.Genres, genre)
                Dir.Down -> if (ctx.hubCount > 0) FocusPos(Zone.Row, 0) else pos
            }
            Zone.Row -> when (dir) {
                Dir.Left -> pos.copy(index = (pos.index - 1).coerceAtLeast(0))
                Dir.Right -> pos.copy(index = (pos.index + 1).coerceAtMost((ctx.hubCount - 1).coerceAtLeast(0)))
                Dir.Up -> FocusPos(Zone.Feature, 0)
                Dir.Down -> pos
            }
            else -> fallback(ctx)
        }
    }

    private fun moveApps(ctx: NavContext, pos: FocusPos, dir: Dir): FocusPos {
        if (pos.zone == Zone.Nav) {
            return when (dir) {
                Dir.Left -> pos.copy(index = (pos.index - 1).coerceAtLeast(0))
                Dir.Right -> pos.copy(index = (pos.index + 1).coerceAtMost(NAV_COUNT - 1))
                Dir.Down -> if (ctx.appCount > 0) FocusPos(Zone.Apps, 0) else pos
                Dir.Up -> pos
            }
        }
        if (pos.zone != Zone.Apps || ctx.appCount <= 0) return fallback(ctx)
        val cols = ctx.appColumns.coerceAtLeast(1)
        val index = pos.index.coerceIn(0, ctx.appCount - 1)
        val col = index % cols
        val row = index / cols
        val next = when (dir) {
            Dir.Left -> if (col > 0) index - 1 else index
            Dir.Right -> if (col < cols - 1 && index + 1 < ctx.appCount) index + 1 else index
            Dir.Up -> if (row == 0) return FocusPos(Zone.Nav, tabIndex(Tab.Apps)) else index - cols
            Dir.Down -> {
                val below = index + cols
                if (below < ctx.appCount) below else index
            }
        }
        return FocusPos(Zone.Apps, next)
    }

    private fun moveDrawer(index: Int, dir: Dir): FocusPos {
        val (row, col) = drawerRowCol(index)
        val next = when (dir) {
            Dir.Left -> if (col > 0) drawerIndex(row, col - 1) else index
            Dir.Right -> if (col + 1 < DRAWER_ROWS[row]) drawerIndex(row, col + 1) else index
            Dir.Up -> if (row == 0) {
                index
            } else {
                drawerIndex(row - 1, col.coerceAtMost(DRAWER_ROWS[row - 1] - 1))
            }
            Dir.Down -> if (row == DRAWER_ROWS.lastIndex) {
                index
            } else {
                drawerIndex(row + 1, col.coerceAtMost(DRAWER_ROWS[row + 1] - 1))
            }
        }
        return FocusPos(Zone.Drawer, next)
    }

    private fun moveSearch(hitCount: Int, index: Int, dir: Dir): FocusPos {
        val max = hitCount.coerceAtLeast(0)
        val current = index.coerceIn(0, max)
        val next = when (dir) {
            Dir.Up -> (current - 1).coerceAtLeast(0)
            Dir.Down -> (current + 1).coerceAtMost(max)
            Dir.Left, Dir.Right -> current
        }
        return FocusPos(Zone.Search, next)
    }

    private fun moveLinear(zone: Zone, count: Int, index: Int, dir: Dir): FocusPos {
        val max = (count - 1).coerceAtLeast(0)
        val current = index.coerceIn(0, max)
        val next = when (dir) {
            Dir.Up -> (current - 1).coerceAtLeast(0)
            Dir.Down -> (current + 1).coerceAtMost(max)
            Dir.Left, Dir.Right -> current
        }
        return FocusPos(zone, next)
    }
}

enum class BackResult { Wake, CloseQuick, CloseSearch, CloseDrawer, GoHome, ToNav, Exit }

object BackPolicy {
    fun decide(
        tab: Tab,
        zone: Zone,
        drawer: Boolean,
        search: Boolean,
        quick: Boolean,
        idle: Boolean,
    ): BackResult = when {
        idle -> BackResult.Wake
        quick -> BackResult.CloseQuick
        search -> BackResult.CloseSearch
        drawer -> BackResult.CloseDrawer
        tab != Tab.Home -> BackResult.GoHome
        zone != Zone.Nav -> BackResult.ToNav
        else -> BackResult.Exit
    }
}

data class HeroSync(val overrideIndex: Int?, val armed: Boolean)

fun syncHero(state: HeroSync, old: FocusPos, new: FocusPos, rowCount: Int): HeroSync {
    val override = if (new.zone == Zone.Row && rowCount > 0) {
        val horizontal = old.zone == Zone.Row && new.index != old.index
        val reenter = old.zone != Zone.Row && state.armed
        if (horizontal || reenter) new.index.coerceIn(0, rowCount - 1) else state.overrideIndex
    } else {
        state.overrideIndex
    }
    return HeroSync(override, armed = true)
}
