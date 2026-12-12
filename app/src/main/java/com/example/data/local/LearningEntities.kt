package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object AcademicEventTypes {
    const val EXAM = "EXAM"
    const val ASSIGNMENT = "ASSIGNMENT"
    const val SCHOOL_ACTIVITY = "SCHOOL_ACTIVITY"
    const val STUDY_SESSION = "STUDY_SESSION"
}

object LearningMaterialTypes {
    const val PHOTO = "PHOTO"
    const val HANDWRITTEN_NOTE = "HANDWRITTEN_NOTE"
    const val SCAN = "SCAN"
    const val PDF = "PDF"
    const val TEXT = "TEXT"
}

object LearningOcrStatus {
    const val NONE = "NONE"
    const val PROCESSING = "PROCESSING"
    const val DONE = "DONE"
    const val OFFLINE_QUEUED = "OFFLINE_QUEUED"
    const val ERROR = "ERROR"
}

object LearningSourceTypes {
    const val CORNELL = "CORNELL"
    const val MATERIAL = "MATERIAL"
}

@Entity(tableName = "learning_accounts")
data class LearningAccountEntity(
    @PrimaryKey val accountId: String,
    val displayName: String,
    val handle: String = "",
    val academicYear: String = "",
    val gradeOrMajor: String = "",
    val pinCode: String = "",
    val avatarColorHex: String = "#5B8FA8",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subjects",
    indices = [Index(value = ["ownerId"])]
)
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val name: String,
    val code: String = "",
    val teacherName: String = "",
    val defaultRoom: String = "",
    val colorHex: String = "#5B8FA8",
    val academicYear: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "timetable_slots",
    indices = [Index(value = ["ownerId"]), Index(value = ["ownerId", "dayOfWeek"])]
)
data class TimetableSlotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val subjectId: Long,
    val dayOfWeek: Int, // 1 = Senin .. 7 = Minggu
    val periodLabel: String = "",
    val startMinutes: Int, // minutes since 00:00
    val endMinutes: Int,
    val roomOverride: String = "",
    val teacherOverride: String = "",
    val reminderMinutesBefore: Int = 15,
    val reminderEnabled: Boolean = true,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "academic_events",
    indices = [Index(value = ["ownerId"]), Index(value = ["ownerId", "startMillis"])]
)
data class AcademicEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val subjectId: Long? = null,
    val eventType: String = AcademicEventTypes.ASSIGNMENT,
    val title: String,
    val description: String = "",
    val startMillis: Long,
    val endMillis: Long = 0L,
    val reminderMinutesBefore: Int = 60,
    val reminderEnabled: Boolean = true,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cornell_notes",
    indices = [Index(value = ["ownerId"]), Index(value = ["ownerId", "subjectId"])]
)
data class CornellNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val subjectId: Long? = null,
    val academicYear: String = "",
    val title: String,
    val topic: String = "",
    val cueText: String = "",
    val notesText: String = "",
    val manualSummary: String = "",
    val aiSummary: String = "",
    val attachmentPathsJson: String = "[]",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val coverImagePath: String = "",
    val coverConfigJson: String = "",
    val collagesJson: String = "[]",
    val cueHighlightsJson: String = "",
    val folderName: String = "",
    val isPinned: Boolean = false
)

@Entity(
    tableName = "learning_materials",
    indices = [Index(value = ["ownerId"]), Index(value = ["ownerId", "subjectId"])]
)
data class LearningMaterialEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val subjectId: Long? = null,
    val folderName: String = "Umum",
    val academicYear: String = "",
    val materialType: String = LearningMaterialTypes.PHOTO,
    val originalFilePath: String = "",
    val thumbnailPath: String = "",
    val title: String,
    val topic: String = "",
    val extractedText: String = "",
    val aiSummary: String = "",
    val keywordsJson: String = "[]",
    val ocrStatus: String = LearningOcrStatus.NONE,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "learning_chunks",
    indices = [Index(value = ["ownerId"]), Index(value = ["ownerId", "sourceType", "sourceId"])]
)
data class LearningChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val sourceType: String,
    val sourceId: Long,
    val subjectId: Long? = null,
    val title: String,
    val chunkText: String,
    val keywords: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "learning_assessments",
    indices = [Index(value = ["ownerId"])]
)
data class LearningAssessmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val subjectId: Long? = null,
    val title: String,
    val cognitiveLevel: String = "C2 • Pemahaman",
    val questionsJson: String = "[]",
    val lastScore: Int = -1,
    val totalQuestions: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
