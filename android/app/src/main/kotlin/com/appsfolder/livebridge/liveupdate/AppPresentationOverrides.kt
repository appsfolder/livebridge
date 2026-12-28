package com.appsfolder.livebridge.liveupdate

import org.json.JSONObject
import java.util.Locale

internal enum class CompactTextSource(val id: String) {
    TITLE("title"),
    TEXT("text");

    companion object {
        fun from(raw: String?): CompactTextSource {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == normalized } ?: TITLE
        }
    }
}

internal enum class NotificationTitleSource(val id: String) {
    NOTIFICATION_TITLE("notification_title"),
    APP_TITLE("app_title");

    companion object {
        fun from(raw: String?): NotificationTitleSource? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == normalized }
        }
    }
}

internal enum class NotificationContentSource(val id: String) {
    NOTIFICATION_TEXT("notification_text"),
    NOTIFICATION_TITLE("notification_title");

    companion object {
        fun from(raw: String?): NotificationContentSource? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == normalized }
        }
    }
}

internal enum class NotificationIconSource(val id: String) {
    NOTIFICATION("notification"),
    APP("app");

    companion object {
        fun from(raw: String?): NotificationIconSource {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == normalized } ?: NOTIFICATION
        }
    }
}

internal enum class AppNotificationSoundMode(val id: String) {
    DEFAULT("default"),
    CUSTOM("custom"),
    SILENT("silent");

    companion object {
        fun from(raw: String?): AppNotificationSoundMode {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == normalized } ?: DEFAULT
        }
    }
}

internal enum class AppAccentColorMode(val id: String) {
    DEFAULT("default"),
    AUTO("auto"),
    CUSTOM("custom");

    companion object {
        fun from(raw: String?): AppAccentColorMode {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.id == normalized } ?: DEFAULT
        }
    }
}

internal data class AppPresentationOverride(
    val compactTextSource: CompactTextSource = CompactTextSource.TITLE,
    val iconSource: NotificationIconSource = NotificationIconSource.NOTIFICATION,
    val titleSource: NotificationTitleSource? = null,
    val contentSource: NotificationContentSource? = null,
    val removeOriginalMessage: Boolean = true,
    val soundMode: AppNotificationSoundMode = AppNotificationSoundMode.DEFAULT,
    val soundUri: String? = null,
    val accentColorMode: AppAccentColorMode = AppAccentColorMode.DEFAULT,
    val accentColorArgb: Int? = null,
    val interactiveActions: Boolean = true
) {
    fun usesExplicitSources(): Boolean {
        return titleSource != null || contentSource != null
    }

    fun resolvedTitleSource(): NotificationTitleSource {
        return titleSource ?: NotificationTitleSource.NOTIFICATION_TITLE
    }

    fun resolvedContentSource(): NotificationContentSource {
        return contentSource ?: NotificationContentSource.NOTIFICATION_TEXT
    }

    fun normalizedSoundUri(): String? {
        return if (soundMode == AppNotificationSoundMode.CUSTOM) {
            soundUri?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
    }

    fun normalizedAccentColorArgb(): Int? {
        return if (accentColorMode == AppAccentColorMode.CUSTOM) {
            AppAccentColorPolicy.normalizeOpaqueColor(accentColorArgb)
        } else {
            null
        }
    }

    fun isDefault(): Boolean {
        return compactTextSource == CompactTextSource.TITLE &&
                iconSource == NotificationIconSource.NOTIFICATION &&
                resolvedTitleSource() == NotificationTitleSource.NOTIFICATION_TITLE &&
                resolvedContentSource() == NotificationContentSource.NOTIFICATION_TEXT &&
                removeOriginalMessage &&
                soundMode == AppNotificationSoundMode.DEFAULT &&
                normalizedSoundUri() == null &&
                accentColorMode == AppAccentColorMode.DEFAULT &&
                normalizedAccentColorArgb() == null &&
                interactiveActions
    }
}

internal data class AppPresentationOverridesState(
    val defaultOverride: AppPresentationOverride = AppPresentationOverride(),
    val packageOverrides: Map<String, AppPresentationOverride> = emptyMap()
) {
    fun resolve(packageNameLower: String): AppPresentationOverride {
        return packageOverrides[packageNameLower] ?: defaultOverride
    }

    fun isEmpty(): Boolean {
        return defaultOverride.isDefault() && packageOverrides.isEmpty()
    }
}

internal object AppPresentationOverridesCodec {
    private const val KEY_COMPACT_TEXT = "compact_text"
    private const val KEY_ICON_SOURCE = "icon_source"
    private const val KEY_TITLE_SOURCE = "title_source"
    private const val KEY_CONTENT_SOURCE = "content_source"
    private const val KEY_REMOVE_ORIGINAL_MESSAGE = "remove_original_message"
    private const val KEY_SOUND_MODE = "sound_mode"
    private const val KEY_SOUND_URI = "sound_uri"
    private const val KEY_ACCENT_COLOR_MODE = "accent_color_mode"
    private const val KEY_ACCENT_COLOR_ARGB = "accent_color_argb"
    private const val KEY_INTERACTIVE_ACTIONS = "interactive_actions"
    private const val KEY_DEFAULT_OVERRIDE = "__default__"

    fun parse(raw: String?): AppPresentationOverridesState? {
        val normalized = raw?.trim().orEmpty()
        if (normalized.isEmpty()) {
            return AppPresentationOverridesState()
        }

        val root = try {
            JSONObject(normalized)
        } catch (_: Throwable) {
            return null
        }

        val defaultOverride = parseEntry(root.optJSONObject(KEY_DEFAULT_OVERRIDE))
            ?: AppPresentationOverride()
        val values = mutableMapOf<String, AppPresentationOverride>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (key == KEY_DEFAULT_OVERRIDE) {
                continue
            }
            val packageName = key.trim().lowercase(Locale.ROOT)
            if (packageName.isEmpty()) {
                continue
            }
            val entry = parseEntry(root.optJSONObject(key)) ?: continue
            if (entry != defaultOverride) {
                values[packageName] = entry
            }
        }

        return AppPresentationOverridesState(
            defaultOverride = defaultOverride,
            packageOverrides = values
        )
    }

    fun encode(state: AppPresentationOverridesState): String {
        val root = JSONObject()
        if (!state.defaultOverride.isDefault()) {
            root.put(KEY_DEFAULT_OVERRIDE, encodeEntry(state.defaultOverride))
        }
        state.packageOverrides.toSortedMap().forEach { (packageName, entry) ->
            if (entry == state.defaultOverride) {
                return@forEach
            }
            root.put(packageName, encodeEntry(entry))
        }
        return root.toString()
    }

    fun normalizeForStorage(raw: String?): String? {
        val parsed = parse(raw) ?: return null
        return if (parsed.isEmpty()) "" else encode(parsed)
    }

    fun normalizeForDownload(raw: String?): String? {
        val parsed = parse(raw) ?: return null
        return encode(parsed)
    }

    private fun parseEntry(item: JSONObject?): AppPresentationOverride? {
        item ?: return null
        val titleSource = NotificationTitleSource.from(item.optString(KEY_TITLE_SOURCE))
        val contentSource = NotificationContentSource.from(item.optString(KEY_CONTENT_SOURCE))
        val soundMode = AppNotificationSoundMode.from(item.optString(KEY_SOUND_MODE))
        val soundUri = item.optString(KEY_SOUND_URI, "").trim().takeIf {
            soundMode == AppNotificationSoundMode.CUSTOM && it.isNotEmpty()
        }
        val accentColorMode = AppAccentColorMode.from(item.optString(KEY_ACCENT_COLOR_MODE))
        val rawAccentColor = if (item.has(KEY_ACCENT_COLOR_ARGB) && !item.isNull(KEY_ACCENT_COLOR_ARGB)) {
            when (val raw = item.opt(KEY_ACCENT_COLOR_ARGB)) {
                is Number -> AppAccentColorPolicy.normalizeOpaqueColor(raw.toInt())
                is String -> AppAccentColorPolicy.parseHexColor(raw)
                else -> null
            }
        } else {
            null
        }
        val effectiveColorMode = if (accentColorMode == AppAccentColorMode.CUSTOM && rawAccentColor == null) {
            AppAccentColorMode.DEFAULT
        } else {
            accentColorMode
        }
        return AppPresentationOverride(
            compactTextSource = if (titleSource != null || contentSource != null) {
                CompactTextSource.TITLE
            } else {
                CompactTextSource.from(item.optString(KEY_COMPACT_TEXT))
            },
            iconSource = NotificationIconSource.from(item.optString(KEY_ICON_SOURCE)),
            titleSource = titleSource,
            contentSource = contentSource,
            removeOriginalMessage = item.optBoolean(KEY_REMOVE_ORIGINAL_MESSAGE, true),
            soundMode = if (soundMode == AppNotificationSoundMode.CUSTOM && soundUri == null) {
                AppNotificationSoundMode.DEFAULT
            } else {
                soundMode
            },
            soundUri = soundUri,
            accentColorMode = effectiveColorMode,
            accentColorArgb = if (effectiveColorMode == AppAccentColorMode.CUSTOM) rawAccentColor else null,
            interactiveActions = item.optBoolean(KEY_INTERACTIVE_ACTIONS, true)
        )
    }

    private fun encodeEntry(entry: AppPresentationOverride): JSONObject {
        return JSONObject().apply {
            put(KEY_ICON_SOURCE, entry.iconSource.id)
            put(KEY_REMOVE_ORIGINAL_MESSAGE, entry.removeOriginalMessage)
            if (entry.usesExplicitSources()) {
                put(KEY_TITLE_SOURCE, entry.resolvedTitleSource().id)
                put(KEY_CONTENT_SOURCE, entry.resolvedContentSource().id)
            } else {
                put(KEY_COMPACT_TEXT, entry.compactTextSource.id)
            }
            if (entry.soundMode != AppNotificationSoundMode.DEFAULT) {
                put(KEY_SOUND_MODE, entry.soundMode.id)
                entry.normalizedSoundUri()?.let { put(KEY_SOUND_URI, it) }
            }
            if (entry.accentColorMode != AppAccentColorMode.DEFAULT) {
                put(KEY_ACCENT_COLOR_MODE, entry.accentColorMode.id)
                entry.normalizedAccentColorArgb()?.let {
                    put(KEY_ACCENT_COLOR_ARGB, AppAccentColorPolicy.formatHexRgb(it))
                }
            }
            if (!entry.interactiveActions) {
                put(KEY_INTERACTIVE_ACTIONS, false)
            }
        }
    }
}

internal object AppPresentationOverridesLoader {
    @Volatile
    private var cachedRaw: String? = null

    @Volatile
    private var cachedOverrides: AppPresentationOverridesState = AppPresentationOverridesState()

    fun get(prefs: ConverterPrefs): AppPresentationOverridesState {
        val raw = prefs.getAppPresentationOverridesRaw()
        cachedOverrides.let { existing ->
            if (cachedRaw == raw) {
                return existing
            }
        }

        synchronized(this) {
            cachedOverrides.let { existing ->
                if (cachedRaw == raw) {
                    return existing
                }
            }

            val parsed = AppPresentationOverridesCodec.parse(raw) ?: AppPresentationOverridesState()
            cachedRaw = raw
            cachedOverrides = parsed
            return parsed
        }
    }

    fun invalidate() {
        synchronized(this) {
            cachedRaw = null
            cachedOverrides = AppPresentationOverridesState()
        }
    }
}
