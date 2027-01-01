package com.appsfolder.livebridge.wear

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Wear OS LiveBridge dashboard opened when tapping the Watch Now Bar pill or app icon.
 * Displays all active phone Live Updates with full details (charging %, ETA, wattage,
 * battery temperature, weather, downloads, Buds battery, etc.) in scrollable round-watch cards.
 *
 * Uses Samsung One UI 9 motion specs (references/08-motion.md):
 * - Default decelerate: PathInterpolator(0.22f, 0.25f, 0f, 1f)
 * - Exit accelerate: PathInterpolator(0.4f, 0f, 1f, 1f)
 * - Press recoil: scale 0.96 (button) / 0.98 (card) in 100ms linear -> 350ms default release
 * - Dismiss: horizontal slide + scale 0.90 + fade (200ms exit) -> height/margin collapse (250ms default)
 * - Dismiss all: staggered 40ms cascade sweep right
 */
class WearActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var cardsContainer: LinearLayout
    private lateinit var headerSubtitle: TextView

    private val cardHolders = LinkedHashMap<Int, CardHolder>()
    private val dismissingIds = HashSet<Int>()
    private val pendingLocalDismissIds = HashSet<Int>()
    private var emptyView: TextView? = null
    private var dismissAllButton: TextView? = null
    private var dismissAllExiting = false
    private var initialRender = true
    private var dp = 1f
    private var touchSlop = 0

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { reconcileUpdates(WearLiveUpdateNotifier.activeUpdates.value) }

    private class CardHolder(
        val id: Int,
        val root: LinearLayout,
        val iconView: ImageView,
        val titleView: TextView,
        val subView: TextView,
        val chipView: TextView,
        val detailsView: TextView,
        val progressBar: ProgressBar,
        val dismissBtn: TextView,
        var lastIconBytes: ByteArray? = null
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WearLiveUpdateNotifier.ensureChannel(this)

        dp = resources.displayMetrics.density
        touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        val sidePad = (dp * 16).toInt()
        val vertPad = (dp * 28).toInt()

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(COLOR_BG_DARK)
            isVerticalScrollBarEnabled = false
            isFocusable = true
            isFocusableInTouchMode = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(sidePad, vertPad, sidePad, vertPad)
        }

        val headerTitle = TextView(this).apply {
            text = getString(R.string.app_name)
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        headerSubtitle = TextView(this).apply {
            setTextColor(COLOR_TEXT_SECONDARY)
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(0, (dp * 2).toInt(), 0, (dp * 10).toInt())
        }
        cardsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        root.addView(headerTitle)
        root.addView(headerSubtitle)
        root.addView(cardsContainer)
        scrollView.addView(root)
        setContentView(scrollView)
        scrollView.requestFocus()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        scope.launch(Dispatchers.IO) {
            SelfUpdate.publishInfo(applicationContext)
        }

        scope.launch {
            WearLiveUpdateNotifier.activeUpdates.collectLatest { list ->
                reconcileUpdates(list)
            }
        }

        scope.launch {
            SelfUpdate.pendingConfirm.collectLatest { confirm ->
                if (confirm != null) {
                    runCatching { startActivity(confirm) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        SelfUpdate.pendingConfirm.value?.let { confirm ->
            runCatching { startActivity(confirm) }
        }
    }

    private fun updateHeaderSubtitle(visibleCount: Int) {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val ver = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()

        headerSubtitle.text = when {
            !granted -> "Notification permission required"
            visibleCount == 0 -> "v$ver · Waiting for phone Live Updates"
            visibleCount == 1 -> "1 active Live Update"
            else -> "$visibleCount active Live Updates"
        }
    }

    private fun reconcileUpdates(updates: List<WearProtocol.LiveUpdatePayload>) {
        val incomingById = updates.associateBy { it.id }

        // 1. Animate out cards removed remotely (e.g. dismissed on the phone).
        val removedIds = cardHolders.keys.filter { it !in incomingById && it !in dismissingIds }
        for (id in removedIds) {
            val holder = cardHolders[id] ?: continue
            animateCardDismiss(holder, direction = 1f, startDelayMs = 0L, notifyPhone = false)
        }

        // 2. Remove empty view if incoming updates exist.
        if (updates.isNotEmpty()) {
            removeEmptyView(animate = !initialRender)
        }

        // 3. Add new cards or update existing cards in place without interrupting animations.
        updates.forEachIndexed { index, item ->
            if (item.id in dismissingIds) return@forEachIndexed
            val existing = cardHolders[item.id]
            if (existing != null) {
                bindLiveUpdateCard(existing, item)
            } else {
                val holder = createLiveUpdateCard(item)
                bindLiveUpdateCard(holder, item)
                cardHolders[item.id] = holder
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (dp * CARD_SPACING_DP).toInt()
                }
                val insertAt = insertIndexForCard()
                cardsContainer.addView(holder.root, insertAt, lp)
                if (!initialRender) {
                    holder.root.alpha = 0f
                    holder.root.translationY = dp * 12f
                    holder.root.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay((index * STAGGER_MS).coerceAtMost(160L))
                        .setDuration(DUR_CARD_ENTER_MS)
                        .setInterpolator(ONEUI_DEFAULT)
                        .setListener(null)
                        .start()
                }
            }
        }

        // 4. Sync header count and footer state.
        val visibleCount = cardHolders.keys.count { it !in dismissingIds }
        updateHeaderSubtitle(visibleCount)
        syncDismissAllButton(visibleCount)
        if (visibleCount == 0 && dismissingIds.isEmpty()) {
            showEmptyView(animate = !initialRender)
        }
        initialRender = false
    }

    private fun insertIndexForCard(): Int {
        val btn = dismissAllButton ?: return cardsContainer.childCount
        val idx = cardsContainer.indexOfChild(btn)
        return if (idx >= 0) idx else cardsContainer.childCount
    }

    private fun syncDismissAllButton(visibleCount: Int) {
        if (visibleCount > 1) {
            dismissAllExiting = false
            val existing = dismissAllButton
            if (existing != null) {
                existing.animate().setListener(null).cancel()
                existing.alpha = 1f
                existing.scaleX = 1f
                existing.scaleY = 1f
                existing.isEnabled = true
                return
            }
            val btnBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp * 999f
                setColor(COLOR_BUTTON_BG)
            }
            val btn = TextView(this).apply {
                text = "Dismiss all"
                setTextColor(Color.WHITE)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                background = btnBg
                setPadding((dp * 14).toInt(), (dp * 9).toInt(), (dp * 14).toInt(), (dp * 9).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (dp * 2).toInt()
                }
                setOnClickListener {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    dismissAllAnimated()
                }
            }
            attachRecoilTouch(btn, pressScale = RECOIL_BUTTON, pressedColor = COLOR_BUTTON_PRESSED_BG, restColor = COLOR_BUTTON_BG)
            dismissAllButton = btn
            cardsContainer.addView(btn)
            if (!initialRender) {
                btn.alpha = 0f
                btn.scaleX = 0.88f
                btn.scaleY = 0.88f
                btn.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(DUR_ENTER_SHORT_MS)
                    .setInterpolator(ONEUI_DEFAULT)
                    .start()
            }
        } else {
            val btn = dismissAllButton ?: return
            if (dismissAllExiting) return
            dismissAllExiting = true
            btn.isEnabled = false
            btn.animate().cancel()
            btn.animate()
                .alpha(0f)
                .scaleX(0.88f)
                .scaleY(0.88f)
                .setDuration(DUR_EXIT_SHORT_MS)
                .setInterpolator(ONEUI_EXIT)
                .setListener(object : AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }
                    override fun onAnimationEnd(animation: Animator) {
                        btn.animate().setListener(null)
                        if (!cancelled && dismissAllButton === btn && dismissAllExiting) {
                            cardsContainer.removeView(btn)
                            dismissAllButton = null
                            dismissAllExiting = false
                        }
                    }
                })
                .start()
        }
    }

    private fun showEmptyView(animate: Boolean) {
        if (emptyView != null) return
        val tv = TextView(this).apply {
            text = "Active notifications from your phone will appear here and in the Watch Now Bar."
            setTextColor(Color.parseColor("#8E96A4"))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding((dp * 8).toInt(), (dp * 10).toInt(), (dp * 8).toInt(), (dp * 6).toInt())
        }
        emptyView = tv
        cardsContainer.addView(tv)
        if (animate) {
            tv.alpha = 0f
            tv.translationY = dp * 10f
            tv.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(DUR_CARD_ENTER_MS)
                .setInterpolator(ONEUI_DEFAULT)
                .setListener(null)
                .start()
        }
    }

    private fun removeEmptyView(animate: Boolean) {
        val tv = emptyView ?: return
        emptyView = null
        tv.animate().cancel()
        if (!animate) {
            cardsContainer.removeView(tv)
            return
        }
        tv.animate()
            .alpha(0f)
            .setDuration(DUR_EXIT_SHORT_MS)
            .setInterpolator(ONEUI_EXIT)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    tv.animate().setListener(null)
                    cardsContainer.removeView(tv)
                }
            })
            .start()
    }

    private fun createLiveUpdateCard(item: WearProtocol.LiveUpdatePayload): CardHolder {
        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp * CARD_RADIUS_DP
            setColor(COLOR_CARD_DARK)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            val pad = (dp * 12).toInt()
            setPadding(pad, pad, pad, pad)
        }

        // Top row: icon + title/subText + chip pill
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val iconSize = (dp * 32).toInt()
        val iconView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(iconSize, iconSize).apply {
                marginEnd = (dp * 10).toInt()
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        topRow.addView(iconView)

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val titleView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        val subView = TextView(this).apply {
            setTextColor(COLOR_TEXT_SECONDARY)
            textSize = 11f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        titleCol.addView(titleView)
        titleCol.addView(subView)
        topRow.addView(titleCol)

        val chipView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setPadding((dp * 7).toInt(), (dp * 3).toInt(), (dp * 7).toInt(), (dp * 3).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = (dp * 6).toInt()
            }
        }
        topRow.addView(chipView)
        card.addView(topRow)

        val detailsView = TextView(this).apply {
            setTextColor(Color.parseColor("#D8DFE8"))
            textSize = 12f
            setPadding(0, (dp * 8).toInt(), 0, 0)
        }
        card.addView(detailsView)

        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (dp * 6).toInt()
            ).apply {
                topMargin = (dp * 8).toInt()
            }
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#33FFFFFF"))
        }
        card.addView(progressBar)

        val dismissBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp * 999f
            setColor(COLOR_BUTTON_BG)
        }
        val dismissBtn = TextView(this).apply {
            text = "Dismiss"
            setTextColor(Color.parseColor("#E5E9F0"))
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = dismissBg
            setPadding((dp * 10).toInt(), (dp * 6).toInt(), (dp * 10).toInt(), (dp * 6).toInt())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (dp * 10).toInt()
            }
        }
        card.addView(dismissBtn)

        val holder = CardHolder(
            id = item.id,
            root = card,
            iconView = iconView,
            titleView = titleView,
            subView = subView,
            chipView = chipView,
            detailsView = detailsView,
            progressBar = progressBar,
            dismissBtn = dismissBtn
        )

        dismissBtn.setOnClickListener {
            if (holder.id in dismissingIds) return@setOnClickListener
            dismissBtn.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            animateCardDismiss(holder, direction = 1f, startDelayMs = 0L, notifyPhone = true)
        }
        attachRecoilTouch(
            dismissBtn,
            pressScale = RECOIL_BUTTON,
            pressedColor = COLOR_BUTTON_PRESSED_BG,
            restColor = COLOR_BUTTON_BG
        )
        attachSwipeToDismiss(holder)

        return holder
    }

    private fun bindLiveUpdateCard(holder: CardHolder, item: WearProtocol.LiveUpdatePayload) {
        val bytes = item.iconPng
        if (!bytes.contentEquals(holder.lastIconBytes)) {
            holder.lastIconBytes = bytes
            val bmp = bytes?.let {
                runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull()
            }
            if (bmp != null) {
                holder.iconView.clearColorFilter()
                holder.iconView.setImageBitmap(bmp)
            } else {
                holder.iconView.setImageResource(R.drawable.ic_stat_liveupdate)
                holder.iconView.setColorFilter(Color.WHITE)
            }
        }

        holder.titleView.text = item.title.ifBlank { getString(R.string.app_name) }

        if (item.subText.isNotBlank()) {
            holder.subView.text = item.subText
            holder.subView.visibility = View.VISIBLE
        } else {
            holder.subView.visibility = View.GONE
        }

        if (item.chipText.isNotBlank() && item.chipText != item.title) {
            holder.chipView.text = item.chipText
            holder.chipView.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp * 999f
                setColor(item.accentColor)
            }
            holder.chipView.visibility = View.VISIBLE
        } else {
            holder.chipView.visibility = View.GONE
        }

        if (item.text.isNotBlank()) {
            holder.detailsView.text = item.text
            holder.detailsView.visibility = View.VISIBLE
        } else {
            holder.detailsView.visibility = View.GONE
        }

        if (item.indeterminate || (item.progress >= 0 && item.progressMax > 0)) {
            holder.progressBar.visibility = View.VISIBLE
            holder.progressBar.isIndeterminate = item.indeterminate
            if (!item.indeterminate) {
                holder.progressBar.max = item.progressMax.coerceAtLeast(1)
                holder.progressBar.progress = item.progress.coerceIn(0, holder.progressBar.max)
            }
            holder.progressBar.progressTintList = ColorStateList.valueOf(item.accentColor)
        } else {
            holder.progressBar.visibility = View.GONE
        }
    }

    /**
     * One UI press recoil: scales down linearly in 100ms, releases with One UI default
     * decelerate curve over 350ms, and cross-fades the pressed overlay colour.
     */
    private fun attachRecoilTouch(
        view: View,
        pressScale: Float,
        pressedColor: Int,
        restColor: Int
    ) {
        view.setOnTouchListener { v, event ->
            val bg = v.background as? GradientDrawable
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(pressScale)
                        .scaleY(pressScale)
                        .setDuration(DUR_RECOIL_PRESS_MS)
                        .setInterpolator(LINEAR)
                        .start()
                    bg?.setColor(pressedColor)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(DUR_RECOIL_RELEASE_MS)
                        .setInterpolator(ONEUI_DEFAULT)
                        .start()
                    bg?.setColor(restColor)
                }
            }
            false
        }
    }

    /**
     * Horizontal swipe-to-dismiss matching One UI notification shade physics:
     * - Tracks finger 1:1 with gentle fade & scale down.
     * - Release past threshold (35% width or fling) -> One UI exit + smooth height collapse.
     * - Release before threshold -> snaps back with One UI default decelerate (350ms).
     */
    private fun attachSwipeToDismiss(holder: CardHolder) {
        val card = holder.root
        var downX = 0f
        var downY = 0f
        var dragging = false
        var crossedThreshold = false
        var velocityTracker: VelocityTracker? = null

        card.setOnTouchListener { v, event ->
            if (holder.id in dismissingIds) return@setOnTouchListener true
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    dragging = false
                    crossedThreshold = false
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain().apply { addMovement(event) }
                    v.animate().cancel()
                    v.animate()
                        .scaleX(RECOIL_CARD)
                        .scaleY(RECOIL_CARD)
                        .setDuration(DUR_RECOIL_PRESS_MS)
                        .setInterpolator(LINEAR)
                        .start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    velocityTracker?.addMovement(event)
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!dragging && abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.15f) {
                        dragging = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    if (dragging) {
                        val width = v.width.coerceAtLeast(1).toFloat()
                        val fraction = (abs(dx) / width).coerceIn(0f, 1f)
                        v.translationX = dx
                        v.alpha = 1f - fraction * 0.65f
                        val s = RECOIL_CARD - fraction * 0.06f
                        v.scaleX = s
                        v.scaleY = s
                        val nowCrossed = fraction >= SWIPE_DISMISS_FRACTION
                        if (nowCrossed && !crossedThreshold) {
                            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                        crossedThreshold = nowCrossed
                    }
                    dragging
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val tracker = velocityTracker
                    velocityTracker = null
                    tracker?.addMovement(event)
                    tracker?.computeCurrentVelocity(1000)
                    val vx = tracker?.xVelocity ?: 0f
                    tracker?.recycle()

                    val dx = event.rawX - downX
                    val width = v.width.coerceAtLeast(1).toFloat()
                    val shouldDismiss = dragging &&
                        event.actionMasked == MotionEvent.ACTION_UP &&
                        (abs(dx) >= width * SWIPE_DISMISS_FRACTION || abs(vx) >= dp * SWIPE_FLING_DP_PER_SEC)

                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    if (shouldDismiss) {
                        val dir = if (abs(vx) >= dp * SWIPE_FLING_DP_PER_SEC) {
                            if (vx >= 0f) 1f else -1f
                        } else {
                            if (dx >= 0f) 1f else -1f
                        }
                        animateCardDismiss(holder, direction = dir, startDelayMs = 0L, notifyPhone = true)
                    } else {
                        v.animate().setListener(null).cancel()
                        v.animate()
                            .translationX(0f)
                            .alpha(1f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(DUR_RECOIL_RELEASE_MS)
                            .setInterpolator(ONEUI_DEFAULT)
                            .setListener(null)
                            .start()
                    }
                    dragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun dismissAllAnimated() {
        val activeHolders = cardHolders.values.filter { it.id !in dismissingIds }
        if (activeHolders.isEmpty()) return
        activeHolders.forEachIndexed { index, holder ->
            animateCardDismiss(
                holder = holder,
                direction = 1f,
                startDelayMs = index * STAGGER_MS,
                notifyPhone = true
            )
        }
    }

    /**
     * Two-phase One UI dismissal animation:
     * 1. Horizontal slide out + subtle scale (0.90) + fade out (200ms, ONEUI_EXIT).
     * 2. Smooth height + bottomMargin collapse (250ms, ONEUI_DEFAULT) so sibling cards
     *    slide up into place cleanly without jumping.
     */
    private fun animateCardDismiss(
        holder: CardHolder,
        direction: Float,
        startDelayMs: Long,
        notifyPhone: Boolean
    ) {
        if (!dismissingIds.add(holder.id)) return
        if (notifyPhone) pendingLocalDismissIds.add(holder.id)
        holder.dismissBtn.isEnabled = false

        val visibleCount = cardHolders.keys.count { it !in dismissingIds }
        updateHeaderSubtitle(visibleCount)
        syncDismissAllButton(visibleCount)

        val card = holder.root
        val targetX = direction * (card.width.coerceAtLeast(cardsContainer.width.coerceAtLeast(180)) * 1.1f)
        card.animate().cancel()
        card.animate()
            .translationX(targetX)
            .alpha(0f)
            .scaleX(0.90f)
            .scaleY(0.90f)
            .setStartDelay(startDelayMs)
            .setDuration(DUR_EXIT_MS)
            .setInterpolator(ONEUI_EXIT)
            .setListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    card.animate().setListener(null)
                    if (!cancelled) {
                        collapseAndRemoveCard(holder, notifyPhone)
                    }
                }
            })
            .start()
    }

    private fun collapseAndRemoveCard(holder: CardHolder, notifyPhone: Boolean) {
        val card = holder.root
        if (card.parent == null || isDestroyed) {
            finalizeCardRemoval(holder.id, notifyPhone)
            return
        }
        val initialHeight = card.height
        val lp = card.layoutParams as? ViewGroup.MarginLayoutParams
        val initialBottomMargin = lp?.bottomMargin ?: 0

        if (initialHeight <= 0) {
            cardsContainer.removeView(card)
            finalizeCardRemoval(holder.id, notifyPhone)
            return
        }

        ValueAnimator.ofFloat(1f, 0f).apply {
            duration = DUR_COLLAPSE_MS
            interpolator = ONEUI_DEFAULT
            addUpdateListener { anim ->
                val frac = anim.animatedValue as Float
                val params = card.layoutParams as? ViewGroup.MarginLayoutParams ?: return@addUpdateListener
                params.height = (initialHeight * frac).toInt()
                params.bottomMargin = (initialBottomMargin * frac).toInt()
                card.layoutParams = params
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    cardsContainer.removeView(card)
                    finalizeCardRemoval(holder.id, notifyPhone)
                }
            })
            start()
        }
    }

    private fun finalizeCardRemoval(id: Int, notifyPhone: Boolean) {
        cardHolders.remove(id)
        dismissingIds.remove(id)
        val shouldNotifyPhone = pendingLocalDismissIds.remove(id) || notifyPhone
        if (shouldNotifyPhone) {
            WearLiveUpdateNotifier.dismissFromWatch(applicationContext, id)
        }
        val remaining = cardHolders.keys.count { it !in dismissingIds }
        updateHeaderSubtitle(remaining)
        syncDismissAllButton(remaining)
        if (remaining == 0 && dismissingIds.isEmpty()) {
            showEmptyView(animate = true)
        }
    }

    override fun onDestroy() {
        // Ensure any in-flight user dismissals still propagate if the watch screen closes mid-animation.
        val pending = pendingLocalDismissIds.toList()
        pendingLocalDismissIds.clear()
        pending.forEach { id ->
            WearLiveUpdateNotifier.dismissFromWatch(applicationContext, id)
        }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        // One UI 9 decoded gray scale & surface tokens (references/02-color.md, 04-shape-elevation.md)
        private val COLOR_BG_DARK = Color.parseColor("#010102")
        private val COLOR_CARD_DARK = Color.parseColor("#17171A")
        private val COLOR_BUTTON_BG = Color.parseColor("#2A2A2E")
        private val COLOR_BUTTON_PRESSED_BG = Color.parseColor("#424248")
        private val COLOR_TEXT_SECONDARY = Color.parseColor("#9BA3AF")
        private const val CARD_RADIUS_DP = 26f
        private const val CARD_SPACING_DP = 8f

        // One UI 9 decoded interpolators (references/08-motion.md)
        private val ONEUI_DEFAULT = PathInterpolator(0.22f, 0.25f, 0f, 1f)
        private val ONEUI_EXIT = PathInterpolator(0.4f, 0f, 1f, 1f)
        private val LINEAR = LinearInterpolator()

        // One UI 9 motion durations (ms) & recoil scales
        private const val DUR_RECOIL_PRESS_MS = 100L
        private const val DUR_RECOIL_RELEASE_MS = 350L
        private const val DUR_CARD_ENTER_MS = 220L
        private const val DUR_ENTER_SHORT_MS = 200L
        private const val DUR_EXIT_SHORT_MS = 150L
        private const val DUR_EXIT_MS = 200L
        private const val DUR_COLLAPSE_MS = 250L
        private const val STAGGER_MS = 40L
        private const val RECOIL_BUTTON = 0.96f
        private const val RECOIL_CARD = 0.98f
        private const val SWIPE_DISMISS_FRACTION = 0.35f
        private const val SWIPE_FLING_DP_PER_SEC = 420f
    }
}
