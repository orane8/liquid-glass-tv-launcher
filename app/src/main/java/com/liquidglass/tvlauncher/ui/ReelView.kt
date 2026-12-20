package com.liquidglass.tvlauncher.ui

import android.app.Activity
import android.graphics.*
import android.os.SystemClock
import android.view.KeyEvent
import android.view.KeyEvent.*
import android.view.View
import android.widget.Toast
import com.liquidglass.tvlauncher.data.*
import com.liquidglass.tvlauncher.logic.*
import com.liquidglass.tvlauncher.session.Controller

internal enum class ReelPage { Home, Movies, Shows, Search, Apps, Control }

internal class ReelView(val host: Activity, val model: Controller) : LauncherShell(host) {
    val prefs = host.getSharedPreferences("reel", 0)
    var page = ReelPage.Home
    override var idle = false
        private set
    var selected = model.cw.firstOrNull()
    var primary = 0 // Resume, details, search, control, then app shortcuts
    var index = 0
    var row = 0
    var card: TitleCard? = null
    var query = ""
    var result = -1
    var hits = emptyList<SearchHit>()
    var reduced = prefs.getBoolean("reduced", false)
    var arc = prefs.getBoolean("arc", true)
    var dim = prefs.getBoolean("dim", false)
    var wallpaper = prefs.getInt("wall", -1)
    var lastTurn = 0L
    var lastIdle = 0L
    var opened = 0L
    var browsing = false
    private val settle = Runnable {
        browsing = false
        invalidate()
    }
    private fun endBrowse() {
        removeCallbacks(settle)
        browsing = false
        lastTurn = 0L
    }
    private var pressedApp: AppEntry? = null
    private val design = ReelDesign(this)
    private val sleep = Runnable {
        if (hasWindowFocus() && page == ReelPage.Home) enterIdle()
    }
    private val clock = object : Runnable {
        override fun run() {
            invalidate()
            postDelayed(this, 60_000 - System.currentTimeMillis() % 60_000)
        }
    }
    val pins get() = model.dock.take(2)
    val shelves get() = if (page == ReelPage.Shows) model.showRows else model.movieRows
    val cards get() = shelves.getOrNull(row).orEmpty()
    val apps get() = (model.dock + model.apps).distinctBy { it.packageName }
    val keys = ('A'..'Z').map { it.toString() } + "1234567890".map { it.toString() } + listOf("Space", "Delete")
    val shelvesNames = listOf("Trending Now", "Action & Adventure", "Sci-Fi & Fantasy", "Comedy", "Horror & Thriller", "Drama")

    init {
        setWillNotDraw(false)
        isFocusable = true
        isFocusableInTouchMode = true
        model.onContinue = {
            val old = selected
            selected = model.cw.firstOrNull { it.id == old?.id }
                ?: old?.let { chosen -> model.cw.firstOrNull { sameContinue(it, chosen) } }
                ?: model.cw.firstOrNull()
            if (model.cw.size < 2) endBrowse()
            invalidate()
        }
        model.onCatalog = {
            if (page == ReelPage.Movies || page == ReelPage.Shows) {
                index = cards.indexOfFirst { it.id == card?.id }.coerceAtLeast(0)
                card = cards.getOrNull(index)
            }
            invalidate()
        }
        model.onApps = {
            if (page == ReelPage.Apps) index = index.coerceAtMost(apps.lastIndex.coerceAtLeast(0))
            primary = primary.coerceAtMost(6 + pins.size)
            invalidate()
        }
        model.onToast = { Toast.makeText(host, it, Toast.LENGTH_SHORT).show() }
        model.onWeather = { invalidate() }
        model.onTheme = { poke(); invalidate() }
        navSound = { if (model.soundsOn) model.sounds.play(it) }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestFocus()
        clock.run()
        poke()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(sleep)
        removeCallbacks(clock)
        endBrowse()
        design.dispose()
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) poke() else removeCallbacks(sleep)
    }

    override fun onMemoryTrim() = design.clear()
    override fun onDraw(canvas: Canvas) = design.render(canvas)
    override fun isNav(view: View) = view === this && primary == 0
    override fun focusNav() = open(ReelPage.Home)
    override fun poke() {
        removeCallbacks(sleep)
        if (!idle && page == ReelPage.Home) model.timeout.millis?.let { postDelayed(sleep, it) }
    }

    private fun enterIdle() {
        open(ReelPage.Home)
        idle = true
        lastIdle = SystemClock.uptimeMillis()
        removeCallbacks(sleep)
        invalidate()
    }

    override fun wake() {
        idle = false
        lastIdle = 0
        poke()
        invalidate()
    }

    override fun consumeBack(): Boolean {
        when {
            page == ReelPage.Search && result >= 0 -> result = -1
            page != ReelPage.Home || primary != 0 -> focusNav()
            else -> return false
        }
        invalidate()
        return true
    }

    private fun open(next: ReelPage) {
        pressedApp = null
        page = next
        idle = false
        primary = 0
        index = 0
        row = 0
        result = -1
        endBrowse()
        opened = SystemClock.uptimeMillis()
        when (page) {
            ReelPage.Movies -> model.ensureMovies()
            ReelPage.Shows -> model.ensureShows()
            ReelPage.Search -> search("")
            else -> Unit
        }
        card = cards.firstOrNull()
        poke()
        invalidate()
    }

    private fun search(text: String) {
        query = text.take(32)
        result = -1
        model.searchLive(query) { fresh ->
            if (page == ReelPage.Search && query == text.take(32)) {
                // Do not replace the result underneath the OK key.
                if (result < 0) hits = fresh
                invalidate()
            }
        }
    }

    private fun searchKey(x: Int, y: Int, ok: Boolean) {
        when {
            result >= 0 && ok -> when (val hit = hits.getOrNull(result)) {
                is SearchHit.TitleHit -> launchKnownTitle(host, model, hit)
                is SearchHit.CineLiveQuery -> model.launchQuery(host, hit.query)
                is SearchHit.AppHit -> model.apps.firstOrNull { it.packageName == hit.packageName }?.let { model.launchApp(host, it) }
                null -> Unit
            }
            result >= 0 -> result = if (x < 0) -1 else (result + y).coerceIn(0, hits.lastIndex)
            ok -> search(when (index) {
                36 -> "$query "
                37 -> query.dropLast(1)
                else -> query + keys[index]
            })
            x > 0 && (index % 6 == 5 || index == 37) && hits.isNotEmpty() -> result = 0
            index >= 36 && y != 0 -> if (y < 0) index = if (index == 36) 30 else 35
            index in 30..35 && y > 0 -> index = if (index < 33) 36 else 37
            else -> index = (index + x + y * 6).coerceIn(0, 37)
        }
    }

    private fun homeKey(x: Int, y: Int, ok: Boolean) {
        if (ok || y != 0) endBrowse()
        val item = selected
        when {
            ok -> when (primary) {
                0 -> if (item == null) sync() else model.launchCw(host, item)
                1 -> if (item == null) sync() else model.launchDetail(host, item)
                2 -> open(ReelPage.Search)
                3 -> open(ReelPage.Control)
                else -> {
                    val app = pins.getOrNull(primary - 4)
                    if (app != null) model.launchApp(host, app)
                    else open(listOf(ReelPage.Movies, ReelPage.Shows, ReelPage.Apps)[primary - 4 - pins.size])
                }
            }
            y < 0 -> primary = when (primary) { 0 -> 1; 1 -> 2; 2,3 -> primary; else -> 0 }
            y > 0 -> primary = when (primary) { 0 -> 4; 1 -> 0; 2,3 -> 1; else -> primary }
            primary >= 4 -> primary = (primary + x).coerceIn(4, 6 + pins.size)
            primary >= 2 -> primary = if (x > 0) 3 else 2
            model.cw.size > 1 -> {
                val items = model.cw
                val pos = items.indexOfFirst { it.id == item?.id }.coerceAtLeast(0)
                // Update title and action together, even on the first frame of a turn.
                browsing = true
                removeCallbacks(settle)
                postDelayed(settle, 2400L)
                selected = items[(pos + x + items.size) % items.size]
                lastTurn = SystemClock.uptimeMillis()
                primary = 0
            }
        }
    }

    private fun sync() = showSyncDialog(host, this, model)

    private fun control(x: Int, y: Int, ok: Boolean) {
        if (!ok) {
            index = when {
                y > 0 -> when (index) { in 0..2 -> index + 3; in 3..6 -> 7; else -> (index+1).coerceAtMost(11) }
                y < 0 -> when (index) { in 0..2 -> index; in 3..6 -> (index-3).coerceAtMost(2); 7 -> 3 + wallpaper.coerceAtLeast(0); else -> index-1 }
                index < 3 -> (index+x).coerceIn(0,2)
                index < 7 -> (index+x).coerceIn(3,6)
                else -> index
            }
            return
        }
        when (index) {
            0 -> dim = !dim
            1 -> arc = !arc
            2 -> enterIdle()
            in 3..6 -> wallpaper = if (wallpaper == index-3) -1 else index-3
            7 -> reduced = !reduced
            8 -> sync()
            9 -> open(ReelPage.Apps)
            10 -> showUpdateDialog(host, this, model)
            11 -> showControlCenter(host, this, model, { sync() }, { enterIdle() },
                { Intents.openBluetooth(host) }, { Intents.openSettings(host) })
        }
        prefs.edit().putInt("wall", wallpaper).putBoolean("arc", arc)
            .putBoolean("dim", dim).putBoolean("reduced", reduced).apply()
    }

    private fun browse(x: Int, y: Int, ok: Boolean) {
        if (ok) {
            val chosen = card ?: return
            val match = model.cw.firstOrNull { it.id == chosen.id ||
                (chosen.imdbId != null && it.imdbId == chosen.imdbId) }
            if (match != null && !model.usingStarters) model.launchCw(host, match)
            else model.launchCard(host, chosen)
            return
        }
        if (y != 0) {
            val next = (row+y).takeIf { it in shelves.indices } ?: return
            row = next
            index = 0
        } else index = (index+x).coerceIn(0, cards.lastIndex.coerceAtLeast(0))
        card = cards.getOrNull(index)
    }

    override fun handleKey(event: KeyEvent): Boolean {
        if (event.action == ACTION_UP && event.keyCode in listOf(KEYCODE_DPAD_CENTER,KEYCODE_ENTER,KEYCODE_NUMPAD_ENTER)) {
            val entry = pressedApp
            pressedApp = null
            if (entry != null && !event.isCanceled && page == ReelPage.Apps) model.launchApp(host, entry)
            return entry != null
        }
        if (event.action != ACTION_DOWN) return false
        val code = event.keyCode
        val x = when (code) { KEYCODE_DPAD_LEFT -> -1; KEYCODE_DPAD_RIGHT -> 1; else -> 0 }
        val y = when (code) { KEYCODE_DPAD_UP -> -1; KEYCODE_DPAD_DOWN -> 1; else -> 0 }
        val ok = code == KEYCODE_DPAD_CENTER || code == KEYCODE_ENTER || code == KEYCODE_NUMPAD_ENTER
        if (page == ReelPage.Apps && ok && event.repeatCount > 0 && event.isLongPress) {
            val app = pressedApp ?: return true
            pressedApp = null
            if (model.dock.none { it.packageName == app.packageName }) model.togglePin(app.packageName)
            val slot = model.dock.indexOfFirst { it.packageName == app.packageName }
            if (slot > 0) model.movePin(app.packageName,-slot)
            index = 0
            invalidate()
            return true
        }
        if ((ok || code == KEYCODE_MENU) && event.repeatCount > 0) return true
        when {
            code == KEYCODE_SEARCH -> open(ReelPage.Search)
            code == KEYCODE_MENU && page == ReelPage.Apps -> apps.getOrNull(index)?.let { model.togglePin(it.packageName) }
            code == KEYCODE_MENU && page == ReelPage.Home && selected != null && primary < 2 -> {
                val chosen = selected ?: return true
                showQuickDialog(host, this, model, chosen, !model.usingStarters) { model.launchCw(host, chosen) }
            }
            code == KEYCODE_MENU -> open(ReelPage.Control)
            page == ReelPage.Search && code == KEYCODE_DEL -> search(query.dropLast(1))
            page == ReelPage.Search && event.unicodeChar > 0 && x == 0 && y == 0 && !ok ->
                search(query + event.unicodeChar.toChar())
            !ok && x == 0 && y == 0 -> return false
            else -> when (page) {
                ReelPage.Home -> homeKey(x,y,ok)
                ReelPage.Control -> control(x,y,ok)
                ReelPage.Search -> searchKey(x,y,ok)
                ReelPage.Movies, ReelPage.Shows -> browse(x,y,ok)
                ReelPage.Apps -> {
                    val entries = apps
                    if (ok) pressedApp = entries.getOrNull(index)
                    else index = (index+x+y*5).coerceIn(0, entries.lastIndex.coerceAtLeast(0))
                }
            }
        }
        if (model.soundsOn && event.repeatCount == 0) model.sounds.play(if(ok) Sounds.SELECT else Sounds.NAV_TICK)
        poke()
        invalidate()
        return true
    }
}
