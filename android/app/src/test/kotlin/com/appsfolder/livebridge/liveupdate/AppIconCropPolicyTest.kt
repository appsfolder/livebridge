package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AppIconCropPolicyTest {

    private fun drawSquircleIcon(
        size: Int,
        outerRadiusFrac: Float,
        outerColor: Int,
        innerInset: Int = -1,
        innerColor: Int = 0
    ): IntArray {
        val pixels = IntArray(size * size)
        val cx = (size - 1) / 2f
        val cy = (size - 1) / 2f
        val outerHalf = size / 2f
        val outerCornerR = size * outerRadiusFrac

        fun insideRoundedSquare(x: Int, y: Int, left: Float, top: Float, right: Float, bottom: Float, r: Float): Boolean {
            if (x < left || x > right || y < top || y > bottom) return false
            val ix = when {
                x < left + r -> left + r
                x > right - r -> right - r
                else -> x.toFloat()
            }
            val iy = when {
                y < top + r -> top + r
                y > bottom - r -> bottom - r
                else -> y.toFloat()
            }
            val dx = x - ix
            val dy = y - iy
            return dx * dx + dy * dy <= r * r
        }

        val innerLeft = innerInset.toFloat()
        val innerTop = innerInset.toFloat()
        val innerRight = (size - 1 - innerInset).toFloat()
        val innerBottom = (size - 1 - innerInset).toFloat()
        val innerR = (innerRight - innerLeft) * 0.24f

        for (y in 0 until size) {
            for (x in 0 until size) {
                val inOuter = insideRoundedSquare(x, y, 0f, 0f, size - 1f, size - 1f, outerCornerR)
                if (!inOuter) continue
                var col = outerColor
                if (innerInset >= 0 && insideRoundedSquare(x, y, innerLeft, innerTop, innerRight, innerBottom, innerR)) {
                    col = innerColor
                }
                pixels[y * size + x] = col
            }
        }
        return pixels
    }

    @Test
    fun `crops dark icon pack squircle out of white tray to full size`() {
        val size = 100
        // Mimics Theme Park icon pack: 60% dark rounded squircle inside a white One UI squircle tray
        val pixels = drawSquircleIcon(
            size = size,
            outerRadiusFrac = 0.28f,
            outerColor = 0xFFFFFFFF.toInt(),
            innerInset = 20,
            innerColor = 0xFF1E1E22.toInt()
        )
        val crop = AppIconCropPolicy.computeIconPackCrop(pixels, size, size)
        assertNotNull(crop)
        assertTrue(crop!!.left in 20..21)
        assertTrue(crop.top in 20..21)
        assertTrue(crop.right in 79..80)
        assertTrue(crop.bottom in 79..80)
    }

    @Test
    fun `trims transparent outer margin on standalone icon pack bitmap`() {
        val size = 100
        val pixels = IntArray(size * size)
        for (y in 16 until 84) {
            for (x in 16 until 84) {
                pixels[y * size + x] = 0xFF202024.toInt()
            }
        }
        val crop = AppIconCropPolicy.computeIconPackCrop(pixels, size, size)
        assertNotNull(crop)
        assertTrue(crop!!.left in 15..17)
        assertTrue(crop.top in 15..17)
        assertTrue(crop.width in 66..70)
    }

    @Test
    fun `does not crop wide glyph like YouTube or Gmail on white squircle`() {
        val size = 100
        val pixels = drawSquircleIcon(
            size = size,
            outerRadiusFrac = 0.28f,
            outerColor = 0xFFFFFFFF.toInt()
        )
        // Draw wide red rectangle (YouTube-like play button: 64x42)
        for (y in 29 until 71) {
            for (x in 18 until 82) {
                pixels[y * size + x] = 0xFFFF0000.toInt()
            }
        }
        val crop = AppIconCropPolicy.computeIconPackCrop(pixels, size, size)
        assertNull(crop)
    }

    @Test
    fun `does not crop circle logo like Chrome on white squircle`() {
        val size = 100
        val pixels = drawSquircleIcon(
            size = size,
            outerRadiusFrac = 0.28f,
            outerColor = 0xFFFFFFFF.toInt()
        )
        val cx = 49.5f
        val cy = 49.5f
        val r = 30f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = x - cx
                val dy = y - cy
                if (dx * dx + dy * dy <= r * r) {
                    pixels[y * size + x] = 0xFF4285F4.toInt()
                }
            }
        }
        val crop = AppIconCropPolicy.computeIconPackCrop(pixels, size, size)
        assertNull(crop)
    }

    @Test
    fun `leaves already full-bleed dark icon untouched`() {
        val size = 100
        val pixels = drawSquircleIcon(
            size = size,
            outerRadiusFrac = 0.28f,
            outerColor = 0xFF1A1A1E.toInt()
        )
        val crop = AppIconCropPolicy.computeIconPackCrop(pixels, size, size)
        assertNull(crop)
    }

    @Test
    fun `detects padded icon pack foreground layer inside AdaptiveIconDrawable`() {
        val size = 108
        val pixels = IntArray(size * size)
        // Dark rounded square occupying 18..90 inside 108x108 transparent adaptive canvas
        for (y in 18 until 90) {
            for (x in 18 until 90) {
                pixels[y * size + x] = 0xFF1B1B1F.toInt()
            }
        }
        val crop = AppIconCropPolicy.findSelfContainedForegroundCrop(
            pixels = pixels,
            width = size,
            height = size,
            backgroundIsLightOrEmpty = true
        )
        assertNotNull(crop)
        assertEquals(18, crop!!.left)
        assertEquals(90, crop.right)
    }
}
