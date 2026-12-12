package com.example.seisrttv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seisrttv.ui.components.AboutBookDialog
import com.example.seisrttv.ui.components.OperatorControlDock
import com.example.seisrttv.ui.components.ServerConfigSheet
import com.example.seisrttv.ui.components.TelemetryTopBar
import com.example.seisrttv.ui.components.TraceDetailContent
import com.example.seisrttv.ui.components.TraceDetailSheet
import com.example.seisrttv.ui.components.TraceRowItem
import com.example.seisrttv.ui.components.UtcTimeAxisBar
import com.example.seisrttv.ui.i18n.LocalAppStrings
import com.example.ui.theme.observatoryPalette

@Composable
fun ScrttvScreen(
    viewModel: ScrttvViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current

    BackHandler(enabled = uiState.showAboutSheet || uiState.selectedTraceKey != null || uiState.showServerSheet) {
        when {
            uiState.showAboutSheet -> viewModel.openAboutSheet(false)
            uiState.selectedTraceKey != null -> viewModel.selectTraceForDetail(null)
            uiState.showServerSheet -> viewModel.openServerSheet(false)
        }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.Escape -> when {
                        uiState.showAboutSheet -> {
                            viewModel.openAboutSheet(false)
                            true
                        }
                        uiState.showServerSheet -> {
                            viewModel.openServerSheet(false)
                            true
                        }
                        uiState.selectedTraceKey != null -> {
                            viewModel.selectTraceForDetail(null)
                            true
                        }
                        else -> false
                    }
                    Key.F1 -> {
                        viewModel.openAboutSheet(true)
                        true
                    }
                    Key.Spacebar -> if (!uiState.showAboutSheet && !uiState.showServerSheet) {
                        viewModel.toggleStreaming()
                        true
                    } else false
                    Key.DirectionLeft -> if (!uiState.showAboutSheet && !uiState.showServerSheet && uiState.traces.isNotEmpty()) {
                        viewModel.panTimeWindowBy(-(uiState.timeWindow.durationMs / 6L).coerceAtLeast(1_000L))
                        true
                    } else false
                    Key.DirectionRight -> if (!uiState.showAboutSheet && !uiState.showServerSheet && uiState.traces.isNotEmpty()) {
                        viewModel.panTimeWindowBy((uiState.timeWindow.durationMs / 6L).coerceAtLeast(1_000L))
                        true
                    } else false
                    else -> false
                }
            }
    ) {
        val isWideDialogWindow = maxWidth >= 600.dp
        val isWideScreen = maxWidth >= 840.dp
        val canUseGridLayout = maxWidth >= 960.dp && uiState.traces.size > 1
        val useGridMode = canUseGridLayout && uiState.isGridLayoutEnabled
        val isCompactHeight = maxHeight < 500.dp
        val showDesktopHints = maxWidth >= 1000.dp && !isCompactHeight

        Column(modifier = Modifier.fillMaxSize()) {
            TelemetryTopBar(
                uiState = uiState,
                onToggleStreaming = viewModel::toggleStreaming,
                onOpenServerConfig = { viewModel.openServerSheet(true) },
                onOpenAbout = { viewModel.openAboutSheet(true) },
                onToggleTheme = viewModel::toggleTheme,
                onToggleLanguage = viewModel::toggleLanguage,
                isCompactHeight = isCompactHeight
            )

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val selectedKey = uiState.selectedTraceKey
                val selectedTrace = selectedKey?.let { key ->
                    uiState.traces.firstOrNull { it.streamKey.id == key.id }
                }
                val showSidePane = isWideScreen && selectedTrace != null

                val stationRailWidth = when {
                    useGridMode -> 104.dp
                    maxWidth >= 600.dp -> 122.dp
                    maxWidth < 360.dp -> 86.dp
                    else -> 98.dp
                }
                val availableTraceAreaHeight = (maxHeight - 26.dp).coerceAtLeast(140.dp)
                val rowUnits = if (useGridMode) {
                    ((uiState.traces.size + 1) / 2).coerceAtLeast(1)
                } else {
                    uiState.traces.size.coerceAtLeast(1)
                }
                val minRowHeight = if (maxHeight < 460.dp) 54.dp else 64.dp
                val maxRowHeight = if (maxHeight >= 720.dp) 152.dp else 128.dp
                val dynamicRowHeight = (availableTraceAreaHeight / rowUnits).coerceIn(minRowHeight, maxRowHeight)

                val density = LocalDensity.current
                val tracePaneWidth = if (showSidePane) (maxWidth * 0.64f) else maxWidth
                val singleColumnCanvasWidth = if (useGridMode) (tracePaneWidth / 2f) else tracePaneWidth
                val traceAreaWidthPx = with(density) { (singleColumnCanvasWidth - stationRailWidth).toPx().coerceAtLeast(100f) }

                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(if (showSidePane) 0.64f else 1f)
                            .fillMaxHeight()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (useGridMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    UtcTimeAxisBar(
                                        stationRailWidth = stationRailWidth,
                                        windowStartMs = uiState.windowStartMs,
                                        windowEndMs = uiState.windowEndMs,
                                        isLiveFollowing = uiState.isLiveFollowing,
                                        modifier = Modifier.weight(1f)
                                    )
                                    UtcTimeAxisBar(
                                        stationRailWidth = stationRailWidth,
                                        windowStartMs = uiState.windowStartMs,
                                        windowEndMs = uiState.windowEndMs,
                                        isLiveFollowing = uiState.isLiveFollowing,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                UtcTimeAxisBar(
                                    stationRailWidth = stationRailWidth,
                                    windowStartMs = uiState.windowStartMs,
                                    windowEndMs = uiState.windowEndMs,
                                    isLiveFollowing = uiState.isLiveFollowing
                                )
                            }

                        if (uiState.traces.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.widthIn(max = 420.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.GraphicEq,
                                        contentDescription = null,
                                        tint = palette.cyan,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = strings.emptyTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = strings.emptySubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = { viewModel.openServerSheet(true) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.cyan,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("empty_configure_button")
                                    ) {
                                        Icon(Icons.Outlined.Dns, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = strings.emptyConfigureCta,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else if (useGridMode) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(uiState.timeWindow, traceAreaWidthPx) {
                                        detectHorizontalDragGestures { change, dragAmount ->
                                            change.consume()
                                            val spanMs = uiState.timeWindow.durationMs
                                            val deltaMs = (-(dragAmount / traceAreaWidthPx) * spanMs).toLong()
                                            if (deltaMs != 0L) {
                                                viewModel.panTimeWindowBy(deltaMs)
                                            }
                                        }
                                    }
                                    .testTag("trace_grid")
                            ) {
                                gridItemsIndexed(
                                    items = uiState.traces,
                                    key = { _, item -> item.streamKey.id }
                                ) { index, trace ->
                                    TraceRowItem(
                                        trace = trace,
                                        index = index,
                                        stationRailWidth = stationRailWidth,
                                        rowHeight = dynamicRowHeight,
                                        windowStartMs = uiState.windowStartMs,
                                        windowEndMs = uiState.windowEndMs,
                                        onClick = { viewModel.selectTraceForDetail(trace.streamKey) }
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(uiState.timeWindow, traceAreaWidthPx) {
                                        detectHorizontalDragGestures { change, dragAmount ->
                                            change.consume()
                                            val spanMs = uiState.timeWindow.durationMs
                                            val deltaMs = (-(dragAmount / traceAreaWidthPx) * spanMs).toLong()
                                            if (deltaMs != 0L) {
                                                viewModel.panTimeWindowBy(deltaMs)
                                            }
                                        }
                                    }
                                    .testTag("trace_list")
                            ) {
                                itemsIndexed(
                                    items = uiState.traces,
                                    key = { _, item -> item.streamKey.id }
                                ) { index, trace ->
                                    TraceRowItem(
                                        trace = trace,
                                        index = index,
                                        stationRailWidth = stationRailWidth,
                                        rowHeight = dynamicRowHeight,
                                        windowStartMs = uiState.windowStartMs,
                                        windowEndMs = uiState.windowEndMs,
                                        onClick = { viewModel.selectTraceForDetail(trace.streamKey) }
                                    )
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !uiState.isLiveFollowing && uiState.traces.isNotEmpty(),
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                    ) {
                        Button(
                            onClick = viewModel::snapToLive,
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.amber,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("snap_to_live_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FastForward,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.backToLive,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Tablet / wide-screen side-by-side detail pane
                if (showSidePane) {
                    val key = selectedTrace.streamKey
                    val detailPoints = remember(
                        key,
                        uiState.windowStartMs,
                        uiState.windowEndMs,
                        selectedTrace.packetCount,
                        uiState.filterPreset
                    ) {
                        viewModel.extractDetailPoints(key)
                    }
                    val stationSiblings = remember(selectedTrace.streamKey.stationId, uiState.traces) {
                        uiState.traces.filter { it.streamKey.stationId == selectedTrace.streamKey.stationId }
                    }
                    Box(
                        modifier = Modifier
                            .weight(0.36f)
                            .widthIn(max = 480.dp)
                            .fillMaxHeight()
                            .background(palette.surface)
                            .border(1.dp, palette.border)
                    ) {
                        TraceDetailContent(
                            trace = selectedTrace,
                            points = detailPoints,
                            filterPreset = uiState.filterPreset,
                            language = uiState.appLanguage,
                            canRemoveStream = true,
                            onRemoveStream = { viewModel.removeStream(key) },
                            onDismiss = { viewModel.selectTraceForDetail(null) },
                            siblingTraces = stationSiblings,
                            onSelectComponent = { newKey -> viewModel.selectTraceForDetail(newKey) },
                            exportState = uiState.miniSeedExportState,
                            onExportMiniSeed = { targetKey, durationMins, uri ->
                                viewModel.exportStationMiniSeed(targetKey, durationMins, uri)
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp)
                        )
                    }
                }
            }

            // Compact-screen modal detail sheet
            if (!isWideScreen && selectedTrace != null) {
                val key = selectedTrace.streamKey
                val detailPoints = remember(
                    key,
                    uiState.windowStartMs,
                    uiState.windowEndMs,
                    selectedTrace.packetCount,
                    uiState.filterPreset
                ) {
                    viewModel.extractDetailPoints(key)
                }
                val stationSiblings = remember(selectedTrace.streamKey.stationId, uiState.traces) {
                    uiState.traces.filter { it.streamKey.stationId == selectedTrace.streamKey.stationId }
                }
                TraceDetailSheet(
                    trace = selectedTrace,
                    points = detailPoints,
                    filterPreset = uiState.filterPreset,
                    language = uiState.appLanguage,
                    canRemoveStream = true,
                    onRemoveStream = { viewModel.removeStream(key) },
                    onDismiss = { viewModel.selectTraceForDetail(null) },
                    siblingTraces = stationSiblings,
                    onSelectComponent = { newKey -> viewModel.selectTraceForDetail(newKey) },
                    exportState = uiState.miniSeedExportState,
                    onExportMiniSeed = { targetKey, durationMins, uri ->
                        viewModel.exportStationMiniSeed(targetKey, durationMins, uri)
                    }
                )
            }
        }

        OperatorControlDock(
            selectedWindow = uiState.timeWindow,
            selectedFilter = uiState.filterPreset,
            selectedGain = uiState.gainMode,
            onSelectWindow = viewModel::setTimeWindow,
            onSelectFilter = viewModel::setFilterPreset,
            onSelectGain = viewModel::setGainMode,
            showLayoutToggle = canUseGridLayout,
            isGridLayout = uiState.isGridLayoutEnabled,
            onToggleGridLayout = viewModel::toggleGridLayout,
            showDesktopHints = showDesktopHints
        )
    }

    if (uiState.showServerSheet) {
        ServerConfigSheet(
            currentHost = uiState.serverHost,
            currentPort = uiState.serverPort,
            currentStreams = uiState.streams,
            isStreaming = uiState.isStreaming,
            inventoryImportState = uiState.inventoryImportState,
            stationCatalog = uiState.stationCatalog,
            serverCatalogState = uiState.serverCatalogState,
            onFetchServerCatalog = viewModel::fetchServerCatalog,
            onClearServerCatalog = viewModel::clearServerCatalog,
            onImportXmlFiles = viewModel::importSc3mlFiles,
            onRemoveStream = viewModel::removeStream,
            onClearStreams = viewModel::clearAllStreams,
            onConsumeImportedStreams = viewModel::consumeImportedStreams,
            onApplyConfig = { h, p, s, startAfter ->
                viewModel.applyServerConfig(h, p, s, startAfter)
            },
            onStopStreaming = viewModel::stopStreaming,
            onDismiss = { viewModel.openServerSheet(false) },
            isWideWindow = isWideDialogWindow
        )
    }

    if (uiState.showAboutSheet) {
        AboutBookDialog(
            language = uiState.appLanguage,
            isWideWindow = isWideDialogWindow,
            pdfExportState = uiState.pdfExportState,
            onExportPdf = viewModel::exportBookPdf,
            onDismiss = { viewModel.openAboutSheet(false) }
        )
    }
    }
}
