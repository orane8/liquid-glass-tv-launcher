package com.liquidglass.tvlauncher.ui

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.core.content.FileProvider
import com.liquidglass.tvlauncher.BuildConfig
import com.liquidglass.tvlauncher.MainActivity
import com.liquidglass.tvlauncher.R
import com.liquidglass.tvlauncher.logic.CHOICE_FOCUS_SCALE
import com.liquidglass.tvlauncher.logic.CHOICE_FOCUS_STROKE
import com.liquidglass.tvlauncher.logic.CHOICE_FOCUS_STROKE_DP
import com.liquidglass.tvlauncher.logic.POSTER_MAX_H
import com.liquidglass.tvlauncher.logic.POSTER_MAX_W
import com.liquidglass.tvlauncher.logic.choiceStyles
import com.liquidglass.tvlauncher.logic.persistedChoiceIndex
import com.liquidglass.tvlauncher.data.AppEntry
import com.liquidglass.tvlauncher.logic.CwItem
import com.liquidglass.tvlauncher.logic.GlassTheme
import com.liquidglass.tvlauncher.logic.HomeBackground
import com.liquidglass.tvlauncher.logic.Packages
import com.liquidglass.tvlauncher.logic.QuickKind
import com.liquidglass.tvlauncher.logic.SearchHit
import com.liquidglass.tvlauncher.logic.Sounds
import com.liquidglass.tvlauncher.logic.posterUrl
import com.liquidglass.tvlauncher.logic.WallpaperPack
import com.liquidglass.tvlauncher.session.Controller

fun Dialog.asFullscreen() {
    window?.apply {
        setBackgroundDrawableResource(android.R.color.transparent)
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        setDimAmount(0.80f)
    }
}

fun showModal(
    activity: Activity,
    host: ViewGroup,
    saved: View?,
    onDismiss: () -> Unit = {},
    build: (Dialog) -> View,
): Dialog {
    val dialog = Dialog(activity, R.style.Theme_LiquidGlass_Dialog)
    dialog.setContentView(build(dialog))
    dialog.asFullscreen()
    dialog.setCancelable(true)
    host.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
    dialog.setOnDismissListener {
        host.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        saved?.requestFocus()
        onDismiss()
    }
    dialog.show()
    return dialog
}

fun showControlCenter(
    activity: Activity,
    host: ViewGroup,
    controller: Controller,
    onSync: () -> Unit,
    onPreviewIdle: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenSettings: () -> Unit,
): Dialog {
    onSync
    onOpenSettings
    controller.sounds.play(Sounds.DRAWER_OPEN)
    controller.refreshAudio()
    lateinit var dialog: Dialog
    dialog = showModal(activity, host, activity.currentFocus, onDismiss = {
        controller.sounds.play(Sounds.DRAWER_CLOSE)
    }) { owner ->
        val root = FrameLayout(activity).apply { setBackgroundColor(0x9905080E.toInt()) }
        val panel = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val m = activity.dp(16)
            layoutParams = FrameLayout.LayoutParams(activity.dp(420), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END).apply {
                setMargins(0, m, m, m)
            }
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            background = glassDrawable(0xF2141824.toInt(), HAIRLINE, activity.dpf(28f))
            elevation = activity.dpf(28f)
            val p = activity.dp(18)
            setPadding(p, p, p, p)
        }
        val body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val scroll = ScrollView(activity).apply {
            isFillViewport = true
            isFocusable = false
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(body)
        }
        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(activity).apply {
            text = "LUMEN"
            styleBody(14f, bold = true)
            letterSpacing = 0.16f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(activity).apply {
            text = "Control Center"
            styleBody(13f, 0xCCFFFFFF.toInt())
        })
        body.addView(header)
        val clockRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, activity.dp(10), 0, activity.dp(8))
        }
        val clockCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val clock = TextView(activity).apply {
            styleBody(42f)
            includeFontPadding = false
            typeface = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL)
        }
        val date = TextView(activity).apply { styleBody(13f, 0xCCFFFFFF.toInt()) }
        clockCol.addView(clock)
        clockCol.addView(date)
        val weatherCol = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }
        val temp = TextView(activity).apply { styleBody(28f, bold = true); gravity = Gravity.END }
        val cond = TextView(activity).apply { styleBody(12f, 0xCCFFFFFF.toInt()); gravity = Gravity.END }
        weatherCol.addView(temp)
        weatherCol.addView(cond)
        clockRow.addView(clockCol)
        clockRow.addView(weatherCol)
        body.addView(clockRow)
        fun paintClock() {
            val cal = java.util.Calendar.getInstance()
            val hour = cal.get(java.util.Calendar.HOUR_OF_DAY)
            val minute = cal.get(java.util.Calendar.MINUTE)
            val h = when (val value = hour % 12) { 0 -> 12; else -> value }
            clock.text = "%d:%02d".format(h, minute)
            date.text = java.time.ZonedDateTime.now(java.time.ZoneId.of("America/New_York"))
                .format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d", java.util.Locale.US))
            val weather = controller.weather
            temp.text = weather.tempF?.let { "$it°" } ?: "—°"
            cond.text = if (weather.available) "${weather.condition}\nMount Vernon" else "Mount Vernon"
        }
        paintClock()
        body.addView(TextView(activity).apply {
            text = "QUICK TOGGLES"
            styleBody(11f, 0x99FFFFFF.toInt(), bold = true)
            letterSpacing = 0.12f
            setPadding(0, activity.dp(8), 0, activity.dp(8))
        })
        val toggles = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        fun tile(title: String, subtitle: String, action: () -> Unit): TextView {
            return TextView(activity).apply {
                text = "$title\n$subtitle"
                gravity = Gravity.CENTER
                styleBody(12f, bold = true)
                background = glassDrawable(0x22FFFFFF, HAIRLINE, activity.dpf(16f))
                setPadding(activity.dp(6), activity.dp(12), activity.dp(6), activity.dp(12))
                isFocusable = true
                isClickable = true
                setOnClickListener { action() }
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = activity.dp(6)
                }
                tvFocus(16f)
            }
        }
        val wifi = tile("Wi-Fi", "Connected") {
            val intent = Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { activity.startActivity(intent) }
        }
        val bt = tile("Bluetooth", controller.audio.connectedName ?: "Devices") { onOpenBluetooth() }
        val idle = tile("Idle Now", "") {
            owner.dismiss()
            onPreviewIdle()
        }
        val restart = tile("Restart", "") {
            val power = Intent("android.intent.action.REBOOT").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opened = runCatching { activity.startActivity(power) }.isSuccess
            if (!opened) controller.onToast?.invoke("Restart isn't available on this TV")
        }
        toggles.addView(wifi)
        toggles.addView(bt)
        toggles.addView(idle)
        toggles.addView(restart)
        body.addView(toggles)
        body.addView(TextView(activity).apply {
            text = "THEME"
            styleBody(11f, 0x99FFFFFF.toInt(), bold = true)
            letterSpacing = 0.12f
            setPadding(0, activity.dp(14), 0, activity.dp(8))
        })
        val themes = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val themeCards = ArrayList<TextView>()
        fun paintThemes() {
            val active = when (controller.theme) {
                GlassTheme.Warm -> GlassTheme.Warm
                GlassTheme.Aurora -> GlassTheme.Aurora
                else -> GlassTheme.Obsidian
            }
            themeCards.forEachIndexed { index, card ->
                val theme = listOf(GlassTheme.Warm, GlassTheme.Obsidian, GlassTheme.Aurora)[index]
                val on = theme == active
                card.text = if (on) "${theme.label}  ✓" else theme.label
                card.background = glassDrawable(
                    when (theme) {
                        GlassTheme.Warm -> 0xCCE08A45.toInt()
                        GlassTheme.Aurora -> 0xCC3AA0C8.toInt()
                        else -> 0xCC2A3A78.toInt()
                    },
                    if (on) 0xFFFFFFFF.toInt() else 0x33FFFFFF,
                    activity.dpf(14f),
                    if (on) 3 else 1,
                )
            }
        }
        listOf(GlassTheme.Warm, GlassTheme.Obsidian, GlassTheme.Aurora).forEach { theme ->
            val card = TextView(activity).apply {
                gravity = Gravity.CENTER
                styleBody(12f, bold = true)
                setPadding(activity.dp(4), activity.dp(18), activity.dp(4), activity.dp(18))
                isFocusable = true
                isClickable = true
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = activity.dp(6)
                }
                setOnClickListener {
                    controller.applyTheme(theme)
                    paintThemes()
                }
                tvFocus(14f)
            }
            themeCards += card
            themes.addView(card)
        }
        paintThemes()
        body.addView(themes)
        body.addView(TextView(activity).apply {
            text = "HOME BACKGROUND"
            styleBody(11f, 0x99FFFFFF.toInt(), bold = true)
            letterSpacing = 0.12f
            setPadding(0, activity.dp(10), 0, activity.dp(6))
        })
        val backgrounds = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val backgroundRows = ArrayList<TextView>()
        val backgroundLabels = listOf("Scenic 4K", "Color Mesh", "Obsidian", "Show Art")
        fun paintBackgrounds() {
            HomeBackground.entries.forEachIndexed { index, preset ->
                val row = backgroundRows[index]
                val on = controller.homeBackground == preset
                row.text = if (on) "${backgroundLabels[index]}  ✓" else backgroundLabels[index]
                row.background = glassDrawable(if (on) 0x33FFFFFF else 0x14FFFFFF, if (on) 0xFFFFFFFF.toInt() else HAIRLINE, activity.dpf(12f), if (on) 2 else 1)
            }
        }
        HomeBackground.entries.chunked(2).forEach { pair ->
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = activity.dp(6)
                }
            }
            pair.forEach { preset ->
                val tile = TextView(activity).apply {
                    gravity = Gravity.CENTER
                    styleBody(12f, bold = true)
                    setPadding(activity.dp(8), activity.dp(10), activity.dp(8), activity.dp(10))
                    isFocusable = true
                    isClickable = true
                    contentDescription = preset.label
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = activity.dp(6)
                    }
                    setOnClickListener {
                        controller.applyHomeBackground(preset)
                        paintBackgrounds()
                    }
                    tvFocus(12f, scale = 1.02f)
                }
                backgroundRows += tile
                row.addView(tile)
            }
            backgrounds.addView(row)
        }
        paintBackgrounds()
        body.addView(backgrounds)
        body.addView(TextView(activity).apply {
            text = "SYSTEM"
            styleBody(11f, 0x99FFFFFF.toInt(), bold = true)
            letterSpacing = 0.12f
            setPadding(0, activity.dp(14), 0, activity.dp(8))
        })
        val system = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassDrawable(0x22FFFFFF, HAIRLINE, activity.dpf(16f))
            setPadding(activity.dp(12), activity.dp(10), activity.dp(10), activity.dp(10))
        }
        system.addView(TextView(activity).apply {
            text = "Check for Updates\nLumen v${BuildConfig.VERSION_NAME}"
            styleBody(13f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val check = TextView(activity).apply {
            text = "Check Now"
            asPill(0xF2FFFFFF.toInt(), 0xFF12141A.toInt())
            setOnClickListener {
                owner.dismiss()
                host.post { showUpdateDialog(activity, host, controller) }
            }
        }
        system.addView(check)
        body.addView(system)
        body.addView(rowButton(activity, if (host is ShellView) "Switch to Reel" else "Switch to Classic") {
            activity.getSharedPreferences("liquid_glass", 0).edit().putBoolean("classic", host !is ShellView).apply()
            owner.dismiss()
            activity.recreate()
        })
        panel.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(panel)
        panel.translationX = activity.dp(80).toFloat()
        panel.animate().translationX(0f).setDuration(220).start()
        check.post { check.requestFocus() }
        root
    }
    return dialog
}

fun showUpdateDialog(activity: Activity, host: ViewGroup, controller: Controller) {
    if (BuildConfig.BUILD_TYPE == "preview") {
        android.widget.Toast.makeText(activity, "Use the installed Lumen launcher to check for updates.", android.widget.Toast.LENGTH_LONG).show()
        return
    }
    controller.sounds.play(Sounds.DRAWER_OPEN)
    showModal(activity, host, activity.currentFocus) { owner ->
        val root = FrameLayout(activity).apply { setBackgroundColor(SCRIM) }
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = glassDrawable(DRAWER, HAIRLINE, activity.dpf(24f))
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            elevation = activity.dpf(24f)
            val pad = activity.dp(18)
            setPadding(pad, pad, pad, pad)
            layoutParams = FrameLayout.LayoutParams(activity.dp(560), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        card.addView(TextView(activity).apply {
            text = "Update Launcher"
            styleBody(22f, bold = true)
        })
        card.addView(TextView(activity).apply {
            text = "Installed v${BuildConfig.VERSION_NAME}. Leave the GitHub repo as-is, or paste a direct APK link."
            styleBody(13f, 0xCCFFFFFF.toInt())
            setPadding(0, activity.dp(6), 0, activity.dp(10))
        })
        val source = field(activity, "owner/repo or https://….apk", controller.prefs.updateSource())
        card.addView(source)
        val status = TextView(activity).apply {
            text = "Ready"
            styleBody(13f, 0xFFFFD56A.toInt(), bold = true)
            setPadding(0, activity.dp(10), 0, activity.dp(8))
        }
        card.addView(status)
        val check = TextView(activity).apply {
            text = "Check & Download Update"
            asPill(0xF2FFFFFF.toInt(), 0xFF12141A.toInt())
        }
        check.setOnClickListener {
            val value = source.text?.toString()?.trim().orEmpty().ifBlank { controller.prefs.updateSource() }
            controller.prefs.setUpdateSource(value)
            check.isEnabled = false
            status.text = "Checking…"
            controller.checkUpdate(value, { message ->
                status.text = message
                val busy = message.startsWith("Checking") || message.startsWith("Downloading")
                check.isEnabled = !busy
            }) { file ->
                check.isEnabled = true
                if (!activity.packageManager.canRequestPackageInstalls()) {
                    status.text = "Turn on Install unknown apps for Lumen, then check again."
                    val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                        .setData(Uri.parse("package:${activity.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { activity.startActivity(settings) }
                } else {
                    val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
                    val install = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { activity.startActivity(install) }
                        .onFailure { status.text = "Couldn't open the installer" }
                }
            }
        }
        card.addView(check)
        root.addView(card)
        check.post { check.requestFocus() }
        root
    }
}

fun showSyncDialog(activity: Activity, host: ViewGroup, controller: Controller) {
    controller.sounds.play(Sounds.DRAWER_OPEN)
    showModal(activity, host, activity.currentFocus, onDismiss = { controller.onSyncUi = null }) { owner ->
        val root = FrameLayout(activity).apply { setBackgroundColor(SCRIM) }
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = glassDrawable(DRAWER, HAIRLINE, activity.dpf(24f))
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            elevation = activity.dpf(24f)
            val p = activity.dp(18)
            setPadding(p, p, p, p)
            layoutParams = FrameLayout.LayoutParams(activity.dp(520), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        card.addView(TextView(activity).apply {
            text = "Sync Movie Player"
            styleBody(22f, bold = true)
        })
        card.addView(TextView(activity).apply {
            text = "Choose the app that opens movies and shows. Sync Now reads that player's Watch Next row and Continue Watching channel."
            styleBody(13f, 0xCCFFFFFF.toInt())
            setPadding(0, activity.dp(6), 0, activity.dp(8))
        })
        val status = TextView(activity).apply {
            text = controller.syncMessage
            styleBody(13f, 0xFFFFD56A.toInt(), bold = true)
            setPadding(0, 0, 0, activity.dp(8))
        }
        card.addView(status)
        card.addView(TextView(activity).apply {
            text = "Movie player"
            styleBody(11f, 0x99FFFFFF.toInt(), bold = true)
        })
        val list = RowRecyclerView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, activity.dp(150))
            layoutManager = LinearLayoutManager(activity)
            leaveUp = { card.getChildAt(0) }
        }
        val players = controller.apps.sortedWith(
            compareBy<AppEntry>({ if (it.packageName == Packages.CINE_LIVE) 0 else 1 }, { if (it.leanback) 0 else 1 }, { it.label.lowercase() }),
        )
        list.adapter = PlayerAdapter(players, controller.playerPackage()) { entry ->
            controller.setPlayer(entry.packageName)
            (list.adapter as? PlayerAdapter)?.selected = entry.packageName
            list.adapter?.notifyDataSetChanged()
        }
        card.addView(list)
        val syncNow = TextView(activity).apply {
            text = "Sync Now (Android TV Watch Next)"
            asPill(0xF2FFFFFF.toInt(), 0xFF12141A.toInt())
            setOnClickListener {
                val hostActivity = activity as? MainActivity
                if (hostActivity != null) {
                    if (controller.listingsGranted()) {
                        status.text = "Syncing…"
                        status.setTextColor(Color.WHITE)
                    }
                    hostActivity.ensureListings(fromUser = true)
                } else {
                    controller.refreshWatch()
                }
            }
        }
        card.addView(gap(activity, syncNow))
        val settings = TextView(activity).apply {
            text = "Open App Permissions"
            visibility = View.GONE
            asPill(0xF2FFFFFF.toInt(), 0xFF12141A.toInt())
            setOnClickListener { (activity as? MainActivity)?.openAppPermissions() }
        }
        card.addView(gap(activity, settings))
        fun paintStatus(message: String, showSettings: Boolean) {
            status.text = message
            status.setTextColor(if (message.startsWith("Synced")) 0xFF7DFFB2.toInt() else 0xFFFFD56A.toInt())
            settings.visibility = if (showSettings) View.VISIBLE else View.GONE
        }
        controller.onSyncUi = { message, showSettings -> paintStatus(message, showSettings) }
        card.addView(section(activity, "Trakt Username Sync (for CineLive)"))
        val userInput = field(activity, "Trakt username", controller.prefs.traktUser())
        val clientInput = field(activity, "Trakt Client ID (free, from trakt.tv)", controller.prefs.traktClient())
        card.addView(gap(activity, userInput))
        card.addView(gap(activity, clientInput))
        val trakt = TextView(activity).apply {
            text = "Sync Trakt History"
            asPill(0x33FFFFFF)
            setOnClickListener {
                controller.syncTrakt(userInput.text.toString(), clientInput.text.toString()) { message ->
                    status.text = message
                    status.setTextColor(if (message.startsWith("Synced")) 0xFF7DFFB2.toInt() else 0xFFFFD56A.toInt())
                }
            }
        }
        card.addView(gap(activity, trakt))
        val reset = TextView(activity).apply {
            text = "Reset / Refresh Starter Cards"
            asPill(themeFill(controller.theme))
            setOnClickListener {
                controller.resetStarters()
                status.text = "Starter cards restored"
                status.setTextColor(Color.WHITE)
            }
        }
        card.addView(gap(activity, reset))
        val close = TextView(activity).apply {
            text = "Close"
            asPill(themeFill(controller.theme))
            setOnClickListener { owner.dismiss() }
        }
        card.addView(gap(activity, close))
        list.leaveDown = { syncNow }
        card.background = null
        card.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val scroll = android.widget.ScrollView(activity).apply {
            isFillViewport = true
            layoutParams = FrameLayout.LayoutParams(activity.dp(560), activity.dp(500), Gravity.CENTER)
            background = glassDrawable(DRAWER, HAIRLINE, activity.dpf(24f))
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            addView(card)
        }
        root.addView(scroll)
        syncNow.post { if (players.isEmpty()) syncNow.requestFocus() else list.childFor(0)?.requestFocus() ?: syncNow.requestFocus() }
        root
    }
}

fun showSearchDialog(activity: Activity, host: ViewGroup, controller: Controller) {
    showModal(activity, host, activity.currentFocus) { owner ->
        val root = FrameLayout(activity).apply { setBackgroundColor(0xCC05070C.toInt()) }
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = glassDrawable(0xF2141824.toInt(), HAIRLINE, activity.dpf(28f))
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            val p = activity.dp(22)
            setPadding(p, p, p, activity.dp(14))
            layoutParams = FrameLayout.LayoutParams(activity.dp(860), activity.dp(470), Gravity.CENTER)
        }
        val searchBar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassDrawable(0x22FFFFFF, HAIRLINE, activity.dpf(22f))
            setPadding(activity.dp(14), activity.dp(4), activity.dp(14), activity.dp(4))
        }
        val input = EditText(activity).apply {
            hint = "Search"
            setHintTextColor(0x88FFFFFF.toInt())
            setTextColor(Color.WHITE)
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            background = null
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val counts = TextView(activity).apply { styleBody(12f, 0x99FFFFFF.toInt()) }
        searchBar.addView(input)
        searchBar.addView(counts)
        card.addView(searchBar)
        val appsLabel = TextView(activity).apply {
            text = "APPS"
            styleBody(11f, 0x99FFFFFF.toInt(), bold = true)
            letterSpacing = 0.12f
            setPadding(0, activity.dp(14), 0, activity.dp(8))
        }
        card.addView(appsLabel)
        val appsRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val appsScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            addView(appsRow)
        }
        card.addView(appsScroll)
        val titlesLabel = TextView(activity).apply {
            text = "MOVIES & SHOWS"
            styleBody(11f, 0x99FFFFFF.toInt(), bold = true)
            letterSpacing = 0.12f
            setPadding(0, activity.dp(12), 0, activity.dp(8))
        }
        card.addView(titlesLabel)
        val titlesRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val titlesScroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            addView(titlesRow)
        }
        card.addView(titlesScroll)
        card.addView(TextView(activity).apply {
            text = "OK: Open in CineLive   ·   Back: Close"
            gravity = Gravity.CENTER
            styleBody(12f, 0xCCFFFFFF.toInt())
            setPadding(0, activity.dp(8), 0, 0)
        })
        fun openHit(hit: SearchHit) {
            when (hit) {
                is SearchHit.TitleHit -> launchKnownTitle(activity, controller, hit)
                is SearchHit.AppHit -> {
                    val app = controller.apps.firstOrNull { it.packageName == hit.packageName }
                    if (app != null) controller.launchApp(activity, app)
                    else controller.onToast?.invoke("Couldn't open ${hit.label}")
                }
                is SearchHit.CineLiveQuery -> controller.launchQuery(activity, hit.query)
            }
            owner.dismiss()
        }
        fun paint(hits: List<SearchHit>) {
            val apps = hits.filterIsInstance<SearchHit.AppHit>()
            val titles = hits.filterIsInstance<SearchHit.TitleHit>()
            counts.text = "${apps.size} apps · ${titles.size} movies & shows"
            appsRow.removeAllViews()
            titlesRow.removeAllViews()
            apps.forEach { hit ->
                val cell = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(activity.dp(88), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = activity.dp(10)
                    }
                    isFocusable = true
                    isClickable = true
                    setOnClickListener { openHit(hit) }
                    tvFocus(16f, scale = 1.08f)
                }
                val icon = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(activity.dp(56), activity.dp(56))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    background = glassDrawable(0x22FFFFFF, HAIRLINE, activity.dpf(16f))
                    clipToOutline = true
                    outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
                    runCatching {
                        setImageDrawable(activity.packageManager.getApplicationIcon(hit.packageName))
                    }
                }
                cell.addView(icon)
                cell.addView(TextView(activity).apply {
                    text = hit.label
                    gravity = Gravity.CENTER
                    styleBody(11f)
                    maxLines = 1
                    setPadding(0, activity.dp(4), 0, 0)
                })
                appsRow.addView(cell)
            }
            titles.forEach { hit ->
                val cell = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(activity.dp(112), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = activity.dp(10)
                    }
                    isFocusable = true
                    isClickable = true
                    setOnClickListener { openHit(hit) }
                    tvFocus(12f, scale = 1.06f)
                }
                val poster = ImageView(activity).apply {
                    layoutParams = LinearLayout.LayoutParams(activity.dp(112), activity.dp(168))
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = glassDrawable(0x22FFFFFF, HAIRLINE, activity.dpf(12f))
                    clipToOutline = true
                    outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
                }
                val uri = posterUrl(hit.posterUri, hit.imdbId ?: hit.id)
                if (!uri.isNullOrBlank()) {
                    val key = "search:${hit.id}"
                    val cached = controller.cache.get(key)
                    if (cached != null) poster.setImageBitmap(cached)
                    else controller.cache.load(key, poster) {
                        controller.cache.fetchRemote(key, uri, POSTER_MAX_W, POSTER_MAX_H, android.graphics.Bitmap.Config.ARGB_8888, true)
                    }
                }
                cell.addView(poster)
                cell.addView(TextView(activity).apply {
                    text = hit.name
                    styleBody(12f, bold = true)
                    maxLines = 1
                    setPadding(0, activity.dp(4), 0, 0)
                })
                cell.addView(TextView(activity).apply {
                    text = hit.meta
                    styleBody(11f, 0x99FFFFFF.toInt())
                    maxLines = 1
                })
                titlesRow.addView(cell)
            }
        }
        paint(controller.searchHits(""))
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (controller.soundsOn) controller.sounds.play(Sounds.KEY_TAP)
                controller.searchLive(s?.toString().orEmpty()) { hits -> paint(hits) }
            }
        })
        input.setOnEditorActionListener { _, action, event ->
            if (action == EditorInfo.IME_ACTION_SEARCH || event?.keyCode == KeyEvent.KEYCODE_ENTER) {
                val hits = controller.searchHits(input.text.toString())
                val title = hits.filterIsInstance<SearchHit.TitleHit>().firstOrNull()
                val query = hits.filterIsInstance<SearchHit.CineLiveQuery>().firstOrNull()
                when {
                    title != null -> launchKnownTitle(activity, controller, title)
                    query != null -> controller.launchQuery(activity, query.query)
                    input.text.isNotBlank() -> controller.launchQuery(activity, input.text.toString())
                }
                owner.dismiss()
                true
            } else false
        }
        root.addView(card)
        input.post { input.requestFocus() }
        root
    }
}

fun showQuickDialog(
    activity: Activity,
    host: ViewGroup,
    controller: Controller,
    item: CwItem,
    allowRemove: Boolean,
    onResume: () -> Unit,
) {
    val actions = buildList {
        add(QuickKind.Resume)
        add(QuickKind.CineLive)
        if (allowRemove) add(QuickKind.Remove)
    }
    showModal(activity, host, activity.currentFocus) { owner ->
        val root = FrameLayout(activity).apply { setBackgroundColor(0xCC000000.toInt()) }
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = glassDrawable(DRAWER, HAIRLINE, activity.dpf(20f))
            val p = activity.dp(16)
            setPadding(p, p, p, p)
            layoutParams = FrameLayout.LayoutParams(activity.dp(360), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        card.addView(TextView(activity).apply {
            text = item.title
            styleBody(18f, bold = true)
            maxLines = 1
        })
        card.addView(TextView(activity).apply {
            text = item.subtitle
            styleBody(12f, 0xB3FFFFFF.toInt())
            setPadding(0, activity.dp(4), 0, activity.dp(8))
        })
        actions.forEach { action ->
            val button = TextView(activity).apply {
                text = if (action == QuickKind.CineLive) "Open in ${controller.playerLabel()}" else action.label
                asPill(if (action == QuickKind.Remove) 0x33FF8A8A else themeFill(controller.theme))
                setOnClickListener {
                    owner.dismiss()
                    when (action) {
                        QuickKind.Resume -> onResume()
                        QuickKind.CineLive -> controller.launchDetail(activity, item)
                        QuickKind.Remove -> controller.remove(item)
                    }
                }
            }
            card.addView(gap(activity, button))
        }
        root.addView(card)
        card.post { (card.getChildAt(2) as? View)?.requestFocus() }
        root
    }
}

private class PlayerAdapter(
    private val items: List<AppEntry>,
    var selected: String,
    private val onPick: (AppEntry) -> Unit,
) : androidx.recyclerview.widget.RecyclerView.Adapter<PlayerAdapter.Holder>() {
    override fun getItemCount(): Int = items.size
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val label = TextView(parent.context).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            asPill(0x18FFFFFF)
        }
        return Holder(label)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val app = items[position]
        val mark = if (app.packageName == selected) "●  " else "○  "
        holder.label.text = mark + app.label
        holder.label.setOnClickListener { onPick(app) }
    }

    class Holder(val label: TextView) : androidx.recyclerview.widget.RecyclerView.ViewHolder(label)
}

private class SearchAdapter(
    private val cache: BitmapCache,
    private val onClick: (SearchHit) -> Unit,
) : androidx.recyclerview.widget.RecyclerView.Adapter<SearchAdapter.Holder>() {
    private val items = ArrayList<SearchHit>()
    fun submit(next: List<SearchHit>) {
        items.clear()
        items.addAll(next)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val context = parent.context
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = context.dp(6)
            }
            background = glassDrawable(0x18FFFFFF, HAIRLINE, context.dpf(16f))
            setPadding(context.dp(8), context.dp(6), context.dp(12), context.dp(6))
        }
        val image = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(context.dp(46), context.dp(28))
        }
        val label = TextView(context).apply {
            styleBody(14f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = context.dp(10)
            }
            maxLines = 1
        }
        row.addView(image)
        row.addView(label)
        return Holder(row, image, label)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val hit = items[position]
        holder.label.text = when (hit) {
            is SearchHit.TitleHit -> hit.name
            is SearchHit.AppHit -> hit.label
            is SearchHit.CineLiveQuery -> "Open “${hit.query}” in your movie player"
        }
        val title = hit as? SearchHit.TitleHit
        val poster = title?.posterUri
        if (title != null && poster != null) {
            val key = "poster:${title.id}"
            holder.image.tag = key
            val cached = cache.get(key)
            if (cached != null) holder.image.setImageBitmap(cached)
            else {
                holder.image.setImageDrawable(null)
                cache.load(key, holder.image) { cache.fetchRemote(key, poster, POSTER_MAX_W, POSTER_MAX_H) }
            }
        } else {
            holder.image.setImageDrawable(null)
        }
        holder.row.setOnClickListener { onClick(hit) }
    }

    class Holder(val row: LinearLayout, val image: ImageView, val label: TextView) :
        androidx.recyclerview.widget.RecyclerView.ViewHolder(row)
}

internal fun launchKnownTitle(activity: Activity, controller: Controller, hit: com.liquidglass.tvlauncher.logic.SearchHit.TitleHit) {
    val card = controller.findTitle(hit.id) ?: com.liquidglass.tvlauncher.logic.TitleCard(
        id = hit.id,
        name = hit.name,
        kind = if (hit.kind == "series") "Show" else "Movie",
        tags = emptySet(),
        trending = true,
        hdr = false,
        meta = hit.meta,
        synopsis = hit.synopsis.ifBlank { hit.meta },
        art = com.liquidglass.tvlauncher.logic.artForTitle(hit.name),
        ambient = com.liquidglass.tvlauncher.logic.ambientForTitle(hit.name),
        kicker = hit.meta,
        posterUri = hit.posterUri,
        backgroundUri = hit.posterUri,
        imdbId = hit.imdbId ?: hit.id.removePrefix("cinemeta:movie:").removePrefix("cinemeta:series:").takeIf { it.startsWith("tt") },
        deeplinkType = if (hit.kind == "series") "series" else "movie",
    )
    controller.launchCard(activity, card)
}

private fun field(activity: Activity, hint: String, value: String): android.widget.EditText {
    return android.widget.EditText(activity).apply {
        this.hint = hint
        setText(value)
        setHintTextColor(0x88FFFFFF.toInt())
        setTextColor(Color.WHITE)
        setSingleLine(true)
        background = glassDrawable(0x22FFFFFF, HAIRLINE, activity.dpf(12f))
        val pad = activity.dp(10)
        setPadding(pad, pad, pad, pad)
    }
}

private fun section(activity: Activity, label: String): TextView = TextView(activity).apply {
    text = label.uppercase()
    styleBody(10f, 0x88FFFFFF.toInt(), bold = true)
    setPadding(0, activity.dp(12), 0, activity.dp(4))
}

private fun rowButton(activity: Activity, label: String, onClick: () -> Unit): View {
    return gap(activity, TextView(activity).apply {
        text = label
        asPill(0x18FFFFFF)
        setOnClickListener { onClick() }
    })
}

private fun gap(activity: Activity, view: View): View {
    view.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        topMargin = activity.dp(6)
    }
    return view
}

private fun choiceRow(activity: Activity, labels: List<String>, selected: Int, onPick: (Int) -> Unit): LinearLayout {
    return LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = activity.dp(4)
        }
        val chips = ArrayList<TextView>(labels.size)
        var current = selected.coerceIn(0, (labels.size - 1).coerceAtLeast(0))
        fun paint() {
            val styles = choiceStyles(labels, current)
            chips.forEachIndexed { index, chip ->
                val style = styles[index]
                chip.text = style.label
                chip.setTextColor(style.textColor)
                chip.background = glassDrawable(style.fill, style.fill, activity.dpf(14f))
            }
        }
        labels.forEachIndexed { index, _ ->
            val chip = TextView(activity).apply {
                gravity = Gravity.CENTER
                maxLines = 2
                styleBody(12f, bold = true)
                isFocusable = true
                isClickable = true
                isFocusableInTouchMode = true
                val padH = activity.dp(8)
                val padV = activity.dp(8)
                setPadding(padH, padV, padH, padV)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = if (index == labels.lastIndex) 0 else activity.dp(6)
                }
                tvFocus(14f, CHOICE_FOCUS_STROKE, strokeDp = CHOICE_FOCUS_STROKE_DP, scale = CHOICE_FOCUS_SCALE)
                setOnClickListener {
                    current = index
                    paint()
                    requestFocus()
                    onPick(index)
                }
            }
            chips += chip
            addView(chip)
        }
        paint()
    }
}

private fun bluetoothLabel(controller: Controller): String {
    val name = controller.audio.connectedName
    return when {
        controller.audio.permissionNeeded -> "Bluetooth  ·  Allow name"
        name != null -> "Bluetooth  ·  $name"
        controller.audio.adapterOn -> "Bluetooth  ·  No audio device"
        else -> "Bluetooth audio"
    }
}
