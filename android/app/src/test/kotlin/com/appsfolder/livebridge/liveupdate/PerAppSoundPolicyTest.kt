package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerAppSoundPolicyTest {

    @Test
    fun `per-app channel id is deterministic and varies by package, sound, and vibration`() {
        val a1 = PerAppSoundPolicy.channelId("com.whatsapp", "content://sound/1", false)
        val a2 = PerAppSoundPolicy.channelId("COM.WHATSAPP", "content://sound/1", false)
        val b = PerAppSoundPolicy.channelId("com.whatsapp", "content://sound/2", false)
        val c = PerAppSoundPolicy.channelId("com.whatsapp", "content://sound/1", true)
        val d = PerAppSoundPolicy.channelId("org.telegram.messenger", "content://sound/1", false)

        assertTrue(PerAppSoundPolicy.isPerAppChannelId(a1))
        assertEquals(a1, a2)
        assertNotEquals(a1, b)
        assertNotEquals(a1, c)
        assertNotEquals(a1, d)
        assertTrue(a1.startsWith(PerAppSoundPolicy.channelPrefixForPackage("com.whatsapp")))
        assertTrue(b.startsWith(PerAppSoundPolicy.channelPrefixForPackage("com.whatsapp")))
        assertFalse(PerAppSoundPolicy.isPerAppChannelId("livebridge_smart_conversions"))
    }

    @Test
    fun `disabled per-app sound follows global sound and vibration`() {
        val decision = PerAppSoundPolicy.resolve(
            override = AppPresentationOverride(),
            isCallChannel = false,
            perAppSoundEnabled = false,
            globalSoundEnabled = true,
            globalVibrationEnabled = false,
            hasSourceSoundInfo = true,
            sourceIsAudible = true,
            sourceHasVibration = true,
            sourceSoundUri = "content://sound/whatsapp"
        )
        assertFalse(decision.usePerAppChannel)
        assertTrue(decision.audible)
        assertFalse(decision.vibrating)
    }

    @Test
    fun `enabled per-app sound inherits audible source channel sound and keeps silent source channels silent`() {
        val audible = PerAppSoundPolicy.resolve(
            override = AppPresentationOverride(),
            isCallChannel = false,
            perAppSoundEnabled = true,
            globalSoundEnabled = false,
            globalVibrationEnabled = false,
            hasSourceSoundInfo = true,
            sourceIsAudible = true,
            sourceHasVibration = true,
            sourceSoundUri = "content://sound/whatsapp"
        )
        assertTrue(audible.usePerAppChannel)
        assertTrue(audible.audible)
        assertTrue(audible.vibrating)
        assertEquals("content://sound/whatsapp", audible.soundUri)

        val silentSource = PerAppSoundPolicy.resolve(
            override = AppPresentationOverride(),
            isCallChannel = false,
            perAppSoundEnabled = true,
            globalSoundEnabled = true,
            globalVibrationEnabled = false,
            hasSourceSoundInfo = true,
            sourceIsAudible = false,
            sourceHasVibration = false,
            sourceSoundUri = null
        )
        assertFalse(silentSource.usePerAppChannel)
        assertFalse(silentSource.audible)
        assertFalse(silentSource.vibrating)
    }

    @Test
    fun `explicit per-app custom and silent overrides take priority over global settings`() {
        val customOverride = AppPresentationOverride(
            soundMode = AppNotificationSoundMode.CUSTOM,
            soundUri = "content://sound/custom_chime"
        )
        assertFalse(customOverride.isDefault())
        val customDecision = PerAppSoundPolicy.resolve(
            override = customOverride,
            isCallChannel = false,
            perAppSoundEnabled = false,
            globalSoundEnabled = false,
            globalVibrationEnabled = true,
            hasSourceSoundInfo = true,
            sourceIsAudible = false,
            sourceHasVibration = false,
            sourceSoundUri = null
        )
        assertTrue(customDecision.usePerAppChannel)
        assertTrue(customDecision.audible)
        assertTrue(customDecision.vibrating)
        assertEquals("content://sound/custom_chime", customDecision.soundUri)

        val silentOverride = AppPresentationOverride(soundMode = AppNotificationSoundMode.SILENT)
        assertFalse(silentOverride.isDefault())
        assertNull(silentOverride.normalizedSoundUri())
        val silentDecision = PerAppSoundPolicy.resolve(
            override = silentOverride,
            isCallChannel = false,
            perAppSoundEnabled = true,
            globalSoundEnabled = true,
            globalVibrationEnabled = true,
            hasSourceSoundInfo = true,
            sourceIsAudible = true,
            sourceHasVibration = true,
            sourceSoundUri = "content://sound/whatsapp"
        )
        assertFalse(silentDecision.usePerAppChannel)
        assertFalse(silentDecision.audible)
        assertFalse(silentDecision.vibrating)
    }
}
