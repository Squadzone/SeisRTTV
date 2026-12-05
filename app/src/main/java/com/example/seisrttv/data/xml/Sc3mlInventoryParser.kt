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

                when (tag) {
                    "network" -> {
                        inNetwork = true
                        currentNet = attr(attributes, "code", "network").uppercase()
                    }
                    "station" -> {
                        inStation = true
                        val netAttr = attr(attributes, "network", "net")
                        if (netAttr.isNotBlank()) currentNet = netAttr.uppercase()
                        currentSta = attr(attributes, "code", "name").uppercase()
                        currentStaDesc = attr(attributes, "description", "desc")
                        currentLoc = ""
                        if (currentNet.isNotBlank() && currentSta.isNotBlank()) {
                            ensureStation(stationMap, currentNet, currentSta, currentStaDesc)
                        }
                    }
                    "sensorlocation", "location" -> {
                        inLocation = true
                        currentLoc = attr(attributes, "code", "location").uppercase()
                    }
                    "stream", "channel" -> {
                        inChannelOrStream = true
                        val chaCode = attr(attributes, "code", "seedname").uppercase()
                        val locAttr = attr(attributes, "locationCode", "location").uppercase()
                        val effectiveLoc = if (locAttr.isNotBlank() || !inLocation) locAttr else currentLoc
                        val type = attr(attributes, "type").ifBlank { "D" }.uppercase()

                        if (currentNet.isNotBlank() && currentSta.isNotBlank() && chaCode.isNotBlank() && type == "D") {
                            val st = ensureStation(stationMap, currentNet, currentSta, currentStaDesc)
                            st.channels.add(ChannelCatalogEntry(effectiveLoc, chaCode, type))
                        }
                    }
                    "binding", "key" -> {
                        val net = attr(attributes, "networkCode", "network").ifBlank { currentNet }.uppercase()
                        val sta = attr(attributes, "stationCode", "station").ifBlank { currentSta }.uppercase()
                        val cha = attr(attributes, "channelCode", "channel").uppercase()
                        val loc = attr(attributes, "locationCode", "location").uppercase()
                        if (net.isNotBlank() && sta.isNotBlank()) {
                            val st = ensureStation(stationMap, net, sta, "")
                            if (cha.isNotBlank()) {
                                st.channels.add(ChannelCatalogEntry(loc, cha, "D"))
                            } else if (st.channels.isEmpty()) {
                                st.channels.add(ChannelCatalogEntry(loc, "BHZ", "D"))
                                st.channels.add(ChannelCatalogEntry(loc, "HHZ", "D"))
                                st.channels.add(ChannelCatalogEntry(loc, "SHZ", "D"))
                            }
                        }
                    }
                    "description", "name" -> {
                        currentTextTag = tag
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
                    "stream", "channel" -> inChannelOrStream = false
                    "sensorlocation", "location" -> {
                        inLocation = false
                        currentLoc = ""
                    }
                    "station" -> {
                        if (currentNet.isNotBlank() && currentSta.isNotBlank()) {
                            val st = stationMap["$currentNet.$currentSta"]
                            if (st != null && st.channels.isEmpty()) {
                                st.channels.add(ChannelCatalogEntry("", "BHZ", "D"))
                                st.channels.add(ChannelCatalogEntry("", "HHZ", "D"))
                                st.channels.add(ChannelCatalogEntry("", "SHZ", "D"))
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

    private fun channelPriority(code: String): Int = when {
        code == "BHZ" -> 0
        code == "HHZ" -> 1
        code == "SHZ" -> 2
        code.endsWith("Z") -> 3
        else -> 4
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
