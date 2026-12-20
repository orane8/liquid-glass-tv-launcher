package com.liquidglass.tvlauncher.data

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.liquidglass.tvlauncher.logic.CineLiveLaunch
import com.liquidglass.tvlauncher.logic.CineLiveLinks
import com.liquidglass.tvlauncher.logic.Packages
import com.liquidglass.tvlauncher.logic.WeatherJson
import java.net.HttpURLConnection
import java.net.URL

data class AudioStatus(
    val adapterOn: Boolean = false,
    val connectedName: String? = null,
    val permissionNeeded: Boolean = false,
)

data class NowPlaying(val title: String, val subtitle: String)

class WeatherClient {
    fun fetch(): String {
        val connection = (URL(WeatherJson.URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "LiquidGlassTV/0.1")
        }
        try {
            if (connection.responseCode !in 200..299) error("http ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

class AudioMonitor(
    context: Context,
    private val onUpdate: (AudioStatus) -> Unit,
) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var proxy: BluetoothProfile? = null
    private var started = false
    private val listener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, bluetoothProfile: BluetoothProfile) {
            proxy = bluetoothProfile
            publish()
        }

        override fun onServiceDisconnected(profile: Int) {
            proxy = null
            publish()
        }
    }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            publish()
        }
    }

    fun start() {
        if (started) return
        started = true
        val filter = IntentFilter(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED).apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                app.registerReceiver(receiver, filter)
            }
        } catch (_: Exception) {
        }
        connect()
        publish()
    }

    fun refresh() {
        connect()
        publish()
    }

    fun stop() {
        try {
            app.unregisterReceiver(receiver)
        } catch (_: Exception) {
        }
        try {
            proxy?.let { BluetoothAdapter.getDefaultAdapter()?.closeProfileProxy(BluetoothProfile.A2DP, it) }
        } catch (_: Exception) {
        }
        proxy = null
        started = false
    }

    private fun connect() {
        if (!canReadBluetooth()) return
        try {
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return
            if (proxy == null) adapter.getProfileProxy(app, listener, BluetoothProfile.A2DP)
        } catch (_: Exception) {
        }
    }

    private fun publish() {
        val status = try {
            read()
        } catch (_: SecurityException) {
            AudioStatus(permissionNeeded = true)
        } catch (_: Exception) {
            AudioStatus()
        }
        main.post { onUpdate(status) }
    }

    private fun read(): AudioStatus {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        val enabled = try {
            adapter?.isEnabled == true
        } catch (_: SecurityException) {
            false
        }
        if (!canReadBluetooth()) return AudioStatus(adapterOn = enabled, permissionNeeded = true)
        val name = proxy?.connectedDevices?.firstOrNull()?.name?.takeIf { it.isNotBlank() }
        return AudioStatus(adapterOn = enabled, connectedName = name, permissionNeeded = false)
    }

    private fun canReadBluetooth(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return ContextCompat.checkSelfPermission(app, android.Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    }
}

fun readNowPlaying(context: Context): NowPlaying? {
    val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    val sessions = manager.getActiveSessions(android.content.ComponentName(context, ReelMediaAccess::class.java))
    val controller = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        ?: sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        ?: return null
    val description = controller.metadata?.description ?: return null
    val title = description.title?.toString()?.takeIf { it.isNotBlank() } ?: return null
    val artist = description.subtitle?.toString()?.takeIf { it.isNotBlank() }
    val appLabel = try {
        val pkg = controller.packageName
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) {
        null
    }
    val subtitle = listOfNotNull(artist, appLabel).distinct().joinToString(" · ")
    return NowPlaying(title, subtitle.ifBlank { "Now playing" })
}

object Intents {
    fun launchCineLive(context: Context): Boolean {
        val explicit = Intent(Intent.ACTION_MAIN).apply {
            setClassName(Packages.CINE_LIVE, Packages.CINE_LIVE_ACTIVITY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (start(context, explicit)) return true
        val launch = context.packageManager.getLaunchIntentForPackage(Packages.CINE_LIVE) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, launch)
    }

    fun launchUri(context: Context, uri: String): Boolean = launchWatchIntent(context, uri)

    /** Opens a Watch Next / Preview `intent_uri`, aimed at CineLive when it names no app. */
    fun launchWatchIntent(context: Context, intentUri: String): Boolean {
        val intent = watchIntent(intentUri) ?: return false
        return start(context, intent)
    }

    /**
     * CineLive's own Watch Next shape: explicit MainActivity extras, plus
     * `nuvio://detail/{type}/{id}` where segment 0 is the type.
     */
    fun cineLiveIntent(
        plan: CineLiveLaunch.Direct,
        title: String?,
        poster: String?,
        backdrop: String?,
    ): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setClassName(Packages.CINE_LIVE, Packages.CINE_LIVE_MAIN)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("contentId", plan.itemId)
            putExtra("contentType", plan.contentType)
            if (!title.isNullOrBlank()) putExtra("name", title)
            if (!poster.isNullOrBlank()) putExtra("poster", poster)
            if (!backdrop.isNullOrBlank()) putExtra("backdrop", backdrop)
            plan.season?.let { putExtra("season", it) }
            plan.episode?.let { putExtra("episode", it) }
            if (plan.stream) putExtra("launchMode", "stream")
            data = Uri.parse(plan.nuvio)
        }
    }

    fun openDirect(
        context: Context,
        plan: CineLiveLaunch.Direct,
        title: String?,
        poster: String?,
        backdrop: String?,
        playerPackage: String,
    ): Boolean {
        if (start(context, cineLiveIntent(plan, title, poster, backdrop))) return true
        if (start(context, viewIntent(plan.nuvio, Packages.CINE_LIVE))) return true
        if (start(context, viewIntent(plan.stremio, null))) return true
        return launchApp(context, playerPackage.ifBlank { Packages.CINE_LIVE }, null)
    }

    fun openDetail(context: Context, packageName: String, type: String, imdbId: String): Boolean {
        val plan = CineLiveLinks.plan(null, imdbId, type, stream = true) as? CineLiveLaunch.Direct ?: return false
        return openDirect(context, plan, null, null, null, packageName)
    }

    private fun watchIntent(intentUri: String): Intent? = try {
        val intent = if (intentUri.startsWith("intent:")) {
            Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME).apply { selector = null }
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(intentUri))
        }
        val data = intent.dataString?.lowercase().orEmpty()
        if (data.startsWith("file:") || data.startsWith("javascript:")) null
        else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.component == null && intent.`package`.isNullOrBlank()) {
                intent.setPackage(Packages.CINE_LIVE)
                if (intent.action.isNullOrBlank()) intent.action = Intent.ACTION_VIEW
                intent.addCategory(Intent.CATEGORY_DEFAULT)
                intent.addCategory(Intent.CATEGORY_BROWSABLE)
            }
            if (intent.component == null && intent.`package`.isNullOrBlank() && intent.action.isNullOrBlank() && intent.data == null) {
                null
            } else {
                intent
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun viewIntent(uri: String, packageName: String?): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
            if (!packageName.isNullOrBlank()) setPackage(packageName)
            addCategory(Intent.CATEGORY_DEFAULT)
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchApp(context: Context, packageName: String, activityName: String?): Boolean {
        if (!activityName.isNullOrBlank()) {
            val explicit = Intent(Intent.ACTION_MAIN).apply {
                setClassName(packageName, activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (start(context, explicit)) return true
        }
        val launch = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, launch)
    }

    fun openSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_SETTINGS),
            Intent().setClassName("com.android.tv.settings", "com.android.tv.settings.MainSettings"),
        )
        return candidates.any { start(context, it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun openBluetooth(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
            Intent("android.settings.BLUETOOTH_SETTINGS"),
        )
        return candidates.any { start(context, it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

fun safeUri(value: String): Uri? = try {
    Uri.parse(value)
} catch (_: Exception) {
    null
}

// Android uses the enabled component to authorize media sessions. No notification callbacks.
class ReelMediaAccess : android.service.notification.NotificationListenerService()
