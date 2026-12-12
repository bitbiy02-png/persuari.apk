package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.example.ui.components.BoundedAsyncImage
import com.example.ui.components.RichTextCodec
import com.example.ui.theme.PlayfairDisplayFamily
import java.io.File
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

@Composable
fun FreeformCanvasViewport(
    controller: FreeformCanvasController,
    onViewportSizeChanged: (Size) -> Unit,
    readOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val viewConfiguration = androidx.compose.ui.platform.LocalViewConfiguration.current
    val paper = controller.document.paperStyle
    val sortedElements = remember(controller.document.elements) {
        controller.document.elements.sortedBy { it.zIndex }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(paper.canvasHex))
            .clipToBounds()
            .onSizeChanged { onViewportSizeChanged(it.toSize()) }
            .then(
                if (readOnly) {
                    Modifier.pointerInput(density) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    controller.applyPinchZoomAndPan(centroid, zoomChange, panChange, density)
                                    event.changes.forEach { it.consume() }
                                } else if (pressedCount == 1) {
                                    val panChange = event.calculatePan()
                                    if (panChange != Offset.Zero) {
                                        controller.panBy(panChange, density)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                } else {
                    Modifier.pointerInput(controller.activeTool, density) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downPos = down.position
                            var currentPos = downPos
                            var movedBeyondSlop = false
                            var switchedToMultiTouch = false
                            val tool = controller.activeTool
                            var beforeSnapshot: FreeformCanvasDocument? = null

                            if (tool == CanvasToolMode.PEN || tool == CanvasToolMode.HIGHLIGHTER) {
                                controller.clearSelection(cleanupBlankText = true)
                                controller.startStroke(controller.screenToCanvas(downPos, density))
                            } else if (tool == CanvasToolMode.ERASER) {
                                beforeSnapshot = controller.captureSnapshot()
                                controller.eraseAt(controller.screenToCanvas(downPos, density))
                            } else if (tool == CanvasToolMode.LASSO) {
                                controller.startLasso(controller.screenToCanvas(downPos, density))
                            }

                            var releasedCleanly = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size >= 2) {
                                    if (!switchedToMultiTouch) {
                                        switchedToMultiTouch = true
                                        controller.cancelActiveStroke()
                                    }
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    val centroid = event.calculateCentroid(useCurrent = false)
                                    controller.applyPinchZoomAndPan(centroid, zoomChange, panChange, density)
                                    event.changes.forEach { it.consume() }
                                } else if (pressed.size == 1 && !switchedToMultiTouch) {
                                    val change = pressed.first()
                                    val delta = change.positionChange()
                                    currentPos = change.position
                                    if (!movedBeyondSlop &&
                                        hypot(
                                            (currentPos.x - downPos.x).toDouble(),
                                            (currentPos.y - downPos.y).toDouble()
                                        ) > viewConfiguration.touchSlop
                                    ) {
                                        movedBeyondSlop = true
                                    }

                                    when (tool) {
                                        CanvasToolMode.PEN, CanvasToolMode.HIGHLIGHTER -> {
                                            controller.appendStrokePoint(controller.screenToCanvas(currentPos, density))
                                            change.consume()
                                        }

                                        CanvasToolMode.ERASER -> {
                                            controller.eraseAt(controller.screenToCanvas(currentPos, density))
                                            change.consume()
                                        }

                                        CanvasToolMode.LASSO -> {
                                            controller.appendLassoPoint(controller.screenToCanvas(currentPos, density))
                                            change.consume()
                                        }

                                        CanvasToolMode.SELECT, CanvasToolMode.TEXT -> {
                                            if (movedBeyondSlop && delta != Offset.Zero) {
                                                controller.panBy(delta, density)
                                                change.consume()
                                            }
                                        }
                                    }
                                }

                                if (event.changes.none { it.pressed }) {
                                    releasedCleanly = true
                                    break
                                }
                            }

                            if (!switchedToMultiTouch && releasedCleanly) {
                                when (tool) {
                                    CanvasToolMode.PEN, CanvasToolMode.HIGHLIGHTER -> {
                                        controller.finishStroke()
                                    }

                                    CanvasToolMode.ERASER -> {
                                        beforeSnapshot?.let { controller.commitBatchChange(it) }
                                    }

                                    CanvasToolMode.LASSO -> {
                                        controller.finishLasso()
                                    }

                                    CanvasToolMode.SELECT, CanvasToolMode.TEXT -> {
                                        if (!movedBeyondSlop) {
                                            val hadActive = controller.selectedElementId != null ||
                                                controller.editingElementId != null
                                            if (hadActive) {
                                                controller.clearSelection(cleanupBlankText = true)
                                            } else {
                                                val canvasPt = controller.screenToCanvas(downPos, density)
                                                controller.addTextElementAt(canvasPt, enterEditMode = true)
                                            }
                                        }
                                    }
                                }
                            } else if (switchedToMultiTouch) {
                                controller.cancelActiveStroke()
                                beforeSnapshot?.let { controller.commitBatchChange(it) }
                            }
                        }
                    }
                }
            )
            .testTag("freeform_canvas_viewport")
    ) {
        // Infinite-feeling dot or grid background synchronized with zoom & pan
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPaperPattern(
                paperStyle = paper,
                zoom = controller.zoom,
                panOffset = controller.panOffset,
                density = density
            )
        }

        // Transformed workspace layer (1dp = 1 logical canvas unit at zoom = 1f)
        Box(
            modifier = Modifier
                .size(
                    width = controller.document.canvasWidth.dp,
                    height = controller.document.canvasHeight.dp
                )
                .graphicsLayer {
                    translationX = controller.panOffset.x
                    translationY = controller.panOffset.y
                    scaleX = controller.zoom
                    scaleY = controller.zoom
                    transformOrigin = TransformOrigin(0f, 0f)
                }
        ) {
            // Subtle workspace boundary guide
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    color = Color(paper.dotOrGridHex).copy(alpha = 0.35f),
                    style = Stroke(width = 1.5f * density)
                )
            }

            // Render vector DrawingElements smoothly
            Canvas(modifier = Modifier.fillMaxSize()) {
                sortedElements.filterIsInstance<DrawingElement>().forEach { drawing ->
                    drawing.strokes.forEach { stroke ->
                        drawCanvasStroke(stroke, density)
                    }
                }
                if (controller.activeDrawingPoints.isNotEmpty()) {
                    val isHighlighter = controller.activeTool == CanvasToolMode.HIGHLIGHTER
                    drawCanvasStroke(
                        CanvasStroke(
                            points = controller.activeDrawingPoints,
                            colorHex = if (isHighlighter) controller.highlighterColorHex else controller.penColorHex,
                            strokeWidth = if (isHighlighter) controller.highlighterStrokeWidth else controller.penStrokeWidth,
                            alpha = if (isHighlighter) 0.36f else 1f,
                            isHighlighter = isHighlighter
                        ),
                        density = density
                    )
                }
                if (controller.activeLassoPoints.size > 1) {
                    val path = Path().apply {
                        moveTo(controller.activeLassoPoints.first().x * density, controller.activeLassoPoints.first().y * density)
                        controller.activeLassoPoints.drop(1).forEach { pt ->
                            lineTo(pt.x * density, pt.y * density)
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFF60A5FA),
                        style = Stroke(
                            width = 2.5f * density,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                        )
                    )
                }
            }

            // Interactive positioned elements
            sortedElements.forEach { element ->
                key(element.id) {
                    val isSelected = !readOnly && controller.selectedElementId == element.id
                    val isEditing = !readOnly && controller.editingElementId == element.id
                    CanvasElementWrapper(
                        element = element,
                        isSelected = isSelected,
                        isEditing = isEditing,
                        readOnly = readOnly,
                        paperIsDark = paper.isDark,
                        zoom = controller.zoom,
                        density = density,
                        onSelect = { enterEdit ->
                            controller.selectElement(element.id, startEditingIfText = enterEdit)
                        },
                        onMoveStart = { controller.captureSnapshot() },
                        onMoveDelta = { deltaCanvas ->
                            controller.moveElementBy(element.id, deltaCanvas, recordHistory = false)
                        },
                        onMoveEnd = { before ->
                            controller.commitBatchChange(before)
                        },
                        onResizeStart = { controller.captureSnapshot() },
                        onResizeTo = { newW, newH, newX, newY ->
                            controller.resizeElement(element.id, newW, newH, newX, newY, recordHistory = false)
                        },
                        onResizeEnd = { before ->
                            controller.commitBatchChange(before)
                        },
                        onRotateStart = { controller.captureSnapshot() },
                        onRotateBy = { degDelta ->
                            controller.rotateElementBy(element.id, degDelta, recordHistory = false)
                        },
                        onRotateEnd = { before ->
                            controller.commitBatchChange(before)
                        },
                        onUpdateTextElement = { updated ->
                            controller.updateElement(element.id, recordHistory = true) { updated }
                        },
                        onUpdateNoteCard = { updated ->
                            controller.updateElement(element.id, recordHistory = true) { updated }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CanvasElementWrapper(
    element: CanvasElement,
    isSelected: Boolean,
    isEditing: Boolean,
    readOnly: Boolean,
    paperIsDark: Boolean,
    zoom: Float,
    density: Float,
    onSelect: (enterEdit: Boolean) -> Unit,
    onMoveStart: () -> FreeformCanvasDocument,
    onMoveDelta: (Offset) -> Unit,
    onMoveEnd: (FreeformCanvasDocument) -> Unit,
    onResizeStart: () -> FreeformCanvasDocument,
    onResizeTo: (newW: Float, newH: Float, newX: Float?, newY: Float?) -> Unit,
    onResizeEnd: (FreeformCanvasDocument) -> Unit,
    onRotateStart: () -> FreeformCanvasDocument,
    onRotateBy: (Float) -> Unit,
    onRotateEnd: (FreeformCanvasDocument) -> Unit,
    onUpdateTextElement: (TextElement) -> Unit,
    onUpdateNoteCard: (NoteCardElement) -> Unit
) {
    // Do NOT intercept DrawingElement unless selected so drawing strokes can overlap freely
    if (element is DrawingElement && !isSelected) return

    val elementTag = when (element) {
        is TextElement -> "canvas_text_${element.id}"
        is ImageElement -> "canvas_image_${element.id}"
        is NoteCardElement -> "canvas_notecard_${element.id}"
        is StickerElement -> "canvas_sticker_${element.id}"
        is DrawingElement -> "canvas_drawing_${element.id}"
    }

    Box(
        modifier = Modifier
            .offset(x = element.x.dp, y = element.y.dp)
            .size(width = element.width.dp, height = element.height.dp)
            .graphicsLayer {
                rotationZ = element.rotationDegrees
            }
            .testTag(elementTag)
            .then(
                if (readOnly || isEditing) {
                    // Disable drag when actively editing text so typing and cursor selection never trigger drags
                    Modifier
                } else {
                    Modifier
                        .pointerInput(element.id) {
                            detectTapGestures(
                                onTap = {
                                    if (isSelected && (element is TextElement || element is NoteCardElement)) {
                                        onSelect(true)
                                    } else {
                                        onSelect(false)
                                    }
                                },
                                onDoubleTap = {
                                    if (element is TextElement || element is NoteCardElement) {
                                        onSelect(true)
                                    } else {
                                        onSelect(false)
                                    }
                                }
                            )
                        }
                        .pointerInput(element.id, zoom, density) {
                            var beforeSnapshot: FreeformCanvasDocument? = null
                            detectDragGestures(
                                onDragStart = {
                                    onSelect(false)
                                    beforeSnapshot = onMoveStart()
                                },
                                onDrag = { change, dragAmountPx ->
                                    change.consume()
                                    val scale = (zoom * density).coerceAtLeast(0.05f)
                                    onMoveDelta(Offset(dragAmountPx.x / scale, dragAmountPx.y / scale))
                                },
                                onDragEnd = {
                                    beforeSnapshot?.let(onMoveEnd)
                                    beforeSnapshot = null
                                },
                                onDragCancel = {
                                    beforeSnapshot = null
                                }
                            )
                        }
                }
            )
    ) {
        // Element Content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 1.6.dp,
                            color = Color(0xFF60A5FA),
                            shape = RoundedCornerShape(10.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            when (element) {
                is TextElement -> TextCanvasNode(
                    element = element,
                    isEditing = isEditing,
                    paperIsDark = paperIsDark,
                    onUpdate = onUpdateTextElement
                )

                is ImageElement -> ImageCanvasNode(
                    element = element,
                    paperIsDark = paperIsDark
                )

                is NoteCardElement -> NoteCardCanvasNode(
                    element = element,
                    isEditing = isEditing,
                    onUpdate = onUpdateNoteCard
                )

                is StickerElement -> StickerCanvasNode(element = element)

                is DrawingElement -> {
                    // Strokes are already rendered on the main Drawing Canvas layer; wrapper provides selection bounds
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }

        // Selection Handles (Corner resize + rotation)
        if (isSelected && !isEditing) {
            // SE Corner Resize Handle
            var resizeBefore by remember { mutableStateOf<FreeformCanvasDocument?>(null) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 8.dp, y = 8.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF60A5FA))
                    .border(2.dp, Color(0xFF0F131A), CircleShape)
                    .pointerInput(element.id, zoom, density) {
                        detectDragGestures(
                            onDragStart = { resizeBefore = onResizeStart() },
                            onDrag = { change, dragPx ->
                                change.consume()
                                val scale = (zoom * density).coerceAtLeast(0.05f)
                                val dw = dragPx.x / scale
                                val dh = dragPx.y / scale
                                onResizeTo(element.width + dw, element.height + dh, null, null)
                            },
                            onDragEnd = {
                                resizeBefore?.let(onResizeEnd)
                                resizeBefore = null
                            },
                            onDragCancel = { resizeBefore = null }
                        )
                    }
                    .testTag("resize_handle_${element.id}")
            )

            // NE Width/Top Corner Resize Handle
            var neBefore by remember { mutableStateOf<FreeformCanvasDocument?>(null) }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 7.dp, y = (-7).dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, Color(0xFF60A5FA), CircleShape)
                    .pointerInput(element.id, zoom, density) {
                        detectDragGestures(
                            onDragStart = { neBefore = onResizeStart() },
                            onDrag = { change, dragPx ->
                                change.consume()
                                val scale = (zoom * density).coerceAtLeast(0.05f)
                                val dw = dragPx.x / scale
                                val dh = dragPx.y / scale
                                val newH = (element.height - dh).coerceAtLeast(52f)
                                val actualDeltaH = element.height - newH
                                onResizeTo(element.width + dw, newH, null, element.y + actualDeltaH)
                            },
                            onDragEnd = {
                                neBefore?.let(onResizeEnd)
                                neBefore = null
                            },
                            onDragCancel = { neBefore = null }
                        )
                    }
            )

            // SW Corner Resize Handle
            var swBefore by remember { mutableStateOf<FreeformCanvasDocument?>(null) }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-7).dp, y = 7.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, Color(0xFF60A5FA), CircleShape)
                    .pointerInput(element.id, zoom, density) {
                        detectDragGestures(
                            onDragStart = { swBefore = onResizeStart() },
                            onDrag = { change, dragPx ->
                                change.consume()
                                val scale = (zoom * density).coerceAtLeast(0.05f)
                                val dw = dragPx.x / scale
                                val dh = dragPx.y / scale
                                val newW = (element.width - dw).coerceAtLeast(72f)
                                val actualDeltaW = element.width - newW
                                onResizeTo(newW, element.height + dh, element.x + actualDeltaW, null)
                            },
                            onDragEnd = {
                                swBefore?.let(onResizeEnd)
                                swBefore = null
                            },
                            onDragCancel = { swBefore = null }
                        )
                    }
            )

            // Top Center Rotation Handle
            var rotBefore by remember { mutableStateOf<FreeformCanvasDocument?>(null) }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-24).dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1F2937))
                    .border(1.5.dp, Color(0xFF60A5FA), CircleShape)
                    .pointerInput(element.id) {
                        detectDragGestures(
                            onDragStart = { rotBefore = onRotateStart() },
                            onDrag = { change, dragPx ->
                                change.consume()
                                val deg = dragPx.x * 0.45f
                                onRotateBy(deg)
                            },
                            onDragEnd = {
                                rotBefore?.let(onRotateEnd)
                                rotBefore = null
                            },
                            onDragCancel = { rotBefore = null }
                        )
                    }
                    .testTag("rotate_handle_${element.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Putar elemen",
                    tint = Color(0xFF93C5FD),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun TextCanvasNode(
    element: TextElement,
    isEditing: Boolean,
    paperIsDark: Boolean,
    onUpdate: (TextElement) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isEditing) {
        if (isEditing) {
            focusRequester.requestFocus()
        }
    }

    val rawColor = RichTextCodec.parseHexColor(element.colorHex)
        ?: if (paperIsDark) Color(0xFFF2F4F8) else Color(0xFF1E222A)
    val inkColor = if (!paperIsDark && element.colorHex.equals("#F2F4F8", ignoreCase = true)) {
        Color(0xFF1E222A)
    } else if (paperIsDark && element.colorHex.equals("#1E222A", ignoreCase = true)) {
        Color(0xFFF2F4F8)
    } else {
        rawColor
    }
    val highlightBg = RichTextCodec.parseHexColor(element.highlightHex)?.copy(alpha = 0.28f) ?: Color.Transparent
    val fontFamily = RichTextCodec.fontOptionById(element.fontId).fontFamily
    val textAlign = when (element.alignment) {
        CanvasTextAlignment.START -> TextAlign.Start
        CanvasTextAlignment.CENTER -> TextAlign.Center
        CanvasTextAlignment.END -> TextAlign.End
    }

    val textStyle = TextStyle(
        color = inkColor,
        fontSize = element.fontSizeSp.sp,
        lineHeight = (element.fontSizeSp * 1.45f).sp,
        fontFamily = fontFamily,
        fontWeight = if (element.isBold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (element.isItalic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (element.isUnderline) TextDecoration.Underline else TextDecoration.None,
        textAlign = textAlign
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(8.dp))
            .background(highlightBg)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        if (isEditing) {
            BasicTextField(
                value = element.text,
                onValueChange = { updated ->
                    val approxLineCount = max(updated.count { it == '\n' } + 1, (updated.length / 26) + 1)
                    val neededHeight = (approxLineCount * element.fontSizeSp * 1.55f + 28f)
                        .coerceAtLeast(element.height)
                        .coerceAtMost(900f)
                    onUpdate(element.copy(text = updated, height = neededHeight))
                },
                textStyle = textStyle,
                cursorBrush = SolidColor(Color(0xFF60A5FA)),
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .testTag("canvas_text_input_${element.id}"),
                decorationBox = { inner ->
                    if (element.text.isEmpty()) {
                        Text(
                            text = "Tulis di sini...",
                            style = textStyle.copy(color = inkColor.copy(alpha = 0.38f))
                        )
                    }
                    inner()
                }
            )
        } else {
            Text(
                text = element.text.ifBlank { "Ketuk 2x untuk menulis" },
                style = if (element.text.isBlank()) {
                    textStyle.copy(color = inkColor.copy(alpha = 0.38f))
                } else {
                    textStyle
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ImageCanvasNode(
    element: ImageElement,
    paperIsDark: Boolean
) {
    val file = remember(element.imagePath) { File(element.imagePath) }
    val cropW = (element.cropRight - element.cropLeft).coerceIn(0.15f, 1f)
    val cropH = (element.cropBottom - element.cropTop).coerceIn(0.15f, 1f)
    val scaleX = 1f / cropW
    val scaleY = 1f / cropH
    val cropCenterX = (element.cropLeft + element.cropRight) / 2f
    val cropCenterY = (element.cropTop + element.cropBottom) / 2f

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(12.dp),
        color = if (paperIsDark) Color(0xFF1B222D) else Color(0xFFEDE7DC),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
            if (file.exists() && file.length() > 0L) {
                BoundedAsyncImage(
                    model = file,
                    contentDescription = element.caption.ifBlank { "Gambar catatan" },
                    contentScale = ContentScale.Crop,
                    maxDecodePx = 960,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            this.scaleX = scaleX
                            this.scaleY = scaleY
                            translationX = (0.5f - cropCenterX) * size.width * scaleX
                            translationY = (0.5f - cropCenterY) * size.height * scaleY
                        }
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BrokenImage,
                        contentDescription = "Gambar tidak ditemukan",
                        tint = Color.Gray,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Gambar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }
            if (element.caption.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.56f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = element.caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteCardCanvasNode(
    element: NoteCardElement,
    isEditing: Boolean,
    onUpdate: (NoteCardElement) -> Unit
) {
    val cardColor = RichTextCodec.parseHexColor(element.cardColorHex) ?: Color(0xFF1B283C)
    val accentColor = RichTextCodec.parseHexColor(element.accentColorHex) ?: Color(0xFF60A5FA)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(isEditing) {
        if (isEditing) {
            focusRequester.requestFocus()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(14.dp),
        color = cardColor.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        shadowElevation = 4.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isEditing) {
                    BasicTextField(
                        value = element.title,
                        onValueChange = { onUpdate(element.copy(title = it)) },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = accentColor,
                            fontFamily = PlayfairDisplayFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(accentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notecard_title_input_${element.id}"),
                        decorationBox = { inner ->
                            if (element.title.isEmpty()) {
                                Text("Judul kartu...", color = accentColor.copy(alpha = 0.45f), fontSize = 15.sp)
                            }
                            inner()
                        }
                    )
                    BasicTextField(
                        value = element.body,
                        onValueChange = { onUpdate(element.copy(body = it)) },
                        textStyle = TextStyle(
                            color = Color(0xFFEAF0F7),
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        ),
                        cursorBrush = SolidColor(accentColor),
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(focusRequester)
                            .testTag("notecard_body_input_${element.id}"),
                        decorationBox = { inner ->
                            if (element.body.isEmpty()) {
                                Text("Isi catatan kartu...", color = Color.White.copy(alpha = 0.35f), fontSize = 14.sp)
                            }
                            inner()
                        }
                    )
                } else {
                    if (element.title.isNotBlank()) {
                        Text(
                            text = element.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accentColor,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = element.body.ifBlank { "Ketuk 2x untuk isi kartu" },
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = if (element.body.isBlank()) Color.White.copy(alpha = 0.4f) else Color(0xFFEAF0F7),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun StickerCanvasNode(element: StickerElement) {
    val option = remember(element.stickerKey) { FreeformCanvasPalette.stickerByKey(element.stickerKey) }
    val tint = RichTextCodec.parseHexColor(element.tintHex) ?: Color(0xFFFBBF24)
    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(22.dp),
        color = tint.copy(alpha = 0.16f),
        border = BorderStroke(1.2.dp, tint.copy(alpha = 0.45f))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = option.icon,
                contentDescription = option.label,
                tint = tint,
                modifier = Modifier.fillMaxSize(0.58f)
            )
        }
    }
}

private fun DrawScope.drawPaperPattern(
    paperStyle: CanvasPaperStyle,
    zoom: Float,
    panOffset: Offset,
    density: Float
) {
    val patternColor = Color(paperStyle.dotOrGridHex)
    val spacingPx = 28f * density * zoom
    if (spacingPx < 8f) return
    val startX = ((panOffset.x % spacingPx) + spacingPx) % spacingPx
    val startY = ((panOffset.y % spacingPx) + spacingPx) % spacingPx

    if (paperStyle.showDots) {
        val radius = (1.3f * density * zoom.coerceIn(0.6f, 1.8f))
        var x = startX
        while (x < size.width) {
            var y = startY
            while (y < size.height) {
                drawCircle(color = patternColor.copy(alpha = 0.72f), radius = radius, center = Offset(x, y))
                y += spacingPx
            }
            x += spacingPx
        }
    } else if (paperStyle.showGridLines) {
        val strokeW = (0.8f * density).coerceAtLeast(1f)
        var x = startX
        while (x < size.width) {
            drawLine(
                color = patternColor.copy(alpha = 0.48f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = strokeW
            )
            x += spacingPx
        }
        var y = startY
        while (y < size.height) {
            drawLine(
                color = patternColor.copy(alpha = 0.48f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokeW
            )
            y += spacingPx
        }
    }
}

private fun DrawScope.drawCanvasStroke(stroke: CanvasStroke, density: Float) {
    if (stroke.points.isEmpty()) return
    val baseColor = RichTextCodec.parseHexColor(stroke.colorHex) ?: Color(0xFFF2F4F8)
    val paintColor = baseColor.copy(alpha = stroke.alpha)
    val strokePx = stroke.strokeWidth * density

    if (stroke.points.size == 1) {
        drawCircle(
            color = paintColor,
            radius = strokePx / 2f,
            center = Offset(stroke.points[0].x * density, stroke.points[0].y * density)
        )
        return
    }

    val path = Path().apply {
        val p0 = stroke.points.first()
        moveTo(p0.x * density, p0.y * density)
        for (i in 1 until stroke.points.size) {
            val prev = stroke.points[i - 1]
            val curr = stroke.points[i]
            val midX = ((prev.x + curr.x) * 0.5f) * density
            val midY = ((prev.y + curr.y) * 0.5f) * density
            quadraticTo(prev.x * density, prev.y * density, midX, midY)
        }
        val last = stroke.points.last()
        lineTo(last.x * density, last.y * density)
    }

    drawPath(
        path = path,
        color = paintColor,
        style = Stroke(
            width = strokePx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
