package com.example.seisrttv

import com.example.seisrttv.data.docs.AppBookRepository
import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBookAndPdfTest {

    @Test
    fun appBookRepositoryContainsCompleteBilingualChapters() {
        val idBook = AppBookRepository.getBook(AppLanguage.INDONESIAN, "1.0")
        val enBook = AppBookRepository.getBook(AppLanguage.ENGLISH, "1.0")

        assertEquals(5, idBook.chapters.size)
        assertEquals(5, enBook.chapters.size)
        assertTrue(idBook.versionLabel.contains("1.0"))
        assertTrue(enBook.versionLabel.contains("1.0"))
        assertTrue(idBook.authorLine.contains("Yanuar Harry"))
        assertTrue(enBook.authorLine.contains("Yanuar Harry"))
        assertTrue(idBook.chapters.all { it.sections.isNotEmpty() })
        assertTrue(enBook.chapters.all { it.sections.isNotEmpty() })
        assertTrue(idBook.chapters.all { ch -> ch.sections.all { it.paragraphs.isNotEmpty() } })
        assertTrue(enBook.chapters.all { ch -> ch.sections.all { it.paragraphs.isNotEmpty() } })
        assertTrue(idBook.chapters.last().title.contains("Desktop", ignoreCase = true))
        assertTrue(enBook.chapters.last().title.contains("Desktop", ignoreCase = true))
    }

    @Test
    fun bilingualAboutAndLayoutStringsArePopulated() {
        val id = stringsFor(AppLanguage.INDONESIAN)
        val en = stringsFor(AppLanguage.ENGLISH)

        assertTrue(id.downloadPdfBtn.contains("PDF"))
        assertTrue(en.downloadPdfBtn.contains("PDF"))
        assertTrue(id.pdfDefaultFileName.endsWith(".pdf"))
        assertTrue(en.pdfDefaultFileName.endsWith(".pdf"))
        assertEquals("1-Kolom", id.layoutListLabel)
        assertEquals("1-Column", en.layoutListLabel)
        assertEquals("Grid 2x", id.layoutGridLabel)
        assertEquals("2x Grid", en.layoutGridLabel)
        assertTrue(id.desktopShortcutsHint.contains("F1"))
        assertTrue(en.desktopShortcutsHint.contains("F1"))
    }
}
