package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import com.example.data.collections.NormalizedPoint
import com.example.data.collections.PdfHighlightStore
import com.example.data.collections.PdfHighlightStroke
import com.example.data.collections.PdfStabiloColor
import com.example.data.collections.PdfStabiloWidth
import com.example.ui.screens.PdfPageSource
import com.example.ui.screens.PdfReaderScreenContent
import com.example.ui.theme.MyLittleUniverseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PdfReaderStabiloTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    private class FakePdfPageSource(
        private val bitmaps: List<Bitmap>
    ) : PdfPageSource {
        override val pageCount: Int get() = bitmaps.size
        override fun cachedBitmap(index: Int): Bitmap? = bitmaps.getOrNull(index)
        override suspend fun renderPage(index: Int, targetWidthPx: Int): Bitmap? =
            bitmaps.getOrNull(index)
        override fun close() = Unit
    }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun highlightStore_roundTripSerializationAndPrefsPersistence() {
        val prefs = context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE)
        val strokes = listOf(
            PdfHighlightStroke(
                colorArgb = PdfStabiloColor.YELLOW.colorArgb,
                widthRatio = PdfStabiloWidth.BROAD.widthRatio,
                points = listOf(
                    NormalizedPoint(0.12f, 0.24f),
                    NormalizedPoint(0.45f, 0.245f),
                    NormalizedPoint(0.78f, 0.24f)
                )
            ),
            PdfHighlightStroke(
                colorArgb = PdfStabiloColor.PINK.colorArgb,
                widthRatio = PdfStabiloWidth.MEDIUM.widthRatio,
                points = listOf(
                    NormalizedPoint(0.2f, 0.6f),
                    NormalizedPoint(0.6f, 0.61f)
                )
            )
        )

        PdfHighlightStore.savePageStrokes(prefs, "doc_key_1", 2, strokes)
        val loaded = PdfHighlightStore.loadPageStrokes(prefs, "doc_key_1", 2)

        assertEquals(2, loaded.size)
        assertEquals(PdfStabiloColor.YELLOW.colorArgb, loaded[0].colorArgb)
        assertEquals(3, loaded[0].points.size)
        assertEquals(0.45f, loaded[0].points[1].x, 0.001f)
        assertEquals(PdfStabiloColor.PINK.colorArgb, loaded[1].colorArgb)
        assertEquals(PdfStabiloWidth.MEDIUM.widthRatio, loaded[1].widthRatio, 0.001f)

        PdfHighlightStore.savePageStrokes(prefs, "doc_key_1", 2, emptyList())
        assertTrue(PdfHighlightStore.loadPageStrokes(prefs, "doc_key_1", 2).isEmpty())
    }

    @Test
    fun highlightStore_handlesMalformedAndOutOfBoundsGracefully() {
        assertTrue(PdfHighlightStore.parse(null).isEmpty())
        assertTrue(PdfHighlightStore.parse("not json").isEmpty())
        val raw = PdfHighlightStore.serialize(
            listOf(
                PdfHighlightStroke(
                    colorArgb = PdfStabiloColor.GREEN.colorArgb,
                    widthRatio = 0.025f,
                    points = listOf(
                        NormalizedPoint(-0.5f, 1.8f),
                        NormalizedPoint(0.5f, 0.5f)
                    )
                )
            )
        )
        val parsed = PdfHighlightStore.parse(raw)
        assertEquals(1, parsed.size)
        assertEquals(0f, parsed[0].points[0].x, 0.001f)
        assertEquals(1f, parsed[0].points[0].y, 0.001f)
    }

    @Test
    fun pdfReader_swipePagesAndStabiloDrawUndoClearPersistEndToEnd() {
        val prefs = context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE)
        val pages = listOf(
            Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888),
            Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
        )
        val source = FakePdfPageSource(pages)
        val pdfKey = "test_pdf_key"

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                PdfReaderScreenContent(
                    pageSource = source,
                    isOpening = false,
                    loadError = null,
                    pdfKey = pdfKey,
                    documentTitle = "Catatan Fisika",
                    initialSavedPage = 0,
                    onBack = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pdf_reader_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_page_pager").assertIsDisplayed()
        composeTestRule.onNodeWithText("Halaman 1 dari 2 • 50%").assertIsDisplayed()

        // Swipe left to page 2
        composeTestRule.onNodeWithTag("pdf_page_pager").performTouchInput {
            swipeLeft()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Halaman 2 dari 2 • 100%").assertIsDisplayed()

        // Swipe right back to page 1
        composeTestRule.onNodeWithTag("pdf_page_pager").performTouchInput {
            swipeRight()
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Halaman 1 dari 2 • 50%").assertIsDisplayed()

        // Activate Stabilo mode
        composeTestRule.onNodeWithTag("pdf_stabilo_toggle_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pdf_stabilo_toolbar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_stabilo_undo_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("pdf_stabilo_clear_page_button").assertIsNotEnabled()

        // Choose green Stabilo + cycle nib width, then highlight on page 0
        composeTestRule.onNodeWithTag("pdf_stabilo_color_green").performClick()
        composeTestRule.onNodeWithTag("pdf_stabilo_width_button").performClick()
        composeTestRule.onNodeWithTag("pdf_stabilo_canvas_0").performTouchInput {
            swipeRight()
        }
        composeTestRule.waitForIdle()

        // Verify stroke persisted in SharedPreferences with green color and medium width
        val savedAfterFirst = PdfHighlightStore.loadPageStrokes(prefs, pdfKey, 0)
        assertEquals(1, savedAfterFirst.size)
        assertEquals(PdfStabiloColor.GREEN.colorArgb, savedAfterFirst[0].colorArgb)
        assertEquals(PdfStabiloWidth.MEDIUM.widthRatio, savedAfterFirst[0].widthRatio, 0.001f)

        composeTestRule.onNodeWithTag("pdf_stabilo_undo_button").assertIsEnabled()
        composeTestRule.onNodeWithTag("pdf_stabilo_clear_page_button").assertIsEnabled()

        // Add second pink stroke, then test Undo removes only the second stroke
        composeTestRule.onNodeWithTag("pdf_stabilo_color_pink").performClick()
        composeTestRule.onNodeWithTag("pdf_stabilo_canvas_0").performTouchInput {
            swipeLeft()
        }
        composeTestRule.waitForIdle()
        assertEquals(2, PdfHighlightStore.loadPageStrokes(prefs, pdfKey, 0).size)

        composeTestRule.onNodeWithTag("pdf_stabilo_undo_button").performClick()
        composeTestRule.waitForIdle()
        val afterUndo = PdfHighlightStore.loadPageStrokes(prefs, pdfKey, 0)
        assertEquals(1, afterUndo.size)
        assertEquals(PdfStabiloColor.GREEN.colorArgb, afterUndo[0].colorArgb)

        // Clear all highlights on page 0
        composeTestRule.onNodeWithTag("pdf_stabilo_clear_page_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(PdfHighlightStore.loadPageStrokes(prefs, pdfKey, 0).isEmpty())
        composeTestRule.onNodeWithTag("pdf_stabilo_undo_button").assertIsNotEnabled()

        // Exit Stabilo mode via Selesai
        composeTestRule.onNodeWithTag("pdf_stabilo_done_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            composeTestRule.onAllNodesWithTag("pdf_stabilo_toolbar").fetchSemanticsNodes().isEmpty()
        )
    }
}
