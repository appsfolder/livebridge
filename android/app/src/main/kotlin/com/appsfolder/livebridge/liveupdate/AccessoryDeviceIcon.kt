package com.appsfolder.livebridge.liveupdate

import android.bluetooth.BluetoothClass
import android.content.Context
import androidx.annotation.DrawableRes
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.ui.oneui.AppIcons
import java.util.Locale

/**
 * Official Samsung One UI 9 device icons (`thatjoshguy67/oneui-icons`) available for
 * Bluetooth accessory Now Bar chips and per-device user overrides.
 */
enum class AccessoryDeviceType(
    val id: String,
    @param:DrawableRes val iconRes: Int,
    val labelEn: String,
    val labelRu: String,
    val labelEs: String,
    val labelDe: String,
    val labelTr: String,
    val isEarbudsFamily: Boolean = false
) {
    BUDS(
        id = "buds",
        iconRes = R.drawable.oui_systemui_ic_buds4_pair_solid,
        labelEn = "Buds4 / 4 Pro",
        labelRu = "Buds4 / 4 Pro",
        labelEs = "Buds4 / 4 Pro",
        labelDe = "Buds4 / 4 Pro",
        labelTr = "Buds4 / 4 Pro",
        isEarbudsFamily = true
    ),
    BUDS4_OUTLINE(
        id = "buds4_outline",
        iconRes = R.drawable.oui_list_ic_earbuds_buds4,
        labelEn = "Buds4 Outline",
        labelRu = "Buds4 (контур)",
        labelEs = "Buds4 (línea)",
        labelDe = "Buds4 (Kontur)",
        labelTr = "Buds4 (çizgi)",
        isEarbudsFamily = true
    ),
    BUDS3(
        id = "buds3",
        iconRes = R.drawable.oui_list_ic_earbuds_buds3,
        labelEn = "Buds3 / 3 Pro",
        labelRu = "Buds3 / 3 Pro",
        labelEs = "Buds3 / 3 Pro",
        labelDe = "Buds3 / 3 Pro",
        labelTr = "Buds3 / 3 Pro",
        isEarbudsFamily = true
    ),
    BUDS2(
        id = "buds2",
        iconRes = R.drawable.oui_list_ic_buds2_pair,
        labelEn = "Buds2 / 2 Pro",
        labelRu = "Buds2 / 2 Pro",
        labelEs = "Buds2 / 2 Pro",
        labelDe = "Buds2 / 2 Pro",
        labelTr = "Buds2 / 2 Pro",
        isEarbudsFamily = true
    ),
    BUDS_PRO(
        id = "buds_pro",
        iconRes = R.drawable.oui_list_ic_true_wireless_earbuds,
        labelEn = "Buds Pro",
        labelRu = "Buds Pro",
        labelEs = "Buds Pro",
        labelDe = "Buds Pro",
        labelTr = "Buds Pro",
        isEarbudsFamily = true
    ),
    BUDS_FE(
        id = "buds_fe",
        iconRes = R.drawable.oui_list_ic_iconx,
        labelEn = "Buds FE / +",
        labelRu = "Buds FE / +",
        labelEs = "Buds FE / +",
        labelDe = "Buds FE / +",
        labelTr = "Buds FE / +",
        isEarbudsFamily = true
    ),
    BUDS_LIVE(
        id = "buds_live",
        iconRes = R.drawable.oui_list_ic_bean,
        labelEn = "Buds Live",
        labelRu = "Buds Live",
        labelEs = "Buds Live",
        labelDe = "Buds Live",
        labelTr = "Buds Live",
        isEarbudsFamily = true
    ),
    BUDS_CASE(
        id = "buds_case",
        iconRes = R.drawable.oui_soundcraft_ic_buds2_case_solid,
        labelEn = "Buds Case",
        labelRu = "Кейс Buds",
        labelEs = "Estuche Buds",
        labelDe = "Buds-Case",
        labelTr = "Buds Kutusu",
        isEarbudsFamily = true
    ),
    EARBUDS_OPEN(
        id = "earbuds_open",
        iconRes = R.drawable.oui_systemui_ic_able_solid,
        labelEn = "Open-ear",
        labelRu = "Открытые",
        labelEs = "Abiertos",
        labelDe = "Open-Ear",
        labelTr = "Açık kulak",
        isEarbudsFamily = true
    ),
    EARPHONES(
        id = "earphones",
        iconRes = R.drawable.oui_tw_ic_audio_wire_earphone_mtrl,
        labelEn = "Earphones",
        labelRu = "Вкладыши",
        labelEs = "Auriculares",
        labelDe = "Ohrhörer",
        labelTr = "Kulaklık",
        isEarbudsFamily = true
    ),
    HEARING_AID(
        id = "hearing_aid",
        iconRes = R.drawable.oui_list_ic_hearing_aid,
        labelEn = "Hearing aid",
        labelRu = "Слух. аппарат",
        labelEs = "Audífono",
        labelDe = "Hörgerät",
        labelTr = "İşitme cihazı",
        isEarbudsFamily = true
    ),
    HEADPHONES(
        id = "headphones",
        iconRes = R.drawable.oui_list_ic_headset,
        labelEn = "Headphones",
        labelRu = "Наушники",
        labelEs = "Auriculares",
        labelDe = "Kopfhörer",
        labelTr = "Kulaklık"
    ),
    WATCH(
        id = "watch",
        iconRes = R.drawable.oui_list_ic_wearable,
        labelEn = "Watch",
        labelRu = "Часы",
        labelEs = "Reloj",
        labelDe = "Uhr",
        labelTr = "Saat"
    ),
    BAND(
        id = "band",
        iconRes = R.drawable.oui_list_ic_band,
        labelEn = "Band",
        labelRu = "Браслет",
        labelEs = "Pulsera",
        labelDe = "Band",
        labelTr = "Bileklik"
    ),
    RING(
        id = "ring",
        iconRes = R.drawable.oui_list_ic_ring,
        labelEn = "Ring",
        labelRu = "Кольцо",
        labelEs = "Anillo",
        labelDe = "Ring",
        labelTr = "Yüzük"
    ),
    MOUSE(
        id = "mouse",
        iconRes = R.drawable.oui_list_ic_mouse,
        labelEn = "Mouse",
        labelRu = "Мышь",
        labelEs = "Ratón",
        labelDe = "Maus",
        labelTr = "Fare"
    ),
    KEYBOARD(
        id = "keyboard",
        iconRes = R.drawable.oui_list_ic_keyboard,
        labelEn = "Keyboard",
        labelRu = "Клавиатура",
        labelEs = "Teclado",
        labelDe = "Tastatur",
        labelTr = "Klavye"
    ),
    INPUT_COMBO(
        id = "input_combo",
        iconRes = R.drawable.oui_list_ic_input_combo,
        labelEn = "Input",
        labelRu = "Ввод",
        labelEs = "Entrada",
        labelDe = "Eingabe",
        labelTr = "Giriş"
    ),
    GAMEPAD(
        id = "gamepad",
        iconRes = R.drawable.oui_list_ic_game_device,
        labelEn = "Controller",
        labelRu = "Геймпад",
        labelEs = "Mando",
        labelDe = "Controller",
        labelTr = "Oyun kolu"
    ),
    STYLUS(
        id = "stylus",
        iconRes = R.drawable.oui_list_ic_spen,
        labelEn = "Stylus",
        labelRu = "Стилус",
        labelEs = "Lápiz",
        labelDe = "Eingabestift",
        labelTr = "Kalem"
    ),
    SPEAKER(
        id = "speaker",
        iconRes = R.drawable.oui_list_ic_dlna_audio,
        labelEn = "Speaker",
        labelRu = "Колонка",
        labelEs = "Altavoz",
        labelDe = "Lautsprecher",
        labelTr = "Hoparlör"
    ),
    TV(
        id = "tv",
        iconRes = R.drawable.oui_list_ic_tv,
        labelEn = "TV",
        labelRu = "ТВ",
        labelEs = "TV",
        labelDe = "TV",
        labelTr = "TV"
    ),
    CAR(
        id = "car",
        iconRes = R.drawable.oui_list_ic_car,
        labelEn = "Car",
        labelRu = "Авто",
        labelEs = "Coche",
        labelDe = "Auto",
        labelTr = "Araç"
    ),
    LAPTOP(
        id = "laptop",
        iconRes = R.drawable.oui_list_ic_laptop,
        labelEn = "Laptop",
        labelRu = "Ноутбук",
        labelEs = "Portátil",
        labelDe = "Laptop",
        labelTr = "Dizüstü"
    ),
    TABLET(
        id = "tablet",
        iconRes = R.drawable.oui_list_ic_tablet,
        labelEn = "Tablet",
        labelRu = "Планшет",
        labelEs = "Tablet",
        labelDe = "Tablet",
        labelTr = "Tablet"
    ),
    PC(
        id = "pc",
        iconRes = R.drawable.oui_list_ic_pc,
        labelEn = "PC",
        labelRu = "ПК",
        labelEs = "PC",
        labelDe = "PC",
        labelTr = "Bilgisayar"
    ),
    PHONE(
        id = "phone",
        iconRes = R.drawable.oui_list_ic_mobile,
        labelEn = "Phone",
        labelRu = "Телефон",
        labelEs = "Teléfono",
        labelDe = "Telefon",
        labelTr = "Telefon"
    ),
    CAMERA(
        id = "camera",
        iconRes = R.drawable.oui_list_ic_camera,
        labelEn = "Camera",
        labelRu = "Камера",
        labelEs = "Cámara",
        labelDe = "Kamera",
        labelTr = "Kamera"
    ),
    BLUETOOTH(
        id = "bluetooth",
        iconRes = R.drawable.oui_ic_audio_bluetooth,
        labelEn = "Bluetooth",
        labelRu = "Bluetooth",
        labelEs = "Bluetooth",
        labelDe = "Bluetooth",
        labelTr = "Bluetooth"
    );

    @DrawableRes
    fun resolvedIconRes(useOneUiIcons: Boolean): Int {
        return AppIcons.resolve(iconRes, useOneUiIcons)
    }

    @DrawableRes
    fun resolvedIconRes(context: Context): Int {
        return resolvedIconRes(ConverterPrefs(context).getOneUiIconsEnabled())
    }

    fun localizedLabel(context: Context): String {
        return NativeAppStrings.text(context, labelEn, labelRu, labelEs, labelDe, labelTr)
    }

    companion object {
        val earbudsEntries: List<AccessoryDeviceType> = entries.filter { it.isEarbudsFamily }

        /**
         * Top-level grid entries: [BUDS] acts as the "Earbuds" folder tile that opens the
         * [earbudsEntries] submenu, followed by all other device categories.
         */
        val topLevelEntries: List<AccessoryDeviceType> = listOf(BUDS) + entries.filterNot { it.isEarbudsFamily }

        fun fromId(raw: String?): AccessoryDeviceType? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (normalized.isEmpty() || normalized == "auto") return null
            if (normalized == "buds4") return BUDS
            return entries.firstOrNull { it.id == normalized }
        }
    }
}

data class PairedBluetoothDeviceItem(
    val address: String,
    val name: String,
    val connected: Boolean,
    val detectedType: AccessoryDeviceType,
    val overrideType: AccessoryDeviceType?
) {
    val effectiveType: AccessoryDeviceType get() = overrideType ?: detectedType
}

/**
 * Classifies Bluetooth accessories into [AccessoryDeviceType] using both name heuristics
 * (including specific Galaxy Buds models, TVs, smart rings, mice/keyboards with branded names)
 * and Android's Bluetooth Class of Device (CoD) major/minor fields.
 */
object AccessoryDeviceClassifier {

    // Standard Bluetooth CoD constants mirrored as plain ints for pure JVM unit tests.
    private const val MAJOR_MASK = 0x1F00
    private const val MAJOR_COMPUTER = 0x0100
    private const val MAJOR_PHONE = 0x0200
    private const val MAJOR_AUDIO_VIDEO = 0x0400
    private const val MAJOR_PERIPHERAL = 0x0500
    private const val MAJOR_IMAGING = 0x0600
    private const val MAJOR_WEARABLE = 0x0700
    private const val MAJOR_TOY = 0x0800

    private const val COD_COMPUTER_LAPTOP = 0x010C
    private const val COD_COMPUTER_HANDHELD = 0x0110
    private const val COD_COMPUTER_PALM = 0x0114

    private const val COD_AV_WEARABLE_HEADSET = 0x0404
    private const val COD_AV_HANDSFREE = 0x0408
    private const val COD_AV_LOUDSPEAKER = 0x0414
    private const val COD_AV_HEADPHONES = 0x0418
    private const val COD_AV_PORTABLE_AUDIO = 0x041C
    private const val COD_AV_CAR_AUDIO = 0x0420
    private const val COD_AV_SET_TOP_BOX = 0x0424
    private const val COD_AV_HIFI_AUDIO = 0x0428
    private const val COD_AV_VIDEO_CAMERA = 0x0430
    private const val COD_AV_CAMCORDER = 0x0434
    private const val COD_AV_VIDEO_MONITOR = 0x0438
    private const val COD_AV_VIDEO_DISPLAY_LOUDSPEAKER = 0x043C

    private const val PERIPHERAL_KEYBOARD_BIT = 0x0040
    private const val PERIPHERAL_POINTING_BIT = 0x0080
    private const val PERIPHERAL_MINOR_SUB_MASK = 0x003C
    private const val PERIPHERAL_MINOR_JOYSTICK = 0x0004
    private const val PERIPHERAL_MINOR_GAMEPAD = 0x0008
    private const val PERIPHERAL_MINOR_DIGITIZER = 0x0020

    private const val IMAGING_CAMERA_BIT = 0x0020
    private const val COD_TOY_CONTROLLER = 0x080C

    private val ringWordRegex = Regex("\\bring\\b", RegexOption.IGNORE_CASE)
    private val tvWordRegex = Regex(
        "\\b(?:tv|television|televisore|bravia|qled|oled|chromecast|roku|the\\s+frame|the\\s+serif|the\\s+sero|(?:qn|tu|cu|du|au|nu)\\d{2,4})\\b",
        RegexOption.IGNORE_CASE
    )
    private val carWordRegex = Regex("\\b(?:car|auto|carplay|uconnect|mylink|sync)\\b", RegexOption.IGNORE_CASE)
    private val tabWordRegex = Regex("\\b(?:tab|ipad|tablet)\\b", RegexOption.IGNORE_CASE)
    private val bookWordRegex = Regex("\\b(?:book|macbook|laptop|thinkpad|zenbook|ideapad|vivobook|chromebook|ultrabook)\\b", RegexOption.IGNORE_CASE)

    fun detect(deviceName: String, bluetoothClass: BluetoothClass?): AccessoryDeviceType {
        return detect(
            deviceName = deviceName,
            majorDeviceClass = bluetoothClass?.majorDeviceClass,
            deviceClass = bluetoothClass?.deviceClass
        )
    }

    fun detect(
        deviceName: String,
        majorDeviceClass: Int?,
        deviceClass: Int?
    ): AccessoryDeviceType {
        val lower = deviceName.trim().lowercase(Locale.ROOT)

        // 1) Specific name cues that disambiguate hardware classes (Buds models, TV, Ring, etc.)
        detectFromSpecificName(lower)?.let { return it }

        // 2) Hardware Bluetooth Class of Device (handles branded devices like "Pebble M350s" -> 0x0580 Mouse)
        detectFromBluetoothClass(majorDeviceClass, deviceClass)?.let { return it }

        // 3) Broader name fallback when CoD is uncategorized (e.g., BLE devices reporting 0x1F00)
        detectFromBroadName(lower)?.let { return it }

        return AccessoryDeviceType.BLUETOOTH
    }

    private fun detectFromSpecificName(lower: String): AccessoryDeviceType? {
        if (lower.isEmpty()) return null

        // Over-ear "AirPods Max" should resolve to headphones rather than earbuds.
        if (lower.contains("airpods max")) return AccessoryDeviceType.HEADPHONES

        // Specific Galaxy Buds models
        if (lower.contains("buds4") || lower.contains("buds 4")) return AccessoryDeviceType.BUDS
        if (lower.contains("buds3") || lower.contains("buds 3")) return AccessoryDeviceType.BUDS3
        if (lower.contains("buds2") || lower.contains("buds 2")) return AccessoryDeviceType.BUDS2
        if (lower.contains("buds live")) return AccessoryDeviceType.BUDS_LIVE
        if (
            lower.contains("buds fe") ||
            lower.contains("buds+") ||
            lower.contains("buds plus") ||
            lower.contains("iconx")
        ) {
            return AccessoryDeviceType.BUDS_FE
        }
        if (lower.contains("buds pro") || lower.contains("buds 1 pro")) return AccessoryDeviceType.BUDS_PRO
        if (lower.contains("hearing aid") || lower.contains("hearingaid")) return AccessoryDeviceType.HEARING_AID

        if (
            lower.contains("buds") ||
            lower.contains("earbud") ||
            lower.contains("airpod") ||
            lower.contains("auricolar") ||
            lower.contains("freebuds") ||
            lower.contains("wf-1000") ||
            lower.contains("linkbuds") ||
            lower.contains("nothing ear") ||
            lower.contains("encobuds") ||
            lower.contains("earfun")
        ) {
            return AccessoryDeviceType.BUDS
        }

        if (
            lower.contains("galaxy ring") ||
            lower.contains("oura") ||
            lower.contains("smart ring") ||
            ringWordRegex.containsMatchIn(lower)
        ) {
            return AccessoryDeviceType.RING
        }

        if (
            lower.contains("galaxy fit") ||
            lower.contains("mi band") ||
            lower.contains("smart band") ||
            lower.contains("smartband") ||
            lower.contains("fitbit") ||
            lower.contains("whoop")
        ) {
            return AccessoryDeviceType.BAND
        }

        if (
            lower.contains("watch") ||
            lower.contains("orologio") ||
            lower.contains("gear s") ||
            lower.contains("wear os") ||
            lower.contains("garmin") ||
            lower.contains("amazfit")
        ) {
            return AccessoryDeviceType.WATCH
        }

        if (
            lower.contains("s pen") ||
            lower.contains("spen") ||
            lower.contains("stylus") ||
            lower.contains("apple pencil")
        ) {
            return AccessoryDeviceType.STYLUS
        }

        if (
            lower.contains("gamepad") ||
            lower.contains("controller") ||
            lower.contains("dualsense") ||
            lower.contains("dualshock") ||
            lower.contains("joy-con") ||
            lower.contains("xbox") ||
            lower.contains("8bitdo") ||
            lower.contains("backbone") ||
            lower.contains("gamesir")
        ) {
            return AccessoryDeviceType.GAMEPAD
        }

        if (
            lower.contains("mouse") ||
            lower.contains("trackpad") ||
            lower.contains("trackball") ||
            lower.contains("mx master") ||
            lower.contains("mx anywhere") ||
            lower.contains("mx vertical") ||
            lower.contains("pebble m") ||
            lower.contains("m350") ||
            lower.contains("m720") ||
            lower.contains("deathadder") ||
            lower.contains("basilisk") ||
            lower.contains("aerox")
        ) {
            return AccessoryDeviceType.MOUSE
        }

        if (
            lower.contains("keyboard") ||
            lower.contains("tastiera") ||
            lower.contains("keychron") ||
            lower.contains("mx keys") ||
            lower.contains("k380") ||
            lower.contains("k480") ||
            lower.contains("book cover")
        ) {
            return AccessoryDeviceType.KEYBOARD
        }

        if (
            lower.contains("headphone") ||
            lower.contains("headset") ||
            lower.contains("cuffi") ||
            lower.contains("wh-1000") ||
            lower.contains("quietcomfort") ||
            lower.contains("momentum") ||
            lower.contains("beats studio") ||
            lower.contains("beats solo")
        ) {
            return AccessoryDeviceType.HEADPHONES
        }

        if (tvWordRegex.containsMatchIn(lower)) {
            return AccessoryDeviceType.TV
        }

        if (
            lower.contains("speaker") ||
            lower.contains("soundbar") ||
            lower.contains("soundlink") ||
            lower.contains("jbl ") ||
            lower.contains("sonos") ||
            lower.contains("megaboom") ||
            lower.contains("ue boom") ||
            lower.contains("marshall")
        ) {
            return AccessoryDeviceType.SPEAKER
        }

        if (tabWordRegex.containsMatchIn(lower)) {
            return AccessoryDeviceType.TABLET
        }

        return null
    }

    private fun detectFromBluetoothClass(majorDeviceClass: Int?, deviceClass: Int?): AccessoryDeviceType? {
        val raw = deviceClass ?: majorDeviceClass ?: return null
        val major = majorDeviceClass ?: (raw and MAJOR_MASK)
        val cod = raw and 0x1FFC

        return when (major) {
            MAJOR_PERIPHERAL -> {
                val hasKeyboard = (raw and PERIPHERAL_KEYBOARD_BIT) != 0
                val hasPointing = (raw and PERIPHERAL_POINTING_BIT) != 0
                val minorSub = raw and PERIPHERAL_MINOR_SUB_MASK
                when {
                    hasKeyboard && hasPointing -> AccessoryDeviceType.INPUT_COMBO
                    hasPointing -> AccessoryDeviceType.MOUSE
                    hasKeyboard -> AccessoryDeviceType.KEYBOARD
                    minorSub == PERIPHERAL_MINOR_JOYSTICK || minorSub == PERIPHERAL_MINOR_GAMEPAD ->
                        AccessoryDeviceType.GAMEPAD
                    minorSub == PERIPHERAL_MINOR_DIGITIZER -> AccessoryDeviceType.STYLUS
                    else -> null
                }
            }
            MAJOR_WEARABLE -> AccessoryDeviceType.WATCH
            MAJOR_AUDIO_VIDEO -> when (cod) {
                COD_AV_WEARABLE_HEADSET, COD_AV_HANDSFREE, COD_AV_HEADPHONES ->
                    AccessoryDeviceType.HEADPHONES
                COD_AV_LOUDSPEAKER, COD_AV_PORTABLE_AUDIO, COD_AV_HIFI_AUDIO ->
                    AccessoryDeviceType.SPEAKER
                COD_AV_SET_TOP_BOX, COD_AV_VIDEO_MONITOR, COD_AV_VIDEO_DISPLAY_LOUDSPEAKER ->
                    AccessoryDeviceType.TV
                COD_AV_CAR_AUDIO -> AccessoryDeviceType.CAR
                COD_AV_VIDEO_CAMERA, COD_AV_CAMCORDER -> AccessoryDeviceType.CAMERA
                else -> null
            }
            MAJOR_COMPUTER -> when (cod) {
                COD_COMPUTER_LAPTOP -> AccessoryDeviceType.LAPTOP
                COD_COMPUTER_HANDHELD, COD_COMPUTER_PALM -> AccessoryDeviceType.TABLET
                else -> AccessoryDeviceType.PC
            }
            MAJOR_PHONE -> AccessoryDeviceType.PHONE
            MAJOR_IMAGING -> if ((raw and IMAGING_CAMERA_BIT) != 0) AccessoryDeviceType.CAMERA else null
            MAJOR_TOY -> if (cod == COD_TOY_CONTROLLER) AccessoryDeviceType.GAMEPAD else null
            else -> null
        }
    }

    private fun detectFromBroadName(lower: String): AccessoryDeviceType? {
        if (lower.isEmpty()) return null
        if (bookWordRegex.containsMatchIn(lower)) return AccessoryDeviceType.LAPTOP
        if (carWordRegex.containsMatchIn(lower)) return AccessoryDeviceType.CAR
        if (lower.contains("camera") || lower.contains("gopro") || lower.contains("insta360")) {
            return AccessoryDeviceType.CAMERA
        }
        return null
    }
}
