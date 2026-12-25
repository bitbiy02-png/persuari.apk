package com.example.ai

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val LIVE_AUDIO_TAG = "LiveCallAudioEngine"

interface LiveCallAudioCallbacks {
    fun onMicCaptureStarted(timestampMs: Long)
    fun onCaptureChunkReady(pcm16kBytes: ByteArray)
    fun onLocalSpeechActivityChanged(isSpeaking: Boolean, timestampMs: Long)
    fun onInputAmplitudeChanged(amplitude: Float)
    fun onOutputAmplitudeChanged(amplitude: Float)
    fun onOutputPlaybackStarted(timestampMs: Long)
    fun onOutputPlaybackIdle()
    fun onAudioFocusInterrupted(paused: Boolean)
    fun onAudioResampled()
    fun onAudioDropoutDetected()
    fun onAudioEngineError(message: String)
}

/**
 * Low-latency full-duplex Android audio engine tailored for Gemini Live API:
 * - Input: 16kHz 16-bit PCM mono (20ms / 640-byte frames) using AudioRecord READ_BLOCKING,
 *   VOICE_COMMUNICATION -> MIC fallback, AEC/NS when available, and client-side speech boundary
 *   telemetry (while Gemini server-side VAD remains authoritative for turn detection).
 * - Output: 24kHz 16-bit PCM mono via AudioTrack MODE_STREAM (PERFORMANCE_MODE_LOW_LATENCY on API 26+)
 *   with tight bounded queue, linear sample-rate resampling if server emits non-24kHz PCM,
 *   and instant epoch-guarded barge-in flush.
 */
class LiveCallAudioEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val callbacks: LiveCallAudioCallbacks
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false

    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioTrack: AudioTrack? = null

    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var idleDebounceJob: Job? = null
    private var outputQueue: Channel<ByteArray>? = null

    private val running = AtomicBoolean(false)
    private val muted = AtomicBoolean(false)
    private val userPaused = AtomicBoolean(false)
    private val externallyPaused = AtomicBoolean(false)
    private val playbackFlushEpoch = AtomicLong(0L)
    private val playbackActive = AtomicBoolean(false)

    @Volatile
    private var outputVolume = LunariVoiceSettings.DEFAULT_VOLUME
    private var speakerEnabled = true
    private var lastInputRmsEmitMs = 0L
    private var lastOutputRmsEmitMs = 0L

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            AudioManager.AUDIOFOCUS_LOSS -> {
                externallyPaused.set(true)
                interruptOutputPlayback()
                callbacks.onInputAmplitudeChanged(0f)
                callbacks.onAudioFocusInterrupted(paused = true)
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (externallyPaused.getAndSet(false)) {
                    callbacks.onAudioFocusInterrupted(paused = false)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun start(speakerOn: Boolean): Boolean {
        if (running.get()) {
            setSpeakerphone(speakerOn)
            return true
        }
        speakerEnabled = speakerOn
        externallyPaused.set(false)
        userPaused.set(false)
        muted.set(false)

        if (!requestCallAudioFocus()) {
            Log.w(LIVE_AUDIO_TAG, "Audio focus not immediately granted; proceeding cautiously")
        }
        configureCommunicationAudioMode(speakerOn)

        val minRecordBuf = AudioRecord.getMinBufferSize(
            INPUT_SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val minTrackBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minRecordBuf <= 0 || minTrackBuf <= 0) {
            releaseAudioResources()
            callbacks.onAudioEngineError("Perangkat audio tidak mendukung format PCM 16kHz/24kHz.")
            return false
        }

        // Generous AudioTrack ring buffer eliminates OS/GC underrun crackles while MODE_STREAM starts immediately.
        val recordBufferBytes = maxOf(minRecordBuf, INPUT_FRAME_BYTES * 6)
        val trackBufferBytes = maxOf(minTrackBuf * 2, OUTPUT_TRACK_BUFFER_MIN_BYTES)

        return try {
            val record = createBestAudioRecord(recordBufferBytes)
            if (record == null) {
                releaseAudioResources()
                callbacks.onAudioEngineError("Gagal menginisialisasi mikrofon untuk Live Call.")
                return false
            }

            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = runCatching {
                    AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true }
                }.getOrNull()
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = runCatching {
                    NoiseSuppressor.create(record.audioSessionId)?.apply { enabled = true }
                }.getOrNull()
            }

            val track = createBestAudioTrack(trackBufferBytes)
            if (track == null) {
                record.release()
                releaseAudioResources()
                callbacks.onAudioEngineError("Gagal menginisialisasi speaker output Live Call.")
                return false
            }

            audioRecord = record
            audioTrack = track
            runCatching { track.setVolume(outputVolume) }
            // Unlimited per-turn queue prevents Gemini Live burst packets from being dropped mid-sentence;
            // barge-in flush still clears queued audio immediately in interruptOutputPlayback().
            val queue = Channel<ByteArray>(capacity = Channel.UNLIMITED)
            outputQueue = queue
            running.set(true)

            record.startRecording()
            callbacks.onMicCaptureStarted(SystemClock.elapsedRealtime())
            track.play()

            startCaptureLoop(record)
            startPlaybackLoop(track, queue)
            true
        } catch (e: SecurityException) {
            Log.e(LIVE_AUDIO_TAG, "Microphone permission missing during start", e)
            releaseAudioResources()
            callbacks.onAudioEngineError("Izin mikrofon diperlukan untuk Live Call.")
            false
        } catch (e: Exception) {
            Log.e(LIVE_AUDIO_TAG, "Failed to start LiveCallAudioEngine", e)
            releaseAudioResources()
            callbacks.onAudioEngineError("Gagal memulai sistem audio Live Call.")
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun createBestAudioRecord(bufferBytes: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            val rec = runCatching {
                AudioRecord.Builder()
                    .setAudioSource(source)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(INPUT_SAMPLE_RATE_HZ)
                            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .build()
            }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                return rec
            }
            runCatching { rec?.release() }
        }
        return null
    }

    private fun createBestAudioTrack(bufferBytes: Int): AudioTrack? {
        val usages = listOf(
            AudioAttributes.USAGE_VOICE_COMMUNICATION,
            AudioAttributes.USAGE_MEDIA
        )
        for (usage in usages) {
            val track = runCatching {
                val builder = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(usage)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(OUTPUT_SAMPLE_RATE_HZ)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                }
                builder.build()
            }.getOrNull()
            if (track != null && track.state == AudioTrack.STATE_INITIALIZED) {
                return track
            }
            runCatching { track?.release() }
        }
        return null
    }

    private fun startCaptureLoop(record: AudioRecord) {
        captureJob?.cancel()
        captureJob = scope.launch(Dispatchers.IO) {
            val frameBuffer = ByteArray(INPUT_FRAME_BYTES)
            var localSpeechActive = false
            var lastVoiceActiveMs = 0L

            while (isActive && running.get()) {
                val bytesRead = try {
                    record.read(frameBuffer, 0, frameBuffer.size, AudioRecord.READ_BLOCKING)
                } catch (e: Exception) {
                    if (running.get()) {
                        Log.w(LIVE_AUDIO_TAG, "AudioRecord read interrupted", e)
                    }
                    break
                }

                if (bytesRead > 0) {
                    if (muted.get() || userPaused.get() || externallyPaused.get()) {
                        emitInputAmplitudeThrottled(0f)
                        if (localSpeechActive) {
                            localSpeechActive = false
                            callbacks.onLocalSpeechActivityChanged(false, SystemClock.elapsedRealtime())
                        }
                        continue
                    }
                    val rms = computePcm16Rms(frameBuffer, bytesRead)
                    emitInputAmplitudeThrottled(rms)

                    val now = SystemClock.elapsedRealtime()
                    if (rms >= LOCAL_SPEECH_START_THRESHOLD) {
                        lastVoiceActiveMs = now
                        if (!localSpeechActive) {
                            localSpeechActive = true
                            callbacks.onLocalSpeechActivityChanged(true, now)
                        }
                    } else if (localSpeechActive && now - lastVoiceActiveMs >= LOCAL_SPEECH_HANGOVER_MS) {
                        localSpeechActive = false
                        callbacks.onLocalSpeechActivityChanged(false, now)
                    }

                    callbacks.onCaptureChunkReady(frameBuffer.copyOf(bytesRead))
                } else if (bytesRead < 0 && running.get()) {
                    Log.w(LIVE_AUDIO_TAG, "AudioRecord returned error code $bytesRead")
                }
            }
            callbacks.onInputAmplitudeChanged(0f)
        }
    }

    private fun startPlaybackLoop(track: AudioTrack, queue: Channel<ByteArray>) {
        playbackJob?.cancel()
        playbackJob = scope.launch(Dispatchers.IO) {
            while (isActive && running.get()) {
                val firstChunk = try {
                    queue.receive()
                } catch (_: CancellationException) {
                    break
                } catch (_: Exception) {
                    break
                }
                if (firstChunk.isEmpty() || !running.get() || userPaused.get() || externallyPaused.get()) {
                    continue
                }
                idleDebounceJob?.cancel()
                idleDebounceJob = null
                val startEpoch = playbackFlushEpoch.get()
                val isUtteranceStart = !playbackActive.get()

                val pcmChunk = collectCoalescedPcmChunk(
                    queue = queue,
                    firstChunk = firstChunk,
                    waitForInitialJitterCushion = isUtteranceStart,
                    startEpoch = startEpoch
                )
                if (pcmChunk.isEmpty() || !running.get() || userPaused.get() || externallyPaused.get() || startEpoch != playbackFlushEpoch.get()) {
                    continue
                }

                if (!playbackActive.getAndSet(true)) {
                    callbacks.onOutputPlaybackStarted(SystemClock.elapsedRealtime())
                }
                val rms = computePcm16Rms(pcmChunk, pcmChunk.size)
                emitOutputAmplitudeThrottled(rms)

                if (track.state == AudioTrack.STATE_INITIALIZED && track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    runCatching { track.play() }
                }

                var offset = 0
                while (offset < pcmChunk.size && running.get() && !userPaused.get() && !externallyPaused.get() && startEpoch == playbackFlushEpoch.get()) {
                    val written = runCatching {
                        track.write(pcmChunk, offset, pcmChunk.size - offset, AudioTrack.WRITE_BLOCKING)
                    }.getOrDefault(-1)
                    if (written <= 0) break
                    offset += written
                }

                if (queue.isEmpty) {
                    scheduleDebouncedPlaybackIdle(startEpoch)
                }
            }
            idleDebounceJob?.cancel()
            idleDebounceJob = null
            if (playbackActive.getAndSet(false)) {
                callbacks.onOutputAmplitudeChanged(0f)
                callbacks.onOutputPlaybackIdle()
            }
        }
    }

    private suspend fun collectCoalescedPcmChunk(
        queue: Channel<ByteArray>,
        firstChunk: ByteArray,
        waitForInitialJitterCushion: Boolean,
        startEpoch: Long
    ): ByteArray {
        val out = ByteArrayOutputStream(maxOf(firstChunk.size, INITIAL_PREBUFFER_BYTES))
        out.write(firstChunk)

        if (waitForInitialJitterCushion && out.size() < INITIAL_PREBUFFER_BYTES) {
            val deadlineMs = SystemClock.elapsedRealtime() + INITIAL_PREBUFFER_MAX_WAIT_MS
            while (
                out.size() < INITIAL_PREBUFFER_BYTES &&
                SystemClock.elapsedRealtime() < deadlineMs &&
                running.get() &&
                !userPaused.get() &&
                !externallyPaused.get() &&
                startEpoch == playbackFlushEpoch.get()
            ) {
                var drainedAny = false
                while (out.size() < MAX_COALESCED_WRITE_BYTES) {
                    val next = queue.tryReceive().getOrNull() ?: break
                    if (next.isNotEmpty()) {
                        out.write(next)
                        drainedAny = true
                    }
                }
                if (out.size() >= INITIAL_PREBUFFER_BYTES) break
                if (!drainedAny) {
                    delay(12L)
                }
            }
        }

        while (out.size() < MAX_COALESCED_WRITE_BYTES) {
            val next = queue.tryReceive().getOrNull() ?: break
            if (next.isNotEmpty()) {
                out.write(next)
            }
        }

        val raw = out.toByteArray()
        val evenSize = raw.size - (raw.size % 2)
        return if (evenSize == raw.size) raw else raw.copyOf(evenSize)
    }

    private fun scheduleDebouncedPlaybackIdle(expectedEpoch: Long) {
        idleDebounceJob?.cancel()
        idleDebounceJob = scope.launch {
            delay(OUTPUT_IDLE_DEBOUNCE_MS)
            if (!running.get() || expectedEpoch != playbackFlushEpoch.get()) return@launch
            if (outputQueue?.isEmpty != false && playbackActive.getAndSet(false)) {
                callbacks.onOutputAmplitudeChanged(0f)
                callbacks.onOutputPlaybackIdle()
            }
        }
    }

    fun enqueueOutputAudio(
        pcmBytes: ByteArray,
        sampleRateHz: Int = OUTPUT_SAMPLE_RATE_HZ
    ) {
        if (!running.get() || pcmBytes.isEmpty() || userPaused.get() || externallyPaused.get()) return
        idleDebounceJob?.cancel()
        idleDebounceJob = null
        val normalized24k = if (sampleRateHz != OUTPUT_SAMPLE_RATE_HZ && sampleRateHz in 8_000..96_000) {
            callbacks.onAudioResampled()
            resamplePcm16Mono(pcmBytes, sampleRateHz, OUTPUT_SAMPLE_RATE_HZ)
        } else {
            pcmBytes
        }
        val result = outputQueue?.trySend(normalized24k)
        if (result?.isFailure == true) {
            callbacks.onAudioDropoutDetected()
        }
    }

    fun setOutputVolume(volume: Float) {
        val safeVol = volume.coerceIn(LunariVoiceSettings.MIN_VOLUME, LunariVoiceSettings.MAX_VOLUME)
        outputVolume = safeVol
        runCatching {
            audioTrack?.let { track ->
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.setVolume(safeVol)
                }
            }
        }
    }

    /**
     * Immediately stops buffered model speech on user barge-in and returns flush latency in ms.
     */
    fun interruptOutputPlayback(): Long {
        val startNs = SystemClock.elapsedRealtimeNanos()
        idleDebounceJob?.cancel()
        idleDebounceJob = null
        playbackFlushEpoch.incrementAndGet()
        val queue = outputQueue
        while (queue != null && !queue.isEmpty) {
            if (queue.tryReceive().isFailure) break
        }
        runCatching {
            audioTrack?.let { track ->
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.pause()
                    track.flush()
                    if (running.get() && !userPaused.get() && !externallyPaused.get()) {
                        track.play()
                    }
                }
            }
        }
        playbackActive.set(false)
        callbacks.onOutputAmplitudeChanged(0f)
        callbacks.onOutputPlaybackIdle()
        return ((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L).coerceAtLeast(1L)
    }

    fun setMuted(isMuted: Boolean) {
        muted.set(isMuted)
        if (isMuted) {
            callbacks.onInputAmplitudeChanged(0f)
        }
    }

    fun setUserPaused(paused: Boolean) {
        userPaused.set(paused)
        if (paused) {
            interruptOutputPlayback()
            callbacks.onInputAmplitudeChanged(0f)
        } else if (running.get() && !externallyPaused.get()) {
            runCatching {
                audioTrack?.let { track ->
                    if (track.state == AudioTrack.STATE_INITIALIZED) {
                        track.play()
                    }
                }
            }
        }
    }

    fun setPausedByLifecycle(paused: Boolean) {
        externallyPaused.set(paused)
        if (paused) {
            interruptOutputPlayback()
            callbacks.onInputAmplitudeChanged(0f)
        } else if (running.get() && !userPaused.get()) {
            runCatching {
                audioTrack?.let { track ->
                    if (track.state == AudioTrack.STATE_INITIALIZED) {
                        track.play()
                    }
                }
            }
        }
    }

    fun setSpeakerphone(enabled: Boolean) {
        speakerEnabled = enabled
        configureCommunicationAudioMode(enabled)
    }

    fun stop() {
        if (!running.getAndSet(false) && audioRecord == null && audioTrack == null) {
            return
        }
        idleDebounceJob?.cancel()
        idleDebounceJob = null
        captureJob?.cancel()
        captureJob = null
        playbackJob?.cancel()
        playbackJob = null
        outputQueue?.close()
        outputQueue = null
        playbackActive.set(false)
        userPaused.set(false)
        callbacks.onInputAmplitudeChanged(0f)
        callbacks.onOutputAmplitudeChanged(0f)
        releaseAudioResources()
    }

    private fun releaseAudioResources() {
        runCatching {
            echoCanceler?.enabled = false
            echoCanceler?.release()
        }
        echoCanceler = null

        runCatching {
            noiseSuppressor?.enabled = false
            noiseSuppressor?.release()
        }
        noiseSuppressor = null

        runCatching {
            audioRecord?.let { rec ->
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
                rec.release()
            }
        }
        audioRecord = null

        runCatching {
            audioTrack?.let { track ->
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.pause()
                    track.flush()
                }
                track.release()
            }
        }
        audioTrack = null

        restoreAudioRoutingAndFocus()
    }

    private fun requestCallAudioFocus(): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        hasAudioFocus = granted
        return granted
    }

    private fun configureCommunicationAudioMode(speakerOn: Boolean) {
        runCatching {
            if (audioManager.mode != AudioManager.MODE_IN_COMMUNICATION) {
                previousAudioMode = audioManager.mode
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speakerOn) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = audioManager.availableCommunicationDevices.firstOrNull { it.type == targetType }
                if (device != null) {
                    audioManager.setCommunicationDevice(device)
                } else if (!speakerOn) {
                    audioManager.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = speakerOn
            }
        }
    }

    private fun restoreAudioRoutingAndFocus() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = false
            }
            audioManager.mode = previousAudioMode
        }
        if (hasAudioFocus) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.abandonAudioFocus(audioFocusListener)
                }
            }
            hasAudioFocus = false
            focusRequest = null
        }
    }

    private fun emitInputAmplitudeThrottled(level: Float) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastInputRmsEmitMs >= 55L || level == 0f) {
            lastInputRmsEmitMs = now
            callbacks.onInputAmplitudeChanged(level)
        }
    }

    private fun emitOutputAmplitudeThrottled(level: Float) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastOutputRmsEmitMs >= 55L || level == 0f) {
            lastOutputRmsEmitMs = now
            callbacks.onOutputAmplitudeChanged(level)
        }
    }

    companion object {
        const val INPUT_SAMPLE_RATE_HZ = 16_000
        const val OUTPUT_SAMPLE_RATE_HZ = 24_000
        const val INPUT_FRAME_BYTES = 640 // 20ms @ 16kHz 16-bit mono PCM
        const val OUTPUT_QUEUE_CAPACITY = Channel.UNLIMITED
        const val OUTPUT_TRACK_BUFFER_MIN_BYTES = 16_384 // ~341ms @ 24kHz 16-bit mono PCM
        const val INITIAL_PREBUFFER_BYTES = 4_800 // ~100ms initial jitter cushion
        const val INITIAL_PREBUFFER_MAX_WAIT_MS = 90L
        const val MAX_COALESCED_WRITE_BYTES = 8_192 // ~170ms contiguous write window
        const val OUTPUT_IDLE_DEBOUNCE_MS = 380L
        private const val LOCAL_SPEECH_START_THRESHOLD = 0.095f
        private const val LOCAL_SPEECH_HANGOVER_MS = 520L
        private val MIME_RATE_REGEX = Regex("rate=(\\d{4,6})", RegexOption.IGNORE_CASE)

        fun parsePcmSampleRateHz(
            mimeType: String?,
            defaultRateHz: Int = OUTPUT_SAMPLE_RATE_HZ
        ): Int {
            if (mimeType.isNullOrBlank()) return defaultRateHz
            val match = MIME_RATE_REGEX.find(mimeType) ?: return defaultRateHz
            val parsed = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return defaultRateHz
            return if (parsed in 8_000..96_000) parsed else defaultRateHz
        }

        /**
         * Performs real linear-interpolation resampling on 16-bit little-endian mono PCM data.
         */
        fun resamplePcm16Mono(
            pcmBytes: ByteArray,
            srcRateHz: Int,
            dstRateHz: Int
        ): ByteArray {
            val alignedLen = pcmBytes.size - (pcmBytes.size % 2)
            if (alignedLen < 2 || srcRateHz <= 0 || dstRateHz <= 0 || srcRateHz == dstRateHz) {
                return if (alignedLen == pcmBytes.size) pcmBytes else pcmBytes.copyOf(alignedLen)
            }
            val srcSamples = alignedLen / 2
            val dstSamples = ((srcSamples.toDouble() * dstRateHz) / srcRateHz).roundToInt().coerceAtLeast(1)
            val out = ByteArray(dstSamples * 2)

            fun readSample(index: Int): Int {
                val safeIdx = index.coerceIn(0, srcSamples - 1)
                val base = safeIdx * 2
                val lo = pcmBytes[base].toInt() and 0xFF
                val hi = pcmBytes[base + 1].toInt()
                return (hi shl 8) or lo
            }

            val ratio = srcRateHz.toDouble() / dstRateHz.toDouble()
            for (i in 0 until dstSamples) {
                val srcPos = i * ratio
                val idx0 = srcPos.toInt().coerceIn(0, srcSamples - 1)
                val idx1 = (idx0 + 1).coerceIn(0, srcSamples - 1)
                val frac = srcPos - idx0
                val s0 = readSample(idx0)
                val s1 = readSample(idx1)
                val interpolated = (s0 + (s1 - s0) * frac).roundToInt().coerceIn(-32768, 32767)
                val outPos = i * 2
                out[outPos] = (interpolated and 0xFF).toByte()
                out[outPos + 1] = ((interpolated shr 8) and 0xFF).toByte()
            }
            return out
        }

        fun computePcm16Rms(pcmBytes: ByteArray, length: Int = pcmBytes.size): Float {
            val safeLen = minOf(length, pcmBytes.size) - (minOf(length, pcmBytes.size) % 2)
            if (safeLen <= 0) return 0f
            var sumSq = 0.0
            var sampleCount = 0
            var i = 0
            while (i < safeLen) {
                val lo = pcmBytes[i].toInt() and 0xFF
                val hi = pcmBytes[i + 1].toInt()
                val sample = (hi shl 8) or lo
                val norm = sample / 32768.0
                sumSq += norm * norm
                sampleCount++
                i += 2
            }
            if (sampleCount == 0) return 0f
            val rms = sqrt(sumSq / sampleCount).toFloat()
            return (rms * 3.4f).coerceIn(0f, 1f)
        }
    }
}
