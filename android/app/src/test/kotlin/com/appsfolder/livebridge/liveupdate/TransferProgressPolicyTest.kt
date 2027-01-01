package com.appsfolder.livebridge.liveupdate

import com.appsfolder.livebridge.liveupdate.TransferProgressPolicy.TransferDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferProgressPolicyTest {
    @Test
    fun detectsUploadDirectionsAcrossLanguages() {
        assertEquals(
            TransferDirection.UPLOAD,
            TransferProgressPolicy.detectTransferDirection("Uploading 3 files", "45% remaining")
        )
        assertEquals(
            TransferDirection.UPLOAD,
            TransferProgressPolicy.detectTransferDirection("Google Drive", "Backing up photos 62%")
        )
        assertEquals(
            TransferDirection.UPLOAD,
            TransferProgressPolicy.detectTransferDirection("Telegram", "Sending video 18%")
        )
        assertEquals(
            TransferDirection.UPLOAD,
            TransferProgressPolicy.detectTransferDirection("카카오톡", "사진 업로드 중 70%")
        )
    }

    @Test
    fun detectsDownloadDirectionsAcrossLanguages() {
        assertEquals(
            TransferDirection.DOWNLOAD,
            TransferProgressPolicy.detectTransferDirection("Downloading update", "45%")
        )
        assertEquals(
            TransferDirection.DOWNLOAD,
            TransferProgressPolicy.detectTransferDirection("Chrome", "Saving archive.zip 30%")
        )
        assertEquals(
            TransferDirection.DOWNLOAD,
            TransferProgressPolicy.detectTransferDirection("Play Store", "Fetching package 88%")
        )
        assertEquals(
            TransferDirection.DOWNLOAD,
            TransferProgressPolicy.detectTransferDirection("브라우저", "파일 다운로드 중 55%")
        )
    }

    @Test
    fun keepsNeutralArrowlessPercentForNonTransferWork() {
        assertEquals(
            TransferDirection.NONE,
            TransferProgressPolicy.detectTransferDirection("Installing app", "64% completed")
        )
        assertEquals(
            TransferDirection.NONE,
            TransferProgressPolicy.detectTransferDirection("Video Editor", "Rendering project 40%")
        )
        assertEquals("40%", TransferProgressPolicy.formatProgressShortText(40, TransferDirection.NONE))
    }

    @Test
    fun titleDirectionTakesPrecedenceOverBodyText() {
        assertEquals(
            TransferDirection.UPLOAD,
            TransferProgressPolicy.detectTransferDirection(
                "Uploading to Cloud",
                "Previously downloaded media 50%"
            )
        )
    }

    @Test
    fun formatsArrowsForDeterminateAndIndeterminateTransfers() {
        assertEquals("↑45%", TransferProgressPolicy.formatProgressShortText(45, TransferDirection.UPLOAD))
        assertEquals("↓82%", TransferProgressPolicy.formatProgressShortText(82, TransferDirection.DOWNLOAD))
        assertEquals("↑", TransferProgressPolicy.formatIndeterminateShortText(TransferDirection.UPLOAD))
        assertEquals("↓", TransferProgressPolicy.formatIndeterminateShortText(TransferDirection.DOWNLOAD))
        assertNull(TransferProgressPolicy.formatIndeterminateShortText(TransferDirection.NONE))
    }

    @Test
    fun excludesAccessoryAndBatteryPercentages() {
        assertTrue(
            TransferProgressPolicy.isBatteryStatusNotification(
                "com.samsung.accessory.buds3mgr",
                "Galaxy Buds3 Pro connected L: 85% R: 90% Case: 60%"
            )
        )
        assertTrue(
            TransferProgressPolicy.isBatteryStatusNotification(
                "com.samsung.android.app.watchmanager",
                "Galaxy Watch7 Battery 74%"
            )
        )
        assertTrue(
            TransferProgressPolicy.isBatteryStatusNotification(
                "com.android.bluetooth",
                "Headphones connected · Battery 85% remaining"
            )
        )
        assertTrue(
            TransferProgressPolicy.isBatteryOrAccessoryPercentageContext(
                "com.example.buds",
                "buds battery 85% charging"
            )
        )
    }

    @Test
    fun preservesFirmwareAndSoftwareUpdatesOnWearables() {
        assertFalse(
            TransferProgressPolicy.isBatteryStatusNotification(
                "com.samsung.android.app.watchmanager",
                "Galaxy Watch7 · Downloading software update 45%"
            )
        )
        assertFalse(
            TransferProgressPolicy.isBatteryStatusNotification(
                "com.samsung.accessory.buds3mgr",
                "Galaxy Buds3 Pro · Updating firmware 60%"
            )
        )
        assertEquals(
            TransferDirection.DOWNLOAD,
            TransferProgressPolicy.detectTransferDirection(
                "Galaxy Watch7",
                "Downloading software update 45%"
            )
        )
    }
}
