package com.example.seisrttv

import com.example.seisrttv.data.seedlink.SeedLinkClient
import com.example.seisrttv.data.xml.Sc3mlInventoryParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Sc3mlAndCatalogParserTest {

    @Test
    fun sc3mlParser_parsesSeisComPInventoryAndMergesMultipleFiles() {
        val file1 = """
            <?xml version="1.0" encoding="UTF-8"?>
            <seiscomp xmlns="http://geofon.gfz-potsdam.de/ns/seiscomp3-schema/0.12" version="0.12">
              <Inventory>
                <network publicID="Net/IA" code="IA">
                  <description>BMKG Indonesia</description>
                  <station publicID="Sta/UGM" code="UGM">
                    <description>Yogyakarta</description>
                    <sensorLocation publicID="Loc/00" code="">
                      <stream code="BHZ"/>
                      <stream code="BHN"/>
                      <stream code="BHE"/>
                    </sensorLocation>
                  </station>
                </network>
              </Inventory>
            </seiscomp>
        """.trimIndent()

        val file2 = """
            <seiscomp version="0.12">
              <Inventory>
                <network code="IA">
                  <station code="JAGI" description="Jajag East Java">
                    <sensorLocation code="00">
                      <stream code="HHZ"/>
                    </sensorLocation>
                  </station>
                  <station code="UGM">
                    <sensorLocation code="">
                      <stream code="BHZ"/>
                      <stream code="SHZ"/>
                    </sensorLocation>
                  </station>
                </network>
              </Inventory>
            </seiscomp>
        """.trimIndent()

        val list1 = Sc3mlInventoryParser.parseXmlString(file1)
        val list2 = Sc3mlInventoryParser.parseXmlString(file2)
        val merged = Sc3mlInventoryParser.mergeInventories(list1, list2)

        assertEquals(2, merged.size)
        val jagi = merged.first { it.station == "JAGI" }
        assertEquals("IA", jagi.network)
        assertEquals("00", jagi.channels.first().location)
        assertEquals("HHZ", jagi.channels.first().channel)

        val ugm = merged.first { it.station == "UGM" }
        assertEquals("Yogyakarta", ugm.description)
        assertEquals(4, ugm.channels.size) // SHZ, BHZ, BHN, BHE deduplicated
        assertEquals("SHZ", ugm.channels.first().channel)
    }

    @Test
    fun sc3mlParser_parsesFdsnStationXmlAndKeyBindings() {
        val fdsnXml = """
            <FDSNStationXML xmlns="http://www.fdsn.org/xml/station/1" schemaVersion="1.1">
              <Network code="GE">
                <Station code="LHMI">
                  <Name>Lhokseumawe</Name>
                  <Channel locationCode="" code="BHZ"/>
                </Station>
              </Network>
            </FDSNStationXML>
        """.trimIndent()

        val parsed = Sc3mlInventoryParser.parseXmlString(fdsnXml)
        assertEquals(1, parsed.size)
        assertEquals("GE", parsed[0].network)
        assertEquals("LHMI", parsed[0].station)
        assertEquals("BHZ", parsed[0].channels[0].channel)

        val keyXml = """
            <seiscomp>
              <binding networkCode="IA" stationCode="SMRI"/>
            </seiscomp>
        """.trimIndent()
        val keyParsed = Sc3mlInventoryParser.parseXmlString(keyXml)
        assertEquals(1, keyParsed.size)
        assertEquals("IA", keyParsed[0].network)
        assertEquals("SMRI", keyParsed[0].station)
        assertTrue(keyParsed[0].channels.any { it.channel == "BHZ" })
    }

    @Test
    fun slInfoChunk_stopsAtNulAndAvoidsStartTagError() {
        val client = SeedLinkClient()
        val xmlBytes = "<seedlink><station network=\"IA\" name=\"UGM\" description=\"Test\"><stream location=\"\" seedname=\"BHZ\" type=\"D\"/></station></seedlink>".toByteArray(Charsets.UTF_8)

        val record = ByteArray(512) { '<'.code.toByte() } // Simulate dirty tail bytes after NUL
        val buf = ByteBuffer.wrap(record).order(ByteOrder.BIG_ENDIAN)
        buf.putShort(20, 2026.toShort())
        buf.putShort(22, 100.toShort())
        buf.putShort(30, xmlBytes.size.toShort()) // numSamples = XML byte length
        buf.putShort(44, 64.toShort())            // dataOffset = 64
        xmlBytes.copyInto(record, 64)
        record[64 + xmlBytes.size] = 0 // NUL terminator

        val chunk = client.extractSlInfoChunk(record)
        val parsed = client.parseSeedLinkStreamsXml(chunk)
        assertEquals(1, parsed.size)
        assertEquals("IA", parsed[0].network)
        assertEquals("UGM", parsed[0].station)
        assertEquals("BHZ", parsed[0].channels[0].channel)
    }

    @Test
    fun infoStreamsParser_recoversIfDescriptionContainsUnescapedAngleBracket() {
        val client = SeedLinkClient()
        val quirkyXml = """
            <seedlink>
              <station network="GE" name="FAKI" description="Fakfak <Papua>">
                <stream location="" seedname="BHZ" type="D"/>
              </station>
            </seedlink>
        """.trimIndent()

        val parsed = client.parseSeedLinkStreamsXml(quirkyXml)
        assertEquals(1, parsed.size)
        assertEquals("GE", parsed[0].network)
        assertEquals("FAKI", parsed[0].station)
    }

    @Test
    fun selectPreferredXmlStream_prefersShzOr00ShzFromXml() {
        val xml = """
            <seiscomp>
              <Inventory>
                <network code="IA">
                  <station code="KMMI">
                    <sensorLocation code="00">
                      <stream code="BHZ"/>
                      <stream code="SHZ"/>
                    </sensorLocation>
                  </station>
                  <station code="PLAI">
                    <sensorLocation code="">
                      <stream code="BHZ"/>
                      <stream code="SHZ"/>
                    </sensorLocation>
                  </station>
                  <station code="UGM">
                    <sensorLocation code="">
                      <stream code="BHZ"/>
                    </sensorLocation>
                  </station>
                </network>
              </Inventory>
            </seiscomp>
        """.trimIndent()

        val stations = Sc3mlInventoryParser.parseXmlString(xml)
        val kmmi = Sc3mlInventoryParser.selectPreferredXmlStream(stations.first { it.station == "KMMI" })
        val plai = Sc3mlInventoryParser.selectPreferredXmlStream(stations.first { it.station == "PLAI" })
        val ugm = Sc3mlInventoryParser.selectPreferredXmlStream(stations.first { it.station == "UGM" })

        assertEquals("IA.KMMI.00.SHZ", kmmi?.id)
        assertEquals("IA.PLAI..SHZ", plai?.id)
        assertEquals("IA.UGM..BHZ", ugm?.id)
    }

    @Test
    fun selectPreferredXmlStream_handlesDashLocationAndChannelCode() {
        val xml = """
            <FDSNStationXML>
              <Network code="IA">
                <Station code="BKB">
                  <Channel locationCode="--" channelCode="SHZ"/>
                </Station>
                <Station code="MLKI">
                  <Channel code="00.SHZ"/>
                </Station>
              </Network>
            </FDSNStationXML>
        """.trimIndent()

        val stations = Sc3mlInventoryParser.parseXmlString(xml)
        val bkb = Sc3mlInventoryParser.selectPreferredXmlStream(stations.first { it.station == "BKB" })
        val mlki = Sc3mlInventoryParser.selectPreferredXmlStream(stations.first { it.station == "MLKI" })

        assertEquals("IA.BKB..SHZ", bkb?.id)
        assertEquals("SHZ", bkb?.seedLinkSelector)
        assertEquals("IA.MLKI.00.SHZ", mlki?.id)
        assertEquals("00SHZ", mlki?.seedLinkSelector)
    }

    @Test
    fun mergeWithMaxLimit_capsAt60AndWarnsWhenImportingOverLimitOrAlreadyFull() {
        val incoming65 = (1..65).map { idx ->
            com.example.seisrttv.data.model.StreamKey("IA", "ST${idx.toString().padStart(2, '0')}", "00", "SHZ")
        }

        // Case 1: Empty active list, XML contains 65 (> 60)
        val firstImport = com.example.seisrttv.data.model.StreamKey.mergeWithMaxLimit(
            existing = emptyList(),
            incoming = incoming65
        )
        assertEquals(60, firstImport.mergedStreams.size)
        assertEquals(60, firstImport.addedStreams.size)
        assertEquals(5, firstImport.skippedCount)
        assertTrue(firstImport.warningMessage?.contains("60") == true)

        // Case 2: Already 60 active stations, user tries to add 1 more
        val extra = listOf(com.example.seisrttv.data.model.StreamKey("IA", "NEW1", "00", "SHZ"))
        val whenFull = com.example.seisrttv.data.model.StreamKey.mergeWithMaxLimit(
            existing = firstImport.mergedStreams,
            incoming = extra
        )
        assertEquals(60, whenFull.mergedStreams.size)
        assertEquals(0, whenFull.addedStreams.size)
        assertEquals(1, whenFull.skippedCount)
        assertTrue(whenFull.warningMessage?.contains("Hapus") == true)

        // Case 3: 58 active stations, user imports 5 more -> only 2 accepted, 3 skipped, warning shown
        val partialExisting = firstImport.mergedStreams.take(58)
        val fiveMore = (61..65).map { idx ->
            com.example.seisrttv.data.model.StreamKey("IA", "ST$idx", "00", "SHZ")
        }
        val partialResult = com.example.seisrttv.data.model.StreamKey.mergeWithMaxLimit(
            existing = partialExisting,
            incoming = fiveMore
        )
        assertEquals(60, partialResult.mergedStreams.size)
        assertEquals(2, partialResult.addedStreams.size)
        assertEquals(3, partialResult.skippedCount)
        assertTrue(partialResult.warningMessage?.contains("Hapus", ignoreCase = true) == true)
    }

    @Test
    fun sc3mlParser_parsesSampleRateFromXml() {
        val xml = """
            <FDSNStationXML>
              <Network code="IA">
                <Station code="TEST">
                  <Channel code="SHZ" sampleRate="100.0">
                    <sampleRate>100.0</sampleRate>
                  </Channel>
                </Station>
              </Network>
            </FDSNStationXML>
        """.trimIndent()

        val parsed = Sc3mlInventoryParser.parseXmlString(xml)
        assertEquals(1, parsed.size)
        assertEquals(100.0, parsed[0].channels[0].sampleRateHz, 0.001)

        val streamKey = Sc3mlInventoryParser.selectPreferredXmlStream(parsed[0])
        assertEquals(100.0, streamKey?.sampleRateHz ?: 0.0, 0.001)
    }

    @Test
    fun serverInfoStreams_sortsShzAndZChannelsFirstAndFallbacksToAvailableZ() {
        val client = SeedLinkClient()
        val geofonLikeXml = """
            <seedlink>
              <station network="GE" name="SUMB" description="Sumba Indonesia">
                <stream location="--" seedname="BHE" type="D"/>
                <stream location="--" seedname="BHN" type="D"/>
                <stream location="--" seedname="LHZ" type="D"/>
                <stream location="--" seedname="BHZ" type="D"/>
              </station>
              <station network="IA" name="MNAI" description="Manna Bengkulu">
                <stream location="00" seedname="SHE" type="D"/>
                <stream location="00" seedname="SHZ" type="D"/>
                <stream location="00" seedname="HHZ" type="D"/>
              </station>
            </seedlink>
        """.trimIndent()

        val parsed = client.parseSeedLinkStreamsXml(geofonLikeXml)
        assertEquals(2, parsed.size)

        val sumb = parsed.first { it.station == "SUMB" }
        assertEquals("", sumb.channels.first().location)
        assertEquals("BHZ", sumb.channels.first().channel)
        assertEquals("GE.SUMB..BHZ", Sc3mlInventoryParser.selectPreferredXmlStream(sumb)?.id)

        val mnai = parsed.first { it.station == "MNAI" }
        assertEquals("00", mnai.channels.first().location)
        assertEquals("SHZ", mnai.channels.first().channel)
        assertEquals("IA.MNAI.00.SHZ", Sc3mlInventoryParser.selectPreferredXmlStream(mnai)?.id)
    }
}
