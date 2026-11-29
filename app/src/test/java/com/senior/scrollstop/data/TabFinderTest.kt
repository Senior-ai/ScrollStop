package com.senior.scrollstop.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabFinderTest {

    private val screen = 2400
    private val tab = Box(400, 2250, 600, 2380)

    @Test
    fun idMatchWins() {
        val byId = TabCandidate(tab, visible = true, matchedByLabel = false)
        val byLabel = TabCandidate(Box(0, 2260, 100, 2380), visible = true, matchedByLabel = true)
        assertEquals(tab, TabFinder.pick(listOf(byLabel, byId), screen))
    }

    @Test
    fun labelMatchMustBeInTheTabBar() {
        val videoTitle = TabCandidate(Box(0, 900, 1000, 1000), visible = true, matchedByLabel = true)
        assertNull(TabFinder.pick(listOf(videoTitle), screen))
        val button = TabCandidate(tab, visible = true, matchedByLabel = true)
        assertEquals(tab, TabFinder.pick(listOf(videoTitle, button), screen))
    }

    @Test
    fun hiddenOrEmptyNodesAreIgnored() {
        assertNull(TabFinder.pick(listOf(TabCandidate(tab, visible = false, matchedByLabel = false)), screen))
        assertNull(TabFinder.pick(listOf(TabCandidate(Box(5, 5, 5, 5), visible = true, matchedByLabel = false)), screen))
    }

    @Test
    fun tallThingsNearTheBottomAreNotTabs() {
        val panel = TabCandidate(Box(0, 1900, 1080, 2400), visible = true, matchedByLabel = true)
        assertNull(TabFinder.pick(listOf(panel), screen))
    }
}
