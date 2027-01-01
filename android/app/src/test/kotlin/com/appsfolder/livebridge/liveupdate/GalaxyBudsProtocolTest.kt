package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalaxyBudsProtocolTest {

    @Test
    fun encodesAndVerifiesNoiseControlSppPackets() {
        val offPacket = GalaxyBudsSppProtocol.encodeNoiseControlPacket(GalaxyBudsNoiseMode.OFF)
        assertEquals(8, offPacket.size)
        assertEquals(GalaxyBudsSppProtocol.SOM, offPacket[0])
        assertEquals(0x04.toByte(), offPacket[1])
        assertEquals(0x00.toByte(), offPacket[2])
        assertEquals(0x78.toByte(), offPacket[3])
        assertEquals(0x00.toByte(), offPacket[4])
        assertEquals(GalaxyBudsSppProtocol.EOM, offPacket[7])

        // GalaxyBudsClient verification rule: crc16_ccitt([msgId, payload, crcHi, crcLo]) == 0
        val offCheck = byteArrayOf(offPacket[3], offPacket[4], offPacket[6], offPacket[5])
        assertEquals(0, GalaxyBudsSppProtocol.crc16Ccitt(offCheck))

        val ancPacket = GalaxyBudsSppProtocol.encodeNoiseControlPacket(GalaxyBudsNoiseMode.ANC)
        assertEquals(8, ancPacket.size)
        assertEquals(0x78.toByte(), ancPacket[3])
        assertEquals(0x01.toByte(), ancPacket[4])
        val ancCheck = byteArrayOf(ancPacket[3], ancPacket[4], ancPacket[6], ancPacket[5])
        assertEquals(0, GalaxyBudsSppProtocol.crc16Ccitt(ancCheck))
    }

    @Test
    fun parsesIncomingNoiseControlUpdateFrames() {
        // Construct a valid NOISE_CONTROLS_UPDATE (0x77) response frame for ANC (0x01)
        val crc = GalaxyBudsSppProtocol.crc16Ccitt(byteArrayOf(0x77, 0x01))
        val updateFrame = byteArrayOf(
            0xFD.toByte(),
            0x04,
            0x10, // Response flag bit (0x1000) | size=4
            0x77,
            0x01,
            (crc and 0xFF).toByte(),
            ((crc ushr 8) and 0xFF).toByte(),
            0xDD.toByte()
        )
        assertEquals(GalaxyBudsNoiseMode.ANC, GalaxyBudsSppProtocol.tryParseNoiseControlUpdate(updateFrame))

        // Verify OFF parsing as well
        val offPacket = GalaxyBudsSppProtocol.encodeNoiseControlPacket(GalaxyBudsNoiseMode.OFF)
        assertEquals(GalaxyBudsNoiseMode.OFF, GalaxyBudsSppProtocol.tryParseNoiseControlUpdate(offPacket))
    }

    @Test
    fun parsesExtendedStatusBatteryAndNoiseMode() {
        // Construct a valid EXTENDED_STATUS_UPDATED (0x61) packet:
        // rev=12, earType=0, L=90%, R=95%, coupled=1, main=0, placement=0x11 (both wearing),
        // case=84%, adj=0, eq=0, touch=0, opt=0, noiseControlMode=1 (ANC)
        val payload = byteArrayOf(12, 0, 90, 95, 1, 0, 0x11, 84, 0, 0, 0, 0, 1)
        val crcInput = ByteArray(1 + payload.size).apply {
            this[0] = GalaxyBudsSppProtocol.MSG_ID_EXTENDED_STATUS_UPDATED
            payload.copyInto(this, 1)
        }
        val crc = GalaxyBudsSppProtocol.crc16Ccitt(crcInput)
        val size = 1 + payload.size + 2
        val frame = ByteArray(1 + 2 + size + 1).apply {
            this[0] = GalaxyBudsSppProtocol.SOM
            this[1] = (size and 0xFF).toByte()
            this[2] = (((size ushr 8) and 0xFF) or 0x10).toByte()
            this[3] = GalaxyBudsSppProtocol.MSG_ID_EXTENDED_STATUS_UPDATED
            payload.copyInto(this, 4)
            this[4 + payload.size] = (crc and 0xFF).toByte()
            this[5 + payload.size] = ((crc ushr 8) and 0xFF).toByte()
            this[6 + payload.size] = GalaxyBudsSppProtocol.EOM
        }

        val parsed = GalaxyBudsSppProtocol.tryParseStatusUpdate(frame)
        assertEquals(90, parsed?.leftPercent)
        assertEquals(95, parsed?.rightPercent)
        assertEquals(84, parsed?.casePercent)
        assertEquals(GalaxyBudsNoiseMode.ANC, parsed?.noiseMode)
    }

    @Test
    fun identifiesGalaxyBudsDeviceNames() {
        assertTrue(GalaxyBudsAncController.isGalaxyBudsName("Buds3 của Chí Cường"))
        assertTrue(GalaxyBudsAncController.isGalaxyBudsName("Francesco's Buds4 Pro"))
        assertFalse(GalaxyBudsAncController.isGalaxyBudsName("Francesco's Watch7"))
        assertFalse(GalaxyBudsAncController.isGalaxyBudsName("WH-1000XM5"))
    }
}
