package io.github.toanhp123.finote.ui.common.component.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class MenuPlacementTest {
    private fun place(
        rowTop: Int,
        rowHeight: Int = 200,
        menuHeight: Int = 600,
    ) = placeMenu(rowTop, rowHeight, menuHeight, top = 100, bottom = 2000, gap = 20)

    @Test
    fun `below when it fits`() {
        assertEquals(MenuPlacement(menuTop = 720, rowTop = 500, isAbove = false), place(500))
    }

    @Test
    fun `above when there is no room below`() {
        assertEquals(MenuPlacement(menuTop = 880, rowTop = 1500, isAbove = true), place(1500))
    }

    @Test
    fun `the row moves up when neither fits`() {
        assertEquals(MenuPlacement(menuTop = 800, rowTop = 580, isAbove = false), place(900, menuHeight = 1200))
    }

    @Test
    fun `a menu as tall as the space starts at the top`() {
        assertEquals(MenuPlacement(menuTop = 100, rowTop = -120, isAbove = false), place(900, menuHeight = 1900))
    }

    @Test
    fun `a half-scrolled row is lifted whole`() {
        assertEquals(MenuPlacement(menuTop = 1180, rowTop = 1800, isAbove = true), place(1950))
        assertEquals(MenuPlacement(menuTop = 320, rowTop = 100, isAbove = false), place(0))
    }

    @Test
    fun `a row taller than the space does not crash`() {
        assertEquals(1400, place(500, rowHeight = 2000).menuTop)
    }
}
