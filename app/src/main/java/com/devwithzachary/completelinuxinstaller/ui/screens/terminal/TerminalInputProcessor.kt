package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

/**
 * Stateful processor for Compose BasicTextField -> PTY input translation.
 *
 * Isolates diffing, modifier handling, Enter debouncing, and suppression of
 * asynchronous IME composing-buffer re-commits after Enter (e.g. Samsung Keyboard).
 */
class TerminalInputProcessor {

    companion object {
        const val MULTI_CHAR_ECHO_SUPPRESS_WINDOW_MS = 500L
        const val SINGLE_CHAR_ECHO_SUPPRESS_WINDOW_MS = 120L
        const val ENTER_DEBOUNCE_WINDOW_MS = 80L
    }

    data class InputResult(
        val ptyOutput: String,
        val updatedBufferText: String,
        val shouldResetTextField: Boolean,
        val consumedModifiers: Boolean = false
    )

    var lastText: String = ""
        private set

    private var lastSubmittedText: String = ""
    private var lastSubmitTimeMs: Long = Long.MIN_VALUE

    fun reset() {
        lastText = ""
        lastSubmittedText = ""
        lastSubmitTimeMs = Long.MIN_VALUE
    }

    fun onEnter(nowMs: Long): InputResult {
        if (lastText.isEmpty() &&
            lastSubmitTimeMs != Long.MIN_VALUE &&
            (nowMs - lastSubmitTimeMs) in 0L until ENTER_DEBOUNCE_WINDOW_MS
        ) {
            return InputResult(
                ptyOutput = "",
                updatedBufferText = "",
                shouldResetTextField = true
            )
        }

        lastSubmittedText = lastText.trimEnd('\r', '\n', ' ')
        lastSubmitTimeMs = nowMs
        lastText = ""
        return InputResult(
            ptyOutput = "\r",
            updatedBufferText = "",
            shouldResetTextField = true
        )
    }

    fun onBackspace(): InputResult {
        lastSubmittedText = ""
        if (lastText.isNotEmpty()) {
            lastText = lastText.dropLast(1)
        }
        return InputResult(
            ptyOutput = "\u007F",
            updatedBufferText = lastText,
            shouldResetTextField = false
        )
    }

    fun onValueChange(
        newText: String,
        nowMs: Long,
        isCtrlActive: Boolean,
        isAltActive: Boolean,
        modifyChar: (Char, Boolean, Boolean) -> String
    ): InputResult {
        val oldText = lastText

        if (isCtrlActive || isAltActive) {
            val addedText = if (newText.length > oldText.length) {
                newText.substring(oldText.length)
            } else if (newText.isNotEmpty()) {
                newText
            } else {
                ""
            }
            val out = StringBuilder()
            if (addedText.isNotEmpty()) {
                for (ch in addedText) {
                    out.append(modifyChar(ch, isCtrlActive, isAltActive))
                }
            }
            lastText = ""
            lastSubmittedText = ""
            return InputResult(
                ptyOutput = out.toString(),
                updatedBufferText = "",
                shouldResetTextField = true,
                consumedModifiers = addedText.isNotEmpty()
            )
        }

        if (oldText.isEmpty() && lastSubmittedText.isNotEmpty() && lastSubmitTimeMs != Long.MIN_VALUE) {
            val elapsed = nowMs - lastSubmitTimeMs
            val window = if (lastSubmittedText.length >= 2) {
                MULTI_CHAR_ECHO_SUPPRESS_WINDOW_MS
            } else {
                SINGLE_CHAR_ECHO_SUPPRESS_WINDOW_MS
            }
            val normalizedNew = newText.trimEnd('\r', '\n', ' ')
            if (elapsed in 0L..window && normalizedNew == lastSubmittedText) {
                return InputResult(
                    ptyOutput = "",
                    updatedBufferText = "",
                    shouldResetTextField = true
                )
            }
            if (newText.isNotEmpty()) {
                lastSubmittedText = ""
            }
        }

        if (newText.contains('\n') || newText.contains('\r')) {
            val normalized = newText.replace("\r\n", "\n").replace('\r', '\n')
            if (oldText.isEmpty() &&
                normalized == "\n" &&
                lastSubmitTimeMs != Long.MIN_VALUE &&
                (nowMs - lastSubmitTimeMs) in 0L until ENTER_DEBOUNCE_WINDOW_MS
            ) {
                return InputResult(
                    ptyOutput = "",
                    updatedBufferText = "",
                    shouldResetTextField = true
                )
            }

            val firstNewlineIdx = normalized.indexOf('\n')
            val beforeFirstNewline = normalized.substring(0, firstNewlineIdx)
            val prefixLen = commonPrefixLength(oldText, beforeFirstNewline)
            val deleteCount = oldText.length - prefixLen
            val out = StringBuilder()
            repeat(deleteCount) { out.append('\u007F') }
            out.append(normalized.substring(prefixLen).replace('\n', '\r'))

            lastSubmittedText = normalized.substringBeforeLast('\n').substringAfterLast('\n').trimEnd(' ')
            lastSubmitTimeMs = nowMs
            lastText = ""
            return InputResult(
                ptyOutput = out.toString(),
                updatedBufferText = "",
                shouldResetTextField = true
            )
        }

        if (newText == oldText) {
            return InputResult(
                ptyOutput = "",
                updatedBufferText = oldText,
                shouldResetTextField = false
            )
        }

        val prefixLen = commonPrefixLength(oldText, newText)
        val deleteCount = oldText.length - prefixLen
        val out = StringBuilder()
        repeat(deleteCount) { out.append('\u007F') }
        out.append(newText.substring(prefixLen))

        lastText = newText
        return InputResult(
            ptyOutput = out.toString(),
            updatedBufferText = newText,
            shouldResetTextField = false
        )
    }

    private fun commonPrefixLength(a: String, b: String): Int {
        var len = 0
        val limit = minOf(a.length, b.length)
        while (len < limit && a[len] == b[len]) {
            len++
        }
        return len
    }
}
