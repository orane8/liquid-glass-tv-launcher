package com.liquidglass.tvlauncher.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.liquidglass.tvlauncher.BuildConfig
import com.liquidglass.tvlauncher.logic.UpdateSource
import com.liquidglass.tvlauncher.logic.classifyUpdateSource
import com.liquidglass.tvlauncher.logic.isNewerVersion
import com.liquidglass.tvlauncher.logic.parseGithubRelease
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class AppUpdater(context: Context) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    fun check(source: String, onStatus: (String) -> Unit, onReady: (File) -> Unit) {
        NetGate.executor.execute {
            try {
                when (val parsed = classifyUpdateSource(source)) {
                    is UpdateSource.Invalid -> postStatus(onStatus, "Enter owner/repo or a direct .apk link")
                    is UpdateSource.Direct -> {
                        val file = download(parsed.url, onStatus)
                        if (file != null) main.post { onReady(file) }
                    }
                    is UpdateSource.Github -> github(parsed, onStatus, onReady)
                }
            } catch (_: OutOfMemoryError) {
                postStatus(onStatus, "Not enough memory to check for updates")
            } catch (_: Throwable) {
                postStatus(onStatus, "Update check failed")
            }
        }
    }

    private fun github(source: UpdateSource.Github, onStatus: (String) -> Unit, onReady: (File) -> Unit) {
        postStatus(onStatus, "Checking GitHub…")
        val api = "https://api.github.com/repos/${source.owner}/${source.repo}/releases/latest"
        val json = fetchText(api)
        if (json.isNullOrBlank()) {
            postStatus(onStatus, "Couldn't reach GitHub")
            return
        }
        val release = parseGithubRelease(json)
        if (release == null) {
            postStatus(onStatus, "No release found")
            return
        }
        if (!isNewerVersion(release.tag, BuildConfig.VERSION_NAME)) {
            postStatus(onStatus, "v${BuildConfig.VERSION_NAME} is the latest")
            return
        }
        val url = release.apkUrl
        if (url.isNullOrBlank()) {
            postStatus(onStatus, "${release.tag} has no APK yet")
            return
        }
        val file = download(url, onStatus) ?: return
        main.post { onReady(file) }
    }

    private fun download(url: String, onStatus: (String) -> Unit): File? {
        postStatus(onStatus, "Downloading… 0%")
        val dir = File(app.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "update.apk")
        val partial = File(dir, "update.apk.part")
        val connection = open(url) ?: run {
            postStatus(onStatus, "Download failed")
            return null
        }
        return try {
            if (connection.responseCode !in 200..299) {
                postStatus(onStatus, "Download failed (${connection.responseCode})")
                return null
            }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var readTotal = 0L
                    var lastPct = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        readTotal += read
                        if (total > 0L) {
                            val pct = ((readTotal * 100) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                postStatus(onStatus, "Downloading… $pct%")
                            }
                        }
                    }
                }
            }
            if (partial.length() < 1024L) {
                partial.delete()
                postStatus(onStatus, "Download was empty")
                return null
            }
            if (target.exists()) target.delete()
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
            postStatus(onStatus, "Download complete")
            target
        } catch (_: OutOfMemoryError) {
            partial.delete()
            postStatus(onStatus, "Not enough memory to download")
            null
        } catch (_: Throwable) {
            partial.delete()
            postStatus(onStatus, "Download failed")
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchText(url: String): String? {
        val connection = open(url) ?: return null
        return try {
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Throwable) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection? = try {
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "LiquidGlassTV/${BuildConfig.VERSION_NAME}")
            setRequestProperty("Accept", "application/vnd.github+json, application/json, */*")
        }
    } catch (_: Throwable) {
        null
    }

    private fun postStatus(onStatus: (String) -> Unit, message: String) {
        main.post { onStatus(message) }
    }
}
