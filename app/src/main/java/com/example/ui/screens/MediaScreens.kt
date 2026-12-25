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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CollectionEntity
import com.example.data.local.MediaItemEntity
import com.example.data.local.MediaTypes
import com.example.data.local.PhotoOrientations
import com.example.ui.collections.OceanBlueBackground
import com.example.ui.collections.OceanBlueColors
import com.example.ui.collections.rememberOceanPalette
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private val SUGGESTED_PHOTO_TAGS = listOf(
    "senja", "perjalanan", "potret", "hujan", "malam", "alam", "sahabat", "arsitektur", "tenang", "laut"
)

private val SUGGESTED_VIDEO_TAGS = listOf(
    "kenangan", "liburan", "malam", "alam", "musik", "harian", "sinematik", "hujan", "perjalanan"
)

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

    var selectedUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var tags by rememberSaveable { mutableStateOf("") }
    var selectedCollectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isFavorite by rememberSaveable { mutableStateOf(false) }
    var selectedOrientation by rememberSaveable { mutableStateOf(PhotoOrientations.PORTRAIT) }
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

    fun acceptUri(uri: Uri?) {
        if (uri == null) return
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        selectedUri = uri
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> acceptUri(uri) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> acceptUri(uri) }

    fun launchGalleryOrFallback() {
        val mime = if (isVideo) "video/*" else "image/*"
        try {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(
                    if (isVideo) ActivityResultContracts.PickVisualMedia.VideoOnly
                    else ActivityResultContracts.PickVisualMedia.ImageOnly
                )
            )
        } catch (_: android.content.ActivityNotFoundException) {
            runCatching { documentPickerLauncher.launch(arrayOf(mime)) }.onFailure { err ->
                android.widget.Toast.makeText(
                    context,
                    SafeImageProcessor.describeError(err),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        } catch (t: Throwable) {
            runCatching { documentPickerLauncher.launch(arrayOf(mime)) }.onFailure { err ->
                android.widget.Toast.makeText(
                    context,
                    SafeImageProcessor.describeError(err ?: t),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val palette = rememberOceanPalette()

    OceanBlueBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .imePadding()
        ) {
            StudioFloatingTopBar(
                title = if (isVideo) "Arsip Video Baru" else "Arsip Foto Baru",
                subtitle = if (isVideo) "Simpan potongan gerak & suara" else "Bingkai momen pribadimu",
                onBack = onBack,
                saveLabel = "Simpan",
                isBusy = isBusy,
                saveTestTag = "save_media_button",
                onSave = {
                    val orientationToSave = if (isVideo) PhotoOrientations.AUTO else selectedOrientation
                    onSave(selectedUri, title, description, tags, selectedCollectionId, isFavorite, orientationToSave)
                },
                leadingAction = {
                    IconButton(onClick = { isFavorite = !isFavorite }) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (isFavorite) OceanBlueColors.StarGold else palette.textSecondary
                        )
                    }
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Hero Visual Canvas & Borderless Title Stage
                StudioHeroStageCard {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 210.dp, max = 268.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (palette.isDark) Color(0xFF0A1927) else palette.accentSoft)
                                .clickable { launchGalleryOrFallback() }
                                .testTag("pick_media_box"),
                            contentAlignment = Alignment.Center
                        ) {
                            val currentUri = selectedUri
                            if (currentUri != null) {
                                if (!isVideo) {
                                    val previewMod = if (selectedOrientation == PhotoOrientations.LANDSCAPE) {
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                    } else {
                                        Modifier
                                            .fillMaxHeight()
                                            .aspectRatio(0.75f)
                                            .clip(RoundedCornerShape(14.dp))
                                    }
                                    BoundedAsyncImage(
                                        model = currentUri,
                                        contentDescription = "Pratinjau foto",
                                        modifier = previewMod,
                                        contentScale = ContentScale.Crop,
                                        maxDecodePx = 960
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    if (palette.isDark) {
                                                        listOf(
                                                            OceanBlueColors.OceanBlue.copy(alpha = 0.30f),
                                                            OceanBlueColors.DeepSea.copy(alpha = 0.92f)
                                                        )
                                                    } else {
                                                        listOf(
                                                            palette.accentSoft,
                                                            palette.surfaceElevated
                                                        )
                                                    }
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(18.dp)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = palette.accent.copy(alpha = 0.22f),
                                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                                                modifier = Modifier.size(62.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.PlayArrow,
                                                        contentDescription = "Video dipilih",
                                                        tint = if (palette.isDark) OceanBlueColors.SoftWhite else palette.accent,
                                                        modifier = Modifier.size(34.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "Video siap diabadikan",
                                                fontFamily = PlayfairDisplayFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 18.sp,
                                                color = palette.textPrimary
                                            )
                                            Text(
                                                text = currentUri.lastPathSegment?.substringAfterLast('/') ?: "Berkas video terpilih",
                                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                StudioReplacePill(
                                    label = if (isVideo) "Ganti video" else "Ganti foto",
                                    icon = if (isVideo) Icons.Outlined.VideoLibrary else Icons.Outlined.PhotoCamera,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                )
                            } else {
                                StudioArtworkPlaceholder(
                                    icon = if (isVideo) Icons.Outlined.VideoCall else Icons.Outlined.AddPhotoAlternate,
                                    label = if (isVideo) "Ketuk untuk memilih video" else "Ketuk untuk memilih foto",
                                    hint = "Disalin aman ke ruang privat Persuari",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Borderless Editorial Title right inside the hero stage
                        StudioHeroTitleField(
                            overline = if (isVideo) "Judul Video" else "Judul Momen",
                            value = title,
                            placeholder = if (isVideo) "Tulis judul video..." else "Beri nama momen ini...",
                            onValueChange = { title = it },
                            inputTestTag = "media_title_input"
                        )
                    }
                }

                // 2. Quick Picker & Favorite Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioShortcutPill(
                        label = if (isVideo) "Galeri Video" else "Galeri Foto",
                        icon = if (isVideo) Icons.Outlined.VideoLibrary else Icons.Outlined.PhotoLibrary,
                        emphasized = true,
                        onClick = { launchGalleryOrFallback() },
                        modifier = Modifier.weight(1f)
                    )
                    StudioShortcutPill(
                        label = "Berkas",
                        icon = Icons.Outlined.FolderOpen,
                        onClick = {
                            runCatching {
                                documentPickerLauncher.launch(arrayOf(if (isVideo) "video/*" else "image/*"))
                            }.onFailure { err ->
                                android.widget.Toast.makeText(
                                    context,
                                    SafeImageProcessor.describeError(err),
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        modifier = Modifier.weight(0.75f)
                    )
                }

                // 3. Orientation selector for Photos (preserves testTags)
                if (!isVideo) {
                    PhotoOrientationSelector(
                        selectedOrientation = selectedOrientation,
                        helperText = autoDetectedLabel
                            ?: "Susunan galeri otomatis menyesuaikan pilihanmu.",
                        onSelect = { selectedOrientation = it }
                    )
                }

                // 4. Story / Reflection Scrapbook Card
                StudioReflectionCard(
                    heading = if (isVideo) "Cerita di Balik Video" else "Cerita di Balik Foto",
                    value = description,
                    placeholder = if (isVideo) {
                        "Apa yang membuat rekaman ini ingin kamu simpan? Tulis suasananya di sini..."
                    } else {
                        "Di mana foto ini diambil, dan apa yang kamu rasakan saat itu?"
                    },
                    onValueChange = { description = it },
                    minTextHeightDp = 96
                )

                // 5. Visual FlowRow Tag Picker (zero CSV typing)
                StudioTagFlowPicker(
                    heading = "Suasana & Tag",
                    suggestedTags = if (isVideo) SUGGESTED_VIDEO_TAGS else SUGGESTED_PHOTO_TAGS,
                    tagsCsv = tags,
                    onTagsCsvChange = { tags = it },
                    customPlaceholder = "Mis. pantai, 2026..."
                )

                // 6. Optional Collection Chips
                if (collections.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StudioEyebrowLabel("Simpan ke Koleksi (Opsional)")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StudioOptionPill(
                                label = "Tanpa Koleksi",
                                active = selectedCollectionId == null,
                                icon = Icons.Outlined.LayersClear,
                                palette = palette,
                                onClick = { selectedCollectionId = null }
                            )
                            collections.forEach { col ->
                                StudioOptionPill(
                                    label = col.title,
                                    active = selectedCollectionId == col.id,
                                    icon = Icons.Outlined.CollectionsBookmark,
                                    palette = palette,
                                    onClick = { selectedCollectionId = col.id }
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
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

        val palette = rememberOceanPalette()
        ModalBottomSheet(
            onDismissRequest = { editingItem = null },
            containerColor = palette.bgBottom,
            contentColor = palette.textPrimary,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                StudioFloatingTopBar(
                    title = if (target.type == MediaTypes.VIDEO) "Sunting Video" else "Sunting Foto",
                    subtitle = "Perbarui cerita & suasana",
                    backIcon = Icons.Outlined.Close,
                    useStatusBarPadding = false,
                    onBack = { editingItem = null },
                    onSave = {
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
                    }
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StudioHeroStageCard {
                        StudioHeroTitleField(
                            overline = if (target.type == MediaTypes.VIDEO) "Judul Video" else "Judul Foto",
                            value = editTitle,
                            placeholder = "Beri nama momen ini...",
                            onValueChange = { editTitle = it }
                        )
                    }
                    StudioReflectionCard(
                        heading = "Cerita di Baliknya",
                        value = editDesc,
                        placeholder = "Tulis kesan atau catatan kecil...",
                        onValueChange = { editDesc = it },
                        minTextHeightDp = 88
                    )
                    StudioTagFlowPicker(
                        heading = "Suasana & Tag",
                        suggestedTags = if (target.type == MediaTypes.VIDEO) SUGGESTED_VIDEO_TAGS else SUGGESTED_PHOTO_TAGS,
                        tagsCsv = editTags,
                        onTagsCsvChange = { editTags = it }
                    )
                    if (target.type != MediaTypes.VIDEO) {
                        PhotoOrientationSelector(
                            selectedOrientation = editOrientation,
                            helperText = "Atur kelompok foto pada arsip galeri & tampilan buku.",
                            onSelect = { editOrientation = it }
                        )
                    }
                    if (collections.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StudioEyebrowLabel("Koleksi")
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StudioOptionPill(
                                    label = "Tanpa Koleksi",
                                    active = editCollectionId == null,
                                    icon = Icons.Outlined.LayersClear,
                                    palette = palette,
                                    onClick = { editCollectionId = null }
                                )
                                collections.forEach { col ->
                                    StudioOptionPill(
                                        label = col.title,
                                        active = editCollectionId == col.id,
                                        icon = Icons.Outlined.CollectionsBookmark,
                                        palette = palette,
                                        onClick = { editCollectionId = col.id }
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            editingItem = null
                            pendingDeleteItem = target
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.8.dp, Color(0xFFFF8A8A).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("media_edit_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFFF8A8A),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (target.type == MediaTypes.VIDEO) "Hapus Video" else "Hapus Foto",
                            color = Color(0xFFFF8A8A)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }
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
    val palette = rememberOceanPalette()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StudioEyebrowLabel("Bingkai Tampilan Foto")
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
            style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
            color = palette.textMuted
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
    val palette = rememberOceanPalette()
    Surface(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) palette.activePillBg else palette.glassSurface,
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.7.dp,
            color = if (selected) palette.accent.copy(alpha = 0.78f) else palette.border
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
                    .background(
                        if (selected) palette.accent.copy(alpha = 0.24f)
                        else palette.accentSoft
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (selected) palette.activePillText else palette.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) palette.activePillText else palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (selected) palette.activePillText.copy(alpha = 0.82f) else palette.textMuted
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "$title dipilih",
                    tint = palette.activePillText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
