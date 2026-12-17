package com.devwithzachary.completelinuxinstaller.ui.screens.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.devwithzachary.completelinuxinstaller.R
import com.devwithzachary.completelinuxinstaller.ui.components.ChangelogItem
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaSectionHeader
import com.devwithzachary.completelinuxinstaller.ui.designsystem.LoaSegmentedGroup

data class ReleaseChangelog(
    val version: String,
    val date: String,
    val initialExpanded: Boolean = false,
    val highlights: List<String>
)

val APP_CHANGELOG_HISTORY: List<ReleaseChangelog> = listOf(
    ReleaseChangelog(
        version = "v1.11.0",
        date = "December 2026",
        initialExpanded = true,
        highlights = listOf(
            "Added immersive full-screen mode for both Terminal and Desktop sessions with a compact floating exit toggle and a curved-screen corner buffer option for desktops.",
            "Added in-terminal text search and tappable URLs and file paths directly inside terminal output.",
            "Added split-pane terminal layouts with a draggable divider, opening side by side on tablets and Android PC Mode and stacked on phones.",
            "Added 10 new built-in terminal color presets, named custom themes with JSON and Termux import and export, bundled Nerd Font symbol rendering, and custom font file import.",
            "Added custom rootfs archive import in the Setup Wizard for user-supplied tar.gz, tar.xz, and tar Linux images.",
            "Added container cloning in Container Settings to duplicate an existing container before trying upgrades or configuration changes.",
            "Added per-container service auto-start profiles to automatically launch installed services or a custom startup command when a container starts.",
            "Added a Disk Space Analyzer and Cache Cleaner in Container Settings to inspect storage usage and clear package manager, user, and log caches in one tap.",
            "Added a lightweight initd service manager package in the Software Center so supported distributions can run systemctl commands without full systemd.",
            "Added initial Simplified Chinese translations across app screens.",
            "Simplified the Terminal and Desktop top toolbars into a cleaner three-icon bar with an overflow menu for secondary actions.",
            "Updated the Alpine Linux base image to Alpine 3.25.1 and refreshed fallback checksums for Debian 13 and Arch Linux.",
            "Updated Void Linux to install Nmap directly via XBPS in the Software Center.",
            "Updated failed Software Center package cards to display the error summary and a View Logs button directly on the card.",
            "Fixed container downloads that silently produced empty rootfs folders when a download failed or redirected, causing missing shell errors on launch.",
            "Fixed touch and mouse wheel scrolling inside full-screen terminal apps like OpenCode and Neovim.",
            "Fixed text selection handles clipping outside the screen near the edges of the terminal.",
            "Fixed the soft keyboard covering password fields in the Setup Wizard configuration step.",
            "Fixed crashes related to background foreground-service notifications, failed one-shot desktop helper processes, and text input in Native X11 sessions."
        )
    ),
    ReleaseChangelog(
        version = "v1.10.1",
        date = "December 2026",
        initialExpanded = false,
        highlights = listOf(
            "Added an in-app donation screen for Google Play users with repeatable Bronze, Silver, Gold, and Diamond supporter tiers.",
            "Added unlockable Bronze, Silver, Gold, and Diamond app color themes and matching custom app icons for Play Store supporters.",
            "Added a vector adaptive app icon and Android Material You monochrome themed icon support across all builds."
        )
    ),
    ReleaseChangelog(
        version = "v1.10.0",
        date = "December 2026",
        initialExpanded = false,
        highlights = listOf(
            "Added an embedded Native X11 display engine as the default option for graphical desktop sessions, with live screen resizing, a visible pointer in trackpad mode, and a staged desktop startup screen.",
            "Added bidirectional clipboard sync between Android and the Linux desktop when using Native X11.",
            "Added audio forwarding for desktop sessions so Linux apps can play sound through your Android device speaker, with a quick mute toggle in the desktop toolbar and a setting to turn it on or off.",
            "Added LXQt, Openbox, and i3 as installable desktop environments and window managers alongside XFCE 4, with one-tap Phone, Tablet, Desktop, and Monitor HiDPI scaling and layout presets.",
            "Added Trisquel 11 LTS (Aramo) as a GNU FSDG-compliant free software distribution across ARM64, x86_64, and ARMv7.",
            "Added customizable desktop quick-key toolbar shortcuts, a collapsible quick-keys bar, and 1440p and 4K external monitor resolution presets.",
            "Improved container and desktop responsiveness across terminal and graphical sessions by speeding up Linux execution on supported devices and disabling unnecessary desktop animations.",
            "Improved physical mouse and trackpad scroll and right-click handling in Native X11 sessions.",
            "Updated the featured container card on the Dashboard so tapping it opens the container overview.",
            "Kept the legacy VNC display engine available as a selectable fallback under Desktop session settings.",
            "Fixed terminal startup failures on some Android 13 devices caused by missing system graphics libraries.",
            "Fixed an issue where pressing Enter on Samsung Keyboard and similar soft keyboards could type the previous terminal command a second time.",
            "Fixed the bottom taskbar in Android PC Mode overlapping bottom controls after switching tabs.",
            "Fixed physical keyboard Esc and Ctrl shortcuts not reaching terminal apps like Vim in Android PC Mode."
        )
    ),
    ReleaseChangelog(
        version = "v1.9.1",
        date = "November 2026",
        initialExpanded = false,
        highlights = listOf(
            "Updated the LinuxOnAndroid Classic app theme and default terminal color scheme to an Android green and dark forest-charcoal palette in both light and dark modes.",
            "Moved the About screen into Settings so the bottom navigation bar stays clean with four tabs: Dashboard, Terminal, Desktop, and Settings.",
            "Updated container subtitles on the Dashboard to show architecture and runtime details instead of repeating the distribution name.",
            "Added desktop session logs to debug reports in Settings to make troubleshooting display issues easier.",
            "Added recent community bug hunters to the in-app Credits section.",
            "Fixed package upgrade and installation errors on Ubuntu 26.04 where core commands like mkdir and basename could fail during updates.",
            "Fixed desktop sessions discarding startup output so diagnostic logs are now saved when starting a graphical desktop.",
            "Prevented the app from being moved to external Adoptable Storage to avoid terminal startup linker errors on affected Android devices."
        )
    ),
    ReleaseChangelog(
        version = "v1.9.0",
        date = "November 2026",
        initialExpanded = false,
        highlights = listOf(
            "Material 3 UI Redesign & App Themes: Redesigned all screens with unified tonal surfaces, segmented lists, concentric progress rings, bottom-sheet modals, and refreshed Terminal/Desktop chrome. Added System/Light/Dark theme mode, Material You Dynamic Color vs LinuxOnAndroid Classic palette toggle, and a new warm LinuxOnAndroid default terminal color theme.",
            "Expanded Software Center (33 Packages): Added 24 new 1-click packages including CLI/Dev tools (Clang/C++, Go, Rust, Ruby, PHP, PostgreSQL, MariaDB, Redis, btop/Fastfetch, tmux/htop/jq, Zsh, aria2, Rclone, FFmpeg, iPerf3, Nmap, tshark) plus 7 Desktop GUI apps marked as Beta (VS Code Desktop, Blender, Kdenlive, GIMP, LibreOffice, Geany, Firefox).",
            "Desktop GUI Apps (Beta): Added BETA badges and GitHub/Discord issue-reporting links for Desktop GUI apps while they run on software rendering ahead of future hardware-accelerated GPU support.",
            "What's New Update Guide: Added an automatic What's New screen for existing users after app updates showing key features and where to find them, with a Settings toggle.",
            "Software Center Search & Filters: Added instant search, All/Installed/Available filter chips, plus Apps & Productivity and Creative & Media categories.",
            "1-Click Package Uninstall: Added full uninstall support with service shutdown, confirmation dialog, and live logs for all 1-click packages across all 7 distributions.",
            "Updated Base Images: Upgraded Debian to Debian 13 (Trixie), Fedora to Fedora 45, and Alpine Linux to 3.24.4.",
            "Desktop & PRoot Stability: Added /dev/shm bind mount for Electron/Chromium apps, fixed Debian/Ubuntu systemd-sysusers account creation for polkitd/synaptic, added Xtigervnc detection, and reduced background XFCE daemons to prevent Android Phantom Process Killer disconnects.",
            "Minimum Android 7.0 (API 24): Raised minimum supported SDK from Android 6.0 to Android 7.0 to support the latest Jetpack Compose Material 3 libraries."
        )
    ),
    ReleaseChangelog(
        version = "v1.8.2",
        date = "November 2026",
        initialExpanded = false,
        highlights = listOf(
            "Android 6-12 Compatibility Fix: Fixed a NoSuchMethodError crash when starting terminal sessions, installing packages, launching desktops, or migrating containers on Android 12 and older by replacing Java 11 InputStream.readNBytes with an API 23+ compatible ELF header check.",
            "Terminal Resize Thread-Safety: Synchronized TerminalEmulator resize, scroll, and buffer-read methods against background PTY output to prevent NullPointerException crashes during layout/keyboard changes.",
            "Install Log ANR Fix: Virtualized the Desktop setup log viewer with LazyColumn and bounded package install logs to prevent UI freezes during large apt/pacman/dnf installations.",
            "PC Mode & Taskbar Bottom Insets (Issue #57): Preserved navigation bar bottom insets on large/PC-mode screens and active Terminal/Desktop sessions so persistent taskbars no longer overlap bottom controls.",
            "Web Terminal & code-server Launch Stability: Replaced pkill -f with exact process matching (pkill -x / killall -9) so launch shells never self-terminate when starting ttyd or code-server."
        )
    ),
    ReleaseChangelog(
        version = "v1.8.1",
        date = "November 2026",
        initialExpanded = false,
        highlights = listOf(
            "Project Supporters Recognition: Updated the in-app Credits Supporters section to recognize all Patreon, Buy Me a Coffee, and YouTube supporters (Alen, Many Fun Adventures, Old PC Gunk (and stuff), ShoaffSquatch, Swamp Gaming Network, насэр Хорр, Alcove Electronics Workshop, and Ian Scales).",
            "Buy Me a Coffee Credits Integration: Added a dedicated Buy Me a Coffee button alongside Join Patreon in the Credits Supporters card and unified Credits terminology to Supporters in English and German.",
            "Updated Community & Support Links: Updated all Buy Me a Coffee links to devwithzachary and updated Discord community invite links across the app to discord.gg/QdT9yCrKmV."
        )
    ),
    ReleaseChangelog(
        version = "v1.8.0",
        date = "October 2026",
        initialExpanded = false,
        highlights = listOf(
            "Built-in Desktop Access: Added a dedicated Desktop navigation tab with high-performance native VNC rendering (sub-2ms latency, 60 FPS) to run graphical desktop sessions directly inside the app.",
            "Automatic Screen-Space Resolution: Default resolution dynamically calculates the exact available canvas space between the top bar and hotkeys ribbon for a 1:1 pixel-perfect fullscreen display.",
            "Orientation Adaptation: Preserves the active Desktop tab across device rotations, with an automatic prompt to restart VNC matching the new portrait or landscape space.",
            "Graphical App Installers: Bundled distro-native GUI package managers with XFCE (Synaptic on Debian/Ubuntu/Kali with pkexec bypass, dnfdragora on Fedora, Octopi on Arch, OctoXBPS on Void) with one-click upgrade detection.",
            "Automated Desktop Setup: Automatically detects and installs XFCE 4 desktop and TigerVNC packages with live terminal progress before launching desktop sessions.",
            "Touch & Trackpad Controls: Direct Touch and modern Trackpad modes with single-finger tap left-click, two-finger tap right-click with haptics, two-finger scroll, double-tap drag, zoom, and Linux keys ribbon.",
            "Default Trackpad & User Switching: Set Trackpad as the default control mode with easy switching to Touch Screen, and login as the container default user with in-app user switching.",
            "Display Scaling & UI Size: Added a display scale selector (100% to 200%) in resolution settings to scale the UI larger on high-DPI screens while keeping the exact aspect ratio, persisted across future sessions.",
            "Dashboard Quick Desktop Access: Added quick Desktop session launch buttons to container cards on the Dashboard overview for containers with desktop setup, plus an Open Desktop shortcut.",
            "Adaptive Multi-Row Button Layouts: Constrained container action buttons and display scale chips to max 3 buttons per row to prevent text wrapping on narrow displays.",
            "Display & Resolution Options: Supports instant resolution switching (Automatic Screen Space, 720p HD, 1080p FHD, XGA, screen matching), fit-to-screen scaling, full-width resolution selector, and session controls.",
            "UI & Inset Refinements: Streamlined Desktop and Settings pages by dropping redundant title headers, and padded the active Desktop toolbar below the Android system status bar.",
            "Dynamic Checksum Verification: Automatically downloads and verifies checksums alongside latest rootfs images (Ubuntu, Debian, Kali) to prevent hash mismatch errors when upstream mirrors update, with bundled fallback hashes.",
            "Installation Recovery Controls: Added 'Redownload & Retry' and 'Choose Different Distribution' buttons if a rootfs download fails, and graceful back navigation on error screens.",
            "Release-Pinned Distribution Strategy: Pinned official stable release artifacts and verified checksums for Alpine 3.21.3, Fedora 44-1.7, Void Linux 20250202, and Arch Linux.",
            "Arch Linux Provisioning Stability: Hardened pacman transactions with overwrite flags to prevent conflicting untracked file aborts, sanitized TigerVNC wrapper generation, and enforced exact process matching for daemon cleanup.",
            "Multi-Distro Desktop Integration: Coordinated full XFCE session startup across all supported distributions via startxfce4 with window management and panels, pre-launched xfconfd, masked /sys/fs/selinux for Fedora D-Bus, deployed pure shell Bubblewrap bypass shims, bundled SVG pixbuf loaders, and included TrueType fonts for Void Linux.",
            "Desktop Package Upgrade Detection: Built-in desktop package version tracking with in-app upgrade banners to keep graphical tools and desktop environments up to date.",
            "Modular Codebase Modernization: Decomposed monolithic screens (Container Settings, Setup Wizard, Settings) into single-responsibility cards and steps, purged legacy dead code, and centralized desktop startup scripts into DesktopConfigHelper."
        )
    ),
    ReleaseChangelog(
        version = "v1.7.2",
        date = "October 2026",
        initialExpanded = false,
        highlights = listOf(
            "Network Service Hardening: Web Terminal (ttyd), VS Code Server (code-server), and TigerVNC now bind exclusively to loopback (127.0.0.1) by default, protecting active containers against unauthorized LAN access.",
            "Opt-In LAN Access & Custom Passwords: Added per-container Remote Access toggles in container settings with mandatory authentication, allowing users to set custom passwords for VS Code Server and TigerVNC.",
            "Rootfs & Binary Download Integrity: Implemented streaming SHA-256 checksum verification across all rootfs mirror downloads and pinned official checksums for fallback binary installations.",
            "Arch Linux Mirror Security: Switched Arch Linux ARM rootfs downloads to HTTPS and removed pacman signature bypass in favor of automated pacman keyring initialization.",
            "Security & Backup Protection: Disabled Android Auto Backup and configured complete exclusion rules to prevent container files, SSH keys, and credentials from being backed up.",
            "Opt-In Update Checks: Switched GitHub release update checks to opt-in (disabled by default on startup), eliminating unwanted network calls.",
            "Native Sources Provenance & Licensing: Added full provenance documentation and LGPL license metadata for all vendored native components (PRoot, libandroid-shmem, talloc).",
            "F-Droid CI Pipeline Hygiene: Cleaned up build deprecation warnings across F-Droid CI and automated builds by sanitizing local.properties to eliminate deprecated ndk.dir warnings (CXX5106) in favor of declarative NDK version pinning.",
            "APK Packaging & Signature Verification: Excluded unnecessary non-runtime library metadata, version manifests, license notices, and protobuf text files from APK META-INF packaging, eliminating over 150 signature verification warnings while preserving runtime coroutine service loaders.",
            "Linux Release Build Automation: Streamlined Docker and Linux release build scripts to align with modern Android Gradle Plugin conventions."
        )
    ),
    ReleaseChangelog(
        version = "v1.7.1",
        date = "September 21, 2026",
        initialExpanded = false,
        highlights = listOf(
            "Alpine Linux Installation & Symlink Resolution: Fixed an issue where installing Alpine Linux failed during first-launch setup with '/bin/sh not found'. Added guest-aware symbolic link resolution for absolute symlinks such as BusyBox /bin/sh and /bin/ash.",
            "Container Lifecycle & Purge Protection: Hardened container lifecycle management with an automatic 30-minute grace period to prevent newly created or active installations from being inadvertently removed during background status refreshes.",
            "Multi-Distro Release Testing Framework: Added automated test suite (test_distro_installations.sh and unit tests) to verify download availability, archive integrity, and PRoot runtime execution across all 7 supported distributions.",
            "Terminal Multi-Tab Switching: Fixed an issue where tapping tabs in the terminal tab strip failed to switch sessions, leaving the view stuck on the most recently opened tab.",
            "Terminal Top Bar Layout & Stop Protection: Constrained terminal top bar controls to eliminate overflow on mobile screens and added a confirmation safety dialog before stopping active sessions.",
            "Single-Line Text Fields: Constrained the process filter input and custom hotkey input to single-line text fields with ellipsized placeholders to prevent layout overflow.",
            "Terminal clear Command & Scrollback Fix: Full support for XTerm CSI 3 J sequence so running clear completely wipes previous output from scrollback history.",
            "Terminal Reset Sequence (ESC c): Added support for standard ESC c terminal reset command to reset screen, scrollback, and cursor attributes.",
            "Touch Gesture Conflict Resolution: Refactored context menu pointer input handling so long-press detection no longer consumes or swallows regular tap events on clickable UI components.",
            "Terminal Size & Canvas Synchronization: Switched and newly opened terminal tabs immediately synchronize screen dimensions and trigger an instant canvas redraw.",
            "Password Privacy & Learning Suppression: Marked credential inputs in setup wizard and container settings with password flags to suppress IME predictions and dictionary learning.",
            "Terminal Autocorrect Suppression: Configured terminal input to disable autocorrect and word capitalization without triggering password manager autofill prompts.",
            "Root Password Verification: Secured container root password resets by requiring authentication with the existing root password before applying changes.",
            "Termux-Style Extra Keys Grid: Aligned extra keys row into an equal-width 7-column grid layout modeled after Termux for consistent muscle memory.",
            "Codebase Refactoring: Modularized ContainerDetailScreen into dedicated tab components and extracted all 7 distribution definitions into separate catalog files.",
            "Archive Extraction Engine: Decoupled low-level archive decompression and TAR processing into a standalone RootfsArchiveExtractor component.",
            "Theme & Settings Fixes: Fixed Dracula palette alpha transparency and resolved color picker state recomposition glitches in settings.",
            "Lint & API Quality: Resolved 20 Android NewApi lint warnings across container symlinks, filesystem operations, and process lifecycles."
        )
    ),
    ReleaseChangelog(
        version = "v1.7.0",
        date = "September 15, 2026",
        initialExpanded = false,
        highlights = listOf(
            "1-Click Docker & Container Tools: Pull and run containers without root via udocker, with official Docker CLI and Docker Compose support across all distributions.",
            "Browser Web Terminal (ttyd): Share and access your full Linux shell from any web browser over local Wi-Fi with zero passwords or SSH clients required.",
            "Smart Port Handling & Quick Launcher: Added 1-tap Web Terminal launcher in Container Overview with intelligent port fallback between 8080 and 7681.",
            "1-Click VS Code Server: Install and launch code-server to run full Visual Studio Code in Google Chrome or any browser with extensions, syntax highlighting, and integrated terminal.",
            "Universal code-server Support: Multi-distro compatibility across Ubuntu, Debian, Fedora, Alpine, Arch, Kali, and Void with conflict-free port management.",
            "Fedora 44 Support: Choose and install official Fedora 44 rootfs images with native DNF package manager support and signature Fedora Blue accents.",
            "Tailored 1-Click Software Presets: Full DNF-based presets for XFCE 4 Desktop & VNC, Python 3, Node.js, Android Dev, NGINX, and OpenSSH Server.",
            "TigerVNC & SELinux Hardening: Eliminated TigerVNC wrapper parameter syntax errors and suppressed SELinux netlink warnings for clean desktop launches.",
            "System Hardening: Fixed PRoot socket memory sizing and GID emulation in native extensions.",
            "Native Runtime Stability: Eliminated compiler warnings across all 32-bit and 64-bit architectures (arm64-v8a, armeabi-v7a, x86_64) for clean builds.",
            "Terminal Typography Options: Added Cursive, Casual, Serif, and Sans Serif fonts with optimized character spacing and automatic glyph scaling.",
            "Dedicated Storage & Import/Export (/external): Automatic per-container external storage mounted at /external with full POSIX permissions, clickable file manager launcher, and SAF import/export bridge.",
            "Terminal Text Selection: Fixed multi-screen selection to stay anchored to buffer text while scrolling, with edge-drag auto-scrolling handles and buffer-wide Select All.",
            "VNC & Network Diagnostics: Resolved Android 10+ SELinux blocks with transparent netstat, ss, and ip shims, added full vncserver -list session tracking, and enabled LAN IP resolution for hostname -i."
        )
    ),
    ReleaseChangelog(
        version = "v1.6.0",
        date = "September 9, 2026",
        initialExpanded = false,
        highlights = listOf(
            "Adaptive Navigation: Automatically switches from a bottom navigation bar on phones to a sleek vertical NavigationRail on 7\" and 10\" tablets and desktop mode windows.",
            "Two-Column Dashboard: Replaces stretched single-column layouts with a balanced two-column dashboard on expanded screens (>=840dp) while keeping a clean single-column view on 7\" portrait tablets.",
            "Adaptive Software Hub Grid: Arranges software presets and packages into a multi-column responsive grid on larger screens to make full use of tablet display space.",
            "Responsive Settings & Overview: Displays settings and container overview in an expanded two-column layout on wide displays and single-column on medium portrait tablets.",
            "Universal Keyboard Shortcuts: Added Ctrl+Alt+T to launch the terminal from anywhere, Alt+1..4 for top-level navigation, and Ctrl+Shift+T/W/Tab for terminal tab management.",
            "Hardware Keyboard Auto-Collapse: Detects physical QWERTY keyboards to collapse the touch extra-keys bar, maximizing active terminal space with a 1-tap restore button.",
            "Mouse Right-Click Menus: Added desktop context menus for containers (Launch, Details, Services), terminal tabs (Rename, Close, Close Others), and the terminal canvas (Copy, Paste, Select All, Clear, Reset).",
            "Mouse Wheel Scrolling & Pointer Cursors: Native mouse wheel buffer scrolling and intuitive pointer hover cursors across terminal and interactive components.",
            "F-Droid Distribution & Source Builds: Automated offline native compilation for F-Droid and added local build_native_libs.sh script for cross-compiling PRoot, talloc, and shared memory libraries across all Android architectures."
        )
    ),
    ReleaseChangelog(
        version = "v1.5.0",
        date = "September 7, 2026",
        initialExpanded = false,
        highlights = listOf(
            "Tabbed Multi-Window Terminal: Open, run, switch, rename, and manage multiple concurrent interactive terminal tabs within your Linux rootfs environments.",
            "Multi-Rootfs Container Management: Install, run, and manage multiple distinct Linux distributions side-by-side on disk with per-container storage tracking, custom container names, and dynamic shell hostnames (e.g. user@ContainerName).",
            "Multi-Distro Setup Wizard: Extended setup catalog allowing you to choose and install Debian 12, Alpine Linux 3.21 (ultra-fast ~10MB rootfs), Arch Linux ARM, Kali Linux CLI Tools, Void Linux, or Ubuntu 26.04 LTS.",
            "Interactive Dashboard & Per-Container Overview: Three-tab container detail layout (Overview, Software, Settings) with live RAM/storage dials, process table, and open port monitoring.",
            "Isolated Process & Port Monitoring: Scopes active processes and open TCP listening ports strictly to their specific container via rootfs and process-tree tracing, ensuring inactive containers accurately report zero background processes and open ports.",
            "Active Port Listener & PID Validation: Enhanced open port detection with candidate port probing, process flag extraction, PID liveness checks, automatic stale PID file cleanup, and a 1-tap refresh button on the Open Ports card.",
            "Tailored 1-Click Software & Desktop Presets: Pre-configured and tested 1-click presets for XFCE 4 Desktop, TigerVNC Server, NGINX Web Server, and OpenSSH Server tailored specifically for each supported distribution.",
            "Filesystem & Software Hub Hardening: Safe rootfs symlink and file extraction without recursive deletion, robust cross-distro user account provisioning (/etc/passwd, /etc/group), and high-capacity archive extractor for large rootfs distributions.",
            "Dedicated Container Deletion Screen: Full-screen deletion view with animated progress indicators, real-time step updates, and back-gesture protection to safely delete containers and free storage before returning to the dashboard.",
            "First Launch Welcome Screen: Added an introductory onboarding screen before the setup wizard that explains what the app is, container virtualization, safety (zero Android system changes), and multi-container capabilities.",
            "Terminal Viewport & Command Queuing: Preserves active terminal lines and prompt visibility on software keyboard resize, and reliably executes preset commands with shell readiness signaling.",
            "Ubuntu 26.04 Coreutils & Package Installation Fix: Fixed rust-coreutils binary execution permissions and tar hard link resolution preventing python3.14-minimal maintainer script errors during 1-click package installs.",
            "Web Server (NGINX) & Universal Service Runner: Fixed 'service: command not found' errors by ensuring full /usr/sbin and /sbin PATH accessibility across all shells and logins, and deploying a universal service runner shim across distros.",
            "OpenSSH Server & SFTP Subsystem Conflict Resolution: Resolved a fatal error ('sshd_config line 115: Subsystem sftp already defined') by sanitizing duplicate Subsystem sftp configuration directives across sshd_config to reliably use internal-sftp.",
            "Rootfs Symlink-Aware Package Detection: Resolved an issue where installed packages using update-alternatives (such as XFCE 4 Desktop via /etc/alternatives/vncserver) were not marked as installed in the Software hub.",
            "Software Installation Log Viewer: Streamlined log event handling to deduplicate completion lines while preserving full terminal log history and real-time status updates during 1-click installations.",
            "Multi-Container Debug Diagnostics: Enhanced the system debug report generator to scan all installed rootfs containers, accurately calculating real-time disk sizes and checking required filesystem files."
        )
    ),
    ReleaseChangelog(
        version = "v1.4.0",
        date = "August 28, 2026",
        initialExpanded = false,
        highlights = listOf(
            "GitHub Release Update Checker & Play Store Migration Guide: Automated in-app GitHub release checks notifying users of cutting-edge updates, with full step-by-step guidance on migrating from Google Play Store builds to GitHub developer-signed APKs.",
            "Real-Time Container Dashboard & System Monitor: Live visual RAM and storage gauges, real-time process table (ps aux) with 1-tap kill confirmation, and active TCP network port listener with 1-tap browser launcher.",
            "Terminal Native Text Selection & Copy/Paste: Long-press to select words with draggable teardrop start/end handles, 1-tap floating Copy/Select All toolbar, pinned keyboard PASTE button, and buttery smooth scrolling.",
            "System Bars & Light Theme Contrast: Dynamic edge-to-edge status bar and navigation bar contrast fixing light-on-light text and providing seamless terminal immersion.",
            "Diagnostics & System Debug Report Generator (PR #37): Added comprehensive diagnostics reporting in Settings, collecting device specs, Android version, container status, storage analysis, memory breakdown, and rootfs binary integrity checks with 1-tap copy/sharing.",
            "Startup Sanity Check & Slow-Mode Escape Hatch (PR #35): Introduced startup watchdog monitoring initialization progress with slow-load warning alerts and instant 'Retry' and 'Continue anyway' recovery options if filesystem checks take longer than expected.",
            "Setup Wizard Screen Keep-Alive (PR #36): Keeps display awake during initial container download and filesystem extraction in the Setup Wizard, preventing sleep timeouts during long downloads.",
            "Community Credits & Contributors Recognition: Updated in-app Credits card recognizing PRs #35, #36, and #37 contributed by @sleepy-snowflake, and welcoming Patreon supporters."
        )
    ),
    ReleaseChangelog(
        version = "v1.3.0",
        date = "August 25, 2026",
        initialExpanded = false,
        highlights = listOf(
            "Persistent Foreground Service & CPU WakeLock: Runs PRoot inside an Android Foreground Service with CPU WakeLock, preventing Doze and Phantom Process Killer from terminating long compiles, SSH, or terminal sessions when minimized.",
            "Full Container Process-Tree RAM Monitoring: Notification shade calculates true Resident Set Size (RSS) memory across all container child processes (PRoot, Xtigervnc, XFCE, D-Bus, sshd, compilers) via /proc/*/statm.",
            "Instant Startup & Asynchronous RootFS Storage Scanning: Replaced blocking recursive Java File.listFiles() disk scans with fast native du -sk (160ms vs 10+s) and non-blocking background calculation, eliminating splash screen lag.",
            "Notification Permission Rationale & Wizard Card: Replaced unprompted startup permission popup with an explicit card in the Setup Wizard on Android 13+ and an informative in-app rationale dialog for existing users.",
            "Keep Screen On While Terminal Is Active (PR #34 / Issue #25): Added display keep-alive setting tied to the terminal view, preventing the phone screen from sleeping mid-session during long builds or tailing logs.",
            "XFCE 4 Desktop & TigerVNC Subsystem: Fixed graphical desktop session startup with direct component launch, user-space Bubblewrap sandbox bypass for GTK image loaders, automatic password generation (vncpasswd -f), and -UseBlacklist=0 rate-limit prevention for RealVNC Viewer.",
            "Terminal Monospace Font Engine (Issue #31 / PR #33): Bundled authentic JetBrains Mono and Ubuntu Mono font assets directly in APK with license text (OFL 1.1 / Ubuntu Font License), fixing character gap issues on Samsung One UI and custom OEM system fonts.",
            "Password Manager & Autocorrect Fix: Configured developer URI input mode without password classification, preventing annoying 1Password/Bitwarden autofill popups while strictly disabling IME autocorrect (e.g. 'ls' -> 'L\'s').",
            "Permanent CTRL & ALT Modifier Keys: Pinned dedicated CTRL and ALT toggle keys at the start of the hotkey ribbon that latch for the next keypress (e.g. CTRL + L for clear screen), simplifying terminal shortcuts.",
            "German Localization (PR #27): Added full German language support across all screens, setup wizard, settings, dialogs, and software hub (contributed by @bkodenkt).",
            "Community Credits & Contributors Section: Added dedicated Credits section to the About screen celebrating code/translation contributors (PRs #27, #33, #34 by @bkodenkt and @sleepy-snowflake), bug hunters & feature pioneers (issues #7, #8, #9, #10, #11, #12, #13, #14, #16, #19, #21, #25, #31), and Patreon sponsors.",
            "Official Discord Community: Added direct 1-tap invite link to the official LinuxOnAndroid Discord community in the About screen.",
            "Expanded Android 6.0+ (API 23) Support: Lowered minimum supported SDK to Android 6.0 (Marshmallow), broadening device support to 2015+ hardware without sacrificing modern Jetpack Compose Material 3 features.",
            "UBUNTU_CODENAME & VERSION_CODENAME Exports (Issue #19): Configured system-wide codename environment variables in /etc/os-release, /etc/environment, /etc/lsb-release, and /etc/profile.d/, simplifying Docker installations and third-party repository setup."
        )
    ),
    ReleaseChangelog(
        version = "v1.2.0",
        date = "August 14, 2026",
        initialExpanded = false,
        highlights = listOf(
            "RootFS Incremental Upgrades: Track container build versions and apply incremental improvements, network configurations, and PAM fixes to existing containers with 1-tap without data loss.",
            "Manifest-Based 1-Click Package Tracking: Authoritative package installation and version tracking via /etc/linuxonandroid_packages, eliminating false-positive binary detections.",
            "1-Click Software Upgrades: Added 1-tap package upgrade actions in the Software & Packages Hub with balanced 3-way action layout (Upgrade, Start, View Logs).",
            "Custom DNS Server Configuration: Manage /etc/resolv.conf directly from Settings with quick presets (Google, Cloudflare, Quad9, AdGuard, OpenDNS) and custom IP input.",
            "Collapsible Settings & Category Tabs: Overhauled Settings with collapsible cards, Category filter tabs (Container, Network, Terminal, Security, Storage), and Expand/Collapse All toggle.",
            "Terminal Font Selector & CyberGlyphs: Added horizontal scroll chip picker for font families, streamlined developer monospace options, and introduced playful CyberGlyphs symbol typography.",
            "Performance & Speed Optimizations: Shifted container filesystem inspection to background IO dispatchers, upgraded download/archive streaming to 64KB buffers, and modernized Jetpack Compose APIs."
        )
    ),
    ReleaseChangelog(
        version = "v1.1.1",
        date = "August 12, 2026",
        initialExpanded = false,
        highlights = listOf(
            "Default Terminal User Selector: Added setting to configure default terminal user session, defaulting to your custom regular user.",
            "Terminal Font Customization: Added custom font size selector and monospace font family picker (Roboto Mono, Fira Code, Source Code Pro, JetBrains Mono).",
            "Terminal Hotkey Editor & Reordering: Customize, add, remove, and reorder quick hotkey bar buttons with special key combination handling.",
            "Custom User First-Launch Setup: Setup wizard now creates your custom username directly on installation, cleaning up generic defaults.",
            "Native Interactive Ubuntu Sudo: Restored standard Ubuntu /usr/bin/sudo with user-space setuid syscall interception (PROOT_FORCE_SETID=1) and PAM permit rules, supporting interactive prompts (sudo apt upgrade, sudo nano, sudo su).",
            "Soft Keyboard Autocorrect & IME Fix: Suppressed IME word prediction and autocorrect (Gboard/SwiftKey) to prevent CLI terms like 'usr' from changing to 'use', while resolving double-typed letters.",
            "Sudo Ownership & Setuid Safeguards: Fixed package installer pre-flight hooks to prevent recursive chmod 777 over /usr and /etc, preserving 4755 setuid permissions and 0:0 root ownership.",
            "SSH Service & Remote Login: Configured OpenSSH Server daemon (Port 2222) with password authentication and SFTP subsystem support.",
            "Play Store Scoped Storage Compliance: Full Play Store policy compliance with Android Scoped Storage and Storage Access Framework (SAF)."
        )
    ),
    ReleaseChangelog(
        version = "v1.1.0",
        date = "August 10, 2026",
        initialExpanded = false,
        highlights = listOf(
            "1-Tap RootFS Container Backup & Restore: Export and import complete Ubuntu rootfs archives (.tar.gz) with real-time extraction and compression progress bars.",
            "Terminal Color Theme Packs: Added Dracula, Solarized Dark, Monokai, One Dark, and Cyberpunk ANSI color palettes.",
            "Custom Palette Creator: Edit Foreground, Background, Cursor, Selection Highlight, and 16 ANSI colors with real-time hex input and interactive terminal preview.",
            "Terminal Scrollback History: Full drag-scroll support up/down through history without accidental text selection.",
            "Storage Permission UX: Explanatory permission cards in Setup Wizard & Settings with 1-tap grant buttons for device file access.",
            "Host File Bind Mounts: Expose host /sdcard, /storage/emulated/0, and ~/Downloads inside the Linux container.",
            "Screen Space Optimization: Streamlined top header space to maximize terminal canvas view.",
            "Unified Release Script: Created 1-tap ./build_release.sh generating Play Store AAB and signed GitHub/F-Droid APK."
        )
    ),
    ReleaseChangelog(
        version = "v1.0.0",
        date = "August 6, 2026",
        initialExpanded = false,
        highlights = listOf(
            "Official v1.0.0 release now live on the Google Play Store.",
            "Vim & TUI Navigation: Added Application Cursor Keys mode (DECCKM) and quick-access Esc / directional keys.",
            "ANSI Progress Bar Fix: Added DECSTBM scrolling margins so apt upgrade and dpkg progress bars remain fixed at the bottom.",
            "Terminal Control Fixes: Corrected OSC String Terminator (ESC \\) parsing to eliminate stray prompt backslashes.",
            "Software Hub & UI Improvements: Optimized custom apt package installer hints and single-line prompt constraints.",
            "Active Development Notice: Reworded in-app development notice with direct GitHub issue submission."
        )
    ),
    ReleaseChangelog(
        version = "v0.0.2",
        date = "August 5, 2026",
        initialExpanded = false,
        highlights = listOf(
            "Extracted and modularized UI component architecture for cleaner maintainability.",
            "Centralized all user-facing UI text, button labels, and titles into strings.xml resources.",
            "Added Alpha notice & direct GitHub issue reporting integration for community feedback.",
            "Cleaned up repository asset structure and removed default leftover template icons."
        )
    ),
    ReleaseChangelog(
        version = "v0.0.1",
        date = "August 4, 2026",
        initialExpanded = false,
        highlights = listOf(
            "2-step setup wizard: Download -> User account & SSH password configuration.",
            "Multi-user management: Set Root password, create Sudo users, and change user passwords.",
            "OpenSSH Server configuration on port 2222 with non-root user password authentication.",
            "1-Click Developer Stacks (Python 3, Node.js, Android Developer Tools) and Desktop/Server presets.",
            "Modern Jetpack Compose Material 3 dark UI with interactive PTY terminal emulator.",
            "Patreon support integration and open-source build configuration."
        )
    )
)

@Composable
fun AboutChangelogSection(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LoaSectionHeader(
            title = stringResource(R.string.about_changelog_title)
        )

        LoaSegmentedGroup {
            for (entry in APP_CHANGELOG_HISTORY) {
                item { shape ->
                    ChangelogItem(
                        version = entry.version,
                        date = entry.date,
                        initialExpanded = entry.initialExpanded,
                        highlights = entry.highlights,
                        shape = shape
                    )
                }
            }
        }
    }
}
