package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        JournalEntryEntity::class,
        WritingEntryEntity::class,
        MediaItemEntity::class,
        CollectionEntity::class,
        CollectionItemCrossRef::class,
        SketchEntity::class,
        TimelineEventEntity::class,
        CuratedItemEntity::class,
        UserProfileEntity::class,
        TodoTaskEntity::class,
        CalendarEventEntity::class,
        WebBookmarkEntity::class,
        FavoriteTrackEntity::class,
        MusicPlaylistEntity::class,
        PlaylistTrackEntity::class,
        RecentTrackEntity::class,
        LocalTrackEntity::class,
        PlaybackSnapshotEntity::class,
        LearningAccountEntity::class,
        SubjectEntity::class,
        TimetableSlotEntity::class,
        AcademicEventEntity::class,
        CornellNoteEntity::class,
        LearningMaterialEntity::class,
        LearningChunkEntity::class,
        LearningAssessmentEntity::class,
        NoteFolderEntity::class,
        PersonalMovieEntity::class,
        MovieDiaryEntryEntity::class,
        CollectionMetaEntity::class,
        CollectionEngineItemEntity::class,
        DreamWallEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class UniverseDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao
    abstract fun writingDao(): WritingDao
    abstract fun mediaDao(): MediaDao
    abstract fun collectionDao(): CollectionDao
    abstract fun sketchDao(): SketchDao
    abstract fun timelineDao(): TimelineDao
    abstract fun curatedItemDao(): CuratedItemDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun todoTaskDao(): TodoTaskDao
    abstract fun calendarEventDao(): CalendarEventDao
    abstract fun webBookmarkDao(): WebBookmarkDao
    abstract fun musicDao(): MusicDao
    abstract fun learningAccountDao(): LearningAccountDao
    abstract fun subjectDao(): SubjectDao
    abstract fun timetableSlotDao(): TimetableSlotDao
    abstract fun academicEventDao(): AcademicEventDao
    abstract fun cornellNoteDao(): CornellNoteDao
    abstract fun learningMaterialDao(): LearningMaterialDao
    abstract fun learningChunkDao(): LearningChunkDao
    abstract fun learningAssessmentDao(): LearningAssessmentDao
    abstract fun noteFolderDao(): NoteFolderDao
    abstract fun personalMovieDao(): PersonalMovieDao
    abstract fun movieDiaryDao(): MovieDiaryDao
    abstract fun collectionEngineDao(): CollectionEngineDao
    abstract fun dreamWallDao(): DreamWallDao

    companion object {
        const val DATABASE_NAME = "my_little_universe.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `todo_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `dueDateMillis` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAt` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `calendar_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `timeLabel` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `web_bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `music_favorite_tracks` (
                        `trackId` TEXT NOT NULL PRIMARY KEY,
                        `providerTrackId` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artistName` TEXT NOT NULL,
                        `artistId` TEXT NOT NULL,
                        `artistHandle` TEXT NOT NULL,
                        `artistBio` TEXT NOT NULL,
                        `artistAvatarUrl` TEXT NOT NULL,
                        `albumTitle` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `mood` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `artworkUrl` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `licenseInfo` TEXT NOT NULL,
                        `permalink` TEXT NOT NULL,
                        `isLiveStream` INTEGER NOT NULL,
                        `savedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `music_playlists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `coverUrl` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `music_playlist_tracks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `playlistId` INTEGER NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `providerTrackId` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artistName` TEXT NOT NULL,
                        `artistId` TEXT NOT NULL,
                        `artistHandle` TEXT NOT NULL,
                        `artistBio` TEXT NOT NULL,
                        `artistAvatarUrl` TEXT NOT NULL,
                        `albumTitle` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `mood` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `artworkUrl` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `licenseInfo` TEXT NOT NULL,
                        `permalink` TEXT NOT NULL,
                        `isLiveStream` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_music_playlist_tracks_playlistId_trackId` ON `music_playlist_tracks` (`playlistId`, `trackId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `music_recent_tracks` (
                        `trackId` TEXT NOT NULL PRIMARY KEY,
                        `providerTrackId` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artistName` TEXT NOT NULL,
                        `artistId` TEXT NOT NULL,
                        `artistHandle` TEXT NOT NULL,
                        `artistBio` TEXT NOT NULL,
                        `artistAvatarUrl` TEXT NOT NULL,
                        `albumTitle` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `mood` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `artworkUrl` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `licenseInfo` TEXT NOT NULL,
                        `permalink` TEXT NOT NULL,
                        `isLiveStream` INTEGER NOT NULL,
                        `playedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `music_favorite_tracks` ADD COLUMN `isPreviewOnly` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `music_playlist_tracks` ADD COLUMN `isPreviewOnly` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `music_playlist_tracks` ADD COLUMN `sortOrder` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `music_recent_tracks` ADD COLUMN `isPreviewOnly` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_music_tracks` (
                        `trackId` TEXT NOT NULL PRIMARY KEY,
                        `filePath` TEXT NOT NULL,
                        `artworkPath` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `artistName` TEXT NOT NULL,
                        `albumTitle` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `music_playback_snapshot` (
                        `id` INTEGER NOT NULL PRIMARY KEY,
                        `currentTrackJson` TEXT NOT NULL,
                        `queueJson` TEXT NOT NULL,
                        `currentIndex` INTEGER NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `shuffleEnabled` INTEGER NOT NULL,
                        `repeatMode` TEXT NOT NULL,
                        `volume` REAL NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `learning_accounts` (
                        `accountId` TEXT NOT NULL PRIMARY KEY,
                        `displayName` TEXT NOT NULL,
                        `handle` TEXT NOT NULL,
                        `academicYear` TEXT NOT NULL,
                        `gradeOrMajor` TEXT NOT NULL,
                        `pinCode` TEXT NOT NULL,
                        `avatarColorHex` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subjects` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `teacherName` TEXT NOT NULL,
                        `defaultRoom` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `academicYear` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_subjects_ownerId` ON `subjects` (`ownerId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `timetable_slots` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `subjectId` INTEGER NOT NULL,
                        `dayOfWeek` INTEGER NOT NULL,
                        `periodLabel` TEXT NOT NULL,
                        `startMinutes` INTEGER NOT NULL,
                        `endMinutes` INTEGER NOT NULL,
                        `roomOverride` TEXT NOT NULL,
                        `teacherOverride` TEXT NOT NULL,
                        `reminderMinutesBefore` INTEGER NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_timetable_slots_ownerId` ON `timetable_slots` (`ownerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_timetable_slots_ownerId_dayOfWeek` ON `timetable_slots` (`ownerId`, `dayOfWeek`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `academic_events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `subjectId` INTEGER,
                        `eventType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `startMillis` INTEGER NOT NULL,
                        `endMillis` INTEGER NOT NULL,
                        `reminderMinutesBefore` INTEGER NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_events_ownerId` ON `academic_events` (`ownerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_events_ownerId_startMillis` ON `academic_events` (`ownerId`, `startMillis`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cornell_notes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `subjectId` INTEGER,
                        `academicYear` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `topic` TEXT NOT NULL,
                        `cueText` TEXT NOT NULL,
                        `notesText` TEXT NOT NULL,
                        `manualSummary` TEXT NOT NULL,
                        `aiSummary` TEXT NOT NULL,
                        `attachmentPathsJson` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cornell_notes_ownerId` ON `cornell_notes` (`ownerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cornell_notes_ownerId_subjectId` ON `cornell_notes` (`ownerId`, `subjectId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `learning_materials` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `subjectId` INTEGER,
                        `folderName` TEXT NOT NULL,
                        `academicYear` TEXT NOT NULL,
                        `materialType` TEXT NOT NULL,
                        `originalFilePath` TEXT NOT NULL,
                        `thumbnailPath` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `topic` TEXT NOT NULL,
                        `extractedText` TEXT NOT NULL,
                        `aiSummary` TEXT NOT NULL,
                        `keywordsJson` TEXT NOT NULL,
                        `ocrStatus` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_materials_ownerId` ON `learning_materials` (`ownerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_materials_ownerId_subjectId` ON `learning_materials` (`ownerId`, `subjectId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `learning_chunks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `sourceType` TEXT NOT NULL,
                        `sourceId` INTEGER NOT NULL,
                        `subjectId` INTEGER,
                        `title` TEXT NOT NULL,
                        `chunkText` TEXT NOT NULL,
                        `keywords` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_chunks_ownerId` ON `learning_chunks` (`ownerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_chunks_ownerId_sourceType_sourceId` ON `learning_chunks` (`ownerId`, `sourceType`, `sourceId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `learning_assessments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `subjectId` INTEGER,
                        `title` TEXT NOT NULL,
                        `cognitiveLevel` TEXT NOT NULL,
                        `questionsJson` TEXT NOT NULL,
                        `lastScore` INTEGER NOT NULL,
                        `totalQuestions` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_assessments_ownerId` ON `learning_assessments` (`ownerId`)")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `note_folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `iconKey` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `coverImagePath` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `coverConfigJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `collagesJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `folderId` INTEGER")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `journal_entries` ADD COLUMN `deletedAt` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `writing_entries` ADD COLUMN `folderId` INTEGER")
                db.execSQL("ALTER TABLE `writing_entries` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `writing_entries` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `writing_entries` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `writing_entries` ADD COLUMN `deletedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `writing_entries` ADD COLUMN `coverConfigJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `writing_entries` ADD COLUMN `collagesJson` TEXT NOT NULL DEFAULT '[]'")

                db.execSQL("ALTER TABLE `cornell_notes` ADD COLUMN `coverImagePath` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `cornell_notes` ADD COLUMN `coverConfigJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `cornell_notes` ADD COLUMN `collagesJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `cornell_notes` ADD COLUMN `cueHighlightsJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `cornell_notes` ADD COLUMN `folderName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `cornell_notes` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `media_items` ADD COLUMN `orientation` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `personal_movies` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `tmdbId` INTEGER,
                        `title` TEXT NOT NULL,
                        `originalTitle` TEXT NOT NULL,
                        `releaseYear` INTEGER NOT NULL,
                        `releaseDate` TEXT NOT NULL,
                        `runtimeMinutes` INTEGER NOT NULL,
                        `genresCsv` TEXT NOT NULL,
                        `overview` TEXT NOT NULL,
                        `directorOrCreator` TEXT NOT NULL,
                        `posterPath` TEXT NOT NULL,
                        `backdropPath` TEXT NOT NULL,
                        `posterUrlCache` TEXT NOT NULL,
                        `backdropUrlCache` TEXT NOT NULL,
                        `localPosterPath` TEXT NOT NULL,
                        `tmdbVoteAverage` REAL NOT NULL,
                        `isWatched` INTEGER NOT NULL,
                        `isWatchlist` INTEGER NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `personalRating` REAL NOT NULL,
                        `personalReview` TEXT NOT NULL,
                        `shortQuote` TEXT NOT NULL,
                        `watchedDateMillis` INTEGER NOT NULL,
                        `rewatchCount` INTEGER NOT NULL,
                        `tagsCsv` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_personal_movies_tmdbId` ON `personal_movies` (`tmdbId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_personal_movies_isWatched` ON `personal_movies` (`isWatched`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_personal_movies_isWatchlist` ON `personal_movies` (`isWatchlist`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_personal_movies_isFavorite` ON `personal_movies` (`isFavorite`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `movie_diary_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `movieId` INTEGER NOT NULL,
                        `watchedDateMillis` INTEGER NOT NULL,
                        `rating` REAL NOT NULL,
                        `note` TEXT NOT NULL,
                        `isRewatch` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_movie_diary_entries_movieId` ON `movie_diary_entries` (`movieId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_movie_diary_entries_watchedDateMillis` ON `movie_diary_entries` (`watchedDateMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `collection_metadata` (
                        `collectionId` INTEGER NOT NULL PRIMARY KEY,
                        `categoryKey` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `accentHex` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `collection_engine_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `collectionId` INTEGER NOT NULL,
                        `categoryKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subtitle` TEXT NOT NULL,
                        `artworkUrl` TEXT NOT NULL,
                        `localImagePath` TEXT NOT NULL,
                        `externalProvider` TEXT NOT NULL,
                        `externalId` TEXT NOT NULL,
                        `refEntityId` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_collection_engine_items_collectionId` ON `collection_engine_items` (`collectionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_collection_engine_items_categoryKey` ON `collection_engine_items` (`categoryKey`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_collection_engine_items_collectionId_categoryKey_externalProvider_externalId` ON `collection_engine_items` (`collectionId`, `categoryKey`, `externalProvider`, `externalId`)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `personal_movies` ADD COLUMN `originalLanguage` TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `dream_wall_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `reason` TEXT NOT NULL,
                        `personalNotes` TEXT NOT NULL,
                        `photoPath` TEXT NOT NULL,
                        `paperType` TEXT NOT NULL,
                        `targetTimeLabel` TEXT NOT NULL,
                        `unlockDateMillis` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `slotIndex` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_dream_wall_items_ownerId` ON `dream_wall_items` (`ownerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_dream_wall_items_ownerId_slotIndex` ON `dream_wall_items` (`ownerId`, `slotIndex`)")
            }
        }

        val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10
        )

        @Volatile
        private var INSTANCE: UniverseDatabase? = null

        fun getInstance(context: Context): UniverseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UniverseDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
