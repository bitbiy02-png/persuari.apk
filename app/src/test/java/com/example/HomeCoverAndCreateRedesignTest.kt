package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JournalEntryEntity
import com.example.data.local.NoteFolderEntity
import com.example.data.local.TodoTaskEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.ui.UniverseUiState
import com.example.ui.components.HomeCardCoverConfig
import com.example.ui.components.HomeCardCoverEditorDialog
import com.example.ui.components.HomeCardCoverStore
import com.example.ui.components.UniverseBottomBar
import com.example.ui.navigation.Routes
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotesDashboardScreen
import com.example.ui.theme.MyLittleUniverseTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class HomeCoverAndCreateRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        HomeCardCoverStore.clearAll(context)
    }

    @After
    fun tearDown() {
        HomeCardCoverStore.clearAll(context)
    }

    private fun createTempImageFile(name: String, width: Int = 240, height: Int = 180): File {
        val file = File(context.cacheDir, name)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xFF2E6B8A.toInt())
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        bitmap.recycle()
        return file
    }

    @Test
    fun coverStore_compressAndCopyImage_downscalesAndSavesInsideCoversDir() {
        val sourceFile = createTempImageFile("large_cover_src.jpg", width = 2400, height = 1600)
        val savedPath = HomeCardCoverStore.compressAndCopyImage(
            context = context,
            sourceUri = Uri.fromFile(sourceFile),
            cardId = "hero_slide_0",
            maxDimensionPx = 1080,
            jpegQuality = 82
        )
        assertNotNull(savedPath)
        val savedFile = File(savedPath!!)
        assertTrue(savedFile.exists())
        assertEquals(HomeCardCoverStore.coversDir(context).canonicalPath, savedFile.parentFile?.canonicalPath)

        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(savedPath, opts)
        assertTrue(opts.outWidth in 1..1080)
        assertTrue(opts.outHeight in 1..1080)
        sourceFile.delete()
    }

    @Test
    fun coverStore_saveLoadAndRemove_areIsolatedPerCardAndDeleteManagedFiles() {
        val dir = HomeCardCoverStore.coversDir(context).apply { mkdirs() }
        val heroFile = File(dir, "hero_test.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val writingsFile = File(dir, "writings_test.jpg").apply { writeBytes(byteArrayOf(5, 6, 7, 8)) }

        HomeCardCoverStore.saveCover(
            context,
            "hero_slide_0",
            HomeCardCoverConfig(
                imagePath = heroFile.absolutePath,
                scale = 1.6f,
                offsetX = 0.2f,
                offsetY = -0.15f,
                overlayAlpha = 0.52f
            )
        )
        HomeCardCoverStore.saveCover(
            context,
            "writings_panel",
            HomeCardCoverConfig(
                imagePath = writingsFile.absolutePath,
                scale = 1.2f,
                offsetX = 0f,
                offsetY = 0f,
                overlayAlpha = 0.35f
            )
        )

        val loaded = HomeCardCoverStore.loadAll(context)
        assertEquals(2, loaded.size)
        assertEquals(1.6f, loaded["hero_slide_0"]!!.scale, 0.01f)
        assertEquals(0.52f, loaded["hero_slide_0"]!!.overlayAlpha, 0.01f)
        assertEquals(1.2f, loaded["writings_panel"]!!.scale, 0.01f)

        val afterRemove = HomeCardCoverStore.removeCover(context, "hero_slide_0")
        assertNull(afterRemove["hero_slide_0"])
        assertFalse(heroFile.exists())
        assertNotNull(afterRemove["writings_panel"])
        assertTrue(writingsFile.exists())
    }

    @Test
    fun coverEditorDialog_displaysControlsAndInvokesSave() {
        val sampleFile = createTempImageFile("editor_preview.jpg")
        var savedOverlay = -1f
        var savedScale = -1f

        composeRule.setContent {
            MyLittleUniverseTheme {
                HomeCardCoverEditorDialog(
                    cardLabel = "Sorotan Utama",
                    aspectRatio = 1.4f,
                    imageModel = sampleFile,
                    initialConfig = HomeCardCoverConfig(
                        imagePath = sampleFile.absolutePath,
                        scale = 1.4f,
                        offsetX = 0.1f,
                        offsetY = 0.0f,
                        overlayAlpha = 0.45f
                    ),
                    isSaving = false,
                    onPickDifferentImage = {},
                    onRemoveCover = {},
                    onDismiss = {},
                    onSave = { scale, _, _, overlay ->
                        savedScale = scale
                        savedOverlay = overlay
                    }
                )
            }
        }

        composeRule.onNodeWithTag("home_card_cover_editor_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("cover_editor_zoom_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("cover_editor_overlay_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("cover_editor_save_button").performClick()

        assertEquals(1.4f, savedScale, 0.02f)
        assertEquals(0.45f, savedOverlay, 0.02f)
        sampleFile.delete()
    }

    @Test
    fun homeScreen_overflowMenu_showsRemoveOptionOnlyForCardWithCover() {
        val dir = HomeCardCoverStore.coversDir(context).apply { mkdirs() }
        val heroFile = File(dir, "hero_active.jpg")
        createTempImageFile("hero_active_src.jpg").copyTo(heroFile, overwrite = true)

        HomeCardCoverStore.saveCover(
            context,
            "hero_slide_0",
            HomeCardCoverConfig(imagePath = heroFile.absolutePath, scale = 1f, overlayAlpha = 0.4f)
        )

        composeRule.setContent {
            MyLittleUniverseTheme {
                HomeScreen(
                    state = UniverseUiState(
                        profile = UserProfileEntity(displayName = "Anzilll"),
                        journals = listOf(
                            JournalEntryEntity(
                                id = 1L,
                                title = "Senja Tenang",
                                body = "Catatan sore hari",
                                dateMillis = 1_733_900_000_000L,
                                mood = "Tenang"
                            )
                        )
                    ),
                    onOpenCreate = {},
                    onOpenJournalEditor = {},
                    onOpenJournalDetail = {},
                    onOpenMediaDetail = {},
                    onOpenArticleReader = {},
                    onOpenCollectionDetail = {},
                    onOpenLibrarySection = {},
                    onOpenExplore = {},
                    onOpenProductivity = {},
                    onOpenBrowser = {}
                )
            }
        }

        composeRule.onNodeWithTag("card_cover_menu_hero_slide_0").performClick()
        composeRule.onNodeWithText("Ubah Sampul").assertIsDisplayed()
        composeRule.onNodeWithText("Hapus Sampul").assertIsDisplayed()
        composeRule.onNodeWithTag("card_cover_remove_hero_slide_0").performClick()

        composeRule.onNodeWithTag("card_cover_menu_writings_panel").performClick()
        composeRule.onNodeWithText("Ubah Sampul").assertIsDisplayed()
        composeRule.onNodeWithTag("card_cover_remove_writings_panel").assertDoesNotExist()
    }

    @Test
    fun createScreen_bentoModesQuickSheetVoiceAndSchoolTagsWork() {
        var voiceTriggered = false
        var toggledTaskTitle: String? = null

        val sampleState = UniverseUiState(
            profile = UserProfileEntity(displayName = "Anzilll"),
            journals = listOf(
                JournalEntryEntity(
                    id = 10L,
                    title = "Langkah Pagi",
                    body = "Memulai hari dengan hati tenang.",
                    dateMillis = 1_733_900_000_000L,
                    mood = "Damai"
                ),
                JournalEntryEntity(
                    id = 11L,
                    title = "Langit Sore",
                    body = "Melihat awan ungu di atas kota.",
                    dateMillis = 1_733_950_000_000L,
                    mood = "Tenang"
                )
            ),
            todoTasks = listOf(
                TodoTaskEntity(id = 1L, title = "Beli buku catatan", isCompleted = false)
            )
        )

        composeRule.setContent {
            MyLittleUniverseTheme {
                CreateScreen(
                    state = sampleState,
                    onUploadPhoto = {},
                    onUploadVideo = {},
                    onWriteNote = {},
                    onWriteArticle = {},
                    onCreateJournal = {},
                    onAddCollection = {},
                    onCreateSketch = {},
                    onOpenSection = {},
                    onOpenProductivity = {},
                    onOpenBrowser = {},
                    onToggleTodo = { toggledTaskTitle = it.title },
                    onStartLunariVoice = { voiceTriggered = true }
                )
            }
        }

        // Primary Bento screen
        composeRule.onNodeWithText("Ruang Kreasi").assertIsDisplayed()
        composeRule.onNodeWithText("Beli buku catatan").performClick()
        assertEquals("Beli buku catatan", toggledTaskTitle)

        // Voice waveform card triggers Lunari voice call
        composeRule.onNodeWithTag("create_voice_waveform_card").performClick()
        assertTrue(voiceTriggered)

        // Inline contextual '+' action in scrollable Bento opens quick-create bottom sheet
        composeRule.onNodeWithTag("create_screen")
            .performScrollToNode(hasTestTag("create_floating_add_button"))
        composeRule.onNodeWithTag("create_floating_add_button").performClick()
        composeRule.onNodeWithTag("create_quick_action_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_create_journal").performClick()

        // Tap Thought card -> HorizontalPager Stacked Deck detail mode
        composeRule.onNodeWithTag("create_screen")
            .performScrollToNode(hasTestTag("create_thought_card"))
        composeRule.onNodeWithTag("create_thought_card").performClick()
        composeRule.onNodeWithTag("create_deck_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("create_deck_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("create_deck_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("1/2").assertIsDisplayed()
        composeRule.onNodeWithTag("create_deck_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2/2").assertIsDisplayed()
        composeRule.onNodeWithTag("create_deck_prev_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1/2").assertIsDisplayed()
        composeRule.onNodeWithTag("create_deck_back_button").performClick()

        // Tap 4-dot toggle -> Greeting Overview mode
        composeRule.onNodeWithTag("create_toggle_overview_button").performClick()
        composeRule.onNodeWithTag("create_overview_screen").assertIsDisplayed()
        composeRule.onNodeWithText("ANZILLL").assertIsDisplayed()
        composeRule.onNodeWithTag("create_toggle_bento_button").performClick()

        // Scrollable school action tags remain directly reachable
        composeRule.onNodeWithTag("create_screen")
            .performScrollToNode(hasTestTag("create_cornell_note"))
        composeRule.onNodeWithTag("create_cornell_note").assertIsDisplayed()

        composeRule.onNodeWithTag("create_screen")
            .performScrollToNode(hasTestTag("create_learning_archive"))
        composeRule.onNodeWithTag("create_learning_archive").assertIsDisplayed()
    }

    @Test
    fun notesDashboard_searchTabsInlineCreateAndGridMenuWork() {
        var createdInFolder: Long? = -999L
        val sampleNotes = listOf(
            WritingEntryEntity(
                id = 1L,
                type = WritingTypes.NOTE,
                title = "Catatan Astronomi",
                body = "Ringkasan tentang nebula dan galaksi biru.",
                category = "Sains",
                folderId = 1L,
                isPinned = true,
                updatedAt = 1_733_900_000_000L
            ),
            WritingEntryEntity(
                id = 2L,
                type = WritingTypes.NOTE,
                title = "Refleksi Malam",
                body = "Pikiran tenang sebelum tidur.",
                category = "Pribadi",
                folderId = null,
                isFavorite = true,
                updatedAt = 1_733_800_000_000L
            )
        )
        val sampleFolders = listOf(
            NoteFolderEntity(id = 1L, name = "Kuliah", colorHex = "#5B8FA8")
        )

        composeRule.setContent {
            MyLittleUniverseTheme {
                NotesDashboardScreen(
                    state = UniverseUiState(
                        notes = sampleNotes,
                        noteFolders = sampleFolders
                    ),
                    onBack = {},
                    onOpenReader = {},
                    onOpenEditor = { _, _ -> },
                    onCreateNoteInFolder = { folderId -> createdInFolder = folderId },
                    onToggleFavorite = {},
                    onTogglePin = {},
                    onToggleArchive = {},
                    onDuplicate = {},
                    onMoveToFolder = { _, _ -> },
                    onSoftDelete = {},
                    onRestore = {},
                    onPermanentDelete = {},
                    onSaveFolder = { _, _ -> },
                    onDeleteFolder = {},
                    onCopyCoverImageUri = { null },
                    onSaveCoverUpdate = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("notes_dashboard_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_dashboard_search").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_tab_all").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_tab_pinned").assertIsDisplayed()
        composeRule.onNodeWithTag("notes_tab_favorites").assertIsDisplayed()
        composeRule.onNodeWithTag("note_dashboard_card_1").assertIsDisplayed()
        composeRule.onNodeWithTag("note_dashboard_card_2").assertIsDisplayed()

        // Inline contextual create button works
        composeRule.onNodeWithTag("notes_dashboard_create_fab").performClick()
        assertNull(createdInFolder)

        // Filter tab narrows displayed cards
        composeRule.onNodeWithTag("notes_tab_favorites").performClick()
        composeRule.onNodeWithTag("note_dashboard_card_2").assertIsDisplayed()
        composeRule.onNodeWithTag("note_dashboard_card_1").assertDoesNotExist()
        composeRule.onNodeWithTag("notes_tab_all").performClick()

        // Search input narrows displayed cards
        composeRule.onNodeWithTag("notes_dashboard_search").performTextInput("Nebula")
        composeRule.onNodeWithTag("note_dashboard_card_1").assertIsDisplayed()
        composeRule.onNodeWithTag("note_dashboard_card_2").assertDoesNotExist()

        // Overflow menu opens cleanly on grid card
        composeRule.onNodeWithTag("note_card_menu_1").performClick()
        composeRule.onNodeWithText("Sunting").assertIsDisplayed()
    }

    @Test
    fun universeBottomBar_displaysCenteredCreateButton() {
        var selectedRoute = Routes.HOME
        composeRule.setContent {
            MyLittleUniverseTheme {
                UniverseBottomBar(
                    currentRoute = selectedRoute,
                    onNavigate = { selectedRoute = it }
                )
            }
        }

        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_library").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_create").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_explore").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_profile").assertIsDisplayed()

        val homeBounds = composeRule.onNodeWithTag("nav_home").fetchSemanticsNode().boundsInRoot
        val createBounds = composeRule.onNodeWithTag("nav_create").fetchSemanticsNode().boundsInRoot
        val profileBounds = composeRule.onNodeWithTag("nav_profile").fetchSemanticsNode().boundsInRoot
        val barCenterX = (homeBounds.left + profileBounds.right) / 2f
        val createCenterX = (createBounds.left + createBounds.right) / 2f
        assertTrue(kotlin.math.abs(barCenterX - createCenterX) < 4f)

        composeRule.onNodeWithTag("nav_create").performClick()
        assertEquals(Routes.CREATE, selectedRoute)
    }
}
