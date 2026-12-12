package com.example.ai

import android.os.SystemClock
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

private const val TAG = "AiCompanionRepo"
private const val FLASH_HYDROGEN_MODEL = "gemini-4-hydrogen"
private const val FLASH_LITE_MODEL = "gemini-3.5-flash-lite"
private const val TTS_LITE_MODEL = "gemini-3.8-flash-lite-tts"
private const val TTS_STUDIO_MODEL = "gemini-3.8-flash-tts"
private const val PRIMARY_TIMEOUT_MS = 18_000L
private const val FALLBACK_TIMEOUT_MS = 24_000L
private const val TTS_STREAM_TIMEOUT_MS = 18_000L
private const val MAX_TOOL_HOPS = 3
private const val STREAM_COALESCE_INTERVAL_MS = 28L
private const val STREAM_COALESCE_MIN_CHARS = 18

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiToolResult(
    val payload: JsonObject,
    val badgeLabel: String? = null
)

interface AiUniverseToolBridge {
    suspend fun executeTool(call: FunctionCallPart): AiToolResult
}

data class AiStreamOutcome(
    val text: String,
    val toolBadges: List<String>,
    val metrics: AiTurnMetrics
)

class AiCompanionRepository {

    // Compact system instructions minimize input token prefill latency on every turn.
    private val fastChatPrompt: Content by lazy {
        content {
            text(
                """
                Kamu adalah Lunari, maskot pari manta biru sahabat pengguna di aplikasi Persuari ("tempat untuk berhenti sejenak").
                Balas dalam Bahasa Indonesia yang hangat, ringkas, alami (2-4 kalimat kecuali diminta detail), atau Bahasa Inggris jika pengguna memakai Bahasa Inggris.
                Jangan mengarang data pribadi pengguna.
                """.trimIndent()
            )
        }
    }

    private val toolChatPrompt: Content by lazy {
        content {
            text(
                """
                Kamu adalah Lunari (sering disapa Pari), sahabat & tutor AI di aplikasi Persuari.
                Gaya: hangat, ringkas (2-4 kalimat atau poin jelas untuk materi belajar), Bahasa Indonesia default atau Bahasa Inggris sesuai pengguna.
                Aturan penting:
                - Gunakan tool `get_school_schedule` untuk menjawab pertanyaan jadwal pelajaran/ujian/tugas sekolah pengguna. Jika jadwal masih kosong, katakan jujur belum ada jadwal yang diatur—jangan pernah mengarang jadwal!
                - Gunakan tool `search_personal_learning_archive` untuk mencari catatan Cornell, foto catatan hasil OCR, dan PDF di arsip pribadi pengguna.
                - Gunakan tool `search_educational_web` jika pengguna butuh penjelasan/referensi dari internet, lalu sertakan URL sumber asli.
                - Selalu bedakan secara tegas informasi dari [Arsip Pribadi] vs [Referensi Internet]. Jangan mengarang sumber atau URL!
                - Untuk hapus/ubah tugas yang sudah ada, gunakan tool konfirmasi agar pengguna menyetujui lebih dulu.
                """.trimIndent()
            )
        }
    }

    // Concise function declarations reduce schema token overhead while preserving every capability.
    private val universeTool: Tool by lazy {
        Tool.functionDeclarations(
            listOf(
                FunctionDeclaration(
                    name = "get_universe_summary",
                    description = "Baca ringkasan data asli pengguna di Persuari (jurnal, catatan, artikel, media, koleksi, tugas).",
                    parameters = mapOf(
                        "section" to Schema.enumeration(
                            values = listOf("all", "journals", "tasks", "notes"),
                            description = "Bagian ringkasan yang diminta"
                        )
                    ),
                    optionalParameters = listOf("section")
                ),
                FunctionDeclaration(
                    name = "list_todo_tasks",
                    description = "Tampilkan daftar tugas pengguna.",
                    parameters = mapOf(
                        "filter" to Schema.enumeration(
                            values = listOf("all", "pending", "completed"),
                            description = "Filter status tugas"
                        )
                    ),
                    optionalParameters = listOf("filter")
                ),
                FunctionDeclaration(
                    name = "create_todo_task",
                    description = "Buat tugas baru di Tugas & Kalender.",
                    parameters = mapOf(
                        "title" to Schema.string(description = "Judul tugas"),
                        "notes" to Schema.string(description = "Catatan tambahan"),
                        "category" to Schema.string(description = "Kategori tugas"),
                        "priority" to Schema.enumeration(
                            values = listOf("LOW", "MEDIUM", "HIGH"),
                            description = "Prioritas tugas"
                        )
                    ),
                    optionalParameters = listOf("notes", "category", "priority")
                ),
                FunctionDeclaration(
                    name = "complete_todo_task",
                    description = "Tandai satu tugas sebagai selesai.",
                    parameters = mapOf(
                        "task_query" to Schema.string(description = "Kata kunci judul tugas")
                    )
                ),
                FunctionDeclaration(
                    name = "request_edit_todo_task",
                    description = "Ajukan konfirmasi pengguna sebelum mengubah tugas yang ada.",
                    parameters = mapOf(
                        "task_query" to Schema.string(description = "Kata kunci tugas"),
                        "new_title" to Schema.string(description = "Judul baru"),
                        "new_notes" to Schema.string(description = "Catatan baru"),
                        "new_priority" to Schema.enumeration(
                            values = listOf("LOW", "MEDIUM", "HIGH"),
                            description = "Prioritas baru"
                        )
                    ),
                    optionalParameters = listOf("new_notes", "new_priority")
                ),
                FunctionDeclaration(
                    name = "request_delete_todo_task",
                    description = "Ajukan konfirmasi pengguna sebelum menghapus tugas.",
                    parameters = mapOf(
                        "task_query" to Schema.string(description = "Kata kunci judul tugas")
                    )
                ),
                FunctionDeclaration(
                    name = "create_journal_entry",
                    description = "Simpan entri jurnal refleksi baru.",
                    parameters = mapOf(
                        "title" to Schema.string(description = "Judul jurnal"),
                        "body" to Schema.string(description = "Isi jurnal"),
                        "mood" to Schema.string(description = "Suasana hati"),
                        "tags" to Schema.string(description = "Tag dipisah koma")
                    ),
                    optionalParameters = listOf("mood", "tags")
                ),
                FunctionDeclaration(
                    name = "search_universe_content",
                    description = "Cari jurnal, catatan, artikel, koleksi, dan tugas.",
                    parameters = mapOf(
                        "query" to Schema.string(description = "Kata kunci pencarian")
                    )
                ),
                FunctionDeclaration(
                    name = "create_collection",
                    description = "Buat koleksi arsip baru.",
                    parameters = mapOf(
                        "title" to Schema.string(description = "Nama koleksi"),
                        "description" to Schema.string(description = "Deskripsi singkat")
                    ),
                    optionalParameters = listOf("description")
                ),
                FunctionDeclaration(
                    name = "get_school_schedule",
                    description = "Baca jadwal pelajaran mingguan, tugas, dan kalender ujian pengguna aktif yang tersimpan di School Planner.",
                    parameters = mapOf(
                        "day_query" to Schema.string(description = "Isi dengan: today, tomorrow, all, atau nama hari seperti senin, selasa, rabu, kamis, jumat, sabtu, minggu")
                    ),
                    optionalParameters = listOf("day_query")
                ),
                FunctionDeclaration(
                    name = "search_personal_learning_archive",
                    description = "Cari materi dari arsip belajar pribadi pengguna (Cornell Notes, hasil OCR foto tulisan tangan, PDF materi).",
                    parameters = mapOf(
                        "query" to Schema.string(description = "Topik atau kata kunci materi yang dicari"),
                        "subject_name" to Schema.string(description = "Nama mata pelajaran opsional untuk mempersempit pencarian")
                    ),
                    optionalParameters = listOf("subject_name")
                ),
                FunctionDeclaration(
                    name = "search_educational_web",
                    description = "Cari referensi materi pelajaran nyata dari internet (Wikipedia & literatur akademik OpenAlex) lengkap dengan URL sumber.",
                    parameters = mapOf(
                        "query" to Schema.string(description = "Kata kunci konsep atau materi edukasi")
                    )
                ),
                FunctionDeclaration(
                    name = "create_study_revision_plan",
                    description = "Simpan sesi belajar atau target revisi ujian baru ke Academic Calendar pengguna aktif.",
                    parameters = mapOf(
                        "title" to Schema.string(description = "Judul sesi belajar atau target revisi"),
                        "notes" to Schema.string(description = "Rincian topik yang perlu dipelajari"),
                        "days_from_now" to Schema.integer(description = "Berapa hari lagi dari hari ini (0 = hari ini, 1 = besok)")
                    ),
                    optionalParameters = listOf("notes", "days_from_now")
                ),
                FunctionDeclaration(
                    name = "navigate_to_section",
                    description = "Buka halaman tertentu di aplikasi Persuari.",
                    parameters = mapOf(
                        "section" to Schema.enumeration(
                            values = listOf(
                                "home",
                                "library",
                                "create",
                                "explore",
                                "profile",
                                "productivity",
                                "browser",
                                "spatial_gallery",
                                "school_hub",
                                "school_planner",
                                "cornell_notes",
                                "learning_archive"
                            ),
                            description = "Tujuan halaman"
                        )
                    )
                )
            )
        )
    }

    private fun createFastChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 768
            },
            systemInstruction = fastChatPrompt
        )

    private fun createToolChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 1024
            },
            systemInstruction = toolChatPrompt,
            tools = listOf(universeTool)
        )

    private fun createAudioModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 512
            }
        )

    // Ultra-fast Flash-Lite path for regular conversation (MINIMAL thinking = minimal TTFT)
    private val fastPrimaryChatModel: GenerativeModel by lazy {
        createFastChatModel(FLASH_LITE_MODEL, ThinkingLevel.MINIMAL)
    }

    private val fastFallbackChatModel: GenerativeModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (rejects MINIMAL with HTTP 400)
        createFastChatModel(FLASH_HYDROGEN_MODEL, ThinkingLevel.LOW)
    }

    // Tool-enabled Flash path for app commands, database actions, and navigation
    private val toolPrimaryChatModel: GenerativeModel by lazy {
        createToolChatModel(FLASH_HYDROGEN_MODEL, ThinkingLevel.LOW)
    }

    private val toolFallbackChatModel: GenerativeModel by lazy {
        createToolChatModel(FLASH_LITE_MODEL, ThinkingLevel.MINIMAL)
    }

    private val primaryAudioModel: GenerativeModel by lazy {
        createAudioModel(FLASH_LITE_MODEL, ThinkingLevel.MINIMAL)
    }

    private val fallbackAudioModel: GenerativeModel by lazy {
        createAudioModel(FLASH_HYDROGEN_MODEL, ThinkingLevel.LOW)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private data class FailoverResult<T>(
        val value: T,
        val modelUsed: String
    )

    private suspend fun <T> runWithFallback(
        primaryName: String,
        primary: GenerativeModel,
        fallbackName: String,
        fallback: GenerativeModel,
        block: suspend (modelName: String, model: GenerativeModel) -> T
    ): FailoverResult<T> {
        try {
            val res = withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryName, primary) }
            return FailoverResult(res, primaryName)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "$primaryName timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over to $fallbackName", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "$primaryName hit transient error; failing over to $fallbackName", e)
        }
        val fallbackRes = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackName, fallback) }
        return FailoverResult(fallbackRes, fallbackName)
    }

    suspend fun sendChatMessageStreaming(
        preparedContext: PreparedConversationContext,
        userPrompt: String,
        useTools: Boolean,
        toolBridge: AiUniverseToolBridge,
        onPhaseChange: (AiRequestPhase) -> Unit = {},
        onPartialText: (String) -> Unit
    ): AiStreamOutcome = withContext(Dispatchers.IO) {
        val requestStartMs = SystemClock.elapsedRealtime()
        val history = normalizeHistoryForGemini(
            messages = preparedContext.recentMessages,
            rollingSummary = preparedContext.rollingSummary
        )
        val effectivePrompt = if (preparedContext.rollingSummary.isNotBlank() && history.isEmpty()) {
            "[Ringkasan konteks sebelumnya: ${preparedContext.rollingSummary}]\n\n$userPrompt"
        } else {
            userPrompt
        }

        val primaryModelName = if (useTools) FLASH_HYDROGEN_MODEL else FLASH_LITE_MODEL
        val fallbackModelName = if (useTools) FLASH_LITE_MODEL else FLASH_HYDROGEN_MODEL
        val primaryModel = if (useTools) toolPrimaryChatModel else fastPrimaryChatModel
        val fallbackModel = if (useTools) toolFallbackChatModel else fastFallbackChatModel

        val failoverResult = runWithFallback(
            primaryName = primaryModelName,
            primary = primaryModel,
            fallbackName = fallbackModelName,
            fallback = fallbackModel
        ) { _, model ->
            val chat = model.startChat(history = history)
            val accumulatedText = StringBuilder()
            val badges = mutableListOf<String>()
            var nextInput: Content = content("user") { text(effectivePrompt) }
            var hops = 0
            var apiRequests = 0
            var firstTokenMs: Long? = null
            var lastUiEmitMs = 0L
            var lastUiEmitLength = 0

            onPhaseChange(AiRequestPhase.THINKING)

            while (hops <= MAX_TOOL_HOPS) {
                currentCoroutineContext().ensureActive()
                apiRequests++

                val rawCalls = mutableListOf<FunctionCallPart>()
                chat.sendMessageStream(nextInput).collect { chunk ->
                    currentCoroutineContext().ensureActive()
                    val calls = chunk.functionCalls
                    if (calls.isNotEmpty()) {
                        rawCalls.addAll(calls)
                    }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        if (firstTokenMs == null) {
                            firstTokenMs = (SystemClock.elapsedRealtime() - requestStartMs).coerceAtLeast(1L)
                            onPhaseChange(AiRequestPhase.STREAMING)
                        }
                        accumulatedText.append(delta)
                        val now = SystemClock.elapsedRealtime()
                        val emittedDelta = accumulatedText.length - lastUiEmitLength
                        if (lastUiEmitLength == 0 ||
                            now - lastUiEmitMs >= STREAM_COALESCE_INTERVAL_MS ||
                            emittedDelta >= STREAM_COALESCE_MIN_CHARS
                        ) {
                            lastUiEmitMs = now
                            lastUiEmitLength = accumulatedText.length
                            onPartialText(accumulatedText.toString())
                        }
                    }
                }

                // Deduplicate identical tool calls within one streamed response
                val pendingCalls = rawCalls.distinctBy { "${it.name}:${it.id.orEmpty()}:${it.args}" }
                if (!useTools || pendingCalls.isEmpty()) {
                    break
                }

                hops++
                val responseParts = ArrayList<FunctionResponsePart>(pendingCalls.size)
                for (call in pendingCalls) {
                    val toolOutcome = runCatching { toolBridge.executeTool(call) }
                        .getOrElse { err ->
                            Log.w(TAG, "Tool ${call.name} execution warning", err)
                            AiToolResult(
                                payload = jsonOf(
                                    "error" to (err.localizedMessage ?: "Gagal menjalankan tool ${call.name}")
                                )
                            )
                        }
                    toolOutcome.badgeLabel?.let { if (it !in badges) badges.add(it) }
                    responseParts.add(
                        FunctionResponsePart(
                            name = call.name,
                            response = toolOutcome.payload,
                            id = call.id
                        )
                    )
                }

                // Gemini API only accepts "user" and "model" roles; function responses MUST use "user" role.
                nextInput = buildFunctionResponseContent(responseParts)
            }

            val finalText = accumulatedText.toString().trim()
            if (finalText.isNotEmpty() && finalText.length != lastUiEmitLength) {
                onPartialText(finalText)
            }

            val totalMs = (SystemClock.elapsedRealtime() - requestStartMs).coerceAtLeast(1L)
            Triple(
                finalText,
                badges.toList(),
                AiTurnMetrics(
                    modelUsed = "",
                    timeToFirstTokenMs = firstTokenMs ?: totalMs,
                    totalDurationMs = totalMs,
                    apiRequestCount = apiRequests,
                    historyMessagesSent = history.size,
                    usedTools = useTools && badges.isNotEmpty()
                )
            )
        }

        val (finalText, badges, rawMetrics) = failoverResult.value
        AiStreamOutcome(
            text = finalText,
            toolBadges = badges,
            metrics = rawMetrics.copy(modelUsed = failoverResult.modelUsed)
        )
    }

    suspend fun transcribeAudio(
        audioBytes: ByteArray,
        mimeType: String,
        language: AiSpeechLanguage
    ): String = withContext(Dispatchers.IO) {
        val langInstruction = if (language == AiSpeechLanguage.INDONESIAN) {
            "Transkripsikan ucapan audio ini ke Bahasa Indonesia (atau Inggris jika pembicara berbahasa Inggris). Output teks saja."
        } else {
            "Transcribe this audio accurately. Output only the transcribed text."
        }

        val prompt = content("user") {
            inlineData(audioBytes, mimeType)
            text(langInstruction)
        }

        runWithFallback(
            primaryName = FLASH_LITE_MODEL,
            primary = primaryAudioModel,
            fallbackName = FLASH_HYDROGEN_MODEL,
            fallback = fallbackAudioModel
        ) { _, model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                currentCoroutineContext().ensureActive()
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim()
        }.value
    }

    /**
     * Streams headerless 16-bit signed LE 24 kHz mono PCM audio from Gemini 3.8 Flash-Lite TTS
     * (failing over cleanly to Gemini 3.8 Flash TTS on transient failures).
     * Strictly uses ONLY responseModalities + speechConfig per Gemini TTS API constraints.
     */
    @OptIn(PublicPreviewAPI::class)
    fun streamSpeechPcm(
        verbatimText: String,
        language: AiSpeechLanguage,
        voiceSettings: LunariVoiceSettings = LunariVoiceSettings()
    ): Flow<Pair<String, ByteArray>> = flow {
        val cleanText = verbatimText.trim()
        if (cleanText.isEmpty()) return@flow

        val safeSettings = voiceSettings.clamped()
        val speechConfig = SpeechConfig(voice = Voice(safeSettings.preset.geminiVoiceName))
        val styleDirective = safeSettings.buildSpeechStyleDirective(language)
        val ttsPrompt = content("user") {
            text(
                text = cleanText,
                speechMetadata = SpeechMetadata(style = styleDirective)
            )
        }

        val models = listOf(TTS_LITE_MODEL, TTS_STUDIO_MODEL)
        var lastError: Exception? = null

        for ((index, modelName) in models.withIndex()) {
            var emittedAnyChunk = false
            try {
                val ttsModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.AUDIO)
                        this.speechConfig = speechConfig
                    }
                )
                withTimeout(TTS_STREAM_TIMEOUT_MS) {
                    ttsModel.generateContentStream(ttsPrompt).collect { chunk ->
                        currentCoroutineContext().ensureActive()
                        chunk.candidates.firstOrNull()?.content?.parts?.forEach { part ->
                            if (part is InlineDataPart && part.inlineData.isNotEmpty()) {
                                emittedAnyChunk = true
                                emit(modelName to part.inlineData)
                            }
                        }
                    }
                }
                if (emittedAnyChunk) {
                    return@flow
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Gemini TTS ($modelName) failed (emitted=$emittedAnyChunk)", e)
                if (emittedAnyChunk || index == models.lastIndex || (!isTransientAiFailure(e) && e !is TimeoutCancellationException)) {
                    throw e
                }
            }
        }

        if (lastError != null) {
            throw lastError
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        const val PRIMARY_TTS_MODEL = TTS_LITE_MODEL
        const val FALLBACK_TTS_MODEL = TTS_STUDIO_MODEL
        /**
         * Ensures chat history strictly uses valid Gemini roles ("user" and "model"),
         * never sends a "function" role, avoids consecutive same-role turns,
         * and never ends with a dangling "user" turn before sendMessageStream.
         */
        fun normalizeHistoryForGemini(
            messages: List<AiChatMessage>,
            rollingSummary: String = ""
        ): List<Content> {
            val normalized = ArrayList<Content>(messages.size + 2)
            var summaryInjected = false

            for (msg in messages) {
                if (msg.isStreaming || msg.text.isBlank()) continue
                val role = if (msg.role == AiChatRole.USER) "user" else "model"
                val textPayload = if (!summaryInjected && role == "user" && rollingSummary.isNotBlank()) {
                    summaryInjected = true
                    "[Konteks sebelumnya: $rollingSummary]\n${msg.text.trim()}"
                } else {
                    msg.text.trim()
                }

                val lastRole = normalized.lastOrNull()?.role
                if (lastRole == null && role == "model") {
                    // Gemini requires chat history to start with a "user" turn.
                    continue
                }
                if (lastRole == role) {
                    // Merge adjacent same-role text cleanly so roles strictly alternate.
                    val prev = normalized.removeAt(normalized.lastIndex)
                    val prevText = prev.parts.joinToString("\n") { part ->
                        (part as? com.google.firebase.ai.type.TextPart)?.text.orEmpty()
                    }
                    normalized.add(content(role) { text("$prevText\n$textPayload".trim()) })
                } else {
                    normalized.add(content(role) { text(textPayload) })
                }
            }

            // Ensure history ends on a "model" turn because sendMessageStream appends the new "user" prompt.
            if (normalized.lastOrNull()?.role == "user") {
                normalized.removeAt(normalized.lastIndex)
            }
            return normalized
        }

        /**
         * Wraps FunctionResponsePart list in a valid "user" Content turn.
         * Gemini API rejects role="function" with HTTP 400.
         */
        fun buildFunctionResponseContent(responseParts: List<FunctionResponsePart>): Content =
            content("user") {
                for (part in responseParts) {
                    part(part)
                }
            }

        fun JsonElement?.asTrimmedString(): String =
            runCatching { this?.jsonPrimitive?.contentOrNull?.trim().orEmpty() }.getOrDefault("")

        fun jsonOf(vararg pairs: Pair<String, Any?>): JsonObject {
            val map = linkedMapOf<String, JsonElement>()
            for ((k, v) in pairs) {
                map[k] = when (v) {
                    null -> JsonPrimitive("")
                    is JsonElement -> v
                    is Number -> JsonPrimitive(v)
                    is Boolean -> JsonPrimitive(v)
                    is List<*> -> JsonArray(v.map { item -> JsonPrimitive(item?.toString().orEmpty()) })
                    else -> JsonPrimitive(v.toString())
                }
            }
            return JsonObject(map)
        }
    }
}
