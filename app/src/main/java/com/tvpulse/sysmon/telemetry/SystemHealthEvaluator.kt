package com.tvpulse.sysmon.telemetry

import com.tvpulse.sysmon.model.CpuAndThermalState
import com.tvpulse.sysmon.model.DeviceAndNetworkState
import com.tvpulse.sysmon.model.HealthAlert
import com.tvpulse.sysmon.model.HealthLevel
import com.tvpulse.sysmon.model.MemoryAndStorageState
import com.tvpulse.sysmon.model.NavSection
import com.tvpulse.sysmon.model.SystemHealthState

object SystemHealthEvaluator {

    private const val ONE_GB = 1024L * 1024L * 1024L

    fun evaluate(
        cpu: CpuAndThermalState,
        memory: MemoryAndStorageState,
        deviceNet: DeviceAndNetworkState
    ): SystemHealthState {
        var score = 100
        val alerts = mutableListOf<HealthAlert>()

        // 1. RAM pressure
        when {
            memory.isLowMemory || memory.ramUsedPercent >= 90f -> {
                score -= 28
                alerts.add(
                    HealthAlert(
                        severity = HealthLevel.WARNING,
                        title = "Critical RAM Pressure (${Formatters.formatPercent(memory.ramUsedPercent)})",
                        detail = "Only ${Formatters.formatBytes(memory.ramAvailableBytes)} free. Background TV apps may be killed.",
                        targetSection = NavSection.RAM_STORAGE
                    )
                )
            }
            memory.ramUsedPercent >= 80f -> {
                score -= 14
                alerts.add(
                    HealthAlert(
                        severity = HealthLevel.ELEVATED,
                        title = "Elevated Memory Usage (${Formatters.formatPercent(memory.ramUsedPercent)})",
                        detail = "${Formatters.formatBytes(memory.ramAvailableBytes)} available out of ${Formatters.formatBytes(memory.ramTotalBytes)}.",
                        targetSection = NavSection.RAM_STORAGE
                    )
                )
            }
        }

        // 2. Internal storage pressure (very common on 8GB/16GB Google TV sticks)
        when {
            memory.internalTotalBytes > 0L &&
                (memory.internalUsedPercent >= 90f || memory.internalAvailableBytes < ONE_GB) -> {
                score -= 28
                alerts.add(
                    HealthAlert(
                        severity = HealthLevel.WARNING,
                        title = "Internal Storage Nearly Full (${Formatters.formatPercent(memory.internalUsedPercent)})",
                        detail = "Only ${Formatters.formatBytes(memory.internalAvailableBytes)} free. Clear app caches or uninstall unused APKs.",
                        targetSection = NavSection.APPS
                    )
                )
            }
            memory.internalTotalBytes > 0L && memory.internalUsedPercent >= 80f -> {
                score -= 14
                alerts.add(
                    HealthAlert(
                        severity = HealthLevel.ELEVATED,
                        title = "Low Free Storage (${Formatters.formatBytes(memory.internalAvailableBytes)} left)",
                        detail = "${Formatters.formatPercent(memory.internalUsedPercent)} of internal flash in use.",
                        targetSection = NavSection.APPS
                    )
                )
            }
        }

        // 3. Thermal throttling
        when (cpu.thermalStatusLevel) {
            HealthLevel.WARNING -> {
                score -= 25
                alerts.add(
                    HealthAlert(
                        severity = HealthLevel.WARNING,
                        title = "Thermal Throttling Detected",
                        detail = "System thermal state: ${cpu.thermalStatusLabel}. Check TV ventilation.",
                        targetSection = NavSection.CPU_THERMAL
                    )
                )
            }
            HealthLevel.ELEVATED -> {
                score -= 12
                alerts.add(
                    HealthAlert(
                        severity = HealthLevel.ELEVATED,
                        title = "Elevated SoC Thermals",
                        detail = "Thermal state: ${cpu.thermalStatusLabel}.",
                        targetSection = NavSection.CPU_THERMAL
                    )
                )
            }
            HealthLevel.HEALTHY -> Unit
        }

        // 4. Sustained CPU load
        val cpuPct = cpu.overallUtilizationPercent
        if (cpuPct != null && cpuPct >= 88f) {
            score -= 15
            alerts.add(
                HealthAlert(
                    severity = HealthLevel.ELEVATED,
                    title = "High CPU Load (${Formatters.formatPercent(cpuPct)})",
                    detail = "Background playback, indexing, or app updates are heavily loading the SoC.",
                    targetSection = NavSection.CPU_THERMAL
                )
            )
        }

        // 5. Network connectivity
        if (!deviceNet.networkConnected) {
            score -= 10
            alerts.add(
                HealthAlert(
                    severity = HealthLevel.ELEVATED,
                    title = "Network Disconnected",
                    detail = "No active Wi-Fi or Ethernet interface detected.",
                    targetSection = NavSection.DEVICE_NET
                )
            )
        } else if (!deviceNet.networkValidated) {
            score -= 5
            alerts.add(
                HealthAlert(
                    severity = HealthLevel.ELEVATED,
                    title = "Connected Without Internet Validation",
                    detail = "${deviceNet.connectionType} is up, but upstream connectivity is unverified.",
                    targetSection = NavSection.DEVICE_NET
                )
            )
        }

        val clampedScore = score.coerceIn(0, 100)
        val overallLevel = when {
            alerts.any { it.severity == HealthLevel.WARNING } || clampedScore < 65 -> HealthLevel.WARNING
            alerts.any { it.severity == HealthLevel.ELEVATED } || clampedScore < 85 -> HealthLevel.ELEVATED
            else -> HealthLevel.HEALTHY
        }

        val summaryLabel = when (overallLevel) {
            HealthLevel.HEALTHY -> "Optimal • No Bottlenecks"
            HealthLevel.ELEVATED -> "Elevated Load / Pressure"
            HealthLevel.WARNING -> "Attention Recommended"
        }

        return SystemHealthState(
            score = clampedScore,
            level = overallLevel,
            summaryLabel = summaryLabel,
            alerts = alerts
        )
    }
}
