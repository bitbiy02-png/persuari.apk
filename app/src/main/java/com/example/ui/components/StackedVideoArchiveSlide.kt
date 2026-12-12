package com.example.ui.components

import android.media.MediaPlayer
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.MediaItemEntity
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.PlayfairDisplayFamily
import kotlinx.coroutines.delay
import java.io.File

/**
 * Stacked Editorial Slide for Video Archives (Part 1):
 * Top: Full-width aspect-matched video player (16:9 / natural ratio) with thumbnail + centered Play button,
 * playback controls (Play/Pause, seek bar, volume/mute, fullscreen dialog).
 * Bottom (strictly ordered metadata):
 * 1. Date saved
 * 2. Video title
 * 3. Description / story
 * 4. Category / collection
 * 5. Favorite toggle
 * 6. Video duration
 * 7. Slide number indicator (e.g. "1 / 4")
 */
@Composable
fun StackedVideoArchiveSlide(
    item: MediaItemEntity,
    pageNumber: Int,
    totalPages: Int,
    collectionName: String,
    isActivePage: Boolean,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    val file = remember(item.filePath) { File(item.filePath) }
    val fileExists = remember(item.filePath) { item.filePath.isNotBlank() && file.exists() }
    val videoMeta = rememberVideoDimensionInfo(item.filePath)

    val containerAspectRatio = remember(videoMeta) {
        videoMeta?.aspectRatio?.coerceIn(0.60f, 2.2f) ?: (16f / 9f)
    }

    var hasStarted by remember(item.id) { mutableStateOf(false) }
    var isPlaying by remember(item.id) { mutableStateOf(false) }
    var isMuted by remember(item.id) { mutableStateOf(false) }
    var isFullscreen by remember(item.id) { mutableStateOf(false) }
    var positionMs by remember(item.id) { mutableLongStateOf(0L) }
    var durationMs by remember(item.id, videoMeta) {
        mutableLongStateOf(videoMeta?.durationMs ?: 0L)
    }
    var videoViewRef by remember(item.id) { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember(item.id) { mutableStateOf<MediaPlayer?>(null) }

    // Pause automatically if user swipes to another slide
    LaunchedEffect(isActivePage) {
        if (!isActivePage && isPlaying) {
            runCatching { videoViewRef?.pause() }
            isPlaying = false
        }
    }

    // Apply mute state when toggled
    LaunchedEffect(isMuted, mediaPlayerRef) {
        val vol = if (isMuted) 0f else 1f
        runCatching { mediaPlayerRef?.setVolume(vol, vol) }
    }

    // Track current playback position smoothly while playing
    LaunchedEffect(isPlaying, hasStarted) {
        while (isPlaying && hasStarted) {
            runCatching {
                videoViewRef?.let { vv ->
                    positionMs = vv.currentPosition.toLong().coerceAtLeast(0L)
                    if (vv.duration > 0) {
                        durationMs = vv.duration.toLong()
                    }
                    if (!vv.isPlaying) {
                        isPlaying = false
                    }
                }
            }
            delay(250L)
        }
    }

    val durationText = remember(durationMs, videoMeta) {
        val effective = if (durationMs > 0L) durationMs else (videoMeta?.durationMs ?: 0L)
        formatMediaDuration(effective)
    }

    if (isFullscreen && fileExists) {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .systemBarsPadding()
            ) {
                var fsPlaying by remember { mutableStateOf(true) }
                var fsMuted by remember { mutableStateOf(isMuted) }
                var fsVideoView by remember { mutableStateOf<VideoView?>(null) }
                var fsMediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

                LaunchedEffect(fsMuted, fsMediaPlayer) {
                    val vol = if (fsMuted) 0f else 1f
                    runCatching { fsMediaPlayer?.setVolume(vol, vol) }
                }

                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoPath(file.absolutePath)
                            setOnPreparedListener { mp ->
                                fsMediaPlayer = mp
                                val vol = if (fsMuted) 0f else 1f
                                mp.setVolume(vol, vol)
                                seekTo(positionMs.toInt().coerceAtLeast(0))
                                start()
                                fsPlaying = true
                            }
                            setOnCompletionListener {
                                fsPlaying = false
                            }
                            fsVideoView = this
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.Center)
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            fsMuted = !fsMuted
                            isMuted = fsMuted
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f))
                    ) {
                        Icon(
                            imageVector = if (fsMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (fsMuted) "Nyalakan suara" else "Bisukan suara",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                fsVideoView?.let { positionMs = it.currentPosition.toLong() }
                            }
                            isFullscreen = false
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.52f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FullscreenExit,
                            contentDescription = "Keluar layar penuh",
                            tint = Color.White
                        )
                    }
                }

                IconButton(
                    onClick = {
                        runCatching {
                            if (fsPlaying) {
                                fsVideoView?.pause()
                                fsPlaying = false
                            } else {
                                fsVideoView?.start()
                                fsPlaying = true
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = if (fsPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (fsPlaying) "Jeda" else "Putar",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stacked_video_slide_card"),
        shape = RoundedCornerShape(uColors.cardCorner),
        color = uColors.cardSurfaceSolid,
        border = BorderStroke(1.dp, uColors.hairlineBorder),
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            // PART 1A — TOP: Aspect-matched Video Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(containerAspectRatio)
                    .background(Color(0xFF06131C))
            ) {
                if (!fileExists) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BrokenImage,
                            contentDescription = "Berkas video tidak tersedia",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Berkas video lokal tidak tersedia",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                } else {
                    if (!hasStarted || !isActivePage) {
                        val thumbPath = item.thumbnailPath.ifBlank { item.filePath }
                        LocalFileImage(
                            path = thumbPath,
                            contentDescription = item.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                                    )
                                )
                        )
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoPath(file.absolutePath)
                                    setOnPreparedListener { mp ->
                                        mediaPlayerRef = mp
                                        mp.isLooping = false
                                        val vol = if (isMuted) 0f else 1f
                                        mp.setVolume(vol, vol)
                                        if (mp.duration > 0) {
                                            durationMs = mp.duration.toLong()
                                        }
                                        if (positionMs > 0L) seekTo(positionMs.toInt())
                                        start()
                                        isPlaying = true
                                    }
                                    setOnCompletionListener {
                                        isPlaying = false
                                        positionMs = 0L
                                    }
                                    videoViewRef = this
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Centered Play Overlay Button before video starts or when paused
                    if (!hasStarted || !isPlaying) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.56f))
                                .clickable {
                                    if (!hasStarted) {
                                        hasStarted = true
                                        isPlaying = true
                                    } else {
                                        runCatching { videoViewRef?.start() }
                                        isPlaying = true
                                    }
                                }
                                .testTag("video_play_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Putar video",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    // Quick top-right duration pill overlay on preview
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp),
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.58f)
                    ) {
                        Text(
                            text = durationText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Clean Video Playback Control Bar (Play/Pause, Seekbar, Mute/Volume, Fullscreen)
            Surface(
                color = uColors.sandSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (!fileExists) return@IconButton
                            if (!hasStarted) {
                                hasStarted = true
                                isPlaying = true
                            } else if (isPlaying) {
                                runCatching { videoViewRef?.pause() }
                                isPlaying = false
                            } else {
                                runCatching { videoViewRef?.start() }
                                isPlaying = true
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("video_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Jeda video" else "Putar video",
                            tint = uColors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val totalSafe = durationMs.coerceAtLeast(1L)
                    val progress = (positionMs.toFloat() / totalSafe.toFloat()).coerceIn(0f, 1f)
                    Slider(
                        value = progress,
                        onValueChange = { frac ->
                            val target = (frac * totalSafe).toLong()
                            positionMs = target
                            runCatching { videoViewRef?.seekTo(target.toInt()) }
                        },
                        enabled = fileExists,
                        colors = SliderDefaults.colors(
                            thumbColor = uColors.primary,
                            activeTrackColor = uColors.primary,
                            inactiveTrackColor = uColors.hairlineBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("video_seek_slider")
                    )

                    Text(
                        text = "${formatMediaDuration(positionMs)} / $durationText",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp
                        ),
                        color = uColors.inkSecondary
                    )

                    IconButton(
                        onClick = { isMuted = !isMuted },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("video_mute_button")
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Nyalakan volume" else "Bisukan volume",
                            tint = uColors.inkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = { if (fileExists) isFullscreen = true },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("video_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = "Layar penuh",
                            tint = uColors.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = uColors.hairlineBorder)

            // PART 1B — BOTTOM: Strictly Ordered Editorial Metadata
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. Tanggal simpan
                Text(
                    text = formatShortDate(item.createdAt).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        letterSpacing = 1.sp
                    ),
                    color = uColors.primary,
                    modifier = Modifier.testTag("video_date_label")
                )

                // 2. Judul video
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        lineHeight = 27.sp
                    ),
                    color = uColors.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("video_title_label")
                )

                // 3. Deskripsi atau cerita singkat
                Text(
                    text = item.description.ifBlank {
                        "Rekaman momen bergerak tersimpan rapi dalam arsip Persuari."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = uColors.inkSecondary,
                    modifier = Modifier.testTag("video_description_label")
                )

                Spacer(Modifier.height(2.dp))

                // 4. Kategori atau koleksi
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = uColors.primarySoft,
                        border = BorderStroke(0.8.dp, uColors.hairlineBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = uColors.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = collectionName.ifBlank { "Arsip Video" },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = uColors.inkPrimary,
                                modifier = Modifier.testTag("video_category_label")
                            )
                        }
                    }

                    // 5. Status favorit
                    Surface(
                        onClick = onToggleFavorite,
                        shape = RoundedCornerShape(50),
                        color = if (item.isFavorite) uColors.primary.copy(alpha = 0.16f) else uColors.sandSurface,
                        border = BorderStroke(0.8.dp, uColors.hairlineBorder),
                        modifier = Modifier.testTag("video_favorite_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Status favorit",
                                tint = if (item.isFavorite) Color(0xFFFF7A68) else uColors.inkMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (item.isFavorite) "Favorit" else "Tandai Favorit",
                                style = MaterialTheme.typography.labelSmall,
                                color = uColors.inkPrimary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))

                // 6. Durasi video & 7. Indikator nomor slide (e.g. "1 / 4")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = uColors.inkMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Durasi $durationText",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = uColors.inkMuted,
                            modifier = Modifier.testTag("video_duration_label")
                        )
                    }

                    Text(
                        text = "$pageNumber / $totalPages",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = uColors.inkSecondary,
                        modifier = Modifier.testTag("video_slide_indicator")
                    )
                }
            }
        }
    }
}
