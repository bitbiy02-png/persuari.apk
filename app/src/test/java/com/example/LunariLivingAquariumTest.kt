package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.example.ai.LunariAnimationState
import com.example.data.local.CuratedItemEntity
import com.example.data.local.CuratedKinds
import com.example.data.local.JournalEntryEntity
import com.example.data.local.UserProfileEntity
import com.example.ui.UniverseUiState
import com.example.ui.components.LivingAquariumState
import com.example.ui.components.LunariAquariumStateMachine
import com.example.data.collections.BrowserShortcutsStore
import com.example.ui.components.buildPinterestCoverSearchUrl
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.isGoogleAuthUrl
import com.example.ui.screens.isPinterestUrl
import com.example.ui.theme.MyLittleUniverseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class LunariLivingAquariumTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun stateMachine_coversAllSixStatesAndReturnsToIdle() {
        val allStates = LivingAquariumState.entries
        assertEquals(6, allStates.size)

        // All non-idle states transition calmly back to IDLE
        allStates.filter { it != LivingAquariumState.IDLE }.forEach { state ->
            assertEquals(
                LivingAquariumState.IDLE,
                LunariAquariumStateMachine.nextAutonomousState(state, completedIdleCycles = 2)
            )
        }

        // Special event occurs infrequently (every 5th idle cycle)
        assertEquals(
            LivingAquariumState.SPECIAL_EVENT,
            LunariAquariumStateMachine.nextAutonomousState(
                LivingAquariumState.IDLE,
                completedIdleCycles = 5
            )
        )

        // Regular idle transitions explore all playful states
        val seen = mutableSetOf<LivingAquariumState>()
        val rng = Random(42)
        repeat(60) {
            seen.add(
                LunariAquariumStateMachine.nextAutonomousState(
                    LivingAquariumState.IDLE,
                    completedIdleCycles = 1,
                    random = rng
                )
            )
        }
        assertTrue(seen.contains(LivingAquariumState.EXPLORE))
        assertTrue(seen.contains(LivingAquariumState.CURIOUS))
        assertTrue(seen.contains(LivingAquariumState.BUBBLE_PLAY))
    }

    @Test
    fun characterStateMapping_preservesExactLunariRigExpressions() {
        assertEquals(LunariAnimationState.IDLE, LivingAquariumState.IDLE.toCharacterState(0.5f))
        assertEquals(LunariAnimationState.IDLE, LivingAquariumState.CURIOUS.toCharacterState(1.0f))
        assertEquals(LunariAnimationState.IDLE, LivingAquariumState.EXPLORE.toCharacterState(1.5f))
        assertEquals(LunariAnimationState.IDLE, LivingAquariumState.BUBBLE_PLAY.toCharacterState(0.5f))
        assertEquals(LunariAnimationState.HAPPY, LivingAquariumState.BUBBLE_PLAY.toCharacterState(1.8f))
        assertEquals(LunariAnimationState.EXCITED, LivingAquariumState.TAP_INTERACTION.toCharacterState(0.4f))
        assertEquals(LunariAnimationState.SLEEP, LivingAquariumState.SPECIAL_EVENT.toCharacterState(2.0f))
    }

    @Test
    fun targetPoses_stayWithinTankAndExploreBehindLeftSeaweed() {
        var reachedLeftSeaweed = false
        LivingAquariumState.entries.forEach { state ->
            val duration = LunariAquariumStateMachine.durationFor(state)
            for (step in 0..10) {
                val t = (step / 10f) * duration
                val pose = LunariAquariumStateMachine.targetPose(state, globalTimeSec = t, stateElapsedSec = t)
                assertTrue("xNorm out of bounds for $state: ${pose.xNorm}", pose.xNorm in 0.10f..0.90f)
                assertTrue("yNorm out of bounds for $state: ${pose.yNorm}", pose.yNorm in 0.20f..0.80f)
                if (state == LivingAquariumState.EXPLORE && pose.xNorm <= 0.22f) {
                    reachedLeftSeaweed = true
                }
            }
        }
        assertTrue("EXPLORE state should swim behind the left seaweed cluster", reachedLeftSeaweed)
    }

    @Test
    fun buildPinterestCoverSearchUrl_handlesBlankAndContextualQueries() {
        assertEquals("https://www.pinterest.com/", buildPinterestCoverSearchUrl(""))
        assertEquals("https://www.pinterest.com/", buildPinterestCoverSearchUrl("   "))
        val url = buildPinterestCoverSearchUrl("Interstellar", "movie poster")
        assertTrue(url.startsWith("https://www.pinterest.com/search/pins/?q="))
        assertTrue(url.contains("Interstellar"))
        assertTrue(url.contains("poster"))
    }

    @Test
    fun isPinterestUrl_detectsPinterestDomainsOnly() {
        assertTrue(isPinterestUrl("https://www.pinterest.com/search/pins/?q=dune"))
        assertTrue(isPinterestUrl("https://id.pinterest.com/pin/12345/"))
        assertTrue(isPinterestUrl("https://pin.it/abc123"))
        assertFalse(isPinterestUrl("https://id.wikipedia.org/wiki/Bumi"))
        assertFalse(isPinterestUrl(""))
    }

    @Test
    fun isGoogleAuthUrl_andBrowserShortcuts_workProperly() {
        assertTrue(isGoogleAuthUrl("https://accounts.google.com/o/oauth2/v2/auth"))
        assertTrue(isGoogleAuthUrl("https://accounts.google.co.id/signin/v2/identifier"))
        assertFalse(isGoogleAuthUrl("https://www.pinterest.com/"))
        assertFalse(isGoogleAuthUrl("https://m.youtube.com/"))

        val defaults = BrowserShortcutsStore.defaultShortcuts
        assertTrue(defaults.any { it.label == "Wikipedia ID" })
        assertTrue(defaults.any { it.label == "YouTube" && it.url.contains("youtube.com") })

        val normalized = BrowserShortcutsStore.normalizeUrl("kompas.com")
        assertEquals("https://kompas.com", normalized)

        val encoded = BrowserShortcutsStore.encodeCustomShortcuts(
            listOf(
                com.example.data.collections.BrowserShortcut(
                    id = "custom_1",
                    label = "Medium",
                    url = "https://medium.com",
                    isCustom = true
                )
            )
        )
        val decoded = BrowserShortcutsStore.decodeCustomShortcuts(encoded)
        assertEquals(1, decoded.size)
        assertEquals("Medium", decoded.first().label)
        assertTrue(decoded.first().isCustom)
    }

    @Test
    fun homeScreen_rendersAquarium_separateHitZones_andSheetsWork() {
        var navigatedAway = false
        var openedAiAssistant = false

        composeRule.setContent {
            MyLittleUniverseTheme {
                HomeScreen(
                    state = UniverseUiState(
                        profile = UserProfileEntity(displayName = "Anzilll"),
                        journals = listOf(
                            JournalEntryEntity(
                                id = 1L,
                                title = "Senja Tenang",
                                body = "Catatan sore hari",
                                dateMillis = 1_733_900_000_000L,
                                mood = "Tenang"
                            )
                        ),
                        curatedItems = listOf(
                            CuratedItemEntity(
                                id = 11L,
                                kind = CuratedKinds.BOOK,
                                title = "Laskar Pelangi",
                                creatorOrSubtitle = "Andrea Hirata"
                            )
                        )
                    ),
                    onOpenCreate = { navigatedAway = true },
                    onOpenJournalEditor = { navigatedAway = true },
                    onOpenJournalDetail = { navigatedAway = true },
                    onOpenMediaDetail = { navigatedAway = true },
                    onOpenArticleReader = { navigatedAway = true },
                    onOpenCollectionDetail = { navigatedAway = true },
                    onOpenLibrarySection = { navigatedAway = true },
                    onOpenExplore = { navigatedAway = true },
                    onOpenProductivity = { navigatedAway = true },
                    onOpenBrowser = { navigatedAway = true },
                    onOpenProfile = { navigatedAway = true },
                    onOpenSpatialGallery = { navigatedAway = true },
                    onOpenLunariStudio = { navigatedAway = true },
                    onOpenAiAssistant = { openedAiAssistant = true }
                )
            }
        }

        // Aquarium renders with label and initial idle state badge
        composeRule.onNodeWithTag("lunari_living_aquarium").assertIsDisplayed()
        composeRule.onNodeWithText("Lunari's Aquarium").assertIsDisplayed()
        composeRule.onNodeWithText("Berenang").assertIsDisplayed()

        // Tapping empty water triggers cute tap interaction without navigating away
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("lunari_living_aquarium").performTouchInput {
            click(Offset(width * 0.12f, height * 0.35f))
        }
        composeRule.mainClock.advanceTimeBy(400L)
        assertFalse("Tapping empty aquarium water must never navigate away", navigatedAway)
        assertFalse("Tapping empty water must not open AI assistant", openedAiAssistant)
        composeRule.onNodeWithText("Senang").assertIsDisplayed()

        // Tapping Lunari character opens AI Assistant
        composeRule.onNodeWithTag("lunari_character_tap_target").performClick()
        assertTrue("Tapping Lunari must open AI Assistant", openedAiAssistant)

        // Surrounding Home sections remain intact and untouched
        composeRule.onNodeWithText("Jurnal & Esai").assertIsDisplayed()
        composeRule.onNodeWithText("Pustaka & Buku").assertIsDisplayed()
        composeRule.onNodeWithText("Ruang Semesta").assertIsDisplayed()

        // Glass dock sits cleanly below the tank with all three actions
        composeRule.onNodeWithTag("lunari_aquarium_action_dock").assertIsDisplayed()
        composeRule.onNodeWithText("Tanya").assertIsDisplayed()
        composeRule.onNodeWithText("Inspirasi").assertIsDisplayed()
        composeRule.onNodeWithText("Rekomendasi").assertIsDisplayed()

        // Inspirasi chip opens daily inspiration detail sheet
        composeRule.mainClock.autoAdvance = true
        composeRule.onNodeWithText("Inspirasi").performClick()
        composeRule.onNodeWithTag("lunari_inspiration_sheet").assertIsDisplayed()
    }
}
