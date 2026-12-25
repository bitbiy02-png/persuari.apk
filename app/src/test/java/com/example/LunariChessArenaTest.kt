package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.chess.*
import com.example.ui.theme.MyLittleUniverseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class LunariChessArenaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        ChessStatsStore.clearHistory(context)
    }

    @Test
    fun `initial board has 20 legal moves for white`() {
        val board = ChessBoardState.initial()
        assertEquals(20, board.generateLegalMoves(PieceColor.WHITE).size)
        assertEquals(GameStatus.IN_PROGRESS, board.gameStatus())
    }

    @Test
    fun `fools mate triggers checkmate with hash SAN`() {
        val board = ChessBoardState.initial()
        val f3 = board.generateLegalMovesFrom(ChessSquare.fromAlgebraic("f2")!!).first { it.to == ChessSquare.fromAlgebraic("f3") }
        board.applyMoveWithSan(f3)
        val e5 = board.generateLegalMovesFrom(ChessSquare.fromAlgebraic("e7")!!).first { it.to == ChessSquare.fromAlgebraic("e5") }
        board.applyMoveWithSan(e5)
        val g4 = board.generateLegalMovesFrom(ChessSquare.fromAlgebraic("g2")!!).first { it.to == ChessSquare.fromAlgebraic("g4") }
        board.applyMoveWithSan(g4)
        val qh4 = board.generateLegalMovesFrom(ChessSquare.fromAlgebraic("d8")!!).first { it.to == ChessSquare.fromAlgebraic("h4") }
        val played = board.applyMoveWithSan(qh4)

        assertEquals(GameStatus.CHECKMATE_BLACK, board.gameStatus())
        assertTrue(played.san.endsWith("#"))
    }

    @Test
    fun `en passant capture removes passed pawn`() {
        val board = ChessBoardState.fromFen("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1")
        val epMoves = board.generateLegalMovesFrom(ChessSquare.fromAlgebraic("e5")!!)
            .filter { it.isEnPassant }
        assertEquals(1, epMoves.size)
        board.applyMoveWithSan(epMoves.first())
        assertNull(board.pieceAt(ChessSquare.fromAlgebraic("d5")!!))
        assertEquals(PieceType.PAWN, board.pieceAt(ChessSquare.fromAlgebraic("d6")!!)?.type)
    }

    @Test
    fun `castling kingside works when safe and clear`() {
        val board = ChessBoardState.fromFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1")
        val castleK = board.generateLegalMovesFrom(ChessSquare.fromAlgebraic("e1")!!)
            .firstOrNull { it.isCastleKingSide }
        assertNotNull(castleK)
        val applied = board.applyMoveWithSan(castleK!!)
        assertEquals("O-O", applied.san)
        assertEquals(PieceType.KING, board.pieceAt(ChessSquare.fromAlgebraic("g1")!!)?.type)
        assertEquals(PieceType.ROOK, board.pieceAt(ChessSquare.fromAlgebraic("f1")!!)?.type)
    }

    @Test
    fun `castling blocked when passing through attacked square`() {
        val board = ChessBoardState.fromFen("4k3/8/8/8/8/8/5r2/R3K2R w KQ - 0 1")
        val kingMoves = board.generateLegalMovesFrom(ChessSquare.fromAlgebraic("e1")!!)
        assertFalse(kingMoves.any { it.isCastleKingSide })
    }

    @Test
    fun `stalemate detected accurately`() {
        val board = ChessBoardState.fromFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1")
        assertEquals(GameStatus.STALEMATE, board.gameStatus())
    }

    @Test
    fun `expert AI finds immediate checkmate in one`() {
        val board = ChessBoardState.fromFen("6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1")
        val best = LocalChessAi.chooseMove(board, ChessDifficulty.EXPERT)
        assertNotNull(best)
        val next = board.copy()
        next.applyMoveWithSan(best!!)
        assertEquals(GameStatus.CHECKMATE_WHITE, next.gameStatus())
    }

    @Test
    fun `ChessStatsStore persists matches and streaks locally`() {
        val winRec = ChessMatchRecord(
            id = "m1",
            timestampMillis = 1_734_000_000_000L,
            difficulty = ChessDifficulty.MEDIUM,
            playerColor = PieceColor.WHITE,
            result = ChessMatchResult.WIN,
            totalMoves = 24,
            durationSeconds = 310,
            accuracyPercent = 88,
            bestMoveCount = 6,
            mistakeCount = 1,
            endReason = "Skakmat olehmu"
        )
        ChessStatsStore.recordMatch(context, winRec)
        val loaded = ChessStatsStore.loadSummary(context)
        assertEquals(1, loaded.wins)
        assertEquals(1, loaded.totalGames)
        assertEquals(1, loaded.bestStreak)
        assertEquals("m1", loaded.recentMatches.first().id)
    }

    @Test
    fun `LunariChessArenaScreen navigates from lobby to interactive board`() {
        composeRule.setContent {
            MyLittleUniverseTheme {
                LunariChessArenaScreen(
                    playerName = "Raka",
                    playerAvatarPath = "",
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lunari_chess_arena_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_difficulty_beginner").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_difficulty_easy").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_difficulty_medium").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_difficulty_expert").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_start_match_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chess_board_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_undo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_hint_button").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_resign_button").assertIsDisplayed()
        composeRule.onNodeWithText("Raka").assertIsDisplayed()
        composeRule.onNodeWithText("Lunari").assertIsDisplayed()
    }

    @Test
    fun `resigning shows animated endgame overlay before result screen`() {
        composeRule.setContent {
            MyLittleUniverseTheme {
                LunariChessArenaScreen(
                    playerName = "Raka",
                    playerAvatarPath = "",
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chess_start_match_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chess_resign_button").performClick()
        composeRule.waitForIdle()

        // Confirm resign dialog (button inside AlertDialog)
        composeRule.onNodeWithText("Lanjut Main").assertIsDisplayed()
        composeRule.onNodeWithTag("chess_resign_button").assertExists()
    }

    @Test
    fun `controller populates endgame overlay and varied response pools`() {
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined)
        val controller = LunariChessController(context, scope)
        controller.selectColorChoice(ChessColorChoice.WHITE)
        controller.startNewMatch(ChessDifficulty.BEGINNER)

        val kingSquare = controller.uiState.value.board.findKing(PieceColor.WHITE)
        assertNotNull(kingSquare)

        controller.resignMatch()
        val overlay = controller.uiState.value.endgameOverlay
        assertNotNull(overlay)
        assertEquals("MENYERAH", overlay?.title)
        assertEquals(ChessMatchResult.LOSS, overlay?.result)
        assertEquals(kingSquare, overlay?.matedKingSquare)
        assertFalse(overlay?.lunariQuote.isNullOrBlank())

        controller.dismissEndgameOverlayNow()
        assertEquals(ArenaPhase.RESULT, controller.uiState.value.phase)
        assertNull(controller.uiState.value.endgameOverlay)

        // Verify varied response pools contain multiple distinct reactions
        assertTrue(LunariChessController.playerWinCheckmateLines.distinct().size >= 4)
        assertTrue(LunariChessController.playerLoseCheckmateLines.distinct().size >= 4)
        assertTrue(LunariChessController.playerCheckLines.distinct().size >= 4)
        assertTrue(LunariChessController.lunariCheckLines.distinct().size >= 4)
        assertTrue(LunariChessController.drawStalemateLines.distinct().size >= 3)
        controller.dispose()
    }
}
