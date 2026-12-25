package com.aveonix.app.data

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings

class AppSize(val app: Long, val data: Long, val cache: Long) {
    /** Data already includes the cache. */
    val total get() = app + data
}

/** Exact app sizes come from Android and need the "Usage access" switch. */
object AppStats {
    @Suppress("DEPRECATION")
    fun allowed(context: Context): Boolean {
        val mode = context.getSystemService(AppOpsManager::class.java).checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName,
        )
        // Some phones leave the mode at "default" and record the grant as a permission.
        return mode == AppOpsManager.MODE_ALLOWED || (mode == AppOpsManager.MODE_DEFAULT &&
            context.checkSelfPermission("android.permission.PACKAGE_USAGE_STATS") == PackageManager.PERMISSION_GRANTED)
    }

    fun openSettings(context: Context) {
        runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
    }

    fun openInfo(context: Context, id: String) {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$id")))
        }
    }

    fun size(context: Context, id: String): AppSize? = runCatching {
        val stats = context.getSystemService(StorageStatsManager::class.java)
            .queryStatsForPackage(StorageManager.UUID_DEFAULT, id, Process.myUserHandle())
        AppSize(stats.appBytes, stats.dataBytes, stats.cacheBytes)
    }.getOrNull()

    fun installed(context: Context): List<PackageInfo> = context.packageManager.getInstalledPackages(0)

    fun isSystem(info: PackageInfo) = (info.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM != 0

    /** Null without Usage access. */
    fun totalBytes(context: Context): Long? =
        if (!allowed(context)) null else installed(context).sumOf { size(context, it.packageName)?.total ?: 0L }

    /** The installed version of the app inside [path], paired with the file's own, or null if unreadable. */
    @Suppress("DEPRECATION")
    fun compare(context: Context, path: String): Pair<PackageInfo, Long?>? {
        val manager = context.packageManager
        val file = manager.getPackageArchiveInfo(path, 0) ?: return null
        val have = runCatching { manager.getPackageInfo(file.packageName, 0) }.getOrNull()
        return file to have?.let { androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(it) }
    }
}
