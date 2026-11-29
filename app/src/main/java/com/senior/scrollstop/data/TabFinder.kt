package com.senior.scrollstop.data

/** A screen rectangle, in pixels. Plain Kotlin so the choice below can be unit tested. */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = right - left
    val height get() = bottom - top
}

/** Something on screen that might be the Reels/Shorts button. */
data class TabCandidate(val box: Box, val visible: Boolean, val matchedByLabel: Boolean)

object TabFinder {

    /** A label match only counts in the bottom part of the screen, where the tab bar is. */
    const val TAB_BAR_ZONE = 0.75

    /**
     * Picks the button to cover: an ID match anywhere on screen, otherwise a label match that
     * sits in the bottom tab bar (so a video titled "Shorts" in the feed is never covered).
     * Returns null when there's nothing sensible to cover.
     */
    fun pick(candidates: List<TabCandidate>, screenHeight: Int): Box? {
        val usable = candidates.filter { it.visible && it.box.width > 0 && it.box.height > 0 }
        usable.firstOrNull { !it.matchedByLabel }?.let { return it.box }
        return usable
            .filter { it.matchedByLabel && it.box.top >= screenHeight * TAB_BAR_ZONE }
            // Tab buttons are small; anything taller than a fifth of the screen isn't one.
            .filter { it.box.height < screenHeight / 5 }
            .maxByOrNull { it.box.top }
            ?.box
    }
}
