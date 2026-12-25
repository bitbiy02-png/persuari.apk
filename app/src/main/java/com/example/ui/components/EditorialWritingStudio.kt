package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NoteFolderEntity
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class EditorialStudioMode(
    val titlePlaceholder: String,
    val bodyPlaceholder: String,
    val screenLabel: String,
    val deleteTitle: String,
    val defaultSaveTag: String,
    val defaultTitleTag: String,
    val defaultBodyTag: String
) {
    NOTE(
        titlePlaceholder = "Judul",
        bodyPlaceholder = "Tulis catatan...",
        screenLabel = "Catatan",
        deleteTitle = "Hapus Catatan?",
        defaultSaveTag = "save_writing_button",
        defaultTitleTag = "writing_title_input",
        defaultBodyTag = "writing_body_input"
    ),
    JOURNAL(
        titlePlaceholder = "Judul jurnal",
        bodyPlaceholder = "Ceritakan hari dan perasaanmu hari ini...",
        screenLabel = "Jurnal",
        deleteTitle = "Hapus Jurnal?",
        defaultSaveTag = "save_journal_button",
        defaultTitleTag = "journal_title_input",
        defaultBodyTag = "journal_body_input"
    ),
    ARTICLE(
        titlePlaceholder = "Judul esai",
        bodyPlaceholder = "Mulai menulis gagasan, cerita, atau esaimu...",
        screenLabel = "Esai",
        deleteTitle = "Hapus Esai?",
        defaultSaveTag = "save_writing_button",
        defaultTitleTag = "writing_title_input",
        defaultBodyTag = "writing_body_input"
    )
}

private val StudioObsidianBg = Color(0xFF0A090B)
private val StudioSurface = Color(0xFF1A1517)
private val StudioSurfaceElevated = Color(0xFF241D20)
private val StudioPillBg = Color(0xE8211A1C)
private val StudioPillBorder = Color(0x3DFFFFFF)
private val StudioCheckBlush = Color(0xFFE7C7C8)
private val StudioCheckInk = Color(0xFF271B1D)
private val StudioInkPrimary = Color(0xFFF6F2F2)
private val StudioInkMuted = Color(0xFF8C8486)
private val StudioAccent = Color(0xFFD99BA0)

private val studioMoodOptions = listOf("Tenang", "Syukur", "Reflektif", "Seimbang", "Rindu", "Terinspirasi")

/**
 * Full-screen, distraction-free editorial writing studio shared by Notes, Journals, and Essays.
 * Inspired by a calm dark cover-banner canvas with frameless typography, fading hero imagery,
 * translucent top controls, and a floating bottom formatting pill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorialWritingStudioScreen(
    mode: EditorialStudioMode,
    title: String,
    onTitleChange: (String) -> Unit,
    workspace: LunariWorkspaceState,
    subtitle: String = "",
    onSubtitleChange: ((String) -> Unit)? = null,
    category: String = "",
    onCategoryChange: ((String) -> Unit)? = null,
    mood: String = "",
    onMoodChange: ((String) -> Unit)? = null,
    tags: String = "",
    onTagsChange: ((String) -> Unit)? = null,
    dateMillis: Long = System.currentTimeMillis(),
    onDateChange: ((Long) -> Unit)? = null,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    isPinned: Boolean = false,
    onTogglePin: () -> Unit = {},
    noteFolders: List<NoteFolderEntity> = emptyList(),
    selectedFolderId: Long? = null,
    onSelectFolder: ((Long?) -> Unit)? = null,
    coverUriOverride: Uri? = null,
    onPickCoverUri: ((Uri) -> Unit)? = null,
    onCopyImageUri: suspend (Uri) -> String? = { null },
    onCopyMultipleUris: suspend (List<Uri>) -> List<String> = { emptyList() },
    autosaveStatus: String = "",
    canDelete: Boolean = false,
    onDelete: (() -> Unit)? = null,
    onSave: () -> Unit,
    onBack: () -> Unit,
    saveTestTag: String = mode.defaultSaveTag,
    titleTestTag: String = mode.defaultTitleTag,
    bodyTestTag: String = mode.defaultBodyTag,
    coverTriggerTestTag: String = if (mode == EditorialStudioMode.JOURNAL) "journal_cover_studio_trigger" else "writing_cover_studio_trigger",
    deleteTestTag: String = if (mode == EditorialStudioMode.JOURNAL) "journal_delete_button" else "writing_delete_button",
    favoriteTestTag: String = if (mode == EditorialStudioMode.JOURNAL) "journal_favorite_toggle" else "writing_favorite_toggle"
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val richState = workspace.primaryRichState
    val appearance = LocalUniverseAppearance.current

    var showTextStyleTray by remember { mutableStateOf(false) }
    var showHighlightTray by remember { mutableStateOf(false) }
    var showInsertSheet by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showCoverStudio by remember { mutableStateOf(false) }
    var showCollageStudio by remember { mutableStateOf(false) }
    var editingCollage by remember { mutableStateOf<CollageBlockData?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val quickCoverPicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            scope.launch {
                val copied = onCopyImageUri(uri)
                if (!copied.isNullOrBlank()) {
                    workspace.coverConfig = workspace.coverConfig.copy(
                        imagePath = copied,
                        mode = "NOTE",
                        templateId = "photo"
                    )
                    onPickCoverUri?.invoke(Uri.fromFile(File(copied)))
                } else {
                    onPickCoverUri?.invoke(uri)
                    Toast.makeText(context, "Sampul gagal disalin, coba lagi.", Toast.LENGTH_SHORT).show()
                }
            }
        },
        onError = { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    )

    val activeCoverModel: Any? = remember(coverUriOverride, workspace.coverConfig.imagePath) {
        when {
            coverUriOverride != null -> coverUriOverride
            workspace.coverConfig.imagePath.isNotBlank() -> {
                val path = workspace.coverConfig.imagePath
                val f = File(path)
                if (f.exists()) f else path
            }
            else -> null
        }
    }

    val activeGradientColors = remember(workspace.coverConfig.templateId, workspace.coverConfig.backgroundHex, workspace.coverConfig.gradientEndHex, mode) {
        if (workspace.coverConfig.templateId != "none" && workspace.coverConfig.templateId != "photo") {
            val start = RichTextCodec.parseHexColor(workspace.coverConfig.backgroundHex) ?: Color(0xFF1D3D59)
            val end = RichTextCodec.parseHexColor(workspace.coverConfig.gradientEndHex) ?: Color(0xFF141824)
            listOf(start, end)
        } else {
            when (mode) {
                EditorialStudioMode.NOTE -> listOf(Color(0xFF47252B), Color(0xFF142A3D))
                EditorialStudioMode.JOURNAL -> listOf(Color(0xFF1D3D59), Color(0xFF141824))
                EditorialStudioMode.ARTICLE -> listOf(Color(0xFF282438), Color(0xFF162C3B))
            }
        }
    }

    val activeBodyFont = remember(richState.fontId) {
        RichTextCodec.fontOptionById(richState.fontId).fontFamily
    }
    val baseBodySp = if (richState.fontId == "caveat") 21f else 16.5f
    val scaledBodySp = baseBodySp * appearance.typographyScale.scaleFactor
    val visualTransformation = remember(richState.spans, scaledBodySp) {
        RichTextVisualTransformation(
            spans = richState.spans,
            defaultColor = StudioInkPrimary.copy(alpha = 0.92f),
            baseFontSizeSp = scaledBodySp
        )
    }

    val metaSummary = remember(dateMillis, mood, category, selectedFolderId, noteFolders) {
        buildList {
            if (mode == EditorialStudioMode.JOURNAL) {
                add(
                    SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("id-ID"))
                        .format(Date(dateMillis))
                )
            }
            if (mood.isNotBlank()) add(mood)
            if (category.isNotBlank()) add(category)
            val folderName = selectedFolderId?.let { id -> noteFolders.firstOrNull { it.id == id }?.name }
            if (!folderName.isNullOrBlank()) add(folderName)
        }.joinToString(" • ")
    }

    if (showDeleteDialog && onDelete != null) {
        ConfirmDeleteDialog(
            title = mode.deleteTitle,
            message = "Tulisan “${title.ifBlank { mode.screenLabel }}” akan dihapus secara permanen.",
            onConfirm = {
                showDeleteDialog = false
                onDelete()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showDatePicker && onDateChange != null) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = StudioSurfaceElevated),
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let(onDateChange)
                    showDatePicker = false
                }) { Text("Pilih", color = StudioCheckBlush) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal", color = StudioInkMuted) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showCoverStudio) {
        LunariCoverStudioSheet(
            initialConfig = workspace.coverConfig,
            noteTitle = title,
            noteSubtitle = metaSummary,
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

    // "+" Sheet: Cover Banner, Photo Collage, and Editorial Details (keeps canvas clean!)
    if (showInsertSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInsertSheet = false },
            containerColor = StudioSurface,
            contentColor = StudioInkPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Tambahkan ke ${mode.screenLabel}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = StudioInkPrimary
                )

                StudioSheetActionRow(
                    icon = Icons.Outlined.AddPhotoAlternate,
                    title = if (activeCoverModel != null) "Ganti Foto Sampul" else "Pasang Foto Sampul",
                    subtitle = "Pilih foto untuk latar atas yang menyatu",
                    onClick = {
                        showInsertSheet = false
                        quickCoverPicker.launchGallery()
                    }
                )
                StudioSheetActionRow(
                    icon = Icons.Outlined.Palette,
                    title = "Studio Sampul & Gradien",
                    subtitle = "Atur gradien warna, posisi, atau hapus sampul",
                    onClick = {
                        showInsertSheet = false
                        showCoverStudio = true
                    }
                )
                StudioSheetActionRow(
                    icon = Icons.Outlined.Collections,
                    title = "Tambah Kolase Foto",
                    subtitle = "Sisipkan beberapa foto sebagai blok kenangan",
                    onClick = {
                        showInsertSheet = false
                        editingCollage = null
                        showCollageStudio = true
                    }
                )
                StudioSheetActionRow(
                    icon = Icons.Outlined.FormatQuote,
                    title = "Sisipkan Kutipan",
                    subtitle = "Tambahkan blok kutipan editorial",
                    onClick = {
                        showInsertSheet = false
                        richState.insertLineSnippet("“Tulis kutipan di sini...”")
                    }
                )
                StudioSheetActionRow(
                    icon = Icons.Outlined.CheckBox,
                    title = "Sisipkan Daftar Centang",
                    subtitle = "Tambahkan butir checklist ke isi tulisan",
                    onClick = {
                        showInsertSheet = false
                        richState.insertLineSnippet("☐ ")
                    }
                )
                if (onSubtitleChange != null || onCategoryChange != null || onMoodChange != null || onTagsChange != null) {
                    StudioSheetActionRow(
                        icon = Icons.Outlined.Tune,
                        title = "Detail & Kategori",
                        subtitle = "Atur folder, mood, tanggal, subjudul, dan tag",
                        onClick = {
                            showInsertSheet = false
                            showMoreSheet = true
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // "⋮" Options Sheet: Metadata, Mood, Folder, Date, Pin, Delete (moved off the canvas!)
    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = StudioSurface,
            contentColor = StudioInkPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Detail ${mode.screenLabel}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = StudioInkPrimary
                    )
                    Text(
                        text = "${richState.wordCount} kata",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioInkMuted
                    )
                }

                // Quick toggles row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioTogglePill(
                        label = if (isPinned) "Disematkan" else "Sematkan",
                        icon = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        selected = isPinned,
                        onClick = onTogglePin,
                        modifier = Modifier.weight(1f)
                    )
                    StudioTogglePill(
                        label = if (isFavorite) "Favorit" else "Tandai Favorit",
                        icon = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        selected = isFavorite,
                        onClick = onToggleFavorite,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (onDateChange != null) {
                    StudioSheetActionRow(
                        icon = Icons.Outlined.CalendarToday,
                        title = "Tanggal Jurnal",
                        subtitle = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(dateMillis)),
                        onClick = {
                            showMoreSheet = false
                            showDatePicker = true
                        }
                    )
                }

                if (onMoodChange != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Suasana Hati", style = MaterialTheme.typography.labelLarge, color = StudioInkMuted)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            studioMoodOptions.forEach { option ->
                                val selected = mood == option
                                Surface(
                                    onClick = { onMoodChange(if (selected) "" else option) },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) StudioCheckBlush else StudioSurfaceElevated,
                                    border = BorderStroke(0.8.dp, if (selected) StudioCheckBlush else StudioPillBorder),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = option,
                                        color = if (selected) StudioCheckInk else StudioInkPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (onSelectFolder != null && noteFolders.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Folder", style = MaterialTheme.typography.labelLarge, color = StudioInkMuted)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isNone = selectedFolderId == null
                            Surface(
                                onClick = { onSelectFolder(null) },
                                shape = RoundedCornerShape(50),
                                color = if (isNone) StudioCheckBlush else StudioSurfaceElevated,
                                border = BorderStroke(0.8.dp, if (isNone) StudioCheckBlush else StudioPillBorder),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = "Umum",
                                    color = if (isNone) StudioCheckInk else StudioInkPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                            noteFolders.forEach { folder ->
                                val selected = selectedFolderId == folder.id
                                Surface(
                                    onClick = { onSelectFolder(folder.id) },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) StudioCheckBlush else StudioSurfaceElevated,
                                    border = BorderStroke(0.8.dp, if (selected) StudioCheckBlush else StudioPillBorder),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = folder.name,
                                        color = if (selected) StudioCheckInk else StudioInkPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (onSubtitleChange != null) {
                    StudioUnderlineInput(
                        value = subtitle,
                        onValueChange = onSubtitleChange,
                        label = "Subjudul / Ringkasan",
                        placeholder = "Kalimat pembuka singkat..."
                    )
                }

                if (onCategoryChange != null) {
                    StudioUnderlineInput(
                        value = category,
                        onValueChange = onCategoryChange,
                        label = "Kategori",
                        placeholder = "Mis. Refleksi, Sastra, Ide"
                    )
                }

                if (onTagsChange != null) {
                    StudioUnderlineInput(
                        value = tags,
                        onValueChange = onTagsChange,
                        label = "Tag",
                        placeholder = "Pisahkan dengan koma"
                    )
                }

                if (canDelete && onDelete != null) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    StudioSheetActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Hapus ${mode.screenLabel}",
                        subtitle = "Hapus tulisan ini secara permanen",
                        tint = Color(0xFFFF8F8F),
                        onClick = {
                            showMoreSheet = false
                            showDeleteDialog = true
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Full-screen obsidian editorial canvas matching reference screenshot
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidianBg)
            .imePadding()
            .testTag("editorial_writing_studio")
    ) {
        val scrollState = rememberScrollState()

        // Scrollable content starting full-bleed under the status bar
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = 120.dp)
        ) {
            // Top Full-Bleed Cover Banner seamlessly fading into pure dark obsidian
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 248.dp, max = 300.dp)
                    .clickable { showCoverStudio = true }
                    .testTag(coverTriggerTestTag)
            ) {
                if (activeCoverModel != null) {
                    BoundedAsyncImage(
                        model = activeCoverModel,
                        contentDescription = "Sampul ${mode.screenLabel}",
                        contentScale = ContentScale.Crop,
                        maxDecodePx = 1200,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(activeGradientColors)
                            )
                    )
                }

                // Multi-stop vertical gradient scrim dissolving banner cleanly into #0A090B
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.34f),
                                0.38f to Color.Black.copy(alpha = 0.14f),
                                0.72f to StudioObsidianBg.copy(alpha = 0.78f),
                                1.0f to StudioObsidianBg
                            )
                        )
                )

                // Frameless Large Bold Title anchored right at the fading horizon
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (title.isEmpty()) {
                            Text(
                                text = mode.titlePlaceholder,
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = (34f * appearance.typographyScale.scaleFactor).sp,
                                    lineHeight = (38f * appearance.typographyScale.scaleFactor).sp,
                                    color = StudioInkMuted.copy(alpha = 0.85f)
                                )
                            )
                        }
                        BasicTextField(
                            value = title,
                            onValueChange = onTitleChange,
                            textStyle = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = (34f * appearance.typographyScale.scaleFactor).sp,
                                lineHeight = (38f * appearance.typographyScale.scaleFactor).sp,
                                color = StudioInkPrimary
                            ),
                            cursorBrush = SolidColor(StudioCheckBlush),
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(titleTestTag)
                        )
                    }

                    if (metaSummary.isNotBlank() || autosaveStatus.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (metaSummary.isNotBlank()) {
                                Text(
                                    text = metaSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioInkPrimary.copy(alpha = 0.64f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .clickable { showMoreSheet = true }
                                )
                            }
                            if (autosaveStatus.isNotBlank()) {
                                Text(
                                    text = "• $autosaveStatus",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = StudioCheckBlush.copy(alpha = 0.72f),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Optional Subtitle whisper for Essays when set
            if (mode == EditorialStudioMode.ARTICLE && subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontStyle = FontStyle.Italic
                    ),
                    color = StudioInkPrimary.copy(alpha = 0.68f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showMoreSheet = true }
                        .padding(horizontal = 22.dp, vertical = 2.dp)
                )
            }

            Spacer(Modifier.height(6.dp))

            // Frameless Spacious Body Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 320.dp)
                    .padding(horizontal = 22.dp, vertical = 8.dp)
            ) {
                if (richState.textValue.text.isEmpty()) {
                    Text(
                        text = mode.bodyPlaceholder,
                        style = TextStyle(
                            fontFamily = activeBodyFont,
                            fontSize = scaledBodySp.sp,
                            lineHeight = (scaledBodySp * 1.62f).sp,
                            color = StudioInkMuted.copy(alpha = 0.76f)
                        )
                    )
                }
                BasicTextField(
                    value = richState.textValue,
                    onValueChange = { richState.onTextValueChanged(it) },
                    visualTransformation = visualTransformation,
                    textStyle = TextStyle(
                        fontFamily = activeBodyFont,
                        fontSize = scaledBodySp.sp,
                        lineHeight = (scaledBodySp * 1.62f).sp,
                        color = StudioInkPrimary.copy(alpha = 0.92f)
                    ),
                    cursorBrush = SolidColor(StudioCheckBlush),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 300.dp)
                        .testTag(bodyTestTag)
                )
            }

            // Structured Collage / Image blocks preserved cleanly below body prose
            if (workspace.collages.isNotEmpty()) {
                Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                    LunariStructuredBlocksEditor(
                        workspace = workspace,
                        onEditCollage = { target -> editingCollage = target }
                    )
                }
            }
        }

        // Translucent Floating Top Toolbar overlaid directly on the banner (matching screenshot)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Soft blush-rose Checkmark Done/Save Pill
            Surface(
                onClick = onSave,
                shape = RoundedCornerShape(50),
                color = StudioCheckBlush,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 48.dp)
                    .widthIn(min = 66.dp)
                    .testTag(saveTestTag)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Simpan & kembali",
                        tint = StudioCheckInk,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Right Cluster: Undo | Redo | + | Bookmark/Favorite | More (⋮)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                StudioFloatingTopIcon(
                    icon = Icons.AutoMirrored.Outlined.Undo,
                    contentDescription = "Urungkan",
                    enabled = richState.canUndo,
                    onClick = { richState.undo() }
                )
                StudioFloatingTopIcon(
                    icon = Icons.AutoMirrored.Outlined.Redo,
                    contentDescription = "Ulangi",
                    enabled = richState.canRedo,
                    onClick = { richState.redo() }
                )
                StudioFloatingTopIcon(
                    icon = Icons.Outlined.Add,
                    contentDescription = "Tambah sampul atau sisipan",
                    highlighted = true,
                    onClick = { showInsertSheet = true }
                )
                StudioFloatingTopIcon(
                    icon = if (isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = "Tandai favorit",
                    tint = if (isFavorite) StudioCheckBlush else StudioInkPrimary,
                    modifier = Modifier.testTag(favoriteTestTag),
                    onClick = onToggleFavorite
                )
                StudioFloatingTopIcon(
                    icon = Icons.Outlined.MoreVert,
                    contentDescription = "Opsi tulisan",
                    modifier = Modifier.testTag("studio_more_button"),
                    onClick = { showMoreSheet = true }
                )
            }
        }

        // Bottom Floating Pill Formatting Toolbar + Expandable Typography / Highlighter Trays
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Typography "A" Tray (Font family, size, underline, strike, text color)
            AnimatedVisibility(
                visible = showTextStyleTray,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = StudioPillBg,
                    border = BorderStroke(0.8.dp, StudioPillBorder),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RichTextCodec.fontOptions.forEach { fontOpt ->
                                val selected = richState.fontId == fontOpt.id
                                Surface(
                                    onClick = { richState.fontId = fontOpt.id },
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) StudioCheckBlush else Color.White.copy(alpha = 0.08f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("font_chip_${fontOpt.id}")
                                ) {
                                    Text(
                                        text = fontOpt.label,
                                        color = if (selected) StudioCheckInk else StudioInkPrimary,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = fontOpt.fontFamily),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StudioChipButton(
                                label = when (richState.activeFontSizeStep) {
                                    -1 -> "A-"
                                    1 -> "A+"
                                    2 -> "A++"
                                    else -> "A"
                                },
                                active = richState.activeFontSizeStep != 0,
                                onClick = { richState.cycleFontSize() }
                            )
                            StudioChipButton(
                                label = "U",
                                active = richState.activeUnderline,
                                onClick = { richState.toggleUnderline() }
                            )
                            StudioChipButton(
                                label = "S",
                                active = richState.activeStrikethrough,
                                onClick = { richState.toggleStrikethrough() }
                            )
                            StudioChipButton(
                                label = "Bersih",
                                active = false,
                                onClick = { richState.clearFormattingAtSelectionOrAll() }
                            )
                        }
                    }
                }
            }

            // Highlighter Swatches Tray
            AnimatedVisibility(
                visible = showHighlightTray,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = StudioPillBg,
                    border = BorderStroke(0.8.dp, StudioPillBorder),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RichTextCodec.highlightOptions.forEach { option ->
                            val selected = richState.activeHighlightHex == option.hex
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(if (option.hex.isBlank()) Color.White.copy(alpha = 0.14f) else option.previewColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) StudioCheckBlush else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        richState.selectHighlight(option.hex, applyToParagraphIfCollapsed = true)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (option.hex.isBlank()) {
                                    Icon(
                                        imageVector = Icons.Outlined.FormatColorReset,
                                        contentDescription = "Hapus stabilo",
                                        tint = StudioInkPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Primary Floating Pill Dock: [ (A)   B   I   Image+   Highlighter ]
            Surface(
                shape = RoundedCornerShape(50),
                color = StudioPillBg,
                border = BorderStroke(0.9.dp, StudioPillBorder),
                shadowElevation = 12.dp,
                modifier = Modifier.testTag("studio_bottom_toolbar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // A (Font & text style button with warm circular backing)
                    Surface(
                        onClick = {
                            showHighlightTray = false
                            showTextStyleTray = !showTextStyleTray
                        },
                        shape = CircleShape,
                        color = if (showTextStyleTray) StudioCheckBlush else Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("studio_style_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "A",
                                style = TextStyle(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                ),
                                color = if (showTextStyleTray) StudioCheckInk else StudioInkPrimary
                            )
                        }
                    }

                    // Bold (B)
                    IconButton(
                        onClick = { richState.toggleBold() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (richState.activeBold) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                            .testTag("toolbar_bold_button")
                    ) {
                        Text(
                            text = "B",
                            style = TextStyle(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp
                            ),
                            color = if (richState.activeBold) StudioCheckBlush else StudioInkPrimary
                        )
                    }

                    // Italic (I)
                    IconButton(
                        onClick = { richState.toggleItalic() },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (richState.activeItalic) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                            .testTag("toolbar_italic_button")
                    ) {
                        Text(
                            text = "I",
                            style = TextStyle(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic,
                                fontSize = 19.sp
                            ),
                            color = if (richState.activeItalic) StudioCheckBlush else StudioInkPrimary
                        )
                    }

                    // Image+ (Quick Cover Photo / Collage)
                    IconButton(
                        onClick = { showInsertSheet = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("studio_insert_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = "Tambah gambar atau sampul",
                            tint = StudioInkPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Highlighter / Marker
                    IconButton(
                        onClick = {
                            showTextStyleTray = false
                            showHighlightTray = !showHighlightTray
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (showHighlightTray || richState.activeHighlightHex.isNotBlank()) {
                                    Color.White.copy(alpha = 0.16f)
                                } else Color.Transparent
                            )
                            .testTag("studio_highlighter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BorderColor,
                            contentDescription = "Stabilo & sorotan",
                            tint = if (showHighlightTray || richState.activeHighlightHex.isNotBlank()) {
                                StudioCheckBlush
                            } else StudioInkPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioFloatingTopIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    tint: Color = StudioInkPrimary,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(48.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (highlighted) StudioPillBg else Color.Black.copy(alpha = 0.28f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) tint else StudioInkPrimary.copy(alpha = 0.36f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun StudioChipButton(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) StudioCheckBlush else Color.White.copy(alpha = 0.10f),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            color = if (active) StudioCheckInk else StudioInkPrimary,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun StudioTogglePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) StudioCheckBlush else StudioSurfaceElevated,
        border = BorderStroke(0.8.dp, if (selected) StudioCheckBlush else StudioPillBorder),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) StudioCheckInk else StudioInkPrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) StudioCheckInk else StudioInkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudioSheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color = StudioInkPrimary,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = StudioSurfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tint
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioInkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = StudioInkMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun StudioUnderlineInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = StudioInkMuted
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioSurfaceElevated, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StudioInkMuted.copy(alpha = 0.7f)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = StudioInkPrimary),
                cursorBrush = SolidColor(StudioCheckBlush),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
