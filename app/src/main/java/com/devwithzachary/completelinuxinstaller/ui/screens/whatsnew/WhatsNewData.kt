package com.devwithzachary.completelinuxinstaller.ui.screens.whatsnew

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.ui.graphics.vector.ImageVector

data class WhatsNewFeature(
    val badge: String,
    val title: String,
    val summary: String,
    val stepsToFind: List<String>,
    val icon: ImageVector,
    val isBetaBadge: Boolean = false
)

data class WhatsNewRelease(
    val versionKey: String,
    val displayVersion: String,
    val headline: String,
    val subtitle: String,
    val features: List<WhatsNewFeature>
)

object WhatsNewLogic {
    fun shouldAutoShowWhatsNew(
        isEnabled: Boolean,
        lastSeenVersion: String,
        currentVersionKey: String = CURRENT_WHATS_NEW_RELEASE.versionKey
    ): Boolean {
        return isEnabled && lastSeenVersion != currentVersionKey
    }
}

val CURRENT_WHATS_NEW_RELEASE: WhatsNewRelease = WhatsNewRelease(
    versionKey = "1.11.0",
    displayVersion = "v1.11.0",
    headline = "Terminal Power Features & Container Tools",
    subtitle = "Welcome to LinuxOnAndroid 1.11.0. Here is what is new in this release.",
    features = listOf(
        WhatsNewFeature(
            badge = "NEW",
            title = "Full-Screen Mode & Curved-Screen Buffer",
            summary = "Hide system bars and app chrome in both Terminal and Desktop sessions, with a compact floating exit button and a corner buffer for curved displays.",
            stepsToFind = listOf(
                "Tap the Fullscreen icon in the Terminal or Desktop top bar (or press Ctrl+Alt+F).",
                "Open the Desktop overflow menu or Settings to set a Screen Corner Buffer for curved screens."
            ),
            icon = Icons.Rounded.Fullscreen
        ),
        WhatsNewFeature(
            badge = "NEW",
            title = "Terminal Search, Tappable Links & Split Panes",
            summary = "Search scrollback history, tap URLs or file paths directly in terminal output, and work in two terminal sessions side by side or stacked.",
            stepsToFind = listOf(
                "Press Ctrl+Shift+F or open the Terminal overflow menu and tap Find in Terminal.",
                "Tap Split Pane in the Terminal top bar to open a second pane and drag the divider to resize."
            ),
            icon = Icons.Rounded.Splitscreen
        ),
        WhatsNewFeature(
            badge = "NEW",
            title = "16 Terminal Themes & Nerd Font Support",
            summary = "Choose from 16 built-in themes, create or import/export custom palettes, render Powerline and Nerd Font icons out of the box, or import your own font files.",
            stepsToFind = listOf(
                "Open Settings -> Appearance to browse all 16 themes and import/export JSON or Termux palettes.",
                "Toggle Nerd Font Icons or tap Import .ttf/.otf under Terminal Font Family."
            ),
            icon = Icons.Rounded.Palette
        ),
        WhatsNewFeature(
            badge = "NEW",
            title = "Custom RootFS Import & Container Cloning",
            summary = "Import your own tar.gz, tar.xz, or tar Linux rootfs archives in the Setup Wizard, or clone an existing container before trying risky upgrades.",
            stepsToFind = listOf(
                "Open the Setup Wizard and scroll to Custom RootFS Archive at the bottom of Step 1.",
                "Open Container Settings -> Clone, Backup & Upgrade -> Clone Container to duplicate a container."
            ),
            icon = Icons.Rounded.Archive
        ),
        WhatsNewFeature(
            badge = "NEW",
            title = "Service Auto-Start Profiles & initd",
            summary = "Configure per-container startup services or custom commands to launch automatically, and install initd in the Software Center to run systemctl commands.",
            stepsToFind = listOf(
                "Open Container Settings -> Network & Remote Access -> Service Auto-Start Profile.",
                "Install initd Service Manager from a container's Software tab."
            ),
            icon = Icons.Rounded.PlayArrow
        ),
        WhatsNewFeature(
            badge = "NEW",
            title = "Disk Space Analyzer & Cache Cleaner",
            summary = "Inspect how storage is used inside each container and clear package manager, user, and log caches in one tap.",
            stepsToFind = listOf(
                "Open Container Settings -> Storage -> Disk Space Analyzer & Cache Cleaner.",
                "Select the caches you want to clear and tap Clean."
            ),
            icon = Icons.Rounded.CleaningServices
        ),
        WhatsNewFeature(
            badge = "FIXED",
            title = "TUI Scrolling, Wizard & Stability Fixes",
            summary = "Fixed scrolling in full-screen terminal apps like OpenCode and Neovim, selection handle clipping, wizard keyboard overlap, empty rootfs downloads, and crashes.",
            stepsToFind = listOf(
                "Swipe or scroll inside full-screen terminal apps to pass scroll events cleanly.",
                "Failed Software Center packages now show error summaries and a View Logs button directly on the card."
            ),
            icon = Icons.Rounded.Keyboard
        )
    )
)
