package com.senior.scrollstop.data

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

/** All persisted state: guarded apps, settings, active allowances and today's counters. */
class BlockerStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("scrollstop", Context.MODE_PRIVATE)

    var guardedPackages: Set<String>
        get() = prefs.getStringSet(KEY_GUARDED, emptySet())!!.toSet()
        set(value) = prefs.edit().putStringSet(KEY_GUARDED, value).apply()

    /** Reels/Shorts-style feeds to guard. On by default: they're the main reason to install this. */
    var enabledFeatures: Set<String>
        get() = prefs.getStringSet(KEY_FEATURES, ShortFormFeatures.ALL_KEYS)!!.toSet()
        set(value) = prefs.edit().putStringSet(KEY_FEATURES, value).apply()

    var basePauseSeconds: Int
        get() = prefs.getInt(KEY_PAUSE, DEFAULT_PAUSE_SECONDS)
        set(value) = prefs.edit().putInt(KEY_PAUSE, value).apply()

    var progressivePause: Boolean
        get() = prefs.getBoolean(KEY_PROGRESSIVE, true)
        set(value) = prefs.edit().putBoolean(KEY_PROGRESSIVE, value).apply()

    /** What the pause asks of you: breathe, or answer quiz questions. */
    var pauseMode: PauseMode
        get() = PauseMode.entries.firstOrNull { it.name == prefs.getString(KEY_MODE, null) } ?: PauseMode.BREATHE
        set(value) = prefs.edit().putString(KEY_MODE, value.name).apply()

    var quizTopic: QuizTopic
        get() = QuizTopic.byKey(prefs.getString(KEY_TOPIC, null))
        set(value) = prefs.edit().putString(KEY_TOPIC, value.key).apply()

    /** Premium: cover the Reels/Shorts buttons so the feed can't be opened from the tab bar. */
    var hideFeedTabs: Boolean
        get() = prefs.getBoolean(KEY_HIDE_TABS, false)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_TABS, value).apply()

    /** The user agreed to the Accessibility disclosure (Google Play's prominent disclosure). */
    var accessibilityConsent: Boolean
        get() = prefs.getBoolean(KEY_CONSENT, false)
        set(value) = prefs.edit().putBoolean(KEY_CONSENT, value).apply()

    /** Play build: whether Google Play last reported an active Premium subscription. */
    var playPremium: Boolean
        get() = prefs.getBoolean(KEY_PLAY_PREMIUM, false)
        set(value) = prefs.edit().putBoolean(KEY_PLAY_PREMIUM, value).apply()

    /** The Premium licence key the user entered, if any. Checked by [Premium]. */
    var licenseToken: String?
        get() = prefs.getString(KEY_LICENSE, null)
        set(value) = prefs.edit().putString(KEY_LICENSE, value?.trim()).apply()

    /** Quiz decks the user imported or wrote. */
    val decks = DeckStore(context)

    fun setGuarded(pkg: String, guarded: Boolean) {
        guardedPackages = if (guarded) guardedPackages + pkg else guardedPackages - pkg
    }

    fun setFeatureEnabled(key: String, enabled: Boolean) {
        enabledFeatures = if (enabled) enabledFeatures + key else enabledFeatures - key
    }

    fun allowedUntil(pkg: String): Long = prefs.getLong(KEY_ALLOW + pkg, 0L)

    fun allow(pkg: String, untilMillis: Long) = prefs.edit().putLong(KEY_ALLOW + pkg, untilMillis).apply()

    fun revokeAllowance(pkg: String) = prefs.edit().remove(KEY_ALLOW + pkg).apply()

    /** Records an attempt to open [pkg] and returns today's attempt count including this one. */
    fun recordAttempt(pkg: String): Int = increment(KEY_ATTEMPTS, pkg)

    /** Records that the user chose not to open [pkg]. */
    fun recordResisted(pkg: String): Int = increment(KEY_RESISTED, pkg)

    fun attemptsToday(pkg: String): Int = countToday(KEY_ATTEMPTS, pkg)

    fun todayTotals(): DailyTotals {
        rollOverIfNewDay()
        var attempts = 0
        var resisted = 0
        val perApp = mutableMapOf<String, Int>()
        for ((key, value) in prefs.all) {
            val count = value as? Int ?: continue
            when {
                key.startsWith(KEY_ATTEMPTS) -> {
                    attempts += count
                    perApp[key.removePrefix(KEY_ATTEMPTS)] = count
                }
                key.startsWith(KEY_RESISTED) -> resisted += count
            }
        }
        return DailyTotals(attempts, resisted, perApp)
    }

    private fun increment(prefix: String, pkg: String): Int {
        rollOverIfNewDay()
        val next = prefs.getInt(prefix + pkg, 0) + 1
        prefs.edit().putInt(prefix + pkg, next).apply()
        return next
    }

    private fun countToday(prefix: String, pkg: String): Int {
        rollOverIfNewDay()
        return prefs.getInt(prefix + pkg, 0)
    }

    /** Counters are per day; wipe them the first time we touch them on a new date. */
    private fun rollOverIfNewDay() {
        val today = LocalDate.now().toString()
        if (prefs.getString(KEY_DAY, null) == today) return
        val editor = prefs.edit()
        prefs.all.keys
            .filter { it.startsWith(KEY_ATTEMPTS) || it.startsWith(KEY_RESISTED) }
            .forEach(editor::remove)
        editor.putString(KEY_DAY, today).apply()
    }

    data class DailyTotals(val attempts: Int, val resisted: Int, val attemptsByPackage: Map<String, Int>)

    companion object {
        const val DEFAULT_PAUSE_SECONDS = 6
        private const val KEY_GUARDED = "guarded"
        private const val KEY_FEATURES = "features"
        private const val KEY_MODE = "pause_mode"
        private const val KEY_HIDE_TABS = "hide_feed_tabs"
        private const val KEY_LICENSE = "license"
        private const val KEY_PLAY_PREMIUM = "play_premium"
        private const val KEY_CONSENT = "accessibility_consent"
        private const val KEY_TOPIC = "quiz_topic"
        private const val KEY_PAUSE = "pause_seconds"
        private const val KEY_PROGRESSIVE = "progressive"
        private const val KEY_DAY = "stats_day"
        private const val KEY_ALLOW = "allow|"
        private const val KEY_ATTEMPTS = "attempts|"
        private const val KEY_RESISTED = "resisted|"

        /** Popular time sinks, pre-sorted to the top of the picker. */
        val SUGGESTED_PACKAGES = setOf(
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.google.android.youtube",
            "com.facebook.katana",
            "com.twitter.android",
            "com.reddit.frontpage",
            "com.snapchat.android",
            "com.pinterest",
            "com.linkedin.android",
            "tv.twitch.android.app",
            "com.netflix.mediaclient",
        )
    }
}
