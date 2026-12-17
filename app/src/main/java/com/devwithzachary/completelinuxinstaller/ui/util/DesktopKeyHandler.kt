package com.devwithzachary.completelinuxinstaller.ui.util

import androidx.compose.ui.input.key.*
import com.devwithzachary.completelinuxinstaller.ui.AppScreen

object DesktopKeyHandler {

    /**
     * Checks if a KeyEvent matches a global desktop navigation shortcut.
     * Returns the target AppScreen if matched, or null otherwise.
     */
    fun handleGlobalShortcut(
        event: KeyEvent,
        onNavigate: (AppScreen) -> Unit,
        onNewTerminalTab: () -> Unit = {},
        onCloseTerminalTab: () -> Unit = {},
        onNextTerminalTab: () -> Unit = {},
        onPrevTerminalTab: () -> Unit = {},
        onToggleFullscreen: () -> Unit = {},
        currentScreen: AppScreen
    ): Boolean {
        if (event.type != KeyEventType.KeyDown) return false

        val isCtrl = event.isCtrlPressed || event.isMetaPressed
        val isAlt = event.isAltPressed
        val isShift = event.isShiftPressed

        // Universal Linux shortcut: Ctrl+Alt+T -> Open Terminal from any screen
        if (isCtrl && isAlt && event.key == Key.T) {
            onNavigate(AppScreen.TERMINAL)
            return true
        }

        // Universal shortcut: Ctrl+Alt+D -> Open Desktop from any screen
        if (isCtrl && isAlt && event.key == Key.D) {
            onNavigate(AppScreen.DESKTOP)
            return true
        }

        // Ctrl+Alt+F -> Toggle Full-Screen Mode on Terminal or Desktop
        if (isCtrl && isAlt && event.key == Key.F &&
            (currentScreen == AppScreen.TERMINAL || currentScreen == AppScreen.DESKTOP)
        ) {
            onToggleFullscreen()
            return true
        }

        // Screen shortcuts: Alt+1..5 (or Ctrl+1..5 when not in terminal to avoid clash)
        if (isAlt || (!isCtrl && isAlt)) {
            when (event.key) {
                Key.One, Key.NumPad1 -> {
                    onNavigate(AppScreen.DASHBOARD)
                    return true
                }
                Key.Two, Key.NumPad2 -> {
                    onNavigate(AppScreen.TERMINAL)
                    return true
                }
                Key.Three, Key.NumPad3 -> {
                    onNavigate(AppScreen.DESKTOP)
                    return true
                }
                Key.Four, Key.NumPad4 -> {
                    onNavigate(AppScreen.SETTINGS)
                    return true
                }
                Key.Five, Key.NumPad5 -> {
                    onNavigate(AppScreen.ABOUT)
                    return true
                }
            }
        }

        // Ctrl + Comma -> Settings
        if (isCtrl && event.key == Key.Comma) {
            onNavigate(AppScreen.SETTINGS)
            return true
        }

        // Terminal tab management shortcuts
        if (currentScreen == AppScreen.TERMINAL) {
            // Ctrl+Shift+T or Meta+T -> New Tab (leave bare Ctrl+T free for terminal apps)
            if ((isCtrl && isShift && event.key == Key.T) || (event.isMetaPressed && !event.isCtrlPressed && !isShift && event.key == Key.T && !isAlt)) {
                onNewTerminalTab()
                return true
            }
            // Ctrl+Shift+W -> Close Tab
            if (isCtrl && isShift && event.key == Key.W) {
                onCloseTerminalTab()
                return true
            }
            // Ctrl+Tab -> Next Tab; Ctrl+Shift+Tab -> Prev Tab
            if (isCtrl && event.key == Key.Tab) {
                if (isShift) onPrevTerminalTab() else onNextTerminalTab()
                return true
            }
        }

        return false
    }
}
