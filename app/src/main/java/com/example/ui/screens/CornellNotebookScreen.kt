package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CornellNoteEntity
import com.example.data.local.SubjectEntity
import com.example.data.repository.LearningRepository
import com.example.learning.CornellAiDraft
import com.example.learning.LearningUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalUniverseColors
import com.example.ui.theme.PlayfairDisplayFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CornellNotesListScreen(
    learningState: LearningUiState,
    initialSubjectId: Long = 0L,
    onBack: () -> Unit,
    onOpenEditor: (Long, Long) -> Unit,
    onToggleFavorite: (CornellNoteEntity) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onTogglePin: (CornellNoteEntity) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current
    var selectedSubjectId by remember(initialSubjectId) {
        mutableStateOf(if (initialSubjectId > 0L) initialSubjectId else null)
    }
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // "ALL" | "PINNED" | "FAVORITES"
    var isGridView by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CornellNoteEntity?>(null) }

    val subjectMap = remember(learningState.subjects) {
        learningState.subjects.associateBy { it.id }
    }

    val filteredNotes = remember(learningState.cornellNotes, selectedSubjectId, searchQuery, filterMode) {
        val q = searchQuery.trim().lowercase()
        learningState.cornellNotes
            .filter { note ->
                val subjOk = selectedSubjectId == null || note.subjectId == selectedSubjectId
                val modeOk = when (filterMode) {
                    "PINNED" -> note.isPinned
                    "FAVORITES" -> note.isFavorite
                    else -> true
                }
                val cuePlain = RichTextCodec.toPlainText(note.cueText).lowercase()
                val notesPlain = RichTextCodec.toPlainText(note.notesText).lowercase()
                val queryOk = q.isBlank() ||
                    q in note.title.lowercase() ||
                    q in note.topic.lowercase() ||
                    q in note.folderName.lowercase() ||
                    q in cuePlain ||
                    q in notesPlain ||
                    q in note.manualSummary.lowercase()
                subjOk && modeOk && queryOk
            }
            .sortedWith(compareByDescending<CornellNoteEntity> { it.isPinned }.thenByDescending { it.updatedAt })
    }

    if (pendingDelete != null) {
        ConfirmDeleteDialog(
            title = "Hapus Catatan Cornell?",
            message = "Catatan “${pendingDelete!!.title}” akan dihapus permanen.",
            onConfirm = {
                onDeleteNote(pendingDelete!!.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    ReflectAtmosphereBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                EditorialTopBar(
                    title = "Cornell Digital Notebook",
                    subtitle = "${learningState.cornellNotes.size} catatan • Cue • Notes • Summary",
                    onBack = onBack,
                    actions = {
                        IconButton(
                            onClick = { isGridView = !isGridView },
                            modifier = Modifier.testTag("cornell_layout_toggle")
                        ) {
                            Icon(
                                imageVector = if (isGridView) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                                contentDescription = if (isGridView) "Tampilan daftar" else "Tampilan grid",
                                tint = uColors.inkPrimary
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { onOpenEditor(0L, selectedSubjectId ?: 0L) },
                    containerColor = uColors.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = { Icon(Icons.Outlined.Add, null) },
                    text = { Text("Catatan Cornell") },
                    modifier = Modifier.testTag("cornell_add_fab")
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .testTag("cornell_list_screen")
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari kata kunci Cue, materi, folder, atau topik...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, "Bersihkan")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("Semua") }
                    )
                    FilterChip(
                        selected = filterMode == "PINNED",
                        onClick = { filterMode = if (filterMode == "PINNED") "ALL" else "PINNED" },
                        leadingIcon = { Icon(Icons.Outlined.PushPin, null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Disematkan") }
                    )
                    FilterChip(
                        selected = filterMode == "FAVORITES",
                        onClick = { filterMode = if (filterMode == "FAVORITES") "ALL" else "FAVORITES" },
                        leadingIcon = { Icon(Icons.Outlined.FavoriteBorder, null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Favorit") }
                    )
                    if (learningState.subjects.isNotEmpty()) {
                        FilterChip(
                            selected = selectedSubjectId == null,
                            onClick = { selectedSubjectId = null },
                            label = { Text("Semua Mapel") }
                        )
                        learningState.subjects.forEach { subj ->
                            FilterChip(
                                selected = selectedSubjectId == subj.id,
                                onClick = {
                                    selectedSubjectId = if (selectedSubjectId == subj.id) null else subj.id
                                },
                                label = { Text(subj.name) }
                            )
                        }
                    }
                }

                if (filteredNotes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = uColors.cardSurface,
                            border = BorderStroke(1.dp, uColors.hairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.MenuBook, null, tint = uColors.primary, modifier = Modifier.size(36.dp))
                                Text("Belum ada catatan Cornell", fontWeight = FontWeight.SemiBold, color = uColors.inkPrimary)
                                Text(
                                    "Gunakan metode Cornell dengan Highlighter, Sampul Kustom, dan Kolase Foto secara manual atau dengan bantuan AI.",
                                    fontSize = 12.sp,
                                    color = uColors.inkSecondary
                                )
                                Button(onClick = { onOpenEditor(0L, selectedSubjectId ?: 0L) }) {
                                    Text("+ Buat Catatan Cornell")
                                }
                            }
                        }
                    }
                } else if (isGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            val subjName = note.subjectId?.let { subjectMap[it]?.name } ?: "Umum"
                            CornellNoteSummaryCard(
                                note = note,
                                subjectName = subjName,
                                compact = true,
                                onClick = { onOpenEditor(note.id, note.subjectId ?: 0L) },
                                onTogglePin = { onTogglePin(note) },
                                onToggleFavorite = { onToggleFavorite(note) },
                                onDelete = { pendingDelete = note }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredNotes, key = { it.id }) { note ->
                            val subjName = note.subjectId?.let { subjectMap[it]?.name } ?: "Umum"
                            CornellNoteSummaryCard(
                                note = note,
                                subjectName = subjName,
                                compact = false,
                                onClick = { onOpenEditor(note.id, note.subjectId ?: 0L) },
                                onTogglePin = { onTogglePin(note) },
                                onToggleFavorite = { onToggleFavorite(note) },
                                onDelete = { pendingDelete = note }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CornellNoteSummaryCard(
    note: CornellNoteEntity,
    subjectName: String,
    compact: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val coverConfig = remember(note.coverConfigJson, note.coverImagePath) {
        LunariDocumentCodec.parseCoverConfig(note.coverConfigJson, note.coverImagePath)
    }
    val collages = remember(note.collagesJson) {
        LunariDocumentCodec.parseCollages(note.collagesJson)
    }
    val cuePreview = remember(note.cueText) { RichTextCodec.toPlainText(note.cueText) }
    val notesPreview = remember(note.notesText) { RichTextCodec.toPlainText(note.notesText) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = uColors.cardSurface,
        border = BorderStroke(1.dp, if (note.isPinned) uColors.primary.copy(alpha = 0.55f) else uColors.hairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 11.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (coverConfig.hasVisualCover) {
                LunariCoverBanner(
                    coverConfig = coverConfig,
                    title = if (compact) note.title else "",
                    subtitle = if (compact) subjectName else "",
                    height = if (compact) 86.dp else 112.dp,
                    cornerRadius = 12.dp,
                    isHomeMode = true
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(shape = RoundedCornerShape(8.dp), color = uColors.primarySoft) {
                        Text(
                            text = subjectName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = uColors.primaryDeep,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (collages.isNotEmpty()) {
                        Icon(Icons.Outlined.Collections, "Kolase", tint = uColors.inkMuted, modifier = Modifier.size(14.dp))
                    }
                }
                Row {
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (note.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Sematkan",
                            tint = if (note.isPinned) uColors.primary else uColors.inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (note.isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (note.isFavorite) uColors.error else uColors.inkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (!compact) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Delete, "Hapus", tint = uColors.inkMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            Text(
                note.title.ifBlank { "Catatan Cornell" },
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = PlayfairDisplayFamily),
                fontWeight = FontWeight.Bold,
                color = uColors.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (note.topic.isNotBlank()) {
                Text("Topik: ${note.topic}", fontSize = 12.sp, color = uColors.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(0.38f),
                        shape = RoundedCornerShape(10.dp),
                        color = uColors.sandSurface
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("CUE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = uColors.error)
                            Text(
                                cuePreview.ifBlank { "Kata kunci..." },
                                fontSize = 11.sp,
                                color = uColors.inkSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(0.62f),
                        shape = RoundedCornerShape(10.dp),
                        color = uColors.sandSurface
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text("NOTES", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = uColors.primary)
                            Text(
                                notesPreview.ifBlank { "Penjelasan utama..." },
                                fontSize = 11.sp,
                                color = uColors.inkSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                Text(
                    notesPreview.ifBlank { cuePreview },
                    fontSize = 11.sp,
                    color = uColors.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "Diperbarui ${formatShortDate(note.updatedAt)}",
                fontSize = 11.sp,
                color = uColors.inkMuted
            )
        }
    }
}

@Composable
fun CornellEditorScreen(
    existingNote: CornellNoteEntity?,
    initialSubjectId: Long,
    academicYearDefault: String,
    subjects: List<SubjectEntity>,
    isGeneratingAiAssist: Boolean,
    onBack: () -> Unit,
    onSaveAttachmentUri: suspend (Uri) -> String?,
    onRequestAiAssist: suspend (subjectName: String, title: String, notesText: String) -> CornellAiDraft?,
    onSaveNote: (
        id: Long,
        subjectId: Long?,
        academicYear: String,
        title: String,
        topic: String,
        cueText: String,
        notesText: String,
        manualSummary: String,
        aiSummary: String,
        attachmentPaths: List<String>,
        isFavorite: Boolean
    ) -> Unit,
    onCopyMultipleUris: suspend (List<Uri>) -> List<String> = { emptyList() },
    onSaveNoteRich: (
        id: Long,
        subjectId: Long?,
        academicYear: String,
        title: String,
        topic: String,
        cueText: String,
        notesText: String,
        manualSummary: String,
        aiSummary: String,
        attachmentPaths: List<String>,
        isFavorite: Boolean,
        coverImagePath: String?,
        coverConfigJson: String?,
        collagesJson: String?,
        cueHighlightsJson: String?,
        folderName: String?,
        isPinned: Boolean?
    ) -> Unit = { id, subjectId, academicYear, title, topic, cueText, notesText, manualSummary, aiSummary, attachmentPaths, isFavorite, _, _, _, _, _, _ ->
        onSaveNote(id, subjectId, academicYear, title, topic, cueText, notesText, manualSummary, aiSummary, attachmentPaths, isFavorite)
    },
    onAutosave: (suspend (
        id: Long,
        subjectId: Long?,
        academicYear: String,
        title: String,
        topic: String,
        cueText: String,
        notesText: String,
        manualSummary: String,
        aiSummary: String,
        attachmentPaths: List<String>,
        isFavorite: Boolean,
        coverImagePath: String?,
        coverConfigJson: String?,
        collagesJson: String?,
        cueHighlightsJson: String?,
        folderName: String?,
        isPinned: Boolean?
    ) -> Long?)? = null
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current
    val scope = rememberCoroutineScope()

    var draftNoteId by remember(existingNote?.id) { mutableLongStateOf(existingNote?.id ?: 0L) }
    var title by remember(existingNote?.id) { mutableStateOf(existingNote?.title.orEmpty()) }
    var topic by remember(existingNote?.id) { mutableStateOf(existingNote?.topic.orEmpty()) }
    var folderName by remember(existingNote?.id) { mutableStateOf(existingNote?.folderName.orEmpty()) }
    var subjectId by remember(existingNote?.id, initialSubjectId) {
        mutableStateOf(
            existingNote?.subjectId ?: initialSubjectId.takeIf { it > 0L }
        )
    }
    var academicYear by remember(existingNote?.id) {
        mutableStateOf(existingNote?.academicYear?.ifBlank { academicYearDefault } ?: academicYearDefault)
    }
    var manualSummary by remember(existingNote?.id) { mutableStateOf(existingNote?.manualSummary.orEmpty()) }
    var aiSummary by remember(existingNote?.id) { mutableStateOf(existingNote?.aiSummary.orEmpty()) }
    var isFavorite by remember(existingNote?.id) { mutableStateOf(existingNote?.isFavorite ?: false) }
    var isPinned by remember(existingNote?.id) { mutableStateOf(existingNote?.isPinned ?: false) }

    val cueRichState = rememberRichWritingState(existingNote?.id to "cue", existingNote?.cueText.orEmpty())
    val notesWorkspace = rememberLunariWorkspaceState(
        key = existingNote?.id to "notes",
        initialBody = existingNote?.notesText.orEmpty(),
        initialCoverJson = existingNote?.coverConfigJson,
        initialCoverImagePath = existingNote?.coverImagePath.orEmpty(),
        initialCollagesJson = existingNote?.collagesJson
    )
    val notesRichState = notesWorkspace.primaryRichState

    var activeRichTarget by remember { mutableStateOf("NOTES") } // "CUE" or "NOTES"
    var showCoverStudio by remember { mutableStateOf(false) }
    var showCollageStudio by remember { mutableStateOf(false) }
    var editingCollage by remember { mutableStateOf<CollageBlockData?>(null) }
    var autosaveStatus by remember { mutableStateOf("") }

    val attachments = remember(existingNote?.id) {
        mutableStateListOf<String>().apply {
            existingNote?.attachmentPathsJson?.let { addAll(LearningRepository.parseJsonStringList(it)) }
        }
    }

    val activeRichForToolbar = if (activeRichTarget == "CUE") cueRichState else notesRichState

    // Sync collage photos into attachmentPaths so existing archive/photo expectations remain consistent
    val allAttachmentPaths = remember(attachments.toList(), notesWorkspace.collages.toList()) {
        (attachments + notesWorkspace.collages.flatMap { c -> c.photos.map { it.path } }).distinct()
    }

    // Silent Debounced Autosave
    val encodedCue = cueRichState.encodedBody()
    val encodedNotes = notesWorkspace.encodeBody()
    val encodedCover = notesWorkspace.encodeCoverJson()
    val encodedCollages = notesWorkspace.encodeCollagesJson()
    var hasInitializedAutosave by remember(existingNote?.id) { mutableStateOf(false) }
    LaunchedEffect(
        title,
        topic,
        folderName,
        subjectId,
        academicYear,
        encodedCue,
        encodedNotes,
        manualSummary,
        aiSummary,
        allAttachmentPaths,
        isFavorite,
        isPinned,
        encodedCover,
        encodedCollages
    ) {
        if (!hasInitializedAutosave) {
            hasInitializedAutosave = true
            return@LaunchedEffect
        }
        val hasContent = title.isNotBlank() ||
            notesRichState.textValue.text.isNotBlank() ||
            cueRichState.textValue.text.isNotBlank()
        if (onAutosave == null || !hasContent) return@LaunchedEffect
        autosaveStatus = "Menyimpan draf..."
        delay(1700)
        val savedId = onAutosave(
            draftNoteId,
            subjectId,
            academicYear,
            title,
            topic,
            encodedCue,
            encodedNotes,
            manualSummary,
            aiSummary,
            allAttachmentPaths,
            isFavorite,
            notesWorkspace.coverConfig.imagePath,
            encodedCover,
            encodedCollages,
            "",
            folderName,
            isPinned
        )
        if (savedId != null && savedId > 0L) {
            draftNoteId = savedId
            autosaveStatus = "Tersimpan otomatis"
        } else {
            autosaveStatus = ""
        }
    }

    if (showCoverStudio) {
        LunariCoverStudioSheet(
            initialConfig = notesWorkspace.coverConfig,
            noteTitle = title.ifBlank { "Catatan Cornell" },
            noteSubtitle = topic,
            onCopyImageUri = onSaveAttachmentUri,
            onApply = { updated ->
                notesWorkspace.coverConfig = updated
                showCoverStudio = false
            },
            onDismiss = { showCoverStudio = false }
        )
    }

    if (showCollageStudio || editingCollage != null) {
        LunariCollageStudioSheet(
            initialCollage = editingCollage,
            onCopyMultipleUris = onCopyMultipleUris,
            onCopySingleUri = onSaveAttachmentUri,
            onSaveCollage = { saved ->
                notesWorkspace.upsertCollage(saved)
                showCollageStudio = false
                editingCollage = null
            },
            onDeleteCollage = editingCollage?.let { target ->
                {
                    notesWorkspace.removeCollage(target.id)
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

    val activeSubjectName = subjects.firstOrNull { it.id == subjectId }?.name.orEmpty()

    ReflectAtmosphereBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                EditorialTopBar(
                    title = if (existingNote == null) "Catatan Cornell Baru" else "Sunting Cornell Note",
                    subtitle = activeSubjectName.ifBlank { "Sistem Catatan Cornell" },
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = { isPinned = !isPinned }) {
                            Icon(
                                imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = "Sematkan",
                                tint = if (isPinned) uColors.primary else uColors.inkSecondary
                            )
                        }
                        IconButton(onClick = { isFavorite = !isFavorite }) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorit",
                                tint = if (isFavorite) uColors.error else uColors.inkSecondary
                            )
                        }
                        Button(
                            onClick = {
                                onSaveNoteRich(
                                    draftNoteId,
                                    subjectId,
                                    academicYear,
                                    title,
                                    topic,
                                    cueRichState.encodedBody(),
                                    notesWorkspace.encodeBody(),
                                    manualSummary,
                                    aiSummary,
                                    allAttachmentPaths,
                                    isFavorite,
                                    notesWorkspace.coverConfig.imagePath,
                                    notesWorkspace.encodeCoverJson(),
                                    notesWorkspace.encodeCollagesJson(),
                                    "",
                                    folderName,
                                    isPinned
                                )
                            },
                            enabled = title.isNotBlank() ||
                                notesRichState.textValue.text.isNotBlank() ||
                                cueRichState.textValue.text.isNotBlank() ||
                                notesWorkspace.extraBlocks.isNotEmpty(),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("cornell_save_button")
                        ) {
                            Text("Simpan")
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
                    .navigationBarsPadding()
            ) {
                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val isWide = maxWidth >= 680.dp
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                            .testTag("cornell_editor_screen"),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Optional Custom Cover Banner for Cornell Notebook
                        if (notesWorkspace.coverConfig.hasVisualCover) {
                            LunariCoverBanner(
                                coverConfig = notesWorkspace.coverConfig,
                                title = title.ifBlank { "Catatan Cornell" },
                                subtitle = topic.ifBlank { activeSubjectName },
                                height = 148.dp,
                                isHomeMode = false,
                                onClick = { showCoverStudio = true }
                            )
                        }

                        // Header Metadata Card
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = uColors.cardSurface,
                            border = BorderStroke(1.dp, uColors.hairlineBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "IDENTITAS & SAMPUL CORNELL",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = uColors.inkMuted
                                    )
                                    TextButton(
                                        onClick = { showCoverStudio = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("cornell_cover_studio_trigger")
                                    ) {
                                        Icon(Icons.Outlined.Palette, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (notesWorkspace.coverConfig.hasVisualCover) "Ubah Sampul" else "+ Sampul", fontSize = 12.sp)
                                    }
                                }
                                OutlinedTextField(
                                    value = title,
                                    onValueChange = { title = it },
                                    label = { Text("Judul Catatan") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cornell_title_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = topic,
                                        onValueChange = { topic = it },
                                        label = { Text("Topik / Bab") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("cornell_topic_input")
                                    )
                                    OutlinedTextField(
                                        value = academicYear,
                                        onValueChange = { academicYear = it },
                                        label = { Text("Tahun") },
                                        singleLine = true,
                                        modifier = Modifier.width(110.dp)
                                    )
                                }
                                OutlinedTextField(
                                    value = folderName,
                                    onValueChange = { folderName = it },
                                    label = { Text("Folder / Modul Belajar (Opsional)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (subjects.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(selected = subjectId == null, onClick = { subjectId = null }, label = { Text("Umum") })
                                        subjects.forEach { subj ->
                                            FilterChip(selected = subjectId == subj.id, onClick = { subjectId = subj.id }, label = { Text(subj.name) })
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Highlighter & Rich Format Toolbar targeting active Cue / Notes column
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = uColors.cardSurface,
                            border = BorderStroke(1.dp, uColors.hairlineBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "FORMAT & STABILO (${if (activeRichTarget == "CUE") "KOLOM CUE" else "KOLOM NOTES"})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = uColors.inkMuted
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterChip(
                                            selected = activeRichTarget == "CUE",
                                            onClick = { activeRichTarget = "CUE" },
                                            label = { Text("Cue", fontSize = 11.sp) }
                                        )
                                        FilterChip(
                                            selected = activeRichTarget == "NOTES",
                                            onClick = { activeRichTarget = "NOTES" },
                                            label = { Text("Notes", fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FormatIconTile(
                                        icon = Icons.Outlined.FormatBold,
                                        contentDescription = "Tebal",
                                        active = activeRichForToolbar.activeBold,
                                        testTag = "cornell_bold_btn",
                                        onClick = { activeRichForToolbar.toggleBold() }
                                    )
                                    FormatIconTile(
                                        icon = Icons.Outlined.FormatItalic,
                                        contentDescription = "Miring",
                                        active = activeRichForToolbar.activeItalic,
                                        testTag = "cornell_italic_btn",
                                        onClick = { activeRichForToolbar.toggleItalic() }
                                    )
                                    FormatIconTile(
                                        icon = Icons.Outlined.FormatUnderlined,
                                        contentDescription = "Garis bawah",
                                        active = activeRichForToolbar.activeUnderline,
                                        testTag = "cornell_underline_btn",
                                        onClick = { activeRichForToolbar.toggleUnderline() }
                                    )
                                    RichTextCodec.highlightOptions.forEachIndexed { idx, opt ->
                                        val selected = activeRichForToolbar.activeHighlightHex.equals(opt.hex, ignoreCase = true)
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .clickable {
                                                    activeRichForToolbar.selectHighlight(opt.hex, applyToParagraphIfCollapsed = true)
                                                }
                                                .testTag("cornell_highlight_$idx"),
                                            shape = RoundedCornerShape(50),
                                            color = if (opt.hex.isBlank()) uColors.sandSurface else opt.previewColor,
                                            border = BorderStroke(if (selected) 2.dp else 0.8.dp, if (selected) uColors.primary else uColors.hairlineBorder)
                                        ) {
                                            Text(
                                                text = if (opt.hex.isBlank()) "Clear" else opt.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (opt.hex.isBlank()) uColors.inkPrimary else Color(0xFF1E2228),
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Classic Cornell Two-Column / Responsive Section: Cue + Notes
                        val cueVisualTransformation = remember(cueRichState.spans, uColors.inkPrimary) {
                            RichTextVisualTransformation(cueRichState.spans, uColors.inkPrimary)
                        }
                        val notesVisualTransformation = remember(notesRichState.spans, uColors.inkPrimary) {
                            RichTextVisualTransformation(notesRichState.spans, uColors.inkPrimary)
                        }

                        val cueColumnCard: @Composable (Modifier) -> Unit = { mod ->
                            Surface(
                                modifier = mod,
                                shape = RoundedCornerShape(18.dp),
                                color = uColors.cardSurface,
                                border = BorderStroke(
                                    width = if (activeRichTarget == "CUE") 1.5.dp else 1.dp,
                                    color = uColors.error.copy(alpha = if (activeRichTarget == "CUE") 0.65f else 0.35f)
                                )
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("A. CUE COLUMN", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = uColors.error)
                                        Text("Kata kunci • Pertanyaan", fontSize = 11.sp, color = uColors.inkMuted)
                                    }
                                    OutlinedTextField(
                                        value = cueRichState.textValue,
                                        onValueChange = { cueRichState.onTextValueChanged(it) },
                                        placeholder = { Text("Tulis kata kunci, pertanyaan penting, konsep inti, istilah...") },
                                        minLines = if (isWide) 10 else 5,
                                        visualTransformation = cueVisualTransformation,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { if (it.isFocused) activeRichTarget = "CUE" }
                                            .testTag("cornell_cue_input")
                                    )
                                }
                            }
                        }

                        val notesColumnCard: @Composable (Modifier) -> Unit = { mod ->
                            Surface(
                                modifier = mod,
                                shape = RoundedCornerShape(18.dp),
                                color = uColors.cardSurface,
                                border = BorderStroke(
                                    width = if (activeRichTarget == "NOTES") 1.5.dp else 1.dp,
                                    color = uColors.primary.copy(alpha = if (activeRichTarget == "NOTES") 0.65f else 0.35f)
                                )
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("B. NOTES COLUMN", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = uColors.primary)
                                        TextButton(
                                            onClick = {
                                                editingCollage = null
                                                showCollageStudio = true
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.testTag("cornell_collage_trigger")
                                        ) {
                                            Icon(Icons.Outlined.Collections, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("+ Kolase Foto", fontSize = 11.sp)
                                        }
                                    }
                                    OutlinedTextField(
                                        value = notesRichState.textValue,
                                        onValueChange = { notesRichState.onTextValueChanged(it) },
                                        placeholder = { Text("Penjelasan utama, definisi, rumus, contoh, observasi kelas...") },
                                        minLines = if (isWide) 10 else 7,
                                        visualTransformation = notesVisualTransformation,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { if (it.isFocused) activeRichTarget = "NOTES" }
                                            .testTag("cornell_notes_input")
                                    )

                                    // Rich Structured Blocks & Scrapbook Collages inside Cornell Notes!
                                    LunariStructuredBlocksEditor(
                                        workspace = notesWorkspace,
                                        onEditCollage = { target -> editingCollage = target }
                                    )

                                    if (attachments.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            attachments.forEachIndexed { idx, path ->
                                                Box(modifier = Modifier.size(84.dp)) {
                                                    LocalFileImage(
                                                        path = path,
                                                        contentDescription = "Lampiran catatan $idx",
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .clip(RoundedCornerShape(10.dp))
                                                    )
                                                    Surface(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(4.dp)
                                                            .size(22.dp)
                                                            .clickable { attachments.removeAt(idx) },
                                                        shape = CircleShape,
                                                        color = Color.Black.copy(alpha = 0.6f)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(Icons.Outlined.Close, "Hapus foto", tint = Color.White, modifier = Modifier.size(14.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                cueColumnCard(Modifier.weight(0.36f))
                                notesColumnCard(Modifier.weight(0.64f))
                            }
                        } else {
                            cueColumnCard(Modifier.fillMaxWidth())
                            notesColumnCard(Modifier.fillMaxWidth())
                        }

                        // C. SUMMARY SECTION (Manual & AI separated clearly)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = uColors.cardSurface,
                            border = BorderStroke(1.dp, uColors.hairlineBorder)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("C. SUMMARY SECTION", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = uColors.tertiary)
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val plainNotes = RichTextCodec.toPlainText(notesWorkspace.encodeBody())
                                                val draft = onRequestAiAssist(activeSubjectName, title, plainNotes)
                                                if (draft != null) {
                                                    val curCue = cueRichState.textValue.text
                                                    val nextCue = if (curCue.isBlank()) {
                                                        draft.cueText
                                                    } else if (draft.cueText.isNotBlank()) {
                                                        "$curCue\n\n[Saran Cue AI]\n${draft.cueText}"
                                                    } else {
                                                        curCue
                                                    }
                                                    cueRichState.onTextValueChanged(TextFieldValue(nextCue))
                                                    aiSummary = draft.aiSummary
                                                }
                                            }
                                        },
                                        enabled = (notesRichState.textValue.text.isNotBlank() || notesWorkspace.extraBlocks.isNotEmpty()) && !isGeneratingAiAssist,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("cornell_ai_assist_button")
                                    ) {
                                        if (isGeneratingAiAssist) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(6.dp))
                                        }
                                        Text(if (isGeneratingAiAssist) "Menyusun..." else "Bantu Cue & Ringkasan AI", fontSize = 11.sp)
                                    }
                                }

                                OutlinedTextField(
                                    value = manualSummary,
                                    onValueChange = { manualSummary = it },
                                    label = { Text("Ringkasan Manual (Tulisanmu Sendiri)") },
                                    placeholder = { Text("Kesimpulan dan intisari dengan bahasamu sendiri...") },
                                    minLines = 3,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cornell_manual_summary_input")
                                )

                                OutlinedTextField(
                                    value = aiSummary,
                                    onValueChange = { aiSummary = it },
                                    label = { Text("Ringkasan AI (Opsional & Dapat Disunting)") },
                                    placeholder = { Text("Kosong hingga kamu meminta bantuan AI atau mengisinya sendiri...") },
                                    minLines = 3,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cornell_ai_summary_input")
                                )
                            }
                        }
                    }
                }

                // Thumb-Friendly Bottom Formatting, Highlighter, Collage & Cover Studio Dock for Cornell
                LunariThumbEditorDock(
                    workspace = notesWorkspace,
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
