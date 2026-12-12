package com.example.seisrttv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.seisrttv.data.model.ConnectionStatus
import com.example.seisrttv.ui.ScrttvUiState
import com.example.seisrttv.ui.i18n.LocalAppStrings
import com.example.ui.theme.observatoryPalette
import java.util.Locale

import androidx.compose.runtime.remember
@Composable
fun TelemetryTopBar(
    uiState: ScrttvUiState,
    onToggleStreaming: () -> Unit,
    onOpenServerConfig: () -> Unit,
    onOpenAbout: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    isCompactHeight: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    val statusColor by animateColorAsState(
        targetValue = when (uiState.connectionStatus) {
            ConnectionStatus.LIVE -> if (uiState.isLiveFollowing) palette.emerald else palette.amber
            ConnectionStatus.CONNECTING -> palette.cyan
            ConnectionStatus.RECONNECTING -> palette.amber
            ConnectionStatus.ERROR -> palette.coral
            ConnectionStatus.DISCONNECTED -> palette.textMuted
        },
        label = "status_color"
    )

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = if (isCompactHeight) 4.dp else 6.dp)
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
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(if (uiState.connectionStatus == ConnectionStatus.LIVE && uiState.isLiveFollowing) pulseAlpha else 1f)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_launcher_art_1796488157710),
                            contentDescription = strings.appLogoDesc,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(1.dp, palette.cyan.copy(alpha = 0.7f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "SeisRTTV",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleLanguage)
                        .semantics { contentDescription = strings.toggleLanguageDesc }
                        .testTag("language_toggle_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.cyan.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = uiState.appLanguage.code,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.cyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = if (uiState.isDarkTheme) strings.switchToLightThemeDesc else strings.switchToDarkThemeDesc,
                        tint = palette.amber
                    )
                }
                IconButton(
                    onClick = onOpenServerConfig,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("server_config_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Dns,
                        contentDescription = strings.serverConfigDesc,
                        tint = palette.cyan
                    )
                }
                val aboutHover = remember { MutableInteractionSource() }
                val isAboutHovered by aboutHover.collectIsHoveredAsState()
                IconButton(
                    onClick = onOpenAbout,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isAboutHovered) palette.surfaceElevated else Color.Transparent)
                        .hoverable(aboutHover)
                        .testTag("about_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MenuBook,
                        contentDescription = strings.aboutMenuDesc,
                        tint = palette.emerald
                    )
                }
            }
        }

        val latencyColor = when {
            uiState.avgFeedLatencyMs < 0L -> palette.textMuted
            uiState.avgFeedLatencyMs <= 3_500L -> palette.emerald
            uiState.avgFeedLatencyMs <= 10_000L -> palette.amber
            else -> palette.coral
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
        ) {
            val isTabletBar = maxWidth >= 640.dp
            val isStreaming = uiState.isStreaming
            val toggleBg = if (isStreaming) palette.coral.copy(alpha = 0.16f) else palette.emerald.copy(alpha = 0.16f)
            val toggleBorder = if (isStreaming) palette.coral else palette.emerald
            val toggleContent = if (isStreaming) palette.coral else palette.emerald

            if (isTabletBar) {
                // Tablet / layar lebar: 1 baris HUD menyatu (Start/Stop + UTC + 4 metrik)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .widthIn(min = 148.dp, max = 188.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(toggleBg)
                            .border(1.dp, toggleBorder, RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleStreaming)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("stream_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = if (isStreaming) strings.stopStreamDesc else strings.startStreamDesc,
                            tint = toggleContent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isStreaming) strings.stopStreamBtn else strings.startStreamBtn,
                            style = MaterialTheme.typography.labelMedium,
                            color = toggleContent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .widthIn(min = 128.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("utc_clock_pill")
                    ) {
                        Text(
                            text = "UTC",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = UtcTimeFormatter.formatHms(uiState.currentUtcMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.cyan,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TelemetryMetricCell(
                            label = strings.metricLatency,
                            value = UtcTimeFormatter.formatLatency(uiState.avgFeedLatencyMs),
                            valueColor = latencyColor,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryDivider(color = palette.border)
                        TelemetryMetricCell(
                            label = strings.metricDecode,
                            value = "${uiState.avgDecodeMicros}µs",
                            valueColor = palette.cyan,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryDivider(color = palette.border)
                        TelemetryMetricCell(
                            label = strings.metricRate,
                            value = String.format(Locale.US, "%.1f/s", uiState.packetsPerSec),
                            valueColor = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryDivider(color = palette.border)
                        TelemetryMetricCell(
                            label = strings.metricStream,
                            value = "${uiState.streams.size}",
                            valueColor = palette.emerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                // Ponsel: 2 baris simetris (Start/Stop + UTC 50/50, diikuti grid 4 kolom)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(toggleBg)
                                .border(1.dp, toggleBorder, RoundedCornerShape(6.dp))
                                .clickable(onClick = onToggleStreaming)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("stream_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isStreaming) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = if (isStreaming) strings.stopStreamDesc else strings.startStreamDesc,
                                tint = toggleContent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isStreaming) strings.stopStreamBtn else strings.startStreamBtn,
                                style = MaterialTheme.typography.labelMedium,
                                color = toggleContent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("utc_clock_pill")
                        ) {
                            Text(
                                text = "UTC",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = UtcTimeFormatter.formatHms(uiState.currentUtcMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.cyan,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TelemetryMetricCell(
                            label = strings.metricLatency,
                            value = UtcTimeFormatter.formatLatency(uiState.avgFeedLatencyMs),
                            valueColor = latencyColor,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryDivider(color = palette.border)
                        TelemetryMetricCell(
                            label = strings.metricDecode,
                            value = "${uiState.avgDecodeMicros}µs",
                            valueColor = palette.cyan,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryDivider(color = palette.border)
                        TelemetryMetricCell(
                            label = strings.metricRate,
                            value = String.format(Locale.US, "%.1f/s", uiState.packetsPerSec),
                            valueColor = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryDivider(color = palette.border)
                        TelemetryMetricCell(
                            label = strings.metricStream,
                            value = "${uiState.streams.size}",
                            valueColor = palette.emerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryDivider(color: Color) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight()
            .padding(vertical = 6.dp)
            .background(color)
    )
}

@Composable
private fun TelemetryMetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.observatoryPalette
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
