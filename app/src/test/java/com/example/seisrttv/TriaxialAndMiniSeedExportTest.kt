package com.example.seisrttv

import com.example.seisrttv.data.docs.AppBookRepository
import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.data.model.ChannelCatalogEntry
import com.example.seisrttv.data.model.PublicSeedLinkCatalog
import com.example.seisrttv.data.model.StationCatalogEntry
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.data.xml.Sc3mlInventoryParser
import com.example.seisrttv.ui.components.computeZoomedWaveformSlice
import com.example.seisrttv.ui.components.findNearestPointForCursor
import com.example.seisrttv.ui.components.toggleCatalogStationSelection
import com.example.seisrttv.ui.i18n.IndonesianStrings
import com.example.seisrttv.ui.i18n.EnglishStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TriaxialAndMiniSeedExportTest {

    @Test
    fun selectTriaxialStreams_prioritizesShOverBhAndHh() {
        val entry = StationCatalogEntry(
            network = "IA",
            station = "UGM",
            description = "Yogyakarta Triaxial Station",
            channels = listOf(
                ChannelCatalogEntry("00", "BHZ", "D", 100.0),
                ChannelCatalogEntry("00", "BHN", "D", 100.0),
                ChannelCatalogEntry("00", "BHE", "D", 100.0),
                ChannelCatalogEntry("00", "SHZ", "D", 100.0),
                ChannelCatalogEntry("00", "SHN", "D", 100.0),
                ChannelCatalogEntry("00", "SHE", "D", 100.0),
                ChannelCatalogEntry("00", "HHZ", "D", 100.0)
            )
        )

        val triaxial = Sc3mlInventoryParser.selectTriaxialStreams(entry)
        assertEquals(3, triaxial.size)
        assertEquals(listOf("SHZ", "SHN", "SHE"), triaxial.map { it.channel })
    }

    @Test
    fun toggleCatalogStationSelection_allowsMultiStationAndDisablesSingleStationTriaxialMode() {
        val sta1 = StationCatalogEntry(
            network = "IA",
            station = "UGM",
            description = "Yogyakarta",
            channels = listOf(
                ChannelCatalogEntry("00", "SHZ", "D", 100.0),
                ChannelCatalogEntry("00", "SHN", "D", 100.0),
                ChannelCatalogEntry("00", "SHE", "D", 100.0)
            )
        )
        val sta2 = StationCatalogEntry(
            network = "IA",
            station = "JAGI",
            description = "Jajag",
            channels = listOf(
                ChannelCatalogEntry("00", "HHZ", "D", 100.0),
                ChannelCatalogEntry("00", "HHN", "D", 100.0),
                ChannelCatalogEntry("00", "HHE", "D", 100.0)
            )
        )
        val sta3 = StationCatalogEntry(
            network = "GE",
            station = "WLF",
            description = "Walferdange",
            channels = listOf(
                ChannelCatalogEntry("00", "BHZ", "D", 20.0)
            )
        )
        val catalog = listOf(sta1, sta2, sta3)
        val draft = mutableListOf<StreamKey>()
        val selectedBySta = mutableMapOf<String, ChannelCatalogEntry>()

        // 1. Pilih stasiun pertama -> mode 1 stasiun 3 komponen aktif
        val notice1 = toggleCatalogStationSelection(
            draftStreams = draft,
            stationEntry = sta1,
            chosenChannel = sta1.channels.first(),
            catalogStations = catalog,
            selectedChannelByStation = selectedBySta,
            strings = IndonesianStrings
        )
        assertNotNull(notice1)
        assertEquals(3, draft.size)
        assertEquals(listOf("SHZ", "SHN", "SHE"), draft.map { it.channel })

        // 2. Pilih stasiun kedua -> mode 3 komponen stasiun pertama dilepas menjadi 1 komponen, lalu stasiun kedua ikut terpilih
        val notice2 = toggleCatalogStationSelection(
            draftStreams = draft,
            stationEntry = sta2,
            chosenChannel = sta2.channels.first(),
            catalogStations = catalog,
            selectedChannelByStation = selectedBySta,
            strings = IndonesianStrings
        )
        assertNull(notice2)
        assertEquals(2, draft.size)
        assertEquals(listOf("IA.UGM", "IA.JAGI"), draft.map { it.stationId })
        assertEquals(listOf("SHZ", "HHZ"), draft.map { it.channel })

        // 3. Pilih stasiun ketiga -> semua 3 stasiun tetap terpilih
        val notice3 = toggleCatalogStationSelection(
            draftStreams = draft,
            stationEntry = sta3,
            chosenChannel = sta3.channels.first(),
            catalogStations = catalog,
            selectedChannelByStation = selectedBySta,
            strings = IndonesianStrings
        )
        assertNull(notice3)
        assertEquals(3, draft.size)
        assertEquals(listOf("IA.UGM", "IA.JAGI", "GE.WLF"), draft.map { it.stationId })

        // 4. Hapus stasiun 3 & 2 -> kembali sisa 1 stasiun (sta1) dan mode 3 komponen aktif kembali
        toggleCatalogStationSelection(draft, sta3, sta3.channels.first(), catalog, selectedBySta, IndonesianStrings)
        val noticeBackToOne = toggleCatalogStationSelection(draft, sta2, sta2.channels.first(), catalog, selectedBySta, IndonesianStrings)
        assertNotNull(noticeBackToOne)
        assertEquals(3, draft.size)
        assertEquals(listOf("IA.UGM", "IA.UGM", "IA.UGM"), draft.map { it.stationId })
        assertEquals(listOf("SHZ", "SHN", "SHE"), draft.map { it.channel })
    }

    @Test
    fun zoomedWaveformSlice_slicesAccuratelyAndCursorLookupMatchesExactZoomedViewport() {
        val points = (0..100).map { i ->
            (1_000_000L + i * 1_000L) to (i * 10f)
        }

        val full = computeZoomedWaveformSlice(points, zoomLevel = 1f, centerFraction = 0.5f)
        assertEquals(1_000_000L, full.visibleStartMs)
        assertEquals(1_100_000L, full.visibleEndMs)
        assertEquals(101, full.points.size)

        // Zoom 4x terpusat pada 50% (t = 1_050_000ms), rentang = 25_000ms -> [1_037_500, 1_062_500]
        val zoomed = computeZoomedWaveformSlice(points, zoomLevel = 4f, centerFraction = 0.5f)
        assertEquals(1_037_500L, zoomed.visibleStartMs)
        assertEquals(1_062_500L, zoomed.visibleEndMs)
        assertTrue(zoomed.points.first().first <= 1_038_000L)
        assertTrue(zoomed.points.last().first >= 1_062_000L)

        // Kursor di tengah (0.5f) pada viewport zoom harus mengarah tepat ke t = 1_050_000L (nilai = 500f)
        val centerPoint = findNearestPointForCursor(zoomed, 0.5f)
        assertNotNull(centerPoint)
        assertEquals(1_050_000L, centerPoint!!.first)
        assertEquals(500f, centerPoint.second, 0.01f)

        // Kursor di kanan (1.0f) pada viewport zoom harus mengarah ke dekat t = 1_062_500ms (bukan akhir penuh 1_100_000ms!)
        val rightEdgePoint = findNearestPointForCursor(zoomed, 1.0f)
        assertNotNull(rightEdgePoint)
        assertTrue(rightEdgePoint!!.first in 1_062_000L..1_063_000L)
    }

    @Test
    fun appBookRepository_containsTriaxialAndMiniSeedSectionsInBothLanguages() {
        val idBook = AppBookRepository.getBook(AppLanguage.INDONESIAN, "1.0")
        val enBook = AppBookRepository.getBook(AppLanguage.ENGLISH, "1.0")

        val idSetup = idBook.chapters.firstOrNull { it.id == "setup" }
        assertNotNull(idSetup)
        assertTrue(idSetup!!.sections.any { it.heading.contains("Triaksial") })
        assertTrue(idSetup.sections.any { it.heading.contains("MiniSEED") })

        val enSetup = enBook.chapters.firstOrNull { it.id == "setup" }
        assertNotNull(enSetup)
        assertTrue(enSetup!!.sections.any { it.heading.contains("Triaxial") })
        assertTrue(enSetup.sections.any { it.heading.contains("MiniSEED") })

        val idDsp = idBook.chapters.firstOrNull { it.id == "dsp" }
        assertNotNull(idDsp)
        assertTrue(idDsp!!.sections.any { it.heading.contains("Triaksial") })

        val enDsp = enBook.chapters.firstOrNull { it.id == "dsp" }
        assertNotNull(enDsp)
        assertTrue(enDsp!!.sections.any { it.heading.contains("Triaxial") })
    }

    @Test
    fun appStrings_allTriaxialAndExportStringsArePopulated() {
        listOf(IndonesianStrings, EnglishStrings).forEach { strings ->
            assertFalse(strings.exportingMiniSeedLabel.isBlank())
            assertFalse(strings.cardExportMiniSeedTitle.isBlank())
            assertFalse(strings.cardExportMiniSeedDesc.isBlank())
            assertFalse(strings.btnExportMiniSeed.isBlank())
            assertFalse(strings.labelCustomDuration.isBlank())
            assertFalse(strings.combinedTriaxialExportNotice.isBlank())
            assertFalse(strings.componentSwitcherLabel.isBlank())
            assertFalse(strings.zoomLevelLabel.isBlank())
            assertFalse(strings.zoomInLabel.isBlank())
            assertFalse(strings.zoomOutLabel.isBlank())
            assertFalse(strings.zoomResetLabel.isBlank())
            assertFalse(strings.serverSelectorLabel.isBlank())
            assertFalse(strings.selectServerPlaceholder.isBlank())
            assertFalse(strings.manualHostOptionLabel.isBlank())
            assertFalse(strings.manualHostOptionDesc.isBlank())
            assertFalse(strings.editHostManualBtn.isBlank())
            assertFalse(strings.serverSelectorDropdownDesc.isBlank())
        }
    }

    @Test
    fun publicSeedLinkCatalog_excludesRaspberryAndIncludesPrimaryPublicServers() {
        val servers = PublicSeedLinkCatalog.servers
        assertTrue(servers.isNotEmpty())

        val hosts = servers.map { it.host.lowercase() }
        assertTrue(hosts.contains("geofon.gfz-potsdam.de"))
        assertTrue(hosts.contains("rtserve.earthscope.org"))
        assertTrue(hosts.contains("eida.orfeus-eu.org"))
        assertTrue(hosts.contains("cwbpub.cr.usgs.gov"))

        servers.forEach { server ->
            assertFalse(server.host.contains("raspberry", ignoreCase = true))
            assertFalse(server.name.contains("raspberry", ignoreCase = true))
            assertFalse(server.id.contains("raspberry", ignoreCase = true))
            assertTrue(server.defaultPort in 1..65535)
        }
    }

    @Test
    fun publicSeedLinkCatalog_resolvesModeAndFillsPortAutomatically() {
        assertFalse(PublicSeedLinkCatalog.resolveInitialManualMode(""))
        assertFalse(PublicSeedLinkCatalog.resolveInitialManualMode("  GEOFON.GFZ-POTSDAM.DE "))
        assertTrue(PublicSeedLinkCatalog.resolveInitialManualMode("192.168.1.50"))
        assertTrue(PublicSeedLinkCatalog.resolveInitialManualMode("custom.seedlink.org"))

        val earthScope = PublicSeedLinkCatalog.findMatchingServer("rtserve.earthscope.org")
        assertNotNull(earthScope)

        val presetState = PublicSeedLinkCatalog.selectPreset(earthScope!!)
        assertEquals("rtserve.earthscope.org", presetState.host)
        assertEquals("18000", presetState.portText)
        assertFalse(presetState.isManualMode)

        val manualState = PublicSeedLinkCatalog.selectManualMode("10.0.0.15", "18500")
        assertEquals("10.0.0.15", manualState.host)
        assertEquals("18500", manualState.portText)
        assertTrue(manualState.isManualMode)
    }
}
