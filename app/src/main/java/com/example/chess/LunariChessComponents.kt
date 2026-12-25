package com.example.chess

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.window.Dialog
import com.example.ui.components.LunariMascotView
import com.example.ui.theme.LocalLunariCustomization
import com.example.ui.theme.LunariHat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object ChessPalette {
    val SkyTop = Color(0xFF2855A4)
    val SkyMid = Color(0xFF5386D8)
    val SkySoft = Color(0xFF8DB8F2)
    val SkyMist = Color(0xFFDCE9FC)
    val NavyInk = Color(0xFF162C52)
    val SubInk = Color(0xFF3E5E91)
    val GlassWhite = Color.White.copy(alpha = 0.24f)
    val GlassStrong = Color.White.copy(alpha = 0.44f)
    val GlassBorder = Color.White.copy(alpha = 0.56f)
    val BoardLight = Color(0xFFEAF2FF)
    val BoardDark = Color(0xFF86ACE3)
    val BoardFrame = Color(0xFFBFD7FA)
    val CyanGlow = Color(0xFF59D2FF)
    val GoldCrown = Color(0xFFFFD86B)
    val CheckCoral = Color(0xFFFF6B7B)
    val StatusMint = Color(0xFF4BE6A2)
    val PillStart = Color(0xFFE6F1FF)
    val PillEnd = Color(0xFFACCBF7)
}

internal fun formatChessClock(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}

/**
 * Lightweight celestial Persuari ocean-blue backdrop matching the reference art:
 * multi-stop blue sky gradient, subtle 4-point sparkles, and soft translucent cloud/wave layers.
 */
@Composable
internal fun CelestialChessBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ChessPalette.SkyTop,
                        ChessPalette.SkyMid,
                        ChessPalette.SkySoft,
                        ChessPalette.SkyMist
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Soft radial celestial glow in upper-middle zone
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF87C4FF).copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.25f),
                    radius = w * 0.65f
                ),
                center = Offset(w * 0.5f, h * 0.25f),
                radius = w * 0.65f
            )

            // Crisp lightweight sparkle stars
            val stars = listOf(
                Triple(0.14f, 0.14f, 7f),
                Triple(0.84f, 0.11f, 9f),
                Triple(0.22f, 0.29f, 5f),
                Triple(0.80f, 0.27f, 6f),
                Triple(0.09f, 0.42f, 5f),
                Triple(0.91f, 0.40f, 7f)
            )
            stars.forEach { (fx, fy, r) ->
                val cx = w * fx
                val cy = h * fy
                val spark = Path().apply {
                    moveTo(cx, cy - r * 1.4f)
                    quadraticTo(cx + r * 0.2f, cy - r * 0.2f, cx + r * 1.4f, cy)
                    quadraticTo(cx + r * 0.2f, cy + r * 0.2f, cx, cy + r * 1.4f)
                    quadraticTo(cx - r * 0.2f, cy + r * 0.2f, cx - r * 1.4f, cy)
                    quadraticTo(cx - r * 0.2f, cy - r * 0.2f, cx, cy - r * 1.4f)
                    close()
                }
                drawPath(spark, color = Color.White.copy(alpha = 0.55f))
            }

            // Soft layered cloud/ocean waves near bottom
            val wave1 = Path().apply {
                moveTo(0f, h * 0.87f)
                cubicTo(w * 0.25f, h * 0.81f, w * 0.48f, h * 0.91f, w * 0.72f, h * 0.84f)
                cubicTo(w * 0.86f, h * 0.80f, w * 0.94f, h * 0.84f, w, h * 0.82f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(wave1, color = Color.White.copy(alpha = 0.22f))

            val wave2 = Path().apply {
                moveTo(0f, h * 0.93f)
                cubicTo(w * 0.28f, h * 0.88f, w * 0.62f, h * 0.96f, w, h * 0.90f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(wave2, color = Color.White.copy(alpha = 0.36f))
        }
        content()
    }
}

/**
 * Reusable Lunari mascot rig adorned with a tiny golden chess crown and gentle float bob.
 */
@Composable
internal fun LunariChessMascotWithCrown(
    mood: LunariChessMood,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val customization = LocalLunariCustomization.current
    val bobTransition = rememberInfiniteTransition(label = "chess_lunari_bob")
    val bobY by bobTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (mood == LunariChessMood.THINKING) 1200 else 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob_y"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { translationY = bobY },
        contentAlignment = Alignment.Center
    ) {
        LunariMascotView(
            animationState = mood.toMascotState(),
            size = size,
            showAmbientHalo = true,
            enableLottieEffects = false
        )
        // Draw chess crown only if Lunari isn't already wearing a hat/crown from Lunari Studio
        if (customization.hat == LunariHat.NONE) {
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = size * 0.08f, x = size * 0.02f)
                    .size(width = size * 0.26f, height = size * 0.16f)
            ) {
                val cw = this.size.width
                val ch = this.size.height
                val crown = Path().apply {
                    moveTo(cw * 0.10f, ch * 0.92f)
                    lineTo(cw * 0.04f, ch * 0.28f)
                    lineTo(cw * 0.30f, ch * 0.56f)
                    lineTo(cw * 0.50f, ch * 0.10f)
                    lineTo(cw * 0.70f, ch * 0.56f)
                    lineTo(cw * 0.96f, ch * 0.28f)
                    lineTo(cw * 0.90f, ch * 0.92f)
                    close()
                }
                drawPath(
                    path = crown,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFEC9E), ChessPalette.GoldCrown, Color(0xFFE3A62A))
                    )
                )
                drawCircle(color = Color(0xFF91DFFF), radius = cw * 0.07f, center = Offset(cw * 0.50f, ch * 0.68f))
            }
        }
    }
}

@Composable
internal fun ChessGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = ChessPalette.GlassWhite,
            border = BorderStroke(1.dp, ChessPalette.GlassBorder.copy(alpha = 0.55f)),
            modifier = Modifier.size(38.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun ChessLuminousButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSecondary: Boolean = false
) {
    val bgBrush = if (isSecondary) {
        Brush.horizontalGradient(
            listOf(Color(0xFF6B94D8).copy(alpha = 0.55f), Color(0xFF557FC6).copy(alpha = 0.55f))
        )
    } else {
        Brush.horizontalGradient(listOf(ChessPalette.PillStart, ChessPalette.PillEnd))
    }
    val contentColor = if (isSecondary) Color.White else ChessPalette.NavyInk

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = if (isSecondary) 0.45f else 0.85f)),
        shadowElevation = if (isSecondary) 2.dp else 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(horizontal = 22.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(19.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = contentColor
                )
            }
        }
    }
}

@Composable
internal fun ChessPromotionDialog(
    color: PieceColor,
    options: List<ChessMove>,
    onSelect: (ChessMove) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF1F4585),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Promosi Pion",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    options.forEach { move ->
                        val type = move.promotion ?: PieceType.QUEEN
                        Surface(
                            onClick = { onSelect(move) },
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                            modifier = Modifier.size(58.dp)
                        ) {
                            ChessPieceIcon(
                                piece = ChessPiece(type, color),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChessHistoryBottomSheet(
    stats: ChessStatsSummary,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateFmt = SimpleDateFormat("d MMM • HH:mm", Locale.forLanguageTag("id-ID"))

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A3A70),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Statistik & Riwayat",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                if (stats.totalGames > 0) {
                    TextButton(onClick = onClearHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Hapus", color = Color(0xFFFFA5B0))
                    }
                }
            }

            // Summary pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniStatChip("Menang", stats.wins.toString(), Color(0xFF7CF5BF), Modifier.weight(1f))
                MiniStatChip("Seri", stats.draws.toString(), Color(0xFFD8E6FF), Modifier.weight(1f))
                MiniStatChip("Kalah", stats.losses.toString(), Color(0xFFFF9CA7), Modifier.weight(1f))
                MiniStatChip("Rekor", "${stats.bestStreak}x", ChessPalette.GoldCrown, Modifier.weight(1f))
            }

            if (stats.recentMatches.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada pertandingan. Ayo tantang Lunari!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(stats.recentMatches, key = { it.id }) { rec ->
                        val badgeColor = when (rec.result) {
                            ChessMatchResult.WIN -> ChessPalette.StatusMint
                            ChessMatchResult.LOSS -> ChessPalette.CheckCoral
                            ChessMatchResult.DRAW -> Color(0xFFBBD2F5)
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${rec.result.label} • ${rec.difficulty.displayName}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = badgeColor
                                    )
                                    Text(
                                        text = "${dateFmt.format(Date(rec.timestampMillis))} • ${rec.endReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.76f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${rec.totalMoves} langkah",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = formatChessClock(rec.durationSeconds),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MiniStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.24f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChessSettingsBottomSheet(
    boardFlipped: Boolean,
    timeControlMinutes: Int,
    onFlipBoard: () -> Unit,
    onOpenHistory: () -> Unit,
    onSelectTimeControl: (Int) -> Unit,
    onRestartMatch: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A3A70),
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Pengaturan Papan",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )

            Surface(
                onClick = {
                    onFlipBoard()
                    onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SwapVert, null, tint = ChessPalette.CyanGlow)
                        Text("Balik Arah Papan", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                    }
                    Text(if (boardFlipped) "Hitam di bawah" else "Putih di bawah", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium)
                }
            }

            Surface(
                onClick = {
                    onDismiss()
                    onOpenHistory()
                },
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.History, null, tint = ChessPalette.GoldCrown)
                    Text("Lihat Statistik & Riwayat", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                }
            }

            Text(
                text = "Timer Ronde Berikutnya",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.8f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5 to "5 mnt", 10 to "10 mnt", 15 to "15 mnt", 0 to "Bebas").forEach { (mins, label) ->
                    val active = timeControlMinutes == mins
                    Surface(
                        onClick = { onSelectTimeControl(mins) },
                        shape = RoundedCornerShape(50),
                        color = if (active) ChessPalette.CyanGlow.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, if (active) ChessPalette.CyanGlow else Color.White.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            ChessLuminousButton(
                text = "MULAI ULANG RONDE",
                icon = Icons.Rounded.Refresh,
                onClick = onRestartMatch
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * Lightweight deterministic particle/ripple overlay for endgame moments:
 * - WIN: drifting gold/cyan/white sparkles & confetti dots
 * - LOSS: gentle expanding coral/ice ripples
 * - DRAW: calm floating celestial rings
 */
@Composable
internal fun ChessCelebrationParticles(
    result: ChessMatchResult,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "chess_endgame_particles")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (result) {
                    ChessMatchResult.WIN -> 2400
                    ChessMatchResult.LOSS -> 2800
                    ChessMatchResult.DRAW -> 3600
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )

    val burst = remember { Animatable(0f) }
    LaunchedEffect(result) {
        burst.snapTo(0f)
        burst.animateTo(1f, animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing))
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.48f
        val maxR = minOf(w, h) * 0.56f

        when (result) {
            ChessMatchResult.WIN -> {
                val colors = listOf(
                    ChessPalette.GoldCrown,
                    ChessPalette.CyanGlow,
                    Color.White,
                    ChessPalette.StatusMint
                )
                for (i in 0 until 20) {
                    val angle = (i * 18.0 + phase * 36.0) * Math.PI / 180.0
                    val ring = 0.25f + (i % 4) * 0.19f
                    val drift = ((phase + i * 0.13f) % 1f) * 0.18f
                    val r = maxR * (ring + drift) * (0.35f + 0.65f * burst.value)
                    val px = cx + (cos(angle) * r).toFloat()
                    val py = cy + (sin(angle) * r).toFloat() - burst.value * 18f
                    val alpha = ((1f - drift * 3.8f).coerceIn(0.25f, 0.92f)) * burst.value
                    val color = colors[i % colors.size].copy(alpha = alpha)
                    val dotSize = if (i % 3 == 0) 8f else 5.5f

                    if (i % 2 == 0) {
                        val spark = Path().apply {
                            moveTo(px, py - dotSize * 1.4f)
                            quadraticTo(px + dotSize * 0.25f, py - dotSize * 0.25f, px + dotSize * 1.4f, py)
                            quadraticTo(px + dotSize * 0.25f, py + dotSize * 0.25f, px, py + dotSize * 1.4f)
                            quadraticTo(px - dotSize * 0.25f, py + dotSize * 0.25f, px - dotSize * 1.4f, py)
                            quadraticTo(px - dotSize * 0.25f, py - dotSize * 0.25f, px, py - dotSize * 1.4f)
                            close()
                        }
                        drawPath(spark, color = color)
                    } else {
                        drawCircle(color = color, radius = dotSize, center = Offset(px, py))
                    }
                }
            }
            ChessMatchResult.LOSS -> {
                for (i in 0 until 3) {
                    val p = (phase + i * 0.33f) % 1f
                    val radius = maxR * (0.18f + p * 0.85f)
                    val alpha = (1f - p).coerceIn(0f, 1f) * 0.48f
                    drawCircle(
                        color = if (i % 2 == 0) ChessPalette.CheckCoral.copy(alpha = alpha) else Color.White.copy(alpha = alpha * 0.8f),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 4f * (1f - p * 0.5f))
                    )
                }
            }
            ChessMatchResult.DRAW -> {
                for (i in 0 until 2) {
                    val p = (phase + i * 0.5f) % 1f
                    val radius = maxR * (0.28f + p * 0.62f)
                    val alpha = (1f - p).coerceIn(0f, 1f) * 0.35f
                    drawCircle(
                        color = ChessPalette.CyanGlow.copy(alpha = alpha),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 3f)
                    )
                }
            }
        }
    }
}

/**
 * Centered animated overlay shown directly over the chess board at match end
 * so the player immediately sees and understands checkmate, defeat, resign, timeout, or draw.
 */
@Composable
internal fun ChessEndgameBoardOverlay(
    overlay: EndgameOverlayState,
    onViewResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = when (overlay.result) {
        ChessMatchResult.WIN -> ChessPalette.StatusMint
        ChessMatchResult.LOSS -> ChessPalette.CheckCoral
        ChessMatchResult.DRAW -> ChessPalette.CyanGlow
    }
    val badgeIcon = when {
        overlay.result == ChessMatchResult.WIN -> Icons.Rounded.WorkspacePremium
        overlay.isCheckmate && overlay.result == ChessMatchResult.LOSS -> Icons.Rounded.CrisisAlert
        overlay.title == "WAKTU HABIS" -> Icons.Rounded.TimerOff
        overlay.title == "MENYERAH" -> Icons.Rounded.Flag
        else -> Icons.Rounded.AutoAwesome
    }

    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(220)) + scaleIn(
            initialScale = 0.84f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
        ),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xFF142E5C).copy(alpha = 0.90f),
            border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.82f)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 310.dp)
                .testTag("chess_endgame_overlay")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.22f),
                    border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.7f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = overlay.title,
                            tint = accentColor,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Text(
                    text = overlay.title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = overlay.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(2.dp))

                Surface(
                    onClick = onViewResult,
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.94f),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("chess_view_result_button")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Lihat Hasil",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ChessPalette.NavyInk
                        )
                    }
                }
            }
        }
    }
}

