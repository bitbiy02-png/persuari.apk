package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

object DreamPaperTypes {
    const val DREAM_NOTE = "DREAM_NOTE"
    const val POLAROID = "POLAROID"
    const val LETTER = "LETTER"
    const val STICKY_NOTE = "STICKY_NOTE"

    val all: List<String> = listOf(DREAM_NOTE, POLAROID, LETTER, STICKY_NOTE)

    fun labelOf(type: String): String = when (type) {
        POLAROID -> "Polaroid"
        LETTER -> "Surat Masa Depan"
        STICKY_NOTE -> "Sticky Note"
        else -> "Dream Note"
    }
}

object DreamStatuses {
    const val BELUM_TERWUJUD = "BELUM_TERWUJUD"
    const val SEDANG_DIUSAHAKAN = "SEDANG_DIUSAHAKAN"
    const val TERWUJUD = "TERWUJUD"

    val all: List<String> = listOf(BELUM_TERWUJUD, SEDANG_DIUSAHAKAN, TERWUJUD)

    fun labelOf(status: String): String = when (status) {
        SEDANG_DIUSAHAKAN -> "Sedang Diusahakan"
        TERWUJUD -> "Terwujud"
        else -> "Belum Terwujud"
    }
}

@Entity(
    tableName = "dream_wall_items",
    indices = [
        Index(value = ["ownerId"]),
        Index(value = ["ownerId", "slotIndex"])
    ]
)
data class DreamWallEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String = DEFAULT_OWNER_ID,
    val title: String,
    val description: String = "",
    val reason: String = "",
    val personalNotes: String = "",
    val photoPath: String = "",
    val paperType: String = DreamPaperTypes.DREAM_NOTE,
    val targetTimeLabel: String = "",
    val unlockDateMillis: Long = 0L,
    val status: String = DreamStatuses.BELUM_TERWUJUD,
    val slotIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isAchieved: Boolean
        get() = status == DreamStatuses.TERWUJUD

    val isLockedLetter: Boolean
        get() = paperType == DreamPaperTypes.LETTER && unlockDateMillis > System.currentTimeMillis()

    fun isLockedAt(nowMillis: Long): Boolean =
        paperType == DreamPaperTypes.LETTER && unlockDateMillis > nowMillis

    companion object {
        const val DEFAULT_OWNER_ID = "local_default"
    }
}

@Dao
interface DreamWallDao {
    @Query("SELECT * FROM dream_wall_items WHERE ownerId = :ownerId ORDER BY slotIndex ASC, createdAt ASC")
    fun observeByOwner(ownerId: String): Flow<List<DreamWallEntity>>

    @Query("SELECT * FROM dream_wall_items ORDER BY slotIndex ASC, createdAt ASC")
    fun observeAll(): Flow<List<DreamWallEntity>>

    @Query("SELECT * FROM dream_wall_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): DreamWallEntity?

    @Query("SELECT * FROM dream_wall_items ORDER BY slotIndex ASC, createdAt ASC")
    suspend fun getAllOnce(): List<DreamWallEntity>

    @Query("SELECT COALESCE(MAX(slotIndex), -1) FROM dream_wall_items WHERE ownerId = :ownerId")
    suspend fun getMaxSlotIndex(ownerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: DreamWallEntity): Long

    @Update
    suspend fun update(item: DreamWallEntity)

    @Query("DELETE FROM dream_wall_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}
