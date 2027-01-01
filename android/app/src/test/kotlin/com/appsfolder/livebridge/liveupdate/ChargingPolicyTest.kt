package com.appsfolder.livebridge.liveupdate

import android.os.BatteryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargingPolicyTest {

    @Test
    fun classifiesSamsungChargeTypesAndWattageTiers() {
        val normal = ChargingPolicy.classifyTier(
            plugged = BatteryManager.BATTERY_PLUGGED_AC,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            levelPercent = 45,
            samsungChargerType = 0,
            samsungOnline = 3,
            liveWatts = 8.0
        )
        assertEquals(ChargingSpeedTier.NORMAL, normal)
        assertFalse(normal.isSuperFast)
        assertFalse(normal.isBlueCharging)
        assertFalse(normal.usesDoubleBolt)

        val fast = ChargingPolicy.classifyTier(
            plugged = BatteryManager.BATTERY_PLUGGED_AC,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            levelPercent = 45,
            samsungChargerType = 1,
            samsungOnline = 6,
            hvCharger = true
        )
        assertEquals(ChargingSpeedTier.FAST, fast)
        assertFalse(fast.isSuperFast)
        assertTrue(fast.isBlueCharging)
        assertFalse(fast.usesDoubleBolt)

        val superFast = ChargingPolicy.classifyTier(
            plugged = BatteryManager.BATTERY_PLUGGED_AC,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            levelPercent = 45,
            samsungChargerType = 3,
            samsungOnline = 7
        )
        assertEquals(ChargingSpeedTier.SUPER_FAST, superFast)
        assertTrue(superFast.isSuperFast)
        assertTrue(superFast.isBlueCharging)
        assertFalse(superFast.usesDoubleBolt)

        val superFast2 = ChargingPolicy.classifyTier(
            plugged = BatteryManager.BATTERY_PLUGGED_AC,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            levelPercent = 30,
            samsungChargerType = 4,
            maxWatts = 45.0
        )
        assertEquals(ChargingSpeedTier.SUPER_FAST_2, superFast2)
        assertTrue(superFast2.isSuperFast)
        assertTrue(superFast2.isBlueCharging)
        assertTrue(superFast2.usesDoubleBolt)

        val wireless = ChargingPolicy.classifyTier(
            plugged = BatteryManager.BATTERY_PLUGGED_WIRELESS,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            levelPercent = 60,
            samsungChargerType = 0
        )
        assertEquals(ChargingSpeedTier.WIRELESS, wireless)
        assertFalse(wireless.isBlueCharging)
        assertFalse(wireless.usesDoubleBolt)
        assertTrue(wireless.isWireless)

        val fastWireless = ChargingPolicy.classifyTier(
            plugged = BatteryManager.BATTERY_PLUGGED_WIRELESS,
            status = BatteryManager.BATTERY_STATUS_CHARGING,
            levelPercent = 60,
            samsungChargerType = 2
        )
        assertEquals(ChargingSpeedTier.FAST_WIRELESS, fastWireless)
        assertFalse(fastWireless.isSuperFast)
        assertTrue(fastWireless.isBlueCharging)
        assertFalse(fastWireless.usesDoubleBolt)
        assertTrue(fastWireless.isWireless)

        val charged = ChargingPolicy.classifyTier(
            plugged = BatteryManager.BATTERY_PLUGGED_AC,
            status = BatteryManager.BATTERY_STATUS_FULL,
            levelPercent = 100
        )
        assertEquals(ChargingSpeedTier.CHARGED, charged)
        assertFalse(charged.isBlueCharging)
        assertFalse(charged.usesDoubleBolt)
    }

    @Test
    fun formatsCompactTimeRemainingAndPercentageFallback() {
        val normal43m = ChargingSnapshot(
            isCharging = true,
            isFull = false,
            levelPercent = 58,
            plugged = BatteryManager.BATTERY_PLUGGED_AC,
            tier = ChargingSpeedTier.FAST,
            timeRemainingMs = 43L * 60_000L,
            watts = 15.0,
            temperatureC = 33.4
        )
        assertEquals("≈ 43m", ChargingPolicy.formatChipText(normal43m))
        assertEquals("Fast charging", ChargingPolicy.formatTitle(normal43m.tier))
        assertEquals("58% · ≈ 43m until full · 15W · 33°C", ChargingPolicy.formatSubtitle(normal43m))

        val superFast31m = normal43m.copy(
            tier = ChargingSpeedTier.SUPER_FAST_2,
            timeRemainingMs = 31L * 60_000L,
            watts = 42.6
        )
        assertEquals("≈ 31m", ChargingPolicy.formatChipText(superFast31m))
        assertEquals("Super fast charging 2.0", ChargingPolicy.formatTitle(superFast31m.tier))

        val longEta = normal43m.copy(timeRemainingMs = 72L * 60_000L)
        assertEquals("≈ 1h 12m", ChargingPolicy.formatChipText(longEta))

        val unknownEta = normal43m.copy(timeRemainingMs = null)
        assertEquals("58%", ChargingPolicy.formatChipText(unknownEta))

        val full = normal43m.copy(isFull = true, levelPercent = 100, tier = ChargingSpeedTier.CHARGED)
        assertEquals("100%", ChargingPolicy.formatChipText(full))
    }
}
