package com.example.seisrttv.data.seedlink

import com.example.seisrttv.data.miniseed.MiniSeedDecoder
import com.example.seisrttv.data.miniseed.MiniSeedRecord
import com.example.seisrttv.data.model.ChannelCatalogEntry
import com.example.seisrttv.data.model.StationCatalogEntry
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.data.xml.Sc3mlInventoryParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import javax.xml.parsers.SAXParserFactory
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.io.StringReader
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class SeedLinkHandshakeInfo(
    val serverVersion: String,
    val organization: String,
    val acceptedStreams: Int,
    val rejectedStations: List<String>
)

data class SeedLinkPacket(
    val sequence: String,
    val record: MiniSeedRecord,
    val receivedAtMs: Long,
    val decodeDurationMicros: Long,
    val rawPayload: ByteArray? = null
)

/**
 * Low-latency SeedLink v3 TCP client with TCP_NODELAY, direct 520-byte framing,
 * TIME backfill support, automatic exponential-backoff reconnect, and hardened INFO STREAMS catalog parser.
 */
class SeedLinkClient {

    companion object {
        private const val PACKET_HEADER_BYTES = 8
        private const val MINISEED_BYTES = 512
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val STREAM_SO_TIMEOUT_MS = 12_000
        private const val MAX_CONSECUTIVE_TIMEOUTS = 2
        private const val RECONNECT_OVERLAP_MS = 500L
        private const val STALLED_SOCKET_AGE_MS = 2_500L
    }

    suspend fun streamRealTime(
        host: String,
        port: Int,
        streams: List<StreamKey>,
        backfillSeconds: Int,
        initialStationResumeTimeMs: Map<String, Long> = emptyMap(),
        networkReconnectSignal: Flow<Unit>? = null,
        onConnecting: () -> Unit,
        onConnected: (SeedLinkHandshakeInfo) -> Unit,
        onPacket: (SeedLinkPacket) -> Unit,
        onReconnecting: (String, Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        var attempt = 0
        val stationLastEndTimeMs = ConcurrentHashMap<String, Long>(initialStationResumeTimeMs)

        while (currentCoroutineContext().isActive) {
            var socket: Socket? = null
            var watcherJob: Job? = null
            val wokenByNetwork = AtomicBoolean(false)
            val lastPacketAtMs = AtomicLong(System.currentTimeMillis())
            try {
                onConnecting()
                socket = Socket().apply {
                    tcpNoDelay = true
                    keepAlive = true
                    receiveBufferSize = 65_536
                    soTimeout = STREAM_SO_TIMEOUT_MS
                }
                socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)
                lastPacketAtMs.set(System.currentTimeMillis())

                val input = BufferedInputStream(socket.getInputStream(), 65_536)
                val output = socket.getOutputStream()

                sendCommand(output, "HELLO")
                val versionLine = readAsciiLine(input) ?: throw EOFException("Connection closed during HELLO")
                val orgLine = readAsciiLine(input) ?: ""

                val byStation = streams.groupBy { it.network.uppercase() to it.station.uppercase() }
                val stationCount = byStation.size
                val rejectedStations = mutableListOf<String>()
                var acceptedCount = 0
                val nowMs = System.currentTimeMillis()

                for ((netSta, stationStreams) in byStation) {
                    val (net, sta) = netSta
                    sendCommand(output, "STATION $sta $net")
                    val staResp = readAsciiLine(input) ?: throw EOFException("Connection closed during STATION")
                    if (!staResp.equals("OK", ignoreCase = true)) {
                        rejectedStations.add("$net.$sta")
                        continue
                    }

                    var anySelectOk = false
                    for (stream in stationStreams) {
                        val selector = stream.seedLinkSelector
                        sendCommand(output, "SELECT $selector")
                        val selResp = readAsciiLine(input) ?: throw EOFException("Connection closed during SELECT")
                        if (selResp.equals("OK", ignoreCase = true)) {
                            anySelectOk = true
                            acceptedCount++
                        }
                    }

                    if (!anySelectOk) {
                        rejectedStations.add("$net.$sta")
                        continue
                    }

                    val stationLastEnd = stationLastEndTimeMs["$net.$sta"] ?: 0L
                    val resumeMs = computeResumeTimeMs(
                        stationLastEndMs = stationLastEnd,
                        nowMs = nowMs,
                        backfillSeconds = backfillSeconds,
                        stationCount = stationCount
                    )

                    if (resumeMs != null) {
                        sendCommand(output, "TIME ${formatSeedLinkTime(resumeMs)}")
                        val timeResp = readAsciiLine(input) ?: throw EOFException("Connection closed during TIME")
                        if (!timeResp.equals("OK", ignoreCase = true)) {
                            sendCommand(output, "DATA")
                            readAsciiLine(input)
                        }
                    } else {
                        sendCommand(output, "DATA")
                        readAsciiLine(input)
                    }
                }

                if (acceptedCount == 0) {
                    throw IllegalStateException("No streams accepted by SeedLink server")
                }

                sendCommand(output, "END")
                output.flush()
                lastPacketAtMs.set(System.currentTimeMillis())

                if (networkReconnectSignal != null) {
                    val activeSock = socket
                    val scope = CoroutineScope(currentCoroutineContext() + Job(currentCoroutineContext()[Job]))
                    watcherJob = scope.launch {
                        networkReconnectSignal.collect {
                            if (System.currentTimeMillis() - lastPacketAtMs.get() > STALLED_SOCKET_AGE_MS) {
                                wokenByNetwork.set(true)
                                try {
                                    activeSock.close()
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                }

                attempt = 0
                onConnected(
                    SeedLinkHandshakeInfo(
                        serverVersion = versionLine,
                        organization = orgLine,
                        acceptedStreams = acceptedCount,
                        rejectedStations = rejectedStations
                    )
                )

                val headerBuf = ByteArray(PACKET_HEADER_BYTES)
                val payloadBuf = ByteArray(MINISEED_BYTES)
                var timeouts = 0
                var burstYieldCounter = 0

                while (currentCoroutineContext().isActive) {
                    try {
                        readFully(input, headerBuf, PACKET_HEADER_BYTES)
                        readFully(input, payloadBuf, MINISEED_BYTES)
                        timeouts = 0
                    } catch (_: SocketTimeoutException) {
                        timeouts++
                        if (timeouts >= MAX_CONSECUTIVE_TIMEOUTS) {
                            throw SocketTimeoutException("Stream timeout (${timeouts * STREAM_SO_TIMEOUT_MS / 1000}s tanpa paket)")
                        }
                        continue
                    }

                    val receivedAt = System.currentTimeMillis()
                    lastPacketAtMs.set(receivedAt)

                    val headerStr = String(headerBuf, Charsets.US_ASCII)
                    if (headerStr.startsWith("SLINFO") || !headerStr.startsWith("SL")) {
                        continue
                    }

                    val t0 = System.nanoTime()
                    val record = MiniSeedDecoder.decode(payloadBuf, MINISEED_BYTES) ?: continue
                    val decodeMicros = (System.nanoTime() - t0) / 1_000L
                    if (record.numSamples > 0) {
                        val staKey = record.streamKey.stationId
                        val prev = stationLastEndTimeMs[staKey] ?: 0L
                        if (record.endTimeMs > prev) {
                            stationLastEndTimeMs[staKey] = record.endTimeMs
                        }
                    }
                    val seq = headerStr.substring(2).trim()
                    onPacket(
                        SeedLinkPacket(
                            sequence = seq,
                            record = record,
                            receivedAtMs = receivedAt,
                            decodeDurationMicros = decodeMicros,
                            rawPayload = payloadBuf.copyOf()
                        )
                    )
                    if ((++burstYieldCounter and 31) == 0) {
                        yield()
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (wokenByNetwork.get()) {
                    attempt = 0
                    continue
                }
                attempt++
                val backoffMs = minOf(15_000L, 1_500L * (1 shl minOf(attempt - 1, 3)))
                val message = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                onReconnecting(message, backoffMs)
                if (networkReconnectSignal != null) {
                    val wokeEarly = withTimeoutOrNull(backoffMs) {
                        networkReconnectSignal.first()
                    }
                    if (wokeEarly != null) {
                        attempt = 0
                    }
                } else {
                    delay(backoffMs)
                }
            } finally {
                watcherJob?.cancel()
                try {
                    socket?.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    internal fun computeResumeTimeMs(
        stationLastEndMs: Long,
        nowMs: Long,
        backfillSeconds: Int,
        stationCount: Int = 1
    ): Long? {
        val catchupCapMs = when {
            stationCount > 30 -> 15_000L
            stationCount > 10 -> 30_000L
            else -> 60_000L
        }
        val initialCapSeconds = when {
            stationCount > 30 -> minOf(backfillSeconds, 45)
            stationCount > 10 -> minOf(backfillSeconds, 120)
            else -> backfillSeconds
        }
        return when {
            stationLastEndMs > 0L -> {
                val exactResume = (stationLastEndMs - RECONNECT_OVERLAP_MS).coerceAtLeast(0L)
                val minBound = (nowMs - catchupCapMs).coerceAtLeast(0L)
                maxOf(exactResume, minBound)
            }
            initialCapSeconds > 0 -> (nowMs - initialCapSeconds * 1_000L).coerceAtLeast(0L)
            else -> null
        }
    }

    suspend fun fetchStationCatalog(
        host: String,
        port: Int
    ): Result<List<StationCatalogEntry>> = withContext(Dispatchers.IO) {
        var socket: Socket? = null
        try {
            socket = Socket().apply {
                tcpNoDelay = true
                soTimeout = 15_000
            }
            socket.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)

            val input = BufferedInputStream(socket.getInputStream(), 65_536)
            val output = socket.getOutputStream()

            sendCommand(output, "INFO STREAMS")
            output.flush()

            val xmlBuilder = StringBuilder(131_072)
            val headerBuf = ByteArray(PACKET_HEADER_BYTES)
            val payloadBuf = ByteArray(MINISEED_BYTES)

            while (true) {
                // Peek first byte to detect ASCII ERROR line before blocking on 8+512 bytes
                input.mark(8)
                val first = input.read()
                if (first == -1) break
                input.reset()

                if (first == 'E'.code) {
                    val errLine = readAsciiLine(input) ?: "ERROR"
                    return@withContext Result.failure(
                        IllegalStateException("Server menolak INFO STREAMS ($errLine)")
                    )
                }

                readFully(input, headerBuf, PACKET_HEADER_BYTES)
                readFully(input, payloadBuf, MINISEED_BYTES)

                val headerStr = String(headerBuf, Charsets.US_ASCII)
                if (!headerStr.startsWith("SLINFO")) {
                    break
                }

                val chunk = extractSlInfoChunk(payloadBuf)
                if (chunk.isNotEmpty()) {
                    xmlBuilder.append(chunk)
                }
                if (headerBuf[7] != '*'.code.toByte()) {
                    break
                }
            }

            Result.success(parseSeedLinkStreamsXml(xmlBuilder.toString()))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Extracts exact UTF-8 XML bytes from a 512-byte SLINFO MiniSEED record without
     * trimming spaces across packet boundaries or leaking trailing buffer garbage after NUL.
     */
    internal fun extractSlInfoChunk(record: ByteArray): String {
        if (record.size < 48) return ""
        val yearBE = ((record[20].toInt() and 0xFF) shl 8) or (record[21].toInt() and 0xFF)
        val doyBE = ((record[22].toInt() and 0xFF) shl 8) or (record[23].toInt() and 0xFF)
        val yearLE = ((record[21].toInt() and 0xFF) shl 8) or (record[20].toInt() and 0xFF)
        val doyLE = ((record[23].toInt() and 0xFF) shl 8) or (record[22].toInt() and 0xFF)

        val bigEndian = when {
            yearBE in 1900..2200 && doyBE in 0..366 -> true
            yearLE in 1900..2200 && doyLE in 0..366 -> false
            else -> true
        }

        val numSamples = readUInt16(record, 30, bigEndian)
        var dataOffset = readUInt16(record, 44, bigEndian)
        if (dataOffset < 48 || dataOffset >= record.size) {
            dataOffset = 64
        }

        val maxAvail = record.size - dataOffset
        val rawLen = if (numSamples in 1..maxAvail) numSamples else maxAvail

        // Stop strictly at first NUL byte so uninitialized server tail bytes never leak into XML
        var validLen = 0
        while (validLen < rawLen && record[dataOffset + validLen] != 0.toByte()) {
            validLen++
        }
        return if (validLen > 0) {
            String(record, dataOffset, validLen, Charsets.UTF_8)
        } else {
            ""
        }
    }

    internal fun parseSeedLinkStreamsXml(rawXml: String): List<StationCatalogEntry> {
        val xml = Sc3mlInventoryParser.sanitizeXml(rawXml)
        if (xml.isBlank()) return emptyList()

        return try {
            parseStreamsWithPullParser(xml)
        } catch (_: Exception) {
            // Fallback tolerant tag scanner in case a SeedLink server emits unescaped '<' in descriptions
            parseStreamsFallbackRegex(xml)
        }
    }

    private fun parseStreamsWithPullParser(xml: String): List<StationCatalogEntry> {
        val stations = mutableListOf<StationCatalogEntry>()
        val factory = SAXParserFactory.newInstance().apply { isNamespaceAware = false }
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        val parser = factory.newSAXParser()

        val handler = object : DefaultHandler() {
            var currentNetwork = ""
            var currentStation = ""
            var currentDesc = ""
            var currentChannels = mutableListOf<ChannelCatalogEntry>()
            var inStation = false

            override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes) {
                val tag = (localName?.takeIf { it.isNotBlank() } ?: qName.orEmpty()).substringAfter(':').lowercase()
                when (tag) {
                    "station" -> {
                        currentNetwork = (attributes.getValue("network") ?: "").trim().uppercase()
                        currentStation = (attributes.getValue("name")
                            ?: attributes.getValue("code") ?: "").trim().uppercase()
                        currentDesc = (attributes.getValue("description") ?: "").trim()
                        currentChannels = mutableListOf()
                        inStation = true
                    }
                    "stream" -> if (inStation) {
                        val rawLoc = (attributes.getValue("location") ?: "").trim().uppercase()
                        val loc = if (rawLoc == "--" || rawLoc == "-") "" else rawLoc
                        val seedName = (attributes.getValue("seedname")
                            ?: attributes.getValue("code") ?: "").trim().uppercase()
                        val type = (attributes.getValue("type") ?: "D").trim().uppercase()
                        if (seedName.isNotEmpty() && type == "D") {
                            currentChannels.add(ChannelCatalogEntry(loc, seedName, type))
                        }
                    }
                }
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val tag = (localName?.takeIf { it.isNotBlank() } ?: qName.orEmpty()).substringAfter(':').lowercase()
                if (tag == "station" && inStation) {
                    if (currentStation.isNotEmpty() && currentChannels.isNotEmpty()) {
                        stations.add(
                            StationCatalogEntry(
                                network = currentNetwork,
                                station = currentStation,
                                description = currentDesc,
                                channels = currentChannels.distinctBy { "${it.location}.${it.channel}" }
                                    .sortedWith(
                                        compareBy(
                                            { Sc3mlInventoryParser.channelPriority(it.channel) },
                                            { it.location },
                                            { it.channel }
                                        )
                                    )
                            )
                        )
                    }
                    inStation = false
                }
            }
        }

        parser.parse(InputSource(StringReader(xml)), handler)
        return stations.sortedWith(compareBy({ it.network }, { it.station }))
    }

    private fun parseStreamsFallbackRegex(xml: String): List<StationCatalogEntry> {
        val stationBlockRegex = Regex("<station\\b([^>]*)>(.*?)</station>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val streamTagRegex = Regex("<stream\\b([^>]*)/?>", RegexOption.IGNORE_CASE)
        val attrRegex = Regex("(\\w+)\\s*=\\s*\"([^\"]*)\"")

        val out = mutableListOf<StationCatalogEntry>()
        for (stMatch in stationBlockRegex.findAll(xml)) {
            val attrs = attrRegex.findAll(stMatch.groupValues[1]).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
            val net = (attrs["network"] ?: "").trim().uppercase()
            val sta = (attrs["name"] ?: attrs["code"] ?: "").trim().uppercase()
            val desc = (attrs["description"] ?: "").trim()
            if (sta.isBlank()) continue

            val channels = mutableListOf<ChannelCatalogEntry>()
            for (chMatch in streamTagRegex.findAll(stMatch.groupValues[2])) {
                val chAttrs = attrRegex.findAll(chMatch.groupValues[1]).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                val rawLoc = (chAttrs["location"] ?: "").trim().uppercase()
                val loc = if (rawLoc == "--" || rawLoc == "-") "" else rawLoc
                val seedName = (chAttrs["seedname"] ?: chAttrs["code"] ?: "").trim().uppercase()
                val type = (chAttrs["type"] ?: "D").trim().uppercase()
                if (seedName.isNotEmpty() && type == "D") {
                    channels.add(ChannelCatalogEntry(loc, seedName, type))
                }
            }
            if (channels.isNotEmpty()) {
                out.add(
                    StationCatalogEntry(
                        network = net,
                        station = sta,
                        description = desc,
                        channels = channels.distinctBy { "${it.location}.${it.channel}" }
                            .sortedWith(
                                compareBy(
                                    { Sc3mlInventoryParser.channelPriority(it.channel) },
                                    { it.location },
                                    { it.channel }
                                )
                            )
                    )
                )
            }
        }
        return out.sortedWith(compareBy({ it.network }, { it.station }))
    }

    private fun readUInt16(bytes: ByteArray, offset: Int, bigEndian: Boolean): Int {
        val b0 = bytes[offset].toInt() and 0xFF
        val b1 = bytes[offset + 1].toInt() and 0xFF
        return if (bigEndian) (b0 shl 8) or b1 else (b1 shl 8) or b0
    }

    private fun sendCommand(output: OutputStream, cmd: String) {
        output.write("$cmd\r\n".toByteArray(Charsets.US_ASCII))
        output.flush()
    }

    private fun readAsciiLine(input: InputStream): String? {
        val baos = ByteArrayOutputStream(64)
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else baos.toString("US-ASCII").trimEnd('\r')
            }
            if (b == '\n'.code) {
                return baos.toString("US-ASCII").trimEnd('\r')
            }
            baos.write(b)
        }
    }

    private fun readFully(input: InputStream, buffer: ByteArray, length: Int) {
        var offset = 0
        while (offset < length) {
            val read = input.read(buffer, offset, length - offset)
            if (read == -1) throw EOFException("SeedLink stream berakhir tiba-tiba")
            offset += read
        }
    }

    private fun formatSeedLinkTime(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy,MM,dd,HH,mm,ss", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(epochMs))
    }
}
