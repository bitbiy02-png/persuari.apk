package com.example.ui.screens.iman

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.JournalEntryEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Private personal reflection journal built on top of Persuari's existing JournalEntryEntity
 * database (grouped via REFLEKSI_JOURNAL_TAG, never creating a duplicate database).
 * Visual style: calm ruled journal paper, whisper-soft ivory/blue, zero clutter.
 */
@Composable
internal fun RefleksiJurnalScreen(
    refleksiEntries: List<JournalEntryEntity>,
    palette: ImanPalette,
    onBack: () -> Unit,
    onSaveEntry: (
        id: Long,
        title: String,
        body: String,
        dateMillis: Long,
        onSaved: (Long) -> Unit
    ) -> Unit
) {
    var editingEntry by remember { mutableStateOf<JournalEntryEntity?>(null) }
    var isEditorOpen by remember { mutableStateOf(false) }

    if (isEditorOpen) {
        RefleksiPaperEditor(
            existing = editingEntry,
            palette = palette,
            onCancel = {
                isEditorOpen = false
                editingEntry = null
            },
            onSave = { id, title, body, dateMs ->
                onSaveEntry(id, title, body, dateMs) {
                    isEditorOpen = false
                    editingEntry = null
                }
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("refleksi_screen")
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            ImanSubScreenHeader(
                title = "Refleksi",
                subtitle = "Ruang pribadi untuk menulis tanpa terburu-buru.",
                palette = palette,
                onBack = onBack
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    editingEntry = null
                    isEditorOpen = true
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("refleksi_new_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tulis Refleksi Baru", fontWeight = FontWeight.SemiBold)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (refleksiEntries.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = palette.ivoryCard,
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Halaman pertamamu masih kosong.",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "Tuliskan pelajaran, doa dalam hati, atau pikiran hari ini. Tulisan disimpan secara lokal di jurnal Persuari dan tidak dikirim ke AI.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            } else {
                items(refleksiEntries, key = { it.id }) { entry ->
                    val dateLabel = remember(entry.dateMillis) {
                        SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(entry.dateMillis))
                    }
                    Surface(
                        onClick = {
                            editingEntry = entry
                            isEditorOpen = true
                        },
                        shape = RoundedCornerShape(20.dp),
                        color = palette.ivoryCard,
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refleksi_entry_${entry.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accentBlue
                                )
                                Text(
                                    text = entry.title.ifBlank { "Refleksi Tanpa Judul" },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.body.trim(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Sunting refleksi",
                                tint = palette.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Tersimpan di sistem jurnal Persuari (terkelompok terpisah sebagai Refleksi) • Privat di perangkatmu.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun RefleksiPaperEditor(
    existing: JournalEntryEntity?,
    palette: ImanPalette,
    onCancel: () -> Unit,
    onSave: (id: Long, title: String, body: String, dateMillis: Long) -> Unit
) {
    val dateMillis = remember(existing?.id) { existing?.dateMillis ?: System.currentTimeMillis() }
    val dateLabel = remember(dateMillis) {
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(dateMillis))
    }
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var body by remember(existing?.id) { mutableStateOf(existing?.body.orEmpty()) }
    val canSave = title.isNotBlank() || body.isNotBlank()
    val lineColor = palette.accentBlue.copy(alpha = 0.14f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .testTag("refleksi_editor_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onCancel) {
                Text("Batal", color = palette.inkSecondary)
            }
            Text(
                text = if (existing == null) "Refleksi Baru" else "Sunting Refleksi",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.inkPrimary
            )
            Button(
                onClick = { onSave(existing?.id ?: 0L, title.trim(), body, dateMillis) },
                enabled = canSave,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("refleksi_save_button")
            ) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Simpan")
            }
        }

        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = palette.ivoryCard,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = dateLabel.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentBlue
                )

                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = TextStyle(
                        color = palette.inkPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    cursorBrush = SolidColor(palette.accentBlue),
                    decorationBox = { inner ->
                        if (title.isEmpty()) {
                            Text(
                                text = "Judul refleksi...",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = palette.inkSecondary.copy(alpha = 0.55f)
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refleksi_title_input")
                )

                HorizontalDivider(color = palette.cardBorder)

                // Spacious lined-paper free writing area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 340.dp)
                        .drawBehind {
                            val spacing = 30.dp.toPx()
                            var y = spacing
                            while (y < size.height) {
                                drawLine(
                                    color = lineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                                y += spacing
                            }
                        }
                ) {
                    BasicTextField(
                        value = body,
                        onValueChange = { body = it },
                        textStyle = TextStyle(
                            color = palette.inkPrimary,
                            fontSize = 16.sp,
                            lineHeight = 30.sp
                        ),
                        cursorBrush = SolidColor(palette.accentBlue),
                        decorationBox = { inner ->
                            if (body.isEmpty()) {
                                Text(
                                    text = "Apa yang kamu pelajari hari ini?",
                                    fontSize = 16.sp,
                                    lineHeight = 30.sp,
                                    color = palette.inkSecondary.copy(alpha = 0.58f)
                                )
                            }
                            inner()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 320.dp)
                            .testTag("refleksi_body_input")
                    )
                }
            }
        }
    }
}
