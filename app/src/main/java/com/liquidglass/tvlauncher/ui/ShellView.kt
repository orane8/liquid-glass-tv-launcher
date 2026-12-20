package com.liquidglass.tvlauncher.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.liquidglass.tvlauncher.R
import com.liquidglass.tvlauncher.data.Intents
import com.liquidglass.tvlauncher.logic.Catalog
import com.liquidglass.tvlauncher.logic.CwItem
import com.liquidglass.tvlauncher.logic.Dir
import com.liquidglass.tvlauncher.logic.FocusRoute
import com.liquidglass.tvlauncher.logic.Scene
import com.liquidglass.tvlauncher.logic.Sounds
import com.liquidglass.tvlauncher.logic.TitleCard
import com.liquidglass.tvlauncher.logic.HERO_MAX_H
import com.liquidglass.tvlauncher.logic.HERO_MAX_W
import com.liquidglass.tvlauncher.logic.POSTER_CARD_H_DP
import com.liquidglass.tvlauncher.logic.HERO_PREVIEW_DEBOUNCE_MS
import com.liquidglass.tvlauncher.logic.HeroPreview
import com.liquidglass.tvlauncher.logic.ArtFocusGate
import com.liquidglass.tvlauncher.logic.heroArtSources
import com.liquidglass.tvlauncher.logic.heroCacheKey
import com.liquidglass.tvlauncher.logic.logoUrl
import com.liquidglass.tvlauncher.logic.HeroArtKind
import com.liquidglass.tvlauncher.logic.HeroArtSource
import com.liquidglass.tvlauncher.logic.HomeBackground
import com.liquidglass.tvlauncher.logic.LOGO_MAX_H
import com.liquidglass.tvlauncher.logic.LOGO_MAX_W
import com.liquidglass.tvlauncher.logic.homeMetaLine
import com.liquidglass.tvlauncher.logic.imdbKey
import com.liquidglass.tvlauncher.logic.TvFocusRouter
import com.liquidglass.tvlauncher.logic.scenesFor
import com.liquidglass.tvlauncher.session.Controller
import com.liquidglass.tvlauncher.ui.Posters
import android.text.format.DateFormat
import java.util.Calendar
import java.util.Locale

class ShellView(context: Activity, private val controller: Controller) : LauncherShell(context) {
    enum class Page { Home, Movies, Shows, Apps }

    var page: Page = Page.Home
        private set
    override var idle: Boolean = false
        private set

    private val activity = context
    private val handler = Handler(Looper.getMainLooper())
    private val navButtons = ArrayList<TextView>()
    private var movieFocus: TitleCard? = null
    private var showFocus: TitleCard? = null
    private var sceneIndex = 0
    private var shownArt: String = ""
    private val artGate = ArtFocusGate()
    private val cardGate = ArtFocusGate()
    private var linkText = "Wi-Fi"
    private var clockText = ""
    private var billboard = Catalog.nightAgent

    private val heroArt = ImageView(context)
    private val heroFade = ImageView(context)
    private val heroScrim = View(context)
    private val bottomScrim = View(context)
    private val scenicBg = ImageView(context)
    private val meshBg = View(context)
    private val oledBg = View(context)
    private val homeVignette = View(context)
    private val homeCardArt = ImageView(context)
    private val homeCardFade = ImageView(context)
    private val heroLogo = ImageView(context)
    private val heroDots = LinearLayout(context)
    private val statusLine: TextView
    private lateinit var dockLabel: TextView
    private val heroTitle: TextView
    private val heroSynopsis: TextView
    private val heroMeta: TextView
    private val heroProgress: View
    private val heroSource: TextView
    private val resume: TextView
    private val details: TextView
    private val syncButton: TextView
    private val playerCaption: TextView
    private val cwCount: TextView
    private val cwRow: RowRecyclerView
    private val cwAdapter: CwAdapter
    private val dockRow: RowRecyclerView
    private val dockAdapter: DockAdapter
    private val homeBlock: LinearLayout
    private lateinit var topNav: FrameLayout
    private lateinit var homeScroller: LinearLayout
    private lateinit var cwSection: LinearLayout
    private lateinit var movieScroller: NestedScrollView
    private lateinit var showScroller: NestedScrollView
    private lateinit var movieStrips: List<HubStrip>
    private lateinit var showStrips: List<HubStrip>
    private val titlePool = RecyclerView.RecycledViewPool().apply { setMaxRecycledViews(0, 12) }
    private val bandMemory = IntArray(TvFocusRouter.HOME_BANDS)
    private val movieMemory = IntArray(TvFocusRouter.HUB_BANDS)
    private val showMemory = IntArray(TvFocusRouter.HUB_BANDS)
    private var heroCard: TitleCard? = null
    private var queuedItem: CwItem? = null
    private var queuedCard: TitleCard? = null
    private val heroDebounce = Runnable { flushHero() }
    private val hubBlock: LinearLayout
    private val heroContainer: LinearLayout
    private val rowsContainer: FrameLayout
    private val hubFloor: View
    private val featureTitle: TextView
    private val featureMeta: TextView
    private val featureSynopsis: TextView
    private val appsBlock: FrameLayout
    private val appsGrid: GridRecyclerView
    private val appAdapter: AppAdapter
    private lateinit var pinnedRow: RowRecyclerView
    private lateinit var pinnedAdapter: DockAdapter
    private lateinit var appsPinnedLabel: TextView
    private lateinit var appsAllLabel: TextView
    private val featurePlay: TextView
    private val featureDetails: TextView
    private lateinit var dockName: TextView
    private lateinit var dockHost: FrameLayout
    private val dockWrap: LinearLayout
    private val hubPreview = HeroPreview()
    private var heroHold: Bitmap? = null
    private var heroGen = 0
    private var cardHold: Bitmap? = null
    private var cardGen = 0
    private var rotateIndex = 0
    private var rotationPaused = false
    private val rotateTick = object : Runnable {
        override fun run() {
            if (canRotate()) {
                val items = cwAdapter.snapshot()
                if (items.size > 1) {
                    rotateIndex = (rotateIndex + 1) % items.size
                    showBillboard(items[rotateIndex])
                }
            }
            handler.postDelayed(this, 9_000L)
        }
    }
    private val resumeRotation = Runnable { rotationPaused = false }
    private var spotlightCard: TitleCard? = null
    private val idleLayer: FrameLayout
    private val idleImageA: ImageView
    private val idleImageB: ImageView
    private val idleClock: TextView
    private val idleDate: TextView
    private val idleWeather: TextView
    private val idleForecast: TextView
    private val idlePill: TextView
    private val idleCredit: TextView
    private val toastView: TextView
    private var toastToken = 0
    private var idleFront = 0

    private val idleRunnable = Runnable { if (!idle) enterIdle() }
    private val clockRunnable = object : Runnable {
        override fun run() {
            paintClock()
            val wait = 60_000L - (System.currentTimeMillis() % 60_000L)
            handler.postDelayed(this, wait.coerceAtLeast(1_000L))
        }
    }
    private val sceneRunnable = object : Runnable {
        override fun run() {
            if (!idle) return
            val scenes = scenesFor(controller.pack)
            if (scenes.size > 1) {
                sceneIndex = (sceneIndex + 1) % scenes.size
                crossfadeScene(scenes[sceneIndex])
            }
            handler.postDelayed(this, 12_000L)
        }
    }

    init {
        setBackgroundColor(WINDOW)
        clipChildren = false
        descendantFocusability = FOCUS_AFTER_DESCENDANTS
        heroArt.scaleType = ImageView.ScaleType.CENTER_CROP
        heroFade.scaleType = ImageView.ScaleType.CENTER_CROP
        heroFade.alpha = 0f
        scenicBg.scaleType = ImageView.ScaleType.CENTER_CROP
        homeCardArt.scaleType = ImageView.ScaleType.CENTER_CROP
        homeCardFade.scaleType = ImageView.ScaleType.CENTER_CROP
        homeCardFade.alpha = 0f
        heroLogo.scaleType = ImageView.ScaleType.FIT_START
        heroLogo.adjustViewBounds = true
        addView(scenicBg, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(meshBg, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(oledBg, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(heroArt, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(heroFade, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(heroScrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(bottomScrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(homeVignette, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        hubFloor = View(context).apply {
            visibility = GONE
            isClickable = false
            chrome()
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00070B14, 0xFF070B14.toInt(), 0xFF070B14.toInt(), 0xFF070B14.toInt()),
            )
        }
        addView(hubFloor, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        paintAtmosphere()

        val pageColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            chrome()
            clipChildren = false
            setPadding(dp(44), 0, dp(44), 0)
        }
        topNav = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, px(56f))
            chrome()
        }
        statusLine = TextView(context).apply {
            text = "--:--   ·   —°"
            styleBody(13f, bold = true)
            includeFontPadding = false
            maxLines = 1
            chrome()
        }
        val status = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassDrawable(0x66141C28, 0x55FFFFFF, dpf(16f))
            setPadding(dp(10), dp(4), dp(10), dp(4))
            chrome()
            addView(statusLine)
        }
        topNav.addView(status, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.START or Gravity.CENTER_VERTICAL))
        val navPill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            chrome()
            background = glassDrawable(0x66101620, 0x33FFFFFF, dpf(18f))
            setPadding(dp(4), dp(3), dp(4), dp(3))
        }
        listOf("Home", "Movies", "Shows", "Apps").forEachIndexed { index, name ->
            val button = TextView(context).apply {
                text = name
                asPill(Color.TRANSPARENT, radiusDp = 16f)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
                includeFontPadding = false
                setPadding(dp(12), dp(2), dp(12), dp(2))
                setOnClickListener { onNav(index) }
            }
            navPill.addView(button, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(2)
            })
            navButtons += button
        }
        topNav.addView(
            navPill,
            FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )
        val actionsRight = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            chrome()
        }
        listOf("Search" to 4, "Control" to 5).forEach { (label, index) ->
            val button = TextView(context).apply {
                text = label
                contentDescription = if (index == 4) "Search" else "Control Center"
                asPill(0x66101620, radiusDp = 16f)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
                includeFontPadding = false
                setPadding(dp(12), dp(4), dp(12), dp(4))
                setOnClickListener { onNav(index) }
            }
            actionsRight.addView(button, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(8)
            })
            navButtons += button
        }
        navButtons.forEach { it.id = View.generateViewId() }
        topNav.addView(actionsRight, FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL))
        pageColumn.addView(topNav)

        heroSource = TextView(context).apply {
            text = "CONTINUE WATCHING"
            styleBody(11f, 0xB3FFFFFF.toInt(), bold = true)
            includeFontPadding = false
            letterSpacing = 0.16f
            chrome()
        }
        heroTitle = TextView(context).apply {
            styleBody(32f, bold = true)
            includeFontPadding = false
            maxLines = 1
            chrome()
        }
        heroSynopsis = TextView(context).apply {
            styleBody(13f, 0xD0FFFFFF.toInt())
            includeFontPadding = false
            maxLines = 2
            chrome()
        }
        heroMeta = TextView(context).apply {
            styleBody(12f, 0xA6FFFFFF.toInt())
            includeFontPadding = false
            maxLines = 1
            chrome()
        }
        resume = TextView(context).apply {
            text = "▶   Resume"
            asPill(0xF2FFFFFF.toInt(), 0xFF12141A.toInt())
            setPadding(dp(12), dp(4), dp(12), dp(4))
            includeFontPadding = false
            setOnClickListener {
                val card = heroCard
                if (card != null) controller.launchCard(activity, card) else controller.launchCw(activity, billboard)
            }
        }
        resume.id = View.generateViewId()
        details = TextView(context).apply {
            text = "Details"
            asPill(0x33FFFFFF)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            includeFontPadding = false
            setOnClickListener {
                val card = heroCard
                when {
                    card != null && imdbKey(card.id, card.imdbId) != null -> controller.launchDetail(activity, card)
                    card == null && imdbKey(billboard.id) != null -> controller.launchDetail(activity, billboard)
                    card != null -> openQuick(card.toContinue(), false)
                    else -> openQuick(billboard, controller.cw.any { it.id == billboard.id })
                }
            }
        }
        details.id = View.generateViewId()
        syncButton = TextView(context).apply {
            text = "Sync"
            asPill(0x33FFFFFF)
            setPadding(dp(12), dp(4), dp(12), dp(4))
            includeFontPadding = false
            setOnClickListener { openSync() }
            visibility = GONE
        }
        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            chrome()
            addView(resume)
            addView(details, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) })
        }
        playerCaption = TextView(context).apply { styleBody(12f, 0xCCFFFFFF.toInt()); chrome() }
        cwCount = TextView(context).apply { styleBody(12f, 0x99FFFFFF.toInt()); chrome() }
        cwAdapter = CwAdapter(controller.cache, { item -> controller.launchCw(activity, item) }, { item ->
            openQuick(item, true)
        }, ::focusContinue)
        cwRow = RowRecyclerView(context).apply {
            layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.VERTICAL, false)
            adapter = cwAdapter
            prepareBand()
            clipChildren = false
            clipToPadding = false
            leaveUp = { navButtons.getOrNull(5) ?: navButtons.lastOrNull() }
            leaveDown = { dockRow.findViewHolderForAdapterPosition(0)?.itemView ?: resume }
            leaveLeft = { resume }
            setPadding(dp(4), dp(2), dp(4), dp(2))
            setItemViewCacheSize(4)
            (layoutManager as LinearLayoutManager).initialPrefetchItemCount = 4
        }
        val cwHeader = TextView(context).apply {
            text = "Up Next"
            styleBody(14f, 0xF2FFFFFF.toInt(), bold = true)
            includeFontPadding = false
            maxLines = 1
            chrome()
        }
        cwSection = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            chrome()
            clipChildren = false
            clipToPadding = false
            background = glassDrawable(0x99101620.toInt(), 0x55FFFFFF, dpf(28f), 1)
            setPadding(dp(12), dp(12), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 34f).apply {
                marginStart = dp(14)
            }
            addView(cwHeader)
            addView(cwRow)
        }
        heroProgress = View(context).apply {
            setBackgroundColor(0xE6FFFFFF.toInt())
            pivotX = 0f
            visibility = GONE
            chrome()
        }
        val cardScrim = View(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00070B14, 0x33070B14, 0xCC070B14.toInt(), 0xF2070B14.toInt()),
            )
        }
        heroDots.orientation = LinearLayout.HORIZONTAL
        heroDots.gravity = Gravity.CENTER_VERTICAL
        val cardCopy = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
            setPadding(dp(18), dp(12), dp(18), dp(14))
            addView(heroLogo, LinearLayout.LayoutParams(dp(220), dp(64)))
            addView(heroTitle, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
            addView(heroMeta, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })
            addView(heroProgress, LinearLayout.LayoutParams(dp(168), dp(3)).apply { topMargin = dp(8) })
            addView(actions, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
            addView(heroDots, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
                gravity = Gravity.END
            })
        }
        homeBlock = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            chrome()
            clipChildren = true
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            background = glassDrawable(0x66101620, 0x66FFFFFF, dpf(28f), 1)
            layoutParams = LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 64f)
            addView(FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
                addView(homeCardArt, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                addView(homeCardFade, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                addView(cardScrim, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                addView(cardCopy, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            })
        }
        heroSource.visibility = GONE
        heroSynopsis.visibility = GONE

        featureTitle = TextView(context).apply { styleBody(36f, bold = true); maxLines = 2; chrome() }
        featureMeta = TextView(context).apply { styleBody(14f, 0xD6FFFFFF.toInt()); maxLines = 1; chrome() }
        featureSynopsis = TextView(context).apply { styleBody(14f, 0xC6FFFFFF.toInt()); maxLines = 2; chrome() }
        featurePlay = TextView(context).apply {
            text = "Play in CineLive"
            asPill(0xF2FFFFFF.toInt(), 0xFF12141A.toInt())
            setOnClickListener {
                val card = spotlightCard ?: return@setOnClickListener
                controller.launchCard(activity, card)
            }
        }
        featureDetails = TextView(context).apply {
            text = "Details"
            asPill(0x1AFFFFFF)
            setOnClickListener {
                val card = spotlightCard ?: return@setOnClickListener
                if (imdbKey(card.id, card.imdbId) != null) controller.launchDetail(activity, card)
                else openQuick(card.toContinue(), false)
            }
        }
        fun buildHub(names: List<String>): Pair<NestedScrollView, List<HubStrip>> {
            val strips = names.map { title ->
                val titles = TitleAdapter(controller.cache, { controller.launchCard(activity, it) }, ::queueCard)
                val row = RowRecyclerView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LayoutParams.MATCH_PARENT,
                        dp(POSTER_CARD_H_DP + 24),
                    ).apply { topMargin = dp(4) }
                    layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
                    adapter = titles
                    setRecycledViewPool(titlePool)
                    prepareBand()
                    clipToPadding = false
                    clipChildren = false
                    setPadding(dp(4), dp(12), dp(24), dp(12))
                    setItemViewCacheSize(2)
                    (layoutManager as LinearLayoutManager).initialPrefetchItemCount = 3
                }
                val section = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    chrome()
                    visibility = GONE
                    clipChildren = true
                    layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
                    addView(TextView(context).apply {
                        text = title
                        styleBody(18f, bold = true)
                        chrome()
                        setPadding(dp(2), 0, 0, dp(2))
                    })
                    addView(row)
                }
                HubStrip(section, row, titles)
            }
            val rows = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                chrome()
                clipChildren = true
                setPadding(0, dp(4), 0, dp(28))
                strips.forEach { addView(it.section) }
            }
            val scroller = NestedScrollView(context).apply {
                isFocusable = false
                isFocusableInTouchMode = false
                descendantFocusability = FOCUS_AFTER_DESCENDANTS
                clipChildren = true
                clipToPadding = true
                overScrollMode = OVER_SCROLL_NEVER
                addView(rows, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
            return scroller to strips
        }
        val moviesHub = buildHub(listOf(
            "Trending Now",
            "Action & Adventure",
            "Sci-Fi & Fantasy",
            "Comedy",
            "Horror & Thriller",
            "Drama",
        ))
        val showsHub = buildHub(listOf(
            "Trending Now",
            "Action & Adventure",
            "Sci-Fi & Fantasy",
            "Comedy",
            "Horror & Thriller",
            "Drama",
        ))
        movieScroller = moviesHub.first
        movieStrips = moviesHub.second
        showScroller = showsHub.first
        showStrips = showsHub.second
        showScroller.visibility = GONE
        rowsContainer = FrameLayout(context).apply {
            chrome()
            clipChildren = true
            clipToPadding = true
            layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            addView(movieScroller, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            addView(showScroller, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        val spotlightActions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            chrome()
            addView(featurePlay)
            addView(featureDetails, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) })
        }
        heroContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            chrome()
            clipChildren = true
            layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            setPadding(0, dp(8), dp(80), dp(16))
            addView(featureTitle, LinearLayout.LayoutParams(dp(540), LayoutParams.WRAP_CONTENT))
            addView(featureMeta, LinearLayout.LayoutParams(dp(560), LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
            addView(featureSynopsis, LinearLayout.LayoutParams(dp(520), LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
            addView(spotlightActions, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
        }
        hubBlock = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = GONE
            chrome()
            clipChildren = true
            clipToPadding = true
            addView(heroContainer)
            addView(rowsContainer)
        }

        appAdapter = AppAdapter({ controller.theme }, { controller.dock.map { it.packageName }.toSet() }, { entry, image ->
            val bitmap = controller.cache.get("icon:${entry.packageName}")
            if (bitmap != null) image.setImageBitmap(bitmap)
            else controller.cache.load("icon:${entry.packageName}", image) { controller.icon(entry) }
        }, { controller.launchApp(activity, it) }, { controller.togglePin(it.packageName) })
        appsGrid = GridRecyclerView(context).apply {
            layoutManager = GridLayoutManager(context, 7)
            adapter = appAdapter
            leaveUp = { pinnedRow }
            clipToPadding = false
            setPadding(0, dp(4), 0, dp(8))
        }
        pinnedAdapter = DockAdapter({ entry, image ->
            val icon = controller.cache.get("icon:${entry.packageName}")
            if (icon != null) image.setImageBitmap(icon)
            else controller.cache.load("icon:${entry.packageName}", image) { controller.icon(entry) }
        }, { entry -> controller.togglePin(entry.packageName) }, removeBadge = true)
        pinnedRow = RowRecyclerView(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(64), 1f)
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            adapter = pinnedAdapter
            prepareBand()
            clipChildren = false
            clipToPadding = false
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val pinnedStrip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassDrawable(0x33101822, 0x33FFFFFF, dpf(18f))
            setPadding(dp(8), dp(6), dp(12), dp(6))
            addView(pinnedRow)
            addView(TextView(context).apply {
                text = "◀ ▶  Reorder\nOK  Remove"
                styleBody(11f, 0xCCFFFFFF.toInt())
                gravity = Gravity.END
                chrome()
            })
        }
        val appsCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassDrawable(0xE6121622.toInt(), 0x33FFFFFF, dpf(24f))
            setPadding(dp(22), dp(16), dp(22), dp(12))
            addView(TextView(context).apply {
                text = "Apps & Dock"
                styleBody(26f, bold = true)
                chrome()
            })
            addView(TextView(context).apply {
                text = "Choose what lives in your Dock and arrange the order."
                styleBody(13f, 0xB3FFFFFF.toInt())
                setPadding(0, dp(2), 0, dp(10))
                chrome()
            })
            appsPinnedLabel = TextView(context).apply {
                text = "PINNED TO DOCK"
                styleBody(11f, 0x99FFFFFF.toInt(), bold = true)
                letterSpacing = 0.12f
                chrome()
            }
            addView(appsPinnedLabel)
            addView(pinnedStrip, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
            appsAllLabel = TextView(context).apply {
                text = "ALL APPS"
                styleBody(11f, 0x99FFFFFF.toInt(), bold = true)
                letterSpacing = 0.12f
                setPadding(0, dp(12), 0, dp(4))
                chrome()
            }
            addView(appsAllLabel)
            addView(appsGrid, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
            addView(TextView(context).apply {
                text = "OK: Open   ·   Menu / Long-press: Pin to Dock   ·   Back: Home"
                styleBody(12f, 0xCCFFFFFF.toInt())
                gravity = Gravity.CENTER
                chrome()
            })
        }
        appsBlock = FrameLayout(context).apply {
            visibility = GONE
            chrome()
            setPadding(0, dp(8), 0, dp(4))
            addView(appsCard, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }

        dockAdapter = DockAdapter({ entry, image ->
            val icon = controller.cache.get("icon:${entry.packageName}")
            if (icon != null) image.setImageBitmap(icon)
            else controller.cache.load("icon:${entry.packageName}", image) { controller.icon(entry) }
        }, { controller.launchApp(activity, it) }, showLabel = true) { app ->
            showDockName(app.label)
        }
        dockRow = RowRecyclerView(context).apply {
            layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, dp(72))
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            adapter = dockAdapter
            prepareBand()
            setPadding(dp(6), 0, dp(2), 0)
            clipChildren = false
            clipToPadding = false
        }
        dockLabel = TextView(context).apply {
            text = ""
            chrome()
        }
        dockWrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = null
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, px(84f), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            setPadding(dp(4), dp(2), dp(4), dp(2))
            addView(dockRow)
        }
        dockName = TextView(context).apply {
            visibility = GONE
            styleBody(12f, bold = true)
            includeFontPadding = false
            background = glassDrawable(0xF21A1E28.toInt(), 0x47FFFFFF, dpf(12f))
            setPadding(dp(8), dp(2), dp(8), dp(2))
            chrome()
        }
        dockHost = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, px(96f))
            setPadding(0, dp(4), 0, px(8f))
            addView(dockWrap)
            addView(dockName, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
        homeScroller = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            isFocusable = false
            isFocusableInTouchMode = false
            descendantFocusability = FOCUS_AFTER_DESCENDANTS
            clipChildren = false
            clipToPadding = false
            chrome()
            val stageRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
                clipToPadding = false
                layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
                setPadding(0, dp(8), 0, dp(6))
                addView(homeBlock)
                addView(cwSection)
            }
            addView(stageRow)
            addView(dockHost)
        }
        val stage = FrameLayout(context).apply {
            chrome()
            clipChildren = false
            addView(homeScroller, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            addView(hubBlock, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            addView(appsBlock, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }
        pageColumn.addView(stage, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        addView(pageColumn, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        idleLayer = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            visibility = GONE
        }
        idleImageA = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        idleImageB = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP; alpha = 0f }
        idleLayer.addView(idleImageA, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        idleLayer.addView(idleImageB, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        idleClock = TextView(context).apply {
            styleBody(84f)
            includeFontPadding = false
            typeface = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL)
        }
        idleDate = TextView(context).apply {
            styleBody(16f, 0xE6FFFFFF.toInt())
            includeFontPadding = false
        }
        idleWeather = TextView(context).apply {
            styleBody(18f, bold = true)
            includeFontPadding = false
        }
        idleForecast = TextView(context).apply {
            styleBody(12f, 0xCCFFFFFF.toInt())
            includeFontPadding = false
        }
        val clockBlock = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            chrome()
            addView(idleClock)
            addView(idleDate)
        }
        idleLayer.addView(clockBlock, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.START or Gravity.BOTTOM).apply {
            setMargins(dp(48), 0, 0, dp(36))
        })
        val weatherCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = glassDrawable(0xCC2A241C.toInt(), 0x33FFFFFF, dpf(18f))
            setPadding(dp(16), dp(10), dp(16), dp(10))
            addView(idleWeather)
            addView(idleForecast)
        }
        idleLayer.addView(weatherCard, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.BOTTOM).apply {
            setMargins(0, 0, dp(40), dp(36))
        })
        idlePill = TextView(context).apply { visibility = GONE }
        idleCredit = TextView(context).apply { visibility = GONE }
        addView(idleLayer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        toastView = TextView(context).apply {
            visibility = GONE
            styleBody(14f, bold = true)
            background = glassDrawable(0xF0151A24.toInt(), HAIRLINE, dpf(18f))
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        addView(toastView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(88)
        })

        viewTreeObserver.addOnGlobalFocusChangeListener { _, newFocus ->
            if (newFocus == null || !isDockIcon(newFocus)) dockName.visibility = GONE
        }
        wireController()
        watchNetwork()
        paintHero()
        paintHub()
        paintNav()
        handler.post(clockRunnable)
        handler.postDelayed(rotateTick, 9_000L)
        post {
            soundsArmed = true
            resume.requestFocus()
            showBillboard(controller.featured())
            paintHomeBackground()
        }
    }

    override fun poke() {
        handler.removeCallbacks(idleRunnable)
        val delay = controller.timeout.millis ?: return
        handler.postDelayed(idleRunnable, delay)
    }

    override fun handleKey(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false
        pauseRotation()
        if (event.keyCode == KeyEvent.KEYCODE_MENU) {
            if (page == Page.Apps) {
                val focused = activity.currentFocus
                val app = focused?.tag as? com.liquidglass.tvlauncher.data.AppEntry
                if (app != null) {
                    controller.togglePin(app.packageName)
                    return true
                }
            }
            openControl()
            return true
        }
        if (event.keyCode == KeyEvent.KEYCODE_SEARCH) {
            openSearch()
            return true
        }
        return routeDpad(event.keyCode)
    }

    override fun consumeBack(): Boolean {
        if (page == Page.Movies || page == Page.Shows) {
            val strips = activeStrips()
            val firstCount = strips.firstOrNull()?.adapter?.itemCount ?: 0
            val remembered = activeMemory().getOrElse(1) { 0 }
            when (val step = TvFocusRouter.hubBack(currentHubBand(), firstCount, remembered)) {
                TvFocusRouter.HubBack.Home -> focusNav()
                TvFocusRouter.HubBack.Nav -> {
                    activeScroller().smoothScrollTo(0, 0)
                    navButtons.getOrNull(activeNav())?.requestFocus()
                }
                is TvFocusRouter.HubBack.Row -> {
                    activeScroller().smoothScrollTo(0, 0)
                    focusHub(1, step.index, strips)
                }
            }
            return true
        }
        if (page != Page.Home) {
            focusNav()
            return true
        }
        val band = currentBand()
        if (band >= TvFocusRouter.DOCK) {
            if ((cwRow.adapter?.itemCount ?: 0) > 0) focusBand(TvFocusRouter.CONTINUE, bandMemory[TvFocusRouter.CONTINUE])
            else focusNav()
            return true
        }
        if (band > TvFocusRouter.NAV) {
            focusNav()
            return true
        }
        return false
    }

    override fun isNav(view: View): Boolean = view in navButtons

    override fun focusNav() {
        show(Page.Home)
        navButtons.firstOrNull()?.requestFocus()
    }

    override fun wake() {
        if (!idle) return
        idle = false
        idleLayer.visibility = GONE
        handler.removeCallbacks(sceneRunnable)
        controller.sounds.stopAmbient()
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        show(Page.Home)
        poke()
    }

    private fun wireController() {
        navSound = { name -> if (controller.soundsOn) controller.sounds.play(name) }
        controller.onContinue = {
            paintCw()
            val rows = controller.cw
            val current = rows.firstOrNull { it.id == billboard.id }
            when {
                heroCard != null -> Unit
                current != null && !controller.usingStarters -> showBillboard(current)
                !controller.usingStarters && rows.isNotEmpty() -> showBillboard(rows.first())
            }
        }
        controller.onCatalog = { paintHub() }
        controller.onApps = { paintApps(); paintDock(); paintPlayer() }
        controller.onWeather = { paintWeather() }
        controller.onAudio = { }
        controller.onToast = { showToast(it) }
        controller.onTheme = { restyle(); paintPlayer(); paintHub() }
        paintCw()
        paintWeather()
    }

    private fun onNav(index: Int) {
        when (index) {
            0 -> show(Page.Home)
            1 -> show(Page.Movies)
            2 -> show(Page.Shows)
            3 -> show(Page.Apps)
            4 -> openSearch()
            5 -> openControl()
        }
    }

    private fun show(next: Page) {
        val previous = page
        if (previous == Page.Movies && next != Page.Movies) releaseHub(movieStrips)
        if (previous == Page.Shows && next != Page.Shows) releaseHub(showStrips)
        page = next
        homeScroller.tabVisible(next == Page.Home)
        hubBlock.tabVisible(next == Page.Movies || next == Page.Shows)
        movieScroller.tabVisible(next == Page.Movies)
        showScroller.tabVisible(next == Page.Shows)
        appsBlock.tabVisible(next == Page.Apps)
        hubFloor.tabVisible(next == Page.Movies || next == Page.Shows)
        if (next == Page.Home) {
            handler.removeCallbacks(heroDebounce)
            handler.removeCallbacks(hubHeroTick)
            queuedCard = null
            heroCard = null
            dockName.visibility = GONE
            paintDock()
        }
        val showHero = next == Page.Movies || next == Page.Shows
        heroArt.visibility = if (showHero) VISIBLE else INVISIBLE
        heroFade.visibility = if (showHero) VISIBLE else INVISIBLE
        if (next == Page.Home) {
            showBillboard(billboard)
            paintHomeBackground()
            pauseRotation()
        } else {
            rotationPaused = true
            scenicBg.visibility = GONE
            meshBg.visibility = GONE
            oledBg.visibility = GONE
            homeVignette.visibility = GONE
        }
        if (next == Page.Movies) controller.ensureMovies()
        if (next == Page.Shows) controller.ensureShows()
        if (next == Page.Movies || next == Page.Shows) paintHub()
        paintNav()
        paintAtmosphere()
        alignHeroArt()
    }

    private fun releaseHub(strips: List<HubStrip>) {
        strips.forEach { it.adapter.submit(emptyList()) }
        controller.trimCatalogImages()
    }

    override fun onMemoryTrim() {
        paintCw()
        if (page == Page.Movies || page == Page.Shows) paintHub()
    }

    private fun paintNav() {
        navButtons.forEachIndexed { index, button ->
            val active = when (page) {
                Page.Home -> index == 0
                Page.Movies -> index == 1
                Page.Shows -> index == 2
                Page.Apps -> index == 3
            }
            if (index >= 4) return@forEachIndexed
            button.background = if (active) glassDrawable(0xF2FFFFFF.toInt(), Color.TRANSPARENT, dpf(16f), 1) else null
            button.setTextColor(if (active) 0xFF12141A.toInt() else 0xF2FFFFFF.toInt())
        }
    }

    private fun paintHero() {
        showBillboard(billboard)
        paintCw()
        paintPlayer()
    }

    private fun showBillboard(item: CwItem) {
        billboard = item
        heroSource.text = "CONTINUE WATCHING"
        heroTitle.text = item.title
        heroTitle.visibility = VISIBLE
        heroSynopsis.text = item.synopsis
        heroMeta.text = homeMetaLine(item.genreLine, item.subtitle)
        resume.text = if (item.progress > 0.01f) "▶   Resume" else "▶   Watch Now"
        if (item.progress > 0.01f) {
            heroProgress.visibility = VISIBLE
            heroProgress.scaleX = item.progress.coerceIn(0.04f, 1f)
        } else {
            heroProgress.visibility = GONE
        }
        rotateIndex = cwAdapter.snapshot().indexOfFirst { it.id == item.id }.let { if (it < 0) rotateIndex else it }
        cwAdapter.setActive(item.id)
        cwAdapter.paintHighlights(cwRow)
        paintDots()
        loadHeroLogo(item)
        if (page == Page.Home) {
            showHomeCardArt(item.id, item.backgroundUri, item.posterUri, item.imdbId ?: imdbKey(item.id))
            if (controller.homeBackground == HomeBackground.Show) {
                showRemoteHero(item.id, item.backgroundUri, item.posterUri, item.imdbId ?: imdbKey(item.id))
            }
            paintHomeBackground()
        } else {
            showRemoteHero(item.id, item.backgroundUri, item.posterUri, item.imdbId ?: imdbKey(item.id))
        }
    }

    private fun showArtwork(key: String, bitmap: Bitmap) {
        if (shownArt == key && heroHold === bitmap && (heroArt.drawable != null || heroFade.drawable != null)) return
        val token = ++heroGen
        val previousKey = shownArt
        shownArt = key
        heroHold = bitmap
        if (previousKey.startsWith("backdrop:") && previousKey != key) controller.cache.remove(previousKey)
        val incoming = if (heroFade.alpha < 0.5f) heroFade else heroArt
        val outgoing = if (incoming === heroFade) heroArt else heroFade
        incoming.setImageBitmap(bitmap)
        alignHeroArt()
        incoming.animate().cancel()
        outgoing.animate().cancel()
        incoming.alpha = 0f
        incoming.animate().alpha(1f).setDuration(280).start()
        outgoing.animate().alpha(0f).setDuration(280).withEndAction {
            if (token != heroGen) return@withEndAction
            outgoing.setImageDrawable(null)
        }.start()
    }

    private fun paintAtmosphere() {
        val hub = page == Page.Movies || page == Page.Shows
        if (hub) {
            heroScrim.background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xF2070B14.toInt(), 0xC0070B14.toInt(), 0x66070B14, 0x14070B14, 0x00070B14),
            )
            bottomScrim.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00070B14, 0x66070B14, 0xCC070B14.toInt(), 0xFF070B14.toInt(), 0xFF070B14.toInt()),
            )
        } else {
            heroScrim.background = null
            bottomScrim.background = null
            paintHomeBackground()
        }
    }

    private fun paintHomeBackground() {
        if (page != Page.Home) return
        val preset = controller.homeBackground
        scenicBg.visibility = if (preset == HomeBackground.Scenic) VISIBLE else GONE
        meshBg.visibility = if (preset == HomeBackground.Mesh) VISIBLE else GONE
        oledBg.visibility = if (preset == HomeBackground.Oled) VISIBLE else GONE
        val showArt = preset == HomeBackground.Show
        heroArt.visibility = if (showArt) VISIBLE else INVISIBLE
        heroFade.visibility = if (showArt) VISIBLE else INVISIBLE
        homeVignette.visibility = VISIBLE
        homeVignette.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0x3305080E, 0x0005080E, 0x0005080E, 0x6605080E),
        )
        if (preset == HomeBackground.Scenic && scenicBg.drawable == null) {
            val wallpaper = Posters.decode(activity, R.drawable.lumen_scenic, 1920, 1080, Bitmap.Config.RGB_565, exact = true)
            if (wallpaper != null) scenicBg.setImageBitmap(wallpaper) else scenicBg.setImageResource(R.drawable.lumen_scenic)
        }
        if (preset == HomeBackground.Oled) {
            oledBg.setBackgroundColor(0xFF07080B.toInt())
            oledBg.background = GradientDrawable().apply {
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dpf(520f)
                colors = intArrayOf(0xFF1A2230.toInt(), 0xFF07080B.toInt())
                setGradientCenter(0.5f, 0.08f)
            }
        }
        if (preset == HomeBackground.Mesh) {
            val accent = billboard.ambient
            meshBg.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF10141C.toInt(), accent or 0xFF000000.toInt(), 0xFF0C1018.toInt(), 0xFF16101C.toInt()),
            )
        }
        if (showArt) {
            heroScrim.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x8C07080B.toInt(), 0x8C07080B.toInt()),
            )
            heroScrim.visibility = VISIBLE
        }
    }

    private fun canRotate(): Boolean {
        val queueFocused = activity.currentFocus?.let { childPosition(cwRow, it) } != null
        return page == Page.Home && !idle && !rotationPaused && !queueFocused && activity.hasWindowFocus() && cwAdapter.itemCount > 1
    }

    private fun pauseRotation() {
        rotationPaused = true
        handler.removeCallbacks(resumeRotation)
        handler.postDelayed(resumeRotation, 15_000L)
    }

    private fun paintDots() {
        heroDots.removeAllViews()
        val count = cwAdapter.itemCount.coerceAtLeast(1)
        repeat(count) { index ->
            heroDots.addView(View(context).apply {
                val on = index == rotateIndex
                background = glassDrawable(if (on) 0xF2FFFFFF.toInt() else 0x66FFFFFF, Color.TRANSPARENT, dpf(4f), 0)
                layoutParams = LinearLayout.LayoutParams(dp(if (on) 14 else 7), dp(7)).apply { marginStart = dp(4) }
            })
        }
    }

    private fun loadHeroLogo(item: CwItem) {
        val url = item.logoUri ?: logoUrl(item.imdbId ?: imdbKey(item.id))
        val key = "logo:${item.id}"
        heroLogo.tag = key
        if (url.isNullOrBlank()) {
            heroLogo.setImageDrawable(null)
            heroLogo.visibility = GONE
            heroTitle.visibility = VISIBLE
            return
        }
        val cached = controller.cache.get(key)
        if (cached != null) {
            heroLogo.setImageBitmap(cached)
            heroLogo.visibility = VISIBLE
            heroTitle.visibility = GONE
            return
        }
        heroLogo.visibility = GONE
        heroTitle.visibility = VISIBLE
        controller.cache.load(key, heroLogo, onReady = {
            if (heroLogo.tag == key && heroLogo.drawable != null) {
                heroLogo.visibility = VISIBLE
                heroTitle.visibility = GONE
            }
        }) {
            controller.cache.fetchRemote(key, url, LOGO_MAX_W, LOGO_MAX_H, Bitmap.Config.ARGB_8888, false)
        }
    }

    private fun showHomeCardArt(id: String, background: String?, poster: String?, imdb: String?) {
        val token = cardGate.begin(id)
        val sources = heroArtSources(background, poster, imdb)
        val cached = sources.firstNotNullOfOrNull { source -> controller.cache.get(heroCacheKey(source.url)) }
        if (cached != null) {
            crossfadeCard(cached)
            return
        }
        if (sources.isEmpty()) return
        controller.loadHeroArt(sources) { bitmap ->
            if (!cardGate.current(id, token)) return@loadHeroArt
            if (bitmap != null) crossfadeCard(bitmap)
        }
    }

    private fun crossfadeCard(bitmap: Bitmap) {
        if (cardHold === bitmap && (homeCardArt.drawable != null || homeCardFade.drawable != null)) return
        val token = ++cardGen
        cardHold = bitmap
        val incoming = if (homeCardFade.alpha < 0.5f) homeCardFade else homeCardArt
        val outgoing = if (incoming === homeCardFade) homeCardArt else homeCardFade
        incoming.setImageBitmap(bitmap)
        incoming.animate().cancel()
        outgoing.animate().cancel()
        incoming.alpha = 0f
        incoming.animate().alpha(1f).setDuration(600).start()
        outgoing.animate().alpha(0f).setDuration(600).withEndAction {
            if (token != cardGen) return@withEndAction
            outgoing.setImageDrawable(null)
        }.start()
    }

    private fun moveHomeStage(band: Int, index: Int, dir: Dir): Boolean {
        val queue = cwAdapter.itemCount
        when (band) {
            TvFocusRouter.HERO -> when (dir) {
                Dir.Left -> if (index > 0) resume.requestFocus() else return true
                Dir.Right -> if (index == 0) details.requestFocus() else if (queue > 0) focusChild(cwRow, bandMemory[TvFocusRouter.CONTINUE].coerceIn(0, queue - 1))
                Dir.Up -> navButtons.getOrNull(activeNav())?.requestFocus()
                Dir.Down -> if (dockAdapter.itemCount > 0) focusChild(dockRow, bandMemory[TvFocusRouter.DOCK].coerceIn(0, dockAdapter.itemCount - 1))
            }
            TvFocusRouter.CONTINUE -> when (dir) {
                Dir.Up -> if (index > 0) focusChild(cwRow, index - 1) else (navButtons.getOrNull(5) ?: navButtons.lastOrNull())?.requestFocus()
                Dir.Down -> if (index + 1 < queue) focusChild(cwRow, index + 1) else if (dockAdapter.itemCount > 0) focusChild(dockRow, 0)
                Dir.Left -> resume.requestFocus()
                Dir.Right -> return true
            }
        }
        return true
    }

    private fun alignHeroArt() {
        val hub = page == Page.Movies || page == Page.Shows
        listOf(heroArt, heroFade).forEach { view ->
            if (!hub) {
                view.scaleType = ImageView.ScaleType.CENTER_CROP
                return@forEach
            }
            val drawable = view.drawable ?: return@forEach
            val vw = view.width.toFloat()
            val vh = view.height.toFloat()
            val dw = drawable.intrinsicWidth.toFloat()
            val dh = drawable.intrinsicHeight.toFloat()
            if (vw <= 0f || vh <= 0f || dw <= 0f || dh <= 0f) {
                view.scaleType = ImageView.ScaleType.CENTER_CROP
                return@forEach
            }
            val scale = maxOf(vw / dw, vh / dh)
            val matrix = Matrix()
            matrix.setScale(scale, scale)
            matrix.postTranslate(vw - dw * scale, (vh - dh * scale) / 2f)
            view.scaleType = ImageView.ScaleType.MATRIX
            view.imageMatrix = matrix
        }
    }

    private fun showDockName(label: String) {
        dockName.text = label
        dockName.visibility = VISIBLE
        dockName.post {
            val child = dockRow.focusedChild ?: return@post
            val childAt = IntArray(2)
            val hostAt = IntArray(2)
            child.getLocationInWindow(childAt)
            dockHost.getLocationInWindow(hostAt)
            val width = dockName.width.takeIf { it > 0 } ?: dockName.measuredWidth
            val height = dockName.height.takeIf { it > 0 } ?: dockName.measuredHeight
            val center = childAt[0] - hostAt[0] + child.width / 2
            val x = (center - width / 2).coerceIn(0, (dockHost.width - width).coerceAtLeast(0))
            val y = (dockHost.height - px(16f) - px(60f) - dp(6) - height).coerceAtLeast(0)
            dockName.translationX = x.toFloat()
            dockName.translationY = y.toFloat()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        alignHeroArt()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        placeHubFloor()
    }

    private fun placeHubFloor() {
        if (hubFloor.visibility != VISIBLE || heroContainer.height <= 0) return
        val rect = Rect(0, 0, heroContainer.width, heroContainer.height)
        offsetDescendantRectToMyCoords(heroContainer, rect)
        val fade = dp(56)
        hubFloor.layout(0, (rect.bottom - fade).coerceAtLeast(0), width, height)
    }

    private fun View.tabVisible(show: Boolean) {
        visibility = if (show) VISIBLE else GONE
        alpha = 1f
    }

    private fun focusContinue(item: CwItem) {
        pauseRotation()
        val index = cwAdapter.snapshot().indexOfFirst { it.id == item.id }
        if (index >= 0) bandMemory[TvFocusRouter.CONTINUE] = index
        queuedItem = cwAdapter.itemAt(index) ?: item
        queuedCard = null
        handler.removeCallbacks(heroDebounce)
        handler.removeCallbacks(hubHeroTick)
        handler.postDelayed(heroDebounce, 120)
    }

    private fun queueCard(card: TitleCard) {
        if (page == Page.Shows) showFocus = card else movieFocus = card
        queuedCard = card
        queuedItem = null
        handler.removeCallbacks(heroDebounce)
        hubPreview.focus(card.id, android.os.SystemClock.uptimeMillis())
        handler.removeCallbacks(hubHeroTick)
        handler.postDelayed(hubHeroTick, HERO_PREVIEW_DEBOUNCE_MS)
    }

    private fun isDockIcon(view: View): Boolean {
        var current: View? = view
        while (current != null && current !== dockRow) current = current.parent as? View
        return current === dockRow
    }

    private val hubHeroTick = Runnable {
        if (hubPreview.tick(android.os.SystemClock.uptimeMillis())) {
            queuedCard?.let { showHubCard(it) }
        }
    }

    private fun flushHero() {
        queuedItem?.let {
            heroCard = null
            showBillboard(it)
        }
        queuedCard?.let { showHubCard(it) }
    }

    private fun showHubCard(card: TitleCard) {
        spotlightCard = card
        featureTitle.text = card.name
        featureMeta.text = card.meta
        featureSynopsis.text = card.synopsis
        featurePlay.text = "Play in CineLive"
        showCardArt(card)
    }

    private fun paintCw() {
        val focusedId = activity.currentFocus?.let { focused ->
            childPosition(cwRow, focused)?.let { cwAdapter.itemAt(it)?.id }
        }
        cwAdapter.submit(controller.cw)
        cwAdapter.setActive(billboard.id)
        cwAdapter.paintHighlights(cwRow)
        cwCount.text = "·  ${controller.cw.size}"
        val show = controller.cw.isNotEmpty()
        cwRow.visibility = if (show) VISIBLE else GONE
        cwSection.visibility = if (show) VISIBLE else GONE
        paintDots()
        wireUpNextFocus()
        if (focusedId != null) {
            val index = cwAdapter.snapshot().indexOfFirst { it.id == focusedId }
            if (index >= 0) focusChild(cwRow, index)
        }
    }

    private fun wireUpNextFocus() {
        val resumeId = resume.id
        val controlId = navButtons.getOrNull(5)?.id ?: View.NO_ID
        val dockId = dockRow.findViewHolderForAdapterPosition(0)?.itemView?.id ?: View.NO_ID
        for (index in 0 until cwAdapter.itemCount) {
            val card = cwRow.findViewHolderForAdapterPosition(index)?.itemView ?: continue
            val up = if (index == 0) controlId else cwRow.findViewHolderForAdapterPosition(index - 1)?.itemView?.id ?: View.NO_ID
            val down = if (index == cwAdapter.itemCount - 1) dockId else cwRow.findViewHolderForAdapterPosition(index + 1)?.itemView?.id ?: View.NO_ID
            card.nextFocusUpId = if (up != View.NO_ID) up else card.id
            card.nextFocusDownId = if (down != View.NO_ID) down else card.id
            card.nextFocusLeftId = resumeId
            card.nextFocusRightId = card.id
        }
        resume.nextFocusRightId = details.id
        resume.nextFocusLeftId = resume.id
        resume.nextFocusUpId = navButtons.getOrNull(activeNav())?.id ?: resume.id
        details.nextFocusLeftId = resume.id
        details.nextFocusRightId = cwRow.findViewHolderForAdapterPosition(bandMemory[TvFocusRouter.CONTINUE].coerceAtLeast(0))?.itemView?.id ?: details.id
        details.nextFocusUpId = navButtons.getOrNull(activeNav())?.id ?: details.id
        navButtons.forEachIndexed { index, button ->
            button.nextFocusDownId = if (index >= 4) {
                cwRow.findViewHolderForAdapterPosition(0)?.itemView?.id ?: resume.id
            } else {
                resume.id
            }
        }
    }

    private fun paintPlayer() {
        playerCaption.text = "Opens in ${controller.playerLabel()}"
    }

    private fun paintHub() {
        if (page == Page.Movies) bindStrips(movieStrips, controller.movieRows)
        if (page == Page.Shows) bindStrips(showStrips, controller.showRows)
        if (page == Page.Movies || page == Page.Shows) paintHubHeader()
    }

    private fun bindStrips(strips: List<HubStrip>, rows: List<List<TitleCard>>) {
        strips.forEachIndexed { index, strip ->
            val items = rows.getOrElse(index) { emptyList() }
            strip.adapter.submit(items)
            strip.section.visibility = if (items.isEmpty()) GONE else VISIBLE
        }
    }

    private fun paintHubHeader() {
        val shows = page == Page.Shows
        val rows = if (shows) controller.showRows else controller.movieRows
        val saved = activeHubCard()?.takeIf { card -> rows.any { row -> row.any { it.id == card.id } } }
        if (shows) showFocus = saved else movieFocus = saved
        val feature = saved ?: rows.firstOrNull { it.isNotEmpty() }?.firstOrNull()
        if (feature == null) {
            featureTitle.text = controller.catalogMessage(shows).ifBlank { if (shows) "No shows yet" else "No movies yet" }
            featureMeta.text = ""
            featureSynopsis.text = ""
            return
        }
        featureTitle.text = feature.name
        featureMeta.text = feature.meta
        featureSynopsis.text = feature.synopsis
        if (saved == null) {
            spotlightCard = feature
            showCardArt(feature)
        }
    }

    private fun paintApps() {
        appAdapter.submit(controller.apps)
        pinnedAdapter.submit(controller.dock)
        appsPinnedLabel.text = "PINNED TO DOCK  ·  ${controller.dock.size}"
        appsAllLabel.text = "ALL APPS  ·  ${controller.apps.size}"
    }

    private fun paintDock() {
        dockAdapter.submit(controller.dock)
        dockRow.post { wireUpNextFocus() }
        val show = controller.dock.isNotEmpty()
        dockHost.visibility = if (show) VISIBLE else GONE
        dockWrap.visibility = if (show) VISIBLE else GONE
        if (!show) return
        val rowW = controller.dock.size * (dp(64) + dp(8)) + dp(8)
        val max = (width - dp(80)).coerceAtLeast(dp(180))
        dockRow.layoutParams = LinearLayout.LayoutParams(rowW.coerceAtMost(max), dp(72))
    }

    private fun restyle() {
        paintNav()
        paintHub()
        cwAdapter.notifyDataSetChanged()
        cwRow.post { wireUpNextFocus() }
        movieStrips.forEach { it.adapter.notifyDataSetChanged() }
        showStrips.forEach { it.adapter.notifyDataSetChanged() }
        appAdapter.notifyDataSetChanged()
        if (page == Page.Home) paintHomeBackground()
    }

    private fun showCardArt(card: TitleCard) {
        showRemoteHero(card.id, card.backgroundUri, card.posterUri, imdbKey(card.id, card.imdbId))
    }

    private fun showRemoteHero(id: String, background: String?, poster: String?, imdb: String?) {
        val token = artGate.begin(id)
        val sources = heroArtSources(background, poster, imdb)
        val cached = sources.firstNotNullOfOrNull { source -> controller.cache.get(heroCacheKey(source.url)) }
        if (cached != null) {
            showArtwork("hero:$id", cached)
            return
        }
        if (sources.isEmpty()) return
        controller.loadHeroArt(sources) { bitmap ->
            if (!artGate.current(id, token)) return@loadHeroArt
            if (bitmap != null) showArtwork("hero:$id", bitmap)
        }
    }

    private fun clearHeroArt() {
        heroGen += 1
        shownArt = ""
        heroHold = null
        heroArt.animate().cancel()
        heroFade.animate().cancel()
        heroArt.setImageDrawable(null)
        heroFade.setImageDrawable(null)
        heroArt.alpha = 1f
        heroFade.alpha = 0f
    }

    private fun openSync() {
        controller.sounds.play(Sounds.SELECT)
        showSyncDialog(activity, this, controller)
    }

    private fun openSearch() {
        pauseRotation()
        controller.sounds.play(Sounds.SELECT)
        showSearchDialog(activity, this, controller)
    }

    private fun openControl() {
        pauseRotation()
        if (activity.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= 31
        ) {
            activity.requestPermissions(arrayOf(android.Manifest.permission.BLUETOOTH_CONNECT), 21)
        }
        showControlCenter(activity, this, controller, onSync = { openSync() }, onPreviewIdle = { enterIdle() }, onOpenBluetooth = {
            if (!Intents.openBluetooth(activity)) showToast("Bluetooth settings isn't available")
        }, onOpenSettings = {
            if (!Intents.openSettings(activity)) showToast("Settings isn't available")
        })
    }

    private fun openQuick(item: CwItem, allowRemove: Boolean) {
        controller.sounds.play(Sounds.SELECT)
        showQuickDialog(activity, this, controller, item, allowRemove) {
            controller.launchCw(activity, item)
        }
    }

    private fun enterIdle() {
        if (idle) return
        idle = true
        idleLayer.visibility = VISIBLE
        idleLayer.bringToFront()
        toastView.bringToFront()
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        controller.refreshWeather(force = false)
        val scenes = scenesFor(controller.pack)
        sceneIndex = 0
        if (scenes.isNotEmpty()) showScene(idleImageA, scenes[0], 1f)
        handler.removeCallbacks(sceneRunnable)
        handler.postDelayed(sceneRunnable, 12_000L)
        paintWeather()
    }

    private fun crossfadeScene(scene: Scene) {
        val incoming = if (idleFront == 0) idleImageB else idleImageA
        val outgoing = if (idleFront == 0) idleImageA else idleImageB
        showScene(incoming, scene, 0f)
        incoming.animate().alpha(1f).setDuration(700).start()
        outgoing.animate().alpha(0f).setDuration(700).start()
        idleFront = 1 - idleFront
        idlePill.text = scene.pill
        idleCredit.text = scene.credit
    }

    private fun showScene(target: ImageView, scene: Scene, alpha: Float) {
        val res = when (scene) {
            Scene.Nature -> R.drawable.wp_nature
            Scene.City -> R.drawable.wp_city
            Scene.Space -> R.drawable.wp_space
        }
        val wallpaper = Posters.decode(activity, res, HERO_MAX_W, HERO_MAX_H, Bitmap.Config.RGB_565, exact = true)
        if (wallpaper != null) target.setImageBitmap(wallpaper) else target.setImageResource(res)
        target.alpha = alpha
        target.scaleX = 1.04f
        target.scaleY = 1.04f
        target.translationX = 0f
        target.animate().scaleX(1.12f).scaleY(1.12f).translationX(-dp(18).toFloat()).setDuration(18_000L).start()
        idlePill.text = scene.pill
        idleCredit.text = scene.credit
    }

    private fun paintClock() {
        val calendar = Calendar.getInstance()
        val is24 = DateFormat.is24HourFormat(context)
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val minute = calendar.get(Calendar.MINUTE)
        val text = if (is24) {
            "%02d:%02d".format(Locale.US, hour, minute)
        } else {
            val h = when (val value = hour % 12) { 0 -> 12; else -> value }
            "%d:%02d %s".format(Locale.US, h, minute, if (hour < 12) "AM" else "PM")
        }
        clockText = text
        idleClock.text = if (is24) {
            text
        } else {
            val h = when (val value = hour % 12) { 0 -> 12; else -> value }
            "%d:%02d".format(Locale.US, h, minute)
        }
        paintStatus()
        idleDate.text = java.time.ZonedDateTime.now(java.time.ZoneId.of("America/New_York"))
            .format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US))
    }

    private fun paintStatus() {
        val temp = controller.weather.tempF?.let { "$it°" } ?: "—°"
        statusLine.text = "${clockText.ifBlank { "--:--" }}   ·   $temp"
    }

    private fun paintWeather() {
        val weather = controller.weather
        paintStatus()
        if (!weather.available) {
            idleWeather.text = "Weather unavailable"
            idleForecast.text = ""
            return
        }
        val high = weather.todayHigh?.let { "  H $it°" }.orEmpty()
        val low = weather.todayLow?.let { "  L $it°" }.orEmpty()
        idleWeather.text = "${weather.tempF}°"
        idleForecast.text = "${weather.condition}  ·  Mount Vernon"
    }

    private fun watchNetwork() {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return
        fun paint() {
            val network = manager.activeNetwork
            val caps = network?.let { manager.getNetworkCapabilities(it) }
            linkText = when {
                caps == null -> "Offline"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                else -> "Network"
            }
            paintStatus()
        }
        paint()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { post { paint() } }
            override fun onLost(network: Network) { post { paint() } }
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) { post { paint() } }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
    }

    private fun showToast(message: String) {
        toastToken += 1
        val token = toastToken
        toastView.text = message
        toastView.visibility = VISIBLE
        toastView.bringToFront()
        handler.postDelayed({
            if (token == toastToken) toastView.visibility = GONE
        }, 2_800L)
    }

    private fun gapText(view: TextView): TextView {
        view.setPadding(dp(8), 0, 0, 0)
        return view
    }

    private fun View.chrome() {
        isFocusable = false
        isFocusableInTouchMode = false
    }

    private fun RecyclerView.prepareBand() {
        isFocusable = false
        isFocusableInTouchMode = false
        clipToPadding = false
        clipChildren = false
        setItemViewCacheSize(2)
        (layoutManager as? LinearLayoutManager)?.initialPrefetchItemCount = 3
        setPadding(dp(2), dp(6), dp(12), dp(6))
    }

    private fun routeDpad(keyCode: Int): Boolean {
        if (idle) return false
        val dir = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> Dir.Left
            KeyEvent.KEYCODE_DPAD_RIGHT -> Dir.Right
            KeyEvent.KEYCODE_DPAD_UP -> Dir.Up
            KeyEvent.KEYCODE_DPAD_DOWN -> Dir.Down
            else -> return false
        }
        val focused = activity.currentFocus ?: findFocus() ?: return false
        if (!containsFocusTarget(focused)) return false
        return when (page) {
            Page.Home -> moveHome(focused, dir)
            Page.Movies, Page.Shows -> moveHub(focused, dir)
            Page.Apps -> moveGrid(focused, dir)
        }
    }

    private fun containsFocusTarget(view: View): Boolean {
        var current: View? = view
        while (current != null) {
            if (current === this) return true
            current = current.parent as? View
        }
        return false
    }

    private fun moveHome(focused: View, dir: Dir): Boolean {
        pauseRotation()
        val spot = spotOf(focused) ?: return true
        if (spot.first == TvFocusRouter.NAV && dir == Dir.Down) {
            if (spot.second >= 4 && cwAdapter.itemCount > 0) focusChild(cwRow, 0) else resume.requestFocus()
            return true
        }
        if (spot.first == TvFocusRouter.DOCK && dir == Dir.Up) {
            resume.requestFocus()
            return true
        }
        if (spot.first == TvFocusRouter.HERO || spot.first == TvFocusRouter.CONTINUE) {
            return moveHomeStage(spot.first, spot.second, dir)
        }
        when (val route = TvFocusRouter.route(spot.first, spot.second, bandCounts(), bandMemory, dir, activeNav())) {
            FocusRoute.Consume -> return true
            is FocusRoute.Move -> {
                bandMemory[spot.first] = spot.second
                bandMemory[route.band] = route.index
                focusBand(route.band, route.index)
                if (route.band != spot.first) frameBand(route.band)
                return true
            }
        }
    }

    private fun moveHub(focused: View, dir: Dir): Boolean {
        val actions = listOf(featurePlay, featureDetails)
        val actionIndex = actions.indexOf(focused)
        if (actionIndex >= 0) {
            when (dir) {
                Dir.Left -> if (actionIndex > 0) actions[actionIndex - 1].requestFocus()
                Dir.Right -> if (actionIndex < actions.lastIndex) actions[actionIndex + 1].requestFocus()
                Dir.Up -> navButtons.getOrNull(activeNav())?.requestFocus()
                Dir.Down -> focusFirstHubRow()
            }
            return true
        }
        if (navButtons.indexOf(focused) >= 0 && dir == Dir.Down) {
            featurePlay.requestFocus()
            return true
        }
        val strips = activeStrips()
        val memory = activeMemory()
        val spot = hubSpot(focused, strips) ?: return true
        val counts = IntArray(TvFocusRouter.HUB_BANDS)
        counts[TvFocusRouter.NAV] = navButtons.size
        strips.forEachIndexed { index, strip ->
            counts[index + 1] = if (strip.section.visibility == VISIBLE) strip.adapter.itemCount else 0
        }
        when (val route = TvFocusRouter.route(spot.first, spot.second, counts, memory, dir, activeNav())) {
            FocusRoute.Consume -> return true
            is FocusRoute.Move -> {
                if (route.band == TvFocusRouter.NAV && dir == Dir.Up) {
                    featurePlay.requestFocus()
                    return true
                }
                if (spot.first in memory.indices) memory[spot.first] = spot.second
                if (route.band in memory.indices) memory[route.band] = route.index
                focusHub(route.band, route.index, strips)
                if (route.band != spot.first) frameHub(route.band, strips)
                return true
            }
        }
    }

    private fun moveGrid(focused: View, dir: Dir): Boolean {
        val grid = appsGrid
        val navIndex = navButtons.indexOf(focused)
        if (navIndex >= 0) {
            return when (dir) {
                Dir.Left, Dir.Right -> {
                    val route = TvFocusRouter.route(
                        TvFocusRouter.NAV,
                        navIndex,
                        intArrayOf(navButtons.size),
                        bandMemory,
                        dir,
                        activeNav(),
                    )
                    if (route is FocusRoute.Move) navButtons[route.index].requestFocus()
                    true
                }
                Dir.Down -> {
                    if (pinnedAdapter.itemCount > 0) focusChild(pinnedRow, 0) else focusChild(grid, 0)
                    true
                }
                Dir.Up -> true
            }
        }
        val pinnedAt = childPosition(pinnedRow, focused)
        if (pinnedAt != null) {
            val app = controller.dock.getOrNull(pinnedAt) ?: return true
            when (dir) {
                Dir.Left -> controller.movePin(app.packageName, -1)
                Dir.Right -> controller.movePin(app.packageName, 1)
                Dir.Down -> focusChild(grid, 0)
                Dir.Up -> navButtons.getOrNull(3)?.requestFocus()
            }
            if (dir == Dir.Left || dir == Dir.Right) {
                val landed = controller.dock.indexOfFirst { it.packageName == app.packageName }.coerceAtLeast(0)
                focusChild(pinnedRow, landed)
            }
            return true
        }
        val position = childPosition(grid, focused) ?: return true
        if (dir == Dir.Up && position < 7) {
            if (pinnedAdapter.itemCount > 0) focusChild(pinnedRow, 0) else navButtons.getOrNull(3)?.requestFocus()
            return true
        }
        val count = grid.adapter?.itemCount ?: 0
        val route = TvFocusRouter.routeGrid(position, count, 7, dir, activeNav())
        if (route.toNav) {
            navButtons.getOrNull(activeNav())?.requestFocus()
            return true
        }
        if (!route.consumed) focusChild(grid, route.position)
        return true
    }

    private fun bandCounts(): IntArray = intArrayOf(
        navButtons.size,
        2,
        cwAdapter.itemCount,
        if (dockHost.visibility == VISIBLE) dockAdapter.itemCount else 0,
    )

    private fun spotOf(focused: View): Pair<Int, Int>? {
        val nav = navButtons.indexOf(focused)
        if (nav >= 0) return TvFocusRouter.NAV to nav
        val hero = listOf(resume, details).indexOf(focused)
        if (hero >= 0) return TvFocusRouter.HERO to hero
        childPosition(cwRow, focused)?.let { return TvFocusRouter.CONTINUE to it }
        childPosition(dockRow, focused)?.let { return TvFocusRouter.DOCK to it }
        return null
    }

    private fun hubSpot(focused: View, strips: List<HubStrip>): Pair<Int, Int>? {
        val nav = navButtons.indexOf(focused)
        if (nav >= 0) return TvFocusRouter.NAV to nav
        strips.forEachIndexed { index, strip ->
            childPosition(strip.row, focused)?.let { return index + 1 to it }
        }
        return null
    }

    private fun childPosition(row: RecyclerView, focused: View): Int? {
        var current: View? = focused
        while (current != null && current.parent !== row) current = current.parent as? View
        if (current == null) return null
        val position = row.getChildAdapterPosition(current)
        return position.takeIf { it >= 0 }
    }

    private fun currentBand(): Int {
        val focused = activity.currentFocus ?: findFocus() ?: return TvFocusRouter.NAV
        return spotOf(focused)?.first ?: TvFocusRouter.NAV
    }

    private fun activeNav(): Int = when (page) {
        Page.Home -> 0
        Page.Movies -> 1
        Page.Shows -> 2
        Page.Apps -> 3
    }

    private fun focusBand(band: Int, index: Int) {
        when (band) {
            TvFocusRouter.NAV -> navButtons.getOrNull(index.coerceIn(0, navButtons.lastIndex))?.requestFocus()
            TvFocusRouter.HERO -> listOf(resume, details).getOrNull(index.coerceIn(0, 1))?.requestFocus()
            TvFocusRouter.CONTINUE -> focusChild(cwRow, index)
            TvFocusRouter.DOCK -> focusChild(dockRow, index)
        }
    }

    private fun focusFirstHubRow() {
        val strips = activeStrips()
        val index = strips.indexOfFirst { it.section.visibility == VISIBLE && it.adapter.itemCount > 0 }
        if (index < 0) return
        focusHub(index + 1, activeMemory().getOrElse(index + 1) { 0 }, strips)
    }

    private fun focusHub(band: Int, index: Int, strips: List<HubStrip>) {
        if (band <= TvFocusRouter.NAV) {
            navButtons.getOrNull(index.coerceIn(0, navButtons.lastIndex))?.requestFocus()
            return
        }
        val strip = strips.getOrNull(band - 1) ?: return
        focusChild(strip.row, index)
    }

    private fun frameHub(band: Int, strips: List<HubStrip>) {
        val scroller = activeScroller()
        if (band <= 1) {
            scroller.smoothScrollTo(0, 0)
            return
        }
        val section = strips.getOrNull(band - 1)?.section ?: return
        scroller.smoothScrollTo(0, (section.top - dp(8)).coerceAtLeast(0))
    }

    private fun activeStrips(): List<HubStrip> = if (page == Page.Shows) showStrips else movieStrips

    private fun activeMemory(): IntArray = if (page == Page.Shows) showMemory else movieMemory

    private fun activeScroller(): NestedScrollView = if (page == Page.Shows) showScroller else movieScroller

    private fun activeHubCard(): TitleCard? = if (page == Page.Shows) showFocus else movieFocus

    private fun currentHubBand(): Int {
        val focused = activity.currentFocus ?: return TvFocusRouter.NAV
        return hubSpot(focused, activeStrips())?.first ?: TvFocusRouter.NAV
    }

    private fun focusChild(row: RecyclerView, index: Int) {
        val count = row.adapter?.itemCount ?: return
        if (count == 0) return
        val clamped = index.coerceIn(0, count - 1)
        val ready = row.findViewHolderForAdapterPosition(clamped)?.itemView
        if (ready != null) {
            ready.requestFocus()
            return
        }
        (row.layoutManager as? LinearLayoutManager)?.scrollToPositionWithOffset(clamped, dp(16))
        row.post {
            val target = row.findViewHolderForAdapterPosition(clamped)?.itemView
                ?: row.layoutManager?.findViewByPosition(clamped)
            target?.requestFocus()
        }
    }

    private fun frameBand(band: Int) {
        if (band < 0) return
    }

    private class HubStrip(
        val section: LinearLayout,
        val row: RowRecyclerView,
        val adapter: TitleAdapter,
    )

    private fun TitleCard.toContinue(): CwItem = CwItem(
        id = id,
        title = name,
        synopsis = synopsis,
        genreLine = meta,
        subtitle = meta,
        progress = 0f,
        source = kind,
        art = art,
        ambient = ambient,
        intentUri = intentUri,
        watchNextId = null,
        percentLabel = "",
        posterUri = posterUri,
        backgroundUri = backgroundUri,
    )

    override fun requestChildRectangleOnScreen(child: View, rectangle: Rect, immediate: Boolean): Boolean = false

    private fun dp(value: Int) = context.dp(value)
    private fun dpf(value: Float) = context.dpf(value)
    private fun px(dp: Float): Int = (dp * resources.displayMetrics.density).toInt().coerceAtLeast(1)
}
