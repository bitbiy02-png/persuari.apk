package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NoteFolderEntity
import com.example.data.local.WritingEntryEntity
import com.example.data.local.WritingTypes
import com.example.ui.UniverseUiState
import com.example.ui.collections.OceanBlueBackground
import com.example.ui.collections.OceanBlueColors
import com.example.ui.collections.OceanPalette
import com.example.ui.collections.rememberOceanPalette
import com.example.ui.components.*
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File
import java.util.Locale

private enum class NotesFilterTab(val label: String) {
    ALL("Semua"),
    PINNED("Disematkan"),
    FAVORITES("Favorit"),
    ARCHIVED("Arsip"),
    TRASH("Baru Dihapus")
}

private enum class NoteSortOption(val label: String) {
    RECENTLY_UPDATED("Terbaru Diubah"),
    ALPHABETICAL("Judul A–Z"),
    OLDEST("Terlama"),
    PINNED_FIRST("Disematkan Dulu")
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
    val palette = rememberOceanPalette()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isGridLayout by rememberSaveable { mutableStateOf(true) }
    var activeTab by remember { mutableStateOf(NotesFilterTab.ALL) }
    var sortOption by rememberSaveable { mutableStateOf(NoteSortOption.PINNED_FIRST) }
    var showSortMenu by remember { mutableStateOf(false) }
    var selectedFolderId by remember { mutableStateOf<Long?>(null) }

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var newFolderColor by remember { mutableStateOf("#559FCE") }

    var movingNote by remember { mutableStateOf<WritingEntryEntity?>(null) }
    var coverEditingNote by remember { mutableStateOf<WritingEntryEntity?>(null) }
    var permanentDeletingNote by remember { mutableStateOf<WritingEntryEntity?>(null) }

    val folderMap = remember(state.noteFolders) {
        state.noteFolders.associateBy { it.id }
    }

    val allActiveWritings = remember(state.notes, state.articles) {
        (state.notes + state.articles)
    }

    val pinnedCount = remember(allActiveWritings) { allActiveWritings.count { it.isPinned } }
    val favoriteCount = remember(allActiveWritings) { allActiveWritings.count { it.isFavorite } }

    val displayedNotes = remember(
        allActiveWritings,
        state.archivedWritings,
        state.trashedWritings,
        activeTab,
        selectedFolderId,
        searchQuery,
        sortOption
    ) {
        val source = when (activeTab) {
            NotesFilterTab.ARCHIVED -> state.archivedWritings.filter { it.type != WritingTypes.WEB_CLIP }
            NotesFilterTab.TRASH -> state.trashedWritings.filter { it.type != WritingTypes.WEB_CLIP }
            NotesFilterTab.PINNED -> allActiveWritings.filter { it.isPinned }
            NotesFilterTab.FAVORITES -> allActiveWritings.filter { it.isFavorite }
            NotesFilterTab.ALL -> allActiveWritings
        }
        val byFolder = if (selectedFolderId != null && activeTab !in setOf(NotesFilterTab.ARCHIVED, NotesFilterTab.TRASH)) {
            source.filter { it.folderId == selectedFolderId }
        } else {
            source
        }
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        val searched = if (q.isBlank()) {
            byFolder
        } else {
            byFolder.filter { entry ->
                val plain = RichTextCodec.toPlainText(entry.body).lowercase(Locale.ROOT)
                q in entry.title.lowercase(Locale.ROOT) ||
                    q in entry.subtitle.lowercase(Locale.ROOT) ||
                    q in entry.category.lowercase(Locale.ROOT) ||
                    q in entry.tags.lowercase(Locale.ROOT) ||
                    q in plain
            }
        }
        when (sortOption) {
            NoteSortOption.RECENTLY_UPDATED -> searched.sortedByDescending { it.updatedAt }
            NoteSortOption.ALPHABETICAL -> searched.sortedBy { it.title.ifBlank { "zzz" }.lowercase(Locale.ROOT) }
            NoteSortOption.OLDEST -> searched.sortedBy { it.updatedAt }
            NoteSortOption.PINNED_FIRST -> searched.sortedWith(
                compareByDescending<WritingEntryEntity> { it.isPinned }
                    .thenByDescending { it.updatedAt }
            )
        }
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            containerColor = palette.surfaceElevated,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Folder Catatan Baru", fontFamily = PlayfairDisplayFamily) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        label = { Text("Nama Folder") },
                        placeholder = { Text("Mis. Ide, Refleksi, Proyek") },
                        singleLine = true,
                        modifier = Modifier.testTag("new_folder_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("#559FCE", "#3B6FA0", "#6B5CA5", "#2F7A57", "#C7831C").forEach { hex ->
                            val c = RichTextCodec.parseHexColor(hex) ?: palette.accent
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (newFolderColor == hex) 2.5.dp else 1.dp,
                                        color = if (newFolderColor == hex) palette.textPrimary else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { newFolderColor = hex }
                            )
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
            containerColor = palette.surfaceElevated,
            title = { Text("Pindahkan ke Folder", color = palette.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                    tint = RichTextCodec.parseHexColor(folder.colorHex) ?: palette.accent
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

    OceanBlueBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("notes_dashboard_screen")
        ) {
            // 1. Editorial Ocean Blue Top Bar matching MoviesCatalogScreen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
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
                        tint = palette.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Arsip Catatan",
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 23.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (allActiveWritings.isEmpty()) "Ruang ide dan tulisan pribadimu"
                        else "${allActiveWritings.size} catatan • $pinnedCount disematkan",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1
                    )
                }

                IconButton(
                    onClick = { isGridLayout = !isGridLayout },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("notes_layout_toggle")
                ) {
                    Icon(
                        imageVector = if (isGridLayout) Icons.Outlined.ViewAgenda else Icons.Outlined.GridView,
                        contentDescription = if (isGridLayout) "Tampilan daftar" else "Tampilan grid",
                        tint = palette.textPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = { onCreateNoteInFolder(selectedFolderId) },
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(48.dp)
                        .testTag("notes_dashboard_create_fab")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = palette.activePillBg,
                        border = BorderStroke(0.8.dp, OceanBlueColors.SkyBlue.copy(alpha = 0.6f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Tulis catatan baru",
                                tint = palette.activePillText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. Unified Cinematic Catalog Grid / List
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val columns = if (maxWidth >= 840.dp) 3 else 2

                // Dashboard -> Read Mode (cleanly separated from Writer Studio!)
                val openInReader: (WritingEntryEntity) -> Unit = { note ->
                    onOpenReader(note.id)
                }

                if (isGridLayout) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "stats_strip", span = { GridItemSpan(maxLineSpan) }) {
                            NotesStatsStrip(
                                totalCount = allActiveWritings.size,
                                pinnedCount = pinnedCount,
                                favoriteCount = favoriteCount,
                                folderCount = state.noteFolders.size,
                                palette = palette
                            )
                        }

                        if (allActiveWritings.isNotEmpty() || state.archivedWritings.isNotEmpty() || state.trashedWritings.isNotEmpty()) {
                            item(key = "search_sort_row", span = { GridItemSpan(maxLineSpan) }) {
                                NotesSearchAndSortRow(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    sortOption = sortOption,
                                    showSortMenu = showSortMenu,
                                    onToggleSortMenu = { showSortMenu = it },
                                    onSelectSort = { sortOption = it },
                                    palette = palette
                                )
                            }
                        }

                        item(key = "status_tabs", span = { GridItemSpan(maxLineSpan) }) {
                            NotesStatusTabsRow(
                                activeTab = activeTab,
                                onSelectTab = { activeTab = it },
                                palette = palette
                            )
                        }

                        item(key = "folder_chips", span = { GridItemSpan(maxLineSpan) }) {
                            NotesFolderChipsRow(
                                folders = state.noteFolders,
                                selectedFolderId = selectedFolderId,
                                enabled = activeTab !in setOf(NotesFilterTab.ARCHIVED, NotesFilterTab.TRASH),
                                onSelectFolder = { id ->
                                    selectedFolderId = if (selectedFolderId == id) null else id
                                },
                                onSelectAll = { selectedFolderId = null },
                                onCreateFolder = { showCreateFolderDialog = true },
                                palette = palette
                            )
                        }

                        if (displayedNotes.isEmpty()) {
                            item(key = "empty_state", span = { GridItemSpan(maxLineSpan) }) {
                                NotesOceanEmptyState(
                                    isArchiveEmpty = allActiveWritings.isEmpty() && activeTab == NotesFilterTab.ALL,
                                    tab = activeTab,
                                    palette = palette,
                                    onWriteFirst = { onCreateNoteInFolder(selectedFolderId) }
                                )
                            }
                        } else {
                            items(displayedNotes, key = { it.id }) { note ->
                                NotePosterGridCard(
                                    note = note,
                                    folder = note.folderId?.let { folderMap[it] },
                                    inTrash = activeTab == NotesFilterTab.TRASH,
                                    palette = palette,
                                    onRead = { openInReader(note) },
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
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "stats_strip") {
                            NotesStatsStrip(
                                totalCount = allActiveWritings.size,
                                pinnedCount = pinnedCount,
                                favoriteCount = favoriteCount,
                                folderCount = state.noteFolders.size,
                                palette = palette
                            )
                        }

                        if (allActiveWritings.isNotEmpty() || state.archivedWritings.isNotEmpty() || state.trashedWritings.isNotEmpty()) {
                            item(key = "search_sort_row") {
                                NotesSearchAndSortRow(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    sortOption = sortOption,
                                    showSortMenu = showSortMenu,
                                    onToggleSortMenu = { showSortMenu = it },
                                    onSelectSort = { sortOption = it },
                                    palette = palette
                                )
                            }
                        }

                        item(key = "status_tabs") {
                            NotesStatusTabsRow(
                                activeTab = activeTab,
                                onSelectTab = { activeTab = it },
                                palette = palette
                            )
                        }

                        item(key = "folder_chips") {
                            NotesFolderChipsRow(
                                folders = state.noteFolders,
                                selectedFolderId = selectedFolderId,
                                enabled = activeTab !in setOf(NotesFilterTab.ARCHIVED, NotesFilterTab.TRASH),
                                onSelectFolder = { id ->
                                    selectedFolderId = if (selectedFolderId == id) null else id
                                },
                                onSelectAll = { selectedFolderId = null },
                                onCreateFolder = { showCreateFolderDialog = true },
                                palette = palette
                            )
                        }

                        if (displayedNotes.isEmpty()) {
                            item(key = "empty_state") {
                                NotesOceanEmptyState(
                                    isArchiveEmpty = allActiveWritings.isEmpty() && activeTab == NotesFilterTab.ALL,
                                    tab = activeTab,
                                    palette = palette,
                                    onWriteFirst = { onCreateNoteInFolder(selectedFolderId) }
                                )
                            }
                        } else {
                            items(displayedNotes, key = { it.id }) { note ->
                                NoteArchiveListCard(
                                    note = note,
                                    folder = note.folderId?.let { folderMap[it] },
                                    inTrash = activeTab == NotesFilterTab.TRASH,
                                    palette = palette,
                                    onRead = { openInReader(note) },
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
private fun NotesStatsStrip(
    totalCount: Int,
    pinnedCount: Int,
    favoriteCount: Int,
    folderCount: Int,
    palette: OceanPalette
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.glassSurface,
        border = BorderStroke(0.8.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NotesMiniStat("Total", totalCount.toString(), palette)
            Box(Modifier.width(0.8.dp).height(26.dp).background(palette.border))
            NotesMiniStat("Semat", pinnedCount.toString(), palette)
            Box(Modifier.width(0.8.dp).height(26.dp).background(palette.border))
            NotesMiniStat("Favorit", favoriteCount.toString(), palette)
            Box(Modifier.width(0.8.dp).height(26.dp).background(palette.border))
            NotesMiniStat("Folder", folderCount.toString(), palette)
        }
    }
}

@Composable
private fun NotesMiniStat(label: String, value: String, palette: OceanPalette) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = palette.textMuted
        )
    }
}

@Composable
private fun NotesSearchAndSortRow(
    query: String,
    onQueryChange: (String) -> Unit,
    sortOption: NoteSortOption,
    showSortMenu: Boolean,
    onToggleSortMenu: (Boolean) -> Unit,
    onSelectSort: (NoteSortOption) -> Unit,
    palette: OceanPalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.surface.copy(alpha = 0.72f),
            border = BorderStroke(0.8.dp, palette.border),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Cari judul atau isi catatan...",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_dashboard_search")
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Bersihkan pencarian",
                            tint = palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Box {
            Surface(
                onClick = { onToggleSortMenu(true) },
                shape = RoundedCornerShape(16.dp),
                color = palette.surface.copy(alpha = 0.72f),
                border = BorderStroke(0.8.dp, palette.border),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Sort,
                        contentDescription = "Urutkan catatan",
                        tint = palette.textPrimary
                    )
                }
            }
            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { onToggleSortMenu(false) },
                containerColor = palette.surfaceElevated
            ) {
                NoteSortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                color = if (sortOption == option) palette.accent else palette.textPrimary,
                                fontWeight = if (sortOption == option) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        leadingIcon = {
                            if (sortOption == option) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            }
                        },
                        onClick = {
                            onSelectSort(option)
                            onToggleSortMenu(false)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesStatusTabsRow(
    activeTab: NotesFilterTab,
    onSelectTab: (NotesFilterTab) -> Unit,
    palette: OceanPalette
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NotesFilterTab.entries.forEach { tab ->
            val selected = activeTab == tab
            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(50),
                color = if (selected) palette.activePillBg else palette.glassSurface,
                border = BorderStroke(
                    width = if (selected) 1.dp else 0.7.dp,
                    color = if (selected) palette.accent.copy(alpha = 0.7f) else palette.border
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .heightIn(min = 42.dp)
                    .testTag("notes_tab_${tab.name.lowercase(Locale.ROOT)}")
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) palette.activePillText else palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesFolderChipsRow(
    folders: List<NoteFolderEntity>,
    selectedFolderId: Long?,
    enabled: Boolean,
    onSelectFolder: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onCreateFolder: () -> Unit,
    palette: OceanPalette
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "all_folders") {
            FilterChip(
                selected = selectedFolderId == null,
                enabled = enabled,
                onClick = onSelectAll,
                label = { Text("Semua Folder", fontSize = 11.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent.copy(alpha = 0.22f),
                    selectedLabelColor = palette.textPrimary,
                    labelColor = palette.textMuted
                )
            )
        }
        items(folders, key = { it.id }) { folder ->
            val selected = selectedFolderId == folder.id
            FilterChip(
                selected = selected,
                enabled = enabled,
                onClick = { onSelectFolder(folder.id) },
                label = { Text(folder.name, fontSize = 11.sp) },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(RichTextCodec.parseHexColor(folder.colorHex) ?: palette.accent)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent.copy(alpha = 0.22f),
                    selectedLabelColor = palette.textPrimary,
                    labelColor = palette.textMuted
                )
            )
        }
        item(key = "add_folder") {
            AssistChip(
                onClick = onCreateFolder,
                label = { Text("+ Folder", fontSize = 11.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = palette.accent
                    )
                },
                modifier = Modifier.testTag("notes_add_folder_chip")
            )
        }
    }
}

@Composable
private fun NotesOceanEmptyState(
    isArchiveEmpty: Boolean,
    tab: NotesFilterTab,
    palette: OceanPalette,
    onWriteFirst: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        border = BorderStroke(0.8.dp, palette.accent.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        if (palette.isDark) {
                            listOf(
                                OceanBlueColors.DeepSea.copy(alpha = 0.72f),
                                Color(0xFF0A1D30).copy(alpha = 0.85f)
                            )
                        } else {
                            listOf(
                                palette.surface,
                                palette.surfaceElevated
                            )
                        }
                    )
                )
                .padding(horizontal = 24.dp, vertical = 34.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(62.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(82.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accent.copy(alpha = 0.24f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (tab == NotesFilterTab.TRASH) Icons.Outlined.DeleteOutline else Icons.Outlined.EditNote,
                            contentDescription = null,
                            tint = if (palette.isDark) OceanBlueColors.IceBlue else palette.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(62.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                    )
                }

                Text(
                    text = when {
                        tab == NotesFilterTab.TRASH -> "Belum ada catatan yang dihapus"
                        tab == NotesFilterTab.ARCHIVED -> "Belum ada catatan di arsip"
                        isArchiveEmpty -> "Rak Catatanmu Menunggu Ide"
                        else -> "Tidak ada catatan yang cocok"
                    },
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp,
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isArchiveEmpty) {
                        "Tulis catatan dengan latar sampul elegan, tipografi tenang, dan ruang baca yang terpisah rapi."
                    } else {
                        "Coba ubah filter folder, tab status, atau kata kunci pencarian."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
                if (isArchiveEmpty) {
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onWriteFirst,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.activePillBg,
                            contentColor = palette.activePillText
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Tulis Catatan Pertamamu", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotePosterGridCard(
    note: WritingEntryEntity,
    folder: NoteFolderEntity?,
    inTrash: Boolean,
    palette: OceanPalette,
    onRead: () -> Unit,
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
    var menuExpanded by remember { mutableStateOf(false) }
    val coverConfig = remember(note.coverConfigJson, note.coverImagePath) {
        LunariDocumentCodec.parseCoverConfig(note.coverConfigJson, note.coverImagePath)
    }
    val collages = remember(note.collagesJson) {
        LunariDocumentCodec.parseCollages(note.collagesJson)
    }
    val plainExcerpt = remember(note.body) { RichTextCodec.toPlainText(note.body) }
    val accentColor = remember(folder?.colorHex, note.type, palette.accent) {
        folder?.colorHex?.let { RichTextCodec.parseHexColor(it) } ?: palette.accent
    }
    val badgeLabel = folder?.name ?: note.category.ifBlank {
        if (note.type == WritingTypes.ARTICLE) "Esai" else "Catatan"
    }

    val coverModel: Any? = remember(coverConfig.imagePath) {
        coverConfig.imagePath.takeIf { it.isNotBlank() }?.let { path ->
            val f = File(path)
            if (f.exists()) f else path
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(
            width = if (note.isPinned) 1.dp else 0.7.dp,
            color = if (note.isPinned) palette.accent.copy(alpha = 0.65f) else palette.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.76f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onRead)
            .testTag("note_dashboard_card_${note.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Full-bleed poster cover artwork or moody ocean gradient
            if (coverModel != null) {
                BoundedAsyncImage(
                    model = coverModel,
                    contentDescription = note.title,
                    contentScale = ContentScale.Crop,
                    maxDecodePx = 720,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val gradientColors = if (coverConfig.templateId != "none" && coverConfig.templateId != "photo") {
                    listOf(
                        RichTextCodec.parseHexColor(coverConfig.backgroundHex) ?: accentColor.copy(alpha = 0.5f),
                        RichTextCodec.parseHexColor(coverConfig.gradientEndHex) ?: Color(0xFF0A1B2D)
                    )
                } else {
                    listOf(
                        accentColor.copy(alpha = 0.42f),
                        Color(0xFF0A1B2D)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(gradientColors))
                )
                if (plainExcerpt.isNotBlank()) {
                    Text(
                        text = plainExcerpt,
                        style = MaterialTheme.typography.bodySmall.copy(
                            lineHeight = 16.sp,
                            fontSize = 11.5.sp
                        ),
                        color = Color.White.copy(alpha = 0.42f),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 12.dp, end = 44.dp, top = 40.dp)
                    )
                }
            }

            // Rich bottom cinematic scrim for razor-sharp typography
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.28f),
                            0.45f to Color.Transparent,
                            0.65f to Color(0xCC061320),
                            1.0f to Color(0xF0050F1A)
                        )
                    )
            )

            // Top micro badges
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (note.isPinned) {
                    MicroStatusCircle(icon = Icons.Filled.PushPin, desc = "Disematkan", tint = OceanBlueColors.SkyBlue)
                }
                if (note.isFavorite) {
                    MicroStatusCircle(icon = Icons.Filled.Favorite, desc = "Favorit", tint = OceanBlueColors.StarGold)
                }
                if (collages.isNotEmpty()) {
                    MicroStatusCircle(icon = Icons.Outlined.Collections, desc = "Kolase", tint = Color.White)
                }
            }

            // Top-right 3-dot overflow menu
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
            ) {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("note_card_menu_${note.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0x990A1927)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Menu catatan",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                NoteCardDropdownMenu(
                    expanded = menuExpanded,
                    inTrash = inTrash,
                    note = note,
                    palette = palette,
                    onDismiss = { menuExpanded = false },
                    onRead = onRead,
                    onEdit = onEdit,
                    onCustomizeCover = onCustomizeCover,
                    onTogglePin = onTogglePin,
                    onToggleFavorite = onToggleFavorite,
                    onMoveFolder = onMoveFolder,
                    onDuplicate = onDuplicate,
                    onToggleArchive = onToggleArchive,
                    onSoftDelete = onSoftDelete,
                    onRestore = onRestore,
                    onPermanentDelete = onPermanentDelete
                )
            }

            // Bottom poster metadata
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accentColor.copy(alpha = 0.28f),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.22f))
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = note.title.ifBlank { "Tanpa Judul" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        lineHeight = 18.sp
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = formatShortDate(note.updatedAt),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun NoteArchiveListCard(
    note: WritingEntryEntity,
    folder: NoteFolderEntity?,
    inTrash: Boolean,
    palette: OceanPalette,
    onRead: () -> Unit,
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
    var menuExpanded by remember { mutableStateOf(false) }
    val coverConfig = remember(note.coverConfigJson, note.coverImagePath) {
        LunariDocumentCodec.parseCoverConfig(note.coverConfigJson, note.coverImagePath)
    }
    val plainExcerpt = remember(note.body) { RichTextCodec.toPlainText(note.body) }
    val accentColor = remember(folder?.colorHex, note.type, palette.accent) {
        folder?.colorHex?.let { RichTextCodec.parseHexColor(it) } ?: palette.accent
    }
    val badgeLabel = folder?.name ?: note.category.ifBlank {
        if (note.type == WritingTypes.ARTICLE) "Esai" else "Catatan"
    }
    val coverModel: Any? = remember(coverConfig.imagePath) {
        coverConfig.imagePath.takeIf { it.isNotBlank() }?.let { path ->
            val f = File(path)
            if (f.exists()) f else path
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.glassSurface,
        border = BorderStroke(
            width = if (note.isPinned) 1.dp else 0.7.dp,
            color = if (note.isPinned) palette.accent.copy(alpha = 0.6f) else palette.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onRead)
            .testTag("note_dashboard_card_${note.id}")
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
                    .width(62.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                if (coverModel != null) {
                    BoundedAsyncImage(
                        model = coverModel,
                        contentDescription = note.title,
                        contentScale = ContentScale.Crop,
                        maxDecodePx = 360,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        accentColor.copy(alpha = 0.55f),
                                        if (palette.isDark) Color(0xFF0A1D30) else palette.accent
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (note.type == WritingTypes.ARTICLE) Icons.Outlined.AutoStories else Icons.Outlined.Description,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp)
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
                        Icon(Icons.Filled.PushPin, contentDescription = "Disematkan", tint = palette.accent, modifier = Modifier.size(12.dp))
                    }
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                        color = palette.accent,
                        maxLines = 1
                    )
                    Text(
                        text = "• ${formatShortDate(note.updatedAt)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.textMuted,
                        maxLines = 1
                    )
                }

                Text(
                    text = note.title.ifBlank { "Tanpa Judul" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = plainExcerpt.ifBlank { "Ketuk untuk membaca atau menyunting." },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontStyle = if (plainExcerpt.isBlank()) FontStyle.Italic else FontStyle.Normal
                    ),
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("note_card_menu_${note.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "Menu catatan",
                        tint = palette.textSecondary
                    )
                }
                NoteCardDropdownMenu(
                    expanded = menuExpanded,
                    inTrash = inTrash,
                    note = note,
                    palette = palette,
                    onDismiss = { menuExpanded = false },
                    onRead = onRead,
                    onEdit = onEdit,
                    onCustomizeCover = onCustomizeCover,
                    onTogglePin = onTogglePin,
                    onToggleFavorite = onToggleFavorite,
                    onMoveFolder = onMoveFolder,
                    onDuplicate = onDuplicate,
                    onToggleArchive = onToggleArchive,
                    onSoftDelete = onSoftDelete,
                    onRestore = onRestore,
                    onPermanentDelete = onPermanentDelete
                )
            }
        }
    }
}

@Composable
private fun MicroStatusCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    tint: Color
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color(0xB80A1927)),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = desc, tint = tint, modifier = Modifier.size(12.dp))
    }
}

@Composable
private fun NoteCardDropdownMenu(
    expanded: Boolean,
    inTrash: Boolean,
    note: WritingEntryEntity,
    palette: OceanPalette,
    onDismiss: () -> Unit,
    onRead: () -> Unit,
    onEdit: () -> Unit,
    onCustomizeCover: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveFolder: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleArchive: () -> Unit,
    onSoftDelete: () -> Unit,
    onRestore: () -> Unit,
    onPermanentDelete: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated
    ) {
        if (!inTrash) {
            DropdownMenuItem(
                text = { Text("Baca", color = palette.textPrimary) },
                leadingIcon = { Icon(Icons.Outlined.AutoStories, null, tint = palette.textPrimary) },
                onClick = { onDismiss(); onRead() }
            )
            DropdownMenuItem(
                text = { Text("Sunting", color = palette.textPrimary) },
                leadingIcon = { Icon(Icons.Outlined.Edit, null, tint = palette.textPrimary) },
                onClick = { onDismiss(); onEdit() }
            )
            DropdownMenuItem(
                text = { Text("Ubah Sampul", color = palette.textPrimary) },
                leadingIcon = { Icon(Icons.Outlined.Palette, null, tint = palette.textPrimary) },
                onClick = { onDismiss(); onCustomizeCover() }
            )
            DropdownMenuItem(
                text = { Text(if (note.isPinned) "Lepas Sematan" else "Sematkan", color = palette.textPrimary) },
                leadingIcon = { Icon(Icons.Outlined.PushPin, null, tint = palette.textPrimary) },
                onClick = { onDismiss(); onTogglePin() }
            )
            DropdownMenuItem(
                text = { Text(if (note.isFavorite) "Hapus Favorit" else "Tandai Favorit", color = palette.textPrimary) },
                leadingIcon = { Icon(Icons.Outlined.FavoriteBorder, null, tint = palette.textPrimary) },
                onClick = { onDismiss(); onToggleFavorite() }
            )
            DropdownMenuItem(
                text = { Text("Pindah Folder", color = palette.textPrimary) },
                leadingIcon = { Icon(Icons.Outlined.FolderOpen, null, tint = palette.textPrimary) },
                onClick = { onDismiss(); onMoveFolder() }
            )
            DropdownMenuItem(
                text = { Text("Duplikasi", color = palette.textPrimary) },
                leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, tint = palette.textPrimary) },
                onClick = { onDismiss(); onDuplicate() }
            )
            DropdownMenuItem(
                text = { Text(if (note.isArchived) "Pulihkan dari Arsip" else "Arsipkan", color = palette.textPrimary) },
                leadingIcon = { Icon(Icons.Outlined.Archive, null, tint = palette.textPrimary) },
                onClick = { onDismiss(); onToggleArchive() }
            )
            DropdownMenuItem(
                text = { Text("Hapus", color = Color(0xFFFF8A8A)) },
                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFFF8A8A)) },
                onClick = { onDismiss(); onSoftDelete() }
            )
        } else {
            DropdownMenuItem(
                text = { Text("Pulihkan Catatan", color = palette.textPrimary) },
                leadingIcon = { Icon(Icons.Outlined.RestoreFromTrash, null, tint = palette.textPrimary) },
                onClick = { onDismiss(); onRestore() }
            )
            DropdownMenuItem(
                text = { Text("Hapus Permanen", color = Color(0xFFFF8A8A)) },
                leadingIcon = { Icon(Icons.Outlined.DeleteForever, null, tint = Color(0xFFFF8A8A)) },
                onClick = { onDismiss(); onPermanentDelete() }
            )
        }
    }
}
