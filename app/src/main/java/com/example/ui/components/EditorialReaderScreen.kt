package com.example.ui.components

import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal data class CleanReaderPalette(
    val id: String,
    val label: String,
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val pillBg: Color,
    val accent: Color,
    val isDark: Boolean
)

internal val cleanReaderPalettes = listOf(
    CleanReaderPalette(
        id = "dark",
        label = "Gelap",
        bg = Color(0xFF141414),
        surface = Color(0xFF1F1F21),
        ink = Color(0xFFECEAE6),
        muted = Color(0xFF9C9A96),
        pillBg = Color(0xF0252527),
        accent = Color(0xFFF06E26),
        isDark = true
    ),
    CleanReaderPalette(
        id = "paper",
        label = "Kertas",
        bg = Color(0xFFFAF7F2),
        surface = Color(0xFFF0EBE1),
        ink = Color(0xFF1E1D1B),
        muted = Color(0xFF6B655D),
        pillBg = Color(0xF0222120),
        accent = Color(0xFFD96426),
        isDark = false
    ),
    CleanReaderPalette(
        id = "sepia",
        label = "Sepia",
        bg = Color(0xFFF2E6D2),
        surface = Color(0xFFE7D7BD),
        ink = Color(0xFF33261B),
        muted = Color(0xFF76634F),
        pillBg = Color(0xF02E231A),
        accent = Color(0xFFB85428),
        isDark = false
    )
)

/**
 * Modern, card-free editorial reading surface shared by Journals, Notes, and Essays.
 * Inspired by clean dark magazine readers: frameless prose on matte canvas, bold title,
 * author/date row with real TextToSpeech "Dengar" pill, full-bleed cover image, and a sleek
 * floating bottom action pill.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorialReaderScreen(
    title: String,
    subtitle: String = "",
    rawBody: String,
    authorName: String = "Kamu",
    authorAvatarPath: String = "",
    dateMillis: Long,
    badgeLabel: String = "",
    tagsCsv: String = "",
    coverImagePath: String = "",
    coverConfigJson: String? = null,
    collagesJson: String? = null,
    isFavorite: Boolean,
    isSharedWithLunari: Boolean = false,
    showShareWithLunari: Boolean = false,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Outlined.AutoStories,
    emptyTitle: String = "Tulisan tidak ditemukan",
    emptyMessage: String = "Tulisan ini mungkin telah dihapus.",
    editTestTag: String = "edit_entry_button",
    deleteTestTag: String = "delete_entry_button",
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleShareWithLunari: ((enabled: Boolean, title: String, excerpt: String) -> Unit)? = null,
    onBack: () -> Unit,
    isMissing: Boolean = false
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val appearance = LocalUniverseAppearance.current
    val prefs = remember { context.getSharedPreferences("persuari_reader_ui", android.content.Context.MODE_PRIVATE) }

    var themeId by remember { mutableStateOf(prefs.getString("clean_theme_id", "dark") ?: "dark") }
    var fontSizeSp by remember { mutableFloatStateOf(prefs.getFloat("clean_font_size", 18f)) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val palette = remember(themeId) {
        cleanReaderPalettes.firstOrNull { it.id == themeId } ?: cleanReaderPalettes.first()
    }
    val effectiveFontSp = fontSizeSp * appearance.typographyScale.scaleFactor

    val plainBody = remember(rawBody) { RichTextCodec.toPlainText(rawBody).trim() }
    val wordCount = remember(plainBody) { LunariDocumentCodec.wordCount(plainBody) }
    val readMins = (wordCount / 180).coerceAtLeast(1)

    val coverConfig = remember(coverConfigJson, coverImagePath) {
        LunariDocumentCodec.parseCoverConfig(coverConfigJson, coverImagePath)
    }
    val collages = remember(collagesJson) {
        LunariDocumentCodec.parseCollages(collagesJson)
    }

    val coverModel: Any? = remember(coverConfig.imagePath) {
        coverConfig.imagePath.takeIf { it.isNotBlank() }?.let { path ->
            val f = File(path)
            if (f.exists()) f else path
        }
    }

    val avatarModel: Any? = remember(authorAvatarPath) {
        authorAvatarPath.takeIf { it.isNotBlank() }?.let { path ->
            val f = File(path)
            if (f.exists()) f else path
        }
    }

    val formattedDate = remember(dateMillis) {
        SimpleDateFormat("d MMMM yyyy • HH:mm", Locale.forLanguageTag("id-ID")).format(Date(dateMillis))
    }

    // Real TextToSpeech engine powering the "Dengar" pill button
    var isSpeaking by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var instance: TextToSpeech? = null
        runCatching {
            instance = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = instance
                    val idLocale = Locale.forLanguageTag("id-ID")
                    val res = engine?.setLanguage(idLocale)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine?.setLanguage(Locale.getDefault())
                    }
                    engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) { mainHandler.post { isSpeaking = true } }
                        override fun onDone(utteranceId: String?) { mainHandler.post { isSpeaking = false } }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) { mainHandler.post { isSpeaking = false } }
                    })
                    mainHandler.post { ttsReady = true }
                }
            }
            ttsEngine = instance
        }
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching {
                instance?.stop()
                instance?.shutdown()
            }
        }
    }

    val toggleSpeak: () -> Unit = {
        val engine = ttsEngine
        if (isSpeaking) {
            runCatching { engine?.stop() }
            isSpeaking = false
        } else if (ttsReady && engine != null) {
            val speechText = buildString {
                if (title.isNotBlank()) append(title).append(". ")
                if (subtitle.isNotBlank()) append(subtitle).append(". ")
                append(plainBody.take(3600))
            }.trim()
            if (speechText.isNotBlank()) {
                isSpeaking = true
                runCatching {
                    engine.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, "persuari_reader_tts")
                }.onFailure { isSpeaking = false }
            }
        }
    }

    val shareText: () -> Unit = {
        val payload = buildString {
            if (title.isNotBlank()) appendLine(title)
            if (subtitle.isNotBlank()) appendLine(subtitle)
            if (plainBody.isNotBlank()) {
                appendLine()
                append(plainBody)
            }
        }.trim()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, payload)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Bagikan tulisan"))
        }
    }

    if (showDeleteDialog) {
        ConfirmDeleteDialog(
            title = "Hapus Tulisan?",
            message = "“${title.ifBlank { "Tulisan ini" }}” akan dihapus secara permanen.",
            onConfirm = {
                showDeleteDialog = false
                onDelete()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showAppearanceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAppearanceSheet = false },
            containerColor = palette.surface,
            contentColor = palette.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Tampilan Baca",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.ink
                )

                // Theme circles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    cleanReaderPalettes.forEach { preset ->
                        val selected = preset.id == palette.id
                        Surface(
                            onClick = {
                                themeId = preset.id
                                prefs.edit().putString("clean_theme_id", preset.id).apply()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = preset.bg,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) palette.accent else palette.muted.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 60.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text("Aa", fontFamily = PlayfairDisplayFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = preset.ink)
                                Text(preset.label, style = MaterialTheme.typography.labelSmall, color = preset.muted)
                            }
                        }
                    }
                }

                // Font size slider
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Ukuran Huruf", style = MaterialTheme.typography.labelLarge, color = palette.muted)
                        Text("${effectiveFontSp.toInt()} sp", style = MaterialTheme.typography.labelLarge, color = palette.accent)
                    }
                    Slider(
                        value = fontSizeSp,
                        onValueChange = {
                            fontSizeSp = it
                            prefs.edit().putFloat("clean_font_size", it).apply()
                        },
                        valueRange = 14f..24f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent
                        )
                    )
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .testTag("editorial_reader_screen")
    ) {
        if (isMissing) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(emptyIcon, contentDescription = null, tint = palette.muted, modifier = Modifier.size(44.dp))
                Spacer(Modifier.height(12.dp))
                Text(emptyTitle, style = MaterialTheme.typography.titleMedium, color = palette.ink)
                Text(emptyMessage, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onBack, shape = RoundedCornerShape(50)) { Text("Kembali") }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Minimal Sticky Top Header (matching reference screenshot: [←] [Avatar] ... [Sunting] [⋮])
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bg)
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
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
                            tint = palette.ink
                        )
                    }

                    // Small rounded avatar/monogram beside back button
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarModel != null) {
                            BoundedAsyncImage(
                                model = avatarModel,
                                contentDescription = authorName,
                                contentScale = ContentScale.Crop,
                                maxDecodePx = 128,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = authorName.firstOrNull()?.uppercase() ?: "P",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag(editTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Sunting",
                            tint = palette.ink
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag(deleteTestTag)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "Opsi baca",
                                tint = palette.ink
                            )
                        }
                        DropdownMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false },
                            containerColor = palette.surface
                        ) {
                            DropdownMenuItem(
                                text = { Text("Tampilan & Huruf", color = palette.ink) },
                                leadingIcon = { Icon(Icons.Outlined.FormatSize, null, tint = palette.ink) },
                                onClick = {
                                    showMoreMenu = false
                                    showAppearanceSheet = true
                                }
                            )
                            if (showShareWithLunari && onToggleShareWithLunari != null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isSharedWithLunari) "Berhenti bagikan ke Lunari" else "Bagikan ke Lunari",
                                            color = palette.ink
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Outlined.AutoAwesome, null, tint = palette.accent) },
                                    onClick = {
                                        showMoreMenu = false
                                        onToggleShareWithLunari(!isSharedWithLunari, title, rawBody.take(2800))
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Bagikan", color = palette.ink) },
                                leadingIcon = { Icon(Icons.Outlined.Share, null, tint = palette.ink) },
                                onClick = {
                                    showMoreMenu = false
                                    shareText()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Hapus", color = Color(0xFFFF8A8A)) },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = Color(0xFFFF8A8A)) },
                                onClick = {
                                    showMoreMenu = false
                                    showDeleteDialog = true
                                }
                            )
                        }
                    }
                }

                // Pure Card-Free Scrollable Article Flow
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header text block directly on canvas
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = title.ifBlank { "Tanpa Judul" },
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = (27f * appearance.typographyScale.scaleFactor).sp,
                                lineHeight = (34f * appearance.typographyScale.scaleFactor).sp
                            ),
                            color = palette.ink
                        )

                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = (17f * appearance.typographyScale.scaleFactor).sp,
                                    lineHeight = (24f * appearance.typographyScale.scaleFactor).sp
                                ),
                                color = palette.muted
                            )
                        }

                        Spacer(Modifier.height(2.dp))

                        // Author / Date / Mood + "► Dengar" TTS Pill (exact layout from reference)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(palette.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarModel != null) {
                                    BoundedAsyncImage(
                                        model = avatarModel,
                                        contentDescription = authorName,
                                        contentScale = ContentScale.Crop,
                                        maxDecodePx = 128,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        text = authorName.firstOrNull()?.uppercase() ?: "P",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.accent
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = authorName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(formattedDate)
                                        if (badgeLabel.isNotBlank()) append(" • ").append(badgeLabel)
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = palette.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                onClick = toggleSpeak,
                                shape = RoundedCornerShape(50),
                                color = if (isSpeaking) palette.accent.copy(alpha = 0.22f) else palette.surface,
                                border = BorderStroke(
                                    0.8.dp,
                                    if (isSpeaking) palette.accent else palette.muted.copy(alpha = 0.24f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 40.dp)
                                    .testTag("reader_listen_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                        contentDescription = if (isSpeaking) "Hentikan suara" else "Dengarkan tulisan",
                                        tint = if (isSpeaking) palette.accent else palette.ink,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isSpeaking) "Stop" else "Dengar",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSpeaking) palette.accent else palette.ink
                                    )
                                }
                            }
                        }
                    }

                    // Full-bleed edge-to-edge cover image or gradient template (no card border, magazine style!)
                    if (coverConfig.hasVisualCover) {
                        LunariCoverBanner(
                            coverConfig = coverConfig.copy(showTitleOnCover = false),
                            title = "",
                            subtitle = "",
                            height = 220.dp,
                            cornerRadius = 0.dp,
                            isHomeMode = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Pure Frameless Editorial Body Prose directly on matte background (ZERO cards!)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 4.dp)
                    ) {
                        if (plainBody.isNotEmpty() || collages.isNotEmpty()) {
                            LunariDocumentRenderer(
                                rawBody = rawBody,
                                collages = collages,
                                textColor = palette.ink,
                                mutedColor = palette.muted,
                                accentColor = palette.accent,
                                surfaceColor = palette.surface,
                                isDark = palette.isDark,
                                baseFontSizeSp = effectiveFontSp
                            )
                        } else {
                            Text(
                                text = "Tulisan ini masih kosong. Ketuk Sunting untuk mulai menulis.",
                                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                                color = palette.muted
                            )
                        }
                    }

                    // Subtle Footer Line (word count + read time + tags, zero boxes)
                    val cleanTags = remember(tagsCsv) {
                        tagsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (cleanTags.isNotEmpty()) {
                            Text(
                                text = cleanTags.joinToString("   ") { "#$it" },
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent.copy(alpha = 0.85f)
                            )
                        }
                        Text(
                            text = "$wordCount kata • ± $readMins menit baca",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted
                        )
                    }
                }
            }

            // Sleek Floating Bottom Action Pill (Favorite | Aa | Edit | Share)
            Surface(
                shape = RoundedCornerShape(50),
                color = palette.pillBg,
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
                    .testTag("reader_floating_action_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorit",
                            tint = if (isFavorite) Color(0xFFFF6B6B) else Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = { showAppearanceSheet = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Text(
                            text = "Aa",
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color.White
                        )
                    }
                    IconButton(
                        onClick = shareText,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Bagikan",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
