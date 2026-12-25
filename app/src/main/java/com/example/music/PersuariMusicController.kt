package com.example.music

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.local.MediaItemEntity
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

enum class MusicRepeatMode {
    OFF, ALL, ONE
}

/**
 * App-wide offline music controller backed by Media3 MediaController -> PersuariMusicService.
 * Keeps audio playing across screen transitions and in the background while reflecting exact
 * playback state changes initiated from Android lock screen, notification shade, or headset.
 */
@Stable
class PersuariMusicController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var pendingAction: ((MediaController) -> Unit)? = null
    private var isConnecting = false

    var playlist by mutableStateOf<List<MediaItemEntity>>(emptyList())
        private set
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
    var isBuffering by mutableStateOf(false)
        private set
    var currentPositionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var shuffleEnabled by mutableStateOf(false)
        private set
    var repeatMode by mutableStateOf(MusicRepeatMode.ALL)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    val currentTrack: MediaItemEntity?
        get() = playingTrackId?.let { id -> playlist.firstOrNull { it.id == id } }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            syncProgressNow()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            isBuffering = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED) {
                syncDurationAndPosition()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            applyCurrentMediaItem(mediaItem)
            syncDurationAndPosition()
        }

        override fun onShuffleModeEnabledChanged(enabled: Boolean) {
            shuffleEnabled = enabled
        }

        override fun onRepeatModeChanged(mode: Int) {
            repeatMode = when (mode) {
                Player.REPEAT_MODE_ONE -> MusicRepeatMode.ONE
                Player.REPEAT_MODE_ALL -> MusicRepeatMode.ALL
                else -> MusicRepeatMode.OFF
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            isPlaying = false
            errorMessage = "Audio tidak dapat diputar: ${error.localizedMessage ?: "format tidak didukung"}"
        }
    }

    /**
     * Connects lazily to PersuariMusicService so playback continues seamlessly in the background.
     */
    fun ensureConnected(onReady: ((MediaController) -> Unit)? = null) {
        val existing = mediaController
        if (existing != null) {
            onReady?.invoke(existing)
            return
        }
        if (onReady != null) {
            pendingAction = onReady
        }
        if (isConnecting) return
        isConnecting = true

        runCatching {
            val token = SessionToken(
                appContext,
                ComponentName(appContext, PersuariMusicService::class.java)
            )
            val future = MediaController.Builder(appContext, token).buildAsync()
            controllerFuture = future
            future.addListener(
                {
                    isConnecting = false
                    runCatching { future.get() }
                        .onSuccess { controller ->
                            mediaController = controller
                            controller.addListener(playerListener)
                            controller.repeatMode = toPlayerRepeatMode(repeatMode)
                            controller.shuffleModeEnabled = shuffleEnabled
                            syncFromController(controller)
                            val action = pendingAction
                            pendingAction = null
                            action?.invoke(controller)
                        }
                        .onFailure { err ->
                            pendingAction = null
                            errorMessage = "Gagal menghubungkan pemutar latar belakang: ${err.localizedMessage ?: "error"}"
                        }
                },
                ContextCompat.getMainExecutor(appContext)
            )
        }.onFailure { err ->
            isConnecting = false
            pendingAction = null
            errorMessage = "Pemutar musik latar belakang tidak tersedia: ${err.localizedMessage ?: "error"}"
        }
    }

    /**
     * Updates our known track list without interrupting current playback (e.g. after rename/favorite/cover update).
     */
    fun syncAvailableTracks(tracks: List<MediaItemEntity>) {
        if (tracks.isEmpty()) return
        val activeId = playingTrackId
        if (playlist.isEmpty() || activeId == null) {
            playlist = tracks
            return
        }
        // Keep queue order intact while refreshing metadata for existing items
        val byId = tracks.associateBy { it.id }
        val updated = playlist.mapNotNull { byId[it.id] }
        playlist = if (updated.isNotEmpty()) updated else tracks
        byId[activeId]?.let { syncTrackMetadata(it) }
    }

    fun playOrToggle(item: MediaItemEntity, queue: List<MediaItemEntity> = playlist) {
        errorMessage = null
        val targetQueue = if (queue.isNotEmpty()) queue else listOf(item)
        if (playingTrackId == item.id && mediaController != null && mediaController!!.mediaItemCount > 0) {
            togglePlayPause()
            return
        }
        playQueue(targetQueue, item.id)
    }

    fun playQueue(tracks: List<MediaItemEntity>, startTrackId: Long? = null) {
        errorMessage = null
        if (tracks.isEmpty()) {
            errorMessage = "Belum ada lagu tersimpan untuk diputar."
            return
        }

        scope.launch {
            val playable = withContext(Dispatchers.IO) {
                tracks.filter { item ->
                    runCatching {
                        val f = File(item.filePath)
                        item.filePath.isNotBlank() && f.exists() && f.canRead() && f.length() > 0L
                    }.getOrDefault(false)
                }
            }
            if (playable.isEmpty()) {
                errorMessage = "Berkas audio tidak ditemukan atau tidak dapat dibaca."
                return@launch
            }
            val startIndex = if (startTrackId != null) {
                playable.indexOfFirst { it.id == startTrackId }.takeIf { it >= 0 } ?: 0
            } else {
                0
            }
            val targetTrack = playable[startIndex]

            playlist = playable
            playingTrackId = targetTrack.id
            playingTitle = targetTrack.title
            playingArtist = targetTrack.description.ifBlank { "Arsip Musik Pribadi" }
            playingCoverPath = targetTrack.thumbnailPath
            currentPositionMs = 0L
            durationMs = 0L

            val mediaItems = withContext(Dispatchers.IO) {
                playable.mapNotNull { runCatching { buildMediaItem(it) }.getOrNull() }
            }
            if (mediaItems.isEmpty()) {
                errorMessage = "Tidak ada berkas audio yang valid untuk diputar."
                return@launch
            }
            val safeStart = startIndex.coerceIn(0, mediaItems.lastIndex)
            ensureConnected { controller ->
                runCatching {
                    controller.setMediaItems(mediaItems, safeStart, 0L)
                    controller.repeatMode = toPlayerRepeatMode(repeatMode)
                    controller.shuffleModeEnabled = shuffleEnabled
                    controller.prepare()
                    controller.play()
                    isPlaying = true
                }.onFailure { err ->
                    isPlaying = false
                    errorMessage = "Tidak dapat memutar trek audio: ${err.localizedMessage ?: "error"}"
                }
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController
        if (controller == null) {
            val fallbackTrack = currentTrack ?: playlist.firstOrNull()
            if (fallbackTrack != null) {
                playQueue(playlist.ifEmpty { listOf(fallbackTrack) }, fallbackTrack.id)
            }
            return
        }
        runCatching {
            if (controller.isPlaying) {
                controller.pause()
                isPlaying = false
            } else {
                if (controller.playbackState == Player.STATE_ENDED && controller.mediaItemCount > 0) {
                    controller.seekToDefaultPosition(0)
                }
                controller.prepare()
                controller.play()
                isPlaying = true
            }
        }.onFailure { err ->
            isPlaying = false
            errorMessage = "Gagal mengendalikan pemutar audio: ${err.localizedMessage ?: "error"}"
        }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(0)
            controller.play()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3_500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(controller.mediaItemCount - 1)
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val safe = positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
        controller.seekTo(safe)
        currentPositionMs = safe
    }

    fun toggleShuffle() {
        val next = !shuffleEnabled
        shuffleEnabled = next
        mediaController?.shuffleModeEnabled = next
    }

    fun cycleRepeatMode() {
        val next = when (repeatMode) {
            MusicRepeatMode.OFF -> MusicRepeatMode.ALL
            MusicRepeatMode.ALL -> MusicRepeatMode.ONE
            MusicRepeatMode.ONE -> MusicRepeatMode.OFF
        }
        repeatMode = next
        mediaController?.repeatMode = toPlayerRepeatMode(next)
    }

    fun syncTrackMetadata(item: MediaItemEntity) {
        if (playingTrackId == item.id) {
            playingTitle = item.title
            playingArtist = item.description.ifBlank { "Arsip Musik Pribadi" }
            playingCoverPath = item.thumbnailPath
        }
    }

    fun syncProgressNow() {
        val controller = mediaController ?: return
        currentPositionMs = controller.currentPosition.coerceAtLeast(0L)
        val dur = controller.duration
        if (dur > 0L && dur != Long.MIN_VALUE) {
            durationMs = dur
        }
    }

    fun clearError() {
        errorMessage = null
    }

    fun stop() {
        mediaController?.run {
            stop()
            clearMediaItems()
        }
        playingTrackId = null
        playingTitle = ""
        playingArtist = ""
        playingCoverPath = ""
        isPlaying = false
        isBuffering = false
        currentPositionMs = 0L
        durationMs = 0L
        errorMessage = null
    }

    fun releaseConnection() {
        mediaController?.removeListener(playerListener)
        mediaController = null
        controllerFuture?.let { future ->
            runCatching { MediaController.releaseFuture(future) }
        }
        controllerFuture = null
    }

    private fun syncFromController(controller: MediaController) {
        isPlaying = controller.isPlaying
        shuffleEnabled = controller.shuffleModeEnabled
        repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_ONE -> MusicRepeatMode.ONE
            Player.REPEAT_MODE_ALL -> MusicRepeatMode.ALL
            else -> MusicRepeatMode.OFF
        }
        applyCurrentMediaItem(controller.currentMediaItem)
        syncDurationAndPosition()
    }

    private fun applyCurrentMediaItem(mediaItem: MediaItem?) {
        if (mediaItem == null) return
        val id = mediaItem.mediaId.toLongOrNull()
        if (id != null) {
            playingTrackId = id
        }
        val extras = mediaItem.mediaMetadata.extras
        playingTitle = mediaItem.mediaMetadata.title?.toString().orEmpty()
        playingArtist = mediaItem.mediaMetadata.artist?.toString().orEmpty()
            .ifBlank { "Arsip Musik Pribadi" }
        playingCoverPath = extras?.getString(EXTRA_COVER_PATH).orEmpty()
    }

    private fun syncDurationAndPosition() {
        val controller = mediaController ?: return
        currentPositionMs = controller.currentPosition.coerceAtLeast(0L)
        val dur = controller.duration
        if (dur > 0L && dur != Long.MIN_VALUE) {
            durationMs = dur
        }
    }

    private fun toPlayerRepeatMode(mode: MusicRepeatMode): Int = when (mode) {
        MusicRepeatMode.ONE -> Player.REPEAT_MODE_ONE
        MusicRepeatMode.ALL -> Player.REPEAT_MODE_ALL
        MusicRepeatMode.OFF -> Player.REPEAT_MODE_OFF
    }

    private fun buildMediaItem(item: MediaItemEntity): MediaItem {
        val artist = item.description.ifBlank { "Arsip Musik Pribadi" }
        val extras = Bundle().apply {
            putString(EXTRA_COVER_PATH, item.thumbnailPath)
            putLong(EXTRA_TRACK_ID, item.id)
        }
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(item.title.ifBlank { "Trek Audio" })
            .setArtist(artist)
            .setAlbumTitle("Persuari • Arsip Musik")
            .setExtras(extras)

        val coverFile = item.thumbnailPath.takeIf { it.isNotBlank() }?.let { File(it) }
        if (coverFile != null && coverFile.exists() && coverFile.length() > 0L) {
            // Attach compact JPEG artwork bytes directly (avoids private file:// exposure errors on Android 10+)
            val artBytes = loadCompactArtworkBytes(coverFile)
            if (artBytes != null) {
                metaBuilder.setArtworkData(artBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }
        }

        return MediaItem.Builder()
            .setMediaId(item.id.toString())
            .setUri(Uri.fromFile(File(item.filePath)))
            .setMediaMetadata(metaBuilder.build())
            .build()
    }

    private fun loadCompactArtworkBytes(file: File): ByteArray? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxSide / sample > 512) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        try {
            ByteArrayOutputStream().use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
                out.toByteArray()
            }
        } finally {
            bmp.recycle()
        }
    }.getOrNull()

    companion object {
        private const val EXTRA_COVER_PATH = "persuari_cover_path"
        private const val EXTRA_TRACK_ID = "persuari_track_id"

        @Volatile
        private var sharedInstance: PersuariMusicController? = null

        fun getInstance(context: Context): PersuariMusicController {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: PersuariMusicController(context.applicationContext).also {
                    sharedInstance = it
                }
            }
        }
    }
}

@Composable
fun rememberPersuariMusicController(
    context: Context,
    autoConnect: Boolean = true
): PersuariMusicController {
    val controller = remember(context.applicationContext) {
        PersuariMusicController.getInstance(context.applicationContext)
    }

    // Reconnect gently to any active MediaSessionService so app restarts reflect playing state.
    // Skip eager bind under Robolectric JVM tests where ShadowInstrumentation passes a null ComponentName.
    LaunchedEffect(controller, autoConnect) {
        val isRobolectric = android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (autoConnect && !isRobolectric) {
            controller.ensureConnected()
        }
    }

    LaunchedEffect(controller.playingTrackId, controller.isPlaying) {
        while (controller.isPlaying) {
            controller.syncProgressNow()
            delay(100L)
        }
    }

    return controller
}

fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
