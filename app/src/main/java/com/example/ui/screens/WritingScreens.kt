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
    ReaderThemePreset("ocean_night", "Malam Laut", Color(0xFF0A1B2C), Color(0xFF102840), Color(0xFFEAF4FB), Color(0xFF8EB1CC), Color(0xFF6BC5F8), isDark = true),
    ReaderThemePreset("ocean_paper", "Laut Es", Color(0xFFEFF6FA), Color(0xFFE2EEF5), Color(0xFF102536), Color(0xFF4F6B82), Color(0xFF16618C)),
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
    BackHandler(onBack = onBack)

    val isArticle = writingType == WritingTypes.ARTICLE
    val studioMode = if (isArticle) EditorialStudioMode.ARTICLE else EditorialStudioMode.NOTE
    var draftEntryId by remember(existingEntry?.id) { mutableLongStateOf(existingEntry?.id ?: 0L) }
    var title by remember(existingEntry?.id) { mutableStateOf(existingEntry?.title ?: "") }
    var subtitle by remember(existingEntry?.id) { mutableStateOf(existingEntry?.subtitle ?: "") }
    var category by remember(existingEntry?.id) { mutableStateOf(existingEntry?.category ?: "") }
    var tags by remember(existingEntry?.id) { mutableStateOf(existingEntry?.tags ?: "") }
    var selectedFolderId by remember(existingEntry?.id) { mutableStateOf(existingEntry?.folderId) }
    var isFavorite by remember(existingEntry?.id) { mutableStateOf(existingEntry?.isFavorite ?: false) }
    var isPinned by remember(existingEntry?.id) { mutableStateOf(existingEntry?.isPinned ?: false) }
    var selectedCoverUri by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<Uri?>(null) }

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

    val context = androidx.compose.ui.platform.LocalContext.current
    val coverPicker = rememberSafeImagePicker(
        onImagePicked = { uri -> selectedCoverUri = uri },
        onError = { msg ->
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    )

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

    EditorialWritingStudioScreen(
        mode = studioMode,
        title = title,
        onTitleChange = { title = it },
        workspace = workspace,
        subtitle = subtitle,
        onSubtitleChange = if (isArticle) { { subtitle = it } } else null,
        category = category,
        onCategoryChange = { category = it },
        tags = tags,
        onTagsChange = { tags = it },
        dateMillis = existingEntry?.updatedAt ?: System.currentTimeMillis(),
        isFavorite = isFavorite,
        onToggleFavorite = { isFavorite = !isFavorite },
        isPinned = isPinned,
        onTogglePin = { isPinned = !isPinned },
        noteFolders = noteFolders,
        selectedFolderId = selectedFolderId,
        onSelectFolder = { selectedFolderId = it },
        coverUriOverride = selectedCoverUri,
        onPickCoverUri = { selectedCoverUri = it },
        onCopyImageUri = onCopyImageUri,
        onCopyMultipleUris = onCopyMultipleUris,
        autosaveStatus = autosaveStatus,
        canDelete = existingEntry != null && onDelete != null,
        onDelete = if (existingEntry != null && onDelete != null) {
            { onDelete(existingEntry) }
        } else null,
        onSave = {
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
        onBack = onBack
    )
}

/**
 * Modern, card-free editorial Reader for Notes and Essays powered by EditorialReaderScreen.
 */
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
    LaunchedEffect(article?.id) {
        if (article != null && article.type == WritingTypes.ARTICLE) {
            onMarkViewed(article.id)
        }
    }

    EditorialReaderScreen(
        title = article?.title.orEmpty(),
        subtitle = article?.subtitle.orEmpty(),
        rawBody = article?.body.orEmpty(),
        authorName = profile.displayName.ifBlank { "Kamu" },
        authorAvatarPath = profile.avatarPath,
        dateMillis = article?.updatedAt ?: System.currentTimeMillis(),
        badgeLabel = article?.let {
            it.category.ifBlank { if (it.type == WritingTypes.ARTICLE) "Esai" else "Catatan" }
        }.orEmpty(),
        tagsCsv = article?.tags.orEmpty(),
        coverImagePath = article?.coverImagePath.orEmpty(),
        coverConfigJson = article?.coverConfigJson,
        collagesJson = article?.collagesJson,
        isFavorite = article?.isFavorite == true,
        isSharedWithLunari = isSharedWithLunari,
        showShareWithLunari = true,
        emptyIcon = Icons.Outlined.Article,
        emptyTitle = "Tulisan tidak ditemukan",
        emptyMessage = "Tulisan ini telah dihapus.",
        editTestTag = "edit_article_button",
        deleteTestTag = "delete_article_button",
        onToggleFavorite = { article?.let(onToggleFavorite) },
        onEdit = { article?.let { onEdit(it.id) } },
        onDelete = { article?.let(onDelete) },
        onToggleShareWithLunari = onToggleShareWithLunari,
        onBack = onBack,
        isMissing = article == null
    )
}
