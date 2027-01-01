package com.appsfolder.livebridge.liveupdate

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import java.io.IOException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

enum class GalaxyBudsNoiseMode(val wireByte: Byte) {
    OFF(0x00),
    ANC(0x01),
    AMBIENT(0x02),
    ADAPTIVE(0x03);

    val isAncActive: Boolean
        get() = this == ANC || this == ADAPTIVE

    companion object {
        fun fromWireByte(value: Byte): GalaxyBudsNoiseMode? =
            entries.firstOrNull { it.wireByte == value }

        fun fromId(raw: String?): GalaxyBudsNoiseMode = when (raw?.uppercase(Locale.ROOT)) {
            "ANC" -> ANC
            "AMBIENT" -> AMBIENT
            "ADAPTIVE" -> ADAPTIVE
            else -> OFF
        }
    }
}

internal data class GalaxyBudsSppStatus(
    val leftPercent: Int?,
    val rightPercent: Int?,
    val casePercent: Int?,
    val noiseMode: GalaxyBudsNoiseMode?,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Pure-Kotlin encoder/decoder for Samsung Galaxy Buds RFCOMM SPP packets
 * (matching the GalaxyBudsClient wire format: SOM=0xFD, 2-byte LE header, MsgId, Payload,
 * 2-byte LE CRC16-CCITT(0x1021, init=0), EOM=0xDD).
 */
internal object GalaxyBudsSppProtocol {
    const val SOM: Byte = 0xFD.toByte()
    const val EOM: Byte = 0xDD.toByte()
    const val MSG_ID_STATUS_UPDATED: Byte = 0x60        // 96
    const val MSG_ID_EXTENDED_STATUS_UPDATED: Byte = 0x61 // 97
    const val MSG_ID_NOISE_CONTROLS_UPDATE: Byte = 0x77 // 119
    const val MSG_ID_NOISE_CONTROLS: Byte = 0x78        // 120

    private val crc16Table: IntArray = IntArray(256) { index ->
        var crc = index shl 8
        repeat(8) {
            crc = if ((crc and 0x8000) != 0) {
                ((crc shl 1) xor 0x1021) and 0xFFFF
            } else {
                (crc shl 1) and 0xFFFF
            }
        }
        crc
    }

    fun crc16Ccitt(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var crc = 0
        for (i in offset until (offset + length)) {
            val b = data[i].toInt() and 0xFF
            val tableIndex = ((crc ushr 8) xor b) and 0xFF
            crc = (crc16Table[tableIndex] xor ((crc shl 8) and 0xFFFF)) and 0xFFFF
        }
        return crc
    }

    /**
     * Encodes a modern Samsung Galaxy Buds SPP Request packet for `MsgIds.NOISE_CONTROLS` (0x78):
     * `[0xFD, 0x04, 0x00, 0x78, modeByte, crcLo, crcHi, 0xDD]`.
     */
    fun encodeNoiseControlPacket(mode: GalaxyBudsNoiseMode): ByteArray {
        val msgId = MSG_ID_NOISE_CONTROLS
        val payloadByte = mode.wireByte
        val crcInput = byteArrayOf(msgId, payloadByte)
        val crc = crc16Ccitt(crcInput)
        val crcLo = (crc and 0xFF).toByte()
        val crcHi = ((crc ushr 8) and 0xFF).toByte()
        val size = 1 + 1 + 2 // msgId + payload(1) + crc(2) = 4
        return byteArrayOf(
            SOM,
            (size and 0xFF).toByte(),
            ((size ushr 8) and 0xFF).toByte(),
            msgId,
            payloadByte,
            crcLo,
            crcHi,
            EOM
        )
    }

    private inline fun forEachValidFrame(
        buffer: ByteArray,
        length: Int,
        onFrame: (msgId: Byte, payloadOffset: Int, payloadSize: Int) -> Unit
    ) {
        var i = 0
        while (i + 6 < length) {
            if (buffer[i] != SOM) {
                i++
                continue
            }
            val headerLo = buffer[i + 1].toInt() and 0xFF
            val headerHi = buffer[i + 2].toInt() and 0xFF
            val header = headerLo or (headerHi shl 8)
            val size = header and 0x03FF
            val totalLen = 1 + 2 + size + 1
            if (size >= 3 && i + totalLen <= length && buffer[i + totalLen - 1] == EOM) {
                val msgId = buffer[i + 3]
                val payloadSize = size - 3
                val crcData = ByteArray(size)
                crcData[0] = msgId
                for (p in 0 until payloadSize) {
                    crcData[p + 1] = buffer[i + 4 + p]
                }
                val crc1 = buffer[i + 4 + payloadSize]
                val crc2 = buffer[i + 5 + payloadSize]
                crcData[size - 2] = crc2
                crcData[size - 1] = crc1
                if (crc16Ccitt(crcData) == 0) {
                    onFrame(msgId, i + 4, payloadSize)
                }
                i += totalLen
            } else {
                i++
            }
        }
    }

    /**
     * Scans a raw SPP receive buffer for a valid `NOISE_CONTROLS_UPDATE` (0x77) or
     * `NOISE_CONTROLS` (0x78) frame and extracts the reported [GalaxyBudsNoiseMode].
     */
    fun tryParseNoiseControlUpdate(buffer: ByteArray, length: Int = buffer.size): GalaxyBudsNoiseMode? {
        var found: GalaxyBudsNoiseMode? = null
        forEachValidFrame(buffer, length) { msgId, payloadOffset, payloadSize ->
            if ((msgId == MSG_ID_NOISE_CONTROLS_UPDATE || msgId == MSG_ID_NOISE_CONTROLS) && payloadSize >= 1) {
                GalaxyBudsNoiseMode.fromWireByte(buffer[payloadOffset])?.let { found = it }
            }
        }
        return found
    }

    /**
     * Parses `EXTENDED_STATUS_UPDATED` (0x61) or `STATUS_UPDATED` (0x60) frames for individual
     * Left %, Right %, Case % batteries and live NoiseControlMode (Buds Pro / Buds2 / Buds3 / Buds4 series).
     */
    fun tryParseStatusUpdate(buffer: ByteArray, length: Int = buffer.size): GalaxyBudsSppStatus? {
        var best: GalaxyBudsSppStatus? = null
        forEachValidFrame(buffer, length) { msgId, payloadOffset, payloadSize ->
            if (msgId == MSG_ID_EXTENDED_STATUS_UPDATED && payloadSize >= 13) {
                val placement = buffer[payloadOffset + 6].toInt() and 0xFF
                val placementL = (placement ushr 4) and 0x0F
                val placementR = placement and 0x0F
                val rawL = buffer[payloadOffset + 2].toInt() and 0xFF
                val rawR = buffer[payloadOffset + 3].toInt() and 0xFF
                val rawCase = buffer[payloadOffset + 7].toInt() and 0xFF
                val left = if (placementL != 0 && rawL in 1..100) rawL else null
                val right = if (placementR != 0 && rawR in 1..100) rawR else null
                val cradle = if (rawCase in 1..100) rawCase else null
                val noiseMode = GalaxyBudsNoiseMode.fromWireByte(buffer[payloadOffset + 12])
                if (left != null || right != null || noiseMode != null) {
                    best = GalaxyBudsSppStatus(left, right, cradle, noiseMode)
                }
            } else if (msgId == MSG_ID_STATUS_UPDATED && payloadSize >= 8 && best == null) {
                val placement = buffer[payloadOffset + 5].toInt() and 0xFF
                val placementL = (placement ushr 4) and 0x0F
                val placementR = placement and 0x0F
                val rawL = buffer[payloadOffset + 1].toInt() and 0xFF
                val rawR = buffer[payloadOffset + 2].toInt() and 0xFF
                val rawCase = buffer[payloadOffset + 6].toInt() and 0xFF
                val left = if (placementL != 0 && rawL in 1..100) rawL else null
                val right = if (placementR != 0 && rawR in 1..100) rawR else null
                val cradle = if (rawCase in 1..100) rawCase else null
                if (left != null || right != null) {
                    best = GalaxyBudsSppStatus(left, right, cradle, null)
                }
            }
        }
        return best
    }
}

/**
 * Sends real ANC / Off control commands and reads live Left/Right/Case battery + ANC state from
 * paired Samsung Galaxy Buds over Bluetooth RFCOMM SPP without holding the socket open.
 */
object GalaxyBudsAncController {

    private const val TAG = "GalaxyBudsAnc"
    private const val STATUS_POLL_MIN_INTERVAL_MS = 60_000L
    private const val STATUS_CACHE_MAX_AGE_MS = 3 * 60_000L
    private const val USER_COMMAND_GRACE_MS = 10_000L

    // Ordered from newest Galaxy Buds (Buds2/Pro/FE/3/3 Pro/4/4 Pro) to legacy models.
    private val SPP_UUIDS = listOf(
        UUID.fromString("2e73a4ad-332d-41fc-90e2-16bef06523f2"), // SppNew (Buds2/Pro/FE/3/3 Pro/4)
        UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"), // SppStandard (Buds Live/Pro/+)
        UUID.fromString("00001102-0000-1000-8000-00805f9b34fd")  // SppLegacy
    )

    private val sppExecutor = Executors.newSingleThreadExecutor()
    private val cachedModes = ConcurrentHashMap<String, GalaxyBudsNoiseMode>()
    private val cachedStatuses = ConcurrentHashMap<String, GalaxyBudsSppStatus>()
    private val lastPollAttemptAt = ConcurrentHashMap<String, Long>()
    private val lastUserCommandAt = ConcurrentHashMap<String, Long>()

    fun isGalaxyBudsName(deviceName: String): Boolean {
        val lower = deviceName.lowercase(Locale.ROOT)
        return lower.contains("buds")
    }

    fun getMode(deviceAddress: String): GalaxyBudsNoiseMode =
        cachedModes[deviceAddress.uppercase(Locale.ROOT)] ?: GalaxyBudsNoiseMode.OFF

    internal fun getCachedStatus(deviceAddress: String): GalaxyBudsSppStatus? {
        val key = deviceAddress.uppercase(Locale.ROOT)
        val status = cachedStatuses[key] ?: return null
        return if (System.currentTimeMillis() - status.updatedAtMs <= STATUS_CACHE_MAX_AGE_MS) {
            status
        } else {
            null
        }
    }

    fun clearDevice(deviceAddress: String) {
        val key = deviceAddress.uppercase(Locale.ROOT)
        cachedModes.remove(key)
        cachedStatuses.remove(key)
        lastPollAttemptAt.remove(key)
        lastUserCommandAt.remove(key)
    }

    fun maybePollStatusAsync(
        context: Context,
        deviceAddress: String,
        onUpdated: () -> Unit
    ) {
        val key = deviceAddress.uppercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        val last = lastPollAttemptAt[key] ?: 0L
        if (now - last < STATUS_POLL_MIN_INTERVAL_MS) return
        lastPollAttemptAt[key] = now

        val appCtx = context.applicationContext
        sppExecutor.execute {
            val status = peekStatusOverRfcomm(appCtx, deviceAddress)
            if (status != null) {
                cachedStatuses[key] = status
                val lastCmd = lastUserCommandAt[key] ?: 0L
                if (System.currentTimeMillis() - lastCmd > USER_COMMAND_GRACE_MS) {
                    status.noiseMode?.let { cachedModes[key] = it }
                }
                onUpdated()
            }
        }
    }

    fun setModeAsync(
        context: Context,
        deviceAddress: String,
        targetMode: GalaxyBudsNoiseMode,
        onStateChanged: () -> Unit
    ) {
        val key = deviceAddress.uppercase(Locale.ROOT)
        lastUserCommandAt[key] = System.currentTimeMillis()
        cachedModes[key] = targetMode
        onStateChanged()

        val appCtx = context.applicationContext
        sppExecutor.execute {
            val result = sendModeOverRfcomm(appCtx, deviceAddress, targetMode)
            var changed = false
            result.status?.let { st ->
                cachedStatuses[key] = st
                changed = true
            }
            // Only an explicit post-command NOISE_CONTROLS_UPDATE ack may override the requested
            // mode — never fall back to the pre-command EXTENDED_STATUS_UPDATED burst.
            val confirmed = result.confirmedMode
            if (confirmed != null && confirmed != cachedModes[key]) {
                cachedModes[key] = confirmed
                changed = true
            }
            if (changed) {
                onStateChanged()
            }
        }
    }

    private data class RfcommResult(
        val sent: Boolean,
        val confirmedMode: GalaxyBudsNoiseMode? = null,
        val status: GalaxyBudsSppStatus? = null
    )

    @SuppressLint("MissingPermission")
    private fun peekStatusOverRfcomm(context: Context, deviceAddress: String): GalaxyBudsSppStatus? {
        if (!AccessoryBatteryLiveMonitor.hasBluetoothConnectPermission(context)) return null
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return null
        val adapter = bm.adapter ?: return null
        if (!adapter.isEnabled) return null
        val device = runCatching { adapter.getRemoteDevice(deviceAddress) }.getOrNull() ?: return null

        for (uuid in SPP_UUIDS) {
            val res = runRfcommExchange(device, uuid, packetToSend = null, readTimeoutMs = 450L)
            if (res.status != null) {
                Log.d(TAG, "Polled Buds SPP status via $uuid: L=${res.status.leftPercent} R=${res.status.rightPercent} C=${res.status.casePercent} mode=${res.status.noiseMode}")
                return res.status
            }
            if (res.sent) break
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun sendModeOverRfcomm(
        context: Context,
        deviceAddress: String,
        targetMode: GalaxyBudsNoiseMode
    ): RfcommResult {
        if (!AccessoryBatteryLiveMonitor.hasBluetoothConnectPermission(context)) {
            Log.w(TAG, "BLUETOOTH_CONNECT not granted; skipping Buds SPP write")
            return RfcommResult(sent = false)
        }
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return RfcommResult(sent = false)
        val adapter = bm.adapter ?: return RfcommResult(sent = false)
        if (!adapter.isEnabled) return RfcommResult(sent = false)

        val device = runCatching { adapter.getRemoteDevice(deviceAddress) }.getOrNull() ?: return RfcommResult(sent = false)
        val packet = GalaxyBudsSppProtocol.encodeNoiseControlPacket(targetMode)

        for (uuid in SPP_UUIDS) {
            val result = runRfcommExchange(device, uuid, packetToSend = packet, readTimeoutMs = 520L)
            if (result.sent) {
                Log.d(TAG, "Sent Galaxy Buds mode=$targetMode via UUID=$uuid (confirmed=${result.confirmedMode})")
                return result
            }
        }
        Log.w(TAG, "Unable to open RFCOMM SPP channel to $deviceAddress for mode=$targetMode")
        return RfcommResult(sent = false)
    }

    @SuppressLint("MissingPermission")
    private fun runRfcommExchange(
        device: BluetoothDevice,
        uuid: UUID,
        packetToSend: ByteArray?,
        readTimeoutMs: Long
    ): RfcommResult {
        val socketFactories: List<() -> BluetoothSocket> = listOf(
            { device.createInsecureRfcommSocketToServiceRecord(uuid) },
            { device.createRfcommSocketToServiceRecord(uuid) }
        )
        for (factory in socketFactories) {
            var socket: BluetoothSocket? = null
            try {
                socket = factory()
                socket.connect()
                val input = socket.inputStream
                var status: GalaxyBudsSppStatus? = null

                if (packetToSend != null) {
                    // Wait briefly and drain any pre-command handshake / EXTENDED_STATUS_UPDATED
                    // burst so we do not mistake pre-command state for a post-command ack.
                    Thread.sleep(80L)
                    val preBuf = ByteArray(1024)
                    var preRead = 0
                    while (input.available() > 0 && preRead < preBuf.size) {
                        val n = input.read(preBuf, preRead, minOf(input.available(), preBuf.size - preRead))
                        if (n <= 0) break
                        preRead += n
                    }
                    if (preRead > 0) {
                        status = GalaxyBudsSppProtocol.tryParseStatusUpdate(preBuf, preRead)
                    }

                    val out = socket.outputStream
                    out.write(packetToSend)
                    out.flush()
                }

                var confirmed: GalaxyBudsNoiseMode? = null
                val deadline = System.currentTimeMillis() + readTimeoutMs
                val accumulator = ByteArray(1024)
                var totalRead = 0
                while (System.currentTimeMillis() < deadline && totalRead < accumulator.size) {
                    val avail = input.available()
                    if (avail > 0) {
                        val read = input.read(accumulator, totalRead, minOf(avail, accumulator.size - totalRead))
                        if (read > 0) {
                            totalRead += read
                            if (packetToSend == null && status == null) {
                                status = GalaxyBudsSppProtocol.tryParseStatusUpdate(accumulator, totalRead)
                            }
                            if (confirmed == null) {
                                confirmed = GalaxyBudsSppProtocol.tryParseNoiseControlUpdate(accumulator, totalRead)
                            }
                            if (packetToSend == null && status != null) break
                            if (packetToSend != null && confirmed != null) break
                        }
                    } else {
                        Thread.sleep(30L)
                    }
                }
                return RfcommResult(sent = true, confirmedMode = confirmed, status = status)
            } catch (e: IOException) {
                Log.d(TAG, "RFCOMM attempt failed for $uuid: ${e.message}")
            } catch (_: SecurityException) {
                return RfcommResult(sent = false)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return RfcommResult(sent = true)
            } finally {
                runCatching { socket?.close() }
            }
        }
        return RfcommResult(sent = false)
    }
}
