package com.liquidglass.tvlauncher.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import com.liquidglass.tvlauncher.data.AppEntry
import com.liquidglass.tvlauncher.logic.*
import java.util.concurrent.Executors
import kotlin.math.max

/** Resolve only visible assets. Abandon queued work when the remote has moved on. */
internal class ReelArt(private val view: ReelView) {
    private val workers = Executors.newFixedThreadPool(2)
    private val pending = HashSet<String>()
    private val failed = android.util.LruCache<String, Long>(100)
    private val colors = android.util.LruCache<String, Int>(64)
    private val cache = view.model.cache
    @Volatile private var visible = emptySet<String>()
    private val frame = mutableSetOf<String>()

    fun clear() { visible = emptySet(); colors.evictAll() }
    fun dispose() { workers.shutdownNow() }
    fun endFrame() {
        if (visible != frame) visible = frame.toSet()
        frame.clear()
    }

    private fun request(key: String, tint: Boolean = false, load: () -> Bitmap?): Bitmap? {
        frame.add(key)
        val hit = cache.get(key)
        if (hit != null) {
            if (tint && colors.get(key) == null) colors.put(key, sample(hit))
            return hit
        }
        if (workers.isShutdown || (failed.get(key) ?: 0L) > SystemClock.uptimeMillis() || !pending.add(key)) return null
        visible = visible + key
        workers.execute {
            val wanted = key in visible
            val bitmap = if (wanted) runCatching(load).getOrNull() else null
            val color = if (bitmap != null && tint) sample(bitmap) else null
            view.post {
                pending.remove(key)
                if (!workers.isShutdown) {
                    if (color != null) colors.put(key, color)
                    if (bitmap != null) cache.put(key, bitmap)
                    else if (wanted) failed.put(key, SystemClock.uptimeMillis() + 30000L)
                    if (key in visible) view.invalidate()
                }
            }
        }
        return null
    }

    fun icon(entry: AppEntry) = request("icon:${entry.packageName}") { view.model.icon(entry) }

    fun local(id: Int, full: Boolean = false) = request("reel-res:$id:$full") {
        Posters.decode(view.context, id, if (full) 1920 else 256, if (full) 1080 else 144, exact = true)
    }

    fun accent(item: CwItem?) = colors.get("reel-cover:${item?.posterUri}:${item?.imdbId}")
        ?: Color.rgb(168,215,249)

    fun cover(poster: String?, imdb: String?): Bitmap? {
        if (poster.isNullOrBlank() && imdb.isNullOrBlank()) return null
        val key = "reel-cover:$poster:$imdb"
        return request(key, true) {
            heroArtSources(null, poster, imdb).firstNotNullOfOrNull {
                cache.fetchRemote(key, it.url, 500, 750, Bitmap.Config.RGB_565, true)
            }
        }
    }

    fun backdrop(background: String?, id: String?): Bitmap? {
        val url = landscapeArtUrl(background, null, id) ?: return null
        return request("reel-wide:$url") {
            cache.fetchRemote("reel-wide:$url", url, 1440, 810, Bitmap.Config.RGB_565, true)
        }
    }

    private fun sample(b: Bitmap): Int {
        val hsv = FloatArray(3)
        var score = 0f
        var best = Color.rgb(168,215,249)
        for (i in 1..9) for (j in 1..9) {
            Color.colorToHSV(b.getPixel(b.width*i/10,b.height*j/10), hsv)
            val s = hsv[1] * hsv[2]
            if (s > score && hsv[2] > .33f) {
                score = s
                hsv[1] = max(.18f, hsv[1] * .44f)
                hsv[2] = 1f
                best = Color.HSVToColor(hsv)
            }
        }
        return best
    }
}
