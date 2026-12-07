package com.tvpulse.sysmon.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.DeviceHub
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpulse.sysmon.model.DeviceAndNetworkState
import com.tvpulse.sysmon.ui.components.CardHeader
import com.tvpulse.sysmon.ui.components.KeyValueRow
import com.tvpulse.sysmon.ui.components.StatusBadge
import com.tvpulse.sysmon.ui.components.TvFocusCard
import com.tvpulse.sysmon.ui.theme.TVColors
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeviceNetScreen(state: DeviceAndNetworkState) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Device & OS Identity
        item(key = "device_os_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvFocusCard(modifier = Modifier.weight(1f)) {
                    CardHeader(
                        title = "Device & SoC Identity",
                        subtitle = if (state.isGoogleTv) "Google TV Platform" else if (state.isLeanbackDevice) "Android TV Leanback" else "Android Device",
                        icon = Icons.Default.DeviceHub,
                        badge = {
                            StatusBadge(
                                text = if (state.isGoogleTv) "Google TV" else if (state.isLeanbackDevice) "Android TV" else "Generic",
                                foregroundColor = TVColors.CyanAccent,
                                backgroundColor = TVColors.CyanMuted
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    KeyValueRow("Model", "${state.manufacturer} ${state.model}")
                    KeyValueRow("Brand / Product", "${state.brand} / ${state.product}")
                    KeyValueRow("Device / Board", "${state.device} / ${state.board}")
                    KeyValueRow("Hardware", state.hardware)
                    KeyValueRow("SoC Manufacturer", state.socManufacturer)
                    KeyValueRow("SoC Model", state.socModel)
                }

                TvFocusCard(modifier = Modifier.weight(1f)) {
                    CardHeader(
                        title = "Android OS & Kernel",
                        subtitle = "Platform build & security patch level",
                        icon = Icons.Default.SystemUpdate,
                        badge = {
                            StatusBadge(
                                text = "API ${state.sdkInt}",
                                foregroundColor = TVColors.HealthyGreen,
                                backgroundColor = TVColors.HealthyGreenBg
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    KeyValueRow("Android Version", "${state.androidVersion} (SDK ${state.sdkInt})")
                    KeyValueRow("Security Patch", state.securityPatch)
                    KeyValueRow("Build Display", state.buildDisplay)
                    KeyValueRow("Kernel Version", state.kernelVersion)
                    KeyValueRow("Bootloader", state.bootloader)
                    KeyValueRow("Build Fingerprint", state.fingerprint)
                }
            }
        }

        // 2. Network & Connectivity Diagnostics
        item(key = "network_diagnostics") {
            TvFocusCard {
                CardHeader(
                    title = "Network & Connectivity Diagnostics",
                    subtitle = state.interfaceName?.let { "Active Interface: $it" } ?: "Network Stack",
                    icon = Icons.Default.NetworkCheck,
                    badge = {
                        StatusBadge(
                            text = when {
                                state.networkValidated -> "${state.connectionType} • Validated"
                                state.networkConnected -> "${state.connectionType} • No Internet"
                                else -> "Disconnected"
                            },
                            foregroundColor = if (state.networkValidated) TVColors.HealthyGreen else TVColors.ElevatedAmber,
                            backgroundColor = if (state.networkValidated) TVColors.HealthyGreenBg else TVColors.ElevatedAmberBg
                        )
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                KeyValueRow("Connection Type", state.connectionType)
                KeyValueRow(
                    "Local IPv4",
                    state.ipv4Addresses.ifEmpty { listOf("None") }.joinToString(", ")
                )
                KeyValueRow(
                    "IPv6",
                    state.ipv6Addresses.ifEmpty { listOf("None") }.joinToString(", ")
                )
                KeyValueRow(
                    "DNS Servers",
                    state.dnsServers.ifEmpty { listOf("None reported") }.joinToString(", ")
                )
                if (state.downstreamKbps != null || state.upstreamKbps != null) {
                    val downMbps = state.downstreamKbps?.let { String.format(Locale.US, "%.1f Mbps", it / 1000f) } ?: "N/A"
                    val upMbps = state.upstreamKbps?.let { String.format(Locale.US, "%.1f Mbps", it / 1000f) } ?: "N/A"
                    KeyValueRow("Estimated Bandwidth", "↓ $downMbps  /  ↑ $upMbps")
                }
                if (state.wifiLinkSpeedMbps != null || state.wifiRssiDbm != null || state.wifiFrequencyMhz != null) {
                    KeyValueRow(
                        "Wi-Fi Link Speed",
                        state.wifiLinkSpeedMbps?.let { "$it Mbps" } ?: "Unavailable"
                    )
                    KeyValueRow(
                        "Wi-Fi Signal",
                        state.wifiSignalQuality ?: "Unavailable"
                    )
                    KeyValueRow(
                        "Wi-Fi Band / Freq",
                        state.wifiFrequencyMhz?.let { freq ->
                            val band = when {
                                freq >= 5900 -> "6 GHz"
                                freq >= 4900 -> "5 GHz"
                                else -> "2.4 GHz"
                            }
                            "$freq MHz ($band)"
                        } ?: "Unavailable"
                    )
                }
            }
        }

        // 3. Audio Outputs & Video Decoders
        item(key = "media_audio_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvFocusCard(modifier = Modifier.weight(1f)) {
                    CardHeader(
                        title = "Audio Outputs & Passthrough",
                        subtitle = "HDMI / ARC / eARC / Optical / Bluetooth encodings",
                        icon = Icons.Default.Audiotrack
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (state.audioOutputs.isEmpty()) {
                        Text(
                            text = "No active audio output devices reported.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TVColors.TextMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            state.audioOutputs.forEach { output ->
                                Column {
                                    Text(
                                        text = "${output.typeLabel} — ${output.name}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TVColors.CyanAccent
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val encs = output.encodings.ifEmpty { listOf("Standard PCM") }
                                        encs.forEach { enc ->
                                            StatusBadge(
                                                text = enc,
                                                foregroundColor = TVColors.TextSecondary,
                                                backgroundColor = TVColors.SurfaceElevated
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                TvFocusCard(modifier = Modifier.weight(1f)) {
                    CardHeader(
                        title = "Key Video Decoders",
                        subtitle = "AV1 / HEVC / Dolby Vision / VP9 / H.264",
                        icon = Icons.Default.Videocam
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (state.videoDecoders.isEmpty()) {
                        Text(
                            text = "No decoders returned by MediaCodecList.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TVColors.TextMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.videoDecoders.forEach { codec ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${codec.mimeType} • ${codec.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TVColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusBadge(
                                        text = if (codec.isHardware) "HW" else "SW",
                                        foregroundColor = if (codec.isHardware) TVColors.HealthyGreen else TVColors.TextMuted,
                                        backgroundColor = if (codec.isHardware) TVColors.HealthyGreenBg else TVColors.SurfaceElevated
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
