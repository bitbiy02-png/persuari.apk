package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.unit.dp
import com.example.ai.AiAssistantUiState
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.data.local.UserProfileEntity
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.ui.UniverseUiState
import com.example.ui.collections.OceanProfileContent
import com.example.ui.components.HomeCardCoverConfig
import com.example.ui.components.HomeCardCoverStore
import com.example.ui.components.SafeImageProcessor
import com.example.ui.navigation.LibrarySections
import com.example.ui.screens.AiCompanionFloatingOverlay
import com.example.ui.screens.ArticleReaderScreen
import com.example.ui.screens.JournalDetailScreen
import com.example.ui.screens.JournalEditorScreen
import com.example.ui.screens.LibrarySectionScreen
import com.example.ui.screens.SpatialWritingGalleryScreen
import com.example.ui.screens.WritingEditorScreen
import com.example.ui.theme.MyLittleUniverseTheme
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MediaRackAndImageFixTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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

    private fun createSampleJpeg(name: String, width: Int, height: Int, color: Int): File {
        val file = File(context.cacheDir, name)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(color)
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        bmp.recycle()
        return file
    }

    @Test
    fun `SafeImageProcessor stages downsamples and emits informative errors for corrupt or missing files`() {
        val validSrc = createSampleJpeg("rack_cover_src.jpg", 2200, 1400, 0xFF154E70.toInt())
        val validDest = File(context.cacheDir, "rack_cover_dest.jpg")
        if (validDest.exists()) validDest.delete()

        val okResult = SafeImageProcessor.downsampleAndCompressUri(
            context = context,
            sourceUri = Uri.fromFile(validSrc),
            destinationFile = validDest,
            maxDimensionPx = 960,
            jpegQuality = 84
        )
        assertTrue(okResult.isSuccess)
        assertTrue(validDest.exists() && validDest.length() > 0L)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(validDest.absolutePath, bounds)
        assertTrue(bounds.outWidth in 1..960)
        assertTrue(bounds.outHeight in 1..960)

        // Missing file produces specific Indonesian diagnostic error
        val missingResult = SafeImageProcessor.downsampleAndCompressUri(
            context = context,
            sourceUri = Uri.fromFile(File(context.cacheDir, "nonexistent_cover_file.jpg")),
            destinationFile = File(context.cacheDir, "should_not_create_1.jpg")
        )
        assertTrue(missingResult.isFailure)
        val missingMsg = SafeImageProcessor.describeError(missingResult.exceptionOrNull()!!)
        assertTrue(
            "Expected specific missing-file message, got: $missingMsg",
            missingMsg.contains("tidak ditemukan", ignoreCase = true) ||
                missingMsg.contains("tidak dapat dibuka", ignoreCase = true)
        )

        // Empty 0-byte file produces specific empty-file diagnostic error
        val emptySrc = File(context.cacheDir, "empty_cover.jpg").apply {
            writeBytes(ByteArray(0))
        }
        val emptyResult = SafeImageProcessor.downsampleAndCompressUri(
            context = context,
            sourceUri = Uri.fromFile(emptySrc),
            destinationFile = File(context.cacheDir, "should_not_create_2.jpg")
        )
        assertTrue(emptyResult.isFailure)
        val emptyMsg = SafeImageProcessor.describeError(emptyResult.exceptionOrNull()!!)
        assertTrue(
            "Expected specific empty-file message, got: $emptyMsg",
            emptyMsg.contains("kosong", ignoreCase = true)
        )

        // Verify describeError emits clear localized Indonesian messages for every failure class
        assertTrue(
            SafeImageProcessor.describeError(SecurityException("denied"))
                .contains("Izin akses gambar ditolak", ignoreCase = true)
        )
        assertTrue(
            SafeImageProcessor.describeError(java.io.FileNotFoundException("missing"))
                .contains("tidak ditemukan", ignoreCase = true)
        )
        assertTrue(
            SafeImageProcessor.describeError(OutOfMemoryError("oom"))
                .contains("Memori perangkat penuh", ignoreCase = true)
        )
        assertTrue(
            SafeImageProcessor.describeError(IllegalStateException("Bitmap decode error"))
                .contains("Format gambar tidak didukung", ignoreCase = true)
        )

        validSrc.delete()
        validDest.delete()
        emptySrc.delete()
    }

    @Test
    fun `HomeCardCoverStore stages commits saves and reloads cover persistently while cleaning temp file`() {
        val src = createSampleJpeg("home_cover_stage_src.jpg", 1600, 1000, 0xFF1F6E8C.toInt())

        val stagedPath = HomeCardCoverStore.stagePickedCoverImage(
            context = context,
            sourceUri = Uri.fromFile(src),
            maxDimensionPx = 900
        ).getOrThrow()
        val stagedFile = File(stagedPath)
        assertTrue(stagedFile.exists() && stagedFile.length() > 0L)
        assertTrue(stagedFile.name.startsWith(".staged_cover_"))

        val committedPath = HomeCardCoverStore.commitStagedCoverFile(
            context = context,
            stagedPath = stagedPath,
            cardId = "home_jurnal"
        ).getOrThrow()
        val committedFile = File(committedPath)
        assertTrue(committedFile.exists() && committedFile.length() > 0L)
        assertFalse(stagedFile.exists())

        HomeCardCoverStore.saveCover(
            context = context,
            cardId = "home_jurnal",
            config = HomeCardCoverConfig(
                imagePath = committedPath,
                scale = 1.45f,
                offsetX = 0.12f,
                offsetY = -0.08f,
                overlayAlpha = 0.52f
            )
        )

        val reloaded = HomeCardCoverStore.loadAll(context)
        val savedCfg = reloaded["home_jurnal"]
        assertNotNull(savedCfg)
        assertEquals(committedPath, savedCfg?.imagePath)
        assertEquals(1.45f, savedCfg?.scale ?: 0f, 0.01f)
        assertEquals(0.52f, savedCfg?.overlayAlpha ?: 0f, 0.01f)

        // Extra cleanup call for staged leftovers
        val leftover = HomeCardCoverStore.stagePickedCoverImage(
            context = context,
            sourceUri = Uri.fromFile(src)
        ).getOrThrow()
        assertTrue(File(leftover).exists())
        HomeCardCoverStore.cleanupStagedCover(context, leftover)
        assertFalse(File(leftover).exists())

        src.delete()
    }

    @Test
    fun `LibrarySectionScreen renders Music archive list without 3D rack`() {
        val musicItem = MediaItemEntity(
            id = 30L,
            type = MediaTypes.AUDIO,
            filePath = "",
            title = "Nocturne Laut",
            description = "Lunari Ensemble"
        )
        val uiState = UniverseUiState(audioItems = listOf(musicItem))

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LibrarySectionScreen(
                    section = LibrarySections.MUSIC,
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
        composeTestRule.onNodeWithTag("music_archive_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_card_30").assertIsDisplayed()
        composeTestRule.onNodeWithText("Nocturne Laut").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_sort_tab_recent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("music_sort_tab_alphabetical").performClick()
        composeTestRule.onNodeWithTag("music_favorites_filter_button").performClick()
        composeTestRule.onNodeWithTag("music_favorites_filter_button").performClick()
        composeTestRule.onNodeWithTag("music_sort_direction_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("music_card_30").assertIsDisplayed()
    }

    @Test
    fun `OceanProfileContent plays favorite music directly without navigating to archive`() {
        val favTrack = MediaItemEntity(
            id = 77L,
            type = MediaTypes.AUDIO,
            title = "Ombak Malam",
            filePath = "/tmp/ombak.mp3",
            thumbnailPath = "",
            description = "Senja Studio",
            isFavorite = true
        )
        val uiState = UniverseUiState(audioItems = listOf(favTrack))
        var navigatedSection: String? = null
        var toggledTrackId: Long? = null

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                OceanProfileContent(
                    state = uiState,
                    onEditProfile = {},
                    onOpenPersonalization = {},
                    onOpenMenu = {},
                    onOpenCreate = {},
                    onOpenLibrarySection = { navigatedSection = it },
                    onOpenMediaDetail = {},
                    onOpenCollectionDetail = {},
                    onOpenJournalDetail = {},
                    onOpenArticleReader = {},
                    onOpenSpatialGallery = {},
                    onOpenThemeStudio = {},
                    onOpenLunariStudio = {},
                    onOpenWidgetsHub = {},
                    onOpenMoviesCatalog = {},
                    onOpenMovieDetail = {},
                    onOpenMovieDiary = {},
                    onOpenCollectionsHub = {},
                    currentPlayingTrackId = favTrack.id,
                    isMusicPlaying = true,
                    currentPlayingTitle = favTrack.title,
                    currentPlayingArtist = favTrack.description,
                    onToggleProfileMusic = { toggledTrackId = it.id }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Ombak Malam").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_music_play_button").performClick()
        composeTestRule.waitForIdle()

        assertEquals(77L, toggledTrackId)
        assertEquals(null, navigatedSection)
    }

    @Test
    fun `OceanProfileContent shows Arsip Foto shelf below Movies shelf and opens photo or archive`() {
        val photo = MediaItemEntity(
            id = 55L,
            type = MediaTypes.PHOTO,
            title = "Senja Dermaga",
            filePath = "/tmp/senja.jpg",
            thumbnailPath = ""
        )
        val uiState = UniverseUiState(photos = listOf(photo))
        var openedPhotoId: Long? = null
        var openedSection: String? = null

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                OceanProfileContent(
                    state = uiState,
                    onEditProfile = {},
                    onOpenPersonalization = {},
                    onOpenMenu = {},
                    onOpenCreate = {},
                    onOpenLibrarySection = { openedSection = it },
                    onOpenMediaDetail = { openedPhotoId = it },
                    onOpenCollectionDetail = {},
                    onOpenJournalDetail = {},
                    onOpenArticleReader = {},
                    onOpenSpatialGallery = {},
                    onOpenThemeStudio = {},
                    onOpenLunariStudio = {},
                    onOpenWidgetsHub = {},
                    onOpenMoviesCatalog = {},
                    onOpenMovieDetail = {},
                    onOpenMovieDiary = {},
                    onOpenCollectionsHub = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen")
            .performScrollToNode(hasTestTag("profile_photos_shelf_card"))
        composeTestRule.onNodeWithTag("profile_photos_shelf_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Arsip Foto").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_photo_shelf_item_55").performClick()
        assertEquals(55L, openedPhotoId)

        composeTestRule.onNodeWithTag("profile_photos_shelf_manage_button").performClick()
        assertEquals(LibrarySections.PHOTOS, openedSection)
    }

    @Test
    fun `AiCompanionFloatingOverlay shows discreet mini bubble to restore Lunari when hidden`() {
        var shown = false
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                AiCompanionFloatingOverlay(
                    state = AiAssistantUiState(
                        isOpen = false,
                        isFloatingBubbleHidden = true
                    ),
                    bottomInsetOffset = 88.dp,
                    onOpenAssistant = {},
                    onCloseAssistant = {},
                    onMinimizeAssistant = {},
                    onToggleFloatingMinimized = {},
                    onTogglePopupExpanded = {},
                    onInputDraftChange = {},
                    onSendMessage = {},
                    onRetryLastPrompt = {},
                    onClearConversation = {},
                    onMicClick = {},
                    onMicPermissionDenied = {},
                    onToggleAutoSpeak = {},
                    onTtsPlayPause = {},
                    onTtsStop = {},
                    onToggleLanguage = {},
                    onConfirmPendingAction = {},
                    onCancelPendingAction = {},
                    onDismissMicError = {},
                    onShowBubble = { shown = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        assertTrue(composeTestRule.onAllNodesWithTag("ai_floating_mascot_btn").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("ai_floating_restore_btn").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("ai_floating_hidden_mini_bubble").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_floating_show_chip").assertIsDisplayed().performClick()
        assertTrue(shown)
    }

    @Test
    fun `SpatialWritingGalleryScreen renders clean header without redundant left action rail`() {
        val sampleJournal = JournalEntryEntity(
            id = 11L,
            title = "Senja di Dermaga",
            body = "Angin laut tenang.",
            dateMillis = 1_734_000_000_000L
        )
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                SpatialWritingGalleryScreen(
                    initialSection = LibrarySections.JOURNAL,
                    state = UniverseUiState(journals = listOf(sampleJournal)),
                    onOpenJournalEditor = {},
                    onOpenJournalDetail = {},
                    onToggleJournalFavorite = {},
                    onDeleteJournal = {},
                    onOpenWritingEditor = { _, _ -> },
                    onOpenArticleReader = {},
                    onToggleWritingFavorite = {},
                    onDeleteWriting = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("spatial_gallery_back").assertIsDisplayed()
        composeTestRule.onNodeWithTag("spatial_gallery_search_toggle").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("spatial_rail_edit").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `WritingEditorScreen opens new EditorialWritingStudioScreen for notes without freeform canvas`() {
        var savedTitle: String? = null
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                WritingEditorScreen(
                    writingType = WritingTypes.NOTE,
                    existingEntry = null,
                    onSave = { _, _, title, _, _, _, _, _ -> savedTitle = title },
                    onDelete = null,
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("editorial_writing_studio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_bottom_toolbar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toolbar_bold_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toolbar_italic_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_highlighter_button").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("freeform_canvas_viewport").fetchSemanticsNodes().isEmpty())

        composeTestRule.onNodeWithTag("save_writing_button").performClick()
        assertEquals("", savedTitle)
    }

    @Test
    fun `JournalEditorScreen uses dedicated EditorialWritingStudioScreen`() {
        var saved = false
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                JournalEditorScreen(
                    existingEntry = null,
                    onSave = { _, _, _, _, _, _, _ -> saved = true },
                    onDelete = null,
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("editorial_writing_studio").assertIsDisplayed()
        composeTestRule.onNodeWithTag("studio_bottom_toolbar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_journal_button").performClick()
        assertTrue(saved)
    }

    @Test
    fun `JournalDetailScreen renders unified card-free EditorialReaderScreen`() {
        val sampleJournal = JournalEntryEntity(
            id = 42L,
            title = "Malam yang Tenang",
            body = "Menulis tanpa gangguan kartu terasa jauh lebih lega.",
            mood = "Tenang",
            dateMillis = 1_734_000_000_000L
        )
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                JournalDetailScreen(
                    entry = sampleJournal,
                    onEdit = {},
                    onToggleFavorite = {},
                    onDelete = {},
                    onBack = {},
                    authorName = "Raka"
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("editorial_reader_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reader_listen_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reader_floating_action_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_journal_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("delete_journal_detail_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Malam yang Tenang").assertIsDisplayed()
    }

    @Test
    fun `ArticleReaderScreen renders unified card-free EditorialReaderScreen for notes and essays`() {
        val sampleEssay = WritingEntryEntity(
            id = 99L,
            type = WritingTypes.ARTICLE,
            title = "Teknik Menulis Kalimat",
            subtitle = "Sudut pandang sastra hingga filsafat.",
            body = "Paragraf pembuka yang bersih tanpa kotak pembatas.",
            category = "Esai",
            updatedAt = 1_734_000_000_000L
        )
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                ArticleReaderScreen(
                    article = sampleEssay,
                    profile = UserProfileEntity(displayName = "Musli"),
                    onMarkViewed = {},
                    onEdit = {},
                    onToggleFavorite = {},
                    onDelete = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("editorial_reader_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reader_listen_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reader_floating_action_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("Teknik Menulis Kalimat").assertIsDisplayed()
        composeTestRule.onNodeWithText("Musli").assertIsDisplayed()
    }
}
