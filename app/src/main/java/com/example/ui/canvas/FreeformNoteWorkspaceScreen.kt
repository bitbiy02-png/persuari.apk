package com.example.ui.canvas

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.NoteFolderEntity
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LunariCoverStudioSheet
import com.example.ui.components.LunariDocumentCodec
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FreeformNoteWorkspaceScreen(
    existingEntry: WritingEntryEntity?,
    noteFolders: List<NoteFolderEntity>,
    onCopyImageUri: suspend (Uri) -> String?,
    onAutosave: suspend (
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
    ) -> Long?,
    onDelete: ((WritingEntryEntity) -> Unit)?,
    onBack: () -> Unit,
    controllerOverride: FreeformCanvasController? = null
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density

    val initialDoc = remember(existingEntry?.id, existingEntry?.body, existingEntry?.collagesJson) {
        FreeformCanvasCodec.decode(
            rawBody = existingEntry?.body,
            fallbackCollagesJson = existingEntry?.collagesJson.orEmpty()
        )
    }
    val controller = controllerOverride ?: remember(existingEntry?.id) {
        FreeformCanvasController(initialDocument = initialDoc)
    }

    var draftEntryId by remember(existingEntry?.id) { mutableLongStateOf(existingEntry?.id ?: 0L) }
    var title by remember(existingEntry?.id) { mutableStateOf(existingEntry?.title.orEmpty()) }
    var category by remember(existingEntry?.id) { mutableStateOf(existingEntry?.category.orEmpty()) }
    var tags by remember(existingEntry?.id) { mutableStateOf(existingEntry?.tags.orEmpty()) }
    var selectedFolderId by remember(existingEntry?.id) { mutableStateOf(existingEntry?.folderId) }
    var isFavorite by remember(existingEntry?.id) { mutableStateOf(existingEntry?.isFavorite ?: false) }
    var isPinned by remember(existingEntry?.id) { mutableStateOf(existingEntry?.isPinned ?: false) }
    var coverConfig by remember(existingEntry?.id) {
        mutableStateOf(
            LunariDocumentCodec.parseCoverConfig(
                existingEntry?.coverConfigJson,
                existingEntry?.coverImagePath.orEmpty()
            )
        )
    }

    var viewportSize by remember { mutableStateOf(Size.Zero) }
    var autosaveLabel by remember { mutableStateOf(if (existingEntry != null) "Tersimpan" else "Kanvas Baru") }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showStickerSheet by remember { mutableStateOf(false) }
    var showCoverStudio by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var cropTargetImage by remember { mutableStateOf<ImageElement?>(null) }
    var pendingReplaceImageId by remember { mutableStateOf<String?>(null) }

    suspend fun performAutosave(): Long? {
        if (!controller.hasMeaningfulContent(title)) {
            return draftEntryId.takeIf { it > 0L }
        }
        val effectiveTitle = controller.resolveDisplayTitle(title).ifBlank { "Catatan Kanvas" }
        val encodedBody = FreeformCanvasCodec.encode(controller.document)
        val savedId = onAutosave(
            draftEntryId,
            WritingTypes.NOTE,
            effectiveTitle,
            existingEntry?.subtitle.orEmpty(),
            encodedBody,
            category.trim(),
            isFavorite,
            coverConfig.imagePath,
            LunariDocumentCodec.serializeCoverConfig(coverConfig),
            "",
            selectedFolderId,
            tags.trim(),
            isPinned
        )
        if (savedId != null && savedId > 0L) {
            draftEntryId = savedId
        }
        autosaveLabel = "Tersimpan otomatis"
        return savedId
    }

    val saveAndExit: () -> Unit = {
        controller.clearSelection(cleanupBlankText = true)
        scope.launch {
            performAutosave()
            onBack()
        }
    }

    BackHandler(onBack = saveAndExit)

    // Debounced automatic saving whenever elements, title, or optional metadata change
    LaunchedEffect(
        controller.revisionCounter,
        title,
        category,
        tags,
        selectedFolderId,
        isFavorite,
        isPinned,
        coverConfig
    ) {
        if (controller.revisionCounter == 0 && title == (existingEntry?.title ?: "")) {
            return@LaunchedEffect
        }
        if (controller.hasMeaningfulContent(title)) {
            autosaveLabel = "Menyimpan..."
            delay(550)
            performAutosave()
        }
    }

    val insertImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val path = onCopyImageUri(uri)
                if (!path.isNullOrBlank()) {
                    val replaceId = pendingReplaceImageId
                    pendingReplaceImageId = null
                    if (replaceId != null) {
                        controller.updateElement(replaceId, recordHistory = true) { el ->
                            if (el is ImageElement) el.copy(imagePath = path) else el
                        }
                    } else {
                        controller.addImageElement(
                            imagePath = path,
                            viewportSize = viewportSize,
                            density = density
                        )
                    }
                } else {
                    pendingReplaceImageId = null
                }
            }
        } else {
            pendingReplaceImageId = null
        }
    }

    if (showDeleteConfirm && existingEntry != null && onDelete != null) {
        ConfirmDeleteDialog(
            title = "Hapus Catatan?",
            message = "“${controller.resolveDisplayTitle(title).ifBlank { existingEntry.title }}” akan dihapus dari perangkat.",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existingEntry)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showCoverStudio) {
        LunariCoverStudioSheet(
            initialConfig = coverConfig,
            noteTitle = controller.resolveDisplayTitle(title).ifBlank { "Catatan Kanvas" },
            noteSubtitle = category.ifBlank { "Freeform Canvas" },
            onCopyImageUri = onCopyImageUri,
            onApply = { updated ->
                coverConfig = updated
                showCoverStudio = false
            },
            onDismiss = { showCoverStudio = false }
        )
    }

    if (showMoreSheet) {
        FreeformMoreOptionsSheet(
            category = category,
            tags = tags,
            selectedFolderId = selectedFolderId,
            noteFolders = noteFolders,
            isFavorite = isFavorite,
            isPinned = isPinned,
            currentPaperStyle = controller.document.paperStyle,
            hasDeleteAction = existingEntry != null && onDelete != null,
            onCategoryChange = { category = it },
            onTagsChange = { tags = it },
            onSelectFolder = { selectedFolderId = it },
            onToggleFavorite = { isFavorite = !isFavorite },
            onTogglePin = { isPinned = !isPinned },
            onSelectPaperStyle = { controller.setPaperStyle(it) },
            onOpenCoverStudio = { showCoverStudio = true },
            onDeleteNote = if (existingEntry != null && onDelete != null) {
                {
                    showMoreSheet = false
                    showDeleteConfirm = true
                }
            } else null,
            onDismiss = { showMoreSheet = false }
        )
    }

    if (showStickerSheet) {
        FreeformStickerPickerSheet(
            onPickSticker = { option ->
                controller.addStickerElement(
                    sticker = option,
                    viewportSize = viewportSize,
                    density = density
                )
            },
            onDismiss = { showStickerSheet = false }
        )
    }

    cropTargetImage?.let { img ->
        FreeformImageCropDialog(
            element = img,
            onApply = { left, top, right, bottom, caption ->
                controller.updateElement(img.id, recordHistory = true) { el ->
                    if (el is ImageElement) {
                        el.copy(
                            cropLeft = left,
                            cropTop = top,
                            cropRight = right,
                            cropBottom = bottom,
                            caption = caption
                        )
                    } else el
                }
                cropTargetImage = null
            },
            onDismiss = { cropTargetImage = null }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("freeform_note_workspace")
    ) {
        // Primary Infinite-Feel Interactive Canvas
        FreeformCanvasViewport(
            controller = controller,
            onViewportSizeChanged = { viewportSize = it },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle onboarding whisper on completely blank canvas
        AnimatedVisibility(
            visible = controller.document.elements.isEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = Color(0xFF171D27).copy(alpha = 0.62f)
            ) {
                Text(
                    text = "Ketuk di mana saja untuk mulai menulis atau pilih alat di kiri",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        // Top Floating Glass Header
        FreeformTopBar(
            title = title,
            onTitleChange = { title = it },
            autosaveLabel = autosaveLabel,
            canUndo = controller.canUndo,
            canRedo = controller.canRedo,
            zoom = controller.zoom,
            onBack = saveAndExit,
            onUndo = { controller.undo() },
            onRedo = { controller.redo() },
            onResetZoom = { controller.resetViewport() },
            onFitToScreen = { controller.fitToScreen(viewportSize, density) },
            onZoomIn = { controller.setZoomAnchored(controller.zoom + 0.25f, viewportSize, density) },
            onZoomOut = { controller.setZoomAnchored(controller.zoom - 0.25f, viewportSize, density) },
            onOpenMoreMenu = { showMoreSheet = true },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // Left Glass Vertical Tool Rail (screenshot-inspired)
        FreeformLeftGlassRail(
            activeTool = controller.activeTool,
            activeInkHex = controller.penColorHex,
            onSelectTool = { tool ->
                if (tool == CanvasToolMode.PEN || tool == CanvasToolMode.HIGHLIGHTER || tool == CanvasToolMode.ERASER) {
                    controller.clearSelection(cleanupBlankText = true)
                }
                controller.activeTool = tool
            },
            onPickInkColor = { hex ->
                controller.penColorHex = hex
                if (controller.activeTool != CanvasToolMode.PEN) {
                    controller.activeTool = CanvasToolMode.PEN
                }
            },
            onInsertImage = {
                pendingReplaceImageId = null
                insertImagePicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onInsertNoteCard = {
                controller.addNoteCardElement(viewportSize = viewportSize, density = density)
            },
            onInsertSticker = { showStickerSheet = true },
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 10.dp, top = 74.dp, bottom = 78.dp)
        )

        // Dynamic Contextual Floating Toolbar
        FreeformContextualToolbar(
            controller = controller,
            onAddTextCenter = {
                val center = controller.viewportCenterInCanvas(viewportSize, density)
                controller.addTextElementAt(center, enterEditMode = true)
            },
            onAddImage = {
                pendingReplaceImageId = null
                insertImagePicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onReplaceSelectedImage = {
                pendingReplaceImageId = controller.selectedElementId
                insertImagePicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onOpenImageCrop = { img -> cropTargetImage = img },
            onAddNoteCard = {
                controller.addNoteCardElement(viewportSize = viewportSize, density = density)
            },
            onOpenStickerPicker = { showStickerSheet = true },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        )
    }
}
