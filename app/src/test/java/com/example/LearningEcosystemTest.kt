package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.repository.LearningRepository
import com.example.data.storage.InternalMediaStorage
import com.example.learning.AcademicReminderScheduler
import com.example.learning.EducationalSearchService
import com.example.ui.UniverseApp
import com.example.ui.theme.MyLittleUniverseTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LearningEcosystemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: UniverseDatabase
    private lateinit var mediaStorage: InternalMediaStorage
    private lateinit var learningRepo: LearningRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, UniverseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        mediaStorage = InternalMediaStorage(context)
        learningRepo = LearningRepository(context, db, mediaStorage)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `multi user ownerId strictly isolates subjects cornell notes materials and RAG search`(): Unit = runBlocking {
        val accA = learningRepo.createOrUpdateAccount(
            accountId = "user_alpha",
            displayName = "Alpha Student",
            handle = "alpha",
            academicYear = "2025/2026",
            gradeOrMajor = "XI IPA",
            pinCode = ""
        )
        val accB = learningRepo.createOrUpdateAccount(
            accountId = "user_beta",
            displayName = "Beta Student",
            handle = "beta",
            academicYear = "2025/2026",
            gradeOrMajor = "XII IPS",
            pinCode = "1234"
        )

        val subjA = learningRepo.saveSubject(accA.accountId, name = "Fisika Kuantum", code = "FIS", teacherName = "Pak Budi", defaultRoom = "Lab 1", colorHex = "#5B8FA8", academicYear = "2025/2026")
        val subjB = learningRepo.saveSubject(accB.accountId, name = "Sosiologi Kota", code = "SOS", teacherName = "Bu Sari", defaultRoom = "R202", colorHex = "#C8704B", academicYear = "2025/2026")

        learningRepo.saveCornellNote(
            ownerId = accA.accountId,
            subjectId = subjA,
            academicYear = "2025/2026",
            title = "Efek Fotolistrik",
            topic = "Foton & Energi",
            cueText = "Konstanta Planck",
            notesText = "Energi foton berbanding lurus dengan frekuensi cahaya E = h f.",
            manualSummary = "Ringkasan pribadi Alpha",
            aiSummary = "",
            attachmentPaths = emptyList(),
            isFavorite = false
        )
        learningRepo.saveCornellNote(
            ownerId = accB.accountId,
            subjectId = subjB,
            academicYear = "2025/2026",
            title = "Stratifikasi Sosial",
            topic = "Masyarakat Modern",
            cueText = "Mobilitas vertikal",
            notesText = "Perubahan status sosial dalam struktur masyarakat urban.",
            manualSummary = "Ringkasan pribadi Beta",
            aiSummary = "",
            attachmentPaths = emptyList(),
            isFavorite = false
        )

        val subjectsA = learningRepo.observeSubjects(accA.accountId).first()
        val subjectsB = learningRepo.observeSubjects(accB.accountId).first()
        assertEquals(listOf("Fisika Kuantum"), subjectsA.map { it.name })
        assertEquals(listOf("Sosiologi Kota"), subjectsB.map { it.name })

        val ragHitsA = learningRepo.searchPersonalRag(accA.accountId, "foton frekuensi")
        assertTrue(ragHitsA.any { it.title == "Efek Fotolistrik" })
        assertFalse(ragHitsA.any { it.title == "Stratifikasi Sosial" })

        val crossLeakHits = learningRepo.searchPersonalRag(accB.accountId, "foton frekuensi")
        assertTrue(crossLeakHits.isEmpty())
    }

    @Test
    fun `smart archive preserves original file untouched alongside separate ocr text and ai summary`(): Unit = runBlocking {
        val originalFile = File(context.cacheDir, "handwritten_sample.txt").apply {
            writeText("ORIGINAL_BINARY_SENTINEL_BYTES")
        }
        val matId = learningRepo.saveMaterial(
            ownerId = "default_local",
            subjectId = null,
            folderName = "Biologi",
            academicYear = "2025/2026",
            materialType = LearningMaterialTypes.HANDWRITTEN_NOTE,
            originalFilePath = originalFile.absolutePath,
            thumbnailPath = originalFile.absolutePath,
            title = "Fotosintesis",
            topic = "Reaksi Terang",
            extractedText = "Klorofil menyerap foton untuk memecah air pada tilakoid.",
            aiSummary = "Ringkasan AI: Reaksi terang menghasilkan ATP dan NADPH.",
            keywords = listOf("Klorofil", "Tilakoid", "ATP"),
            ocrStatus = LearningOcrStatus.DONE
        )

        val saved = learningRepo.observeMaterials("default_local").first().first { it.id == matId }
        assertEquals(originalFile.absolutePath, saved.originalFilePath)
        assertEquals("ORIGINAL_BINARY_SENTINEL_BYTES", File(saved.originalFilePath).readText())
        assertTrue(saved.extractedText.contains("Klorofil"))
        assertTrue(saved.aiSummary.contains("ATP"))

        val hits = learningRepo.searchPersonalRag("default_local", "klorofil tilakoid")
        assertTrue(hits.any { it.sourceId == matId && it.sourceType == LearningSourceTypes.MATERIAL })
        originalFile.delete()
    }

    @Test
    fun `migration 4 to 5 creates learning tables cleanly without losing existing profile`(): Unit = runBlocking {
        val dbFile = File(context.filesDir, "test_v4_to_v5_${System.nanoTime()}.db")
        try {
            val v4Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `journal_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `dateMillis` INTEGER NOT NULL, `mood` TEXT NOT NULL, `tags` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `writing_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `body` TEXT NOT NULL, `category` TEXT NOT NULL, `coverImagePath` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `lastViewedAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `media_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `type` TEXT NOT NULL, `filePath` TEXT NOT NULL, `thumbnailPath` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `tags` TEXT NOT NULL, `collectionId` INTEGER, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `collections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `coverImagePath` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `collection_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `collectionId` INTEGER NOT NULL, `itemType` TEXT NOT NULL, `itemId` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_collection_items_collectionId_itemType_itemId` ON `collection_items` (`collectionId`, `itemType`, `itemId`)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `sketches` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `note` TEXT NOT NULL, `imagePath` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `timeline_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `eventDateMillis` INTEGER NOT NULL, `category` TEXT NOT NULL, `imagePath` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `curated_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, `creatorOrSubtitle` TEXT NOT NULL, `notes` TEXT NOT NULL, `externalUrl` TEXT NOT NULL, `imagePath` TEXT NOT NULL, `statusOrTag` TEXT NOT NULL, `unlockDateMillis` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `user_profile` (`id` INTEGER NOT NULL PRIMARY KEY, `displayName` TEXT NOT NULL, `handle` TEXT NOT NULL, `bio` TEXT NOT NULL, `quote` TEXT NOT NULL, `avatarPath` TEXT NOT NULL, `coverPath` TEXT NOT NULL, `interests` TEXT NOT NULL, `intellectualFocus` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `todo_tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `notes` TEXT NOT NULL, `category` TEXT NOT NULL, `priority` TEXT NOT NULL, `dueDateMillis` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `calendar_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `dateMillis` INTEGER NOT NULL, `timeLabel` TEXT NOT NULL, `category` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `web_bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `url` TEXT NOT NULL, `category` TEXT NOT NULL, `notes` TEXT NOT NULL, `isFavorite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `music_favorite_tracks` (`trackId` TEXT NOT NULL PRIMARY KEY, `providerTrackId` TEXT NOT NULL, `provider` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `artistId` TEXT NOT NULL, `artistHandle` TEXT NOT NULL, `artistBio` TEXT NOT NULL, `artistAvatarUrl` TEXT NOT NULL, `albumTitle` TEXT NOT NULL, `genre` TEXT NOT NULL, `mood` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `artworkUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `licenseInfo` TEXT NOT NULL, `permalink` TEXT NOT NULL, `isLiveStream` INTEGER NOT NULL, `savedAt` INTEGER NOT NULL, `isPreviewOnly` INTEGER NOT NULL DEFAULT 0)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `music_playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `coverUrl` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `music_playlist_tracks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `trackId` TEXT NOT NULL, `providerTrackId` TEXT NOT NULL, `provider` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `artistId` TEXT NOT NULL, `artistHandle` TEXT NOT NULL, `artistBio` TEXT NOT NULL, `artistAvatarUrl` TEXT NOT NULL, `albumTitle` TEXT NOT NULL, `genre` TEXT NOT NULL, `mood` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `artworkUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `licenseInfo` TEXT NOT NULL, `permalink` TEXT NOT NULL, `isLiveStream` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `isPreviewOnly` INTEGER NOT NULL DEFAULT 0, `sortOrder` INTEGER NOT NULL DEFAULT 0)")
            v4Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_music_playlist_tracks_playlistId_trackId` ON `music_playlist_tracks` (`playlistId`, `trackId`)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `music_recent_tracks` (`trackId` TEXT NOT NULL PRIMARY KEY, `providerTrackId` TEXT NOT NULL, `provider` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `artistId` TEXT NOT NULL, `artistHandle` TEXT NOT NULL, `artistBio` TEXT NOT NULL, `artistAvatarUrl` TEXT NOT NULL, `albumTitle` TEXT NOT NULL, `genre` TEXT NOT NULL, `mood` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `artworkUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `licenseInfo` TEXT NOT NULL, `permalink` TEXT NOT NULL, `isLiveStream` INTEGER NOT NULL, `playedAt` INTEGER NOT NULL, `isPreviewOnly` INTEGER NOT NULL DEFAULT 0)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `local_music_tracks` (`trackId` TEXT NOT NULL PRIMARY KEY, `filePath` TEXT NOT NULL, `artworkPath` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `albumTitle` TEXT NOT NULL, `genre` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL)")
            v4Db.execSQL("CREATE TABLE IF NOT EXISTS `music_playback_snapshot` (`id` INTEGER NOT NULL PRIMARY KEY, `currentTrackJson` TEXT NOT NULL, `queueJson` TEXT NOT NULL, `currentIndex` INTEGER NOT NULL, `positionMs` INTEGER NOT NULL, `shuffleEnabled` INTEGER NOT NULL, `repeatMode` TEXT NOT NULL, `volume` REAL NOT NULL, `updatedAt` INTEGER NOT NULL)")
            v4Db.execSQL("INSERT INTO `user_profile` VALUES (1, 'Nadia', 'nadia', 'Bio', 'Quote', '', '', '', '', 1000)")
            v4Db.execSQL("PRAGMA user_version = 4")
            v4Db.close()

            val upgraded = Room.databaseBuilder(context, UniverseDatabase::class.java, dbFile.absolutePath)
                .addMigrations(*UniverseDatabase.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()
            val profile = upgraded.userProfileDao().observeProfile().first()
            assertEquals("Nadia", profile?.displayName)
            upgraded.learningAccountDao().upsert(LearningAccountEntity(accountId = "acc_v5", displayName = "Siswa Baru"))
            assertEquals(1, upgraded.learningAccountDao().getAllOnce().size)
            upgraded.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun `educational search parses wikipedia and openalex json responses accurately`() {
        val wikiJson = """
            {
              "query": {
                "search": [
                  {
                    "title": "Hukum Newton",
                    "snippet": "<span class=\"searchmatch\">Hukum</span> gerak &quot;klasik&quot; dirumuskan oleh Isaac Newton."
                  }
                ]
              }
            }
        """.trimIndent()
        val wikiHits = EducationalSearchService.parseWikipediaResponse("id.wikipedia.org", "Wikipedia ID", wikiJson)
        assertEquals(1, wikiHits.size)
        assertEquals("Hukum Newton", wikiHits.first().title)
        assertEquals("https://id.wikipedia.org/wiki/Hukum_Newton", wikiHits.first().url)
        assertFalse(wikiHits.first().snippet.contains("<span"))

        val openAlexJson = """
            {
              "results": [
                {
                  "id": "https://openalex.org/W123",
                  "title": "Cornell Note Taking Method Effects on Comprehension",
                  "publication_year": 2024,
                  "doi": "https://doi.org/10.1000/cornell"
                }
              ]
            }
        """.trimIndent()
        val academicHits = EducationalSearchService.parseOpenAlexResponse(openAlexJson)
        assertEquals(1, academicHits.size)
        assertEquals("https://doi.org/10.1000/cornell", academicHits.first().url)
        assertTrue(academicHits.first().snippet.contains("2024"))
    }

    @Test
    fun `academic reminder scheduler computes future weekly trigger matching day and lead time`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 4, 6, 0, 0) // Monday 06:00
            set(Calendar.MILLISECOND, 0)
        }
        val trigger = AcademicReminderScheduler.computeNextSlotTriggerMillis(
            dayOfWeekIso = 1, // Monday
            startMinutes = 8 * 60, // 08:00
            minutesBefore = 15,
            nowMillis = nowCal.timeInMillis
        )
        val outCal = Calendar.getInstance().apply { timeInMillis = trigger }
        assertEquals(Calendar.MONDAY, outCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(7, outCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, outCal.get(Calendar.MINUTE))
    }

    @Test
    fun `ui navigation opens school hub planner cornell notebook and smart archive`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        // Navigate Home -> School Hub
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_school_hub_card"))
        composeTestRule.onNodeWithTag("home_school_hub_card").performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("school_hub_screen").assertIsDisplayed()

        // Add subject right from School Hub
        composeTestRule.onNodeWithTag("school_hub_screen")
            .performScrollToNode(hasTestTag("school_add_subject_button"))
        composeTestRule.onNodeWithTag("school_hub_screen").performTouchInput {
            swipeUp(startY = bottom * 0.72f, endY = bottom * 0.30f)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("school_add_subject_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("subject_name_input").performTextInput("Kimia Organik")
        composeTestRule.onNodeWithTag("save_subject_button").performClick()
        composeTestRule.waitUntil(5000) {
            runCatching {
                composeTestRule.onAllNodesWithText("Kimia Organik").onFirst().assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        // Open School Planner from Jadwal section
        composeTestRule.onNodeWithTag("school_hub_screen")
            .performScrollToNode(hasTestTag("school_edit_schedule_button"))
        composeTestRule.onNodeWithTag("school_hub_screen").performTouchInput {
            swipeUp(startY = bottom * 0.72f, endY = bottom * 0.25f)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("school_edit_schedule_button").performClick()
        composeTestRule.waitUntil(5000) {
            runCatching {
                composeTestRule.onNodeWithTag("school_planner_screen").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("school_planner_screen").assertIsDisplayed()
    }

    @Test
    fun `cornell digital notebook saves cue notes and manual summary cleanly`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_create").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_screen")
            .performScrollToNode(hasTestTag("create_cornell_note"))
        composeTestRule.onNodeWithTag("create_cornell_note").performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cornell_editor_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("cornell_title_input").performScrollTo().performTextInput("Termodinamika Hukum I")
        composeTestRule.onNodeWithTag("cornell_cue_input").performScrollTo().performTextInput("Kekekalan Energi")
        composeTestRule.onNodeWithTag("cornell_notes_input").performScrollTo().performTextInput("Delta U = Q - W untuk sistem tertutup.")
        composeTestRule.onNodeWithTag("cornell_manual_summary_input").performScrollTo().performTextInput("Energi total selalu kekal.")
        composeTestRule.onNodeWithTag("cornell_save_button").performClick()

        composeTestRule.waitUntil(5000) {
            runCatching {
                composeTestRule.onNodeWithTag("create_screen").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.mainClock.advanceTimeBy(800)
        composeTestRule.waitForIdle()

        // Open Smart Archive from Create screen and save a text document
        composeTestRule.onNodeWithTag("create_screen")
            .performScrollToNode(hasTestTag("create_learning_archive"))
        composeTestRule.onNodeWithTag("create_screen").performTouchInput {
            swipeUp(startY = bottom * 0.72f, endY = bottom * 0.30f)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_learning_archive").performClick()
        composeTestRule.waitUntil(5000) {
            runCatching {
                composeTestRule.onNodeWithTag("smart_archive_screen").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("smart_archive_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("archive_add_text_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("archive_text_title_input").performTextInput("Ringkasan Biologi Sel")
        composeTestRule.onNodeWithTag("archive_text_body_input").performTextInput("Mitokondria adalah pusat respirasi seluler.")
        composeTestRule.onNodeWithTag("archive_text_save_button").performClick()

        composeTestRule.waitUntil(5000) {
            runCatching {
                composeTestRule.onNodeWithText("Ringkasan Biologi Sel").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
    }
}
