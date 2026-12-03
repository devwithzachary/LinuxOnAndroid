package com.devwithzachary.completelinuxinstaller.ui.screens.whatsnew

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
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
    versionKey = "1.10.1",
    displayVersion = "v1.10.1",
    headline = "Vector Adaptive Icons & Supporter Themes",
    subtitle = "Welcome to LinuxOnAndroid 1.10.1. Here is what is new in this release.",
    features = listOf(
        WhatsNewFeature(
            badge = "NEW",
            title = "Vector Adaptive & Material You App Icon",
            summary = "Converted the app icon into crisp adaptive VectorDrawables with Android 13+ Material You monochrome themed icon support.",
            stepsToFind = listOf(
                "Long-press your Android home screen and enable Themed Icons in Wallpaper & style.",
                "The LinuxOnAndroid launcher icon now adapts cleanly to your system palette."
            ),
            icon = Icons.Rounded.Palette
        ),
        WhatsNewFeature(
            badge = "NEW",
            title = "Supporter Donations, Themes & Icons (Play Store)",
            summary = "Play Store users can support the project with repeatable Bronze, Silver, Gold, and Diamond donations to unlock matching app themes and custom launcher icons.",
            stepsToFind = listOf(
                "Open Settings -> Support the Project on Google Play builds.",
                "Choose a tier to unlock its Material 3 color palette and matching app icon."
            ),
            icon = Icons.Rounded.Favorite
        ),
        WhatsNewFeature(
            badge = "NEW",
            title = "Native X11 Display Engine, Audio & New Desktops",
            summary = "Added an embedded Native X11 display engine as the default option for desktop sessions, bringing live resizing, a visible trackpad pointer, and two-way clipboard sync with Android.",
            stepsToFind = listOf(
                "Open the Desktop tab and keep Native X11 selected under Display Engine.",
                "Start a session to see the staged startup screen and live resized desktop.",
                "Copy and paste text directly between Android apps and Linux windows."
            ),
            icon = Icons.Rounded.DesktopWindows
        ),
        WhatsNewFeature(
            badge = "NEW",
            title = "Desktop Audio Forwarding",
            summary = "Linux desktop applications can now stream audio directly to your Android device speaker with a quick mute button in the top desktop toolbar.",
            stepsToFind = listOf(
                "Open the Desktop tab and check Audio Forwarding under Session Configuration.",
                "Start a desktop session and play audio from any Linux app.",
                "Tap the speaker icon in the desktop top bar to mute or unmute audio anytime."
            ),
            icon = Icons.AutoMirrored.Rounded.VolumeUp
        ),
        WhatsNewFeature(
            badge = "UPDATED",
            title = "Faster Desktop & Container Performance",
            summary = "Improved terminal and desktop responsiveness on supported devices by accelerating Linux execution and disabling unnecessary desktop animations.",
            stepsToFind = listOf(
                "Open a Terminal or Desktop session on your device.",
                "Desktop menus, icons, and shell commands respond much faster out of the box."
            ),
            icon = Icons.Rounded.Speed
        ),
        WhatsNewFeature(
            badge = "NEW",
            title = "New Desktops, Scaling Presets & Trisquel 11",
            summary = "Added LXQt, Openbox, and i3 alongside XFCE 4, Phone/Tablet/Desktop/Monitor HiDPI scaling presets, customizable toolbar shortcuts, and Trisquel 11 LTS.",
            stepsToFind = listOf(
                "Open the Desktop tab to switch between XFCE 4, LXQt, Openbox, and i3 or pick a layout preset.",
                "Tap Edit in the Desktop quick-keys bar to reorder or add custom toolbar shortcuts.",
                "Select Trisquel 11 LTS in the Setup Wizard to install a GNU FSDG-compliant environment."
            ),
            icon = Icons.Rounded.Tune
        ),
        WhatsNewFeature(
            badge = "FIXED",
            title = "PC Mode, Keyboard & Android 13 Fixes",
            summary = "Fixed missing system library errors on Android 13, duplicate Enter input on Samsung Keyboard, PC Mode taskbar overlap when switching tabs, and physical Esc/Ctrl keys in Vim.",
            stepsToFind = listOf(
                "Open Terminal on an external keyboard in PC Mode to use Esc and Ctrl shortcuts in Vim.",
                "Switch tabs in PC Mode without the taskbar overlapping bottom controls."
            ),
            icon = Icons.Rounded.Keyboard
        )
    )
)
