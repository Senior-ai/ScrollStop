package com.senior.scrollstop.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.senior.scrollstop.data.BlockerStore
import com.senior.scrollstop.data.MyCard
import com.senior.scrollstop.data.StrictHours
import java.io.File
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Premium section, unlocked and with a week of history, for review. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-night-xxhdpi")
class PremiumScreenshotTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun premiumSectionDark() {
        val store = BlockerStore(context)
        store.playPremium = true
        store.hideFeedTabs = true
        store.dailyLimit = 3
        store.strictHours = listOf(StrictHours(23 * 60, 7 * 60, StrictHours.EVERY_DAY), StrictHours(9 * 60, 17 * 60, StrictHours.WEEKDAYS))
        // A week of history: oldest day first, as the store archives finished days.
        val prefs = context.getSharedPreferences("scrollstop", Context.MODE_PRIVATE)
        val history = listOf(6 to Triple(9, 4, 20), 5 to Triple(12, 7, 25), 4 to Triple(7, 5, 10), 3 to Triple(10, 8, 6), 2 to Triple(6, 5, 5), 1 to Triple(5, 4, 3))
            .joinToString("\n") { (back, t) -> "${LocalDate.now().minusDays(back.toLong())},${t.first},${t.second},${t.third}" }
        prefs.edit().putString("history", history).putString("stats_day", LocalDate.now().toString())
            .putInt("attempts|feature:instagram_reels", 4).putInt("resisted|feature:instagram_reels", 4).commit()
        store.decks.add("unused", listOf(MyCard("q", "a")))

        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use { scenario ->
            // The main screen is a lazy list: ask it to scroll until the chart is composed.
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("This week"))
            compose.waitForIdle()
            scenario.onActivity { activity ->
                val view = activity.window.decorView
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                File("build/screenshots/premium-dark.png").apply { parentFile?.mkdirs() }
                    .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
