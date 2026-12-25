package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CalendarEventEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.data.local.PhotoOrientations
import com.example.data.local.TodoPriorities
import com.example.data.local.TodoTaskEntity
import com.example.data.local.UniverseDatabase
import com.example.data.repository.UniverseRepository
import com.example.data.storage.BackupManager
import com.example.data.storage.InternalMediaStorage
import com.example.ui.UniverseUiState
import com.example.ui.navigation.LibrarySections
import com.example.ui.components.MediaArchiveFlipbookExperience
import com.example.ui.components.MediaOrientation
import com.example.ui.components.resolvePhotoOrientation
import com.example.ui.components.resolvePhotoOrientationTag
import com.example.ui.screens.LibrarySectionScreen
import com.example.ui.screens.MediaUploadScreen
import com.example.ui.screens.ProductivityScreen
import com.example.ui.theme.DefaultThemes
import com.example.ui.theme.MyLittleUniverseTheme
import com.example.ui.theme.ThemeStudioState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoGroupingAndCalendarThemeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var mediaStorage: InternalMediaStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.filesDir, "test_photo_calendar_${System.nanoTime()}.db")
        mediaStorage = InternalMediaStorage(context)
    }

    @After
    fun tearDown() {
        dbFile.delete()
        File(context.filesDir, InternalMediaStorage.MEDIA_ROOT_FOLDER).deleteRecursively()
    }

    private fun openDb(): UniverseDatabase {
        return Room.databaseBuilder(context, UniverseDatabase::class.java, dbFile.absolutePath)
            .addMigrations(*UniverseDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
    }

    private fun createRepo(db: UniverseDatabase): UniverseRepository {
        val backup = BackupManager(context, db, mediaStorage)
        return UniverseRepository(db, mediaStorage, backup)
    }

    @Test
    fun `resolvePhotoOrientation respects explicit LANDSCAPE and PORTRAIT selection`() {
        val explicitLandscape = MediaItemEntity(
            id = 1L,
            type = MediaTypes.PHOTO,
            title = "Bukit Senja",
            filePath = "",
            orientation = PhotoOrientations.LANDSCAPE
        )
        val explicitPortrait = MediaItemEntity(
            id = 2L,
            type = MediaTypes.PHOTO,
            title = "Potret Kopi",
            filePath = "",
            orientation = PhotoOrientations.PORTRAIT
        )
        val autoMissing = MediaItemEntity(
            id = 3L,
            type = MediaTypes.PHOTO,
            title = "Default Portrait",
            filePath = "",
            orientation = PhotoOrientations.AUTO
        )

        assertEquals(MediaOrientation.LANDSCAPE, resolvePhotoOrientation(explicitLandscape))
        assertEquals(PhotoOrientations.LANDSCAPE, resolvePhotoOrientationTag(explicitLandscape))

        assertEquals(MediaOrientation.PORTRAIT, resolvePhotoOrientation(explicitPortrait))
        assertEquals(PhotoOrientations.PORTRAIT, resolvePhotoOrientationTag(explicitPortrait))

        assertEquals(MediaOrientation.PORTRAIT, resolvePhotoOrientation(autoMissing))
        assertEquals(PhotoOrientations.PORTRAIT, resolvePhotoOrientationTag(autoMissing))
    }

    @Test
    fun `repository and backup preserve photo orientation updates across restarts`() = runBlocking {
        val tempSource = File(context.cacheDir, "orientation_photo.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 5, 6, 7, 8))
        }
        val db1 = openDb()
        val repo1 = createRepo(db1)

        val saved = repo1.uploadMedia(
            sourceUri = Uri.fromFile(tempSource),
            isVideo = false,
            title = "Horison Pagi",
            description = "Pantai tenang",
            tags = "alam",
            collectionId = null,
            isFavorite = false,
            orientation = PhotoOrientations.LANDSCAPE
        ).getOrThrow()
        tempSource.delete()

        assertEquals(PhotoOrientations.LANDSCAPE, saved.orientation)

        val zipOut = ByteArrayOutputStream()
        repo1.exportBackupToStream(zipOut).getOrThrow()

        repo1.updateMediaMetadata(
            item = saved,
            title = "Horison Pagi",
            description = "Diubah ke portrait",
            tags = "alam",
            collectionId = null,
            isFavorite = true,
            orientation = PhotoOrientations.PORTRAIT
        )
        db1.close()

        val db2 = openDb()
        val repo2 = createRepo(db2)
        val reloaded = repo2.photos.first().single()
        assertEquals(PhotoOrientations.PORTRAIT, reloaded.orientation)
        assertTrue(reloaded.isFavorite)

        // Restore backup taken before update and verify LANDSCAPE is restored from backup JSON
        repo2.restoreBackupFromStream(ByteArrayInputStream(zipOut.toByteArray())).getOrThrow()
        val restored = repo2.photos.first().single()
        assertEquals(PhotoOrientations.LANDSCAPE, restored.orientation)
        db2.close()
    }

    @Test
    fun `MediaUploadScreen lets user select Portrait or Landscape before saving`() {
        var savedOrientation = ""

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                MediaUploadScreen(
                    isVideo = false,
                    collections = emptyList(),
                    isBusy = false,
                    onSave = { _, _, _, _, _, _, orientation ->
                        savedOrientation = orientation
                    },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("photo_orientation_landscape").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_media_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(PhotoOrientations.LANDSCAPE, savedOrientation)

        composeTestRule.onNodeWithTag("photo_orientation_portrait").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_media_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(PhotoOrientations.PORTRAIT, savedOrientation)
    }

    @Test
    fun `LibrarySectionScreen groups photos into Landscape and Portrait sections and filters cleanly`() {
        val landscapePhoto = MediaItemEntity(
            id = 101L,
            type = MediaTypes.PHOTO,
            title = "Panorama Danau",
            description = "Foto horizontal",
            filePath = "",
            orientation = PhotoOrientations.LANDSCAPE
        )
        val portraitPhoto = MediaItemEntity(
            id = 102L,
            type = MediaTypes.PHOTO,
            title = "Menara Tua",
            description = "Foto vertikal",
            filePath = "",
            orientation = PhotoOrientations.PORTRAIT
        )
        val uiState = UniverseUiState(photos = listOf(landscapePhoto, portraitPhoto))

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LibrarySectionScreen(
                    section = LibrarySections.PHOTOS,
                    state = uiState,
                    onOpenJournalEditor = {},
                    onOpenJournalDetail = {},
                    onOpenPhotoUpload = {},
                    onOpenVideoUpload = {},
                    onOpenMediaDetail = {},
                    onOpenWritingEditor = { _, _ -> },
                    onOpenArticleReader = {},
                    onOpenCollectionEditor = {},
                    onOpenCollectionDetail = {},
                    onOpenSketchbook = {},
                    onDeleteSketch = {},
                    onSaveTimelineEvent = { _, _, _, _, _, _ -> },
                    onDeleteTimelineEvent = {},
                    onSaveCuratedItem = { _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleCuratedFavorite = {},
                    onDeleteCuratedItem = {},
                    onOpenBrowser = {},
                    onToggleBookmarkFavorite = {},
                    onDeleteBookmark = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(composeTestRule.onAllNodesWithTag("three_tier_rack_screen").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("photo_orientation_filter_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_archive_grouped_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_group_landscape_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_grid_landscape_101").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_archive_grouped_grid")
            .performScrollToNode(hasTestTag("photo_group_portrait_header"))
        composeTestRule.onNodeWithTag("photo_group_portrait_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_archive_grouped_grid")
            .performScrollToNode(hasTestTag("photo_grid_portrait_102"))
        composeTestRule.onNodeWithTag("photo_grid_portrait_102").assertIsDisplayed()

        // Filter to Landscape only
        composeTestRule.onNodeWithTag("photo_filter_landscape").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("photo_grid_landscape_101").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("photo_grid_portrait_102").fetchSemanticsNodes().isEmpty())

        // Filter to Portrait only
        composeTestRule.onNodeWithTag("photo_filter_portrait").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("photo_grid_portrait_102").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("photo_grid_landscape_101").fetchSemanticsNodes().isEmpty())

        // Filter back to All
        composeTestRule.onNodeWithTag("photo_filter_all").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("photo_archive_grouped_grid")
            .performScrollToNode(hasTestTag("photo_grid_landscape_101"))
        composeTestRule.onNodeWithTag("photo_grid_landscape_101").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_archive_grouped_grid")
            .performScrollToNode(hasTestTag("photo_grid_portrait_102"))
        composeTestRule.onNodeWithTag("photo_grid_portrait_102").assertIsDisplayed()
    }

    @Test
    fun `LibrarySectionScreen opens Flipbook experience for VIDEOS without 3D rack`() {
        val sampleVideo = MediaItemEntity(
            id = 202L,
            type = MediaTypes.VIDEO,
            title = "Rekaman Ombak",
            description = "Video pantai",
            filePath = ""
        )
        val uiState = UniverseUiState(videos = listOf(sampleVideo))

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LibrarySectionScreen(
                    section = LibrarySections.VIDEOS,
                    state = uiState,
                    onOpenJournalEditor = {},
                    onOpenJournalDetail = {},
                    onOpenPhotoUpload = {},
                    onOpenVideoUpload = {},
                    onOpenMediaDetail = {},
                    onOpenWritingEditor = { _, _ -> },
                    onOpenArticleReader = {},
                    onOpenCollectionEditor = {},
                    onOpenCollectionDetail = {},
                    onOpenSketchbook = {},
                    onDeleteSketch = {},
                    onSaveTimelineEvent = { _, _, _, _, _, _ -> },
                    onDeleteTimelineEvent = {},
                    onSaveCuratedItem = { _, _, _, _, _, _, _, _, _, _ -> },
                    onToggleCuratedFavorite = {},
                    onDeleteCuratedItem = {},
                    onOpenBrowser = {},
                    onToggleBookmarkFavorite = {},
                    onDeleteBookmark = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(composeTestRule.onAllNodesWithTag("three_tier_rack_screen").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("media_archive_flipbook").assertIsDisplayed()
        composeTestRule.onNodeWithTag("flipbook_pager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stacked_video_slide_card").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Rekaman Ombak").onFirst().assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Tampilan Rak 3D").assertDoesNotExist()
    }

    @Test
    fun `MediaArchiveFlipbookExperience renders AdaptivePhotoArchiveCard for explicit LANDSCAPE photo`() {
        val landscapeItem = MediaItemEntity(
            id = 201L,
            type = MediaTypes.PHOTO,
            title = "Garis Cakrawala",
            description = "Landscape dengan fallback 16:9",
            filePath = "",
            orientation = PhotoOrientations.LANDSCAPE
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                MediaArchiveFlipbookExperience(
                    items = listOf(landscapeItem),
                    collections = emptyList(),
                    archiveTitle = "Arsip Foto",
                    startInCoverMode = false,
                    onToggleFavorite = {},
                    onEditItem = {},
                    onRequestDeleteItem = {},
                    onAddNewMedia = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("flipbook_landscape_vertical_deck").assertIsDisplayed()
        composeTestRule.onNodeWithTag("photo_landscape_card").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Garis Cakrawala").onFirst().assertIsDisplayed()
    }

    @Test
    fun `MediaArchiveFlipbookExperience separates Portrait horizontal pager and Landscape vertical deck`() {
        val portraitItem = MediaItemEntity(
            id = 301L,
            type = MediaTypes.PHOTO,
            title = "Potret Senja",
            description = "Foto portrait",
            filePath = "",
            orientation = PhotoOrientations.PORTRAIT
        )
        val landscapeItem = MediaItemEntity(
            id = 302L,
            type = MediaTypes.PHOTO,
            title = "Lanskap Gunung",
            description = "Foto landscape",
            filePath = "",
            orientation = PhotoOrientations.LANDSCAPE
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                MediaArchiveFlipbookExperience(
                    items = listOf(portraitItem, landscapeItem),
                    collections = emptyList(),
                    archiveTitle = "Arsip Foto",
                    initialMediaId = portraitItem.id,
                    startInCoverMode = false,
                    onToggleFavorite = {},
                    onEditItem = {},
                    onRequestDeleteItem = {},
                    onAddNewMedia = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("flipbook_orientation_switcher").assertIsDisplayed()
        composeTestRule.onNodeWithTag("flipbook_pager").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Potret Senja").onFirst().assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("flipbook_landscape_vertical_deck").fetchSemanticsNodes().isEmpty())

        composeTestRule.onNodeWithTag("flipbook_mode_landscape").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("flipbook_landscape_vertical_deck").assertIsDisplayed()
        composeTestRule.onNodeWithTag("flipbook_landscape_deck_list").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Lanskap Gunung").onFirst().assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("flipbook_pager").fetchSemanticsNodes().isEmpty())

        composeTestRule.onNodeWithTag("flipbook_mode_portrait").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("flipbook_pager").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Potret Senja").onFirst().assertIsDisplayed()
    }

    @Test
    fun `ProductivityScreen calendar and dialogs render cleanly under Midnight Galaxy dark theme`() {
        val darkThemeState = ThemeStudioState(activeThemeId = DefaultThemes.MIDNIGHT_GALAXY_ID)
        val now = System.currentTimeMillis()
        val uiState = UniverseUiState(
            todoTasks = listOf(
                TodoTaskEntity(
                    id = 1L,
                    title = "Review Arsip Foto",
                    notes = "Kelompokkan portrait & landscape",
                    category = "Pribadi",
                    priority = TodoPriorities.HIGH,
                    dueDateMillis = now
                )
            ),
            calendarEvents = listOf(
                CalendarEventEntity(
                    id = 2L,
                    title = "Diskusi Jurnal",
                    description = "Evaluasi minggu ini",
                    dateMillis = now,
                    timeLabel = "19:30",
                    category = "Belajar"
                )
            )
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme(themeStudioState = darkThemeState) {
                ProductivityScreen(
                    state = uiState,
                    onSaveTodo = { _, _, _, _, _, _, _ -> },
                    onToggleTodo = {},
                    onDeleteTodo = {},
                    onSaveEvent = { _, _, _, _, _, _ -> },
                    onDeleteEvent = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("productivity_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("monthly_calendar_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("productivity_screen")
            .performScrollToNode(hasText("Diskusi Jurnal"))
        composeTestRule.onNodeWithText("Diskusi Jurnal").assertIsDisplayed()

        // Open Todo Editor Dialog and verify themed controls render cleanly
        composeTestRule.onNodeWithTag("add_todo_fab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Tugas Baru").assertIsDisplayed()
        composeTestRule.onNodeWithText("Batal").performClick()
        composeTestRule.waitForIdle()

        // Open Calendar Event Dialog and verify themed controls render cleanly
        composeTestRule.onNodeWithTag("add_calendar_event_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Jadwal Kalender Baru").assertIsDisplayed()
        composeTestRule.onNodeWithText("Batal").performClick()
        composeTestRule.waitForIdle()
    }
}
