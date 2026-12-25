package com.example.chess

import com.example.ai.LunariAnimationState

enum class PieceColor {
    WHITE,
    BLACK;

    fun opposite(): PieceColor = if (this == WHITE) BLACK else WHITE
}

enum class PieceType(val symbol: String, val value: Int) {
    PAWN("", 100),
    KNIGHT("N", 320),
    BISHOP("B", 330),
    ROOK("R", 500),
    QUEEN("Q", 900),
    KING("K", 20000)
}

data class ChessPiece(
    val type: PieceType,
    val color: PieceColor
)

data class ChessSquare(
    val row: Int,
    val col: Int
) {
    val isValid: Boolean get() = row in 0..7 && col in 0..7

    fun toAlgebraic(): String {
        val file = ('a' + col)
        val rank = 8 - row
        return "$file$rank"
    }

    companion object {
        fun fromAlgebraic(sq: String): ChessSquare? {
            if (sq.length != 2) return null
            val col = sq[0] - 'a'
            val rank = sq[1].digitToIntOrNull() ?: return null
            val row = 8 - rank
            return ChessSquare(row, col).takeIf { it.isValid }
        }
    }
}

data class ChessMove(
    val from: ChessSquare,
    val to: ChessSquare,
    val promotion: PieceType? = null,
    val isCapture: Boolean = false,
    val isCastleKingSide: Boolean = false,
    val isCastleQueenSide: Boolean = false,
    val isEnPassant: Boolean = false,
    val san: String = ""
) {
    fun uci(): String = buildString {
        append(from.toAlgebraic())
        append(to.toAlgebraic())
        if (promotion != null) {
            append(
                when (promotion) {
                    PieceType.QUEEN -> 'q'
                    PieceType.ROOK -> 'r'
                    PieceType.BISHOP -> 'b'
                    PieceType.KNIGHT -> 'n'
                    else -> 'q'
                }
            )
        }
    }
}

enum class ChessDifficulty(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val badgeIcon: PieceType,
    val searchDepth: Int
) {
    BEGINNER(
        id = "beginner",
        displayName = "Beginner",
        subtitle = "Gentle Mind",
        badgeIcon = PieceType.PAWN,
        searchDepth = 1
    ),
    EASY(
        id = "easy",
        displayName = "Easy",
        subtitle = "Curious Mind",
        badgeIcon = PieceType.KNIGHT,
        searchDepth = 1
    ),
    MEDIUM(
        id = "medium",
        displayName = "Medium",
        subtitle = "Strategic Mind",
        badgeIcon = PieceType.ROOK,
        searchDepth = 2
    ),
    EXPERT(
        id = "expert",
        displayName = "Expert",
        subtitle = "Master Mind",
        badgeIcon = PieceType.KING,
        searchDepth = 3
    );

    companion object {
        fun fromId(id: String): ChessDifficulty =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MEDIUM
    }
}

enum class GameStatus {
    IN_PROGRESS,
    CHECK,
    CHECKMATE_WHITE,
    CHECKMATE_BLACK,
    STALEMATE,
    DRAW_INSUFFICIENT,
    DRAW_FIFTY_MOVE,
    DRAW_REPETITION,
    RESIGNED_WHITE,
    RESIGNED_BLACK,
    TIMEOUT_WHITE,
    TIMEOUT_BLACK;

    val isGameOver: Boolean
        get() = this != IN_PROGRESS && this != CHECK
}

enum class ChessColorChoice(val label: String) {
    WHITE("Putih"),
    RANDOM("Acak"),
    BLACK("Hitam")
}

enum class ChessMatchResult(val label: String) {
    WIN("Menang"),
    LOSS("Kalah"),
    DRAW("Seri")
}

enum class LunariChessMood {
    IDLE,
    THINKING,
    HAPPY,
    SURPRISED,
    DEFEATED,
    VICTORY;

    fun toMascotState(): LunariAnimationState = when (this) {
        IDLE -> LunariAnimationState.IDLE
        THINKING -> LunariAnimationState.THINKING
        HAPPY -> LunariAnimationState.HAPPY
        SURPRISED -> LunariAnimationState.SURPRISED
        DEFEATED -> LunariAnimationState.SAD
        VICTORY -> LunariAnimationState.EXCITED
    }
}

data class ChessMatchRecord(
    val id: String,
    val timestampMillis: Long,
    val difficulty: ChessDifficulty,
    val playerColor: PieceColor,
    val result: ChessMatchResult,
    val totalMoves: Int,
    val durationSeconds: Int,
    val accuracyPercent: Int,
    val bestMoveCount: Int,
    val mistakeCount: Int,
    val endReason: String
)

data class ChessStatsSummary(
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val totalGames: Int = 0,
    val recentMatches: List<ChessMatchRecord> = emptyList()
)

data class ChessMoveQuality(
    val isBestMove: Boolean,
    val isMistake: Boolean,
    val cpLoss: Int
)

data class MoveHistoryPair(
    val moveNumber: Int,
    val whiteSan: String,
    val blackSan: String?
)
