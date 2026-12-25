package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.collections.WebClipHighlightCodec
import com.example.data.collections.WebClipHighlightSpan
import com.example.data.local.NoteFolderEntity
import com.example.data.local.WritingEntryEntity
import com.example.ui.collections.OceanBlueBackground
import com.example.ui.collections.OceanBlueColors
import com.example.ui.collections.rememberOceanPalette
import com.example.ui.components.*
import com.example.ui.theme.*
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WebClipArchiveScreen(
    webClipNotes: List<WritingEntryEntity>,
    webClipFolders: List<NoteFolderEntity>,
    onOpenClipDetail: (Long) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onToggleFavorite: (WritingEntryEntity) -> Unit,
    onDeleteClip: (WritingEntryEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = rememberOceanPalette()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFolderFilter by rememberSaveable { mutableStateOf<Long?>(null) } // null = Semua, -1L = Tanpa Folder
    var filterFavoritesOnly by rememberSaveable { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var pendingDeleteFolder by remember { mutableStateOf<NoteFolderEntity?>(null) }
    var pendingDeleteClip by remember { mutableStateOf<WritingEntryEntity?>(null) }

    val filteredClips = remember(webClipNotes, searchQuery, selectedFolderFilter, filterFavoritesOnly) {
        val q = searchQuery.trim().lowercase()
        webClipNotes.filter { clip ->
            val folderOk = when (selectedFolderFilter) {
                null -> true
                -1L -> clip.folderId == null
                else -> clip.folderId == selectedFolderFilter
            }
            val favOk = !filterFavoritesOnly || clip.isFavorite
            val searchOk = q.isBlank() ||
                clip.title.lowercase().contains(q) ||
                clip.body.lowercase().contains(q) ||
                clip.subtitle.lowercase().contains(q) ||
                clip.tags.lowercase().contains(q)
            folderOk && favOk && searchOk
        }
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            title = { Text("Folder Penjelajahan Web Baru") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Nama Folder (mis. Fisika, Sejarah, Sastra)") },
                    singleLine = true,
                    colors = universeTextFieldColors()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onCreateFolder(newFolderName.trim())
                            newFolderName = ""
                            showCreateFolderDialog = false
                        }
                    },
                    enabled = newFolderName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.activePillBg,
                        contentColor = palette.activePillText
                    )
                ) { Text("Buat Folder") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text("Batal", color = palette.textSecondary)
                }
            }
        )
    }

    if (pendingDeleteFolder != null) {
        val f = pendingDeleteFolder!!
        ConfirmDeleteDialog(
            title = "Hapus Folder Penjelajahan?",
            message = "Folder “${f.name}” akan dihapus. Catatan di dalamnya tetap tersimpan sebagai Tanpa Folder.",
            onConfirm = {
                if (selectedFolderFilter == f.id) selectedFolderFilter = null
                onDeleteFolder(f.id)
                pendingDeleteFolder = null
            },
            onDismiss = { pendingDeleteFolder = null }
        )
    }

    if (pendingDeleteClip != null) {
        val target = pendingDeleteClip!!
        ConfirmDeleteDialog(
            title = "Hapus Catatan Penjelajahan?",
            message = "Catatan “${target.title}” akan dihapus permanen dari Arsip Penjelajahan Web.",
            onConfirm = {
                onDeleteClip(target)
                pendingDeleteClip = null
            },
            onDismiss = { pendingDeleteClip = null }
        )
    }

    OceanBlueBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("top_bar_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = palette.textPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "TERPISAH DARI CATATAN ASLI",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Catatan Penjelajahan Web",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { filterFavoritesOnly = !filterFavoritesOnly }) {
                        Icon(
                            imageVector = if (filterFavoritesOnly) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Filter favorit",
                            tint = if (filterFavoritesOnly) palette.starColor else palette.textSecondary
                        )
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { onOpenBrowser("") },
                    containerColor = palette.activePillBg,
                    contentColor = palette.activePillText,
                    icon = { Icon(Icons.Outlined.TravelExplore, contentDescription = null) },
                    text = { Text("Buka Browser", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("web_clip_archive_open_browser_fab")
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag("web_clip_archive_screen")
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari judul, kutipan web, atau tautan...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.textSecondary) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Bersihkan", tint = palette.textSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("web_clip_archive_search"),
                    colors = universeTextFieldColors()
                )

                // Dedicated Web Folders Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UniverseTagChip(
                        label = "Semua (${webClipNotes.size})",
                        selected = selectedFolderFilter == null,
                        onClick = { selectedFolderFilter = null }
                    )
                    UniverseTagChip(
                        label = "Tanpa Folder (${webClipNotes.count { it.folderId == null }})",
                        selected = selectedFolderFilter == -1L,
                        onClick = { selectedFolderFilter = -1L }
                    )
                    webClipFolders.forEach { folder ->
                        val count = webClipNotes.count { it.folderId == folder.id }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selectedFolderFilter == folder.id) palette.activePillBg else palette.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selectedFolderFilter == folder.id) palette.accent else palette.border
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { selectedFolderFilter = folder.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${folder.name} ($count)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selectedFolderFilter == folder.id) palette.activePillText else palette.textPrimary
                                )
                                IconButton(
                                    onClick = { pendingDeleteFolder = folder }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Hapus folder ${folder.name}",
                                        tint = if (selectedFolderFilter == folder.id) palette.activePillText else palette.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        onClick = { showCreateFolderDialog = true },
                        shape = RoundedCornerShape(50),
                        color = palette.surfaceElevated,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("web_clip_create_folder_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            Text("Folder Baru", style = MaterialTheme.typography.labelLarge, color = palette.accent)
                        }
                    }
                }

                if (filteredClips.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyUniverseState(
                            icon = Icons.Outlined.TravelExplore,
                            title = if (webClipNotes.isEmpty()) "Belum ada catatan penjelajahan web" else "Tidak ada catatan di filter ini",
                            description = "Blok teks di Browser Pengetahuan lalu ketuk tombol “Masukkan Catatan” untuk menyimpannya di sini lengkap dengan sampul foto dan stabilo.",
                            actionText = "Buka Browser Pengetahuan",
                            onAction = { onOpenBrowser("") }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredClips, key = { it.id }) { clip ->
                            val folderName = webClipFolders.firstOrNull { it.id == clip.folderId }?.name ?: "Tanpa Folder"
                            val spans = remember(clip.collagesJson) { WebClipHighlightCodec.decodeHighlights(clip.collagesJson) }
                            val firstUrl = remember(clip.body, clip.tags) {
                                WebClipHighlightCodec.extractUrls(clip.body, clip.tags).firstOrNull()
                            }
                            val hostDomain = remember(firstUrl) {
                                firstUrl?.let { runCatching { URI(it).host?.removePrefix("www.") }.getOrNull() }.orEmpty()
                            }

                            Surface(
                                onClick = { onOpenClipDetail(clip.id) },
                                shape = RoundedCornerShape(20.dp),
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("web_clip_card_${clip.id}")
                            ) {
                                Column {
                                    if (clip.coverImagePath.isNotBlank() && File(clip.coverImagePath).exists()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(132.dp)
                                        ) {
                                            LocalFileImage(
                                                path = clip.coverImagePath,
                                                contentDescription = clip.title,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, Color(0xCC09192D))
                                                        )
                                                    )
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(50),
                                                    color = palette.accent.copy(alpha = 0.16f)
                                                ) {
                                                    Text(
                                                        text = folderName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.accent,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                                if (spans.isNotEmpty()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = if (palette.isDark) Color(0xFFFFF176).copy(alpha = 0.22f) else palette.starColor.copy(alpha = 0.16f)
                                                    ) {
                                                        Text(
                                                            text = "${spans.size} stabilo",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (palette.isDark) Color(0xFFFFF176) else palette.starColor,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(onClick = { onToggleFavorite(clip) }) {
                                                    Icon(
                                                        imageVector = if (clip.isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                                        contentDescription = "Favorit",
                                                        tint = if (clip.isFavorite) palette.starColor else palette.textMuted
                                                    )
                                                }
                                                IconButton(onClick = { pendingDeleteClip = clip }) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.DeleteOutline,
                                                        contentDescription = "Hapus catatan",
                                                        tint = InkError
                                                    )
                                                }
                                            }
                                        }

                                        Text(
                                            text = clip.title,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontFamily = PlayfairDisplayFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = palette.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Text(
                                            text = cleanWebClipDisplayBody(RichTextCodec.toPlainText(clip.body), clip.subtitle),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textSecondary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = hostDomain.ifBlank { "Arsip Web" },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatShortDate(clip.updatedAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ClipTextBlock(
    val startOffset: Int,
    val endOffset: Int,
    val text: String
)

private val standaloneUrlRegex = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)

private fun isLegacyWebAttributionLine(
    trimmed: String,
    subtitle: String,
    isHeaderPosition: Boolean
): Boolean {
    if (trimmed.isBlank()) return false
    if (trimmed == "—" || trimmed == "--" || trimmed == "---") return true
    if (standaloneUrlRegex.matches(trimmed)) {
        return isHeaderPosition || trimmed.contains("wikipedia.", ignoreCase = true)
    }
    if (!isHeaderPosition) return false
    val lower = trimmed.lowercase()
    if (lower == "wikipedia" ||
        lower == "wikipedia bahasa indonesia" ||
        lower.endsWith(" - wikipedia") ||
        lower.endsWith(" — wikipedia") ||
        lower == "sumber penjelajahan web"
    ) {
        return true
    }
    val cleanSub = subtitle.trim().lowercase()
    if (cleanSub.isNotEmpty() && lower == cleanSub && trimmed.length <= 90) {
        return true
    }
    return false
}

/**
 * Formats legacy auto-prepended Wikipedia/source attribution lines, wiki citations,
 * and broken line breaks so browser notes read smoothly like an editorial journal entry.
 */
internal fun cleanWebClipDisplayBody(raw: String, subtitle: String = ""): String {
    return com.example.data.collections.WebClipTextFormatter.formatForReading(raw, subtitle)
}

private fun splitIntoIndexedBlocks(fullText: String, subtitle: String = ""): List<ClipTextBlock> {
    if (fullText.isEmpty()) return emptyList()
    val result = mutableListOf<ClipTextBlock>()
    var idx = 0
    var expectHeaderLine = true
    while (idx < fullText.length) {
        val newlineIdx = fullText.indexOf('\n', idx)
        val rawEnd = if (newlineIdx == -1) fullText.length else newlineIdx
        val lineText = fullText.substring(idx, rawEnd)
        val trimmed = lineText.trim()
        if (trimmed.isNotEmpty()) {
            if (trimmed == "—" || trimmed == "--" || trimmed == "---") {
                expectHeaderLine = true
            } else if (
                com.example.data.collections.WebClipTextFormatter.isLegacyAttributionLine(
                    trimmed = trimmed,
                    subtitle = subtitle,
                    isHeaderPosition = expectHeaderLine
                )
            ) {
                if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                    expectHeaderLine = false
                }
            } else {
                expectHeaderLine = false
                result.add(ClipTextBlock(startOffset = idx, endOffset = rawEnd, text = lineText))
            }
        }
        idx = if (newlineIdx == -1) fullText.length else newlineIdx + 1
    }
    return result
}

private fun extractHostDomainSafe(url: String): String {
    return runCatching {
        URI(url.trim()).host?.removePrefix("www.").orEmpty()
    }.getOrDefault("")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WebClipDetailScreen(
    clip: WritingEntryEntity?,
    webClipFolders: List<NoteFolderEntity>,
    onUpdateWebClip: (
        note: WritingEntryEntity,
        title: String,
        body: String,
        folderId: Long?,
        coverUri: Uri?,
        removeCover: Boolean,
        highlightsJson: String?
    ) -> Unit,
    onCreateFolder: (String) -> Unit,
    onToggleFavorite: (WritingEntryEntity) -> Unit,
    onDeleteClip: (WritingEntryEntity) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val appearance = LocalUniverseAppearance.current
    val prefs = remember { context.getSharedPreferences("persuari_reader_ui", android.content.Context.MODE_PRIVATE) }

    var themeId by remember { mutableStateOf(prefs.getString("clean_theme_id", "dark") ?: "dark") }
    var fontSizeSp by remember { mutableFloatStateOf(prefs.getFloat("clean_font_size", 18f)) }
    val readerPalette = remember(themeId) {
        cleanReaderPalettes.firstOrNull { it.id == themeId } ?: cleanReaderPalettes.first()
    }
    val effectiveFontSp = fontSizeSp * appearance.typographyScale.scaleFactor

    if (clip == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(readerPalette.bg)
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Outlined.Article, contentDescription = null, tint = readerPalette.muted, modifier = Modifier.size(44.dp))
                Text("Catatan penjelajahan tidak ditemukan", style = MaterialTheme.typography.titleMedium, color = readerPalette.ink)
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = readerPalette.accent, contentColor = Color.White)
                ) { Text("Kembali") }
            }
        }
        return
    }

    var editableTitle by remember(clip.id, clip.title) { mutableStateOf(clip.title) }
    var editableBody by remember(clip.id, clip.body) { mutableStateOf(clip.body) }
    var selectedFolderId by remember(clip.id, clip.folderId) { mutableStateOf(clip.folderId) }
    var highlightSpans by remember(clip.id, clip.collagesJson) {
        mutableStateOf(WebClipHighlightCodec.decodeHighlights(clip.collagesJson))
    }

    var showEditSheet by rememberSaveable { mutableStateOf(false) }
    var stabiloActive by rememberSaveable { mutableStateOf(false) }
    var selectedColorHex by rememberSaveable { mutableStateOf<String?>(WebClipHighlightCodec.paletteOptions.first().hex) }
    var wordPickerBlock by remember { mutableStateOf<ClipTextBlock?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val blocks = remember(editableBody, clip.subtitle) { splitIntoIndexedBlocks(editableBody, clip.subtitle) }
    val cleanPlainBody = remember(editableBody, clip.subtitle) {
        cleanWebClipDisplayBody(RichTextCodec.toPlainText(editableBody), clip.subtitle)
    }
    val wordCount = remember(cleanPlainBody) {
        if (cleanPlainBody.isBlank()) 0 else cleanPlainBody.split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val readMins = (wordCount / 180).coerceAtLeast(1)
    val sourceUrls = remember(editableBody, clip.tags) { WebClipHighlightCodec.extractUrls(editableBody, clip.tags) }
    val formattedDate = remember(clip.updatedAt) {
        SimpleDateFormat("d MMMM yyyy • HH:mm", Locale.forLanguageTag("id-ID")).format(Date(clip.updatedAt))
    }

    // Real TextToSpeech engine powering the "Dengar" pill (mirrors EditorialReaderScreen)
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var instance: TextToSpeech? = null
        runCatching {
            instance = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = instance
                    val idLocale = Locale.forLanguageTag("id-ID")
                    val res = engine?.setLanguage(idLocale)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine?.setLanguage(Locale.getDefault())
                    }
                    engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) { mainHandler.post { isSpeaking = true } }
                        override fun onDone(utteranceId: String?) { mainHandler.post { isSpeaking = false } }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) { mainHandler.post { isSpeaking = false } }
                    })
                    mainHandler.post { ttsReady = true }
                }
            }
            ttsEngine = instance
        }
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching {
                instance?.stop()
                instance?.shutdown()
            }
        }
    }

    val toggleSpeak: () -> Unit = {
        val engine = ttsEngine
        if (isSpeaking) {
            runCatching { engine?.stop() }
            isSpeaking = false
        } else if (ttsReady && engine != null) {
            val speechText = buildString {
                if (editableTitle.isNotBlank()) append(editableTitle).append(". ")
                append(cleanPlainBody.take(3600))
            }.trim()
            if (speechText.isNotBlank()) {
                isSpeaking = true
                runCatching {
                    engine.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, "persuari_webclip_tts")
                }.onFailure { isSpeaking = false }
            }
        }
    }

    val shareText: () -> Unit = {
        val payload = buildString {
            if (editableTitle.isNotBlank()) appendLine(editableTitle)
            if (cleanPlainBody.isNotBlank()) {
                appendLine()
                append(cleanPlainBody)
            }
        }.trim()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, payload)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Bagikan catatan web"))
        }
    }

    val coverPicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            onUpdateWebClip(
                clip,
                editableTitle,
                editableBody,
                selectedFolderId,
                uri,
                false,
                WebClipHighlightCodec.encodeHighlights(highlightSpans)
            )
        },
        onError = { msg ->
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    )

    val persistCurrentState: (List<WebClipHighlightSpan>, Long?) -> Unit = { spans, folder ->
        onUpdateWebClip(
            clip,
            editableTitle,
            editableBody,
            folder,
            null,
            false,
            WebClipHighlightCodec.encodeHighlights(spans)
        )
    }

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = "Hapus Catatan Penjelajahan?",
            message = "Catatan “${clip.title}” akan dihapus permanen.",
            onConfirm = {
                showDeleteConfirm = false
                onDeleteClip(clip)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showEditSheet) {
        var draftTitle by remember(clip.id, editableTitle) { mutableStateOf(editableTitle) }
        var draftBody by remember(clip.id, editableBody) { mutableStateOf(editableBody) }
        ModalBottomSheet(
            onDismissRequest = { showEditSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = readerPalette.surface,
            contentColor = readerPalette.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .testTag("web_clip_edit_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Sunting Catatan Web",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = readerPalette.ink
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { coverPicker.launchGallery() },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (clip.coverImagePath.isNotBlank()) "Ganti Sampul" else "Tambah Sampul")
                    }
                    if (clip.coverImagePath.isNotBlank() && File(clip.coverImagePath).exists()) {
                        OutlinedButton(
                            onClick = {
                                onUpdateWebClip(
                                    clip,
                                    draftTitle,
                                    draftBody,
                                    selectedFolderId,
                                    null,
                                    true,
                                    WebClipHighlightCodec.encodeHighlights(highlightSpans)
                                )
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Hapus Sampul", color = Color(0xFFFF8A8A))
                        }
                    }
                }

                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    label = { Text("Judul Catatan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = draftBody,
                    onValueChange = { draftBody = it },
                    label = { Text("Isi Catatan") },
                    minLines = 6,
                    maxLines = 14,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = { showEditSheet = false },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Batal", color = readerPalette.muted)
                    }
                    Button(
                        onClick = {
                            editableTitle = draftTitle
                            editableBody = draftBody
                            onUpdateWebClip(
                                clip,
                                draftTitle,
                                draftBody,
                                selectedFolderId,
                                null,
                                false,
                                WebClipHighlightCodec.encodeHighlights(highlightSpans)
                            )
                            showEditSheet = false
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = readerPalette.accent, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1.4f)
                            .heightIn(min = 48.dp)
                            .testTag("web_clip_edit_save_button")
                    ) {
                        Text("Simpan Perubahan", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    if (showAppearanceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAppearanceSheet = false },
            containerColor = readerPalette.surface,
            contentColor = readerPalette.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Tampilan Baca",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = readerPalette.ink
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    cleanReaderPalettes.forEach { preset ->
                        val selected = preset.id == readerPalette.id
                        Surface(
                            onClick = {
                                themeId = preset.id
                                prefs.edit().putString("clean_theme_id", preset.id).apply()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = preset.bg,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) readerPalette.accent else readerPalette.muted.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 60.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text("Aa", fontFamily = PlayfairDisplayFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = preset.ink)
                                Text(preset.label, style = MaterialTheme.typography.labelSmall, color = preset.muted)
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ukuran Huruf", style = MaterialTheme.typography.labelLarge, color = readerPalette.muted)
                        Text("${effectiveFontSp.toInt()} sp", style = MaterialTheme.typography.labelLarge, color = readerPalette.accent)
                    }
                    Slider(
                        value = fontSizeSp,
                        onValueChange = {
                            fontSizeSp = it
                            prefs.edit().putFloat("clean_font_size", it).apply()
                        },
                        valueRange = 14f..24f,
                        colors = SliderDefaults.colors(
                            thumbColor = readerPalette.accent,
                            activeTrackColor = readerPalette.accent
                        )
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = readerPalette.surface,
            titleContentColor = readerPalette.ink,
            title = { Text("Folder Penjelajahan Web Baru") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Nama Folder") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onCreateFolder(newFolderName.trim())
                            newFolderName = ""
                            showCreateFolderDialog = false
                        }
                    },
                    enabled = newFolderName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = readerPalette.accent, contentColor = Color.White)
                ) { Text("Buat Folder") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Batal", color = readerPalette.muted) }
            }
        )
    }

    if (wordPickerBlock != null) {
        val block = wordPickerBlock!!
        val words = remember(block.text) {
            Regex("""\S+""").findAll(block.text).mapIndexed { index, match ->
                Triple(
                    match.value,
                    block.startOffset + match.range.first,
                    block.startOffset + match.range.last + 1
                )
            }.toList()
        }
        // Pre-populate words that are already highlighted inside this paragraph
        val initialSelectedIndices = remember(block, highlightSpans) {
            words.mapIndexedNotNull { idx, (_, s, e) ->
                val isMarked = highlightSpans.any { span -> span.startOffset < e && span.endOffset > s }
                if (isMarked && selectedColorHex != null) idx else null
            }.toSet()
        }
        var pickedWordIndices by remember(block) { mutableStateOf(initialSelectedIndices) }
        val activeColor = remember(selectedColorHex) {
            selectedColorHex?.let { WebClipHighlightCodec.parseColor(it) } ?: Color(0xFFFFF176)
        }

        ModalBottomSheet(
            onDismissRequest = { wordPickerBlock = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = readerPalette.surface,
            contentColor = readerPalette.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("web_clip_word_stabilo_sheet"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedColorHex == null) "Hapus Stabilo Per Kata" else "Stabilo Per Kata",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = readerPalette.ink
                        )
                        Text(
                            text = "Ketuk kata satu per satu untuk menandai atau melepas stabilo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = readerPalette.muted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = { pickedWordIndices = words.indices.toSet() }
                        ) {
                            Text("Semua", color = readerPalette.accent, style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(
                            onClick = { pickedWordIndices = emptySet() }
                        ) {
                            Text("Kosongkan", color = readerPalette.muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    words.forEachIndexed { idx, (wordText, _, _) ->
                        val isSelected = idx in pickedWordIndices
                        Surface(
                            onClick = {
                                pickedWordIndices = if (isSelected) {
                                    pickedWordIndices - idx
                                } else {
                                    pickedWordIndices + idx
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                if (selectedColorHex == null) Color(0xFFFF8A8A).copy(alpha = 0.35f)
                                else activeColor.copy(alpha = 0.90f)
                            } else {
                                readerPalette.bg
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) {
                                    if (selectedColorHex == null) Color(0xFFFF8A8A) else activeColor
                                } else {
                                    readerPalette.muted.copy(alpha = 0.25f)
                                }
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("stabilo_word_chip_$idx")
                        ) {
                            Text(
                                text = wordText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (isSelected && selectedColorHex != null) Color(0xFF0E1726) else readerPalette.ink,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        var updated = highlightSpans
                        if (selectedColorHex == null) {
                            pickedWordIndices.forEach { idx ->
                                val (_, s, e) = words[idx]
                                updated = WebClipHighlightCodec.applyOrEraseRange(
                                    existing = updated,
                                    start = s,
                                    end = e,
                                    colorHex = null
                                )
                            }
                        } else {
                            // Clear existing highlights strictly inside this block, then apply only picked words
                            updated = WebClipHighlightCodec.applyOrEraseRange(
                                existing = updated,
                                start = block.startOffset,
                                end = block.endOffset,
                                colorHex = null
                            )
                            pickedWordIndices.sorted().forEach { idx ->
                                val (_, s, e) = words[idx]
                                updated = WebClipHighlightCodec.applyOrEraseRange(
                                    existing = updated,
                                    start = s,
                                    end = e,
                                    colorHex = selectedColorHex
                                )
                            }
                        }
                        highlightSpans = updated
                        persistCurrentState(updated, selectedFolderId)
                        wordPickerBlock = null
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = readerPalette.accent, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("stabilo_word_apply_button")
                ) {
                    Text(
                        text = if (selectedColorHex == null) "Hapus Kata Terpilih" else "Terapkan (${pickedWordIndices.size} kata)",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(readerPalette.bg)
            .testTag("web_clip_detail_reader")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal sticky editorial header matching Journal EditorialReaderScreen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(readerPalette.bg)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_bar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = readerPalette.ink
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(readerPalette.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Public,
                        contentDescription = null,
                        tint = readerPalette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = { showEditSheet = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("web_clip_edit_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Sunting catatan",
                        tint = readerPalette.ink
                    )
                }

                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Opsi catatan web",
                            tint = readerPalette.ink
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        containerColor = readerPalette.surface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Tampilan & Huruf", color = readerPalette.ink) },
                            leadingIcon = { Icon(Icons.Outlined.FormatSize, null, tint = readerPalette.ink) },
                            onClick = {
                                showMoreMenu = false
                                showAppearanceSheet = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Rapikan Teks", color = readerPalette.ink) },
                            leadingIcon = { Icon(Icons.Outlined.AutoFixHigh, null, tint = readerPalette.accent) },
                            onClick = {
                                showMoreMenu = false
                                val tidied = cleanWebClipDisplayBody(editableBody, clip.subtitle)
                                if (tidied.isNotBlank()) {
                                    editableBody = tidied
                                    highlightSpans = emptyList()
                                    onUpdateWebClip(
                                        clip,
                                        editableTitle,
                                        tidied,
                                        selectedFolderId,
                                        null,
                                        false,
                                        "[]"
                                    )
                                    android.widget.Toast.makeText(
                                        context,
                                        "Kalimat berhasil dirapikan.",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (clip.isFavorite) "Hapus dari Favorit" else "Simpan ke Favorit", color = readerPalette.ink) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (clip.isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                    tint = if (clip.isFavorite) readerPalette.accent else readerPalette.ink
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                onToggleFavorite(clip)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Lanjutkan di Browser", color = readerPalette.ink) },
                            leadingIcon = { Icon(Icons.Outlined.OpenInBrowser, null, tint = readerPalette.ink) },
                            onClick = {
                                showMoreMenu = false
                                onOpenBrowser(sourceUrls.firstOrNull().orEmpty())
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Bagikan", color = readerPalette.ink) },
                            leadingIcon = { Icon(Icons.Outlined.Share, null, tint = readerPalette.ink) },
                            onClick = {
                                showMoreMenu = false
                                shareText()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Hapus", color = Color(0xFFFF8A8A)) },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFFF8A8A)) },
                            onClick = {
                                showMoreMenu = false
                                showDeleteConfirm = true
                            }
                        )
                    }
                }
            }

            // Card-free Journal-style scrollable reading canvas
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header prose block directly on matte canvas
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = editableTitle.ifBlank { "Catatan Penjelajahan Web" },
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (27f * appearance.typographyScale.scaleFactor).sp,
                            lineHeight = (34f * appearance.typographyScale.scaleFactor).sp
                        ),
                        color = readerPalette.ink
                    )

                    // Editorial metadata row + real TextToSpeech "Dengar" pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Catatan Penjelajahan Web",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = readerPalette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$formattedDate • $wordCount kata • $readMins mnt",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = readerPalette.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            onClick = toggleSpeak,
                            shape = RoundedCornerShape(50),
                            color = if (isSpeaking) readerPalette.accent.copy(alpha = 0.22f) else readerPalette.surface,
                            border = BorderStroke(
                                0.8.dp,
                                if (isSpeaking) readerPalette.accent else readerPalette.muted.copy(alpha = 0.24f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 40.dp)
                                .testTag("web_clip_listen_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = if (isSpeaking) "Hentikan suara" else "Dengarkan catatan",
                                    tint = if (isSpeaking) readerPalette.accent else readerPalette.ink,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isSpeaking) "Stop" else "Dengar",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isSpeaking) readerPalette.accent else readerPalette.ink
                                )
                            }
                        }
                    }

                    // Clean horizontal folder chips (discreet & scrollable)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val folderItems = listOf<NoteFolderEntity?>(null) + webClipFolders
                        folderItems.forEach { folder ->
                            val isSelected = selectedFolderId == folder?.id
                            Surface(
                                onClick = {
                                    selectedFolderId = folder?.id
                                    persistCurrentState(highlightSpans, folder?.id)
                                },
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) readerPalette.accent.copy(alpha = 0.18f) else readerPalette.surface,
                                border = BorderStroke(
                                    0.8.dp,
                                    if (isSelected) readerPalette.accent else readerPalette.muted.copy(alpha = 0.22f)
                                ),
                                modifier = Modifier.heightIn(min = 36.dp).minimumInteractiveComponentSize()
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = folder?.name ?: "Tanpa Folder",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) readerPalette.accent else readerPalette.muted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = { showCreateFolderDialog = true },
                            shape = RoundedCornerShape(50),
                            color = Color.Transparent,
                            border = BorderStroke(0.8.dp, readerPalette.muted.copy(alpha = 0.3f)),
                            modifier = Modifier.heightIn(min = 36.dp).minimumInteractiveComponentSize()
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("+ Folder", style = MaterialTheme.typography.labelSmall, color = readerPalette.muted)
                            }
                        }
                    }

                    // Optional subtle source host link chip (outside body text)
                    if (sourceUrls.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            sourceUrls.forEach { url ->
                                val host = extractHostDomainSafe(url).ifBlank {
                                    url.removePrefix("https://").removePrefix("http://").take(30)
                                }
                                Surface(
                                    onClick = { onOpenBrowser(url) },
                                    shape = RoundedCornerShape(50),
                                    color = Color.Transparent,
                                    border = BorderStroke(0.8.dp, readerPalette.muted.copy(alpha = 0.25f)),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Outlined.Link, contentDescription = null, tint = readerPalette.muted, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = host,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = readerPalette.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Full-bleed edge-to-edge cover image banner (edit only via top Pen button)
                if (clip.coverImagePath.isNotBlank() && File(clip.coverImagePath).exists()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        LocalFileImage(
                            path = clip.coverImagePath,
                            contentDescription = clip.title,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Frameless Journal Prose Area (read-only view + tap-to-stabilo when stabilo is active)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (stabiloActive && blocks.isNotEmpty()) {
                        Text(
                            text = "Mode Stabilo aktif — ketuk paragraf untuk memilih kata tertentu",
                            style = MaterialTheme.typography.labelSmall,
                            color = readerPalette.accent
                        )
                    }
                    blocks.forEach { block ->
                        val localSpans = remember(highlightSpans, block) {
                            highlightSpans.mapNotNull { span ->
                                val s = maxOf(span.startOffset, block.startOffset) - block.startOffset
                                val e = minOf(span.endOffset, block.endOffset) - block.startOffset
                                if (e > s) span.copy(startOffset = s, endOffset = e) else null
                            }
                        }
                        val annotated = remember(block.text, localSpans) {
                            WebClipHighlightCodec.buildHighlightedAnnotatedString(block.text, localSpans)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .then(
                                    if (stabiloActive) {
                                        Modifier.clickable { wordPickerBlock = block }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(vertical = 2.dp)
                        ) {
                            if (stabiloActive) {
                                Text(
                                    text = annotated,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = effectiveFontSp.sp,
                                        lineHeight = (effectiveFontSp * 1.62f).sp
                                    ),
                                    color = readerPalette.ink,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                SelectionContainer(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = annotated,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = effectiveFontSp.sp,
                                            lineHeight = (effectiveFontSp * 1.62f).sp
                                        ),
                                        color = readerPalette.ink
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sleek floating bottom Stabilo pill (echoes EditorialReaderScreen's floating bottom pill)
        if (!showEditSheet) {
            Surface(
                shape = RoundedCornerShape(50),
                color = readerPalette.pillBg,
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.12f)),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FormatColorFill,
                        contentDescription = "Alat Stabilo",
                        tint = if (stabiloActive) readerPalette.accent else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                    WebClipHighlightCodec.paletteOptions.forEach { option ->
                        val isSelected = stabiloActive && selectedColorHex == option.hex
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(option.color)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) Color.White else Color.Black.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                                .clickable {
                                    if (isSelected) {
                                        stabiloActive = false
                                    } else {
                                        stabiloActive = true
                                        selectedColorHex = option.hex
                                    }
                                }
                                .testTag("web_clip_stabilo_${option.label.lowercase()}")
                        )
                    }
                    IconButton(
                        onClick = {
                            stabiloActive = true
                            selectedColorHex = null
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("web_clip_stabilo_eraser")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FormatColorReset,
                            contentDescription = "Hapus Stabilo",
                            tint = if (stabiloActive && selectedColorHex == null) Color(0xFFFF8A8A) else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { onOpenBrowser(sourceUrls.firstOrNull().orEmpty()) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = "Lanjutkan di Browser",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
