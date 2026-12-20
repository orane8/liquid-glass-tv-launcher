package com.liquidglass.tvlauncher

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.liquidglass.tvlauncher.data.AppEntry
import com.liquidglass.tvlauncher.session.Controller
import com.liquidglass.tvlauncher.ui.ShellView
import com.liquidglass.tvlauncher.ui.showControlCenter
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class StartupTest {
    @Test
    fun freshLaunchLaysOutTheDockAndOpensEverySection() {
        launch(seedLegacyPrefs = false)
    }

    @Test
    @Config(sdk = [34])
    fun v09PrefsSurviveLaunchOnApi34() {
        launch(seedLegacyPrefs = true)
    }

    private fun launch(seedLegacyPrefs: Boolean) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("liquid_glass", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        if (seedLegacyPrefs) {
            prefs.edit()
                .putString("theme", "warm")
                .putString("pack", "city")
                .putString("timeout", "5m")
                .putString("pins", "tv.onnliv.tv,com.example.tizentube")
                .putBoolean("sounds", true)
                .putString("update_source", "orane8/liquid-glass-tv-launcher")
                .putString("player_pkg", "tv.onnliv.tv")
                .putString("cinemeta_movie", """{"metas":[{"name":"Old"}]}""")
                .commit()
        }
        // Exercise the existing Classic layout, which remains selectable.
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getSharedPreferences("liquid_glass", 0).edit().putBoolean("classic", true).commit()
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume().get()
        val shell = activityField<ShellView>(activity, "shell")
        val controller = activityField<Controller>(activity, "controller")
        controller.dock = listOf(
            AppEntry("tv.onnliv.tv", "CineLive", "com.nuvio.tv.launcher.AppIconDefault", true),
            AppEntry("com.example.tizentube", "TizenTube", null, true),
        )
        controller.onApps?.invoke()
        val dockRow = shellField<View>(shell, "dockRow")
        assertTrue(dockRow.layoutParams is LinearLayout.LayoutParams)
        measure(shell)
        click(shell, "Movies")
        measure(shell)
        click(shell, "Shows")
        measure(shell)
        val dialog = showControlCenter(activity, shell, controller, {}, {}, {}, {})
        assertTrue(dialog.isShowing)
        dialog.dismiss()
        click(shell, "Home")
        measure(shell)
    }

    private fun measure(shell: View) {
        val width = View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY)
        val height = View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)
        shell.measure(width, height)
        shell.layout(0, 0, 1920, 1080)
    }

    private fun click(root: View, label: String) {
        val match = findText(root, label) ?: error("No control labeled $label")
        match.performClick()
    }

    private fun findText(root: View, label: String): TextView? {
        if (root is TextView && root.text?.toString() == label) return root
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                findText(root.getChildAt(index), label)?.let { return it }
            }
        }
        return null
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
