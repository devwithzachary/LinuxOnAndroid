package com.devwithzachary.completelinuxinstaller.engine.desktop

enum class DesktopStatus {
    IDLE,
    INSTALLING_PACKAGES,
    STARTING_SERVER,
    RUNNING,
    STOPPING,
    ERROR
}

enum class DesktopTouchMode(val label: String) {
    TRACKPAD("Trackpad"),
    DIRECT_TOUCH("Touch Screen")
}

enum class DesktopBackend(val label: String) {
    NATIVE_X11("Native X11"),
    VNC("VNC (Legacy)")
}

enum class DesktopEnvironment(
    val label: String,
    val envValue: String,
    val packageId: String,
    val shortDesc: String
) {
    XFCE("XFCE 4", "xfce", "xfce_desktop", "Full desktop"),
    LXQT("LXQt", "lxqt", "lxqt_desktop", "Lightweight Qt"),
    OPENBOX("Openbox", "openbox", "openbox_desktop", "Minimal floating"),
    I3("i3", "i3", "i3_desktop", "Keyboard tiling")
}

enum class DesktopLayoutPreset(
    val label: String,
    val envValue: String,
    val recommendedScalePercent: Int,
    val xftDpi: Int,
    val panelSizePx: Int,
    val fontSizePt: Int,
    val description: String
) {
    PHONE_COMPACT(
        label = "Phone",
        envValue = "phone",
        recommendedScalePercent = 150,
        xftDpi = 120,
        panelSizePx = 38,
        fontSizePt = 12,
        description = "Larger panels, fonts, and touch targets for phone screens"
    ),
    TABLET_BALANCED(
        label = "Tablet",
        envValue = "tablet",
        recommendedScalePercent = 125,
        xftDpi = 108,
        panelSizePx = 32,
        fontSizePt = 11,
        description = "Balanced sizing for tablets and foldables"
    ),
    DESKTOP_CLASSIC(
        label = "Desktop",
        envValue = "desktop",
        recommendedScalePercent = 100,
        xftDpi = 96,
        panelSizePx = 26,
        fontSizePt = 10,
        description = "Compact desktop layout for PC Mode and external monitors"
    ),
    EXTERNAL_HIDPI(
        label = "Monitor HiDPI",
        envValue = "hidpi",
        recommendedScalePercent = 150,
        xftDpi = 144,
        panelSizePx = 32,
        fontSizePt = 11,
        description = "Crisp 144 DPI scaling for 1440p and 4K external monitors"
    )
}

enum class DesktopToolbarShortcut(
    val id: String,
    val label: String,
    val description: String,
    val isDefault: Boolean = false
) {
    ESC("esc", "ESC", "Escape key", isDefault = true),
    TAB("tab", "TAB", "Tab key", isDefault = true),
    CTRL("ctrl", "CTRL", "Sticky Control modifier", isDefault = true),
    ALT("alt", "ALT", "Sticky Alt modifier", isDefault = true),
    SHIFT("shift", "SHIFT", "Sticky Shift modifier", isDefault = true),
    SUPER("super", "SUPER", "Super / Meta key", isDefault = true),
    CTRL_C("ctrl_c", "Ctrl+C", "Copy selection", isDefault = true),
    CTRL_V("ctrl_v", "Ctrl+V", "Paste from clipboard", isDefault = true),
    ALT_TAB("alt_tab", "Alt+Tab", "Switch open windows", isDefault = true),
    DEL("del", "DEL", "Forward Delete key", isDefault = true),
    ARROWS("arrows", "Arrows", "Left, Up, Down, Right arrow keys", isDefault = true),
    ENTER("enter", "ENTER", "Return / Enter key", isDefault = true),
    RIGHT_CLICK("right_click", "R-Click", "Right-click at current cursor"),
    ALT_F4("alt_f4", "Alt+F4", "Close active window"),
    CTRL_ALT_T("ctrl_alt_t", "Term", "Open terminal (Ctrl+Alt+T)"),
    CTRL_Z("ctrl_z", "Undo", "Undo (Ctrl+Z)"),
    CTRL_S("ctrl_s", "Save", "Save (Ctrl+S)"),
    F11("f11", "F11", "Toggle fullscreen"),
    F5("f5", "F5", "Refresh"),
    HOME_END("home_end", "Home/End", "Home and End navigation keys"),
    PAGE_UP_DOWN("pgup_pgdn", "PgUp/PgDn", "Page Up and Page Down keys");

    companion object {
        val DEFAULT_SHORTCUTS: List<DesktopToolbarShortcut> = entries.filter { it.isDefault }

        fun serialize(shortcuts: List<DesktopToolbarShortcut>): String =
            shortcuts.distinct().joinToString(",") { it.id }

        fun deserialize(raw: String?): List<DesktopToolbarShortcut> {
            if (raw == null) return DEFAULT_SHORTCUTS
            if (raw.isBlank()) return emptyList()
            val byId = entries.associateBy { it.id }
            return raw.split(",")
                .mapNotNull { byId[it.trim()] }
                .distinct()
        }
    }
}


data class DesktopResolution(
    val width: Int,
    val height: Int,
    val label: String,
    val isAutomatic: Boolean = false,
    val scalePercent: Int = 100
) {
    companion object {
        val AUTO = DesktopResolution(0, 0, "Automatic (Match Screen Space)", isAutomatic = true, scalePercent = 100)
        val HD_720P = DesktopResolution(1280, 720, "1280x720 (HD)")
        val FHD_1080P = DesktopResolution(1920, 1080, "1920x1080 (Full HD)")
        val QHD_1440P = DesktopResolution(2560, 1440, "2560x1440 (QHD 1440p)")
        val UHD_4K = DesktopResolution(3840, 2160, "3840x2160 (4K UHD)")
        val XGA_4_3 = DesktopResolution(1024, 768, "1024x768 (XGA 4:3)")
        val WXGA_16_10 = DesktopResolution(1280, 800, "1280x800 (16:10)")

        val DEFAULT_PRESETS = listOf(AUTO, HD_720P, FHD_1080P, QHD_1440P, UHD_4K, XGA_4_3, WXGA_16_10)

        val SCALE_PRESETS = listOf(100, 125, 150, 175, 200)

        fun createCustom(width: Int, height: Int): DesktopResolution {
            val clampedW = (width / 2) * 2
            val clampedH = (height / 2) * 2
            return DesktopResolution(
                clampedW.coerceIn(320, 3840),
                clampedH.coerceIn(320, 3840),
                "${clampedW}x${clampedH} (Device Screen)"
            )
        }
    }
}

sealed class VncConnectionState {
    object Disconnected : VncConnectionState()
    data class Connecting(val message: String = "Connecting to desktop server...") : VncConnectionState()
    data class Connected(val desktopName: String, val width: Int, val height: Int) : VncConnectionState()
    data class Error(val message: String) : VncConnectionState()
}

enum class DesktopCornerBuffer(
    val label: String,
    val shortLabel: String,
    val fixedDp: Int,
    val description: String
) {
    AUTO("Auto (Screen Corners)", "Auto", -1, "Automatically adds padding for curved screen corners and display cutouts."),
    OFF("Off", "Off", 0, "No extra margin; desktop fills edge to edge."),
    SMALL("Small (8dp)", "8dp", 8, "Light 8dp buffer around curved screen edges."),
    MEDIUM("Medium (16dp)", "16dp", 16, "Balanced 16dp buffer for strongly curved screens."),
    LARGE("Large (24dp)", "24dp", 24, "Generous 24dp buffer for deep corner curves.")
}

data class DesktopUiState(
    val activeContainerId: String? = null,
    val activeContainerName: String? = null,
    val sessionStatus: DesktopStatus = DesktopStatus.IDLE,
    val resolution: DesktopResolution = DesktopResolution.AUTO,
    val uiScalePercent: Int = 100,
    val touchMode: DesktopTouchMode = DesktopTouchMode.TRACKPAD,
    val backend: DesktopBackend = DesktopBackend.NATIVE_X11,
    val selectedUser: String = "root",
    val availableUsers: List<String> = listOf("root"),
    val displayPort: Int = 5901,
    val errorMessage: String? = null,
    val isPackagesInstalled: Boolean = false,
    val hasUpgradeAvailable: Boolean = false,
    val packageInstallProgress: String? = null,
    val packageInstallLogs: String = "",
    val isCtrlActive: Boolean = false,
    val isAltActive: Boolean = false,
    val isShiftActive: Boolean = false,
    val isFitToScreen: Boolean = true,
    val startupStatusMessage: String? = null,
    val isAudioEnabled: Boolean = true,
    val isAudioMuted: Boolean = false,
    val desktopEnvironment: DesktopEnvironment = DesktopEnvironment.XFCE,
    val installedEnvironments: Set<DesktopEnvironment> = emptySet(),
    val layoutPreset: DesktopLayoutPreset = DesktopLayoutPreset.DESKTOP_CLASSIC,
    val toolbarShortcuts: List<DesktopToolbarShortcut> = DesktopToolbarShortcut.DEFAULT_SHORTCUTS,
    val isQuickKeysRibbonVisible: Boolean = true,
    val cornerBuffer: DesktopCornerBuffer = DesktopCornerBuffer.AUTO
)
