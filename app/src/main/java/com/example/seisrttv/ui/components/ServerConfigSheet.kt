package com.example.seisrttv.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Surface
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.data.model.ChannelCatalogEntry
import com.example.seisrttv.data.model.PublicSeedLinkCatalog
import com.example.seisrttv.data.model.PublicSeedLinkServer
import com.example.seisrttv.data.model.StationCatalogEntry
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.data.xml.Sc3mlInventoryParser
import com.example.seisrttv.ui.InventoryImportUiState
import com.example.seisrttv.ui.ServerCatalogUiState
import com.example.seisrttv.ui.i18n.AppStrings
import com.example.seisrttv.ui.i18n.EnglishStrings
import com.example.seisrttv.ui.i18n.LocalAppStrings
import com.example.ui.theme.observatoryPalette
import java.util.Locale

private enum class ConfigTab {
    SERVER,
    ACTIVE,
    CATALOG
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerConfigSheet(
    currentHost: String,
    currentPort: Int?,
    currentStreams: List<StreamKey>,
    isStreaming: Boolean,
    inventoryImportState: InventoryImportUiState,
    stationCatalog: Map<String, StationCatalogEntry>,
    serverCatalogState: ServerCatalogUiState,
    onFetchServerCatalog: (host: String, port: Int) -> Unit,
    onClearServerCatalog: () -> Unit,
    onImportXmlFiles: (List<Uri>) -> Unit,
    onRemoveStream: (StreamKey) -> Unit,
    onClearStreams: () -> Unit,
    onConsumeImportedStreams: () -> Unit,
    onApplyConfig: (host: String, port: Int?, streams: List<StreamKey>, startAfterApply: Boolean) -> Unit,
    onStopStreaming: () -> Unit,
    onDismiss: () -> Unit,
    isWideWindow: Boolean = false
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current

    var selectedTab by remember { mutableStateOf(ConfigTab.SERVER) }
    var host by remember { mutableStateOf(currentHost) }
    var portText by remember { mutableStateOf(currentPort?.toString() ?: "") }
    var isManualHostMode by remember {
        mutableStateOf(PublicSeedLinkCatalog.resolveInitialManualMode(currentHost))
    }
    val draftStreams = remember { mutableStateListOf<StreamKey>().apply { addAll(currentStreams) } }
    var applyError by remember { mutableStateOf<String?>(null) }

    var activeSearchQuery by remember { mutableStateOf("") }
    var catalogSearchQuery by remember { mutableStateOf("") }
    var selectedNetworkFilter by remember { mutableStateOf("ALL") }
    var catalogNotice by remember { mutableStateOf<String?>(null) }
    val selectedChannelByStation = remember { mutableStateMapOf<String, ChannelCatalogEntry>() }

    // Sinkronkan stream hasil impor XML (default SHZ -> fallback Z) sekali per batch ke Stream Aktif
    LaunchedEffect(inventoryImportState.importBatchId, inventoryImportState.importedStreams) {
        if (inventoryImportState.importedStreams.isNotEmpty()) {
            for (stream in inventoryImportState.importedStreams) {
                if (draftStreams.size >= StreamKey.MAX_ACTIVE_STREAMS) break
                if (draftStreams.none { it.id == stream.id }) {
                    draftStreams.add(stream)
                }
            }
            applyError = null
            onConsumeImportedStreams()
        }
    }

    val multiXmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportXmlFiles(uris)
        }
    }

    val triggerServerCatalogFetch: () -> Unit = {
        val cleanHost = host.trim()
        if (portText.isBlank()) {
            portText = "18000"
        }
        val validPort = portText.trim().toIntOrNull()?.takeIf { it in 1..65535 }
        when {
            cleanHost.isBlank() -> {
                applyError = strings.errHostRequiredForCatalog
            }
            validPort == null -> {
                applyError = strings.errInvalidPort
            }
            else -> {
                applyError = null
                catalogNotice = null
                selectedNetworkFilter = "ALL"
                selectedTab = ConfigTab.CATALOG
                onFetchServerCatalog(cleanHost, validPort)
            }
        }
    }

    val sheetBody: @Composable (Modifier) -> Unit = { containerModifier ->
        Box(
            modifier = containerModifier,
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (isWideWindow) 860.dp else 720.dp)
                    .then(if (isWideWindow) Modifier.fillMaxHeight() else Modifier)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = if (isWideWindow) 14.dp else 0.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.configTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_server_sheet_button")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = strings.closeSheetDesc, tint = palette.textSecondary)
                    }
                }

                // 3-Tab Navigation (Server | Aktif | Katalog)
                PrimaryTabRow(
                    selectedTabIndex = selectedTab.ordinal,
                    containerColor = palette.surfaceElevated,
                    contentColor = palette.cyan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    Tab(
                        selected = selectedTab == ConfigTab.SERVER,
                        onClick = { selectedTab = ConfigTab.SERVER },
                        text = {
                            Text(
                                text = strings.tabServer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedTab == ConfigTab.SERVER) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("config_tab_server")
                    )
                    Tab(
                        selected = selectedTab == ConfigTab.ACTIVE,
                        onClick = { selectedTab = ConfigTab.ACTIVE },
                        text = {
                            Text(
                                text = String.format(Locale.US, strings.tabActivePattern, draftStreams.size, StreamKey.MAX_ACTIVE_STREAMS),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedTab == ConfigTab.ACTIVE) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("config_tab_active")
                    )
                    Tab(
                        selected = selectedTab == ConfigTab.CATALOG,
                        onClick = { selectedTab = ConfigTab.CATALOG },
                        text = {
                            val catalogLabel = if (serverCatalogState.stations.isNotEmpty()) {
                                String.format(Locale.US, strings.tabCatalogCountPattern, serverCatalogState.stations.size)
                            } else {
                                strings.tabCatalog
                            }
                            Text(
                                text = catalogLabel,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selectedTab == ConfigTab.CATALOG) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("config_tab_catalog")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tab Body (bounded flexible height so sticky footer is always reachable)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isWideWindow) {
                                Modifier.weight(1f)
                            } else {
                                Modifier
                                    .heightIn(min = 160.dp, max = 440.dp)
                                    .weight(1f, fill = false)
                            }
                        )
                ) {
                    when (selectedTab) {
                        ConfigTab.SERVER -> {
                            ServerSourceTabContent(
                                host = host,
                                portText = portText,
                                isManualHostMode = isManualHostMode,
                                draftCount = draftStreams.size,
                                inventoryImportState = inventoryImportState,
                                isFetchingCatalog = serverCatalogState.isLoading,
                                onSelectPublicServer = { preset ->
                                    val next = PublicSeedLinkCatalog.selectPreset(preset)
                                    host = next.host
                                    portText = next.portText
                                    isManualHostMode = next.isManualMode
                                    applyError = null
                                },
                                onSelectManualHostMode = {
                                    val next = PublicSeedLinkCatalog.selectManualMode(host, portText)
                                    host = next.host
                                    portText = next.portText
                                    isManualHostMode = next.isManualMode
                                    applyError = null
                                },
                                onHostChange = {
                                    host = it
                                    applyError = null
                                },
                                onPortChange = {
                                    portText = it.filter { ch -> ch.isDigit() }
                                    applyError = null
                                },
                                onFillDefaultPort = {
                                    portText = "18000"
                                    applyError = null
                                },
                                onFetchServerCatalog = triggerServerCatalogFetch,
                                onLaunchXmlPicker = {
                                    if (draftStreams.size >= StreamKey.MAX_ACTIVE_STREAMS) {
                                        applyError = String.format(Locale.US, strings.errMaxStreamsFullBeforeImportPattern, StreamKey.MAX_ACTIVE_STREAMS)
                                    } else {
                                        applyError = null
                                        multiXmlLauncher.launch(arrayOf("text/xml", "application/xml", "*/*"))
                                    }
                                },
                                onOpenActiveTab = { selectedTab = ConfigTab.ACTIVE }
                            )
                        }

                        ConfigTab.ACTIVE -> {
                            ActiveStreamsTabContent(
                                draftStreams = draftStreams,
                                stationCatalog = stationCatalog,
                                searchQuery = activeSearchQuery,
                                onSearchQueryChange = { activeSearchQuery = it },
                                onSwitchChannel = { currentStream, chosenChannel ->
                                    val updated = StreamKey(
                                        network = currentStream.network,
                                        station = currentStream.station,
                                        location = chosenChannel.location,
                                        channel = chosenChannel.channel,
                                        sampleRateHz = if (chosenChannel.sampleRateHz > 0.0) {
                                            chosenChannel.sampleRateHz
                                        } else {
                                            currentStream.sampleRateHz
                                        }
                                    )
                                    val idx = draftStreams.indexOfFirst { it.id == currentStream.id }
                                    if (idx >= 0) {
                                        if (draftStreams.any { it.id == updated.id && it.id != currentStream.id }) {
                                            applyError = String.format(Locale.US, strings.errDuplicateStreamPattern, updated.shortLabel)
                                        } else {
                                            draftStreams[idx] = updated
                                            selectedChannelByStation[updated.stationId] = chosenChannel
                                            applyError = null
                                        }
                                    }
                                },
                                onRemoveStream = { stream ->
                                    draftStreams.removeAll { it.id == stream.id }
                                    applyError = null
                                    onRemoveStream(stream)
                                },
                                onClearStreams = {
                                    draftStreams.clear()
                                    activeSearchQuery = ""
                                    applyError = null
                                    onClearStreams()
                                },
                                onGoToServer = { selectedTab = ConfigTab.SERVER }
                            )
                        }

                        ConfigTab.CATALOG -> {
                            ServerCatalogTabContent(
                                host = host,
                                portText = portText,
                                draftStreams = draftStreams,
                                serverCatalogState = serverCatalogState,
                                searchQuery = catalogSearchQuery,
                                selectedNetwork = selectedNetworkFilter,
                                noticeMessage = catalogNotice,
                                selectedChannelByStation = selectedChannelByStation,
                                onSearchQueryChange = { catalogSearchQuery = it },
                                onNetworkFilterChange = { selectedNetworkFilter = it },
                                onFetchCatalog = triggerServerCatalogFetch,
                                onClearCatalog = {
                                    catalogSearchQuery = ""
                                    selectedNetworkFilter = "ALL"
                                    catalogNotice = null
                                    applyError = null
                                    onClearServerCatalog()
                                },
                                onSelectChannelForStation = { stationEntry, channelEntry ->
                                    selectedChannelByStation[stationEntry.stationId] = channelEntry
                                    val firstIdx = draftStreams.indexOfFirst { it.stationId == stationEntry.stationId }
                                    if (firstIdx >= 0) {
                                        draftStreams.removeAll { it.stationId == stationEntry.stationId }
                                        draftStreams.add(
                                            firstIdx.coerceIn(0, draftStreams.size),
                                            StreamKey(
                                                network = stationEntry.network,
                                                station = stationEntry.station,
                                                location = channelEntry.location,
                                                channel = channelEntry.channel,
                                                sampleRateHz = channelEntry.sampleRateHz
                                            )
                                        )
                                    }
                                    catalogNotice = null
                                },
                                onToggleStation = { stationEntry, chosenChannel ->
                                    catalogNotice = toggleCatalogStationSelection(
                                        draftStreams = draftStreams,
                                        stationEntry = stationEntry,
                                        chosenChannel = chosenChannel,
                                        catalogStations = serverCatalogState.stations,
                                        selectedChannelByStation = selectedChannelByStation,
                                        strings = strings
                                    )
                                    applyError = null
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(8.dp))

                applyError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.coral,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                val validateAndApply: (Boolean) -> Unit = { startAfter ->
                    val cleanHost = host.trim()
                    val validPort = portText.trim().toIntOrNull()?.takeIf { it in 1..65535 }
                    when {
                        cleanHost.isBlank() -> {
                            selectedTab = ConfigTab.SERVER
                            applyError = strings.errHostRequired
                        }
                        validPort == null -> {
                            selectedTab = ConfigTab.SERVER
                            applyError = strings.errInvalidPort
                        }
                        draftStreams.isEmpty() -> {
                            applyError = strings.errSelectAtLeastOneStream
                        }
                        draftStreams.size > StreamKey.MAX_ACTIVE_STREAMS -> {
                            selectedTab = ConfigTab.ACTIVE
                            applyError = String.format(Locale.US, strings.errMaxStreamsPattern, StreamKey.MAX_ACTIVE_STREAMS)
                        }
                        else -> {
                            applyError = null
                            onApplyConfig(cleanHost, validPort, draftStreams.toList(), startAfter)
                        }
                    }
                }

                val hasConfigChanges = host.trim() != currentHost ||
                    portText.trim().toIntOrNull() != currentPort ||
                    draftStreams.map { it.id } != currentStreams.map { it.id }

                if (isStreaming) {
                    if (hasConfigChanges) {
                        OutlinedButton(
                            onClick = { validateAndApply(true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("apply_server_config_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = palette.cyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = String.format(Locale.US, strings.applyAndRestartBtnPattern, draftStreams.size),
                                color = palette.cyan,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Button(
                        onClick = {
                            onStopStreaming()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.coral,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("stop_streaming_button")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.stopStreamingSheetBtn,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = { validateAndApply(true) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.cyan,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("apply_server_config_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = String.format(Locale.US, strings.startStreamingSheetBtnPattern, draftStreams.size),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }

    if (isWideWindow) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                contentColor = palette.textPrimary,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 880.dp)
                    .fillMaxHeight(0.88f)
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
            ) {
                sheetBody(Modifier.fillMaxSize())
            }
        }
    } else {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ) {
            sheetBody(Modifier.fillMaxWidth())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServerSourceTabContent(
    host: String,
    portText: String,
    isManualHostMode: Boolean,
    draftCount: Int,
    inventoryImportState: InventoryImportUiState,
    isFetchingCatalog: Boolean,
    onSelectPublicServer: (PublicSeedLinkServer) -> Unit,
    onSelectManualHostMode: () -> Unit,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onFillDefaultPort: () -> Unit,
    onFetchServerCatalog: () -> Unit,
    onLaunchXmlPicker: () -> Unit,
    onOpenActiveTab: () -> Unit
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    val language = if (strings === EnglishStrings) AppLanguage.ENGLISH else AppLanguage.INDONESIAN
    val matchedPreset = remember(host) { PublicSeedLinkCatalog.findMatchingServer(host) }
    var serverMenuExpanded by remember { mutableStateOf(false) }

    val dropdownDisplayValue = when {
        isManualHostMode -> strings.manualHostOptionLabel
        matchedPreset != null -> matchedPreset.name
        else -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ExposedDropdownMenuBox(
            expanded = serverMenuExpanded,
            onExpandedChange = { serverMenuExpanded = it },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = dropdownDisplayValue,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text(strings.serverSelectorLabel) },
                placeholder = { Text(strings.selectServerPlaceholder) },
                leadingIcon = {
                    Icon(
                        imageVector = if (isManualHostMode) Icons.Outlined.Edit else Icons.Outlined.Dns,
                        contentDescription = strings.serverSelectorDropdownDesc,
                        tint = if (isManualHostMode || matchedPreset != null) palette.cyan else palette.textMuted
                    )
                },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = serverMenuExpanded)
                },
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                    .fillMaxWidth()
                    .testTag("seedlink_server_dropdown")
            )

            ExposedDropdownMenu(
                expanded = serverMenuExpanded,
                onDismissRequest = { serverMenuExpanded = false },
                containerColor = palette.surfaceElevated
            ) {
                PublicSeedLinkCatalog.servers.forEach { preset ->
                    val isSelected = !isManualHostMode && matchedPreset?.id == preset.id
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) palette.cyan else palette.textPrimary
                                )
                                Text(
                                    text = "${preset.host}:${preset.defaultPort} • ${preset.regionFor(language)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        trailingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = palette.cyan
                                )
                            }
                        } else null,
                        onClick = {
                            serverMenuExpanded = false
                            onSelectPublicServer(preset)
                        },
                        modifier = Modifier.testTag("server_preset_item_${preset.id}")
                    )
                }

                HorizontalDivider(color = palette.border)

                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = if (isManualHostMode) palette.cyan else palette.textSecondary
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = strings.manualHostOptionLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isManualHostMode) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isManualHostMode) palette.cyan else palette.textPrimary
                            )
                            Text(
                                text = strings.manualHostOptionDesc,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    },
                    trailingIcon = if (isManualHostMode) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                tint = palette.cyan
                            )
                        }
                    } else null,
                    onClick = {
                        serverMenuExpanded = false
                        onSelectManualHostMode()
                    },
                    modifier = Modifier.testTag("server_manual_mode_item")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isManualHostMode) {
                OutlinedTextField(
                    value = host,
                    onValueChange = onHostChange,
                    label = { Text(strings.hostLabel) },
                    placeholder = { Text("geofon.gfz-potsdam.de") },
                    singleLine = true,
                    trailingIcon = if (host.isNotBlank()) {
                        {
                            IconButton(
                                onClick = { onHostChange("") },
                                modifier = Modifier.testTag("clear_manual_host_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = strings.clearSearchDesc,
                                    tint = palette.textMuted
                                )
                            }
                        }
                    } else null,
                    modifier = Modifier
                        .weight(2.2f)
                        .testTag("seedlink_host_input")
                )
            } else {
                Row(
                    modifier = Modifier
                        .weight(2.2f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = strings.hostLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                        Text(
                            text = host.trim().ifBlank { "--" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            color = if (host.isNotBlank()) palette.cyan else palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onSelectManualHostMode,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("switch_to_manual_host_button")
                    ) {
                        Text(
                            text = strings.editHostManualBtn,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.cyan,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            OutlinedTextField(
                value = portText,
                onValueChange = onPortChange,
                label = { Text(strings.portLabel) },
                placeholder = { Text("18000") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .testTag("seedlink_port_input")
            )
        }

        AnimatedVisibility(visible = portText.isBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.defaultPortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
                FilterChip(
                    selected = false,
                    onClick = onFillDefaultPort,
                    label = { Text(strings.fillDefaultPortChip) },
                    modifier = Modifier.testTag("fill_default_port_chip")
                )
            }
        }

        // Source 1: Generate Stations directly from SeedLink Server (INFO STREAMS)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = strings.serverSourceTitle,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strings.serverSourceDesc,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            OutlinedButton(
                onClick = onFetchServerCatalog,
                enabled = !isFetchingCatalog,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("fetch_server_catalog_button")
            ) {
                if (isFetchingCatalog) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.cyan
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.CloudDownload,
                        contentDescription = null,
                        tint = palette.cyan
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.generateStationsBtn,
                    color = palette.cyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Source 2: Multi-file SC3ML / StationXML Import
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = strings.xmlSourceTitle,
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = String.format(Locale.US, strings.xmlSourceDescPattern, StreamKey.MAX_ACTIVE_STREAMS),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            OutlinedButton(
                onClick = onLaunchXmlPicker,
                enabled = !inventoryImportState.isImporting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("import_xml_button")
            ) {
                if (inventoryImportState.isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = palette.cyan
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.cyan
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = String.format(Locale.US, strings.importXmlBtnPattern, StreamKey.MAX_ACTIVE_STREAMS),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            inventoryImportState.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.emerald
                )
            }
            inventoryImportState.error?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.coral
                )
            }
        }

        if (draftCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.cyan.copy(alpha = 0.1f))
                    .border(0.8.dp, palette.cyan.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenActiveTab)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("jump_to_active_tab_banner"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(Locale.US, strings.stationsSelectedBannerPattern, draftCount, StreamKey.MAX_ACTIVE_STREAMS),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.manageAndChangeChannel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.cyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ActiveStreamsTabContent(
    draftStreams: List<StreamKey>,
    stationCatalog: Map<String, StationCatalogEntry>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSwitchChannel: (StreamKey, ChannelCatalogEntry) -> Unit,
    onRemoveStream: (StreamKey) -> Unit,
    onClearStreams: () -> Unit,
    onGoToServer: () -> Unit
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    val filteredStreams by remember(draftStreams, searchQuery) {
        derivedStateOf {
            val q = searchQuery.trim()
            if (q.isEmpty()) {
                draftStreams.toList()
            } else {
                draftStreams.filter { s ->
                    val desc = stationCatalog[s.stationId]?.description.orEmpty()
                    s.shortLabel.contains(q, ignoreCase = true) ||
                        s.station.contains(q, ignoreCase = true) ||
                        s.network.contains(q, ignoreCase = true) ||
                        s.channel.contains(q, ignoreCase = true) ||
                        desc.contains(q, ignoreCase = true)
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(String.format(Locale.US, strings.searchActivePlaceholderPattern, draftStreams.size)) },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.textMuted)
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Outlined.Close, contentDescription = strings.clearSearchDesc)
                        }
                    }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("active_search_input")
            )
            if (draftStreams.isNotEmpty()) {
                TextButton(
                    onClick = onClearStreams,
                    modifier = Modifier.testTag("clear_draft_streams_button")
                ) {
                    Text(strings.clearButton, color = palette.coral)
                }
            }
        }

        if (draftStreams.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Sensors,
                        contentDescription = null,
                        tint = palette.textMuted,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = strings.activeEmptyTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = strings.activeEmptySubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    OutlinedButton(onClick = onGoToServer) {
                        Text(strings.openServerTabBtn)
                    }
                }
            }
        } else if (filteredStreams.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = String.format(Locale.US, strings.searchNoMatchPattern, searchQuery),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag("active_streams_lazy_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 4.dp)
            ) {
                items(
                    items = filteredStreams,
                    key = { it.id }
                ) { stream ->
                    val catalogEntry = stationCatalog[stream.stationId]
                    val availableChannels = catalogEntry?.channels.orEmpty()
                    ActiveStreamRow(
                        stream = stream,
                        description = catalogEntry?.description.orEmpty(),
                        availableChannels = availableChannels,
                        onSelectChannel = { chosen -> onSwitchChannel(stream, chosen) },
                        onRemove = { onRemoveStream(stream) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveStreamRow(
    stream: StreamKey,
    description: String,
    availableChannels: List<ChannelCatalogEntry>,
    onSelectChannel: (ChannelCatalogEntry) -> Unit,
    onRemove: () -> Unit
) {
    val palette = MaterialTheme.observatoryPalette
    val currentDisplayChannel = if (stream.location.isBlank()) stream.channel else "${stream.location}.${stream.channel}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag("active_stream_row_${stream.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${stream.network}.${stream.station}",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        ChannelPickerPill(
            currentLabel = currentDisplayChannel,
            channels = availableChannels,
            onSelectChannel = onSelectChannel,
            testTag = "channel_picker_${stream.stationId}"
        )

        IconButton(
            onClick = onRemove,
            modifier = Modifier.testTag("remove_draft_stream_${stream.id}")
        ) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = String.format(Locale.US, LocalAppStrings.current.removeStreamDescPattern, stream.shortLabel),
                tint = palette.coral
            )
        }
    }
}

@Composable
private fun ServerCatalogTabContent(
    host: String,
    portText: String,
    draftStreams: List<StreamKey>,
    serverCatalogState: ServerCatalogUiState,
    searchQuery: String,
    selectedNetwork: String,
    noticeMessage: String?,
    selectedChannelByStation: Map<String, ChannelCatalogEntry>,
    onSearchQueryChange: (String) -> Unit,
    onNetworkFilterChange: (String) -> Unit,
    onFetchCatalog: () -> Unit,
    onClearCatalog: () -> Unit,
    onSelectChannelForStation: (StationCatalogEntry, ChannelCatalogEntry) -> Unit,
    onToggleStation: (StationCatalogEntry, ChannelCatalogEntry) -> Unit
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    val activeStreamMap by remember(draftStreams) {
        derivedStateOf { draftStreams.distinctBy { it.stationId }.associateBy { it.stationId } }
    }

    val networkCounts by remember(serverCatalogState.stations) {
        derivedStateOf {
            serverCatalogState.stations
                .groupingBy { it.network.ifBlank { "?" } }
                .eachCount()
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        }
    }

    val filteredStations by remember(serverCatalogState.stations, searchQuery, selectedNetwork) {
        derivedStateOf {
            val q = searchQuery.trim()
            serverCatalogState.stations.filter { st ->
                val netOk = selectedNetwork == "ALL" || st.network.equals(selectedNetwork, ignoreCase = true)
                val queryOk = q.isEmpty() ||
                    st.station.contains(q, ignoreCase = true) ||
                    st.network.contains(q, ignoreCase = true) ||
                    st.description.contains(q, ignoreCase = true) ||
                    st.channels.any { it.channel.contains(q, ignoreCase = true) }
                netOk && queryOk
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Server target + refresh + clear bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val targetLabel = serverCatalogState.fetchedHostPort
                ?: "${host.trim().ifBlank { "--" }}:${portText.trim().ifBlank { "18000" }}"
            Text(
                text = String.format(Locale.US, strings.serverPrefixPattern, targetLabel),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (serverCatalogState.stations.isNotEmpty() && !serverCatalogState.isLoading) {
                    TextButton(
                        onClick = onClearCatalog,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("clear_catalog_button")
                    ) {
                        Text(
                            text = strings.clearCatalogBtn,
                            color = palette.coral,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                OutlinedButton(
                    onClick = onFetchCatalog,
                    enabled = !serverCatalogState.isLoading,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("refresh_catalog_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.cyan
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (serverCatalogState.stations.isEmpty()) strings.fetchCatalogBtn else strings.reloadCatalogBtn,
                        color = palette.cyan,
                        fontSize = 12.sp
                    )
                }
            }
        }

        noticeMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = palette.amber
            )
        }

        serverCatalogState.error?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = palette.coral
            )
        }

        when {
            serverCatalogState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = palette.cyan)
                        Text(
                            text = strings.fetchingCatalogLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            serverCatalogState.stations.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudDownload,
                            contentDescription = null,
                            tint = palette.cyan,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = strings.catalogEmptyTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = strings.catalogEmptySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Button(
                            onClick = onFetchCatalog,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.cyan,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(strings.catalogFetchCta, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            else -> {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(strings.searchCatalogPlaceholder) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.textMuted)
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = strings.clearSearchDesc)
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("catalog_search_input")
                )

                // Network Filter Chips
                if (networkCounts.size > 1) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedNetwork == "ALL",
                                onClick = { onNetworkFilterChange("ALL") },
                                label = {
                                    Text(
                                        String.format(Locale.US, strings.allNetworksChipPattern, serverCatalogState.stations.size),
                                        fontSize = 11.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.cyan.copy(alpha = 0.2f),
                                    selectedLabelColor = palette.cyan
                                )
                            )
                        }
                        items(networkCounts, key = { it.key }) { (net, count) ->
                            val isSelected = selectedNetwork.equals(net, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { onNetworkFilterChange(if (isSelected) "ALL" else net) },
                                label = { Text("$net ($count)", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.cyan.copy(alpha = 0.2f),
                                    selectedLabelColor = palette.cyan
                                )
                            )
                        }
                    }
                }

                if (filteredStations.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.catalogNoMatch,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .testTag("catalog_stations_lazy_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        items(
                            items = filteredStations,
                            key = { it.stationId }
                        ) { entry ->
                            val activeStream = activeStreamMap[entry.stationId]
                            val isChecked = activeStream != null
                            val resolvedChannel = remember(entry, activeStream, selectedChannelByStation[entry.stationId]) {
                                when {
                                    activeStream != null -> {
                                        entry.channels.firstOrNull {
                                            it.location.equals(activeStream.location, ignoreCase = true) &&
                                                it.channel.equals(activeStream.channel, ignoreCase = true)
                                        } ?: ChannelCatalogEntry(activeStream.location, activeStream.channel)
                                    }
                                    selectedChannelByStation[entry.stationId] != null -> {
                                        selectedChannelByStation.getValue(entry.stationId)
                                    }
                                    else -> {
                                        val pref = Sc3mlInventoryParser.selectPreferredXmlStream(entry)
                                        if (pref != null) {
                                            entry.channels.firstOrNull {
                                                it.location == pref.location && it.channel == pref.channel
                                            } ?: entry.channels.first()
                                        } else {
                                            entry.channels.first()
                                        }
                                    }
                                }
                            }

                            CatalogStationRow(
                                entry = entry,
                                isChecked = isChecked,
                                selectedChannel = resolvedChannel,
                                onToggle = { onToggleStation(entry, resolvedChannel) },
                                onSelectChannel = { chosen -> onSelectChannelForStation(entry, chosen) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogStationRow(
    entry: StationCatalogEntry,
    isChecked: Boolean,
    selectedChannel: ChannelCatalogEntry,
    onToggle: () -> Unit,
    onSelectChannel: (ChannelCatalogEntry) -> Unit
) {
    val palette = MaterialTheme.observatoryPalette
    val borderColor = if (isChecked) palette.cyan.copy(alpha = 0.65f) else palette.border
    val bgColor = if (isChecked) palette.cyan.copy(alpha = 0.08f) else palette.surfaceElevated

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(start = 4.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)
            .testTag("catalog_station_${entry.stationId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = isChecked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = palette.cyan,
                uncheckedColor = palette.textMuted
            )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${entry.network}.${entry.station}",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.description.isNotBlank()) {
                Text(
                    text = entry.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        ChannelPickerPill(
            currentLabel = selectedChannel.displayLabel,
            channels = entry.channels,
            onSelectChannel = onSelectChannel,
            testTag = "catalog_channel_${entry.stationId}"
        )
    }
}

@Composable
private fun ChannelPickerPill(
    currentLabel: String,
    channels: List<ChannelCatalogEntry>,
    onSelectChannel: (ChannelCatalogEntry) -> Unit,
    testTag: String
) {
    val palette = MaterialTheme.observatoryPalette
    var expanded by remember { mutableStateOf(false) }
    val canPick = channels.size > 1

    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(palette.surface)
                .border(
                    1.dp,
                    if (canPick) palette.cyan.copy(alpha = 0.55f) else palette.border,
                    RoundedCornerShape(6.dp)
                )
                .then(
                    if (canPick) Modifier.clickable { expanded = true } else Modifier
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (canPick) palette.cyan else palette.textPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (canPick) {
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = LocalAppStrings.current.pickChannelDesc,
                    tint = palette.cyan,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            channels.forEach { ch ->
                val isSelected = ch.displayLabel.equals(currentLabel, ignoreCase = true)
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = ch.displayLabel,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) palette.cyan else palette.textPrimary
                            )
                            if (ch.sampleRateHz > 0.0) {
                                Text(
                                    text = "${ch.sampleRateHz.toInt()} Hz",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectChannel(ch)
                    }
                )
            }
        }
    }
}

internal fun toggleCatalogStationSelection(
    draftStreams: MutableList<StreamKey>,
    stationEntry: StationCatalogEntry,
    chosenChannel: ChannelCatalogEntry,
    catalogStations: List<StationCatalogEntry>,
    selectedChannelByStation: MutableMap<String, ChannelCatalogEntry>,
    strings: AppStrings
): String? {
    val alreadyExists = draftStreams.any { it.stationId == stationEntry.stationId }
    if (alreadyExists) {
        draftStreams.removeAll { it.stationId == stationEntry.stationId }
        val remainingStationIds = draftStreams.map { it.stationId }.distinct()
        if (remainingStationIds.size == 1 && draftStreams.size == 1) {
            val remainingId = remainingStationIds.first()
            val remainingEntry = catalogStations.firstOrNull { it.stationId == remainingId }
            if (remainingEntry != null) {
                val triaxial = Sc3mlInventoryParser.selectTriaxialStreams(remainingEntry)
                if (triaxial.size >= 2) {
                    draftStreams.clear()
                    draftStreams.addAll(triaxial)
                    selectedChannelByStation[remainingEntry.stationId] =
                        remainingEntry.channels.firstOrNull {
                            it.channel.equals(triaxial.first().channel, ignoreCase = true)
                        } ?: remainingEntry.channels.first()
                    return String.format(
                        Locale.US,
                        strings.modeTriaxialActivePattern,
                        remainingEntry.station,
                        triaxial.joinToString(", ") { it.channel }
                    )
                }
            }
        }
        return null
    }

    if (draftStreams.isEmpty()) {
        val triaxial = Sc3mlInventoryParser.selectTriaxialStreams(stationEntry)
        return if (triaxial.size >= 2) {
            draftStreams.addAll(triaxial)
            selectedChannelByStation[stationEntry.stationId] =
                stationEntry.channels.firstOrNull {
                    it.channel.equals(triaxial.first().channel, ignoreCase = true)
                } ?: chosenChannel
            String.format(
                Locale.US,
                strings.modeTriaxialActivePattern,
                stationEntry.station,
                triaxial.joinToString(", ") { it.channel }
            )
        } else {
            draftStreams.add(
                StreamKey(
                    network = stationEntry.network,
                    station = stationEntry.station,
                    location = chosenChannel.location,
                    channel = chosenChannel.channel,
                    sampleRateHz = chosenChannel.sampleRateHz
                )
            )
            selectedChannelByStation[stationEntry.stationId] = chosenChannel
            null
        }
    }

    val existingStationIds = draftStreams.map { it.stationId }.distinct()
    if (existingStationIds.size == 1) {
        val firstStaId = existingStationIds.first()
        val firstStaStreams = draftStreams.filter { it.stationId == firstStaId }
        if (firstStaStreams.size > 1) {
            val preferred = selectedChannelByStation[firstStaId]
            val kept = firstStaStreams.firstOrNull {
                preferred != null &&
                    it.channel.equals(preferred.channel, ignoreCase = true) &&
                    it.location.equals(preferred.location, ignoreCase = true)
            } ?: firstStaStreams.first()
            val insertIdx = draftStreams.indexOfFirst { it.stationId == firstStaId }.coerceAtLeast(0)
            draftStreams.removeAll { it.stationId == firstStaId }
            draftStreams.add(insertIdx.coerceIn(0, draftStreams.size), kept)
        }
    }

    if (draftStreams.size >= StreamKey.MAX_ACTIVE_STREAMS) {
        return String.format(Locale.US, strings.errMaxStreamsReachedCatalogPattern, StreamKey.MAX_ACTIVE_STREAMS)
    }

    draftStreams.add(
        StreamKey(
            network = stationEntry.network,
            station = stationEntry.station,
            location = chosenChannel.location,
            channel = chosenChannel.channel,
            sampleRateHz = chosenChannel.sampleRateHz
        )
    )
    selectedChannelByStation[stationEntry.stationId] = chosenChannel
    return null
}

