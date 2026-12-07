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
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.HdrOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpulse.sysmon.model.DisplayAndDolbyState
import com.tvpulse.sysmon.model.DolbyStreamStatus
import com.tvpulse.sysmon.telemetry.Formatters
import com.tvpulse.sysmon.ui.components.CardHeader
import com.tvpulse.sysmon.ui.components.KeyValueRow
import com.tvpulse.sysmon.ui.components.MetricBar
import com.tvpulse.sysmon.ui.components.StatusBadge
import com.tvpulse.sysmon.ui.components.TvFocusCard
import com.tvpulse.sysmon.ui.theme.TVColors
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DisplayDolbyScreen(state: DisplayAndDolbyState) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Active Display + HDR Capabilities
        item(key = "display_hdr_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvFocusCard(modifier = Modifier.weight(1f)) {
                    CardHeader(
                        title = "Active Display Mode",
                        subtitle = "HDMI / Panel Timing & Color Space",
                        icon = Icons.Default.Tv,
                        badge = {
                            StatusBadge(
                                text = Formatters.formatRefreshRate(state.refreshRateHz),
                                foregroundColor = TVColors.CyanAccent,
                                backgroundColor = TVColors.CyanMuted
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "${state.widthPx} × ${state.heightPx}",
                        style = MaterialTheme.typography.displaySmall,
                        color = TVColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    KeyValueRow("Refresh Rate", Formatters.formatRefreshRate(state.refreshRateHz))
                    KeyValueRow("UI Density", "${state.densityDpi} dpi")
                    KeyValueRow("Wide Color Gamut", if (state.isWideColorGamut) "Supported" else "Standard sRGB")
                    state.hdrSdrRatio?.let { ratio ->
                        KeyValueRow("Current HDR/SDR Ratio", String.format(Locale.US, "%.2fx", ratio), TVColors.DolbyViolet)
                    }
                }

                TvFocusCard(
                    modifier = Modifier.weight(1f),
                    accentColor = TVColors.DolbyViolet
                ) {
                    CardHeader(
                        title = "HDR Capabilities (EDID)",
                        subtitle = "Reported by connected TV / Display",
                        icon = Icons.Default.HdrOn,
                        badge = {
                            StatusBadge(
                                text = if (state.hdrTypesSupported.isNotEmpty()) {
                                    "${state.hdrTypesSupported.size} Formats"
                                } else {
                                    "SDR Only"
                                },
                                foregroundColor = if (state.hdrTypesSupported.isNotEmpty()) TVColors.DolbyViolet else TVColors.TextMuted,
                                backgroundColor = if (state.hdrTypesSupported.isNotEmpty()) TVColors.DolbyVioletBg else TVColors.SurfaceElevated
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val types = state.hdrTypesSupported.ifEmpty { listOf("No HDR Types Reported") }
                        types.forEach { hdr ->
                            val isDv = hdr.contains("Dolby", ignoreCase = true)
                            StatusBadge(
                                text = hdr,
                                foregroundColor = if (isDv) TVColors.DolbyViolet else TVColors.CyanAccent,
                                backgroundColor = if (isDv) TVColors.DolbyVioletBg else TVColors.CyanMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueRow(
                        "Peak Luminance",
                        state.maxLuminanceNits?.let { "${it.toInt()} nits" } ?: "Not advertised"
                    )
                    KeyValueRow(
                        "Max Frame Avg Luminance",
                        state.maxAvgLuminanceNits?.let { "${it.toInt()} nits" } ?: "Not advertised"
                    )
                    KeyValueRow(
                        "Min Luminance",
                        state.minLuminanceNits?.let { String.format(Locale.US, "%.4f nits", it) } ?: "Not advertised"
                    )
                }
            }
        }

        // 2. Dolby Vision Capability vs Active Stream Card
        item(key = "dolby_vision_detail") {
            val streamColor = when (state.dolbyStreamStatus) {
                DolbyStreamStatus.ACTIVE_DETECTED -> TVColors.DolbyViolet
                DolbyStreamStatus.MEDIA_ACTIVE_UNVERIFIED -> TVColors.ElevatedAmber
                DolbyStreamStatus.IDLE -> TVColors.HealthyGreen
                DolbyStreamStatus.NOT_SUPPORTED -> TVColors.TextMuted
            }
            val streamBg = when (state.dolbyStreamStatus) {
                DolbyStreamStatus.ACTIVE_DETECTED -> TVColors.DolbyVioletBg
                DolbyStreamStatus.MEDIA_ACTIVE_UNVERIFIED -> TVColors.ElevatedAmberBg
                DolbyStreamStatus.IDLE -> TVColors.HealthyGreenBg
                DolbyStreamStatus.NOT_SUPPORTED -> TVColors.SurfaceElevated
            }

            TvFocusCard(accentColor = TVColors.DolbyViolet) {
                CardHeader(
                    title = "Dolby Vision Support & Stream Diagnostics",
                    subtitle = "Distinguishes hardware/EDID capability from live playback state",
                    icon = Icons.Default.Movie,
                    badge = {
                        StatusBadge(
                            text = state.dolbyStreamStatus.label,
                            foregroundColor = streamColor,
                            backgroundColor = streamBg
                        )
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
                KeyValueRow(
                    label = "Display / EDID Capability",
                    value = if (state.dolbyVisionDisplaySupported) "Supported by Display" else "Not reported by Display",
                    valueColor = if (state.dolbyVisionDisplaySupported) TVColors.HealthyGreen else TVColors.TextMuted
                )
                KeyValueRow(
                    label = "MediaCodec Decoder Support",
                    value = if (state.dolbyVisionDecoderSupported) {
                        "Supported (${state.dolbyVisionDecoders.joinToString(", ")})"
                    } else {
                        "No video/dolby-vision decoder exposed"
                    },
                    valueColor = if (state.dolbyVisionDecoderSupported) TVColors.HealthyGreen else TVColors.TextMuted
                )
                KeyValueRow(
                    label = "Active Stream Status",
                    value = state.dolbyStreamStatus.label,
                    valueColor = streamColor
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.dolbyStreamDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TVColors.TextSecondary
                )
            }
        }

        // 3. System Brightness & Ambient Light Sensor
        item(key = "brightness_ambient_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TvFocusCard(modifier = Modifier.weight(1f)) {
                    CardHeader(
                        title = "System Brightness",
                        subtitle = "Settings.System.SCREEN_BRIGHTNESS",
                        icon = Icons.Default.Brightness6,
                        badge = {
                            StatusBadge(
                                text = state.systemBrightnessPercent?.let { "$it%" } ?: "External",
                                foregroundColor = TVColors.CyanAccent,
                                backgroundColor = TVColors.CyanMuted
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (state.systemBrightnessPercent != null) {
                        MetricBar(
                            percent = state.systemBrightnessPercent.toFloat(),
                            barColor = TVColors.CyanAccent
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        KeyValueRow("Brightness Level", "${state.systemBrightnessPercent}% (${state.systemBrightnessRaw ?: 0}/255)")
                    } else {
                        KeyValueRow("Brightness Level", "Controlled by TV Panel / HDMI-CEC")
                    }
                    KeyValueRow("Brightness Mode", state.brightnessMode)
                }

                TvFocusCard(modifier = Modifier.weight(1f)) {
                    val light = state.ambientLight
                    CardHeader(
                        title = "Ambient Light Sensor",
                        subtitle = "Sensor.TYPE_LIGHT live telemetry",
                        icon = Icons.Default.LightMode,
                        badge = {
                            StatusBadge(
                                text = if (light.hasSensor) {
                                    light.lux?.let { "${it.toInt()} lux" } ?: "Reading"
                                } else {
                                    "Absent"
                                },
                                foregroundColor = if (light.hasSensor) TVColors.HealthyGreen else TVColors.TextMuted,
                                backgroundColor = if (light.hasSensor) TVColors.HealthyGreenBg else TVColors.SurfaceElevated
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    KeyValueRow(
                        label = "Hardware Sensor",
                        value = if (light.hasSensor) "Present (TYPE_LIGHT)" else "No ambient light sensor on TV"
                    )
                    KeyValueRow(
                        label = "Lighting Condition",
                        value = light.conditionLabel
                    )
                }
            }
        }

        // 4. Supported Display Modes
        item(key = "supported_modes") {
            TvFocusCard {
                CardHeader(
                    title = "Supported Display Modes (${state.supportedModes.size})",
                    subtitle = "Available HDMI output resolutions & frame rates for frame-rate matching",
                    icon = Icons.Default.Tv
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (state.supportedModes.isEmpty()) {
                    Text(
                        text = "No additional display modes advertised by the display manager.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TVColors.TextMuted
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.supportedModes.forEach { mode ->
                            val label = "${mode.width}×${mode.height} @ ${Formatters.formatRefreshRate(mode.refreshRate)}"
                            StatusBadge(
                                text = if (mode.isCurrent) "$label • ACTIVE" else label,
                                foregroundColor = if (mode.isCurrent) TVColors.CyanAccent else TVColors.TextSecondary,
                                backgroundColor = if (mode.isCurrent) TVColors.CyanMuted else TVColors.SurfaceElevated
                            )
                        }
                    }
                }
            }
        }
    }
}
