package com.example.chess

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.random.Random

enum class ArenaPhase {
    LOBBY,
    PLAYING,
    RESULT
}

data class PendingPromotion(
    val from: ChessSquare,
    val to: ChessSquare,
    val options: List<ChessMove>
)

data class EndgameOverlayState(
    val result: ChessMatchResult,
    val title: String,
    val subtitle: String,
    val endReason: String,
    val matedKingSquare: ChessSquare?,
    val lunariQuote: String,
    val isCheckmate: Boolean
)

private data class ChessSnapshot(
    val board: ChessBoardState,
    val moveHistory: List<ChessMove>,
    val playerWhiteSeconds: Int,
    val playerBlackSeconds: Int,
    val moveQualities: List<ChessMoveQuality>
)

data class LunariChessUiState(
    val phase: ArenaPhase = ArenaPhase.LOBBY,
    val selectedDifficulty: ChessDifficulty = ChessDifficulty.MEDIUM,
    val colorChoice: ChessColorChoice = ChessColorChoice.WHITE,
    val timeControlMinutes: Int = 10, // 0 = untimed
    val playerColor: PieceColor = PieceColor.WHITE,
    val boardFlipped: Boolean = false,
    val boardVersion: Int = 0,
    val board: ChessBoardState = ChessBoardState.initial(),
    val status: GameStatus = GameStatus.IN_PROGRESS,
    val selectedSquare: ChessSquare? = null,
    val legalTargets: List<ChessMove> = emptyList(),
    val lastMove: ChessMove? = null,
    val hintMove: ChessMove? = null,
    val moveHistory: List<ChessMove> = emptyList(),
    val pendingPromotion: PendingPromotion? = null,
    val isLunariThinking: Boolean = false,
    val lunariMood: LunariChessMood = LunariChessMood.IDLE,
    val lunariComment: String = "Siap bertanding catur denganku?",
    val whiteTimeSeconds: Int = 600,
    val blackTimeSeconds: Int = 600,
    val elapsedSeconds: Int = 0,
    val lastRecord: ChessMatchRecord? = null,
    val endgameOverlay: EndgameOverlayState? = null,
    val stats: ChessStatsSummary = ChessStatsSummary(),
    val showResignConfirm: Boolean = false,
    val showHistorySheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val canUndo: Boolean = false
) {
    val lunariColor: PieceColor get() = playerColor.opposite()
    val isPlayerTurn: Boolean
        get() = phase == ArenaPhase.PLAYING && !status.isGameOver && board.sideToMove == playerColor && !isLunariThinking

    val playerTimeSeconds: Int
        get() = if (playerColor == PieceColor.WHITE) whiteTimeSeconds else blackTimeSeconds

    val lunariTimeSeconds: Int
        get() = if (lunariColor == PieceColor.WHITE) whiteTimeSeconds else blackTimeSeconds

    val checkedKingSquare: ChessSquare?
        get() = if (status == GameStatus.CHECK || status == GameStatus.CHECKMATE_WHITE || status == GameStatus.CHECKMATE_BLACK) {
            board.findKing(board.sideToMove)
        } else {
            null
        }

    val movePairs: List<MoveHistoryPair>
        get() = buildList {
            var i = 0
            while (i < moveHistory.size) {
                add(
                    MoveHistoryPair(
                        moveNumber = (i / 2) + 1,
                        whiteSan = moveHistory[i].san,
                        blackSan = moveHistory.getOrNull(i + 1)?.san
                    )
                )
                i += 2
            }
        }
}

/**
 * Modular game controller for Lunari Chess Arena.
 * Completely independent from Persuari's LLM/AI chat companion.
 */
class LunariChessController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _uiState = MutableStateFlow(
        LunariChessUiState(stats = ChessStatsStore.loadSummary(context))
    )
    val uiState: StateFlow<LunariChessUiState> = _uiState.asStateFlow()

    private val snapshots = ArrayDeque<ChessSnapshot>()
    private val playerQualities = mutableListOf<ChessMoveQuality>()
    private var aiJob: Job? = null
    private var timerJob: Job? = null
    private var resultTransitionJob: Job? = null
    private var lastCommentMoveIndex = -3
    private var lastCommentText: String = ""
    private var matchSaved = false

    fun selectDifficulty(difficulty: ChessDifficulty) {
        _uiState.update { it.copy(selectedDifficulty = difficulty) }
    }

    fun selectColorChoice(choice: ChessColorChoice) {
        _uiState.update { it.copy(colorChoice = choice) }
    }

    fun selectTimeControl(minutes: Int) {
        _uiState.update { it.copy(timeControlMinutes = minutes) }
    }

    fun toggleBoardFlip() {
        _uiState.update { it.copy(boardFlipped = !it.boardFlipped) }
    }

    fun setShowResignConfirm(show: Boolean) {
        _uiState.update { it.copy(showResignConfirm = show) }
    }

    fun setShowHistorySheet(show: Boolean) {
        _uiState.update { it.copy(showHistorySheet = show) }
    }

    fun setShowSettingsSheet(show: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = show) }
    }

    fun startNewMatch(overrideDifficulty: ChessDifficulty? = null) {
        cancelBackgroundJobs()
        snapshots.clear()
        playerQualities.clear()
        lastCommentMoveIndex = -3
        matchSaved = false

        val current = _uiState.value
        val difficulty = overrideDifficulty ?: current.selectedDifficulty
        val resolvedPlayerColor = when (current.colorChoice) {
            ChessColorChoice.WHITE -> PieceColor.WHITE
            ChessColorChoice.BLACK -> PieceColor.BLACK
            ChessColorChoice.RANDOM -> if (Random.nextBoolean()) PieceColor.WHITE else PieceColor.BLACK
        }
        val initialTime = current.timeControlMinutes * 60
        val freshBoard = ChessBoardState.initial()

        _uiState.update {
            it.copy(
                phase = ArenaPhase.PLAYING,
                selectedDifficulty = difficulty,
                playerColor = resolvedPlayerColor,
                boardFlipped = resolvedPlayerColor == PieceColor.BLACK,
                board = freshBoard,
                boardVersion = it.boardVersion + 1,
                status = GameStatus.IN_PROGRESS,
                selectedSquare = null,
                legalTargets = emptyList(),
                lastMove = null,
                hintMove = null,
                moveHistory = emptyList(),
                pendingPromotion = null,
                isLunariThinking = false,
                lunariMood = LunariChessMood.IDLE,
                lunariComment = if (resolvedPlayerColor == PieceColor.WHITE) {
                    pickVariedLine(openingWhiteLines)
                } else {
                    pickVariedLine(openingBlackLines)
                },
                whiteTimeSeconds = initialTime,
                blackTimeSeconds = initialTime,
                elapsedSeconds = 0,
                lastRecord = null,
                endgameOverlay = null,
                showResignConfirm = false,
                showSettingsSheet = false,
                canUndo = false
            )
        }

        startClockLoop()
        if (resolvedPlayerColor == PieceColor.BLACK) {
            triggerLunariMove()
        }
    }

    fun returnToLobby() {
        cancelBackgroundJobs()
        _uiState.update {
            it.copy(
                phase = ArenaPhase.LOBBY,
                isLunariThinking = false,
                lunariMood = LunariChessMood.IDLE,
                lunariComment = "Siap bertanding catur denganku?",
                pendingPromotion = null,
                endgameOverlay = null,
                showResignConfirm = false,
                showSettingsSheet = false
            )
        }
    }

    fun dismissEndgameOverlayNow() {
        resultTransitionJob?.cancel()
        resultTransitionJob = null
        _uiState.update { state ->
            if (state.endgameOverlay != null || state.status.isGameOver) {
                state.copy(phase = ArenaPhase.RESULT, endgameOverlay = null)
            } else {
                state
            }
        }
    }

    fun onSquareTapped(square: ChessSquare) {
        val state = _uiState.value
        if (!state.isPlayerTurn || state.pendingPromotion != null || state.endgameOverlay != null) return

        val currentSelected = state.selectedSquare
        val pieceOnTarget = state.board.pieceAt(square)

        // Check if tapping a valid destination for the currently selected piece
        if (currentSelected != null) {
            val matchingMoves = state.legalTargets.filter { it.to == square }
            if (matchingMoves.isNotEmpty()) {
                if (matchingMoves.size > 1 && matchingMoves.any { it.promotion != null }) {
                    _uiState.update {
                        it.copy(pendingPromotion = PendingPromotion(currentSelected, square, matchingMoves))
                    }
                    return
                }
                executePlayerMove(matchingMoves.first())
                return
            }
        }

        // Select a piece belonging to player (or deselect if tapping same square)
        if (pieceOnTarget != null && pieceOnTarget.color == state.playerColor) {
            if (square == currentSelected) {
                _uiState.update { it.copy(selectedSquare = null, legalTargets = emptyList()) }
            } else {
                val targets = state.board.generateLegalMovesFrom(square)
                _uiState.update {
                    it.copy(
                        selectedSquare = square,
                        legalTargets = targets,
                        hintMove = null
                    )
                }
            }
        } else {
            _uiState.update { it.copy(selectedSquare = null, legalTargets = emptyList()) }
        }
    }

    fun confirmPromotion(move: ChessMove) {
        _uiState.update { it.copy(pendingPromotion = null) }
        executePlayerMove(move)
    }

    fun cancelPromotion() {
        _uiState.update { it.copy(pendingPromotion = null, selectedSquare = null, legalTargets = emptyList()) }
    }

    private fun executePlayerMove(move: ChessMove) {
        val before = _uiState.value
        val beforeBoard = before.board.copy()
        val quality = LocalChessAi.evaluatePlayerMove(beforeBoard, move)

        snapshots.addLast(
            ChessSnapshot(
                board = beforeBoard,
                moveHistory = before.moveHistory,
                playerWhiteSeconds = before.whiteTimeSeconds,
                playerBlackSeconds = before.blackTimeSeconds,
                moveQualities = playerQualities.toList()
            )
        )
        playerQualities.add(quality)

        val nextBoard = beforeBoard.copy()
        val playedWithSan = nextBoard.applyMoveWithSan(move)
        val newHistory = before.moveHistory + playedWithSan
        val newStatus = nextBoard.gameStatus()

        val reactedMood: LunariChessMood
        val reactedComment: String?
        if (newStatus.isGameOver) {
            reactedMood = moodForGameOver(newStatus, before.playerColor)
            reactedComment = commentForGameOver(newStatus, before.playerColor)
        } else if (newStatus == GameStatus.CHECK) {
            reactedMood = LunariChessMood.SURPRISED
            reactedComment = pickVariedLine(playerCheckLines)
            lastCommentMoveIndex = newHistory.size
        } else if (playedWithSan.isCapture && quality.isBestMove && shouldComment(newHistory.size)) {
            reactedMood = LunariChessMood.SURPRISED
            reactedComment = pickVariedLine(playerCaptureLines)
            lastCommentMoveIndex = newHistory.size
        } else if (quality.isBestMove && shouldComment(newHistory.size)) {
            reactedMood = LunariChessMood.SURPRISED
            reactedComment = pickVariedLine(playerGoodMoveLines)
            lastCommentMoveIndex = newHistory.size
        } else if (playedWithSan.isCapture && shouldComment(newHistory.size, minGap = 4)) {
            reactedMood = LunariChessMood.SURPRISED
            reactedComment = pickVariedLine(playerCaptureLines)
            lastCommentMoveIndex = newHistory.size
        } else {
            reactedMood = LunariChessMood.THINKING
            reactedComment = null
        }

        _uiState.update {
            it.copy(
                board = nextBoard,
                boardVersion = it.boardVersion + 1,
                status = newStatus,
                selectedSquare = null,
                legalTargets = emptyList(),
                lastMove = playedWithSan,
                hintMove = null,
                moveHistory = newHistory,
                lunariMood = reactedMood,
                lunariComment = reactedComment ?: it.lunariComment,
                canUndo = snapshots.isNotEmpty()
            )
        }

        if (newStatus.isGameOver) {
            finishMatch(newStatus, endReasonForStatus(newStatus, before.playerColor))
        } else {
            triggerLunariMove()
        }
    }

    private fun triggerLunariMove() {
        aiJob?.cancel()
        val state = _uiState.value
        val boardCopy = state.board.copy()
        val difficulty = state.selectedDifficulty

        _uiState.update {
            it.copy(
                isLunariThinking = true,
                lunariMood = if (it.lunariMood == LunariChessMood.SURPRISED) {
                    LunariChessMood.SURPRISED
                } else {
                    LunariChessMood.THINKING
                },
                lunariComment = if (shouldComment(it.moveHistory.size, minGap = 4)) {
                    lastCommentMoveIndex = it.moveHistory.size
                    pickVariedLine(thinkingLines)
                } else {
                    it.lunariComment
                }
            )
        }

        aiJob = scope.launch {
            val thinkDelayMs = when (difficulty) {
                ChessDifficulty.BEGINNER -> 420L
                ChessDifficulty.EASY -> 520L
                ChessDifficulty.MEDIUM -> 620L
                ChessDifficulty.EXPERT -> 680L
            }
            val startAt = System.currentTimeMillis()
            val chosen = withContext(Dispatchers.Default) {
                LocalChessAi.chooseMove(boardCopy, difficulty)
            }
            val elapsed = System.currentTimeMillis() - startAt
            if (elapsed < thinkDelayMs) delay(thinkDelayMs - elapsed)

            val latest = _uiState.value
            if (latest.phase != ArenaPhase.PLAYING || latest.status.isGameOver) return@launch
            if (chosen == null) {
                val endStatus = latest.board.gameStatus()
                finishMatch(endStatus, endReasonForStatus(endStatus, latest.playerColor))
                return@launch
            }

            val nextBoard = latest.board.copy()
            val applied = nextBoard.applyMoveWithSan(chosen)
            val newHistory = latest.moveHistory + applied
            val newStatus = nextBoard.gameStatus()

            val moodAfter = when {
                newStatus.isGameOver -> moodForGameOver(newStatus, latest.playerColor)
                newStatus == GameStatus.CHECK -> LunariChessMood.HAPPY
                applied.isCapture -> LunariChessMood.HAPPY
                else -> LunariChessMood.IDLE
            }
            val commentAfter = when {
                newStatus.isGameOver -> commentForGameOver(newStatus, latest.playerColor)
                newStatus == GameStatus.CHECK -> pickVariedLine(lunariCheckLines)
                applied.isCapture && shouldComment(newHistory.size) -> {
                    lastCommentMoveIndex = newHistory.size
                    pickVariedLine(lunariCaptureLines)
                }
                else -> latest.lunariComment
            }

            _uiState.update {
                it.copy(
                    board = nextBoard,
                    boardVersion = it.boardVersion + 1,
                    status = newStatus,
                    lastMove = applied,
                    moveHistory = newHistory,
                    isLunariThinking = false,
                    lunariMood = moodAfter,
                    lunariComment = commentAfter,
                    canUndo = snapshots.isNotEmpty()
                )
            }

            if (newStatus.isGameOver) {
                finishMatch(newStatus, endReasonForStatus(newStatus, latest.playerColor))
            }
        }
    }

    fun requestHint() {
        val state = _uiState.value
        if (!state.isPlayerTurn) return
        val copy = state.board.copy()
        scope.launch {
            val hint = withContext(Dispatchers.Default) { LocalChessAi.findHintMove(copy) }
            if (hint != null && _uiState.value.phase == ArenaPhase.PLAYING) {
                _uiState.update {
                    it.copy(
                        hintMove = hint,
                        selectedSquare = hint.from,
                        legalTargets = it.board.generateLegalMovesFrom(hint.from),
                        lunariComment = pickVariedLine(hintLines) { it.replace("{sq}", hint.from.toAlgebraic()) }
                    )
                }
            }
        }
    }

    fun undoMove() {
        if (snapshots.isEmpty()) return
        cancelBackgroundJobs()
        matchSaved = false
        val snap = snapshots.removeLast()
        playerQualities.clear()
        playerQualities.addAll(snap.moveQualities)

        val restoredBoard = snap.board.copy()
        val restoredStatus = restoredBoard.gameStatus()
        _uiState.update {
            it.copy(
                phase = ArenaPhase.PLAYING,
                board = restoredBoard,
                boardVersion = it.boardVersion + 1,
                status = restoredStatus,
                moveHistory = snap.moveHistory,
                lastMove = snap.moveHistory.lastOrNull(),
                selectedSquare = null,
                legalTargets = emptyList(),
                hintMove = null,
                pendingPromotion = null,
                endgameOverlay = null,
                isLunariThinking = false,
                whiteTimeSeconds = snap.playerWhiteSeconds,
                blackTimeSeconds = snap.playerBlackSeconds,
                lunariMood = LunariChessMood.IDLE,
                lunariComment = pickVariedLine(undoLines),
                canUndo = snapshots.isNotEmpty()
            )
        }
        startClockLoop()
    }

    fun resignMatch() {
        val state = _uiState.value
        if (state.phase != ArenaPhase.PLAYING || state.status.isGameOver) return
        cancelBackgroundJobs()
        val status = if (state.playerColor == PieceColor.WHITE) {
            GameStatus.RESIGNED_WHITE
        } else {
            GameStatus.RESIGNED_BLACK
        }
        _uiState.update {
            it.copy(
                showResignConfirm = false,
                isLunariThinking = false,
                status = status,
                lunariMood = LunariChessMood.HAPPY
            )
        }
        finishMatch(status, "Menyerah")
    }

    fun clearStats() {
        val empty = ChessStatsStore.clearHistory(context)
        _uiState.update { it.copy(stats = empty) }
    }

    fun dispose() {
        cancelBackgroundJobs()
    }

    private fun startClockLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (true) {
                delay(1000L)
                val state = _uiState.value
                if (state.phase != ArenaPhase.PLAYING || state.status.isGameOver) break

                val timed = state.timeControlMinutes > 0
                val nextWhite = if (timed && state.board.sideToMove == PieceColor.WHITE) {
                    (state.whiteTimeSeconds - 1).coerceAtLeast(0)
                } else {
                    state.whiteTimeSeconds
                }
                val nextBlack = if (timed && state.board.sideToMove == PieceColor.BLACK) {
                    (state.blackTimeSeconds - 1).coerceAtLeast(0)
                } else {
                    state.blackTimeSeconds
                }

                _uiState.update {
                    it.copy(
                        whiteTimeSeconds = nextWhite,
                        blackTimeSeconds = nextBlack,
                        elapsedSeconds = it.elapsedSeconds + 1
                    )
                }

                if (timed && nextWhite == 0) {
                    finishMatch(GameStatus.TIMEOUT_WHITE, "Waktu habis")
                    break
                } else if (timed && nextBlack == 0) {
                    finishMatch(GameStatus.TIMEOUT_BLACK, "Waktu habis")
                    break
                }
            }
        }
    }

    private fun finishMatch(status: GameStatus, reason: String) {
        if (matchSaved) return
        matchSaved = true
        cancelBackgroundJobs()

        val state = _uiState.value
        val result = when (status) {
            GameStatus.CHECKMATE_WHITE -> if (state.playerColor == PieceColor.WHITE) ChessMatchResult.WIN else ChessMatchResult.LOSS
            GameStatus.CHECKMATE_BLACK -> if (state.playerColor == PieceColor.BLACK) ChessMatchResult.WIN else ChessMatchResult.LOSS
            GameStatus.RESIGNED_WHITE -> if (state.playerColor == PieceColor.WHITE) ChessMatchResult.LOSS else ChessMatchResult.WIN
            GameStatus.RESIGNED_BLACK -> if (state.playerColor == PieceColor.BLACK) ChessMatchResult.LOSS else ChessMatchResult.WIN
            GameStatus.TIMEOUT_WHITE -> if (state.playerColor == PieceColor.WHITE) ChessMatchResult.LOSS else ChessMatchResult.WIN
            GameStatus.TIMEOUT_BLACK -> if (state.playerColor == PieceColor.BLACK) ChessMatchResult.LOSS else ChessMatchResult.WIN
            else -> ChessMatchResult.DRAW
        }

        val bestCount = playerQualities.count { it.isBestMove }
        val mistakeCount = playerQualities.count { it.isMistake }
        val accuracy = if (playerQualities.isEmpty()) {
            when (result) {
                ChessMatchResult.WIN -> 88
                ChessMatchResult.DRAW -> 78
                ChessMatchResult.LOSS -> 65
            }
        } else {
            val avgLoss = playerQualities.map { it.cpLoss }.average()
            (100.0 - (avgLoss / 3.4)).toInt().coerceIn(38, 99)
        }

        val record = ChessMatchRecord(
            id = UUID.randomUUID().toString(),
            timestampMillis = System.currentTimeMillis(),
            difficulty = state.selectedDifficulty,
            playerColor = state.playerColor,
            result = result,
            totalMoves = state.moveHistory.size,
            durationSeconds = state.elapsedSeconds.coerceAtLeast(1),
            accuracyPercent = accuracy,
            bestMoveCount = bestCount,
            mistakeCount = mistakeCount,
            endReason = reason
        )

        val updatedStats = ChessStatsStore.recordMatch(context, record)
        val finalMood = moodForGameOver(status, state.playerColor)
        val finalComment = commentForGameOver(status, state.playerColor)
        val overlay = buildEndgameOverlay(
            board = state.board,
            status = status,
            result = result,
            playerColor = state.playerColor,
            reason = reason,
            lunariQuote = finalComment
        )

        _uiState.update {
            it.copy(
                phase = ArenaPhase.PLAYING,
                status = status,
                isLunariThinking = false,
                lunariMood = finalMood,
                lunariComment = finalComment,
                lastRecord = record,
                endgameOverlay = overlay,
                stats = updatedStats
            )
        }

        // Pause briefly on the board so the player sees the checkmate/defeat animation clearly
        resultTransitionJob?.cancel()
        resultTransitionJob = scope.launch {
            delay(2600L)
            _uiState.update { current ->
                if (current.phase == ArenaPhase.PLAYING && current.endgameOverlay != null) {
                    current.copy(phase = ArenaPhase.RESULT, endgameOverlay = null)
                } else {
                    current
                }
            }
        }
    }

    private fun buildEndgameOverlay(
        board: ChessBoardState,
        status: GameStatus,
        result: ChessMatchResult,
        playerColor: PieceColor,
        reason: String,
        lunariQuote: String
    ): EndgameOverlayState {
        val isCheckmate = status == GameStatus.CHECKMATE_WHITE || status == GameStatus.CHECKMATE_BLACK
        val losingColor = when (result) {
            ChessMatchResult.WIN -> playerColor.opposite()
            ChessMatchResult.LOSS -> playerColor
            ChessMatchResult.DRAW -> null
        }
        val matedKingSquare = losingColor?.let { board.findKing(it) }

        val (title, subtitle) = when (status) {
            GameStatus.CHECKMATE_WHITE, GameStatus.CHECKMATE_BLACK -> {
                if (result == ChessMatchResult.WIN) {
                    "SKAKMAT!" to "Raja Lunari tak bisa kabur • Kamu menang"
                } else {
                    "SKAKMAT!" to "Rajamu terkepung tanpa langkah aman"
                }
            }
            GameStatus.RESIGNED_WHITE, GameStatus.RESIGNED_BLACK -> {
                "MENYERAH" to "Kamu mengakhiri ronde • Lunari menang"
            }
            GameStatus.TIMEOUT_WHITE, GameStatus.TIMEOUT_BLACK -> {
                if (result == ChessMatchResult.WIN) {
                    "WAKTU HABIS" to "Waktu Lunari habis • Kamu menang"
                } else {
                    "WAKTU HABIS" to "Waktumu habis • Lunari menang"
                }
            }
            GameStatus.STALEMATE -> "STALEMATE" to "Tidak ada langkah legal & raja tak diskak"
            GameStatus.DRAW_INSUFFICIENT -> "SERI" to "Bidak tersisa tak cukup untuk skakmat"
            GameStatus.DRAW_FIFTY_MOVE -> "SERI" to "50 langkah tanpa makan bidak atau pion"
            GameStatus.DRAW_REPETITION -> "SERI" to "Posisi papan terulang tiga kali"
            else -> "SELESAI" to reason
        }

        return EndgameOverlayState(
            result = result,
            title = title,
            subtitle = subtitle,
            endReason = reason,
            matedKingSquare = matedKingSquare,
            lunariQuote = lunariQuote,
            isCheckmate = isCheckmate
        )
    }

    private fun shouldComment(moveIndex: Int, minGap: Int = 3): Boolean =
        (moveIndex - lastCommentMoveIndex) >= minGap

    private fun pickVariedLine(pool: List<String>, format: (String) -> String = { it }): String {
        val candidates = pool.filterNot { format(it) == lastCommentText }
        val chosen = format((candidates.ifEmpty { pool }).random())
        lastCommentText = chosen
        return chosen
    }

    private fun moodForGameOver(status: GameStatus, playerColor: PieceColor): LunariChessMood {
        val playerWon = (status == GameStatus.CHECKMATE_WHITE && playerColor == PieceColor.WHITE) ||
            (status == GameStatus.CHECKMATE_BLACK && playerColor == PieceColor.BLACK) ||
            (status == GameStatus.RESIGNED_WHITE && playerColor == PieceColor.BLACK) ||
            (status == GameStatus.RESIGNED_BLACK && playerColor == PieceColor.WHITE) ||
            (status == GameStatus.TIMEOUT_WHITE && playerColor == PieceColor.BLACK) ||
            (status == GameStatus.TIMEOUT_BLACK && playerColor == PieceColor.WHITE)
        val draw = status == GameStatus.STALEMATE ||
            status == GameStatus.DRAW_INSUFFICIENT ||
            status == GameStatus.DRAW_FIFTY_MOVE ||
            status == GameStatus.DRAW_REPETITION
        return when {
            playerWon -> LunariChessMood.DEFEATED
            draw -> LunariChessMood.HAPPY
            else -> LunariChessMood.VICTORY
        }
    }

    private fun commentForGameOver(status: GameStatus, playerColor: PieceColor): String {
        val playerWonCheckmate = (status == GameStatus.CHECKMATE_WHITE && playerColor == PieceColor.WHITE) ||
            (status == GameStatus.CHECKMATE_BLACK && playerColor == PieceColor.BLACK)
        val playerLostCheckmate = (status == GameStatus.CHECKMATE_WHITE && playerColor == PieceColor.BLACK) ||
            (status == GameStatus.CHECKMATE_BLACK && playerColor == PieceColor.WHITE)
        return when {
            playerWonCheckmate -> pickVariedLine(playerWinCheckmateLines)
            playerLostCheckmate -> pickVariedLine(playerLoseCheckmateLines)
            status == GameStatus.RESIGNED_WHITE || status == GameStatus.RESIGNED_BLACK -> pickVariedLine(playerResignLines)
            status == GameStatus.TIMEOUT_WHITE && playerColor == PieceColor.WHITE -> pickVariedLine(playerTimeoutLines)
            status == GameStatus.TIMEOUT_BLACK && playerColor == PieceColor.BLACK -> pickVariedLine(playerTimeoutLines)
            status == GameStatus.TIMEOUT_WHITE || status == GameStatus.TIMEOUT_BLACK -> pickVariedLine(lunariTimeoutWinLines)
            status == GameStatus.STALEMATE -> pickVariedLine(drawStalemateLines)
            else -> pickVariedLine(drawOtherLines)
        }
    }

    private fun endReasonForStatus(status: GameStatus, playerColor: PieceColor): String = when (status) {
        GameStatus.CHECKMATE_WHITE -> if (playerColor == PieceColor.WHITE) "Skakmat olehmu" else "Skakmat oleh Lunari"
        GameStatus.CHECKMATE_BLACK -> if (playerColor == PieceColor.BLACK) "Skakmat olehmu" else "Skakmat oleh Lunari"
        GameStatus.STALEMATE -> "Stalemate"
        GameStatus.DRAW_INSUFFICIENT -> "Bidak tidak cukup"
        GameStatus.DRAW_FIFTY_MOVE -> "Aturan 50 langkah"
        GameStatus.DRAW_REPETITION -> "Pengulangan posisi"
        GameStatus.RESIGNED_WHITE, GameStatus.RESIGNED_BLACK -> "Menyerah"
        GameStatus.TIMEOUT_WHITE, GameStatus.TIMEOUT_BLACK -> "Waktu habis"
        else -> "Selesai"
    }

    private fun cancelBackgroundJobs() {
        aiJob?.cancel()
        aiJob = null
        timerJob?.cancel()
        timerJob = null
        resultTransitionJob?.cancel()
        resultTransitionJob = null
    }

    companion object {
        internal val openingWhiteLines = listOf(
            "Semoga beruntung! Langkah pertamamu?",
            "Papan sudah siap. Yuk, mulai duluan!",
            "Laut tenang sebelum duel dimulai. Silakan!",
            "Hmm, pembukaan apa yang bakal kamu pakai hari ini?"
        )
        internal val openingBlackLines = listOf(
            "Aku jalan dulu ya. Siap?",
            "Biar aku yang buka permainannya!",
            "Satu langkah pembuka dari lautan biru~",
            "Tarik napas, aku mulai duluan ya!"
        )
        internal val thinkingLines = listOf(
            "Aku perlu memikirkan ini sebentar.",
            "Tunggu ya, siripku lagi menghitung kemungkinan...",
            "Hmm, posisi ini agak rumit nih.",
            "Sebentar, aku cari balasan paling aman dulu.",
            "Menarik... aku sedang baca beberapa langkah ke depan."
        )
        internal val playerGoodMoveLines = listOf(
            "Hmm, langkah yang menarik!",
            "Strategi yang rapi, aku mulai waspada!",
            "Wah, tajam juga taktikmu!",
            "Oke, itu langkah yang bikin aku mikir dua kali.",
            "Bagus sekali! Papan jadi makin hidup."
        )
        internal val playerCaptureLines = listOf(
            "Wah, kamu berhasil mengecohkanku!",
            "Aduh, bidakku kena tangkap!",
            "Hei, pelan-pelan dong ngambil bidaknya~",
            "Oke, poin bagus buatmu!",
            "Waduh, aku kecolongan satu bidak!"
        )
        internal val playerCheckLines = listOf(
            "Wah, skak! Kamu tajam sekali!",
            "Eits, rajaku terancam nih!",
            "Skak! Hampir saja aku lupa melindunginya.",
            "Aduh, seranganmu langsung ke raja!",
            "Tegang! Aku harus selamatkan raja dulu."
        )
        internal val lunariCaptureLines = listOf(
            "Aku ambil bidak itu ya!",
            "Bidak ini kelihatannya sendirian, aku amankan~",
            "Ups, satu bidak masuk kantongku!",
            "Maaf ya, aku harus makan bidak itu.",
            "Satu langkah lebih unggul!"
        )
        internal val lunariCheckLines = listOf(
            "Skak! Hati-hati dengan rajamu!",
            "Waspada, rajamu dalam jangkauanku!",
            "Skak! Kira-kira mau lari ke mana?",
            "Ups, kena skak nih!",
            "Ayo amankan rajamu dulu~"
        )
        internal val undoLines = listOf(
            "Oke, kita mundurkan langkahnya!",
            "Siap, aku anggap langkah tadi nggak jadi ya.",
            "Santai, coba strategi baru dari sini!",
            "Mundur selangkah biar lebih mantap."
        )
        internal val hintLines = listOf(
            "Coba perhatikan bidak di {sq}!",
            "Hmm, menurutku bidak di {sq} punya peluang bagus.",
            "Bisikan kecil: lirik kotak {sq} deh!",
            "Kalau aku jadi kamu, aku cek {sq} dulu."
        )
        internal val playerWinCheckmateLines = listOf(
            "Skakmat! Hebat banget, kamu berhasil mengalahkanku!",
            "Waaah, rajaku terkunci! Aku akui kekalahanku kali ini.",
            "Luar biasa! Taktikmu rapi sampai akhir. Tanding lagi?",
            "Aku terkejut... kamu menang telak! Mau naik level?",
            "Keren! Ombakmu terlalu kuat buatku hari ini."
        )
        internal val playerLoseCheckmateLines = listOf(
            "Skakmat! Pertandingan yang seru, satu ronde lagi?",
            "Yes, strategiku berhasil! Tapi permainanmu tadi asyik lho.",
            "Hampir saja kamu membalikkan keadaan! Coba lagi yuk?",
            "Rajamu tersudut rapi. Tenang, tiap duel bikin makin jago!",
            "Hehe, mahkotaku masih aman kali ini. Balas dendam?"
        )
        internal val playerResignLines = listOf(
            "Istirahat dulu ya? Kapan pun mau main lagi, aku tunggu!",
            "Nggak apa-apa menyerah untuk belajar strategi baru.",
            "Pertandingan yang menyenangkan! Mau langsung rematch?",
            "Oke, aku catat ronde ini. Nanti kita coba lagi ya!"
        )
        internal val playerTimeoutLines = listOf(
            "Yah, waktumu habis duluan! Main lagi dengan timer lebih santai?",
            "Waktunya keburu habis nih, padahal seru banget!",
            "Coba pilih timer 15 menit atau mode bebas kalau mau lebih tenang.",
            "Waktu tak menunggu ombak... ronde berikutnya pasti lebih pas!"
        )
        internal val lunariTimeoutWinLines = listOf(
            "Aduh, waktuku habis duluan! Selamat atas kemenanganmu!",
            "Aku terlalu lama melamun... kamu menang!"
        )
        internal val drawStalemateLines = listOf(
            "Stalemate! Rajanya aman, tapi nggak ada langkah tersisa.",
            "Seri karena stalemate! Unik banget akhir pertandingannya.",
            "Wah, seimbang sampai tak ada yang bisa gerak!",
            "Stalemate! Kita sama-sama keras kepala bertahan."
        )
        internal val drawOtherLines = listOf(
            "Seri yang seru! Kemampuan kita seimbang.",
            "Tak ada pemenang hari ini. Mau pecah rekor di ronde baru?",
            "Duel imbang! Lautan kembali tenang.",
            "Sama kuat! Satu ronde penentuan?"
        )
    }
}
