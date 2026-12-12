package com.example.seisrttv.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.seisrttv.data.docs.BookPdfExporter
import com.example.seisrttv.data.dsp.TraceChannelBuffer
import com.example.seisrttv.data.dsp.TraceRenderState
import com.example.seisrttv.data.miniseed.RawMiniSeedDiskCache
import com.example.seisrttv.data.model.AppLanguage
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
import com.example.seisrttv.ui.i18n.AppStrings
import com.example.seisrttv.ui.i18n.IndonesianStrings
import com.example.seisrttv.ui.i18n.stringsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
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
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class InventoryImportUiState(
    val isImporting: Boolean = false,
    val importedStreams: List<StreamKey> = emptyList(),
    val importBatchId: Long = 0L,
    val statusMessage: String? = null,
    val error: String? = null
)

data class ServerCatalogUiState(
    val isLoading: Boolean = false,
    val stations: List<StationCatalogEntry> = emptyList(),
    val fetchedHostPort: String? = null,
    val error: String? = null
)

data class PdfExportUiState(
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
    val error: String? = null
)

data class MiniSeedExportUiState(
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
    val error: String? = null
)

data class ScrttvUiState(
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val serverHost: String = "",
    val serverPort: Int? = null,
    val serverBanner: String = "",
    val statusMessage: String = IndonesianStrings.defaultNoServerMsg,
    val streams: List<StreamKey> = emptyList(),
    val traces: List<TraceRenderState> = emptyList(),
    val filterPreset: FilterPreset = FilterPreset.NO_FILTER,
    val gainMode: GainMode = GainMode.AUTO,
    val timeWindow: TimeWindowOption = TimeWindowOption.DEFAULT,
    val isLiveFollowing: Boolean = true,
    val windowStartMs: Long = System.currentTimeMillis() - TimeWindowOption.DEFAULT.durationMs,
    val windowEndMs: Long = System.currentTimeMillis(),
    val currentUtcMs: Long = System.currentTimeMillis(),
    val avgFeedLatencyMs: Long = -1L,
    val avgDecodeMicros: Long = 0L,
    val packetsPerSec: Float = 0f,
    val totalPackets: Long = 0L,
    val selectedTraceKey: StreamKey? = null,
    val showServerSheet: Boolean = false,
    val showAboutSheet: Boolean = false,
    val isGridLayoutEnabled: Boolean = false,
    val isDarkTheme: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.DEFAULT,
    val inventoryImportState: InventoryImportUiState = InventoryImportUiState(),
    val stationCatalog: Map<String, StationCatalogEntry> = emptyMap(),
    val serverCatalogState: ServerCatalogUiState = ServerCatalogUiState(),
    val pdfExportState: PdfExportUiState = PdfExportUiState(),
    val miniSeedExportState: MiniSeedExportUiState = MiniSeedExportUiState()
) {
    val isStreaming: Boolean
        get() = connectionStatus == ConnectionStatus.CONNECTING ||
            connectionStatus == ConnectionStatus.LIVE ||
            connectionStatus == ConnectionStatus.RECONNECTING
}

class ScrttvViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = SeedLinkPreferencesRepository(application.applicationContext)
    private val seedLinkClient = SeedLinkClient()
    private val miniSeedDiskCache = RawMiniSeedDiskCache(application.applicationContext)

    private val buffers = ConcurrentHashMap<String, TraceChannelBuffer>()
    private val renderSignal = Channel<Unit>(Channel.CONFLATED)
    private val networkReconnectSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val statePersistenceMutex = Mutex()

    private val _uiState = MutableStateFlow(ScrttvUiState())
    val uiState: StateFlow<ScrttvUiState> = _uiState.asStateFlow()

    private var streamJob: Job? = null
    private var catalogJob: Job? = null
    private var pausedEndTimeMs: Long = System.currentTimeMillis()
    private var xmlCatalogMap: Map<String, StationCatalogEntry> = emptyMap()

    @Volatile
    private var wasNetworkLost = false
    @Volatile
    private var lastAcceptedStreamCount = 0
    @Volatile
    private var lastRejectedStationCount = 0

    private val availableNetworks = ConcurrentHashMap.newKeySet<Network>()
    private val connectivityManager: ConnectivityManager? =
        application.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) {
            availableNetworks.remove(network)
            val hasOtherNetwork = availableNetworks.isNotEmpty() || connectivityManager?.activeNetwork != null
            if (!hasOtherNetwork) {
                wasNetworkLost = true
                if (_uiState.value.isStreaming) {
                    val msg = currentStrings().networkLostReconnectingMsg
                    _uiState.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.RECONNECTING,
                            statusMessage = msg
                        )
                    }
                }
            }
        }

        override fun onAvailable(network: Network) {
            availableNetworks.add(network)
            if (!wasNetworkLost) return
            wasNetworkLost = false
            if (_uiState.value.isStreaming) {
                val msg = currentStrings().networkRestoredReconnectingMsg
                _uiState.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.RECONNECTING,
                        statusMessage = msg
                    )
                }
                networkReconnectSignal.tryEmit(Unit)
            }
        }
    }

    private val packetCounter = AtomicLong(0L)
    private val recentDecodeMicros = AtomicLong(0L)
    private val recentPacketRateCounter = AtomicLong(0L)
    private var lastRateCheckMs = System.currentTimeMillis()
    private var currentPps = 0f

    init {
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        }

        viewModelScope.launch {
            val saved = prefsRepo.settingsFlow.first()
            val s = stringsFor(saved.appLanguage)
            val cappedStreams = saved.streams.distinctBy { it.id }.take(StreamKey.MAX_ACTIVE_STREAMS)
            val savedCatalogMap = saved.importedInventory.associateBy { it.stationId }
            xmlCatalogMap = savedCatalogMap
            val readyMessage = if (saved.serverHost.isNotBlank() && saved.serverPort != null && cappedStreams.isNotEmpty()) {
                String.format(Locale.US, s.readyToStreamPattern, cappedStreams.size)
            } else {
                s.notConnectedHint
            }
            _uiState.update {
                it.copy(
                    serverHost = saved.serverHost,
                    serverPort = saved.serverPort,
                    streams = cappedStreams,
                    filterPreset = saved.filterPreset,
                    gainMode = saved.gainMode,
                    timeWindow = saved.timeWindow,
                    isDarkTheme = saved.isDarkTheme,
                    appLanguage = saved.appLanguage,
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    statusMessage = readyMessage,
                    stationCatalog = savedCatalogMap
                )
            }
            rebuildBuffers(cappedStreams, saved.filterPreset)
            renderSignal.trySend(Unit)
        }

        startRenderLoop()
    }

    private fun currentStrings(): AppStrings = stringsFor(_uiState.value.appLanguage)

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
        wasNetworkLost = false
        lastAcceptedStreamCount = 0
        lastRejectedStationCount = 0
        currentPps = 0f
        recentPacketRateCounter.set(0L)
        _uiState.update {
            val s = stringsFor(it.appLanguage)
            val stopMsg = if (it.streams.isEmpty()) {
                s.noActiveStreamsMsg
            } else {
                String.format(Locale.US, s.streamingStoppedPattern, it.streams.size)
            }
            it.copy(
                connectionStatus = ConnectionStatus.DISCONNECTED,
                packetsPerSec = 0f,
                statusMessage = stopMsg
            )
        }
    }

    fun startStreaming() {
        streamJob?.cancel()
        wasNetworkLost = false
        val state = _uiState.value
        val s = stringsFor(state.appLanguage)

        val host = state.serverHost.trim()
        val port = state.serverPort
        val streams = state.streams

        if (host.isBlank() || port == null || port !in 1..65535) {
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    statusMessage = s.hostOrPortEmptyMsg
                )
            }
            return
        }

        if (streams.isEmpty()) {
            _uiState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    statusMessage = s.noActiveStationStreamsMsg
                )
            }
            return
        }

        val initialStatus = String.format(Locale.US, s.connectingPattern, host, port, streams.size)
        _uiState.update {
            it.copy(
                connectionStatus = ConnectionStatus.CONNECTING,
                statusMessage = initialStatus
            )
        }

        val backfillSeconds = (state.timeWindow.durationMs / 1_000L).toInt().coerceIn(60, 300)
        val initialResumeMap = buildMap<String, Long> {
            for (stream in streams) {
                val lastEnd = buffers[stream.id]?.currentLastEndTimeMs ?: 0L
                if (lastEnd > 0L) {
                    val key = stream.stationId
                    val prev = this[key] ?: 0L
                    if (lastEnd > prev) {
                        this[key] = lastEnd
                    }
                }
            }
        }

        streamJob = viewModelScope.launch(Dispatchers.IO) {
            seedLinkClient.streamRealTime(
                host = host,
                port = port,
                streams = streams,
                backfillSeconds = backfillSeconds,
                initialStationResumeTimeMs = initialResumeMap,
                networkReconnectSignal = networkReconnectSignal,
                onConnecting = {
                    val msg = String.format(Locale.US, currentStrings().handshakePattern, host, port)
                    _uiState.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.CONNECTING,
                            statusMessage = msg
                        )
                    }
                },
                onConnected = { info ->
                    wasNetworkLost = false
                    lastAcceptedStreamCount = info.acceptedStreams
                    lastRejectedStationCount = info.rejectedStations.size
                    val str = currentStrings()
                    val rejectedNote = if (info.rejectedStations.isNotEmpty()) {
                        String.format(Locale.US, str.rejectedStationsPattern, info.rejectedStations.size)
                    } else ""
                    val liveMsg = String.format(Locale.US, str.liveStatusPattern, info.acceptedStreams, rejectedNote)
                    _uiState.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.LIVE,
                            serverBanner = "${info.serverVersion} • ${info.organization}".trim(' ', '•'),
                            statusMessage = liveMsg
                        )
                    }
                },
                onPacket = { packet ->
                    handleIncomingPacket(packet)
                },
                onReconnecting = { error, backoffMs ->
                    val str = currentStrings()
                    val reconnectMsg = if (wasNetworkLost) {
                        str.networkLostReconnectingMsg
                    } else {
                        String.format(Locale.US, str.reconnectingPattern, error, (backoffMs / 1000L))
                    }
                    _uiState.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.RECONNECTING,
                            statusMessage = reconnectMsg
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
        packet.rawPayload?.let { bytes ->
            miniSeedDiskCache.writeRecord(rec.streamKey, rec.startTimeMs, rec.endTimeMs, bytes)
        }
        packetCounter.incrementAndGet()
        recentPacketRateCounter.incrementAndGet()
        recentDecodeMicros.set(packet.decodeDurationMicros)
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
                        gainMode = snapshotState.gainMode,
                        language = snapshotState.appLanguage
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
                val targetPeriodMs = if (snapshotState.isStreaming && snapshotState.isLiveFollowing) 180L else 240L
                val remaining = (targetPeriodMs - spent).coerceAtLeast(50L)
                withTimeoutOrNull(remaining) {
                    renderSignal.receive()
                }
            }
        }
    }

    fun toggleTheme() {
        val next = !_uiState.value.isDarkTheme
        _uiState.update { it.copy(isDarkTheme = next) }
        viewModelScope.launch(NonCancellable) { prefsRepo.saveDarkTheme(next) }
    }

    fun toggleLanguage() {
        val next = if (_uiState.value.appLanguage == AppLanguage.INDONESIAN) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.INDONESIAN
        }
        val s = stringsFor(next)
        _uiState.update { current ->
            val refreshedStatus = when (current.connectionStatus) {
                ConnectionStatus.DISCONNECTED -> if (current.serverHost.isBlank() || current.serverPort == null || current.streams.isEmpty()) {
                    if (current.streams.isEmpty() && current.serverHost.isBlank()) s.defaultNoServerMsg else s.notConnectedHint
                } else {
                    String.format(Locale.US, s.readyToStreamPattern, current.streams.size)
                }
                ConnectionStatus.CONNECTING -> {
                    val host = current.serverHost.ifBlank { "--" }
                    val port = current.serverPort ?: 18000
                    String.format(Locale.US, s.connectingPattern, host, port, current.streams.size)
                }
                ConnectionStatus.LIVE -> {
                    val count = lastAcceptedStreamCount.takeIf { it > 0 } ?: current.streams.size
                    val rej = if (lastRejectedStationCount > 0) {
                        String.format(Locale.US, s.rejectedStationsPattern, lastRejectedStationCount)
                    } else ""
                    String.format(Locale.US, s.liveStatusPattern, count, rej)
                }
                ConnectionStatus.RECONNECTING -> s.networkLostReconnectingMsg
                ConnectionStatus.ERROR -> current.statusMessage
            }
            current.copy(
                appLanguage = next,
                statusMessage = refreshedStatus,
                inventoryImportState = current.inventoryImportState.copy(statusMessage = null, error = null),
                pdfExportState = PdfExportUiState()
            )
        }
        renderSignal.trySend(Unit)
        viewModelScope.launch(NonCancellable) { prefsRepo.saveAppLanguage(next) }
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

    fun openAboutSheet(open: Boolean) {
        _uiState.update {
            it.copy(
                showAboutSheet = open,
                pdfExportState = if (!open) PdfExportUiState() else it.pdfExportState
            )
        }
    }

    fun toggleGridLayout() {
        _uiState.update { it.copy(isGridLayoutEnabled = !it.isGridLayoutEnabled) }
    }

    fun clearPdfExportFeedback() {
        _uiState.update { it.copy(pdfExportState = PdfExportUiState()) }
    }

    fun exportBookPdf(uri: Uri) {
        val activeLang = _uiState.value.appLanguage
        val strings = stringsFor(activeLang)
        _uiState.update {
            it.copy(
                pdfExportState = PdfExportUiState(
                    isExporting = true,
                    statusMessage = strings.exportingPdfLabel,
                    error = null
                )
            )
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                BookPdfExporter.exportToUri(
                    context = getApplication<Application>().applicationContext,
                    uri = uri,
                    language = activeLang,
                    versionName = BuildConfig.VERSION_NAME
                )
            }
            val latestStrings = currentStrings()
            _uiState.update { current ->
                result.fold(
                    onSuccess = { pages ->
                        current.copy(
                            pdfExportState = PdfExportUiState(
                                isExporting = false,
                                statusMessage = String.format(Locale.US, latestStrings.pdfExportSuccessPattern, pages),
                                error = null
                            )
                        )
                    },
                    onFailure = { err ->
                        current.copy(
                            pdfExportState = PdfExportUiState(
                                isExporting = false,
                                statusMessage = null,
                                error = String.format(
                                    Locale.US,
                                    latestStrings.pdfExportFailedPattern,
                                    err.message ?: err.javaClass.simpleName
                                )
                            )
                        )
                    }
                )
            }
        }
    }

    fun clearMiniSeedExportFeedback() {
        _uiState.update { it.copy(miniSeedExportState = MiniSeedExportUiState()) }
    }

    fun exportStationMiniSeed(
        streamKey: StreamKey,
        durationMinutes: Int,
        destinationUri: Uri
    ) {
        val allStreams = _uiState.value.streams
        val sameStationStreams = allStreams.filter { it.stationId == streamKey.stationId }
        val targetStreams = if (sameStationStreams.size in 2..3) {
            sameStationStreams
        } else {
            listOf(streamKey)
        }

        val strings = currentStrings()
        _uiState.update {
            it.copy(
                miniSeedExportState = MiniSeedExportUiState(
                    isExporting = true,
                    statusMessage = strings.exportingMiniSeedLabel,
                    error = null
                )
            )
        }

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val durationMs = durationMinutes.toLong() * 60_000L
            val startMs = now - durationMs
            val endMs = now

            val streamIds = targetStreams.map { it.id }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(destinationUri)?.use { out ->
                        miniSeedDiskCache.exportStreams(streamIds, startMs, endMs, out)
                    } ?: error("Tidak dapat membuka file tujuan")
                }
            }

            val s = currentStrings()
            _uiState.update { current ->
                result.fold(
                    onSuccess = { count ->
                        if (count > 0) {
                            current.copy(
                                miniSeedExportState = MiniSeedExportUiState(
                                    isExporting = false,
                                    statusMessage = String.format(Locale.US, s.miniSeedExportSuccessPattern, count, durationMinutes),
                                    error = null
                                )
                            )
                        } else {
                            current.copy(
                                miniSeedExportState = MiniSeedExportUiState(
                                    isExporting = false,
                                    statusMessage = null,
                                    error = s.miniSeedExportNoData
                                )
                            )
                        }
                    },
                    onFailure = { err ->
                        current.copy(
                            miniSeedExportState = MiniSeedExportUiState(
                                isExporting = false,
                                statusMessage = null,
                                error = String.format(Locale.US, s.miniSeedExportFailedPattern, err.message ?: err.javaClass.simpleName)
                            )
                        )
                    }
                )
            }
        }
    }

    fun applyServerConfig(host: String, port: Int?, streams: List<StreamKey>, startAfterApply: Boolean = true) {
        val cleanHost = host.trim()
        val uniqueStations = streams.map { it.stationId }.distinct()
        val candidateStreams = if (uniqueStations.size == 1 && streams.size == 1) {
            val staId = uniqueStations.first()
            val entry = _uiState.value.stationCatalog[staId] ?: _uiState.value.serverCatalogState.stations.firstOrNull { it.stationId == staId }
            if (entry != null) {
                val triaxial = Sc3mlInventoryParser.selectTriaxialStreams(entry)
                if (triaxial.size >= 2) triaxial else streams
            } else {
                streams
            }
        } else {
            streams
        }
        val cleanStreams = candidateStreams.distinctBy { it.id }.take(StreamKey.MAX_ACTIVE_STREAMS)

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
        persistActiveCatalogSubsetAsync(cleanStreams)
        renderSignal.trySend(Unit)

        if (startAfterApply) {
            startStreaming()
        }
    }

    fun clearServerCatalog() {
        catalogJob?.cancel()
        catalogJob = null
        _uiState.update { current ->
            current.copy(
                stationCatalog = xmlCatalogMap,
                serverCatalogState = ServerCatalogUiState()
            )
        }
    }

    fun fetchServerCatalog(host: String, port: Int) {
        val cleanHost = host.trim()
        val s = currentStrings()
        if (cleanHost.isBlank() || port !in 1..65535) {
            _uiState.update {
                it.copy(
                    serverCatalogState = it.serverCatalogState.copy(
                        isLoading = false,
                        error = s.invalidHostOrPortForCatalog
                    )
                )
            }
            return
        }

        catalogJob?.cancel()
        _uiState.update {
            it.copy(
                serverCatalogState = it.serverCatalogState.copy(
                    isLoading = true,
                    error = null
                )
            )
        }

        catalogJob = viewModelScope.launch {
            val result = seedLinkClient.fetchStationCatalog(cleanHost, port)
            val str = currentStrings()
            result.onSuccess { stations ->
                if (stations.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            serverCatalogState = ServerCatalogUiState(
                                isLoading = false,
                                stations = emptyList(),
                                fetchedHostPort = "$cleanHost:$port",
                                error = String.format(Locale.US, str.emptyServerCatalogPattern, cleanHost, port)
                            )
                        )
                    }
                } else {
                    _uiState.update { current ->
                        val mergedMap = mergeCatalogMap(current.stationCatalog, stations)
                        current.copy(
                            stationCatalog = mergedMap,
                            serverCatalogState = ServerCatalogUiState(
                                isLoading = false,
                                stations = stations,
                                fetchedHostPort = "$cleanHost:$port",
                                error = null
                            )
                        )
                    }
                }
            }.onFailure { err ->
                val msg = err.message?.takeIf { it.isNotBlank() } ?: err.javaClass.simpleName
                _uiState.update {
                    it.copy(
                        serverCatalogState = it.serverCatalogState.copy(
                            isLoading = false,
                            error = String.format(Locale.US, str.failedServerCatalogPattern, cleanHost, port, msg)
                        )
                    )
                }
            }
        }
    }

    private fun mergeCatalogMap(
        existing: Map<String, StationCatalogEntry>,
        incoming: List<StationCatalogEntry>
    ): Map<String, StationCatalogEntry> {
        if (incoming.isEmpty()) return existing
        val out = LinkedHashMap(existing)
        for (st in incoming) {
            val prev = out[st.stationId]
            if (prev == null) {
                out[st.stationId] = st
            } else {
                val mergedChannels = (prev.channels + st.channels)
                    .distinctBy { "${it.location}.${it.channel}" }
                    .sortedWith(
                        compareBy(
                            { Sc3mlInventoryParser.channelPriority(it.channel) },
                            { it.location },
                            { it.channel }
                        )
                    )
                out[st.stationId] = prev.copy(
                    description = prev.description.ifBlank { st.description },
                    channels = mergedChannels
                )
            }
        }
        return out
    }

    private fun persistActiveCatalogSubsetAsync(activeStreams: List<StreamKey>) {
        val activeStationIds = activeStreams.map { it.stationId }.toSet()
        val catalogSnapshot = _uiState.value.stationCatalog
        if (catalogSnapshot.isEmpty() || activeStationIds.isEmpty()) return
        val toPersist = activeStationIds.mapNotNull { catalogSnapshot[it] }
        if (toPersist.isEmpty()) return
        viewModelScope.launch(NonCancellable) {
            statePersistenceMutex.withLock {
                prefsRepo.saveImportedInventory(toPersist)
            }
        }
    }

    fun removeStream(streamKey: StreamKey) {
        val wasStreaming = _uiState.value.isStreaming
        buffers.remove(streamKey.id)
        miniSeedDiskCache.clearCacheForStream(streamKey.id)

        var remainingCount = 0
        _uiState.update { current ->
            val remaining = current.streams.filterNot { it.id == streamKey.id }
            remainingCount = remaining.size
            current.copy(
                streams = remaining,
                traces = current.traces.filterNot { it.streamKey.id == streamKey.id },
                selectedTraceKey = if (current.selectedTraceKey?.id == streamKey.id) null else current.selectedTraceKey,
                inventoryImportState = current.inventoryImportState.copy(error = null)
            )
        }
        persistCurrentServerAndStreamsAsync()
        renderSignal.trySend(Unit)

        if (remainingCount == 0) {
            stopStreaming()
        } else if (wasStreaming) {
            startStreaming()
        } else {
            val s = currentStrings()
            _uiState.update {
                it.copy(statusMessage = String.format(Locale.US, s.readyToStreamPattern, remainingCount))
            }
        }
    }

    fun clearAllStreams() {
        buffers.clear()
        miniSeedDiskCache.clearAllCache()
        packetCounter.set(0L)
        recentPacketRateCounter.set(0L)
        currentPps = 0f
        _uiState.update {
            it.copy(
                streams = emptyList(),
                traces = emptyList(),
                selectedTraceKey = null,
                inventoryImportState = InventoryImportUiState()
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
        val startStrings = currentStrings()
        _uiState.update {
            it.copy(
                inventoryImportState = it.inventoryImportState.copy(
                    isImporting = true,
                    error = null,
                    statusMessage = String.format(Locale.US, startStrings.readingXmlPattern, uris.size)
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

            val s = currentStrings()
            val newXmlStreams = if (parsedStations.size == 1) {
                Sc3mlInventoryParser.selectTriaxialStreams(parsedStations.first())
            } else {
                parsedStations.mapNotNull { Sc3mlInventoryParser.selectPreferredXmlStream(it) }
            }.distinctBy { it.id }

            if (newXmlStreams.isNotEmpty()) {
                val activeLang = _uiState.value.appLanguage
                val mergeResult = StreamKey.mergeWithMaxLimit(
                    existing = _uiState.value.streams,
                    incoming = newXmlStreams,
                    maxLimit = StreamKey.MAX_ACTIVE_STREAMS,
                    language = activeLang
                )
                val warnNote = if (failedFiles > 0) {
                    String.format(Locale.US, s.emptyOrInvalidXmlNotePattern, failedFiles)
                } else ""

                xmlCatalogMap = mergeCatalogMap(xmlCatalogMap, parsedStations)

                _uiState.update { state ->
                    val mergedCatalog = mergeCatalogMap(state.stationCatalog, parsedStations)
                    if (mergeResult.addedStreams.isNotEmpty()) {
                        rebuildBuffers(mergeResult.mergedStreams, state.filterPreset)
                        val addedSummary = mergeResult.addedStreams.joinToString(", ") { it.shortLabel }.take(60)
                        state.copy(
                            streams = mergeResult.mergedStreams,
                            stationCatalog = mergedCatalog,
                            inventoryImportState = InventoryImportUiState(
                                isImporting = false,
                                importedStreams = mergeResult.addedStreams,
                                importBatchId = state.inventoryImportState.importBatchId + 1L,
                                statusMessage = String.format(
                                    Locale.US,
                                    s.addedXmlStreamsPattern,
                                    mergeResult.addedStreams.size,
                                    addedSummary,
                                    warnNote
                                ),
                                error = mergeResult.warningMessage
                            )
                        )
                    } else {
                        state.copy(
                            stationCatalog = mergedCatalog,
                            inventoryImportState = state.inventoryImportState.copy(
                                isImporting = false,
                                importedStreams = emptyList(),
                                statusMessage = if (mergeResult.warningMessage == null) {
                                    String.format(Locale.US, s.allXmlAlreadyActivePattern, warnNote)
                                } else null,
                                error = mergeResult.warningMessage
                            )
                        )
                    }
                }
                if (mergeResult.addedStreams.isNotEmpty()) {
                    persistCurrentServerAndStreamsAsync()
                    renderSignal.trySend(Unit)
                }
                persistActiveCatalogSubsetAsync(mergeResult.mergedStreams)
            } else {
                _uiState.update {
                    it.copy(
                        inventoryImportState = it.inventoryImportState.copy(
                            isImporting = false,
                            error = String.format(Locale.US, s.noValidStationsInXmlPattern, uris.size)
                        )
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }
        streamJob?.cancel()
        catalogJob?.cancel()
    }
}
