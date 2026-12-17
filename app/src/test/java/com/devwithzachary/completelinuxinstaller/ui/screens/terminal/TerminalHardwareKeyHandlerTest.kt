package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalHardwareKeyHandlerTest {

    private fun resolveKey(
        keyCode: Int,
        scanCode: Int = 0,
        isCtrlPressed: Boolean = false,
        isAltPressed: Boolean = false,
        isShiftPressed: Boolean = false,
        isMetaPressed: Boolean = false,
        baseUnicodeChar: Int = 0,
        isPhysicalKeyboard: Boolean = true
    ): TerminalHardwareKeyAction {
        return TerminalHardwareKeyHandler.resolve(
            keyCode = keyCode,
            scanCode = scanCode,
            isCtrlPressed = isCtrlPressed,
            isAltPressed = isAltPressed,
            isShiftPressed = isShiftPressed,
            isMetaPressed = isMetaPressed,
            baseUnicodeChar = baseUnicodeChar,
            isPhysicalKeyboard = isPhysicalKeyboard
        )
    }

    @Test
    fun `escape key sends ESC byte`() {
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B"),
            resolveKey(keyCode = KeyEvent.KEYCODE_ESCAPE, scanCode = TerminalHardwareKeyHandler.LINUX_SCAN_CODE_ESC)
        )
    }

    @Test
    fun `xiaomi miui physical keyboard back with esc scanCode sends ESC`() {
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B"),
            resolveKey(
                keyCode = KeyEvent.KEYCODE_BACK,
                scanCode = TerminalHardwareKeyHandler.LINUX_SCAN_CODE_ESC,
                isPhysicalKeyboard = true
            )
        )
    }

    @Test
    fun `virtual or non-esc back key passes through for normal android navigation`() {
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(
                keyCode = KeyEvent.KEYCODE_BACK,
                scanCode = TerminalHardwareKeyHandler.LINUX_SCAN_CODE_ESC,
                isPhysicalKeyboard = false
            )
        )
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(
                keyCode = KeyEvent.KEYCODE_BACK,
                scanCode = 0,
                isPhysicalKeyboard = true
            )
        )
    }

    @Test
    fun `hardware ctrl combinations send expected control sequences even when unicode is zero`() {
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u0003"),
            resolveKey(keyCode = KeyEvent.KEYCODE_C, isCtrlPressed = true, baseUnicodeChar = 0)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B"),
            resolveKey(keyCode = KeyEvent.KEYCODE_LEFT_BRACKET, isCtrlPressed = true, baseUnicodeChar = 0)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u0004"),
            resolveKey(keyCode = KeyEvent.KEYCODE_D, isCtrlPressed = true, baseUnicodeChar = 0)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001A"),
            resolveKey(keyCode = KeyEvent.KEYCODE_Z, isCtrlPressed = true, baseUnicodeChar = 0)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u0016"),
            resolveKey(keyCode = KeyEvent.KEYCODE_V, isCtrlPressed = true, baseUnicodeChar = 0)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u0014"),
            resolveKey(keyCode = KeyEvent.KEYCODE_T, isCtrlPressed = true, baseUnicodeChar = 0)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u0000"),
            resolveKey(keyCode = KeyEvent.KEYCODE_SPACE, isCtrlPressed = true, baseUnicodeChar = 0)
        )
    }

    @Test
    fun `hardware alt combinations prepend escape`() {
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001Bb"),
            resolveKey(keyCode = KeyEvent.KEYCODE_B, isAltPressed = true, baseUnicodeChar = 'b'.code)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001Bf"),
            resolveKey(keyCode = KeyEvent.KEYCODE_F, isAltPressed = true, baseUnicodeChar = 'f'.code)
        )
    }

    @Test
    fun `copy and paste shortcuts use ctrl-shift or meta`() {
        assertEquals(
            TerminalHardwareKeyAction.Copy,
            resolveKey(keyCode = KeyEvent.KEYCODE_C, isCtrlPressed = true, isShiftPressed = true)
        )
        assertEquals(
            TerminalHardwareKeyAction.Paste,
            resolveKey(keyCode = KeyEvent.KEYCODE_V, isCtrlPressed = true, isShiftPressed = true)
        )
        assertEquals(
            TerminalHardwareKeyAction.Paste,
            resolveKey(keyCode = KeyEvent.KEYCODE_V, isMetaPressed = true)
        )
    }

    @Test
    fun `global desktop shortcuts pass through`() {
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(keyCode = KeyEvent.KEYCODE_T, isCtrlPressed = true, isAltPressed = true)
        )
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(keyCode = KeyEvent.KEYCODE_D, isCtrlPressed = true, isAltPressed = true)
        )
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(keyCode = KeyEvent.KEYCODE_1, isAltPressed = true)
        )
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(keyCode = KeyEvent.KEYCODE_T, isCtrlPressed = true, isShiftPressed = true)
        )
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(keyCode = KeyEvent.KEYCODE_W, isCtrlPressed = true, isShiftPressed = true)
        )
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(keyCode = KeyEvent.KEYCODE_TAB, isCtrlPressed = true)
        )
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(keyCode = KeyEvent.KEYCODE_COMMA, isCtrlPressed = true)
        )
    }

    @Test
    fun `navigation and function keys emit xterm sequences`() {
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B[H"),
            resolveKey(keyCode = KeyEvent.KEYCODE_MOVE_HOME)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B[F"),
            resolveKey(keyCode = KeyEvent.KEYCODE_MOVE_END)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B[3~"),
            resolveKey(keyCode = KeyEvent.KEYCODE_FORWARD_DEL)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B[2~"),
            resolveKey(keyCode = KeyEvent.KEYCODE_INSERT)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B[Z"),
            resolveKey(keyCode = KeyEvent.KEYCODE_TAB, isShiftPressed = true)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001BOP"),
            resolveKey(keyCode = KeyEvent.KEYCODE_F1)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B[24~"),
            resolveKey(keyCode = KeyEvent.KEYCODE_F12)
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B[1;5C"),
            resolveKey(keyCode = KeyEvent.KEYCODE_DPAD_RIGHT, isCtrlPressed = true)
        )
    }

    @Test
    fun `normal printable key without modifiers passes through`() {
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(keyCode = KeyEvent.KEYCODE_A, baseUnicodeChar = 'a'.code)
        )
    }

    @Test
    fun `ctrl alt f passes through to global fullscreen shortcut while f11 sends sequence`() {
        assertEquals(
            TerminalHardwareKeyAction.PassThrough,
            resolveKey(
                keyCode = KeyEvent.KEYCODE_F,
                isCtrlPressed = true,
                isAltPressed = true,
                baseUnicodeChar = 'f'.code
            )
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u001B[23~"),
            resolveKey(keyCode = KeyEvent.KEYCODE_F11)
        )
    }

    @Test
    fun `ctrl shift f and meta f open search while bare ctrl f sends control sequence`() {
        assertEquals(
            TerminalHardwareKeyAction.Search,
            resolveKey(
                keyCode = KeyEvent.KEYCODE_F,
                isCtrlPressed = true,
                isShiftPressed = true,
                baseUnicodeChar = 'f'.code
            )
        )
        assertEquals(
            TerminalHardwareKeyAction.Search,
            resolveKey(
                keyCode = KeyEvent.KEYCODE_F,
                isMetaPressed = true,
                baseUnicodeChar = 'f'.code
            )
        )
        assertEquals(
            TerminalHardwareKeyAction.SendSequence("\u0006"),
            resolveKey(
                keyCode = KeyEvent.KEYCODE_F,
                isCtrlPressed = true,
                baseUnicodeChar = 'f'.code
            )
        )
    }
}
