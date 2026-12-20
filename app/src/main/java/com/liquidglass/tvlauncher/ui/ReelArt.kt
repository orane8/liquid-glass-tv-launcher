package com.liquidglass.tvlauncher.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import com.liquidglass.tvlauncher.data.AppEntry
import com.liquidglass.tvlauncher.logic.*
import java.util.concurrent.Executors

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
        val weights = FloatArray(24)
        for (i in 1..15) for (j in 1..15) {
            Color.colorToHSV(b.getPixel(b.width*i/16,b.height*j/16), hsv)
            if(hsv[2] < .11f || hsv[1] < .11f) continue
            val bin = ((hsv[0]+7.5f)/15f).toInt()%24
            val weight = if(hsv[0] in 147f..257f) 2.4f else 1f
            weights[bin] += weight * hsv[1] * (1f-kotlin.math.abs(hsv[2]-.58f))
        }
        val best = weights.indices.maxBy { weights[it]+.5f*(weights[(it+23)%24]+weights[(it+1)%24]) }
        return if(weights[best]<.1f) Color.rgb(168,215,249)
            else Color.HSVToColor(floatArrayOf(best*15f,.38f,1f))
    }
}
