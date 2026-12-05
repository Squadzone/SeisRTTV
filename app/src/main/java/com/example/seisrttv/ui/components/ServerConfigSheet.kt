package com.example.seisrttv.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.ui.InventoryImportUiState
import com.example.ui.theme.observatoryPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ServerConfigSheet(
    currentHost: String,
    currentPort: Int?,
    currentStreams: List<StreamKey>,
    isStreaming: Boolean,
    inventoryImportState: InventoryImportUiState,
    onImportXmlFiles: (List<Uri>) -> Unit,
    onRemoveStream: (StreamKey) -> Unit,
    onClearStreams: () -> Unit,
    onConsumeImportedStreams: () -> Unit,
    onApplyConfig: (host: String, port: Int?, streams: List<StreamKey>, startAfterApply: Boolean) -> Unit,
    onStopStreaming: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = MaterialTheme.observatoryPalette

    var host by remember { mutableStateOf(currentHost) }
    var portText by remember { mutableStateOf(currentPort?.toString() ?: "") }
    val draftStreams = remember { mutableStateListOf<StreamKey>().apply { addAll(currentStreams) } }
    var manualStreamInput by remember { mutableStateOf("") }
    var manualError by remember { mutableStateOf<String?>(null) }
    var applyError by remember { mutableStateOf<String?>(null) }

    // Sinkronkan stream hasil impor XML (SHZ / 00.SHZ) sekali per batch ke Stream Aktif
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp)
            ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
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
                            color = palette.textPrimary
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_server_sheet_button")
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = palette.textSecondary)
                        }
                    }
                }

                // Host & Port Inputs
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

                // Active Streams (max 40, immediate deletion persistence + bounded height)
                item {
                    val atMaxLimit = draftStreams.size >= StreamKey.MAX_ACTIVE_STREAMS
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Stream Aktif (${draftStreams.size}/${StreamKey.MAX_ACTIVE_STREAMS})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (atMaxLimit) palette.amber else palette.textSecondary,
                            fontWeight = if (atMaxLimit) FontWeight.Bold else FontWeight.Medium
                        )
                        if (draftStreams.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    draftStreams.clear()
                                    manualError = null
                                    applyError = null
                                    onClearStreams()
                                },
                                modifier = Modifier.testTag("clear_draft_streams_button")
                            ) {
                                Text("Kosongkan", color = palette.textMuted)
                            }
                        }
                    }
                    if (draftStreams.isEmpty()) {
                        Text(
                            text = "Belum ada stream dipilih. Impor file stasiun XML (maks. ${StreamKey.MAX_ACTIVE_STREAMS}, otomatis pilih SHZ/00.SHZ) atau tambah manual.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 156.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                draftStreams.forEach { stream ->
                                    FilterChip(
                                        selected = true,
                                        onClick = {
                                            draftStreams.removeAll { it.id == stream.id }
                                            manualError = null
                                            applyError = null
                                            onRemoveStream(stream)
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
                                when {
                                    parsed == null || parsed.network.isBlank() || parsed.station.isBlank() || parsed.channel.isBlank() -> {
                                        manualError = "Format harus NET.STA.LOC.CHA atau NET.STA.CHA"
                                    }
                                    draftStreams.any { it.id == parsed.id } -> {
                                        manualError = "Stream ${parsed.shortLabel} sudah ada di Stream Aktif"
                                    }
                                    draftStreams.size >= StreamKey.MAX_ACTIVE_STREAMS -> {
                                        manualError = "Batas maksimum ${StreamKey.MAX_ACTIVE_STREAMS} stasiun/stream aktif sudah tercapai. Hapus stasiun yang sudah ada lebih dahulu."
                                    }
                                    else -> {
                                        draftStreams.add(parsed)
                                        manualStreamInput = ""
                                        manualError = null
                                        applyError = null
                                    }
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
                            color = palette.coral,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                // Multi-file SC3ML/Inventory XML Import (sole catalog source, capped at 40)
                item {
                    OutlinedButton(
                        onClick = {
                            if (draftStreams.size >= StreamKey.MAX_ACTIVE_STREAMS) {
                                applyError = "Batas maksimum ${StreamKey.MAX_ACTIVE_STREAMS} stasiun/stream aktif sudah tercapai. Hapus stasiun yang sudah ada lebih dahulu sebelum mengimpor lagi."
                            } else {
                                applyError = null
                                multiXmlLauncher.launch(arrayOf("text/xml", "application/xml", "*/*"))
                            }
                        },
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
                            text = "Import File Stasiun XML (Maks. ${StreamKey.MAX_ACTIVE_STREAMS})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    inventoryImportState.statusMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.emerald,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    inventoryImportState.error?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.coral,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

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
                        applyError = "IP / Host SeedLink wajib diisi"
                    }
                    validPort == null -> {
                        applyError = "Port SeedLink harus angka 1–65535"
                    }
                    draftStreams.isEmpty() -> {
                        applyError = "Pilih minimal 1 stream stasiun"
                    }
                    draftStreams.size > StreamKey.MAX_ACTIVE_STREAMS -> {
                        applyError = "Maksimum ${StreamKey.MAX_ACTIVE_STREAMS} stream aktif. Hapus stasiun berlebih lebih dahulu."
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
                            text = "Terapkan Perubahan & Mulai Ulang",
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
                        text = "Hentikan Streaming Real-Time",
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
                        text = "Mulai Streaming Real-Time",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
