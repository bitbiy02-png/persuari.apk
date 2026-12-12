package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.*

enum class PaperTool(val label: String, val defaultWidth: Float, val alpha: Float) {
    PENCIL("Pensil", 4.5f, 0.9f),
    PEN("Pena", 8f, 1f),
    MARKER("Spidol", 16f, 0.88f),
    BRUSH("Kuas", 24f, 0.42f),
    ERASER("Penghapus", 28f, 1f)
}

data class SketchStroke(
    val points: List<Offset>,
    val color: Color,
    val strokeWidth: Float,
    val alpha: Float = 1f
)

@Composable
fun SketchbookScreen(
    isBusy: Boolean,
    onSaveSketch: (title: String, note: String, bitmap: Bitmap) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedTool by remember { mutableStateOf(PaperTool.PEN) }
    var selectedColor by remember { mutableStateOf(Color(0xFF1B2026)) }
    var strokes by remember { mutableStateOf<List<SketchStroke>>(emptyList()) }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(800, 800)) }

    // Reference 4 Paper Tools swatch palette
    val palette = listOf(
        Color(0xFFD64B34), // Terracotta Vermilion
        Color(0xFFF2BC2B), // Ochre Yellow
        Color(0xFFF3ECE0), // Warm Cream
        Color(0xFF1B2026), // Charcoal Ink
        Color(0xFF2B4B6B), // Slate Navy
        Color(0xFF6B8E7E), // Sage
        Color(0xFFB7D3D1)  // Mist Aqua
    )

    val activeStrokeColor = if (selectedTool == PaperTool.ERASER) SketchPaperWhite else selectedColor
    val activeStrokeWidth = selectedTool.defaultWidth
    val activeAlpha = selectedTool.alpha

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SketchPaperWhite)
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Reference 4 minimalist Paper canvas top bar (X left, Undo/Clear/Save right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tutup kanvas",
                        tint = InkCharcoal
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Judul sketsa...") },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .testTag("sketch_title_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = InkCharcoal,
                        unfocusedTextColor = InkCharcoal,
                        focusedBorderColor = HairlineBorder,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = PaperCreamBg,
                        unfocusedContainerColor = PaperCreamBg.copy(alpha = 0.7f),
                        cursorColor = Terracotta
                    )
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) },
                        enabled = strokes.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = "Urungkan",
                            tint = if (strokes.isNotEmpty()) InkCharcoal else InkMuted.copy(alpha = 0.4f)
                        )
                    }
                    IconButton(
                        onClick = { strokes = emptyList() },
                        enabled = strokes.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Bersihkan",
                            tint = if (strokes.isNotEmpty()) InkError else InkMuted.copy(alpha = 0.4f)
                        )
                    }
                    FilledIconButton(
                        onClick = {
                            val width = canvasSize.width.coerceAtLeast(600)
                            val height = canvasSize.height.coerceAtLeast(600)
                            val bitmap = renderSketchToBitmap(width, height, strokes)
                            onSaveSketch(title, note, bitmap)
                        },
                        enabled = !isBusy && strokes.isNotEmpty(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Terracotta,
                            contentColor = Color.White,
                            disabledContainerColor = SandSurface,
                            disabledContentColor = InkMuted
                        ),
                        modifier = Modifier.testTag("save_sketch_button")
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = "Simpan sketsa")
                    }
                }
            }

            // Full-bleed Warm Paper Drawing Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(activeStrokeColor, activeStrokeWidth, activeAlpha) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    activePoints = listOf(offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    activePoints = activePoints + change.position
                                },
                                onDragEnd = {
                                    if (activePoints.isNotEmpty()) {
                                        strokes = strokes + SketchStroke(
                                            points = activePoints,
                                            color = activeStrokeColor,
                                            strokeWidth = activeStrokeWidth,
                                            alpha = activeAlpha
                                        )
                                        activePoints = emptyList()
                                    }
                                },
                                onDragCancel = {
                                    activePoints = emptyList()
                                }
                            )
                        }
                ) {
                    fun drawStroke(stroke: SketchStroke) {
                        val c = stroke.color.copy(alpha = stroke.alpha)
                        if (stroke.points.size == 1) {
                            drawCircle(
                                color = c,
                                radius = stroke.strokeWidth / 2f,
                                center = stroke.points.first()
                            )
                        } else if (stroke.points.size > 1) {
                            val path = Path().apply {
                                moveTo(stroke.points.first().x, stroke.points.first().y)
                                for (i in 1 until stroke.points.size) {
                                    lineTo(stroke.points[i].x, stroke.points[i].y)
                                }
                            }
                            drawPath(
                                path = path,
                                color = c,
                                style = Stroke(
                                    width = stroke.strokeWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    strokes.forEach { drawStroke(it) }
                    if (activePoints.isNotEmpty()) {
                        drawStroke(SketchStroke(activePoints, activeStrokeColor, activeStrokeWidth, activeAlpha))
                    }
                }

                // Optional subtle note field floating lightly above tray if user wants caption
                if (strokes.isEmpty()) {
                    Text(
                        text = "Sentuh kanvas kertas untuk mulai menggambar",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            // Reference 4 Paper Tools Dark Charcoal Dock Tray
            Surface(
                color = SketchTrayDark,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Color Swatches Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        palette.forEach { color ->
                            val isSelected = selectedColor == color && selectedTool != PaperTool.ERASER
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 32.dp else 28.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        selectedColor = color
                                        if (selectedTool == PaperTool.ERASER) {
                                            selectedTool = PaperTool.PEN
                                        }
                                    }
                            )
                        }
                    }

                    // Tactile Drawing Tools Row (Pencil, Pen, Marker, Brush, Eraser)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(64.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        PaperTool.entries.forEach { tool ->
                            val isSelected = selectedTool == tool
                            val liftOffset by animateDpAsState(
                                targetValue = if (isSelected) (-8).dp else 0.dp,
                                label = "toolLift"
                            )
                            Column(
                                modifier = Modifier
                                    .offset(y = liftOffset)
                                    .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                    .clickable { selectedTool = tool }
                                    .padding(horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                PaperToolIconCanvas(
                                    tool = tool,
                                    tintColor = if (tool == PaperTool.ERASER) Color(0xFFD9D5CC) else selectedColor,
                                    modifier = Modifier.size(width = 30.dp, height = 46.dp)
                                )
                                Text(
                                    text = tool.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.5f)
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
private fun PaperToolIconCanvas(
    tool: PaperTool,
    tintColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (tool) {
            PaperTool.PENCIL -> {
                val tip = Path().apply {
                    moveTo(w * 0.5f, 2f)
                    lineTo(w * 0.78f, h * 0.36f)
                    lineTo(w * 0.22f, h * 0.36f)
                    close()
                }
                drawPath(tip, Color(0xFFE6CEAE))
                drawCircle(tintColor, radius = 3.5f, center = Offset(w * 0.5f, 6f))
                drawRoundRect(
                    color = Color(0xFF9F4E35),
                    topLeft = Offset(w * 0.22f, h * 0.36f),
                    size = Size(w * 0.56f, h * 0.64f),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
            PaperTool.PEN -> {
                val nib = Path().apply {
                    moveTo(w * 0.5f, 2f)
                    lineTo(w * 0.72f, h * 0.34f)
                    lineTo(w * 0.28f, h * 0.34f)
                    close()
                }
                drawPath(nib, tintColor)
                drawRoundRect(
                    color = Color(0xFF474C52),
                    topLeft = Offset(w * 0.24f, h * 0.34f),
                    size = Size(w * 0.52f, h * 0.66f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
            PaperTool.MARKER -> {
                drawRoundRect(
                    color = tintColor,
                    topLeft = Offset(w * 0.32f, 4f),
                    size = Size(w * 0.36f, h * 0.22f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                drawRoundRect(
                    color = Color(0xFF3E4A4D),
                    topLeft = Offset(w * 0.18f, h * 0.26f),
                    size = Size(w * 0.64f, h * 0.74f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
            PaperTool.BRUSH -> {
                val bristles = Path().apply {
                    moveTo(w * 0.5f, 2f)
                    quadraticTo(w * 0.85f, h * 0.28f, w * 0.7f, h * 0.44f)
                    lineTo(w * 0.3f, h * 0.44f)
                    quadraticTo(w * 0.15f, h * 0.28f, w * 0.5f, 2f)
                    close()
                }
                drawPath(bristles, Color(0xFFF7F3EC))
                drawCircle(tintColor.copy(alpha = 0.8f), radius = w * 0.16f, center = Offset(w * 0.5f, h * 0.18f))
                drawRect(
                    color = Color(0xFFB5B9BF),
                    topLeft = Offset(w * 0.28f, h * 0.44f),
                    size = Size(w * 0.44f, h * 0.56f)
                )
            }
            PaperTool.ERASER -> {
                drawRoundRect(
                    color = Color(0xFFD6D2CA),
                    topLeft = Offset(w * 0.16f, 8f),
                    size = Size(w * 0.68f, h * 0.36f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = Color(0xFF535B63),
                    topLeft = Offset(w * 0.14f, h * 0.42f),
                    size = Size(w * 0.72f, h * 0.58f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}

private fun renderSketchToBitmap(
    width: Int,
    height: Int,
    strokes: List<SketchStroke>
): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.parseColor("#FAF8F4"))

    val paint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    strokes.forEach { stroke ->
        paint.color = stroke.color.copy(alpha = stroke.alpha).toArgb()
        paint.strokeWidth = stroke.strokeWidth
        if (stroke.points.size == 1) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(stroke.points[0].x, stroke.points[0].y, stroke.strokeWidth / 2f, paint)
            paint.style = Paint.Style.STROKE
        } else if (stroke.points.size > 1) {
            val path = AndroidPath().apply {
                moveTo(stroke.points[0].x, stroke.points[0].y)
                for (i in 1 until stroke.points.size) {
                    lineTo(stroke.points[i].x, stroke.points[i].y)
                }
            }
            canvas.drawPath(path, paint)
        }
    }
    return bitmap
}
