package com.senior.scrollstop.data

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * A Premium "strict hours" window: while it's on, the pause doesn't offer "watch for…" at all.
 * Minutes are counted from midnight; a window may run past midnight (e.g. 23:00–07:00), in which
 * case [days] are the days it starts on.
 */
data class StrictHours(val startMinute: Int, val endMinute: Int, val days: Set<DayOfWeek>) {

    val start: LocalTime get() = LocalTime.of(startMinute / 60, startMinute % 60)
    val end: LocalTime get() = LocalTime.of(endMinute / 60, endMinute % 60)

    private val overnight get() = endMinute <= startMinute

    fun covers(at: LocalDateTime): Boolean {
        val minute = at.hour * 60 + at.minute
        val day = at.dayOfWeek
        return if (!overnight) {
            day in days && minute in startMinute until endMinute
        } else {
            (day in days && minute >= startMinute) || (day.minus(1) in days && minute < endMinute)
        }
    }

    /** Stored as "start,end,daysBitmask" (Monday = bit 0). */
    fun encode(): String = "$startMinute,$endMinute,${days.sumOf { 1 shl (it.value - 1) }}"

    companion object {
        val WEEKDAYS = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
        val EVERY_DAY = DayOfWeek.entries.toSet()

        fun decode(text: String): StrictHours? = runCatching {
            val (start, end, mask) = text.split(',').map(String::toInt)
            require(start in 0 until 1440 && end in 0 until 1440)
            StrictHours(start, end, DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet())
        }.getOrNull()
    }
}

/** Whether the pause may offer "watch for…" right now. */
sealed interface WatchDecision {
    data object Allowed : WatchDecision
    data class StrictHoursOn(val until: LocalTime) : WatchDecision
    data class LimitReached(val limit: Int) : WatchDecision
}

/** Premium rules for watching. Pure logic so it can be unit tested. */
object WatchRules {

    /** Choices for the daily limit; 0 means no limit. */
    val DAILY_LIMIT_CHOICES = listOf(0, 1, 2, 3, 5)

    /**
     * Strict hours win over the daily limit. Without Premium, everything is allowed.
     * [sessionsToday] counts the times today the user already chose to watch this feed or app.
     */
    fun decide(
        premium: Boolean,
        now: LocalDateTime,
        strictHours: List<StrictHours>,
        dailyLimit: Int,
        sessionsToday: Int,
    ): WatchDecision {
        if (!premium) return WatchDecision.Allowed
        strictHours.firstOrNull { it.covers(now) }?.let { return WatchDecision.StrictHoursOn(it.end) }
        if (dailyLimit > 0 && sessionsToday >= dailyLimit) return WatchDecision.LimitReached(dailyLimit)
        return WatchDecision.Allowed
    }
}
