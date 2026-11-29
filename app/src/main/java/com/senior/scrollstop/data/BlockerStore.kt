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

    /** Records that the user chose to watch [key] for [minutes]. */
    fun recordSession(key: String, minutes: Int) {
        increment(KEY_SESSIONS, key)
        increment(KEY_MINUTES, key, by = minutes)
    }

    /** Times today the user chose to watch [key]; what the daily limit counts. */
    fun sessionsToday(key: String): Int = countToday(KEY_SESSIONS, key)

    /** Premium: watch sessions allowed per feed or app per day; 0 = no limit. */
    var dailyLimit: Int
        get() = prefs.getInt(KEY_DAILY_LIMIT, 0)
        set(value) = prefs.edit().putInt(KEY_DAILY_LIMIT, value).apply()

    /** Premium: windows when watching isn't offered at all. */
    var strictHours: List<StrictHours>
        get() = prefs.getString(KEY_STRICT, "").orEmpty().split(';').mapNotNull(StrictHours::decode)
        set(value) = prefs.edit().putString(KEY_STRICT, value.joinToString(";") { it.encode() }).apply()

    /** Diagnostics: show the live status strip on top of other apps. */
    var showStatusHud: Boolean
        get() = prefs.getBoolean(KEY_HUD, false)
        set(value) = prefs.edit().putBoolean(KEY_HUD, value).apply()

    /** Today so far, in the same shape as [history]. */
    fun today(): DayStats {
        rollOverIfNewDay()
        return DayStats(LocalDate.now(), sum(KEY_ATTEMPTS), sum(KEY_RESISTED), sum(KEY_MINUTES))
    }

    /** The last [days] days including today, oldest first; days without data count as zero. */
    fun recentDays(days: Int = 7): List<DayStats> {
        val today = today()
        val saved = history().associateBy { it.date }
        return (days - 1 downTo 1).map { back ->
            val date = today.date.minusDays(back.toLong())
            saved[date] ?: DayStats(date, 0, 0, 0)
        } + today
    }

    private fun history(): List<DayStats> =
        prefs.getString(KEY_HISTORY, "").orEmpty().lines().mapNotNull(DayStats::decode)

    private fun sum(prefix: String): Int =
        prefs.all.entries.filter { it.key.startsWith(prefix) }.sumOf { it.value as? Int ?: 0 }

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

    private fun increment(prefix: String, pkg: String, by: Int = 1): Int {
        rollOverIfNewDay()
        val next = prefs.getInt(prefix + pkg, 0) + by
        prefs.edit().putInt(prefix + pkg, next).apply()
        return next
    }

    private fun countToday(prefix: String, pkg: String): Int {
        rollOverIfNewDay()
        return prefs.getInt(prefix + pkg, 0)
    }

    /**
     * Counters are per day. The first time we touch them on a new date, the finished day is
     * added to the history (kept [HISTORY_DAYS] days) and the counters start again from zero.
     */
    private fun rollOverIfNewDay() {
        val today = LocalDate.now()
        val last = prefs.getString(KEY_DAY, null)
        if (last == today.toString()) return
        val editor = prefs.edit()
        val lastDate = last?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (lastDate != null) {
            val finished = DayStats(lastDate, sum(KEY_ATTEMPTS), sum(KEY_RESISTED), sum(KEY_MINUTES))
            val kept = (history().filter { it.date != lastDate } + finished)
                .filter { it.date.isAfter(today.minusDays(HISTORY_DAYS.toLong())) }
                .sortedBy { it.date }
            editor.putString(KEY_HISTORY, kept.joinToString("\n") { it.encode() })
        }
        prefs.all.keys
            .filter { key -> DAILY_PREFIXES.any { key.startsWith(it) } }
            .forEach(editor::remove)
        editor.putString(KEY_DAY, today.toString()).apply()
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
        private const val KEY_SESSIONS = "sessions|"
        private const val KEY_MINUTES = "minutes|"
        private val DAILY_PREFIXES = listOf(KEY_ATTEMPTS, KEY_RESISTED, KEY_SESSIONS, KEY_MINUTES)
        private const val KEY_HISTORY = "history"
        private const val KEY_DAILY_LIMIT = "daily_limit"
        private const val KEY_STRICT = "strict_hours"
        private const val KEY_HUD = "status_hud"
        const val HISTORY_DAYS = 60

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

/** One day's numbers: pauses shown, times the user said no, and minutes they chose to watch. */
data class DayStats(val date: LocalDate, val pauses: Int, val saidNo: Int, val minutesWatched: Int) {
    fun encode() = "$date,$pauses,$saidNo,$minutesWatched"

    companion object {
        fun decode(line: String): DayStats? = runCatching {
            val (date, pauses, no, minutes) = line.split(',')
            DayStats(LocalDate.parse(date), pauses.toInt(), no.toInt(), minutes.toInt())
        }.getOrNull()
    }
}

