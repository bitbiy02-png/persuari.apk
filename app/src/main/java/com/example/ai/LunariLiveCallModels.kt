package com.example.ai

enum class LiveCallConnectionState {
    IDLE,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    DISCONNECTED,
    ERROR
}

enum class LiveAvatarState(val displayStatus: String) {
    IDLE("Siap berbicara"),
    CONNECTING("Menghubungkan Lunari..."),
    RECONNECTING("Menyambungkan ulang..."),
    LISTENING("Mendengarkan..."),
    THINKING("Sedang berpikir..."),
    SPEAKING("Lunari berbicara..."),
    INTERRUPTED("Menyimak kamu..."),
    HAPPY("Senang membantumu!"),
    DISCONNECTED("Panggilan terputus"),
    ERROR("Terjadi gangguan");

    fun toMascotExpression(): MascotExpression = when (this) {
        IDLE -> MascotExpression.IDLE
        CONNECTING, RECONNECTING -> MascotExpression.GREETING
        LISTENING -> MascotExpression.LISTENING
        THINKING -> MascotExpression.THINKING
        SPEAKING -> MascotExpression.TALKING
        INTERRUPTED -> MascotExpression.LISTENING
        HAPPY -> MascotExpression.HAPPY
        DISCONNECTED -> MascotExpression.SURPRISED
        ERROR -> MascotExpression.SURPRISED
    }

    fun toLunariAnimationState(): LunariAnimationState = when (this) {
        IDLE -> LunariAnimationState.IDLE
        CONNECTING, RECONNECTING -> LunariAnimationState.THINKING
        LISTENING -> LunariAnimationState.LISTENING
        THINKING -> LunariAnimationState.THINKING
        SPEAKING -> LunariAnimationState.SPEAKING
        INTERRUPTED -> LunariAnimationState.LISTENING
        HAPPY -> LunariAnimationState.HAPPY
        DISCONNECTED -> LunariAnimationState.SAD
        ERROR -> LunariAnimationState.SURPRISED
    }
}

enum class BubbleHorizontalEdge {
    LEFT,
    RIGHT
}

data class SharedPageContext(
    val sourceType: String = "browser",
    val title: String = "",
    val url: String = "",
    val excerpt: String = "",
    val hasUserConsent: Boolean = false
) {
    val isShareable: Boolean
        get() = hasUserConsent && (title.isNotBlank() || excerpt.isNotBlank() || url.isNotBlank())
}

data class LiveTranscriptLine(
    val id: String,
    val role: AiChatRole,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isPartial: Boolean = false
)

data class LiveCallMetrics(
    val modelUsed: String = "",
    val voiceName: String = LunariVoiceProfile.GEMINI_LIVE_VOICE_NAME,
    val connectionTimeMs: Long = 0L,
    val firstAudioResponseMs: Long = 0L,
    val lastTurnTtfaMs: Long = 0L,
    val lastTotalResponseLatencyMs: Long = 0L,
    val lastAudioProcessingDurationMs: Long = 0L,
    val lastReconnectionDurationMs: Long = 0L,
    val lastInterruptionLatencyMs: Long = 0L,
    val setupCompleteReceived: Boolean = false,
    val hasResumptionHandle: Boolean = false,
    val audioDropoutsCount: Int = 0,
    val reconnectAttempts: Int = 0,
    val sessionErrorsCount: Int = 0,
    val inputAudioPacketsSent: Long = 0L,
    val outputAudioChunksPlayed: Long = 0L,
    val resampledChunksCount: Long = 0L
)

/**
 * Vocal character derived from the user's attached audio reference
 * (WhatsApp_Audio_2026-12-04_at_10.03.36_PM_24a6edc3.mpeg):
 * - Warm, casual, articulate young-adult Indonesian male conversational delivery,
 *   relaxed medium tempo, approachable calm chest tone, friendly subtle wit.
 *
 * Gemini Live API provides 30 prebuilt HD voices via SpeechConfig(Voice); direct
 * arbitrary audio-file cloning is not natively supported. "Achird" (Friendly Male)
 * paired with explicit Indonesian prosody directives in systemInstruction delivers the
 * closest natural match across Live API sessions, while on-device TTS uses tuned
 * warm male pitch (0.95f) and conversational cadence (1.02f).
 */
object LunariVoiceProfile {
    const val GEMINI_LIVE_VOICE_NAME = "Achird"
    const val VOICE_IDENTITY_LABEL = "Achird • Pria Muda Hangat & Santai"
    const val TTS_PITCH_MULTIPLIER = 0.95f
    const val TTS_SPEECH_RATE = 1.02f
    const val VOICE_LIMITATION_NOTE =
        "Gemini Live API menggunakan suara prebuilt resmi ($GEMINI_LIVE_VOICE_NAME — ramah, hangat, pria muda) dengan instruksi intonasi yang disesuaikan terhadap audio referensi pengguna, karena kloning suara mentah dari berkas audio belum didukung langsung oleh endpoint Firebase AI Logic Live."
}

data class LiveCallUiState(
    val isScreenVisible: Boolean = false,
    val isFloatingBubbleActive: Boolean = false,
    val isMiniPanelExpanded: Boolean = false,
    val connectionState: LiveCallConnectionState = LiveCallConnectionState.IDLE,
    val avatarState: LiveAvatarState = LiveAvatarState.IDLE,
    val isMuted: Boolean = false,
    val isPaused: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val showTranscript: Boolean = true,
    val micPermissionGranted: Boolean = false,
    val externalAudioPaused: Boolean = false,
    val inputAmplitude: Float = 0f,
    val outputAmplitude: Float = 0f,
    val callDurationSeconds: Long = 0L,
    val statusBannerText: String = "Siap melakukan panggilan suara",
    val detailHintText: String? = null,
    val errorMessage: String? = null,
    val transcripts: List<LiveTranscriptLine> = emptyList(),
    val activeVoiceName: String = LunariVoiceProfile.GEMINI_LIVE_VOICE_NAME,
    val metrics: LiveCallMetrics = LiveCallMetrics()
) {
    val isCallActive: Boolean
        get() = connectionState == LiveCallConnectionState.CONNECTING ||
            connectionState == LiveCallConnectionState.CONNECTED ||
            connectionState == LiveCallConnectionState.RECONNECTING

    val shouldShowFloatingBubble: Boolean
        get() = isFloatingBubbleActive && (
            isCallActive ||
                connectionState == LiveCallConnectionState.ERROR ||
                connectionState == LiveCallConnectionState.DISCONNECTED
            )
}
