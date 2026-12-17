package com.devwithzachary.completelinuxinstaller.engine

import androidx.compose.ui.graphics.Color

data class TerminalChar(
    val ch: Char = ' ',
    val fgColor: Color = Color(0xFFE0E0E0),
    val bgColor: Color = Color.Transparent,
    val bold: Boolean = false,
    val underline: Boolean = false,
    val reverse: Boolean = false,
    val codePoint: Int = ch.code
) {
    fun isBlankSpace(): Boolean = codePoint == ' '.code

    fun displayText(): String =
        if (codePoint > 0xFFFF) String(Character.toChars(codePoint)) else ch.toString()

    fun appendTo(sb: StringBuilder) {
        if (codePoint > 0xFFFF) sb.appendCodePoint(codePoint) else sb.append(ch)
    }
}

data class TerminalSearchMatch(
    val bufferRow: Int,
    val startCol: Int,
    val endCol: Int
)

class TerminalEmulator(
    var cols: Int = 80,
    var rows: Int = 24,
    val maxScrollback: Int = 2000
) {
    // Primary & Alternate Screen Buffers
    private var primaryGrid = Array(rows) { Array(cols) { TerminalChar() } }
    private var altGrid = Array(rows) { Array(cols) { TerminalChar() } }
    var grid = primaryGrid
        private set

    val scrollback = mutableListOf<Array<TerminalChar>>()
    var scrollOffset = 0
        private set

    @Synchronized
    fun scrollUp(lines: Int = 1) {
        if (inAltBuffer) return
        if (scrollback.isNotEmpty()) {
            scrollOffset = (scrollOffset + lines).coerceIn(0, scrollback.size)
        }
    }

    @Synchronized
    fun scrollDown(lines: Int = 1) {
        if (inAltBuffer) return
        scrollOffset = (scrollOffset - lines).coerceIn(0, scrollback.size)
    }

    @Synchronized
    fun scrollToBottom() {
        scrollOffset = 0
    }

    /**
     * Scrolls the primary buffer viewport so [bufferRow] is centered on screen.
     */
    @Synchronized
    fun scrollToBufferRow(bufferRow: Int) {
        if (inAltBuffer || scrollback.isEmpty()) return
        val targetOffset = (scrollback.size + (rows / 2) - bufferRow).coerceIn(0, scrollback.size)
        scrollOffset = targetOffset
    }

    /**
     * Searches all rows in the active buffer (including scrollback) for [query].
     */
    @Synchronized
    fun searchBuffer(query: String, ignoreCase: Boolean = true): List<TerminalSearchMatch> {
        val totalRows = totalBufferRows
        if (query.isEmpty() || totalRows == 0 || cols == 0) return emptyList()

        val matches = mutableListOf<TerminalSearchMatch>()
        for (r in 0 until totalRows) {
            val rowChars = getBufferRow(r)
            val sb = StringBuilder(rowChars.size)
            val colToStringStart = IntArray(rowChars.size + 1)
            for (c in rowChars.indices) {
                colToStringStart[c] = sb.length
                rowChars[c].appendTo(sb)
            }
            colToStringStart[rowChars.size] = sb.length

            val line = sb.toString().trimEnd()
            if (line.length < query.length) continue

            var startIdx = 0
            while (startIdx <= line.length - query.length) {
                val found = line.indexOf(query, startIdx, ignoreCase = ignoreCase)
                if (found < 0) break
                val matchEndStrIdx = found + query.length - 1
                var startCol = 0
                while (startCol + 1 < rowChars.size && colToStringStart[startCol + 1] <= found) {
                    startCol++
                }
                var endCol = startCol
                while (endCol + 1 < rowChars.size && colToStringStart[endCol + 1] <= matchEndStrIdx) {
                    endCol++
                }
                matches.add(
                    TerminalSearchMatch(
                        bufferRow = r,
                        startCol = startCol,
                        endCol = endCol
                    )
                )
                startIdx = found + query.length
            }
        }
        return matches
    }

    val totalBufferRows: Int
        @Synchronized get() = scrollback.size + rows

    /**
     * Converts a visible screen row index (0 until rows) to an absolute buffer row index (0 until totalBufferRows).
     */
    @Synchronized
    fun screenToBufferRow(r: Int): Int {
        if (totalBufferRows <= 0) return 0
        val target = (scrollback.size + r) - scrollOffset
        return target.coerceIn(0, totalBufferRows - 1)
    }

    /**
     * Converts an absolute buffer row index (0 until totalBufferRows) to a visible screen row index.
     * Note that the resulting screen row may be negative (scrolled past top) or >= rows (scrolled past bottom).
     */
    @Synchronized
    fun bufferToScreenRow(bufferRow: Int): Int {
        return bufferRow - (scrollback.size - scrollOffset)
    }

    /**
     * Retrieves characters for an absolute buffer row index (0 until totalBufferRows).
     */
    @Synchronized
    fun getBufferRow(bufferRow: Int): Array<TerminalChar> {
        val totalHistory = scrollback.size
        val row = when {
            bufferRow < 0 -> Array(cols) { TerminalChar() }
            bufferRow < totalHistory -> scrollback[bufferRow]
            else -> {
                val gridIndex = bufferRow - totalHistory
                if (gridIndex in 0 until rows && gridIndex < grid.size) grid[gridIndex] else Array(cols) { TerminalChar() }
            }
        }
        return if (row.size == cols) row else Array(cols) { c -> if (c < row.size) row[c] else TerminalChar() }
    }

    @Synchronized
    fun getRenderRow(r: Int): Array<TerminalChar> {
        return getBufferRow(screenToBufferRow(r))
    }

    var cursorX = 0
        private set
    var cursorY = 0
        private set
    var cursorVisible = true
        private set
    var appCursorKeys = false
        private set

    private var savedCursorX = 0
    private var savedCursorY = 0

    // Top and Bottom Scrolling Margins (DECSTBM)
    var scrollTop = 0
        private set
    var scrollBottom = rows - 1
        private set

    var theme: com.devwithzachary.completelinuxinstaller.theme.TerminalTheme = com.devwithzachary.completelinuxinstaller.theme.TerminalTheme.DEFAULT
        private set

    private var currentFg: Color = theme.defaultFg
    private var currentBg: Color = Color.Transparent
    private var isBold = false
    private var isUnderline = false
    private var isReverse = false

    var inAltBuffer = false
        private set
    private val activeMouseModes = mutableSetOf<Int>()
    var mouseTrackingEnabled = false
        private set
    var mouseSgrMode = false
        private set
    var alternateScrollEnabled = true
        private set

    /**
     * Encodes a scroll wheel/gesture event for the active terminal mode.
     * Returns `null` when the terminal should scroll its own local scrollback buffer.
     */
    @Synchronized
    fun encodeScrollEvent(
        scrollUp: Boolean,
        col1Based: Int,
        row1Based: Int,
        steps: Int = 1
    ): String? {
        val count = steps.coerceAtLeast(1)
        val col = col1Based.coerceIn(1, cols.coerceAtLeast(1))
        val row = row1Based.coerceIn(1, rows.coerceAtLeast(1))

        if (mouseTrackingEnabled) {
            val button = if (scrollUp) 64 else 65
            val unit = if (mouseSgrMode) {
                "\u001B[<$button;$col;${row}M"
            } else {
                val bChar = (button + 32).toChar()
                val xChar = (col.coerceAtMost(223) + 32).toChar()
                val yChar = (row.coerceAtMost(223) + 32).toChar()
                "\u001B[M$bChar$xChar$yChar"
            }
            return unit.repeat(count)
        }

        if (inAltBuffer && alternateScrollEnabled) {
            val unit = when {
                scrollUp && appCursorKeys -> "\u001BOA"
                scrollUp -> "\u001B[A"
                appCursorKeys -> "\u001BOB"
                else -> "\u001B[B"
            }
            return unit.repeat(count)
        }

        return null
    }

    // ANSI Escape Sequence Parser State
    private enum class State { NORMAL, ESCAPE, CSI, OSC, CHARSET }
    private var state = State.NORMAL
    private val csiParams = StringBuilder()

    private val pendingUtf8 = ByteArray(4)
    private var pendingUtf8Len = 0

    // 16 Standard ANSI Colors
    private val ansiColors = Array(16) { i -> theme.ansiColors.getOrElse(i) { Color.White } }

    @Synchronized
    fun applyTheme(newTheme: com.devwithzachary.completelinuxinstaller.theme.TerminalTheme) {
        val oldTheme = theme
        val oldAnsi = ansiColors.copyOf()

        fun remapColor(color: Color, isBackground: Boolean): Color {
            if (isBackground && color == Color.Transparent) return Color.Transparent
            if (!isBackground && (color == oldTheme.defaultFg || color == Color(0xFFE0E0E0))) {
                return newTheme.defaultFg
            }
            if (isBackground && color == oldTheme.defaultBg) {
                return newTheme.defaultBg
            }
            for (i in 0 until 16) {
                if (color == oldAnsi[i] && i < newTheme.ansiColors.size) {
                    return newTheme.ansiColors[i]
                }
            }
            return color
        }

        fun remapRow(row: Array<TerminalChar>) {
            for (c in row.indices) {
                val cell = row[c]
                val newFg = remapColor(cell.fgColor, isBackground = false)
                val newBg = remapColor(cell.bgColor, isBackground = true)
                if (newFg != cell.fgColor || newBg != cell.bgColor) {
                    row[c] = cell.copy(fgColor = newFg, bgColor = newBg)
                }
            }
        }

        theme = newTheme
        for (i in 0 until 16) {
            if (i < newTheme.ansiColors.size) {
                ansiColors[i] = newTheme.ansiColors[i]
            }
        }

        for (row in scrollback) remapRow(row)
        for (row in primaryGrid) remapRow(row)
        for (row in altGrid) remapRow(row)

        currentFg = remapColor(currentFg, isBackground = false)
        currentBg = remapColor(currentBg, isBackground = true)
    }

    @Synchronized
    fun resize(newCols: Int, newRows: Int) {
        if (newCols <= 0 || newRows <= 0) return
        if (newCols == cols && newRows == rows) return

        val oldCols = cols
        val oldRows = rows
        val oldGrid = grid
        val wasInAlt = inAltBuffer

        fun isRowBlank(row: Array<TerminalChar>): Boolean {
            return row.all { it.ch == ' ' && it.bgColor == Color.Transparent }
        }

        fun resizeRow(row: Array<TerminalChar>): Array<TerminalChar> {
            return if (row.size == newCols) {
                row
            } else {
                Array(newCols) { c ->
                    if (c < row.size) row[c] else TerminalChar()
                }
            }
        }

        if (newCols != oldCols) {
            for (i in scrollback.indices) {
                scrollback[i] = resizeRow(scrollback[i])
            }
        }

        if (!wasInAlt) {
            var lastNonBlankRow = -1
            for (r in oldRows - 1 downTo 0) {
                if (r < oldGrid.size && !isRowBlank(oldGrid[r])) {
                    lastNonBlankRow = r
                    break
                }
            }
            val lastActiveRow = maxOf(cursorY, lastNonBlankRow).coerceIn(0, oldRows - 1)

            val newPrimaryGrid: Array<Array<TerminalChar>>

            if (newRows < oldRows) {
                if (lastActiveRow < newRows) {
                    newPrimaryGrid = Array(newRows) { r ->
                        if (r < oldRows) resizeRow(oldGrid[r]) else Array(newCols) { TerminalChar() }
                    }
                } else {
                    val linesToScroll = lastActiveRow - (newRows - 1)
                    for (r in 0 until linesToScroll) {
                        if (r < oldRows) {
                            scrollback.add(resizeRow(oldGrid[r]))
                            if (scrollback.size > maxScrollback) {
                                scrollback.removeAt(0)
                            }
                        }
                    }
                    newPrimaryGrid = Array(newRows) { r ->
                        val srcRow = r + linesToScroll
                        if (srcRow < oldRows) resizeRow(oldGrid[srcRow]) else Array(newCols) { TerminalChar() }
                    }
                    cursorY = (cursorY - linesToScroll).coerceIn(0, newRows - 1)
                    savedCursorY = (savedCursorY - linesToScroll).coerceIn(0, newRows - 1)
                }
            } else if (newRows > oldRows) {
                val extraRows = newRows - oldRows
                val linesToPull = minOf(extraRows, scrollback.size)
                newPrimaryGrid = Array(newRows) { r ->
                    when {
                        r < linesToPull -> {
                            val sbIndex = scrollback.size - linesToPull + r
                            resizeRow(scrollback[sbIndex])
                        }
                        r < linesToPull + oldRows -> {
                            val srcRow = r - linesToPull
                            if (srcRow < oldRows) resizeRow(oldGrid[srcRow]) else Array(newCols) { TerminalChar() }
                        }
                        else -> {
                            Array(newCols) { TerminalChar() }
                        }
                    }
                }
                repeat(linesToPull) {
                    if (scrollback.isNotEmpty()) {
                        scrollback.removeAt(scrollback.size - 1)
                    }
                }
                cursorY = (cursorY + linesToPull).coerceIn(0, newRows - 1)
                savedCursorY = (savedCursorY + linesToPull).coerceIn(0, newRows - 1)
            } else {
                newPrimaryGrid = Array(newRows) { r ->
                    if (r < oldRows) resizeRow(oldGrid[r]) else Array(newCols) { TerminalChar() }
                }
            }

            primaryGrid = newPrimaryGrid
            altGrid = Array(newRows) { Array(newCols) { TerminalChar() } }
            grid = primaryGrid
        } else {
            val shift = if (cursorY >= newRows) cursorY - (newRows - 1) else 0
            altGrid = Array(newRows) { r ->
                val srcRow = r + shift
                if (srcRow < oldRows) resizeRow(altGrid[srcRow]) else Array(newCols) { TerminalChar() }
            }
            primaryGrid = Array(newRows) { r ->
                if (r < primaryGrid.size) resizeRow(primaryGrid[r]) else Array(newCols) { TerminalChar() }
            }
            grid = altGrid
            cursorY = (cursorY - shift).coerceIn(0, newRows - 1)
            savedCursorY = (savedCursorY - shift).coerceIn(0, newRows - 1)
        }

        cols = newCols
        rows = newRows

        scrollTop = 0
        scrollBottom = rows - 1

        cursorX = cursorX.coerceIn(0, cols - 1)
        savedCursorX = savedCursorX.coerceIn(0, cols - 1)
        if (scrollOffset > 0) {
            scrollOffset = scrollOffset.coerceIn(0, scrollback.size)
        }
    }

    @Synchronized
    fun appendBytes(buffer: ByteArray, length: Int) {
        if (length <= 0) return

        val combined = if (pendingUtf8Len > 0) {
            ByteArray(pendingUtf8Len + length).also {
                System.arraycopy(pendingUtf8, 0, it, 0, pendingUtf8Len)
                System.arraycopy(buffer, 0, it, pendingUtf8Len, length)
            }
        } else {
            buffer
        }
        val totalLen = if (pendingUtf8Len > 0) pendingUtf8Len + length else length
        pendingUtf8Len = 0

        // Detect an incomplete trailing multi-byte UTF-8 sequence so split PTY reads decode cleanly.
        var trailingStart = totalLen
        var scan = totalLen - 1
        var contCount = 0
        while (scan >= 0 && contCount < 3 && (combined[scan].toInt() and 0xC0) == 0x80) {
            contCount++
            scan--
        }
        if (scan >= 0) {
            val lead = combined[scan].toInt() and 0xFF
            val expectedBytes = when {
                (lead and 0x80) == 0 -> 1
                (lead and 0xE0) == 0xC0 -> 2
                (lead and 0xF0) == 0xE0 -> 3
                (lead and 0xF8) == 0xF0 -> 4
                else -> 1
            }
            val available = totalLen - scan
            if (available < expectedBytes && available <= pendingUtf8.size) {
                System.arraycopy(combined, scan, pendingUtf8, 0, available)
                pendingUtf8Len = available
                trailingStart = scan
            }
        }

        if (trailingStart <= 0) return
        val text = String(combined, 0, trailingStart, Charsets.UTF_8)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            processCodePoint(cp)
        }
    }

    private fun processCodePoint(cp: Int) {
        if (state == State.NORMAL) {
            when (cp) {
                0x1B -> state = State.ESCAPE
                '\r'.code -> cursorX = 0
                '\n'.code -> lineFeed()
                '\b'.code -> if (cursorX > 0) cursorX--
                '\t'.code -> cursorX = ((cursorX / 8) + 1) * 8
                0x07 -> {} // Bell
                else -> {
                    if (cp >= 0x20) {
                        if (cursorX >= cols) {
                            cursorX = 0
                            lineFeed()
                        }
                        val bmpChar = if (cp <= 0xFFFF) cp.toChar() else '\uFFFD'
                        grid[cursorY][cursorX] = TerminalChar(
                            ch = bmpChar,
                            fgColor = if (isReverse) currentBg.takeIf { it != Color.Transparent } ?: Color.Black else currentFg,
                            bgColor = if (isReverse) currentFg else currentBg,
                            bold = isBold,
                            underline = isUnderline,
                            reverse = isReverse,
                            codePoint = cp
                        )
                        cursorX++
                    }
                }
            }
            return
        }

        if (cp <= 0xFFFF) {
            processEscapeChar(cp.toChar())
        }
    }

    private fun processEscapeChar(ch: Char) {
        when (state) {
            State.NORMAL -> {}

            State.ESCAPE -> {
                when (ch) {
                    '[' -> {
                        state = State.CSI
                        csiParams.clear()
                    }
                    ']' -> {
                        state = State.OSC
                    }
                    '\\' -> { // ST (String Terminator: ESC \)
                        state = State.NORMAL
                    }
                    '(', ')', '*', '+' -> { // Designate Character Set G0..G3 (e.g. ESC ( B)
                        state = State.CHARSET
                    }
                    '7' -> { // DECSC - Save cursor
                        savedCursorX = cursorX
                        savedCursorY = cursorY
                        state = State.NORMAL
                    }
                    '8' -> { // DECRC - Restore cursor
                        cursorX = savedCursorX.coerceIn(0, cols - 1)
                        cursorY = savedCursorY.coerceIn(0, rows - 1)
                        state = State.NORMAL
                    }
                    'D' -> { // Index (IND)
                        lineFeed()
                        state = State.NORMAL
                    }
                    'M' -> { // Reverse Index (RI)
                        reverseIndex()
                        state = State.NORMAL
                    }
                    'E' -> { // Next Line (NEL)
                        cursorX = 0
                        lineFeed()
                        state = State.NORMAL
                    }
                    'c' -> { // RIS - Reset to Initial State
                        reset()
                        state = State.NORMAL
                    }
                    else -> state = State.NORMAL
                }
            }

            State.CHARSET -> {
                state = State.NORMAL
            }

            State.CSI -> {
                if (ch in '0'..'9' || ch == ';' || ch == '?' || ch == '>') {
                    csiParams.append(ch)
                } else {
                    handleCsiCommand(ch)
                    state = State.NORMAL
                }
            }

            State.OSC -> {
                when (ch) {
                    '\u0007' -> state = State.NORMAL
                    '\u001B' -> state = State.ESCAPE
                }
            }
        }
    }

    private fun lineFeed() {
        if (cursorY < scrollBottom) {
            cursorY++
        } else if (cursorY == scrollBottom) {
            // Scroll line within top & bottom scrolling margins [scrollTop .. scrollBottom]
            if (!inAltBuffer && scrollTop == 0) {
                scrollback.add(grid[0].copyOf())
                if (scrollback.size > maxScrollback) {
                    scrollback.removeAt(0)
                }
            }
            for (r in scrollTop until scrollBottom) {
                grid[r] = grid[r + 1]
            }
            grid[scrollBottom] = Array(cols) { TerminalChar() }
        } else if (cursorY < rows - 1) {
            cursorY++
        }
    }

    private fun reverseIndex() {
        if (cursorY > scrollTop) {
            cursorY--
        } else if (cursorY == scrollTop) {
            for (r in scrollBottom downTo scrollTop + 1) {
                grid[r] = grid[r - 1]
            }
            grid[scrollTop] = Array(cols) { TerminalChar() }
        }
    }

    private fun handleCsiCommand(cmd: Char) {
        val paramStr = csiParams.toString()
        val isPrivate = paramStr.startsWith("?")
        val cleanParams = if (isPrivate) paramStr.substring(1) else paramStr
        val args = if (cleanParams.isEmpty()) emptyList() else cleanParams.split(";").mapNotNull { it.toIntOrNull() }

        fun getArg(index: Int, default: Int): Int = args.getOrNull(index) ?: default

        when (cmd) {
            'm' -> handleSgr(args)
            'H', 'f' -> { // Cursor position
                val r = (getArg(0, 1) - 1).coerceIn(0, rows - 1)
                val c = (getArg(1, 1) - 1).coerceIn(0, cols - 1)
                cursorY = r
                cursorX = c
            }
            'A' -> cursorY = (cursorY - getArg(0, 1)).coerceAtLeast(0) // Up
            'B' -> cursorY = (cursorY + getArg(0, 1)).coerceAtMost(rows - 1) // Down
            'C' -> cursorX = (cursorX + getArg(0, 1)).coerceAtMost(cols - 1) // Forward
            'D' -> cursorX = (cursorX - getArg(0, 1)).coerceAtLeast(0) // Back
            'G', '`' -> cursorX = (getArg(0, 1) - 1).coerceIn(0, cols - 1) // Cursor Horizontal Absolute
            'd' -> cursorY = (getArg(0, 1) - 1).coerceIn(0, rows - 1) // Vertical Line Position Absolute
            's' -> { // Save cursor position
                savedCursorX = cursorX
                savedCursorY = cursorY
            }
            'u' -> { // Restore cursor position
                cursorX = savedCursorX.coerceIn(0, cols - 1)
                cursorY = savedCursorY.coerceIn(0, rows - 1)
            }
            'r' -> { // DECSTBM - Set Top and Bottom Margins
                val top = (getArg(0, 1) - 1).coerceIn(0, rows - 1)
                val bottom = (getArg(1, rows) - 1).coerceIn(0, rows - 1)
                if (top < bottom) {
                    scrollTop = top
                    scrollBottom = bottom
                } else {
                    scrollTop = 0
                    scrollBottom = rows - 1
                }
                cursorY = scrollTop
                cursorX = 0
            }
            'J' -> { // Erase in display
                val modes = if (args.isEmpty()) listOf(0) else args
                for (mode in modes) {
                    when (mode) {
                        0 -> { // Clear cursor to end
                            clearRange(cursorY, cursorX, rows - 1, cols - 1)
                        }
                        1 -> { // Clear start to cursor
                            clearRange(0, 0, cursorY, cursorX)
                        }
                        2 -> { // Clear whole screen
                            clearRange(0, 0, rows - 1, cols - 1)
                            scrollOffset = 0
                        }
                        3 -> { // Erase saved lines (xterm scrollback clear)
                            clearRange(0, 0, rows - 1, cols - 1)
                            scrollback.clear()
                            scrollOffset = 0
                        }
                    }
                }
            }
            'K' -> { // Erase in line
                val mode = getArg(0, 0)
                when (mode) {
                    0 -> for (c in cursorX until cols) grid[cursorY][c] = TerminalChar()
                    1 -> for (c in 0..cursorX) grid[cursorY][c] = TerminalChar()
                    2 -> for (c in 0 until cols) grid[cursorY][c] = TerminalChar()
                }
            }
            'L' -> { // Insert Lines
                val count = getArg(0, 1).coerceIn(1, rows - cursorY)
                for (r in scrollBottom downTo cursorY + count) {
                    grid[r] = grid[r - count]
                }
                for (r in cursorY until cursorY + count) {
                    grid[r] = Array(cols) { TerminalChar() }
                }
            }
            'M' -> { // Delete Lines
                val count = getArg(0, 1).coerceIn(1, rows - cursorY)
                for (r in cursorY until scrollBottom - count + 1) {
                    grid[r] = grid[r + count]
                }
                for (r in scrollBottom - count + 1..scrollBottom) {
                    grid[r] = Array(cols) { TerminalChar() }
                }
            }
            'P' -> { // Delete Characters
                val count = getArg(0, 1).coerceIn(1, cols - cursorX)
                val line = grid[cursorY]
                for (c in cursorX until cols - count) {
                    line[c] = line[c + count]
                }
                for (c in cols - count until cols) {
                    line[c] = TerminalChar()
                }
            }
            '@' -> { // Insert Characters
                val count = getArg(0, 1).coerceIn(1, cols - cursorX)
                val line = grid[cursorY]
                for (c in cols - 1 downTo cursorX + count) {
                    line[c] = line[c - count]
                }
                for (c in cursorX until cursorX + count) {
                    line[c] = TerminalChar()
                }
            }
            'X' -> { // Erase Characters
                val count = getArg(0, 1).coerceIn(1, cols - cursorX)
                val line = grid[cursorY]
                for (c in cursorX until cursorX + count) {
                    line[c] = TerminalChar()
                }
            }
            'h' -> {
                if (isPrivate) {
                    for (arg in args) {
                        when (arg) {
                            1 -> appCursorKeys = true
                            25 -> cursorVisible = true
                            1000, 1002, 1003 -> {
                                activeMouseModes.add(arg)
                                mouseTrackingEnabled = activeMouseModes.isNotEmpty()
                            }
                            1006 -> mouseSgrMode = true
                            1007 -> alternateScrollEnabled = true
                            1049, 1047, 47 -> { // Enable alt screen buffer
                                inAltBuffer = true
                                scrollOffset = 0
                                grid = altGrid
                                clearRange(0, 0, rows - 1, cols - 1)
                            }
                        }
                    }
                } else if (getArg(0, 0) == 1) {
                    appCursorKeys = true
                }
            }
            'l' -> {
                if (isPrivate) {
                    for (arg in args) {
                        when (arg) {
                            1 -> appCursorKeys = false
                            25 -> cursorVisible = false
                            1000, 1002, 1003 -> {
                                activeMouseModes.remove(arg)
                                mouseTrackingEnabled = activeMouseModes.isNotEmpty()
                            }
                            1006 -> mouseSgrMode = false
                            1007 -> alternateScrollEnabled = false
                            1049, 1047, 47 -> { // Disable alt screen buffer
                                inAltBuffer = false
                                scrollOffset = 0
                                grid = primaryGrid
                            }
                        }
                    }
                } else if (getArg(0, 0) == 1) {
                    appCursorKeys = false
                }
            }
        }
    }

    private fun clearRange(r1: Int, c1: Int, r2: Int, c2: Int) {
        for (r in r1..r2) {
            val startC = if (r == r1) c1 else 0
            val endC = if (r == r2) c2 else cols - 1
            for (c in startC..endC) {
                grid[r][c] = TerminalChar()
            }
        }
    }

    @Synchronized
    fun clearTerminal() {
        clearRange(0, 0, rows - 1, cols - 1)
        scrollback.clear()
        scrollOffset = 0
        cursorX = 0
        cursorY = 0
    }

    @Synchronized
    fun reset() {
        primaryGrid = Array(rows) { Array(cols) { TerminalChar() } }
        altGrid = Array(rows) { Array(cols) { TerminalChar() } }
        grid = primaryGrid
        inAltBuffer = false
        scrollback.clear()
        scrollOffset = 0
        cursorX = 0
        cursorY = 0
        savedCursorX = 0
        savedCursorY = 0
        scrollTop = 0
        scrollBottom = rows - 1
        resetSgr()
        cursorVisible = true
        appCursorKeys = false
        activeMouseModes.clear()
        mouseTrackingEnabled = false
        mouseSgrMode = false
        alternateScrollEnabled = true
        pendingUtf8Len = 0
    }

    private fun handleSgr(args: List<Int>) {
        if (args.isEmpty()) {
            resetSgr()
            return
        }

        var i = 0
        while (i < args.size) {
            when (val code = args[i]) {
                0 -> resetSgr()
                1 -> isBold = true
                2 -> {} // Dim
                4 -> isUnderline = true
                7 -> isReverse = true
                22 -> isBold = false
                24 -> isUnderline = false
                27 -> isReverse = false
                in 30..37 -> currentFg = ansiColors[code - 30]
                39 -> currentFg = Color(0xFFE0E0E0)
                in 40..47 -> currentBg = ansiColors[code - 40]
                49 -> currentBg = Color.Transparent
                in 90..97 -> currentFg = ansiColors[code - 90 + 8]
                in 100..107 -> currentBg = ansiColors[code - 100 + 8]
                38, 48 -> {
                    if (i + 2 < args.size && args[i + 1] == 5) {
                        // 256 colors
                        val colorIdx = args[i + 2]
                        val parsed = parse256Color(colorIdx)
                        if (code == 38) currentFg = parsed else currentBg = parsed
                        i += 2
                    } else if (i + 4 < args.size && args[i + 1] == 2) {
                        // Truecolor RGB
                        val r = args[i + 2]
                        val g = args[i + 3]
                        val b = args[i + 4]
                        val parsed = Color(r, g, b)
                        if (code == 38) currentFg = parsed else currentBg = parsed
                        i += 4
                    }
                }
            }
            i++
        }
    }

    private fun resetSgr() {
        currentFg = theme.defaultFg
        currentBg = Color.Transparent
        isBold = false
        isUnderline = false
        isReverse = false
    }

    private fun parse256Color(index: Int): Color {
        return when {
            index in 0..15 -> ansiColors[index]
            index in 16..231 -> {
                val n = index - 16
                val r = (n / 36) * 51
                val g = ((n % 36) / 6) * 51
                val b = (n % 6) * 51
                Color(r, g, b)
            }
            index in 232..255 -> {
                val gray = (index - 232) * 10 + 8
                Color(gray, gray, gray)
            }
            else -> Color(0xFFE0E0E0)
        }
    }

    @Synchronized
    fun getVisibleText(): String {
        val sb = StringBuilder()
        for (r in 0 until rows) {
            val rowChars = grid[r]
            val rowStr = rowChars.map { it.ch }.joinToString("").trimEnd()
            sb.append(rowStr).append("\n")
        }
        return sb.toString().trimEnd()
    }

    @Synchronized
    fun getAllText(): String {
        val sb = StringBuilder()
        for (row in scrollback) {
            val rowStr = row.map { it.ch }.joinToString("").trimEnd()
            sb.append(rowStr).append("\n")
        }
        for (r in 0 until rows) {
            val rowChars = grid[r]
            val rowStr = rowChars.map { it.ch }.joinToString("").trimEnd()
            sb.append(rowStr).append("\n")
        }
        return sb.toString().trimEnd()
    }

    @Synchronized
    fun getWordAtBuffer(bufferRow: Int, col: Int): Pair<Int, Int> {
        if (totalBufferRows == 0 || cols == 0) return Pair(0, 0)
        val bR = bufferRow.coerceIn(0, totalBufferRows - 1)
        val c = col.coerceIn(0, cols - 1)
        val rowChars = getBufferRow(bR)
        val ch = rowChars.getOrNull(c)?.ch ?: ' '

        fun isWordChar(char: Char): Boolean =
            char.isLetterOrDigit() || char == '_' || char == '-' || char == '.' || char == '/' || char == '~' || char == ':' || char == '@' || char == '$'

        if (ch == ' ') {
            return Pair(c, c)
        }

        val isWord = isWordChar(ch)
        var startC = c
        while (startC > 0) {
            val prevChar = rowChars.getOrNull(startC - 1)?.ch ?: ' '
            if (isWord && isWordChar(prevChar)) {
                startC--
            } else if (!isWord && prevChar != ' ' && !isWordChar(prevChar)) {
                startC--
            } else {
                break
            }
        }

        var endC = c
        while (endC < cols - 1) {
            val nextChar = rowChars.getOrNull(endC + 1)?.ch ?: ' '
            if (isWord && isWordChar(nextChar)) {
                endC++
            } else if (!isWord && nextChar != ' ' && !isWordChar(nextChar)) {
                endC++
            } else {
                break
            }
        }

        return Pair(startC, endC)
    }

    @Synchronized
    fun getWordAt(row: Int, col: Int): Pair<Int, Int> =
        getWordAtBuffer(screenToBufferRow(row), col)

    @Synchronized
    fun getSelectedText(startRow: Int, startCol: Int, endRow: Int, endCol: Int): String {
        if (totalBufferRows == 0 || cols == 0) return ""
        val maxR = totalBufferRows - 1
        val sR = startRow.coerceIn(0, maxR)
        val sC = startCol.coerceIn(0, cols - 1)
        val eR = endRow.coerceIn(0, maxR)
        val eC = endCol.coerceIn(0, cols - 1)

        val startLinear = sR.toLong() * cols + sC
        val endLinear = eR.toLong() * cols + eC
        val (fromR, fromC) = if (startLinear <= endLinear) Pair(sR, sC) else Pair(eR, eC)
        val (toR, toC) = if (startLinear <= endLinear) Pair(eR, eC) else Pair(sR, sC)

        val sb = StringBuilder()
        for (r in fromR..toR) {
            val rowChars = getBufferRow(r)
            val c1 = if (r == fromR) fromC else 0
            val c2 = if (r == toR) toC else cols - 1

            val rowSb = StringBuilder(maxOf(0, c2 - c1 + 1))
            for (c in c1..c2) {
                val cell = rowChars.getOrNull(c)
                if (cell != null) {
                    cell.appendTo(rowSb)
                } else {
                    rowSb.append(' ')
                }
            }
            val lineStr = rowSb.toString()
            if (r < toR) {
                sb.append(lineStr.trimEnd()).append("\n")
            } else {
                sb.append(if (toC >= cols - 1) lineStr.trimEnd() else lineStr)
            }
        }
        return sb.toString()
    }
}
