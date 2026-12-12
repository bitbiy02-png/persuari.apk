package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.ui.UniverseUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.io.File

@Composable
fun CollectionEditorScreen(
    existing: CollectionEntity?,
    onSave: (id: Long, title: String, description: String, coverUri: Uri?, isFavorite: Boolean) -> Unit,
    onDelete: ((CollectionEntity) -> Unit)?,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current

    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var description by remember(existing?.id) { mutableStateOf(existing?.description ?: "") }
    var isFavorite by remember(existing?.id) { mutableStateOf(existing?.isFavorite ?: false) }
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) coverUri = uri }

    if (showDeleteDialog && existing != null && onDelete != null) {
        ConfirmDeleteDialog(
            title = "Hapus Koleksi?",
            message = "Koleksi “${existing.title}” akan dihapus, namun foto/tulisan di dalamnya tetap aman.",
            onConfirm = {
                showDeleteDialog = false
                onDelete(existing)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            EditorialTopBar(
                title = if (existing == null) "Koleksi Baru" else "Sunting Koleksi",
                subtitle = "Kurasi Semesta",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { isFavorite = !isFavorite }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (isFavorite) uColors.primary else uColors.inkMuted
                        )
                    }
                    if (existing != null && onDelete != null) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Hapus koleksi",
                                tint = uColors.error
                            )
                        }
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clickable {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    shape = MaterialTheme.shapes.large,
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        when {
                            coverUri != null -> BoundedAsyncImage(
                                model = coverUri,
                                contentDescription = "Sampul koleksi",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                maxDecodePx = 960
                            )
                            existing?.coverImagePath?.isNotBlank() == true &&
                                File(existing.coverImagePath).exists() -> LocalFileImage(
                                path = existing.coverImagePath,
                                contentDescription = "Sampul koleksi",
                                modifier = Modifier.fillMaxSize()
                            )
                            else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = "Pilih sampul",
                                    tint = uColors.primary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text("Pilih Gambar Sampul Koleksi", color = uColors.inkSecondary)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Koleksi") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collection_title_input"),
                    colors = universeTextFieldColors()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi Koleksi") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
            }

            Surface(
                color = uColors.cardSurface,
                border = BorderStroke(0.5.dp, uColors.hairlineBorder)
            ) {
                Button(
                    onClick = { onSave(existing?.id ?: 0L, title, description, coverUri, isFavorite) },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .height(50.dp)
                        .testTag("save_collection_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = uColors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(if (existing == null) "Buat Koleksi" else "Simpan Koleksi")
                }
            }
        }
    }
}

@Composable
fun CollectionDetailScreen(
    collection: CollectionEntity?,
    state: UniverseUiState,
    onEditCollection: (Long) -> Unit,
    onToggleFavorite: (CollectionEntity) -> Unit,
    onDeleteCollection: (CollectionEntity) -> Unit,
    onAddItemToCollection: (collectionId: Long, itemType: String, itemId: Long) -> Unit,
    onRemoveItemFromCollection: (collectionId: Long, itemType: String, itemId: Long) -> Unit,
    onOpenMedia: (Long) -> Unit,
    onOpenArticle: (Long) -> Unit,
    onOpenJournal: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current

    var showAddDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog && collection != null) {
        ConfirmDeleteDialog(
            title = "Hapus Koleksi?",
            message = "Koleksi “${collection.title}” akan dihapus.",
            onConfirm = {
                showDeleteDialog = false
                onDeleteCollection(collection)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showAddDialog && collection != null) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = uColors.cardSurfaceSolid,
            titleContentColor = uColors.inkPrimary,
            textContentColor = uColors.inkSecondary,
            title = { Text("Tambahkan ke ${collection.title}") },
            text = {
                val existingRefs = state.collectionCrossRefs
                    .filter { it.collectionId == collection.id }
                    .map { it.itemType to it.itemId }
                    .toSet()

                val candidates = buildList {
                    state.photos.forEach {
                        if ((CollectionItemTypes.PHOTO to it.id) !in existingRefs) {
                            add(Triple(CollectionItemTypes.PHOTO, it.id, "Foto: ${it.title}"))
                        }
                    }
                    state.videos.forEach {
                        if ((CollectionItemTypes.VIDEO to it.id) !in existingRefs) {
                            add(Triple(CollectionItemTypes.VIDEO, it.id, "Video: ${it.title}"))
                        }
                    }
                    state.articles.forEach {
                        if ((CollectionItemTypes.ARTICLE to it.id) !in existingRefs) {
                            add(Triple(CollectionItemTypes.ARTICLE, it.id, "Artikel: ${it.title}"))
                        }
                    }
                    state.notes.forEach {
                        if ((CollectionItemTypes.NOTE to it.id) !in existingRefs) {
                            add(Triple(CollectionItemTypes.NOTE, it.id, "Catatan: ${it.title}"))
                        }
                    }
                    state.journals.forEach {
                        if ((CollectionItemTypes.JOURNAL to it.id) !in existingRefs) {
                            add(Triple(CollectionItemTypes.JOURNAL, it.id, "Jurnal: ${it.title}"))
                        }
                    }
                }

                if (candidates.isEmpty()) {
                    Text("Semua item yang tersimpan sudah ada di koleksi ini atau belum ada item yang dibuat.")
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(candidates) { (type, id, label) ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddItemToCollection(collection.id, type, id)
                                        showAddDialog = false
                                    },
                                shape = MaterialTheme.shapes.small,
                                color = uColors.sandSurface,
                                border = BorderStroke(1.dp, uColors.hairlineBorder)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = uColors.inkPrimary,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Tutup", color = uColors.primary)
                }
            }
        )
    }

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            EditorialTopBar(
                title = collection?.title ?: "Koleksi",
                subtitle = "Album Kurasi",
                onBack = onBack,
                actions = {
                    if (collection != null) {
                        IconButton(onClick = { onToggleFavorite(collection) }) {
                            Icon(
                                imageVector = if (collection.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Favorit",
                                tint = if (collection.isFavorite) uColors.primary else uColors.inkMuted
                            )
                        }
                        IconButton(onClick = { onEditCollection(collection.id) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Sunting", tint = uColors.inkPrimary)
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = uColors.error)
                        }
                    }
                }
            )

            if (collection == null) {
                EmptyUniverseState(
                    icon = Icons.Outlined.CollectionsBookmark,
                    title = "Koleksi tidak ditemukan",
                    description = "Koleksi ini telah dihapus.",
                    actionText = "Kembali",
                    onAction = onBack
                )
            } else {
                val refs = state.collectionCrossRefs.filter { it.collectionId == collection.id }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = uColors.cardSurface,
                            border = BorderStroke(1.dp, uColors.hairlineBorder)
                        ) {
                            Column {
                                if (collection.coverImagePath.isNotBlank() && File(collection.coverImagePath).exists()) {
                                    LocalFileImage(
                                        path = collection.coverImagePath,
                                        contentDescription = collection.title,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(170.dp)
                                    )
                                } else {
                                    EditorialHorizonArtwork(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(120.dp)
                                            .background(uColors.sandSurface)
                                    )
                                }
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = collection.title,
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = uColors.inkPrimary
                                    )
                                    if (collection.description.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = collection.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = uColors.inkSecondary
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedButton(
                                        onClick = { showAddDialog = true },
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, uColors.primary)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = null,
                                            tint = uColors.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Tambah Item ke Koleksi", color = uColors.primary)
                                    }
                                }
                            }
                        }
                    }

                    if (refs.isEmpty()) {
                        item {
                            EmptyUniverseState(
                                icon = Icons.Outlined.AddToPhotos,
                                title = "Koleksi masih kosong",
                                description = "Tambahkan foto, video, catatan, artikel, atau entri jurnal ke dalam koleksi ini.",
                                actionText = "Tambah Item",
                                onAction = { showAddDialog = true }
                            )
                        }
                    } else {
                        items(refs, key = { it.id }) { ref ->
                            val itemLabel: Pair<String, String>? = when (ref.itemType) {
                                CollectionItemTypes.PHOTO, CollectionItemTypes.VIDEO ->
                                    (state.photos + state.videos).firstOrNull { it.id == ref.itemId }
                                        ?.let { (if (it.type == MediaTypes.VIDEO) "Video" else "Foto") to it.title }
                                CollectionItemTypes.ARTICLE ->
                                    state.articles.firstOrNull { it.id == ref.itemId }?.let { "Artikel" to it.title }
                                CollectionItemTypes.NOTE ->
                                    state.notes.firstOrNull { it.id == ref.itemId }?.let { "Catatan" to it.title }
                                CollectionItemTypes.JOURNAL ->
                                    state.journals.firstOrNull { it.id == ref.itemId }?.let { "Jurnal" to it.title }
                                else -> null
                            }

                            if (itemLabel != null) {
                                EditorialCard(
                                    onClick = {
                                        when (ref.itemType) {
                                            CollectionItemTypes.PHOTO, CollectionItemTypes.VIDEO -> onOpenMedia(ref.itemId)
                                            CollectionItemTypes.ARTICLE, CollectionItemTypes.NOTE -> onOpenArticle(ref.itemId)
                                            CollectionItemTypes.JOURNAL -> onOpenJournal(ref.itemId)
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = itemLabel.first.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = uColors.primary
                                            )
                                            Text(
                                                text = itemLabel.second,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = uColors.inkPrimary
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                onRemoveItemFromCollection(collection.id, ref.itemType, ref.itemId)
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.RemoveCircleOutline,
                                                contentDescription = "Keluarkan dari koleksi",
                                                tint = uColors.inkMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
