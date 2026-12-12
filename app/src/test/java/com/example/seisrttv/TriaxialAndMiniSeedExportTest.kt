package com.example.seisrttv

import com.example.seisrttv.data.docs.AppBookRepository
import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.data.model.ChannelCatalogEntry
import com.example.seisrttv.data.model.StationCatalogEntry
import com.example.seisrttv.data.xml.Sc3mlInventoryParser
import com.example.seisrttv.ui.i18n.IndonesianStrings
import com.example.seisrttv.ui.i18n.EnglishStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
        }
    }
}
