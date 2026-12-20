package com.liquidglass.tvlauncher.data

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread
import com.liquidglass.tvlauncher.R
import com.liquidglass.tvlauncher.logic.Sounds

class UiSounds(context: Context) {
    private val app = context.applicationContext
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val ids = HashMap<String, Int>()
    private val thread = HandlerThread("lg-sounds").apply { start() }
    private val audio = Handler(thread.looper)

    @Volatile
    var enabled: Boolean = true

    fun load() {
        ids["reel_tick"] = pool.load(app, R.raw.reel_tick, 1)
        ids["reel_back"] = pool.load(app,R.raw.reel_back,1)
        ids["reel_sweep"] = pool.load(app,R.raw.reel_sweep,1)
        ids["reel_select"] = pool.load(app,R.raw.reel_select,1)
        ids["reel_glide"] = pool.load(app, R.raw.reel_glide, 1)
        ids["reel_open"] = pool.load(app, R.raw.reel_open, 1)
        ids["reel_play"] = pool.load(app, R.raw.reel_play, 1)
        Sounds.all.forEach { name ->
            val res = resId(name)
            if (res != 0) ids[name] = pool.load(app, res, 1)
        }
    }

    fun play(name: String) {
        if (!enabled) return
        if (name == Sounds.IDLE_ENTER || name == Sounds.IDLE_WAKE) return
        val id = ids[name] ?: return
        if (id == 0) return
        audio.post {
            if (!enabled) return@post
            pool.play(id, 0.72f, 0.72f, 1, 0, 1f)
        }
    }

    fun stopAmbient() = Unit

    fun release() {
        audio.post {
            pool.release()
            thread.quitSafely()
        }
    }

    private fun resId(name: String): Int = when (name) {
        Sounds.NAV_TICK -> R.raw.nav_tick
        Sounds.NAV_ROW -> R.raw.nav_row
        Sounds.SELECT -> R.raw.select_launch
        Sounds.IDLE_ENTER -> R.raw.idle_enter
        Sounds.IDLE_WAKE -> R.raw.idle_wake
        Sounds.KEY_TAP -> R.raw.key_tap
        Sounds.DRAWER_OPEN -> R.raw.drawer_open
        Sounds.DRAWER_CLOSE -> R.raw.drawer_close
        Sounds.TOGGLE -> R.raw.toggle
        else -> 0
    }
}
