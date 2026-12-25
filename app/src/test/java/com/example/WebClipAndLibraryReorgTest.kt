package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.collections.WebClipHighlightCodec
import com.example.data.collections.WebClipTextFormatter
import com.example.data.content.ExploreCatalog
import com.example.data.local.NoteFolderEntity
import com.example.data.local.UniverseDatabase
import com.example.data.local.WEB_EXPLORE_FOLDER_ICON
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.data.repository.UniverseRepository
import com.example.data.storage.BackupManager
import com.example.data.storage.InternalMediaStorage
import com.example.ui.UniverseUiState
import com.example.ui.screens.BookDetailScreen
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.WebClipArchiveScreen
import com.example.ui.screens.WebClipDetailScreen
import com.example.ui.theme.MyLittleUniverseTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class WebClipAndLibraryReorgTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var mediaStorage: InternalMediaStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.filesDir, "test_webclip_reorg_${System.nanoTime()}.db")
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
    fun `LibraryScreen places top 4 shelves cleanly and hides Papan Sketsa`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LibraryScreen(
                    state = UniverseUiState(),
                    onOpenSection = {},
                    onOpenJournalDetail = {},
                    onOpenArticleReader = {},
                    onOpenMediaDetail = {},
                    onOpenCollectionDetail = {},
                    onOpenExploreTopic = {},
                    onOpenBrowser = {},
                    onOpenJournalEditor = {},
                    onOpenWritingEditor = { _, _ -> },
                    onOpenPhotoUpload = {},
                    onOpenVideoUpload = {},
                    onOpenCollectionEditor = {},
                    onSaveBook = { _, _, _, _, _, _, _ -> },
                    onToggleCuratedFavorite = {},
                    onDeleteCuratedItem = {},
                    onOpenBook = {}
                )
            }
        }

        // Verify Top 2 shelves are above the fold in exact order: Rak Buku then Rak Film
        composeTestRule.onNodeWithText("Rak Buku").assertIsDisplayed()
        composeTestRule.onNodeWithText("Rak Film").assertIsDisplayed()
        val booksTop = composeTestRule.onNodeWithText("Rak Buku").fetchSemanticsNode().boundsInRoot.top
        val filmsTop = composeTestRule.onNodeWithText("Rak Film").fetchSemanticsNode().boundsInRoot.top
        assertTrue(booksTop < filmsTop)

        // Scroll to shelf index 1 (Rak Film) so Rak Film, Rak Foto, Rak Video sit in viewport together
        composeTestRule.onNodeWithTag("library_shelves_list").performScrollToIndex(1)
        val filmsAfterScrollTop = composeTestRule.onNodeWithText("Rak Film").fetchSemanticsNode().boundsInRoot.top
        composeTestRule.onNodeWithText("Rak Foto").assertIsDisplayed()
        val photosTop = composeTestRule.onNodeWithText("Rak Foto").fetchSemanticsNode().boundsInRoot.top
        assertTrue(filmsAfterScrollTop < photosTop)

        composeTestRule.onNodeWithTag("library_shelves_list").performScrollToIndex(2)
        val photosAfterScrollTop = composeTestRule.onNodeWithText("Rak Foto").fetchSemanticsNode().boundsInRoot.top
        composeTestRule.onNodeWithText("Rak Video").assertIsDisplayed()
        val videosTop = composeTestRule.onNodeWithText("Rak Video").fetchSemanticsNode().boundsInRoot.top
        assertTrue(photosAfterScrollTop < videosTop)

        assertTrue(composeTestRule.onAllNodesWithText("Buku Sketsa", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("Papan Sketsa", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `CreateScreen does not expose Papan Sketsa option`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                CreateScreen(
                    onUploadPhoto = {},
                    onUploadVideo = {},
                    onWriteNote = {},
                    onWriteArticle = {},
                    onCreateJournal = {},
                    onAddCollection = {},
                    onOpenSection = {},
                    onOpenProductivity = {},
                    onOpenBrowser = {}
                )
            }
        }

        assertTrue(composeTestRule.onAllNodesWithText("Papan Sketsa", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `LiteraryCatalogData provides rich passages and takeaways and BookDetailScreen saves reflection to Notes`() {
        val indonesiaWorks = ExploreCatalog.literaryTopics.filter { it.shelfGroup == "Sastra Indonesia" }
        val worldWorks = ExploreCatalog.literaryTopics.filter { it.shelfGroup == "Sastra Dunia" }
        assertTrue(indonesiaWorks.size >= 8)
        assertTrue(worldWorks.size >= 8)
        assertTrue(indonesiaWorks.all { it.fullPassageStanzas.isNotEmpty() && it.meaningTakeaways.isNotEmpty() && it.reflectionPrompts.isNotEmpty() })
        assertTrue(worldWorks.all { it.fullPassageStanzas.isNotEmpty() && it.meaningTakeaways.isNotEmpty() && it.reflectionPrompts.isNotEmpty() })

        var savedNoteTitle = ""
        var savedNoteBody = ""
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                BookDetailScreen(
                    bookKey = "topic_lit_chairil_anwar",
                    curatedItems = emptyList(),
                    onStartReading = { _, _ -> },
                    onSaveCatalogBookToShelf = {},
                    onToggleUserBookFavorite = {},
                    onUpdateUserBook = { _, _, _, _, _, _, _ -> },
                    onDeleteUserBook = {},
                    onSaveQuoteAsNote = { title, body, _ ->
                        savedNoteTitle = title
                        savedNoteBody = body
                    },
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Karya & Makna").performScrollTo().performClick()
        composeTestRule.onNodeWithText("MAKNA & HIKMAH HIDUP", substring = true).assertExists()
        composeTestRule.onNodeWithText("Simpan Kutipan ke Catatan", substring = true).performScrollTo().performClick()
        assertTrue(savedNoteTitle.contains("Aku"))
        assertTrue(savedNoteBody.contains("Chairil Anwar"))
    }

    @Test
    fun `Repository keeps web clips and web folders isolated from original notes and appends cleanly`() = runBlocking {
        val db = openDb()
        val repo = createRepo(db)

        val origFolderId = repo.saveNoteFolder(name = "Folder Catatan Asli", iconKey = "folder")
        val webFolderId = repo.saveWebExploreFolder(name = "Riset Astronomi")

        repo.saveWriting(
            id = 0L,
            type = WritingTypes.NOTE,
            title = "Catatan Pribadi Murni",
            subtitle = "",
            body = "Ide tulisan originalku.",
            category = "Catatan",
            folderId = origFolderId
        )

        val webClipId = repo.saveWriting(
            id = 0L,
            type = WritingTypes.WEB_CLIP,
            title = "Sejarah Teleskop Hubble",
            subtitle = "Wikipedia",
            body = "Wikipedia\nhttps://id.wikipedia.org/wiki/Teleskop\nDiluncurkan pada tahun 1990.",
            category = "Penjelajahan Web",
            folderId = webFolderId,
            tags = "https://id.wikipedia.org/wiki/Teleskop"
        ).getOrThrow()

        repo.appendToWebClipNote(
            noteId = webClipId,
            appendedText = "Mengorbit Bumi pada ketinggian sekitar 540 kilometer.",
            sourceTitle = "NASA Science",
            sourceUrl = "https://science.nasa.gov/hubble"
        ).getOrThrow()

        val allOrigNotes = repo.notes.first()
        val allWebClips = repo.webClipNotes.first()
        val allFolders = repo.noteFolders.first()

        assertEquals(1, allOrigNotes.size)
        assertEquals("Catatan Pribadi Murni", allOrigNotes.first().title)
        assertEquals(1, allWebClips.size)
        assertTrue(allWebClips.first().body.contains("Diluncurkan pada tahun 1990."))
        assertTrue(allWebClips.first().body.contains("Mengorbit Bumi pada ketinggian sekitar 540 kilometer."))
        assertFalse("Appended source title must not pollute note body", allWebClips.first().body.contains("NASA Science"))
        assertFalse("Appended source URL must not pollute note body", allWebClips.first().body.contains("https://science.nasa.gov/hubble"))
        assertTrue(allWebClips.first().tags.contains("https://science.nasa.gov/hubble"))

        val origFolders = allFolders.filter { it.iconKey != WEB_EXPLORE_FOLDER_ICON }
        val webFolders = allFolders.filter { it.iconKey == WEB_EXPLORE_FOLDER_ICON }
        assertEquals(1, origFolders.size)
        assertEquals("Folder Catatan Asli", origFolders.first().name)
        assertEquals(1, webFolders.size)
        assertEquals("Riset Astronomi", webFolders.first().name)

        // Test Stabilo highlight codec & update
        val text = allWebClips.first().body
        val spans = WebClipHighlightCodec.applyOrEraseRange(
            existing = emptyList(),
            start = 0,
            end = 9,
            colorHex = "#FFF176"
        )
        val json = WebClipHighlightCodec.encodeHighlights(spans)
        repo.updateWebClipDetails(
            noteId = webClipId,
            title = "Sejarah Teleskop Hubble (Update)",
            body = text,
            folderId = webFolderId,
            category = "Penjelajahan Web",
            collagesJson = json
        ).getOrThrow()

        val reloadedClip = repo.webClipNotes.first().first()
        assertEquals("Sejarah Teleskop Hubble (Update)", reloadedClip.title)
        val decodedSpans = WebClipHighlightCodec.decodeHighlights(reloadedClip.collagesJson)
        assertEquals(1, decodedSpans.size)
        assertEquals("#FFF176", decodedSpans.first().colorHex)

        db.close()
    }

    @Test
    fun `WebClipDetailScreen renders folders and applies Stabilo highlights`() {
        val webFolder = NoteFolderEntity(
            id = 7L,
            name = "Filsafat Barat",
            colorHex = "#3A86C8",
            iconKey = WEB_EXPLORE_FOLDER_ICON
        )
        val sampleClip = WritingEntryEntity(
            id = 99L,
            type = WritingTypes.WEB_CLIP,
            title = "Etika Nikomakea",
            subtitle = "Stanford",
            body = "Kebahagiaan adalah aktivitas jiwa yang selaras dengan kebajikan.",
            category = "Penjelajahan Web",
            folderId = 7L,
            tags = "https://plato.stanford.edu",
            collagesJson = "[]"
        )

        var updatedHighlightJson = ""
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                WebClipDetailScreen(
                    clip = sampleClip,
                    webClipFolders = listOf(webFolder),
                    onUpdateWebClip = { _, _, _, _, _, _, json ->
                        updatedHighlightJson = json.orEmpty()
                    },
                    onCreateFolder = {},
                    onToggleFavorite = {},
                    onDeleteClip = {},
                    onOpenBrowser = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Filsafat Barat").assertIsDisplayed()
        composeTestRule.onNodeWithTag("web_clip_stabilo_biru").performClick()
        composeTestRule.onNodeWithText("Kebahagiaan adalah aktivitas jiwa yang selaras dengan kebajikan.").performClick()
        composeTestRule.onNodeWithTag("web_clip_word_stabilo_sheet").assertIsDisplayed()
        assertTrue("Paragraph tap should open word picker before modifying highlights", updatedHighlightJson.isEmpty())
        composeTestRule.onNodeWithTag("stabilo_word_chip_0").performClick()
        composeTestRule.onNodeWithTag("stabilo_word_apply_button").performClick()
        assertTrue(updatedHighlightJson.contains("#81D4FA"))
    }

    @Test
    fun `WebClipArchiveScreen renders dedicated archive and folder chips`() {
        val webFolder = NoteFolderEntity(
            id = 7L,
            name = "Filsafat Barat",
            colorHex = "#3A86C8",
            iconKey = WEB_EXPLORE_FOLDER_ICON
        )
        val sampleClip = WritingEntryEntity(
            id = 99L,
            type = WritingTypes.WEB_CLIP,
            title = "Etika Nikomakea",
            subtitle = "Stanford",
            body = "Kebahagiaan adalah aktivitas jiwa yang selaras dengan kebajikan.",
            category = "Penjelajahan Web",
            folderId = 7L,
            tags = "https://plato.stanford.edu",
            collagesJson = "[]"
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                WebClipArchiveScreen(
                    webClipNotes = listOf(sampleClip),
                    webClipFolders = listOf(webFolder),
                    onOpenClipDetail = {},
                    onOpenBrowser = {},
                    onCreateFolder = {},
                    onDeleteFolder = {},
                    onToggleFavorite = {},
                    onDeleteClip = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Catatan Penjelajahan Web").assertIsDisplayed()
        composeTestRule.onNodeWithText("Etika Nikomakea").assertIsDisplayed()
        assertFalse(sampleClip.collagesJson.isBlank())
    }

    @Test
    fun `cleanWebClipDisplayBody strips legacy Wikipedia boilerplate cleanly`() {
        val messy = """
            Wikipedia
            https://id.wikipedia.org/wiki/Teleskop_Hubble

            Diluncurkan pada tahun 1990.

            —
            Wikipedia bahasa Indonesia
            https://id.wikipedia.org/wiki/Astronomi
            Mengorbit Bumi pada ketinggian 540 km.
        """.trimIndent()
        val cleaned = com.example.ui.screens.cleanWebClipDisplayBody(messy, subtitle = "Wikipedia")
        assertFalse(cleaned.contains("Wikipedia"))
        assertFalse(cleaned.contains("https://id.wikipedia.org"))
        assertTrue(cleaned.contains("Diluncurkan pada tahun 1990."))
        assertTrue(cleaned.contains("Mengorbit Bumi pada ketinggian 540 km."))
    }

    @Test
    fun `WebClipTextFormatter tidies footnotes wraps punctuation and keeps paragraph breaks`() {
        val raw = """
            Wikipedia bahasa Indonesia
            https://id.wikipedia.org/wiki/Bumi
            bumi adalah planet ketiga[1][sunting] yang memili-
            ki atmosfer luas[butuh rujukan].Ia bergerak mengelilingi matahari.

            Kehidupan berkembang di permu-
            kaan laut dan daratan ,dengan iklim yang beragam.
        """.trimIndent()
        val formatted = WebClipTextFormatter.formatForReading(raw, subtitle = "Wikipedia")
        assertFalse(formatted.contains("[1]"))
        assertFalse(formatted.contains("[sunting]"))
        assertFalse(formatted.contains("[butuh rujukan]"))
        assertFalse(formatted.contains("https://id.wikipedia.org"))
        assertTrue(formatted.startsWith("Bumi adalah planet ketiga yang memiliki atmosfer luas. Ia bergerak"))
        assertTrue(formatted.contains("\n\n"))
        assertTrue(formatted.contains("permukaan laut dan daratan, dengan iklim yang beragam."))
    }
}
