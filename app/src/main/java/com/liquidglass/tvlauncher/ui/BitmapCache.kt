package com.liquidglass.tvlauncher.ui

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import com.liquidglass.tvlauncher.data.NetGate
import com.liquidglass.tvlauncher.logic.bitmapCacheBytes

class BitmapCache {
    private val cache = object : LruCache<String, Bitmap>((bitmapCacheBytes() / 1024).coerceAtLeast(256)) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val main = Handler(Looper.getMainLooper())
    var remote: ((String, String, Int, Int, Bitmap.Config, Boolean) -> Bitmap?)? = null

    fun get(key: String): Bitmap? = try {
        cache.get(key)?.takeUnless { it.isRecycled }
    } catch (_: Throwable) {
        null
    }

    fun put(key: String, bitmap: Bitmap) {
        try {
            cache.put(key, bitmap)
        } catch (_: OutOfMemoryError) {
            evictAll()
        } catch (_: Throwable) {
        }
    }

    fun evictAll() {
        try {
            cache.evictAll()
        } catch (_: Throwable) {
        }
    }

    fun remove(key: String) {
        try {
            cache.remove(key)
        } catch (_: Throwable) {
        }
    }

    fun owns(bitmap: Bitmap): Boolean = try {
        cache.snapshot().values.any { it === bitmap }
    } catch (_: Throwable) {
        false
    }

    fun evictUnless(keep: Set<String>) {
        try {
            val drop = cache.snapshot().keys.filter { key ->
                (key.startsWith("poster:") || key.startsWith("backdrop:")) && key !in keep
            }
            drop.forEach { cache.remove(it) }
        } catch (_: Throwable) {
        }
    }

    fun fetchRemote(
        key: String,
        uri: String,
        width: Int,
        height: Int,
        config: android.graphics.Bitmap.Config = android.graphics.Bitmap.Config.ARGB_8888,
        exact: Boolean = true,
    ): Bitmap? = try {
        remote?.invoke(key, uri, width, height, config, exact)
    } catch (_: OutOfMemoryError) {
        evictAll()
        null
    } catch (_: Throwable) {
        null
    }

    fun load(key: String, target: ImageView, onReady: (() -> Unit)? = null, decode: () -> Bitmap?) {
        val hit = get(key)
        if (hit != null) {
            if (target.tag == key) {
                target.setImageBitmap(hit)
                onReady?.invoke()
            }
            return
        }
        target.setImageDrawable(null)
        NetGate.executor.execute {
            try {
                if (target.tag != key) return@execute
                val bitmap = get(key) ?: try {
                    decode()
                } catch (_: OutOfMemoryError) {
                    evictAll()
                    null
                } catch (_: Throwable) {
                    null
                }
                if (bitmap != null) put(key, bitmap)
                main.post {
                    if (target.tag == key && bitmap != null && !bitmap.isRecycled) {
                        target.setImageBitmap(bitmap)
                        onReady?.invoke()
                    }
                }
            } catch (_: OutOfMemoryError) {
                evictAll()
            } catch (_: Throwable) {
            }
        }
    }
}
