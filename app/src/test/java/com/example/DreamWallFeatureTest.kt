package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertTextContains
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CalendarEventEntity
import com.example.data.local.DreamPaperTypes
import com.example.data.local.DreamStatuses
import com.example.data.local.DreamWallEntity
import com.example.data.local.TodoTaskEntity
import com.example.data.local.UniverseDatabase
import com.example.data.repository.UniverseRepository
import com.example.data.storage.BackupManager
import com.example.data.storage.InternalMediaStorage
import com.example.ui.UniverseUiState
import com.example.ui.dreamwall.DreamWallScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.MyLittleUniverseTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DreamWallFeatureTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var mediaStorage: InternalMediaStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.filesDir, "test_dream_wall_${System.nanoTime()}.db")
        mediaStorage = InternalMediaStorage(context)
    }

    @After
    fun tearDown() {
        dbFile.delete()
        File(context.filesDir, InternalMediaStorage.MEDIA_ROOT_FOLDER).deleteRecursively()
    }

    private fun createTempImageUri(): Uri {
        val tempFile = File(context.cacheDir, "dream_test_${System.nanoTime()}.jpg")
        val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        FileOutputStream(tempFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        bmp.recycle()
        return Uri.fromFile(tempFile)
    }

    @Test
    fun migration9To10CreatesDreamWallItemsTable() = runBlocking {
        val callback = object : SupportSQLiteOpenHelper.Callback(9) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `personal_movies` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `originalLanguage` TEXT NOT NULL DEFAULT '')")
            }
            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.name)
            .callback(callback)
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val rawDb = helper.writableDatabase
        UniverseDatabase.MIGRATION_9_10.migrate(rawDb)
        val cursor = rawDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='dream_wall_items'")
        val exists = cursor.moveToFirst()
        cursor.close()
        rawDb.close()
        helper.close()
        assertTrue("dream_wall_items table must exist after MIGRATION_9_10", exists)
    }

    @Test
    fun repositoryCrudAssignsSlotsUpdatesStatusAndDeletesOwnedPhoto() = runBlocking {
        val db = Room.databaseBuilder(context, UniverseDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val repo = UniverseRepository(db, mediaStorage, BackupManager(context, db, mediaStorage))

        val photoUri = createTempImageUri()
        val firstId = repo.saveDreamWallItem(
            title = "Travel ke Jepang",
            description = "Melihat sakura di Kyoto bersama orang tersayang",
            reason = "Impian masa kecil sejak lama",
            personalNotes = "Mulai menabung sedikit demi sedikit",
            paperType = DreamPaperTypes.POLAROID,
            targetTimeLabel = "Musim Semi 2027",
            newPhotoUri = photoUri
        ).getOrThrow()

        val secondId = repo.saveDreamWallItem(
            title = "Surat untuk 2029",
            description = "Semoga kamu tetap hangat dan berani bermimpi.",
            reason = "Pengingat diri",
            personalNotes = "",
            paperType = DreamPaperTypes.LETTER,
            targetTimeLabel = "2029",
            unlockDateMillis = System.currentTimeMillis() + 86_400_000L * 30L
        ).getOrThrow()

        val itemsAfterAdd = repo.dreamWallItems.first()
        assertEquals(2, itemsAfterAdd.size)
        assertEquals(0, itemsAfterAdd[0].slotIndex)
        assertEquals(1, itemsAfterAdd[1].slotIndex)
        assertTrue(itemsAfterAdd[0].photoPath.isNotBlank())
        assertTrue(File(itemsAfterAdd[0].photoPath).exists())
        assertTrue(itemsAfterAdd[1].isLockedAt(System.currentTimeMillis()))

        repo.updateDreamWallStatus(firstId, DreamStatuses.TERWUJUD)
        val updated = db.dreamWallDao().getById(firstId)
        assertNotNull(updated)
        assertEquals(DreamStatuses.TERWUJUD, updated?.status)
        assertTrue(updated?.isAchieved == true)

        val ownedPhotoPath = itemsAfterAdd[0].photoPath
        repo.deleteDreamWallItem(firstId)
        assertFalse("Deleted dream photo should be cleaned up", File(ownedPhotoPath).exists())
        val remaining = repo.dreamWallItems.first()
        assertEquals(1, remaining.size)
        assertEquals(secondId, remaining.first().id)

        db.close()
    }

    @Test
    fun dreamWallScreenShowsEmptyHintAndSupportsAddOpenAndMadeItStamp() {
        val dreamItems = mutableListOf<DreamWallEntity>()
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                DreamWallScreen(
                    items = dreamItems,
                    onSaveItem = { _, title, desc, reason, notes, type, target, unlock, status, _, _, onSaved ->
                        val nextId = (dreamItems.maxOfOrNull { it.id } ?: 0L) + 1L
                        dreamItems.add(
                            DreamWallEntity(
                                id = nextId,
                                title = title,
                                description = desc,
                                reason = reason,
                                personalNotes = notes,
                                paperType = type,
                                targetTimeLabel = target,
                                unlockDateMillis = unlock,
                                status = status,
                                slotIndex = dreamItems.size
                            )
                        )
                        onSaved(nextId)
                    },
                    onChangeStatus = { _, _ -> },
                    onDeleteItem = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithText("My Little\nDream Wall").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dream_wall_empty_hint").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dream_wall_add_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dream_editor_live_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dream_paper_type_chip_POLAROID")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Pratinjau Polaroid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dream_editor_title_input")
            .performScrollTo()
            .performClick()
            .performTextInput("Kuliah di luar negeri")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dream_editor_title_input")
            .assertTextContains("Kuliah di luar negeri")
        composeTestRule.onNodeWithTag("dream_editor_save_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, dreamItems.size)
        assertEquals("Kuliah di luar negeri", dreamItems.first().title)
        assertEquals(DreamPaperTypes.POLAROID, dreamItems.first().paperType)
    }

    @Test
    fun dreamWallPaperShowsMadeItAndLocksFutureLetterContent() {
        val now = System.currentTimeMillis()
        val achieved = DreamWallEntity(
            id = 10L,
            title = "Sehat selalu & bahagia",
            description = "Menjaga kesehatan tubuh dan pikiran",
            status = DreamStatuses.TERWUJUD,
            paperType = DreamPaperTypes.STICKY_NOTE,
            slotIndex = 0
        )
        val lockedLetter = DreamWallEntity(
            id = 11L,
            title = "Surat Rahasia 2030",
            description = "Rahasia tersembunyi sampai 2030",
            paperType = DreamPaperTypes.LETTER,
            unlockDateMillis = now + 86_400_000L * 400L,
            slotIndex = 1
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                DreamWallScreen(
                    items = listOf(achieved, lockedLetter),
                    onSaveItem = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onChangeStatus = { _, _ -> },
                    onDeleteItem = { _, _ -> },
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Made It!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Terkunci").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dream_wall_paper_11").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Surat untuk Diri Masa Depan").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dream_detail_edit_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dream_detail_delete_button").assertIsDisplayed()
    }

    @Test
    fun homeHeaderHasWishlistAndBrowserButtonsAndOpensBoth() {
        var openedDreamWall = false
        var openedBrowser = false
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                HomeScreen(
                    state = UniverseUiState(),
                    onOpenCreate = {},
                    onOpenJournalEditor = {},
                    onOpenJournalDetail = {},
                    onOpenMediaDetail = {},
                    onOpenArticleReader = {},
                    onOpenCollectionDetail = {},
                    onOpenLibrarySection = {},
                    onOpenExplore = {},
                    onOpenProductivity = {},
                    onOpenBrowser = { openedBrowser = true },
                    onOpenDreamWall = { openedDreamWall = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("home_browser_nav_button").assertIsDisplayed().performClick()
        assertTrue("Header browser button beside search must open Browser", openedBrowser)

        composeTestRule.onNodeWithTag("home_wishlist_button").assertIsDisplayed().performClick()
        assertTrue("Header wishlist button must open Dream Wall", openedDreamWall)
    }

    @Test
    fun profileMenuPreservesNotificationsAccessAndScheduleButton() {
        var openedSchedule = false
        val state = UniverseUiState(
            todoTasks = listOf(TodoTaskEntity(id = 1L, title = "Belajar Kotlin", notes = "")),
            calendarEvents = listOf(
                CalendarEventEntity(
                    id = 2L,
                    title = "Refleksi Malam",
                    description = "",
                    dateMillis = System.currentTimeMillis()
                )
            )
        )
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                ProfileScreen(
                    state = state,
                    onEditProfile = {},
                    onOpenBackup = {},
                    onOpenCreate = {},
                    onOpenLibrary = {},
                    onOpenLibrarySection = {},
                    onOpenMediaDetail = {},
                    onOpenCollectionDetail = {},
                    onOpenProductivity = { openedSchedule = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("profile_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_notifications_menu_item").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Aktivitas Semesta Hari Ini").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_notifications_open_schedule_button").performClick()
        assertTrue(openedSchedule)
    }
}
