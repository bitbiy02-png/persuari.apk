package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeUp
import com.example.ui.UniverseApp
import com.example.ui.theme.MyLittleUniverseTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UniverseUiNavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `bottom navigation switches across all five destinations`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_library").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("library_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_create").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_explore").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("explore_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_profile").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_screen").assertIsDisplayed()
    }

    @Test
    fun `home quick access opens productivity calendar and todo screen`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasText("Tugas & Kalender"))
        composeTestRule.onNodeWithText("Tugas & Kalender").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("productivity_screen").assertIsDisplayed()
    }

    @Test
    fun `library bookshelf adds a new book via floating pill button`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_library").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("library_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("library_add_books_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("library_add_books_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_book_title_input").performTextInput("Dieter Rams: Ten Principles")
        composeTestRule.onNodeWithTag("add_book_author_input").performTextInput("Dieter Rams")
        composeTestRule.onNodeWithTag("save_book_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onNodeWithText("Dieter Rams: Ten Principles").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithText("Dieter Rams: Ten Principles").assertIsDisplayed()
    }

    @Test
    fun `tapping literary book opens book detail and interactive reader`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_library").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("library_shelves_list")
            .performScrollToNode(hasTestTag("shelf_book_lit_writers_pramoedya"))
        composeTestRule.onNodeWithTag("shelf_book_lit_writers_pramoedya").performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onNodeWithTag("book_detail_screen").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithText("Detail Buku").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Tetralogi Buru & Jejak Ingatan").onFirst().assertIsDisplayed()
        composeTestRule.onNodeWithTag("book_start_reading_button").performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onNodeWithTag("book_reader_screen").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithText("Menulis untuk Keabadian").assertIsDisplayed()
    }

    @Test
    fun `spatial gallery opens for journals essays notes and rich editor saves styled entry`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("nav_library").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("library_shelves_list")
            .performScrollToNode(hasTestTag("library_cat_journal"))
        composeTestRule.onNodeWithTag("library_cat_journal").performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("spatial_writing_gallery").assertIsDisplayed()
        composeTestRule.onNodeWithTag("spatial_tab_article").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("spatial_tab_note").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("spatial_tab_journal").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("section_add_fab").performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("journal_title_input").performScrollTo().performTextInput("Refleksi Senja Spatial")
        composeTestRule.onNodeWithTag("rich_writing_toolbar").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("font_chip_lora").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("font_chip_caveat").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("toolbar_bold_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("color_swatch_1").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("font_chip_caveat").performClick()
        composeTestRule.onNodeWithTag("toolbar_bold_button").performClick()
        composeTestRule.onNodeWithTag("color_swatch_1").performClick()

        composeTestRule.onNodeWithTag("journal_body_input").performScrollTo().performTextInput("Langit tembaga sore ini sangat tenang.")
        composeTestRule.onNodeWithTag("save_journal_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onNodeWithTag("spatial_writing_gallery").assertIsDisplayed()
                composeTestRule.onAllNodesWithText("Refleksi Senja Spatial").onFirst().assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onAllNodesWithText("Refleksi Senja Spatial").onFirst().assertIsDisplayed()
    }

    @Test
    fun `home banner opens dedicated spatial gallery page and quick rich composer saves note`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_spatial_gallery_card"))
        composeTestRule.onNodeWithTag("home_spatial_gallery_card").performClick()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("spatial_writing_gallery").assertIsDisplayed()
        composeTestRule.onNodeWithTag("spatial_tab_note").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("spatial_rail_quick_style").performClick()
        composeTestRule.mainClock.advanceTimeBy(300)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("spatial_quick_write_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_write_title_input").performTextInput("Catatan Galeri Cepat")
        composeTestRule.onNodeWithTag("rich_writing_toolbar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("font_chip_playfair").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("toolbar_bold_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("color_swatch_2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("quick_write_body_input").performScrollTo().performTextInput("Menulis langsung dari galeri spasial.")
        composeTestRule.onNodeWithTag("quick_write_save_button").performScrollTo().performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            runCatching {
                composeTestRule.onAllNodesWithText("Catatan Galeri Cepat").onFirst().assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onAllNodesWithText("Catatan Galeri Cepat").onFirst().assertIsDisplayed()
    }

    @Test
    fun `horizontal swipe navigates across main tabs while preserving vertical scroll and back edge`() {
        composeTestRule.setContent {
            MyLittleUniverseTheme {
                UniverseApp()
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

        // Vertical scroll on Home stays on Home
        composeTestRule.onNodeWithTag("home_screen").performTouchInput {
            swipeUp(startY = centerY + 120f, endY = centerY - 120f)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

        // Edge drag near right edge (< 24dp) does not hijack system edge gestures
        composeTestRule.onNodeWithTag("home_screen").performTouchInput {
            swipe(
                start = Offset(right - 4f, centerY),
                end = Offset(centerX, centerY),
                durationMillis = 200
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

        // Swipe left inside screen navigates Home -> Library
        composeTestRule.onNodeWithTag("home_screen").performTouchInput {
            swipe(
                start = Offset(width * 0.78f, centerY),
                end = Offset(width * 0.18f, centerY),
                durationMillis = 200
            )
        }
        composeTestRule.mainClock.advanceTimeBy(400)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("library_screen").assertIsDisplayed()

        // Swipe left from Create-safe top area of Library -> Create
        composeTestRule.onNodeWithTag("library_screen").performTouchInput {
            swipe(
                start = Offset(width * 0.78f, top + 60f),
                end = Offset(width * 0.18f, top + 60f),
                durationMillis = 200
            )
        }
        composeTestRule.mainClock.advanceTimeBy(400)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_screen").assertIsDisplayed()

        // Swipe right navigates Create -> Library
        composeTestRule.onNodeWithTag("create_screen").performTouchInput {
            swipe(
                start = Offset(width * 0.22f, centerY),
                end = Offset(width * 0.82f, centerY),
                durationMillis = 200
            )
        }
        composeTestRule.mainClock.advanceTimeBy(400)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("library_screen").assertIsDisplayed()
    }
}
