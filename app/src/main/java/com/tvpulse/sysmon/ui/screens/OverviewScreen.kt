package com.tvpulse.sysmon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import java.util.Locale
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpulse.sysmon.model.DolbyStreamStatus
import com.tvpulse.sysmon.model.HealthLevel
import com.tvpulse.sysmon.model.NavSection
import com.tvpulse.sysmon.model.TVPulseUiState
import com.tvpulse.sysmon.telemetry.Formatters
import com.tvpulse.sysmon.ui.components.CardHeader
import com.tvpulse.sysmon.ui.components.KeyValueRow
import com.tvpulse.sysmon.ui.components.MetricBar
import com.tvpulse.sysmon.ui.components.SparklineChart
import com.tvpulse.sysmon.ui.components.StatusBadge
import com.tvpulse.sysmon.ui.components.TvFocusCard
import com.tvpulse.sysmon.ui.components.TvActionButton
import android.content.Intent
import android.provider.Settings
import com.tvpulse.sysmon.BlackoutActivity
import com.tvpulse.sysmon.ui.components.healthBackgroundColor
import com.tvpulse.sysmon.ui.components.healthForegroundColor
import com.tvpulse.sysmon.ui.theme.TVColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OverviewScreen(
    state: TVPulseUiState,
    onNavigate: (NavSection) -> Unit
) {
    val context = LocalContext.current
    val health = state.health
    val cpu = state.cpuAndThermal
    val mem = state.memoryAndStorage
    val display = state.displayAndDolby
    val devNet = state.deviceAndNetwork
    val apps = state.appStorage

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. System Health & Bottleneck Banner
        item(key = "health_banner") {
            val fg = healthForegroundColor(health.level)
            val bg = healthBackgroundColor(health.level)
            TvFocusCard(
                accentColor = fg,
                onClick = {
                    val target = health.alerts.firstOrNull()?.targetSection ?: NavSection.CPU_THERMAL
                    onNavigate(target)
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (health.level == HealthLevel.HEALTHY) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.Warning
                            },
                            contentDescription = health.summaryLabel,
                            tint = fg
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "System Health Score: ${health.score}/100",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TVColors.TextPrimary
                            )
                            Text(
                                text = "${devNet.manufacturer} ${devNet.model} • Android ${devNet.androidVersion} (API ${devNet.sdkInt})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TVColors.TextMuted
                            )
                        }
                    }
                    StatusBadge(
                        text = health.summaryLabel,
                        foregroundColor = fg,
                        backgroundColor = bg
                    )
                }

                if (health.alerts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        health.alerts.forEach { alert ->
                            val alertFg = healthForegroundColor(alert.severity)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "• ${alert.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = alertFg
                                    )
                                    Text(
                                        text = "  ${alert.detail}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TVColors.TextSecondary
                                    )
                                }
                                StatusBadge(
                                    text = alert.targetSection.shortTitle,
                                    foregroundColor = alertFg,
                                    backgroundColor = healthBackgroundColor(alert.severity)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "quick_controls") {
            TvFocusCard(contentPadding = 14.dp) {
                CardHeader("Quick Controls", "Common TVPulse actions")
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionButton("Speed Test", onClick = { onNavigate(NavSection.SPEED_TEST) })
                    TvActionButton("Black Screen / Audio", onClick = {
                        try { context.startActivity(Intent(context, BlackoutActivity::class.java)) } catch (_: Exception) { }
                    })
                    TvActionButton("Screensaver", onClick = {
                        val dream = Intent(Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        try {
                            if (dream.resolveActivity(context.packageManager) != null) context.startActivity(dream)
                            else context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) { }
                    })
                    TvActionButton("Phone Remote Status", onClick = { onNavigate(NavSection.CAST_REMOTE) })
                }
            }
        }

        // 2. Primary Row: CPU & Thermal + RAM
        item(key = "row_cpu_ram") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvFocusCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.CPU_THERMAL) }
                ) { isFocused ->
                    CardHeader(
                        title = "CPU & Thermals",
                        subtitle = "${cpu.coreCount} Cores • ${cpu.abis.firstOrNull() ?: "Unknown ABI"}",
                        icon = Icons.Default.Speed,
                        badge = {
                            StatusBadge(
                                text = cpu.thermalStatusLabel.substringBefore(" ("),
                                foregroundColor = healthForegroundColor(cpu.thermalStatusLevel),
                                backgroundColor = healthBackgroundColor(cpu.thermalStatusLevel)
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = cpu.overallUtilizationPercent?.let {
                            Formatters.formatPercent(it)
                        } ?: "Load: ${cpu.loadAverage1m}",
                        style = MaterialTheme.typography.displaySmall,
                        color = TVColors.CyanAccent
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SparklineChart(
                        samples = cpu.utilizationHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Uptime", Formatters.formatDuration(cpu.uptimeMillis))
                    KeyValueRow(
                        "1m / 5m Load",
                        "${cpu.loadAverage1m} / ${cpu.loadAverage5m}"
                    )
                    if (isFocused) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Press OK for per-core clocks & thermal zones",
                            style = MaterialTheme.typography.labelSmall,
                            color = TVColors.CyanAccent
                        )
                    }
                }

                TvFocusCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.RAM_STORAGE) }
                ) { isFocused ->
                    CardHeader(
                        title = "RAM & Internal Flash",
                        subtitle = if (mem.isLowMemory) "Low Memory Flag Active" else "Memory Normal",
                        icon = Icons.Default.Memory,
                        badge = {
                            StatusBadge(
                                text = Formatters.formatPercent(mem.ramUsedPercent),
                                foregroundColor = if (mem.ramUsedPercent >= 85f) TVColors.WarningRed else TVColors.CyanAccent,
                                backgroundColor = if (mem.ramUsedPercent >= 85f) TVColors.WarningRedBg else TVColors.CyanMuted
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueRow(
                        "RAM Used",
                        Formatters.formatBytesPair(mem.ramUsedBytes, mem.ramTotalBytes)
                    )
                    MetricBar(percent = mem.ramUsedPercent)
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueRow(
                        "Internal Storage",
                        Formatters.formatBytesPair(mem.internalUsedBytes, mem.internalTotalBytes)
                    )
                    MetricBar(percent = mem.internalUsedPercent)
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow(
                        "Free Flash",
                        Formatters.formatBytes(mem.internalAvailableBytes),
                        valueColor = if (mem.internalUsedPercent >= 85f) TVColors.ElevatedAmber else TVColors.HealthyGreen
                    )
                    if (isFocused) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Press OK for zRAM, swap & USB storage",
                            style = MaterialTheme.typography.labelSmall,
                            color = TVColors.CyanAccent
                        )
                    }
                }
            }
        }

        // 3. Secondary Row: Display & Dolby Vision + Network & Apps
        item(key = "row_display_net") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvFocusCard(
                    modifier = Modifier.weight(1f),
                    accentColor = TVColors.DolbyViolet,
                    onClick = { onNavigate(NavSection.DISPLAY_DOLBY) }
                ) { isFocused ->
                    val dvReady = display.dolbyVisionDisplaySupported || display.dolbyVisionDecoderSupported
                    CardHeader(
                        title = "Display & Dolby Vision",
                        subtitle = "${display.widthPx}×${display.heightPx} @ ${Formatters.formatRefreshRate(display.refreshRateHz)}",
                        icon = Icons.Default.Tv,
                        badge = {
                            StatusBadge(
                                text = if (dvReady) "DV Capable" else "SDR / HDR",
                                foregroundColor = if (dvReady) TVColors.DolbyViolet else TVColors.TextSecondary,
                                backgroundColor = if (dvReady) TVColors.DolbyVioletBg else TVColors.SurfaceElevated
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    KeyValueRow(
                        "HDR Formats",
                        display.hdrTypesSupported.ifEmpty { listOf("SDR Only") }.joinToString(", ")
                    )
                    KeyValueRow(
                        "Dolby Stream",
                        display.dolbyStreamStatus.label,
                        valueColor = when (display.dolbyStreamStatus) {
                            DolbyStreamStatus.ACTIVE_DETECTED -> TVColors.DolbyViolet
                            DolbyStreamStatus.MEDIA_ACTIVE_UNVERIFIED -> TVColors.ElevatedAmber
                            DolbyStreamStatus.IDLE -> TVColors.HealthyGreen
                            DolbyStreamStatus.NOT_SUPPORTED -> TVColors.TextMuted
                        }
                    )
                    KeyValueRow(
                        "Ambient Light",
                        if (display.ambientLight.hasSensor) {
                            display.ambientLight.lux?.let { "${it.toInt()} lux (${display.ambientLight.conditionLabel})" }
                                ?: display.ambientLight.conditionLabel
                        } else {
                            display.ambientLight.conditionLabel
                        }
                    )
                    if (isFocused) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Press OK for HDR luminance & display modes",
                            style = MaterialTheme.typography.labelSmall,
                            color = TVColors.DolbyViolet
                        )
                    }
                }

                TvFocusCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.DEVICE_NET) }
                ) { isFocused ->
                    CardHeader(
                        title = "Network & Installed Apps",
                        subtitle = devNet.connectionType,
                        icon = Icons.Default.NetworkCheck,
                        badge = {
                            StatusBadge(
                                text = if (devNet.networkValidated) "Online" else if (devNet.networkConnected) "No Internet" else "Offline",
                                foregroundColor = if (devNet.networkValidated) TVColors.HealthyGreen else TVColors.ElevatedAmber,
                                backgroundColor = if (devNet.networkValidated) TVColors.HealthyGreenBg else TVColors.ElevatedAmberBg
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    KeyValueRow(
                        "Local IPv4",
                        devNet.ipv4Addresses.firstOrNull() ?: "Unavailable"
                    )
                    KeyValueRow(
                        "SoC / Board",
                        if (devNet.socModel != "Unavailable") "${devNet.socManufacturer} ${devNet.socModel}" else devNet.board
                    )
                    KeyValueRow(
                        "Installed Apps",
                        "${apps.userAppsCount} User • ${apps.systemAppsCount} System"
                    )
                    if (isFocused) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Press OK for network, codecs & HDMI audio",
                            style = MaterialTheme.typography.labelSmall,
                            color = TVColors.CyanAccent
                        )
                    }
                }
            }
        }

        // 4. Quick Jump Cards for Apps & Storage
        item(key = "row_quick_apps") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvFocusCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.APPS) }
                ) {
                    CardHeader(
                        title = "Per-App Storage Analyzer",
                        subtitle = if (apps.hasUsageAccess) {
                            "Usage Access granted • ${Formatters.formatBytes(apps.totalReclaimableCacheBytes)} cache measured"
                        } else {
                            "Showing APK footprint (grant Usage Access for Data & Cache)"
                        },
                        icon = Icons.Default.Apps,
                        badge = {
                            StatusBadge(
                                text = "${apps.userAppsCount} User Apps",
                                foregroundColor = TVColors.CyanAccent,
                                backgroundColor = TVColors.CyanMuted
                            )
                        }
                    )
                }

                TvFocusCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(NavSection.CPU_THERMAL) }
                ) {
                    CardHeader(
                        title = "Thermal & Throttling Monitor",
                        subtitle = "${cpu.thermalZones.size} readable thermal sensors • Headroom: ${
                            cpu.thermalHeadroom?.let { String.format(Locale.US, "%.2f", it) } ?: "N/A"
                        }",
                        icon = Icons.Default.Thermostat,
                        badge = {
                            StatusBadge(
                                text = if (mem.externalVolumes.isEmpty()) "No USB" else "${mem.externalVolumes.size} Ext Drive",
                                foregroundColor = TVColors.TextSecondary,
                                backgroundColor = TVColors.SurfaceElevated
                            )
                        }
                    )
                }
            }
        }
    }
}
