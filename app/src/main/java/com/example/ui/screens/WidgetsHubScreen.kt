package com.example.ui.screens

import android.appwidget.AppWidgetManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.content.ExploreCatalog
import com.example.ui.UniverseUiState
import com.example.ui.components.EditorialTopBar
import com.example.ui.components.UniverseBackdrop
import com.example.ui.components.rememberSafeImagePicker
import com.example.ui.theme.LocalUniverseColors
import com.example.widgets.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val customColorSwatches = listOf(
    0xFF173D5CL,
    0xFF0E2942L,
    0xFF28587BL,
    0xFF2B3A67L,
    0xFF3E2C59L,
    0xFF214E49L,
    0xFF5A3D31L,
    0xFFB8D8EFL
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WidgetsHubScreen(
    state: UniverseUiState,
    onShowMessage: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val uColors = LocalUniverseColors.current
    val scope = rememberCoroutineScope()

    var selectedType by remember { mutableStateOf(PersuariWidgetType.CALENDAR) }
    var config by remember(selectedType) {
        mutableStateOf(WidgetPreferencesStore.loadTypeDefault(context, selectedType))
    }
    var installedCounts by remember {
        mutableStateOf(
            PersuariWidgetType.entries.associateWith {
                WidgetSyncManager.getInstalledWidgetCount(context, it)
            }
        )
    }
    var showManualGuide by remember { mutableStateOf(false) }
    var showManualPinDialog by remember { mutableStateOf(false) }
    var isRefreshingAi by remember { mutableStateOf(false) }
    var isSyncingAll by remember { mutableStateOf(false) }
    var previewInsight by remember {
        mutableStateOf(WidgetPreferencesStore.loadCachedInsight(context))
    }

    fun persistAndSyncConfig(updated: WidgetConfig) {
        val saved = WidgetPreferencesStore.saveTypeDefault(context, updated)
        config = saved
        val manager = AppWidgetManager.getInstance(context)
        if (manager != null) {
            val ids = WidgetSyncManager.getWidgetIdsForType(context, manager, saved.widgetType)
            ids.forEach { id ->
                WidgetPreferencesStore.saveForWidgetId(context, id, saved)
            }
        }
        WidgetSyncManager.refreshTypesAsync(context, saved.widgetType)
    }

    val bgPicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    WidgetPreferencesStore.stageWidgetBackgroundImage(context, uri)
                }
                res.onSuccess { path ->
                    persistAndSyncConfig(config.copy(customBgImagePath = path))
                    onShowMessage("Latar foto widget berhasil diperbarui.")
                }.onFailure { err ->
                    onShowMessage("Gagal memproses gambar widget: ${err.localizedMessage ?: "error"}")
                }
            }
        },
        onError = { msg -> onShowMessage(msg) }
    )

    if (showManualPinDialog) {
        AlertDialog(
            onDismissRequest = { showManualPinDialog = false },
            title = { Text("Pasang ${selectedType.title}") },
            text = {
                Text(
                    "Peluncur Android di perangkat ini memerlukan pemasangan widget secara manual:\n\n" +
                        "1. Tekan dan tahan area kosong di layar utama Android.\n" +
                        "2. Ketuk menu Widget.\n" +
                        "3. Cari Persuari lalu pilih \"${selectedType.title}\".\n" +
                        "4. Seret ke layar utama dan atur ukurannya sesuai kebutuhan."
                )
            },
            confirmButton = {
                TextButton(onClick = { showManualPinDialog = false }) {
                    Text("Mengerti")
                }
            }
        )
    }

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("widgets_hub_screen")
        ) {
            EditorialTopBar(
                title = "Persuari Widgets",
                subtitle = "Widget Native Layar Utama",
                onBack = onBack,
                actions = {
                    TextButton(
                        onClick = {
                            if (!isSyncingAll) {
                                scope.launch {
                                    isSyncingAll = true
                                    WidgetSyncManager.refreshWidgetsBlocking(context)
                                    installedCounts = PersuariWidgetType.entries.associateWith {
                                        WidgetSyncManager.getInstalledWidgetCount(context, it)
                                    }
                                    isSyncingAll = false
                                    onShowMessage("Seluruh widget Persuari telah diperbarui.")
                                }
                            }
                        },
                        modifier = Modifier.testTag("sync_all_widgets_button")
                    ) {
                        Text(
                            text = if (isSyncingAll) "Sinkron…" else "Sinkronkan",
                            style = MaterialTheme.typography.labelLarge,
                            color = uColors.primary
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero info & manual guide toggle
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Koleksi Widget Persuari",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = uColors.inkPrimary
                                )
                                Text(
                                    text = "6 widget native terhubung langsung dengan data lokal & Lunari.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = uColors.inkSecondary
                                )
                            }
                            TextButton(
                                onClick = { showManualGuide = !showManualGuide },
                                modifier = Modifier.testTag("toggle_widget_guide_button")
                            ) {
                                Text(if (showManualGuide) "Tutup Panduan" else "Cara Pasang")
                            }
                        }

                        AnimatedVisibility(visible = showManualGuide) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = uColors.sandSurface.copy(alpha = 0.7f),
                                border = BorderStroke(0.5.dp, uColors.hairlineBorder)
                            ) {
                                Text(
                                    text = "Cara memasang widget Persuari:\n" +
                                        "• Ketuk tombol \"Pasang ke Layar Utama\" di bawah pratinjau, atau\n" +
                                        "• Tekan lama ruang kosong di layar utama Android → Widget → Persuari → seret widget pilihanmu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = uColors.inkPrimary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                // 6-Widget Catalog Selector Chips
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PersuariWidgetType.entries.forEach { type ->
                        val isSelected = selectedType == type
                        val count = installedCounts[type] ?: 0
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedType = type },
                            modifier = Modifier.testTag("widget_type_chip_${type.id}"),
                            label = {
                                Text(
                                    text = if (count > 0) "${type.shortTitle} ($count)" else type.shortTitle,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                // Selected Widget Live Preview Card + Pin Action
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedType.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = uColors.inkPrimary
                                )
                                Text(
                                    text = selectedType.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = uColors.inkSecondary
                                )
                            }
                        }

                        // Real-time Widget Visual Preview
                        WidgetLivePreviewCard(
                            type = selectedType,
                            config = config,
                            state = state,
                            cachedInsight = previewInsight
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val pinned = WidgetSyncManager.requestPinWidget(context, selectedType)
                                    if (pinned) {
                                        onShowMessage("Permintaan pemasangan ${selectedType.title} dikirim ke layar utama.")
                                    } else {
                                        showManualPinDialog = true
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pin_widget_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.AddToHomeScreen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Pasang ke Layar Utama")
                            }

                            if (selectedType == PersuariWidgetType.DAILY_INSIGHT) {
                                OutlinedButton(
                                    onClick = {
                                        if (!isRefreshingAi) {
                                            scope.launch {
                                                isRefreshingAi = true
                                                val generated = WidgetSyncManager.generateAiDailyInsight(context)
                                                previewInsight = generated
                                                isRefreshingAi = false
                                                onShowMessage(
                                                    if (generated.isAiGenerated) "Insight AI Lunari diperbarui."
                                                    else "Insight harian diperbarui dari data lokal."
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("refresh_ai_insight_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isRefreshingAi) "Memproses…" else "Perbarui AI")
                                }
                            }
                        }
                    }
                }

                // Contextual Customization Panel
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kustomisasi ${selectedType.shortTitle}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = uColors.inkPrimary
                            )
                            TextButton(
                                onClick = {
                                    persistAndSyncConfig(WidgetPreferencesStore.defaultConfigFor(selectedType))
                                    onShowMessage("Pengaturan ${selectedType.shortTitle} dikembalikan ke default.")
                                },
                                modifier = Modifier.testTag("reset_widget_config_button")
                            ) {
                                Text("Reset")
                            }
                        }

                        // Privacy Guard Toggle (for Journal & Daily Insight)
                        if (selectedType.supportsPrivacyToggle) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = uColors.sandSurface.copy(alpha = 0.55f),
                                border = BorderStroke(0.5.dp, uColors.hairlineBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Lindungi Teks Sensitif di Layar Utama",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = uColors.inkPrimary
                                        )
                                        Text(
                                            text = "Sembunyikan isi catatan/detail pribadi kecuali kamu mengizinkan pratinjau.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = uColors.inkSecondary
                                        )
                                    }
                                    Switch(
                                        checked = config.privacyHideSensitiveText,
                                        onCheckedChange = {
                                            persistAndSyncConfig(config.copy(privacyHideSensitiveText = it))
                                        },
                                        modifier = Modifier.testTag("widget_privacy_switch")
                                    )
                                }
                            }
                        }

                        // Widget-specific options
                        if (selectedType.supportsJournalMode) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Konten Jurnal",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = uColors.inkPrimary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WidgetJournalContentMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = config.journalContentMode == mode,
                                            onClick = { persistAndSyncConfig(config.copy(journalContentMode = mode)) },
                                            label = { Text(mode.label) }
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedType.supportsTodoOptions) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Maksimal Tugas Ditampilkan: ${config.maxTodoItems}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = uColors.inkPrimary
                                    )
                                }
                                Slider(
                                    value = config.maxTodoItems.toFloat(),
                                    onValueChange = {
                                        persistAndSyncConfig(config.copy(maxTodoItems = it.roundToInt().coerceIn(2, 6)))
                                    },
                                    valueRange = 2f..6f,
                                    steps = 3
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Tampilkan tugas yang sudah selesai",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = uColors.inkPrimary
                                    )
                                    Switch(
                                        checked = config.showCompletedTodos,
                                        onCheckedChange = {
                                            persistAndSyncConfig(config.copy(showCompletedTodos = it))
                                        }
                                    )
                                }
                            }
                        }

                        if (selectedType.supportsGalleryOptions) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Sumber Foto Galeri",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = uColors.inkPrimary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WidgetGallerySource.entries.forEach { src ->
                                        FilterChip(
                                            selected = config.gallerySource == src,
                                            onClick = { persistAndSyncConfig(config.copy(gallerySource = src)) },
                                            label = { Text(src.label) }
                                        )
                                    }
                                }

                                if (config.gallerySource == WidgetGallerySource.SINGLE_PHOTO && state.photos.isNotEmpty()) {
                                    Text(
                                        text = "Pilih Foto",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = uColors.inkSecondary
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        state.photos.take(12).forEach { photo ->
                                            val chosen = config.selectedPhotoId == photo.id
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .border(
                                                        width = if (chosen) 2.5.dp else 1.dp,
                                                        color = if (chosen) uColors.primary else uColors.hairlineBorder,
                                                        shape = RoundedCornerShape(10.dp)
                                                    )
                                                    .clickable {
                                                        persistAndSyncConfig(config.copy(selectedPhotoId = photo.id))
                                                    }
                                            ) {
                                                AsyncImage(
                                                    model = File(photo.filePath),
                                                    contentDescription = photo.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                }

                                if (config.gallerySource == WidgetGallerySource.COLLECTION && state.collections.isNotEmpty()) {
                                    Text(
                                        text = "Pilih Koleksi",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = uColors.inkSecondary
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        state.collections.forEach { col ->
                                            FilterChip(
                                                selected = config.selectedCollectionId == col.id,
                                                onClick = { persistAndSyncConfig(config.copy(selectedCollectionId = col.id)) },
                                                label = { Text(col.title) }
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "Tata Letak Bingkai",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = uColors.inkPrimary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WidgetGalleryLayout.entries.forEach { layout ->
                                        FilterChip(
                                            selected = config.galleryLayout == layout,
                                            onClick = { persistAndSyncConfig(config.copy(galleryLayout = layout)) },
                                            label = { Text(layout.label) }
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedType.supportsLunariOptions) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Ekspresi & Suasana Lunari",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = uColors.inkPrimary
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WidgetLunariMoodPreset.entries.forEach { mood ->
                                        FilterChip(
                                            selected = config.lunariMoodPreset == mood,
                                            onClick = { persistAndSyncConfig(config.copy(lunariMoodPreset = mood)) },
                                            label = { Text(mood.label) }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = uColors.hairlineBorder)

                        // Theme Presets
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Tema & Gaya Visual",
                                style = MaterialTheme.typography.labelLarge,
                                color = uColors.inkPrimary
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WidgetThemePreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = config.themePreset == preset,
                                        onClick = { persistAndSyncConfig(config.copy(themePreset = preset)) },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }

                            if (config.themePreset == WidgetThemePreset.CUSTOM_COLOR) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    customColorSwatches.forEach { hex ->
                                        val selectedSwatch = config.customBgColorHex == hex
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex.toInt()))
                                                .border(
                                                    width = if (selectedSwatch) 3.dp else 1.dp,
                                                    color = if (selectedSwatch) uColors.primary else uColors.hairlineBorder,
                                                    shape = CircleShape
                                                )
                                                .clickable {
                                                    persistAndSyncConfig(config.copy(customBgColorHex = hex))
                                                }
                                        )
                                    }
                                }
                            }
                        }

                        // Custom Photo Background
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { bgPicker.launchGallery() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Wallpaper,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (config.customBgImagePath.isBlank()) "Latar Gambar Kustom"
                                    else "Ganti Latar Gambar"
                                )
                            }
                            if (config.customBgImagePath.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        persistAndSyncConfig(config.copy(customBgImagePath = ""))
                                        onShowMessage("Latar gambar kustom dihapus.")
                                    }
                                ) {
                                    Text("Hapus")
                                }
                            }
                        }

                        // Transparency Slider
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Opasitas Kartu: ${(config.transparencyAlpha * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = uColors.inkPrimary
                            )
                            Slider(
                                value = config.transparencyAlpha,
                                onValueChange = {
                                    persistAndSyncConfig(config.copy(transparencyAlpha = it.coerceIn(0.35f, 1.0f)))
                                },
                                valueRange = 0.35f..1.0f
                            )
                        }

                        // Tone Mode & Corner Shape
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Nada Warna", style = MaterialTheme.typography.labelLarge, color = uColors.inkPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    WidgetToneMode.entries.forEach { tone ->
                                        FilterChip(
                                            selected = config.toneMode == tone,
                                            onClick = { persistAndSyncConfig(config.copy(toneMode = tone)) },
                                            label = { Text(tone.label, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Bentuk Sudut", style = MaterialTheme.typography.labelLarge, color = uColors.inkPrimary)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WidgetCornerStyle.entries.forEach { corner ->
                                    FilterChip(
                                        selected = config.cornerStyle == corner,
                                        onClick = { persistAndSyncConfig(config.copy(cornerStyle = corner)) },
                                        label = { Text(corner.label) }
                                    )
                                }
                            }
                        }

                        // Bundled Font Style Selector
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tipografi Widget", style = MaterialTheme.typography.labelLarge, color = uColors.inkPrimary)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WidgetFontStyle.entries.forEach { font ->
                                    FilterChip(
                                        selected = config.fontStyle == font,
                                        onClick = { persistAndSyncConfig(config.copy(fontStyle = font)) },
                                        label = { Text(font.label) }
                                    )
                                }
                            }
                        }

                        // Header & Metadata visibility toggles
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Tampilkan Header Widget", style = MaterialTheme.typography.bodyMedium, color = uColors.inkPrimary)
                            Switch(
                                checked = config.showHeader,
                                onCheckedChange = { persistAndSyncConfig(config.copy(showHeader = it)) }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Tampilkan Metadata & Subjudul", style = MaterialTheme.typography.bodyMedium, color = uColors.inkPrimary)
                            Switch(
                                checked = config.showMetadata,
                                onCheckedChange = { persistAndSyncConfig(config.copy(showMetadata = it)) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun WidgetLivePreviewCard(
    type: PersuariWidgetType,
    config: WidgetConfig,
    state: UniverseUiState,
    cachedInsight: CachedDailyInsight?
) {
    val palette = remember(config) { WidgetBitmapRenderer.resolvePalette(config) }
    val cornerRadius = config.cornerStyle.radiusDp.dp
    val topColor = Color(palette.topColor).copy(alpha = config.transparencyAlpha)
    val bottomColor = Color(palette.bottomColor).copy(alpha = config.transparencyAlpha)
    val textPrimary = Color(palette.textPrimary)
    val textSecondary = Color(palette.textSecondary)
    val accent = Color(palette.accentColor)
    val fontFamily = when (config.fontStyle) {
        WidgetFontStyle.EDITORIAL_SERIF,
        WidgetFontStyle.CLASSIC_LITERARY -> FontFamily.Serif
        WidgetFontStyle.HANDWRITTEN -> FontFamily.Cursive
        WidgetFontStyle.ARCHIVE_MONO -> FontFamily.Monospace
        WidgetFontStyle.MODERN_SANS -> FontFamily.SansSerif
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .border(1.dp, Color(palette.borderColor), RoundedCornerShape(cornerRadius))
    ) {
        if (config.customBgImagePath.isNotBlank() && File(config.customBgImagePath).exists()) {
            AsyncImage(
                model = File(config.customBgImagePath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        if (config.customBgImagePath.isNotBlank()) {
                            listOf(topColor.copy(alpha = 0.62f), bottomColor.copy(alpha = 0.78f))
                        } else {
                            listOf(topColor, bottomColor)
                        }
                    )
                )
                .padding(14.dp)
        ) {
            when (type) {
                PersuariWidgetType.CALENDAR -> PreviewCalendarContent(config, state, textPrimary, textSecondary, accent)
                PersuariWidgetType.TODO -> PreviewTodoContent(config, state, textPrimary, textSecondary, accent)
                PersuariWidgetType.GALLERY -> PreviewGalleryContent(config, state, textPrimary, textSecondary)
                PersuariWidgetType.JOURNAL -> PreviewJournalContent(config, state, textPrimary, textSecondary, accent, fontFamily)
                PersuariWidgetType.LUNARI -> PreviewLunariContent(config, state, textPrimary, textSecondary, accent)
                PersuariWidgetType.DAILY_INSIGHT -> PreviewInsightContent(config, state, cachedInsight, textPrimary, textSecondary, accent)
            }
        }
    }
}

@Composable
private fun PreviewCalendarContent(
    config: WidgetConfig,
    state: UniverseUiState,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color
) {
    val cal = remember { Calendar.getInstance() }
    val monthLabel = remember {
        SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("id-ID")).format(cal.time)
            .replaceFirstChar { it.uppercase() }
    }
    val todayDay = cal.get(Calendar.DAY_OF_MONTH)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (config.showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(monthLabel, color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Hari Ini", color = accent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("Sn", "Sl", "Rb", "Km", "Jm", "Sb", "Mg").forEach {
                Text(it, color = textSecondary, fontSize = 10.sp)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            for (offset in -3..3) {
                val d = (todayDay + offset).coerceIn(1, 28)
                val isToday = offset == 0
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .then(if (isToday) Modifier.border(1.2.dp, accent, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = d.toString(),
                        color = if (isToday) accent else textPrimary,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp
                    )
                }
            }
        }
        if (config.showMetadata) {
            val todayMs = normalizeDayMillis(System.currentTimeMillis())
            val firstEv = state.calendarEvents.firstOrNull { normalizeDayMillis(it.dateMillis) == todayMs }
            Text(
                text = firstEv?.let { "• ${it.timeLabel} ${it.title}" }
                    ?: "Hari ini • ${state.calendarEvents.size} agenda tercatat di kalender",
                color = textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PreviewTodoContent(
    config: WidgetConfig,
    state: UniverseUiState,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color
) {
    val items = remember(state.todoTasks, config.showCompletedTodos, config.maxTodoItems) {
        val base = if (config.showCompletedTodos) state.todoTasks else state.todoTasks.filter { !it.isCompleted }
        base.take(config.maxTodoItems.coerceAtMost(4))
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (config.showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Tugas Hari Ini", color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("${state.todoTasks.count { !it.isCompleted }} aktif", color = accent, fontSize = 11.sp)
            }
        }
        if (items.isEmpty()) {
            Text(
                "Belum ada tugas aktif. Tambahkan dari halaman Produktivitas.",
                color = textSecondary,
                fontSize = 12.sp
            )
        } else {
            items.forEach { task ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (task.isCompleted) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        contentDescription = null,
                        tint = if (task.isCompleted) accent else textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = task.title,
                        color = if (task.isCompleted) textSecondary else textPrimary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewGalleryContent(
    config: WidgetConfig,
    state: UniverseUiState,
    textPrimary: Color,
    textSecondary: Color
) {
    val photo = remember(state.photos, config.gallerySource, config.selectedPhotoId) {
        val valid = state.photos.filter { it.filePath.isNotBlank() && File(it.filePath).exists() }
        when (config.gallerySource) {
            WidgetGallerySource.SINGLE_PHOTO -> valid.firstOrNull { it.id == config.selectedPhotoId } ?: valid.firstOrNull()
            WidgetGallerySource.FAVORITES -> valid.firstOrNull { it.isFavorite } ?: valid.firstOrNull()
            else -> valid.firstOrNull()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (photo != null) {
                AsyncImage(
                    model = File(photo.filePath),
                    contentDescription = photo.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.img_editorial_cover),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        if (config.showMetadata || config.galleryLayout == WidgetGalleryLayout.POLAROID_FRAME) {
            Text(
                text = photo?.title?.ifBlank { "Kenangan Persuari" } ?: "Arsip Foto Persuari (${config.gallerySource.label})",
                color = textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = config.galleryLayout.label,
                color = textSecondary,
                fontSize = 10.5.sp
            )
        }
    }
}

@Composable
private fun PreviewJournalContent(
    config: WidgetConfig,
    state: UniverseUiState,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
    fontFamily: FontFamily
) {
    val isSensitive = config.journalContentMode != WidgetJournalContentMode.PIKIRAN_HARI_INI
    val masked = isSensitive && config.privacyHideSensitiveText
    val title: String
    val body: String
    if (config.journalContentMode == WidgetJournalContentMode.PIKIRAN_HARI_INI) {
        val dayIdx = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % ExploreCatalog.dailyReflections.size
        title = "Renungan Hari Ini"
        body = "“${ExploreCatalog.dailyReflections[dayIdx]}”"
    } else if (masked) {
        title = "Catatan Pribadi Terjaga"
        body = "Pratinjau isi jurnal disembunyikan demi privasi.\nKetuk kartu untuk membaca di Persuari."
    } else {
        val j = state.journals.firstOrNull()
        title = j?.title?.ifBlank { "Jurnal Terbaru" } ?: "Belum ada jurnal"
        body = j?.let { WidgetSyncManager.snippetPlainText(it.body, 95) } ?: "Ketuk + Baru untuk menulis refleksi."
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (config.showHeader) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(config.journalContentMode.label.uppercase(), color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("+ Baru", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            text = title,
            color = textPrimary,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = body,
            color = textSecondary,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PreviewLunariContent(
    config: WidgetConfig,
    state: UniverseUiState,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color
) {
    val context = LocalContext.current
    val mascotBitmap = remember(config.lunariMoodPreset) {
        WidgetBitmapRenderer.renderLunariMascotBitmap(context, config.lunariMoodPreset, 132)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            bitmap = mascotBitmap.asImageBitmap(),
            contentDescription = "Lunari",
            modifier = Modifier.size(58.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = WidgetSyncManager.buildGreetingForTimeOfDay(state.profile.displayName),
                color = textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp
            )
            Text(
                text = "Ekspresi ${config.lunariMoodPreset.label} • siap menemani catatan & agendamu.",
                color = textSecondary,
                fontSize = 11.5.sp,
                maxLines = 2
            )
            if (config.showMetadata) {
                Text(
                    text = "Tanya Lunari • Buka Persuari",
                    color = accent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PreviewInsightContent(
    config: WidgetConfig,
    state: UniverseUiState,
    cachedInsight: CachedDailyInsight?,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color
) {
    val snapshot = remember(state, cachedInsight) {
        WidgetSnapshot(
            userName = state.profile.displayName,
            todos = state.todoTasks,
            events = state.calendarEvents,
            journals = state.journals,
            notes = state.notes,
            photos = state.photos,
            collectionCrossRefs = emptyMap(),
            cachedInsight = cachedInsight
        )
    }
    val resolved = remember(config, snapshot) {
        PersuariDailyInsightWidgetProvider.resolveGroundedDisplayInsight(config, snapshot)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (config.showHeader) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (resolved.isAiGenerated) "LUNARI AI INSIGHT" else "AI DAILY INSIGHT",
                    color = accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text("Diskusikan", color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            text = resolved.headline,
            color = textPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = resolved.detail,
            color = textSecondary,
            fontSize = 11.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (resolved.reflectionPrompt.isNotBlank()) {
            Text(
                text = resolved.reflectionPrompt,
                color = accent,
                fontSize = 11.sp,
                fontStyle = FontStyle.Italic,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
