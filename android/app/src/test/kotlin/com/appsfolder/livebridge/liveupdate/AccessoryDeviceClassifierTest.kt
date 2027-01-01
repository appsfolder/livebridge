package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccessoryDeviceClassifierTest {

    @Test
    fun detectsBluetoothMouseFromHardwareClassEvenWithGenericName() {
        // Real Logitech Pebble M350s on S25 Ultra reports CoD 0x000580 (Major PERIPHERAL 0x0500, Pointing 0x0080)
        assertEquals(
            AccessoryDeviceType.MOUSE,
            AccessoryDeviceClassifier.detect("Pebble M350s", majorDeviceClass = 0x0500, deviceClass = 0x0580)
        )
        assertEquals(
            AccessoryDeviceType.MOUSE,
            AccessoryDeviceClassifier.detect("BLE-Device-42", majorDeviceClass = 0x0500, deviceClass = 0x0580)
        )
    }

    @Test
    fun detectsKeyboardComboGamepadAndStylusFromPeripheralClass() {
        assertEquals(
            AccessoryDeviceType.KEYBOARD,
            AccessoryDeviceClassifier.detect("BT-Input", majorDeviceClass = 0x0500, deviceClass = 0x0540)
        )
        assertEquals(
            AccessoryDeviceType.INPUT_COMBO,
            AccessoryDeviceClassifier.detect("Logi Combo", majorDeviceClass = 0x0500, deviceClass = 0x05C0)
        )
        assertEquals(
            AccessoryDeviceType.GAMEPAD,
            AccessoryDeviceClassifier.detect("Wireless Pad", majorDeviceClass = 0x0500, deviceClass = 0x0508)
        )
        assertEquals(
            AccessoryDeviceType.STYLUS,
            AccessoryDeviceClassifier.detect("Pen Device", majorDeviceClass = 0x0500, deviceClass = 0x0520)
        )
    }

    @Test
    fun disambiguatesBudsVsOverEarHeadphonesAndWearables() {
        // Buds report AUDIO_VIDEO_WEARABLE_HEADSET (0x0404) but should resolve to BUDS.
        assertEquals(
            AccessoryDeviceType.BUDS,
            AccessoryDeviceClassifier.detect("Francesco's Buds4 Pro", majorDeviceClass = 0x0400, deviceClass = 0x0404)
        )
        assertEquals(
            AccessoryDeviceType.BUDS3,
            AccessoryDeviceClassifier.detect("Galaxy Buds3 Pro", majorDeviceClass = 0x0400, deviceClass = 0x0404)
        )
        assertEquals(
            AccessoryDeviceType.BUDS2,
            AccessoryDeviceClassifier.detect("Galaxy Buds2 Pro", majorDeviceClass = 0x0400, deviceClass = 0x0404)
        )
        assertEquals(
            AccessoryDeviceType.BUDS_PRO,
            AccessoryDeviceClassifier.detect("Galaxy Buds Pro", majorDeviceClass = 0x0400, deviceClass = 0x0404)
        )
        assertEquals(
            AccessoryDeviceType.BUDS_FE,
            AccessoryDeviceClassifier.detect("Galaxy Buds FE", majorDeviceClass = 0x0400, deviceClass = 0x0404)
        )
        assertEquals(
            AccessoryDeviceType.BUDS_FE,
            AccessoryDeviceClassifier.detect("Galaxy Buds+", majorDeviceClass = 0x0400, deviceClass = 0x0404)
        )
        assertEquals(
            AccessoryDeviceType.BUDS_LIVE,
            AccessoryDeviceClassifier.detect("Galaxy Buds Live", majorDeviceClass = 0x0400, deviceClass = 0x0404)
        )
        assertEquals(
            AccessoryDeviceType.HEADPHONES,
            AccessoryDeviceClassifier.detect("AirPods Max", majorDeviceClass = 0x0400, deviceClass = 0x0418)
        )
        assertEquals(
            AccessoryDeviceType.HEADPHONES,
            AccessoryDeviceClassifier.detect("WH-1000XM5", majorDeviceClass = 0x0400, deviceClass = 0x0418)
        )
        assertEquals(
            AccessoryDeviceType.WATCH,
            AccessoryDeviceClassifier.detect("Francesco's Watch7", majorDeviceClass = 0x0700, deviceClass = 0x0704)
        )
        assertEquals(
            AccessoryDeviceType.RING,
            AccessoryDeviceClassifier.detect("Galaxy Ring", majorDeviceClass = 0x0700, deviceClass = 0x0704)
        )
        assertEquals(
            AccessoryDeviceType.BAND,
            AccessoryDeviceClassifier.detect("Galaxy Fit3", majorDeviceClass = 0x0700, deviceClass = 0x0704)
        )
    }

    @Test
    fun detectsLaptopTabletSpeakerCarAndFallbackBluetooth() {
        assertEquals(
            AccessoryDeviceType.LAPTOP,
            AccessoryDeviceClassifier.detect("BOOK-6-PRO", majorDeviceClass = 0x0100, deviceClass = 0x010C)
        )
        assertEquals(
            AccessoryDeviceType.TABLET,
            AccessoryDeviceClassifier.detect("Francesco's Tab S12 Ultra", majorDeviceClass = 0x0200, deviceClass = 0x020C)
        )
        assertEquals(
            AccessoryDeviceType.SPEAKER,
            AccessoryDeviceClassifier.detect("Living Room", majorDeviceClass = 0x0400, deviceClass = 0x0414)
        )
        assertEquals(
            AccessoryDeviceType.CAR,
            AccessoryDeviceClassifier.detect("My Vehicle", majorDeviceClass = 0x0400, deviceClass = 0x0420)
        )
        assertEquals(
            AccessoryDeviceType.TV,
            AccessoryDeviceClassifier.detect("Living Room TV", majorDeviceClass = 0x0400, deviceClass = 0x0414)
        )
        assertEquals(
            AccessoryDeviceType.TV,
            AccessoryDeviceClassifier.detect("Samsung QN90C", majorDeviceClass = 0x0400, deviceClass = 0x043C)
        )
        assertEquals(
            AccessoryDeviceType.TV,
            AccessoryDeviceClassifier.detect("Display Box", majorDeviceClass = 0x0400, deviceClass = 0x0424)
        )
        assertEquals(
            AccessoryDeviceType.BLUETOOTH,
            AccessoryDeviceClassifier.detect("Mystery Gadget", majorDeviceClass = 0x1F00, deviceClass = 0x1F00)
        )
    }

    @Test
    fun parsesOverrideIdsAndSubmenuPartitionCleanly() {
        assertEquals(AccessoryDeviceType.MOUSE, AccessoryDeviceType.fromId("mouse"))
        assertEquals(AccessoryDeviceType.TV, AccessoryDeviceType.fromId("tv"))
        assertEquals(AccessoryDeviceType.BUDS2, AccessoryDeviceType.fromId("buds2"))
        assertEquals(AccessoryDeviceType.BUDS_FE, AccessoryDeviceType.fromId("buds_fe"))
        assertEquals(AccessoryDeviceType.BUDS, AccessoryDeviceType.fromId("buds4"))
        assertEquals(AccessoryDeviceType.GAMEPAD, AccessoryDeviceType.fromId(" GAMEPAD "))
        assertNull(AccessoryDeviceType.fromId("auto"))
        assertNull(AccessoryDeviceType.fromId(""))
        assertNull(AccessoryDeviceType.fromId("nonexistent"))
        assertEquals(11, AccessoryDeviceType.earbudsEntries.size)
        assertEquals(AccessoryDeviceType.BUDS, AccessoryDeviceType.topLevelEntries.first())
    }
}
