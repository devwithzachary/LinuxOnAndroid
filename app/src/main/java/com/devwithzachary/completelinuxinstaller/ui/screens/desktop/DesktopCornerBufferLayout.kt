package com.devwithzachary.completelinuxinstaller.ui.screens.desktop

import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopCornerBuffer
import kotlin.math.ceil
import kotlin.math.round

internal data class DesktopCanvasInsetsPx(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0
)

internal fun computeDesktopCornerBufferPx(
    mode: DesktopCornerBuffer,
    isFullscreen: Boolean,
    isQuickKeysVisible: Boolean,
    density: Float,
    topLeftRadiusPx: Int = 0,
    topRightRadiusPx: Int = 0,
    bottomLeftRadiusPx: Int = 0,
    bottomRightRadiusPx: Int = 0,
    cutoutLeftPx: Int = 0,
    cutoutTopPx: Int = 0,
    cutoutRightPx: Int = 0,
    cutoutBottomPx: Int = 0
): DesktopCanvasInsetsPx {
    if (mode == DesktopCornerBuffer.OFF) {
        return DesktopCanvasInsetsPx(0, 0, 0, 0)
    }

    if (mode != DesktopCornerBuffer.AUTO) {
        val px = round(mode.fixedDp * density).toInt().coerceAtLeast(0)
        return DesktopCanvasInsetsPx(
            left = 0,
            top = px,
            right = 0,
            bottom = if (isFullscreen && !isQuickKeysVisible) px else 0
        )
    }

    fun cornerInset(radiusPx: Int): Int =
        if (radiusPx <= 0) 0 else ceil(radiusPx * 0.25f).toInt()

    val topCorner = cornerInset(maxOf(topLeftRadiusPx, topRightRadiusPx))
    val bottomCorner = cornerInset(maxOf(bottomLeftRadiusPx, bottomRightRadiusPx))

    return DesktopCanvasInsetsPx(
        left = cutoutLeftPx,
        top = if (isFullscreen) topCorner else 0,
        right = cutoutRightPx,
        bottom = if (isFullscreen && !isQuickKeysVisible) bottomCorner else 0
    )
}
