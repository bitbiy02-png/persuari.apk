package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.JournalEntryEntity
import com.example.data.local.NoteFolderEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val journalMoods = listOf("Tenang", "Syukur", "Reflektif", "Seimbang", "Rindu", "Terinspirasi")

private fun moodIconFor(mood: String): ImageVector = when (mood.lowercase()) {
    "tenang", "calm" -> Icons.Outlined.WbSunny
    "syukur", "grateful" -> Icons.Outlined.FilterVintage
    "reflektif", "pensive" -> Icons.Outlined.CloudQueue
    "seimbang", "balanced" -> Icons.Outlined.SelfImprovement
    "rindu" -> Icons.Outlined.NightsStay
    "terinspirasi" -> Icons.Outlined.AutoAwesome
    else -> Icons.Outlined.MenuBook
}

private fun formatDayAndTime(millis: Long): String {
    val sdf = SimpleDateFormat("EEEE, HH:mm", Locale.forLanguageTag("id-ID"))
    return sdf.format(Date(millis)).replaceFirstChar { it.uppercase() }
}

/**
 * Editorial Journal Composer modeled after the right-hand "Reflect" screen in the reference image:
 * serene warm alabaster / adaptive dark paper canvas, centered top bar with "Simpan" pill,
 * clean date line, serif title, mood pill chips, rich text toolbar, and floating dark-frosted pill dock.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalEditorScreen(
    existingEntry: JournalEntryEntity?,
    onSave: (id: Long, title: String, body: String, dateMillis: Long, mood: String, tags: String, isFavorite: Boolean) -> Unit,
    onDelete: ((Long) -> Unit)?,
    onBack: () -> Unit,
    noteFolders: List<NoteFolderEntity> = emptyList(),
    onCopyImageUri: suspend (Uri) -> String? = { null },
    onCopyMultipleUris: suspend (List<Uri>) -> List<String> = { emptyList() },
    onSaveRich: (
        id: Long,
        title: String,
        body: String,
        dateMillis: Long,
        mood: String,
        tags: String,
        isFavorite: Boolean,
        coverImagePath: String?,
        coverConfigJson: String?,
        collagesJson: String?,
        folderId: Long?,
        isPinned: Boolean?
    ) -> Unit = { id, title, body, dateMillis, mood, tags, isFavorite, _, _, _, _, _ ->
        onSave(id, title, body, dateMillis, mood, tags, isFavorite)
    },
    onAutosave: (suspend (
        id: Long,
        title: String,
        body: String,
        dateMillis: Long,
        mood: String,
        tags: String,
        isFavorite: Boolean,
        coverImagePath: String?,
        coverConfigJson: String?,
        collagesJson: String?,
        folderId: Long?,
        isPinned: Boolean?
    ) -> Long?)? = null
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current
    val appearance = LocalUniverseAppearance.current

    var draftEntryId by remember(existingEntry?.id) { mutableLongStateOf(existingEntry?.id ?: 0L) }
    var title by remember(existingEntry?.id) { mutableStateOf(existingEntry?.title ?: "") }
    var dateMillis by remember(existingEntry?.id) {
        mutableLongStateOf(existingEntry?.dateMillis ?: System.currentTimeMillis())
    }
    var mood by remember(existingEntry?.id) { mutableStateOf(existingEntry?.mood ?: "") }
    var tags by remember(existingEntry?.id) { mutableStateOf(existingEntry?.tags ?: "") }
    var isFavorite by remember(existingEntry?.id) { mutableStateOf(existingEntry?.isFavorite ?: false) }
    var isPinned by remember(existingEntry?.id) { mutableStateOf(existingEntry?.isPinned ?: false) }
    var selectedFolderId by remember(existingEntry?.id) { mutableStateOf(existingEntry?.folderId) }

    val workspace = rememberLunariWorkspaceState(
        key = existingEntry?.id,
        initialBody = existingEntry?.body ?: "",
        initialCoverJson = existingEntry?.coverConfigJson,
        initialCoverImagePath = existingEntry?.coverImagePath.orEmpty(),
        initialCollagesJson = existingEntry?.collagesJson
    )
    val richState = workspace.primaryRichState

    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showTagsInput by remember(existingEntry?.id) {
        mutableStateOf(existingEntry?.tags?.isNotBlank() == true)
    }
    var showCoverStudio by remember { mutableStateOf(false) }
    var showCollageStudio by remember { mutableStateOf(false) }
    var editingCollage by remember { mutableStateOf<CollageBlockData?>(null) }
    var autosaveStatus by remember { mutableStateOf("") }

    // Silent Debounced Autosave
    val bodySnapshot = workspace.encodeBody()
    val coverSnapshot = workspace.encodeCoverJson()
    val collagesSnapshot = workspace.encodeCollagesJson()
    var hasInitializedAutosave by remember(existingEntry?.id) { mutableStateOf(false) }
    LaunchedEffect(
        title,
        dateMillis,
        mood,
        tags,
        isFavorite,
        isPinned,
        selectedFolderId,
        bodySnapshot,
        coverSnapshot,
        collagesSnapshot
    ) {
        if (!hasInitializedAutosave) {
            hasInitializedAutosave = true
            return@LaunchedEffect
        }
        if (onAutosave == null || (title.isBlank() && richState.textValue.text.isBlank())) return@LaunchedEffect
        autosaveStatus = "Menyimpan draf..."
        delay(1600)
        val savedId = onAutosave(
            draftEntryId,
            title,
            bodySnapshot,
            dateMillis,
            mood,
            tags,
            isFavorite,
            workspace.coverConfig.imagePath,
            coverSnapshot,
            collagesSnapshot,
            selectedFolderId,
            isPinned
        )
        if (savedId != null && savedId > 0L) {
            draftEntryId = savedId
            autosaveStatus = "Tersimpan otomatis"
        } else {
            autosaveStatus = ""
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = uColors.cardSurfaceSolid),
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) {
                    Text("Pilih", color = uColors.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", color = uColors.inkSecondary)
                }
            }
        ) {
            DatePicker(state = pickerState, colors = universeDatePickerColors(uColors))
        }
    }

    if (showDeleteDialog && existingEntry != null && onDelete != null) {
        ConfirmDeleteDialog(
            title = "Hapus Jurnal?",
            message = "Entri jurnal “${existingEntry.title}” akan dihapus permanen dari penyimpanan lokal.",
            onConfirm = {
                showDeleteDialog = false
                onDelete(existingEntry.id)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showCoverStudio) {
        LunariCoverStudioSheet(
            initialConfig = workspace.coverConfig,
            noteTitle = title,
            noteSubtitle = mood.ifBlank { formatShortDate(dateMillis) },
            onCopyImageUri = onCopyImageUri,
            onApply = { updated ->
                workspace.coverConfig = updated
                showCoverStudio = false
            },
            onDismiss = { showCoverStudio = false }
        )
    }

    if (showCollageStudio || editingCollage != null) {
        LunariCollageStudioSheet(
            initialCollage = editingCollage,
            onCopyMultipleUris = onCopyMultipleUris,
            onCopySingleUri = onCopyImageUri,
            onSaveCollage = { saved ->
                workspace.upsertCollage(saved)
                showCollageStudio = false
                editingCollage = null
            },
            onDeleteCollage = editingCollage?.let { target ->
                {
                    workspace.removeCollage(target.id)
                    showCollageStudio = false
                    editingCollage = null
                }
            },
            onDismiss = {
                showCollageStudio = false
                editingCollage = null
            }
        )
    }

    ReflectAtmosphereBackdrop(paperSheetMode = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar: Back | Centered "Refleksi" | Pin + Tag + Favorite + Delete + "Simpan"
                ReflectTopBar(
                    title = if (existingEntry == null) "Refleksi" else "Sunting Jurnal",
                    onBack = onBack,
                    useLightHeroInk = false,
                    trailingAction = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = { isPinned = !isPinned },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = "Sematkan",
                                    tint = if (isPinned) uColors.primary else uColors.inkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { showTagsInput = !showTagsInput },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tag,
                                    contentDescription = "Tag jurnal",
                                    tint = if (showTagsInput) uColors.primary else uColors.inkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { isFavorite = !isFavorite },
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("journal_favorite_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Tandai favorit",
                                    tint = if (isFavorite) uColors.primary else uColors.inkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (existingEntry != null && onDelete != null) {
                                IconButton(
                                    onClick = { showDeleteDialog = true },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("journal_delete_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Hapus jurnal",
                                        tint = uColors.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .testTag("save_journal_button")
                                    .clickable {
                                        onSaveRich(
                                            draftEntryId,
                                            title,
                                            workspace.encodeBody(),
                                            dateMillis,
                                            mood,
                                            tags,
                                            isFavorite,
                                            workspace.coverConfig.imagePath,
                                            workspace.encodeCoverJson(),
                                            workspace.encodeCollagesJson(),
                                            selectedFolderId,
                                            isPinned
                                        )
                                    },
                                shape = RoundedCornerShape(50),
                                color = uColors.cardSurface,
                                border = BorderStroke(1.dp, uColors.hairlineBorder)
                            ) {
                                Text(
                                    text = if (existingEntry == null) "Simpan" else "Selesai",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = uColors.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showDatePicker = true }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = "Ubah tanggal",
                                tint = uColors.inkMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = formatFullDate(dateMillis),
                                style = MaterialTheme.typography.labelMedium,
                                color = uColors.inkMuted
                            )
                        }

                        TextButton(
                            onClick = { showCoverStudio = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("journal_cover_studio_trigger")
                        ) {
                            Icon(Icons.Outlined.Palette, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (workspace.coverConfig.hasVisualCover) "Ubah Sampul" else "+ Sampul", fontSize = 12.sp)
                        }
                    }

                    if (workspace.coverConfig.hasVisualCover) {
                        LunariCoverBanner(
                            coverConfig = workspace.coverConfig,
                            title = title,
                            subtitle = mood.ifBlank { formatShortDate(dateMillis) },
                            height = 152.dp,
                            isHomeMode = false,
                            onClick = { showCoverStudio = true }
                        )
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul Jurnal") },
                        placeholder = { Text("Misalnya: Ketenangan Pagi") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontSize = (22f * appearance.typographyScale.scaleFactor).sp
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("journal_title_input"),
                        colors = universeTextFieldColors()
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = uColors.sandSurface,
                            border = BorderStroke(0.5.dp, uColors.hairlineBorder)
                        ) {
                            Text(
                                text = if (mood.isBlank()) "+ Pilih Mood" else "Mood: $mood",
                                style = MaterialTheme.typography.labelMedium,
                                color = uColors.inkSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                        journalMoods.forEach { option ->
                            UniverseTagChip(
                                label = option,
                                selected = mood == option,
                                onClick = { mood = if (mood == option) "" else option }
                            )
                        }
                    }

                    if (showTagsInput || tags.isNotBlank()) {
                        OutlinedTextField(
                            value = tags,
                            onValueChange = { tags = it },
                            label = { Text("Tag (pisahkan dengan koma)") },
                            placeholder = { Text("refleksi, pagi, syukur") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("journal_tags_input"),
                            colors = universeTextFieldColors()
                        )
                    }

                    if (noteFolders.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedFolderId == null,
                                onClick = { selectedFolderId = null },
                                label = { Text("Umum") }
                            )
                            noteFolders.forEach { folder ->
                                FilterChip(
                                    selected = selectedFolderId == folder.id,
                                    onClick = { selectedFolderId = folder.id },
                                    label = { Text(folder.name) }
                                )
                            }
                        }
                    }

                    RichWritingToolbar(state = richState)

                    RichWritingEditorField(
                        state = richState,
                        label = "Isi Jurnal",
                        placeholder = "Hari ini terasa lebih pelan dengan cara terbaik. Tuliskan apa yang ingin kamu ingat...",
                        minLines = 8,
                        bodyTestTag = "journal_body_input",
                        textFieldColors = universeTextFieldColors()
                    )

                    LunariStructuredBlocksEditor(
                        workspace = workspace,
                        onEditCollage = { target -> editingCollage = target }
                    )

                    Spacer(Modifier.height(8.dp))
                }

                LunariThumbEditorDock(
                    workspace = workspace,
                    autosaveStatusText = autosaveStatus,
                    onOpenCoverStudio = { showCoverStudio = true },
                    onOpenCollageStudio = {
                        editingCollage = null
                        showCollageStudio = true
                    }
                )
            }
        }
    }
}

/**
 * Editorial Journal Reader modeled after the left-hand "Reflect" screen in the reference image:
 * serene misty-sage frosted glass backdrop, date + weekday/time, circular mood icon badge,
 * centered serif headline, italic pull-quote, and full prose with adjustable typography scale.
 */
@Composable
fun JournalDetailScreen(
    entry: JournalEntryEntity?,
    onEdit: (Long) -> Unit,
    onToggleFavorite: (JournalEntryEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current
    val appearance = LocalUniverseAppearance.current
    val useLightMistInk = appearance.atmosphereStyle == GlassAtmosphereStyle.REFLECT_MIST && !uColors.isDark
    var showDeleteDialog by remember { mutableStateOf(false) }

    val enterRotationY = remember(entry?.id) { Animatable(-20f) }
    val enterScale = remember(entry?.id) { Animatable(0.90f) }
    val enterAlpha = remember(entry?.id) { Animatable(0f) }

    LaunchedEffect(entry?.id) {
        launch { enterAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
        launch { enterScale.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)) }
        launch { enterRotationY.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
    }

    if (showDeleteDialog && entry != null) {
        ConfirmDeleteDialog(
            title = "Hapus Jurnal?",
            message = "Entri “${entry.title}” akan dihapus secara permanen.",
            onConfirm = {
                showDeleteDialog = false
                onDelete(entry.id)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    ReflectAtmosphereBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .graphicsLayer {
                    rotationY = enterRotationY.value
                    scaleX = enterScale.value
                    scaleY = enterScale.value
                    alpha = enterAlpha.value
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    cameraDistance = 14f * density
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Left Screen Top Bar: Back arrow | "Refleksi" | "Sunting" pill
                ReflectTopBar(
                    title = "Refleksi",
                    onBack = onBack,
                    useLightHeroInk = true,
                    trailingAction = {
                        if (entry != null) {
                            Surface(
                                modifier = Modifier
                                    .testTag("edit_journal_button")
                                    .clickable { onEdit(entry.id) },
                                shape = RoundedCornerShape(50),
                                color = uColors.reflectGlassSurface,
                                border = BorderStroke(1.dp, uColors.reflectGlassBorder)
                            ) {
                                Text(
                                    text = "Sunting",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (useLightMistInk) uColors.reflectHeroInk else uColors.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                )

                if (entry == null) {
                    EmptyUniverseState(
                        icon = Icons.Outlined.Book,
                        title = "Jurnal tidak ditemukan",
                        description = "Entri ini mungkin telah dihapus.",
                        actionText = "Kembali",
                        onAction = onBack
                    )
                } else {
                    val plainBody = remember(entry.body) { RichTextCodec.toPlainText(entry.body) }
                    val firstSentenceQuote = remember(plainBody) {
                        val plain = plainBody.trim()
                        val idx = plain.indexOfFirst { it == '.' || it == '!' || it == '?' || it == '\n' }
                        if (idx in 18..140) plain.substring(0, idx + 1) else ""
                    }
                    val coverConfig = remember(entry.coverConfigJson, entry.coverImagePath) {
                        LunariDocumentCodec.parseCoverConfig(entry.coverConfigJson, entry.coverImagePath)
                    }
                    val collages = remember(entry.collagesJson) {
                        LunariDocumentCodec.parseCollages(entry.collagesJson)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (coverConfig.hasVisualCover) {
                            LunariCoverBanner(
                                coverConfig = coverConfig,
                                title = "",
                                subtitle = "",
                                height = 180.dp,
                                cornerRadius = 18.dp,
                                isHomeMode = false
                            )
                        }

                        // Date & Time + Right Mood Circle Badge matching left screen
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = formatShortDate(entry.dateMillis),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (useLightMistInk) uColors.reflectHeroInk else uColors.inkPrimary
                                )
                                Text(
                                    text = formatDayAndTime(entry.dateMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (useLightMistInk) uColors.reflectHeroSubtleInk else uColors.inkSecondary
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = uColors.reflectGlassStrong,
                                border = BorderStroke(1.dp, uColors.reflectGlassBorder),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = moodIconFor(entry.mood),
                                        contentDescription = entry.mood.ifBlank { "Suasana hati" },
                                        tint = uColors.primary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }

                        // Centered Large Serif Title
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = (28f * appearance.typographyScale.scaleFactor).sp,
                                lineHeight = (35f * appearance.typographyScale.scaleFactor).sp
                            ),
                            color = if (useLightMistInk) uColors.reflectHeroInk else uColors.inkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )

                        // Frosted Glass Reader Surface for Pull-Quote + Body Prose + Structured Blocks & Collages
                        ReflectGlassCard(strong = true) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                if (firstSentenceQuote.isNotBlank()) {
                                    Text(
                                        text = "“$firstSentenceQuote”",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = PlayfairDisplayFamily,
                                            fontStyle = FontStyle.Italic,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = (18f * appearance.typographyScale.scaleFactor).sp,
                                            lineHeight = (25f * appearance.typographyScale.scaleFactor).sp
                                        ),
                                        color = uColors.primaryDeep,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    HorizontalDivider(thickness = 0.5.dp, color = uColors.hairlineBorder)
                                }

                                if (entry.mood.isNotBlank() || entry.tags.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (entry.mood.isNotBlank()) {
                                            UniverseTagChip(label = entry.mood, selected = true)
                                        }
                                        entry.tags.split(",")
                                            .map { it.trim() }
                                            .filter { it.isNotBlank() }
                                            .forEach { tag ->
                                                UniverseTagChip(label = "#$tag")
                                            }
                                    }
                                }

                                LunariDocumentRenderer(
                                    rawBody = entry.body,
                                    collages = collages,
                                    textColor = uColors.inkPrimary,
                                    mutedColor = uColors.inkMuted,
                                    accentColor = uColors.primary,
                                    surfaceColor = uColors.sandSurface,
                                    isDark = uColors.isDark,
                                    baseFontSizeSp = 16.5f * appearance.typographyScale.scaleFactor
                                )

                                Text(
                                    text = "Terakhir diperbarui ${formatDateTime(entry.updatedAt)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = uColors.inkMuted
                                )
                            }
                        }

                        Spacer(Modifier.height(74.dp))
                    }
                }
            }

            if (entry != null) {
                ReflectFloatingPillDock(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                ) {
                    IconButton(
                        onClick = { onToggleFavorite(entry) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (entry.isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Favorit",
                            tint = if (entry.isFavorite) uColors.primary else uColors.reflectDockContent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { onEdit(entry.id) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Sunting",
                            tint = uColors.reflectDockContent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("delete_journal_detail_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Hapus",
                            tint = Color(0xFFFF8A80),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun universeTextFieldColors(): TextFieldColors {
    val uColors = LocalUniverseColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = uColors.inkPrimary,
        unfocusedTextColor = uColors.inkPrimary,
        focusedBorderColor = uColors.primary,
        unfocusedBorderColor = uColors.hairlineBorder,
        focusedLabelColor = uColors.primary,
        unfocusedLabelColor = uColors.inkMuted,
        cursorColor = uColors.primary,
        focusedContainerColor = uColors.cardSurface,
        unfocusedContainerColor = uColors.cardSurface
    )
}
