package com.liquidglass.tvlauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import com.liquidglass.tvlauncher.logic.Packages

data class AppEntry(
    val packageName: String,
    val label: String,
    val activityName: String?,
    val leanback: Boolean,
)

class DeviceApps(context: Context) {
    private val app = context.applicationContext
    private val pm: PackageManager = app.packageManager

    fun load(): List<AppEntry> {
        val merged = LinkedHashMap<String, AppEntry>()
        consider(query(Intent.CATEGORY_LEANBACK_LAUNCHER), leanback = true, into = merged)
        consider(query(Intent.CATEGORY_LAUNCHER), leanback = false, into = merged)
        scanInstalled(merged)
        forceKnown(Packages.CINE_LIVE, Packages.CINE_LIVE_ACTIVITY, merged)
        return merged.values.toList()
    }

    fun decodeIcon(entry: AppEntry, size: Int = 96): Bitmap? = decode(entry, size, size, banner = false)

    fun decodeBanner(entry: AppEntry): Bitmap? = decode(entry, 192, 108, banner = true)

    private fun query(category: String): List<ResolveInfo> = try {
        pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(category),
            PackageManager.MATCH_ALL,
        )
    } catch (_: Exception) {
        try {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun scanInstalled(into: LinkedHashMap<String, AppEntry>) {
        val installed = try {
            pm.getInstalledApplications(PackageManager.MATCH_ALL)
        } catch (_: Exception) {
            try {
                pm.getInstalledApplications(0)
            } catch (_: Exception) {
                return
            }
        }
        for (info in installed) {
            val pkg = info.packageName ?: continue
            if (pkg == Packages.SELF || pkg in into) continue
            val launch = try {
                pm.getLaunchIntentForPackage(pkg)
            } catch (_: Exception) {
                null
            } ?: continue
            val label = try {
                pm.getApplicationLabel(info)?.toString()?.trim().orEmpty()
            } catch (_: Exception) {
                pkg
            }
            into[pkg] = AppEntry(
                packageName = pkg,
                label = label.ifBlank { pkg.substringAfterLast('.') },
                activityName = launch.component?.className,
                leanback = false,
            )
        }
    }

    private fun forceKnown(pkg: String, activityName: String, into: LinkedHashMap<String, AppEntry>) {
        if (pkg in into) return
        try {
            val info = pm.getApplicationInfo(pkg, 0)
            val label = pm.getApplicationLabel(info)?.toString()?.trim().orEmpty()
            val launch = pm.getLaunchIntentForPackage(pkg)
            into[pkg] = AppEntry(
                packageName = pkg,
                label = label.ifBlank { "CineLive" },
                activityName = launch?.component?.className ?: activityName,
                leanback = true,
            )
        } catch (_: Exception) {
        }
    }

    private fun consider(infos: List<ResolveInfo>, leanback: Boolean, into: LinkedHashMap<String, AppEntry>) {
        for (info in infos) {
            val activity = info.activityInfo ?: continue
            val pkg = activity.packageName ?: continue
            if (pkg == Packages.SELF) continue
            val existing = into[pkg]
            if (existing != null && (existing.leanback || !leanback)) continue
            val label = try {
                info.loadLabel(pm)?.toString()?.trim().orEmpty()
            } catch (_: Exception) {
                pkg
            }
            into[pkg] = AppEntry(
                packageName = pkg,
                label = label.ifBlank { pkg.substringAfterLast('.') },
                activityName = activity.name,
                leanback = leanback,
            )
        }
    }

    private fun decode(entry: AppEntry, width: Int, height: Int, banner: Boolean): Bitmap? = try {
        val drawable = drawableFor(entry, banner) ?: return null
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, width, height)
        drawable.draw(canvas)
        bitmap
    } catch (_: Exception) {
        null
    }

    private fun drawableFor(entry: AppEntry, banner: Boolean): Drawable? {
        val activity = entry.activityName?.let {
            try {
                pm.getActivityInfo(android.content.ComponentName(entry.packageName, it), 0)
            } catch (_: Exception) {
                null
            }
        }
        if (banner) {
            val bannerDrawable = activity?.loadBanner(pm) ?: runCatching {
                pm.getApplicationInfo(entry.packageName, 0).loadBanner(pm)
            }.getOrNull()
            if (bannerDrawable != null) return bannerDrawable
        }
        return activity?.loadIcon(pm) ?: runCatching { pm.getApplicationIcon(entry.packageName) }.getOrNull()
    }
}
