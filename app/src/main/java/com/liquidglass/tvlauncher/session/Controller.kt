package com.liquidglass.tvlauncher.session

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.liquidglass.tvlauncher.data.AppEntry
import com.liquidglass.tvlauncher.data.AudioMonitor
import com.liquidglass.tvlauncher.data.AudioStatus
import com.liquidglass.tvlauncher.data.DeviceApps
import com.liquidglass.tvlauncher.data.Intents
import com.liquidglass.tvlauncher.logic.CineLiveLaunch
import com.liquidglass.tvlauncher.logic.CineLiveLinks
import com.liquidglass.tvlauncher.logic.imdbKey
import com.liquidglass.tvlauncher.logic.continueMediaType
import com.liquidglass.tvlauncher.logic.exactTitleMatch
import com.liquidglass.tvlauncher.logic.watchMediaType
import com.liquidglass.tvlauncher.data.LauncherPrefs
import com.liquidglass.tvlauncher.data.UiSounds
import com.liquidglass.tvlauncher.data.AppUpdater
import com.liquidglass.tvlauncher.data.CatalogDisk
import com.liquidglass.tvlauncher.data.CinemetaClient
import com.liquidglass.tvlauncher.data.NetGate
import com.liquidglass.tvlauncher.data.RemoteImages
import com.liquidglass.tvlauncher.data.WatchNextSource
import com.liquidglass.tvlauncher.data.TraktClient
import com.liquidglass.tvlauncher.data.WeatherClient
import com.liquidglass.tvlauncher.logic.AppRef
import com.liquidglass.tvlauncher.logic.Catalog
import com.liquidglass.tvlauncher.logic.CwItem
import com.liquidglass.tvlauncher.logic.GlassTheme
import com.liquidglass.tvlauncher.logic.HomeBackground
import com.liquidglass.tvlauncher.logic.IdleTimeout
import com.liquidglass.tvlauncher.logic.LocalPlay
import com.liquidglass.tvlauncher.logic.Packages
import com.liquidglass.tvlauncher.logic.Pins
import com.liquidglass.tvlauncher.logic.SearchHit
import com.liquidglass.tvlauncher.logic.SearchTitle
import com.liquidglass.tvlauncher.logic.Sounds
import com.liquidglass.tvlauncher.logic.TitleCard
import com.liquidglass.tvlauncher.logic.WallpaperPack
import com.liquidglass.tvlauncher.logic.WeatherJson
import com.liquidglass.tvlauncher.logic.WeatherSnapshot
import com.liquidglass.tvlauncher.logic.asContinue
import com.liquidglass.tvlauncher.logic.bumpLocalPlay
import com.liquidglass.tvlauncher.logic.decodeLocalPlays
import com.liquidglass.tvlauncher.logic.encodeLocalPlays
import com.liquidglass.tvlauncher.logic.TraktPick
import com.liquidglass.tvlauncher.logic.artForTitle
import com.liquidglass.tvlauncher.logic.parseTraktHistory
import com.liquidglass.tvlauncher.logic.search
import com.liquidglass.tvlauncher.logic.CONTINUE_LIMIT
import com.liquidglass.tvlauncher.logic.READ_TV_LISTINGS
import com.liquidglass.tvlauncher.logic.asTitle
import com.liquidglass.tvlauncher.logic.HERO_MAX_H
import com.liquidglass.tvlauncher.logic.HERO_MAX_W
import com.liquidglass.tvlauncher.logic.LOGO_MAX_H
import com.liquidglass.tvlauncher.logic.LOGO_MAX_W
import com.liquidglass.tvlauncher.logic.POSTER_MAX_H
import com.liquidglass.tvlauncher.logic.POSTER_MAX_W
import com.liquidglass.tvlauncher.logic.HeroArtKind
import com.liquidglass.tvlauncher.logic.HeroArtSource
import com.liquidglass.tvlauncher.logic.heroCacheKey
import com.liquidglass.tvlauncher.logic.ROW_CAP
import com.liquidglass.tvlauncher.logic.cinemetaGenreUrl
import com.liquidglass.tvlauncher.logic.cinemetaLogo
import com.liquidglass.tvlauncher.logic.cinemetaMetaUrl
import com.liquidglass.tvlauncher.logic.cinemetaUrl
import com.liquidglass.tvlauncher.logic.highResBackdropUrl
import com.liquidglass.tvlauncher.logic.highResPosterUrl
import com.liquidglass.tvlauncher.logic.isLowResArt
import com.liquidglass.tvlauncher.logic.logoUrl
import com.liquidglass.tvlauncher.logic.mergeRealContinue
import com.liquidglass.tvlauncher.logic.parseCinemeta
import com.liquidglass.tvlauncher.logic.syncDialogMessage
import com.liquidglass.tvlauncher.logic.toCard
import com.liquidglass.tvlauncher.logic.CinemetaMeta
import com.liquidglass.tvlauncher.ui.BitmapCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

class Controller(context: Context) {
    private val app = context.applicationContext
    val prefs = LauncherPrefs(app)
    val cache = BitmapCache()
    val sounds = UiSounds(app)
    private val appsRepo = DeviceApps(app)
    private val watchRepo = WatchNextSource(app)
    private val weatherClient = WeatherClient()
    private val traktClient = TraktClient()
    private val cinemeta = CinemetaClient()
    private val images = RemoteImages(app, cache)
    private val catalogDisk = CatalogDisk(app)
    private val updater = AppUpdater(app)
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioMonitor = AudioMonitor(app) { status ->
        audio = status
        onAudio?.invoke()
    }

    var theme: GlassTheme = GlassTheme.fromId(prefs.theme())
    var pack: WallpaperPack = WallpaperPack.fromId(prefs.pack())
    var homeBackground: HomeBackground = HomeBackground.fromId(prefs.homeBackground())
    var timeout: IdleTimeout = IdleTimeout.fromId(prefs.timeout())
    var soundsOn: Boolean = prefs.sounds()
    var apps: List<AppEntry> = emptyList()
    var dock: List<AppEntry> = emptyList()
    var cw: List<CwItem> = Catalog.starterRow
    var movies: List<TitleCard> = emptyList()
    var shows: List<TitleCard> = emptyList()
    var movieRows: List<List<TitleCard>> = List(6) { emptyList() }
    var showRows: List<List<TitleCard>> = List(6) { emptyList() }
    var moviesLoading: Boolean = true
    var showsLoading: Boolean = true
    var usingStarters: Boolean = true
    var weather: WeatherSnapshot = loadCachedWeather()
    var audio: AudioStatus = AudioStatus()
    var syncMessage: String = "Watch Next Sync: Checking…"
    var watchlist: Set<String> = prefs.watchlist()

    var onContinue: (() -> Unit)? = null
    var onCatalog: (() -> Unit)? = null
    var onSyncUi: ((String, Boolean) -> Unit)? = null
    var onApps: (() -> Unit)? = null
    var onWeather: (() -> Unit)? = null
    var onAudio: (() -> Unit)? = null
    var onToast: ((String) -> Unit)? = null
    var onTheme: (() -> Unit)? = null

    private var local: List<LocalPlay> = decodeLocalPlays(prefs.localPlays())
    private var remote: List<CwItem> = emptyList()
    private var hidden: Set<String> = prefs.hidden()
    private var restricted: Boolean = false
    private var forceStarters: Boolean = false
    private var channelMovies: List<TitleCard> = emptyList()
    private var channelShows: List<TitleCard> = emptyList()
    private val catalogs = HashMap<String, List<TitleCard>>()
    private var moviesStarted = false
    private var showsStarted = false
    private val moviesPending = AtomicInteger(0)
    private val showsPending = AtomicInteger(0)
    private val searchCards = LinkedHashMap<String, TitleCard>()
    private var searchJob: Job? = null
    private var searchGen: Int = 0

    init {
        cache.remote = { key, uri, width, height, config, exact ->
            images.fetch(key, uri, width, height, config, exact)
        }
        prefs.clearCatalogBlobs()
        sounds.enabled = soundsOn
        sounds.load()
        rebuildCw()
    }

    fun start() {
        rebuildCw()
        audioMonitor.start()
        refreshApps()
        refreshWatch()
        refreshWeather(force = false)
    }

    fun stop() {
        audioMonitor.stop()
        sounds.release()
    }

    fun playerPackage(): String {
        val saved = prefs.player()
        if (!saved.isNullOrBlank() && apps.any { it.packageName == saved }) return saved
        if (apps.any { it.packageName == Packages.CINE_LIVE }) return Packages.CINE_LIVE
        return saved?.takeIf { it.isNotBlank() } ?: Packages.CINE_LIVE
    }

    fun playerLabel(): String {
        val pkg = playerPackage()
        if (Pins.isCineLive(pkg, "")) return "CineLive"
        return apps.firstOrNull { it.packageName == pkg }?.label?.ifBlank { null } ?: "Movie player"
    }

    fun playerEntry(): AppEntry? = apps.firstOrNull { it.packageName == playerPackage() }

    fun setPlayer(packageName: String) {
        prefs.setPlayer(packageName)
        onToast?.invoke("Movie player set to ${playerLabel()}")
        onTheme?.invoke()
    }

    fun featured(): CwItem = if (!usingStarters && cw.isNotEmpty()) cw.first() else Catalog.nightAgent

    fun catalogMessage(forShows: Boolean): String = when {
        forShows && shows.isNotEmpty() -> ""
        !forShows && movies.isNotEmpty() -> ""
        forShows && showsLoading -> "Loading live Shows…"
        !forShows && moviesLoading -> "Loading live Movies…"
        forShows -> "Connect to Wi-Fi to load Shows"
        else -> "Connect to Wi-Fi to load Movies"
    }

    fun findTitle(id: String): TitleCard? =
        movies.firstOrNull { it.id == id }
            ?: shows.firstOrNull { it.id == id }
            ?: movieRows.firstNotNullOfOrNull { row -> row.firstOrNull { it.id == id } }
            ?: showRows.firstNotNullOfOrNull { row -> row.firstOrNull { it.id == id } }
            ?: searchCards[id]

    fun refreshApps() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { appsRepo.load() }
            val labels = loaded.associate { it.packageName to it.label }
            val resolved = Pins.resolveDock(
                installedInOrder = loaded.map { it.packageName },
                saved = prefs.pins(),
                cineUnpinned = prefs.cineUnpinned(),
                labels = labels,
                tizenUnpinned = prefs.tizenUnpinned(),
            )
            if (prefs.pins() != resolved) prefs.setPins(resolved)
            val byPkg = loaded.associateBy { it.packageName }
            apps = loaded.sortedBy { it.label.lowercase() }
            dock = resolved.mapNotNull { byPkg[it] }
            onApps?.invoke()
        }
    }

    fun listingsGranted(): Boolean =
        ContextCompat.checkSelfPermission(app, READ_TV_LISTINGS) == PackageManager.PERMISSION_GRANTED

    fun refreshWatch(onStatus: ((String) -> Unit)? = null, showSettings: Boolean = false) {
        scope.launch {
            val pkg = playerPackage()
            val label = playerLabel()
            val cine = Pins.isCineLive(pkg, label)
            if (!listingsGranted()) {
                remote = emptyList()
                restricted = true
                publishSync(syncDialogMessage(granted = false, count = 0, playerLabel = label, fromCineLive = cine), showSettings, onStatus)
                return@launch
            }
            val loaded = withContext(Dispatchers.IO) {
                try {
                    watchRepo.load(pkg)
                } catch (_: OutOfMemoryError) {
                    cache.evictAll()
                    null
                } catch (_: Throwable) {
                    null
                }
            }
            if (loaded == null) {
                publishSync("Watch Next Sync: Couldn't read TV listings", showSettings = false, onStatus)
                return@launch
            }
            restricted = loaded.report.restricted
            remote = loaded.items
            channelMovies = loaded.movies.map { it.asTitle("movie") }
            channelShows = loaded.shows.map { it.asTitle("series") }
            if (remote.isNotEmpty()) forceStarters = false
            publishCatalog()
            val message = syncDialogMessage(
                granted = true,
                count = remote.size,
                playerLabel = label,
                fromCineLive = cine,
            )
            publishSync(message, showSettings = false, onStatus)
        }
    }

    private fun publishSync(message: String, showSettings: Boolean, onStatus: ((String) -> Unit)?) {
        syncMessage = message
        rebuildCw()
        onContinue?.invoke()
        onSyncUi?.invoke(message, showSettings)
        onStatus?.invoke(message)
    }

    fun refreshWeather(force: Boolean) {
        scope.launch {
            val age = System.currentTimeMillis() - prefs.weatherAt()
            if (!force && weather.available && age in 0 until 30 * 60 * 1000) return@launch
            val parsed = withContext(Dispatchers.IO) {
                try {
                    WeatherJson.parse(weatherClient.fetch())
                } catch (_: Exception) {
                    null
                }
            }
            if (parsed != null) {
                weather = parsed
                prefs.setWeather(parsed.rawJson, System.currentTimeMillis())
                onWeather?.invoke()
            }
        }
    }

    fun launchTitle(context: Context, id: String, title: String, meta: String, synopsis: String, ambient: Int, art: String) {
        remember(LocalPlay(id, title, meta, synopsis, ambient, art, System.currentTimeMillis()))
        openTitle(context, null, imdbKey(id), watchMediaType(id, -1), title, null, null, stream = true, subtitle = meta)
    }

    fun launchCard(context: Context, card: TitleCard) {
        remember(
            LocalPlay(
                card.id, card.name, card.meta, card.synopsis, card.ambient, card.art.name, System.currentTimeMillis(),
                card.posterUri, card.backgroundUri, imdbKey(card.id, card.imdbId),
            ),
        )
        openTitle(
            context,
            card.intentUri,
            imdbKey(card.id, card.imdbId),
            card.deeplinkType,
            card.name,
            card.posterUri,
            card.backgroundUri,
            stream = true,
            subtitle = card.meta,
        )
    }

    fun launchDetail(context: Context, card: TitleCard) {
        openTitle(
            context,
            card.intentUri,
            imdbKey(card.id, card.imdbId),
            card.deeplinkType,
            card.name,
            card.posterUri,
            card.backgroundUri,
            stream = false,
            subtitle = card.meta,
        )
    }

    fun launchCw(context: Context, item: CwItem) {
        rememberContinue(item)
        openWatched(context, item, stream = true)
    }

    fun launchDetail(context: Context, item: CwItem) {
        openWatched(context, item, stream = false)
    }

    private fun rememberContinue(item: CwItem) {
        if (item.programTable != "local" && !usingStarters) {
            remember(item.asPlay())
        } else if (usingStarters || item.programTable == "local" || item.intentUri.isNullOrBlank()) {
            remember(item.asPlay())
        }
    }

    private fun openWatched(context: Context, item: CwItem, stream: Boolean) {
        openTitle(
            context,
            item.intentUri,
            imdbKey(item.id, item.imdbId),
            continueMediaType(item),
            item.title,
            item.posterUri,
            item.backgroundUri,
            stream,
            item.subtitle,
        )
    }

    private fun openTitle(
        context: Context,
        intentUri: String?,
        imdbId: String?,
        kind: String,
        title: String,
        poster: String?,
        backdrop: String?,
        stream: Boolean,
        subtitle: String?,
    ) {
        when (val plan = CineLiveLinks.plan(intentUri, imdbId, kind, stream, subtitle)) {
            is CineLiveLaunch.Direct -> {
                if (Intents.openDirect(context, plan, title, poster, backdrop, playerPackage())) return
            }
            is CineLiveLaunch.ExactIntent -> {
                if (Intents.launchWatchIntent(context, plan.uri)) return
            }
            CineLiveLaunch.PlayerHome -> Unit
        }
        openPlayer(context, title)
    }

    fun launchQuery(context: Context, query: String) {
        val title = query.trim()
        if (title.isEmpty()) return
        remember(LocalPlay("query:${title.lowercase()}", title, "Search", "Opened from search", 0x8FD3FF, "City", System.currentTimeMillis()))
        openPlayer(context, title)
    }

    fun launchApp(context: Context, entry: AppEntry) {
        if (!Intents.launchApp(context, entry.packageName, entry.activityName)) {
            onToast?.invoke("Couldn't open ${entry.label}")
        }
    }

    fun syncTrakt(username: String, clientId: String, onStatus: (String) -> Unit) {
        prefs.setTrakt(username, clientId)
        val user = username.trim()
        val key = clientId.trim()
        if (user.isEmpty()) {
            onStatus("Enter a Trakt username to pull public watch history.")
            return
        }
        if (key.isEmpty()) {
            onStatus("Trakt needs a free Client ID from trakt.tv/oauth/applications. Paste it above, then sync again.")
            return
        }
        onStatus("Syncing Trakt…")
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                try {
                    Result.success(parseTraktHistory(traktClient.history(user, key)))
                } catch (error: Exception) {
                    Result.failure(error)
                }
            }
            parsed.fold(
                onSuccess = { picks ->
                    if (picks.isEmpty()) {
                        val message = "Trakt returned no public history for @$user."
                        syncMessage = message
                        onStatus(message)
                    } else {
                        rememberAll(picks.asReversed().map { it.toPlay() })
                        val message = "Synced ${picks.size} titles from Trakt (@$user)"
                        syncMessage = message
                        onStatus(message)
                    }
                },
                onFailure = { error ->
                    val message = error.message?.ifBlank { null } ?: "Trakt sync failed"
                    syncMessage = message
                    onStatus(message)
                },
            )
        }
    }

    fun resetStarters() {
        local = emptyList()
        prefs.setLocalPlays("")
        hidden = emptySet()
        prefs.setHidden(hidden)
        forceStarters = remote.isEmpty()
        rebuildCw()
        val message = if (!usingStarters) "Continue Watching refreshed" else "Starter cards restored"
        syncMessage = message
        onContinue?.invoke()
        onToast?.invoke(message)
    }

    fun remove(item: CwItem) {
        hidden = hidden + item.id
        prefs.setHidden(hidden)
        local = local.filter { it.id != item.id && !it.title.equals(item.title, ignoreCase = true) }
        prefs.setLocalPlays(encodeLocalPlays(local))
        if (item.watchNextId != null) {
            scope.launch(Dispatchers.IO) { watchRepo.delete(item) }
        }
        rebuildCw()
        onContinue?.invoke()
        onToast?.invoke("Removed from Continue Watching")
    }

    fun togglePin(packageName: String) {
        val current = dock.map { it.packageName }.toMutableList()
        val adding = packageName !in current
        if (adding) current.add(packageName) else current.remove(packageName)
        if (packageName == Packages.CINE_LIVE) prefs.setCineUnpinned(!adding)
        val label = apps.firstOrNull { it.packageName == packageName }?.label.orEmpty()
        if (Pins.isTizenTube(packageName, label)) prefs.setTizenUnpinned(!adding)
        prefs.setPins(current)
        val byPkg = apps.associateBy { it.packageName }
        dock = current.mapNotNull { byPkg[it] }
        sounds.play(Sounds.TOGGLE)
        val name = byPkg[packageName]?.label ?: label.ifBlank { "App" }
        onToast?.invoke(if (adding) "$name pinned to Dock" else "$name removed from Dock")
        onApps?.invoke()
    }

    fun movePin(packageName: String, delta: Int) {
        val current = dock.map { it.packageName }.toMutableList()
        val index = current.indexOf(packageName)
        val next = index + delta
        if (index < 0 || next !in current.indices) return
        val moved = current.removeAt(index)
        current.add(next, moved)
        prefs.setPins(current)
        val byPkg = apps.associateBy { it.packageName }
        dock = current.mapNotNull { byPkg[it] }
        sounds.play(Sounds.NAV_TICK)
        onApps?.invoke()
    }

    fun toggleWatch(id: String) {
        watchlist = if (id in watchlist) watchlist - id else watchlist + id
        prefs.setWatchlist(watchlist)
        sounds.play(Sounds.TOGGLE)
        onToast?.invoke(if (id in watchlist) "Added to Watchlist" else "Removed from Watchlist")
    }

    fun toggleSounds() {
        soundsOn = !soundsOn
        sounds.enabled = soundsOn
        if (!soundsOn) sounds.stopAmbient()
        sounds.play(Sounds.TOGGLE)
        prefs.setSounds(soundsOn)
        onTheme?.invoke()
    }

    fun applyTheme(next: GlassTheme) {
        if (theme == next) return
        theme = next
        prefs.setTheme(next.id)
        sounds.play(Sounds.TOGGLE)
        onTheme?.invoke()
    }

    fun applyHomeBackground(next: HomeBackground) {
        if (homeBackground == next) return
        homeBackground = next
        prefs.setHomeBackground(next.id)
        sounds.play(Sounds.TOGGLE)
        onTheme?.invoke()
    }

    fun applyPack(next: WallpaperPack) {
        if (pack == next) return
        pack = next
        prefs.setPack(next.id)
        sounds.play(Sounds.TOGGLE)
        onTheme?.invoke()
    }

    fun cycleTimeout() {
        timeout = timeout.next()
        prefs.setTimeout(timeout.id)
        sounds.play(Sounds.TOGGLE)
        onTheme?.invoke()
    }

    fun searchHits(query: String): List<SearchHit> = hitsFor(query, emptyList())

    fun searchLive(query: String, onResult: (List<SearchHit>) -> Unit) {
        searchJob?.cancel()
        val trimmed = query.trim()
        val gen = ++searchGen
        onResult(searchHits(trimmed))
        if (trimmed.length < 2) return
        searchJob = scope.launch {
            delay(300)
            val remote = withContext(Dispatchers.IO) {
                try {
                    val movieJson = NetGate.executor.submit<String?> { fetchCatalog(cinemetaUrl("movie", trimmed)) }.get()
                    val seriesJson = NetGate.executor.submit<String?> { fetchCatalog(cinemetaUrl("series", trimmed)) }.get()
                    val movies = movieJson?.let { parseCinemeta(it, "movie", 8).map { card -> card.toCard() } }.orEmpty()
                    val shows = seriesJson?.let { parseCinemeta(it, "series", 8).map { card -> card.toCard() } }.orEmpty()
                    movies + shows
                } catch (_: OutOfMemoryError) {
                    cache.evictAll()
                    emptyList()
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            if (remote.isEmpty() || gen != searchGen) return@launch
            remote.forEach { searchCards[it.id] = it }
            onResult(hitsFor(trimmed, remote))
        }
    }

    fun loadHeroArt(sources: List<HeroArtSource>, onReady: (Bitmap?) -> Unit) {
        if (sources.isEmpty()) {
            main.post { onReady(null) }
            return
        }
        for (source in sources) {
            cache.get(heroCacheKey(source.url))?.let {
                onReady(it)
                return
            }
        }
        NetGate.executor.execute {
            var bitmap: Bitmap? = null
            for (source in sources) {
                val key = heroCacheKey(source.url)
                val cached = cache.get(key)
                if (cached != null) {
                    bitmap = cached
                    break
                }
                val poster = source.kind == HeroArtKind.POSTER
                val logo = source.kind == HeroArtKind.LOGO
                bitmap = try {
                    images.fetch(
                        key,
                        source.url,
                        when {
                            logo -> LOGO_MAX_W
                            poster -> POSTER_MAX_W
                            else -> HERO_MAX_W
                        },
                        when {
                            logo -> LOGO_MAX_H
                            poster -> POSTER_MAX_H
                            else -> HERO_MAX_H
                        },
                        if (logo) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565,
                        exact = !poster && !logo,
                    )
                } catch (_: OutOfMemoryError) {
                    cache.evictAll()
                    null
                } catch (_: Throwable) {
                    null
                }
                if (bitmap != null) break
            }
            val ready = bitmap
            main.post { onReady(ready) }
        }
    }

    fun icon(entry: AppEntry): Bitmap? = try {
        cache.get("icon:${entry.packageName}") ?: appsRepo.decodeIcon(entry, 96)?.also { cache.put("icon:${entry.packageName}", it) }
    } catch (_: OutOfMemoryError) {
        cache.evictAll()
        null
    } catch (_: Throwable) {
        null
    }

    fun ensureMovies() = ensureTab(shows = false)

    fun ensureShows() = ensureTab(shows = true)

    fun trimCatalogImages() {
        val keep = HashSet<String>()
        cw.forEach { keep += "poster:${it.id}" }
        cache.evictUnless(keep)
    }

    fun trimMemory() {
        cache.evictAll()
    }

    fun checkUpdate(source: String, onStatus: (String) -> Unit, onReady: (java.io.File) -> Unit) {
        updater.check(source, onStatus, onReady)
    }

    fun refreshAudio() = audioMonitor.refresh()

    private fun CwItem.asPlay() = LocalPlay(
        id = id,
        title = title,
        meta = subtitle,
        synopsis = synopsis,
        ambient = ambient,
        art = art.name,
        at = System.currentTimeMillis(),
        posterUri = posterUri,
        backgroundUri = backgroundUri,
        imdbId = imdbId ?: imdbKey(id),
        logoUri = logoUri ?: logoUrl(imdbId ?: imdbKey(id)),
    )

    private var artResolveGen = 0

    private fun resolveContinueArt() {
        val pending = cw.filter { item ->
            val id = item.imdbId ?: imdbKey(item.id)
            id == null || isLowResArt(item.backgroundUri) || item.logoUri.isNullOrBlank()
        }
        if (pending.isEmpty()) return
        val gen = ++artResolveGen
        scope.launch(Dispatchers.IO) {
            val found = HashMap<String, ResolvedArt>()
            for (item in pending.take(16)) {
                val resolved = resolveArt(item) ?: continue
                found[item.id] = resolved
            }
            if (found.isEmpty() || gen != artResolveGen) return@launch
            withContext(Dispatchers.Main) {
                if (gen != artResolveGen) return@withContext
                cw = cw.map { item ->
                    val hit = found[item.id] ?: return@map item
                    item.copy(
                        posterUri = hit.poster ?: item.posterUri,
                        backgroundUri = hit.background ?: item.backgroundUri,
                        imdbId = hit.imdbId ?: item.imdbId,
                        logoUri = hit.logo ?: item.logoUri,
                    )
                }
                local = local.map { play ->
                    val hit = found[play.id] ?: return@map play
                    play.copy(
                        posterUri = hit.poster ?: play.posterUri,
                        backgroundUri = hit.background ?: play.backgroundUri,
                        imdbId = hit.imdbId ?: play.imdbId,
                        logoUri = hit.logo ?: play.logoUri,
                    )
                }
                prefs.setLocalPlays(encodeLocalPlays(local))
                onContinue?.invoke()
            }
        }
    }

    private data class ResolvedArt(
        val imdbId: String?,
        val poster: String?,
        val background: String?,
        val logo: String?,
    )

    private fun resolveArt(item: CwItem): ResolvedArt? {
        var imdb = item.imdbId ?: imdbKey(item.id)
        var poster = highResPosterUrl(item.posterUri)
        var background = if (isLowResArt(item.backgroundUri)) null else highResBackdropUrl(item.backgroundUri, "w1280")
        var logo = item.logoUri
        if (imdb == null) {
            val hit = lookupTitle(item.title) ?: return null
            val card = hit.toCard()
            imdb = card.imdbId
            poster = poster ?: highResPosterUrl(card.posterUri)
            background = background ?: highResBackdropUrl(card.backgroundUri, "w1280")
        }
        if (imdb != null) {
            background = background ?: "https://images.metahub.space/background/large/$imdb/img"
            poster = poster ?: "https://images.metahub.space/poster/large/$imdb/img"
            logo = logo ?: logoUrl(imdb)
        }
        if (background == null && poster == null && logo == null && imdb == null) return null
        return ResolvedArt(imdb, poster, background, logo)
    }

    private fun fetchLogo(imdb: String): String? {
        for (kind in listOf("series", "movie")) {
            val json = try {
                NetGate.executor.submit<String?> { cinemeta.fetch(cinemetaMetaUrl(kind, imdb)) }.get()
            } catch (_: Throwable) {
                null
            } ?: continue
            val logo = cinemetaLogo(json)
            if (!logo.isNullOrBlank()) return logo
        }
        return logoUrl(imdb)
    }

    private fun lookupTitle(title: String): CinemetaMeta? {
        val needle = title.trim()
        if (needle.length < 2) return null
        for (kind in listOf("movie", "series")) {
            val json = try {
                NetGate.executor.submit<String?> { fetchCatalog(cinemetaUrl(kind, needle)) }.get()
            } catch (_: Throwable) {
                null
            } ?: continue
            val match = parseCinemeta(json, kind, 6).firstOrNull { exactTitleMatch(needle, it.name) }
            if (match != null) return match
        }
        return null
    }

    private fun remember(play: LocalPlay) {
        rememberAll(listOf(play))
    }

    private fun rememberAll(plays: List<LocalPlay>) {
        if (plays.isEmpty()) return
        forceStarters = false
        var next = local
        plays.forEach { next = bumpLocalPlay(next, it) }
        local = next
        prefs.setLocalPlays(encodeLocalPlays(local))
        rebuildCw()
        onContinue?.invoke()
    }

    private fun rebuildCw() {
        val localItems = local.map { it.asContinue() }.filter { it.id !in hidden }
        val remoteItems = remote.filter { it.id !in hidden }
        val real = if (forceStarters && remoteItems.isEmpty()) {
            emptyList()
        } else {
            mergeRealContinue(localItems, remoteItems, CONTINUE_LIMIT)
        }
        if (real.isNotEmpty()) {
            usingStarters = false
            forceStarters = false
            cw = real
        } else {
            usingStarters = true
            cw = Catalog.starterRow.filter { it.id !in hidden }
        }
        resolveContinueArt()
    }

    private fun ensureTab(shows: Boolean) {
        val rows = if (shows) showRows else movieRows
        val already = if (shows) showsStarted else moviesStarted
        val loading = if (shows) showsLoading else moviesLoading
        if (already && (loading || rows.any { it.isNotEmpty() })) return
        if (shows) {
            showsStarted = true
            showsLoading = true
        } else {
            moviesStarted = true
            moviesLoading = true
        }
        onCatalog?.invoke()
        val feeds = if (shows) showFeeds() else movieFeeds()
        val pending = if (shows) showsPending else moviesPending
        pending.set(feeds.size)
        for (feed in feeds) {
            NetGate.executor.execute {
                try {
                    val cached = catalogDisk.read(feed.key)
                    if (!cached.isNullOrBlank()) {
                        val cards = parseSafe(cached, feed.type)
                        main.post {
                            catalogs[feed.key] = cards
                            publishCatalog()
                        }
                    }
                    val json = fetchCatalog(feed.url)
                    if (!json.isNullOrBlank()) {
                        catalogDisk.write(feed.key, json)
                        val cards = parseSafe(json, feed.type)
                        main.post {
                            catalogs[feed.key] = cards
                            publishCatalog()
                        }
                    }
                } catch (_: OutOfMemoryError) {
                    cache.evictAll()
                } catch (_: Throwable) {
                } finally {
                    if (pending.decrementAndGet() == 0) {
                        main.post {
                            if (shows) showsLoading = false else moviesLoading = false
                            publishCatalog()
                        }
                    }
                }
            }
        }
    }

    private data class CatalogFeed(val key: String, val type: String, val url: String)

    private fun movieFeeds(): List<CatalogFeed> = listOf(
        CatalogFeed("movie", "movie", cinemetaUrl("movie")),
        CatalogFeed("movie-action", "movie", cinemetaGenreUrl("movie", "Action")),
        CatalogFeed("movie-adventure", "movie", cinemetaGenreUrl("movie", "Adventure")),
        CatalogFeed("movie-scifi", "movie", cinemetaGenreUrl("movie", "Sci-Fi")),
        CatalogFeed("movie-fantasy", "movie", cinemetaGenreUrl("movie", "Fantasy")),
        CatalogFeed("movie-comedy", "movie", cinemetaGenreUrl("movie", "Comedy")),
        CatalogFeed("movie-horror", "movie", cinemetaGenreUrl("movie", "Horror")),
        CatalogFeed("movie-thriller", "movie", cinemetaGenreUrl("movie", "Thriller")),
        CatalogFeed("movie-drama", "movie", cinemetaGenreUrl("movie", "Drama")),
    )

    private fun showFeeds(): List<CatalogFeed> = listOf(
        CatalogFeed("series", "series", cinemetaUrl("series")),
        CatalogFeed("series-action", "series", cinemetaGenreUrl("series", "Action")),
        CatalogFeed("series-adventure", "series", cinemetaGenreUrl("series", "Adventure")),
        CatalogFeed("series-scifi", "series", cinemetaGenreUrl("series", "Sci-Fi")),
        CatalogFeed("series-fantasy", "series", cinemetaGenreUrl("series", "Fantasy")),
        CatalogFeed("series-comedy", "series", cinemetaGenreUrl("series", "Comedy")),
        CatalogFeed("series-horror", "series", cinemetaGenreUrl("series", "Horror")),
        CatalogFeed("series-thriller", "series", cinemetaGenreUrl("series", "Thriller")),
        CatalogFeed("series-drama", "series", cinemetaGenreUrl("series", "Drama")),
    )

    private fun parseSafe(json: String, type: String): List<TitleCard> = try {
        parseCinemeta(json, type, ROW_CAP).map { it.toCard() }
    } catch (_: OutOfMemoryError) {
        cache.evictAll()
        emptyList()
    } catch (_: Throwable) {
        emptyList()
    }

    private fun fetchCatalog(url: String): String? = try {
        cinemeta.fetch(url)
    } catch (_: OutOfMemoryError) {
        cache.evictAll()
        null
    } catch (_: Throwable) {
        null
    }

    private fun publishCatalog() {
        movies = mergeTitles(channelMovies, catalogs["movie"].orEmpty()).take(ROW_CAP)
        shows = mergeTitles(channelShows, catalogs["series"].orEmpty()).take(ROW_CAP)
        movieRows = listOf(
            movies,
            mergeTitles(catalogs["movie-action"].orEmpty(), catalogs["movie-adventure"].orEmpty()).take(ROW_CAP),
            mergeTitles(catalogs["movie-scifi"].orEmpty(), catalogs["movie-fantasy"].orEmpty()).take(ROW_CAP),
            catalogs["movie-comedy"].orEmpty().take(ROW_CAP),
            mergeTitles(catalogs["movie-horror"].orEmpty(), catalogs["movie-thriller"].orEmpty()).take(ROW_CAP),
            catalogs["movie-drama"].orEmpty().take(ROW_CAP),
        )
        showRows = listOf(
            shows,
            mergeTitles(catalogs["series-action"].orEmpty(), catalogs["series-adventure"].orEmpty()).take(ROW_CAP),
            mergeTitles(catalogs["series-scifi"].orEmpty(), catalogs["series-fantasy"].orEmpty()).take(ROW_CAP),
            catalogs["series-comedy"].orEmpty().take(ROW_CAP),
            mergeTitles(catalogs["series-horror"].orEmpty(), catalogs["series-thriller"].orEmpty()).take(ROW_CAP),
            catalogs["series-drama"].orEmpty().take(ROW_CAP),
        )
        onCatalog?.invoke()
    }

    private fun mergeTitles(channel: List<TitleCard>, live: List<TitleCard>): List<TitleCard> {
        val seen = HashSet<String>()
        val out = ArrayList<TitleCard>()
        for (card in channel + live) {
            if (!seen.add(card.name.trim().lowercase())) continue
            out += card
        }
        return out
    }

    private fun hitsFor(query: String, extra: List<TitleCard>): List<SearchHit> {
        val titles = buildList {
            if (!usingStarters) cw.forEach { add(SearchTitle(it.id, it.title, it.subtitle)) }
            val seen = HashSet<String>()
            (movies + shows + movieRows.flatten() + showRows.flatten()).forEach { card ->
                if (seen.add(card.name.trim().lowercase())) add(SearchTitle(card.id, card.name, card.meta))
            }
        }
        val local = search(query, titles, apps.map { AppRef(it.label, it.packageName) })
        if (extra.isEmpty()) return local
        val remoteHits = extra.map { card ->
            SearchHit.TitleHit(
                id = card.id,
                name = card.name,
                meta = card.meta,
                posterUri = card.posterUri,
                kind = card.deeplinkType,
                synopsis = card.synopsis,
                imdbId = card.imdbId,
            )
        }
        val names = remoteHits.map { it.name.lowercase() }.toSet()
        val rest = local.filterNot { it is SearchHit.TitleHit && it.name.lowercase() in names }
        return (remoteHits + rest).take(18)
    }

    private fun TraktPick.toPlay(): LocalPlay {
        val art = artForTitle(title)
        return LocalPlay(
            id = "trakt:${title.lowercase()}",
            title = title,
            meta = subtitle,
            synopsis = "From your public Trakt history",
            ambient = 0x8FD3FF,
            art = art.name,
            at = System.currentTimeMillis(),
        )
    }

    private fun openPlayer(context: Context, title: String) {
        val pkg = playerPackage()
        val label = playerLabel()
        val entry = playerEntry()
        val opened = if (Pins.isCineLive(pkg, label)) {
            Intents.launchCineLive(context)
        } else if (entry != null) {
            Intents.launchApp(context, entry.packageName, entry.activityName)
        } else {
            Intents.launchApp(context, pkg, null)
        }
        if (opened) onToast?.invoke("Opening $title in $label")
        else onToast?.invoke("$label isn't installed. Open Sync Movie Player to choose an app")
    }

    private fun loadCachedWeather(): WeatherSnapshot {
        return prefs.weatherJson()?.let { WeatherJson.parse(it) } ?: WeatherSnapshot.unavailable()
    }
}
