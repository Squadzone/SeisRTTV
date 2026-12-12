package com.example.seisrttv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seisrttv.data.dsp.SignalHealthStatus
import com.example.seisrttv.data.dsp.TraceRenderState
import com.example.seisrttv.ui.i18n.LocalAppStrings
import com.example.ui.theme.observatoryPalette
import java.util.Locale

private val DashedGridEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

@Composable
fun TraceRowItem(
    trace: TraceRenderState,
    index: Int,
    stationRailWidth: Dp,
    rowHeight: Dp,
    windowStartMs: Long,
    windowEndMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    val laneBg = if (index % 2 == 0) palette.bg else palette.altLaneBg
    val qualityStatus = trace.qualityReport.status
    val qualityColor = when (qualityStatus) {
        SignalHealthStatus.GOOD -> palette.emerald
        SignalHealthStatus.WARNING -> palette.amber
        SignalHealthStatus.CRITICAL -> palette.coral
        SignalHealthStatus.NO_DATA -> palette.textMuted
    }
    val traceColor = when {
        trace.isTriggered -> palette.amber
        index % 3 == 0 -> palette.cyan
        index % 3 == 1 -> palette.blue
        else -> palette.emerald
    }
    val latencyColor = when {
        trace.feedLatencyMs < 0L -> palette.textMuted
        trace.feedLatencyMs <= 3_500L -> palette.emerald
        trace.feedLatencyMs <= 10_000L -> palette.amber
        else -> palette.coral
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight)
            .background(laneBg)
            .border(0.5.dp, palette.gridLine)
            .clickable(onClick = onClick)
            .testTag("trace_row_${trace.streamKey.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Station & Telemetry Rail (scrttv style + inline signal quality badge)
        Column(
            modifier = Modifier
                .width(stationRailWidth)
                .fillMaxHeight()
                .background(
                    when {
                        trace.isTriggered -> palette.triggeredRailBg
                        qualityStatus == SignalHealthStatus.CRITICAL -> palette.coral.copy(alpha = 0.12f)
                        else -> palette.surface
                    }
                )
                .border(0.5.dp, palette.border)
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${trace.streamKey.network}.${trace.streamKey.station}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = trace.streamKey.channel,
                    style = MaterialTheme.typography.labelSmall,
                    color = traceColor,
                    fontSize = 10.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val srText = if (trace.sampleRateHz > 0.0) {
                    "${trace.sampleRateHz.toInt()}Hz"
                } else {
                    "--Hz"
                }
                Text(
                    text = srText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    fontSize = 9.sp
                )
                Text(
                    text = UtcTimeFormatter.formatLatency(trace.feedLatencyMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = latencyColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(qualityColor.copy(alpha = 0.18f))
                        .border(0.5.dp, qualityColor.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .testTag("quality_badge_${trace.streamKey.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .width(5.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(qualityColor)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = trace.qualityReport.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = qualityColor,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                if (trace.isTriggered) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.amber.copy(alpha = 0.25f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "TRIG",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.amber,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = if (trace.packetCount > 0) "±${trace.peakCounts}" else "--",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Right Real-Time Waveform Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val midY = h * 0.5f
                val maxAmpPx = h * 0.43f

                // Zero baseline
                drawLine(
                    color = palette.gridLine,
                    start = Offset(0f, midY),
                    end = Offset(w, midY),
                    strokeWidth = 1f
                )

                // Synchronized vertical UTC grid lines
                val spanMs = (windowEndMs - windowStartMs).coerceAtLeast(1L)
                val tickStepMs = computeTickStepMs(spanMs)
                var t = ((windowStartMs / tickStepMs) + 1L) * tickStepMs
                while (t <= windowEndMs) {
                    val x = ((t - windowStartMs).toFloat() / spanMs.toFloat()) * w
                    drawLine(
                        color = palette.gridLine,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f,
                        pathEffect = DashedGridEffect
                    )
                    t += tickStepMs
                }

                val mins = trace.bucketMins
                val maxs = trace.bucketMaxs
                val hasData = trace.bucketHasData
                val n = mins.size
                if (n == 0) return@Canvas

                // Find first bucket that has data to distinguish initial wait vs internal gaps
                var firstValid = -1
                var lastValid = -1
                for (i in 0 until n) {
                    if (hasData[i]) {
                        if (firstValid == -1) firstValid = i
                        lastValid = i
                    }
                }

                if (firstValid == -1) return@Canvas

                val invHalfRange = 1f / trace.halfRange.coerceAtLeast(1f)
                val bucketWidth = w / n.toFloat()
                val strokeW = maxOf(1.4f, bucketWidth * 0.9f)

                var prevX = 0f
                var prevCenterY = midY
                var hasPrev = false

                for (i in 0 until n) {
                    val x = (i + 0.5f) * bucketWidth
                    if (!hasData[i]) {
                        // Shade internal missing-packet gaps cleanly (scrttv gap indicator)
                        if (i in firstValid until lastValid) {
                            drawRect(
                                color = palette.gapShade,
                                topLeft = Offset(i * bucketWidth, 0f),
                                size = Size(bucketWidth + 0.5f, h)
                            )
                        }
                        hasPrev = false
                        continue
                    }

                    val normMin = (mins[i] * invHalfRange).coerceIn(-1f, 1f)
                    val normMax = (maxs[i] * invHalfRange).coerceIn(-1f, 1f)

                    val yTop = midY - normMax * maxAmpPx
                    val yBottom = midY - normMin * maxAmpPx
                    val centerY = (yTop + yBottom) * 0.5f

                    if (hasPrev) {
                        drawLine(
                            color = traceColor,
                            start = Offset(prevX, prevCenterY),
                            end = Offset(x, centerY),
                            strokeWidth = strokeW
                        )
                    }

                    if (yBottom - yTop > 1.2f) {
                        drawLine(
                            color = traceColor,
                            start = Offset(x, yTop),
                            end = Offset(x, yBottom),
                            strokeWidth = strokeW
                        )
                    } else {
                        drawLine(
                            color = traceColor,
                            start = Offset(x, centerY - 0.8f),
                            end = Offset(x, centerY + 0.8f),
                            strokeWidth = strokeW
                        )
                    }

                    prevX = x
                    prevCenterY = centerY
                    hasPrev = true
                }
            }

            if (trace.packetCount == 0L) {
                Text(
                    text = String.format(Locale.US, strings.waitingMiniSeedPattern, trace.streamKey.shortLabel),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 12.dp)
                )
            }
        }
    }
}
