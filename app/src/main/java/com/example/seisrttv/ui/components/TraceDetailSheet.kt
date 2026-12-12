package com.example.seisrttv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.WarningAmber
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seisrttv.data.dsp.SignalHealthStatus
import com.example.seisrttv.data.dsp.SignalIssue
import com.example.seisrttv.data.dsp.SignalQualityAnalyzer
import com.example.seisrttv.data.dsp.StationQualityReport
import com.example.seisrttv.data.dsp.TraceRenderState
import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.data.model.FilterPreset
import com.example.seisrttv.ui.i18n.LocalAppStrings
import com.example.ui.theme.observatoryPalette
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TraceDetailSheet(
    trace: TraceRenderState,
    points: List<Pair<Long, Float>>,
    filterPreset: FilterPreset,
    language: AppLanguage,
    canRemoveStream: Boolean,
    onRemoveStream: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = MaterialTheme.observatoryPalette

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        TraceDetailContent(
            trace = trace,
            points = points,
            filterPreset = filterPreset,
            language = language,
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
    language: AppLanguage,
    canRemoveStream: Boolean,
    onRemoveStream: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var cursorFraction by remember(trace.streamKey.id) { mutableStateOf<Float?>(null) }
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current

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
                    color = palette.cyan
                )
                Text(
                    text = String.format(Locale.US, strings.detailFilterSeqPattern, filterPreset.label, trace.lastSequence),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_detail_button")
            ) {
                Icon(Icons.Outlined.Close, contentDescription = strings.closeInspectorDesc, tint = palette.textSecondary)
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
                .background(palette.surfaceElevated)
                .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (inspectedPoint != null) {
                Text(
                    text = "${strings.detailUtcPrefix} ${UtcTimeFormatter.formatFullUtc(inspectedPoint.first)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.amber
                )
                Text(
                    text = String.format(Locale.US, "%.1f cnt", inspectedPoint.second),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = strings.detailWaveformHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.bg)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            cursorFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                }
                .pointerInput(points) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        if (size.width > 0) {
                            cursorFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                }
                .testTag("detail_waveform_canvas")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val midY = h * 0.5f

                drawLine(
                    color = palette.gridLine,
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
                        color = palette.cyan,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                cursorFraction?.let { frac ->
                    val cx = frac * w
                    drawLine(
                        color = palette.amber,
                        start = Offset(cx, 0f),
                        end = Offset(cx, h),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val srText = if (trace.sampleRateHz > 0) "${trace.sampleRateHz} Hz" else "--"
            val latText = UtcTimeFormatter.formatLatency(trace.feedLatencyMs)
            val latColor = if (trace.feedLatencyMs in 0..3500) palette.emerald else palette.amber
            val staLtaText = String.format(Locale.US, "%.2fx", trace.staLtaRatio)
            val staLtaColor = if (trace.isTriggered) palette.coral else palette.textPrimary
            val pktText = "${trace.packetCount}"

            if (maxWidth < 380.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricCard(label = strings.detailSampleRate, value = srText, modifier = Modifier.weight(1f))
                        DetailMetricCard(label = strings.detailLatency, value = latText, valueColor = latColor, modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricCard(label = strings.detailStaLta, value = staLtaText, valueColor = staLtaColor, modifier = Modifier.weight(1f))
                        DetailMetricCard(label = strings.detailPackets, value = pktText, modifier = Modifier.weight(1f))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailMetricCard(label = strings.detailSampleRate, value = srText, modifier = Modifier.weight(1f))
                    DetailMetricCard(label = strings.detailLatency, value = latText, valueColor = latColor, modifier = Modifier.weight(1f))
                    DetailMetricCard(label = strings.detailStaLta, value = staLtaText, valueColor = staLtaColor, modifier = Modifier.weight(1f))
                    DetailMetricCard(label = strings.detailPackets, value = pktText, modifier = Modifier.weight(1f))
                }
            }
        }

        SignalQualityDiagnosticCard(report = trace.qualityReport, language = language)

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
                    tint = palette.coral
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.removeStreamFromView, color = palette.coral)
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
    valueColor: Color? = null
) {
    val palette = MaterialTheme.observatoryPalette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = valueColor ?: palette.textPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SignalQualityDiagnosticCard(
    report: StationQualityReport,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    val statusColor = when (report.status) {
        SignalHealthStatus.GOOD -> palette.emerald
        SignalHealthStatus.WARNING -> palette.amber
        SignalHealthStatus.CRITICAL -> palette.coral
        SignalHealthStatus.NO_DATA -> palette.textMuted
    }
    val statusIcon = when (report.status) {
        SignalHealthStatus.GOOD -> Icons.Outlined.CheckCircle
        SignalHealthStatus.WARNING -> Icons.Outlined.WarningAmber
        SignalHealthStatus.CRITICAL -> Icons.Outlined.ErrorOutline
        SignalHealthStatus.NO_DATA -> Icons.Outlined.Sensors
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(12.dp)
            .testTag("signal_quality_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.qualityCardTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(statusColor.copy(alpha = 0.18f))
                    .border(1.dp, statusColor.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = report.status.localizedLabel(language),
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = report.summary,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )

        if (report.status == SignalHealthStatus.GOOD && report.issues.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.emerald.copy(alpha = 0.08f))
                    .border(0.5.dp, palette.emerald.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = strings.qualityNoAnomalies,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                report.issues.forEach { issue ->
                    SignalIssueRow(issue = issue, language = language)
                }
            }
        }

        val stats = report.stats
        val completenessText = if (stats.expectedBuckets > 0) "${stats.completenessPct.toInt()}%" else "--"
        val completenessColor = when {
            stats.expectedBuckets == 0 -> palette.textMuted
            stats.internalGapPct >= 20f -> palette.coral
            stats.internalGapPct >= 5f -> palette.amber
            else -> palette.emerald
        }
        val dcText = if (stats.sampleCount > 0) SignalQualityAnalyzer.formatCounts(stats.dcOffsetCounts) else "--"
        val dcColor = when {
            stats.sampleCount == 0 -> palette.textMuted
            abs(stats.dcOffsetCounts) >= 3_500_000.0 -> palette.coral
            abs(stats.dcOffsetCounts) >= 1_500_000.0 -> palette.amber
            else -> palette.textPrimary
        }
        val rmsText = if (stats.sampleCount > 0) SignalQualityAnalyzer.formatCounts(stats.rmsCounts) else "--"
        val spikeClipText = if (stats.sampleCount > 0) "${stats.spikeCount} / ${stats.clippedSamples}" else "--"
        val spikeClipColor = when {
            stats.sampleCount == 0 -> palette.textMuted
            stats.clippedSamples >= 3 || stats.spikeCount >= 5 -> palette.coral
            stats.spikeCount >= 2 -> palette.amber
            else -> palette.textPrimary
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth < 380.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricCard(strings.qualityCompleteness, completenessText, Modifier.weight(1f), completenessColor)
                        DetailMetricCard(strings.qualityDcOffset, dcText, Modifier.weight(1f), dcColor)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailMetricCard(strings.qualityRmsNoise, rmsText, Modifier.weight(1f))
                        DetailMetricCard(strings.qualitySpikeClip, spikeClipText, Modifier.weight(1f), spikeClipColor)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailMetricCard(strings.qualityCompleteness, completenessText, Modifier.weight(1f), completenessColor)
                    DetailMetricCard(strings.qualityDcOffset, dcText, Modifier.weight(1f), dcColor)
                    DetailMetricCard(strings.qualityRmsNoise, rmsText, Modifier.weight(1f))
                    DetailMetricCard(strings.qualitySpikeClip, spikeClipText, Modifier.weight(1f), spikeClipColor)
                }
            }
        }
    }
}

@Composable
private fun SignalIssueRow(
    issue: SignalIssue,
    language: AppLanguage
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    val issueColor = when (issue.severity) {
        SignalHealthStatus.CRITICAL -> palette.coral
        SignalHealthStatus.WARNING -> palette.amber
        SignalHealthStatus.GOOD -> palette.emerald
        SignalHealthStatus.NO_DATA -> palette.textMuted
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(issueColor.copy(alpha = 0.08f))
            .border(0.8.dp, issueColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = issue.title,
                style = MaterialTheme.typography.labelMedium,
                color = issueColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = issue.category.localizedLabel(language).uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted,
                fontSize = 9.sp
            )
        }
        Text(
            text = issue.detail,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textPrimary
        )
        Text(
            text = "${strings.qualityActionPrefix} ${issue.recommendation}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            fontSize = 11.sp
        )
    }
}
