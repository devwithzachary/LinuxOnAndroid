package com.devwithzachary.completelinuxinstaller.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalSearchTest {

    private fun feed(emulator: TerminalEmulator, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        emulator.appendBytes(bytes, bytes.size)
    }

    @Test
    fun searchBuffer_findsCaseInsensitiveMatchesAcrossScrollbackAndScreen() {
        val emulator = TerminalEmulator(cols = 40, rows = 4)
        feed(emulator, "First error line\r\n")
        feed(emulator, "ok line\r\n")
        feed(emulator, "foo ERROR bar ERROR\r\n")
        feed(emulator, "fourth line\r\n")
        feed(emulator, "fifth error\r\n")

        val matches = emulator.searchBuffer("error")
        assertEquals(4, matches.size)
        assertEquals(0, matches[0].bufferRow)
        assertEquals(6, matches[0].startCol)
        assertEquals(10, matches[0].endCol)
        assertEquals(2, matches[1].bufferRow)
        assertEquals(4, matches[1].startCol)
        assertEquals(2, matches[2].bufferRow)
        assertEquals(14, matches[2].startCol)
        assertEquals(4, matches[3].bufferRow)
    }

    @Test
    fun searchBuffer_emptyQueryReturnsEmptyList() {
        val emulator = TerminalEmulator(cols = 40, rows = 4)
        feed(emulator, "hello world\r\n")

        assertTrue(emulator.searchBuffer("").isEmpty())
    }

    @Test
    fun scrollToBufferRow_centersRowFromScrollback() {
        val emulator = TerminalEmulator(cols = 40, rows = 4)
        for (i in 1..20) {
            feed(emulator, "line $i\r\n")
        }

        assertTrue(emulator.scrollback.isNotEmpty())
        emulator.scrollToBufferRow(2)
        assertTrue(emulator.scrollOffset > 0)
        val screenRowForBuffer2 = emulator.bufferToScreenRow(2)
        assertTrue(screenRowForBuffer2 in 0 until emulator.rows)
    }
}
