package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LearningAccountDao {
    @Query("SELECT * FROM learning_accounts ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<LearningAccountEntity>>

    @Query("SELECT * FROM learning_accounts ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<LearningAccountEntity>

    @Query("SELECT * FROM learning_accounts WHERE accountId = :accountId LIMIT 1")
    suspend fun getById(accountId: String): LearningAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: LearningAccountEntity)

    @Query("DELETE FROM learning_accounts WHERE accountId = :accountId")
    suspend fun deleteById(accountId: String)
}

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects WHERE ownerId = :ownerId ORDER BY name COLLATE NOCASE ASC")
    fun observeByOwner(ownerId: String): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE ownerId = :ownerId ORDER BY name COLLATE NOCASE ASC")
    suspend fun getByOwnerOnce(ownerId: String): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE ownerId = :ownerId AND id = :id LIMIT 1")
    suspend fun getById(ownerId: String, id: Long): SubjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subject: SubjectEntity): Long

    @Update
    suspend fun update(subject: SubjectEntity)

    @Query("DELETE FROM subjects WHERE ownerId = :ownerId AND id = :id")
    suspend fun deleteById(ownerId: String, id: Long)

    @Query("DELETE FROM subjects WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)
}

@Dao
interface TimetableSlotDao {
    @Query("SELECT * FROM timetable_slots WHERE ownerId = :ownerId ORDER BY dayOfWeek ASC, sortOrder ASC, startMinutes ASC")
    fun observeByOwner(ownerId: String): Flow<List<TimetableSlotEntity>>

    @Query("SELECT * FROM timetable_slots WHERE ownerId = :ownerId ORDER BY dayOfWeek ASC, sortOrder ASC, startMinutes ASC")
    suspend fun getByOwnerOnce(ownerId: String): List<TimetableSlotEntity>

    @Query("SELECT * FROM timetable_slots WHERE ownerId = :ownerId AND dayOfWeek = :dayOfWeek ORDER BY sortOrder ASC, startMinutes ASC")
    suspend fun getByOwnerAndDayOnce(ownerId: String, dayOfWeek: Int): List<TimetableSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(slot: TimetableSlotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(slots: List<TimetableSlotEntity>)

    @Update
    suspend fun update(slot: TimetableSlotEntity)

    @Query("DELETE FROM timetable_slots WHERE ownerId = :ownerId AND id = :id")
    suspend fun deleteById(ownerId: String, id: Long)

    @Query("DELETE FROM timetable_slots WHERE ownerId = :ownerId AND subjectId = :subjectId")
    suspend fun deleteBySubject(ownerId: String, subjectId: Long)

    @Query("DELETE FROM timetable_slots WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)
}

@Dao
interface AcademicEventDao {
    @Query("SELECT * FROM academic_events WHERE ownerId = :ownerId ORDER BY startMillis ASC")
    fun observeByOwner(ownerId: String): Flow<List<AcademicEventEntity>>

    @Query("SELECT * FROM academic_events WHERE ownerId = :ownerId ORDER BY startMillis ASC")
    suspend fun getByOwnerOnce(ownerId: String): List<AcademicEventEntity>

    @Query("SELECT * FROM academic_events WHERE ownerId = :ownerId AND id = :id LIMIT 1")
    suspend fun getById(ownerId: String, id: Long): AcademicEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: AcademicEventEntity): Long

    @Update
    suspend fun update(event: AcademicEventEntity)

    @Query("DELETE FROM academic_events WHERE ownerId = :ownerId AND id = :id")
    suspend fun deleteById(ownerId: String, id: Long)

    @Query("DELETE FROM academic_events WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)
}

@Dao
interface CornellNoteDao {
    @Query("SELECT * FROM cornell_notes WHERE ownerId = :ownerId ORDER BY updatedAt DESC")
    fun observeByOwner(ownerId: String): Flow<List<CornellNoteEntity>>

    @Query("SELECT * FROM cornell_notes WHERE ownerId = :ownerId ORDER BY updatedAt DESC")
    suspend fun getByOwnerOnce(ownerId: String): List<CornellNoteEntity>

    @Query("SELECT * FROM cornell_notes WHERE ownerId = :ownerId AND id = :id LIMIT 1")
    suspend fun getById(ownerId: String, id: Long): CornellNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: CornellNoteEntity): Long

    @Update
    suspend fun update(note: CornellNoteEntity)

    @Query("DELETE FROM cornell_notes WHERE ownerId = :ownerId AND id = :id")
    suspend fun deleteById(ownerId: String, id: Long)

    @Query("DELETE FROM cornell_notes WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)
}

@Dao
interface LearningMaterialDao {
    @Query("SELECT * FROM learning_materials WHERE ownerId = :ownerId ORDER BY updatedAt DESC")
    fun observeByOwner(ownerId: String): Flow<List<LearningMaterialEntity>>

    @Query("SELECT * FROM learning_materials WHERE ownerId = :ownerId ORDER BY updatedAt DESC")
    suspend fun getByOwnerOnce(ownerId: String): List<LearningMaterialEntity>

    @Query("SELECT * FROM learning_materials WHERE ownerId = :ownerId AND id = :id LIMIT 1")
    suspend fun getById(ownerId: String, id: Long): LearningMaterialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(material: LearningMaterialEntity): Long

    @Update
    suspend fun update(material: LearningMaterialEntity)

    @Query("DELETE FROM learning_materials WHERE ownerId = :ownerId AND id = :id")
    suspend fun deleteById(ownerId: String, id: Long)

    @Query("DELETE FROM learning_materials WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)
}

@Dao
interface LearningChunkDao {
    @Query("SELECT * FROM learning_chunks WHERE ownerId = :ownerId")
    suspend fun getByOwnerOnce(ownerId: String): List<LearningChunkEntity>

    @Query("SELECT * FROM learning_chunks WHERE ownerId = :ownerId AND subjectId = :subjectId")
    suspend fun getByOwnerAndSubjectOnce(ownerId: String, subjectId: Long): List<LearningChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(chunks: List<LearningChunkEntity>)

    @Query("DELETE FROM learning_chunks WHERE ownerId = :ownerId AND sourceType = :sourceType AND sourceId = :sourceId")
    suspend fun deleteForSource(ownerId: String, sourceType: String, sourceId: Long)

    @Query("DELETE FROM learning_chunks WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)
}

@Dao
interface LearningAssessmentDao {
    @Query("SELECT * FROM learning_assessments WHERE ownerId = :ownerId ORDER BY createdAt DESC")
    fun observeByOwner(ownerId: String): Flow<List<LearningAssessmentEntity>>

    @Query("SELECT * FROM learning_assessments WHERE ownerId = :ownerId ORDER BY createdAt DESC")
    suspend fun getByOwnerOnce(ownerId: String): List<LearningAssessmentEntity>

    @Query("SELECT * FROM learning_assessments WHERE ownerId = :ownerId AND id = :id LIMIT 1")
    suspend fun getById(ownerId: String, id: Long): LearningAssessmentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(assessment: LearningAssessmentEntity): Long

    @Update
    suspend fun update(assessment: LearningAssessmentEntity)

    @Query("DELETE FROM learning_assessments WHERE ownerId = :ownerId AND id = :id")
    suspend fun deleteById(ownerId: String, id: Long)

    @Query("DELETE FROM learning_assessments WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)
}
