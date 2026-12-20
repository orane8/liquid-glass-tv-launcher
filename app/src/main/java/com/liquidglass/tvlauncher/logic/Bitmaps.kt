package com.liquidglass.tvlauncher.logic

const val POSTER_CARD_W_DP = 132
const val POSTER_CARD_H_DP = 198
const val POSTER_MAX_W = 500
const val POSTER_MAX_H = 750
const val HERO_MAX_W = 1280
const val HERO_MAX_H = 720
const val CW_MAX_W = 780
const val CW_MAX_H = 439
const val LOGO_MAX_W = 800
const val LOGO_MAX_H = 320
const val ROW_CAP = 12
const val BITMAP_CACHE_CAP = 24 * 1024 * 1024

fun inSampleSize(width: Int, height: Int, maxWidth: Int, maxHeight: Int): Int {
    if (width <= 0 || height <= 0) return 1
    val maxW = maxWidth.coerceAtLeast(1)
    val maxH = maxHeight.coerceAtLeast(1)
    var sample = 1
    while ((width / sample > maxW || height / sample > maxH) && sample < 128) {
        sample *= 2
    }
    return sample
}

/** Largest power-of-two sample that still stays at least the target, so the second pass only scales down. */
fun crispSample(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
    if (width <= 0 || height <= 0 || targetWidth <= 0 || targetHeight <= 0) return 1
    var sample = 1
    while (sample < 128 && width / (sample * 2) >= targetWidth && height / (sample * 2) >= targetHeight) {
        sample *= 2
    }
    return sample
}

data class CrispPlan(val sample: Int, val outWidth: Int, val outHeight: Int)

fun crispPlan(srcWidth: Int, srcHeight: Int, targetWidth: Int, targetHeight: Int): CrispPlan {
    val sample = crispSample(srcWidth, srcHeight, targetWidth, targetHeight)
    val decodedW = (srcWidth / sample).coerceAtLeast(1)
    val decodedH = (srcHeight / sample).coerceAtLeast(1)
    if (decodedW <= targetWidth && decodedH <= targetHeight) return CrispPlan(sample, decodedW, decodedH)
    val targetAspect = targetWidth.toFloat() / targetHeight.toFloat()
    val decodedAspect = decodedW.toFloat() / decodedH.toFloat()
    val cropW: Int
    val cropH: Int
    if (decodedAspect > targetAspect) {
        cropH = decodedH
        cropW = (decodedH * targetAspect).toInt().coerceIn(1, decodedW)
    } else {
        cropW = decodedW
        cropH = (decodedW / targetAspect).toInt().coerceIn(1, decodedH)
    }
    val scale = minOf(targetWidth.toFloat() / cropW, targetHeight.toFloat() / cropH).coerceAtMost(1f)
    var outW = kotlin.math.round(cropW * scale).toInt().coerceIn(1, targetWidth)
    var outH = kotlin.math.round(cropH * scale).toInt().coerceIn(1, targetHeight)
    if (kotlin.math.abs(outW - targetWidth) <= 1 && kotlin.math.abs(outH - targetHeight) <= 1) {
        outW = targetWidth
        outH = targetHeight
    }
    return CrispPlan(sample, outW, outH)
}

fun bitmapCacheBytes(): Int {
    val budget = (Runtime.getRuntime().maxMemory() / 8).toInt()
    return minOf(BITMAP_CACHE_CAP, budget).coerceAtLeast(1024 * 1024)
}
