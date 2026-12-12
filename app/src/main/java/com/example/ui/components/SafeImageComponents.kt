package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Memory-safe, OOM-resilient image downsampling, EXIF orientation normalization,
 * and JPEG compression utility used by card cover editors, Jurnal/Pustaka covers, and media uploads.
 */
object SafeImageProcessor {

    private const val MIN_SAMPLE_SIZE = 1
    private const val MAX_DECODE_DIMENSION_DEFAULT = 1080

    /**
     * Decodes [sourceUri] directly with bounds checking + power-of-two subsampling (without copying
     * the entire raw multi-megabyte image to disk first), applies EXIF rotation if present, scales down
     * so longest edge <= [maxDimensionPx], and compresses to [destinationFile] as JPEG.
     *
     * Automatically retries with higher `inSampleSize` if an [OutOfMemoryError] occurs, and safely
     * recycles every intermediate [Bitmap] inside `try/finally`.
     */
    fun downsampleAndCompressUri(
        context: Context,
        sourceUri: Uri,
        destinationFile: File,
        maxDimensionPx: Int = MAX_DECODE_DIMENSION_DEFAULT,
        jpegQuality: Int = 82,
        preferRgb565: Boolean = true
    ): Result<File> = runCatching {
        val safeMaxDim = maxDimensionPx.coerceIn(256, 2048)
        val safeQuality = jpegQuality.coerceIn(50, 95)

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: throw IllegalStateException("Berkas gambar tidak dapat dibuka.")

        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) {
            throw IllegalStateException("Format gambar tidak valid atau rusak.")
        }

        val exifRotation = readExifRotationDegrees(context, sourceUri)

        var sampleSize = MIN_SAMPLE_SIZE
        while ((srcW / sampleSize) > (safeMaxDim * 1.5f) || (srcH / sampleSize) > (safeMaxDim * 1.5f)) {
            sampleSize *= 2
        }

        var decoded: Bitmap? = null
        var attempt = 0
        while (decoded == null && attempt < 4) {
            try {
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                }
                decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                }
                if (decoded == null) {
                    sampleSize *= 2
                }
            } catch (_: OutOfMemoryError) {
                sampleSize *= 2
                System.gc()
            }
            attempt++
        }

        val baseBitmap = decoded ?: throw IllegalStateException("Gagal mendekode gambar ke memori.")
        var rotatedBitmap: Bitmap? = null
        var finalBitmap: Bitmap? = null
        try {
            rotatedBitmap = if (exifRotation != 0) {
                val matrix = Matrix().apply { postRotate(exifRotation.toFloat()) }
                Bitmap.createBitmap(
                    baseBitmap,
                    0,
                    0,
                    baseBitmap.width,
                    baseBitmap.height,
                    matrix,
                    true
                )
            } else {
                baseBitmap
            }
            if (rotatedBitmap !== baseBitmap && !baseBitmap.isRecycled) {
                baseBitmap.recycle()
            }

            val working = rotatedBitmap
            val longest = maxOf(working.width, working.height)
            finalBitmap = if (longest > safeMaxDim) {
                val ratio = safeMaxDim.toFloat() / longest.toFloat()
                val targetW = (working.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (working.height * ratio).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(working, targetW, targetH, true).also { scaled ->
                    if (scaled !== working && !working.isRecycled) {
                        working.recycle()
                    }
                }
            } else {
                working
            }

            destinationFile.parentFile?.let { dir -> if (!dir.exists()) dir.mkdirs() }
            val tempFile = File(
                destinationFile.parentFile,
                ".tmp_${destinationFile.name}_${System.nanoTime()}"
            )
            try {
                FileOutputStream(tempFile).use { out ->
                    val ok = finalBitmap.compress(Bitmap.CompressFormat.JPEG, safeQuality, out)
                    if (!ok) {
                        throw IllegalStateException("Gagal mengompresi gambar ke JPEG.")
                    }
                    out.flush()
                    out.fd.sync()
                }
                if (!tempFile.exists() || tempFile.length() <= 0L) {
                    throw IllegalStateException("Berkas hasil kompresi kosong.")
                }
                if (destinationFile.exists()) {
                    destinationFile.delete()
                }
                if (!tempFile.renameTo(destinationFile)) {
                    tempFile.copyTo(destinationFile, overwrite = true)
                    tempFile.delete()
                }
            } catch (t: Throwable) {
                runCatching { tempFile.delete() }
                throw t
            }
            destinationFile
        } finally {
            listOf(baseBitmap, rotatedBitmap, finalBitmap).forEach { bmp ->
                if (bmp != null && !bmp.isRecycled) {
                    runCatching { bmp.recycle() }
                }
            }
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Int {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    when (exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270
                        else -> 0
                    }
                } ?: 0
            } else {
                0
            }
        }.getOrDefault(0)
    }
}

/**
 * Builds a Coil [ImageRequest] bounded strictly to [maxWidthPx] x [maxHeightPx] with
 * [Precision.INEXACT] so large user photos are downsampled cleanly off the main thread
 * and shared efficiently in memory cache without triggering Canvas/OOM crashes.
 */
@Composable
fun rememberBoundedImageRequest(
    model: Any?,
    maxWidthPx: Int = 900,
    maxHeightPx: Int = 900,
    preferRgb565: Boolean = true,
    allowHardware: Boolean = false
): ImageRequest {
    val context = LocalContext.current
    val safeW = maxWidthPx.coerceIn(96, 1440)
    val safeH = maxHeightPx.coerceIn(96, 1440)
    return remember(model, safeW, safeH, preferRgb565, allowHardware) {
        ImageRequest.Builder(context)
            .data(model)
            .size(safeW, safeH)
            .precision(Precision.INEXACT)
            .bitmapConfig(if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)
            .allowHardware(allowHardware)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(180)
            .build()
    }
}

/**
 * Asynchronous bounded image renderer for card covers, archive cards, and Explore hero visuals.
 * Measures container bounds via [onSizeChanged] (without [BoxWithConstraints] / SubcomposeLayout
 * so it works safely inside [IntrinsicSize] containers), constrains decode size accordingly,
 * shows a lightweight pulsing shimmer while loading, and degrades gracefully on broken/corrupt files.
 */
@Composable
fun BoundedAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier.fillMaxSize(),
    contentScale: ContentScale = ContentScale.Crop,
    maxDecodePx: Int = 1080,
    preferRgb565: Boolean = true,
    loadingBackgroundColor: Color = Color(0xFF0A2434),
    fallbackContent: (@Composable BoxScope.() -> Unit)? = null
) {
    var loadState by remember(model) { mutableStateOf<AsyncImagePainter.State?>(null) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val defaultDim = 720.coerceAtMost(maxDecodePx)
    val targetW = if (containerSize.width > 0) containerSize.width.coerceIn(120, maxDecodePx) else defaultDim
    val targetH = if (containerSize.height > 0) containerSize.height.coerceIn(120, maxDecodePx) else defaultDim

    val request = rememberBoundedImageRequest(
        model = model,
        maxWidthPx = targetW,
        maxHeightPx = targetH,
        preferRgb565 = preferRgb565,
        allowHardware = false
    )

    Box(
        modifier = modifier.onSizeChanged { containerSize = it }
    ) {
        if (loadState is AsyncImagePainter.State.Error && fallbackContent != null) {
            Box(modifier = Modifier.fillMaxSize(), content = fallbackContent)
        } else {
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = contentScale,
                onLoading = { loadState = it },
                onSuccess = { loadState = it },
                onError = { loadState = it },
                modifier = imageModifier
            )

            when (loadState) {
                null, is AsyncImagePainter.State.Loading -> {
                    LightweightImageShimmer(
                        baseColor = loadingBackgroundColor,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is AsyncImagePainter.State.Error -> {
                    if (fallbackContent != null) {
                        Box(modifier = Modifier.fillMaxSize(), content = fallbackContent)
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(loadingBackgroundColor.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BrokenImage,
                                contentDescription = contentDescription,
                                tint = Color.White.copy(alpha = 0.55f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
fun LightweightImageShimmer(
    baseColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "lunari_img_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.48f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lunari_shimmer_alpha"
    )
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    baseColor.copy(alpha = alpha),
                    baseColor.copy(alpha = (alpha + 0.14f).coerceAtMost(0.75f))
                )
            )
        )
    )
}
