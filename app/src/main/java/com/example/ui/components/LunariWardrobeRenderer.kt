package com.example.ui.components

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
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.AquariumPropType
import com.example.ui.theme.LunariBodyAccessory
import com.example.ui.theme.LunariHat
import com.example.ui.theme.LunariHeadAccessory
import com.example.ui.theme.LunariOrnament
import com.example.ui.theme.LunariOutfit
import com.example.ui.theme.PlacedAquariumProp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val WardrobeNavyOutline = Color(0xFF0A2A73)
private val GoldBright = Color(0xFFFFD66B)
private val GoldDeep = Color(0xFFD19326)
private val PearlWhite = Color(0xFFFDFBFF)
private val CoralWarm = Color(0xFFFF8873)

fun DrawScope.drawLunariOutfit(
    outfit: LunariOutfit,
    p: (Float, Float) -> Offset,
    s: Float,
    wingFlap: Float,
    horizontalPerspective: Float
) {
    when (outfit) {
        LunariOutfit.NONE -> Unit

        LunariOutfit.SAILOR_VEST -> {
            // Classic white-striped deep teal/navy sailor collar draping over wings
            val collarPath = Path().apply {
                moveTo(p(88f, 134f).x, p(88f, 134f).y)
                lineTo(p(68f, 166f + wingFlap * 0.2f).x, p(68f, 166f + wingFlap * 0.2f).y)
                quadraticTo(
                    p(100f, 180f).x, p(100f, 180f).y,
                    p(128f, 192f).x, p(128f, 192f).y
                )
                quadraticTo(
                    p(156f, 180f).x, p(156f, 180f).y,
                    p(188f, 166f + wingFlap * 0.2f).x, p(188f, 166f + wingFlap * 0.2f).y
                )
                lineTo(p(168f, 134f).x, p(168f, 134f).y)
                quadraticTo(p(128f, 166f).x, p(128f, 166f).y, p(88f, 134f).x, p(88f, 134f).y)
                close()
            }
            drawPath(collarPath, color = Color(0xFF144B7E))
            drawPath(
                path = collarPath,
                color = WardrobeNavyOutline,
                style = Stroke(width = 3.2f * s, join = StrokeJoin.Round)
            )
            // White sailor stripe
            drawLine(
                color = Color.White,
                start = p(77f, 163f + wingFlap * 0.15f),
                end = p(128f, 185f),
                strokeWidth = 2.6f * s,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = p(179f, 163f + wingFlap * 0.15f),
                end = p(128f, 185f),
                strokeWidth = 2.6f * s,
                cap = StrokeCap.Round
            )
        }

        LunariOutfit.CELESTIAL_CAPE -> {
            // Starry translucent cosmic cloak over shoulders
            val capePath = Path().apply {
                moveTo(p(78f, 138f).x, p(78f, 138f).y)
                cubicTo(
                    p(46f, 152f + wingFlap * 0.35f).x, p(46f, 152f + wingFlap * 0.35f).y,
                    p(52f, 186f).x, p(52f, 186f).y,
                    p(128f, 195f).x, p(128f, 195f).y
                )
                cubicTo(
                    p(204f, 186f).x, p(204f, 186f).y,
                    p(210f, 152f + wingFlap * 0.35f).x, p(210f, 152f + wingFlap * 0.35f).y,
                    p(178f, 138f).x, p(178f, 138f).y
                )
                quadraticTo(p(128f, 164f).x, p(128f, 164f).y, p(78f, 138f).x, p(78f, 138f).y)
                close()
            }
            drawPath(
                path = capePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF282068).copy(alpha = 0.88f), Color(0xFF5340A8).copy(alpha = 0.78f))
                )
            )
            drawPath(
                path = capePath,
                color = GoldBright.copy(alpha = 0.85f),
                style = Stroke(width = 2.8f * s, join = StrokeJoin.Round)
            )
            drawWardrobeStar(p(78f, 168f), 4.5f * s, GoldBright)
            drawWardrobeStar(p(178f, 168f), 4.5f * s, GoldBright)
            drawWardrobeStar(p(128f, 184f), 5.5f * s, Color.White)
        }

        LunariOutfit.EXPLORER_SCARF -> {
            val scarfRing = Path().apply {
                moveTo(p(88f, 168f).x, p(88f, 168f).y)
                quadraticTo(p(128f, 188f).x, p(128f, 188f).y, p(168f, 168f).x, p(168f, 168f).y)
                lineTo(p(164f, 182f).x, p(182f, 182f).y)
                quadraticTo(p(128f, 200f).x, p(128f, 200f).y, p(92f, 182f).x, p(92f, 182f).y)
                close()
            }
            drawPath(scarfRing, color = CoralWarm)
            drawPath(scarfRing, color = WardrobeNavyOutline, style = Stroke(width = 2.8f * s, join = StrokeJoin.Round))
            // Hanging scarf tail
            val tail = Path().apply {
                moveTo(p(144f, 178f).x, p(144f, 178f).y)
                lineTo(p(160f, 198f).x, p(160f, 198f).y)
                lineTo(p(143f, 202f).x, p(143f, 202f).y)
                close()
            }
            drawPath(tail, color = Color(0xFFE66552))
            drawPath(tail, color = WardrobeNavyOutline, style = Stroke(width = 2.4f * s, join = StrokeJoin.Round))
        }

        LunariOutfit.ROYAL_MANTLE -> {
            // Crimson & gold ermine shoulder mantle
            val mantle = Path().apply {
                moveTo(p(78f, 154f).x, p(78f, 154f).y)
                quadraticTo(p(128f, 180f).x, p(128f, 180f).y, p(178f, 154f).x, p(178f, 154f).y)
                lineTo(p(190f, 178f).x, p(190f, 178f).y)
                quadraticTo(p(128f, 199f).x, p(128f, 199f).y, p(66f, 178f).x, p(66f, 178f).y)
                close()
            }
            drawPath(mantle, color = Color(0xFF9E2B4E))
            drawPath(mantle, color = GoldBright, style = Stroke(width = 3.6f * s, join = StrokeJoin.Round))
            // White trim dots
            listOf(92f, 110f, 128f, 146f, 164f).forEach { dx ->
                drawCircle(color = Color.White, radius = 2.4f * s, center = p(dx, 184f))
            }
        }

        LunariOutfit.SCHOLAR_TIE -> {
            // Crisp white shirt collar + navy tie
            val leftCollar = Path().apply {
                moveTo(p(108f, 172f).x, p(108f, 172f).y)
                lineTo(p(126f, 180f).x, p(126f, 180f).y)
                lineTo(p(114f, 187f).x, p(114f, 187f).y)
                close()
            }
            val rightCollar = Path().apply {
                moveTo(p(148f, 172f).x, p(148f, 172f).y)
                lineTo(p(130f, 180f).x, p(130f, 180f).y)
                lineTo(p(142f, 187f).x, p(142f, 187f).y)
                close()
            }
            drawPath(leftCollar, color = Color.White)
            drawPath(rightCollar, color = Color.White)
            drawPath(leftCollar, color = WardrobeNavyOutline, style = Stroke(width = 2.2f * s))
            drawPath(rightCollar, color = WardrobeNavyOutline, style = Stroke(width = 2.2f * s))

            val tie = Path().apply {
                moveTo(p(128f, 179f).x, p(128f, 179f).y)
                lineTo(p(134f, 191f).x, p(134f, 191f).y)
                lineTo(p(128f, 198f).x, p(128f, 198f).y)
                lineTo(p(122f, 191f).x, p(122f, 191f).y)
                close()
            }
            drawPath(tie, color = Color(0xFF1F4E9C))
            drawPath(tie, color = WardrobeNavyOutline, style = Stroke(width = 2f * s))
        }
    }
}

fun DrawScope.drawLunariBodyAccessory(
    accessory: LunariBodyAccessory,
    p: (Float, Float) -> Offset,
    s: Float
) {
    val chest = p(128f, 181f)
    when (accessory) {
        LunariBodyAccessory.NONE -> Unit
        LunariBodyAccessory.STAR_BROOCH -> {
            drawCircle(color = WardrobeNavyOutline, radius = 8.5f * s, center = chest)
            drawCircle(color = Color(0xFF3E7FE0), radius = 6.8f * s, center = chest)
            drawWardrobeStar(chest, 5.2f * s, GoldBright)
        }
        LunariBodyAccessory.PEARL_NECKLACE -> {
            val offsets = listOf(-24f to -6f, -15f to -2f, -6f to 1f, 0f to 2f, 6f to 1f, 15f to -2f, 24f to -6f)
            offsets.forEachIndexed { idx, (dx, dy) ->
                val pearlPos = Offset(chest.x + dx * s, chest.y + dy * s)
                val r = if (idx == 3) 4.4f * s else 3.2f * s
                drawCircle(color = WardrobeNavyOutline, radius = r + 1.2f * s, center = pearlPos)
                drawCircle(color = PearlWhite, radius = r, center = pearlPos)
            }
        }
        LunariBodyAccessory.CORAL_HEART -> {
            val heart = Path().apply {
                moveTo(chest.x, chest.y + 7f * s)
                cubicTo(chest.x - 11f * s, chest.y + 1f * s, chest.x - 9f * s, chest.y - 8f * s, chest.x, chest.y - 3f * s)
                cubicTo(chest.x + 9f * s, chest.y - 8f * s, chest.x + 11f * s, chest.y + 1f * s, chest.x, chest.y + 7f * s)
                close()
            }
            drawPath(heart, color = CoralWarm)
            drawPath(heart, color = WardrobeNavyOutline, style = Stroke(width = 2.4f * s, join = StrokeJoin.Round))
        }
        LunariBodyAccessory.RIBBON_BOW -> {
            val leftLoop = Path().apply {
                moveTo(chest.x, chest.y)
                lineTo(chest.x - 13f * s, chest.y - 6f * s)
                lineTo(chest.x - 13f * s, chest.y + 6f * s)
                close()
            }
            val rightLoop = Path().apply {
                moveTo(chest.x, chest.y)
                lineTo(chest.x + 13f * s, chest.y - 6f * s)
                lineTo(chest.x + 13f * s, chest.y + 6f * s)
                close()
            }
            drawPath(leftLoop, color = Color(0xFFFF86AC))
            drawPath(rightLoop, color = Color(0xFFFF86AC))
            drawPath(leftLoop, color = WardrobeNavyOutline, style = Stroke(width = 2.4f * s, join = StrokeJoin.Round))
            drawPath(rightLoop, color = WardrobeNavyOutline, style = Stroke(width = 2.4f * s, join = StrokeJoin.Round))
            drawCircle(color = Color(0xFFFFB9CF), radius = 3.8f * s, center = chest)
            drawCircle(color = WardrobeNavyOutline, radius = 3.8f * s, center = chest, style = Stroke(width = 2.2f * s))
        }
    }
}

fun DrawScope.drawLunariHat(
    hat: LunariHat,
    p: (Float, Float) -> Offset,
    s: Float
) {
    when (hat) {
        LunariHat.NONE -> Unit

        LunariHat.CROWN -> {
            val crown = Path().apply {
                moveTo(p(108f, 112f).x, p(108f, 112f).y)
                lineTo(p(103f, 89f).x, p(103f, 89f).y)
                lineTo(p(116f, 99f).x, p(116f, 99f).y)
                lineTo(p(128f, 82f).x, p(128f, 82f).y)
                lineTo(p(140f, 99f).x, p(140f, 99f).y)
                lineTo(p(153f, 89f).x, p(153f, 89f).y)
                lineTo(p(148f, 112f).x, p(148f, 112f).y)
                close()
            }
            drawPath(
                path = crown,
                brush = Brush.verticalGradient(colors = listOf(GoldBright, GoldDeep))
            )
            drawPath(crown, color = WardrobeNavyOutline, style = Stroke(width = 3.2f * s, join = StrokeJoin.Round))
            drawCircle(color = Color(0xFF47C7FF), radius = 3.2f * s, center = p(128f, 102f))
        }

        LunariHat.SAILOR_CAP -> {
            val dome = Path().apply {
                moveTo(p(102f, 111f).x, p(102f, 111f).y)
                cubicTo(p(100f, 85f).x, p(100f, 85f).y, p(156f, 85f).x, p(156f, 85f).y, p(154f, 111f).x, p(154f, 111f).y)
                close()
            }
            drawPath(dome, color = Color.White)
            drawPath(dome, color = WardrobeNavyOutline, style = Stroke(width = 3.4f * s, join = StrokeJoin.Round))
            drawLine(
                color = Color(0xFF1F58A8),
                start = p(103f, 108f),
                end = p(153f, 108f),
                strokeWidth = 5f * s,
                cap = StrokeCap.Round
            )
        }

        LunariHat.WIZARD_HAT -> {
            val brim = Path().apply {
                moveTo(p(92f, 112f).x, p(92f, 112f).y)
                quadraticTo(p(128f, 102f).x, p(128f, 102f).y, p(164f, 112f).x, p(164f, 112f).y)
                quadraticTo(p(128f, 120f).x, p(128f, 120f).y, p(92f, 112f).x, p(92f, 112f).y)
                close()
            }
            val cone = Path().apply {
                moveTo(p(106f, 109f).x, p(109f, 109f).y)
                quadraticTo(p(120f, 76f).x, p(120f, 76f).y, p(146f, 64f).x, p(146f, 64f).y)
                quadraticTo(p(143f, 92f).x, p(143f, 92f).y, p(150f, 109f).x, p(150f, 109f).y)
                close()
            }
            drawPath(cone, color = Color(0xFF3E318C))
            drawPath(cone, color = WardrobeNavyOutline, style = Stroke(width = 3.2f * s, join = StrokeJoin.Round))
            drawPath(brim, color = Color(0xFF4D3FA6))
            drawPath(brim, color = WardrobeNavyOutline, style = Stroke(width = 3.0f * s, join = StrokeJoin.Round))
            drawWardrobeStar(p(132f, 88f), 4.5f * s, GoldBright)
        }

        LunariHat.STAR_BERET -> {
            val beret = Path().apply {
                moveTo(p(102f, 111f).x, p(102f, 111f).y)
                cubicTo(p(94f, 92f).x, p(94f, 92f).y, p(158f, 84f).x, p(158f, 84f).y, p(156f, 109f).x, p(156f, 109f).y)
                close()
            }
            drawPath(beret, color = Color(0xFF6B53B8))
            drawPath(beret, color = WardrobeNavyOutline, style = Stroke(width = 3.2f * s, join = StrokeJoin.Round))
            drawWardrobeStar(p(141f, 99f), 5f * s, GoldBright)
        }

        LunariHat.PEARL_TIARA -> {
            val band = Path().apply {
                moveTo(p(106f, 111f).x, p(106f, 111f).y)
                quadraticTo(p(128f, 90f).x, p(128f, 90f).y, p(150f, 111f).x, p(150f, 111f).y)
            }
            drawPath(band, color = GoldBright, style = Stroke(width = 3.6f * s, cap = StrokeCap.Round))
            listOf(114f to 105f, 128f to 96f, 142f to 105f).forEachIndexed { idx, (px, py) ->
                val center = p(px, py)
                val r = if (idx == 1) 4.6f * s else 3.4f * s
                drawCircle(color = WardrobeNavyOutline, radius = r + 1.2f * s, center = center)
                drawCircle(color = PearlWhite, radius = r, center = center)
            }
        }
    }
}

fun DrawScope.drawLunariHeadAccessory(
    accessory: LunariHeadAccessory,
    p: (Float, Float) -> Offset,
    s: Float
) {
    when (accessory) {
        LunariHeadAccessory.NONE -> Unit

        LunariHeadAccessory.HALO -> {
            val center = p(128f, 86f)
            drawOval(
                color = GoldBright.copy(alpha = 0.35f),
                topLeft = Offset(center.x - 28f * s, center.y - 9f * s),
                size = Size(56f * s, 18f * s),
                style = Stroke(width = 7f * s)
            )
            drawOval(
                color = Color(0xFFFFF3B8),
                topLeft = Offset(center.x - 26f * s, center.y - 8f * s),
                size = Size(52f * s, 16f * s),
                style = Stroke(width = 3.2f * s)
            )
        }

        LunariHeadAccessory.CORAL_CLIP -> {
            val clipPos = p(163f, 122f)
            drawCircle(color = CoralWarm, radius = 5.5f * s, center = clipPos)
            drawCircle(color = CoralWarm, radius = 4.2f * s, center = Offset(clipPos.x + 6f * s, clipPos.y + 4f * s))
            drawCircle(color = Color.White, radius = 2.2f * s, center = clipPos)
        }

        LunariHeadAccessory.PEARL_RIBBON -> {
            val pos = p(94f, 120f)
            val bowL = Path().apply {
                moveTo(pos.x, pos.y)
                lineTo(pos.x - 9f * s, pos.y - 5f * s)
                lineTo(pos.x - 7f * s, pos.y + 5f * s)
                close()
            }
            val bowR = Path().apply {
                moveTo(pos.x, pos.y)
                lineTo(pos.x + 9f * s, pos.y - 4f * s)
                lineTo(pos.x + 7f * s, pos.y + 5f * s)
                close()
            }
            drawPath(bowL, color = Color(0xFFFF9EC1))
            drawPath(bowR, color = Color(0xFFFF9EC1))
            drawPath(bowL, color = WardrobeNavyOutline, style = Stroke(width = 2f * s))
            drawPath(bowR, color = WardrobeNavyOutline, style = Stroke(width = 2f * s))
            drawCircle(color = PearlWhite, radius = 3.2f * s, center = pos)
        }

        LunariHeadAccessory.STAR_PINS -> {
            drawWardrobeStar(p(160f, 123f), 5.8f * s, GoldBright)
            drawWardrobeStar(p(168f, 132f), 4.2f * s, Color(0xFF9BE8FF))
        }
    }
}

fun DrawScope.drawLunariOrnament(
    ornament: LunariOrnament,
    ox: Float,
    oy: Float,
    s: Float,
    wingPhase: Float,
    floatPhase: Float
) {
    when (ornament) {
        LunariOrnament.NONE -> Unit

        LunariOrnament.ORBIT_STARS -> {
            val angle = wingPhase * 2f * PI.toFloat()
            val star1 = Offset(ox + (128f + cos(angle) * 95f) * s, oy + (116f + sin(angle) * 26f) * s)
            val star2 = Offset(ox + (128f - cos(angle) * 90f) * s, oy + (136f - sin(angle) * 22f) * s)
            drawWardrobeStar(star1, 7.2f * s, GoldBright)
            drawWardrobeStar(star2, 5.5f * s, Color(0xFF96EEFF))
        }

        LunariOrnament.BUBBLE_AURA -> {
            val lift = floatPhase * 5f * s
            val spots = listOf(
                Triple(36f, 84f, 5.2f),
                Triple(220f, 92f, 4.6f),
                Triple(44f, 174f, 3.8f),
                Triple(212f, 168f, 4.2f)
            )
            spots.forEachIndexed { idx, (bx, by, br) ->
                val dy = if (idx % 2 == 0) lift else -lift
                val c = Offset(ox + bx * s, oy + by * s + dy)
                drawCircle(color = Color.White.copy(alpha = 0.28f), radius = br * s, center = c)
                drawCircle(color = Color(0xFF8BE8FF).copy(alpha = 0.85f), radius = br * s, center = c, style = Stroke(width = 1.6f * s))
            }
        }

        LunariOrnament.MOON_CRESCENT -> {
            val center = Offset(ox + 206f * s, oy + 76f * s + floatPhase * 3f * s)
            drawCircle(color = GoldBright.copy(alpha = 0.92f), radius = 12f * s, center = center)
            drawCircle(color = Color(0xFF0A3242).copy(alpha = 0.95f), radius = 10f * s, center = Offset(center.x + 5f * s, center.y - 2f * s))
        }

        LunariOrnament.FIREFLIES -> {
            val glowSpots = listOf(42f to 74f, 212f to 70f, 34f to 164f, 222f to 156f, 128f to 42f)
            glowSpots.forEachIndexed { idx, (fx, fy) ->
                val pulse = 0.45f + 0.55f * kotlin.math.abs(sin(wingPhase * 2f * PI.toFloat() + idx))
                val c = Offset(ox + fx * s, oy + fy * s)
                drawCircle(color = Color(0xFFA6FF8C).copy(alpha = 0.35f * pulse), radius = 8.5f * s, center = c)
                drawCircle(color = Color(0xFFECFFD4).copy(alpha = 0.95f), radius = 3f * s, center = c)
            }
        }
    }
}

fun DrawScope.drawAquariumProp(
    prop: PlacedAquariumProp,
    kelpSway: Float
) {
    val w = size.width
    val h = size.height
    val cx = w * prop.xNorm.coerceIn(0.14f, 0.86f)
    val cy = h * prop.yNorm.coerceIn(0.24f, 0.88f)
    val sc = (w / 220f) * prop.scale.coerceIn(0.7f, 1.35f)

    when (prop.type) {
        AquariumPropType.KELP_FOREST -> {
            val sway = kelpSway * 8f * sc
            listOf(-7f to 36f, 1f to 46f, 9f to 32f).forEachIndexed { idx, (dx, kh) ->
                val color = if (idx == 1) Color(0xFF6BBF4E) else Color(0xFF3E8C38)
                val baseX = cx + dx * sc
                val path = Path().apply {
                    moveTo(baseX, cy + 12f * sc)
                    cubicTo(
                        baseX - 6f * sc + sway * 0.4f, cy - kh * 0.3f * sc,
                        baseX + 7f * sc + sway, cy - kh * 0.7f * sc,
                        baseX + sway * 1.2f, cy - kh * sc
                    )
                }
                drawPath(path, color = color, style = Stroke(width = 4.5f * sc, cap = StrokeCap.Round))
            }
        }

        AquariumPropType.CORAL_REEF -> {
            val branches = listOf(-14f to -24f, -4f to -32f, 7f to -28f, 15f to -20f)
            branches.forEach { (bx, by) ->
                drawLine(
                    color = CoralWarm,
                    start = Offset(cx, cy + 8f * sc),
                    end = Offset(cx + bx * sc, cy + by * sc),
                    strokeWidth = 5.5f * sc,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color(0xFFFFB4A3),
                    radius = 4f * sc,
                    center = Offset(cx + bx * sc, cy + by * sc)
                )
            }
        }

        AquariumPropType.PEBBLE_STONES -> {
            drawOval(
                color = Color(0xFF7D8B97),
                topLeft = Offset(cx - 18f * sc, cy - 2f * sc),
                size = Size(20f * sc, 12f * sc)
            )
            drawOval(
                color = Color(0xFFA0AEB8),
                topLeft = Offset(cx - 4f * sc, cy - 6f * sc),
                size = Size(16f * sc, 11f * sc)
            )
            drawOval(
                color = Color(0xFF697682),
                topLeft = Offset(cx + 8f * sc, cy + 1f * sc),
                size = Size(12f * sc, 9f * sc)
            )
        }

        AquariumPropType.SEASHELL_PEARL -> {
            val shell = Path().apply {
                moveTo(cx - 14f * sc, cy + 4f * sc)
                quadraticTo(cx, cy - 16f * sc, cx + 14f * sc, cy + 4f * sc)
                quadraticTo(cx, cy + 12f * sc, cx - 14f * sc, cy + 4f * sc)
                close()
            }
            drawPath(shell, color = Color(0xFFFFC1D6))
            drawPath(shell, color = Color(0xFFCC7C98), style = Stroke(width = 1.6f * sc))
            drawCircle(color = PearlWhite, radius = 4.6f * sc, center = Offset(cx, cy + 1f * sc))
        }

        AquariumPropType.GLOWING_LANTERN -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFE58F).copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = 24f * sc
                ),
                radius = 24f * sc,
                center = Offset(cx, cy)
            )
            drawRoundRect(
                color = Color(0xFF42627A),
                topLeft = Offset(cx - 7f * sc, cy - 12f * sc),
                size = Size(14f * sc, 20f * sc),
                cornerRadius = CornerRadius(4f * sc, 4f * sc)
            )
            drawCircle(color = Color(0xFFFFE270), radius = 4.5f * sc, center = Offset(cx, cy - 2f * sc))
        }

        AquariumPropType.CRYSTAL_TOWER -> {
            val shard1 = Path().apply {
                moveTo(cx - 10f * sc, cy + 10f * sc)
                lineTo(cx - 5f * sc, cy - 24f * sc)
                lineTo(cx + 3f * sc, cy + 10f * sc)
                close()
            }
            val shard2 = Path().apply {
                moveTo(cx, cy + 10f * sc)
                lineTo(cx + 9f * sc, cy - 16f * sc)
                lineTo(cx + 14f * sc, cy + 10f * sc)
                close()
            }
            drawPath(shard1, color = Color(0xFF6CE6FF).copy(alpha = 0.85f))
            drawPath(shard2, color = Color(0xFF39B2D9).copy(alpha = 0.85f))
            drawPath(shard1, color = Color.White.copy(alpha = 0.65f), style = Stroke(width = 1.2f * sc))
        }

        AquariumPropType.GALAXY_PLANETS -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFAD9BFF), Color(0xFF5643A8)),
                    center = Offset(cx - 3f * sc, cy - 3f * sc),
                    radius = 12f * sc
                ),
                radius = 11f * sc,
                center = Offset(cx, cy)
            )
            rotate(-22f, pivot = Offset(cx, cy)) {
                drawOval(
                    color = GoldBright.copy(alpha = 0.85f),
                    topLeft = Offset(cx - 18f * sc, cy - 4f * sc),
                    size = Size(36f * sc, 8f * sc),
                    style = Stroke(width = 2.2f * sc)
                )
            }
        }

        AquariumPropType.SUNKEN_ARCH -> {
            drawArc(
                color = Color(0xFF7B8E9C),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(cx - 20f * sc, cy - 18f * sc),
                size = Size(40f * sc, 34f * sc),
                style = Stroke(width = 8f * sc, cap = StrokeCap.Round)
            )
            drawCircle(color = Color(0xFF66B87A), radius = 3.5f * sc, center = Offset(cx - 14f * sc, cy - 10f * sc))
            drawCircle(color = CoralWarm, radius = 3.5f * sc, center = Offset(cx + 14f * sc, cy - 8f * sc))
        }
    }
}

private fun DrawScope.drawWardrobeStar(
    center: Offset,
    radius: Float,
    color: Color
) {
    val inner = radius * 0.30f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + inner * 0.35f, center.y - inner * 0.35f, center.x + radius, center.y)
        quadraticTo(center.x + inner * 0.35f, center.y + inner * 0.35f, center.x, center.y + radius)
        quadraticTo(center.x - inner * 0.35f, center.y + inner * 0.35f, center.x - radius, center.y)
        quadraticTo(center.x - inner * 0.35f, center.y - inner * 0.35f, center.x, center.y - radius)
        close()
    }
    drawPath(path, color = color)
}
