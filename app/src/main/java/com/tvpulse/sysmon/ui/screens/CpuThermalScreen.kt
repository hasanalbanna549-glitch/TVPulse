package com.tvpulse.sysmon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpulse.sysmon.model.CpuAndThermalState
import com.tvpulse.sysmon.telemetry.Formatters
import com.tvpulse.sysmon.ui.components.CardHeader
import com.tvpulse.sysmon.ui.components.KeyValueRow
import com.tvpulse.sysmon.ui.components.MetricBar
import com.tvpulse.sysmon.ui.components.SparklineChart
import com.tvpulse.sysmon.ui.components.StatusBadge
import com.tvpulse.sysmon.ui.components.TvFocusCard
import com.tvpulse.sysmon.ui.components.healthBackgroundColor
import com.tvpulse.sysmon.ui.components.healthForegroundColor
import com.tvpulse.sysmon.ui.theme.TVColors
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CpuThermalScreen(state: CpuAndThermalState) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Live CPU Utilization + Load + Uptime
        item(key = "cpu_overview") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvFocusCard(modifier = Modifier.weight(1.3f)) {
                    CardHeader(
                        title = "Real-Time CPU Utilization",
                        subtitle = if (state.overallUtilizationPercent != null) {
                            "Live /proc/stat delta across ${state.coreCount} logical cores"
                        } else {
                            "/proc/stat restricted by Android SELinux on this build"
                        },
                        icon = Icons.Default.Speed,
                        badge = {
                            StatusBadge(
                                text = state.overallUtilizationPercent?.let { Formatters.formatPercent(it) }
                                    ?: "Load ${state.loadAverage1m}",
                                foregroundColor = TVColors.CyanAccent,
                                backgroundColor = TVColors.CyanMuted
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SparklineChart(
                        samples = state.utilizationHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    KeyValueRow("Load Averages (1m / 5m / 15m)", "${state.loadAverage1m} / ${state.loadAverage5m} / ${state.loadAverage15m}")
                    KeyValueRow("Total Uptime (Elapsed)", Formatters.formatDuration(state.uptimeMillis))
                    KeyValueRow("Active Wake Uptime", Formatters.formatDuration(state.activeUptimeMillis))
                }

                TvFocusCard(modifier = Modifier.weight(1f)) {
                    val fg = healthForegroundColor(state.thermalStatusLevel)
                    val bg = healthBackgroundColor(state.thermalStatusLevel)
                    CardHeader(
                        title = "Thermal & Throttling Status",
                        subtitle = "Android PowerManager & sysfs sensors",
                        icon = Icons.Default.Thermostat,
                        badge = {
                            StatusBadge(
                                text = state.thermalStatusLabel.substringBefore(" ("),
                                foregroundColor = fg,
                                backgroundColor = bg
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueRow("Platform Thermal State", state.thermalStatusLabel, valueColor = fg)
                    KeyValueRow(
                        "Thermal Headroom (1s)",
                        state.thermalHeadroom?.let { String.format(Locale.US, "%.2f (1.0 = throttling)", it) } ?: "Not reported"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (state.thermalZones.isNotEmpty()) {
                        state.thermalZones.take(5).forEach { zone ->
                            val tempColor = when {
                                zone.tempCelsius >= 80f -> TVColors.WarningRed
                                zone.tempCelsius >= 68f -> TVColors.ElevatedAmber
                                else -> TVColors.HealthyGreen
                            }
                            KeyValueRow(
                                label = zone.name,
                                value = String.format(Locale.US, "%.1f °C", zone.tempCelsius),
                                valueColor = tempColor
                            )
                        }
                    } else {
                        Text(
                            text = "Direct /sys/class/thermal nodes are restricted by SELinux on this TV firmware; relying on Android PowerManager thermal callbacks.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TVColors.TextMuted
                        )
                    }
                }
            }
        }

        // 2. Per-Core Clocks & Governors (2 columns per row)
        item(key = "per_core_header") {
            TvFocusCard {
                CardHeader(
                    title = "Per-Core Clocks & Governors (${state.coreCount} Cores)",
                    subtitle = if (state.sysfsFreqReadable) {
                        "Reading live cpufreq scaling frequencies from /sys/devices/system/cpu"
                    } else {
                        "cpufreq sysfs nodes restricted by kernel/SELinux on this device"
                    },
                    icon = Icons.Default.Memory
                )
                Spacer(modifier = Modifier.height(12.dp))

                val pairs = state.cores.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    pairs.forEach { rowCores ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            rowCores.forEach { core ->
                                TvFocusCard(
                                    modifier = Modifier.weight(1f),
                                    containerColor = TVColors.SurfaceElevated,
                                    contentPadding = 14.dp
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Core #${core.coreIndex}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TVColors.TextPrimary
                                        )
                                        StatusBadge(
                                            text = if (core.isOnline) {
                                                Formatters.formatClockFreq(core.currentFreqMhz)
                                            } else {
                                                "Offline"
                                            },
                                            foregroundColor = if (core.isOnline) TVColors.CyanAccent else TVColors.TextMuted,
                                            backgroundColor = if (core.isOnline) TVColors.CyanMuted else TVColors.Surface
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    if (core.utilizationPercent != null) {
                                        KeyValueRow("Load", Formatters.formatPercent(core.utilizationPercent))
                                        MetricBar(percent = core.utilizationPercent, height = 7.dp)
                                        Spacer(modifier = Modifier.height(6.dp))
                                    }
                                    val rangeText = if (core.minFreqMhz != null && core.maxFreqMhz != null) {
                                        "${Formatters.formatClockFreq(core.minFreqMhz)} – ${Formatters.formatClockFreq(core.maxFreqMhz)}"
                                    } else {
                                        "Unavailable"
                                    }
                                    KeyValueRow("Freq Range", rangeText)
                                    KeyValueRow("Governor", core.governor ?: "Restricted")
                                }
                            }
                            if (rowCores.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // 3. Architecture & Instruction Sets
        item(key = "cpu_arch") {
            TvFocusCard {
                CardHeader(
                    title = "CPU Architecture & Instruction Sets",
                    subtitle = "ABI compatibility and /proc/cpuinfo flags",
                    icon = Icons.Default.DeveloperBoard
                )
                Spacer(modifier = Modifier.height(10.dp))
                KeyValueRow("Supported ABIs", state.abis.joinToString(", ").ifBlank { "Unknown" })
                KeyValueRow("Architecture", state.cpuArchitecture)
                KeyValueRow("Hardware Platform", state.cpuHardware)
                KeyValueRow(
                    "CPU Features",
                    state.cpuFeatures.ifEmpty { listOf("Restricted / Not exposed") }.joinToString("  ")
                )
            }
        }
    }
}
