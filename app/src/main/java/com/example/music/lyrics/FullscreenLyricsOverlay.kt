package com.example.music.lyrics

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.MediaItemEntity
import com.example.music.MusicRepeatMode
import com.example.music.PersuariMusicController
import com.example.music.formatDurationMs
import com.example.ui.components.ConfigureEdgeToEdgeDialogWindow
import com.example.ui.components.LiquidGlassAlbumCoverVisual
import com.example.ui.components.rememberUnconsumedSystemBarsPadding
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalUniverseActiveTheme
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.ThemeAtmosphereBackdrop
import kotlinx.coroutines.launch

@Composable
fun FullscreenLyricsOverlay(
    track: MediaItemEntity,
    lyricsState: TrackLyricsUiState,
    controller: PersuariMusicController,
    accentColor: Color,
    onRetryFetch: () -> Unit,
    onDismiss: () -> Unit,
    hostTopPadding: Dp = 0.dp,
    hostBottomPadding: Dp = 0.dp
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
            dismissOnBackPress = true
        )
    ) {
        val uColors = LocalUniverseColors.current
        ConfigureEdgeToEdgeDialogWindow(isDarkBackground = uColors.isDark)
        BackHandler(onBack = onDismiss)
        FullscreenLyricsContent(
            track = track,
            lyricsState = lyricsState,
            controller = controller,
            accentColor = accentColor,
            onRetryFetch = onRetryFetch,
            onDismiss = onDismiss,
            hostTopPadding = hostTopPadding,
            hostBottomPadding = hostBottomPadding
        )
    }
}

@Composable
internal fun FullscreenLyricsContent(
    track: MediaItemEntity,
    lyricsState: TrackLyricsUiState,
    controller: PersuariMusicController,
    accentColor: Color,
    onRetryFetch: () -> Unit,
    onDismiss: () -> Unit,
    hostTopPadding: Dp = 0.dp,
    hostBottomPadding: Dp = 0.dp
) {
    val context = LocalContext.current
    val uColors = LocalUniverseColors.current
    val activeTheme = LocalUniverseActiveTheme.current
    val scope = rememberCoroutineScope()

    val primaryInk = uColors.inkPrimary
    val mutedInk = uColors.inkSecondary
    val dockBg = if (uColors.isDark) Color(0xFF282B2E).copy(alpha = 0.88f) else uColors.cardSurfaceSolid.copy(alpha = 0.88f)
    val dockBorder = if (uColors.isDark) Color.White.copy(alpha = 0.14f) else uColors.hairlineBorder
    val trackActiveColor = if (uColors.isDark) Color.White else uColors.primary
    val trackInactiveColor = if (uColors.isDark) Color.White.copy(alpha = 0.24f) else uColors.hairlineBorder.copy(alpha = 0.55f)

    // Playback progress state
    var draggingProgress by remember { mutableStateOf<Float?>(null) }
    val liveProgress = if (controller.durationMs > 0L) {
        (controller.currentPositionMs.toFloat() / controller.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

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

    var showMoreMenu by remember { mutableStateOf(false) }

    // Lyrics scroll & re-sync state
    val listState = rememberLazyListState()
    var autoScrollEnabled by remember(track.id) { mutableStateOf(true) }
    val activeSyncedIndex by remember(lyricsState, controller.currentPositionMs) {
        derivedStateOf {
            if (lyricsState is TrackLyricsUiState.Available && lyricsState.parsed.isSynced) {
                LrcParser.findActiveLineIndex(lyricsState.parsed.syncedLines, controller.currentPositionMs)
            } else -1
        }
    }

    // Only pause auto-scroll on genuine user touch drag (ignores programmatic animateScrollToItem)
    LaunchedEffect(track.id, listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                autoScrollEnabled = false
            }
        }
    }

    LaunchedEffect(track.id, activeSyncedIndex, autoScrollEnabled) {
        if (autoScrollEnabled &&
            lyricsState is TrackLyricsUiState.Available &&
            lyricsState.parsed.isSynced &&
            activeSyncedIndex >= 0 &&
            activeSyncedIndex < lyricsState.parsed.syncedLines.size
        ) {
            listState.animateScrollToItem(
                index = (activeSyncedIndex - 1).coerceAtLeast(0)
            )
        }
    }

    val shareCurrentLyricOrTrack: () -> Unit = {
        val lyricSnippet = if (lyricsState is TrackLyricsUiState.Available &&
            lyricsState.parsed.isSynced &&
            activeSyncedIndex in lyricsState.parsed.syncedLines.indices
        ) {
            "“${lyricsState.parsed.syncedLines[activeSyncedIndex].text}”\n"
        } else ""
        val shareText = "$lyricSnippet${track.title} — ${track.description.ifBlank { "Persuari Musik" }}"
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            context.startActivity(Intent.createChooser(intent, "Bagikan lirik"))
        }
    }

    val (effectiveTopPadding, effectiveBottomPadding) = rememberUnconsumedSystemBarsPadding(
        hostTopPadding = hostTopPadding,
        hostBottomPadding = hostBottomPadding
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("fullscreen_lyrics_screen")
    ) {
        ThemeAtmosphereBackdrop(
            theme = activeTheme,
            modifier = Modifier.fillMaxSize()
        ) {
            if (uColors.isDark) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    lerp(Color(0xFF1B2025), accentColor, 0.16f).copy(alpha = 0.72f),
                                    Color(0xFF121518).copy(alpha = 0.86f)
                                )
                            )
                        )
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = effectiveTopPadding, bottom = effectiveBottomPadding + 22.dp)
        ) {
            // 1. Edge-to-edge scrolling large bold synced lyrics area with true transparent edge fade
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.07f to Color.Black,
                                0.90f to Color.Black,
                                1.0f to Color.Transparent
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
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                color = trackActiveColor,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Mencari & menganalisis lirik...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = mutedInk
                            )
                        }
                    }

                    is TrackLyricsUiState.Unavailable -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = dockBg,
                                border = BorderStroke(0.8.dp, dockBorder),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lyrics,
                                        contentDescription = null,
                                        tint = primaryInk,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = lyricsState.message,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = primaryInk,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("lyrics_unavailable_text")
                            )
                            Surface(
                                onClick = onRetryFetch,
                                shape = RoundedCornerShape(50),
                                color = dockBg,
                                border = BorderStroke(0.8.dp, dockBorder),
                                modifier = Modifier.testTag("lyrics_retry_button")
                            ) {
                                Text(
                                    text = "Cari Ulang",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = primaryInk,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    is TrackLyricsUiState.Available -> {
                        val parsed = lyricsState.parsed
                        if (parsed.isSynced) {
                            val lines = parsed.syncedLines
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = 24.dp,
                                    bottom = 76.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("fullscreen_synced_lyrics_list")
                            ) {
                                itemsIndexed(lines, key = { idx, line -> "${idx}_${line.timeMs}" }) { idx, line ->
                                    val isActive = idx == activeSyncedIndex
                                    val isPast = activeSyncedIndex >= 0 && idx < activeSyncedIndex
                                    val targetAlpha = when {
                                        isActive -> 1f
                                        isPast -> 0.28f
                                        else -> 0.42f
                                    }
                                    val animatedColor by animateColorAsState(
                                        targetValue = primaryInk.copy(alpha = targetAlpha),
                                        label = "ref_lyric_color"
                                    )
                                    val animatedScale by animateFloatAsState(
                                        targetValue = if (isActive) 1.0f else 0.96f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "ref_lyric_scale"
                                    )

                                    Text(
                                        text = line.text,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = FontFamily.SansSerif,
                                            fontSize = if (isActive) 31.sp else 28.sp,
                                            lineHeight = if (isActive) 39.sp else 36.sp,
                                            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
                                            letterSpacing = (-0.5).sp
                                        ),
                                        color = animatedColor,
                                        textAlign = TextAlign.Start,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                scaleX = animatedScale
                                                scaleY = animatedScale
                                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                            }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null
                                            ) {
                                                autoScrollEnabled = true
                                                controller.seekTo(line.timeMs)
                                            }
                                            .testTag("lyric_line_$idx")
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = 24.dp,
                                    bottom = 56.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("fullscreen_plain_lyrics_list")
                            ) {
                                itemsIndexed(parsed.plainLines) { _, line ->
                                    if (line.isBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                    } else {
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = FontFamily.SansSerif,
                                                fontSize = 25.sp,
                                                lineHeight = 34.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = (-0.3).sp
                                            ),
                                            color = primaryInk.copy(alpha = 0.90f),
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating "Re-sync" pill button (appears when user scrolls away from active lyric line)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !autoScrollEnabled && lyricsState is TrackLyricsUiState.Available && lyricsState.parsed.isSynced,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp)
                ) {
                    Surface(
                        onClick = {
                            autoScrollEnabled = true
                            val target = (activeSyncedIndex - 1).coerceAtLeast(0)
                            scope.launch { listState.animateScrollToItem(target) }
                        },
                        shape = RoundedCornerShape(50),
                        color = if (uColors.isDark) Color(0xFF2B3137).copy(alpha = 0.94f) else uColors.cardSurfaceSolid.copy(alpha = 0.96f),
                        border = BorderStroke(0.8.dp, dockBorder),
                        shadowElevation = 6.dp,
                        modifier = Modifier.testTag("fullscreen_lyrics_resync_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = primaryInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Re-sync",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = primaryInk
                            )
                        }
                    }
                }
            }

            // 2. Bottom Controls Section cleanly padded and balanced above navigation bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Track Metadata Row: Liquid-glass small cover + Title/Artist + Expand/Close + More
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassAlbumCoverVisual(
                        coverPath = track.thumbnailPath,
                        title = track.title,
                        isPlaying = controller.isPlaying,
                        sizeDp = 46.dp,
                        cornerRadiusDp = 10.dp,
                        onClick = onDismiss,
                        modifier = Modifier.testTag("fullscreen_lyrics_liquid_glass_cover")
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = track.title.ifBlank { "Trek Tanpa Judul" },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = primaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.description.ifBlank { "Arsip Musik Pribadi" },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = mutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("fullscreen_lyrics_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloseFullscreen,
                            contentDescription = "Tutup lirik layar penuh",
                            tint = primaryInk,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "Opsi lainnya",
                                tint = primaryInk,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Muat ulang lirik") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onRetryFetch()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Bagikan lirik") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    showMoreMenu = false
                                    shareCurrentLyricOrTrack()
                                }
                            )
                        }
                    }
                }

                // Slim Playback Progress Bar + Elapsed / Negative Remaining Time
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val displayProgress = draggingProgress ?: liveProgress
                    MinimalPillTrackBar(
                        progress = displayProgress,
                        activeColor = trackActiveColor,
                        inactiveColor = trackInactiveColor,
                        barHeight = 4.dp,
                        onSeek = { frac ->
                            draggingProgress = frac
                        },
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
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.5.sp
                            ),
                            color = mutedInk
                        )
                        Text(
                            text = if (controller.durationMs > 0L) "-${formatDurationMs(remainingMs)}" else "0:00",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.5.sp
                            ),
                            color = mutedInk
                        )
                    }
                }

                // Transport Controls Row: Shuffle | Prev | Large Play/Pause | Next | Repeat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { controller.toggleShuffle() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Acak",
                            tint = if (controller.shuffleEnabled) primaryInk else mutedInk,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = { controller.skipPrevious() },
                        modifier = Modifier.size(50.dp)
                    ) {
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
                            .size(58.dp)
                            .testTag("fullscreen_lyrics_play_pause")
                    ) {
                        Icon(
                            imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (controller.isPlaying) "Jeda" else "Putar",
                            tint = primaryInk,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                    IconButton(
                        onClick = { controller.skipNext() },
                        modifier = Modifier.size(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Berikutnya",
                            tint = primaryInk,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(
                        onClick = { controller.cycleRepeatMode() },
                        modifier = Modifier.size(48.dp)
                    ) {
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

                // Slim Volume Slider Row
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
                    MinimalPillTrackBar(
                        progress = volumeFraction,
                        activeColor = trackActiveColor,
                        inactiveColor = trackInactiveColor,
                        barHeight = 4.dp,
                        modifier = Modifier.weight(1f),
                        onSeek = { frac ->
                            volumeFraction = frac
                            val targetVol = (frac * maxVolume).toInt().coerceIn(0, maxVolume)
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                        },
                        onSeekFinished = { frac ->
                            volumeFraction = frac
                            val targetVol = (frac * maxVolume).toInt().coerceIn(0, maxVolume)
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                        }
                    )
                    Icon(
                        imageVector = Icons.Rounded.VolumeUp,
                        contentDescription = "Volume naik",
                        tint = mutedInk,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalPillTrackBar(
    progress: Float,
    activeColor: Color,
    inactiveColor: Color,
    barHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    onSeek: (Float) -> Unit,
    onSeekFinished: (Float) -> Unit
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var currentFrac by remember(progress) { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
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
                .height(barHeight)
                .clip(RoundedCornerShape(50))
                .background(inactiveColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(currentFrac.coerceIn(0f, 1f))
                    .height(barHeight)
                    .clip(RoundedCornerShape(50))
                    .background(activeColor)
            )
        }
    }
}
