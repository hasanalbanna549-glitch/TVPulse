package com.tvpulse.sysmon.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
private val TVPulseColorScheme = darkColorScheme(
    primary = TVColors.CyanAccent,
    onPrimary = TVColors.Background,
    secondary = TVColors.HealthyGreen,
    onSecondary = TVColors.Background,
    tertiary = TVColors.DolbyViolet,
    onTertiary = TVColors.Background,
    background = TVColors.Background,
    onBackground = TVColors.TextPrimary,
    surface = TVColors.Surface,
    onSurface = TVColors.TextPrimary,
    surfaceVariant = TVColors.SurfaceElevated,
    onSurfaceVariant = TVColors.TextSecondary,
    error = TVColors.WarningRed,
    onError = TVColors.Background
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TVPulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TVPulseColorScheme,
        typography = TVPulseTypography,
        content = content
    )
}
