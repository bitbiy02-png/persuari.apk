package com.example.ui.screens.iman

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.iman.QuranAyah
import com.example.data.iman.QuranDatasetState
import com.example.data.iman.QuranSequentialPlanner
import com.example.data.iman.QuranSurahCatalog
import com.example.data.iman.RuangImanStreakState
import com.example.data.iman.TanzilQuranRepository
import kotlinx.coroutines.launch

@Composable
internal fun QuranReaderScreen(
    streakState: RuangImanStreakState,
    palette: ImanPalette,
    onBack: () -> Unit,
    onOpenBrowser: (String) -> Unit,
    onBookmarkChanged: (Int, Int) -> Unit,
    onConfirmDailyBatch: () -> Unit,
    onConfirmBonusBatch: () -> Unit = {},
    onStartNewKhatam: () -> Unit = {},
    initialSurahNumber: Int? = null,
    startInDailyMissionMode: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var datasetState by remember { mutableStateOf<QuranDatasetState>(QuranDatasetState.Loading) }
    var isMissionMode by remember(startInDailyMissionMode) { mutableStateOf(startInDailyMissionMode) }
    var selectedSurah by remember(initialSurahNumber) {
        mutableIntStateOf((initialSurahNumber ?: streakState.lastSurahRead).coerceIn(1, 114))
    }
    var showSurahPicker by remember { mutableStateOf(false) }
    var surahSearchQuery by remember { mutableStateOf("") }
    var showTranslation by remember { mutableStateOf(true) }
    var showAttributionDialog by remember { mutableStateOf(false) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }

    val batchPlan = streakState.currentBatchPlan

    LaunchedEffect(Unit) {
        datasetState = TanzilQuranRepository.loadDataset(context)
    }

    val importUthmaniLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                datasetState = QuranDatasetState.Loading
                val result = context.contentResolver.openInputStream(uri)?.use { stream ->
                    TanzilQuranRepository.importVerifiedUthmaniStream(context, stream)
                } ?: QuranDatasetState.IntegrityError("Tidak dapat membuka berkas yang dipilih.")
                datasetState = result
                statusFeedback = if (result is QuranDatasetState.Ready) {
                    "Teks Utsmani terverifikasi (${result.totalVerses} ayat) dan tersimpan offline."
                } else null
            }
        }
    }

    val importTranslationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = context.contentResolver.openInputStream(uri)?.use { stream ->
                    TanzilQuranRepository.importTranslationStream(context, stream)
                } ?: Result.failure(IllegalStateException("Tidak dapat membuka berkas terjemahan."))
                res.onSuccess {
                    statusFeedback = "Terjemahan berhasil disimpan untuk akses offline."
                    datasetState = TanzilQuranRepository.loadDataset(context)
                }.onFailure { err ->
                    statusFeedback = err.localizedMessage ?: "Gagal mengimpor terjemahan."
                }
            }
        }
    }

    if (showAttributionDialog) {
        AlertDialog(
            onDismissRequest = { showAttributionDialog = false },
            containerColor = palette.ivoryCard,
            title = { Text("Sumber & Lisensi Al-Qur'an", color = palette.inkPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = TanzilQuranRepository.MUSHAF_EDITION_LABEL,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkPrimary
                    )
                    Text(
                        text = (datasetState as? QuranDatasetState.Ready)?.copyrightNotice
                            ?: TanzilQuranRepository.DEFAULT_COPYRIGHT_NOTICE,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    if (datasetState is QuranDatasetState.Ready) {
                        Text(
                            text = "Checksum SHA-256: ${(datasetState as QuranDatasetState.Ready).sha256Short}...",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                    }
                    TextButton(onClick = {
                        showAttributionDialog = false
                        onOpenBrowser(TanzilQuranRepository.TANZIL_HOME_URL)
                    }) {
                        Text("Kunjungi tanzil.net", color = palette.accentBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAttributionDialog = false }) {
                    Text("Tutup", color = palette.accentBlue)
                }
            }
        )
    }

    if (showSurahPicker) {
        val filteredSurahs = remember(surahSearchQuery) {
            QuranSurahCatalog.search(surahSearchQuery)
        }
        AlertDialog(
            onDismissRequest = { showSurahPicker = false },
            containerColor = palette.ivoryCard,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cari & Pilih Surah (114)", color = palette.inkPrimary, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = surahSearchQuery,
                        onValueChange = { surahSearchQuery = it },
                        placeholder = { Text("Nama surah, arti, atau nomor...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quran_surah_search_input")
                    )
                }
            },
            text = {
                if (filteredSurahs.isEmpty()) {
                    Text(
                        text = "Tidak ada surah yang cocok dengan \"$surahSearchQuery\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        items(filteredSurahs, key = { it.number }) { meta ->
                            val isCurrent = !isMissionMode && meta.number == selectedSurah
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        isMissionMode = false
                                        selectedSurah = meta.number
                                        onBookmarkChanged(meta.number, 1)
                                        showSurahPicker = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                                    .testTag("quran_surah_row_${meta.number}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${meta.number}. ${meta.latinName}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isCurrent) palette.accentBlue else palette.inkPrimary
                                    )
                                    Text(
                                        text = "${meta.indonesianMeaning} • ${meta.revelationType} • ${meta.ayahCount} ayat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary
                                    )
                                }
                                Text(
                                    text = meta.arabicName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.inkPrimary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSurahPicker = false }) {
                    Text("Tutup", color = palette.accentBlue)
                }
            }
        )
    }

    val currentSurahMeta = remember(selectedSurah) { QuranSurahCatalog.byNumber(selectedSurah) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("quran_reader_screen")
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            ImanSubScreenHeader(
                title = if (isMissionMode) "Misi 20 Ayat" else "Al-Qur'an",
                subtitle = if (isMissionMode) {
                    "Hari ke-${batchPlan.dayNumber}/${batchPlan.totalDays} • ${batchPlan.rangeLabel}"
                } else {
                    "${currentSurahMeta.number}. ${currentSurahMeta.latinName} • ${currentSurahMeta.ayahCount} ayat"
                },
                palette = palette,
                onBack = onBack,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { showSurahPicker = true },
                            modifier = Modifier.testTag("quran_open_surah_picker_button")
                        ) {
                            Text("114 Surah", color = palette.accentBlue, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(
                            onClick = { showAttributionDialog = true },
                            modifier = Modifier.testTag("quran_attribution_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Info sumber Tanzil",
                                tint = palette.inkPrimary
                            )
                        }
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = isMissionMode,
                    onClick = { isMissionMode = true },
                    label = { Text("Misi 20 Ayat") },
                    modifier = Modifier.testTag("quran_mode_mission_chip")
                )
                FilterChip(
                    selected = !isMissionMode,
                    onClick = { isMissionMode = false },
                    label = { Text("Jelajah Surah") },
                    modifier = Modifier.testTag("quran_mode_surah_chip")
                )
                val readyState = datasetState as? QuranDatasetState.Ready
                if (readyState != null && readyState.hasTranslation) {
                    FilterChip(
                        selected = showTranslation,
                        onClick = { showTranslation = !showTranslation },
                        label = { Text("Terjemah") }
                    )
                }
            }
            if (!statusFeedback.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = statusFeedback.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentBlue
                )
            }
        }

        when (val state = datasetState) {
            is QuranDatasetState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = palette.accentBlue)
                        Text("Memeriksa data lokal Tanzil...", color = palette.inkSecondary)
                    }
                }
            }

            is QuranDatasetState.NotAvailable,
            is QuranDatasetState.IntegrityError -> {
                val message = when (state) {
                    is QuranDatasetState.NotAvailable -> state.reason
                    is QuranDatasetState.IntegrityError -> state.reason
                    else -> ""
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = palette.ivoryCard,
                            border = BorderStroke(1.dp, palette.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = palette.accentLavender,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = if (state is QuranDatasetState.IntegrityError) {
                                        "Integritas Berkas Tidak Cocok"
                                    } else {
                                        "Data Al-Qur'an Belum Tersedia Offline"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.inkPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("quran_integrity_notice")
                                )

                                Button(
                                    onClick = {
                                        scope.launch {
                                            datasetState = QuranDatasetState.Loading
                                            datasetState = TanzilQuranRepository.downloadFromTanzilOfficial(context)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accentBlue,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("quran_download_tanzil_button")
                                ) {
                                    Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Unduh Resmi dari Tanzil.net", fontWeight = FontWeight.SemiBold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        importUthmaniLauncher.launch(arrayOf("text/plain", "*/*"))
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, palette.accentBlue),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("quran_import_file_button")
                                ) {
                                    Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Impor quran-uthmani.txt Lokal", color = palette.accentBlue)
                                }

                                TextButton(
                                    onClick = { onOpenBrowser(TanzilQuranRepository.TANZIL_DOWNLOAD_PAGE_URL) }
                                ) {
                                    Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.inkSecondary)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Buka tanzil.net/download/", color = palette.inkSecondary)
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = palette.blueCard,
                            border = BorderStroke(1.dp, palette.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Atribusi Sumber",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = TanzilQuranRepository.DEFAULT_COPYRIGHT_NOTICE,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            is QuranDatasetState.Ready -> {
                if (!isMissionMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { showSurahPicker = true },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.ivoryCard,
                            border = BorderStroke(1.dp, palette.cardBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(
                                    text = "${currentSurahMeta.number}. ${currentSurahMeta.latinName}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = "${currentSurahMeta.revelationType} • ${currentSurahMeta.ayahCount} ayat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }

                        if (!state.hasTranslation) {
                            OutlinedButton(
                                onClick = { importTranslationLauncher.launch(arrayOf("text/plain", "*/*")) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("+ Terjemah", fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                val versesToRender: List<QuranAyah> = remember(isMissionMode, selectedSurah, batchPlan, state) {
                    if (isMissionMode) {
                        QuranSequentialPlanner.sliceVerses(state, batchPlan)
                    } else {
                        state.versesBySurah[selectedSurah].orEmpty()
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("quran_verses_list"),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isMissionMode) {
                        item(key = "mission_khatam_banner") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = palette.blueCard,
                                border = BorderStroke(1.dp, palette.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quran_daily_batch_banner")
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
                                        Text(
                                            text = if (streakState.isKhatamReached) {
                                                "Alhamdulillah, Khatam!"
                                            } else {
                                                "Target Hari ke-${batchPlan.dayNumber} dari ${batchPlan.totalDays}"
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = if (streakState.isKhatamReached) "100%" else "${batchPlan.verseCount} ayat",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = palette.accentBlue
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { streakState.khatamProgressFraction },
                                        color = palette.accentBlue,
                                        trackColor = palette.cardBorder,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50))
                                    )
                                    Text(
                                        text = if (streakState.isKhatamReached) {
                                            "Seluruh 6.236 ayat telah kamu selesaikan (${streakState.khatamCount}x Khatam)."
                                        } else {
                                            "Progres Khatam: ${streakState.sequentialVersesRead}/6.236 ayat • Sisa ${streakState.remainingDaysToKhatam} hari"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                        }

                        if (streakState.isKhatamReached) {
                            item(key = "khatam_celebration") {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = palette.ivoryCard,
                                    border = BorderStroke(1.2.dp, palette.accentBlue.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.EmojiEvents,
                                            contentDescription = "Khatam Al-Qur'an",
                                            tint = palette.accentBlue,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = "Selamat Khatam Al-Qur'an!",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = "Kamu telah menyelesaikan pembacaan berurutan dari Surah Al-Fatihah hingga Surah An-Nas.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = onStartNewKhatam,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.accentBlue,
                                                contentColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("quran_start_new_khatam_button")
                                        ) {
                                            Text("Mulai Putaran Khatam Baru (Al-Fatihah)", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    itemsIndexed(
                        items = versesToRender,
                        key = { _, ayah -> "${ayah.surah}_${ayah.ayah}" }
                    ) { index, ayah ->
                        val prevSurah = versesToRender.getOrNull(index - 1)?.surah
                        if (isMissionMode && ayah.surah != prevSurah) {
                            val segMeta = QuranSurahCatalog.byNumber(ayah.surah)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.lavenderCard,
                                border = BorderStroke(1.dp, palette.cardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${segMeta.number}. ${segMeta.latinName} (${segMeta.indonesianMeaning})",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = segMeta.arabicName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.accentLavender
                                    )
                                }
                            }
                        }

                        val isBookmarked = streakState.lastSurahRead == ayah.surah &&
                            streakState.lastAyahRead == ayah.ayah
                        val ayahTranslation = state.translationsBySurah[ayah.surah]?.get(ayah.ayah)

                        Surface(
                            onClick = { onBookmarkChanged(ayah.surah, ayah.ayah) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isBookmarked) palette.blueCard else palette.ivoryCard,
                            border = BorderStroke(
                                if (isBookmarked) 1.5.dp else 1.dp,
                                if (isBookmarked) palette.accentBlue else palette.cardBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${ayah.surah}:${ayah.ayah}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.accentBlue
                                    )
                                    if (isBookmarked) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.Bookmark,
                                                contentDescription = "Penanda terakhir dibaca",
                                                tint = palette.accentBlue,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text("Penanda", style = MaterialTheme.typography.labelSmall, color = palette.accentBlue)
                                        }
                                    }
                                }
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    Text(
                                        text = ayah.text,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontSize = 24.sp,
                                            lineHeight = 42.sp
                                        ),
                                        color = palette.inkPrimary,
                                        textAlign = TextAlign.Right,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (showTranslation && ayahTranslation != null) {
                                    Text(
                                        text = ayahTranslation,
                                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                        color = palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }

                    item(key = "quran_bottom_actions") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!isMissionMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            if (selectedSurah > 1) {
                                                selectedSurah -= 1
                                                onBookmarkChanged(selectedSurah, 1)
                                            }
                                        },
                                        enabled = selectedSurah > 1,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("← Surah Sebelumnya", maxLines = 1, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            if (selectedSurah < 114) {
                                                selectedSurah += 1
                                                onBookmarkChanged(selectedSurah, 1)
                                            }
                                        },
                                        enabled = selectedSurah < 114,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Surah Berikutnya →", maxLines = 1, fontSize = 12.sp)
                                    }
                                }
                            }

                            if (!streakState.isKhatamReached) {
                                if (!streakState.todayCompleted) {
                                    Button(
                                        onClick = onConfirmDailyBatch,
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accentBlue,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .testTag("quran_complete_page_button")
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = when {
                                                streakState.isRecoveryAvailable ->
                                                    "Selesai Baca 20 Ayat Pemulihan (${streakState.recoveryPagesCompleted}/${streakState.recoveryTargetPages})"
                                                batchPlan.isFinalKhatamBatch ->
                                                    "Selesai ${batchPlan.verseCount} Ayat & Khatam!"
                                                else ->
                                                    "Selesai Baca ${batchPlan.verseCount} Ayat Hari Ini"
                                            },
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onConfirmBonusBatch,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, palette.accentBlue),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .testTag("quran_complete_bonus_batch_button")
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Tandai ${batchPlan.verseCount} Ayat Berikutnya Selesai",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "${state.sourceLabel} • tanzil.net (CC BY 3.0)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenBrowser(TanzilQuranRepository.TANZIL_HOME_URL) }
                            )
                        }
                    }
                }
            }
        }
    }
}
