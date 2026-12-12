package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CollectionEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.data.local.PhotoOrientations
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun MediaUploadScreen(
    isVideo: Boolean,
    collections: List<CollectionEntity>,
    isBusy: Boolean,
    onSave: (
        uri: Uri?,
        title: String,
        description: String,
        tags: String,
        collectionId: Long?,
        isFavorite: Boolean,
        orientation: String
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val uColors = LocalUniverseColors.current

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var selectedCollectionId by remember { mutableStateOf<Long?>(null) }
    var isFavorite by remember { mutableStateOf(false) }
    var selectedOrientation by remember { mutableStateOf(PhotoOrientations.PORTRAIT) }
    var autoDetectedLabel by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedUri, isVideo) {
        val uri = selectedUri
        if (!isVideo && uri != null) {
            val detected = withContext(Dispatchers.IO) {
                readImageDimensionInfoFromUri(context, uri)
            }
            if (detected != null) {
                if (detected.orientation == MediaOrientation.LANDSCAPE) {
                    selectedOrientation = PhotoOrientations.LANDSCAPE
                    autoDetectedLabel = "Terdeteksi otomatis: Landscape (${detected.width}×${detected.height})"
                } else {
                    selectedOrientation = PhotoOrientations.PORTRAIT
                    autoDetectedLabel = "Terdeteksi otomatis: Portrait (${detected.width}×${detected.height})"
                }
            }
        } else {
            autoDetectedLabel = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedUri = uri
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) selectedUri = uri
    }

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            EditorialTopBar(
                title = if (isVideo) "Unggah Video" else "Unggah Foto",
                subtitle = "Arsip Permanen Lokal",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { isFavorite = !isFavorite }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (isFavorite) uColors.primary else uColors.inkMuted
                        )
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
                        .heightIn(min = 210.dp, max = 260.dp)
                        .testTag("pick_media_box")
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(
                                    if (isVideo) ActivityResultContracts.PickVisualMedia.VideoOnly
                                    else ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                    shape = MaterialTheme.shapes.large,
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                        val currentUri = selectedUri
                        if (currentUri != null) {
                            if (!isVideo) {
                                val previewMod = if (selectedOrientation == PhotoOrientations.LANDSCAPE) {
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(12.dp))
                                } else {
                                    Modifier
                                        .height(224.dp)
                                        .aspectRatio(0.75f)
                                        .clip(RoundedCornerShape(12.dp))
                                }
                                BoundedAsyncImage(
                                    model = currentUri,
                                    contentDescription = "Pratinjau foto",
                                    modifier = previewMod,
                                    contentScale = ContentScale.Crop,
                                    maxDecodePx = 960
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(uColors.primarySoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Video dipilih",
                                            tint = uColors.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                    Text(
                                        text = "Video siap diimpor ke penyimpanan permanen",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = uColors.inkPrimary
                                    )
                                    Text(
                                        text = currentUri.lastPathSegment ?: "Berkas video terpilih",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = uColors.inkSecondary
                                    )
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isVideo) Icons.Outlined.VideoCall else Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = "Pilih media",
                                    tint = uColors.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = if (isVideo) "Ketuk untuk memilih video" else "Ketuk untuk memilih foto",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = uColors.inkPrimary
                                )
                                Text(
                                    text = "Disalin aman ke ruang privat aplikasi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = uColors.inkSecondary
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(
                                    if (isVideo) ActivityResultContracts.PickVisualMedia.VideoOnly
                                    else ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, uColors.hairlineBorder)
                    ) {
                        Text("Galeri Foto", color = uColors.primary)
                    }
                    OutlinedButton(
                        onClick = {
                            documentPickerLauncher.launch(arrayOf(if (isVideo) "video/*" else "image/*"))
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, uColors.hairlineBorder)
                    ) {
                        Text("Pilih Berkas", color = uColors.inkSecondary)
                    }
                }

                if (!isVideo) {
                    PhotoOrientationSelector(
                        selectedOrientation = selectedOrientation,
                        helperText = autoDetectedLabel
                            ?: "Pilih pengelompokan foto di galeri agar susunan rapi.",
                        onSelect = { selectedOrientation = it }
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(if (isVideo) "Judul Video" else "Judul Foto") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("media_title_input"),
                    colors = universeTextFieldColors()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi atau Cerita di Baliknya") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )

                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tag (pisahkan dengan koma)") },
                    placeholder = { Text("senja, kenangan, perjalanan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )

                if (collections.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "MASUKKAN KE KOLEKSI (OPSIONAL)",
                            style = MaterialTheme.typography.labelSmall,
                            color = uColors.inkMuted
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UniverseTagChip(
                                label = "Tanpa Koleksi",
                                selected = selectedCollectionId == null,
                                onClick = { selectedCollectionId = null }
                            )
                            collections.forEach { col ->
                                UniverseTagChip(
                                    label = col.title,
                                    selected = selectedCollectionId == col.id,
                                    onClick = { selectedCollectionId = col.id }
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = uColors.bg,
                border = BorderStroke(0.5.dp, uColors.hairlineBorder)
            ) {
                Button(
                    onClick = {
                        val orientationToSave = if (isVideo) PhotoOrientations.AUTO else selectedOrientation
                        onSave(selectedUri, title, description, tags, selectedCollectionId, isFavorite, orientationToSave)
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .height(50.dp)
                        .testTag("save_media_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = uColors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Menyimpan...")
                    } else {
                        Text(if (isVideo) "Simpan Video Permanen" else "Simpan Foto Permanen")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaDetailScreen(
    item: MediaItemEntity?,
    allArchiveItems: List<MediaItemEntity> = listOfNotNull(item),
    collections: List<CollectionEntity>,
    onToggleFavorite: (MediaItemEntity) -> Unit,
    onUpdateMetadata: (
        item: MediaItemEntity,
        title: String,
        description: String,
        tags: String,
        collectionId: Long?,
        isFavorite: Boolean,
        orientation: String
    ) -> Unit,
    onDelete: (MediaItemEntity) -> Unit,
    onAddNewMedia: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current

    val archiveList = remember(item, allArchiveItems) {
        if (allArchiveItems.isNotEmpty()) allArchiveItems else listOfNotNull(item)
    }

    var activeItem by remember(item?.id, archiveList) { mutableStateOf(item ?: archiveList.firstOrNull()) }
    var editingItem by remember { mutableStateOf<MediaItemEntity?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<MediaItemEntity?>(null) }

    if (pendingDeleteItem != null) {
        val target = pendingDeleteItem!!
        ConfirmDeleteDialog(
            title = "Hapus Media?",
            message = "Berkas “${target.title}” akan dihapus dari arsip dan penyimpanan internal perangkat.",
            onConfirm = {
                pendingDeleteItem = null
                onDelete(target)
            },
            onDismiss = { pendingDeleteItem = null }
        )
    }

    if (editingItem != null) {
        val target = editingItem!!
        var editTitle by remember(target.id) { mutableStateOf(target.title) }
        var editDesc by remember(target.id) { mutableStateOf(target.description) }
        var editTags by remember(target.id) { mutableStateOf(target.tags) }
        var editCollectionId by remember(target.id) { mutableStateOf(target.collectionId) }
        var editOrientation by remember(target.id) {
            mutableStateOf(resolvePhotoOrientationTag(target))
        }

        ModalBottomSheet(
            onDismissRequest = { editingItem = null },
            containerColor = uColors.cardSurface,
            contentColor = uColors.inkPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (target.type == MediaTypes.VIDEO) "Sunting Detail Video" else "Sunting Detail Foto",
                        style = MaterialTheme.typography.headlineMedium,
                        color = uColors.inkPrimary
                    )
                    IconButton(onClick = { editingItem = null }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Tutup", tint = uColors.inkMuted)
                    }
                }
                OutlinedTextField(
                    value = editTitle,
                    onValueChange = { editTitle = it },
                    label = { Text("Judul") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = editDesc,
                    onValueChange = { editDesc = it },
                    label = { Text("Deskripsi atau Cerita") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
                OutlinedTextField(
                    value = editTags,
                    onValueChange = { editTags = it },
                    label = { Text("Tag (pisahkan koma)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = universeTextFieldColors()
                )
                if (target.type != MediaTypes.VIDEO) {
                    PhotoOrientationSelector(
                        selectedOrientation = editOrientation,
                        helperText = "Atur kelompok foto pada arsip galeri & tampilan buku.",
                        onSelect = { editOrientation = it }
                    )
                }
                if (collections.isNotEmpty()) {
                    Text(
                        text = "KOLEKSI",
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.inkMuted
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UniverseTagChip(
                            label = "Tanpa Koleksi",
                            selected = editCollectionId == null,
                            onClick = { editCollectionId = null }
                        )
                        collections.forEach { col ->
                            UniverseTagChip(
                                label = col.title,
                                selected = editCollectionId == col.id,
                                onClick = { editCollectionId = col.id }
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        onUpdateMetadata(
                            target,
                            editTitle,
                            editDesc,
                            editTags,
                            editCollectionId,
                            target.isFavorite,
                            if (target.type == MediaTypes.VIDEO) PhotoOrientations.AUTO else editOrientation
                        )
                        editingItem = null
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = uColors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Simpan Perubahan")
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (item == null || archiveList.isEmpty()) {
        UniverseBackdrop {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                EditorialTopBar(
                    title = "Detail Media",
                    subtitle = "Arsip Visual",
                    onBack = onBack
                )
                EmptyUniverseState(
                    icon = Icons.Outlined.BrokenImage,
                    title = "Media tidak ditemukan",
                    description = "Item ini telah dihapus.",
                    actionText = "Kembali",
                    onAction = onBack
                )
            }
        }
    } else {
        MediaArchiveFlipbookExperience(
            items = archiveList,
            collections = collections,
            archiveTitle = if (item.type == MediaTypes.VIDEO) "Arsip Video" else "Arsip Foto",
            initialMediaId = item.id,
            startInCoverMode = false,
            onToggleFavorite = onToggleFavorite,
            onEditItem = { editingItem = it },
            onRequestDeleteItem = { pendingDeleteItem = it },
            onAddNewMedia = onAddNewMedia,
            onBack = onBack,
            onActiveItemChanged = { activeItem = it }
        )
    }
}

@Composable
fun PhotoOrientationSelector(
    selectedOrientation: String,
    helperText: String = "Pilih kelompok tata letak foto.",
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "ORIENTASI TAMPILAN FOTO",
            style = MaterialTheme.typography.labelSmall,
            color = uColors.inkMuted
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OrientationChoiceCard(
                title = "Portrait",
                subtitle = "Vertikal (3:4)",
                icon = Icons.Outlined.CropPortrait,
                selected = selectedOrientation != PhotoOrientations.LANDSCAPE,
                onClick = { onSelect(PhotoOrientations.PORTRAIT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("photo_orientation_portrait")
            )
            OrientationChoiceCard(
                title = "Landscape",
                subtitle = "Melebar (16:9)",
                icon = Icons.Outlined.CropLandscape,
                selected = selectedOrientation == PhotoOrientations.LANDSCAPE,
                onClick = { onSelect(PhotoOrientations.LANDSCAPE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("photo_orientation_landscape")
            )
        }
        Text(
            text = helperText,
            style = MaterialTheme.typography.bodySmall,
            color = uColors.inkSecondary
        )
    }
}

@Composable
private fun OrientationChoiceCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) uColors.primarySoft else uColors.cardSurface,
        border = BorderStroke(
            width = if (selected) 1.6.dp else 1.dp,
            color = if (selected) uColors.primary else uColors.hairlineBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) uColors.primary.copy(alpha = 0.18f) else uColors.sandSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (selected) uColors.primary else uColors.inkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) uColors.primaryDeep else uColors.inkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = uColors.inkSecondary
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "$title dipilih",
                    tint = uColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
