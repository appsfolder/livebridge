package com.appsfolder.livebridge.liveupdate

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Normalizes launcher/icon-pack drawables so third-party icon packs (e.g. Samsung Theme Park /
 * OneGlass) fill the full expanded Live Notification icon slot instead of appearing shrunk inside
 * a white adaptive tray or transparent outer padding.
 */
internal object AppIconCropPolicy {

    data class CropRect(
        val left: Int,
        val top: Int,
        val right: Int, // exclusive
        val bottom: Int // exclusive
    ) {
        val width: Int get() = (right - left).coerceAtLeast(0)
        val height: Int get() = (bottom - top).coerceAtLeast(0)
    }

    private const val ALPHA_OPAQUE_THRESHOLD = 24
    private const val WHITE_TRAY_MIN_LUMA = 0.85f
    private const val WHITE_TRAY_MAX_CHROMA = 28
    private const val TRAY_COLOR_TOLERANCE = 32
    private const val INNER_COLOR_DIFF_THRESHOLD = 42

    /**
     * Renders an application icon drawable to a full-size square bitmap (`targetSize x targetSize`),
     * removing transparent padding and Samsung/Theme Park white tray frames around self-contained
     * icon-pack icons while leaving normal glyph-on-white icons (Gmail, YouTube, Chrome) intact.
     */
    fun renderFullSizeIcon(drawable: Drawable, targetSize: Int = 192): Bitmap {
        val size = targetSize.coerceIn(48, 512)

        // 1. If this is an AdaptiveIconDrawable, inspect its foreground layer first.
        // Many Samsung Theme Park icon packs place the complete themed icon inside `foreground`
        // (shrunk into the 72dp safe zone) over a solid white or transparent `background`.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            val fg = drawable.foreground
            val bg = drawable.background
            if (fg != null) {
                val fgBitmap = renderDrawableToBitmap(fg, size)
                val fgPixels = IntArray(size * size)
                fgBitmap.getPixels(fgPixels, 0, size, 0, 0, size, size)
                val bgIsLightOrEmpty = isBackgroundLightOrTransparent(bg, size)
                val fgCrop = findSelfContainedForegroundCrop(fgPixels, size, size, bgIsLightOrEmpty)
                if (fgCrop != null) {
                    val result = cropAndScaleFullSize(fgBitmap, fgCrop, size)
                    fgBitmap.recycle()
                    return result
                }
                fgBitmap.recycle()
            }
        }

        // 2. Render full drawable (or grab existing bitmap if BitmapDrawable).
        val baseBitmap = if (drawable is BitmapDrawable && drawable.bitmap != null &&
            drawable.bitmap.width in 1..512 && drawable.bitmap.height in 1..512
        ) {
            drawable.bitmap
        } else {
            renderDrawableToBitmap(drawable, size)
        }

        val w = baseBitmap.width
        val h = baseBitmap.height
        val pixels = IntArray(w * h)
        baseBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val crop = computeIconPackCrop(pixels, w, h)
        if (crop == null) {
            return if (baseBitmap.width == size && baseBitmap.height == size) {
                baseBitmap
            } else {
                Bitmap.createScaledBitmap(baseBitmap, size, size, true)
            }
        }

        return cropAndScaleFullSize(baseBitmap, crop, size)
    }

    private fun renderDrawableToBitmap(drawable: Drawable, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val oldBounds = Rect(drawable.bounds)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        drawable.bounds = oldBounds
        return out
    }

    private fun isBackgroundLightOrTransparent(background: Drawable?, size: Int): Boolean {
        if (background == null) return true
        val sampleSize = 24.coerceAtMost(size)
        val bmp = renderDrawableToBitmap(background, sampleSize)
        val pixels = IntArray(sampleSize * sampleSize)
        bmp.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
        bmp.recycle()
        return isUniformLightOrTransparent(pixels)
    }

    internal fun isUniformLightOrTransparent(pixels: IntArray): Boolean {
        if (pixels.isEmpty()) return true
        var opaqueCount = 0
        var lightCount = 0
        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < ALPHA_OPAQUE_THRESHOLD) continue
            opaqueCount++
            if (isLightNeutral(px)) lightCount++
        }
        if (opaqueCount == 0) return true
        return lightCount.toFloat() / opaqueCount.toFloat() >= 0.90f
    }

    /**
     * Checks whether an AdaptiveIconDrawable's foreground layer is itself a complete, padded
     * icon-pack icon (e.g. a dark rounded square centered inside 108dp bounds).
     */
    internal fun findSelfContainedForegroundCrop(
        pixels: IntArray,
        width: Int,
        height: Int,
        backgroundIsLightOrEmpty: Boolean
    ): CropRect? {
        val bounds = findAlphaBounds(pixels, width, height) ?: return null
        val bw = bounds.width
        val bh = bounds.height
        if (bw < width * 0.40f || bh < height * 0.40f) return null

        // If background is completely transparent, trimming transparent margins is always safe
        // when there is noticeable outer padding.
        val hasPadding = bw < width * 0.94f || bh < height * 0.94f
        if (!hasPadding) return null

        if (!backgroundIsLightOrEmpty) {
            return null
        }

        // Verify the foreground is a complete solid icon-pack icon (squircle / rounded square),
        // NOT a floating glyph like Gmail's M, YouTube's play button, or Chrome's circle.
        return if (isSelfContainedSolidSquircleIcon(pixels, width, height, bounds, trayColor = null)) {
            bounds
        } else {
            null
        }
    }

    /**
     * Pure Kotlin pixel analysis for flattened/BitmapDrawable icons:
     * 1) Trims transparent outer padding if present.
     * 2) If a uniform light/white outer tray frames a self-contained squircle icon-pack icon,
     *    returns the tight inner icon bounds so it scales edge-to-edge.
     */
    internal fun computeIconPackCrop(pixels: IntArray, width: Int, height: Int): CropRect? {
        if (width < 16 || height < 16 || pixels.size < width * height) return null

        val alphaBounds = findAlphaBounds(pixels, width, height) ?: return null
        val trimmedWidth = alphaBounds.width
        val trimmedHeight = alphaBounds.height
        if (trimmedWidth < 12 || trimmedHeight < 12) return null

        val hasTransparentPadding = trimmedWidth <= (width * 0.94f).roundToInt() ||
            trimmedHeight <= (height * 0.94f).roundToInt()

        // Inspect the opaque outer rim inside alphaBounds for a uniform white/light tray frame.
        val trayColor = detectLightOuterTrayColor(pixels, width, height, alphaBounds)
        if (trayColor != null) {
            val innerBounds = findNonTrayBounds(pixels, width, height, alphaBounds, trayColor)
            if (innerBounds != null) {
                val insetRatioW = innerBounds.width.toFloat() / trimmedWidth.toFloat()
                val insetRatioH = innerBounds.height.toFloat() / trimmedHeight.toFloat()
                val isInset = insetRatioW in 0.45f..0.94f && insetRatioH in 0.45f..0.94f
                val centerX = (innerBounds.left + innerBounds.right) * 0.5f
                val centerY = (innerBounds.top + innerBounds.bottom) * 0.5f
                val expectedX = (alphaBounds.left + alphaBounds.right) * 0.5f
                val expectedY = (alphaBounds.top + alphaBounds.bottom) * 0.5f
                val isCentered = abs(centerX - expectedX) <= trimmedWidth * 0.10f &&
                    abs(centerY - expectedY) <= trimmedHeight * 0.10f

                if (isInset && isCentered &&
                    isSelfContainedSolidSquircleIcon(pixels, width, height, innerBounds, trayColor)
                ) {
                    return innerBounds
                }
            }
        }

        // Otherwise, if there was transparent padding (e.g. a Play Store icon pack PNG with
        // transparent margin around the squircle), trim the transparent padding cleanly.
        if (hasTransparentPadding) {
            // Keep a square crop centered on alphaBounds so aspect ratio is never distorted.
            val side = max(trimmedWidth, trimmedHeight)
            val cx = (alphaBounds.left + alphaBounds.right) / 2
            val cy = (alphaBounds.top + alphaBounds.bottom) / 2
            val left = (cx - side / 2).coerceIn(0, (width - side).coerceAtLeast(0))
            val top = (cy - side / 2).coerceIn(0, (height - side).coerceAtLeast(0))
            return CropRect(
                left = left,
                top = top,
                right = (left + side).coerceAtMost(width),
                bottom = (top + side).coerceAtMost(height)
            )
        }

        return null
    }

    private fun findAlphaBounds(pixels: IntArray, width: Int, height: Int): CropRect? {
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val a = (pixels[row + x] ushr 24) and 0xFF
                if (a >= ALPHA_OPAQUE_THRESHOLD) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return CropRect(minX, minY, maxX + 1, maxY + 1)
    }

    private fun detectLightOuterTrayColor(
        pixels: IntArray,
        width: Int,
        height: Int,
        bounds: CropRect
    ): Int? {
        val bw = bounds.width
        val bh = bounds.height
        val insetX = max(2, (bw * 0.04f).roundToInt())
        val insetY = max(2, (bh * 0.04f).roundToInt())
        val cx = bounds.left + bw / 2
        val cy = bounds.top + bh / 2

        val samples = listOf(
            pixelAt(pixels, width, height, cx, bounds.top + insetY),
            pixelAt(pixels, width, height, cx, bounds.bottom - 1 - insetY),
            pixelAt(pixels, width, height, bounds.left + insetX, cy),
            pixelAt(pixels, width, height, bounds.right - 1 - insetX, cy)
        )
        if (samples.any { ((it ushr 24) and 0xFF) < 200 || !isLightNeutral(it) }) {
            return null
        }
        val ref = samples.first()
        if (samples.any { colorDistance(it, ref) > TRAY_COLOR_TOLERANCE }) {
            return null
        }
        return ref
    }

    private fun findNonTrayBounds(
        pixels: IntArray,
        width: Int,
        height: Int,
        outer: CropRect,
        trayColor: Int
    ): CropRect? {
        var minX = outer.right
        var minY = outer.bottom
        var maxX = outer.left - 1
        var maxY = outer.top - 1
        for (y in outer.top until outer.bottom) {
            val row = y * width
            for (x in outer.left until outer.right) {
                val px = pixels[row + x]
                val a = (px ushr 24) and 0xFF
                if (a >= ALPHA_OPAQUE_THRESHOLD && colorDistance(px, trayColor) > INNER_COLOR_DIFF_THRESHOLD) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return CropRect(minX, minY, maxX + 1, maxY + 1)
    }

    private fun isSelfContainedSolidSquircleIcon(
        pixels: IntArray,
        width: Int,
        height: Int,
        inner: CropRect,
        trayColor: Int?
    ): Boolean {
        val iw = inner.width
        val ih = inner.height
        if (iw < 10 || ih < 10) return false

        // 1. Must be square-ish (rejects wide glyphs like YouTube play button or Gmail M).
        val aspect = min(iw, ih).toFloat() / max(iw, ih).toFloat()
        if (aspect < 0.86f) return false

        fun isInnerIconPixel(px: Int): Boolean {
            val a = (px ushr 24) and 0xFF
            if (a < ALPHA_OPAQUE_THRESHOLD) return false
            return trayColor == null || colorDistance(px, trayColor) > INNER_COLOR_DIFF_THRESHOLD
        }

        // 2. High solid fill density inside inner bounds (rounded-square/squircle icons fill >= 82%).
        var total = 0
        var filled = 0
        val stepX = max(1, iw / 24)
        val stepY = max(1, ih / 24)
        var y = inner.top
        while (y < inner.bottom) {
            var x = inner.left
            val row = y * width
            while (x < inner.right) {
                total++
                if (isInnerIconPixel(pixels[row + x])) filled++
                x += stepX
            }
            y += stepY
        }
        if (total == 0 || filled.toFloat() / total.toFloat() < 0.82f) return false

        // 3. All 4 edge midpoints (slightly inset) must be solid icon pixels.
        val edgeInsetX = max(1, (iw * 0.05f).roundToInt())
        val edgeInsetY = max(1, (ih * 0.05f).roundToInt())
        val cx = inner.left + iw / 2
        val cy = inner.top + ih / 2
        val midpoints = listOf(
            pixelAt(pixels, width, height, cx, inner.top + edgeInsetY),
            pixelAt(pixels, width, height, cx, inner.bottom - 1 - edgeInsetY),
            pixelAt(pixels, width, height, inner.left + edgeInsetX, cy),
            pixelAt(pixels, width, height, inner.right - 1 - edgeInsetX, cy)
        )
        if (midpoints.any { !isInnerIconPixel(it) }) return false

        // 4. Inner corner check at 13% diagonal inset:
        //    - A circle centered at (0.5, 0.5) has distance 0.523 > 0.50 -> OUTSIDE (protects Chrome).
        //    - A rounded square / One UI squircle is SOLIDLY INSIDE -> ACCEPTED.
        val cInsetX = (iw * 0.13f).roundToInt().coerceAtLeast(1)
        val cInsetY = (ih * 0.13f).roundToInt().coerceAtLeast(1)
        val corners = listOf(
            pixelAt(pixels, width, height, inner.left + cInsetX, inner.top + cInsetY),
            pixelAt(pixels, width, height, inner.right - 1 - cInsetX, inner.top + cInsetY),
            pixelAt(pixels, width, height, inner.left + cInsetX, inner.bottom - 1 - cInsetY),
            pixelAt(pixels, width, height, inner.right - 1 - cInsetX, inner.bottom - 1 - cInsetY)
        )
        return corners.all(::isInnerIconPixel)
    }

    private fun cropAndScaleFullSize(source: Bitmap, crop: CropRect, targetSize: Int): Bitmap {
        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // Check whether the cropped region's corners are already transparent/rounded.
        // If all 4 extreme corners are opaque (sharp square), apply a subtle One UI squircle clip.
        val c00 = source.getPixel(crop.left, crop.top)
        val c10 = source.getPixel((crop.right - 1).coerceAtLeast(crop.left), crop.top)
        val c01 = source.getPixel(crop.left, (crop.bottom - 1).coerceAtLeast(crop.top))
        val c11 = source.getPixel(
            (crop.right - 1).coerceAtLeast(crop.left),
            (crop.bottom - 1).coerceAtLeast(crop.top)
        )
        val hasSharpOpaqueCorners = listOf(c00, c10, c01, c11).all {
            ((it ushr 24) and 0xFF) >= 200
        }
        if (hasSharpOpaqueCorners) {
            val radius = targetSize * 0.32f
            val clipPath = Path().apply {
                addRoundRect(
                    RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat()),
                    radius,
                    radius,
                    Path.Direction.CW
                )
            }
            canvas.clipPath(clipPath)
        }

        val srcRect = Rect(crop.left, crop.top, crop.right, crop.bottom)
        val dstRect = Rect(0, 0, targetSize, targetSize)
        canvas.drawBitmap(source, srcRect, dstRect, paint)
        return out
    }

    private fun pixelAt(pixels: IntArray, width: Int, height: Int, x: Int, y: Int): Int {
        val cx = x.coerceIn(0, width - 1)
        val cy = y.coerceIn(0, height - 1)
        return pixels[cy * width + cx]
    }

    private fun isLightNeutral(argb: Int): Boolean {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        val chroma = max(r, max(g, b)) - min(r, min(g, b))
        return luma >= WHITE_TRAY_MIN_LUMA && chroma <= WHITE_TRAY_MAX_CHROMA
    }

    private fun colorDistance(a: Int, b: Int): Int {
        val dr = abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF))
        val dg = abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))
        val db = abs((a and 0xFF) - (b and 0xFF))
        return max(dr, max(dg, db))
    }
}
