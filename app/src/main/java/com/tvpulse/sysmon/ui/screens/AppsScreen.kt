package com.tvpulse.sysmon.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.tvpulse.sysmon.model.AppFilter
import com.tvpulse.sysmon.model.AppSort
import com.tvpulse.sysmon.model.AppStorageEntry
import com.tvpulse.sysmon.model.AppStorageState
import com.tvpulse.sysmon.telemetry.Formatters
import com.tvpulse.sysmon.ui.components.CardHeader
import com.tvpulse.sysmon.ui.components.StatusBadge
import com.tvpulse.sysmon.ui.components.TvActionButton
import com.tvpulse.sysmon.ui.components.TvFocusCard
import com.tvpulse.sysmon.ui.components.TvSelectablePill
import com.tvpulse.sysmon.ui.theme.TVColors

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(
    state: AppStorageState,
    onSelectFilter: (AppFilter) -> Unit,
    onSelectSort: (AppSort) -> Unit,
    onRefreshApps: () -> Unit
) {
    val context = LocalContext.current
    var settingsLaunchFeedback by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Controls: Filter + Sort + Refresh
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppFilter.entries.forEach { filter ->
                val countSuffix = when (filter) {
                    AppFilter.USER_SIDELOADED -> " (${state.userAppsCount})"
                    AppFilter.SYSTEM -> " (${state.systemAppsCount})"
                    AppFilter.ALL -> " (${state.allApps.size})"
                }
                TvSelectablePill(
                    label = filter.label + countSuffix,
                    selected = state.filter == filter,
                    onClick = { onSelectFilter(filter) }
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            AppSort.entries.forEach { sort ->
                TvSelectablePill(
                    label = sort.label,
                    selected = state.sort == sort,
                    onClick = { onSelectSort(sort) }
                )
            }

            TvActionButton(
                label = if (state.isLoading) "Scanning..." else "Rescan",
                icon = Icons.Default.Refresh,
                onClick = onRefreshApps
            )
        }

        // Usage Access / Summary Banner
        TvFocusCard(
            accentColor = if (state.hasUsageAccess) TVColors.HealthyGreen else TVColors.ElevatedAmber,
            contentPadding = 14.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.hasUsageAccess) {
                            "StorageStatsManager Active • ${Formatters.formatBytes(state.totalMeasuredBytes)} total (${Formatters.formatBytes(state.totalReclaimableCacheBytes)} cache)"
                        } else {
                            "Usage Access Not Granted — Showing APK Sizes Only"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = if (state.hasUsageAccess) TVColors.HealthyGreen else TVColors.ElevatedAmber
                    )
                    Text(
                        text = if (state.hasUsageAccess) {
                            "Showing APK/code, app data, cache, and total footprint across ${state.visibleApps.size} apps."
                        } else {
                            "Android restricts per-app Data & Cache breakdown without Usage Access. Grant it in TV Settings or via ADB: adb shell appops set ${context.packageName} GET_USAGE_STATS allow"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TVColors.TextSecondary
                    )
                    settingsLaunchFeedback?.let { msg ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = TVColors.WarningRed
                        )
                    }
                }

                if (!state.hasUsageAccess) {
                    Spacer(modifier = Modifier.width(12.dp))
                    TvActionButton(
                        label = "Usage Access",
                        icon = Icons.Default.LockOpen,
                        accentColor = TVColors.ElevatedAmber,
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                                settingsLaunchFeedback = null
                            } catch (_: Throwable) {
                                settingsLaunchFeedback =
                                    "This Google TV firmware hides Usage Access Settings UI. Use ADB command above to unlock Data/Cache stats."
                            }
                        }
                    )
                }
            }
        }

        state.errorMessage?.let { err ->
            TvFocusCard(accentColor = TVColors.WarningRed, contentPadding = 14.dp) {
                Text(text = err, style = MaterialTheme.typography.bodyMedium, color = TVColors.WarningRed)
            }
        }

        // Scrollable App List (D-pad focusable rows for smooth scrolling without focus loss)
        if (state.isLoading && state.visibleApps.isEmpty()) {
            TvFocusCard {
                CardHeader(
                    title = "Scanning Installed TV Applications...",
                    subtitle = "Querying PackageManager and StorageStatsManager",
                    icon = Icons.Default.Apps
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = state.visibleApps,
                    key = { it.packageName }
                ) { entry ->
                    AppStorageRow(entry = entry)
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun AppStorageRow(entry: AppStorageEntry) {
    TvFocusCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(0.45f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = TVColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusBadge(
                        text = entry.installerLabel,
                        foregroundColor = if (entry.installerLabel.contains("Sideload", ignoreCase = true) ||
                            entry.installerLabel.contains("Send Files", ignoreCase = true)
                        ) {
                            TVColors.DolbyViolet
                        } else {
                            TVColors.TextSecondary
                        },
                        backgroundColor = TVColors.SurfaceElevated
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${entry.packageName} • v${entry.versionName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TVColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Row(
                modifier = Modifier.weight(0.55f),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StorageStatColumn(
                    label = "APK / Code",
                    value = Formatters.formatBytes(entry.apkBytes)
                )
                StorageStatColumn(
                    label = "App Data",
                    value = entry.dataBytes?.let { Formatters.formatBytes(it) } ?: "Restricted",
                    muted = entry.dataBytes == null
                )
                StorageStatColumn(
                    label = "Cache",
                    value = entry.cacheBytes?.let { Formatters.formatBytes(it) } ?: "Restricted",
                    valueColor = if ((entry.cacheBytes ?: 0L) >= 100L * 1024L * 1024L) {
                        TVColors.ElevatedAmber
                    } else {
                        TVColors.TextPrimary
                    },
                    muted = entry.cacheBytes == null
                )
                StorageStatColumn(
                    label = if (entry.statsRestricted) "APK Total" else "Total",
                    value = Formatters.formatBytes(entry.totalBytes),
                    valueColor = TVColors.CyanAccent
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun StorageStatColumn(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = TVColors.TextPrimary,
    muted: Boolean = false
) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TVColors.TextMuted
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = if (muted) TVColors.TextMuted else valueColor
        )
    }
}
