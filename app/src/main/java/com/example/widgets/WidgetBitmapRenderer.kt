package com.example.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.ui.theme.LunariCustomizationStore
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ResolvedWidgetPalette(
    val topColor: Int,
    val bottomColor: Int,
    val borderColor: Int,
    val accentColor: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val surfaceRowColor: Int,
    val isDark: Boolean
)

object WidgetBitmapRenderer {

    fun resolvePalette(config: WidgetConfig): ResolvedWidgetPalette {
        val preset = config.themePreset
        val effectiveDark = when (config.toneMode) {
            WidgetToneMode.LIGHT -> false
            WidgetToneMode.DARK -> true
            WidgetToneMode.AUTO -> preset.isDark
        }

        val baseTop = if (preset == WidgetThemePreset.CUSTOM_COLOR) {
            config.customBgColorHex.toInt()
        } else {
            preset.topColorHex.toInt()
        }
        val baseBottom = if (preset == WidgetThemePreset.CUSTOM_COLOR) {
            darkenColor(config.customBgColorHex.toInt(), 0.72f)
        } else {
            preset.bottomColorHex.toInt()
        }

        val finalTop: Int
        val finalBottom: Int
        if (config.toneMode == WidgetToneMode.DARK && !preset.isDark) {
            finalTop = Color.argb(255, 16, 40, 62)
            finalBottom = Color.argb(255, 9, 23, 38)
        } else if (config.toneMode == WidgetToneMode.LIGHT && preset.isDark) {
            finalTop = Color.argb(255, 224, 240, 252)
            finalBottom = Color.argb(255, 195, 223, 246)
        } else {
            finalTop = baseTop
            finalBottom = baseBottom
        }

        val textPrimary = if (config.customTextColorHex != 0L) {
            config.customTextColorHex.toInt()
        } else if (effectiveDark) {
            if (preset.isDark) preset.textColorHex.toInt() else Color.argb(255, 242, 250, 255)
        } else {
            if (!preset.isDark) preset.textColorHex.toInt() else Color.argb(255, 14, 41, 66)
        }

        val textSecondary = if (config.customTextColorHex != 0L) {
            Color.argb(
                205,
                Color.red(textPrimary),
                Color.green(textPrimary),
                Color.blue(textPrimary)
            )
        } else if (effectiveDark) {
            Color.argb(215, 184, 220, 238)
        } else {
            Color.argb(215, 52, 89, 122)
        }

        val accentColor = if (effectiveDark) {
            if (preset.isDark) preset.accentColorHex.toInt() else Color.argb(255, 110, 214, 245)
        } else {
            if (!preset.isDark) preset.accentColorHex.toInt() else Color.argb(255, 30, 92, 139)
        }

        val borderColor = if (effectiveDark) {
            Color.argb(95, 150, 220, 248)
        } else {
            Color.argb(170, 255, 255, 255)
        }

        val surfaceRowColor = if (effectiveDark) {
            Color.argb(46, 255, 255, 255)
        } else {
            Color.argb(128, 255, 255, 255)
        }

        return ResolvedWidgetPalette(
            topColor = finalTop,
            bottomColor = finalBottom,
            borderColor = borderColor,
            accentColor = accentColor,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            surfaceRowColor = surfaceRowColor,
            isDark = effectiveDark
        )
    }

    /**
     * Renders a memory-bounded card background Bitmap (<= 480x360 px) supporting gradient presets,
     * glassmorphic top sheen, rounded corners, configurable alpha transparency, and optional custom background photo.
     */
    fun renderCardBackgroundBitmap(
        context: Context,
        config: WidgetConfig,
        widthPx: Int = 460,
        heightPx: Int = 260
    ): Bitmap {
        val safeW = widthPx.coerceIn(160, 520)
        val safeH = heightPx.coerceIn(120, 460)
        val palette = resolvePalette(config)
        val alphaInt = (config.transparencyAlpha.coerceIn(0.35f, 1.0f) * 255f).roundToInt()
        val cornerPx = config.cornerStyle.radiusDp * (safeW / 320f)

        val output = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val rect = RectF(0f, 0f, safeW.toFloat(), safeH.toFloat())

        val clipPath = android.graphics.Path().apply {
            addRoundRect(rect, cornerPx, cornerPx, android.graphics.Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // 1. Optional custom image background (downsampled safely)
        val bgImagePath = config.customBgImagePath.trim()
        var drewBgImage = false
        if (bgImagePath.isNotBlank() && File(bgImagePath).exists()) {
            val photo = decodeBoundedBitmap(bgImagePath, safeW, safeH)
            if (photo != null) {
                try {
                    val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = alphaInt
                    }
                    drawCenterCropBitmap(canvas, photo, rect, imgPaint)
                    drewBgImage = true
                } finally {
                    if (!photo.isRecycled) runCatching { photo.recycle() }
                }
            }
        }

        // 2. Gradient fill (or readable scrim over custom image)
        val topAlpha = if (drewBgImage) {
            if (palette.isDark) (alphaInt * 0.62f).roundToInt() else (alphaInt * 0.56f).roundToInt()
        } else {
            alphaInt
        }
        val bottomAlpha = if (drewBgImage) {
            if (palette.isDark) (alphaInt * 0.78f).roundToInt() else (alphaInt * 0.68f).roundToInt()
        } else {
            alphaInt
        }
        val topCol = applyAlpha(palette.topColor, topAlpha)
        val bottomCol = applyAlpha(palette.bottomColor, bottomAlpha)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                safeW * 0.35f,
                safeH.toFloat(),
                topCol,
                bottomCol,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, bgPaint)

        // 3. Soft dreamy light sheen for Persuari glassmorphism identity
        if (!drewBgImage && config.themePreset != WidgetThemePreset.VINTAGE_PAPER) {
            val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    safeW * 0.85f,
                    safeH * 0.16f,
                    safeW * 0.55f,
                    applyAlpha(palette.accentColor, (alphaInt * 0.22f).roundToInt()),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, orbPaint)
        }

        canvas.restore()

        // 4. Crisp hairline border
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, safeW / 240f)
            color = palette.borderColor
        }
        val borderRect = RectF(1f, 1f, safeW - 1f, safeH - 1f)
        canvas.drawRoundRect(borderRect, cornerPx, cornerPx, strokePaint)

        return output
    }

    /**
     * Loads and crops a user photo safely for RemoteViews Gallery Widget without risking OOM or
     * binder IPC TransactionTooLargeException (strictly <= 440px longest edge).
     */
    fun decodeBoundedRoundedBitmap(
        filePath: String,
        targetWidthPx: Int = 420,
        targetHeightPx: Int = 420,
        cornerRadiusPx: Float = 32f
    ): Bitmap? {
        val raw = decodeBoundedBitmap(filePath, targetWidthPx, targetHeightPx) ?: return null
        return try {
            val outW = targetWidthPx.coerceIn(120, 440)
            val outH = targetHeightPx.coerceIn(120, 440)
            val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val rect = RectF(0f, 0f, outW.toFloat(), outH.toFloat())
            val clipPath = android.graphics.Path().apply {
                addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, android.graphics.Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            drawCenterCropBitmap(
                canvas,
                raw,
                rect,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            canvas.restore()
            out
        } finally {
            if (!raw.isRecycled) runCatching { raw.recycle() }
        }
    }

    fun renderLunariMascotBitmap(
        context: Context,
        moodPreset: WidgetLunariMoodPreset,
        sizePx: Int = 180
    ): Bitmap {
        val safeSize = sizePx.coerceIn(96, 220)
        val out = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        // Subtle aura ring matching user's Lunari customization palette
        val custom = LunariCustomizationStore.load(context)
        val glowArgb = colorToArgb(custom.mantlePalette.glowColor)
        val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                safeSize / 2f,
                safeSize / 2f,
                safeSize * 0.48f,
                applyAlpha(glowArgb, 82),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(safeSize / 2f, safeSize / 2f, safeSize * 0.48f, auraPaint)

        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, moodPreset.drawableRes, opts)
        var sample = 1
        while ((opts.outWidth / sample) > safeSize * 2 || (opts.outHeight / sample) > safeSize * 2) {
            sample *= 2
        }
        val loadOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val mascot = BitmapFactory.decodeResource(context.resources, moodPreset.drawableRes, loadOpts)
        if (mascot != null) {
            try {
                val pad = safeSize * 0.08f
                val dst = RectF(pad, pad, safeSize - pad, safeSize - pad)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                val srcRect = Rect(0, 0, mascot.width, mascot.height)
                canvas.drawBitmap(mascot, srcRect, dst, paint)
            } finally {
                if (!mascot.isRecycled) runCatching { mascot.recycle() }
            }
        }
        return out
    }

    /**
     * Renders a styled multi-line text banner using the user's selected bundled font (.ttf)
     * cleanly into a small transparent Bitmap so RemoteViews displays real serif/handwritten fonts
     * across API 24-36.
     */
    fun renderStyledTextBitmap(
        context: Context,
        text: String,
        fontStyle: WidgetFontStyle,
        textColor: Int,
        textSizeSp: Float,
        maxWidthPx: Int = 520,
        maxLines: Int = 3
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceIn(1f, 3.5f)
        val typeface = runCatching {
            ResourcesCompat.getFont(context, fontStyle.fontRes)
        }.getOrNull() ?: Typeface.DEFAULT

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = (textSizeSp * density).coerceIn(18f, 68f)
            this.typeface = typeface
        }
        val safeWidth = maxWidthPx.coerceIn(180, 680)
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, textPaint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.08f)
            .setMaxLines(maxLines)
            .build()

        val h = layout.height.coerceIn(24, 240)
        val bmp = Bitmap.createBitmap(safeWidth, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        layout.draw(canvas)
        return bmp
    }

    fun decodeBoundedBitmap(
        filePath: String,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        val file = File(filePath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while ((bounds.outWidth / sample) > targetW * 2 || (bounds.outHeight / sample) > targetH * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
    }

    private fun drawCenterCropBitmap(
        canvas: Canvas,
        src: Bitmap,
        dstRect: RectF,
        paint: Paint
    ) {
        val scale = max(dstRect.width() / src.width, dstRect.height() / src.height)
        val dx = dstRect.left + (dstRect.width() - src.width * scale) / 2f
        val dy = dstRect.top + (dstRect.height() - src.height * scale) / 2f
        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(dx, dy)
        }
        canvas.drawBitmap(src, matrix, paint)
    }

    fun applyAlpha(color: Int, alpha: Int): Int {
        return Color.argb(
            alpha.coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
    }

    private fun darkenColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).roundToInt().coerceIn(0, 255)
        return Color.argb(255, r, g, b)
    }

    private fun colorToArgb(color: androidx.compose.ui.graphics.Color): Int {
        return Color.argb(
            (color.alpha * 255f).roundToInt().coerceIn(0, 255),
            (color.red * 255f).roundToInt().coerceIn(0, 255),
            (color.green * 255f).roundToInt().coerceIn(0, 255),
            (color.blue * 255f).roundToInt().coerceIn(0, 255)
        )
    }
}
