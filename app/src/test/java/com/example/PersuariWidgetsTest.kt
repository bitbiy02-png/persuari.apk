package com.example

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CalendarEventEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.data.local.TodoPriorities
import com.example.data.local.TodoTaskEntity
import com.example.data.local.UniverseDatabase
import com.example.ui.UniverseUiState
import com.example.ui.navigation.Routes
import com.example.ui.screens.PersonalizationSettingsScreen
import com.example.ui.screens.WidgetsHubScreen
import com.example.ui.screens.normalizeDayMillis
import com.example.ui.theme.AppAppearanceSettings
import com.example.widgets.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersuariWidgetsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            val db = UniverseDatabase.getInstance(context)
            db.clearAllTables()
        }
        PersuariWidgetType.entries.forEach {
            WidgetPreferencesStore.saveTypeDefault(context, WidgetPreferencesStore.defaultConfigFor(it))
        }
    }

    @Test
    fun `all 6 Persuari widget providers and boot receiver are registered in manifest`() {
        val pm = context.packageManager
        val providers = listOf(
            PersuariCalendarWidgetProvider::class.java,
            PersuariTodoWidgetProvider::class.java,
            PersuariGalleryWidgetProvider::class.java,
            PersuariJournalWidgetProvider::class.java,
            PersuariLunariWidgetProvider::class.java,
            PersuariDailyInsightWidgetProvider::class.java
        )
        providers.forEach { clazz ->
            val info = runCatching { pm.getReceiverInfo(ComponentName(context, clazz), 0) }.getOrNull()
            assertNotNull("Missing receiver registration for ${clazz.simpleName}", info)
        }
        val bootInfo = runCatching {
            pm.getReceiverInfo(ComponentName(context, PersuariWidgetBootReceiver::class.java), 0)
        }.getOrNull()
        assertNotNull("Missing PersuariWidgetBootReceiver", bootInfo)
    }

    @Test
    fun `deep link builder round-trips route and Lunari chat target cleanly`() {
        val routeIntent = WidgetDeepLinks.buildOpenRouteIntent(context, Routes.PRODUCTIVITY, "todo_widget")
        val parsedRoute = WidgetDeepLinks.extractTarget(routeIntent)
        assertNotNull(parsedRoute)
        assertEquals(Routes.PRODUCTIVITY, parsedRoute?.route)
        assertFalse(parsedRoute!!.openLunariChat)

        WidgetDeepLinks.clearTarget(routeIntent)
        assertNull(WidgetDeepLinks.extractTarget(routeIntent))

        val lunariIntent = WidgetDeepLinks.buildOpenLunariChatIntent(context, "lunari_widget")
        val parsedChat = WidgetDeepLinks.extractTarget(lunariIntent)
        assertNotNull(parsedChat)
        assertTrue(parsedChat!!.openLunariChat)
    }

    @Test
    fun `todo widget broadcast action toggles task completion directly in Room DB`() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        val dao = UniverseDatabase.getInstance(context).todoTaskDao()
        val taskId = dao.insert(
            TodoTaskEntity(
                title = "Rapikan meja belajar",
                category = "Fokus",
                priority = TodoPriorities.HIGH,
                dueDateMillis = normalizeDayMillis(System.currentTimeMillis()),
                isCompleted = false
            )
        )

        val provider = PersuariTodoWidgetProvider()
        val toggleIntent = Intent(context, PersuariTodoWidgetProvider::class.java).apply {
            action = PersuariTodoWidgetProvider.ACTION_TOGGLE_TODO
            putExtra(PersuariTodoWidgetProvider.EXTRA_TASK_ID, taskId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 42)
        }
        provider.onReceive(context, toggleIntent)

        // Wait briefly for coroutine on IO dispatcher to commit Room update
        var updated = dao.getById(taskId)
        var attempts = 0
        while (updated?.isCompleted == false && attempts < 25) {
            kotlinx.coroutines.delay(50)
            updated = dao.getById(taskId)
            attempts++
        }
        assertNotNull(updated)
        assertTrue(updated!!.isCompleted)
        assertTrue(updated.completedAt > 0L)
    }

    @Test
    fun `calendar widget navigation and day selection persist across actions`() {
        val provider = PersuariCalendarWidgetProvider()
        val widgetId = 77

        provider.onReceive(
            context,
            Intent(context, PersuariCalendarWidgetProvider::class.java).apply {
                action = PersuariCalendarWidgetProvider.ACTION_NEXT_MONTH
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
        )
        assertEquals(1, WidgetPreferencesStore.getCalendarMonthOffset(context, widgetId))

        provider.onReceive(
            context,
            Intent(context, PersuariCalendarWidgetProvider::class.java).apply {
                action = PersuariCalendarWidgetProvider.ACTION_PREV_MONTH
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
        )
        assertEquals(0, WidgetPreferencesStore.getCalendarMonthOffset(context, widgetId))

        val customDay = normalizeDayMillis(System.currentTimeMillis() + 86_400_000L * 3)
        provider.onReceive(
            context,
            Intent(context, PersuariCalendarWidgetProvider::class.java).apply {
                action = PersuariCalendarWidgetProvider.ACTION_SELECT_DAY
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(PersuariCalendarWidgetProvider.EXTRA_DAY_MILLIS, customDay)
            }
        )
        assertEquals(customDay, WidgetPreferencesStore.getCalendarSelectedDayMillis(context, widgetId))

        provider.onReceive(
            context,
            Intent(context, PersuariCalendarWidgetProvider::class.java).apply {
                action = PersuariCalendarWidgetProvider.ACTION_RESET_TODAY
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
        )
        assertEquals(0, WidgetPreferencesStore.getCalendarMonthOffset(context, widgetId))
        assertEquals(
            normalizeDayMillis(System.currentTimeMillis()),
            WidgetPreferencesStore.getCalendarSelectedDayMillis(context, widgetId)
        )
    }

    @Test
    fun `daily insight and journal defaults enforce strict privacy masking and grounded data`() {
        val todayMs = normalizeDayMillis(System.currentTimeMillis())
        val emptySnapshot = WidgetSnapshot(
            userName = "Alya",
            todos = emptyList(),
            events = emptyList(),
            journals = emptyList(),
            notes = emptyList(),
            photos = emptyList(),
            collectionCrossRefs = emptyMap(),
            cachedInsight = null
        )
        val emptyInsight = WidgetSyncManager.computeLocalGroundedInsight(emptySnapshot)
        assertTrue(emptyInsight.headline.contains("tenang", ignoreCase = true))
        assertTrue(emptyInsight.detail.contains("Belum ada jadwal", ignoreCase = true))

        val populatedSnapshot = emptySnapshot.copy(
            events = listOf(
                CalendarEventEntity(
                    id = 1L,
                    title = "Bimbingan Skripsi Rahasia",
                    dateMillis = todayMs,
                    timeLabel = "10:00"
                )
            ),
            todos = listOf(
                TodoTaskEntity(
                    id = 2L,
                    title = "Kirim Draf Bab 3",
                    priority = TodoPriorities.HIGH,
                    dueDateMillis = todayMs
                )
            ),
            journals = listOf(
                JournalEntryEntity(
                    id = 3L,
                    title = "Catatan Hati Pribadi",
                    body = "Aku merasa sedikit gugup namun bersemangat.",
                    dateMillis = todayMs
                )
            )
        )

        val defaultInsightConfig = WidgetPreferencesStore.defaultConfigFor(PersuariWidgetType.DAILY_INSIGHT)
        assertTrue(defaultInsightConfig.privacyHideSensitiveText)
        val maskedInsight = PersuariDailyInsightWidgetProvider.resolveGroundedDisplayInsight(
            defaultInsightConfig,
            populatedSnapshot
        )
        assertFalse(maskedInsight.detail.contains("Bimbingan Skripsi Rahasia"))
        assertTrue(maskedInsight.headline.contains("1 agenda"))
        assertTrue(maskedInsight.headline.contains("1 tugas"))

        val unmaskedInsight = PersuariDailyInsightWidgetProvider.resolveGroundedDisplayInsight(
            defaultInsightConfig.copy(privacyHideSensitiveText = false),
            populatedSnapshot
        )
        assertTrue(unmaskedInsight.detail.contains("Bimbingan Skripsi Rahasia"))
        assertTrue(unmaskedInsight.detail.contains("Kirim Draf Bab 3"))

        val defaultJournalConfig = WidgetPreferencesStore.defaultConfigFor(PersuariWidgetType.JOURNAL)
        assertTrue(defaultJournalConfig.privacyHideSensitiveText)
    }

    @Test
    fun `gallery bitmap renderer strictly downsamples large images and resolves photo pools`() {
        val tempDir = File(context.cacheDir, "widget_test_photos").apply { mkdirs() }
        val bigFile = File(tempDir, "large_sample.jpg")
        val largeBmp = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        FileOutputStream(bigFile).use { fos ->
            largeBmp.compress(Bitmap.CompressFormat.JPEG, 85, fos)
        }
        largeBmp.recycle()

        val rendered = WidgetBitmapRenderer.decodeBoundedRoundedBitmap(
            filePath = bigFile.absolutePath,
            targetWidthPx = 420,
            targetHeightPx = 300,
            cornerRadiusPx = 24f
        )
        assertNotNull(rendered)
        assertTrue(rendered!!.width <= 440)
        assertTrue(rendered.height <= 440)
        rendered.recycle()

        val favPhoto = MediaItemEntity(
            id = 10L,
            type = MediaTypes.PHOTO,
            title = "Senja Danau",
            filePath = bigFile.absolutePath,
            isFavorite = true
        )
        val normalPhoto = MediaItemEntity(
            id = 11L,
            type = MediaTypes.PHOTO,
            title = "Pagi Kota",
            filePath = bigFile.absolutePath,
            isFavorite = false
        )
        val snapshot = WidgetSnapshot(
            userName = "Alya",
            todos = emptyList(),
            events = emptyList(),
            journals = emptyList(),
            notes = emptyList(),
            photos = listOf(normalPhoto, favPhoto),
            collectionCrossRefs = emptyMap(),
            cachedInsight = null
        )

        val favPool = PersuariGalleryWidgetProvider.resolvePhotoPool(
            WidgetConfig(widgetType = PersuariWidgetType.GALLERY, gallerySource = WidgetGallerySource.FAVORITES),
            snapshot
        )
        assertEquals(listOf(favPhoto), favPool)

        val allPool = PersuariGalleryWidgetProvider.resolvePhotoPool(
            WidgetConfig(widgetType = PersuariWidgetType.GALLERY, gallerySource = WidgetGallerySource.ALL_PHOTOS),
            snapshot
        )
        assertEquals(2, allPool.size)

        val singlePool = PersuariGalleryWidgetProvider.resolvePhotoPool(
            WidgetConfig(
                widgetType = PersuariWidgetType.GALLERY,
                gallerySource = WidgetGallerySource.SINGLE_PHOTO,
                selectedPhotoId = 11L
            ),
            snapshot
        )
        assertEquals(listOf(normalPhoto), singlePool)
    }

    @Test
    fun `PersonalizationSettingsScreen exposes Persuari Widgets shortcut row`() {
        var widgetsClicked = false
        composeTestRule.setContent {
            PersonalizationSettingsScreen(
                appearance = AppAppearanceSettings(),
                onSelectThemeMode = {},
                onSelectAccentStyle = {},
                onSelectAtmosphereStyle = {},
                onSelectTypographyScale = {},
                onTogglePageFlipAnimation = {},
                onResetDefault = {},
                onOpenVoiceSettings = {},
                onOpenProfileEdit = {},
                onOpenBackup = {},
                onOpenWidgetsHub = { widgetsClicked = true },
                onBack = {}
            )
        }

        composeTestRule.onNodeWithTag("open_widgets_hub_row").performScrollTo().performClick()
        assertTrue(widgetsClicked)
    }

    @Test
    fun `WidgetsHubScreen renders all 6 widget types and persists customization toggles`() {
        composeTestRule.setContent {
            WidgetsHubScreen(
                state = UniverseUiState(),
                onShowMessage = {},
                onBack = {}
            )
        }

        composeTestRule.onNodeWithTag("widgets_hub_screen").assertIsDisplayed()
        PersuariWidgetType.entries.forEach { type ->
            composeTestRule.onNodeWithTag("widget_type_chip_${type.id}").assertIsDisplayed()
        }

        // Switch to Journal widget and verify privacy guard toggle updates persistent config
        composeTestRule.onNodeWithTag("widget_type_chip_journal").performClick()
        composeTestRule.onNodeWithText("Persuari Journal").assertIsDisplayed()
        composeTestRule.onNodeWithTag("widget_privacy_switch").performScrollTo().performClick()

        val savedJournalCfg = WidgetPreferencesStore.loadTypeDefault(context, PersuariWidgetType.JOURNAL)
        assertFalse(savedJournalCfg.privacyHideSensitiveText)

        // Switch to Daily Insight and verify AI refresh button exists
        composeTestRule.onNodeWithTag("widget_type_chip_daily_insight").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("refresh_ai_insight_button").performScrollTo().assertIsDisplayed()
    }
}
