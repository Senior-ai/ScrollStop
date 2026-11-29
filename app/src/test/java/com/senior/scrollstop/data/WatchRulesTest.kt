package com.senior.scrollstop.data

import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SATURDAY
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchRulesTest {

    // 2026-11-30 is a Monday.
    private fun at(day: Int, hour: Int, minute: Int = 0) = LocalDateTime.of(2026, 11, day, hour, minute)

    private val workHours = StrictHours(9 * 60, 17 * 60, StrictHours.WEEKDAYS)
    private val nights = StrictHours(23 * 60, 7 * 60, StrictHours.EVERY_DAY)

    @Test
    fun daytimeWindowCoversOnlyItsDaysAndHours() {
        assertTrue(workHours.covers(at(30, 9)))
        assertTrue(workHours.covers(at(30, 16, 59)))
        assertFalse(workHours.covers(at(30, 17)))
        assertFalse(workHours.covers(at(30, 8, 59)))
        assertFalse(workHours.covers(LocalDateTime.of(2026, 11, 28, 12, 0))) // Saturday
    }

    @Test
    fun overnightWindowSpansMidnight() {
        assertTrue(nights.covers(at(30, 23, 30)))
        assertTrue(nights.covers(at(30, 2)))
        assertTrue(nights.covers(at(30, 6, 59)))
        assertFalse(nights.covers(at(30, 7)))
        assertFalse(nights.covers(at(30, 22, 59)))
    }

    @Test
    fun overnightWindowBelongsToTheDayItStarts() {
        val fridayNight = StrictHours(23 * 60, 7 * 60, setOf(FRIDAY))
        assertTrue(fridayNight.covers(LocalDateTime.of(2026, 12, 4, 23, 30))) // Friday
        assertTrue(fridayNight.covers(LocalDateTime.of(2026, 12, 5, 3, 0)))  // Saturday morning
        assertFalse(fridayNight.covers(LocalDateTime.of(2026, 12, 5, 23, 30))) // Saturday night
    }

    @Test
    fun encodesAndDecodes() {
        val window = StrictHours(22 * 60 + 30, 6 * 60, setOf(MONDAY, SATURDAY))
        assertEquals(window, StrictHours.decode(window.encode()))
        assertNull(StrictHours.decode("garbage"))
        assertNull(StrictHours.decode("2000,10,1"))
    }

    @Test
    fun withoutPremiumEverythingIsAllowed() {
        assertEquals(WatchDecision.Allowed, WatchRules.decide(false, at(30, 2), listOf(nights), dailyLimit = 1, sessionsToday = 9))
    }

    @Test
    fun strictHoursWinOverTheLimit() {
        assertEquals(
            WatchDecision.StrictHoursOn(LocalTime.of(7, 0)),
            WatchRules.decide(true, at(30, 2), listOf(nights), dailyLimit = 3, sessionsToday = 9),
        )
    }

    @Test
    fun dailyLimitStopsWatchingOnceUsedUp() {
        assertEquals(WatchDecision.Allowed, WatchRules.decide(true, at(30, 12), emptyList(), dailyLimit = 3, sessionsToday = 2))
        assertEquals(WatchDecision.LimitReached(3), WatchRules.decide(true, at(30, 12), emptyList(), dailyLimit = 3, sessionsToday = 3))
        assertEquals(WatchDecision.Allowed, WatchRules.decide(true, at(30, 12), emptyList(), dailyLimit = 0, sessionsToday = 99))
    }
}
