package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlin.math.abs
import com.example.ai.AiSpeechLanguage
import com.example.data.content.ExploreCatalog
import com.example.data.local.CuratedKinds
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.ui.collections.ManualMovieStudioScreen
import com.example.ui.collections.MovieDetailScreen
import com.example.ui.collections.MovieDiaryScreen
import com.example.ui.collections.MoviesCatalogScreen
import com.example.ui.collections.OceanBlueColors
import com.example.ui.collections.PersonalCollectionsHubScreen
import com.example.data.local.WritingTypes
import com.example.ui.components.LunariDocumentCodec
import com.example.ui.components.LunariFloatingLiveBubbleOverlay
import com.example.ui.components.LunariVoiceSettingsSheet
import com.example.ui.components.UniverseBottomBar
import com.example.ui.dreamwall.DreamWallScreen
import com.example.ui.navigation.LibrarySections
import com.example.ui.navigation.Routes
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.music.rememberPersuariMusicController
import com.example.widgets.WidgetLaunchTarget
import kotlinx.coroutines.flow.collectLatest

private val mainTabOrder = listOf(
    Routes.HOME,
    Routes.LIBRARY,
    Routes.CREATE,
    Routes.EXPLORE,
    Routes.PROFILE
)

private val bottomBarRoutes = mainTabOrder.toSet()

@Composable
fun UniverseApp(
    viewModel: UniverseViewModel = viewModel(),
    initialWidgetTarget: WidgetLaunchTarget? = null,
    onConsumeWidgetTarget: () -> Unit = {}
) {
    val navController = rememberNavController()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiUiState.collectAsStateWithLifecycle()
    val liveCallState by viewModel.liveCallUiState.collectAsStateWithLifecycle()
    val sharedPageContext by viewModel.sharedPageContext.collectAsStateWithLifecycle()
    val appearance by viewModel.appearanceSettings.collectAsStateWithLifecycle()
    val themeStudioState by viewModel.themeStudioState.collectAsStateWithLifecycle()
    val lunariCustomization by viewModel.lunariCustomization.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    LaunchedEffect(currentRoute) {
        viewModel.updateActiveScreenRoute(currentRoute)
    }
    val context = LocalContext.current
    val musicController = rememberPersuariMusicController(context)
    var askedMusicNotifPermission by remember { mutableStateOf(false) }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> /* Non-blocking: audio playback works regardless */ }

    val requestPlayWithNotificationHint: (com.example.data.local.MediaItemEntity, List<com.example.data.local.MediaItemEntity>) -> Unit =
        remember(context, musicController) {
            { item, queue ->
                if (!askedMusicNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        askedMusicNotifPermission = true
                        runCatching { notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    }
                }
                musicController.playOrToggle(item, queue)
            }
        }

    LaunchedEffect(state.audioItems) {
        musicController.syncAvailableTracks(state.audioItems)
    }

    LaunchedEffect(musicController.errorMessage, currentRoute) {
        val err = musicController.errorMessage ?: return@LaunchedEffect
        if (currentRoute == Routes.PROFILE) {
            snackbarHostState.showSnackbar(err)
            musicController.clearError()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.feedback.collectLatest { event ->
            val msg = when (event) {
                is UiFeedback.Success -> event.message
                is UiFeedback.Error -> event.message
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navigateTab: (String) -> Unit = remember(navController) {
        { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.aiNavigationRequests.collectLatest { targetRoute ->
            viewModel.minimizeAiAssistant()
            if (targetRoute in bottomBarRoutes) {
                navigateTab(targetRoute)
            } else {
                navController.navigate(targetRoute) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(initialWidgetTarget) {
        val target = initialWidgetTarget ?: return@LaunchedEffect
        val route = target.route
        if (!route.isNullOrBlank()) {
            if (route in bottomBarRoutes) {
                navigateTab(route)
            } else {
                runCatching {
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                }
            }
        }
        if (target.openLunariChat) {
            viewModel.openAiAssistant()
        }
        onConsumeWidgetTarget()
    }

    val hasBottomBar = currentRoute in bottomBarRoutes || currentRoute == Routes.DREAM_WALL
    val isDedicatedWritingScreen = currentRoute == Routes.JOURNAL_EDITOR ||
        currentRoute == Routes.WRITING_EDITOR ||
        currentRoute == Routes.LUNARI_CHESS ||
        currentRoute == Routes.PDF_READER
    val aiBottomOffset = if (hasBottomBar) 86.dp else 18.dp
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val canSwipeTabs = hasBottomBar &&
        !aiState.isOpen &&
        !liveCallState.isMiniPanelExpanded &&
        !aiState.isVoiceSettingsOpen &&
        !isImeVisible

    MyLittleUniverseTheme(
        appearanceSettings = appearance,
        themeStudioState = themeStudioState,
        lunariCustomization = lunariCustomization
    ) {
        val uColors = LocalUniverseColors.current
        val isDark = LocalUniverseIsDark.current

        val useLightSystemBarIcons = isDark || currentRoute == Routes.DREAM_WALL || isDedicatedWritingScreen
        DisposableEffect(useLightSystemBarIcons, context) {
            val activity = context as? ComponentActivity
            if (activity != null) {
                runCatching {
                    val barStyle = if (useLightSystemBarIcons) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                    activity.enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle
                    )
                }
            }
            onDispose {}
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
            containerColor = uColors.bg,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = uColors.inkPrimary,
                        contentColor = uColors.bg,
                        actionColor = uColors.primarySoft
                    )
                }
            },
            bottomBar = {
                if (currentRoute in bottomBarRoutes || currentRoute == Routes.DREAM_WALL) {
                        val isHomeFrosted = (currentRoute == Routes.HOME || currentRoute == Routes.DREAM_WALL) && !isDark
                        val isDarkBottomBar = isDark
                        val darkBottomColor = when {
                            isDark && currentRoute == Routes.PROFILE -> OceanBlueColors.AbyssBg
                            isDark -> uColors.cardSurface
                            else -> Color(0xFF16202B)
                        }
                        UniverseBottomBar(
                            currentRoute = currentRoute,
                            onNavigate = navigateTab,
                            darkSurface = isDarkBottomBar,
                            darkContainerColor = darkBottomColor,
                            frostedBlueSurface = isHomeFrosted
                        )
                }
            }
        ) { innerPadding ->
        val latestNavigateTab by rememberUpdatedState(navigateTab)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (currentRoute == Routes.PDF_READER) 0.dp else innerPadding.calculateBottomPadding())
                .pointerInput(currentRoute, canSwipeTabs) {
                    if (!canSwipeTabs || currentRoute == null) return@pointerInput
                    val currentIndex = mainTabOrder.indexOf(currentRoute)
                    if (currentIndex == -1) return@pointerInput

                    val edgeExclusionPx = with(this) { 24.dp.toPx() }
                    val swipeThresholdPx = with(this) { 56.dp.toPx() }
                    val touchSlop = viewConfiguration.touchSlop

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        if (startX < edgeExclusionPx || startX > size.width - edgeExclusionPx) {
                            return@awaitEachGesture
                        }

                        var totalDx = 0f
                        var totalDy = 0f
                        var lockedHorizontal = false
                        var aborted = false

                        while (!aborted) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break

                            if (change.isConsumed) {
                                aborted = true
                                break
                            }

                            val delta = change.position - change.previousPosition
                            totalDx += delta.x
                            totalDy += delta.y

                            if (!lockedHorizontal) {
                                val absDx = abs(totalDx)
                                val absDy = abs(totalDy)
                                if (absDy > touchSlop && absDy >= absDx) {
                                    aborted = true
                                    break
                                }
                                if (absDx > touchSlop * 1.2f && absDx > absDy * 1.5f) {
                                    val movingLeft = totalDx < 0f
                                    val hasTarget = if (movingLeft) {
                                        currentIndex < mainTabOrder.lastIndex
                                    } else {
                                        currentIndex > 0
                                    }
                                    if (!hasTarget) {
                                        aborted = true
                                        break
                                    }
                                    lockedHorizontal = true
                                    change.consume()
                                }
                            } else {
                                change.consume()
                            }
                        }

                        if (!aborted && lockedHorizontal && abs(totalDx) >= swipeThresholdPx) {
                            val targetIndex = if (totalDx < 0f) currentIndex + 1 else currentIndex - 1
                            if (targetIndex in mainTabOrder.indices) {
                                latestNavigateTab(mainTabOrder[targetIndex])
                            }
                        }
                    }
                }
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                enterTransition = {
                    val fromIdx = mainTabOrder.indexOf(initialState.destination.route)
                    val toIdx = mainTabOrder.indexOf(targetState.destination.route)
                    if (fromIdx != -1 && toIdx != -1 && fromIdx != toIdx) {
                        val dir = if (toIdx > fromIdx) {
                            AnimatedContentTransitionScope.SlideDirection.Left
                        } else {
                            AnimatedContentTransitionScope.SlideDirection.Right
                        }
                        slideIntoContainer(dir, animationSpec = tween(220)) + fadeIn(tween(180))
                    } else {
                        fadeIn(tween(180))
                    }
                },
                exitTransition = {
                    val fromIdx = mainTabOrder.indexOf(initialState.destination.route)
                    val toIdx = mainTabOrder.indexOf(targetState.destination.route)
                    if (fromIdx != -1 && toIdx != -1 && fromIdx != toIdx) {
                        val dir = if (toIdx > fromIdx) {
                            AnimatedContentTransitionScope.SlideDirection.Left
                        } else {
                            AnimatedContentTransitionScope.SlideDirection.Right
                        }
                        slideOutOfContainer(dir, animationSpec = tween(220)) + fadeOut(tween(150))
                    } else {
                        fadeOut(tween(150))
                    }
                }
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        state = state,
                        onOpenCreate = { navigateTab(Routes.CREATE) },
                        onOpenJournalEditor = { id -> navController.navigate(Routes.journalEditor(id)) },
                        onOpenJournalDetail = { id -> navController.navigate(Routes.journalDetail(id)) },
                        onOpenMediaDetail = { id -> navController.navigate(Routes.mediaDetail(id)) },
                        onOpenArticleReader = { id -> navController.navigate(Routes.articleReader(id)) },
                        onOpenCollectionDetail = { id -> navController.navigate(Routes.collectionDetail(id)) },
                        onOpenLibrarySection = { sec -> navController.navigate(Routes.librarySection(sec)) },
                        onOpenExplore = { navigateTab(Routes.EXPLORE) },
                        onOpenProductivity = { navController.navigate(Routes.PRODUCTIVITY) },
                        onOpenBrowser = { navController.navigate(Routes.browser()) },
                        onOpenLibrary = { navigateTab(Routes.LIBRARY) },
                        onOpenProfile = { navigateTab(Routes.PROFILE) },
                        onOpenSpatialGallery = { navController.navigate(Routes.spatialGallery()) },
                        onOpenSchoolHub = {},
                        onOpenThemeStudio = { navController.navigate(Routes.THEME_STUDIO) },
                        onOpenLunariStudio = { navController.navigate(Routes.LUNARI_STUDIO) },
                        onOpenLunariChess = { navController.navigate(Routes.LUNARI_CHESS) },
                        onOpenAiAssistant = { viewModel.openAiAssistant() },
                        onOpenBook = { bookKey -> navController.navigate(Routes.bookDetail(bookKey)) },
                        onOpenMovieDetail = { id -> navController.navigate(Routes.movieDetail(id)) },
                        onOpenExploreTopic = { topicId -> navController.navigate(Routes.exploreDetail(topicId)) },
                        onToggleTodo = { viewModel.toggleTodoCompleted(it) },
                        onOpenDreamWall = {
                            navController.navigate(Routes.DREAM_WALL) {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        state = state,
                        onOpenSection = { sec ->
                            when (sec) {
                                LibrarySections.PRODUCTIVITY -> navController.navigate(Routes.PRODUCTIVITY)
                                LibrarySections.FILMS -> navController.navigate(Routes.MOVIES_CATALOG)
                                LibrarySections.WEB_CLIPS -> navController.navigate(Routes.WEB_CLIP_ARCHIVE)
                                else -> navController.navigate(Routes.librarySection(sec))
                            }
                        },
                        onOpenJournalDetail = { id -> navController.navigate(Routes.journalDetail(id)) },
                        onOpenArticleReader = { id -> navController.navigate(Routes.articleReader(id)) },
                        onOpenMediaDetail = { id -> navController.navigate(Routes.mediaDetail(id)) },
                        onOpenCollectionDetail = { id -> navController.navigate(Routes.collectionDetail(id)) },
                        onOpenExploreTopic = { topicId -> navController.navigate(Routes.exploreDetail(topicId)) },
                        onOpenBrowser = { url -> navController.navigate(Routes.browser(url)) },
                        onOpenJournalEditor = { id -> navController.navigate(Routes.journalEditor(id)) },
                        onOpenWritingEditor = { type, id -> navController.navigate(Routes.writingEditor(type, id)) },
                        onOpenPhotoUpload = { navController.navigate(Routes.PHOTO_UPLOAD) },
                        onOpenVideoUpload = { navController.navigate(Routes.VIDEO_UPLOAD) },
                        onOpenCollectionEditor = { id -> navController.navigate(Routes.collectionEditor(id)) },
                        onSaveBook = { id, title, creator, notes, tag, uri, fav ->
                            viewModel.saveCuratedItem(
                                id = id,
                                kind = CuratedKinds.BOOK,
                                title = title,
                                creatorOrSubtitle = creator,
                                notes = notes,
                                externalUrl = "",
                                statusOrTag = tag,
                                unlockDateMillis = 0L,
                                imageUri = uri,
                                isFavorite = fav
                            )
                        },
                        onToggleCuratedFavorite = { viewModel.toggleCuratedFavorite(it) },
                        onDeleteCuratedItem = { viewModel.deleteCuratedItem(it) },
                        onOpenBook = { bookKey -> navController.navigate(Routes.bookDetail(bookKey)) },
                        onOpenSpatialGallery = { sec -> navController.navigate(Routes.spatialGallery(sec)) },
                        onOpenSchoolHub = {},
                        onOpenCornellNotes = {},
                        onOpenLearningArchive = {},
                        onOpenNotesDashboard = { navController.navigate(Routes.NOTES_DASHBOARD) },
                        onOpenMovieDetail = { id -> navController.navigate(Routes.movieDetail(id)) },
                        onOpenMovieEditor = { navController.navigate(Routes.movieEditor(0L)) },
                        onOpenWebClips = { navController.navigate(Routes.WEB_CLIP_ARCHIVE) },
                        onOpenWebClipDetail = { id -> navController.navigate(Routes.webClipDetail(id)) }
                    )
                }

                composable(Routes.CREATE) {
                    CreateScreen(
                        onUploadPhoto = { navController.navigate(Routes.PHOTO_UPLOAD) },
                        onUploadVideo = { navController.navigate(Routes.VIDEO_UPLOAD) },
                        onWriteNote = { navController.navigate(Routes.writingEditor(WritingTypes.NOTE, 0L)) },
                        onWriteArticle = { navController.navigate(Routes.writingEditor(WritingTypes.ARTICLE, 0L)) },
                        onCreateJournal = { navController.navigate(Routes.journalEditor(0L)) },
                        onAddCollection = { navController.navigate(Routes.collectionEditor(0L)) },
                        onOpenSection = { sec -> navController.navigate(Routes.librarySection(sec)) },
                        onOpenProductivity = { navController.navigate(Routes.PRODUCTIVITY) },
                        onOpenBrowser = { navController.navigate(Routes.browser()) },
                        onOpenSpatialGallery = { navController.navigate(Routes.spatialGallery()) },
                        onOpenSchoolHub = {},
                        onCreateCornellNote = {},
                        onOpenLearningArchive = {},
                        onOpenNotesDashboard = { navController.navigate(Routes.NOTES_DASHBOARD) },
                        state = state,
                        onOpenJournalDetail = { id -> navController.navigate(Routes.journalDetail(id)) },
                        onOpenArticleReader = { id -> navController.navigate(Routes.articleReader(id)) },
                        onOpenMediaDetail = { id -> navController.navigate(Routes.mediaDetail(id)) },
                        onOpenCollectionDetail = { id -> navController.navigate(Routes.collectionDetail(id)) },
                        onToggleTodo = { viewModel.toggleTodoCompleted(it) },
                        onStartLunariVoice = {
                            viewModel.minimizeAiAssistant()
                            viewModel.startFloatingLiveCall()
                        }
                    )
                }

                composable(Routes.NOTES_DASHBOARD) {
                    NotesDashboardScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onOpenReader = { id -> navController.navigate(Routes.articleReader(id)) },
                        onOpenEditor = { type, id -> navController.navigate(Routes.writingEditor(type, id)) },
                        onCreateNoteInFolder = { navController.navigate(Routes.writingEditor(WritingTypes.NOTE, 0L)) },
                        onToggleFavorite = { viewModel.toggleWritingFavorite(it) },
                        onTogglePin = { viewModel.toggleWritingPin(it) },
                        onToggleArchive = { viewModel.toggleWritingArchive(it) },
                        onDuplicate = { viewModel.duplicateWriting(it) },
                        onMoveToFolder = { w, folderId -> viewModel.moveWritingToFolder(w, folderId) },
                        onSoftDelete = { viewModel.softDeleteWriting(it) },
                        onRestore = { viewModel.restoreWriting(it) },
                        onPermanentDelete = { viewModel.deleteWriting(it) },
                        onSaveFolder = { name, colorHex -> viewModel.saveNoteFolder(0L, name, colorHex) },
                        onDeleteFolder = { id -> viewModel.deleteNoteFolder(id) },
                        onCopyCoverImageUri = { uri -> viewModel.copyNoteImageUri(uri) },
                        onSaveCoverUpdate = { note, updatedCover ->
                            viewModel.saveWriting(
                                id = note.id,
                                type = note.type,
                                title = note.title,
                                subtitle = note.subtitle,
                                body = note.body,
                                category = note.category,
                                coverImageUri = null,
                                isFavorite = note.isFavorite,
                                coverImagePathOverride = updatedCover.imagePath,
                                coverConfigJson = LunariDocumentCodec.serializeCoverConfig(updatedCover),
                                collagesJson = note.collagesJson,
                                folderId = note.folderId,
                                tags = note.tags,
                                isPinned = note.isPinned
                            )
                        }
                    )
                }

                composable(Routes.EXPLORE) {
                    ExploreScreen(
                        state = state,
                        onOpenTopic = { topicId ->
                            val topic = ExploreCatalog.allTopics.firstOrNull { it.id == topicId }
                            if (topic?.universe == "LITERARY" || topic?.chapters?.isNotEmpty() == true) {
                                navController.navigate(Routes.bookDetail("topic_$topicId"))
                            } else {
                                navController.navigate(Routes.exploreDetail(topicId))
                            }
                        },
                        onOpenJournal = { id -> navController.navigate(Routes.journalDetail(id)) },
                        onOpenArticle = { id -> navController.navigate(Routes.articleReader(id)) },
                        onOpenBrowser = { query -> navController.navigate(Routes.browser(query)) },
                        onOpenWebClips = { navController.navigate(Routes.WEB_CLIP_ARCHIVE) },
                        onOpenTanyaLunari = { draftPrompt ->
                            if (!draftPrompt.isNullOrBlank()) {
                                viewModel.updateAiInputDraft(draftPrompt)
                            }
                            viewModel.openAiAssistant()
                        },
                        onSaveRefleksiJournal = { id, title, body, dateMillis, onSaved ->
                            viewModel.saveJournal(
                                id = id,
                                title = title.ifBlank { "Refleksi Ruang Iman" },
                                body = body,
                                dateMillis = dateMillis,
                                mood = "Tenang",
                                tags = com.example.data.iman.REFLEKSI_JOURNAL_TAG,
                                isFavorite = false,
                                onSaved = onSaved
                            )
                        }
                    )
                }

                composable(Routes.PROFILE) {
                    ProfileScreen(
                        state = state,
                        onEditProfile = { navController.navigate(Routes.PROFILE_EDIT) },
                        onOpenBackup = { navController.navigate(Routes.BACKUP_RESTORE) },
                        onOpenCreate = { navigateTab(Routes.CREATE) },
                        onOpenLibrary = { navigateTab(Routes.LIBRARY) },
                        onOpenLibrarySection = { sec -> navController.navigate(Routes.librarySection(sec)) },
                        onOpenMediaDetail = { id -> navController.navigate(Routes.mediaDetail(id)) },
                        onOpenCollectionDetail = { id -> navController.navigate(Routes.collectionDetail(id)) },
                        onOpenJournalDetail = { id -> navController.navigate(Routes.journalDetail(id)) },
                        onOpenArticleReader = { id -> navController.navigate(Routes.articleReader(id)) },
                        onOpenBrowser = { url -> navController.navigate(Routes.browser(url)) },
                        onOpenSpatialGallery = { navController.navigate(Routes.spatialGallery()) },
                        onOpenProductivity = { navController.navigate(Routes.PRODUCTIVITY) },
                        onOpenVoiceSettings = { viewModel.openVoiceSettings() },
                        onOpenPersonalization = { navController.navigate(Routes.PERSONALIZATION_SETTINGS) },
                        onOpenThemeStudio = { navController.navigate(Routes.THEME_STUDIO) },
                        onOpenLunariStudio = { navController.navigate(Routes.LUNARI_STUDIO) },
                        onOpenLunariChess = { navController.navigate(Routes.LUNARI_CHESS) },
                        onOpenWidgetsHub = { navController.navigate(Routes.WIDGETS_SETTINGS) },
                        onOpenMoviesCatalog = { navController.navigate(Routes.MOVIES_CATALOG) },
                        onOpenMovieDetail = { id -> navController.navigate(Routes.movieDetail(id)) },
                        onOpenMovieDiary = { navController.navigate(Routes.MOVIE_DIARY) },
                        onOpenCollectionsHub = { navController.navigate(Routes.COLLECTIONS_HUB) },
                        currentPlayingTrackId = musicController.playingTrackId,
                        isMusicPlaying = musicController.isPlaying,
                        currentPlayingTitle = musicController.playingTitle,
                        currentPlayingArtist = musicController.playingArtist,
                        currentPlayingCoverPath = musicController.playingCoverPath,
                        onToggleProfileMusic = { track ->
                            requestPlayWithNotificationHint(track, state.audioItems)
                        },
                        isLunariBubbleHidden = aiState.isFloatingBubbleHidden,
                        onToggleLunariBubbleHidden = {
                            viewModel.setFloatingBubbleHidden(!aiState.isFloatingBubbleHidden)
                        }
                    )
                }

                composable(Routes.MOVIES_CATALOG) {
                    MoviesCatalogScreen(
                        movies = state.personalMovies,
                        diaryEntries = state.movieDiaryEntries,
                        onOpenMovieDetail = { id -> navController.navigate(Routes.movieDetail(id)) },
                        onAddMovie = { navController.navigate(Routes.movieEditor(0L)) },
                        onOpenDiary = { navController.navigate(Routes.MOVIE_DIARY) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.MOVIE_EDITOR,
                    arguments = listOf(navArgument("movieId") { type = NavType.LongType })
                ) { entry ->
                    val movieId = entry.arguments?.getLong("movieId") ?: 0L
                    val existingMovie = if (movieId > 0L) state.personalMovies.firstOrNull { it.id == movieId } else null
                    ManualMovieStudioScreen(
                        existingMovie = existingMovie,
                        onSave = { id, title, orig, lang, year, runtime, genres, overview, director, uri, removePoster, watched, watchlist, fav, rating, review, quote, watchDate ->
                            viewModel.saveManualMovie(
                                id = id,
                                title = title,
                                originalTitle = orig,
                                originalLanguage = lang,
                                year = year,
                                runtimeMinutes = runtime,
                                genresCsv = genres,
                                overview = overview,
                                director = director,
                                posterUri = uri,
                                removeExistingPoster = removePoster,
                                isWatched = watched,
                                isWatchlist = watchlist,
                                isFavorite = fav,
                                rating = rating,
                                review = review,
                                shortQuote = quote,
                                watchedDateMillis = watchDate,
                                onDone = { savedId ->
                                    if (id == 0L && savedId > 0L) {
                                        navController.popBackStack()
                                        navController.navigate(Routes.movieDetail(savedId))
                                    } else {
                                        navController.popBackStack()
                                    }
                                }
                            )
                        },
                        onOpenBrowser = { url -> navController.navigate(Routes.browser(url)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.MOVIE_DETAIL,
                    arguments = listOf(navArgument("movieId") { type = NavType.LongType })
                ) { entry ->
                    val movieId = entry.arguments?.getLong("movieId") ?: 0L
                    val movie = state.personalMovies.firstOrNull { it.id == movieId }
                    MovieDetailScreen(
                        movie = movie,
                        diaryEntries = state.movieDiaryEntries,
                        collections = state.collections,
                        onUpdateMovie = { viewModel.updatePersonalMovie(it) },
                        onLogDiary = { id, date, rating, note, rewatch ->
                            viewModel.logMovieDiaryEntry(id, date, rating, note, rewatch)
                        },
                        onDeleteDiaryEntry = { viewModel.deleteMovieDiaryEntry(it) },
                        onAddToCollection = { colId, m -> viewModel.addMovieToCustomCollection(colId, m) },
                        onEditMovie = { id -> navController.navigate(Routes.movieEditor(id)) },
                        onDeleteMovie = { m ->
                            viewModel.deletePersonalMovie(m) {
                                navController.popBackStack()
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.MOVIE_DIARY) {
                    MovieDiaryScreen(
                        movies = state.personalMovies,
                        diaryEntries = state.movieDiaryEntries,
                        onOpenMovieDetail = { id -> navController.navigate(Routes.movieDetail(id)) },
                        onDeleteDiaryEntry = { viewModel.deleteMovieDiaryEntry(it) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.COLLECTIONS_HUB) {
                    PersonalCollectionsHubScreen(
                        state = state,
                        collectionMetas = state.collectionMetas,
                        collectionEngineItems = state.collectionEngineItems,
                        onOpenMoviesCatalog = { navController.navigate(Routes.MOVIES_CATALOG) },
                        onOpenLibrarySection = { sec -> navController.navigate(Routes.librarySection(sec)) },
                        onOpenCollectionDetail = { id -> navController.navigate(Routes.collectionDetail(id)) },
                        onCreateCategorizedCollection = { title, desc, cat, uri ->
                            viewModel.createCategorizedCollection(title, desc, cat, uri)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.DREAM_WALL) {
                    DreamWallScreen(
                        items = state.dreamWallItems,
                        onSaveItem = { id, title, desc, reason, notes, type, target, unlock, status, uri, removePhoto, onSaved ->
                            viewModel.saveDreamWallItem(
                                id = id,
                                title = title,
                                description = desc,
                                reason = reason,
                                personalNotes = notes,
                                paperType = type,
                                targetTimeLabel = target,
                                unlockDateMillis = unlock,
                                status = status,
                                newPhotoUri = uri,
                                removeExistingPhoto = removePhoto,
                                onSaved = onSaved
                            )
                        },
                        onChangeStatus = { id, status ->
                            viewModel.updateDreamWallStatus(id, status)
                        },
                        onDeleteItem = { id, onDeleted ->
                            viewModel.deleteDreamWallItem(id, onDeleted)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.JOURNAL_EDITOR,
                    arguments = listOf(navArgument("journalId") { type = NavType.LongType })
                ) { entry ->
                    val journalId = entry.arguments?.getLong("journalId") ?: 0L
                    val existing = state.journals.firstOrNull { it.id == journalId }
                    JournalEditorScreen(
                        existingEntry = existing,
                        onSave = { id, title, body, dateMillis, mood, tags, isFav ->
                            viewModel.saveJournal(id, title, body, dateMillis, mood, tags, isFav) {
                                navController.popBackStack()
                            }
                        },
                        onDelete = if (existing != null) { id ->
                            viewModel.deleteJournal(id) {
                                navController.popBackStack()
                            }
                        } else null,
                        onBack = { navController.popBackStack() },
                        noteFolders = state.noteFolders,
                        onCopyImageUri = { uri -> viewModel.copyNoteImageUri(uri) },
                        onCopyMultipleUris = { uris -> viewModel.copyCollageImageUris(uris) },
                        onSaveRich = { id, title, body, dateMillis, mood, tags, isFav, coverImgPath, coverConfigJson, collagesJson, folderId, isPinned ->
                            viewModel.saveJournal(
                                id = id,
                                title = title,
                                body = body,
                                dateMillis = dateMillis,
                                mood = mood,
                                tags = tags,
                                isFavorite = isFav,
                                coverImagePath = coverImgPath,
                                coverImageUri = null,
                                coverConfigJson = coverConfigJson,
                                collagesJson = collagesJson,
                                folderId = folderId,
                                isPinned = isPinned
                            ) {
                                navController.popBackStack()
                            }
                        },
                        onAutosave = { id, title, body, dateMillis, mood, tags, isFav, coverImgPath, coverConfigJson, collagesJson, folderId, isPinned ->
                            viewModel.autosaveJournal(
                                id = id,
                                title = title,
                                body = body,
                                dateMillis = dateMillis,
                                mood = mood,
                                tags = tags,
                                isFavorite = isFav,
                                coverImagePath = coverImgPath,
                                coverConfigJson = coverConfigJson,
                                collagesJson = collagesJson,
                                folderId = folderId,
                                isPinned = isPinned
                            )
                        }
                    )
                }

                composable(
                    route = Routes.JOURNAL_DETAIL,
                    arguments = listOf(navArgument("journalId") { type = NavType.LongType })
                ) { entry ->
                    val journalId = entry.arguments?.getLong("journalId") ?: 0L
                    val existing = state.journals.firstOrNull { it.id == journalId }
                    JournalDetailScreen(
                        entry = existing,
                        onEdit = { id -> navController.navigate(Routes.journalEditor(id)) },
                        onToggleFavorite = { viewModel.toggleJournalFavorite(it) },
                        onDelete = { id ->
                            viewModel.deleteJournal(id) {
                                navController.popBackStack()
                            }
                        },
                        onBack = { navController.popBackStack() },
                        authorName = state.profile.displayName.ifBlank { "Kamu" },
                        authorAvatarPath = state.profile.avatarPath
                    )
                }

                composable(Routes.PHOTO_UPLOAD) {
                    MediaUploadScreen(
                        isVideo = false,
                        collections = state.collections,
                        isBusy = state.isBusy,
                        onSave = { uri, title, desc, tags, colId, isFav, orientation ->
                            viewModel.uploadMedia(uri, false, title, desc, tags, colId, isFav, orientation) {
                                navController.popBackStack()
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.VIDEO_UPLOAD) {
                    MediaUploadScreen(
                        isVideo = true,
                        collections = state.collections,
                        isBusy = state.isBusy,
                        onSave = { uri, title, desc, tags, colId, isFav, orientation ->
                            viewModel.uploadMedia(uri, true, title, desc, tags, colId, isFav, orientation) {
                                navController.popBackStack()
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.MEDIA_DETAIL,
                    arguments = listOf(navArgument("mediaId") { type = NavType.LongType })
                ) { entry ->
                    val mediaId = entry.arguments?.getLong("mediaId") ?: 0L
                    val item = (state.photos + state.videos + state.audioItems).firstOrNull { it.id == mediaId }
                    val archiveItems = when (item?.type) {
                        MediaTypes.VIDEO -> state.videos
                        MediaTypes.AUDIO -> state.audioItems
                        else -> state.photos
                    }
                    MediaDetailScreen(
                        item = item,
                        allArchiveItems = archiveItems,
                        collections = state.collections,
                        onToggleFavorite = { viewModel.toggleMediaFavorite(it) },
                        onUpdateMetadata = { m, title, desc, tags, colId, isFav, orientation ->
                            viewModel.updateMediaMetadata(m, title, desc, tags, colId, isFav, orientation)
                        },
                        onDelete = { m ->
                            viewModel.deleteMedia(m) {
                                navController.popBackStack()
                            }
                        },
                        onAddNewMedia = {
                            navController.navigate(
                                if (item?.type == MediaTypes.VIDEO) Routes.VIDEO_UPLOAD else Routes.PHOTO_UPLOAD
                            )
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.WRITING_EDITOR,
                    arguments = listOf(
                        navArgument("writingType") { type = NavType.StringType },
                        navArgument("writingId") { type = NavType.LongType }
                    )
                ) { entry ->
                    val writingType = entry.arguments?.getString("writingType") ?: WritingTypes.NOTE
                    val writingId = entry.arguments?.getLong("writingId") ?: 0L
                    val existing = (state.articles + state.notes).firstOrNull { it.id == writingId }
                    WritingEditorScreen(
                        writingType = writingType,
                        existingEntry = existing,
                        onSave = { id, type, title, subtitle, body, category, coverUri, isFav ->
                            viewModel.saveWriting(id, type, title, subtitle, body, category, coverUri, isFav) {
                                navController.popBackStack()
                            }
                        },
                        onDelete = if (existing != null) { w ->
                            viewModel.deleteWriting(w) {
                                navController.popBackStack()
                            }
                        } else null,
                        onBack = { navController.popBackStack() },
                        noteFolders = state.noteFolders,
                        onCopyImageUri = { uri -> viewModel.copyNoteImageUri(uri) },
                        onCopyMultipleUris = { uris -> viewModel.copyCollageImageUris(uris) },
                        onSaveRich = { id, type, title, subtitle, body, category, coverUri, isFav, coverPathOverride, coverConfigJson, collagesJson, folderId, tags, isPinned ->
                            viewModel.saveWriting(
                                id = id,
                                type = type,
                                title = title,
                                subtitle = subtitle,
                                body = body,
                                category = category,
                                coverImageUri = coverUri,
                                isFavorite = isFav,
                                coverImagePathOverride = coverPathOverride,
                                coverConfigJson = coverConfigJson,
                                collagesJson = collagesJson,
                                folderId = folderId,
                                tags = tags,
                                isPinned = isPinned
                            ) {
                                navController.popBackStack()
                            }
                        },
                        onAutosave = { id, type, title, subtitle, body, category, isFav, coverImgPath, coverConfigJson, collagesJson, folderId, tags, isPinned ->
                            viewModel.autosaveWriting(
                                id = id,
                                type = type,
                                title = title,
                                subtitle = subtitle,
                                body = body,
                                category = category,
                                isFavorite = isFav,
                                coverImagePath = coverImgPath,
                                coverConfigJson = coverConfigJson,
                                collagesJson = collagesJson,
                                folderId = folderId,
                                tags = tags,
                                isPinned = isPinned
                            )
                        }
                    )
                }

                composable(
                    route = Routes.ARTICLE_READER,
                    arguments = listOf(navArgument("writingId") { type = NavType.LongType })
                ) { entry ->
                    val writingId = entry.arguments?.getLong("writingId") ?: 0L
                    val writing = (state.articles + state.notes).firstOrNull { it.id == writingId }
                    ArticleReaderScreen(
                        article = writing,
                        profile = state.profile,
                        isSharedWithLunari = sharedPageContext.hasUserConsent &&
                            sharedPageContext.sourceType == "article" &&
                            sharedPageContext.title == (writing?.title ?: ""),
                        onToggleShareWithLunari = { enabled, title, excerpt ->
                            viewModel.setSharedPageContextConsent(
                                enabled = enabled,
                                sourceType = "article",
                                title = title,
                                url = "",
                                excerpt = excerpt
                            )
                        },
                        onMarkViewed = { viewModel.markArticleViewed(it) },
                        onEdit = { id ->
                            val type = writing?.type ?: WritingTypes.ARTICLE
                            navController.navigate(Routes.writingEditor(type, id))
                        },
                        onToggleFavorite = { viewModel.toggleWritingFavorite(it) },
                        onDelete = { w ->
                            viewModel.deleteWriting(w) {
                                navController.popBackStack()
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.COLLECTION_EDITOR,
                    arguments = listOf(navArgument("collectionId") { type = NavType.LongType })
                ) { entry ->
                    val colId = entry.arguments?.getLong("collectionId") ?: 0L
                    val existing = state.collections.firstOrNull { it.id == colId }
                    CollectionEditorScreen(
                        existing = existing,
                        onSave = { id, title, desc, coverUri, isFav ->
                            viewModel.saveCollection(id, title, desc, coverUri, isFav) {
                                navController.popBackStack()
                            }
                        },
                        onDelete = if (existing != null) { col ->
                            viewModel.deleteCollection(col) {
                                navController.popBackStack()
                            }
                        } else null,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.COLLECTION_DETAIL,
                    arguments = listOf(navArgument("collectionId") { type = NavType.LongType })
                ) { entry ->
                    val colId = entry.arguments?.getLong("collectionId") ?: 0L
                    val collection = state.collections.firstOrNull { it.id == colId }
                    CollectionDetailScreen(
                        collection = collection,
                        state = state,
                        onEditCollection = { id -> navController.navigate(Routes.collectionEditor(id)) },
                        onToggleFavorite = { viewModel.toggleCollectionFavorite(it) },
                        onDeleteCollection = { col ->
                            viewModel.deleteCollection(col) {
                                navController.popBackStack()
                            }
                        },
                        onAddItemToCollection = { cId, type, itemId ->
                            viewModel.addItemToCollection(cId, type, itemId)
                        },
                        onRemoveItemFromCollection = { cId, type, itemId ->
                            viewModel.removeItemFromCollection(cId, type, itemId)
                        },
                        onOpenMedia = { id -> navController.navigate(Routes.mediaDetail(id)) },
                        onOpenArticle = { id -> navController.navigate(Routes.articleReader(id)) },
                        onOpenJournal = { id -> navController.navigate(Routes.journalDetail(id)) },
                        onOpenMovie = { id -> navController.navigate(Routes.movieDetail(id)) },
                        onAddMovieToCollection = { cId, movie -> viewModel.addMovieToCustomCollection(cId, movie) },
                        onRemoveEngineItem = { itemId -> viewModel.removeCollectionEngineItem(itemId) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.LIBRARY_SECTION,
                    arguments = listOf(navArgument("section") { type = NavType.StringType })
                ) { entry ->
                    val section = entry.arguments?.getString("section") ?: LibrarySections.JOURNAL
                    if (section == LibrarySections.FILMS) {
                        MoviesCatalogScreen(
                            movies = state.personalMovies,
                            diaryEntries = state.movieDiaryEntries,
                            onOpenMovieDetail = { id -> navController.navigate(Routes.movieDetail(id)) },
                            onAddMovie = { navController.navigate(Routes.movieEditor(0L)) },
                            onOpenDiary = { navController.navigate(Routes.MOVIE_DIARY) },
                            onBack = { navController.popBackStack() }
                        )
                    } else if (section == LibrarySections.WEB_CLIPS) {
                        WebClipArchiveScreen(
                            webClipNotes = state.webClipNotes,
                            webClipFolders = state.webClipFolders,
                            onOpenClipDetail = { id -> navController.navigate(Routes.webClipDetail(id)) },
                            onOpenBrowser = { url -> navController.navigate(Routes.browser(url)) },
                            onCreateFolder = { name -> viewModel.saveWebExploreFolder(name = name) },
                            onDeleteFolder = { id -> viewModel.deleteWebExploreFolder(id) },
                            onToggleFavorite = { viewModel.toggleWritingFavorite(it) },
                            onDeleteClip = { viewModel.deleteWriting(it) },
                            onBack = { navController.popBackStack() }
                        )
                    } else {
                    LibrarySectionScreen(
                        section = section,
                        state = state,
                        onOpenJournalEditor = { id -> navController.navigate(Routes.journalEditor(id)) },
                        onOpenJournalDetail = { id -> navController.navigate(Routes.journalDetail(id)) },
                        onOpenPhotoUpload = { navController.navigate(Routes.PHOTO_UPLOAD) },
                        onOpenVideoUpload = { navController.navigate(Routes.VIDEO_UPLOAD) },
                        onOpenMediaDetail = { id -> navController.navigate(Routes.mediaDetail(id)) },
                        onOpenWritingEditor = { type, id -> navController.navigate(Routes.writingEditor(type, id)) },
                        onOpenArticleReader = { id -> navController.navigate(Routes.articleReader(id)) },
                        onOpenCollectionEditor = { id -> navController.navigate(Routes.collectionEditor(id)) },
                        onOpenCollectionDetail = { id -> navController.navigate(Routes.collectionDetail(id)) },
                        onSaveTimelineEvent = { id, title, desc, dateMillis, cat, uri ->
                            viewModel.saveTimelineEvent(id, title, desc, dateMillis, cat, uri)
                        },
                        onDeleteTimelineEvent = { viewModel.deleteTimelineEvent(it) },
                        onSaveCuratedItem = { id, kind, title, creator, notes, url, tag, unlockDate, uri, fav ->
                            viewModel.saveCuratedItem(id, kind, title, creator, notes, url, tag, unlockDate, uri, fav)
                        },
                        onToggleCuratedFavorite = { viewModel.toggleCuratedFavorite(it) },
                        onDeleteCuratedItem = { viewModel.deleteCuratedItem(it) },
                        onOpenBrowser = { url -> navController.navigate(Routes.browser(url)) },
                        onToggleBookmarkFavorite = { viewModel.toggleBookmarkFavorite(it) },
                        onDeleteBookmark = { viewModel.deleteBookmark(it) },
                        onBack = { navController.popBackStack() },
                        onToggleJournalFavorite = { viewModel.toggleJournalFavorite(it) },
                        onDeleteJournal = { id -> viewModel.deleteJournal(id) },
                        onToggleWritingFavorite = { viewModel.toggleWritingFavorite(it) },
                        onDeleteWriting = { w -> viewModel.deleteWriting(w) },
                        onQuickSaveJournal = { id, title, body, dateMillis, mood, tags, isFav ->
                            viewModel.saveJournal(id, title, body, dateMillis, mood, tags, isFav)
                        },
                        onQuickSaveWriting = { id, type, title, subtitle, body, category, isFav ->
                            viewModel.saveWriting(id, type, title, subtitle, body, category, null, isFav)
                        },
                        onToggleMediaFavorite = { viewModel.toggleMediaFavorite(it) },
                        onUpdateMediaMetadata = { m, title, desc, tags, colId, isFav, orientation ->
                            viewModel.updateMediaMetadata(m, title, desc, tags, colId, isFav, orientation)
                        },
                        onDeleteMedia = { m -> viewModel.deleteMedia(m) },
                        onUploadMusic = { audioUri, coverUri, title, artist, tags, colId, isFav, onDone ->
                            viewModel.uploadMusicTrack(
                                audioUri = audioUri,
                                coverUri = coverUri,
                                title = title,
                                artistOrNotes = artist,
                                tags = tags,
                                collectionId = colId,
                                isFavorite = isFav,
                                onDone = onDone
                            )
                        },
                        onUpdateMusicCover = { item, coverUri, onDone ->
                            viewModel.updateMusicCover(item, coverUri, onDone)
                        },
                        onReplaceMusicAudio = { item, audioUri, onDone ->
                            viewModel.replaceMusicAudio(item, audioUri, onDone)
                        },
                        externalMusicController = musicController,
                        onRequestPlayMusic = requestPlayWithNotificationHint,
                        onOpenBook = { key -> navController.navigate(Routes.bookDetail(key)) },
                        onImportPdfBook = { uri, title -> viewModel.importPdfBook(uri, title) },
                        onSavePlaceMemory = { id, title, city, meaning, mood, dateMillis, mediaDrafts, isFav, onDone ->
                            viewModel.savePlaceMemory(
                                id = id,
                                title = title,
                                cityOrRegion = city,
                                meaningNotes = meaning,
                                moodOrTag = mood,
                                visitDateMillis = dateMillis,
                                mediaDrafts = mediaDrafts,
                                isFavorite = isFav,
                                onDone = onDone
                            )
                        }
                    )
                    }
                }

                composable(
                    route = Routes.SPATIAL_GALLERY,
                    arguments = listOf(navArgument("section") {
                        type = NavType.StringType
                        defaultValue = LibrarySections.JOURNAL
                    })
                ) { entry ->
                    val initialSection = entry.arguments?.getString("section") ?: LibrarySections.JOURNAL
                    SpatialWritingGalleryScreen(
                        initialSection = initialSection,
                        state = state,
                        onOpenJournalEditor = { id -> navController.navigate(Routes.journalEditor(id)) },
                        onOpenJournalDetail = { id -> navController.navigate(Routes.journalDetail(id)) },
                        onToggleJournalFavorite = { viewModel.toggleJournalFavorite(it) },
                        onDeleteJournal = { id -> viewModel.deleteJournal(id) },
                        onOpenWritingEditor = { type, id -> navController.navigate(Routes.writingEditor(type, id)) },
                        onOpenArticleReader = { id -> navController.navigate(Routes.articleReader(id)) },
                        onToggleWritingFavorite = { viewModel.toggleWritingFavorite(it) },
                        onDeleteWriting = { w -> viewModel.deleteWriting(w) },
                        onBack = { navController.popBackStack() },
                        onQuickSaveJournal = { id, title, body, dateMillis, mood, tags, isFav ->
                            viewModel.saveJournal(id, title, body, dateMillis, mood, tags, isFav)
                        },
                        onQuickSaveWriting = { id, type, title, subtitle, body, category, isFav ->
                            viewModel.saveWriting(id, type, title, subtitle, body, category, null, isFav)
                        }
                    )
                }

                composable(Routes.PRODUCTIVITY) {
                    ProductivityScreen(
                        state = state,
                        onSaveTodo = { id, title, notes, cat, prio, due, done ->
                            viewModel.saveTodoTask(id, title, notes, cat, prio, due, done)
                        },
                        onToggleTodo = { viewModel.toggleTodoCompleted(it) },
                        onDeleteTodo = { viewModel.deleteTodoTask(it) },
                        onSaveEvent = { id, title, desc, date, time, cat ->
                            viewModel.saveCalendarEvent(id, title, desc, date, time, cat)
                        },
                        onDeleteEvent = { viewModel.deleteCalendarEvent(it) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.BROWSER,
                    arguments = listOf(navArgument("url") {
                        type = NavType.StringType
                        defaultValue = ""
                    })
                ) { entry ->
                    val initialUrl = entry.arguments?.getString("url").orEmpty()
                    KnowledgeBrowserScreen(
                        initialUrl = initialUrl,
                        bookmarks = state.webBookmarks,
                        webClipNotes = state.webClipNotes,
                        webClipFolders = state.webClipFolders,
                        isPageSharedWithLunari = sharedPageContext.hasUserConsent && sharedPageContext.sourceType == "browser",
                        isLiveCallActive = liveCallState.isCallActive,
                        onToggleShareWithLunari = { enabled, title, url, excerpt ->
                            viewModel.setSharedPageContextConsent(
                                enabled = enabled,
                                sourceType = "browser",
                                title = title,
                                url = url,
                                excerpt = excerpt
                            )
                        },
                        onAskLunariAboutPage = { title, url, excerpt ->
                            viewModel.setSharedPageContextConsent(
                                enabled = true,
                                sourceType = "browser",
                                title = title,
                                url = url,
                                excerpt = excerpt
                            )
                            viewModel.askLunariAboutSharedPage()
                        },
                        onSaveBookmark = { title, url, cat, notes ->
                            viewModel.saveBookmark(0L, title, url, cat, notes)
                        },
                        onToggleBookmarkFavorite = { viewModel.toggleBookmarkFavorite(it) },
                        onDeleteBookmark = { viewModel.deleteBookmark(it) },
                        onSavePageAsNote = { title, body, category ->
                            viewModel.saveWriting(
                                id = 0L,
                                type = WritingTypes.NOTE,
                                title = title,
                                subtitle = "",
                                body = body,
                                category = category
                            )
                        },
                        onSaveNewWebClip = { title, selectedText, sourceTitle, sourceUrl, folderId, coverUri ->
                            viewModel.saveNewWebClipNote(
                                title = title,
                                selectedText = selectedText,
                                sourceTitle = sourceTitle,
                                sourceUrl = sourceUrl,
                                folderId = folderId,
                                coverImageUri = coverUri
                            )
                        },
                        onAppendToWebClip = { noteId, selectedText, sourceTitle, sourceUrl ->
                            viewModel.appendToWebClipNote(
                                noteId = noteId,
                                selectedText = selectedText,
                                sourceTitle = sourceTitle,
                                sourceUrl = sourceUrl
                            )
                        },
                        onCreateWebClipFolder = { name -> viewModel.saveWebExploreFolder(name = name) },
                        onOpenWebClipsArchive = { navController.navigate(Routes.WEB_CLIP_ARCHIVE) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.WEB_CLIP_ARCHIVE) {
                    WebClipArchiveScreen(
                        webClipNotes = state.webClipNotes,
                        webClipFolders = state.webClipFolders,
                        onOpenClipDetail = { id -> navController.navigate(Routes.webClipDetail(id)) },
                        onOpenBrowser = { url -> navController.navigate(Routes.browser(url)) },
                        onCreateFolder = { name -> viewModel.saveWebExploreFolder(name = name) },
                        onDeleteFolder = { id -> viewModel.deleteWebExploreFolder(id) },
                        onToggleFavorite = { viewModel.toggleWritingFavorite(it) },
                        onDeleteClip = { viewModel.deleteWriting(it) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.WEB_CLIP_DETAIL,
                    arguments = listOf(navArgument("clipId") { type = NavType.LongType })
                ) { entry ->
                    val clipId = entry.arguments?.getLong("clipId") ?: 0L
                    val clip = state.webClipNotes.firstOrNull { it.id == clipId }
                    WebClipDetailScreen(
                        clip = clip,
                        webClipFolders = state.webClipFolders,
                        onUpdateWebClip = { note, title, body, folderId, coverUri, removeCover, highlightsJson ->
                            viewModel.updateWebClipNote(
                                note = note,
                                title = title,
                                body = body,
                                folderId = folderId,
                                coverImageUri = coverUri,
                                removeCover = removeCover,
                                highlightsJson = highlightsJson
                            )
                        },
                        onCreateFolder = { name -> viewModel.saveWebExploreFolder(name = name) },
                        onToggleFavorite = { viewModel.toggleWritingFavorite(it) },
                        onDeleteClip = { w ->
                            viewModel.deleteWriting(w) {
                                navController.popBackStack()
                            }
                        },
                        onOpenBrowser = { url -> navController.navigate(Routes.browser(url)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.EXPLORE_DETAIL,
                    arguments = listOf(navArgument("topicId") { type = NavType.StringType })
                ) { entry ->
                    val topicId = android.net.Uri.decode(entry.arguments?.getString("topicId") ?: "")
                    if (topicId.startsWith("iman:")) {
                        val imanTopicId = topicId.removePrefix("iman:").ifBlank { null }
                        com.example.ui.screens.iman.BelajarIslamGalleryRouteEntry(
                            initialTopicId = imanTopicId,
                            onBack = { navController.popBackStack() },
                            onAskLunariAboutTopic = { title, ref ->
                                viewModel.updateAiInputDraft(
                                    "Bantu saya memahami materi \"$title\" (rujukan: $ref) dengan bahasa sederhana dan sertakan sumber jika mengutip. Jika ada perbedaan pendapat ulama, jelaskan dengan tenang."
                                )
                                viewModel.openAiAssistant()
                            },
                            onOpenQuranExplore = {
                                navController.popBackStack()
                                navigateTab(Routes.EXPLORE)
                            }
                        )
                    } else {
                        val topic = ExploreCatalog.allTopics.firstOrNull { it.id == topicId }
                        ExploreDetailScreen(
                            topic = topic,
                            onBack = { navController.popBackStack() },
                            onOpenBrowser = { query -> navController.navigate(Routes.browser(query)) }
                        )
                    }
                }

                composable(
                    route = Routes.BOOK_DETAIL,
                    arguments = listOf(navArgument("bookKey") { type = NavType.StringType })
                ) { entry ->
                    val bookKey = android.net.Uri.decode(entry.arguments?.getString("bookKey") ?: "")
                    BookDetailScreen(
                        bookKey = bookKey,
                        curatedItems = state.curatedItems,
                        onStartReading = { key, chapterIdx ->
                            val model = resolveReadableBook(key, state.curatedItems)
                            if (model?.isPdf == true) {
                                navController.navigate(Routes.pdfReader(key))
                            } else {
                                navController.navigate(Routes.bookReader(key, chapterIdx))
                            }
                        },
                        onSaveCatalogBookToShelf = { book ->
                            viewModel.saveCuratedItem(
                                id = 0L,
                                kind = CuratedKinds.BOOK,
                                title = book.title,
                                creatorOrSubtitle = book.author,
                                notes = book.synopsis,
                                externalUrl = book.pdfPath,
                                statusOrTag = "${book.genre} • Sedang Dibaca",
                                unlockDateMillis = 0L,
                                imageUri = null,
                                isFavorite = true
                            )
                        },
                        onToggleUserBookFavorite = { viewModel.toggleCuratedFavorite(it) },
                        onUpdateUserBook = { id, title, creator, notes, tag, uri, fav ->
                            val existingEntity = state.curatedItems.firstOrNull { it.id == id }
                            viewModel.saveCuratedItem(
                                id = id,
                                kind = CuratedKinds.BOOK,
                                title = title,
                                creatorOrSubtitle = creator,
                                notes = notes,
                                externalUrl = existingEntity?.externalUrl.orEmpty(),
                                statusOrTag = tag,
                                unlockDateMillis = 0L,
                                imageUri = uri,
                                isFavorite = fav
                            )
                        },
                        onDeleteUserBook = { viewModel.deleteCuratedItem(it) },
                        onSaveQuoteAsNote = { title, body, category ->
                            viewModel.saveWriting(
                                id = 0L,
                                type = WritingTypes.NOTE,
                                title = title,
                                subtitle = "",
                                body = body,
                                category = category
                            )
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.BOOK_READER,
                    arguments = listOf(
                        navArgument("bookKey") { type = NavType.StringType },
                        navArgument("chapterIdx") { type = NavType.IntType }
                    )
                ) { entry ->
                    val bookKey = android.net.Uri.decode(entry.arguments?.getString("bookKey") ?: "")
                    val chapterIdx = entry.arguments?.getInt("chapterIdx") ?: 0
                    BookReaderScreen(
                        bookKey = bookKey,
                        initialChapterIndex = chapterIdx,
                        curatedItems = state.curatedItems,
                        onToggleUserBookFavorite = { viewModel.toggleCuratedFavorite(it) },
                        onSaveCatalogBookToShelf = { book ->
                            viewModel.saveCuratedItem(
                                id = 0L,
                                kind = CuratedKinds.BOOK,
                                title = book.title,
                                creatorOrSubtitle = book.author,
                                notes = book.synopsis,
                                externalUrl = book.pdfPath,
                                statusOrTag = "${book.genre} • Sedang Dibaca",
                                unlockDateMillis = 0L,
                                imageUri = null,
                                isFavorite = true
                            )
                        },
                        onSaveQuoteAsNote = { title, body, category ->
                            viewModel.saveWriting(
                                id = 0L,
                                type = WritingTypes.NOTE,
                                title = title,
                                subtitle = "",
                                body = body,
                                category = category
                            )
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.PDF_READER,
                    arguments = listOf(
                        navArgument("bookKey") { type = NavType.StringType },
                        navArgument("title") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val bookKey = android.net.Uri.decode(entry.arguments?.getString("bookKey") ?: "")
                    val titleArg = android.net.Uri.decode(entry.arguments?.getString("title") ?: "")
                    PdfReaderScreen(
                        bookKey = bookKey,
                        curatedItems = state.curatedItems,
                        titleOverride = titleArg,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PROFILE_EDIT) {
                    ProfileEditScreen(
                        profile = state.profile,
                        isBusy = state.isBusy,
                        onSave = { name, handle, bio, quote, interests, focus, avatarUri, coverUri ->
                            viewModel.updateProfile(name, handle, bio, quote, interests, focus, avatarUri, coverUri) {
                                navController.popBackStack()
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PERSONALIZATION_SETTINGS) {
                    PersonalizationSettingsScreen(
                        appearance = appearance,
                        onSelectThemeMode = { viewModel.updateThemeMode(it) },
                        onSelectAccentStyle = { viewModel.updateAccentStyle(it) },
                        onSelectAtmosphereStyle = { viewModel.updateAtmosphereStyle(it) },
                        onSelectTypographyScale = { viewModel.updateTypographyScale(it) },
                        onTogglePageFlipAnimation = { viewModel.updatePageFlipAnimation(it) },
                        onResetDefault = { viewModel.resetAppearanceSettings() },
                        onOpenVoiceSettings = { viewModel.openVoiceSettings() },
                        onOpenProfileEdit = { navController.navigate(Routes.PROFILE_EDIT) },
                        onOpenBackup = { navController.navigate(Routes.BACKUP_RESTORE) },
                        onOpenThemeStudio = { navController.navigate(Routes.THEME_STUDIO) },
                        onOpenLunariStudio = { navController.navigate(Routes.LUNARI_STUDIO) },
                        onOpenWidgetsHub = { navController.navigate(Routes.WIDGETS_SETTINGS) },
                        onBack = { navController.popBackStack() },
                        activeThemeId = themeStudioState.activeThemeId,
                        onSelectAppTheme = { viewModel.applyTheme(it) }
                    )
                }

                composable(Routes.WIDGETS_SETTINGS) {
                    WidgetsHubScreen(
                        state = state,
                        onShowMessage = { msg -> viewModel.emitFeedback(UiFeedback.Success(msg)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.THEME_STUDIO) {
                    ThemeStudioScreen(
                        themeStudioState = themeStudioState,
                        onApplyTheme = { viewModel.applyTheme(it) },
                        onSetDefaultTheme = { viewModel.setDefaultTheme(it) },
                        onSetReduceMotion = { viewModel.setReduceMotion(it) },
                        onSaveCustomTheme = { theme, activate -> viewModel.saveCustomTheme(theme, activate) },
                        onRenameCustomTheme = { id, name -> viewModel.renameCustomTheme(id, name) },
                        onDuplicateTheme = { viewModel.duplicateTheme(it) },
                        onDeleteCustomTheme = { viewModel.deleteCustomTheme(it) },
                        onResetThemes = { viewModel.resetThemeStudio() },
                        onCopyCustomImage = { uri -> viewModel.copyThemeBackgroundImage(uri) },
                        onCopyCustomImageResult = { uri -> viewModel.copyThemeBackgroundImageResult(uri) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.LUNARI_STUDIO) {
                    LunariStudioScreen(
                        savedCustomization = lunariCustomization,
                        onApplyCustomization = { viewModel.updateLunariCustomization(it) },
                        onResetCustomization = { viewModel.resetLunariCustomization() },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.LUNARI_CHESS) {
                    com.example.chess.LunariChessArenaScreen(
                        playerName = state.profile.displayName.ifBlank { "Kamu" },
                        playerAvatarPath = state.profile.avatarPath,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.BACKUP_RESTORE) {
                    BackupRestoreScreen(
                        state = state,
                        onExportBackup = { uri, cb -> viewModel.exportBackup(uri, cb) },
                        onRestoreBackup = { uri, cb -> viewModel.restoreBackup(uri, cb) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.LUNARI_LIVE_CALL) {
                    LunariLiveCallScreen(
                        state = liveCallState,
                        autoStartOnLaunch = true,
                        onStartOrRetryCall = { viewModel.startOrRetryLiveCall() },
                        onEndCallAndNavigateBack = {
                            viewModel.endLiveCall()
                            navController.popBackStack()
                        },
                        onToggleMute = { viewModel.toggleLiveCallMute() },
                        onToggleSpeaker = { viewModel.toggleLiveCallSpeaker() },
                        onToggleTranscript = { viewModel.toggleLiveCallTranscript() },
                        onSwitchToTextChat = {
                            viewModel.endLiveCall()
                            navController.popBackStack()
                            viewModel.openAiAssistant()
                        },
                        onDockToBubble = {
                            viewModel.dockLiveCallToBubble()
                            navController.popBackStack()
                        },
                        onLifecycleBackgroundChanged = { inBg -> viewModel.onLiveCallBackgroundChanged(inBg) },
                        onMicPermissionDenied = { viewModel.onLiveCallMicPermissionDenied() }
                    )
                }
            }
        }
    }

        if (currentRoute != Routes.LUNARI_LIVE_CALL && !isDedicatedWritingScreen && (aiState.isOpen || !liveCallState.shouldShowFloatingBubble)) {
            AiCompanionFloatingOverlay(
                state = aiState,
                bottomInsetOffset = aiBottomOffset,
                onOpenAssistant = { viewModel.openAiAssistant() },
                onFloatingMascotTap = { viewModel.onFloatingMascotTapped() },
                onCloseAssistant = { viewModel.closeAiAssistant() },
                onMinimizeAssistant = { viewModel.minimizeAiAssistant() },
                onToggleFloatingMinimized = { viewModel.toggleFloatingMascotMinimized(it) },
                onTogglePopupExpanded = { viewModel.toggleAiPopupExpanded() },
                onInputDraftChange = { viewModel.updateAiInputDraft(it) },
                onSendMessage = { viewModel.sendAiMessage(it) },
                onAttachImage = { viewModel.attachAiImage(it) },
                onClearPendingImage = { viewModel.clearPendingAiImage() },
                onCancelGeneration = { viewModel.cancelAiGeneration() },
                onRetryLastPrompt = { viewModel.retryLastAiPrompt() },
                onClearConversation = { viewModel.clearAiConversation() },
                onMicClick = { viewModel.handleAiMicClick() },
                onMicPermissionDenied = { viewModel.onAiMicPermissionDenied() },
                onToggleAutoSpeak = { viewModel.toggleAiAutoSpeak() },
                onTtsPlayPause = { viewModel.toggleAiTtsPlayPause(it) },
                onTtsStop = { viewModel.stopAiTts() },
                onToggleLanguage = { viewModel.toggleAiLanguage() },
                onToggleRestMode = { viewModel.toggleAiRestMode() },
                onMascotHeroTap = { viewModel.onHeroMascotTapped() },
                onConfirmPendingAction = { viewModel.confirmPendingAiAction() },
                onCancelPendingAction = { viewModel.cancelPendingAiAction() },
                onDismissMicError = { viewModel.dismissAiMicError() },
                onStartLiveCall = {
                    viewModel.minimizeAiAssistant()
                    viewModel.startFloatingLiveCall()
                },
                onOpenVoiceSettings = { viewModel.openVoiceSettings() },
                onMessageCopied = {
                    viewModel.notifyAiMessageCopied()
                },
                onHideBubble = {
                    viewModel.setFloatingBubbleHidden(true)
                },
                onShowBubble = {
                    viewModel.setFloatingBubbleHidden(false)
                },
                sharedPageContext = sharedPageContext,
                onToggleLunariView = {
                    viewModel.toggleLunariViewEnabled()
                },
                onClearSharedPageContext = {
                    viewModel.setSharedPageContextConsent(
                        enabled = false,
                        sourceType = "",
                        title = "",
                        url = "",
                        excerpt = ""
                    )
                }
            )
        }

        if (currentRoute != Routes.LUNARI_LIVE_CALL && !isDedicatedWritingScreen) {
            LunariFloatingLiveBubbleOverlay(
                state = liveCallState,
                bottomInsetOffset = aiBottomOffset,
                sharedPageContext = sharedPageContext,
                onToggleMiniPanel = { viewModel.toggleLiveCallMiniPanel() },
                onCollapseMiniPanel = { viewModel.collapseLiveCallMiniPanel() },
                onToggleMute = { viewModel.toggleLiveCallMute() },
                onTogglePause = { viewModel.toggleLiveCallPause() },
                onToggleSpeaker = { viewModel.toggleLiveCallSpeaker() },
                onRetryCall = { viewModel.startFloatingLiveCall() },
                onEndCall = { viewModel.endLiveCall() },
                onOpenFullScreen = {
                    viewModel.openLiveCallFullScreen()
                    navController.navigate(Routes.LUNARI_LIVE_CALL) {
                        launchSingleTop = true
                    }
                },
                onExplainSharedPage = { viewModel.askLunariAboutSharedPage() },
                onLifecycleBackgroundChanged = { inBg -> viewModel.onLiveCallBackgroundChanged(inBg) }
            )
        }

        if (aiState.isVoiceSettingsOpen) {
            LunariVoiceSettingsSheet(
                settings = aiState.voiceSettings,
                isPreviewingVoice = aiState.isPreviewingVoice,
                activeEngineLabel = aiState.activeTtsEngineLabel,
                onSelectPreset = { viewModel.selectVoicePreset(it) },
                onSpeedChange = { viewModel.updateVoiceSpeed(it) },
                onVolumeChange = { viewModel.updateVoiceVolume(it) },
                onPreviewIndonesian = { viewModel.previewVoice(AiSpeechLanguage.INDONESIAN) },
                onPreviewEnglish = { viewModel.previewVoice(AiSpeechLanguage.ENGLISH) },
                onStopPreview = { viewModel.stopAiTts() },
                onResetDefault = { viewModel.resetVoiceSettings() },
                onDismiss = { viewModel.closeVoiceSettings() }
            )
        }
        }
    }
}
