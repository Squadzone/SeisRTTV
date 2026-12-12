package com.example.seisrttv.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.seisrttv.data.docs.AppBookRepository
import com.example.seisrttv.data.docs.BookChapter
import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.ui.PdfExportUiState
import com.example.seisrttv.ui.i18n.LocalAppStrings
import com.example.ui.theme.observatoryPalette
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutBookDialog(
    language: AppLanguage,
    isWideWindow: Boolean,
    pdfExportState: PdfExportUiState,
    onExportPdf: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            onExportPdf(uri)
        }
    }

    if (isWideWindow) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.surface,
                contentColor = palette.textPrimary,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 980.dp)
                    .fillMaxHeight(0.88f)
                    .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                    .testTag("about_book_dialog")
            ) {
                AboutBookContent(
                    language = language,
                    pdfExportState = pdfExportState,
                    onLaunchPdfSave = { createPdfLauncher.launch(strings.pdfDefaultFileName) },
                    onDismiss = onDismiss,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp)
                )
            }
        }
    } else {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = palette.surface,
            contentColor = palette.textPrimary
        ) {
            AboutBookContent(
                language = language,
                pdfExportState = pdfExportState,
                onLaunchPdfSave = { createPdfLauncher.launch(strings.pdfDefaultFileName) },
                onDismiss = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 360.dp, max = 660.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 14.dp)
                    .testTag("about_book_sheet")
            )
        }
    }
}

@Composable
private fun AboutBookContent(
    language: AppLanguage,
    pdfExportState: PdfExportUiState,
    onLaunchPdfSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    val book = remember(language) {
        AppBookRepository.getBook(language, BuildConfig.VERSION_NAME)
    }
    var selectedChapterId by rememberSaveable { mutableStateOf(book.chapters.first().id) }
    val activeChapter = remember(book, selectedChapterId) {
        book.chapters.firstOrNull { it.id == selectedChapterId } ?: book.chapters.first()
    }

    Column(modifier = modifier) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_art_1796488157710),
                    contentDescription = strings.appLogoDesc,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(1.dp, palette.cyan.copy(alpha = 0.7f), CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = strings.aboutTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format(Locale.US, strings.aboutVersionPattern, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("close_about_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = strings.closeSheetDesc,
                    tint = palette.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // App Info + PDF Export CTA Card
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                .padding(12.dp)
        ) {
            val wideCard = maxWidth >= 560.dp
            if (wideCard) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${strings.splashCreatedBy} • ${strings.splashCopyright}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.emerald,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.aboutTechSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    DownloadPdfButton(
                        isExporting = pdfExportState.isExporting,
                        onClick = onLaunchPdfSave
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${strings.splashCreatedBy} • ${strings.splashCopyright}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.emerald,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.aboutTechSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    DownloadPdfButton(
                        isExporting = pdfExportState.isExporting,
                        onClick = onLaunchPdfSave,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // PDF Export feedback banner
        val feedbackMsg = pdfExportState.error ?: pdfExportState.statusMessage
        if (feedbackMsg != null) {
            val isErr = pdfExportState.error != null
            val bannerColor = if (isErr) palette.coral else palette.emerald
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bannerColor.copy(alpha = 0.14f))
                    .border(1.dp, bannerColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("pdf_export_feedback")
            ) {
                Icon(
                    imageVector = if (isErr) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = bannerColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = feedbackMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = palette.border)
        Spacer(modifier = Modifier.height(10.dp))

        // In-App Book Reader (List-Detail on Wide/Desktop, Chip Selector + Scroll on Compact)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val useSplitReader = maxWidth >= 640.dp
            if (useSplitReader) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Chapter List Sidebar
                    LazyColumn(
                        modifier = Modifier
                            .width(240.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceCard)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MenuBook,
                                    contentDescription = null,
                                    tint = palette.cyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.bookChaptersLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.cyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        items(book.chapters, key = { it.id }) { chapter ->
                            ChapterSidebarItem(
                                chapter = chapter,
                                selected = chapter.id == activeChapter.id,
                                onClick = { selectedChapterId = chapter.id }
                            )
                        }
                    }

                    // Chapter Reader Pane
                    ChapterReaderPane(
                        chapter = activeChapter,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceCard)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .padding(16.dp)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(book.chapters, key = { it.id }) { chapter ->
                            val selected = chapter.id == activeChapter.id
                            FilterChip(
                                selected = selected,
                                onClick = { selectedChapterId = chapter.id },
                                label = {
                                    Text(
                                        text = String.format(Locale.US, strings.bookChapterPattern, chapter.number),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.cyan.copy(alpha = 0.2f),
                                    selectedLabelColor = palette.cyan
                                )
                            )
                        }
                    }

                    ChapterReaderPane(
                        chapter = activeChapter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surfaceCard)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DownloadPdfButton(
    isExporting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    Button(
        onClick = onClick,
        enabled = !isExporting,
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.cyan,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("download_pdf_book_button")
    ) {
        if (isExporting) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (isExporting) strings.exportingPdfLabel else strings.downloadPdfBtn,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChapterSidebarItem(
    chapter: BookChapter,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = MaterialTheme.observatoryPalette
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val bg = when {
        selected -> palette.cyan.copy(alpha = 0.16f)
        isHovered -> palette.surfaceElevated
        else -> palette.surface
    }
    val borderCol = when {
        selected -> palette.cyan
        isHovered -> palette.cyan.copy(alpha = 0.45f)
        else -> palette.border
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
            .hoverable(interactionSource = interactionSource)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("about_chapter_${chapter.id}")
    ) {
        Text(
            text = "${chapter.number}. ${chapter.title}",
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.cyan else palette.textPrimary,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ChapterReaderPane(
    chapter: BookChapter,
    modifier: Modifier = Modifier
) {
    val palette = MaterialTheme.observatoryPalette
    val strings = LocalAppStrings.current
    val scrollState = rememberScrollState(0)

    Column(
        modifier = modifier.verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "${String.format(Locale.US, strings.bookChapterPattern, chapter.number)} • ${chapter.title}",
                style = MaterialTheme.typography.titleMedium,
                color = palette.cyan,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = chapter.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        HorizontalDivider(color = palette.border)

        chapter.sections.forEach { section ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = section.heading,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                section.paragraphs.forEach { paragraph ->
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        lineHeight = 20.sp
                    )
                }
                if (section.bullets.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
                    ) {
                        section.bullets.forEach { bullet ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "•",
                                    color = palette.emerald,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
