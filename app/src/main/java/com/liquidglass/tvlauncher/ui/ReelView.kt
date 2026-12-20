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
    var light = prefs.getInt("light",if(prefs.getBoolean("dim",false)) 45 else 90)
    var cinematic = prefs.getBoolean("cinematic", true)
    val panel = ReelPanel(this)
    var switchedAt = -1000L
    var switched = -1
    var direction = 1
    val launchMs = 690L
    var wallpaper = prefs.getInt("wall", -1)
    var lastTurn = 0L
    var lastIdle = 0L
    var opened = 0L
    val extras = ReelExtras(this)
    var box = emptyList<TitleCard>()
    var spinAt = -5000L
    var dockFrom = 4f
    var dockAt = -5000L
    var ejectAt = -5000L
    var ejectItem: CwItem? = null
    var idleIndex = 0
    private val idleNext = object : Runnable {
        override fun run() {
            if (!idle || !hasWindowFocus() || reduced) return
            idleIndex = (idleIndex+1) % model.cw.size.coerceAtLeast(1)
            spinAt = SystemClock.uptimeMillis()
            invalidate()
            postDelayed(this,14000L)
        }
    }
    private val launch = Runnable {
        val item = ejectItem
        ejectItem = null
        if (item != null && hasWindowFocus() && isAttachedToWindow) model.launchCw(host,item)
        invalidate()
    }
    private fun cancelLaunch() {
        removeCallbacks(launch)
        ejectItem = null
    }
    fun dockPosition(now: Long): Float =
        if (reduced) primary.toFloat() else dockFrom + (primary-dockFrom)*easeOut((now-dockAt)/210f)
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
            extras.schedule()
            postDelayed(this, 60_000 - System.currentTimeMillis() % 60_000)
        }
    }
    val pins get() = model.dock.take(2)
    val shelves get() = if (page == ReelPage.Shows) model.showRows else model.movieRows
    val cards get() = if (row == 6) box else shelves.getOrNull(row).orEmpty()
    val apps get() = (model.dock + model.apps).distinctBy { it.packageName }
    val keys = ('A'..'Z').map { it.toString() } + "1234567890".map { it.toString() } + listOf("Space", "Delete")
    val shelvesNames = listOf("Trending Now", "Action & Adventure", "Sci-Fi & Fantasy", "Comedy", "Horror & Thriller", "Drama", "My box set")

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
                refreshBox()
                extras.schedule()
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
        model.onAudio = { if(page==ReelPage.Control) invalidate() }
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
        cancelLaunch()
        panel.stop()
        extras.cancel()
        removeCallbacks(idleNext)
        design.dispose()
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) {
            if(page==ReelPage.Control) panel.start()
            poke()
            if (idle && !reduced) postDelayed(idleNext,14000L)
        } else {
            panel.stop()
            removeCallbacks(sleep)
            removeCallbacks(idleNext)
            cancelLaunch()
        }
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
        idleIndex = model.cw.indexOfFirst { it.id == selected?.id }.coerceAtLeast(0)
        if (!reduced) postDelayed(idleNext,14000L)
        lastIdle = SystemClock.uptimeMillis()
        removeCallbacks(sleep)
        invalidate()
    }

    override fun wake() {
        removeCallbacks(idleNext)
        idle = false
        lastIdle = 0
        poke()
        invalidate()
    }

    private fun cue(name:String) { if(model.soundsOn) model.sounds.play("reel_"+name) }

    override fun consumeBack(): Boolean {
        if(ejectItem!=null) { cancelLaunch(); cue("back"); invalidate(); return true }
        when {
            page == ReelPage.Search && result >= 0 -> result = -1
            page != ReelPage.Home || primary != 0 -> focusNav()
            else -> return false
        }
        cue("back")
        invalidate()
        return true
    }

    private fun refreshBox() {
        box = extras.collection(if (page == ReelPage.Shows) "series" else "movie")
    }

    private fun open(next: ReelPage) {
        cancelLaunch()
        removeCallbacks(idleNext)
        pressedApp = null
        panel.stop()
        page = next
        if(next==ReelPage.Control) panel.start()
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
        if (page == ReelPage.Shows || page == ReelPage.Movies) {
            refreshBox()
            spinAt = opened
        }
        card = cards.firstOrNull()
        extras.schedule()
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
        val old = primary
        val start = dockPosition(SystemClock.uptimeMillis())
        if (ok || y != 0) endBrowse()
        val item = selected
        when {
            ok -> when (primary) {
                0 -> when {
                    item == null -> sync()
                    reduced || !cinematic -> model.launchCw(host,item)
                    else -> {
                        ejectItem = item
                        ejectAt = SystemClock.uptimeMillis()
                        postDelayed(launch,launchMs)
                    }
                }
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
                direction = x
                spinAt = lastTurn
                primary = 0
            }
        }
        if (primary>=4 && primary!=old) {
            dockFrom = if (old<4) primary.toFloat() else start
            dockAt = SystemClock.uptimeMillis()
        }
    }

    private fun sync() = showSyncDialog(host, this, model)

    private fun control(x: Int, y: Int, ok: Boolean) {
        if (!ok) {
            if(x!=0 && index in 12..13) {
                if(index==12) {
                    light = (light+x*5).coerceIn(15,100)
                    prefs.edit().putInt("light",light).apply()
                } else panel.adjust(x)
                return
            }
            index = when {
                y > 0 -> when (index) {
                    14 -> 15
                    15 -> 15
                    in 0..2 -> 12
                    12 -> 13
                    13 -> 3 + wallpaper.coerceIn(0,3)
                    in 3..6 -> 7
                    else -> (index+1).coerceAtMost(11)
                }
                y < 0 -> when (index) {
                    14,15 -> 14
                    in 0..2 -> index
                    12 -> 0
                    13 -> 12
                    in 3..6 -> 13
                    7 -> 3 + wallpaper.coerceIn(0,3)
                    else -> index-1
                }
                index>=14 -> if(x>0) 0 else index
                x<0 && index in listOf(0,3,7,8,9,10,11) -> 14
                index < 3 -> (index+x).coerceIn(0,2)
                index < 7 -> (index+x).coerceIn(3,6)
                else -> index
            }
            return
        }
        switched = index
        switchedAt = SystemClock.uptimeMillis()
        when (index) {
            0 -> cinematic = !cinematic
            1 -> arc = !arc
            14 -> panel.bluetooth()
            15 -> panel.mediaSettings()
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
            .putBoolean("cinematic", cinematic).putBoolean("reduced", reduced).apply()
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
            val next = if (row == 0 && y < 0 && box.isNotEmpty()) 6
                else if (row == 6 && y > 0) 0
                else (row+y).takeIf { it in shelves.indices || (it == 6 && box.isNotEmpty()) } ?: return
            row = next
            index = 0
        } else index = (index+x).coerceIn(0, cards.lastIndex.coerceAtLeast(0))
        card = cards.getOrNull(index)
        spinAt = SystemClock.uptimeMillis()
        extras.schedule()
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
        if (ejectItem != null) {
            if (code == KEYCODE_BACK) consumeBack()
            return true
        }
        val previous = selected?.id
        val before = page
        val wasResume = before == ReelPage.Home && primary == 0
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
            code == KEYCODE_MENU && (page == ReelPage.Movies || page == ReelPage.Shows) -> {
                val title = card ?: return true
                model.toggleWatch(title.id)
                extras.save(title)
                refreshBox()
                if (row == 6) {
                    if (box.isEmpty()) row = 0
                    index = index.coerceAtMost(cards.lastIndex.coerceAtLeast(0))
                    card = cards.getOrNull(index)
                    extras.schedule()
                }
                invalidate()
                return true
            }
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
        if (model.soundsOn && event.repeatCount == 0) {
            val sound = when {
                ok && before==ReelPage.Home && page==ReelPage.Home && primary>=4 -> "reel_select"
                ok && (wasResume || before == ReelPage.Movies || before == ReelPage.Shows) -> "reel_play"
                before!=page -> "reel_open"
                previous != selected?.id || (before in listOf(ReelPage.Movies,ReelPage.Shows) && x!=0) -> "reel_sweep"
                ok -> "reel_select"
                page == ReelPage.Home && primary >= 4 -> "reel_glide"
                else -> "reel_tick"
            }
            model.sounds.play(sound)
        }
        poke()
        invalidate()
        return true
    }
}
