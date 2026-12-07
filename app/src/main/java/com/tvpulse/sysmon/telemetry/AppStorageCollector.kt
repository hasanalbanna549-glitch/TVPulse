package com.tvpulse.sysmon.telemetry

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.tvpulse.sysmon.model.AppFilter
import com.tvpulse.sysmon.model.AppSort
import com.tvpulse.sysmon.model.AppStorageEntry
import com.tvpulse.sysmon.model.AppStorageState
import java.io.File

class AppStorageCollector(private val context: Context) {

    private val packageManager = context.packageManager
    private val storageStatsManager =
        context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
    private val appOpsManager =
        context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager

    fun hasUsageStatsPermission(): Boolean {
        val ops = appOpsManager ?: return false
        return try {
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ops.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                ops.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            false
        }
    }

    fun collect(filter: AppFilter, sort: AppSort): AppStorageState {
        val usageAccess = hasUsageStatsPermission()
        val userHandle = Process.myUserHandle()

        val installedApps = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledApplications(0)
            }
        } catch (t: Throwable) {
            return AppStorageState(
                hasUsageAccess = usageAccess,
                isLoading = false,
                filter = filter,
                sort = sort,
                errorMessage = "Unable to query installed apps: ${t.message ?: "OS restriction"}"
            )
        }

        val entries = installedApps.map { appInfo ->
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val label = try {
                packageManager.getApplicationLabel(appInfo).toString().ifBlank { appInfo.packageName }
            } catch (_: Throwable) {
                appInfo.packageName
            }

            val versionName = readVersionName(appInfo.packageName)
            val installer = readInstallerLabel(appInfo.packageName, isSystem)
            val fallbackApkSize = readApkFileSize(appInfo)

            var apkBytes = fallbackApkSize
            var dataBytes: Long? = null
            var cacheBytes: Long? = null
            var totalBytes = fallbackApkSize
            var restricted = !usageAccess

            if (usageAccess && storageStatsManager != null) {
                try {
                    val stats = storageStatsManager.queryStatsForPackage(
                        appInfo.storageUuid,
                        appInfo.packageName,
                        userHandle
                    )
                    apkBytes = stats.appBytes
                    dataBytes = stats.dataBytes
                    cacheBytes = stats.cacheBytes
                    totalBytes = stats.appBytes + stats.dataBytes + stats.cacheBytes
                    restricted = false
                } catch (_: Throwable) {
                    restricted = true
                }
            }

            AppStorageEntry(
                packageName = appInfo.packageName,
                label = label,
                versionName = versionName,
                isSystemApp = isSystem,
                isUpdatedSystemApp = isUpdatedSystem,
                installerLabel = installer,
                apkBytes = apkBytes,
                dataBytes = dataBytes,
                cacheBytes = cacheBytes,
                totalBytes = totalBytes,
                statsRestricted = restricted
            )
        }

        val userCount = entries.count { !it.isSystemApp || it.isUpdatedSystemApp }
        val systemCount = entries.count { it.isSystemApp && !it.isUpdatedSystemApp }
        val visible = applyFilterAndSort(entries, filter, sort)

        return AppStorageState(
            hasUsageAccess = usageAccess,
            isLoading = false,
            filter = filter,
            sort = sort,
            allApps = entries,
            visibleApps = visible,
            totalMeasuredBytes = visible.sumOf { it.totalBytes },
            totalReclaimableCacheBytes = visible.sumOf { it.cacheBytes ?: 0L },
            userAppsCount = userCount,
            systemAppsCount = systemCount,
            errorMessage = null
        )
    }

    fun applyFilterAndSort(
        entries: List<AppStorageEntry>,
        filter: AppFilter,
        sort: AppSort
    ): List<AppStorageEntry> {
        val filtered = when (filter) {
            AppFilter.USER_SIDELOADED -> entries.filter { !it.isSystemApp || it.isUpdatedSystemApp }
            AppFilter.SYSTEM -> entries.filter { it.isSystemApp && !it.isUpdatedSystemApp }
            AppFilter.ALL -> entries
        }
        return when (sort) {
            AppSort.TOTAL_SIZE -> filtered.sortedByDescending { it.totalBytes }
            AppSort.CACHE_SIZE -> filtered.sortedByDescending { it.cacheBytes ?: -1L }
            AppSort.NAME -> filtered.sortedBy { it.label.lowercase() }
        }
    }

    private fun readVersionName(packageName: String): String {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            info.versionName ?: "—"
        } catch (_: Throwable) {
            "—"
        }
    }

    private fun readInstallerLabel(packageName: String, isSystem: Boolean): String {
        val installerPkg = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                packageManager.getInstallSourceInfo(packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstallerPackageName(packageName)
            }
        } catch (_: Throwable) {
            null
        }
        return when (installerPkg) {
            "com.android.vending" -> "Google Play"
            "com.google.android.packageinstaller",
            "com.android.packageinstaller" -> "Sideloaded APK"
            "com.yablio.sendfilestotv" -> "Send Files to TV"
            null -> if (isSystem) "System Image" else "Sideloaded / ADB"
            else -> installerPkg
        }
    }

    private fun readApkFileSize(appInfo: ApplicationInfo): Long {
        var total = 0L
        try {
            appInfo.publicSourceDir?.let { path ->
                val f = File(path)
                if (f.exists()) total += f.length()
            }
            appInfo.splitPublicSourceDirs?.forEach { splitPath ->
                val f = File(splitPath)
                if (f.exists()) total += f.length()
            }
        } catch (_: Throwable) {
            // Safe fallback
        }
        return total
    }
}
