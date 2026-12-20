package com.liquidglass.tvlauncher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.liquidglass.tvlauncher.R
import com.liquidglass.tvlauncher.data.RemoteImages
import com.liquidglass.tvlauncher.logic.crispSample
import com.liquidglass.tvlauncher.logic.inSampleSize

object Posters {
    fun resFor(artName: String): Int = when (artName) {
        "Rain" -> R.drawable.hero
        "Space", "Ocean" -> R.drawable.thumb_scifi
        "City", "Ember" -> R.drawable.thumb_drama
        "Nature" -> R.drawable.thumb_nature
        "Corridor" -> R.drawable.thumb_thriller
        "Peaks" -> R.drawable.thumb_animated
        else -> R.drawable.hero
    }

    fun every(): IntArray = intArrayOf(
        R.drawable.hero,
        R.drawable.contact,
        R.drawable.thumb_scifi,
        R.drawable.thumb_drama,
        R.drawable.thumb_animated,
        R.drawable.thumb_nature,
        R.drawable.thumb_thriller,
    )

    fun decode(
        context: Context,
        resId: Int,
        reqW: Int,
        reqH: Int,
        config: Bitmap.Config = Bitmap.Config.RGB_565,
        exact: Boolean = false,
    ): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        val sample = if (exact) crispSample(bounds.outWidth, bounds.outHeight, reqW, reqH)
        else inSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = config
            inScaled = !exact
        }
        val raw = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
        if (!exact) raw else RemoteImages.scaleCrisp(raw, reqW, reqH)
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Throwable) {
        null
    }
}
