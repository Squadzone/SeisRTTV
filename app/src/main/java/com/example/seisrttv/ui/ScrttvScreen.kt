package com.example.seisrttv.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seisrttv.ui.components.BackgroundSettingsSheet
import com.example.seisrttv.ui.components.OperatorControlDock
import com.example.seisrttv.ui.components.ServerConfigSheet
import com.example.seisrttv.ui.components.TelemetryTopBar
import com.example.seisrttv.ui.components.TraceDetailContent
import com.example.seisrttv.ui.components.TraceDetailSheet
import com.example.seisrttv.ui.components.TraceRowItem
import com.example.seisrttv.ui.components.UtcTimeAxisBar
import com.example.ui.theme.observatoryPalette

@Composable
fun ScrttvScreen(
    viewModel: ScrttvViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = MaterialTheme.observatoryPalette
    val context = LocalContext.current

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshNotificationIfStreaming()
        }
    }

    val requestNotifPermissionIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            uiState.foregroundEnabled &&
            uiState.notificationEnabled &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = uiState.selectedTraceKey != null || uiState.showServerSheet || uiState.showSettingsSheet) {
        when {
            uiState.selectedTraceKey != null -> viewModel.selectTraceForDetail(null)
            uiState.showServerSheet -> viewModel.openServerSheet(false)
            uiState.showSettingsSheet -> viewModel.openSettingsSheet(false)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        TelemetryTopBar(
            uiState = uiState,
            onToggleLive = viewModel::toggleLiveFollow,
            onToggleStreaming = {
                if (!uiState.isStreaming) {
                    requestNotifPermissionIfNeeded()
                }
                viewModel.toggleStreaming()
            },
            onReconnect = {
                requestNotifPermissionIfNeeded()
                viewModel.onRefreshOrReconnectClicked()
            },
            onOpenServerConfig = { viewModel.openServerSheet(true) },
            onToggleTheme = viewModel::toggleTheme,
            onOpenSettings = { viewModel.openSettingsSheet(true) }
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWideScreen = maxWidth >= 840.dp
            val selectedKey = uiState.selectedTraceKey
            val selectedTrace = selectedKey?.let { key ->
                uiState.traces.firstOrNull { it.streamKey.id == key.id }
            }
            val showSidePane = isWideScreen && selectedTrace != null

            val stationRailWidth = when {
                maxWidth >= 600.dp -> 122.dp
                maxWidth < 360.dp -> 86.dp
                else -> 98.dp
            }
            val availableTraceAreaHeight = (maxHeight - 26.dp).coerceAtLeast(140.dp)
            val traceCount = uiState.traces.size.coerceAtLeast(1)
            val minRowHeight = if (maxHeight < 460.dp) 54.dp else 64.dp
            val dynamicRowHeight = (availableTraceAreaHeight / traceCount).coerceIn(minRowHeight, 128.dp)

            val density = LocalDensity.current
            val tracePaneWidth = if (showSidePane) maxWidth * 0.62f else maxWidth
            val traceAreaWidthPx = with(density) { (tracePaneWidth - stationRailWidth).toPx().coerceAtLeast(100f) }

            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(if (showSidePane) 0.62f else 1f)
                        .fillMaxHeight()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        UtcTimeAxisBar(
                            stationRailWidth = stationRailWidth,
                            windowStartMs = uiState.windowStartMs,
                            windowEndMs = uiState.windowEndMs,
                            isLiveFollowing = uiState.isLiveFollowing
                        )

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
                                        text = "Belum Ada Stream SeedLink Aktif",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Masukkan IP/Port SeedLink dan pilih stasiun atau impor banyak file SC3ML / Inventory XML SeisComP.",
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
                                            text = "Konfigurasi Server & Import XML",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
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
                                text = "KEMBALI KE LIVE",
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
                    Box(
                        modifier = Modifier
                            .weight(0.38f)
                            .fillMaxHeight()
                            .background(palette.surface)
                            .border(1.dp, palette.border)
                    ) {
                        TraceDetailContent(
                            trace = selectedTrace,
                            points = detailPoints,
                            filterPreset = uiState.filterPreset,
                            canRemoveStream = true,
                            onRemoveStream = { viewModel.removeStream(key) },
                            onDismiss = { viewModel.selectTraceForDetail(null) },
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
                TraceDetailSheet(
                    trace = selectedTrace,
                    points = detailPoints,
                    filterPreset = uiState.filterPreset,
                    canRemoveStream = true,
                    onRemoveStream = { viewModel.removeStream(key) },
                    onDismiss = { viewModel.selectTraceForDetail(null) }
                )
            }
        }

        OperatorControlDock(
            selectedWindow = uiState.timeWindow,
            selectedFilter = uiState.filterPreset,
            selectedGain = uiState.gainMode,
            onSelectWindow = viewModel::setTimeWindow,
            onSelectFilter = viewModel::setFilterPreset,
            onSelectGain = viewModel::setGainMode
        )
    }

    if (uiState.showServerSheet) {
        ServerConfigSheet(
            currentHost = uiState.serverHost,
            currentPort = uiState.serverPort,
            currentStreams = uiState.streams,
            isStreaming = uiState.isStreaming,
            catalogState = uiState.catalogState,
            inventoryImportState = uiState.inventoryImportState,
            onLoadCatalog = viewModel::loadStationCatalog,
            onImportXmlFiles = viewModel::importSc3mlFiles,
            onRemoveStream = viewModel::removeStream,
            onClearStreams = viewModel::clearAllStreams,
            onConsumeImportedStreams = viewModel::consumeImportedStreams,
            onApplyConfig = { h, p, s, startAfter ->
                if (startAfter) {
                    requestNotifPermissionIfNeeded()
                }
                viewModel.applyServerConfig(h, p, s, startAfter)
            },
            onStopStreaming = viewModel::stopStreaming,
            onDismiss = { viewModel.openServerSheet(false) }
        )
    }

    if (uiState.showSettingsSheet) {
        BackgroundSettingsSheet(
            backgroundEnabled = uiState.backgroundEnabled,
            foregroundEnabled = uiState.foregroundEnabled,
            notificationEnabled = uiState.notificationEnabled,
            batteryOptimizationAllowed = uiState.batteryOptimizationAllowed,
            onBackgroundChanged = { bg -> viewModel.updateBackgroundSettings(bg, uiState.foregroundEnabled, uiState.notificationEnabled, uiState.batteryOptimizationAllowed) },
            onForegroundChanged = { fg -> viewModel.updateBackgroundSettings(uiState.backgroundEnabled, fg, uiState.notificationEnabled, uiState.batteryOptimizationAllowed) },
            onNotificationChanged = { notif -> viewModel.updateBackgroundSettings(uiState.backgroundEnabled, uiState.foregroundEnabled, notif, uiState.batteryOptimizationAllowed) },
            onBatteryOptimizationChanged = { bat -> viewModel.updateBackgroundSettings(uiState.backgroundEnabled, uiState.foregroundEnabled, uiState.notificationEnabled, bat) },
            onDismiss = { viewModel.openSettingsSheet(false) }
        )
    }
}
