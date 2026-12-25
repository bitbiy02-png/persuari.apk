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
    ACHERNAR(
        geminiVoiceName = "Achernar",
        displayName = "Achernar • Lembut & Tenang",
        characterDescription = "Perempuan Indonesia yang lembut, tenang, hangat, cerdas, dan alami (Default)"
    ),
    ACHIRD(
        geminiVoiceName = "Achird",
        displayName = "Achird • Hangat & Kalem",
        characterDescription = "Pria muda Indonesia yang santai, ramah, hangat, dan akrab"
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
            entries.firstOrNull { it.geminiVoiceName.equals(rawName, ignoreCase = true) } ?: ACHERNAR
    }
}

data class LunariVoiceSettings(
    val preset: LunariVoicePreset = LunariVoicePreset.ACHERNAR,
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
     * Generates prosody cues aligned with Lunari's Achernar voice identity:
     * natural, soft, calm, intelligent, friendly female conversational tone.
     */
    fun buildSpeechStyleDirective(language: AiSpeechLanguage): String {
        val paceDescriptor = when {
            speakingSpeed <= 0.92f -> "relaxed, slightly unhurried conversational pace"
            speakingSpeed >= 1.12f -> "brisk, clear, upbeat conversational pace"
            else -> "natural, gentle medium conversational pace"
        }
        return if (language == AiSpeechLanguage.INDONESIAN) {
            "Speak in a soft, calm, warm, intelligent, and friendly young Indonesian female conversational tone (non-robotic) at a $paceDescriptor with gentle natural pauses and clear articulation."
        } else {
            "Speak in a soft, calm, warm, intelligent, and friendly female conversational tone (non-robotic) at a $paceDescriptor with clear phrasing and gentle warmth."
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
            "Suara utama Lunari menggunakan suara perempuan prebuilt resmi Achernar yang sama di Chat AI dan Live Call. Jika Achernar gagal dimuat di perangkat/server, aplikasi tidak akan menggantinya diam-diam dengan suara lain."
    }
}

object LunariVoiceSettingsStore {
    private const val PREFS_NAME = "lunari_voice_settings"
    private const val KEY_VOICE_NAME = "voice_name"
    private const val KEY_SPEED = "speaking_speed"
    private const val KEY_VOLUME = "volume"
    private const val KEY_PREFER_GEMINI_TTS = "prefer_gemini_tts"
    private const val KEY_MIGRATED_ACHERNAR_V1 = "migrated_to_achernar_v1"

    fun load(context: Context): LunariVoiceSettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawSavedVoice = prefs.getString(KEY_VOICE_NAME, null)
        val migrated = prefs.getBoolean(KEY_MIGRATED_ACHERNAR_V1, false)
        val preset = if (!migrated && (rawSavedVoice == null || rawSavedVoice.equals("Achird", ignoreCase = true))) {
            prefs.edit()
                .putString(KEY_VOICE_NAME, LunariVoicePreset.ACHERNAR.geminiVoiceName)
                .putBoolean(KEY_MIGRATED_ACHERNAR_V1, true)
                .apply()
            LunariVoicePreset.ACHERNAR
        } else {
            if (!migrated) {
                prefs.edit().putBoolean(KEY_MIGRATED_ACHERNAR_V1, true).apply()
            }
            LunariVoicePreset.fromVoiceName(rawSavedVoice)
        }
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
            .putBoolean(KEY_MIGRATED_ACHERNAR_V1, true)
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
