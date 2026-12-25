package com.example.ai

import androidx.annotation.DrawableRes
import com.example.R

enum class MascotExpression(
    val statusLabelId: String,
    @DrawableRes val drawableRes: Int
) {
    IDLE("Online • Siap menemani", R.drawable.mascot_idle),
    LISTENING("Mendengarkan suaramu...", R.drawable.mascot_listening),
    THINKING("Sedang berpikir...", R.drawable.mascot_thinking),
    TALKING("Sedang berbicara...", R.drawable.mascot_talking),
    HAPPY("Senang membantumu!", R.drawable.mascot_happy),
    SURPRISED("Wah, ada sesuatu!", R.drawable.mascot_surprised),
    EXCITED("Berhasil! Semangat!", R.drawable.mascot_excited),
    SLEEPING("Sedang beristirahat (Zzz)", R.drawable.mascot_sleeping),
    GREETING("Halo! Aku Lunari", R.drawable.mascot_greeting)
}

enum class AiChatRole {
    USER,
    ASSISTANT
}

enum class AiRequestPhase {
    IDLE,
    SENDING,
    THINKING,
    STREAMING
}

enum class AiSpeechLanguage(
    val bcp47Tag: String,
    val displayLabel: String
) {
    INDONESIAN("id-ID", "ID"),
    ENGLISH("en-US", "EN")
}

data class AiChatMessage(
    val id: String,
    val role: AiChatRole,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false,
    val toolBadge: String? = null,
    val imagePath: String? = null
)

data class AiTurnMetrics(
    val modelUsed: String,
    val timeToFirstTokenMs: Long,
    val totalDurationMs: Long,
    val apiRequestCount: Int,
    val historyMessagesSent: Int,
    val usedTools: Boolean,
    val cancelled: Boolean = false
)

sealed interface PendingAiAction {
    val summaryTitle: String
    val summaryDescription: String

    data class DeleteTodo(
        val taskId: Long,
        val taskTitle: String
    ) : PendingAiAction {
        override val summaryTitle: String = "Konfirmasi Hapus Tugas"
        override val summaryDescription: String =
            "Lunari meminta izinmu sebelum menghapus tugas “$taskTitle”."
    }

    data class EditTodo(
        val taskId: Long,
        val currentTitle: String,
        val newTitle: String,
        val newNotes: String,
        val newPriority: String
    ) : PendingAiAction {
        override val summaryTitle: String = "Konfirmasi Ubah Tugas"
        override val summaryDescription: String =
            "Perbarui tugas “$currentTitle” menjadi “$newTitle” (Prioritas: $newPriority)?"
    }

    data class CreateCalendarEvent(
        val title: String,
        val description: String,
        val dateMillis: Long,
        val timeLabel: String,
        val category: String
    ) : PendingAiAction {
        override val summaryTitle: String = "Konfirmasi Tambah Jadwal"
        override val summaryDescription: String =
            "Tambahkan jadwal “$title”${if (timeLabel.isNotBlank()) " pukul $timeLabel" else ""} ke Kalender?"
    }

    data class CreateWishlistItem(
        val title: String,
        val description: String,
        val reason: String,
        val targetTimeLabel: String
    ) : PendingAiAction {
        override val summaryTitle: String = "Konfirmasi Tambah Wishlist"
        override val summaryDescription: String =
            "Simpan impian/wishlist “$title” ke My Little Dream Wall?"
    }
}

data class AiAssistantUiState(
    val isOpen: Boolean = false,
    val isFloatingMinimized: Boolean = false,
    val isFloatingBubbleHidden: Boolean = false,
    val isLunariViewEnabled: Boolean = true,
    val isPopupExpanded: Boolean = false,
    val mascotExpression: MascotExpression = MascotExpression.IDLE,
    val animationState: LunariAnimationState = LunariAnimationState.IDLE,
    val isRestModeEnabled: Boolean = false,
    val requestPhase: AiRequestPhase = AiRequestPhase.IDLE,
    val isThinking: Boolean = false,
    val isListening: Boolean = false,
    val isRecordingFallbackAudio: Boolean = false,
    val isSpeaking: Boolean = false,
    val isTtsPaused: Boolean = false,
    val autoSpeakEnabled: Boolean = true,
    val speechAmplitude: Float = 0f,
    val language: AiSpeechLanguage = AiSpeechLanguage.INDONESIAN,
    val inputDraft: String = "",
    val partialTranscript: String = "",
    val voiceStatusText: String? = null,
    val micError: String? = null,
    val errorMessage: String? = null,
    val lastFailedPrompt: String? = null,
    val lastFailedImagePath: String? = null,
    val pendingImagePath: String? = null,
    val isPreparingImage: Boolean = false,
    val messages: List<AiChatMessage> = emptyList(),
    val conversationSummary: String = "",
    val pendingAction: PendingAiAction? = null,
    val activeSpeakingMessageId: String? = null,
    val lastTurnMetrics: AiTurnMetrics? = null,
    val voiceSettings: LunariVoiceSettings = LunariVoiceSettings(),
    val isVoiceSettingsOpen: Boolean = false,
    val isPreviewingVoice: Boolean = false,
    val activeTtsEngineLabel: String = ""
)
