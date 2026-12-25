package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JournalEntryEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.ui.UniverseUiState
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LunariStudioScreen
import com.example.ui.screens.ThemeStudioScreen
import com.example.ui.theme.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeStudioAndLunariCustomizationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `built-in theme gallery contains 10 themes with Aqua Dream default`() {
        assertEquals(10, DefaultThemes.builtIns.size)
        assertEquals(DefaultThemes.AQUA_DREAM_ID, ThemeStudioState().activeThemeId)
        assertEquals(DefaultThemes.AQUA_DREAM_ID, DefaultThemes.AquaDream.id)
        assertNotNull(DefaultThemes.byId(DefaultThemes.CLOUD_BLUE_ID))
        assertNotNull(DefaultThemes.byId(DefaultThemes.BLUSH_PINK_ID))
        assertNotNull(DefaultThemes.byId(DefaultThemes.CLOUD_PINK_BLUE_ID))
        assertNotNull(DefaultThemes.byId(DefaultThemes.CLOUD_YELLOW_BLUE_ID))
        assertNotNull(DefaultThemes.byId(DefaultThemes.MIDNIGHT_GALAXY_ID))
        assertNotNull(DefaultThemes.byId(DefaultThemes.VINTAGE_JOURNAL_ID))
        assertNotNull(DefaultThemes.byId(DefaultThemes.LAVENDER_DREAM_ID))
        assertNotNull(DefaultThemes.byId(DefaultThemes.OCEAN_GLASS_ID))
        assertNotNull(DefaultThemes.byId(DefaultThemes.FOREST_MEMORIES_ID))
    }

    @Test
    fun `Cloud Blue Blush Pink Cloud Pink Blue and Yellow Cloud Blue themes have light editorial palettes distinct from default`() {
        assertFalse(DefaultThemes.CloudBlue.isDark)
        assertFalse(DefaultThemes.BlushPink.isDark)
        assertFalse(DefaultThemes.CloudPinkBlue.isDark)
        assertFalse(DefaultThemes.YellowCloudBlue.isDark)
        assertTrue(DefaultThemes.AquaDream.isDark)

        val cloudTokens = buildUniverseColorTokensFromTheme(DefaultThemes.CloudBlue)
        val pinkTokens = buildUniverseColorTokensFromTheme(DefaultThemes.BlushPink)
        val cloudPinkBlueTokens = buildUniverseColorTokensFromTheme(DefaultThemes.CloudPinkBlue)
        val yellowCloudBlueTokens = buildUniverseColorTokensFromTheme(DefaultThemes.YellowCloudBlue)
        assertEquals(DefaultThemes.CloudBlue.backgroundColor, cloudTokens.bg)
        assertEquals(DefaultThemes.BlushPink.backgroundColor, pinkTokens.bg)
        assertEquals(DefaultThemes.CloudPinkBlue.backgroundColor, cloudPinkBlueTokens.bg)
        assertEquals(DefaultThemes.YellowCloudBlue.backgroundColor, yellowCloudBlueTokens.bg)
        assertEquals(ThemeIllustrationId.CLOUD_PINK_BLUE, DefaultThemes.CloudPinkBlue.presetIllustration)
        assertEquals(ThemeIllustrationId.CLOUD_YELLOW_BLUE, DefaultThemes.YellowCloudBlue.presetIllustration)
    }

    @Test
    fun `ThemeStudioStore persists custom theme create rename duplicate and delete`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ThemeStudioStore.reset(context)

        val initial = ThemeStudioStore.load(context)
        val created = ThemeStudioStore.createNewCustomTheme(
            base = DefaultThemes.MidnightGalaxy,
            customName = "Biru Tengah Malam"
        )
        val afterCreate = ThemeStudioStore.upsertCustomTheme(context, initial, created, activateImmediately = true)
        assertEquals(created.id, afterCreate.activeThemeId)
        assertEquals(1, afterCreate.customThemes.size)

        val afterRename = ThemeStudioStore.renameCustomTheme(context, afterCreate, created.id, "Samudra Bintang")
        assertEquals("Samudra Bintang", afterRename.customThemes.first().name)

        val duplicate = ThemeStudioStore.duplicateTheme(afterRename.customThemes.first(), "Salinan Bintang")
        val afterDup = ThemeStudioStore.upsertCustomTheme(context, afterRename, duplicate, activateImmediately = false)
        assertEquals(2, afterDup.customThemes.size)

        val afterDelete = ThemeStudioStore.deleteCustomTheme(context, afterDup, created.id)
        assertEquals(1, afterDelete.customThemes.size)
        // Deleting active custom theme gracefully falls back to default built-in
        assertEquals(DefaultThemes.AQUA_DREAM_ID, afterDelete.activeThemeId)
    }

    @Test
    fun `resolveEffectiveLunariCustomization syncs non-destructively with active theme`() {
        val manual = LunariCustomizationConfig(
            outfit = LunariOutfit.CELESTIAL_CAPE,
            hat = LunariHat.CROWN,
            mantlePalette = LunariMantlePalette.ROSE_CORAL,
            aquariumTint = AquariumTintPreset.CLASSIC_WATER,
            ornament = LunariOrnament.MOON_CRESCENT,
            syncWithActiveTheme = false
        )

        val unsynced = resolveEffectiveLunariCustomization(manual, DefaultThemes.MidnightGalaxy)
        assertEquals(AquariumTintPreset.CLASSIC_WATER, unsynced.aquariumTint)
        assertEquals(LunariMantlePalette.ROSE_CORAL, unsynced.mantlePalette)

        val synced = resolveEffectiveLunariCustomization(
            manual.copy(syncWithActiveTheme = true),
            DefaultThemes.MidnightGalaxy
        )
        assertEquals(AquariumTintPreset.MIDNIGHT_ABYSS, synced.aquariumTint)
        assertEquals(LunariMantlePalette.ROYAL_BLUE, synced.mantlePalette)
        assertEquals(LunariOutfit.CELESTIAL_CAPE, synced.outfit)
        assertEquals(LunariHat.CROWN, synced.hat)

        // Turning sync off preserves manual preferences
        val restored = resolveEffectiveLunariCustomization(
            synced.copy(syncWithActiveTheme = false).let { manual },
            DefaultThemes.MidnightGalaxy
        )
        assertEquals(AquariumTintPreset.CLASSIC_WATER, restored.aquariumTint)
        assertEquals(LunariMantlePalette.ROSE_CORAL, restored.mantlePalette)
    }

    @Test
    fun `ThemeStudioScreen applies theme and creates custom theme in editor`() {
        var appliedThemeId = ""
        var savedCustomTheme: UniverseThemeDefinition? = null
        val state = ThemeStudioState()

        composeTestRule.setContent {
            MyLittleUniverseTheme(themeStudioState = state) {
                ThemeStudioScreen(
                    themeStudioState = state,
                    onApplyTheme = { appliedThemeId = it },
                    onSetDefaultTheme = {},
                    onSetReduceMotion = {},
                    onSaveCustomTheme = { theme, _ -> savedCustomTheme = theme },
                    onRenameCustomTheme = { _, _ -> },
                    onDuplicateTheme = {},
                    onDeleteCustomTheme = {},
                    onResetThemes = {},
                    onCopyCustomImage = { null },
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("theme_studio_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_gallery_list")
            .performScrollToNode(hasTestTag("theme_card_${DefaultThemes.MIDNIGHT_GALAXY_ID}"))
        composeTestRule.onNodeWithTag("apply_theme_${DefaultThemes.MIDNIGHT_GALAXY_ID}")
            .performScrollTo()
            .performClick()
        assertEquals(DefaultThemes.MIDNIGHT_GALAXY_ID, appliedThemeId)

        composeTestRule.onNodeWithTag("theme_gallery_list")
            .performScrollToNode(hasTestTag("create_custom_theme_button"))
        composeTestRule.onNodeWithTag("create_custom_theme_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("custom_theme_name_input").performTextReplacement("Senja Aquamarine")
        composeTestRule.onNodeWithTag("save_custom_theme_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertNotNull(savedCustomTheme)
        assertEquals("Senja Aquamarine", savedCustomTheme?.name)
    }

    @Test
    fun `LunariStudioScreen updates outfit hat prop sync and calls apply`() {
        var appliedConfig: LunariCustomizationConfig? = null

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                LunariStudioScreen(
                    savedCustomization = LunariCustomizationConfig(),
                    onApplyCustomization = { appliedConfig = it },
                    onResetCustomization = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("lunari_studio_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("wardrobe_item_outfit_${LunariOutfit.SAILOR_VEST.id}").performClick()
        composeTestRule.onNodeWithTag("wardrobe_cat_hat").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("wardrobe_item_hat_${LunariHat.CROWN.id}").performClick()
        composeTestRule.onNodeWithTag("lunari_theme_sync_switch").performClick()
        composeTestRule.onNodeWithTag("lunari_studio_apply_button").performClick()
        composeTestRule.waitForIdle()

        assertNotNull(appliedConfig)
        assertEquals(LunariOutfit.SAILOR_VEST, appliedConfig?.outfit)
        assertEquals(LunariHat.CROWN, appliedConfig?.hat)
        assertTrue(appliedConfig?.syncWithActiveTheme == true)
    }

    @Test
    fun `HomeScreen renders Aqua Dream sections and omits Music UI`() {
        val sampleState = UniverseUiState(
            profile = UserProfileEntity(displayName = "Anzilll"),
            journals = listOf(
                JournalEntryEntity(id = 1L, title = "Panggilan Alam", body = "Catatan tenang", dateMillis = 1730000000000L)
            ),
            articles = listOf(
                WritingEntryEntity(id = 2L, type = WritingTypes.ARTICLE, title = "who?", subtitle = "akuh", body = "Refleksi", category = "Esai")
            )
        )

        composeTestRule.setContent {
            MyLittleUniverseTheme {
                HomeScreen(
                    state = sampleState,
                    onOpenCreate = {},
                    onOpenJournalEditor = {},
                    onOpenJournalDetail = {},
                    onOpenMediaDetail = {},
                    onOpenArticleReader = {},
                    onOpenCollectionDetail = {},
                    onOpenLibrarySection = {},
                    onOpenExplore = {},
                    onOpenProductivity = {},
                    onOpenBrowser = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lunari_living_aquarium").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lunari's Aquarium").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tema").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lunari").assertIsDisplayed()

        // Ensure Music UI is strictly absent
        assertTrue(composeTestRule.onAllNodesWithText("Musik").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("Music").fetchSemanticsNodes().isEmpty())

        // Scroll to Bento section ("Jurnal & Esai" & "Pustaka & Buku")
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(androidx.compose.ui.test.hasText("Jurnal & Esai"))
        composeTestRule.onNodeWithText("Jurnal & Esai").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Pustaka & Buku").onFirst().assertIsDisplayed()

        // Scroll to studio cards
        composeTestRule.onNodeWithTag("home_screen")
            .performScrollToNode(hasTestTag("home_theme_studio_card"))
        composeTestRule.onNodeWithTag("home_theme_studio_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_lunari_studio_card").assertIsDisplayed()
    }
}
