package com.tvpulse.sysmon.ui.screens

import android.content.Intent
import com.tvpulse.sysmon.BlackoutActivity
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpulse.sysmon.model.DeviceAndNetworkState
import com.tvpulse.sysmon.model.SpeedTestState
import com.tvpulse.sysmon.ui.components.CardHeader
import com.tvpulse.sysmon.ui.components.MetricBar
import com.tvpulse.sysmon.ui.components.TvActionButton
import com.tvpulse.sysmon.ui.components.TvFocusCard
import com.tvpulse.sysmon.ui.theme.TVColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SpeedTestScreen(state: SpeedTestState, onStart: () -> Unit, onCancel: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TvFocusCard {
            CardHeader("Internet Speed Test", "Bounded test uses a public test endpoint; up to 4.5 MiB per run")
            Spacer(Modifier.height(12.dp))
            Text(state.phase, style = MaterialTheme.typography.titleMedium, color = TVColors.CyanAccent)
            state.downloadMbps?.let { Text("Download  ${"%.2f".format(it)} Mbps", color = TVColors.TextPrimary) }
            state.uploadMbps?.let { Text("Upload  ${"%.2f".format(it)} Mbps", color = TVColors.TextPrimary) }
            if (state.downloadMbps != null) MetricBar((state.downloadMbps.toFloat() * 2f).coerceIn(0f, 100f))
            state.latencyMs?.let { Text("Latency  ${it} ms     Jitter  ${state.jitterMs ?: 0} ms", color = TVColors.TextSecondary) }
            state.error?.let { Text(it, color = TVColors.WarningRed) }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvActionButton(if (state.running) "Testing…" else "Start / Test Again", onClick = onStart)
                if (state.running) TvActionButton("Cancel", onClick = onCancel, accentColor = TVColors.WarningRed)
            }
        }
        TvFocusCard {
            Text("Results depend on the selected public endpoint, Wi-Fi conditions, and ISP routing. A failed or timed-out request is reported as unavailable; no test is run automatically.", color = TVColors.TextSecondary)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KeyRemapperScreen() {
    val context = LocalContext.current
    var status by remember { mutableStateOf("In-app key interception only") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TvFocusCard {
            CardHeader("Remote Key Remapper", "Android TV restricts global key interception for ordinary apps")
            Spacer(Modifier.height(10.dp))
            Text("Android does not let a regular app capture arbitrary remote keys across other apps. TVPulse does not claim system-wide remapping. Accessibility services can receive selected keys only when enabled by the user and OEM firmware; power and vendor keys may be intercepted before apps.", color = TVColors.TextSecondary)
            Spacer(Modifier.height(10.dp))
            TvActionButton("Open Accessibility Settings", onClick = {
                status = launchFirst(context, listOf(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)), "Accessibility settings are not available on this firmware.")
            })
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvActionButton("Black Screen / Audio Mode", onClick = {
                    try {
                        context.startActivity(Intent(context, BlackoutActivity::class.java))
                        status = "Black overlay active; any remote key exits. Panel power-off is OEM controlled."
                    } catch (_: Exception) {
                        status = "Blackout mode could not be opened on this device."
                    }
                })
                TvActionButton("Screensaver Settings", onClick = {
                    status = launchFirst(context, listOf(Intent(Settings.ACTION_DREAM_SETTINGS), Intent(Settings.ACTION_SETTINGS)), "Screensaver settings are not exposed by this TV.")
                })
            }
            Spacer(Modifier.height(8.dp))
            Text(status, color = TVColors.CyanAccent)
        }
        TvFocusCard {
            Text("Available in-app actions", style = MaterialTheme.typography.titleMedium, color = TVColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text("Use the TVPulse navigation rail for diagnostics. Screenshot capture, global key injection, and arbitrary app control require OS privileges that this app does not have by default.", color = TVColors.TextSecondary)
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CastRemoteScreen(network: DeviceAndNetworkState) {
    val context = LocalContext.current
    var status by remember { mutableStateOf("System receiver APIs vary by manufacturer") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TvFocusCard {
            CardHeader("Cast & Screen Mirroring", "TVPulse can open vendor settings but cannot inspect private receiver state")
            Spacer(Modifier.height(10.dp))
            Text("Network: ${if (network.networkConnected) network.connectionType else "Offline"}", color = TVColors.TextPrimary)
            Text("Local address: ${network.ipv4Addresses.firstOrNull() ?: "Unavailable"}", color = TVColors.TextSecondary)
            Text("Open Cast or Wireless Display settings, then choose this TV from your phone's Cast or screen-mirroring menu. Receiver availability depends on TV certification and firmware.", color = TVColors.TextSecondary)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvActionButton("Cast Settings", onClick = { status = launchFirst(context, listOf(Intent("android.settings.CAST_SETTINGS"), Intent(Settings.ACTION_SETTINGS)), "Cast settings are not exposed by this TV.") })
                TvActionButton("Wireless Display", onClick = { status = launchFirst(context, listOf(Intent("android.settings.WIFI_DISPLAY_SETTINGS"), Intent(Settings.ACTION_SETTINGS)), "Wireless display settings are not exposed by this TV.") })
            }
            Spacer(Modifier.height(8.dp))
            Text(status, color = TVColors.CyanAccent)
        }
        TvFocusCard {
            CardHeader("Phone Remote", "Local web controller is unavailable")
            Spacer(Modifier.height(8.dp))
            Text("No phone-control server is running. Exposing a LAN control server would require an explicit pairing and authentication flow; this build does not expose unauthenticated remote commands.", color = TVColors.TextSecondary)
        }
    }
}

private fun launchFirst(context: android.content.Context, candidates: List<Intent>, failure: String): String {
    for (intent in candidates) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return "Opened system settings."
            }
        } catch (_: Exception) {
            // Continue to the next OEM-supported settings activity.
        }
    }
    return failure
}
