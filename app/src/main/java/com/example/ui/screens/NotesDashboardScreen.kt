package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NoteFolderEntity
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.ui.UniverseUiState
import com.example.ui.components.*
import com.example.ui.theme.*

private enum class NotesFilterTab(val label: String) {
    ALL("Semua"),
    PINNED("Disematkan"),
    FAVORITES("Favorit"),
    ARCHIVED("Arsip"),
    TRASH("Baru Dihapus")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesDashboardScreen(
    state: UniverseUiState,
    onBack: () -> Unit,
    onOpenReader: (Long) -> Unit,
    onOpenEditor: (type: String, id: Long) -> Unit,
    onCreateNoteInFolder: (folderId: Long?) -> Unit = { onOpenEditor(WritingTypes.NOTE, 0L) },
    onToggleFavorite: (WritingEntryEntity) -> Unit,
    onTogglePin: (WritingEntryEntity) -> Unit,
    onToggleArchive: (WritingEntryEntity) -> Unit,
    onDuplicate: (WritingEntryEntity) -> Unit,
    onMoveToFolder: (WritingEntryEntity, Long?) -> Unit,
    onSoftDelete: (WritingEntryEntity) -> Unit,
    onRestore: (WritingEntryEntity) -> Unit,
    onPermanentDelete: (WritingEntryEntity) -> Unit,
    onSaveFolder: (name: String, colorHex: String) -> Unit,
    onDeleteFolder: (Long) -> Unit,
    onCopyCoverImageUri: suspend (Uri) -> String?,
    onSaveCoverUpdate: (WritingEntryEntity, CoverStyleConfig) -> Unit
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current

    var searchQuery by remember { mutableStateOf("") }
    var isGridLayout by remember { mutableStateOf(true) }
    var activeTab by remember { mutableStateOf(NotesFilterTab.ALL) }
    var selectedFolderId by remember { mutableStateOf<Long?>(null) }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var newFolderColor by remember { mutableStateOf("#5B8FA8") }

    var movingNote by remember { mutableStateOf<WritingEntryEntity?>(null) }
    var coverEditingNote by remember { mutableStateOf<WritingEntryEntity?>(null) }
    var permanentDeletingNote by remember { mutableStateOf<WritingEntryEntity?>(null) }

    val folderMap = remember(state.noteFolders) {
        state.noteFolders.associateBy { it.id }
    }

    val allActiveWritings = remember(state.notes, state.articles) {
        (state.notes + state.articles).sortedWith(
            compareByDescending<WritingEntryEntity> { it.isPinned }
                .thenByDescending { it.updatedAt }
        )
    }

    val displayedNotes = remember(
        allActiveWritings,
        state.archivedWritings,
        state.trashedWritings,
        activeTab,
        selectedFolderId,
        searchQuery
    ) {
        val source = when (activeTab) {
            NotesFilterTab.ARCHIVED -> state.archivedWritings
            NotesFilterTab.TRASH -> state.trashedWritings
            NotesFilterTab.PINNED -> allActiveWritings.filter { it.isPinned }
            NotesFilterTab.FAVORITES -> allActiveWritings.filter { it.isFavorite }
            NotesFilterTab.ALL -> allActiveWritings
        }
        val byFolder = if (selectedFolderId != null && activeTab !in setOf(NotesFilterTab.ARCHIVED, NotesFilterTab.TRASH)) {
            source.filter { it.folderId == selectedFolderId }
        } else {
            source
        }
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) {
            byFolder
        } else {
            byFolder.filter { entry ->
                val plain = RichTextCodec.toPlainText(entry.body).lowercase()
                q in entry.title.lowercase() ||
                    q in entry.subtitle.lowercase() ||
                    q in entry.category.lowercase() ||
                    q in entry.tags.lowercase() ||
                    q in plain
            }
        }
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = uColors.cardSurfaceSolid,
            titleContentColor = uColors.inkPrimary,
            textContentColor = uColors.inkSecondary,
            title = { Text("Folder Catatan Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        label = { Text("Nama Folder") },
                        placeholder = { Text("Mis. Kuliah, Jurnal Ide, Proyek") },
                        singleLine = true,
                        modifier = Modifier.testTag("new_folder_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("#5B8FA8", "#3B6FA0", "#6B5CA5", "#2F7A57", "#C7831C").forEach { hex ->
                            val c = RichTextCodec.parseHexColor(hex) ?: uColors.primary
                            Surface(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clickable { newFolderColor = hex },
                                shape = CircleShape,
                                color = c,
                                border = BorderStroke(
                                    width = if (newFolderColor == hex) 2.5.dp else 1.dp,
                                    color = if (newFolderColor == hex) uColors.inkPrimary else Color.Transparent
                                )
                            ) {}
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveFolder(newFolderName.trim(), newFolderColor)
                        newFolderName = ""
                        showCreateFolderDialog = false
                    },
                    enabled = newFolderName.isNotBlank()
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Batal") }
            }
        )
    }

    if (movingNote != null) {
        val target = movingNote!!
        AlertDialog(
            onDismissRequest = { movingNote = null },
            containerColor = uColors.cardSurfaceSolid,
            title = { Text("Pindahkan ke Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ListItem(
                        headlineContent = { Text("Tanpa Folder (Umum)") },
                        leadingContent = { Icon(Icons.Outlined.FolderOff, null) },
                        modifier = Modifier.clickable {
                            onMoveToFolder(target, null)
                            movingNote = null
                        }
                    )
                    state.noteFolders.forEach { folder ->
                        ListItem(
                            headlineContent = { Text(folder.name) },
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.Folder,
                                    null,
                                    tint = RichTextCodec.parseHexColor(folder.colorHex) ?: uColors.primary
                                )
                            },
                            modifier = Modifier.clickable {
                                onMoveToFolder(target, folder.id)
                                movingNote = null
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { movingNote = null }) { Text("Tutup") }
            }
        )
    }

    if (permanentDeletingNote != null) {
        val target = permanentDeletingNote!!
        ConfirmDeleteDialog(
            title = "Hapus Permanen?",
            message = "Catatan “${target.title}” akan dihapus selamanya dan tidak dapat dipulihkan.",
            onConfirm = {
                onPermanentDelete(target)
                permanentDeletingNote = null
            },
            onDismiss = { permanentDeletingNote = null }
        )
    }

    coverEditingNote?.let { target ->
        val existingCover = remember(target.id, target.coverConfigJson, target.coverImagePath) {
            LunariDocumentCodec.parseCoverConfig(target.coverConfigJson, target.coverImagePath)
        }
        LunariCoverStudioSheet(
            initialConfig = existingCover,
            noteTitle = target.title,
            noteSubtitle = target.category.ifBlank { formatShortDate(target.updatedAt) },
            onCopyImageUri = onCopyCoverImageUri,
            onApply = { updatedCover ->
                onSaveCoverUpdate(target, updatedCover)
                coverEditingNote = null
            },
            onDismiss = { coverEditingNote = null }
        )
    }

    ReflectAtmosphereBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("notes_dashboard_screen")
        ) {
            // 1. Sleek Compact Header
            NotesDashboardCompactTopBar(
                totalCount = allActiveWritings.size,
                folderCount = state.noteFolders.size,
                isGridLayout = isGridLayout,
                onBack = onBack,
                onToggleLayout = { isGridLayout = !isGridLayout }
            )

            // 2. Proportional Sleek Search Bar
            NotesDashboardSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // 3. Horizontal Scrollable Filter Tabs
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(NotesFilterTab.entries, key = { it.name }) { tab ->
                    val count = when (tab) {
                        NotesFilterTab.ALL -> allActiveWritings.size
                        NotesFilterTab.PINNED -> allActiveWritings.count { it.isPinned }
                        NotesFilterTab.FAVORITES -> allActiveWritings.count { it.isFavorite }
                        NotesFilterTab.ARCHIVED -> state.archivedWritings.size
                        NotesFilterTab.TRASH -> state.trashedWritings.size
                    }
                    val selected = activeTab == tab
                    Surface(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable { activeTab = tab }
                            .testTag("notes_tab_${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(50),
                        color = if (selected) {
                            uColors.primary
                        } else {
                            uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.56f else 0.74f)
                        },
                        border = BorderStroke(
                            width = 0.9.dp,
                            color = if (selected) uColors.primary else uColors.hairlineBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else uColors.inkPrimary,
                                maxLines = 1
                            )
                            if (count > 0) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp
                                    ),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                    } else {
                                        uColors.inkSecondary
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Unified Scrollable Workspace (Folder Hierarchy + Notes Grid/List + Contextual Inline Add)
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val columns = when {
                    maxWidth >= 840.dp -> 3
                    else -> 2
                }
                val openNote: (WritingEntryEntity) -> Unit = { note ->
                    if (note.type == WritingTypes.NOTE) {
                        onOpenEditor(note.type, note.id)
                    } else {
                        onOpenReader(note.id)
                    }
                }

                if (isGridLayout) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "folders_section", span = { GridItemSpan(maxLineSpan) }) {
                            NotesFolderHierarchyCard(
                                folders = state.noteFolders,
                                selectedFolderId = selectedFolderId,
                                enabled = activeTab !in setOf(NotesFilterTab.ARCHIVED, NotesFilterTab.TRASH),
                                onSelectFolder = { folderId ->
                                    selectedFolderId = if (selectedFolderId == folderId) null else folderId
                                },
                                onSelectAllFolders = { selectedFolderId = null },
                                onCreateFolder = { showCreateFolderDialog = true }
                            )
                        }

                        item(key = "notes_section_header", span = { GridItemSpan(maxLineSpan) }) {
                            NotesListSectionHeader(
                                displayedCount = displayedNotes.size,
                                folderName = selectedFolderId?.let { folderMap[it]?.name },
                                onCreateNote = { onCreateNoteInFolder(selectedFolderId) }
                            )
                        }

                        if (displayedNotes.isEmpty()) {
                            item(key = "notes_empty_state", span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyUniverseState(
                                        icon = if (activeTab == NotesFilterTab.TRASH) {
                                            Icons.Outlined.DeleteOutline
                                        } else {
                                            Icons.Outlined.StickyNote2
                                        },
                                        title = when (activeTab) {
                                            NotesFilterTab.TRASH -> "Belum ada catatan yang dihapus"
                                            NotesFilterTab.ARCHIVED -> "Belum ada catatan di arsip"
                                            else -> "Belum ada catatan di tampilan ini"
                                        },
                                        description = "Ketuk + Catatan di bagian daftar untuk mulai menulis dengan highlight, kolase foto, dan sampul kustom.",
                                        actionText = null,
                                        onAction = null
                                    )
                                }
                            }
                        } else {
                            items(displayedNotes, key = { it.id }) { note ->
                                NoteDashboardCard(
                                    note = note,
                                    folder = note.folderId?.let { folderMap[it] },
                                    inTrash = activeTab == NotesFilterTab.TRASH,
                                    isGridCard = true,
                                    onClick = { openNote(note) },
                                    onEdit = { onOpenEditor(note.type, note.id) },
                                    onCustomizeCover = { coverEditingNote = note },
                                    onToggleFavorite = { onToggleFavorite(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onToggleArchive = { onToggleArchive(note) },
                                    onDuplicate = { onDuplicate(note) },
                                    onMoveFolder = { movingNote = note },
                                    onSoftDelete = { onSoftDelete(note) },
                                    onRestore = { onRestore(note) },
                                    onPermanentDelete = { permanentDeletingNote = note }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "folders_section") {
                            NotesFolderHierarchyCard(
                                folders = state.noteFolders,
                                selectedFolderId = selectedFolderId,
                                enabled = activeTab !in setOf(NotesFilterTab.ARCHIVED, NotesFilterTab.TRASH),
                                onSelectFolder = { folderId ->
                                    selectedFolderId = if (selectedFolderId == folderId) null else folderId
                                },
                                onSelectAllFolders = { selectedFolderId = null },
                                onCreateFolder = { showCreateFolderDialog = true }
                            )
                        }

                        item(key = "notes_section_header") {
                            NotesListSectionHeader(
                                displayedCount = displayedNotes.size,
                                folderName = selectedFolderId?.let { folderMap[it]?.name },
                                onCreateNote = { onCreateNoteInFolder(selectedFolderId) }
                            )
                        }

                        if (displayedNotes.isEmpty()) {
                            item(key = "notes_empty_state") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyUniverseState(
                                        icon = if (activeTab == NotesFilterTab.TRASH) {
                                            Icons.Outlined.DeleteOutline
                                        } else {
                                            Icons.Outlined.StickyNote2
                                        },
                                        title = when (activeTab) {
                                            NotesFilterTab.TRASH -> "Belum ada catatan yang dihapus"
                                            NotesFilterTab.ARCHIVED -> "Belum ada catatan di arsip"
                                            else -> "Belum ada catatan di tampilan ini"
                                        },
                                        description = "Ketuk + Catatan di bagian daftar untuk mulai menulis dengan highlight, kolase foto, dan sampul kustom.",
                                        actionText = null,
                                        onAction = null
                                    )
                                }
                            }
                        } else {
                            items(displayedNotes, key = { it.id }) { note ->
                                NoteDashboardCard(
                                    note = note,
                                    folder = note.folderId?.let { folderMap[it] },
                                    inTrash = activeTab == NotesFilterTab.TRASH,
                                    isGridCard = false,
                                    onClick = { openNote(note) },
                                    onEdit = { onOpenEditor(note.type, note.id) },
                                    onCustomizeCover = { coverEditingNote = note },
                                    onToggleFavorite = { onToggleFavorite(note) },
                                    onTogglePin = { onTogglePin(note) },
                                    onToggleArchive = { onToggleArchive(note) },
                                    onDuplicate = { onDuplicate(note) },
                                    onMoveFolder = { movingNote = note },
                                    onSoftDelete = { onSoftDelete(note) },
                                    onRestore = { onRestore(note) },
                                    onPermanentDelete = { permanentDeletingNote = note }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesDashboardCompactTopBar(
    totalCount: Int,
    folderCount: Int,
    isGridLayout: Boolean,
    onBack: () -> Unit,
    onToggleLayout: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("top_bar_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Kembali",
                tint = uColors.inkPrimary
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Dasbor Catatan",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = uColors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$totalCount catatan • $folderCount folder",
                style = MaterialTheme.typography.labelSmall,
                color = uColors.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            shape = CircleShape,
            color = uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.68f else 0.80f),
            border = BorderStroke(0.9.dp, uColors.hairlineBorder)
        ) {
            IconButton(
                onClick = onToggleLayout,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("notes_layout_toggle")
            ) {
                Icon(
                    imageVector = if (isGridLayout) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                    contentDescription = if (isGridLayout) "Tampilan daftar" else "Tampilan grid",
                    tint = uColors.inkPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun NotesDashboardSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
        shape = RoundedCornerShape(15.dp),
        color = uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.68f else 0.84f),
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = uColors.primary,
                modifier = Modifier.size(18.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Cari judul, tag, atau isi catatan...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = uColors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = uColors.inkPrimary),
                    cursorBrush = SolidColor(uColors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notes_dashboard_search")
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Bersihkan pencarian",
                    tint = uColors.inkMuted,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onQueryChange("") }
                )
            }
        }
    }
}

@Composable
private fun NotesFolderHierarchyCard(
    folders: List<NoteFolderEntity>,
    selectedFolderId: Long?,
    enabled: Boolean,
    onSelectFolder: (Long) -> Unit,
    onSelectAllFolders: () -> Unit,
    onCreateFolder: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.62f else 0.78f),
        border = BorderStroke(0.9.dp, uColors.hairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FolderCopy,
                        contentDescription = null,
                        tint = uColors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Folder Catatan",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = uColors.inkPrimary
                    )
                }

                Surface(
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onCreateFolder)
                        .testTag("notes_add_folder_chip"),
                    shape = RoundedCornerShape(50),
                    color = uColors.primary.copy(alpha = if (uColors.isDark) 0.22f else 0.14f),
                    border = BorderStroke(0.8.dp, uColors.primary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CreateNewFolder,
                            contentDescription = "Tambah folder",
                            tint = uColors.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "+ Folder",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = uColors.primary
                        )
                    }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "all_folders") {
                    val isAllSelected = selectedFolderId == null
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = enabled, onClick = onSelectAllFolders),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAllSelected) {
                            uColors.primary.copy(alpha = if (uColors.isDark) 0.28f else 0.18f)
                        } else {
                            uColors.bg.copy(alpha = if (uColors.isDark) 0.40f else 0.55f)
                        },
                        border = BorderStroke(
                            0.9.dp,
                            if (isAllSelected) uColors.primary.copy(alpha = 0.7f) else uColors.hairlineBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = if (isAllSelected) uColors.primary else uColors.inkSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Semua Folder",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = uColors.inkPrimary
                            )
                        }
                    }
                }

                items(folders, key = { it.id }) { folder ->
                    val isSelected = selectedFolderId == folder.id
                    val fColor = RichTextCodec.parseHexColor(folder.colorHex) ?: uColors.primary
                    Surface(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = enabled) { onSelectFolder(folder.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            fColor.copy(alpha = if (uColors.isDark) 0.30f else 0.20f)
                        } else {
                            uColors.bg.copy(alpha = if (uColors.isDark) 0.40f else 0.55f)
                        },
                        border = BorderStroke(
                            0.9.dp,
                            if (isSelected) fColor else uColors.hairlineBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(fColor)
                            )
                            Text(
                                text = folder.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = uColors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesListSectionHeader(
    displayedCount: Int,
    folderName: String?,
    onCreateNote: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = if (folderName.isNullOrBlank()) "Daftar Catatan" else "Folder: $folderName",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = uColors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$displayedCount catatan tersedia",
                style = MaterialTheme.typography.labelSmall,
                color = uColors.inkSecondary
            )
        }

        Surface(
            modifier = Modifier
                .heightIn(min = 38.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onCreateNote)
                .testTag("notes_dashboard_create_fab"),
            shape = RoundedCornerShape(50),
            color = uColors.primary
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "+ Catatan",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun NoteDashboardCard(
    note: WritingEntryEntity,
    folder: NoteFolderEntity?,
    inTrash: Boolean,
    isGridCard: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onCustomizeCover: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveFolder: () -> Unit,
    onSoftDelete: () -> Unit,
    onRestore: () -> Unit,
    onPermanentDelete: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    val coverConfig = remember(note.coverConfigJson, note.coverImagePath) {
        LunariDocumentCodec.parseCoverConfig(note.coverConfigJson, note.coverImagePath)
    }
    val collages = remember(note.collagesJson) {
        LunariDocumentCodec.parseCollages(note.collagesJson)
    }
    val plainExcerpt = remember(note.body) {
        RichTextCodec.toPlainText(note.body)
    }
    val accentColor = remember(folder?.colorHex, note.type) {
        folder?.colorHex?.let { RichTextCodec.parseHexColor(it) }
            ?: if (note.type == WritingTypes.ARTICLE) uColors.secondary else uColors.primary
    }
    val badgeLabel = folder?.name ?: note.category.ifBlank {
        if (note.type == WritingTypes.ARTICLE) "Esai" else "Catatan"
    }

    val overflowMenu: @Composable () -> Unit = {
        Box {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { menuExpanded = true }
                    .testTag("note_card_menu_${note.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Menu catatan",
                    tint = uColors.inkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                if (!inTrash) {
                    DropdownMenuItem(
                        text = { Text("Sunting") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Ubah Sampul") },
                        leadingIcon = { Icon(Icons.Outlined.Palette, null) },
                        onClick = {
                            menuExpanded = false
                            onCustomizeCover()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (note.isPinned) "Lepas Sematan" else "Sematkan") },
                        leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                        onClick = {
                            menuExpanded = false
                            onTogglePin()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (note.isFavorite) "Hapus Favorit" else "Tandai Favorit") },
                        leadingIcon = { Icon(Icons.Outlined.FavoriteBorder, null) },
                        onClick = {
                            menuExpanded = false
                            onToggleFavorite()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Pindah Folder") },
                        leadingIcon = { Icon(Icons.Outlined.FolderOpen, null) },
                        onClick = {
                            menuExpanded = false
                            onMoveFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplikasi") },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (note.isArchived) "Pulihkan dari Arsip" else "Arsipkan") },
                        leadingIcon = { Icon(Icons.Outlined.Archive, null) },
                        onClick = {
                            menuExpanded = false
                            onToggleArchive()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus") },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = uColors.error) },
                        onClick = {
                            menuExpanded = false
                            onSoftDelete()
                        }
                    )
                } else {
                    DropdownMenuItem(
                        text = { Text("Pulihkan Catatan") },
                        leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, null) },
                        onClick = {
                            menuExpanded = false
                            onRestore()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus Permanen") },
                        leadingIcon = { Icon(Icons.Outlined.DeleteForever, null, tint = uColors.error) },
                        onClick = {
                            menuExpanded = false
                            onPermanentDelete()
                        }
                    )
                }
            }
        }
    }

    if (isGridCard) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(232.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onClick)
                .testTag("note_dashboard_card_${note.id}"),
            shape = RoundedCornerShape(18.dp),
            color = uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.78f else 0.88f),
            border = BorderStroke(
                width = 1.dp,
                color = if (note.isPinned) uColors.primary.copy(alpha = 0.6f) else uColors.hairlineBorder
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Consistent Visual Header Slot (same height on every grid card)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    if (coverConfig.hasVisualCover) {
                        LunariCoverBanner(
                            coverConfig = coverConfig,
                            title = "",
                            subtitle = "",
                            height = 78.dp,
                            cornerRadius = 12.dp,
                            isHomeMode = true
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            accentColor.copy(alpha = if (uColors.isDark) 0.30f else 0.20f),
                                            uColors.tertiary.copy(alpha = if (uColors.isDark) 0.24f else 0.16f)
                                        )
                                    )
                                )
                                .border(0.8.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (note.type == WritingTypes.ARTICLE) {
                                    Icons.Outlined.AutoStories
                                } else {
                                    Icons.Outlined.Description
                                },
                                contentDescription = null,
                                tint = accentColor.copy(alpha = 0.72f),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    if (note.isPinned || collages.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (note.isPinned) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF0A1D32).copy(alpha = 0.65f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Disematkan",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .size(11.dp)
                                    )
                                }
                            }
                            if (collages.isNotEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF0A1D32).copy(alpha = 0.65f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Collections,
                                        contentDescription = "Berisi kolase",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(4.dp)
                                            .size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Category Pill + 3-Dot Menu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = if (uColors.isDark) 0.22f else 0.14f),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = uColors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    overflowMenu()
                }

                // Title
                Text(
                    text = note.title.ifBlank { "Catatan Tanpa Judul" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp
                    ),
                    color = uColors.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // Excerpt
                Text(
                    text = plainExcerpt.ifBlank { "Ketuk untuk mulai menulis catatan." },
                    style = MaterialTheme.typography.bodySmall.copy(
                        lineHeight = 15.sp,
                        fontStyle = if (plainExcerpt.isBlank()) FontStyle.Italic else FontStyle.Normal
                    ),
                    color = if (plainExcerpt.isBlank()) uColors.inkMuted else uColors.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.weight(1f))

                // Footer Date + Favorite
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatShortDate(note.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.inkMuted,
                        maxLines = 1
                    )
                    if (note.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Favorit",
                            tint = uColors.error,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    } else {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onClick)
                .testTag("note_dashboard_card_${note.id}"),
            shape = RoundedCornerShape(18.dp),
            color = uColors.cardSurface.copy(alpha = if (uColors.isDark) 0.78f else 0.88f),
            border = BorderStroke(
                width = 1.dp,
                color = if (note.isPinned) uColors.primary.copy(alpha = 0.6f) else uColors.hairlineBorder
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    if (coverConfig.hasVisualCover) {
                        LunariCoverBanner(
                            coverConfig = coverConfig,
                            title = "",
                            subtitle = "",
                            height = 72.dp,
                            cornerRadius = 12.dp,
                            isHomeMode = true
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            accentColor.copy(alpha = if (uColors.isDark) 0.30f else 0.20f),
                                            uColors.tertiary.copy(alpha = if (uColors.isDark) 0.24f else 0.16f)
                                        )
                                    )
                                )
                                .border(0.8.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (note.type == WritingTypes.ARTICLE) {
                                    Icons.Outlined.AutoStories
                                } else {
                                    Icons.Outlined.Description
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (note.isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Disematkan",
                                tint = uColors.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accentColor.copy(alpha = if (uColors.isDark) 0.22f else 0.14f)
                        ) {
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = uColors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = formatShortDate(note.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = uColors.inkMuted,
                            maxLines = 1
                        )
                    }

                    Text(
                        text = note.title.ifBlank { "Catatan Tanpa Judul" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = uColors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = plainExcerpt.ifBlank { "Ketuk untuk mulai menulis catatan." },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontStyle = if (plainExcerpt.isBlank()) FontStyle.Italic else FontStyle.Normal
                        ),
                        color = if (plainExcerpt.isBlank()) uColors.inkMuted else uColors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    overflowMenu()
                    if (note.isFavorite) {
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = "Favorit",
                            tint = uColors.error,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
