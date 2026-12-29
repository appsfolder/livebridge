package com.appsfolder.livebridge.liveupdate

import android.annotation.SuppressLint
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.Icon
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.appsfolder.livebridge.R
import com.appsfolder.livebridge.ui.oneui.AppIcons
import com.appsfolder.livebridge.wear.WearBridge
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Monitors phone charging state and maintains a live One UI Now Bar / Android 16 Promoted Ongoing
 * charging pill showing estimated time remaining (`≈ 43m` / `≈ 31m`) with a device-charging icon:
 * green + 1 bolt for normal charging, blue + 1 bolt for fast charging, and blue + 2 bolts for
 * Fast Charging 2.0.
 */
object ChargingLiveMonitor {

    private const val TAG = "ChargingLiveMonitor"
    private const val NOTIF_ID = 743_001
    private const val POLL_INTERVAL_MS = 20_000L

    private const val COLOR_NORMAL_CHARGING = 0xFF25B871.toInt() // ONEUI-OK: Samsung normal charging green
    private const val COLOR_FAST_CHARGING = 0xFF2589FF.toInt() // ONEUI-OK: Samsung fast / 2.0 charging blue

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private var registered = false
    private var isCurrentlyCharging = false
    private var appContext: Context? = null
    private var posted = false

    private val pollRunnable = object : Runnable {
        override fun run() {
            val ctx = appContext ?: return
            syncNow(ctx)
            synchronized(lock) {
                if (registered && isCurrentlyCharging) {
                    mainHandler.postDelayed(this, POLL_INTERVAL_MS)
                }
            }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> syncFromBatteryIntent(context.applicationContext, intent)
                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED -> syncNow(context.applicationContext)
            }
        }
    }

    fun start(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            if (!registered) {
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_BATTERY_CHANGED)
                    addAction(Intent.ACTION_POWER_CONNECTED)
                    addAction(Intent.ACTION_POWER_DISCONNECTED)
                }
                runCatching {
                    ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                    registered = true
                }.onFailure {
                    Log.w(TAG, "Failed to register charging receiver", it)
                }
            }
        }
        syncNow(ctx)
    }

    fun stop(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            mainHandler.removeCallbacks(pollRunnable)
            isCurrentlyCharging = false
            if (registered) {
                runCatching { ctx.unregisterReceiver(receiver) }
                registered = false
            }
            cancelLocked(ctx)
        }
    }

    fun syncNow(context: Context) {
        val ctx = context.applicationContext
        ioExecutor.execute {
            val sticky = runCatching {
                ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }.getOrNull()
            syncInternal(ctx, sticky)
        }
    }

    private fun syncFromBatteryIntent(ctx: Context, intent: Intent) {
        ioExecutor.execute {
            syncInternal(ctx, intent)
        }
    }

    private fun syncInternal(ctx: Context, batteryIntent: Intent?) {
        val prefs = ConverterPrefs(ctx)
        if (!prefs.getConverterEnabled() || !prefs.getChargingLiveEnabled() || batteryIntent == null) {
            synchronized(lock) {
                isCurrentlyCharging = false
                mainHandler.removeCallbacks(pollRunnable)
                cancelLocked(ctx)
            }
            return
        }

        val snapshot = readSnapshot(ctx, batteryIntent)
        if (!snapshot.isCharging) {
            synchronized(lock) {
                isCurrentlyCharging = false
                mainHandler.removeCallbacks(pollRunnable)
                cancelLocked(ctx)
            }
            return
        }

        synchronized(lock) {
            val wasCharging = isCurrentlyCharging
            isCurrentlyCharging = true
            if (registered && !wasCharging) {
                mainHandler.removeCallbacks(pollRunnable)
                mainHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS)
            }
            LiveUpdateNotifier.ensureChannel(ctx)
            postChargingNotification(ctx, snapshot)
        }
    }

    private fun readSnapshot(context: Context, intent: Intent): ChargingSnapshot {
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val levelPercent = if (level >= 0) ((level * 100) / scale).coerceIn(0, 100) else 0
        val isPlugged = plugged != 0
        val isCharging = isPlugged && (
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            )
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL || levelPercent >= 100

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val timeRemainingMs = if (isCharging && !isFull && bm != null) {
            runCatching { bm.computeChargeTimeRemaining() }
                .getOrDefault(-1L)
                .takeIf { it > 0L }
        } else {
            null
        }

        // Samsung vendor extras on ACTION_BATTERY_CHANGED
        val samsungChargerType = intent.getIntExtra("charger_type", -1)
        val samsungOnline = intent.getIntExtra("online", -1)
        val hvCharger = intent.getBooleanExtra("hv_charger", false)
        val maxCurrentRaw = intent.getIntExtra("max_charging_current", 0)
        val maxVoltageRaw = intent.getIntExtra("max_charging_voltage", 0)
        val maxWatts = computeWattsFromRaw(maxCurrentRaw, maxVoltageRaw)

        val currentNowRaw = bm?.let {
            runCatching { it.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) }.getOrDefault(0)
        } ?: 0
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val liveWatts = computeLiveWatts(currentNowRaw, voltageMv)

        val tier = ChargingPolicy.classifyTier(
            plugged = plugged,
            status = status,
            levelPercent = levelPercent,
            samsungChargerType = samsungChargerType,
            samsungOnline = samsungOnline,
            hvCharger = hvCharger,
            maxWatts = maxWatts,
            liveWatts = liveWatts
        )

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val temperatureC = if (tempTenths != Int.MIN_VALUE && tempTenths > 0) tempTenths / 10.0 else null

        val displayWatts = liveWatts?.takeIf { it >= 1.0 } ?: maxWatts?.takeIf { it >= 1.0 }

        return ChargingSnapshot(
            isCharging = isCharging,
            isFull = isFull,
            levelPercent = levelPercent,
            plugged = plugged,
            tier = tier,
            timeRemainingMs = timeRemainingMs,
            watts = displayWatts,
            temperatureC = temperatureC
        )
    }

    private fun computeWattsFromRaw(currentRaw: Int, voltageRaw: Int): Double? {
        if (currentRaw <= 0 || voltageRaw <= 0) return null
        val amps = if (currentRaw > 20_000) currentRaw / 1_000_000.0 else currentRaw / 1_000.0
        val volts = if (voltageRaw > 50_000) voltageRaw / 1_000_000.0 else voltageRaw / 1_000.0
        val watts = amps * volts
        return watts.takeIf { it in 1.0..150.0 }
    }

    private fun computeLiveWatts(currentNowRaw: Int, voltageMv: Int): Double? {
        if (currentNowRaw == 0 || voltageMv <= 0) return null
        val absCurrent = abs(currentNowRaw)
        val amps = if (absCurrent > 20_000) absCurrent / 1_000_000.0 else absCurrent / 1_000.0
        val volts = voltageMv / 1_000.0
        val watts = amps * volts
        return watts.takeIf { it in 1.0..150.0 }
    }

    private fun renderChargingBadgeBitmap(
        context: Context,
        iconRes: Int,
        bgColor: Int
    ): Bitmap? {
        return runCatching {
            val size = 96
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgColor
                style = Paint.Style.FILL
            }
            val radius = size * 0.33f
            canvas.drawRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, paint)

            val drawable = ContextCompat.getDrawable(context, iconRes)?.mutate()
            if (drawable != null) {
                drawable.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
                val inset = (size * 0.21f).toInt()
                drawable.setBounds(inset, inset, size - inset, size - inset)
                drawable.draw(canvas)
            }
            bitmap
        }.getOrNull()
    }

    private fun buildExpandedRemoteViews(
        context: Context,
        snapshot: ChargingSnapshot,
        smallIconRes: Int,
        title: String,
        subtitle: String
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.nowbar_charging_expanded)
        val isBlue = snapshot.tier.isBlueCharging
        val badgeBgRes = if (isBlue) {
            R.drawable.bg_nowbar_charging_badge_blue
        } else {
            R.drawable.bg_nowbar_charging_badge_green
        }
        rv.setInt(R.id.charging_icon_badge, "setBackgroundResource", badgeBgRes)
        rv.setImageViewResource(R.id.charging_card_icon, smallIconRes)
        rv.setTextViewText(R.id.charging_card_title, title)
        rv.setTextViewText(R.id.charging_card_subtitle, subtitle)

        val percent = snapshot.levelPercent.coerceIn(0, 100)
        if (isBlue) {
            rv.setViewVisibility(R.id.charging_progress_blue, View.VISIBLE)
            rv.setViewVisibility(R.id.charging_progress_green, View.GONE)
            rv.setProgressBar(R.id.charging_progress_blue, 100, percent, false)
        } else {
            rv.setViewVisibility(R.id.charging_progress_blue, View.GONE)
            rv.setViewVisibility(R.id.charging_progress_green, View.VISIBLE)
            rv.setProgressBar(R.id.charging_progress_green, 100, percent, false)
        }
        return rv
    }

    @SuppressLint("MissingPermission")
    private fun postChargingNotification(context: Context, snapshot: ChargingSnapshot) {
        val prefs = ConverterPrefs(context)
        val accentColor = if (snapshot.tier.isBlueCharging) {
            COLOR_FAST_CHARGING
        } else {
            COLOR_NORMAL_CHARGING
        }
        val rawSmallIconRes = when {
            snapshot.tier.isWireless -> R.drawable.oui_ic_device_wireless_charging
            snapshot.tier.usesDoubleBolt -> R.drawable.oui_ic_device_super_fast_charging
            else -> R.drawable.oui_ic_device_charging
        }
        val smallIconRes = AppIcons.resolve(rawSmallIconRes, prefs.getOneUiIconsEnabled())
        val chipText = ChargingPolicy.formatChipText(snapshot)
        val title = ChargingPolicy.formatTitle(snapshot.tier)
        val subtitle = ChargingPolicy.formatSubtitle(snapshot)
        val percent = snapshot.levelPercent.coerceIn(0, 100)

        val isSamsung = DeviceProps.isSamsung()
        val badgeBitmap = if (isSamsung) renderChargingBadgeBitmap(context, smallIconRes, accentColor) else null
        val notifSmallIcon = if (badgeBitmap != null) {
            IconCompat.createWithBitmap(badgeBitmap)
        } else {
            IconCompat.createWithResource(context, smallIconRes)
        }

        val builder = NotificationCompat.Builder(context, "livebridge_network_connections")
            .setSmallIcon(notifSmallIcon)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setShortCriticalText(chipText)
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .setLocalOnly(
                WearOsLiveUpdatesPolicy.isLocalOnly(
                    Build.VERSION.SDK_INT,
                    prefs.getWearOsLiveUpdatesEnabled()
                )
            )
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(accentColor)
            .setProgress(100, percent, false)
            .setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgress(percent)
                    .setStyledByProgress(true)
                    .addProgressSegment(
                        NotificationCompat.ProgressStyle.Segment(100).setColor(accentColor)
                    )
            )
            .setRequestPromotedOngoing(true)

        if (isSamsung) {
            val expandedViews = buildExpandedRemoteViews(context, snapshot, smallIconRes, title, subtitle)
            val chipIcon = Icon.createWithResource(context, smallIconRes)
            val cardIcon = badgeBitmap?.let(Icon::createWithBitmap) ?: chipIcon
            val extras = Bundle().apply {
                putBoolean("android.showSmallIcon", true)
                putParcelable("android.ongoingActivityNoti.nowbarExpandRemoteView", expandedViews)
                putParcelable("android.ongoingActivityNoti.chipIcon", chipIcon)
                putParcelable("android.ongoingActivityNoti.cardIcon", cardIcon)
                putParcelable("android.ongoingActivityNoti.nowbarIcon", cardIcon)
                putInt("android.ongoingActivityNoti.chipBgColor", accentColor)
                putInt("android.ongoingActivityNoti.progress", percent)
                putInt("android.ongoingActivityNoti.progressMax", 100)
                putInt("android.ongoingActivityNoti.progressSegments.progressColor", accentColor)
            }
            builder.addExtras(extras)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, builder.build())
            posted = true
            WearBridge.publishLiveUpdate(
                context = context,
                id = NOTIF_ID,
                title = title,
                text = subtitle,
                chipText = chipText,
                accentColor = accentColor,
                progress = percent,
                progressMax = 100,
                indeterminate = false,
                iconBitmap = badgeBitmap
            )
        }.onFailure {
            Log.w(TAG, "Failed to post charging live update", it)
        }
    }

    private fun cancelLocked(context: Context) {
        if (!posted) return
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIF_ID) }
        WearBridge.cancelLiveUpdate(context, NOTIF_ID)
        posted = false
    }
}
