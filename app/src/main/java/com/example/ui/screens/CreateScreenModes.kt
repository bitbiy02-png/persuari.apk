package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.UniverseUiState
import com.example.ui.components.LocalFileImage
import com.example.ui.components.RichTextCodec
import com.example.ui.components.formatShortDate
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class DeckTab(val label: String) {
    TEXT("Teks"),
    PHOTOS("Foto"),
    COLLECTIONS("Koleksi")
}

private data class DeckCardEntry(
    val id: String,
    val categoryLabel: String,
    val dateLabel: String,
    val headline: String,
    val body: String,
    val previewPaths: List<String>,
    val onOpenEdit: () -> Unit
)

internal fun buildRandomizedSlidePhotoPairs(
    pool: List<String>,
    count: Int,
    seed: Long
): List<List<String>> {
    if (count <= 0) return emptyList()
    val cleanPool = pool.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    if (cleanPool.isEmpty()) return List(count) { emptyList() }
    if (cleanPool.size == 1) return List(count) { listOf(cleanPool.first()) }

    val rng = kotlin.random.Random(seed)
    val bag = mutableListOf<String>()
    fun refillBag(avoidFirst: String?) {
        val shuffled = cleanPool.shuffled(rng).toMutableList()
        if (avoidFirst != null && shuffled.size > 1 && shuffled.first() == avoidFirst) {
            shuffled.add(shuffled.removeAt(0))
        }
        bag.addAll(shuffled)
    }
    fun drawNext(notEqualTo: String? = null): String {
        if (bag.isEmpty()) refillBag(notEqualTo)
        val idx = if (notEqualTo != null) {
            bag.indexOfFirst { it != notEqualTo }.takeIf { it >= 0 } ?: 0
        } else {
            0
        }
        val picked = bag.removeAt(idx)
        return if (picked == notEqualTo) {
            cleanPool.firstOrNull { it != notEqualTo } ?: picked
        } else {
            picked
        }
    }

    val result = mutableListOf<List<String>>()
    var prevPair: List<String> = emptyList()
    repeat(count) { idx ->
        if (cleanPool.size == 2) {
            val pair = if ((idx + if (seed % 2L == 0L) 0 else 1) % 2 == 0) {
                listOf(cleanPool[0], cleanPool[1])
            } else {
                listOf(cleanPool[1], cleanPool[0])
            }
            result.add(pair)
            prevPair = pair
        } else {
            var first = drawNext()
            var second = drawNext(notEqualTo = first)
            if (prevPair.size == 2 && first == prevPair[0] && second == prevPair[1]) {
                val alternate = cleanPool.firstOrNull { it != first && it != second }
                if (alternate != null) {
                    second = alternate
                } else {
                    val tmp = first
                    first = second
                    second = tmp
                }
            }
            val pair = listOf(first, second)
            result.add(pair)
            prevPair = pair
        }
    }
    return result
}

@Composable
internal fun CreateAtmosphereBackdrop(
    mode: CreateWorkspaceMode,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val baseColors = when {
            isDark && mode == CreateWorkspaceMode.BENTO -> listOf(
                Color(0xFF162436),
                Color(0xFF1E2D45),
                Color(0xFF18273A)
            )
            isDark && mode == CreateWorkspaceMode.DECK -> listOf(
                Color(0xFF1A2842),
                Color(0xFF2D2748),
                Color(0xFF392944),
                Color(0xFF18283E)
            )
            isDark -> listOf(
                Color(0xFF1A2A42),
                Color(0xFF3B2C3E),
                Color(0xFF422A44),
                Color(0xFF1A283E)
            )
            mode == CreateWorkspaceMode.BENTO -> listOf(
                Color(0xFF9AC2E4),
                Color(0xFFB5D1EC),
                Color(0xFFD0DEEF),
                Color(0xFFC2D7EC)
            )
            mode == CreateWorkspaceMode.DECK -> listOf(
                Color(0xFF9BBEE2),
                Color(0xFFBCC4EA),
                Color(0xFFE7CBE7),
                Color(0xFFB2CBE7)
            )
            else -> listOf(
                Color(0xFF9EC3E5),
                Color(0xFFE6C5BF),
                Color(0xFFF3B3D5),
                Color(0xFFB5CDE8)
            )
        }

        drawRect(brush = Brush.verticalGradient(colors = baseColors))

        val glowOneColor = when {
            isDark && mode == CreateWorkspaceMode.OVERVIEW -> Color(0x44D4849A)
            isDark -> Color(0x336D9ED8)
            mode == CreateWorkspaceMode.OVERVIEW -> Color(0x99F9C49B)
            mode == CreateWorkspaceMode.DECK -> Color(0x77F2C1DF)
            else -> Color(0x66EAF4FF)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowOneColor, Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.34f),
                radius = size.width * 0.78f
            ),
            center = Offset(size.width * 0.18f, size.height * 0.34f),
            radius = size.width * 0.78f
        )

        val glowTwoColor = when {
            isDark && mode == CreateWorkspaceMode.DECK -> Color(0x389A78CC)
            isDark -> Color(0x2E7E8CE0)
            mode == CreateWorkspaceMode.OVERVIEW -> Color(0x88EE99CA)
            mode == CreateWorkspaceMode.DECK -> Color(0x66C7D6FA)
            else -> Color(0x55C9CCF8)
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowTwoColor, Color.Transparent),
                center = Offset(size.width * 0.86f, size.height * 0.42f),
                radius = size.width * 0.72f
            ),
            center = Offset(size.width * 0.86f, size.height * 0.42f),
            radius = size.width * 0.72f
        )
    }
}

@Composable
internal fun CreateThoughtDeckView(
    state: UniverseUiState,
    isDark: Boolean,
    onBack: () -> Unit,
    onCreateJournal: () -> Unit,
    onUploadPhoto: () -> Unit,
    onAddCollection: () -> Unit,
    onOpenJournalDetail: (Long) -> Unit,
    onOpenArticleReader: (Long) -> Unit,
    onOpenMediaDetail: (Long) -> Unit,
    onOpenCollectionDetail: (Long) -> Unit,
    onOpenNotesDashboard: () -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableStateOf(DeckTab.TEXT) }
    var menuExpanded by remember { mutableStateOf(false) }
    var deckPhotoSeed by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }

    val archivePhotoPool = remember(state.photos, state.videos) {
        (state.photos.map { it.filePath } + state.videos.map { it.thumbnailPath })
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }
    val timeFmt = remember { SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")) }

    val entries = remember(selectedTab, state, archivePhotoPool, deckPhotoSeed) {
        when (selectedTab) {
            DeckTab.TEXT -> {
                val baseCount = (state.journals.size + state.notes.size + state.articles.size).coerceAtLeast(1)
                val pairs = buildRandomizedSlidePhotoPairs(archivePhotoPool, baseCount, deckPhotoSeed)
                val combined = buildList {
                    state.journals.forEach { j ->
                        add(
                            Triple(j.id, j.dateMillis, true) to Triple(
                                if (j.mood.isNotBlank()) "Refleksi • ${j.mood}" else "Refleksi Jurnal",
                                j.title.ifBlank { "Catatan Hari Ini" },
                                RichTextCodec.toPlainText(j.body).ifBlank { state.dailyReflection }
                            )
                        )
                    }
                    (state.notes + state.articles).sortedByDescending { it.createdAt }.forEach { w ->
                        add(
                            Triple(w.id, w.createdAt, false) to Triple(
                                if (w.type.equals("ARTICLE", ignoreCase = true)) "Esai & Artikel" else "Catatan Pribadi",
                                w.title.ifBlank { "Gagasan Tanpa Judul" },
                                RichTextCodec.toPlainText(w.body).ifBlank { state.dailyReflection }
                            )
                        )
                    }
                }
                combined.mapIndexed { idx, (meta, copy) ->
                    val (id, createdMillis, isJournal) = meta
                    DeckCardEntry(
                        id = if (isJournal) "j_$id" else "w_$id",
                        categoryLabel = copy.first,
                        dateLabel = timeFmt.format(Date(createdMillis)),
                        headline = copy.second,
                        body = copy.third,
                        previewPaths = pairs.getOrElse(idx) { emptyList() },
                        onOpenEdit = {
                            if (isJournal) onOpenJournalDetail(id) else onOpenArticleReader(id)
                        }
                    )
                }.ifEmpty {
                    listOf(
                        DeckCardEntry(
                            id = "welcome_text",
                            categoryLabel = "Refleksi Pagi",
                            dateLabel = timeFmt.format(Date()),
                            headline = "Peluk momen ini dan biarkan pikiranmu mengalir.",
                            body = state.dailyReflection,
                            previewPaths = pairs.firstOrNull().orEmpty(),
                            onOpenEdit = onCreateJournal
                        )
                    )
                }
            }

            DeckTab.PHOTOS -> {
                val allMedia = (state.photos + state.videos).sortedByDescending { it.createdAt }
                val secondaryPairs = buildRandomizedSlidePhotoPairs(
                    pool = archivePhotoPool,
                    count = allMedia.size.coerceAtLeast(1),
                    seed = deckPhotoSeed + 31L
                )
                allMedia.mapIndexed { idx, media ->
                    val primary = if (media.thumbnailPath.isNotBlank()) media.thumbnailPath else media.filePath
                    val randomCandidates = secondaryPairs.getOrElse(idx) { emptyList() }
                    val secondary = randomCandidates.firstOrNull { it != primary }
                        ?: archivePhotoPool.firstOrNull { it != primary }
                    DeckCardEntry(
                        id = "m_${media.id}",
                        categoryLabel = "Sorotan Visual",
                        dateLabel = formatShortDate(media.createdAt),
                        headline = media.title.ifBlank { "Kenangan Tanpa Judul" },
                        body = media.description.ifBlank { "Ketuk ikon edit untuk melihat detail kenangan visual ini." },
                        previewPaths = listOfNotNull(primary.takeIf { it.isNotBlank() }, secondary),
                        onOpenEdit = { onOpenMediaDetail(media.id) }
                    )
                }.ifEmpty {
                    listOf(
                        DeckCardEntry(
                            id = "empty_photo",
                            categoryLabel = "Sorotan Visual",
                            dateLabel = formatShortDate(System.currentTimeMillis()),
                            headline = "Abadikan bingkai terbaikmu hari ini.",
                            body = "Belum ada foto atau video tersimpan. Unggah momen pertamamu untuk mulai menyusun tumpukan visual.",
                            previewPaths = emptyList(),
                            onOpenEdit = onUploadPhoto
                        )
                    )
                }
            }

            DeckTab.COLLECTIONS -> {
                val pairs = buildRandomizedSlidePhotoPairs(
                    pool = archivePhotoPool,
                    count = state.collections.size.coerceAtLeast(1),
                    seed = deckPhotoSeed + 73L
                )
                state.collections.mapIndexed { idx, col ->
                    val coverOrRandom = pairs.getOrElse(idx) { emptyList() }
                        .let { pair ->
                            if (col.coverImagePath.isNotBlank()) {
                                listOfNotNull(
                                    col.coverImagePath,
                                    pair.firstOrNull { it != col.coverImagePath }
                                )
                            } else {
                                pair
                            }
                        }
                    DeckCardEntry(
                        id = "c_${col.id}",
                        categoryLabel = "Koleksi Terkurasi",
                        dateLabel = formatShortDate(col.createdAt),
                        headline = col.title,
                        body = col.description.ifBlank { "Kumpulkan tulisan, foto, dan inspirasi dalam satu ruang bertema." },
                        previewPaths = coverOrRandom,
                        onOpenEdit = { onOpenCollectionDetail(col.id) }
                    )
                }.ifEmpty {
                    listOf(
                        DeckCardEntry(
                            id = "empty_collection",
                            categoryLabel = "Koleksi Terkurasi",
                            dateLabel = formatShortDate(System.currentTimeMillis()),
                            headline = "Mulai rak ide dan kenangan barumu.",
                            body = "Kelompokkan jurnal, esai, dan foto berdasarkan bab hidup, proyek, atau suasana hati.",
                            previewPaths = pairs.firstOrNull().orEmpty(),
                            onOpenEdit = onAddCollection
                        )
                    )
                }
            }
        }
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { entries.size })
    val scope = rememberCoroutineScope()
    LaunchedEffect(selectedTab, entries.size) {
        if (pagerState.currentPage >= entries.size || pagerState.currentPage != 0) {
            pagerState.scrollToPage(0)
        }
    }

    val safeIndex = pagerState.currentPage.coerceIn(0, (entries.size - 1).coerceAtLeast(0))
    val nextEntry = entries.getOrNull((safeIndex + 1) % entries.size)
    val cardSurface = if (isDark) Color(0xFF192638) else Color(0xFFFDFEFF)
    val peekMiddleColor = if (isDark) Color(0xFF28374D) else Color(0xFFF4F6FA)
    val peekTopColor = if (isDark) Color(0xFF33435A) else Color(0xFFEAF0FA)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 28.dp)
            .testTag("create_deck_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top controls row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = Color.White.copy(alpha = if (isDark) 0.16f else 0.28f),
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.52f)),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("create_deck_back_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Kembali ke Ruang Kreasi",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (archivePhotoPool.size > 1) {
                    Surface(
                        onClick = { deckPhotoSeed = System.nanoTime() },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = if (isDark) 0.16f else 0.28f),
                        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.52f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("create_deck_shuffle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Shuffle,
                                contentDescription = "Acak foto arsip",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
                Box {
                    Surface(
                        onClick = { menuExpanded = true },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = if (isDark) 0.16f else 0.28f),
                        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.52f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("create_deck_menu_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.MoreHoriz,
                                contentDescription = "Opsi lainnya",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Dashboard Catatan") },
                            onClick = {
                                menuExpanded = false
                                onOpenNotesDashboard()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Tulis Jurnal Baru") },
                            onClick = {
                                menuExpanded = false
                                onCreateJournal()
                            }
                        )
                        if (archivePhotoPool.size > 1) {
                            DropdownMenuItem(
                                text = { Text("Acak Foto Arsip") },
                                onClick = {
                                    menuExpanded = false
                                    deckPhotoSeed = System.nanoTime()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Kembali ke Grid") },
                            onClick = {
                                menuExpanded = false
                                onBack()
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Pikiran\nHari Ini",
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 36.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.8).sp
            ),
            color = Color.White,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(14.dp))

        // Frosted capsule tabs: Teks / Foto / Koleksi
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DeckTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                Surface(
                    onClick = { selectedTab = tab },
                    shape = CircleShape,
                    color = when {
                        selected && isDark -> Color.White.copy(alpha = 0.28f)
                        selected -> Color.White.copy(alpha = 0.52f)
                        else -> Color.White.copy(alpha = if (isDark) 0.12f else 0.22f)
                    },
                    border = BorderStroke(
                        width = if (selected) 1.1.dp else 0.8.dp,
                        color = Color.White.copy(alpha = if (selected) 0.85f else 0.42f)
                    ),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .testTag("create_deck_tab_${tab.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isDark) Color.White else Color(0xFF233242)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Stationary outer carousel deck frame: size, position, radius, color & photo ratio remain locked across swipes
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = peekTopColor.copy(alpha = 0.85f),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .height(52.dp)
            ) {}

            Surface(
                onClick = {
                    if (entries.size > 1) {
                        scope.launch {
                            pagerState.animateScrollToPage((safeIndex + 1) % entries.size)
                        }
                    }
                },
                shape = RoundedCornerShape(28.dp),
                color = peekMiddleColor,
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.65f)),
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth(0.92f)
                    .height(68.dp)
            ) {
                if (nextEntry != null && entries.size > 1) {
                    Text(
                        text = nextEntry.headline,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isDark) Color(0xFFD1DFEE) else Color(0xFF3E4B59),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }

            // Fixed-frame front spotlight carousel card
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = cardSurface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.18f else 0.9f)),
                modifier = Modifier
                    .padding(top = 38.dp)
                    .fillMaxWidth()
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_deck_pager")
                ) { pageIndex ->
                    val entry = entries.getOrNull(pageIndex) ?: return@HorizontalPager
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.categoryLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isDark) Color(0xFFF1F7FD) else Color(0xFF1D2935),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.dateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDark) Color(0xFFA2B6CC) else Color(0xFF7B8B9A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = entry.onOpenEdit,
                                modifier = Modifier
                                    .size(40.dp)
                                    .then(
                                        if (pageIndex == safeIndex) Modifier.testTag("create_deck_edit_button")
                                        else Modifier
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Buka atau edit entri",
                                    tint = if (isDark) Color(0xFFD6E6F7) else Color(0xFF283848),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        // Fixed headline slot height so layout never shifts between pages
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                            contentAlignment = Alignment.TopStart
                        ) {
                            Text(
                                text = entry.headline,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 20.sp,
                                    lineHeight = 25.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isDark) Color(0xFF9CD4FA) else Color(0xFF24577D),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Fixed body excerpt slot height
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp),
                            contentAlignment = Alignment.TopStart
                        ) {
                            Text(
                                text = entry.body,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    lineHeight = 20.sp
                                ),
                                color = if (isDark) Color(0xFFD5E2EF) else Color(0xFF33414F),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Fixed-aspect-ratio twin thumbnails so photos never jump or resize
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            repeat(2) { slot ->
                                val path = entry.previewPaths.getOrNull(slot)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.48f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(onClick = entry.onOpenEdit)
                                ) {
                                    if (!path.isNullOrBlank()) {
                                        LocalFileImage(
                                            path = path,
                                            contentDescription = "Pratinjau ${slot + 1}",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        BotanicalThumbArtwork(
                                            variant = slot,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Dynamic indicator dots + Prev / Next controls (fixed position outside card frame)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    if (entries.size > 1) {
                        val prev = if (safeIndex == 0) entries.lastIndex else safeIndex - 1
                        scope.launch { pagerState.animateScrollToPage(prev) }
                    }
                },
                enabled = entries.size > 1,
                modifier = Modifier.testTag("create_deck_prev_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Sebelumnya",
                    tint = Color.White.copy(alpha = if (entries.size > 1) 1f else 0.45f),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Sebelumnya",
                    color = Color.White.copy(alpha = if (entries.size > 1) 1f else 0.45f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("create_deck_indicator")
            ) {
                val visibleDots = entries.size.coerceAtMost(7)
                val activeDotIndex = if (entries.size <= 7) safeIndex else {
                    ((safeIndex.toFloat() / (entries.size - 1).coerceAtLeast(1)) * (visibleDots - 1)).toInt()
                }
                repeat(visibleDots) { idx ->
                    val isDotActive = idx == activeDotIndex
                    val dotWidth by animateDpAsState(
                        targetValue = if (isDotActive) 18.dp else 7.dp,
                        label = "deck_dot_width"
                    )
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (isDotActive) 0.95f else 0.42f))
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${safeIndex + 1}/${entries.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.9f)
                )
            }

            TextButton(
                onClick = {
                    if (entries.size > 1) {
                        val next = (safeIndex + 1) % entries.size
                        scope.launch { pagerState.animateScrollToPage(next) }
                    }
                },
                enabled = entries.size > 1,
                modifier = Modifier.testTag("create_deck_next_button")
            ) {
                Text(
                    text = "Berikutnya",
                    color = Color.White.copy(alpha = if (entries.size > 1) 1f else 0.45f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Berikutnya",
                    tint = Color.White.copy(alpha = if (entries.size > 1) 1f else 0.45f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Contextual "+ Buat baru" button placed directly in the scrollable flow
        Surface(
            onClick = {
                when (selectedTab) {
                    DeckTab.TEXT -> onCreateJournal()
                    DeckTab.PHOTOS -> onUploadPhoto()
                    DeckTab.COLLECTIONS -> onAddCollection()
                }
            },
            shape = CircleShape,
            color = Color.White.copy(alpha = if (isDark) 0.92f else 0.96f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
            modifier = Modifier
                .height(48.dp)
                .testTag("create_deck_create_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = Color(0xFF182736),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Buat baru",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF182736)
                )
            }
        }
    }
}

@Composable
internal fun CreateGreetingOverviewView(
    state: UniverseUiState,
    isDark: Boolean,
    onBackToBento: () -> Unit,
    onOpenDeck: () -> Unit,
    onOpenPhotos: () -> Unit,
    onOpenProductivity: () -> Unit,
    onOpenQuickCreate: () -> Unit = {},
    onStartLunariVoice: () -> Unit = {}
) {
    BackHandler(onBack = onBackToBento)

    val locale = remember { Locale.forLanguageTag("id-ID") }
    val now = remember { Date() }
    val weekdayText = remember {
        SimpleDateFormat("EEEE", locale).format(now).replaceFirstChar { it.uppercase() }
    }
    val dayMonthText = remember {
        SimpleDateFormat("d MMM", locale).format(now).replaceFirstChar { it.uppercase() }
    }
    val greetingLines = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> "Selamat\nPagi"
            in 11..14 -> "Selamat\nSiang"
            in 15..18 -> "Selamat\nSore"
            else -> "Selamat\nMalam"
        }
    }
    val displayName = state.profile.displayName.ifBlank { "PERSUARI" }.uppercase()
    val latestExcerpt = remember(state.journals, state.notes, state.dailyReflection) {
        val journalBody = state.journals.firstOrNull()?.body?.let { RichTextCodec.toPlainText(it) }
        val noteBody = state.notes.firstOrNull()?.body?.let { RichTextCodec.toPlainText(it) }
        journalBody?.takeIf { it.isNotBlank() }
            ?: noteBody?.takeIf { it.isNotBlank() }
            ?: state.dailyReflection
    }
    val latestDate = remember(state.journals) {
        val ts = state.journals.firstOrNull()?.dateMillis ?: System.currentTimeMillis()
        formatShortDate(ts)
    }
    val overviewSeed = remember { System.currentTimeMillis() }
    val latestPhoto = remember(state.photos, overviewSeed) {
        val valid = state.photos.filter { it.filePath.isNotBlank() }
        if (valid.isEmpty()) null else valid[kotlin.random.Random(overviewSeed).nextInt(valid.size)]
    }
    val pendingTasksCount = remember(state.todoTasks) { state.todoTasks.count { !it.isCompleted } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 28.dp)
            .testTag("create_overview_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StarburstGlyph(
                color = Color.White,
                modifier = Modifier.size(42.dp)
            )
            FourDotGridButton(
                isActive = true,
                contentDescription = "Kembali ke tampilan grid",
                onClick = onBackToBento,
                modifier = Modifier.testTag("create_toggle_bento_button")
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = displayName,
            style = MaterialTheme.typography.labelMedium.copy(
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color.White.copy(alpha = 0.85f)
        )

        Spacer(Modifier.height(2.dp))

        Text(
            text = greetingLines,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 52.sp,
                lineHeight = 52.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1.6).sp
            ),
            color = Color.White.copy(alpha = 0.76f),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(22.dp))

        // Tilted scrapbook moodboard collage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .height(392.dp)
        ) {
            // Top-left tilted frosted note card
            Surface(
                onClick = onOpenDeck,
                shape = RoundedCornerShape(24.dp),
                color = if (isDark) Color(0xFF212E42).copy(alpha = 0.94f) else Color(0xFFFFF8F8).copy(alpha = 0.94f),
                shadowElevation = 8.dp,
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = if (isDark) 0.22f else 0.88f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(0.58f)
                    .height(178.dp)
                    .rotate(-5.5f)
                    .testTag("create_overview_thought_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Pikiran Hari Ini",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isDark) Color(0xFFF3F7FC) else Color(0xFF203040)
                        )
                        Text(
                            text = latestDate,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (isDark) Color(0xFFA7BAD0) else Color(0xFF7D8B98)
                        )
                    }
                    Text(
                        text = latestExcerpt,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp
                        ),
                        color = if (isDark) Color(0xFFD8E4F0) else Color(0xFF2E3D4B),
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right tilted photo highlight card
            Surface(
                onClick = onOpenPhotos,
                shape = RoundedCornerShape(26.dp),
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(y = 14.dp)
                    .fillMaxWidth(0.54f)
                    .height(228.dp)
                    .rotate(3.2f)
                    .testTag("create_overview_photo_card")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (latestPhoto != null && latestPhoto.filePath.isNotBlank()) {
                        LocalFileImage(
                            path = latestPhoto.filePath,
                            contentDescription = latestPhoto.title,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        BotanicalThumbArtwork(
                            variant = 1,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0x55182E42), Color.Transparent, Color(0x55151E26))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "Sorotan",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                        Text(
                            text = if (latestPhoto != null) formatShortDate(latestPhoto.createdAt) else latestDate,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Bottom-left crisp frosted translucent date & overview card
            Surface(
                onClick = onOpenProductivity,
                shape = RoundedCornerShape(26.dp),
                color = if (isDark) Color(0xFF1A293C).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.68f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = if (isDark) 0.28f else 0.86f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.54f)
                    .height(172.dp)
                    .testTag("create_overview_date_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = weekdayText,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                letterSpacing = (-0.5).sp
                            ),
                            color = if (isDark) Color.White else Color(0xFF141E28),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = dayMonthText,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Light,
                                fontSize = 25.sp
                            ),
                            color = if (isDark) Color(0xFFD2E2F2) else Color(0xFF283A4C)
                        )
                    }
                    Text(
                        text = if (pendingTasksCount > 0) {
                            "Ringkasan Harian • $pendingTasksCount tugas"
                        } else {
                            "Ringkasan Harian"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) Color(0xFFAAC2DA) else Color(0xFF5D7286),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        CreateFloatingActionDock(
            isDark = isDark,
            onAddClick = onOpenQuickCreate,
            onVoiceClick = onStartLunariVoice,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        )
    }
}

@Composable
internal fun CreateFloatingActionDock(
    isDark: Boolean,
    onAddClick: () -> Unit,
    onVoiceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (isDark) Color(0xFF1A293C).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.56f))
            .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.22f else 0.78f), RoundedCornerShape(22.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onAddClick,
            shape = RoundedCornerShape(16.dp),
            color = if (isDark) Color(0xFF2B435E) else Color(0xFF20384E),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("create_floating_add_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Buat konten baru",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Buat Konten",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
        Surface(
            onClick = onVoiceClick,
            shape = RoundedCornerShape(16.dp),
            color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.72f),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = if (isDark) 0.22f else 0.85f)),
            modifier = Modifier
                .height(48.dp)
                .testTag("create_floating_voice_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = "Mulai percakapan suara Lunari",
                    tint = if (isDark) Color.White else Color(0xFF20384E),
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Lunari",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isDark) Color.White else Color(0xFF20384E),
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateQuickActionSheet(
    isDark: Boolean,
    options: List<CreateOption>,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (isDark) Color(0xFF152233) else Color(0xFFF5F9FD),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("create_quick_action_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Buat Sesuatu yang Baru",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (isDark) Color.White else Color(0xFF1A2E42)
            )
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(options, key = { "sheet_${it.testTag}" }) { option ->
                    Surface(
                        onClick = {
                            onDismiss()
                            option.onClick()
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) Color(0xFF1E3046) else Color.White,
                        border = BorderStroke(0.8.dp, if (isDark) Color.White.copy(alpha = 0.12f) else Color(0xFFDCE7F2)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_${option.testTag}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(option.tintColor.copy(alpha = if (isDark) 0.28f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = option.title,
                                    tint = if (isDark) Color.White else option.tintColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isDark) Color.White else Color(0xFF1A2E42)
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isDark) Color(0xFFAFC4D9) else Color(0xFF566E84),
                                    maxLines = 1,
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

@Composable
internal fun StarburstGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.45f
        val stroke = size.minDimension * 0.088f
        val rays = 10
        for (i in 0 until rays) {
            val angle = (i * 2.0 * PI) / rays
            val end = Offset(
                x = center.x + (cos(angle) * radius).toFloat(),
                y = center.y + (sin(angle) * radius).toFloat()
            )
            drawLine(
                color = color,
                start = center,
                end = end,
                strokeWidth = stroke,
                cap = StrokeCap.Butt
            )
        }
        drawCircle(color = color, radius = stroke * 0.85f, center = center)
    }
}

@Composable
internal fun FourDotGridButton(
    isActive: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.White.copy(alpha = if (isActive) 0.42f else 0.24f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (isActive) 0.85f else 0.56f)),
        modifier = modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(16.dp)) {
                val dotRadius = size.minDimension * 0.14f
                val positions = listOf(0.28f, 0.72f)
                positions.forEach { rx ->
                    positions.forEach { ry ->
                        drawCircle(
                            color = Color.White,
                            radius = dotRadius,
                            center = Offset(size.width * rx, size.height * ry)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.size(0.dp))
        }
    }
}

@Composable
internal fun StackedDocumentIllustration(
    lineTint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val pageW = size.width * 0.52f
        val pageH = size.height * 0.86f
        val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

        rotate(degrees = -9f, pivot = Offset(size.width * 0.34f, size.height * 0.52f)) {
            val left = size.width * 0.08f
            val top = size.height * 0.08f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.92f),
                topLeft = Offset(left, top),
                size = Size(pageW, pageH),
                cornerRadius = corner
            )
            for (i in 1..4) {
                val y = top + pageH * (i * 0.19f)
                drawLine(
                    color = lineTint.copy(alpha = 0.55f),
                    start = Offset(left + pageW * 0.16f, y),
                    end = Offset(left + pageW * (if (i == 4) 0.62f else 0.84f), y),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        rotate(degrees = 10f, pivot = Offset(size.width * 0.68f, size.height * 0.54f)) {
            val left = size.width * 0.42f
            val top = size.height * 0.12f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.96f),
                topLeft = Offset(left, top),
                size = Size(pageW, pageH),
                cornerRadius = corner
            )
            for (i in 1..4) {
                val y = top + pageH * (i * 0.19f)
                drawLine(
                    color = lineTint.copy(alpha = 0.65f),
                    start = Offset(left + pageW * 0.16f, y),
                    end = Offset(left + pageW * (if (i == 4) 0.58f else 0.84f), y),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
internal fun AudioWaveformGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    val heights = remember {
        listOf(0.28f, 0.56f, 0.40f, 0.86f, 0.62f, 0.98f, 0.52f, 0.84f, 0.44f, 0.72f, 0.36f, 0.58f, 0.28f)
    }
    Canvas(modifier = modifier) {
        val barWidth = (size.width / (heights.size * 1.9f)).coerceAtLeast(2.5.dp.toPx())
        val gap = (size.width - barWidth * heights.size) / (heights.size - 1).coerceAtLeast(1)
        val centerY = size.height / 2f
        heights.forEachIndexed { index, ratio ->
            val h = size.height * ratio
            val x = index * (barWidth + gap) + barWidth / 2f
            drawLine(
                color = color,
                start = Offset(x, centerY - h / 2f),
                end = Offset(x, centerY + h / 2f),
                strokeWidth = barWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
internal fun BotanicalThumbArtwork(
    variant: Int,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (variant == 0) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFCD9EC), Color(0xFFFFE5A6), Color(0xFFFFBF73)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
            val blossomCenter = Offset(size.width * 0.48f, size.height * 0.44f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF5CC), Color.Transparent),
                    center = blossomCenter,
                    radius = size.minDimension * 0.65f
                ),
                center = blossomCenter,
                radius = size.minDimension * 0.65f
            )
            for (angleDeg in listOf(-40f, -15f, 10f, 38f, 140f, 165f, 195f)) {
                val rad = angleDeg * PI / 180.0
                drawLine(
                    color = Color(0xFFE5592F).copy(alpha = 0.82f),
                    start = blossomCenter,
                    end = Offset(
                        blossomCenter.x + (cos(rad) * size.minDimension * 0.28f).toFloat(),
                        blossomCenter.y + (sin(rad) * size.minDimension * 0.28f).toFloat()
                    ),
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            drawLine(
                color = Color(0xFFB3572C),
                start = blossomCenter,
                end = Offset(size.width * 0.56f, size.height),
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
        } else {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF7FAFD9), Color(0xFFA8C6E4), Color(0xFFDFB8CF)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
            val blooms = listOf(
                Triple(0.28f, 0.58f, Color(0xFFF18D8B)),
                Triple(0.50f, 0.42f, Color(0xFFF6A57D)),
                Triple(0.72f, 0.56f, Color(0xFFEA7F98))
            )
            blooms.forEach { (rx, ry, tint) ->
                val cx = size.width * rx
                val cy = size.height * ry
                drawLine(
                    color = Color(0xFF4F7B64),
                    start = Offset(cx, cy + 6.dp.toPx()),
                    end = Offset(cx + (0.5f - rx) * 14.dp.toPx(), size.height),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = tint.copy(alpha = 0.92f),
                    radius = size.minDimension * 0.14f,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}
