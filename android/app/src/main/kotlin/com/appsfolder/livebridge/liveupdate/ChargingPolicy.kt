package com.appsfolder.livebridge.liveupdate

import android.os.BatteryManager
import kotlin.math.roundToInt

enum class ChargingSpeedTier {
    NORMAL,
    FAST,
    SUPER_FAST,
    SUPER_FAST_2,
    WIRELESS,
    FAST_WIRELESS,
    CHARGED;

    val isSuperFast: Boolean
        get() = this == SUPER_FAST || this == SUPER_FAST_2

    /** Blue accent for Fast Charging (1 bolt) and Fast Charging 2.0 (2 bolts); green for Normal / Wireless / Charged. */
    val isBlueCharging: Boolean
        get() = this == FAST || this == FAST_WIRELESS || this == SUPER_FAST || this == SUPER_FAST_2

    /** Double lightning bolt device icon reserved for Super Fast Charging 2.0 (45W+). */
    val usesDoubleBolt: Boolean
        get() = this == SUPER_FAST_2

    /** Wireless induction icon for wireless and fast wireless charging. */
    val isWireless: Boolean
        get() = this == WIRELESS || this == FAST_WIRELESS
}

data class ChargingSnapshot(
    val isCharging: Boolean,
    val isFull: Boolean,
    val levelPercent: Int,
    val plugged: Int,
    val tier: ChargingSpeedTier,
    val timeRemainingMs: Long?,
    val watts: Double?,
    val temperatureC: Double?
)

internal object ChargingPolicy {

    /**
     * Classifies charging speed using Samsung ACTION_BATTERY_CHANGED vendor extras:
     * - `charger_type`: 0=normal, 1=fast, 2=fast wireless, 3=super fast (25W), 4=super fast 2.0 (45W)
     * - `online`: 6=AFC fast, 7=super fast PD (25W), 8=super fast 2.0 (45W), 100=fast wireless
     * - `hv_charger`: true on high-voltage fast chargers
     * - plus negotiated USB PD max wattage and live measured wattage.
     */
    fun classifyTier(
        plugged: Int,
        status: Int,
        levelPercent: Int,
        samsungChargerType: Int = -1,
        samsungOnline: Int = -1,
        hvCharger: Boolean = false,
        maxWatts: Double? = null,
        liveWatts: Double? = null
    ): ChargingSpeedTier {
        if (status == BatteryManager.BATTERY_STATUS_FULL || levelPercent >= 100) {
            return ChargingSpeedTier.CHARGED
        }
        val peakWatts = maxOf(maxWatts ?: 0.0, liveWatts ?: 0.0)
        if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS || samsungOnline == 10 || samsungOnline == 100) {
            return if (samsungChargerType == 2 || samsungOnline == 100 || peakWatts >= 10.0) {
                ChargingSpeedTier.FAST_WIRELESS
            } else {
                ChargingSpeedTier.WIRELESS
            }
        }
        return when {
            samsungChargerType == 4 || samsungOnline == 8 || peakWatts >= 35.0 -> ChargingSpeedTier.SUPER_FAST_2
            samsungChargerType == 3 || samsungOnline == 7 || peakWatts >= 20.0 -> ChargingSpeedTier.SUPER_FAST
            samsungChargerType == 1 || samsungOnline == 6 || hvCharger || peakWatts >= 12.0 -> ChargingSpeedTier.FAST
            else -> ChargingSpeedTier.NORMAL
        }
    }

    /**
     * Formats the compact Now Bar status-bar chip text (e.g. `≈ 43m`, `≈ 31m`, `≈ 1h 12m`, or `82%`).
     */
    fun formatChipText(snapshot: ChargingSnapshot): String {
        if (snapshot.isFull) return "100%"
        val remaining = snapshot.timeRemainingMs
        if (remaining != null && remaining > 0L) {
            val totalMinutes = ((remaining + 30_000L) / 60_000L).coerceAtLeast(1L)
            return if (totalMinutes < 60L) {
                "≈ ${totalMinutes}m"
            } else {
                val hours = totalMinutes / 60L
                val minutes = totalMinutes % 60L
                if (minutes == 0L) "≈ ${hours}h" else "≈ ${hours}h ${minutes}m"
            }
        }
        return "${snapshot.levelPercent.coerceIn(0, 100)}%"
    }

    fun formatTitle(tier: ChargingSpeedTier): String = when (tier) {
        ChargingSpeedTier.SUPER_FAST_2 -> "Super fast charging 2.0"
        ChargingSpeedTier.SUPER_FAST -> "Super fast charging"
        ChargingSpeedTier.FAST -> "Fast charging"
        ChargingSpeedTier.FAST_WIRELESS -> "Fast wireless charging"
        ChargingSpeedTier.WIRELESS -> "Wireless charging"
        ChargingSpeedTier.CHARGED -> "Battery charged"
        ChargingSpeedTier.NORMAL -> "Charging"
    }

    fun formatSubtitle(snapshot: ChargingSnapshot): String {
        val parts = mutableListOf<String>()
        parts += "${snapshot.levelPercent.coerceIn(0, 100)}%"
        if (!snapshot.isFull) {
            val remaining = snapshot.timeRemainingMs
            if (remaining != null && remaining > 0L) {
                val chip = formatChipText(snapshot)
                parts += "$chip until full"
            }
            val w = snapshot.watts
            if (w != null && w >= 1.0 && w <= 150.0) {
                parts += "${w.roundToInt()}W"
            }
        }
        val temp = snapshot.temperatureC
        if (temp != null && temp in 10.0..70.0) {
            parts += "${temp.roundToInt()}°C"
        }
        return parts.joinToString(" · ")
    }
}
