package com.appsfolder.livebridge.liveupdate

import java.util.Locale
import java.util.zip.CRC32

internal object PerAppSoundPolicy {
    const val CHANNEL_GROUP_ID = "livebridge_per_app_sounds"
    const val CHANNEL_PREFIX = "livebridge_app_"

    data class SoundDecision(
        val usePerAppChannel: Boolean,
        val soundUri: String?,
        val audible: Boolean,
        val vibrating: Boolean
    )

    fun channelPrefixForPackage(packageName: String): String {
        val normalized = packageName.trim().lowercase(Locale.ROOT)
        val sanitized = normalized.replace(Regex("[^a-z0-9]"), "_").take(36)
        val pkgHash = crc32Hex(normalized)
        return "${CHANNEL_PREFIX}${sanitized}_${pkgHash}_"
    }

    fun channelId(packageName: String, soundUri: String?, vibrating: Boolean): String {
        val prefix = channelPrefixForPackage(packageName)
        val configHash = crc32Hex("${soundUri.orEmpty()}|$vibrating")
        return "$prefix$configHash"
    }

    fun isPerAppChannelId(channelId: String?): Boolean {
        return channelId?.trim()?.startsWith(CHANNEL_PREFIX) == true
    }

    fun resolve(
        override: AppPresentationOverride,
        isCallChannel: Boolean,
        perAppSoundEnabled: Boolean,
        globalSoundEnabled: Boolean,
        globalVibrationEnabled: Boolean,
        hasSourceSoundInfo: Boolean,
        sourceIsAudible: Boolean,
        sourceHasVibration: Boolean,
        sourceSoundUri: String?
    ): SoundDecision {
        if (override.soundMode == AppNotificationSoundMode.SILENT) {
            return SoundDecision(
                usePerAppChannel = false,
                soundUri = null,
                audible = false,
                vibrating = false
            )
        }

        val customUri = override.normalizedSoundUri()
        if (override.soundMode == AppNotificationSoundMode.CUSTOM && customUri != null) {
            return SoundDecision(
                usePerAppChannel = true,
                soundUri = customUri,
                audible = true,
                vibrating = globalVibrationEnabled
            )
        }

        if (perAppSoundEnabled && !isCallChannel) {
            if (hasSourceSoundInfo) {
                if (!sourceIsAudible) {
                    return SoundDecision(
                        usePerAppChannel = false,
                        soundUri = null,
                        audible = false,
                        vibrating = globalVibrationEnabled && sourceHasVibration
                    )
                }
                return SoundDecision(
                    usePerAppChannel = true,
                    soundUri = sourceSoundUri?.trim()?.takeIf { it.isNotEmpty() },
                    audible = true,
                    vibrating = globalVibrationEnabled || sourceHasVibration
                )
            }
            if (globalSoundEnabled) {
                return SoundDecision(
                    usePerAppChannel = true,
                    soundUri = null,
                    audible = true,
                    vibrating = globalVibrationEnabled
                )
            }
        }

        return SoundDecision(
            usePerAppChannel = false,
            soundUri = null,
            audible = globalSoundEnabled,
            vibrating = globalVibrationEnabled
        )
    }

    private fun crc32Hex(value: String): String {
        val crc = CRC32()
        crc.update(value.toByteArray(Charsets.UTF_8))
        return String.format(Locale.US, "%08x", crc.value)
    }
}
