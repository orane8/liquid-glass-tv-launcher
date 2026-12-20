package com.liquidglass.tvlauncher.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.TextView
import com.liquidglass.tvlauncher.logic.GlassTheme
import com.liquidglass.tvlauncher.logic.Sounds

const val WINDOW: Int = 0xFF05070B.toInt()
const val SCRIM: Int = 0xD906080E.toInt()
const val DRAWER: Int = 0xF5111520.toInt()
const val HAIRLINE: Int = 0x33FFFFFF

var navSound: ((String) -> Unit)? = null
var soundsArmed: Boolean = false

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt().coerceAtLeast(1)

fun Context.dpf(value: Float): Float = value * resources.displayMetrics.density

fun glassDrawable(fill: Int, stroke: Int, radiusPx: Float, strokePx: Int = 1): GradientDrawable {
    return GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusPx
        setColor(fill)
        setStroke(strokePx.coerceAtLeast(1), stroke)
    }
}

fun themeFill(theme: GlassTheme): Int = when (theme) {
    GlassTheme.Clear -> 0x18FFFFFF
    GlassTheme.Obsidian -> 0xE6101422.toInt()
    GlassTheme.Warm -> 0x40FFBE82
    GlassTheme.Aurora -> 0x4038D6C8
}

fun themeStroke(theme: GlassTheme): Int = when (theme) {
    GlassTheme.Clear -> 0x47FFFFFF
    GlassTheme.Obsidian -> 0x739AADD8
    GlassTheme.Warm -> 0x6BFFD7B0
    GlassTheme.Aurora -> 0x736EE7D8
}

fun TextView.styleBody(sizeSp: Float, color: Int = Color.WHITE, bold: Boolean = false) {
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
    setTextColor(color)
    if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
}

fun View.tvFocus(
    radiusDp: Float = 14f,
    stroke: Int = Color.WHITE,
    onFocused: (() -> Unit)? = null,
    strokeDp: Float = 2f,
    scale: Float = 1.05f,
) {
    val strokePx = (strokeDp * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
    val ring = glassDrawable(Color.TRANSPARENT, stroke, context.dpf(radiusDp), strokePx)
    setOnFocusChangeListener { view, focused ->
        view.animate().cancel()
        val next = if (focused) scale else 1f
        view.animate().scaleX(next).scaleY(next).setDuration(80).start()
        view.foreground = if (focused) ring else null
        if (focused) {
            onFocused?.invoke()
            if (soundsArmed) navSound?.invoke(Sounds.NAV_TICK)
        }
    }
}

fun TextView.asPill(
    fill: Int,
    textColor: Int = Color.WHITE,
    radiusDp: Float = 18f,
    onFocused: (() -> Unit)? = null,
) {
    isFocusable = true
    isClickable = true
    isFocusableInTouchMode = true
    gravity = Gravity.CENTER
    styleBody(14f, textColor, bold = true)
    background = glassDrawable(fill, HAIRLINE, context.dpf(radiusDp))
    val h = context.dp(14)
    val v = context.dp(8)
    setPadding(h, v, h, v)
    tvFocus(radiusDp, if (textColor == Color.WHITE) Color.WHITE else 0xFF9AD7FF.toInt(), onFocused)
}
