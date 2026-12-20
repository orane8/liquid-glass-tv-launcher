package com.liquidglass.tvlauncher.logic

sealed interface FocusRoute {
    data class Move(val band: Int, val index: Int) : FocusRoute
    data object Consume : FocusRoute
}

data class GridRoute(val position: Int, val toNav: Boolean, val consumed: Boolean)

object TvFocusRouter {
    const val NAV = 0
    const val HERO = 1
    const val CONTINUE = 2
    const val DOCK = 3
    const val HOME_BANDS = 4
    const val HUB_ROWS = 6
    const val HUB_BANDS = 7

    sealed interface HubBack {
        data object Home : HubBack
        data object Nav : HubBack
        data class Row(val index: Int) : HubBack
    }

    fun hubBack(band: Int, firstRowCount: Int, remembered: Int): HubBack = when {
        band >= 2 && firstRowCount > 0 -> HubBack.Row(remembered.coerceIn(0, firstRowCount - 1))
        band >= 2 -> HubBack.Nav
        else -> HubBack.Home
    }

    fun route(
        band: Int,
        index: Int,
        counts: IntArray,
        memory: IntArray,
        dir: Dir,
        navIndex: Int,
    ): FocusRoute {
        val count = counts.getOrElse(band) { 0 }
        val safe = if (count <= 0) 0 else index.coerceIn(0, count - 1)
        return when (dir) {
            Dir.Left, Dir.Right -> horizontal(band, safe, count, dir)
            Dir.Up, Dir.Down -> vertical(band, counts, memory, dir, navIndex)
        }
    }

    fun routeGrid(position: Int, count: Int, span: Int, dir: Dir, navIndex: Int): GridRoute {
        val columns = span.coerceAtLeast(1)
        if (count <= 0) {
            return if (dir == Dir.Up) GridRoute(navIndex, toNav = true, consumed = false)
            else GridRoute(0, toNav = false, consumed = true)
        }
        val pos = position.coerceIn(0, count - 1)
        return when (dir) {
            Dir.Left -> if (pos % columns == 0) GridRoute(pos, false, true) else GridRoute(pos - 1, false, false)
            Dir.Right -> if (pos % columns == columns - 1 || pos + 1 >= count) {
                GridRoute(pos, false, true)
            } else {
                GridRoute(pos + 1, false, false)
            }
            Dir.Up -> if (pos < columns) GridRoute(navIndex, true, false) else GridRoute(pos - columns, false, false)
            Dir.Down -> {
                val next = pos + columns
                if (next >= count) GridRoute(pos, false, true) else GridRoute(next, false, false)
            }
        }
    }

    private fun horizontal(band: Int, index: Int, count: Int, dir: Dir): FocusRoute {
        if (count <= 0) return FocusRoute.Consume
        val next = index + if (dir == Dir.Left) -1 else 1
        return if (next !in 0 until count) FocusRoute.Consume else FocusRoute.Move(band, next)
    }

    private fun vertical(
        band: Int,
        counts: IntArray,
        memory: IntArray,
        dir: Dir,
        navIndex: Int,
    ): FocusRoute {
        val step = if (dir == Dir.Down) 1 else -1
        var cursor = band + step
        while (cursor in counts.indices && counts[cursor] <= 0) cursor += step
        if (cursor !in counts.indices) return FocusRoute.Consume
        val destinationCount = counts[cursor]
        val remembered = if (cursor == NAV) navIndex else memory.getOrElse(cursor) { 0 }
        return FocusRoute.Move(cursor, remembered.coerceIn(0, destinationCount - 1))
    }
}
