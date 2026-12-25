package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.content.ExploreCatalog
import com.example.data.local.CuratedItemEntity
import com.example.data.local.CuratedKinds
import com.example.ui.UniverseUiState
import com.example.ui.collections.OceanBlueBackground
import com.example.ui.collections.OceanBlueColors
import com.example.ui.collections.OceanPalette
import com.example.ui.collections.rememberOceanPalette
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LocalFileImage
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File
import java.util.Locale

private enum class BookShelfFilter(val label: String) {
    ALL("Semua"),
    READING("Sedang Dibaca"),
    PDF("PDF"),
    DONE("Selesai"),
    WISHLIST("Ingin Dibaca"),
    FAVORITE("Favorit")
}

private fun CuratedItemEntity.isPdfBook(): Boolean =
    externalUrl.isNotBlank() && externalUrl.endsWith(".pdf", ignoreCase = true)

private fun CuratedItemEntity.parsedGenre(): String =
    statusOrTag.split("•").map { it.trim() }.firstOrNull { it.isNotBlank() } ?: "Buku"

private fun CuratedItemEntity.parsedStatus(): String {
    val parts = statusOrTag.split("•").map { it.trim() }.filter { it.isNotBlank() }
    return parts.getOrNull(1) ?: parts.getOrNull(0) ?: "Koleksi"
}

private fun resolveDisplayNameForPdf(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) {
                cursor.getString(idx)?.substringBeforeLast('.')?.replace('_', ' ')?.trim()
            } else null
        }
    }.getOrNull().orEmpty().ifBlank { "Dokumen PDF" }
}

private fun loadPdfProgressFraction(prefs: android.content.SharedPreferences, pdfPath: String): Pair<Int, Int>? {
    if (pdfPath.isBlank()) return null
    val key = pdfPath.hashCode().toString()
    val total = prefs.getInt("last_pdf_total_$key", 0)
    val page = prefs.getInt("last_pdf_page_$key", 0)
    if (total <= 0) return null
    return page.coerceIn(0, total - 1) to total
}

@Composable
fun KindleBooksSectionScreen(
    state: UniverseUiState,
    onOpenBook: (String) -> Unit,
    onSaveCuratedBook: (
        id: Long,
        title: String,
        author: String,
        notes: String,
        url: String,
        statusTag: String,
        coverUri: Uri?,
        isFav: Boolean
    ) -> Unit,
    onImportPdfBook: (Uri, String) -> Unit,
    onToggleFavorite: (CuratedItemEntity) -> Unit,
    onDeleteBook: (CuratedItemEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = rememberOceanPalette()
    val readerPrefs = remember { context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE) }

    val userBooks = remember(state.curatedItems) {
        state.curatedItems
            .filter { it.kind == CuratedKinds.BOOK }
            .sortedByDescending { it.createdAt }
    }
    val pdfCount = remember(userBooks) { userBooks.count { it.isPdfBook() } }

    var activeFilter by rememberSaveable { mutableStateOf(BookShelfFilter.ALL) }
    var isGridView by rememberSaveable { mutableStateOf(true) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showAddBookSheet by remember { mutableStateOf(false) }
    var pendingDeleteBook by remember { mutableStateOf<CuratedItemEntity?>(null) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val title = resolveDisplayNameForPdf(context, uri)
            onImportPdfBook(uri, title)
        }
    }

    val continueReadingBook = remember(userBooks) {
        userBooks.firstOrNull {
            it.statusOrTag.contains("Sedang Dibaca", ignoreCase = true)
        } ?: userBooks.firstOrNull { it.isPdfBook() } ?: userBooks.firstOrNull()
    }

    val filteredBooks = remember(userBooks, activeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        userBooks.filter { book ->
            val matchesFilter = when (activeFilter) {
                BookShelfFilter.ALL -> true
                BookShelfFilter.READING -> book.statusOrTag.contains("Sedang Dibaca", ignoreCase = true)
                BookShelfFilter.PDF -> book.isPdfBook()
                BookShelfFilter.DONE -> book.statusOrTag.contains("Selesai", ignoreCase = true)
                BookShelfFilter.WISHLIST -> book.statusOrTag.contains("Ingin Dibaca", ignoreCase = true)
                BookShelfFilter.FAVORITE -> book.isFavorite
            }
            val matchesQuery = q.isEmpty() ||
                book.title.lowercase(Locale.ROOT).contains(q) ||
                book.creatorOrSubtitle.lowercase(Locale.ROOT).contains(q) ||
                book.statusOrTag.lowercase(Locale.ROOT).contains(q)
            matchesFilter && matchesQuery
        }
    }

    val classicTopics = remember { ExploreCatalog.literaryTopics }

    if (pendingDeleteBook != null) {
        val target = pendingDeleteBook!!
        ConfirmDeleteDialog(
            title = "Hapus dari Pustaka?",
            message = "“${target.title}” akan dihapus dari rak bukumu.",
            onConfirm = {
                onDeleteBook(target)
                pendingDeleteBook = null
            },
            onDismiss = { pendingDeleteBook = null }
        )
    }

    if (showAddBookSheet) {
        AddBookBottomSheet(
            onSaveBook = { title, author, genre, status, notes, coverUri, isFav ->
                onSaveCuratedBook(
                    0L,
                    title.trim(),
                    author.trim(),
                    notes.trim(),
                    "",
                    "$genre • $status",
                    coverUri,
                    isFav
                )
                showAddBookSheet = false
            },
            onQuickAction = { action ->
                if (action == "pdf") {
                    showAddBookSheet = false
                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                } else {
                    showAddBookSheet = false
                }
            },
            onDismiss = { showAddBookSheet = false }
        )
    }

    OceanBlueBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("kindle_books_screen")
        ) {
            // Minimalist Ocean Blue Kindle Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = palette.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pustaka & Buku",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            userBooks.isEmpty() -> "Rak baca & pembaca PDF pribadi"
                            pdfCount > 0 -> "${userBooks.size} buku • $pdfCount PDF"
                            else -> "${userBooks.size} buku tersimpan"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted
                    )
                }
                IconButton(
                    onClick = { showSearch = !showSearch },
                    modifier = Modifier.testTag("books_toggle_search")
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                        contentDescription = "Cari buku",
                        tint = palette.textPrimary
                    )
                }
                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.testTag("books_toggle_layout")
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                        contentDescription = if (isGridView) "Tampilan daftar" else "Tampilan rak grid",
                        tint = palette.textPrimary
                    )
                }
                IconButton(
                    onClick = { showAddBookSheet = true },
                    modifier = Modifier.testTag("books_add_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.activePillBg,
                        border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.55f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Tambah buku",
                                tint = palette.activePillText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari judul, penulis, atau genre...", color = palette.textMuted, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Hapus pencarian", tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedContainerColor = palette.surface.copy(alpha = 0.72f),
                        unfocusedContainerColor = palette.surface.copy(alpha = 0.50f),
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Quick Actions Row (Impor PDF & Tambah Catatan Buku)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = palette.glassSurface.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("books_import_pdf_button")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Impor PDF", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        OutlinedButton(
                            onClick = { showAddBookSheet = true },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.8.dp, palette.border),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = palette.surface.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Outlined.MenuBook, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Catat Buku", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Compact Continue Reading Spotlight (Kindle aesthetic)
                if (continueReadingBook != null && searchQuery.isBlank() && activeFilter == BookShelfFilter.ALL) {
                    item {
                        val isPdf = continueReadingBook.isPdfBook()
                        val pdfProgress = if (isPdf) loadPdfProgressFraction(readerPrefs, continueReadingBook.externalUrl) else null
                        ContinueReadingSpotlight(
                            book = continueReadingBook,
                            isPdf = isPdf,
                            pdfProgress = pdfProgress,
                            palette = palette,
                            onClick = { onOpenBook("user_${continueReadingBook.id}") },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                // Minimal Filter Pills
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BookShelfFilter.entries.forEach { filter ->
                            val selected = activeFilter == filter
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) palette.activePillBg else palette.glassSurface.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    width = if (selected) 1.dp else 0.7.dp,
                                    color = if (selected) palette.accent.copy(alpha = 0.7f) else palette.border
                                ),
                                modifier = Modifier
                                    .heightIn(min = 40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { activeFilter = filter }
                                    .testTag("books_filter_${filter.name.lowercase(Locale.ROOT)}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) palette.activePillText else palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // User Books Shelf (Grid or Bibliography List)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "RAK PRIBADIMU",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.4.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.accent
                        )
                        Text(
                            text = "${filteredBooks.size} judul",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted
                        )
                    }
                }

                if (filteredBooks.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(palette.glassSurface.copy(alpha = 0.45f))
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoStories,
                                    contentDescription = null,
                                    tint = palette.accent.copy(alpha = 0.85f),
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = if (userBooks.isEmpty()) "Rak bukumu masih lengang" else "Tidak ada judul yang cocok",
                                    fontFamily = PlayfairDisplayFamily,
                                    fontSize = 18.sp,
                                    color = palette.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (userBooks.isEmpty()) {
                                        "Impor berkas PDF dari perangkatmu untuk pengalaman baca tenang ala Kindle, atau catat buku favoritmu."
                                    } else {
                                        "Coba ganti filter atau kata kunci pencarian."
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                    color = palette.textMuted,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else if (isGridView) {
                    val rows = filteredBooks.chunked(3)
                    items(rows, key = { row -> row.joinToString("_") { it.id.toString() } }) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { book ->
                                KindleBookGridItem(
                                    book = book,
                                    palette = palette,
                                    onClick = { onOpenBook("user_${book.id}") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(filteredBooks, key = { it.id }) { book ->
                        KindleBookListRow(
                            book = book,
                            palette = palette,
                            onClick = { onOpenBook("user_${book.id}") },
                            onToggleFavorite = { onToggleFavorite(book) },
                            onDelete = { pendingDeleteBook = book },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        HorizontalDivider(
                            color = palette.border.copy(alpha = 0.45f),
                            thickness = 0.6.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                // Curated Classics Shelf (horizontal strip)
                if (classicTopics.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "KOLEKSI KLASIK",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.accent
                            )
                            Text(
                                text = "Siap dibaca",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(classicTopics, key = { it.id }) { topic ->
                                Column(
                                    modifier = Modifier
                                        .width(104.dp)
                                        .clickable { onOpenBook("topic_${topic.id}") },
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(2f / 3f)
                                            .shadow(4.dp, RoundedCornerShape(6.dp))
                                            .clip(RoundedCornerShape(6.dp))
                                    ) {
                                        OceanKindleCoverPlaceholder(
                                            title = topic.title,
                                            author = topic.author.ifBlank { topic.category },
                                            badge = topic.category,
                                            palette = palette,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        // Subtle book spine crease
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .width(6.dp)
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(Color(0x55000000), Color.Transparent)
                                                    )
                                                )
                                        )
                                    }
                                    Text(
                                        text = topic.title,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = palette.textPrimary,
                                        maxLines = 2,
                                        lineHeight = 14.sp,
                                        overflow = TextOverflow.Ellipsis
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

@Composable
private fun ContinueReadingSpotlight(
    book: CuratedItemEntity,
    isPdf: Boolean,
    pdfProgress: Pair<Int, Int>?,
    palette: OceanPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surfaceElevated.copy(alpha = 0.85f),
        border = BorderStroke(0.7.dp, palette.accent.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(94.dp)
                    .shadow(6.dp, RoundedCornerShape(6.dp))
                    .clip(RoundedCornerShape(6.dp))
            ) {
                KindleCoverArt(book = book, palette = palette, modifier = Modifier.fillMaxSize())
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isPdf) "LANJUT BACA PDF" else "SEDANG DIBACA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    ),
                    color = palette.accent
                )
                Text(
                    text = book.title,
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    lineHeight = 21.sp,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = book.creatorOrSubtitle.ifBlank { book.parsedGenre() },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                if (pdfProgress != null) {
                    val (page, total) = pdfProgress
                    val fraction = ((page + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            color = palette.accent,
                            trackColor = palette.border.copy(alpha = 0.5f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        Text(
                            text = "${(fraction * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    Text(
                        text = "Lanjut membaca →",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun KindleBookGridItem(
    book: CuratedItemEntity,
    palette: OceanPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isPdf = book.isPdfBook()
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("kindle_book_tile_${book.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .shadow(5.dp, RoundedCornerShape(6.dp))
                .clip(RoundedCornerShape(6.dp))
        ) {
            KindleCoverArt(book = book, palette = palette, modifier = Modifier.fillMaxSize())
            // Spine crease highlight
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(7.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0x66000000), Color(0x18FFFFFF), Color.Transparent)
                        )
                    )
            )
            if (isPdf) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (palette.isDark) Color(0xCC0A1C2E) else palette.surfaceElevated.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "PDF",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = if (palette.isDark) OceanBlueColors.IceBlue else palette.accent,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            if (book.isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (palette.isDark) Color(0xB80A1927) else palette.surfaceElevated.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = "Favorit",
                        tint = palette.starColor,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 15.sp
                ),
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (book.creatorOrSubtitle.isNotBlank()) {
                Text(
                    text = book.creatorOrSubtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun KindleBookListRow(
    book: CuratedItemEntity,
    palette: OceanPalette,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(68.dp)
                .clip(RoundedCornerShape(5.dp))
        ) {
            KindleCoverArt(book = book, palette = palette, modifier = Modifier.fillMaxSize())
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = book.title,
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = book.creatorOrSubtitle.ifBlank { "Catatan Pribadi" },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (book.isPdfBook()) {
                    Text(
                        text = "PDF",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent
                    )
                }
                Text(
                    text = book.parsedStatus(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1
                )
            }
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (book.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = "Favorit",
                tint = if (book.isFavorite) palette.starColor else palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Hapus buku",
                tint = palette.textMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun KindleCoverArt(
    book: CuratedItemEntity,
    palette: OceanPalette,
    modifier: Modifier = Modifier
) {
    val hasLocalCover = book.imagePath.isNotBlank() && File(book.imagePath).exists()
    if (hasLocalCover) {
        LocalFileImage(
            path = book.imagePath,
            contentDescription = book.title,
            modifier = modifier
        )
    } else {
        OceanKindleCoverPlaceholder(
            title = book.title,
            author = book.creatorOrSubtitle,
            badge = if (book.isPdfBook()) "DOKUMEN PDF" else book.parsedGenre(),
            palette = palette,
            modifier = modifier
        )
    }
}

@Composable
private fun OceanKindleCoverPlaceholder(
    title: String,
    author: String,
    badge: String,
    palette: OceanPalette,
    modifier: Modifier = Modifier
) {
    val tonePalette = if (palette.isDark) {
        listOf(
            listOf(Color(0xFF13334F), Color(0xFF0A1D30)),
            listOf(Color(0xFF173D5A), Color(0xFF0C2237)),
            listOf(Color(0xFF103048), Color(0xFF091A2B)),
            listOf(Color(0xFF1C415E), Color(0xFF0E263B))
        )
    } else {
        listOf(
            listOf(palette.surfaceElevated, palette.accentSoft),
            listOf(palette.surface, palette.bgBottom),
            listOf(palette.accentSoft, palette.surfaceElevated),
            listOf(palette.surfaceElevated, palette.border.copy(alpha = 0.55f))
        )
    }
    val grad = tonePalette[(title.hashCode().let { if (it < 0) -it else it }) % tonePalette.size]
    Box(
        modifier = modifier
            .background(Brush.verticalGradient(grad))
            .padding(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = badge.uppercase(Locale.ROOT),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 7.5.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.accent.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(1.dp)
                        .background(palette.accent.copy(alpha = 0.6f))
                )
                Text(
                    text = title,
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    color = if (palette.isDark) Color(0xFFEAF4FB) else palette.textPrimary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                if (author.isNotBlank()) {
                    Text(
                        text = author,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.5.sp,
                            fontStyle = FontStyle.Italic
                        ),
                        color = if (palette.isDark) Color(0xFFA6C4DC) else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
