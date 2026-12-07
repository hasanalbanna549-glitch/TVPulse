package com.tvpulse.sysmon.telemetry

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import com.tvpulse.sysmon.model.MemoryAndStorageState
import com.tvpulse.sysmon.model.StorageVolumeInfo
import java.io.File

class MemoryAndStorageCollector(private val context: Context) {

    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    private val storageManager =
        context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager

    fun collect(): MemoryAndStorageState {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val ramTotal = memInfo.totalMem.coerceAtLeast(0L)
        val ramAvail = memInfo.availMem.coerceAtLeast(0L)
        val ramUsed = (ramTotal - ramAvail).coerceAtLeast(0L)
        val ramUsedPct = if (ramTotal > 0L) (ramUsed.toFloat() / ramTotal.toFloat()) * 100f else 0f

        val procMem = parseProcMemInfo()

        // Internal data storage
        var intTotal = 0L
        var intFree = 0L
        var intAvail = 0L
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            intTotal = stat.totalBytes
            intFree = stat.freeBytes
            intAvail = stat.availableBytes
        } catch (_: Throwable) {
            // Leave zeros if restricted
        }
        val intUsed = (intTotal - intAvail).coerceAtLeast(0L)
        val intUsedPct = if (intTotal > 0L) (intUsed.toFloat() / intTotal.toFloat()) * 100f else 0f

        val externalVolumes = detectExternalVolumes()

        return MemoryAndStorageState(
            ramTotalBytes = ramTotal,
            ramAvailableBytes = ramAvail,
            ramUsedBytes = ramUsed,
            ramUsedPercent = ramUsedPct,
            lowMemoryThresholdBytes = memInfo.threshold,
            isLowMemory = memInfo.lowMemory,
            cachedBytes = procMem["Cached"],
            buffersBytes = procMem["Buffers"],
            swapTotalBytes = procMem["SwapTotal"],
            swapFreeBytes = procMem["SwapFree"],
            internalTotalBytes = intTotal,
            internalFreeBytes = intFree,
            internalAvailableBytes = intAvail,
            internalUsedBytes = intUsed,
            internalUsedPercent = intUsedPct,
            externalVolumes = externalVolumes
        )
    }

    private fun parseProcMemInfo(): Map<String, Long> {
        val lines = Formatters.safeReadFileLines("/proc/meminfo") ?: return emptyMap()
        val result = mutableMapOf<String, Long>()
        val targetKeys = setOf("Cached", "Buffers", "SwapTotal", "SwapFree")
        for (line in lines) {
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val key = line.substring(0, colonIdx).trim()
            if (key !in targetKeys) continue
            val valueKb = line.substring(colonIdx + 1)
                .trim()
                .split(' ')
                .firstOrNull()
                ?.toLongOrNull() ?: continue
            result[key] = valueKb * 1024L
        }
        return result
    }

    private fun detectExternalVolumes(): List<StorageVolumeInfo> {
        val results = mutableListOf<StorageVolumeInfo>()
        val seenPaths = mutableSetOf<String>()

        try {
            val volumes = storageManager?.storageVolumes.orEmpty()
            val externalDirs = context.getExternalFilesDirs(null)

            volumes.forEachIndexed { index, volume ->
                val isRemovable = volume.isRemovable
                val isPrimary = volume.isPrimary
                val isEmulated = volume.isEmulated

                // Skip primary emulated internal storage to avoid duplicating internal /data
                if (isPrimary && isEmulated && !isRemovable) {
                    return@forEachIndexed
                }

                val dir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    volume.directory
                } else {
                    externalDirs.getOrNull(index)?.let { appDir ->
                        extractMountRoot(appDir)
                    }
                }

                val path = dir?.absolutePath
                if (path != null && !seenPaths.add(path)) {
                    return@forEachIndexed
                }

                var total = 0L
                var free = 0L
                if (dir != null && dir.exists() && volume.state == Environment.MEDIA_MOUNTED) {
                    try {
                        val stat = StatFs(dir.path)
                        total = stat.totalBytes
                        free = stat.availableBytes
                    } catch (_: Throwable) {
                        // StatFs blocked or unmounted
                    }
                }

                val used = (total - free).coerceAtLeast(0L)
                val usedPct = if (total > 0L) (used.toFloat() / total.toFloat()) * 100f else 0f

                results.add(
                    StorageVolumeInfo(
                        name = volume.getDescription(context) ?: "External Volume",
                        path = path,
                        totalBytes = total,
                        freeBytes = free,
                        usedBytes = used,
                        usedPercent = usedPct,
                        isRemovable = isRemovable,
                        isEmulated = isEmulated,
                        state = volume.state
                    )
                )
            }
        } catch (_: Throwable) {
            // Fallback safe
        }

        // Also check /storage for any mounted USB/adoptable directories not returned above
        try {
            val storageRoot = File("/storage")
            storageRoot.listFiles()?.forEach { candidate ->
                val name = candidate.name
                if (name == "emulated" || name == "self") return@forEach
                val path = candidate.absolutePath
                if (path in seenPaths || !candidate.canRead()) return@forEach
                val stat = StatFs(path)
                val total = stat.totalBytes
                if (total <= 0L) return@forEach
                seenPaths.add(path)
                val free = stat.availableBytes
                val used = (total - free).coerceAtLeast(0L)
                val usedPct = (used.toFloat() / total.toFloat()) * 100f
                results.add(
                    StorageVolumeInfo(
                        name = "USB / External ($name)",
                        path = path,
                        totalBytes = total,
                        freeBytes = free,
                        usedBytes = used,
                        usedPercent = usedPct,
                        isRemovable = true,
                        isEmulated = false,
                        state = Environment.MEDIA_MOUNTED
                    )
                )
            }
        } catch (_: Throwable) {
            // Safe ignore if /storage listing is restricted
        }

        return results
    }

    private fun extractMountRoot(appSpecificDir: File): File? {
        val path = appSpecificDir.absolutePath
        val androidDataIdx = path.indexOf("/Android/data/")
        return if (androidDataIdx > 0) {
            File(path.substring(0, androidDataIdx))
        } else {
            appSpecificDir
        }
    }
}
