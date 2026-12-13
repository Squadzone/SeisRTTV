package com.example.seisrttv.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.input.KeyboardType
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.ui.MiniSeedExportUiState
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
    onDismiss: () -> Unit,
    siblingTraces: List<TraceRenderState> = emptyList(),
    onSelectComponent: (StreamKey) -> Unit = {},
    exportState: MiniSeedExportUiState = MiniSeedExportUiState(),
    onExportMiniSeed: (StreamKey, Int, Uri) -> Unit = { _, _, _ -> }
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
            siblingTraces = siblingTraces,
            onSelectComponent = onSelectComponent,
            exportState = exportState,
            onExportMiniSeed = onExportMiniSeed,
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
    siblingTraces: List<TraceRenderState> = emptyList(),
    onSelectComponent: (StreamKey) -> Unit = {},
    exportState: MiniSeedExportUiState = MiniSeedExportUiState(),
    onExportMiniSeed: (StreamKey, Int, Uri) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    var cursorFraction by remember(trace.streamKey.id) { mutableStateOf<Float?>(null) }
    var zoomLevel by remember(trace.streamKey.id) { mutableFloatStateOf(1f) }
    var zoomCenterFraction by remember(trace.streamKey.id) { mutableFloatStateOf(0.5f) }
    val zoomedSlice = remember(points, zoomLevel, zoomCenterFraction) {
        computeZoomedWaveformSlice(points, zoomLevel, zoomCenterFraction)
    }
    val displayedPoints = zoomedSlice.points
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

        // Triaxial Component Switcher Chips (when 2 or 3 components of the same station exist)
        if (siblingTraces.size > 1) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.componentSwitcherLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(siblingTraces, key = { it.streamKey.id }) { sibling ->
                        val isSelected = sibling.streamKey.id == trace.streamKey.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectComponent(sibling.streamKey) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = sibling.streamKey.channel,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.cyan.copy(alpha = 0.2f),
                                selectedLabelColor = palette.cyan,
                                selectedLeadingIconColor = palette.cyan
                            ),
                            modifier = Modifier.testTag("switch_component_${sibling.streamKey.channel}")
                        )
                    }
                }
            }
        }

        val inspectedPoint = remember(cursorFraction, zoomedSlice) {
            findNearestPointForCursor(zoomedSlice, cursorFraction)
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

        val visibleDurationSec = ((zoomedSlice.visibleEndMs - zoomedSlice.visibleStartMs) / 1000L).coerceAtLeast(0L)
        val durationSpanText = if (visibleDurationSec >= 60L) {
            val mins = visibleDurationSec / 60L
            val secs = visibleDurationSec % 60L
            if (secs > 0L) "${mins}m ${secs}s" else "${mins}m"
        } else {
            "${visibleDurationSec}s"
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = String.format(Locale.US, "%s %.1fx • %s", strings.zoomLevelLabel, zoomLevel, durationSpanText),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.cyan,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (zoomLevel > 1.01f) {
                    ZoomControlChip(
                        onClick = {
                            val step = 0.25f / zoomLevel
                            val half = 0.5f / zoomLevel
                            zoomCenterFraction = (zoomedSlice.clampedCenterFraction - step).coerceIn(half, 1f - half)
                        },
                        enabled = zoomedSlice.clampedCenterFraction > (0.5f / zoomLevel) + 0.002f,
                        testTag = "btn_zoom_pan_left"
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronLeft,
                            contentDescription = "Geser kiri",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                ZoomControlChip(
                    onClick = {
                        val oldZoom = zoomLevel
                        val oldHalf = 0.5f / oldZoom
                        val curCenter = zoomedSlice.clampedCenterFraction
                        val absCursor = cursorFraction?.let { (curCenter - oldHalf) + (it * (2f * oldHalf)) }

                        val rawZoom = oldZoom / 1.5f
                        val newZoom = if (rawZoom <= 1.15f) 1f else rawZoom
                        val newHalf = 0.5f / newZoom
                        val newCenter = curCenter.coerceIn(newHalf, 1f - newHalf)
                        zoomLevel = newZoom
                        zoomCenterFraction = newCenter
                        if (absCursor != null) {
                            cursorFraction = ((absCursor - (newCenter - newHalf)) / (2f * newHalf)).coerceIn(0f, 1f)
                        }
                    },
                    enabled = zoomLevel > 1.01f,
                    testTag = "btn_zoom_out"
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ZoomOut,
                        contentDescription = strings.zoomOutLabel,
                        modifier = Modifier.size(18.dp)
                    )
                }
                ZoomControlChip(
                    onClick = {
                        val oldZoom = zoomLevel
                        val oldHalf = 0.5f / oldZoom
                        val curCenter = zoomedSlice.clampedCenterFraction
                        val absCursor = cursorFraction?.let { (curCenter - oldHalf) + (it * (2f * oldHalf)) }
                        zoomLevel = 1f
                        zoomCenterFraction = 0.5f
                        if (absCursor != null) {
                            cursorFraction = absCursor.coerceIn(0f, 1f)
                        }
                    },
                    enabled = zoomLevel > 1.01f,
                    testTag = "btn_zoom_reset"
                ) {
                    Text(
                        text = "1x",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                ZoomControlChip(
                    onClick = {
                        val oldZoom = zoomLevel
                        val newZoom = (oldZoom * 1.5f).coerceAtMost(16f)
                        val oldHalf = 0.5f / oldZoom
                        val curCenter = zoomedSlice.clampedCenterFraction
                        val absCursor = cursorFraction?.let { (curCenter - oldHalf) + (it * (2f * oldHalf)) }
                        val targetCenter = absCursor ?: curCenter

                        zoomLevel = newZoom
                        val newHalf = 0.5f / newZoom
                        val clampedCenter = targetCenter.coerceIn(newHalf, 1f - newHalf)
                        zoomCenterFraction = clampedCenter
                        if (absCursor != null) {
                            cursorFraction = ((absCursor - (clampedCenter - newHalf)) / (2f * newHalf)).coerceIn(0f, 1f)
                        }
                    },
                    enabled = zoomLevel < 15.9f,
                    testTag = "btn_zoom_in"
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ZoomIn,
                        contentDescription = strings.zoomInLabel,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (zoomLevel > 1.01f) {
                    ZoomControlChip(
                        onClick = {
                            val step = 0.25f / zoomLevel
                            val half = 0.5f / zoomLevel
                            zoomCenterFraction = (zoomedSlice.clampedCenterFraction + step).coerceIn(half, 1f - half)
                        },
                        enabled = zoomedSlice.clampedCenterFraction < 1f - (0.5f / zoomLevel) - 0.002f,
                        testTag = "btn_zoom_pan_right"
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Geser kanan",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        val latestZoom by rememberUpdatedState(zoomLevel)
        val latestCenter by rememberUpdatedState(zoomedSlice.clampedCenterFraction)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.bg)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var isMultiTouch = false
                        var lastSinglePos = down.position
                        do {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size >= 2) {
                                isMultiTouch = true
                                val zoomChange = event.calculateZoom()
                                val pan = event.calculatePan()
                                if (zoomChange != 1f || pan.x != 0f) {
                                    val newZoom = (latestZoom * zoomChange).coerceIn(1f, 16f)
                                    val deltaCenter = if (size.width > 0) -(pan.x / size.width.toFloat()) / newZoom else 0f
                                    val newHalf = 0.5f / newZoom
                                    zoomLevel = if (newZoom <= 1.05f) 1f else newZoom
                                    zoomCenterFraction = (latestCenter + deltaCenter).coerceIn(newHalf, 1f - newHalf)
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (pressed.size == 1 && !isMultiTouch) {
                                val change = pressed.first()
                                lastSinglePos = change.position
                                if (size.width > 0) {
                                    cursorFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                }
                                if (change.positionChanged()) {
                                    change.consume()
                                }
                            }
                        } while (event.changes.any { it.pressed })
                        if (!isMultiTouch && size.width > 0) {
                            cursorFraction = (lastSinglePos.x / size.width.toFloat()).coerceIn(0f, 1f)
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
                listOf(0.25f, 0.5f, 0.75f).forEach { gx ->
                    drawLine(
                        color = palette.gridLine.copy(alpha = 0.5f),
                        start = Offset(w * gx, 0f),
                        end = Offset(w * gx, h),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }

                if (displayedPoints.size >= 2) {
                    var peak = 1f
                    for (p in displayedPoints) {
                        val a = abs(p.second)
                        if (a > peak) peak = a
                    }
                    val tStart = zoomedSlice.visibleStartMs
                    val tSpan = max(1L, zoomedSlice.visibleEndMs - tStart).toFloat()
                    val maxAmpPx = h * 0.44f

                    val path = Path()
                    var prevTime = tStart
                    var penDown = false
                    val gapThresholdMs = 3_000L

                    for (i in displayedPoints.indices) {
                        val (t, v) = displayedPoints[i]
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

        if (points.size >= 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = UtcTimeFormatter.formatHms(zoomedSlice.visibleStartMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                if (zoomLevel > 1.01f) {
                    val startFrac = (zoomedSlice.clampedCenterFraction - 0.5f / zoomLevel).coerceIn(0f, 1f)
                    val widthFrac = (1f / zoomLevel).coerceIn(0.05f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .align(Alignment.CenterVertically)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.border)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val left = size.width * startFrac
                            val thumbW = size.width * widthFrac
                            drawRect(
                                color = palette.cyan,
                                topLeft = Offset(left, 0f),
                                size = androidx.compose.ui.geometry.Size(thumbW, size.height)
                            )
                        }
                    }
                }
                Text(
                    text = UtcTimeFormatter.formatHms(zoomedSlice.visibleEndMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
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

        // MiniSEED 3-in-1 Export Card
        MiniSeedExportCard(
            trace = trace,
            siblingTraces = siblingTraces,
            exportState = exportState,
            onExportMiniSeed = onExportMiniSeed
        )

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

@Composable
private fun MiniSeedExportCard(
    trace: TraceRenderState,
    siblingTraces: List<TraceRenderState>,
    exportState: MiniSeedExportUiState,
    onExportMiniSeed: (StreamKey, Int, Uri) -> Unit
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current

    var selectedDurationMinutes by remember { mutableIntStateOf(15) }
    var customMinutesText by remember { mutableStateOf("15") }

    val isTriaxial = siblingTraces.size in 2..3
    val suggestedFileName = remember(trace.streamKey.id, isTriaxial) {
        val sta = trace.streamKey.station
        val net = trace.streamKey.network
        if (isTriaxial) {
            "${net}_${sta}_3C.mseed"
        } else {
            val cha = trace.streamKey.channel
            "${net}_${sta}_${cha}.mseed"
        }
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            onExportMiniSeed(trace.streamKey, selectedDurationMinutes, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceCard)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                tint = palette.cyan,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = strings.cardExportMiniSeedTitle,
                style = MaterialTheme.typography.titleSmall,
                color = palette.cyan,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = strings.cardExportMiniSeedDesc,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )

        if (isTriaxial) {
            val chaList = siblingTraces.joinToString(", ") { it.streamKey.channel }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.cyan.copy(alpha = 0.12f))
                    .border(1.dp, palette.cyan.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Layers,
                    contentDescription = null,
                    tint = palette.cyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = String.format(Locale.US, strings.combinedTriaxialExportNotice, chaList),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Quick Preset Chips (5m, 15m, 30m, 60m, 180m)
        val presetDurations = listOf(5, 15, 30, 60, 180)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            presetDurations.forEach { mins ->
                val isSelected = selectedDurationMinutes == mins && customMinutesText == mins.toString()
                val label = if (mins >= 60) "${mins / 60}h" else "${mins}m"
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        selectedDurationMinutes = mins
                        customMinutesText = mins.toString()
                    },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.cyan.copy(alpha = 0.2f),
                        selectedLabelColor = palette.cyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mseed_duration_$mins")
                )
            }
        }

        // Custom Duration Input & Download CTA
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = customMinutesText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() }.take(5)
                    customMinutesText = filtered
                    val parsed = filtered.toIntOrNull()
                    if (parsed != null && parsed > 0) {
                        selectedDurationMinutes = parsed
                    }
                },
                label = { Text(strings.labelCustomDuration) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            )

            Button(
                onClick = { createDocLauncher.launch(suggestedFileName) },
                enabled = !exportState.isExporting && selectedDurationMinutes > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.cyan,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_export_miniseed")
            ) {
                if (exportState.isExporting) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.btnExportMiniSeed,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Feedback Banner
        val feedback = exportState.error ?: exportState.statusMessage
        if (feedback != null) {
            val isErr = exportState.error != null
            val bannerColor = if (isErr) palette.coral else palette.emerald
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(bannerColor.copy(alpha = 0.12f))
                    .border(1.dp, bannerColor.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("mseed_export_feedback")
            ) {
                Icon(
                    imageVector = if (isErr) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = bannerColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
        }
    }
}

@Composable
private fun ZoomControlChip(
    onClick: () -> Unit,
    enabled: Boolean,
    testTag: String,
    content: @Composable () -> Unit
) {
    val palette = MaterialTheme.observatoryPalette
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) palette.surfaceElevated else palette.surface,
        contentColor = if (enabled) palette.cyan else palette.textMuted.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (enabled) palette.cyan.copy(alpha = 0.45f) else palette.border.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .widthIn(min = 38.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            content()
        }
    }
}

internal data class ZoomedWaveformSlice(
    val points: List<Pair<Long, Float>>,
    val visibleStartMs: Long,
    val visibleEndMs: Long,
    val clampedCenterFraction: Float
)

internal fun computeZoomedWaveformSlice(
    allPoints: List<Pair<Long, Float>>,
    zoomLevel: Float,
    centerFraction: Float
): ZoomedWaveformSlice {
    if (allPoints.size < 2) {
        val t = allPoints.firstOrNull()?.first ?: 0L
        return ZoomedWaveformSlice(allPoints, t, t, 0.5f)
    }
    val tMin = allPoints.first().first
    val tMax = allPoints.last().first
    val totalSpan = (tMax - tMin).coerceAtLeast(1L)
    val safeZoom = zoomLevel.coerceIn(1f, 16f)
    if (safeZoom <= 1.01f) {
        return ZoomedWaveformSlice(allPoints, tMin, tMax, 0.5f)
    }

    val halfSpanFrac = 0.5f / safeZoom
    val clampedCenter = centerFraction.coerceIn(halfSpanFrac, 1f - halfSpanFrac)
    val visibleSpan = (totalSpan / safeZoom).toLong().coerceAtLeast(100L)
    val centerMs = tMin + (clampedCenter * totalSpan).toLong()
    val maxStartMs = (tMax - visibleSpan).coerceAtLeast(tMin)
    val visibleStartMs = (centerMs - visibleSpan / 2L).coerceIn(tMin, maxStartMs)
    val visibleEndMs = (visibleStartMs + visibleSpan).coerceAtMost(tMax)

    val filtered = ArrayList<Pair<Long, Float>>()
    var lastBefore: Pair<Long, Float>? = null
    var firstAfter: Pair<Long, Float>? = null
    for (p in allPoints) {
        when {
            p.first < visibleStartMs -> lastBefore = p
            p.first > visibleEndMs -> {
                if (firstAfter == null) firstAfter = p
                break
            }
            else -> filtered.add(p)
        }
    }
    if (lastBefore != null && (visibleStartMs - lastBefore.first) <= 3_000L) {
        filtered.add(0, lastBefore)
    }
    if (firstAfter != null && (firstAfter.first - visibleEndMs) <= 3_000L) {
        filtered.add(firstAfter)
    }

    return ZoomedWaveformSlice(
        points = filtered,
        visibleStartMs = visibleStartMs,
        visibleEndMs = visibleEndMs,
        clampedCenterFraction = clampedCenter
    )
}

internal fun findNearestPointForCursor(
    slice: ZoomedWaveformSlice,
    cursorFraction: Float?
): Pair<Long, Float>? {
    if (cursorFraction == null || slice.points.isEmpty()) return null
    val span = (slice.visibleEndMs - slice.visibleStartMs).coerceAtLeast(1L)
    val targetTimeMs = slice.visibleStartMs + (cursorFraction.coerceIn(0f, 1f) * span).toLong()
    var best = slice.points.first()
    var bestDiff = abs(best.first - targetTimeMs)
    for (i in 1 until slice.points.size) {
        val p = slice.points[i]
        val diff = abs(p.first - targetTimeMs)
        if (diff < bestDiff) {
            best = p
            bestDiff = diff
        }
    }
    return best
}

