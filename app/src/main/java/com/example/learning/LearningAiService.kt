package com.example.learning

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val LEARNING_AI_TAG = "LearningAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"

data class DocumentOcrAnalysis(
    val extractedText: String = "",
    val suggestedSubject: String = "",
    val suggestedTopic: String = "",
    val suggestedFolder: String = "Umum",
    val summary: String = "",
    val keywords: List<String> = emptyList()
)

data class CornellAiDraft(
    val cueText: String = "",
    val aiSummary: String = ""
)

data class QuizQuestionItem(
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanation: String = ""
)

class LearningAiService {

    private val ocrSchema = Schema.obj(
        mapOf(
            "extractedText" to Schema.string("Teks lengkap hasil OCR dari foto atau dokumen"),
            "suggestedSubject" to Schema.string("Nama mata pelajaran yang paling cocok"),
            "suggestedTopic" to Schema.string("Topik utama materi"),
            "suggestedFolder" to Schema.string("Nama folder arsip yang rapi"),
            "summary" to Schema.string("Ringkasan singkat materi dalam Bahasa Indonesia"),
            "keywords" to Schema.array(Schema.string("Kata kunci penting"))
        )
    )

    private val cornellSchema = Schema.obj(
        mapOf(
            "cueText" to Schema.string("Daftar kata kunci & pertanyaan pemicu untuk kolom Cue Cornell"),
            "aiSummary" to Schema.string("Kesimpulan & intisari ringkas untuk bagian Summary Cornell")
        )
    )

    private val quizSchema = Schema.obj(
        mapOf(
            "questions" to Schema.array(
                Schema.obj(
                    mapOf(
                        "question" to Schema.string("Pertanyaan latihan"),
                        "options" to Schema.array(Schema.string("Pilihan jawaban A-D")),
                        "correctIndex" to Schema.integer("Indeks jawaban benar 0 sampai 3"),
                        "explanation" to Schema.string("Penjelasan singkat mengapa jawaban benar")
                    )
                )
            )
        )
    )

    suspend fun analyzeMaterialImage(
        bitmap: Bitmap,
        knownSubjects: List<String>,
        existingHintTitle: String = ""
    ): Result<DocumentOcrAnalysis> = withContext(Dispatchers.IO) {
        runCatching {
            val subjectHint = if (knownSubjects.isEmpty()) {
                "Belum ada daftar mapel tetap; tebak nama mata pelajaran umum yang paling tepat."
            } else {
                "Pilih salah satu mata pelajaran berikut jika cocok: ${knownSubjects.joinToString(", ")}."
            }
            val promptText = """
                Lakukan OCR lengkap pada gambar/dokumen catatan belajar ini.
                1. Ekstrak seluruh teks tulisan tangan atau teks cetak seakurat mungkin ke `extractedText`.
                2. Identifikasi mata pelajaran (`suggestedSubject`), topik (`suggestedTopic`), folder rapi (`suggestedFolder`), kata kunci (`keywords`), dan ringkasan jelas dalam Bahasa Indonesia (`summary`).
                $subjectHint
                ${if (existingHintTitle.isNotBlank()) "Judul awal dari pengguna: $existingHintTitle" else ""}
            """.trimIndent()

            val rawJson = callStructuredJson(
                schema = ocrSchema,
                maxTokens = 4096
            ) {
                content("user") {
                    image(bitmap)
                    text(promptText)
                }
            }
            parseOcrAnalysisJson(rawJson)
        }
    }

    suspend fun analyzeTextDocument(
        rawText: String,
        knownSubjects: List<String>,
        title: String = ""
    ): Result<DocumentOcrAnalysis> = withContext(Dispatchers.IO) {
        runCatching {
            val subjectHint = if (knownSubjects.isEmpty()) "" else "Mata pelajaran tersedia: ${knownSubjects.joinToString(", ")}."
            val promptText = """
                Analisis materi belajar berikut ($title).
                $subjectHint
                Kembalikan `extractedText` (rapikan jika perlu tanpa menghilangkan isi penting), `suggestedSubject`, `suggestedTopic`, `suggestedFolder`, `summary`, dan `keywords` dalam Bahasa Indonesia.
                
                Materi:
                ${rawText.take(8000)}
            """.trimIndent()
            val rawJson = callStructuredJson(schema = ocrSchema, maxTokens = 4096) {
                content("user") { text(promptText) }
            }
            parseOcrAnalysisJson(rawJson)
        }
    }

    suspend fun generateCornellAssist(
        subjectName: String,
        title: String,
        notesText: String
    ): Result<CornellAiDraft> = withContext(Dispatchers.IO) {
        runCatching {
            val promptText = """
                Dari catatan belajar gaya Cornell berikut (Mapel: ${subjectName.ifBlank { "Umum" }}, Judul: $title), buatkan:
                1. `cueText`: 4–6 kata kunci & pertanyaan pemicu untuk kolom Cue.
                2. `aiSummary`: ringkasan kesimpulan terstruktur (2–4 kalimat) dalam Bahasa Indonesia.
                
                Isi Kolom Notes:
                ${notesText.take(6000)}
            """.trimIndent()
            val rawJson = callStructuredJson(schema = cornellSchema, maxTokens = 2048) {
                content("user") { text(promptText) }
            }
            parseCornellDraftJson(rawJson)
        }
    }

    private fun parseOcrAnalysisJson(rawJson: String): DocumentOcrAnalysis {
        val obj = JSONObject(rawJson)
        val kwArr = obj.optJSONArray("keywords") ?: JSONArray()
        val keywords = (0 until kwArr.length())
            .mapNotNull { idx -> kwArr.optString(idx).trim().takeIf { it.isNotBlank() } }
        return DocumentOcrAnalysis(
            extractedText = obj.optString("extractedText").trim(),
            suggestedSubject = obj.optString("suggestedSubject").trim(),
            suggestedTopic = obj.optString("suggestedTopic").trim(),
            suggestedFolder = obj.optString("suggestedFolder").trim().ifBlank { "Umum" },
            summary = obj.optString("summary").trim(),
            keywords = keywords
        )
    }

    private fun parseCornellDraftJson(rawJson: String): CornellAiDraft {
        val obj = JSONObject(rawJson)
        return CornellAiDraft(
            cueText = obj.optString("cueText").trim(),
            aiSummary = obj.optString("aiSummary").trim()
        )
    }

    suspend fun generateAssessmentQuestions(
        subjectName: String,
        cognitiveLevel: String,
        sourceContext: String,
        questionCount: Int = 5
    ): Result<List<QuizQuestionItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val promptText = """
                Buat $questionCount soal latihan pilihan ganda (4 opsi per soal) untuk mata pelajaran "$subjectName" pada tingkat kognitif "$cognitiveLevel" dalam Bahasa Indonesia.
                Gunakan materi sumber berikut sebagai basis utama jika tersedia:
                ${sourceContext.take(6000).ifBlank { "Materi kurikulum sekolah umum untuk $subjectName" }}
            """.trimIndent()
            val rawJson = callStructuredJson(schema = quizSchema, maxTokens = 4096) {
                content("user") { text(promptText) }
            }
            val obj = JSONObject(rawJson)
            val arr = obj.optJSONArray("questions") ?: JSONArray()
            val items = mutableListOf<QuizQuestionItem>()
            for (i in 0 until arr.length()) {
                val q = arr.optJSONObject(i) ?: continue
                val question = q.optString("question").trim()
                val optsArr = q.optJSONArray("options") ?: continue
                val opts = (0 until optsArr.length()).map { idx -> optsArr.optString(idx).trim() }
                    .filter { it.isNotBlank() }
                if (question.isBlank() || opts.size < 2) continue
                items.add(
                    QuizQuestionItem(
                        question = question,
                        options = opts,
                        correctIndex = q.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex),
                        explanation = q.optString("explanation").trim()
                    )
                )
            }
            if (items.isEmpty()) error("Model tidak mengembalikan butir soal yang valid.")
            items
        }
    }

    suspend fun synthesizeAcademicAnswer(
        question: String,
        personalContextBlock: String,
        webContextBlock: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val prompt = """
                Kamu adalah Lunari, tutor belajar cerdas dan suportif. Jawab pertanyaan siswa dalam Bahasa Indonesia yang jelas, terstruktur, dan mudah dipahami.
                Aturan wajib:
                1. Bedakan dengan jelas bagian "[Arsip Pribadi]" (catatan Cornell & materi belajar milik siswa) dan "[Referensi Internet]" jika keduanya ada.
                2. Jangan mengarang isi file yang tidak ada di konteks. Jika arsip pribadi kosong, katakan jujur bahwa jawaban ini memakai referensi umum/internet.
                3. Berikan langkah belajar atau poin ringkas agar mudah dipahami.

                Pertanyaan siswa:
                $question

                Konteks [Arsip Pribadi]:
                ${personalContextBlock.ifBlank { "(Belum ada catatan pribadi yang relevan)" }}

                Konteks [Referensi Internet]:
                ${webContextBlock.ifBlank { "(Tidak ada hasil web / sedang offline)" }}
            """.trimIndent()

            val payload = content("user") { text(prompt) }
            com.example.ai.AppCheckConfig.awaitValidToken(forceRefresh = false)
            val models = listOf(
                PRIMARY_MODEL to ThinkingLevel.LOW,
                FALLBACK_MODEL to ThinkingLevel.MINIMAL
            )
            var lastError: Throwable? = null
            for ((index, pair) in models.withIndex()) {
                val (modelName, thinking) = pair
                try {
                    val model = Firebase.ai.generativeModel(
                        modelName = modelName,
                        generationConfig = generationConfig {
                            thinkingConfig = thinkingConfig {
                                thinkingLevel = thinking
                            }
                            maxOutputTokens = 2048
                        }
                    )
                    val sb = StringBuilder()
                    val timeoutMs = if (index == 0) 20_000L else 30_000L
                    withTimeout(timeoutMs) {
                        model.generateContentStream(payload).collect { chunk ->
                            chunk.text?.let { sb.append(it) }
                        }
                    }
                    val result = sb.toString().trim()
                    if (result.isNotEmpty()) return@runCatching result
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(LEARNING_AI_TAG, "Tutor synthesis model $modelName failed", e)
                }
            }
            throw lastError ?: IllegalStateException("Gagal merangkum jawaban belajar.")
        }
    }

    private suspend fun callStructuredJson(
        schema: Schema,
        maxTokens: Int,
        contentBuilder: () -> com.google.firebase.ai.type.Content
    ): String {
        val payload = contentBuilder()
        com.example.ai.AppCheckConfig.awaitValidToken(forceRefresh = false)
        val models = listOf(
            PRIMARY_MODEL to ThinkingLevel.LOW,
            FALLBACK_MODEL to ThinkingLevel.MINIMAL
        )
        var lastError: Throwable? = null
        for ((index, pair) in models.withIndex()) {
            val (modelName, thinking) = pair
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = modelName,
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig {
                            thinkingLevel = thinking
                        }
                        responseMimeType = "application/json"
                        responseSchema = schema
                        maxOutputTokens = maxTokens
                    }
                )
                val sb = StringBuilder()
                val timeoutMs = if (index == 0) 25_000L else 35_000L
                withTimeout(timeoutMs) {
                    model.generateContentStream(payload).collect { chunk ->
                        chunk.text?.let { sb.append(it) }
                    }
                }
                val raw = sb.toString().trim()
                if (raw.isNotEmpty()) return raw
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(LEARNING_AI_TAG, "Structured JSON model $modelName failed", e)
            }
        }
        throw lastError ?: IllegalStateException("Gagal memproses AI.")
    }

    companion object {
        fun serializeQuizQuestions(questions: List<QuizQuestionItem>): String {
            val arr = JSONArray()
            questions.forEach { q ->
                val obj = JSONObject().apply {
                    put("question", q.question)
                    put("options", JSONArray(q.options))
                    put("correctIndex", q.correctIndex)
                    put("explanation", q.explanation)
                }
                arr.put(obj)
            }
            return arr.toString()
        }

        fun parseQuizQuestions(raw: String): List<QuizQuestionItem> = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val qText = obj.optString("question").trim()
                val optsArr = obj.optJSONArray("options") ?: return@mapNotNull null
                val opts = (0 until optsArr.length()).map { idx -> optsArr.optString(idx) }
                if (qText.isBlank() || opts.isEmpty()) return@mapNotNull null
                QuizQuestionItem(
                    question = qText,
                    options = opts,
                    correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex),
                    explanation = obj.optString("explanation")
                )
            }
        }.getOrDefault(emptyList())
    }
}
