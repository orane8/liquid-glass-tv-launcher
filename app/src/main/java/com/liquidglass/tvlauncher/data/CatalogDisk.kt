package com.liquidglass.tvlauncher.data

import android.content.Context
import java.io.File

class CatalogDisk(context: Context) {
    private val dir = File(context.cacheDir, "catalog").apply { mkdirs() }

    fun read(kind: String): String? = try {
        val file = File(dir, safe(kind))
        if (!file.isFile || file.length() <= 0L) null else file.readText()
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Throwable) {
        null
    }

    fun write(kind: String, json: String) {
        try {
            File(dir, safe(kind)).writeText(json)
        } catch (_: OutOfMemoryError) {
        } catch (_: Throwable) {
        }
    }

    private fun safe(kind: String): String = kind.replace(Regex("[^A-Za-z0-9._-]"), "_").take(64) + ".json"
}
