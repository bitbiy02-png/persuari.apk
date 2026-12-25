package com.example

import android.content.Context
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ai.LiveCallAudioEngine
import com.example.ai.LunariLiveCallRepository
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.music.PersuariMusicController
import com.example.ui.components.VinylCrateMusicScreen
import com.example.ui.theme.MyLittleUniverseTheme
import kotlinx.coroutines.channels.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MusicCrateAndLiveCallFixTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `music archive pins header above cards and allows direct play on top and bottom cards`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = PersuariMusicController(context)
        val now = 1_750_000_000_000L
        val tracks = (1..6).map { idx ->
            MediaItemEntity(
                id = idx.toLong(),
                type = MediaTypes.AUDIO,
                filePath = "/tmp/track_$idx.mp3",
                title = "Lagu Uji $idx",
                description = "Artis $idx",
                createdAt = now - (idx * 10_000L)
            )
        }

        val playedIds = mutableListOf<Long>()

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                VinylCrateMusicScreen(
                    tracks = tracks,
                    collections = emptyList(),
                    controller = controller,
                    filterFavoritesOnly = false,
                    onToggleFavoritesFilter = {},
                    onPlayOrToggleTrack = { picked, _ ->
                        playedIds.add(picked.id)
                    },
                    onAddTrackClick = {},
                    onUpdateCover = {},
                    onReplaceAudio = {},
                    onEditTrack = {},
                    onToggleFavorite = {},
                    onDeleteTrack = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1) Header and sort bar sit strictly above the scrollable deck (no overlapping cards behind buttons)
        val headerBounds = composeTestRule.onNodeWithTag("music_archive_header")
            .fetchSemanticsNode().boundsInRoot
        val listBounds = composeTestRule.onNodeWithTag("music_archive_list")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected header (${headerBounds.bottom}) to sit strictly above list (${listBounds.top})",
            headerBounds.bottom <= listBounds.top + 1f
        )

        // 2) Topmost card (#1) can be played directly via its always-visible play button
        composeTestRule.onNodeWithTag("music_play_button_1", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(1L), playedIds)

        // 3) Scroll down to the bottommost card (#6) — header remains above deck and card #6 plays directly
        composeTestRule.onNodeWithTag("music_archive_list")
            .performScrollToNode(hasTestTag("music_card_6"))
        composeTestRule.waitForIdle()

        val headerBoundsAfterScroll = composeTestRule.onNodeWithTag("music_archive_header")
            .fetchSemanticsNode().boundsInRoot
        val card6Bounds = composeTestRule.onNodeWithTag("music_card_6")
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected scrolled bottom card (${card6Bounds.top}) to stay below pinned header (${headerBoundsAfterScroll.bottom})",
            card6Bounds.top >= headerBoundsAfterScroll.bottom - 1f
        )

        composeTestRule.onNodeWithTag("music_play_button_6", useUnmergedTree = true)
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(1L, 6L), playedIds)
    }

    @OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)
    @Test
    fun `live call audio engine uses non-dropping queue and generous jitter prebuffer`() {
        assertEquals(Channel.UNLIMITED, LiveCallAudioEngine.OUTPUT_QUEUE_CAPACITY)
        assertTrue(LiveCallAudioEngine.OUTPUT_TRACK_BUFFER_MIN_BYTES >= 16_384)
        assertTrue(LiveCallAudioEngine.INITIAL_PREBUFFER_BYTES >= 4_000)
        assertTrue(LiveCallAudioEngine.OUTPUT_IDLE_DEBOUNCE_MS >= 300L)

        val repo = LunariLiveCallRepository()
        val liveConfig = repo.buildLiveGenerationConfig()
        assertTrue(liveConfig.toString().isNotEmpty())
    }
}
