package com.example.ai

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates Gemini Live real-time audio calling (LunariLiveCallRepository + LiveCallAudioEngine)
 * including persistent session lifecycle, setupComplete TX gating, barge-in synchronization,
 * server-authoritative VAD with low-overhead local telemetry, and floating bubble controls.
 */
class LunariLiveCallCoordinator(
    private val context: Context,
    private val scope: CoroutineScope,
    private val getLanguage: () -> AiSpeechLanguage,
    private val getConversationContextSnippet: () -> String,
    private val getSharedPageContext: () -> SharedPageContext?,
    private val getToolBridge: () -> AiUniverseToolBridge,
    private val getVoiceSettings: () -> LunariVoiceSettings = { LunariVoiceSettings() },
    private val onBeforeStartCall: () -> Unit,
    private val onTranscriptsFinalized: (List<LiveTranscriptLine>) -> Unit
) {
    private val repository = LunariLiveCallRepository()
    private val _uiState = MutableStateFlow(LiveCallUiState())
    val uiState: StateFlow<LiveCallUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var connectJob: Job? = null
    private var happyBurstJob: Job? = null
    private var interruptedSettleJob: Job? = null
    private var captureSenderJob: Job? = null
    private var captureQueue: Channel<ByteArray>? = null

    private val inputPacketsAtomic = AtomicLong(0L)
    private val outputChunksAtomic = AtomicLong(0L)
    private val resampledChunksAtomic = AtomicLong(0L)

    @Volatile
    private var lastMetricsSyncMs: Long = 0L

    @Volatile
    private var callStartElapsedMs: Long = 0L

    private val turnLock = Any()
    private var firstCallAudioMeasured = false
    private var currentTurnCounter = 0
    private var turnMicCaptureStartedMs = 0L
    private var turnAudioTxStartedMs = 0L
    private var turnUserSpeechEndedMs = 0L
    private var turnFirstServerResponseMs = 0L
    private var turnFirstAudioChunkReceivedMs = 0L
    private var turnFirstAudioPlaybackStartedMs = 0L
    private var turnResponseCompletedMs = 0L
    private var turnAudioReceived = false

    private val audioEngine = LiveCallAudioEngine(
        context = context,
        scope = scope,
        callbacks = object : LiveCallAudioCallbacks {
            override fun onMicCaptureStarted(timestampMs: Long) {
                synchronized(turnLock) {
                    resetTurnLocked(micStartedMs = timestampMs, incrementTurn = true)
                }
            }

            override fun onCaptureChunkReady(pcm16kBytes: ByteArray) {
                if (pcm16kBytes.isEmpty()) return
                // Gate microphone transmission on WebSocket handshake + setupComplete readiness
                // so early frames aren't queued into a closed socket or counted as audio dropouts.
                if (!repository.isSessionReady()) return
                captureQueue?.trySend(pcm16kBytes)
            }

            override fun onLocalSpeechActivityChanged(isSpeaking: Boolean, timestampMs: Long) {
                if (isSpeaking) {
                    synchronized(turnLock) {
                        if (currentTurnCounter == 0 || turnResponseCompletedMs > 0L) {
                            resetTurnLocked(micStartedMs = timestampMs, incrementTurn = true)
                        } else if (turnMicCaptureStartedMs == 0L) {
                            turnMicCaptureStartedMs = timestampMs
                        }
                    }
                    _uiState.update { cur ->
                        if (!cur.isCallActive || cur.isPaused || cur.isMuted) cur
                        else if (cur.avatarState == LiveAvatarState.THINKING || cur.avatarState == LiveAvatarState.HAPPY) {
                            cur.copy(
                                avatarState = LiveAvatarState.LISTENING,
                                statusBannerText = "Mendengarkan..."
                            )
                        } else cur
                    }
                } else {
                    val snapshot = synchronized(turnLock) {
                        if (turnUserSpeechEndedMs == 0L && !turnAudioReceived) {
                            turnUserSpeechEndedMs = timestampMs
                            snapshotTurnLocked()
                        } else null
                    }
                    if (snapshot != null) {
                        LunariPerformanceMonitor.recordLiveTurnTimestamps(snapshot)
                        _uiState.update { cur ->
                            if (!cur.isCallActive || cur.isPaused || cur.isMuted) cur
                            else if (cur.avatarState == LiveAvatarState.LISTENING) {
                                cur.copy(
                                    avatarState = LiveAvatarState.THINKING,
                                    statusBannerText = "Lunari sedang memproses..."
                                )
                            } else cur
                        }
                    }
                }
            }

            override fun onInputAmplitudeChanged(amplitude: Float) {
                _uiState.update { it.copy(inputAmplitude = amplitude) }
            }

            override fun onOutputAmplitudeChanged(amplitude: Float) {
                _uiState.update { it.copy(outputAmplitude = amplitude) }
            }

            override fun onOutputPlaybackStarted(timestampMs: Long) {
                interruptedSettleJob?.cancel()
                val snap: LiveTurnTimestamps
                var callFirstAudioMs = 0L
                synchronized(turnLock) {
                    if (turnFirstAudioPlaybackStartedMs == 0L) {
                        turnFirstAudioPlaybackStartedMs = timestampMs
                    }
                    if (!firstCallAudioMeasured && callStartElapsedMs > 0L) {
                        firstCallAudioMeasured = true
                        callFirstAudioMs = (timestampMs - callStartElapsedMs).coerceAtLeast(1L)
                    }
                    snap = snapshotTurnLocked()
                }
                if (snap.firstAudioPlaybackStartedMs > 0L) {
                    LunariPerformanceMonitor.recordLiveTurnTimestamps(snap)
                }
                _uiState.update { cur ->
                    if (!cur.isCallActive || cur.isPaused) cur
                    else {
                        val updatedFirstCallAudio = if (callFirstAudioMs > 0L) {
                            callFirstAudioMs
                        } else {
                            cur.metrics.firstAudioResponseMs
                        }
                        cur.copy(
                            avatarState = LiveAvatarState.SPEAKING,
                            statusBannerText = "Lunari berbicara...",
                            metrics = cur.metrics.copy(
                                firstAudioResponseMs = updatedFirstCallAudio,
                                lastTurnTtfaMs = if (snap.ttfaMs > 0L) snap.ttfaMs else cur.metrics.lastTurnTtfaMs,
                                lastAudioProcessingDurationMs = if (snap.audioProcessingDurationMs > 0L) {
                                    snap.audioProcessingDurationMs
                                } else cur.metrics.lastAudioProcessingDurationMs,
                                outputAudioChunksPlayed = outputChunksAtomic.get()
                            )
                        )
                    }
                }
            }

            override fun onOutputPlaybackIdle() {
                _uiState.update { cur ->
                    if (!cur.isCallActive) cur
                    else if (cur.isPaused) cur.copy(
                        avatarState = LiveAvatarState.IDLE,
                        statusBannerText = "Panggilan dijeda"
                    )
                    else if (cur.avatarState == LiveAvatarState.INTERRUPTED ||
                        cur.avatarState == LiveAvatarState.RECONNECTING
                    ) cur
                    else cur.copy(
                        avatarState = LiveAvatarState.LISTENING,
                        statusBannerText = if (cur.isMuted) "Mikrofon dibisukan" else "Mendengarkan..."
                    )
                }
            }

            override fun onAudioFocusInterrupted(paused: Boolean) {
                _uiState.update { cur ->
                    val settings = getVoiceSettings().clamped()
                    cur.copy(
                        externalAudioPaused = paused,
                        detailHintText = if (paused) {
                            "Audio dijeda karena panggilan/aplikasi lain"
                        } else {
                            "${settings.preset.displayName} • ${settings.speedLabel}"
                        }
                    )
                }
            }

            override fun onAudioResampled() {
                resampledChunksAtomic.incrementAndGet()
                LunariPerformanceMonitor.recordAudioResampled()
            }

            override fun onAudioDropoutDetected() {
                LunariPerformanceMonitor.recordAudioDropout()
                _uiState.update { cur ->
                    cur.copy(
                        metrics = cur.metrics.copy(
                            audioDropoutsCount = cur.metrics.audioDropoutsCount + 1
                        )
                    )
                }
            }

            override fun onAudioEngineError(message: String) {
                LunariPerformanceMonitor.recordSessionError("audio_engine")
                _uiState.update { cur ->
                    cur.copy(
                        connectionState = LiveCallConnectionState.ERROR,
                        avatarState = LiveAvatarState.ERROR,
                        errorMessage = message,
                        statusBannerText = "Audio tidak tersedia"
                    )
                }
            }
        }
    )

    private fun resetTurnLocked(micStartedMs: Long, incrementTurn: Boolean) {
        if (incrementTurn) {
            currentTurnCounter++
        }
        turnMicCaptureStartedMs = micStartedMs
        turnAudioTxStartedMs = 0L
        turnUserSpeechEndedMs = 0L
        turnFirstServerResponseMs = 0L
        turnFirstAudioChunkReceivedMs = 0L
        turnFirstAudioPlaybackStartedMs = 0L
        turnResponseCompletedMs = 0L
        turnAudioReceived = false
    }

    private fun snapshotTurnLocked(interrupted: Boolean = false): LiveTurnTimestamps =
        LiveTurnTimestamps(
            turnId = currentTurnCounter,
            micCaptureStartedMs = turnMicCaptureStartedMs,
            audioTransmissionStartedMs = turnAudioTxStartedMs,
            userSpeechEndedMs = turnUserSpeechEndedMs,
            firstServerResponseMs = turnFirstServerResponseMs,
            firstAudioChunkReceivedMs = turnFirstAudioChunkReceivedMs,
            firstAudioPlaybackStartedMs = turnFirstAudioPlaybackStartedMs,
            responseCompletedMs = turnResponseCompletedMs,
            interrupted = interrupted
        )

    private fun startCaptureSender() {
        stopCaptureSender()
        val queue = Channel<ByteArray>(
            capacity = CAPTURE_QUEUE_CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
            onUndeliveredElement = {
                LunariPerformanceMonitor.recordAudioDropout()
            }
        )
        captureQueue = queue
        captureSenderJob = scope.launch(Dispatchers.IO) {
            try {
                for (pcmFrame in queue) {
                    if (!isActive) break
                    val sent = repository.sendRealtimeAudioChunk(pcmFrame)
                    if (sent) {
                        val txCount = inputPacketsAtomic.incrementAndGet()
                        val now = SystemClock.elapsedRealtime()
                        synchronized(turnLock) {
                            if (currentTurnCounter == 0 || turnResponseCompletedMs > 0L) {
                                resetTurnLocked(micStartedMs = now, incrementTurn = true)
                            }
                            if (turnAudioTxStartedMs == 0L) {
                                turnAudioTxStartedMs = now
                            }
                        }
                        if (now - lastMetricsSyncMs >= METRICS_SYNC_INTERVAL_MS) {
                            lastMetricsSyncMs = now
                            syncMetricsCountersToUi(txCount = txCount)
                        }
                    }
                }
            } catch (_: CancellationException) {
                // Normal teardown
            }
        }
    }

    private fun syncMetricsCountersToUi(
        txCount: Long = inputPacketsAtomic.get(),
        rxCount: Long = outputChunksAtomic.get(),
        resampledCount: Long = resampledChunksAtomic.get()
    ) {
        _uiState.update { cur ->
            cur.copy(
                metrics = cur.metrics.copy(
                    inputAudioPacketsSent = txCount,
                    outputAudioChunksPlayed = rxCount,
                    resampledChunksCount = resampledCount
                )
            )
        }
    }

    private fun stopCaptureSender() {
        captureSenderJob?.cancel()
        captureSenderJob = null
        captureQueue?.close()
        captureQueue = null
    }

    fun applyVoiceSettings(settings: LunariVoiceSettings) {
        val safe = settings.clamped()
        audioEngine.setOutputVolume(safe.volume)
        _uiState.update { cur ->
            val updatedHint = if (cur.externalAudioPaused) {
                cur.detailHintText
            } else {
                "${safe.preset.displayName} • ${safe.speedLabel}"
            }
            cur.copy(
                activeVoiceName = safe.preset.geminiVoiceName,
                detailHintText = updatedHint,
                metrics = cur.metrics.copy(voiceName = safe.preset.geminiVoiceName)
            )
        }
    }

    fun startOrRetryCall(preferFloatingBubble: Boolean = true) {
        onBeforeStartCall()
        connectJob?.cancel()
        timerJob?.cancel()
        happyBurstJob?.cancel()
        interruptedSettleJob?.cancel()
        stopCaptureSender()

        inputPacketsAtomic.set(0L)
        outputChunksAtomic.set(0L)
        resampledChunksAtomic.set(0L)
        lastMetricsSyncMs = 0L
        callStartElapsedMs = SystemClock.elapsedRealtime()
        synchronized(turnLock) {
            firstCallAudioMeasured = false
            currentTurnCounter = 0
            resetTurnLocked(micStartedMs = 0L, incrementTurn = false)
        }

        val activeSettings = getVoiceSettings().clamped()
        audioEngine.setOutputVolume(activeSettings.volume)
        val startedAudio = audioEngine.start(_uiState.value.isSpeakerOn)
        if (!startedAudio) {
            _uiState.update { cur ->
                cur.copy(
                    micPermissionGranted = false,
                    isFloatingBubbleActive = preferFloatingBubble,
                    isScreenVisible = !preferFloatingBubble,
                    connectionState = LiveCallConnectionState.ERROR,
                    avatarState = LiveAvatarState.ERROR,
                    activeVoiceName = activeSettings.preset.geminiVoiceName
                )
            }
            return
        }

        startCaptureSender()

        _uiState.update { cur ->
            cur.copy(
                isScreenVisible = !preferFloatingBubble,
                isFloatingBubbleActive = preferFloatingBubble,
                isMiniPanelExpanded = false,
                micPermissionGranted = true,
                isPaused = false,
                isMuted = false,
                connectionState = LiveCallConnectionState.CONNECTING,
                avatarState = LiveAvatarState.CONNECTING,
                errorMessage = null,
                statusBannerText = "Menghubungkan ke Lunari Live...",
                detailHintText = "${activeSettings.preset.displayName} • ${activeSettings.speedLabel}",
                activeVoiceName = activeSettings.preset.geminiVoiceName,
                callDurationSeconds = 0L,
                metrics = LiveCallMetrics(voiceName = activeSettings.preset.geminiVoiceName)
            )
        }

        connectJob = scope.launch {
            try {
                val consentedPage = getSharedPageContext()?.takeIf { it.isShareable }
                repository.connectSession(
                    scope = scope,
                    contextSnippet = getConversationContextSnippet(),
                    sharedPageContext = consentedPage,
                    language = getLanguage(),
                    toolBridge = getToolBridge(),
                    voiceSettings = activeSettings,
                    getRecoveryTranscripts = { _uiState.value.transcripts },
                    callbacks = object : LunariLiveSessionCallbacks {
                        override fun onConnected(modelUsed: String, connectionTimeMs: Long) {
                            LunariPerformanceMonitor.recordLiveConnected(connectionTimeMs, modelUsed)
                            startCallTimer()
                            _uiState.update { cur ->
                                cur.copy(
                                    connectionState = LiveCallConnectionState.CONNECTED,
                                    avatarState = LiveAvatarState.HAPPY,
                                    errorMessage = null,
                                    statusBannerText = "Terhubung! Silakan bicara...",
                                    metrics = cur.metrics.copy(
                                        modelUsed = modelUsed,
                                        voiceName = activeSettings.preset.geminiVoiceName,
                                        connectionTimeMs = connectionTimeMs
                                    )
                                )
                            }
                            scheduleHappySettlingToListening()
                        }

                        override fun onSetupComplete() {
                            _uiState.update { cur ->
                                cur.copy(
                                    metrics = cur.metrics.copy(setupCompleteReceived = true)
                                )
                            }
                        }

                        override fun onModelAudioChunk(pcmBytes: ByteArray, sampleRateHz: Int) {
                            val now = SystemClock.elapsedRealtime()
                            synchronized(turnLock) {
                                turnAudioReceived = true
                                if (turnFirstServerResponseMs == 0L) {
                                    turnFirstServerResponseMs = now
                                }
                                if (turnFirstAudioChunkReceivedMs == 0L) {
                                    turnFirstAudioChunkReceivedMs = now
                                }
                            }
                            val rxCount = outputChunksAtomic.incrementAndGet()
                            audioEngine.enqueueOutputAudio(pcmBytes, sampleRateHz)
                            if (now - lastMetricsSyncMs >= METRICS_SYNC_INTERVAL_MS || rxCount == 1L) {
                                lastMetricsSyncMs = now
                                syncMetricsCountersToUi(rxCount = rxCount)
                            }
                        }

                        override fun onModelInterrupted() {
                            val latency = audioEngine.interruptOutputPlayback()
                            LunariPerformanceMonitor.recordLiveInterrupt(latency)
                            interruptedSettleJob?.cancel()
                            val interruptedNow = SystemClock.elapsedRealtime()
                            synchronized(turnLock) {
                                resetTurnLocked(micStartedMs = interruptedNow, incrementTurn = true)
                            }
                            _uiState.update { cur ->
                                cur.copy(
                                    avatarState = if (cur.isPaused) LiveAvatarState.IDLE else LiveAvatarState.INTERRUPTED,
                                    statusBannerText = if (cur.isPaused) "Panggilan dijeda" else "Menyimak kamu...",
                                    metrics = cur.metrics.copy(
                                        lastInterruptionLatencyMs = latency,
                                        inputAudioPacketsSent = inputPacketsAtomic.get(),
                                        outputAudioChunksPlayed = outputChunksAtomic.get(),
                                        resampledChunksCount = resampledChunksAtomic.get()
                                    )
                                )
                            }
                            if (!_uiState.value.isPaused) {
                                interruptedSettleJob = scope.launch {
                                    delay(INTERRUPTED_SETTLE_MS)
                                    _uiState.update { cur ->
                                        if (cur.isCallActive && !cur.isPaused && cur.avatarState == LiveAvatarState.INTERRUPTED) {
                                            cur.copy(
                                                avatarState = LiveAvatarState.LISTENING,
                                                statusBannerText = if (cur.isMuted) "Mikrofon dibisukan" else "Mendengarkan..."
                                            )
                                        } else {
                                            cur
                                        }
                                    }
                                }
                            }
                        }

                        override fun onInputTranscript(text: String) {
                            synchronized(turnLock) {
                                if (turnFirstServerResponseMs == 0L) {
                                    turnFirstServerResponseMs = SystemClock.elapsedRealtime()
                                }
                            }
                            appendOrUpdateTranscript(AiChatRole.USER, text, isPartial = true)
                        }

                        override fun onOutputTranscript(text: String) {
                            synchronized(turnLock) {
                                if (turnFirstServerResponseMs == 0L) {
                                    turnFirstServerResponseMs = SystemClock.elapsedRealtime()
                                }
                            }
                            appendOrUpdateTranscript(AiChatRole.ASSISTANT, text, isPartial = true)
                        }

                        override fun onModelThinking() {
                            interruptedSettleJob?.cancel()
                            synchronized(turnLock) {
                                if (turnFirstServerResponseMs == 0L) {
                                    turnFirstServerResponseMs = SystemClock.elapsedRealtime()
                                }
                            }
                            _uiState.update { cur ->
                                if (cur.isPaused) cur
                                else cur.copy(
                                    avatarState = LiveAvatarState.THINKING,
                                    statusBannerText = "Lunari sedang memproses..."
                                )
                            }
                        }

                        override fun onTurnCompleted() {
                            finalizeLatestTranscripts()
                            val completedAtMs = SystemClock.elapsedRealtime()
                            val completedSnap = synchronized(turnLock) {
                                if (turnResponseCompletedMs == 0L) {
                                    turnResponseCompletedMs = completedAtMs
                                }
                                snapshotTurnLocked()
                            }
                            if (completedSnap.turnId > 0) {
                                LunariPerformanceMonitor.recordLiveTurnTimestamps(completedSnap)
                            }
                            val txCount = inputPacketsAtomic.get()
                            val rxCount = outputChunksAtomic.get()
                            val resampledCount = resampledChunksAtomic.get()
                            _uiState.update { cur ->
                                val updatedMetrics = cur.metrics.copy(
                                    inputAudioPacketsSent = txCount,
                                    outputAudioChunksPlayed = rxCount,
                                    resampledChunksCount = resampledCount,
                                    lastTurnTtfaMs = if (completedSnap.ttfaMs > 0L) completedSnap.ttfaMs else cur.metrics.lastTurnTtfaMs,
                                    lastTotalResponseLatencyMs = if (completedSnap.totalResponseLatencyMs > 0L) {
                                        completedSnap.totalResponseLatencyMs
                                    } else cur.metrics.lastTotalResponseLatencyMs,
                                    lastAudioProcessingDurationMs = if (completedSnap.audioProcessingDurationMs > 0L) {
                                        completedSnap.audioProcessingDurationMs
                                    } else cur.metrics.lastAudioProcessingDurationMs
                                )
                                if (!cur.isCallActive) cur.copy(metrics = updatedMetrics)
                                else if (cur.isPaused) cur.copy(
                                    avatarState = LiveAvatarState.IDLE,
                                    statusBannerText = "Panggilan dijeda",
                                    metrics = updatedMetrics
                                )
                                else cur.copy(
                                    avatarState = LiveAvatarState.LISTENING,
                                    statusBannerText = if (cur.isMuted) "Mikrofon dibisukan" else "Mendengarkan...",
                                    metrics = updatedMetrics
                                )
                            }
                        }

                        override fun onResumptionHandleUpdated(available: Boolean) {
                            LunariPerformanceMonitor.updateResumptionHandleAvailability(available)
                            _uiState.update { cur ->
                                cur.copy(
                                    metrics = cur.metrics.copy(hasResumptionHandle = available)
                                )
                            }
                        }

                        override fun onGoAwayReceived(timeLeftMs: Long) {
                            LunariPerformanceMonitor.recordLiveGoAway()
                        }

                        override fun onReconnecting(attempt: Int, reason: String) {
                            _uiState.update { cur ->
                                cur.copy(
                                    connectionState = LiveCallConnectionState.RECONNECTING,
                                    avatarState = LiveAvatarState.RECONNECTING,
                                    statusBannerText = reason,
                                    metrics = cur.metrics.copy(reconnectAttempts = attempt)
                                )
                            }
                        }

                        override fun onReconnected(modelUsed: String, reconnectionDurationMs: Long) {
                            LunariPerformanceMonitor.recordLiveReconnect(reconnectionDurationMs)
                            _uiState.update { cur ->
                                cur.copy(
                                    connectionState = LiveCallConnectionState.CONNECTED,
                                    avatarState = if (cur.isPaused) LiveAvatarState.IDLE else LiveAvatarState.LISTENING,
                                    statusBannerText = when {
                                        cur.isPaused -> "Panggilan dijeda"
                                        cur.isMuted -> "Mikrofon dibisukan"
                                        else -> "Mendengarkan..."
                                    },
                                    metrics = cur.metrics.copy(
                                        modelUsed = modelUsed,
                                        lastReconnectionDurationMs = reconnectionDurationMs
                                    )
                                )
                            }
                        }

                        override fun onDisconnected(errorMessage: String?) {
                            finalizeLatestTranscripts()
                            timerJob?.cancel()
                            interruptedSettleJob?.cancel()
                            stopCaptureSender()
                            audioEngine.stop()
                            if (errorMessage != null) {
                                LunariPerformanceMonitor.recordSessionError("live_disconnected")
                            }
                            _uiState.update { cur ->
                                cur.copy(
                                    connectionState = if (errorMessage != null) {
                                        LiveCallConnectionState.ERROR
                                    } else {
                                        LiveCallConnectionState.DISCONNECTED
                                    },
                                    avatarState = if (errorMessage != null) {
                                        LiveAvatarState.ERROR
                                    } else {
                                        LiveAvatarState.DISCONNECTED
                                    },
                                    errorMessage = errorMessage,
                                    statusBannerText = errorMessage ?: "Panggilan berakhir",
                                    inputAmplitude = 0f,
                                    outputAmplitude = 0f,
                                    metrics = cur.metrics.copy(
                                        inputAudioPacketsSent = inputPacketsAtomic.get(),
                                        outputAudioChunksPlayed = outputChunksAtomic.get(),
                                        resampledChunksCount = resampledChunksAtomic.get()
                                    )
                                )
                            }
                        }

                        override fun onSessionErrorCounted() {
                            LunariPerformanceMonitor.recordSessionError("live_session_error")
                            _uiState.update { cur ->
                                cur.copy(
                                    metrics = cur.metrics.copy(
                                        sessionErrorsCount = cur.metrics.sessionErrorsCount + 1
                                    )
                                )
                            }
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                stopCaptureSender()
                audioEngine.stop()
                LunariPerformanceMonitor.recordSessionError("live_connect_exception")
                _uiState.update { cur ->
                    cur.copy(
                        connectionState = LiveCallConnectionState.ERROR,
                        avatarState = LiveAvatarState.ERROR,
                        errorMessage = LunariLiveCallRepository.formatFriendlyLiveError(e),
                        statusBannerText = "Koneksi terputus"
                    )
                }
            }
        }
    }

    private fun scheduleHappySettlingToListening() {
        happyBurstJob?.cancel()
        happyBurstJob = scope.launch {
            delay(1300L)
            _uiState.update { cur ->
                if (cur.isCallActive && cur.avatarState == LiveAvatarState.HAPPY) {
                    cur.copy(
                        avatarState = if (cur.isPaused) LiveAvatarState.IDLE else LiveAvatarState.LISTENING,
                        statusBannerText = when {
                            cur.isPaused -> "Panggilan dijeda"
                            cur.isMuted -> "Mikrofon dibisukan"
                            else -> "Mendengarkan..."
                        }
                    )
                } else {
                    cur
                }
            }
        }
    }

    fun triggerHappyReaction() {
        if (!_uiState.value.isCallActive) return
        _uiState.update { cur ->
            cur.copy(avatarState = LiveAvatarState.HAPPY)
        }
        scheduleHappySettlingToListening()
    }

    fun dockToFloatingBubble() {
        _uiState.update { cur ->
            cur.copy(
                isScreenVisible = false,
                isFloatingBubbleActive = true,
                isMiniPanelExpanded = false
            )
        }
    }

    fun openFullScreenView() {
        _uiState.update { cur ->
            cur.copy(
                isScreenVisible = true,
                isFloatingBubbleActive = false,
                isMiniPanelExpanded = false
            )
        }
    }

    fun toggleMiniPanelExpanded() {
        _uiState.update { cur ->
            val next = !cur.isMiniPanelExpanded
            cur.copy(isMiniPanelExpanded = next)
        }
    }

    fun setMiniPanelExpanded(expanded: Boolean) {
        _uiState.update { it.copy(isMiniPanelExpanded = expanded) }
    }

    fun endCall() {
        connectJob?.cancel()
        connectJob = null
        timerJob?.cancel()
        timerJob = null
        happyBurstJob?.cancel()
        happyBurstJob = null
        interruptedSettleJob?.cancel()
        interruptedSettleJob = null
        stopCaptureSender()
        finalizeLatestTranscripts()
        val collected = _uiState.value.transcripts
        if (collected.isNotEmpty()) {
            onTranscriptsFinalized(collected)
        }
        audioEngine.stop()
        scope.launch {
            repository.closeSession()
        }
        val activePresetName = getVoiceSettings().preset.geminiVoiceName
        _uiState.update {
            LiveCallUiState(
                isSpeakerOn = it.isSpeakerOn,
                showTranscript = it.showTranscript,
                activeVoiceName = activePresetName,
                metrics = LiveCallMetrics(voiceName = activePresetName)
            )
        }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        audioEngine.setMuted(next)
        _uiState.update { cur ->
            cur.copy(
                isMuted = next,
                statusBannerText = when {
                    cur.isPaused -> "Panggilan dijeda"
                    next -> "Mikrofon dibisukan"
                    else -> "Mendengarkan..."
                }
            )
        }
    }

    fun togglePauseCall() {
        val nextPaused = !_uiState.value.isPaused
        audioEngine.setUserPaused(nextPaused)
        _uiState.update { cur ->
            cur.copy(
                isPaused = nextPaused,
                avatarState = if (nextPaused) LiveAvatarState.IDLE else LiveAvatarState.LISTENING,
                statusBannerText = when {
                    nextPaused -> "Panggilan dijeda"
                    cur.isMuted -> "Mikrofon dibisukan"
                    else -> "Mendengarkan..."
                },
                inputAmplitude = if (nextPaused) 0f else cur.inputAmplitude,
                outputAmplitude = if (nextPaused) 0f else cur.outputAmplitude
            )
        }
    }

    fun toggleSpeaker() {
        val next = !_uiState.value.isSpeakerOn
        audioEngine.setSpeakerphone(next)
        _uiState.update { it.copy(isSpeakerOn = next) }
    }

    fun toggleTranscript() {
        _uiState.update { it.copy(showTranscript = !it.showTranscript) }
    }

    fun askAboutSharedPage(question: String? = null) {
        val page = getSharedPageContext()?.takeIf { it.isShareable } ?: return
        if (!_uiState.value.isCallActive) return

        val prompt = buildString {
            append("[Konteks Halaman yang Diizinkan Pengguna]\n")
            if (page.title.isNotBlank()) append("Judul: ${page.title}\n")
            if (page.url.isNotBlank()) append("URL: ${page.url}\n")
            if (page.excerpt.isNotBlank()) {
                append("Kutipan isi:\n${page.excerpt.take(2400)}\n\n")
            }
            append(
                question?.takeIf { it.isNotBlank() }
                    ?: "Tolong jelaskan inti dari halaman ini dengan bahasa yang santai, jelas, dan mudah dipahami dalam 2-4 kalimat."
            )
        }

        val sentAtMs = SystemClock.elapsedRealtime()
        synchronized(turnLock) {
            resetTurnLocked(micStartedMs = sentAtMs, incrementTurn = true)
            turnAudioTxStartedMs = sentAtMs
            turnUserSpeechEndedMs = sentAtMs
        }

        _uiState.update { cur ->
            cur.copy(
                avatarState = LiveAvatarState.THINKING,
                statusBannerText = "Mempelajari halaman..."
            )
        }
        scope.launch {
            val sent = repository.sendContextualText(prompt)
            if (!sent) {
                _uiState.update { cur ->
                    cur.copy(
                        avatarState = LiveAvatarState.LISTENING,
                        statusBannerText = "Gagal mengirim konteks halaman"
                    )
                }
            }
        }
    }

    fun onBackgroundChanged(isBackground: Boolean) {
        audioEngine.setPausedByLifecycle(isBackground)
        _uiState.update { cur ->
            if (!cur.isCallActive) cur
            else {
                val settings = getVoiceSettings().clamped()
                cur.copy(
                    detailHintText = if (isBackground) {
                        "Audio dijeda sementara di latar belakang"
                    } else {
                        "${settings.preset.displayName} • ${settings.speedLabel}"
                    }
                )
            }
        }
    }

    fun onMicPermissionDenied() {
        LunariPerformanceMonitor.recordSessionError("mic_permission_denied")
        _uiState.update { cur ->
            cur.copy(
                micPermissionGranted = false,
                isFloatingBubbleActive = true,
                connectionState = LiveCallConnectionState.ERROR,
                avatarState = LiveAvatarState.ERROR,
                errorMessage = "Izin mikrofon ditolak. Aktifkan di Pengaturan untuk memulai Live Call."
            )
        }
    }

    fun release() {
        connectJob?.cancel()
        timerJob?.cancel()
        happyBurstJob?.cancel()
        interruptedSettleJob?.cancel()
        stopCaptureSender()
        audioEngine.stop()
        scope.launch {
            runCatching { repository.closeSession() }
        }
    }

    private fun startCallTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                _uiState.update { cur ->
                    if (cur.isCallActive && !cur.isPaused) {
                        cur.copy(callDurationSeconds = cur.callDurationSeconds + 1L)
                    } else {
                        cur
                    }
                }
            }
        }
    }

    private fun appendOrUpdateTranscript(role: AiChatRole, text: String, isPartial: Boolean) {
        val incoming = text.trim()
        if (incoming.isEmpty()) return
        _uiState.update { cur ->
            val list = cur.transcripts.toMutableList()
            val last = list.lastOrNull()
            if (last != null && last.role == role && last.isPartial) {
                val merged = mergeLiveTranscriptSegment(last.text, incoming)
                list[list.lastIndex] = last.copy(text = merged, isPartial = isPartial)
            } else if (last != null && last.role == role && !last.isPartial &&
                (last.text.equals(incoming, ignoreCase = true) || last.text.endsWith(incoming, ignoreCase = true))
            ) {
                return@update cur
            } else {
                list.add(
                    LiveTranscriptLine(
                        id = UUID.randomUUID().toString(),
                        role = role,
                        text = incoming,
                        isPartial = isPartial
                    )
                )
            }
            cur.copy(transcripts = list.takeLast(40))
        }
    }

    private fun finalizeLatestTranscripts() {
        _uiState.update { cur ->
            cur.copy(
                transcripts = cur.transcripts.map { line ->
                    if (line.isPartial) line.copy(isPartial = false) else line
                }
            )
        }
    }

    companion object {
        private const val CAPTURE_QUEUE_CAPACITY = 48
        private const val METRICS_SYNC_INTERVAL_MS = 250L
        private const val INTERRUPTED_SETTLE_MS = 450L

        /**
         * Deduplicates overlapping or repeated partial transcript segments emitted across
         * incremental frames or WebSocket reconnects.
         */
        fun mergeLiveTranscriptSegment(existingText: String, incomingText: String): String {
            val base = existingText.trim().replace(Regex("\\s+"), " ")
            val incoming = incomingText.trim().replace(Regex("\\s+"), " ")
            if (base.isEmpty()) return incoming
            if (incoming.isEmpty()) return base
            if (base.equals(incoming, ignoreCase = true) || base.endsWith(incoming, ignoreCase = true)) return base
            if (incoming.startsWith(base, ignoreCase = true)) return incoming

            val baseWords = base.split(" ")
            val incomingWords = incoming.split(" ")
            val maxOverlap = minOf(baseWords.size, incomingWords.size)
            for (overlap in maxOverlap downTo 1) {
                val suffix = baseWords.subList(baseWords.size - overlap, baseWords.size)
                val prefix = incomingWords.subList(0, overlap)
                if (suffix.zip(prefix).all { (a, b) -> a.equals(b, ignoreCase = true) }) {
                    val tail = incomingWords.drop(overlap)
                    return if (tail.isEmpty()) base else "$base ${tail.joinToString(" ")}".trim()
                }
            }
            return "$base $incoming".trim()
        }
    }
}
