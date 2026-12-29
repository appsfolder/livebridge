package com.appsfolder.livebridge.liveupdate

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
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
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Monitors connected Bluetooth accessories (Galaxy Buds with Left/Right/Case bars + live Off/ANC
 * control, headsets, and Galaxy Watch via Shizuku) and maintains live Now Bar (Promoted Ongoing)
 * battery chips and Samsung One UI expanded Now Bar cards.
 */
object AccessoryBatteryLiveMonitor {

    private const val TAG = "AccessoryBatteryLive"
    private const val ACTION_BATTERY_LEVEL_CHANGED = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    private const val EXTRA_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
    private const val POLL_INTERVAL_MS = 45_000L
    private const val NOTIF_ID_BASE = 742_000
    private const val SHIZUKU_PERMISSION_REQUEST_CODE = 7421

    private val lock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var registered = false
    private var appContext: Context? = null
    private val activeNotifIds = mutableMapOf<String, Int>()
    private val cachedLevels = mutableMapOf<String, Int>()

    private val shizukuPermissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE && grantResult == PackageManager.PERMISSION_GRANTED) {
            appContext?.let { syncNow(it) }
        }
    }

    private val shizukuBinderListener = Shizuku.OnBinderReceivedListener {
        appContext?.let { syncNow(it) }
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            val ctx = appContext ?: return
            syncNow(ctx)
            if (registered) {
                mainHandler.postDelayed(this, POLL_INTERVAL_MS)
            }
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (device != null && level in 0..100) {
                        synchronized(lock) {
                            cachedLevels[device.address] = level
                        }
                    }
                    syncNow(context.applicationContext)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    if (device != null) {
                        synchronized(lock) {
                            cachedLevels.remove(device.address)
                        }
                        GalaxyBudsAncController.clearDevice(device.address)
                    }
                    syncNow(context.applicationContext)
                }
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    mainHandler.postDelayed({ syncNow(context.applicationContext) }, 1_200L)
                }
            }
        }
    }

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isShizukuAvailable(): Boolean {
        return runCatching { Shizuku.pingBinder() }.getOrDefault(false)
    }

    fun hasShizukuPermission(): Boolean {
        return runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun requestShizukuPermission(context: Context) {
        appContext = context.applicationContext
        runCatching {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            }
        }
    }

    fun start(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            appContext = ctx
            if (!registered) {
                val filter = IntentFilter().apply {
                    addAction(ACTION_BATTERY_LEVEL_CHANGED)
                    addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                    addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                }
                runCatching {
                    ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
                    registered = true
                }.onFailure {
                    Log.w(TAG, "Failed to register Bluetooth battery receiver", it)
                }
                runCatching {
                    Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
                    Shizuku.addBinderReceivedListenerSticky(shizukuBinderListener)
                }
                mainHandler.removeCallbacks(pollRunnable)
                mainHandler.postDelayed(pollRunnable, POLL_INTERVAL_MS)
            }
        }
        syncNow(ctx)
    }

    fun stop(context: Context) {
        val ctx = context.applicationContext
        synchronized(lock) {
            mainHandler.removeCallbacks(pollRunnable)
            if (registered) {
                runCatching { ctx.unregisterReceiver(receiver) }
                registered = false
            }
            runCatching {
                Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
                Shizuku.removeBinderReceivedListener(shizukuBinderListener)
            }
            cancelAllLocked(ctx)
        }
    }

    fun syncNow(context: Context) {
        val ctx = context.applicationContext
        ioExecutor.execute {
            syncInternal(ctx)
        }
    }

    private fun syncInternal(ctx: Context) {
        val prefs = ConverterPrefs(ctx)
        if (!prefs.getConverterEnabled() || !prefs.getAccessoryBatteryLiveEnabled()) {
            synchronized(lock) { cancelAllLocked(ctx) }
            return
        }
        if (!hasBluetoothConnectPermission(ctx)) {
            synchronized(lock) { cancelAllLocked(ctx) }
            return
        }

        val devices = readConnectedBatteryDevices(ctx, prefs)
        val activeKeys = devices.mapTo(mutableSetOf()) { it.key }

        synchronized(lock) {
            val manager = NotificationManagerCompat.from(ctx)
            val stale = activeNotifIds.keys.filter { it !in activeKeys }
            for (k in stale) {
                activeNotifIds.remove(k)?.let { id ->
                    runCatching { manager.cancel(id) }
                    WearBridge.cancelLiveUpdate(ctx, id)
                }
            }

            if (devices.isEmpty()) {
                return
            }

            LiveUpdateNotifier.ensureChannel(ctx)
            for (info in devices) {
                val notifId = activeNotifIds.getOrPut(info.key) {
                    NOTIF_ID_BASE + ((info.key.hashCode() and 0x7FFFFFFF) % 10_000)
                }
                val accentColor = resolveAccentColor(info)
                val showAncControls = info.isBuds && GalaxyBudsAncController.isGalaxyBudsName(info.displayName)
                postBatteryNotification(ctx, manager, notifId, info, accentColor, showAncControls)
            }
        }
    }

    private data class ConnectedAccessoryBattery(
        val key: String,
        val deviceAddress: String,
        val displayName: String,
        val chipText: String,
        val detailText: String,
        val subtitle: String,
        val percentForColor: Int,
        val charging: Boolean,
        val iconRes: Int,
        val isBuds: Boolean,
        val leftPercent: Int? = null,
        val rightPercent: Int? = null,
        val casePercent: Int? = null,
        val combinedPercent: Int? = null
    )

    @SuppressLint("MissingPermission")
    fun getPairedDevicesForPicker(context: Context): List<PairedBluetoothDeviceItem> {
        if (!hasBluetoothConnectPermission(context)) return emptyList()
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter = bm.adapter ?: return emptyList()
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        val overrides = ConverterPrefs(context).getAccessoryDeviceIconOverrides()
        return bonded.mapNotNull { device ->
            val rawName = runCatching { device.name }.getOrNull()?.trim().orEmpty()
            val addr = device.address?.trim().orEmpty()
            if (rawName.isBlank() || addr.isBlank()) return@mapNotNull null
            val btClass = runCatching { device.bluetoothClass }.getOrNull()
            val detected = AccessoryDeviceClassifier.detect(rawName, btClass)
            val overrideType = AccessoryDeviceType.fromId(overrides[addr.uppercase(Locale.ROOT)])
            PairedBluetoothDeviceItem(
                address = addr,
                name = rawName,
                connected = isDeviceConnected(device),
                detectedType = detected,
                overrideType = overrideType
            )
        }.sortedWith(
            compareByDescending<PairedBluetoothDeviceItem> { it.connected }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )
    }

    @SuppressLint("MissingPermission")
    private fun readConnectedBatteryDevices(
        context: Context,
        prefs: ConverterPrefs
    ): List<ConnectedAccessoryBattery> {
        val allowBuds = prefs.getAccessoryBatteryBudsEnabled()
        val allowWatches = prefs.getAccessoryBatteryWatchesEnabled()
        val allowOther = prefs.getAccessoryBatteryOtherEnabled()
        if (!allowBuds && !allowWatches && !allowOther) return emptyList()

        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter = bm.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()

        val useOneUiIcons = prefs.getOneUiIconsEnabled()
        val iconOverrides = prefs.getAccessoryDeviceIconOverrides()
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        val connectedDevices = bonded.filter { isDeviceConnected(it) }
        val widgetSnapshots = if ((allowBuds || allowWatches) && hasShizukuPermission()) {
            readSamsungBatteryWidgetViaShizuku()
        } else {
            emptyMap()
        }

        val result = mutableListOf<ConnectedAccessoryBattery>()

        for (device in connectedDevices) {
            val rawName = runCatching { device.name }.getOrNull()?.trim().orEmpty()
            if (rawName.isBlank()) continue
            val btClass = runCatching { device.bluetoothClass }.getOrNull()
            val detectedType = AccessoryDeviceClassifier.detect(rawName, btClass)
            val overrideType = AccessoryDeviceType.fromId(iconOverrides[device.address.uppercase(Locale.ROOT)])
            val effectiveType = overrideType ?: detectedType
            val category = when (AccessoryBatteryPolicy.classifyCategory(rawName)) {
                AccessoryBatteryPolicy.AccessoryCategory.BUDS -> AccessoryBatteryPolicy.AccessoryCategory.BUDS
                AccessoryBatteryPolicy.AccessoryCategory.WATCH -> AccessoryBatteryPolicy.AccessoryCategory.WATCH
                AccessoryBatteryPolicy.AccessoryCategory.OTHER -> when {
                    detectedType.isEarbudsFamily -> AccessoryBatteryPolicy.AccessoryCategory.BUDS
                    detectedType == AccessoryDeviceType.WATCH || detectedType == AccessoryDeviceType.BAND ->
                        AccessoryBatteryPolicy.AccessoryCategory.WATCH
                    else -> AccessoryBatteryPolicy.AccessoryCategory.OTHER
                }
            }
            val categoryAllowed = when (category) {
                AccessoryBatteryPolicy.AccessoryCategory.BUDS -> allowBuds
                AccessoryBatteryPolicy.AccessoryCategory.WATCH -> allowWatches
                AccessoryBatteryPolicy.AccessoryCategory.OTHER -> allowOther
            }
            if (!categoryAllowed) continue
            val compact = compactDeviceLabel(rawName)
            val macSuffix = device.address.takeLast(5).uppercase(Locale.ROOT)
            val widgetGroup = widgetSnapshots[macSuffix]
            val isBuds = category == AccessoryBatteryPolicy.AccessoryCategory.BUDS
            val isGalaxyBuds = isBuds && GalaxyBudsAncController.isGalaxyBudsName(rawName)
            val sppStatus = if (isGalaxyBuds) GalaxyBudsAncController.getCachedStatus(device.address) else null

            // 1) Split Left/Right from Samsung BatteryWidget (Shizuku) OR Galaxy Buds SPP EXTENDED_STATUS_UPDATED
            val resolvedLeft = widgetGroup?.left ?: sppStatus?.leftPercent
            val resolvedRight = widgetGroup?.right ?: sppStatus?.rightPercent
            val resolvedCase = widgetGroup?.cradle ?: sppStatus?.casePercent
            val resolvedCharging = widgetGroup?.charging == true

            if (isGalaxyBuds && (resolvedLeft == null || resolvedRight == null)) {
                GalaxyBudsAncController.maybePollStatusAsync(context, device.address) {
                    syncNow(context)
                }
            }

            if (resolvedLeft != null || resolvedRight != null) {
                val split = BudsSplitBattery(
                    left = resolvedLeft,
                    right = resolvedRight,
                    cradle = resolvedCase
                )
                val formatted = AccessoryBatteryPolicy.formatBudsBatteryDisplay(compact, split)
                val chargingSuffix = if (resolvedCharging) " ⚡" else ""
                val rawIconRes = when {
                    overrideType != null -> overrideType.iconRes
                    detectedType == AccessoryDeviceType.BUDS -> when {
                        resolvedLeft != null && resolvedRight != null -> R.drawable.oui_systemui_ic_buds4_pair_solid
                        resolvedRight != null -> R.drawable.oui_systemui_ic_buds4_right_solid
                        else -> R.drawable.oui_systemui_ic_buds4_solid
                    }
                    else -> detectedType.iconRes
                }
                val iconRes = AppIcons.resolve(rawIconRes, useOneUiIcons)
                result += ConnectedAccessoryBattery(
                    key = device.address,
                    deviceAddress = device.address,
                    displayName = rawName,
                    chipText = "${formatted.first}$chargingSuffix",
                    detailText = if (resolvedCharging) "Charging · ${formatted.second}" else formatted.second,
                    subtitle = formatSubtitle(context, effectiveType, resolvedCharging),
                    percentForColor = split.effectiveMinPercent() ?: 50,
                    charging = resolvedCharging,
                    iconRes = iconRes,
                    isBuds = true,
                    leftPercent = resolvedLeft,
                    rightPercent = resolvedRight,
                    casePercent = resolvedCase
                )
                continue
            }

            if (widgetGroup != null) {
                val combined = widgetGroup.combined
                if (combined != null) {
                    val casePart = resolvedCase?.let { " · Case $it%" }.orEmpty()
                    val chargingSuffix = if (widgetGroup.charging) " ⚡" else ""
                    val detail = if (widgetGroup.charging) {
                        "Charging $combined%$casePart"
                    } else {
                        "Battery $combined%$casePart"
                    }
                    result += ConnectedAccessoryBattery(
                        key = device.address,
                        deviceAddress = device.address,
                        displayName = rawName,
                        chipText = "$compact $combined%$chargingSuffix",
                        detailText = detail,
                        subtitle = formatSubtitle(context, effectiveType, widgetGroup.charging),
                        percentForColor = combined,
                        charging = widgetGroup.charging,
                        iconRes = effectiveType.resolvedIconRes(useOneUiIcons),
                        isBuds = isBuds,
                        casePercent = resolvedCase,
                        combinedPercent = combined
                    )
                    continue
                }
            }

            // 2) Standard Bluetooth HFP/GATT battery level (works without Shizuku)
            val hfpLevel = readBatteryLevel(device).takeIf { it in 0..100 }
                ?: synchronized(lock) { cachedLevels[device.address] }
            if (hfpLevel != null) {
                result += ConnectedAccessoryBattery(
                    key = device.address,
                    deviceAddress = device.address,
                    displayName = rawName,
                    chipText = "$compact $hfpLevel%",
                    detailText = "Battery $hfpLevel%",
                    subtitle = formatSubtitle(context, effectiveType, charging = false),
                    percentForColor = hfpLevel,
                    charging = false,
                    iconRes = effectiveType.resolvedIconRes(useOneUiIcons),
                    isBuds = isBuds,
                    combinedPercent = hfpLevel
                )
            }
        }
        return result
    }

    private fun readSamsungBatteryWidgetViaShizuku(): Map<String, SamsungWidgetDeviceBattery> {
        return runCatching {
            val newProcess = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }
            val process = newProcess.invoke(
                null,
                arrayOf("sh", "-c", "logcat -d -s BatteryWidget/DeviceInfoManager:I BatteryWidget/ArcWidget:I | tail -n 40"),
                null,
                null
            ) as Process

            val lines = mutableListOf<String>()
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    lines += line
                    line = reader.readLine()
                }
            }
            process.waitFor()
            AccessoryBatteryPolicy.parseSamsungBatteryWidgetLog(lines)
        }.getOrElse {
            Log.w(TAG, "Shizuku companion battery read skipped/failed", it)
            emptyMap()
        }
    }

    private fun isDeviceConnected(device: BluetoothDevice): Boolean {
        return runCatching {
            val m = device.javaClass.getMethod("isConnected")
            (m.invoke(device) as? Boolean) == true
        }.getOrDefault(false)
    }

    private fun readBatteryLevel(device: BluetoothDevice): Int {
        return runCatching {
            val m = device.javaClass.getMethod("getBatteryLevel")
            (m.invoke(device) as? Int) ?: -1
        }.getOrDefault(-1)
    }

    private fun compactDeviceLabel(raw: String): String {
        val withoutPossessive = raw.replace(Regex("^[^\\s]+'s\\s+", RegexOption.IGNORE_CASE), "").trim()
        val withoutGalaxy = withoutPossessive.replace(Regex("^galaxy\\s+", RegexOption.IGNORE_CASE), "").trim()
        val withoutSuffix = withoutGalaxy.replace(Regex("\\s*\\([A-Z0-9]{4}\\)\\s*$"), "").trim()
        val candidate = withoutSuffix.ifBlank { withoutGalaxy }.ifBlank { withoutPossessive }.ifBlank { raw }
        return if (candidate.length <= 12) candidate else candidate.take(12).trimEnd()
    }

    private fun formatSubtitle(
        context: Context,
        deviceType: AccessoryDeviceType,
        charging: Boolean
    ): String {
        val kind = deviceType.localizedLabel(context)
        val state = if (charging) {
            NativeAppStrings.text(context, "Charging", "Зарядка", "Cargando", "Wird geladen", "Şarj oluyor")
        } else {
            NativeAppStrings.text(context, "Connected", "Подключено", "Conectado", "Verbunden", "Bağlandı")
        }
        return "$kind · $state"
    }

    private fun buildAncPendingIntent(
        context: Context,
        deviceAddress: String,
        targetMode: GalaxyBudsNoiseMode
    ): PendingIntent {
        val intent = Intent(context, BudsAncActionReceiver::class.java).apply {
            action = BudsAncActionReceiver.ACTION_SET_BUDS_NOISE_CONTROL
            putExtra(BudsAncActionReceiver.EXTRA_DEVICE_ADDRESS, deviceAddress)
            putExtra(BudsAncActionReceiver.EXTRA_NOISE_MODE, targetMode.name)
        }
        val requestCode = ((deviceAddress.hashCode() * 31) + targetMode.ordinal) and 0x7FFFFFFF
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildExpandedRemoteViews(
        context: Context,
        info: ConnectedAccessoryBattery,
        ancMode: GalaxyBudsNoiseMode
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.nowbar_buds_expanded)
        rv.setImageViewResource(R.id.buds_card_icon, info.iconRes)
        rv.setTextViewText(R.id.buds_card_title, info.displayName)
        rv.setTextViewText(R.id.buds_card_subtitle, info.subtitle)

        val leftLabel = NativeAppStrings.text(context, "Left", "Левый", "Izq.", "Links", "Sol")
        val rightLabel = NativeAppStrings.text(context, "Right", "Правый", "Der.", "Rechts", "Sağ")
        val caseLabel = NativeAppStrings.text(context, "Case", "Кейс", "Estuche", "Case", "Kutu")
        val batteryLabel = NativeAppStrings.text(context, "Battery", "Заряд", "Batería", "Akku", "Pil")
        val offLabel = NativeAppStrings.text(context, "Off", "Выкл", "Desact.", "Aus", "Kapalı")

        val hasSplit = info.leftPercent != null || info.rightPercent != null
        if (hasSplit) {
            rv.setViewVisibility(R.id.buds_row_single, View.GONE)
            if (info.leftPercent != null) {
                rv.setViewVisibility(R.id.buds_row_left, View.VISIBLE)
                rv.setTextViewText(R.id.buds_label_left, leftLabel)
                rv.setProgressBar(R.id.buds_progress_left, 100, info.leftPercent.coerceIn(0, 100), false)
                rv.setTextViewText(R.id.buds_percent_left, "${info.leftPercent}%")
            } else {
                rv.setViewVisibility(R.id.buds_row_left, View.GONE)
            }
            if (info.rightPercent != null) {
                rv.setViewVisibility(R.id.buds_row_right, View.VISIBLE)
                rv.setTextViewText(R.id.buds_label_right, rightLabel)
                rv.setProgressBar(R.id.buds_progress_right, 100, info.rightPercent.coerceIn(0, 100), false)
                rv.setTextViewText(R.id.buds_percent_right, "${info.rightPercent}%")
            } else {
                rv.setViewVisibility(R.id.buds_row_right, View.GONE)
            }
        } else {
            rv.setViewVisibility(R.id.buds_row_left, View.GONE)
            rv.setViewVisibility(R.id.buds_row_right, View.GONE)
            val pct = info.combinedPercent ?: info.percentForColor
            rv.setViewVisibility(R.id.buds_row_single, View.VISIBLE)
            rv.setTextViewText(R.id.buds_label_single, batteryLabel)
            rv.setProgressBar(R.id.buds_progress_single, 100, pct.coerceIn(0, 100), false)
            rv.setTextViewText(R.id.buds_percent_single, "$pct%")
        }

        if (info.casePercent != null) {
            rv.setViewVisibility(R.id.buds_row_case, View.VISIBLE)
            rv.setTextViewText(R.id.buds_label_case, caseLabel)
            rv.setProgressBar(R.id.buds_progress_case, 100, info.casePercent.coerceIn(0, 100), false)
            rv.setTextViewText(R.id.buds_percent_case, "${info.casePercent}%")
        } else {
            rv.setViewVisibility(R.id.buds_row_case, View.GONE)
        }

        val showAncControls = info.isBuds && GalaxyBudsAncController.isGalaxyBudsName(info.displayName)
        if (showAncControls) {
            rv.setViewVisibility(R.id.buds_anc_segment_container, View.VISIBLE)
            rv.setTextViewText(R.id.buds_btn_off, offLabel)
            rv.setTextViewText(R.id.buds_btn_anc, "ANC")
            val ancActive = ancMode.isAncActive
            rv.setInt(
                R.id.buds_btn_off,
                "setBackgroundResource",
                if (!ancActive) R.drawable.bg_nowbar_segment_active else android.R.color.transparent
            )
            rv.setInt(
                R.id.buds_btn_anc,
                "setBackgroundResource",
                if (ancActive) R.drawable.bg_nowbar_segment_active else android.R.color.transparent
            )
            rv.setOnClickPendingIntent(
                R.id.buds_btn_off,
                buildAncPendingIntent(context, info.deviceAddress, GalaxyBudsNoiseMode.OFF)
            )
            rv.setOnClickPendingIntent(
                R.id.buds_btn_anc,
                buildAncPendingIntent(context, info.deviceAddress, GalaxyBudsNoiseMode.ANC)
            )
        } else {
            rv.setViewVisibility(R.id.buds_anc_segment_container, View.GONE)
        }

        return rv
    }

    private fun resolveAccentColor(info: ConnectedAccessoryBattery): Int = when {
        info.charging -> Color.parseColor("#25B871")
        info.percentForColor <= 15 -> Color.parseColor("#E8453C")
        info.percentForColor <= 25 -> Color.parseColor("#F59E1B")
        else -> Color.parseColor("#387AFF")
    }

    @SuppressLint("MissingPermission")
    private fun postBatteryNotification(
        context: Context,
        manager: NotificationManagerCompat,
        notifId: Int,
        info: ConnectedAccessoryBattery,
        accentColor: Int,
        showAncControls: Boolean
    ) {
        val ancMode = GalaxyBudsAncController.getMode(info.deviceAddress)
        val isSamsung = DeviceProps.isSamsung()
        val progressPercent = when {
            info.leftPercent != null && info.rightPercent != null ->
                ((info.leftPercent + info.rightPercent) / 2).coerceIn(0, 100)
            else -> info.percentForColor.coerceIn(0, 100)
        }

        val builder = NotificationCompat.Builder(
            context,
            "livebridge_network_connections"
        )
            .setSmallIcon(IconCompat.createWithResource(context, info.iconRes))
            .setContentTitle(info.displayName)
            .setContentText(info.detailText)
            .setShortCriticalText(info.chipText)
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(true)
            .setLocalOnly(
                WearOsLiveUpdatesPolicy.isLocalOnly(
                    Build.VERSION.SDK_INT,
                    ConverterPrefs(context).getWearOsLiveUpdatesEnabled()
                )
            )
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setColor(accentColor)
            .setProgress(100, progressPercent, false)
            .setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgress(progressPercent)
                    .setStyledByProgress(true)
            )
            .setRequestPromotedOngoing(true)

        // Standard Off / ANC actions keep notification shade interactive AND stay AOSP-promotable.
        if (showAncControls) {
            val offLabel = NativeAppStrings.text(context, "Off", "Выкл", "Desact.", "Aus", "Kapalı")
            builder.addAction(
                NotificationCompat.Action.Builder(
                    0,
                    if (!ancMode.isAncActive) "● $offLabel" else offLabel,
                    buildAncPendingIntent(context, info.deviceAddress, GalaxyBudsNoiseMode.OFF)
                ).build()
            )
            builder.addAction(
                NotificationCompat.Action.Builder(
                    0,
                    if (ancMode.isAncActive) "● ANC" else "ANC",
                    buildAncPendingIntent(context, info.deviceAddress, GalaxyBudsNoiseMode.ANC)
                ).build()
            )
        }

        if (isSamsung) {
            // IMPORTANT for Samsung One UI 9 (API 36/37):
            // 1) Do NOT call setCustomBigContentView() — strips FLAG_PROMOTED_ONGOING.
            // 2) Do NOT set android.ongoingActivityNoti.style=1 or nowbarRemoteView:
            //    - style=1 routes into Samsung's legacy OA constructor which ignores nowbarExpandRemoteView.
            //    - nowbarRemoteView draws on top of Samsung's native lockscreen pill causing overlapping text.
            //    - Leaving native promoted Ongoing (style=0) with android.showSmallIcon=true replaces the
            //      app launcher icon on the left with the tinted Buds squircle AND loads nowbarExpandRemoteView.
            val expandedViews = buildExpandedRemoteViews(context, info, ancMode)
            val extras = Bundle().apply {
                putBoolean("android.showSmallIcon", true)
                putParcelable("android.ongoingActivityNoti.nowbarExpandRemoteView", expandedViews)
                putInt("android.ongoingActivityNoti.chipBgColor", accentColor)
                putInt("android.ongoingActivityNoti.progress", progressPercent)
                putInt("android.ongoingActivityNoti.progressMax", 100)
                putInt("android.ongoingActivityNoti.progressSegments.progressColor", accentColor)
            }
            builder.addExtras(extras)
        }

        runCatching {
            manager.notify(notifId, builder.build())
            val watchBadge = renderAccessoryBadgeBitmap(context, info.iconRes, accentColor)
            WearBridge.publishLiveUpdate(
                context = context,
                id = notifId,
                title = info.displayName,
                text = info.detailText,
                subText = info.subtitle,
                chipText = info.chipText,
                accentColor = accentColor,
                progress = progressPercent,
                progressMax = 100,
                indeterminate = false,
                iconBitmap = watchBadge
            )
        }.onFailure {
            Log.w(TAG, "Failed to post accessory battery live update for ${info.displayName}", it)
        }
    }

    private fun renderAccessoryBadgeBitmap(context: Context, iconRes: Int, bgColor: Int): Bitmap? = runCatching {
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

    private fun cancelAllLocked(context: Context) {
        if (activeNotifIds.isEmpty()) return
        val manager = NotificationManagerCompat.from(context)
        activeNotifIds.values.forEach { id ->
            runCatching { manager.cancel(id) }
            WearBridge.cancelLiveUpdate(context, id)
        }
        activeNotifIds.clear()
    }
}
