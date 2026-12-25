package com.example.chess

import kotlin.math.abs
import kotlin.random.Random

/**
 * Pure-Kotlin local chess board state with full official rule support:
 * legal move validation, check, checkmate, stalemate, castling, en passant,
 * pawn promotion, 50-move rule, insufficient material, threefold repetition,
 * SAN notation, and snapshot cloning for undo/AI search.
 */
class ChessBoardState private constructor(
    private val squares: Array<ChessPiece?>,
    var sideToMove: PieceColor,
    var whiteCanCastleKing: Boolean,
    var whiteCanCastleQueen: Boolean,
    var blackCanCastleKing: Boolean,
    var blackCanCastleQueen: Boolean,
    var enPassantTarget: ChessSquare?,
    var halfMoveClock: Int,
    var fullMoveNumber: Int,
    private val positionCounts: MutableMap<String, Int>
) {
    fun pieceAt(row: Int, col: Int): ChessPiece? =
        if (row in 0..7 && col in 0..7) squares[row * 8 + col] else null

    fun pieceAt(sq: ChessSquare): ChessPiece? = pieceAt(sq.row, sq.col)

    fun copy(): ChessBoardState = ChessBoardState(
        squares = squares.copyOf(),
        sideToMove = sideToMove,
        whiteCanCastleKing = whiteCanCastleKing,
        whiteCanCastleQueen = whiteCanCastleQueen,
        blackCanCastleKing = blackCanCastleKing,
        blackCanCastleQueen = blackCanCastleQueen,
        enPassantTarget = enPassantTarget,
        halfMoveClock = halfMoveClock,
        fullMoveNumber = fullMoveNumber,
        positionCounts = HashMap(positionCounts)
    )

    fun positionKey(): String {
        val sb = StringBuilder(80)
        for (i in 0 until 64) {
            val p = squares[i]
            if (p == null) {
                sb.append('.')
            } else {
                val ch = when (p.type) {
                    PieceType.PAWN -> 'p'
                    PieceType.KNIGHT -> 'n'
                    PieceType.BISHOP -> 'b'
                    PieceType.ROOK -> 'r'
                    PieceType.QUEEN -> 'q'
                    PieceType.KING -> 'k'
                }
                sb.append(if (p.color == PieceColor.WHITE) ch.uppercaseChar() else ch)
            }
        }
        sb.append('|').append(if (sideToMove == PieceColor.WHITE) 'w' else 'b')
        sb.append('|')
        if (whiteCanCastleKing) sb.append('K')
        if (whiteCanCastleQueen) sb.append('Q')
        if (blackCanCastleKing) sb.append('k')
        if (blackCanCastleQueen) sb.append('q')
        sb.append('|')
        sb.append(enPassantTarget?.toAlgebraic() ?: "-")
        return sb.toString()
    }

    fun findKing(color: PieceColor): ChessSquare? {
        for (r in 0..7) {
            for (c in 0..7) {
                val p = squares[r * 8 + c]
                if (p != null && p.color == color && p.type == PieceType.KING) {
                    return ChessSquare(r, c)
                }
            }
        }
        return null
    }

    fun isSquareAttacked(target: ChessSquare, byColor: PieceColor): Boolean {
        val tr = target.row
        val tc = target.col

        // Pawn attacks
        val pawnRow = if (byColor == PieceColor.WHITE) tr + 1 else tr - 1
        if (pawnRow in 0..7) {
            for (dc in intArrayOf(-1, 1)) {
                val pc = tc + dc
                if (pc in 0..7) {
                    val p = pieceAt(pawnRow, pc)
                    if (p != null && p.color == byColor && p.type == PieceType.PAWN) return true
                }
            }
        }

        // Knight attacks
        for (d in KNIGHT_OFFSETS) {
            val r = tr + d[0]
            val c = tc + d[1]
            if (r in 0..7 && c in 0..7) {
                val p = pieceAt(r, c)
                if (p != null && p.color == byColor && p.type == PieceType.KNIGHT) return true
            }
        }

        // King attacks
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val r = tr + dr
                val c = tc + dc
                if (r in 0..7 && c in 0..7) {
                    val p = pieceAt(r, c)
                    if (p != null && p.color == byColor && p.type == PieceType.KING) return true
                }
            }
        }

        // Bishop / Queen diagonals
        for (d in BISHOP_DIRS) {
            var r = tr + d[0]
            var c = tc + d[1]
            while (r in 0..7 && c in 0..7) {
                val p = pieceAt(r, c)
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                r += d[0]
                c += d[1]
            }
        }

        // Rook / Queen orthogonals
        for (d in ROOK_DIRS) {
            var r = tr + d[0]
            var c = tc + d[1]
            while (r in 0..7 && c in 0..7) {
                val p = pieceAt(r, c)
                if (p != null) {
                    if (p.color == byColor && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                        return true
                    }
                    break
                }
                r += d[0]
                c += d[1]
            }
        }

        return false
    }

    fun isInCheck(color: PieceColor): Boolean {
        val kingSq = findKing(color) ?: return false
        return isSquareAttacked(kingSq, color.opposite())
    }

    fun generateLegalMoves(color: PieceColor = sideToMove): List<ChessMove> {
        val pseudo = generatePseudoLegalMoves(color)
        val legal = ArrayList<ChessMove>(pseudo.size)
        for (move in pseudo) {
            val next = copy()
            next.applyMoveUnchecked(move)
            if (!next.isInCheck(color)) {
                legal.add(move)
            }
        }
        return legal
    }

    fun generateLegalMovesFrom(from: ChessSquare): List<ChessMove> {
        val p = pieceAt(from) ?: return emptyList()
        if (p.color != sideToMove) return emptyList()
        return generateLegalMoves(sideToMove).filter { it.from == from }
    }

    fun applyMoveWithSan(move: ChessMove): ChessMove {
        val moving = pieceAt(move.from)
        val allLegal = generateLegalMoves(sideToMove)
        val ambiguous = if (moving != null && moving.type != PieceType.PAWN && moving.type != PieceType.KING) {
            allLegal.filter {
                it.to == move.to && it.from != move.from && pieceAt(it.from)?.type == moving.type
            }
        } else {
            emptyList()
        }

        val baseSan = when {
            move.isCastleKingSide -> "O-O"
            move.isCastleQueenSide -> "O-O-O"
            moving == null -> move.uci()
            moving.type == PieceType.PAWN -> buildString {
                if (move.isCapture) {
                    append('a' + move.from.col)
                    append('x')
                }
                append(move.to.toAlgebraic())
                if (move.promotion != null) {
                    append('=').append(move.promotion.symbol)
                }
            }
            else -> buildString {
                append(moving.type.symbol)
                if (ambiguous.isNotEmpty()) {
                    val sameFile = ambiguous.any { it.from.col == move.from.col }
                    val sameRank = ambiguous.any { it.from.row == move.from.row }
                    if (!sameFile) {
                        append('a' + move.from.col)
                    } else if (!sameRank) {
                        append(8 - move.from.row)
                    } else {
                        append(move.from.toAlgebraic())
                    }
                }
                if (move.isCapture) append('x')
                append(move.to.toAlgebraic())
            }
        }

        applyMoveUnchecked(move)
        val status = gameStatus()
        val suffix = when (status) {
            GameStatus.CHECKMATE_WHITE, GameStatus.CHECKMATE_BLACK -> "#"
            GameStatus.CHECK -> "+"
            else -> ""
        }
        return move.copy(san = baseSan + suffix)
    }

    internal fun applyMoveUnchecked(move: ChessMove) {
        val fromIdx = move.from.row * 8 + move.from.col
        val toIdx = move.to.row * 8 + move.to.col
        val moving = squares[fromIdx] ?: return
        val captured = squares[toIdx]

        // Reset en passant square before updating
        enPassantTarget = null

        // Handle en passant capture
        if (move.isEnPassant) {
            val capturedRow = if (moving.color == PieceColor.WHITE) move.to.row + 1 else move.to.row - 1
            squares[capturedRow * 8 + move.to.col] = null
        }

        // Move piece (or promote)
        squares[fromIdx] = null
        squares[toIdx] = if (move.promotion != null) {
            ChessPiece(move.promotion, moving.color)
        } else {
            moving
        }

        // Handle castling rook move
        if (move.isCastleKingSide) {
            val row = move.from.row
            squares[row * 8 + 5] = squares[row * 8 + 7]
            squares[row * 8 + 7] = null
        } else if (move.isCastleQueenSide) {
            val row = move.from.row
            squares[row * 8 + 3] = squares[row * 8 + 0]
            squares[row * 8 + 0] = null
        }

        // Double pawn push sets en passant target
        if (moving.type == PieceType.PAWN && abs(move.to.row - move.from.row) == 2) {
            val midRow = (move.from.row + move.to.row) / 2
            enPassantTarget = ChessSquare(midRow, move.from.col)
        }

        // Update castling rights
        if (moving.type == PieceType.KING) {
            if (moving.color == PieceColor.WHITE) {
                whiteCanCastleKing = false
                whiteCanCastleQueen = false
            } else {
                blackCanCastleKing = false
                blackCanCastleQueen = false
            }
        }
        updateRookCastlingRight(move.from)
        updateRookCastlingRight(move.to)

        // Clocks
        if (moving.type == PieceType.PAWN || captured != null || move.isEnPassant) {
            halfMoveClock = 0
        } else {
            halfMoveClock += 1
        }
        if (sideToMove == PieceColor.BLACK) {
            fullMoveNumber += 1
        }

        sideToMove = sideToMove.opposite()
        val key = positionKey()
        positionCounts[key] = (positionCounts[key] ?: 0) + 1
    }

    private fun updateRookCastlingRight(sq: ChessSquare) {
        when {
            sq.row == 7 && sq.col == 7 -> whiteCanCastleKing = false
            sq.row == 7 && sq.col == 0 -> whiteCanCastleQueen = false
            sq.row == 0 && sq.col == 7 -> blackCanCastleKing = false
            sq.row == 0 && sq.col == 0 -> blackCanCastleQueen = false
        }
    }

    fun gameStatus(): GameStatus {
        val legalMoves = generateLegalMoves(sideToMove)
        val inCheck = isInCheck(sideToMove)
        if (legalMoves.isEmpty()) {
            return if (inCheck) {
                if (sideToMove == PieceColor.WHITE) GameStatus.CHECKMATE_BLACK else GameStatus.CHECKMATE_WHITE
            } else {
                GameStatus.STALEMATE
            }
        }
        if (halfMoveClock >= 100) return GameStatus.DRAW_FIFTY_MOVE
        if (isInsufficientMaterial()) return GameStatus.DRAW_INSUFFICIENT
        val key = positionKey()
        if ((positionCounts[key] ?: 0) >= 3) return GameStatus.DRAW_REPETITION
        return if (inCheck) GameStatus.CHECK else GameStatus.IN_PROGRESS
    }

    fun isInsufficientMaterial(): Boolean {
        val minors = mutableListOf<Pair<ChessPiece, ChessSquare>>()
        for (r in 0..7) {
            for (c in 0..7) {
                val p = pieceAt(r, c) ?: continue
                when (p.type) {
                    PieceType.PAWN, PieceType.ROOK, PieceType.QUEEN -> return false
                    PieceType.KNIGHT, PieceType.BISHOP -> minors.add(p to ChessSquare(r, c))
                    PieceType.KING -> Unit
                }
            }
        }
        if (minors.isEmpty()) return true
        if (minors.size == 1) return true
        if (minors.size == 2 &&
            minors[0].first.type == PieceType.BISHOP &&
            minors[1].first.type == PieceType.BISHOP
        ) {
            val s1 = (minors[0].second.row + minors[0].second.col) % 2
            val s2 = (minors[1].second.row + minors[1].second.col) % 2
            return s1 == s2
        }
        return false
    }

    internal fun evaluateRaw(perspective: PieceColor): Int {
        var whiteScore = 0
        var blackScore = 0
        var nonPawnMaterial = 0

        for (i in 0 until 64) {
            val p = squares[i] ?: continue
            if (p.type != PieceType.PAWN && p.type != PieceType.KING) {
                nonPawnMaterial += p.type.value
            }
        }
        val isEndgame = nonPawnMaterial <= 2600

        for (r in 0..7) {
            for (c in 0..7) {
                val p = squares[r * 8 + c] ?: continue
                val tableRow = if (p.color == PieceColor.WHITE) r else 7 - r
                val idx = tableRow * 8 + c
                val pst = when (p.type) {
                    PieceType.PAWN -> PAWN_PST[idx]
                    PieceType.KNIGHT -> KNIGHT_PST[idx]
                    PieceType.BISHOP -> BISHOP_PST[idx]
                    PieceType.ROOK -> ROOK_PST[idx]
                    PieceType.QUEEN -> QUEEN_PST[idx]
                    PieceType.KING -> if (isEndgame) KING_ENDGAME_PST[idx] else KING_MIDGAME_PST[idx]
                }
                val total = p.type.value + pst
                if (p.color == PieceColor.WHITE) whiteScore += total else blackScore += total
            }
        }

        val diff = whiteScore - blackScore
        return if (perspective == PieceColor.WHITE) diff else -diff
    }

    private fun generatePseudoLegalMoves(color: PieceColor): List<ChessMove> {
        val moves = ArrayList<ChessMove>(40)
        for (r in 0..7) {
            for (c in 0..7) {
                val piece = pieceAt(r, c) ?: continue
                if (piece.color != color) continue
                val from = ChessSquare(r, c)
                when (piece.type) {
                    PieceType.PAWN -> addPawnMoves(from, color, moves)
                    PieceType.KNIGHT -> addJumpMoves(from, color, KNIGHT_OFFSETS, moves)
                    PieceType.BISHOP -> addSlidingMoves(from, color, BISHOP_DIRS, moves)
                    PieceType.ROOK -> addSlidingMoves(from, color, ROOK_DIRS, moves)
                    PieceType.QUEEN -> {
                        addSlidingMoves(from, color, BISHOP_DIRS, moves)
                        addSlidingMoves(from, color, ROOK_DIRS, moves)
                    }
                    PieceType.KING -> addKingMoves(from, color, moves)
                }
            }
        }
        return moves
    }

    private fun addPawnMoves(from: ChessSquare, color: PieceColor, out: MutableList<ChessMove>) {
        val dir = if (color == PieceColor.WHITE) -1 else 1
        val startRow = if (color == PieceColor.WHITE) 6 else 1
        val promoRow = if (color == PieceColor.WHITE) 0 else 7

        val oneRow = from.row + dir
        if (oneRow in 0..7 && pieceAt(oneRow, from.col) == null) {
            val to = ChessSquare(oneRow, from.col)
            if (oneRow == promoRow) {
                for (promo in PROMOTION_TYPES) {
                    out.add(ChessMove(from, to, promotion = promo))
                }
            } else {
                out.add(ChessMove(from, to))
                val twoRow = from.row + dir * 2
                if (from.row == startRow && pieceAt(twoRow, from.col) == null) {
                    out.add(ChessMove(from, ChessSquare(twoRow, from.col)))
                }
            }
        }

        // Captures + En Passant
        for (dc in intArrayOf(-1, 1)) {
            val tc = from.col + dc
            if (oneRow !in 0..7 || tc !in 0..7) continue
            val to = ChessSquare(oneRow, tc)
            val target = pieceAt(to)
            if (target != null && target.color != color) {
                if (oneRow == promoRow) {
                    for (promo in PROMOTION_TYPES) {
                        out.add(ChessMove(from, to, promotion = promo, isCapture = true))
                    }
                } else {
                    out.add(ChessMove(from, to, isCapture = true))
                }
            } else if (enPassantTarget == to) {
                out.add(ChessMove(from, to, isCapture = true, isEnPassant = true))
            }
        }
    }

    private fun addJumpMoves(
        from: ChessSquare,
        color: PieceColor,
        offsets: Array<IntArray>,
        out: MutableList<ChessMove>
    ) {
        for (d in offsets) {
            val nr = from.row + d[0]
            val nc = from.col + d[1]
            if (nr !in 0..7 || nc !in 0..7) continue
            val target = pieceAt(nr, nc)
            if (target == null) {
                out.add(ChessMove(from, ChessSquare(nr, nc)))
            } else if (target.color != color) {
                out.add(ChessMove(from, ChessSquare(nr, nc), isCapture = true))
            }
        }
    }

    private fun addSlidingMoves(
        from: ChessSquare,
        color: PieceColor,
        dirs: Array<IntArray>,
        out: MutableList<ChessMove>
    ) {
        for (d in dirs) {
            var nr = from.row + d[0]
            var nc = from.col + d[1]
            while (nr in 0..7 && nc in 0..7) {
                val target = pieceAt(nr, nc)
                if (target == null) {
                    out.add(ChessMove(from, ChessSquare(nr, nc)))
                } else {
                    if (target.color != color) {
                        out.add(ChessMove(from, ChessSquare(nr, nc), isCapture = true))
                    }
                    break
                }
                nr += d[0]
                nc += d[1]
            }
        }
    }

    private fun addKingMoves(from: ChessSquare, color: PieceColor, out: MutableList<ChessMove>) {
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = from.row + dr
                val nc = from.col + dc
                if (nr !in 0..7 || nc !in 0..7) continue
                val target = pieceAt(nr, nc)
                if (target == null) {
                    out.add(ChessMove(from, ChessSquare(nr, nc)))
                } else if (target.color != color) {
                    out.add(ChessMove(from, ChessSquare(nr, nc), isCapture = true))
                }
            }
        }

        // Castling
        val opp = color.opposite()
        val homeRow = if (color == PieceColor.WHITE) 7 else 0
        if (from.row == homeRow && from.col == 4 && !isSquareAttacked(from, opp)) {
            val canK = if (color == PieceColor.WHITE) whiteCanCastleKing else blackCanCastleKing
            val canQ = if (color == PieceColor.WHITE) whiteCanCastleQueen else blackCanCastleQueen

            if (canK &&
                pieceAt(homeRow, 5) == null &&
                pieceAt(homeRow, 6) == null &&
                pieceAt(homeRow, 7)?.let { it.color == color && it.type == PieceType.ROOK } == true &&
                !isSquareAttacked(ChessSquare(homeRow, 5), opp) &&
                !isSquareAttacked(ChessSquare(homeRow, 6), opp)
            ) {
                out.add(ChessMove(from, ChessSquare(homeRow, 6), isCastleKingSide = true))
            }

            if (canQ &&
                pieceAt(homeRow, 3) == null &&
                pieceAt(homeRow, 2) == null &&
                pieceAt(homeRow, 1) == null &&
                pieceAt(homeRow, 0)?.let { it.color == color && it.type == PieceType.ROOK } == true &&
                !isSquareAttacked(ChessSquare(homeRow, 3), opp) &&
                !isSquareAttacked(ChessSquare(homeRow, 2), opp)
            ) {
                out.add(ChessMove(from, ChessSquare(homeRow, 2), isCastleQueenSide = true))
            }
        }
    }

    companion object {
        val PROMOTION_TYPES = listOf(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)

        private val KNIGHT_OFFSETS = arrayOf(
            intArrayOf(-2, -1), intArrayOf(-2, 1),
            intArrayOf(-1, -2), intArrayOf(-1, 2),
            intArrayOf(1, -2), intArrayOf(1, 2),
            intArrayOf(2, -1), intArrayOf(2, 1)
        )
        private val BISHOP_DIRS = arrayOf(
            intArrayOf(-1, -1), intArrayOf(-1, 1),
            intArrayOf(1, -1), intArrayOf(1, 1)
        )
        private val ROOK_DIRS = arrayOf(
            intArrayOf(-1, 0), intArrayOf(1, 0),
            intArrayOf(0, -1), intArrayOf(0, 1)
        )

        private val PAWN_PST = intArrayOf(
            0, 0, 0, 0, 0, 0, 0, 0,
            50, 50, 50, 50, 50, 50, 50, 50,
            10, 10, 20, 30, 30, 20, 10, 10,
            5, 5, 10, 27, 27, 10, 5, 5,
            0, 0, 0, 24, 24, 0, 0, 0,
            5, -5, -10, 0, 0, -10, -5, 5,
            5, 10, 10, -20, -20, 10, 10, 5,
            0, 0, 0, 0, 0, 0, 0, 0
        )
        private val KNIGHT_PST = intArrayOf(
            -50, -40, -30, -30, -30, -30, -40, -50,
            -40, -20, 0, 0, 0, 0, -20, -40,
            -30, 0, 12, 16, 16, 12, 0, -30,
            -30, 6, 16, 22, 22, 16, 6, -30,
            -30, 0, 16, 22, 22, 16, 0, -30,
            -30, 6, 12, 16, 16, 12, 6, -30,
            -40, -20, 0, 5, 5, 0, -20, -40,
            -50, -40, -30, -30, -30, -30, -40, -50
        )
        private val BISHOP_PST = intArrayOf(
            -20, -10, -10, -10, -10, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 8, 12, 12, 8, 0, -10,
            -10, 6, 6, 12, 12, 6, 6, -10,
            -10, 0, 12, 12, 12, 12, 0, -10,
            -10, 10, 10, 10, 10, 10, 10, -10,
            -10, 6, 0, 0, 0, 0, 6, -10,
            -20, -10, -10, -10, -10, -10, -10, -20
        )
        private val ROOK_PST = intArrayOf(
            0, 0, 0, 0, 0, 0, 0, 0,
            6, 12, 12, 12, 12, 12, 12, 6,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            0, 0, 0, 6, 6, 0, 0, 0
        )
        private val QUEEN_PST = intArrayOf(
            -20, -10, -10, -5, -5, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 5, 5, 5, 5, 0, -10,
            -5, 0, 5, 5, 5, 5, 0, -5,
            0, 0, 5, 5, 5, 5, 0, -5,
            -10, 5, 5, 5, 5, 5, 0, -10,
            -10, 0, 5, 0, 0, 0, 0, -10,
            -20, -10, -10, -5, -5, -10, -10, -20
        )
        private val KING_MIDGAME_PST = intArrayOf(
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -20, -30, -30, -40, -40, -30, -30, -20,
            -10, -20, -20, -20, -20, -20, -20, -10,
            20, 20, 0, 0, 0, 0, 20, 20,
            20, 32, 12, 0, 0, 12, 32, 20
        )
        private val KING_ENDGAME_PST = intArrayOf(
            -50, -40, -30, -20, -20, -30, -40, -50,
            -30, -20, -10, 0, 0, -10, -20, -30,
            -30, -10, 20, 30, 30, 20, -10, -30,
            -30, -10, 30, 40, 40, 30, -10, -30,
            -30, -10, 30, 40, 40, 30, -10, -30,
            -30, -10, 20, 30, 30, 20, -10, -30,
            -30, -30, 0, 0, 0, 0, -30, -30,
            -50, -30, -30, -30, -30, -30, -30, -50
        )

        fun initial(): ChessBoardState {
            val board = arrayOfNulls<ChessPiece>(64)
            val backRank = listOf(
                PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
                PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK
            )
            for (c in 0..7) {
                board[0 * 8 + c] = ChessPiece(backRank[c], PieceColor.BLACK)
                board[1 * 8 + c] = ChessPiece(PieceType.PAWN, PieceColor.BLACK)
                board[6 * 8 + c] = ChessPiece(PieceType.PAWN, PieceColor.WHITE)
                board[7 * 8 + c] = ChessPiece(backRank[c], PieceColor.WHITE)
            }
            val state = ChessBoardState(
                squares = board,
                sideToMove = PieceColor.WHITE,
                whiteCanCastleKing = true,
                whiteCanCastleQueen = true,
                blackCanCastleKing = true,
                blackCanCastleQueen = true,
                enPassantTarget = null,
                halfMoveClock = 0,
                fullMoveNumber = 1,
                positionCounts = HashMap()
            )
            state.positionCounts[state.positionKey()] = 1
            return state
        }

        /** Utility to load any FEN string (useful for unit tests and puzzle scenarios). */
        fun fromFen(fen: String): ChessBoardState {
            val parts = fen.trim().split(Regex("\\s+"))
            val rows = parts[0].split("/")
            require(rows.size == 8) { "Invalid FEN board rows" }
            val board = arrayOfNulls<ChessPiece>(64)
            for (r in 0..7) {
                var c = 0
                for (ch in rows[r]) {
                    if (ch.isDigit()) {
                        c += ch.digitToInt()
                    } else {
                        val color = if (ch.isUpperCase()) PieceColor.WHITE else PieceColor.BLACK
                        val type = when (ch.lowercaseChar()) {
                            'p' -> PieceType.PAWN
                            'n' -> PieceType.KNIGHT
                            'b' -> PieceType.BISHOP
                            'r' -> PieceType.ROOK
                            'q' -> PieceType.QUEEN
                            'k' -> PieceType.KING
                            else -> error("Unknown FEN piece $ch")
                        }
                        board[r * 8 + c] = ChessPiece(type, color)
                        c++
                    }
                }
            }
            val side = if (parts.getOrNull(1) == "b") PieceColor.BLACK else PieceColor.WHITE
            val castling = parts.getOrNull(2) ?: "-"
            val ep = parts.getOrNull(3)?.takeIf { it != "-" }?.let { ChessSquare.fromAlgebraic(it) }
            val half = parts.getOrNull(4)?.toIntOrNull() ?: 0
            val full = parts.getOrNull(5)?.toIntOrNull() ?: 1
            val state = ChessBoardState(
                squares = board,
                sideToMove = side,
                whiteCanCastleKing = 'K' in castling,
                whiteCanCastleQueen = 'Q' in castling,
                blackCanCastleKing = 'k' in castling,
                blackCanCastleQueen = 'q' in castling,
                enPassantTarget = ep,
                halfMoveClock = half,
                fullMoveNumber = full,
                positionCounts = HashMap()
            )
            state.positionCounts[state.positionKey()] = 1
            return state
        }
    }
}

/**
 * Local chess AI engine decoupled from Lunari's conversational LLM.
 * Delivers four distinct playing strengths with alpha-beta negamax + quiescence search.
 */
object LocalChessAi {
    private const val CHECKMATE_SCORE = 30_000
    private const val INFINITY = 100_000

    fun chooseMove(
        board: ChessBoardState,
        difficulty: ChessDifficulty,
        random: Random = Random.Default
    ): ChessMove? {
        val legal = board.generateLegalMoves(board.sideToMove)
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal.first()

        return when (difficulty) {
            ChessDifficulty.BEGINNER -> chooseBeginnerMove(board, legal, random)
            ChessDifficulty.EASY -> chooseEasyMove(board, legal, random)
            ChessDifficulty.MEDIUM -> searchBestMove(board, legal, depth = 2, quiescence = false, noiseCp = 12, random = random)
            ChessDifficulty.EXPERT -> searchBestMove(board, legal, depth = 3, quiescence = true, noiseCp = 0, random = random)
        }
    }

    fun findHintMove(board: ChessBoardState): ChessMove? {
        val legal = board.generateLegalMoves(board.sideToMove)
        if (legal.isEmpty()) return null
        return searchBestMove(board, legal, depth = 2, quiescence = true, noiseCp = 0, random = Random.Default)
    }

    fun evaluatePlayerMove(
        beforeBoard: ChessBoardState,
        playedMove: ChessMove
    ): ChessMoveQuality {
        val legal = beforeBoard.generateLegalMoves(beforeBoard.sideToMove)
        if (legal.isEmpty()) return ChessMoveQuality(isBestMove = false, isMistake = false, cpLoss = 0)
        val perspective = beforeBoard.sideToMove

        val bestScore = legal.maxOf { move ->
            val next = beforeBoard.copy()
            next.applyMoveUnchecked(move)
            -negamax(next, depth = 1, alphaInit = -INFINITY, beta = INFINITY, ply = 1, useQuiescence = false)
        }

        val playedNext = beforeBoard.copy()
        playedNext.applyMoveUnchecked(playedMove)
        val playedScore = -negamax(playedNext, depth = 1, alphaInit = -INFINITY, beta = INFINITY, ply = 1, useQuiescence = false)

        val cpLoss = (bestScore - playedScore).coerceAtLeast(0)
        // Guard against extreme checkmate score distortion
        val clampedLoss = if (cpLoss > 1000) 450 else cpLoss
        val isBest = cpLoss <= 18
        val isMistake = clampedLoss >= 140
        return ChessMoveQuality(isBestMove = isBest, isMistake = isMistake, cpLoss = clampedLoss)
    }

    private fun chooseBeginnerMove(
        board: ChessBoardState,
        legal: List<ChessMove>,
        random: Random
    ): ChessMove {
        // Gentle Mind: occasionally captures undefended/obvious pieces, often plays relaxed developing moves.
        val scored = legal.map { move ->
            val next = board.copy()
            next.applyMoveUnchecked(move)
            val base = next.evaluateRaw(board.sideToMove)
            move to (base + random.nextInt(-220, 221))
        }.sortedByDescending { it.second }
        val pool = scored.take(minOf(4, scored.size))
        return pool[random.nextInt(pool.size)].first
    }

    private fun chooseEasyMove(
        board: ChessBoardState,
        legal: List<ChessMove>,
        random: Random
    ): ChessMove {
        // Curious Mind: 1-ply lookahead with moderate randomness so mistakes happen naturally.
        val scored = legal.map { move ->
            val next = board.copy()
            next.applyMoveUnchecked(move)
            val score = if (next.gameStatus() == GameStatus.CHECKMATE_WHITE || next.gameStatus() == GameStatus.CHECKMATE_BLACK) {
                CHECKMATE_SCORE
            } else {
                next.evaluateRaw(board.sideToMove) + random.nextInt(-75, 76)
            }
            move to score
        }.sortedByDescending { it.second }
        val pool = scored.take(minOf(2, scored.size))
        return if (random.nextFloat() < 0.72f) scored.first().first else pool[random.nextInt(pool.size)].first
    }

    private fun searchBestMove(
        board: ChessBoardState,
        legal: List<ChessMove>,
        depth: Int,
        quiescence: Boolean,
        noiseCp: Int,
        random: Random
    ): ChessMove {
        val ordered = orderMoves(board, legal)
        var bestMove = ordered.first()
        var bestScore = -INFINITY
        var alpha = -INFINITY
        val beta = INFINITY

        for (move in ordered) {
            val next = board.copy()
            next.applyMoveUnchecked(move)
            val rawScore = -negamax(next, depth - 1, -beta, -alpha, ply = 1, useQuiescence = quiescence)
            val jitter = if (noiseCp > 0) random.nextInt(-noiseCp, noiseCp + 1) else 0
            val score = rawScore + jitter
            if (score > bestScore) {
                bestScore = score
                bestMove = move
            }
            if (rawScore > alpha) {
                alpha = rawScore
            }
        }
        return bestMove
    }

    private fun negamax(
        board: ChessBoardState,
        depth: Int,
        alphaInit: Int,
        beta: Int,
        ply: Int,
        useQuiescence: Boolean
    ): Int {
        var alpha = alphaInit
        val legal = board.generateLegalMoves(board.sideToMove)
        if (legal.isEmpty()) {
            return if (board.isInCheck(board.sideToMove)) {
                -(CHECKMATE_SCORE - ply)
            } else {
                0
            }
        }
        if (board.halfMoveClock >= 100 || board.isInsufficientMaterial()) {
            return 0
        }
        if (depth <= 0) {
            return if (useQuiescence) {
                quiescenceSearch(board, alpha, beta, qDepth = 2)
            } else {
                board.evaluateRaw(board.sideToMove)
            }
        }

        val ordered = orderMoves(board, legal)
        for (move in ordered) {
            val next = board.copy()
            next.applyMoveUnchecked(move)
            val score = -negamax(next, depth - 1, -beta, -alpha, ply + 1, useQuiescence)
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun quiescenceSearch(
        board: ChessBoardState,
        alphaInit: Int,
        beta: Int,
        qDepth: Int
    ): Int {
        var alpha = alphaInit
        val standPat = board.evaluateRaw(board.sideToMove)
        if (standPat >= beta) return beta
        if (standPat > alpha) alpha = standPat
        if (qDepth <= 0) return alpha

        val captures = orderMoves(
            board,
            board.generateLegalMoves(board.sideToMove).filter { it.isCapture || it.promotion != null }
        )
        for (move in captures) {
            val next = board.copy()
            next.applyMoveUnchecked(move)
            val score = -quiescenceSearch(next, -beta, -alpha, qDepth - 1)
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun orderMoves(board: ChessBoardState, moves: List<ChessMove>): List<ChessMove> =
        moves.sortedByDescending { move ->
            var score = 0
            if (move.isCapture) {
                val victim = board.pieceAt(move.to)?.type?.value ?: PieceType.PAWN.value
                val attacker = board.pieceAt(move.from)?.type?.value ?: PieceType.PAWN.value
                score += 10_000 + (victim * 10 - attacker)
            }
            if (move.promotion != null) {
                score += 9_000 + move.promotion.value
            }
            if (move.isCastleKingSide || move.isCastleQueenSide) {
                score += 350
            }
            val centerDist = abs(move.to.row - 3.5) + abs(move.to.col - 3.5)
            score += ((7.0 - centerDist) * 10).toInt()
            score
        }
}
