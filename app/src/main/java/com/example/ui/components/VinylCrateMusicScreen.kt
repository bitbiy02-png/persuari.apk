package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.CollectionEntity
import com.example.data.local.MediaItemEntity
import com.example.music.MusicRepeatMode
import com.example.music.PersuariMusicController
import com.example.music.formatDurationMs
import com.example.music.lyrics.FullscreenLyricsOverlay
import com.example.music.lyrics.LrcParser
import com.example.music.lyrics.PersuariLyricsRepository
import com.example.music.lyrics.TrackLyricsUiState
import androidx.compose.ui.graphics.lerp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalUniverseActiveTheme
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.LocalUniverseThemeStudio
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.ThemeAtmosphereBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class CrateSortTab(val label: String) {
    RECENT("Terbaru"),
    ALPHABETICAL("A–Z")
}

@Composable
private fun rememberVinylSleeveColor(item: MediaItemEntity): Color {
    val uColors = LocalUniverseColors.current
    val fallbackList = remember(uColors.primary, uColors.secondary, uColors.tertiary, uColors.isDark) {
        listOf(
            uColors.primary,
            uColors.secondary,
            uColors.tertiary,
            if (uColors.isDark) Color(0xFF0E3C9E) else Color(0xFF4A7BD0),
            if (uColors.isDark) Color(0xFFB37444) else Color(0xFFC88755),
            if (uColors.isDark) Color(0xFF6E2B32) else Color(0xFFB85A65),
            if (uColors.isDark) Color(0xFF1D5668) else Color(0xFF3B7B8D),
            if (uColors.isDark) Color(0xFF2E5A44) else Color(0xFF4E8465)
        )
    }
    val fallback = remember(item.id, fallbackList) {
        fallbackList[abs(item.id.hashCode()) % fallbackList.size]
    }
    val coverPath = item.thumbnailPath
    val colorState = produceState(initialValue = fallback, key1 = coverPath, key2 = fallback) {
        if (coverPath.isBlank()) {
            value = fallback
            return@produceState
        }
        val cached = VinylColorCache.get(coverPath)
        if (cached != null) {
            value = cached
            return@produceState
        }
        val extracted = withContext(Dispatchers.IO) {
            extractRichSleeveColor(coverPath)
        }
        if (extracted != null) {
            VinylColorCache.put(coverPath, extracted)
            value = extracted
        } else {
            value = fallback
        }
    }
    return colorState.value
}

private object VinylColorCache {
    private val map = LinkedHashMap<String, Color>(48, 0.75f, true)

    @Synchronized
    fun get(key: String): Color? = map[key]

    @Synchronized
    fun put(key: String, color: Color) {
        if (map.size > 64) {
            val eldest = map.entries.iterator().next().key
            map.remove(eldest)
        }
        map[key] = color
    }
}

private fun extractRichSleeveColor(path: String): Color? = runCatching {
    val file = File(path)
    if (!file.exists() || file.length() <= 0L) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
    var sample = 1
    while (maxSide / sample > 48) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
    try {
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        val stepX = (bmp.width / 8).coerceAtLeast(1)
        val stepY = (bmp.height / 8).coerceAtLeast(1)
        var x = 0
        while (x < bmp.width) {
            var y = 0
            while (y < bmp.height) {
                val px = bmp.getPixel(x, y)
                rSum += android.graphics.Color.red(px)
                gSum += android.graphics.Color.green(px)
                bSum += android.graphics.Color.blue(px)
                count++
                y += stepY
            }
            x += stepX
        }
        if (count == 0L) return null
        val avg = android.graphics.Color.rgb(
            (rSum / count).toInt(),
            (gSum / count).toInt(),
            (bSum / count).toInt()
        )
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(avg, hsv)
        // Shape into a cohesive rich matte vinyl-sleeve tone so text always pops clearly
        hsv[1] = hsv[1].coerceIn(0.32f, 0.78f)
        hsv[2] = hsv[2].coerceIn(0.28f, 0.56f)
        Color(android.graphics.Color.HSVToColor(hsv))
    } finally {
        bmp.recycle()
    }
}.getOrNull()

private fun formatTrackYear(epochMs: Long): String =
    runCatching { SimpleDateFormat("yyyy", Locale.US).format(Date(epochMs)) }.getOrDefault("2026")

private fun formatAudioExtension(path: String): String {
    val ext = path.substringAfterLast('.', "").uppercase(Locale.US)
    return if (ext in setOf("MP3", "M4A", "WAV", "FLAC", "OGG", "AAC", "OPUS")) ext else "AUDIO"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VinylCrateMusicScreen(
    tracks: List<MediaItemEntity>,
    collections: List<CollectionEntity>,
    controller: PersuariMusicController,
    filterFavoritesOnly: Boolean,
    onToggleFavoritesFilter: () -> Unit,
    onPlayOrToggleTrack: (MediaItemEntity, List<MediaItemEntity>) -> Unit,
    onAddTrackClick: () -> Unit,
    onUpdateCover: (MediaItemEntity) -> Unit,
    onReplaceAudio: (MediaItemEntity) -> Unit,
    onEditTrack: (MediaItemEntity) -> Unit,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onDeleteTrack: (MediaItemEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    lyricsRepositoryOverride: PersuariLyricsRepository? = null
) {
    val context = LocalContext.current
    val uColors = LocalUniverseColors.current
    val isDark = uColors.isDark
    val backdropBase = uColors.bg
    val backdropMid = lerp(uColors.bg, uColors.backgroundSecondary, 0.55f)
    val backdropDeep = uColors.backgroundSecondary
    val glassPillBg = if (isDark) uColors.cardSurface.copy(alpha = 0.88f) else uColors.cardSurfaceSolid.copy(alpha = 0.90f)
    val glassBorder = uColors.hairlineBorder
    val onPrimary = if (uColors.primary.luminance() > 0.5f) Color(0xFF16161C) else Color.White
    val backBadgeBg = if (isDark) Color(0xFFF3F1ED) else uColors.cardSurfaceSolid
    val backBadgeFg = if (backBadgeBg.luminance() > 0.5f) Color(0xFF23242C) else Color.White
    val selectedTabBg = if (isDark) lerp(uColors.cardSurfaceSolid, uColors.primary, 0.34f) else uColors.primary
    val selectedTabFg = if (selectedTabBg.luminance() > 0.5f) Color(0xFF16161C) else Color.White
    val lyricsRepository = remember(context, lyricsRepositoryOverride) {
        lyricsRepositoryOverride ?: PersuariLyricsRepository.getInstance(context)
    }
    val lyricsMap by lyricsRepository.lyricsMap.collectAsStateWithLifecycle()
    val lyricsSyncState by lyricsRepository.collectionSyncState.collectAsStateWithLifecycle()

    var search by remember { mutableStateOf("") }
    var activeSortTab by remember { mutableStateOf(CrateSortTab.RECENT) }
    var sortAscending by remember { mutableStateOf(true) }
    var showNowPlayingSheet by remember { mutableStateOf(false) }
    var showFullscreenLyrics by remember { mutableStateOf(false) }

    val collectionNames = remember(collections) {
        collections.associate { it.id to it.title }
    }

    val favCount = remember(tracks) { tracks.count { it.isFavorite } }

    LaunchedEffect(tracks, lyricsRepository) {
        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (tracks.isNotEmpty() && (!isRobolectric || lyricsRepositoryOverride != null)) {
            lyricsRepository.triggerCollectionSync(tracks)
        }
    }

    val activePlayingTrack = controller.currentTrack
    LaunchedEffect(
        activePlayingTrack?.id,
        activePlayingTrack?.title,
        activePlayingTrack?.description,
        activePlayingTrack?.filePath,
        lyricsRepository
    ) {
        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (activePlayingTrack != null && (!isRobolectric || lyricsRepositoryOverride != null)) {
            lyricsRepository.ensureLyricsForTrack(activePlayingTrack, controller.durationMs)
        }
    }

    val displayedTracks = remember(tracks, search, filterFavoritesOnly, activeSortTab, sortAscending, collectionNames) {
        val q = search.trim().lowercase()
        val filtered = tracks.filter { item ->
            (!filterFavoritesOnly || item.isFavorite) &&
                (q.isBlank() ||
                    item.title.lowercase().contains(q) ||
                    item.description.lowercase().contains(q) ||
                    item.tags.lowercase().contains(q) ||
                    (collectionNames[item.collectionId]?.lowercase()?.contains(q) == true))
        }
        val sorted = when (activeSortTab) {
            CrateSortTab.RECENT -> filtered.sortedByDescending { it.createdAt }
            CrateSortTab.ALPHABETICAL -> filtered.sortedBy { it.title.lowercase() }
        }
        if (sortAscending) sorted else sorted.reversed()
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Stabilize ambient background tint to the currently playing track only (prevents brightness flashes during scroll)
    val ambientTargetColor = controller.currentTrack?.let { rememberVinylSleeveColor(it) } ?: uColors.primary
    val animatedAmbient by animateColorAsState(
        targetValue = ambientTargetColor,
        animationSpec = tween(durationMillis = 480),
        label = "crate_ambient_tint"
    )

    // Full-screen Now Playing player & Fullscreen Lyrics overlay
    val hostTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hostBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val modalTrack = controller.playingTrackId?.let { id ->
        tracks.firstOrNull { it.id == id } ?: controller.currentTrack
    }
    if (showNowPlayingSheet && modalTrack != null) {
        val activeLyricsState = lyricsMap[modalTrack.id] ?: TrackLyricsUiState.Idle
        NowPlayingVinylSheet(
            track = modalTrack,
            queue = controller.playlist.ifEmpty { displayedTracks },
            controller = controller,
            accentColor = rememberVinylSleeveColor(modalTrack),
            collectionName = collectionNames[modalTrack.collectionId],
            lyricsState = activeLyricsState,
            hostTopPadding = hostTopPadding,
            hostBottomPadding = hostBottomPadding,
            onOpenLyrics = {
                if (activeLyricsState is TrackLyricsUiState.Idle) {
                    scope.launch {
                        lyricsRepository.ensureLyricsForTrack(
                            track = modalTrack,
                            durationHintMs = controller.durationMs,
                            priority = true,
                            allowAiFallback = true
                        )
                    }
                }
                showFullscreenLyrics = true
            },
            onRetryLyrics = {
                scope.launch {
                    lyricsRepository.ensureLyricsForTrack(
                        track = modalTrack,
                        durationHintMs = controller.durationMs,
                        forceRefresh = true,
                        priority = true,
                        allowAiFallback = true
                    )
                }
            },
            onSelectQueueTrack = { picked ->
                onPlayOrToggleTrack(picked, controller.playlist.ifEmpty { displayedTracks })
            },
            onToggleFavorite = { onToggleFavorite(modalTrack) },
            onEdit = {
                showNowPlayingSheet = false
                onEditTrack(modalTrack)
            },
            onDismiss = { showNowPlayingSheet = false }
        )
    }

    if (showFullscreenLyrics && modalTrack != null) {
        val activeLyricsState = lyricsMap[modalTrack.id] ?: TrackLyricsUiState.Idle
        FullscreenLyricsOverlay(
            track = modalTrack,
            lyricsState = activeLyricsState,
            controller = controller,
            accentColor = rememberVinylSleeveColor(modalTrack),
            hostTopPadding = hostTopPadding,
            hostBottomPadding = hostBottomPadding,
            onRetryFetch = {
                scope.launch {
                    lyricsRepository.ensureLyricsForTrack(
                        track = modalTrack,
                        durationHintMs = controller.durationMs,
                        forceRefresh = true,
                        priority = true,
                        allowAiFallback = true
                    )
                }
            },
            onDismiss = { showFullscreenLyrics = false }
        )
    }

    val activeTheme = LocalUniverseActiveTheme.current
    Box(
        modifier = modifier.fillMaxSize()
    ) {
        ThemeAtmosphereBackdrop(
            theme = activeTheme,
            modifier = Modifier.fillMaxSize()
        ) {
            if (isDark) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    backdropBase.copy(alpha = 0.42f),
                                    backdropMid.copy(alpha = 0.48f),
                                    backdropDeep.copy(alpha = 0.56f)
                                )
                            )
                        )
                )
            }
        }
        // Subtle ambient aura & understated vinyl-room decoration behind album deck
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            animatedAmbient.copy(alpha = if (isDark) 0.22f else 0.08f),
                            Color.Transparent
                        ),
                        radius = 1250f
                    )
                )
        )
        VinylAtmosphereDecorLayer(
            accentTint = animatedAmbient,
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Pinned top header strictly above the scroll viewport so cards never overlap filter pills
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                backdropBase.copy(alpha = if (isDark) 0.72f else 0.24f),
                                backdropBase.copy(alpha = if (isDark) 0.44f else 0.10f),
                                Color.Transparent
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp)
                    .testTag("music_archive_header"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Circular back button following theme contrast (48dp touch target)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = backBadgeBg,
                            border = if (isDark) null else BorderStroke(0.8.dp, glassBorder),
                            shadowElevation = if (isDark) 6.dp else 2.dp,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Kembali",
                                    tint = backBadgeFg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Arsip Musik",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 23.sp,
                                letterSpacing = (-0.2).sp
                            ),
                            color = uColors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = uColors.inkSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (tracks.isEmpty()) "Koleksi vinyl & audio pribadi" else "${tracks.size} lagu • $favCount favorit",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                color = uColors.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (tracks.isNotEmpty()) {
                                Surface(
                                    onClick = {
                                        lyricsRepository.triggerCollectionSync(
                                            tracks = tracks,
                                            forceRefreshNotFound = true
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (lyricsSyncState.isSyncing) selectedTabBg else glassPillBg,
                                    border = BorderStroke(0.6.dp, glassBorder),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("music_sync_all_lyrics_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lyrics,
                                            contentDescription = "Sinkronkan seluruh lirik koleksi",
                                            tint = if (lyricsSyncState.isSyncing) selectedTabFg else uColors.inkPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = if (lyricsSyncState.isSyncing) {
                                                "Lirik ${lyricsSyncState.completed}/${lyricsSyncState.total}"
                                            } else {
                                                "Sinkron Lirik"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = if (lyricsSyncState.isSyncing) selectedTabFg else uColors.inkPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Subtle Lunari manta-ray companion peeking top-right matching reference
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .graphicsLayer { alpha = 0.9f },
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.mascot_listening),
                            contentDescription = null,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                }

                // Segmented glass pill bar (Terbaru | A–Z | Favorit) with icons + animated Up/Down sort circle
                val sortRotation by animateFloatAsState(
                    targetValue = if (sortAscending) 0f else 180f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                    label = "sort_direction_rotation"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = glassPillBg,
                        border = BorderStroke(0.8.dp, glassBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CrateSortTab.entries.forEach { tab ->
                                val selected = !filterFavoritesOnly && activeSortTab == tab
                                val tabIcon = if (tab == CrateSortTab.RECENT) {
                                    Icons.Rounded.AutoAwesome
                                } else {
                                    Icons.AutoMirrored.Rounded.Sort
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (selected) selectedTabBg else Color.Transparent
                                        )
                                        .clickable {
                                            if (filterFavoritesOnly) onToggleFavoritesFilter()
                                            activeSortTab = tab
                                        }
                                        .testTag("music_sort_tab_${tab.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = tabIcon,
                                            contentDescription = null,
                                            tint = if (selected) selectedTabFg else uColors.inkSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (selected) selectedTabFg else uColors.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Favorites toggle inside unified pill bar
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (filterFavoritesOnly) selectedTabBg else Color.Transparent
                                    )
                                    .clickable(onClick = onToggleFavoritesFilter)
                                    .testTag("music_favorites_filter_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (filterFavoritesOnly) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (filterFavoritesOnly) selectedTabFg else uColors.inkSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Favorit",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (filterFavoritesOnly) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (filterFavoritesOnly) selectedTabFg else uColors.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Animated Up / Down sort direction circle button
                    Surface(
                        shape = CircleShape,
                        color = if (sortAscending) glassPillBg else selectedTabBg,
                        border = BorderStroke(
                            0.8.dp,
                            if (sortAscending) glassBorder else uColors.primary.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { sortAscending = !sortAscending }
                            .testTag("music_sort_direction_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.VerticalAlignBottom,
                                contentDescription = if (sortAscending) "Urutan turun" else "Urutan naik",
                                tint = if (sortAscending) uColors.inkPrimary else selectedTabFg,
                                modifier = Modifier
                                    .size(19.dp)
                                    .rotate(sortRotation)
                            )
                        }
                    }
                }
            }

            // Clipped deck area strictly below the header bar
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { clip = true }
            ) {
                if (displayedTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp, vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = uColors.cardSurface,
                            border = BorderStroke(1.dp, glassBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(uColors.primary.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = null,
                                        tint = uColors.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Text(
                                    text = if (tracks.isEmpty()) "Rak musikmu masih kosong" else "Tidak ada lagu yang cocok",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = uColors.inkPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (tracks.isEmpty()) {
                                        "Simpan berkas audio offline beserta sampul album untuk membentuk tumpukan vinyl pribadimu."
                                    } else {
                                        "Coba ubah kata kunci pencarian atau matikan filter favorit."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = uColors.inkSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = onAddTrackClick,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = uColors.primary,
                                        contentColor = onPrimary
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tambah Lagu", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                } else {
                    val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val cardHeightDp = 222.dp
                        val deckTopPad = 18.dp
                        val midFocalTopDp = 104.dp.coerceAtMost((maxHeight - cardHeightDp).coerceAtLeast(deckTopPad))
                        val minBottomClearance = if (controller.playingTrackId != null) 224.dp else 156.dp
                        val deckBottomPad = (maxHeight - cardHeightDp - midFocalTopDp)
                            .coerceAtLeast(minBottomClearance)

                        val topPadPx = with(density) { deckTopPad.toPx() }
                        val cardHalfPx = with(density) { (cardHeightDp * 0.5f).toPx() }
                        val midFocalCenterPx = with(density) { (midFocalTopDp + cardHeightDp * 0.5f).toPx() }
                        val blendRangePx = with(density) { (midFocalTopDp - deckTopPad).toPx().coerceAtLeast(1f) }
                        val centerScrollOffsetPx = with(density) { (midFocalTopDp - deckTopPad).toPx() }.toInt().coerceAtLeast(0)

                        val currentFocalCenterPx by remember(midFocalCenterPx, topPadPx, cardHalfPx, blendRangePx) {
                            derivedStateOf {
                                val topBlend = if (listState.firstVisibleItemIndex == 0) {
                                    (1f - (listState.firstVisibleItemScrollOffset / blendRangePx)).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                lerp(midFocalCenterPx, topPadPx + cardHalfPx, topBlend)
                            }
                        }

                        val focusedIndex by remember(displayedTracks.size) {
                            derivedStateOf {
                                val info = listState.layoutInfo
                                val items = info.visibleItemsInfo
                                if (items.isEmpty()) return@derivedStateOf 0
                                val focalCenter = info.viewportStartOffset + currentFocalCenterPx
                                items.minByOrNull { abs((it.offset + it.size * 0.5f) - focalCenter) }?.index ?: 0
                            }
                        }

                        LazyColumn(
                            state = listState,
                            flingBehavior = snapFlingBehavior,
                            contentPadding = PaddingValues(
                                start = 18.dp,
                                end = 18.dp,
                                top = deckTopPad,
                                bottom = deckBottomPad
                            ),
                            verticalArrangement = Arrangement.spacedBy((-88).dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("music_archive_list")
                        ) {
                            itemsIndexed(
                                items = displayedTracks,
                                key = { _, item -> item.id }
                            ) { index, item ->
                                val isCurrent = controller.playingTrackId == item.id
                                val isThisPlaying = isCurrent && controller.isPlaying
                                val isFocused = index == focusedIndex
                                val sleeveColor = rememberVinylSleeveColor(item)

                                val zOrder by remember(index) {
                                    derivedStateOf {
                                        val info = listState.layoutInfo
                                        val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == index }
                                        if (itemInfo == null) 0f else {
                                            val focalCenter = info.viewportStartOffset + currentFocalCenterPx
                                            val dist = abs((itemInfo.offset + itemInfo.size * 0.5f) - focalCenter)
                                            // Focused card sits strictly on top; cards above and below step back cleanly (timpa-menimpa)
                                            10000f - dist + (index * 0.015f)
                                        }
                                    }
                                }

                                VinylSleeveCard(
                                    item = item,
                                    sleeveColor = sleeveColor,
                                    collectionName = collectionNames[item.collectionId],
                                    isCurrent = isCurrent,
                                    isPlaying = isThisPlaying,
                                    isFocused = isFocused,
                                    onCardClick = {
                                        val atTopEdge = index == 0 && !listState.canScrollBackward
                                        val atBottomEdge = index == displayedTracks.lastIndex && !listState.canScrollForward
                                        val nonScrollableList = !listState.canScrollBackward && !listState.canScrollForward
                                        if (isFocused || isCurrent || atTopEdge || atBottomEdge || nonScrollableList) {
                                            if (isCurrent) {
                                                showNowPlayingSheet = true
                                            } else {
                                                onPlayOrToggleTrack(item, displayedTracks)
                                                showNowPlayingSheet = true
                                            }
                                        } else {
                                            scope.launch {
                                                listState.animateScrollToItem(index, scrollOffset = -centerScrollOffsetPx)
                                            }
                                        }
                                    },
                                    onPlayToggle = {
                                        onPlayOrToggleTrack(item, displayedTracks)
                                    },
                                    onToggleFavorite = { onToggleFavorite(item) },
                                    onMoreClick = {
                                        if (!isCurrent) {
                                            onPlayOrToggleTrack(item, displayedTracks)
                                        }
                                        showNowPlayingSheet = true
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = tween(260),
                                            placementSpec = spring(
                                                dampingRatio = 0.80f,
                                                stiffness = Spring.StiffnessMediumLow
                                            ),
                                            fadeOutSpec = tween(220)
                                        )
                                        .zIndex(zOrder)
                                        .graphicsLayer {
                                            val info = listState.layoutInfo
                                            val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == index }
                                            if (itemInfo != null) {
                                                val focalCenter = info.viewportStartOffset + currentFocalCenterPx
                                                val itemCenter = itemInfo.offset + itemInfo.size * 0.5f
                                                val span = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(1) * 0.44f
                                                val rawDist = ((itemCenter - focalCenter) / span).coerceIn(-2.0f, 2.0f)
                                                val absDist = abs(rawDist)
                                                val t = (absDist / 1.5f).coerceIn(0f, 1f)
                                                val smoothT = t * t * (3f - 2f * t)
                                                val scale = lerp(1.015f, 0.87f, smoothT)
                                                scaleX = scale
                                                scaleY = scale
                                                translationY = if (rawDist < 0f) {
                                                    absDist * 14f * density.density
                                                } else {
                                                    -absDist * 9f * density.density
                                                }
                                                alpha = lerp(1.0f, 0.72f, ((absDist - 0.55f) / 1.25f).coerceIn(0f, 1f))
                                            }
                                            // Avoid per-frame shadowElevation/rotationX GPU layer reallocation flashes during scroll/tap
                                        }
                                        .testTag("music_card_${item.id}")
                                )
                            }
                        }
                    }
                }

                // Subtle 14dp soft fade right below the pinned header bar
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    backdropBase.copy(alpha = 0.58f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Bottom floating vignette + error banner + Now Playing pill + search + '+' button
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    backdropDeep.copy(alpha = 0.80f),
                                    backdropDeep.copy(alpha = 0.96f)
                                )
                            )
                        )
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedVisibility(visible = controller.errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = uColors.error.copy(alpha = if (isDark) 0.25f else 0.14f),
                            border = BorderStroke(0.8.dp, uColors.error.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = uColors.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = controller.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = uColors.inkPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = { controller.clearError() },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Tutup pesan error",
                                        tint = uColors.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = controller.playingTrackId != null,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 }
                    ) {
                        FloatingNowPlayingMiniBar(
                            controller = controller,
                            accentColor = ambientTargetColor,
                            onOpenSheet = { showNowPlayingSheet = true }
                        )
                    }

                    // Bottom floating pill search bar + circular '+' button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = glassPillBg,
                            border = BorderStroke(0.8.dp, glassBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Cari musik",
                                    tint = uColors.inkSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (search.isEmpty()) {
                                        Text(
                                            text = "Cari lagu, artis, atau kenangan",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = uColors.inkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = search,
                                        onValueChange = { search = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = uColors.inkPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Normal
                                        ),
                                        cursorBrush = SolidColor(uColors.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("music_search_input")
                                    )
                                }
                                if (search.isNotEmpty()) {
                                    IconButton(
                                        onClick = { search = "" },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus pencarian",
                                            tint = uColors.inkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Circular '+' add button with delicate sparkle accent
                        Box(modifier = Modifier.size(54.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = glassPillBg,
                                border = BorderStroke(0.9.dp, glassBorder),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onAddTrackClick)
                                    .testTag("section_add_fab")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Tambah lagu",
                                        tint = uColors.inkPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Canvas(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp)
                                    .size(14.dp)
                            ) {
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                val r = size.minDimension * 0.48f
                                val star = Path().apply {
                                    moveTo(cx, cy - r)
                                    quadraticTo(cx, cy, cx + r, cy)
                                    quadraticTo(cx, cy, cx, cy + r)
                                    quadraticTo(cx, cy, cx - r, cy)
                                    quadraticTo(cx, cy, cx, cy - r)
                                    close()
                                }
                                drawPath(star, color = uColors.primary.copy(alpha = 0.85f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VinylSleeveCard(
    item: MediaItemEntity,
    sleeveColor: Color,
    collectionName: String?,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFocused: Boolean,
    onCardClick: () -> Unit,
    onPlayToggle: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val isLight = sleeveColor.luminance() > 0.5f
    val titleColor = if (isLight) Color(0xFF1A1512) else Color(0xFFFDF8F2)
    val subColor = if (isLight) Color(0xCC1A1512) else Color(0xCCF5EDE3)
    val chipBg = if (isLight) Color(0x24000000) else Color(0x2EFFFFFF)
    val badgeBg = uColors.cardSurfaceSolid.copy(alpha = 0.94f)
    val badgeFg = uColors.inkPrimary
    val year = remember(item.createdAt) { formatTrackYear(item.createdAt) }
    val formatLabel = remember(item.filePath) { formatAudioExtension(item.filePath) }
    val primaryTag = remember(item.tags) {
        item.tags.split(',').map { it.trim() }.firstOrNull { it.isNotBlank() }
    }

    val focusTintAlpha by animateFloatAsState(
        targetValue = if (isFocused || isCurrent) 0f else if (uColors.isDark) 0.20f else 0.08f,
        animationSpec = tween(durationMillis = 240),
        label = "sleeve_depth_dim"
    )

    val cardHighlightBorder = when {
        isPlaying -> BorderStroke(1.6.dp, uColors.primary.copy(alpha = 0.92f))
        isFocused -> BorderStroke(1.0.dp, uColors.inkPrimary.copy(alpha = if (uColors.isDark) 0.28f else 0.18f))
        else -> BorderStroke(0.6.dp, Color.Black.copy(alpha = if (uColors.isDark) 0.22f else 0.10f))
    }

    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = sleeveColor,
        border = cardHighlightBorder,
        shadowElevation = if (isFocused || isCurrent) 8.dp else 2.dp,
        modifier = modifier
            .height(222.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onCardClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.09f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.22f)
                        )
                    )
                )
        ) {
            // Subtle flowing organic wave contour matching reference sleeve texture
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeColor = if (isLight) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.075f)
                val wave1 = Path().apply {
                    moveTo(0f, size.height * 0.72f)
                    cubicTo(
                        size.width * 0.28f, size.height * 0.56f,
                        size.width * 0.54f, size.height * 0.94f,
                        size.width, size.height * 0.70f
                    )
                }
                val wave2 = Path().apply {
                    moveTo(0f, size.height * 0.84f)
                    cubicTo(
                        size.width * 0.34f, size.height * 0.68f,
                        size.width * 0.64f, size.height * 1.02f,
                        size.width, size.height * 0.80f
                    )
                }
                drawPath(wave1, color = strokeColor, style = Stroke(width = 1.dp.toPx()))
                drawPath(wave2, color = strokeColor.copy(alpha = strokeColor.alpha * 0.7f), style = Stroke(width = 0.8.dp.toPx()))
            }

            // Gentle shading on tucked cards so overlapping front sleeve stands out clearly
            if (focusTintAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = focusTintAlpha))
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left editorial vinyl sleeve typography
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = item.title.ifBlank { "Trek Tanpa Judul" },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 21.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = titleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.description.ifBlank { "Arsip Musik Pribadi" },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Normal,
                                fontSize = 14.5.sp
                            ),
                            color = subColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = year,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                letterSpacing = 0.4.sp
                            ),
                            color = subColor.copy(alpha = 0.82f)
                        )
                        if (!collectionName.isNullOrBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = collectionName,
                                style = MaterialTheme.typography.labelSmall,
                                color = subColor.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Bottom condition / format pills matching reference
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SleeveMetaPill(label = formatLabel, bg = chipBg, fg = titleColor)
                        if (item.isFavorite) {
                            SleeveMetaPill(label = "FAV", bg = Color(0x55FF7B6B), fg = Color.White)
                        }
                        if (isCurrent) {
                            SleeveMetaPill(
                                label = if (isPlaying) "DIPUTAR" else "JEDA",
                                bg = badgeBg,
                                fg = badgeFg
                            )
                        } else if (!primaryTag.isNullOrBlank()) {
                            SleeveMetaPill(
                                label = primaryTag.uppercase(Locale.US),
                                bg = chipBg,
                                fg = titleColor
                            )
                        }
                    }
                }

                // Right square album artwork + circular quick play/pause button
                Box(
                    modifier = Modifier
                        .size(124.dp)
                        .align(Alignment.Bottom)
                        .padding(bottom = 2.dp)
                ) {
                    MusicAlbumCoverVisual(
                        coverPath = item.thumbnailPath,
                        title = item.title,
                        isPlaying = isPlaying,
                        cornerRadius = 16,
                        modifier = Modifier
                            .fillMaxSize()
                            .shadow(12.dp, RoundedCornerShape(16.dp))
                    )

                    // Direct play / pause button anchored bottom-right on EVERY card so top & bottom cards play directly
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 6.dp, y = 6.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onPlayToggle)
                            .testTag("music_play_button_${item.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = when {
                                isPlaying -> uColors.primary
                                isFocused -> Color(0xEB171311)
                                else -> Color(0xBF1A1614)
                            },
                            border = BorderStroke(
                                1.dp,
                                Color.White.copy(alpha = if (isFocused || isCurrent) 0.52f else 0.34f)
                            ),
                            shadowElevation = if (isFocused || isCurrent) 6.dp else 3.dp,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Jeda" else "Putar",
                                    tint = if (isPlaying) {
                                        if (uColors.primary.luminance() > 0.5f) Color(0xFF1A1410) else Color.White
                                    } else Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Crisp heart outline/filled icon pinned top-right of every sleeve matching reference
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 2.dp)
                    .size(48.dp)
            ) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Favorit",
                    tint = if (item.isFavorite) Color(0xFFFF8F7A) else titleColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun SleeveMetaPill(
    label: String,
    bg: Color,
    fg: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            ),
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun FloatingNowPlayingMiniBar(
    controller: PersuariMusicController,
    accentColor: Color,
    onOpenSheet: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val progress = if (controller.durationMs > 0L) {
        (controller.currentPositionMs.toFloat() / controller.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (uColors.isDark) uColors.cardSurface.copy(alpha = 0.94f) else uColors.cardSurfaceSolid.copy(alpha = 0.96f),
        border = BorderStroke(0.9.dp, uColors.hairlineBorder),
        shadowElevation = if (uColors.isDark) 10.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenSheet)
            .testTag("music_mini_player_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle progress line along top edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(uColors.hairlineBorder.copy(alpha = 0.25f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(accentColor.copy(alpha = 0.95f))
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassAlbumCoverVisual(
                    coverPath = controller.playingCoverPath,
                    title = controller.playingTitle,
                    isPlaying = controller.isPlaying,
                    sizeDp = 44.dp,
                    cornerRadiusDp = 12.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = controller.playingTitle.ifBlank { "Trek Audio" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = uColors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = controller.playingArtist.ifBlank { "Arsip Musik Pribadi" },
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { controller.togglePlayPause() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_player_toggle_button")
                ) {
                    Icon(
                        imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (controller.isPlaying) "Jeda" else "Putar",
                        tint = uColors.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                IconButton(
                    onClick = { controller.skipNext() },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Berikutnya",
                        tint = uColors.inkSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingVinylSheet(
    track: MediaItemEntity,
    queue: List<MediaItemEntity>,
    controller: PersuariMusicController,
    accentColor: Color,
    collectionName: String?,
    lyricsState: TrackLyricsUiState,
    hostTopPadding: Dp = 0.dp,
    hostBottomPadding: Dp = 0.dp,
    onOpenLyrics: () -> Unit,
    onRetryLyrics: () -> Unit = {},
    onSelectQueueTrack: (MediaItemEntity) -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val uColors = LocalUniverseColors.current
    val activeTheme = LocalUniverseActiveTheme.current
    val isDark = uColors.isDark
    val primaryInk = uColors.inkPrimary
    val mutedInk = uColors.inkSecondary
    val actionCircleBg = if (isDark) Color.White.copy(alpha = 0.12f) else uColors.cardSurfaceSolid.copy(alpha = 0.82f)
    val dockBorder = if (isDark) Color.White.copy(alpha = 0.16f) else uColors.hairlineBorder
    val barActiveColor = if (isDark) Color.White else uColors.primary
    val barInactiveColor = if (isDark) Color.White.copy(alpha = 0.24f) else uColors.hairlineBorder.copy(alpha = 0.55f)

    // 0 = Poster (default), 1 = Lyrics (in-place over poster), 2 = Queue (in-place over poster)
    var activeStage by rememberSaveable { mutableIntStateOf(0) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var sleepMinutesSelected by rememberSaveable { mutableIntStateOf(0) }
    var sleepRemainingSec by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(sleepRemainingSec) {
        if (sleepRemainingSec > 0) {
            delay(1000L)
            val next = sleepRemainingSec - 1
            sleepRemainingSec = next
            if (next == 0) {
                sleepMinutesSelected = 0
                if (controller.isPlaying) controller.togglePlayPause()
            }
        }
    }

    // System media volume wired directly to AudioManager
    val audioManager = remember(context) {
        runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }
    val maxVolume = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    var volumeFraction by remember(audioManager, maxVolume) {
        val current = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVolume / 2)
        mutableFloatStateOf((current.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f))
    }

    var draggingProgress by remember { mutableStateOf<Float?>(null) }
    val liveProgress = if (controller.durationMs > 0L) {
        (controller.currentPositionMs.toFloat() / controller.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    if (showSleepDialog) {
        val options = remember { listOf(0, 5, 15, 30, 45, 60) }
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            containerColor = uColors.cardSurfaceSolid,
            titleContentColor = uColors.inkPrimary,
            title = {
                Text(
                    text = "Timer Tidur",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (sleepRemainingSec > 0) {
                            "Aktif • Berhenti dalam ${sleepRemainingSec / 60}m ${sleepRemainingSec % 60}d"
                        } else {
                            "Musik akan berhenti otomatis saat waktu habis."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    options.forEach { mins ->
                        val selected = sleepMinutesSelected == mins
                        Surface(
                            onClick = {
                                sleepMinutesSelected = mins
                                sleepRemainingSec = mins * 60
                                showSleepDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) uColors.primary.copy(alpha = 0.16f) else uColors.cardSurface,
                            border = BorderStroke(0.8.dp, if (selected) uColors.primary else uColors.hairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (mins == 0) "Nonaktif" else "$mins menit",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (selected) uColors.primary else uColors.inkPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepDialog = false }) {
                    Text("Tutup", color = uColors.primary)
                }
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true
        )
    ) {
        ConfigureEdgeToEdgeDialogWindow(isDarkBackground = isDark)
        BackHandler(onBack = onDismiss)

        val (effectiveTop, effectiveBottom) = rememberUnconsumedSystemBarsPadding(
            hostTopPadding = hostTopPadding,
            hostBottomPadding = hostBottomPadding
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("now_playing_fullscreen")
        ) {
            ThemeAtmosphereBackdrop(
                theme = activeTheme,
                modifier = Modifier.fillMaxSize()
            ) {
                if (isDark) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        lerp(Color(0xFF14181B), accentColor, 0.16f).copy(alpha = 0.72f),
                                        Color(0xFF101315).copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                }
            }

            CompositionLocalProvider(LocalContentColor provides primaryInk) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = effectiveTop, bottom = effectiveBottom + 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                // Full-screen top bar with Back button in top-left corner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("now_playing_back_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(actionCircleBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali ke Arsip Musik",
                                tint = primaryInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Now Playing",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = mutedInk
                        )
                        if (!collectionName.isNullOrBlank()) {
                            Text(
                                text = collectionName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = primaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Main Stage: Full-screen balanced Poster -> Lyrics -> Queue
                AnimatedContent(
                    targetState = activeStage,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(220)) + scaleIn(initialScale = 0.97f))
                            .togetherWith(fadeOut(animationSpec = tween(170)) + scaleOut(targetScale = 0.97f))
                    },
                    label = "now_playing_stage_mode",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { stage ->
                when (stage) {
                    1 -> {
                        // In-place Lyrics over the Poster area with large legible font
                        InPlaceLyricsPlayerStage(
                            track = track,
                            lyricsState = lyricsState,
                            controller = controller,
                            onSwitchToPoster = { activeStage = 0 },
                            onOpenFullscreenLyrics = onOpenLyrics,
                            onRetryLyrics = onRetryLyrics,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp)
                        )
                    }
                    2 -> {
                        // In-place Up Next Queue over the Poster area
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Berikutnya (${queue.size})",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = primaryInk
                                )
                                TextButton(onClick = { activeStage = 0 }) {
                                    Text("Poster", color = uColors.primary)
                                }
                            }
                            if (queue.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Belum ada antrean lagu", color = mutedInk)
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    contentPadding = PaddingValues(vertical = 4.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    itemsIndexed(queue, key = { idx, item -> "${idx}_${item.id}" }) { _, qItem ->
                                        val isActive = qItem.id == track.id
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isActive) {
                                                if (isDark) Color.White.copy(alpha = 0.14f) else uColors.primary.copy(alpha = 0.12f)
                                            } else Color.Transparent,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onSelectQueueTrack(qItem) }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                LiquidGlassAlbumCoverVisual(
                                                    coverPath = qItem.thumbnailPath,
                                                    title = qItem.title,
                                                    isPlaying = isActive && controller.isPlaying,
                                                    sizeDp = 42.dp,
                                                    cornerRadiusDp = 10.dp
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = qItem.title,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                                        ),
                                                        color = if (isActive) primaryInk else primaryInk.copy(alpha = 0.85f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = qItem.description.ifBlank { "Arsip Musik Pribadi" },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = mutedInk,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (isActive) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.GraphicEq,
                                                        contentDescription = "Sedang diputar",
                                                        tint = barActiveColor,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        // Default Full-Width Clean Poster Mode (tapping poster also toggles lyrics)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { activeStage = 1 }
                                .testTag("now_playing_poster_stage"),
                            contentAlignment = Alignment.Center
                        ) {
                            MusicAlbumCoverVisual(
                                coverPath = track.thumbnailPath,
                                title = track.title,
                                isPlaying = controller.isPlaying,
                                cornerRadius = 0,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0.0f to Color.Black,
                                                0.82f to Color.Black,
                                                1.0f to Color.Transparent
                                            ),
                                            blendMode = BlendMode.DstIn
                                        )
                                    }
                            )
                        }
                    }
                }
            }

            // Bottom Controls Section (exact minimalist layout from reference screenshot)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Title + Artist row with 2 circular translucent icon buttons (Favorite + More)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title.ifBlank { "Trek Tanpa Judul" },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = primaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.description.ifBlank { "Arsip Musik Pribadi" },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                            color = mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Circular Favorite button
                    Surface(
                        onClick = onToggleFavorite,
                        shape = CircleShape,
                        color = actionCircleBg,
                        border = BorderStroke(0.8.dp, dockBorder),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorit",
                                tint = if (track.isFavorite) Color(0xFFFF6F61) else primaryInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Circular More options button (Edit track + Fullscreen Lyrics)
                    Box {
                        Surface(
                            onClick = { showMoreMenu = true },
                            shape = CircleShape,
                            color = actionCircleBg,
                            border = BorderStroke(0.8.dp, dockBorder),
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("music_now_playing_edit_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Opsi lagu",
                                    tint = primaryInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sunting lagu") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMoreMenu = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Lirik layar penuh") },
                                leadingIcon = { Icon(Icons.Rounded.OpenInFull, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenLyrics()
                                }
                            )
                        }
                    }
                }

                // Slim Playback Progress Bar + Elapsed / Negative Remaining Time
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PlayerSlimPillBar(
                        progress = draggingProgress ?: liveProgress,
                        activeColor = barActiveColor,
                        inactiveColor = barInactiveColor,
                        onSeek = { draggingProgress = it },
                        onSeekFinished = { frac ->
                            draggingProgress = null
                            if (controller.durationMs > 0L) {
                                controller.seekTo((frac * controller.durationMs).toLong())
                            }
                        }
                    )
                    val shownPos = if (draggingProgress != null && controller.durationMs > 0L) {
                        (draggingProgress!! * controller.durationMs).toLong()
                    } else controller.currentPositionMs
                    val remainingMs = (controller.durationMs - shownPos).coerceAtLeast(0L)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(shownPos),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = mutedInk
                        )
                        Text(
                            text = if (controller.durationMs > 0L) "-${formatDurationMs(remainingMs)}" else "0:00",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = mutedInk
                        )
                    }
                }

                // Primary Transport Row: Shuffle | Prev | Large Play/Pause | Next | Repeat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { controller.toggleShuffle() }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Acak",
                            tint = if (controller.shuffleEnabled) primaryInk else mutedInk,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = { controller.skipPrevious() }, modifier = Modifier.size(52.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Sebelumnya",
                            tint = primaryInk,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(
                        onClick = { controller.togglePlayPause() },
                        modifier = Modifier
                            .size(62.dp)
                            .testTag("now_playing_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (controller.isPlaying) "Jeda" else "Putar",
                            tint = primaryInk,
                            modifier = Modifier.size(46.dp)
                        )
                    }
                    IconButton(onClick = { controller.skipNext() }, modifier = Modifier.size(52.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Berikutnya",
                            tint = primaryInk,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(onClick = { controller.cycleRepeatMode() }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = when (controller.repeatMode) {
                                MusicRepeatMode.ONE -> Icons.Rounded.RepeatOne
                                else -> Icons.Rounded.Repeat
                            },
                            contentDescription = "Ulangi",
                            tint = when (controller.repeatMode) {
                                MusicRepeatMode.OFF -> mutedInk
                                else -> primaryInk
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Slim Volume Bar wired to STREAM_MUSIC
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeDown,
                        contentDescription = "Volume turun",
                        tint = mutedInk,
                        modifier = Modifier.size(18.dp)
                    )
                    PlayerSlimPillBar(
                        progress = volumeFraction,
                        activeColor = barActiveColor,
                        inactiveColor = barInactiveColor,
                        modifier = Modifier.weight(1f),
                        onSeek = { frac ->
                            volumeFraction = frac
                            val v = (frac * maxVolume).toInt().coerceIn(0, maxVolume)
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
                        },
                        onSeekFinished = { frac ->
                            volumeFraction = frac
                            val v = (frac * maxVolume).toInt().coerceIn(0, maxVolume)
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
                        }
                    )
                    Icon(
                        imageVector = Icons.Rounded.VolumeUp,
                        contentDescription = "Volume naik",
                        tint = mutedInk,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Bottom Capsule Dock: Raised Liquid Glass 3-button dock (Lyrics | Queue | Sleep Timer)
                val activeGlassPillFill = if (isDark) {
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.12f))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(uColors.primary.copy(alpha = 0.20f), uColors.primary.copy(alpha = 0.10f))
                    )
                }
                val activeGlassPillBorder = BorderStroke(
                    width = 0.9.dp,
                    color = if (isDark) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.88f)
                )

                LiquidGlassDockSurface(
                    height = 56.dp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Lyrics Toggle
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (activeStage == 1) {
                                        Modifier
                                            .background(activeGlassPillFill)
                                            .border(activeGlassPillBorder, RoundedCornerShape(50))
                                    } else Modifier
                                )
                                .clickable { activeStage = if (activeStage == 1) 0 else 1 }
                                .padding(horizontal = 24.dp, vertical = 10.dp)
                                .testTag("now_playing_lyrics_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = if (activeStage == 1) "Kembali ke poster" else "Tampilkan lirik",
                                tint = if (activeStage == 1) primaryInk else mutedInk,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // 2. Queue Toggle
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (activeStage == 2) {
                                        Modifier
                                            .background(activeGlassPillFill)
                                            .border(activeGlassPillBorder, RoundedCornerShape(50))
                                    } else Modifier
                                )
                                .clickable { activeStage = if (activeStage == 2) 0 else 2 }
                                .padding(horizontal = 24.dp, vertical = 10.dp)
                                .testTag("now_playing_queue_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = if (activeStage == 2) "Kembali ke poster" else "Urutan lagu berikutnya",
                                tint = if (activeStage == 2) primaryInk else mutedInk,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // 3. Sleep Timer (moon icon)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (sleepRemainingSec > 0) {
                                        Modifier
                                            .background(activeGlassPillFill)
                                            .border(activeGlassPillBorder, RoundedCornerShape(50))
                                    } else Modifier
                                )
                                .clickable { showSleepDialog = true }
                                .padding(horizontal = 24.dp, vertical = 10.dp)
                                .testTag("now_playing_sleep_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = "Timer tidur",
                                    tint = if (sleepRemainingSec > 0) uColors.primary else mutedInk,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (sleepRemainingSec > 0) {
                                    Text(
                                        text = "${(sleepRemainingSec + 59) / 60}m",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = uColors.primary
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

@Composable
private fun PlayerSlimPillBar(
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier,
    onSeek: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var currentFrac by remember(progress) { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / widthPx).coerceIn(0f, 1f)
                    currentFrac = f
                    onSeekFinished(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val f = (offset.x / widthPx).coerceIn(0f, 1f)
                        currentFrac = f
                        onSeek(f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val f = (change.position.x / widthPx).coerceIn(0f, 1f)
                        currentFrac = f
                        onSeek(f)
                    },
                    onDragEnd = { onSeekFinished(currentFrac) },
                    onDragCancel = { onSeekFinished(currentFrac) }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(50))
                .background(inactiveColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(currentFrac.coerceIn(0f, 1f))
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(activeColor)
            )
        }
    }
}


@Composable
private fun InPlaceLyricsPlayerStage(
    track: MediaItemEntity,
    lyricsState: TrackLyricsUiState,
    controller: PersuariMusicController,
    onSwitchToPoster: () -> Unit,
    onOpenFullscreenLyrics: () -> Unit,
    onRetryLyrics: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val isDark = uColors.isDark
    val scope = rememberCoroutineScope()
    val glassStageBg = if (isDark) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.26f)
    val glassStageBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.65f)
    val listState = rememberLazyListState()
    var autoScrollEnabled by remember(track.id) { mutableStateOf(true) }

    val activeIdx by remember(controller.currentPositionMs, lyricsState) {
        derivedStateOf {
            if (lyricsState is TrackLyricsUiState.Available && lyricsState.parsed.isSynced) {
                LrcParser.findActiveLineIndex(lyricsState.parsed.syncedLines, controller.currentPositionMs)
            } else -1
        }
    }

    LaunchedEffect(track.id, listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                autoScrollEnabled = false
            }
        }
    }

    LaunchedEffect(track.id, activeIdx, autoScrollEnabled) {
        if (autoScrollEnabled && activeIdx >= 0) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(glassStageBg)
            .border(BorderStroke(1.dp, glassStageBorder), RoundedCornerShape(24.dp))
            .testTag("now_playing_inplace_lyrics_stage")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.08f to Color.Black,
                            0.82f to Color.Black,
                            0.94f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
        when (lyricsState) {
            is TrackLyricsUiState.Idle,
            is TrackLyricsUiState.Loading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = uColors.inkPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "Mencari & menganalisis lirik...",
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkSecondary
                    )
                }
            }
            is TrackLyricsUiState.Available -> {
                if (lyricsState.parsed.isSynced) {
                    val lines = lyricsState.parsed.syncedLines
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("now_playing_stage_synced_lyrics_list"),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 72.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        itemsIndexed(lines, key = { index, item -> "${index}_${item.timeMs}" }) { idx, line ->
                            val isActive = idx == activeIdx
                            val isPast = activeIdx >= 0 && idx < activeIdx
                            val targetAlpha = when {
                                isActive -> 1f
                                isPast -> 0.28f
                                else -> 0.42f
                            }
                            val textColor by animateColorAsState(
                                targetValue = uColors.inkPrimary.copy(alpha = targetAlpha),
                                label = "inplace_lyric_color"
                            )
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = FontFamily.SansSerif,
                                    fontSize = if (isActive) 25.sp else 23.sp,
                                    lineHeight = if (isActive) 33.sp else 30.sp,
                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                    letterSpacing = (-0.4).sp
                                ),
                                color = textColor,
                                textAlign = TextAlign.Start,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        autoScrollEnabled = true
                                        controller.seekTo(line.timeMs)
                                    }
                            )
                        }
                    }
                } else {
                    val scroll = rememberScrollState()
                    val plainText = lyricsState.entry.plainLyrics.ifBlank {
                        lyricsState.parsed.plainLines.joinToString("\n")
                    }.ifBlank { "Lirik teks tanpa stempel waktu" }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 72.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = plainText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 21.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = uColors.inkPrimary.copy(alpha = 0.88f),
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }
            is TrackLyricsUiState.Unavailable -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = uColors.inkMuted,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = lyricsState.message.ifBlank { "Lirik belum tersedia" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = uColors.inkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        onClick = onRetryLyrics,
                        shape = RoundedCornerShape(50),
                        color = if (isDark) Color.White.copy(alpha = 0.14f) else uColors.cardSurfaceSolid.copy(alpha = 0.90f),
                        border = BorderStroke(0.8.dp, uColors.hairlineBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("inplace_lyrics_retry_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = uColors.inkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Cari Ulang / Buat Lirik AI",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = uColors.inkPrimary
                            )
                        }
                    }
                }
            }
            else -> Unit
        }
        }

        // Bottom liquid-glass track strip
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            (if (isDark) Color(0xFF14181D) else Color.White).copy(alpha = if (isDark) 0.55f else 0.44f)
                        )
                    )
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassAlbumCoverVisual(
                    coverPath = track.thumbnailPath,
                    title = track.title,
                    isPlaying = controller.isPlaying,
                    sizeDp = 42.dp,
                    cornerRadiusDp = 10.dp,
                    onClick = onSwitchToPoster,
                    modifier = Modifier.testTag("lyrics_stage_liquid_glass_cover")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title.ifBlank { "Trek Tanpa Judul" },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = uColors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.description.ifBlank { "Arsip Musik Pribadi" },
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onOpenFullscreenLyrics,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("lyrics_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Buka lirik layar penuh",
                        tint = uColors.inkPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Floating Re-sync pill when user scrolls away from active line
        AnimatedVisibility(
            visible = !autoScrollEnabled && lyricsState is TrackLyricsUiState.Available && lyricsState.parsed.isSynced,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 62.dp)
        ) {
            Surface(
                onClick = {
                    autoScrollEnabled = true
                    scope.launch { listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0)) }
                },
                shape = RoundedCornerShape(50),
                color = if (isDark) Color(0xFF2B3137).copy(alpha = 0.94f) else uColors.cardSurfaceSolid.copy(alpha = 0.96f),
                border = BorderStroke(0.8.dp, uColors.hairlineBorder),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = uColors.inkPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Re-sync",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = uColors.inkPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun VinylAtmosphereDecorLayer(
    accentTint: Color,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val baseLineColor = if (uColors.isDark) Color.White.copy(alpha = 0.06f) else uColors.inkPrimary.copy(alpha = 0.06f)
    val warmLineColor = accentTint.copy(alpha = if (uColors.isDark) 0.09f else 0.12f)
    val sparkleBase = if (uColors.isDark) Color.White else uColors.primary
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineColor = baseLineColor
        val warmLineTint = warmLineColor
        val hairline = 1.dp.toPx()

        // Delicate organic wavy curves matching reference listening-room aesthetic
        val topWave = Path().apply {
            moveTo(-w * 0.05f, h * 0.14f)
            cubicTo(
                w * 0.30f, h * 0.10f,
                w * 0.65f, h * 0.22f,
                w * 1.05f, h * 0.13f
            )
        }
        drawPath(topWave, color = lineColor, style = Stroke(width = hairline, cap = StrokeCap.Round))

        val midWave = Path().apply {
            moveTo(-w * 0.05f, h * 0.34f)
            cubicTo(
                w * 0.28f, h * 0.29f,
                w * 0.66f, h * 0.39f,
                w * 1.05f, h * 0.33f
            )
        }
        drawPath(midWave, color = warmLineTint, style = Stroke(width = hairline, cap = StrokeCap.Round))

        val lowerWave = Path().apply {
            moveTo(-w * 0.05f, h * 0.78f)
            cubicTo(
                w * 0.35f, h * 0.74f,
                w * 0.68f, h * 0.85f,
                w * 1.05f, h * 0.77f
            )
        }
        drawPath(lowerWave, color = lineColor, style = Stroke(width = hairline, cap = StrokeCap.Round))

        // Subtle curved vinyl rim arc top-right & bottom-left
        drawCircle(
            color = warmLineTint.copy(alpha = 0.05f),
            radius = w * 0.34f,
            center = Offset(w * 0.94f, h * 0.15f),
            style = Stroke(width = hairline)
        )
        drawCircle(
            color = lineColor.copy(alpha = 0.045f),
            radius = w * 0.28f,
            center = Offset(w * 0.06f, h * 0.84f),
            style = Stroke(width = hairline)
        )

        // Two subtle exclamation sparkles next to top-right mascot matching reference
        val exclStart1 = Offset(w * 0.845f, h * 0.088f)
        val exclEnd1 = Offset(w * 0.853f, h * 0.104f)
        drawLine(
            color = sparkleBase.copy(alpha = 0.26f),
            start = exclStart1,
            end = exclEnd1,
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round
        )
        val exclStart2 = Offset(w * 0.867f, h * 0.091f)
        val exclEnd2 = Offset(w * 0.875f, h * 0.106f)
        drawLine(
            color = sparkleBase.copy(alpha = 0.22f),
            start = exclStart2,
            end = exclEnd2,
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Subtle 4-point sparkles at quiet canvas corners
        fun drawFourPointSparkle(center: Offset, radius: Float, alpha: Float) {
            val path = Path().apply {
                moveTo(center.x, center.y - radius)
                quadraticTo(center.x, center.y, center.x + radius, center.y)
                quadraticTo(center.x, center.y, center.x, center.y + radius)
                quadraticTo(center.x, center.y, center.x - radius, center.y)
                quadraticTo(center.x, center.y, center.x, center.y - radius)
                close()
            }
            drawPath(path, color = sparkleBase.copy(alpha = alpha))
        }
        drawFourPointSparkle(Offset(w * 0.065f, h * 0.245f), 7.dp.toPx(), 0.22f)
        drawFourPointSparkle(Offset(w * 0.945f, h * 0.24f), 8.5.dp.toPx(), 0.24f)
        drawFourPointSparkle(Offset(w * 0.94f, h * 0.88f), 6.5.dp.toPx(), 0.22f)
    }
}
