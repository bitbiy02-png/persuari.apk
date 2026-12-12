package com.example

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeRight
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UniverseDatabase
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.data.repository.UniverseRepository
import com.example.data.storage.BackupManager
import com.example.data.storage.InternalMediaStorage
import com.example.ui.canvas.*
import com.example.ui.components.LunariDocumentCodec
import com.example.ui.components.RichTextCodec
import com.example.ui.theme.MyLittleUniverseTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FreeformCanvasWorkspaceTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var dbFile: File
    private lateinit var mediaStorage: InternalMediaStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dbFile = File(context.filesDir, "test_freeform_${System.nanoTime()}.db")
        mediaStorage = InternalMediaStorage(context)
    }

    @After
    fun tearDown() {
        dbFile.delete()
        File(context.filesDir, InternalMediaStorage.MEDIA_ROOT_FOLDER).deleteRecursively()
    }

    private fun openDb(): UniverseDatabase =
        Room.databaseBuilder(context, UniverseDatabase::class.java, dbFile.absolutePath)
            .allowMainThreadQueries()
            .build()

    @Test
    fun `codec round trips all five element types and extracts clean searchable text`() {
        val doc = FreeformCanvasDocument(
            paperStyle = CanvasPaperStyle.MIDNIGHT_GRID,
            elements = listOf(
                TextElement(
                    id = "t1",
                    x = 40f,
                    y = 60f,
                    width = 250f,
                    height = 80f,
                    rotationDegrees = 5f,
                    zIndex = 0,
                    text = "Peta Pikiran Kosmik",
                    fontSizeSp = 22f,
                    colorHex = "#F2F4F8",
                    isBold = true,
                    isItalic = true,
                    isUnderline = true,
                    alignment = CanvasTextAlignment.CENTER
                ),
                ImageElement(
                    id = "img1",
                    x = 320f,
                    y = 90f,
                    width = 220f,
                    height = 180f,
                    rotationDegrees = -4f,
                    zIndex = 1,
                    imagePath = "/tmp/nebula.jpg",
                    cropLeft = 0.1f,
                    cropTop = 0.05f,
                    cropRight = 0.9f,
                    cropBottom = 0.95f,
                    caption = "Nebula Orion"
                ),
                DrawingElement(
                    id = "d1",
                    x = 20f,
                    y = 200f,
                    width = 180f,
                    height = 120f,
                    zIndex = 2,
                    strokes = listOf(
                        CanvasStroke(
                            points = listOf(CanvasPoint(30f, 210f), CanvasPoint(140f, 280f)),
                            colorHex = "#EF4444",
                            strokeWidth = 6f,
                            alpha = 1f,
                            isHighlighter = false
                        )
                    )
                ),
                StickerElement(
                    id = "s1",
                    x = 500f,
                    y = 40f,
                    width = 96f,
                    height = 96f,
                    zIndex = 3,
                    stickerKey = "moon",
                    tintHex = "#93C5FD"
                ),
                NoteCardElement(
                    id = "c1",
                    x = 60f,
                    y = 350f,
                    width = 260f,
                    height = 160f,
                    zIndex = 4,
                    title = "Hipotesis",
                    body = "Gravitasi membentuk struktur galaksi.",
                    cardColorHex = "#1B283C",
                    accentColorHex = "#60A5FA"
                )
            )
        )

        val encoded = FreeformCanvasCodec.encode(doc)
        assertTrue(FreeformCanvasCodec.isFreeformDocument(encoded))

        val decoded = FreeformCanvasCodec.decode(encoded)
        assertEquals(CanvasPaperStyle.MIDNIGHT_GRID, decoded.paperStyle)
        assertEquals(5, decoded.elements.size)

        val text = decoded.elements.filterIsInstance<TextElement>().first()
        assertEquals("Peta Pikiran Kosmik", text.text)
        assertTrue(text.isBold && text.isItalic && text.isUnderline)
        assertEquals(CanvasTextAlignment.CENTER, text.alignment)
        assertEquals(5f, text.rotationDegrees, 0.01f)

        val img = decoded.elements.filterIsInstance<ImageElement>().first()
        assertEquals("/tmp/nebula.jpg", img.imagePath)
        assertEquals(0.1f, img.cropLeft, 0.01f)
        assertEquals("Nebula Orion", img.caption)

        val drawing = decoded.elements.filterIsInstance<DrawingElement>().first()
        assertEquals(1, drawing.strokes.size)
        assertEquals(2, drawing.strokes.first().points.size)

        val plain = RichTextCodec.toPlainText(encoded)
        assertTrue(plain.contains("Peta Pikiran Kosmik"))
        assertTrue(plain.contains("Nebula Orion"))
        assertTrue(plain.contains("Hipotesis: Gravitasi membentuk struktur galaksi."))
        assertFalse(plain.contains("[[lunari_freeform_v1]]"))
        assertEquals(plain, LunariDocumentCodec.extractPlainText(encoded))
    }

    @Test
    fun `controller supports move resize rotate draw erase undo redo layer order and duplicate`() {
        val controller = FreeformCanvasController()

        // Tap anywhere creates text block 1 and independent text block 2
        val t1 = controller.addTextElementAt(Offset(80f, 100f), initialText = "Blok Pertama")
        val t2 = controller.addTextElementAt(Offset(320f, 220f), initialText = "Blok Kedua")
        assertEquals(2, controller.document.elements.size)

        // Move and record batch for single-step undo
        val beforeMove = controller.captureSnapshot()
        controller.moveElementBy(t1.id, Offset(60f, 40f), recordHistory = false)
        controller.commitBatchChange(beforeMove)
        val movedT1 = controller.document.elements.first { it.id == t1.id }
        assertEquals(t1.x + 60f, movedT1.x, 0.1f)
        assertEquals(t1.y + 40f, movedT1.y, 0.1f)

        // Resize & duplicate
        val beforeResize = controller.captureSnapshot()
        controller.resizeElement(t2.id, 300f, 140f, recordHistory = false)
        controller.commitBatchChange(beforeResize)
        assertEquals(300f, controller.document.elements.first { it.id == t2.id }.width, 0.1f)

        val dup = controller.duplicateElement(t1.id)!!
        assertEquals(3, controller.document.elements.size)
        assertNotEquals(t1.id, dup.id)

        // Layer ordering
        controller.sendToBack(dup.id)
        val minZ = controller.document.elements.minOf { it.zIndex }
        assertEquals(minZ, controller.document.elements.first { it.id == dup.id }.zIndex)

        controller.bringToFront(t1.id)
        val maxZ = controller.document.elements.maxOf { it.zIndex }
        assertEquals(maxZ, controller.document.elements.first { it.id == t1.id }.zIndex)

        // Draw pen stroke & erase stroke
        controller.activeTool = CanvasToolMode.PEN
        controller.startStroke(Offset(150f, 400f))
        controller.appendStrokePoint(Offset(250f, 420f))
        controller.finishStroke()
        assertEquals(1, controller.document.elements.filterIsInstance<DrawingElement>().size)

        controller.eraseAt(Offset(200f, 410f), radius = 32f, recordHistory = true)
        assertEquals(0, controller.document.elements.filterIsInstance<DrawingElement>().size)

        // Undo restores erased drawing, redo removes it again
        assertTrue(controller.canUndo)
        controller.undo()
        assertEquals(1, controller.document.elements.filterIsInstance<DrawingElement>().size)
        assertTrue(controller.canRedo)
        controller.redo()
        assertEquals(0, controller.document.elements.filterIsInstance<DrawingElement>().size)
    }

    @Test
    fun `legacy notes migrate seamlessly into positioned canvas elements`() {
        val migratedPlain = FreeformCanvasCodec.decode("Catatan lama berbentuk paragraf sederhana.")
        assertEquals(1, migratedPlain.elements.size)
        val firstText = migratedPlain.elements.first() as TextElement
        assertEquals("Catatan lama berbentuk paragraf sederhana.", firstText.text)
    }

    @Test
    fun `persisting mixed freeform note in Room restores layout intact`() = runBlocking {
        val db = openDb()
        val backup = BackupManager(context, db, mediaStorage)
        val repo = UniverseRepository(db, mediaStorage, backup)

        val doc = FreeformCanvasDocument(
            elements = listOf(
                TextElement(id = "txt_a", x = 50f, y = 70f, width = 220f, height = 80f, text = "Ide Utama", isBold = true),
                StickerElement(id = "stk_a", x = 300f, y = 80f, width = 88f, height = 88f, stickerKey = "star"),
                NoteCardElement(id = "crd_a", x = 80f, y = 210f, width = 240f, height = 150f, title = "Ringkasan", body = "Tersimpan utuh")
            )
        )
        val encoded = FreeformCanvasCodec.encode(doc)

        val savedId = repo.saveWriting(
            type = WritingTypes.NOTE,
            title = "Kanvas Eksperimen",
            subtitle = "",
            body = encoded,
            category = "Riset",
            isFavorite = true
        ).getOrThrow()

        val loaded = repo.notes.first().first { it.id == savedId }
        val restored = FreeformCanvasCodec.decode(loaded.body)
        assertEquals(3, restored.elements.size)
        assertEquals("Ide Utama", (restored.elements[0] as TextElement).text)
        assertEquals(50f, restored.elements[0].x, 0.1f)
        assertEquals("star", (restored.elements[1] as StickerElement).stickerKey)
        assertEquals("Tersimpan utuh", (restored.elements[2] as NoteCardElement).body)

        db.close()
    }

    @Test
    fun `workspace opens blank canvas without form fields and tapping canvas allows immediate writing without accidental drag`() {
        val controller = FreeformCanvasController()
        var autosavedBody = ""
        var backPressed = false

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                FreeformNoteWorkspaceScreen(
                    existingEntry = null,
                    noteFolders = emptyList(),
                    onCopyImageUri = { null },
                    onAutosave = { id, _, _, _, body, _, _, _, _, _, _, _, _ ->
                        autosavedBody = body
                        if (id > 0L) id else 101L
                    },
                    onDelete = null,
                    onBack = { backPressed = true },
                    controllerOverride = controller
                )
            }
        }
        composeTestRule.waitForIdle()

        // Blank workspace opens immediately with canvas viewport and floating controls (no legacy form)
        composeTestRule.onNodeWithTag("freeform_note_workspace").assertIsDisplayed()
        composeTestRule.onNodeWithTag("freeform_canvas_viewport").assertIsDisplayed()
        composeTestRule.onNodeWithTag("writing_body_input").assertDoesNotExist()
        composeTestRule.onNodeWithTag("freeform_category_input").assertDoesNotExist()

        // Tap anywhere on empty canvas creates a text element and starts editing
        composeTestRule.onNodeWithTag("freeform_canvas_viewport").performTouchInput {
            click(Offset(140f, 180f))
        }
        composeTestRule.waitForIdle()

        assertEquals(1, controller.document.elements.size)
        val createdText = controller.document.elements.first() as TextElement
        assertEquals(createdText.id, controller.editingElementId)

        val initialX = createdText.x
        val initialY = createdText.y

        // Typing into the active text box updates content
        composeTestRule.onNodeWithTag("canvas_text_input_${createdText.id}")
            .performTextInput("Menulis bebas di kanvas")
        composeTestRule.waitForIdle()

        // Attempting a swipe across the active text box while editing MUST NOT drag/move the block
        composeTestRule.onNodeWithTag("canvas_text_${createdText.id}").performTouchInput {
            swipeRight()
        }
        composeTestRule.waitForIdle()

        val afterSwipe = controller.document.elements.first { it.id == createdText.id } as TextElement
        assertEquals("Menulis bebas di kanvas", afterSwipe.text)
        assertEquals(initialX, afterSwipe.x, 0.1f)
        assertEquals(initialY, afterSwipe.y, 0.1f)

        // Exit flushes autosave cleanly
        composeTestRule.onNodeWithTag("freeform_back_button").performClick()
        composeTestRule.waitForIdle()

        assertTrue(backPressed)
        assertTrue(FreeformCanvasCodec.isFreeformDocument(autosavedBody))
        assertTrue(FreeformCanvasCodec.extractPlainText(autosavedBody).contains("Menulis bebas di kanvas"))
    }
}
