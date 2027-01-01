package com.appsfolder.livebridge.liveupdate

import java.util.Locale

internal data class BudsSplitBattery(
    val left: Int?,
    val right: Int?,
    val cradle: Int?
) {
    fun effectiveMinPercent(): Int? = listOfNotNull(left, right).minOrNull()
}

internal data class SamsungWidgetDeviceBattery(
    val macSuffix: String,
    val name: String,
    val combined: Int? = null,
    val left: Int? = null,
    val right: Int? = null,
    val cradle: Int? = null,
    val charging: Boolean = false
)

internal data class AccessoryBatteryMatch(
    val percent: Int,
    val deviceName: String?,
    val isLowBattery: Boolean,
    val shortText: String
)

/**
 * Detects Bluetooth / connected-accessory battery notifications (e.g. Samsung HFP low battery
 * "10% battery power remaining for Francesco's Buds4 Pro Bluetooth device", Galaxy Buds, Watch)
 * so they can be shown as clean External Device Now Bar status chips instead of download progress.
 */
internal object AccessoryBatteryPolicy {

    private val percentPattern = Regex("(?<!\\d)(\\d{1,3})\\s*%")

    private val bluetoothForDevicePattern = Regex(
        "\\bfor\\s+(.+?)\\s+bluetooth\\s+device\\b",
        RegexOption.IGNORE_CASE
    )

    private val italianForDevicePattern = Regex(
        "\\b(?:per|di)\\s+(.+?)\\s+(?:dispositivo\\s+)?bluetooth\\b",
        RegexOption.IGNORE_CASE
    )

    private val lowBatteryPattern = Regex(
        "\\b(?:low|critical|scaric[ao]|bassa|quasi\\s+scaric[ao])\\b",
        RegexOption.IGNORE_CASE
    )

    private val accessoryKeywordPattern = Regex(
        "\\b(?:bluetooth|buds\\w*|earbuds|airpods|headset|headphones|watch\\w*|wearable|s\\s*pen|stylus|controller|ring|band|keyboard|mouse|speaker|auricolar\\w*|cuffi\\w*|orologio)\\b",
        RegexOption.IGNORE_CASE
    )

    private val genericBatteryTitlePattern = Regex(
        "^(?:battery(?:\\s+power)?(?:\\s+low)?|low\\s+battery|batteria(?:\\s+scarica)?|bluetooth(?:\\s+battery)?)$",
        RegexOption.IGNORE_CASE
    )

    fun detect(
        packageName: String,
        channelId: String?,
        title: String,
        text: String
    ): AccessoryBatteryMatch? {
        val pkgLower = packageName.trim().lowercase(Locale.ROOT)
        val channelLower = channelId?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val combined = "$title $text".trim()
        if (combined.isBlank()) {
            return null
        }
        if (TransferProgressPolicy.isActiveTransferOrUpdateContext(combined)) {
            return null
        }

        val isBluetoothBatterySource = pkgLower == "com.android.bluetooth" ||
            channelLower.contains("hfp_notification") ||
            channelLower.contains("bluetooth_battery")
        val hasBatterySignal = TransferProgressPolicy.isBatteryStatusNotification(title, text)
        val hasAccessorySignal = isBluetoothBatterySource || accessoryKeywordPattern.containsMatchIn(combined)
        if (!hasBatterySignal || !hasAccessorySignal) {
            return null
        }

        val percent = percentPattern.find(combined)
            ?.groupValues
            ?.getOrNull(1)
            ?.toIntOrNull()
            ?.takeIf { it in 0..100 }
            ?: return null

        val rawDeviceName = extractDeviceName(title, text)
        val compactDevice = rawDeviceName?.let(::compactDeviceLabel)
        val isLow = percent <= 20 || lowBatteryPattern.containsMatchIn(combined)
        val shortText = when {
            !compactDevice.isNullOrBlank() -> "$compactDevice $percent%"
            else -> "$percent%"
        }

        return AccessoryBatteryMatch(
            percent = percent,
            deviceName = rawDeviceName,
            isLowBattery = isLow,
            shortText = shortText
        )
    }

    private fun extractDeviceName(title: String, text: String): String? {
        bluetoothForDevicePattern.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            return it.replace(Regex("\\s+"), " ")
        }
        italianForDevicePattern.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            return it.replace(Regex("\\s+"), " ")
        }
        val cleanTitle = title.trim().replace(Regex("\\s+"), " ")
        if (cleanTitle.isNotEmpty() && !genericBatteryTitlePattern.matches(cleanTitle)) {
            return cleanTitle
        }
        return null
    }

    private fun compactDeviceLabel(raw: String): String {
        // Strip leading possessive like "Francesco's Buds4 Pro" -> "Buds4 Pro"
        val withoutPossessive = raw.replace(Regex("^[^\\s]+'s\\s+", RegexOption.IGNORE_CASE), "").trim()
        val withoutGalaxy = withoutPossessive.replace(Regex("^galaxy\\s+", RegexOption.IGNORE_CASE), "").trim()
        val candidate = withoutGalaxy.ifBlank { withoutPossessive }.ifBlank { raw }
        return if (candidate.length <= 12) candidate else candidate.take(12).trimEnd()
    }

    fun formatBudsBatteryDisplay(
        compactName: String,
        split: BudsSplitBattery
    ): Pair<String, String> {
        val l = split.left
        val r = split.right
        val c = split.cradle
        val casePart = if (c != null) " · Case $c%" else ""
        return when {
            l != null && r != null -> {
                "L $l% · R $r%" to "Left $l% · Right $r%$casePart"
            }
            l != null -> {
                "L $l%" to "Left $l%$casePart"
            }
            r != null -> {
                "R $r%" to "Right $r%$casePart"
            }
            else -> compactName to "Connected"
        }
    }

    private val widgetDevicePattern = Regex(
        "DeviceInfo\\{mID='[^']*([0-9A-Fa-f]{2}:[0-9A-Fa-f]{2})\\d*',\\s*mDeviceName='(.*?)',\\s*mDeviceType\\s*=\\s*(\\d+),\\s*mBatteryLevel\\s*=\\s*(\\d+),\\s*mIsCharging\\s*=\\s*(true|false)"
    )

    /**
     * Parses Samsung BatteryWidget logcat lines (taking the latest snapshot per MAC suffix),
     * supporting apostrophes in names (e.g. "Francesco's Watch7") and Samsung device types:
     * 1 = Watch, 2 = Buds together, 9 = Buds case, 10 = Buds left, 11 = Buds right.
     */
    fun parseSamsungBatteryWidgetLog(lines: List<String>): Map<String, SamsungWidgetDeviceBattery> {
        // Prefer the last full deviceInfoList line if present so stale disconnected buds don't linger.
        val targetLines = lines.lastOrNull { it.contains("deviceInfoList:") }
            ?.let { listOf(it) }
            ?: lines

        val map = linkedMapOf<String, SamsungWidgetDeviceBattery>()
        for (line in targetLines) {
            for (m in widgetDevicePattern.findAll(line)) {
                val suffix = m.groupValues[1].uppercase(Locale.ROOT)
                val name = m.groupValues[2].trim()
                val deviceType = m.groupValues[3].toIntOrNull() ?: 0
                val level = m.groupValues[4].toIntOrNull() ?: -1
                val charging = m.groupValues[5] == "true"
                if (deviceType == 0 || level !in 0..100 || name.isBlank() || name == "null") continue

                val prev = map[suffix] ?: SamsungWidgetDeviceBattery(macSuffix = suffix, name = name)
                map[suffix] = when (deviceType) {
                    10 -> prev.copy(name = name, left = level, charging = prev.charging || charging)
                    11 -> prev.copy(name = name, right = level, charging = prev.charging || charging)
                    9 -> prev.copy(name = name, cradle = level)
                    else -> prev.copy(name = name, combined = level, charging = prev.charging || charging)
                }
            }
        }
        return map
    }

    enum class AccessoryCategory {
        BUDS,
        WATCH,
        OTHER
    }

    fun classifyCategory(deviceName: String): AccessoryCategory {
        val lower = deviceName.lowercase(Locale.ROOT)
        if (
            lower.contains("buds") ||
            lower.contains("earbud") ||
            lower.contains("airpod") ||
            lower.contains("auricolar")
        ) {
            return AccessoryCategory.BUDS
        }
        if (
            lower.contains("watch") ||
            lower.contains("orologio") ||
            lower.contains("gear s") ||
            lower.contains("galaxy fit") ||
            lower.contains("mi band") ||
            lower.contains("smartband") ||
            lower.contains("wear os")
        ) {
            return AccessoryCategory.WATCH
        }
        return AccessoryCategory.OTHER
    }
}
