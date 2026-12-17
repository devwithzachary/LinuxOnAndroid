package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Paint
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.devwithzachary.completelinuxinstaller.MainActivity
import com.devwithzachary.completelinuxinstaller.engine.TerminalBridge
import com.devwithzachary.completelinuxinstaller.engine.TerminalChar
import com.devwithzachary.completelinuxinstaller.engine.TerminalSearchMatch
import com.devwithzachary.completelinuxinstaller.engine.TerminalSession
import kotlin.math.max
import kotlin.math.min

@Composable
fun FullTerminalView(
    terminalBridge: TerminalBridge,
    refreshTrigger: Long,
    focusRequester: FocusRequester,
    onTapTerminal: () -> Unit,
    modifier: Modifier = Modifier,
    activeSessionId: String? = null,
    isCtrlActive: Boolean = false,
    isAltActive: Boolean = false,
    onConsumeModifiers: () -> Unit = {},
    fontSizeSp: Int = 13,
    fontFamilyName: String = TerminalFonts.DEFAULT_FONT,
    nerdFontFallbackEnabled: Boolean = true,
    searchMatches: List<TerminalSearchMatch> = emptyList(),
    activeSearchMatchIndex: Int = -1,
    onOpenSearch: () -> Unit = {},
    onLinkTapped: (TerminalLinkMatch) -> Unit = {},
    session: TerminalSession? = null,
    isFocusedPane: Boolean = true
) {
    val targetSession = session ?: terminalBridge.getActiveSession()
    val activeEmulator = targetSession?.emulator ?: terminalBridge.emulator
    val sendInputToPane: (String) -> Unit = { data ->
        if (targetSession != null) targetSession.sendInput(data) else terminalBridge.sendInput(data)
    }
    val pasteToPane: (String) -> Unit = { text ->
        if (targetSession != null) targetSession.pasteText(text) else terminalBridge.pasteText(text)
    }
    val scrollUpPane: (Int) -> Unit = { lines ->
        if (targetSession != null) targetSession.scrollUp(lines) else terminalBridge.scrollUp(lines)
    }
    val scrollDownPane: (Int) -> Unit = { lines ->
        if (targetSession != null) targetSession.scrollDown(lines) else terminalBridge.scrollDown(lines)
    }
    val handleScrollPane: (Boolean, Int, Int, Int, Int) -> Unit = { up, col, row, wheelSteps, scrollbackLines ->
        if (targetSession != null) {
            targetSession.handleScroll(up, col, row, wheelSteps, scrollbackLines)
        } else {
            terminalBridge.handleScroll(up, col, row, wheelSteps, scrollbackLines)
        }
    }
    val density = LocalDensity.current
    val context = LocalContext.current
    val fontSizePx = with(density) { fontSizeSp.sp.toPx() }
    val keyboardController = LocalSoftwareKeyboardController.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val hapticFeedback = LocalHapticFeedback.current

    var selectionStart by remember { mutableStateOf<Pair<Int, Int>?>(null) } // (bufferRow, col)
    var selectionEnd by remember { mutableStateOf<Pair<Int, Int>?>(null) }   // (bufferRow, col)
    var isDraggingStartHandle by remember { mutableStateOf(false) }
    var isDraggingEndHandle by remember { mutableStateOf(false) }
    var activeDragPixelY by remember { mutableFloatStateOf(-1f) }
    var activeDragPixelX by remember { mutableFloatStateOf(-1f) }
    var accumulatedScrollY by remember { mutableFloatStateOf(0f) }
    var showContextMenu by remember { mutableStateOf(false) }
    var contextMenuOffset by remember { mutableStateOf(Offset.Zero) }

    val selectedTypeface = remember(fontFamilyName, context) {
        TerminalFonts.getTypeface(context, fontFamilyName, bold = false)
    }
    val boldTypeface = remember(fontFamilyName, context) {
        TerminalFonts.getTypeface(context, fontFamilyName, bold = true)
    }
    val nerdSymbolsTypeface = remember(context, nerdFontFallbackEnabled) {
        if (nerdFontFallbackEnabled) TerminalFonts.getNerdSymbolsTypeface(context) else null
    }
    val primaryGlyphSupport = remember(selectedTypeface, boldTypeface) {
        HashMap<Int, Boolean>()
    }

    val paint = remember(fontSizePx, selectedTypeface) {
        Paint().apply {
            typeface = selectedTypeface
            textSize = fontSizePx
            isAntiAlias = true
        }
    }

    val fontMetrics = paint.fontMetrics
    val isMono = remember(fontFamilyName) { TerminalFonts.isMonospace(fontFamilyName) }
    val charWidth = remember(paint, isMono) {
        if (isMono) {
            paint.measureText("W")
        } else {
            (paint.measureText("a") + paint.measureText("n")) / 2f
        }
    }
    val asciiCharWidths = remember(paint, boldTypeface, isMono) {
        if (isMono) {
            null
        } else {
            // Precalculate ASCII 32..126 widths: index 0..127 normal, index 128..255 bold
            val widths = FloatArray(256)
            for (code in 32..126) {
                widths[code] = paint.measureText(code.toChar().toString())
            }
            val boldPaint = Paint(paint).apply { typeface = boldTypeface }
            for (code in 32..126) {
                widths[code + 128] = boldPaint.measureText(code.toChar().toString())
            }
            widths
        }
    }
    val charHeight = fontMetrics.bottom - fontMetrics.top
    val baselineOffset = -fontMetrics.top

    // Baseline text state used to capture character additions, backspaces, and IME events
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue("", TextRange.Zero))
    }
    val inputProcessor = remember { TerminalInputProcessor() }
    val hostView = LocalView.current
    val resetImeInput: () -> Unit = {
        textFieldValue = TextFieldValue("", TextRange.Zero)
        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
            ?.restartInput(hostView)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(activeEmulator.theme.defaultBg)
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val cols = max(20, (widthPx / charWidth).toInt())
        val rows = max(5, (heightPx / charHeight).toInt())

        LaunchedEffect(targetSession?.id ?: activeSessionId) {
            selectionStart = null
            selectionEnd = null
            inputProcessor.reset()
            textFieldValue = TextFieldValue("", TextRange.Zero)
        }

        LaunchedEffect(targetSession?.id, activeSessionId, cols, rows) {
            if (targetSession != null) {
                targetSession.updateTerminalSize(cols, rows)
            } else {
                terminalBridge.updateTerminalSize(cols, rows)
            }
        }

        val selStart = selectionStart
        val selEnd = selectionEnd
        val hasSelection = selStart != null && selEnd != null

        // Normalized linear selection bounds in buffer coordinates: (fromBufferR, fromC) <= (toBufferR, toC)
        val isStartFirst = remember(selStart, selEnd, cols) {
            if (selStart != null && selEnd != null) {
                (selStart.first.toLong() * cols + selStart.second) <= (selEnd.first.toLong() * cols + selEnd.second)
            } else {
                true
            }
        }

        val (fromBufferR, fromC, toBufferR, toC) = remember(selStart, selEnd, cols, isStartFirst) {
            if (selStart != null && selEnd != null) {
                if (isStartFirst) {
                    listOf(selStart.first, selStart.second, selEnd.first, selEnd.second)
                } else {
                    listOf(selEnd.first, selEnd.second, selStart.first, selStart.second)
                }
            } else {
                listOf(0, 0, 0, 0)
            }
        }

        val currentRows by rememberUpdatedState(rows)
        val currentHasSelection by rememberUpdatedState(hasSelection)
        val currentSelectionBounds by rememberUpdatedState(listOf(fromBufferR, fromC, toBufferR, toC))
        val currentClipboardManager by rememberUpdatedState(clipboardManager)
        val currentResetImeInput by rememberUpdatedState(resetImeInput)
        val currentOnOpenSearch by rememberUpdatedState(onOpenSearch)
        val currentOnLinkTapped by rememberUpdatedState(onLinkTapped)

        val searchMatchesByRow = remember(searchMatches) {
            searchMatches.groupBy { it.bufferRow }
        }
        val activeSearchMatch = searchMatches.getOrNull(activeSearchMatchIndex)

        DisposableEffect(context, terminalBridge, targetSession?.id, isFocusedPane) {
            if (!isFocusedPane) {
                return@DisposableEffect onDispose {}
            }
            val mainActivity = context.findMainActivity()
            mainActivity?.terminalKeyInterceptor = { nativeEvent ->
                val action = TerminalHardwareKeyHandler.resolveFromNativeKeyEvent(nativeEvent)
                if (action == TerminalHardwareKeyAction.PassThrough) {
                    false
                } else {
                    if (nativeEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                        when (action) {
                            is TerminalHardwareKeyAction.SendSequence -> {
                                sendInputToPane(action.sequence)
                                if (inputProcessor.lastText.isNotEmpty()) {
                                    inputProcessor.reset()
                                    currentResetImeInput()
                                }
                            }
                            TerminalHardwareKeyAction.Copy -> {
                                val bounds = currentSelectionBounds
                                val text = if (currentHasSelection) {
                                    activeEmulator.getSelectedText(bounds[0], bounds[1], bounds[2], bounds[3])
                                } else {
                                    activeEmulator.getVisibleText()
                                }
                                if (text.isNotEmpty()) {
                                    currentClipboardManager.setText(AnnotatedString(text))
                                }
                            }
                            TerminalHardwareKeyAction.Paste -> {
                                val clipText = currentClipboardManager.getText()?.text
                                if (!clipText.isNullOrEmpty()) {
                                    pasteToPane(clipText)
                                }
                            }
                            TerminalHardwareKeyAction.ScrollPageUp -> {
                                scrollUpPane(currentRows / 2)
                            }
                            TerminalHardwareKeyAction.ScrollPageDown -> {
                                scrollDownPane(currentRows / 2)
                            }
                            TerminalHardwareKeyAction.Search -> {
                                currentOnOpenSearch()
                            }
                            TerminalHardwareKeyAction.PassThrough -> Unit
                        }
                    }
                    // Consume both ACTION_DOWN and ACTION_UP so Android/MIUI PC Mode does not
                    // convert Escape/Back or Ctrl combos into Back navigation or focus loss.
                    true
                }
            }
            onDispose {
                if (mainActivity?.terminalKeyInterceptor != null) {
                    mainActivity.terminalKeyInterceptor = null
                }
            }
        }

        // Auto-scroll ticker when dragging a selection handle near the top or bottom edge of the terminal
        val isDraggingAnyHandle = isDraggingStartHandle || isDraggingEndHandle
        LaunchedEffect(isDraggingAnyHandle) {
            if (!isDraggingAnyHandle) return@LaunchedEffect
            while (isActive) {
                val y = activeDragPixelY
                val x = activeDragPixelX
                if (y >= 0f) {
                    val topThreshold = charHeight * 1.5f
                    val bottomThreshold = heightPx - charHeight * 1.5f

                    if (y < topThreshold && activeEmulator.scrollback.isNotEmpty()) {
                        scrollUpPane(1)
                        val screenR = (y / charHeight).toInt().coerceIn(0, rows - 1)
                        val newC = (x / charWidth).toInt().coerceIn(0, cols - 1)
                        val newBufferR = activeEmulator.screenToBufferRow(screenR)
                        if (isDraggingStartHandle) {
                            if (isStartFirst) selectionStart = Pair(newBufferR, newC) else selectionEnd = Pair(newBufferR, newC)
                        } else if (isDraggingEndHandle) {
                            if (isStartFirst) selectionEnd = Pair(newBufferR, newC) else selectionStart = Pair(newBufferR, newC)
                        }
                    } else if (y > bottomThreshold && activeEmulator.scrollOffset > 0) {
                        scrollDownPane(1)
                        val screenR = (y / charHeight).toInt().coerceIn(0, rows - 1)
                        val newC = (x / charWidth).toInt().coerceIn(0, cols - 1)
                        val newBufferR = activeEmulator.screenToBufferRow(screenR)
                        if (isDraggingStartHandle) {
                            if (isStartFirst) selectionStart = Pair(newBufferR, newC) else selectionEnd = Pair(newBufferR, newC)
                        } else if (isDraggingEndHandle) {
                            if (isStartFirst) selectionEnd = Pair(newBufferR, newC) else selectionStart = Pair(newBufferR, newC)
                        }
                    }
                }
                delay(100L)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerHoverIcon(PointerIcon.Text)
                .pointerInput(cols, rows) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (event.type == PointerEventType.Scroll) {
                                val change = event.changes.firstOrNull()
                                val delta = change?.scrollDelta?.y ?: 0f
                                if (delta != 0f) {
                                    change?.consume()
                                    val pos = change?.position ?: Offset.Zero
                                    val col = (pos.x / charWidth).toInt().coerceIn(0, cols - 1)
                                    val row = (pos.y / charHeight).toInt().coerceIn(0, rows - 1)
                                    val scrollUp = delta < 0f
                                    val absDelta = kotlin.math.abs(delta)
                                    val wheelSteps = max(1, kotlin.math.round(absDelta).toInt())
                                    val scrollbackLines = max(1, (absDelta * 2f).toInt())
                                    handleScrollPane(
                                        scrollUp,
                                        col,
                                        row,
                                        wheelSteps,
                                        scrollbackLines
                                    )
                                }
                            } else if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                val change = event.changes.firstOrNull()
                                val position = change?.position ?: Offset.Zero
                                change?.consume()
                                contextMenuOffset = position
                                showContextMenu = true
                            }
                        }
                    }
                }
                .pointerInput(cols, rows) {
                    // Direct smooth scrolling with vertical dragging
                    detectDragGestures(
                        onDragStart = {
                            accumulatedScrollY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            accumulatedScrollY += dragAmount.y
                            val threshold = charHeight * 0.75f
                            val dragCol = (change.position.x / charWidth).toInt().coerceIn(0, cols - 1)
                            val dragRow = (change.position.y / charHeight).toInt().coerceIn(0, rows - 1)
                            if (accumulatedScrollY > threshold) {
                                val lines = (accumulatedScrollY / charHeight).toInt().coerceAtLeast(1)
                                handleScrollPane(
                                    true,
                                    dragCol,
                                    dragRow,
                                    lines,
                                    lines
                                )
                                accumulatedScrollY %= charHeight
                            } else if (accumulatedScrollY < -threshold) {
                                val lines = (-accumulatedScrollY / charHeight).toInt().coerceAtLeast(1)
                                handleScrollPane(
                                    false,
                                    dragCol,
                                    dragRow,
                                    lines,
                                    lines
                                )
                                accumulatedScrollY %= charHeight
                            }
                        }
                    )
                }
                .pointerInput(cols, rows) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (selectionStart != null || selectionEnd != null) {
                                selectionStart = null
                                selectionEnd = null
                            } else {
                                val emulator = activeEmulator
                                val c = (offset.x / charWidth).toInt().coerceIn(0, cols - 1)
                                val r = (offset.y / charHeight).toInt().coerceIn(0, rows - 1)
                                val bRow = emulator.screenToBufferRow(r)
                                val rowChars = emulator.getRenderRow(r)
                                val rowStr = buildString(rowChars.size) {
                                    for (cell in rowChars) append(cell.ch)
                                }
                                val link = TerminalLinkDetector.findLinkAt(rowStr, c)
                                val isActivePromptRow = bRow == emulator.scrollback.size + emulator.cursorY
                                if (link != null && (link.type == TerminalLinkType.URL || (!emulator.inAltBuffer && !isActivePromptRow))) {
                                    onTapTerminal()
                                    currentOnLinkTapped(link)
                                    return@detectTapGestures
                                }
                            }
                            onTapTerminal()
                            focusRequester.requestFocus()
                            keyboardController?.show()
                        },
                        onLongPress = { offset ->
                            onTapTerminal()
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            val c = (offset.x / charWidth).toInt().coerceIn(0, cols - 1)
                            val r = (offset.y / charHeight).toInt().coerceIn(0, rows - 1)
                            val bufferR = activeEmulator.screenToBufferRow(r)
                            val wordRange = activeEmulator.getWordAtBuffer(bufferR, c)
                            selectionStart = Pair(bufferR, wordRange.first)
                            selectionEnd = Pair(bufferR, wordRange.second)
                        }
                    )
                }
        ) {
            // Invisible BasicTextField to capture all soft/physical keyboard inputs directly into PTY
            BasicTextField(
                value = textFieldValue,
                onValueChange = { newValue ->
                    val result = inputProcessor.onValueChange(
                        newText = newValue.text,
                        nowMs = SystemClock.uptimeMillis(),
                        isCtrlActive = isCtrlActive,
                        isAltActive = isAltActive,
                        modifyChar = TerminalBridge::getModifiedSequence
                    )
                    if (result.ptyOutput.isNotEmpty()) {
                        sendInputToPane(result.ptyOutput)
                    }
                    if (result.consumedModifiers) {
                        onConsumeModifiers()
                    }
                    if (result.shouldResetTextField) {
                        resetImeInput()
                    } else {
                        textFieldValue = newValue
                    }
                },
                modifier = Modifier
                    .size(1.dp)
                    .alpha(0.01f)
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        val isCtrlOrMeta = event.isCtrlPressed || event.isMetaPressed
                        if (isCtrlActive || isAltActive) {
                            val codePoint = event.utf16CodePoint
                            if (codePoint > 0 && !Character.isISOControl(codePoint)) {
                                if (targetSession != null) {
                                    targetSession.sendModifiedChar(codePoint.toChar(), isCtrlActive, isAltActive)
                                } else {
                                    terminalBridge.sendModifiedChar(codePoint.toChar(), isCtrlActive, isAltActive)
                                }
                                onConsumeModifiers()
                                inputProcessor.reset()
                                textFieldValue = TextFieldValue("", TextRange.Zero)
                                return@onPreviewKeyEvent true
                            }
                        }
                        when {
                            ((event.isCtrlPressed && event.isShiftPressed) || (event.isMetaPressed && !event.isCtrlPressed)) && event.key == Key.V -> {
                                val clipText = clipboardManager.getText()?.text
                                if (!clipText.isNullOrEmpty()) {
                                    pasteToPane(clipText)
                                }
                                true
                            }

                            isCtrlOrMeta && event.isShiftPressed && event.key == Key.C -> {
                                val text = if (hasSelection) {
                                    activeEmulator.getSelectedText(fromBufferR, fromC, toBufferR, toC)
                                } else {
                                    activeEmulator.getVisibleText()
                                }
                                if (text.isNotEmpty()) {
                                    clipboardManager.setText(AnnotatedString(text))
                                }
                                true
                            }

                            ((event.isCtrlPressed && event.isShiftPressed) || (event.isMetaPressed && !event.isCtrlPressed)) && event.key == Key.F -> {
                                currentOnOpenSearch()
                                true
                            }

                            event.key == Key.PageUp -> {
                                scrollUpPane(rows / 2)
                                true
                            }

                            event.key == Key.PageDown -> {
                                scrollDownPane(rows / 2)
                                true
                            }

                            event.key == Key.Enter -> {
                                val result = inputProcessor.onEnter(SystemClock.uptimeMillis())
                                if (result.ptyOutput.isNotEmpty()) {
                                    sendInputToPane(result.ptyOutput)
                                }
                                resetImeInput()
                                true
                            }

                            event.key == Key.Backspace -> {
                                val result = inputProcessor.onBackspace()
                                if (result.ptyOutput.isNotEmpty()) {
                                    sendInputToPane(result.ptyOutput)
                                }
                                val updated = result.updatedBufferText
                                textFieldValue = TextFieldValue(updated, TextRange(updated.length))
                                true
                            }

                            event.key == Key.Tab -> {
                                sendInputToPane("\t")
                                true
                            }

                            event.key == Key.Escape -> {
                                sendInputToPane("\u001B")
                                true
                            }

                            event.key == Key.DirectionUp -> {
                                sendInputToPane("\u001B[A")
                                true
                            }

                            event.key == Key.DirectionDown -> {
                                sendInputToPane("\u001B[B")
                                true
                            }

                            event.key == Key.DirectionLeft -> {
                                sendInputToPane("\u001B[D")
                                true
                            }

                            event.key == Key.DirectionRight -> {
                                sendInputToPane("\u001B[C")
                                true
                            }

                            else -> false
                        }
                    } else if (event.type == KeyEventType.KeyUp && event.key == Key.Escape) {
                        true
                    } else {
                        false
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(
                    onSend = {
                        val result = inputProcessor.onEnter(SystemClock.uptimeMillis())
                        if (result.ptyOutput.isNotEmpty()) {
                            sendInputToPane(result.ptyOutput)
                        }
                        resetImeInput()
                    },
                    onDone = {
                        val result = inputProcessor.onEnter(SystemClock.uptimeMillis())
                        if (result.ptyOutput.isNotEmpty()) {
                            sendInputToPane(result.ptyOutput)
                        }
                        resetImeInput()
                    },
                    onGo = {
                        val result = inputProcessor.onEnter(SystemClock.uptimeMillis())
                        if (result.ptyOutput.isNotEmpty()) {
                            sendInputToPane(result.ptyOutput)
                        }
                        resetImeInput()
                    }
                )
            )

            // Terminal Screen & Text Selection Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                @Suppress("UNUSED_VARIABLE")
                val sessionKey = activeSessionId
                @Suppress("UNUSED_VARIABLE")
                val renderTick = refreshTrigger

                val emulator = activeEmulator
                val theme = emulator.theme
                drawRect(color = theme.defaultBg)

                val curX = emulator.cursorX
                val curY = emulator.cursorY
                val cursorVisible = emulator.cursorVisible
                val isScrolledBack = emulator.scrollOffset > 0

                val renderRows = min(rows, emulator.rows)
                val nativeCanvas = drawContext.canvas.nativeCanvas

                for (r in 0 until renderRows) {
                    val rowY = r * charHeight
                    val rowChars = emulator.getRenderRow(r)
                    val actualCols = rowChars.size
                    val bRow = emulator.screenToBufferRow(r)
                    val rowMatches = searchMatchesByRow[bRow].orEmpty()
                    val rowText = buildString(actualCols) {
                        for (cell in rowChars) append(cell.ch)
                    }
                    val rowLinks = TerminalLinkDetector.findLinksInLine(rowText)

                    for (c in 0 until actualCols) {
                        val cell: TerminalChar = rowChars[c]
                        val cellX = c * charWidth

                        // Linear multi-line selection check across absolute buffer rows
                        val isSelected = hasSelection && when {
                            bRow < fromBufferR || bRow > toBufferR -> false
                            fromBufferR == toBufferR -> c in fromC..toC
                            bRow == fromBufferR -> c >= fromC
                            bRow == toBufferR -> c <= toC
                            else -> true
                        }
                        val isActiveMatch = activeSearchMatch != null &&
                            activeSearchMatch.bufferRow == bRow &&
                            c in activeSearchMatch.startCol..activeSearchMatch.endCol
                        val isSearchMatch = !isActiveMatch && rowMatches.any { c in it.startCol..it.endCol }
                        val isLinkCell = rowLinks.any {
                            c in it.startCol..it.endCol && (!emulator.inAltBuffer || it.type == TerminalLinkType.URL)
                        }

                        if (isSelected) {
                            paint.color = theme.selectionColor.toArgb()
                            nativeCanvas.drawRect(cellX, rowY, cellX + charWidth, rowY + charHeight, paint)
                        } else if (isActiveMatch) {
                            paint.color = Color(0xFFF59E0B).toArgb()
                            nativeCanvas.drawRect(cellX, rowY, cellX + charWidth, rowY + charHeight, paint)
                        } else if (isSearchMatch) {
                            paint.color = Color(0x66FBBF24).toArgb()
                            nativeCanvas.drawRect(cellX, rowY, cellX + charWidth, rowY + charHeight, paint)
                        } else if (cell.bgColor != Color.Transparent) {
                            paint.color = cell.bgColor.toArgb()
                            nativeCanvas.drawRect(cellX, rowY, cellX + charWidth, rowY + charHeight, paint)
                        }

                        if (!isScrolledBack && cursorVisible && r == curY && c == curX) {
                            paint.color = theme.cursorColor.toArgb()
                            nativeCanvas.drawRect(cellX, rowY, cellX + charWidth, rowY + charHeight, paint)
                            paint.color = theme.defaultBg.toArgb()
                        } else if (isActiveMatch) {
                            paint.color = Color(0xFF111827).toArgb()
                        } else if (isSelected) {
                            paint.color = theme.defaultFg.toArgb()
                        } else {
                            paint.color = cell.fgColor.toArgb()
                        }

                        paint.typeface = if (cell.bold) boldTypeface else selectedTypeface
                        paint.isFakeBoldText = false
                        paint.isUnderlineText = cell.underline || isLinkCell

                        if (!cell.isBlankSpace()) {
                            val charStr =
                                if (fontFamilyName == TerminalFonts.CYBER_GLYPHS && cell.codePoint <= 0xFFFF) {
                                    com.devwithzachary.completelinuxinstaller.theme.CyberGlyphs.transformChar(cell.ch)
                                } else {
                                    cell.displayText()
                                }

                            val useNerdFallback = nerdFontFallbackEnabled &&
                                nerdSymbolsTypeface != null &&
                                TerminalFonts.isNerdFontCodePoint(cell.codePoint) &&
                                !primaryGlyphSupport.getOrPut((cell.codePoint shl 1) or (if (cell.bold) 1 else 0)) {
                                    paint.hasGlyph(charStr)
                                }

                            if (useNerdFallback) {
                                paint.typeface = nerdSymbolsTypeface
                                val glyphW = paint.measureText(charStr)
                                if (glyphW > charWidth * 1.05f && glyphW > 0f) {
                                    paint.textScaleX = charWidth / glyphW
                                    nativeCanvas.drawText(
                                        charStr,
                                        cellX,
                                        rowY + baselineOffset,
                                        paint
                                    )
                                    paint.textScaleX = 1f
                                } else {
                                    nativeCanvas.drawText(
                                        charStr,
                                        cellX,
                                        rowY + baselineOffset,
                                        paint
                                    )
                                }
                            } else if (!isMono) {
                                val chCode = cell.codePoint
                                val charW = if (asciiCharWidths != null && chCode in 32..126) {
                                    if (cell.bold) asciiCharWidths[chCode + 128] else asciiCharWidths[chCode]
                                } else {
                                    paint.measureText(charStr)
                                }
                                if (charW > charWidth) {
                                    paint.textScaleX = charWidth / charW
                                    nativeCanvas.drawText(
                                        charStr,
                                        cellX,
                                        rowY + baselineOffset,
                                        paint
                                    )
                                    paint.textScaleX = 1f
                                } else {
                                    nativeCanvas.drawText(
                                        charStr,
                                        cellX,
                                        rowY + baselineOffset,
                                        paint
                                    )
                                }
                            } else {
                                nativeCanvas.drawText(
                                    charStr,
                                    cellX,
                                    rowY + baselineOffset,
                                    paint
                                )
                            }
                        }
                    }
                }
            }

            // Draggable Text Selection Handles
            if (hasSelection) {
                var dragStartAnchor by remember { mutableStateOf(Offset.Zero) }
                var dragEndAnchor by remember { mutableStateOf(Offset.Zero) }

                val startScreenR = activeEmulator.bufferToScreenRow(fromBufferR)
                val endScreenR = activeEmulator.bufferToScreenRow(toBufferR)

                // Start Selection Handle (top-left of selection)
                if (startScreenR in 0 until rows) {
                    val startHandlePos = Offset(fromC * charWidth, (startScreenR + 1) * charHeight)
                    TerminalSelectionHandle(
                        position = startHandlePos,
                        isStart = true,
                        viewportWidthPx = widthPx,
                        viewportHeightPx = heightPx,
                        onDragStart = {
                            dragStartAnchor = Offset(fromC * charWidth + charWidth * 0.5f, startScreenR * charHeight + charHeight * 0.5f)
                            activeDragPixelX = dragStartAnchor.x
                            activeDragPixelY = dragStartAnchor.y
                            isDraggingStartHandle = true
                        },
                        onDrag = { dragDelta ->
                            val curPixelX = dragStartAnchor.x + dragDelta.x
                            val curPixelY = dragStartAnchor.y + dragDelta.y
                            activeDragPixelX = curPixelX
                            activeDragPixelY = curPixelY
                            if (curPixelY < charHeight * 1.5f && activeEmulator.scrollback.isNotEmpty()) {
                                scrollUpPane(1)
                            } else if (curPixelY > heightPx - charHeight * 1.5f && activeEmulator.scrollOffset > 0) {
                                scrollDownPane(1)
                            }
                            val screenR = (curPixelY / charHeight).toInt().coerceIn(0, rows - 1)
                            val newC = (curPixelX / charWidth).toInt().coerceIn(0, cols - 1)
                            val newBufferR = activeEmulator.screenToBufferRow(screenR)
                            val currentTarget = if (isStartFirst) selectionStart else selectionEnd
                            if (currentTarget == null || currentTarget.first != newBufferR || currentTarget.second != newC) {
                                try { hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                if (isStartFirst) {
                                    selectionStart = Pair(newBufferR, newC)
                                } else {
                                    selectionEnd = Pair(newBufferR, newC)
                                }
                            }
                        },
                        onDragEnd = {
                            isDraggingStartHandle = false
                            activeDragPixelY = -1f
                        }
                    )
                }

                // End Selection Handle (bottom-right of selection)
                if (endScreenR in 0 until rows) {
                    val endHandlePos = Offset((toC + 1) * charWidth, (endScreenR + 1) * charHeight)
                    TerminalSelectionHandle(
                        position = endHandlePos,
                        isStart = false,
                        viewportWidthPx = widthPx,
                        viewportHeightPx = heightPx,
                        onDragStart = {
                            dragEndAnchor = Offset(toC * charWidth + charWidth * 0.5f, endScreenR * charHeight + charHeight * 0.5f)
                            activeDragPixelX = dragEndAnchor.x
                            activeDragPixelY = dragEndAnchor.y
                            isDraggingEndHandle = true
                        },
                        onDrag = { dragDelta ->
                            val curPixelX = dragEndAnchor.x + dragDelta.x
                            val curPixelY = dragEndAnchor.y + dragDelta.y
                            activeDragPixelX = curPixelX
                            activeDragPixelY = curPixelY
                            if (curPixelY < charHeight * 1.5f && activeEmulator.scrollback.isNotEmpty()) {
                                scrollUpPane(1)
                            } else if (curPixelY > heightPx - charHeight * 1.5f && activeEmulator.scrollOffset > 0) {
                                scrollDownPane(1)
                            }
                            val screenR = (curPixelY / charHeight).toInt().coerceIn(0, rows - 1)
                            val newC = (curPixelX / charWidth).toInt().coerceIn(0, cols - 1)
                            val newBufferR = activeEmulator.screenToBufferRow(screenR)
                            val currentTarget = if (isStartFirst) selectionEnd else selectionStart
                            if (currentTarget == null || currentTarget.first != newBufferR || currentTarget.second != newC) {
                                try { hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                if (isStartFirst) {
                                    selectionEnd = Pair(newBufferR, newC)
                                } else {
                                    selectionStart = Pair(newBufferR, newC)
                                }
                            }
                        },
                        onDragEnd = {
                            isDraggingEndHandle = false
                            activeDragPixelY = -1f
                        }
                    )
                }
            }

            // Floating Selection Toolbar
            AnimatedVisibility(
                visible = hasSelection,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Copy Selected Text
                        FilledTonalButton(
                            onClick = {
                                val s = selectionStart
                                val e = selectionEnd
                                if (s != null && e != null) {
                                    val text = activeEmulator.getSelectedText(s.first, s.second, e.first, e.second)
                                    if (text.isNotEmpty()) {
                                        clipboardManager.setText(AnnotatedString(text))
                                    }
                                }
                                selectionStart = null
                                selectionEnd = null
                                focusRequester.requestFocus()
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Copy Selection",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        // Select All Terminal Buffer Text
                        TextButton(
                            onClick = {
                                val total = activeEmulator.totalBufferRows
                                selectionStart = Pair(0, 0)
                                selectionEnd = Pair((total - 1).coerceAtLeast(0), cols - 1)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                Icons.Rounded.SelectAll,
                                contentDescription = "Select All",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Select All", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }

                        // Share Selected Text
                        IconButton(
                            onClick = {
                                val s = selectionStart
                                val e = selectionEnd
                                if (s != null && e != null) {
                                    val text = activeEmulator.getSelectedText(s.first, s.second, e.first, e.second)
                                    if (text.isNotEmpty()) {
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            putExtra(Intent.EXTRA_TEXT, text)
                                            type = "text/plain"
                                        }
                                        val shareIntent = Intent.createChooser(sendIntent, "Share Terminal Text")
                                        context.startActivity(shareIntent)
                                    }
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = "Share Selection",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        // Dismiss / Clear Selection
                        IconButton(
                            onClick = {
                                selectionStart = null
                                selectionEnd = null
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear Selection",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Floating "Scroll to Bottom" Button when scrolled up into history
            if (activeEmulator.scrollOffset > 0) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 16.dp, end = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .clickable {
                                if (targetSession != null) targetSession.scrollToBottom() else terminalBridge.scrollToBottom()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "Scroll to Bottom",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Scroll to Bottom (${activeEmulator.scrollOffset})",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Mouse Right-Click Context Menu
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            contextMenuOffset.x.toInt(),
                            contextMenuOffset.y.toInt()
                        )
                    }
                    .size(1.dp)
            ) {
                DropdownMenu(
                    expanded = showContextMenu,
                    onDismissRequest = { showContextMenu = false }
                ) {
                    val hasTextSelected = hasSelection
                    // Copy
                    DropdownMenuItem(
                        text = { Text("Copy") },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            showContextMenu = false
                            if (hasTextSelected) {
                                val text = activeEmulator.getSelectedText(fromBufferR, fromC, toBufferR, toC)
                                if (text.isNotEmpty()) {
                                    clipboardManager.setText(AnnotatedString(text))
                                }
                                selectionStart = null
                                selectionEnd = null
                            } else {
                                val text = activeEmulator.getVisibleText()
                                if (text.isNotEmpty()) {
                                    clipboardManager.setText(AnnotatedString(text))
                                }
                            }
                            focusRequester.requestFocus()
                        }
                    )
                    // Paste
                    val clipText = clipboardManager.getText()?.text
                    DropdownMenuItem(
                        text = { Text("Paste") },
                        enabled = !clipText.isNullOrEmpty(),
                        leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            showContextMenu = false
                            if (!clipText.isNullOrEmpty()) {
                                pasteToPane(clipText)
                            }
                            focusRequester.requestFocus()
                        }
                    )
                    HorizontalDivider()
                    // Select All
                    DropdownMenuItem(
                        text = { Text("Select All") },
                        leadingIcon = { Icon(Icons.Rounded.SelectAll, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            showContextMenu = false
                            val total = activeEmulator.totalBufferRows
                            selectionStart = Pair(0, 0)
                            selectionEnd = Pair((total - 1).coerceAtLeast(0), cols - 1)
                        }
                    )
                    // Clear Screen / Buffer
                    DropdownMenuItem(
                        text = { Text("Clear Buffer") },
                        leadingIcon = { Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            showContextMenu = false
                            if (targetSession != null) targetSession.clearTerminal() else terminalBridge.clearTerminal()
                            sendInputToPane("\u000c")
                            focusRequester.requestFocus()
                        }
                    )
                    // Reset Terminal
                    DropdownMenuItem(
                        text = { Text("Reset Terminal") },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            showContextMenu = false
                            sendInputToPane("\u001Bc")
                            focusRequester.requestFocus()
                        }
                    )
                }
            }
        }
    }
}

internal data class SelectionHandleLayout(
    val offsetX: Float,
    val offsetY: Float,
    val leanLeft: Boolean
)

internal fun computeSelectionHandleLayout(
    anchorX: Float,
    anchorY: Float,
    isStart: Boolean,
    handleSizePx: Float,
    viewportWidthPx: Float,
    viewportHeightPx: Float
): SelectionHandleLayout {
    val maxX = (viewportWidthPx - handleSizePx).coerceAtLeast(0f)
    val maxY = (viewportHeightPx - handleSizePx).coerceAtLeast(0f)
    val desiredX = anchorX - if (isStart) handleSizePx * 0.75f else handleSizePx * 0.25f
    val clampedX = desiredX.coerceIn(0f, maxX)
    val clampedY = anchorY.coerceIn(0f, maxY)
    val leanLeft = if (isStart) desiredX >= 0f else desiredX > maxX
    return SelectionHandleLayout(
        offsetX = clampedX,
        offsetY = clampedY,
        leanLeft = leanLeft
    )
}

/**
 * Draggable touch handle placed at the beginning or end of selected terminal text.
 */
@Composable
private fun TerminalSelectionHandle(
    position: Offset,
    isStart: Boolean,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    onDragStart: () -> Unit,
    onDrag: (dragDelta: Offset) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val handleTouchSize = 44.dp
    val handleTouchSizePx = with(LocalDensity.current) { handleTouchSize.toPx() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val layout = computeSelectionHandleLayout(
        anchorX = position.x,
        anchorY = position.y,
        isStart = isStart,
        handleSizePx = handleTouchSizePx,
        viewportWidthPx = viewportWidthPx,
        viewportHeightPx = viewportHeightPx
    )

    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    var dragAccumulated by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .offset(
                x = with(LocalDensity.current) { layout.offsetX.toDp() },
                y = with(LocalDensity.current) { layout.offsetY.toDp() }
            )
            .size(handleTouchSize)
            .pointerInput(isStart) {
                detectDragGestures(
                    onDragStart = {
                        dragAccumulated = Offset.Zero
                        currentOnDragStart()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragAccumulated += dragAmount
                        currentOnDrag(dragAccumulated)
                    },
                    onDragEnd = {
                        currentOnDragEnd()
                    },
                    onDragCancel = {
                        currentOnDragEnd()
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val radius = w * 0.32f
            val anchorX = if (layout.leanLeft) w * 0.75f else w * 0.25f
            val anchorY = 0f
            val circleCenterX = w * 0.5f
            val circleCenterY = h * 0.55f

            val path = Path().apply {
                if (layout.leanLeft) {
                    moveTo(anchorX, anchorY)
                    lineTo(anchorX, circleCenterY)
                    arcTo(
                        rect = Rect(circleCenterX - radius, circleCenterY - radius, circleCenterX + radius, circleCenterY + radius),
                        startAngleDegrees = 0f,
                        sweepAngleDegrees = 270f,
                        forceMoveTo = false
                    )
                    close()
                } else {
                    moveTo(anchorX, anchorY)
                    lineTo(anchorX, circleCenterY)
                    arcTo(
                        rect = Rect(circleCenterX - radius, circleCenterY - radius, circleCenterX + radius, circleCenterY + radius),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = -270f,
                        forceMoveTo = false
                    )
                    close()
                }
            }
            drawPath(path, color = primaryColor)
        }
    }
}

private tailrec fun Context.findMainActivity(): MainActivity? = when (this) {
    is MainActivity -> this
    is ContextWrapper -> baseContext.findMainActivity()
    else -> null
}
