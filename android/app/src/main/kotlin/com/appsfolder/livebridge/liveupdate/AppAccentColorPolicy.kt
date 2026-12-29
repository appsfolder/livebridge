package com.appsfolder.livebridge.liveupdate

import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal object AppAccentColorPolicy {
    const val DEFAULT_ACCENT_COLOR_ARGB: Int = 0xFF387AFF.toInt() // ONEUI-OK: LiveBridge One UI accent blue

    data class PresetColor(
        val name: String,
        val argb: Int
    )

    val PRESET_COLORS: List<PresetColor> = listOf(
        PresetColor("One UI Blue", 0xFF387AFF.toInt()),
        PresetColor("Royal Blue", 0xFF2563EB.toInt()),
        PresetColor("Indigo", 0xFF5B5CE6.toInt()),
        PresetColor("Purple", 0xFF8B5CF6.toInt()),
        PresetColor("Magenta", 0xFFD946EF.toInt()),
        PresetColor("Pink", 0xFFEC4899.toInt()),
        PresetColor("Coral Red", 0xFFE8453C.toInt()),
        PresetColor("Orange", 0xFFF97316.toInt()),
        PresetColor("Amber", 0xFFF59E1B.toInt()),
        PresetColor("Gold", 0xFFEAB308.toInt()),
        PresetColor("Emerald", 0xFF25B871.toInt()),
        PresetColor("Green", 0xFF1FAF38.toInt()),
        PresetColor("Teal", 0xFF14B8A6.toInt()),
        PresetColor("Cyan", 0xFF06B6D4.toInt()),
        PresetColor("Graphite", 0xFF4D4D52.toInt()),
        PresetColor("Midnight", 0xFF1C1C22.toInt())
    )

    fun normalizeOpaqueColor(argb: Int?): Int? {
        argb ?: return null
        return argb or 0xFF000000.toInt()
    }

    fun parseHexColor(raw: String?): Int? {
        val cleaned = raw?.trim()?.removePrefix("#").orEmpty()
        if (cleaned.length != 6 && cleaned.length != 8) return null
        val rgbHex = if (cleaned.length == 8) cleaned.substring(2) else cleaned
        val parsed = rgbHex.toIntOrNull(16) ?: return null
        return parsed or 0xFF000000.toInt()
    }

    fun formatHexRgb(argb: Int): String {
        return String.format(Locale.US, "#%06X", argb and 0x00FFFFFF)
    }

    fun isLightColor(argb: Int): Boolean {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return luminance > 0.62
    }

    fun resolveColor(
        mode: AppAccentColorMode,
        customArgb: Int?,
        sourceNotificationColor: Int,
        extractedAppIconColor: Int?,
        defaultColor: Int = DEFAULT_ACCENT_COLOR_ARGB
    ): Int {
        return when (mode) {
            AppAccentColorMode.CUSTOM -> normalizeOpaqueColor(customArgb) ?: defaultColor
            AppAccentColorMode.AUTO -> {
                val vibrantIcon = sanitizeVibrantColor(extractedAppIconColor)
                val vibrantSource = sanitizeVibrantColor(sourceNotificationColor)
                vibrantIcon
                    ?: vibrantSource
                    ?: sanitizeSourceColor(sourceNotificationColor)
                    ?: normalizeOpaqueColor(extractedAppIconColor)
                    ?: defaultColor
            }
            AppAccentColorMode.DEFAULT -> defaultColor
        }
    }

    private fun sanitizeVibrantColor(argb: Int?): Int? {
        val opaque = sanitizeSourceColor(argb ?: 0) ?: return null
        val r = ((opaque shr 16) and 0xFF) / 255.0
        val g = ((opaque shr 8) and 0xFF) / 255.0
        val b = (opaque and 0xFF) / 255.0
        val cMax = max(r, max(g, b))
        val cMin = min(r, min(g, b))
        val delta = cMax - cMin
        val sat = if (cMax <= 0.0001) 0.0 else delta / cMax
        // Skip near-black, near-white, or low-saturation neutral grays (e.g. #282828 YouTube dark gray).
        if (cMax < 0.18 || sat < 0.22 || delta < 0.08 || (cMax > 0.94 && sat < 0.15)) return null
        return opaque
    }

    private fun sanitizeSourceColor(sourceColor: Int): Int? {
        if (sourceColor == 0) return null
        val opaque = sourceColor or 0xFF000000.toInt()
        val rgb = opaque and 0x00FFFFFF
        // Ignore pure white / pure black placeholder colors.
        if (rgb == 0xFFFFFF || rgb == 0x000000) return null
        return opaque
    }

    /**
     * Extracts a vibrant dominant color from raw ARGB pixels (e.g. a downscaled 24x24 app icon).
     * Pure Kotlin so it runs fast and is unit-testable without Android graphics dependencies.
     */
    fun extractDominantColorFromPixels(pixels: IntArray): Int? {
        if (pixels.isEmpty()) return null
        // 24 hue buckets (15 degrees each)
        val bucketCount = 24
        val weights = DoubleArray(bucketCount)
        val sumR = DoubleArray(bucketCount)
        val sumG = DoubleArray(bucketCount)
        val sumB = DoubleArray(bucketCount)

        var fallbackCount = 0L
        var fallbackR = 0L
        var fallbackG = 0L
        var fallbackB = 0L

        for (pixel in pixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 128) continue
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF

            val rf = r / 255.0
            val gf = g / 255.0
            val bf = b / 255.0
            val cMax = max(rf, max(gf, bf))
            val cMin = min(rf, min(gf, bf))
            val delta = cMax - cMin
            val sat = if (cMax <= 0.0001) 0.0 else delta / cMax

            // Skip near-white or near-black background pixels
            if (cMax < 0.14 || (cMax > 0.92 && sat < 0.12)) continue

            fallbackCount++
            fallbackR += r
            fallbackG += g
            fallbackB += b

            if (sat < 0.18 || delta < 0.05) continue

            val hueDeg = when (cMax) {
                rf -> 60.0 * (((gf - bf) / delta) % 6.0)
                gf -> 60.0 * (((bf - rf) / delta) + 2.0)
                else -> 60.0 * (((rf - gf) / delta) + 4.0)
            }.let { if (it < 0.0) it + 360.0 else it }

            val bucket = ((hueDeg / 15.0).toInt()).coerceIn(0, bucketCount - 1)
            val weight = sat * sat * (0.4 + 0.6 * cMax)
            weights[bucket] += weight
            sumR[bucket] += r * weight
            sumG[bucket] += g * weight
            sumB[bucket] += b * weight
        }

        var bestBucket = -1
        var bestWeight = 0.0
        for (i in 0 until bucketCount) {
            if (weights[i] > bestWeight) {
                bestWeight = weights[i]
                bestBucket = i
            }
        }

        if (bestBucket >= 0 && bestWeight > 0.0) {
            val r = (sumR[bestBucket] / bestWeight).roundToInt().coerceIn(0, 255)
            val g = (sumG[bestBucket] / bestWeight).roundToInt().coerceIn(0, 255)
            val b = (sumB[bestBucket] / bestWeight).roundToInt().coerceIn(0, 255)
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        if (fallbackCount > 0L) {
            val r = (fallbackR / fallbackCount).toInt().coerceIn(0, 255)
            val g = (fallbackG / fallbackCount).toInt().coerceIn(0, 255)
            val b = (fallbackB / fallbackCount).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        return null
    }
}
