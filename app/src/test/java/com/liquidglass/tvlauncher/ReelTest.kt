package com.liquidglass.tvlauncher

import com.liquidglass.tvlauncher.logic.asTitle
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.KeyEvent.*
import android.view.View
import android.view.ViewGroup
import com.liquidglass.tvlauncher.data.AppEntry
import com.liquidglass.tvlauncher.logic.Catalog
import com.liquidglass.tvlauncher.ui.ReelPage
import com.liquidglass.tvlauncher.ui.ReelView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30,34])
class ReelTest {
    private fun launch(): ReelView {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val view = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ReelView
        view.model.dock = listOf("CineLive","TizenTube").map { AppEntry("test.$it",it,null,true) }
        view.model.cw = Catalog.starterRow
        view.model.onContinue?.invoke()
        return view
    }

    private fun ReelView.press(vararg codes: Int) {
        for (code in codes) assertTrue(handleKey(KeyEvent(ACTION_DOWN,code)))
    }

    @Test fun selectionStaysOnTitleAcrossSyncAndRemoval() {
        val v = launch()
        v.press(KEYCODE_DPAD_RIGHT)
        val chosen = v.model.cw[1]
        assertEquals(chosen.id,v.selected?.id)
        v.model.cw = v.model.cw.reversed()
        v.model.onContinue?.invoke()
        assertEquals(chosen.id,v.selected?.id)
        v.model.cw = v.model.cw.filterNot { it.id == chosen.id }
        v.model.onContinue?.invoke()
        assertEquals(v.model.cw.first(),v.selected)
        v.model.cw = emptyList()
        v.model.onContinue?.invoke()
        v.press(KEYCODE_DPAD_LEFT)
        assertNull(v.selected)
    }

    @Test fun controlSearchAndWake() {
        val v = launch()
        v.press(KEYCODE_DPAD_UP,KEYCODE_DPAD_UP,KEYCODE_DPAD_CENTER)
        assertEquals(ReelPage.Search,v.page)
        v.press(KEYCODE_DPAD_CENTER,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_CENTER)
        assertEquals("AB",v.query)
        assertTrue(v.consumeBack())
        v.press(KEYCODE_DPAD_UP,KEYCODE_DPAD_UP,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_CENTER)
        assertEquals(ReelPage.Control,v.page)
        v.press(KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_CENTER)
        assertTrue(v.idle)
        v.wake()
        assertFalse(v.idle)
        assertEquals(ReelPage.Home,v.page)
    }

    @Test fun allDestinationsFitTheSameStage() {
        val v=launch()
        for (width in listOf(960,1280,1920)) {
            val height = width*9/16
            v.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY))
            v.layout(0,0,width,height)
            val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(bitmap)
            for ((i,section) in listOf(ReelPage.Movies,ReelPage.Shows,ReelPage.Apps).withIndex()) {
                v.focusNav()
                v.press(KEYCODE_DPAD_DOWN)
                repeat(2+i) { v.press(KEYCODE_DPAD_RIGHT) }
                v.press(KEYCODE_DPAD_CENTER)
                assertEquals(section,v.page)
                v.draw(canvas)
                assertTrue(v.consumeBack())
                assertEquals(0,v.scrollY)
            }
            v.press(KEYCODE_SEARCH)
            v.draw(canvas)
            v.press(KEYCODE_MENU)
            v.draw(canvas)
            v.focusNav()
            v.draw(canvas)
            bitmap.recycle()
        }
    }

    @Test fun onePressAdvancesImmediatelyAndTheStripSettles() {
        val v = launch()
        v.press(KEYCODE_DPAD_RIGHT)
        assertTrue(v.browsing)
        assertEquals(v.model.cw[1], v.selected)
        v.press(KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_RIGHT, KEYCODE_DPAD_LEFT)
        assertEquals(v.model.cw[2], v.selected)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
            .idleFor(2500, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertFalse(v.browsing)
        v.press(KEYCODE_DPAD_LEFT,KEYCODE_DPAD_DOWN)
        assertFalse(v.browsing)
        assertEquals(4,v.primary)
    }

    @Test fun backCancelsPendingEject() {
        val v = launch()
        v.reduced = false
        v.press(KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_CENTER)
        assertNotNull(v.ejectItem)
        val chosen = v.ejectItem
        v.model.cw = emptyList()
        v.model.onContinue?.invoke()
        assertSame(chosen,v.ejectItem)
        v.press(KEYCODE_BACK)
        assertNull(v.ejectItem)
    }

    @Test fun boxSetReturnsToMoviesAfterRemovingLastTitle() {
        val v = launch()
        v.model.movieRows = listOf(Catalog.starterRow.take(2).map { it.asTitle("movie") })
        v.press(KEYCODE_DPAD_DOWN,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_CENTER)
        val saved = v.card
        assertNotNull(saved)
        v.press(KEYCODE_MENU,KEYCODE_DPAD_UP)
        assertEquals(6,v.row)
        assertEquals(saved,v.card)
        v.press(KEYCODE_MENU)
        assertEquals(0,v.row)
        assertTrue(v.box.isEmpty())
    }

    @Test fun slidersAndAccessCardsReturnToControls() {
        val v=launch()
        v.press(KEYCODE_DPAD_UP,KEYCODE_DPAD_UP,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_CENTER)
        v.press(KEYCODE_DPAD_LEFT)
        assertEquals(14,v.index)
        v.press(KEYCODE_DPAD_DOWN)
        assertEquals(15,v.index)
        v.press(KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_DOWN)
        assertEquals(12,v.index)
        repeat(25) { v.press(KEYCODE_DPAD_LEFT) }
        assertEquals(15,v.light)
        repeat(25) { v.press(KEYCODE_DPAD_RIGHT) }
        assertEquals(100,v.light)
        v.press(KEYCODE_DPAD_DOWN)
        assertEquals(13,v.index)
        repeat(5) { v.press(KEYCODE_DPAD_DOWN) }
        assertEquals(10,v.index)
        v.press(KEYCODE_DPAD_DOWN)
        assertEquals(11,v.index)
    }

    @Test fun launchPreferenceIsIndependentOfReducedMotion() {
        val v=launch()
        v.press(KEYCODE_DPAD_UP,KEYCODE_DPAD_UP,KEYCODE_DPAD_RIGHT,KEYCODE_DPAD_CENTER)
        val motion=v.reduced
        val enabled=v.cinematic
        v.press(KEYCODE_DPAD_CENTER)
        assertEquals(!enabled,v.cinematic)
        assertEquals(!enabled,v.prefs.getBoolean("cinematic",enabled))
        assertEquals(motion,v.reduced)
        assertTrue(v.launchMs in 1L..999L)
    }
}
