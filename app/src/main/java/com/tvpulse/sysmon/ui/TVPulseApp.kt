package com.tvpulse.sysmon.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DevicesOther
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.tv.material3.DrawerValue
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.NavigationDrawer
import androidx.tv.material3.NavigationDrawerItem
import androidx.tv.material3.Text
import androidx.tv.material3.rememberDrawerState
import com.tvpulse.sysmon.model.AppFilter
import com.tvpulse.sysmon.model.AppSort
import com.tvpulse.sysmon.model.NavSection
import com.tvpulse.sysmon.model.PollingInterval
import com.tvpulse.sysmon.model.TVPulseUiState
import com.tvpulse.sysmon.telemetry.Formatters
import com.tvpulse.sysmon.ui.components.StatusBadge
import com.tvpulse.sysmon.ui.components.TvActionButton
import com.tvpulse.sysmon.ui.components.TvSelectablePill
import com.tvpulse.sysmon.ui.screens.AppsScreen
import com.tvpulse.sysmon.ui.screens.CpuThermalScreen
import com.tvpulse.sysmon.ui.screens.DeviceNetScreen
import com.tvpulse.sysmon.ui.screens.DisplayDolbyScreen
import com.tvpulse.sysmon.ui.screens.OverviewScreen
import com.tvpulse.sysmon.ui.screens.RamStorageScreen
import com.tvpulse.sysmon.ui.screens.SpeedTestScreen
import com.tvpulse.sysmon.ui.screens.KeyRemapperScreen
import com.tvpulse.sysmon.ui.screens.CastRemoteScreen
import com.tvpulse.sysmon.ui.theme.TVColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TVPulseApp(
    state: TVPulseUiState,
    onSelectSection: (NavSection) -> Unit,
    onSelectPollingInterval: (PollingInterval) -> Unit,
    onTogglePollingPaused: () -> Unit,
    onRefreshNow: () -> Unit,
    onSelectAppFilter: (AppFilter) -> Unit,
    onSelectAppSort: (AppSort) -> Unit,
    onRefreshApps: () -> Unit,
    onStartSpeedTest: () -> Unit,
    onCancelSpeedTest: () -> Unit
) {
    BackHandler(enabled = state.selectedSection != NavSection.OVERVIEW) {
        onSelectSection(NavSection.OVERVIEW)
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    NavigationDrawer(
        drawerState = drawerState,
        modifier = Modifier
            .fillMaxSize()
            .background(TVColors.Background),
        drawerContent = { drawerValue ->
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(TVColors.Surface)
                    .padding(horizontal = 12.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = "TVPulse",
                        tint = TVColors.CyanAccent,
                        modifier = Modifier.size(26.dp)
                    )
                    if (drawerValue == DrawerValue.Open) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "TVPulse",
                                style = MaterialTheme.typography.titleLarge,
                                color = TVColors.TextPrimary
                            )
                            Text(
                                text = "Hardware Monitor",
                                style = MaterialTheme.typography.labelSmall,
                                color = TVColors.TextMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                NavSection.entries.forEach { section ->
                    NavigationDrawerItem(
                        selected = state.selectedSection == section,
                        onClick = { onSelectSection(section) },
                        leadingContent = {
                            Icon(
                                imageVector = sectionIcon(section),
                                contentDescription = section.title,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    ) {
                        Text(
                            text = section.shortTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (drawerValue == DrawerValue.Open) {
                    Text(
                        text = "D-Pad: Navigate • OK: Inspect • Back: Overview",
                        style = MaterialTheme.typography.labelSmall,
                        color = TVColors.TextMuted,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TVColors.Background)
                .padding(horizontal = 28.dp, vertical = 20.dp)
        ) {
            TopTelemetryBar(
                state = state,
                onSelectPollingInterval = onSelectPollingInterval,
                onTogglePollingPaused = onTogglePollingPaused,
                onRefreshNow = onRefreshNow
            )

            Spacer(modifier = Modifier.height(18.dp))

            Box(modifier = Modifier.weight(1f)) {
                Crossfade(targetState = state.selectedSection, label = "TVPulseSection") { section ->
                when (section) {
                    NavSection.OVERVIEW -> OverviewScreen(
                        state = state,
                        onNavigate = onSelectSection
                    )
                    NavSection.CPU_THERMAL -> CpuThermalScreen(
                        state = state.cpuAndThermal
                    )
                    NavSection.RAM_STORAGE -> RamStorageScreen(
                        state = state.memoryAndStorage
                    )
                    NavSection.DISPLAY_DOLBY -> DisplayDolbyScreen(
                        state = state.displayAndDolby
                    )
                    NavSection.APPS -> AppsScreen(
                        state = state.appStorage,
                        onSelectFilter = onSelectAppFilter,
                        onSelectSort = onSelectAppSort,
                        onRefreshApps = onRefreshApps
                    )
                    NavSection.DEVICE_NET -> DeviceNetScreen(
                        state = state.deviceAndNetwork
                    )
                    NavSection.SPEED_TEST -> SpeedTestScreen(
                        state = state.speedTest,
                        onStart = onStartSpeedTest,
                        onCancel = onCancelSpeedTest
                    )
                    NavSection.KEY_REMAPPER -> KeyRemapperScreen()
                    NavSection.CAST_REMOTE -> CastRemoteScreen(state.deviceAndNetwork)
                }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TopTelemetryBar(
    state: TVPulseUiState,
    onSelectPollingInterval: (PollingInterval) -> Unit,
    onTogglePollingPaused: () -> Unit,
    onRefreshNow: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = state.selectedSection.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = TVColors.TextPrimary
                )
                StatusBadge(
                    text = if (state.isPollingPaused) {
                        "PAUSED"
                    } else {
                        "LIVE • ${state.pollingInterval.label}"
                    },
                    foregroundColor = if (state.isPollingPaused) TVColors.ElevatedAmber else TVColors.HealthyGreen,
                    backgroundColor = if (state.isPollingPaused) TVColors.ElevatedAmberBg else TVColors.HealthyGreenBg
                )
            }
            Text(
                text = "Last sample: ${Formatters.formatTimestamp(state.lastUpdatedEpochMs)} • ${state.deviceAndNetwork.manufacturer} ${state.deviceAndNetwork.model}",
                style = MaterialTheme.typography.bodySmall,
                color = TVColors.TextMuted
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PollingInterval.entries.forEach { interval ->
                TvSelectablePill(
                    label = interval.label,
                    selected = !state.isPollingPaused && state.pollingInterval == interval,
                    onClick = { onSelectPollingInterval(interval) }
                )
            }

            TvActionButton(
                label = if (state.isPollingPaused) "Resume" else "Pause",
                icon = if (state.isPollingPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                onClick = onTogglePollingPaused
            )

            TvActionButton(
                label = "Refresh Now",
                icon = Icons.Default.Refresh,
                onClick = onRefreshNow
            )
        }
    }
}

private fun sectionIcon(section: NavSection): ImageVector {
    return when (section) {
        NavSection.OVERVIEW -> Icons.Default.Dashboard
        NavSection.CPU_THERMAL -> Icons.Default.Speed
        NavSection.RAM_STORAGE -> Icons.Default.Memory
        NavSection.DISPLAY_DOLBY -> Icons.Default.Tv
        NavSection.APPS -> Icons.Default.Apps
        NavSection.DEVICE_NET -> Icons.Default.DevicesOther
        NavSection.SPEED_TEST -> Icons.Default.Speed
        NavSection.KEY_REMAPPER -> Icons.Default.Tv
        NavSection.CAST_REMOTE -> Icons.Default.DevicesOther
    }
}
