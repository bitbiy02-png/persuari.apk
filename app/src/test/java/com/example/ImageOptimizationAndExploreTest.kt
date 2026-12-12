package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.content.ExploreCatalog
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.ui.UniverseUiState
import com.example.ui.components.HomeCardCoverConfig
import com.example.ui.components.HomeCardCoverStore
import com.example.ui.components.SafeImageProcessor
import com.example.ui.screens.CreateThoughtDeckView
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.buildRandomizedSlidePhotoPairs
import com.example.ui.theme.MyLittleUniverseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class ImageOptimizationAndExploreTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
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
    fun safeImageProcessor_downsamplesLargeBitmapAndRejectsInvalidUriSafely() {
        val largeSrc = createSampleJpeg("huge_test.jpg", 3200, 2000, 0xFF1F4E78.toInt())
        val destFile = File(context.cacheDir, "compressed_out.jpg")
        if (destFile.exists()) destFile.delete()

        val result = SafeImageProcessor.downsampleAndCompressUri(
            context = context,
            sourceUri = Uri.fromFile(largeSrc),
            destinationFile = destFile,
            maxDimensionPx = 960,
            jpegQuality = 82
        )
        assertTrue(result.isSuccess)
        assertTrue(destFile.exists() && destFile.length() > 0L)

        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(destFile.absolutePath, opts)
        assertTrue(opts.outWidth in 1..960)
        assertTrue(opts.outHeight in 1..960)

        val badResult = SafeImageProcessor.downsampleAndCompressUri(
            context = context,
            sourceUri = Uri.fromFile(File(context.cacheDir, "does_not_exist_12345.jpg")),
            destinationFile = File(context.cacheDir, "should_not_exist.jpg"),
            maxDimensionPx = 720,
            jpegQuality = 80
        )
        assertTrue(badResult.isFailure)

        largeSrc.delete()
        destFile.delete()
    }

    @Test
    fun buildRandomizedSlidePhotoPairs_variesPairsAcrossSlidesAndHandlesEdgeCases() {
        assertEquals(listOf(emptyList<String>(), emptyList()), buildRandomizedSlidePhotoPairs(emptyList(), 2, 10L))
        assertEquals(listOf(listOf("a.jpg"), listOf("a.jpg")), buildRandomizedSlidePhotoPairs(listOf("a.jpg"), 2, 10L))

        val pool = listOf("p1.jpg", "p2.jpg", "p3.jpg", "p4.jpg", "p5.jpg")
        val pairs = buildRandomizedSlidePhotoPairs(pool, count = 6, seed = 42L)
        assertEquals(6, pairs.size)
        pairs.forEach { pair ->
            assertEquals(2, pair.size)
            assertNotEquals(pair[0], pair[1])
        }
        // Adjacent slides do not repeat the exact same pair
        for (i in 1 until pairs.size) {
            assertNotEquals(pairs[i - 1], pairs[i])
        }
        assertTrue(pairs.toSet().size >= 3)
    }

    @Test
    fun createThoughtDeckView_rendersAndShufflesArchivePhotosWithoutCrash() {
        val f1 = createSampleJpeg("deck_a.jpg", 320, 240, 0xFF336699.toInt())
        val f2 = createSampleJpeg("deck_b.jpg", 320, 240, 0xFF996633.toInt())
        val f3 = createSampleJpeg("deck_c.jpg", 320, 240, 0xFF339966.toInt())
        val now = System.currentTimeMillis()

        val uiState = UniverseUiState(
            journals = listOf(
                JournalEntryEntity(id = 1L, title = "Catatan Pagi", body = "Langit cerah hari ini.", dateMillis = now),
                JournalEntryEntity(id = 2L, title = "Refleksi Malam", body = "Bintang terlihat jelas.", dateMillis = now - 86_400_000L)
            ),
            photos = listOf(
                MediaItemEntity(id = 1L, type = MediaTypes.PHOTO, title = "A", filePath = f1.absolutePath),
                MediaItemEntity(id = 2L, type = MediaTypes.PHOTO, title = "B", filePath = f2.absolutePath),
                MediaItemEntity(id = 3L, type = MediaTypes.PHOTO, title = "C", filePath = f3.absolutePath)
            )
        )

        composeRule.setContent {
            MyLittleUniverseTheme {
                CreateThoughtDeckView(
                    state = uiState,
                    isDark = true,
                    onBack = {},
                    onCreateJournal = {},
                    onUploadPhoto = {},
                    onAddCollection = {},
                    onOpenJournalDetail = {},
                    onOpenArticleReader = {},
                    onOpenMediaDetail = {},
                    onOpenCollectionDetail = {},
                    onOpenNotesDashboard = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("create_deck_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("create_deck_shuffle_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("create_deck_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2/2").assertIsDisplayed()

        f1.delete()
        f2.delete()
        f3.delete()
    }

    @Test
    fun exploreScreen_displaysCosmosHeroThumbnailsAndBrowserSearch() {
        var openedTopicId: String? = null
        var openedBrowserQuery: String? = null

        composeRule.setContent {
            MyLittleUniverseTheme {
                ExploreScreen(
                    state = UniverseUiState(),
                    onOpenTopic = { openedTopicId = it },
                    onOpenJournal = {},
                    onOpenArticle = {},
                    onOpenBrowser = { openedBrowserQuery = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("explore_screen").assertIsDisplayed()
        composeRule.onAllNodesWithText("Enceladus").onFirst().assertIsDisplayed()
        composeRule.onNodeWithTag("explore_thumbnail_strip").assertIsDisplayed()

        // Tap Kepler-186 System thumbnail -> smoothly switches hero stage
        composeRule.onNodeWithTag("explore_thumb_cosmos_kepler_186").performClick()
        composeRule.mainClock.advanceTimeBy(800)
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Kepler-186 System").onFirst().assertIsDisplayed()

        // Tap detail CTA opens selected topic
        composeRule.onNodeWithTag("explore_read_detail_button").performClick()
        assertEquals("cosmos_kepler_186", openedTopicId)

        // Random discovery button displays spotlight
        composeRule.onNodeWithTag("random_discovery_button").performClick()
        composeRule.waitForIdle()

        // Search input + Web button
        composeRule.onNodeWithTag("explore_browser_input").performTextInput("J1407b")
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("J1407b").onFirst().assertIsDisplayed()
        composeRule.onNodeWithTag("explore_open_browser_button").performClick()
        assertEquals("J1407b", openedBrowserQuery)

        // Verify all cosmos catalog entries carry valid Wikimedia URLs
        assertTrue(ExploreCatalog.cosmosTopics.all { it.imageUrl.startsWith("https://") })
    }

    @Test
    fun homeScreen_withActiveCustomCoversInsideIntrinsicMinCards_rendersWithoutSubcomposeCrash() {
        val sampleCover = createSampleJpeg("home_cover_test.jpg", 640, 480, 0xFF1A4B7C.toInt())
        val config = HomeCardCoverConfig(
            imagePath = sampleCover.absolutePath,
            scale = 1.25f,
            offsetX = 0.08f,
            offsetY = -0.05f,
            overlayAlpha = 0.42f
        )
        try {
            // Regression: writing custom covers to cards inside IntrinsicSize.Min (writings_panel,
            // books_panel, school_hub, schedule_calendar) previously threw IllegalStateException
            // when HomeCardCoverBackgroundLayer / BoundedAsyncImage used BoxWithConstraints.
            listOf("hero_slide_0", "writings_panel", "books_panel", "school_hub", "schedule_calendar")
                .forEach { cardId ->
                    HomeCardCoverStore.saveCover(context, cardId, config)
                }

            composeRule.setContent {
                MyLittleUniverseTheme {
                    HomeScreen(
                        state = UniverseUiState(
                            journals = listOf(
                                JournalEntryEntity(
                                    id = 1L,
                                    title = "Catatan Senja",
                                    body = "Langit biru tenang.",
                                    dateMillis = System.currentTimeMillis()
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
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
            composeRule.onNodeWithText("Jurnal & Esai").assertIsDisplayed()
            composeRule.onNodeWithText("Pustaka & Buku").assertIsDisplayed()
            composeRule.onNodeWithTag("home_screen")
                .performScrollToNode(hasTestTag("home_school_hub_card"))
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("home_school_hub_card").assertIsDisplayed()
        } finally {
            HomeCardCoverStore.clearAll(context)
            sampleCover.delete()
        }
    }

    @Test
    fun exploreScreen_literaryThemeUsesLiteraryTopicsAndArtwork_andPagerShrinkIsSafe() {
        // Literary topics must NOT use starry cosmos art like Starry Night
        assertTrue(ExploreCatalog.literaryTopics.isNotEmpty())
        assertTrue(ExploreCatalog.literaryTopics.all { it.universe == "LITERARY" && it.imageUrl.startsWith("https://") })
        assertFalse(ExploreCatalog.literaryTopics.any { it.imageUrl.contains("Starry_Night", ignoreCase = true) })

        composeRule.setContent {
            MyLittleUniverseTheme {
                ExploreScreen(
                    state = UniverseUiState(),
                    onOpenTopic = {},
                    onOpenJournal = {},
                    onOpenArticle = {},
                    onOpenBrowser = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Switch to Sastra tab -> renders Literary catalog topics
        composeRule.onNodeWithTag("explore_filter_sastra").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Tetralogi Buru & Jejak Ingatan").onFirst().assertIsDisplayed()

        // Searching for a Cosmos topic ("J1407b") while on Sastra tab stays scoped to Sastra (shows empty browser fallback)
        composeRule.onNodeWithTag("explore_browser_input").performTextInput("J1407b")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Topik “J1407b” belum ada di katalog Sastra").assertIsDisplayed()

        // Switch to Kosmos tab, jump to page 2 (J1407b), then shrink search to single topic (Enceladus) -> no IndexOutOfBoundsException
        composeRule.onNodeWithTag("explore_filter_kosmos").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("explore_thumb_cosmos_j1407b").performClick()
        composeRule.mainClock.advanceTimeBy(700)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("explore_browser_input").performTextReplacement("Enceladus")
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Enceladus").onFirst().assertIsDisplayed()
    }
}
