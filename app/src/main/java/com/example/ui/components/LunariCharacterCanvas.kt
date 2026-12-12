package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ai.LunariAnimationState
import com.example.ui.theme.LocalLunariCustomization
import com.example.ui.theme.LunariCustomizationConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// Faithful My Little Universe Lunari palette
private val LunariOutlineNavy = Color(0xFF0A2A73)
private val LunariMantleDeep = Color(0xFF193F9B)
private val LunariMantleMid = Color(0xFF2B59BF)
private val LunariMantleGlow = Color(0xFF4780E6)
private val LunariBackMantle = Color(0xFF234CA8)
private val LunariWingIceBlue = Color(0xFFA7CEFF)
private val LunariWingPaleBlue = Color(0xFFDCEBFF)
private val LunariBellyWhite = Color(0xFFFCFDFF)
private val LunariCheekGlow = Color(0xFFFFA8C8)
private val LunariMouthInterior = Color(0xFFE76F92)
private val LunariOrbitCyan = Color(0xFF7EC5FF)
private val LunariStarWhite = Color(0xFFF3F8FF)
private val LunariLavenderMist = Color(0xFFC5B8FF)

/**
 * Articulated vector Canvas renderer preserving Lunari's exact manta-ray design
 * across all 10 animation states with 60fps wing/tail/eye/mouth/orbit motion.
 */
@Composable
fun LunariCharacterCanvas(
    state: LunariAnimationState,
    floatPhase: Float,
    wingPhase: Float,
    blinkClosure: Float,
    speechAmplitude: Float,
    spinProgress: Float,
    gazeOffset: Float,
    showDecorations: Boolean,
    showOrbitBase: Boolean,
    modifier: Modifier = Modifier,
    customization: LunariCustomizationConfig = LocalLunariCustomization.current
) {
    val mantleDeep = customization.mantlePalette.deepColor
    val mantleMid = customization.mantlePalette.midColor
    val mantleGlow = customization.mantlePalette.glowColor
    val wingIce = customization.mantlePalette.wingIceColor

    Canvas(modifier = modifier.fillMaxSize()) {
        val s = size.minDimension / 256f
        val ox = (size.width - 256f * s) / 2f
        val oy = (size.height - 256f * s) / 2f

        fun pt(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)

        // Compute normalized Y-spin angle (0..360 deg) for back-face culling/shading
        val spinPhase = if (state == LunariAnimationState.SPIN) {
            if (spinProgress < 0.16f) 0f else ((spinProgress - 0.16f) / 0.72f).coerceIn(0f, 1f) * 360f
        } else if (state == LunariAnimationState.EXCITED) {
            (spinProgress * 360f) % 360f
        } else {
            0f
        }
        val radY = (spinPhase * PI / 180.0).toFloat()
        val cosY = cos(radY)
        val facingBack = cosY < 0f
        val horizontalPerspective = abs(cosY).coerceAtLeast(0.14f)

        // Vertical hover & anticipation offsets
        val bobY = when (state) {
            LunariAnimationState.IDLE -> floatPhase * 5.5f
            LunariAnimationState.SPIN -> when {
                spinProgress < 0.16f -> (spinProgress / 0.16f) * 11f
                spinProgress < 0.55f -> -sin(((spinProgress - 0.16f) / 0.39f) * PI).toFloat() * 14f
                else -> 0f
            }
            LunariAnimationState.THINKING -> floatPhase * 4f
            LunariAnimationState.LISTENING -> floatPhase * 3f
            LunariAnimationState.SPEAKING -> -speechAmplitude * 4.5f + floatPhase * 2.5f
            LunariAnimationState.HAPPY -> -abs(sin(wingPhase * PI)).toFloat() * 11f
            LunariAnimationState.SLEEP -> floatPhase * 3f + 8f
            LunariAnimationState.SAD -> floatPhase * 2f + 10f
            LunariAnimationState.SURPRISED -> -9f
            LunariAnimationState.EXCITED -> -abs(sin(wingPhase * PI * 1.4f)).toFloat() * 16f
        }

        // Wingtip articulation delta
        val wingFlap = when (state) {
            LunariAnimationState.IDLE -> sin(wingPhase * 2f * PI.toFloat()) * 6f
            LunariAnimationState.SPIN -> sin(spinProgress * 4f * PI.toFloat()) * 9f - 4f
            LunariAnimationState.THINKING -> sin(wingPhase * 2f * PI.toFloat()) * 4f
            LunariAnimationState.LISTENING -> sin(wingPhase * 2f * PI.toFloat()) * (4f + speechAmplitude * 6f)
            LunariAnimationState.SPEAKING -> sin(wingPhase * 2f * PI.toFloat()) * (5f + speechAmplitude * 8f)
            LunariAnimationState.HAPPY -> sin(wingPhase * 2f * PI.toFloat()) * 11f
            LunariAnimationState.SLEEP -> sin(wingPhase * 2f * PI.toFloat()) * 3f + 6f
            LunariAnimationState.SAD -> 12f + sin(wingPhase * 2f * PI.toFloat()) * 2.5f
            LunariAnimationState.SURPRISED -> -14f
            LunariAnimationState.EXCITED -> sin(wingPhase * 4f * PI.toFloat()) * 13f - 5f
        }

        // Tail swish delta
        val tailSway = when (state) {
            LunariAnimationState.SAD -> 9f
            LunariAnimationState.SLEEP -> floatPhase * 3f + 4f
            LunariAnimationState.EXCITED -> sin(wingPhase * 4f * PI.toFloat()) * 10f - 4f
            LunariAnimationState.HAPPY -> sin(wingPhase * 2f * PI.toFloat()) * 8f - 2f
            else -> sin(wingPhase * 2f * PI.toFloat() + 0.6f) * 6f
        }

        val tiltDeg = when (state) {
            LunariAnimationState.IDLE -> floatPhase * 1.8f
            LunariAnimationState.SPIN -> sin(spinProgress * 2f * PI.toFloat()) * 8f
            LunariAnimationState.THINKING -> 7.5f + floatPhase * 2.2f
            LunariAnimationState.LISTENING -> -3.5f + floatPhase * 1.5f
            LunariAnimationState.SPEAKING -> sin(wingPhase * 2f * PI.toFloat()) * (1.8f + speechAmplitude * 2.5f)
            LunariAnimationState.HAPPY -> sin(wingPhase * 2f * PI.toFloat()) * 5.5f
            LunariAnimationState.SLEEP -> -3f + floatPhase * 1.4f
            LunariAnimationState.SAD -> -4.5f
            LunariAnimationState.SURPRISED -> -3.5f
            LunariAnimationState.EXCITED -> sin(wingPhase * 4f * PI.toFloat()) * 7f
        }

        // 1. Bottom Circular Orbit / Soft Cloud Cushion
        if (showOrbitBase) {
            when (state) {
                LunariAnimationState.SLEEP -> drawSleepCloudCushion(ox, oy, s, floatPhase)
                LunariAnimationState.SAD -> drawSoftShadowPool(ox, oy, s, LunariLavenderMist.copy(alpha = 0.25f))
                LunariAnimationState.SPIN -> drawSpinOrbitRings(ox, oy, s, spinProgress)
                else -> drawCelestialOrbitUnderlay(ox, oy, s, wingPhase, state)
            }
        }

        // 2. Character Layer (rotated around center & horizontally perspective-projected during 360° spin)
        val pivot = pt(128f, 146f + bobY)
        rotate(degrees = tiltDeg, pivot = pivot) {
            fun p(x: Float, y: Float): Offset {
                val px = 128f + (x - 128f) * horizontalPerspective
                return Offset(ox + px * s, oy + (y + bobY) * s)
            }

            // A. Crescent Tail (curves upward behind left-center crown)
            val tailTipX = 120f + tailSway
            val tailTipY = if (state == LunariAnimationState.SAD) 64f else 42f
            val tailPath = Path().apply {
                val baseL = p(99f, 118f)
                val baseR = p(123f, 114f)
                val tip = p(tailTipX, tailTipY)
                moveTo(baseL.x, baseL.y)
                cubicTo(
                    p(74f + tailSway * 0.4f, 88f).x, p(74f + tailSway * 0.4f, 88f).y,
                    p(84f + tailSway * 0.7f, 52f).x, p(84f + tailSway * 0.7f, 52f).y,
                    tip.x, tip.y
                )
                cubicTo(
                    p(103f + tailSway * 0.6f, 65f).x, p(103f + tailSway * 0.6f, 65f).y,
                    p(105f + tailSway * 0.3f, 94f).x, p(105f + tailSway * 0.3f, 94f).y,
                    baseR.x, baseR.y
                )
                close()
            }

            drawPath(
                path = tailPath,
                brush = Brush.verticalGradient(
                    colors = listOf(mantleDeep, mantleMid),
                    startY = oy + 40f * s,
                    endY = oy + 122f * s
                )
            )
            // Tail inner pale highlight
            val tailHighlight = Path().apply {
                val start = p(107f, 110f)
                val end = p(114f + tailSway * 0.7f, tailTipY + 12f)
                moveTo(start.x, start.y)
                cubicTo(
                    p(89f + tailSway * 0.4f, 88f).x, p(89f + tailSway * 0.4f, 88f).y,
                    p(95f + tailSway * 0.6f, 64f).x, p(95f + tailSway * 0.6f, 64f).y,
                    end.x, end.y
                )
                cubicTo(
                    p(100f + tailSway * 0.5f, 70f).x, p(100f + tailSway * 0.5f, 70f).y,
                    p(101f + tailSway * 0.3f, 92f).x, p(101f + tailSway * 0.3f, 92f).y,
                    p(114f, 111f).x, p(114f, 111f).y
                )
                close()
            }
            drawPath(tailHighlight, color = LunariWingPaleBlue.copy(alpha = 0.88f))
            drawPath(
                path = tailPath,
                color = LunariOutlineNavy,
                style = Stroke(width = 6.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // B. Main Manta-Ray Body Path
            val lTipY = 122f + wingFlap
            val rTipY = 122f + wingFlap
            val bodyPath = Path().apply {
                // Start at top-center crown
                moveTo(p(128f, 108f).x, p(128f, 108f).y)
                // Right shoulder -> right upturned wingtip
                cubicTo(
                    p(168f, 108f).x, p(168f, 108f).y,
                    p(182f, 144f + wingFlap * 0.35f).x, p(182f, 144f + wingFlap * 0.35f).y,
                    p(212f, rTipY - 2f).x, p(212f, rTipY - 2f).y
                )
                // Right wing outer curl
                cubicTo(
                    p(228f, rTipY - 6f).x, p(228f, rTipY - 6f).y,
                    p(234f, rTipY + 32f).x, p(234f, rTipY + 32f).y,
                    p(210f, 168f + wingFlap * 0.55f).x, p(210f, 168f + wingFlap * 0.55f).y
                )
                // Right underbelly -> center chin dip
                cubicTo(
                    p(184f, 189f).x, p(184f, 189f).y,
                    p(148f, 191f).x, p(148f, 191f).y,
                    p(128f, 197f).x, p(128f, 197f).y
                )
                // Center chin dip -> left underbelly
                cubicTo(
                    p(108f, 191f).x, p(108f, 191f).y,
                    p(72f, 189f).x, p(72f, 189f).y,
                    p(46f, 168f + wingFlap * 0.55f).x, p(46f, 168f + wingFlap * 0.55f).y
                )
                // Left wing outer curl
                cubicTo(
                    p(22f, rTipY + 32f).x, p(22f, rTipY + 32f).y,
                    p(28f, lTipY - 6f).x, p(28f, lTipY - 6f).y,
                    p(44f, lTipY - 2f).x, p(44f, lTipY - 2f).y
                )
                // Left upturned wingtip -> crown
                cubicTo(
                    p(74f, 144f + wingFlap * 0.35f).x, p(74f, 144f + wingFlap * 0.35f).y,
                    p(88f, 108f).x, p(88f, 108f).y,
                    p(128f, 108f).x, p(128f, 108f).y
                )
                close()
            }

            if (facingBack) {
                // Back-facing view during 360° spin so rotation feels genuinely 3D
                drawPath(
                    path = bodyPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(mantleDeep, mantleMid, mantleGlow),
                        startY = oy + 105f * s,
                        endY = oy + 200f * s
                    )
                )
                // Dorsal spine highlight on back
                val spinePath = Path().apply {
                    moveTo(p(128f, 114f).x, p(128f, 114f).y)
                    quadraticTo(
                        p(124f, 152f).x, p(124f, 152f).y,
                        p(128f, 186f).x, p(128f, 186f).y
                    )
                }
                drawPath(
                    path = spinePath,
                    color = wingIce.copy(alpha = 0.55f),
                    style = Stroke(width = 4f * s, cap = StrokeCap.Round)
                )
            } else {
                // Front-facing view: White underbelly base + clipped blue dorsal mantle & wing folds
                drawPath(path = bodyPath, color = LunariBellyWhite)

                clipPath(bodyPath) {
                    // Left sky-blue wing fold underside
                    val leftFold = Path().apply {
                        moveTo(p(20f, 100f).x, p(20f, 100f).y)
                        lineTo(p(72f, 128f + wingFlap * 0.4f).x, p(72f, 128f + wingFlap * 0.4f).y)
                        quadraticTo(
                            p(84f, 156f + wingFlap * 0.4f).x, p(84f, 156f + wingFlap * 0.4f).y,
                            p(60f, 195f).x, p(60f, 195f).y
                        )
                        lineTo(p(15f, 200f).x, p(15f, 200f).y)
                        close()
                    }
                    drawPath(
                        path = leftFold,
                        brush = Brush.horizontalGradient(
                            colors = listOf(wingIce, LunariWingPaleBlue),
                            startX = ox + 28f * s,
                            endX = ox + 84f * s
                        )
                    )

                    // Right sky-blue wing fold underside
                    val rightFold = Path().apply {
                        moveTo(p(236f, 100f).x, p(236f, 100f).y)
                        lineTo(p(184f, 128f + wingFlap * 0.4f).x, p(184f, 128f + wingFlap * 0.4f).y)
                        quadraticTo(
                            p(172f, 156f + wingFlap * 0.4f).x, p(172f, 156f + wingFlap * 0.4f).y,
                            p(196f, 195f).x, p(196f, 195f).y
                        )
                        lineTo(p(242f, 200f).x, p(242f, 200f).y)
                        close()
                    }
                    drawPath(
                        path = rightFold,
                        brush = Brush.horizontalGradient(
                            colors = listOf(LunariWingPaleBlue, wingIce),
                            startX = ox + 172f * s,
                            endX = ox + 228f * s
                        )
                    )

                    // Royal Blue Dorsal Hood / Mantle sweeping over forehead & wings
                    val mantlePath = Path().apply {
                        moveTo(p(20f, 92f).x, p(20f, 92f).y)
                        lineTo(p(236f, 92f).x, p(236f, 92f).y)
                        lineTo(p(236f, 138f + wingFlap).x, p(236f, 138f + wingFlap).y)
                        cubicTo(
                            p(206f, 125f + wingFlap * 0.6f).x, p(206f, 125f + wingFlap * 0.6f).y,
                            p(188f, 166f).x, p(188f, 166f).y,
                            p(174f, 146f).x, p(174f, 146f).y
                        )
                        cubicTo(
                            p(160f, 125f).x, p(160f, 125f).y,
                            p(142f, 132f).x, p(142f, 132f).y,
                            p(128f, 156f).x, p(128f, 156f).y
                        )
                        cubicTo(
                            p(114f, 132f).x, p(114f, 132f).y,
                            p(96f, 125f).x, p(96f, 125f).y,
                            p(82f, 146f).x, p(82f, 146f).y
                        )
                        cubicTo(
                            p(68f, 166f).x, p(68f, 166f).y,
                            p(50f, 125f + wingFlap * 0.6f).x, p(50f, 125f + wingFlap * 0.6f).y,
                            p(20f, 138f + wingFlap).x, p(20f, 138f + wingFlap).y
                        )
                        close()
                    }
                    drawPath(
                        path = mantlePath,
                        brush = Brush.verticalGradient(
                            colors = listOf(mantleDeep, mantleMid, mantleGlow),
                            startY = oy + 104f * s,
                            endY = oy + 162f * s
                        )
                    )

                    // Glossy white streaks on right forehead
                    drawLine(
                        color = Color.White.copy(alpha = 0.85f),
                        start = p(135f, 117f),
                        end = p(162f, 124f),
                        strokeWidth = 3.2f * s,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.72f),
                        start = p(144f, 126f),
                        end = p(164f, 131f),
                        strokeWidth = 2.4f * s,
                        cap = StrokeCap.Round
                    )

                    // Soft blush glow in Happy / Excited / Listening
                    if (state == LunariAnimationState.HAPPY || state == LunariAnimationState.EXCITED) {
                        drawOval(
                            color = LunariCheekGlow.copy(alpha = 0.42f),
                            topLeft = p(74f, 158f),
                            size = Size(16f * horizontalPerspective * s, 9f * s)
                        )
                        drawOval(
                            color = LunariCheekGlow.copy(alpha = 0.42f),
                            topLeft = p(166f, 158f),
                            size = Size(16f * horizontalPerspective * s, 9f * s)
                        )
                    }
                }

                // Crisp Outer Navy Outline
                drawPath(
                    path = bodyPath,
                    color = LunariOutlineNavy,
                    style = Stroke(width = 6.5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Inner wing highlight curves (matching sprite sheet aesthetic)
                drawLine(
                    color = LunariBellyWhite.copy(alpha = 0.88f),
                    start = p(43f, lTipY + 8f),
                    end = p(56f, 152f + wingFlap * 0.5f),
                    strokeWidth = 2.8f * s,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = LunariBellyWhite.copy(alpha = 0.88f),
                    start = p(213f, rTipY + 8f),
                    end = p(200f, 152f + wingFlap * 0.5f),
                    strokeWidth = 2.8f * s,
                    cap = StrokeCap.Round
                )

                // C. Cheek Whisker Marks (2 cute navy ticks per cheek)
                drawCheekMarks(::p, s)

                // D. Expressive Eyes
                drawEyes(
                    state = state,
                    blinkClosure = blinkClosure,
                    gazeOffset = gazeOffset,
                    horizontalPerspective = horizontalPerspective,
                    s = s,
                    p = ::p
                )

                // E. Expressive Mouth (amplitude-reactive in SPEAKING)
                drawMouth(
                    state = state,
                    speechAmplitude = speechAmplitude,
                    s = s,
                    p = ::p
                )

                // F. Modular Lunari Studio Wardrobe Layers (non-intrusive over preserved silhouette)
                drawLunariOutfit(
                    outfit = customization.outfit,
                    p = ::p,
                    s = s,
                    wingFlap = wingFlap,
                    horizontalPerspective = horizontalPerspective
                )
                drawLunariBodyAccessory(
                    accessory = customization.bodyAccessory,
                    p = ::p,
                    s = s
                )
                drawLunariHat(
                    hat = customization.hat,
                    p = ::p,
                    s = s
                )
                drawLunariHeadAccessory(
                    accessory = customization.headAccessory,
                    p = ::p,
                    s = s
                )
            }
        }

        // 3. State-specific floating overlays + Lunari Studio ambient ornaments
        drawLunariOrnament(
            ornament = customization.ornament,
            ox = ox,
            oy = oy,
            s = s,
            wingPhase = wingPhase,
            floatPhase = floatPhase
        )
        if (showDecorations) {
            drawStateDecorations(
                state = state,
                ox = ox,
                oy = oy,
                s = s,
                floatPhase = floatPhase,
                wingPhase = wingPhase,
                speechAmplitude = speechAmplitude,
                bobY = bobY
            )
        }
    }
}

private fun DrawScope.drawCheekMarks(
    p: (Float, Float) -> Offset,
    s: Float
) {
    // Left cheek ticks
    drawLine(
        color = LunariOutlineNavy,
        start = p(76f, 162f),
        end = p(84f, 164f),
        strokeWidth = 3.2f * s,
        cap = StrokeCap.Round
    )
    drawLine(
        color = LunariOutlineNavy,
        start = p(79f, 169f),
        end = p(86f, 169f),
        strokeWidth = 3.0f * s,
        cap = StrokeCap.Round
    )
    // Right cheek ticks
    drawLine(
        color = LunariOutlineNavy,
        start = p(180f, 162f),
        end = p(172f, 164f),
        strokeWidth = 3.2f * s,
        cap = StrokeCap.Round
    )
    drawLine(
        color = LunariOutlineNavy,
        start = p(177f, 169f),
        end = p(170f, 169f),
        strokeWidth = 3.0f * s,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawEyes(
    state: LunariAnimationState,
    blinkClosure: Float,
    gazeOffset: Float,
    horizontalPerspective: Float,
    s: Float,
    p: (Float, Float) -> Offset
) {
    val leftEyeCenter = p(101f, 152f)
    val rightEyeCenter = p(155f, 152f)

    when (state) {
        LunariAnimationState.HAPPY -> {
            // Upward joyful arcs ◠ ◠
            drawHappyEyeArc(leftEyeCenter, 12.5f * horizontalPerspective * s, 9f * s, s)
            drawHappyEyeArc(rightEyeCenter, 12.5f * horizontalPerspective * s, 9f * s, s)
        }

        LunariAnimationState.EXCITED -> {
            // Cute energetic > < eyes
            drawExcitedChevron(leftEyeCenter, isLeft = true, sx = horizontalPerspective * s, s = s)
            drawExcitedChevron(rightEyeCenter, isLeft = false, sx = horizontalPerspective * s, s = s)
        }

        LunariAnimationState.LISTENING,
        LunariAnimationState.SLEEP -> {
            // Serene closed downward arcs ◡ ◡
            drawClosedCalmEye(leftEyeCenter, 12f * horizontalPerspective * s, 6.5f * s, s)
            drawClosedCalmEye(rightEyeCenter, 12f * horizontalPerspective * s, 6.5f * s, s)
        }

        LunariAnimationState.SAD -> {
            // Soft lowered eyes with gentle empathetic slant
            val eyeW = 19f * horizontalPerspective * s
            val eyeH = 21f * s
            drawOval(
                color = LunariOutlineNavy,
                topLeft = Offset(leftEyeCenter.x - eyeW / 2f, leftEyeCenter.y - eyeH / 2f + 2f * s),
                size = Size(eyeW, eyeH)
            )
            drawOval(
                color = LunariOutlineNavy,
                topLeft = Offset(rightEyeCenter.x - eyeW / 2f, rightEyeCenter.y - eyeH / 2f + 2f * s),
                size = Size(eyeW, eyeH)
            )
            // Soft watery catchlights
            drawCircle(
                color = Color.White,
                radius = 3.6f * s,
                center = Offset(leftEyeCenter.x - 2.5f * s, leftEyeCenter.y - 1f * s)
            )
            drawCircle(
                color = Color.White,
                radius = 3.6f * s,
                center = Offset(rightEyeCenter.x - 2.5f * s, rightEyeCenter.y - 1f * s)
            )
            // Gentle caring brow curve
            drawLine(
                color = LunariOutlineNavy,
                start = Offset(leftEyeCenter.x - 10f * s, leftEyeCenter.y - 11f * s),
                end = Offset(leftEyeCenter.x + 8f * s, leftEyeCenter.y - 15f * s),
                strokeWidth = 2.8f * s,
                cap = StrokeCap.Round
            )
            drawLine(
                color = LunariOutlineNavy,
                start = Offset(rightEyeCenter.x + 10f * s, rightEyeCenter.y - 11f * s),
                end = Offset(rightEyeCenter.x - 8f * s, rightEyeCenter.y - 15f * s),
                strokeWidth = 2.8f * s,
                cap = StrokeCap.Round
            )
        }

        else -> {
            // IDLE, SPIN, THINKING, SPEAKING, SURPRISED: Open expressive eyes with blink
            val openness = (1f - blinkClosure).coerceIn(0.08f, 1f)
            if (openness <= 0.16f) {
                drawClosedCalmEye(leftEyeCenter, 12f * horizontalPerspective * s, 5f * s, s)
                drawClosedCalmEye(rightEyeCenter, 12f * horizontalPerspective * s, 5f * s, s)
                return
            }
            val sizeBoost = if (state == LunariAnimationState.SURPRISED) 1.20f else 1.0f
            val gx = when (state) {
                LunariAnimationState.THINKING -> gazeOffset * 4.2f
                else -> 0f
            }
            val gy = when (state) {
                LunariAnimationState.THINKING -> -3.2f
                else -> 0f
            }

            val eyeW = 22f * sizeBoost * horizontalPerspective * s
            val eyeH = 26f * sizeBoost * openness * s
            listOf(leftEyeCenter, rightEyeCenter).forEach { center ->
                val cx = center.x + gx * s
                val cy = center.y + gy * s
                drawOval(
                    color = LunariOutlineNavy,
                    topLeft = Offset(cx - eyeW / 2f, cy - eyeH / 2f),
                    size = Size(eyeW, eyeH)
                )
                if (openness > 0.45f) {
                    // Main crisp white specular catchlight
                    drawCircle(
                        color = Color.White,
                        radius = (if (state == LunariAnimationState.SURPRISED) 4.6f else 3.8f) * s,
                        center = Offset(cx - 3.6f * horizontalPerspective * s, cy - 4.2f * openness * s)
                    )
                    // Secondary tiny sparkle dot
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f),
                        radius = 1.9f * s,
                        center = Offset(cx + 3.4f * horizontalPerspective * s, cy + 4.4f * openness * s)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawHappyEyeArc(center: Offset, rx: Float, ry: Float, s: Float) {
    val path = Path().apply {
        moveTo(center.x - rx, center.y + ry * 0.25f)
        quadraticTo(center.x, center.y - ry * 1.15f, center.x + rx, center.y + ry * 0.25f)
    }
    drawPath(
        path = path,
        color = LunariOutlineNavy,
        style = Stroke(width = 4.6f * s, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawClosedCalmEye(center: Offset, rx: Float, ry: Float, s: Float) {
    val path = Path().apply {
        moveTo(center.x - rx, center.y - ry * 0.2f)
        quadraticTo(center.x, center.y + ry * 1.15f, center.x + rx, center.y - ry * 0.2f)
    }
    drawPath(
        path = path,
        color = LunariOutlineNavy,
        style = Stroke(width = 4.2f * s, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawExcitedChevron(center: Offset, isLeft: Boolean, sx: Float, s: Float) {
    val dir = if (isLeft) 1f else -1f
    val path = Path().apply {
        moveTo(center.x - 8f * dir * sx, center.y - 7f * s)
        lineTo(center.x + 7f * dir * sx, center.y)
        lineTo(center.x - 8f * dir * sx, center.y + 7f * s)
    }
    drawPath(
        path = path,
        color = LunariOutlineNavy,
        style = Stroke(width = 4.5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawMouth(
    state: LunariAnimationState,
    speechAmplitude: Float,
    s: Float,
    p: (Float, Float) -> Offset
) {
    val m = p(128f, 169f)
    when (state) {
        LunariAnimationState.SPEAKING -> {
            val open = speechAmplitude.coerceIn(0f, 1f)
            if (open < 0.08f) {
                // Soft resting smile between syllables
                drawCuteCatMouth(m, s)
            } else {
                val mw = (11f + open * 7f) * s
                val mh = (4f + open * 13f) * s
                val mouthPath = Path().apply {
                    moveTo(m.x - mw, m.y - 1f * s)
                    lineTo(m.x + mw, m.y - 1f * s)
                    cubicTo(
                        m.x + mw, m.y + mh,
                        m.x - mw, m.y + mh,
                        m.x - mw, m.y - 1f * s
                    )
                    close()
                }
                drawPath(mouthPath, color = LunariOutlineNavy)
                // Warm tongue accent when open
                if (open > 0.25f) {
                    drawOval(
                        color = LunariMouthInterior,
                        topLeft = Offset(m.x - mw * 0.55f, m.y + mh * 0.24f),
                        size = Size(mw * 1.1f, mh * 0.44f)
                    )
                }
            }
        }

        LunariAnimationState.HAPPY,
        LunariAnimationState.EXCITED -> {
            val mw = (if (state == LunariAnimationState.EXCITED) 13f else 11f) * s
            val mh = (if (state == LunariAnimationState.EXCITED) 13f else 10f) * s
            val mouthPath = Path().apply {
                moveTo(m.x - mw, m.y - 1f * s)
                lineTo(m.x + mw, m.y - 1f * s)
                cubicTo(
                    m.x + mw, m.y + mh,
                    m.x - mw, m.y + mh,
                    m.x - mw, m.y - 1f * s
                )
                close()
            }
            drawPath(mouthPath, color = LunariOutlineNavy)
            drawOval(
                color = LunariMouthInterior,
                topLeft = Offset(m.x - mw * 0.55f, m.y + mh * 0.25f),
                size = Size(mw * 1.1f, mh * 0.42f)
            )
        }

        LunariAnimationState.SURPRISED -> {
            drawCircle(
                color = LunariOutlineNavy,
                radius = 5.5f * s,
                center = Offset(m.x, m.y + 3f * s)
            )
            drawCircle(
                color = LunariMouthInterior,
                radius = 2.8f * s,
                center = Offset(m.x, m.y + 3.5f * s)
            )
        }

        LunariAnimationState.SAD -> {
            val path = Path().apply {
                moveTo(m.x - 8f * s, m.y + 5f * s)
                quadraticTo(m.x, m.y - 1.5f * s, m.x + 8f * s, m.y + 5f * s)
            }
            drawPath(
                path = path,
                color = LunariOutlineNavy,
                style = Stroke(width = 3.2f * s, cap = StrokeCap.Round)
            )
        }

        else -> {
            drawCuteCatMouth(m, s)
        }
    }
}

private fun DrawScope.drawCuteCatMouth(m: Offset, s: Float) {
    val path = Path().apply {
        moveTo(m.x - 9f * s, m.y)
        quadraticTo(m.x - 4.5f * s, m.y + 5f * s, m.x, m.y + 0.8f * s)
        quadraticTo(m.x + 4.5f * s, m.y + 5f * s, m.x + 9f * s, m.y)
    }
    drawPath(
        path = path,
        color = LunariOutlineNavy,
        style = Stroke(width = 3.2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawCelestialOrbitUnderlay(
    ox: Float,
    oy: Float,
    s: Float,
    wingPhase: Float,
    state: LunariAnimationState
) {
    val orbitCenter = Offset(ox + 128f * s, oy + 206f * s)
    val rx = 92f * s
    val ry = 18f * s

    // Soft glowing floor reflection pool
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(LunariOrbitCyan.copy(alpha = 0.30f), Color.Transparent),
            center = orbitCenter,
            radius = rx
        ),
        topLeft = Offset(orbitCenter.x - rx, orbitCenter.y - ry),
        size = Size(rx * 2f, ry * 2f)
    )

    // Smooth curved orbit arc (matching Image 1 & 2)
    val sweepStart = (wingPhase * 360f) % 360f
    drawArc(
        color = Color.White.copy(alpha = if (state == LunariAnimationState.HAPPY || state == LunariAnimationState.EXCITED) 0.85f else 0.62f),
        startAngle = 12f,
        sweepAngle = 156f,
        useCenter = false,
        topLeft = Offset(orbitCenter.x - rx, orbitCenter.y - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(width = 2.6f * s, cap = StrokeCap.Round)
    )

    // Orbiting little glowing star bead
    val angleRad = ((sweepStart) * PI / 180.0).toFloat()
    val beadX = orbitCenter.x + cos(angleRad) * rx
    val beadY = orbitCenter.y + sin(angleRad) * ry
    drawCircle(
        color = Color.White.copy(alpha = 0.90f),
        radius = 3.6f * s,
        center = Offset(beadX, beadY)
    )
}

private fun DrawScope.drawSpinOrbitRings(ox: Float, oy: Float, s: Float, spinProgress: Float) {
    val center = Offset(ox + 128f * s, oy + 150f * s)
    val alpha = sin(spinProgress * PI.toFloat()).coerceIn(0f, 1f)
    drawArc(
        color = LunariOrbitCyan.copy(alpha = 0.85f * alpha),
        startAngle = spinProgress * 540f,
        sweepAngle = 210f,
        useCenter = false,
        topLeft = Offset(center.x - 102f * s, center.y - 36f * s),
        size = Size(204f * s, 72f * s),
        style = Stroke(width = 4.2f * s, cap = StrokeCap.Round)
    )
    drawArc(
        color = Color.White.copy(alpha = 0.80f * alpha),
        startAngle = spinProgress * 540f + 160f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(center.x - 86f * s, center.y - 24f * s),
        size = Size(172f * s, 48f * s),
        style = Stroke(width = 3f * s, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawSleepCloudCushion(ox: Float, oy: Float, s: Float, floatPhase: Float) {
    val shift = floatPhase * 4f * s
    val cloudColor = LunariWingPaleBlue.copy(alpha = 0.88f)
    drawOval(
        color = cloudColor,
        topLeft = Offset(ox + 34f * s + shift, oy + 186f * s),
        size = Size(82f * s, 36f * s)
    )
    drawOval(
        color = Color.White.copy(alpha = 0.92f),
        topLeft = Offset(ox + 68f * s + shift, oy + 178f * s),
        size = Size(118f * s, 44f * s)
    )
    drawOval(
        color = cloudColor,
        topLeft = Offset(ox + 138f * s + shift, oy + 187f * s),
        size = Size(84f * s, 35f * s)
    )
}

private fun DrawScope.drawSoftShadowPool(ox: Float, oy: Float, s: Float, color: Color) {
    drawOval(
        color = color,
        topLeft = Offset(ox + 50f * s, oy + 196f * s),
        size = Size(156f * s, 26f * s)
    )
}

private fun DrawScope.drawStateDecorations(
    state: LunariAnimationState,
    ox: Float,
    oy: Float,
    s: Float,
    floatPhase: Float,
    wingPhase: Float,
    speechAmplitude: Float,
    bobY: Float
) {
    when (state) {
        LunariAnimationState.IDLE -> {
            drawFourPointStar(
                center = Offset(ox + 214f * s, oy + 62f * s + floatPhase * 3f * s),
                radius = 7f * s,
                color = LunariStarWhite.copy(alpha = 0.65f + 0.35f * abs(floatPhase))
            )
            drawFourPointStar(
                center = Offset(ox + 38f * s, oy + 82f * s - floatPhase * 2f * s),
                radius = 5f * s,
                color = LunariOrbitCyan.copy(alpha = 0.75f)
            )
        }

        LunariAnimationState.LISTENING,
        LunariAnimationState.SPEAKING -> {
            val energy = (0.35f + speechAmplitude * 0.65f).coerceIn(0.3f, 1f)
            val barColor = if (state == LunariAnimationState.LISTENING) LunariOrbitCyan else Color.White
            val heights = listOf(14f, 24f, 16f)
            heights.forEachIndexed { idx, h ->
                val pulse = 0.65f + 0.35f * abs(sin(wingPhase * 2f * PI.toFloat() + idx * 0.9f))
                val bh = h * energy * pulse * s
                val lx = ox + (14f + idx * 7f) * s
                val rx = ox + (242f - idx * 7f) * s
                val cy = oy + (142f + bobY * 0.5f) * s
                drawLine(
                    color = barColor.copy(alpha = 0.85f),
                    start = Offset(lx, cy - bh / 2f),
                    end = Offset(lx, cy + bh / 2f),
                    strokeWidth = 3.2f * s,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = barColor.copy(alpha = 0.85f),
                    start = Offset(rx, cy - bh / 2f),
                    end = Offset(rx, cy + bh / 2f),
                    strokeWidth = 3.2f * s,
                    cap = StrokeCap.Round
                )
            }
        }

        LunariAnimationState.HAPPY,
        LunariAnimationState.EXCITED -> {
            val sparkleAlpha = 0.7f + 0.3f * abs(sin(wingPhase * PI.toFloat()))
            drawFourPointStar(Offset(ox + 34f * s, oy + 62f * s), 9.5f * s, LunariStarWhite.copy(alpha = sparkleAlpha))
            drawFourPointStar(Offset(ox + 220f * s, oy + 54f * s), 11f * s, LunariStarWhite.copy(alpha = sparkleAlpha))
            drawFourPointStar(Offset(ox + 210f * s, oy + 96f * s), 6.5f * s, LunariOrbitCyan.copy(alpha = sparkleAlpha))
            if (state == LunariAnimationState.EXCITED) {
                drawFourPointStar(Offset(ox + 48f * s, oy + 100f * s), 7f * s, Color(0xFFFFE58F))
            }
        }

        LunariAnimationState.SURPRISED -> {
            // Crisp !! marks on top right
            val dy = -abs(floatPhase) * 3f * s
            listOf(0f to -8f, 12f to 10f).forEach { (dx, rot) ->
                val x = ox + (192f + dx) * s
                val y = oy + 52f * s + dy
                rotate(rot, pivot = Offset(x, y)) {
                    drawLine(
                        color = LunariStarWhite,
                        start = Offset(x, y - 12f * s),
                        end = Offset(x, y + 4f * s),
                        strokeWidth = 4.5f * s,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = LunariStarWhite,
                        radius = 2.6f * s,
                        center = Offset(x, y + 11f * s)
                    )
                }
            }
        }

        LunariAnimationState.SAD -> {
            // Subtle soft rain/mist dashes
            val dropOffset = (wingPhase * 12f) * s
            listOf(50f to 62f, 205f to 68f).forEach { (x, y) ->
                drawLine(
                    color = LunariLavenderMist.copy(alpha = 0.65f),
                    start = Offset(ox + x * s, oy + y * s + dropOffset),
                    end = Offset(ox + x * s, oy + (y + 11f) * s + dropOffset),
                    strokeWidth = 2.4f * s,
                    cap = StrokeCap.Round
                )
            }
        }

        else -> Unit
    }
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color
) {
    val inner = radius * 0.28f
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
