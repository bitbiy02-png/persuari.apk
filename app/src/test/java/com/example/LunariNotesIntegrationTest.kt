package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.repository.LearningRepository
import com.example.data.repository.UniverseRepository
import com.example.data.storage.BackupManager
import com.example.data.storage.InternalMediaStorage
import com.example.ui.components.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LunariNotesIntegrationTest {

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var mediaStorage: InternalMediaStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.filesDir, "test_lunari_notes_${System.nanoTime()}.db")
        mediaStorage = InternalMediaStorage(context)
    }

    @After
    fun tearDown() {
        dbFile.delete()
        File(context.filesDir, InternalMediaStorage.MEDIA_ROOT_FOLDER).deleteRecursively()
    }

    private fun openDb(): UniverseDatabase {
        return Room.databaseBuilder(context, UniverseDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
    }

    private fun createRepo(db: UniverseDatabase): UniverseRepository {
        val backup = BackupManager(context, db, mediaStorage)
        return UniverseRepository(db, mediaStorage, backup)
    }

    @Test
    fun `rich text codec extended spans highlight underline strike size and link round trip cleanly`() {
        // Legacy plain-text compatibility must stay untouched
        assertEquals("Teks biasa.", RichTextCodec.encode("lora", "Teks biasa.", emptyList()))

        val legacyRaw = RichTextCodec.encode(
            fontId = "playfair",
            plainText = "Catatan klasik",
            spans = listOf(RichSpan(start = 0, end = 7, bold = true, italic = false, colorHex = "#B84A39"))
        )
        assertTrue(legacyRaw.contains("[[s:"))
        assertFalse(legacyRaw.contains("[[sx:"))

        val extendedSpans = listOf(
            RichSpan(
                start = 0,
                end = 7,
                bold = true,
                underline = true,
                highlightHex = "#FFF176",
                fontSizeStep = 2
            ),
            RichSpan(
                start = 8,
                end = 15,
                strikethrough = true,
                colorHex = "#2E6CA4",
                linkUrl = "https://persuari.app/notes?q=a,b"
            )
        )
        val encoded = RichTextCodec.encode("jakarta", "Penting tautan.", extendedSpans)
        assertTrue(encoded.contains("[[sx:"))

        val decoded = RichTextCodec.decode(encoded)
        assertEquals("jakarta", decoded.fontId)
        assertEquals("Penting tautan.", decoded.plainText)
        assertEquals(2, decoded.spans.size)

        val first = decoded.spans[0]
        assertTrue(first.bold)
        assertTrue(first.underline)
        assertEquals("#FFF176", first.highlightHex)
        assertEquals(2, first.fontSizeStep)

        val second = decoded.spans[1]
        assertTrue(second.strikethrough)
        assertEquals("#2E6CA4", second.colorHex)
        assertEquals("https://persuari.app/notes?q=a,b", second.linkUrl)

        val annotated = RichTextCodec.buildAnnotatedFromParsed(
            plainText = decoded.plainText,
            spans = decoded.spans,
            defaultColor = androidx.compose.ui.graphics.Color.Black
        )
        val urlAnnotations = annotated.getStringAnnotations(tag = "URL", start = 0, end = annotated.length)
        assertEquals(1, urlAnnotations.size)
        assertEquals("https://persuari.app/notes?q=a,b", urlAnnotations.first().item)
    }

    @Test
    fun `lunari document codec preserves structured blocks cover config and all five collage layouts`() {
        val coverConfig = CoverStyleConfig(
            mode = "NOTE",
            templateId = "plaid_linen",
            backgroundHex = "#B8CEE2",
            gradientEndHex = "#EFECE4",
            imagePath = "/data/user/0/com.example/files/cover.jpg",
            scale = 1.65f,
            offsetX = -0.35f,
            offsetY = 0.42f,
            showTitleOnCover = false
        )
        val coverJson = LunariDocumentCodec.serializeCoverConfig(coverConfig)
        val parsedCover = LunariDocumentCodec.parseCoverConfig(coverJson)
        assertEquals("NOTE", parsedCover.mode)
        assertEquals("plaid_linen", parsedCover.templateId)
        assertEquals(1.65f, parsedCover.scale, 0.01f)
        assertEquals(-0.35f, parsedCover.offsetX, 0.01f)
        assertEquals(0.42f, parsedCover.offsetY, 0.01f)
        assertFalse(parsedCover.showTitleOnCover)

        val collages = CollageLayoutType.entries.mapIndexed { idx, layoutType ->
            CollageBlockData(
                id = "col_$idx",
                layout = layoutType,
                sizePreset = if (idx % 2 == 0) CollageSizePreset.WIDE else CollageSizePreset.MEDIUM,
                alignment = CollageAlignment.entries[idx % CollageAlignment.entries.size],
                title = "Kolase ${layoutType.label}",
                photos = listOf(
                    CollagePhotoItem(id = "p_${idx}_1", path = "/tmp/photo_${idx}_1.jpg", caption = "Momen 1", rotationDeg = -2.5f),
                    CollagePhotoItem(id = "p_${idx}_2", path = "/tmp/photo_${idx}_2.jpg", caption = "Momen 2", rotationDeg = 3.0f)
                )
            )
        }
        val collagesJson = LunariDocumentCodec.serializeCollages(collages)
        val decodedCollages = LunariDocumentCodec.parseCollages(collagesJson)
        assertEquals(5, decodedCollages.size)
        assertEquals(CollageLayoutType.entries.toSet(), decodedCollages.map { it.layout }.toSet())
        assertEquals("Kolase Polaroid", decodedCollages.first { it.layout == CollageLayoutType.POLAROID }.title)
        assertEquals("Momen 2", decodedCollages.first().photos[1].caption)

        val doc = LunariNoteDocument(
            fontId = "caveat",
            blocks = listOf(
                LunariBlock(id = "b1", type = LunariBlockType.H1, text = "Jurnal Kosmik"),
                LunariBlock(id = "b2", type = LunariBlockType.CHECKLIST, text = "Amati Orion", checked = true),
                LunariBlock(id = "b3", type = LunariBlockType.CALLOUT_NOTE, text = "Langit sangat cerah", calloutLabel = "NOTE"),
                LunariBlock(
                    id = "b4",
                    type = LunariBlockType.TABLE,
                    tableRows = listOf(listOf("Objek", "Magnitudo"), listOf("Sirius", "-1.46"))
                ),
                LunariBlock(id = "b5", type = LunariBlockType.CODE_BLOCK, text = "val stars = 42", codeLanguage = "kotlin"),
                LunariBlock(id = "b6", type = LunariBlockType.DIVIDER),
                LunariBlock(id = "b7", type = LunariBlockType.COLLAGE, collageId = "col_0")
            )
        )
        val rawDoc = LunariDocumentCodec.encodeDocument(doc)
        assertTrue(rawDoc.startsWith(LunariDocumentCodec.DOC_PREFIX))

        val decodedDoc = LunariDocumentCodec.decodeDocument(rawDoc)
        assertEquals("caveat", decodedDoc.fontId)
        assertEquals(7, decodedDoc.blocks.size)
        assertTrue(decodedDoc.blocks[1].checked)
        assertEquals("NOTE", decodedDoc.blocks[2].calloutLabel)
        assertEquals("Sirius", decodedDoc.blocks[3].tableRows[1][0])
        assertEquals("kotlin", decodedDoc.blocks[4].codeLanguage)
        assertEquals("col_0", decodedDoc.blocks[6].collageId)

        val plain = LunariDocumentCodec.extractPlainText(rawDoc)
        assertTrue(plain.contains("Jurnal Kosmik"))
        assertTrue(plain.contains("[x] Amati Orion"))
        assertTrue(plain.contains("NOTE: Langit sangat cerah"))
        assertTrue(plain.contains("Sirius | -1.46"))
        assertTrue(LunariDocumentCodec.wordCount(plain) >= 8)
    }

    @Test
    fun `migration 5 to 6 preserves existing records and adds folders covers collages and pins`() = runBlocking {
        val migDbFile = File(context.filesDir, "test_v5_to_v6_${System.nanoTime()}.db")
        try {
            val v5Db = SQLiteDatabase.openOrCreateDatabase(migDbFile, null)
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `journal_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `dateMillis` INTEGER NOT NULL, `mood` TEXT NOT NULL, `tags` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `writing_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `body` TEXT NOT NULL, `category` TEXT NOT NULL, `coverImagePath` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `lastViewedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `media_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `filePath` TEXT NOT NULL, `thumbnailPath` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `tags` TEXT NOT NULL, `collectionId` INTEGER, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `collections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `coverImagePath` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `collection_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `collectionId` INTEGER NOT NULL, `itemType` TEXT NOT NULL, `itemId` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_collection_items_collectionId_itemType_itemId` ON `collection_items` (`collectionId`, `itemType`, `itemId`)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `sketches` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `note` TEXT NOT NULL, `imagePath` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `timeline_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `eventDateMillis` INTEGER NOT NULL, `category` TEXT NOT NULL, `imagePath` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `curated_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, `creatorOrSubtitle` TEXT NOT NULL, `notes` TEXT NOT NULL, `externalUrl` TEXT NOT NULL, `imagePath` TEXT NOT NULL, `statusOrTag` TEXT NOT NULL, `unlockDateMillis` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `user_profile` (`id` INTEGER NOT NULL PRIMARY KEY, `displayName` TEXT NOT NULL, `handle` TEXT NOT NULL, `bio` TEXT NOT NULL, `quote` TEXT NOT NULL, `avatarPath` TEXT NOT NULL, `coverPath` TEXT NOT NULL, `interests` TEXT NOT NULL, `intellectualFocus` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `todo_tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `notes` TEXT NOT NULL, `category` TEXT NOT NULL, `priority` TEXT NOT NULL, `dueDateMillis` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `calendar_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `dateMillis` INTEGER NOT NULL, `timeLabel` TEXT NOT NULL, `category` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `web_bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `url` TEXT NOT NULL, `category` TEXT NOT NULL, `notes` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `music_favorite_tracks` (`trackId` TEXT NOT NULL PRIMARY KEY, `providerTrackId` TEXT NOT NULL, `provider` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `artistId` TEXT NOT NULL, `artistHandle` TEXT NOT NULL, `artistBio` TEXT NOT NULL, `artistAvatarUrl` TEXT NOT NULL, `albumTitle` TEXT NOT NULL, `genre` TEXT NOT NULL, `mood` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `artworkUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `licenseInfo` TEXT NOT NULL, `permalink` TEXT NOT NULL, `isLiveStream` INTEGER NOT NULL, `savedAt` INTEGER NOT NULL, `isPreviewOnly` INTEGER NOT NULL DEFAULT 0)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `music_playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `coverUrl` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `music_playlist_tracks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `trackId` TEXT NOT NULL, `providerTrackId` TEXT NOT NULL, `provider` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `artistId` TEXT NOT NULL, `artistHandle` TEXT NOT NULL, `artistBio` TEXT NOT NULL, `artistAvatarUrl` TEXT NOT NULL, `albumTitle` TEXT NOT NULL, `genre` TEXT NOT NULL, `mood` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `artworkUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `licenseInfo` TEXT NOT NULL, `permalink` TEXT NOT NULL, `isLiveStream` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `isPreviewOnly` INTEGER NOT NULL DEFAULT 0, `sortOrder` INTEGER NOT NULL DEFAULT 0)")
            v5Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_music_playlist_tracks_playlistId_trackId` ON `music_playlist_tracks` (`playlistId`, `trackId`)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `music_recent_tracks` (`trackId` TEXT NOT NULL PRIMARY KEY, `providerTrackId` TEXT NOT NULL, `provider` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `artistId` TEXT NOT NULL, `artistHandle` TEXT NOT NULL, `artistBio` TEXT NOT NULL, `artistAvatarUrl` TEXT NOT NULL, `albumTitle` TEXT NOT NULL, `genre` TEXT NOT NULL, `mood` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `artworkUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `licenseInfo` TEXT NOT NULL, `permalink` TEXT NOT NULL, `isLiveStream` INTEGER NOT NULL, `playedAt` INTEGER NOT NULL, `isPreviewOnly` INTEGER NOT NULL DEFAULT 0)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `local_music_tracks` (`trackId` TEXT NOT NULL PRIMARY KEY, `filePath` TEXT NOT NULL, `artworkPath` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `albumTitle` TEXT NOT NULL, `genre` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `music_playback_snapshot` (`id` INTEGER NOT NULL PRIMARY KEY, `currentTrackJson` TEXT NOT NULL, `queueJson` TEXT NOT NULL, `currentIndex` INTEGER NOT NULL, `positionMs` INTEGER NOT NULL, `shuffleEnabled` INTEGER NOT NULL, `repeatMode` TEXT NOT NULL, `volume` REAL NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `learning_accounts` (`accountId` TEXT NOT NULL PRIMARY KEY, `displayName` TEXT NOT NULL, `handle` TEXT NOT NULL, `academicYear` TEXT NOT NULL, `gradeOrMajor` TEXT NOT NULL, `pinCode` TEXT NOT NULL, `avatarColorHex` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `subjects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` TEXT NOT NULL, `name` TEXT NOT NULL, `code` TEXT NOT NULL, `teacherName` TEXT NOT NULL, `defaultRoom` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `academicYear` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_subjects_ownerId` ON `subjects` (`ownerId`)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `timetable_slots` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` TEXT NOT NULL, `subjectId` INTEGER NOT NULL, `dayOfWeek` INTEGER NOT NULL, `periodLabel` TEXT NOT NULL, `startMinutes` INTEGER NOT NULL, `endMinutes` INTEGER NOT NULL, `roomOverride` TEXT NOT NULL, `teacherOverride` TEXT NOT NULL, `reminderMinutesBefore` INTEGER NOT NULL, `reminderEnabled` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_timetable_slots_ownerId` ON `timetable_slots` (`ownerId`)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_timetable_slots_ownerId_dayOfWeek` ON `timetable_slots` (`ownerId`, `dayOfWeek`)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `academic_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` TEXT NOT NULL, `subjectId` INTEGER, `eventType` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `startMillis` INTEGER NOT NULL, `endMillis` INTEGER NOT NULL, `reminderMinutesBefore` INTEGER NOT NULL, `reminderEnabled` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_events_ownerId` ON `academic_events` (`ownerId`)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_academic_events_ownerId_startMillis` ON `academic_events` (`ownerId`, `startMillis`)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `cornell_notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` TEXT NOT NULL, `subjectId` INTEGER, `academicYear` TEXT NOT NULL, `title` TEXT NOT NULL, `topic` TEXT NOT NULL, `cueText` TEXT NOT NULL, `notesText` TEXT NOT NULL, `manualSummary` TEXT NOT NULL, `aiSummary` TEXT NOT NULL, `attachmentPathsJson` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_cornell_notes_ownerId` ON `cornell_notes` (`ownerId`)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_cornell_notes_ownerId_subjectId` ON `cornell_notes` (`ownerId`, `subjectId`)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `learning_materials` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` TEXT NOT NULL, `subjectId` INTEGER, `folderName` TEXT NOT NULL, `academicYear` TEXT NOT NULL, `materialType` TEXT NOT NULL, `originalFilePath` TEXT NOT NULL, `thumbnailPath` TEXT NOT NULL, `title` TEXT NOT NULL, `topic` TEXT NOT NULL, `extractedText` TEXT NOT NULL, `aiSummary` TEXT NOT NULL, `keywordsJson` TEXT NOT NULL, `ocrStatus` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_materials_ownerId` ON `learning_materials` (`ownerId`)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_materials_ownerId_subjectId` ON `learning_materials` (`ownerId`, `subjectId`)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `learning_chunks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` TEXT NOT NULL, `sourceType` TEXT NOT NULL, `sourceId` INTEGER NOT NULL, `subjectId` INTEGER, `title` TEXT NOT NULL, `chunkText` TEXT NOT NULL, `keywords` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_chunks_ownerId` ON `learning_chunks` (`ownerId`)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_chunks_ownerId_sourceType_sourceId` ON `learning_chunks` (`ownerId`, `sourceType`, `sourceId`)")
            v5Db.execSQL("CREATE TABLE IF NOT EXISTS `learning_assessments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerId` TEXT NOT NULL, `subjectId` INTEGER, `title` TEXT NOT NULL, `cognitiveLevel` TEXT NOT NULL, `questionsJson` TEXT NOT NULL, `lastScore` INTEGER NOT NULL, `totalQuestions` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            v5Db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_assessments_ownerId` ON `learning_assessments` (`ownerId`)")

            v5Db.execSQL("INSERT INTO `writing_entries` VALUES (1, 'NOTE', 'Catatan Lama', 'Sub', 'Isi catatan v5', 'Gagasan', '', 1, 1000, 2000, 0)")
            v5Db.execSQL("INSERT INTO `journal_entries` VALUES (1, 'Jurnal Lama', 'Malam damai', 1764700000000, 'Tenang', 'lama', 0, 1000, 2000)")
            v5Db.execSQL("INSERT INTO `cornell_notes` VALUES (1, 'default_local', NULL, '2025/2026', 'Fisika Dasar', 'Gerak', 'Kecepatan', 'v = ds/dt', 'Ringkas', '', '[]', 0, 1000, 2000)")
            v5Db.execSQL("PRAGMA user_version = 5")
            v5Db.close()

            val upgraded = Room.databaseBuilder(context, UniverseDatabase::class.java, migDbFile.absolutePath)
                .addMigrations(*UniverseDatabase.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val migratedNote = upgraded.writingDao().getById(1)
            assertNotNull(migratedNote)
            assertEquals("Catatan Lama", migratedNote?.title)
            assertFalse(migratedNote?.isPinned ?: true)
            assertEquals("[]", migratedNote?.collagesJson)

            val migratedJournal = upgraded.journalDao().getById(1)
            assertEquals("Jurnal Lama", migratedJournal?.title)
            assertEquals(0L, migratedJournal?.deletedAt)

            val migratedCornell = upgraded.cornellNoteDao().observeByOwner("default_local").first().first()
            assertEquals("Fisika Dasar", migratedCornell.title)
            assertFalse(migratedCornell.isPinned)

            val folderId = upgraded.noteFolderDao().insert(NoteFolderEntity(name = "Riset Pribadi"))
            assertTrue(folderId > 0L)
            upgraded.close()
        } finally {
            migDbFile.delete()
        }
    }

    @Test
    fun `notes workflow supports folders pin duplicate archive soft delete restore and backup v3`() = runBlocking {
        val db = openDb()
        val repo = createRepo(db)

        val folderId = repo.saveNoteFolder(name = "Sketsa & Gagasan", colorHex = "#47698F")
        assertTrue(folderId > 0L)

        val coverJson = LunariDocumentCodec.serializeCoverConfig(
            CoverStyleConfig(mode = "HOME", templateId = "pastel_sky", scale = 1.25f)
        )
        val collagesJson = LunariDocumentCodec.serializeCollages(
            listOf(CollageBlockData(layout = CollageLayoutType.FREEFORM_SCRAPBOOK, title = "Papan Mood"))
        )

        val noteId = repo.saveWriting(
            type = WritingTypes.NOTE,
            title = "Gagasan Observatorium",
            subtitle = "Catatan Lapangan",
            body = "Teleskop kecil di atap.",
            category = "Astronomi",
            isFavorite = true,
            coverConfigJson = coverJson,
            collagesJson = collagesJson,
            folderId = folderId,
            tags = "bintang, observasi",
            isPinned = true
        ).getOrThrow()

        val savedNote = db.writingDao().getById(noteId)!!
        assertTrue(savedNote.isPinned)
        assertEquals(folderId, savedNote.folderId)
        assertTrue(savedNote.coverConfigJson.contains("pastel_sky"))
        assertTrue(savedNote.collagesJson.contains("FREEFORM_SCRAPBOOK"))

        // Duplicate note creates independent unpinned copy
        val copyId = repo.duplicateWriting(savedNote)
        assertNotEquals(noteId, copyId)
        val copyEntity = db.writingDao().getById(copyId)!!
        assertEquals("Gagasan Observatorium (Salinan)", copyEntity.title)
        assertFalse(copyEntity.isPinned)

        // Archive & soft-delete filtering
        repo.toggleWritingArchive(copyEntity)
        assertEquals(1, repo.archivedWritings.first().size)
        repo.softDeleteWriting(copyEntity)
        assertEquals(1, repo.trashedWritings.first().size)
        repo.restoreWriting(db.writingDao().getById(copyId)!!)
        assertTrue(repo.trashedWritings.first().isEmpty())

        // Export & restore v3 backup preserves NoteFolders, coverConfigJson, collagesJson, isPinned
        val zipBytes = ByteArrayOutputStream()
        repo.exportBackupToStream(zipBytes).getOrThrow()

        repo.deleteNoteFolder(folderId)
        assertNull(db.writingDao().getById(noteId)?.folderId)
        repo.deleteWriting(db.writingDao().getById(noteId)!!)
        repo.deleteWriting(db.writingDao().getById(copyId)!!)
        assertTrue(repo.notes.first().isEmpty())

        repo.restoreBackupFromStream(ByteArrayInputStream(zipBytes.toByteArray())).getOrThrow()
        val restoredFolders = repo.noteFolders.first()
        val restoredNotes = repo.notes.first()
        assertEquals(1, restoredFolders.size)
        assertEquals("Sketsa & Gagasan", restoredFolders.first().name)
        val restoredPrimary = restoredNotes.first { it.title == "Gagasan Observatorium" }
        assertTrue(restoredPrimary.isPinned)
        assertEquals(restoredFolders.first().id, restoredPrimary.folderId)
        assertTrue(restoredPrimary.coverConfigJson.contains("pastel_sky"))
        assertTrue(restoredPrimary.collagesJson.contains("FREEFORM_SCRAPBOOK"))

        db.close()
    }

    @Test
    fun `cornell note repository persists cover collage cue highlights folder and pin state`() = runBlocking {
        val db = openDb()
        val learningRepo = LearningRepository(context, db, mediaStorage)

        val coverJson = LunariDocumentCodec.serializeCoverConfig(
            CoverStyleConfig(mode = "NOTE", templateId = "plaid_linen", scale = 1.4f, offsetX = 0.2f)
        )
        val collagesJson = LunariDocumentCodec.serializeCollages(
            listOf(
                CollageBlockData(
                    layout = CollageLayoutType.POLAROID,
                    title = "Eksperimen Optik",
                    photos = listOf(CollagePhotoItem(path = "/tmp/lens.jpg", caption = "Lensa cembung"))
                )
            )
        )
        val id = learningRepo.saveCornellNote(
            ownerId = "default_local",
            subjectId = null,
            academicYear = "2025/2026",
            title = "Optika Geometri",
            topic = "Pembiasan Cahaya",
            cueText = "Hukum Snellius",
            notesText = "n1 sin theta1 = n2 sin theta2",
            manualSummary = "Sudut bias bergantung pada indeks bias.",
            aiSummary = "",
            attachmentPaths = listOf("/tmp/lens.jpg"),
            isFavorite = true,
            coverImagePath = "",
            coverConfigJson = coverJson,
            collagesJson = collagesJson,
            cueHighlightsJson = "Hukum Snellius",
            folderName = "Fisika XI",
            isPinned = true
        )
        assertTrue(id > 0L)

        val stored = learningRepo.observeCornellNotes("default_local").first().first { it.id == id }
        assertTrue(stored.isPinned)
        assertEquals("Fisika XI", stored.folderName)
        assertEquals("Hukum Snellius", stored.cueHighlightsJson)
        assertTrue(stored.coverConfigJson.contains("plaid_linen"))
        assertTrue(stored.collagesJson.contains("POLAROID"))

        db.close()
    }
}
