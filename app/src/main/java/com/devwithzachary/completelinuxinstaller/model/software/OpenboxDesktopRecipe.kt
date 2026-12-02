package com.devwithzachary.completelinuxinstaller.model.software

import com.devwithzachary.completelinuxinstaller.model.PackageManagerType
import com.devwithzachary.completelinuxinstaller.model.SoftwareCategory

val OpenboxDesktopRecipe = SoftwareRecipe(
    id = "openbox_desktop",
    name = "Openbox Window Manager",
    description = "Ultra-lightweight floating window manager with tint2 panel and xterm.",
    category = SoftwareCategory.DESKTOP_GUI,
    iconName = "DesktopWindows",
    expectedBinaries = listOf("usr/bin/openbox"),
    preUninstallCommand = "pkill -9 -x openbox 2>/dev/null || true; pkill -9 -x tint2 2>/dev/null || true",
    packagesByManager = mapOf(
        PackageManagerType.APT to listOf("openbox", "tint2", "xterm", "dbus-x11", "x11-xserver-utils", "xkb-data", "fonts-dejavu-core"),
        PackageManagerType.DNF to listOf("openbox", "tint2", "xterm", "dbus-x11", "xsetroot", "xkeyboard-config", "dejavu-sans-fonts"),
        PackageManagerType.APK to listOf("openbox", "tint2", "xterm", "dbus-x11", "xsetroot", "xkeyboard-config", "font-dejavu"),
        PackageManagerType.PACMAN to listOf("openbox", "tint2", "xterm", "xorg-xsetroot", "xkeyboard-config", "ttf-dejavu"),
        PackageManagerType.XBPS to listOf("openbox", "tint2", "xterm", "dbus-x11", "xsetroot", "xkeyboard-config", "dejavu-fonts-ttf")
    ),
    postInstallNotes = "Select Openbox in the Desktop tab and tap Start Desktop Session."
)
