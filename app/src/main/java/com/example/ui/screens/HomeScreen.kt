package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.content.ExploreCatalog
import com.example.data.local.*
import com.example.ui.UniverseUiState
import com.example.ui.components.*
import com.example.ui.navigation.LibrarySections
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val CoralAlertBadge = Color(0xFFEF5B55)
private val EmberHighlight = Color(0xFFFF8A5B)
private val WarmGoldSticker = Color(0xFFF6DF96)

private data class HomeHeroSlide(
    val badge: String,
    val chips: List<String>,
    val title: String,
    val description: String,
    val primaryLabel: String,
    val secondaryLabel: String,
    val coverPath: String?,
    val paletteColors: List<Color>,
    val onPrimary: () -> Unit,
    val onSecondary: () -> Unit
)

private data class HomeShowcaseCardData(
    val id: String,
    val code: String,
    val title: String,
    val subtitle: String,
    val accentColors: List<Color>,
    val icon: ImageVector,
    val testTag: String?,
    val onClick: () -> Unit
)

@Composable
fun HomeScreen(
    state: UniverseUiState,
    onOpenCreate: () -> Unit,
    onOpenJournalEditor: (Long) -> Unit,
    onOpenJournalDetail: (Long) -> Unit,
    onOpenMediaDetail: (Long) -> Unit,
    onOpenArticleReader: (Long) -> Unit,
    onOpenCollectionDetail: (Long) -> Unit,
    onOpenLibrarySection: (String) -> Unit,
    onOpenExplore: () -> Unit,
    onOpenProductivity: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenLibrary: () -> Unit = { onOpenLibrarySection(LibrarySections.JOURNAL) },
    onOpenProfile: () -> Unit = {},
    onOpenSpatialGallery: () -> Unit = { onOpenLibrarySection(LibrarySections.JOURNAL) },
    onOpenSchoolHub: () -> Unit = {},
    onOpenThemeStudio: () -> Unit = {},
    onOpenLunariStudio: () -> Unit = {},
    onOpenLunariChess: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenBook: (String) -> Unit = {},
    onOpenMovieDetail: (Long) -> Unit = {},
    onOpenExploreTopic: (String) -> Unit = {},
    onToggleTodo: (TodoTaskEntity) -> Unit = {},
    onOpenDreamWall: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uColors = LocalUniverseColors.current
    val greeting = timeGreeting()

    var cardCovers by remember { mutableStateOf<Map<String, HomeCardCoverConfig>>(HomeCardCoverStore.loadAll(context)) }
    var pendingCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCardLabel by rememberSaveable { mutableStateOf("") }
    var pendingAspectRatio by rememberSaveable { mutableFloatStateOf(1.4f) }

    var editorCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var editorCardLabel by rememberSaveable { mutableStateOf("") }
    var editorAspectRatio by rememberSaveable { mutableFloatStateOf(1.4f) }
    var editorStagedPath by rememberSaveable { mutableStateOf<String?>(null) }
    var editorExistingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var editorError by rememberSaveable { mutableStateOf<String?>(null) }
    var isStagingCover by remember { mutableStateOf(false) }
    var isSavingCover by remember { mutableStateOf(false) }

    fun closeCoverEditor() {
        val stagedToClean = editorStagedPath
        editorCardId = null
        editorCardLabel = ""
        editorStagedPath = null
        editorExistingPath = null
        editorError = null
        if (!stagedToClean.isNullOrBlank()) {
            scope.launch(Dispatchers.IO) {
                HomeCardCoverStore.cleanupStagedCover(context, stagedToClean)
            }
        }
    }

    val coverPicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            val targetId = pendingCardId ?: editorCardId
            val targetLabel = if (pendingCardId != null) pendingCardLabel else editorCardLabel
            val targetRatio = if (pendingCardId != null) pendingAspectRatio else editorAspectRatio
            pendingCardId = null
            if (targetId != null) {
                scope.launch {
                    isStagingCover = true
                    editorError = null
                    val stagedResult = withContext(Dispatchers.IO) {
                        HomeCardCoverStore.stagePickedCoverImage(context, uri)
                    }
                    isStagingCover = false
                    stagedResult.onSuccess { newStagedPath ->
                        val previousStaged = editorStagedPath
                        editorCardId = targetId
                        editorCardLabel = targetLabel
                        editorAspectRatio = targetRatio
                        editorStagedPath = newStagedPath
                        editorExistingPath = cardCovers[targetId]?.imagePath
                        editorError = null
                        if (!previousStaged.isNullOrBlank() && previousStaged != newStagedPath) {
                            withContext(Dispatchers.IO) {
                                HomeCardCoverStore.cleanupStagedCover(context, previousStaged)
                            }
                        }
                    }.onFailure { err ->
                        val msg = SafeImageProcessor.describeError(err)
                        if (editorCardId != null) {
                            editorError = msg
                        }
                        android.widget.Toast.makeText(
                            context,
                            "Tidak bisa memuat gambar sampul: $msg",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        },
        onError = { errMsg ->
            pendingCardId = null
            if (editorCardId != null) {
                editorError = errMsg
            }
            android.widget.Toast.makeText(
                context,
                errMsg,
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    )

    fun requestChangeCover(cardId: String, cardLabel: String, aspectRatio: Float) {
        pendingCardId = cardId
        pendingCardLabel = cardLabel
        pendingAspectRatio = aspectRatio
        coverPicker.launchGallery()
    }

    fun requestAdjustCover(cardId: String, cardLabel: String, aspectRatio: Float) {
        val existing = cardCovers[cardId] ?: return
        if (!existing.isActive) return
        val oldStaged = editorStagedPath
        editorCardId = cardId
        editorCardLabel = cardLabel
        editorAspectRatio = aspectRatio
        editorStagedPath = null
        editorExistingPath = existing.imagePath
        editorError = null
        if (!oldStaged.isNullOrBlank()) {
            scope.launch(Dispatchers.IO) {
                HomeCardCoverStore.cleanupStagedCover(context, oldStaged)
            }
        }
    }

    fun requestRemoveCover(cardId: String) {
        scope.launch {
            val updated = withContext(Dispatchers.IO) {
                runCatching { HomeCardCoverStore.removeCover(context, cardId) }.getOrNull()
            }
            if (updated != null) {
                cardCovers = updated
            }
        }
    }
    val featuredPhoto = remember(state.photos) {
        state.photos.firstOrNull { it.isFavorite } ?: state.photos.firstOrNull()
    }
    val secondaryArchiveCover = remember(state.photos, state.videos, featuredPhoto?.id) {
        val altPhoto = state.photos.firstOrNull {
            it.id != featuredPhoto?.id && it.filePath.isNotBlank()
        }?.filePath
        val videoThumb = state.videos.firstOrNull { it.thumbnailPath.isNotBlank() }?.thumbnailPath
        altPhoto ?: videoThumb ?: featuredPhoto?.filePath
    }
    val latestArticle = remember(state.recentlyViewedArticles, state.articles) {
        state.recentlyViewedArticles.firstOrNull() ?: state.articles.firstOrNull()
    }
    val latestJournal = remember(state.journals) { state.journals.firstOrNull() }
    val totalArchiveCount = remember(
        state.journals.size,
        state.photos.size,
        state.videos.size,
        state.articles.size,
        state.notes.size
    ) {
        state.journals.size + state.photos.size + state.videos.size +
            state.articles.size + state.notes.size
    }
    val totalWritings = remember(state.journals.size, state.articles.size, state.notes.size) {
        state.journals.size + state.articles.size + state.notes.size
    }
    val activeTasks = remember(state.todoTasks) { state.todoTasks.filter { !it.isCompleted } }
    val todayStart = remember { normalizeDayMillis(System.currentTimeMillis()) }
    val todayEvents = remember(state.calendarEvents, todayStart) {
        state.calendarEvents.filter { normalizeDayMillis(it.dateMillis) == todayStart }
    }

    var searchQuery by remember { mutableStateOf("") }
    var showActivityDialog by remember { mutableStateOf(false) }
    var showInspirationSheet by remember { mutableStateOf(false) }
    var showRecommendationsSheet by remember { mutableStateOf(false) }
    var isHeroBookmarked by remember { mutableStateOf(false) }
    var heroSlideIndex by remember { mutableIntStateOf(0) }
    var heroSlideDirection by remember { mutableIntStateOf(1) }

    var displayedMonthOffset by remember { mutableIntStateOf(0) }
    var selectedDateMillis by remember { mutableLongStateOf(todayStart) }

    val heroSlides = remember(
        latestArticle,
        latestJournal,
        featuredPhoto,
        secondaryArchiveCover,
        state.dailyReflection,
        state.profile.displayName,
        totalArchiveCount,
        uColors
    ) {
        buildList {
            add(
                HomeHeroSlide(
                    badge = "Sorotan Semesta",
                    chips = listOf(
                        latestArticle?.category?.ifBlank { "Esai" } ?: "Esai",
                        if (totalArchiveCount > 0) "$totalArchiveCount Arsip" else "Refleksi"
                    ),
                    title = when {
                        latestArticle != null -> latestArticle.title
                        latestJournal != null -> latestJournal.title
                        else -> "$greeting, ${state.profile.displayName}"
                    },
                    description = when {
                        latestArticle != null -> RichTextCodec.toPlainText(latestArticle.body).ifBlank { state.dailyReflection }
                        latestJournal != null -> RichTextCodec.toPlainText(latestJournal.body).ifBlank { state.dailyReflection }
                        else -> state.dailyReflection
                    },
                    primaryLabel = when {
                        latestArticle != null -> "Baca"
                        latestJournal != null -> "Buka"
                        else -> "Mulai"
                    },
                    secondaryLabel = "Galeri 3D",
                    coverPath = latestArticle?.coverImagePath?.takeIf { it.isNotBlank() }
                        ?: featuredPhoto?.filePath?.takeIf { it.isNotBlank() },
                    paletteColors = listOf(uColors.cardSurfaceSolid, uColors.bg),
                    onPrimary = {
                        when {
                            latestArticle != null -> onOpenArticleReader(latestArticle.id)
                            latestJournal != null -> onOpenJournalDetail(latestJournal.id)
                            else -> onOpenCreate()
                        }
                    },
                    onSecondary = onOpenSpatialGallery
                )
            )
            add(
                HomeHeroSlide(
                    badge = "Ruang Kurasi",
                    chips = listOf("Buku", "Ilmu"),
                    title = "Pustaka & Browser Ilmu",
                    description = "Simpan markah web, baca buku klasik, dan rangkai koleksi pengetahuan pribadimu.",
                    primaryLabel = "Jelajahi",
                    secondaryLabel = "Browser",
                    coverPath = secondaryArchiveCover?.takeIf { it.isNotBlank() },
                    paletteColors = listOf(uColors.secondary.copy(alpha = 0.72f), uColors.backgroundSecondary),
                    onPrimary = { onOpenLibrarySection(LibrarySections.BOOKS) },
                    onSecondary = onOpenBrowser
                )
            )
        }
    }

    val safeHeroIndex = heroSlideIndex.mod(heroSlides.size.coerceAtLeast(1))
    val activeHero = heroSlides[safeHeroIndex]

    val filteredWritings = remember(searchQuery, state.journals, state.articles, state.notes) {
        val q = searchQuery.trim()
        val combined = buildList {
            state.journals.forEach {
                add(
                    Triple(
                        it.id,
                        it.title,
                        RichTextCodec.toPlainText(it.body).ifBlank { it.mood.ifBlank { "Jurnal Pribadi" } }
                    ) to "JOURNAL"
                )
            }
            state.articles.forEach {
                add(
                    Triple(
                        it.id,
                        it.title,
                        it.subtitle.ifBlank { RichTextCodec.toPlainText(it.body) }
                    ) to "ARTICLE"
                )
            }
            state.notes.forEach {
                add(
                    Triple(
                        it.id,
                        it.title,
                        RichTextCodec.toPlainText(it.body)
                    ) to "NOTE"
                )
            }
        }
        if (q.isBlank()) combined
        else combined.filter { (triple, _) ->
            triple.second.contains(q, ignoreCase = true) || triple.third.contains(q, ignoreCase = true)
        }
    }

    val userBooks = remember(state.curatedItems, searchQuery) {
        val savedBooks = state.curatedItems.filter { it.kind == CuratedKinds.BOOK }
        val q = searchQuery.trim()
        if (q.isBlank()) savedBooks
        else savedBooks.filter {
            it.title.contains(q, ignoreCase = true) || it.creatorOrSubtitle.contains(q, ignoreCase = true)
        }
    }

    val showcaseCards = remember(
        totalWritings,
        activeTasks.size,
        todayEvents.size,
        state.webBookmarks.size,
        totalArchiveCount,
        uColors
    ) {
        listOf(
            HomeShowcaseCardData(
                id = "showcase_spatial",
                code = "01 • SPASIAL",
                title = "Galeri Spasial 3D",
                subtitle = "$totalWritings jurnal, esai & catatan bergaya",
                accentColors = listOf(
                    uColors.primary.copy(alpha = 0.36f),
                    uColors.cardSurfaceSolid.copy(alpha = 0.88f)
                ),
                icon = Icons.Outlined.ViewCarousel,
                testTag = "home_spatial_gallery_card",
                onClick = onOpenSpatialGallery
            ),
            HomeShowcaseCardData(
                id = "showcase_browser",
                code = "02 • RISET",
                title = "Browser Ilmu",
                subtitle = "${state.webBookmarks.size} markah tersimpan & catatan cepat",
                accentColors = listOf(
                    uColors.secondary.copy(alpha = 0.34f),
                    uColors.cardSurfaceSolid.copy(alpha = 0.88f)
                ),
                icon = Icons.Outlined.Public,
                testTag = "home_browser_card",
                onClick = onOpenBrowser
            ),
            HomeShowcaseCardData(
                id = "showcase_productivity",
                code = "03 • JADWAL",
                title = "Tugas & Kalender",
                subtitle = "${activeTasks.size} tugas aktif • ${todayEvents.size} agenda",
                accentColors = listOf(
                    uColors.tertiary.copy(alpha = 0.30f),
                    uColors.cardSurfaceSolid.copy(alpha = 0.88f)
                ),
                icon = Icons.Outlined.EventNote,
                testTag = "home_productivity_card",
                onClick = onOpenProductivity
            ),
            HomeShowcaseCardData(
                id = "showcase_lunari_chess",
                code = "04 • CATUR",
                title = "Catur Lunari",
                subtitle = "Tantang Lunari bermain catur",
                accentColors = listOf(
                    uColors.primary.copy(alpha = 0.32f),
                    uColors.backgroundSecondary.copy(alpha = 0.90f)
                ),
                icon = Icons.Outlined.Extension,
                testTag = "home_lunari_chess_card",
                onClick = onOpenLunariChess
            ),
            HomeShowcaseCardData(
                id = "showcase_theme_studio",
                code = "05 • TEMA",
                title = "Theme Studio",
                subtitle = "Ubah tema semesta, warna & gaya kartu",
                accentColors = listOf(
                    uColors.primary.copy(alpha = 0.30f),
                    uColors.backgroundSecondary.copy(alpha = 0.90f)
                ),
                icon = Icons.Outlined.Palette,
                testTag = "home_theme_studio_card",
                onClick = onOpenThemeStudio
            ),
            HomeShowcaseCardData(
                id = "showcase_lunari_studio",
                code = "06 • MASKOT",
                title = "Lunari Studio",
                subtitle = "Kostum, topi & dekorasi akuarium Lunari",
                accentColors = listOf(
                    uColors.secondary.copy(alpha = 0.30f),
                    uColors.backgroundSecondary.copy(alpha = 0.90f)
                ),
                icon = Icons.Outlined.AutoAwesome,
                testTag = "home_lunari_studio_card",
                onClick = onOpenLunariStudio
            )
        )
    }

    if (showActivityDialog) {
        AlertDialog(
            onDismissRequest = { showActivityDialog = false },
            containerColor = uColors.cardSurfaceSolid,
            titleContentColor = uColors.inkPrimary,
            textContentColor = uColors.inkSecondary,
            title = {
                Text("Aktivitas Semesta Hari Ini", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "$greeting, ${state.profile.displayName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = uColors.primary
                    )
                    Text(
                        text = "“${state.dailyReflection}”",
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = uColors.inkPrimary
                    )
                    HorizontalDivider(color = uColors.hairlineBorder)
                    Text(
                        text = "• ${activeTasks.size} tugas menunggu diselesaikan\n• ${todayEvents.size} agenda dijadwalkan hari ini\n• $totalArchiveCount arsip lokal tersimpan aman",
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showActivityDialog = false
                        onOpenProductivity()
                    }
                ) {
                    Text("Buka Jadwal", color = uColors.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showActivityDialog = false }) {
                    Text("Tutup", color = uColors.inkMuted)
                }
            }
        )
    }

    val homeContext = androidx.compose.ui.platform.LocalContext.current
    val inspirationPrefs = remember(homeContext) {
        homeContext.applicationContext.getSharedPreferences("persuari_inspiration_prefs", android.content.Context.MODE_PRIVATE)
    }
    var quoteRotationOffset by remember {
        mutableIntStateOf(inspirationPrefs.getInt("quote_rotation_offset", 0))
    }
    val advanceAndPersistQuote: () -> Unit = {
        val next = quoteRotationOffset + 1
        quoteRotationOffset = next
        inspirationPrefs.edit().putInt("quote_rotation_offset", next).apply()
    }
    val openInspirationWithFreshQuote: () -> Unit = {
        advanceAndPersistQuote()
        showInspirationSheet = true
    }
    val todayInspiration = remember(state.dailyReflection, quoteRotationOffset) {
        LunariAquariumDataProvider.dailyInspiration(
            state = state,
            manualOffset = quoteRotationOffset
        )
    }
    val readIslamicIds = remember(showRecommendationsSheet) {
        com.example.data.iman.IslamicLearningAlgorithm.readTopicIds(homeContext)
    }
    val islamicShuffleOffset = remember(showRecommendationsSheet) {
        com.example.data.iman.IslamicLearningAlgorithm.shuffleOffset(homeContext)
    }
    val todayRecommendations = remember(
        state.curatedItems,
        state.audioItems,
        state.personalMovies,
        state.journals,
        state.articles,
        readIslamicIds,
        islamicShuffleOffset
    ) {
        LunariAquariumDataProvider.dailyRecommendations(
            state = state,
            readIslamicIds = readIslamicIds,
            islamicShuffleOffset = islamicShuffleOffset
        )
    }

    if (showInspirationSheet) {
        DailyInspirationDetailSheet(
            inspiration = todayInspiration,
            onWriteJournal = { onOpenJournalEditor(0L) },
            onAskLunari = onOpenAiAssistant,
            onDismiss = { showInspirationSheet = false },
            onNextQuote = advanceAndPersistQuote
        )
    }

    if (showRecommendationsSheet) {
        LunariRecommendationSheet(
            recommendations = todayRecommendations,
            onSelectRecommendation = { rec ->
                when (rec.kind) {
                    LunariRecommendationKind.ISLAMIC_STUDY -> onOpenExploreTopic("iman:${rec.targetKey}")
                    LunariRecommendationKind.BOOK -> onOpenBook(rec.targetKey)
                    LunariRecommendationKind.MUSIC -> onOpenLibrarySection(LibrarySections.MUSIC)
                    LunariRecommendationKind.MOVIE -> onOpenMovieDetail(rec.targetId)
                    LunariRecommendationKind.JOURNAL -> onOpenJournalDetail(rec.targetId)
                    LunariRecommendationKind.ARTICLE -> onOpenArticleReader(rec.targetId)
                    LunariRecommendationKind.EXPLORE -> onOpenExploreTopic(rec.targetKey)
                }
            },
            onAskLunari = onOpenAiAssistant,
            onDismiss = { showRecommendationsSheet = false }
        )
    }

    editorCardId?.let { activeCardId ->
        val stagedFile = editorStagedPath?.takeIf { it.isNotBlank() }?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
        val existingConfig = cardCovers[activeCardId]
        val existingFile = (editorExistingPath ?: existingConfig?.imagePath)
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
        val model: File? = stagedFile ?: existingFile

        if (model != null) {
            HomeCardCoverEditorDialog(
                cardLabel = editorCardLabel,
                aspectRatio = editorAspectRatio,
                imageModel = model,
                initialConfig = if (stagedFile != null) {
                    HomeCardCoverConfig(
                        overlayAlpha = existingConfig?.overlayAlpha ?: HomeCardCoverConfig.DEFAULT_OVERLAY_ALPHA
                    )
                } else {
                    existingConfig ?: HomeCardCoverConfig()
                },
                isSaving = isSavingCover || isStagingCover,
                errorMessage = editorError,
                onPickDifferentImage = {
                    pendingCardId = activeCardId
                    pendingCardLabel = editorCardLabel
                    pendingAspectRatio = editorAspectRatio
                    coverPicker.launchGallery()
                },
                onPickFromFiles = {
                    pendingCardId = activeCardId
                    pendingCardLabel = editorCardLabel
                    pendingAspectRatio = editorAspectRatio
                    coverPicker.launchFiles()
                },
                onRemoveCover = if (existingConfig?.isActive == true) {
                    {
                        closeCoverEditor()
                        requestRemoveCover(activeCardId)
                    }
                } else {
                    null
                },
                onDismiss = { closeCoverEditor() },
                onSave = { scale, offsetX, offsetY, overlayAlpha ->
                    scope.launch {
                        isSavingCover = true
                        editorError = null
                        val saveResult = withContext(Dispatchers.IO) {
                            runCatching {
                                val finalPath = if (stagedFile != null) {
                                    HomeCardCoverStore.commitStagedCoverFile(
                                        context = context,
                                        stagedPath = stagedFile.absolutePath,
                                        cardId = activeCardId
                                    ).getOrThrow()
                                } else {
                                    existingFile?.absolutePath
                                        ?: throw IllegalStateException("Berkas gambar sampul tidak ditemukan.")
                                }
                                HomeCardCoverStore.saveCover(
                                    context = context,
                                    cardId = activeCardId,
                                    config = HomeCardCoverConfig(
                                        imagePath = finalPath,
                                        scale = scale,
                                        offsetX = offsetX,
                                        offsetY = offsetY,
                                        overlayAlpha = overlayAlpha
                                    )
                                )
                            }
                        }
                        isSavingCover = false
                        saveResult.onSuccess { updated ->
                            cardCovers = updated
                            editorStagedPath = null
                            closeCoverEditor()
                        }.onFailure { err ->
                            val msg = SafeImageProcessor.describeError(err)
                            editorError = msg
                            android.widget.Toast.makeText(
                                context,
                                "Gagal menyimpan sampul: $msg",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
        }
    }

    if (isStagingCover && editorCardId == null) {
        androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = uColors.cardSurfaceSolid,
                border = BorderStroke(1.dp, uColors.hairlineBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = uColors.primary
                    )
                    Text(
                        text = "Menyiapkan gambar sampul...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = uColors.inkPrimary
                    )
                }
            }
        }
    }

    ThemeAtmosphereBackdrop(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp
            val homeListState = rememberLazyListState()
            val isAquariumVisible by remember {
                derivedStateOf {
                    homeListState.layoutInfo.visibleItemsInfo.isEmpty() ||
                        homeListState.layoutInfo.visibleItemsInfo.any { it.index == 1 }
                }
            }

            LazyColumn(
                state = homeListState,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .testTag("home_screen"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 56.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Top Search, Navigation Pills, Bell & Profile Pill (Aqua Dream Glass Header)
                item {
                    HomeTopControlBar(
                        isWide = isWide,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onSearchSubmit = {
                            if (searchQuery.isNotBlank()) onOpenLibrary() else onOpenBrowser()
                        },
                        profile = state.profile,
                        notificationCount = activeTasks.size + todayEvents.size,
                        onOpenLibrary = onOpenLibrary,
                        onOpenBooks = { onOpenLibrarySection(LibrarySections.BOOKS) },
                        onOpenExplore = onOpenExplore,
                        onOpenBrowser = onOpenBrowser,
                        onOpenSchoolHub = onOpenSchoolHub,
                        onOpenThemeStudio = onOpenThemeStudio,
                        onOpenLunariStudio = onOpenLunariStudio,
                        onOpenLunariChess = onOpenLunariChess,
                        onOpenActivity = { showActivityDialog = true },
                        onOpenDreamWall = onOpenDreamWall,
                        onOpenProfile = onOpenProfile
                    )
                }

                // 2. Hero Card + Compact 2-Column Bento ("Jurnal & Esai" + "Pustaka & Buku")
                item {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(0.35f),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                HomeWritingsGlassPanel(
                                    writings = filteredWritings,
                                    customCover = cardCovers["writings_panel"],
                                    onChangeCover = { requestChangeCover("writings_panel", "Jurnal & Esai", 1.0f) },
                                    onAdjustCover = { requestAdjustCover("writings_panel", "Jurnal & Esai", 1.0f) },
                                    onRemoveCover = { requestRemoveCover("writings_panel") },
                                    onOpenJournal = onOpenJournalDetail,
                                    onOpenArticle = onOpenArticleReader,
                                    onOpenAll = { onOpenLibrarySection(LibrarySections.JOURNAL) },
                                    onCreateNew = { onOpenJournalEditor(0L) }
                                )
                                HomeBooksGlassPanel(
                                    books = userBooks,
                                    customCover = cardCovers["books_panel"],
                                    onChangeCover = { requestChangeCover("books_panel", "Pustaka & Buku", 1.0f) },
                                    onAdjustCover = { requestAdjustCover("books_panel", "Pustaka & Buku", 1.0f) },
                                    onRemoveCover = { requestRemoveCover("books_panel") },
                                    onOpenBooks = { onOpenLibrarySection(LibrarySections.BOOKS) },
                                    onOpenExplore = onOpenExplore
                                )
                            }
                            Box(modifier = Modifier.weight(0.65f)) {
                                LunariLivingAquariumCard(
                                    height = 268.dp,
                                    isVisible = isAquariumVisible,
                                    hasSpecialCue = activeTasks.isNotEmpty() || todayEvents.isNotEmpty(),
                                    onOpenAiAssistant = onOpenAiAssistant,
                                    onOpenInspiration = openInspirationWithFreshQuote,
                                    onOpenRecommendations = { showRecommendationsSheet = true }
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            LunariLivingAquariumCard(
                                height = 268.dp,
                                isVisible = isAquariumVisible,
                                hasSpecialCue = activeTasks.isNotEmpty() || todayEvents.isNotEmpty(),
                                onOpenAiAssistant = onOpenAiAssistant,
                                onOpenInspiration = openInspirationWithFreshQuote,
                                onOpenRecommendations = { showRecommendationsSheet = true }
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    HomeWritingsGlassPanel(
                                        writings = filteredWritings,
                                        customCover = cardCovers["writings_panel"],
                                        onChangeCover = { requestChangeCover("writings_panel", "Jurnal & Esai", 0.95f) },
                                        onAdjustCover = { requestAdjustCover("writings_panel", "Jurnal & Esai", 0.95f) },
                                        onRemoveCover = { requestRemoveCover("writings_panel") },
                                        onOpenJournal = onOpenJournalDetail,
                                        onOpenArticle = onOpenArticleReader,
                                        onOpenAll = { onOpenLibrarySection(LibrarySections.JOURNAL) },
                                        onCreateNew = { onOpenJournalEditor(0L) }
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    HomeBooksGlassPanel(
                                        books = userBooks,
                                        customCover = cardCovers["books_panel"],
                                        onChangeCover = { requestChangeCover("books_panel", "Pustaka & Buku", 0.95f) },
                                        onAdjustCover = { requestAdjustCover("books_panel", "Pustaka & Buku", 0.95f) },
                                        onRemoveCover = { requestRemoveCover("books_panel") },
                                        onOpenBooks = { onOpenLibrarySection(LibrarySections.BOOKS) },
                                        onOpenExplore = onOpenExplore
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. "Ruang Semesta" Showcase Row + School Hub
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ruang Semesta",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = uColors.inkPrimary
                            )
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable(onClick = onOpenLibrary),
                                shape = RoundedCornerShape(50),
                                color = uColors.cardSurface,
                                border = BorderStroke(0.9.dp, uColors.hairlineBorder)
                            ) {
                                Text(
                                    text = "Semua",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = uColors.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (isWide) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                showcaseCards.chunked(3).forEach { rowCards ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        rowCards.forEach { card ->
                                            HomeShowcaseCard(
                                                data = card,
                                                customCover = cardCovers[card.id],
                                                onChangeCover = { requestChangeCover(card.id, card.title, 1.15f) },
                                                onAdjustCover = { requestAdjustCover(card.id, card.title, 1.15f) },
                                                onRemoveCover = { requestRemoveCover(card.id) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(3 - rowCards.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                showcaseCards.chunked(2).forEach { rowCards ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        rowCards.forEach { card ->
                                            HomeShowcaseCard(
                                                data = card,
                                                customCover = cardCovers[card.id],
                                                onChangeCover = { requestChangeCover(card.id, card.title, 1.05f) },
                                                onAdjustCover = { requestAdjustCover(card.id, card.title, 1.05f) },
                                                onRemoveCover = { requestRemoveCover(card.id) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowCards.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. "Jadwal" Interactive Calendar + Tasks + Right Date Pills
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Jadwal",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = uColors.inkPrimary
                            )
                            Text(
                                text = "${activeTasks.size} tugas • ${state.calendarEvents.size} agenda",
                                style = MaterialTheme.typography.bodySmall,
                                color = uColors.inkSecondary
                            )
                        }

                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                HomeScheduleCalendarCard(
                                    modifier = Modifier.weight(0.66f),
                                    customCover = cardCovers["schedule_calendar"],
                                    onChangeCover = { requestChangeCover("schedule_calendar", "Jadwal & Kalender", 1.55f) },
                                    onAdjustCover = { requestAdjustCover("schedule_calendar", "Jadwal & Kalender", 1.55f) },
                                    onRemoveCover = { requestRemoveCover("schedule_calendar") },
                                    displayedMonthOffset = displayedMonthOffset,
                                    selectedDateMillis = selectedDateMillis,
                                    todayMillis = todayStart,
                                    tasks = state.todoTasks,
                                    events = state.calendarEvents,
                                    onChangeMonth = { displayedMonthOffset += it },
                                    onSelectDate = { selectedDateMillis = it },
                                    onToggleTodo = onToggleTodo,
                                    onOpenProductivity = onOpenProductivity,
                                    isWideCard = true
                                )
                                HomeUpcomingDatesStack(
                                    modifier = Modifier.weight(0.34f),
                                    baseDateMillis = todayStart,
                                    selectedDateMillis = selectedDateMillis,
                                    tasks = state.todoTasks,
                                    events = state.calendarEvents,
                                    onSelectDate = { selectedDateMillis = it }
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HomeScheduleCalendarCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    customCover = cardCovers["schedule_calendar"],
                                    onChangeCover = { requestChangeCover("schedule_calendar", "Jadwal & Kalender", 1.0f) },
                                    onAdjustCover = { requestAdjustCover("schedule_calendar", "Jadwal & Kalender", 1.0f) },
                                    onRemoveCover = { requestRemoveCover("schedule_calendar") },
                                    displayedMonthOffset = displayedMonthOffset,
                                    selectedDateMillis = selectedDateMillis,
                                    todayMillis = todayStart,
                                    tasks = state.todoTasks,
                                    events = state.calendarEvents,
                                    onChangeMonth = { displayedMonthOffset += it },
                                    onSelectDate = { selectedDateMillis = it },
                                    onToggleTodo = onToggleTodo,
                                    onOpenProductivity = onOpenProductivity,
                                    isWideCard = false
                                )
                                HomeUpcomingDatesStack(
                                    modifier = Modifier.fillMaxWidth(),
                                    baseDateMillis = todayStart,
                                    selectedDateMillis = selectedDateMillis,
                                    tasks = state.todoTasks,
                                    events = state.calendarEvents,
                                    onSelectDate = { selectedDateMillis = it }
                                )
                            }
                        }
                    }
                }

                // 5. Recent Visual Memories & Collections Strip
                if (state.photos.isNotEmpty() || state.videos.isNotEmpty() || state.collections.isNotEmpty()) {
                    item {
                        HomeVisualArchivesStrip(
                            media = (state.photos + state.videos).sortedByDescending { it.createdAt }.take(6),
                            collections = state.collections.take(4),
                            cardCovers = cardCovers,
                            onChangeCover = { id, label -> requestChangeCover(id, label, 1.05f) },
                            onAdjustCover = { id, label -> requestAdjustCover(id, label, 1.05f) },
                            onRemoveCover = { id -> requestRemoveCover(id) },
                            onOpenMediaDetail = onOpenMediaDetail,
                            onOpenCollectionDetail = onOpenCollectionDetail,
                            onOpenPhotos = { onOpenLibrarySection(LibrarySections.PHOTOS) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopControlBar(
    isWide: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    profile: UserProfileEntity,
    notificationCount: Int,
    onOpenLibrary: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenSchoolHub: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenLunariStudio: () -> Unit,
    onOpenLunariChess: () -> Unit,
    onOpenActivity: () -> Unit,
    onOpenDreamWall: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Search Pill
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(50),
                color = uColors.cardSurface,
                border = BorderStroke(1.dp, uColors.hairlineBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Cari",
                        tint = uColors.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Cari di semesta...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = uColors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = uColors.inkPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(uColors.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Hapus pencarian",
                            tint = uColors.inkPrimary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onSearchQueryChange("") }
                        )
                    }
                }
            }

            if (isWide) {
                HomeNavPillRow(
                    onOpenLibrary = onOpenLibrary,
                    onOpenBooks = onOpenBooks,
                    onOpenExplore = onOpenExplore,
                    onOpenBrowser = onOpenBrowser,
                    onOpenSchoolHub = onOpenSchoolHub,
                    onOpenThemeStudio = onOpenThemeStudio,
                    onOpenLunariStudio = onOpenLunariStudio,
                    onOpenLunariChess = onOpenLunariChess
                )
            }

            // Quick Browser shortcut right next to Search
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onOpenBrowser)
                    .testTag("home_browser_nav_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(uColors.cardSurface)
                        .border(1.dp, uColors.hairlineBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = "Buka Browser",
                        tint = uColors.inkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Wishlist / My Little Dream Wall Pill (exact circled slot)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onOpenDreamWall)
                    .testTag("home_wishlist_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(uColors.cardSurface)
                        .border(1.dp, uColors.hairlineBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.StarOutline,
                        contentDescription = "My Little Dream Wall",
                        tint = uColors.inkPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // User Pill (Avatar + First Name + Chevron -> Profile)
            Surface(
                modifier = Modifier
                    .height(44.dp)
                    .clickable(onClick = onOpenProfile)
                    .testTag("home_profile_pill"),
                shape = RoundedCornerShape(50),
                color = uColors.cardSurface,
                border = BorderStroke(1.dp, uColors.hairlineBorder)
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LocalFileImage(
                        path = profile.avatarPath,
                        contentDescription = profile.displayName,
                        fallbackDrawableRes = R.drawable.img_avatar_default,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = profile.displayName.split(" ").firstOrNull().orEmpty().ifBlank { "Profil" },
                        style = MaterialTheme.typography.labelLarge,
                        color = uColors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 88.dp)
                    )
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Buka profil",
                        tint = uColors.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (!isWide) {
            HomeNavPillRow(
                onOpenLibrary = onOpenLibrary,
                onOpenBooks = onOpenBooks,
                onOpenExplore = onOpenExplore,
                onOpenBrowser = onOpenBrowser,
                onOpenSchoolHub = onOpenSchoolHub,
                onOpenThemeStudio = onOpenThemeStudio,
                onOpenLunariStudio = onOpenLunariStudio,
                onOpenLunariChess = onOpenLunariChess
            )
        }
    }
}

@Composable
private fun HomeNavPillRow(
    onOpenLibrary: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenExplore: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenSchoolHub: () -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenLunariStudio: () -> Unit,
    onOpenLunariChess: () -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeTopNavPill(label = "Home", selected = true, testTag = "home_pill_home", onClick = {})
        HomeTopNavPill(label = "Pustaka", selected = false, testTag = "home_pill_library", onClick = onOpenLibrary)
        HomeTopNavPill(label = "Buku", selected = false, testTag = "home_pill_books", onClick = onOpenBooks)
        HomeTopNavPill(label = "Kosmos", selected = false, testTag = "home_pill_explore", onClick = onOpenExplore)
        HomeTopNavPill(label = "Browser", selected = false, testTag = "home_pill_browser", onClick = onOpenBrowser)
        HomeTopNavPill(label = "Tema", selected = false, testTag = "home_pill_theme_studio", onClick = onOpenThemeStudio)
        HomeTopNavPill(label = "Lunari", selected = false, testTag = "home_pill_lunari_studio", onClick = onOpenLunariStudio)
        HomeTopNavPill(label = "Catur", selected = false, testTag = "home_pill_lunari_chess", onClick = onOpenLunariChess)
    }
}

@Composable
private fun HomeTopNavPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = Modifier
            .height(36.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(50),
        color = if (selected) uColors.cardSurface else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, uColors.hairlineBorder) else null
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) uColors.inkPrimary else uColors.inkSecondary
            )
        }
    }
}

@Composable
private fun HomeHeroBannerCard(
    cardId: String,
    slide: HomeHeroSlide,
    slideIndex: Int,
    slideCount: Int,
    slideDirection: Int,
    customCover: HomeCardCoverConfig?,
    onChangeCover: () -> Unit,
    onAdjustCover: () -> Unit,
    onRemoveCover: () -> Unit,
    greeting: String,
    isBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    slidePositionText: String
) {
    val uColors = LocalUniverseColors.current
    val corner = (uColors.cornerRadiusDp + 4f).coerceIn(16f, 30f).dp
    val cardShape = RoundedCornerShape(corner)
    val hasCustomCover = customCover?.isActive == true
    val borderColor = if (hasCustomCover) Color.White.copy(alpha = 0.34f) else uColors.hairlineBorder

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(266.dp)
            .pointerInput(slideIndex, slideCount) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        totalDrag += dragAmount
                        if (kotlin.math.abs(totalDrag) > 16f) {
                            change.consume()
                        }
                    },
                    onDragEnd = {
                        if (totalDrag < -48f) {
                            onNext()
                        } else if (totalDrag > 48f) {
                            onPrev()
                        }
                        totalDrag = 0f
                    },
                    onDragCancel = { totalDrag = 0f }
                )
            },
        shape = cardShape,
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (uColors.cardStyle == ThemeCardStyle.ELEVATED) 6.dp else 0.dp
    ) {
        AnimatedContent(
            targetState = Triple(cardId, slideIndex, customCover),
            transitionSpec = {
                val dir = if (slideDirection >= 0) 1 else -1
                (slideInHorizontally(tween(240)) { w -> dir * (w / 5) } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally(tween(200)) { w -> -dir * (w / 5) } + fadeOut(tween(180)))
            },
            label = "home_hero_slide_transition",
            modifier = Modifier.fillMaxSize()
        ) { (_, _, activeCustomCover) ->
            val slideHasCustomCover = activeCustomCover?.isActive == true
            val coverPath = slide.coverPath
            val hasDefaultCover = remember(coverPath) {
                coverPath != null && File(coverPath).exists()
            }
            val hasCoverImage = slideHasCustomCover || hasDefaultCover
            val heroForeground = if (hasCoverImage || uColors.isDark) Color.White else uColors.inkPrimary
            val heroSubForeground = if (hasCoverImage || uColors.isDark) Color(0xFFDCEEF5) else uColors.inkSecondary
            val pillBg = if (hasCoverImage || uColors.isDark) {
                Color.White.copy(alpha = 0.18f)
            } else {
                uColors.primary.copy(alpha = 0.13f)
            }
            val pillBorder = if (hasCoverImage || uColors.isDark) {
                Color.White.copy(alpha = 0.34f)
            } else {
                uColors.hairlineBorder
            }

            Box(modifier = Modifier.fillMaxSize()) {
                if (slideHasCustomCover) {
                    HomeCardCoverBackgroundLayer(
                        config = activeCustomCover,
                        shape = cardShape,
                        contentDescription = slide.title
                    )
                } else if (hasDefaultCover && coverPath != null) {
                    LocalFileImage(
                        path = coverPath,
                        contentDescription = slide.title,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF0A222E).copy(alpha = 0.54f),
                                        Color(0xFF061B26).copy(alpha = 0.78f)
                                    )
                                )
                            )
                    )
                } else {
                    Spacer(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithCache {
                                val w = size.width
                                val h = size.height
                                val bgBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        uColors.cardSurfaceSolid.copy(alpha = 0.78f),
                                        uColors.backgroundSecondary.copy(alpha = 0.90f)
                                    )
                                )
                                val glowCenter = Offset(w * 0.25f, h * 0.24f)
                                val glowRadius = (w * 0.65f).coerceAtLeast(1f)
                                val glowBrush = Brush.radialGradient(
                                    colors = listOf(uColors.primary.copy(alpha = 0.24f), Color.Transparent),
                                    center = glowCenter,
                                    radius = glowRadius
                                )
                                val wavePath = Path().apply {
                                    moveTo(0f, h * 0.72f)
                                    cubicTo(w * 0.28f, h * 0.58f, w * 0.62f, h * 0.80f, w, h * 0.64f)
                                    lineTo(w, h)
                                    lineTo(0f, h)
                                    close()
                                }
                                onDrawBehind {
                                    drawRect(brush = bgBrush)
                                    drawCircle(brush = glowBrush, center = glowCenter, radius = glowRadius)
                                    drawPath(wavePath, color = uColors.primary.copy(alpha = 0.14f))
                                }
                            }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 15.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Row: Badge pill + Greeting + Cover menu
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = pillBg,
                            border = BorderStroke(0.8.dp, pillBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = EmberHighlight,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = slide.badge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = heroForeground
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(start = 8.dp)
                        ) {
                            Text(
                                text = greeting,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = heroForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            HomeCardOverflowMenuButton(
                                cardId = cardId,
                                cardLabel = slide.badge,
                                hasCustomCover = slideHasCustomCover,
                                overCoverImage = hasCoverImage || uColors.isDark,
                                onChangeCover = onChangeCover,
                                onAdjustCover = onAdjustCover,
                                onRemoveCover = onRemoveCover
                            )
                        }
                    }

                    // Middle Content: Fixed heights so buttons stay anchored identically across slides
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            slide.chips.forEach { chip ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = pillBg,
                                    border = BorderStroke(0.8.dp, pillBorder)
                                ) {
                                    Text(
                                        text = chip,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = heroForeground,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = slide.title,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = PlayfairDisplayFamily,
                                    fontSize = 24.sp,
                                    lineHeight = 28.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = heroForeground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp),
                            contentAlignment = Alignment.TopStart
                        ) {
                            Text(
                                text = slide.description,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 18.sp),
                                color = heroSubForeground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Bottom Action Row: Primary + Secondary + Bookmark & Dots + Prev/Next
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = slide.onPrimary,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hasCoverImage || uColors.isDark) Color.White else uColors.primary,
                                    contentColor = if (hasCoverImage || uColors.isDark) Color(0xFF0A222E) else Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = slide.primaryLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            }

                            OutlinedButton(
                                onClick = slide.onSecondary,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.9.dp, pillBorder),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = pillBg,
                                    contentColor = heroForeground
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoStories,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = slide.secondaryLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1
                                )
                            }

                            Surface(
                                onClick = onToggleBookmark,
                                shape = RoundedCornerShape(50),
                                color = pillBg,
                                border = BorderStroke(0.8.dp, pillBorder),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = "Tandai sorotan",
                                        tint = if (isBookmarked) WarmGoldSticker else heroForeground,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = slidePositionText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = heroForeground
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        repeat(slideCount) { dotIndex ->
                                            val dotWidth by animateDpAsState(
                                                targetValue = if (dotIndex == slideIndex) 12.dp else 5.dp,
                                                label = "home_hero_dot_$dotIndex"
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .height(5.dp)
                                                    .width(dotWidth)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (dotIndex == slideIndex) {
                                                            heroForeground
                                                        } else {
                                                            heroForeground.copy(alpha = 0.38f)
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (hasCoverImage || uColors.isDark) Color.White else uColors.primary)
                                    .clickable(onClick = onPrev),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Sorotan sebelumnya",
                                    tint = if (hasCoverImage || uColors.isDark) Color(0xFF0A222E) else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(pillBg)
                                    .border(0.8.dp, pillBorder, CircleShape)
                                    .clickable(onClick = onNext),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Sorotan berikutnya",
                                    tint = heroForeground,
                                    modifier = Modifier.size(19.dp)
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
private fun HomeWritingsGlassPanel(
    writings: List<Pair<Triple<Long, String, String>, String>>,
    customCover: HomeCardCoverConfig?,
    onChangeCover: () -> Unit,
    onAdjustCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onOpenJournal: (Long) -> Unit,
    onOpenArticle: (Long) -> Unit,
    onOpenAll: () -> Unit,
    onCreateNew: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val hasCover = customCover?.isActive == true
    val cardShape = RoundedCornerShape(uColors.cardCorner)
    val titleColor = if (hasCover) Color.White else uColors.inkPrimary
    val subColor = if (hasCover) Color(0xFFDCEEF5) else uColors.inkSecondary
    val actionColor = if (hasCover) Color.White else uColors.primary
    val innerBg = if (hasCover) Color(0xFF061B26).copy(alpha = 0.44f) else uColors.sandSurface
    val innerBorder = if (hasCover) Color.White.copy(alpha = 0.24f) else uColors.hairlineBorder

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = cardShape,
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, if (hasCover) Color.White.copy(alpha = 0.30f) else uColors.hairlineBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            HomeCardCoverBackgroundLayer(
                config = customCover,
                shape = cardShape,
                contentDescription = "Sampul Jurnal & Esai",
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Jurnal & Esai",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp
                        ),
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (writings.isEmpty()) "Tulis" else "Semua",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = actionColor,
                            modifier = Modifier.clickable {
                                if (writings.isEmpty()) onCreateNew() else onOpenAll()
                            }
                        )
                        HomeCardOverflowMenuButton(
                            cardId = "writings_panel",
                            cardLabel = "Jurnal & Esai",
                            hasCustomCover = hasCover,
                            overCoverImage = hasCover,
                            onChangeCover = onChangeCover,
                            onAdjustCover = onAdjustCover,
                            onRemoveCover = onRemoveCover
                        )
                    }
                }

            if (writings.isEmpty()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clickable(onClick = onCreateNew),
                    shape = RoundedCornerShape(14.dp),
                    color = innerBg,
                    border = BorderStroke(0.8.dp, innerBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Tulis Jurnal Pertamamu",
                            style = MaterialTheme.typography.labelLarge,
                            color = titleColor
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Simpan refleksi harian",
                                style = MaterialTheme.typography.bodySmall,
                                color = subColor
                            )
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (hasCover) Color.White.copy(alpha = 0.22f) else uColors.cardSurfaceSolid),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Mulai menulis",
                                    tint = actionColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                writings.take(2).forEach { (triple, kind) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .clickable {
                                if (kind == "JOURNAL") onOpenJournal(triple.first)
                                else onOpenArticle(triple.first)
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = innerBg,
                        border = BorderStroke(0.8.dp, innerBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = triple.second,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 15.sp
                                ),
                                color = titleColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (hasCover || uColors.isDark) Color.White.copy(alpha = 0.20f)
                                        else uColors.primarySoft
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Buka tulisan",
                                    tint = titleColor,
                                    modifier = Modifier.size(14.dp)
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
private fun HomeBooksGlassPanel(
    books: List<CuratedItemEntity>,
    customCover: HomeCardCoverConfig?,
    onChangeCover: () -> Unit,
    onAdjustCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenExplore: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val fallbackCatalog = remember { ExploreCatalog.literaryTopics.take(2) }
    val hasCover = customCover?.isActive == true
    val cardShape = RoundedCornerShape(uColors.cardCorner)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onOpenBooks),
        shape = cardShape,
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, if (hasCover) Color.White.copy(alpha = 0.30f) else uColors.hairlineBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            HomeCardCoverBackgroundLayer(
                config = customCover,
                shape = cardShape,
                contentDescription = "Sampul Pustaka & Buku",
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pustaka & Buku",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp
                        ),
                        color = if (hasCover) Color.White else uColors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        HomeCardOverflowMenuButton(
                            cardId = "books_panel",
                            cardLabel = "Pustaka & Buku",
                            hasCustomCover = hasCover,
                            overCoverImage = hasCover,
                            onChangeCover = onChangeCover,
                            onAdjustCover = onAdjustCover,
                            onRemoveCover = onRemoveCover
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Buka pustaka buku",
                            tint = if (hasCover) Color.White else uColors.inkPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (books.isNotEmpty()) {
                    books.take(2).forEachIndexed { idx, book ->
                        CompactBookGlassRow(
                            title = book.title,
                            subtitle = book.creatorOrSubtitle.ifBlank { "Rak Pribadi" },
                            imagePath = book.imagePath,
                            useMantaEmblem = idx % 2 == 1,
                            overCoverImage = hasCover,
                            onClick = onOpenBooks
                        )
                    }
                } else {
                    fallbackCatalog.forEachIndexed { idx, book ->
                        CompactBookGlassRow(
                            title = book.title,
                            subtitle = book.author,
                            imagePath = "",
                            useMantaEmblem = idx % 2 == 1,
                            overCoverImage = hasCover,
                            onClick = onOpenExplore
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactBookGlassRow(
    title: String,
    subtitle: String,
    imagePath: String,
    useMantaEmblem: Boolean,
    overCoverImage: Boolean = false,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        val hasBookCover = remember(imagePath) {
            imagePath.isNotBlank() && File(imagePath).exists()
        }
        if (hasBookCover) {
            LocalFileImage(
                path = imagePath,
                contentDescription = title,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
        } else if (useMantaEmblem) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(uColors.primarySoft)
                    .border(0.8.dp, uColors.hairlineBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                LunariMascotView(
                    animationState = com.example.ai.LunariAnimationState.IDLE,
                    size = 34.dp,
                    showAmbientHalo = false,
                    enableLottieEffects = false
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(uColors.primarySoft)
                    .border(0.8.dp, uColors.hairlineBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = null,
                    tint = uColors.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (overCoverImage) Color.White else uColors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = if (overCoverImage) Color(0xFFDCEEF5) else uColors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeShowcaseCard(
    data: HomeShowcaseCardData,
    customCover: HomeCardCoverConfig?,
    onChangeCover: () -> Unit,
    onAdjustCover: () -> Unit,
    onRemoveCover: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val hasCover = customCover?.isActive == true
    val cardShape = RoundedCornerShape(uColors.cardCorner)
    val baseModifier = modifier
        .height(170.dp)
        .clip(cardShape)
        .clickable(onClick = data.onClick)
        .let { if (data.testTag != null) it.testTag(data.testTag) else it }

    Surface(
        modifier = baseModifier,
        shape = cardShape,
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, if (hasCover) Color.White.copy(alpha = 0.30f) else uColors.hairlineBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            HomeCardCoverBackgroundLayer(
                config = customCover,
                shape = cardShape,
                contentDescription = "Sampul ${data.title}",
                modifier = Modifier.matchParentSize()
            ) {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val cardBrush = Brush.verticalGradient(data.accentColors)
                            val orbCenter = Offset(w * 0.78f, h * 0.24f)
                            val orbRadius = w * 0.28f
                            val ridge = Path().apply {
                                moveTo(0f, h * 0.56f)
                                quadraticTo(w * 0.45f, h * 0.42f, w, h * 0.58f)
                                lineTo(w, h)
                                lineTo(0f, h)
                                close()
                            }
                            onDrawBehind {
                                drawRect(brush = cardBrush)
                                drawCircle(
                                    color = uColors.primary.copy(alpha = 0.14f),
                                    radius = orbRadius,
                                    center = orbCenter
                                )
                                drawPath(ridge, color = uColors.bg.copy(alpha = 0.22f))
                            }
                        }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (hasCover) Color.White.copy(alpha = 0.22f) else uColors.primarySoft)
                            .border(
                                0.8.dp,
                                if (hasCover) Color.White.copy(alpha = 0.32f) else uColors.hairlineBorder,
                                RoundedCornerShape(9.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = data.icon,
                            contentDescription = data.title,
                            tint = if (hasCover) Color.White else uColors.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    HomeCardOverflowMenuButton(
                        cardId = data.id,
                        cardLabel = data.title,
                        hasCustomCover = hasCover,
                        overCoverImage = hasCover,
                        onChangeCover = onChangeCover,
                        onAdjustCover = onAdjustCover,
                        onRemoveCover = onRemoveCover
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = data.code,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (hasCover) Color(0xFFB7E8FA) else uColors.primary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = data.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (hasCover) Color.White else uColors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = data.subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                                color = if (hasCover) Color(0xFFDCEEF5) else uColors.inkSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (hasCover) Color.White else uColors.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Buka ${data.title}",
                                tint = if (hasCover) Color(0xFF0A222E) else MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScheduleCalendarCard(
    modifier: Modifier,
    customCover: HomeCardCoverConfig?,
    onChangeCover: () -> Unit,
    onAdjustCover: () -> Unit,
    onRemoveCover: () -> Unit,
    displayedMonthOffset: Int,
    selectedDateMillis: Long,
    todayMillis: Long,
    tasks: List<TodoTaskEntity>,
    events: List<CalendarEventEntity>,
    onChangeMonth: (Int) -> Unit,
    onSelectDate: (Long) -> Unit,
    onToggleTodo: (TodoTaskEntity) -> Unit,
    onOpenProductivity: () -> Unit,
    isWideCard: Boolean
) {
    val uColors = LocalUniverseColors.current
    val hasCover = customCover?.isActive == true
    val cardShape = RoundedCornerShape(uColors.cardCorner)
    val idLocale = remember { Locale.forLanguageTag("id-ID") }
    val monthCal = remember(displayedMonthOffset) {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, displayedMonthOffset)
        }
    }
    val monthTitle = remember(displayedMonthOffset) {
        SimpleDateFormat("MMMM yyyy", idLocale)
            .format(monthCal.time)
            .replaceFirstChar { it.uppercase() }
    }

    val calendarCells = remember(displayedMonthOffset) {
        buildCalendarGrid(monthCal)
    }

    val taskDaysSet = remember(tasks, events) {
        buildSet {
            tasks.filter { it.dueDateMillis > 0L }.forEach { add(normalizeDayMillis(it.dueDateMillis)) }
            events.forEach { add(normalizeDayMillis(it.dateMillis)) }
        }
    }

    val selectedDayTasks = remember(tasks, selectedDateMillis) {
        tasks.filter { it.dueDateMillis > 0L && normalizeDayMillis(it.dueDateMillis) == selectedDateMillis }
    }
    val selectedDayEvents = remember(events, selectedDateMillis) {
        events.filter { normalizeDayMillis(it.dateMillis) == selectedDateMillis }
    }
    val upcomingTasks = remember(tasks, selectedDayTasks) {
        tasks.filter { !it.isCompleted && it !in selectedDayTasks }.take(4)
    }
    val dividerColor = if (hasCover) Color.White.copy(alpha = 0.24f) else uColors.hairlineBorder
    val coverMenuButton: @Composable () -> Unit = {
        HomeCardOverflowMenuButton(
            cardId = "schedule_calendar",
            cardLabel = "Jadwal & Kalender",
            hasCustomCover = hasCover,
            overCoverImage = hasCover,
            onChangeCover = onChangeCover,
            onAdjustCover = onAdjustCover,
            onRemoveCover = onRemoveCover
        )
    }

    Surface(
        modifier = modifier,
        shape = cardShape,
        color = uColors.cardSurface,
        border = BorderStroke(
            width = 0.9.dp,
            color = if (hasCover) Color.White.copy(alpha = 0.34f) else uColors.hairlineBorder
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            if (hasCover) {
                HomeCardCoverBackgroundLayer(
                    config = customCover,
                    shape = cardShape,
                    contentDescription = "Sampul Jadwal & Kalender",
                    modifier = Modifier.matchParentSize()
                )
            }
            if (isWideCard) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HomeCalendarGridSection(
                        modifier = Modifier.weight(0.56f),
                        monthTitle = monthTitle,
                        calendarCells = calendarCells,
                        selectedDateMillis = selectedDateMillis,
                        todayMillis = todayMillis,
                        taskDaysSet = taskDaysSet,
                        onChangeMonth = onChangeMonth,
                        onSelectDate = onSelectDate,
                        overCoverImage = hasCover,
                        trailingAction = coverMenuButton
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(230.dp)
                            .background(dividerColor)
                    )
                    HomeTasksChecklistPanel(
                        modifier = Modifier.weight(0.44f),
                        selectedDateMillis = selectedDateMillis,
                        selectedDayTasks = selectedDayTasks,
                        selectedDayEvents = selectedDayEvents,
                        upcomingTasks = upcomingTasks,
                        onToggleTodo = onToggleTodo,
                        onOpenProductivity = onOpenProductivity,
                        overCoverImage = hasCover
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HomeCalendarGridSection(
                        modifier = Modifier.fillMaxWidth(),
                        monthTitle = monthTitle,
                        calendarCells = calendarCells,
                        selectedDateMillis = selectedDateMillis,
                        todayMillis = todayMillis,
                        taskDaysSet = taskDaysSet,
                        onChangeMonth = onChangeMonth,
                        onSelectDate = onSelectDate,
                        overCoverImage = hasCover,
                        trailingAction = coverMenuButton
                    )
                    HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
                    HomeTasksChecklistPanel(
                        modifier = Modifier.fillMaxWidth(),
                        selectedDateMillis = selectedDateMillis,
                        selectedDayTasks = selectedDayTasks,
                        selectedDayEvents = selectedDayEvents,
                        upcomingTasks = upcomingTasks,
                        onToggleTodo = onToggleTodo,
                        onOpenProductivity = onOpenProductivity,
                        overCoverImage = hasCover
                    )
                }
            }
        }
    }
}

private data class CalendarGridCell(
    val dayNumber: Int,
    val dayMillis: Long,
    val isCurrentMonth: Boolean
)

private fun buildCalendarGrid(monthStartCal: Calendar): List<CalendarGridCell> {
    val cal = (monthStartCal.clone() as Calendar).apply {
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val currentMonth = cal.get(Calendar.MONTH)
    val firstDayOfWeekOffset = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    cal.add(Calendar.DAY_OF_MONTH, -firstDayOfWeekOffset)

    return List(35) {
        val dayNum = cal.get(Calendar.DAY_OF_MONTH)
        val inMonth = cal.get(Calendar.MONTH) == currentMonth
        val millis = normalizeDayMillis(cal.timeInMillis)
        cal.add(Calendar.DAY_OF_MONTH, 1)
        CalendarGridCell(dayNum, millis, inMonth)
    }
}

@Composable
private fun HomeCalendarGridSection(
    modifier: Modifier,
    monthTitle: String,
    calendarCells: List<CalendarGridCell>,
    selectedDateMillis: Long,
    todayMillis: Long,
    taskDaysSet: Set<Long>,
    onChangeMonth: (Int) -> Unit,
    onSelectDate: (Long) -> Unit,
    overCoverImage: Boolean = false,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val uColors = LocalUniverseColors.current
    val navButtonBg = if (overCoverImage) Color.White.copy(alpha = 0.22f) else uColors.primarySoft
    val navButtonTint = if (overCoverImage) Color.White else uColors.primary
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = monthTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (overCoverImage) Color.White else uColors.inkPrimary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(navButtonBg)
                        .clickable { onChangeMonth(-1) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Bulan sebelumnya",
                        tint = navButtonTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(navButtonBg)
                        .clickable { onChangeMonth(1) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Bulan berikutnya",
                        tint = navButtonTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                trailingAction?.invoke()
            }
        }

        val dayLabels = listOf("M", "S", "S", "R", "K", "J", "S")
        Row(modifier = Modifier.fillMaxWidth()) {
            dayLabels.forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (overCoverImage) Color(0xFFDCEEF5) else uColors.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        calendarCells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                week.forEach { cell ->
                    val isSelected = cell.dayMillis == selectedDateMillis
                    val isToday = cell.dayMillis == todayMillis
                    val hasMarker = cell.dayMillis in taskDaysSet

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSelected && overCoverImage -> Color.White
                                    isSelected -> uColors.primary
                                    isToday && overCoverImage -> Color.White.copy(alpha = 0.24f)
                                    isToday -> uColors.primarySoft
                                    else -> Color.Transparent
                                }
                            )
                            .clickable { onSelectDate(cell.dayMillis) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = cell.dayNumber.toString(),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = when {
                                    isSelected && overCoverImage -> Color(0xFF0A222E)
                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                    cell.isCurrentMonth && overCoverImage -> Color.White
                                    cell.isCurrentMonth -> uColors.inkPrimary
                                    overCoverImage -> Color.White.copy(alpha = 0.45f)
                                    else -> uColors.inkMuted.copy(alpha = 0.65f)
                                }
                            )
                            if (hasMarker && !isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (overCoverImage) Color(0xFF9BE7FF) else uColors.primary)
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
private fun HomeTasksChecklistPanel(
    modifier: Modifier,
    selectedDateMillis: Long,
    selectedDayTasks: List<TodoTaskEntity>,
    selectedDayEvents: List<CalendarEventEntity>,
    upcomingTasks: List<TodoTaskEntity>,
    onToggleTodo: (TodoTaskEntity) -> Unit,
    onOpenProductivity: () -> Unit,
    overCoverImage: Boolean = false
) {
    val uColors = LocalUniverseColors.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Agenda • ${formatShortDate(selectedDateMillis)}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (overCoverImage) Color.White else uColors.inkPrimary
        )

        if (selectedDayEvents.isEmpty() && selectedDayTasks.isEmpty()) {
            Text(
                text = "Belum ada jadwal khusus di tanggal ini.",
                style = MaterialTheme.typography.bodySmall,
                color = if (overCoverImage) Color(0xFFD0E6F0) else uColors.inkMuted
            )
        } else {
            selectedDayEvents.take(2).forEach { ev ->
                HomeTaskRowItem(
                    label = if (ev.timeLabel.isNotBlank()) "${ev.timeLabel} • ${ev.title}" else ev.title,
                    checked = false,
                    isEvent = true,
                    overCoverImage = overCoverImage,
                    onClick = onOpenProductivity
                )
            }
            selectedDayTasks.take(3).forEach { task ->
                HomeTaskRowItem(
                    label = task.title,
                    checked = task.isCompleted,
                    isEvent = false,
                    overCoverImage = overCoverImage,
                    onClick = { onToggleTodo(task) }
                )
            }
        }

        if (upcomingTasks.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Tugas mendatang",
                style = MaterialTheme.typography.labelSmall,
                color = if (overCoverImage) Color(0xFFAEEBFF) else uColors.primary
            )
            upcomingTasks.take(3).forEach { task ->
                HomeTaskRowItem(
                    label = task.title,
                    checked = task.isCompleted,
                    isEvent = false,
                    overCoverImage = overCoverImage,
                    onClick = { onToggleTodo(task) }
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(
                onClick = onOpenProductivity,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (overCoverImage) Color.White else uColors.primary,
                    contentColor = if (overCoverImage) Color(0xFF0A222E) else MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = "EDIT",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun HomeTaskRowItem(
    label: String,
    checked: Boolean,
    isEvent: Boolean,
    overCoverImage: Boolean = false,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    when {
                        checked && overCoverImage -> Color.White
                        checked -> uColors.primary
                        isEvent -> uColors.tertiary
                        overCoverImage -> Color.White.copy(alpha = 0.22f)
                        else -> uColors.sandSurface
                    }
                )
                .border(
                    width = 0.8.dp,
                    color = if (overCoverImage) Color.White.copy(alpha = 0.5f) else uColors.hairlineBorder,
                    shape = RoundedCornerShape(4.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selesai",
                    tint = if (overCoverImage) Color(0xFF0A222E) else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
            ),
            color = when {
                checked && overCoverImage -> Color.White.copy(alpha = 0.65f)
                checked -> uColors.inkMuted
                overCoverImage -> Color.White
                else -> uColors.inkPrimary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomeUpcomingDatesStack(
    modifier: Modifier,
    baseDateMillis: Long,
    selectedDateMillis: Long,
    tasks: List<TodoTaskEntity>,
    events: List<CalendarEventEntity>,
    onSelectDate: (Long) -> Unit
) {
    val uColors = LocalUniverseColors.current
    val idLocale = remember { Locale.forLanguageTag("id-ID") }
    val dayCards = remember(baseDateMillis, tasks, events) {
        val cal = Calendar.getInstance().apply { timeInMillis = baseDateMillis }
        val monthYearFmt = SimpleDateFormat("MMMM yyyy", idLocale)
        val weekdayFmt = SimpleDateFormat("EEEE", idLocale)

        List(5) {
            val dayMillis = normalizeDayMillis(cal.timeInMillis)
            val dayNum = cal.get(Calendar.DAY_OF_MONTH).toString()
            val monthYear = monthYearFmt.format(cal.time).replaceFirstChar { it.uppercase() }
            val weekday = weekdayFmt.format(cal.time).replaceFirstChar { it.uppercase() }
            val count = tasks.count { !it.isCompleted && it.dueDateMillis > 0L && normalizeDayMillis(it.dueDateMillis) == dayMillis } +
                events.count { normalizeDayMillis(it.dateMillis) == dayMillis }
            cal.add(Calendar.DAY_OF_MONTH, 1)
            Triple(dayMillis, Triple(dayNum, monthYear, weekday), count)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        dayCards.forEach { (dayMillis, labels, count) ->
            val isSelected = dayMillis == selectedDateMillis
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectDate(dayMillis) },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) uColors.primarySoft else uColors.cardSurface,
                border = BorderStroke(
                    width = if (isSelected) 1.3.dp else 0.9.dp,
                    color = if (isSelected) uColors.primary else uColors.hairlineBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = labels.first,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = uColors.inkPrimary
                        )
                        Column {
                            Text(
                                text = labels.second,
                                style = MaterialTheme.typography.labelMedium,
                                color = uColors.inkPrimary
                            )
                            Text(
                                text = labels.third,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = uColors.inkSecondary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (count > 0) CoralAlertBadge else uColors.sandSurface
                    ) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (count > 0) Color.White else uColors.inkPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeVisualArchivesStrip(
    media: List<MediaItemEntity>,
    collections: List<CollectionEntity>,
    cardCovers: Map<String, HomeCardCoverConfig>,
    onChangeCover: (String, String) -> Unit,
    onAdjustCover: (String, String) -> Unit,
    onRemoveCover: (String) -> Unit,
    onOpenMediaDetail: (Long) -> Unit,
    onOpenCollectionDetail: (Long) -> Unit,
    onOpenPhotos: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Arsip Visual & Koleksi",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = uColors.inkPrimary
            )
            Text(
                text = "Lihat >",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = uColors.primary,
                modifier = Modifier.clickable(onClick = onOpenPhotos)
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(media, key = { "media_${it.id}" }) { item ->
                Surface(
                    modifier = Modifier
                        .width(116.dp)
                        .height(136.dp)
                        .clickable { onOpenMediaDetail(item.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val previewPath = if (item.type == MediaTypes.VIDEO && item.thumbnailPath.isNotBlank()) {
                            item.thumbnailPath
                        } else {
                            item.filePath
                        }
                        LocalFileImage(
                            path = previewPath,
                            contentDescription = item.title,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0xB2061E2B))
                                    )
                                )
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                        )
                    }
                }
            }
            items(collections, key = { "col_${it.id}" }) { col ->
                val cardId = "collection_${col.id}"
                val customCover = cardCovers[cardId]
                val hasCover = customCover?.isActive == true
                val colShape = RoundedCornerShape(16.dp)
                Surface(
                    modifier = Modifier
                        .width(142.dp)
                        .height(136.dp)
                        .clickable { onOpenCollectionDetail(col.id) },
                    shape = colShape,
                    color = uColors.cardSurface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (hasCover) Color.White.copy(alpha = 0.34f) else uColors.hairlineBorder
                    )
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (hasCover) {
                            HomeCardCoverBackgroundLayer(
                                config = customCover,
                                shape = colShape,
                                contentDescription = "Sampul ${col.title}",
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (hasCover) Color.White.copy(alpha = 0.22f) else uColors.primarySoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CollectionsBookmark,
                                        contentDescription = col.title,
                                        tint = if (hasCover) Color.White else uColors.primary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                HomeCardOverflowMenuButton(
                                    cardId = cardId,
                                    cardLabel = col.title,
                                    hasCustomCover = hasCover,
                                    overCoverImage = hasCover,
                                    onChangeCover = { onChangeCover(cardId, col.title) },
                                    onAdjustCover = { onAdjustCover(cardId, col.title) },
                                    onRemoveCover = { onRemoveCover(cardId) }
                                )
                            }
                            Column {
                                Text(
                                    text = col.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (hasCover) Color.White else uColors.inkPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Koleksi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasCover) Color(0xFFDCEEF5) else uColors.inkSecondary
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
fun JournalSummaryCard(
    entry: JournalEntryEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    EditorialCard(onClick = onClick, modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = uColors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = if (entry.isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Favorit",
                    tint = if (entry.isFavorite) uColors.primary else uColors.inkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = RichTextCodec.toPlainText(entry.body),
                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Normal),
                color = uColors.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (entry.mood.isNotBlank()) "Jurnal • ${entry.mood}" else "Jurnal Pribadi",
                    style = MaterialTheme.typography.bodySmall,
                    color = uColors.inkMuted
                )
                Text(
                    text = formatShortDate(entry.dateMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = uColors.inkMuted
                )
            }
        }
    }
}

private fun timeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..18 -> "Selamat sore"
        else -> "Selamat malam"
    }
}
