package com.appsfolder.livebridge.liveupdate

import org.junit.Assert.*
import org.junit.Test

class WearOsLiveUpdatesPolicyTest {
    @Test fun requiresAndroid16OrLater() {
        assertFalse(WearOsLiveUpdatesPolicy.isAvailable(35))
        assertTrue(WearOsLiveUpdatesPolicy.isAvailable(36))
        assertTrue(WearOsLiveUpdatesPolicy.isAvailable(37))
        assertTrue(WearOsLiveUpdatesPolicy.isAvailable(38))
    }

    @Test fun restoredEnabledPreferenceCannotBridgeOnOlderAndroid() {
        assertTrue(WearOsLiveUpdatesPolicy.isLocalOnly(34, true))
        assertTrue(WearOsLiveUpdatesPolicy.isLocalOnly(35, true))
    }

    @Test fun bridgingRequiresOptInEvenOnSupportedAndroid() {
        assertTrue(WearOsLiveUpdatesPolicy.isLocalOnly(36, false))
        assertFalse(WearOsLiveUpdatesPolicy.isLocalOnly(36, true))
        assertTrue(WearOsLiveUpdatesPolicy.isLocalOnly(37, false))
        assertFalse(WearOsLiveUpdatesPolicy.isLocalOnly(37, true))
        assertFalse(WearOsLiveUpdatesPolicy.isLocalOnly(38, true))
    }
}
