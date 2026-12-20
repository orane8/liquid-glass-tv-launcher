package com.liquidglass.tvlauncher

import android.app.Activity
import android.content.ComponentCallbacks2
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.app.ActivityCompat
import com.liquidglass.tvlauncher.logic.Pins
import com.liquidglass.tvlauncher.logic.READ_TV_LISTINGS
import com.liquidglass.tvlauncher.logic.syncDialogMessage
import com.liquidglass.tvlauncher.session.Controller
import com.liquidglass.tvlauncher.ui.ShellView
import com.liquidglass.tvlauncher.ui.LauncherShell
import com.liquidglass.tvlauncher.ui.ReelView
import com.liquidglass.tvlauncher.ui.soundsArmed

class MainActivity : Activity() {
    private lateinit var controller: Controller
    private lateinit var shell: LauncherShell
    private var lastBack = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = Controller(applicationContext)
        shell = if (getSharedPreferences("liquid_glass", MODE_PRIVATE).getBoolean("classic", false)) {
            ShellView(this, controller)
        } else ReelView(this, controller)
        setContentView(shell)
        val splash = android.widget.ImageView(this).apply {
            setImageResource(com.liquidglass.tvlauncher.R.drawable.lumen_splash)
            scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xFF07080C.toInt())
            isFocusable = false
            isClickable = false
        }
        shell.addView(splash, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
        ))
        splash.postDelayed({
            splash.animate().alpha(0f).setDuration(280).withEndAction {
                shell.removeView(splash)
            }.start()
        }, 900)
        controller.start()
        shell.poke()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) shell.focusNav()
    }

    override fun onResume() {
        super.onResume()
        controller.refreshApps()
        ensureListings(fromUser = false)
        shell.poke()
    }

    fun ensureListings(fromUser: Boolean) {
        if (controller.listingsGranted()) {
            controller.refreshWatch()
            return
        }
        val asked = controller.prefs.listingsAsked()
        val permanent = controller.prefs.listingsDenied() &&
            !ActivityCompat.shouldShowRequestPermissionRationale(this, READ_TV_LISTINGS)
        if (fromUser && permanent) {
            val message = listingsMessage()
            controller.syncMessage = message
            controller.onSyncUi?.invoke(message, true)
            return
        }
        if (!fromUser && asked) {
            controller.refreshWatch(showSettings = permanent)
            return
        }
        controller.prefs.setListingsAsked()
        ActivityCompat.requestPermissions(this, arrayOf(READ_TV_LISTINGS), REQ_READ_TV_LISTINGS)
    }

    fun openAppPermissions() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_READ_TV_LISTINGS) return
        val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        controller.prefs.setListingsDenied(!granted)
        if (granted) {
            controller.refreshWatch()
            return
        }
        val permanent = !ActivityCompat.shouldShowRequestPermissionRationale(this, READ_TV_LISTINGS)
        controller.refreshWatch(showSettings = permanent)
    }

    private fun listingsMessage(): String = syncDialogMessage(
        granted = false,
        count = 0,
        playerLabel = controller.playerLabel(),
        fromCineLive = Pins.isCineLive(controller.playerPackage(), controller.playerLabel()),
    )

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && ::controller.isInitialized) {
            controller.trimMemory()
            if (::shell.isInitialized) shell.onMemoryTrim()
        }
    }

    override fun onDestroy() {
        soundsArmed = false
        controller.stop()
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (shell.idle) {
                shell.wake()
                return true
            }
            shell.poke()
        }
        if (shell.handleKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Legacy back is required because enableOnBackInvokedCallback is false.")
    override fun onBackPressed() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastBack < 160) return
        lastBack = now
        if (shell.idle) {
            shell.wake()
            return
        }
        if (shell.consumeBack()) return
        val focused = currentFocus
        if (focused != null && !shell.isNav(focused)) {
            shell.focusNav()
            return
        }
        if (intent?.hasCategory(Intent.CATEGORY_HOME) == true) {
            shell.focusNav()
            return
        }
        finish()
    }

    private companion object {
        const val REQ_READ_TV_LISTINGS = 44
    }
}
