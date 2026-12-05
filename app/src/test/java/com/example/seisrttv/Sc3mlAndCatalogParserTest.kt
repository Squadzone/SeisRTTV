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
        assertEquals(4, ugm.channels.size) // BHZ, SHZ, BHN, BHE deduplicated
        assertEquals("BHZ", ugm.channels.first().channel)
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
}
