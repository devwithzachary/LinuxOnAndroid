package com.devwithzachary.completelinuxinstaller.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalMouseScrollTest {

    private fun feed(emulator: TerminalEmulator, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        emulator.appendBytes(bytes, bytes.size)
    }

    @Test
    fun combinedDecset_enablesSgrMouseTrackingAndEncodesWheelEvents() {
        val emulator = TerminalEmulator(cols = 80, rows = 24)
        feed(emulator, "\u001B[?1000;1002;1006h")

        assertTrue(emulator.mouseTrackingEnabled)
        assertTrue(emulator.mouseSgrMode)
        assertEquals("\u001B[<64;10;5M", emulator.encodeScrollEvent(scrollUp = true, col1Based = 10, row1Based = 5))
        assertEquals("\u001B[<65;10;5M", emulator.encodeScrollEvent(scrollUp = false, col1Based = 10, row1Based = 5))
        assertEquals(
            "\u001B[<64;10;5M\u001B[<64;10;5M",
            emulator.encodeScrollEvent(scrollUp = true, col1Based = 10, row1Based = 5, steps = 2)
        )
    }

    @Test
    fun x10MouseTracking_encodesLegacyMouseWheelSequence() {
        val emulator = TerminalEmulator(cols = 80, rows = 24)
        feed(emulator, "\u001B[?1000h")

        assertTrue(emulator.mouseTrackingEnabled)
        assertFalse(emulator.mouseSgrMode)
        assertEquals(
            "\u001B[M${(64 + 32).toChar()}${(10 + 32).toChar()}${(5 + 32).toChar()}",
            emulator.encodeScrollEvent(scrollUp = true, col1Based = 10, row1Based = 5)
        )
    }

    @Test
    fun decrst_keepsMouseTrackingUntilAllModesDisabled() {
        val emulator = TerminalEmulator(cols = 80, rows = 24)
        feed(emulator, "\u001B[?1000;1002;1006h")

        feed(emulator, "\u001B[?1002l")
        assertTrue(emulator.mouseTrackingEnabled)

        feed(emulator, "\u001B[?1000;1006l")
        assertFalse(emulator.mouseTrackingEnabled)
        assertFalse(emulator.mouseSgrMode)
        assertNull(emulator.encodeScrollEvent(scrollUp = true, col1Based = 1, row1Based = 1))
    }

    @Test
    fun altScreenWithoutMouseTracking_emitsArrowKeysAndBlocksPrimaryScrollback() {
        val emulator = TerminalEmulator(cols = 80, rows = 5)
        for (i in 1..20) {
            feed(emulator, "line $i\r\n")
        }
        emulator.scrollUp(3)
        assertEquals(3, emulator.scrollOffset)

        feed(emulator, "\u001B[?1049h")
        assertTrue(emulator.inAltBuffer)
        assertEquals(0, emulator.scrollOffset)

        emulator.scrollUp(3)
        assertEquals(0, emulator.scrollOffset)

        assertEquals("\u001B[A", emulator.encodeScrollEvent(scrollUp = true, col1Based = 1, row1Based = 1))
        assertEquals("\u001B[B", emulator.encodeScrollEvent(scrollUp = false, col1Based = 1, row1Based = 1))

        feed(emulator, "\u001B[?1h")
        assertEquals("\u001BOA", emulator.encodeScrollEvent(scrollUp = true, col1Based = 1, row1Based = 1))
        assertEquals("\u001BOB", emulator.encodeScrollEvent(scrollUp = false, col1Based = 1, row1Based = 1))

        feed(emulator, "\u001B[?1007l")
        assertNull(emulator.encodeScrollEvent(scrollUp = true, col1Based = 1, row1Based = 1))
    }

    @Test
    fun primaryBufferAndReset_behaveAsExpected() {
        val emulator = TerminalEmulator(cols = 80, rows = 5)
        for (i in 1..15) {
            feed(emulator, "line $i\r\n")
        }

        assertNull(emulator.encodeScrollEvent(scrollUp = true, col1Based = 1, row1Based = 1))
        emulator.scrollUp(2)
        assertEquals(2, emulator.scrollOffset)
        emulator.scrollDown(1)
        assertEquals(1, emulator.scrollOffset)

        feed(emulator, "\u001B[?1000;1006;1049h")
        emulator.reset()
        assertFalse(emulator.inAltBuffer)
        assertFalse(emulator.mouseTrackingEnabled)
        assertFalse(emulator.mouseSgrMode)
        assertTrue(emulator.alternateScrollEnabled)
    }
}
