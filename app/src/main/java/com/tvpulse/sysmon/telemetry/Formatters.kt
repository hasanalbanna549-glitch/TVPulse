package com.tvpulse.sysmon.telemetry

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object Formatters {

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatBytesPair(used: Long, total: Long): String {
        return "${formatBytes(used)} / ${formatBytes(total)}"
    }

    fun formatPercent(value: Float?): String {
        if (value == null || value.isNaN()) return "N/A"
        return String.format(Locale.US, "%.1f%%", value.coerceIn(0f, 100f))
    }

    fun formatDuration(millis: Long): String {
        if (millis <= 0L) return "0s"
        val totalSeconds = millis / 1000L
        val days = totalSeconds / 86400L
        val hours = (totalSeconds % 86400L) / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0 || days > 0) append("${hours}h ")
            if (minutes > 0 || hours > 0 || days > 0) append("${minutes}m ")
            append("${seconds}s")
        }.trim()
    }

    fun formatClockFreq(mhz: Int?): String {
        if (mhz == null || mhz <= 0) return "Restricted"
        return if (mhz >= 1000) {
            String.format(Locale.US, "%.2f GHz", mhz / 1000f)
        } else {
            "$mhz MHz"
        }
    }

    fun formatRefreshRate(hz: Float): String {
        if (hz <= 0f) return "Unknown"
        val rounded = (hz * 100f).roundToInt() / 100f
        return if (rounded % 1f == 0f) {
            "${rounded.toInt()} Hz"
        } else {
            String.format(Locale.US, "%.2f Hz", rounded)
        }
    }

    fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return "--:--:--"
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.US)
        return sdf.format(Date(epochMs))
    }

    fun safeReadFileText(path: String): String? {
        return try {
            java.io.File(path).takeIf { it.exists() && it.canRead() }?.readText()?.trim()
        } catch (_: Throwable) {
            null
        }
    }

    fun safeReadFileLines(path: String): List<String>? {
        return try {
            java.io.File(path).takeIf { it.exists() && it.canRead() }?.readLines()
        } catch (_: Throwable) {
            null
        }
    }
}
