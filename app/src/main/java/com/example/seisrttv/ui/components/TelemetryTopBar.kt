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
import androidx.compose.foundation.horizontalScroll

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.seisrttv.data.model.ConnectionStatus
import com.example.seisrttv.ui.ScrttvUiState
import com.example.ui.theme.ObservatoryBorder
import com.example.ui.theme.ObservatorySurface
import com.example.ui.theme.ObservatorySurfaceElevated
import com.example.ui.theme.SeismicAmber
import com.example.ui.theme.SeismicCoral
import com.example.ui.theme.SeismicCyan
import com.example.ui.theme.SeismicEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun TelemetryTopBar(
    uiState: ScrttvUiState,
    onToggleLive: () -> Unit,
    onReconnect: () -> Unit,
    onOpenServerConfig: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor by animateColorAsState(
        targetValue = when (uiState.connectionStatus) {
            ConnectionStatus.LIVE -> if (uiState.isLiveFollowing) SeismicEmerald else SeismicAmber
            ConnectionStatus.CONNECTING -> SeismicCyan
            ConnectionStatus.RECONNECTING -> SeismicAmber
            ConnectionStatus.ERROR -> SeismicCoral
            ConnectionStatus.DISCONNECTED -> TextMuted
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
            .background(ObservatorySurface)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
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
                            contentDescription = "Logo SeisRTTV",
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .border(1.dp, SeismicCyan.copy(alpha = 0.7f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "SeisRTTV",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val endpointText = if (uiState.serverHost.isNotBlank() && uiState.serverPort != null) {
                            "${uiState.serverHost}:${uiState.serverPort}"
                        } else {
                            "Offline"
                        }
                        Surface(
                            color = ObservatorySurfaceElevated,
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.border(1.dp, ObservatoryBorder, RoundedCornerShape(4.dp))
                        ) {
                            Text(
                                text = endpointText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.serverHost.isNotBlank()) SeismicCyan else TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val hasStations = uiState.streams.isNotEmpty()

                IconButton(
                    onClick = onToggleLive,
                    enabled = hasStations,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("toggle_live_button")
                ) {
                    val iconTint = when {
                        !hasStations -> TextMuted.copy(alpha = 0.35f)
                        uiState.isLiveFollowing -> SeismicCyan
                        else -> SeismicAmber
                    }
                    Icon(
                        imageVector = if (hasStations && uiState.isLiveFollowing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (hasStations && uiState.isLiveFollowing) "Jeda gulir live" else "Lanjutkan gulir live",
                        tint = iconTint
                    )
                }
                IconButton(
                    onClick = onReconnect,
                    enabled = hasStations,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("reconnect_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Hubungkan ulang SeedLink",
                        tint = if (hasStations) TextSecondary else TextMuted.copy(alpha = 0.35f)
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
                        contentDescription = "Pengaturan server dan stasiun SeedLink",
                        tint = SeismicCyan
                    )
                }
                // Dark/Light theme toggle (placed right before settings button)
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (uiState.isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = if (uiState.isDarkTheme) "Ganti ke Tema Terang" else "Ganti ke Tema Gelap",
                        tint = SeismicAmber
                    )
                }
                // Settings button
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Pengaturan Latar Belakang & Baterai",
                        tint = TextSecondary
                    )
                }
            }
        }

        val latencyColor = when {
            uiState.avgFeedLatencyMs < 0L -> TextMuted
            uiState.avgFeedLatencyMs <= 3_500L -> SeismicEmerald
            uiState.avgFeedLatencyMs <= 10_000L -> SeismicAmber
            else -> SeismicCoral
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TelemetryPill(
                label = "LATENSI",
                value = UtcTimeFormatter.formatLatency(uiState.avgFeedLatencyMs),
                valueColor = latencyColor
            )
            TelemetryPill(
                label = "DECODE",
                value = "${uiState.avgDecodeMicros}µs",
                valueColor = SeismicCyan
            )
            TelemetryPill(
                label = "RATE",
                value = String.format(Locale.US, "%.1f pkt/s", uiState.packetsPerSec),
                valueColor = TextPrimary
            )
            TelemetryPill(
                label = "UTC",
                value = UtcTimeFormatter.formatHms(uiState.currentUtcMs),
                valueColor = SeismicCyan
            )
            TelemetryPill(
                label = "STREAM",
                value = "${uiState.streams.size}",
                valueColor = TextPrimary
            )
            TelemetryPill(
                label = "MODE",
                value = if (uiState.backgroundEnabled) "BG AKTIF" else "BG MATI",
                valueColor = if (uiState.backgroundEnabled) SeismicEmerald else SeismicAmber
            )
        }
    }
}

@Composable
private fun TelemetryPill(
    label: String,
    value: String,
    valueColor: Color,
    onClick: (() -> Unit)? = null
) {
    val clickableMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else Modifier

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ObservatorySurfaceElevated)
            .border(1.dp, ObservatoryBorder, RoundedCornerShape(6.dp))
            .then(clickableMod)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            fontSize = 9.sp
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}
