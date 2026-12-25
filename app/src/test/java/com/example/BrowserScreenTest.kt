package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.collections.BrowserShortcutsStore
import com.example.ui.screens.KnowledgeBrowserScreen
import com.example.ui.screens.detectFileTypeFromMagicBytes
import com.example.ui.screens.extractFileNameFromContentDisposition
import com.example.ui.screens.inferMimeTypeFromFileName
import com.example.ui.screens.isDirectDownloadableFileUrl
import com.example.ui.screens.isGoogleAuthUrl
import com.example.ui.screens.isPinterestUrl
import com.example.ui.screens.parseBase64DataUrl
import com.example.ui.screens.resolveBrowserInputToUrl
import com.example.ui.screens.sanitizeDownloadFileName
import com.example.ui.theme.MyLittleUniverseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class BrowserScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun resolveBrowserInputToUrl_handlesBlankDomainsHttpsAndSearch() {
        assertEquals("https://id.wikipedia.org", resolveBrowserInputToUrl("   "))
        assertEquals("https://kompas.com", resolveBrowserInputToUrl("kompas.com"))
        assertEquals("https://archive.org/details", resolveBrowserInputToUrl("https://archive.org/details"))
        val searchUrl = resolveBrowserInputToUrl("filsafat stoikisme")
        assertTrue(searchUrl.startsWith("https://www.google.com/search?q="))
        assertTrue(searchUrl.contains("stoikisme"))
    }

    @Test
    fun sanitizeDownloadFileName_andParseBase64DataUrl_workForBinaryAndTextPayloads() {
        val cleaned = sanitizeDownloadFileName("laporan:2026?.pdf", mimeType = "application/pdf")
        assertEquals("laporan_2026_.pdf", cleaned)

        val fallbackName = sanitizeDownloadFileName("downloadfile.bin", fallbackPrefix = "persuari_doc", mimeType = "application/pdf")
        assertTrue(fallbackName.startsWith("persuari_doc_"))
        assertTrue(fallbackName.endsWith(".pdf"))

        val dottedVideoName = sanitizeDownloadFileName("snaptik_7722133074980474118_v3.0", mimeType = "video/mp4")
        assertEquals("snaptik_7722133074980474118_v3.0.mp4", dottedVideoName)

        val bogusHtmlSuffix = sanitizeDownloadFileName("html_.html", fallbackPrefix = "persuari_media", mimeType = "audio/mpeg")
        assertTrue(bogusHtmlSuffix.startsWith("persuari_media_"))
        assertTrue(bogusHtmlSuffix.endsWith(".mp3"))

        val htmlHead = "<!DOCTYPE html><html><body>Wait</body></html>".toByteArray()
        assertEquals("text/html", detectFileTypeFromMagicBytes(htmlHead, htmlHead.size)?.mimeType)

        val mp4Head = byteArrayOf(0, 0, 0, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'm'.code.toByte(), 'p'.code.toByte(), '4'.code.toByte(), '2'.code.toByte())
        assertEquals("mp4", detectFileTypeFromMagicBytes(mp4Head, mp4Head.size)?.extension)
        assertEquals("video/mp4", detectFileTypeFromMagicBytes(mp4Head, mp4Head.size)?.mimeType)

        val mp3Head = byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0)
        assertEquals("mp3", detectFileTypeFromMagicBytes(mp3Head, mp3Head.size)?.extension)
        assertEquals("audio/mpeg", inferMimeTypeFromFileName("track.mp3", "application/octet-stream"))

        val base64Sample = "data:text/plain;base64,SGVsbG8gUGVyc3Vhcml="
        val parsedBase64 = parseBase64DataUrl(base64Sample)
        assertNotNull(parsedBase64)
        assertEquals("text/plain", parsedBase64?.mimeType)
        assertEquals("Hello Persuari", parsedBase64?.bytes?.decodeToString())

        val plainSample = "data:text/plain;charset=utf-8,Halo%20Dunia"
        val parsedPlain = parseBase64DataUrl(plainSample)
        assertNotNull(parsedPlain)
        assertEquals("Halo Dunia", parsedPlain?.bytes?.decodeToString())

        assertNull(parseBase64DataUrl("https://example.com/file.pdf"))
    }

    @Test
    fun urlDetectors_identifyMp3DownloadsContentDispositionPinterestAndGoogleAuthAccurately() {
        assertTrue(isDirectDownloadableFileUrl("https://cdn.example.com/track.mp3"))
        assertTrue(isDirectDownloadableFileUrl("https://cdn.example.com/track.mp3?token=abc&dl=1"))
        assertTrue(isDirectDownloadableFileUrl("https://cdn.example.com/get?id=99&download=1"))
        assertTrue(isDirectDownloadableFileUrl("blob:https://example.com/123-456"))
        assertFalse(isDirectDownloadableFileUrl("https://m.youtube.com/watch?v=dQw4w9WgXcQ"))

        assertEquals(
            "lagu favorit.mp3",
            extractFileNameFromContentDisposition("attachment; filename=\"lagu favorit.mp3\"")
        )
        assertEquals(
            "musik malam.mp3",
            extractFileNameFromContentDisposition("attachment; filename*=UTF-8''musik%20malam.mp3")
        )

        assertTrue(isPinterestUrl("https://www.pinterest.com/explore/"))
        assertTrue(isPinterestUrl("https://pin.it/xyz"))
        assertFalse(isPinterestUrl("https://en.wikipedia.org"))

        assertTrue(isGoogleAuthUrl("https://accounts.google.com/signin"))
        assertFalse(isGoogleAuthUrl("https://id.wikipedia.org"))
    }

    @Test
    fun knowledgeBrowserScreen_rendersSlimTopBarAndFloatingBottomDockAndCustomShortcutFlow() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                KnowledgeBrowserScreen(
                    initialUrl = "https://id.wikipedia.org",
                    bookmarks = emptyList(),
                    onSaveBookmark = { _, _, _, _ -> },
                    onToggleBookmarkFavorite = {},
                    onDeleteBookmark = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("knowledge_browser_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_address_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_open_chrome_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_shortcuts_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_floating_bottom_dock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_downloads_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_bookmark_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_open_web_clips_archive").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_save_note_button").assertIsDisplayed()

        // Downloads & Chrome integration sheet opens cleanly
        composeTestRule.onNodeWithTag("browser_downloads_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("browser_downloads_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_downloads_open_chrome_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_open_system_downloads_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("browser_downloads_open_chrome_button").performClick()
        composeTestRule.waitForIdle()

        // Shortcuts management sheet
        composeTestRule.onNodeWithTag("browser_manage_shortcuts_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("browser_shortcuts_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("shortcut_name_input").performTextInput("Kompas")
        composeTestRule.onNodeWithTag("shortcut_url_input").performTextInput("kompas.com")
        composeTestRule.onNodeWithTag("shortcut_save_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun knowledgeBrowserScreen_showsLandscapeToggleOnYouTube() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                KnowledgeBrowserScreen(
                    initialUrl = "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
                    bookmarks = emptyList(),
                    onSaveBookmark = { _, _, _, _ -> },
                    onToggleBookmarkFavorite = {},
                    onDeleteBookmark = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("browser_landscape_toggle")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun browserShortcutsStore_andUi_supportPersistentReorderingAndReset() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BrowserShortcutsStore.resetShortcutOrder(context)
        val initial = BrowserShortcutsStore.mergeAllShortcuts(
            BrowserShortcutsStore.loadCustomShortcuts(context),
            BrowserShortcutsStore.loadShortcutOrder(context)
        )
        assertEquals("builtin_wiki_id", initial[0].id)
        assertEquals("builtin_wiki_en", initial[1].id)

        val movedOrder = BrowserShortcutsStore.moveShortcut(context, "builtin_wiki_id", +1)
        val afterMove = BrowserShortcutsStore.mergeAllShortcuts(emptyList(), movedOrder)
        assertEquals("builtin_wiki_en", afterMove[0].id)
        assertEquals("builtin_wiki_id", afterMove[1].id)

        // Persisted order survives reload
        val reloaded = BrowserShortcutsStore.mergeAllShortcuts(
            emptyList(),
            BrowserShortcutsStore.loadShortcutOrder(context)
        )
        assertEquals("builtin_wiki_en", reloaded[0].id)

        BrowserShortcutsStore.resetShortcutOrder(context)
        val reset = BrowserShortcutsStore.mergeAllShortcuts(
            emptyList(),
            BrowserShortcutsStore.loadShortcutOrder(context)
        )
        assertEquals("builtin_wiki_id", reset[0].id)
    }
}
