package com.appsfolder.livebridge.data

import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import com.appsfolder.livebridge.liveupdate.DeviceProps
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSystem: Boolean = false,
    val iconBitmap: ImageBitmap? = null
)

data class ConversionLogItem(
    val logKey: String,
    val sourceKey: String,
    val packageName: String,
    val appLabel: String,
    val postedAtMs: Long,
    val title: String,
    val text: String,
    val payloadJson: String
)

data class ConversionLogPageResult(
    val entries: List<ConversionLogItem>,
    val hasMore: Boolean,
    val totalCount: Int
)

data class SourceChannelItem(
    val packageName: String,
    val appLabel: String,
    val channelId: String,
    val name: String,
    val enabled: Boolean
)

data class PromotedAccessState(
    val status: String,
    val apiAvailable: Boolean,
    val settingsAvailable: Boolean
) {
    val granted: Boolean get() = status == "granted"
    val needsPermission: Boolean get() = status == "denied"
}

data class GithubReleaseInfo(
    val version: String,
    val htmlUrl: String,
    val body: String,
    val apkDownloadUrl: String = ""
)

enum class ApkInstallResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED
}

data class DictionaryLanguageOption(
    val id: String,
    val label: String,
    val assetFileName: String
)

data class AppLanguageOption(
    val id: String,
    val label: String,
    val locale: Locale?
)

enum class AppThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun from(raw: String?): AppThemeMode {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == normalized } ?: SYSTEM
        }
    }
}

enum class ConversionPackageMode(val id: String) {
    ALL("all"),
    INCLUDE("include"),
    EXCLUDE("exclude");

    companion object {
        fun from(raw: String?): ConversionPackageMode {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == normalized } ?: ALL
        }
    }
}

data class DeviceInfoSnapshot(
    val manufacturer: String = Build.MANUFACTURER.orEmpty(),
    val brand: String = Build.BRAND.orEmpty(),
    val marketName: String = DeviceProps.marketName(),
    val model: String = DeviceProps.marketName(),
    val rawModel: String = Build.MODEL.orEmpty(),
    val product: String = Build.PRODUCT.orEmpty(),
    val device: String = Build.DEVICE.orEmpty(),
    val board: String = Build.BOARD.orEmpty(),
    val hardware: String = Build.HARDWARE.orEmpty(),
    val bootloader: String = Build.BOOTLOADER.orEmpty(),
    val host: String = Build.HOST.orEmpty(),
    val id: String = Build.ID.orEmpty(),
    val tags: String = Build.TAGS.orEmpty(),
    val type: String = Build.TYPE.orEmpty(),
    val user: String = Build.USER.orEmpty(),
    val fingerprint: String = Build.FINGERPRINT.orEmpty(),
    val display: String = Build.DISPLAY.orEmpty()
) {
    val isPixel: Boolean
        get() {
            val all = "$manufacturer $brand $marketName $model".lowercase(Locale.ROOT)
            return all.contains("google") || all.contains("pixel")
        }

    val isSamsung: Boolean
        get() = "$manufacturer $brand".lowercase(Locale.ROOT).contains("samsung")

    val isAospDevice: Boolean
        get() {
            val all = (
                "$manufacturer $brand $marketName $model $rawModel $product $device " +
                    "$board $hardware $bootloader $host $id $tags $type $user $fingerprint $display"
                ).lowercase(Locale.ROOT)
            val tagsLower = tags.lowercase(Locale.ROOT)
            val hasCustomKeys = tagsLower.contains("test-keys") || tagsLower.contains("dev-keys")
            val customRomMarkers = listOf(
                "lineage", "evolution", "evox", "crdroid", "pixelos", "graphene", "calyx",
                "arrowos", "risingos", "yaap", "derpfest", "paranoid", "aospa", "omnirom",
                "omni", "resurrection", "superior", "cherish", "sparkos", "elixir", "hentaios",
                "aicp", "iodé", "iode", "aosp"
            )
            return isPixel || hasCustomKeys || all.contains("nothing") ||
                all.contains("motorola") || customRomMarkers.any(all::contains)
        }

    val isVivo: Boolean
        get() = listOf(
            manufacturer.trim().lowercase(Locale.ROOT),
            brand.trim().lowercase(Locale.ROOT)
        ).any { it == "vivo" || it == "iqoo" }

    val shouldHideLiveUpdatesPromotion: Boolean
        get() = isSamsung || isAospDevice || isVivo

    val label: String
        get() = marketName.ifBlank { model }.ifBlank { brand }.ifBlank { manufacturer }.ifBlank { "device" }
}

data class TextFilterRuleState(
    val allow: List<String> = emptyList(),
    val deny: List<String> = emptyList(),
    val matchAll: Boolean = false,
    val template: String = ""
)

object LiveBridgeConstants {
    const val PROJECT_GITHUB_URL = "https://github.com/Nessuno6/livebridge"
    const val PROJECT_RELEASES_URL = "https://github.com/Nessuno6/livebridge/releases"
    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/Nessuno6/livebridge/releases/latest"
    const val PROJECT_BUG_REPORT_URL = "https://github.com/Nessuno6/livebridge/issues/new/choose?template=bug_report.yml"
    const val TELEGRAM_URL = "https://t.me/livebridge_dev"
    const val BOOSTY_URL = "https://boosty.to/appsfolder"
    const val DICTIONARY_REMOTE_BASE_URL =
        "https://raw.githubusercontent.com/Nessuno6/livebridge/refs/heads/main/android/app/src/main/assets"

    val DICTIONARY_LANGUAGES = listOf(
        DictionaryLanguageOption("en", "English", "liveupdate_dictionary_en.json"),
        DictionaryLanguageOption("pt-br", "Português (Brasil)", "liveupdate_dictionary_pt-BR.json"),
        DictionaryLanguageOption("ru", "Русский", "liveupdate_dictionary_ru.json"),
        DictionaryLanguageOption("zh", "中文", "liveupdate_dictionary_zh.json"),
        DictionaryLanguageOption("ko", "한국어", "liveupdate_dictionary_ko.json"),
        DictionaryLanguageOption("tr", "Türkçe", "liveupdate_dictionary_tr.json")
    )

    val APP_LANGUAGE_OPTIONS = listOf(
        AppLanguageOption("system", "Auto", null),
        AppLanguageOption("en", "English", Locale.forLanguageTag("en")),
        AppLanguageOption("es", "Español", Locale.forLanguageTag("es")),
        AppLanguageOption("de", "Deutsch", Locale.forLanguageTag("de")),
        AppLanguageOption("ru", "Русский", Locale.forLanguageTag("ru")),
        AppLanguageOption("tr", "Türkçe", Locale.forLanguageTag("tr")),
        AppLanguageOption("pt-BR", "Português (Brasil)", Locale.forLanguageTag("pt-BR")),
        AppLanguageOption("zh-Hans", "简体中文", Locale.forLanguageTag("zh-Hans")),
        AppLanguageOption("zh-Hant", "繁體中文", Locale.forLanguageTag("zh-Hant")),
        AppLanguageOption("ko", "한국어", Locale.forLanguageTag("ko"))
    )

    val DICTIONARY_WORD_FIELDS = listOf(
        "otp_strong_triggers",
        "progress_words",
        "weather_words",
        "weather_package_hints",
        "known_navigation_packages",
        "navigation_package_markers",
        "vpn_package_markers",
        "order_context_hints",
        "food_words",
        "food_packages",
        "taxi_words",
        "taxi_packages"
    )
}

object VersionCompare {
    private val versionRegex = Regex("""v?\d+(?:\.\d+){1,3}(?:\+\d+)?""", RegexOption.IGNORE_CASE)

    fun extractParts(input: String): List<Int> {
        val match = versionRegex.find(input.trim()) ?: return emptyList()
        val normalized = match.value.trim().lowercase(Locale.ROOT).removePrefix("v")
        if (normalized.isEmpty()) return emptyList()
        val splitBuild = normalized.split('+')
        val parts = splitBuild.first().split('.').mapNotNull { it.toIntOrNull() }.toMutableList()
        if (parts.isEmpty()) return emptyList()
        if (splitBuild.size > 1) {
            parts.add(splitBuild[1].toIntOrNull() ?: 0)
        }
        return parts
    }

    fun isReleaseNewer(currentVersion: String, latestVersion: String): Boolean {
        val currentParts = extractParts(currentVersion)
        val latestParts = extractParts(latestVersion)
        if (currentParts.isEmpty() || latestParts.isEmpty()) return false
        val maxLen = maxOf(currentParts.size, latestParts.size)
        for (i in 0 until maxLen) {
            val c = if (i < currentParts.size) currentParts[i] else 0
            val l = if (i < latestParts.size) latestParts[i] else 0
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }
}

fun parsePackageRulesSet(raw: String): Set<String> =
    raw.split(',', ';', '\n', '\r', '\t', ' ')
        .map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotBlank() }
        .toSet()

fun encodePackageRulesSet(packages: Set<String>): String =
    packages.map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()
        .joinToString("\n")

fun parseWordListLines(raw: String): List<String> =
    raw.split('\n', '\r')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

fun validateEditorWords(words: List<String>): Boolean =
    words.size <= 100 && words.all { it.length <= 200 }

fun parseTextFiltersMap(raw: String): MutableMap<String, TextFilterRuleState> {
    val result = linkedMapOf<String, TextFilterRuleState>()
    val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return result
    val keys = obj.keys()
    while (keys.hasNext()) {
        val pkg = keys.next()
        val rule = obj.optJSONObject(pkg) ?: continue
        val allowArr = rule.optJSONArray("allow")
        val denyArr = rule.optJSONArray("deny")
        val allow = if (allowArr != null) (0 until allowArr.length()).mapNotNull { allowArr.optString(it).takeIf(String::isNotBlank) } else emptyList()
        val deny = if (denyArr != null) (0 until denyArr.length()).mapNotNull { denyArr.optString(it).takeIf(String::isNotBlank) } else emptyList()
        val matchAll = rule.optBoolean("all", false)
        val template = rule.optString("template", "")
        result[pkg] = TextFilterRuleState(allow = allow, deny = deny, matchAll = matchAll, template = template)
    }
    return result
}

fun encodeTextFiltersMap(map: Map<String, TextFilterRuleState>): String {
    val root = JSONObject()
    map.forEach { (pkg, state) ->
        if (state.allow.isNotEmpty() || state.deny.isNotEmpty() || state.template.isNotBlank()) {
            root.put(
                pkg,
                JSONObject().apply {
                    put("allow", JSONArray(state.allow))
                    put("deny", JSONArray(state.deny))
                    put("all", state.matchAll)
                    put("template", state.template.trim())
                }
            )
        }
    }
    return root.toString()
}
