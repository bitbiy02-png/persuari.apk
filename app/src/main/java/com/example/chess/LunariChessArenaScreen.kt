package com.example.chess

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.BoundedAsyncImage
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File

/**
 * Full-screen Lunari Chess Arena experience featuring three cohesive celestial blue screens
 * modeled after the attached design reference: Lobby, Interactive Board, and Match Result.
 */
@Composable
fun LunariChessArenaScreen(
    playerName: String,
    playerAvatarPath: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember(context) { LunariChessController(context.applicationContext, scope) }
    val state by controller.uiState.collectAsStateWithLifecycle()

    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }

    BackHandler {
        when (state.phase) {
            ArenaPhase.LOBBY -> onBack()
            ArenaPhase.PLAYING -> controller.returnToLobby()
            ArenaPhase.RESULT -> controller.returnToLobby()
        }
    }

    if (state.showResignConfirm) {
        AlertDialog(
            onDismissRequest = { controller.setShowResignConfirm(false) },
            containerColor = Color(0xFF1A3A70),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("Menyerah?", fontWeight = FontWeight.Bold) },
            text = { Text("Pertandingan ini akan dihitung sebagai kemenangan untuk Lunari.") },
            confirmButton = {
                TextButton(onClick = { controller.resignMatch() }) {
                    Text("Menyerah", color = ChessPalette.CheckCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { controller.setShowResignConfirm(false) }) {
                    Text("Lanjut Main", color = Color.White)
                }
            }
        )
    }

    if (state.pendingPromotion != null) {
        val promo = state.pendingPromotion!!
        ChessPromotionDialog(
            color = state.playerColor,
            options = promo.options,
            onSelect = { controller.confirmPromotion(it) },
            onDismiss = { controller.cancelPromotion() }
        )
    }

    if (state.showHistorySheet) {
        ChessHistoryBottomSheet(
            stats = state.stats,
            onClearHistory = { controller.clearStats() },
            onDismiss = { controller.setShowHistorySheet(false) }
        )
    }

    if (state.showSettingsSheet) {
        ChessSettingsBottomSheet(
            boardFlipped = state.boardFlipped,
            timeControlMinutes = state.timeControlMinutes,
            onFlipBoard = { controller.toggleBoardFlip() },
            onOpenHistory = { controller.setShowHistorySheet(true) },
            onSelectTimeControl = { controller.selectTimeControl(it) },
            onRestartMatch = { controller.startNewMatch() },
            onDismiss = { controller.setShowSettingsSheet(false) }
        )
    }

    CelestialChessBackdrop(modifier = Modifier.testTag("lunari_chess_arena_screen")) {
        AnimatedContent(
            targetState = state.phase,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "chess_arena_phase"
        ) { phase ->
            when (phase) {
                ArenaPhase.LOBBY -> ChessLobbyContent(
                    state = state,
                    onSelectDifficulty = { controller.selectDifficulty(it) },
                    onSelectColor = { controller.selectColorChoice(it) },
                    onSelectTimeControl = { controller.selectTimeControl(it) },
                    onStartMatch = { controller.startNewMatch() },
                    onOpenHistory = { controller.setShowHistorySheet(true) },
                    onBack = onBack
                )
                ArenaPhase.PLAYING -> ChessPlayContent(
                    state = state,
                    playerName = playerName.ifBlank { "Kamu" },
                    playerAvatarPath = playerAvatarPath,
                    onSquareTap = { controller.onSquareTapped(it) },
                    onUndo = { controller.undoMove() },
                    onHint = { controller.requestHint() },
                    onResign = { controller.setShowResignConfirm(true) },
                    onOpenSettings = { controller.setShowSettingsSheet(true) },
                    onDismissEndgame = { controller.dismissEndgameOverlayNow() },
                    onBack = { controller.returnToLobby() }
                )
                ArenaPhase.RESULT -> ChessResultContent(
                    state = state,
                    onRematch = { controller.startNewMatch() },
                    onBackToPersuari = onBack
                )
            }
        }
    }
}

@Composable
private fun ChessLobbyContent(
    state: LunariChessUiState,
    onSelectDifficulty: (ChessDifficulty) -> Unit,
    onSelectColor: (ChessColorChoice) -> Unit,
    onSelectTimeControl: (Int) -> Unit,
    onStartMatch: () -> Unit,
    onOpenHistory: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header: Back | PERSUARI | History
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ChessGlassCircleButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Kembali",
                onClick = onBack,
                modifier = Modifier.testTag("chess_back_button")
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Waves, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Text(
                    text = "PERSUARI",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.8.sp
                    ),
                    color = Color.White
                )
            }
            ChessGlassCircleButton(
                icon = Icons.Rounded.History,
                contentDescription = "Riwayat pertandingan",
                onClick = onOpenHistory,
                modifier = Modifier.testTag("chess_history_button")
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = "LUNARI\nCHESS ARENA ✦",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = PlayfairDisplayFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                lineHeight = 34.sp
            ),
            color = Color.White,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        LunariChessMascotWithCrown(
            mood = LunariChessMood.IDLE,
            size = 118.dp
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = "Siap menantang Lunari?",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
        Text(
            text = "Pilih kecerdasan lawanmu.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.82f)
        )

        Spacer(Modifier.height(14.dp))

        // Four Frosted Difficulty Pill Cards (matching reference)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChessDifficulty.entries.forEach { diff ->
                val selected = state.selectedDifficulty == diff
                Surface(
                    onClick = { onSelectDifficulty(diff) },
                    shape = RoundedCornerShape(22.dp),
                    color = if (selected) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.20f),
                    border = BorderStroke(
                        width = if (selected) 1.8.dp else 1.dp,
                        color = if (selected) Color(0xFFB3EAFF) else Color.White.copy(alpha = 0.44f)
                    ),
                    shadowElevation = if (selected) 6.dp else 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .testTag("chess_difficulty_${diff.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = if (selected) 0.36f else 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            ChessPieceIcon(
                                piece = ChessPiece(diff.badgeIcon, PieceColor.WHITE),
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = diff.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ChessPalette.NavyInk
                            )
                            Text(
                                text = diff.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = ChessPalette.SubInk
                            )
                        }
                        Icon(
                            imageVector = if (selected) Icons.Rounded.AutoAwesome else Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = if (selected) Color.White else ChessPalette.NavyInk.copy(alpha = 0.55f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Compact Piece Color + Timer Selector Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChessColorChoice.entries.forEach { choice ->
                val active = state.colorChoice == choice
                Surface(
                    onClick = { onSelectColor(choice) },
                    shape = RoundedCornerShape(50),
                    color = if (active) ChessPalette.NavyInk else Color.White.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, if (active) ChessPalette.CyanGlow else Color.White.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("chess_color_${choice.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = choice.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) Color.White else ChessPalette.NavyInk
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(5 to "5 mnt", 10 to "10 mnt", 15 to "15 mnt", 0 to "Bebas").forEach { (mins, label) ->
                val active = state.timeControlMinutes == mins
                Surface(
                    onClick = { onSelectTimeControl(mins) },
                    shape = RoundedCornerShape(50),
                    color = if (active) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.20f),
                    border = BorderStroke(0.9.dp, Color.White.copy(alpha = if (active) 0.9f else 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ChessPalette.NavyInk
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        ChessLuminousButton(
            text = "MULAI MAIN",
            icon = Icons.Rounded.ChevronRight,
            onClick = onStartMatch,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .testTag("chess_start_match_button")
        )

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ChessPlayContent(
    state: LunariChessUiState,
    playerName: String,
    playerAvatarPath: String,
    onSquareTap: (ChessSquare) -> Unit,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onResign: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissEndgame: () -> Unit,
    onBack: () -> Unit
) {
    var moveHistoryExpanded by remember { mutableStateOf(false) }
    val avatarModel = remember(playerAvatarPath) {
        playerAvatarPath.takeIf { it.isNotBlank() }?.let { path ->
            val f = File(path)
            if (f.exists()) f else path
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header: Back | LUNARI CHESS | Settings
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ChessGlassCircleButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Kembali ke lobi",
                onClick = onBack,
                modifier = Modifier.testTag("chess_play_back_button")
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Waves, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(
                    text = "LUNARI CHESS",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    ),
                    color = Color.White
                )
            }
            ChessGlassCircleButton(
                icon = Icons.Rounded.Settings,
                contentDescription = "Pengaturan papan",
                onClick = onOpenSettings,
                modifier = Modifier.testTag("chess_settings_button")
            )
        }

        // Status Pill
        val (dotColor, statusText) = when {
            state.endgameOverlay != null -> when (state.endgameOverlay.result) {
                ChessMatchResult.WIN -> ChessPalette.StatusMint to state.endgameOverlay.title
                ChessMatchResult.LOSS -> ChessPalette.CheckCoral to state.endgameOverlay.title
                ChessMatchResult.DRAW -> ChessPalette.CyanGlow to state.endgameOverlay.title
            }
            state.status == GameStatus.CHECK -> ChessPalette.CheckCoral to "Skak!"
            state.isLunariThinking -> ChessPalette.CyanGlow to "Lunari berpikir..."
            state.isPlayerTurn -> ChessPalette.StatusMint to "Berlangsung"
            else -> ChessPalette.StatusMint to "Berlangsung"
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.20f),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.38f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }
        }

        // Lunari Character + Speech Bubble + Opponent Info Row (matching reference!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LunariChessMascotWithCrown(
                    mood = state.lunariMood,
                    size = 72.dp
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.88f),
                    shadowElevation = 4.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = state.lunariComment,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = ChessPalette.NavyInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Lunari",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = ChessPalette.GoldCrown,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = state.selectedDifficulty.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
                if (state.timeControlMinutes > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(
                            text = formatChessClock(state.lunariTimeSeconds),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Celestial Blue Interactive Chess Board (Primary Focus) with Endgame Animation Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            ChessBoardGrid(
                state = state,
                onSquareTap = onSquareTap,
                modifier = Modifier.fillMaxSize()
            )
            state.endgameOverlay?.let { overlay ->
                ChessCelebrationParticles(
                    result = overlay.result,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0E2348).copy(alpha = 0.28f)),
                    contentAlignment = Alignment.Center
                ) {
                    ChessEndgameBoardOverlay(
                        overlay = overlay,
                        onViewResult = onDismissEndgame
                    )
                }
            }
        }

        // Player Info Row (matching reference)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.4f))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (avatarModel != null) {
                    BoundedAsyncImage(
                        model = avatarModel,
                        contentDescription = playerName,
                        contentScale = ContentScale.Crop,
                        maxDecodePx = 128,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = playerName.firstOrNull()?.uppercase() ?: "K",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChessPalette.NavyInk
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playerName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = ChessPalette.NavyInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.timeControlMinutes > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = ChessPalette.SubInk, modifier = Modifier.size(14.dp))
                        Text(
                            text = formatChessClock(state.playerTimeSeconds),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ChessPalette.SubInk
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (state.isPlayerTurn) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.30f),
                border = BorderStroke(
                    1.dp,
                    if (state.isPlayerTurn) ChessPalette.CyanGlow else Color.White.copy(alpha = 0.5f)
                )
            ) {
                Text(
                    text = if (state.isPlayerTurn) "Giliranmu" else "Menunggu...",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ChessPalette.NavyInk,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Frosted Action Dock: Undo | Hint | Menyerah
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White.copy(alpha = 0.36f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChessDockActionButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = "Undo",
                    enabled = state.canUndo && !state.status.isGameOver,
                    onClick = onUndo,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chess_undo_button")
                )
                ChessDockActionButton(
                    icon = Icons.Rounded.Lightbulb,
                    label = "Hint",
                    enabled = state.isPlayerTurn,
                    onClick = onHint,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chess_hint_button")
                )
                ChessDockActionButton(
                    icon = Icons.Rounded.Flag,
                    label = "Menyerah",
                    enabled = !state.status.isGameOver,
                    onClick = onResign,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chess_resign_button")
                )
            }
        }

        // Expandable Move History Pill
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.White.copy(alpha = 0.34f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .clickable { moveHistoryExpanded = !moveHistoryExpanded }
                .testTag("chess_move_history_toggle")
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.moveHistory.isEmpty()) "Riwayat Langkah" else "Riwayat Langkah (${state.moveHistory.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = ChessPalette.NavyInk
                    )
                    Icon(
                        imageVector = if (moveHistoryExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = ChessPalette.NavyInk
                    )
                }

                AnimatedVisibility(visible = moveHistoryExpanded) {
                    if (state.movePairs.isEmpty()) {
                        Text(
                            text = "Belum ada langkah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChessPalette.SubInk,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.movePairs.forEach { pair ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.55f)
                                ) {
                                    Text(
                                        text = "${pair.moveNumber}. ${pair.whiteSan} ${pair.blackSan.orEmpty()}".trim(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = ChessPalette.NavyInk,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ChessBoardGrid(
    state: LunariChessUiState,
    onSquareTap: (ChessSquare) -> Unit,
    modifier: Modifier = Modifier
) {
    val legalTargetMap = remember(state.legalTargets) {
        state.legalTargets.associateBy { it.to }
    }
    val checkedKing = state.checkedKingSquare
    val matedKing = state.endgameOverlay?.matedKingSquare
    val boardInteractive = state.endgameOverlay == null

    val pulseTransition = rememberInfiniteTransition(label = "chess_king_pulse")
    val checkPulse by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "check_pulse"
    )
    val checkRingScale by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "check_ring_scale"
    )

    Surface(
        modifier = modifier.testTag("chess_board_grid"),
        shape = RoundedCornerShape(18.dp),
        color = ChessPalette.BoardFrame,
        border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            for (displayRow in 0..7) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (displayCol in 0..7) {
                        val row = if (state.boardFlipped) 7 - displayRow else displayRow
                        val col = if (state.boardFlipped) 7 - displayCol else displayCol
                        val sq = ChessSquare(row, col)
                        val isLight = (row + col) % 2 == 0
                        val piece = state.board.pieceAt(row, col)

                        val isSelected = state.selectedSquare == sq
                        val isLastMove = state.lastMove?.from == sq || state.lastMove?.to == sq
                        val isHint = state.hintMove?.from == sq || state.hintMove?.to == sq
                        val isMatedKing = matedKing == sq
                        val isChecked = checkedKing == sq || isMatedKing
                        val legalMove = legalTargetMap[sq]

                        val baseColor = if (isLight) ChessPalette.BoardLight else ChessPalette.BoardDark
                        val cellColor = when {
                            isMatedKing -> ChessPalette.CheckCoral.copy(alpha = 0.45f + checkPulse * 0.45f)
                            isChecked -> ChessPalette.CheckCoral.copy(alpha = 0.72f)
                            isSelected -> ChessPalette.CyanGlow.copy(alpha = 0.72f)
                            isHint -> ChessPalette.GoldCrown.copy(alpha = 0.65f)
                            isLastMove -> Color(0xFF5FB8FF).copy(alpha = 0.56f)
                            else -> baseColor
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(cellColor)
                                .clickable(enabled = boardInteractive) { onSquareTap(sq) }
                                .testTag("chess_sq_${sq.toAlgebraic()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            // Subtle edge algebraic coordinates
                            if (displayCol == 0) {
                                Text(
                                    text = (8 - row).toString(),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLight) ChessPalette.SubInk.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 2.dp, top = 1.dp)
                                )
                            }
                            if (displayRow == 7) {
                                Text(
                                    text = ('a' + col).toString(),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLight) ChessPalette.SubInk.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 2.dp, bottom = 0.dp)
                                )
                            }

                            // Pulsing ring for checked or checkmated/defeated king
                            if (isChecked) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize(0.92f)
                                        .graphicsLayer {
                                            scaleX = if (isMatedKing) checkRingScale else 0.96f
                                            scaleY = if (isMatedKing) checkRingScale else 0.96f
                                            alpha = checkPulse
                                        }
                                        .border(
                                            width = if (isMatedKing) 3.dp else 2.dp,
                                            color = Color.White,
                                            shape = CircleShape
                                        )
                                )
                            }

                            // Legal move indicators
                            if (legalMove != null && boardInteractive) {
                                if (legalMove.isCapture) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize(0.86f)
                                            .border(2.5.dp, ChessPalette.NavyInk.copy(alpha = 0.45f), CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize(0.28f)
                                            .clip(CircleShape)
                                            .background(ChessPalette.NavyInk.copy(alpha = 0.34f))
                                    )
                                }
                            }

                            if (piece != null) {
                                val kingTilt by animateFloatAsState(
                                    targetValue = if (isMatedKing) -22f else 0f,
                                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                                    label = "fallen_king_tilt"
                                )
                                val kingAlpha by animateFloatAsState(
                                    targetValue = if (isMatedKing) 0.78f else 1f,
                                    animationSpec = tween(durationMillis = 420),
                                    label = "fallen_king_alpha"
                                )
                                ChessPieceIcon(
                                    piece = piece,
                                    modifier = Modifier
                                        .fillMaxSize(0.90f)
                                        .graphicsLayer {
                                            rotationZ = kingTilt
                                            alpha = kingAlpha
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChessDockActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) ChessPalette.NavyInk else ChessPalette.NavyInk.copy(alpha = 0.32f),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (enabled) ChessPalette.NavyInk else ChessPalette.NavyInk.copy(alpha = 0.32f)
        )
    }
}

@Composable
private fun ChessResultContent(
    state: LunariChessUiState,
    onRematch: () -> Unit,
    onBackToPersuari: () -> Unit
) {
    val rec = state.lastRecord
    val result = rec?.result ?: ChessMatchResult.DRAW
    val heroTitle = when (result) {
        ChessMatchResult.WIN -> "MENANG"
        ChessMatchResult.LOSS -> "KALAH"
        ChessMatchResult.DRAW -> "SERI"
    }
    val heroSubtitle = when (result) {
        ChessMatchResult.WIN -> "Kamu berhasil mengalahkan Lunari!"
        ChessMatchResult.LOSS -> "Lunari memenangkan pertandingan ini."
        ChessMatchResult.DRAW -> "Permainan berakhir imbang!"
    }

    val accentColor = when (result) {
        ChessMatchResult.WIN -> ChessPalette.StatusMint
        ChessMatchResult.LOSS -> ChessPalette.CheckCoral
        ChessMatchResult.DRAW -> ChessPalette.CyanGlow
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ChessCelebrationParticles(
            result = result,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = ChessPalette.GoldCrown,
                modifier = Modifier.size(30.dp)
            )

            Text(
                text = heroTitle,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = PlayfairDisplayFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    fontSize = 44.sp
                ),
                color = Color.White,
                modifier = Modifier.testTag("chess_result_title")
            )

            Text(
                text = heroSubtitle,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )

            if (!rec?.endReason.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.72f)),
                    modifier = Modifier.testTag("chess_result_reason_badge")
                ) {
                    Text(
                        text = rec?.endReason.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            LunariChessMascotWithCrown(
                mood = state.lunariMood,
                size = 128.dp
            )

            // Lunari's varied closing quote
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White.copy(alpha = 0.88f),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .testTag("chess_result_lunari_quote")
            ) {
                Text(
                    text = state.lunariComment,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = ChessPalette.NavyInk,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }

        // 2x2 Frosted Summary Card (Durasi | Langkah / Tingkat | Hasil)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White.copy(alpha = 0.22f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    ResultMetricCell("Durasi", formatChessClock(rec?.durationSeconds ?: 0), Modifier.weight(1f))
                    ResultMetricCell("Langkah", (rec?.totalMoves ?: 0).toString(), Modifier.weight(1f))
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
                Row(modifier = Modifier.fillMaxWidth()) {
                    ResultMetricCell("Tingkat", rec?.difficulty?.displayName ?: state.selectedDifficulty.displayName, Modifier.weight(1f), ChessPalette.GoldCrown)
                    ResultMetricCell("Hasil", result.label, Modifier.weight(1f), if (result == ChessMatchResult.WIN) ChessPalette.StatusMint else Color.White)
                }
            }
        }

        // Frosted Stats Card (Akurasi | Langkah Terbaik | Kesalahan)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White.copy(alpha = 0.22f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.BarChart, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Statistik Permainan", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    ResultMetricCell("Akurasi", "${rec?.accuracyPercent ?: 80}%", Modifier.weight(1f))
                    ResultMetricCell("Terbaik", (rec?.bestMoveCount ?: 0).toString(), Modifier.weight(1f))
                    ResultMetricCell("Kesalahan", (rec?.mistakeCount ?: 0).toString(), Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        ChessLuminousButton(
            text = "MAIN LAGI",
            icon = Icons.Rounded.Refresh,
            onClick = onRematch,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .testTag("chess_rematch_button")
        )

        ChessLuminousButton(
            text = "KEMBALI KE PERSUARI",
            icon = Icons.Rounded.Home,
            isSecondary = true,
            onClick = onBackToPersuari,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .testTag("chess_back_to_persuari_button")
        )

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ResultMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.White
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = valueColor
        )
    }
}
