package com.tvpulse.sysmon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Usb
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpulse.sysmon.model.MemoryAndStorageState
import com.tvpulse.sysmon.telemetry.Formatters
import com.tvpulse.sysmon.ui.components.CardHeader
import com.tvpulse.sysmon.ui.components.KeyValueRow
import com.tvpulse.sysmon.ui.components.MetricBar
import com.tvpulse.sysmon.ui.components.StatusBadge
import com.tvpulse.sysmon.ui.components.TvFocusCard
import com.tvpulse.sysmon.ui.theme.TVColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun RamStorageScreen(state: MemoryAndStorageState) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. RAM & Internal Storage Side-by-Side
        item(key = "ram_internal_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvFocusCard(modifier = Modifier.weight(1f)) {
                    CardHeader(
                        title = "System RAM",
                        subtitle = if (state.isLowMemory) "System Low-Memory Triggered" else "ActivityManager.MemoryInfo",
                        icon = Icons.Default.Memory,
                        badge = {
                            StatusBadge(
                                text = Formatters.formatPercent(state.ramUsedPercent),
                                foregroundColor = if (state.isLowMemory || state.ramUsedPercent >= 88f) {
                                    TVColors.WarningRed
                                } else {
                                    TVColors.CyanAccent
                                },
                                backgroundColor = if (state.isLowMemory || state.ramUsedPercent >= 88f) {
                                    TVColors.WarningRedBg
                                } else {
                                    TVColors.CyanMuted
                                }
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = Formatters.formatBytesPair(state.ramUsedBytes, state.ramTotalBytes),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TVColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MetricBar(percent = state.ramUsedPercent, height = 12.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueRow("Total RAM", Formatters.formatBytes(state.ramTotalBytes))
                    KeyValueRow("Used RAM", Formatters.formatBytes(state.ramUsedBytes))
                    KeyValueRow("Available RAM", Formatters.formatBytes(state.ramAvailableBytes), TVColors.HealthyGreen)
                    KeyValueRow("Low-Memory Threshold", Formatters.formatBytes(state.lowMemoryThresholdBytes))
                    KeyValueRow("Low-Memory State", if (state.isLowMemory) "ACTIVE (Low)" else "Normal")
                    state.cachedBytes?.let { KeyValueRow("Page Cache", Formatters.formatBytes(it)) }
                    state.buffersBytes?.let { KeyValueRow("Kernel Buffers", Formatters.formatBytes(it)) }
                    if (state.swapTotalBytes != null && state.swapTotalBytes > 0L) {
                        val swapUsed = (state.swapTotalBytes - (state.swapFreeBytes ?: 0L)).coerceAtLeast(0L)
                        KeyValueRow(
                            "zRAM / Swap Used",
                            Formatters.formatBytesPair(swapUsed, state.swapTotalBytes)
                        )
                    }
                }

                TvFocusCard(modifier = Modifier.weight(1f)) {
                    CardHeader(
                        title = "Internal Flash Storage",
                        subtitle = "/data partition (apps, cache, downloads)",
                        icon = Icons.Default.SdStorage,
                        badge = {
                            StatusBadge(
                                text = Formatters.formatPercent(state.internalUsedPercent),
                                foregroundColor = if (state.internalUsedPercent >= 85f) {
                                    TVColors.WarningRed
                                } else {
                                    TVColors.HealthyGreen
                                },
                                backgroundColor = if (state.internalUsedPercent >= 85f) {
                                    TVColors.WarningRedBg
                                } else {
                                    TVColors.HealthyGreenBg
                                }
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = Formatters.formatBytesPair(state.internalUsedBytes, state.internalTotalBytes),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TVColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MetricBar(percent = state.internalUsedPercent, height = 12.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueRow("Total Capacity", Formatters.formatBytes(state.internalTotalBytes))
                    KeyValueRow("Used Space", Formatters.formatBytes(state.internalUsedBytes))
                    KeyValueRow("Available to Apps", Formatters.formatBytes(state.internalAvailableBytes), TVColors.HealthyGreen)
                    KeyValueRow("Total Free Blocks", Formatters.formatBytes(state.internalFreeBytes))
                }
            }
        }

        // 2. External / USB / Adoptable Storage
        item(key = "external_header") {
            TvFocusCard {
                CardHeader(
                    title = "External, USB & Adoptable Storage",
                    subtitle = "Detected via Android StorageManager & mounted volumes",
                    icon = Icons.Default.Usb,
                    badge = {
                        StatusBadge(
                            text = "${state.externalVolumes.size} Mounted",
                            foregroundColor = if (state.externalVolumes.isNotEmpty()) TVColors.CyanAccent else TVColors.TextMuted,
                            backgroundColor = if (state.externalVolumes.isNotEmpty()) TVColors.CyanMuted else TVColors.SurfaceElevated
                        )
                    }
                )
                if (state.externalVolumes.isEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "No external USB flash drive, SD card, or adoptable storage volume is currently mounted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TVColors.TextMuted
                    )
                }
            }
        }

        items(
            items = state.externalVolumes,
            key = { vol -> vol.path ?: vol.name }
        ) { volume ->
            TvFocusCard {
                CardHeader(
                    title = volume.name,
                    subtitle = "${volume.path ?: "Path hidden by scoped storage"} • State: ${volume.state}",
                    icon = Icons.Default.Usb,
                    badge = {
                        StatusBadge(
                            text = if (volume.isRemovable) "Removable USB" else "Adoptable / Ext",
                            foregroundColor = TVColors.CyanAccent,
                            backgroundColor = TVColors.CyanMuted
                        )
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (volume.totalBytes > 0L) {
                    KeyValueRow("Usage", Formatters.formatBytesPair(volume.usedBytes, volume.totalBytes))
                    MetricBar(percent = volume.usedPercent, height = 10.dp)
                    Spacer(modifier = Modifier.height(8.dp))
                    KeyValueRow("Free Space", Formatters.formatBytes(volume.freeBytes), TVColors.HealthyGreen)
                } else {
                    Text(
                        text = "Volume mounted, but byte-level StatFs access is restricted or unformatted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TVColors.TextMuted
                    )
                }
            }
        }
    }
}
