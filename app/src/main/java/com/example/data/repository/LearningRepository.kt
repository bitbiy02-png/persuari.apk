package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.data.local.*
import com.example.data.storage.InternalMediaStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class RagSearchHit(
    val sourceType: String,
    val sourceId: Long,
    val title: String,
    val subjectName: String,
    val excerpt: String,
    val score: Double
)

class LearningRepository(
    private val context: Context,
    private val database: UniverseDatabase,
    private val mediaStorage: InternalMediaStorage
) {
    private val accountDao = database.learningAccountDao()
    private val subjectDao = database.subjectDao()
    private val timetableDao = database.timetableSlotDao()
    private val eventDao = database.academicEventDao()
    private val cornellDao = database.cornellNoteDao()
    private val materialDao = database.learningMaterialDao()
    private val chunkDao = database.learningChunkDao()
    private val assessmentDao = database.learningAssessmentDao()

    private val prefs = context.getSharedPreferences("lunari_learning_account_prefs", Context.MODE_PRIVATE)

    fun observeAccounts(): Flow<List<LearningAccountEntity>> = accountDao.observeAll()
    fun observeSubjects(ownerId: String): Flow<List<SubjectEntity>> = subjectDao.observeByOwner(ownerId)
    fun observeTimetable(ownerId: String): Flow<List<TimetableSlotEntity>> = timetableDao.observeByOwner(ownerId)
    fun observeAcademicEvents(ownerId: String): Flow<List<AcademicEventEntity>> = eventDao.observeByOwner(ownerId)
    fun observeCornellNotes(ownerId: String): Flow<List<CornellNoteEntity>> = cornellDao.observeByOwner(ownerId)
    fun observeMaterials(ownerId: String): Flow<List<LearningMaterialEntity>> = materialDao.observeByOwner(ownerId)
    fun observeAssessments(ownerId: String): Flow<List<LearningAssessmentEntity>> = assessmentDao.observeByOwner(ownerId)

    fun getStoredActiveAccountId(): String =
        prefs.getString(KEY_ACTIVE_ACCOUNT_ID, DEFAULT_ACCOUNT_ID).orEmpty().ifBlank { DEFAULT_ACCOUNT_ID }

    fun saveActiveAccountId(accountId: String) {
        prefs.edit().putString(KEY_ACTIVE_ACCOUNT_ID, accountId).apply()
    }

    suspend fun ensureDefaultAccount(profileName: String = "Pelajar Lunari"): LearningAccountEntity {
        val existingList = accountDao.getAllOnce()
        val storedId = getStoredActiveAccountId()
        val match = existingList.firstOrNull { it.accountId == storedId }
        if (match != null) return match
        if (existingList.isNotEmpty()) {
            saveActiveAccountId(existingList.first().accountId)
            return existingList.first()
        }
        val cleanName = profileName.trim().ifBlank { "Pelajar Lunari" }
        val handle = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), ".").trim('.').ifBlank { "pelajar" }
        val created = LearningAccountEntity(
            accountId = DEFAULT_ACCOUNT_ID,
            displayName = cleanName,
            handle = handle,
            academicYear = "2025/2026",
            gradeOrMajor = "Ruang Belajar Pribadi",
            pinCode = "",
            avatarColorHex = "#5B8FA8"
        )
        accountDao.upsert(created)
        saveActiveAccountId(created.accountId)
        return created
    }

    suspend fun createOrUpdateAccount(
        accountId: String?,
        displayName: String,
        handle: String,
        academicYear: String,
        gradeOrMajor: String,
        pinCode: String,
        avatarColorHex: String = "#5B8FA8"
    ): LearningAccountEntity {
        val id = accountId?.takeIf { it.isNotBlank() } ?: "acc_${UUID.randomUUID().toString().take(8)}"
        val existing = accountDao.getById(id)
        val cleanName = displayName.trim().ifBlank { "Pelajar Baru" }
        val cleanHandle = handle.trim().ifBlank {
            cleanName.lowercase().replace(Regex("[^a-z0-9]+"), ".").trim('.').ifBlank { "pelajar" }
        }
        val entity = LearningAccountEntity(
            accountId = id,
            displayName = cleanName,
            handle = cleanHandle,
            academicYear = academicYear.trim().ifBlank { "2025/2026" },
            gradeOrMajor = gradeOrMajor.trim(),
            pinCode = pinCode.trim().take(6),
            avatarColorHex = avatarColorHex.ifBlank { "#5B8FA8" },
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        accountDao.upsert(entity)
        return entity
    }

    suspend fun deleteAccountWithAllData(accountId: String) {
        if (accountId == DEFAULT_ACCOUNT_ID && accountDao.getAllOnce().size <= 1) return
        subjectDao.deleteAllForOwner(accountId)
        timetableDao.deleteAllForOwner(accountId)
        eventDao.deleteAllForOwner(accountId)
        cornellDao.deleteAllForOwner(accountId)
        val mats = materialDao.getByOwnerOnce(accountId)
        mats.forEach { mat ->
            if (mat.originalFilePath.isNotBlank()) mediaStorage.deleteFileSafely(mat.originalFilePath)
            if (mat.thumbnailPath.isNotBlank()) mediaStorage.deleteFileSafely(mat.thumbnailPath)
        }
        materialDao.deleteAllForOwner(accountId)
        chunkDao.deleteAllForOwner(accountId)
        assessmentDao.deleteAllForOwner(accountId)
        accountDao.deleteById(accountId)
    }

    // --- Subjects ---
    suspend fun saveSubject(
        ownerId: String,
        id: Long = 0L,
        name: String,
        code: String,
        teacherName: String,
        defaultRoom: String,
        colorHex: String,
        academicYear: String
    ): Long {
        val existing = if (id > 0L) subjectDao.getById(ownerId, id) else null
        return subjectDao.insert(
            SubjectEntity(
                id = id,
                ownerId = ownerId,
                name = name.trim(),
                code = code.trim(),
                teacherName = teacherName.trim(),
                defaultRoom = defaultRoom.trim(),
                colorHex = colorHex.ifBlank { "#5B8FA8" },
                academicYear = academicYear.trim(),
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSubject(ownerId: String, subjectId: Long) {
        timetableDao.deleteBySubject(ownerId, subjectId)
        subjectDao.deleteById(ownerId, subjectId)
    }

    // --- Weekly Timetable ---
    suspend fun saveTimetableSlot(
        ownerId: String,
        id: Long = 0L,
        subjectId: Long,
        dayOfWeek: Int,
        periodLabel: String,
        startMinutes: Int,
        endMinutes: Int,
        roomOverride: String,
        teacherOverride: String,
        reminderMinutesBefore: Int,
        reminderEnabled: Boolean
    ): Long {
        val existingDaySlots = timetableDao.getByOwnerAndDayOnce(ownerId, dayOfWeek)
        val existingSlot = existingDaySlots.firstOrNull { it.id == id }
        val sortOrder = existingSlot?.sortOrder ?: (existingDaySlots.maxOfOrNull { it.sortOrder }?.plus(1) ?: 0)
        return timetableDao.insert(
            TimetableSlotEntity(
                id = id,
                ownerId = ownerId,
                subjectId = subjectId,
                dayOfWeek = dayOfWeek.coerceIn(1, 7),
                periodLabel = periodLabel.trim(),
                startMinutes = startMinutes.coerceIn(0, 23 * 60 + 59),
                endMinutes = endMinutes.coerceIn(startMinutes + 5, 24 * 60),
                roomOverride = roomOverride.trim(),
                teacherOverride = teacherOverride.trim(),
                reminderMinutesBefore = reminderMinutesBefore.coerceIn(0, 180),
                reminderEnabled = reminderEnabled,
                sortOrder = sortOrder
            )
        )
    }

    suspend fun moveTimetableSlot(ownerId: String, dayOfWeek: Int, slotId: Long, moveUp: Boolean) {
        val list = timetableDao.getByOwnerAndDayOnce(ownerId, dayOfWeek).toMutableList()
        val idx = list.indexOfFirst { it.id == slotId }
        if (idx < 0) return
        val target = if (moveUp) idx - 1 else idx + 1
        if (target !in list.indices) return
        val item = list.removeAt(idx)
        list.add(target, item)
        val reindexed = list.mapIndexed { index, slot -> slot.copy(sortOrder = index) }
        timetableDao.insertAll(reindexed)
    }

    suspend fun deleteTimetableSlot(ownerId: String, slotId: Long) {
        timetableDao.deleteById(ownerId, slotId)
    }

    suspend fun getTimetableOnce(ownerId: String): List<TimetableSlotEntity> =
        timetableDao.getByOwnerOnce(ownerId)

    suspend fun getSubjectsOnce(ownerId: String): List<SubjectEntity> =
        subjectDao.getByOwnerOnce(ownerId)

    // --- Academic Events ---
    suspend fun saveAcademicEvent(
        ownerId: String,
        id: Long = 0L,
        subjectId: Long?,
        eventType: String,
        title: String,
        description: String,
        startMillis: Long,
        endMillis: Long = 0L,
        reminderMinutesBefore: Int = 60,
        reminderEnabled: Boolean = true,
        isCompleted: Boolean = false
    ): Long {
        val existing = if (id > 0L) eventDao.getById(ownerId, id) else null
        return eventDao.insert(
            AcademicEventEntity(
                id = id,
                ownerId = ownerId,
                subjectId = subjectId,
                eventType = eventType,
                title = title.trim(),
                description = description.trim(),
                startMillis = startMillis,
                endMillis = endMillis,
                reminderMinutesBefore = reminderMinutesBefore.coerceIn(0, 7 * 24 * 60),
                reminderEnabled = reminderEnabled,
                isCompleted = isCompleted,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
        )
    }

    suspend fun toggleAcademicEventCompleted(ownerId: String, event: AcademicEventEntity) {
        if (event.ownerId != ownerId) return
        eventDao.update(event.copy(isCompleted = !event.isCompleted))
    }

    suspend fun deleteAcademicEvent(ownerId: String, eventId: Long) {
        eventDao.deleteById(ownerId, eventId)
    }

    suspend fun getAcademicEventsOnce(ownerId: String): List<AcademicEventEntity> =
        eventDao.getByOwnerOnce(ownerId)

    // --- Cornell Notes ---
    suspend fun saveCornellNote(
        ownerId: String,
        id: Long = 0L,
        subjectId: Long?,
        academicYear: String,
        title: String,
        topic: String,
        cueText: String,
        notesText: String,
        manualSummary: String,
        aiSummary: String,
        attachmentPaths: List<String>,
        isFavorite: Boolean,
        coverImagePath: String? = null,
        coverConfigJson: String? = null,
        collagesJson: String? = null,
        cueHighlightsJson: String? = null,
        folderName: String? = null,
        isPinned: Boolean? = null
    ): Long {
        val existing = if (id > 0L) cornellDao.getById(ownerId, id) else null
        val now = System.currentTimeMillis()
        val jsonArray = JSONArray().apply { attachmentPaths.forEach { put(it) } }
        val noteId = cornellDao.insert(
            CornellNoteEntity(
                id = id,
                ownerId = ownerId,
                subjectId = subjectId,
                academicYear = academicYear.trim(),
                title = title.trim().ifBlank { "Catatan Cornell Tanpa Judul" },
                topic = topic.trim(),
                cueText = cueText.trim(),
                notesText = notesText.trim(),
                manualSummary = manualSummary.trim(),
                aiSummary = aiSummary.trim(),
                attachmentPathsJson = jsonArray.toString(),
                isFavorite = isFavorite,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                coverImagePath = coverImagePath ?: (existing?.coverImagePath ?: ""),
                coverConfigJson = coverConfigJson ?: (existing?.coverConfigJson ?: ""),
                collagesJson = collagesJson ?: (existing?.collagesJson ?: "[]"),
                cueHighlightsJson = cueHighlightsJson ?: (existing?.cueHighlightsJson ?: ""),
                folderName = folderName ?: (existing?.folderName ?: ""),
                isPinned = isPinned ?: (existing?.isPinned ?: false)
            )
        )
        val combinedBody = buildString {
            if (topic.isNotBlank()) appendLine("Topik: $topic")
            if (cueText.isNotBlank()) appendLine("Kata Kunci & Pertanyaan (Cue):\n$cueText")
            if (notesText.isNotBlank()) appendLine("Catatan Utama:\n$notesText")
            if (manualSummary.isNotBlank()) appendLine("Ringkasan Manual:\n$manualSummary")
            if (aiSummary.isNotBlank()) appendLine("Ringkasan AI:\n$aiSummary")
        }
        reindexSourceChunks(
            ownerId = ownerId,
            sourceType = LearningSourceTypes.CORNELL,
            sourceId = noteId,
            subjectId = subjectId,
            title = title.trim().ifBlank { "Catatan Cornell" },
            fullText = combinedBody,
            keywords = topic
        )
        return noteId
    }

    suspend fun copyCornellAttachment(ownerId: String, uri: Uri): Result<String> =
        mediaStorage.copyAndCompressImage(
            sourceUri = uri,
            customSubdir = "learning/$ownerId/cornell_images"
        )

    suspend fun toggleCornellFavorite(ownerId: String, note: CornellNoteEntity) {
        if (note.ownerId != ownerId) return
        cornellDao.update(note.copy(isFavorite = !note.isFavorite, updatedAt = System.currentTimeMillis()))
    }

    suspend fun toggleCornellPin(ownerId: String, note: CornellNoteEntity) {
        if (note.ownerId != ownerId) return
        cornellDao.update(note.copy(isPinned = !note.isPinned, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteCornellNote(ownerId: String, noteId: Long) {
        cornellDao.deleteById(ownerId, noteId)
        chunkDao.deleteForSource(ownerId, LearningSourceTypes.CORNELL, noteId)
    }

    // --- Smart Learning Archive ---
    suspend fun saveOriginalFileForMaterial(
        ownerId: String,
        sourceUri: Uri,
        materialType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(mediaStorage.rootMediaDir, "learning/$ownerId/originals").apply {
                if (!exists()) mkdirs()
            }
            val mime = context.contentResolver.getType(sourceUri).orEmpty().lowercase()
            val ext = when {
                materialType == LearningMaterialTypes.PDF || mime.contains("pdf") -> "pdf"
                mime.contains("png") -> "png"
                mime.contains("webp") -> "webp"
                mime.contains("plain") || mime.contains("text") -> "txt"
                else -> "jpg"
            }
            val dest = File(dir, "mat_${UUID.randomUUID()}.$ext")
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Tidak dapat membuka berkas yang dipilih.")
            input.use { src ->
                FileOutputStream(dest).use { out ->
                    src.copyTo(out)
                    out.flush()
                    out.fd.sync()
                }
            }
            if (!dest.exists() || dest.length() <= 0L) {
                dest.delete()
                throw IllegalStateException("Gagal menyimpan dokumen asli ke penyimpanan aman.")
            }
            dest.absolutePath
        }
    }

    suspend fun saveMaterial(
        ownerId: String,
        id: Long = 0L,
        subjectId: Long?,
        folderName: String,
        academicYear: String,
        materialType: String,
        originalFilePath: String,
        thumbnailPath: String = "",
        title: String,
        topic: String,
        extractedText: String,
        aiSummary: String,
        keywords: List<String>,
        ocrStatus: String
    ): Long {
        val existing = if (id > 0L) materialDao.getById(ownerId, id) else null
        val now = System.currentTimeMillis()
        val kwJson = JSONArray().apply { keywords.forEach { put(it) } }.toString()
        val cleanTitle = title.trim().ifBlank { "Materi Belajar" }
        val materialId = materialDao.insert(
            LearningMaterialEntity(
                id = id,
                ownerId = ownerId,
                subjectId = subjectId,
                folderName = folderName.trim().ifBlank { "Umum" },
                academicYear = academicYear.trim(),
                materialType = materialType,
                originalFilePath = originalFilePath.ifBlank { existing?.originalFilePath.orEmpty() },
                thumbnailPath = thumbnailPath.ifBlank { existing?.thumbnailPath.orEmpty() },
                title = cleanTitle,
                topic = topic.trim(),
                extractedText = extractedText.trim(),
                aiSummary = aiSummary.trim(),
                keywordsJson = kwJson,
                ocrStatus = ocrStatus,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        val indexText = buildString {
            if (topic.isNotBlank()) appendLine("Topik: $topic")
            if (aiSummary.isNotBlank()) appendLine("Ringkasan: $aiSummary")
            if (extractedText.isNotBlank()) appendLine(extractedText)
        }
        reindexSourceChunks(
            ownerId = ownerId,
            sourceType = LearningSourceTypes.MATERIAL,
            sourceId = materialId,
            subjectId = subjectId,
            title = cleanTitle,
            fullText = indexText,
            keywords = keywords.joinToString(", ")
        )
        return materialId
    }

    suspend fun deleteMaterial(ownerId: String, material: LearningMaterialEntity) {
        if (material.ownerId != ownerId) return
        if (material.originalFilePath.isNotBlank()) {
            mediaStorage.deleteFileSafely(material.originalFilePath)
        }
        if (material.thumbnailPath.isNotBlank()) {
            mediaStorage.deleteFileSafely(material.thumbnailPath)
        }
        materialDao.deleteById(ownerId, material.id)
        chunkDao.deleteForSource(ownerId, LearningSourceTypes.MATERIAL, material.id)
    }

    suspend fun loadBitmapForOcr(filePath: String, isPdf: Boolean, maxDim: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(filePath)
                if (!file.exists()) return@runCatching null
                if (isPdf) {
                    val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    pfd.use { fd ->
                        PdfRenderer(fd).use { renderer ->
                            if (renderer.pageCount <= 0) return@runCatching null
                            renderer.openPage(0).use { page ->
                                val scale = (maxDim.toFloat() / maxOf(page.width, page.height).coerceAtLeast(1)).coerceAtMost(2f)
                                val w = (page.width * scale).toInt().coerceAtLeast(1)
                                val h = (page.height * scale).toInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        }
                    }
                } else {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, opts)
                    var sample = 1
                    while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                        sample *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                }
            }.getOrNull()
        }

    // --- Assessments ---
    suspend fun saveAssessment(assessment: LearningAssessmentEntity): Long =
        assessmentDao.insert(assessment)

    suspend fun deleteAssessment(ownerId: String, id: Long) {
        assessmentDao.deleteById(ownerId, id)
    }

    // --- Personal RAG Chunking & Retrieval (Strictly Isolated by ownerId) ---
    private suspend fun reindexSourceChunks(
        ownerId: String,
        sourceType: String,
        sourceId: Long,
        subjectId: Long?,
        title: String,
        fullText: String,
        keywords: String
    ) {
        chunkDao.deleteForSource(ownerId, sourceType, sourceId)
        val clean = fullText.trim()
        if (clean.isBlank()) return
        val chunks = chunkText(clean, maxChars = 520, overlap = 80).map { piece ->
            LearningChunkEntity(
                ownerId = ownerId,
                sourceType = sourceType,
                sourceId = sourceId,
                subjectId = subjectId,
                title = title,
                chunkText = piece,
                keywords = keywords
            )
        }
        if (chunks.isNotEmpty()) {
            chunkDao.insertAll(chunks)
        }
    }

    suspend fun searchPersonalRag(
        ownerId: String,
        query: String,
        subjectIdFilter: Long? = null,
        limit: Int = 6
    ): List<RagSearchHit> = withContext(Dispatchers.Default) {
        val subjectsMap = subjectDao.getByOwnerOnce(ownerId).associateBy { it.id }
        val chunks = if (subjectIdFilter != null) {
            chunkDao.getByOwnerAndSubjectOnce(ownerId, subjectIdFilter)
        } else {
            chunkDao.getByOwnerOnce(ownerId)
        }
        if (chunks.isEmpty()) return@withContext emptyList()

        val tokens = tokenizeQuery(query)
        val normalizedQuery = query.trim().lowercase()
        val scored = chunks.mapNotNull { chunk ->
            val hayTitle = chunk.title.lowercase()
            val hayKeywords = chunk.keywords.lowercase()
            val hayBody = chunk.chunkText.lowercase()
            val subjectName = chunk.subjectId?.let { subjectsMap[it]?.name }.orEmpty()
            val haySubject = subjectName.lowercase()

            var score = 0.0
            if (normalizedQuery.isNotBlank()) {
                if (normalizedQuery in hayTitle) score += 8.0
                if (normalizedQuery in hayBody) score += 5.0
                if (normalizedQuery in haySubject) score += 4.0
            }
            for (tok in tokens) {
                if (tok in hayTitle) score += 3.5
                if (tok in hayKeywords) score += 3.0
                if (tok in haySubject) score += 2.5
                if (tok in hayBody) {
                    val occurrences = hayBody.windowed(tok.length, 1).count { it == tok }.coerceAtMost(4)
                    score += 1.2 * occurrences
                }
            }
            if (tokens.isEmpty() && normalizedQuery.isBlank()) {
                score = 1.0
            }
            if (score <= 0.0) null
            else RagSearchHit(
                sourceType = chunk.sourceType,
                sourceId = chunk.sourceId,
                title = chunk.title,
                subjectName = subjectName.ifBlank { "Umum" },
                excerpt = chunk.chunkText,
                score = score
            )
        }
        scored.sortedByDescending { it.score }
            .distinctBy { "${it.sourceType}:${it.sourceId}:${it.excerpt.take(40)}" }
            .take(limit)
    }

    companion object {
        const val DEFAULT_ACCOUNT_ID = "default_local"
        private const val KEY_ACTIVE_ACCOUNT_ID = "active_learning_account_id"

        fun parseJsonStringList(raw: String): List<String> = runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
        }.getOrDefault(emptyList())

        fun chunkText(text: String, maxChars: Int = 520, overlap: Int = 80): List<String> {
            val clean = text.trim()
            if (clean.length <= maxChars) return listOf(clean)
            val result = mutableListOf<String>()
            var start = 0
            while (start < clean.length) {
                val end = (start + maxChars).coerceAtMost(clean.length)
                result.add(clean.substring(start, end).trim())
                if (end >= clean.length) break
                start = (end - overlap).coerceAtLeast(start + 1)
            }
            return result
        }

        fun tokenizeQuery(query: String): List<String> {
            val stopWords = setOf(
                "apa", "yang", "dan", "atau", "di", "ke", "dari", "untuk", "dengan",
                "tentang", "tolong", "jelaskan", "cari", "apakah", "the", "and", "for", "of", "in"
            )
            return query.lowercase()
                .split(Regex("[^a-z0-9\\u00C0-\\u024F]+"))
                .filter { it.length >= 2 && it !in stopWords }
                .distinct()
        }
    }
}
