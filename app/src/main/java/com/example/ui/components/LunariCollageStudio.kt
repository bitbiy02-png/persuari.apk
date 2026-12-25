package com.example.ui.components

import android.net.Uri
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * Renders a visual scrapbook / photo collage block across all 5 curated layouts:
 * 1. Magazine collage
 * 2. Minimal grid
 * 3. Polaroid layout
 * 4. Freeform scrapbook
 * 5. Vertical photo stack
 */
@Composable
fun LunariCollageView(
    collage: CollageBlockData,
    modifier: Modifier = Modifier,
    editable: Boolean = false,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    if (collage.photos.isEmpty() && !editable) return
    val uColors = LocalUniverseColors.current

    val horizontalAlign = when (collage.alignment) {
        CollageAlignment.START -> Alignment.Start
        CollageAlignment.CENTER -> Alignment.CenterHorizontally
        CollageAlignment.END -> Alignment.End
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = horizontalAlign
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(collage.sizePreset.widthFraction)
                .testTag("collage_block_${collage.id}"),
            shape = RoundedCornerShape(18.dp),
            color = uColors.cardSurface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, uColors.hairlineBorder),
            tonalElevation = 1.dp
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (collage.title.isNotBlank() || editable) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (collage.title.isNotBlank()) {
                                Text(
                                    text = collage.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = uColors.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${collage.layout.label} • ${collage.photos.size} foto",
                                style = MaterialTheme.typography.labelSmall,
                                color = uColors.inkMuted
                            )
                        }
                        if (editable) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (onEditClick != null) {
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable(onClick = onEditClick)
                                            .testTag("edit_collage_${collage.id}"),
                                        shape = RoundedCornerShape(50),
                                        color = uColors.primarySoft
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Tune,
                                                contentDescription = "Atur kolase",
                                                tint = uColors.primaryDeep,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Atur",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = uColors.primaryDeep
                                            )
                                        }
                                    }
                                }
                                if (onDeleteClick != null) {
                                    IconButton(
                                        onClick = onDeleteClick,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Hapus kolase",
                                            tint = uColors.error,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                when (collage.layout) {
                    CollageLayoutType.MAGAZINE -> MagazineCollageBody(collage)
                    CollageLayoutType.MINIMAL_GRID -> MinimalGridCollageBody(collage)
                    CollageLayoutType.POLAROID -> PolaroidCollageBody(collage)
                    CollageLayoutType.FREEFORM_SCRAPBOOK -> FreeformScrapbookCollageBody(collage)
                    CollageLayoutType.VERTICAL_STACK -> VerticalStackCollageBody(collage)
                }
            }
        }
    }
}

@Composable
private fun MagazineCollageBody(collage: CollageBlockData) {
    val photos = collage.photos
    val baseH = collage.sizePreset.heightDp.dp
    if (photos.size == 1) {
        CollagePhotoTile(
            photo = photos[0],
            modifier = Modifier
                .fillMaxWidth()
                .height(baseH)
        )
    } else if (photos.size == 2) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(baseH),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CollagePhotoTile(photos[0], Modifier.weight(1.35f).fillMaxHeight())
            CollagePhotoTile(photos[1], Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(baseH),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CollagePhotoTile(
                    photo = photos[0],
                    modifier = Modifier
                        .weight(1.4f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CollagePhotoTile(photos[1], Modifier.weight(1f).fillMaxWidth())
                    CollagePhotoTile(photos[2], Modifier.weight(1f).fillMaxWidth())
                }
            }
            if (photos.size > 3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    photos.drop(3).take(4).forEach { item ->
                        CollagePhotoTile(item, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalGridCollageBody(collage: CollageBlockData) {
    val photos = collage.photos
    val cols = if (photos.size <= 2) photos.size.coerceAtLeast(1) else if (photos.size == 4) 2 else 3
    val rowHeight = (collage.sizePreset.heightDp / if (photos.size > cols) 1.55f else 1f).dp
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        photos.chunked(cols).forEach { rowPhotos ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowPhotos.forEach { photo ->
                    CollagePhotoTile(photo, Modifier.weight(1f).fillMaxHeight(), cornerDp = 10)
                }
                repeat(cols - rowPhotos.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PolaroidCollageBody(collage: CollageBlockData) {
    val uColors = LocalUniverseColors.current
    val photos = collage.photos
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        photos.forEachIndexed { idx, photo ->
            val rot = if (photo.rotationDeg != 0f) photo.rotationDeg else if (idx % 2 == 0) -2.2f else 2.2f
            Surface(
                modifier = Modifier
                    .width((collage.sizePreset.heightDp * 0.72f).dp)
                    .graphicsLayer { rotationZ = rot }
                    .shadow(5.dp, RoundedCornerShape(8.dp)),
                shape = RoundedCornerShape(8.dp),
                color = if (uColors.isDark) Color(0xFF282D37) else Color(0xFFFDFBF6),
                border = BorderStroke(0.8.dp, uColors.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LocalFileImage(
                        path = photo.path,
                        contentDescription = photo.caption.ifBlank { "Foto polaroid" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((collage.sizePreset.heightDp * 0.65f).dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                    Text(
                        text = photo.caption.ifBlank { "Kenangan #${idx + 1}" },
                        fontFamily = CaveatFamily,
                        fontSize = 15.sp,
                        color = if (uColors.isDark) Color(0xFFE7E2D8) else Color(0xFF3E3A35),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun FreeformScrapbookCollageBody(collage: CollageBlockData) {
    val uColors = LocalUniverseColors.current
    val photos = collage.photos
    val angles = listOf(-4.5f, 3.8f, -2.6f, 5.1f, -3.2f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (uColors.isDark) Color(0x283B4A62) else Color(0x55DCE7F5),
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        photos.chunked(2).forEachIndexed { rowIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEachIndexed { idx, photo ->
                    val globalIdx = rowIdx * 2 + idx
                    val angle = if (photo.rotationDeg != 0f) photo.rotationDeg else angles[globalIdx % angles.size]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { rotationZ = angle }
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .shadow(6.dp, RoundedCornerShape(10.dp)),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(3.dp, Color.White)
                        ) {
                            Column {
                                LocalFileImage(
                                    path = photo.path,
                                    contentDescription = photo.caption.ifBlank { "Scrapbook" },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((collage.sizePreset.heightDp * 0.56f).dp)
                                )
                                if (photo.caption.isNotBlank()) {
                                    Text(
                                        text = photo.caption,
                                        fontFamily = CaveatFamily,
                                        fontSize = 14.sp,
                                        color = Color(0xFF2B2D30),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        // Decorative washi tape strip
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .width(46.dp)
                                .height(13.dp)
                                .graphicsLayer { rotationZ = if (globalIdx % 2 == 0) -6f else 6f }
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (globalIdx % 2 == 0) Color(0xCC9BBCE0) else Color(0xCCF3DAA2)
                                )
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun VerticalStackCollageBody(collage: CollageBlockData) {
    val uColors = LocalUniverseColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        collage.photos.forEachIndexed { idx, photo ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LocalFileImage(
                    path = photo.path,
                    contentDescription = photo.caption.ifBlank { "Foto ${idx + 1}" },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((collage.sizePreset.heightDp * 0.72f).dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                if (photo.caption.isNotBlank()) {
                    Text(
                        text = photo.caption,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = uColors.inkSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CollagePhotoTile(
    photo: CollagePhotoItem,
    modifier: Modifier = Modifier,
    cornerDp: Int = 12
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerDp.dp))
    ) {
        LocalFileImage(
            path = photo.path,
            contentDescription = photo.caption.ifBlank { "Foto kolase" },
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        if (photo.caption.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = photo.caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Interactive Collage / Scrapbook Builder & Post-Save Editor Modal Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunariCollageStudioSheet(
    initialCollage: CollageBlockData?,
    onCopyMultipleUris: suspend (List<Uri>) -> List<String>,
    onCopySingleUri: suspend (Uri) -> String?,
    onSaveCollage: (CollageBlockData) -> Unit,
    onDeleteCollage: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    val scope = rememberCoroutineScope()

    var title by remember(initialCollage?.id) { mutableStateOf(initialCollage?.title ?: "") }
    var layout by remember(initialCollage?.id) {
        mutableStateOf(initialCollage?.layout ?: CollageLayoutType.MAGAZINE)
    }
    var sizePreset by remember(initialCollage?.id) {
        mutableStateOf(initialCollage?.sizePreset ?: CollageSizePreset.WIDE)
    }
    var alignment by remember(initialCollage?.id) {
        mutableStateOf(initialCollage?.alignment ?: CollageAlignment.CENTER)
    }
    val photos = remember(initialCollage?.id) {
        mutableStateListOf<CollagePhotoItem>().apply {
            initialCollage?.photos?.let { addAll(it) }
        }
    }
    val context = LocalContext.current
    var replacingPhotoIndex by remember { mutableIntStateOf(-1) }
    var isImporting by remember { mutableStateOf(false) }

    fun handleMultiPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        scope.launch {
            isImporting = true
            val copied = onCopyMultipleUris(uris)
            copied.forEach { path ->
                photos.add(CollagePhotoItem(path = path))
            }
            if (copied.isEmpty()) {
                android.widget.Toast.makeText(
                    context,
                    "Gagal memuat foto yang dipilih. Coba pilih ulang gambar.",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
            isImporting = false
        }
    }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris -> handleMultiPicked(uris) }

    val multiDocFallbackPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> handleMultiPicked(uris) }

    fun launchMultiImagePicker() {
        try {
            multiPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        } catch (_: android.content.ActivityNotFoundException) {
            runCatching { multiDocFallbackPicker.launch(arrayOf("image/*")) }.onFailure { err ->
                android.widget.Toast.makeText(
                    context,
                    SafeImageProcessor.describeError(err),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        } catch (t: Throwable) {
            runCatching { multiDocFallbackPicker.launch(arrayOf("image/*")) }.onFailure { err ->
                android.widget.Toast.makeText(
                    context,
                    SafeImageProcessor.describeError(err ?: t),
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val singleReplacePicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            val idx = replacingPhotoIndex
            replacingPhotoIndex = -1
            if (idx in photos.indices) {
                scope.launch {
                    isImporting = true
                    val copied = onCopySingleUri(uri)
                    if (!copied.isNullOrBlank()) {
                        photos[idx] = photos[idx].copy(path = copied)
                    } else {
                        android.widget.Toast.makeText(
                            context,
                            "Gagal mengganti foto. Coba pilih gambar lain.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                    isImporting = false
                }
            }
        },
        onError = { msg ->
            replacingPhotoIndex = -1
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    )

    val previewCollage = remember(title, layout, sizePreset, alignment, photos.toList()) {
        CollageBlockData(
            id = initialCollage?.id ?: java.util.UUID.randomUUID().toString(),
            layout = layout,
            sizePreset = sizePreset,
            alignment = alignment,
            title = title.trim(),
            photos = photos.toList()
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurface,
        contentColor = uColors.inkPrimary,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Studio Kolase & Scrapbook",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = uColors.inkPrimary
                    )
                    Text(
                        text = "Gabungkan beberapa foto ke dalam satu blok visual",
                        style = MaterialTheme.typography.bodySmall,
                        color = uColors.inkMuted
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (initialCollage != null && onDeleteCollage != null) {
                        IconButton(onClick = onDeleteCollage) {
                            Icon(Icons.Outlined.Delete, "Hapus kolase", tint = uColors.error)
                        }
                    }
                    Button(
                        onClick = { onSaveCollage(previewCollage) },
                        enabled = photos.isNotEmpty() && !isImporting,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("save_collage_button")
                    ) {
                        Text("Terapkan")
                    }
                }
            }

            // Live Collage Preview
            if (photos.isNotEmpty()) {
                LunariCollageView(collage = previewCollage)
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .clickable { launchMultiImagePicker() }
                        .testTag("collage_pick_photos_empty"),
                    shape = RoundedCornerShape(16.dp),
                    color = uColors.sandSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = "Pilih beberapa foto",
                            tint = uColors.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Pilih Beberapa Foto Sekaligus",
                            style = MaterialTheme.typography.titleSmall,
                            color = uColors.inkPrimary
                        )
                        Text(
                            text = "Otomatis tersusun rapi ke dalam tata letak kolase",
                            style = MaterialTheme.typography.bodySmall,
                            color = uColors.inkMuted
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { launchMultiImagePicker() },
                enabled = !isImporting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("collage_add_photos_button")
            ) {
                if (isImporting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                } else {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (isImporting) "Memuat foto..." else "+ Tambah Foto (Multi-Pilih)")
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul Kolase (Opsional)") },
                placeholder = { Text("Mis. Catatan Perjalanan, Papan Inspirasi...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 5 Collage Layouts Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "TATA LETAK KOLASE (5 MODEL)",
                    style = MaterialTheme.typography.labelSmall,
                    color = uColors.inkMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CollageLayoutType.entries.forEach { opt ->
                        val selected = layout == opt
                        FilterChip(
                            selected = selected,
                            onClick = { layout = opt },
                            label = { Text(opt.label) },
                            modifier = Modifier.testTag("collage_layout_${opt.id}")
                        )
                    }
                }
            }

            // Size & Alignment
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("UKURAN", style = MaterialTheme.typography.labelSmall, color = uColors.inkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CollageSizePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = sizePreset == preset,
                                onClick = { sizePreset = preset },
                                label = { Text(preset.label, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("POSISI & PERATAAN", style = MaterialTheme.typography.labelSmall, color = uColors.inkMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CollageAlignment.entries.forEach { alignOpt ->
                        FilterChip(
                            selected = alignment == alignOpt,
                            onClick = { alignment = alignOpt },
                            label = { Text(alignOpt.label) }
                        )
                    }
                }
            }

            // Individual Photo Reorder / Caption / Replace / Remove List
            if (photos.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ATUR URUTAN & KETERANGAN FOTO",
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.inkMuted
                    )
                    photos.forEachIndexed { idx, item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = uColors.sandSurface,
                            border = BorderStroke(0.6.dp, uColors.hairlineBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LocalFileImage(
                                    path = item.path,
                                    contentDescription = "Foto ${idx + 1}",
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            replacingPhotoIndex = idx
                                            singleReplacePicker.launchGallery()
                                        }
                                )
                                OutlinedTextField(
                                    value = item.caption,
                                    onValueChange = { newCaption ->
                                        photos[idx] = item.copy(caption = newCaption)
                                    },
                                    placeholder = { Text("Keterangan foto ${idx + 1}", fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Column {
                                    Row {
                                        IconButton(
                                            onClick = {
                                                if (idx > 0) {
                                                    val moved = photos.removeAt(idx)
                                                    photos.add(idx - 1, moved)
                                                }
                                            },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Geser kiri", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                if (idx < photos.lastIndex) {
                                                    val moved = photos.removeAt(idx)
                                                    photos.add(min(photos.size, idx + 1), moved)
                                                }
                                            },
                                            enabled = idx < photos.lastIndex,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Geser kanan", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                replacingPhotoIndex = idx
                                                singleReplacePicker.launchGallery()
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Outlined.SwapHoriz, "Ganti foto", modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { photos.removeAt(idx) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Outlined.Close, "Hapus foto", tint = uColors.error, modifier = Modifier.size(16.dp))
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
