package com.example.chess

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Custom vector-sculpted chess pieces styled to match the soft ivory/pearl vs midnight-navy
 * celestial Persuari aesthetic from the design reference. Razor-sharp at every density.
 */
@Composable
fun ChessPieceIcon(
    piece: ChessPiece,
    modifier: Modifier = Modifier
) {
    val isWhite = piece.color == PieceColor.WHITE
    val bodyTop = if (isWhite) Color(0xFFFFFFFF) else Color(0xFF4B6285)
    val bodyMid = if (isWhite) Color(0xFFE7EFFA) else Color(0xFF283A57)
    val bodyDeep = if (isWhite) Color(0xFFB8CCE6) else Color(0xFF132033)
    val outline = if (isWhite) Color(0xFF6B8BB8) else Color(0xFF0E1826)
    val highlight = if (isWhite) Color(0xFFFFFFFF) else Color(0xFFA7CCF8).copy(alpha = 0.55f)
    val shadowColor = Color(0xFF0D2140).copy(alpha = if (isWhite) 0.24f else 0.34f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val brush = Brush.linearGradient(
            colors = listOf(bodyTop, bodyMid, bodyDeep),
            start = Offset(w * 0.25f, h * 0.1f),
            end = Offset(w * 0.85f, h * 0.92f)
        )
        val stroke = Stroke(width = (w * 0.038f).coerceAtLeast(1.1f), join = StrokeJoin.Round, cap = StrokeCap.Round)

        // Ground shadow ellipse
        drawOval(
            color = shadowColor,
            topLeft = Offset(w * 0.22f, h * 0.83f),
            size = Size(w * 0.56f, h * 0.11f)
        )

        when (piece.type) {
            PieceType.PAWN -> drawPawn(w, h, brush, outline, highlight, stroke)
            PieceType.ROOK -> drawRook(w, h, brush, outline, highlight, stroke)
            PieceType.KNIGHT -> drawKnight(w, h, brush, outline, highlight, stroke)
            PieceType.BISHOP -> drawBishop(w, h, brush, outline, highlight, stroke)
            PieceType.QUEEN -> drawQueen(w, h, brush, outline, highlight, stroke)
            PieceType.KING -> drawKing(w, h, brush, outline, highlight, stroke)
        }
    }
}

private fun DrawScope.drawBasePedestal(w: Float, h: Float, brush: Brush, outline: Color, stroke: Stroke, wide: Float = 0.62f) {
    val left = w * (0.5f - wide / 2f)
    val width = w * wide
    drawRoundRect(
        brush = brush,
        topLeft = Offset(left, h * 0.77f),
        size = Size(width, h * 0.11f),
        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f)
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(left, h * 0.77f),
        size = Size(width, h * 0.11f),
        cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
        style = stroke
    )
}

private fun DrawScope.drawPawn(w: Float, h: Float, brush: Brush, outline: Color, highlight: Color, stroke: Stroke) {
    // Body silhouette
    val body = Path().apply {
        moveTo(w * 0.30f, h * 0.78f)
        quadraticTo(w * 0.34f, h * 0.56f, w * 0.42f, h * 0.46f)
        lineTo(w * 0.58f, h * 0.46f)
        quadraticTo(w * 0.66f, h * 0.56f, w * 0.70f, h * 0.78f)
        close()
    }
    drawPath(body, brush)
    drawPath(body, outline, style = stroke)

    // Collar
    drawRoundRect(
        brush = brush,
        topLeft = Offset(w * 0.36f, h * 0.43f),
        size = Size(w * 0.28f, h * 0.065f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
    drawRoundRect(
        color = outline,
        topLeft = Offset(w * 0.36f, h * 0.43f),
        size = Size(w * 0.28f, h * 0.065f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        style = stroke
    )

    // Head
    drawCircle(brush = brush, radius = w * 0.165f, center = Offset(w * 0.50f, h * 0.30f))
    drawCircle(color = outline, radius = w * 0.165f, center = Offset(w * 0.50f, h * 0.30f), style = stroke)
    drawCircle(color = highlight, radius = w * 0.055f, center = Offset(w * 0.44f, h * 0.24f))

    drawBasePedestal(w, h, brush, outline, stroke, wide = 0.54f)
}

private fun DrawScope.drawRook(w: Float, h: Float, brush: Brush, outline: Color, highlight: Color, stroke: Stroke) {
    val body = Path().apply {
        moveTo(w * 0.26f, h * 0.78f)
        lineTo(w * 0.31f, h * 0.38f)
        lineTo(w * 0.69f, h * 0.38f)
        lineTo(w * 0.74f, h * 0.78f)
        close()
    }
    drawPath(body, brush)
    drawPath(body, outline, style = stroke)

    // Battlement crown
    val crown = Path().apply {
        moveTo(w * 0.22f, h * 0.38f)
        lineTo(w * 0.22f, h * 0.18f)
        lineTo(w * 0.34f, h * 0.18f)
        lineTo(w * 0.34f, h * 0.26f)
        lineTo(w * 0.43f, h * 0.26f)
        lineTo(w * 0.43f, h * 0.18f)
        lineTo(w * 0.57f, h * 0.18f)
        lineTo(w * 0.57f, h * 0.26f)
        lineTo(w * 0.66f, h * 0.26f)
        lineTo(w * 0.66f, h * 0.18f)
        lineTo(w * 0.78f, h * 0.18f)
        lineTo(w * 0.78f, h * 0.38f)
        close()
    }
    drawPath(crown, brush)
    drawPath(crown, outline, style = stroke)

    // Specular accent
    drawLine(
        color = highlight,
        start = Offset(w * 0.37f, h * 0.44f),
        end = Offset(w * 0.35f, h * 0.70f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )

    drawBasePedestal(w, h, brush, outline, stroke, wide = 0.62f)
}

private fun DrawScope.drawKnight(w: Float, h: Float, brush: Brush, outline: Color, highlight: Color, stroke: Stroke) {
    val body = Path().apply {
        moveTo(w * 0.28f, h * 0.78f)
        quadraticTo(w * 0.26f, h * 0.54f, w * 0.38f, h * 0.44f)
        lineTo(w * 0.26f, h * 0.44f)
        quadraticTo(w * 0.20f, h * 0.38f, w * 0.26f, h * 0.30f)
        lineTo(w * 0.42f, h * 0.21f)
        lineTo(w * 0.46f, h * 0.12f)
        quadraticTo(w * 0.54f, h * 0.14f, w * 0.56f, h * 0.20f)
        quadraticTo(w * 0.74f, h * 0.26f, w * 0.74f, h * 0.50f)
        lineTo(w * 0.72f, h * 0.78f)
        close()
    }
    drawPath(body, brush)
    drawPath(body, outline, style = stroke)

    // Eye dot
    drawCircle(color = outline, radius = w * 0.032f, center = Offset(w * 0.42f, h * 0.28f))
    // Mane highlight
    drawLine(
        color = highlight,
        start = Offset(w * 0.56f, h * 0.24f),
        end = Offset(w * 0.64f, h * 0.48f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )

    drawBasePedestal(w, h, brush, outline, stroke, wide = 0.60f)
}

private fun DrawScope.drawBishop(w: Float, h: Float, brush: Brush, outline: Color, highlight: Color, stroke: Stroke) {
    val body = Path().apply {
        moveTo(w * 0.29f, h * 0.78f)
        quadraticTo(w * 0.34f, h * 0.55f, w * 0.41f, h * 0.48f)
        lineTo(w * 0.59f, h * 0.48f)
        quadraticTo(w * 0.66f, h * 0.55f, w * 0.71f, h * 0.78f)
        close()
    }
    drawPath(body, brush)
    drawPath(body, outline, style = stroke)

    // Mitre head
    val mitre = Path().apply {
        moveTo(w * 0.50f, h * 0.16f)
        quadraticTo(w * 0.72f, h * 0.28f, w * 0.62f, h * 0.47f)
        lineTo(w * 0.38f, h * 0.47f)
        quadraticTo(w * 0.28f, h * 0.28f, w * 0.50f, h * 0.16f)
        close()
    }
    drawPath(mitre, brush)
    drawPath(mitre, outline, style = stroke)

    // Slash detail
    drawLine(
        color = outline,
        start = Offset(w * 0.46f, h * 0.26f),
        end = Offset(w * 0.57f, h * 0.37f),
        strokeWidth = w * 0.036f,
        cap = StrokeCap.Round
    )

    // Top orb
    drawCircle(brush = brush, radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.13f))
    drawCircle(color = outline, radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.13f), style = stroke)
    drawCircle(color = highlight, radius = w * 0.04f, center = Offset(w * 0.42f, h * 0.31f))

    drawBasePedestal(w, h, brush, outline, stroke, wide = 0.58f)
}

private fun DrawScope.drawQueen(w: Float, h: Float, brush: Brush, outline: Color, highlight: Color, stroke: Stroke) {
    val body = Path().apply {
        moveTo(w * 0.27f, h * 0.78f)
        lineTo(w * 0.19f, h * 0.30f)
        lineTo(w * 0.36f, h * 0.46f)
        lineTo(w * 0.50f, h * 0.22f)
        lineTo(w * 0.64f, h * 0.46f)
        lineTo(w * 0.81f, h * 0.30f)
        lineTo(w * 0.73f, h * 0.78f)
        close()
    }
    drawPath(body, brush)
    drawPath(body, outline, style = stroke)

    // Crown jewels
    val points = listOf(
        Offset(w * 0.19f, h * 0.27f),
        Offset(w * 0.50f, h * 0.19f),
        Offset(w * 0.81f, h * 0.27f)
    )
    points.forEach { pt ->
        drawCircle(brush = brush, radius = w * 0.055f, center = pt)
        drawCircle(color = outline, radius = w * 0.055f, center = pt, style = stroke)
    }

    drawLine(
        color = highlight,
        start = Offset(w * 0.36f, h * 0.56f),
        end = Offset(w * 0.64f, h * 0.56f),
        strokeWidth = w * 0.04f,
        cap = StrokeCap.Round
    )
    drawBasePedestal(w, h, brush, outline, stroke, wide = 0.64f)
}

private fun DrawScope.drawKing(w: Float, h: Float, brush: Brush, outline: Color, highlight: Color, stroke: Stroke) {
    // Cross finial
    val cw = w * 0.055f
    drawLine(
        color = outline,
        start = Offset(w * 0.50f, h * 0.09f),
        end = Offset(w * 0.50f, h * 0.26f),
        strokeWidth = cw * 1.4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = outline,
        start = Offset(w * 0.40f, h * 0.16f),
        end = Offset(w * 0.60f, h * 0.16f),
        strokeWidth = cw * 1.4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = highlight,
        start = Offset(w * 0.50f, h * 0.10f),
        end = Offset(w * 0.50f, h * 0.24f),
        strokeWidth = cw * 0.55f,
        cap = StrokeCap.Round
    )

    // Crown lobes
    val body = Path().apply {
        moveTo(w * 0.28f, h * 0.78f)
        quadraticTo(w * 0.16f, h * 0.44f, w * 0.28f, h * 0.32f)
        quadraticTo(w * 0.42f, h * 0.23f, w * 0.50f, h * 0.30f)
        quadraticTo(w * 0.58f, h * 0.23f, w * 0.72f, h * 0.32f)
        quadraticTo(w * 0.84f, h * 0.44f, w * 0.72f, h * 0.78f)
        close()
    }
    drawPath(body, brush)
    drawPath(body, outline, style = stroke)

    // Chest highlight band
    drawLine(
        color = highlight,
        start = Offset(w * 0.36f, h * 0.42f),
        end = Offset(w * 0.42f, h * 0.66f),
        strokeWidth = w * 0.045f,
        cap = StrokeCap.Round
    )

    drawBasePedestal(w, h, brush, outline, stroke, wide = 0.64f)
}
