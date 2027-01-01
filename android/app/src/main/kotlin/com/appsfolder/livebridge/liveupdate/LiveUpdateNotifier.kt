package com.appsfolder.livebridge.liveupdate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.icu.text.BreakIterator
import android.media.MediaMetadata
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.ui.oneui.AppIcons
import com.appsfolder.livebridge.wear.WearBridge
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

object LiveUpdateNotifier {
    const val CHANNEL_ID = "livebridge_promoted_updates"
    private const val TWO_GIS_PACKAGE = "ru.dublgis.dgismobile"

    private const val CHANNEL_NAME = "LiveBridge Updates"
    private const val TAG = "LiveUpdateNotifier"
    private const val MAX_MIRRORED_ACTIONS = 3
    private const val OTP_REPEAT_SUPPRESS_MS = 60_000L
    private const val OTP_AUTOCOPY_COPIED_SHOW_DELAY_MS = 1_000L
    private const val OTP_AUTOCOPY_COPIED_SHOW_DURATION_MS = 1_500L
    private const val CALL_DURATION_REFRESH_MS = 1_000L
    private const val SMART_ISLAND_ANIMATION_MIN_DELAY_MS = 2_000L
    private const val SMART_ISLAND_ANIMATION_MAX_DELAY_MS = 3_000L
    private const val SMART_ISLAND_TOKEN_MAX_LENGTH = 20
    private const val PROGRAMMATIC_MIRROR_CANCEL_GRACE_MS = 2_000L
    private const val FOOD_DELIVERY_AGGREGATE_ENTITY = "delivery"
    private const val LOCKSCREEN_CONTENT_HIDDEN_TEXT = "Content hidden"

    private val OTP_CODE_LENGTH = 4..8
    private val NATIVE_IN_CALL_PACKAGES = setOf(
        "com.samsung.android.incallui",
        "com.samsung.android.dialer",
        "com.samsung.android.app.telephonyui",
        "com.android.incallui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.google.android.apps.dialer"
    )
    private val DISCORD_PACKAGES = setOf(
        "com.discord",
        "com.discord.alpha",
        "com.discord.beta",
        "com.discord.canary",
        "com.hammerandchisel.discord"
    )
    private val FALLBACK_PRIVACY_REDACTION_PLACEHOLDERS = setOf(
        "sensitive content hidden",
        "content hidden",
        "unlock to view"
    )
    private val externalDeviceDebuggingPattern = Regex(
        """(\badb\b|android\s+debug\s+bridge|usb\s+debug(?:ging)?|wireless\s+debug(?:ging)?|\bdebug(?:ging|ger)?\b|developer\s+options?|usb[-\s]?отладк\p{L}*|беспровод\p{L}*\s+отладк\p{L}*|отладк\p{L}*|параметр\p{L}*\s+разработчик\p{L}*)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val mediaProgressOnlyPattern = Regex("""^\d{1,3}\s*%$""")
    private val callDurationPattern = Regex("""(?<![\d:+-])(?:\d{1,2}:)?\d{1,2}:\d{2}(?!\d)""")
    private val callIncomingTextPattern = Regex(
        """(^|\s)(incoming|ringing|\u0432\u0445\u043e\u0434\u044f\u0449\p{L}*|\u0437\u0432\u043e\u043d\u0438\u0442|\u6765\u7535|\u4f86\u96fb)(\s|$)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val callDialingTextPattern = Regex(
        """^\s*(calling|dialing|\u043d\u0430\u0431\u043e\u0440|\u0432\u044b\u0437\u044b\u0432\u0430\u044e|\u0441\u043e\u0435\u0434\u0438\u043d\u0435\u043d\u0438\u0435)\b.*""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val callAnswerActionPattern = Regex(
        """(answer|accept|decline|reject|\u043f\u0440\u0438\u043d\u044f\u0442\u044c|\u043e\u0442\u0432\u0435\u0442\u0438\u0442\u044c|\u043e\u0442\u043a\u043b\u043e\u043d\u0438\u0442\u044c|\u63a5\u542c|\u62d2\u7edd|\u63a5\u807d|\u62d2\u7d55)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val callEndActionPattern = Regex(
        """(^|\s)(end|end\s*call|hang\s*up|hangup|disconnect|leave|\u0437\u0430\u0432\u0435\u0440\u0448\p{L}*|\u043e\u0442\u0431\u043e\u0439|\u0441\u0431\u0440\u043e\u0441\u0438\u0442\u044c|\u043e\u0442\u043a\u043b\u044e\u0447\p{L}*|\u043f\u043e\u043a\u0438\u043d\u0443\u0442\u044c|\u6302\u65ad|\u639b\u65b7|\u7ed3\u675f|\u7d50\u675f|encerrar|terminar)(\s|$)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val callActiveTextPattern = Regex(
        """((?:ongoing|active).{0,40}\bcall\b|call\s+in\s+progress|on\s+call|in\s+call|(?:voice|\u0433\u043e\u043b\u043e\u0441\u043e\u0432\p{L}*(?:\s+\u0441\u0432\u044f\u0437\p{L}*)?).{0,60}(?:connected|\u043f\u043e\u0434\u043a\u043b\u044e\u0447\p{L}*)|\u0440\u0430\u0437\u0433\u043e\u0432\u043e\u0440|\u0438\u0434[\u0435\u0451]\u0442\s+\u0437\u0432\u043e\u043d\u043e\u043a|\u0442\u0435\u043a\u0443\u0449\u0438\u0439\s+\u0437\u0432\u043e\u043d\u043e\u043a|\u901a\u8bdd\u4e2d|\u901a\u8a71\u4e2d)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val callEndedTextPattern = Regex(
        """(call\s+(?:ended|finished|disconnected)|(?:missed|declined|rejected|completed)\s+(?:voice\s+|video\s+)?call|звонок\s+(?:завершен|окончен|пропущен|отклонен)|пропущенный\s+(?:аудио|\u0432идео)?\s*звонок|通话结束|通話結束|未接来电|未接來電)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val callContextTextPattern = Regex(
        """(\bcall\b|\bvoice\s+(?:chat|channel|connection|connected)\b|\u0433\u043e\u043b\u043e\u0441\u043e\u0432\p{L}*(?:\s+\u0441\u0432\u044f\u0437\p{L}*)?|\u0437\u0432\u043e\u043d\u043e\u043a|\u0432\u044b\u0437\u043e\u0432|\u0440\u0430\u0437\u0433\u043e\u0432\u043e\u0440|\u901a\u8bdd|\u901a\u8a71)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val discordVoiceConnectedPattern = Regex(
        """(\bvoice\s+(?:connected|connection|channel)\b|\u0433\u043e\u043b\u043e\u0441\u043e\u0432\p{L}*(?:\s+\u0441\u0432\u044f\u0437\p{L}*)?\s+\u043f\u043e\u0434\u043a\u043b\u044e\u0447\p{L}*)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val weatherCelsiusPattern =
        Regex("""(?:°\s*[cс](?!\p{L})|℃)""", setOf(RegexOption.IGNORE_CASE))
    private val weatherFahrenheitPattern =
        Regex("""(?:°\s*[fф](?!\p{L})|℉)""", setOf(RegexOption.IGNORE_CASE))
    private val explicitOrderEntityPrefixPattern = Regex(
        """(?:#|№|\border\b|\btrip\b|\bride\b|заказ|поездк|订单|訂單|行程)""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private const val MEDIA_SYMBOL_PLAY = "\u25B6\uFE0E"
    private const val MEDIA_SYMBOL_PAUSE = "\u2016\uFE0E"
    private const val MEDIA_SYMBOL_PREVIOUS = "\u23EE\uFE0E"
    private const val MEDIA_SYMBOL_NEXT = "\u23ED\uFE0E"
    private val transparentActionIcon by lazy {
        IconCompat.createWithBitmap(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888))
    }
    private val progressColor = 0xFF387AFF.toInt() // ONEUI-OK: LiveBridge One UI accent blue
    private val FINISHED_TRANSFER_REGEX = Regex(
        """\b(download(?:ed|s?\s+complete[d]?)|upload(?:ed|s?\s+complete[d]?)|transfer\s+complete[d]?|install(?:ed|ation\s+complete[d]?)|update[d]?\s+complete[d]?|finished|completed|done|failed|cancell?ed|aborted|disconnected)\b""",
        RegexOption.IGNORE_CASE
    )
    private val CONNECTING_STATE_REGEX = Regex(
        """\b(connecting|pairing|reconnecting|searching)\b|연결\s*중|подключение|连接中|連接中|conectando""",
        RegexOption.IGNORE_CASE
    )
    private val animationHandler = NotificationProcessing.handler
    @Volatile
    private var lastAppContext: Context? = null
    private var channelSignature: String? = null
    private var channelsCheckedAt = 0L

    private val stateLock = Any()
    private val sbnToAggregateKey = mutableMapOf<String, String>()
    private val aggregateStates = mutableMapOf<String, AggregateState>()
    private val sbnToOtpAggregateKey = mutableMapOf<String, String>()
    private val sbnToOtpSourceKey = mutableMapOf<String, String>()
    private val otpSourceStates = mutableMapOf<String, OtpSourceState>()
    private val otpAggregateStates = mutableMapOf<String, OtpAggregateState>()
    private val otpAnimationGenerations = mutableMapOf<String, Long>()
    private val smartAnimationGenerations = mutableMapOf<String, Long>()
    private val smartAnimationStates = mutableMapOf<String, SmartAnimationState>()
    private val callMirrorStates = mutableMapOf<String, CallMirrorState>()
    private val mirrorKeysByNotificationId = mutableMapOf<Int, String>()
    private val userDismissedMirrorKeys = mutableSetOf<String>()
    private val persistedDismissedMirrors = mutableMapOf<String, PersistedDismissedMirror>()
    private var dismissedStateLoaded = false
    private val suppressAlertForCurrentMirror = ThreadLocal<Boolean>()
    private val sourceContentRevisions = NotificationRevisionPolicy()
    private val programmaticMirrorCancelDeadlines = mutableMapOf<Int, Long>()
    private var callMirrorGenerationCounter = 0L
    private var animationGenerationCounter = 0L
    private val sourceChannelSoundCache = ConcurrentHashMap<String, SourceChannelSoundInfo>()
    private val appIconColorCache = ConcurrentHashMap<String, Int>()
    private const val NO_EXTRACTED_COLOR = 0

    internal fun recordSourceChannelSound(
        packageName: String,
        channelId: String?,
        channel: NotificationChannel?
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || channel == null) return
        val pkgLower = packageName.trim().lowercase(Locale.ROOT)
        if (pkgLower.isEmpty()) return
        val key = "$pkgLower|${channelId?.trim().orEmpty()}"
        val rawSound = channel.sound?.takeIf { it != Uri.EMPTY && it.toString().isNotBlank() }
        val importance = channel.importance
        val audible = importance >= NotificationManager.IMPORTANCE_DEFAULT && rawSound != null
        val vibrating = importance >= NotificationManager.IMPORTANCE_DEFAULT && channel.shouldVibrate()
        sourceChannelSoundCache[key] = SourceChannelSoundInfo(
            soundUri = rawSound,
            isAudible = audible,
            hasVibration = vibrating
        )
    }

    private fun ensurePerAppChannel(
        context: Context,
        packageName: String,
        appName: String,
        soundUri: Uri?,
        vibrating: Boolean
    ): String {
        val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val effectiveSoundUri = soundUri?.takeIf { it != Uri.EMPTY && it.toString().isNotBlank() } ?: defaultUri
        val channelId = PerAppSoundPolicy.channelId(packageName, effectiveSoundUri?.toString(), vibrating)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return channelId

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val groupName = NativeAppStrings.text(
            context,
            "Per-app sounds",
            "Звуки приложений",
            "Sonidos por app",
            "App-Töne"
        )
        runCatching {
            manager.createNotificationChannelGroup(
                NotificationChannelGroup(PerAppSoundPolicy.CHANNEL_GROUP_ID, groupName)
            )
        }

        val displayName = appName.trim().ifEmpty { packageName }
        val descriptionText = NativeAppStrings.text(
            context,
            "Live updates from $displayName",
            "Живые уведомления из $displayName",
            "Actualizaciones en vivo de $displayName",
            "Live-Updates von $displayName"
        )
        val lockscreenVisibility = mirrorChannelLockscreenVisibility(context)
        val existing = manager.getNotificationChannel(channelId)
        if (existing != null) {
            val needsUpdate = existing.name?.toString() != displayName ||
                existing.description != descriptionText ||
                existing.lockscreenVisibility != lockscreenVisibility ||
                existing.group != PerAppSoundPolicy.CHANNEL_GROUP_ID
            if (needsUpdate) {
                existing.name = displayName
                existing.description = descriptionText
                existing.lockscreenVisibility = lockscreenVisibility
                existing.group = PerAppSoundPolicy.CHANNEL_GROUP_ID
                runCatching { manager.createNotificationChannel(existing) }
            }
            return channelId
        }

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val created = NotificationChannel(
            channelId,
            displayName,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            group = PerAppSoundPolicy.CHANNEL_GROUP_ID
            description = descriptionText
            enableVibration(vibrating)
            setSound(effectiveSoundUri, audioAttrs)
            this.lockscreenVisibility = lockscreenVisibility
        }
        val createResult = runCatching { manager.createNotificationChannel(created) }
        if (createResult.isFailure && effectiveSoundUri != defaultUri) {
            created.setSound(defaultUri, audioAttrs)
            runCatching { manager.createNotificationChannel(created) }
        }

        // Remove obsolete channel revisions for this package so Android Settings stays clean.
        val pkgPrefix = PerAppSoundPolicy.channelPrefixForPackage(packageName)
        runCatching {
            manager.notificationChannels
                .filter { it.id.startsWith(pkgPrefix) && it.id != channelId }
                .forEach { old -> runCatching { manager.deleteNotificationChannel(old.id) } }
        }
        return channelId
    }

    private fun resolveEffectiveMirrorChannel(
        context: Context,
        sbn: StatusBarNotification,
        appName: String,
        mirrorChannel: MirrorNotificationChannel,
        appPresentationOverride: AppPresentationOverride,
        perAppSoundEnabled: Boolean,
        globalSoundEnabled: Boolean,
        globalVibrationEnabled: Boolean
    ): ResolvedMirrorChannel {
        val pkgLower = sbn.packageName.trim().lowercase(Locale.ROOT)
        val sourceChannelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            sbn.notification.channelId?.trim().orEmpty()
        } else {
            ""
        }
        val sourceInfo = sourceChannelSoundCache["$pkgLower|$sourceChannelId"]
        val decision = PerAppSoundPolicy.resolve(
            override = appPresentationOverride,
            isCallChannel = mirrorChannel == MirrorNotificationChannel.CALLS,
            perAppSoundEnabled = perAppSoundEnabled,
            globalSoundEnabled = globalSoundEnabled,
            globalVibrationEnabled = globalVibrationEnabled,
            hasSourceSoundInfo = sourceInfo != null,
            sourceIsAudible = sourceInfo?.isAudible == true,
            sourceHasVibration = sourceInfo?.hasVibration == true,
            sourceSoundUri = sourceInfo?.soundUri?.toString()
        )
        if (decision.usePerAppChannel) {
            val uri = decision.soundUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            val perAppId = ensurePerAppChannel(
                context = context,
                packageName = sbn.packageName,
                appName = appName,
                soundUri = uri,
                vibrating = decision.vibrating
            )
            return ResolvedMirrorChannel(
                channelId = perAppId,
                audible = decision.audible,
                vibrating = decision.vibrating
            )
        }
        return ResolvedMirrorChannel(
            channelId = mirrorChannel.id(decision.audible, decision.vibrating),
            audible = decision.audible,
            vibrating = decision.vibrating
        )
    }

    @Synchronized
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }

        val prefs = ConverterPrefs(context)
        val soundEnabled = prefs.getConvertedNotificationSoundEnabled()
        val vibrationEnabled = prefs.getConvertedNotificationVibrationEnabled()
        val signature = "${NativeAppStrings.language(context)}|${prefs.getHideLockscreenContentEnabled()}|$soundEnabled|$vibrationEnabled"
        val now = SystemClock.elapsedRealtime()
        if (signature == channelSignature && now - channelsCheckedAt < 60_000L) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        MirrorNotificationChannel.entries.forEach { channel ->
            ensureMirrorChannel(manager, context, channel, audible = false, vibrating = false)
            if (soundEnabled || vibrationEnabled) {
                ensureMirrorChannel(manager, context, channel, soundEnabled, vibrationEnabled)
            }
        }
        channelSignature = signature
        channelsCheckedAt = now
    }

    private fun ensureMirrorChannel(
        manager: NotificationManager,
        context: Context,
        channel: MirrorNotificationChannel,
        audible: Boolean,
        vibrating: Boolean
    ) {
        val lockscreenVisibility = mirrorChannelLockscreenVisibility(context)
        val channelId = channel.id(audible, vibrating)
        val current = manager.getNotificationChannel(channelId)
        if (current == null) {
            manager.createNotificationChannel(createChannel(context, channel, audible, vibrating))
            return
        }

        val channelText = mirrorChannelText(context, channel, audible, vibrating)
        val shouldUpdate =
            current.name?.toString() != channelText.name ||
                    current.description != channelText.description ||
                    current.lockscreenVisibility != lockscreenVisibility
        if (!shouldUpdate) {
            return
        }

        current.name = channelText.name
        current.description = channelText.description
        current.lockscreenVisibility = lockscreenVisibility
        manager.createNotificationChannel(current)
    }

    private fun createChannel(
        context: Context,
        channel: MirrorNotificationChannel,
        audible: Boolean,
        vibrating: Boolean
    ): NotificationChannel {
        val channelText = mirrorChannelText(context, channel, audible, vibrating)
        return NotificationChannel(
            channel.id(audible, vibrating),
            channelText.name,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = channelText.description
            enableVibration(vibrating)
            if (audible) {
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            } else {
                setSound(null, null)
            }
            lockscreenVisibility = mirrorChannelLockscreenVisibility(context)
        }
    }

    private fun mirrorChannelLockscreenVisibility(context: Context): Int {
        return if (ConverterPrefs(context).getHideLockscreenContentEnabled()) {
            Notification.VISIBILITY_SECRET
        } else {
            Notification.VISIBILITY_PUBLIC
        }
    }

    fun clearRuntimeState() {
        LiveUpdateNotificationListenerService.invalidateSnapshotCache()
        synchronized(stateLock) {
            sbnToAggregateKey.clear()
            aggregateStates.clear()
            sbnToOtpAggregateKey.clear()
            sbnToOtpSourceKey.clear()
            otpSourceStates.clear()
            otpAggregateStates.clear()
            otpAnimationGenerations.clear()
            smartAnimationGenerations.clear()
            smartAnimationStates.clear()
            callMirrorStates.clear()
            mirrorKeysByNotificationId.clear()
            userDismissedMirrorKeys.clear()
            persistedDismissedMirrors.clear()
            sourceContentRevisions.clear()
            programmaticMirrorCancelDeadlines.clear()
        }
        lastAppContext?.let(DismissedMirrorStore::clear)
        MirrorActionHelper.clearAll()
    }

    fun cancelCallMirrors(context: Context): Int {
        val manager = NotificationManagerCompat.from(context)
        val stateNotificationIds = synchronized(stateLock) {
            val keys = callMirrorStates.keys.toList()
            callMirrorStates.clear()
            keys.map(::mirrorIdForKey)
        }
        val activeNotificationIds = runCatching {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return@runCatching emptyList()
            notificationManager.activeNotifications
                .filter {
                    MirrorNotificationChannel.CALLS.matches(it.notification.channelId) ||
                        it.notification.category == Notification.CATEGORY_CALL
                }
                .map { it.id }
        }.getOrDefault(emptyList())
        val notificationIds = (stateNotificationIds + activeNotificationIds).distinct()
        notificationIds.forEach { notificationId ->
            cancelMirroredNotification(manager, notificationId)
        }
        return notificationIds.size
    }

    fun maybeMirror(
        context: Context,
        prefs: ConverterPrefs,
        sbn: StatusBarNotification,
        suppressAlert: Boolean = false
    ): MirrorResult {
        ensureChannel(context)
        ensureDismissedStateLoaded(context)
        suppressAlertForCurrentMirror.set(suppressAlert)
        return try {
            maybeMirrorInternal(context, prefs, sbn)
        } finally {
            suppressAlertForCurrentMirror.set(false)
        }
    }

    private fun maybeMirrorInternal(context: Context, prefs: ConverterPrefs, sbn: StatusBarNotification): MirrorResult {
        val manager = NotificationManagerCompat.from(context)
        if (!prefs.getConverterEnabled()) {
            val staleAggregateIds = synchronized(stateLock) {
                clearAggregateTrackingForSbnKeyLocked(sbn.key)
            }
            staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
            cancelMirroredNotification(manager, mirrorIdForKey(sbn.key))
            return notMirroredResult()
        }
        // An explicit channel exclusion takes precedence over package bypass and smart detection.
        if (!prefs.isSourceChannelAllowed(sbn.packageName, sbn.notification.channelId)) {
            cancelMirrorsForIgnoredSource(manager, sbn)
            return notMirroredResult()
        }
        val sourceText = sourceTextForFiltering(sbn.notification)
        if (!prefs.isNotificationTextAllowed(sbn.packageName, sourceText)) {
            cancelMirrorsForIgnoredSource(manager, sbn)
            return notMirroredResult()
        }
        val persistAfterRevive = synchronized(stateLock) {
            val revivedKeys = sourceContentRevisions.observe(sbn.key, sourceText)
            if (revivedKeys.isNotEmpty()) {
                userDismissedMirrorKeys.removeAll(revivedKeys)
                sbnToAggregateKey[sbn.key]?.let(userDismissedMirrorKeys::remove)
                sbnToOtpAggregateKey[sbn.key]?.let(userDismissedMirrorKeys::remove)
                if (persistedDismissedMirrors.remove(sbn.key) != null) {
                    persistedDismissedMirrors.toMap()
                } else {
                    null
                }
            } else {
                null
            }
        }
        persistAfterRevive?.let { DismissedMirrorStore.save(context, it) }
        if (prefs.getSyncDndEnabled() && isDoNotDisturbActive(context)) {
            val staleAggregateIds = synchronized(stateLock) {
                clearAggregateTrackingForSbnKeyLocked(sbn.key)
            }
            staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
            cancelMirroredNotification(manager, mirrorIdForKey(sbn.key))
            return notMirroredResult()
        }

        return try {
            if (!passesCoreFilters(context.packageName, sbn)) {
                val staleAggregateIds = synchronized(stateLock) {
                    clearAggregateTrackingForSbnKeyLocked(sbn.key)
                }
                staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
                cancelMirroredNotification(manager, mirrorIdForKey(sbn.key))
                return notMirroredResult()
            }
            if (isNativeInCallNotification(sbn)) {
                cancelMirrorsForIgnoredSource(manager, sbn)
                return notMirroredResult()
            }
            val parserDictionary = LiveParserDictionaryLoader.get(context, prefs)
            if (isPrivacyRedactedNotification(sbn.notification, parserDictionary)) {
                return notMirroredResult()
            }
            val appPresentationOverride = AppPresentationOverridesLoader
                .get(prefs)
                .resolve(sbn.packageName.lowercase(Locale.ROOT))
            if (isUserDismissedMirror(sbn.key)) {
                val staleAggregateIds = synchronized(stateLock) {
                    clearAggregateTrackingForSbnKeyLocked(sbn.key)
                }
                staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
                cancelMirroredNotification(manager, mirrorIdForKey(sbn.key))
                return notMirroredResult()
            }
            val source = sbn.notification
            val mediaPlaybackSmartEnabled = prefs.getSmartMediaPlaybackEnabled()
            val bypassesRules = prefs.shouldBypassAllRulesForPackage(sbn.packageName)
            val callMirrorSnapshot = if (prefs.getSmartCallsEnabled()) {
                detectActiveCallMirrorSnapshot(sbn)
            } else {
                null
            }
            if (callMirrorSnapshot != null) {
                if (!bypassesRules &&
                    !passesBaseFilters(prefs, sbn, parserDictionary, mediaPlaybackSmartEnabled)
                ) {
                    val staleAggregateIds = synchronized(stateLock) {
                        clearAggregateTrackingForSbnKeyLocked(sbn.key)
                    }
                    staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
                    cancelMirroredNotification(manager, mirrorIdForKey(sbn.key))
                    return notMirroredResult()
                }
                val staleAggregateIds = synchronized(stateLock) {
                    clearAggregateTrackingForSbnKeyLocked(sbn.key)
                }
                staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
                val callStartedAtWallClockMs = upsertCallMirrorState(
                    context = context,
                    sbn = sbn,
                    appPresentationOverride = appPresentationOverride,
                    snapshot = callMirrorSnapshot
                )
                val notification = buildMirroredNotification(
                    context = context,
                    sbn = sbn,
                    appPresentationOverride = appPresentationOverride,
                    mirrorChannel = MirrorNotificationChannel.CALLS,
                    progressOverride = null,
                    otpOverride = null,
                    smartShortTextOverride = null,
                    requestPromoted = true,
                    allowNavigationIconHeuristics = false,
                    callMirrorActive = true,
                    callChronometerStartWallClockMs = callStartedAtWallClockMs
                )
                notifyWithPromotionFallback(
                    context = context,
                    manager = manager,
                    notificationId = mirrorIdForKey(sbn.key),
                    mirrorKey = sbn.key,
                    promotedNotification = notification,
                    sbn = sbn,
                    appPresentationOverride = appPresentationOverride,
                    mirrorChannel = MirrorNotificationChannel.CALLS,
                    progressOverride = null,
                    otpOverride = null,
                    smartShortTextOverride = null,
                    allowNavigationIconHeuristics = false,
                    callMirrorActive = true,
                    callChronometerStartWallClockMs = callStartedAtWallClockMs
                )
                return mirroredResult()
            } else if (source.category == Notification.CATEGORY_CALL) {
                val staleAggregateIds = synchronized(stateLock) {
                    clearAggregateTrackingForSbnKeyLocked(sbn.key)
                }
                staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
                cancelMirroredNotification(manager, mirrorIdForKey(sbn.key))
                return notMirroredResult()
            }
            if (bypassesRules) {
                val staleAggregateIds = synchronized(stateLock) {
                    clearAggregateTrackingForSbnKeyLocked(sbn.key)
                }
                staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }

                val notification = buildMirroredNotification(
                    context = context,
                    sbn = sbn,
                    appPresentationOverride = appPresentationOverride,
                    mirrorChannel = MirrorNotificationChannel.BYPASS,
                    progressOverride = null,
                    otpOverride = null,
                    smartShortTextOverride = null,
                    requestPromoted = true,
                    allowNavigationIconHeuristics = false
                )
                notifyWithPromotionFallback(
                    context = context,
                    manager = manager,
                    notificationId = mirrorIdForKey(sbn.key),
                    mirrorKey = sbn.key,
                    promotedNotification = notification,
                    sbn = sbn,
                    appPresentationOverride = appPresentationOverride,
                    mirrorChannel = MirrorNotificationChannel.BYPASS,
                    progressOverride = null,
                    otpOverride = null,
                    smartShortTextOverride = null,
                    allowNavigationIconHeuristics = false
                )
                return mirroredResult()
            }
            if (!passesBaseFilters(prefs, sbn, parserDictionary, mediaPlaybackSmartEnabled)) {
                val staleAggregateIds = synchronized(stateLock) {
                    clearAggregateTrackingForSbnKeyLocked(sbn.key)
                }
                staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
                cancelMirroredNotification(manager, mirrorIdForKey(sbn.key))
                return notMirroredResult()
            }
            val nativeProgressEnabled = prefs.getOnlyWithProgress()
            val hasNativeProgress = nativeProgressEnabled &&
                    hasEffectiveProgress(sbn.packageName, source)
            val animatedIslandEnabled = prefs.getAnimatedIslandEnabled()
            val isMediaPlaybackNotification = mediaPlaybackSmartEnabled &&
                    isLikelyMediaPlaybackNotification(source)
            val mediaPlaybackSnapshot = if (isMediaPlaybackNotification) {
                extractMediaPlaybackSnapshot(
                    context = context,
                    notification = source,
                    sourcePackageName = sbn.packageName
                )
            } else {
                null
            }

            val otpMatch = if (!isMediaPlaybackNotification &&
                !hasNativeProgress &&
                prefs.getOtpDetectionEnabled() &&
                prefs.isOtpPackageAllowed(sbn.packageName)
            ) {
                detectOtpCode(sbn.packageName, source, parserDictionary)
            } else {
                null
            }

            val smartMatch = if (!isMediaPlaybackNotification &&
                otpMatch == null &&
                prefs.getSmartStatusDetectionEnabled()
            ) {
                detectSmartStage(
                    packageName = sbn.packageName,
                    source = source,
                    parserDictionary = parserDictionary,
                    taxiEnabled = prefs.getSmartTaxiEnabled(),
                    deliveryEnabled = prefs.getSmartDeliveryEnabled(),
                    navigationEnabled = prefs.getSmartNavigationEnabled(),
                    weatherEnabled = prefs.getSmartWeatherEnabled(),
                    externalDevicesEnabled = prefs.getSmartExternalDevicesEnabled(),
                    externalDevicesIgnoreDebugging = prefs.getSmartExternalDevicesIgnoreDebugging(),
                    vpnEnabled = prefs.getSmartVpnEnabled(),
                    smartPackageAllowed = prefs.isSmartPackageAllowed(sbn.packageName),
                    hasNativeProgress = hasNativeProgress
                )
            } else {
                null
            }

            val textProgressMatch = if (!isMediaPlaybackNotification &&
                !hasNativeProgress &&
                otpMatch == null &&
                (smartMatch == null ||
                    smartRuleIdFromAggregateKey(smartMatch.aggregateKey) != "external_device" ||
                    TransferProgressPolicy.isActiveTransferOrUpdateContext(sourceText)) &&
                prefs.getTextProgressEnabled()
            ) {
                detectTextProgress(
                    packageName = sbn.packageName,
                    source = source,
                    parserDictionary = parserDictionary
                )
            } else {
                null
            }

            val shouldSuppressNonTrafficVpn = !isMediaPlaybackNotification &&
                    otpMatch == null &&
                    smartMatch == null &&
                    textProgressMatch == null &&
                    prefs.getSmartVpnEnabled() &&
                    shouldSuppressVpnWithoutTraffic(
                        packageName = sbn.packageName,
                        source = source,
                        parserDictionary = parserDictionary
                    )
            if (shouldSuppressNonTrafficVpn) {
                val staleAggregateIds = synchronized(stateLock) {
                    clearAggregateTrackingForSbnKeyLocked(sbn.key)
                }
                staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
                cancelMirroredNotification(manager, mirrorIdForKey(sbn.key))
                return notMirroredResult()
            }

            when {
                isMediaPlaybackNotification -> {
                    val staleAggregateIds = synchronized(stateLock) {
                        clearAggregateTrackingForSbnKeyLocked(sbn.key)
                    }
                    staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }

                    val mediaProgressOverride = mediaPlaybackSnapshot?.toProgressOverride()
                    val mediaShortText = mediaPlaybackSnapshot?.let(::buildMediaPlaybackShortText)
                    val mediaTitle = mediaPlaybackSnapshot?.title
                    val mediaText = mediaPlaybackSnapshot?.artist
                    val mediaLargeIcon = mediaPlaybackSnapshot?.albumArt
                    val notification = buildMirroredNotification(
                        context = context,
                        sbn = sbn,
                        appPresentationOverride = appPresentationOverride,
                        mirrorChannel = MirrorNotificationChannel.MEDIA_PLAYBACK,
                        progressOverride = mediaProgressOverride,
                        otpOverride = null,
                        smartShortTextOverride = mediaShortText,
                        requestPromoted = true,
                        allowNavigationIconHeuristics = false,
                        preferMediaControls = true,
                        mediaPlaybackIsPlaying = mediaPlaybackSnapshot?.isPlaying,
                        titleOverride = mediaTitle,
                        textOverride = mediaText,
                        largeIconOverride = mediaLargeIcon
                    )
                    notifyWithPromotionFallback(
                        context = context,
                        manager = manager,
                        notificationId = mirrorIdForKey(sbn.key),
                        mirrorKey = sbn.key,
                        promotedNotification = notification,
                        sbn = sbn,
                        appPresentationOverride = appPresentationOverride,
                        mirrorChannel = MirrorNotificationChannel.MEDIA_PLAYBACK,
                        progressOverride = mediaProgressOverride,
                        otpOverride = null,
                        smartShortTextOverride = mediaShortText,
                        allowNavigationIconHeuristics = false,
                        preferMediaControls = true,
                        mediaPlaybackIsPlaying = mediaPlaybackSnapshot?.isPlaying,
                        titleOverride = mediaTitle,
                        textOverride = mediaText,
                        largeIconOverride = mediaLargeIcon
                    )
                    mirroredResult()
                }

                otpMatch != null -> {
                    if (isUserDismissedMirror(otpMatch.aggregateKey)) {
                        return notMirroredResult()
                    }
                    val routeState = synchronized(stateLock) {
                        val staleAggregateIds = mutableListOf<Int>()
                        staleAggregateIds.addAll(clearSmartTrackingForSbnKeyLocked(sbn.key))

                        val sourceKey = otpSourceKeyForPackage(sbn.packageName)
                        val sourceState = otpSourceStates[sourceKey]
                        if (sourceState != null &&
                            sourceState.sbnKey != sbn.key &&
                            sbn.postTime < sourceState.postTimeMs
                        ) {
                            staleAggregateIds.addAll(clearOtpTrackingForSbnKeyLocked(sbn.key))
                            OtpRouteState(
                                staleAggregateIds = staleAggregateIds,
                                shouldPublish = false,
                                shouldAutoCopy = false,
                                otpCode = otpMatch.code
                            )
                        } else {
                            staleAggregateIds.addAll(clearOtpTrackingForSourceLocked(sourceKey, sbn.key))

                            val existingOtpAggregateKey = sbnToOtpAggregateKey[sbn.key]
                            if (existingOtpAggregateKey != null && existingOtpAggregateKey != otpMatch.aggregateKey) {
                                staleAggregateIds.addAll(clearOtpTrackingForSbnKeyLocked(sbn.key))
                            }

                            val state = otpAggregateStates.getOrPut(otpMatch.aggregateKey) { OtpAggregateState() }
                            state.activeSbnKeys.add(sbn.key)
                            sbnToOtpAggregateKey[sbn.key] = otpMatch.aggregateKey
                            sbnToOtpSourceKey[sbn.key] = sourceKey
                            otpSourceStates[sourceKey] = OtpSourceState(
                                sbnKey = sbn.key,
                                aggregateKey = otpMatch.aggregateKey,
                                postTimeMs = sbn.postTime
                            )

                            val now = System.currentTimeMillis()
                            val shouldPublish =
                                state.lastRenderedAtMs == 0L ||
                                        now - state.lastRenderedAtMs >= OTP_REPEAT_SUPPRESS_MS
                            if (shouldPublish) {
                                state.lastRenderedAtMs = now
                            }
                            val shouldAutoCopy =
                                prefs.getOtpAutoCopyEnabled() &&
                                        shouldAutoCopyOtpLocked(state, otpMatch.code)
                            OtpRouteState(
                                staleAggregateIds = staleAggregateIds,
                                shouldPublish = shouldPublish,
                                shouldAutoCopy = shouldAutoCopy,
                                otpCode = otpMatch.code
                            )
                        }
                    }
                    routeState.staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }

                    if (routeState.shouldPublish) {
                        val notification = buildMirroredNotification(
                            context = context,
                            sbn = sbn,
                            appPresentationOverride = appPresentationOverride,
                            mirrorChannel = MirrorNotificationChannel.OTP_CODES,
                            progressOverride = null,
                            otpOverride = otpMatch,
                            smartShortTextOverride = null,
                            requestPromoted = true
                        )
                        notifyWithPromotionFallback(
                            context = context,
                            manager = manager,
                            notificationId = mirrorIdForKey(otpMatch.aggregateKey),
                            mirrorKey = otpMatch.aggregateKey,
                            promotedNotification = notification,
                            sbn = sbn,
                            appPresentationOverride = appPresentationOverride,
                            mirrorChannel = MirrorNotificationChannel.OTP_CODES,
                            progressOverride = null,
                            otpOverride = otpMatch,
                            smartShortTextOverride = null
                        )
                    }
                    if (routeState.shouldAutoCopy) {
                        copyOtpToClipboard(context, routeState.otpCode)
                        if (routeState.shouldPublish) {
                            startOtpAutoCopyAnimation(
                                context = context,
                                manager = manager,
                                sbn = sbn,
                                appPresentationOverride = appPresentationOverride,
                                otpMatch = otpMatch
                            )
                        }
                    }
                    if (routeState.shouldPublish) {
                        mirroredResult(dedupKind = MirrorDedupKind.OTP)
                    } else {
                        notMirroredResult()
                    }
                }

                textProgressMatch != null -> {
                    val staleAggregateIds = synchronized(stateLock) {
                        clearAggregateTrackingForSbnKeyLocked(sbn.key)
                    }
                    staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }

                    val notification = buildMirroredNotification(
                        context = context,
                        sbn = sbn,
                        appPresentationOverride = appPresentationOverride,
                        mirrorChannel = MirrorNotificationChannel.PROGRESS_NOTIFICATIONS,
                        progressOverride = ProgressOverride(
                            value = textProgressMatch.percent,
                            max = 100
                        ),
                        otpOverride = null,
                        smartShortTextOverride = textProgressMatch.shortText,
                        requestPromoted = true
                    )
                    notifyWithPromotionFallback(
                        context = context,
                        manager = manager,
                        notificationId = mirrorIdForKey(sbn.key),
                        mirrorKey = sbn.key,
                        promotedNotification = notification,
                        sbn = sbn,
                        appPresentationOverride = appPresentationOverride,
                        mirrorChannel = MirrorNotificationChannel.PROGRESS_NOTIFICATIONS,
                        progressOverride = ProgressOverride(
                            value = textProgressMatch.percent,
                            max = 100
                        ),
                        otpOverride = null,
                        smartShortTextOverride = textProgressMatch.shortText
                    )
                    mirroredResult(dedupKind = MirrorDedupKind.PROGRESS)
                }

                smartMatch != null -> {
                    if (isUserDismissedMirror(smartMatch.aggregateKey)) {
                        return notMirroredResult()
                    }
                    val routeState = synchronized(stateLock) {
                        val staleAggregateIds = mutableListOf<Int>()
                        staleAggregateIds.addAll(clearOtpTrackingForSbnKeyLocked(sbn.key))

                        val existingSmartAggregateKey = sbnToAggregateKey[sbn.key]
                        if (existingSmartAggregateKey != null &&
                            existingSmartAggregateKey != smartMatch.aggregateKey
                        ) {
                            staleAggregateIds.addAll(clearSmartTrackingForSbnKeyLocked(sbn.key))
                        }

                        val state = aggregateStates.getOrPut(smartMatch.aggregateKey) {
                            AggregateState(smartMatch.stageValue, smartMatch.maxStage)
                        }
                        state.activeSbnKeys.add(sbn.key)
                        state.sourcesBySbnKey[sbn.key] = SmartSourceEntry(
                            stageValue = smartMatch.stageValue,
                            postTimeMs = sbn.postTime,
                            sbn = sbn,
                            compactOrderCode = smartMatch.compactOrderCode
                        )
                        state.maxStageSeen = if (smartMatch.keepHighestStage) {
                            maxOf(state.maxStageSeen, smartMatch.stageValue)
                        } else {
                            smartMatch.stageValue
                        }
                        sbnToAggregateKey[sbn.key] = smartMatch.aggregateKey
                        val sourceEntry = selectSmartSourceEntryLocked(
                            aggregateState = state,
                            keepHighestStage = smartMatch.keepHighestStage
                        )

                        SmartRouteState(
                            staleAggregateIds = staleAggregateIds,
                            stageValue = state.maxStageSeen,
                            stageMax = state.maxStage,
                            compactOrderCode = sourceEntry?.compactOrderCode ?: smartMatch.compactOrderCode,
                            sourceSbn = sourceEntry?.sbn ?: sbn
                        )
                    }
                    routeState.staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
                    val sourceSbn = routeState.sourceSbn
                    val sourceNotification = sourceSbn.notification
                    val smartRuleId = smartRuleIdFromAggregateKey(smartMatch.aggregateKey)
                    val mirrorChannel = mirrorChannelForSmartRule(smartRuleId)
                    val dedupKind = if (isNotificationDedupEligibleSmartRule(smartRuleId)) {
                        MirrorDedupKind.STATUS
                    } else {
                        MirrorDedupKind.NONE
                    }
                    val defaultSmartStatus = smartShortStatusText(
                        context = context,
                        ruleId = smartRuleId,
                        stageValue = routeState.stageValue,
                        parserDictionary = parserDictionary
                    )
                    val vpnTraffic = if (smartRuleId == "vpn") {
                        extractVpnTrafficSpeeds(
                            notification = sourceNotification,
                            fallbackTitle = sourceSbn.packageName,
                            parserDictionary = parserDictionary
                        )
                    } else {
                        null
                    }
                    val smartStatusText = when (smartRuleId) {
                        "navigation" -> extractNavigationDistanceText(
                            notification = sourceNotification,
                            fallbackTitle = sourceSbn.packageName,
                            parserDictionary = parserDictionary
                        ) ?: defaultSmartStatus

                        "weather" -> extractWeatherTemperatureText(
                            notification = sourceNotification,
                            fallbackTitle = sourceSbn.packageName,
                            parserDictionary = parserDictionary
                        ) ?: defaultSmartStatus

                        "external_device" -> {
                            val batteryTitle = sourceNotification.extras
                                .getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                            val batteryBody = collectNotificationText(
                                notification = sourceNotification,
                                fallbackTitle = sourceSbn.packageName,
                                includeRemoteViewTexts = false
                            )
                            AccessoryBatteryPolicy.detect(
                                packageName = sourceSbn.packageName,
                                channelId = sourceNotification.channelId,
                                title = batteryTitle,
                                text = batteryBody
                            )?.shortText ?: extractExternalDeviceStatusText(
                                context = context,
                                notification = sourceNotification,
                                fallbackTitle = sourceSbn.packageName,
                                stageValue = routeState.stageValue,
                                parserDictionary = parserDictionary
                            ) ?: defaultSmartStatus
                        }

                        "vpn" -> formatDominantVpnTrafficText(vpnTraffic) ?: defaultSmartStatus

                        else -> defaultSmartStatus
                    } ?: routeState.compactOrderCode
                    val smartProgressOverride = if (
                        smartRuleId == "weather" ||
                        smartRuleId == "external_device" ||
                        smartRuleId == "vpn"
                    ) {
                        null
                    } else {
                        ProgressOverride(routeState.stageValue, routeState.stageMax)
                    }

                    val notification = buildMirroredNotification(
                        context = context,
                        sbn = sourceSbn,
                        appPresentationOverride = appPresentationOverride,
                        mirrorChannel = mirrorChannel,
                        progressOverride = smartProgressOverride,
                        otpOverride = null,
                        smartShortTextOverride = smartStatusText,
                        smartRuleId = smartRuleId,
                        requestPromoted = true
                    )
                    notifyWithPromotionFallback(
                        context = context,
                        manager = manager,
                        notificationId = mirrorIdForKey(smartMatch.aggregateKey),
                        mirrorKey = smartMatch.aggregateKey,
                        promotedNotification = notification,
                        sbn = sourceSbn,
                        appPresentationOverride = appPresentationOverride,
                        mirrorChannel = mirrorChannel,
                        progressOverride = smartProgressOverride,
                        otpOverride = null,
                        smartShortTextOverride = smartStatusText,
                        smartRuleId = smartRuleId
                    )
                    if (animatedIslandEnabled) {
                        val animatedTokens = buildSmartAnimatedIslandTokens(
                            ruleId = smartRuleId,
                            notification = sourceNotification,
                            fallbackTitle = sourceSbn.packageName,
                            primaryStatus = smartStatusText,
                            compactOrderCode = routeState.compactOrderCode,
                            parserDictionary = parserDictionary
                        )
                        startSmartIslandAnimation(
                            context = context,
                            manager = manager,
                            aggregateKey = smartMatch.aggregateKey,
                            sbn = sourceSbn,
                            appPresentationOverride = appPresentationOverride,
                            mirrorChannel = mirrorChannel,
                            progressOverride = smartProgressOverride,
                            smartRuleId = smartRuleId,
                            tokens = animatedTokens,
                            initialToken = smartStatusText
                        )
                    }
                    mirroredResult(dedupKind = dedupKind, retainOriginal = false)
                }

                hasNativeProgress -> {
                    val staleAggregateIds = synchronized(stateLock) {
                        clearAggregateTrackingForSbnKeyLocked(sbn.key)
                    }
                    staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }

                    val notification = buildMirroredNotification(
                        context = context,
                        sbn = sbn,
                        appPresentationOverride = appPresentationOverride,
                        mirrorChannel = MirrorNotificationChannel.PROGRESS_NOTIFICATIONS,
                        progressOverride = null,
                        otpOverride = null,
                        smartShortTextOverride = null,
                        requestPromoted = true
                    )
                    notifyWithPromotionFallback(
                        context = context,
                        manager = manager,
                        notificationId = mirrorIdForKey(sbn.key),
                        mirrorKey = sbn.key,
                        promotedNotification = notification,
                        sbn = sbn,
                        appPresentationOverride = appPresentationOverride,
                        mirrorChannel = MirrorNotificationChannel.PROGRESS_NOTIFICATIONS,
                        progressOverride = null,
                        otpOverride = null,
                        smartShortTextOverride = null
                    )
                    mirroredResult(dedupKind = MirrorDedupKind.PROGRESS)
                }

                else -> {
                    val staleAggregateIds = synchronized(stateLock) {
                        clearAggregateTrackingForSbnKeyLocked(sbn.key)
                    }
                    staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
                    cancelMirroredNotification(manager, mirrorIdForKey(sbn.key))
                    notMirroredResult()
                }
            }
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to mirror notification: ${sbn.key}", error)
            notMirroredResult(retryNeeded = true)
        }
    }

    private fun sourceTextForFiltering(notification: Notification): String {
        val extras = notification.extras
        return buildList {
            for (key in listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TITLE_BIG, Notification.EXTRA_TEXT,
                Notification.EXTRA_BIG_TEXT, Notification.EXTRA_SUB_TEXT, Notification.EXTRA_SUMMARY_TEXT)) {
                extras.getCharSequence(key)?.toString()?.let(::add)
            }
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { add(it.toString()) }
            Notification.MessagingStyle.Message.getMessagesFromBundleArray(
                extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            ).forEach { it.text?.toString()?.let(::add) }
        }.distinct().joinToString("\n")
    }

    private fun isDoNotDisturbActive(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return false
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return try {
            when (notificationManager.currentInterruptionFilter) {
                NotificationManager.INTERRUPTION_FILTER_NONE,
                NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                NotificationManager.INTERRUPTION_FILTER_ALARMS -> true

                else -> false
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun detectActiveCallMirrorSnapshot(sbn: StatusBarNotification): CallMirrorSnapshot? {
        val source = sbn.notification
        val ongoing = sbn.isOngoing ||
                source.flags and Notification.FLAG_ONGOING_EVENT != 0 ||
                !sbn.isClearable
        if (!ongoing) {
            return null
        }

        val contentTexts = collectCallContentTexts(
            notification = source,
            fallbackTitle = sbn.packageName
        )
        val actionTexts = collectCallActionTexts(source)
        if (contentTexts.any(callEndedTextPattern::containsMatchIn)) {
            return null
        }
        if (hasIncomingOrDialingCallMarker(contentTexts, actionTexts)) {
            return null
        }

        val timeSeed = resolveCallTimeSeed(source, contentTexts)
        val isDiscordVoiceConnection = isDiscordVoiceConnectionNotification(
            sbn = sbn,
            contentTexts = contentTexts,
            actionTexts = actionTexts
        )
        val hasEndCallAction = actionTexts.any(callEndActionPattern::containsMatchIn)
        val hasActiveCallText = contentTexts.any(callActiveTextPattern::containsMatchIn)
        val hasCallContext =
            source.category == Notification.CATEGORY_CALL ||
                    contentTexts.any(callContextTextPattern::containsMatchIn) ||
                    isDiscordVoiceConnection
        if (!hasCallContext) {
            return null
        }
        if (source.category != Notification.CATEGORY_CALL &&
            !hasEndCallAction &&
            !isDiscordVoiceConnection
        ) {
            return null
        }
        if (!timeSeed.hasExplicitSource &&
            !hasEndCallAction &&
            !hasActiveCallText &&
            !isDiscordVoiceConnection
        ) {
            return null
        }

        return CallMirrorSnapshot(
            explicitStartWallClockMs = timeSeed.explicitStartWallClockMs,
            elapsedDurationMs = timeSeed.elapsedDurationMs
        )
    }

    private fun isNativeInCallNotification(sbn: StatusBarNotification): Boolean {
        val packageName = sbn.packageName.lowercase(Locale.ROOT)
        return packageName in NATIVE_IN_CALL_PACKAGES &&
                sbn.notification.category == Notification.CATEGORY_CALL
    }

    private fun isDiscordVoiceConnectionNotification(
        sbn: StatusBarNotification,
        contentTexts: List<String>,
        actionTexts: List<String>
    ): Boolean {
        val packageName = sbn.packageName.lowercase(Locale.ROOT)
        if (packageName !in DISCORD_PACKAGES) {
            return false
        }
        val source = sbn.notification
        val channelId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            source.channelId?.trim().orEmpty()
        } else {
            ""
        }
        val hasVoiceChannel = channelId.equals("mediaConnections", ignoreCase = true)
        val hasVoiceText = contentTexts.any(discordVoiceConnectedPattern::containsMatchIn)
        val hasDisconnectAction = actionTexts.any(callEndActionPattern::containsMatchIn)
        return (hasVoiceChannel || hasVoiceText) && (hasVoiceText || hasDisconnectAction)
    }

    private fun upsertCallMirrorState(
        context: Context,
        sbn: StatusBarNotification,
        appPresentationOverride: AppPresentationOverride,
        snapshot: CallMirrorSnapshot
    ): Long {
        val now = System.currentTimeMillis()
        var scheduleGeneration: Long? = null
        val startedAtWallClockMs = synchronized(stateLock) {
            val existing = callMirrorStates[sbn.key]
            val resolvedStart = resolveCallStartedAtWallClockMs(
                sbn = sbn,
                snapshot = snapshot,
                existingStartedAtWallClockMs = existing?.startedAtWallClockMs,
                nowWallClockMs = now
            )
            if (existing == null) {
                callMirrorGenerationCounter += 1L
                val generation = callMirrorGenerationCounter
                callMirrorStates[sbn.key] = CallMirrorState(
                    sbn = sbn,
                    appPresentationOverride = appPresentationOverride,
                    startedAtWallClockMs = resolvedStart,
                    generation = generation
                )
                scheduleGeneration = generation
            } else {
                existing.sbn = sbn
                existing.appPresentationOverride = appPresentationOverride
                existing.startedAtWallClockMs = resolvedStart
            }
            callMirrorStates[sbn.key]?.startedAtWallClockMs ?: resolvedStart
        }

        scheduleGeneration?.let { generation ->
            scheduleCallMirrorRefresh(
                context = context.applicationContext,
                mirrorKey = sbn.key,
                generation = generation
            )
        }
        return startedAtWallClockMs
    }

    private fun scheduleCallMirrorRefresh(
        context: Context,
        mirrorKey: String,
        generation: Long
    ) {
        animationHandler.postDelayed({
            if (LiveUpdateNotificationListenerService.isSourceNotificationActive(mirrorKey) == false) {
                synchronized(stateLock) {
                    val state = callMirrorStates[mirrorKey]
                    if (state?.generation == generation) {
                        callMirrorStates.remove(mirrorKey)
                    }
                }
                cancelMirroredNotification(
                    NotificationManagerCompat.from(context),
                    mirrorIdForKey(mirrorKey)
                )
                return@postDelayed
            }
            val frame = synchronized(stateLock) {
                val state = callMirrorStates[mirrorKey] ?: return@synchronized null
                if (state.generation != generation || isUserDismissedMirrorLocked(mirrorKey)) {
                    if (state.generation == generation) {
                        callMirrorStates.remove(mirrorKey)
                    }
                    return@synchronized null
                }
                CallMirrorFrame(
                    sbn = state.sbn,
                    appPresentationOverride = state.appPresentationOverride,
                    startedAtWallClockMs = state.startedAtWallClockMs
                )
            } ?: return@postDelayed

            val manager = NotificationManagerCompat.from(context)
            try {
                val notification = buildMirroredNotification(
                    context = context,
                    sbn = frame.sbn,
                    appPresentationOverride = frame.appPresentationOverride,
                    mirrorChannel = MirrorNotificationChannel.CALLS,
                    progressOverride = null,
                    otpOverride = null,
                    smartShortTextOverride = null,
                    requestPromoted = true,
                    allowNavigationIconHeuristics = false,
                    callMirrorActive = true,
                    callChronometerStartWallClockMs = frame.startedAtWallClockMs
                )
                notifyWithPromotionFallback(
                    context = context,
                    manager = manager,
                    notificationId = mirrorIdForKey(mirrorKey),
                    mirrorKey = mirrorKey,
                    promotedNotification = notification,
                    sbn = frame.sbn,
                    appPresentationOverride = frame.appPresentationOverride,
                    mirrorChannel = MirrorNotificationChannel.CALLS,
                    progressOverride = null,
                    otpOverride = null,
                    smartShortTextOverride = null,
                    allowNavigationIconHeuristics = false,
                    callMirrorActive = true,
                    callChronometerStartWallClockMs = frame.startedAtWallClockMs
                )
            } catch (error: Throwable) {
                Log.e(TAG, "Failed call duration mirror update: $mirrorKey", error)
            }

            if (isCallMirrorGenerationCurrent(mirrorKey, generation)) {
                scheduleCallMirrorRefresh(
                    context = context,
                    mirrorKey = mirrorKey,
                    generation = generation
                )
            }
        }, CALL_DURATION_REFRESH_MS)
    }

    private fun isCallMirrorGenerationCurrent(mirrorKey: String, generation: Long): Boolean {
        return synchronized(stateLock) {
            val state = callMirrorStates[mirrorKey] ?: return@synchronized false
            state.generation == generation && !isUserDismissedMirrorLocked(mirrorKey)
        }
    }

    private fun resolveCallStartedAtWallClockMs(
        sbn: StatusBarNotification,
        snapshot: CallMirrorSnapshot,
        existingStartedAtWallClockMs: Long?,
        nowWallClockMs: Long
    ): Long {
        val resolved = when {
            snapshot.explicitStartWallClockMs != null -> snapshot.explicitStartWallClockMs
            snapshot.elapsedDurationMs != null -> nowWallClockMs - snapshot.elapsedDurationMs
            existingStartedAtWallClockMs != null -> existingStartedAtWallClockMs
            sbn.postTime > 0L -> sbn.postTime
            else -> nowWallClockMs
        }
        return resolved.coerceIn(0L, nowWallClockMs)
    }

    private fun resolveCallTimeSeed(
        notification: Notification,
        contentTexts: List<String>
    ): CallTimeSeed {
        resolveCallChronometerStartWallClockMs(notification)?.let { startMs ->
            return CallTimeSeed(
                explicitStartWallClockMs = startMs,
                elapsedDurationMs = null
            )
        }

        val parsedDurationMs = contentTexts
            .asSequence()
            .flatMap { text -> callDurationPattern.findAll(text).map { it.value } }
            .mapNotNull(::parseClockDurationMs)
            .maxOrNull()

        return CallTimeSeed(
            explicitStartWallClockMs = null,
            elapsedDurationMs = parsedDurationMs
        )
    }

    private fun resolveCallChronometerStartWallClockMs(notification: Notification): Long? {
        val extras = notification.extras
        if (!extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)) {
            return null
        }
        if (extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)) {
            return null
        }
        return notification.`when`.takeIf { it > 0L }
    }

    private fun parseClockDurationMs(value: String): Long? {
        val parts = value.split(":")
        if (parts.size !in 2..3) {
            return null
        }
        val numbers = parts.map { it.toLongOrNull() ?: return null }
        val totalSeconds = if (numbers.size == 3) {
            val hours = numbers[0]
            val minutes = numbers[1]
            val seconds = numbers[2]
            if (minutes !in 0..59 || seconds !in 0..59) {
                return null
            }
            hours * 3_600L + minutes * 60L + seconds
        } else {
            val minutes = numbers[0]
            val seconds = numbers[1]
            if (seconds !in 0..59) {
                return null
            }
            minutes * 60L + seconds
        }
        return (totalSeconds * 1_000L).coerceAtLeast(0L)
    }

    private fun hasIncomingOrDialingCallMarker(
        contentTexts: List<String>,
        actionTexts: List<String>
    ): Boolean {
        if (actionTexts.any(callAnswerActionPattern::containsMatchIn)) {
            return true
        }
        return contentTexts.any { text ->
            callIncomingTextPattern.containsMatchIn(text) ||
                    callDialingTextPattern.containsMatchIn(text)
        }
    }

    private fun collectCallActionTexts(notification: Notification): List<String> {
        return notification.actions
            ?.mapNotNull { action -> normalizeNotificationText(action.title) }
            ?.distinct()
            .orEmpty()
    }

    private fun collectCallContentTexts(
        notification: Notification,
        fallbackTitle: String
    ): List<String> {
        val extras = notification.extras
        val parts = mutableListOf<String>()

        fun add(value: CharSequence?) {
            normalizeNotificationText(value)?.let(parts::add)
        }

        add(extras.getCharSequence(Notification.EXTRA_TITLE))
        add(extras.getCharSequence(Notification.EXTRA_TITLE_BIG))
        add(extras.getCharSequence(Notification.EXTRA_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_INFO_TEXT))
        add(notification.tickerText)
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach(::add)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            @Suppress("DEPRECATION")
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                ?.let(Notification.MessagingStyle.Message::getMessagesFromBundleArray)
                ?.forEach { message -> add(message.text) }
        }
        extractRemoteViewTexts(notification).forEach { text -> add(text) }

        if (parts.isEmpty()) {
            parts.add(fallbackTitle)
        }
        return parts.distinct()
    }

    private fun normalizeNotificationText(value: CharSequence?): String? {
        return value
            ?.toString()
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    internal fun trackedSourceKeys(): Set<String> = synchronized(stateLock) {
        val publishedKeys = mirrorKeysByNotificationId.values.toSet()
        buildSet {
            addAll(publishedKeys - aggregateStates.keys - otpAggregateStates.keys)
            sbnToAggregateKey.forEach { (sourceKey, aggregateKey) ->
                if (aggregateKey in publishedKeys) add(sourceKey)
            }
            sbnToOtpAggregateKey.forEach { (sourceKey, aggregateKey) ->
                if (aggregateKey in publishedKeys) add(sourceKey)
            }
        }
    }

    internal fun hasActiveMirrorForSourceKey(sourceKey: String): Boolean {
        if (sourceKey.isBlank()) return false
        return synchronized(stateLock) {
            val publishedKeys = mirrorKeysByNotificationId.values
            sourceKey in publishedKeys ||
                sbnToAggregateKey[sourceKey]?.let { it in publishedKeys } == true ||
                sbnToOtpAggregateKey[sourceKey]?.let { it in publishedKeys } == true
        }
    }

    internal fun isUserDismissed(context: Context, sourceKey: String): Boolean {
        if (sourceKey.isBlank()) return false
        ensureDismissedStateLoaded(context)
        return synchronized(stateLock) {
            isUserDismissedMirrorLocked(sourceKey) ||
                sbnToAggregateKey[sourceKey]?.let(::isUserDismissedMirrorLocked) == true ||
                sbnToOtpAggregateKey[sourceKey]?.let(::isUserDismissedMirrorLocked) == true
        }
    }

    private fun ensureDismissedStateLoaded(context: Context) {
        if (dismissedStateLoaded) return
        val appCtx = context.applicationContext
        lastAppContext = appCtx
        val loaded = DismissedMirrorStore.load(appCtx)
        synchronized(stateLock) {
            if (dismissedStateLoaded) return
            dismissedStateLoaded = true
            persistedDismissedMirrors.clear()
            persistedDismissedMirrors.putAll(loaded)
            for ((sourceKey, entry) in loaded) {
                userDismissedMirrorKeys.add(sourceKey)
                userDismissedMirrorKeys.addAll(entry.mirrorKeys)
                sourceContentRevisions.restoreDismissed(
                    key = sourceKey,
                    contentHashHex = entry.contentHashHex,
                    mirrorKeys = entry.mirrorKeys + sourceKey
                )
            }
        }
    }

    private fun recordPersistedDismissalLocked(sourceKey: String, mirrorKeys: Set<String>) {
        if (sourceKey.isBlank()) return
        val allMirrorKeys = mirrorKeys + sourceKey
        persistedDismissedMirrors[sourceKey] = PersistedDismissedMirror(
            sourceKey = sourceKey,
            contentHashHex = sourceContentRevisions.fingerprintHex(sourceKey),
            mirrorKeys = allMirrorKeys,
            dismissedAtMs = System.currentTimeMillis()
        )
    }

    internal fun reviveSourceKeyOnFreshPost(context: Context, sourceKey: String) {
        if (sourceKey.isBlank()) return
        ensureDismissedStateLoaded(context)
        val snapshotToPersist = synchronized(stateLock) {
            userDismissedMirrorKeys.remove(sourceKey)
            userDismissedMirrorKeys.removeAll(sourceContentRevisions.remove(sourceKey))
            sbnToAggregateKey[sourceKey]?.let(userDismissedMirrorKeys::remove)
            sbnToOtpAggregateKey[sourceKey]?.let(userDismissedMirrorKeys::remove)
            if (persistedDismissedMirrors.remove(sourceKey) != null) {
                persistedDismissedMirrors.toMap()
            } else {
                null
            }
        }
        snapshotToPersist?.let { DismissedMirrorStore.save(context, it) }
    }

    fun cancelMirrored(context: Context, sbn: StatusBarNotification) =
        cancelMirroredSourceKey(context, sbn.key)

    internal fun cancelMirroredSourceKey(context: Context, sourceKey: String) {
        try {
            val manager = NotificationManagerCompat.from(context)
            var snapshotToPersist: Map<String, PersistedDismissedMirror>? = null
            val staleAggregateIds = synchronized(stateLock) {
                val directMirrorId = mirrorIdForKey(sourceKey)
                userDismissedMirrorKeys.remove(sourceKey)
                userDismissedMirrorKeys.removeAll(sourceContentRevisions.remove(sourceKey))
                if (persistedDismissedMirrors.remove(sourceKey) != null) {
                    snapshotToPersist = persistedDismissedMirrors.toMap()
                }
                callMirrorStates.remove(sourceKey)
                mirrorKeysByNotificationId.remove(directMirrorId)
                clearAggregateTrackingForSbnKeyLocked(sourceKey)
            }
            snapshotToPersist?.let { DismissedMirrorStore.save(context, it) }
            staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
            cancelMirroredNotification(manager, mirrorIdForKey(sourceKey))
        } catch (error: Throwable) {
            Log.e(TAG, "Failed to cancel mirrored notification: ${sourceKey}", error)
        }
    }

    private fun cancelMirrorsForIgnoredSource(
        manager: NotificationManagerCompat,
        sbn: StatusBarNotification
    ) {
        val directMirrorId = mirrorIdForKey(sbn.key)
        val staleAggregateIds = synchronized(stateLock) {
            userDismissedMirrorKeys.remove(sbn.key)
            callMirrorStates.remove(sbn.key)
            mirrorKeysByNotificationId.remove(directMirrorId)
            clearAggregateTrackingForSbnKeyLocked(sbn.key)
        }
        staleAggregateIds.forEach { cancelMirroredNotification(manager, it) }
        cancelMirroredNotification(manager, directMirrorId)
    }

    fun handleMirroredRemoved(context: Context, sbn: StatusBarNotification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !isMirrorNotificationChannel(sbn.notification.channelId)
        ) {
            return
        }
        if (ConverterPrefs(context).getPreventMirrorDismissEnabled()) {
            return
        }

        var snapshotToPersist: Map<String, PersistedDismissedMirror>? = null
        val dismissedSourceKeys = synchronized(stateLock) {
            val now = SystemClock.elapsedRealtime()
            pruneProgrammaticMirrorCancelsLocked(now)
            if (consumeProgrammaticMirrorCancelLocked(sbn.id, now)) {
                return
            }

            val mirrorKey = mirrorKeysByNotificationId.remove(sbn.id) ?: return
            userDismissedMirrorKeys.add(mirrorKey)
            val sourceKeys = aggregateStates[mirrorKey]?.activeSbnKeys?.toSet()
                ?: otpAggregateStates[mirrorKey]?.activeSbnKeys?.toSet()
                ?: setOf(mirrorKey)
            sourceKeys.forEach {
                sourceContentRevisions.dismissed(it, setOf(mirrorKey))
                recordPersistedDismissalLocked(it, setOf(mirrorKey))
            }
            snapshotToPersist = persistedDismissedMirrors.toMap()
            callMirrorStates.remove(mirrorKey)
            smartAnimationGenerations.remove(mirrorKey)
            smartAnimationStates.remove(mirrorKey)
            otpAnimationGenerations.remove(mirrorKey)
            sourceKeys
        }
        snapshotToPersist?.let { DismissedMirrorStore.save(context, it) }
        MirrorActionHelper.clearActionsForNotification(sbn.id)
        dismissedSourceKeys.forEach(LiveUpdateNotificationListenerService::stopFastPollForSnoozedSource)
    }

    fun dismissFromWatch(context: Context, notificationId: Int) {
        var snapshotToPersist: Map<String, PersistedDismissedMirror>? = null
        val dismissedSourceKeys = synchronized(stateLock) {
            val mirrorKey = mirrorKeysByNotificationId.remove(notificationId)
            val sourceKeys = if (mirrorKey != null) {
                userDismissedMirrorKeys.add(mirrorKey)
                val keys = aggregateStates[mirrorKey]?.activeSbnKeys?.toSet()
                    ?: otpAggregateStates[mirrorKey]?.activeSbnKeys?.toSet()
                    ?: setOf(mirrorKey)
                keys.forEach {
                    sourceContentRevisions.dismissed(it, setOf(mirrorKey))
                    recordPersistedDismissalLocked(it, setOf(mirrorKey))
                }
                snapshotToPersist = persistedDismissedMirrors.toMap()
                callMirrorStates.remove(mirrorKey)
                smartAnimationGenerations.remove(mirrorKey)
                smartAnimationStates.remove(mirrorKey)
                otpAnimationGenerations.remove(mirrorKey)
                keys
            } else {
                emptySet()
            }
            programmaticMirrorCancelDeadlines[notificationId] =
                SystemClock.elapsedRealtime() + PROGRAMMATIC_MIRROR_CANCEL_GRACE_MS
            sourceKeys
        }
        snapshotToPersist?.let { DismissedMirrorStore.save(context, it) }
        MirrorActionHelper.clearActionsForNotification(notificationId)
        NotificationManagerCompat.from(context).cancel(notificationId)
        WearBridge.cancelLiveUpdate(context, notificationId)
        dismissedSourceKeys.forEach(LiveUpdateNotificationListenerService::stopFastPollForSnoozedSource)
    }

    fun handleMirroredActionDismiss(
        context: Context,
        sourceKey: String,
        mirrorKey: String,
        notificationId: Int
    ) {
        val manager = NotificationManagerCompat.from(context)
        var snapshotToPersist: Map<String, PersistedDismissedMirror>? = null
        val notificationIds = synchronized(stateLock) {
            val trackedMirrorKey = mirrorKeysByNotificationId.remove(notificationId)
            val aggregateKeys = listOfNotNull(
                sourceKey.takeIf(String::isNotBlank)?.let(sbnToAggregateKey::get),
                sourceKey.takeIf(String::isNotBlank)?.let(sbnToOtpAggregateKey::get),
                mirrorKey.takeIf(String::isNotBlank),
                trackedMirrorKey
            ).toSet()
            val ids = buildSet {
                if (notificationId >= 0) add(notificationId)
                if (sourceKey.isNotBlank()) {
                    add(mirrorIdForKey(sourceKey))
                    addAll(clearAggregateTrackingForSbnKeyLocked(sourceKey))
                }
                aggregateKeys.forEach { add(mirrorIdForKey(it)) }
            }
            val allKeys = buildSet {
                if (sourceKey.isNotBlank()) add(sourceKey)
                addAll(aggregateKeys)
            }
            userDismissedMirrorKeys.addAll(allKeys)
            if (sourceKey.isNotBlank()) {
                sourceContentRevisions.dismissed(sourceKey, allKeys)
                recordPersistedDismissalLocked(sourceKey, allKeys)
                snapshotToPersist = persistedDismissedMirrors.toMap()
            }
            for (key in allKeys) {
                smartAnimationGenerations.remove(key)
                smartAnimationStates.remove(key)
                otpAnimationGenerations.remove(key)
                callMirrorStates.remove(key)
            }
            ids
        }
        snapshotToPersist?.let { DismissedMirrorStore.save(context, it) }
        notificationIds.forEach { id ->
            cancelMirroredNotification(manager, id)
        }
    }

    fun handleMirroredContentTap(context: Context, sourceKey: String) {
        val manager = NotificationManagerCompat.from(context)
        var snapshotToPersist: Map<String, PersistedDismissedMirror>? = null
        val notificationIds = synchronized(stateLock) {
            val aggregateKeys = listOfNotNull(
                sbnToAggregateKey[sourceKey],
                sbnToOtpAggregateKey[sourceKey]
            ).toSet()
            val ids = buildSet {
                add(mirrorIdForKey(sourceKey))
                aggregateKeys.forEach { add(mirrorIdForKey(it)) }
                addAll(clearAggregateTrackingForSbnKeyLocked(sourceKey))
            }
            userDismissedMirrorKeys.add(sourceKey)
            userDismissedMirrorKeys.addAll(aggregateKeys)
            sourceContentRevisions.dismissed(sourceKey, aggregateKeys + sourceKey)
            recordPersistedDismissalLocked(sourceKey, aggregateKeys + sourceKey)
            snapshotToPersist = persistedDismissedMirrors.toMap()
            for (key in aggregateKeys + sourceKey) {
                smartAnimationGenerations.remove(key)
                smartAnimationStates.remove(key)
                otpAnimationGenerations.remove(key)
                callMirrorStates.remove(key)
            }
            ids
        }
        snapshotToPersist?.let { DismissedMirrorStore.save(context, it) }
        notificationIds.forEach { notificationId ->
            cancelMirroredNotification(manager, notificationId)
        }
    }

    private fun notMirroredResult(retryNeeded: Boolean = false): MirrorResult {
        return MirrorResult(mirrored = false, retryNeeded = retryNeeded)
    }

    private fun mirroredResult(dedupKind: MirrorDedupKind = MirrorDedupKind.NONE, retainOriginal: Boolean = false): MirrorResult {
        return MirrorResult(
            mirrored = true,
            dedupKind = dedupKind,
            retainOriginal = retainOriginal
        )
    }

    private fun isMirrorNotificationChannel(channelId: String?): Boolean {
        val normalized = channelId?.trim().orEmpty()
        return normalized.isNotEmpty() && (
            PerAppSoundPolicy.isPerAppChannelId(normalized) ||
                MirrorNotificationChannel.entries.any { it.matches(normalized) }
        )
    }

    private fun mirrorChannelForSmartRule(ruleId: String?): MirrorNotificationChannel {
        return when (ruleId) {
            "vpn", "external_device" -> MirrorNotificationChannel.NETWORK_CONNECTIONS
            "navigation", "weather" -> MirrorNotificationChannel.MISCELLANEOUS
            else -> MirrorNotificationChannel.SMART_CONVERSIONS
        }
    }

    private fun mirrorChannelText(
        context: Context,
        channel: MirrorNotificationChannel,
        audible: Boolean = false,
        vibrating: Boolean = false
    ): MirrorChannelText {
        val isRussian = isRussianLocale(context)
        val base = when (channel) {
            MirrorNotificationChannel.LEGACY -> {
                if (isRussian) {
                    MirrorChannelText(
                        name = "LiveBridge",
                        description = "Старый общий канал конвертированных уведомлений"
                    )
                } else {
                    MirrorChannelText(
                        name = CHANNEL_NAME,
                        description = "Legacy channel for converted notifications"
                    )
                }
            }

            MirrorNotificationChannel.PROGRESS_NOTIFICATIONS -> {
                if (isRussian) {
                    MirrorChannelText(
                        name = "Progress notifications",
                        description = "Конвертированные уведомления с прогрессом"
                    )
                } else {
                    MirrorChannelText(
                        name = "Progress notifications",
                        description = "Converted notifications with progress"
                    )
                }
            }

            MirrorNotificationChannel.OTP_CODES -> {
                if (isRussian) {
                    MirrorChannelText(
                        name = "OTP codes",
                        description = "Коды подтверждения и действия с ними"
                    )
                } else {
                    MirrorChannelText(
                        name = "OTP codes",
                        description = "Verification code conversions"
                    )
                }
            }

            MirrorNotificationChannel.SMART_CONVERSIONS -> {
                if (isRussian) {
                    MirrorChannelText(
                        name = "Smart conversions",
                        description = "Такси, доставки и похожие smart-конверсии"
                    )
                } else {
                    MirrorChannelText(
                        name = "Smart conversions",
                        description = "Taxi, deliveries and similar smart conversions"
                    )
                }
            }

            MirrorNotificationChannel.MEDIA_PLAYBACK -> {
                if (isRussian) {
                    MirrorChannelText(
                        name = "Media playback",
                        description = "Конвертированный медиаплеер"
                    )
                } else {
                    MirrorChannelText(
                        name = "Media playback",
                        description = "Converted media playback notifications"
                    )
                }
            }

            MirrorNotificationChannel.CALLS -> {
                if (isRussian) {
                    MirrorChannelText(
                        name = "Calls",
                        description = "\u0410\u043a\u0442\u0438\u0432\u043d\u044b\u0435 \u0437\u0432\u043e\u043d\u043a\u0438 \u0441 \u0442\u0430\u0439\u043c\u0435\u0440\u043e\u043c"
                    )
                } else {
                    MirrorChannelText(
                        name = "Calls",
                        description = "Active calls with elapsed call time"
                    )
                }
            }

            MirrorNotificationChannel.NETWORK_CONNECTIONS -> {
                if (isRussian) {
                    MirrorChannelText(
                        name = "Network & connections",
                        description = "VPN и внешние устройства"
                    )
                } else {
                    MirrorChannelText(
                        name = "Network & connections",
                        description = "VPN and external device conversions"
                    )
                }
            }

            MirrorNotificationChannel.MISCELLANEOUS -> {
                if (isRussian) {
                    MirrorChannelText(
                        name = "Miscellaneous conversions",
                        description = "Навигация, погода и прочие конверсии"
                    )
                } else {
                    MirrorChannelText(
                        name = "Miscellaneous conversions",
                        description = "Navigation, weather and other conversions"
                    )
                }
            }

            MirrorNotificationChannel.BYPASS -> {
                if (isRussian) {
                    MirrorChannelText(
                        name = "Always convert applications",
                        description = "Уведомления приложений из bypass-списка"
                    )
                } else {
                    MirrorChannelText(
                        name = "Always convert applications",
                        description = "Notifications from bypassed apps"
                    )
                }
            }
        }
        val localizedBase = when (channel) {
            MirrorNotificationChannel.LEGACY -> MirrorChannelText(NativeAppStrings.text(context, base.name, base.name, "LiveBridge", "LiveBridge"), NativeAppStrings.text(context, base.description, base.description, "Canal antiguo para notificaciones convertidas", "Alter Kanal für umgewandelte Benachrichtigungen"))
            MirrorNotificationChannel.PROGRESS_NOTIFICATIONS -> MirrorChannelText(NativeAppStrings.text(context, base.name, base.name, "Notificaciones de progreso", "Fortschrittsbenachrichtigungen"), NativeAppStrings.text(context, base.description, base.description, "Notificaciones convertidas con progreso", "Umgewandelte Benachrichtigungen mit Fortschritt"))
            MirrorNotificationChannel.OTP_CODES -> MirrorChannelText(NativeAppStrings.text(context, base.name, base.name, "Códigos OTP", "OTP-Codes"), NativeAppStrings.text(context, base.description, base.description, "Conversión de códigos de verificación", "Umwandlung von Bestätigungscodes"))
            MirrorNotificationChannel.SMART_CONVERSIONS -> MirrorChannelText(NativeAppStrings.text(context, base.name, base.name, "Conversiones inteligentes", "Intelligente Umwandlungen"), NativeAppStrings.text(context, base.description, base.description, "Taxi, entregas y conversiones similares", "Taxi, Lieferungen und ähnliche Umwandlungen"))
            MirrorNotificationChannel.MEDIA_PLAYBACK -> MirrorChannelText(NativeAppStrings.text(context, base.name, base.name, "Reproducción multimedia", "Medienwiedergabe"), NativeAppStrings.text(context, base.description, base.description, "Notificaciones multimedia convertidas", "Umgewandelte Medienbenachrichtigungen"))
            MirrorNotificationChannel.CALLS -> MirrorChannelText(NativeAppStrings.text(context, base.name, base.name, "Llamadas", "Anrufe"), NativeAppStrings.text(context, base.description, base.description, "Llamadas activas con duración", "Aktive Anrufe mit Anrufdauer"))
            MirrorNotificationChannel.NETWORK_CONNECTIONS -> MirrorChannelText(NativeAppStrings.text(context, base.name, base.name, "Red y conexiones", "Netzwerk und Verbindungen"), NativeAppStrings.text(context, base.description, base.description, "VPN y dispositivos externos", "VPNs und externe Geräte"))
            MirrorNotificationChannel.MISCELLANEOUS -> MirrorChannelText(NativeAppStrings.text(context, base.name, base.name, "Otras conversiones", "Sonstige Umwandlungen"), NativeAppStrings.text(context, base.description, base.description, "Navegación, tiempo y otras conversiones", "Navigation, Wetter und andere Umwandlungen"))
            MirrorNotificationChannel.BYPASS -> MirrorChannelText(NativeAppStrings.text(context, base.name, base.name, "Aplicaciones que siempre se convierten", "Apps mit erzwungener Umwandlung"), NativeAppStrings.text(context, base.description, base.description, "Notificaciones de aplicaciones que omiten los filtros", "Benachrichtigungen von Apps ohne Regelfilter"))
        }
        val effects = buildList {
            if (audible) add(NativeAppStrings.text(context, "sound", "звук", "sonido", "Ton"))
            if (vibrating) add(NativeAppStrings.text(context, "vibration", "вибрация", "vibración", "Vibration"))
        }
        return if (effects.isEmpty()) localizedBase else MirrorChannelText(
            name = "${localizedBase.name} (${effects.joinToString(", ")})",
            description = localizedBase.description
        )
    }

    private fun passesBaseFilters(
        prefs: ConverterPrefs,
        sbn: StatusBarNotification,
        parserDictionary: LiveParserDictionary,
        mediaPlaybackSmartEnabled: Boolean
    ): Boolean {
        val source = sbn.notification

        if (isLikelyMediaPlaybackNotification(source) && !mediaPlaybackSmartEnabled) {
            return false
        }

        val packageNameLower = sbn.packageName.lowercase(Locale.ROOT)
        if (parserDictionary.blockedSourcePackages.contains(packageNameLower) &&
            packageNameLower != TWO_GIS_PACKAGE
        ) {
            return false
        }

        return prefs.isPackageAllowed(sbn.packageName)
    }

    private fun passesCoreFilters(
        appPackageName: String,
        sbn: StatusBarNotification
    ): Boolean {
        val packageNameLower = sbn.packageName.lowercase(Locale.ROOT)
        if (appPackageName.isNotEmpty() && sbn.packageName == appPackageName) {
            return false
        }
        val source = sbn.notification
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            isMirrorNotificationChannel(source.channelId)
        ) {
            return false
        }
        if (Build.VERSION.SDK_INT >= 36 && source.flags and 0x40000 != 0) {
            return false
        }
        if (source.flags and Notification.FLAG_GROUP_SUMMARY != 0 &&
            packageNameLower != TWO_GIS_PACKAGE
        ) {
            return false
        }
        return true
    }

    private fun isPrivacyRedactedNotification(
        source: Notification,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        val contentTexts = collectNotificationContentTexts(source)
        if (contentTexts.isEmpty()) {
            return false
        }
        val placeholders = parserDictionary.privacyRedactionPlaceholders
            .ifEmpty { FALLBACK_PRIVACY_REDACTION_PLACEHOLDERS }

        return contentTexts.any { text ->
            isPrivacyRedactionPlaceholder(text, placeholders)
        }
    }

    private fun collectNotificationContentTexts(source: Notification): List<String> {
        val extras = source.extras
        val parts = mutableListOf<String>()

        fun add(value: CharSequence?) {
            val text = value?.toString()?.trim().orEmpty()
            if (text.isNotBlank()) {
                parts.add(text)
            }
        }

        add(extras.getCharSequence(Notification.EXTRA_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_INFO_TEXT))
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach(::add)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            @Suppress("DEPRECATION")
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                ?.let(Notification.MessagingStyle.Message::getMessagesFromBundleArray)
                ?.mapNotNull { it.text }
                ?.forEach(::add)
        }

        return parts.distinct()
    }

    private fun isPrivacyRedactionPlaceholder(text: String, placeholders: Set<String>): Boolean {
        val normalized = text
            .trim()
            .lowercaseForMatching()
            .replace(Regex("\\s+"), " ")

        return placeholders.any { placeholder ->
            val normalizedPlaceholder = placeholder
                .trim()
                .lowercaseForMatching()
                .replace(Regex("\\s+"), " ")
            normalizedPlaceholder.isNotBlank() &&
                    (normalized == normalizedPlaceholder ||
                            normalized.contains(normalizedPlaceholder))
        }
    }

    private fun buildMirroredNotification(
        context: Context,
        sbn: StatusBarNotification,
        appPresentationOverride: AppPresentationOverride,
        mirrorChannel: MirrorNotificationChannel,
        progressOverride: ProgressOverride?,
        otpOverride: OtpMatch?,
        smartShortTextOverride: String?,
        smartRuleId: String? = null,
        requestPromoted: Boolean,
        otpShortTextOverride: String? = null,
        allowNavigationIconHeuristics: Boolean = true,
        preferMediaControls: Boolean = false,
        mediaPlaybackIsPlaying: Boolean? = null,
        titleOverride: String? = null,
        textOverride: String? = null,
        largeIconOverride: Bitmap? = null,
        callMirrorActive: Boolean = false,
        callChronometerStartWallClockMs: Long? = null
    ): Notification {
        val runtimePrefs = ConverterPrefs(context)
        val parserDictionary = LiveParserDictionaryLoader.get(context, runtimePrefs)
        val source = sbn.notification
        val sourcePackageNameLower = sbn.packageName.lowercase(Locale.ROOT)
        val isTwoGisPackage = sourcePackageNameLower == TWO_GIS_PACKAGE
        val sourceSmallIcon = resolveSourceSmallIcon(context, sbn)
        val appSmallIcon = resolveAppSmallIcon(context, sbn.packageName)
        val shouldTryNavigationArrowIcon =
            (appPresentationOverride.iconSource == NotificationIconSource.NOTIFICATION ||
                    isTwoGisPackage) &&
                    (smartRuleId == "navigation" ||
                            isTwoGisPackage ||
                            (allowNavigationIconHeuristics &&
                                    isLikelyNavigationPackage(sbn.packageName, parserDictionary)))
        val navigationDrawable =
            if (shouldTryNavigationArrowIcon) {
                resolveRemoteDrawableAssets(context, sbn)
            } else {
                null
            }
        val sourceLargeIcon = resolveSourceLargeIconBitmap(context, source)
        val readableLargeIcon = resolveReadableLargeIcon(
            context = context,
            packageName = sbn.packageName,
            source = sourceLargeIcon
        )
        val preferredLargeIcon = largeIconOverride ?: if (shouldTryNavigationArrowIcon) {
            navigationDrawable?.bitmap ?: readableLargeIcon
        } else {
            readableLargeIcon
        }

        val appName = resolveAppName(context, sbn.packageName)
        val allowRemoteViewTextFallback = shouldTryNavigationArrowIcon
        val title = titleOverride?.takeIf { it.isNotBlank() }
            ?: extractTitle(source, appName, allowRemoteViewTextFallback)
        val text = textOverride?.takeIf { it.isNotBlank() }
            ?: extractText(source, allowRemoteViewTextFallback)
        val configuredDisplayTitle = if (appPresentationOverride.usesExplicitSources()) {
            when (appPresentationOverride.resolvedTitleSource()) {
                NotificationTitleSource.NOTIFICATION_TITLE -> title.ifBlank { appName }
                NotificationTitleSource.APP_TITLE -> appName.ifBlank { title }
            }
        } else {
            when (appPresentationOverride.compactTextSource) {
                CompactTextSource.TEXT -> text.ifBlank { title }
                CompactTextSource.TITLE -> title
            }
        }
        val configuredDisplayText = if (appPresentationOverride.usesExplicitSources()) {
            when (appPresentationOverride.resolvedContentSource()) {
                NotificationContentSource.NOTIFICATION_TEXT -> text.ifBlank { title }
                NotificationContentSource.NOTIFICATION_TITLE -> title.ifBlank { text }
            }
        } else if (
            appPresentationOverride.compactTextSource == CompactTextSource.TEXT &&
            title.isNotBlank() &&
            title != configuredDisplayTitle
        ) {
            title
        } else {
            text
        }
        val customDisplayText = if (preferMediaControls || callMirrorActive || otpOverride != null) null else
            renderNotificationTemplate(NotificationTextFilters.template(runtimePrefs.getNotificationTextFiltersRaw(), sbn.packageName), title, text, appName)
        val displayTitle = if (customDisplayText != null) customDisplayText else if (preferMediaControls) {
            title.takeIfMeaningfulMediaPlaybackText()
                ?: configuredDisplayTitle.takeIfMeaningfulMediaPlaybackText()
                ?: appName
        } else {
            configuredDisplayTitle
        }
        val displayText = if (preferMediaControls) {
            text.takeIfMeaningfulMediaPlaybackText()
                ?: configuredDisplayText.takeIfMeaningfulMediaPlaybackText()
                ?: ""
        } else {
            configuredDisplayText
        }
        val callMirrorBodyText = if (callMirrorActive) {
            resolveCallMirrorBodyText(
                notification = source,
                displayTitle = displayTitle,
                displayText = displayText
            )
        } else {
            null
        }
        val otpPresentationText = otpShortTextOverride ?: otpOverride?.code
        val contentTitle = otpPresentationText ?: displayTitle
        val contentText = if (otpOverride != null) {
            appName
        } else if (callMirrorBodyText != null) {
            callMirrorBodyText
        } else {
            displayText
        }
        val hideLockscreenContent = runtimePrefs.getHideLockscreenContentEnabled()
        val convertedNotificationSound =
            runtimePrefs.getConvertedNotificationSoundEnabled()
        val perAppNotificationSound =
            runtimePrefs.getPerAppNotificationSoundEnabled()
        val convertedNotificationVibration = runtimePrefs.getConvertedNotificationVibrationEnabled()
        val effectiveChannel = if (suppressAlertForCurrentMirror.get() == true) {
            ResolvedMirrorChannel(
                channelId = mirrorChannel.id(audible = false, vibrating = false),
                audible = false,
                vibrating = false
            )
        } else {
            resolveEffectiveMirrorChannel(
                context = context,
                sbn = sbn,
                appName = appName,
                mirrorChannel = mirrorChannel,
                appPresentationOverride = appPresentationOverride,
                perAppSoundEnabled = perAppNotificationSound,
                globalSoundEnabled = convertedNotificationSound,
                globalVibrationEnabled = convertedNotificationVibration
            )
        }
        val visibility = when {
            preferMediaControls &&
                    !runtimePrefs.getSmartMediaPlaybackShowOnLockScreen() ->
                NotificationCompat.VISIBILITY_SECRET

            hideLockscreenContent -> NotificationCompat.VISIBILITY_SECRET
            else -> NotificationCompat.VISIBILITY_PUBLIC
        }
        val useMediaActionSymbols = preferMediaControls &&
                runtimePrefs.getSmartMediaPlaybackUseSymbolsInPlayer()
        val aospCuttingEnabled = runtimePrefs.getAospCuttingEnabled()
        val aospCuttingLength = runtimePrefs.getAospCuttingLength()
        val hyperBridgeEnabled = runtimePrefs.getHyperBridgeEnabled()
        val callChronometerStart = callChronometerStartWallClockMs
            ?.takeIf { callMirrorActive && it > 0L }
            ?.coerceAtMost(System.currentTimeMillis())

        val progressMax = progressOverride?.max ?: source.extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progressValue = progressOverride?.value ?: source.extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val indeterminate = if (progressOverride != null) {
            false
        } else {
            source.extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        }
        val hasProgress = progressOverride != null ||
                hasEffectiveProgress(sbn.packageName, source)
        val determinateProgressPercent = if (hasProgress && !indeterminate && progressMax > 0) {
            val safeMax = progressMax.coerceAtLeast(1)
            val safeProgress = progressValue.coerceIn(0, safeMax)
            ((safeProgress.toFloat() / safeMax.toFloat()) * 100f)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            null
        }

        val extractedIconColor = if (appPresentationOverride.accentColorMode == AppAccentColorMode.AUTO) {
            resolveExtractedAppAccentColor(context, sbn.packageName)
                ?: extractAccentColorFromBitmap(sourceLargeIcon)
        } else {
            null
        }
        val resolvedColor = AppAccentColorPolicy.resolveColor(
            mode = appPresentationOverride.accentColorMode,
            customArgb = appPresentationOverride.normalizedAccentColorArgb(),
            sourceNotificationColor = source.color,
            extractedAppIconColor = extractedIconColor,
            defaultColor = progressColor
        )
        val combinedStatusText = "$contentTitle $contentText ${smartShortTextOverride.orEmpty()}"
        val isProgressComplete = hasProgress && (
            (determinateProgressPercent != null && determinateProgressPercent >= 100) ||
                FINISHED_TRANSFER_REGEX.containsMatchIn(combinedStatusText)
        )
        val isTransientConnecting = !isProgressComplete && (
            CONNECTING_STATE_REGEX.containsMatchIn(smartShortTextOverride.orEmpty()) ||
                (smartRuleId == "external_device" &&
                    CONNECTING_STATE_REGEX.containsMatchIn(combinedStatusText))
        )

        val builder = NotificationCompat.Builder(
            context,
            effectiveChannel.channelId
        )
            .setContentTitle(if (contentTitle == "Live update in progress") NativeAppStrings.text(context, contentTitle, contentTitle, "Actualización en curso", "Live Update läuft") else contentTitle)
            .setContentText(if (contentText == "Live update in progress") NativeAppStrings.text(context, contentText, contentText, "Actualización en curso", "Live Update läuft") else contentText)
            .setSubText(appName)
            .setOnlyAlertOnce(true)
            .setOngoing(!isProgressComplete)
            .setAutoCancel(isProgressComplete)
            .setWhen(callChronometerStart ?: resolveStableWhen(source, sbn.postTime))
            .setShowWhen(callChronometerStart != null)
            .setColor(resolvedColor)
            .setCategory(
                if (callMirrorActive) {
                    Notification.CATEGORY_CALL
                } else if (hasProgress) {
                    Notification.CATEGORY_PROGRESS
                } else {
                    Notification.CATEGORY_STATUS
                }
            )
            .setVisibility(visibility)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        if (isProgressComplete) {
            builder.setTimeoutAfter(3_000L)
            NotificationProcessing.sourceLifecycle.cancelRetention(sbn.key)
        } else if (otpOverride != null) {
            val otpAutoClearSeconds = runtimePrefs.getOtpAutoClearSeconds()
            if (otpAutoClearSeconds > 0) {
                builder.setTimeoutAfter(otpAutoClearSeconds * 1_000L)
                NotificationProcessing.sourceLifecycle.cancelRetention(sbn.key)
            }
        } else if (hasProgress || mirrorChannel == MirrorNotificationChannel.PROGRESS_NOTIFICATIONS || isTransientConnecting) {
            builder.setTimeoutAfter(25_000L)
        }

        if (!effectiveChannel.audible && !effectiveChannel.vibrating) {
            builder.setSilent(true).setDefaults(0)
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setDefaults(
                (if (effectiveChannel.audible) Notification.DEFAULT_SOUND else 0) or
                    (if (effectiveChannel.vibrating) Notification.DEFAULT_VIBRATE else 0)
            )
        }

        if (callChronometerStart != null) {
            builder.setUsesChronometer(true)
            builder.setChronometerCountDown(false)
        }

        val useOneUiIcons = runtimePrefs.getOneUiIconsEnabled()
        val accessoryBatteryIconRes = if (smartRuleId == "external_device") {
            val batteryTitle = source.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val batteryBody = collectNotificationText(source, sbn.packageName, includeRemoteViewTexts = false)
            val batteryMatch = AccessoryBatteryPolicy.detect(
                packageName = sbn.packageName,
                channelId = source.channelId,
                title = batteryTitle,
                text = batteryBody
            )
            if (batteryMatch != null) {
                val lower = "${batteryMatch.deviceName.orEmpty()} $batteryTitle $batteryBody".lowercase(Locale.ROOT)
                val rawIconRes = when {
                    lower.contains("buds") || lower.contains("earbud") || lower.contains("airpod") || lower.contains("auricolar") ->
                        R.drawable.oui_systemui_ic_buds4_pair_solid
                    lower.contains("watch") || lower.contains("orologio") ->
                        R.drawable.oui_list_ic_wearable
                    lower.contains("headset") || lower.contains("headphone") || lower.contains("cuffi") ->
                        R.drawable.oui_list_ic_headset
                    else -> null
                }
                rawIconRes?.let { AppIcons.resolve(it, useOneUiIcons) }
            } else {
                null
            }
        } else {
            null
        }
        val accessoryBatteryIcon = accessoryBatteryIconRes?.let { IconCompat.createWithResource(context, it) }

        val preferredSmallIcon = accessoryBatteryIcon ?: when (appPresentationOverride.iconSource) {
            NotificationIconSource.NOTIFICATION ->
                navigationDrawable?.icon ?: sourceSmallIcon ?: appSmallIcon

            NotificationIconSource.APP ->
                if (isTwoGisPackage) {
                    navigationDrawable?.icon ?: appSmallIcon ?: sourceSmallIcon
                } else {
                    appSmallIcon ?: sourceSmallIcon
                }
        }
        val isSamsung = DeviceProps.isSamsung()
        if (isSamsung) {
            // On Samsung One UI, android.showSmallIcon=true replaces LiveBridge's app launcher
            // icon on the left with smallIcon. Using the full-color source/app bitmap (e.g.
            // Weather sun, Wireless debugging gear, Play Store icon) as smallIcon + cardIcon +
            // nowbarIcon places that exact icon on the LEFT, while chipIcon preserves the crisp
            // monochrome icon in the status bar pill.
            val leftBitmap = if (preferMediaControls || appPresentationOverride.iconSource == NotificationIconSource.APP) {
                resolveAppLargeIconBitmap(context, sbn.packageName) ?: preferredLargeIcon
            } else {
                preferredLargeIcon
            }
            val leftSmallIcon = leftBitmap?.let(IconCompat::createWithBitmap) ?: preferredSmallIcon
            applySmallIcon(context, builder, leftSmallIcon)

            val rightContentIcon = if (preferMediaControls) {
                largeIconOverride
            } else if (shouldTryNavigationArrowIcon && leftBitmap !== navigationDrawable?.bitmap) {
                navigationDrawable?.bitmap
            } else if (appPresentationOverride.iconSource == NotificationIconSource.APP &&
                sourceLargeIcon != null &&
                leftBitmap !== sourceLargeIcon
            ) {
                sourceLargeIcon
            } else {
                null
            }
            rightContentIcon?.let(builder::setLargeIcon)

            val chipIcon = runCatching {
                (preferredSmallIcon ?: IconCompat.createWithResource(
                    context,
                    AppIcons.resolve(R.drawable.ic_stat_liveupdate, useOneUiIcons)
                ))
                    .toIcon(context)
            }.getOrNull()
            val cardBitmapIcon = leftBitmap?.let { android.graphics.drawable.Icon.createWithBitmap(it) }

            builder.addExtras(
                android.os.Bundle().apply {
                    putBoolean("android.showSmallIcon", true)
                    putInt("android.ongoingActivityNoti.chipBgColor", resolvedColor)
                    if (hasProgress) {
                        putInt("android.ongoingActivityNoti.progressSegments.progressColor", resolvedColor)
                    }
                    chipIcon?.let { putParcelable("android.ongoingActivityNoti.chipIcon", it) }
                    cardBitmapIcon?.let {
                        putParcelable("android.ongoingActivityNoti.cardIcon", it)
                        putParcelable("android.ongoingActivityNoti.nowbarIcon", it)
                    }
                }
            )
        } else {
            applySmallIcon(context, builder, preferredSmallIcon)
            preferredLargeIcon?.let(builder::setLargeIcon)
        }

        if (requestPromoted) {
            builder.setRequestPromotedOngoing(true)
        }

        if (otpOverride != null) {
            builder.addAction(buildCopyOtpAction(context, sbn, otpOverride.code))
        }

        // Attach the source notification's PendingIntent directly (no BroadcastReceiver trampoline,
        // which Android 12+/16+ BAL restrictions silently block). Fall back to launching the
        // source app if the notification had no contentIntent.
        val tapIntent = source.contentIntent ?: runCatching {
            context.packageManager.getLaunchIntentForPackage(sbn.packageName)?.let { launch ->
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                PendingIntent.getActivity(
                    context,
                    mirrorIdForKey(sbn.key),
                    launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }.getOrNull()
        tapIntent?.let(builder::setContentIntent)
        if (preferMediaControls || callMirrorActive || appPresentationOverride.interactiveActions) {
            val actionMirrorKey = synchronized(stateLock) {
                sbnToOtpAggregateKey[sbn.key]
                    ?: sbnToAggregateKey[sbn.key]
                    ?: sbn.key
            }
            copySourceActions(
                context = context,
                sbn = sbn,
                source = source,
                builder = builder,
                notificationId = mirrorIdForKey(actionMirrorKey),
                mirrorKey = actionMirrorKey,
                maxActions = if (otpOverride != null) {
                    MAX_MIRRORED_ACTIONS - 1
                } else {
                    MAX_MIRRORED_ACTIONS
                },
                preferMediaControls = preferMediaControls,
                mediaPlaybackIsPlaying = mediaPlaybackIsPlaying,
                useMediaActionSymbols = useMediaActionSymbols,
                callMirrorActive = callMirrorActive
            )
        }

        val transferDirection = if (hasProgress && !preferMediaControls) {
            TransferProgressPolicy.detectTransferDirection(title, "$title $text")
        } else {
            TransferProgressPolicy.TransferDirection.NONE
        }

        if (hasProgress) {
            if (indeterminate || progressMax <= 0) {
                builder.setProgress(0, 0, true)
                builder.setStyle(
                    NotificationCompat.ProgressStyle()
                        .setProgressIndeterminate(true)
                        .setStyledByProgress(true)
                )
                if (!preferMediaControls && smartShortTextOverride == null) {
                    TransferProgressPolicy.formatIndeterminateShortText(transferDirection)?.let { dirText ->
                        builder.setShortCriticalText(
                            limitIslandText(
                                dirText,
                                aospCuttingEnabled,
                                aospCuttingLength
                            )
                        )
                    }
                }
            } else {
                val safeMax = progressMax.coerceAtLeast(1)
                val safeProgress = progressValue.coerceIn(0, safeMax)
                val percent = determinateProgressPercent ?: 0

                builder.setProgress(safeMax, safeProgress, false)
                builder.setStyle(
                    NotificationCompat.ProgressStyle()
                        .setProgress(percent)
                        .setStyledByProgress(true)
                        .addProgressSegment(
                            NotificationCompat.ProgressStyle.Segment(100).setColor(resolvedColor)
                        )
                )
                val progressShortText = if (preferMediaControls) {
                    smartShortTextOverride.takeIfMeaningfulMediaPlaybackText()
                        ?: displayTitle.takeIfMeaningfulMediaPlaybackText()
                        ?: displayText.takeIfMeaningfulMediaPlaybackText()
                        ?: appName
                } else {
                    smartShortTextOverride ?: TransferProgressPolicy.formatProgressShortText(
                        percent = percent,
                        direction = transferDirection
                    )
                }
                builder.setShortCriticalText(
                    limitIslandText(
                        progressShortText,
                        aospCuttingEnabled,
                        aospCuttingLength
                    )
                )
            }
        } else if (otpOverride != null) {
            builder.setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(contentTitle)
                    .bigText(text)
            )
            builder.setShortCriticalText(
                limitIslandText(
                    otpPresentationText ?: otpOverride.code,
                    aospCuttingEnabled,
                    aospCuttingLength
                )
            )
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(callMirrorBodyText ?: text))
        }
        if (callChronometerStart != null && !hasProgress) {
            builder.setShortCriticalText(
                limitIslandText(
                    formatMillisecondsAsClock(System.currentTimeMillis() - callChronometerStart),
                    aospCuttingEnabled,
                    aospCuttingLength
                )
            )
        }
        if (smartShortTextOverride != null && !hasProgress) {
            builder.setContentText(smartShortTextOverride)
            builder.setShortCriticalText(
                limitIslandText(
                    smartShortTextOverride,
                    aospCuttingEnabled,
                    aospCuttingLength
                )
            )
        }

        if (hyperBridgeEnabled) {
            val mediaTicker = if (preferMediaControls) {
                smartShortTextOverride.takeIfMeaningfulMediaPlaybackText()
                    ?: displayTitle.takeIfMeaningfulMediaPlaybackText()
                    ?: displayText.takeIfMeaningfulMediaPlaybackText()
                    ?: appName
            } else {
                null
            }
            val hyperTicker = when {
                otpOverride != null -> otpPresentationText ?: otpOverride.code
                callChronometerStart != null ->
                    formatMillisecondsAsClock(System.currentTimeMillis() - callChronometerStart)
                mediaTicker != null -> mediaTicker
                !smartShortTextOverride.isNullOrBlank() -> smartShortTextOverride
                determinateProgressPercent != null ->
                    TransferProgressPolicy.formatProgressShortText(
                        percent = determinateProgressPercent,
                        direction = transferDirection
                    )
                else -> displayTitle
            }
            HyperBridgeAdapter.apply(
                context = context,
                builder = builder,
                sourcePackageName = sbn.packageName,
                appName = appName,
                title = contentTitle,
                content = contentText,
                ticker = hyperTicker,
                progressPercent = determinateProgressPercent,
                largeIcon = preferredLargeIcon,
                fallbackSmallIcon = preferredSmallIcon,
                sourceActions = source.actions,
                accentColor = resolvedColor
            )
        }

        if (customDisplayText != null) {
            builder.setShortCriticalText(limitIslandText(customDisplayText, aospCuttingEnabled, aospCuttingLength))
        }
        builder.setLocalOnly(WearOsLiveUpdatesPolicy.isLocalOnly(
            Build.VERSION.SDK_INT, runtimePrefs.getWearOsLiveUpdatesEnabled()
        ))
        return builder.build()
    }

    internal fun refreshWearOsBridging(context: Context) {
        NotificationProcessing.handler.post {
            val prefs = ConverterPrefs(context)
            if (!prefs.getConverterEnabled()) return@post
            val localOnly = WearOsLiveUpdatesPolicy.isLocalOnly(
                Build.VERSION.SDK_INT, prefs.getWearOsLiveUpdatesEnabled()
            )
            if (localOnly) {
                WearBridge.clearAll(context)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // Update existing mirrors too, including those whose originals were removed.
            for (sbn in manager.activeNotifications) {
                if (!isMirrorNotificationChannel(sbn.notification.channelId)) continue
                val notification = sbn.notification
                if ((notification.flags and Notification.FLAG_LOCAL_ONLY != 0) == localOnly) continue
                applyWearOsBridging(notification, prefs)
                notification.flags = notification.flags or Notification.FLAG_ONLY_ALERT_ONCE
                manager.notify(sbn.tag, sbn.id, notification)
            }
        }
    }

    private fun applyWearOsBridging(notification: Notification, prefs: ConverterPrefs) {
        notification.flags = if (WearOsLiveUpdatesPolicy.isLocalOnly(
                Build.VERSION.SDK_INT, prefs.getWearOsLiveUpdatesEnabled()
            )) {
            notification.flags or Notification.FLAG_LOCAL_ONLY
        } else {
            notification.flags and Notification.FLAG_LOCAL_ONLY.inv()
        }
    }

    private fun notifyWithPromotionFallback(
        context: Context,
        manager: NotificationManagerCompat,
        notificationId: Int,
        mirrorKey: String,
        promotedNotification: Notification,
        sbn: StatusBarNotification,
        appPresentationOverride: AppPresentationOverride,
        mirrorChannel: MirrorNotificationChannel,
        progressOverride: ProgressOverride?,
        otpOverride: OtpMatch?,
        smartShortTextOverride: String?,
        smartRuleId: String? = null,
        otpShortTextOverride: String? = null,
        allowNavigationIconHeuristics: Boolean = true,
        preferMediaControls: Boolean = false,
        mediaPlaybackIsPlaying: Boolean? = null,
        titleOverride: String? = null,
        textOverride: String? = null,
        largeIconOverride: Bitmap? = null,
        callMirrorActive: Boolean = false,
        callChronometerStartWallClockMs: Long? = null
    ) {
        // Also check at publication time: animations and queued work may predate a settings change.
        val publicationPrefs = ConverterPrefs(context)
        if (!publicationPrefs.isSourceChannelAllowed(sbn.packageName, sbn.notification.channelId) ||
            !publicationPrefs.isNotificationTextAllowed(sbn.packageName, sourceTextForFiltering(sbn.notification))) {
            cancelMirroredNotification(manager, notificationId)
            return
        }
        try {
            notifyMirroredNotification(
                context = context,
                manager = manager,
                notificationId = notificationId,
                notification = promotedNotification,
                mirrorKey = mirrorKey
            )
        } catch (error: Throwable) {
            val fallback = buildMirroredNotification(
                context = context,
                sbn = sbn,
                appPresentationOverride = appPresentationOverride,
                mirrorChannel = mirrorChannel,
                progressOverride = progressOverride,
                otpOverride = otpOverride,
                smartShortTextOverride = smartShortTextOverride,
                smartRuleId = smartRuleId,
                requestPromoted = false,
                otpShortTextOverride = otpShortTextOverride,
                allowNavigationIconHeuristics = allowNavigationIconHeuristics,
                preferMediaControls = preferMediaControls,
                mediaPlaybackIsPlaying = mediaPlaybackIsPlaying,
                titleOverride = titleOverride,
                textOverride = textOverride,
                largeIconOverride = largeIconOverride,
                callMirrorActive = callMirrorActive,
                callChronometerStartWallClockMs = callChronometerStartWallClockMs
            )
            notifyMirroredNotification(
                context = context,
                manager = manager,
                notificationId = notificationId,
                notification = fallback,
                mirrorKey = mirrorKey
            )
        }
    }

    private fun detectSmartStage(
        packageName: String,
        source: Notification,
        parserDictionary: LiveParserDictionary,
        taxiEnabled: Boolean,
        deliveryEnabled: Boolean,
        navigationEnabled: Boolean,
        weatherEnabled: Boolean,
        externalDevicesEnabled: Boolean,
        externalDevicesIgnoreDebugging: Boolean,
        vpnEnabled: Boolean,
        smartPackageAllowed: Boolean,
        hasNativeProgress: Boolean
    ): SmartStageMatch? {
        val isNavigationPackage = isLikelyNavigationPackage(packageName, parserDictionary)
        val packageLower = packageName.lowercase(Locale.ROOT)
        val isWeatherPackage = isLikelyWeatherPackage(packageLower, parserDictionary)
        val isExternalDevicePackage = isLikelySmartRulePackage(
            packageNameLower = packageLower,
            ruleId = "external_device",
            parserDictionary = parserDictionary
        )
        val isVpnPackage = isLikelyVpnPackage(
            packageNameLower = packageLower,
            parserDictionary = parserDictionary
        )
        val isFoodDeliveryPackage = isLikelySmartRulePackage(
            packageNameLower = packageLower,
            ruleId = "food",
            parserDictionary = parserDictionary
        )
        val combinedText = collectNotificationText(
            notification = source,
            fallbackTitle = packageName,
            includeRemoteViewTexts = isNavigationPackage ||
                    isFoodDeliveryPackage ||
                    isWeatherPackage ||
                    isExternalDevicePackage ||
                    isVpnPackage
        ).lowercaseForMatching()

        for (rule in parserDictionary.smartRules) {
            if (hasNativeProgress && rule.id != "weather") {
                continue
            }
            if (rule.id == "taxi" && (!taxiEnabled || !smartPackageAllowed)) {
                continue
            }
            if (rule.id == "food" && (!deliveryEnabled || !smartPackageAllowed)) {
                continue
            }
            if (rule.id == "navigation" && !navigationEnabled) {
                continue
            }
            if (rule.id == "weather" && !weatherEnabled) {
                continue
            }
            if (rule.id == "external_device" && !externalDevicesEnabled) {
                continue
            }
            if (rule.id == "external_device" &&
                externalDevicesIgnoreDebugging &&
                isExternalDeviceDebuggingNotification(combinedText)
            ) {
                continue
            }
            if (rule.id == "vpn" && !vpnEnabled) {
                continue
            }
            if (rule.id == "vpn" && !hasVpnSpeedPattern(combinedText, parserDictionary)) {
                continue
            }
            if (!rule.isRelevant(packageLower, combinedText)) {
                continue
            }
            if (rule.isExcluded(combinedText)) {
                continue
            }
            if (rule.id == "external_device" &&
                extractConnectedDeviceName(
                    text = combinedText,
                    parserDictionary = parserDictionary
                ).isNullOrBlank()
            ) {
                continue
            }

            val matchedSignal = rule.signals.firstOrNull { it.pattern.containsMatchIn(combinedText) } ?: continue
            val entityToken = when (rule.id) {
                "navigation" -> "route"
                "weather" -> "weather"
                "external_device" -> "device"
                "vpn" -> "vpn"
                else -> extractEntityToken(combinedText, parserDictionary)
            }
            val compactOrderCode = if (rule.id == "food") {
                extractCompactOrderCode(entityToken)
                    ?.takeIf { isExplicitOrderEntityToken(combinedText, entityToken) }
            } else {
                null
            }
            val aggregateEntityToken = when {
                rule.id == "food" && compactOrderCode == null -> FOOD_DELIVERY_AGGREGATE_ENTITY
                rule.id == "food" -> compactOrderCode
                else -> entityToken
            }

            return SmartStageMatch(
                aggregateKey = "$packageLower:${rule.id}:$aggregateEntityToken",
                stageValue = matchedSignal.stage,
                maxStage = rule.maxStage,
                compactOrderCode = compactOrderCode,
                keepHighestStage = rule.id != "navigation" &&
                        rule.id != "weather" &&
                        rule.id != "external_device" &&
                        rule.id != "vpn"
            )
        }

        if (weatherEnabled) {
            detectWeatherSmartStage(
                packageNameLower = packageLower,
                source = source,
                parserDictionary = parserDictionary
            )?.let { return it }
        }

        if (vpnEnabled) {
            detectVpnTrafficSmartStage(
                packageNameLower = packageLower,
                source = source,
                parserDictionary = parserDictionary
            )?.let { return it }
        }

        if (externalDevicesEnabled) {
            val batteryTitle = source.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val batteryMatch = AccessoryBatteryPolicy.detect(
                packageName = packageLower,
                channelId = source.channelId,
                title = batteryTitle,
                text = combinedText
            )
            if (batteryMatch != null) {
                val deviceSlug = batteryMatch.deviceName
                    ?.lowercase(Locale.ROOT)
                    ?.replace(Regex("[^a-z0-9]+"), "_")
                    ?.trim('_')
                    ?.take(24)
                    ?.ifEmpty { null }
                    ?: "battery"
                return SmartStageMatch(
                    aggregateKey = "$packageLower:external_device:battery_$deviceSlug",
                    stageValue = 1,
                    maxStage = 1,
                    compactOrderCode = null,
                    keepHighestStage = false
                )
            }
        }

        return null
    }

    private fun isNotificationDedupEligibleSmartRule(ruleId: String): Boolean {
        return ruleId.isNotBlank()
    }

    private fun isExternalDeviceDebuggingNotification(text: String): Boolean {
        return externalDeviceDebuggingPattern.containsMatchIn(text)
    }

    private fun detectWeatherSmartStage(
        packageNameLower: String,
        source: Notification,
        parserDictionary: LiveParserDictionary
    ): SmartStageMatch? {
        val combinedText = collectNotificationText(
            notification = source,
            fallbackTitle = packageNameLower,
            includeRemoteViewTexts = true
        )
        if (combinedText.isBlank()) {
            return null
        }
        val likelyWeatherPackage = isLikelyWeatherPackage(packageNameLower, parserDictionary)
        val hasWeatherContext = parserDictionary.weatherContextPattern.containsMatchIn(combinedText)
        if (!likelyWeatherPackage && !hasWeatherContext) {
            return null
        }

        val temperature = extractWeatherTemperatureFromText(combinedText, parserDictionary) ?: return null
        if (temperature.isBlank()) {
            return null
        }

        return SmartStageMatch(
            aggregateKey = "$packageNameLower:weather:weather",
            stageValue = 1,
            maxStage = 1,
            compactOrderCode = null,
            keepHighestStage = false
        )
    }

    private fun detectVpnTrafficSmartStage(
        packageNameLower: String,
        source: Notification,
        parserDictionary: LiveParserDictionary
    ): SmartStageMatch? {
        val combinedText = collectNotificationText(
            notification = source,
            fallbackTitle = packageNameLower,
            includeRemoteViewTexts = true
        )
        if (combinedText.isBlank()) {
            return null
        }
        if (!hasVpnSpeedPattern(combinedText, parserDictionary)) {
            return null
        }

        val likelyVpnPackage = isLikelyVpnPackage(packageNameLower, parserDictionary)
        val hasVpnContext = parserDictionary.vpnContextPattern.containsMatchIn(combinedText)
        if (!likelyVpnPackage && !hasVpnContext) {
            return null
        }

        return SmartStageMatch(
            aggregateKey = "$packageNameLower:vpn:vpn",
            stageValue = 1,
            maxStage = 1,
            compactOrderCode = null,
            keepHighestStage = false
        )
    }

    private fun detectTextProgress(
        packageName: String,
        source: Notification,
        parserDictionary: LiveParserDictionary
    ): TextProgressMatch? {
        if (isLikelyNavigationPackage(packageName, parserDictionary)) {
            return null
        }

        val combinedText = collectNotificationText(
            notification = source,
            fallbackTitle = packageName,
            includeRemoteViewTexts = true
        )
        if (combinedText.isBlank()) {
            return null
        }

        val percentPattern = parserDictionary.textProgressPercentPattern
        val combinedLower = combinedText.lowercaseForMatching()
        val matches = percentPattern.findAll(combinedText)
        for (match in matches) {
            val percentValue = match.groupValues.drop(1).firstOrNull { it.isNotEmpty() }
                ?.toIntOrNull() ?: continue
            if (percentValue !in 0..100) {
                continue
            }
            if (TransferProgressPolicy.isBatteryOrAccessoryPercentageContext(
                    packageName = packageName,
                    textLower = combinedLower,
                    percentStart = match.range.first,
                    percentEnd = match.range.last + 1,
                    windowSize = parserDictionary.textProgressContextWindow
                )
            ) {
                continue
            }
            if (!hasTextProgressContextHint(
                    textLower = combinedLower,
                    start = match.range.first,
                    endExclusive = match.range.last + 1,
                    parserDictionary = parserDictionary
                )
            ) {
                continue
            }
            if (isExcludedTextProgressContext(
                    textLower = combinedLower,
                    start = match.range.first,
                    endExclusive = match.range.last + 1,
                    parserDictionary = parserDictionary
                )
            ) {
                continue
            }
            val title = extractTitle(
                notification = source,
                fallbackName = packageName,
                allowRemoteViewFallback = true
            )
            val direction = TransferProgressPolicy.detectTransferDirection(
                title = title,
                text = combinedText
            )
            return TextProgressMatch(
                percent = percentValue,
                shortText = TransferProgressPolicy.formatProgressShortText(
                    percent = percentValue,
                    direction = direction
                )
            )
        }
        return null
    }

    private fun hasTextProgressContextHint(
        textLower: String,
        start: Int,
        endExclusive: Int,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        val contextWindow = parserDictionary.textProgressContextWindow
        val windowStart = (start - contextWindow).coerceAtLeast(0)
        val windowEnd = (endExclusive + contextWindow).coerceAtMost(textLower.length)
        val context = textLower.substring(windowStart, windowEnd)
        return parserDictionary.textProgressIncludeContextPattern.containsMatchIn(context)
    }

    private fun isExcludedTextProgressContext(
        textLower: String,
        start: Int,
        endExclusive: Int,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        val contextWindow = parserDictionary.textProgressContextWindow
        val windowStart = (start - contextWindow).coerceAtLeast(0)
        val windowEnd = (endExclusive + contextWindow).coerceAtMost(textLower.length)
        val context = textLower.substring(windowStart, windowEnd)
        return parserDictionary.textProgressExcludeContextPattern.containsMatchIn(context)
    }

    private fun detectOtpCode(
        packageName: String,
        source: Notification,
        parserDictionary: LiveParserDictionary
    ): OtpMatch? {
        val combinedText = collectNotificationText(
            notification = source,
            fallbackTitle = packageName,
            includeRemoteViewTexts = false
        )
        if (combinedText.isBlank()) {
            return null
        }

        val combinedLower = combinedText.lowercaseForMatching()
        val hasStrongTrigger = parserDictionary.otpStrongTriggers.any(combinedLower::contains)
        val hasLooseTrigger = parserDictionary.otpLooseTriggerPattern.containsMatchIn(combinedLower)
        if (!hasStrongTrigger && !hasLooseTrigger) {
            return null
        }
        if (!hasStrongTrigger && looksLikeOrderContext(combinedLower, parserDictionary)) {
            return null
        }

        val candidates = mutableMapOf<String, OtpCandidate>()
        val triggerRanges = collectOtpTriggerRanges(combinedLower, parserDictionary)
        val codeTriggerRanges = parserDictionary.otpCodeTriggerPattern
            .findAll(combinedLower).map { it.range }.toList()

        for ((patternIndex, pattern) in parserDictionary.otpCodePatterns.withIndex()) {
            for (match in pattern.findAll(combinedText)) {
                val valueGroup = match.groups[1]
                val rawValue = valueGroup?.value?.ifBlank { match.value } ?: match.value
                val valueRange = valueGroup?.range ?: match.range
                val digits = rawValue.filter(Char::isDigit)
                if (digits.length !in OTP_CODE_LENGTH) {
                    continue
                }
                if (!hasOtpTokenBoundaries(combinedText, valueRange.first, valueRange.last + 1)) {
                    continue
                }
                // A number matched as part of a trigger phrase is the code itself, not an amount or phone.
                val inTrigger = codeTriggerRanges.any {
                    it.first <= valueRange.first && valueRange.last <= it.last
                }
                if (OtpCandidatePolicy.isLikelyCalendarYear(
                        textLower = combinedLower,
                        digits = digits,
                        start = valueRange.first,
                        endExclusive = valueRange.last + 1,
                        inTrigger = inTrigger
                    )
                ) {
                    continue
                }
                if (!inTrigger && OtpCandidatePolicy.isLikelyRequestOrReferenceCandidate(
                        textLower = combinedLower,
                        start = valueRange.first,
                        endExclusive = valueRange.last + 1
                    )
                ) {
                    continue
                }
                if (!inTrigger && isLikelyMoneyCandidate(
                        combinedLower,
                        valueRange.first,
                        valueRange.last + 1,
                        parserDictionary
                    )
                ) {
                    continue
                }
                if (looksLikeOrderContextAroundMatch(
                        combinedLower,
                        valueRange.first,
                        valueRange.last + 1,
                        parserDictionary
                    ) &&
                    !hasStrongTrigger
                ) {
                    continue
                }

                val candidate = OtpCandidate(
                    code = digits,
                    start = valueRange.first,
                    score = scoreOtpCandidate(
                        textLower = combinedLower,
                        rawValue = rawValue,
                        start = valueRange.first,
                        endExclusive = valueRange.last + 1,
                        patternIndex = patternIndex,
                        triggerRanges = triggerRanges,
                        inTrigger = inTrigger
                    )
                )
                val previous = candidates[digits]
                if (previous == null || candidate.score > previous.score) {
                    candidates[digits] = candidate
                }
            }
        }

        val selected = candidates.values.maxWithOrNull(
            compareBy<OtpCandidate> { it.score }
                .thenBy { -it.start }
        ) ?: return null

        return OtpMatch(
            code = selected.code,
            aggregateKey = otpAggregateKeyForCode(packageName, selected.code)
        )
    }

    private fun collectOtpTriggerRanges(
        textLower: String,
        parserDictionary: LiveParserDictionary
    ): List<IntRange> {
        val ranges = mutableListOf<IntRange>()
        parserDictionary.otpStrongTriggers.forEach { trigger ->
            val normalized = trigger.lowercase(Locale.ROOT).trim()
            if (normalized.isEmpty()) {
                return@forEach
            }
            var start = textLower.indexOf(normalized)
            while (start >= 0) {
                ranges += start until (start + normalized.length)
                start = textLower.indexOf(normalized, start + normalized.length)
            }
        }
        parserDictionary.otpLooseTriggerPattern.findAll(textLower).forEach { match ->
            ranges += match.range
        }
        return ranges
    }

    private fun scoreOtpCandidate(
        textLower: String,
        rawValue: String,
        start: Int,
        endExclusive: Int,
        patternIndex: Int,
        triggerRanges: List<IntRange>,
        inTrigger: Boolean
    ): Int {
        var score = if (patternIndex == 0 || inTrigger) 400 else 0
        val nearestTrigger = triggerRanges.minOfOrNull { triggerRange ->
            when {
                endExclusive <= triggerRange.first -> triggerRange.first - endExclusive
                start > triggerRange.last -> start - triggerRange.last - 1
                else -> 0
            }
        }
        if (nearestTrigger != null) {
            score += (220 - nearestTrigger.coerceAtMost(220))
        }
        if (rawValue.any { it == '-' || it.isWhitespace() }) {
            score += 12
        }
        score += (8 - rawValue.count(Char::isDigit)) * 3
        if (!inTrigger && isLikelyPhoneCandidate(textLower, start, endExclusive)) {
            score -= 500
        }
        return score
    }

    private fun isLikelyPhoneCandidate(
        textLower: String,
        start: Int,
        endExclusive: Int
    ): Boolean {
        val windowStart = (start - 28).coerceAtLeast(0)
        val windowEnd = (endExclusive + 28).coerceAtMost(textLower.length)
        val context = textLower.substring(windowStart, windowEnd)
        val hasPhoneMarker = Regex(
            "(?:phone|mobile|telephone|tel\\.?|call|whatsapp|телефон|мобильн|звон|номер\\s+телефона|telefon|nomor\\s+(?:telepon|hp)|\\bcep\\b|aray[ıi]n|ça[ğg]r[ıi]\\s+merkez|m[üu][şs]teri\\s+hizmet)",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(context)
        val hasInternationalPrefix = textLower
            .substring((start - 3).coerceAtLeast(0), start)
            .contains('+')
        return hasPhoneMarker || hasInternationalPrefix
    }

    private fun otpAggregateKeyForCode(packageName: String, code: String): String {
        return "otp:${packageName.lowercase(Locale.ROOT)}:$code"
    }

    private fun otpSourceKeyForPackage(packageName: String): String {
        return packageName.lowercase(Locale.ROOT)
    }

    private fun hasOtpTokenBoundaries(
        text: String,
        start: Int,
        endExclusive: Int
    ): Boolean {
        val left = if (start > 0) text[start - 1] else null
        val right = if (endExclusive < text.length) text[endExclusive] else null
        val leftOk = left == null || !left.isLetterOrDigit()
        val rightOk = right == null || !right.isLetterOrDigit()
        return leftOk && rightOk
    }

    private fun extractEntityToken(combinedText: String, parserDictionary: LiveParserDictionary): String {
        for (pattern in parserDictionary.entityTokenPatterns) {
            val match = pattern.find(combinedText) ?: continue
            val token = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (token.isNotEmpty()) {
                return token
            }
        }

        return "default"
    }

    private fun isExplicitOrderEntityToken(combinedText: String, token: String): Boolean {
        if (token == "default" || token.isBlank()) {
            return false
        }
        val tokenIndex = combinedText.indexOf(token.lowercase(Locale.ROOT))
        if (tokenIndex < 0) {
            return false
        }
        val prefixStart = (tokenIndex - 32).coerceAtLeast(0)
        val prefix = combinedText.substring(prefixStart, tokenIndex)
        return explicitOrderEntityPrefixPattern.containsMatchIn(prefix)
    }

    private fun extractCompactOrderCode(token: String): String? {
        if (token == "default" || token.isBlank()) {
            return null
        }
        if (!token.any(Char::isDigit)) {
            return null
        }

        val compact = token
            .filter { it.isLetterOrDigit() || it == '-' }
            .uppercase(Locale.ROOT)
            .take(12)

        return compact.ifBlank { null }
    }

    private fun smartRuleIdFromAggregateKey(aggregateKey: String): String {
        val firstSeparator = aggregateKey.indexOf(':')
        if (firstSeparator < 0) {
            return ""
        }
        val secondSeparator = aggregateKey.indexOf(':', firstSeparator + 1)
        if (secondSeparator < 0) {
            return ""
        }
        return aggregateKey.substring(firstSeparator + 1, secondSeparator)
    }

    private fun smartShortStatusText(
        context: Context,
        ruleId: String,
        stageValue: Int,
        parserDictionary: LiveParserDictionary
    ): String? {
        return parserDictionary.resolveStatusText(
            ruleId = ruleId,
            stageValue = stageValue,
            locale = currentLocale(context)
        )
    }

    private fun extractExternalDeviceStatusText(
        context: Context,
        notification: Notification,
        fallbackTitle: String,
        stageValue: Int,
        parserDictionary: LiveParserDictionary
    ): String? {
        val combinedText = collectNotificationText(
            notification = notification,
            fallbackTitle = fallbackTitle,
            includeRemoteViewTexts = true
        )
        val deviceName = extractConnectedDeviceName(
            text = combinedText,
            parserDictionary = parserDictionary
        )
        val statusText = parserDictionary.resolveStatusText(
            ruleId = "external_device",
            stageValue = stageValue,
            locale = currentLocale(context)
        )

        return when {
            !deviceName.isNullOrBlank() && !statusText.isNullOrBlank() -> "$deviceName · $statusText"
            !deviceName.isNullOrBlank() -> deviceName
            else -> statusText
        }
    }

    private fun extractConnectedDeviceName(
        text: String,
        parserDictionary: LiveParserDictionary
    ): String? {
        for (pattern in parserDictionary.externalDeviceNamePatterns) {
            val match = pattern.find(text) ?: continue
            val candidate = normalizeExternalDeviceName(
                raw = match.groupValues.getOrNull(1),
                parserDictionary = parserDictionary
            )
            if (!candidate.isNullOrBlank()) {
                return candidate
            }
        }
        return null
    }

    private fun normalizeExternalDeviceName(
        raw: String?,
        parserDictionary: LiveParserDictionary
    ): String? {
        val normalized = raw.orEmpty()
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('"', '\'', '«', '»', '.', ',', ':', ';')
        if (normalized.length < 2) {
            return null
        }
        val lower = normalized.lowercase(Locale.ROOT)
        if (lower in parserDictionary.externalDeviceGenericNames) {
            return null
        }
        return normalized
    }

    private fun extractVpnTrafficSpeeds(
        notification: Notification,
        fallbackTitle: String,
        parserDictionary: LiveParserDictionary
    ): VpnTrafficSpeeds? {
        val combinedText = collectNotificationText(
            notification = notification,
            fallbackTitle = fallbackTitle,
            includeRemoteViewTexts = true
        )
        return extractVpnTrafficSpeedsFromText(combinedText, parserDictionary)
    }

    private fun extractVpnTrafficSpeedsFromText(
        combinedText: String,
        parserDictionary: LiveParserDictionary
    ): VpnTrafficSpeeds? {
        if (combinedText.isBlank()) {
            return null
        }

        val fallbackSpeeds = parserDictionary.vpnSpeedPattern.findAll(combinedText)
            .map { normalizeVpnSpeedToken(it.value) }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(2)
            .toList()

        var incoming = extractDirectionalVpnSpeed(
            text = combinedText,
            speedPattern = parserDictionary.vpnSpeedPattern,
            markers = parserDictionary.vpnDownloadMarkers
        )
        var outgoing = extractDirectionalVpnSpeed(
            text = combinedText,
            speedPattern = parserDictionary.vpnSpeedPattern,
            markers = parserDictionary.vpnUploadMarkers
        )
        if (!incoming.isNullOrBlank() || !outgoing.isNullOrBlank()) {
            if (outgoing.isNullOrBlank()) {
                outgoing = pickFallbackVpnSpeed(
                    candidates = fallbackSpeeds,
                    exclude = incoming
                )
            }
            if (incoming.isNullOrBlank()) {
                incoming = pickFallbackVpnSpeed(
                    candidates = fallbackSpeeds,
                    exclude = outgoing
                )
            }
            return VpnTrafficSpeeds(
                outgoingSpeed = outgoing,
                incomingSpeed = incoming
            )
        }

        if (fallbackSpeeds.isEmpty()) {
            return null
        }
        if (fallbackSpeeds.size == 1) {
            return VpnTrafficSpeeds(
                outgoingSpeed = fallbackSpeeds.first(),
                incomingSpeed = null
            )
        }
        return VpnTrafficSpeeds(
            outgoingSpeed = fallbackSpeeds[0],
            incomingSpeed = fallbackSpeeds[1]
        )
    }

    private fun pickFallbackVpnSpeed(
        candidates: List<String>,
        exclude: String?
    ): String? {
        if (candidates.isEmpty()) {
            return null
        }
        if (exclude.isNullOrBlank()) {
            return candidates.first()
        }
        val different = candidates.firstOrNull { !it.equals(exclude, ignoreCase = true) }
        return different ?: candidates.firstOrNull()
    }

    private fun formatDominantVpnTrafficText(vpnTraffic: VpnTrafficSpeeds?): String? {
        vpnTraffic ?: return null
        val outgoing = vpnTraffic.outgoingSpeed
        val incoming = vpnTraffic.incomingSpeed
        if (outgoing.isNullOrBlank() && incoming.isNullOrBlank()) {
            return null
        }
        if (outgoing.isNullOrBlank()) {
            return formatVpnIncomingToken(incoming)
        }
        if (incoming.isNullOrBlank()) {
            return formatVpnOutgoingToken(outgoing)
        }

        val outgoingMagnitude = parseVpnSpeedMagnitude(outgoing)
        val incomingMagnitude = parseVpnSpeedMagnitude(incoming)

        return when {
            outgoingMagnitude == null && incomingMagnitude == null ->
                formatVpnOutgoingToken(outgoing)

            outgoingMagnitude == null ->
                formatVpnIncomingToken(incoming)

            incomingMagnitude == null ->
                formatVpnOutgoingToken(outgoing)

            outgoingMagnitude > incomingMagnitude ->
                formatVpnOutgoingToken(outgoing)

            else ->
                formatVpnIncomingToken(incoming)
        }
    }

    private fun parseVpnSpeedMagnitude(speed: String?): Double? {
        val normalized = speed.orEmpty()
            .replace(" ", "")
            .replace(',', '.')
            .lowercase(Locale.ROOT)
        if (normalized.isBlank()) {
            return null
        }

        var numberEnd = 0
        while (numberEnd < normalized.length) {
            val ch = normalized[numberEnd]
            if (!ch.isDigit() && ch != '.') {
                break
            }
            numberEnd += 1
        }
        if (numberEnd == 0) {
            return null
        }

        val numericValue = normalized.substring(0, numberEnd).toDoubleOrNull() ?: return null
        val unitChar = normalized.drop(numberEnd).firstOrNull()
        val multiplier = when (unitChar) {
            'k', 'к' -> 1_000.0
            'm', 'м' -> 1_000_000.0
            'g', 'г' -> 1_000_000_000.0
            't', 'т' -> 1_000_000_000_000.0
            else -> 1.0
        }
        return numericValue * multiplier
    }

    private fun formatVpnOutgoingToken(speed: String?): String? {
        if (speed.isNullOrBlank()) {
            return null
        }
        return "↑$speed"
    }

    private fun formatVpnIncomingToken(speed: String?): String? {
        if (speed.isNullOrBlank()) {
            return null
        }
        return "↓$speed"
    }

    private fun extractDirectionalVpnSpeed(
        text: String,
        speedPattern: Regex,
        markers: Set<String>
    ): String? {
        var bestSpeed: String? = null
        var bestDistance: Int? = null
        for (match in speedPattern.findAll(text)) {
            val distance = nearestMarkerDistance(
                text = text,
                start = match.range.first,
                endExclusive = match.range.last + 1,
                markers = markers
            ) ?: continue
            val normalizedSpeed = normalizeVpnSpeedToken(match.value)
            if (normalizedSpeed.isBlank()) {
                continue
            }
            if (bestDistance == null || distance < bestDistance) {
                bestDistance = distance
                bestSpeed = normalizedSpeed
            }
        }
        return bestSpeed
    }

    private fun nearestMarkerDistance(
        text: String,
        start: Int,
        endExclusive: Int,
        markers: Set<String>
    ): Int? {
        if (markers.isEmpty() || text.isEmpty()) {
            return null
        }
        val windowStart = (start - 24).coerceAtLeast(0)
        val windowEnd = (endExclusive + 24).coerceAtMost(text.length)
        val context = text.substring(windowStart, windowEnd)

        var bestDistance: Int? = null
        for (marker in markers) {
            val ranges = markerRangesInContext(context, marker)
            for (range in ranges) {
                val markerStart = windowStart + range.first
                val markerEndExclusive = windowStart + range.last + 1
                val distance = when {
                    markerEndExclusive <= start -> start - markerEndExclusive
                    markerStart >= endExclusive -> markerStart - endExclusive
                    else -> 0
                }
                if (bestDistance == null || distance < bestDistance) {
                    bestDistance = distance
                }
            }
        }
        return bestDistance
    }

    private fun markerRangesInContext(context: String, marker: String): List<IntRange> {
        val normalized = marker.trim()
        if (normalized.isEmpty()) {
            return emptyList()
        }

        val hasWordChars = normalized.any { it.isLetterOrDigit() }
        if (hasWordChars) {
            return Regex("\\b${Regex.escape(normalized)}\\b", setOf(RegexOption.IGNORE_CASE))
                .findAll(context)
                .map { it.range }
                .toList()
        }

        val ranges = mutableListOf<IntRange>()
        var fromIndex = 0
        while (fromIndex < context.length) {
            val index = context.indexOf(normalized, fromIndex)
            if (index < 0) {
                break
            }
            ranges += index until (index + normalized.length)
            fromIndex = index + normalized.length
        }
        return ranges
    }

    private fun normalizeVpnSpeedToken(raw: String): String {
        return raw
            .replace(Regex("\\s+"), "")
            .replace("/с", "/s")
            .replace("/С", "/s")
            .replace("сек", "s", ignoreCase = true)
    }

    private fun extractNavigationDistanceText(
        notification: Notification,
        fallbackTitle: String,
        parserDictionary: LiveParserDictionary
    ): String? {
        val combinedText = collectNotificationText(
            notification = notification,
            fallbackTitle = fallbackTitle,
            includeRemoteViewTexts = true
        )
        val match = parserDictionary.navigationDistancePattern.find(combinedText) ?: return null
        return match.value
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { null }
    }

    private fun extractWeatherTemperatureText(
        notification: Notification,
        fallbackTitle: String,
        parserDictionary: LiveParserDictionary
    ): String? {
        val combinedText = collectNotificationText(
            notification = notification,
            fallbackTitle = fallbackTitle,
            includeRemoteViewTexts = true
        )
        return extractWeatherTemperatureFromText(combinedText, parserDictionary)
    }

    private fun extractWeatherTemperatureFromText(
        combinedText: String,
        parserDictionary: LiveParserDictionary
    ): String? {
        val match = parserDictionary.weatherTemperaturePattern.find(combinedText) ?: return null
        val rawNumber = normalizeWeatherTemperatureValue(match.groupValues.getOrNull(1))
        if (rawNumber.isBlank()) {
            return null
        }
        val baseTemperature = formatWeatherTemperature(
            value = rawNumber,
            unit = inferWeatherTemperatureUnit(combinedText)
        )
        val conditionEmoji = extractWeatherConditionEmoji(combinedText, parserDictionary)
        return if (conditionEmoji != null) {
            "$conditionEmoji $baseTemperature"
        } else {
            baseTemperature
        }
    }

    private fun normalizeWeatherTemperatureValue(rawValue: String?): String {
        return rawValue.orEmpty()
            .replace('−', '-')
            .trim()
    }

    private fun inferWeatherTemperatureUnit(text: String): String? {
        return when {
            weatherCelsiusPattern.containsMatchIn(text) -> "C"
            weatherFahrenheitPattern.containsMatchIn(text) -> "F"
            else -> null
        }
    }

    private fun formatWeatherTemperature(value: String, unit: String?): String {
        return if (unit != null) "$value°$unit" else "$value°"
    }

    private fun currentLocale(context: Context): Locale? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.resources.configuration.locales.get(0)
        } else {
            @Suppress("DEPRECATION")
            context.resources.configuration.locale
        }
    }

    private fun isRussianLocale(context: Context): Boolean {
        return NativeAppStrings.language(context) == "ru"
    }

    private fun isLikelyMoneyCandidate(
        textLower: String,
        start: Int,
        endExclusive: Int,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        val windowStart = (start - 18).coerceAtLeast(0)
        val windowEnd = (endExclusive + 18).coerceAtMost(textLower.length)
        val context = textLower.substring(windowStart, windowEnd)
        return parserDictionary.moneyContextPattern.containsMatchIn(context)
    }

    private fun looksLikeOrderContext(textLower: String, parserDictionary: LiveParserDictionary): Boolean {
        return parserDictionary.orderContextHints.any(textLower::contains)
    }

    private fun looksLikeOrderContextAroundMatch(
        textLower: String,
        start: Int,
        endExclusive: Int,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        val windowStart = (start - 24).coerceAtLeast(0)
        val windowEnd = (endExclusive + 24).coerceAtMost(textLower.length)
        val context = textLower.substring(windowStart, windowEnd)
        return looksLikeOrderContext(context, parserDictionary)
    }

    private fun shouldAutoCopyOtpLocked(
        state: OtpAggregateState,
        code: String
    ): Boolean {
        if (state.lastAutoCopiedCode != code) {
            state.lastAutoCopiedCode = code
            return true
        }

        return false
    }

    private fun copyOtpToClipboard(context: Context, code: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("OTP", code))
    }

    private fun startOtpAutoCopyAnimation(
        context: Context,
        manager: NotificationManagerCompat,
        sbn: StatusBarNotification,
        appPresentationOverride: AppPresentationOverride,
        otpMatch: OtpMatch
    ) {
        val generation = synchronized(stateLock) {
            val nextGeneration = ++animationGenerationCounter
            otpAnimationGenerations[otpMatch.aggregateKey] = nextGeneration
            nextGeneration
        }

        val copiedLabel = when {
            isRussianLocale(context) -> "Скопировано"
            NativeAppStrings.language(context) == "zh" -> "已复制"
            NativeAppStrings.language(context) == "es" -> "Copiado"
            NativeAppStrings.language(context) == "de" -> "Kopiert"
            NativeAppStrings.language(context) == "tr" -> "Kopyalandı"
            else -> "Copied"
        }

        scheduleOtpAnimationStep(
            context = context,
            manager = manager,
            sbn = sbn,
            appPresentationOverride = appPresentationOverride,
            otpMatch = otpMatch,
            generation = generation,
            delayMs = OTP_AUTOCOPY_COPIED_SHOW_DELAY_MS,
            otpShortTextOverride = copiedLabel
        )

        scheduleOtpAnimationStep(
            context = context,
            manager = manager,
            sbn = sbn,
            appPresentationOverride = appPresentationOverride,
            otpMatch = otpMatch,
            generation = generation,
            delayMs = OTP_AUTOCOPY_COPIED_SHOW_DELAY_MS + OTP_AUTOCOPY_COPIED_SHOW_DURATION_MS,
            otpShortTextOverride = null
        )
    }

    private fun scheduleOtpAnimationStep(
        context: Context,
        manager: NotificationManagerCompat,
        sbn: StatusBarNotification,
        appPresentationOverride: AppPresentationOverride,
        otpMatch: OtpMatch,
        generation: Long,
        delayMs: Long,
        otpShortTextOverride: String?
    ) {
        animationHandler.postDelayed({
            if (!isOtpAnimationGenerationCurrent(otpMatch.aggregateKey, generation)) {
                return@postDelayed
            }
            try {
                val notification = buildMirroredNotification(
                    context = context,
                    sbn = sbn,
                    appPresentationOverride = appPresentationOverride,
                    mirrorChannel = MirrorNotificationChannel.OTP_CODES,
                    progressOverride = null,
                    otpOverride = otpMatch,
                    smartShortTextOverride = null,
                    requestPromoted = true,
                    otpShortTextOverride = otpShortTextOverride
                )
                notifyWithPromotionFallback(
                    context = context,
                    manager = manager,
                    notificationId = mirrorIdForKey(otpMatch.aggregateKey),
                    mirrorKey = otpMatch.aggregateKey,
                    promotedNotification = notification,
                    sbn = sbn,
                    appPresentationOverride = appPresentationOverride,
                    mirrorChannel = MirrorNotificationChannel.OTP_CODES,
                    progressOverride = null,
                    otpOverride = otpMatch,
                    smartShortTextOverride = null,
                    otpShortTextOverride = otpShortTextOverride
                )
            } catch (error: Throwable) {
                Log.e(TAG, "Failed OTP auto-copy animation update: ${otpMatch.aggregateKey}", error)
            }
        }, delayMs)
    }

    private fun isOtpAnimationGenerationCurrent(aggregateKey: String, generation: Long): Boolean {
        return synchronized(stateLock) {
            val state = otpAggregateStates[aggregateKey] ?: return@synchronized false
            if (state.activeSbnKeys.isEmpty()) {
                return@synchronized false
            }
            otpAnimationGenerations[aggregateKey] == generation
        }
    }

    private fun buildSmartAnimatedIslandTokens(
        ruleId: String,
        notification: Notification,
        fallbackTitle: String,
        primaryStatus: String?,
        compactOrderCode: String?,
        parserDictionary: LiveParserDictionary
    ): List<String?> {
        val combinedText = collectNotificationText(
            notification = notification,
            fallbackTitle = fallbackTitle,
            includeRemoteViewTexts = true
        )
        return when (ruleId) {
            "food" -> {
                listOf(
                    primaryStatus,
                    compactOrderCode ?: extractCompactOrderCode(combinedText)
                )
            }

            "navigation" -> {
                listOf(
                    primaryStatus,
                    extractNavigationInstructionToken(combinedText, parserDictionary)
                )
            }

            "weather" -> {
                listOf(
                    extractWeatherDayToken(combinedText, parserDictionary),
                    primaryStatus,
                    extractWeatherConditionToken(combinedText, parserDictionary)
                )
            }

            else -> listOf(primaryStatus)
        }
    }

    private fun startSmartIslandAnimation(
        context: Context,
        manager: NotificationManagerCompat,
        aggregateKey: String,
        sbn: StatusBarNotification,
        appPresentationOverride: AppPresentationOverride,
        mirrorChannel: MirrorNotificationChannel,
        progressOverride: ProgressOverride?,
        smartRuleId: String,
        tokens: List<String?>,
        initialToken: String?
    ) {
        if (tokens.isEmpty()) {
            return
        }
        val prefs = ConverterPrefs(context)
        val aospCuttingEnabled = prefs.getAospCuttingEnabled()
        val aospCuttingLength = prefs.getAospCuttingLength()
        val normalizedTokens = tokens.map {
            normalizeAnimatedToken(it, aospCuttingEnabled, aospCuttingLength)
        }
        val normalizedInitial = normalizeAnimatedToken(
            initialToken,
            aospCuttingEnabled,
            aospCuttingLength
        )
        val uniqueRenderableTokens = normalizedTokens
            .mapNotNull { it }
            .distinctBy { it.lowercase(Locale.ROOT) }
        val generationToStart = synchronized(stateLock) {
            if (uniqueRenderableTokens.size < 2) {
                smartAnimationGenerations.remove(aggregateKey)
                smartAnimationStates.remove(aggregateKey)
                return@synchronized null
            }

            val existingState = smartAnimationStates[aggregateKey]
            if (existingState != null && smartAnimationGenerations.containsKey(aggregateKey)) {
                existingState.sbn = sbn
                existingState.appPresentationOverride = appPresentationOverride
                existingState.mirrorChannel = mirrorChannel
                existingState.progressOverride = progressOverride
                existingState.smartRuleId = smartRuleId
                existingState.tokens = normalizedTokens
                if (!normalizedInitial.isNullOrBlank() &&
                    normalizedTokens.any { it.equals(normalizedInitial, ignoreCase = true) } &&
                    existingState.lastShownToken.isNullOrBlank()
                ) {
                    existingState.lastShownToken = normalizedInitial
                }
                return@synchronized null
            }

            val nextGeneration = ++animationGenerationCounter
            smartAnimationGenerations[aggregateKey] = nextGeneration
            smartAnimationStates[aggregateKey] = SmartAnimationState(
                sbn = sbn,
                appPresentationOverride = appPresentationOverride,
                mirrorChannel = mirrorChannel,
                progressOverride = progressOverride,
                smartRuleId = smartRuleId,
                tokens = normalizedTokens,
                nextIndex = 0,
                lastShownToken = normalizedInitial
            )
            nextGeneration
        } ?: return

        scheduleSmartAnimationStep(
            context = context,
            manager = manager,
            aggregateKey = aggregateKey,
            generation = generationToStart
        )
    }

    private fun scheduleSmartAnimationStep(
        context: Context,
        manager: NotificationManagerCompat,
        aggregateKey: String,
        generation: Long
    ) {
        animationHandler.postDelayed({
            val frame = synchronized(stateLock) {
                if (!isSmartAnimationGenerationCurrentLocked(aggregateKey, generation)) {
                    return@synchronized null
                }
                if (!ConverterPrefs(context).getAnimatedIslandEnabled()) {
                    if (smartAnimationGenerations[aggregateKey] == generation) {
                        smartAnimationGenerations.remove(aggregateKey)
                    }
                    smartAnimationStates.remove(aggregateKey)
                    return@synchronized null
                }
                val animationState = smartAnimationStates[aggregateKey] ?: return@synchronized null
                val nextToken = pickNextSmartAnimationToken(
                    tokens = animationState.tokens,
                    startIndex = animationState.nextIndex,
                    lastShownToken = animationState.lastShownToken
                ) ?: return@synchronized null

                animationState.nextIndex = nextToken.nextIndex
                animationState.lastShownToken = nextToken.token
                SmartAnimationFrame(
                    sbn = animationState.sbn,
                    appPresentationOverride = animationState.appPresentationOverride,
                    mirrorChannel = animationState.mirrorChannel,
                    progressOverride = animationState.progressOverride,
                    smartRuleId = animationState.smartRuleId,
                    token = nextToken.token
                )
            } ?: return@postDelayed

            try {
                val notification = buildMirroredNotification(
                    context = context,
                    sbn = frame.sbn,
                    appPresentationOverride = frame.appPresentationOverride,
                    mirrorChannel = frame.mirrorChannel,
                    progressOverride = frame.progressOverride,
                    otpOverride = null,
                    smartShortTextOverride = frame.token,
                    smartRuleId = frame.smartRuleId,
                    requestPromoted = true
                )
                notifyWithPromotionFallback(
                    context = context,
                    manager = manager,
                    notificationId = mirrorIdForKey(aggregateKey),
                    mirrorKey = aggregateKey,
                    promotedNotification = notification,
                    sbn = frame.sbn,
                    appPresentationOverride = frame.appPresentationOverride,
                    mirrorChannel = frame.mirrorChannel,
                    progressOverride = frame.progressOverride,
                    otpOverride = null,
                    smartShortTextOverride = frame.token,
                    smartRuleId = frame.smartRuleId
                )
            } catch (error: Throwable) {
                Log.e(TAG, "Failed smart island animation update: $aggregateKey", error)
            }
            if (!isSmartAnimationGenerationCurrent(aggregateKey, generation)) {
                return@postDelayed
            }
            scheduleSmartAnimationStep(
                context = context,
                manager = manager,
                aggregateKey = aggregateKey,
                generation = generation
            )
        }, nextSmartIslandDelayMs(context))
    }

    private fun isSmartAnimationGenerationCurrent(aggregateKey: String, generation: Long): Boolean {
        return synchronized(stateLock) {
            isSmartAnimationGenerationCurrentLocked(aggregateKey, generation)
        }
    }

    private fun isSmartAnimationGenerationCurrentLocked(aggregateKey: String, generation: Long): Boolean {
        if (isUserDismissedMirrorLocked(aggregateKey)) return false
        val state = aggregateStates[aggregateKey] ?: return false
        if (state.activeSbnKeys.isEmpty()) {
            return false
        }
        if (!smartAnimationStates.containsKey(aggregateKey)) {
            return false
        }
        return smartAnimationGenerations[aggregateKey] == generation
    }

    private fun pickNextSmartAnimationToken(
        tokens: List<String?>,
        startIndex: Int,
        lastShownToken: String?
    ): SmartAnimationToken? {
        if (tokens.isEmpty()) {
            return null
        }
        var index = ((startIndex % tokens.size) + tokens.size) % tokens.size
        var attemptsLeft = tokens.size
        while (attemptsLeft > 0) {
            val token = tokens[index]
            if (!token.isNullOrBlank() && !token.equals(lastShownToken, ignoreCase = true)) {
                return SmartAnimationToken(
                    token = token,
                    nextIndex = (index + 1) % tokens.size
                )
            }
            index = (index + 1) % tokens.size
            attemptsLeft -= 1
        }
        return null
    }

    private fun nextSmartIslandDelayMs(context: Context): Long {
        return ConverterPrefs(context).getAnimatedIslandUpdateFrequencyMs().toLong()
    }

    private fun normalizeAnimatedToken(
        raw: String?,
        aospCuttingEnabled: Boolean,
        aospCuttingLength: Int
    ): String? {
        val normalized = raw.orEmpty()
            .replace(Regex("\\s+"), " ")
            .trim()
        val normalizedLengthSafe = safeTakeByGraphemes(normalized, SMART_ISLAND_TOKEN_MAX_LENGTH)
        if (normalizedLengthSafe.isBlank()) {
            return null
        }
        return limitIslandText(
            normalizedLengthSafe,
            aospCuttingEnabled,
            aospCuttingLength
        )
            .trim()
            .ifBlank { null }
    }

    private fun extractNavigationInstructionToken(
        text: String,
        parserDictionary: LiveParserDictionary
    ): String? {
        val match = parserDictionary.navigationInstructionPattern.find(text) ?: return null
        return match.value
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { null }
    }

    private fun extractWeatherDayToken(
        text: String,
        parserDictionary: LiveParserDictionary
    ): String? {
        val match = parserDictionary.weatherDayPattern.find(text) ?: return null
        return match.value.trim().ifBlank { null }
    }

    private fun extractWeatherConditionToken(
        text: String,
        parserDictionary: LiveParserDictionary
    ): String? {
        val match = parserDictionary.weatherConditionPattern.find(text) ?: return null
        return match.value.trim().ifBlank { null }
    }

    private fun extractWeatherConditionEmoji(
        text: String,
        parserDictionary: LiveParserDictionary
    ): String? {
        return when {
            parserDictionary.weatherConditionThunderPattern.containsMatchIn(text) -> "\u26c8\ufe0f"
            parserDictionary.weatherConditionRainPattern.containsMatchIn(text) -> "\ud83c\udf27\ufe0f"
            parserDictionary.weatherConditionSnowPattern.containsMatchIn(text) -> "\u2744\ufe0f"
            parserDictionary.weatherConditionFogPattern.containsMatchIn(text) -> "\ud83c\udf2b\ufe0f"
            parserDictionary.weatherConditionWindPattern.containsMatchIn(text) -> "\ud83c\udf2c\ufe0f"
            parserDictionary.weatherConditionSunPattern.containsMatchIn(text) -> "\u2600\ufe0f"
            parserDictionary.weatherConditionCloudPattern.containsMatchIn(text) -> "\u2601\ufe0f"
            else -> null
        }
    }

    private fun applySmallIcon(
        context: Context,
        builder: NotificationCompat.Builder,
        sourceIcon: IconCompat?
    ) {
        builder.setSmallIcon(
            sourceIcon ?: IconCompat.createWithResource(
                context,
                AppIcons.resolve(
                    R.drawable.ic_stat_liveupdate,
                    ConverterPrefs(context).getOneUiIconsEnabled()
                )
            )
        )
    }

    private fun resolveSourceSmallIcon(context: Context, sbn: StatusBarNotification): IconCompat? {
        val source = sbn.notification

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val frameworkSmallIcon = source.smallIcon
            if (frameworkSmallIcon != null) {
                try {
                    return IconCompat.createFromIcon(context, frameworkSmallIcon)
                } catch (_: Exception) {
                }
            }
        }

        val legacyIconRes = source.icon
        if (legacyIconRes == 0) {
            return null
        }

        return try {
            val packageContext = context.createPackageContext(sbn.packageName, 0)
            IconCompat.createWithResource(
                packageContext.resources,
                sbn.packageName,
                legacyIconRes
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveAppSmallIcon(context: Context, packageName: String): IconCompat? =
        AppMetadataCache.get(context, packageName).smallIcon

    private fun resolveAppLargeIconBitmap(context: Context, packageName: String): Bitmap? =
        AppMetadataCache.get(context, packageName).largeIcon

    private fun resolveReadableLargeIcon(
        context: Context,
        packageName: String,
        source: Bitmap?
    ): Bitmap? {
        if (source == null) {
            return resolveAppLargeIconBitmap(context, packageName)
        }

        val sourceStats = analyzeBitmapContrast(source)
        if (!sourceStats.isNearlyWhite) {
            return source
        }

        val appIcon = resolveAppLargeIconBitmap(context, packageName)
        if (appIcon != null && !analyzeBitmapContrast(appIcon).isNearlyWhite) {
            return appIcon
        }

        return if (sourceStats.visibleRatio < 0.72f) {
            placeLightGlyphOnContrastBackground(source)
        } else {
            null
        }
    }

    private fun analyzeBitmapContrast(bitmap: Bitmap): BitmapContrastStats {
        if (bitmap.width <= 0 || bitmap.height <= 0) {
            return BitmapContrastStats(isNearlyWhite = false, visibleRatio = 0f)
        }

        val sampleColumns = minOf(bitmap.width, 24)
        val sampleRows = minOf(bitmap.height, 24)
        var visible = 0
        var light = 0
        val total = sampleColumns * sampleRows
        for (row in 0 until sampleRows) {
            val y = ((row + 0.5f) * bitmap.height / sampleRows)
                .toInt()
                .coerceIn(0, bitmap.height - 1)
            for (column in 0 until sampleColumns) {
                val x = ((column + 0.5f) * bitmap.width / sampleColumns)
                    .toInt()
                    .coerceIn(0, bitmap.width - 1)
                val color = bitmap.getPixel(x, y)
                if (Color.alpha(color) < 40) {
                    continue
                }
                visible += 1
                val luminance = (
                        Color.red(color) * 0.2126f +
                                Color.green(color) * 0.7152f +
                                Color.blue(color) * 0.0722f
                        ) / 255f
                if (luminance >= 0.9f) {
                    light += 1
                }
            }
        }
        val visibleRatio = if (total == 0) 0f else visible.toFloat() / total.toFloat()
        val lightRatio = if (visible == 0) 0f else light.toFloat() / visible.toFloat()
        return BitmapContrastStats(
            isNearlyWhite = visible > 0 && lightRatio >= 0.86f,
            visibleRatio = visibleRatio
        )
    }

    private fun placeLightGlyphOnContrastBackground(source: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(
            source.width.coerceAtLeast(1),
            source.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(result)
        val size = minOf(result.width, result.height).toFloat()
        val left = (result.width - size) / 2f
        val top = (result.height - size) / 2f
        val bounds = RectF(left, top, left + size, top + size)
        canvas.drawOval(bounds, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(38, 48, 47)
        })
        val inset = size * 0.12f
        canvas.drawBitmap(
            source,
            null,
            RectF(
                bounds.left + inset,
                bounds.top + inset,
                bounds.right - inset,
                bounds.bottom - inset
            ),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return result
    }

    private fun resolveSourceLargeIconBitmap(context: Context, notification: Notification): Bitmap? {
        val extras = notification.extras
        val fromExtras = extras.get(Notification.EXTRA_LARGE_ICON)
        when (fromExtras) {
            is Bitmap -> return fromExtras
            is android.graphics.drawable.Icon -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    iconToBitmap(context, fromExtras)?.let { return it }
                }
            }
        }

        val fromBigExtras = extras.get(Notification.EXTRA_LARGE_ICON_BIG)
        when (fromBigExtras) {
            is Bitmap -> return fromBigExtras
            is android.graphics.drawable.Icon -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    iconToBitmap(context, fromBigExtras)?.let { return it }
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            notification.getLargeIcon()?.let { return iconToBitmap(context, it) }
        }

        @Suppress("DEPRECATION")
        return notification.largeIcon
    }

    private fun resolveRemoteDrawableAssets(
        context: Context,
        sbn: StatusBarNotification
    ): RemoteDrawableAssets? {
        val packageContext = try {
            context.createPackageContext(sbn.packageName, 0)
        } catch (_: Exception) {
            return null
        }

        val resources = packageContext.resources
        val source = sbn.notification
        val drawableResId =
            extractFirstRemoteDrawableResId(source.contentView, resources)
                ?: extractFirstRemoteDrawableResId(source.bigContentView, resources)
                ?: extractFirstRemoteDrawableResId(source.headsUpContentView, resources)
                ?: return null

        val rawBitmap = try {
            packageContext.getDrawable(drawableResId)?.let { drawable ->
                drawableToBitmap(drawable)
            }
        } catch (_: Exception) {
            null
        }
        val bitmap = rawBitmap?.let(::tintBitmapWhite)
        val icon = bitmap?.let {
            runCatching { IconCompat.createWithBitmap(it) }.getOrNull()
        } ?: runCatching {
            IconCompat.createWithResource(resources, sbn.packageName, drawableResId)
        }.getOrNull()

        if (icon == null && bitmap == null) {
            return null
        }
        return RemoteDrawableAssets(
            icon = icon,
            bitmap = bitmap
        )
    }

    private fun iconToBitmap(context: Context, icon: android.graphics.drawable.Icon): Bitmap? {
        return try {
            icon.loadDrawable(context)?.let(::drawableToBitmap)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is android.graphics.drawable.BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.coerceAtLeast(1).coerceAtMost(512)
        val height = drawable.intrinsicHeight.coerceAtLeast(1).coerceAtMost(512)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun tintBitmapWhite(source: Bitmap): Bitmap {
        val mutableSource =
            if (source.config == Bitmap.Config.ARGB_8888 && source.isMutable) {
                source
            } else {
                source.copy(Bitmap.Config.ARGB_8888, true)
            } ?: source

        val result = Bitmap.createBitmap(
            mutableSource.width,
            mutableSource.height,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(mutableSource, 0f, 0f, paint)
        return result
    }

    private fun extractRemoteViewTexts(notification: Notification): List<String> {
        val values = linkedSetOf<String>()
        val remoteViews = listOfNotNull(
            notification.contentView,
            notification.bigContentView,
            notification.headsUpContentView
        )

        for (rv in remoteViews) {
            val actions = getRemoteViewActions(rv)
            for (action in actions) {
                val fields = collectAllDeclaredFields(action.javaClass)
                val methodName = fields.firstNotNullOfOrNull { field ->
                    val normalized = field.name.removePrefix("m").lowercase(Locale.ROOT)
                    if (normalized != "methodname") {
                        null
                    } else {
                        runCatching {
                            field.isAccessible = true
                            field.get(action) as? String
                        }.getOrNull()
                    }
                }?.lowercase(Locale.ROOT).orEmpty()
                val likelyTextAction =
                    methodName.contains("settext") || methodName.contains("setcharsequence")

                for (field in fields) {
                    val value = runCatching {
                        field.isAccessible = true
                        field.get(action)
                    }.getOrNull()
                    when (value) {
                        is CharSequence -> {
                            val normalized = value.toString().trim()
                            if (normalized.isNotEmpty()) {
                                if (likelyTextAction || field.name.contains("text", ignoreCase = true)) {
                                    values.add(normalized)
                                }
                            }
                        }

                        is Array<*> -> {
                            value.filterIsInstance<CharSequence>()
                                .map { it.toString().trim() }
                                .filter { it.isNotEmpty() }
                                .forEach(values::add)
                        }
                    }
                }
            }
        }
        return values.toList()
    }

    private fun extractFirstRemoteDrawableResId(
        rv: android.widget.RemoteViews?,
        resources: android.content.res.Resources
    ): Int? {
        val actions = getRemoteViewActions(rv)
        if (actions.isEmpty()) {
            return null
        }

        for (action in actions) {
            val fields = collectAllDeclaredFields(action.javaClass)
            val actionClassName = action.javaClass.name.lowercase(Locale.ROOT)
            var methodName = ""
            val candidates = mutableListOf<Pair<String, Int>>()

            for (field in fields) {
                val value = runCatching {
                    field.isAccessible = true
                    field.get(action)
                }.getOrNull() ?: continue
                val normalizedName = field.name.removePrefix("m").lowercase(Locale.ROOT)
                if (normalizedName == "methodname" && value is String) {
                    methodName = value.lowercase(Locale.ROOT)
                }
                candidates.addAll(extractDrawableResIdCandidates(value, normalizedName))
            }

            val looksLikeImageAction =
                methodName.contains("icon") ||
                        methodName.contains("image") ||
                        methodName.contains("drawable") ||
                        actionClassName.contains("icon") ||
                        actionClassName.contains("image") ||
                        actionClassName.contains("drawable")
            if (!looksLikeImageAction) {
                continue
            }

            for ((fieldName, resId) in candidates) {
                val isResourceField =
                    fieldName.contains("res") ||
                            fieldName.contains("icon") ||
                            fieldName.contains("drawable") ||
                            fieldName.contains("value")
                if (!isResourceField) {
                    continue
                }
                if (isDrawableResource(resources, resId)) {
                    return resId
                }
            }
        }
        return null
    }

    private fun extractDrawableResIdCandidates(value: Any, fieldName: String): List<Pair<String, Int>> {
        val candidates = mutableListOf<Pair<String, Int>>()
        when (value) {
            is Int -> {
                if (value > 0) {
                    candidates += fieldName to value
                }
            }

            is IntArray -> {
                value.filter { it > 0 }.forEachIndexed { index, item ->
                    candidates += "$fieldName:$index" to item
                }
            }

            is Array<*> -> {
                value.forEachIndexed { index, item ->
                    if (item != null) {
                        candidates += extractDrawableResIdCandidates(item, "$fieldName:$index")
                    }
                }
            }

            is List<*> -> {
                value.forEachIndexed { index, item ->
                    if (item != null) {
                        candidates += extractDrawableResIdCandidates(item, "$fieldName:$index")
                    }
                }
            }

            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                    value is android.graphics.drawable.Icon &&
                    value.type == android.graphics.drawable.Icon.TYPE_RESOURCE
                ) {
                    val resId = value.resId
                    if (resId > 0) {
                        candidates += "$fieldName:icon" to resId
                    }
                }
            }
        }
        return candidates
    }

    private fun getRemoteViewActions(rv: android.widget.RemoteViews?): List<Any> {
        rv ?: return emptyList()
        return try {
            val actionsField = rv.javaClass.getDeclaredField("mActions")
            actionsField.isAccessible = true
            (actionsField.get(rv) as? List<*>)?.filterNotNull() ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun collectAllDeclaredFields(clazz: Class<*>): List<java.lang.reflect.Field> {
        val fields = mutableListOf<java.lang.reflect.Field>()
        var current: Class<*>? = clazz
        while (current != null && current != Any::class.java) {
            fields.addAll(current.declaredFields)
            current = current.superclass
        }
        return fields
    }

    private fun isDrawableResource(resources: android.content.res.Resources, resId: Int): Boolean {
        return try {
            val typeName = resources.getResourceTypeName(resId)
            typeName == "drawable" || typeName == "mipmap"
        } catch (_: Exception) {
            false
        }
    }

    private fun buildCopyOtpAction(
        context: Context,
        sbn: StatusBarNotification,
        otpCode: String
    ): NotificationCompat.Action {
        val copyIntent = Intent(context, OtpCopyReceiver::class.java).apply {
            action = OtpCopyReceiver.ACTION_COPY_OTP
            putExtra(OtpCopyReceiver.EXTRA_OTP_CODE, otpCode)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            mirrorIdForKey("${sbn.key}:otp_copy"),
            copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Action.Builder(
            IconCompat.createWithResource(
                context,
                AppIcons.resolve(
                    R.drawable.ic_content_copy_24,
                    ConverterPrefs(context).getOneUiIconsEnabled()
                )
            ),
            otpActionLabel(context),
            pendingIntent
        ).build()
    }

    private fun otpActionLabel(context: Context): String {
        return NativeAppStrings.text(context, "Copy code", "Скопировать код", "Copiar código", "Code kopieren", "Kodu kopyala")
    }

    private fun extractAccentColorFromBitmap(bitmap: Bitmap?): Int? {
        bitmap ?: return null
        return runCatching {
            val sampleSize = 24
            val scaled = if (bitmap.width != sampleSize || bitmap.height != sampleSize) {
                Bitmap.createScaledBitmap(bitmap, sampleSize, sampleSize, true)
            } else {
                bitmap
            }
            val pixels = IntArray(scaled.width * scaled.height)
            scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
            if (scaled !== bitmap) scaled.recycle()
            AppAccentColorPolicy.extractDominantColorFromPixels(pixels)
        }.getOrNull()
    }

    private fun resolveExtractedAppAccentColor(context: Context, packageName: String): Int? {
        val key = packageName.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return null
        val cached = appIconColorCache[key]
        if (cached != null) {
            return cached.takeIf { it != NO_EXTRACTED_COLOR }
        }
        val extracted = extractAccentColorFromBitmap(resolveAppLargeIconBitmap(context, packageName))
        appIconColorCache[key] = extracted ?: NO_EXTRACTED_COLOR
        return extracted
    }

    private fun collectCandidateSourceActions(source: Notification): List<Notification.Action> {
        val result = mutableListOf<Notification.Action>()
        source.actions?.filterTo(result) { it.actionIntent != null }
        val wearableActions = runCatching {
            Notification.WearableExtender(source).actions
        }.getOrNull().orEmpty()
        for (action in wearableActions) {
            if (action.actionIntent != null) {
                result += action
            }
        }
        return result
    }

    private fun copySourceActions(
        context: Context,
        sbn: StatusBarNotification,
        source: Notification,
        builder: NotificationCompat.Builder,
        notificationId: Int,
        mirrorKey: String,
        maxActions: Int,
        preferMediaControls: Boolean = false,
        mediaPlaybackIsPlaying: Boolean? = null,
        useMediaActionSymbols: Boolean = false,
        callMirrorActive: Boolean = false
    ) {
        val actions = collectCandidateSourceActions(source)
        if (actions.isEmpty()) {
            return
        }

        val safeMaxActions = maxActions.coerceAtLeast(0)
        if (safeMaxActions == 0) {
            return
        }

        if (preferMediaControls) {
            val preferredMediaActions = selectPreferredMediaActions(
                context = context,
                actions = actions,
                isPlaying = mediaPlaybackIsPlaying,
                useSymbols = useMediaActionSymbols
            )
            if (preferredMediaActions.isNotEmpty()) {
                preferredMediaActions
                    .take(safeMaxActions)
                    .forEachIndexed { idx, preferredAction ->
                        val compatAction = toCompatAction(
                            context = context,
                            frameworkAction = preferredAction.action,
                            notificationId = notificationId,
                            actionIndex = idx,
                            sourceKey = sbn.key,
                            mirrorKey = mirrorKey,
                            titleOverride = preferredAction.shortTitle,
                            inferredSemanticAction = preferredAction.action.semanticAction,
                            shouldDismissMirror = false
                        ) ?: return@forEachIndexed
                        builder.addAction(compatAction)
                    }
                return
            }
        }

        val metadata = actions.mapIndexed { idx, action ->
            LiveActionPolicy.ActionMetadata(
                index = idx,
                title = action.title?.toString().orEmpty(),
                semanticAction = action.semanticAction,
                hasRemoteInput = hasRemoteInput(action)
            )
        }
        val selected = LiveActionPolicy.selectAndOrder(
            actions = metadata,
            maxActions = safeMaxActions,
            preferMediaControls = preferMediaControls,
            callMirrorActive = callMirrorActive
        )
        selected.forEachIndexed { slotIndex, choice ->
            val frameworkAction = actions.getOrNull(choice.index) ?: return@forEachIndexed
            val compatAction = toCompatAction(
                context = context,
                frameworkAction = frameworkAction,
                notificationId = notificationId,
                actionIndex = slotIndex,
                sourceKey = sbn.key,
                mirrorKey = mirrorKey,
                titleOverride = null,
                inferredSemanticAction = choice.inferredSemanticAction,
                shouldDismissMirror = choice.shouldDismissMirror
            ) ?: return@forEachIndexed
            builder.addAction(compatAction)
        }
    }

    private fun hasRemoteInput(action: Notification.Action): Boolean {
        return !action.remoteInputs.isNullOrEmpty() ||
                !action.dataOnlyRemoteInputs.isNullOrEmpty()
    }

    private fun selectPreferredMediaActions(
        context: Context,
        actions: List<Notification.Action>,
        isPlaying: Boolean?,
        useSymbols: Boolean
    ): List<MediaPreferredAction> {
        if (actions.isEmpty()) {
            return emptyList()
        }

        val indexed = actions.withIndex()
            .filter { it.value.actionIntent != null }
            .toList()
        if (indexed.isEmpty()) {
            return emptyList()
        }

        val usedIndexes = mutableSetOf<Int>()

        fun pickByKeywords(keywords: List<String>): Notification.Action? {
            val candidate = indexed.firstOrNull { (index, action) ->
                if (index in usedIndexes) {
                    return@firstOrNull false
                }
                val title = action.title?.toString()?.lowercase(Locale.ROOT).orEmpty()
                keywords.any(title::contains)
            } ?: return null
            usedIndexes += candidate.index
            return candidate.value
        }

        val previousAction = pickByKeywords(
            listOf("previous", "prev", "назад", "пред", "rewind", "⏮")
        )
        val pauseAction = pickByKeywords(
            listOf("pause", "пауза", "⏸")
        )
        val playAction = pickByKeywords(
            listOf("play", "играть", "воспроиз", "resume", "▶", "⏯")
        )
        val nextAction = pickByKeywords(
            listOf("next", "след", "skip", "forward", "⏭")
        )

        val centerAction = when (isPlaying) {
            true -> pauseAction ?: playAction
            false -> playAction ?: pauseAction
            null -> pauseAction ?: playAction
        }

        fun actionTitle(text: String, symbol: String): String {
            return if (useSymbols) symbol else text
        }

        val centerShortTitle = when {
            centerAction != null && centerAction == playAction ->
                actionTitle(NativeAppStrings.text(context, "Play", "Play", "Reproducir", "Wiedergabe"), MEDIA_SYMBOL_PLAY)

            centerAction != null && centerAction == pauseAction ->
                actionTitle(NativeAppStrings.text(context, "Pause", "Pause", "Pausar", "Pause"), MEDIA_SYMBOL_PAUSE)

            isPlaying == false -> actionTitle(NativeAppStrings.text(context, "Play", "Play", "Reproducir", "Wiedergabe"), MEDIA_SYMBOL_PLAY)
            else -> actionTitle(NativeAppStrings.text(context, "Pause", "Pause", "Pausar", "Pause"), MEDIA_SYMBOL_PAUSE)
        }

        val ordered = listOfNotNull(
            previousAction?.let {
                MediaPreferredAction(it, actionTitle(NativeAppStrings.text(context, "Previous", "Previous", "Anterior", "Zurück"), MEDIA_SYMBOL_PREVIOUS))
            },
            centerAction?.let {
                MediaPreferredAction(
                    action = it,
                    shortTitle = centerShortTitle
                )
            },
            nextAction?.let { MediaPreferredAction(it, actionTitle(NativeAppStrings.text(context, "Next", "Next", "Siguiente", "Weiter"), MEDIA_SYMBOL_NEXT)) }
        )
        return if (ordered.size >= 2) ordered else emptyList()
    }

    private fun loadSafeActionIcon(
        context: Context,
        frameworkAction: Notification.Action,
        useTransparentIcon: Boolean
    ): IconCompat {
        if (useTransparentIcon) return transparentActionIcon
        val icon = frameworkAction.getIcon() ?: return transparentActionIcon
        val bitmap = runCatching {
            val drawable = icon.loadDrawable(context) ?: return@runCatching null
            val targetSize = 48
            val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(targetSize) ?: targetSize
            val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(targetSize) ?: targetSize
            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            drawable.setBounds(0, 0, width, height)
            drawable.draw(canvas)
            out
        }.getOrNull()
        return bitmap?.let(IconCompat::createWithBitmap) ?: transparentActionIcon
    }

    private fun toCompatAction(
        context: Context,
        frameworkAction: Notification.Action,
        notificationId: Int,
        actionIndex: Int,
        sourceKey: String,
        mirrorKey: String,
        titleOverride: String? = null,
        inferredSemanticAction: Int = frameworkAction.semanticAction,
        shouldDismissMirror: Boolean = false
    ): NotificationCompat.Action? {
        val sourcePendingIntent = frameworkAction.actionIntent ?: return null
        val title = titleOverride?.takeIf { it.isNotBlank() }
            ?: frameworkAction.title?.toString()?.takeIf { it.isNotBlank() }
            ?: NativeAppStrings.text(context, "Action", "Action", "Acción", "Aktion")

        val frameworkRemoteInputs = (
            frameworkAction.remoteInputs.orEmpty().asList() +
                frameworkAction.dataOnlyRemoteInputs.orEmpty().asList()
            ).distinctBy { it.resultKey }

        val wrappedIntent = MirrorActionHelper.wrapActionPendingIntent(
            context = context,
            notificationId = notificationId,
            actionIndex = actionIndex,
            sourceKey = sourceKey,
            mirrorKey = mirrorKey,
            sourcePendingIntent = sourcePendingIntent,
            remoteInputs = frameworkRemoteInputs.takeIf { it.isNotEmpty() }?.toTypedArray(),
            shouldDismissMirror = shouldDismissMirror
        )

        return try {
            val actionIcon = loadSafeActionIcon(
                context = context,
                frameworkAction = frameworkAction,
                useTransparentIcon = !titleOverride.isNullOrBlank()
            )
            val showsUserInterface = frameworkAction.extras.getBoolean(
                "android.support.action.showsUserInterface",
                true
            )
            val actionBuilder = NotificationCompat.Action.Builder(
                actionIcon,
                title,
                wrappedIntent
            )
                .addExtras(frameworkAction.extras)
                .setAllowGeneratedReplies(frameworkAction.allowGeneratedReplies)
                .setSemanticAction(inferredSemanticAction)
                .setShowsUserInterface(showsUserInterface)
                .setContextual(frameworkAction.isContextual)
                .setAuthenticationRequired(frameworkAction.isAuthenticationRequired)

            for (ri in frameworkRemoteInputs) {
                val compatRemoteInputBuilder = androidx.core.app.RemoteInput.Builder(ri.resultKey)
                    .setLabel(ri.label)
                    .setChoices(ri.choices)
                    .setAllowFreeFormInput(ri.allowFreeFormInput)
                    .setEditChoicesBeforeSending(ri.editChoicesBeforeSending)
                    .addExtras(ri.extras)
                ri.allowedDataTypes?.forEach { mimeType ->
                    compatRemoteInputBuilder.setAllowDataType(mimeType, true)
                }
                actionBuilder.addRemoteInput(compatRemoteInputBuilder.build())
            }
            actionBuilder.build()
        } catch (_: Exception) {
            NotificationCompat.Action.Builder(
                transparentActionIcon,
                title,
                wrappedIntent
            ).build()
        }
    }

    private fun hasProgress(notification: Notification): Boolean {
        val extras = notification.extras
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        return max > 0 || indeterminate
    }

    private fun hasEffectiveProgress(
        sourcePackageName: String,
        notification: Notification
    ): Boolean {
        if (!hasProgress(notification)) {
            return false
        }
        return !shouldIgnoreNativeProgress(sourcePackageName, notification)
    }

    private fun shouldIgnoreNativeProgress(
        sourcePackageName: String,
        notification: Notification
    ): Boolean {
        val extras = notification.extras
        val progressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val progressValue = extras.getInt(Notification.EXTRA_PROGRESS, 0)
        val indeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        if (sourcePackageName.lowercase(Locale.ROOT) == TWO_GIS_PACKAGE &&
            !indeterminate &&
            progressMax == 100 &&
            progressValue in 0..100
        ) {
            return true
        }
        if (!indeterminate && progressMax == 100 && progressValue in 0..100) {
            val combinedText = collectNotificationText(
                notification = notification,
                fallbackTitle = sourcePackageName,
                includeRemoteViewTexts = true
            )
            if (TransferProgressPolicy.isBatteryStatusNotification(sourcePackageName, combinedText)) {
                return true
            }
        }
        return false
    }

    private fun extractTitle(
        notification: Notification,
        fallbackName: String,
        allowRemoteViewFallback: Boolean
    ): String {
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)
            ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG)
        val normalizedTitle = title?.toString()?.takeIf { it.isNotBlank() }
        if (normalizedTitle != null) {
            return normalizedTitle
        }
        if (!allowRemoteViewFallback) {
            return fallbackName
        }
        val remoteTitle = extractRemoteViewTexts(notification).firstOrNull()
        return remoteTitle ?: fallbackName
    }

    private fun extractText(notification: Notification, allowRemoteViewFallback: Boolean): String {
        val extras = notification.extras
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
        val normalized = text?.toString()?.takeIf { it.isNotBlank() }
        if (normalized != null) {
            return normalized
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            @Suppress("DEPRECATION")
            val latestMessage = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                ?.let(Notification.MessagingStyle.Message::getMessagesFromBundleArray)
                ?.asReversed()
                ?.firstOrNull { !it.text.isNullOrBlank() }
                ?.text
                ?.toString()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            if (latestMessage != null) {
                return latestMessage
            }
        }
        if (!allowRemoteViewFallback) {
            return "Live update in progress"
        }
        val remoteText = extractRemoteViewTexts(notification).firstOrNull()
        return remoteText ?: "Live update in progress"
    }

    private fun resolveCallMirrorBodyText(
        notification: Notification,
        displayTitle: String,
        displayText: String
    ): String? {
        val extras = notification.extras
        val titleTexts = linkedSetOf<String>()
        val candidates = linkedSetOf<String>()

        fun addTitle(value: CharSequence?) {
            normalizeNotificationText(value)?.let(titleTexts::add)
        }

        fun addCandidate(value: CharSequence?) {
            val text = normalizeNotificationText(value) ?: return
            if (!isGeneratedCallBodyFallback(text)) {
                candidates.add(text)
            }
        }

        addTitle(extras.getCharSequence(Notification.EXTRA_TITLE))
        addTitle(extras.getCharSequence(Notification.EXTRA_TITLE_BIG))
        addTitle(displayTitle)

        addCandidate(extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        addCandidate(extras.getCharSequence(Notification.EXTRA_TEXT))
        addCandidate(extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        addCandidate(extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))
        addCandidate(extras.getCharSequence(Notification.EXTRA_INFO_TEXT))
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach(::addCandidate)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            @Suppress("DEPRECATION")
            extras.getParcelableArray(Notification.EXTRA_MESSAGES)
                ?.let(Notification.MessagingStyle.Message::getMessagesFromBundleArray)
                ?.asReversed()
                ?.firstOrNull { message -> !message.text.isNullOrBlank() }
                ?.let { message -> addCandidate(message.text) }
        }
        extractRemoteViewTexts(notification).forEach(::addCandidate)
        addCandidate(displayText)

        val nonTitleCandidate = candidates.firstOrNull { candidate ->
            titleTexts.none { title -> callTextEquals(candidate, title) }
        }
        return nonTitleCandidate
            ?: candidates.firstOrNull()
            ?: titleTexts.firstOrNull { !isGeneratedCallBodyFallback(it) }
    }

    private fun callTextEquals(left: String, right: String): Boolean {
        return left.trim().equals(right.trim(), ignoreCase = true)
    }

    private fun isGeneratedCallBodyFallback(text: String): Boolean {
        return text.equals("Live update in progress", ignoreCase = true)
    }

    private fun collectNotificationText(
        notification: Notification,
        fallbackTitle: String,
        includeRemoteViewTexts: Boolean
    ): String {
        val extras = notification.extras
        val parts = mutableListOf<String>()

        fun add(value: CharSequence?) {
            val text = value?.toString()?.trim().orEmpty()
            if (text.isNotBlank()) {
                parts.add(text)
            }
        }

        add(extras.getCharSequence(Notification.EXTRA_TITLE))
        add(extras.getCharSequence(Notification.EXTRA_TITLE_BIG))
        add(extras.getCharSequence(Notification.EXTRA_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT))
        add(extras.getCharSequence(Notification.EXTRA_INFO_TEXT))
        extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.forEach(::add)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            @Suppress("DEPRECATION")
            val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            messages
                ?.let(Notification.MessagingStyle.Message::getMessagesFromBundleArray)
                ?.asReversed()
                ?.firstOrNull { message -> !message.text.isNullOrBlank() }
                ?.let { message -> add(message.text) }
        }
        if (includeRemoteViewTexts) {
            extractRemoteViewTexts(notification).forEach { add(it) }
        }

        if (parts.isEmpty()) {
            parts.add(fallbackTitle)
        }

        return parts
            .distinct()
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    internal fun needsPeriodicRefresh(notification: Notification): Boolean =
        isLikelyMediaPlaybackNotification(notification)

    private fun isLikelyMediaPlaybackNotification(notification: Notification): Boolean {
        if (notification.category == Notification.CATEGORY_TRANSPORT) {
            return true
        }
        val extras = notification.extras
        if (extras.get(Notification.EXTRA_MEDIA_SESSION) != null) {
            return true
        }
        val template = extras.getString("android.template")
        return template?.contains("MediaStyle", ignoreCase = true) == true
    }

    private fun extractMediaPlaybackSnapshot(
        context: Context,
        notification: Notification,
        sourcePackageName: String
    ): MediaPlaybackSnapshot? {
        val sessionToken = extractMediaSessionToken(notification)
        val mediaController = resolveMediaController(
            context = context,
            sessionToken = sessionToken,
            sourcePackageName = sourcePackageName
        ) ?: return null

        return try {
            val playbackState = mediaController.playbackState ?: return null
            if (playbackState.state == PlaybackState.STATE_STOPPED ||
                playbackState.state == PlaybackState.STATE_NONE
            ) {
                return null
            }

            val metadata = mediaController.metadata
            val durationMs =
                metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
            val rawPositionMs = resolvePlaybackStatePositionMs(playbackState).coerceAtLeast(0L)
            val positionMs = if (durationMs > 0L) {
                rawPositionMs.coerceIn(0L, durationMs)
            } else {
                rawPositionMs
            }
            val description = metadata?.description
            val title = metadata
                ?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?.trim()
                ?.ifBlank { null }
                ?: description
                    ?.title
                    ?.toString()
                    ?.trim()
                    ?.ifBlank { null }
            val artist = metadata
                ?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?.trim()
                ?.ifBlank { null }
                ?: metadata
                    ?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                    ?.trim()
                    ?.ifBlank { null }
                ?: description
                    ?.subtitle
                    ?.toString()
                    ?.trim()
                    ?.ifBlank { null }
            val albumArt = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: description?.iconBitmap

            MediaPlaybackSnapshot(
                title = title,
                artist = artist,
                albumArt = albumArt,
                durationMs = durationMs,
                positionMs = positionMs,
                isPlaying = playbackState.state == PlaybackState.STATE_PLAYING
            )
        } catch (error: Throwable) {
            Log.w(TAG, "Failed to resolve media playback snapshot", error)
            null
        }
    }

    private fun resolveMediaController(
        context: Context,
        sessionToken: MediaSession.Token?,
        sourcePackageName: String
    ): MediaController? {
        if (sessionToken != null) {
            try {
                return MediaController(context, sessionToken)
            } catch (_: Throwable) {
            }
        }

        return try {
            val mediaSessionManager =
                context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
                    ?: return null
            val componentName = ComponentName(
                context,
                LiveUpdateNotificationListenerService::class.java
            )
            val activeControllers = mediaSessionManager.getActiveSessions(componentName)
            activeControllers.firstOrNull { it.packageName == sourcePackageName }
                ?: activeControllers.firstOrNull()
        } catch (_: Throwable) {
            null
        }
    }

    private fun extractMediaSessionToken(notification: Notification): MediaSession.Token? {
        val extras = notification.extras
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? MediaSession.Token
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolvePlaybackStatePositionMs(playbackState: PlaybackState): Long {
        val basePositionMs = playbackState.position.coerceAtLeast(0L)
        if (playbackState.state != PlaybackState.STATE_PLAYING) {
            return basePositionMs
        }

        val lastUpdateElapsedMs = playbackState.lastPositionUpdateTime
        if (lastUpdateElapsedMs <= 0L) {
            return basePositionMs
        }

        val elapsedSinceUpdateMs =
            (SystemClock.elapsedRealtime() - lastUpdateElapsedMs).coerceAtLeast(0L)
        val speed = playbackState.playbackSpeed.takeIf { it > 0f } ?: 1f
        return (basePositionMs + (elapsedSinceUpdateMs * speed)).toLong()
    }

    private fun MediaPlaybackSnapshot.toProgressOverride(): ProgressOverride? {
        if (durationMs <= 0L) {
            return null
        }
        val max = durationMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
        val value = positionMs.coerceIn(0L, max.toLong()).toInt()
        return ProgressOverride(value = value, max = max)
    }

    private fun buildMediaPlaybackShortText(snapshot: MediaPlaybackSnapshot): String {
        if (!snapshot.title.isNullOrBlank()) {
            return snapshot.title
        }
        if (!snapshot.artist.isNullOrBlank()) {
            return snapshot.artist
        }
        if (snapshot.durationMs > 0L) {
            return formatMillisecondsAsClock(snapshot.positionMs)
        }
        return if (snapshot.isPlaying) "PLAY" else "PAUSE"
    }

    private fun String?.takeIfMeaningfulMediaPlaybackText(): String? {
        val normalized = this?.trim().orEmpty()
        if (normalized.isBlank() || mediaProgressOnlyPattern.matches(normalized)) {
            return null
        }
        return normalized
    }

    private fun formatMillisecondsAsClock(milliseconds: Long): String {
        val totalSeconds = (milliseconds / 1_000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
        }
    }

    private fun resolveAppName(context: Context, packageName: String): String =
        AppMetadataCache.get(context, packageName).label

    private fun resolveStableWhen(source: Notification, fallbackPostTime: Long): Long {
        val sourceWhen = source.`when`
        return if (sourceWhen > 0L) {
            sourceWhen
        } else {
            fallbackPostTime
        }
    }

    private fun isLikelyNavigationPackage(
        packageName: String,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        val packageLower = packageName.lowercase(Locale.ROOT)
        if (packageLower == TWO_GIS_PACKAGE) {
            return true
        }
        if (parserDictionary.knownNavigationPackages.contains(packageLower)) {
            return true
        }
        return parserDictionary.navigationPackageMarkers.any(packageLower::contains)
    }

    private fun isLikelyWeatherPackage(
        packageNameLower: String,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        return parserDictionary.weatherPackageHints.any(packageNameLower::contains)
    }

    private fun isLikelySmartRulePackage(
        packageNameLower: String,
        ruleId: String,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        val targetRule = parserDictionary.smartRules.firstOrNull { it.id == ruleId } ?: return false
        return targetRule.packageHints.any(packageNameLower::contains)
    }

    private fun isLikelyVpnPackage(
        packageNameLower: String,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        if (isLikelySmartRulePackage(packageNameLower, "vpn", parserDictionary)) {
            return true
        }
        return parserDictionary.vpnPackageMarkers.any(packageNameLower::contains)
    }

    private fun shouldSuppressVpnWithoutTraffic(
        packageName: String,
        source: Notification,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        val packageLower = packageName.lowercase(Locale.ROOT)
        val combinedText = collectVpnDetectionText(
            notification = source,
            fallbackTitle = packageName,
            includeRemoteViewTexts = true
        )
        if (combinedText.isBlank()) {
            return false
        }
        if (hasVpnSpeedPattern(combinedText, parserDictionary)) {
            return false
        }
        val likelyVpnPackage = isLikelyVpnPackage(packageLower, parserDictionary)
        val hasVpnContext = parserDictionary.vpnContextPattern.containsMatchIn(combinedText)
        return likelyVpnPackage || hasVpnContext
    }

    private fun collectVpnDetectionText(
        notification: Notification,
        fallbackTitle: String,
        includeRemoteViewTexts: Boolean
    ): String {
        val base = collectNotificationText(
            notification = notification,
            fallbackTitle = fallbackTitle,
            includeRemoteViewTexts = includeRemoteViewTexts
        )
        val parts = mutableListOf<String>()
        if (base.isNotBlank()) {
            parts += base
        }
        notification.tickerText?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let(parts::add)
        notification.channelId?.trim()?.takeIf { it.isNotBlank() }?.let(parts::add)
        notification.group?.trim()?.takeIf { it.isNotBlank() }?.let(parts::add)
        notification.sortKey?.trim()?.takeIf { it.isNotBlank() }?.let(parts::add)
        notification.category?.trim()?.takeIf { it.isNotBlank() }?.let(parts::add)
        notification.actions
            ?.mapNotNull { it.title?.toString()?.trim() }
            ?.filter { it.isNotBlank() }
            ?.forEach(parts::add)

        if (parts.isEmpty()) {
            return ""
        }
        return parts
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun hasVpnSpeedPattern(
        text: String,
        parserDictionary: LiveParserDictionary
    ): Boolean {
        if (text.isBlank()) {
            return false
        }
        return parserDictionary.vpnSpeedPattern.containsMatchIn(text)
    }

    private fun mirrorIdForKey(key: String): Int {
        val value = key.hashCode()
        return if (value == Int.MIN_VALUE) 0 else abs(value)
    }

    private fun notifyMirroredNotification(
        context: Context,
        manager: NotificationManagerCompat,
        notificationId: Int,
        notification: Notification,
        mirrorKey: String
    ) {
        lastAppContext = context.applicationContext
        val prefs = ConverterPrefs(context)
        if (!prefs.getConverterEnabled() ||
            (prefs.getSyncDndEnabled() && isDoNotDisturbActive(context))) return
        if (isUserDismissedMirror(mirrorKey)) return
        applyWearOsBridging(notification, prefs)
        manager.notify(notificationId, notification)
        // Bridge active mirrored Live Update to the Wear OS companion receiver when enabled.
        val extras = notification.extras
        val wearTitle = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val wearText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val wearSubText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty()
        val wearChip = extras.getCharSequence("android.shortCriticalText")?.toString().orEmpty()
        val wearProgressMax = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val wearProgress = if (wearProgressMax > 0) extras.getInt(Notification.EXTRA_PROGRESS, -1) else -1
        val wearIndeterminate = extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)
        val wearIconBitmap = runCatching {
            val small = notification.smallIcon
            if (small != null) iconToBitmap(context, small) else null
        }.getOrNull()
        WearBridge.publishLiveUpdate(
            context = context,
            id = notificationId,
            title = wearTitle,
            text = wearText,
            subText = wearSubText,
            chipText = wearChip.ifBlank { wearTitle },
            accentColor = if (notification.color != Notification.COLOR_DEFAULT) notification.color else progressColor,
            progress = wearProgress,
            progressMax = wearProgressMax,
            indeterminate = wearIndeterminate,
            iconBitmap = wearIconBitmap
        )
        // Disabling can race with background construction; never leave a late mirror behind.
        if (!prefs.getConverterEnabled() || isUserDismissedMirror(mirrorKey)) {
            cancelMirroredNotification(manager, notificationId)
            return
        }
        synchronized(stateLock) {
            pruneProgrammaticMirrorCancelsLocked(SystemClock.elapsedRealtime())
            mirrorKeysByNotificationId[notificationId] = mirrorKey
        }
    }

    private fun cancelMirroredNotification(
        manager: NotificationManagerCompat,
        notificationId: Int
    ) {
        synchronized(stateLock) {
            programmaticMirrorCancelDeadlines[notificationId] =
                SystemClock.elapsedRealtime() + PROGRAMMATIC_MIRROR_CANCEL_GRACE_MS
            val mirrorKey = mirrorKeysByNotificationId.remove(notificationId)
            if (mirrorKey != null) {
                callMirrorStates.remove(mirrorKey)
                smartAnimationGenerations.remove(mirrorKey)
                smartAnimationStates.remove(mirrorKey)
                otpAnimationGenerations.remove(mirrorKey)
            }
        }
        MirrorActionHelper.clearActionsForNotification(notificationId)
        manager.cancel(notificationId)
        lastAppContext?.let { WearBridge.cancelLiveUpdate(it, notificationId) }
    }

    private fun consumeProgrammaticMirrorCancelLocked(
        notificationId: Int,
        now: Long
    ): Boolean {
        val deadline = programmaticMirrorCancelDeadlines[notificationId] ?: return false
        programmaticMirrorCancelDeadlines.remove(notificationId)
        return deadline >= now
    }

    private fun pruneProgrammaticMirrorCancelsLocked(now: Long) {
        val expiredIds = programmaticMirrorCancelDeadlines
            .filterValues { it < now }
            .keys
            .toList()
        expiredIds.forEach(programmaticMirrorCancelDeadlines::remove)
    }

    private fun isUserDismissedMirrorLocked(mirrorKey: String): Boolean {
        return userDismissedMirrorKeys.contains(mirrorKey)
    }

    private fun isUserDismissedMirror(mirrorKey: String): Boolean {
        return synchronized(stateLock) {
            isUserDismissedMirrorLocked(mirrorKey)
        }
    }

    private fun limitIslandText(value: String?, enabled: Boolean, maxLength: Int): String {
        val normalized = value.orEmpty()
        if (!enabled) {
            return normalized
        }
        return safeTakeByGraphemes(normalized, maxLength)
    }

    private fun safeTakeByGraphemes(value: String, maxGraphemes: Int): String {
        if (maxGraphemes <= 0 || value.isEmpty()) {
            return ""
        }

        val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
        iterator.setText(value)

        var endIndex = 0
        var consumed = 0
        while (consumed < maxGraphemes) {
            val nextBoundary = iterator.next()
            if (nextBoundary == BreakIterator.DONE) {
                break
            }
            endIndex = nextBoundary
            consumed += 1
        }
        return if (endIndex > 0) value.substring(0, endIndex) else ""
    }

    private fun clearAggregateTrackingForSbnKeyLocked(sbnKey: String): List<Int> {
        val idsToCancel = mutableListOf<Int>()
        idsToCancel.addAll(clearSmartTrackingForSbnKeyLocked(sbnKey))
        idsToCancel.addAll(clearOtpTrackingForSbnKeyLocked(sbnKey))
        return idsToCancel
    }

    private fun clearSmartTrackingForSbnKeyLocked(sbnKey: String): List<Int> {
        val idsToCancel = mutableListOf<Int>()
        val smartAggregateKey = sbnToAggregateKey.remove(sbnKey)
        if (smartAggregateKey != null) {
            val state = aggregateStates[smartAggregateKey]
            if (state != null) {
                state.activeSbnKeys.remove(sbnKey)
                state.sourcesBySbnKey.remove(sbnKey)
                // A queued frame must not continue to use a removed aggregate member.
                if (smartAnimationStates[smartAggregateKey]?.sbn?.key == sbnKey) {
                    smartAnimationGenerations.remove(smartAggregateKey)
                    smartAnimationStates.remove(smartAggregateKey)
                }
                if (state.activeSbnKeys.isEmpty()) {
                    aggregateStates.remove(smartAggregateKey)
                    smartAnimationGenerations.remove(smartAggregateKey)
                    smartAnimationStates.remove(smartAggregateKey)
                    userDismissedMirrorKeys.remove(smartAggregateKey)
                    mirrorKeysByNotificationId.remove(mirrorIdForKey(smartAggregateKey))
                    idsToCancel.add(mirrorIdForKey(smartAggregateKey))
                }
            } else {
                smartAnimationGenerations.remove(smartAggregateKey)
                smartAnimationStates.remove(smartAggregateKey)
                userDismissedMirrorKeys.remove(smartAggregateKey)
                mirrorKeysByNotificationId.remove(mirrorIdForKey(smartAggregateKey))
                idsToCancel.add(mirrorIdForKey(smartAggregateKey))
            }
        }
        return idsToCancel
    }

    private fun selectSmartSourceEntryLocked(
        aggregateState: AggregateState,
        keepHighestStage: Boolean
    ): SmartSourceEntry? {
        if (aggregateState.sourcesBySbnKey.isEmpty()) {
            return null
        }
        val activeEntries = aggregateState.activeSbnKeys
            .mapNotNull(aggregateState.sourcesBySbnKey::get)
        if (activeEntries.isEmpty()) {
            aggregateState.sourcesBySbnKey.clear()
            return null
        }
        return if (keepHighestStage) {
            activeEntries.maxWithOrNull(
                compareBy<SmartSourceEntry>(
                    { it.stageValue },
                    { it.postTimeMs },
                    { it.sbn.key }
                )
            )
        } else {
            activeEntries.maxWithOrNull(
                compareBy<SmartSourceEntry>(
                    { it.postTimeMs },
                    { it.stageValue },
                    { it.sbn.key }
                )
            )
        }
    }

    private fun clearOtpTrackingForSbnKeyLocked(sbnKey: String): List<Int> {
        val idsToCancel = mutableListOf<Int>()
        val sourceKey = sbnToOtpSourceKey.remove(sbnKey)
        val otpAggregateKey = sbnToOtpAggregateKey.remove(sbnKey)
        if (otpAggregateKey != null) {
            // Delayed OTP frames capture the removed source, even if other members remain.
            otpAnimationGenerations.remove(otpAggregateKey)
            val state = otpAggregateStates[otpAggregateKey]
            if (state != null) {
                state.activeSbnKeys.remove(sbnKey)
                if (state.activeSbnKeys.isEmpty()) {
                    otpAggregateStates.remove(otpAggregateKey)
                    otpAnimationGenerations.remove(otpAggregateKey)
                    userDismissedMirrorKeys.remove(otpAggregateKey)
                    mirrorKeysByNotificationId.remove(mirrorIdForKey(otpAggregateKey))
                    idsToCancel.add(mirrorIdForKey(otpAggregateKey))
                }
            } else {
                otpAnimationGenerations.remove(otpAggregateKey)
                userDismissedMirrorKeys.remove(otpAggregateKey)
                mirrorKeysByNotificationId.remove(mirrorIdForKey(otpAggregateKey))
                idsToCancel.add(mirrorIdForKey(otpAggregateKey))
            }
        }
        if (sourceKey != null) {
            val sourceState = otpSourceStates[sourceKey]
            if (sourceState != null && sourceState.sbnKey == sbnKey) {
                otpSourceStates.remove(sourceKey)
            }
        }
        return idsToCancel
    }

    private fun clearOtpTrackingForSourceLocked(sourceKey: String, exceptSbnKey: String): List<Int> {
        val idsToCancel = mutableListOf<Int>()
        val sbnKeysToClear = sbnToOtpSourceKey.entries
            .filter { it.value == sourceKey && it.key != exceptSbnKey }
            .map { it.key }

        for (sbnKey in sbnKeysToClear) {
            idsToCancel.addAll(clearOtpTrackingForSbnKeyLocked(sbnKey))
        }
        return idsToCancel
    }

    private data class ProgressOverride(
        val value: Int,
        val max: Int
    )

    private data class AggregateState(
        var maxStageSeen: Int,
        val maxStage: Int,
        val activeSbnKeys: MutableSet<String> = mutableSetOf(),
        val sourcesBySbnKey: MutableMap<String, SmartSourceEntry> = mutableMapOf()
    )

    private data class SmartSourceEntry(
        val stageValue: Int,
        val postTimeMs: Long,
        val sbn: StatusBarNotification,
        val compactOrderCode: String?
    )

    private data class OtpAggregateState(
        val activeSbnKeys: MutableSet<String> = mutableSetOf(),
        var lastRenderedAtMs: Long = 0L,
        var lastAutoCopiedCode: String = ""
    )

    private data class OtpSourceState(
        val sbnKey: String,
        val aggregateKey: String,
        val postTimeMs: Long
    )

    private data class OtpRouteState(
        val staleAggregateIds: List<Int>,
        val shouldPublish: Boolean,
        val shouldAutoCopy: Boolean,
        val otpCode: String
    )

    private data class SmartRouteState(
        val staleAggregateIds: List<Int>,
        val stageValue: Int,
        val stageMax: Int,
        val compactOrderCode: String?,
        val sourceSbn: StatusBarNotification
    )

    private data class RemoteDrawableAssets(
        val icon: IconCompat?,
        val bitmap: Bitmap?
    )

    data class MirrorResult(
        val mirrored: Boolean,
        val dedupKind: MirrorDedupKind = MirrorDedupKind.NONE,
        val retryNeeded: Boolean = false,
        val retainOriginal: Boolean = false
    )

    enum class MirrorDedupKind {
        NONE,
        OTP,
        STATUS,
        PROGRESS
    }

    private enum class MirrorNotificationChannel(val id: String) {
        LEGACY("livebridge_promoted_updates"),
        PROGRESS_NOTIFICATIONS("livebridge_progress_notifications"),
        OTP_CODES("livebridge_otp_codes"),
        SMART_CONVERSIONS("livebridge_smart_conversions"),
        MEDIA_PLAYBACK("livebridge_media_playback"),
        CALLS("livebridge_calls"),
        NETWORK_CONNECTIONS("livebridge_network_connections"),
        MISCELLANEOUS("livebridge_miscellaneous_conversions"),
        BYPASS("livebridge_bypass_applications");

        fun id(audible: Boolean, vibrating: Boolean = false): String =
            id + (if (audible) "_sound" else "") + (if (vibrating) "_vibration" else "")

        fun matches(channelId: String?): Boolean =
            channelId == id(false) || channelId == id(true) ||
                channelId == id(false, true) || channelId == id(true, true)
    }

    private data class MirrorChannelText(
        val name: String,
        val description: String
    )

    private data class SourceChannelSoundInfo(
        val soundUri: Uri?,
        val isAudible: Boolean,
        val hasVibration: Boolean
    )

    private data class ResolvedMirrorChannel(
        val channelId: String,
        val audible: Boolean,
        val vibrating: Boolean
    )

    private data class BitmapContrastStats(
        val isNearlyWhite: Boolean,
        val visibleRatio: Float
    )

    private data class SmartStageMatch(
        val aggregateKey: String,
        val stageValue: Int,
        val maxStage: Int,
        val compactOrderCode: String?,
        val keepHighestStage: Boolean
    )

    private data class VpnTrafficSpeeds(
        val outgoingSpeed: String?,
        val incomingSpeed: String?
    )

    private data class SmartAnimationState(
        var sbn: StatusBarNotification,
        var appPresentationOverride: AppPresentationOverride,
        var mirrorChannel: MirrorNotificationChannel,
        var progressOverride: ProgressOverride?,
        var smartRuleId: String,
        var tokens: List<String?>,
        var nextIndex: Int,
        var lastShownToken: String?
    )

    private data class SmartAnimationFrame(
        val sbn: StatusBarNotification,
        val appPresentationOverride: AppPresentationOverride,
        val mirrorChannel: MirrorNotificationChannel,
        val progressOverride: ProgressOverride?,
        val smartRuleId: String,
        val token: String
    )

    private data class SmartAnimationToken(
        val token: String,
        val nextIndex: Int
    )

    private data class TextProgressMatch(
        val percent: Int,
        val shortText: String
    )

    private data class CallMirrorSnapshot(
        val explicitStartWallClockMs: Long?,
        val elapsedDurationMs: Long?
    )

    private data class CallTimeSeed(
        val explicitStartWallClockMs: Long?,
        val elapsedDurationMs: Long?
    ) {
        val hasExplicitSource: Boolean
            get() = explicitStartWallClockMs != null || elapsedDurationMs != null
    }

    private data class CallMirrorState(
        var sbn: StatusBarNotification,
        var appPresentationOverride: AppPresentationOverride,
        var startedAtWallClockMs: Long,
        val generation: Long
    )

    private data class CallMirrorFrame(
        val sbn: StatusBarNotification,
        val appPresentationOverride: AppPresentationOverride,
        val startedAtWallClockMs: Long
    )

    private data class MediaPlaybackSnapshot(
        val title: String?,
        val artist: String?,
        val albumArt: Bitmap?,
        val durationMs: Long,
        val positionMs: Long,
        val isPlaying: Boolean
    )

    private data class MediaPreferredAction(
        val action: Notification.Action,
        val shortTitle: String
    )

    private data class OtpMatch(
        val code: String,
        val aggregateKey: String
    )

    private data class OtpCandidate(
        val code: String,
        val start: Int,
        val score: Int
    )
}
