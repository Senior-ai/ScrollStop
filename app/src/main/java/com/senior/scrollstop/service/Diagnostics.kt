package com.senior.scrollstop.service

import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * What the accessibility service currently sees and its recent decisions, so detection can be
 * checked on a real phone. Kept in memory only, never written to disk or sent anywhere. Holds app
 * package names, view IDs and ScrollStop's own actions: no screen text or content.
 */
object Diagnostics {

    data class Status(
        val connected: Boolean = false,
        val foreground: String? = null,
        /** Reels/Shorts feature seen on screen, and the view ID that matched. */
        val feedSeen: String? = null,
        val matchedId: String? = null,
        /** How the Reels/Shorts tab button was found ("id clips_tab", "label Shorts") or why not. */
        val tab: String? = null,
        val coverShowing: Boolean = false,
        val pauseShowing: Boolean = false,
    )

    private const val MAX_EVENTS = 80
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss")
    private val events = ArrayDeque<String>()
    private val listeners = mutableSetOf<() -> Unit>()

    @Volatile
    var status = Status()
        private set

    fun update(change: (Status) -> Status) {
        val next = change(status)
        if (next == status) return
        status = next
        notifyListeners()
    }

    fun event(message: String) {
        synchronized(events) {
            events.addLast("${LocalTime.now().format(clock)}  $message")
            while (events.size > MAX_EVENTS) events.removeFirst()
        }
        notifyListeners()
    }

    fun events(): List<String> = synchronized(events) { events.toList() }

    fun addListener(listener: () -> Unit) = synchronized(listeners) { listeners += listener }

    fun removeListener(listener: () -> Unit) = synchronized(listeners) { listeners -= listener }

    private fun notifyListeners() = synchronized(listeners) { listeners.toList() }.forEach { it() }

    /** One line per field, for the on-screen strip and the shared report. */
    fun describe(s: Status = status): List<String> = listOf(
        "Service: " + if (s.connected) "connected" else "not running",
        "App in front: ${s.foreground ?: "-"}",
        "Reels/Shorts: " + (s.feedSeen?.let { "$it (${s.matchedId})" } ?: "not on screen"),
        "Tab button: ${s.tab ?: "-"}" + if (s.coverShowing) " · covered" else "",
        "Pause showing: " + if (s.pauseShowing) "yes" else "no",
    )
}
