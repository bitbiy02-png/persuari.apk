package com.example.ui.canvas

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

@Stable
class FreeformCanvasController(
    initialDocument: FreeformCanvasDocument = FreeformCanvasDocument()
) {
    var document by mutableStateOf(initialDocument)
        private set

    var activeTool by mutableStateOf(CanvasToolMode.TEXT)
    var selectedElementId by mutableStateOf<String?>(null)
    var editingElementId by mutableStateOf<String?>(null)
    var croppingImageId by mutableStateOf<String?>(null)

    var zoom by mutableFloatStateOf(1f)
    var panOffset by mutableStateOf(Offset.Zero)

    // Drawing brush properties
    var penColorHex by mutableStateOf("#F2F4F8")
    var penStrokeWidth by mutableFloatStateOf(5.5f)
    var highlighterColorHex by mutableStateOf("#FFF176")
    var highlighterStrokeWidth by mutableFloatStateOf(22f)
    var eraserRadius by mutableFloatStateOf(26f)

    // Ephemeral active stroke points in canvas coordinates
    var activeDrawingPoints by mutableStateOf<List<CanvasPoint>>(emptyList())
        private set
    var activeLassoPoints by mutableStateOf<List<CanvasPoint>>(emptyList())
        private set

    private val undoStack = mutableListOf<FreeformCanvasDocument>()
    private val redoStack = mutableListOf<FreeformCanvasDocument>()

    var revisionCounter by mutableStateOf(0)
        private set

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    val selectedElement: CanvasElement?
        get() = document.elements.firstOrNull { it.id == selectedElementId }

    private fun pushHistory(snapshot: FreeformCanvasDocument) {
        if (undoStack.lastOrNull() != snapshot) {
            undoStack.add(snapshot)
            if (undoStack.size > 60) {
                undoStack.removeAt(0)
            }
            redoStack.clear()
        }
    }

    private fun commitDocument(newDoc: FreeformCanvasDocument, recordHistory: Boolean = true) {
        if (newDoc == document) return
        if (recordHistory) {
            pushHistory(document)
        }
        document = newDoc
        revisionCounter++
    }

    fun captureSnapshot(): FreeformCanvasDocument = document

    fun commitBatchChange(beforeSnapshot: FreeformCanvasDocument) {
        if (beforeSnapshot != document) {
            pushHistory(beforeSnapshot)
            revisionCounter++
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val previous = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(document)
        document = previous
        if (selectedElementId != null && document.elements.none { it.id == selectedElementId }) {
            selectedElementId = null
        }
        if (editingElementId != null && document.elements.none { it.id == editingElementId }) {
            editingElementId = null
        }
        revisionCounter++
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val next = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(document)
        document = next
        if (selectedElementId != null && document.elements.none { it.id == selectedElementId }) {
            selectedElementId = null
        }
        revisionCounter++
    }

    fun clearSelection(cleanupBlankText: Boolean = true) {
        val currentEditingId = editingElementId
        editingElementId = null
        selectedElementId = null
        croppingImageId = null
        if (cleanupBlankText && currentEditingId != null) {
            val target = document.elements.firstOrNull { it.id == currentEditingId } as? TextElement
            if (target != null && target.text.isBlank()) {
                val filtered = document.elements.filterNot { it.id == target.id }
                document = document.copy(elements = filtered)
                revisionCounter++
            }
        }
    }

    fun selectElement(id: String?, startEditingIfText: Boolean = false) {
        if (editingElementId != null && editingElementId != id) {
            val prevEditing = document.elements.firstOrNull { it.id == editingElementId } as? TextElement
            if (prevEditing != null && prevEditing.text.isBlank()) {
                document = document.copy(elements = document.elements.filterNot { it.id == prevEditing.id })
                revisionCounter++
            }
        }
        selectedElementId = id
        val el = document.elements.firstOrNull { it.id == id }
        editingElementId = if (startEditingIfText && (el is TextElement || el is NoteCardElement)) id else null
        if (id != croppingImageId) {
            croppingImageId = null
        }
    }

    private fun nextZIndex(): Int = (document.elements.maxOfOrNull { it.zIndex } ?: -1) + 1

    fun addTextElementAt(
        canvasOffset: Offset,
        initialText: String = "",
        enterEditMode: Boolean = true
    ): TextElement {
        val defaultColor = if (document.paperStyle.isDark) "#F2F4F8" else "#1E222A"
        val element = TextElement(
            x = (canvasOffset.x - 24f).coerceIn(12f, document.canvasWidth - 260f),
            y = (canvasOffset.y - 16f).coerceIn(12f, document.canvasHeight - 100f),
            width = 240f,
            height = 68f,
            zIndex = nextZIndex(),
            text = initialText,
            colorHex = defaultColor
        )
        commitDocument(document.copy(elements = document.elements + element), recordHistory = true)
        selectedElementId = element.id
        editingElementId = if (enterEditMode) element.id else null
        return element
    }

    fun addImageElement(
        imagePath: String,
        canvasOffset: Offset? = null,
        viewportSize: Size = Size.Zero,
        density: Float = 1f
    ): ImageElement {
        val center = canvasOffset ?: viewportCenterInCanvas(viewportSize, density)
        val w = 220f
        val h = 170f
        val element = ImageElement(
            x = (center.x - w / 2f).coerceIn(12f, document.canvasWidth - w - 12f),
            y = (center.y - h / 2f).coerceIn(12f, document.canvasHeight - h - 12f),
            width = w,
            height = h,
            zIndex = nextZIndex(),
            imagePath = imagePath
        )
        commitDocument(document.copy(elements = document.elements + element), recordHistory = true)
        activeTool = CanvasToolMode.SELECT
        selectedElementId = element.id
        editingElementId = null
        return element
    }

    fun addNoteCardElement(
        canvasOffset: Offset? = null,
        viewportSize: Size = Size.Zero,
        density: Float = 1f,
        theme: NoteCardThemeOption = FreeformCanvasPalette.noteCardThemes.first()
    ): NoteCardElement {
        val center = canvasOffset ?: viewportCenterInCanvas(viewportSize, density)
        val w = 240f
        val h = 152f
        val element = NoteCardElement(
            x = (center.x - w / 2f).coerceIn(12f, document.canvasWidth - w - 12f),
            y = (center.y - h / 2f).coerceIn(12f, document.canvasHeight - h - 12f),
            width = w,
            height = h,
            zIndex = nextZIndex(),
            title = "Gagasan",
            body = "",
            cardColorHex = theme.cardHex,
            accentColorHex = theme.accentHex
        )
        commitDocument(document.copy(elements = document.elements + element), recordHistory = true)
        activeTool = CanvasToolMode.SELECT
        selectedElementId = element.id
        editingElementId = element.id
        return element
    }

    fun addStickerElement(
        sticker: CanvasStickerOption,
        canvasOffset: Offset? = null,
        viewportSize: Size = Size.Zero,
        density: Float = 1f
    ): StickerElement {
        val center = canvasOffset ?: viewportCenterInCanvas(viewportSize, density)
        val size = 88f
        val element = StickerElement(
            x = (center.x - size / 2f).coerceIn(12f, document.canvasWidth - size - 12f),
            y = (center.y - size / 2f).coerceIn(12f, document.canvasHeight - size - 12f),
            width = size,
            height = size,
            zIndex = nextZIndex(),
            stickerKey = sticker.key,
            tintHex = sticker.defaultTintHex
        )
        commitDocument(document.copy(elements = document.elements + element), recordHistory = true)
        activeTool = CanvasToolMode.SELECT
        selectedElementId = element.id
        editingElementId = null
        return element
    }

    fun updateElement(
        elementId: String,
        recordHistory: Boolean = true,
        transform: (CanvasElement) -> CanvasElement
    ) {
        val updated = document.elements.map { el ->
            if (el.id == elementId) transform(el) else el
        }
        commitDocument(document.copy(elements = updated), recordHistory = recordHistory)
    }

    fun moveElementBy(elementId: String, deltaCanvas: Offset, recordHistory: Boolean = false) {
        val target = document.elements.firstOrNull { it.id == elementId } ?: return
        val newX = (target.x + deltaCanvas.x).coerceIn(0f, document.canvasWidth - target.width.coerceAtLeast(48f))
        val newY = (target.y + deltaCanvas.y).coerceIn(0f, document.canvasHeight - target.height.coerceAtLeast(40f))
        val moved = if (target is DrawingElement) {
            val dx = newX - target.x
            val dy = newY - target.y
            target.copy(
                x = newX,
                y = newY,
                strokes = target.strokes.map { stroke ->
                    stroke.copy(points = stroke.points.map { pt -> CanvasPoint(pt.x + dx, pt.y + dy) })
                }
            )
        } else {
            target.withGeometry(x = newX, y = newY)
        }
        val updated = document.elements.map { if (it.id == elementId) moved else it }
        if (recordHistory) {
            commitDocument(document.copy(elements = updated), recordHistory = true)
        } else {
            document = document.copy(elements = updated)
        }
    }

    fun resizeElement(
        elementId: String,
        newWidth: Float,
        newHeight: Float,
        newX: Float? = null,
        newY: Float? = null,
        recordHistory: Boolean = false
    ) {
        val target = document.elements.firstOrNull { it.id == elementId } ?: return
        val clampedW = newWidth.coerceIn(72f, 1400f)
        val clampedH = newHeight.coerceIn(52f, 1400f)
        val targetX = (newX ?: target.x).coerceIn(0f, document.canvasWidth - clampedW)
        val targetY = (newY ?: target.y).coerceIn(0f, document.canvasHeight - clampedH)

        val resized = if (target is DrawingElement && target.width > 0f && target.height > 0f) {
            val sx = clampedW / target.width
            val sy = clampedH / target.height
            target.copy(
                x = targetX,
                y = targetY,
                width = clampedW,
                height = clampedH,
                strokes = target.strokes.map { stroke ->
                    stroke.copy(
                        points = stroke.points.map { pt ->
                            CanvasPoint(
                                x = targetX + (pt.x - target.x) * sx,
                                y = targetY + (pt.y - target.y) * sy
                            )
                        }
                    )
                }
            )
        } else {
            target.withGeometry(x = targetX, y = targetY, width = clampedW, height = clampedH)
        }
        val updated = document.elements.map { if (it.id == elementId) resized else it }
        if (recordHistory) {
            commitDocument(document.copy(elements = updated), recordHistory = true)
        } else {
            document = document.copy(elements = updated)
        }
    }

    fun rotateElementBy(elementId: String, deltaDegrees: Float, recordHistory: Boolean = false) {
        val target = document.elements.firstOrNull { it.id == elementId } ?: return
        val updated = document.elements.map {
            if (it.id == elementId) it.withGeometry(rotationDegrees = (it.rotationDegrees + deltaDegrees) % 360f) else it
        }
        if (recordHistory) {
            commitDocument(document.copy(elements = updated), recordHistory = true)
        } else {
            document = document.copy(elements = updated)
        }
    }

    fun deleteElement(elementId: String) {
        val remaining = document.elements.filterNot { it.id == elementId }
        if (remaining.size == document.elements.size) return
        if (selectedElementId == elementId) selectedElementId = null
        if (editingElementId == elementId) editingElementId = null
        if (croppingImageId == elementId) croppingImageId = null
        commitDocument(document.copy(elements = remaining), recordHistory = true)
    }

    fun duplicateElement(elementId: String): CanvasElement? {
        val source = document.elements.firstOrNull { it.id == elementId } ?: return null
        val newId = UUID.randomUUID().toString()
        val offset = 28f
        val newX = (source.x + offset).coerceAtMost(document.canvasWidth - source.width)
        val newY = (source.y + offset).coerceAtMost(document.canvasHeight - source.height)
        val nextZ = nextZIndex()
        val copy: CanvasElement = when (source) {
            is TextElement -> source.copy(id = newId, x = newX, y = newY, zIndex = nextZ)
            is ImageElement -> source.copy(id = newId, x = newX, y = newY, zIndex = nextZ)
            is StickerElement -> source.copy(id = newId, x = newX, y = newY, zIndex = nextZ)
            is NoteCardElement -> source.copy(id = newId, x = newX, y = newY, zIndex = nextZ)
            is DrawingElement -> {
                val dx = newX - source.x
                val dy = newY - source.y
                source.copy(
                    id = newId,
                    x = newX,
                    y = newY,
                    zIndex = nextZ,
                    strokes = source.strokes.map { st ->
                        st.copy(
                            id = UUID.randomUUID().toString(),
                            points = st.points.map { CanvasPoint(it.x + dx, it.y + dy) }
                        )
                    }
                )
            }
        }
        commitDocument(document.copy(elements = document.elements + copy), recordHistory = true)
        selectedElementId = copy.id
        editingElementId = null
        return copy
    }

    fun bringToFront(elementId: String) {
        val maxZ = document.elements.maxOfOrNull { it.zIndex } ?: 0
        val updated = document.elements.map {
            if (it.id == elementId) it.withGeometry(zIndex = maxZ + 1) else it
        }.sortedBy { it.zIndex }
        commitDocument(document.copy(elements = updated), recordHistory = true)
    }

    fun sendToBack(elementId: String) {
        val minZ = document.elements.minOfOrNull { it.zIndex } ?: 0
        val updated = document.elements.map {
            if (it.id == elementId) it.withGeometry(zIndex = minZ - 1) else it
        }.sortedBy { it.zIndex }
        commitDocument(document.copy(elements = updated), recordHistory = true)
    }

    fun setPaperStyle(style: CanvasPaperStyle) {
        if (document.paperStyle == style) return
        commitDocument(document.copy(paperStyle = style), recordHistory = true)
    }

    // --- Drawing & Erasing ---

    fun startStroke(canvasPoint: Offset) {
        activeDrawingPoints = listOf(CanvasPoint(canvasPoint.x, canvasPoint.y))
    }

    fun appendStrokePoint(canvasPoint: Offset) {
        val last = activeDrawingPoints.lastOrNull()
        if (last == null || hypot((canvasPoint.x - last.x).toDouble(), (canvasPoint.y - last.y).toDouble()) >= 2.0) {
            activeDrawingPoints = activeDrawingPoints + CanvasPoint(canvasPoint.x, canvasPoint.y)
        }
    }

    fun finishStroke() {
        val pts = activeDrawingPoints
        activeDrawingPoints = emptyList()
        if (pts.isEmpty()) return
        val isHighlighter = activeTool == CanvasToolMode.HIGHLIGHTER
        val color = if (isHighlighter) highlighterColorHex else penColorHex
        val width = if (isHighlighter) highlighterStrokeWidth else penStrokeWidth
        val alpha = if (isHighlighter) 0.36f else 1f
        val stroke = CanvasStroke(
            points = pts,
            colorHex = color,
            strokeWidth = width,
            alpha = alpha,
            isHighlighter = isHighlighter
        )
        addStrokeAsDrawingElement(stroke)
    }

    fun addStrokeAsDrawingElement(stroke: CanvasStroke) {
        if (stroke.points.isEmpty()) return
        val pad = stroke.strokeWidth * 0.7f + 12f
        val minX = stroke.points.minOf { it.x } - pad
        val minY = stroke.points.minOf { it.y } - pad
        val maxX = stroke.points.maxOf { it.x } + pad
        val maxY = stroke.points.maxOf { it.y } + pad
        val drawing = DrawingElement(
            x = minX.coerceAtLeast(0f),
            y = minY.coerceAtLeast(0f),
            width = (maxX - minX).coerceAtLeast(36f),
            height = (maxY - minY).coerceAtLeast(36f),
            zIndex = nextZIndex(),
            strokes = listOf(stroke)
        )
        commitDocument(document.copy(elements = document.elements + drawing), recordHistory = true)
    }

    fun cancelActiveStroke() {
        activeDrawingPoints = emptyList()
    }

    fun eraseAt(canvasPoint: Offset, radius: Float = eraserRadius, recordHistory: Boolean = false) {
        var changed = false
        val newElements = document.elements.mapNotNull { el ->
            if (el !is DrawingElement) {
                el
            } else {
                val keptStrokes = el.strokes.filterNot { stroke ->
                    strokeIntersectsPoint(stroke, canvasPoint, radius + stroke.strokeWidth / 2f)
                }
                if (keptStrokes.size == el.strokes.size) {
                    el
                } else {
                    changed = true
                    if (keptStrokes.isEmpty()) {
                        if (selectedElementId == el.id) selectedElementId = null
                        null
                    } else {
                        reboundDrawingElement(el.copy(strokes = keptStrokes))
                    }
                }
            }
        }
        if (changed) {
            if (recordHistory) {
                commitDocument(document.copy(elements = newElements), recordHistory = true)
            } else {
                document = document.copy(elements = newElements)
            }
        }
    }

    private fun reboundDrawingElement(el: DrawingElement): DrawingElement {
        val allPts = el.strokes.flatMap { it.points }
        if (allPts.isEmpty()) return el
        val maxWidth = el.strokes.maxOfOrNull { it.strokeWidth } ?: 6f
        val pad = maxWidth * 0.7f + 12f
        val minX = allPts.minOf { it.x } - pad
        val minY = allPts.minOf { it.y } - pad
        val maxX = allPts.maxOf { it.x } + pad
        val maxY = allPts.maxOf { it.y } + pad
        return el.copy(
            x = minX.coerceAtLeast(0f),
            y = minY.coerceAtLeast(0f),
            width = (maxX - minX).coerceAtLeast(36f),
            height = (maxY - minY).coerceAtLeast(36f)
        )
    }

    private fun strokeIntersectsPoint(stroke: CanvasStroke, pt: Offset, threshold: Float): Boolean {
        val pts = stroke.points
        if (pts.isEmpty()) return false
        if (pts.size == 1) {
            return hypot((pts[0].x - pt.x).toDouble(), (pts[0].y - pt.y).toDouble()) <= threshold
        }
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            if (distancePointToSegment(pt, Offset(a.x, a.y), Offset(b.x, b.y)) <= threshold) {
                return true
            }
        }
        return false
    }

    private fun distancePointToSegment(p: Offset, a: Offset, b: Offset): Float {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val lenSq = abx * abx + aby * aby
        if (lenSq <= 0.0001f) {
            return hypot((p.x - a.x).toDouble(), (p.y - a.y).toDouble()).toFloat()
        }
        val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lenSq).coerceIn(0f, 1f)
        val projX = a.x + t * abx
        val projY = a.y + t * aby
        return hypot((p.x - projX).toDouble(), (p.y - projY).toDouble()).toFloat()
    }

    // --- Lasso Selection ---

    fun startLasso(canvasPoint: Offset) {
        activeLassoPoints = listOf(CanvasPoint(canvasPoint.x, canvasPoint.y))
    }

    fun appendLassoPoint(canvasPoint: Offset) {
        activeLassoPoints = activeLassoPoints + CanvasPoint(canvasPoint.x, canvasPoint.y)
    }

    fun finishLasso() {
        val pts = activeLassoPoints
        activeLassoPoints = emptyList()
        if (pts.size < 2) return
        val minX = pts.minOf { it.x }
        val minY = pts.minOf { it.y }
        val maxX = pts.maxOf { it.x }
        val maxY = pts.maxOf { it.y }
        val lassoRect = Rect(minX, minY, maxX, maxY)
        val hit = document.elements
            .sortedByDescending { it.zIndex }
            .firstOrNull { el ->
                val elRect = Rect(el.x, el.y, el.x + el.width, el.y + el.height)
                lassoRect.overlaps(elRect)
            }
        if (hit != null) {
            selectedElementId = hit.id
            editingElementId = null
            activeTool = CanvasToolMode.SELECT
        }
    }

    // --- Viewport Transform Helpers (canvas coordinates are in logical dp units) ---

    fun screenToCanvas(screenPointPx: Offset, density: Float = 1f): Offset {
        val scale = (zoom * density).coerceAtLeast(0.05f)
        return Offset(
            x = (screenPointPx.x - panOffset.x) / scale,
            y = (screenPointPx.y - panOffset.y) / scale
        )
    }

    fun viewportCenterInCanvas(viewportSizePx: Size, density: Float = 1f): Offset {
        if (viewportSizePx.width <= 0f || viewportSizePx.height <= 0f) {
            return Offset(180f, 220f)
        }
        return screenToCanvas(Offset(viewportSizePx.width / 2f, viewportSizePx.height / 2f), density)
    }

    fun panBy(deltaPx: Offset, density: Float = 1f) {
        panOffset = clampPan(panOffset + deltaPx, zoom, density)
    }

    fun applyPinchZoomAndPan(
        centroidPx: Offset,
        zoomChange: Float,
        panChangePx: Offset,
        density: Float = 1f
    ) {
        val oldZoom = zoom
        val newZoom = (oldZoom * zoomChange).coerceIn(0.4f, 3.0f)
        val actualRatio = newZoom / oldZoom
        val newPan = (panOffset - centroidPx) * actualRatio + centroidPx + panChangePx
        zoom = newZoom
        panOffset = clampPan(newPan, newZoom, density)
    }

    fun setZoomAnchored(targetZoom: Float, viewportSizePx: Size, density: Float = 1f) {
        val oldZoom = zoom
        val newZoom = targetZoom.coerceIn(0.4f, 3.0f)
        val anchor = if (viewportSizePx.width > 0f && viewportSizePx.height > 0f) {
            Offset(viewportSizePx.width / 2f, viewportSizePx.height / 2f)
        } else {
            Offset.Zero
        }
        val ratio = newZoom / oldZoom
        val newPan = (panOffset - anchor) * ratio + anchor
        zoom = newZoom
        panOffset = clampPan(newPan, newZoom, density)
    }

    fun resetViewport() {
        zoom = 1f
        panOffset = Offset.Zero
    }

    fun fitToScreen(viewportSizePx: Size, density: Float = 1f) {
        if (viewportSizePx.width <= 0f || viewportSizePx.height <= 0f) {
            resetViewport()
            return
        }
        val contentElements = document.elements
        if (contentElements.isEmpty()) {
            resetViewport()
            return
        }
        val minX = max(0f, contentElements.minOf { it.x } - 36f)
        val minY = max(0f, contentElements.minOf { it.y } - 36f)
        val maxX = min(document.canvasWidth, contentElements.maxOf { it.x + it.width } + 36f)
        val maxY = min(document.canvasHeight, contentElements.maxOf { it.y + it.height } + 36f)
        val boxWPx = ((maxX - minX) * density).coerceAtLeast(180f)
        val boxHPx = ((maxY - minY) * density).coerceAtLeast(180f)
        val fitZoom = min(
            (viewportSizePx.width * 0.86f) / boxWPx,
            (viewportSizePx.height * 0.76f) / boxHPx
        ).coerceIn(0.4f, 1.8f)
        zoom = fitZoom
        val centerCanvasX = (minX + maxX) / 2f
        val centerCanvasY = (minY + maxY) / 2f
        val rawPan = Offset(
            x = viewportSizePx.width / 2f - centerCanvasX * density * fitZoom,
            y = viewportSizePx.height / 2f - centerCanvasY * density * fitZoom
        )
        panOffset = clampPan(rawPan, fitZoom, density)
    }

    private fun clampPan(rawPan: Offset, targetZoom: Float, density: Float = 1f): Offset {
        val margin = 360f * density
        val minX = -(document.canvasWidth * density * targetZoom) + 120f * density
        val minY = -(document.canvasHeight * density * targetZoom) + 120f * density
        return Offset(
            x = rawPan.x.coerceIn(minX, margin),
            y = rawPan.y.coerceIn(minY, margin)
        )
    }

    fun resolveDisplayTitle(explicitTitle: String): String {
        if (explicitTitle.isNotBlank()) return explicitTitle.trim()
        val firstText = document.elements
            .filterIsInstance<TextElement>()
            .sortedBy { it.y }
            .firstOrNull { it.text.isNotBlank() }
            ?.text
            ?.lineSequence()
            ?.firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.take(48)
        if (!firstText.isNullOrBlank()) return firstText
        val firstCard = document.elements
            .filterIsInstance<NoteCardElement>()
            .firstOrNull { it.title.isNotBlank() || it.body.isNotBlank() }
        if (firstCard != null) {
            return firstCard.title.ifBlank { firstCard.body.take(40) }
        }
        return ""
    }

    fun hasMeaningfulContent(explicitTitle: String): Boolean {
        if (explicitTitle.isNotBlank()) return true
        return document.elements.any { el ->
            when (el) {
                is TextElement -> el.text.isNotBlank()
                is ImageElement -> el.imagePath.isNotBlank()
                is DrawingElement -> el.strokes.isNotEmpty()
                is StickerElement -> true
                is NoteCardElement -> el.title.isNotBlank() || el.body.isNotBlank()
            }
        }
    }
}
