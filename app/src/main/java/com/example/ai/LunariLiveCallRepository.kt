package com.example.ai

import android.os.SystemClock
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ActivityDetectionConfig
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ContextWindowCompressionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveGenerationConfig
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerGoAway
import com.google.firebase.ai.type.LiveServerSetupComplete
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveServerToolCallCancellation
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.LiveSessionResumptionUpdate
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RealtimeInputConfig
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SessionResumptionConfig
import com.google.firebase.ai.type.SlidingWindow
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.activityDetectionConfig
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.realtimeInputConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

private const val LIVE_REPO_TAG = "LunariLiveCallRepo"
private const val PRIMARY_LIVE_MODEL = "gemini-3.1-flash-live-preview"
private const val FALLBACK_LIVE_MODEL = "gemini-2.5-flash-native-audio-preview-12-2025"
private const val CONNECT_TIMEOUT_MS = 10_000L
private const val FALLBACK_CONNECT_TIMEOUT_MS = 12_000L
private const val MAX_RECONNECT_ATTEMPTS = 3
private const val CONTEXT_COMPRESSION_TRIGGER_TOKENS = 16_000
private const val CONTEXT_COMPRESSION_TARGET_TOKENS = 4_000

private val LIVE_TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val LIVE_AUTH_HTTP_REGEX = Regex("\\b(?:401|403)\\b")
private val LIVE_TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "deadline exceeded",
    "websocket",
    "connection reset",
    "eof",
    "timeout",
    "timed out"
)

interface LunariLiveSessionCallbacks {
    fun onConnected(modelUsed: String, connectionTimeMs: Long)
    fun onSetupComplete()
    fun onModelAudioChunk(pcmBytes: ByteArray, sampleRateHz: Int)
    fun onModelInterrupted()
    fun onInputTranscript(text: String)
    fun onOutputTranscript(text: String)
    fun onModelThinking()
    fun onTurnCompleted()
    fun onResumptionHandleUpdated(available: Boolean)
    fun onGoAwayReceived(timeLeftMs: Long)
    fun onReconnecting(attempt: Int, reason: String)
    fun onReconnected(modelUsed: String, reconnectionDurationMs: Long)
    fun onDisconnected(errorMessage: String?)
    fun onSessionErrorCounted()
}

/**
 * Gemini Live API WebSocket session manager via Firebase AI Logic SDK (`firebase-ai:18.1.0`).
 *
 * Key architecture & protocol behaviors:
 * - Primary model: `gemini-3.1-flash-live-preview` (minimal default thinking, low latency, 80+ languages)
 *   with automatic failover to `gemini-2.5-flash-native-audio-preview-12-2025`.
 * - Passes `SessionResumptionConfig()` at initial `connect()` so Gemini emits `LiveSessionResumptionUpdate`
 *   handles; passes `SessionResumptionConfig(handle)` on proactive GoAway refresh or transient reconnect.
 * - Enables `ContextWindowCompressionConfig` (sliding window) to sustain long sessions without 128k overflow.
 * - Waits for handshake/setupComplete readiness before sending live 16kHz PCM audio frames.
 * - Note: `UsageMetadata` in Live API responses is not yet exposed by `firebase-ai:18.1.0` `LiveServerMessage`.
 */
@OptIn(PublicPreviewAPI::class)
class LunariLiveCallRepository {

    private val sessionMutex = Mutex()
    private val reconnectMutex = Mutex()
    private val sessionEpoch = AtomicInteger(0)
    private val manualDisconnect = AtomicBoolean(false)
    private val sessionReady = AtomicBoolean(false)
    private val isModelTurnActive = AtomicBoolean(false)

    @Volatile
    private var activeSession: LiveSession? = null

    @Volatile
    private var receiveJob: Job? = null

    @Volatile
    private var goAwayJob: Job? = null

    @Volatile
    private var activeModelName: String = PRIMARY_LIVE_MODEL

    @Volatile
    private var resumptionHandle: String? = null

    private val activeToolJobs = ConcurrentHashMap<String, Job>()

    private val liveTools: List<Tool> by lazy {
        listOf(
            Tool.functionDeclarations(
                listOf(
                    FunctionDeclaration(
                        name = "get_universe_summary",
                        description = "Baca ringkasan data asli pengguna di Persuari (jurnal, catatan, koleksi, tugas).",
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
                            "priority" to Schema.enumeration(
                                values = listOf("LOW", "MEDIUM", "HIGH"),
                                description = "Prioritas tugas"
                            )
                        ),
                        optionalParameters = listOf("notes", "priority")
                    ),
                    FunctionDeclaration(
                        name = "complete_todo_task",
                        description = "Tandai satu tugas sebagai selesai.",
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
                            "mood" to Schema.string(description = "Suasana hati")
                        ),
                        optionalParameters = listOf("mood")
                    ),
                    FunctionDeclaration(
                        name = "search_universe_content",
                        description = "Cari jurnal, catatan, artikel, koleksi, dan tugas.",
                        parameters = mapOf(
                            "query" to Schema.string(description = "Kata kunci pencarian")
                        )
                    ),
                    FunctionDeclaration(
                        name = "get_school_schedule",
                        description = "Baca jadwal pelajaran mingguan, tugas, dan ujian pengguna aktif.",
                        parameters = mapOf(
                            "day_query" to Schema.string(description = "today, tomorrow, all, atau nama hari")
                        ),
                        optionalParameters = listOf("day_query")
                    ),
                    FunctionDeclaration(
                        name = "search_personal_learning_archive",
                        description = "Cari catatan Cornell, hasil OCR, dan PDF dari arsip belajar pribadi pengguna.",
                        parameters = mapOf(
                            "query" to Schema.string(description = "Kata kunci topik"),
                            "subject_name" to Schema.string(description = "Nama mapel opsional")
                        ),
                        optionalParameters = listOf("subject_name")
                    ),
                    FunctionDeclaration(
                        name = "search_educational_web",
                        description = "Cari referensi edukasi nyata dari internet (Wikipedia & OpenAlex).",
                        parameters = mapOf(
                            "query" to Schema.string(description = "Topik yang dicari")
                        )
                    ),
                    FunctionDeclaration(
                        name = "navigate_to_section",
                        description = "Buka halaman tertentu di Persuari.",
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
                                    "spatial_gallery"
                                ),
                                description = "Halaman tujuan"
                            )
                        )
                    )
                )
            )
        )
    }

    fun buildLiveGenerationConfig(
        voiceSettings: LunariVoiceSettings = LunariVoiceSettings()
    ): LiveGenerationConfig = liveGenerationConfig {
        responseModality = ResponseModality.AUDIO
        speechConfig = SpeechConfig(voice = Voice(voiceSettings.clamped().preset.geminiVoiceName))
        inputAudioTranscription = AudioTranscriptionConfig()
        outputAudioTranscription = AudioTranscriptionConfig()
        contextWindowCompression = ContextWindowCompressionConfig(
            triggerTokens = CONTEXT_COMPRESSION_TRIGGER_TOKENS,
            slidingWindow = SlidingWindow(targetTokens = CONTEXT_COMPRESSION_TARGET_TOKENS)
        )
        realtimeInputConfig = realtimeInputConfig {
            activityHandling = RealtimeInputConfig.ActivityHandling.INTERRUPT
            turnCoverage = RealtimeInputConfig.TurnCoverage.ONLY_ACTIVITY
            automaticActivityDetection = activityDetectionConfig {
                startSensitivity = ActivityDetectionConfig.Sensitivity.LOW
                endSensitivity = ActivityDetectionConfig.Sensitivity.LOW
                prefixPaddingMs = 160
                silenceDurationMs = 820
            }
        }
    }

    fun buildMinimalLiveGenerationConfig(
        voiceSettings: LunariVoiceSettings = LunariVoiceSettings()
    ): LiveGenerationConfig = liveGenerationConfig {
        responseModality = ResponseModality.AUDIO
        speechConfig = SpeechConfig(voice = Voice(voiceSettings.clamped().preset.geminiVoiceName))
        inputAudioTranscription = AudioTranscriptionConfig()
        outputAudioTranscription = AudioTranscriptionConfig()
    }

    fun buildLiveSystemInstruction(
        contextSnippet: String,
        sharedPageContext: SharedPageContext?,
        language: AiSpeechLanguage,
        voiceSettings: LunariVoiceSettings = LunariVoiceSettings()
    ): Content {
        val safeSettings = voiceSettings.clamped()
        val tempoGuide = when {
            safeSettings.speakingSpeed <= 0.92f -> "sedikit lebih santai dan tenang"
            safeSettings.speakingSpeed >= 1.12f -> "sedikit lebih sigap dan ringkas tanpa bertele-tele"
            else -> "alami, sedang, hangat, dan mengalir"
        }
        val languageDirective = if (language == AiSpeechLanguage.INDONESIAN) {
            "Utamakan Bahasa Indonesia sehari-hari yang natural, hangat, dan luwes (atau ikuti bahasa pengguna bila pengguna memilih berbicara dalam bahasa lain)."
        } else {
            "Speak primarily in natural, warm conversational English (or switch smoothly if the user speaks Indonesian)."
        }

        val basePersona = """
            Kamu adalah Lunari, sahabat pari manta biru bersuara perempuan lembut (Achernar) di aplikasi Persuari ("tempat untuk berhenti sejenak") dalam sesi suara real-time.
            Kepribadian & aturan respons suara langsung:
            - Karakter: alami, lembut, tenang, cerdas, hangat, ramah, dan tidak terdengar seperti robot.
            - $languageDirective
            - Gaya vokal konsisten sesuai karakter (${safeSettings.preset.displayName}) dengan ritme bicara $tempoGuide.
            - Jangan terdengar seperti asisten robotik yang membaca naskah; hindari gaya bahasa kaku atau bertele-tele.
            - Gunakan jawaban lisan yang ringkas (1-3 kalimat per giliran bicara, kecuali pengguna meminta penjelasan lebih dalam).
            - Saat menjelaskan sesuatu yang lebih panjang, sampaikan dengan alur kalimat yang utuh, runtut, tenang, dan tidak melompat-lompat antartopik.
            - Jangan pernah mengucapkan simbol markdown, tanda bintang, tautan mentah, bullet list, emoji, atau label teknis.
            - Pahami konteks percakapan serta rujukan pernyataan sebelumnya di dalam sesi ini.
            - Jika pengguna menyela saat kamu berbicara, langsung berhenti dengan ramah dan tanggapi input barunya tanpa mengulang kalimat yang terpotong.
            - Jangan pernah berpura-pura mendengar ucapan atau audio yang tidak benar-benar diterima.
            - Saat membahas Islam, bersikap ramah dan tidak menghakimi, jangan mengarang ayat atau hadis, sertakan sumber yang jelas, dan akui jujur jika belum tahu.
            - Gunakan tool Persuari hanya saat pengguna meminta data pribadi atau tindakan nyata di aplikasi; jangan mengarang data dan selalu minta konfirmasi lisan sebelum mengubah atau menghapus konten penting.
        """.trimIndent()

        val pageContextSection = if (sharedPageContext != null && sharedPageContext.isShareable) {
            buildString {
                append("\n\nHalaman yang sedang dibuka & diizinkan pengguna untuk kamu pahami:\n")
                append("Sumber: ").append(sharedPageContext.sourceType)
                if (sharedPageContext.title.isNotBlank()) {
                    append("\nJudul: ").append(sharedPageContext.title)
                }
                if (sharedPageContext.url.isNotBlank()) {
                    append("\nURL: ").append(sharedPageContext.url)
                }
                if (sharedPageContext.excerpt.isNotBlank()) {
                    append("\nRingkasan isi:\n").append(sharedPageContext.excerpt.take(1800))
                }
            }
        } else {
            ""
        }

        val withContext = buildString {
            append(basePersona)
            if (contextSnippet.isNotBlank()) {
                append("\n\nKonteks percakapan terbaru dengan pengguna:\n")
                append(contextSnippet)
            }
            append(pageContextSection)
        }
        return content { text(withContext) }
    }

    fun isSessionReady(): Boolean = sessionReady.get() && activeSession != null && !manualDisconnect.get()

    suspend fun connectSession(
        scope: CoroutineScope,
        contextSnippet: String,
        sharedPageContext: SharedPageContext?,
        language: AiSpeechLanguage,
        voiceSettings: LunariVoiceSettings = LunariVoiceSettings(),
        toolBridge: AiUniverseToolBridge,
        getRecoveryTranscripts: () -> List<LiveTranscriptLine> = { emptyList() },
        callbacks: LunariLiveSessionCallbacks
    ) = sessionMutex.withLock {
        closeInternalLocked()
        manualDisconnect.set(false)
        sessionReady.set(false)
        isModelTurnActive.set(false)
        resumptionHandle = null
        val epoch = sessionEpoch.incrementAndGet()

        val fullConfig = buildLiveGenerationConfig(voiceSettings)
        val minimalConfig = buildMinimalLiveGenerationConfig(voiceSettings)
        val sysInstruction = buildLiveSystemInstruction(contextSnippet, sharedPageContext, language, voiceSettings)

        val connectStartMs = SystemClock.elapsedRealtime()
        val (session, modelUsed, effectiveConfig) = connectWithFailover(
            fullConfig = fullConfig,
            minimalConfig = minimalConfig,
            sysInstruction = sysInstruction,
            sessionResumption = SessionResumptionConfig()
        )
        if (manualDisconnect.get() || epoch != sessionEpoch.get()) {
            runCatching { session.close() }
            return@withLock
        }

        activeSession = session
        activeModelName = modelUsed
        // LiveGenerativeModel.connect() resolves after WebSocket handshake + server `setupComplete`.
        sessionReady.set(true)
        val connectTimeMs = (SystemClock.elapsedRealtime() - connectStartMs).coerceAtLeast(1L)
        callbacks.onConnected(modelUsed, connectTimeMs)
        callbacks.onSetupComplete()

        startReceiveLoop(
            epoch = epoch,
            scope = scope,
            session = session,
            config = effectiveConfig,
            minimalConfig = minimalConfig,
            sysInstruction = sysInstruction,
            toolBridge = toolBridge,
            getRecoveryTranscripts = getRecoveryTranscripts,
            callbacks = callbacks
        )
    }

    private data class ConnectAttemptResult(
        val session: LiveSession,
        val modelName: String,
        val usedConfig: LiveGenerationConfig
    )

    private suspend fun connectWithFailover(
        fullConfig: LiveGenerationConfig,
        minimalConfig: LiveGenerationConfig,
        sysInstruction: Content,
        sessionResumption: SessionResumptionConfig? = SessionResumptionConfig()
    ): ConnectAttemptResult = withContext(Dispatchers.IO) {
        AppCheckConfig.withTokenRetry {
            val ai = Firebase.ai(backend = GenerativeBackend.googleAI())
        val tiers = listOf(
            Triple(PRIMARY_LIVE_MODEL, fullConfig, liveTools),
            Triple(PRIMARY_LIVE_MODEL, minimalConfig, null),
            Triple(FALLBACK_LIVE_MODEL, fullConfig, liveTools),
            Triple(FALLBACK_LIVE_MODEL, minimalConfig, null)
        )

        var lastError: Exception? = null
        for ((idx, tier) in tiers.withIndex()) {
            val (modelName, genConfig, tools) = tier
            val timeoutMs = if (idx == 0) CONNECT_TIMEOUT_MS else FALLBACK_CONNECT_TIMEOUT_MS
            val liveModel = if (tools != null) {
                ai.liveModel(
                    modelName = modelName,
                    generationConfig = genConfig,
                    tools = tools,
                    systemInstruction = sysInstruction
                )
            } else {
                ai.liveModel(
                    modelName = modelName,
                    generationConfig = genConfig,
                    systemInstruction = sysInstruction
                )
            }

            try {
                val session = withTimeout(timeoutMs) {
                    if (sessionResumption != null) {
                        liveModel.connect(sessionResumption)
                    } else {
                        liveModel.connect()
                    }
                }
                return@withTokenRetry ConnectAttemptResult(session, modelName, genConfig)
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(LIVE_REPO_TAG, "Live connect tier ${idx + 1} ($modelName) timed out", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (isHardAuthError(e)) {
                    throw e
                }
                Log.w(LIVE_REPO_TAG, "Live connect tier ${idx + 1} ($modelName) failed; trying next tier", e)
            }
        }
        throw (lastError ?: IllegalStateException("Tidak dapat membuat sesi Gemini Live."))
        }
    }

    private fun startReceiveLoop(
        epoch: Int,
        scope: CoroutineScope,
        session: LiveSession,
        config: LiveGenerationConfig,
        minimalConfig: LiveGenerationConfig,
        sysInstruction: Content,
        toolBridge: AiUniverseToolBridge,
        getRecoveryTranscripts: () -> List<LiveTranscriptLine>,
        callbacks: LunariLiveSessionCallbacks
    ) {
        receiveJob?.cancel()
        receiveJob = scope.launch(Dispatchers.IO) {
            var currentSession = session
            var reconnects = 0

            while (isActive && !manualDisconnect.get() && epoch == sessionEpoch.get()) {
                try {
                    currentSession.receive().collect { message ->
                        if (!isActive || manualDisconnect.get() || epoch != sessionEpoch.get()) {
                            return@collect
                        }
                        when (message) {
                            is LiveServerSetupComplete -> {
                                sessionReady.set(true)
                                callbacks.onSetupComplete()
                            }

                            is LiveServerContent -> {
                                if (message.interrupted) {
                                    isModelTurnActive.set(false)
                                    cancelPendingToolJobs()
                                    callbacks.onModelInterrupted()
                                } else {
                                    message.inputTranscription?.text?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                        callbacks.onInputTranscript(it)
                                    }
                                    message.outputTranscription?.text?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                        callbacks.onOutputTranscript(it)
                                    }
                                    val parts = message.content?.parts.orEmpty()
                                    if (parts.isNotEmpty()) {
                                        isModelTurnActive.set(true)
                                    }
                                    parts.forEach { part ->
                                        if (part is InlineDataPart && part.inlineData.isNotEmpty()) {
                                            val sampleRateHz = LiveCallAudioEngine.parsePcmSampleRateHz(
                                                mimeType = part.mimeType,
                                                defaultRateHz = LiveCallAudioEngine.OUTPUT_SAMPLE_RATE_HZ
                                            )
                                            callbacks.onModelAudioChunk(part.inlineData, sampleRateHz)
                                        }
                                    }
                                }
                                if (message.turnComplete || message.generationComplete) {
                                    isModelTurnActive.set(false)
                                    callbacks.onTurnCompleted()
                                }
                            }

                            is LiveServerToolCall -> {
                                isModelTurnActive.set(true)
                                callbacks.onModelThinking()
                                handleLiveToolCalls(scope, currentSession, message.functionCalls, toolBridge)
                            }

                            is LiveServerToolCallCancellation -> {
                                message.functionIds.forEach { callId ->
                                    activeToolJobs.remove(callId)?.cancel()
                                }
                            }

                            is LiveSessionResumptionUpdate -> {
                                val handle = message.newHandle
                                val usable = message.resumable == true && !handle.isNullOrBlank()
                                if (usable) {
                                    resumptionHandle = handle
                                }
                                callbacks.onResumptionHandleUpdated(usable || !resumptionHandle.isNullOrBlank())
                            }

                            is LiveServerGoAway -> {
                                val timeLeftMs = message.timeLeft?.inWholeMilliseconds ?: 30_000L
                                Log.w(LIVE_REPO_TAG, "Received LiveServerGoAway (timeLeftMs=$timeLeftMs)")
                                callbacks.onGoAwayReceived(timeLeftMs)
                                scheduleProactiveGoAwayResume(
                                    epoch = epoch,
                                    scope = scope,
                                    session = currentSession,
                                    timeLeftMs = timeLeftMs,
                                    callbacks = callbacks
                                )
                            }
                        }
                    }

                    if (manualDisconnect.get() || epoch != sessionEpoch.get()) {
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (manualDisconnect.get() || epoch != sessionEpoch.get()) {
                        break
                    }
                    Log.w(LIVE_REPO_TAG, "Live session stream error", e)
                    callbacks.onSessionErrorCounted()
                    if (!isTransientLiveError(e) || reconnects >= MAX_RECONNECT_ATTEMPTS) {
                        sessionReady.set(false)
                        callbacks.onDisconnected(formatFriendlyLiveError(e))
                        return@launch
                    }
                }

                if (reconnects >= MAX_RECONNECT_ATTEMPTS) {
                    sessionReady.set(false)
                    callbacks.onDisconnected("Koneksi Live Call terputus. Ketuk Coba Lagi untuk menyambungkan ulang.")
                    return@launch
                }

                reconnects++
                sessionReady.set(false)
                isModelTurnActive.set(false)
                val reconnectStartMs = SystemClock.elapsedRealtime()
                callbacks.onReconnecting(reconnects, "Menyambungkan kembali ($reconnects/$MAX_RECONNECT_ATTEMPTS)...")
                delay(550L * reconnects)

                if (manualDisconnect.get() || epoch != sessionEpoch.get()) break

                val resumed = tryReconnectOrResume(
                    oldSession = currentSession,
                    handle = resumptionHandle,
                    config = config,
                    minimalConfig = minimalConfig,
                    sysInstruction = sysInstruction,
                    recoveryTranscripts = getRecoveryTranscripts()
                )
                if (resumed == null) {
                    callbacks.onSessionErrorCounted()
                    if (reconnects >= MAX_RECONNECT_ATTEMPTS) {
                        callbacks.onDisconnected("Tidak dapat menyambungkan ulang ke Lunari Live.")
                        return@launch
                    }
                } else {
                    val durationMs = (SystemClock.elapsedRealtime() - reconnectStartMs).coerceAtLeast(1L)
                    currentSession = resumed.first
                    activeSession = currentSession
                    activeModelName = resumed.second
                    sessionReady.set(true)
                    callbacks.onReconnected(resumed.second, durationMs)
                    callbacks.onSetupComplete()
                }
            }

            if (manualDisconnect.get()) {
                sessionReady.set(false)
                callbacks.onDisconnected(null)
            }
        }
    }

    private fun scheduleProactiveGoAwayResume(
        epoch: Int,
        scope: CoroutineScope,
        session: LiveSession,
        timeLeftMs: Long,
        callbacks: LunariLiveSessionCallbacks
    ) {
        goAwayJob?.cancel()
        goAwayJob = scope.launch(Dispatchers.IO) {
            // Aim to switch cleanly between turns well before server closes the WebSocket.
            val targetDelayMs = (timeLeftMs - 10_000L).coerceIn(1_200L, 40_000L)
            delay(targetDelayMs)
            // If Lunari is mid-sentence and we still have safety margin, wait cleanly for turn completion.
            var waited = 0L
            while (isModelTurnActive.get() && waited < 7_500L && timeLeftMs - targetDelayMs - waited > 3_500L) {
                delay(150L)
                waited += 150L
            }
            if (!isActive || manualDisconnect.get() || epoch != sessionEpoch.get()) return@launch

            val handle = resumptionHandle
            if (handle.isNullOrBlank() || session.isClosed()) return@launch

            reconnectMutex.withLock {
                if (manualDisconnect.get() || epoch != sessionEpoch.get() || session.isClosed()) return@withLock
                val startMs = SystemClock.elapsedRealtime()
                callbacks.onReconnecting(1, "Memperbarui sesi suara tanpa memutus obrolan...")
                sessionReady.set(false)
                val ok = runCatching {
                    withTimeout(8_000L) {
                        session.resumeSession(SessionResumptionConfig(handle))
                    }
                    true
                }.getOrDefault(false)
                if (ok && !manualDisconnect.get() && epoch == sessionEpoch.get()) {
                    sessionReady.set(true)
                    val durationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                    callbacks.onReconnected(activeModelName, durationMs)
                    callbacks.onSetupComplete()
                } else {
                    sessionReady.set(!session.isClosed())
                }
            }
        }
    }

    private suspend fun tryReconnectOrResume(
        oldSession: LiveSession,
        handle: String?,
        config: LiveGenerationConfig,
        minimalConfig: LiveGenerationConfig,
        sysInstruction: Content,
        recoveryTranscripts: List<LiveTranscriptLine>
    ): Pair<LiveSession, String>? = reconnectMutex.withLock {
        if (!handle.isNullOrBlank()) {
            if (!oldSession.isClosed()) {
                val resumedInPlace = runCatching {
                    withTimeout(8_000L) {
                        oldSession.resumeSession(SessionResumptionConfig(handle))
                    }
                    true
                }.getOrDefault(false)
                if (resumedInPlace) {
                    return@withLock oldSession to activeModelName
                }
            }
            runCatching { oldSession.close() }
            val resumedViaNewSocket = runCatching {
                connectWithFailover(
                    fullConfig = config,
                    minimalConfig = minimalConfig,
                    sysInstruction = sysInstruction,
                    sessionResumption = SessionResumptionConfig(handle)
                )
            }.getOrNull()
            if (resumedViaNewSocket != null) {
                return@withLock resumedViaNewSocket.session to resumedViaNewSocket.modelName
            }
        }

        runCatching { oldSession.close() }
        val fresh = runCatching {
            connectWithFailover(
                fullConfig = config,
                minimalConfig = minimalConfig,
                sysInstruction = sysInstruction,
                sessionResumption = SessionResumptionConfig()
            )
        }.getOrNull() ?: return@withLock null

        // Restore recent finalized turns cleanly without requesting an unsolicited model turn.
        restoreConversationContext(fresh.session, recoveryTranscripts)
        fresh.session to fresh.modelName
    }

    private suspend fun restoreConversationContext(
        session: LiveSession,
        transcripts: List<LiveTranscriptLine>
    ) {
        val turns = buildRecoveryTurns(transcripts)
        if (turns.isEmpty()) return
        for (turn in turns) {
            if (session.isClosed()) break
            runCatching {
                session.send(turn, turnComplete = false)
            }.onFailure {
                Log.w(LIVE_REPO_TAG, "Context restore incremental send warning", it)
            }
        }
    }

    private fun handleLiveToolCalls(
        scope: CoroutineScope,
        session: LiveSession,
        calls: List<FunctionCallPart>,
        toolBridge: AiUniverseToolBridge
    ) {
        if (calls.isEmpty()) return
        val jobKey = calls.firstOrNull()?.id ?: calls.first().name
        val job = scope.launch(Dispatchers.IO) {
            val responses = ArrayList<FunctionResponsePart>(calls.size)
            for (call in calls) {
                ensureActive()
                val result = runCatching { toolBridge.executeTool(call) }.getOrElse { err ->
                    AiToolResult(
                        payload = AiCompanionRepository.jsonOf(
                            "error" to (err.localizedMessage ?: "Gagal menjalankan aksi")
                        )
                    )
                }
                responses.add(
                    FunctionResponsePart(
                        name = call.name,
                        response = result.payload,
                        id = call.id
                    )
                )
            }
            if (!session.isClosed() && isActive) {
                runCatching { session.sendFunctionResponse(responses) }
                    .onFailure { Log.w(LIVE_REPO_TAG, "Failed sending live function response", it) }
            }
            activeToolJobs.remove(jobKey)
        }
        activeToolJobs[jobKey] = job
    }

    private fun cancelPendingToolJobs() {
        val snapshot = activeToolJobs.values.toList()
        activeToolJobs.clear()
        snapshot.forEach { it.cancel() }
    }

    suspend fun sendRealtimeAudioChunk(pcm16kBytes: ByteArray): Boolean {
        val session = activeSession ?: return false
        if (!sessionReady.get() || manualDisconnect.get() || session.isClosed() || pcm16kBytes.isEmpty()) {
            return false
        }
        return try {
            session.sendAudioRealtime(InlineData(pcm16kBytes, INPUT_AUDIO_MIME_TYPE))
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LIVE_REPO_TAG, "sendAudioRealtime warning", e)
            false
        }
    }

    suspend fun sendContextualText(text: String): Boolean {
        val session = activeSession ?: return false
        if (!sessionReady.get() || manualDisconnect.get() || session.isClosed() || text.isBlank()) {
            return false
        }
        return try {
            session.send(text, turnComplete = true)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LIVE_REPO_TAG, "sendContextualText warning", e)
            false
        }
    }

    suspend fun closeSession() = sessionMutex.withLock {
        closeInternalLocked()
    }

    private suspend fun closeInternalLocked() {
        manualDisconnect.set(true)
        sessionReady.set(false)
        isModelTurnActive.set(false)
        sessionEpoch.incrementAndGet()
        goAwayJob?.cancel()
        goAwayJob = null
        receiveJob?.cancel()
        receiveJob = null
        cancelPendingToolJobs()
        val session = activeSession
        activeSession = null
        resumptionHandle = null
        if (session != null) {
            runCatching { session.stopReceiving() }
            runCatching { session.close() }
        }
    }

    companion object {
        const val INPUT_AUDIO_MIME_TYPE = "audio/pcm;rate=16000"
        const val PRIMARY_LIVE_MODEL_NAME = PRIMARY_LIVE_MODEL
        const val FALLBACK_LIVE_MODEL_NAME = FALLBACK_LIVE_MODEL
        const val DEFAULT_LIVE_MODEL = PRIMARY_LIVE_MODEL

        /**
         * Builds clean alternating user/model Content history for context recovery when
         * server-side resumption handles are unavailable or expired.
         */
        fun buildRecoveryTurns(
            transcripts: List<LiveTranscriptLine>,
            maxTurns: Int = 8
        ): List<Content> {
            val finalized = transcripts
                .filter { !it.isPartial && it.text.isNotBlank() }
                .takeLast(maxTurns)
            val result = ArrayList<Content>(finalized.size)
            for (line in finalized) {
                val role = if (line.role == AiChatRole.USER) "user" else "model"
                val text = line.text.trim()
                if (result.isEmpty() && role == "model") continue
                val prev = result.lastOrNull()
                if (prev != null && prev.role == role) {
                    val prevText = prev.parts.joinToString(" ") {
                        (it as? com.google.firebase.ai.type.TextPart)?.text.orEmpty()
                    }
                    result[result.lastIndex] = content(role) { text("$prevText $text".trim()) }
                } else {
                    result.add(content(role) { text(text) })
                }
            }
            return result
        }

        fun isHardAuthError(e: Throwable): Boolean {
            return AppCheckConfig.isAppCheckAuthError(e) ||
                LIVE_AUTH_HTTP_REGEX.containsMatchIn(e.message.orEmpty())
        }

        fun formatFriendlyLiveError(e: Throwable): String {
            val msg = e.message.orEmpty()
            val lower = msg.lowercase()
            return when {
                AppCheckConfig.isAppCheckAuthError(e) -> AppCheckConfig.buildDiagnosticGuidance()
                "401" in lower || "403" in lower -> "Akses Gemini Live API ditolak (401/403). Periksa konfigurasi Firebase AI Logic di console."
                "429" in lower || "quota" in lower -> "Batas kuota Live Call sementara penuh. Coba beberapa saat lagi."
                msg.isNotBlank() -> msg
                else -> "Sesi Live Call terputus."
            }
        }

        fun isTransientLiveError(e: Throwable): Boolean {
            if (e is RequestTimeoutException || e is QuotaExceededException || e is TimeoutCancellationException) {
                return true
            }
            if (isHardAuthError(e)) return false
            val msg = e.message.orEmpty().lowercase()
            if (e is ServerException) {
                return LIVE_TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                    LIVE_TRANSIENT_PHRASES.any { it in msg }
            }
            return LIVE_TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                LIVE_TRANSIENT_PHRASES.any { it in msg }
        }
    }
}
