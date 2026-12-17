package com.devwithzachary.completelinuxinstaller.ui.screens.desktop

import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopCornerBuffer
import org.junit.Assert.assertEquals
import org.junit.Test

class DesktopCornerBufferLayoutTest {

    @Test
    fun offMode_returnsZeroInsetsRegardlessOfCornersOrCutouts() {
        val insets = computeDesktopCornerBufferPx(
            mode = DesktopCornerBuffer.OFF,
            isFullscreen = true,
            isQuickKeysVisible = false,
            density = 3f,
            topLeftRadiusPx = 90,
            topRightRadiusPx = 90,
            bottomLeftRadiusPx = 90,
            bottomRightRadiusPx = 90,
            cutoutTopPx = 100
        )

        assertEquals(DesktopCanvasInsetsPx(0, 0, 0, 0), insets)
    }

    @Test
    fun autoMode_onFlatScreen_returnsZeroInsets() {
        val insets = computeDesktopCornerBufferPx(
            mode = DesktopCornerBuffer.AUTO,
            isFullscreen = true,
            isQuickKeysVisible = false,
            density = 3f
        )

        assertEquals(DesktopCanvasInsetsPx(0, 0, 0, 0), insets)
    }

    @Test
    fun autoMode_inFullscreen_usesGentleTopAndBottomCornerPaddingWithoutWastingSides() {
        val withoutQuickKeys = computeDesktopCornerBufferPx(
            mode = DesktopCornerBuffer.AUTO,
            isFullscreen = true,
            isQuickKeysVisible = false,
            density = 3f,
            topLeftRadiusPx = 100,
            topRightRadiusPx = 100,
            bottomLeftRadiusPx = 80,
            bottomRightRadiusPx = 80,
            cutoutTopPx = 80
        )

        assertEquals(0, withoutQuickKeys.left)
        assertEquals(25, withoutQuickKeys.top)
        assertEquals(0, withoutQuickKeys.right)
        assertEquals(20, withoutQuickKeys.bottom)

        val withQuickKeys = computeDesktopCornerBufferPx(
            mode = DesktopCornerBuffer.AUTO,
            isFullscreen = true,
            isQuickKeysVisible = true,
            density = 3f,
            topLeftRadiusPx = 100,
            topRightRadiusPx = 100,
            bottomLeftRadiusPx = 80,
            bottomRightRadiusPx = 80,
            cutoutTopPx = 80
        )

        assertEquals(0, withQuickKeys.bottom)
        assertEquals(25, withQuickKeys.top)
    }

    @Test
    fun autoMode_inLandscape_respectsSideCutoutsOnly() {
        val insets = computeDesktopCornerBufferPx(
            mode = DesktopCornerBuffer.AUTO,
            isFullscreen = true,
            isQuickKeysVisible = false,
            density = 3f,
            cutoutLeftPx = 70,
            cutoutRightPx = 0
        )

        assertEquals(70, insets.left)
        assertEquals(0, insets.right)
    }

    @Test
    fun autoMode_nonFullscreen_clearsTopAndBottom() {
        val insets = computeDesktopCornerBufferPx(
            mode = DesktopCornerBuffer.AUTO,
            isFullscreen = false,
            isQuickKeysVisible = false,
            density = 3f,
            topLeftRadiusPx = 100,
            topRightRadiusPx = 100,
            cutoutTopPx = 80
        )

        assertEquals(0, insets.top)
        assertEquals(0, insets.left)
        assertEquals(0, insets.right)
        assertEquals(0, insets.bottom)
    }

    @Test
    fun fixedPresets_applyExactScaledDpWithoutSideWasteOrCutoutOverride() {
        val medium = computeDesktopCornerBufferPx(
            mode = DesktopCornerBuffer.MEDIUM,
            isFullscreen = true,
            isQuickKeysVisible = false,
            density = 2.5f,
            cutoutTopPx = 120
        )

        assertEquals(0, medium.left)
        assertEquals(40, medium.top)
        assertEquals(0, medium.right)
        assertEquals(40, medium.bottom)

        val small = computeDesktopCornerBufferPx(
            mode = DesktopCornerBuffer.SMALL,
            isFullscreen = true,
            isQuickKeysVisible = true,
            density = 2f,
            cutoutTopPx = 100
        )

        assertEquals(0, small.left)
        assertEquals(16, small.top)
        assertEquals(0, small.right)
        assertEquals(0, small.bottom)
    }
}
