package com.devwithzachary.completelinuxinstaller.ui.screens.desktop

import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopTouchMode
import kotlin.math.abs
import kotlin.math.hypot

interface X11PointerSink {
    fun sendPointerMove(x: Float, y: Float, relative: Boolean)
    fun sendPointerButton(x: Float, y: Float, button: Int, down: Boolean, relative: Boolean)
    fun sendScroll(dx: Float, dy: Float)
    fun performRightClickHaptic() {}
}

/**
 * Pure-Kotlin pointer state machine for Native X11 sessions.
 * Handles physical mouse button diffing + 120f-normalized wheel scrolling,
 * deferred two-finger tap right-click vs two-finger scroll, and trackpad double-tap drag.
 */
class NativeX11PointerController(
    private val sink: X11PointerSink,
    private val tapSlopPx: Float = 10f
) {
    private var prevMouseLeft = false
    private var prevMouseMiddle = false
    private var prevMouseRight = false

    // Touch gesture state
    private var activeFingerCount = 0
    private var gestureStartTimeMs = 0L
    private var singlePressX = 0f
    private var singlePressY = 0f
    private var lastSingleX = 0f
    private var lastSingleY = 0f
    private var singleMoved = false
    private var directTouchLeftDown = false
    private var trackpadDragLeftDown = false
    private var lastTapUpTimeMs = 0L
    private var lastTapUpX = 0f
    private var lastTapUpY = 0f
    private var isDoubleTapCandidate = false

    // Two-finger state
    private var twoFingerActive = false
    private var twoFingerStartMidX = 0f
    private var twoFingerStartMidY = 0f
    private var lastTwoFingerMidX = 0f
    private var lastTwoFingerMidY = 0f
    private var twoFingerLastLogicalX = 0f
    private var twoFingerLastLogicalY = 0f
    private var twoFingerScrolled = false

    fun onMouseMove(
        lx: Float,
        ly: Float,
        leftDown: Boolean,
        middleDown: Boolean,
        rightDown: Boolean
    ) {
        sink.sendPointerMove(lx, ly, false)
        syncMouseButtons(lx, ly, leftDown, middleDown, rightDown)
    }

    fun onMouseButtonEvent(
        lx: Float,
        ly: Float,
        leftDown: Boolean,
        middleDown: Boolean,
        rightDown: Boolean
    ) {
        // libXlorie EVENT_MOUSE button events ignore x/y; position cursor first.
        sink.sendPointerMove(lx, ly, false)
        syncMouseButtons(lx, ly, leftDown, middleDown, rightDown)
    }

    fun onMouseScroll(scrollDeltaX: Float, scrollDeltaY: Float) {
        if (scrollDeltaX != 0f || scrollDeltaY != 0f) {
            sink.sendScroll(scrollDeltaX * 120f, scrollDeltaY * 120f)
        }
    }

    private fun syncMouseButtons(
        lx: Float,
        ly: Float,
        leftDown: Boolean,
        middleDown: Boolean,
        rightDown: Boolean
    ) {
        if (leftDown != prevMouseLeft) {
            sink.sendPointerButton(lx, ly, 1, leftDown, false)
            prevMouseLeft = leftDown
        }
        if (middleDown != prevMouseMiddle) {
            sink.sendPointerButton(lx, ly, 2, middleDown, false)
            prevMouseMiddle = middleDown
        }
        if (rightDown != prevMouseRight) {
            sink.sendPointerButton(lx, ly, 3, rightDown, false)
            prevMouseRight = rightDown
        }
    }

    fun onSingleFingerDown(
        screenX: Float,
        screenY: Float,
        logicalX: Float,
        logicalY: Float,
        touchMode: DesktopTouchMode,
        nowMs: Long
    ) {
        activeFingerCount = 1
        gestureStartTimeMs = nowMs
        twoFingerActive = false
        twoFingerScrolled = false
        singlePressX = screenX
        singlePressY = screenY
        lastSingleX = screenX
        lastSingleY = screenY
        singleMoved = false

        if (touchMode == DesktopTouchMode.TRACKPAD) {
            val dt = nowMs - lastTapUpTimeMs
            val dist = hypot((screenX - lastTapUpX).toDouble(), (screenY - lastTapUpY).toDouble()).toFloat()
            isDoubleTapCandidate = dt in 1 until 280L && dist <= tapSlopPx * 4f
            trackpadDragLeftDown = false
        } else {
            isDoubleTapCandidate = false
            sink.sendPointerMove(logicalX, logicalY, false)
            sink.sendPointerButton(logicalX, logicalY, 1, true, false)
            directTouchLeftDown = true
        }
    }

    fun onSingleFingerMove(
        screenX: Float,
        screenY: Float,
        logicalX: Float,
        logicalY: Float,
        touchMode: DesktopTouchMode
    ) {
        if (twoFingerActive) return
        if (touchMode == DesktopTouchMode.TRACKPAD) {
            val dx = screenX - lastSingleX
            val dy = screenY - lastSingleY
            lastSingleX = screenX
            lastSingleY = screenY
            if (!singleMoved &&
                (abs(screenX - singlePressX) > tapSlopPx || abs(screenY - singlePressY) > tapSlopPx)
            ) {
                singleMoved = true
                if (isDoubleTapCandidate && !trackpadDragLeftDown) {
                    sink.sendPointerButton(0f, 0f, 1, true, true)
                    trackpadDragLeftDown = true
                }
            }
            if (dx != 0f || dy != 0f) {
                sink.sendPointerMove(dx, dy, true)
            }
        } else {
            sink.sendPointerMove(logicalX, logicalY, false)
        }
    }

    fun onSingleFingerUp(
        screenX: Float,
        screenY: Float,
        logicalX: Float,
        logicalY: Float,
        touchMode: DesktopTouchMode,
        nowMs: Long
    ) {
        if (twoFingerActive) {
            activeFingerCount = 0
            twoFingerActive = false
            return
        }
        activeFingerCount = 0
        if (touchMode == DesktopTouchMode.TRACKPAD) {
            if (trackpadDragLeftDown) {
                sink.sendPointerButton(0f, 0f, 1, false, true)
                trackpadDragLeftDown = false
                lastTapUpTimeMs = 0L
            } else if (!singleMoved) {
                sink.sendPointerButton(0f, 0f, 1, true, true)
                sink.sendPointerButton(0f, 0f, 1, false, true)
                lastTapUpTimeMs = nowMs
                lastTapUpX = screenX
                lastTapUpY = screenY
            } else {
                lastTapUpTimeMs = 0L
            }
        } else {
            if (directTouchLeftDown) {
                sink.sendPointerButton(logicalX, logicalY, 1, false, false)
                directTouchLeftDown = false
            }
        }
    }

    fun onTwoFingerDown(
        midScreenX: Float,
        midScreenY: Float,
        midLogicalX: Float,
        midLogicalY: Float,
        touchMode: DesktopTouchMode,
        nowMs: Long
    ) {
        if (activeFingerCount < 2) {
            if (directTouchLeftDown) {
                sink.sendPointerButton(midLogicalX, midLogicalY, 1, false, false)
                directTouchLeftDown = false
            }
            if (trackpadDragLeftDown) {
                sink.sendPointerButton(0f, 0f, 1, false, true)
                trackpadDragLeftDown = false
            }
            gestureStartTimeMs = nowMs
            twoFingerStartMidX = midScreenX
            twoFingerStartMidY = midScreenY
            twoFingerScrolled = false
        }
        activeFingerCount = 2
        twoFingerActive = true
        lastTwoFingerMidX = midScreenX
        lastTwoFingerMidY = midScreenY
        twoFingerLastLogicalX = midLogicalX
        twoFingerLastLogicalY = midLogicalY
    }

    fun onTwoFingerMove(
        midScreenX: Float,
        midScreenY: Float,
        midLogicalX: Float,
        midLogicalY: Float
    ) {
        if (!twoFingerActive) return
        val dx = midScreenX - lastTwoFingerMidX
        val dy = midScreenY - lastTwoFingerMidY
        lastTwoFingerMidX = midScreenX
        lastTwoFingerMidY = midScreenY
        twoFingerLastLogicalX = midLogicalX
        twoFingerLastLogicalY = midLogicalY

        val totalTravel = hypot(
            (midScreenX - twoFingerStartMidX).toDouble(),
            (midScreenY - twoFingerStartMidY).toDouble()
        ).toFloat()
        if (!twoFingerScrolled && totalTravel > tapSlopPx) {
            twoFingerScrolled = true
        }
        if (twoFingerScrolled && (dx != 0f || dy != 0f)) {
            sink.sendScroll(-dx * 2.5f, -dy * 2.5f)
        }
    }

    fun onAllFingersUpAfterTwoFinger(
        touchMode: DesktopTouchMode,
        nowMs: Long
    ) {
        if (!twoFingerActive) return
        val duration = nowMs - gestureStartTimeMs
        val shouldRightClick = !twoFingerScrolled && duration < 350L
        twoFingerActive = false
        twoFingerScrolled = false
        activeFingerCount = 0

        if (shouldRightClick) {
            if (touchMode == DesktopTouchMode.TRACKPAD) {
                sink.sendPointerButton(0f, 0f, 3, true, true)
                sink.sendPointerButton(0f, 0f, 3, false, true)
            } else {
                sink.sendPointerMove(twoFingerLastLogicalX, twoFingerLastLogicalY, false)
                sink.sendPointerButton(twoFingerLastLogicalX, twoFingerLastLogicalY, 3, true, false)
                sink.sendPointerButton(twoFingerLastLogicalX, twoFingerLastLogicalY, 3, false, false)
            }
            sink.performRightClickHaptic()
        }
    }
}
