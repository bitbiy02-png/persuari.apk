package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.content.BookChapter
import com.example.data.content.ExploreCatalog
import com.example.data.content.ExploreTopic
import com.example.data.local.CuratedItemEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LocalFileImage
import com.example.ui.components.formatShortDate
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReadableBookModel(
    val bookKey: String,
    val isUserBook: Boolean,
    val isPdf: Boolean = false,
    val pdfPath: String = "",
    val title: String,
    val author: String,
    val genre: String,
    val yearLabel: String,
    val statusLabel: String,
    val synopsis: String,
    val keyFact: String,
    val authorBio: String,
    val imagePath: String,
    val chapters: List<BookChapter>,
    val userBookEntity: CuratedItemEntity? = null
)

fun resolveReadableBook(
    bookKey: String,
    curatedItems: List<CuratedItemEntity>
): ReadableBookModel? {
    if (bookKey.startsWith("direct_pdf_")) {
        val filePath = bookKey.removePrefix("direct_pdf_")
        val file = File(filePath)
        return ReadableBookModel(
            bookKey = bookKey,
            isUserBook = true,
            isPdf = true,
            pdfPath = filePath,
            title = file.nameWithoutExtension.ifBlank { "Dokumen PDF" },
            author = "Arsip Belajar Pintar",
            genre = "Materi PDF",
            yearLabel = "",
            statusLabel = "PDF",
            synopsis = "Dokumen belajar lokal.",
            keyFact = "",
            authorBio = "",
            imagePath = "",
            chapters = emptyList()
        )
    }
    if (bookKey.startsWith("user_")) {
        val id = bookKey.removePrefix("user_").toLongOrNull() ?: return null
        val entity = curatedItems.firstOrNull { it.id == id } ?: return null
        val parts = entity.statusOrTag.split("•").map { it.trim() }.filter { it.isNotBlank() }
        val genre = parts.getOrNull(0) ?: "Buku Pilihan"
        val status = parts.getOrNull(1) ?: "Koleksi Pribadi"
        val yearStr = SimpleDateFormat("yyyy", Locale.getDefault()).format(Date(entity.createdAt))
        val isPdf = entity.externalUrl.isNotBlank() && entity.externalUrl.endsWith(".pdf", ignoreCase = true)
        val pdfPath = if (isPdf) entity.externalUrl else ""

        val paragraphs = if (isPdf) {
            listOf("Dokumen PDF “${entity.title}” tersimpan di perangkat. Ketuk Mulai Membaca di bawah untuk membuka pembaca PDF ala Kindle.")
        } else {
            entity.notes
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .ifEmpty {
                    listOf(
                        "Buku “${entity.title}” karya ${entity.creatorOrSubtitle.ifBlank { "Penulis Pribadi" }} tersimpan di rak $genre.",
                        "Ketuk paragraf ini untuk menandai kutipan penting atau tambahkan catatan bacaanmu melalui menu sunting."
                    )
                }
        }
        return ReadableBookModel(
            bookKey = bookKey,
            isUserBook = true,
            isPdf = isPdf,
            pdfPath = pdfPath,
            title = entity.title,
            author = entity.creatorOrSubtitle.ifBlank { "Catatan Pribadi" },
            genre = genre,
            yearLabel = yearStr,
            statusLabel = if (isPdf) "PDF • $status" else status,
            synopsis = if (isPdf) "Dokumen PDF “${entity.title}” siap dibaca dengan pembaca PDF ala Kindle." else entity.notes.ifBlank { "Catatan pribadi untuk buku ${entity.title} pada rak $genre." },
            keyFact = if (isPdf) "Berkas PDF tersimpan lokal." else "Tersimpan secara permanen di rak $genre pada ${formatShortDate(entity.createdAt)}.",
            authorBio = "Karya oleh ${entity.creatorOrSubtitle.ifBlank { "penulis pilihanmu" }} dalam arsip pustaka Persuari.",
            imagePath = entity.imagePath,
            chapters = listOf(
                BookChapter(
                    number = 1,
                    title = entity.title,
                    subtitle = if (isPdf) "Dokumen PDF" else "$genre • ${entity.creatorOrSubtitle.ifBlank { "Pustaka Pribadi" }}",
                    paragraphs = paragraphs
                )
            ),
            userBookEntity = entity
        )
    }

    val topicId = bookKey.removePrefix("topic_")
    val topic: ExploreTopic = ExploreCatalog.allTopics.firstOrNull { it.id == topicId } ?: return null
    val resolvedChapters = if (topic.chapters.isNotEmpty()) {
        topic.chapters
    } else {
        listOf(
            BookChapter(
                number = 1,
                title = topic.title,
                subtitle = topic.subtitle,
                paragraphs = topic.body.split("\n").filter { it.isNotBlank() } + listOf(topic.keyFact)
            )
        )
    }
    return ReadableBookModel(
        bookKey = "topic_${topic.id}",
        isUserBook = false,
        title = topic.title,
        author = topic.author.ifBlank { "Pustaka Semesta" },
        genre = topic.category,
        yearLabel = topic.yearLabel.ifBlank { "Klasik" },
        statusLabel = topic.shelfGroup.ifBlank { topic.category },
        synopsis = topic.body,
        keyFact = topic.keyFact,
        authorBio = topic.authorBio.ifBlank { topic.subtitle },
        imagePath = "",
        chapters = resolvedChapters
    )
}

@Composable
fun BookDetailScreen(
    bookKey: String,
    curatedItems: List<CuratedItemEntity>,
    onStartReading: (bookKey: String, chapterIndex: Int) -> Unit,
    onSaveCatalogBookToShelf: (ReadableBookModel) -> Unit,
    onToggleUserBookFavorite: (CuratedItemEntity) -> Unit,
    onUpdateUserBook: (Long, String, String, String, String, android.net.Uri?, Boolean) -> Unit,
    onDeleteUserBook: (CuratedItemEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val book = remember(bookKey, curatedItems) {
        resolveReadableBook(bookKey, curatedItems)
    }
    if (book == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFDFCFB)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Buku tidak ditemukan", style = MaterialTheme.typography.headlineMedium, color = InkCharcoal)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack) { Text("Kembali") }
            }
        }
        return
    }

    val context = LocalContext.current
    val highlightPrefs = remember { context.getSharedPreferences("book_highlights", Context.MODE_PRIVATE) }

    // Signature 3D Cover Rotate-Open Animation when arriving at Book Detail
    val coverRotationY = remember(bookKey) { Animatable(-48f) }
    val coverScale = remember(bookKey) { Animatable(0.84f) }
    val detailAlpha = remember(bookKey) { Animatable(0f) }
    val detailOffsetY = remember(bookKey) { Animatable(32f) }

    LaunchedEffect(bookKey) {
        launch {
            coverRotationY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            coverScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.80f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            detailAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
        launch {
            detailOffsetY.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Sinopsis", "Detail", "Penulis", "Catatan")
    var showEditUserDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val savedVersionInShelf = remember(curatedItems, book) {
        if (book.isUserBook) {
            book.userBookEntity
        } else {
            curatedItems.firstOrNull {
                it.kind == com.example.data.local.CuratedKinds.BOOK &&
                    it.title.equals(book.title, ignoreCase = true)
            }
        }
    }

    if (showDeleteConfirm && book.userBookEntity != null) {
        ConfirmDeleteDialog(
            title = "Hapus Buku?",
            message = "Buku “${book.title}” akan dihapus permanen dari rak pribadimu.",
            onConfirm = {
                showDeleteConfirm = false
                onDeleteUserBook(book.userBookEntity)
                onBack()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showEditUserDialog && book.userBookEntity != null) {
        CuratedItemEditorDialog(
            kind = com.example.data.local.CuratedKinds.BOOK,
            existing = book.userBookEntity,
            onSave = { id, title, creator, notes, _, tag, _, uri, fav ->
                onUpdateUserBook(id, title, creator, notes, tag, uri, fav)
                showEditUserDialog = false
            },
            onDismiss = { showEditUserDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFDFCFB))
            .testTag("book_detail_screen")
    ) {
        // Video-exact Minimalist Top Header: <   Book Detail   [Bookmark]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("book_detail_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = Color(0xFF191B1E)
                )
            }
            Text(
                text = "Detail Buku",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.5.sp
                ),
                color = Color(0xFF191B1E)
            )
            IconButton(
                onClick = {
                    if (book.userBookEntity != null) {
                        onToggleUserBookFavorite(book.userBookEntity)
                    } else if (savedVersionInShelf != null) {
                        onToggleUserBookFavorite(savedVersionInShelf)
                    } else {
                        onSaveCatalogBookToShelf(book)
                    }
                },
                modifier = Modifier.size(44.dp)
            ) {
                val isSavedOrFav = savedVersionInShelf != null && (!book.isUserBook || savedVersionInShelf.isFavorite)
                Icon(
                    imageVector = if (isSavedOrFav) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (book.isUserBook) "Tandai favorit" else "Simpan ke rak saya",
                    tint = if (isSavedOrFav) Terracotta else Color(0xFF191B1E)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))

            // 3D Rotating Book Cover
            Box(
                modifier = Modifier
                    .width(136.dp)
                    .height(198.dp)
                    .graphicsLayer {
                        rotationY = coverRotationY.value
                        scaleX = coverScale.value
                        scaleY = coverScale.value
                        cameraDistance = 14f * density
                        transformOrigin = TransformOrigin(0.15f, 0.5f)
                    }
                    .shadow(14.dp, RoundedCornerShape(6.dp))
                    .clip(RoundedCornerShape(6.dp))
            ) {
                if (book.imagePath.isNotBlank() && File(book.imagePath).exists()) {
                    LocalFileImage(
                        path = book.imagePath,
                        contentDescription = book.title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    BookCoverVisual(
                        title = book.title,
                        subtitle = book.author,
                        badge = book.genre,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = detailAlpha.value
                        translationY = detailOffsetY.value
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        lineHeight = 28.sp
                    ),
                    color = Color(0xFF141414),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Penulis: ${book.author}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF7B7973),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(18.dp))

                // 4-Column Metadata Row matching Panel 2 in Video
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF6F4F0))
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BookMetaCell(label = "Terbit", value = book.yearLabel, modifier = Modifier.weight(1f))
                    VerticalDivider(modifier = Modifier.height(28.dp), thickness = 0.8.dp, color = HairlineBorder)
                    BookMetaCell(label = "Bagian", value = "${book.chapters.size} Bab", modifier = Modifier.weight(1f))
                    VerticalDivider(modifier = Modifier.height(28.dp), thickness = 0.8.dp, color = HairlineBorder)
                    BookMetaCell(label = "Genre", value = book.genre, modifier = Modifier.weight(1f))
                    VerticalDivider(modifier = Modifier.height(28.dp), thickness = 0.8.dp, color = HairlineBorder)
                    BookMetaCell(
                        label = "Status",
                        value = if (savedVersionInShelf?.isFavorite == true) "★ Favorit" else book.statusLabel,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Tab Strip with crisp black underline indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedTab = idx }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.5.sp
                                ),
                                color = if (active) Color(0xFF141414) else Color(0xFF8C8A84)
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .height(2.dp)
                                    .background(if (active) Color(0xFF141414) else Color.Transparent)
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.6.dp, color = HairlineBorder)
                Spacer(Modifier.height(14.dp))

                when (selectedTab) {
                    0 -> {
                        // Sinopsis
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = book.synopsis,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = LoraFamily,
                                    lineHeight = 26.sp,
                                    fontSize = 15.5.sp
                                ),
                                color = Color(0xFF2B2D30)
                            )
                            Surface(
                                color = PaperCreamBg,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("INTI BACAAN", style = MaterialTheme.typography.labelSmall, color = Terracotta)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = book.keyFact,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                        color = InkCharcoal
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        // Detail & Clickable Chapters
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            book.chapters.forEachIndexed { cIdx, chap ->
                                Surface(
                                    color = PaperCreamBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onStartReading(book.bookKey, cIdx) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "BAB ${chap.number}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Terracotta
                                            )
                                            Text(
                                                text = chap.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = InkCharcoal
                                            )
                                            if (chap.subtitle.isNotBlank()) {
                                                Text(chap.subtitle, style = MaterialTheme.typography.bodySmall, color = InkMuted)
                                            }
                                        }
                                        Icon(Icons.Outlined.ChevronRight, contentDescription = "Baca bab", tint = InkMuted)
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Penulis
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = book.author,
                                style = MaterialTheme.typography.headlineMedium,
                                color = InkCharcoal
                            )
                            Text(
                                text = book.authorBio,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFamily, lineHeight = 25.sp),
                                color = InkSecondary
                            )
                        }
                    }

                    else -> {
                        // Catatan & Highlights
                        val savedHighlights = remember(bookKey, selectedTab) {
                            book.chapters.flatMap { chap ->
                                chap.paragraphs.mapIndexedNotNull { pIdx, p ->
                                    val colorIdx = highlightPrefs.getInt("${bookKey}_${chap.number}_$pIdx", -1)
                                    if (colorIdx >= 0) Triple(chap.number, p, colorIdx) else null
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (savedHighlights.isEmpty()) {
                                Text(
                                    text = "Belum ada sorotan kutipan. Buka pembaca buku dan ketuk paragraf mana saja untuk menandai dengan stabilo warna.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkMuted
                                )
                            } else {
                                savedHighlights.forEach { (chapNo, text, colorIdx) ->
                                    val c = readerHighlightColors.getOrElse(colorIdx) { readerHighlightColors.first() }
                                    Surface(
                                        color = c.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text("SOROTAN BAB $chapNo", style = MaterialTheme.typography.labelSmall, color = InkCharcoal)
                                            Spacer(Modifier.height(4.dp))
                                            Text(text, style = MaterialTheme.typography.bodyMedium, color = InkCharcoal, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                            if (book.isUserBook && book.userBookEntity != null) {
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = { showEditUserDialog = true },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, HairlineBorder),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkCharcoal)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sunting Buku", color = InkCharcoal)
                                    }
                                    OutlinedButton(
                                        onClick = { showDeleteConfirm = true },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, InkError.copy(alpha = 0.5f)),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkError)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Hapus", color = InkError)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }

        // Bottom Black CTA "Mulai Membaca" matching Video Panel 2
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .background(Color(0xFFFDFCFB))
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Button(
                onClick = { onStartReading(book.bookKey, 0) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF141414),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("book_start_reading_button")
            ) {
                Text(
                    text = "Mulai Membaca",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun BookMetaCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
            color = Color(0xFF8C8A84),
            maxLines = 1
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp),
            color = Color(0xFF191B1E),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val readerHighlightColors = listOf(
    Color(0xFF4F9CF9), // Sky Blue
    Color(0xFFEF6262), // Coral Red
    Color(0xFF58B872), // Emerald Green
    Color(0xFFF5B742), // Amber Yellow
    Color(0xFF8D9299)  // Cool Slate Grey
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookReaderScreen(
    bookKey: String,
    initialChapterIndex: Int,
    curatedItems: List<CuratedItemEntity>,
    onToggleUserBookFavorite: (CuratedItemEntity) -> Unit,
    onSaveCatalogBookToShelf: (ReadableBookModel) -> Unit,
    onSaveQuoteAsNote: (title: String, body: String, category: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val book = remember(bookKey, curatedItems) {
        resolveReadableBook(bookKey, curatedItems)
    }
    if (book == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color(0xFFFCFBF8)),
            contentAlignment = Alignment.Center
        ) {
            Button(onClick = onBack) { Text("Kembali") }
        }
        return
    }

    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val readerPrefs = remember { context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE) }
    val highlightPrefs = remember { context.getSharedPreferences("book_highlights", Context.MODE_PRIVATE) }

    var fontSizeSp by remember { mutableIntStateOf(readerPrefs.getFloat("font_size", 17f).toInt().coerceIn(14, 24)) }
    var activeThemeId by remember { mutableStateOf(readerPrefs.getString("theme_id", "original") ?: "original") }
    val activeTheme = remember(activeThemeId) {
        readerThemes.firstOrNull { it.id == activeThemeId } ?: readerThemes.first()
    }

    var currentChapterIdx by remember(bookKey, initialChapterIndex) {
        mutableIntStateOf(initialChapterIndex.coerceIn(0, (book.chapters.size - 1).coerceAtLeast(0)))
    }
    val chapter = book.chapters.getOrElse(currentChapterIdx) { book.chapters.first() }

    // Page-turn 3D flip entrance on chapter change
    val pageRotationY = remember { Animatable(22f) }
    val pageAlpha = remember { Animatable(0f) }
    LaunchedEffect(bookKey, currentChapterIdx) {
        pageRotationY.snapTo(20f)
        pageAlpha.snapTo(0f)
        launch { pageRotationY.animateTo(0f, tween(340, easing = FastOutSlowInEasing)) }
        launch { pageAlpha.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
    }

    // Paragraph highlight & selection state
    var selectedParagraphIdx by remember(currentChapterIdx) { mutableStateOf<Int?>(null) }
    var highlightVersion by remember { mutableIntStateOf(0) }
    var showChapterDropdown by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var snackMessage by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()
    LaunchedEffect(currentChapterIdx) {
        scrollState.scrollTo(0)
    }

    if (showTocSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTocSheet = false },
            containerColor = activeTheme.surface,
            contentColor = activeTheme.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Daftar Isi — ${book.title}", style = MaterialTheme.typography.headlineMedium, color = activeTheme.ink)
                Spacer(Modifier.height(4.dp))
                book.chapters.forEachIndexed { idx, ch ->
                    val current = idx == currentChapterIdx
                    Surface(
                        color = if (current) activeTheme.accent.copy(alpha = 0.14f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                currentChapterIdx = idx
                                showTocSheet = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("BAB ${ch.number}", style = MaterialTheme.typography.labelSmall, color = activeTheme.accent)
                                Text(ch.title, style = MaterialTheme.typography.titleMedium, color = activeTheme.ink)
                            }
                            if (current) {
                                Text("Sedang Dibaca", style = MaterialTheme.typography.labelSmall, color = activeTheme.accent)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showNotesSheet = false },
            containerColor = activeTheme.surface,
            contentColor = activeTheme.ink
        ) {
            val savedHighlights = remember(highlightVersion, currentChapterIdx) {
                book.chapters.flatMap { ch ->
                    ch.paragraphs.mapIndexedNotNull { pIdx, para ->
                        val cIdx = highlightPrefs.getInt("${bookKey}_${ch.number}_$pIdx", -1)
                        if (cIdx >= 0) Triple(ch.number, para, cIdx) else null
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Sorotan & Catatan", style = MaterialTheme.typography.headlineMedium, color = activeTheme.ink)
                if (savedHighlights.isEmpty()) {
                    Text(
                        "Ketuk paragraf mana pun di halaman bacaan untuk memberi stabilo warna atau menyimpannya ke Catatan Pribadi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = activeTheme.muted
                    )
                } else {
                    savedHighlights.forEach { (chapNo, para, cIdx) ->
                        val c = readerHighlightColors.getOrElse(cIdx) { readerHighlightColors.first() }
                        Surface(
                            color = c.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("BAB $chapNo", style = MaterialTheme.typography.labelSmall, color = activeTheme.ink)
                                Spacer(Modifier.height(4.dp))
                                Text(para, style = MaterialTheme.typography.bodyMedium, color = activeTheme.ink)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showThemeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            containerColor = activeTheme.surface,
            contentColor = activeTheme.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Tema & Pengaturan Baca",
                    style = MaterialTheme.typography.titleLarge,
                    color = activeTheme.ink
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = activeTheme.bg.copy(alpha = 0.65f),
                    border = BorderStroke(0.5.dp, activeTheme.muted.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ukuran Teks (${fontSizeSp}sp)", style = MaterialTheme.typography.bodyMedium, color = activeTheme.ink)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    fontSizeSp = (fontSizeSp - 1).coerceAtLeast(14)
                                    readerPrefs.edit().putFloat("font_size", fontSizeSp.toFloat()).apply()
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                Text("A", fontSize = 12.sp, color = activeTheme.ink)
                            }
                            OutlinedButton(
                                onClick = {
                                    fontSizeSp = (fontSizeSp + 1).coerceAtMost(24)
                                    readerPrefs.edit().putFloat("font_size", fontSizeSp.toFloat()).apply()
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                Text("A", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = activeTheme.ink)
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    readerThemes.chunked(3).forEach { rowThemes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowThemes.forEach { preset ->
                                val isSelected = preset.id == activeTheme.id
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            activeThemeId = preset.id
                                            readerPrefs.edit().putString("theme_id", preset.id).apply()
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = preset.bg,
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) activeTheme.accent else activeTheme.muted.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("Aa", fontFamily = PlayfairDisplayFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = preset.ink)
                                        Spacer(Modifier.height(2.dp))
                                        Text(preset.label, style = MaterialTheme.typography.labelSmall, color = preset.muted)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(activeTheme.bg)
            .testTag("book_reader_screen")
    ) {
        // Video Panel 3 Header: <   Part 1 v   ⋮
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp).testTag("book_reader_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = activeTheme.ink
                )
            }

            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { showChapterDropdown = true }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Bab ${chapter.number}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = activeTheme.ink
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Pilih bab",
                        tint = activeTheme.ink,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = showChapterDropdown,
                    onDismissRequest = { showChapterDropdown = false },
                    containerColor = activeTheme.surface
                ) {
                    book.chapters.forEachIndexed { idx, ch ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Bab ${ch.number}: ${ch.title}",
                                    color = if (idx == currentChapterIdx) activeTheme.accent else activeTheme.ink
                                )
                            },
                            onClick = {
                                currentChapterIdx = idx
                                showChapterDropdown = false
                            }
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { showOverflowMenu = true },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Opsi pembaca",
                        tint = activeTheme.ink
                    )
                }
                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false },
                    containerColor = activeTheme.surface
                ) {
                    DropdownMenuItem(
                        text = { Text("Cari dalam Bab", color = activeTheme.ink) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = activeTheme.ink) },
                        onClick = {
                            showSearchBar = !showSearchBar
                            showOverflowMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Salin Seluruh Bab", color = activeTheme.ink) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = activeTheme.ink) },
                        onClick = {
                            clipboard.setText(AnnotatedString("${chapter.title}\n\n${chapter.paragraphs.joinToString("\n\n")}"))
                            snackMessage = "Teks bab disalin ke papan klip."
                            showOverflowMenu = false
                        }
                    )
                }
            }
        }

        AnimatedVisibility(visible = showSearchBar) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari kata di halaman ini...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                colors = universeTextFieldColors()
            )
        }

        if (snackMessage != null) {
            LaunchedEffect(snackMessage) {
                kotlinx.coroutines.delay(2200)
                snackMessage = null
            }
            Surface(
                color = InkCharcoal,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 6.dp)
            ) {
                Text(
                    text = snackMessage!!,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Scrollable Book Page Content with 3D Page Turn animation
        Column(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    rotationY = pageRotationY.value
                    alpha = pageAlpha.value
                    cameraDistance = 16f * density
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(
                text = chapter.title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 23.sp
                ),
                color = activeTheme.ink
            )
            if (chapter.subtitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = chapter.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = activeTheme.muted
                )
            }

            Spacer(Modifier.height(18.dp))

            chapter.paragraphs.forEachIndexed { pIdx, para ->
                val savedColorIndex = remember(highlightVersion, bookKey, chapter.number, pIdx) {
                    highlightPrefs.getInt("${bookKey}_${chapter.number}_$pIdx", -1)
                }
                val isBold = remember(highlightVersion, bookKey, chapter.number, pIdx) {
                    highlightPrefs.getBoolean("${bookKey}_${chapter.number}_${pIdx}_bold", false)
                }
                val isSelected = selectedParagraphIdx == pIdx

                val highlightBg = when {
                    isSelected -> Color(0x385EA3F2) // Sky blue active selection matching video 00:11
                    savedColorIndex >= 0 -> readerHighlightColors.getOrElse(savedColorIndex) { readerHighlightColors.first() }.copy(alpha = 0.24f)
                    else -> Color.Transparent
                }

                val annotatedParagraph = remember(para, searchQuery, isBold, activeTheme.ink, activeTheme.accent) {
                    buildAnnotatedString {
                        val baseStyle = SpanStyle(
                            color = activeTheme.ink,
                            fontWeight = if (isBold) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (searchQuery.isBlank()) {
                            withStyle(baseStyle) { append(para) }
                        } else {
                            val lower = para.lowercase()
                            val q = searchQuery.trim().lowercase()
                            var cursor = 0
                            while (cursor < para.length) {
                                val match = lower.indexOf(q, cursor)
                                if (match < 0) {
                                    withStyle(baseStyle) { append(para.substring(cursor)) }
                                    break
                                }
                                if (match > cursor) {
                                    withStyle(baseStyle) { append(para.substring(cursor, match)) }
                                }
                                withStyle(
                                    baseStyle.copy(
                                        background = activeTheme.accent.copy(alpha = 0.28f),
                                        fontWeight = FontWeight.Bold
                                    )
                                ) {
                                    append(para.substring(match, match + q.length))
                                }
                                cursor = match + q.length
                            }
                        }
                    }
                }

                Text(
                    text = annotatedParagraph,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = LoraFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 10).sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(highlightBg)
                        .clickable {
                            selectedParagraphIdx = if (selectedParagraphIdx == pIdx) null else pIdx
                        }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )

                // Floating 5-Color Highlight & Action Toolbar (matching video 00:12-00:13!)
                AnimatedVisibility(visible = isSelected) {
                    Surface(
                        color = PaperCardSurface,
                        shape = RoundedCornerShape(14.dp),
                        shadowElevation = 8.dp,
                        border = BorderStroke(0.8.dp, HairlineBorder),
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                readerHighlightColors.forEachIndexed { cIdx, color ->
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (savedColorIndex == cIdx) 2.dp else 0.dp,
                                                color = if (savedColorIndex == cIdx) InkCharcoal else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                highlightPrefs.edit().apply {
                                                    if (savedColorIndex == cIdx) {
                                                        remove("${bookKey}_${chapter.number}_$pIdx")
                                                    } else {
                                                        putInt("${bookKey}_${chapter.number}_$pIdx", cIdx)
                                                    }
                                                }.apply()
                                                highlightVersion++
                                            }
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        highlightPrefs.edit()
                                            .putBoolean("${bookKey}_${chapter.number}_${pIdx}_bold", !isBold)
                                            .apply()
                                        highlightVersion++
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Text(
                                        text = "B",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isBold) Terracotta else InkCharcoal
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(para))
                                        snackMessage = "Kutipan disalin."
                                        selectedParagraphIdx = null
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Salin", tint = InkCharcoal, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = {
                                        onSaveQuoteAsNote(
                                            "Kutipan: ${book.title}",
                                            "“$para”\n\n— ${book.author} (${book.title}, Bab ${chapter.number})",
                                            book.genre
                                        )
                                        snackMessage = "Kutipan disimpan ke Catatan Pribadi."
                                        selectedParagraphIdx = null
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Outlined.EditNote, contentDescription = "Simpan ke Catatan", tint = Terracotta, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }

                // Editorial botanical/ink vignette inserted after first paragraph (resembling Panel 3 in video)
                if (pIdx == 0 && chapter.paragraphs.size >= 2) {
                    Spacer(Modifier.height(10.dp))
                    EditorialChapterVignette(
                        accentColor = activeTheme.accent,
                        inkColor = activeTheme.ink,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                } else {
                    Spacer(Modifier.height(8.dp))
                }
            }

            // Chapter navigation pills at end of page
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (currentChapterIdx > 0) {
                    OutlinedButton(
                        onClick = { currentChapterIdx-- },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, activeTheme.muted.copy(alpha = 0.35f))
                    ) {
                        Text("← Bab Sebelumnya", color = activeTheme.ink)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                if (currentChapterIdx < book.chapters.lastIndex) {
                    Button(
                        onClick = { currentChapterIdx++ },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = activeTheme.accent, contentColor = Color.White)
                    ) {
                        Text("Bab Berikutnya →")
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }

        // Video Panel 3 Bottom 4-Icon Reader Bar: ★   ✎   T   ☰
        HorizontalDivider(thickness = 0.6.dp, color = activeTheme.muted.copy(alpha = 0.25f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(activeTheme.surface)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isFav = book.userBookEntity?.isFavorite == true
            IconButton(
                onClick = {
                    if (book.userBookEntity != null) {
                        onToggleUserBookFavorite(book.userBookEntity)
                        snackMessage = if (!isFav) "Ditambahkan ke favorit." else "Dihapus dari favorit."
                    } else {
                        onSaveCatalogBookToShelf(book)
                        snackMessage = "Disimpan ke Rak Buku Pribadimu."
                    }
                },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favorit",
                    tint = if (isFav) Terracotta else activeTheme.ink
                )
            }
            IconButton(
                onClick = { showNotesSheet = true },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Sorotan & catatan",
                    tint = activeTheme.ink
                )
            }
            IconButton(
                onClick = { showThemeSheet = true },
                modifier = Modifier.size(44.dp)
            ) {
                Text(
                    text = "T",
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = PlayfairDisplayFamily, fontWeight = FontWeight.SemiBold),
                    color = activeTheme.ink
                )
            }
            IconButton(
                onClick = { showTocSheet = true },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                    contentDescription = "Daftar bab",
                    tint = activeTheme.ink
                )
            }
        }
    }
}

@Composable
private fun EditorialChapterVignette(
    accentColor: Color,
    inkColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = PaperCreamBg.copy(alpha = 0.65f),
        border = BorderStroke(0.6.dp, HairlineBorder)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Centered celestial/literary ink & terracotta engraving motif
            drawCircle(
                color = accentColor.copy(alpha = 0.85f),
                radius = h * 0.24f,
                center = Offset(w * 0.50f, h * 0.50f)
            )
            drawCircle(
                color = inkColor.copy(alpha = 0.55f),
                radius = h * 0.36f,
                center = Offset(w * 0.50f, h * 0.50f),
                style = Stroke(width = 1.6f)
            )
            val arcPath = Path().apply {
                moveTo(w * 0.16f, h * 0.50f)
                quadraticTo(w * 0.50f, h * 0.10f, w * 0.84f, h * 0.50f)
                quadraticTo(w * 0.50f, h * 0.90f, w * 0.16f, h * 0.50f)
            }
            drawPath(
                path = arcPath,
                color = inkColor.copy(alpha = 0.65f),
                style = Stroke(width = 2f, cap = StrokeCap.Round)
            )
            // Fine horizontal engraving hatching lines
            for (i in -2..2) {
                val y = h * 0.50f + i * 10f
                drawLine(
                    color = inkColor.copy(alpha = 0.18f),
                    start = Offset(w * 0.08f, y),
                    end = Offset(w * 0.22f, y),
                    strokeWidth = 1f
                )
                drawLine(
                    color = inkColor.copy(alpha = 0.18f),
                    start = Offset(w * 0.78f, y),
                    end = Offset(w * 0.92f, y),
                    strokeWidth = 1f
                )
            }
        }
    }
}

@Composable
fun PdfReaderScreen(
    bookKey: String,
    curatedItems: List<CuratedItemEntity>,
    titleOverride: String = "",
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val book = remember(bookKey, curatedItems) { resolveReadableBook(bookKey, curatedItems) }
    val pdfPath = book?.pdfPath ?: book?.userBookEntity?.externalUrl.orEmpty()

    var pageBitmaps by remember(pdfPath) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pdfPath) {
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(pdfPath)
                if (!file.exists()) {
                    throw IllegalStateException("Berkas PDF tidak ditemukan: $pdfPath")
                }
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                val count = renderer.pageCount
                val bitmaps = ArrayList<Bitmap>(count)
                for (i in 0 until count) {
                    val page = renderer.openPage(i)
                    val width = (page.width * 1.5f).toInt().coerceAtLeast(800)
                    val height = (page.height * 1.5f).toInt().coerceAtLeast(1200)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmaps.add(bitmap)
                    page.close()
                }
                renderer.close()
                pfd.close()
                bitmaps
            }.onSuccess {
                pageBitmaps = it
                isLoading = false
            }.onFailure { err ->
                loadError = err.localizedMessage ?: "Gagal merender dokumen PDF."
                isLoading = false
            }
        }
    }

    val activeTheme = readerThemes.first()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(activeTheme.bg)
            .testTag("pdf_reader_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = activeTheme.ink)
            }
            Text(
                text = titleOverride.ifBlank { book?.title ?: "Pembaca PDF" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = activeTheme.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            Text(
                text = if (pageBitmaps.isNotEmpty()) "${pageBitmaps.size} Hal" else "PDF",
                style = MaterialTheme.typography.labelMedium,
                color = activeTheme.muted
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = HairlineBorder)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Terracotta)
                        Spacer(Modifier.height(12.dp))
                        Text("Memuat halaman PDF ala Kindle...", color = activeTheme.muted)
                    }
                }
                loadError != null -> {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Gagal Membaca PDF", style = MaterialTheme.typography.headlineSmall, color = InkError)
                        Spacer(Modifier.height(8.dp))
                        Text(loadError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = activeTheme.ink, textAlign = TextAlign.Center)
                    }
                }
                else -> {
                    val listState = rememberLazyListState()
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(pageBitmaps) { index, bitmap ->
                            Card(
                                shape = RoundedCornerShape(8.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .wrapContentHeight()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    androidx.compose.foundation.Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "Halaman ${index + 1}",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .wrapContentHeight()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Halaman ${index + 1} dari ${pageBitmaps.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Gray,
                                        modifier = Modifier.padding(bottom = 8.dp)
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
