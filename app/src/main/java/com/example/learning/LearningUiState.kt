package com.example.learning

import com.example.data.local.*
import com.example.data.repository.RagSearchHit

data class PendingArchiveSuggestion(
    val materialId: Long,
    val title: String,
    val suggestedSubjectName: String,
    val suggestedSubjectId: Long?,
    val suggestedFolder: String,
    val suggestedTopic: String
)

data class LearningTutorResult(
    val query: String,
    val answerText: String,
    val personalHits: List<RagSearchHit> = emptyList(),
    val webResults: List<EducationalWebResult> = emptyList(),
    val webError: String? = null
)

data class LearningUiState(
    val accounts: List<LearningAccountEntity> = emptyList(),
    val activeAccount: LearningAccountEntity = LearningAccountEntity(
        accountId = "default_local",
        displayName = "Pelajar Lunari",
        handle = "pelajar.lunari",
        academicYear = "2025/2026",
        gradeOrMajor = "Ruang Belajar Pribadi"
    ),
    val subjects: List<SubjectEntity> = emptyList(),
    val timetableSlots: List<TimetableSlotEntity> = emptyList(),
    val academicEvents: List<AcademicEventEntity> = emptyList(),
    val cornellNotes: List<CornellNoteEntity> = emptyList(),
    val materials: List<LearningMaterialEntity> = emptyList(),
    val assessments: List<LearningAssessmentEntity> = emptyList(),
    val pendingArchiveSuggestion: PendingArchiveSuggestion? = null,
    val isOcrProcessing: Boolean = false,
    val isGeneratingQuiz: Boolean = false,
    val isGeneratingCornellAssist: Boolean = false,
    val isTutorSearching: Boolean = false,
    val activeTutorResult: LearningTutorResult? = null
)
