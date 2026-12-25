package com.example

import android.content.Context
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.music.PersuariMusicController
import com.example.music.lyrics.AudioMetadataExtractor
import com.example.music.lyrics.FullscreenLyricsContent
import com.example.music.lyrics.LrcLibApiClient
import com.example.music.lyrics.LrcLibHttpTransport
import com.example.music.lyrics.LrcParser
import com.example.music.lyrics.PersuariLyricsRepository
import com.example.music.lyrics.TrackLyricsUiState
import com.example.ui.components.LiquidGlassAlbumCoverVisual
import com.example.ui.components.VinylCrateMusicScreen
import com.example.ui.theme.MyLittleUniverseTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class AutoLyricsAndMusicUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `LrcParser parses timestamps, multi-tags, offset, and tracks active line accurately`() {
        val rawLrc = """
            [ar:Olivia Rodrigo]
            [ti:dejavu]
            [offset:500]
            [00:05.00]Car rides to Malibu
            [00:10.50][00:30.00]Strawberry ice cream
            [00:15.250]Do you get deja vu
        """.trimIndent()

        val parsed = LrcParser.parse(rawLrc, "")
        assertTrue(parsed.isSynced)
        assertEquals(4, parsed.syncedLines.size)
        assertEquals(4_500L, parsed.syncedLines[0].timeMs)
        assertEquals("Car rides to Malibu", parsed.syncedLines[0].text)
        assertEquals(10_000L, parsed.syncedLines[1].timeMs)
        assertEquals(14_750L, parsed.syncedLines[2].timeMs)
        assertEquals(29_500L, parsed.syncedLines[3].timeMs)

        assertEquals(-1, LrcParser.findActiveLineIndex(parsed.syncedLines, 2_000L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.syncedLines, 5_000L))
        assertEquals(1, LrcParser.findActiveLineIndex(parsed.syncedLines, 11_000L))
        assertEquals(2, LrcParser.findActiveLineIndex(parsed.syncedLines, 20_000L))
        assertEquals(3, LrcParser.findActiveLineIndex(parsed.syncedLines, 31_000L))
    }

    @Test
    fun `AudioMetadataExtractor infers clean artist and title from local naming patterns`() {
        val entity = MediaItemEntity(
            id = 10L,
            type = MediaTypes.AUDIO,
            filePath = "/tmp/01 - Olivia Rodrigo - dejavu (Official Audio).mp3",
            title = "Olivia Rodrigo - dejavu (Lyrics)",
            description = "Arsip Musik Pribadi"
        )
        val resolved = AudioMetadataExtractor.extract(entity, durationHintMs = 215_000L)
        assertEquals("Olivia Rodrigo", resolved.artist)
        assertEquals("dejavu", resolved.title)
        assertEquals(215, resolved.durationSeconds)
    }

    @Test
    fun `PersuariLyricsRepository caches LRCLIB results offline and syncs collection without duplicates`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val cacheFile = File(context.filesDir, "test_lyrics_cache_${System.nanoTime()}.json")
            var callCount = 0
            val transport = LrcLibHttpTransport { url ->
                callCount++
                when {
                    url.contains("dejavu") && url.contains("/get") -> {
                        200 to """
                            {
                              "id": 101,
                              "trackName": "dejavu",
                              "artistName": "Olivia Rodrigo",
                              "albumName": "SOUR",
                              "duration": 215,
                              "instrumental": false,
                              "plainLyrics": "Car rides to Malibu\nStrawberry ice cream",
                              "syncedLyrics": "[00:05.00]Car rides to Malibu\n[00:10.00]Strawberry ice cream"
                            }
                        """.trimIndent()
                    }
                    url.contains("unknown") -> 404 to ""
                    else -> 404 to ""
                }
            }
            val apiClient = LrcLibApiClient(transport = transport, minIntervalMs = 0L)
            val repo = PersuariLyricsRepository(context, apiClient = apiClient, cacheFile = cacheFile)

            val trackFound = MediaItemEntity(
                id = 1L,
                type = MediaTypes.AUDIO,
                filePath = "/tmp/dejavu.mp3",
                title = "dejavu",
                description = "Olivia Rodrigo"
            )
            val trackMissing = MediaItemEntity(
                id = 2L,
                type = MediaTypes.AUDIO,
                filePath = "/tmp/unknown_melody.mp3",
                title = "unknown melody",
                description = "Anonim"
            )

            val firstFetch = repo.ensureLyricsForTrack(trackFound)
            assertTrue(firstFetch is TrackLyricsUiState.Available)
            val available = firstFetch as TrackLyricsUiState.Available
            assertTrue(available.parsed.isSynced)
            assertEquals(2, available.parsed.syncedLines.size)
            val callsAfterFirst = callCount

            // Second lookup uses offline cache with 0 additional HTTP requests
            val repoReloaded = PersuariLyricsRepository(context, apiClient = apiClient, cacheFile = cacheFile)
            val cachedState = repoReloaded.ensureLyricsForTrack(trackFound)
            assertTrue(cachedState is TrackLyricsUiState.Available)
            assertEquals(callsAfterFirst, callCount)

            // Collection sync processes uncached track, caches 404 as Unavailable
            val syncSummary = repoReloaded.syncCollectionSuspend(listOf(trackFound, trackMissing))
            assertEquals(2, syncSummary.completed)
            assertEquals(1, syncSummary.foundCount)
            assertTrue(repoReloaded.getStateForTrack(2L) is TrackLyricsUiState.Unavailable)
            val callsBeforeRepeatSync = callCount

            // Running collection sync again skips both cached found and fresh not-found entries
            repoReloaded.syncCollectionSuspend(listOf(trackFound, trackMissing))
            assertEquals(callsBeforeRepeatSync, callCount)

            cacheFile.delete()
        }
    }

    @Test
    fun `FullscreenLyricsContent renders synced lines and unavailable fallback text`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = PersuariMusicController(context)
        val track = MediaItemEntity(
            id = 5L,
            type = MediaTypes.AUDIO,
            filePath = "/tmp/dejavu.mp3",
            title = "dejavu",
            description = "Olivia Rodrigo"
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                FullscreenLyricsContent(
                    track = track,
                    lyricsState = TrackLyricsUiState.Unavailable(),
                    controller = controller,
                    accentColor = Color(0xFF4A3D8F),
                    onRetryFetch = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fullscreen_lyrics_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lyrics_unavailable_text").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lirik belum tersedia").assertIsDisplayed()
    }

    @Test
    fun `FullscreenLyricsContent displays synced lyric lines cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = PersuariMusicController(context)
        val track = MediaItemEntity(
            id = 6L,
            type = MediaTypes.AUDIO,
            filePath = "/tmp/dejavu.mp3",
            title = "dejavu",
            description = "Olivia Rodrigo"
        )
        val syncedRaw = "[00:05.00]Car rides to Malibu\n[00:10.00]Strawberry ice cream"
        val entry = com.example.music.lyrics.CachedTrackLyrics(
            trackId = 6L,
            trackSignature = "6|dejavu|olivia rodrigo|dejavu.mp3",
            queryTitle = "dejavu",
            queryArtist = "Olivia Rodrigo",
            syncedLyrics = syncedRaw
        )
        val availableState = TrackLyricsUiState.Available(
            entry = entry,
            parsed = LrcParser.parse(syncedRaw, "")
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                FullscreenLyricsContent(
                    track = track,
                    lyricsState = availableState,
                    controller = controller,
                    accentColor = Color(0xFF4A3D8F),
                    onRetryFetch = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fullscreen_lyrics_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullscreen_lyrics_liquid_glass_cover").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullscreen_synced_lyrics_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullscreen_lyrics_play_pause").assertIsDisplayed()
        composeTestRule.onNodeWithTag("fullscreen_lyrics_bottom_dock").assertDoesNotExist()
        composeTestRule.onNodeWithText("Car rides to Malibu").assertIsDisplayed()
        composeTestRule.onNodeWithText("Strawberry ice cream").assertIsDisplayed()
    }

    @Test
    fun `LiquidGlassAlbumCoverVisual renders specular glass bezel and responds to click`() {
        var clicked = false
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LiquidGlassAlbumCoverVisual(
                    coverPath = "",
                    title = "Glass Audio",
                    isPlaying = true,
                    onClick = { clicked = true },
                    modifier = Modifier.testTag("test_liquid_glass_item")
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_liquid_glass_item").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_liquid_glass_item").performClick()
        assertTrue(clicked)
    }

    @Test
    fun `VinylCrateMusicScreen exposes collection sync lyrics button cleanly without clutter`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = PersuariMusicController(context)
        val cacheFile = File(context.filesDir, "test_ui_lyrics_${System.nanoTime()}.json")
        val repo = PersuariLyricsRepository(
            context = context,
            apiClient = LrcLibApiClient(transport = { 404 to "" }, minIntervalMs = 0L),
            cacheFile = cacheFile
        )
        val track = MediaItemEntity(
            id = 9L,
            type = MediaTypes.AUDIO,
            filePath = "/tmp/dejavu.mp3",
            title = "dejavu",
            description = "Olivia Rodrigo"
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                VinylCrateMusicScreen(
                    tracks = listOf(track),
                    collections = emptyList(),
                    controller = controller,
                    filterFavoritesOnly = false,
                    onToggleFavoritesFilter = {},
                    onPlayOrToggleTrack = { _, _ -> },
                    onAddTrackClick = {},
                    onUpdateCover = {},
                    onReplaceAudio = {},
                    onEditTrack = {},
                    onToggleFavorite = {},
                    onDeleteTrack = {},
                    onBack = {},
                    lyricsRepositoryOverride = repo
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("music_sync_all_lyrics_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sampul").assertDoesNotExist()
        composeTestRule.onNodeWithText("Ganti Audio").assertDoesNotExist()
        cacheFile.delete()
    }

    @Test
    fun `Approach 1A reads sidecar lrc and ID3v2 USLT tags locally without HTTP calls`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val cacheFile = File(context.filesDir, "test_local_lyrics_${System.nanoTime()}.json")
            var httpCalls = 0
            val repo = PersuariLyricsRepository(
                context = context,
                apiClient = LrcLibApiClient(transport = { httpCalls++; 404 to "" }, minIntervalMs = 0L),
                cacheFile = cacheFile,
                aiLyricsGenerator = { _, _ -> null }
            )

            // 1. Sidecar .lrc next to MP3
            val dir = File(context.cacheDir, "lyrics_sidecar_test_${System.nanoTime()}").apply { mkdirs() }
            val mp3Sidecar = File(dir, "kini.mp3").apply { writeBytes(byteArrayOf(0x01, 0x02, 0x03)) }
            val lrcSidecar = File(dir, "kini.lrc").apply {
                writeText("[00:04.20]Lama kutunggu\n[00:08.50]Suara gemamu", Charsets.UTF_8)
            }
            val sidecarTrack = MediaItemEntity(
                id = 31L,
                type = MediaTypes.AUDIO,
                filePath = mp3Sidecar.absolutePath,
                title = "Kini",
                description = "Daun Jatuh"
            )
            val sidecarResult = repo.ensureLyricsForTrack(sidecarTrack)
            assertTrue(sidecarResult is TrackLyricsUiState.Available)
            assertEquals(2, (sidecarResult as TrackLyricsUiState.Available).parsed.syncedLines.size)
            assertEquals(0, httpCalls)

            // 2. Embedded ID3v2.3 USLT frame inside MP3 header
            val usltPayloadText = "Engkau datang di malam tenang\nBersama angin pagi"
            val textBytes = usltPayloadText.toByteArray(Charsets.UTF_8)
            // USLT: encoding(0x03 UTF-8) + lang("eng") + desc("\u0000") + lyrics
            val usltData = byteArrayOf(0x03, 'e'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte(), 0x00) + textBytes
            val frameHeader = byteArrayOf(
                'U'.code.toByte(), 'S'.code.toByte(), 'L'.code.toByte(), 'T'.code.toByte(),
                ((usltData.size shr 24) and 0xFF).toByte(),
                ((usltData.size shr 16) and 0xFF).toByte(),
                ((usltData.size shr 8) and 0xFF).toByte(),
                (usltData.size and 0xFF).toByte(),
                0x00, 0x00
            )
            val tagBody = frameHeader + usltData
            val tagLen = tagBody.size
            val id3Header = byteArrayOf(
                'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
                0x03, 0x00, 0x00,
                ((tagLen shr 21) and 0x7F).toByte(),
                ((tagLen shr 14) and 0x7F).toByte(),
                ((tagLen shr 7) and 0x7F).toByte(),
                (tagLen and 0x7F).toByte()
            )
            val mp3Uslt = File(dir, "embedded_uslt.mp3").apply { writeBytes(id3Header + tagBody) }
            val embeddedTrack = MediaItemEntity(
                id = 32L,
                type = MediaTypes.AUDIO,
                filePath = mp3Uslt.absolutePath,
                title = "Malam Tenang",
                description = "Artis Uji"
            )
            val embeddedResult = repo.ensureLyricsForTrack(embeddedTrack)
            assertTrue(embeddedResult is TrackLyricsUiState.Available)
            assertEquals(2, (embeddedResult as TrackLyricsUiState.Available).parsed.plainLines.size)
            assertEquals(0, httpCalls)

            lrcSidecar.delete()
            mp3Sidecar.delete()
            mp3Uslt.delete()
            dir.deleteRecursively()
            cacheFile.delete()
        }
    }

    @Test
    fun `LrcLibApiClient strips edition descriptors like stripped down and Approach 2 AI fallback rescues misses`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val cacheFile = File(context.filesDir, "test_ai_lyrics_${System.nanoTime()}.json")
            val requestedUrls = mutableListOf<String>()
            val transport = LrcLibHttpTransport { url ->
                requestedUrls.add(url)
                if (url.contains("track_name=kini&", ignoreCase = true) && !url.contains("stripped", ignoreCase = true)) {
                    200 to """
                        {
                          "id": 77,
                          "trackName": "Kini",
                          "artistName": "Daun Jatuh",
                          "duration": 213,
                          "instrumental": false,
                          "syncedLyrics": "[00:05.00]Kini ku sendiri",
                          "plainLyrics": "Kini ku sendiri"
                        }
                    """.trimIndent()
                } else {
                    404 to ""
                }
            }
            val repo = PersuariLyricsRepository(
                context = context,
                apiClient = LrcLibApiClient(transport = transport, minIntervalMs = 0L),
                cacheFile = cacheFile,
                aiLyricsGenerator = { _, meta ->
                    if (meta.title.contains("Gema", ignoreCase = true)) {
                        com.example.music.lyrics.LrcLibRecord(
                            trackName = meta.title,
                            artistName = meta.artist,
                            durationSeconds = 180,
                            syncedLyrics = "[00:03.00]Suara gema di ujung malam\n[00:09.00]Mengalun pelan"
                        )
                    } else null
                }
            )

            // Stripped-down edition descriptor falls back to "Kini" cleanly
            val strippedTrack = MediaItemEntity(
                id = 41L,
                type = MediaTypes.AUDIO,
                filePath = "/tmp/kini_stripped.mp3",
                title = "Kini (stripped down)",
                description = "Daun Jatuh"
            )
            val foundStripped = repo.ensureLyricsForTrack(strippedTrack, priority = true)
            assertTrue(foundStripped is TrackLyricsUiState.Available)
            assertTrue(requestedUrls.any { it.contains("track_name=kini&", ignoreCase = true) })

            // LRCLIB miss invokes Approach 2 AI audio transcription fallback
            val rareTrack = MediaItemEntity(
                id = 42L,
                type = MediaTypes.AUDIO,
                filePath = "/tmp/gema_malam.mp3",
                title = "Gema Malam",
                description = "Independen"
            )
            val aiResult = repo.ensureLyricsForTrack(rareTrack, priority = true, allowAiFallback = true)
            assertTrue(aiResult is TrackLyricsUiState.Available)
            assertTrue((aiResult as TrackLyricsUiState.Available).parsed.isSynced)
            assertTrue(aiResult.entry.sourceLabel.contains("Analisis Audio AI"))

            // AI JSON parser rejects empty and handles instrumental + synced clamping
            val meta = AudioMetadataExtractor.extract(rareTrack, durationHintMs = 120_000L)
            val parsedJson = com.example.music.lyrics.AudioLyricsAiGenerator.parseAiLyricsJson(
                """{"instrumental":false,"synced_lrc":"[00:04.50]Suara pelan\n[05:00.00]Lewat batas durasi","plain_lyrics":"Suara pelan"}""",
                meta
            )
            assertEquals("[00:04.50]Suara pelan", parsedJson?.syncedLyrics)

            cacheFile.delete()
        }
    }
}
