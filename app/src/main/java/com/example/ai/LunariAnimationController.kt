package com.example.ai

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Complete 10-state specification for Lunari's living animation system.
 */
enum class LunariAnimationState(
    val priority: Int,
    val isLooping: Boolean,
    val defaultDurationMs: Long,
    val displayTitle: String,
    val statusText: String
) {
    IDLE(
        priority = 10,
        isLooping = true,
        defaultDurationMs = 3400L,
        displayTitle = "Idle",
        statusText = "Online • Siap menemani kamu"
    ),
    SLEEP(
        priority = 20,
        isLooping = true,
        defaultDurationMs = 3000L,
        displayTitle = "Sleep",
        statusText = "Sedang beristirahat (Zzz)"
    ),
    SAD(
        priority = 55,
        isLooping = false,
        defaultDurationMs = 2000L,
        displayTitle = "Sad",
        statusText = "Ikut merasakan perasaanmu..."
    ),
    HAPPY(
        priority = 60,
        isLooping = false,
        defaultDurationMs = 1500L,
        displayTitle = "Happy",
        statusText = "Senang membantumu!"
    ),
    SURPRISED(
        priority = 62,
        isLooping = false,
        defaultDurationMs = 1500L,
        displayTitle = "Surprised",
        statusText = "Wah, ada sesuatu!"
    ),
    EXCITED(
        priority = 65,
        isLooping = false,
        defaultDurationMs = 1500L,
        displayTitle = "Excited",
        statusText = "Berhasil! Semangat!"
    ),
    THINKING(
        priority = 70,
        isLooping = true,
        defaultDurationMs = 1500L,
        displayTitle = "Thinking",
        statusText = "Sedang berpikir..."
    ),
    SPIN(
        priority = 80,
        isLooping = false,
        defaultDurationMs = 1500L,
        displayTitle = "Spin",
        statusText = "Memproses pesanmu..."
    ),
    SPEAKING(
        priority = 90,
        isLooping = true,
        defaultDurationMs = 2000L,
        displayTitle = "Speaking",
        statusText = "Sedang berbicara..."
    ),
    LISTENING(
        priority = 100,
        isLooping = true,
        defaultDurationMs = 2000L,
        displayTitle = "Listening",
        statusText = "Mendengarkan suaramu..."
    );

    fun toLegacyExpression(): MascotExpression = when (this) {
        IDLE -> MascotExpression.IDLE
        SPIN -> MascotExpression.EXCITED
        THINKING -> MascotExpression.THINKING
        LISTENING -> MascotExpression.LISTENING
        SPEAKING -> MascotExpression.TALKING
        HAPPY -> MascotExpression.HAPPY
        SLEEP -> MascotExpression.SLEEPING
        SAD -> MascotExpression.SLEEPING
        SURPRISED -> MascotExpression.SURPRISED
        EXCITED -> MascotExpression.EXCITED
    }
}

fun MascotExpression.toAnimationState(): LunariAnimationState = when (this) {
    MascotExpression.IDLE -> LunariAnimationState.IDLE
    MascotExpression.LISTENING -> LunariAnimationState.LISTENING
    MascotExpression.THINKING -> LunariAnimationState.THINKING
    MascotExpression.TALKING -> LunariAnimationState.SPEAKING
    MascotExpression.HAPPY -> LunariAnimationState.HAPPY
    MascotExpression.SURPRISED -> LunariAnimationState.SURPRISED
    MascotExpression.EXCITED -> LunariAnimationState.EXCITED
    MascotExpression.SLEEPING -> LunariAnimationState.SLEEP
    MascotExpression.GREETING -> LunariAnimationState.HAPPY
}

/**
 * Priority-based State Machine governing Lunari's living character animations.
 * Guarantees only one primary animation state runs at a time, prevents audio/motion clashes,
 * and handles smooth fallbacks after one-shot animations (SPIN, HAPPY, SAD, SURPRISED, EXCITED).
 */
class LunariAnimationController(
    private val scope: CoroutineScope,
    private val inactivitySleepDelayMs: Long = 30_000L,
    private val onStateChanged: (LunariAnimationState) -> Unit = {}
) {
    private val _state = MutableStateFlow(LunariAnimationState.IDLE)
    val state: StateFlow<LunariAnimationState> = _state.asStateFlow()

    private var isListening = false
    private var isSpeaking = false
    private var isProcessing = false
    private var isRestMode = false

    private var oneShotJob: Job? = null
    private var inactivityJob: Job? = null

    init {
        resetInactivityTimer()
    }

    fun onChatOpened() {
        isRestMode = false
        oneShotJob?.cancel()
        oneShotJob = null
        emitResolvedOr(LunariAnimationState.IDLE)
        resetInactivityTimer()
    }

    fun onUserSentMessage() {
        isRestMode = false
        isProcessing = true
        resetInactivityTimer()
        // If voice listening or audio playback is actively locking priority, don't override it.
        if (isListening || isSpeaking) {
            emitState(resolveBaselineState())
            return
        }
        launchOneShot(LunariAnimationState.SPIN, LunariAnimationState.SPIN.defaultDurationMs)
    }

    fun onAiProcessingStarted() {
        isRestMode = false
        isProcessing = true
        resetInactivityTimer()
        // Wait smoothly if SPIN is currently playing; THINKING becomes baseline once SPIN ends.
        val current = _state.value
        if (current == LunariAnimationState.SPIN && oneShotJob?.isActive == true) {
            return
        }
        if (!isListening && !isSpeaking) {
            emitState(LunariAnimationState.THINKING)
        }
    }

    fun onVoiceListeningChanged(active: Boolean) {
        isListening = active
        if (active) {
            isRestMode = false
            oneShotJob?.cancel()
            oneShotJob = null
            emitState(LunariAnimationState.LISTENING)
        } else {
            emitState(resolveBaselineState())
        }
        resetInactivityTimer()
    }

    fun onSpeakingStateChanged(active: Boolean) {
        isSpeaking = active
        if (active) {
            isRestMode = false
            // Speaking overrides lower-priority SPIN/THINKING/HAPPY so audio & lip-sync never clash
            oneShotJob?.cancel()
            oneShotJob = null
            if (!isListening) {
                emitState(LunariAnimationState.SPEAKING)
            }
        } else {
            emitState(resolveBaselineState())
        }
        resetInactivityTimer()
    }

    fun onAiResponseFinished(
        responseText: String = "",
        usedTools: Boolean = false,
        willSpeakImmediately: Boolean = false
    ) {
        isProcessing = false
        resetInactivityTimer()
        if (willSpeakImmediately || isSpeaking || isListening) {
            // Audio engine will drive SPEAKING and then transition cleanly back to IDLE
            if (_state.value == LunariAnimationState.SPIN) {
                oneShotJob?.cancel()
                oneShotJob = null
                emitState(resolveBaselineState())
            }
            return
        }

        val reaction = detectReactionFromResponse(responseText, usedTools)
        // If SPIN is still finishing, wait briefly or transition smoothly to reaction
        launchOneShot(reaction, reaction.defaultDurationMs)
    }

    fun onAiResponseErrorOrCancelled(isCancelled: Boolean = false) {
        isProcessing = false
        resetInactivityTimer()
        if (isCancelled) {
            oneShotJob?.cancel()
            oneShotJob = null
            emitState(resolveBaselineState())
        } else {
            launchOneShot(LunariAnimationState.SURPRISED, LunariAnimationState.SURPRISED.defaultDurationMs)
        }
    }

    fun onUserRestModeToggled(enabled: Boolean) {
        isRestMode = enabled
        if (enabled) {
            inactivityJob?.cancel()
            if (!isListening && !isSpeaking && !isProcessing) {
                oneShotJob?.cancel()
                oneShotJob = null
                emitState(LunariAnimationState.SLEEP)
            }
        } else {
            resetInactivityTimer()
            if (!isListening && !isSpeaking && !isProcessing) {
                launchOneShot(LunariAnimationState.HAPPY, 1100L)
            } else {
                emitState(resolveBaselineState())
            }
        }
    }

    fun onFloatingCompanionTappedHappy() {
        isRestMode = false
        resetInactivityTimer()
        if (!isListening && !isSpeaking && !isProcessing) {
            launchOneShot(LunariAnimationState.HAPPY, 2200L)
        }
    }

    fun triggerState(
        target: LunariAnimationState,
        durationOverrideMs: Long? = null
    ) {
        resetInactivityTimer()
        val current = _state.value
        // Prevent lower-priority triggers from interrupting active mic/audio unless explicitly forced back to IDLE/SLEEP
        if ((isListening || isSpeaking) && target.priority < current.priority && target != LunariAnimationState.IDLE) {
            return
        }

        when (target) {
            LunariAnimationState.IDLE -> {
                isRestMode = false
                oneShotJob?.cancel()
                oneShotJob = null
                emitState(LunariAnimationState.IDLE)
            }
            LunariAnimationState.SLEEP -> {
                isRestMode = true
                oneShotJob?.cancel()
                oneShotJob = null
                if (!isListening && !isSpeaking && !isProcessing) {
                    emitState(LunariAnimationState.SLEEP)
                }
            }
            LunariAnimationState.LISTENING,
            LunariAnimationState.SPEAKING,
            LunariAnimationState.THINKING -> {
                isRestMode = false
                oneShotJob?.cancel()
                oneShotJob = null
                emitState(target)
            }
            LunariAnimationState.SPIN,
            LunariAnimationState.HAPPY,
            LunariAnimationState.SAD,
            LunariAnimationState.SURPRISED,
            LunariAnimationState.EXCITED -> {
                isRestMode = false
                launchOneShot(target, durationOverrideMs ?: target.defaultDurationMs)
            }
        }
    }

    fun resetInactivityTimer() {
        inactivityJob?.cancel()
        inactivityJob = scope.launch {
            delay(inactivitySleepDelayMs)
            if (!isListening && !isSpeaking && !isProcessing && oneShotJob?.isActive != true) {
                emitState(LunariAnimationState.SLEEP)
            }
        }
    }

    fun release() {
        oneShotJob?.cancel()
        oneShotJob = null
        inactivityJob?.cancel()
        inactivityJob = null
    }

    private fun launchOneShot(target: LunariAnimationState, durationMs: Long) {
        val current = _state.value
        if (oneShotJob?.isActive == true && target.priority < current.priority) {
            return
        }
        oneShotJob?.cancel()
        emitState(target)
        oneShotJob = scope.launch {
            delay(durationMs)
            oneShotJob = null
            emitState(resolveBaselineState())
        }
    }

    private fun emitResolvedOr(fallback: LunariAnimationState) {
        val baseline = resolveBaselineState()
        emitState(if (baseline == LunariAnimationState.IDLE) fallback else baseline)
    }

    private fun resolveBaselineState(): LunariAnimationState = when {
        isListening -> LunariAnimationState.LISTENING
        isSpeaking -> LunariAnimationState.SPEAKING
        isProcessing -> LunariAnimationState.THINKING
        isRestMode -> LunariAnimationState.SLEEP
        else -> LunariAnimationState.IDLE
    }

    private fun emitState(next: LunariAnimationState) {
        if (_state.value != next) {
            _state.value = next
            onStateChanged(next)
        }
    }

    companion object {
        private val SAD_CUES = listOf(
            "turut berduka", "maaf ya", "sedih", "kecewa", "berat sekali",
            "lelah", "menangis", "sorry to hear", "gagal", "tidak apa-apa menangis"
        )
        private val EXCITED_CUES = listOf(
            "selamat!", "keren!", "luar biasa", "hebat!", "berhasil",
            "congratulations", "awesome!", "semangat!", "yeay", "hore"
        )

        fun detectReactionFromResponse(text: String, usedTools: Boolean): LunariAnimationState {
            val lower = text.lowercase()
            return when {
                usedTools || EXCITED_CUES.any { it in lower } -> LunariAnimationState.EXCITED
                SAD_CUES.any { it in lower } -> LunariAnimationState.SAD
                else -> LunariAnimationState.HAPPY
            }
        }
    }
}
