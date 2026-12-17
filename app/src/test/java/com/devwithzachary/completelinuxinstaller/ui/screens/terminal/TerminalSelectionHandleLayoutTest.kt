package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalSelectionHandleLayoutTest {

    @Test
    fun startHandleInMiddle_isUnclampedAndLeansLeft() {
        val layout = computeSelectionHandleLayout(
            anchorX = 300f,
            anchorY = 200f,
            isStart = true,
            handleSizePx = 100f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f
        )

        assertEquals(225f, layout.offsetX, 0.01f)
        assertEquals(200f, layout.offsetY, 0.01f)
        assertTrue(layout.leanLeft)
    }

    @Test
    fun startHandleAtLeftEdge_clampsInsideViewportAndFlipsInward() {
        val layout = computeSelectionHandleLayout(
            anchorX = 0f,
            anchorY = 200f,
            isStart = true,
            handleSizePx = 100f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f
        )

        assertEquals(0f, layout.offsetX, 0.01f)
        assertEquals(200f, layout.offsetY, 0.01f)
        assertFalse(layout.leanLeft)
    }

    @Test
    fun endHandleInMiddle_isUnclampedAndLeansRight() {
        val layout = computeSelectionHandleLayout(
            anchorX = 400f,
            anchorY = 200f,
            isStart = false,
            handleSizePx = 100f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f
        )

        assertEquals(375f, layout.offsetX, 0.01f)
        assertEquals(200f, layout.offsetY, 0.01f)
        assertFalse(layout.leanLeft)
    }

    @Test
    fun endHandleAtRightEdge_clampsInsideViewportAndFlipsInward() {
        val layout = computeSelectionHandleLayout(
            anchorX = 1000f,
            anchorY = 200f,
            isStart = false,
            handleSizePx = 100f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f
        )

        assertEquals(900f, layout.offsetX, 0.01f)
        assertEquals(200f, layout.offsetY, 0.01f)
        assertTrue(layout.leanLeft)
    }

    @Test
    fun handleAtBottomEdge_clampsInsideViewport() {
        val layout = computeSelectionHandleLayout(
            anchorX = 500f,
            anchorY = 2000f,
            isStart = false,
            handleSizePx = 100f,
            viewportWidthPx = 1000f,
            viewportHeightPx = 2000f
        )

        assertEquals(1900f, layout.offsetY, 0.01f)
    }

    @Test
    fun tinyViewportSmallerThanHandle_clampsToZeroSafely() {
        val layout = computeSelectionHandleLayout(
            anchorX = 20f,
            anchorY = 20f,
            isStart = true,
            handleSizePx = 100f,
            viewportWidthPx = 60f,
            viewportHeightPx = 60f
        )

        assertEquals(0f, layout.offsetX, 0.01f)
        assertEquals(0f, layout.offsetY, 0.01f)
    }
}
