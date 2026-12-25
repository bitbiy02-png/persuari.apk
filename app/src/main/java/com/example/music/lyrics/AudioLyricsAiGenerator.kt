package com.example.music.lyrics

import android.content.Context
import android.util.Log
import com.example.data.local.MediaItemEntity
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Approach 2: Direct Audio Vocal Transcription & Synced LRC Generation via Firebase AI Logic.
 * Used automatically when local metadata/LRCLIB lookup cannot find lyrics for a track.
 * Reads the actual local audio file (up to 18 MB) so vocals—even quiet, reverbed, or acoustic
 * passages—are transcribed directly with LRC timestamps rather than guessing or hallucinating.
 */
object AudioLyricsAiGenerator {

    private const val TAG = "AudioLyricsAiGen"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val MAX_INLINE_AUDIO_BYTES = 18 * 1024 * 1024L
    private const val PRIMARY_TIMEOUT_MS = 28_000L
    private const val FALLBACK_TIMEOUT_MS = 24_000L

    private val lyricsSchema: Schema by lazy {
        Schema.obj(
            mapOf(
                "instrumental" to Schema.boolean(description = "True only if track has no sung or spoken lyrics at all"),
                "synced_lrc" to Schema.string(description = "Full song lyrics in valid LRC format with [mm:ss.xx] timestamps matching vocals"),
                "plain_lyrics" to Schema.string(description = "Clean plain text lyrics without timestamps, line by line")
            )
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                responseMimeType = "application/json"
                responseSchema = lyricsSchema
                maxOutputTokens = 4096
                temperature = 0.2f
            }
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                responseMimeType = "application/json"
                responseSchema = lyricsSchema
                maxOutputTokens = 4096
                temperature = 0.2f
            }
        )
    }

    suspend fun generateLyricsOrNull(
        context: Context,
        track: MediaItemEntity,
        metadata: ResolvedTrackMetadata
    ): LrcLibRecord? = withContext(Dispatchers.IO) {
        // Safely skip when FirebaseApp is not initialized (e.g., JVM/Robolectric unit tests)
        val hasFirebase = runCatching { FirebaseApp.getApps(context.applicationContext).isNotEmpty() }
            .getOrDefault(false)
        if (!hasFirebase) return@withContext null

        val file = track.filePath.takeIf { it.isNotBlank() }?.let(::File) ?: return@withContext null
        if (!file.exists() || !file.canRead() || file.length() <= 0L) return@withContext null
        if (file.length() > MAX_INLINE_AUDIO_BYTES) {
            Log.i(TAG, "Audio file ${file.name} (${file.length()} bytes) exceeds 18 MB inline AI limit")
            return@withContext null
        }

        val mimeType = resolveAudioMimeType(file.extension)
        val audioBytes = runCatching { file.readBytes() }.getOrNull() ?: return@withContext null
        if (audioBytes.isEmpty()) return@withContext null

        val durHint = if (metadata.durationSeconds > 0) {
            "Durasi audio: sekitar ${metadata.durationSeconds} detik (${metadata.durationSeconds / 60}m ${metadata.durationSeconds % 60}d)."
        } else ""

        val promptText = buildString {
            appendLine("Dengarkan rekaman audio musik ini secara cermat dari awal hingga akhir.")
            appendLine("Transkripsikan lirik yang BENAR-BENAR dinyanyikan oleh vokal di audio ini (perhatikan bagian pelan, gema/reverb, akustik, atau vokal latar yang jelas).")
            if (metadata.title.isNotBlank()) {
                appendLine("Metadata referensi — Judul: \"${metadata.title}\", Artis: \"${metadata.artist.ifBlank { "Tidak diketahui" }}\".")
            }
            if (durHint.isNotBlank()) appendLine(durHint)
            appendLine("Aturan ketat:")
            appendLine("1. Hasilkan `synced_lrc` dalam format LRC valid `[mm:ss.xx]Baris lirik` dengan stempel waktu akurat sesuai momen vokal mulai bernyanyi.")
            appendLine("2. Jangan mengarang baris lirik jika tidak terdengar di audio. Jika seluruh lagu hanya musik instrumental tanpa vokal, isi `instrumental = true` dan kosongkan `synced_lrc` serta `plain_lyrics`.")
            appendLine("3. Hasilkan juga `plain_lyrics` bersih tanpa stempel waktu, satu baris per frasa lirik.")
        }

        val input: Content = content("user") {
            inlineData(audioBytes, mimeType)
            text(promptText)
        }

        val rawJson = runCatching {
            com.example.ai.AppCheckConfig.withTokenRetry(context) {
                callWithFallback(input)
            }
        }.getOrElse { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "AI audio lyrics generation failed for ${metadata.title}", err)
            return@withContext null
        }

        parseAiLyricsJson(rawJson, metadata)
    }

    internal fun parseAiLyricsJson(
        rawJson: String,
        metadata: ResolvedTrackMetadata
    ): LrcLibRecord? {
        val cleaned = rawJson.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (cleaned.isBlank()) return null

        val obj = runCatching { JSONObject(cleaned) }.getOrNull() ?: return null
        val instrumental = obj.optBoolean("instrumental", false)
        if (instrumental) {
            return LrcLibRecord(
                trackName = metadata.title,
                artistName = metadata.artist,
                albumName = metadata.album,
                durationSeconds = metadata.durationSeconds,
                instrumental = true
            )
        }

        val rawSynced = obj.optString("synced_lrc", "").trim()
        val rawPlain = obj.optString("plain_lyrics", "").trim()

        val parsed = LrcParser.parse(rawSynced, rawPlain)
        if (parsed.isEmpty) return null

        // Clamp synced timestamps within plausible duration if duration is known
        val maxDurationMs = if (metadata.durationSeconds > 0) (metadata.durationSeconds + 5) * 1000L else Long.MAX_VALUE
        val cleanSynced = if (parsed.isSynced) {
            parsed.syncedLines
                .filter { it.text.isNotBlank() && it.timeMs <= maxDurationMs }
                .joinToString("\n") { line ->
                    val min = line.timeMs / 60_000L
                    val sec = (line.timeMs % 60_000L) / 1_000L
                    val centis = (line.timeMs % 1_000L) / 10L
                    String.format(Locale.US, "[%02d:%02d.%02d]%s", min, sec, centis, line.text)
                }
        } else ""

        val cleanPlain = rawPlain.ifBlank { parsed.plainLines.joinToString("\n") }
        if (cleanSynced.isBlank() && cleanPlain.isBlank()) return null

        return LrcLibRecord(
            trackName = metadata.title,
            artistName = metadata.artist,
            albumName = metadata.album,
            durationSeconds = metadata.durationSeconds,
            instrumental = false,
            plainLyrics = cleanPlain,
            syncedLyrics = cleanSynced
        )
    }

    private suspend fun callWithFallback(input: Content): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                streamJson(primaryModel, input)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "$PRIMARY_MODEL timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "$PRIMARY_MODEL hit transient error; failing over to $FALLBACK_MODEL", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            streamJson(fallbackModel, input)
        }
    }

    private suspend fun streamJson(model: GenerativeModel, input: Content): String {
        val sb = StringBuilder()
        model.generateContentStream(input).collect { chunk ->
            currentCoroutineContext().ensureActive()
            chunk.text?.let { sb.append(it) }
        }
        return sb.toString()
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || "400" in msg || "401" in msg || "403" in msg) return false
            return true
        }
        return false
    }

    internal fun resolveAudioMimeType(extension: String): String = when (extension.lowercase(Locale.US)) {
        "mp3" -> "audio/mpeg"
        "m4a", "mp4", "aac" -> "audio/mp4"
        "wav" -> "audio/wav"
        "ogg", "opus" -> "audio/ogg"
        "flac" -> "audio/flac"
        "webm" -> "audio/webm"
        else -> "audio/mpeg"
    }
}
