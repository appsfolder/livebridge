package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessoryBatteryPolicyTest {

    @Test
    fun detectsSamsungBluetoothHfpLowBatteryNotification() {
        val match = AccessoryBatteryPolicy.detect(
            packageName = "com.android.bluetooth",
            channelId = "hfp_notification_channel",
            title = "Battery power low",
            text = "10% battery power remaining for Francesco's Buds4 Pro  Bluetooth device"
        )
        assertNotNull(match)
        assertEquals(10, match!!.percent)
        assertEquals("Francesco's Buds4 Pro", match.deviceName)
        assertTrue(match.isLowBattery)
        assertEquals("Buds4 Pro 10%", match.shortText)
    }

    @Test
    fun detectsBudsAndWatchBatteryStatus() {
        val buds = AccessoryBatteryPolicy.detect(
            packageName = "com.samsung.accessory.neobeanmgr",
            channelId = "battery",
            title = "Galaxy Buds3 Pro",
            text = "Left 85% • Right 80% • Case 90% Battery"
        )
        assertNotNull(buds)
        assertEquals(85, buds!!.percent)
        assertEquals("Buds3 Pro 85%", buds.shortText)
    }

    @Test
    fun ignoresWearableFirmwareDownloads() {
        val update = AccessoryBatteryPolicy.detect(
            packageName = "com.samsung.android.app.watchmanager",
            channelId = "update",
            title = "Galaxy Watch7",
            text = "Downloading software update 40%"
        )
        assertNull(update)
    }

    @Test
    fun formatsBudsLeftRightTogetherAndSingle() {
        val close = AccessoryBatteryPolicy.formatBudsBatteryDisplay(
            "Buds4 Pro",
            BudsSplitBattery(left = 90, right = 95, cradle = 88)
        )
        assertEquals("L 90% · R 95%", close.first)
        assertEquals("Left 90% · Right 95% · Case 88%", close.second)

        val split = AccessoryBatteryPolicy.formatBudsBatteryDisplay(
            "Buds4 Pro",
            BudsSplitBattery(left = 13, right = 5, cradle = null)
        )
        assertEquals("L 13% · R 5%", split.first)
        assertEquals("Left 13% · Right 5%", split.second)

        val leftOnly = AccessoryBatteryPolicy.formatBudsBatteryDisplay(
            "Buds4 Pro",
            BudsSplitBattery(left = 40, right = null, cradle = 75)
        )
        assertEquals("L 40%", leftOnly.first)
        assertEquals("Left 40% · Case 75%", leftOnly.second)

        val rightOnly = AccessoryBatteryPolicy.formatBudsBatteryDisplay(
            "Buds4 Pro",
            BudsSplitBattery(left = null, right = 55, cradle = null)
        )
        assertEquals("R 55%", rightOnly.first)
        assertEquals("Right 55%", rightOnly.second)
    }

    @Test
    fun parsesSamsungBatteryWidgetLogWithApostrophesAndSplitBuds() {
        val sample = listOf(
            "12-18 14:27:23.398 I BatteryWidget/ArcWidget: deviceInfoList: [" +
                "DeviceInfo{mID='XX:XX:XX:XX:00:00', mDeviceName='Francesco's S25 Ultra', mDeviceType =0, mBatteryLevel=77, mIsCharging=false}, " +
                "DeviceInfo{mID='XX:XX:XX:XX:B9:56', mDeviceName='Francesco's Watch7', mDeviceType =1, mBatteryLevel=87, mIsCharging=false}, " +
                "DeviceInfo{mID='XX:XX:XX:XX:63:5010', mDeviceName='Francesco's Buds4 Pro ', mDeviceType =10, mBatteryLevel=12, mIsCharging=false}, " +
                "DeviceInfo{mID='XX:XX:XX:XX:63:5011', mDeviceName='Francesco's Buds4 Pro ', mDeviceType =11, mBatteryLevel=45, mIsCharging=false}, " +
                "DeviceInfo{mID='XX:XX:XX:XX:63:509', mDeviceName='Francesco's Buds4 Pro ', mDeviceType =9, mBatteryLevel=90, mIsCharging=false}]"
        )
        val parsed = AccessoryBatteryPolicy.parseSamsungBatteryWidgetLog(sample)
        val watch = parsed["B9:56"]
        assertNotNull(watch)
        assertEquals("Francesco's Watch7", watch!!.name)
        assertEquals(87, watch.combined)

        val buds = parsed["63:50"]
        assertNotNull(buds)
        assertEquals(12, buds!!.left)
        assertEquals(45, buds.right)
        assertEquals(90, buds.cradle)
    }

    @Test
    fun classifiesBudsWatchAndOtherAccessories() {
        assertEquals(
            AccessoryBatteryPolicy.AccessoryCategory.BUDS,
            AccessoryBatteryPolicy.classifyCategory("Francesco's Buds4 Pro")
        )
        assertEquals(
            AccessoryBatteryPolicy.AccessoryCategory.BUDS,
            AccessoryBatteryPolicy.classifyCategory("AirPods Pro")
        )
        assertEquals(
            AccessoryBatteryPolicy.AccessoryCategory.WATCH,
            AccessoryBatteryPolicy.classifyCategory("Galaxy Watch7 (DC8N)")
        )
        assertEquals(
            AccessoryBatteryPolicy.AccessoryCategory.WATCH,
            AccessoryBatteryPolicy.classifyCategory("Galaxy Fit3")
        )
        assertEquals(
            AccessoryBatteryPolicy.AccessoryCategory.OTHER,
            AccessoryBatteryPolicy.classifyCategory("WH-1000XM5")
        )
    }
}
