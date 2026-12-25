package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonalMovieDao {
    @Query("SELECT * FROM personal_movies ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<PersonalMovieEntity>>

    @Query("SELECT * FROM personal_movies ORDER BY addedAt DESC")
    suspend fun getAllOnce(): List<PersonalMovieEntity>

    @Query("SELECT * FROM personal_movies WHERE id = :id")
    fun observeById(id: Long): Flow<PersonalMovieEntity?>

    @Query("SELECT * FROM personal_movies WHERE id = :id")
    suspend fun getById(id: Long): PersonalMovieEntity?

    @Query("SELECT * FROM personal_movies WHERE tmdbId = :tmdbId LIMIT 1")
    suspend fun getByTmdbId(tmdbId: Int): PersonalMovieEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(movie: PersonalMovieEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(movie: PersonalMovieEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(movies: List<PersonalMovieEntity>)

    @Update
    suspend fun update(movie: PersonalMovieEntity)

    @Query("DELETE FROM personal_movies WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM personal_movies")
    suspend fun deleteAll()
}

@Dao
interface MovieDiaryDao {
    @Query("SELECT * FROM movie_diary_entries ORDER BY watchedDateMillis DESC, createdAt DESC")
    fun observeAll(): Flow<List<MovieDiaryEntryEntity>>

    @Query("SELECT * FROM movie_diary_entries WHERE movieId = :movieId ORDER BY watchedDateMillis DESC, createdAt DESC")
    fun observeForMovie(movieId: Long): Flow<List<MovieDiaryEntryEntity>>

    @Query("SELECT * FROM movie_diary_entries ORDER BY watchedDateMillis DESC")
    suspend fun getAllOnce(): List<MovieDiaryEntryEntity>

    @Query("SELECT * FROM movie_diary_entries WHERE id = :id")
    suspend fun getById(id: Long): MovieDiaryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MovieDiaryEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<MovieDiaryEntryEntity>)

    @Update
    suspend fun update(entry: MovieDiaryEntryEntity)

    @Query("DELETE FROM movie_diary_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM movie_diary_entries WHERE movieId = :movieId")
    suspend fun deleteByMovieId(movieId: Long)

    @Query("DELETE FROM movie_diary_entries")
    suspend fun deleteAll()
}

@Dao
interface CollectionEngineDao {
    @Query("SELECT * FROM collection_metadata ORDER BY sortOrder ASC, updatedAt DESC")
    fun observeAllMeta(): Flow<List<CollectionMetaEntity>>

    @Query("SELECT * FROM collection_metadata")
    suspend fun getAllMetaOnce(): List<CollectionMetaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: CollectionMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMeta(metas: List<CollectionMetaEntity>)

    @Query("DELETE FROM collection_metadata WHERE collectionId = :collectionId")
    suspend fun deleteMeta(collectionId: Long)

    @Query("DELETE FROM collection_metadata")
    suspend fun deleteAllMeta()

    @Query("SELECT * FROM collection_engine_items ORDER BY sortOrder ASC, addedAt DESC")
    fun observeAllEngineItems(): Flow<List<CollectionEngineItemEntity>>

    @Query("SELECT * FROM collection_engine_items WHERE collectionId = :collectionId ORDER BY sortOrder ASC, addedAt DESC")
    fun observeItemsForCollection(collectionId: Long): Flow<List<CollectionEngineItemEntity>>

    @Query("SELECT * FROM collection_engine_items")
    suspend fun getAllEngineItemsOnce(): List<CollectionEngineItemEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertItemIgnore(item: CollectionEngineItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllItems(items: List<CollectionEngineItemEntity>)

    @Update
    suspend fun updateItem(item: CollectionEngineItemEntity)

    @Query("DELETE FROM collection_engine_items WHERE id = :id")
    suspend fun deleteItemById(id: Long)

    @Query("DELETE FROM collection_engine_items WHERE collectionId = :collectionId")
    suspend fun deleteItemsForCollection(collectionId: Long)

    @Query("DELETE FROM collection_engine_items WHERE categoryKey = :categoryKey AND refEntityId = :refEntityId")
    suspend fun deleteItemsByRef(categoryKey: String, refEntityId: Long)

    @Query("DELETE FROM collection_engine_items")
    suspend fun deleteAllItems()
}
