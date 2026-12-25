package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.collections.OceanBlueColors
import com.example.ui.collections.OceanPalette
import com.example.ui.collections.rememberOceanPalette
import com.example.ui.theme.PlayfairDisplayFamily
import java.util.Locale

/**
 * Floating editorial top bar used across Persuari's creation and upload studios.
 * Keeps the back/close action, Playfair Display heading, and primary save pill aligned cleanly.
 */
@Composable
fun StudioFloatingTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    saveLabel: String = "Simpan",
    saveEnabled: Boolean = true,
    isBusy: Boolean = false,
    onSave: () -> Unit,
    saveTestTag: String? = null,
    backIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    useStatusBarPadding: Boolean = true,
    leadingAction: (@Composable RowScope.() -> Unit)? = null
) {
    val palette = rememberOceanPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (useStatusBarPadding) Modifier.statusBarsPadding() else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = backIcon,
                contentDescription = "Kembali",
                tint = palette.textPrimary
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (leadingAction != null) {
            leadingAction()
        }
        Button(
            onClick = onSave,
            enabled = saveEnabled && !isBusy,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.activePillBg,
                contentColor = palette.activePillText,
                disabledContainerColor = palette.surfaceElevated.copy(alpha = 0.5f),
                disabledContentColor = palette.textMuted
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
            modifier = Modifier
                .padding(end = 4.dp)
                .heightIn(min = 48.dp)
                .then(if (saveTestTag != null) Modifier.testTag(saveTestTag) else Modifier)
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = palette.activePillText
                )
                Spacer(Modifier.width(6.dp))
                Text("Menyimpan", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            } else {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(saveLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

/**
 * Atmospheric deep-ocean hero stage card shared by upload/create studios.
 */
@Composable
fun StudioHeroStageCard(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = rememberOceanPalette()
    val cardBrush = if (palette.isDark) {
        Brush.linearGradient(
            colors = listOf(
                palette.activePillBg.copy(alpha = 0.94f),
                palette.surfaceElevated,
                palette.bgBottom
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                palette.surface,
                palette.surfaceElevated,
                palette.bgBottom.copy(alpha = 0.85f)
            )
        )
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        border = BorderStroke(0.9.dp, palette.accent.copy(alpha = if (palette.isDark) 0.25f else 0.30f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
                .padding(16.dp),
            content = content
        )
    }
}

/**
 * Dreamy empty artwork placeholder with subtle halo orb and circular icon badge.
 */
@Composable
fun StudioArtworkPlaceholder(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null
) {
    val palette = rememberOceanPalette()
    val bgTop = if (palette.isDark) palette.accent.copy(alpha = 0.34f) else palette.accentSoft
    val bgBottom = if (palette.isDark) palette.activePillBg.copy(alpha = 0.88f) else palette.surfaceElevated
    val badgeBg = if (palette.isDark) Color(0x44A9D9F5) else palette.accent.copy(alpha = 0.16f)
    val labelTint = if (palette.isDark) OceanBlueColors.IceBlue else palette.textPrimary
    val iconTint = if (palette.isDark) OceanBlueColors.IceBlue else palette.accent

    Box(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = palette.accent.copy(alpha = 0.16f),
                radius = size.minDimension * 0.44f,
                center = Offset(size.width * 0.82f, size.height * 0.22f)
            )
            drawCircle(
                color = palette.accent.copy(alpha = 0.10f),
                radius = size.minDimension * 0.32f,
                center = Offset(size.width * 0.2f, size.height * 0.82f)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = badgeBg,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = labelTint.copy(alpha = 0.94f),
                textAlign = TextAlign.Center
            )
            if (!hint.isNullOrBlank()) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = palette.textMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Small frosted overlay pill displayed on top of filled preview media to indicate it can be replaced.
 */
@Composable
fun StudioReplacePill(
    label: String = "Ganti",
    icon: ImageVector = Icons.Outlined.PhotoCamera,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xC2071422),
        border = BorderStroke(0.5.dp, OceanBlueColors.SkyBlue.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OceanBlueColors.IceBlue,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                color = OceanBlueColors.IceBlue
            )
        }
    }
}

/**
 * Borderless Playfair Display title input tailored for dark hero stage cards.
 */
@Composable
fun StudioHeroTitleField(
    overline: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null,
    singleLine: Boolean = false
) {
    val palette = rememberOceanPalette()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = overline.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = palette.accent.copy(alpha = 0.85f)
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = TextStyle(
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                color = palette.textPrimary
            ),
            cursorBrush = SolidColor(palette.accent),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            ),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontFamily = PlayfairDisplayFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        lineHeight = 27.sp,
                        color = palette.textMuted.copy(alpha = 0.55f)
                    )
                }
                inner()
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
        )
    }
}

/**
 * Subtle italic secondary line inside a hero stage card (e.g., artist, author, subtitle).
 */
@Composable
fun StudioHeroSubtitleField(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    inputTestTag: String? = null,
    singleLine: Boolean = true
) {
    val palette = rememberOceanPalette()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent.copy(alpha = 0.8f),
                modifier = Modifier.size(15.dp)
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = TextStyle(
                fontFamily = PlayfairDisplayFamily,
                fontStyle = FontStyle.Italic,
                fontSize = 14.sp,
                color = palette.textSecondary
            ),
            cursorBrush = SolidColor(palette.accent),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontFamily = PlayfairDisplayFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 13.5.sp,
                        color = palette.textMuted.copy(alpha = 0.58f)
                    )
                }
                inner()
            },
            modifier = Modifier
                .weight(1f)
                .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
        )
    }
}

@Composable
fun StudioEyebrowLabel(text: String, modifier: Modifier = Modifier) {
    val palette = rememberOceanPalette()
    Text(
        text = text.uppercase(Locale.ROOT),
        style = MaterialTheme.typography.labelSmall.copy(
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp
        ),
        color = palette.textMuted,
        modifier = modifier
    )
}

/**
 * Interactive pill toggle matching ManualMovieStudioScreen's StatusPill styling.
 */
@Composable
fun StudioOptionPill(
    label: String,
    active: Boolean,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeAccent: Color? = null,
    palette: OceanPalette = rememberOceanPalette()
) {
    val resolvedBorderAccent = activeAccent ?: palette.accent
    val resolvedIconTint = if (active) {
        if (palette.isDark) (activeAccent ?: OceanBlueColors.SkyBlue) else palette.activePillText
    } else {
        palette.textSecondary
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) palette.activePillBg else palette.glassSurface,
        border = BorderStroke(
            width = if (active) 1.dp else 0.7.dp,
            color = if (active) resolvedBorderAccent.copy(alpha = 0.78f) else palette.border
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = resolvedIconTint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) palette.activePillText else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Visual FlowRow tag picker that replaces boring comma-separated tag text boxes.
 * Converts cleanly to/from a CSV string so existing database schemas stay unchanged.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioTagFlowPicker(
    heading: String,
    suggestedTags: List<String>,
    tagsCsv: String,
    onTagsCsvChange: (String) -> Unit,
    customPlaceholder: String = "Tambah tag sendiri...",
    addButtonLabel: String = "Tag lain"
) {
    val palette = rememberOceanPalette()
    val currentTags = remember(tagsCsv) {
        tagsCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }
    val allTags = remember(suggestedTags, currentTags) {
        (suggestedTags + currentTags).distinctBy { it.lowercase(Locale.ROOT) }
    }
    var showCustomInput by remember { mutableStateOf(false) }
    var customInput by remember { mutableStateOf("") }

    fun toggleTag(tag: String) {
        val exists = currentTags.any { it.equals(tag, ignoreCase = true) }
        val next = if (exists) {
            currentTags.filterNot { it.equals(tag, ignoreCase = true) }
        } else {
            currentTags + tag
        }
        onTagsCsvChange(next.joinToString(", "))
    }

    fun addCustom() {
        val cleaned = customInput.trim().trim(',')
        if (cleaned.isNotEmpty()) {
            val parts = cleaned.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val merged = (currentTags + parts).distinctBy { it.lowercase(Locale.ROOT) }
            onTagsCsvChange(merged.joinToString(", "))
            customInput = ""
            showCustomInput = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StudioEyebrowLabel(heading)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            allTags.forEach { tag ->
                val selected = currentTags.any { it.equals(tag, ignoreCase = true) }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (selected) palette.activePillBg else palette.glassSurface,
                    border = BorderStroke(
                        width = if (selected) 1.dp else 0.7.dp,
                        color = if (selected) palette.accent.copy(alpha = 0.78f) else palette.border
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .clickable { toggleTag(tag) }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (selected) palette.activePillText else palette.textSecondary
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = palette.accentSoft,
                border = BorderStroke(0.7.dp, palette.accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { showCustomInput = !showCustomInput }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (showCustomInput) Icons.Filled.Close else Icons.Filled.Add,
                        contentDescription = addButtonLabel,
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = addButtonLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                }
            }
        }

        AnimatedVisibility(visible = showCustomInput) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface.copy(alpha = 0.78f),
                    border = BorderStroke(0.7.dp, palette.border),
                    modifier = Modifier.weight(1f)
                ) {
                    BasicTextField(
                        value = customInput,
                        onValueChange = { customInput = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { addCustom() }),
                        decorationBox = { inner ->
                            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                                if (customInput.isEmpty()) {
                                    Text(
                                        text = customPlaceholder,
                                        color = palette.textMuted,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                inner()
                            }
                        }
                    )
                }
                Button(
                    onClick = { addCustom() },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.activePillBg,
                        contentColor = palette.activePillText
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Tambah") }
            }
        }
    }
}

/**
 * Editorial scrapbook story card with Playfair heading, delicate wave underline, and borderless text canvas.
 */
@Composable
fun StudioReflectionCard(
    heading: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    minTextHeightDp: Int = 92,
    inputTestTag: String? = null,
    quoteMode: Boolean = false
) {
    val palette = rememberOceanPalette()
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.glassSurface,
        border = BorderStroke(0.8.dp, palette.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = heading,
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = palette.textPrimary
                )
                Canvas(
                    modifier = Modifier
                        .width(82.dp)
                        .height(7.dp)
                ) {
                    val path = Path().apply {
                        moveTo(0f, size.height * 0.65f)
                        quadraticTo(size.width * 0.25f, 0f, size.width * 0.52f, size.height * 0.62f)
                        quadraticTo(size.width * 0.78f, size.height, size.width, size.height * 0.45f)
                    }
                    drawPath(
                        path = path,
                        color = palette.accent.copy(alpha = 0.65f),
                        style = Stroke(width = 2f, cap = StrokeCap.Round)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(if (quoteMode) 8.dp else 0.dp)
            ) {
                if (quoteMode) {
                    Text(
                        text = "“",
                        fontFamily = PlayfairDisplayFamily,
                        fontSize = 28.sp,
                        lineHeight = 24.sp,
                        color = palette.accent.copy(alpha = 0.75f)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = if (quoteMode) {
                        TextStyle(
                            fontFamily = PlayfairDisplayFamily,
                            fontStyle = FontStyle.Italic,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = palette.textPrimary
                        )
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(
                            color = palette.textPrimary,
                            lineHeight = 22.sp
                        )
                    },
                    cursorBrush = SolidColor(palette.accent),
                    decorationBox = { inner ->
                        Box(modifier = Modifier.heightIn(min = minTextHeightDp.dp)) {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = if (quoteMode) {
                                        TextStyle(
                                            fontFamily = PlayfairDisplayFamily,
                                            fontStyle = FontStyle.Italic,
                                            fontSize = 14.5.sp,
                                            lineHeight = 22.sp
                                        )
                                    } else {
                                        MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp)
                                    },
                                    color = palette.textMuted.copy(alpha = 0.78f)
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
                )
            }
        }
    }
}

/**
 * Compact hairline-styled action pill for secondary picker shortcuts (e.g., "Galeri", "Berkas").
 */
@Composable
fun StudioShortcutPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false
) {
    val palette = rememberOceanPalette()
    Surface(
        shape = RoundedCornerShape(50),
        color = if (emphasized) palette.accentSoft else palette.glassSurface,
        border = BorderStroke(
            width = 0.8.dp,
            color = if (emphasized) palette.accent.copy(alpha = 0.55f) else palette.border
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (emphasized) palette.accent else palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = if (emphasized) palette.textPrimary else palette.textSecondary,
                maxLines = 1
            )
        }
    }
}
