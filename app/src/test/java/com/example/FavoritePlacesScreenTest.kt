package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.collections.PlaceMediaArchive
import com.example.data.collections.PlaceMediaItem
import com.example.data.local.CuratedItemEntity
import com.example.data.local.CuratedKinds
import com.example.ui.UniverseUiState
import com.example.ui.screens.FavoritePlacesScreen
import com.example.ui.screens.buildPlaceCityAlbums
import com.example.ui.theme.MyLittleUniverseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FavoritePlacesScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `buildPlaceCityAlbums groups places by city accurately`() {
        val places = listOf(
            CuratedItemEntity(id = 1, kind = CuratedKinds.PLACE, title = "Jalan Braga", creatorOrSubtitle = "Bandung"),
            CuratedItemEntity(id = 2, kind = CuratedKinds.PLACE, title = "Tebing Keraton", creatorOrSubtitle = "Bandung"),
            CuratedItemEntity(id = 3, kind = CuratedKinds.PLACE, title = "Pantai Kenjeran", creatorOrSubtitle = "Surabaya"),
            CuratedItemEntity(id = 4, kind = CuratedKinds.PLACE, title = "Sudut Tanpa Kota", creatorOrSubtitle = "")
        )
        val albums = buildPlaceCityAlbums(places)
        assertEquals(3, albums.size)
        assertEquals("Bandung", albums[0].cityName)
        assertEquals(2, albums[0].count)
        assertEquals("Lainnya", albums[1].cityName)
        assertEquals(1, albums[1].count)
        assertEquals("Surabaya", albums[2].cityName)
        assertEquals(1, albums[2].count)
    }

    @Test
    fun `PlaceMediaArchive serializes and parses multiple photos and videos in album order`() {
        val items = listOf(
            PlaceMediaItem(path = "/tmp/photo_1.jpg", isVideo = false),
            PlaceMediaItem(path = "/tmp/video_1.mp4", isVideo = true, thumbPath = "/tmp/thumb_1.jpg"),
            PlaceMediaItem(path = "/tmp/photo_2.jpg", isVideo = false),
            PlaceMediaItem(path = "/tmp/video_2.mp4", isVideo = true, thumbPath = "/tmp/thumb_2.jpg")
        )
        val serialized = PlaceMediaArchive.serialize(items)
        val entity = CuratedItemEntity(
            id = 10L,
            kind = CuratedKinds.PLACE,
            title = "Kawah Putih",
            creatorOrSubtitle = "Bandung",
            externalUrl = serialized,
            imagePath = PlaceMediaArchive.primaryCoverPath(items)
        )
        val parsed = PlaceMediaArchive.parse(entity)
        assertEquals(4, parsed.size)
        assertEquals("/tmp/photo_1.jpg", parsed[0].path)
        assertEquals(false, parsed[0].isVideo)
        assertEquals("/tmp/video_1.mp4", parsed[1].path)
        assertEquals(true, parsed[1].isVideo)
        assertEquals("/tmp/photo_2.jpg", parsed[2].path)
        assertEquals("/tmp/video_2.mp4", parsed[3].path)
        assertEquals("/tmp/photo_1.jpg", PlaceMediaArchive.primaryCoverPath(items))
    }

    @Test
    fun `FavoritePlacesScreen displays multi-media album count, filters by city, and opens composer`() {
        val f1 = File.createTempFile("braga_1", ".jpg").apply { deleteOnExit() }
        val f2 = File.createTempFile("braga_2", ".jpg").apply { deleteOnExit() }
        val v1 = File.createTempFile("braga_clip", ".mp4").apply { deleteOnExit() }
        val multiJson = PlaceMediaArchive.serialize(
            listOf(
                PlaceMediaItem(path = f1.absolutePath, isVideo = false),
                PlaceMediaItem(path = f2.absolutePath, isVideo = false),
                PlaceMediaItem(path = v1.absolutePath, isVideo = true)
            )
        )

        val state = UniverseUiState(
            curatedItems = listOf(
                CuratedItemEntity(
                    id = 1,
                    kind = CuratedKinds.PLACE,
                    title = "Jalan Braga Malam",
                    creatorOrSubtitle = "Bandung",
                    notes = "Hujan gerimis dan lampu kuning yang hangat.",
                    externalUrl = multiJson,
                    imagePath = f1.absolutePath,
                    statusOrTag = "Nostalgia",
                    isFavorite = true
                ),
                CuratedItemEntity(
                    id = 2,
                    kind = CuratedKinds.PLACE,
                    title = "Tunjungan Senja",
                    creatorOrSubtitle = "Surabaya",
                    notes = "Langkah santai setelah sore panjang.",
                    statusOrTag = "Tenang"
                )
            )
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                FavoritePlacesScreen(
                    state = state,
                    onSavePlaceMemory = { _, _, _, _, _, _, _, _, onDone -> onDone() },
                    onToggleFavorite = {},
                    onDeletePlace = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("favorite_places_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("city_album_card_bandung").assertIsDisplayed()
        composeTestRule.onNodeWithTag("city_album_card_surabaya").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 Foto • 1 Video").assertIsDisplayed()

        composeTestRule.onNodeWithTag("places_city_surabaya").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Tunjungan Senja").assertIsDisplayed()
        composeTestRule.onNodeWithTag("place_memory_card_1").assertDoesNotExist()

        composeTestRule.onNodeWithTag("places_add_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("place_pick_photo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("place_pick_video_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("place_city_input").performScrollTo().assertIsDisplayed()
    }
}
