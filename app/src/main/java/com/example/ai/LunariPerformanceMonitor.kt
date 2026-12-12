package com.example.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Strictly non-PII monotonic timestamps (SystemClock.elapsedRealtime() ms) for one Live turn.
 */
data class LiveTurnTimestamps(
    val turnId: Int = 0,
    val micCaptureStartedMs: Long = 0L,
    val audioTransmissionStartedMs: Long = 0L,
    val userSpeechEndedMs: Long = 0L,
    val firstServerResponseMs: Long = 0L,
    val firstAudioChunkReceivedMs: Long = 0L,
    val firstAudioPlaybackStartedMs: Long = 0L,
    val responseCompletedMs: Long = 0L,
    val interrupted: Boolean = false
) {
    val anchorStartMs: Long
        get() = when {
            userSpeechEndedMs > 0L -> userSpeechEndedMs
            audioTransmissionStartedMs > 0L -> audioTransmissionStartedMs
            else -> micCaptureStartedMs
        }

    val ttfaMs: Long
        get() = if (firstAudioPlaybackStartedMs > 0L && anchorStartMs > 0L) {
            (firstAudioPlaybackStartedMs - anchorStartMs).coerceAtLeast(1L)
        } else 0L

    val totalResponseLatencyMs: Long
        get() = if (responseCompletedMs > 0L && anchorStartMs > 0L) {
            (responseCompletedMs - anchorStartMs).coerceAtLeast(1L)
        } else 0L

    val audioProcessingDurationMs: Long
        get() = if (firstAudioChunkReceivedMs > 0L && anchorStartMs > 0L) {
            (firstAudioChunkReceivedMs - anchorStartMs).coerceAtLeast(1L)
        } else 0L

    val playbackPipelineDelayMs: Long
        get() = if (firstAudioPlaybackStartedMs > 0L && firstAudioChunkReceivedMs > 0L) {
            (firstAudioPlaybackStartedMs - firstAudioChunkReceivedMs).coerceAtLeast(0L)
        } else 0L
}

data class LunariDiagnosticsSnapshot(
    val chatTurnsCount: Int = 0,
    val lastChatTtftMs: Long = 0L,
    val avgChatTtftMs: Long = 0L,
    val lastChatTotalMs: Long = 0L,
    val ttsStreamCount: Int = 0,
    val ttsGeminiStreamHits: Int = 0,
    val ttsOfflineFallbacks: Int = 0,
    val lastTtsTtfaMs: Long = 0L,
    val avgTtsTtfaMs: Long = 0L,
    val lastTtsTotalMs: Long = 0L,
    val lastTtsEngineLabel: String = "",
    val liveSessionsCount: Int = 0,
    val activeLiveModel: String = "",
    val lastLiveConnectMs: Long = 0L,
    val lastLiveSetupCompleteMs: Long = 0L,
    val lastLiveTtfaMs: Long = 0L,
    val avgLiveTtfaMs: Long = 0L,
    val liveTurnsCompleted: Int = 0,
    val lastLiveTurnTotalMs: Long = 0L,
    val lastLiveAudioProcessingMs: Long = 0L,
    val lastLivePlaybackPipelineMs: Long = 0L,
    val lastLiveInterruptMs: Long = 0L,
    val lastLiveReconnectDurationMs: Long = 0L,
    val liveReconnectsTotal: Int = 0,
    val liveGoAwayEventsTotal: Int = 0,
    val liveAudioDropoutsTotal: Int = 0,
    val liveSessionErrorsTotal: Int = 0,
    val liveResampledChunksTotal: Long = 0L,
    val hasActiveResumptionHandle: Boolean = false,
    val lastTurnTimestamps: LiveTurnTimestamps = LiveTurnTimestamps(),
    val lastFailureCategory: String? = null
)

/**
 * Internal non-PII latency, TTFA, buffering, and connection reliability tracker.
 * Never logs or stores API keys, user prompts, raw audio, or private transcripts.
 */
object LunariPerformanceMonitor {
    private val _snapshot = MutableStateFlow(LunariDiagnosticsSnapshot())
    val snapshot: StateFlow<LunariDiagnosticsSnapshot> = _snapshot.asStateFlow()

    private var chatTtftAccum = 0L
    private var ttsTtfaAccum = 0L
    private var liveTtfaAccum = 0L

    @Synchronized
    fun recordChatTurn(metrics: AiTurnMetrics) {
        val ttft = metrics.timeToFirstTokenMs.coerceAtLeast(0L)
        chatTtftAccum += ttft
        _snapshot.update { cur ->
            val count = cur.chatTurnsCount + 1
            cur.copy(
                chatTurnsCount = count,
                lastChatTtftMs = ttft,
                avgChatTtftMs = (chatTtftAccum / count).coerceAtLeast(0L),
                lastChatTotalMs = metrics.totalDurationMs.coerceAtLeast(0L)
            )
        }
    }

    @Synchronized
    fun recordTtsPlayback(
        ttfaMs: Long,
        totalDurationMs: Long,
        usedGeminiStreaming: Boolean,
        engineLabel: String
    ) {
        val safeTtfa = ttfaMs.coerceAtLeast(0L)
        ttsTtfaAccum += safeTtfa
        _snapshot.update { cur ->
            val count = cur.ttsStreamCount + 1
            cur.copy(
                ttsStreamCount = count,
                ttsGeminiStreamHits = cur.ttsGeminiStreamHits + if (usedGeminiStreaming) 1 else 0,
                ttsOfflineFallbacks = cur.ttsOfflineFallbacks + if (usedGeminiStreaming) 0 else 1,
                lastTtsTtfaMs = safeTtfa,
                avgTtsTtfaMs = (ttsTtfaAccum / count).coerceAtLeast(0L),
                lastTtsTotalMs = totalDurationMs.coerceAtLeast(0L),
                lastTtsEngineLabel = engineLabel
            )
        }
    }

    @Synchronized
    fun recordLiveConnected(connectMs: Long, modelUsed: String = "") {
        _snapshot.update { cur ->
            cur.copy(
                liveSessionsCount = cur.liveSessionsCount + 1,
                activeLiveModel = modelUsed.ifBlank { cur.activeLiveModel },
                lastLiveConnectMs = connectMs.coerceAtLeast(0L),
                lastLiveSetupCompleteMs = connectMs.coerceAtLeast(0L)
            )
        }
    }

    @Synchronized
    fun recordLiveTtfa(ttfaMs: Long) {
        val safe = ttfaMs.coerceAtLeast(0L)
        _snapshot.update { cur ->
            val turnsCount = cur.liveTurnsCompleted + 1
            liveTtfaAccum += safe
            cur.copy(
                lastLiveTtfaMs = safe,
                avgLiveTtfaMs = (liveTtfaAccum / turnsCount).coerceAtLeast(0L),
                liveTurnsCompleted = turnsCount
            )
        }
    }

    @Synchronized
    fun recordLiveTurnTimestamps(timestamps: LiveTurnTimestamps) {
        val computedTtfa = timestamps.ttfaMs
        val computedTotal = timestamps.totalResponseLatencyMs
        val computedProcessing = timestamps.audioProcessingDurationMs
        val computedPipeline = timestamps.playbackPipelineDelayMs

        _snapshot.update { cur ->
            val newTurnsCount = if (computedTtfa > 0L && timestamps.turnId != cur.lastTurnTimestamps.turnId) {
                liveTtfaAccum += computedTtfa
                cur.liveTurnsCompleted + 1
            } else if (computedTtfa > 0L && cur.liveTurnsCompleted == 0) {
                liveTtfaAccum += computedTtfa
                1
            } else {
                cur.liveTurnsCompleted
            }

            val nextLastTtfa = if (computedTtfa > 0L) computedTtfa else cur.lastLiveTtfaMs
            val nextAvgTtfa = if (newTurnsCount > 0 && liveTtfaAccum > 0L) {
                (liveTtfaAccum / newTurnsCount).coerceAtLeast(0L)
            } else {
                cur.avgLiveTtfaMs
            }

            cur.copy(
                lastLiveTtfaMs = nextLastTtfa,
                avgLiveTtfaMs = nextAvgTtfa,
                liveTurnsCompleted = newTurnsCount,
                lastLiveTurnTotalMs = if (computedTotal > 0L) computedTotal else cur.lastLiveTurnTotalMs,
                lastLiveAudioProcessingMs = if (computedProcessing > 0L) computedProcessing else cur.lastLiveAudioProcessingMs,
                lastLivePlaybackPipelineMs = if (computedPipeline > 0L || timestamps.firstAudioPlaybackStartedMs > 0L) {
                    computedPipeline
                } else cur.lastLivePlaybackPipelineMs,
                lastTurnTimestamps = timestamps
            )
        }
    }

    @Synchronized
    fun recordLiveInterrupt(latencyMs: Long) {
        _snapshot.update { cur ->
            cur.copy(lastLiveInterruptMs = latencyMs.coerceAtLeast(0L))
        }
    }

    @Synchronized
    fun recordLiveReconnect(durationMs: Long = 0L) {
        _snapshot.update { cur ->
            cur.copy(
                liveReconnectsTotal = cur.liveReconnectsTotal + 1,
                lastLiveReconnectDurationMs = if (durationMs > 0L) durationMs else cur.lastLiveReconnectDurationMs
            )
        }
    }

    @Synchronized
    fun recordLiveGoAway() {
        _snapshot.update { cur ->
            cur.copy(liveGoAwayEventsTotal = cur.liveGoAwayEventsTotal + 1)
        }
    }

    @Synchronized
    fun updateResumptionHandleAvailability(available: Boolean) {
        _snapshot.update { cur ->
            cur.copy(hasActiveResumptionHandle = available)
        }
    }

    @Synchronized
    fun recordAudioResampled() {
        _snapshot.update { cur ->
            cur.copy(liveResampledChunksTotal = cur.liveResampledChunksTotal + 1L)
        }
    }

    @Synchronized
    fun recordAudioDropout() {
        _snapshot.update { cur ->
            cur.copy(liveAudioDropoutsTotal = cur.liveAudioDropoutsTotal + 1)
        }
    }

    @Synchronized
    fun recordSessionError(category: String) {
        _snapshot.update { cur ->
            cur.copy(
                liveSessionErrorsTotal = cur.liveSessionErrorsTotal + 1,
                lastFailureCategory = category.take(64)
            )
        }
    }

    @Synchronized
    fun reset() {
        chatTtftAccum = 0L
        ttsTtfaAccum = 0L
        liveTtfaAccum = 0L
        _snapshot.value = LunariDiagnosticsSnapshot()
    }
}
