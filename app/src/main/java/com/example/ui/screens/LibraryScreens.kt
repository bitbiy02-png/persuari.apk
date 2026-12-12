package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.content.ExploreCatalog
import com.example.data.local.*
import kotlinx.coroutines.launch
import com.example.ui.UniverseUiState
import com.example.ui.components.*
import com.example.ui.navigation.LibrarySections
import com.example.ui.theme.*
import java.io.File

data class LibraryCategoryCard(
    val section: String,
    val title: String,
    val subtitle: String,
    val count: Int,
    val icon: ImageVector,
    val accent: Color,
    val group: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: UniverseUiState,
    onOpenSection: (String) -> Unit,
    onOpenJournalDetail: (Long) -> Unit,
    onOpenArticleReader: (Long) -> Unit,
    onOpenMediaDetail: (Long) -> Unit,
    onOpenCollectionDetail: (Long) -> Unit = {},
    onOpenExploreTopic: (String) -> Unit = {},
    onOpenBrowser: (String) -> Unit = {},
    onOpenJournalEditor: (Long) -> Unit = {},
    onOpenWritingEditor: (String, Long) -> Unit = { _, _ -> },
    onOpenPhotoUpload: () -> Unit = {},
    onOpenVideoUpload: () -> Unit = {},
    onOpenSketchbook: () -> Unit = {},
    onOpenCollectionEditor: (Long) -> Unit = {},
    onSaveBook: (Long, String, String, String, String, Uri?, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onToggleCuratedFavorite: (CuratedItemEntity) -> Unit = {},
    onDeleteCuratedItem: (CuratedItemEntity) -> Unit = {},
    onOpenBook: (String) -> Unit = {},
    onOpenSpatialGallery: (String) -> Unit = { onOpenSection(it) },
    onOpenSchoolHub: () -> Unit = {},
    onOpenCornellNotes: () -> Unit = {},
    onOpenLearningArchive: () -> Unit = {},
    onOpenNotesDashboard: () -> Unit = {}
) {
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showDirectorySheet by remember { mutableStateOf(false) }
    var showAddBookSheet by remember { mutableStateOf(false) }
    var selectedBookDetail by remember { mutableStateOf<CuratedItemEntity?>(null) }
    var editingBook by remember { mutableStateOf<CuratedItemEntity?>(null) }
    var pendingDeleteBook by remember { mutableStateOf<CuratedItemEntity?>(null) }
    val uColors = LocalUniverseColors.current

    // 3D Book Flip Opening Transition State
    var openingPreview by remember { mutableStateOf<Pair<BookshelfItemUi, String>?>(null) }
    val triggerBookOpen: (BookshelfItemUi, String) -> Unit = { previewItem, bookKey ->
        if (openingPreview == null) {
            openingPreview = previewItem to bookKey
        }
    }

    val categories = remember(
        state.curatedItems,
        state.journals.size,
        state.articles.size,
        state.notes.size,
        state.todoTasks,
        state.webBookmarks.size,
        state.photos.size,
        state.videos.size,
        state.sketches.size,
        state.collections.size,
        state.timelineEvents.size
    ) {
        listOf(
            LibraryCategoryCard(LibrarySections.BOOKS, "Buku & Bacaan", "Daftar bacaan & catatan", state.curatedItems.count { it.kind == CuratedKinds.BOOK }, Icons.Outlined.MenuBook, ShelfGlassAmber, "Kurasi"),
            LibraryCategoryCard(LibrarySections.JOURNAL, "Jurnal", "Catatan harian & refleksi", state.journals.size, Icons.Outlined.Book, Terracotta, "Tulisan"),
            LibraryCategoryCard(LibrarySections.ARTICLES, "Artikel & Esai", "Tulisan panjang & gagasan", state.articles.size, Icons.Outlined.Article, SlateSea, "Tulisan"),
            LibraryCategoryCard(LibrarySections.NOTES, "Catatan", "Fragmen ide & kutipan", state.notes.size, Icons.Outlined.StickyNote2, OchreAmber, "Tulisan"),
            LibraryCategoryCard(LibrarySections.PRODUCTIVITY, "Tugas & Kalender", "To-do list & agenda harian", state.todoTasks.count { !it.isCompleted }, Icons.Outlined.EventNote, TerracottaDeep, "Riset"),
            LibraryCategoryCard(LibrarySections.BOOKMARKS, "Markah Web", "Sumber pengetahuan internet", state.webBookmarks.size, Icons.Outlined.Public, SlateSea, "Riset"),
            LibraryCategoryCard(LibrarySections.PHOTOS, "Arsip Foto", "Galeri kenangan visual", state.photos.size, Icons.Outlined.PhotoLibrary, InkSuccess, "Media"),
            LibraryCategoryCard(LibrarySections.VIDEOS, "Arsip Video", "Rekaman momen bergerak", state.videos.size, Icons.Outlined.VideoLibrary, SlateSea, "Media"),
            LibraryCategoryCard(LibrarySections.SKETCHBOOK, "Buku Sketsa", "Halaman gambar Paper Tools", state.sketches.size, Icons.Outlined.Brush, OchreAmber, "Media"),
            LibraryCategoryCard(LibrarySections.COLLECTIONS, "Koleksi", "Album kurasi pribadi", state.collections.size, Icons.Outlined.CollectionsBookmark, Terracotta, "Kurasi"),
            LibraryCategoryCard(LibrarySections.FILMS, "Film", "Sinema & ulasan pribadi", state.curatedItems.count { it.kind == CuratedKinds.FILM }, Icons.Outlined.Movie, TerracottaDeep, "Kurasi"),
            LibraryCategoryCard(LibrarySections.PLACES, "Tempat", "Ruang & kota bermakna", state.curatedItems.count { it.kind == CuratedKinds.PLACE }, Icons.Outlined.Place, OchreAmber, "Kurasi"),
            LibraryCategoryCard(LibrarySections.INTERESTS, "Minat", "Topik yang menggerakkan", state.curatedItems.count { it.kind == CuratedKinds.INTEREST }, Icons.Outlined.Stars, Terracotta, "Kurasi"),
            LibraryCategoryCard(LibrarySections.TIMELINE, "Linimasa", "Kronologi peristiwa hidup", state.timelineEvents.size, Icons.Outlined.Timeline, SlateSea, "Kurasi"),
            LibraryCategoryCard(LibrarySections.JOURNEY, "Jejak Intelektual", "Pembelajaran & pemikiran", state.curatedItems.count { it.kind == CuratedKinds.JOURNEY }, Icons.Outlined.Psychology, InkSuccess, "Riset"),
            LibraryCategoryCard(LibrarySections.FUTURE_SELF, "Masa Depan", "Surat untuk diri di masa depan", state.curatedItems.count { it.kind == CuratedKinds.FUTURE_LETTER }, Icons.Outlined.MarkunreadMailbox, Terracotta, "Tulisan")
        )
    }

    val savedBooks = remember(state.curatedItems) {
        state.curatedItems.filter { it.kind == CuratedKinds.BOOK }
    }

    val glassPalette = remember {
        listOf(ShelfGlassAmber, ShelfGlassBlue, ShelfGlassPink, ShelfGlassRed, ShelfGlassSage, ShelfGlassIndigo)
    }

    val shelves = remember(
        savedBooks,
        state.articles,
        state.journals,
        state.notes,
        state.photos,
        state.videos,
        state.sketches,
        state.collections,
        state.curatedItems,
        state.webBookmarks,
        state.timelineEvents,
        state.todoTasks
    ) {
        buildList {
            if (savedBooks.isNotEmpty()) {
                val groupedBooks = savedBooks.groupBy { book ->
                    book.statusOrTag.substringBefore("•").trim().ifBlank { "Buku Pilihan" }
                }
                var paletteIdx = 0
                groupedBooks.forEach { (shelfName, booksInShelf) ->
                    val glass = glassPalette[paletteIdx % glassPalette.size]
                    paletteIdx++
                    val shelfCovers = booksInShelf.map { book ->
                        val statusOnly = book.statusOrTag.substringAfter("•", "").trim()
                        lateinit var itemUi: BookshelfItemUi
                        itemUi = BookshelfItemUi(
                            id = "book_${book.id}",
                            title = book.title,
                            subtitle = book.creatorOrSubtitle,
                            badge = statusOnly.ifBlank { shelfName },
                            imagePath = book.imagePath,
                            accentHint = glass,
                            onClick = { triggerBookOpen(itemUi, "user_${book.id}") }
                        )
                        itemUi
                    } + BookshelfItemUi(
                        id = "add_book_$shelfName",
                        title = "Tambah Buku",
                        subtitle = shelfName,
                        isAddTile = true,
                        onClick = { showAddBookSheet = true }
                    )
                    add(
                        BookshelfRowUi(
                            id = "shelf_books_$shelfName",
                            title = shelfName,
                            countLabel = "${booksInShelf.size} buku",
                            glassColor = glass,
                            items = shelfCovers,
                            onHeaderClick = { onOpenSection(LibrarySections.BOOKS) }
                        )
                    )
                }
            }

            // Literary & Philosophical Catalog Shelves (20 curated multi-chapter editions)
            val literaryShelfConfigs = listOf(
                Triple("Sastra Indonesia", ShelfGlassAmber, savedBooks.isEmpty()),
                Triple("Sastra Dunia", ShelfGlassBlue, false),
                Triple("Filsafat & Pemikiran", ShelfGlassIndigo, false)
            )
            literaryShelfConfigs.forEach { (groupName, glassColor, includeAddTile) ->
                val groupTopics = ExploreCatalog.literaryTopics.filter {
                    it.shelfGroup.equals(groupName, ignoreCase = true)
                }
                if (groupTopics.isNotEmpty()) {
                    val topicCovers = groupTopics.map { topic ->
                        lateinit var itemUi: BookshelfItemUi
                        itemUi = BookshelfItemUi(
                            id = "lit_${topic.id}",
                            title = topic.title,
                            subtitle = topic.author.ifBlank { topic.category },
                            badge = topic.category,
                            accentHint = glassColor,
                            testTag = "shelf_book_${topic.id}",
                            onClick = { triggerBookOpen(itemUi, "topic_${topic.id}") }
                        )
                        itemUi
                    }
                    val finalItems = if (includeAddTile) {
                        listOf(
                            BookshelfItemUi(
                                id = "add_first_book",
                                title = "Tambah Buku",
                                subtitle = "Rak Pribadi",
                                isAddTile = true,
                                onClick = { showAddBookSheet = true }
                            )
                        ) + topicCovers
                    } else {
                        topicCovers
                    }
                    add(
                        BookshelfRowUi(
                            id = "shelf_lit_${groupName.lowercase().replace(" ", "_")}",
                            title = groupName,
                            countLabel = "${groupTopics.size} karya",
                            glassColor = glassColor,
                            items = finalItems,
                            onHeaderClick = {
                                val firstTopic = groupTopics.firstOrNull()
                                if (firstTopic != null) onOpenBook("topic_${firstTopic.id}")
                            }
                        )
                    )
                }
            }

            // Shelf: Tulisan & Jurnal
            val writingItems = buildList {
                state.articles.forEach { a ->
                    add(
                        BookshelfItemUi(
                            id = "art_${a.id}",
                            title = a.title,
                            subtitle = a.category.ifBlank { "Artikel" },
                            badge = "Artikel",
                            imagePath = a.coverImagePath,
                            accentHint = ShelfGlassBlue,
                            onClick = { onOpenArticleReader(a.id) }
                        )
                    )
                }
                state.journals.forEach { j ->
                    add(
                        BookshelfItemUi(
                            id = "jour_${j.id}",
                            title = j.title,
                            subtitle = j.mood.ifBlank { formatShortDate(j.dateMillis) },
                            badge = "Jurnal",
                            accentHint = ShelfGlassBlue,
                            onClick = { onOpenJournalDetail(j.id) }
                        )
                    )
                }
                state.notes.forEach { n ->
                    add(
                        BookshelfItemUi(
                            id = "note_${n.id}",
                            title = n.title,
                            subtitle = n.category.ifBlank { "Catatan" },
                            badge = "Catatan",
                            accentHint = ShelfGlassBlue,
                            onClick = { onOpenArticleReader(n.id) }
                        )
                    )
                }
                add(
                    BookshelfItemUi(
                        id = "dir_journal",
                        title = "Jurnal Pribadi",
                        subtitle = "${state.journals.size} entri",
                        badge = "Rak Jurnal",
                        accentHint = Terracotta,
                        testTag = "library_cat_journal",
                        onClick = { onOpenSection(LibrarySections.JOURNAL) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_articles",
                        title = "Artikel & Esai",
                        subtitle = "${state.articles.size} esai",
                        badge = "Rak Esai",
                        accentHint = SlateSea,
                        testTag = "library_cat_articles",
                        onClick = { onOpenSection(LibrarySections.ARTICLES) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_notes",
                        title = "Catatan & Ide",
                        subtitle = "${state.notes.size} catatan",
                        badge = "Rak Catatan",
                        accentHint = OchreAmber,
                        testTag = "library_cat_notes",
                        onClick = { onOpenSection(LibrarySections.NOTES) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_future",
                        title = "Surat Masa Depan",
                        subtitle = "${state.curatedItems.count { it.kind == CuratedKinds.FUTURE_LETTER }} surat",
                        badge = "Masa Depan",
                        accentHint = ShelfGlassBlue,
                        testTag = "library_cat_future_self",
                        onClick = { onOpenSection(LibrarySections.FUTURE_SELF) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_notes_dashboard",
                        title = "Dasbor Catatan",
                        subtitle = "${state.notes.size + state.articles.size} catatan & arsip",
                        badge = "Workspace",
                        accentHint = ShelfGlassBlue,
                        testTag = "library_notes_dashboard_tile",
                        onClick = onOpenNotesDashboard
                    )
                )
            }
            val writingRealCount = state.articles.size + state.journals.size + state.notes.size
            add(
                BookshelfRowUi(
                    id = "shelf_writings",
                    title = "Tulisan & Jurnal",
                    countLabel = if (writingRealCount > 0) "$writingRealCount tulisan" else "4 rak",
                    glassColor = ShelfGlassBlue,
                    items = writingItems,
                    onHeaderClick = { onOpenSection(LibrarySections.JOURNAL) }
                )
            )

            // Shelf: Sinema, Musik & Koleksi
            val curatedShelves = buildList {
                state.collections.forEach { col ->
                    add(
                        BookshelfItemUi(
                            id = "col_${col.id}",
                            title = col.title,
                            subtitle = col.description.ifBlank { "Koleksi" },
                            badge = "Koleksi",
                            imagePath = col.coverImagePath,
                            accentHint = ShelfGlassPink,
                            onClick = { onOpenCollectionDetail(col.id) }
                        )
                    )
                }
                state.curatedItems.filter {
                    it.kind == CuratedKinds.FILM || it.kind == CuratedKinds.PLACE
                }.forEach { item ->
                    val targetSec = when (item.kind) {
                        CuratedKinds.FILM -> LibrarySections.FILMS
                        else -> LibrarySections.PLACES
                    }
                    add(
                        BookshelfItemUi(
                            id = "cur_${item.id}",
                            title = item.title,
                            subtitle = item.creatorOrSubtitle,
                            badge = item.kind,
                            imagePath = item.imagePath,
                            accentHint = ShelfGlassPink,
                            onClick = { onOpenSection(targetSec) }
                        )
                    )
                }
                add(
                    BookshelfItemUi(
                        id = "dir_collections",
                        title = "Koleksi Album",
                        subtitle = "${state.collections.size} koleksi",
                        badge = "Kurasi",
                        accentHint = ShelfGlassPink,
                        testTag = "library_cat_collections",
                        onClick = { onOpenSection(LibrarySections.COLLECTIONS) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_films",
                        title = "Sinema & Film",
                        subtitle = "${state.curatedItems.count { it.kind == CuratedKinds.FILM }} film",
                        badge = "Sinema",
                        accentHint = TerracottaDeep,
                        testTag = "library_cat_films",
                        onClick = { onOpenSection(LibrarySections.FILMS) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_places",
                        title = "Tempat Bermakna",
                        subtitle = "${state.curatedItems.count { it.kind == CuratedKinds.PLACE }} tempat",
                        badge = "Ruang",
                        accentHint = OchreAmber,
                        testTag = "library_cat_places",
                        onClick = { onOpenSection(LibrarySections.PLACES) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_interests",
                        title = "Minat & Hobi",
                        subtitle = "${state.curatedItems.count { it.kind == CuratedKinds.INTEREST }} topik",
                        badge = "Minat",
                        accentHint = ShelfGlassPink,
                        testTag = "library_cat_interests",
                        onClick = { onOpenSection(LibrarySections.INTERESTS) }
                    )
                )
            }
            val curatedCount = state.collections.size + state.curatedItems.count {
                it.kind in setOf(CuratedKinds.FILM, CuratedKinds.PLACE, CuratedKinds.INTEREST)
            }
            add(
                BookshelfRowUi(
                    id = "shelf_curation",
                    title = "Sinema & Koleksi",
                    countLabel = if (curatedCount > 0) "$curatedCount item" else "4 rak",
                    glassColor = ShelfGlassPink,
                    items = curatedShelves,
                    onHeaderClick = { onOpenSection(LibrarySections.COLLECTIONS) }
                )
            )

            // Shelf: Galeri Visual & Sketsa
            val mediaItems = buildList {
                (state.photos + state.videos).forEach { m ->
                    val preview = if (m.type == MediaTypes.VIDEO && m.thumbnailPath.isNotBlank()) m.thumbnailPath else m.filePath
                    add(
                        BookshelfItemUi(
                            id = "med_${m.id}",
                            title = m.title,
                            subtitle = formatShortDate(m.createdAt),
                            badge = if (m.type == MediaTypes.VIDEO) "Video" else "Foto",
                            imagePath = preview,
                            accentHint = ShelfGlassRed,
                            onClick = { onOpenMediaDetail(m.id) }
                        )
                    )
                }
                state.sketches.forEach { sk ->
                    add(
                        BookshelfItemUi(
                            id = "sk_${sk.id}",
                            title = sk.title,
                            subtitle = formatShortDate(sk.createdAt),
                            badge = "Sketsa",
                            imagePath = sk.imagePath,
                            accentHint = ShelfGlassRed,
                            onClick = { onOpenSection(LibrarySections.SKETCHBOOK) }
                        )
                    )
                }
                add(
                    BookshelfItemUi(
                        id = "dir_photos",
                        title = "Arsip Foto",
                        subtitle = "${state.photos.size} foto",
                        badge = "Galeri",
                        accentHint = ShelfGlassRed,
                        testTag = "library_cat_photos",
                        onClick = { onOpenSection(LibrarySections.PHOTOS) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_videos",
                        title = "Arsip Video",
                        subtitle = "${state.videos.size} video",
                        badge = "Memori",
                        accentHint = SlateSea,
                        testTag = "library_cat_videos",
                        onClick = { onOpenSection(LibrarySections.VIDEOS) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_sketchbook",
                        title = "Buku Sketsa",
                        subtitle = "${state.sketches.size} halaman",
                        badge = "Paper Tools",
                        accentHint = OchreAmber,
                        testTag = "library_cat_sketchbook",
                        onClick = { onOpenSection(LibrarySections.SKETCHBOOK) }
                    )
                )
            }
            val mediaCount = state.photos.size + state.videos.size + state.sketches.size
            add(
                BookshelfRowUi(
                    id = "shelf_visual",
                    title = "Galeri Visual & Sketsa",
                    countLabel = if (mediaCount > 0) "$mediaCount karya" else "3 rak",
                    glassColor = ShelfGlassRed,
                    items = mediaItems,
                    onHeaderClick = { onOpenSection(LibrarySections.PHOTOS) }
                )
            )

            // Shelf: Riset, Tugas & Pengetahuan
            val researchItems = buildList {
                state.webBookmarks.forEach { bm ->
                    add(
                        BookshelfItemUi(
                            id = "bm_${bm.id}",
                            title = bm.title,
                            subtitle = bm.category,
                            badge = "Markah",
                            accentHint = ShelfGlassSage,
                            onClick = { onOpenBrowser(bm.url) }
                        )
                    )
                }
                state.timelineEvents.forEach { ev ->
                    add(
                        BookshelfItemUi(
                            id = "tl_${ev.id}",
                            title = ev.title,
                            subtitle = formatShortDate(ev.eventDateMillis),
                            badge = "Linimasa",
                            imagePath = ev.imagePath,
                            accentHint = ShelfGlassSage,
                            onClick = { onOpenSection(LibrarySections.TIMELINE) }
                        )
                    )
                }
                add(
                    BookshelfItemUi(
                        id = "dir_productivity",
                        title = "Tugas & Kalender",
                        subtitle = "${state.todoTasks.count { !it.isCompleted }} aktif",
                        badge = "Agenda",
                        accentHint = Terracotta,
                        testTag = "library_cat_productivity",
                        onClick = { onOpenSection(LibrarySections.PRODUCTIVITY) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_bookmarks",
                        title = "Markah Web",
                        subtitle = "${state.webBookmarks.size} tautan",
                        badge = "Browser",
                        accentHint = SlateSea,
                        testTag = "library_cat_bookmarks",
                        onClick = { onOpenSection(LibrarySections.BOOKMARKS) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_timeline",
                        title = "Linimasa Hidup",
                        subtitle = "${state.timelineEvents.size} momen",
                        badge = "Kronologi",
                        accentHint = ShelfGlassSage,
                        testTag = "library_cat_timeline",
                        onClick = { onOpenSection(LibrarySections.TIMELINE) }
                    )
                )
                add(
                    BookshelfItemUi(
                        id = "dir_journey",
                        title = "Jejak Intelektual",
                        subtitle = "${state.curatedItems.count { it.kind == CuratedKinds.JOURNEY }} catatan",
                        badge = "Gagasan",
                        accentHint = InkSuccess,
                        testTag = "library_cat_journey",
                        onClick = { onOpenSection(LibrarySections.JOURNEY) }
                    )
                )
            }
            val researchCount = state.webBookmarks.size + state.timelineEvents.size + state.todoTasks.count { !it.isCompleted }
            add(
                BookshelfRowUi(
                    id = "shelf_research",
                    title = "Riset, Tugas & Pengetahuan",
                    countLabel = if (researchCount > 0) "$researchCount item" else "4 rak",
                    glassColor = ShelfGlassSage,
                    items = researchItems,
                    onHeaderClick = { onOpenSection(LibrarySections.BOOKMARKS) }
                )
            )

            // Shelf: Sekolah & Arsip Belajar
            add(
                BookshelfRowUi(
                    id = "shelf_school_learning",
                    title = "Sekolah & Ruang Belajar",
                    countLabel = "3 ruang",
                    glassColor = ShelfGlassBlue,
                    items = listOf(
                        BookshelfItemUi(
                            id = "school_hub_tile",
                            title = "School Hub",
                            subtitle = "Dasbor & Jadwal",
                            badge = "Sekolah",
                            accentHint = ShelfGlassBlue,
                            testTag = "library_school_hub_tile",
                            onClick = onOpenSchoolHub
                        ),
                        BookshelfItemUi(
                            id = "cornell_notes_tile",
                            title = "Catatan Cornell",
                            subtitle = "Cue • Notes • Summary",
                            badge = "Cornell",
                            accentHint = ShelfGlassAmber,
                            testTag = "library_cornell_tile",
                            onClick = onOpenCornellNotes
                        ),
                        BookshelfItemUi(
                            id = "smart_archive_tile",
                            title = "Arsip Belajar",
                            subtitle = "OCR Foto & PDF",
                            badge = "Arsip",
                            accentHint = ShelfGlassSage,
                            testTag = "library_learning_archive_tile",
                            onClick = onOpenLearningArchive
                        )
                    ),
                    onHeaderClick = onOpenSchoolHub
                )
            )
        }
    }

    if (pendingDeleteBook != null) {
        ConfirmDeleteDialog(
            title = "Hapus Buku dari Rak?",
            message = "Buku “${pendingDeleteBook!!.title}” akan dihapus dari pustakamu.",
            onConfirm = {
                onDeleteCuratedItem(pendingDeleteBook!!)
                pendingDeleteBook = null
                selectedBookDetail = null
            },
            onDismiss = { pendingDeleteBook = null }
        )
    }

    if (editingBook != null) {
        CuratedItemEditorDialog(
            kind = CuratedKinds.BOOK,
            existing = editingBook,
            onSave = { id, title, creator, notes, url, tag, unlockDate, uri, fav ->
                onSaveBook(id, title, creator, notes, tag, uri, fav)
                editingBook = null
                selectedBookDetail = null
            },
            onDismiss = { editingBook = null }
        )
    }

    if (selectedBookDetail != null) {
        val currentBook = savedBooks.firstOrNull { it.id == selectedBookDetail!!.id } ?: selectedBookDetail!!
        BookDetailBottomSheet(
            book = currentBook,
            onToggleFavorite = { onToggleCuratedFavorite(currentBook) },
            onEdit = {
                editingBook = currentBook
                selectedBookDetail = null
            },
            onDelete = { pendingDeleteBook = currentBook },
            onDismiss = { selectedBookDetail = null }
        )
    }

    if (showAddBookSheet) {
        AddBookBottomSheet(
            onSaveBook = { title, author, shelfGenre, status, notes, coverUri, isFavorite ->
                val composedTag = if (status.isNotBlank()) "$shelfGenre • $status" else shelfGenre
                onSaveBook(0L, title, author, notes, composedTag, coverUri, isFavorite)
                showAddBookSheet = false
            },
            onQuickAction = { actionKey ->
                showAddBookSheet = false
                when (actionKey) {
                    "JOURNAL" -> onOpenJournalEditor(0L)
                    "ARTICLE" -> onOpenWritingEditor(WritingTypes.ARTICLE, 0L)
                    "NOTE" -> onOpenWritingEditor(WritingTypes.NOTE, 0L)
                    "PHOTO" -> onOpenPhotoUpload()
                    "VIDEO" -> onOpenVideoUpload()
                    "SKETCH" -> onOpenSketchbook()
                    "COLLECTION" -> onOpenCollectionEditor(0L)
                    "PRODUCTIVITY" -> onOpenSection(LibrarySections.PRODUCTIVITY)
                    "BROWSER" -> onOpenBrowser("")
                }
            },
            onDismiss = { showAddBookSheet = false }
        )
    }

    if (showDirectorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showDirectorySheet = false },
            containerColor = uColors.cardSurface,
            contentColor = uColors.inkPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text("Semua Kategori Pustaka", style = MaterialTheme.typography.headlineMedium, color = uColors.inkPrimary)
                Spacer(Modifier.height(4.dp))
                Text("Ketuk salah satu ruang untuk membuka arsip lengkapnya.", style = MaterialTheme.typography.bodySmall, color = uColors.inkMuted)
                Spacer(Modifier.height(12.dp))
                categories.forEachIndexed { idx, cat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showDirectorySheet = false
                                onOpenSection(cat.section)
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(cat.accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(cat.icon, contentDescription = cat.title, tint = cat.accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.title, style = MaterialTheme.typography.titleMedium, color = uColors.inkPrimary)
                            Text("${cat.subtitle} • ${cat.count} item", style = MaterialTheme.typography.bodySmall, color = uColors.inkMuted)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = uColors.inkMuted)
                    }
                    if (idx < categories.lastIndex) {
                        HorizontalDivider(thickness = 0.5.dp, color = uColors.hairlineBorder)
                    }
                }
            }
        }
    }

    // Plaid textile background with adaptive theme scrim for clear legibility
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("library_screen")
    ) {
        Image(
            painter = painterResource(id = R.drawable.bg_library_plaid),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (uColors.isDark) {
                        Color(0xB8111622)
                    } else {
                        Color(0x2EF5F7FA)
                    }
                )
        )
        Column(modifier = Modifier.fillMaxSize()) {
            // Centered Header: "My Favourite" + huge serif "LIBRARY"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.78f else 0.82f),
                    border = BorderStroke(0.8.dp, uColors.hairlineBorder),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(44.dp)
                ) {
                    IconButton(
                        onClick = { showDirectorySheet = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("library_directory_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GridView,
                            contentDescription = "Semua kategori pustaka",
                            tint = uColors.inkPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = RoundedCornerShape(22.dp),
                    color = uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.76f else 0.78f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = if (uColors.isDark) 0.16f else 0.65f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "My Favourite",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                letterSpacing = 0.4.sp
                            ),
                            color = uColors.inkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "LIBRARY",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 33.sp,
                                lineHeight = 35.sp,
                                letterSpacing = 2.sp
                            ),
                            color = uColors.inkPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.78f else 0.82f),
                    border = BorderStroke(0.8.dp, uColors.hairlineBorder),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(44.dp)
                ) {
                    IconButton(
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("library_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (showSearch) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = if (showSearch) "Tutup pencarian" else "Cari di pustaka",
                            tint = uColors.inkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Quick pill bar for Spatial 3D Writing Gallery, Notes Dashboard & School Hub
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenSpatialGallery(LibrarySections.JOURNAL) }
                        .testTag("library_open_spatial_gallery"),
                    shape = RoundedCornerShape(50),
                    color = if (uColors.isDark) uColors.cardSurface else Color(0xFF282421),
                    border = BorderStroke(0.8.dp, if (uColors.isDark) uColors.hairlineBorder else Color.White.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ViewCarousel,
                            contentDescription = "Galeri Spasial 3D",
                            tint = uColors.primarySoft,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Galeri 3D",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = if (uColors.isDark) uColors.inkPrimary else Color.White
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenNotesDashboard() }
                        .testTag("library_open_notes_dashboard"),
                    shape = RoundedCornerShape(50),
                    color = if (uColors.isDark) uColors.primary.copy(alpha = 0.28f) else Color(0xEEFFFFFF),
                    border = BorderStroke(0.8.dp, if (uColors.isDark) uColors.primary else Color(0xFF8AA8C7))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = "Dasbor Catatan",
                            tint = if (uColors.isDark) uColors.primarySoft else Color(0xFF2B4C73),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Catatan",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (uColors.isDark) uColors.inkPrimary else Color(0xFF213C5E)
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenSchoolHub() }
                        .testTag("library_open_school_hub"),
                    shape = RoundedCornerShape(50),
                    color = SlateSea,
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = "School Hub",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Sekolah",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color.White
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari buku, jurnal, artikel, foto, atau markah...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = InkMuted) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Bersihkan", tint = InkMuted)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("library_search_input"),
                    colors = universeTextFieldColors()
                )
            }

            if (showSearch && searchQuery.isNotBlank()) {
                val q = searchQuery.trim().lowercase()
                val matchedBooks = savedBooks.filter {
                    it.title.lowercase().contains(q) || it.creatorOrSubtitle.lowercase().contains(q) || it.statusOrTag.lowercase().contains(q)
                }
                val matchedJournals = state.journals.filter {
                    val plain = RichTextCodec.toPlainText(it.body).lowercase()
                    it.title.lowercase().contains(q) || plain.contains(q) || it.tags.lowercase().contains(q)
                }
                val matchedWritings = (state.articles + state.notes).filter {
                    val plain = RichTextCodec.toPlainText(it.body).lowercase()
                    it.title.lowercase().contains(q) || plain.contains(q) || it.category.lowercase().contains(q)
                }
                val matchedMedia = (state.photos + state.videos).filter {
                    it.title.lowercase().contains(q) || it.description.lowercase().contains(q) || it.tags.lowercase().contains(q)
                }
                val matchedExplore = ExploreCatalog.allTopics.filter {
                    it.title.lowercase().contains(q) || it.category.lowercase().contains(q) || it.subtitle.lowercase().contains(q)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (matchedBooks.isEmpty() && matchedJournals.isEmpty() && matchedWritings.isEmpty() && matchedMedia.isEmpty() && matchedExplore.isEmpty()) {
                        item {
                            EmptyUniverseState(
                                icon = Icons.Outlined.SearchOff,
                                title = "Tidak ada hasil untuk “$searchQuery”",
                                description = "Coba kata kunci lain atau tambahkan buku baru ke rakmu."
                            )
                        }
                    } else {
                        items(matchedBooks, key = { "sb_${it.id}" }) { b ->
                            EditorialCard(onClick = { onOpenBook("user_${b.id}") }) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.width(46.dp).height(66.dp).clip(RoundedCornerShape(4.dp))) {
                                        if (b.imagePath.isNotBlank() && File(b.imagePath).exists()) {
                                            LocalFileImage(path = b.imagePath, contentDescription = b.title, modifier = Modifier.fillMaxSize())
                                        } else {
                                            BookCoverVisual(title = b.title, subtitle = b.creatorOrSubtitle, modifier = Modifier.fillMaxSize())
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                         Text("BUKU • ${b.statusOrTag.uppercase()}", style = MaterialTheme.typography.labelSmall, color = uColors.primary)
                                         Text(b.title, style = MaterialTheme.typography.titleMedium, color = uColors.inkPrimary)
                                         if (b.creatorOrSubtitle.isNotBlank()) {
                                             Text(b.creatorOrSubtitle, style = MaterialTheme.typography.bodySmall, color = uColors.inkSecondary)
                                         }
                                     }
                                 }
                            }
                        }
                        items(matchedJournals, key = { "j_${it.id}" }) { entry ->
                            JournalSummaryCard(entry = entry, onClick = { onOpenJournalDetail(entry.id) })
                        }
                        items(matchedWritings, key = { "w_${it.id}" }) { w ->
                            EditorialCard(onClick = { onOpenArticleReader(w.id) }) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = if (w.type == WritingTypes.ARTICLE) "ARTIKEL" else "CATATAN",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = uColors.primary
                                    )
                                    Text(w.title, style = MaterialTheme.typography.headlineMedium, color = uColors.inkPrimary)
                                    Text(
                                        RichTextCodec.toPlainText(w.body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = uColors.inkSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        items(matchedMedia, key = { "m_${it.id}" }) { m ->
                            EditorialCard(onClick = { onOpenMediaDetail(m.id) }) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    LocalFileImage(
                                        path = if (m.type == MediaTypes.VIDEO && m.thumbnailPath.isNotBlank()) m.thumbnailPath else m.filePath,
                                        contentDescription = m.title,
                                        modifier = Modifier.size(54.dp).clip(MaterialTheme.shapes.small)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(if (m.type == MediaTypes.VIDEO) "VIDEO" else "FOTO", style = MaterialTheme.typography.labelSmall, color = uColors.primary)
                                        Text(m.title, style = MaterialTheme.typography.titleMedium, color = uColors.inkPrimary)
                                    }
                                }
                            }
                        }
                        items(matchedExplore, key = { "ex_${it.id}" }) { ex ->
                            EditorialCard(
                                onClick = {
                                    if (ex.universe == "LITERARY" || ex.chapters.isNotEmpty()) {
                                        onOpenBook("topic_${ex.id}")
                                    } else {
                                        onOpenExploreTopic(ex.id)
                                    }
                                }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("BACAAN SEMESTA • ${ex.category.uppercase()}", style = MaterialTheme.typography.labelSmall, color = SlateSea)
                                    Text(ex.title, style = MaterialTheme.typography.titleMedium, color = uColors.inkPrimary)
                                    Text(ex.subtitle, style = MaterialTheme.typography.bodySmall, color = uColors.inkSecondary, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            } else {
                val wallListState = rememberLazyListState()
                var previousSavedBookCount by remember { mutableIntStateOf(savedBooks.size) }
                LaunchedEffect(savedBooks.size) {
                    if (savedBooks.size > previousSavedBookCount) {
                        wallListState.scrollToItem(0)
                    }
                    previousSavedBookCount = savedBooks.size
                }
                LazyColumn(
                    state = wallListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("library_shelves_list"),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp)
                ) {
                    items(
                        items = shelves,
                        key = { it.id },
                        contentType = { "shelf" }
                    ) { shelf ->
                        GlassBookshelfSection(shelf = shelf)
                    }
                }
            }
        }

        // Bottom Studio Mist Fade + Floating Pill "Tambah Buku" Button
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(92.dp)
                .background(
                    Brush.verticalGradient(
                        colors = if (uColors.isDark) {
                            listOf(
                                Color.Transparent,
                                Color(0xC8141A26),
                                Color(0xF0141A26)
                            )
                        } else {
                            listOf(
                                Color.Transparent,
                                Color(0xC0DFE7F0),
                                Color(0xE8D8E2EE)
                            )
                        }
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Button(
                onClick = { showAddBookSheet = true },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uColors.isDark) uColors.primary else Color(0xFF141414),
                    contentColor = if (uColors.isDark) MaterialTheme.colorScheme.onPrimary else Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 8.dp,
                    pressedElevation = 3.dp
                ),
                contentPadding = PaddingValues(horizontal = 26.dp, vertical = 13.dp),
                modifier = Modifier.testTag("library_add_books_button")
            ) {
                Text(
                    text = "Tambah Buku",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                )
            }
        }

        // Tactile 3D Book-Flip Opening Transition Overlay
        openingPreview?.let { (previewItem, bookKey) ->
            BookFlipOpeningOverlay(
                bookKey = bookKey,
                item = previewItem,
                onAnimationFinished = {
                    openingPreview = null
                    onOpenBook(bookKey)
                }
            )
        }
    }
}

@Composable
private fun BookFlipOpeningOverlay(
    bookKey: String,
    item: BookshelfItemUi,
    onAnimationFinished: () -> Unit
) {
    val currentOnFinished by rememberUpdatedState(onAnimationFinished)
    val flipRotation = remember(bookKey) { Animatable(0f) }
    val scale = remember(bookKey) { Animatable(0.88f) }
    val scrimAlpha = remember(bookKey) { Animatable(0f) }

    LaunchedEffect(bookKey) {
        launch { scrimAlpha.animateTo(0.32f, tween(150)) }
        launch { scale.animateTo(1.10f, tween(180, easing = FastOutSlowInEasing)) }
        flipRotation.animateTo(-78f, tween(190, easing = FastOutSlowInEasing))
        currentOnFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha.value)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(136.dp)
                .height(198.dp)
                .graphicsLayer {
                    rotationY = flipRotation.value
                    scaleX = scale.value
                    scaleY = scale.value
                    cameraDistance = 14f * density
                    transformOrigin = TransformOrigin(0.08f, 0.5f)
                }
                .shadow(18.dp, RoundedCornerShape(6.dp))
                .clip(RoundedCornerShape(6.dp))
        ) {
            if (item.imagePath.isNotBlank() && File(item.imagePath).exists()) {
                LocalFileImage(
                    path = item.imagePath,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                BookCoverVisual(
                    title = item.title,
                    subtitle = item.subtitle,
                    badge = item.badge,
                    accentOverride = item.accentHint,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun LibrarySectionScreen(
    section: String,
    state: UniverseUiState,
    onOpenJournalEditor: (Long) -> Unit,
    onOpenJournalDetail: (Long) -> Unit,
    onOpenPhotoUpload: () -> Unit,
    onOpenVideoUpload: () -> Unit,
    onOpenMediaDetail: (Long) -> Unit,
    onOpenWritingEditor: (String, Long) -> Unit,
    onOpenArticleReader: (Long) -> Unit,
    onOpenCollectionEditor: (Long) -> Unit,
    onOpenCollectionDetail: (Long) -> Unit,
    onOpenSketchbook: () -> Unit,
    onDeleteSketch: (SketchEntity) -> Unit,
    onSaveTimelineEvent: (Long, String, String, Long, String, Uri?) -> Unit,
    onDeleteTimelineEvent: (TimelineEventEntity) -> Unit,
    onSaveCuratedItem: (Long, String, String, String, String, String, String, Long, Uri?, Boolean) -> Unit,
    onToggleCuratedFavorite: (CuratedItemEntity) -> Unit,
    onDeleteCuratedItem: (CuratedItemEntity) -> Unit,
    onOpenBrowser: (String) -> Unit,
    onToggleBookmarkFavorite: (WebBookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onBack: () -> Unit,
    onToggleJournalFavorite: (JournalEntryEntity) -> Unit = {},
    onDeleteJournal: (Long) -> Unit = {},
    onToggleWritingFavorite: (WritingEntryEntity) -> Unit = {},
    onDeleteWriting: (WritingEntryEntity) -> Unit = {},
    onQuickSaveJournal: (id: Long, title: String, body: String, dateMillis: Long, mood: String, tags: String, isFavorite: Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onQuickSaveWriting: (id: Long, type: String, title: String, subtitle: String, body: String, category: String, isFavorite: Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onToggleMediaFavorite: (MediaItemEntity) -> Unit = {},
    onUpdateMediaMetadata: (MediaItemEntity, String, String, String, Long?, Boolean, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteMedia: (MediaItemEntity) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current

    if (section == LibrarySections.JOURNAL ||
        section == LibrarySections.ARTICLES ||
        section == LibrarySections.NOTES
    ) {
        SpatialWritingGalleryScreen(
            initialSection = section,
            state = state,
            onOpenJournalEditor = onOpenJournalEditor,
            onOpenJournalDetail = onOpenJournalDetail,
            onToggleJournalFavorite = onToggleJournalFavorite,
            onDeleteJournal = onDeleteJournal,
            onOpenWritingEditor = onOpenWritingEditor,
            onOpenArticleReader = onOpenArticleReader,
            onToggleWritingFavorite = onToggleWritingFavorite,
            onDeleteWriting = onDeleteWriting,
            onBack = onBack,
            onQuickSaveJournal = onQuickSaveJournal,
            onQuickSaveWriting = onQuickSaveWriting
        )
        return
    }

    var filterFavoritesOnly by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var showGridMode by remember(section) { mutableStateOf(section == LibrarySections.PHOTOS) }
    var photoOrientationFilter by remember(section) { mutableIntStateOf(0) } // 0=Semua, 1=Landscape, 2=Portrait
    var editingMediaItem by remember { mutableStateOf<MediaItemEntity?>(null) }
    var pendingDeleteMediaItem by remember { mutableStateOf<MediaItemEntity?>(null) }
    var showCuratedEditor by remember { mutableStateOf(false) }
    var editingCurated by remember { mutableStateOf<CuratedItemEntity?>(null) }
    var showTimelineEditor by remember { mutableStateOf(false) }
    var editingTimeline by remember { mutableStateOf<TimelineEventEntity?>(null) }
    var pendingDeleteSketch by remember { mutableStateOf<SketchEntity?>(null) }
    var pendingDeleteTimeline by remember { mutableStateOf<TimelineEventEntity?>(null) }
    var pendingDeleteCurated by remember { mutableStateOf<CuratedItemEntity?>(null) }

    val sectionMeta = remember(section) { sectionTitleAndKind(section) }

    if (pendingDeleteSketch != null) {
        ConfirmDeleteDialog(
            title = "Hapus Sketsa?",
            message = "Sketsa “${pendingDeleteSketch!!.title}” akan dihapus permanen.",
            onConfirm = {
                onDeleteSketch(pendingDeleteSketch!!)
                pendingDeleteSketch = null
            },
            onDismiss = { pendingDeleteSketch = null }
        )
    }
    if (pendingDeleteTimeline != null) {
        ConfirmDeleteDialog(
            title = "Hapus Momen Linimasa?",
            message = "Momen “${pendingDeleteTimeline!!.title}” akan dihapus.",
            onConfirm = {
                onDeleteTimelineEvent(pendingDeleteTimeline!!)
                pendingDeleteTimeline = null
            },
            onDismiss = { pendingDeleteTimeline = null }
        )
    }
    if (pendingDeleteCurated != null) {
        ConfirmDeleteDialog(
            title = "Hapus Item?",
            message = "“${pendingDeleteCurated!!.title}” akan dihapus.",
            onConfirm = {
                onDeleteCuratedItem(pendingDeleteCurated!!)
                pendingDeleteCurated = null
            },
            onDismiss = { pendingDeleteCurated = null }
        )
    }

    if (showTimelineEditor) {
        TimelineEditorDialog(
            existing = editingTimeline,
            onSave = { id, title, desc, dateMillis, cat, uri ->
                onSaveTimelineEvent(id, title, desc, dateMillis, cat, uri)
                showTimelineEditor = false
                editingTimeline = null
            },
            onDismiss = {
                showTimelineEditor = false
                editingTimeline = null
            }
        )
    }

    if (showCuratedEditor && sectionMeta.curatedKind != null) {
        CuratedItemEditorDialog(
            kind = sectionMeta.curatedKind,
            existing = editingCurated,
            onSave = { id, title, creator, notes, url, tag, unlockDate, uri, fav ->
                onSaveCuratedItem(id, sectionMeta.curatedKind, title, creator, notes, url, tag, unlockDate, uri, fav)
                showCuratedEditor = false
                editingCurated = null
            },
            onDismiss = {
                showCuratedEditor = false
                editingCurated = null
            }
        )
    }

    if (pendingDeleteMediaItem != null) {
        val target = pendingDeleteMediaItem!!
        ConfirmDeleteDialog(
            title = "Hapus Media?",
            message = "Berkas “${target.title}” akan dihapus dari arsip dan penyimpanan internal perangkat.",
            onConfirm = {
                pendingDeleteMediaItem = null
                onDeleteMedia(target)
            },
            onDismiss = { pendingDeleteMediaItem = null }
        )
    }

    if (editingMediaItem != null) {
        val target = editingMediaItem!!
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editDesc by remember(target.id) { mutableStateOf(target.description) }
        var editTags by remember(target.id) { mutableStateOf(target.tags) }
        var editCollectionId by remember(target.id) { mutableStateOf(target.collectionId) }
        var editOrientation by remember(target.id) {
            mutableStateOf(resolvePhotoOrientationTag(target))
        }

        AlertDialog(
            onDismissRequest = { editingMediaItem = null },
            containerColor = uColors.cardSurfaceSolid,
            titleContentColor = uColors.inkPrimary,
            title = {
                Text(if (target.type == MediaTypes.VIDEO) "Sunting Detail Video" else "Sunting Detail Foto")
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Judul") },
                        singleLine = true,
                        colors = universeTextFieldColors()
                    )
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text("Deskripsi") },
                        minLines = 2,
                        colors = universeTextFieldColors()
                    )
                    OutlinedTextField(
                        value = editTags,
                        onValueChange = { editTags = it },
                        label = { Text("Tag (pisahkan koma)") },
                        singleLine = true,
                        colors = universeTextFieldColors()
                    )
                    if (target.type != MediaTypes.VIDEO) {
                        PhotoOrientationSelector(
                            selectedOrientation = editOrientation,
                            helperText = "Pilih kelompok tata letak foto.",
                            onSelect = { editOrientation = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMediaMetadata(
                            target,
                            editTitle,
                            editDesc,
                            editTags,
                            editCollectionId,
                            target.isFavorite,
                            if (target.type == MediaTypes.VIDEO) PhotoOrientations.AUTO else editOrientation
                        )
                        editingMediaItem = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = uColors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingMediaItem = null }) {
                    Text("Batal", color = uColors.inkSecondary)
                }
            }
        )
    }

    // Launch immersive 3D Flipbook directly when opening Photo or Video archive!
    if ((section == LibrarySections.PHOTOS || section == LibrarySections.VIDEOS) && !showGridMode) {
        val archiveItems = if (section == LibrarySections.PHOTOS) state.photos else state.videos
        if (archiveItems.isNotEmpty()) {
            MediaArchiveFlipbookExperience(
                items = archiveItems,
                collections = state.collections,
                archiveTitle = sectionMeta.title,
                startInCoverMode = true,
                onToggleFavorite = onToggleMediaFavorite,
                onEditItem = { editingMediaItem = it },
                onRequestDeleteItem = { pendingDeleteMediaItem = it },
                onAddNewMedia = {
                    if (section == LibrarySections.PHOTOS) onOpenPhotoUpload() else onOpenVideoUpload()
                },
                onSwitchToGrid = { showGridMode = true },
                onBack = onBack
            )
            return
        }
    }

    val bg = if (section == LibrarySections.SKETCHBOOK && !uColors.isDark) PaperShelfStone else uColors.bg

    UniverseBackdrop(backgroundColor = bg) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                EditorialTopBar(
                    title = sectionMeta.title,
                    subtitle = if (section == LibrarySections.SKETCHBOOK) "${state.sketches.size} halaman" else "Pustaka Pribadi",
                    onBack = onBack,
                    actions = {
                        if (section == LibrarySections.PHOTOS || section == LibrarySections.VIDEOS) {
                            IconButton(onClick = { showGridMode = false }) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoStories,
                                    contentDescription = "Tampilan Buku 3D",
                                    tint = uColors.primary
                                )
                            }
                        }
                        IconButton(onClick = { filterFavoritesOnly = !filterFavoritesOnly }) {
                            Icon(
                                imageVector = if (filterFavoritesOnly) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Filter favorit",
                                tint = if (filterFavoritesOnly) uColors.primary else uColors.inkMuted
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        when (section) {
                            LibrarySections.PHOTOS -> onOpenPhotoUpload()
                            LibrarySections.VIDEOS -> onOpenVideoUpload()
                            LibrarySections.JOURNAL -> onOpenJournalEditor(0L)
                            LibrarySections.ARTICLES -> onOpenWritingEditor(WritingTypes.ARTICLE, 0L)
                            LibrarySections.NOTES -> onOpenWritingEditor(WritingTypes.NOTE, 0L)
                            LibrarySections.COLLECTIONS -> onOpenCollectionEditor(0L)
                            LibrarySections.SKETCHBOOK -> onOpenSketchbook()
                            LibrarySections.TIMELINE -> {
                                editingTimeline = null
                                showTimelineEditor = true
                            }
                            LibrarySections.BOOKMARKS -> onOpenBrowser("")
                            else -> {
                                editingCurated = null
                                showCuratedEditor = true
                            }
                        }
                    },
                    shape = CircleShape,
                    containerColor = if (section == LibrarySections.SKETCHBOOK) SketchTrayDark else uColors.primary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("section_add_fab")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah item")
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Cari di ${sectionMeta.title}...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = uColors.inkMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                        colors = universeTextFieldColors()
                    )
                }

                val q = search.trim().lowercase()

                when (section) {
                    LibrarySections.PHOTOS -> {
                        val basePhotos = state.photos.filter {
                            (!filterFavoritesOnly || it.isFavorite) &&
                                (q.isBlank() || it.title.lowercase().contains(q) || it.tags.lowercase().contains(q))
                        }
                        val landscapePhotos = remember(basePhotos) {
                            basePhotos.filter { resolvePhotoOrientation(it) == MediaOrientation.LANDSCAPE }
                        }
                        val portraitPhotos = remember(basePhotos) {
                            basePhotos.filter { resolvePhotoOrientation(it) != MediaOrientation.LANDSCAPE }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 4.dp)
                                .testTag("photo_orientation_filter_row"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UniverseTagChip(
                                label = "Semua (${basePhotos.size})",
                                selected = photoOrientationFilter == 0,
                                onClick = { photoOrientationFilter = 0 },
                                modifier = Modifier.testTag("photo_filter_all")
                            )
                            UniverseTagChip(
                                label = "Landscape (${landscapePhotos.size})",
                                selected = photoOrientationFilter == 1,
                                onClick = { photoOrientationFilter = 1 },
                                modifier = Modifier.testTag("photo_filter_landscape")
                            )
                            UniverseTagChip(
                                label = "Portrait (${portraitPhotos.size})",
                                selected = photoOrientationFilter == 2,
                                onClick = { photoOrientationFilter = 2 },
                                modifier = Modifier.testTag("photo_filter_portrait")
                            )
                        }

                        val showLandscapeGroup = (photoOrientationFilter == 0 || photoOrientationFilter == 1) && landscapePhotos.isNotEmpty()
                        val showPortraitGroup = (photoOrientationFilter == 0 || photoOrientationFilter == 2) && portraitPhotos.isNotEmpty()

                        if (!showLandscapeGroup && !showPortraitGroup) {
                            val emptyTitle = when (photoOrientationFilter) {
                                1 -> "Belum ada foto Landscape"
                                2 -> "Belum ada foto Portrait"
                                else -> "Belum ada arsip foto"
                            }
                            EmptyUniverseState(
                                icon = Icons.Outlined.PhotoLibrary,
                                title = emptyTitle,
                                description = "Ketuk tombol + untuk mengimpor foto dan pilih orientasi Portrait atau Landscape.",
                                actionText = "Tambah Foto",
                                onAction = onOpenPhotoUpload
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.testTag("photo_archive_grouped_grid")
                            ) {
                                if (showLandscapeGroup) {
                                    item(
                                        key = "header_landscape",
                                        span = { GridItemSpan(maxLineSpan) }
                                    ) {
                                        PhotoGroupSectionHeader(
                                            icon = Icons.Outlined.CropLandscape,
                                            title = "Foto Landscape",
                                            count = landscapePhotos.size,
                                            modifier = Modifier.testTag("photo_group_landscape_header")
                                        )
                                    }
                                    items(
                                        items = landscapePhotos,
                                        key = { "landscape_${it.id}" },
                                        span = { GridItemSpan(maxLineSpan) }
                                    ) { item ->
                                        val imgDim = rememberImageDimensionInfo(item.filePath)
                                        val landscapeAspect = imgDim?.aspectRatio?.takeIf { it > 1.15f }?.coerceIn(1.35f, 1.90f) ?: (16f / 9f)
                                        PhotoArchiveGridCard(
                                            item = item,
                                            orientationLabel = "LANDSCAPE",
                                            aspectRatio = landscapeAspect,
                                            onClick = { onOpenMediaDetail(item.id) },
                                            onToggleFavorite = { onToggleMediaFavorite(item) },
                                            modifier = Modifier.testTag("photo_grid_landscape_${item.id}")
                                        )
                                    }
                                }

                                if (showPortraitGroup) {
                                    item(
                                        key = "header_portrait",
                                        span = { GridItemSpan(maxLineSpan) }
                                    ) {
                                        PhotoGroupSectionHeader(
                                            icon = Icons.Outlined.CropPortrait,
                                            title = "Foto Portrait",
                                            count = portraitPhotos.size,
                                            modifier = Modifier
                                                .padding(top = if (showLandscapeGroup) 8.dp else 0.dp)
                                                .testTag("photo_group_portrait_header")
                                        )
                                    }
                                    items(
                                        items = portraitPhotos,
                                        key = { "portrait_${it.id}" },
                                        span = { GridItemSpan(1) }
                                    ) { item ->
                                        PhotoArchiveGridCard(
                                            item = item,
                                            orientationLabel = "PORTRAIT",
                                            aspectRatio = 0.75f,
                                            onClick = { onOpenMediaDetail(item.id) },
                                            onToggleFavorite = { onToggleMediaFavorite(item) },
                                            modifier = Modifier.testTag("photo_grid_portrait_${item.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LibrarySections.VIDEOS -> {
                        val list = state.videos.filter {
                            (!filterFavoritesOnly || it.isFavorite) &&
                                (q.isBlank() || it.title.lowercase().contains(q) || it.tags.lowercase().contains(q))
                        }
                        if (list.isEmpty()) {
                            EmptyUniverseState(
                                icon = Icons.Outlined.VideoLibrary,
                                title = "Belum ada ${sectionMeta.title.lowercase()}",
                                description = "Ketuk tombol + untuk mengimpor video ke penyimpanan internal permanen.",
                                actionText = "Tambah Sekarang",
                                onAction = onOpenVideoUpload
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(
                                    items = list,
                                    key = { it.id },
                                    span = { GridItemSpan(maxLineSpan) }
                                ) { item ->
                                    val previewPath = if (item.thumbnailPath.isNotBlank()) item.thumbnailPath else item.filePath
                                    val vidDim = rememberVideoDimensionInfo(item.filePath)
                                    val tileAspect = (vidDim?.aspectRatio ?: (16f / 9f)).coerceIn(1.25f, 2.0f)
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(tileAspect)
                                            .clickable { onOpenMediaDetail(item.id) },
                                        shape = RoundedCornerShape(uColors.cardCorner),
                                        color = uColors.cardSurface,
                                        border = BorderStroke(1.dp, uColors.hairlineBorder)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            LocalFileImage(
                                                path = previewPath,
                                                contentDescription = item.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(Color.Transparent, Color(0xBA091822))
                                                        )
                                                    )
                                            )
                                            Surface(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp),
                                                shape = RoundedCornerShape(50),
                                                color = Color.Black.copy(alpha = 0.56f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.PlayArrow,
                                                        contentDescription = "Video",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    vidDim?.let {
                                                        Text(
                                                            text = it.formattedDuration,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color(0xFFFDFBF7),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LibrarySections.JOURNAL -> {
                        val list = state.journals.filter {
                            (!filterFavoritesOnly || it.isFavorite) &&
                                (q.isBlank() || it.title.lowercase().contains(q) || it.body.lowercase().contains(q) || it.tags.lowercase().contains(q))
                        }
                        if (list.isEmpty()) {
                            EmptyUniverseState(
                                icon = Icons.Outlined.Book,
                                title = "Belum ada entri jurnal",
                                description = "Catat pikiran dan pengalamanmu agar tersimpan aman selamanya di perangkat.",
                                actionText = "Buat Jurnal",
                                onAction = { onOpenJournalEditor(0L) }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(list, key = { it.id }) { entry ->
                                    JournalSummaryCard(entry = entry, onClick = { onOpenJournalDetail(entry.id) })
                                }
                            }
                        }
                    }

                    LibrarySections.ARTICLES, LibrarySections.NOTES -> {
                        val source = if (section == LibrarySections.ARTICLES) state.articles else state.notes
                        val list = source.filter {
                            (!filterFavoritesOnly || it.isFavorite) &&
                                (q.isBlank() || it.title.lowercase().contains(q) || it.body.lowercase().contains(q) || it.category.lowercase().contains(q))
                        }
                        if (list.isEmpty()) {
                            EmptyUniverseState(
                                icon = Icons.Outlined.Article,
                                title = "Belum ada ${sectionMeta.title.lowercase()}",
                                description = "Mulai menulis catatan atau esai panjang di ruang baca editorial yang tenang.",
                                actionText = "Tulis Sekarang",
                                onAction = {
                                    onOpenWritingEditor(
                                        if (section == LibrarySections.ARTICLES) WritingTypes.ARTICLE else WritingTypes.NOTE,
                                        0L
                                    )
                                }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(list, key = { it.id }) { w ->
                                    EditorialCard(onClick = { onOpenArticleReader(w.id) }) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = w.title,
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    color = uColors.inkPrimary,
                                                    modifier = Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Icon(
                                                    imageVector = if (w.isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                                    contentDescription = "Tandai",
                                                    tint = if (w.isFavorite) uColors.primary else uColors.inkMuted,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            if (w.subtitle.isNotBlank()) {
                                                Spacer(Modifier.height(2.dp))
                                                Text(w.subtitle, style = MaterialTheme.typography.bodySmall, color = uColors.inkSecondary)
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                w.body,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = uColors.inkSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(10.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = w.category.ifBlank { sectionMeta.title },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = uColors.primary
                                                )
                                                Text(
                                                    text = formatShortDate(w.updatedAt),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = uColors.inkMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LibrarySections.COLLECTIONS -> {
                        val list = state.collections.filter {
                            (!filterFavoritesOnly || it.isFavorite) &&
                                (q.isBlank() || it.title.lowercase().contains(q) || it.description.lowercase().contains(q))
                        }
                        if (list.isEmpty()) {
                            EmptyUniverseState(
                                icon = Icons.Outlined.CollectionsBookmark,
                                title = "Belum ada koleksi",
                                description = "Buat koleksi bertema untuk menata foto, video, jurnal, dan artikel.",
                                actionText = "Tambah Koleksi",
                                onAction = { onOpenCollectionEditor(0L) }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(list, key = { it.id }) { col ->
                                    EditorialCard(onClick = { onOpenCollectionDetail(col.id) }) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            LocalFileImage(
                                                path = col.coverImagePath,
                                                contentDescription = col.title,
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .clip(MaterialTheme.shapes.small)
                                            )
                                            Spacer(Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(col.title, style = MaterialTheme.typography.headlineMedium, color = uColors.inkPrimary)
                                                if (col.description.isNotBlank()) {
                                                    Text(
                                                        col.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = uColors.inkSecondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = uColors.inkMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LibrarySections.SKETCHBOOK -> {
                        val list = state.sketches.filter {
                            (!filterFavoritesOnly || it.isFavorite) &&
                                (q.isBlank() || it.title.lowercase().contains(q) || it.note.lowercase().contains(q))
                        }
                        if (list.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Reference 4 tactile notebook covers shelf
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                        .padding(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(0.8f)
                                            .fillMaxHeight(0.85f)
                                            .shadow(4.dp, RoundedCornerShape(8.dp))
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF284B73))
                                            .clickable { onOpenSketchbook() }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .fillMaxHeight()
                                            .shadow(8.dp, RoundedCornerShape(10.dp))
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFF2BC2B))
                                            .clickable { onOpenSketchbook() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Outlined.Brush, contentDescription = null, tint = InkCharcoal, modifier = Modifier.size(28.dp))
                                            Spacer(Modifier.height(6.dp))
                                            Text("Mulai Sketsa", style = MaterialTheme.typography.labelLarge, color = InkCharcoal)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(0.8f)
                                            .fillMaxHeight(0.85f)
                                            .shadow(4.dp, RoundedCornerShape(8.dp))
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFFD64B34))
                                            .clickable { onOpenSketchbook() }
                                    )
                                }
                                EmptyUniverseState(
                                    icon = Icons.Outlined.Brush,
                                    title = "Buku sketsa masih kosong",
                                    description = "Buka kanvas kertas Paper Tools untuk menggambar dengan pensil, kuas, dan spidol.",
                                    actionText = "Buka Kanvas Kertas",
                                    onAction = onOpenSketchbook
                                )
                            }
                        } else {
                            // Reference 4 Paper Tools stacked rounded white pages
                            LazyColumn(
                                contentPadding = PaddingValues(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(list, key = { it.id }) { sketch ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .shadow(3.dp, RoundedCornerShape(16.dp)),
                                        shape = RoundedCornerShape(16.dp),
                                        color = SketchPaperWhite,
                                        border = BorderStroke(1.dp, HairlineBorder)
                                    ) {
                                        Column {
                                            Box {
                                                LocalFileImage(
                                                    path = sketch.imagePath,
                                                    contentDescription = sketch.title,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(190.dp)
                                                )
                                                IconButton(
                                                    onClick = { pendingDeleteSketch = sketch },
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                        .background(PaperCardSurface.copy(alpha = 0.9f))
                                                ) {
                                                    Icon(Icons.Outlined.Delete, contentDescription = "Hapus sketsa", tint = InkError, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(sketch.title, style = MaterialTheme.typography.titleMedium, color = InkCharcoal)
                                                    if (sketch.note.isNotBlank()) {
                                                        Text(sketch.note, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                                    }
                                                }
                                                Text(
                                                    text = formatShortDate(sketch.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = InkMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LibrarySections.TIMELINE -> {
                        val list = state.timelineEvents.filter {
                            q.isBlank() || it.title.lowercase().contains(q) || it.description.lowercase().contains(q)
                        }
                        if (list.isEmpty()) {
                            EmptyUniverseState(
                                icon = Icons.Outlined.Timeline,
                                title = "Linimasa pribadi masih kosong",
                                description = "Catat tonggak kenangan hidupmu secara kronologis.",
                                actionText = "Tambah Momen",
                                onAction = {
                                    editingTimeline = null
                                    showTimelineEditor = true
                                }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(list, key = { it.id }) { ev ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(top = 8.dp, end = 12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(uColors.primary)
                                            )
                                        }
                                        EditorialCard(
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                editingTimeline = ev
                                                showTimelineEditor = true
                                            }
                                        ) {
                                            Column(modifier = Modifier.padding(16.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = formatFullDate(ev.eventDateMillis).uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = uColors.primary
                                                    )
                                                    IconButton(
                                                        onClick = { pendingDeleteTimeline = ev },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = InkError, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                Text(ev.title, style = MaterialTheme.typography.headlineMedium, color = uColors.inkPrimary)
                                                if (ev.description.isNotBlank()) {
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(ev.description, style = MaterialTheme.typography.bodyMedium, color = uColors.inkSecondary)
                                                }
                                                if (ev.imagePath.isNotBlank() && File(ev.imagePath).exists()) {
                                                    Spacer(Modifier.height(10.dp))
                                                    LocalFileImage(
                                                        path = ev.imagePath,
                                                        contentDescription = ev.title,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(140.dp)
                                                            .clip(MaterialTheme.shapes.small)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LibrarySections.BOOKMARKS -> {
                        val list = state.webBookmarks.filter {
                            (!filterFavoritesOnly || it.isFavorite) &&
                                (q.isBlank() || it.title.lowercase().contains(q) || it.url.lowercase().contains(q) || it.category.lowercase().contains(q))
                        }
                        if (list.isEmpty()) {
                            EmptyUniverseState(
                                icon = Icons.Outlined.Public,
                                title = "Belum ada markah web",
                                description = "Buka Browser Pengetahuan untuk menelusuri referensi internet dan menyimpan tautan penting.",
                                actionText = "Buka Browser Pengetahuan",
                                onAction = { onOpenBrowser("") }
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(list, key = { it.id }) { bm ->
                                    EditorialCard(onClick = { onOpenBrowser(bm.url) }) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = bm.category.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = uColors.primary
                                                )
                                                Text(
                                                    text = bm.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = uColors.inkPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = bm.url,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = uColors.inkMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(onClick = { onToggleBookmarkFavorite(bm) }) {
                                                Icon(
                                                    imageVector = if (bm.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                    contentDescription = "Favorit",
                                                    tint = if (bm.isFavorite) uColors.primary else uColors.inkMuted
                                                )
                                            }
                                            IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                                Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = InkError)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val kind = sectionMeta.curatedKind ?: CuratedKinds.BOOK
                        val list = state.curatedItems.filter {
                            it.kind == kind &&
                                (!filterFavoritesOnly || it.isFavorite) &&
                                (q.isBlank() || it.title.lowercase().contains(q) || it.creatorOrSubtitle.lowercase().contains(q) || it.notes.lowercase().contains(q))
                        }
                        if (list.isEmpty()) {
                            EmptyUniverseState(
                                icon = Icons.Outlined.AutoAwesome,
                                title = "Belum ada entri di ${sectionMeta.title}",
                                description = sectionMeta.emptyHint,
                                actionText = "Tambahkan",
                                onAction = {
                                    editingCurated = null
                                    showCuratedEditor = true
                                }
                            )
                        } else {
                            val context = LocalContext.current
                            LazyColumn(
                                contentPadding = PaddingValues(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(list, key = { it.id }) { item ->
                                    EditorialCard(
                                        onClick = {
                                            editingCurated = item
                                            showCuratedEditor = true
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            if (item.imagePath.isNotBlank() && File(item.imagePath).exists()) {
                                                LocalFileImage(
                                                    path = item.imagePath,
                                                    contentDescription = item.title,
                                                    modifier = Modifier
                                                        .width(68.dp)
                                                        .height(96.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                )
                                                Spacer(Modifier.width(14.dp))
                                            } else if (kind == CuratedKinds.BOOK) {
                                                BookCoverVisual(
                                                    title = item.title,
                                                    subtitle = item.creatorOrSubtitle,
                                                    badge = item.statusOrTag.substringBefore("•").trim(),
                                                    modifier = Modifier
                                                        .width(68.dp)
                                                        .height(96.dp)
                                                        .shadow(3.dp, RoundedCornerShape(4.dp))
                                                        .clip(RoundedCornerShape(4.dp))
                                                )
                                                Spacer(Modifier.width(14.dp))
                                            }
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (item.statusOrTag.isNotBlank()) {
                                                    Text(
                                                        text = item.statusOrTag.uppercase(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = uColors.primary
                                                    )
                                                }
                                                Text(item.title, style = MaterialTheme.typography.headlineMedium, color = uColors.inkPrimary)
                                                if (item.creatorOrSubtitle.isNotBlank()) {
                                                    Text(item.creatorOrSubtitle, style = MaterialTheme.typography.bodySmall, color = uColors.inkSecondary)
                                                }
                                                if (item.notes.isNotBlank()) {
                                                    Text(
                                                        text = item.notes,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = uColors.inkSecondary
                                                    )
                                                }
                                                if (item.kind == CuratedKinds.FUTURE_LETTER && item.unlockDateMillis > 0L) {
                                                    Text(
                                                        text = "Untuk dibuka: ${formatFullDate(item.unlockDateMillis)}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                                        color = uColors.primary
                                                    )
                                                }
                                                if (item.externalUrl.isNotBlank()) {
                                                    TextButton(
                                                        onClick = {
                                                            runCatching {
                                                                val url = if (item.externalUrl.startsWith("http")) item.externalUrl else "https://${item.externalUrl}"
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(0.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, tint = uColors.primary, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("Buka Tautan Resmi", color = uColors.primary)
                                                    }
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                IconButton(onClick = { onToggleCuratedFavorite(item) }) {
                                                    Icon(
                                                        imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                        contentDescription = "Favorit",
                                                        tint = if (item.isFavorite) uColors.primary else uColors.inkMuted
                                                    )
                                                }
                                                IconButton(onClick = { pendingDeleteCurated = item }) {
                                                    Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = InkError)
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimelineEditorDialog(
    existing: TimelineEventEntity?,
    onSave: (Long, String, String, Long, String, Uri?) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "") }
    var dateMillis by remember { mutableLongStateOf(existing?.eventDateMillis ?: System.currentTimeMillis()) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = uri
    }

    val uColors = LocalUniverseColors.current
    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = uColors.cardSurfaceSolid),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) { Text("Pilih", color = uColors.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal", color = uColors.inkSecondary) }
            }
        ) { DatePicker(state = state, colors = universeDatePickerColors(uColors)) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurfaceSolid,
        titleContentColor = uColors.inkPrimary,
        textContentColor = uColors.inkSecondary,
        title = { Text(if (existing == null) "Momen Linimasa" else "Sunting Momen") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = { showDatePicker = true }) {
                    Text("Tanggal: ${formatFullDate(dateMillis)}", color = uColors.primary)
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Peristiwa") },
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Bab / Kategori") },
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Cerita") },
                    minLines = 3,
                    colors = universeTextFieldColors()
                )
                OutlinedButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Text(if (imageUri != null) "Foto dipilih ✓" else "Lampirkan Foto (Opsional)", color = uColors.primary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(existing?.id ?: 0L, title, description, dateMillis, category, imageUri) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = uColors.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = uColors.inkSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CuratedItemEditorDialog(
    kind: String,
    existing: CuratedItemEntity?,
    onSave: (Long, String, String, String, String, String, Long, Uri?, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var creator by remember { mutableStateOf(existing?.creatorOrSubtitle ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var url by remember { mutableStateOf(existing?.externalUrl ?: "") }
    var tag by remember { mutableStateOf(existing?.statusOrTag ?: "") }
    var unlockDate by remember { mutableLongStateOf(existing?.unlockDateMillis ?: (System.currentTimeMillis() + 365L * 86_400_000L)) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var isFav by remember { mutableStateOf(existing?.isFavorite ?: false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val fileName = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx >= 0) cursor.getString(nameIdx) else null
                }
            }.getOrNull() ?: "Buku_PDF_${System.currentTimeMillis()}.pdf"

            val localFile = File(context.filesDir, "pdf_${System.currentTimeMillis()}_$fileName")
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    localFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            url = localFile.absolutePath
            if (title.isBlank()) {
                title = fileName.substringBeforeLast('.')
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = uri
    }

    val uColors = LocalUniverseColors.current
    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = unlockDate)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = uColors.cardSurfaceSolid),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { unlockDate = it }
                    showDatePicker = false
                }) { Text("Pilih", color = uColors.primary) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal", color = uColors.inkSecondary) }
            }
        ) { DatePicker(state = state, colors = universeDatePickerColors(uColors)) }
    }

    val creatorLabel = when (kind) {
        CuratedKinds.BOOK -> "Penulis"
        CuratedKinds.FILM -> "Sutradara / Tahun"
        CuratedKinds.PLACE -> "Lokasi / Negara"
        CuratedKinds.JOURNEY -> "Topik / Sumber"
        CuratedKinds.FUTURE_LETTER -> "Penerima (Diriku di Usia...)"
        else -> "Subjudul"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurfaceSolid,
        titleContentColor = uColors.inkPrimary,
        title = { Text(if (existing == null) "Tambah Item" else "Sunting Item") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul") },
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = creator,
                    onValueChange = { creator = it },
                    label = { Text(creatorLabel) },
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text("Status / Label") },
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(if (kind == CuratedKinds.FUTURE_LETTER) "Isi Surat" else "Catatan Pribadi") },
                    minLines = 3,
                    colors = universeTextFieldColors()
                )
                if (kind == CuratedKinds.FUTURE_LETTER) {
                    OutlinedButton(onClick = { showDatePicker = true }) {
                        Text("Tanggal Dibuka: ${formatFullDate(unlockDate)}", color = uColors.primary)
                    }
                }
                if (kind == CuratedKinds.BOOK) {
                    OutlinedButton(onClick = {
                        pdfPicker.launch(arrayOf("application/pdf"))
                    }) {
                        Text(if (url.isNotBlank() && url.endsWith(".pdf", ignoreCase = true)) "Berkas PDF Dipilih ✓" else "Impor Berkas PDF (Kindle Reader)", color = uColors.primary)
                    }
                }
                if (kind == CuratedKinds.BOOK || kind == CuratedKinds.FILM || kind == CuratedKinds.PLACE) {
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Text(if (imageUri != null) "Gambar Sampul Dipilih ✓" else "Pilih Gambar/Poster (Opsional)", color = uColors.primary)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(checked = isFav, onCheckedChange = { isFav = it })
                    Text("Tandai sebagai favorit", color = uColors.inkPrimary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        existing?.id ?: 0L,
                        title,
                        creator,
                        notes,
                        url,
                        tag,
                        if (kind == CuratedKinds.FUTURE_LETTER) unlockDate else 0L,
                        imageUri,
                        isFav
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = uColors.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal", color = uColors.inkSecondary) }
        }
    )
}

private data class SectionMeta(
    val title: String,
    val curatedKind: String? = null,
    val emptyHint: String = ""
)

private fun sectionTitleAndKind(section: String): SectionMeta = when (section) {
    LibrarySections.PHOTOS -> SectionMeta("Arsip Foto")
    LibrarySections.VIDEOS -> SectionMeta("Arsip Video")
    LibrarySections.JOURNAL -> SectionMeta("Jurnal Pribadi")
    LibrarySections.ARTICLES -> SectionMeta("Artikel & Esai")
    LibrarySections.NOTES -> SectionMeta("Catatan Pribadi")
    LibrarySections.COLLECTIONS -> SectionMeta("Koleksi")
    LibrarySections.SKETCHBOOK -> SectionMeta("Buku Sketsa")
    LibrarySections.TIMELINE -> SectionMeta("Linimasa Pribadi")
    LibrarySections.BOOKS -> SectionMeta("Buku", CuratedKinds.BOOK, "Catat buku yang sedang dibaca atau paling berkesan beserta kutipannya.")
    LibrarySections.FILMS -> SectionMeta("Film", CuratedKinds.FILM, "Simpan daftar film favorit beserta poster dan refleksimu.")
    LibrarySections.PLACES -> SectionMeta("Tempat Bermakna", CuratedKinds.PLACE, "Arsipkan kota, sudut kafe, atau tempat yang ingin kamu ingat.")
    LibrarySections.INTERESTS -> SectionMeta("Minat & Ketertarikan", CuratedKinds.INTEREST, "Catat bidang yang sedang membakar rasa ingin tahumu.")
    LibrarySections.JOURNEY -> SectionMeta("Perjalanan Intelektual", CuratedKinds.JOURNEY, "Lacak buku, topik, gagasan, dan pelajaran hidupmu.")
    LibrarySections.FUTURE_SELF -> SectionMeta("Surat untuk Masa Depan", CuratedKinds.FUTURE_LETTER, "Tulis surat pribadi untuk dirimu sendiri di tahun-tahun mendatang.")
    LibrarySections.BOOKMARKS -> SectionMeta("Markah Pengetahuan")
    else -> SectionMeta("Pustaka")
}

@Composable
private fun PhotoGroupSectionHeader(
    icon: ImageVector,
    title: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(uColors.primarySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = uColors.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = uColors.inkPrimary
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = uColors.sandSurface,
            border = BorderStroke(0.8.dp, uColors.hairlineBorder)
        ) {
            Text(
                text = "$count foto",
                style = MaterialTheme.typography.labelSmall,
                color = uColors.inkSecondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun PhotoArchiveGridCard(
    item: MediaItemEntity,
    orientationLabel: String,
    aspectRatio: Float,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(uColors.cardCorner),
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LocalFileImage(
                path = item.filePath,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xC207131D))
                        )
                    )
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.48f)
            ) {
                Text(
                    text = orientationLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.36f))
            ) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Favorit",
                    tint = if (item.isFavorite) Color(0xFFFF8370) else Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFFDFBF7),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatShortDate(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
        }
    }
}
