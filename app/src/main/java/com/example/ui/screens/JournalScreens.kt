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

    EditorialWritingStudioScreen(
        mode = EditorialStudioMode.JOURNAL,
        title = title,
        onTitleChange = { title = it },
        workspace = workspace,
        mood = mood,
        onMoodChange = { mood = it },
        tags = tags,
        onTagsChange = { tags = it },
        dateMillis = dateMillis,
        onDateChange = { dateMillis = it },
        isFavorite = isFavorite,
        onToggleFavorite = { isFavorite = !isFavorite },
        isPinned = isPinned,
        onTogglePin = { isPinned = !isPinned },
        noteFolders = noteFolders,
        selectedFolderId = selectedFolderId,
        onSelectFolder = { selectedFolderId = it },
        onCopyImageUri = onCopyImageUri,
        onCopyMultipleUris = onCopyMultipleUris,
        autosaveStatus = autosaveStatus,
        canDelete = existingEntry != null && onDelete != null,
        onDelete = if (existingEntry != null && onDelete != null) {
            { onDelete(existingEntry.id) }
        } else null,
        onSave = {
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
        onBack = onBack
    )
}

/**
 * Modern, card-free editorial Journal Reader powered by EditorialReaderScreen.
 */
@Composable
fun JournalDetailScreen(
    entry: JournalEntryEntity?,
    onEdit: (Long) -> Unit,
    onToggleFavorite: (JournalEntryEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit,
    authorName: String = "Kamu",
    authorAvatarPath: String = ""
) {
    EditorialReaderScreen(
        title = entry?.title.orEmpty(),
        subtitle = "",
        rawBody = entry?.body.orEmpty(),
        authorName = authorName.ifBlank { "Kamu" },
        authorAvatarPath = authorAvatarPath,
        dateMillis = entry?.dateMillis ?: System.currentTimeMillis(),
        badgeLabel = entry?.mood.orEmpty(),
        tagsCsv = entry?.tags.orEmpty(),
        coverImagePath = entry?.coverImagePath.orEmpty(),
        coverConfigJson = entry?.coverConfigJson,
        collagesJson = entry?.collagesJson,
        isFavorite = entry?.isFavorite == true,
        emptyIcon = Icons.Outlined.Book,
        emptyTitle = "Jurnal tidak ditemukan",
        emptyMessage = "Entri ini mungkin telah dihapus.",
        editTestTag = "edit_journal_button",
        deleteTestTag = "delete_journal_detail_button",
        onToggleFavorite = { entry?.let(onToggleFavorite) },
        onEdit = { entry?.let { onEdit(it.id) } },
        onDelete = { entry?.let { onDelete(it.id) } },
        onBack = onBack,
        isMissing = entry == null
    )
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
