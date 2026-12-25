package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.collections.NormalizedPoint
import com.example.data.collections.PdfHighlightStore
import com.example.data.collections.PdfHighlightStroke
import com.example.data.collections.PdfStabiloColor
import com.example.data.collections.PdfStabiloWidth
import com.example.data.local.CuratedItemEntity
import com.example.ui.theme.PlayfairDisplayFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private enum class PdfReadingTone(
    val label: String,
    val bg: Color,
    val chromeBg: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color
) {
    ORIGINAL(
        label = "Asli",
        bg = Color(0xFF0A1B2C),
        chromeBg = Color(0xEE0D2238),
        ink = Color(0xFFEAF4FB),
        muted = Color(0xFF8EB1CC),
        accent = Color(0xFF6BC5F8)
    ),
    SEPIA(
        label = "Sepia",
        bg = Color(0xFFE8DAC2),
        chromeBg = Color(0xF0EFE3CF),
        ink = Color(0xFF33261A),
        muted = Color(0xFF6F5D4A),
        accent = Color(0xFF8C5A2B)
    ),
    OCEAN_NIGHT(
        label = "Laut Malam",
        bg = Color(0xFF061320),
        chromeBg = Color(0xEE0B1E32),
        ink = Color(0xFFDCECF8),
        muted = Color(0xFF7CA0BD),
        accent = Color(0xFF6BC5F8)
    )
}

private fun pdfToneColorFilter(tone: PdfReadingTone): ColorFilter? = when (tone) {
    PdfReadingTone.ORIGINAL -> null
    PdfReadingTone.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.96f, 0f, 0f, 0f, 8f,
                0f, 0.89f, 0f, 0f, 2f,
                0f, 0f, 0.76f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    PdfReadingTone.OCEAN_NIGHT -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -0.88f, 0f, 0f, 0f, 232f,
                0f, -0.84f, 0f, 0f, 238f,
                0f, 0f, -0.78f, 0f, 246f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
}

interface PdfPageSource {
    val pageCount: Int
    fun cachedBitmap(index: Int): Bitmap?
    suspend fun renderPage(index: Int, targetWidthPx: Int = 1280): Bitmap?
    fun close()
}

private class LazyPdfRendererHolder(
    val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer,
    val mutex: Mutex = Mutex(),
    val cache: LruCache<Int, Bitmap> = LruCache(6)
) : PdfPageSource {
    override val pageCount: Int get() = renderer.pageCount

    override fun cachedBitmap(index: Int): Bitmap? =
        cache.get(index)?.takeIf { !it.isRecycled }

    override suspend fun renderPage(index: Int, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (index !in 0 until pageCount) return@withContext null
        cache.get(index)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }
        mutex.withLock {
            cache.get(index)?.let { cached ->
                if (!cached.isRecycled) return@withContext cached
            }
            val page = renderer.openPage(index)
            try {
                val safeW = page.width.coerceAtLeast(1)
                val safeH = page.height.coerceAtLeast(1)
                val width = targetWidthPx.coerceIn(720, 1440)
                val height = ((safeH.toFloat() / safeW.toFloat()) * width).toInt().coerceAtLeast(480)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache.put(index, bitmap)
                bitmap
            } finally {
                page.close()
            }
        }
    }

    override fun close() {
        runCatching { cache.evictAll() }
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

private fun DrawScope.drawStabiloStroke(
    stroke: PdfHighlightStroke,
    isNightTone: Boolean
) {
    val pts = stroke.points
    if (pts.isEmpty()) return
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val strokeWidthPx = (stroke.widthRatio * w).coerceIn(8f, 64f)
    val inkColor = Color(stroke.colorArgb).copy(alpha = if (isNightTone) 0.42f else 0.36f)

    if (pts.size == 1) {
        val p = pts.first()
        drawCircle(
            color = inkColor,
            radius = strokeWidthPx / 2f,
            center = Offset(p.x * w, p.y * h)
        )
        return
    }

    val path = Path().apply {
        val first = pts.first()
        moveTo(first.x * w, first.y * h)
        for (i in 1 until pts.size - 1) {
            val prev = pts[i]
            val next = pts[i + 1]
            val midX = ((prev.x + next.x) * 0.5f) * w
            val midY = ((prev.y + next.y) * 0.5f) * h
            quadraticTo(prev.x * w, prev.y * h, midX, midY)
        }
        val last = pts.last()
        lineTo(last.x * w, last.y * h)
    }

    drawPath(
        path = path,
        color = inkColor,
        style = Stroke(
            width = strokeWidthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

@Composable
fun PdfReaderScreen(
    bookKey: String,
    curatedItems: List<CuratedItemEntity>,
    titleOverride: String = "",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val readerPrefs = remember { context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE) }
    val book = remember(bookKey, curatedItems) { resolveReadableBook(bookKey, curatedItems) }
    val pdfPath = book?.pdfPath ?: book?.userBookEntity?.externalUrl.orEmpty()
    val pdfKey = remember(pdfPath) { pdfPath.hashCode().toString() }

    var pageSource by remember(pdfPath) { mutableStateOf<PdfPageSource?>(null) }
    var isOpening by remember(pdfPath) { mutableStateOf(true) }
    var loadError by remember(pdfPath) { mutableStateOf<String?>(null) }
    var initialPage by remember(pdfPath) {
        mutableIntStateOf(readerPrefs.getInt("last_pdf_page_$pdfKey", 0).coerceAtLeast(0))
    }

    // Open PdfRenderer safely off the main thread
    LaunchedEffect(pdfPath) {
        isOpening = true
        loadError = null
        val opened = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(pdfPath)
                if (pdfPath.isBlank() || !file.exists()) {
                    throw IllegalStateException("Berkas PDF tidak ditemukan di perangkat.")
                }
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                if (renderer.pageCount <= 0) {
                    renderer.close()
                    pfd.close()
                    throw IllegalStateException("Dokumen PDF ini tidak memiliki halaman.")
                }
                LazyPdfRendererHolder(pfd, renderer)
            }
        }
        opened.onSuccess { h ->
            pageSource = h
            val clamped = initialPage.coerceIn(0, h.pageCount - 1)
            initialPage = clamped
            readerPrefs.edit()
                .putInt("last_pdf_total_$pdfKey", h.pageCount)
                .putInt("last_pdf_page_$pdfKey", clamped)
                .apply()
            isOpening = false
        }.onFailure { err ->
            loadError = err.localizedMessage ?: "Gagal membuka dokumen PDF."
            isOpening = false
        }
    }

    DisposableEffect(pageSource) {
        val current = pageSource
        onDispose { current?.close() }
    }

    PdfReaderScreenContent(
        pageSource = pageSource,
        isOpening = isOpening,
        loadError = loadError,
        pdfKey = pdfKey,
        documentTitle = titleOverride.ifBlank { book?.title ?: "Pembaca PDF" },
        initialSavedPage = initialPage,
        onBack = onBack
    )
}

@Composable
internal fun PdfReaderScreenContent(
    pageSource: PdfPageSource?,
    isOpening: Boolean,
    loadError: String?,
    pdfKey: String,
    documentTitle: String,
    initialSavedPage: Int,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val readerPrefs = remember { context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE) }

    var showChrome by remember { mutableStateOf(true) }
    var tone by remember {
        val saved = readerPrefs.getString("pdf_tone", PdfReadingTone.ORIGINAL.name)
        mutableStateOf(
            PdfReadingTone.entries.firstOrNull { it.name == saved } ?: PdfReadingTone.ORIGINAL
        )
    }

    // Stabilo Highlighter State
    var isStabiloMode by remember { mutableStateOf(false) }
    var activeStabiloColor by remember { mutableStateOf(PdfStabiloColor.YELLOW) }
    var activeStabiloWidth by remember { mutableStateOf(PdfStabiloWidth.BROAD) }
    val pageStrokesMap = remember(pdfKey) { mutableStateMapOf<Int, List<PdfHighlightStroke>>() }
    var activeDragPoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }

    // Zoom & Pan State (disabled for page swipe while zoomed or in Stabilo mode)
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Immersive full-screen system bar toggling
    val activity = context as? Activity
    DisposableEffect(activity, showChrome) {
        if (activity != null) {
            runCatching {
                val window = activity.window
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (showChrome) {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
        onDispose {}
    }
    DisposableEffect(activity) {
        onDispose {
            if (activity != null) {
                runCatching {
                    val window = activity.window
                    WindowCompat.getInsetsController(window, window.decorView)
                        .show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
    }

    val filter = remember(tone) { pdfToneColorFilter(tone) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tone.bg)
            .testTag("pdf_reader_screen")
    ) {
        when {
            isOpening -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = tone.accent, strokeWidth = 2.5.dp)
                        Text(
                            text = "Menyiapkan halaman PDF...",
                            color = tone.muted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            loadError != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            tint = Color(0xFFFFB4AB),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Gagal Membaca PDF",
                            fontFamily = PlayfairDisplayFamily,
                            fontSize = 20.sp,
                            color = tone.ink
                        )
                        Text(
                            text = loadError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = tone.muted,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tone.accent,
                                contentColor = Color(0xFF061320)
                            )
                        ) { Text("Kembali") }
                    }
                }
            }

            pageSource != null && pageSource.pageCount > 0 -> {
                val pageCount = pageSource.pageCount
                val pagerState = rememberPagerState(
                    initialPage = initialSavedPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                    pageCount = { pageCount }
                )
                val currentPage = pagerState.currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                val progressPercent =
                    if (pageCount > 0) (((currentPage + 1).toFloat() / pageCount.toFloat()) * 100f).roundToInt() else 0
                val currentPageStrokes = pageStrokesMap[currentPage].orEmpty()

                // Persist active page + prefetch adjacent pages smoothly off main thread
                LaunchedEffect(pageSource, currentPage) {
                    readerPrefs.edit()
                        .putInt("last_pdf_page_$pdfKey", currentPage)
                        .putInt("last_pdf_total_$pdfKey", pageCount)
                        .apply()
                    zoomScale = 1f
                    panOffset = Offset.Zero
                    activeDragPoints = emptyList()
                    if (currentPage + 1 < pageCount) {
                        launch(Dispatchers.IO) { pageSource.renderPage(currentPage + 1) }
                    }
                    if (currentPage - 1 >= 0) {
                        launch(Dispatchers.IO) { pageSource.renderPage(currentPage - 1) }
                    }
                }

                // Full-screen HorizontalPager supporting natural left-right swipe
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !isStabiloMode && zoomScale <= 1.05f,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("pdf_page_pager")
                ) { pageIndex ->
                    val pageBitmap by produceState<Bitmap?>(
                        initialValue = pageSource.cachedBitmap(pageIndex),
                        key1 = pageSource,
                        key2 = pageIndex
                    ) {
                        if (value == null || value?.isRecycled == true) {
                            value = pageSource.renderPage(pageIndex)
                        }
                    }

                    LaunchedEffect(pdfKey, pageIndex) {
                        if (pageIndex !in pageStrokesMap) {
                            pageStrokesMap[pageIndex] =
                                PdfHighlightStore.loadPageStrokes(readerPrefs, pdfKey, pageIndex)
                        }
                    }

                    val strokesForPage = pageStrokesMap[pageIndex].orEmpty()
                    val isCurrentActivePage = pageIndex == currentPage

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (!isStabiloMode) {
                                    Modifier
                                        .pointerInput(pageIndex) {
                                            detectTapGestures(
                                                onTap = { showChrome = !showChrome },
                                                onDoubleTap = { tapOffset ->
                                                    if (zoomScale > 1.05f) {
                                                        zoomScale = 1f
                                                        panOffset = Offset.Zero
                                                    } else {
                                                        val targetZoom = 2f
                                                        val center = Offset(size.width / 2f, size.height / 2f)
                                                        val maxOffX = (size.width * (targetZoom - 1f)) / 2f
                                                        val maxOffY = (size.height * (targetZoom - 1f)) / 2f
                                                        zoomScale = targetZoom
                                                        panOffset = Offset(
                                                            x = ((center.x - tapOffset.x) * (targetZoom - 1f))
                                                                .coerceIn(-maxOffX, maxOffX),
                                                            y = ((center.y - tapOffset.y) * (targetZoom - 1f))
                                                                .coerceIn(-maxOffY, maxOffY)
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                        .pointerInput(pageIndex, isCurrentActivePage) {
                                            awaitEachGesture {
                                                awaitFirstDown(requireUnconsumed = false)
                                                do {
                                                    val event = awaitPointerEvent()
                                                    val pressedCount = event.changes.count { it.pressed }
                                                    if (pressedCount >= 2 || zoomScale > 1.05f) {
                                                        val zoomChange = event.calculateZoom()
                                                        val panChange = event.calculatePan()
                                                        val centroid = event.calculateCentroid(useCurrent = true)
                                                        if (zoomChange != 1f || (zoomScale > 1.05f && panChange != Offset.Zero)) {
                                                            val newZoom = (zoomScale * zoomChange).coerceIn(1f, 3f)
                                                            if (newZoom <= 1.02f) {
                                                                zoomScale = 1f
                                                                panOffset = Offset.Zero
                                                            } else {
                                                                val maxOffX = (size.width * (newZoom - 1f)) / 2f
                                                                val maxOffY = (size.height * (newZoom - 1f)) / 2f
                                                                val scaleFactor = if (zoomScale > 0f) newZoom / zoomScale else 1f
                                                                val center = Offset(size.width / 2f, size.height / 2f)
                                                                val adjustedPan =
                                                                    (panOffset + panChange) * scaleFactor +
                                                                        (centroid - center) * (1f - scaleFactor)
                                                                zoomScale = newZoom
                                                                panOffset = Offset(
                                                                    x = adjustedPan.x.coerceIn(-maxOffX, maxOffX),
                                                                    y = adjustedPan.y.coerceIn(-maxOffY, maxOffY)
                                                                )
                                                            }
                                                            event.changes.forEach {
                                                                if (it.positionChanged()) it.consume()
                                                            }
                                                        }
                                                    }
                                                } while (event.changes.any { it.pressed })
                                            }
                                        }
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = pageBitmap
                        if (bmp == null || bmp.isRecycled) {
                            CircularProgressIndicator(
                                color = tone.accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        } else {
                            val pageRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                            val boxRatio =
                                (maxWidth.value / maxHeight.value.coerceAtLeast(1f)).coerceAtLeast(0.1f)
                            val pageSizeModifier = if (boxRatio > pageRatio) {
                                Modifier.fillMaxHeight().aspectRatio(pageRatio)
                            } else {
                                Modifier.fillMaxWidth().aspectRatio(pageRatio)
                            }
                            val effectiveZoom = if (isCurrentActivePage) zoomScale else 1f
                            val effectivePan = if (isCurrentActivePage) panOffset else Offset.Zero

                            Box(
                                modifier = pageSizeModifier
                                    .graphicsLayer {
                                        scaleX = effectiveZoom
                                        scaleY = effectiveZoom
                                        translationX = effectivePan.x
                                        translationY = effectivePan.y
                                    }
                                    .then(
                                        if (isStabiloMode && isCurrentActivePage) {
                                            Modifier.pointerInput(
                                                pageIndex,
                                                activeStabiloColor,
                                                activeStabiloWidth
                                            ) {
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    down.consume()
                                                    val w = size.width.coerceAtLeast(1).toFloat()
                                                    val h = size.height.coerceAtLeast(1).toFloat()
                                                    val pts = mutableListOf(
                                                        NormalizedPoint(
                                                            (down.position.x / w).coerceIn(0f, 1f),
                                                            (down.position.y / h).coerceIn(0f, 1f)
                                                        )
                                                    )
                                                    activeDragPoints = pts.toList()
                                                    var pointerId = down.id
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        val change = event.changes.firstOrNull { it.id == pointerId }
                                                            ?: event.changes.firstOrNull()
                                                        if (change == null || !change.pressed) {
                                                            change?.consume()
                                                            break
                                                        }
                                                        change.consume()
                                                        pointerId = change.id
                                                        val nextPt = NormalizedPoint(
                                                            (change.position.x / w).coerceIn(0f, 1f),
                                                            (change.position.y / h).coerceIn(0f, 1f)
                                                        )
                                                        val prev = pts.last()
                                                        val dx = (nextPt.x - prev.x) * w
                                                        val dy = (nextPt.y - prev.y) * h
                                                        if (dx * dx + dy * dy >= 9f) {
                                                            pts.add(nextPt)
                                                            activeDragPoints = pts.toList()
                                                        }
                                                    }
                                                    if (pts.isNotEmpty()) {
                                                        val finalPoints = if (pts.size == 1) {
                                                            val p = pts.first()
                                                            listOf(
                                                                p,
                                                                NormalizedPoint(
                                                                    (p.x + 0.015f).coerceIn(0f, 1f),
                                                                    p.y
                                                                )
                                                            )
                                                        } else {
                                                            pts.toList()
                                                        }
                                                        val updated =
                                                            pageStrokesMap[pageIndex].orEmpty() +
                                                                PdfHighlightStroke(
                                                                    colorArgb = activeStabiloColor.colorArgb,
                                                                    widthRatio = activeStabiloWidth.widthRatio,
                                                                    points = finalPoints
                                                                )
                                                        pageStrokesMap[pageIndex] = updated
                                                        PdfHighlightStore.savePageStrokes(
                                                            readerPrefs,
                                                            pdfKey,
                                                            pageIndex,
                                                            updated
                                                        )
                                                    }
                                                    activeDragPoints = emptyList()
                                                }
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Halaman ${pageIndex + 1}",
                                    contentScale = ContentScale.FillBounds,
                                    colorFilter = filter,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("pdf_stabilo_canvas_$pageIndex")
                                ) {
                                    val isNight = tone == PdfReadingTone.OCEAN_NIGHT
                                    strokesForPage.forEach { stroke ->
                                        drawStabiloStroke(stroke = stroke, isNightTone = isNight)
                                    }
                                    if (isCurrentActivePage && activeDragPoints.isNotEmpty()) {
                                        drawStabiloStroke(
                                            stroke = PdfHighlightStroke(
                                                colorArgb = activeStabiloColor.colorArgb,
                                                widthRatio = activeStabiloWidth.widthRatio,
                                                points = activeDragPoints
                                            ),
                                            isNightTone = isNight
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Subtle permanent bottom reading locator when chrome is hidden & Stabilo is off
                if (!showChrome && !isStabiloMode && pageCount > 0) {
                    Text(
                        text = "Hal ${currentPage + 1} / $pageCount • $progressPercent%",
                        style = MaterialTheme.typography.labelSmall,
                        color = tone.muted.copy(alpha = 0.72f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 10.dp)
                    )
                }

                // Top Indicator Pill when Stabilo Mode is active full-screen
                AnimatedVisibility(
                    visible = isStabiloMode && !showChrome,
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = tone.chromeBg,
                        border = BorderStroke(
                            width = 0.8.dp,
                            color = Color(activeStabiloColor.colorArgb).copy(alpha = 0.75f)
                        ),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(activeStabiloColor.colorArgb))
                            )
                            Text(
                                text = "Stabilo aktif • Seret di teks untuk menandai",
                                style = MaterialTheme.typography.labelSmall,
                                color = tone.ink
                            )
                        }
                    }
                }

                // Top Kindle Chrome with Stabilo Toggle
                AnimatedVisibility(
                    visible = showChrome,
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tone.chromeBg)
                            .statusBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Kembali",
                                    tint = tone.ink
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = documentTitle,
                                    fontFamily = PlayfairDisplayFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                    color = tone.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Halaman ${currentPage + 1} dari $pageCount • $progressPercent%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tone.muted
                                )
                            }
                            if (zoomScale > 1.05f) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = tone.accent.copy(alpha = 0.16f),
                                    border = BorderStroke(0.8.dp, tone.accent.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                        }
                                        .testTag("pdf_zoom_reset_button")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "1x",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = tone.ink
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isStabiloMode) {
                                    Color(activeStabiloColor.colorArgb).copy(alpha = 0.25f)
                                } else {
                                    tone.accent.copy(alpha = 0.14f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isStabiloMode) {
                                        Color(activeStabiloColor.colorArgb)
                                    } else {
                                        tone.muted.copy(alpha = 0.35f)
                                    }
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .padding(end = 6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        val next = !isStabiloMode
                                        isStabiloMode = next
                                        if (next) showChrome = false
                                    }
                                    .testTag("pdf_stabilo_toggle_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BorderColor,
                                        contentDescription = "Alat Stabilo",
                                        tint = if (isStabiloMode) Color(activeStabiloColor.colorArgb) else tone.ink,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Stabilo",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = tone.ink
                                    )
                                }
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = tone.muted.copy(alpha = 0.2f))
                    }
                }

                // Floating Stabilo Highlighter Toolbar (compact 2-row dock for all screen widths)
                AnimatedVisibility(
                    visible = isStabiloMode,
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = tone.chromeBg,
                        border = BorderStroke(1.dp, tone.muted.copy(alpha = 0.28f)),
                        shadowElevation = 10.dp,
                        modifier = Modifier.testTag("pdf_stabilo_toolbar")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            // Row 1: Stabilo Ink Colors + Nib Thickness
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                PdfStabiloColor.entries.forEach { swatch ->
                                    val isSelected = activeStabiloColor == swatch
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { activeStabiloColor = swatch }
                                            .testTag("pdf_stabilo_color_${swatch.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(if (isSelected) 28.dp else 22.dp)
                                                .clip(CircleShape)
                                                .background(Color(swatch.colorArgb))
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.border(2.5.dp, Color.White, CircleShape)
                                                    } else {
                                                        Modifier.border(
                                                            1.dp,
                                                            tone.muted.copy(alpha = 0.4f),
                                                            CircleShape
                                                        )
                                                    }
                                                )
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(24.dp)
                                        .background(tone.muted.copy(alpha = 0.25f))
                                )

                                // Nib thickness toggle (Tipis / Lebar)
                                IconButton(
                                    onClick = {
                                        activeStabiloWidth =
                                            if (activeStabiloWidth == PdfStabiloWidth.BROAD) {
                                                PdfStabiloWidth.MEDIUM
                                            } else {
                                                PdfStabiloWidth.BROAD
                                            }
                                    },
                                    modifier = Modifier.testTag("pdf_stabilo_width_button")
                                ) {
                                    val dotSize =
                                        if (activeStabiloWidth == PdfStabiloWidth.BROAD) 15.dp else 9.dp
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, tone.muted.copy(alpha = 0.4f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(dotSize)
                                                .clip(CircleShape)
                                                .background(Color(activeStabiloColor.colorArgb))
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = tone.muted.copy(alpha = 0.16f),
                                modifier = Modifier.widthIn(max = 260.dp)
                            )

                            // Row 2: Undo / Clear Page / Selesai
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (currentPageStrokes.isNotEmpty()) {
                                            val updated = currentPageStrokes.dropLast(1)
                                            pageStrokesMap[currentPage] = updated
                                            PdfHighlightStore.savePageStrokes(
                                                readerPrefs,
                                                pdfKey,
                                                currentPage,
                                                updated
                                            )
                                        }
                                    },
                                    enabled = currentPageStrokes.isNotEmpty(),
                                    modifier = Modifier.testTag("pdf_stabilo_undo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Undo,
                                        contentDescription = "Batalkan stabilo terakhir",
                                        tint = if (currentPageStrokes.isNotEmpty()) {
                                            tone.ink
                                        } else {
                                            tone.muted.copy(alpha = 0.35f)
                                        }
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        if (currentPageStrokes.isNotEmpty()) {
                                            pageStrokesMap[currentPage] = emptyList()
                                            PdfHighlightStore.savePageStrokes(
                                                readerPrefs,
                                                pdfKey,
                                                currentPage,
                                                emptyList()
                                            )
                                        }
                                    },
                                    enabled = currentPageStrokes.isNotEmpty(),
                                    modifier = Modifier.testTag("pdf_stabilo_clear_page_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteSweep,
                                        contentDescription = "Hapus semua stabilo halaman ini",
                                        tint = if (currentPageStrokes.isNotEmpty()) {
                                            tone.ink
                                        } else {
                                            tone.muted.copy(alpha = 0.35f)
                                        }
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = tone.accent,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            isStabiloMode = false
                                            showChrome = true
                                        }
                                        .testTag("pdf_stabilo_done_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selesai menandai",
                                            tint = Color(0xFF061320),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Selesai",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color(0xFF061320)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Kindle Scrubber + Reading Tone Controls
                AnimatedVisibility(
                    visible = showChrome && !isStabiloMode,
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(tone.chromeBg)
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Page scrubber row with Prev/Next arrows synced with HorizontalPager
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (currentPage > 0) {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(currentPage - 1)
                                        }
                                    }
                                },
                                enabled = currentPage > 0
                            ) {
                                Icon(
                                    Icons.Outlined.ChevronLeft,
                                    contentDescription = "Halaman sebelumnya",
                                    tint = if (currentPage > 0) tone.ink else tone.muted.copy(alpha = 0.35f)
                                )
                            }
                            Slider(
                                value = currentPage.toFloat(),
                                onValueChange = { next ->
                                    val target = next.roundToInt()
                                        .coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                                    if (target != pagerState.currentPage) {
                                        coroutineScope.launch {
                                            pagerState.scrollToPage(target)
                                        }
                                    }
                                },
                                valueRange = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                                enabled = pageCount > 1,
                                colors = SliderDefaults.colors(
                                    thumbColor = tone.accent,
                                    activeTrackColor = tone.accent,
                                    inactiveTrackColor = tone.muted.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (currentPage < pageCount - 1) {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(currentPage + 1)
                                        }
                                    }
                                },
                                enabled = currentPage < pageCount - 1
                            ) {
                                Icon(
                                    Icons.Outlined.ChevronRight,
                                    contentDescription = "Halaman berikutnya",
                                    tint = if (currentPage < pageCount - 1) tone.ink else tone.muted.copy(alpha = 0.35f)
                                )
                            }
                        }

                        // Reading Tone Pills: Asli / Sepia / Laut Malam
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            PdfReadingTone.entries.forEach { preset ->
                                val selected = tone == preset
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) tone.accent.copy(alpha = 0.22f) else Color.Transparent,
                                    border = BorderStroke(
                                        width = 0.8.dp,
                                        color = if (selected) tone.accent else tone.muted.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 40.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            tone = preset
                                            readerPrefs.edit().putString("pdf_tone", preset.name).apply()
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (selected) tone.ink else tone.muted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
