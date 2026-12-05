package com.example.seisrttv.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.seisrttv.data.dsp.TraceChannelBuffer
import com.example.seisrttv.data.dsp.TraceRenderState
import com.example.seisrttv.data.model.ConnectionStatus
import com.example.seisrttv.data.model.FilterPreset
import com.example.seisrttv.data.model.GainMode
import com.example.seisrttv.data.model.StationCatalogEntry
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.data.model.TimeWindowOption
import com.example.seisrttv.data.prefs.SeedLinkPreferencesRepository
import com.example.seisrttv.data.seedlink.SeedLinkClient
import com.example.seisrttv.data.seedlink.SeedLinkPacket
import com.example.seisrttv.data.xml.Sc3mlInventoryParser
import com.example.seisrttv.service.SeismicMonitorService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class CatalogUiState(
    val isLoading: Boolean = false,
    val stations: List<StationCatalogEntry> = emptyList(),
    val error: String? = null,
    val loadedForHost: String? = null
)

data class InventoryImportUiState(
    val isImporting: Boolean = false,
    val importedStreams: List<StreamKey> = emptyList(),
    val importBatchId: Long = 0L,
    val statusMessage: String? = null,
    val error: String? = null
)

data class ScrttvUiState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val serverHost: String = "",
    val serverPort: Int? = null,
    val serverBanner: String = "",
    val statusMessage: String = "Belum ada server SeedLink & stream aktif",
    val streams: List<StreamKey> = emptyList(),
    val traces: List<TraceRenderState> = emptyList(),
    val filterPreset: FilterPreset = FilterPreset.RAW_DEMEAN,
    val gainMode: GainMode = GainMode.AUTO,
    val timeWindow: TimeWindowOption = TimeWindowOption.FIVE_MIN,
    val isLiveFollowing: Boolean = true,
    val windowStartMs: Long = System.currentTimeMillis() - TimeWindowOption.FIVE_MIN.durationMs,
    val windowEndMs: Long = System.currentTimeMillis(),
    val currentUtcMs: Long = System.currentTimeMillis(),
    val avgFeedLatencyMs: Long = -1L,
    val avgDecodeMicros: Long = 0L,
    val packetsPerSec: Float = 0f,
    val totalPackets: Long = 0L,
    val selectedTraceKey: StreamKey? = null,
    val showServerSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val isDarkTheme: Boolean = true,
    val backgroundEnabled: Boolean = true,
    val foregroundEnabled: Boolean = true,
    val notificationEnabled: Boolean = true,
    val batteryOptimizationAllowed: Boolean = false,
    val catalogState: CatalogUiState = CatalogUiState(),
    val inventoryImportState: InventoryImportUiState = InventoryImportUiState()
) {
    val isStreaming: Boolean
        get() = connectionStatus == ConnectionStatus.CONNECTING ||
            connectionStatus == ConnectionStatus.LIVE ||
            connectionStatus == ConnectionStatus.RECONNECTING
}

class ScrttvViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = SeedLinkPreferencesRepository(application.applicationContext)
    private val seedLinkClient = SeedLinkClient()

    private val buffers = ConcurrentHashMap<String, TraceChannelBuffer>()
    private val renderSignal = Channel<Unit>(Channel.CONFLATED)
    private val statePersistenceMutex = Mutex()

    private val _uiState = MutableStateFlow(ScrttvUiState())
    val uiState: StateFlow<ScrttvUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null
    private var pausedEndTimeMs: Long = System.currentTimeMillis()

    private val packetCounter = AtomicLong(0L)
    private val recentDecodeMicros = AtomicLong(0L)
    private val recentPacketRateCounter = AtomicLong(0L)
    private var lastRateCheckMs = System.currentTimeMillis()
    private var currentPps = 0f

    init {
        viewModelScope.launch {
            val saved = prefsRepo.settingsFlow.first()
            val readyMessage = if (saved.serverHost.isNotBlank() && saved.serverPort != null && saved.streams.isNotEmpty()) {
                "Siap (${saved.streams.size} stream) • Tekan Mulai Streaming"
            } else {
                "Belum terhubung • Konfigurasi IP/Port & Stream"
            }
            _uiState.update {
                it.copy(
                    serverHost = saved.serverHost,
                    serverPort = saved.serverPort,
                    streams = saved.streams,
                    filterPreset = saved.filterPreset,
                    gainMode = saved.gainMode,
                    timeWindow = saved.timeWindow,
                    isDarkTheme = saved.isDarkTheme,
                    backgroundEnabled = saved.backgroundEnabled,
                    foregroundEnabled = saved.foregroundEnabled,
                    notificationEnabled = saved.notificationEnabled,
                    batteryOptimizationAllowed = saved.batteryOptimizationAllowed,
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    statusMessage = readyMessage
                )
            }
            rebuildBuffers(saved.streams, saved.filterPreset)
            renderSignal.trySend(Unit)
        }

        viewModelScope.launch {
            SeismicMonitorService.stopRequests.collect {
                stopStreaming()
            }
        }

        startRenderLoop()
    }

    private fun rebuildBuffers(streams: List<StreamKey>, filter: FilterPreset) {
        val keepIds = streams.map { it.id }.toSet()
        buffers.keys.retainAll(keepIds)
        for (stream in streams) {
            buffers.getOrPut(stream.id) {
                TraceChannelBuffer(stream, filter)
            }.setFilterPreset(filter)
        }
    }

    private fun persistCurrentServerAndStreamsAsync() {
        viewModelScope.launch(NonCancellable) {
            statePersistenceMutex.withLock {
                val snapshot = _uiState.value
                prefsRepo.saveServerAndStreams(
                    host = snapshot.serverHost,
                    port = snapshot.serverPort,
                    streams = snapshot.streams
                )
            }
        }
    }

    fun onRefreshOrReconnectClicked() {
        val state = _uiState.value
        if (state.serverHost.isBlank() || state.serverPort == null || state.streams.isEmpty()) {
            _uiState.update { it.copy(showServerSheet = true) }
        } else {
            startStreaming()
        }
    }

    fun toggleStreaming() {
        val state = _uiState.value
        if (state.isStreaming) {
            stopStreaming()
        } else if (state.serverHost.isBlank() || state.serverPort == null || state.streams.isEmpty()) {
            _uiState.update { it.copy(showServerSheet = true) }
        } else {
            startStreaming()
        }
    }

    fun stopStreaming() {
        streamJob?.cancel()
        streamJob = null
        currentPps = 0f
        recentPacketRateCounter.set(0L)
        SeismicMonitorService.stop(getApplication())
        _uiState.update {
            val stopMsg = if (it.streams.isEmpty()) {
                "Belum ada stream aktif"
            } else {
                "Streaming dihentikan (${it.streams.size} stream siap)"
            }
            it.copy(
                connectionStatus = ConnectionStatus.DISCONNECTED,
                packetsPerSec = 0f,
                statusMessage = stopMsg
            )
        }
    }

    fun refreshNotificationIfStreaming() {
        val state = _uiState.value
        if (state.isStreaming && state.foregroundEnabled && state.notificationEnabled) {
            SeismicMonitorService.start(
                getApplication(),
                state.streams.size,
                state.statusMessage
            )
        }
    }

    fun startStreaming() {
        streamJob?.cancel()
        val state = _uiState.value
        if (!state.backgroundEnabled) {
            SeismicMonitorService.stop(getApplication())
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    statusMessage = "Background dinonaktifkan di pengaturan"
                )
            }
            return
        }

        val host = state.serverHost.trim()
        val port = state.serverPort
        val streams = state.streams

        if (host.isBlank() || port == null || port !in 1..65535) {
            SeismicMonitorService.stop(getApplication())
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    statusMessage = "IP/Host atau Port SeedLink belum diisi"
                )
            }
            return
        }

        if (streams.isEmpty()) {
            SeismicMonitorService.stop(getApplication())
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    statusMessage = "Belum ada stream stasiun aktif"
                )
            }
            return
        }

        val initialStatus = "Menghubungkan $host:$port (${streams.size} stream)..."
        _uiState.update {
            it.copy(
                connectionStatus = ConnectionStatus.CONNECTING,
                statusMessage = initialStatus
            )
        }
        if (state.foregroundEnabled && state.notificationEnabled) {
            SeismicMonitorService.start(
                getApplication(),
                streams.size,
                initialStatus
            )
        }

        val backfillSeconds = (state.timeWindow.durationMs / 1_000L).toInt().coerceIn(60, 300)

        streamJob = viewModelScope.launch(Dispatchers.IO) {
            seedLinkClient.streamRealTime(
                host = host,
                port = port,
                streams = streams,
                backfillSeconds = backfillSeconds,
                onConnecting = {
                    val msg = "Handshake SeedLink $host:$port..."
                    _uiState.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.CONNECTING,
                            statusMessage = msg
                        )
                    }
                    if (_uiState.value.foregroundEnabled && _uiState.value.notificationEnabled) {
                        SeismicMonitorService.update(
                            getApplication(),
                            streams.size,
                            msg
                        )
                    }
                },
                onConnected = { info ->
                    val rejectedNote = if (info.rejectedStations.isNotEmpty()) {
                        " (${info.rejectedStations.size} ditolak)"
                    } else ""
                    val liveMsg = "LIVE • ${info.acceptedStreams} stream aktif$rejectedNote"
                    _uiState.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.LIVE,
                            serverBanner = "${info.serverVersion} • ${info.organization}".trim(' ', '•'),
                            statusMessage = liveMsg
                        )
                    }
                    if (_uiState.value.foregroundEnabled && _uiState.value.notificationEnabled) {
                        SeismicMonitorService.update(
                            getApplication(),
                            info.acceptedStreams,
                            liveMsg
                        )
                    }
                },
                onPacket = { packet ->
                    handleIncomingPacket(packet)
                },
                onReconnecting = { error, backoffMs ->
                    val reconnectMsg = "Putus ($error) • Coba lagi ${(backoffMs / 1000)}s..."
                    _uiState.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.RECONNECTING,
                            statusMessage = reconnectMsg
                        )
                    }
                    if (_uiState.value.foregroundEnabled && _uiState.value.notificationEnabled) {
                        SeismicMonitorService.update(
                            getApplication(),
                            streams.size,
                            reconnectMsg
                        )
                    }
                }
            )
        }
    }

    private fun handleIncomingPacket(packet: SeedLinkPacket) {
        val rec = packet.record
        if (rec.numSamples <= 0) return

        val key = rec.streamKey
        val buffer = buffers[key.id] ?: run {
            val matched = _uiState.value.streams.firstOrNull {
                it.network.equals(key.network, ignoreCase = true) &&
                    it.station.equals(key.station, ignoreCase = true) &&
                    it.channel.equals(key.channel, ignoreCase = true) &&
                    (it.location.isBlank() || it.location.equals(key.location, ignoreCase = true))
            }
            matched?.let { buffers[it.id] }
        } ?: return

        buffer.appendRecord(rec)
        packetCounter.incrementAndGet()
        recentPacketRateCounter.incrementAndGet()
        recentDecodeMicros.set(packet.decodeDurationMicros)
        renderSignal.trySend(Unit)
    }

    private fun startRenderLoop() {
        viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                val tickStart = System.currentTimeMillis()
                renderSignal.tryReceive()

                val snapshotState = _uiState.value
                val now = System.currentTimeMillis()

                val elapsed = now - lastRateCheckMs
                if (elapsed >= 1_000L) {
                    val count = recentPacketRateCounter.getAndSet(0L)
                    currentPps = if (snapshotState.isStreaming) {
                        (count * 1000f) / elapsed.toFloat()
                    } else 0f
                    lastRateCheckMs = now
                }

                val windowEnd = if (snapshotState.isLiveFollowing) now else pausedEndTimeMs
                val windowStart = windowEnd - snapshotState.timeWindow.durationMs

                val traceSnapshots = snapshotState.streams.map { stream ->
                    val buf = buffers.getOrPut(stream.id) {
                        TraceChannelBuffer(stream, snapshotState.filterPreset)
                    }
                    buf.buildRenderState(
                        windowStartMs = windowStart,
                        windowEndMs = windowEnd,
                        nowUtcMs = now,
                        gainMode = snapshotState.gainMode
                    )
                }

                _uiState.update { current ->
                    val activeIds = current.streams.map { it.id }.toSet()
                    val syncedTraces = traceSnapshots.filter { it.streamKey.id in activeIds }
                    val validLatencies = syncedTraces.mapNotNull {
                        it.feedLatencyMs.takeIf { lat -> lat >= 0L }
                    }
                    val avgLat = if (validLatencies.isNotEmpty()) validLatencies.average().toLong() else -1L
                    current.copy(
                        traces = syncedTraces,
                        windowStartMs = windowStart,
                        windowEndMs = windowEnd,
                        currentUtcMs = now,
                        avgFeedLatencyMs = avgLat,
                        avgDecodeMicros = recentDecodeMicros.get(),
                        packetsPerSec = if (current.isStreaming) currentPps else 0f,
                        totalPackets = packetCounter.get()
                    )
                }

                // Prune any orphaned buffers left over from concurrent removeStream calls
                val validIds = _uiState.value.streams.map { it.id }.toSet()
                buffers.keys.retainAll(validIds)

                val spent = System.currentTimeMillis() - tickStart
                val remaining = (100L - spent).coerceAtLeast(30L)
                delay(remaining)
            }
        }
    }

    fun toggleTheme() {
        val next = !_uiState.value.isDarkTheme
        _uiState.update { it.copy(isDarkTheme = next) }
        viewModelScope.launch(NonCancellable) { prefsRepo.saveDarkTheme(next) }
    }

    fun openSettingsSheet(open: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = open) }
    }

    fun updateBackgroundSettings(
        bg: Boolean,
        fg: Boolean,
        notif: Boolean,
        battery: Boolean
    ) {
        val wasStreaming = _uiState.value.isStreaming
        _uiState.update {
            it.copy(
                backgroundEnabled = bg,
                foregroundEnabled = fg,
                notificationEnabled = notif,
                batteryOptimizationAllowed = battery
            )
        }
        viewModelScope.launch(NonCancellable) {
            prefsRepo.saveBackgroundConfig(bg, fg, notif, battery)
        }
        if (!bg) {
            streamJob?.cancel()
            streamJob = null
            SeismicMonitorService.stop(getApplication())
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    packetsPerSec = 0f,
                    statusMessage = "Background dinonaktifkan"
                )
            }
        } else if (wasStreaming) {
            if (!fg || !notif) {
                SeismicMonitorService.stop(getApplication())
            } else {
                SeismicMonitorService.start(
                    getApplication(),
                    _uiState.value.streams.size,
                    _uiState.value.statusMessage
                )
            }
        }
    }

    fun setFilterPreset(preset: FilterPreset) {
        _uiState.update { it.copy(filterPreset = preset) }
        viewModelScope.launch(Dispatchers.Default) {
            buffers.values.forEach { it.setFilterPreset(preset) }
            renderSignal.trySend(Unit)
            prefsRepo.saveFilterPreset(preset)
        }
    }

    fun setGainMode(gainMode: GainMode) {
        _uiState.update { it.copy(gainMode = gainMode) }
        renderSignal.trySend(Unit)
        viewModelScope.launch(NonCancellable) { prefsRepo.saveGainMode(gainMode) }
    }

    fun setTimeWindow(option: TimeWindowOption) {
        _uiState.update { it.copy(timeWindow = option) }
        renderSignal.trySend(Unit)
        viewModelScope.launch(NonCancellable) { prefsRepo.saveTimeWindow(option) }
    }

    fun toggleLiveFollow() {
        val current = _uiState.value
        if (current.isLiveFollowing) {
            pausedEndTimeMs = System.currentTimeMillis()
            _uiState.update { it.copy(isLiveFollowing = false) }
        } else {
            _uiState.update { it.copy(isLiveFollowing = true) }
        }
        renderSignal.trySend(Unit)
    }

    fun panTimeWindowBy(deltaMs: Long) {
        val now = System.currentTimeMillis()
        val currentEnd = if (_uiState.value.isLiveFollowing) now else pausedEndTimeMs
        val earliestAllowed = now - 30 * 60_000L
        val targetEnd = (currentEnd + deltaMs).coerceIn(earliestAllowed, now)
        val snapToLive = (now - targetEnd) < 1_500L
        pausedEndTimeMs = targetEnd
        _uiState.update { it.copy(isLiveFollowing = snapToLive) }
        renderSignal.trySend(Unit)
    }

    fun snapToLive() {
        _uiState.update { it.copy(isLiveFollowing = true) }
        renderSignal.trySend(Unit)
    }

    fun selectTraceForDetail(streamKey: StreamKey?) {
        _uiState.update { it.copy(selectedTraceKey = streamKey) }
    }

    fun extractDetailPoints(streamKey: StreamKey): List<Pair<Long, Float>> {
        val state = _uiState.value
        val buffer = buffers[streamKey.id] ?: return emptyList()
        return buffer.extractRawPoints(state.windowStartMs, state.windowEndMs)
    }

    fun openServerSheet(open: Boolean) {
        _uiState.update { it.copy(showServerSheet = open) }
    }

    fun applyServerConfig(host: String, port: Int?, streams: List<StreamKey>, startAfterApply: Boolean = true) {
        val cleanHost = host.trim()
        val cleanStreams = streams.distinctBy { it.id }

        buffers.clear()
        packetCounter.set(0L)
        recentPacketRateCounter.set(0L)
        currentPps = 0f

        _uiState.update {
            it.copy(
                serverHost = cleanHost,
                serverPort = port,
                streams = cleanStreams,
                showServerSheet = false,
                isLiveFollowing = true,
                traces = emptyList()
            )
        }
        rebuildBuffers(cleanStreams, _uiState.value.filterPreset)
        persistCurrentServerAndStreamsAsync()
        renderSignal.trySend(Unit)

        if (startAfterApply) {
            startStreaming()
        }
    }

    fun removeStream(streamKey: StreamKey) {
        val wasStreaming = _uiState.value.isStreaming
        buffers.remove(streamKey.id)

        var remainingCount = 0
        _uiState.update { current ->
            val remaining = current.streams.filterNot { it.id == streamKey.id }
            remainingCount = remaining.size
            current.copy(
                streams = remaining,
                traces = current.traces.filterNot { it.streamKey.id == streamKey.id },
                selectedTraceKey = if (current.selectedTraceKey?.id == streamKey.id) null else current.selectedTraceKey
            )
        }
        persistCurrentServerAndStreamsAsync()
        renderSignal.trySend(Unit)

        if (remainingCount == 0) {
            stopStreaming()
        } else if (wasStreaming) {
            startStreaming()
        } else {
            _uiState.update {
                it.copy(statusMessage = "Siap ($remainingCount stream) • Tekan Mulai Streaming")
            }
        }
    }

    fun clearAllStreams() {
        buffers.clear()
        packetCounter.set(0L)
        recentPacketRateCounter.set(0L)
        currentPps = 0f
        _uiState.update {
            it.copy(
                streams = emptyList(),
                traces = emptyList(),
                selectedTraceKey = null
            )
        }
        persistCurrentServerAndStreamsAsync()
        stopStreaming()
    }

    fun consumeImportedStreams() {
        _uiState.update {
            it.copy(
                inventoryImportState = it.inventoryImportState.copy(
                    importedStreams = emptyList()
                )
            )
        }
    }

    fun importSc3mlFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update {
            it.copy(
                inventoryImportState = it.inventoryImportState.copy(
                    isImporting = true,
                    error = null,
                    statusMessage = "Membaca ${uris.size} file XML..."
                )
            )
        }

        viewModelScope.launch {
            val resolver = getApplication<Application>().contentResolver
            var parsedStations = emptyList<StationCatalogEntry>()
            var successFiles = 0
            var failedFiles = 0

            withContext(Dispatchers.IO) {
                for (uri in uris) {
                    runCatching {
                        resolver.openInputStream(uri)?.use { stream ->
                            val list = Sc3mlInventoryParser.parse(stream)
                            if (list.isNotEmpty()) {
                                parsedStations = Sc3mlInventoryParser.mergeInventories(parsedStations, list)
                                successFiles++
                            } else {
                                failedFiles++
                            }
                        } ?: run { failedFiles++ }
                    }.onFailure {
                        failedFiles++
                    }
                }
            }

            val newXmlStreams = parsedStations
                .mapNotNull { Sc3mlInventoryParser.selectPreferredXmlStream(it) }
                .distinctBy { it.id }

            if (newXmlStreams.isNotEmpty()) {
                val mergedStreams = (_uiState.value.streams + newXmlStreams).distinctBy { it.id }
                rebuildBuffers(mergedStreams, _uiState.value.filterPreset)
                val warnNote = if (failedFiles > 0) " ($failedFiles file kosong/bukan inventori)" else ""
                _uiState.update { state ->
                    state.copy(
                        streams = mergedStreams,
                        inventoryImportState = InventoryImportUiState(
                            isImporting = false,
                            importedStreams = newXmlStreams,
                            importBatchId = state.inventoryImportState.importBatchId + 1L,
                            statusMessage = "${newXmlStreams.size} stream XML (${newXmlStreams.joinToString(", ") { it.shortLabel }.take(60)}) ditambahkan$warnNote",
                            error = null
                        )
                    )
                }
                persistCurrentServerAndStreamsAsync()
                renderSignal.trySend(Unit)
            } else {
                _uiState.update {
                    it.copy(
                        inventoryImportState = it.inventoryImportState.copy(
                            isImporting = false,
                            error = "Tidak ditemukan stasiun valid pada ${uris.size} file XML yang dipilih"
                        )
                    )
                }
            }
        }
    }

    fun loadStationCatalog(host: String, portText: String) {
        val cleanHost = host.trim()
        val parsedPort = portText.trim().toIntOrNull()
        if (cleanHost.isBlank()) {
            _uiState.update {
                it.copy(
                    catalogState = it.catalogState.copy(
                        isLoading = false,
                        error = "Masukkan IP/Host SeedLink terlebih dahulu"
                    )
                )
            }
            return
        }
        if (parsedPort == null || parsedPort !in 1..65535) {
            _uiState.update {
                it.copy(
                    catalogState = it.catalogState.copy(
                        isLoading = false,
                        error = "Masukkan Port SeedLink yang valid (1–65535)"
                    )
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                catalogState = CatalogUiState(
                    isLoading = true,
                    stations = emptyList(),
                    error = null,
                    loadedForHost = "$cleanHost:$parsedPort"
                )
            )
        }
        viewModelScope.launch {
            val result = seedLinkClient.fetchStationCatalog(cleanHost, parsedPort)
            result.fold(
                onSuccess = { list ->
                    _uiState.update {
                        it.copy(
                            catalogState = CatalogUiState(
                                isLoading = false,
                                stations = list,
                                error = if (list.isEmpty()) "Server tidak mengembalikan daftar stasiun" else null,
                                loadedForHost = "$cleanHost:$parsedPort"
                            )
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            catalogState = CatalogUiState(
                                isLoading = false,
                                stations = emptyList(),
                                error = err.message ?: "Gagal memuat INFO STREAMS",
                                loadedForHost = "$cleanHost:$parsedPort"
                            )
                        )
                    }
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        streamJob?.cancel()
        SeismicMonitorService.stop(getApplication())
    }
}
