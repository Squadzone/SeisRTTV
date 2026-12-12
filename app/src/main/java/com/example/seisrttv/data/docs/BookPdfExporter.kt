package com.example.seisrttv.data.docs

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.seisrttv.data.model.AppLanguage
import java.io.OutputStream

object BookPdfExporter {

    private const val PAGE_WIDTH = 595   // A4 width in pt (72 dpi)
    private const val PAGE_HEIGHT = 842  // A4 height in pt
    private const val MARGIN_H = 44f
    private const val MARGIN_TOP = 54f
    private const val MARGIN_BOTTOM = 48f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN_H * 2).toInt()

    fun exportToUri(
        context: Context,
        uri: Uri,
        language: AppLanguage,
        versionName: String
    ): Result<Int> {
        return runCatching {
            val book = AppBookRepository.getBook(language, versionName)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                writeBookPdf(book, language, out)
            } ?: error("Cannot open destination output stream")
        }
    }

    fun writeBookPdf(
        book: AppBook,
        language: AppLanguage,
        outputStream: OutputStream
    ): Int {
        val document = PdfDocument()
        try {
            var pageNumber = 1

            // Paints
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(14, 116, 144) // Deep seismic cyan
                style = Paint.Style.FILL
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(203, 213, 225)
                strokeWidth = 1f
            }
            val coverCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 24f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(51, 65, 85)
                textSize = 12.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val chapterTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(14, 116, 144)
                textSize = 16f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val sectionHeadingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            // Cover & Table of Contents page
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas

            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 14f, accentPaint)
            var y = 66f
            y += drawWrappedText(canvas, book.title, titlePaint, MARGIN_H, y, CONTENT_WIDTH) + 10f
            y += drawWrappedText(canvas, book.subtitle, subtitlePaint, MARGIN_H, y, CONTENT_WIDTH) + 18f

            canvas.drawRoundRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 66f, 8f, 8f, coverCardPaint)
            canvas.drawText(book.versionLabel, MARGIN_H + 14f, y + 22f, sectionHeadingPaint)
            canvas.drawText(book.authorLine, MARGIN_H + 14f, y + 40f, bodyPaint)
            canvas.drawText(book.copyrightLine, MARGIN_H + 14f, y + 56f, metaPaint)
            y += 90f

            val tocLabel = if (language == AppLanguage.INDONESIAN) "Daftar Isi" else "Table of Contents"
            canvas.drawText(tocLabel, MARGIN_H, y, chapterTitlePaint)
            y += 10f
            canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, dividerPaint)
            y += 18f

            for (chapter in book.chapters) {
                val chapterLine = "${chapter.number}. ${chapter.title}"
                y += drawWrappedText(canvas, chapterLine, sectionHeadingPaint, MARGIN_H, y, CONTENT_WIDTH) + 3f
                y += drawWrappedText(canvas, chapter.subtitle, metaPaint, MARGIN_H + 14f, y, CONTENT_WIDTH - 14) + 10f
            }

            drawFooter(canvas, pageNumber, language, metaPaint, dividerPaint)
            document.finishPage(page)

            // Chapters
            fun startContentPage(): Pair<PdfDocument.Page, Float> {
                pageNumber++
                val nextPage = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                val c = nextPage.canvas
                c.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 6f, accentPaint)
                c.drawText("SeisRTTV • ${book.versionLabel}", MARGIN_H, 28f, metaPaint)
                c.drawLine(MARGIN_H, 36f, PAGE_WIDTH - MARGIN_H, 36f, dividerPaint)
                return nextPage to MARGIN_TOP
            }

            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 6f, accentPaint)
            canvas.drawText("SeisRTTV • ${book.versionLabel}", MARGIN_H, 28f, metaPaint)
            canvas.drawLine(MARGIN_H, 36f, PAGE_WIDTH - MARGIN_H, 36f, dividerPaint)
            y = MARGIN_TOP

            val maxY = PAGE_HEIGHT - MARGIN_BOTTOM

            for ((chIndex, chapter) in book.chapters.withIndex()) {
                val chapterHeading = if (language == AppLanguage.INDONESIAN) {
                    "Bab ${chapter.number}: ${chapter.title}"
                } else {
                    "Chapter ${chapter.number}: ${chapter.title}"
                }
                val chTitleHeight = measureTextHeight(chapterHeading, chapterTitlePaint, CONTENT_WIDTH)
                val chSubHeight = measureTextHeight(chapter.subtitle, metaPaint, CONTENT_WIDTH)
                if (y + chTitleHeight + chSubHeight + 48f > maxY && chIndex > 0) {
                    drawFooter(canvas, pageNumber, language, metaPaint, dividerPaint)
                    document.finishPage(page)
                    val (newPage, resetY) = startContentPage()
                    page = newPage
                    canvas = page.canvas
                    y = resetY
                } else if (chIndex > 0) {
                    y += 10f
                }

                y += drawWrappedText(canvas, chapterHeading, chapterTitlePaint, MARGIN_H, y, CONTENT_WIDTH) + 4f
                y += drawWrappedText(canvas, chapter.subtitle, metaPaint, MARGIN_H, y, CONTENT_WIDTH) + 8f
                canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, dividerPaint)
                y += 14f

                for (section in chapter.sections) {
                    val headingHeight = measureTextHeight(section.heading, sectionHeadingPaint, CONTENT_WIDTH)
                    if (y + headingHeight + 30f > maxY) {
                        drawFooter(canvas, pageNumber, language, metaPaint, dividerPaint)
                        document.finishPage(page)
                        val (newPage, resetY) = startContentPage()
                        page = newPage
                        canvas = page.canvas
                        y = resetY
                    }

                    y += drawWrappedText(canvas, section.heading, sectionHeadingPaint, MARGIN_H, y, CONTENT_WIDTH) + 6f

                    for (paragraph in section.paragraphs) {
                        val h = measureTextHeight(paragraph, bodyPaint, CONTENT_WIDTH)
                        if (y + h > maxY) {
                            drawFooter(canvas, pageNumber, language, metaPaint, dividerPaint)
                            document.finishPage(page)
                            val (newPage, resetY) = startContentPage()
                            page = newPage
                            canvas = page.canvas
                            y = resetY
                        }
                        y += drawWrappedText(canvas, paragraph, bodyPaint, MARGIN_H, y, CONTENT_WIDTH) + 8f
                    }

                    for (bullet in section.bullets) {
                        val bulletText = "•  $bullet"
                        val h = measureTextHeight(bulletText, bodyPaint, CONTENT_WIDTH - 12)
                        if (y + h > maxY) {
                            drawFooter(canvas, pageNumber, language, metaPaint, dividerPaint)
                            document.finishPage(page)
                            val (newPage, resetY) = startContentPage()
                            page = newPage
                            canvas = page.canvas
                            y = resetY
                        }
                        y += drawWrappedText(canvas, bulletText, bodyPaint, MARGIN_H + 10f, y, CONTENT_WIDTH - 12) + 5f
                    }
                    y += 8f
                }
            }

            drawFooter(canvas, pageNumber, language, metaPaint, dividerPaint)
            document.finishPage(page)

            document.writeTo(outputStream)
            outputStream.flush()
            return pageNumber
        } finally {
            document.close()
        }
    }

    private fun measureTextHeight(text: String, paint: TextPaint, width: Int): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.15f)
            .setIncludePad(false)
            .build()
        return layout.height.toFloat()
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.15f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun drawFooter(
        canvas: android.graphics.Canvas,
        pageNumber: Int,
        language: AppLanguage,
        metaPaint: TextPaint,
        dividerPaint: Paint
    ) {
        val footerY = PAGE_HEIGHT - 24f
        canvas.drawLine(MARGIN_H, footerY - 12f, PAGE_WIDTH - MARGIN_H, footerY - 12f, dividerPaint)
        canvas.drawText("SeisRTTV • Yanuar Harry © 2026", MARGIN_H, footerY, metaPaint)
        val pageLabel = if (language == AppLanguage.INDONESIAN) "Halaman $pageNumber" else "Page $pageNumber"
        val textWidth = metaPaint.measureText(pageLabel)
        canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN_H - textWidth, footerY, metaPaint)
    }
}
