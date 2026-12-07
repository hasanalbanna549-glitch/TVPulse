package com.tvpulse.sysmon.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.tvpulse.sysmon.model.HealthLevel
import com.tvpulse.sysmon.ui.theme.TVColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvFocusCard(
    modifier: Modifier = Modifier,
    accentColor: Color = TVColors.CyanAccent,
    containerColor: Color = TVColors.Surface,
    focusedContainerColor: Color = TVColors.SurfaceFocused,
    onClick: () -> Unit = {},
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.(isFocused: Boolean) -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)

    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = containerColor,
            contentColor = TVColors.TextPrimary,
            focusedContainerColor = focusedContainerColor,
            focusedContentColor = TVColors.TextPrimary,
            pressedContainerColor = focusedContainerColor,
            pressedContentColor = TVColors.TextPrimary
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = 1.015f,
            pressedScale = 1.0f
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, TVColors.BorderSubtle),
                shape = shape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.5.dp, accentColor),
                shape = shape
            ),
            pressedBorder = Border(
                border = BorderStroke(2.5.dp, TVColors.TextPrimary),
                shape = shape
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = { content(isFocused) }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvActionButton(
    label: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = TVColors.CyanAccent
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = TVColors.SurfaceElevated,
            contentColor = TVColors.TextPrimary,
            focusedContainerColor = accentColor,
            focusedContentColor = TVColors.Background,
            pressedContainerColor = accentColor.copy(alpha = 0.85f),
            pressedContentColor = TVColors.Background
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, TVColors.BorderSubtle),
                shape = shape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, TVColors.TextPrimary),
                shape = shape
            )
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvSelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = SelectableSurfaceDefaults.shape(shape = shape),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = TVColors.SurfaceElevated,
            contentColor = TVColors.TextSecondary,
            focusedContainerColor = TVColors.CyanAccent,
            focusedContentColor = TVColors.Background,
            selectedContainerColor = TVColors.CyanMuted,
            selectedContentColor = TVColors.CyanAccent,
            focusedSelectedContainerColor = TVColors.CyanAccent,
            focusedSelectedContentColor = TVColors.Background
        ),
        scale = SelectableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = SelectableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, TVColors.BorderSubtle),
                shape = shape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, TVColors.TextPrimary),
                shape = shape
            ),
            selectedBorder = Border(
                border = BorderStroke(1.5.dp, TVColors.CyanAccent),
                shape = shape
            ),
            focusedSelectedBorder = Border(
                border = BorderStroke(2.dp, TVColors.TextPrimary),
                shape = shape
            )
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun StatusBadge(
    text: String,
    foregroundColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = foregroundColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun healthForegroundColor(level: HealthLevel): Color {
    return when (level) {
        HealthLevel.HEALTHY -> TVColors.HealthyGreen
        HealthLevel.ELEVATED -> TVColors.ElevatedAmber
        HealthLevel.WARNING -> TVColors.WarningRed
    }
}

@Composable
fun healthBackgroundColor(level: HealthLevel): Color {
    return when (level) {
        HealthLevel.HEALTHY -> TVColors.HealthyGreenBg
        HealthLevel.ELEVATED -> TVColors.ElevatedAmberBg
        HealthLevel.WARNING -> TVColors.WarningRedBg
    }
}

@Composable
fun utilizationColor(percent: Float): Color {
    return when {
        percent >= 88f -> TVColors.WarningRed
        percent >= 72f -> TVColors.ElevatedAmber
        else -> TVColors.HealthyGreen
    }
}

@Composable
fun MetricBar(
    percent: Float,
    modifier: Modifier = Modifier,
    barColor: Color = utilizationColor(percent),
    height: Dp = 10.dp
) {
    val clamped = (percent / 100f).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(targetValue = clamped, label = "MetricBarProgress")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(TVColors.Background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedProgress)
                .height(height)
                .clip(RoundedCornerShape(height / 2))
                .background(barColor)
        )
    }
}

@Composable
fun SparklineChart(
    samples: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = TVColors.CyanAccent
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        // Subtle horizontal grid lines (25%, 50%, 75%)
        val gridColor = TVColors.BorderSubtle.copy(alpha = 0.6f)
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = height * frac
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        if (samples.size < 2) return@Canvas

        val stepX = width / (samples.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = (value / 100f).coerceIn(0f, 1f)
            val y = height - (normalized * (height - 4.dp.toPx())) - 2.dp.toPx()
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((samples.size - 1) * stepX, height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.32f), Color.Transparent),
                startY = 0f,
                endY = height
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(
                width = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CardHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    badge: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = TVColors.CyanAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TVColors.TextPrimary
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TVColors.TextMuted
                    )
                }
            }
        }
        if (badge != null) {
            Spacer(modifier = Modifier.width(12.dp))
            badge()
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun KeyValueRow(
    label: String,
    value: String,
    valueColor: Color = TVColors.TextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TVColors.TextMuted,
            modifier = Modifier.weight(0.44f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = valueColor,
            modifier = Modifier.weight(0.56f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
