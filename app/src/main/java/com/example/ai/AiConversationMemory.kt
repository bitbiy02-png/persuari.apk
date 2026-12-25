package com.example.ai

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val MEMORY_TAG = "AiConversationMemory"
private const val HISTORY_FILE_NAME = "lunari_chat_history_v1.json"
private const val MAX_PERSISTED_MESSAGES = 24
private const val MAX_CONTEXT_TURNS = 6
private const val MAX_CONTEXT_CHARS = 3_200
private const val MAX_SUMMARY_CHARS = 420
private const val MAX_SINGLE_MESSAGE_CHARS = 700

data class PreparedConversationContext(
    val recentMessages: List<AiChatMessage>,
    val rollingSummary: String
)

data class PersistedConversationState(
    val messages: List<AiChatMessage> = emptyList(),
    val summary: String = "",
    val language: AiSpeechLanguage = AiSpeechLanguage.INDONESIAN,
    val autoSpeakEnabled: Boolean = true
)

object AiConversationMemory {

    private val TOOL_INTENT_KEYWORDS = listOf(
        "tugas", "todo", "to-do", "task", "jadwal", "kalender",
        "jurnal", "journal", "catatan", "note", "artikel", "article",
        "koleksi", "collection",
        "cari", "search", "temukan", "find", "buka", "open", "pergi ke",
        "halaman", "layar", "screen", "ringkas", "ringkasan", "summary",
        "statistik", "stat", "berapa", "daftar", "list", "buat", "tambah",
        "simpan", "create", "add", "hapus", "delete", "buang", "ubah",
        "edit", "ganti", "selesai", "centang", "complete", "done",
        "home", "pustaka", "library", "jelajah", "explore", "profil",
        "profile", "galeri", "gallery", "browser", "produktivitas",
        "wishlist", "impian", "dream", "wish", "pengingat", "agenda",
        "persuari", "semesta",
        // School & Learning Ecosystem keywords
        "pelajaran", "mapel", "mata pelajaran", "sekolah", "kuliah", "kelas",
        "besok", "hari ini", "senin", "selasa", "rabu", "kamis", "jumat", "sabtu", "minggu",
        "ujian", "ulangan", "pr", "deadline", "cornell", "materi", "pdf", "ocr",
        "rangkum", "jelaskan", "belajar", "kuis", "asesmen", "latihan", "revisi",
        "internet", "referensi", "sumber", "wikipedia", "arsip belajar",
        "schedule", "subject", "exam", "homework", "study", "quiz"
    )

    fun requiresAppTools(
        prompt: String,
        recentMessages: List<AiChatMessage>,
        hasPendingAction: Boolean
    ): Boolean {
        if (hasPendingAction) return true
        val normalized = prompt.lowercase()
        if (TOOL_INTENT_KEYWORDS.any { keyword -> keyword in normalized }) {
            return true
        }
        // Short follow-ups right after a tool-backed assistant turn keep tool routing available
        val wordCount = normalized.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val lastAssistantHadTool = recentMessages
            .lastOrNull { it.role == AiChatRole.ASSISTANT }
            ?.toolBadge
            ?.isNotBlank() == true
        return wordCount <= 5 && lastAssistantHadTool
    }

    fun prepareContext(
        allMessages: List<AiChatMessage>,
        existingSummary: String,
        maxRecentTurns: Int = MAX_CONTEXT_TURNS,
        maxTotalChars: Int = MAX_CONTEXT_CHARS
    ): PreparedConversationContext {
        val clean = deduplicateAdjacent(
            allMessages.filter { !it.isStreaming && (it.text.isNotBlank() || !it.imagePath.isNullOrBlank()) }
        )
        if (clean.isEmpty()) {
            return PreparedConversationContext(
                recentMessages = emptyList(),
                rollingSummary = existingSummary.trim().take(MAX_SUMMARY_CHARS)
            )
        }

        val olderCount = (clean.size - maxRecentTurns).coerceAtLeast(0)
        val olderMessages = if (olderCount > 0) clean.take(olderCount) else emptyList()
        val recentRaw = clean.takeLast(maxRecentTurns)

        val updatedSummary = if (olderMessages.isNotEmpty()) {
            buildRollingSummary(existingSummary, olderMessages)
        } else {
            existingSummary.trim().take(MAX_SUMMARY_CHARS)
        }

        // Enforce character budget from most recent backward while keeping chronological order
        var remainingBudget = (maxTotalChars - updatedSummary.length).coerceAtLeast(600)
        val budgetedReversed = ArrayList<AiChatMessage>(recentRaw.size)
        for (msg in recentRaw.asReversed()) {
            val trimmedText = msg.text.trim().let { text ->
                if (text.length > MAX_SINGLE_MESSAGE_CHARS) {
                    text.take(MAX_SINGLE_MESSAGE_CHARS - 3).trimEnd() + "..."
                } else {
                    text
                }
            }
            if (trimmedText.length <= remainingBudget || budgetedReversed.isEmpty()) {
                val capped = if (trimmedText.length > remainingBudget) {
                    trimmedText.take(remainingBudget.coerceAtLeast(120))
                } else {
                    trimmedText
                }
                budgetedReversed.add(msg.copy(text = capped))
                remainingBudget = (remainingBudget - capped.length).coerceAtLeast(0)
            } else {
                break
            }
        }

        return PreparedConversationContext(
            recentMessages = budgetedReversed.asReversed(),
            rollingSummary = updatedSummary
        )
    }

    fun deduplicateAdjacent(messages: List<AiChatMessage>): List<AiChatMessage> {
        if (messages.size <= 1) return messages
        val result = ArrayList<AiChatMessage>(messages.size)
        for (msg in messages) {
            val prev = result.lastOrNull()
            val sameTurn = prev != null &&
                prev.role == msg.role &&
                prev.text.trim().equals(msg.text.trim(), ignoreCase = true) &&
                prev.imagePath == msg.imagePath
            if (!sameTurn) {
                result.add(msg)
            }
        }
        return result
    }

    fun buildRollingSummary(
        previousSummary: String,
        prunedMessages: List<AiChatMessage>
    ): String {
        val highlights = LinkedHashSet<String>()
        if (previousSummary.isNotBlank()) {
            previousSummary.split(" | ")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .forEach { highlights.add(it) }
        }
        for (msg in prunedMessages) {
            val baseText = msg.text.replace(Regex("\\s+"), " ").trim()
            val singleLine = when {
                baseText.isNotBlank() && !msg.imagePath.isNullOrBlank() -> "[Foto] $baseText"
                baseText.isNotBlank() -> baseText
                !msg.imagePath.isNullOrBlank() -> "[Foto terlampir]"
                else -> ""
            }
            if (singleLine.isBlank()) continue
            val prefix = if (msg.role == AiChatRole.USER) "User:" else "Lunari:"
            val snippet = if (singleLine.length > 72) {
                singleLine.take(69).trimEnd() + "..."
            } else {
                singleLine
            }
            highlights.add("$prefix $snippet")
        }
        val combined = highlights.toList().takeLast(5).joinToString(" | ")
        return if (combined.length > MAX_SUMMARY_CHARS) {
            combined.takeLast(MAX_SUMMARY_CHARS)
        } else {
            combined
        }
    }

    /**
     * Builds a concise context snippet from Mode 1 (Normal Chat) to seed Mode 2 (Gemini Live)
     * without transferring unbounded history.
     */
    fun buildLiveContextInstruction(
        messages: List<AiChatMessage>,
        existingSummary: String,
        maxChars: Int = 720
    ): String {
        val prepared = prepareContext(
            allMessages = messages,
            existingSummary = existingSummary,
            maxRecentTurns = 4,
            maxTotalChars = maxChars
        )
        val parts = ArrayList<String>(5)
        if (prepared.rollingSummary.isNotBlank()) {
            parts.add("Ringkasan sebelumnya: ${prepared.rollingSummary}")
        }
        prepared.recentMessages.forEach { msg ->
            val speaker = if (msg.role == AiChatRole.USER) "Pengguna" else "Lunari"
            val line = msg.text.replace(Regex("\\s+"), " ").trim().take(120)
            if (line.isNotBlank()) {
                parts.add("$speaker: $line")
            }
        }
        return parts.joinToString("\n").take(maxChars)
    }

    /**
     * Merges finalized Live Call transcripts back into unified Lunari memory (for Mode 1 Gemini Flash),
     * preserving continuity across calls and app restarts while deduplicating adjacent messages.
     */
    fun mergeLiveCallTranscripts(
        existingMessages: List<AiChatMessage>,
        existingSummary: String,
        liveTurns: List<LiveTranscriptLine>
    ): PreparedConversationContext {
        val finalizedLive = liveTurns
            .filter { !it.isPartial && it.text.isNotBlank() }
            .map { line ->
                AiChatMessage(
                    id = "live_${line.id}",
                    role = line.role,
                    text = line.text.trim(),
                    timestampMillis = line.timestampMillis,
                    isStreaming = false,
                    toolBadge = if (line.role == AiChatRole.ASSISTANT) "Live Call" else null
                )
            }
        if (finalizedLive.isEmpty()) {
            return prepareContext(existingMessages, existingSummary)
        }
        val combined = deduplicateAdjacent(existingMessages + finalizedLive)
            .takeLast(MAX_PERSISTED_MESSAGES)
        val updatedSummary = buildRollingSummary(existingSummary, finalizedLive)
        return PreparedConversationContext(
            recentMessages = combined,
            rollingSummary = updatedSummary
        )
    }

    suspend fun loadPersisted(context: Context): PersistedConversationState = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, HISTORY_FILE_NAME)
            if (!file.exists()) return@withContext PersistedConversationState()
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return@withContext PersistedConversationState()
            val json = JSONObject(raw)
            val summary = json.optString("summary", "")
            val langTag = json.optString("language", AiSpeechLanguage.INDONESIAN.name)
            val language = runCatching { AiSpeechLanguage.valueOf(langTag) }
                .getOrDefault(AiSpeechLanguage.INDONESIAN)
            val autoSpeak = json.optBoolean("autoSpeakEnabled", true)
            val array = json.optJSONArray("messages") ?: JSONArray()
            val messages = ArrayList<AiChatMessage>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val text = obj.optString("text", "").trim()
                val imagePath = obj.optString("imagePath", "").takeIf { it.isNotBlank() }
                if (text.isBlank() && imagePath == null) continue
                val role = runCatching { AiChatRole.valueOf(obj.optString("role", "USER")) }
                    .getOrDefault(AiChatRole.USER)
                messages.add(
                    AiChatMessage(
                        id = obj.optString("id", "restored_$i"),
                        role = role,
                        text = text,
                        timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                        isStreaming = false,
                        toolBadge = obj.optString("toolBadge", "").takeIf { it.isNotBlank() },
                        imagePath = imagePath
                    )
                )
            }
            PersistedConversationState(
                messages = deduplicateAdjacent(messages).takeLast(MAX_PERSISTED_MESSAGES),
                summary = summary.take(MAX_SUMMARY_CHARS),
                language = language,
                autoSpeakEnabled = autoSpeak
            )
        } catch (e: Exception) {
            Log.w(MEMORY_TAG, "Failed to load persisted AI history", e)
            PersistedConversationState()
        }
    }

    suspend fun savePersisted(
        context: Context,
        messages: List<AiChatMessage>,
        summary: String,
        language: AiSpeechLanguage,
        autoSpeakEnabled: Boolean
    ) = withContext(Dispatchers.IO) {
        try {
            val clean = deduplicateAdjacent(
                messages.filter { !it.isStreaming && (it.text.isNotBlank() || !it.imagePath.isNullOrBlank()) }
            ).takeLast(MAX_PERSISTED_MESSAGES)

            val root = JSONObject().apply {
                put("summary", summary.take(MAX_SUMMARY_CHARS))
                put("language", language.name)
                put("autoSpeakEnabled", autoSpeakEnabled)
                put(
                    "messages",
                    JSONArray().apply {
                        clean.forEach { msg ->
                            put(
                                JSONObject().apply {
                                    put("id", msg.id)
                                    put("role", msg.role.name)
                                    put("text", msg.text)
                                    put("timestampMillis", msg.timestampMillis)
                                    if (!msg.toolBadge.isNullOrBlank()) {
                                        put("toolBadge", msg.toolBadge)
                                    }
                                    if (!msg.imagePath.isNullOrBlank()) {
                                        put("imagePath", msg.imagePath)
                                    }
                                }
                            )
                        }
                    }
                )
            }

            val target = File(context.filesDir, HISTORY_FILE_NAME)
            val tmp = File(context.filesDir, "$HISTORY_FILE_NAME.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(root.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (e: Exception) {
            Log.w(MEMORY_TAG, "Failed to persist AI history", e)
        }
    }

    suspend fun clearPersisted(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            File(context.filesDir, HISTORY_FILE_NAME).delete()
            File(context.filesDir, "$HISTORY_FILE_NAME.tmp").delete()
        }
    }
}
