package com.liquidglass.tvlauncher.ui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.widget.Toast
import com.liquidglass.tvlauncher.data.*

internal class ReelPanel(private val v: ReelView) {
    private val audio = v.context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val stream = AudioManager.STREAM_MUSIC
    var volume: Float? = null
    var media: NowPlaying? = null
    var blocked = false
    private var epoch = 0
    private val poll = object : Runnable {
        override fun run() {
            if(v.page!=ReelPage.Control || !v.isAttachedToWindow) return
            val ticket = epoch
            NetGate.executor.execute {
                val session = runCatching { readNowPlaying(v.context) }
                v.post {
                    if(ticket==epoch && v.page==ReelPage.Control && v.isAttachedToWindow) {
                        media = session.getOrNull()
                        blocked = session.exceptionOrNull() is SecurityException
                        readVolume()
                        v.invalidate()
                        v.postDelayed(this,3000L)
                    }
                }
            }
        }
    }
    fun stop() {
        epoch++
        v.removeCallbacks(poll)
        media = null
    }
    fun start() {
        stop()
        v.model.refreshAudio()
        readVolume()
        poll.run()
    }
    private fun readVolume() {
        volume = runCatching {
            if(audio.isVolumeFixed) null else audio.getStreamVolume(stream).toFloat() /
                audio.getStreamMaxVolume(stream).coerceAtLeast(1)
        }.getOrNull()
    }
    fun adjust(direction: Int) {
        if(volume==null || direction==0) return
        runCatching { audio.adjustStreamVolume(stream,direction,0) }
            .onSuccess { readVolume() }.onFailure { volume=null }
    }
    fun bluetooth() {
        val permission=android.Manifest.permission.BLUETOOTH_CONNECT
        if(android.os.Build.VERSION.SDK_INT>=31 &&
            v.host.checkSelfPermission(permission)!=android.content.pm.PackageManager.PERMISSION_GRANTED) {
            if(!v.prefs.getBoolean("bluetoothAsked",false) || v.host.shouldShowRequestPermissionRationale(permission)) {
                v.prefs.edit().putBoolean("bluetoothAsked",true).apply()
                v.host.requestPermissions(arrayOf(permission),21)
            } else {
                val settings=Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package",v.context.packageName,null))
                runCatching { v.host.startActivity(settings) }.onFailure { Intents.openBluetooth(v.host) }
            }
        } else if(!Intents.openBluetooth(v.host)) {
            Toast.makeText(v.context,"Bluetooth settings unavailable",Toast.LENGTH_SHORT).show()
        }
    }
    fun mediaSettings() {
        runCatching { v.context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            .onFailure { Toast.makeText(v.context,"Media access settings unavailable",Toast.LENGTH_SHORT).show() }
    }
}
