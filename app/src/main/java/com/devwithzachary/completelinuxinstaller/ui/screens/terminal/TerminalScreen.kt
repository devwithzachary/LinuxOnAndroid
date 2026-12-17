package com.devwithzachary.completelinuxinstaller.ui.screens.terminal

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HorizontalSplit
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardHide
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devwithzachary.completelinuxinstaller.engine.TerminalBridge
import com.devwithzachary.completelinuxinstaller.model.ContainerInstance
import com.devwithzachary.completelinuxinstaller.ui.components.EditHotkeysDialog
import com.devwithzachary.completelinuxinstaller.ui.components.ExtraKeysRow
import com.devwithzachary.completelinuxinstaller.ui.components.FullscreenFloatingControls
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaBottomSheet
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaSegmentedGroup
import com.devwithzachary.completelinuxinstaller.ui.theme.LoaMonoTextStyle
import com.devwithzachary.completelinuxinstaller.ui.util.HotkeyManager
import com.devwithzachary.completelinuxinstaller.ui.util.handHover
import com.devwithzachary.completelinuxinstaller.ui.util.isHardwareKeyboardConnected
import com.devwithzachary.completelinuxinstaller.ui.util.onSecondaryClick
import com.devwithzachary.completelinuxinstaller.ui.util.rememberWindowSizeClass

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    terminalBridge: TerminalBridge,
    containers: List<ContainerInstance> = emptyList(),
    defaultContainerId: String = "ubuntu_default",
    onStartSession: () -> Unit,
    onStopSession: () -> Unit,
    onCreateTab: (containerId: String?, user: String?, title: String?) -> Unit = { _, _, _ -> },
    onSwitchTab: (sessionId: String) -> Unit = {},
    onCloseTab: (sessionId: String) -> Unit = {},
    onRenameTab: (sessionId: String, newTitle: String) -> Unit = { _, _ -> },
    defaultLoginUser: String = "root",
    fontSizeSp: Int = 13,
    fontFamilyName: String = TerminalFonts.DEFAULT_FONT,
    nerdFontFallbackEnabled: Boolean = true,
    isKeepScreenOnEnabled: Boolean = true,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val sessions by terminalBridge.sessions.collectAsStateWithLifecycle()
    val activeSessionId by terminalBridge.activeSessionId.collectAsStateWithLifecycle()
    val isRunning by terminalBridge.isRunning.collectAsStateWithLifecycle()
    val refreshTrigger by terminalBridge.refreshTrigger.collectAsStateWithLifecycle()

    val activeSession = sessions.find { it.id == activeSessionId } ?: sessions.firstOrNull()

    // Keep display awake during active sessions
    DisposableEffect(isKeepScreenOnEnabled, isRunning) {
        val shouldKeepScreenOn = isKeepScreenOnEnabled && isRunning
        if (shouldKeepScreenOn) {
            view.keepScreenOn = true
        }
        onDispose {
            if (shouldKeepScreenOn) {
                view.keepScreenOn = false
            }
        }
    }

    val window = remember(view) { (view.context as? Activity)?.window }
    val insetsController = remember(window, view) { window?.let { WindowCompat.getInsetsController(it, view) } }
    val headerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val isLightHeader = headerColor.luminance() > 0.5f

    @Suppress("DEPRECATION")
    DisposableEffect(window, insetsController, headerColor) {
        val prevStatusBarColor = window?.statusBarColor
        val prevLightStatusBars = insetsController?.isAppearanceLightStatusBars

        window?.statusBarColor = headerColor.toArgb()
        insetsController?.isAppearanceLightStatusBars = isLightHeader

        onDispose {
            if (window != null && prevStatusBarColor != null) {
                window.statusBarColor = prevStatusBarColor
            }
            if (insetsController != null && prevLightStatusBars != null) {
                insetsController.isAppearanceLightStatusBars = prevLightStatusBars
            }
        }
    }

    val focusRequester = remember { FocusRequester() }
    val secondaryFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val windowSizeClass = rememberWindowSizeClass()

    var splitMode by remember { mutableStateOf(TerminalSplitMode.NONE) }
    var splitRatio by remember { mutableFloatStateOf(0.5f) }
    var primaryPaneSessionId by remember { mutableStateOf<String?>(null) }
    var secondaryPaneSessionId by remember { mutableStateOf<String?>(null) }
    var focusedPaneIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(sessions, activeSessionId, splitMode) {
        if (splitMode != TerminalSplitMode.NONE) {
            val (pId, sId) = reconcileSplitSessions(
                sessionIds = sessions.map { it.id },
                primaryId = primaryPaneSessionId,
                secondaryId = secondaryPaneSessionId,
                activeId = activeSessionId
            )
            if (sId == null) {
                splitMode = TerminalSplitMode.NONE
                primaryPaneSessionId = pId
                secondaryPaneSessionId = null
                focusedPaneIndex = 0
            } else {
                primaryPaneSessionId = pId
                secondaryPaneSessionId = sId
            }
        }
    }

    val enterSplitMode: (TerminalSplitMode) -> Unit = { targetMode ->
        val pId = activeSessionId ?: sessions.firstOrNull()?.id
        primaryPaneSessionId = pId
        val existingOther = sessions.firstOrNull { it.id != pId }
        if (existingOther != null) {
            secondaryPaneSessionId = existingOther.id
        } else {
            val container = containers.find { it.id == defaultContainerId } ?: containers.firstOrNull()
            onCreateTab(container?.id, container?.defaultUser ?: defaultLoginUser, null)
        }
        focusedPaneIndex = 1
        splitMode = targetMode
    }

    var customHotkeys by remember { mutableStateOf(HotkeyManager.getHotkeys(context)) }
    var showEditHotkeysDialog by remember { mutableStateOf(false) }
    var showNewTabDialog by remember { mutableStateOf(false) }
    var showStopConfirmDialog by remember { mutableStateOf(false) }
    var showTerminalMenu by remember { mutableStateOf(false) }
    var sessionToRename by remember { mutableStateOf<Pair<String, String>?>(null) }
    val isHardwareKeyboard = isHardwareKeyboardConnected()
    var showExtraKeysOverride by remember { mutableStateOf<Boolean?>(null) }
    val showExtraKeys = showExtraKeysOverride ?: !isHardwareKeyboard
    var tabContextMenuSessionId by remember { mutableStateOf<String?>(null) }

    var isCtrlActive by remember { mutableStateOf(false) }
    var isAltActive by remember { mutableStateOf(false) }

    var isSearchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchIndex by remember { mutableIntStateOf(0) }
    var activeLinkMatch by remember { mutableStateOf<TerminalLinkMatch?>(null) }
    val searchFocusRequester = remember { FocusRequester() }

    val searchMatches = remember(searchQuery, refreshTrigger, activeSessionId, isSearchVisible) {
        if (isSearchVisible && searchQuery.isNotEmpty()) {
            terminalBridge.emulator.searchBuffer(searchQuery, ignoreCase = true)
        } else {
            emptyList()
        }
    }

    LaunchedEffect(searchQuery, isSearchVisible) {
        if (isSearchVisible && searchMatches.isNotEmpty()) {
            val latestIdx = searchMatches.lastIndex
            activeMatchIndex = latestIdx
            terminalBridge.scrollToBufferRow(searchMatches[latestIdx].bufferRow)
        } else {
            activeMatchIndex = 0
        }
    }

    LaunchedEffect(isSearchVisible) {
        if (isSearchVisible) {
            searchFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    val closeSearch: () -> Unit = {
        isSearchVisible = false
        searchQuery = ""
        activeMatchIndex = 0
        focusRequester.requestFocus()
    }

    LaunchedEffect(Unit) {
        if (sessions.isEmpty()) {
            onStartSession()
        }
        focusRequester.requestFocus()
    }

    BackHandler(enabled = activeLinkMatch != null || isSearchVisible || isFullscreen) {
        when {
            activeLinkMatch != null -> activeLinkMatch = null
            isSearchVisible -> closeSearch()
            isFullscreen -> onToggleFullscreen()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
    ) {
        if (!isFullscreen) {
            // Terminal Top Action Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = headerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    color = if (isRunning) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    shape = CircleShape
                                )
                        )
                        val promptSymbol = if (defaultLoginUser == "root") "#" else "$"
                        val activeTitle = activeSession?.let { it.title.value } ?: "Terminal"
                        Text(
                            text = if (isRunning) "$activeTitle $promptSymbol" else "$activeTitle (Stopped)",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = LoaMonoTextStyle.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .handHover()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Keyboard,
                                    contentDescription = "Show Keyboard",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            if (windowSizeClass.isMediumOrExpanded) {
                                IconButton(
                                    onClick = {
                                        if (splitMode == TerminalSplitMode.NONE) {
                                            enterSplitMode(defaultSplitModeForWidth(true))
                                        } else {
                                            splitMode = TerminalSplitMode.NONE
                                            focusedPaneIndex = 0
                                        }
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .handHover()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerticalSplit,
                                        contentDescription = if (splitMode == TerminalSplitMode.NONE) "Split Pane" else "Close Split Pane",
                                        tint = if (splitMode != TerminalSplitMode.NONE) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onToggleFullscreen,
                                modifier = Modifier
                                    .size(36.dp)
                                    .handHover()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fullscreen,
                                    contentDescription = "Enter Full Screen",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { showTerminalMenu = true },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .handHover()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Terminal Options",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showTerminalMenu,
                                    onDismissRequest = { showTerminalMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Find in Terminal") },
                                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                        onClick = {
                                            showTerminalMenu = false
                                            isSearchVisible = true
                                        }
                                    )
                                    if (splitMode == TerminalSplitMode.NONE) {
                                        DropdownMenuItem(
                                            text = { Text("Split Pane") },
                                            leadingIcon = { Icon(Icons.Rounded.VerticalSplit, contentDescription = null) },
                                            onClick = {
                                                showTerminalMenu = false
                                                enterSplitMode(defaultSplitModeForWidth(windowSizeClass.isMediumOrExpanded))
                                            }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (splitMode == TerminalSplitMode.HORIZONTAL) {
                                                        "Stack Panes Vertically"
                                                    } else {
                                                        "Split Panes Side-by-Side"
                                                    }
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (splitMode == TerminalSplitMode.HORIZONTAL) {
                                                        Icons.Rounded.HorizontalSplit
                                                    } else {
                                                        Icons.Rounded.VerticalSplit
                                                    },
                                                    contentDescription = null
                                                )
                                            },
                                            onClick = {
                                                showTerminalMenu = false
                                                splitMode = if (splitMode == TerminalSplitMode.HORIZONTAL) {
                                                    TerminalSplitMode.VERTICAL
                                                } else {
                                                    TerminalSplitMode.HORIZONTAL
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Close Split Pane") },
                                            leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                                            onClick = {
                                                showTerminalMenu = false
                                                splitMode = TerminalSplitMode.NONE
                                                focusedPaneIndex = 0
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Paste Clipboard") },
                                        leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null) },
                                        onClick = {
                                            showTerminalMenu = false
                                            val clipText = clipboardManager.getText()?.text
                                            if (!clipText.isNullOrEmpty()) {
                                                terminalBridge.pasteText(clipText)
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (showExtraKeys) "Hide On-screen Keys" else "Show On-screen Keys")
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (showExtraKeys) Icons.Rounded.KeyboardHide else Icons.Rounded.KeyboardArrowUp,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            showTerminalMenu = false
                                            showExtraKeysOverride = !showExtraKeys
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Edit Hotkeys") },
                                        leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                                        onClick = {
                                            showTerminalMenu = false
                                            showEditHotkeysDialog = true
                                        }
                                    )
                                    HorizontalDivider()
                                    if (isRunning) {
                                        DropdownMenuItem(
                                            text = { Text("Stop Terminal", color = MaterialTheme.colorScheme.error) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Stop,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            },
                                            onClick = {
                                                showTerminalMenu = false
                                                showStopConfirmDialog = true
                                            }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text("Start Terminal", color = MaterialTheme.colorScheme.primary) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            },
                                            onClick = {
                                                showTerminalMenu = false
                                                onStartSession()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Tab Strip for Multiple Concurrent Terminal Windows
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(sessions, key = { it.id }) { session ->
                                val isSelected = session.id == activeSessionId
                                val sessionRunning by session.isRunning.collectAsStateWithLifecycle()
                                val sessionTitle by session.title.collectAsStateWithLifecycle()

                                val tabContainerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                                val tabContentColor = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }

                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = tabContainerColor,
                                        contentColor = tabContentColor,
                                        tonalElevation = 0.dp,
                                        shadowElevation = 0.dp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .handHover()
                                            .combinedClickable(
                                                onClick = {
                                                    if (splitMode != TerminalSplitMode.NONE) {
                                                        if (session.id == primaryPaneSessionId) {
                                                            focusedPaneIndex = 0
                                                        } else if (session.id == secondaryPaneSessionId) {
                                                            focusedPaneIndex = 1
                                                        } else if (focusedPaneIndex == 0) {
                                                            primaryPaneSessionId = session.id
                                                        } else {
                                                            secondaryPaneSessionId = session.id
                                                        }
                                                    }
                                                    onSwitchTab(session.id)
                                                    terminalBridge.switchActiveSession(session.id)
                                                    if (splitMode != TerminalSplitMode.NONE && focusedPaneIndex == 1) {
                                                        secondaryFocusRequester.requestFocus()
                                                    } else {
                                                        focusRequester.requestFocus()
                                                    }
                                                },
                                                onLongClick = {
                                                    tabContextMenuSessionId = session.id
                                                }
                                            )
                                            .onSecondaryClick {
                                                tabContextMenuSessionId = session.id
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .background(
                                                        color = if (sessionRunning) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.outline
                                                        },
                                                        shape = CircleShape
                                                    )
                                            )

                                            Text(
                                                text = sessionTitle,
                                                color = tabContentColor,
                                                style = LoaMonoTextStyle.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                maxLines = 1
                                            )

                                            IconButton(
                                                onClick = {
                                                    onCloseTab(session.id)
                                                    terminalBridge.closeSession(session.id)
                                                },
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .handHover()
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Close $sessionTitle",
                                                    tint = tabContentColor,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = tabContextMenuSessionId == session.id,
                                        onDismissRequest = { tabContextMenuSessionId = null }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Rename Tab") },
                                            onClick = {
                                                tabContextMenuSessionId = null
                                                sessionToRename = Pair(session.id, sessionTitle)
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Edit, contentDescription = null)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Close Tab") },
                                            onClick = {
                                                tabContextMenuSessionId = null
                                                onCloseTab(session.id)
                                                terminalBridge.closeSession(session.id)
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Close, contentDescription = null)
                                            }
                                        )
                                        if (sessions.size > 1) {
                                            HorizontalDivider()
                                            DropdownMenuItem(
                                                text = { Text("Close Other Tabs") },
                                                onClick = {
                                                    tabContextMenuSessionId = null
                                                    sessions.filter { it.id != session.id }.forEach { other ->
                                                        onCloseTab(other.id)
                                                        terminalBridge.closeSession(other.id)
                                                    }
                                                },
                                                leadingIcon = {
                                                    Icon(Icons.Rounded.Close, contentDescription = null)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Surface(
                            onClick = {
                                if (containers.size > 1) {
                                    showNewTabDialog = true
                                } else {
                                    val container = containers.find { it.id == defaultContainerId } ?: containers.firstOrNull()
                                    onCreateTab(container?.id, container?.defaultUser ?: defaultLoginUser, null)
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .size(30.dp)
                                .handHover()
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New Terminal Tab",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        // In-Terminal Search Bar
        if (isSearchVisible) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isFullscreen) Modifier.statusBarsPadding() else Modifier)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = LoaMonoTextStyle.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (searchMatches.isNotEmpty()) {
                                    val prevIdx = if (activeMatchIndex <= 0) searchMatches.lastIndex else activeMatchIndex - 1
                                    activeMatchIndex = prevIdx
                                    terminalBridge.scrollToBufferRow(searchMatches[prevIdx].bufferRow)
                                }
                            }
                        ),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Find in terminal...",
                                        style = LoaMonoTextStyle.copy(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 13.sp
                                        )
                                    )
                                }
                                innerTextField()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(searchFocusRequester)
                    )
                    val countText = if (searchMatches.isEmpty()) {
                        "0/0"
                    } else {
                        "${(activeMatchIndex.coerceIn(0, searchMatches.lastIndex)) + 1}/${searchMatches.size}"
                    }
                    Text(
                        text = countText,
                        style = LoaMonoTextStyle.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(
                        onClick = {
                            if (searchMatches.isNotEmpty()) {
                                val prevIdx = if (activeMatchIndex <= 0) searchMatches.lastIndex else activeMatchIndex - 1
                                activeMatchIndex = prevIdx
                                terminalBridge.scrollToBufferRow(searchMatches[prevIdx].bufferRow)
                            }
                        },
                        enabled = searchMatches.isNotEmpty(),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Previous Match",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            if (searchMatches.isNotEmpty()) {
                                val nextIdx = (activeMatchIndex + 1) % searchMatches.size
                                activeMatchIndex = nextIdx
                                terminalBridge.scrollToBufferRow(searchMatches[nextIdx].bufferRow)
                            }
                        },
                        enabled = searchMatches.isNotEmpty(),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Next Match",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = closeSearch,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Full Interactive Direct-Typing Terminal Window
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(terminalBridge.emulator.theme.defaultBg)
        ) {
            val primarySession = sessions.find { it.id == primaryPaneSessionId }
            val secondarySession = sessions.find { it.id == secondaryPaneSessionId }
            val canRenderSplit = splitMode != TerminalSplitMode.NONE &&
                primarySession != null &&
                secondarySession != null &&
                primarySession.id != secondarySession.id

            if (canRenderSplit) {
                val pSession = primarySession!!
                val sSession = secondarySession!!
                val pRefresh by pSession.refreshTrigger.collectAsStateWithLifecycle()
                val sRefresh by sSession.refreshTrigger.collectAsStateWithLifecycle()
                val pTitle by pSession.title.collectAsStateWithLifecycle()
                val sTitle by sSession.title.collectAsStateWithLifecycle()
                val pRunning by pSession.isRunning.collectAsStateWithLifecycle()
                val sRunning by sSession.isRunning.collectAsStateWithLifecycle()
                val density = LocalDensity.current

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier)
                ) {
                    val containerWidthPx = with(density) { maxWidth.toPx() }
                    val containerHeightPx = with(density) { maxHeight.toPx() }
                    val isHorizontal = splitMode == TerminalSplitMode.HORIZONTAL

                    val renderPrimaryPane: @Composable (Modifier) -> Unit = { paneMod ->
                        val isFocused = focusedPaneIndex == 0
                        Column(modifier = paneMod) {
                            SplitPaneHeader(
                                title = pTitle,
                                isRunning = pRunning,
                                isFocused = isFocused,
                                onSelect = {
                                    focusedPaneIndex = 0
                                    terminalBridge.switchActiveSession(pSession.id)
                                    focusRequester.requestFocus()
                                },
                                onCloseSplit = {
                                    splitMode = TerminalSplitMode.NONE
                                    focusedPaneIndex = 0
                                    terminalBridge.switchActiveSession(sSession.id)
                                }
                            )
                            FullTerminalView(
                                terminalBridge = terminalBridge,
                                session = pSession,
                                isFocusedPane = isFocused,
                                activeSessionId = pSession.id,
                                refreshTrigger = pRefresh,
                                focusRequester = focusRequester,
                                onTapTerminal = {
                                    activeLinkMatch = null
                                    focusedPaneIndex = 0
                                    terminalBridge.switchActiveSession(pSession.id)
                                },
                                isCtrlActive = isCtrlActive,
                                isAltActive = isAltActive,
                                onConsumeModifiers = {
                                    isCtrlActive = false
                                    isAltActive = false
                                },
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                fontSizeSp = fontSizeSp,
                                fontFamilyName = fontFamilyName,
                                nerdFontFallbackEnabled = nerdFontFallbackEnabled,
                                searchMatches = if (activeSessionId == pSession.id) searchMatches else emptyList(),
                                activeSearchMatchIndex = if (activeSessionId == pSession.id && searchMatches.isNotEmpty()) {
                                    activeMatchIndex.coerceIn(0, searchMatches.lastIndex)
                                } else -1,
                                onOpenSearch = { isSearchVisible = true },
                                onLinkTapped = { link -> activeLinkMatch = link }
                            )
                        }
                    }

                    val renderSecondaryPane: @Composable (Modifier) -> Unit = { paneMod ->
                        val isFocused = focusedPaneIndex == 1
                        Column(modifier = paneMod) {
                            SplitPaneHeader(
                                title = sTitle,
                                isRunning = sRunning,
                                isFocused = isFocused,
                                onSelect = {
                                    focusedPaneIndex = 1
                                    terminalBridge.switchActiveSession(sSession.id)
                                    secondaryFocusRequester.requestFocus()
                                },
                                onCloseSplit = {
                                    splitMode = TerminalSplitMode.NONE
                                    focusedPaneIndex = 0
                                    terminalBridge.switchActiveSession(pSession.id)
                                }
                            )
                            FullTerminalView(
                                terminalBridge = terminalBridge,
                                session = sSession,
                                isFocusedPane = isFocused,
                                activeSessionId = sSession.id,
                                refreshTrigger = sRefresh,
                                focusRequester = secondaryFocusRequester,
                                onTapTerminal = {
                                    activeLinkMatch = null
                                    focusedPaneIndex = 1
                                    terminalBridge.switchActiveSession(sSession.id)
                                },
                                isCtrlActive = isCtrlActive,
                                isAltActive = isAltActive,
                                onConsumeModifiers = {
                                    isCtrlActive = false
                                    isAltActive = false
                                },
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                fontSizeSp = fontSizeSp,
                                fontFamilyName = fontFamilyName,
                                nerdFontFallbackEnabled = nerdFontFallbackEnabled,
                                searchMatches = if (activeSessionId == sSession.id) searchMatches else emptyList(),
                                activeSearchMatchIndex = if (activeSessionId == sSession.id && searchMatches.isNotEmpty()) {
                                    activeMatchIndex.coerceIn(0, searchMatches.lastIndex)
                                } else -1,
                                onOpenSearch = { isSearchVisible = true },
                                onLinkTapped = { link -> activeLinkMatch = link }
                            )
                        }
                    }

                    val dividerModifier = if (isHorizontal) {
                        Modifier
                            .width(8.dp)
                            .fillMaxHeight()
                    } else {
                        Modifier
                            .height(8.dp)
                            .fillMaxWidth()
                    }

                    val renderDivider: @Composable () -> Unit = {
                        Box(
                            modifier = dividerModifier
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .pointerInput(splitMode, containerWidthPx, containerHeightPx) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val delta = if (isHorizontal) dragAmount.x else dragAmount.y
                                        val total = if (isHorizontal) containerWidthPx else containerHeightPx
                                        splitRatio = adjustSplitRatio(splitRatio, delta, total)
                                    }
                                }
                                .pointerInput(Unit) {
                                    detectTapGestures(onDoubleTap = { splitRatio = 0.5f })
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .then(
                                        if (isHorizontal) Modifier.width(3.dp).height(32.dp)
                                        else Modifier.width(32.dp).height(3.dp)
                                    )
                                    .background(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }

                    if (isHorizontal) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            renderPrimaryPane(Modifier.weight(splitRatio).fillMaxHeight())
                            renderDivider()
                            renderSecondaryPane(Modifier.weight(1f - splitRatio).fillMaxHeight())
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxSize()) {
                            renderPrimaryPane(Modifier.weight(splitRatio).fillMaxWidth())
                            renderDivider()
                            renderSecondaryPane(Modifier.weight(1f - splitRatio).fillMaxWidth())
                        }
                    }
                }
            } else {
                FullTerminalView(
                    terminalBridge = terminalBridge,
                    activeSessionId = activeSessionId,
                    refreshTrigger = refreshTrigger,
                    focusRequester = focusRequester,
                    onTapTerminal = {
                        activeLinkMatch = null
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    },
                    isCtrlActive = isCtrlActive,
                    isAltActive = isAltActive,
                    onConsumeModifiers = {
                        isCtrlActive = false
                        isAltActive = false
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isFullscreen) Modifier.displayCutoutPadding() else Modifier),
                    fontSizeSp = fontSizeSp,
                    fontFamilyName = fontFamilyName,
                    nerdFontFallbackEnabled = nerdFontFallbackEnabled,
                    searchMatches = searchMatches,
                    activeSearchMatchIndex = if (searchMatches.isNotEmpty()) activeMatchIndex.coerceIn(0, searchMatches.lastIndex) else -1,
                    onOpenSearch = { isSearchVisible = true },
                    onLinkTapped = { link -> activeLinkMatch = link }
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = activeLinkMatch != null,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .displayCutoutPadding()
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp)
            ) {
                activeLinkMatch?.let { link ->
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = link.text,
                                style = LoaMonoTextStyle.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 180.dp)
                            )
                            if (link.type == TerminalLinkType.URL) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.text)))
                                        }
                                        activeLinkMatch = null
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Open", fontSize = 12.sp)
                                }
                            } else {
                                TextButton(
                                    onClick = {
                                        terminalBridge.pasteText(link.text)
                                        activeLinkMatch = null
                                        focusRequester.requestFocus()
                                    }
                                ) {
                                    Text("Insert", fontSize = 12.sp)
                                }
                            }
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(link.text))
                                    activeLinkMatch = null
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Link",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = { activeLinkMatch = null },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (isFullscreen) {
                FullscreenFloatingControls(
                    isQuickKeysVisible = showExtraKeys,
                    onToggleQuickKeys = { showExtraKeysOverride = !showExtraKeys },
                    onToggleKeyboard = {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    },
                    onExitFullscreen = onToggleFullscreen,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .displayCutoutPadding()
                        .padding(8.dp)
                )
            }
        }

        // Touch Navigation & Quick Command Keys Ribbon (Positioned directly above keyboard)
        if (showExtraKeys) {
            ExtraKeysRow(
                keys = customHotkeys,
                onPaste = {
                    val clipText = clipboardManager.getText()?.text
                    if (!clipText.isNullOrEmpty()) {
                        terminalBridge.pasteText(clipText)
                    }
                },
                isCtrlActive = isCtrlActive,
                onToggleCtrl = {
                    isCtrlActive = !isCtrlActive
                    focusRequester.requestFocus()
                    keyboardController?.show()
                },
                isAltActive = isAltActive,
                onToggleAlt = {
                    isAltActive = !isAltActive
                    focusRequester.requestFocus()
                    keyboardController?.show()
                },
                onKeyClick = { key ->
                    if (key == "Paste") {
                        val clipText = clipboardManager.getText()?.text
                        if (!clipText.isNullOrEmpty()) {
                            terminalBridge.pasteText(clipText)
                        }
                    } else {
                        if (isCtrlActive || isAltActive) {
                            if (key.length == 1) {
                                terminalBridge.sendModifiedChar(key[0], isCtrlActive, isAltActive)
                            } else {
                                terminalBridge.sendKeyShortcut(key)
                            }
                            isCtrlActive = false
                            isAltActive = false
                        } else {
                            terminalBridge.sendKeyShortcut(key)
                        }
                    }
                }
            )
        }
    }

    // New Tab Selector Sheet
    if (showNewTabDialog) {
        LoaBottomSheet(
            onDismissRequest = { showNewTabDialog = false },
            title = "Open New Terminal Tab",
            subtitle = "Select container rootfs for this session"
        ) {
            LoaSegmentedGroup {
                containers.forEach { container ->
                    item { shape ->
                        Surface(
                            onClick = {
                                showNewTabDialog = false
                                onCreateTab(
                                    container.id,
                                    container.defaultUser,
                                    "${container.name} (${sessionTabCount(sessions, container.id) + 1})"
                                )
                            },
                            shape = shape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(container.colorHex))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = container.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = container.distroName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                TextButton(
                    onClick = { showNewTabDialog = false },
                    modifier = Modifier.widthIn(max = 320.dp)
                ) {
                    Text("Cancel")
                }
            }
        }
    }

    // Rename Tab Dialog
    sessionToRename?.let { (sessionId, currentTitle) ->
        var newTitleText by remember { mutableStateOf(currentTitle) }
        AlertDialog(
            onDismissRequest = { sessionToRename = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            iconContentColor = MaterialTheme.colorScheme.primary,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null
                )
            },
            title = {
                Text(
                    text = "Rename Tab",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                OutlinedTextField(
                    value = newTitleText,
                    onValueChange = { newTitleText = it },
                    label = { Text("Tab Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newTitleText.isNotBlank()) {
                        onRenameTab(sessionId, newTitleText.trim())
                        terminalBridge.renameSession(sessionId, newTitleText.trim())
                    }
                    sessionToRename = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionToRename = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showStopConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showStopConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            iconContentColor = MaterialTheme.colorScheme.error,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.StopCircle,
                    contentDescription = null
                )
            },
            title = {
                Text(
                    text = "Stop Terminal Session?",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to stop the active terminal session? Any running commands or processes will be terminated.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStopConfirmDialog = false
                        isCtrlActive = false
                        isAltActive = false
                        onStopSession()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Stop Session")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEditHotkeysDialog) {
        EditHotkeysDialog(
            currentHotkeys = customHotkeys,
            onSaveHotkeys = { updatedList ->
                HotkeyManager.saveHotkeys(context, updatedList)
                customHotkeys = updatedList
            },
            onResetDefaults = {
                val defaults = HotkeyManager.resetHotkeys(context)
                customHotkeys = defaults
            },
            onDismiss = { showEditHotkeysDialog = false }
        )
    }
}

private fun sessionTabCount(
    sessions: List<com.devwithzachary.completelinuxinstaller.engine.TerminalSession>,
    containerId: String
): Int {
    return sessions.count { it.containerId == containerId }
}

@Composable
private fun SplitPaneHeader(
    title: String,
    isRunning: Boolean,
    isFocused: Boolean,
    onSelect: () -> Unit,
    onCloseSplit: () -> Unit
) {
    Surface(
        color = if (isFocused) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            color = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        )
                )
                Text(
                    text = title,
                    style = LoaMonoTextStyle.copy(
                        fontSize = 11.sp,
                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (isFocused) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onCloseSplit,
                    modifier = Modifier
                        .size(20.dp)
                        .handHover()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Split Pane",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
