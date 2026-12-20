package com.liquidglass.tvlauncher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.BitmapFactory
import com.liquidglass.tvlauncher.logic.crispPlan
import com.liquidglass.tvlauncher.logic.crispSample
import com.liquidglass.tvlauncher.logic.inSampleSize
import com.liquidglass.tvlauncher.ui.BitmapCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// Long CDN and TV provider URLs can share the entire first 96 characters.
internal fun artworkFileName(key: String): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
    return "reel-" + java.math.BigInteger(1, digest).toString(16).padStart(64, '0')
}

class RemoteImages(context: Context, private val memory: BitmapCache) {
    private val app = context.applicationContext
    private val dir = File(context.cacheDir, "posters").apply { mkdirs() }

    fun fetch(
        key: String,
        uri: String,
        maxWidth: Int,
        maxHeight: Int,
        config: Bitmap.Config = Bitmap.Config.ARGB_8888,
        exact: Boolean = true,
    ): Bitmap? {
        memory.get(key)?.let { return it }
        return try {
            val bitmap = decodeFile(fileFor(key), maxWidth, maxHeight, config, exact)
                ?: download(uri, maxWidth, maxHeight, fileFor(key), config, exact)
            if (bitmap != null) memory.put(key, bitmap)
            bitmap
        } catch (_: OutOfMemoryError) {
            memory.evictAll()
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun download(
        uri: String,
        maxWidth: Int,
        maxHeight: Int,
        file: File,
        config: Bitmap.Config,
        exact: Boolean,
    ): Bitmap? {
        val scheme = uri.substringBefore(':').lowercase()
        if (scheme == "content" || scheme == "file") {
            return try {
                val bytes = app.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { stream ->
                    readCapped(stream)
                } ?: return null
                if (bytes.isEmpty()) return null
                try {
                    file.writeBytes(bytes)
                } catch (_: Throwable) {
                }
                decodeBytes(bytes, maxWidth, maxHeight, config, exact)
            } catch (_: OutOfMemoryError) {
                memory.evictAll()
                null
            } catch (_: Throwable) {
                null
            }
        }
        val connection = (URL(uri).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Lumen/2.1.2")
        }
        return try {
            if (connection.responseCode !in 200..299) return null
            val bytes = connection.inputStream.use { stream -> readCapped(stream) }
            if (bytes.isEmpty()) return null
            try {
                file.writeBytes(bytes)
            } catch (_: Throwable) {
            }
            decodeBytes(bytes, maxWidth, maxHeight, config, exact)
        } catch (_: OutOfMemoryError) {
            memory.evictAll()
            null
        } catch (_: Throwable) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun readCapped(stream: java.io.InputStream): ByteArray {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        var total = 0
        while (total < BYTE_CAP) {
            val read = stream.read(chunk, 0, minOf(chunk.size, BYTE_CAP - total))
            if (read <= 0) break
            buffer.write(chunk, 0, read)
            total += read
        }
        return buffer.toByteArray()
    }

    private fun decodeFile(
        file: File,
        maxWidth: Int,
        maxHeight: Int,
        config: Bitmap.Config,
        exact: Boolean,
    ): Bitmap? {
        if (!file.isFile || file.length() <= 0L || file.length() > BYTE_CAP) return null
        return try {
            decodeBytes(file.readBytes(), maxWidth, maxHeight, config, exact)
        } catch (_: OutOfMemoryError) {
            memory.evictAll()
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun fileFor(key: String): File {
        return File(dir, artworkFileName(key))
    }

    companion object {
        private const val BYTE_CAP = 2_400_000

        fun decodeBytes(
            bytes: ByteArray,
            maxWidth: Int,
            maxHeight: Int,
            config: Bitmap.Config = Bitmap.Config.RGB_565,
            exact: Boolean = false,
        ): Bitmap? {
            if (bytes.isEmpty()) return null
            return try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val sample = if (exact) {
                    crispSample(bounds.outWidth, bounds.outHeight, maxWidth, maxHeight)
                } else {
                    inSampleSize(bounds.outWidth, bounds.outHeight, maxWidth, maxHeight)
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = config
                    inScaled = false
                }
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
                if (!exact) raw else scaleCrisp(raw, maxWidth, maxHeight)
            } catch (_: OutOfMemoryError) {
                null
            } catch (_: Throwable) {
                null
            }
        }

        fun scaleCrisp(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
            val plan = crispPlan(source.width, source.height, targetWidth, targetHeight)
            if (plan.outWidth == source.width && plan.outHeight == source.height) return source
            if (source.width <= targetWidth && source.height <= targetHeight) return source
            val targetAspect = targetWidth.toFloat() / targetHeight.toFloat()
            val aspect = source.width.toFloat() / source.height.toFloat()
            val cropW: Int
            val cropH: Int
            if (aspect > targetAspect) {
                cropH = source.height
                cropW = (source.height * targetAspect).toInt().coerceIn(1, source.width)
            } else {
                cropW = source.width
                cropH = (source.width / targetAspect).toInt().coerceIn(1, source.height)
            }
            val x = ((source.width - cropW) / 2).coerceAtLeast(0)
            val y = ((source.height - cropH) / 2).coerceAtLeast(0)
            val config = source.config ?: Bitmap.Config.ARGB_8888
            val out = Bitmap.createBitmap(plan.outWidth, plan.outHeight, config)
            val canvas = Canvas(out)
            canvas.drawBitmap(
                source,
                Rect(x, y, x + cropW, y + cropH),
                Rect(0, 0, plan.outWidth, plan.outHeight),
                Paint(Paint.FILTER_BITMAP_FLAG),
            )
            return out
        }
    }
}
