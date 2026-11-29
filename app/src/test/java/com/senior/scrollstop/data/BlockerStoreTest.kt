package com.senior.scrollstop.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BlockerStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = BlockerStore(context)

    @Test
    fun quizSettingsDefaultToBreathingAndMaths() {
        assertEquals(PauseMode.BREATHE, store.pauseMode)
        assertEquals(QuizTopic.MATH, store.quizTopic)
    }

    @Test
    fun quizSettingsAreSaved() {
        store.pauseMode = PauseMode.QUIZ
        store.quizTopic = QuizTopic.CAPITALS
        assertEquals(PauseMode.QUIZ, store.pauseMode)
        assertEquals(QuizTopic.CAPITALS, store.quizTopic)
    }

    @Test
    fun importedDeckIsSavedAndBecomesTheQuizDeck() {
        val spanish = store.decks.add("Spanish", listOf(MyCard("hola", "hello"), MyCard("perro", "dog")))
        store.decks.add("Pharmacology", listOf(MyCard("Aspirin class", "NSAID")))
        val reopened = BlockerStore(context).decks
        assertEquals(listOf("Spanish", "Pharmacology"), reopened.decks.map { it.name })
        assertEquals("Pharmacology", reopened.selectedDeck?.name)

        reopened.selectedDeckId = spanish.id
        assertEquals(spanish.cards, reopened.selectedDeck?.cards)
    }

    @Test
    fun deletingTheQuizDeckFallsBackToAnother() {
        val first = store.decks.add("A", listOf(MyCard("q", "a")))
        val second = store.decks.add("B", listOf(MyCard("q", "b")))
        store.decks.delete(second.id)
        assertEquals(first.id, store.decks.selectedDeck?.id)
        store.decks.delete(first.id)
        assertNull(store.decks.selectedDeck)
    }

    @Test
    fun addingACardWithNoDecksCreatesMyCards() {
        store.decks.addCard(MyCard("hola", "hello"))
        assertEquals("My cards", store.decks.selectedDeck?.name)
        store.decks.addCard(MyCard("adiós", "goodbye"))
        assertEquals(2, store.decks.selectedDeck?.cards?.size)
    }

    @Test
    fun cardsFromVersion17MoveIntoADeck() {
        context.getSharedPreferences("scrollstop", Context.MODE_PRIVATE).edit()
            .putString("my_cards", "hola\thello\nperro\tdog").commit()
        val deck = BlockerStore(context).decks.selectedDeck
        assertEquals("My cards", deck?.name)
        assertEquals(listOf(MyCard("hola", "hello"), MyCard("perro", "dog")), deck?.cards)
    }

    @Test
    fun sessionsCountTowardTheDailyLimitAndMinutesAddUp() {
        store.recordSession("feature:instagram_reels", 5)
        store.recordSession("feature:instagram_reels", 1)
        assertEquals(2, store.sessionsToday("feature:instagram_reels"))
        assertEquals(0, store.sessionsToday("feature:youtube_shorts"))
        assertEquals(6, store.today().minutesWatched)
    }

    @Test
    fun finishedDaysMoveIntoHistoryAndCountersRestart() {
        val yesterday = java.time.LocalDate.now().minusDays(1)
        context.getSharedPreferences("scrollstop", Context.MODE_PRIVATE).edit()
            .putString("stats_day", yesterday.toString())
            .putInt("attempts|a", 5).putInt("resisted|a", 3).putInt("minutes|a", 15).putInt("sessions|a", 2)
            .commit()
        val week = store.recentDays(7)
        assertEquals(7, week.size)
        assertEquals(DayStats(yesterday, 5, 3, 15), week[5])
        assertEquals(DayStats(java.time.LocalDate.now(), 0, 0, 0), week[6])
        assertEquals(0, store.sessionsToday("a"))
    }

    @Test
    fun limitAndStrictHoursAreSaved() {
        val nights = StrictHours(23 * 60, 7 * 60, StrictHours.EVERY_DAY)
        store.dailyLimit = 3
        store.strictHours = listOf(nights, StrictHours(9 * 60, 17 * 60, StrictHours.WEEKDAYS))
        val reopened = BlockerStore(context)
        assertEquals(3, reopened.dailyLimit)
        assertEquals(listOf(nights, StrictHours(9 * 60, 17 * 60, StrictHours.WEEKDAYS)), reopened.strictHours)
    }
}
