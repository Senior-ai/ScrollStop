package com.senior.scrollstop.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import com.senior.scrollstop.billing.PlayStore
import com.senior.scrollstop.data.BlockerStore
import com.senior.scrollstop.data.Box
import com.senior.scrollstop.data.Premium
import com.senior.scrollstop.data.TabCandidate
import com.senior.scrollstop.data.TabFinder
import com.senior.scrollstop.data.EjectAction
import com.senior.scrollstop.data.EjectPlan
import com.senior.scrollstop.data.PauseRules
import com.senior.scrollstop.data.ShortFormFeature
import com.senior.scrollstop.data.ShortFormFeatures
import com.senior.scrollstop.ui.InterceptActivity
import com.senior.scrollstop.ui.PauseOverlay
import com.senior.scrollstop.ui.StatusHud
import com.senior.scrollstop.ui.watchBlocked
import com.senior.scrollstop.ui.TabCover
import com.senior.scrollstop.ui.quizFor

/**
 * Watches which app comes to the foreground. When it is a guarded app without an active
 * allowance, it puts the pause screen on top. When an allowance runs out while the app is
 * still open, it shows the "time's up" screen.
 *
 * Inside Instagram and YouTube it also looks for the Reels/Shorts player and pauses just that
 * feed, so the rest of the app stays usable.
 */
class BlockerAccessibilityService : AccessibilityService() {

    private lateinit var store: BlockerStore
    private lateinit var overlay: PauseOverlay
    private lateinit var tabCover: TabCover
    private lateinit var hud: StatusHud

    /** Premium check, cached per licence key so the signature isn't verified on every event. */
    private var checkedLicense: String? = null
    private var premium = false
    private val handler = Handler(Looper.getMainLooper())

    private var foregroundPackage: String? = null
    private var lastInterceptKey: String? = null
    private var lastInterceptAt = 0L

    /** Last time we inspected the window for a short-form player; content events are frequent. */
    private var lastFeatureScanAt = 0L

    /** Feature the user was allowed into, so its expiry shows "time's up" rather than a fresh pause. */
    private var allowedFeatureInUse: String? = null

    /** Feature we're currently backing the user out of after they chose not to watch. */
    private var ejectingFrom: ShortFormFeature? = null
    private var ejectActions = 0
    private var ejectWaits = 0

    /** After the user declines a feed, ignore it briefly so the exit animation can't re-trigger a pause. */
    private var quietFeatureKey: String? = null
    private var quietUntil = 0L

    private val expiryCheck = Runnable { checkForeground(timesUp = true) }
    private val featureExpiryCheck = Runnable { scanForFeature(force = true) }
    private val ejectStep = Runnable { continueEject() }

    override fun onServiceConnected() {
        store = BlockerStore(this)
        overlay = PauseOverlay(this)
        tabCover = TabCover(this)
        hud = StatusHud(this)
        hud.setShown(store.showStatusHud)
        Diagnostics.update { it.copy(connected = true) }
        Diagnostics.event("Service connected")
        // Play build: pick up renewals, cancellations and expiries.
        PlayStore.refresh(this)
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString() ?: return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindowChanged(pkg)
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> if (pkg == foregroundPackage) scanForFeature(force = false)
        }
    }

    private fun onWindowChanged(pkg: String) {
        if (isOverlayPackage(pkg)) return
        // Coming back from ScrollStop's settings is when this may have been switched.
        hud.setShown(store.showStatusHud)
        if (::overlay.isInitialized && overlay.isShowing) {
            // Our own overlay, or the app underneath redrawing: nothing changed for the user.
            if (pkg == packageName || pkg == overlay.coveredPackage) return
            // They left via Home or Recents with the pause still up; don't leave it floating.
            overlay.hide()
        }
        if (pkg == foregroundPackage) {
            // Same app, new screen (e.g. tapping the Reels tab).
            scanForFeature(force = true)
            return
        }

        foregroundPackage = pkg
        Diagnostics.update { it.copy(foreground = pkg, feedSeen = null, matchedId = null) }
        handler.removeCallbacks(expiryCheck)
        if (pkg != packageName) updateTabCover()
        // Our own pause screen is on top: keep the guarded app as the logical foreground.
        if (pkg == packageName) return
        handler.removeCallbacks(featureExpiryCheck)
        allowedFeatureInUse = null
        // A different app came forward, so reopening the last intercepted app is a fresh attempt.
        if (pkg != lastInterceptKey) lastInterceptKey = null
        checkForeground(timesUp = false)
        scanForFeature(force = true)
    }

    private fun checkForeground(timesUp: Boolean) {
        val pkg = foregroundPackage ?: return
        if (pkg == packageName) return
        val now = System.currentTimeMillis()
        val allowedUntil = store.allowedUntil(pkg)

        if (!PauseRules.shouldIntercept(pkg, store.guardedPackages, allowedUntil, now)) {
            if (pkg in store.guardedPackages) {
                // Allowed for now; come back when the allowance ends.
                handler.postDelayed(expiryCheck, allowedUntil - now + 250)
            }
            return
        }
        intercept(pkg, timesUp)
    }

    private fun scanForFeature(force: Boolean) {
        val pkg = foregroundPackage ?: return
        if (pkg !in ShortFormFeatures.PACKAGES || InterceptActivity.isShowing || overlay.isShowing) return
        val enabled = store.enabledFeatures
        if (enabled.isEmpty()) return
        val elapsed = SystemClock.elapsedRealtime()
        if (!force && elapsed - lastFeatureScanAt < FEATURE_SCAN_INTERVAL_MS) return
        lastFeatureScanAt = elapsed
        updateTabCover()

        val feature = detectFeature(pkg, enabled) ?: return
        if (feature == ejectingFrom) return
        if (feature.key == quietFeatureKey && elapsed < quietUntil) {
            Diagnostics.event("${feature.label} seen during the quiet period after leaving; ignored")
            return
        }

        val now = System.currentTimeMillis()
        val allowedUntil = store.allowedUntil(feature.key)
        if (!PauseRules.shouldIntercept(feature.key, enabled, allowedUntil, now)) {
            allowedFeatureInUse = feature.key
            handler.removeCallbacks(featureExpiryCheck)
            handler.postDelayed(featureExpiryCheck, allowedUntil - now + 250)
            return
        }
        val timesUp = allowedFeatureInUse == feature.key
        allowedFeatureInUse = null
        intercept(feature.key, timesUp)
    }

    /**
     * Premium: keeps a patch over the Reels/Shorts button while that app is in front, and
     * removes it everywhere else. The button moves (keyboard, rotation), so this runs on each scan.
     */
    private fun updateTabCover() {
        val pkg = foregroundPackage
        val feature = ShortFormFeatures.ALL.firstOrNull { it.packageName == pkg }
        if (feature == null || feature.key !in store.enabledFeatures || !store.hideFeedTabs || !hasPremium()) {
            tabCover.hide()
            Diagnostics.update { it.copy(tab = if (feature == null) null else "not hiding (off or no Premium)", coverShowing = false) }
            return
        }
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return
        val box = findFeedTab(root, feature)
        if (box == null) {
            tabCover.hide()
            Diagnostics.update { it.copy(tab = "not found", coverShowing = false) }
            return
        }
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val color = (if (dark) feature.tabBarDark else feature.tabBarLight).toInt()
        tabCover.cover(Rect(box.left, box.top, box.right, box.bottom), color)
        Diagnostics.update { it.copy(tab = "${lastTabMatch} at ${box.left},${box.top} ${box.width}×${box.height}", coverShowing = true) }
    }

    /** How the tab was found last time, for diagnostics. */
    private var lastTabMatch = ""

    private fun findFeedTab(root: AccessibilityNodeInfo, feature: ShortFormFeature): Box? {
        fun candidate(node: AccessibilityNodeInfo, byLabel: Boolean): TabCandidate {
            // Cover the whole button, not just its icon.
            var target: AccessibilityNodeInfo = node
            var parent = node.parent
            while (!target.isClickable && parent != null) {
                target = parent
                parent = parent.parent
            }
            val rect = Rect().also(target::getBoundsInScreen)
            return TabCandidate(Box(rect.left, rect.top, rect.right, rect.bottom), node.isVisibleToUser, byLabel)
        }
        val byId = feature.fullTabViewIds.flatMap { root.findAccessibilityNodeInfosByViewId(it) }.map { candidate(it, false) }
        val byLabel = feature.tabLabels.flatMap { label ->
            root.findAccessibilityNodeInfosByText(label)
                .filter { it.contentDescription?.toString().equals(label, true) || it.text?.toString().equals(label, true) }
                .map { candidate(it, true) }
        }
        val picked = TabFinder.pick(byId + byLabel, resources.displayMetrics.heightPixels)
        lastTabMatch = when {
            picked == null -> ""
            byId.any { it.box == picked } -> "id ${feature.tabViewIds.joinToString("/")}"
            else -> "label “${feature.tabLabels.joinToString("/")}”"
        }
        return picked
    }

    private fun hasPremium(): Boolean {
        val state = "${store.licenseToken}|${store.playPremium}"
        if (state != checkedLicense) {
            checkedLicense = state
            premium = Premium.isUnlocked(store)
        }
        return premium
    }

    private fun detectFeature(pkg: String, enabled: Set<String>): ShortFormFeature? {
        val root = rootInActiveWindow ?: return null
        if (root.packageName?.toString() != pkg) return null
        var matched: String? = null
        val feature = ShortFormFeatures.detect(pkg, enabled) { id ->
            root.findAccessibilityNodeInfosByViewId(id).any { it.isVisibleToUser }.also { if (it) matched = id }
        }
        val seen = Diagnostics.status.feedSeen
        Diagnostics.update { it.copy(feedSeen = feature?.label, matchedId = matched?.substringAfter(":id/")) }
        if (feature != null && seen == null) Diagnostics.event("${feature.label} on screen (${matched?.substringAfter(":id/")})")
        if (feature == null && seen != null) Diagnostics.event("$seen left the screen")
        return feature
    }

    /** Shows the pause screen for an app package or a feature key. */
    private fun intercept(key: String, timesUp: Boolean) {
        // Window events can fire several times while one screen opens; don't stack pause screens.
        val elapsed = SystemClock.elapsedRealtime()
        if (key == lastInterceptKey && elapsed - lastInterceptAt < DEBOUNCE_MS) return
        lastInterceptKey = key
        lastInterceptAt = elapsed

        val attempts = if (timesUp) store.attemptsToday(key) else store.recordAttempt(key)
        val feature = ShortFormFeatures.byKey(key)
        Diagnostics.event("Pause shown for ${feature?.label ?: key}" + if (timesUp) " (time's up)" else " (attempt $attempts today)")
        if (feature != null) {
            showFeaturePause(feature, attempts, timesUp)
        } else {
            startActivity(InterceptActivity.intent(this, key, attempts, timesUp))
        }
    }

    /**
     * Reels/Shorts pause as an overlay, so the app underneath isn't sent to the background
     * (Instagram can drop out of Reels when that happens).
     */
    private fun showFeaturePause(feature: ShortFormFeature, attempts: Int, timesUp: Boolean) {
        overlay.show(
            coveredPackage = feature.packageName,
            label = feature.label,
            attempts = attempts,
            timesUp = timesUp,
            pauseSeconds = PauseRules.pauseSeconds(store.basePauseSeconds, store.progressivePause, attempts),
            onLeave = { declineFeature(feature) },
            onAllow = { minutes -> allowFeature(feature, minutes) },
            quiz = quizFor(store, attempts),
            watchBlocked = watchBlocked(store, feature.key, feature.label, hasPremium()),
        )
        Diagnostics.update { it.copy(pauseShowing = true) }
    }

    private fun declineFeature(feature: ShortFormFeature) {
        if (!overlay.isShowing) return
        store.recordResisted(feature.key)
        overlay.hide()
        Diagnostics.update { it.copy(pauseShowing = false) }
        Diagnostics.event("Said no to ${feature.label}; leaving the feed")
        ejectFrom(feature.key)
    }

    private fun allowFeature(feature: ShortFormFeature, minutes: Int) {
        if (!overlay.isShowing) return
        store.allow(feature.key, System.currentTimeMillis() + minutes * 60_000L)
        store.recordSession(feature.key, minutes)
        overlay.hide()
        Diagnostics.update { it.copy(pauseShowing = false) }
        Diagnostics.event("Watching ${feature.label} for $minutes min")
        // Starts the timer for the "time's up" screen.
        scanForFeature(force = true)
    }

    /**
     * Called when the user declines a feature: get them out of the feed while keeping them in the
     * app where possible. Escalates Back → the app's Home tab → the phone's home screen, checking
     * after each step, so "No" always ends outside the feed (see [EjectPlan]).
     */
    fun ejectFrom(featureKey: String) {
        ejectingFrom = ShortFormFeatures.byKey(featureKey) ?: return
        ejectActions = 0
        ejectWaits = 0
        handler.removeCallbacks(ejectStep)
        handler.postDelayed(ejectStep, EJECT_STEP_MS)
    }

    private fun continueEject() {
        val feature = ejectingFrom ?: return
        val root = rootInActiveWindow
        val inFront = root?.packageName?.toString() == feature.packageName
        val action = EjectPlan.next(
            actionsTaken = ejectActions,
            waits = ejectWaits,
            appInFront = inFront,
            feedOnScreen = inFront && detectFeature(feature.packageName, setOf(feature.key)) != null,
            hasHomeTab = feature.homeTabViewIds.isNotEmpty(),
        )
        if (action != EjectAction.Wait) Diagnostics.event("Leaving ${feature.label}: ${action.name}")
        when (action) {
            EjectAction.Wait -> ejectWaits++
            EjectAction.Back -> performGlobalAction(GLOBAL_ACTION_BACK)
            EjectAction.TapHomeTab -> if (root == null || !tapHomeTab(root, feature)) performGlobalAction(GLOBAL_ACTION_HOME)
            EjectAction.GoHome -> performGlobalAction(GLOBAL_ACTION_HOME)
            EjectAction.Done -> {
                ejectingFrom = null
                quietFeatureKey = feature.key
                quietUntil = SystemClock.elapsedRealtime() + QUIET_AFTER_EJECT_MS
                return
            }
        }
        if (action != EjectAction.Wait) ejectActions++
        handler.postDelayed(ejectStep, EJECT_STEP_MS)
    }

    /** Taps the app's own Home tab, found by view ID. Returns false if it isn't on screen. */
    private fun tapHomeTab(root: AccessibilityNodeInfo, feature: ShortFormFeature): Boolean {
        val tab = feature.fullHomeTabViewIds
            .flatMap { root.findAccessibilityNodeInfosByViewId(it) }
            .firstOrNull { it.isVisibleToUser } ?: return false
        var node: AccessibilityNodeInfo? = tab
        while (node != null && !node.isClickable) node = node.parent
        return node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    /** System UI and keyboards fire window events on top of apps without the app actually changing. */
    private fun isOverlayPackage(pkg: String): Boolean {
        if (pkg == "com.android.systemui" || pkg == "android") return true
        val imm = getSystemService(InputMethodManager::class.java)
        return imm.enabledInputMethodList.any { it.packageName == pkg }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (::overlay.isInitialized) overlay.hide()
        if (::tabCover.isInitialized) tabCover.hide()
        if (::hud.isInitialized) hud.hide()
        Diagnostics.update { Diagnostics.Status() }
        Diagnostics.event("Service stopped")
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        private const val DEBOUNCE_MS = 1_500L
        private const val FEATURE_SCAN_INTERVAL_MS = 400L
        private const val EJECT_STEP_MS = 450L
        private const val QUIET_AFTER_EJECT_MS = 2_500L

        /** The running service, so the pause screen can ask it to back out of a feed. */
        var instance: BlockerAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            val expected = ComponentName(context, BlockerAccessibilityService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == expected }
        }

        fun settingsIntent(): Intent =
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
