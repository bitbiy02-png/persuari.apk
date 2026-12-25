package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object WritingTypes {
    const val NOTE = "NOTE"
    const val ARTICLE = "ARTICLE"
    const val WEB_CLIP = "WEB_CLIP"
}

const val WEB_EXPLORE_FOLDER_ICON = "web_explore"

object MediaTypes {
    const val PHOTO = "PHOTO"
    const val VIDEO = "VIDEO"
    const val AUDIO = "AUDIO"
}

object CuratedKinds {
    const val BOOK = "BOOK"
    const val FILM = "FILM"
    const val MUSIC = "MUSIC"
    const val PLACE = "PLACE"
    const val INTEREST = "INTEREST"
    const val JOURNEY = "JOURNEY"
    const val FUTURE_LETTER = "FUTURE_LETTER"
}

object CollectionItemTypes {
    const val PHOTO = "PHOTO"
    const val VIDEO = "VIDEO"
    const val AUDIO = "AUDIO"
    const val NOTE = "NOTE"
    const val ARTICLE = "ARTICLE"
    const val JOURNAL = "JOURNAL"
}

@Entity(tableName = "note_folders")
data class NoteFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String = "#5B8FA8",
    val iconKey: String = "folder",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "journal_entries")
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val dateMillis: Long,
    val mood: String = "",
    val tags: String = "",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val coverImagePath: String = "",
    val coverConfigJson: String = "",
    val collagesJson: String = "[]",
    val folderId: Long? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val deletedAt: Long = 0L
)

@Entity(tableName = "writing_entries")
data class WritingEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // NOTE or ARTICLE
    val title: String,
    val subtitle: String = "",
    val body: String,
    val category: String = "",
    val coverImagePath: String = "",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastViewedAt: Long = 0L,
    val folderId: Long? = null,
    val tags: String = "",
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val deletedAt: Long = 0L,
    val coverConfigJson: String = "",
    val collagesJson: String = "[]"
)

object PhotoOrientations {
    const val AUTO = ""
    const val PORTRAIT = "PORTRAIT"
    const val LANDSCAPE = "LANDSCAPE"
}

@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // PHOTO or VIDEO
    val filePath: String,
    val thumbnailPath: String = "",
    val title: String,
    val description: String = "",
    val tags: String = "",
    val collectionId: Long? = null,
    val isFavorite: Boolean = false,
    val orientation: String = PhotoOrientations.AUTO,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val coverImagePath: String = "",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "collection_items",
    indices = [Index(value = ["collectionId", "itemType", "itemId"], unique = true)]
)
data class CollectionItemCrossRef(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val collectionId: Long,
    val itemType: String,
    val itemId: Long,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sketches")
data class SketchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    val imagePath: String,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "timeline_events")
data class TimelineEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val eventDateMillis: Long,
    val category: String = "",
    val imagePath: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "curated_items")
data class CuratedItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // BOOK, FILM, MUSIC, PLACE, INTEREST, JOURNEY, FUTURE_LETTER
    val title: String,
    val creatorOrSubtitle: String = "",
    val notes: String = "",
    val externalUrl: String = "",
    val imagePath: String = "",
    val statusOrTag: String = "",
    val unlockDateMillis: Long = 0L,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Penjelajah Sunyi",
    val handle: String = "my.little.universe",
    val bio: String = "aku berpikir bahwa aku ada — ruang arsip sunyi untuk memori, gagasan, dan bintang.",
    val quote: String = "Di dalam semesta kecil ini, setiap ingatan memiliki orbitnya sendiri.",
    val avatarPath: String = "",
    val coverPath: String = "",
    val interests: String = "Astronomi, Sastra, Sinema, Filsafat, Fotografi Malam",
    val intellectualFocus: String = "Memahami waktu, bahasa, dan tempat manusia di antara bintang-bintang.",
    val updatedAt: Long = System.currentTimeMillis()
)

object TodoPriorities {
    const val HIGH = "TINGGI"
    const val MEDIUM = "SEDANG"
    const val LOW = "RENDAH"
}

@Entity(tableName = "todo_tasks")
data class TodoTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val category: String = "Pribadi",
    val priority: String = TodoPriorities.MEDIUM,
    val dueDateMillis: Long = 0L,
    val isCompleted: Boolean = false,
    val completedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "calendar_events")
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val dateMillis: Long,
    val timeLabel: String = "",
    val category: String = "Jadwal",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "web_bookmarks")
data class WebBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val category: String = "Pengetahuan",
    val notes: String = "",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "music_favorite_tracks")
data class FavoriteTrackEntity(
    @PrimaryKey val trackId: String,
    val providerTrackId: String,
    val provider: String,
    val title: String,
    val artistName: String,
    val artistId: String = "",
    val artistHandle: String = "",
    val artistBio: String = "",
    val artistAvatarUrl: String = "",
    val albumTitle: String = "",
    val genre: String = "",
    val mood: String = "",
    val durationSeconds: Int = 0,
    val artworkUrl: String = "",
    val streamUrl: String = "",
    val licenseInfo: String = "",
    val permalink: String = "",
    val isLiveStream: Boolean = false,
    val isPreviewOnly: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "music_playlists")
data class MusicPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val coverUrl: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "music_playlist_tracks",
    indices = [Index(value = ["playlistId", "trackId"], unique = true)]
)
data class PlaylistTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val trackId: String,
    val providerTrackId: String,
    val provider: String,
    val title: String,
    val artistName: String,
    val artistId: String = "",
    val artistHandle: String = "",
    val artistBio: String = "",
    val artistAvatarUrl: String = "",
    val albumTitle: String = "",
    val genre: String = "",
    val mood: String = "",
    val durationSeconds: Int = 0,
    val artworkUrl: String = "",
    val streamUrl: String = "",
    val licenseInfo: String = "",
    val permalink: String = "",
    val isLiveStream: Boolean = false,
    val isPreviewOnly: Boolean = false,
    val sortOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "music_recent_tracks")
data class RecentTrackEntity(
    @PrimaryKey val trackId: String,
    val providerTrackId: String,
    val provider: String,
    val title: String,
    val artistName: String,
    val artistId: String = "",
    val artistHandle: String = "",
    val artistBio: String = "",
    val artistAvatarUrl: String = "",
    val albumTitle: String = "",
    val genre: String = "",
    val mood: String = "",
    val durationSeconds: Int = 0,
    val artworkUrl: String = "",
    val streamUrl: String = "",
    val licenseInfo: String = "",
    val permalink: String = "",
    val isLiveStream: Boolean = false,
    val isPreviewOnly: Boolean = false,
    val playedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_music_tracks")
data class LocalTrackEntity(
    @PrimaryKey val trackId: String,
    val filePath: String,
    val artworkPath: String = "",
    val title: String,
    val artistName: String,
    val albumTitle: String = "",
    val genre: String = "",
    val durationSeconds: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "music_playback_snapshot")
data class PlaybackSnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val currentTrackJson: String = "",
    val queueJson: String = "",
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: String = "OFF",
    val volume: Float = 0.85f,
    val updatedAt: Long = System.currentTimeMillis()
)
