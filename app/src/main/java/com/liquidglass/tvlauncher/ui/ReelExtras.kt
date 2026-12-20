package com.liquidglass.tvlauncher.ui

import android.os.SystemClock
import com.liquidglass.tvlauncher.data.CinemetaClient
import com.liquidglass.tvlauncher.data.NetGate
import com.liquidglass.tvlauncher.logic.*
import org.json.JSONObject
import java.time.Instant
import kotlin.math.pow

internal data class Premiere(val season: Int, val episode: Int, val at: Long) {
    fun label(now: Long): String? {
        if (at <= now) return null
        val minutes = (at - now + 59_999L) / 60_000
        val whenText = when {
            minutes >= 1440 -> "${minutes/1440}d ${minutes/60%24}h"
            minutes >= 60 -> "${minutes/60}h ${minutes%60}m"
            else -> "${minutes}m"
        }
        return "S$season E$episode  ·  in $whenText"
    }
}

internal fun nextPremiere(json: String, now: Long): Premiere? {
    val episodes = JSONObject(json).optJSONObject("meta")?.optJSONArray("videos") ?: return null
    var next: Premiere? = null
    for (i in 0 until episodes.length()) {
        val e = episodes.optJSONObject(i) ?: continue
        val s = e.optInt("season")
        val n = e.optInt("episode")
        val at = runCatching { Instant.parse(e.optString("released")).toEpochMilli() }.getOrNull() ?: continue
        if (s > 0 && n > 0 && at > now && at < (next?.at ?: Long.MAX_VALUE)) next = Premiere(s,n,at)
    }
    return next
}

/** Wait for navigation to settle before looking up a single show's public schedule. */
internal class ReelExtras(private val view: ReelView) {
    private val cache = android.util.LruCache<String,Pair<Long,Premiere?>>(32)
    private val pending = mutableSetOf<String>()
    private val fetch = Runnable {
        if (view.page != ReelPage.Shows || !view.isAttachedToWindow) return@Runnable
        val id = view.card?.imdbId ?: return@Runnable
        if (!id.matches(Regex("tt[0-9]{5,12}"))) return@Runnable
        val old = cache.get(id)
        if (old != null && old.first > SystemClock.uptimeMillis() &&
            (old.second?.at ?: Long.MAX_VALUE) > System.currentTimeMillis()) return@Runnable
        if (!pending.add(id)) return@Runnable
        NetGate.executor.execute {
            val answer = runCatching {
                nextPremiere(CinemetaClient().fetch(cinemetaMetaUrl("series",id)),System.currentTimeMillis())
            }
            view.post {
                pending.remove(id)
                val ttl = if (answer.isSuccess) 3_600_000L else 300_000L
                cache.put(id, Pair(SystemClock.uptimeMillis()+ttl,answer.getOrNull()))
                if (view.card?.imdbId == id) view.invalidate()
            }
        }
    }
    fun cancel() { view.removeCallbacks(fetch) }
    fun schedule() {
        cancel()
        if (view.page == ReelPage.Shows) view.postDelayed(fetch,750L)
    }
    fun countdown(): String? = view.card?.imdbId?.let { cache.get(it)?.second?.label(System.currentTimeMillis()) }

    fun save(card: TitleCard) {
        val key = "box:" + card.id
        val edit = view.prefs.edit()
        if (card.id !in view.model.watchlist) edit.remove(key)
        else edit.putString(key,JSONObject().put("name",card.name).put("type",card.deeplinkType)
            .put("meta",card.meta).put("plot",card.synopsis).put("poster",card.posterUri)
            .put("background",card.backgroundUri).put("imdb",card.imdbId).toString())
        edit.apply()
    }

    fun collection(type: String): List<TitleCard> = view.model.watchlist.mapNotNull { id ->
        val stored = view.prefs.getString("box:$id",null)
        val card = view.model.findTitle(id) ?: stored?.let {
            runCatching {
                val data = JSONObject(it)
                val title = data.getString("name")
                val kind = data.getString("type")
                TitleCard(id,title,if (kind=="series") "Show" else "Movie",emptySet(),false,false,
                    data.optString("meta"),data.optString("plot"),artForTitle(title),ambientForTitle(title),
                    "My box set",data.optString("poster").ifBlank { null },
                    data.optString("background").ifBlank { null },data.optString("imdb").ifBlank { null },kind)
            }.getOrNull()
        }
        card?.takeIf { it.deeplinkType == type }
    }.sortedBy { it.name.lowercase() }
}

internal fun easeOut(t: Float): Float = 1f - (1f-t.coerceIn(0f,1f)).pow(3)
