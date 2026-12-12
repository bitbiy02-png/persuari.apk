package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteFolderDao {
    @Query("SELECT * FROM note_folders ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<NoteFolderEntity>>

    @Query("SELECT * FROM note_folders ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<NoteFolderEntity>

    @Query("SELECT * FROM note_folders WHERE id = :id")
    suspend fun getById(id: Long): NoteFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: NoteFolderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(folders: List<NoteFolderEntity>)

    @Update
    suspend fun update(folder: NoteFolderEntity)

    @Query("DELETE FROM note_folders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM note_folders")
    suspend fun deleteAll()
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal_entries WHERE deletedAt = 0 AND isArchived = 0 ORDER BY isPinned DESC, dateMillis DESC, updatedAt DESC")
    fun observeAll(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE deletedAt = 0 AND isArchived = 1 ORDER BY updatedAt DESC")
    fun observeArchived(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE deletedAt > 0 ORDER BY deletedAt DESC")
    fun observeTrashed(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE deletedAt = 0 AND isFavorite = 1 ORDER BY dateMillis DESC")
    fun observeFavorites(): Flow<List<JournalEntryEntity>>

    @Query("SELECT * FROM journal_entries WHERE id = :id")
    fun observeById(id: Long): Flow<JournalEntryEntity?>

    @Query("SELECT * FROM journal_entries WHERE id = :id")
    suspend fun getById(id: Long): JournalEntryEntity?

    @Query("SELECT * FROM journal_entries ORDER BY dateMillis DESC")
    suspend fun getAllOnce(): List<JournalEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: JournalEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<JournalEntryEntity>)

    @Update
    suspend fun update(entry: JournalEntryEntity)

    @Query("DELETE FROM journal_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM journal_entries")
    suspend fun deleteAll()
}

@Dao
interface WritingDao {
    @Query("SELECT * FROM writing_entries WHERE type = :type AND deletedAt = 0 AND isArchived = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeByType(type: String): Flow<List<WritingEntryEntity>>

    @Query("SELECT * FROM writing_entries WHERE deletedAt = 0 AND isArchived = 0 ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<WritingEntryEntity>>

    @Query("SELECT * FROM writing_entries WHERE deletedAt = 0 AND isArchived = 1 ORDER BY updatedAt DESC")
    fun observeArchived(): Flow<List<WritingEntryEntity>>

    @Query("SELECT * FROM writing_entries WHERE deletedAt > 0 ORDER BY deletedAt DESC")
    fun observeTrashed(): Flow<List<WritingEntryEntity>>

    @Query("SELECT * FROM writing_entries WHERE type = 'ARTICLE' AND deletedAt = 0 AND lastViewedAt > 0 ORDER BY lastViewedAt DESC LIMIT 5")
    fun observeRecentlyViewedArticles(): Flow<List<WritingEntryEntity>>

    @Query("SELECT * FROM writing_entries WHERE id = :id")
    fun observeById(id: Long): Flow<WritingEntryEntity?>

    @Query("SELECT * FROM writing_entries WHERE id = :id")
    suspend fun getById(id: Long): WritingEntryEntity?

    @Query("SELECT * FROM writing_entries ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<WritingEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WritingEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<WritingEntryEntity>)

    @Update
    suspend fun update(entry: WritingEntryEntity)

    @Query("UPDATE writing_entries SET lastViewedAt = :timestamp WHERE id = :id")
    suspend fun markViewed(id: Long, timestamp: Long)

    @Query("UPDATE writing_entries SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderId(folderId: Long)

    @Query("DELETE FROM writing_entries WHERE deletedAt > 0 AND deletedAt < :olderThanMillis")
    suspend fun purgeTrashedOlderThan(olderThanMillis: Long)

    @Query("DELETE FROM writing_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM writing_entries")
    suspend fun deleteAll()
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items WHERE type = :type ORDER BY createdAt DESC")
    fun observeByType(type: String): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun observeFavorites(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id")
    fun observeById(id: Long): Flow<MediaItemEntity?>

    @Query("SELECT * FROM media_items WHERE id = :id")
    suspend fun getById(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<MediaItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: MediaItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MediaItemEntity>)

    @Update
    suspend fun update(item: MediaItemEntity)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM media_items")
    suspend fun deleteAll()
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections WHERE isFavorite = 1 ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections WHERE id = :id")
    fun observeById(id: Long): Flow<CollectionEntity?>

    @Query("SELECT * FROM collections WHERE id = :id")
    suspend fun getById(id: Long): CollectionEntity?

    @Query("SELECT * FROM collections ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<CollectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(collection: CollectionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(collections: List<CollectionEntity>)

    @Update
    suspend fun update(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM collections")
    suspend fun deleteAll()

    @Query("SELECT * FROM collection_items WHERE collectionId = :collectionId ORDER BY addedAt DESC")
    fun observeItemsForCollection(collectionId: Long): Flow<List<CollectionItemCrossRef>>

    @Query("SELECT * FROM collection_items")
    fun observeAllCrossRefs(): Flow<List<CollectionItemCrossRef>>

    @Query("SELECT * FROM collection_items")
    suspend fun getAllCrossRefsOnce(): List<CollectionItemCrossRef>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(ref: CollectionItemCrossRef): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCrossRefs(refs: List<CollectionItemCrossRef>)

    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId AND itemType = :itemType AND itemId = :itemId")
    suspend fun removeCrossRef(collectionId: Long, itemType: String, itemId: Long)

    @Query("DELETE FROM collection_items WHERE itemType = :itemType AND itemId = :itemId")
    suspend fun removeAllCrossRefsForItem(itemType: String, itemId: Long)

    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId")
    suspend fun removeAllCrossRefsForCollection(collectionId: Long)

    @Query("DELETE FROM collection_items")
    suspend fun deleteAllCrossRefs()
}

@Dao
interface SketchDao {
    @Query("SELECT * FROM sketches ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SketchEntity>>

    @Query("SELECT * FROM sketches WHERE id = :id")
    suspend fun getById(id: Long): SketchEntity?

    @Query("SELECT * FROM sketches ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<SketchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sketch: SketchEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sketches: List<SketchEntity>)

    @Update
    suspend fun update(sketch: SketchEntity)

    @Query("DELETE FROM sketches WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sketches")
    suspend fun deleteAll()
}

@Dao
interface TimelineDao {
    @Query("SELECT * FROM timeline_events ORDER BY eventDateMillis DESC")
    fun observeAll(): Flow<List<TimelineEventEntity>>

    @Query("SELECT * FROM timeline_events WHERE id = :id")
    suspend fun getById(id: Long): TimelineEventEntity?

    @Query("SELECT * FROM timeline_events ORDER BY eventDateMillis DESC")
    suspend fun getAllOnce(): List<TimelineEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: TimelineEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<TimelineEventEntity>)

    @Update
    suspend fun update(event: TimelineEventEntity)

    @Query("DELETE FROM timeline_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM timeline_events")
    suspend fun deleteAll()
}

@Dao
interface CuratedItemDao {
    @Query("SELECT * FROM curated_items WHERE kind = :kind ORDER BY createdAt DESC")
    fun observeByKind(kind: String): Flow<List<CuratedItemEntity>>

    @Query("SELECT * FROM curated_items ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CuratedItemEntity>>

    @Query("SELECT * FROM curated_items WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun observeFavorites(): Flow<List<CuratedItemEntity>>

    @Query("SELECT * FROM curated_items WHERE id = :id")
    suspend fun getById(id: Long): CuratedItemEntity?

    @Query("SELECT * FROM curated_items ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<CuratedItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: CuratedItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CuratedItemEntity>)

    @Update
    suspend fun update(item: CuratedItemEntity)

    @Query("DELETE FROM curated_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM curated_items")
    suspend fun deleteAll()
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("DELETE FROM user_profile")
    suspend fun deleteAll()
}

@Dao
interface TodoTaskDao {
    @Query("SELECT * FROM todo_tasks ORDER BY isCompleted ASC, CASE WHEN dueDateMillis = 0 THEN 9999999999999 ELSE dueDateMillis END ASC, createdAt DESC")
    fun observeAll(): Flow<List<TodoTaskEntity>>

    @Query("SELECT * FROM todo_tasks WHERE id = :id")
    suspend fun getById(id: Long): TodoTaskEntity?

    @Query("SELECT * FROM todo_tasks ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<TodoTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TodoTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<TodoTaskEntity>)

    @Update
    suspend fun update(task: TodoTaskEntity)

    @Query("DELETE FROM todo_tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM todo_tasks")
    suspend fun deleteAll()
}

@Dao
interface CalendarEventDao {
    @Query("SELECT * FROM calendar_events ORDER BY dateMillis ASC, timeLabel ASC")
    fun observeAll(): Flow<List<CalendarEventEntity>>

    @Query("SELECT * FROM calendar_events WHERE id = :id")
    suspend fun getById(id: Long): CalendarEventEntity?

    @Query("SELECT * FROM calendar_events ORDER BY dateMillis ASC")
    suspend fun getAllOnce(): List<CalendarEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: CalendarEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<CalendarEventEntity>)

    @Update
    suspend fun update(event: CalendarEventEntity)

    @Query("DELETE FROM calendar_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM calendar_events")
    suspend fun deleteAll()
}

@Dao
interface WebBookmarkDao {
    @Query("SELECT * FROM web_bookmarks ORDER BY isFavorite DESC, createdAt DESC")
    fun observeAll(): Flow<List<WebBookmarkEntity>>

    @Query("SELECT * FROM web_bookmarks WHERE id = :id")
    suspend fun getById(id: Long): WebBookmarkEntity?

    @Query("SELECT * FROM web_bookmarks ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<WebBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: WebBookmarkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bookmarks: List<WebBookmarkEntity>)

    @Update
    suspend fun update(bookmark: WebBookmarkEntity)

    @Query("DELETE FROM web_bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM web_bookmarks")
    suspend fun deleteAll()
}

@Dao
interface MusicDao {
    @Query("SELECT * FROM music_favorite_tracks ORDER BY savedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteTrackEntity>>

    @Query("SELECT * FROM music_favorite_tracks WHERE trackId = :trackId")
    suspend fun getFavoriteById(trackId: String): FavoriteTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(track: FavoriteTrackEntity)

    @Query("DELETE FROM music_favorite_tracks WHERE trackId = :trackId")
    suspend fun deleteFavorite(trackId: String)

    @Query("SELECT * FROM music_playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<MusicPlaylistEntity>>

    @Query("SELECT * FROM music_playlists WHERE id = :id")
    suspend fun getPlaylistById(id: Long): MusicPlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: MusicPlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: MusicPlaylistEntity)

    @Query("DELETE FROM music_playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT * FROM music_playlist_tracks ORDER BY sortOrder ASC, addedAt ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM music_playlist_tracks WHERE playlistId = :playlistId ORDER BY sortOrder ASC, addedAt ASC")
    fun observeTracksForPlaylist(playlistId: Long): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM music_playlist_tracks WHERE playlistId = :playlistId ORDER BY sortOrder ASC, addedAt ASC")
    suspend fun getTracksForPlaylistOnce(playlistId: Long): List<PlaylistTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(track: PlaylistTrackEntity): Long

    @Query("UPDATE music_playlist_tracks SET sortOrder = :sortOrder WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun updatePlaylistTrackOrder(playlistId: Long, trackId: String, sortOrder: Int)

    @Query("DELETE FROM music_playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    @Query("DELETE FROM music_playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deleteAllTracksForPlaylist(playlistId: Long)

    @Query("SELECT * FROM music_recent_tracks ORDER BY playedAt DESC LIMIT 30")
    fun observeRecentTracks(): Flow<List<RecentTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentTrack(track: RecentTrackEntity)

    @Query("DELETE FROM music_recent_tracks WHERE trackId = :trackId")
    suspend fun deleteRecentTrack(trackId: String)

    @Query("DELETE FROM music_recent_tracks")
    suspend fun clearRecentTracks()

    @Query("SELECT * FROM local_music_tracks ORDER BY addedAt DESC")
    fun observeLocalTracks(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_music_tracks WHERE trackId = :trackId")
    suspend fun getLocalTrackById(trackId: String): LocalTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLocalTracks(tracks: List<LocalTrackEntity>)

    @Query("DELETE FROM local_music_tracks WHERE trackId = :trackId")
    suspend fun deleteLocalTrack(trackId: String)

    @Query("SELECT * FROM music_playback_snapshot WHERE id = 1")
    fun observePlaybackSnapshot(): Flow<PlaybackSnapshotEntity?>

    @Query("SELECT * FROM music_playback_snapshot WHERE id = 1")
    suspend fun getPlaybackSnapshotOnce(): PlaybackSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaybackSnapshot(snapshot: PlaybackSnapshotEntity)

    @Query("DELETE FROM music_playback_snapshot")
    suspend fun clearPlaybackSnapshot()
}
