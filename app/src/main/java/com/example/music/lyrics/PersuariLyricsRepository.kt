package com.example.music.lyrics

import android.content.Context
import com.example.data.local.MediaItemEntity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class PersuariLyricsRepository(
    context: Context,
    private val apiClient: LrcLibApiClient = LrcLibApiClient(),
    private val cacheFile: File = File(context.applicationContext.filesDir, CACHE_FILE_NAME),
    private val aiLyricsGenerator: suspend (MediaItemEntity, ResolvedTrackMetadata) -> LrcLibRecord? = { track, meta ->
        AudioLyricsAiGenerator.generateLyricsOrNull(context.applicationContext, track, meta)
    }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()
    private val inflightJobs = ConcurrentHashMap<Long, CompletableDeferred<TrackLyricsUiState>>()
    private val inMemoryByTrackId = ConcurrentHashMap<Long, CachedTrackLyrics>()
    private val inMemoryBySignature = ConcurrentHashMap<String, CachedTrackLyrics>()

    private val _lyricsMap = MutableStateFlow<Map<Long, TrackLyricsUiState>>(emptyMap())
    val lyricsMap: StateFlow<Map<Long, TrackLyricsUiState>> = _lyricsMap.asStateFlow()

    private val _collectionSyncState = MutableStateFlow(LyricsCollectionSyncState())
    val collectionSyncState: StateFlow<LyricsCollectionSyncState> = _collectionSyncState.asStateFlow()

    @Volatile
    private var cacheLoaded = false
    private var collectionSyncJob: Job? = null

    private suspend fun ensureLoaded() {
        if (cacheLoaded) return
        writeMutex.withLock {
            if (cacheLoaded) return
            withContext(Dispatchers.IO) {
                loadFromDiskLocked()
            }
            cacheLoaded = true
        }
    }

    fun getStateForTrack(trackId: Long): TrackLyricsUiState {
        return _lyricsMap.value[trackId] ?: TrackLyricsUiState.Idle
    }

    suspend fun getCachedLyrics(track: MediaItemEntity): CachedTrackLyrics? {
        ensureLoaded()
        val byId = inMemoryByTrackId[track.id]
        if (byId != null) return byId
        val meta = AudioMetadataExtractor.extract(track)
        return inMemoryBySignature[meta.signature]
    }

    suspend fun ensureLyricsForTrack(
        track: MediaItemEntity,
        durationHintMs: Long = 0L,
        forceRefresh: Boolean = false,
        priority: Boolean = true,
        allowAiFallback: Boolean = true
    ): TrackLyricsUiState {
        ensureLoaded()
        val meta = withContext(Dispatchers.IO) {
            AudioMetadataExtractor.extract(track, durationHintMs)
        }

        val existing = inMemoryByTrackId[track.id] ?: inMemoryBySignature[meta.signature]
        if (!forceRefresh && existing != null) {
            val sameMetadata = existing.trackSignature == meta.signature ||
                (existing.queryTitle.equals(meta.title, ignoreCase = true) &&
                    existing.queryArtist.equals(meta.artist, ignoreCase = true))
            // Only reuse NotFound cache if it was verified with the dual-approach v2 pipeline
            val freshNotFound = existing.notFound &&
                existing.sourceLabel.startsWith(PIPELINE_VERSION_TAG) &&
                (System.currentTimeMillis() - existing.fetchedAtMs) < NOT_FOUND_TTL_MS
            if (sameMetadata && (existing.hasLyricsText || freshNotFound)) {
                val resolvedState = toUiState(existing)
                updateTrackUiState(track.id, resolvedState)
                return resolvedState
            }
        }

        if (!forceRefresh) {
            inflightJobs[track.id]?.let { existingDeferred ->
                return existingDeferred.await()
            }
        }

        val deferred = CompletableDeferred<TrackLyricsUiState>()
        val previous = inflightJobs.putIfAbsent(track.id, deferred)
        if (previous != null) {
            if (!forceRefresh) {
                return previous.await()
            }
            // Wait briefly for existing job before forcing a refresh
            runCatching { previous.await() }
            inflightJobs[track.id] = deferred
        }

        try {
            updateTrackUiState(track.id, TrackLyricsUiState.Loading)

            // APPROACH 1A: Fast local extraction (sidecar .lrc or embedded ID3v2/MP4/FLAC/OGG tags)
            val localRecord = withContext(Dispatchers.IO) {
                AudioMetadataExtractor.extractLocalLyrics(track, meta)
            }
            if (localRecord != null && localRecord.hasAnyLyrics) {
                val ui = persistAndEmit(track.id, meta, localRecord, SOURCE_LOCAL_METADATA)
                deferred.complete(ui)
                return ui
            }

            // APPROACH 1B: Metadata search on LRCLIB (priority bypasses bulk sync delay)
            val remoteResult = withContext(Dispatchers.IO) {
                apiClient.fetchLyrics(meta, priority = priority)
            }
            if (remoteResult is LrcLibFetchResult.Found && remoteResult.record.hasAnyLyrics) {
                val ui = persistAndEmit(track.id, meta, remoteResult.record, SOURCE_LRCLIB)
                deferred.complete(ui)
                return ui
            }

            // APPROACH 2: AI Direct Audio Vocal Transcription & LRC generation (when local + LRCLIB miss)
            if (allowAiFallback) {
                val aiRecord = withContext(Dispatchers.IO) {
                    runCatching { aiLyricsGenerator(track, meta) }.getOrNull()
                }
                if (aiRecord != null && aiRecord.hasAnyLyrics) {
                    val ui = persistAndEmit(track.id, meta, aiRecord, SOURCE_AI_AUDIO)
                    deferred.complete(ui)
                    return ui
                }
                if (aiRecord != null && aiRecord.instrumental) {
                    val entry = CachedTrackLyrics(
                        trackId = track.id,
                        trackSignature = meta.signature,
                        queryTitle = meta.title,
                        queryArtist = meta.artist,
                        matchedTitle = aiRecord.trackName,
                        matchedArtist = aiRecord.artistName,
                        albumName = aiRecord.albumName,
                        durationSeconds = aiRecord.durationSeconds,
                        instrumental = true,
                        notFound = true,
                        fetchedAtMs = System.currentTimeMillis(),
                        sourceLabel = "$PIPELINE_VERSION_TAG:$SOURCE_AI_AUDIO"
                    )
                    saveEntry(entry)
                    val ui = TrackLyricsUiState.Unavailable("Trek instrumental (tanpa vokal lirik)")
                    updateTrackUiState(track.id, ui)
                    deferred.complete(ui)
                    return ui
                }
            }

            // Handle final miss / error without discarding pre-existing offline lyrics
            val finalUi = when (remoteResult) {
                is LrcLibFetchResult.NotFound -> {
                    if (allowAiFallback) {
                        val entry = CachedTrackLyrics(
                            trackId = track.id,
                            trackSignature = meta.signature,
                            queryTitle = meta.title,
                            queryArtist = meta.artist,
                            notFound = true,
                            fetchedAtMs = System.currentTimeMillis(),
                            sourceLabel = PIPELINE_VERSION_TAG
                        )
                        saveEntry(entry)
                    } else if (!allowAiFallback && existing == null) {
                        val entry = CachedTrackLyrics(
                            trackId = track.id,
                            trackSignature = meta.signature,
                            queryTitle = meta.title,
                            queryArtist = meta.artist,
                            notFound = true,
                            fetchedAtMs = System.currentTimeMillis(),
                            sourceLabel = SOURCE_BULK_PENDING
                        )
                        saveEntry(entry)
                    }
                    TrackLyricsUiState.Unavailable()
                }
                else -> {
                    existing?.takeIf { it.hasLyricsText }?.let(::toUiState)
                        ?: TrackLyricsUiState.Unavailable()
                }
            }
            updateTrackUiState(track.id, finalUi)
            deferred.complete(finalUi)
            return finalUi
        } catch (t: Throwable) {
            val fallback = existing?.takeIf { it.hasLyricsText }?.let(::toUiState)
                ?: TrackLyricsUiState.Unavailable()
            updateTrackUiState(track.id, fallback)
            deferred.complete(fallback)
            return fallback
        } finally {
            inflightJobs.remove(track.id, deferred)
        }
    }

    private suspend fun persistAndEmit(
        trackId: Long,
        meta: ResolvedTrackMetadata,
        record: LrcLibRecord,
        source: String
    ): TrackLyricsUiState {
        val entry = CachedTrackLyrics(
            trackId = trackId,
            trackSignature = meta.signature,
            queryTitle = meta.title,
            queryArtist = meta.artist,
            matchedTitle = record.trackName,
            matchedArtist = record.artistName,
            albumName = record.albumName,
            durationSeconds = record.durationSeconds,
            syncedLyrics = record.syncedLyrics,
            plainLyrics = record.plainLyrics,
            instrumental = record.instrumental,
            notFound = false,
            fetchedAtMs = System.currentTimeMillis(),
            sourceLabel = "$PIPELINE_VERSION_TAG:$source"
        )
        saveEntry(entry)
        val ui = toUiState(entry)
        updateTrackUiState(trackId, ui)
        return ui
    }

    fun triggerCollectionSync(
        tracks: List<MediaItemEntity>,
        forceRefreshNotFound: Boolean = false
    ) {
        if (tracks.isEmpty()) return
        if (_collectionSyncState.value.isSyncing && !forceRefreshNotFound) return
        collectionSyncJob?.cancel()
        collectionSyncJob = scope.launch {
            syncCollectionSuspend(tracks, forceRefreshNotFound)
        }
    }

    suspend fun syncCollectionSuspend(
        tracks: List<MediaItemEntity>,
        forceRefreshNotFound: Boolean = false
    ): LyricsCollectionSyncState {
        ensureLoaded()
        if (tracks.isEmpty()) {
            val empty = LyricsCollectionSyncState()
            _collectionSyncState.value = empty
            return empty
        }

        val pending = tracks.filter { track ->
            val cached = inMemoryByTrackId[track.id]
            when {
                cached == null -> true
                cached.hasLyricsText -> false
                forceRefreshNotFound -> true
                else -> (System.currentTimeMillis() - cached.fetchedAtMs) >= NOT_FOUND_TTL_MS
            }
        }

        val alreadyFound = tracks.count { track -> inMemoryByTrackId[track.id]?.hasLyricsText == true }
        if (pending.isEmpty()) {
            val done = LyricsCollectionSyncState(
                isSyncing = false,
                completed = tracks.size,
                total = tracks.size,
                foundCount = alreadyFound
            )
            _collectionSyncState.value = done
            return done
        }

        var completed = tracks.size - pending.size
        var foundCount = alreadyFound
        _collectionSyncState.value = LyricsCollectionSyncState(
            isSyncing = true,
            completed = completed,
            total = tracks.size,
            foundCount = foundCount,
            currentTrackTitle = pending.first().title
        )

        pending.forEachIndexed { idx, track ->
            _collectionSyncState.value = LyricsCollectionSyncState(
                isSyncing = true,
                completed = completed,
                total = tracks.size,
                foundCount = foundCount,
                currentTrackTitle = track.title
            )
            val uiState = ensureLyricsForTrack(
                track = track,
                forceRefresh = forceRefreshNotFound,
                priority = false,
                allowAiFallback = false
            )
            if (uiState is TrackLyricsUiState.Available) {
                foundCount++
            }
            completed++
            _collectionSyncState.value = LyricsCollectionSyncState(
                isSyncing = idx < pending.lastIndex,
                completed = completed,
                total = tracks.size,
                foundCount = foundCount,
                currentTrackTitle = track.title
            )
            if (idx < pending.lastIndex) {
                delay(COLLECTION_SYNC_THROTTLE_MS)
            }
        }

        val finished = LyricsCollectionSyncState(
            isSyncing = false,
            completed = tracks.size,
            total = tracks.size,
            foundCount = foundCount
        )
        _collectionSyncState.value = finished
        return finished
    }

    private fun toUiState(entry: CachedTrackLyrics): TrackLyricsUiState {
        if (entry.instrumental && !entry.hasLyricsText) {
            return TrackLyricsUiState.Unavailable("Trek instrumental (tanpa vokal lirik)")
        }
        if (!entry.hasLyricsText) return TrackLyricsUiState.Unavailable()
        val parsed = LrcParser.parse(entry.syncedLyrics, entry.plainLyrics)
        return if (parsed.isEmpty) {
            TrackLyricsUiState.Unavailable()
        } else {
            TrackLyricsUiState.Available(entry = entry, parsed = parsed)
        }
    }

    private fun updateTrackUiState(trackId: Long, uiState: TrackLyricsUiState) {
        val next = _lyricsMap.value.toMutableMap()
        next[trackId] = uiState
        _lyricsMap.value = next
    }

    private suspend fun saveEntry(entry: CachedTrackLyrics) {
        writeMutex.withLock {
            inMemoryByTrackId[entry.trackId] = entry
            if (entry.trackSignature.isNotBlank()) {
                inMemoryBySignature[entry.trackSignature] = entry
            }
            withContext(Dispatchers.IO) {
                persistToDiskLocked()
            }
        }
    }

    private fun loadFromDiskLocked() {
        if (!cacheFile.exists() || cacheFile.length() <= 0L) return
        val raw = runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (raw.isBlank()) return
        val loadedUi = HashMap<Long, TrackLyricsUiState>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val entry = CachedTrackLyrics(
                    trackId = obj.optLong("trackId", 0L),
                    trackSignature = obj.optString("trackSignature", ""),
                    queryTitle = obj.optString("queryTitle", ""),
                    queryArtist = obj.optString("queryArtist", ""),
                    matchedTitle = obj.optString("matchedTitle", ""),
                    matchedArtist = obj.optString("matchedArtist", ""),
                    albumName = obj.optString("albumName", ""),
                    durationSeconds = obj.optInt("durationSeconds", 0),
                    syncedLyrics = obj.optString("syncedLyrics", ""),
                    plainLyrics = obj.optString("plainLyrics", ""),
                    instrumental = obj.optBoolean("instrumental", false),
                    notFound = obj.optBoolean("notFound", false),
                    fetchedAtMs = obj.optLong("fetchedAtMs", 0L),
                    sourceLabel = obj.optString("sourceLabel", "")
                )
                if (entry.trackId > 0L) {
                    inMemoryByTrackId[entry.trackId] = entry
                    loadedUi[entry.trackId] = toUiState(entry)
                }
                if (entry.trackSignature.isNotBlank()) {
                    inMemoryBySignature[entry.trackSignature] = entry
                }
            }
        }
        if (loadedUi.isNotEmpty()) {
            _lyricsMap.value = loadedUi
        }
    }

    private fun persistToDiskLocked() {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val arr = JSONArray()
            inMemoryByTrackId.values.forEach { entry ->
                arr.put(
                    JSONObject()
                        .put("trackId", entry.trackId)
                        .put("trackSignature", entry.trackSignature)
                        .put("queryTitle", entry.queryTitle)
                        .put("queryArtist", entry.queryArtist)
                        .put("matchedTitle", entry.matchedTitle)
                        .put("matchedArtist", entry.matchedArtist)
                        .put("albumName", entry.albumName)
                        .put("durationSeconds", entry.durationSeconds)
                        .put("syncedLyrics", entry.syncedLyrics)
                        .put("plainLyrics", entry.plainLyrics)
                        .put("instrumental", entry.instrumental)
                        .put("notFound", entry.notFound)
                        .put("fetchedAtMs", entry.fetchedAtMs)
                        .put("sourceLabel", entry.sourceLabel)
                )
            }
            val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (cacheFile.exists()) cacheFile.delete()
            tmp.renameTo(cacheFile)
        }
    }

    companion object {
        private const val CACHE_FILE_NAME = "persuari_lyrics_cache.json"
        private const val PIPELINE_VERSION_TAG = "v2"
        private const val SOURCE_LOCAL_METADATA = "Metadata File"
        private const val SOURCE_LRCLIB = "LRCLIB"
        private const val SOURCE_AI_AUDIO = "Analisis Audio AI"
        private const val SOURCE_BULK_PENDING = "bulk_pending"
        private const val NOT_FOUND_TTL_MS = 24L * 60L * 60L * 1000L
        private const val COLLECTION_SYNC_THROTTLE_MS = 350L

        @Volatile
        private var sharedInstance: PersuariLyricsRepository? = null

        fun getInstance(context: Context): PersuariLyricsRepository {
            return sharedInstance ?: synchronized(this) {
                sharedInstance ?: PersuariLyricsRepository(context.applicationContext).also {
                    sharedInstance = it
                }
            }
        }
    }
}
