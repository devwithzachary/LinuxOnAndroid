package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

import com.devwithzachary.completelinuxinstaller.engine.TerminalBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalInputProcessorTest {

    @Test
    fun `normal typing and backspace emit incremental diffs`() {
        val processor = TerminalInputProcessor()

        val r1 = processor.onValueChange("l", nowMs = 100L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("l", r1.ptyOutput)
        assertFalse(r1.shouldResetTextField)

        val r2 = processor.onValueChange("ls", nowMs = 150L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("s", r2.ptyOutput)
        assertFalse(r2.shouldResetTextField)

        val r3 = processor.onValueChange("l", nowMs = 200L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("\u007F", r3.ptyOutput)
        assertFalse(r3.shouldResetTextField)

        val r4 = processor.onBackspace()
        assertEquals("\u007F", r4.ptyOutput)
        assertEquals("", r4.updatedBufferText)
    }

    @Test
    fun `samsung keyboard post-enter composing buffer flush is suppressed`() {
        val processor = TerminalInputProcessor()

        processor.onValueChange("l", nowMs = 1000L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        processor.onValueChange("ls", nowMs = 1040L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)

        val enterResult = processor.onEnter(nowMs = 1100L)
        assertEquals("\r", enterResult.ptyOutput)
        assertTrue(enterResult.shouldResetTextField)

        // Simulate Samsung Keyboard flushing "ls", "ls   ", or "ls\n" asynchronously after Enter
        val echo1 = processor.onValueChange("ls", nowMs = 1130L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("", echo1.ptyOutput)
        assertTrue(echo1.shouldResetTextField)

        val echo2 = processor.onValueChange("ls   ", nowMs = 1180L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("", echo2.ptyOutput)
        assertTrue(echo2.shouldResetTextField)

        val echo3 = processor.onValueChange("ls\n", nowMs = 1220L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("", echo3.ptyOutput)
        assertTrue(echo3.shouldResetTextField)
    }

    @Test
    fun `manually retyping the same command character by character after enter is not suppressed`() {
        val processor = TerminalInputProcessor()

        processor.onValueChange("l", nowMs = 1000L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        processor.onValueChange("ls", nowMs = 1040L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        processor.onEnter(nowMs = 1100L)

        // User immediately starts typing "ls" again char-by-char
        val retype1 = processor.onValueChange("l", nowMs = 1160L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("l", retype1.ptyOutput)
        assertFalse(retype1.shouldResetTextField)

        val retype2 = processor.onValueChange("ls", nowMs = 1210L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("s", retype2.ptyOutput)
        assertFalse(retype2.shouldResetTextField)
    }

    @Test
    fun `duplicate enter within debounce window emits only one carriage return`() {
        val processor = TerminalInputProcessor()
        processor.onValueChange("pwd", nowMs = 1000L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)

        val firstEnter = processor.onEnter(nowMs = 1050L)
        assertEquals("\r", firstEnter.ptyOutput)

        // Same tap firing onSend or newline in onValueChange right after Key.Enter
        val duplicateEnter = processor.onEnter(nowMs = 1065L)
        assertEquals("", duplicateEnter.ptyOutput)

        val duplicateNewline = processor.onValueChange("\n", nowMs = 1070L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("", duplicateNewline.ptyOutput)

        // Deliberate second Enter press after debounce window
        val deliberateSecondEnter = processor.onEnter(nowMs = 1200L)
        assertEquals("\r", deliberateSecondEnter.ptyOutput)
    }

    @Test
    fun `multi-char commit containing newline preserves text before carriage return`() {
        val processor = TerminalInputProcessor()

        processor.onValueChange("echo", nowMs = 1000L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        val result = processor.onValueChange("echo hi\n", nowMs = 1050L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)

        assertEquals(" hi\r", result.ptyOutput)
        assertTrue(result.shouldResetTextField)
        assertEquals("", processor.lastText)
    }

    @Test
    fun `ctrl modifier maps character and consumes modifier`() {
        val processor = TerminalInputProcessor()

        val result = processor.onValueChange("c", nowMs = 1000L, isCtrlActive = true, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("\u0003", result.ptyOutput)
        assertTrue(result.shouldResetTextField)
        assertTrue(result.consumedModifiers)
    }

    @Test
    fun `single-char command echo suppressed within short window but allowed afterwards`() {
        val processor = TerminalInputProcessor()

        processor.onValueChange("y", nowMs = 1000L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        processor.onEnter(nowMs = 1020L)

        // Immediate same-frame/IPC flush is suppressed
        val flush = processor.onValueChange("y", nowMs = 1060L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("", flush.ptyOutput)

        // Deliberate repeat after 150ms is allowed
        val repeat = processor.onValueChange("y", nowMs = 1175L, isCtrlActive = false, isAltActive = false, modifyChar = TerminalBridge::getModifiedSequence)
        assertEquals("y", repeat.ptyOutput)
    }
}
