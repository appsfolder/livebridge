package com.appsfolder.livebridge.liveupdate

import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.ui.oneui.AppIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconsMappingTest {

    @Test
    fun allMappedOneUiDrawablesResolveToDistinctAospDrawables() {
        val mappings = AppIcons.allOneUiToAospMappings
        assertTrue("Expected non-empty icon mapping table", mappings.size >= 84)

        val aospValues = mappings.values
        assertEquals(
            "Every mapped One UI drawable must map to a distinct AOSP drawable",
            mappings.size,
            aospValues.toSet().size
        )

        for ((oneUiRes, aospRes) in mappings) {
            assertNotEquals("One UI and AOSP res IDs must differ", oneUiRes, aospRes)
            assertEquals(
                "resolve(res, true) must return the original One UI drawable",
                oneUiRes,
                AppIcons.resolve(oneUiRes, useOneUiIcons = true)
            )
            assertEquals(
                "resolve(res, false) must return the mapped AOSP drawable",
                aospRes,
                AppIcons.resolve(oneUiRes, useOneUiIcons = false)
            )
            assertNotEquals(
                "resolve(res, false) must not return the One UI drawable",
                oneUiRes,
                AppIcons.resolve(oneUiRes, useOneUiIcons = false)
            )
        }
    }

    @Test
    fun everyAccessoryDeviceIconHasAnAospMapping() {
        for (deviceType in AccessoryDeviceType.entries) {
            val oneUiRes = deviceType.iconRes
            val aospRes = AppIcons.resolve(oneUiRes, useOneUiIcons = false)
            assertNotEquals(
                "AccessoryDeviceType.${deviceType.name} icon must have an AOSP replacement",
                oneUiRes,
                aospRes
            )
        }
    }

    @Test
    fun everyOuiDrawableFieldInRDrawableIsMapped() {
        val ouiFields = R.drawable::class.java.fields.filter { it.name.startsWith("oui_") }
        assertTrue("Expected oui_* fields in R.drawable", ouiFields.isNotEmpty())
        for (field in ouiFields) {
            val resId = field.getInt(null)
            assertTrue(
                "Missing AppIcons mapping for R.drawable.${field.name}",
                AppIcons.allOneUiToAospMappings.containsKey(resId)
            )
        }
    }

    @Test
    fun unmappedStandardDrawablesPassThroughUnchanged() {
        assertEquals(R.drawable.ic_stat_liveupdate, AppIcons.resolve(R.drawable.ic_stat_liveupdate, false))
        assertEquals(R.drawable.ic_speed, AppIcons.resolve(R.drawable.ic_speed, false))
        assertEquals(R.drawable.ic_content_copy_24, AppIcons.resolve(R.drawable.ic_content_copy_24, false))
    }

    @Test
    fun launcherIconResolverSwitchesBetweenOneUiAndNormal() {
        assertEquals(R.mipmap.launcher_icon, AppIcons.resolveLauncherIcon(useOneUiIcons = true))
        assertEquals(R.mipmap.launcher_icon_normal, AppIcons.resolveLauncherIcon(useOneUiIcons = false))
        assertNotEquals(R.mipmap.launcher_icon, R.mipmap.launcher_icon_normal)
    }
}
