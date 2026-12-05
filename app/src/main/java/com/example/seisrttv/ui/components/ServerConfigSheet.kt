package com.example.seisrttv.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.seisrttv.data.model.StationCatalogEntry
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.ui.CatalogUiState
import com.example.seisrttv.ui.InventoryImportUiState
import com.example.ui.theme.ObservatoryBg
import com.example.ui.theme.ObservatoryBorder
import com.example.ui.theme.ObservatorySurface
import com.example.ui.theme.ObservatorySurfaceElevated
import com.example.ui.theme.SeismicCoral
import com.example.ui.theme.SeismicCyan
import com.example.ui.theme.SeismicEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ServerConfigSheet(
    currentHost: String,
    currentPort: Int?,
    currentStreams: List<StreamKey>,
    catalogState: CatalogUiState,
    inventoryImportState: InventoryImportUiState,
    onLoadCatalog: (String, String) -> Unit,
    onImportXmlFiles: (List<Uri>) -> Unit,
    onClearImportedInventory: () -> Unit,
    onApplyConfig: (host: String, port: Int?, streams: List<StreamKey>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var host by remember { mutableStateOf(currentHost) }
    var portText by remember { mutableStateOf(currentPort?.toString() ?: "") }
    val draftStreams = remember { mutableStateListOf<StreamKey>().apply { addAll(currentStreams) } }
    var manualStreamInput by remember { mutableStateOf("") }
    var manualError by remember { mutableStateOf<String?>(null) }
    var applyError by remember { mutableStateOf<String?>(null) }
    var stationSearchQuery by remember { mutableStateOf("") }
    // 0 = Inventori XML (SC3ML), 1 = Katalog Server (INFO STREAMS)
    var sourceTab by remember {
        mutableIntStateOf(
            if (inventoryImportState.stations.isNotEmpty() || catalogState.stations.isEmpty()) 0 else 1
        )
    }

    val multiXmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            sourceTab = 0
            onImportXmlFiles(uris)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObservatorySurface,
        contentColor = TextPrimary
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Konfigurasi SeedLink & SC3ML",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_server_sheet_button")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = TextSecondary)
                    }
                }
            }

            // Host & Port Inputs (empty by default)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = {
                            host = it
                            applyError = null
                        },
                        label = { Text("IP / Host SeedLink") },
                        placeholder = { Text("contoh: 10.0.0.10") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(2.2f)
                            .testTag("seedlink_host_input")
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = {
                            portText = it.filter { ch -> ch.isDigit() }
                            applyError = null
                        },
                        label = { Text("Port") },
                        placeholder = { Text("18000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("seedlink_port_input")
                    )
                }
            }

            // Active Draft Streams
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Stream Aktif (${draftStreams.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    if (draftStreams.isNotEmpty()) {
                        TextButton(
                            onClick = { draftStreams.clear() },
                            modifier = Modifier.testTag("clear_draft_streams_button")
                        ) {
                            Text("Kosongkan", color = TextMuted)
                        }
                    }
                }
                if (draftStreams.isEmpty()) {
                    Text(
                        text = "Belum ada stream dipilih. Impor file SC3ML/XML, muat dari server, atau tambah manual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        draftStreams.forEach { stream ->
                            FilterChip(
                                selected = true,
                                onClick = {
                                    draftStreams.removeAll { it.id == stream.id }
                                },
                                label = {
                                    Text(
                                        text = stream.shortLabel,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Hapus ${stream.shortLabel}",
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.testTag("draft_stream_${stream.id}")
                            )
                        }
                    }
                }
            }

            // Manual Add Stream
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = manualStreamInput,
                        onValueChange = {
                            manualStreamInput = it.uppercase()
                            manualError = null
                        },
                        label = { Text("Tambah manual (NET.STA.LOC.CHA)") },
                        singleLine = true,
                        isError = manualError != null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_stream_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val parsed = StreamKey.parse(manualStreamInput)
                            if (parsed == null || parsed.network.isBlank() || parsed.station.isBlank() || parsed.channel.isBlank()) {
                                manualError = "Format harus NET.STA.LOC.CHA atau NET.STA.CHA"
                            } else {
                                if (draftStreams.none { it.id == parsed.id }) {
                                    draftStreams.add(parsed)
                                }
                                manualStreamInput = ""
                                applyError = null
                            }
                        },
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("add_manual_stream_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Tambah stream")
                    }
                }
                manualError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = SeismicCoral,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Source Actions: Multi-file SC3ML/Inventory XML Import & INFO STREAMS
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            multiXmlLauncher.launch(arrayOf("text/xml", "application/xml", "*/*"))
                        },
                        enabled = !inventoryImportState.isImporting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("import_xml_button")
                    ) {
                        if (inventoryImportState.isImporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = SeismicCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.UploadFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = SeismicCyan
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Import XML",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            sourceTab = 1
                            onLoadCatalog(host, portText)
                        },
                        enabled = !catalogState.isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("load_catalog_button")
                    ) {
                        if (catalogState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = SeismicCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.TravelExplore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = SeismicEmerald
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Muat Stasiun",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Source Switcher & Feedback
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = sourceTab == 0,
                        onClick = { sourceTab = 0 },
                        label = { Text("Inventori XML (${inventoryImportState.stations.size})") },
                        modifier = Modifier.testTag("tab_xml_inventory")
                    )
                    FilterChip(
                        selected = sourceTab == 1,
                        onClick = { sourceTab = 1 },
                        label = { Text("INFO Server (${catalogState.stations.size})") },
                        modifier = Modifier.testTag("tab_server_catalog")
                    )
                }

                if (sourceTab == 0) {
                    inventoryImportState.statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = SeismicEmerald,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    inventoryImportState.error?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = SeismicCoral,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                } else {
                    catalogState.error?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = SeismicCoral,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            val activeCatalog: List<StationCatalogEntry> =
                if (sourceTab == 0) inventoryImportState.stations else catalogState.stations

            if (activeCatalog.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = stationSearchQuery,
                            onValueChange = { stationSearchQuery = it },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            label = { Text("Cari stasiun (${activeCatalog.size})") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("catalog_search_input")
                        )
                        if (sourceTab == 0) {
                            IconButton(
                                onClick = onClearImportedInventory,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("clear_xml_inventory_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = "Hapus daftar inventori XML",
                                    tint = TextMuted
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            for (st in activeCatalog) {
                                val zChannel = st.channels.firstOrNull {
                                    it.channel.equals("BHZ", ignoreCase = true) ||
                                        it.channel.equals("HHZ", ignoreCase = true) ||
                                        it.channel.equals("SHZ", ignoreCase = true) ||
                                        it.channel.endsWith("Z", ignoreCase = true)
                                } ?: st.channels.firstOrNull()
                                if (zChannel != null) {
                                    val key = StreamKey(st.network, st.station, zChannel.location, zChannel.channel)
                                    if (draftStreams.none { it.id == key.id }) {
                                        draftStreams.add(key)
                                    }
                                }
                            }
                            applyError = null
                        },
                        modifier = Modifier.testTag("select_all_vertical_button")
                    ) {
                        Text("Tambahkan Semua Channel Vertikal (Z)", color = SeismicCyan)
                    }
                }

                val filteredStations = activeCatalog.filter { entry ->
                    stationSearchQuery.isBlank() ||
                        entry.station.contains(stationSearchQuery, ignoreCase = true) ||
                        entry.network.contains(stationSearchQuery, ignoreCase = true) ||
                        entry.description.contains(stationSearchQuery, ignoreCase = true)
                }.take(50)

                items(filteredStations, key = { "${sourceTab}_${it.network}.${it.station}" }) { entry ->
                    val preferredChannels = entry.channels.sortedBy { ch ->
                        when {
                            ch.channel == "BHZ" -> 0
                            ch.channel == "HHZ" -> 1
                            ch.channel == "SHZ" -> 2
                            ch.channel.endsWith("Z") -> 3
                            else -> 4
                        }
                    }.take(8)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ObservatorySurfaceElevated)
                            .border(1.dp, ObservatoryBorder, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "${entry.network}.${entry.station}" +
                                if (entry.description.isNotBlank()) " — ${entry.description}" else "",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            preferredChannels.forEach { ch ->
                                val key = StreamKey(entry.network, entry.station, ch.location, ch.channel)
                                val checked = draftStreams.any { it.id == key.id }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (checked) SeismicEmerald.copy(alpha = 0.16f) else ObservatoryBg)
                                        .border(
                                            1.dp,
                                            if (checked) SeismicEmerald else ObservatoryBorder,
                                            RoundedCornerShape(6.dp)
                                        )
                                        .clickable {
                                            if (checked) {
                                                draftStreams.removeAll { it.id == key.id }
                                            } else {
                                                draftStreams.add(key)
                                                applyError = null
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (ch.location.isBlank()) ch.channel else "${ch.location}.${ch.channel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (checked) SeismicEmerald else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Apply & Stream button
            item {
                applyError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = SeismicCoral,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                Button(
                    onClick = {
                        val cleanHost = host.trim()
                        val validPort = portText.trim().toIntOrNull()?.takeIf { it in 1..65535 }
                        when {
                            cleanHost.isBlank() -> {
                                applyError = "IP / Host SeedLink wajib diisi"
                            }
                            validPort == null -> {
                                applyError = "Port SeedLink harus angka 1–65535"
                            }
                            draftStreams.isEmpty() -> {
                                applyError = "Pilih minimal 1 stream stasiun"
                            }
                            else -> {
                                applyError = null
                                onApplyConfig(cleanHost, validPort, draftStreams.toList())
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SeismicCyan,
                        contentColor = ObservatoryBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("apply_server_config_button")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Terapkan & Streaming Real-Time",
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
