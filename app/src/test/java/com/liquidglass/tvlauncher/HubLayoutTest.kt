package com.liquidglass.tvlauncher

import android.content.Intent
import android.graphics.Rect
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import com.liquidglass.tvlauncher.data.Intents
import com.liquidglass.tvlauncher.logic.Art
import com.liquidglass.tvlauncher.logic.CineLiveLaunch
import com.liquidglass.tvlauncher.logic.CineLiveLinks
import com.liquidglass.tvlauncher.logic.Packages
import com.liquidglass.tvlauncher.logic.TitleCard
import com.liquidglass.tvlauncher.session.Controller
import com.liquidglass.tvlauncher.ui.ShellView
import com.liquidglass.tvlauncher.ui.showControlCenter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], qualifiers = "w1920dp-h1080dp-land")
class HubLayoutTest {
    @Test
    fun moviesAndShowsKeepRowsBelowTheHero() {
        walk(30)
    }

    @Test
    @Config(sdk = [34])
    fun homeDockAndHubsOnApi34() {
        walk(34)
    }

    @Test
    @Config(sdk = [30], qualifiers = "w960dp-h540dp-land-xhdpi")
    fun homeFits1080pWithoutVerticalScroll() {
        // Exercise the existing Classic layout, which remains selectable.
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("liquid_glass", 0).edit().putBoolean("classic", true).commit()
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val shell = activityField<ShellView>(activity, "shell")
        val controller = activityField<Controller>(activity, "controller")
        assertEquals(2f, activity.resources.displayMetrics.density, 0.01f)
        shadowOf(Looper.getMainLooper()).idle()
        val apps = listOf(
            com.liquidglass.tvlauncher.data.AppEntry("tv.onnliv.tv", "CineLive", Packages.CINE_LIVE_ACTIVITY, true),
            com.liquidglass.tvlauncher.data.AppEntry("com.example.tizentube", "TizenTube", null, true),
        )
        val paintApps = controller.onApps
        controller.onApps = {
            controller.dock = apps
            paintApps?.invoke()
        }
        controller.dock = apps
        controller.onApps?.invoke()
        measure(shell)
        shadowOf(Looper.getMainLooper()).idle()
        measure(shell)

        val home = shellField<View>(shell, "homeScroller")
        val nav = shellField<View>(shell, "topNav")
        val hero = shellField<View>(shell, "homeBlock")
        val watching = shellField<View>(shell, "cwSection")
        val dock = shellField<View>(shell, "dockHost")
        assertFalse(home is NestedScrollView)
        assertFalse(home is ScrollView)
        assertFalse(hasScroller(home))
        assertEquals(0, home.scrollY)
        assertEquals(0, shell.scrollY)
        assertEquals(View.VISIBLE, watching.visibility)
        assertEquals(View.VISIBLE, dock.visibility)

        val navBox = bounds(shell, nav)
        val heroBox = bounds(shell, hero)
        val watchingBox = bounds(shell, watching)
        val dockBox = bounds(shell, dock)
        val tab = bounds(shell, findShown(shell, "Home") ?: error("Home tab missing"))
        assertTrue(findShown(shell, "Up Next") != null)
        assertTrue(findShown(shell, "Search") != null)
        assertTrue(findShown(shell, "Control") != null)
        assertTrue("nav ${navBox.toShortString()}", navBox.top >= 0 && navBox.height() in 100..124)
        assertTrue("tab ${tab.toShortString()}", tab.top in 8..48 && tab.bottom in 40..100)
        assertTrue("hero ${heroBox.toShortString()}", heroBox.height() in 520..760)
        assertTrue("continue ${watchingBox.toShortString()}", watchingBox.height() in 520..760)
        assertTrue("dock ${dockBox.toShortString()}", dockBox.height() in 160..220)
        assertTrue(navBox.bottom <= heroBox.top)
        assertTrue(heroBox.right <= watchingBox.left + 8)
        assertTrue(heroBox.bottom <= dockBox.top + 8)
        assertTrue(watchingBox.bottom <= dockBox.top + 8)
        assertTrue(dockBox.bottom <= 1080)

        val heroArt = shellField<ImageView>(shell, "heroArt")
        val heroFade = shellField<ImageView>(shell, "heroFade")
        assertNull(heroArt.drawable)
        assertNull(heroFade.drawable)

        val dockRow = shellField<ViewGroup>(shell, "dockRow")
        assertTrue(dockRow.childCount > 0)
        assertTrue(dockRow.getChildAt(0).requestFocus())
        shadowOf(Looper.getMainLooper()).idle()
        measure(shell)
        assertEquals(0, home.scrollY)
        assertEquals(navBox.top, bounds(shell, nav).top)
        assertTrue(bounds(shell, dock).bottom <= 1080)
        assertTrue(bounds(shell, nav).bottom <= bounds(shell, hero).top)

        findShown(shell, "Home")?.requestFocus()
        repeat(4) {
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN))
            shadowOf(Looper.getMainLooper()).idle()
        }
        measure(shell)
        assertEquals(0, home.scrollY)
        assertEquals(navBox.top, bounds(shell, nav).top)
        assertTrue(bounds(shell, dock).bottom <= 1080)
        assertTrue(bounds(shell, hero).right <= bounds(shell, watching).left + 8)
        assertTrue(bounds(shell, watching).bottom <= bounds(shell, dock).top + 8)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun cineLiveIntentCarriesNativeExtras() {
        val play = CineLiveLinks.plan(null, "tt1160419", "movie", stream = true, subtitle = "S2 · E4") as CineLiveLaunch.Direct
        val playing = Intents.cineLiveIntent(play, "Dune", "https://img/poster.jpg", "https://img/backdrop.jpg")
        assertEquals(Packages.CINE_LIVE, playing.component?.packageName)
        assertEquals(Packages.CINE_LIVE_MAIN, playing.component?.className)
        val mask = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        assertEquals(mask, playing.flags and mask)
        assertEquals("tt1160419", playing.getStringExtra("contentId"))
        assertEquals("movie", playing.getStringExtra("contentType"))
        assertEquals("stream", playing.getStringExtra("launchMode"))
        assertEquals("Dune", playing.getStringExtra("name"))
        assertEquals("https://img/poster.jpg", playing.getStringExtra("poster"))
        assertEquals("https://img/backdrop.jpg", playing.getStringExtra("backdrop"))
        assertEquals(2, playing.getIntExtra("season", -1))
        assertEquals(4, playing.getIntExtra("episode", -1))
        assertEquals("nuvio://detail/movie/tt1160419", playing.data?.toString())

        val details = CineLiveLinks.plan(null, "tt0944947", "series", stream = false) as CineLiveLaunch.Direct
        val detailIntent = Intents.cineLiveIntent(details, "Game of Thrones", null, null)
        assertFalse(detailIntent.hasExtra("launchMode"))
        assertEquals("series", detailIntent.getStringExtra("contentType"))
        assertEquals("nuvio://detail/series/tt0944947", detailIntent.data?.toString())
        assertEquals(Packages.CINE_LIVE_MAIN, detailIntent.component?.className)
    }

    private fun walk(sdk: Int) {
        // Exercise the existing Classic layout, which remains selectable.
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("liquid_glass", 0).edit().putBoolean("classic", true).commit()
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val shell = activityField<ShellView>(activity, "shell")
        val controller = activityField<Controller>(activity, "controller")
        measure(shell)
        assertHome(shell)
        controller.dock = listOf(
            com.liquidglass.tvlauncher.data.AppEntry("tv.onnliv.tv", "CineLive", Packages.CINE_LIVE_ACTIVITY, true),
            com.liquidglass.tvlauncher.data.AppEntry("com.example.tizentube", "TizenTube", null, true),
        )
        controller.onApps?.invoke()
        measure(shell)
        val dockRow = shellField<View>(shell, "dockRow")
        assertTrue(dockRow.layoutParams is LinearLayout.LayoutParams)
        openHub(shell, controller, "Movies", series = false)
        assertHub(shell, "Trending Now")
        openHub(shell, controller, "Shows", series = true)
        assertHub(shell, "Trending Now")
        val home = shellField<View>(shell, "homeScroller")
        val movies = shellField<View>(shell, "movieScroller")
        assertEquals(View.GONE, home.visibility)
        assertEquals(View.GONE, movies.visibility)
        val dialog = showControlCenter(activity, shell, controller, {}, {}, {}, {})
        assertTrue(dialog.isShowing)
        assertTrue(findContaining(dialog.window?.decorView ?: shell, "Check Now") != null)
        assertTrue(findContaining(dialog.window?.decorView ?: shell, "Lumen v${BuildConfig.VERSION_NAME}") != null)
        assertTrue(findContaining(dialog.window?.decorView ?: shell, "Scenic 4K") != null)
        assertTrue(findContaining(dialog.window?.decorView ?: shell, "Check for Updates") != null)
        assertTrue(findContaining(dialog.window?.decorView ?: shell, "Check Now") != null)
        dialog.dismiss()
        click(shell, "Home")
        measure(shell)
        assertEquals(View.VISIBLE, home.visibility)
        assertEquals(View.GONE, shellField<View>(shell, "hubBlock").visibility)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(sdk == 30 || sdk == 34)
    }

    @Test
    fun upNextDownStaysInTheQueueAndKeepsCardOrder() {
        // Exercise the existing Classic layout, which remains selectable.
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("liquid_glass", 0).edit().putBoolean("classic", true).commit()
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val shell = activityField<ShellView>(activity, "shell")
        measure(shell)
        shadowOf(Looper.getMainLooper()).idle()
        val row = shellField<ViewGroup>(shell, "cwRow")
        assertTrue(row.childCount >= 2)
        val before = (0 until row.childCount).map { row.getChildAt(it).contentDescription?.toString() }
        assertTrue(row.getChildAt(0).requestFocus())
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(shell.handleKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(row.getChildAt(1).isFocused)
        val after = (0 until row.childCount).map { row.getChildAt(it).contentDescription?.toString() }
        assertEquals(before, after)
        assertTrue(shell.handleKey(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN)))
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(row.getChildAt(2).isFocused)
        assertEquals(before, (0 until row.childCount).map { row.getChildAt(it).contentDescription?.toString() })
        row.getChildAt(2).performClick()
        assertEquals(before[2], row.getChildAt(2).contentDescription?.toString())
    }

    private fun assertHome(shell: ShellView) {
        assertNull(findShown(shell, "onn TV"))
        val status = shellField<TextView>(shell, "statusLine")
        assertFalse(status.text.toString().contains("Wi-Fi"))
        assertTrue(findShown(shell, "Up Next") != null)
        assertTrue(findShown(shell, "Home") != null)
    }

    private fun openHub(shell: ShellView, controller: Controller, tab: String, series: Boolean) {
        val rows = sampleRows(series)
        if (series) controller.showRows = rows else controller.movieRows = rows
        click(shell, tab)
        if (series) controller.showRows = rows else controller.movieRows = rows
        controller.onCatalog?.invoke()
        measure(shell)
    }

    private fun assertHub(shell: ShellView, heading: String) {
        val hero = shellField<View>(shell, "heroContainer")
        val rows = shellField<ViewGroup>(shell, "rowsContainer")
        val home = shellField<View>(shell, "homeScroller")
        assertEquals(View.GONE, home.visibility)
        assertTrue(rows.top >= hero.bottom)
        assertTrue(rows.clipChildren)
        assertTrue(rows.clipToPadding)
        val play = findShown(shell, "Play in CineLive") ?: error("Play in CineLive is not on screen")
        val title = findShown(shell, heading) ?: error("$heading is not on screen")
        assertTrue(play.width > 0 && play.height > 0)
        assertTrue(title.width > 0 && title.height > 0)
        assertFalse(Rect.intersects(bounds(shell, play), bounds(shell, title)))
    }

    private fun sampleRows(series: Boolean): List<List<TitleCard>> = listOf(
        listOf(card("tt1160419", "Dune", series)),
        emptyList(),
        emptyList(),
        listOf(card("tt0944947", "A Comedy", series)),
        emptyList(),
        emptyList(),
    )

    private fun card(id: String, name: String, series: Boolean) = TitleCard(
        id = "cinemeta:${if (series) "series" else "movie"}:$id",
        name = name,
        kind = if (series) "Show" else "Movie",
        tags = emptySet(),
        trending = true,
        hdr = false,
        meta = "2024",
        synopsis = "A short synopsis that stays inside the hero.",
        art = Art.City,
        ambient = 0x224466,
        kicker = if (series) "SERIES" else "MOVIE",
        imdbId = id,
        deeplinkType = if (series) "series" else "movie",
    )

    private fun measure(shell: View) {
        val width = View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
        val height = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
        shell.measure(width, height)
        shell.layout(0, 0, 1920, 1080)
    }

    private fun hasScroller(root: View): Boolean {
        if (root is NestedScrollView || root is ScrollView) return true
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                if (hasScroller(root.getChildAt(index))) return true
            }
        }
        return false
    }

    private fun bounds(root: View, child: View): Rect {
        val rect = Rect(0, 0, child.width, child.height)
        (root as ViewGroup).offsetDescendantRectToMyCoords(child, rect)
        return rect
    }

    private fun click(root: View, label: String) {
        val match = findShown(root, label) ?: error("No control labeled $label")
        match.performClick()
    }

    private fun findShown(root: View, label: String): TextView? {
        if (root is TextView && root.text?.toString() == label && visible(root)) return root
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                findShown(root.getChildAt(index), label)?.let { return it }
            }
        }
        return null
    }

    private fun findContaining(root: View, snippet: String): TextView? {
        if (root is TextView && root.text?.toString()?.contains(snippet) == true) return root
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                findContaining(root.getChildAt(index), snippet)?.let { return it }
            }
        }
        return null
    }

    private fun visible(view: View): Boolean {
        var current: View? = view
        while (current != null) {
            if (current.visibility != View.VISIBLE) return false
            current = current.parent as? View
        }
        return true
    }

    private fun <T> activityField(activity: MainActivity, name: String): T {
        val field = MainActivity::class.java.getDeclaredField(name)
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return field.get(activity) as T
    }

    private fun <T> shellField(shell: ShellView, name: String): T {
        val field = ShellView::class.java.getDeclaredField(name)
        field.isAccessible = true
        @Suppress("UNCHECKED_CAST")
        return field.get(shell) as T
    }
}
