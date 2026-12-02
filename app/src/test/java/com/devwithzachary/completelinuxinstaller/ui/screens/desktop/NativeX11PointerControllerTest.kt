package com.devwithzachary.completelinuxinstaller.ui.screens.desktop

import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopTouchMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeX11PointerControllerTest {

    private sealed class Event {
        data class Move(val x: Float, val y: Float, val relative: Boolean) : Event()
        data class Button(val x: Float, val y: Float, val button: Int, val down: Boolean, val relative: Boolean) : Event()
        data class Scroll(val dx: Float, val dy: Float) : Event()
        object Haptic : Event()
    }

    private class RecordingSink : X11PointerSink {
        val events = mutableListOf<Event>()

        override fun sendPointerMove(x: Float, y: Float, relative: Boolean) {
            events.add(Event.Move(x, y, relative))
        }

        override fun sendPointerButton(x: Float, y: Float, button: Int, down: Boolean, relative: Boolean) {
            events.add(Event.Button(x, y, button, down, relative))
        }

        override fun sendScroll(dx: Float, dy: Float) {
            events.add(Event.Scroll(dx, dy))
        }

        override fun performRightClickHaptic() {
            events.add(Event.Haptic)
        }
    }

    @Test
    fun physicalMouse_rightClickPositionsCursorAndDiffsButtons() {
        val sink = RecordingSink()
        val controller = NativeX11PointerController(sink)

        controller.onMouseButtonEvent(400f, 300f, leftDown = false, middleDown = false, rightDown = true)
        controller.onMouseButtonEvent(400f, 300f, leftDown = false, middleDown = false, rightDown = false)

        assertEquals(
            listOf(
                Event.Move(400f, 300f, false),
                Event.Button(400f, 300f, 3, true, false),
                Event.Move(400f, 300f, false),
                Event.Button(400f, 300f, 3, false, false)
            ),
            sink.events
        )
    }

    @Test
    fun physicalMouse_scrollNormalizesBy120() {
        val sink = RecordingSink()
        val controller = NativeX11PointerController(sink)

        controller.onMouseScroll(0.5f, -1f)

        assertEquals(listOf(Event.Scroll(60f, -120f)), sink.events)
    }

    @Test
    fun twoFingerDrag_scrollsWithoutFiringRightClick() {
        val sink = RecordingSink()
        val controller = NativeX11PointerController(sink, tapSlopPx = 10f)

        controller.onTwoFingerDown(200f, 200f, 200f, 200f, DesktopTouchMode.TRACKPAD, nowMs = 1000L)
        controller.onTwoFingerMove(200f, 240f, 200f, 240f)
        controller.onAllFingersUpAfterTwoFinger(DesktopTouchMode.TRACKPAD, nowMs = 1120L)

        assertTrue(sink.events.any { it is Event.Scroll })
        assertTrue(sink.events.none { it is Event.Button })
    }

    @Test
    fun twoFingerTap_firesRightClickOnReleaseWithHaptic() {
        val sink = RecordingSink()
        val controller = NativeX11PointerController(sink, tapSlopPx = 10f)

        controller.onTwoFingerDown(300f, 400f, 600f, 800f, DesktopTouchMode.DIRECT_TOUCH, nowMs = 1000L)
        controller.onTwoFingerMove(302f, 403f, 604f, 806f)
        controller.onAllFingersUpAfterTwoFinger(DesktopTouchMode.DIRECT_TOUCH, nowMs = 1120L)

        assertEquals(
            listOf(
                Event.Move(604f, 806f, false),
                Event.Button(604f, 806f, 3, true, false),
                Event.Button(604f, 806f, 3, false, false),
                Event.Haptic
            ),
            sink.events
        )
    }

    @Test
    fun trackpadDoubleTapDrag_holdsAndReleasesLeftButton() {
        val sink = RecordingSink()
        val controller = NativeX11PointerController(sink, tapSlopPx = 10f)

        // First tap
        controller.onSingleFingerDown(100f, 100f, 100f, 100f, DesktopTouchMode.TRACKPAD, nowMs = 1000L)
        controller.onSingleFingerUp(100f, 100f, 100f, 100f, DesktopTouchMode.TRACKPAD, nowMs = 1050L)

        sink.events.clear()

        // Second tap + drag within 280ms
        controller.onSingleFingerDown(102f, 102f, 102f, 102f, DesktopTouchMode.TRACKPAD, nowMs = 1180L)
        controller.onSingleFingerMove(125f, 130f, 125f, 130f, DesktopTouchMode.TRACKPAD)
        controller.onSingleFingerUp(125f, 130f, 125f, 130f, DesktopTouchMode.TRACKPAD, nowMs = 1350L)

        assertEquals(
            listOf(
                Event.Button(0f, 0f, 1, true, true),
                Event.Move(23f, 28f, true),
                Event.Button(0f, 0f, 1, false, true)
            ),
            sink.events
        )
    }
}
