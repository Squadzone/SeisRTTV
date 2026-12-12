package com.example.seisrttv.data.xml

import com.example.seisrttv.data.model.ChannelCatalogEntry
import com.example.seisrttv.data.model.StationCatalogEntry
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import java.io.InputStream
import java.io.StringReader
import javax.xml.parsers.SAXParserFactory

/**
 * Parser untuk file XML inventori SeisComP (SC3ML), FDSN StationXML, dan SeisComP Key/Station XML.
 * Menggunakan SAXParser standar agar hemat memori, kompatibel dengan Android API 24+, dan bebas stub di unit test.
 */
object Sc3mlInventoryParser {

    fun parse(inputStream: InputStream): List<StationCatalogEntry> {
        val raw = inputStream.readBytes().toString(Charsets.UTF_8)
        return parseXmlString(raw)
    }

    fun parseXmlString(rawXml: String): List<StationCatalogEntry> {
        val cleanXml = sanitizeXml(rawXml)
        if (cleanXml.isBlank()) return emptyList()

        val stationMap = LinkedHashMap<String, MutableStation>()
        val factory = SAXParserFactory.newInstance().apply {
            isNamespaceAware = false
        }
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }

        val saxParser = factory.newSAXParser()
        val handler = object : DefaultHandler() {
            var currentNet = ""
            var currentSta = ""
            var currentStaDesc = ""
            var currentLoc = ""
            var currentSampleRate = 0.0
            var inNetwork = false
            var inStation = false
            var inLocation = false
            var inChannelOrStream = false
            var currentTextTag: String? = null
            val textBuffer = StringBuilder()

            override fun startElement(
                uri: String?,
                localName: String?,
                qName: String?,
                attributes: Attributes
            ) {
                val rawName = localName?.takeIf { it.isNotBlank() } ?: qName.orEmpty()
                val tag = rawName.substringAfter(':').lowercase()
                textBuffer.clear()

                val srAttr = attr(attributes, "sampleRate", "rate", "samplesPerSecond").toDoubleOrNull() ?: 0.0
                if (srAttr > 0.0) currentSampleRate = srAttr

                when (tag) {
                    "network" -> {
                        inNetwork = true
                        currentNet = attr(attributes, "code", "networkCode", "network").uppercase()
                    }
                    "station" -> {
                        inStation = true
                        val netAttr = attr(attributes, "network", "networkCode", "net")
                        if (netAttr.isNotBlank()) currentNet = netAttr.uppercase()
                        currentSta = attr(attributes, "code", "stationCode", "name").uppercase()
                        currentStaDesc = attr(attributes, "description", "desc")
                        currentLoc = ""
                        if (currentNet.isNotBlank() && currentSta.isNotBlank()) {
                            ensureStation(stationMap, currentNet, currentSta, currentStaDesc)
                        }
                    }
                    "sensorlocation", "location" -> {
                        inLocation = true
                        currentLoc = normalizeLocation(attr(attributes, "code", "locationCode", "location"))
                    }
                    "stream", "channel" -> {
                        inChannelOrStream = true
                        currentSampleRate = attr(attributes, "sampleRate", "rate", "samplesPerSecond").toDoubleOrNull() ?: 0.0
                        val rawCha = attr(attributes, "code", "seedname", "channelCode", "channel").uppercase()
                        val rawLocAttr = normalizeLocation(attr(attributes, "locationCode", "location"))
                        val (parsedLoc, chaCode) = if ('.' in rawCha) {
                            val parts = rawCha.split('.', limit = 2)
                            normalizeLocation(parts[0]) to parts[1].trim()
                        } else {
                            rawLocAttr to rawCha
                        }
                        val effectiveLoc = if (parsedLoc.isNotBlank() || !inLocation) parsedLoc else currentLoc
                        val type = attr(attributes, "type").ifBlank { "D" }.uppercase()
                        val isDataType = type == "D" || type == "CONTINUOUS" || type == "GEOPHYSICAL"

                        if (currentNet.isNotBlank() && currentSta.isNotBlank() && chaCode.isNotBlank() && isDataType) {
                            val st = ensureStation(stationMap, currentNet, currentSta, currentStaDesc)
                            st.channels.add(ChannelCatalogEntry(effectiveLoc, chaCode, "D", currentSampleRate))
                        }
                    }
                    "samplerate", "rate", "samplespersecond", "number", "description", "name" -> {
                        currentTextTag = tag
                    }
                    "binding", "key" -> {
                        val net = attr(attributes, "networkCode", "network").ifBlank { currentNet }.uppercase()
                        val sta = attr(attributes, "stationCode", "station").ifBlank { currentSta }.uppercase()
                        val cha = attr(attributes, "channelCode", "channel").uppercase()
                        val loc = normalizeLocation(attr(attributes, "locationCode", "location"))
                        val sr = attr(attributes, "sampleRate", "rate").toDoubleOrNull() ?: 0.0
                        if (net.isNotBlank() && sta.isNotBlank()) {
                            val st = ensureStation(stationMap, net, sta, "")
                            if (cha.isNotBlank()) {
                                st.channels.add(ChannelCatalogEntry(loc, cha, "D", sr))
                            } else if (st.channels.isEmpty()) {
                                st.channels.add(ChannelCatalogEntry(loc, "BHZ", "D", sr))
                                st.channels.add(ChannelCatalogEntry(loc, "HHZ", "D", sr))
                                st.channels.add(ChannelCatalogEntry(loc, "SHZ", "D", sr))
                            }
                        }
                    }
                }
            }

            override fun characters(ch: CharArray, start: Int, length: Int) {
                if (currentTextTag != null) {
                    textBuffer.append(ch, start, length)
                }
            }

            override fun endElement(uri: String?, localName: String?, qName: String?) {
                val rawName = localName?.takeIf { it.isNotBlank() } ?: qName.orEmpty()
                val tag = rawName.substringAfter(':').lowercase()

                when (tag) {
                    "samplerate", "rate", "samplespersecond", "number" -> {
                        val v = textBuffer.toString().trim().toDoubleOrNull() ?: 0.0
                        if (v > 0.0) currentSampleRate = v
                        currentTextTag = null
                    }
                    "description", "name" -> {
                        val value = textBuffer.toString().trim()
                        if (value.isNotBlank() && inStation && !inLocation && !inChannelOrStream && currentStaDesc.isBlank()) {
                            currentStaDesc = value
                            if (currentNet.isNotBlank() && currentSta.isNotBlank()) {
                                ensureStation(stationMap, currentNet, currentSta, value)
                            }
                        }
                        currentTextTag = null
                    }
                    "stream", "channel" -> {
                        inChannelOrStream = false
                        currentSampleRate = 0.0
                    }
                    "sensorlocation", "location" -> {
                        inLocation = false
                        currentLoc = ""
                    }
                    "station" -> {
                        if (currentNet.isNotBlank() && currentSta.isNotBlank()) {
                            val st = stationMap["$currentNet.$currentSta"]
                            if (st != null && st.channels.isEmpty()) {
                                st.channels.add(ChannelCatalogEntry("", "BHZ", "D", 0.0))
                                st.channels.add(ChannelCatalogEntry("", "HHZ", "D", 0.0))
                                st.channels.add(ChannelCatalogEntry("", "SHZ", "D", 0.0))
                            }
                        }
                        inStation = false
                        currentSta = ""
                        currentStaDesc = ""
                    }
                    "network" -> {
                        inNetwork = false
                        currentNet = ""
                    }
                }
            }
        }

        saxParser.parse(InputSource(StringReader(cleanXml)), handler)

        return stationMap.values
            .filter { it.channels.isNotEmpty() }
            .map { st ->
                StationCatalogEntry(
                    network = st.network,
                    station = st.station,
                    description = st.description,
                    channels = st.channels.distinctBy { "${it.location}.${it.channel}" }
                        .sortedWith(compareBy({ channelPriority(it.channel) }, { it.location }, { it.channel }))
                )
            }
            .sortedWith(compareBy({ it.network }, { it.station }))
    }

    fun mergeInventories(
        existing: List<StationCatalogEntry>,
        incoming: List<StationCatalogEntry>
    ): List<StationCatalogEntry> {
        val merged = LinkedHashMap<String, MutableStation>()
        for (st in existing + incoming) {
            val key = "${st.network}.${st.station}"
            val target = merged.getOrPut(key) {
                MutableStation(st.network, st.station, st.description)
            }
            if (target.description.isBlank() && st.description.isNotBlank()) {
                target.description = st.description
            }
            target.channels.addAll(st.channels)
        }
        return merged.values
            .map { st ->
                StationCatalogEntry(
                    network = st.network,
                    station = st.station,
                    description = st.description,
                    channels = st.channels.distinctBy { "${it.location}.${it.channel}" }
                        .sortedWith(compareBy({ channelPriority(it.channel) }, { it.location }, { it.channel }))
                )
            }
            .sortedWith(compareBy({ it.network }, { it.station }))
    }

    fun selectPreferredXmlStream(entry: StationCatalogEntry): com.example.seisrttv.data.model.StreamKey? {
        val preferred = entry.channels.firstOrNull {
            it.channel.equals("SHZ", ignoreCase = true) && it.location == "00"
        } ?: entry.channels.firstOrNull {
            it.channel.equals("SHZ", ignoreCase = true) && it.location.isBlank()
        } ?: entry.channels.firstOrNull {
            it.channel.equals("SHZ", ignoreCase = true)
        } ?: entry.channels.firstOrNull {
            it.channel.equals("BHZ", ignoreCase = true)
        } ?: entry.channels.firstOrNull {
            it.channel.equals("HHZ", ignoreCase = true)
        } ?: entry.channels.firstOrNull {
            it.channel.equals("EHZ", ignoreCase = true)
        } ?: entry.channels.firstOrNull {
            it.channel.endsWith("Z", ignoreCase = true)
        } ?: entry.channels.firstOrNull()

        return preferred?.let { ch ->
            com.example.seisrttv.data.model.StreamKey(
                network = entry.network,
                station = entry.station,
                location = ch.location,
                channel = ch.channel,
                sampleRateHz = ch.sampleRateHz
            )
        }
    }

    /**
     * Selects up to 3 components (Z, N, E or Z, 1, 2) for a single station,
     * defaulting to SH? instruments with fallback to BH?, HH?, EH?, or any available triaxial group.
     */
    fun selectTriaxialStreams(entry: StationCatalogEntry): List<com.example.seisrttv.data.model.StreamKey> {
        if (entry.channels.isEmpty()) return emptyList()

        fun componentOrder(ch: String): Int = when (ch.lastOrNull()?.uppercaseChar()) {
            'Z' -> 0
            'N', '1' -> 1
            'E', '2' -> 2
            else -> 3
        }

        val candidatePrefixes = listOf("SH", "BH", "HH", "EH")
        for (prefix in candidatePrefixes) {
            val matches = entry.channels.filter {
                it.channel.length >= 2 && it.channel.take(2).equals(prefix, ignoreCase = true)
            }
            if (matches.isNotEmpty()) {
                val byLoc = matches.groupBy { it.location }
                val preferredLoc = byLoc.keys.sortedWith(
                    compareBy({ if (it == "00" || it.isBlank()) 0 else 1 }, { it })
                ).firstOrNull()
                val locChannels = (if (preferredLoc != null) byLoc[preferredLoc] else null) ?: matches
                val distinctChannels = locChannels.distinctBy { it.channel.uppercase() }
                    .sortedWith(compareBy({ componentOrder(it.channel) }, { it.channel }))

                if (distinctChannels.isNotEmpty()) {
                    return distinctChannels.take(3).map { ch ->
                        com.example.seisrttv.data.model.StreamKey(
                            network = entry.network,
                            station = entry.station,
                            location = ch.location,
                            channel = ch.channel,
                            sampleRateHz = ch.sampleRateHz
                        )
                    }
                }
            }
        }

        // Fallback: any 3 channels or all available
        val fallbackList = entry.channels.distinctBy { "${it.location}.${it.channel}".uppercase() }
            .sortedWith(compareBy({ channelPriority(it.channel) }, { componentOrder(it.channel) }, { it.channel }))
            .take(3)

        return fallbackList.map { ch ->
            com.example.seisrttv.data.model.StreamKey(
                network = entry.network,
                station = entry.station,
                location = ch.location,
                channel = ch.channel,
                sampleRateHz = ch.sampleRateHz
            )
        }
    }

    internal fun channelPriority(code: String): Int = when {
        code.equals("SHZ", ignoreCase = true) -> 0
        code.equals("BHZ", ignoreCase = true) -> 1
        code.equals("HHZ", ignoreCase = true) -> 2
        code.equals("EHZ", ignoreCase = true) -> 3
        code.endsWith("Z", ignoreCase = true) -> 4
        else -> 5
    }

    private fun ensureStation(
        map: MutableMap<String, MutableStation>,
        net: String,
        sta: String,
        desc: String
    ): MutableStation {
        val key = "$net.$sta"
        val existing = map[key]
        if (existing != null) {
            if (existing.description.isBlank() && desc.isNotBlank()) {
                existing.description = desc
            }
            return existing
        }
        return MutableStation(net, sta, desc).also { map[key] = it }
    }

    private fun attr(attributes: Attributes, vararg names: String): String {
        for (n in names) {
            val v = attributes.getValue(n)
            if (!v.isNullOrBlank()) return v.trim()
        }
        for (i in 0 until attributes.length) {
            val attrName = attributes.getQName(i).substringAfter(':')
            if (names.any { it.equals(attrName, ignoreCase = true) }) {
                return attributes.getValue(i)?.trim().orEmpty()
            }
        }
        return ""
    }

    private fun normalizeLocation(raw: String): String {
        val clean = raw.trim().uppercase()
        return if (clean == "--" || clean == "-") "" else clean
    }

    internal fun sanitizeXml(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        var started = false
        for (ch in raw) {
            if (!started) {
                if (ch == '<') {
                    started = true
                    sb.append(ch)
                }
                continue
            }
            if (ch == '\u0000') break
            val code = ch.code
            if (code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') {
                sb.append(ch)
            } else {
                sb.append(' ')
            }
        }
        return sb.toString()
    }

    private class MutableStation(
        val network: String,
        val station: String,
        var description: String,
        val channels: MutableList<ChannelCatalogEntry> = mutableListOf()
    )
}
