package com.liquidglass.tvlauncher.ui

import android.app.Activity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout

abstract class LauncherShell(activity: Activity) : FrameLayout(activity) {
    abstract val idle: Boolean
    abstract fun wake()
    abstract fun poke()
    abstract fun handleKey(event: KeyEvent): Boolean
    abstract fun consumeBack(): Boolean
    abstract fun isNav(view: View): Boolean
    abstract fun focusNav()
    abstract fun onMemoryTrim()
}
