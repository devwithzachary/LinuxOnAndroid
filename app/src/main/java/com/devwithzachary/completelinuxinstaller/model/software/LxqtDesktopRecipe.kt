package com.devwithzachary.completelinuxinstaller.model.software

import com.devwithzachary.completelinuxinstaller.model.PackageManagerType
import com.devwithzachary.completelinuxinstaller.model.SoftwareCategory

val LxqtDesktopRecipe = SoftwareRecipe(
    id = "lxqt_desktop",
    name = "LXQt Desktop",
    description = "Lightweight Qt desktop environment with PCManFM-Qt, QTerminal, and Openbox.",
    category = SoftwareCategory.DESKTOP_GUI,
    iconName = "DesktopWindows",
    expectedBinaries = listOf("usr/bin/lxqt-session"),
    preUninstallCommand = "pkill -9 -x lxqt-session 2>/dev/null || true; pkill -9 -x lxqt-panel 2>/dev/null || true",
    packagesByManager = mapOf(
        PackageManagerType.APT to listOf("lxqt-core", "openbox", "qterminal", "pcmanfm-qt", "dbus-x11", "x11-xserver-utils", "xkb-data", "adwaita-icon-theme", "hicolor-icon-theme"),
        PackageManagerType.DNF to listOf("lxqt-session", "lxqt-panel", "lxqt-runner", "pcmanfm-qt", "qterminal", "openbox", "dbus-x11", "xsetroot", "xkeyboard-config", "adwaita-icon-theme"),
        PackageManagerType.APK to listOf("lxqt-session", "lxqt-panel", "pcmanfm-qt", "qterminal", "openbox", "dbus-x11", "xsetroot", "xkeyboard-config", "adwaita-icon-theme", "font-dejavu"),
        PackageManagerType.PACMAN to listOf("lxqt-session", "lxqt-panel", "pcmanfm-qt", "qterminal", "openbox", "xorg-xsetroot", "xkeyboard-config", "adwaita-icon-theme", "ttf-dejavu"),
        PackageManagerType.XBPS to listOf("lxqt-session", "lxqt-panel", "pcmanfm-qt", "qterminal", "openbox", "dbus-x11", "xsetroot", "xkeyboard-config", "adwaita-icon-theme", "dejavu-fonts-ttf")
    ),
    postInstallNotes = "Select LXQt in the Desktop tab and tap Start Desktop Session."
)
