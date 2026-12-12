package com.example.ai

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

private const val VOICE_TAG = "AiVoiceController"

interface AiVoiceCallbacks {
    fun onListeningStateChanged(isListening: Boolean, isFallbackRecording: Boolean, statusText: String?)
    fun onRmsChanged(normalizedLevel: Float)
    fun onPartialTranscript(text: String)
    fun onFinalTranscript(text: String)
    fun onRecordedAudioReady(bytes: ByteArray, mimeType: String)
    fun onMicError(message: String)
    fun onTtsStateChanged(isSpeaking: Boolean, isPaused: Boolean, messageId: String?)
    fun onTtsMouthPulse(amplitude: Float)
}

/**
 * Hybrid Lunari speech controller:
 * - Primary cloud voice: Gemini 3.8 Flash-Lite TTS streaming 24 kHz 16-bit PCM -> AudioTrack MODE_STREAM
 *   with immediate first-chunk playback, shared prebuilt Voice identity, and real PCM RMS mouth animation.
 * - Automatic offline / low-level fallback: Android TextToSpeech tuned with matching rate, warm pitch,
 *   best local male voice, and volume Bundle parameter.
 */
class AiVoiceController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val callbacks: AiVoiceCallbacks,
    private val streamGeminiTts: ((String, AiSpeechLanguage, LunariVoiceSettings) -> Flow<Pair<String, ByteArray>>)? = null
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaRecorder: MediaRecorder? = null
    private var fallbackAudioFile: File? = null
    private var fallbackAmplitudeJob: Job? = null
    private var isListeningActive = false
    private var isRecordingFallback = false

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeakText: String? = null
    private var pendingSpeakMessageId: String? = null
    private var pendingSpeakLang: AiSpeechLanguage = AiSpeechLanguage.INDONESIAN

    private var lastUtteranceText: String? = null
    private var lastUtteranceMessageId: String? = null
    private var lastUtteranceLanguage: AiSpeechLanguage = AiSpeechLanguage.INDONESIAN
    private var lastSpokenCharOffset: Int = 0
    private var currentUtteranceBaseOffset: Int = 0
    private var isPaused = false

    @Volatile
    private var currentVoiceSettings: LunariVoiceSettings = LunariVoiceSettings()
    private var streamingTtsJob: Job? = null
    @Volatile
    private var streamingAudioTrack: AudioTrack? = null
    @Volatile
    private var isStreamingPlaying = false

    private var lastRmsEmitMs = 0L
    private var lastEmittedRms = -1f
    private var lastTtsMouthEmitMs = 0L
    private var ttsInitRequested = false
    private var androidTtsStartMs = 0L
    private var androidTtsEngineLabel = "Android TTS Fallback"

    fun warmUpTts() {
        ensureTtsInitialized()
    }

    fun updateVoiceSettings(settings: LunariVoiceSettings) {
        val safe = settings.clamped()
        currentVoiceSettings = safe
        runCatching {
            streamingAudioTrack?.let { track ->
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.setVolume(safe.volume)
                }
            }
        }
        runCatching {
            tts?.setSpeechRate(safe.speakingSpeed * LunariVoiceProfile.TTS_SPEECH_RATE)
            tts?.setPitch(LunariVoiceProfile.TTS_PITCH_MULTIPLIER)
        }
    }

    private fun ensureTtsInitialized() {
        if (ttsInitRequested || ttsReady) return
        ttsInitRequested = true
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    val settings = currentVoiceSettings
                    tts?.setSpeechRate(settings.speakingSpeed * LunariVoiceProfile.TTS_SPEECH_RATE)
                    tts?.setPitch(LunariVoiceProfile.TTS_PITCH_MULTIPLIER)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            val ttfa = if (androidTtsStartMs > 0L) {
                                (SystemClock.elapsedRealtime() - androidTtsStartMs).coerceAtLeast(1L)
                            } else 1L
                            mainHandler.post {
                                isPaused = false
                                callbacks.onTtsStateChanged(
                                    isSpeaking = true,
                                    isPaused = false,
                                    messageId = lastUtteranceMessageId
                                )
                                callbacks.onTtsMouthPulse(0.45f)
                            }
                            LunariPerformanceMonitor.recordTtsPlayback(
                                ttfaMs = ttfa,
                                totalDurationMs = ttfa,
                                usedGeminiStreaming = false,
                                engineLabel = androidTtsEngineLabel
                            )
                        }

                        override fun onRangeStart(
                            utteranceId: String?,
                            start: Int,
                            end: Int,
                            frame: Int
                        ) {
                            lastSpokenCharOffset = (currentUtteranceBaseOffset + start)
                                .coerceAtMost((lastUtteranceText?.length ?: 0))
                            val spanLen = (end - start).coerceIn(1, 14)
                            val realWordPulse = (0.30f + spanLen * 0.045f).coerceIn(0.28f, 0.92f)
                            mainHandler.post {
                                if (!isPaused) {
                                    emitTtsMouthThrottled(realWordPulse)
                                }
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post {
                                callbacks.onTtsMouthPulse(0f)
                                if (!isPaused) {
                                    lastSpokenCharOffset = 0
                                    callbacks.onTtsStateChanged(
                                        isSpeaking = false,
                                        isPaused = false,
                                        messageId = null
                                    )
                                }
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post {
                                callbacks.onTtsMouthPulse(0f)
                                callbacks.onTtsStateChanged(false, false, null)
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post {
                                callbacks.onTtsMouthPulse(0f)
                                callbacks.onTtsStateChanged(false, false, null)
                            }
                        }
                    })

                    val queuedText = pendingSpeakText
                    val queuedId = pendingSpeakMessageId
                    val queuedLang = pendingSpeakLang
                    if (!queuedText.isNullOrBlank()) {
                        pendingSpeakText = null
                        pendingSpeakMessageId = null
                        speakWithAndroidTts(queuedText, queuedId, queuedLang, 0, currentVoiceSettings)
                    }
                } else {
                    ttsInitRequested = false
                    Log.w(VOICE_TAG, "TextToSpeech init failed with status=$status")
                }
            }
        } catch (e: Exception) {
            ttsInitRequested = false
            Log.e(VOICE_TAG, "Unable to initialize TextToSpeech", e)
        }
    }

    fun isSpeechRecognitionSupported(): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

    fun startListening(language: AiSpeechLanguage) {
        stopSpeaking(clearResumeState = false)
        if (isListeningActive) {
            stopListening()
            return
        }

        if (isSpeechRecognitionSupported()) {
            startSystemSpeechRecognizer(language)
        } else {
            startFallbackAudioRecorder()
        }
    }

    private fun startSystemSpeechRecognizer(language: AiSpeechLanguage) {
        mainHandler.post {
            try {
                speechRecognizer?.destroy()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListeningActive = true
                        callbacks.onListeningStateChanged(
                            isListening = true,
                            isFallbackRecording = false,
                            statusText = "Silakan bicara (${language.displayLabel})..."
                        )
                    }

                    override fun onBeginningOfSpeech() {
                        callbacks.onListeningStateChanged(
                            isListening = true,
                            isFallbackRecording = false,
                            statusText = "Menangkap suaramu..."
                        )
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        emitThrottledRms(normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        callbacks.onListeningStateChanged(
                            isListening = true,
                            isFallbackRecording = false,
                            statusText = "Memproses ucapan..."
                        )
                    }

                    override fun onError(error: Int) {
                        isListeningActive = false
                        callbacks.onRmsChanged(0f)
                        callbacks.onListeningStateChanged(false, false, null)

                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Gagal membaca input audio mikrofon."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Izin mikrofon belum diberikan."
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Layanan pengenal suara butuh koneksi jaringan. Coba lagi atau ketik pesan."
                            SpeechRecognizer.ERROR_NO_MATCH ->
                                "Suara belum terdengar jelas. Ketuk mikrofon dan coba lagi."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                "Tidak ada suara terdeteksi. Coba bicara lebih dekat."
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                                "Pengenal suara sedang sibuk. Coba sesaat lagi."
                            else -> "Pengenal suara perangkat tidak merespons (kode $error)."
                        }
                        callbacks.onMicError(msg)
                    }

                    override fun onResults(results: Bundle?) {
                        isListeningActive = false
                        callbacks.onRmsChanged(0f)
                        callbacks.onListeningStateChanged(false, false, null)
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (text.isNotEmpty()) {
                            callbacks.onFinalTranscript(text)
                        } else {
                            callbacks.onMicError("Tidak ada teks yang terdeteksi dari suara.")
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val text = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (text.isNotEmpty()) {
                            callbacks.onPartialTranscript(text)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47Tag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.bcp47Tag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.w(VOICE_TAG, "SpeechRecognizer failed, falling back to audio recording", e)
                isListeningActive = false
                startFallbackAudioRecorder()
            }
        }
    }

    private fun startFallbackAudioRecorder() {
        try {
            val outFile = File(context.cacheDir, "pari_voice_${System.currentTimeMillis()}.m4a")
            fallbackAudioFile = outFile
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64000)
                setAudioSamplingRate(16000)
                setMaxDuration(30_000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            isListeningActive = true
            isRecordingFallback = true
            callbacks.onListeningStateChanged(
                isListening = true,
                isFallbackRecording = true,
                statusText = "Merekam suara... ketuk mic lagi untuk selesai"
            )
            fallbackAmplitudeJob?.cancel()
            fallbackAmplitudeJob = scope.launch(Dispatchers.Main) {
                while (isActive && isRecordingFallback) {
                    val amp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    emitThrottledRms((amp / 18000f).coerceIn(0.08f, 1f))
                    delay(90L)
                }
            }
        } catch (e: Exception) {
            Log.e(VOICE_TAG, "Fallback MediaRecorder start failed", e)
            cleanupRecorder()
            callbacks.onListeningStateChanged(false, false, null)
            callbacks.onMicError(
                "Mikrofon tidak tersedia di perangkat ini (${e.localizedMessage ?: "error"})."
            )
        }
    }

    fun stopListening() {
        if (!isListeningActive) return
        if (isRecordingFallback) {
            finishFallbackRecording()
            return
        }
        mainHandler.post {
            runCatching { speechRecognizer?.stopListening() }
            isListeningActive = false
            callbacks.onRmsChanged(0f)
            callbacks.onListeningStateChanged(false, false, null)
        }
    }

    fun cancelListening() {
        isListeningActive = false
        fallbackAmplitudeJob?.cancel()
        if (isRecordingFallback) {
            cleanupRecorder()
            fallbackAudioFile?.delete()
            fallbackAudioFile = null
            isRecordingFallback = false
        }
        mainHandler.post {
            runCatching { speechRecognizer?.cancel() }
        }
        callbacks.onRmsChanged(0f)
        callbacks.onListeningStateChanged(false, false, null)
    }

    private fun finishFallbackRecording() {
        fallbackAmplitudeJob?.cancel()
        isListeningActive = false
        isRecordingFallback = false
        callbacks.onRmsChanged(0f)
        val file = fallbackAudioFile
        try {
            mediaRecorder?.stop()
        } catch (e: Exception) {
            Log.w(VOICE_TAG, "MediaRecorder stop warning", e)
        }
        cleanupRecorder()
        callbacks.onListeningStateChanged(false, false, "Mengubah rekaman menjadi teks...")
        if (file != null && file.exists() && file.length() > 1024L) {
            val bytes = runCatching { file.readBytes() }.getOrNull()
            file.delete()
            fallbackAudioFile = null
            if (bytes != null && bytes.isNotEmpty()) {
                callbacks.onRecordedAudioReady(bytes, "audio/mp4")
                return
            }
        }
        file?.delete()
        fallbackAudioFile = null
        callbacks.onListeningStateChanged(false, false, null)
        callbacks.onMicError("Rekaman suara terlalu singkat. Coba tahan lebih lama.")
    }

    private fun cleanupRecorder() {
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
    }

    private fun emitThrottledRms(level: Float) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRmsEmitMs >= 65L || abs(level - lastEmittedRms) >= 0.08f) {
            lastRmsEmitMs = now
            lastEmittedRms = level
            callbacks.onRmsChanged(level)
        }
    }

    fun previewVoice(language: AiSpeechLanguage, settings: LunariVoiceSettings) {
        updateVoiceSettings(settings)
        val sample = if (language == AiSpeechLanguage.INDONESIAN) {
            "Halo! Aku Lunari. Tenang saja, ambil napas pelan—aku siap menemanimu hari ini."
        } else {
            "Hey there, I'm Lunari. Take a calm breath whenever you need—I'm right here with you."
        }
        speak(
            rawText = sample,
            messageId = "${PREVIEW_MESSAGE_PREFIX}${language.name}_${SystemClock.elapsedRealtime()}",
            language = language,
            fromCharOffset = 0,
            voiceSettingsOverride = settings
        )
    }

    fun speak(
        rawText: String,
        messageId: String?,
        language: AiSpeechLanguage,
        fromCharOffset: Int = 0,
        voiceSettingsOverride: LunariVoiceSettings? = null
    ) {
        val cleanText = sanitizeForSpeech(rawText)
        if (cleanText.isBlank()) return

        val engine = tts
        // Prevent duplicate playback when already speaking or queued for the exact same messageId
        if (messageId != null && messageId == lastUtteranceMessageId &&
            (isStreamingPlaying || engine?.isSpeaking == true || pendingSpeakMessageId == messageId) && !isPaused
        ) {
            return
        }

        stopStreamingPlaybackInternal(notifyState = false)
        runCatching { tts?.stop() }

        lastUtteranceText = cleanText
        lastUtteranceMessageId = messageId
        lastUtteranceLanguage = language
        isPaused = false

        val settings = (voiceSettingsOverride ?: currentVoiceSettings).clamped()
        val provider = streamGeminiTts
        if (provider != null && settings.preferGeminiStreamingTts && fromCharOffset == 0) {
            speakWithGeminiStreamingTts(
                cleanText = cleanText,
                messageId = messageId,
                language = language,
                settings = settings,
                provider = provider
            )
            return
        }

        speakWithAndroidTts(cleanText, messageId, language, fromCharOffset, settings)
    }

    private fun speakWithGeminiStreamingTts(
        cleanText: String,
        messageId: String?,
        language: AiSpeechLanguage,
        settings: LunariVoiceSettings,
        provider: (String, AiSpeechLanguage, LunariVoiceSettings) -> Flow<Pair<String, ByteArray>>
    ) {
        streamingTtsJob?.cancel()
        val startMs = SystemClock.elapsedRealtime()
        streamingTtsJob = scope.launch(Dispatchers.IO) {
            val track = createStreamingAudioTrack(settings)
            if (track == null) {
                mainHandler.post {
                    speakWithAndroidTts(cleanText, messageId, language, 0, settings)
                }
                return@launch
            }
            streamingAudioTrack = track
            var firstAudioAtMs = 0L
            var usedModel = AiCompanionRepository.PRIMARY_TTS_MODEL
            var playedChunks = 0

            try {
                provider(cleanText, language, settings).collect { (modelName, pcmChunk) ->
                    if (!isActive || pcmChunk.isEmpty()) return@collect
                    usedModel = modelName
                    if (playedChunks == 0) {
                        firstAudioAtMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                        isStreamingPlaying = true
                        track.play()
                        mainHandler.post {
                            if (isStreamingPlaying) {
                                callbacks.onTtsStateChanged(
                                    isSpeaking = true,
                                    isPaused = false,
                                    messageId = messageId
                                )
                            }
                        }
                    }
                    playedChunks++

                    val rms = LiveCallAudioEngine.computePcm16Rms(pcmChunk, pcmChunk.size)
                    emitTtsMouthThrottled(rms)

                    var offset = 0
                    while (offset < pcmChunk.size && isActive && isStreamingPlaying) {
                        val written = runCatching {
                            track.write(pcmChunk, offset, pcmChunk.size - offset)
                        }.getOrDefault(-1)
                        if (written <= 0) break
                        offset += written
                    }
                }

                if (playedChunks > 0 && isActive) {
                    val totalMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(firstAudioAtMs)
                    LunariPerformanceMonitor.recordTtsPlayback(
                        ttfaMs = firstAudioAtMs,
                        totalDurationMs = totalMs,
                        usedGeminiStreaming = true,
                        engineLabel = "Gemini TTS ($usedModel • ${settings.preset.geminiVoiceName})"
                    )
                    runCatching { track.stop() }
                    delay(220L)
                } else if (isActive && playedChunks == 0) {
                    mainHandler.post {
                        speakWithAndroidTts(cleanText, messageId, language, 0, settings)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(VOICE_TAG, "Gemini streaming TTS failed; falling back to Android TTS", e)
                if (playedChunks == 0 && isActive) {
                    mainHandler.post {
                        speakWithAndroidTts(cleanText, messageId, language, 0, settings)
                    }
                }
            } finally {
                val wasStreaming = isStreamingPlaying
                isStreamingPlaying = false
                releaseStreamingAudioTrack(track)
                if (streamingAudioTrack === track) {
                    streamingAudioTrack = null
                }
                if (wasStreaming && !isPaused) {
                    mainHandler.post {
                        callbacks.onTtsMouthPulse(0f)
                        callbacks.onTtsStateChanged(isSpeaking = false, isPaused = false, messageId = null)
                    }
                }
            }
        }
    }

    private fun createStreamingAudioTrack(settings: LunariVoiceSettings): AudioTrack? {
        val minBuf = runCatching {
            AudioTrack.getMinBufferSize(
                LiveCallAudioEngine.OUTPUT_SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
        }.getOrDefault(-1)
        if (minBuf <= 0) return null
        val trackBufferBytes = maxOf(minBuf * 2, 4096)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(LiveCallAudioEngine.OUTPUT_SAMPLE_RATE_HZ)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(trackBufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return null

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            runCatching { track.release() }
            return null
        }

        runCatching { track.setVolume(settings.volume) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && abs(settings.speakingSpeed - 1.0f) > 0.01f) {
            runCatching {
                track.playbackParams = track.playbackParams.setSpeed(settings.speakingSpeed)
            }
        }
        return track
    }

    private fun releaseStreamingAudioTrack(track: AudioTrack?) {
        track ?: return
        runCatching {
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.pause()
                track.flush()
            }
            track.release()
        }
    }

    private fun emitTtsMouthThrottled(rms: Float) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTtsMouthEmitMs >= 55L || rms == 0f) {
            lastTtsMouthEmitMs = now
            callbacks.onTtsMouthPulse(rms)
        }
    }

    private fun speakWithAndroidTts(
        cleanText: String,
        messageId: String?,
        language: AiSpeechLanguage,
        fromCharOffset: Int,
        settings: LunariVoiceSettings
    ) {
        val engine = tts
        if (!ttsReady || engine == null) {
            pendingSpeakText = cleanText
            pendingSpeakMessageId = messageId
            pendingSpeakLang = language
            ensureTtsInitialized()
            return
        }

        val resolvedLocale = resolveSpeechLocale(cleanText, language)
        val availability = engine.isLanguageAvailable(resolvedLocale)
        if (availability >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = resolvedLocale
        } else {
            engine.language = Locale.US
        }
        selectBestConversationalVoice(engine, engine.language ?: resolvedLocale)
        engine.setSpeechRate(settings.speakingSpeed * LunariVoiceProfile.TTS_SPEECH_RATE)
        engine.setPitch(LunariVoiceProfile.TTS_PITCH_MULTIPLIER)

        val safeOffset = fromCharOffset.coerceIn(0, (cleanText.length - 1).coerceAtLeast(0))
        currentUtteranceBaseOffset = safeOffset
        lastSpokenCharOffset = safeOffset
        isPaused = false
        androidTtsStartMs = SystemClock.elapsedRealtime()
        androidTtsEngineLabel = "Android TTS Fallback (${settings.preset.geminiVoiceName})"

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, settings.volume)
        }
        val textToSpeak = cleanText.substring(safeOffset)
        val utteranceId = "lunari_${UUID.randomUUID()}"
        engine.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    fun pauseSpeaking() {
        if (isStreamingPlaying || streamingTtsJob?.isActive == true) {
            isPaused = true
            stopStreamingPlaybackInternal(notifyState = false)
            callbacks.onTtsMouthPulse(0f)
            callbacks.onTtsStateChanged(
                isSpeaking = false,
                isPaused = true,
                messageId = lastUtteranceMessageId
            )
            return
        }
        val engine = tts ?: return
        if (engine.isSpeaking) {
            isPaused = true
            callbacks.onTtsMouthPulse(0f)
            engine.stop()
            callbacks.onTtsStateChanged(
                isSpeaking = false,
                isPaused = true,
                messageId = lastUtteranceMessageId
            )
        }
    }

    fun resumeOrToggleSpeaking(fallbackText: String? = null, fallbackMessageId: String? = null, language: AiSpeechLanguage) {
        if (isStreamingPlaying || streamingTtsJob?.isActive == true) {
            pauseSpeaking()
            return
        }
        val engine = tts
        if (engine != null && engine.isSpeaking) {
            pauseSpeaking()
            return
        }
        if (isPaused && !lastUtteranceText.isNullOrBlank()) {
            speak(
                rawText = lastUtteranceText!!,
                messageId = lastUtteranceMessageId,
                language = lastUtteranceLanguage,
                fromCharOffset = lastSpokenCharOffset
            )
            return
        }
        val text = fallbackText ?: lastUtteranceText ?: return
        speak(
            rawText = text,
            messageId = fallbackMessageId ?: lastUtteranceMessageId,
            language = language,
            fromCharOffset = 0
        )
    }

    fun stopSpeaking(clearResumeState: Boolean = true) {
        isPaused = false
        stopStreamingPlaybackInternal(notifyState = false)
        callbacks.onTtsMouthPulse(0f)
        runCatching { tts?.stop() }
        if (clearResumeState) {
            lastSpokenCharOffset = 0
            currentUtteranceBaseOffset = 0
        }
        callbacks.onTtsStateChanged(isSpeaking = false, isPaused = false, messageId = null)
    }

    private fun stopStreamingPlaybackInternal(notifyState: Boolean) {
        isStreamingPlaying = false
        streamingTtsJob?.cancel()
        streamingTtsJob = null
        val track = streamingAudioTrack
        streamingAudioTrack = null
        releaseStreamingAudioTrack(track)
        if (notifyState) {
            callbacks.onTtsMouthPulse(0f)
            callbacks.onTtsStateChanged(isSpeaking = false, isPaused = false, messageId = null)
        }
    }

    fun sanitizeForSpeech(text: String): String {
        return text
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("[*_`#~]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun selectBestConversationalVoice(engine: TextToSpeech, targetLocale: Locale) {
        runCatching {
            val voices = engine.voices ?: return
            val preferredMaleTokens = listOf("male", "ind", "id-id-x-idc", "id-id-x-idd", "iom", "iom-local", "en-us-x-tpd", "en-us-x-iol")
            val candidates = voices.filter { v ->
                v.locale.language.equals(targetLocale.language, ignoreCase = true)
            }
            val chosen = candidates.maxByOrNull { voice ->
                var score = 0
                val lowerName = voice.name.lowercase()
                if (!voice.isNetworkConnectionRequired) score += 10
                if (voice.quality >= android.speech.tts.Voice.QUALITY_HIGH) score += 8
                if (preferredMaleTokens.any { it in lowerName }) score += 15
                if ("female" in lowerName) score -= 6
                score
            }
            if (chosen != null) {
                engine.voice = chosen
            }
        }
    }

    private fun resolveSpeechLocale(text: String, preferred: AiSpeechLanguage): Locale {
        if (preferred == AiSpeechLanguage.ENGLISH) return Locale.US
        val lower = text.lowercase()
        val englishSignals = listOf(" the ", " and ", " your ", " you ", " is ", " are ", " task ", " hello ")
        val indoSignals = listOf(" yang ", " dan ", " kamu ", " untuk ", " saya ", " aku ", " tugas ", " jurnal ", " halo ")
        val enScore = englishSignals.count { it in lower }
        val idScore = indoSignals.count { it in lower }
        return if (enScore > idScore + 1) Locale.US else Locale.forLanguageTag("id-ID")
    }

    fun release() {
        cancelListening()
        stopSpeaking()
        pendingSpeakText = null
        pendingSpeakMessageId = null
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
        ttsInitRequested = false
    }

    companion object {
        const val PREVIEW_MESSAGE_PREFIX = "__voice_preview__"
    }
}
