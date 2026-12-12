package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.navigation.Routes
import com.example.ui.theme.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val idLocale = Locale.forLanguageTag("id-ID")

private val fullDateFormat = ThreadLocal.withInitial { SimpleDateFormat("dd MMMM yyyy", idLocale) }
private val shortDateFormat = ThreadLocal.withInitial { SimpleDateFormat("dd MMM yyyy", idLocale) }
private val dateTimeFormat = ThreadLocal.withInitial { SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale) }

fun formatFullDate(millis: Long): String {
    return (fullDateFormat.get() ?: SimpleDateFormat("dd MMMM yyyy", idLocale)).format(Date(millis))
}

fun formatShortDate(millis: Long): String {
    return (shortDateFormat.get() ?: SimpleDateFormat("dd MMM yyyy", idLocale)).format(Date(millis))
}

fun formatDateTime(millis: Long): String {
    return (dateTimeFormat.get() ?: SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale)).format(Date(millis))
}

@Composable
fun UniverseBackdrop(
    modifier: Modifier = Modifier,
    backgroundColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    if (backgroundColor != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(backgroundColor),
            content = content
        )
    } else {
        ThemeAtmosphereBackdrop(
            modifier = modifier,
            content = content
        )
    }
}

/**
 * Editorial Wordmark Header modeled after "CHAPTER / ONE".
 */
@Composable
fun EditorialBrandHeader(
    leftLabel: String = "UNIVERSE",
    rightLabel: String = "ONE",
    actions: @Composable RowScope.() -> Unit = {}
) {
    val uColors = LocalUniverseColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            letterSpacing = 2.6.sp,
                            color = uColors.inkPrimary
                        )
                    ) {
                        append(leftLabel)
                    }
                    withStyle(
                        SpanStyle(
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 16.sp,
                            color = uColors.primary
                        )
                    ) {
                        append("  /  ")
                    }
                    withStyle(
                        SpanStyle(
                            fontFamily = PlusJakartaSansFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            letterSpacing = 2.6.sp,
                            color = uColors.inkPrimary
                        )
                    ) {
                        append(rightLabel)
                    }
                }
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                content = actions
            )
        }
    }
}

@Composable
fun EditorialTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val uColors = LocalUniverseColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (uColors.cardStyle == ThemeCardStyle.GLASS) {
                    uColors.bg.copy(alpha = 0.72f)
                } else {
                    uColors.bg
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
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
                Spacer(Modifier.width(4.dp))
            } else {
                Spacer(Modifier.width(6.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = uColors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = uColors.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = uColors.hairlineBorder)
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = uColors.inkPrimary
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = uColors.primary
                )
            }
        }
    }
}

@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = LocalUniverseColors.current.cardSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    val uColors = LocalUniverseColors.current
    val resolvedBorderWidth = if (uColors.cardStyle == ThemeCardStyle.OUTLINED) 1.5.dp else 1.dp
    val resolvedShadow = if (uColors.cardStyle == ThemeCardStyle.ELEVATED) {
        (uColors.shadowIntensity * 12f).coerceIn(2f, 10f).dp
    } else {
        0.dp
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        color = containerColor,
        shape = RoundedCornerShape(uColors.cardCorner),
        border = BorderStroke(resolvedBorderWidth, uColors.hairlineBorder),
        shadowElevation = resolvedShadow,
        tonalElevation = 0.dp
    ) {
        Column(content = content)
    }
}

/**
 * Minimalist ink & accent horizon artwork.
 */
@Composable
fun EditorialHorizonArtwork(
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawCircle(
            color = uColors.primary.copy(alpha = 0.88f),
            radius = minOf(w, h) * 0.21f,
            center = Offset(w * 0.72f, h * 0.36f)
        )
        val ridgePath = Path().apply {
            moveTo(0f, h * 0.78f)
            lineTo(w * 0.22f, h * 0.65f)
            lineTo(w * 0.42f, h * 0.72f)
            lineTo(w * 0.64f, h * 0.56f)
            lineTo(w * 0.82f, h * 0.67f)
            lineTo(w, h * 0.62f)
        }
        drawPath(
            path = ridgePath,
            color = uColors.secondary,
            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
        )
        drawLine(
            color = uColors.secondary.copy(alpha = 0.45f),
            start = Offset(w * 0.10f, h * 0.85f),
            end = Offset(w * 0.52f, h * 0.85f),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = uColors.secondary.copy(alpha = 0.35f),
            start = Offset(w * 0.38f, h * 0.92f),
            end = Offset(w * 0.88f, h * 0.92f),
            strokeWidth = 1.8f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun EmptyUniverseState(
    icon: ImageVector,
    title: String,
    description: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        color = uColors.cardSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(uColors.primarySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = uColors.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = uColors.inkPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = uColors.inkSecondary,
                textAlign = TextAlign.Center
            )
            if (actionText != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = uColors.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(actionText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmText: String = "Hapus",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = uColors.cardSurface,
        titleContentColor = uColors.inkPrimary,
        textContentColor = uColors.inkSecondary,
        title = {
            Text(text = title, style = MaterialTheme.typography.headlineMedium)
        },
        text = {
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = uColors.error,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = uColors.inkSecondary)
            }
        }
    )
}

@Composable
fun LocalFileImage(
    path: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackDrawableRes: Int? = null
) {
    val uColors = LocalUniverseColors.current
    val existingFile = remember(path) {
        if (path.isNotBlank()) File(path).takeIf { it.exists() && it.length() > 0L } else null
    }
    val fallbackBox: @Composable BoxScope.() -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(uColors.sandSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Photo,
                contentDescription = contentDescription,
                tint = uColors.inkMuted
            )
        }
    }
    if (existingFile != null) {
        BoundedAsyncImage(
            model = existingFile,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            maxDecodePx = 720,
            fallbackContent = fallbackBox
        )
    } else if (fallbackDrawableRes != null) {
        BoundedAsyncImage(
            model = fallbackDrawableRes,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            maxDecodePx = 720,
            fallbackContent = fallbackBox
        )
    } else {
        Box(
            modifier = modifier.background(uColors.sandSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Photo,
                contentDescription = contentDescription,
                tint = uColors.inkMuted
            )
        }
    }
}

/**
 * Filter / Tag pill.
 */
@Composable
fun UniverseTagChip(
    label: String,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(50),
        color = if (selected) uColors.primary else uColors.sandSurface,
        border = if (selected) null else BorderStroke(0.5.dp, uColors.hairlineBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else uColors.inkSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun universeDatePickerColors(
    uColors: UniverseColorTokens = LocalUniverseColors.current
): DatePickerColors {
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    return DatePickerDefaults.colors(
        containerColor = uColors.cardSurfaceSolid,
        titleContentColor = uColors.inkSecondary,
        headlineContentColor = uColors.inkPrimary,
        weekdayContentColor = uColors.inkMuted,
        subheadContentColor = uColors.inkSecondary,
        navigationContentColor = uColors.inkPrimary,
        yearContentColor = uColors.inkPrimary,
        disabledYearContentColor = uColors.inkMuted.copy(alpha = 0.45f),
        currentYearContentColor = uColors.primary,
        selectedYearContentColor = onPrimary,
        selectedYearContainerColor = uColors.primary,
        dayContentColor = uColors.inkPrimary,
        disabledDayContentColor = uColors.inkMuted.copy(alpha = 0.45f),
        selectedDayContentColor = onPrimary,
        selectedDayContainerColor = uColors.primary,
        todayContentColor = uColors.primaryDeep,
        todayDateBorderColor = uColors.primary,
        dayInSelectionRangeContentColor = uColors.inkPrimary,
        dayInSelectionRangeContainerColor = uColors.primarySoft,
        dividerColor = uColors.hairlineBorder
    )
}

@Composable
fun QuoteBanner(
    quote: String,
    caption: String = "Refleksi Hari Ini"
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        color = uColors.cardSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, uColors.hairlineBorder)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "“$quote”",
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                color = uColors.inkPrimary
            )
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(1.5.dp)
                        .background(uColors.primary)
                )
                Text(
                    text = caption.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = uColors.inkMuted
                )
            }
        }
    }
}

data class UniverseNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

val mainNavItems = listOf(
    UniverseNavItem(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    UniverseNavItem(Routes.LIBRARY, "Library", Icons.Filled.AutoStories, Icons.Outlined.AutoStories, "nav_library"),
    UniverseNavItem(Routes.CREATE, "Create", Icons.Filled.Add, Icons.Outlined.Add, "nav_create"),
    UniverseNavItem(Routes.EXPLORE, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"),
    UniverseNavItem(Routes.PROFILE, "More", Icons.Filled.GridView, Icons.Outlined.GridView, "nav_profile")
)

@Composable
fun UniverseBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    darkSurface: Boolean = false,
    darkContainerColor: Color = Color(0xFF12161D),
    frostedBlueSurface: Boolean = false
) {
    val uColors = LocalUniverseColors.current
    val effectiveDark = darkSurface || uColors.isDark
    val bgColor = when {
        frostedBlueSurface -> uColors.bottomBarBg
        darkSurface -> darkContainerColor
        uColors.isDark -> uColors.bottomBarBg
        else -> uColors.bottomBarBg
    }
    val dividerColor = when {
        frostedBlueSurface -> uColors.bottomBarBorder
        effectiveDark -> uColors.bottomBarBorder
        else -> uColors.hairlineBorder
    }
    val activeColor = when {
        frostedBlueSurface -> uColors.primary
        darkSurface -> Color(0xFF67C1F5)
        else -> uColors.primary
    }
    val inactiveColor = when {
        frostedBlueSurface -> uColors.inkSecondary
        effectiveDark -> uColors.inkMuted
        else -> uColors.inkMuted
    }
    val createBubbleBg = when {
        frostedBlueSurface -> uColors.primary.copy(alpha = 0.18f)
        darkSurface -> Color(0xFF283444)
        else -> uColors.primary
    }
    val createBubbleSelected = when {
        frostedBlueSurface -> uColors.primary
        darkSurface -> Color(0xFF67C1F5)
        else -> uColors.primaryDeep
    }
    val isCreateSelected = currentRoute == Routes.CREATE
    val createBubbleBorder = when {
        isCreateSelected && frostedBlueSurface -> uColors.primary.copy(alpha = 0.7f)
        isCreateSelected && darkSurface -> Color(0xFF8CD5FF)
        frostedBlueSurface -> uColors.hairlineBorder
        darkSurface -> Color.White.copy(alpha = 0.20f)
        else -> Color.White.copy(alpha = 0.35f)
    }

    Surface(
        color = bgColor,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                thickness = if (frostedBlueSurface) 0.9.dp else 0.5.dp,
                color = dividerColor
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                mainNavItems.forEach { item ->
                    val selected = currentRoute == item.route
                    if (item.route == Routes.CREATE) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .testTag(item.testTag)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onNavigate(item.route) }
                                .padding(vertical = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) createBubbleSelected else createBubbleBg)
                                    .border(1.dp, createBubbleBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Buat Konten",
                                    tint = when {
                                        frostedBlueSurface && selected -> if (uColors.isDark) Color(0xFF04202C) else Color.White
                                        frostedBlueSurface -> uColors.inkPrimary
                                        darkSurface && selected -> Color(0xFF0A1B29)
                                        else -> Color.White
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) activeColor else inactiveColor,
                                maxLines = 1
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .testTag(item.testTag)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onNavigate(item.route) }
                                .padding(vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = if (frostedBlueSurface && selected) {
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(uColors.primary.copy(alpha = 0.20f))
                                        .padding(horizontal = 10.dp, vertical = 2.dp)
                                } else {
                                    Modifier
                                },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                    tint = if (selected) activeColor else inactiveColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) activeColor else inactiveColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun UniverseColorTokens.cardSurfaceStrongOrDefault(): Color {
    return if (isDark) cardSurfaceSolid.copy(alpha = 0.72f) else primary.copy(alpha = 0.18f)
}
