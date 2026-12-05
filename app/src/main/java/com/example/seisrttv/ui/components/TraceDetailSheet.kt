package com.example.seisrttv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.seisrttv.data.dsp.TraceRenderState
import com.example.seisrttv.data.model.FilterPreset
import com.example.ui.theme.ObservatoryBg
import com.example.ui.theme.ObservatoryBorder
import com.example.ui.theme.ObservatoryGridLine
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
import kotlin.math.abs
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TraceDetailSheet(
    trace: TraceRenderState,
    points: List<Pair<Long, Float>>,
    filterPreset: FilterPreset,
    canRemoveStream: Boolean,
    onRemoveStream: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObservatorySurface,
        contentColor = TextPrimary
    ) {
        TraceDetailContent(
            trace = trace,
            points = points,
            filterPreset = filterPreset,
            canRemoveStream = canRemoveStream,
            onRemoveStream = onRemoveStream,
            onDismiss = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun TraceDetailContent(
    trace: TraceRenderState,
    points: List<Pair<Long, Float>>,
    filterPreset: FilterPreset,
    canRemoveStream: Boolean,
    onRemoveStream: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var cursorFraction by remember(trace.streamKey.id) { mutableStateOf<Float?>(null) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trace.streamKey.shortLabel,
                    style = MaterialTheme.typography.titleLarge,
                    color = SeismicCyan
                )
                Text(
                    text = "Filter: ${filterPreset.label} • Seq #${trace.lastSequence}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_detail_button")
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Tutup inspektor", tint = TextSecondary)
            }
        }

        val inspectedPoint = remember(cursorFraction, points) {
            val frac = cursorFraction
            if (frac != null && points.isNotEmpty()) {
                val idx = (frac * (points.size - 1)).toInt().coerceIn(0, points.lastIndex)
                points[idx]
            } else null
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ObservatorySurfaceElevated)
                .border(1.dp, ObservatoryBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (inspectedPoint != null) {
                Text(
                    text = "UTC: ${UtcTimeFormatter.formatFullUtc(inspectedPoint.first)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = SeismicAmber
                )
                Text(
                    text = String.format(Locale.US, "%.1f cnt", inspectedPoint.second),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = "Sentuh atau geser waveform untuk membaca waktu & amplitudo UTC",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObservatoryBg)
                .border(1.dp, ObservatoryBorder, RoundedCornerShape(10.dp))
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        cursorFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(points) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        cursorFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    }
                }
                .testTag("detail_waveform_canvas")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val midY = h * 0.5f

                drawLine(
                    color = ObservatoryGridLine,
                    start = Offset(0f, midY),
                    end = Offset(w, midY),
                    strokeWidth = 1.dp.toPx()
                )

                if (points.size >= 2) {
                    var peak = 1f
                    for (p in points) {
                        val a = abs(p.second)
                        if (a > peak) peak = a
                    }
                    val tStart = points.first().first
                    val tSpan = max(1L, points.last().first - tStart).toFloat()
                    val maxAmpPx = h * 0.44f

                    val path = Path()
                    var prevTime = tStart
                    var penDown = false
                    val gapThresholdMs = 3_000L

                    for (i in points.indices) {
                        val (t, v) = points[i]
                        val x = ((t - tStart).toFloat() / tSpan) * w
                        val y = midY - (v / peak).coerceIn(-1f, 1f) * maxAmpPx
                        if (!penDown || (t - prevTime) > gapThresholdMs) {
                            path.moveTo(x, y)
                            penDown = true
                        } else {
                            path.lineTo(x, y)
                        }
                        prevTime = t
                    }
                    drawPath(
                        path = path,
                        color = SeismicCyan,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                cursorFraction?.let { frac ->
                    val cx = frac * w
                    drawLine(
                        color = SeismicAmber,
                        start = Offset(cx, 0f),
                        end = Offset(cx, h),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DetailMetricCard(
                label = "SAMPLE RATE",
                value = if (trace.sampleRateHz > 0) "${trace.sampleRateHz} Hz" else "--",
                modifier = Modifier.weight(1f)
            )
            DetailMetricCard(
                label = "LATENSI",
                value = UtcTimeFormatter.formatLatency(trace.feedLatencyMs),
                valueColor = if (trace.feedLatencyMs in 0..3500) SeismicEmerald else SeismicAmber,
                modifier = Modifier.weight(1f)
            )
            DetailMetricCard(
                label = "STA/LTA",
                value = String.format(Locale.US, "%.2fx", trace.staLtaRatio),
                valueColor = if (trace.isTriggered) SeismicCoral else TextPrimary,
                modifier = Modifier.weight(1f)
            )
            DetailMetricCard(
                label = "PAKET",
                value = "${trace.packetCount}",
                modifier = Modifier.weight(1f)
            )
        }

        if (canRemoveStream) {
            OutlinedButton(
                onClick = onRemoveStream,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remove_stream_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = SeismicCoral
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Hapus Stream dari Tampilan", color = SeismicCoral)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun DetailMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = TextPrimary
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObservatorySurfaceElevated)
            .border(1.dp, ObservatoryBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}
