package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppAccentColorPolicyTest {

    @Test
    fun `parses and formats hex colors cleanly`() {
        assertEquals(0xFFFF6B00.toInt(), AppAccentColorPolicy.parseHexColor("#FF6B00"))
        assertEquals(0xFFFF6B00.toInt(), AppAccentColorPolicy.parseHexColor("ff6b00"))
        assertEquals(0xFFFF6B00.toInt(), AppAccentColorPolicy.parseHexColor("#80FF6B00"))
        assertNull(AppAccentColorPolicy.parseHexColor("#12345"))
        assertNull(AppAccentColorPolicy.parseHexColor("not-a-color"))

        assertEquals("#387AFF", AppAccentColorPolicy.formatHexRgb(AppAccentColorPolicy.DEFAULT_ACCENT_COLOR_ARGB))
        assertEquals("#00FF88", AppAccentColorPolicy.formatHexRgb(0x4400FF88))
    }

    @Test
    fun `resolves default custom and auto colors with sensible fallbacks`() {
        val defaultResolved = AppAccentColorPolicy.resolveColor(
            mode = AppAccentColorMode.DEFAULT,
            customArgb = 0xFFE8453C.toInt(),
            sourceNotificationColor = 0xFF1FAF38.toInt(),
            extractedAppIconColor = 0xFF8B5CF6.toInt()
        )
        assertEquals(AppAccentColorPolicy.DEFAULT_ACCENT_COLOR_ARGB, defaultResolved)

        val customResolved = AppAccentColorPolicy.resolveColor(
            mode = AppAccentColorMode.CUSTOM,
            customArgb = 0x00E8453C,
            sourceNotificationColor = 0xFF1FAF38.toInt(),
            extractedAppIconColor = 0xFF8B5CF6.toInt()
        )
        assertEquals(0xFFE8453C.toInt(), customResolved)

        val autoPrefersVibrantAppIconColor = AppAccentColorPolicy.resolveColor(
            mode = AppAccentColorMode.AUTO,
            customArgb = null,
            sourceNotificationColor = 0xFF282828.toInt(), // YouTube dark gray source.color
            extractedAppIconColor = 0xFFFF0000.toInt() // YouTube red icon
        )
        assertEquals(0xFFFF0000.toInt(), autoPrefersVibrantAppIconColor)

        val autoFallsBackToVibrantSourceWhenIconMonochrome = AppAccentColorPolicy.resolveColor(
            mode = AppAccentColorMode.AUTO,
            customArgb = null,
            sourceNotificationColor = 0xFF1FAF38.toInt(),
            extractedAppIconColor = 0xFF3A3A3D.toInt()
        )
        assertEquals(0xFF1FAF38.toInt(), autoFallsBackToVibrantSourceWhenIconMonochrome)

        val autoFromIconWhenSourceMissing = AppAccentColorPolicy.resolveColor(
            mode = AppAccentColorMode.AUTO,
            customArgb = null,
            sourceNotificationColor = 0,
            extractedAppIconColor = 0xFF8B5CF6.toInt()
        )
        assertEquals(0xFF8B5CF6.toInt(), autoFromIconWhenSourceMissing)

        val autoIgnoresPureWhiteSource = AppAccentColorPolicy.resolveColor(
            mode = AppAccentColorMode.AUTO,
            customArgb = null,
            sourceNotificationColor = 0xFFFFFFFF.toInt(),
            extractedAppIconColor = 0xFFF97316.toInt()
        )
        assertEquals(0xFFF97316.toInt(), autoIgnoresPureWhiteSource)
    }

    @Test
    fun `extracts dominant vibrant color ignoring white black and transparent pixels`() {
        val pixels = IntArray(100) { idx ->
            when {
                idx < 40 -> 0x00000000 // transparent
                idx < 65 -> 0xFFFFFFFF.toInt() // white background
                idx < 75 -> 0xFF000000.toInt() // black border
                else -> 0xFF25D366.toInt() // WhatsApp green
            }
        }
        val extracted = AppAccentColorPolicy.extractDominantColorFromPixels(pixels)
        assertNotNull(extracted)
        assertEquals(0xFF25D366.toInt(), extracted)
    }

    @Test
    fun `presentation overrides model normalizes custom color and interactive actions`() {
        val defaultEntry = AppPresentationOverride()
        assertTrue(defaultEntry.isDefault())
        assertTrue(defaultEntry.interactiveActions)
        assertEquals(AppAccentColorMode.DEFAULT, defaultEntry.accentColorMode)
        assertNull(defaultEntry.normalizedAccentColorArgb())

        val customColorEntry = AppPresentationOverride(
            accentColorMode = AppAccentColorMode.CUSTOM,
            accentColorArgb = 0x001FAF38
        )
        assertFalse(customColorEntry.isDefault())
        assertEquals(0xFF1FAF38.toInt(), customColorEntry.normalizedAccentColorArgb())

        val autoColorEntry = AppPresentationOverride(
            accentColorMode = AppAccentColorMode.AUTO,
            accentColorArgb = 0xFF1FAF38.toInt()
        )
        assertFalse(autoColorEntry.isDefault())
        assertNull(autoColorEntry.normalizedAccentColorArgb())

        val nonInteractiveEntry = AppPresentationOverride(interactiveActions = false)
        assertFalse(nonInteractiveEntry.isDefault())

        val state = AppPresentationOverridesState(
            defaultOverride = autoColorEntry,
            packageOverrides = mapOf(
                "com.whatsapp" to customColorEntry,
                "com.example.quiet" to nonInteractiveEntry
            )
        )
        assertEquals(AppAccentColorMode.AUTO, state.resolve("com.unknown.app").accentColorMode)
        assertEquals(0xFF1FAF38.toInt(), state.resolve("com.whatsapp").normalizedAccentColorArgb())
        assertFalse(state.resolve("com.example.quiet").interactiveActions)

        assertEquals(AppAccentColorMode.AUTO, AppAccentColorMode.from("AUTO"))
        assertEquals(AppAccentColorMode.CUSTOM, AppAccentColorMode.from(" custom "))
        assertEquals(AppAccentColorMode.DEFAULT, AppAccentColorMode.from("unknown"))
        assertTrue(AppAccentColorPolicy.isLightColor(0xFFFFF59D.toInt()))
        assertFalse(AppAccentColorPolicy.isLightColor(0xFF387AFF.toInt()))
    }
}
