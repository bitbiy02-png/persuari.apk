package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.ui.components.AdaptivePhotoArchiveCard
import com.example.ui.components.MediaOrientation
import com.example.ui.components.StackedVideoArchiveSlide
import com.example.ui.components.classifyMediaOrientation
import com.example.ui.components.formatMediaDuration
import com.example.ui.theme.MyLittleUniverseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaArchiveRedesignTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `classifyMediaOrientation and formatMediaDuration classify landscape portrait square accurately`() {
        assertEquals(MediaOrientation.LANDSCAPE, classifyMediaOrientation(1920, 1080))
        assertEquals(MediaOrientation.PORTRAIT, classifyMediaOrientation(1080, 1920))
        assertEquals(MediaOrientation.SQUARE, classifyMediaOrientation(1080, 1080))

        assertEquals("00:00", formatMediaDuration(0L))
        assertEquals("01:25", formatMediaDuration(85_000L))
        assertEquals("1:01:05", formatMediaDuration(3_665_000L))
    }

    @Test
    fun `StackedVideoArchiveSlide places video controls above strictly ordered metadata`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempVideo = File(context.cacheDir, "test_archive_video.mp4").apply {
            writeBytes(byteArrayOf(0x00, 0x01, 0x02))
        }

        val item = MediaItemEntity(
            id = 10L,
            type = MediaTypes.VIDEO,
            title = "Senja di Dermaga",
            description = "Ombak tenang menjelang matahari terbenam.",
            filePath = tempVideo.absolutePath,
            createdAt = 1730000000000L,
            isFavorite = true
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                StackedVideoArchiveSlide(
                    item = item,
                    pageNumber = 2,
                    totalPages = 5,
                    collectionName = "Perjalanan Laut",
                    isActivePage = true,
                    onToggleFavorite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("video_play_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_mute_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_fullscreen_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_date_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_title_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_description_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_category_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_favorite_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_duration_label").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_slide_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 / 5").assertIsDisplayed()

        // Verify stacked vertical order: Video controls above Date -> Title -> Description -> Category -> Duration/Slide
        val playY = composeTestRule.onNodeWithTag("video_play_button").fetchSemanticsNode().boundsInRoot.bottom
        val dateY = composeTestRule.onNodeWithTag("video_date_label").fetchSemanticsNode().boundsInRoot.top
        val titleY = composeTestRule.onNodeWithTag("video_title_label").fetchSemanticsNode().boundsInRoot.top
        val descY = composeTestRule.onNodeWithTag("video_description_label").fetchSemanticsNode().boundsInRoot.top
        val catY = composeTestRule.onNodeWithTag("video_category_label").fetchSemanticsNode().boundsInRoot.top
        val slideY = composeTestRule.onNodeWithTag("video_slide_indicator").fetchSemanticsNode().boundsInRoot.top

        assertTrue(playY < dateY)
        assertTrue(dateY < titleY)
        assertTrue(titleY < descY)
        assertTrue(descY < catY)
        assertTrue(catY < slideY)
    }

    @Test
    fun `AdaptivePhotoArchiveCard renders landscape layout for horizontal photos`() {
        val photo = MediaItemEntity(
            id = 21L,
            type = MediaTypes.PHOTO,
            title = "Panorama Pantai",
            description = "Pemandangan horizon yang luas.",
            filePath = "",
            createdAt = 1730000000000L
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                AdaptivePhotoArchiveCard(
                    item = photo,
                    orientation = MediaOrientation.LANDSCAPE,
                    aspectRatio = 16f / 9f,
                    pageNumber = 1,
                    totalPages = 3,
                    collectionName = "Galeri Alam",
                    onImageClick = {},
                    onToggleFavorite = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("photo_landscape_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Panorama Pantai").assertIsDisplayed()
        composeTestRule.onNodeWithText("1 / 3").assertIsDisplayed()
    }
}
