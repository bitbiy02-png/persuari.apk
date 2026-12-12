package com.example.ai

import android.content.Context
import java.util.Locale

/**
 * Core prebuilt Gemini voices shared identically by BOTH:
 * - Gemini 3.8 Flash-Lite TTS (`gemini-3.8-flash-lite-tts` / `gemini-3.8-flash-tts`)
 * - Gemini Live API (`gemini-2.5-flash-native-audio-preview-12-2025` / `gemini-3.1-flash-live-preview`)
 *
 * Choosing a shared prebuilt voice guarantees 100% consistent Lunari vocal identity across
 * AI Chat speech playback, voice previews, spoken feedback, and real-time Live Call.
 */
enum class LunariVoicePreset(
    val geminiVoiceName: String,
    val displayName: String,
    val characterDescription: String
) {
    ACHIRD(
        geminiVoiceName = "Achird",
        displayName = "Achird • Hangat & Kalem",
        characterDescription = "Pria muda Indonesia yang santai, ramah, hangat, dan akrab (Default)"
    ),
    UMBRIEL(
        geminiVoiceName = "Umbriel",
        displayName = "Umbriel • Tenang & Teduh",
        characterDescription = "Suara pria rendah yang teduh, rileks, dan nyaman didengar"
    ),
    ALGIEBA(
        geminiVoiceName = "Algieba",
        displayName = "Algieba • Halus & Jernih",
        characterDescription = "Artikulasi halus, stabil, dan jernih untuk penjelasan panjang"
    ),
    ZUBENELGENUBI(
        geminiVoiceName = "Zubenelgenubi",
        displayName = "Zubenelgenubi • Kasual & Akrab",
        characterDescription = "Gaya bicara santai dan bersahabat seperti teman dekat"
    ),
    SCHEDAR(
        geminiVoiceName = "Schedar",
        displayName = "Schedar • Seimbang & Rapi",
        characterDescription = "Ritme teratur, seimbang, dan jelas"
    );

    companion object {
        fun fromVoiceName(rawName: String?): LunariVoicePreset =
            entries.firstOrNull { it.geminiVoiceName.equals(rawName, ignoreCase = true) } ?: ACHIRD
    }
}

data class LunariVoiceSettings(
    val preset: LunariVoicePreset = LunariVoicePreset.ACHIRD,
    val speakingSpeed: Float = DEFAULT_SPEAKING_SPEED,
    val volume: Float = DEFAULT_VOLUME,
    val preferGeminiStreamingTts: Boolean = true
) {
    fun clamped(): LunariVoiceSettings = copy(
        speakingSpeed = speakingSpeed.coerceIn(MIN_SPEAKING_SPEED, MAX_SPEAKING_SPEED),
        volume = volume.coerceIn(MIN_VOLUME, MAX_VOLUME)
    )

    val speedLabel: String
        get() = String.format(Locale.US, "%.2fx", speakingSpeed)

    val volumePercent: Int
        get() = (volume * 100f).toInt().coerceIn(20, 100)

    /**
     * Generates prosody cues aligned with the user's attached audio reference
     * (warm young Indonesian male, relaxed tempo, friendly calm tone, clear natural pauses).
     */
    fun buildSpeechStyleDirective(language: AiSpeechLanguage): String {
        val paceDescriptor = when {
            speakingSpeed <= 0.92f -> "relaxed, slightly unhurried conversational pace"
            speakingSpeed >= 1.12f -> "brisk, clear, upbeat conversational pace"
            else -> "natural, relaxed medium conversational pace"
        }
        return if (language == AiSpeechLanguage.INDONESIAN) {
            "Speak in warm, calm, friendly young-adult Indonesian male conversational tone at a $paceDescriptor with gentle natural pauses and clear articulation."
        } else {
            "Speak in a warm, calm, friendly young-adult conversational male tone at a $paceDescriptor with clear phrasing and approachable warmth."
        }
    }

    companion object {
        const val MIN_SPEAKING_SPEED = 0.85f
        const val MAX_SPEAKING_SPEED = 1.20f
        const val DEFAULT_SPEAKING_SPEED = 1.00f

        const val MIN_VOLUME = 0.20f
        const val MAX_VOLUME = 1.00f
        const val DEFAULT_VOLUME = 0.92f

        const val CUSTOM_VOICE_LIVE_LIMITATION_NOTE =
            "Semua suara di atas memakai suara prebuilt resmi yang sama persis di Chat AI dan Live Call. Custom Voice ID tidak tersedia di Live Call karena Gemini Live API hanya mendukung suara prebuilt resmi."
    }
}

object LunariVoiceSettingsStore {
    private const val PREFS_NAME = "lunari_voice_settings"
    private const val KEY_VOICE_NAME = "voice_name"
    private const val KEY_SPEED = "speaking_speed"
    private const val KEY_VOLUME = "volume"
    private const val KEY_PREFER_GEMINI_TTS = "prefer_gemini_tts"

    fun load(context: Context): LunariVoiceSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val preset = LunariVoicePreset.fromVoiceName(prefs.getString(KEY_VOICE_NAME, null))
        val speed = prefs.getFloat(KEY_SPEED, LunariVoiceSettings.DEFAULT_SPEAKING_SPEED)
        val volume = prefs.getFloat(KEY_VOLUME, LunariVoiceSettings.DEFAULT_VOLUME)
        val preferGemini = prefs.getBoolean(KEY_PREFER_GEMINI_TTS, true)
        return LunariVoiceSettings(
            preset = preset,
            speakingSpeed = speed,
            volume = volume,
            preferGeminiStreamingTts = preferGemini
        ).clamped()
    }

    fun save(context: Context, settings: LunariVoiceSettings): LunariVoiceSettings {
        val safe = settings.clamped()
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VOICE_NAME, safe.preset.geminiVoiceName)
            .putFloat(KEY_SPEED, safe.speakingSpeed)
            .putFloat(KEY_VOLUME, safe.volume)
            .putBoolean(KEY_PREFER_GEMINI_TTS, safe.preferGeminiStreamingTts)
            .apply()
        return safe
    }

    fun reset(context: Context): LunariVoiceSettings {
        val defaults = LunariVoiceSettings()
        return save(context, defaults)
    }
}
