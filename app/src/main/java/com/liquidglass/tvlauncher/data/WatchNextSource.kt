package com.liquidglass.tvlauncher.data

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.BaseColumns
import android.util.Log
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.TvContractCompat.BaseTvColumns
import androidx.tvprovider.media.tv.TvContractCompat.Channels
import androidx.tvprovider.media.tv.TvContractCompat.PreviewProgramColumns
import androidx.tvprovider.media.tv.TvContractCompat.PreviewPrograms
import androidx.tvprovider.media.tv.TvContractCompat.WatchNextPrograms
import com.liquidglass.tvlauncher.logic.CwItem
import com.liquidglass.tvlauncher.logic.Pins
import com.liquidglass.tvlauncher.logic.SyncReport
import com.liquidglass.tvlauncher.logic.ambientForTitle
import com.liquidglass.tvlauncher.logic.artForTitle
import com.liquidglass.tvlauncher.logic.CONTINUE_LIMIT
import com.liquidglass.tvlauncher.logic.channelBelongs
import com.liquidglass.tvlauncher.logic.chooseWatchRows
import com.liquidglass.tvlauncher.logic.episodeSubtitle
import com.liquidglass.tvlauncher.logic.mergeRealContinue
import com.liquidglass.tvlauncher.logic.CW_MAX_H
import com.liquidglass.tvlauncher.logic.CW_MAX_W
import com.liquidglass.tvlauncher.logic.ROW_CAP
import com.liquidglass.tvlauncher.logic.inSampleSize
import com.liquidglass.tvlauncher.logic.programBucket
import com.liquidglass.tvlauncher.logic.progressFraction
import com.liquidglass.tvlauncher.logic.remainingLabel
import com.liquidglass.tvlauncher.logic.remainingPlaybackMs
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

data class ProgramLoad(
    val items: List<CwItem>,
    val movies: List<CwItem>,
    val shows: List<CwItem>,
    val report: SyncReport,
)

class WatchNextSource(context: Context) {
    private val app = context.applicationContext
    private val posters = HashMap<String, String>()

    fun load(selectedPackage: String): ProgramLoad {
        posters.clear()
        var denied = 0
        val channelLoad = readChannels()
        if (channelLoad.denied) denied++
        val watch = when (val read = readPrograms(WATCH_SOURCE, channelLoad.channels)) {
            Read.Denied -> {
                denied++
                emptyList()
            }
            Read.Empty -> emptyList()
            is Read.Rows -> read.items
        }
        val preview = when (val read = readPrograms(PREVIEW_SOURCE, channelLoad.channels)) {
            Read.Denied -> {
                denied++
                emptyList()
            }
            Read.Empty -> emptyList()
            is Read.Rows -> read.items.filter { item ->
                val channel = channelLoad.channels[item.channelId]
                channelBelongs(channel?.packageName ?: item.providerPackage, channel?.name, selectedPackage) ||
                    matchesSelected(item, selectedPackage)
            }
        }
        val continueRows = ArrayList<CwItem>()
        val movieRows = ArrayList<CwItem>()
        val showRows = ArrayList<CwItem>()
        for (item in preview) {
            val channel = channelLoad.channels[item.channelId]
            when (programBucket(item.programType, channel?.name, item.progress, item.engagement)) {
                "movie" -> movieRows += item
                "show" -> showRows += item
                else -> continueRows += item
            }
        }
        val ranked = mergeRealContinue(emptyList(), chooseWatchRows(watch, selectedPackage) + continueRows, CONTINUE_LIMIT)
        val movies = movieRows.distinctBy { it.title.lowercase() }.take(ROW_CAP)
        val shows = showRows.distinctBy { it.title.lowercase() }.take(ROW_CAP)
        posters.keys.retainAll((ranked + movies + shows).map { it.id }.toSet())
        val cine = ranked.count { Pins.isCineLive(it.providerPackage, it.source) || matchesSelected(it, selectedPackage) }
        return ProgramLoad(
            items = ranked,
            movies = movies,
            shows = shows,
            report = SyncReport(restricted = ranked.isEmpty() && denied > 0, cineCount = cine, total = ranked.size),
        )
    }

    private fun matchesSelected(item: CwItem, selectedPackage: String): Boolean {
        if (selectedPackage.isBlank()) return true
        if (item.providerPackage == selectedPackage) return true
        return Pins.isCineLive(selectedPackage, "") && Pins.isCineLive(item.providerPackage, item.source)
    }

    fun delete(item: CwItem) {
        val id = item.watchNextId ?: return
        val base = if (item.programTable == TABLE_PREVIEW) {
            PreviewPrograms.CONTENT_URI
        } else {
            WatchNextPrograms.CONTENT_URI
        }
        try {
            app.contentResolver.delete(ContentUris.withAppendedId(base, id), null, null)
        } catch (error: Exception) {
            Log.w(TAG, "Could not remove program $id", error)
        }
    }

    fun consumePoster(id: String): Bitmap? {
        val uri = posters.remove(id) ?: return null
        return decode(uri)
    }

    private fun readChannels(): ChannelLoad {
        return try {
            val cursor = app.contentResolver.query(
                Channels.CONTENT_URI,
                arrayOf(BaseColumns._ID, BaseTvColumns.COLUMN_PACKAGE_NAME, Channels.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            ) ?: return ChannelLoad(emptyMap(), denied = false)
            cursor.use { rows ->
                val idCol = rows.getColumnIndex(BaseColumns._ID)
                val pkgCol = rows.getColumnIndex(BaseTvColumns.COLUMN_PACKAGE_NAME)
                val nameCol = rows.getColumnIndex(Channels.COLUMN_DISPLAY_NAME)
                val out = HashMap<Long, ChannelRef>()
                while (rows.moveToNext()) {
                    val id = if (idCol >= 0) rows.getLong(idCol) else continue
                    out[id] = ChannelRef(
                        packageName = if (pkgCol >= 0) rows.getString(pkgCol) else null,
                        name = if (nameCol >= 0) rows.getString(nameCol) else null,
                    )
                }
                ChannelLoad(out, denied = false)
            }
        } catch (error: SecurityException) {
            Log.w(TAG, "Channel query restricted", error)
            ChannelLoad(emptyMap(), denied = true)
        } catch (_: OutOfMemoryError) {
            ChannelLoad(emptyMap(), denied = false)
        } catch (error: Throwable) {
            Log.w(TAG, "Channel query failed", error)
            ChannelLoad(emptyMap(), denied = false)
        }
    }

    private fun readPrograms(source: ProgramSource, channels: Map<Long, ChannelRef>): Read {
        val projections = if (source.table == TABLE_PREVIEW) {
            listOf(PREVIEW_FULL, PREVIEW, WATCH, CORE)
        } else {
            listOf(WATCH_FULL, WATCH, CORE)
        }
        for (projection in projections) {
            val sorted = readOnce(source, projection, channels, source.sort)
            if (sorted is Read.Rows || sorted is Read.Denied) return sorted
            if (source.sort != null) {
                val unsorted = readOnce(source, projection, channels, null)
                if (unsorted is Read.Rows || unsorted is Read.Denied) return unsorted
            }
        }
        return Read.Empty
    }

    private fun readOnce(
        source: ProgramSource,
        projection: Array<String>,
        channels: Map<Long, ChannelRef>,
        sort: String?,
    ): Read {
        val cursor = try {
            app.contentResolver.query(source.uri, projection, null, null, sort)
        } catch (error: SecurityException) {
            Log.w(TAG, "${source.table} restricted", error)
            return Read.Denied
        } catch (_: OutOfMemoryError) {
            return Read.Empty
        } catch (error: Throwable) {
            Log.w(TAG, "${source.table} query failed", error)
            return Read.Empty
        } ?: return Read.Empty
        return cursor.use { rows ->
            val items = ArrayList<CwItem>(12)
            while (rows.moveToNext() && items.size < 80) {
                val item = rowToItem(rows, source.table, channels) ?: continue
                items += item
            }
            if (items.isEmpty()) Read.Empty else Read.Rows(items)
        }
    }

    private fun rowToItem(rows: Cursor, table: String, channels: Map<Long, ChannelRef>): CwItem? {
        val title = rows.string("title").trim()
        if (title.isEmpty()) return null
        val id = rows.long("_id")
        val intentUri = rows.string("intent_uri").ifBlank { null }
        val channel = channels[rows.long("channel_id")]
        val provider = rows.string("package_name").ifBlank { null }
            ?: packageFrom(intentUri)
            ?: channel?.packageName
        val duration = rows.long("duration_millis")
        val position = rows.long("last_playback_position_millis")
        val progress = progressFraction(duration, position)
        val remaining = remainingLabel(duration, position)
        val source = sourceLabel(provider, channel?.name, intentUri)
        val itemId = "$table:$id"
        val poster = rows.string("poster_art_uri").ifBlank { rows.string("thumbnail_uri") }
        if (poster.isNotBlank()) posters[itemId] = poster
        val episodeTitle = rows.string("episode_title")
        val episodeLine = episodeSubtitle(
            rows.string("season_display_number").ifBlank { null },
            rows.string("episode_display_number").ifBlank { null },
            remaining,
        )
        val subtitle = listOf(episodeTitle, episodeLine).filter { it.isNotBlank() }.distinct().joinToString(" · ").ifBlank { source }
        return CwItem(
            id = itemId,
            title = title,
            synopsis = rows.string("short_description").ifBlank { "Continue in $source." },
            genreLine = source,
            subtitle = subtitle,
            progress = progress,
            source = source,
            art = artForTitle(title),
            ambient = ambientForTitle(title),
            intentUri = intentUri,
            watchNextId = id.takeIf { it >= 0 },
            remainingMs = remainingPlaybackMs(duration, position),
            percentLabel = if (duration > 0L) "${(progress * 100).roundToInt()}% watched" else "",
            providerPackage = provider,
            programTable = table,
            engagement = rows.long("last_engagement_time_utc_millis").coerceAtLeast(0L),
            channelId = rows.long("channel_id"),
            programType = rows.int("type"),
            posterUri = poster.ifBlank { null },
            backgroundUri = rows.string("poster_art_uri").ifBlank { poster.ifBlank { null } },
        )
    }

    private fun sourceLabel(provider: String?, channelName: String?, intentUri: String?): String {
        if (Pins.isCineLive(provider, channelName.orEmpty())) return "CineLive"
        if (!channelName.isNullOrBlank()) return channelName
        if (!provider.isNullOrBlank()) {
            return try {
                app.packageManager.getApplicationLabel(app.packageManager.getApplicationInfo(provider, 0)).toString()
            } catch (_: Exception) {
                provider.substringAfterLast('.')
            }
        }
        return packageFrom(intentUri)?.let { sourceLabel(it, null, null) } ?: "Watch Next"
    }

    private fun packageFrom(intentUri: String?): String? {
        if (intentUri.isNullOrBlank()) return null
        return try {
            val intent = Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME)
            intent.`package` ?: intent.component?.packageName
        } catch (_: Exception) {
            null
        }
    }

    private fun decode(uriString: String): Bitmap? = try {
        val uri = Uri.parse(uriString)
        openPoster(uri)?.use { stream ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            var total = 0
            while (total < 1_500_000) {
                val read = stream.read(chunk, 0, minOf(chunk.size, 1_500_000 - total))
                if (read <= 0) break
                buffer.write(chunk, 0, read)
                total += read
            }
            val bytes = buffer.toByteArray()
            if (bytes.isEmpty()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = inSampleSize(bounds.outWidth, bounds.outHeight, CW_MAX_W, CW_MAX_H)
                inScaled = false
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }
    } catch (_: OutOfMemoryError) {
        null
    } catch (error: Throwable) {
        Log.w(TAG, "Poster decode failed", error)
        null
    }

    private fun openPoster(uri: Uri): java.io.InputStream? {
        val scheme = uri.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            val connection = (URL(uri.toString()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Lumen/2.1.2")
            }
            return if (connection.responseCode in 200..299) connection.inputStream else {
                connection.disconnect()
                null
            }
        }
        return app.contentResolver.openInputStream(uri)
    }

    private fun Cursor.string(column: String): String {
        val index = getColumnIndex(column)
        return if (index >= 0) getString(index).orEmpty() else ""
    }

    private fun Cursor.int(column: String): Int {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getInt(index) else -1
    }

    private fun Cursor.long(column: String): Long {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getLong(index) else -1L
    }

    private data class ChannelRef(val packageName: String?, val name: String?)
    private data class ChannelLoad(val channels: Map<Long, ChannelRef>, val denied: Boolean)
    private data class ProgramSource(val table: String, val uri: Uri, val sort: String?)
    private sealed interface Read {
        data class Rows(val items: List<CwItem>) : Read
        data object Empty : Read
        data object Denied : Read
    }

    private companion object {
        const val TAG = "LiquidGlass"
        const val TABLE_WATCH = "watch"
        const val TABLE_PREVIEW = "preview"
        val WATCH_SOURCE = ProgramSource(
            TABLE_WATCH,
            WatchNextPrograms.CONTENT_URI,
            "${WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS} DESC",
        )
        val PREVIEW_SOURCE = ProgramSource(
            TABLE_PREVIEW,
            PreviewPrograms.CONTENT_URI,
            "last_engagement_time_utc_millis DESC",
        )
        val WATCH = arrayOf(
            BaseColumns._ID,
            "title",
            "short_description",
            PreviewProgramColumns.COLUMN_INTENT_URI,
            "poster_art_uri",
            "thumbnail_uri",
            PreviewProgramColumns.COLUMN_DURATION_MILLIS,
            PreviewProgramColumns.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
            "season_display_number",
            "episode_display_number",
            BaseTvColumns.COLUMN_PACKAGE_NAME,
        )
        val WATCH_FULL = WATCH + arrayOf("episode_title", "last_engagement_time_utc_millis", "type")
        val PREVIEW = WATCH_FULL + PreviewPrograms.COLUMN_CHANNEL_ID
        val PREVIEW_FULL = PREVIEW
        val CORE = arrayOf(
            BaseColumns._ID,
            "title",
            "short_description",
            PreviewProgramColumns.COLUMN_INTENT_URI,
            BaseTvColumns.COLUMN_PACKAGE_NAME,
        )
    }
}
