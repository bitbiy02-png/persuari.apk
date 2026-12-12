package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MediaItemEntity
import com.example.data.local.TodoTaskEntity
import com.example.ui.UniverseUiState
import com.example.ui.components.LocalFileImage
import com.example.ui.components.formatShortDate
import com.example.ui.navigation.LibrarySections
import com.example.ui.theme.LocalUniverseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CreateOption(
    val title: String,
    val subtitle: String,
    val badge: String,
    val tintColor: Color,
    val icon: ImageVector,
    val testTag: String,
    val onClick: () -> Unit
)

internal enum class CreateWorkspaceMode {
    BENTO,
    DECK,
    OVERVIEW
}

internal enum class CreateFilter(val label: String) {
    ALL("Semua"),
    WRITING("Tulisan"),
    MEDIA("Media"),
    TASKS("Tugas"),
    SCHOOL("Sekolah")
}

@Composable
fun CreateScreen(
    onUploadPhoto: () -> Unit,
    onUploadVideo: () -> Unit,
    onWriteNote: () -> Unit,
    onWriteArticle: () -> Unit,
    onCreateJournal: () -> Unit,
    onAddCollection: () -> Unit,
    onCreateSketch: () -> Unit,
    onOpenSection: (String) -> Unit,
    onOpenProductivity: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenSpatialGallery: () -> Unit = { onOpenSection(LibrarySections.JOURNAL) },
    onOpenSchoolHub: () -> Unit = {},
    onCreateCornellNote: () -> Unit = {},
    onOpenLearningArchive: () -> Unit = {},
    onOpenNotesDashboard: () -> Unit = {},
    state: UniverseUiState = UniverseUiState(),
    onOpenJournalDetail: (Long) -> Unit = { onCreateJournal() },
    onOpenArticleReader: (Long) -> Unit = { onWriteNote() },
    onOpenMediaDetail: (Long) -> Unit = { onOpenSection(LibrarySections.PHOTOS) },
    onOpenCollectionDetail: (Long) -> Unit = { onOpenSection(LibrarySections.COLLECTIONS) },
    onToggleTodo: (TodoTaskEntity) -> Unit = { onOpenProductivity() },
    onStartLunariVoice: () -> Unit = {}
) {
    val uColors = LocalUniverseColors.current
    val isDark = uColors.isDark
    var workspaceMode by rememberSaveable { mutableStateOf(CreateWorkspaceMode.BENTO) }
    var selectedFilter by rememberSaveable { mutableStateOf(CreateFilter.ALL) }
    var showQuickCreateSheet by rememberSaveable { mutableStateOf(false) }

    val studioOptions = remember(
        isDark,
        onCreateJournal,
        onWriteNote,
        onWriteArticle,
        onCreateSketch,
        onUploadPhoto,
        onUploadVideo,
        onAddCollection,
        onCreateCornellNote,
        onOpenLearningArchive
    ) {
        listOf(
            CreateOption(
                title = "Buat Jurnal",
                subtitle = "Catat hari, suasana hati, dan peristiwa penting",
                badge = "JURNAL",
                tintColor = Color(0xFF3E7FA6),
                icon = Icons.Outlined.Book,
                testTag = "create_journal",
                onClick = onCreateJournal
            ),
            CreateOption(
                title = "Tulis Catatan",
                subtitle = "Fragmen ide, kutipan buku, atau refleksi singkat",
                badge = "CATATAN",
                tintColor = Color(0xFF6B8442),
                icon = Icons.AutoMirrored.Outlined.StickyNote2,
                testTag = "create_write_note",
                onClick = onWriteNote
            ),
            CreateOption(
                title = "Tulis Artikel & Esai",
                subtitle = "Susun tulisan panjang berformat rapi atau PDF",
                badge = "ESAI",
                tintColor = Color(0xFF8C4682),
                icon = Icons.AutoMirrored.Outlined.Article,
                testTag = "create_write_article",
                onClick = onWriteArticle
            ),
            CreateOption(
                title = "Papan Sketsa",
                subtitle = "Coretan bebas, diagram, dan gambar cepat",
                badge = "SKETSA",
                tintColor = Color(0xFF5D6BC0),
                icon = Icons.Outlined.Draw,
                testTag = "create_sketch",
                onClick = onCreateSketch
            ),
            CreateOption(
                title = "Unggah Foto",
                subtitle = "Simpan momen potret atau lanskap ke arsip",
                badge = "FOTO",
                tintColor = Color(0xFFBA657B),
                icon = Icons.Outlined.AddPhotoAlternate,
                testTag = "create_upload_photo",
                onClick = onUploadPhoto
            ),
            CreateOption(
                title = "Unggah Video",
                subtitle = "Tambahkan rekaman kenangan ke koleksi visual",
                badge = "VIDEO",
                tintColor = Color(0xFF9C7244),
                icon = Icons.Outlined.VideoLibrary,
                testTag = "create_upload_video",
                onClick = onUploadVideo
            ),
            CreateOption(
                title = "Buat Koleksi",
                subtitle = "Kurasi tulisan, foto, dan tautan bertema sama",
                badge = "KOLEKSI",
                tintColor = Color(0xFF3F8776),
                icon = Icons.Outlined.CollectionsBookmark,
                testTag = "create_collection",
                onClick = onAddCollection
            ),
            CreateOption(
                title = "Catatan Cornell",
                subtitle = "Format belajar cue, catatan utama, dan ringkasan",
                badge = "SEKOLAH",
                tintColor = Color(0xFF3A739C),
                icon = Icons.AutoMirrored.Outlined.EventNote,
                testTag = "create_cornell_note",
                onClick = onCreateCornellNote
            ),
            CreateOption(
                title = "Arsip & Pindai Materi",
                subtitle = "Kelola dokumen, rangkuman, dan bahan belajar",
                badge = "ARSIP",
                tintColor = Color(0xFF6B5B9A),
                icon = Icons.Outlined.DocumentScanner,
                testTag = "create_learning_archive",
                onClick = onOpenLearningArchive
            )
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CreateAtmosphereBackdrop(
            mode = workspaceMode,
            isDark = isDark,
            modifier = Modifier.fillMaxSize()
        )

        Crossfade(
            targetState = workspaceMode,
            animationSpec = tween(durationMillis = 280),
            label = "create_workspace_mode"
        ) { mode ->
            when (mode) {
                CreateWorkspaceMode.BENTO -> {
                    CreateBentoView(
                        state = state,
                        isDark = isDark,
                        selectedFilter = selectedFilter,
                        onSelectFilter = { selectedFilter = it },
                        studioOptions = studioOptions,
                        onOpenDeck = { workspaceMode = CreateWorkspaceMode.DECK },
                        onOpenOverview = { workspaceMode = CreateWorkspaceMode.OVERVIEW },
                        onOpenProductivity = onOpenProductivity,
                        onToggleTodo = onToggleTodo,
                        onOpenNotesDashboard = onOpenNotesDashboard,
                        onWriteArticle = onWriteArticle,
                        onUploadPhoto = onUploadPhoto,
                        onUploadVideo = onUploadVideo,
                        onOpenSection = onOpenSection,
                        onStartLunariVoice = onStartLunariVoice,
                        onOpenSpatialGallery = onOpenSpatialGallery,
                        onOpenSchoolHub = onOpenSchoolHub,
                        onOpenBrowser = onOpenBrowser,
                        onOpenQuickCreate = { showQuickCreateSheet = true }
                    )
                }

                CreateWorkspaceMode.DECK -> {
                    CreateThoughtDeckView(
                        state = state,
                        isDark = isDark,
                        onBack = { workspaceMode = CreateWorkspaceMode.BENTO },
                        onCreateJournal = onCreateJournal,
                        onUploadPhoto = onUploadPhoto,
                        onAddCollection = onAddCollection,
                        onOpenJournalDetail = onOpenJournalDetail,
                        onOpenArticleReader = onOpenArticleReader,
                        onOpenMediaDetail = onOpenMediaDetail,
                        onOpenCollectionDetail = onOpenCollectionDetail,
                        onOpenNotesDashboard = onOpenNotesDashboard
                    )
                }

                CreateWorkspaceMode.OVERVIEW -> {
                    CreateGreetingOverviewView(
                        state = state,
                        isDark = isDark,
                        onBackToBento = { workspaceMode = CreateWorkspaceMode.BENTO },
                        onOpenDeck = { workspaceMode = CreateWorkspaceMode.DECK },
                        onOpenPhotos = {
                            if (state.photos.isNotEmpty()) onOpenSection(LibrarySections.PHOTOS)
                            else onUploadPhoto()
                        },
                        onOpenProductivity = onOpenProductivity,
                        onOpenQuickCreate = { showQuickCreateSheet = true },
                        onStartLunariVoice = onStartLunariVoice
                    )
                }
            }
        }
    }

    if (showQuickCreateSheet) {
        CreateQuickActionSheet(
            isDark = isDark,
            options = studioOptions,
            onDismiss = { showQuickCreateSheet = false }
        )
    }
}

@Composable
private fun CreateBentoView(
    state: UniverseUiState,
    isDark: Boolean,
    selectedFilter: CreateFilter,
    onSelectFilter: (CreateFilter) -> Unit,
    studioOptions: List<CreateOption>,
    onOpenDeck: () -> Unit,
    onOpenOverview: () -> Unit,
    onOpenProductivity: () -> Unit,
    onToggleTodo: (TodoTaskEntity) -> Unit,
    onOpenNotesDashboard: () -> Unit,
    onWriteArticle: () -> Unit,
    onUploadPhoto: () -> Unit,
    onUploadVideo: () -> Unit,
    onOpenSection: (String) -> Unit,
    onStartLunariVoice: () -> Unit,
    onOpenSpatialGallery: () -> Unit,
    onOpenSchoolHub: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenQuickCreate: () -> Unit
) {
    val todayLabel = remember {
        val locale = Locale.forLanguageTag("id-ID")
        SimpleDateFormat("d MMM yyyy", locale).format(Date())
    }
    val latestThoughtDate = remember(state.journals, state.notes) {
        val ts = maxOf(
            state.journals.maxOfOrNull { it.dateMillis } ?: 0L,
            state.notes.maxOfOrNull { it.createdAt } ?: 0L
        )
        if (ts > 0L) formatShortDate(ts) else todayLabel
    }
    val bentoPhotoSeed = remember { System.currentTimeMillis() }
    val randomizedBentoPhotos = remember(state.photos, bentoPhotoSeed) {
        state.photos.filter { it.filePath.isNotBlank() }.shuffled(kotlin.random.Random(bentoPhotoSeed))
    }
    val latestPhoto = randomizedBentoPhotos.firstOrNull() ?: state.photos.firstOrNull()
    val latestVideo = state.videos.firstOrNull()
    val fallbackSnapshotPhoto = randomizedBentoPhotos.getOrNull(1) ?: latestPhoto

    val visibleLeftTasks = selectedFilter == CreateFilter.ALL || selectedFilter == CreateFilter.TASKS
    val visibleLeftNotes = selectedFilter == CreateFilter.ALL || selectedFilter == CreateFilter.WRITING || selectedFilter == CreateFilter.SCHOOL
    val visibleLeftSnapshots = selectedFilter == CreateFilter.ALL || selectedFilter == CreateFilter.MEDIA

    val visibleRightThought = selectedFilter == CreateFilter.ALL || selectedFilter == CreateFilter.WRITING || selectedFilter == CreateFilter.TASKS
    val visibleRightVoice = selectedFilter == CreateFilter.ALL || selectedFilter == CreateFilter.MEDIA || selectedFilter == CreateFilter.TASKS
    val visibleRightHighlights = selectedFilter == CreateFilter.ALL || selectedFilter == CreateFilter.MEDIA
    val visibleRightEssays = selectedFilter == CreateFilter.ALL || selectedFilter == CreateFilter.WRITING || selectedFilter == CreateFilter.SCHOOL

    val filteredStudioOptions = remember(selectedFilter, studioOptions) {
        when (selectedFilter) {
            CreateFilter.ALL -> studioOptions
            CreateFilter.WRITING -> studioOptions.filter {
                it.testTag in setOf("create_journal", "create_write_note", "create_write_article")
            }
            CreateFilter.MEDIA -> studioOptions.filter {
                it.testTag in setOf("create_upload_photo", "create_upload_video", "create_sketch", "create_collection")
            }
            CreateFilter.TASKS -> studioOptions.filter {
                it.testTag in setOf("create_journal", "create_write_note", "create_collection")
            }
            CreateFilter.SCHOOL -> studioOptions.filter {
                it.testTag in setOf("create_cornell_note", "create_learning_archive", "create_write_article", "create_write_note")
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("create_screen")
            .statusBarsPadding()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: Starburst glyph + 4-dot overview toggle
        item(key = "create_top_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StarburstGlyph(
                    color = Color.White,
                    modifier = Modifier.size(42.dp)
                )
                FourDotGridButton(
                    isActive = false,
                    contentDescription = "Buka ringkasan pagi",
                    onClick = onOpenOverview,
                    modifier = Modifier.testTag("create_toggle_overview_button")
                )
            }
        }

        // Bold title matching "Your Notes"
        item(key = "create_heading") {
            Text(
                text = "Ruang Kreasi",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 35.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.8).sp
                ),
                color = Color.White,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Horizontal capsule filter chips with butter-yellow active state
        item(key = "create_filter_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(CreateFilter.entries, key = { it.name }) { filter ->
                    val selected = filter == selectedFilter
                    Surface(
                        onClick = { onSelectFilter(filter) },
                        shape = CircleShape,
                        color = when {
                            selected -> Color(0xFFFFF176)
                            isDark -> Color.White.copy(alpha = 0.14f)
                            else -> Color.White.copy(alpha = 0.24f)
                        },
                        border = if (selected) {
                            null
                        } else {
                            BorderStroke(0.9.dp, Color.White.copy(alpha = if (isDark) 0.26f else 0.58f))
                        },
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .testTag("create_filter_${filter.name.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = when {
                                    selected -> Color(0xFF1A2530)
                                    isDark -> Color(0xFFEAF2FA)
                                    else -> Color(0xFF223548)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Asymmetric 2-column pastel masonry bento collage
        item(key = "create_bento_grid") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Left column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (visibleLeftTasks) {
                        BentoChecklistCard(
                            tasks = state.todoTasks,
                            isDark = isDark,
                            onToggleTodo = onToggleTodo,
                            onOpenProductivity = onOpenProductivity
                        )
                    }
                    if (visibleLeftNotes) {
                        BentoNotesStackCard(
                            count = state.notes.size,
                            isDark = isDark,
                            onClick = onOpenNotesDashboard
                        )
                    }
                    if (visibleLeftSnapshots) {
                        BentoSnapshotsCard(
                            video = latestVideo,
                            fallbackPhoto = fallbackSnapshotPhoto,
                            videoCount = state.videos.size,
                            defaultDate = todayLabel,
                            isDark = isDark,
                            onClick = {
                                if (state.videos.isNotEmpty()) onOpenSection(LibrarySections.VIDEOS)
                                else onUploadVideo()
                            }
                        )
                    }
                }

                // Right column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (visibleRightThought) {
                        BentoThoughtCard(
                            dateLabel = latestThoughtDate,
                            isDark = isDark,
                            onClick = onOpenDeck
                        )
                    }
                    if (visibleRightVoice) {
                        BentoVoiceWaveformCard(
                            isDark = isDark,
                            onClick = onStartLunariVoice
                        )
                    }
                    if (visibleRightHighlights) {
                        BentoHighlightsCard(
                            photo = latestPhoto,
                            photoCount = state.photos.size,
                            defaultDate = todayLabel,
                            isDark = isDark,
                            onClick = {
                                if (state.photos.isNotEmpty()) onOpenSection(LibrarySections.PHOTOS)
                                else onUploadPhoto()
                            }
                        )
                    }
                    if (visibleRightEssays) {
                        BentoEssayPdfCard(
                            count = state.articles.size,
                            isDark = isDark,
                            onClick = onWriteArticle
                        )
                    }
                }
            }
        }

        // Contextual inline quick-create + Lunari voice bar (scrolls with content)
        item(key = "create_contextual_actions") {
            CreateFloatingActionDock(
                isDark = isDark,
                onAddClick = onOpenQuickCreate,
                onVoiceClick = onStartLunariVoice,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }

        // Studio shortcuts header
        item(key = "create_studio_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Studio & Pintasan",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = if (isDark) Color(0xFFF0F6FC) else Color(0xFF1A2D42)
                )
                Text(
                    text = "${filteredStudioOptions.size} alat",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isDark) Color(0xFFC4D7EA) else Color(0xFF334C63)
                )
            }
        }

        // Compact frosted rows preserving every Persuari creation action & testTag
        items(filteredStudioOptions, key = { it.testTag }) { option ->
            FrostedStudioActionRow(
                option = option,
                isDark = isDark,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Quick workspace links row
        item(key = "create_workspace_links") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickLinks = listOf(
                    Triple("Dashboard Catatan", Icons.Outlined.FolderOpen, onOpenNotesDashboard),
                    Triple("Galeri 3D", Icons.Outlined.ViewInAr, onOpenSpatialGallery),
                    Triple("Menu Sekolah", Icons.Outlined.School, onOpenSchoolHub),
                    Triple("Peramban", Icons.Outlined.Public, onOpenBrowser)
                )
                items(quickLinks, key = { it.first }) { (label, icon, action) ->
                    Surface(
                        onClick = action,
                        shape = CircleShape,
                        color = if (isDark) Color(0xFF1A283A).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.56f),
                        border = BorderStroke(0.9.dp, Color.White.copy(alpha = if (isDark) 0.18f else 0.72f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isDark) Color(0xFFCDE2F6) else Color(0xFF24435E),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (isDark) Color(0xFFEAF3FC) else Color(0xFF1F384E)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoChecklistCard(
    tasks: List<TodoTaskEntity>,
    isDark: Boolean,
    onToggleTodo: (TodoTaskEntity) -> Unit,
    onOpenProductivity: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF28584C), Color(0xFF1F423B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF8CD1BD), Color(0xFFB3E1D4)))
    }
    val ink = if (isDark) Color(0xFFE9FBF5) else Color(0xFF123029)
    val previewTasks = remember(tasks) { tasks.take(3) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush)
            .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.2f else 0.55f), shape)
            .clickable(onClick = onOpenProductivity)
            .padding(horizontal = 12.dp, vertical = 16.dp)
            .testTag("create_bento_checklist_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Daftar\nTugas",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 21.sp,
                    lineHeight = 25.sp
                ),
                color = ink,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            if (previewTasks.isEmpty()) {
                val hints = listOf("Tulis refleksi", "Rapikan catatan", "Atur jadwal")
                hints.forEachIndexed { idx, label ->
                    ChecklistPillRow(
                        label = label,
                        checked = idx == 0,
                        isDark = isDark,
                        onClick = onOpenProductivity
                    )
                }
            } else {
                previewTasks.forEach { task ->
                    ChecklistPillRow(
                        label = task.title,
                        checked = task.isCompleted,
                        isDark = isDark,
                        onClick = { onToggleTodo(task) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistPillRow(
    label: String,
    checked: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val pillBg = when {
        checked && isDark -> Color(0xFF4C927E)
        checked -> Color(0xFF4F8776)
        else -> Color.White.copy(alpha = if (isDark) 0.08f else 0.16f)
    }
    val pillBorder = when {
        checked -> Color.Transparent
        isDark -> Color(0xFFAADCC9).copy(alpha = 0.4f)
        else -> Color(0xFF427768).copy(alpha = 0.35f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(pillBg)
            .border(0.8.dp, pillBorder, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (checked) Color.White else Color.Transparent)
                .border(
                    width = 1.dp,
                    color = if (checked) Color.White else if (isDark) Color(0xFFD6F3E9) else Color(0xFF1F4238),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selesai",
                    tint = Color(0xFF3E7262),
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.5.sp,
                fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
            ),
            color = when {
                checked -> Color.White
                isDark -> Color(0xFFE9FBF5)
                else -> Color(0xFF15342C)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BentoThoughtCard(
    dateLabel: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF284664), Color(0xFF1E364F)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFD9EEFC), Color(0xFFEBF6FF)))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(146.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, Color.White.copy(alpha = if (isDark) 0.24f else 0.78f), shape)
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag("create_thought_card")
    ) {
        Text(
            text = "Pikiran\nHari\nIni",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 26.sp,
                letterSpacing = (-0.4).sp
            ),
            color = if (isDark) Color(0xFFEAF5FF) else Color(0xFF20537A),
            modifier = Modifier.align(Alignment.TopStart)
        )
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (isDark) Color(0xFFB3CFE8) else Color(0xFF6B8DA8),
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}

@Composable
private fun BentoVoiceWaveformCard(
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val bgBrush = if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xFF3A447B), Color(0xFF474E8A)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFB7C6F8), Color(0xFFC5C7F9)))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .clip(shape)
            .background(bgBrush)
            .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.22f else 0.65f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("create_voice_waveform_card"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Panggil suara Lunari",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            AudioWaveformGlyph(
                color = Color.White.copy(alpha = 0.95f),
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
            )
        }
        Text(
            text = "Suara Lunari",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1
        )
    }
}

@Composable
private fun BentoNotesStackCard(
    count: Int,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF424E2D), Color(0xFF333D23)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFE4F0C1), Color(0xFFD5E6AC)))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(118.dp)
            .clip(shape)
            .background(bgBrush)
            .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.2f else 0.68f), shape)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("create_bento_notes_card")
    ) {
        StackedDocumentIllustration(
            lineTint = if (isDark) Color(0xFF9EB374) else Color(0xFFB7C88B),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = 76.dp, height = 52.dp)
        )
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = "Catatan",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.5).sp
                ),
                color = if (isDark) Color(0xFFEAF4CF) else Color(0xFF6B7B3E),
                maxLines = 1
            )
            if (count > 0) {
                Text(
                    text = "$count tersimpan",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (isDark) Color(0xFFC7D8A0) else Color(0xFF6D7E44).copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun BentoHighlightsCard(
    photo: MediaItemEntity?,
    photoCount: Int,
    defaultDate: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(174.dp)
            .testTag("create_bento_highlights_card")
    ) {
        // Subtle peeking blush layer at top-right echoing reference collage
        Box(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(34.dp)
                .align(Alignment.TopEnd)
                .offset(x = (-2).dp, y = (-4).dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (isDark) Color(0xFF6E435A) else Color(0xFFF3B3C7))
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 4.dp)
                .clip(shape)
                .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.24f else 0.65f), shape)
                .clickable(onClick = onClick)
        ) {
            if (photo != null && photo.filePath.isNotBlank()) {
                LocalFileImage(
                    path = photo.filePath,
                    contentDescription = photo.title,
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
                            colors = listOf(
                                Color(0x52183044),
                                Color.Transparent,
                                Color(0x7814212D)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = "Sorotan",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Text(
                    text = if (photo != null) formatShortDate(photo.createdAt) else defaultDate,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.84f)
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF131D24).copy(alpha = 0.56f),
                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.24f))
                ) {
                    Text(
                        text = if (photoCount > 0) "+$photoCount" else "Baru",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF131D24).copy(alpha = 0.56f),
                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.24f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Photo,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "Foto",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoSnapshotsCard(
    video: MediaItemEntity?,
    fallbackPhoto: MediaItemEntity?,
    videoCount: Int,
    defaultDate: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val previewPath = remember(video, fallbackPhoto) {
        when {
            video != null && video.thumbnailPath.isNotBlank() -> video.thumbnailPath
            fallbackPhoto != null && fallbackPhoto.filePath.isNotBlank() -> fallbackPhoto.filePath
            else -> ""
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(174.dp)
            .testTag("create_bento_snapshots_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 6.dp)
                .clip(shape)
                .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.22f else 0.55f), shape)
                .clickable(onClick = onClick)
        ) {
            if (previewPath.isNotBlank()) {
                LocalFileImage(
                    path = previewPath,
                    contentDescription = video?.title ?: "Rekaman",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                BotanicalThumbArtwork(
                    variant = 0,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x66291C10),
                                Color.Transparent,
                                Color(0x881A140E)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = "Rekaman",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Text(
                    text = if (video != null) formatShortDate(video.createdAt) else defaultDate,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.82f)
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFF1A1510).copy(alpha = 0.58f),
                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.24f)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = if (videoCount > 0) "+$videoCount" else "+Video",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun BentoEssayPdfCard(
    count: Int,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    val bgBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF4B3763), Color(0xFF3B2B4F)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFDFCEF5), Color(0xFFEAD7F2)))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(shape)
            .background(bgBrush)
            .border(0.9.dp, Color.White.copy(alpha = if (isDark) 0.22f else 0.7f), shape)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("create_bento_essay_card")
    ) {
        StackedDocumentIllustration(
            lineTint = if (isDark) Color(0xFFC0A3DF) else Color(0xFFCBB6DF),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = 76.dp, height = 50.dp)
        )
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(
                text = "Esai",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.5).sp
                ),
                color = if (isDark) Color(0xFFF3DCF8) else Color(0xFF8C367E),
                maxLines = 1
            )
            if (count > 0) {
                Text(
                    text = "$count artikel",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (isDark) Color(0xFFD9BBE2) else Color(0xFF8C367E).copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun FrostedStudioActionRow(
    option: CreateOption,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Surface(
        onClick = option.onClick,
        shape = shape,
        color = if (isDark) Color(0xFF172436).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.62f),
        border = BorderStroke(0.9.dp, Color.White.copy(alpha = if (isDark) 0.16f else 0.78f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .testTag(option.testTag)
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
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(option.tintColor.copy(alpha = if (isDark) 0.28f else 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = option.icon,
                    contentDescription = option.title,
                    tint = if (isDark) Color.White else option.tintColor,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = option.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isDark) Color(0xFFF1F7FD) else Color(0xFF1B3043),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = if (isDark) Color(0xFFB3C7DC) else Color(0xFF4B647A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = if (isDark) Color(0xFFA9C0D6) else Color(0xFF5A758D),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
