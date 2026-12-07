package com.tvpulse.sysmon.telemetry

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.tvpulse.sysmon.model.CpuAndThermalState
import com.tvpulse.sysmon.model.CpuCoreInfo
import com.tvpulse.sysmon.model.HealthLevel
import com.tvpulse.sysmon.model.ThermalZoneInfo
import java.io.File

class CpuAndThermalCollector(context: Context) {

    private val powerManager: PowerManager? =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private data class CpuStatSample(
        val idle: Long,
        val total: Long
    )

    private var lastOverallSample: CpuStatSample? = null
    private val lastCoreSamples = mutableMapOf<Int, CpuStatSample>()
    private val history = ArrayDeque<Float>(MAX_HISTORY)

    // Static CPU identity cached on first read
    private val staticCpuInfo: StaticCpuInfo by lazy { readStaticCpuInfo() }

    private data class StaticCpuInfo(
        val architecture: String,
        val hardware: String,
        val features: List<String>
    )

    @Synchronized
    fun collect(): CpuAndThermalState {
        val coreCount = detectCoreCount()
        val procStatLines = Formatters.safeReadFileLines("/proc/stat")

        var overallUtil: Float? = null
        val perCoreUtil = mutableMapOf<Int, Float>()

        if (!procStatLines.isNullOrEmpty()) {
            for (line in procStatLines) {
                if (line.startsWith("cpu ")) {
                    parseProcStatLine(line)?.let { current ->
                        lastOverallSample?.let { prev ->
                            val totalDiff = current.total - prev.total
                            val idleDiff = current.idle - prev.idle
                            if (totalDiff > 0L) {
                                val used = ((totalDiff - idleDiff).toFloat() / totalDiff.toFloat()) * 100f
                                overallUtil = used.coerceIn(0f, 100f)
                            }
                        }
                        lastOverallSample = current
                    }
                } else if (line.startsWith("cpu")) {
                    val spaceIdx = line.indexOf(' ')
                    if (spaceIdx > 3) {
                        val coreIdx = line.substring(3, spaceIdx).toIntOrNull()
                        if (coreIdx != null) {
                            parseProcStatLine(line)?.let { current ->
                                lastCoreSamples[coreIdx]?.let { prev ->
                                    val totalDiff = current.total - prev.total
                                    val idleDiff = current.idle - prev.idle
                                    if (totalDiff > 0L) {
                                        val used = ((totalDiff - idleDiff).toFloat() / totalDiff.toFloat()) * 100f
                                        perCoreUtil[coreIdx] = used.coerceIn(0f, 100f)
                                    }
                                }
                                lastCoreSamples[coreIdx] = current
                            }
                        }
                    }
                }
            }
        }

        // If this is the very first sample and /proc/stat is readable, take a brief delta immediately
        if (overallUtil == null && !procStatLines.isNullOrEmpty() && lastOverallSample != null) {
            try {
                Thread.sleep(140L)
                val secondRead = Formatters.safeReadFileLines("/proc/stat")
                secondRead?.firstOrNull { it.startsWith("cpu ") }?.let { line ->
                    parseProcStatLine(line)?.let { current ->
                        lastOverallSample?.let { prev ->
                            val totalDiff = current.total - prev.total
                            val idleDiff = current.idle - prev.idle
                            if (totalDiff > 0L) {
                                overallUtil = (((totalDiff - idleDiff).toFloat() / totalDiff.toFloat()) * 100f)
                                    .coerceIn(0f, 100f)
                            }
                        }
                        lastOverallSample = current
                    }
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }

        overallUtil?.let { util ->
            if (history.size >= MAX_HISTORY) {
                history.removeFirst()
            }
            history.addLast(util)
        }

        var anySysfsFreqReadable = false
        val cores = (0 until coreCount).map { idx ->
            val onlineRaw = Formatters.safeReadFileText("/sys/devices/system/cpu/cpu$idx/online")
            val isOnline = onlineRaw?.let { it == "1" } ?: true

            val curFreqKhz = Formatters.safeReadFileText("/sys/devices/system/cpu/cpu$idx/cpufreq/scaling_cur_freq")
                ?.toIntOrNull()
                ?: Formatters.safeReadFileText("/sys/devices/system/cpu/cpu$idx/cpufreq/cpuinfo_cur_freq")
                    ?.toIntOrNull()

            if (curFreqKhz != null && curFreqKhz > 0) {
                anySysfsFreqReadable = true
            }

            val minFreqKhz = Formatters.safeReadFileText("/sys/devices/system/cpu/cpu$idx/cpufreq/cpuinfo_min_freq")
                ?.toIntOrNull()
                ?: Formatters.safeReadFileText("/sys/devices/system/cpu/cpu$idx/cpufreq/scaling_min_freq")
                    ?.toIntOrNull()

            val maxFreqKhz = Formatters.safeReadFileText("/sys/devices/system/cpu/cpu$idx/cpufreq/cpuinfo_max_freq")
                ?.toIntOrNull()
                ?: Formatters.safeReadFileText("/sys/devices/system/cpu/cpu$idx/cpufreq/scaling_max_freq")
                    ?.toIntOrNull()

            val governor = Formatters.safeReadFileText("/sys/devices/system/cpu/cpu$idx/cpufreq/scaling_governor")

            CpuCoreInfo(
                coreIndex = idx,
                isOnline = isOnline,
                currentFreqMhz = curFreqKhz?.let { it / 1000 },
                minFreqMhz = minFreqKhz?.let { it / 1000 },
                maxFreqMhz = maxFreqKhz?.let { it / 1000 },
                governor = governor,
                utilizationPercent = perCoreUtil[idx]
            )
        }

        val loadAvg = readLoadAverage()
        val (thermalLabel, thermalLevel) = readThermalStatus()
        val thermalHeadroom = readThermalHeadroom()
        val thermalZones = readThermalZones()

        return CpuAndThermalState(
            overallUtilizationPercent = overallUtil,
            utilizationHistory = history.toList(),
            coreCount = coreCount,
            cores = cores,
            abis = Build.SUPPORTED_ABIS.toList(),
            cpuArchitecture = staticCpuInfo.architecture,
            cpuHardware = staticCpuInfo.hardware,
            cpuFeatures = staticCpuInfo.features,
            loadAverage1m = loadAvg.first,
            loadAverage5m = loadAvg.second,
            loadAverage15m = loadAvg.third,
            loadAverageRaw = loadAvg.raw,
            uptimeMillis = SystemClock.elapsedRealtime(),
            activeUptimeMillis = SystemClock.uptimeMillis(),
            thermalStatusLabel = thermalLabel,
            thermalStatusLevel = thermalLevel,
            thermalHeadroom = thermalHeadroom,
            thermalZones = thermalZones,
            sysfsFreqReadable = anySysfsFreqReadable,
            sysfsThermalReadable = thermalZones.isNotEmpty()
        )
    }

    private fun detectCoreCount(): Int {
        val possible = Formatters.safeReadFileText("/sys/devices/system/cpu/possible")
        if (!possible.isNullOrBlank()) {
            val dashIdx = possible.indexOf('-')
            if (dashIdx > 0) {
                val maxIdx = possible.substring(dashIdx + 1).trim().toIntOrNull()
                if (maxIdx != null && maxIdx in 0..63) {
                    return maxIdx + 1
                }
            }
        }
        return Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    }

    private fun parseProcStatLine(line: String): CpuStatSample? {
        val parts = line.trim().split(WHITESPACE_REGEX)
        if (parts.size < 5) return null
        val user = parts[1].toLongOrNull() ?: return null
        val nice = parts[2].toLongOrNull() ?: 0L
        val system = parts[3].toLongOrNull() ?: 0L
        val idle = parts[4].toLongOrNull() ?: 0L
        val iowait = parts.getOrNull(5)?.toLongOrNull() ?: 0L
        val irq = parts.getOrNull(6)?.toLongOrNull() ?: 0L
        val softirq = parts.getOrNull(7)?.toLongOrNull() ?: 0L
        val steal = parts.getOrNull(8)?.toLongOrNull() ?: 0L
        val totalIdle = idle + iowait
        val total = user + nice + system + idle + iowait + irq + softirq + steal
        return CpuStatSample(idle = totalIdle, total = total)
    }

    private fun readStaticCpuInfo(): StaticCpuInfo {
        val lines = Formatters.safeReadFileLines("/proc/cpuinfo").orEmpty()
        var arch = System.getProperty("os.arch") ?: "Unknown"
        var hardware = Build.HARDWARE ?: "Unknown"
        var features = emptyList<String>()

        for (line in lines) {
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val key = line.substring(0, colonIdx).trim().lowercase()
            val value = line.substring(colonIdx + 1).trim()
            if (value.isEmpty()) continue

            when (key) {
                "processor", "model name" -> if (arch == "Unknown") arch = value
                "cpu architecture" -> arch = "ARMv$value (${System.getProperty("os.arch") ?: "arm"})"
                "hardware" -> hardware = value
                "features", "flags" -> {
                    if (features.isEmpty()) {
                        features = value.split(WHITESPACE_REGEX).filter { it.isNotBlank() }.take(14)
                    }
                }
            }
        }
        return StaticCpuInfo(architecture = arch, hardware = hardware, features = features)
    }

    private data class LoadAvgTriple(
        val first: String,
        val second: String,
        val third: String,
        val raw: String
    )

    private fun readLoadAverage(): LoadAvgTriple {
        val raw = Formatters.safeReadFileText("/proc/loadavg")
            ?: return LoadAvgTriple("N/A", "N/A", "N/A", "Restricted by kernel/SELinux")
        val parts = raw.split(WHITESPACE_REGEX)
        return if (parts.size >= 3) {
            LoadAvgTriple(parts[0], parts[1], parts[2], raw)
        } else {
            LoadAvgTriple("N/A", "N/A", "N/A", raw)
        }
    }

    private fun readThermalStatus(): Pair<String, HealthLevel> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || powerManager == null) {
            return "Requires Android 10+" to HealthLevel.HEALTHY
        }
        return try {
            when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Normal (No Throttling)" to HealthLevel.HEALTHY
                PowerManager.THERMAL_STATUS_LIGHT -> "Light (Minor Warmth)" to HealthLevel.HEALTHY
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate (Throttling Possible)" to HealthLevel.ELEVATED
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe (Thermal Throttling)" to HealthLevel.WARNING
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical (High Heat)" to HealthLevel.WARNING
                PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency Thermal Limit" to HealthLevel.WARNING
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown Imminent" to HealthLevel.WARNING
                else -> "Unknown Status" to HealthLevel.HEALTHY
            }
        } catch (_: Throwable) {
            "Unavailable" to HealthLevel.HEALTHY
        }
    }

    private fun readThermalHeadroom(): Float? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || powerManager == null) return null
        return try {
            val headroom = powerManager.getThermalHeadroom(1)
            if (headroom.isNaN() || headroom < 0f) null else headroom
        } catch (_: Throwable) {
            null
        }
    }

    private fun readThermalZones(): List<ThermalZoneInfo> {
        val zones = mutableListOf<ThermalZoneInfo>()
        val thermalDir = File("/sys/class/thermal")
        if (!thermalDir.exists() || !thermalDir.canRead()) return zones

        val dirs = thermalDir.listFiles { file ->
            file.isDirectory && file.name.startsWith("thermal_zone")
        }?.sortedBy { it.name.removePrefix("thermal_zone").toIntOrNull() ?: Int.MAX_VALUE }
            ?: return zones

        for (zoneDir in dirs.take(24)) {
            val rawTemp = Formatters.safeReadFileText("${zoneDir.absolutePath}/temp")
                ?.toFloatOrNull() ?: continue
            val tempC = if (rawTemp > 200f) rawTemp / 1000f else rawTemp
            if (tempC < -20f || tempC > 140f) continue
            val typeName = Formatters.safeReadFileText("${zoneDir.absolutePath}/type")
                ?.ifBlank { zoneDir.name } ?: zoneDir.name
            zones.add(ThermalZoneInfo(name = typeName, tempCelsius = tempC))
        }
        return zones
    }

    companion object {
        private const val MAX_HISTORY = 24
        private val WHITESPACE_REGEX = "\\s+".toRegex()
    }
}
