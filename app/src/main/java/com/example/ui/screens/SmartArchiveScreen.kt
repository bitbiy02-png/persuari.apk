package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.data.repository.LearningRepository
import com.example.learning.LearningUiState
import com.example.learning.PendingArchiveSuggestion
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EditorialTopBar
import com.example.ui.components.LocalFileImage
import com.example.ui.components.ReflectAtmosphereBackdrop
import com.example.ui.components.formatShortDate
import com.example.ui.components.rememberSafeImagePicker
import com.example.ui.theme.LocalUniverseColors

@Composable
fun SmartArchiveScreen(
    learningState: LearningUiState,
    initialSubjectId: Long = 0L,
    onBack: () -> Unit,
    onUploadImageMaterial: (Uri, String, Long?, String, String) -> Unit,
    onUploadPdfMaterial: (Uri, Long?, String) -> Unit,
    onSaveTextMaterial: (Long, Long?, String, String, String, String, String, String) -> Unit,
    onUpdateMaterialDetails: (LearningMaterialEntity, Long?, String, String, String, String, String) -> Unit,
    onRunOcrOnMaterial: (LearningMaterialEntity) -> Unit,
    onConfirmArchiveSuggestion: (PendingArchiveSuggestion) -> Unit,
    onDismissArchiveSuggestion: () -> Unit,
    onDeleteMaterial: (LearningMaterialEntity) -> Unit,
    onOpenPdfFile: (String, String) -> Unit,
    onConvertToCornell: (LearningMaterialEntity) -> Unit
) {
    BackHandler(onBack = onBack)
    val uColors = LocalUniverseColors.current

    var selectedSubjectId by remember(initialSubjectId) {
        mutableStateOf(if (initialSubjectId > 0L) initialSubjectId else null)
    }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddTextDialog by remember { mutableStateOf(false) }
    var selectedMaterial by remember { mutableStateOf<LearningMaterialEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<LearningMaterialEntity?>(null) }
    var pendingImageType by remember { mutableStateOf(LearningMaterialTypes.HANDWRITTEN_NOTE) }

    val subjectMap = remember(learningState.subjects) {
        learningState.subjects.associateBy { it.id }
    }
    val folders = remember(learningState.materials) {
        learningState.materials.map { it.folderName }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredMaterials = remember(learningState.materials, selectedSubjectId, selectedFolder, searchQuery) {
        val q = searchQuery.trim().lowercase()
        learningState.materials.filter { mat ->
            val subjOk = selectedSubjectId == null || mat.subjectId == selectedSubjectId
            val folderOk = selectedFolder == null || mat.folderName.equals(selectedFolder, ignoreCase = true)
            val queryOk = q.isBlank() ||
                q in mat.title.lowercase() ||
                q in mat.topic.lowercase() ||
                q in mat.extractedText.lowercase() ||
                q in mat.aiSummary.lowercase() ||
                q in mat.keywordsJson.lowercase()
            subjOk && folderOk && queryOk
        }
    }

    val context = LocalContext.current
    val imagePicker = rememberSafeImagePicker(
        onImagePicked = { uri ->
            onUploadImageMaterial(
                uri,
                pendingImageType,
                selectedSubjectId,
                selectedFolder ?: "Catatan Kelas",
                learningState.activeAccount.academicYear
            )
        },
        onError = { msg ->
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    )

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onUploadPdfMaterial(uri, selectedSubjectId, selectedFolder ?: "PDF & Modul")
        }
    }

    if (showAddTextDialog) {
        TextMaterialDialog(
            subjects = learningState.subjects,
            defaultSubjectId = selectedSubjectId,
            defaultYear = learningState.activeAccount.academicYear,
            onSave = { subjId, folder, year, title, topic, body ->
                onSaveTextMaterial(0L, subjId, folder, year, title, topic, body, "")
                showAddTextDialog = false
            },
            onDismiss = { showAddTextDialog = false }
        )
    }

    if (selectedMaterial != null) {
        val latestMat = learningState.materials.firstOrNull { it.id == selectedMaterial!!.id } ?: selectedMaterial!!
        MaterialDetailDialog(
            material = latestMat,
            subjects = learningState.subjects,
            isProcessingOcr = learningState.isOcrProcessing,
            onOpenPdf = { onOpenPdfFile(latestMat.originalFilePath, latestMat.title) },
            onRunOcr = { onRunOcrOnMaterial(latestMat) },
            onConvertToCornell = {
                selectedMaterial = null
                onConvertToCornell(latestMat)
            },
            onSaveChanges = { subjId, folder, title, topic, extracted, aiSum ->
                onUpdateMaterialDetails(latestMat, subjId, folder, title, topic, extracted, aiSum)
                selectedMaterial = null
            },
            onDelete = {
                pendingDelete = latestMat
                selectedMaterial = null
            },
            onDismiss = { selectedMaterial = null }
        )
    }

    if (pendingDelete != null) {
        ConfirmDeleteDialog(
            title = "Hapus Materi Belajar?",
            message = "Dokumen “${pendingDelete!!.title}” beserta salinan aslinya akan dihapus.",
            onConfirm = {
                onDeleteMaterial(pendingDelete!!)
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
                    title = "Smart Learning Archive",
                    subtitle = "${learningState.materials.size} materi • Dokumen Asli Terjaga",
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .testTag("smart_archive_screen")
            ) {
                // Upload Action Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            pendingImageType = LearningMaterialTypes.HANDWRITTEN_NOTE
                            imagePicker.launchGallery()
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("archive_upload_handwritten_button")
                    ) {
                        Icon(Icons.Outlined.DocumentScanner, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Foto Catatan + OCR", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("archive_upload_pdf_button")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Impor PDF", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { showAddTextDialog = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("archive_add_text_button")
                    ) {
                        Icon(Icons.Outlined.NoteAdd, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Dokumen Teks", fontSize = 12.sp)
                    }
                }

                // AI OCR Status or Confirmation Banner
                if (learningState.isOcrProcessing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                }

                learningState.pendingArchiveSuggestion?.let { suggestion ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = uColors.primarySoft,
                        border = BorderStroke(1.dp, uColors.primary)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Saran Lunari untuk “${suggestion.title}”",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = uColors.primaryDeep
                            )
                            Text(
                                "Terdeteksi mapel ${suggestion.suggestedSubjectName} • Topik: ${suggestion.suggestedTopic} • Folder: ${suggestion.suggestedFolder}",
                                fontSize = 12.sp,
                                color = uColors.inkPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onConfirmArchiveSuggestion(suggestion) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Terapkan Folder & Mapel", fontSize = 11.sp)
                                }
                                TextButton(onClick = onDismissArchiveSuggestion) {
                                    Text("Biarkan", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari di judul, teks hasil OCR, atau kata kunci...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )

                // Filters
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = selectedSubjectId == null, onClick = { selectedSubjectId = null }, label = { Text("Semua Mapel", fontSize = 11.sp) })
                    learningState.subjects.forEach { subj ->
                        FilterChip(selected = selectedSubjectId == subj.id, onClick = { selectedSubjectId = subj.id }, label = { Text(subj.name, fontSize = 11.sp) })
                    }
                    folders.forEach { folder ->
                        FilterChip(
                            selected = selectedFolder == folder,
                            onClick = { selectedFolder = if (selectedFolder == folder) null else folder },
                            label = { Text("📁 $folder", fontSize = 11.sp) }
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (filteredMaterials.isEmpty()) {
                        item {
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
                                    Icon(Icons.Outlined.FolderSpecial, null, tint = uColors.primary, modifier = Modifier.size(36.dp))
                                    Text("Arsip Belajar Masih Kosong", fontWeight = FontWeight.SemiBold, color = uColors.inkPrimary)
                                    Text(
                                        "Unggah foto catatan tulisan tangan, scan, atau PDF. File asli akan selalu tersimpan utuh terpisah dari hasil OCR & ringkasan AI.",
                                        fontSize = 12.sp,
                                        color = uColors.inkSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredMaterials, key = { it.id }) { mat ->
                            val subjName = mat.subjectId?.let { subjectMap[it]?.name } ?: "Umum"
                            val keywords = LearningRepository.parseJsonStringList(mat.keywordsJson)
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedMaterial = mat },
                                shape = RoundedCornerShape(18.dp),
                                color = uColors.cardSurface,
                                border = BorderStroke(1.dp, uColors.hairlineBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (mat.originalFilePath.isNotBlank() && mat.materialType != LearningMaterialTypes.PDF && mat.materialType != LearningMaterialTypes.TEXT) {
                                            LocalFileImage(path = mat.originalFilePath, contentDescription = mat.title, modifier = Modifier.fillMaxSize())
                                        } else {
                                            Surface(modifier = Modifier.fillMaxSize(), color = uColors.primarySoft) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (mat.materialType == LearningMaterialTypes.PDF) Icons.Outlined.PictureAsPdf else Icons.Outlined.Description,
                                                        contentDescription = mat.title,
                                                        tint = uColors.primaryDeep
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(mat.title, fontWeight = FontWeight.Bold, color = uColors.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "$subjName • 📁 ${mat.folderName} • ${formatShortDate(mat.createdAt)}",
                                            fontSize = 11.sp,
                                            color = uColors.primary
                                        )
                                        if (mat.aiSummary.isNotBlank()) {
                                            Text(mat.aiSummary, fontSize = 12.sp, color = uColors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        } else if (mat.extractedText.isNotBlank()) {
                                            Text(mat.extractedText, fontSize = 12.sp, color = uColors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (keywords.isNotEmpty()) {
                                            Text(keywords.take(4).joinToString(" • "), fontSize = 10.sp, color = uColors.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun MaterialDetailDialog(
    material: LearningMaterialEntity,
    subjects: List<SubjectEntity>,
    isProcessingOcr: Boolean,
    onOpenPdf: () -> Unit,
    onRunOcr: () -> Unit,
    onConvertToCornell: () -> Unit,
    onSaveChanges: (Long?, String, String, String, String, String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Dokumen Asli, 1 = OCR & Ringkasan AI
    var title by remember(material.id) { mutableStateOf(material.title) }
    var topic by remember(material.id) { mutableStateOf(material.topic) }
    var folder by remember(material.id) { mutableStateOf(material.folderName) }
    var selectedSubjectId by remember(material.id) { mutableStateOf(material.subjectId) }
    var extracted by remember(material.id, material.extractedText) { mutableStateOf(material.extractedText) }
    var aiSummary by remember(material.id, material.aiSummary) { mutableStateOf(material.aiSummary) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(material.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Dokumen Asli") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("OCR & AI") })
                }

                if (tab == 0) {
                    if (material.originalFilePath.isNotBlank()) {
                        if (material.materialType == LearningMaterialTypes.PDF) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("File PDF Asli Tersimpan Aman", fontWeight = FontWeight.SemiBold)
                                    Text(material.originalFilePath.substringAfterLast('/'), fontSize = 11.sp)
                                    Button(onClick = onOpenPdf) {
                                        Text("Buka Pembaca PDF")
                                    }
                                }
                            }
                        } else if (material.materialType != LearningMaterialTypes.TEXT) {
                            LocalFileImage(
                                path = material.originalFilePath,
                                contentDescription = "Dokumen asli ${material.title}",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Text("Foto/Scan asli tersimpan utuh dan tidak pernah ditimpa oleh hasil OCR.", fontSize = 11.sp)
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul") }, singleLine = true)
                    OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topik") }, singleLine = true)
                    OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Folder") }, singleLine = true)
                    if (subjects.isNotEmpty()) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = selectedSubjectId == null, onClick = { selectedSubjectId = null }, label = { Text("Umum", fontSize = 11.sp) })
                            subjects.forEach { s ->
                                FilterChip(selected = selectedSubjectId == s.id, onClick = { selectedSubjectId = s.id }, label = { Text(s.name, fontSize = 11.sp) })
                            }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRunOcr, enabled = !isProcessingOcr) {
                            Text(if (isProcessingOcr) "Memproses..." else "Jalankan OCR & Ringkas AI")
                        }
                        OutlinedButton(onClick = onConvertToCornell) {
                            Text("Salin ke Cornell")
                        }
                    }
                    OutlinedTextField(
                        value = aiSummary,
                        onValueChange = { aiSummary = it },
                        label = { Text("Ringkasan AI (Terpisah dari Dokumen Asli)") },
                        minLines = 3
                    )
                    OutlinedTextField(
                        value = extracted,
                        onValueChange = { extracted = it },
                        label = { Text("Teks Ekstraksi OCR / Dokumen") },
                        minLines = 5
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSaveChanges(selectedSubjectId, folder, title, topic, extracted, aiSummary) }) {
                Text("Simpan")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("Tutup") }
            }
        }
    )
}

@Composable
private fun TextMaterialDialog(
    subjects: List<SubjectEntity>,
    defaultSubjectId: Long?,
    defaultYear: String,
    onSave: (Long?, String, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("Catatan Teks") }
    var year by remember { mutableStateOf(defaultYear) }
    var body by remember { mutableStateOf("") }
    var subjectId by remember { mutableStateOf(defaultSubjectId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Dokumen Teks Belajar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Materi") }, singleLine = true, modifier = Modifier.testTag("archive_text_title_input"))
                OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topik") }, singleLine = true)
                OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Folder") }, singleLine = true)
                if (subjects.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = subjectId == null, onClick = { subjectId = null }, label = { Text("Umum", fontSize = 11.sp) })
                        subjects.forEach { s ->
                            FilterChip(selected = subjectId == s.id, onClick = { subjectId = s.id }, label = { Text(s.name, fontSize = 11.sp) })
                        }
                    }
                }
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Isi Teks Materi") }, minLines = 4, modifier = Modifier.testTag("archive_text_body_input"))
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(subjectId, folder, year, title, topic, body) },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("archive_text_save_button")
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
