package com.example.ui.screens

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.local.JournalEntryEntity
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.ui.UniverseUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LocalFileImage
import com.example.ui.components.RichTextCodec
import com.example.ui.components.RichWritingEditorField
import com.example.ui.components.RichWritingToolbar
import com.example.ui.components.formatShortDate
import com.example.ui.components.rememberRichWritingState
import com.example.ui.navigation.LibrarySections
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

enum class SpatialWritingTab(val sectionKey: String, val label: String) {
    JOURNAL(LibrarySections.JOURNAL, "Jurnal"),
    ARTICLE(LibrarySections.ARTICLES, "Artikel & Esai"),
    NOTE(LibrarySections.NOTES, "Catatan")
}

private data class SpatialCardItem(
    val key: String,
    val id: Long,
    val tab: SpatialWritingTab,
    val title: String,
    val subtitle: String,
    val badge: String,
    val dateLabel: String,
    val rawBody: String,
    val coverImagePath: String,
    val isFavorite: Boolean,
    val journalEntity: JournalEntryEntity? = null,
    val writingEntity: WritingEntryEntity? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpatialWritingGalleryScreen(
    initialSection: String,
    state: UniverseUiState,
    onOpenJournalEditor: (Long) -> Unit,
    onOpenJournalDetail: (Long) -> Unit,
    onToggleJournalFavorite: (JournalEntryEntity) -> Unit,
    onDeleteJournal: (Long) -> Unit,
    onOpenWritingEditor: (String, Long) -> Unit,
    onOpenArticleReader: (Long) -> Unit,
    onToggleWritingFavorite: (WritingEntryEntity) -> Unit,
    onDeleteWriting: (WritingEntryEntity) -> Unit,
    onBack: () -> Unit,
    onQuickSaveJournal: (id: Long, title: String, body: String, dateMillis: Long, mood: String, tags: String, isFavorite: Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onQuickSaveWriting: (id: Long, type: String, title: String, subtitle: String, body: String, category: String, isFavorite: Boolean) -> Unit = { _, _, _, _, _, _, _ -> }
) {
    BackHandler(onBack = onBack)

    var activeTab by remember(initialSection) {
        mutableStateOf(
            when (initialSection) {
                LibrarySections.ARTICLES -> SpatialWritingTab.ARTICLE
                LibrarySections.NOTES -> SpatialWritingTab.NOTE
                else -> SpatialWritingTab.JOURNAL
            }
        )
    }
    var filterFavoritesOnly by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingDeleteItem by remember { mutableStateOf<SpatialCardItem?>(null) }
    var showQuickComposer by remember { mutableStateOf(false) }
    var quickEditingItem by remember { mutableStateOf<SpatialCardItem?>(null) }
    var quickComposeSession by remember { mutableIntStateOf(0) }

    // 3D Entrance animation matching the Book Detail & Shelf experience
    val enterRotationY = remember { Animatable(-24f) }
    val enterScale = remember { Animatable(0.86f) }
    val enterAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { enterAlpha.animateTo(1f, tween(320, easing = FastOutSlowInEasing)) }
        launch {
            enterScale.animateTo(
                1f,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            enterRotationY.animateTo(
                0f,
                spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    // 3D Card Expand Transition Overlay before opening Detail/Reader
    var expandingItem by remember { mutableStateOf<Pair<SpatialCardItem, () -> Unit>?>(null) }

    val items = remember(activeTab, state.journals, state.articles, state.notes, filterFavoritesOnly, searchQuery) {
        val q = searchQuery.trim().lowercase()
        when (activeTab) {
            SpatialWritingTab.JOURNAL -> state.journals.filter { j ->
                val plain = RichTextCodec.toPlainText(j.body)
                (!filterFavoritesOnly || j.isFavorite) &&
                    (q.isBlank() || j.title.lowercase().contains(q) || plain.lowercase().contains(q) || j.tags.lowercase().contains(q))
            }.map { j ->
                SpatialCardItem(
                    key = "j_${j.id}",
                    id = j.id,
                    tab = SpatialWritingTab.JOURNAL,
                    title = j.title,
                    subtitle = j.mood.ifBlank { "Jurnal Harian" },
                    badge = if (j.mood.isNotBlank()) j.mood else "Jurnal",
                    dateLabel = formatShortDate(j.dateMillis),
                    rawBody = j.body,
                    coverImagePath = j.coverImagePath,
                    isFavorite = j.isFavorite,
                    journalEntity = j
                )
            }

            SpatialWritingTab.ARTICLE -> state.articles.filter { a ->
                val plain = RichTextCodec.toPlainText(a.body)
                (!filterFavoritesOnly || a.isFavorite) &&
                    (q.isBlank() || a.title.lowercase().contains(q) || plain.lowercase().contains(q) || a.category.lowercase().contains(q))
            }.map { a ->
                SpatialCardItem(
                    key = "a_${a.id}",
                    id = a.id,
                    tab = SpatialWritingTab.ARTICLE,
                    title = a.title,
                    subtitle = a.subtitle.ifBlank { a.category.ifBlank { "Esai & Artikel" } },
                    badge = a.category.ifBlank { "Esai" },
                    dateLabel = formatShortDate(a.updatedAt),
                    rawBody = a.body,
                    coverImagePath = a.coverImagePath,
                    isFavorite = a.isFavorite,
                    writingEntity = a
                )
            }

            SpatialWritingTab.NOTE -> state.notes.filter { n ->
                val plain = RichTextCodec.toPlainText(n.body)
                (!filterFavoritesOnly || n.isFavorite) &&
                    (q.isBlank() || n.title.lowercase().contains(q) || plain.lowercase().contains(q) || n.category.lowercase().contains(q))
            }.map { n ->
                SpatialCardItem(
                    key = "n_${n.id}",
                    id = n.id,
                    tab = SpatialWritingTab.NOTE,
                    title = n.title,
                    subtitle = n.category.ifBlank { "Catatan Singkat" },
                    badge = n.category.ifBlank { "Catatan" },
                    dateLabel = formatShortDate(n.updatedAt),
                    rawBody = n.body,
                    coverImagePath = n.coverImagePath,
                    isFavorite = n.isFavorite,
                    writingEntity = n
                )
            }
        }
    }

    val pagerState = rememberPagerState(pageCount = { items.size.coerceAtLeast(1) })
    val scope = rememberCoroutineScope()

    // Reset page index safely when switching tabs or filtering
    LaunchedEffect(activeTab, items.size) {
        if (pagerState.currentPage >= items.size.coerceAtLeast(1)) {
            pagerState.scrollToPage(0)
        }
    }

    val activeItem = items.getOrNull(pagerState.currentPage)

    val triggerCreateNew: () -> Unit = {
        when (activeTab) {
            SpatialWritingTab.JOURNAL -> onOpenJournalEditor(0L)
            SpatialWritingTab.ARTICLE -> onOpenWritingEditor(WritingTypes.ARTICLE, 0L)
            SpatialWritingTab.NOTE -> onOpenWritingEditor(WritingTypes.NOTE, 0L)
        }
    }

    val triggerEditItem: (SpatialCardItem) -> Unit = { item ->
        when (item.tab) {
            SpatialWritingTab.JOURNAL -> onOpenJournalEditor(item.id)
            SpatialWritingTab.ARTICLE -> onOpenWritingEditor(WritingTypes.ARTICLE, item.id)
            SpatialWritingTab.NOTE -> onOpenWritingEditor(WritingTypes.NOTE, item.id)
        }
    }

    val triggerOpenFull: (SpatialCardItem) -> Unit = { item ->
        if (expandingItem == null) {
            expandingItem = item to {
                when (item.tab) {
                    SpatialWritingTab.JOURNAL -> onOpenJournalDetail(item.id)
                    SpatialWritingTab.ARTICLE, SpatialWritingTab.NOTE -> onOpenArticleReader(item.id)
                }
            }
        }
    }

    if (pendingDeleteItem != null) {
        val target = pendingDeleteItem!!
        ConfirmDeleteDialog(
            title = "Hapus ${target.tab.label}?",
            message = "“${target.title}” akan dihapus secara permanen dari arsipmu.",
            onConfirm = {
                pendingDeleteItem = null
                if (target.journalEntity != null) {
                    onDeleteJournal(target.journalEntity.id)
                } else if (target.writingEntity != null) {
                    onDeleteWriting(target.writingEntity)
                }
            },
            onDismiss = { pendingDeleteItem = null }
        )
    }

    if (showQuickComposer) {
        SpatialQuickRichComposerSheet(
            sessionKey = "${quickComposeSession}_${quickEditingItem?.key ?: activeTab.name}",
            activeTab = activeTab,
            existingItem = quickEditingItem,
            onSave = { title, encodedBody, categoryOrMood ->
                val editing = quickEditingItem
                if (editing?.journalEntity != null) {
                    val j = editing.journalEntity
                    onQuickSaveJournal(j.id, title, encodedBody, j.dateMillis, categoryOrMood, j.tags, j.isFavorite)
                } else if (editing?.writingEntity != null) {
                    val w = editing.writingEntity
                    onQuickSaveWriting(w.id, w.type, title, w.subtitle, encodedBody, categoryOrMood, w.isFavorite)
                } else if (activeTab == SpatialWritingTab.JOURNAL) {
                    onQuickSaveJournal(0L, title, encodedBody, System.currentTimeMillis(), categoryOrMood, "", false)
                } else {
                    val type = if (activeTab == SpatialWritingTab.ARTICLE) WritingTypes.ARTICLE else WritingTypes.NOTE
                    onQuickSaveWriting(0L, type, title, "", encodedBody, categoryOrMood, false)
                }
                showQuickComposer = false
                quickEditingItem = null
            },
            onOpenFullEditor = {
                val editing = quickEditingItem
                showQuickComposer = false
                quickEditingItem = null
                if (editing != null) triggerEditItem(editing) else triggerCreateNew()
            },
            onDismiss = {
                showQuickComposer = false
                quickEditingItem = null
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("spatial_writing_gallery")
    ) {
        // Warm Atmospheric Museum Gallery Backdrop matching the reference image
        SpatialMuseumBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))

            val canPrev = items.size > 1 && pagerState.currentPage > 0
            val canNext = items.size > 1 && pagerState.currentPage < items.lastIndex

            // Top Floating Museum Browser Glass Bar (matching reference image: [<] [>] [AA domain.com ✎] [+])
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xCC3C3732),
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.36f)),
                shadowElevation = 12.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .testTag("spatial_gallery_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (canPrev) {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage - 1,
                                        animationSpec = tween(420, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        },
                        enabled = canPrev,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (canPrev) 0.14f else 0.05f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Geser kiri",
                            tint = if (canPrev) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (canNext) {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage + 1,
                                        animationSpec = tween(420, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        },
                        enabled = canNext,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (canNext) 0.14f else 0.05f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Geser kanan",
                            tint = if (canNext) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Center Dark Frosted Address / Typography Capsule: [AA]  Semestaku.galeri  [✎]
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                quickEditingItem = activeItem
                                quickComposeSession++
                                showQuickComposer = true
                            }
                            .testTag("spatial_address_quick_format"),
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.28f),
                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "AA",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                text = "Galeri.${activeTab.label}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.2.sp
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = "Tulis cepat & format",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = triggerCreateNew,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                            .testTag("section_add_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Tulis baru",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Compact Segmented Frosted Tabs: Jurnal | Artikel & Esai | Catatan + Favorite Filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                    color = Color(0x992D2925),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SpatialWritingTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                                    .clickable { activeTab = tab }
                                    .padding(horizontal = 13.dp, vertical = 6.dp)
                                    .testTag("spatial_tab_${tab.name.lowercase()}")
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = { filterFavoritesOnly = !filterFavoritesOnly },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (filterFavoritesOnly) Terracotta.copy(alpha = 0.85f)
                            else Color(0x992D2925)
                        )
                        .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                ) {
                    Icon(
                        imageVector = if (filterFavoritesOnly) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Filter favorit",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Expandable Frosted Search Bar
            AnimatedVisibility(visible = showSearchBar) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC2A2622),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f))
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari judul, isi, atau tag...", color = Color.White.copy(alpha = 0.6f)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.75f)) },
                        trailingIcon = {
                            IconButton(onClick = {
                                searchQuery = ""
                                showSearchBar = false
                            }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Tutup pencarian", tint = Color.White.copy(alpha = 0.75f))
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            cursorColor = TerracottaSoft
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Main 3D Carousel Stage + Floating Left Glass Action Pill
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer {
                        rotationY = enterRotationY.value
                        scaleX = enterScale.value
                        scaleY = enterScale.value
                        alpha = enterAlpha.value
                        cameraDistance = 16f * density
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    },
                contentAlignment = Alignment.Center
            ) {
                if (items.isEmpty()) {
                    SpatialEmptyCarouselStage(
                        tab = activeTab,
                        hasFilter = filterFavoritesOnly || searchQuery.isNotBlank(),
                        onWriteNow = triggerCreateNew,
                        onClearFilter = {
                            filterFavoritesOnly = false
                            searchQuery = ""
                        }
                    )
                } else {
                    // Horizontal 5-Card Layered 3D Coverflow Pager
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 56.dp),
                        beyondViewportPageCount = 3,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("spatial_writing_pager")
                    ) { page ->
                        val item = items.getOrNull(page) ?: return@HorizontalPager
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                        val absOffset = abs(pageOffset).coerceIn(0f, 3f)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(12f - absOffset)
                                .graphicsLayer {
                                    scaleX = (1f - 0.13f * absOffset).coerceAtLeast(0.66f)
                                    scaleY = (1f - 0.10f * absOffset).coerceAtLeast(0.70f)
                                    rotationY = (-pageOffset * 18f).coerceIn(-28f, 28f)
                                    translationX = pageOffset * -28.dp.toPx()
                                    alpha = (1f - 0.24f * absOffset).coerceIn(0.32f, 1f)
                                    cameraDistance = 14f * density
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            SpatialHeroGlassCard(
                                item = item,
                                isCenter = absOffset < 0.35f,
                                canStepLeft = items.size > 1 && page > 0,
                                onStepLeft = {
                                    if (page > 0) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(
                                                page = page - 1,
                                                animationSpec = tween(420, easing = FastOutSlowInEasing)
                                            )
                                        }
                                    }
                                },
                                onExpand = { triggerOpenFull(item) },
                                onQuickFormat = {
                                    quickEditingItem = item
                                    quickComposeSession++
                                    showQuickComposer = true
                                },
                                onEdit = { triggerEditItem(item) },
                                onToggleFavorite = {
                                    if (item.journalEntity != null) onToggleJournalFavorite(item.journalEntity)
                                    else if (item.writingEntity != null) onToggleWritingFavorite(item.writingEntity)
                                },
                                onDelete = { pendingDeleteItem = item },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.84f)
                            )
                        }
                    }
                }

                // Left Floating Vertical Glass Action Pill (matching reference image!)
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 10.dp)
                        .zIndex(20f),
                    shape = RoundedCornerShape(50),
                    color = Color(0xC83A3530),
                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.34f)),
                    shadowElevation = 10.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconButton(
                            onClick = {
                                if (activeItem != null) triggerEditItem(activeItem) else triggerCreateNew()
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .testTag("spatial_rail_edit")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Sunting tulisan",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (activeItem != null) {
                                    if (activeItem.journalEntity != null) onToggleJournalFavorite(activeItem.journalEntity)
                                    else if (activeItem.writingEntity != null) onToggleWritingFavorite(activeItem.writingEntity)
                                }
                            },
                            enabled = activeItem != null,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (activeItem?.isFavorite == true) Terracotta.copy(alpha = 0.72f)
                                    else Color.White.copy(alpha = 0.10f)
                                )
                        ) {
                            Icon(
                                imageVector = if (activeItem?.isFavorite == true) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorit",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                quickEditingItem = activeItem
                                quickComposeSession++
                                showQuickComposer = true
                            },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .testTag("spatial_rail_quick_style")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ColorLens,
                                contentDescription = "Gaya huruf & warna",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Floating Glass Capsule Control Pill: <  Avatar + Title/Info  🔍  >
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xCC3C3732),
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.34f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val canPrev = items.size > 1 && pagerState.currentPage > 0
                    val canNext = items.size > 1 && pagerState.currentPage < items.lastIndex

                    IconButton(
                        onClick = {
                            if (canPrev) {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage - 1,
                                        animationSpec = tween(420, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        },
                        enabled = canPrev,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (canPrev) 0.18f else 0.06f))
                            .testTag("spatial_scroll_left")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Geser ke kiri",
                            tint = if (canPrev) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Center Emblem + Active Entry Metadata
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = activeItem != null) {
                                if (activeItem != null) triggerOpenFull(activeItem)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Terracotta, OchreAmber)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (activeItem?.title?.firstOrNull() ?: activeTab.label.first()).uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = PlayfairDisplayFamily, fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeItem?.title ?: "${activeTab.label} Kosong",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (activeItem != null) {
                                    "${pagerState.currentPage + 1} / ${items.size} • ${activeItem.dateLabel}"
                                } else {
                                    "Ketuk + untuk mulai menulis"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { showSearchBar = !showSearchBar },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (showSearchBar) 0.28f else 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Cari tulisan",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (canNext) {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = pagerState.currentPage + 1,
                                        animationSpec = tween(420, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        },
                        enabled = canNext,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (canNext) 0.18f else 0.06f))
                            .testTag("spatial_scroll_right")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Geser ke kanan",
                            tint = if (canNext) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Subtle Page Indicator Pill Row beneath capsule
            if (items.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val maxDots = items.size.coerceAtMost(7)
                    val activeDot = if (items.size <= 7) pagerState.currentPage else {
                        ((pagerState.currentPage.toFloat() / (items.size - 1).coerceAtLeast(1)) * 6).toInt()
                    }
                    repeat(maxDots) { idx ->
                        val active = idx == activeDot
                        Box(
                            modifier = Modifier
                                .width(if (active) 20.dp else 6.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.32f))
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.55f))
                )
            }
        }

        // 3D Expand Opening Overlay when tapping Perluas / Card
        expandingItem?.let { (item, onDone) ->
            SpatialCardExpandOverlay(
                item = item,
                onAnimationFinished = {
                    expandingItem = null
                    onDone()
                }
            )
        }
    }
}

@Composable
private fun SpatialHeroGlassCard(
    item: SpatialCardItem,
    isCenter: Boolean,
    canStepLeft: Boolean,
    onStepLeft: () -> Unit,
    onExpand: () -> Unit,
    onQuickFormat: () -> Unit,
    onEdit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    var showMenu by remember { mutableStateOf(false) }
    val parsed = remember(item.rawBody) { RichTextCodec.decode(item.rawBody) }
    val fontFamily = remember(parsed.fontId) { RichTextCodec.fontOptionById(parsed.fontId).fontFamily }
    val styledPreview = remember(item.rawBody) {
        RichTextCodec.toAnnotatedString(
            raw = item.rawBody,
            defaultColor = Color(0xFFF3EFE8),
            preserveLightOnDark = true
        )
    }
    val wordCount = remember(parsed.plainText) {
        parsed.plainText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }

    Surface(
        modifier = modifier
            .shadow(elevation = if (isCenter) 22.dp else 8.dp, shape = RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .clickable(enabled = isCenter) { onExpand() },
        shape = RoundedCornerShape(26.dp),
        color = Color(0xD92B2825),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.16f)
                )
            )
        )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Artwork Half with Expand & Action Pills
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.56f)
            ) {
                if (item.coverImagePath.isNotBlank() && File(item.coverImagePath).exists()) {
                    LocalFileImage(
                        path = item.coverImagePath,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    SpatialGalleryArtworkCanvas(
                        seedKey = "${item.key}|${item.title}|${item.badge}",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Soft atmospheric bottom vignette blending artwork into glass text panel
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.22f),
                                    Color.Transparent,
                                    Color(0xD9262320)
                                )
                            )
                        )
                )

                // Top Pill Overlay Row: [<]   [⤢ Perluas]   [•••]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canStepLeft) {
                        IconButton(
                            onClick = { if (isCenter) onStepLeft() },
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.38f))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Kartu sebelumnya",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.36f),
                            border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = item.badge,
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp),
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.24f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clickable(enabled = isCenter) { onExpand() }
                            .testTag("spatial_card_expand_${item.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInFull,
                                contentDescription = "Perluas bacaan",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Perluas",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { if (isCenter) showMenu = true },
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.36f))
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreHoriz,
                                contentDescription = "Opsi kartu",
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = uColors.cardSurface
                        ) {
                            DropdownMenuItem(
                                text = { Text("Baca Penuh", color = uColors.inkPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.ChromeReaderMode, contentDescription = null, tint = uColors.inkPrimary) },
                                onClick = {
                                    showMenu = false
                                    onExpand()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Sunting Cepat (Font & Warna)", color = uColors.inkPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.ColorLens, contentDescription = null, tint = uColors.primary) },
                                onClick = {
                                    showMenu = false
                                    onQuickFormat()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Editor Lengkap", color = uColors.inkPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, tint = uColors.inkPrimary) },
                                onClick = {
                                    showMenu = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (item.isFavorite) "Hapus Favorit" else "Tandai Favorit", color = uColors.inkPrimary) },
                                leadingIcon = { Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = uColors.primary) },
                                onClick = {
                                    showMenu = false
                                    onToggleFavorite()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus", color = InkError) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = InkError) },
                                onClick = {
                                    showMenu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            // Bottom Frosted Dark Editorial Glass Info Half
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.44f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xE6282522),
                                Color(0xF21E1C1A)
                            )
                        )
                    )
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.5.sp,
                                lineHeight = 23.sp
                            ),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }

                    Text(
                        text = styledPreview,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = fontFamily,
                            lineHeight = 20.sp
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${RichTextCodec.fontOptionById(parsed.fontId).label} • $wordCount kata",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                        color = Color.White.copy(alpha = 0.58f)
                    )
                    Text(
                        text = "Ketuk untuk baca →",
                        style = MaterialTheme.typography.labelSmall,
                        color = TerracottaSoft
                    )
                }
            }
        }
    }
}

@Composable
private fun SpatialEmptyCarouselStage(
    tab: SpatialWritingTab,
    hasFilter: Boolean,
    onWriteNow: () -> Unit,
    onClearFilter: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 42.dp),
        contentAlignment = Alignment.Center
    ) {
        // Flanking ghost glass panels for architectural depth
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.70f)
                .graphicsLayer {
                    translationX = -54.dp.toPx()
                    rotationY = 16f
                    scaleX = 0.86f
                    scaleY = 0.86f
                    alpha = 0.35f
                    cameraDistance = 14f * density
                },
            shape = RoundedCornerShape(24.dp),
            color = Color(0x883A3530),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f))
        ) {}

        Surface(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.70f)
                .graphicsLayer {
                    translationX = 54.dp.toPx()
                    rotationY = -16f
                    scaleX = 0.86f
                    scaleY = 0.86f
                    alpha = 0.35f
                    cameraDistance = 14f * density
                },
            shape = RoundedCornerShape(24.dp),
            color = Color(0x883A3530),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f))
        ) {}

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f),
            shape = RoundedCornerShape(26.dp),
            color = Color(0xDD2A2724),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.38f)),
            shadowElevation = 20.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (hasFilter) "Tidak ada ${tab.label} yang cocok" else "Belum ada ${tab.label}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (hasFilter) {
                        "Coba ubah kata kunci pencarian atau matikan filter favorit."
                    } else {
                        "Tambahkan catatan atau tulisanmu sendiri dengan pilihan warna huruf, tebal, dan beragam font editorial."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = if (hasFilter) onClearFilter else onWriteNow,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF191B1E)
                    ),
                    modifier = Modifier.testTag("spatial_empty_write_button")
                ) {
                    Text(
                        text = if (hasFilter) "Tampilkan Semua" else "Tulis ${tab.label}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SpatialCardExpandOverlay(
    item: SpatialCardItem,
    onAnimationFinished: () -> Unit
) {
    val currentOnDone by rememberUpdatedState(onAnimationFinished)
    val rotY = remember(item.key) { Animatable(0f) }
    val scale = remember(item.key) { Animatable(0.92f) }
    val alpha = remember(item.key) { Animatable(0.25f) }

    LaunchedEffect(item.key) {
        launch { alpha.animateTo(0.85f, tween(170)) }
        launch { scale.animateTo(1.12f, tween(180, easing = FastOutSlowInEasing)) }
        rotY.animateTo(-18f, tween(180, easing = FastOutSlowInEasing))
        currentOnDone()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = alpha.value * 0.6f))
            .zIndex(50f),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .fillMaxHeight(0.62f)
                .graphicsLayer {
                    rotationY = rotY.value
                    scaleX = scale.value
                    scaleY = scale.value
                    cameraDistance = 14f * density
                },
            shape = RoundedCornerShape(26.dp),
            color = Color(0xEB262320),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                SpatialGalleryArtworkCanvas(
                    seedKey = "${item.key}|${item.title}|${item.badge}",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpatialMuseumBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Warm museum gallery room tones
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF4B433B),
                    Color(0xFF6A5E52),
                    Color(0xFF4E443B),
                    Color(0xFF2D2722)
                )
            )
        )
        // Perspective ceiling & floor gallery lines
        val wallHorizonY = h * 0.72f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0x331B1714),
                    Color(0x88241E19)
                )
            ),
            topLeft = Offset(0f, wallHorizonY),
            size = androidx.compose.ui.geometry.Size(w, h - wallHorizonY)
        )
        // Architectural museum wall pilasters & soft light halo
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(0f, h * 0.14f),
            end = Offset(w * 0.25f, h * 0.22f),
            strokeWidth = 2f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(w, h * 0.14f),
            end = Offset(w * 0.75f, h * 0.22f),
            strokeWidth = 2f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.07f),
            start = Offset(w * 0.18f, h * 0.20f),
            end = Offset(w * 0.18f, wallHorizonY),
            strokeWidth = 1.5f
        )
        drawLine(
            color = Color.White.copy(alpha = 0.07f),
            start = Offset(w * 0.82f, h * 0.20f),
            end = Offset(w * 0.82f, wallHorizonY),
            strokeWidth = 1.5f
        )
        // Soft radial studio spotlight behind center carousel
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x55EED6B8),
                    Color(0x1AEED6B8),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.44f),
                radius = w * 0.65f
            ),
            radius = w * 0.65f,
            center = Offset(w * 0.5f, h * 0.44f)
        )
    }
}

@Composable
private fun SpatialGalleryArtworkCanvas(
    seedKey: String,
    modifier: Modifier = Modifier
) {
    val palettes = remember {
        listOf(
            Triple(Color(0xFF1D3557), Color(0xFF457B9D), Color(0xFFE9C46A)), // Starry Indigo & Gold
            Triple(Color(0xFF4A2545), Color(0xFF9E4770), Color(0xFFF2CC8F)), // Dusty Plum & Amber
            Triple(Color(0xFF283618), Color(0xFF606C38), Color(0xFFDDA15E)), // Forest Olive & Ochre
            Triple(Color(0xFF3D2C2E), Color(0xFFB56576), Color(0xFFE56B6F)), // Terracotta Dusk
            Triple(Color(0xFF1E2D3B), Color(0xFF3E6B89), Color(0xFFA8DADC))  // Coastal Mist
        )
    }
    val hash = abs(seedKey.hashCode())
    val (c1, c2, c3) = palettes[hash % palettes.size]

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(c1, c2, c1.copy(alpha = 0.9f)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )
        // Impressionist luminous swirl arcs & moon/sun orb inspired by gallery canvas
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c3.copy(alpha = 0.9f), c3.copy(alpha = 0.25f), Color.Transparent),
                center = Offset(w * 0.72f, h * 0.30f),
                radius = w * 0.34f
            ),
            radius = w * 0.34f,
            center = Offset(w * 0.72f, h * 0.30f)
        )
        drawCircle(
            color = c3.copy(alpha = 0.32f),
            radius = w * 0.24f,
            center = Offset(w * 0.38f, h * 0.42f),
            style = Stroke(width = 6f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.22f),
            radius = w * 0.16f,
            center = Offset(w * 0.38f, h * 0.42f),
            style = Stroke(width = 3f)
        )
        val hillPath = Path().apply {
            moveTo(0f, h * 0.74f)
            quadraticTo(w * 0.28f, h * 0.56f, w * 0.58f, h * 0.72f)
            quadraticTo(w * 0.80f, h * 0.82f, w, h * 0.64f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = hillPath,
            color = Color(0xAA161A20)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpatialQuickRichComposerSheet(
    sessionKey: String,
    activeTab: SpatialWritingTab,
    existingItem: SpatialCardItem?,
    onSave: (title: String, encodedBody: String, categoryOrMood: String) -> Unit,
    onOpenFullEditor: () -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    var title by remember(sessionKey) { mutableStateOf(existingItem?.title ?: "") }
    var tagOrMood by remember(sessionKey) {
        mutableStateOf(
            existingItem?.journalEntity?.mood
                ?: existingItem?.writingEntity?.category
                ?: ""
        )
    }
    val richState = rememberRichWritingState(sessionKey, existingItem?.rawBody ?: "")
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = uColors.bg,
        contentColor = uColors.inkPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("spatial_quick_write_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (existingItem != null) "Sunting ${activeTab.label}" else "Tulis ${activeTab.label} Baru",
                        style = MaterialTheme.typography.headlineMedium,
                        color = uColors.inkPrimary
                    )
                    Text(
                        text = "Atur warna huruf, cetak tebal, dan gaya font secara langsung",
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkMuted
                    )
                }
                TextButton(onClick = onOpenFullEditor) {
                    Text("Editor Penuh", color = uColors.primary)
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul ${activeTab.label}") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_write_title_input"),
                colors = universeTextFieldColors()
            )

            OutlinedTextField(
                value = tagOrMood,
                onValueChange = { tagOrMood = it },
                label = {
                    Text(
                        if (activeTab == SpatialWritingTab.JOURNAL) "Suasana Hati (opsional)"
                        else "Kategori / Tema (opsional)"
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = universeTextFieldColors()
            )

            RichWritingToolbar(state = richState)

            RichWritingEditorField(
                state = richState,
                label = "Isi ${activeTab.label}",
                placeholder = "Tulis catatan atau tulisanmu sendiri di sini...",
                minLines = 6,
                bodyTestTag = "quick_write_body_input",
                textFieldColors = universeTextFieldColors()
            )

            Button(
                onClick = {
                    onSave(title, richState.encodedBody(), tagOrMood)
                },
                enabled = title.isNotBlank() && richState.textValue.text.isNotBlank(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = uColors.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("quick_write_save_button")
            ) {
                Text("Simpan ke Galeri")
            }
        }
    }
}

