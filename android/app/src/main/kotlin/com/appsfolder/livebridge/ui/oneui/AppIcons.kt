package com.appsfolder.livebridge.ui.oneui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.appsfolder.livebridge.R

/**
 * Controls whether LiveBridge renders Samsung One UI icons (`true`, default)
 * or AOSP / Material Design monochrome icons (`false`).
 */
val LocalUseOneUiIcons = compositionLocalOf { true }

/**
 * Central 1-to-1 resolver mapping every Samsung One UI (`oui_*`) drawable in the app
 * to its AOSP / Material Design (`aosp_*`) counterpart, plus the adaptive launcher icon pair.
 */
object AppIcons {

    val allOneUiToAospMappings: Map<Int, Int> = linkedMapOf(
        R.drawable.oui_custom_alert to R.drawable.aosp_custom_alert,
        R.drawable.oui_custom_back to R.drawable.aosp_custom_back,
        R.drawable.oui_custom_check to R.drawable.aosp_custom_check,
        R.drawable.oui_custom_chevron_up to R.drawable.aosp_custom_chevron_up,
        R.drawable.oui_custom_code to R.drawable.aosp_custom_code,
        R.drawable.oui_custom_copy to R.drawable.aosp_custom_copy,
        R.drawable.oui_custom_download to R.drawable.aosp_custom_download,
        R.drawable.oui_custom_galaxy_ai to R.drawable.aosp_custom_galaxy_ai,
        R.drawable.oui_custom_home to R.drawable.aosp_custom_home,
        R.drawable.oui_custom_more_vert to R.drawable.aosp_custom_more_vert,
        R.drawable.oui_custom_refresh to R.drawable.aosp_custom_refresh,
        R.drawable.oui_custom_search to R.drawable.aosp_custom_search,
        R.drawable.oui_custom_translate to R.drawable.aosp_custom_translate,
        R.drawable.oui_custom_upload to R.drawable.aosp_custom_upload,
        R.drawable.oui_fab_sys_close to R.drawable.aosp_fab_sys_close,
        R.drawable.oui_ic_audio_bluetooth to R.drawable.aosp_ic_audio_bluetooth,
        R.drawable.oui_ic_audio_call to R.drawable.aosp_ic_audio_call,
        R.drawable.oui_ic_audio_media_note to R.drawable.aosp_ic_audio_media_note,
        R.drawable.oui_ic_audio_media_note_solid to R.drawable.aosp_ic_audio_media_note_solid,
        R.drawable.oui_ic_category_accessibility to R.drawable.aosp_ic_category_accessibility,
        R.drawable.oui_ic_category_battery_performance to R.drawable.aosp_ic_category_battery_performance,
        R.drawable.oui_ic_category_connected_devices to R.drawable.aosp_ic_category_connected_devices,
        R.drawable.oui_ic_category_connections to R.drawable.aosp_ic_category_connections,
        R.drawable.oui_ic_category_display to R.drawable.aosp_ic_category_display,
        R.drawable.oui_ic_category_mode to R.drawable.aosp_ic_category_mode,
        R.drawable.oui_ic_category_nowplaying to R.drawable.aosp_ic_category_nowplaying,
        R.drawable.oui_ic_category_security_privacy to R.drawable.aosp_ic_category_security_privacy,
        R.drawable.oui_ic_category_utilities to R.drawable.aosp_ic_category_utilities,
        R.drawable.oui_ic_charging_noti to R.drawable.aosp_ic_charging_noti,
        R.drawable.oui_ic_device_charging to R.drawable.aosp_ic_device_charging,
        R.drawable.oui_ic_device_super_fast_charging to R.drawable.aosp_ic_device_super_fast_charging,
        R.drawable.oui_ic_device_wireless_charging to R.drawable.aosp_ic_device_wireless_charging,
        R.drawable.oui_ic_info to R.drawable.aosp_ic_info,
        R.drawable.oui_ic_mw_divider_option_btn_rotate_3w_lr2_mtrl to R.drawable.aosp_ic_mw_divider_option_btn_rotate_3w_lr2_mtrl,
        R.drawable.oui_ic_note_task_shortcut_keyguard to R.drawable.aosp_ic_note_task_shortcut_keyguard,
        R.drawable.oui_ic_notifications_mute to R.drawable.aosp_ic_notifications_mute,
        R.drawable.oui_ic_notifications_sound to R.drawable.aosp_ic_notifications_sound,
        R.drawable.oui_ic_notifications_vibrate to R.drawable.aosp_ic_notifications_vibrate,
        R.drawable.oui_ic_quick_settings to R.drawable.aosp_ic_quick_settings,
        R.drawable.oui_ic_split_view to R.drawable.aosp_ic_split_view,
        R.drawable.oui_ic_summarize_notification to R.drawable.aosp_ic_summarize_notification,
        R.drawable.oui_list_ic_accessmsg to R.drawable.aosp_list_ic_accessmsg,
        R.drawable.oui_list_ic_band to R.drawable.aosp_list_ic_band,
        R.drawable.oui_list_ic_bean to R.drawable.aosp_list_ic_bean,
        R.drawable.oui_list_ic_buds2_pair to R.drawable.aosp_list_ic_buds2_pair,
        R.drawable.oui_list_ic_camera to R.drawable.aosp_list_ic_camera,
        R.drawable.oui_list_ic_car to R.drawable.aosp_list_ic_car,
        R.drawable.oui_list_ic_dlna_audio to R.drawable.aosp_list_ic_dlna_audio,
        R.drawable.oui_list_ic_earbuds_buds3 to R.drawable.aosp_list_ic_earbuds_buds3,
        R.drawable.oui_list_ic_earbuds_buds4 to R.drawable.aosp_list_ic_earbuds_buds4,
        R.drawable.oui_list_ic_game_device to R.drawable.aosp_list_ic_game_device,
        R.drawable.oui_list_ic_headset to R.drawable.aosp_list_ic_headset,
        R.drawable.oui_list_ic_hearing_aid to R.drawable.aosp_list_ic_hearing_aid,
        R.drawable.oui_list_ic_iconx to R.drawable.aosp_list_ic_iconx,
        R.drawable.oui_list_ic_input_combo to R.drawable.aosp_list_ic_input_combo,
        R.drawable.oui_list_ic_keyboard to R.drawable.aosp_list_ic_keyboard,
        R.drawable.oui_list_ic_laptop to R.drawable.aosp_list_ic_laptop,
        R.drawable.oui_list_ic_mobile to R.drawable.aosp_list_ic_mobile,
        R.drawable.oui_list_ic_mouse to R.drawable.aosp_list_ic_mouse,
        R.drawable.oui_list_ic_pc to R.drawable.aosp_list_ic_pc,
        R.drawable.oui_list_ic_ring to R.drawable.aosp_list_ic_ring,
        R.drawable.oui_list_ic_smart_home to R.drawable.aosp_list_ic_smart_home,
        R.drawable.oui_list_ic_sound_accessory_default to R.drawable.aosp_list_ic_sound_accessory_default,
        R.drawable.oui_list_ic_spen to R.drawable.aosp_list_ic_spen,
        R.drawable.oui_list_ic_tablet to R.drawable.aosp_list_ic_tablet,
        R.drawable.oui_list_ic_true_wireless_earbuds to R.drawable.aosp_list_ic_true_wireless_earbuds,
        R.drawable.oui_list_ic_tv to R.drawable.aosp_list_ic_tv,
        R.drawable.oui_list_ic_wearable to R.drawable.aosp_list_ic_wearable,
        R.drawable.oui_nowbar_battery_charging_icon to R.drawable.aosp_nowbar_battery_charging_icon,
        R.drawable.oui_nowbar_battery_fast_charging_icon to R.drawable.aosp_nowbar_battery_fast_charging_icon,
        R.drawable.oui_pin_bouncer_confirm to R.drawable.aosp_pin_bouncer_confirm,
        R.drawable.oui_sec_ic_wifi_signal_4 to R.drawable.aosp_sec_ic_wifi_signal_4,
        R.drawable.oui_soundcraft_ic_buds2_case_solid to R.drawable.aosp_soundcraft_ic_buds2_case_solid,
        R.drawable.oui_stat_sys_branded_vpn to R.drawable.aosp_stat_sys_branded_vpn,
        R.drawable.oui_subscreen_notification_icon_open_app to R.drawable.aosp_subscreen_notification_icon_open_app,
        R.drawable.oui_systemui_ic_able_solid to R.drawable.aosp_systemui_ic_able_solid,
        R.drawable.oui_systemui_ic_buds4_pair_solid to R.drawable.aosp_systemui_ic_buds4_pair_solid,
        R.drawable.oui_systemui_ic_buds4_right_solid to R.drawable.aosp_systemui_ic_buds4_right_solid,
        R.drawable.oui_systemui_ic_buds4_solid to R.drawable.aosp_systemui_ic_buds4_solid,
        R.drawable.oui_tw_ic_ab_edit_mtrl to R.drawable.aosp_tw_ic_ab_edit_mtrl,
        R.drawable.oui_tw_ic_ab_power_mtrl to R.drawable.aosp_tw_ic_ab_power_mtrl,
        R.drawable.oui_tw_ic_ab_setting_mtrl to R.drawable.aosp_tw_ic_ab_setting_mtrl,
        R.drawable.oui_tw_ic_ai_assistant to R.drawable.aosp_tw_ic_ai_assistant,
        R.drawable.oui_tw_ic_audio_wire_earphone_mtrl to R.drawable.aosp_tw_ic_audio_wire_earphone_mtrl,
    )

    @DrawableRes
    fun resolve(@DrawableRes oneUiRes: Int, useOneUiIcons: Boolean): Int {
        if (useOneUiIcons) return oneUiRes
        return allOneUiToAospMappings[oneUiRes] ?: oneUiRes
    }

    fun resolveLauncherIcon(useOneUiIcons: Boolean): Int {
        return if (useOneUiIcons) R.mipmap.launcher_icon else R.mipmap.launcher_icon_normal
    }
}

@Composable
fun appIcon(@DrawableRes oneUiRes: Int): Painter =
    painterResource(AppIcons.resolve(oneUiRes, LocalUseOneUiIcons.current))

@Composable
@DrawableRes
fun appIconRes(@DrawableRes oneUiRes: Int): Int =
    AppIcons.resolve(oneUiRes, LocalUseOneUiIcons.current)

@Composable
fun appLauncherIconRes(): Int =
    AppIcons.resolveLauncherIcon(LocalUseOneUiIcons.current)
