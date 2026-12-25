package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.roundToInt

/**
 * Memory-safe, OOM-resilient image downsampling, EXIF orientation normalization,
 * and JPEG compression utility used by card cover editors, Jurnal/Pustaka covers,
 * Theme Studio, Music Album Art, and media uploads.
 */
object SafeImageProcessor {

    private const val MIN_SAMPLE_SIZE = 1
    private const val MAX_DECODE_DIMENSION_DEFAULT = 1080

    /**
     * Stages [sourceUri] in a single read pass into a temporary local file (using `openInputStream`
     * with `openFileDescriptor("r")` fallback so transient Photo Picker / OEM gallery URIs never fail
     * on multiple opens), decodes cleanly via API 28+ [ImageDecoder] (HEIC/WebP/wide-gamut/EXIF)
     * with bounded [BitmapFactory] fallback (`RGB_565` -> `ARGB_8888`), scales so longest edge
     * <= [maxDimensionPx], and writes atomically to [destinationFile] as JPEG.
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

        val stagedFile = File(
            context.cacheDir,
            ".img_stage_${System.nanoTime()}.tmp"
        )
        try {
            copyUriToFileOnce(context, sourceUri, stagedFile)

            var finalBitmap = decodeFromStagedFile(
                stagedFile = stagedFile,
                safeMaxDim = safeMaxDim,
                preferRgb565 = preferRgb565
            )

            try {
                val longest = maxOf(finalBitmap.width, finalBitmap.height)
                if (longest > safeMaxDim) {
                    val ratio = safeMaxDim.toFloat() / longest.toFloat()
                    val targetW = (finalBitmap.width * ratio).roundToInt().coerceAtLeast(1)
                    val targetH = (finalBitmap.height * ratio).roundToInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(finalBitmap, targetW, targetH, true)
                    if (scaled !== finalBitmap && !finalBitmap.isRecycled) {
                        finalBitmap.recycle()
                    }
                    finalBitmap = scaled
                }

                writeBitmapAtomicallyAsJpeg(finalBitmap, destinationFile, safeQuality)
                destinationFile
            } finally {
                if (!finalBitmap.isRecycled) {
                    runCatching { finalBitmap.recycle() }
                }
            }
        } catch (t: Throwable) {
            throw IllegalStateException(describeError(t), t)
        } finally {
            runCatching { if (stagedFile.exists()) stagedFile.delete() }
        }
    }

    /**
     * Compresses raw image [bytes] (for example embedded ID3 album artwork from an audio file)
     * safely into [destinationFile] as a bounded JPEG.
     */
    fun compressBytesToJpeg(
        bytes: ByteArray,
        destinationFile: File,
        maxDimensionPx: Int = 900,
        jpegQuality: Int = 84
    ): Result<File> = runCatching {
        if (bytes.isEmpty()) throw IllegalStateException("Data gambar kosong.")
        val safeMaxDim = maxDimensionPx.coerceIn(256, 2048)
        val safeQuality = jpegQuality.coerceIn(50, 95)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IllegalStateException("Format gambar sampul tidak valid.")
        }
        var sampleSize = 1
        while ((bounds.outWidth / sampleSize) > (safeMaxDim * 1.5f) ||
            (bounds.outHeight / sampleSize) > (safeMaxDim * 1.5f)
        ) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            ?: throw IllegalStateException("Gagal mendekode gambar sampul.")
        try {
            val longest = maxOf(bmp.width, bmp.height)
            if (longest > safeMaxDim) {
                val ratio = safeMaxDim.toFloat() / longest.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * ratio).roundToInt().coerceAtLeast(1),
                    (bmp.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== bmp && !bmp.isRecycled) bmp.recycle()
                bmp = scaled
            }
            writeBitmapAtomicallyAsJpeg(bmp, destinationFile, safeQuality)
            destinationFile
        } finally {
            if (!bmp.isRecycled) runCatching { bmp.recycle() }
        }
    }

    fun describeError(t: Throwable): String {
        val rawMsg = t.localizedMessage?.trim().orEmpty()
        return when (t) {
            is SecurityException ->
                "Izin akses gambar ditolak oleh sistem. Coba pilih ulang gambar atau gunakan Pilih Berkas."
            is FileNotFoundException ->
                "Berkas gambar tidak ditemukan atau belum terunduh ke perangkat."
            is OutOfMemoryError ->
                "Memori perangkat penuh saat memproses gambar resolusi tinggi."
            is IOException ->
                "Gagal membaca atau menyimpan berkas gambar (${rawMsg.ifBlank { "I/O error" }})."
            else -> {
                if (rawMsg.contains("Bitmap", ignoreCase = true) ||
                    rawMsg.contains("decode", ignoreCase = true) ||
                    rawMsg.contains("ImageDecoder", ignoreCase = true)
                ) {
                    "Format gambar tidak didukung atau berkas rusak ($rawMsg)."
                } else {
                    rawMsg.ifBlank { "Tidak bisa memproses gambar yang dipilih." }
                }
            }
        }
    }

    private fun copyUriToFileOnce(context: Context, sourceUri: Uri, stagedFile: File) {
        stagedFile.parentFile?.let { dir -> if (!dir.exists()) dir.mkdirs() }

        val resolver = context.contentResolver
        val copied = try {
            resolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(stagedFile).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                    output.flush()
                }
                true
            } ?: false
        } catch (sec: SecurityException) {
            throw sec
        } catch (fnf: FileNotFoundException) {
            throw fnf
        } catch (_: Throwable) {
            false
        }

        if (!copied || !stagedFile.exists() || stagedFile.length() <= 0L) {
            // Secondary single-pass read via ParcelFileDescriptor (helps on some OEM gallery providers)
            val pfd = resolver.openFileDescriptor(sourceUri, "r")
                ?: throw IllegalStateException(
                    "Berkas gambar tidak dapat dibuka dari galeri. Coba gunakan menu Pilih Berkas."
                )
            pfd.use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { input ->
                    FileOutputStream(stagedFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                        output.flush()
                    }
                }
            }
        }

        if (!stagedFile.exists() || stagedFile.length() <= 0L) {
            throw IllegalStateException("Berkas gambar kosong atau belum selesai diunduh dari cloud.")
        }
    }

    private fun decodeFromStagedFile(
        stagedFile: File,
        safeMaxDim: Int,
        preferRgb565: Boolean
    ): Bitmap {
        // 1. Primary path on Android 9+ (API 28+): ImageDecoder natively handles HEIC, HEIF, WebP,
        // wide-gamut PNG, and automatic EXIF orientation in a single safe pass.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedByPlatform = runCatching {
                val source = ImageDecoder.createSource(stagedFile)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val srcW = info.size.width
                    val srcH = info.size.height
                    val longest = maxOf(srcW, srcH)
                    if (longest > safeMaxDim && srcW > 0 && srcH > 0) {
                        val ratio = safeMaxDim.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (srcW * ratio).roundToInt().coerceAtLeast(1),
                            (srcH * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()

            if (decodedByPlatform != null) {
                return decodedByPlatform
            }
        }

        // 2. Fallback / API < 28 & Robolectric path: BitmapFactory with bounds + progressive OOM retry
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(stagedFile.absolutePath, boundsOpts)
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) {
            throw IllegalStateException("Format gambar tidak valid atau berkas gambar rusak.")
        }

        val exifTransform = readExifTransform(stagedFile)

        var sampleSize = MIN_SAMPLE_SIZE
        while ((srcW / sampleSize) > (safeMaxDim * 1.5f) || (srcH / sampleSize) > (safeMaxDim * 1.5f)) {
            sampleSize *= 2
        }

        var decoded: Bitmap? = null
        var attempt = 0
        var useArgb8888 = !preferRgb565
        while (decoded == null && attempt < 5) {
            try {
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = if (useArgb8888) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
                }
                decoded = BitmapFactory.decodeFile(stagedFile.absolutePath, decodeOpts)
                if (decoded == null) {
                    if (!useArgb8888) {
                        useArgb8888 = true
                    } else {
                        sampleSize *= 2
                    }
                }
            } catch (_: OutOfMemoryError) {
                sampleSize *= 2
                System.gc()
            }
            attempt++
        }

        val baseBitmap = decoded ?: throw IllegalStateException("Format gambar tidak dapat didekode ke memori.")
        if (exifTransform.isIdentity) return baseBitmap

        return try {
            val matrix = Matrix().apply {
                if (exifTransform.flipHorizontal) postScale(-1f, 1f)
                if (exifTransform.rotationDegrees != 0) postRotate(exifTransform.rotationDegrees.toFloat())
            }
            Bitmap.createBitmap(
                baseBitmap,
                0,
                0,
                baseBitmap.width,
                baseBitmap.height,
                matrix,
                true
            ).also { transformed ->
                if (transformed !== baseBitmap && !baseBitmap.isRecycled) {
                    baseBitmap.recycle()
                }
            }
        } catch (_: Throwable) {
            baseBitmap
        }
    }

    private fun writeBitmapAtomicallyAsJpeg(
        bitmap: Bitmap,
        destinationFile: File,
        jpegQuality: Int
    ) {
        destinationFile.parentFile?.let { dir -> if (!dir.exists()) dir.mkdirs() }
        val tempFile = File(
            destinationFile.parentFile,
            ".tmp_${destinationFile.name}_${System.nanoTime()}"
        )
        try {
            FileOutputStream(tempFile).use { out ->
                val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                if (!ok) {
                    throw IllegalStateException("Gagal mengompresi gambar ke JPEG.")
                }
                out.flush()
                out.fd.sync()
            }
            if (!tempFile.exists() || tempFile.length() <= 0L) {
                throw IllegalStateException("Berkas hasil kompresi gambar kosong.")
            }
            if (destinationFile.exists()) {
                destinationFile.delete()
            }
            if (!tempFile.renameTo(destinationFile)) {
                tempFile.copyTo(destinationFile, overwrite = true)
                tempFile.delete()
            }
            if (!destinationFile.exists() || destinationFile.length() <= 0L) {
                throw IllegalStateException("Gambar tidak tersimpan di penyimpanan internal.")
            }
        } catch (t: Throwable) {
            runCatching { tempFile.delete() }
            throw t
        }
    }

    private data class ExifTransform(
        val rotationDegrees: Int = 0,
        val flipHorizontal: Boolean = false
    ) {
        val isIdentity: Boolean get() = rotationDegrees == 0 && !flipHorizontal
    }

    private fun readExifTransform(file: File): ExifTransform {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> ExifTransform(90, false)
                ExifInterface.ORIENTATION_ROTATE_180 -> ExifTransform(180, false)
                ExifInterface.ORIENTATION_ROTATE_270 -> ExifTransform(270, false)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> ExifTransform(0, true)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> ExifTransform(180, true)
                ExifInterface.ORIENTATION_TRANSPOSE -> ExifTransform(90, true)
                ExifInterface.ORIENTATION_TRANSVERSE -> ExifTransform(270, true)
                else -> ExifTransform()
            }
        }.getOrDefault(ExifTransform())
    }
}

@Stable
class SafeImagePickerController internal constructor(
    private val launchPhotoPicker: () -> Unit,
    private val launchDocumentFallback: () -> Unit
) {
    /** Launches Android Photo Picker and automatically falls back to Document Picker if unavailable. */
    fun launchGallery() = launchPhotoPicker()

    /** Explicitly opens the system Document/Files picker filtered to image MIME types. */
    fun launchFiles() = launchDocumentFallback()
}

/**
 * Unified, zero-permission Android image picker helper used across Home Card Covers,
 * Theme Studio, Jurnal/Catatan Covers, Pustaka, Koleksi, Profil, and Music Album Covers.
 *
 * - Primary: [ActivityResultContracts.PickVisualMedia] (zero storage permissions needed).
 * - Fallback: [ActivityResultContracts.OpenDocument] (image MIME filter) if Photo Picker throws
 *   [ActivityNotFoundException] or fails on OEM ROMs.
 * - Automatically calls `takePersistableUriPermission` inside `runCatching` when supported.
 */
@Composable
fun rememberSafeImagePicker(
    onImagePicked: (Uri) -> Unit,
    onError: (String) -> Unit = {}
): SafeImagePickerController {
    val context = LocalContext.current
    val currentOnPicked by rememberUpdatedState(onImagePicked)
    val currentOnError by rememberUpdatedState(onError)

    fun handleUri(uri: Uri?) {
        if (uri == null) return
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        currentOnPicked(uri)
    }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        handleUri(uri)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        handleUri(uri)
    }

    return remember(context, photoPickerLauncher, documentLauncher) {
        SafeImagePickerController(
            launchPhotoPicker = {
                try {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } catch (_: ActivityNotFoundException) {
                    runCatching {
                        documentLauncher.launch(arrayOf("image/*"))
                    }.onFailure { err ->
                        currentOnError("Pemilih gambar tidak tersedia: ${SafeImageProcessor.describeError(err)}")
                    }
                } catch (t: Throwable) {
                    runCatching {
                        documentLauncher.launch(arrayOf("image/*"))
                    }.onFailure { err ->
                        currentOnError("Gagal membuka galeri: ${SafeImageProcessor.describeError(err ?: t)}")
                    }
                }
            },
            launchDocumentFallback = {
                runCatching {
                    documentLauncher.launch(arrayOf("image/*"))
                }.onFailure { err ->
                    currentOnError("Gagal membuka pemilih berkas: ${SafeImageProcessor.describeError(err)}")
                }
            }
        )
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
