package com.liquidglass.tvlauncher.data

import android.content.Context
import com.liquidglass.tvlauncher.logic.DEFAULT_UPDATE_REPO

class LauncherPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("liquid_glass", Context.MODE_PRIVATE)

    fun sounds(): Boolean = prefs.getBoolean(KEY_SOUNDS, true)
    fun setSounds(enabled: Boolean) = prefs.edit().putBoolean(KEY_SOUNDS, enabled).apply()

    fun theme(): String? = prefs.getString(KEY_THEME, null)
    fun setTheme(id: String) = prefs.edit().putString(KEY_THEME, id).apply()

    fun pack(): String? = prefs.getString(KEY_PACK, null)
    fun setPack(id: String) = prefs.edit().putString(KEY_PACK, id).apply()

    fun homeBackground(): String? = prefs.getString(KEY_HOME_BG, null)
    fun setHomeBackground(id: String) = prefs.edit().putString(KEY_HOME_BG, id).apply()

    fun timeout(): String? = prefs.getString(KEY_TIMEOUT, null)
    fun setTimeout(id: String) = prefs.edit().putString(KEY_TIMEOUT, id).apply()

    fun pins(): List<String>? {
        if (!prefs.contains(KEY_PINS)) return null
        return prefs.getString(KEY_PINS, "").orEmpty().split(',').filter { it.isNotBlank() }
    }

    fun setPins(pins: List<String>) = prefs.edit().putString(KEY_PINS, pins.joinToString(",")).apply()

    fun cineUnpinned(): Boolean = prefs.getBoolean(KEY_CINE_UNPINNED, false)
    fun setCineUnpinned(value: Boolean) = prefs.edit().putBoolean(KEY_CINE_UNPINNED, value).apply()

    fun tizenUnpinned(): Boolean = prefs.getBoolean(KEY_TIZEN_UNPINNED, false)
    fun setTizenUnpinned(value: Boolean) = prefs.edit().putBoolean(KEY_TIZEN_UNPINNED, value).apply()

    fun hidden(): Set<String> = prefs.getStringSet(KEY_HIDDEN, emptySet()).orEmpty().toSet()
    fun setHidden(ids: Set<String>) = prefs.edit().putStringSet(KEY_HIDDEN, ids.toSet()).apply()

    fun watchlist(): Set<String> = prefs.getStringSet(KEY_WATCH, emptySet()).orEmpty().toSet()
    fun setWatchlist(ids: Set<String>) = prefs.edit().putStringSet(KEY_WATCH, ids.toSet()).apply()

    fun player(): String? = prefs.getString(KEY_PLAYER, null)
    fun setPlayer(packageName: String) = prefs.edit().putString(KEY_PLAYER, packageName).apply()

    fun localPlays(): String = prefs.getString(KEY_LOCAL, "").orEmpty()
    fun setLocalPlays(encoded: String) = prefs.edit().putString(KEY_LOCAL, encoded).apply()

    fun listingsAsked(): Boolean = prefs.getBoolean(KEY_LISTINGS_ASKED, false)
    fun setListingsAsked() = prefs.edit().putBoolean(KEY_LISTINGS_ASKED, true).apply()
    fun listingsDenied(): Boolean = prefs.getBoolean(KEY_LISTINGS_DENIED, false)
    fun setListingsDenied(denied: Boolean) = prefs.edit().putBoolean(KEY_LISTINGS_DENIED, denied).apply()

    fun traktUser(): String = prefs.getString(KEY_TRAKT_USER, "").orEmpty()
    fun traktClient(): String = prefs.getString(KEY_TRAKT_CLIENT, "").orEmpty()
    fun setTrakt(username: String, clientId: String) {
        prefs.edit().putString(KEY_TRAKT_USER, username.trim()).putString(KEY_TRAKT_CLIENT, clientId.trim()).apply()
    }

    fun catalogJson(kind: String): String? = prefs.getString(catalogKey(kind), null)
    fun catalogAt(kind: String): Long = prefs.getLong(catalogAtKey(kind), 0L)
    fun setCatalog(kind: String, json: String, at: Long) {
        prefs.edit().putString(catalogKey(kind), json).putLong(catalogAtKey(kind), at).apply()
    }

    fun updateSource(): String = prefs.getString(KEY_UPDATE, null)?.ifBlank { null } ?: DEFAULT_UPDATE_REPO
    fun setUpdateSource(value: String) = prefs.edit().putString(KEY_UPDATE, value.trim()).apply()

    fun clearCatalogBlobs() {
        try {
            val editor = prefs.edit()
            var changed = false
            for (key in prefs.all.keys) {
                if (key.startsWith("cinemeta_")) {
                    editor.remove(key)
                    changed = true
                }
            }
            if (changed) editor.apply()
        } catch (_: OutOfMemoryError) {
        } catch (_: Throwable) {
        }
    }

    fun weatherJson(): String? = prefs.getString(KEY_WEATHER, null)
    fun weatherAt(): Long = prefs.getLong(KEY_WEATHER_AT, 0L)
    fun setWeather(json: String, at: Long) {
        prefs.edit().putString(KEY_WEATHER, json).putLong(KEY_WEATHER_AT, at).apply()
    }

    private companion object {
        const val KEY_SOUNDS = "sounds"
        const val KEY_THEME = "theme"
        const val KEY_PACK = "pack"
        const val KEY_HOME_BG = "home_background"
        const val KEY_TIMEOUT = "timeout"
        const val KEY_PINS = "pins"
        const val KEY_CINE_UNPINNED = "cine_unpinned"
        const val KEY_TIZEN_UNPINNED = "tizen_unpinned"
        const val KEY_HIDDEN = "hidden"
        const val KEY_WATCH = "watch"
        const val KEY_WEATHER = "weather_json"
        const val KEY_WEATHER_AT = "weather_at"
        const val KEY_PLAYER = "player_pkg"
        const val KEY_LOCAL = "local_plays"
        const val KEY_LISTINGS_ASKED = "listings_asked"
        const val KEY_LISTINGS_DENIED = "listings_denied"
        const val KEY_TRAKT_USER = "trakt_user"
        const val KEY_TRAKT_CLIENT = "trakt_client"
        const val KEY_UPDATE = "update_source"

        fun catalogKey(kind: String) = "cinemeta_$kind"
        fun catalogAtKey(kind: String) = "cinemeta_${kind}_at"
    }
}
