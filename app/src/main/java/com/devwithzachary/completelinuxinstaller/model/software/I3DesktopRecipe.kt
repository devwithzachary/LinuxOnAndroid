package com.devwithzachary.completelinuxinstaller.model.software

import com.devwithzachary.completelinuxinstaller.model.PackageManagerType
import com.devwithzachary.completelinuxinstaller.model.SoftwareCategory

val I3DesktopRecipe = SoftwareRecipe(
    id = "i3_desktop",
    name = "i3 Tiling Window Manager",
    description = "Keyboard-driven tiling window manager with i3status bar, dmenu, and xterm.",
    category = SoftwareCategory.DESKTOP_GUI,
    iconName = "DesktopWindows",
    expectedBinaries = listOf("usr/bin/i3"),
    preUninstallCommand = "pkill -9 -x i3 2>/dev/null || true; pkill -9 -x i3bar 2>/dev/null || true; pkill -9 -x i3status 2>/dev/null || true",
    packagesByManager = mapOf(
        PackageManagerType.APT to listOf("i3", "i3status", "suckless-tools", "xterm", "dbus-x11", "x11-xserver-utils", "xkb-data", "fonts-dejavu-core"),
        PackageManagerType.DNF to listOf("i3", "i3status", "dmenu", "xterm", "dbus-x11", "xsetroot", "xkeyboard-config", "dejavu-sans-fonts"),
        PackageManagerType.APK to listOf("i3wm", "i3status", "dmenu", "xterm", "dbus-x11", "xsetroot", "xkeyboard-config", "font-dejavu"),
        PackageManagerType.PACMAN to listOf("i3-wm", "i3status", "dmenu", "xterm", "xorg-xsetroot", "xkeyboard-config", "ttf-dejavu"),
        PackageManagerType.XBPS to listOf("i3", "i3status", "dmenu", "xterm", "dbus-x11", "xsetroot", "xkeyboard-config", "dejavu-fonts-ttf")
    ),
    postInstallNotes = "Select i3 in the Desktop tab. Use Alt+Return for terminal and Alt+d for app launcher."
)
