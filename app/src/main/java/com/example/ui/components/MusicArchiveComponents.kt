package com.example.ui.components

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CollectionEntity
import com.example.data.local.MediaItemEntity
import com.example.ui.screens.universeTextFieldColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.PlayfairDisplayFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Stable
class MusicArchivePlayerController {
    var playingTrackId by mutableStateOf<Long?>(null)
        private set
    var playingTitle by mutableStateOf("")
        private set
    var playingArtist by mutableStateOf("")
        private set
    var playingCoverPath by mutableStateOf("")
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isPrepared by mutableStateOf(false)
        private set
    var currentPositionMs by mutableIntStateOf(0)
        private set
    var durationMs by mutableIntStateOf(0)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    private var mediaPlayer: MediaPlayer? = null

    fun playOrToggle(item: MediaItemEntity) {
        errorMessage = null
        if (playingTrackId == item.id && mediaPlayer != null && isPrepared) {
            runCatching {
                val player = mediaPlayer!!
                if (player.isPlaying) {
                    player.pause()
                    isPlaying = false
                } else {
                    player.start()
                    isPlaying = true
                }
            }.onFailure { err ->
                errorMessage = "Pemutar audio gagal melanjutkan: ${err.localizedMessage ?: "error"}"
            }
            return
        }

        val audioFile = File(item.filePath)
        if (item.filePath.isBlank() || !audioFile.exists() || audioFile.length() <= 0L) {
            errorMessage = "Berkas audio tidak ditemukan atau rusak."
            return
        }

        releaseInternal(clearMeta = false)
        playingTrackId = item.id
        playingTitle = item.title
        playingArtist = item.description.ifBlank { "Arsip Musik Pribadi" }
        playingCoverPath = item.thumbnailPath
        currentPositionMs = 0
        durationMs = 0

        val player = MediaPlayer()
        mediaPlayer = player
        try {
            player.setDataSource(audioFile.absolutePath)
            player.setOnCompletionListener {
                isPlaying = false
                currentPositionMs = durationMs
            }
            player.setOnErrorListener { _, _, _ ->
                isPlaying = false
                isPrepared = false
                errorMessage = "Format berkas audio tidak didukung oleh pemutar perangkat."
                true
            }
            player.prepare()
            isPrepared = true
            durationMs = player.duration.coerceAtLeast(0)
            player.start()
            isPlaying = true
        } catch (t: Throwable) {
            releaseInternal(clearMeta = true)
            errorMessage = "Tidak dapat memutar berkas audio (${t.localizedMessage ?: "format tidak didukung"})."
        }
    }

    fun syncTrackMetadata(item: MediaItemEntity) {
        if (playingTrackId == item.id) {
            playingTitle = item.title
            playingArtist = item.description.ifBlank { "Arsip Musik Pribadi" }
            playingCoverPath = item.thumbnailPath
        }
    }

    fun seekTo(positionMs: Int) {
        val player = mediaPlayer ?: return
        if (!isPrepared) return
        val safeTarget = positionMs.coerceIn(0, durationMs.coerceAtLeast(0))
        runCatching {
            player.seekTo(safeTarget)
            currentPositionMs = safeTarget
        }
    }

    fun syncProgress() {
        val player = mediaPlayer ?: return
        if (isPrepared && isPlaying) {
            runCatching {
                currentPositionMs = player.currentPosition.coerceAtLeast(0)
                if (durationMs <= 0) {
                    durationMs = player.duration.coerceAtLeast(0)
                }
            }
        }
    }

    fun stop() {
        releaseInternal(clearMeta = true)
        errorMessage = null
    }

    fun release() {
        releaseInternal(clearMeta = true)
    }

    private fun releaseInternal(clearMeta: Boolean) {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.reset() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        isPlaying = false
        isPrepared = false
        currentPositionMs = 0
        durationMs = 0
        if (clearMeta) {
            playingTrackId = null
            playingTitle = ""
            playingArtist = ""
            playingCoverPath = ""
        }
    }
}

@Composable
fun rememberMusicArchivePlayerController(): MusicArchivePlayerController {
    val controller = remember { MusicArchivePlayerController() }

    LaunchedEffect(controller.playingTrackId, controller.isPlaying) {
        while (controller.isPlaying) {
            controller.syncProgress()
            delay(200L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.release()
        }
    }

    return controller
}

fun formatAudioDurationMs(ms: Int): String {
    val totalSeconds = (ms.coerceAtLeast(0) / 1000)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

@Composable
fun MusicAlbumCoverVisual(
    coverPath: String,
    title: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    cornerRadius: Int = 14
) {
    val uColors = LocalUniverseColors.current
    val coverFile = remember(coverPath) {
        coverPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    }
    val spinDeg = if (isPlaying) {
        val rotationTransition = rememberInfiniteTransition(label = "vinyl_spin")
        rotationTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vinyl_spin_deg"
        ).value
    } else {
        0f
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0B253A),
                        Color(0xFF153E5C),
                        Color(0xFF28204B)
                    )
                )
            )
    ) {
        if (coverFile != null) {
            BoundedAsyncImage(
                model = coverFile,
                contentDescription = "Sampul album $title",
                contentScale = ContentScale.Crop,
                maxDecodePx = 720,
                preferRgb565 = true,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0x8804121D)
                            )
                        )
                    )
            )
        } else {
            // Ocean Vinyl sleeve fallback
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .aspectRatio(1f)
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = if (isPlaying) spinDeg else 0f }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF1F2B38),
                                    Color(0xFF0A141E),
                                    Color(0xFF1A2D3E)
                                )
                            )
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(uColors.primary.copy(alpha = 0.85f))
                            .border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (isPlaying) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xCC061C2B),
                border = BorderStroke(0.7.dp, uColors.primary.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = "Sedang diputar",
                        tint = uColors.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "DIPUTAR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontFamily = JetBrainsMonoFamily
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}

enum class NowPlayingStageMode {
    POSTER,
    LYRICS
}

@Composable
fun LiquidGlassAlbumCoverVisual(
    coverPath: String,
    title: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 52.dp,
    cornerRadiusDp: Dp = 16.dp,
    onClick: (() -> Unit)? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "liquid_glass_pulse")
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glass_border_pulse"
    )

    val shape = RoundedCornerShape(cornerRadiusDp)
    val innerCornerRadius = (cornerRadiusDp.value - 3f).coerceAtLeast(6f).toInt()
    val innerShape = RoundedCornerShape(innerCornerRadius.dp)

    val clickableMod = if (onClick != null) {
        Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(onClick = onClick)
    } else Modifier

    Box(
        modifier = modifier.then(clickableMod),
        contentAlignment = Alignment.Center
    ) {
        // Outer ambient depth glow & shadow
        Box(
            modifier = Modifier
                .size(sizeDp)
                .shadow(
                    elevation = if (isPlaying) 12.dp else 8.dp,
                    shape = shape,
                    ambientColor = if (isPlaying) Color(0x884DA8DA) else Color(0x66000000),
                    spotColor = if (isPlaying) Color(0xAA2B7AA3) else Color(0x88000000)
                )
                .clip(shape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            Color(0x33446688),
                            Color(0x22101826)
                        )
                    )
                )
                .border(
                    border = BorderStroke(
                        width = 1.3.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isPlaying) pulseGlow else 0.75f),
                                Color(0x55BEE7FF),
                                Color(0x224DA8DA),
                                Color.White.copy(alpha = 0.45f)
                            )
                        )
                    ),
                    shape = shape
                )
                .padding(2.5.dp)
        ) {
            // Nested album artwork visual
            MusicAlbumCoverVisual(
                coverPath = coverPath,
                title = title,
                isPlaying = isPlaying,
                cornerRadius = innerCornerRadius,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(innerShape)
            )

            // Specular liquid glass curved sheen overlay
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(innerShape)
            ) {
                val w = size.width
                val h = size.height

                // Diagonal liquid reflection
                drawPath(
                    path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(w * 0.95f, 0f)
                        cubicTo(
                            w * 0.75f, h * 0.35f,
                            w * 0.35f, h * 0.60f,
                            0f, h * 0.70f
                        )
                        close()
                    },
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.48f),
                            Color.White.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w * 0.8f, h * 0.6f)
                    )
                )

                // Top rim liquid meniscus line
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.85f),
                            Color.White.copy(alpha = 0.40f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(w * 0.15f, 1.5f),
                    end = Offset(w * 0.85f, 1.5f),
                    strokeWidth = 1.5f
                )
            }
        }
    }
}

@Composable
fun MusicMiniPlayerBar(
    controller: MusicArchivePlayerController,
    onOpenActiveTrack: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeId = controller.playingTrackId ?: return
    val uColors = LocalUniverseColors.current
    val progress = if (controller.durationMs > 0) {
        (controller.currentPositionMs.toFloat() / controller.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clickable { onOpenActiveTrack(activeId) }
            .testTag("music_mini_player_bar"),
        shape = RoundedCornerShape(20.dp),
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, uColors.hairlineBorder),
        shadowElevation = if (uColors.isDark) 8.dp else 3.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        text = "${controller.playingArtist} • ${formatAudioDurationMs(controller.currentPositionMs)} / ${formatAudioDurationMs(controller.durationMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = uColors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = uColors.primary,
                    modifier = Modifier.size(38.dp)
                ) {
                    IconButton(
                        onClick = {
                            controller.playOrToggle(
                                MediaItemEntity(
                                    id = activeId,
                                    type = com.example.data.local.MediaTypes.AUDIO,
                                    title = controller.playingTitle,
                                    description = controller.playingArtist,
                                    filePath = "",
                                    thumbnailPath = controller.playingCoverPath
                                )
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = if (controller.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (controller.isPlaying) "Jeda musik" else "Putar musik",
                            tint = if (uColors.primary.luminance() > 0.5f) Color(0xFF041926) else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { controller.stop() },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Hentikan musik",
                        tint = uColors.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp),
                color = uColors.primary,
                trackColor = uColors.hairlineBorder.copy(alpha = 0.25f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicUploadBottomSheet(
    collections: List<CollectionEntity>,
    isBusy: Boolean,
    onSaveTrack: (
        audioUri: Uri,
        coverUri: Uri?,
        title: String,
        artistOrNotes: String,
        tags: String,
        collectionId: Long?,
        isFavorite: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onDismiss: () -> Unit,
    onOpenBrowser: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val uColors = LocalUniverseColors.current
    val scope = rememberCoroutineScope()

    var audioUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var audioFileName by rememberSaveable { mutableStateOf("") }
    var coverUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var artistOrNotes by rememberSaveable { mutableStateOf("") }
    var tags by rememberSaveable { mutableStateOf("") }
    var selectedCollectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isFavorite by rememberSaveable { mutableStateOf(false) }
    var errorMsg by rememberSaveable { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            audioUri = uri
            errorMsg = null
            scope.launch {
                val detected = withContext(Dispatchers.IO) {
                    var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Audio"
                    runCatching {
                        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (cursor.moveToFirst() && idx >= 0) {
                                displayName = cursor.getString(idx) ?: displayName
                            }
                        }
                    }
                    var metaTitle = ""
                    var metaArtist = ""
                    runCatching {
                        val mmr = MediaMetadataRetriever()
                        try {
                            mmr.setDataSource(context, uri)
                            metaTitle = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
                            metaArtist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                                ?: mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST).orEmpty()
                        } finally {
                            mmr.release()
                        }
                    }
                    Triple(displayName, metaTitle, metaArtist)
                }
                audioFileName = detected.first
                if (title.isBlank()) {
                    title = detected.second.ifBlank { detected.first.substringBeforeLast('.') }
                }
                if (artistOrNotes.isBlank() && detected.third.isNotBlank()) {
                    artistOrNotes = detected.third
                }
            }
        }
    }

    val coverPicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            coverUri = uri
            errorMsg = null
        },
        onError = { msg -> errorMsg = msg }
    )

    val palette = com.example.ui.collections.rememberOceanPalette()
    val suggestedMusicTags = remember {
        listOf("malam", "hujan", "tenang", "nostalgia", "soundtrack", "acoustic", "lofi", "pagi", "favorit")
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = palette.bgBottom,
        contentColor = palette.textPrimary,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            StudioFloatingTopBar(
                title = "Simpan Musik Baru",
                subtitle = "Arsip audio & sampul pribadimu",
                backIcon = Icons.Outlined.Close,
                useStatusBarPadding = false,
                onBack = { if (!isSubmitting) onDismiss() },
                saveLabel = "Simpan",
                isBusy = isBusy || isSubmitting,
                saveTestTag = "save_music_button",
                onSave = {
                    val uri = audioUri
                    if (uri == null) {
                        errorMsg = "Pilih berkas audio terlebih dahulu."
                        return@StudioFloatingTopBar
                    }
                    isSubmitting = true
                    errorMsg = null
                    onSaveTrack(
                        uri,
                        coverUri,
                        title,
                        artistOrNotes,
                        tags,
                        selectedCollectionId,
                        isFavorite
                    ) {
                        isSubmitting = false
                        onDismiss()
                    }
                },
                leadingAction = {
                    IconButton(onClick = { isFavorite = !isFavorite }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (isFavorite) palette.starColor else palette.textSecondary
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!errorMsg.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = uColors.error.copy(alpha = 0.14f),
                        border = BorderStroke(0.9.dp, uColors.error.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = errorMsg.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = uColors.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                // 1. Hero Album Cover + Vinyl Sleeve + Borderless Title/Artist
                StudioHeroStageCard {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Album Sleeve with peeking vinyl hint
                            Box(
                                modifier = Modifier
                                    .width(126.dp)
                                    .height(112.dp)
                            ) {
                                // Subtle peeking vinyl disc
                                Box(
                                    modifier = Modifier
                                        .size(96.dp)
                                        .align(Alignment.CenterEnd)
                                        .clip(CircleShape)
                                        .background(if (palette.isDark) Color(0xFF07131E) else Color(0xFF282433))
                                        .border(1.dp, palette.accent.copy(alpha = 0.35f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent.copy(alpha = 0.45f))
                                    )
                                }
                                // Interactive Square Cover
                                Box(
                                    modifier = Modifier
                                        .size(110.dp)
                                        .align(Alignment.CenterStart)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (palette.isDark) Color(0xFF0A1927) else palette.accentSoft)
                                        .border(
                                            0.8.dp,
                                            palette.accent.copy(alpha = 0.32f),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clickable { coverPicker.launchGallery() }
                                        .testTag("music_pick_cover_box")
                                ) {
                                    if (coverUri != null) {
                                        BoundedAsyncImage(
                                            model = coverUri,
                                            contentDescription = "Pratinjau sampul album",
                                            contentScale = ContentScale.Crop,
                                            maxDecodePx = 420,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        StudioReplacePill(
                                            label = "Ganti",
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(6.dp)
                                        )
                                    } else {
                                        StudioArtworkPlaceholder(
                                            icon = Icons.Outlined.Album,
                                            label = "Sampul\nAlbum",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StudioHeroTitleField(
                                        overline = "Judul Lagu",
                                        value = title,
                                        placeholder = "Tulis judul...",
                                        onValueChange = { title = it },
                                        inputTestTag = "music_title_input",
                                        modifier = Modifier.weight(1f)
                                    )
                                    PinterestIconButton(
                                        testTag = "music_pinterest_shortcut",
                                        onClick = {
                                            openPinterestApp(
                                                context = context,
                                                query = title,
                                                suffix = "album cover"
                                            )
                                        }
                                    )
                                }
                                HorizontalDivider(
                                    color = palette.border.copy(alpha = 0.65f),
                                    thickness = 0.8.dp
                                )
                                StudioHeroSubtitleField(
                                    value = artistOrNotes,
                                    placeholder = "Artis / catatan kenangan",
                                    onValueChange = { artistOrNotes = it },
                                    icon = Icons.Outlined.Person,
                                    inputTestTag = "music_artist_input",
                                    singleLine = false
                                )
                            }
                        }
                    }
                }

                // 2. Atmospheric Audio Source Capsule
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            runCatching {
                                audioPicker.launch(arrayOf("audio/*"))
                            }.onFailure { err ->
                                errorMsg = "Gagal membuka pemilih audio: ${err.localizedMessage ?: "error"}"
                            }
                        }
                        .testTag("music_pick_audio_box"),
                    shape = RoundedCornerShape(20.dp),
                    color = if (audioUri != null) palette.activePillBg else palette.glassSurface,
                    border = BorderStroke(
                        width = if (audioUri != null) 1.2.dp else 0.8.dp,
                        color = if (audioUri != null) palette.accent.copy(alpha = 0.72f) else palette.border
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (audioUri != null) palette.accent.copy(alpha = 0.22f)
                                    else palette.accentSoft
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (audioUri != null) Icons.Outlined.AudioFile else Icons.Outlined.LibraryMusic,
                                contentDescription = "Pilih berkas audio",
                                tint = if (audioUri != null) palette.activePillText else palette.accent,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (audioUri != null) audioFileName.ifBlank { "Berkas audio terpilih" }
                                else "Pilih Berkas Audio",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (audioUri != null) palette.activePillText else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (audioUri != null) "Ketuk jika ingin mengganti lagu"
                                else "MP3, M4A, WAV, FLAC • Tersimpan lokal",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (audioUri != null) palette.activePillText.copy(alpha = 0.82f) else palette.textMuted
                            )
                        }
                        Icon(
                            imageVector = if (audioUri != null) Icons.Outlined.SwapHoriz else Icons.Outlined.UploadFile,
                            contentDescription = null,
                            tint = if (audioUri != null) palette.activePillText else palette.accent
                        )
                    }
                }

                // 3. Visual Mood & Tag Flow Picker (no CSV input box)
                StudioTagFlowPicker(
                    heading = "Suasana Lagu",
                    suggestedTags = suggestedMusicTags,
                    tagsCsv = tags,
                    onTagsCsvChange = { tags = it },
                    customPlaceholder = "Mis. indie, midnight..."
                )

                // 4. Optional Collection Chips
                if (collections.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StudioEyebrowLabel("Simpan ke Koleksi (Opsional)")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudioOptionPill(
                                label = "Tanpa Koleksi",
                                active = selectedCollectionId == null,
                                icon = Icons.Outlined.LayersClear,
                                palette = palette,
                                onClick = { selectedCollectionId = null }
                            )
                            collections.forEach { col ->
                                StudioOptionPill(
                                    label = col.title,
                                    active = selectedCollectionId == col.id,
                                    icon = Icons.Outlined.CollectionsBookmark,
                                    palette = palette,
                                    onClick = { selectedCollectionId = col.id }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
            }
        }
    }
}
