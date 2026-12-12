package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NoteFolderEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.ui.canvas.FreeformCanvasCodec
import com.example.ui.canvas.FreeformNoteWorkspaceScreen
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

data class ReaderThemePreset(
    val id: String,
    val label: String,
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val isDark: Boolean = false
)

internal val readerThemes = listOf(
    ReaderThemePreset("original", "Original", Color(0xFFFDFBF7), Color(0xFFF3EFE6), Color(0xFF1B2026), Color(0xFF6B665E), Terracotta),
    ReaderThemePreset("quiet", "Quiet", Color(0xFF1F2124), Color(0xFF2B2E33), Color(0xFFECE7DF), Color(0xFF9C978E), Color(0xFFD9886C), isDark = true),
    ReaderThemePreset("paper", "Paper", Color(0xFFEFECE6), Color(0xFFE4E0D8), Color(0xFF1E2226), Color(0xFF635F58), Terracotta),
    ReaderThemePreset("bold", "Bold", Color(0xFFFFFFFF), Color(0xFFF2F2F2), Color(0xFF111111), Color(0xFF5A5A5A), Color(0xFF111111)),
    ReaderThemePreset("calm", "Calm", Color(0xFFF3E7D3), Color(0xFFE8D9C0), Color(0xFF3A2D21), Color(0xFF776654), Color(0xFF9E4B30)),
    ReaderThemePreset("focus", "Focus", Color(0xFFFAF6E8), Color(0xFFEFEAD6), Color(0xFF232320), Color(0xFF6D6B60), Terracotta)
)

@Composable
fun WritingEditorScreen(
    writingType: String,
    existingEntry: WritingEntryEntity?,
    onSave: (
        id: Long,
        type: String,
        title: String,
        subtitle: String,
        body: String,
        category: String,
        coverUri: Uri?,
        isFavorite: Boolean
    ) -> Unit,
    onDelete: ((WritingEntryEntity) -> Unit)?,
    onBack: () -> Unit,
    noteFolders: List<NoteFolderEntity> = emptyList(),
    onCopyImageUri: suspend (Uri) -> String? = { null },
    onCopyMultipleUris: suspend (List<Uri>) -> List<String> = { emptyList() },
    onSaveRich: (
        id: Long,
        type: String,
        title: String,
        subtitle: String,
        body: String,
        category: String,
        coverUri: Uri?,
        isFavorite: Boolean,
        coverImagePathOverride: String?,
        coverConfigJson: String?,
        collagesJson: String?,
        folderId: Long?,
        tags: String?,
        isPinned: Boolean?
    ) -> Unit = { id, type, title, subtitle, body, category, coverUri, isFavorite, _, _, _, _, _, _ ->
        onSave(id, type, title, subtitle, body, category, coverUri, isFavorite)
    },
    onAutosave: (suspend (
        id: Long,
        type: String,
        title: String,
        subtitle: String,
        body: String,
        category: String,
        isFavorite: Boolean,
        coverImagePath: String?,
        coverConfigJson: String?,
        collagesJson: String?,
        folderId: Long?,
        tags: String?,
        isPinned: Boolean?
    ) -> Long?)? = null
) {
    if (writingType == WritingTypes.NOTE || FreeformCanvasCodec.isFreeformDocument(existingEntry?.body)) {
        FreeformNoteWorkspaceScreen(
            existingEntry = existingEntry,
            noteFolders = noteFolders,
            onCopyImageUri = onCopyImageUri,
            onAutosave = { id, type, title, subtitle, body, category, isFavorite, coverImagePath, coverConfigJson, collagesJson, folderId, tags, isPinned ->
                if (onAutosave != null) {
                    onAutosave(
                        id,
                        type,
                        title,
                        subtitle,
                        body,
                        category,
                        isFavorite,
                        coverImagePath,
                        coverConfigJson,
                        collagesJson,
                        folderId,
                        tags,
                        isPinned
                    )
                } else {
                    onSaveRich(
                        id,
                        type,
                        title,
                        subtitle,
                        body,
                        category,
                        null,
                        isFavorite,
                        coverImagePath,
                        coverConfigJson,
                        collagesJson,
                        folderId,
                        tags,
                        isPinned
                    )
                    id.takeIf { it > 0L }
                }
            },
            onDelete = onDelete,
            onBack = onBack
        )
        return
    }

    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current
    val appearance = LocalUniverseAppearance.current

    val isArticle = writingType == WritingTypes.ARTICLE
    var draftEntryId by remember(existingEntry?.id) { mutableLongStateOf(existingEntry?.id ?: 0L) }
    var title by remember(existingEntry?.id) { mutableStateOf(existingEntry?.title ?: "") }
    var subtitle by remember(existingEntry?.id) { mutableStateOf(existingEntry?.subtitle ?: "") }
    var category by remember(existingEntry?.id) { mutableStateOf(existingEntry?.category ?: "") }
    var tags by remember(existingEntry?.id) { mutableStateOf(existingEntry?.tags ?: "") }
    var selectedFolderId by remember(existingEntry?.id) { mutableStateOf(existingEntry?.folderId) }
    var isFavorite by remember(existingEntry?.id) { mutableStateOf(existingEntry?.isFavorite ?: false) }
    var isPinned by remember(existingEntry?.id) { mutableStateOf(existingEntry?.isPinned ?: false) }
    var selectedCoverUri by remember { mutableStateOf<Uri?>(null) }

    val workspace = rememberLunariWorkspaceState(
        key = existingEntry?.id,
        initialBody = existingEntry?.body ?: "",
        initialCoverJson = existingEntry?.coverConfigJson,
        initialCoverImagePath = existingEntry?.coverImagePath.orEmpty(),
        initialCollagesJson = existingEntry?.collagesJson
    )
    val richState = workspace.primaryRichState

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCoverStudio by remember { mutableStateOf(false) }
    var showCollageStudio by remember { mutableStateOf(false) }
    var editingCollage by remember { mutableStateOf<CollageBlockData?>(null) }
    var autosaveStatus by remember { mutableStateOf("") }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) selectedCoverUri = uri }

    // Silent Debounced Autosave
    val bodySnapshot = workspace.encodeBody()
    val coverSnapshot = workspace.encodeCoverJson()
    val collagesSnapshot = workspace.encodeCollagesJson()
    var hasInitializedAutosave by remember(existingEntry?.id) { mutableStateOf(false) }
    LaunchedEffect(
        title,
        subtitle,
        category,
        tags,
        selectedFolderId,
        isFavorite,
        isPinned,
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
            writingType,
            title,
            subtitle,
            bodySnapshot,
            category,
            isFavorite,
            workspace.coverConfig.imagePath,
            coverSnapshot,
            collagesSnapshot,
            selectedFolderId,
            tags,
            isPinned
        )
        if (savedId != null && savedId > 0L) {
            draftEntryId = savedId
            autosaveStatus = "Tersimpan otomatis"
        } else {
            autosaveStatus = ""
        }
    }

    if (showDeleteDialog && existingEntry != null && onDelete != null) {
        ConfirmDeleteDialog(
            title = if (isArticle) "Hapus Artikel?" else "Hapus Catatan?",
            message = "Tulisan “${existingEntry.title}” akan dihapus secara permanen.",
            onConfirm = {
                showDeleteDialog = false
                onDelete(existingEntry)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showCoverStudio) {
        LunariCoverStudioSheet(
            initialConfig = workspace.coverConfig,
            noteTitle = title,
            noteSubtitle = category.ifBlank { subtitle },
            onCopyImageUri = onCopyImageUri,
            onApply = { updated ->
                workspace.coverConfig = updated
                selectedCoverUri = null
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
                ReflectTopBar(
                    title = when {
                        existingEntry != null && isArticle -> "Sunting Esai"
                        existingEntry != null -> "Sunting Catatan"
                        isArticle -> "Esai Baru"
                        else -> "Catatan Baru"
                    },
                    onBack = onBack,
                    trailingAction = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { isPinned = !isPinned },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = "Sematkan",
                                    tint = if (isPinned) uColors.primary else uColors.inkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { isFavorite = !isFavorite },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Favorit",
                                    tint = if (isFavorite) uColors.error else uColors.inkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (existingEntry != null && onDelete != null) {
                                IconButton(
                                    onClick = { showDeleteDialog = true },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Hapus",
                                        tint = uColors.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .testTag("save_writing_button")
                                    .clickable {
                                        onSaveRich(
                                            draftEntryId,
                                            writingType,
                                            title,
                                            subtitle,
                                            workspace.encodeBody(),
                                            category,
                                            selectedCoverUri,
                                            isFavorite,
                                            workspace.coverConfig.imagePath,
                                            workspace.encodeCoverJson(),
                                            workspace.encodeCollagesJson(),
                                            selectedFolderId,
                                            tags,
                                            isPinned
                                        )
                                    },
                                shape = RoundedCornerShape(50),
                                color = uColors.cardSurface,
                                border = BorderStroke(1.dp, uColors.hairlineBorder)
                            ) {
                                Text(
                                    text = "Simpan",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = uColors.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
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
                        Text(
                            text = formatFullDate(existingEntry?.updatedAt ?: System.currentTimeMillis()),
                            style = MaterialTheme.typography.labelMedium,
                            color = uColors.inkMuted
                        )
                        TextButton(
                            onClick = { showCoverStudio = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("writing_cover_studio_trigger")
                        ) {
                            Icon(Icons.Outlined.Palette, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (workspace.coverConfig.hasVisualCover) "Ubah Sampul" else "+ Sampul", fontSize = 12.sp)
                        }
                    }

                    // Visual Cover Banner (or Legacy Article Cover Picker)
                    if (workspace.coverConfig.hasVisualCover || selectedCoverUri != null) {
                        if (selectedCoverUri != null) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clickable {
                                        coverPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, uColors.hairlineBorder)
                            ) {
                                BoundedAsyncImage(
                                    model = selectedCoverUri,
                                    contentDescription = "Sampul tulisan",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    maxDecodePx = 960
                                )
                            }
                        } else {
                            LunariCoverBanner(
                                coverConfig = workspace.coverConfig,
                                title = title,
                                subtitle = category.ifBlank { subtitle },
                                height = 160.dp,
                                isHomeMode = false,
                                onClick = { showCoverStudio = true }
                            )
                        }
                    } else if (isArticle) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clickable { showCoverStudio = true },
                            shape = RoundedCornerShape(18.dp),
                            color = uColors.cardSurface,
                            border = BorderStroke(1.dp, uColors.hairlineBorder)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Image, "Pilih sampul", tint = uColors.primary)
                                    Text(
                                        text = "Customize Cover / Tambah Sampul",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = uColors.inkSecondary
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isArticle) "Judul Artikel" else "Judul Catatan") },
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontSize = (22f * appearance.typographyScale.scaleFactor).sp
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("writing_title_input"),
                        colors = universeTextFieldColors()
                    )

                    if (isArticle) {
                        OutlinedTextField(
                            value = subtitle,
                            onValueChange = { subtitle = it },
                            label = { Text("Subjudul / Ringkasan Pembuka") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = universeTextFieldColors()
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text("Kategori") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                            colors = universeTextFieldColors()
                        )
                        OutlinedTextField(
                            value = tags,
                            onValueChange = { tags = it },
                            label = { Text("Tag") },
                            placeholder = { Text("ide, belajar") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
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
                        label = "Isi Tulisan",
                        placeholder = "Tulis gagasan, esai, atau catatanmu sendiri di sini...",
                        minLines = if (isArticle) 9 else 6,
                        bodyTestTag = "writing_body_input",
                        textFieldColors = universeTextFieldColors()
                    )

                    LunariStructuredBlocksEditor(
                        workspace = workspace,
                        onEditCollage = { target -> editingCollage = target }
                    )

                    Spacer(Modifier.height(8.dp))
                }

                // Thumb-friendly bottom Highlighter, Formatting, Collage & Cover Studio Dock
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
 * Editorial Book/Essay Reader modeled after the Reflect glassmorphic reader aesthetic,
 * supporting adaptive Light/Dark Mode for Original theme as well as custom Paper/Quiet/Calm/Focus themes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleReaderScreen(
    article: WritingEntryEntity?,
    profile: UserProfileEntity,
    isSharedWithLunari: Boolean = false,
    onToggleShareWithLunari: (enabled: Boolean, title: String, excerpt: String) -> Unit = { _, _, _ -> },
    onMarkViewed: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onToggleFavorite: (WritingEntryEntity) -> Unit,
    onDelete: (WritingEntryEntity) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current
    val appearance = LocalUniverseAppearance.current

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE) }

    var themeId by remember { mutableStateOf(prefs.getString("theme_id", "original") ?: "original") }
    var fontSizeSp by remember { mutableFloatStateOf(prefs.getFloat("font_size", 17f)) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val activeTheme = remember(themeId, uColors) {
        if (themeId == "original") {
            ReaderThemePreset(
                id = "original",
                label = "Original",
                bg = uColors.reflectMistMid,
                surface = uColors.cardSurface,
                ink = uColors.inkPrimary,
                muted = uColors.inkMuted,
                accent = uColors.primary,
                isDark = uColors.isDark
            )
        } else {
            readerThemes.firstOrNull { it.id == themeId } ?: readerThemes.first()
        }
    }
    val useReflectMistBg = themeId == "original" && appearance.atmosphereStyle == GlassAtmosphereStyle.REFLECT_MIST
    val effectiveFontSp = fontSizeSp * appearance.typographyScale.scaleFactor

    val enterRotationY = remember(article?.id) { Animatable(-20f) }
    val enterScale = remember(article?.id) { Animatable(0.90f) }
    val enterAlpha = remember(article?.id) { Animatable(0f) }

    LaunchedEffect(article?.id) {
        launch { enterAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
        launch { enterScale.animateTo(1f, spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)) }
        launch { enterRotationY.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
        if (article != null && article.type == WritingTypes.ARTICLE) {
            onMarkViewed(article.id)
        }
    }

    if (showDeleteDialog && article != null) {
        ConfirmDeleteDialog(
            title = "Hapus Tulisan?",
            message = "“${article.title}” akan dihapus secara permanen.",
            onConfirm = {
                showDeleteDialog = false
                onDelete(article)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showThemeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            containerColor = activeTheme.surface,
            contentColor = activeTheme.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tema & Pengaturan Baca",
                        style = MaterialTheme.typography.titleLarge,
                        color = activeTheme.ink
                    )
                    IconButton(onClick = { showThemeSheet = false }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = activeTheme.muted)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = activeTheme.bg.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, activeTheme.muted.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ukuran Teks (${effectiveFontSp.toInt()} sp)",
                            style = MaterialTheme.typography.labelLarge,
                            color = activeTheme.muted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    fontSizeSp = (fontSizeSp - 1.5f).coerceAtLeast(14f)
                                    prefs.edit().putFloat("font_size", fontSizeSp).apply()
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                Text("A", fontSize = 13.sp, color = activeTheme.ink)
                            }
                            OutlinedButton(
                                onClick = {
                                    fontSizeSp = (fontSizeSp + 1.5f).coerceAtMost(24f)
                                    prefs.edit().putFloat("font_size", fontSizeSp).apply()
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                Text("A", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = activeTheme.ink)
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    readerThemes.chunked(3).forEach { rowThemes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowThemes.forEach { preset ->
                                val isSelected = preset.id == activeTheme.id
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            themeId = preset.id
                                            prefs.edit().putString("theme_id", preset.id).apply()
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = preset.bg,
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) activeTheme.accent else activeTheme.muted.copy(alpha = 0.25f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "Aa",
                                            fontFamily = PlayfairDisplayFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 18.sp,
                                            color = preset.ink
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = preset.muted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }

    val containerContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            val topInk = if (useReflectMistBg && !uColors.isDark) uColors.reflectHeroInk else activeTheme.ink
            val topMuted = if (useReflectMistBg && !uColors.isDark) uColors.reflectHeroSubtleInk else activeTheme.muted

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (useReflectMistBg) uColors.reflectGlassSurface else Color.Transparent)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = topInk
                    )
                }
                Text(
                    text = article?.category?.ifBlank { "Esai Pribadi" } ?: "Pustaka",
                    style = MaterialTheme.typography.labelMedium,
                    color = topMuted,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                if (article != null) {
                    IconButton(
                        onClick = {
                            onToggleShareWithLunari(
                                !isSharedWithLunari,
                                article.title,
                                article.body.take(2800)
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = if (isSharedWithLunari) "Berhenti bagikan artikel ke Lunari" else "Bagikan artikel ke Lunari",
                            tint = if (isSharedWithLunari) activeTheme.accent else topMuted
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onEdit(article.id) },
                        shape = RoundedCornerShape(50),
                        color = if (useReflectMistBg) uColors.reflectGlassSurface else activeTheme.surface,
                        border = BorderStroke(1.dp, topMuted.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = "Sunting",
                            style = MaterialTheme.typography.labelMedium,
                            color = topInk,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Hapus",
                            tint = uColors.error
                        )
                    }
                } else {
                    Spacer(Modifier.width(48.dp))
                }
            }

            if (showSearchBar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari kata di dalam tulisan...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = universeTextFieldColors()
                    )
                    IconButton(onClick = {
                        searchQuery = ""
                        showSearchBar = false
                    }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup pencarian", tint = topMuted)
                    }
                }
            }

            if (article == null) {
                EmptyUniverseState(
                    icon = Icons.Outlined.Article,
                    title = "Tulisan tidak ditemukan",
                    description = "Tulisan ini telah dihapus.",
                    actionText = "Kembali",
                    onAction = onBack
                )
            } else {
                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val coverConfig = remember(article.coverConfigJson, article.coverImagePath) {
                            LunariDocumentCodec.parseCoverConfig(article.coverConfigJson, article.coverImagePath)
                        }
                        val collages = remember(article.collagesJson) {
                            LunariDocumentCodec.parseCollages(article.collagesJson)
                        }
                        if (coverConfig.hasVisualCover) {
                            LunariCoverBanner(
                                coverConfig = coverConfig,
                                title = "",
                                subtitle = "",
                                height = 205.dp,
                                cornerRadius = 18.dp,
                                isHomeMode = false,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                        }

                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontSize = (28f * appearance.typographyScale.scaleFactor).sp
                            ),
                            color = topInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (article.subtitle.isNotBlank()) {
                            Text(
                                text = "“${article.subtitle}”",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = FontStyle.Italic,
                                    fontFamily = PlayfairDisplayFamily
                                ),
                                color = topMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Text(
                            text = "Oleh ${profile.displayName}  •  ${formatShortDate(article.updatedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = topMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = if (useReflectMistBg) uColors.reflectGlassStrong else activeTheme.surface,
                            border = BorderStroke(1.dp, activeTheme.muted.copy(alpha = 0.18f))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val plainBody = remember(article.body) {
                                    RichTextCodec.toPlainText(article.body).trim()
                                }
                                if (plainBody.isNotEmpty() || collages.isNotEmpty()) {
                                    LunariDocumentRenderer(
                                        rawBody = article.body,
                                        collages = collages,
                                        textColor = activeTheme.ink,
                                        mutedColor = activeTheme.muted,
                                        accentColor = activeTheme.accent,
                                        surfaceColor = activeTheme.surface,
                                        isDark = activeTheme.isDark,
                                        baseFontSizeSp = effectiveFontSp,
                                        searchQuery = searchQuery,
                                        enableDropCapOnFirstParagraph = article.type == WritingTypes.ARTICLE
                                    )
                                }

                                val wordCount = remember(plainBody) {
                                    LunariDocumentCodec.wordCount(plainBody)
                                }
                                val readMins = (wordCount / 180).coerceAtLeast(1)
                                Text(
                                    text = "$wordCount kata  •  ± $readMins menit baca",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = activeTheme.muted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }

                // Floating Pill Reader Control Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ReflectFloatingPillDock {
                        IconButton(
                            onClick = { showSearchBar = !showSearchBar },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Cari kata",
                                tint = if (showSearchBar) activeTheme.accent else uColors.reflectDockContent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = { onToggleFavorite(article) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = if (article.isFavorite) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Markah favorit",
                                tint = if (article.isFavorite) activeTheme.accent else uColors.reflectDockContent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        TextButton(onClick = { showThemeSheet = true }) {
                            Text(
                                text = "AA  Tema",
                                style = MaterialTheme.typography.labelLarge,
                                color = uColors.reflectDockContent
                            )
                        }
                    }
                }
            }
        }
    }

    if (useReflectMistBg) {
        ReflectAtmosphereBackdrop(
            modifier = Modifier.graphicsLayer {
                rotationY = enterRotationY.value
                scaleX = enterScale.value
                scaleY = enterScale.value
                alpha = enterAlpha.value
                transformOrigin = TransformOrigin(0.5f, 0.5f)
                cameraDistance = 14f * density
            }
        ) {
            containerContent()
        }
    } else {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = enterRotationY.value
                    scaleX = enterScale.value
                    scaleY = enterScale.value
                    alpha = enterAlpha.value
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    cameraDistance = 14f * density
                },
            color = activeTheme.bg
        ) {
            containerContent()
        }
    }
}
