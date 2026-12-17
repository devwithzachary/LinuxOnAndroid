package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

import android.view.KeyCharacterMap
import android.view.KeyEvent
import com.devwithzachary.completelinuxinstaller.engine.TerminalBridge

sealed interface TerminalHardwareKeyAction {
    data class SendSequence(val sequence: String) : TerminalHardwareKeyAction
    data object Copy : TerminalHardwareKeyAction
    data object Paste : TerminalHardwareKeyAction
    data object ScrollPageUp : TerminalHardwareKeyAction
    data object ScrollPageDown : TerminalHardwareKeyAction
    data object Search : TerminalHardwareKeyAction
    data object PassThrough : TerminalHardwareKeyAction
}

object TerminalHardwareKeyHandler {

    const val LINUX_SCAN_CODE_ESC = 1

    fun resolveFromNativeKeyEvent(event: KeyEvent): TerminalHardwareKeyAction {
        val strippedMeta = event.metaState and (
            KeyEvent.META_CTRL_MASK or
                KeyEvent.META_ALT_MASK or
                KeyEvent.META_META_MASK
            ).inv()
        val baseUnicodeChar = event.getUnicodeChar(strippedMeta)
        val isPhysicalKeyboard = event.deviceId != KeyCharacterMap.VIRTUAL_KEYBOARD && event.deviceId > 0
        return resolve(
            keyCode = event.keyCode,
            scanCode = event.scanCode,
            isCtrlPressed = event.isCtrlPressed,
            isAltPressed = event.isAltPressed,
            isShiftPressed = event.isShiftPressed,
            isMetaPressed = event.isMetaPressed,
            baseUnicodeChar = baseUnicodeChar,
            isPhysicalKeyboard = isPhysicalKeyboard
        )
    }

    fun resolve(
        keyCode: Int,
        scanCode: Int,
        isCtrlPressed: Boolean,
        isAltPressed: Boolean,
        isShiftPressed: Boolean,
        isMetaPressed: Boolean,
        baseUnicodeChar: Int,
        isPhysicalKeyboard: Boolean
    ): TerminalHardwareKeyAction {
        if (isPureModifierOrLockKey(keyCode)) {
            return TerminalHardwareKeyAction.PassThrough
        }

        if (isGlobalDesktopShortcut(keyCode, isCtrlPressed, isAltPressed, isShiftPressed, isMetaPressed)) {
            return TerminalHardwareKeyAction.PassThrough
        }

        if (((isCtrlPressed && isShiftPressed) || (isMetaPressed && !isCtrlPressed)) &&
            keyCode == KeyEvent.KEYCODE_C
        ) {
            return TerminalHardwareKeyAction.Copy
        }
        if (((isCtrlPressed && isShiftPressed) || (isMetaPressed && !isCtrlPressed)) &&
            keyCode == KeyEvent.KEYCODE_V
        ) {
            return TerminalHardwareKeyAction.Paste
        }
        if (((isCtrlPressed && isShiftPressed) || (isMetaPressed && !isCtrlPressed)) &&
            keyCode == KeyEvent.KEYCODE_F
        ) {
            return TerminalHardwareKeyAction.Search
        }

        if (keyCode == KeyEvent.KEYCODE_ESCAPE ||
            (keyCode == KeyEvent.KEYCODE_BACK && isPhysicalKeyboard && scanCode == LINUX_SCAN_CODE_ESC)
        ) {
            return TerminalHardwareKeyAction.SendSequence("\u001B")
        }

        if (keyCode == KeyEvent.KEYCODE_PAGE_UP) {
            return TerminalHardwareKeyAction.ScrollPageUp
        }
        if (keyCode == KeyEvent.KEYCODE_PAGE_DOWN) {
            return TerminalHardwareKeyAction.ScrollPageDown
        }

        if (keyCode == KeyEvent.KEYCODE_TAB && isShiftPressed && !isCtrlPressed && !isAltPressed && !isMetaPressed) {
            return TerminalHardwareKeyAction.SendSequence("\u001B[Z")
        }

        if (!isMetaPressed && !isCtrlPressed && !isAltPressed) {
            when (keyCode) {
                KeyEvent.KEYCODE_MOVE_HOME -> return TerminalHardwareKeyAction.SendSequence("\u001B[H")
                KeyEvent.KEYCODE_MOVE_END -> return TerminalHardwareKeyAction.SendSequence("\u001B[F")
                KeyEvent.KEYCODE_FORWARD_DEL -> return TerminalHardwareKeyAction.SendSequence("\u001B[3~")
                KeyEvent.KEYCODE_INSERT -> return TerminalHardwareKeyAction.SendSequence("\u001B[2~")
                KeyEvent.KEYCODE_F1 -> return TerminalHardwareKeyAction.SendSequence("\u001BOP")
                KeyEvent.KEYCODE_F2 -> return TerminalHardwareKeyAction.SendSequence("\u001BOQ")
                KeyEvent.KEYCODE_F3 -> return TerminalHardwareKeyAction.SendSequence("\u001BOR")
                KeyEvent.KEYCODE_F4 -> return TerminalHardwareKeyAction.SendSequence("\u001BOS")
                KeyEvent.KEYCODE_F5 -> return TerminalHardwareKeyAction.SendSequence("\u001B[15~")
                KeyEvent.KEYCODE_F6 -> return TerminalHardwareKeyAction.SendSequence("\u001B[17~")
                KeyEvent.KEYCODE_F7 -> return TerminalHardwareKeyAction.SendSequence("\u001B[18~")
                KeyEvent.KEYCODE_F8 -> return TerminalHardwareKeyAction.SendSequence("\u001B[19~")
                KeyEvent.KEYCODE_F9 -> return TerminalHardwareKeyAction.SendSequence("\u001B[20~")
                KeyEvent.KEYCODE_F10 -> return TerminalHardwareKeyAction.SendSequence("\u001B[21~")
                KeyEvent.KEYCODE_F11 -> return TerminalHardwareKeyAction.SendSequence("\u001B[23~")
                KeyEvent.KEYCODE_F12 -> return TerminalHardwareKeyAction.SendSequence("\u001B[24~")
            }
        }

        if ((isCtrlPressed || isAltPressed) && !isMetaPressed) {
            val arrowDir = when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> "A"
                KeyEvent.KEYCODE_DPAD_DOWN -> "B"
                KeyEvent.KEYCODE_DPAD_RIGHT -> "C"
                KeyEvent.KEYCODE_DPAD_LEFT -> "D"
                else -> null
            }
            if (arrowDir != null) {
                val mod = 1 +
                    (if (isShiftPressed) 1 else 0) +
                    (if (isAltPressed) 2 else 0) +
                    (if (isCtrlPressed) 4 else 0)
                return TerminalHardwareKeyAction.SendSequence("\u001B[1;${mod}${arrowDir}")
            }

            if (keyCode == KeyEvent.KEYCODE_DEL && isAltPressed && !isCtrlPressed) {
                return TerminalHardwareKeyAction.SendSequence("\u001B\u007F")
            }
            if (keyCode == KeyEvent.KEYCODE_ENTER && isAltPressed && !isCtrlPressed) {
                return TerminalHardwareKeyAction.SendSequence("\u001B\r")
            }

            val resolvedChar = resolveBaseChar(keyCode, baseUnicodeChar, isCtrlPressed)
            if (resolvedChar != null) {
                val seq = TerminalBridge.getModifiedSequence(
                    char = resolvedChar,
                    isCtrl = isCtrlPressed,
                    isAlt = isAltPressed
                )
                return TerminalHardwareKeyAction.SendSequence(seq)
            }
        }

        return TerminalHardwareKeyAction.PassThrough
    }

    private fun isPureModifierOrLockKey(keyCode: Int): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_CTRL_LEFT,
            KeyEvent.KEYCODE_CTRL_RIGHT,
            KeyEvent.KEYCODE_ALT_LEFT,
            KeyEvent.KEYCODE_ALT_RIGHT,
            KeyEvent.KEYCODE_SHIFT_LEFT,
            KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_META_LEFT,
            KeyEvent.KEYCODE_META_RIGHT,
            KeyEvent.KEYCODE_CAPS_LOCK,
            KeyEvent.KEYCODE_NUM_LOCK,
            KeyEvent.KEYCODE_SCROLL_LOCK,
            KeyEvent.KEYCODE_FUNCTION -> true
            else -> false
        }
    }

    private fun isGlobalDesktopShortcut(
        keyCode: Int,
        isCtrlPressed: Boolean,
        isAltPressed: Boolean,
        isShiftPressed: Boolean,
        isMetaPressed: Boolean
    ): Boolean {
        val isCtrlOrMeta = isCtrlPressed || isMetaPressed
        if (isCtrlOrMeta && isAltPressed && (keyCode == KeyEvent.KEYCODE_T || keyCode == KeyEvent.KEYCODE_D || keyCode == KeyEvent.KEYCODE_F)) {
            return true
        }
        if (isAltPressed && !isCtrlOrMeta && keyCode in listOf(
                KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_5,
                KeyEvent.KEYCODE_NUMPAD_1, KeyEvent.KEYCODE_NUMPAD_2, KeyEvent.KEYCODE_NUMPAD_3,
                KeyEvent.KEYCODE_NUMPAD_4, KeyEvent.KEYCODE_NUMPAD_5
            )
        ) {
            return true
        }
        if (isCtrlOrMeta && keyCode == KeyEvent.KEYCODE_COMMA) {
            return true
        }
        if (isCtrlPressed && isShiftPressed && (keyCode == KeyEvent.KEYCODE_T || keyCode == KeyEvent.KEYCODE_W)) {
            return true
        }
        if (isMetaPressed && !isCtrlPressed && !isAltPressed && keyCode == KeyEvent.KEYCODE_T) {
            return true
        }
        if (isCtrlOrMeta && keyCode == KeyEvent.KEYCODE_TAB) {
            return true
        }
        return false
    }

    private fun resolveBaseChar(keyCode: Int, baseUnicodeChar: Int, isCtrlPressed: Boolean): Char? {
        if (baseUnicodeChar > 0 && !Character.isISOControl(baseUnicodeChar)) {
            return baseUnicodeChar.toChar()
        }
        return when (keyCode) {
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('a'.code + (keyCode - KeyEvent.KEYCODE_A)).toChar()
            KeyEvent.KEYCODE_LEFT_BRACKET -> '['
            KeyEvent.KEYCODE_RIGHT_BRACKET -> ']'
            KeyEvent.KEYCODE_BACKSLASH -> '\\'
            KeyEvent.KEYCODE_SPACE -> ' '
            KeyEvent.KEYCODE_2 -> if (isCtrlPressed) '@' else '2'
            KeyEvent.KEYCODE_6 -> if (isCtrlPressed) '^' else '6'
            KeyEvent.KEYCODE_MINUS -> if (isCtrlPressed) '_' else '-'
            KeyEvent.KEYCODE_SLASH -> if (isCtrlPressed) '_' else '/'
            else -> null
        }
    }
}
