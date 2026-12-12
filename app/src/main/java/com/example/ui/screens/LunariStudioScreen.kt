package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.LunariAnimationState
import com.example.ui.components.*
import com.example.ui.theme.*

private enum class LunariWardrobeCategory(
    val id: String,
    val label: String,
    val icon: ImageVector
) {
    OUTFIT("outfit", "Kostum", Icons.Outlined.Checkroom),
    HAT("hat", "Topi", Icons.Outlined.WorkspacePremium),
    HEAD("head", "Hiasan", Icons.Outlined.AutoAwesome),
    BODY("body", "Aksesori", Icons.Outlined.Diamond),
    ORNAMENT("ornament", "Ornamen", Icons.Outlined.BlurOn),
    PALETTE("palette", "Warna", Icons.Outlined.ColorLens),
    EXPRESSION("expression", "Ekspresi", Icons.Outlined.SentimentSatisfied),
    AQUARIUM_PROPS("props", "Akuarium", Icons.Outlined.Park),
    AQUARIUM_TINT("tint", "Air", Icons.Outlined.WaterDrop)
}

@Composable
fun LunariStudioScreen(
    savedCustomization: LunariCustomizationConfig,
    onApplyCustomization: (LunariCustomizationConfig) -> Unit,
    onResetCustomization: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val uColors = LocalUniverseColors.current
    val activeTheme = LocalUniverseActiveTheme.current

    var draft by remember(savedCustomization) { mutableStateOf(savedCustomization) }
    var selectedCategory by remember { mutableStateOf(LunariWardrobeCategory.OUTFIT) }
    var selectedPropType by remember {
        mutableStateOf(draft.aquariumProps.firstOrNull()?.type ?: AquariumPropType.KELP_FOREST)
    }

    val effectivePreview = remember(draft, activeTheme) {
        resolveEffectiveLunariCustomization(draft, activeTheme)
    }

    val previewAnimState = effectivePreview.expressionPreset.overrideState ?: LunariAnimationState.IDLE
    val hasChanges = draft != savedCustomization

    UniverseBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("lunari_studio_screen")
        ) {
            EditorialTopBar(
                title = "Lunari Studio",
                subtitle = "Kostum & Dekorasi Akuarium",
                onBack = onBack,
                actions = {
                    TextButton(
                        onClick = {
                            draft = LunariCustomizationConfig()
                            onResetCustomization()
                        },
                        modifier = Modifier.testTag("lunari_studio_reset_button")
                    ) {
                        Text("Reset", color = uColors.inkSecondary)
                    }
                    Button(
                        onClick = { onApplyCustomization(draft) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = uColors.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .heightIn(min = 42.dp)
                            .testTag("lunari_studio_apply_button")
                    ) {
                        Text(if (hasChanges) "Terapkan" else "Tersimpan")
                    }
                }
            )

            // Live Interactive Stage (Center Showcase + Sync Toggle + Drag-and-Drop Props)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(uColors.cardCorner),
                    color = uColors.cardSurface,
                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top Sync With Active Theme Toggle Header (never overlaps aquarium bowl)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = uColors.cardSurfaceSolid.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, uColors.hairlineBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AutoFixHigh,
                                        contentDescription = null,
                                        tint = uColors.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Selaraskan Tema",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = uColors.inkPrimary
                                    )
                                    Switch(
                                        checked = draft.syncWithActiveTheme,
                                        onCheckedChange = {
                                            draft = draft.copy(syncWithActiveTheme = it)
                                        },
                                        modifier = Modifier.testTag("lunari_theme_sync_switch")
                                    )
                                }
                            }
                        }

                        // Central Interactive Aquarium Stage with Prop Drag-and-Drop & Adaptive Sizing
                        val canDragProps = selectedCategory == LunariWardrobeCategory.AQUARIUM_PROPS &&
                            draft.aquariumProps.any { it.type == selectedPropType }

                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            val bowlSize = minOf(maxWidth, maxHeight, 224.dp).coerceAtLeast(120.dp)
                            Box(
                                modifier = Modifier
                                    .size(bowlSize)
                                    .pointerInput(canDragProps, selectedPropType) {
                                        if (!canDragProps) return@pointerInput
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val dx = dragAmount.x / (size.width * 0.84f)
                                            val dy = dragAmount.y / (size.height * 0.84f)
                                            draft = draft.copy(
                                                aquariumProps = draft.aquariumProps.map { prop ->
                                                    if (prop.type == selectedPropType) {
                                                        prop.copy(
                                                            xNorm = (prop.xNorm + dx).coerceIn(0.14f, 0.86f),
                                                            yNorm = (prop.yNorm + dy).coerceIn(0.28f, 0.88f)
                                                        )
                                                    } else {
                                                        prop
                                                    }
                                                }
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                LunariAquariumView(
                                    animationState = previewAnimState,
                                    size = bowlSize,
                                    showSplashDrops = true,
                                    customization = effectivePreview
                                )
                            }
                        }

                        // Bottom Stage Status Hint / Drag Prop Controls
                        if (selectedCategory == LunariWardrobeCategory.AQUARIUM_PROPS) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = uColors.cardSurfaceSolid.copy(alpha = 0.86f),
                                    border = BorderStroke(1.dp, uColors.hairlineBorder)
                                ) {
                                    Text(
                                        text = if (canDragProps) {
                                            "Geser di akuarium untuk memindahkan ${selectedPropType.label}"
                                        } else {
                                            "Ketuk dekorasi di bawah untuk menempatkannya ke akuarium"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = uColors.inkSecondary,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        } else if (draft.syncWithActiveTheme) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = uColors.primarySoft
                                ) {
                                    Text(
                                        text = "Warna air & ornamen diselaraskan otomatis dengan ${activeTheme.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = uColors.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Game-Wardrobe Control Deck
            Surface(
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                color = uColors.cardSurfaceSolid.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, uColors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Category Pill Strip
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(LunariWardrobeCategory.entries, key = { it.id }) { cat ->
                            val isSelected = selectedCategory == cat
                            Surface(
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { selectedCategory = cat }
                                    .testTag("wardrobe_cat_${cat.id}"),
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) uColors.primary else uColors.sandSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) uColors.primary else uColors.hairlineBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = cat.icon,
                                        contentDescription = cat.label,
                                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else uColors.inkPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else uColors.inkPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Visual Item Cards for Active Category
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (selectedCategory) {
                            LunariWardrobeCategory.OUTFIT -> {
                                items(LunariOutfit.entries, key = { it.id }) { outfit ->
                                    WardrobeOptionCard(
                                        title = outfit.label,
                                        subtitle = outfit.badge,
                                        selected = draft.outfit == outfit,
                                        swatchColor = uColors.primary,
                                        previewCustomization = effectivePreview.copy(outfit = outfit),
                                        testTag = "wardrobe_item_outfit_${outfit.id}",
                                        onClick = { draft = draft.copy(outfit = outfit) }
                                    )
                                }
                            }

                            LunariWardrobeCategory.HAT -> {
                                items(LunariHat.entries, key = { it.id }) { hat ->
                                    WardrobeOptionCard(
                                        title = hat.label,
                                        subtitle = "Topi",
                                        selected = draft.hat == hat,
                                        swatchColor = uColors.tertiary,
                                        previewCustomization = effectivePreview.copy(hat = hat),
                                        testTag = "wardrobe_item_hat_${hat.id}",
                                        onClick = { draft = draft.copy(hat = hat) }
                                    )
                                }
                            }

                            LunariWardrobeCategory.HEAD -> {
                                items(LunariHeadAccessory.entries, key = { it.id }) { acc ->
                                    WardrobeOptionCard(
                                        title = acc.label,
                                        subtitle = "Hiasan",
                                        selected = draft.headAccessory == acc,
                                        swatchColor = uColors.secondary,
                                        previewCustomization = effectivePreview.copy(headAccessory = acc),
                                        testTag = "wardrobe_item_head_${acc.id}",
                                        onClick = { draft = draft.copy(headAccessory = acc) }
                                    )
                                }
                            }

                            LunariWardrobeCategory.BODY -> {
                                items(LunariBodyAccessory.entries, key = { it.id }) { acc ->
                                    WardrobeOptionCard(
                                        title = acc.label,
                                        subtitle = "Aksesori",
                                        selected = draft.bodyAccessory == acc,
                                        swatchColor = uColors.primary,
                                        previewCustomization = effectivePreview.copy(bodyAccessory = acc),
                                        testTag = "wardrobe_item_body_${acc.id}",
                                        onClick = { draft = draft.copy(bodyAccessory = acc) }
                                    )
                                }
                            }

                            LunariWardrobeCategory.ORNAMENT -> {
                                items(LunariOrnament.entries, key = { it.id }) { orn ->
                                    WardrobeOptionCard(
                                        title = orn.label,
                                        subtitle = "Efek Visual",
                                        selected = draft.ornament == orn,
                                        swatchColor = uColors.tertiary,
                                        previewCustomization = effectivePreview.copy(ornament = orn),
                                        testTag = "wardrobe_item_ornament_${orn.id}",
                                        onClick = { draft = draft.copy(ornament = orn) }
                                    )
                                }
                            }

                            LunariWardrobeCategory.PALETTE -> {
                                items(LunariMantlePalette.entries, key = { it.id }) { palette ->
                                    WardrobePaletteCard(
                                        label = palette.label,
                                        primaryColor = palette.midColor,
                                        secondaryColor = palette.wingIceColor,
                                        selected = draft.mantlePalette == palette,
                                        testTag = "wardrobe_item_palette_${palette.id}",
                                        onClick = { draft = draft.copy(mantlePalette = palette) }
                                    )
                                }
                            }

                            LunariWardrobeCategory.EXPRESSION -> {
                                items(LunariExpressionPreset.entries, key = { it.id }) { preset ->
                                    WardrobeOptionCard(
                                        title = preset.label,
                                        subtitle = "Ekspresi",
                                        selected = draft.expressionPreset == preset,
                                        swatchColor = uColors.primary,
                                        previewCustomization = effectivePreview.copy(expressionPreset = preset),
                                        overrideAnim = preset.overrideState ?: LunariAnimationState.IDLE,
                                        testTag = "wardrobe_item_expr_${preset.id}",
                                        onClick = { draft = draft.copy(expressionPreset = preset) }
                                    )
                                }
                            }

                            LunariWardrobeCategory.AQUARIUM_PROPS -> {
                                items(AquariumPropType.entries, key = { it.id }) { propType ->
                                    val placed = draft.aquariumProps.firstOrNull { it.type == propType }
                                    val isPlaced = placed != null
                                    val isFocused = isPlaced && selectedPropType == propType
                                    AquariumPropOptionCard(
                                        propType = propType,
                                        isPlaced = isPlaced,
                                        isFocusedForDrag = isFocused,
                                        testTag = "wardrobe_item_prop_${propType.id}",
                                        onClick = {
                                            if (!isPlaced) {
                                                draft = draft.copy(
                                                    aquariumProps = draft.aquariumProps + PlacedAquariumProp(propType)
                                                )
                                                selectedPropType = propType
                                            } else if (!isFocused) {
                                                selectedPropType = propType
                                            } else {
                                                draft = draft.copy(
                                                    aquariumProps = draft.aquariumProps.filterNot { it.type == propType }
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            LunariWardrobeCategory.AQUARIUM_TINT -> {
                                items(AquariumTintPreset.entries, key = { it.id }) { tint ->
                                    WardrobePaletteCard(
                                        label = tint.label,
                                        primaryColor = tint.waterMid,
                                        secondaryColor = tint.sandTop,
                                        selected = draft.aquariumTint == tint,
                                        testTag = "wardrobe_item_tint_${tint.id}",
                                        onClick = { draft = draft.copy(aquariumTint = tint) }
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

@Composable
private fun WardrobeOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    swatchColor: Color,
    previewCustomization: LunariCustomizationConfig,
    overrideAnim: LunariAnimationState = LunariAnimationState.IDLE,
    testTag: String,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = Modifier
            .width(106.dp)
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) uColors.primarySoft else uColors.sandSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) swatchColor else uColors.hairlineBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LunariMascotView(
                animationState = overrideAnim,
                size = 54.dp,
                showAmbientHalo = false,
                enableLottieEffects = false,
                customization = previewCustomization
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = uColors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) swatchColor else uColors.inkMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WardrobePaletteCard(
    label: String,
    primaryColor: Color,
    secondaryColor: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = Modifier
            .width(106.dp)
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) uColors.primarySoft else uColors.sandSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) uColors.primary else uColors.hairlineBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(primaryColor, secondaryColor)))
                    .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp
                ),
                color = uColors.inkPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AquariumPropOptionCard(
    propType: AquariumPropType,
    isPlaced: Boolean,
    isFocusedForDrag: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val uColors = LocalUniverseColors.current
    Surface(
        modifier = Modifier
            .width(110.dp)
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = when {
            isFocusedForDrag -> uColors.primarySoft
            isPlaced -> uColors.cardSurface
            else -> uColors.sandSurface
        },
        border = BorderStroke(
            width = if (isFocusedForDrag) 2.dp else 1.dp,
            color = if (isFocusedForDrag) uColors.primary else if (isPlaced) uColors.secondary else uColors.hairlineBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AquariumTintPreset.AQUA_DREAM.waterMid.copy(alpha = 0.38f)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawAquariumProp(
                        prop = PlacedAquariumProp(propType, xNorm = 0.50f, yNorm = 0.72f, scale = 1.65f),
                        kelpSway = 0f
                    )
                }
            }
            Text(
                text = propType.label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = uColors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    isFocusedForDrag -> "Aktif • Lepas"
                    isPlaced -> "Terpasang"
                    else -> "+ Pasang"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isFocusedForDrag || isPlaced) uColors.primary else uColors.inkMuted
            )
        }
    }
}
