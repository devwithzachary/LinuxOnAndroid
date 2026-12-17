# Changelog

All notable changes to the LinuxOnAndroid project will be documented in this file.

## [1.11.0] - 2026-12-17

### What's New
- Added immersive full-screen mode for both Terminal and Desktop sessions with a compact floating exit toggle and a curved-screen corner buffer option for desktops.
- Added in-terminal text search and tappable URLs and file paths directly inside terminal output.
- Added split-pane terminal layouts with a draggable divider, opening side by side on tablets and Android PC Mode and stacked on phones.
- Added 10 new built-in terminal color presets, named custom themes with JSON and Termux import and export, bundled Nerd Font symbol rendering, and custom font file import.
- Added custom rootfs archive import in the Setup Wizard for user-supplied tar.gz, tar.xz, and tar Linux images.
- Added container cloning in Container Settings to duplicate an existing container before trying upgrades or configuration changes.
- Added per-container service auto-start profiles to automatically launch installed services or a custom startup command when a container starts.
- Added a Disk Space Analyzer and Cache Cleaner in Container Settings to inspect storage usage and clear package manager, user, and log caches in one tap.
- Added a lightweight initd service manager package in the Software Center so supported distributions can run systemctl commands without full systemd.
- Added initial Simplified Chinese translations across app screens.

### What's Changed
- Simplified the Terminal and Desktop top toolbars into a cleaner three-icon bar with an overflow menu for secondary actions.
- Updated the Alpine Linux base image to Alpine 3.25.1 and refreshed fallback checksums for Debian 13 and Arch Linux.
- Updated Void Linux to install Nmap directly via XBPS in the Software Center.
- Updated failed Software Center package cards to display the error summary and a View Logs button directly on the card.

### What's Fixed
- Fixed container downloads that silently produced empty rootfs folders when a download failed or redirected, causing missing shell errors on launch.
- Fixed touch and mouse wheel scrolling inside full-screen terminal apps like OpenCode and Neovim.
- Fixed text selection handles clipping outside the screen near the edges of the terminal.
- Fixed the soft keyboard covering password fields in the Setup Wizard configuration step.
- Fixed crashes related to background foreground-service notifications, failed one-shot desktop helper processes, and text input in Native X11 sessions.

## [1.10.1] - 2026-12-03

### What's New
- Added an in-app donation screen for Google Play users with repeatable Bronze, Silver, Gold, and Diamond supporter tiers.
- Added unlockable Bronze, Silver, Gold, and Diamond app color themes and matching custom app icons for Play Store supporters.
- Added a vector adaptive app icon and Android Material You monochrome themed icon support across all builds.

## [1.10.0] - 2026-12-02

### What's New
- Added an embedded Native X11 display engine as the default option for graphical desktop sessions, with live screen resizing, a visible pointer in trackpad mode, and a staged desktop startup screen.
- Added bidirectional clipboard sync between Android and the Linux desktop when using Native X11.
- Added audio forwarding for desktop sessions so Linux apps can play sound through your Android device speaker, with a quick mute toggle in the desktop toolbar and a setting to turn it on or off.
- Added LXQt, Openbox, and i3 as installable desktop environments and window managers alongside XFCE 4, with one-tap Phone, Tablet, Desktop, and Monitor HiDPI scaling and layout presets.
- Added Trisquel 11 LTS (Aramo) as a GNU FSDG-compliant free software distribution across ARM64, x86_64, and ARMv7.
- Added customizable desktop quick-key toolbar shortcuts, a collapsible quick-keys bar, and 1440p and 4K external monitor resolution presets.

### What's Changed
- Improved container and desktop responsiveness across terminal and graphical sessions by speeding up Linux execution on supported devices and disabling unnecessary desktop animations.
- Improved physical mouse and trackpad scroll and right-click handling in Native X11 sessions, including two-finger tap right-click without accidental menu popups during scrolling.
- Updated the featured container card on the Dashboard so tapping it opens the container overview.
- Kept the legacy VNC display engine available as a selectable fallback under Desktop session settings.

### What's Fixed
- Fixed terminal startup failures on some Android 13 devices caused by missing system graphics libraries.
- Fixed an issue where pressing Enter on Samsung Keyboard and similar soft keyboards could type the previous terminal command a second time.
- Fixed the bottom taskbar in Android PC Mode overlapping bottom controls after switching tabs.
- Fixed physical keyboard Esc and Ctrl shortcuts not reaching terminal apps like Vim in Android PC Mode.

## [1.9.1] - 2026-11-27

### What's Changed
- Updated the LinuxOnAndroid Classic app theme and default terminal color scheme to an Android green and dark forest-charcoal palette in both light and dark modes.
- Moved the About screen into Settings so the bottom navigation bar stays clean with four tabs: Dashboard, Terminal, Desktop, and Settings.
- Updated container subtitles on the Dashboard to show architecture and runtime details instead of repeating the distribution name.
- Added desktop session logs to debug reports in Settings to make troubleshooting display issues easier.
- Added recent community bug hunters to the in-app Credits section.

### What's Fixed
- Fixed package upgrade and installation errors on Ubuntu 26.04 where core commands like mkdir and basename could fail during updates.
- Fixed desktop sessions discarding startup output so diagnostic logs are now saved when starting a graphical desktop.
- Prevented the app from being moved to external Adoptable Storage to avoid terminal startup linker errors on affected Android devices.

## [1.9.0] - 2026-11-24

### ✨ New Features
- **Material 3 Expressive UI Redesign & Themes**: Redesigned every screen across the app (Dashboard, Container Overview, Software Center, Container Settings, Setup Wizard, Desktop, Terminal header/tabs/extra keys, Settings, About, Welcome, and What's New) with unified tonal surfaces, segmented lists, concentric progress rings, Plus Jakarta Sans headlines, JetBrains Mono technical chips, `ModalBottomSheet` dialogs, and rounded Material icons. Added persistent **App Theme** (`System`, `Light`, `Dark`) and **Dynamic Color** (`Material You` vs `LinuxOnAndroid Classic` palette) toggles in Settings, plus a new warm `LinuxOnAndroid` default terminal color theme.
- **Expanded Software Center Catalog (33 1-Click Packages)**: Refactored 1-click software recipes into modular per-package files under `model/software/` and expanded the Software Center from 9 to 33 packages across all 7 distributions (`apt`, `dnf`, `apk`, `pacman`, `xbps`):
  - **Developer Tools**: C/C++ (Clang, CMake, GDB), Go, Rust & Cargo, PHP CLI, Ruby, and **VS Code (Desktop) (Beta)** (glibc distros, with `--no-sandbox` support).
  - **Web & Database**: PostgreSQL, MariaDB (MySQL), and Redis.
  - **CLI & System Utilities**: CLI Power Tools (`tmux`, `htop`, `jq`), `btop` & Fastfetch, Zsh, `aria2`, and Rclone.
  - **Creative & Media**: **Blender (Beta)**, **Kdenlive Video Editor (Beta)**, **GIMP (Beta)**, and **FFmpeg**.
  - **Apps & Productivity**: **LibreOffice (Beta)**, **Geany IDE (Beta)**, and **Mozilla Firefox (Beta)** (native or snap-free Mozilla release).
  - **Remote & Networking**: iPerf3, Nmap (where packaged), and Wireshark CLI (`tshark`).
- **Desktop GUI Apps Released as Beta**: Marked the 7 Desktop GUI applications (`VS Code`, `Blender`, `Kdenlive`, `GIMP`, `LibreOffice`, `Geany`, `Firefox`) with in-app **BETA** badges and an issue-reporting banner linking to GitHub Issues and Discord. These apps currently run using software rendering until hardware-accelerated GPU support is added, so users may encounter distribution-specific bugs or slower rendering.
- **"What's New" Update Screen**: Added a dedicated What's New screen that automatically displays key update highlights and where-to-find steps on first launch after updating for existing users (without showing on fresh installs), along with a Settings toggle and manual review button.
- **Software Center Search & Filters**: Added a real-time search bar, `All` / `Installed` / `Available` filter chips with live package counts, **Apps & Productivity** and **Creative & Media** categories, and richer Material icons.
- **Full 1-Click Package Uninstall Support**: Added uninstall support for all 1-click Software Center packages across all 7 supported distributions (`apt`, `dnf`, `apk`, `pacman`, `xbps`). Running services (VNC, `ttyd`, `code-server`, NGINX, OpenSSH, Redis) are stopped cleanly before removing packages and generated wrapper scripts, with a confirmation dialog and live uninstall logs on every `SoftwareCard`.

### 📦 Distribution & Package Updates
- **Updated Base Images**: Upgraded Debian to **Debian 13 (Trixie)**, Fedora to **Fedora 45**, and Alpine Linux to **Alpine 3.24.4** with updated SHA-256 checksums and backward-compatible legacy container ID resolution.
- **Multi-Distro 1-Click Package Fixes**:
  - Updated `android_dev` recipes for Debian 13 and Kali (`default-jdk-headless`), Fedora 45 (`java-latest-openjdk-headless`, `android-tools`, and `gradle`), and Alpine 3.24 (`openjdk17-jdk`, `android-tools`, `gradle`).
  - Fixed Void Linux `node_dev` (removed nonexistent `npm` package, bundled in `nodejs`) and `nginx_web` (added `xbps-install -Suy` before install).
  - Fixed Arch Linux `x86_64` mirror/keyring initialization and switched `pacman -Syy` to `pacman -Syyu` to prevent `openssl` partial-upgrade conflicts.

### 🐛 Desktop & Container Compatibility
- **PRoot `/dev/shm` Support**: Bind-mounted a host `dev_shm` directory to `/dev/shm` in `PRootEngine` so Chromium/Electron applications do not crash on missing shared memory.
- **Debian/Ubuntu `systemd-sysusers` Account Creation Fix**: Removed the legacy `/usr/bin/systemd-sysusers` no-op stub (and auto-cleaned it on existing containers) so Debian/Ubuntu `postinst` scripts such as `polkitd` and `synaptic` fall back to `adduser`/`addgroup` and configure cleanly.
- **Android 12+ Phantom Process Killer Mitigation**: Trimmed unneeded XFCE/D-Bus background daemons (`gvfs*`, `localsearch-3`, `tumblerd`, `xdg-desktop-portal*`, `at-spi-bus-launcher`, `ssh-agent`, `gpg-agent`), added orphaned desktop process cleanup between sessions, and replaced `"Unknown VNC connection error"` on `EOFException` with an actionable explanation.
- **TigerVNC Binary Fallback**: Added `Xtigervnc` fallback detection in `vncserver` and desktop installation checks for Debian, Ubuntu, and Kali.
- **Minimum Android Version (API 24 / Android 7.0)**: Raised minimum supported SDK from Android 6.0 (API 23) to Android 7.0 (API 24) to support the latest Jetpack Compose Material 3 libraries.

## [1.8.2] - 2026-11-12

### 🐛 Bug Fixes & Compatibility
- **Android 6-12 Terminal Launch Crash (`NoSuchMethodError`)**: Replaced Java 11 `InputStream.readNBytes(4)` calls in `PRootEngine` and `RootfsMigration` with an Android API 23+ compatible ELF header reader (`DesktopConfigHelper.isElfBinary`), fixing crashes on devices running Android 12 and older when starting terminal sessions, installing packages, launching desktops, or migrating containers.
- **Terminal Resize Thread-Safety (`NullPointerException`)**: Synchronized `TerminalEmulator` buffer access, scrolling, text extraction, and `resize()` against `appendBytes()` so concurrent PTY output on background threads can no longer race with UI thread terminal resizing or rendering.
- **Package & Desktop Install Log ANR**: Virtualized the Desktop setup log viewer with `LazyColumn` and capped `packageInstallLogs` / `installLogs` to the most recent 32 KB via `DesktopConfigHelper.appendBoundedLog`, preventing main-thread `nDrawTextRun` layout freezes during long `apt`/`pacman`/`dnf` installations.
- **Android PC Mode / Taskbar Bottom Padding (Issue #57)**: Applied `WindowInsets.navigationBars` bottom insets across non-compact layouts and active Terminal/Desktop sessions in `MainAppContent`, preventing persistent Android PC Mode taskbars from overlapping bottom controls and extra-keys bars.
- **Web Terminal & VS Code Server Launch Stability**: Replaced `pkill -f` with exact process matching (`pkill -x` / `killall -9`) in `buildTtydLaunchCommand` and `buildCodeServerLaunchCommand` to prevent launch shells from self-terminating when starting `ttyd` or `code-server`.

## [1.8.1] - 2026-11-11

### 💖 Community, Supporters & Links
- **Expanded Project Supporters List**: Updated the in-app Credits Supporters section to recognize all Patreon, Buy Me a Coffee, and YouTube supporters (Alen, Many Fun Adventures, Old PC Gunk (and stuff), ShoaffSquatch, Swamp Gaming Network, насэр Хорр, Alcove Electronics Workshop, and Ian Scales).
- **In-App Buy Me a Coffee Action**: Added a dedicated "Buy Me a Coffee" button alongside "Join Patreon" in the Credits Supporters section and updated Credits wording to "Supporters" across English and German translations.
- **Updated Buy Me a Coffee Links**: Pointed all Buy Me a Coffee support links across the app, README, and GitHub funding metadata to `https://www.buymeacoffee.com/devwithzachary`.
- **Updated Discord Community Invite**: Updated all Discord community invite links across the app and documentation to `https://discord.gg/QdT9yCrKmV`.

## [1.8.0] - 2026-10-28

### 🖥️ Built-in Graphical Desktop Access
- **New Desktop Navigation Tab**: Added a dedicated Desktop tab to both mobile bottom navigation and large-screen navigation rails, allowing users to start, manage, and view graphical desktop sessions directly within the application.
- **High-Performance Native VNC Engine**: Engineered an ultra-lightweight, pure-Kotlin RFB 3.8 client that connects directly to the container's TigerVNC display server over loopback TCP (port 5901). Provides sub-2ms rendering latency, 60 FPS hardware-accelerated drawing, and minimal memory usage without requiring heavy external dependencies or WebView overhead.
- **Automated Desktop Package Provisioning**: Automatically detects if XFCE 4 desktop and TigerVNC display server packages are installed in the selected container. If not yet installed, the app runs the package installation pipeline with a dedicated full-height auto-scrolling terminal view and locked 2-line status display before launching the desktop.
- **Distro-Native Graphical Package Managers**: Bundled desktop package managers alongside XFCE for intuitive software management (Synaptic on Debian, Ubuntu, and Kali; Octopi on Arch; dnfdragora on Fedora; OctoXBPS on Void).
- **Intuitive Touch & Trackpad Control Modes**: Built-in Direct Touch mode (single tap left-click, touch-and-drag, long-press right-click with haptic feedback) and modern Trackpad mode (relative cursor movement, single-finger tap left-click, two-finger tap right-click with haptics, two-finger vertical scrolling, and double-tap drag without requiring on-screen click buttons). Set Trackpad mode as the default control mode, with one-tap switching to Touch Screen in the launcher card and session toolbar.
- **Configurable Desktop Login User**: Follows container default user rules (logging in as the default user such as ubuntu or debian instead of root), with an interactive user switcher in both the desktop launcher card and the active desktop session menu.
- **Quick Linux Keys Ribbon & Soft Keyboard**: Integrated an on-screen helper toolbar with Linux keys (Esc, Tab, Ctrl, Alt, Shift, Super, Del, Arrows, Enter) and full Android software keyboard / physical hardware keyboard input routing.
- **Flexible Display & Resolution Options**: Supports instant resolution switching (Automatic Screen Space, 1280x720 HD, 1920x1080 FHD, 1024x768 XGA, 1280x800 WXGA, and custom device screen matching), fit-to-screen scaling, and session restart/stop controls.
- **Automatic Screen-Space Resolution**: Configured the default resolution to Automatic (Match Screen Space), dynamically calculating the exact physical pixel dimensions between the top bar and Linux hotkeys ribbon for a 1:1 pixel-perfect fullscreen canvas.
- **Display Scaling & UI Size Options**: Added a Display Scale selector (100%, 125%, 150%, 175%, 200%) in resolution settings for Automatic resolution, persisted automatically for future sessions. This renders desktop windows, fonts, and controls significantly larger and touch-friendly on high-DPI screens while preserving the exact device aspect ratio and filling available screen space without letterboxing.
- **Dashboard Quick Desktop Launchers**: Added a quick "Desktop" launch button to container overview cards on the Dashboard for containers with desktop packages configured (alongside the Terminal button and in the long-press context menu), plus an "Open Desktop Session" shortcut in the Quick Session launcher.
- **Adaptive Multi-Row Button Layouts**: Constrained container card action buttons on the Dashboard and UI display scale chips in the resolution popup dialog to a maximum of 3 buttons per row (with single-line labels), moving extra launcher buttons and chips onto subsequent rows to eliminate text wrapping on narrow mobile screens.
- **Orientation Adaptation & Dynamic Sizing**: Retains the active Desktop tab across device orientation changes. When rotating while using Automatic resolution, displays an in-app prompt allowing users to restart VNC matching the newly available portrait or landscape screen dimensions.
- **Desktop Environment Package Versioning**: Added automatic version detection for desktop environments, notifying users when updated package recipes and graphical tools are available.
- **Multi-Distribution Desktop Integration**:
  - **Coordinated XFCE Session Startup**: Orchestrated `xstartup` across all distribution templates via `exec startxfce4` to coordinate window management (`xfwm4`), desktop panels (`xfce4-panel`), and settings daemons (`xfsettingsd`).
  - **PRoot D-Bus Daemon Persistence**: Configured D-Bus launch syntax to maintain daemon lifecycle during active container sessions without premature disconnect triggers.
  - **Pure Shell Bubblewrap Shim**: Integrated a lightweight `/bin/sh` shim preserving process file descriptors for sandboxed guest libraries (such as Glycin and WebKit).
  - **Fedora Desktop Integration**: Pre-provisioned valid 32-character machine IDs, masked `/sys/fs/selinux` to prevent Android SELinux AVC kernel denials, pre-launched `xfconfd`, and bundled `rsvg-pixbuf-loader` for SVG icon rendering.
  - **Arch Linux Desktop Integration**: Integrated Bubblewrap bypass shims, disabled window manager compositor conflicts, and tuned Glycin loader environment flags (`GLYCIN_DISABLE_SANDBOX=1`) for immediate, smooth rendering out of the box.
  - **Void Linux Desktop Typography**: Bundled `dejavu-fonts-ttf` and `font-misc-misc` to provide crisp typography and icons across all graphical applications.
  - **Automated Container Integrity Migrations**: Built migration step 17 to automatically deploy modern `xstartup` configs, machine IDs, and display server shims across all containers.
- **Header & Layout Streamlining**: Removed redundant page headers from the Desktop launcher and Settings views to match the Dashboard, Terminal, and About pages, maximizing screen real estate and relying on bottom navigation tabs.
- **Full-Width Resolution Selector**: Upgraded the Desktop launcher card resolution button to a full-width selector directly beneath the resolution info to eliminate awkward multi-line text wrapping on narrow mobile screens.
- **System Status Bar Insets Protection**: Padded the Desktop session top toolbar with Android system status bar insets, preventing top bar controls from overlapping with the clock, battery indicators, or camera cutouts.

### 🚀 Distribution & Installation Management
- **Arch Linux Provisioning Stability**: Enforced exact process name matching (`pkill -x`) for background GPG daemons (`gpg-agent`, `dirmngr`) to eliminate signal self-termination during package operations. Added `--overwrite "*"` to pacman invocations to safely resolve untracked file conflicts, sanitized quote escaping in `vncserver` wrappers, and ensured seamless container creation.
- **Dynamic Checksum Verification**: Added automatic remote checksum downloading alongside rootfs images for rolling and latest distributions (Ubuntu 26.04 LTS, Debian 12 Bookworm, Kali Rolling). Supports multi-format checksum parsing (GNU format, BSD format, MD5, raw hex) with bundled fallback verification to eliminate hash mismatch errors when upstream mirrors publish updates.
- **Wizard Redownload & Recovery Controls**: Added prominent "Redownload & Retry" and "Choose Different Distribution" buttons when rootfs download or checksum verification fails, ensuring users are never trapped on the installation failure screen.
- **Wizard Back Navigation & Recovery**: Gracefully handles device back button navigation on installation failure steps, allowing users without existing containers to return to distribution selection without getting stuck.
- **Release-Pinned Distribution Strategy**: Pinned official stable release artifacts and hashes for distributions without floating checksum files (Alpine Linux 3.21.3, Fedora 44-1.7, Void Linux 20250202, Arch Linux x86_64 2026.10.01 / ARM MD5).

### 🧹 Architecture & Codebase Modernization
- **Decomposition of Monolithic Screens**: Refactored large composable screens into modular, single-responsibility components and step coordinators:
  - **Container Settings**: Decomposed 1,600+ line `ContainerDetailSettingsTab` into focused cards (`ContainerInfoCard`, `ContainerUpgradeCard`, `ContainerBackupCard`, `ContainerStorageCard`, `ContainerAccountCard`, `ContainerNetworkCard`, `ContainerRemoteAccessCard`, and `ContainerDangerZoneCard`).
  - **Setup Wizard**: Decomposed 1,100+ line `WizardScreen` into modular step composables (`WizardDistroStep`, `WizardConfigStep`, `WizardPermissionsStep`, and `WizardInstallStep`).
  - **Application Settings**: Decomposed 1,000+ line `SettingsScreen` into modular settings cards (`AppUpdatesCard`, `TerminalAppearanceCard`, `BackgroundServiceCard`, and `SystemDiagnosticsCard`).
- **Centralized Desktop Script Generation**: Consolidated redundant `xstartup`, `vncserver`, and wrapper script generation logic from `PRootEngine`, `DistroCatalog`, `RootfsMigration`, and `NetworkShims` into a unified `DesktopConfigHelper`.
- **Dead Code Purge**: Removed unused legacy components, including `PackageTestRunner`, `AptInstallCard`, `SoftwareHubScreen`, and obsolete string resources.
- **Package & Naming Standardization**: Consolidated hotkey management into `ui/util/HotkeyManager`, removed orphaned directories, and aligned composable function names with filenames across container detail tabs.

## [1.7.2] - 2026-10-19

### 🛡️ Security & Privacy Hardening
- **Loopback Binding by Default**: Hardened Web Terminal (ttyd), VS Code Server (code-server), and TigerVNC services to bind exclusively to loopback (`127.0.0.1`) by default, preventing unintended network exposure and unauthorized access over public Wi-Fi or local networks.
- **Opt-In LAN Access & Authentication**: Added dedicated Remote Access & LAN Sharing toggles in container settings for Web Terminal, VS Code Server, and VNC Server. LAN access requires explicit opt-in:
  - **Web Terminal (ttyd)**: Enforces HTTP Basic authentication using the container's configured user credentials (`-c user:password`) when LAN access is enabled.
  - **VS Code Server (code-server)**: Enforces password authentication when exposed to the network. Users can set their own custom password or auto-generate secure passwords with one-tap copy and visibility controls in container settings.
  - **TigerVNC**: Requires password authentication (`SecurityTypes VncAuth`). Users can configure their own custom VNC password directly from container settings with copy and random generation support.
- **Rootfs Download Integrity Verification**: Added streaming SHA-256 checksum verification in `RootfsManager` across all supported distribution rootfs downloads, preventing man-in-the-middle attacks or mirror tampering. Corrupted or invalid archives are aborted and purged immediately.
- **Binary Download Integrity Verification**: Pinned official SHA-256 checksums for fallback `ttyd` binary installations and verified via `sha256sum -c`.
- **Arch Linux Mirror Security & Keyring Initialization**: Switched Arch Linux ARM rootfs downloads to HTTPS and removed pacman signature checking bypass (`SigLevel = Never`) in favor of proper pacman keyring initialization (`pacman-key --init && pacman-key --populate archlinuxarm`).
- **Backup Data Protection**: Hardened backup configuration by setting `android:allowBackup="false"` and configuring explicit exclude rules in `data_extraction_rules.xml` and `backup_rules.xml`. This prevents Android Auto Backup and device transfers from copying private container data, SSH keys, or VNC credentials.
- **Opt-In Release Update Checks**: Switched automatic GitHub release update checks to opt-in (disabled by default on startup), ensuring no unsolicited network requests are made during cold boot and complying with F-Droid inclusion policies.

### 🧹 Build Hygiene & Packaging Optimization
- **Native Sources Provenance & License Auditing**: Added formal provenance documentation (`external/PROVENANCE.md` and `external/README.md`) recording upstream repository links, commit hashes, authors, and licenses for vendored `termux/proot`, `termux/libandroid-shmem`, and Samba `talloc` sources. Added missing LGPL-3.0 license file for talloc.
- **F-Droid Metadata Recipe Cleanup**: Updated `com.devwithzachary.completelinuxinstaller.yml` to retain only the latest build entry and pinned git commits to official release tags.
- **F-Droid Pipeline & Deprecation Warning Cleanup**: Resolved recurrent `[CXX5106]` build warnings across F-Droid CI pipelines and local container environments. Added automated property sanitization in `settings.gradle.kts` and `scripts/build_native_libs.sh` to strip deprecated `ndk.dir` definitions, aligning fully with Android Gradle Plugin 9.0 declarative NDK version pinning.
- **APK Packaging & Signature Verification**: Expanded packaging resource exclusions in `app/build.gradle.kts` to omit non-runtime library metadata (`*.version`), license files (`LICENSE*`, `NOTICE*`), and AGP protobuf tracking files (`version-control-info.textproto`, `app-metadata.properties`). This completely eliminates over 150 signature verification warnings during F-Droid `apksigner verify` auditing while strictly preserving runtime coroutine service loader definitions (`META-INF/services/*`).
- **Linux Release Build Streamlining**: Updated `scripts/build_release_linux.sh` to eliminate manual `ndk.dir` specification during headless containerized release artifact generation.

## [1.7.1] - 2026-09-21

### 🐛 Bug Fixes & Reliability
- **Alpine Linux Installation & Symlink Resolution**: Resolved an issue where installing Alpine Linux failed during first-launch setup with a `'/bin/sh' not found` error. Added guest-aware symbolic link resolution for absolute symlinks (such as BusyBox `/bin/sh` and `/bin/ash`), ensuring guest shells are accurately detected on Android host filesystems.
- **Container Cleanup Protection & Grace Period**: Hardened container lifecycle management with an automatic 30-minute grace period, preventing newly created or active installations from being inadvertently removed during background status refreshes.
- **Multi-Distro Release Testing Framework**: Built a comprehensive automated test framework (`scripts/test_distro_installations.sh` and `DistroInstallationFrameworkTest.kt`) to verify download availability, archive integrity, and PRoot execution across all supported distributions prior to releases.
- **Terminal Multi-Tab Switching**: Resolved an issue where tapping tabs in the terminal tab strip failed to switch sessions, leaving the view stuck on the most recently opened tab.
- **Terminal Top Bar Layout & Session Stop Protection**: Constrained title text and action button sizing in the terminal top bar to prevent overflow on mobile displays. Resolved an issue where the Stop button was pushed off-screen, causing the keyboard icon to sit on the far right while intercepting stop actions. Added a confirmation safety dialog before terminating active terminal sessions to prevent accidental stops.
- **Process Filter & Hotkey Input Single-Line Constraint**: Constrained the filter processes input in the Active Processes card and the custom hotkey input in the hotkeys dialog to strictly single-line text fields with ellipsized placeholders, preventing awkward multi-line text box expansion on phone displays.
- **Terminal `clear` Command & Scrollback Wiping (Issue #48)**: Added full support for the XTerm `CSI 3 J` (Erase Saved Lines) control sequence, ensuring that running `clear` in Linux shells fully erases the scrollback history rather than pushing previous output out of view.
- **Terminal Reset Sequence (ESC c / RIS)**: Added support for the standard `ESC c` reset sequence to wipe active buffers, reset scrollback history, restore cursor position, and clear terminal margins.
- **Context Menu "Clear Buffer" Enhancement**: Updated the terminal context menu's "Clear Buffer" action to immediately clear both visible screen and scrollback buffers while signaling the shell to refresh the prompt.
- **Touch Gesture Conflict Resolution**: Refactored context menu modifier handling to eliminate pointer-down event consumption that previously intercepted and cancelled regular tap events on clickable elements.
- **Terminal Session Size & Refresh Synchronization**: Switched and newly created terminal tabs now immediately synchronize viewport dimensions and trigger an instant canvas redraw.
- **Session Input & Selection Isolation**: Automatically clears text selection highlights and uncommitted keyboard buffers when switching between concurrent terminal tabs.

### 🛡️ Security & Terminal Improvements (Issue #45)
- **Password Input Prediction & Learning Suppression**: Configured password fields across setup wizard and container management dialogs with dedicated password input flags and secure visual transformations. Third-party keyboards (e.g. Gboard, SwiftKey) are explicitly prevented from displaying credentials in word prediction strips or saving them to personal learning dictionaries.
- **Terminal Autocorrect Suppression**: Configured the full terminal input to use URI keyboard flags with autocorrect and auto-capitalization disabled, reliably preventing keyboards from autocorrecting shell commands without triggering password manager autofill prompts.
- **Root Password Reset Authorization**: Secured the root password modification workflow in container settings by requiring verification of the current root password prior to applying new credentials. Implemented high-performance standard Unix crypt verification with PRoot authentication fallbacks.
- **Termux-Style Extra Keys Grid**: Redesigned the terminal extra keys row from an asymmetrical horizontally drifting ribbon into an aligned equal-width 7-column grid layout modeled after Termux. Pinned essential navigation and modifier keys (ESC, TAB, CTRL, ALT, PASTE, Up, Down) to permanent column positions, with secondary and custom keys paginated smoothly to lock in muscle memory.

### 🧹 Codebase Refactoring & Lint Quality
- **Container Detail Screen Modularization**: Decomposed the monolithic 1,840-line `ContainerDetailScreen.kt` into modular tab components (`ContainerDetailOverviewTab.kt`, `ContainerDetailSoftwareTab.kt`, `ContainerDetailSettingsTab.kt`), significantly improving code maintainability and testability.
- **Distro Catalog Modularization**: Decomposed the 1,050-line `DistroCatalog.kt` into dedicated distribution definition files (`UbuntuDistro.kt`, `DebianDistro.kt`, `AlpineDistro.kt`, `ArchDistro.kt`, `KaliDistro.kt`, `VoidDistro.kt`, and `FedoraDistro.kt`) under `model/distros/`.
- **Rootfs Archive Extractor Extraction**: Extracted low-level archive streaming, TAR header processing, and directory unwrapping from `RootfsManager.kt` into a standalone `RootfsArchiveExtractor.kt` engine.
- **Dracula ANSI Color Palette Fix**: Fixed Dracula theme bright magenta ANSI color code missing full opacity alpha channel (`0xFFD6ACFF`).
- **Settings State Recomposition Fix**: Resolved custom ANSI color palette mutation bugs where in-place array updates prevented Jetpack Compose color pickers from triggering recomposition.
- **Android NewApi Lint Resolution**: Resolved 20 Android API level lint errors across filesystem symlink operations, container management, and process handling, achieving 0 lint warnings and errors.

## [1.7.0] - 2026-09-15

### 🌐 PRoot Network Diagnostics & VNC Session Management
- **Transparent Network Shims (netstat, ss, ip)**: Injected intelligent shims into `/usr/local/bin` that bypass Android 10+ SELinux restrictions (proc_net read denials and netlink permission errors). Standard diagnostic commands like `netstat -ltnp | grep 5901` and `ss -tl` now accurately report listening server sockets and associated process names.
- **TigerVNC Session Management (vncserver -list & -kill)**: Overhauled the TigerVNC wrapper script across all distributions to fully support `vncserver -list` (displaying active X displays, RFB ports, and PIDs), graceful termination with lock/socket cleanup via `vncserver -kill :<display>`, and `-help` documentation.
- **Local & Wi-Fi Connection Hints**: Starting TigerVNC now displays actionable local (`127.0.0.1:<port>`) and local Wi-Fi connection addresses (`<wifi_ip>:<port>`), along with session management commands.
- **Accurate Local IP Resolution (hostname -i)**: Automatically maps the host device's primary Wi-Fi/LAN IPv4 address to the container hostname in `/etc/hosts` and `/usr/local/bin/hostname`, ensuring `hostname -i` and `hostname -I` resolve to the network IP rather than solely returning `127.0.0.1`.
- **Network Interface Synchronization**: Generates `/etc/network/proot_interfaces.conf` from Android host network interfaces to provide seamless fallback for `ip addr` when netlink socket queries fail.

### 🐳 1-Click Docker & Container Tools
- **Rootless Container Execution (udocker)**: Added a 1-click preset in the Software Hub to install and configure Docker tools with udocker, allowing users to pull and run containers from Docker Hub directly in Android user-space without root privileges or kernel cgroup requirements.
- **Official Docker CLI & Docker Compose**: Installs standard docker and docker-compose tools, with smart CLI delegation to udocker for seamless local execution while retaining full support for remote daemons via DOCKER_HOST.
- **Universal Multi-Distro Support**: Tailored package installations across all 7 supported distributions (Ubuntu, Debian, Fedora, Alpine, Arch Linux, Kali, and Void) with automated user-space engine initialization.
- **System Monitor Integration**: Real-time detection and service naming for standard Docker daemon network ports (2375 HTTP, 2376 TLS).

### 🌐 Browser-Based Web Terminal (ttyd Local Sharing)
- **Local Wi-Fi Web Terminal**: Added a 1-click preset in the Software Hub to install and launch ttyd, allowing instant full terminal access in any browser on your laptop, desktop, or tablet over local Wi-Fi without needing an SSH client or credentials.
- **Zero-Password Interactive Access**: Runs with `--writable` (`-W`) and automatically attaches to `/bin/bash` (or `/bin/sh`) inside the container rootfs for instant web-based xterm access.
- **Intelligent Port Fallback**: Listens on port 8080 by default, with automatic detection and seamless fallback to port 7681 if port 8080 is occupied by NGINX or VS Code Server.
- **Dedicated Quick Service Launcher**: Integrated 1-tap "Web Terminal" launcher button into Container Overview Quick Services, refactoring the service panel into balanced rows for classic daemons and web workspaces.
- **Universal Multi-Distro Support**: Configured across Ubuntu, Debian, Fedora, Alpine, Arch, Kali, and Void with automated fallback to the official upstream standalone ttyd binary.
- **System Monitor Integration**: Detects ttyd listening on ports 8080 and 7681 with 1-click "Open in Browser" action.

### 💻 1-Click VS Code Server (code-server)
- **Visual Studio Code in the Browser**: Added a 1-click preset in the Software Hub to install and launch code-server, bringing the full VS Code desktop IDE experience (extensions, syntax highlighting, file explorer, and integrated terminal) directly into Google Chrome or any browser on your phone, tablet, or PC.
- **Universal Multi-Distro Support**: Fully configured across all 7 supported distributions (Ubuntu 26.04, Debian 12, Fedora 44, Alpine 3.21, Arch Linux ARM, Kali Rolling, and Void Linux) with automated fallback to standalone self-contained binaries.
- **Port Conflict Handling & Instant Access**: Automatically launches with passwordless authentication (`--auth none`) on port 8080 (or port 8443 if 8080 is occupied by NGINX).
- **Quick Service Launcher**: Added a dedicated VS Code launcher button to Container Overview Quick Services for 1-tap startup.
- **System Monitor Integration**: Real-time detection of VS Code Server listening on ports 8080 and 8443 with 1-click "Open in Browser" action.

### 🐧 Fedora Distribution & DNF Package Management
- **Official Fedora 44 Support**: Added official support for Fedora 44 as a full container distribution in the Multi-Distro Setup Wizard with signature Fedora Blue theme accents.
- **Upstream Release Images**: Downloads pure, official rootfs builds directly from `download.fedoraproject.org` for ARM64 and x86_64, eliminating dependencies on third-party images.
- **Native DNF Package Manager**: Full bootstrap and command-line integration for Fedora's `dnf` package manager with automated cache controls (`keepcache=0`) to preserve device storage.
- **Complete 1-Click Software Stacks**: Tailored installation and launch scripts for XFCE 4 Desktop with TigerVNC, Python 3 Developer Stack, Node.js Stack, Android Development Environment, NGINX Web Server (remapped to port 8080), and OpenSSH Server with PAM-permit authentication and permission management.
- **Cross-Architecture User Provisioning**: Automated user and wheel group account initialization with password configuration, PAM security definitions, and non-root sudo access.
- **SELinux Container Hardening**: Automatically configures `/etc/selinux/config` with `SELINUX=disabled` on DNF rootfs images to suppress `selinux_status_open()` netlink warnings in PRoot.
- **TigerVNC Server Wrapper Stability**: Hardened TigerVNC server wrapper script generation, eliminating bash parameter escaping errors and ensuring reliable XFCE desktop initialization.

### 📂 Dedicated Per-Container Storage & Import/Export Bridge (`/external`)
- **App-Specific External Storage Directory**: Automatically provisions a dedicated camelCase folder for each container under `/sdcard/Android/data/com.devwithzachary.completelinuxinstaller/files/<containerName>` (e.g. `ubuntuContainer`, `voidLinux`) and auto-mounts it to `/external` inside Linux.
- **Unrestricted POSIX Permissions**: Because it resides in app-specific storage, all file types (.sh scripts, .zip archives, source code, binaries) have full POSIX read, write, and execute permissions without Scoped Storage filtering or restricted permissions.
- **In-App SAF Import/Export Bridge**: Easily import any file from Android storage or Downloads directly into `/external` via system document pickers, and export files from `/external` to Android storage with 1-tap.
- **1-Tap File Manager Integration**: Clickable directory card in Container Settings displays the full folder path and launches your file manager directly to that container's folder with automatic clipboard fallback.
- **Automatic Startup Migration**: Automatically migrates existing and legacy containers on first launch, ensuring external directories are assigned, disambiguated with numbers for collisions, and created on disk.

### 🎨 Terminal Theming & Fun Typography Options
- **Expanded Font Selection**: Added playful and expressive font family options (Cursive, Casual, Serif, and Sans Serif) to Settings alongside classic developer monospace fonts (JetBrains Mono, Ubuntu Mono, System Monospace) and the CyberGlyphs symbol set.
- **Optimized Character Spacing & Glyph Scaling**: Balanced character cell advance widths and added automatic horizontal glyph scaling for proportional fonts to eliminate wide gaps between letters while preserving strict monospace grid alignment for developer fonts.
- **Dynamic In-Terminal Rendering & Preview**: All fonts automatically render across active terminal sessions and update the interactive live theme preview box in Settings.

### 🔤 Terminal Text Selection & Multi-Screen Scrolling
- **Buffer-Anchored Selection**: Fixed text selection so coordinates are tracked in absolute buffer space across scrollback history and active screen lines, ensuring selected text remains firmly anchored to content when swiping, dragging, or scrolling the terminal.
- **Edge-Drag Auto-Scrolling Handles**: Dragging either selection handle near or past the top or bottom edges of the screen automatically scrolls the terminal and dynamically expands the selection across multi-screen output.
- **Multi-Screen Text Copying**: Updated `getSelectedText` to extract lines across any number of scrollback and visible screen rows, eliminating previous screen-clamping limits.
- **Buffer-Wide Select All**: "Select All" in the selection toolbar and context menu now highlights the entire terminal scrollback and active buffer.

### ⚙️ System Architecture & Codebase Hardening
- **Native Runtime Stability & Bug Fixes**: Corrected socketcall memory allocation and pointer sizing in `port_switch`, fixed an unconditional GID overwrite in `fake_id0`, resolved IPv6 UDP condition handling, and initialized tracee seccomp result registers.
- **Zero-Warning Toolchain Compliance**: Eliminated all native C compiler warnings across `arm64-v8a`, `armeabi-v7a`, and `x86_64` ABIs and cleaned up Kotlin/Compose deprecation and dead code warnings.

## [1.6.0] - 2026-09-09

### 🖥️ Tablet, Large Screen & Android Desktop Mode Experience
- **Adaptive Scaffold Navigation**: Automatically transitions between a bottom `NavigationBar` on compact phone screens (<600dp) and a sleek vertical `NavigationRail` on medium and expanded displays (>=600dp, 7" & 10" tablets, foldable devices, and desktop mode windows).
- **Two-Column Responsive Dashboard**: Replaces stretched single-column layouts with a balanced 2-column view on expanded screens (>=840dp, 10" landscape and desktop mode) while maintaining a clean single-column view on medium portrait tablets (such as 7" tablets) with the vertical NavigationRail.
- **Adaptive Software Hub Grid**: Software presets and packages automatically arrange into a responsive multi-column grid (`GridCells.Adaptive(320.dp)`), maximizing screen utility on large displays.
- **Responsive Two-Column Settings & Overview**: Displays settings and container overview in an expanded two-column layout on wide displays (>=840dp) and single-column on medium portrait tablets.
- **Centered Setup Wizard & Step 4 Completion**: Centers and bounds setup wizard forms to prevent excessive horizontal stretching, ensuring title, progress descriptions, logs, and completion actions span and center across the full card width.

### ⌨️ Universal Keyboard Shortcuts & Desktop Ergonomics
- **Universal Quick Terminal Shortcut (`Ctrl+Alt+T`)**: Instantly launch or switch to the Linux terminal from any screen in the app when using a physical or Bluetooth keyboard.
- **Top-Level Navigation Shortcuts (`Alt+1` through `Alt+4`)**: Seamlessly switch between Dashboard, Terminal, Software Hub, and Settings using standard keyboard shortcuts.
- **Terminal Tab Shortcuts**: Manage multi-session tabs effortlessly with `Ctrl+Shift+T` (new tab), `Ctrl+Shift+W` (close tab), and `Ctrl+Tab` (switch tabs).
- **Physical Keyboard Auto-Collapse**: Automatically detects physical hardware keyboards to collapse the on-screen extra-keys ribbon for maximum terminal workspace, with a 1-tap top-bar toggle button to restore it whenever needed.

### 🖱️ Mouse Right-Click Context Menus & Hover Feedback
- **Terminal Right-Click Context Menu**: Right-click anywhere in the terminal canvas to open a desktop context menu for Copy, Paste, Select All, Clear Buffer (`\u000c`), and Reset Terminal (`\u001Bc`).
- **Container Right-Click Menu**: Right-click or long-press on any container card on the Dashboard to quickly Launch Terminal, Open Container Details, or Manage Services.
- **Tab Context Menu**: Right-click on terminal tab chips to Rename, Close Tab, or Close Other Tabs.
- **Mouse Wheel Scrolling**: Smooth terminal buffer scrolling using standard mouse scroll wheels (`PointerEventType.Scroll`).
- **Desktop Cursor Hover Feedback**: Dynamic pointer hover cursors (`PointerIcon.Hand` on interactive elements and `PointerIcon.Text` over terminal screens).

### 🤖 F-Droid Distribution & Native Compilation Architecture
- **F-Droid Build Pipeline Compliance**: Configured `com.devwithzachary.completelinuxinstaller.yml` with automated prebuilt binary cleaning (`scandelete`) and offline-safe native source compilation.
- **Automated Native Build Tooling (`build_native_libs.sh`)**: Added a cross-platform compilation script to build `libproot.so`, `libproot_loader.so`, `libproot_loader32.so`, `libtalloc.so`, and `libandroid-shmem.so` across all supported Android architectures (`arm64-v8a`, `armeabi-v7a`, `x86_64`) with NDK toolchain auto-discovery.
- **Vendored Clean Sources (`external/`)**: Added lightweight, clean C source trees for PRoot, talloc, and libandroid-shmem, enabling fully reproducible offline source builds for F-Droid while retaining prebuilt binaries for instant day-to-day Play Store workflows.

## [1.5.0] - 2026-09-07

### 📑 Tabbed Multi-Window Terminal System
- **Concurrent Multi-Tab Terminal**: Launch, run, switch, and manage multiple independent interactive terminal sessions simultaneously within your container rootfs.
- **Dynamic Tab Strip UI**: Scrollable top tab strip with live status indicators (running / stopped), active session highlights, close tab shortcuts (`✕`), and quick `+` new tab creation.
- **Session Renaming & Custom Titles**: Long-press on any tab chip to give it a custom name (e.g. "Web Server", "Database", "Compiler").
- **Container-Specific Tabs**: Open new terminal tabs bound directly into different installed rootfs environments from a single unified screen.
- **Independent PTY Subprocesses**: Each tab operates its own isolated pseudo-terminal (PTY) process, buffering output and maintaining full interactive state in the background.
- **Preset Command Queuing**: Launches service buttons and 1-click software presets reliably with asynchronous command queuing that signals shell readiness and executes commands upon terminal initialization.
- **Terminal Viewport & Keyboard Resize Preservation**: Preserves active prompt and cursor visibility when opening or closing the software keyboard via dynamic viewport resizing and scrollback buffer synchronization.

### 🐧 Multiple Rootfs Distributions & Extended Setup Wizard
- **Multi-Distribution Catalog**: Choose from 6 distinct Linux distributions tailored for different use cases:
  - **Ubuntu 26.04 LTS**: Official LTS base rootfs with APT package manager for general development.
  - **Debian 12**: Ultra-stable lightweight alternative with vast package repositories.
  - **Alpine Linux 3.21**: Minimalist musl/busybox environment (~10MB rootfs) booting instantly with tiny memory footprint.
  - **Arch Linux ARM**: Rolling release distribution featuring the pacman package manager and bleeding-edge software.
  - **Kali Linux CLI Tools**: Security auditing and network forensics environment with Kali Linux repositories.
  - **Void Linux**: Independent general-purpose distribution with XBPS package manager and fast boot times.
- **Multi-Package Manager Engine**: Native bootstrap setup and package manager support for `apt`, `apk`, `pacman`, `dnf`, and `xbps`.
- **Rootfs Symlink & File Extraction Safety**: Preserves and safely unlinks rootfs symlinks without recursive deletion across archive extractions and software package installations.
- **Cross-Distribution User Account Provisioning**: Robust fallback user record generation (`/etc/passwd`, `/etc/group`, `/etc/shadow`) and multi-path `su` binary resolution ensuring seamless terminal logins on Busybox and shadow environments.
- **High-Capacity Archive Extraction Engine**: Streamlined in-memory logging and hardened Tar extractor handling large distributions (e.g. Arch Linux ARM ~790MB archive, ~2.2GB rootfs) with hard-link resolution and heap protection.
- **Tailored 1-Click Software & Desktop Presets**: Pre-configured and tested 1-click presets for XFCE 4 Desktop, TigerVNC Server, NGINX Web Server, and OpenSSH Server tailored specifically for each supported distribution (Debian, Alpine, Arch, Kali, Void, and Ubuntu).
- **First Launch Welcome Screen & Container Architecture Overview**: Introduced an engaging onboarding screen shown prior to the distribution setup wizard on first launch. Clearly explains what LinuxOnAndroid is, outlines how to create your initial container while managing multiple containers later, and reassures users that PRoot virtualization runs 100% in user-space without root, never touching or altering Android system partitions or personal files. Existing users can also review this introduction anytime from the About screen.
- **Ubuntu 26.04 Coreutils & Package Installation Fix**: Resolved an issue where Ubuntu 26.04's default `rust-coreutils` binaries in `/usr/lib/cargo/bin/coreutils/` lacked execution permissions due to Android SELinux hardlink restrictions. Hardened the archive extractor to link via relative symlinks and enforce `+rx` permissions, eliminating `python3.14-minimal` maintainer script failures (exit status 127) during 1-click package installs and accurately propagating subprocess exit codes in `SoftwareInstaller`.
- **Ubuntu 26.04 Wizard Size Estimate**: Updated Ubuntu 26.04 base installed size in the setup wizard to 450 MB (previously 1500 MB).
- **Rootfs Symlink-Aware Package Detection**: Fixed an issue where installed packages using update-alternatives (e.g. XFCE 4 Desktop & TigerVNC via /etc/alternatives/vncserver symlinks) were not marked as installed in the Software list. Added container-relative symlink traversal and binary alias resolution so symlinked binaries on the Android host are correctly detected.
- **Web Server (NGINX) & Universal Service Runner**: Resolved `service: command not found` when launching the web server preset. Ensured complete `$PATH` accessibility (`/usr/local/sbin`, `/usr/sbin`, `/sbin`) across all logins and shells, installed a cross-distribution `/usr/local/bin/service` delegation shim, configured NGINX for unprivileged port 8080 binding on Android, and ensured `/run`, `/var/log/nginx`, and `/var/lib/nginx` write permissions.
- **OpenSSH Server & SFTP Subsystem Conflict Resolution**: Fixed a fatal configuration error (`sshd_config line 115: Subsystem sftp already defined`) caused by duplicate SFTP subsystem declarations across `/etc/ssh/sshd_config.d/00-linuxonandroid.conf` and `/etc/ssh/sshd_config`. Sanitized default subsystem declarations to reliably use `internal-sftp` across package installs, service runners, and container startup hooks.
- **Software Installation Log Viewer**: Streamlined log event handling to deduplicate completion lines while preserving full terminal log history and real-time status updates during 1-click installations.

### 🎛️ Installed Containers Dashboard & Per-Container Overview
- **Three-Tab Container Detail Layout**: Split container details into dedicated "Overview", "Software", and "Settings" tabs with seamless sliding animations and swipe gestures.
  - **Overview Tab**: Live RAM and storage dials, intelligent one-touch service launchers (VNC, NGINX, SSH) with installation checks and 1-tap setup guidance, live process table (`ps aux`), and open listening ports.
  - **Software Tab**: Scoped package installer with category filters, custom package command prompt (`apt`, `apk`, `pacman`, `dnf`), and preset software cards with logs.
  - **Settings Tab**: Scoped rootfs upgrade mechanism with live build version status and inspection logs dialog, container backup and restore (.tar.gz export/import), storage mount (/sdcard bind) configuration, user/account management (root password, add/delete user, default login user selection, sudo permissions), custom network/DNS settings (/etc/resolv.conf), and safe container deletion.
- **Per-Container Storage Tracking**: Accurately calculates real-time disk allocation for each container using filesystem parsing across hard links, displaying per-container usage in Details and total combined storage on the main Dashboard.
- **Isolated Process & Port Monitoring**: Scopes active processes and open TCP listening ports strictly to their specific container via rootfs and process-tree tracing, ensuring inactive containers accurately report zero background processes and open ports.
- **Active Port Listener & PID Validation**: Enhanced open port detection with candidate port probing, process flag extraction (e.g. `-p 2222`), PID liveness checks against `/proc/<pid>/cmdline`, automatic stale PID file cleanup, and a 1-tap refresh button on the Open Ports card.
- **Streamlined Global App Settings**: Focused exclusively on app-wide preferences including GitHub update checks, terminal fonts and 16-color theme palette customization, background keep-alive/WakeLock policies, and diagnostics debug reporting.
- **Multi-Container Diagnostics & Integrity Verification**: Enhanced the system debug report generator to scan all installed rootfs containers, accurately calculating real-time disk sizes and verifying essential filesystem components (/bin/sh, /etc/os-release, /etc/resolv.conf, /etc/passwd, /etc/group, /etc/hosts, and proot runtime binaries).
- **Dedicated Container Deletion Screen**: Full-screen deletion view with animated progress indicators, real-time step updates ("Closing active terminal sessions", "Purging rootfs files, packages, and storage"), and back-gesture protection to safely delete containers and free storage before returning to the dashboard.

## [1.4.0] - 2026-08-28

### 🚀 GitHub Release Update Checker & Play Store Migration Guide
- **Automated GitHub Update Checks**: Added automated release checking against the official GitHub repository releases API (`devwithzachary/LinuxOnAndroid/releases/latest`), notifying users immediately when newer versions and bug fixes are available without waiting for Google Play review delays.
- **Play Store Migration & Cryptographic Signature Guide**: Integrated comprehensive migration instructions explaining why direct updates over Play Store builds fail (`INSTALL_FAILED_UPDATE_INCOMPATIBLE` due to Google Play App Signing key differences), with clear 3-step guidance on exporting container backups, uninstalling the store version, and migrating to the direct GitHub APK.
- **Update Frequency & Notification Controls**: Configurable under Settings > Updates & Release Channel with automated background check toggle ("Notify About GitHub Releases"), 24-hour rate-limit throttling, "Don't ask again" option, and on-demand "Check for Updates Now" action in both Settings and About screens.
- **Semantic Version Engine**: Built robust SemVer comparison parsing major/minor/patch numbers and release tags across GitHub releases and installed `VERSION_NAME`.

### 🔍 Diagnostics & Debug Report Generator (PR #37)
- **Diagnostics Manager & System Report**: Added comprehensive diagnostics reporting accessible via Settings > General > "Generate Debug Report", collecting device hardware, Android OS/SDK details, PRoot container version, memory usage, storage breakdown, and rootfs binary integrity checks.
- **Interactive Debug Report Dialog**: View, copy to clipboard, or share sanitized diagnostic summaries directly to GitHub issue trackers or community support.
- **Diagnostics Test Suite**: Added dedicated unit test coverage (`DiagnosticsManagerTest`) verifying system metrics compilation, graceful degradation when rootfs is uninstalled or storage stats are unavailable, and formatting.

### ⏱️ Startup Sanity Check & Slow-Mode Splash Escape Hatch (PR #35)
- **Startup Watchdog & Timeout Safeguard**: Added background initialization timer during cold boot. If binary verification or filesystem checks take longer than expected (6+ seconds), an informative status warning banner appears.
- **Escape Hatch Actions**: Users can trigger an instant "Retry" or "Continue anyway" to bypass prolonged rootfs checks.
- **Localized Warnings**: Complete English and German localization for slow-mode splash alerts.

### 💡 Setup Wizard Screen Keep-Alive (PR #36)
- **Screen WakeLock During Setup**: Prevents display timeout while the Setup Wizard is active, ensuring uninterrupted container image downloads and filesystem extraction.

### 📋 Terminal Native Text Selection & Seamless Copy/Paste
- **Native Long-Press Word & Range Selection**: Long-pressing on any word in the terminal highlights the word with draggable start/end teardrop selection handles, eliminating clunky popup dialogs.
- **Draggable Selection Handles**: Touch and drag either handle to smoothly expand or contract the selection across rows and columns.
- **Floating Action Bar**: Quick 1-tap actions to **Copy**, **Select All**, **Share**, or dismiss selection.
- **Dedicated Keyboard-Pinned Paste Button**: Added a dedicated **PASTE** action button pinned on the extra keys row alongside `CTRL` and `ALT`, enabling instant 1-tap pasting from clipboard whenever the software keyboard is open.
- **Smooth Butter-Scroll**: Vertical dragging across the terminal canvas now exclusively performs direct, responsive scrolling through history without accidental text selection interference.

### 🎨 System Bars & Light Theme Contrast Fix
- **Dynamic Light Status Bar & Navigation Contrast**: Added explicit edge-to-edge support and window insets control. System status bar icons (clock, battery, Wi-Fi, notifications) now render with crisp dark contrast in light mode instead of low-contrast white.
- **Immersive Terminal Status Bar Integration**: The terminal's dark `#2D2D2D` top action bar now seamlessly extends behind the status bar with high-contrast white icons, dynamically adapting between light and dark screens.

### 📊 Real-Time Container Dashboard & System Monitor
- **Visual RAM & Storage Gauges**: Real-time memory consumption (container RSS vs device RAM total) and rootfs disk allocation with animated Material 3 gauge dials and color-coded status indicators.
- **Live Active Process Table (`ps aux`)**: Real-time container child process inspector tracking PID, user (`root`/`ubuntu`), binary name, command line, and memory footprint with search/filtering.
- **1-Tap Kill Process Action**: Instant `SIGKILL` termination action on any container child process with a safe confirmation dialog.
- **Active Network Port Listener**: Real-time open port detection (SSH :2222, VNC :5901, NGINX :80, Node :3000, Python :8000, etc.) with 1-tap browser launch and clipboard copy.

### 🌟 Project Credits & Contributor Recognition
- **Community Credits & Patreon Backers**: Updated credits recognizing PR #35, PR #36, and PR #37 contributions by @sleepy-snowflake, and welcoming our first Patreon supporters (**Old PC Gunk (and stuff)** and **насэр Хорр**).


## [1.3.0] - 2026-08-25

### 🛡️ Persistent Foreground Service & Full Container Resource Monitor
- **Background Execution & CPU WakeLock**: Runs PRoot inside an Android Foreground Service holding a partial CPU `WakeLock`, preventing Android Doze, battery savers, and Phantom Process Killer from terminating long `apt upgrade` operations, C/C++/Rust compilations, SSH sessions, or background daemons when the app is minimized.
- **Full Container Process-Tree RAM Monitoring**: Upgraded RAM reporting in the notification shade to calculate true Resident Set Size (RSS) across all container child processes (`PRoot`, `Xtigervnc`, `xfdesktop`, `xfwm4`, `dbus-daemon`, `sshd`, compilers) via `/proc/*/statm`.
- **Informative Notification Permission Prompts**: Replaced unprompted startup permission popup with an explicit card in the Setup Wizard on Android 13+ and an informative in-app rationale dialog for existing users.
- **Swipe & Recents Persistence (`stopWithTask="false"`)**: Container sessions and background daemons persist across task dismissal and app minimization with `onTaskRemoved` lifecycle handling.
- **Dedicated Background Execution Settings**: Configurable in its own dedicated card and filter category under Settings > Background Execution with instant start/stop lifecycle management and real-time protection summary.
- **Keep Screen On While Terminal Is Active (PR #34 / Issue #25)**: Added a screen keep-alive tied to the terminal view, so the display no longer times out mid-session while watching long builds, log output, or interactive SSH work. Configurable under Settings > Background Execution and enabled by default.

### 🚀 Instant Startup Performance & Asynchronous Storage
- **Asynchronous Storage & Filesystem Pre-Flight Checks**: Replaced blocking recursive Java `File.listFiles()` rootfs disk scans with fast native `du -sk` (160ms vs 10+s) and non-blocking background coroutine calculation, eliminating cold startup lag.
- **Cached RootFS Storage**: Displays previously known container disk size instantly on app launch from persistent cache with zero startup delay.
- **Dynamic Real-Time Splash Screen**: Replaced static badge with detected architecture chip (`PRoot Container • ARM64/x86_64`) and real-time step-by-step progress status messages during environment pre-flight checks.

### 🖥️ XFCE 4 Desktop & TigerVNC GUI Environment
- **Direct Component Session Launch**: Resolved systemd user session deadlock by launching core desktop components (`xfsettingsd`, `xfwm4 --compositor=off`, `xfce4-panel`, `Thunar`, `xfdesktop`) directly under `dbus-launch`, bypassing systemd timeouts in rootless PRoot.
- **Bubblewrap Sandbox Bypass for PRoot**: Added user-space Bubblewrap bypass shim (`/usr/bin/bwrap`) enabling `glycin-loaders`, `libgdk-pixbuf`, and GTK3/GTK4 to load PNG, SVG, JPEG, and desktop icons without requiring Linux user namespace privileges.
- **TigerVNC Rate-Limit Prevention & Universal Configuration**: Added `-UseBlacklist=0` to prevent brute-force lockouts with RealVNC Viewer, generated 8-byte obfuscated VNC password files (`vncpasswd -f`), and automated `xstartup` generation across all user directories.
- **Passwordless 1-Tap VNC Launch**: Configured TigerVNC launch command with `-SecurityTypes None,VncAuth --I-KNOW-THIS-IS-INSECURE` and automatic stale lock recovery (`/tmp/.X11-unix`, `/tmp/.ICE-unix`), allowing instant 1-tap connections from any Android VNC client on port 5901.

### 🔤 Terminal Monospace Font Engine & Character Spacing (Issue #31 / PR #33)
- **Bundled Monospace Font Assets**: Embedded authentic **JetBrains Mono** and **Ubuntu Mono** font families directly into APK resources along with their respective open-source license texts (SIL OFL 1.1 and Ubuntu Font License), guaranteeing fixed-pitch character metrics across all Android devices.
- **Samsung One UI & Custom System Font Compatibility**: Fixed issue where custom system fonts (e.g. SamsungOne) replaced system monospace font mappings with proportional typefaces and caused large uneven character gaps.
- **Native Bold Font Rendering**: Replaced synthetic fake-bold text scaling with authentic bold font variants (`jetbrains_mono_bold`, `ubuntu_mono_bold`) for crystal-clear terminal text at any font size.
- **Curated Monospace Font Picker**: Streamlined Settings to dedicated developer monospace typefaces (JetBrains Mono, Ubuntu Mono, Monospace, CyberGlyphs).
- **Password Manager & Autocorrect Fix**: Configured developer URI input mode (`KeyboardType.Uri`) with `autoCorrectEnabled = false`, preventing 1Password, Bitwarden, KeePass, and Google Password Manager from triggering unwanted autofill popups while strictly suppressing software keyboard autocorrect (e.g. `ls` -> `L's`) on Gboard and Samsung Keyboard.
- **Permanent CTRL & ALT Modifier Keys**: Pinned persistent **CTRL** and **ALT** modifier toggle buttons at the start of the terminal hotkey bar with visual active latching, allowing users to intuitively send control and alt key combinations (e.g., tap CTRL then L for `Ctrl+L` clear screen, or ALT then B for backward word) with automatic unlatching upon keypress.

### 🐧 Linux Environment & Shell Variables (Issue #19)
- **System-Wide `UBUNTU_CODENAME` & `VERSION_CODENAME`**: Configured and exported `UBUNTU_CODENAME` and `VERSION_CODENAME` across `/etc/os-release`, `/etc/environment`, `/etc/lsb-release`, and `/etc/profile.d/00-linuxonandroid-env.sh`, ensuring full compatibility with Docker installation scripts and 3rd-party apt repo sources.
- **PRoot Environment Export**: Injected `UBUNTU_CODENAME` and `VERSION_CODENAME` directly into the PRoot runtime environment for all container sessions and shell invocations.

### 🌐 Internationalization & Localization (PR #27)
- **German Language Support (Deutsch)**: Added complete German localization across all screens, setup wizard, settings, dialogs, and software hub (contributed by @bkodenkt via [PR #27](https://github.com/devwithzachary/LinuxOnAndroid/pull/27)).

### 🌟 Project Credits & Contributor Recognition
- **Community Credits Section**: Added dedicated Credits & Contributors card in the About screen celebrating code/translation contributors (PR #27 by @bkodenkt, PR #33 and PR #34 by @sleepy-snowflake), bug hunters & feature pioneers (issues #7, #8, #9, #10, #11, #12, #13, #14, #16, #19, #21, #25, #31), and Patreon backers with interactive GitHub profile and issue links.

### 💬 Community & Discord
- **Official Discord Community**: Added direct 1-tap invitation link to the LinuxOnAndroid Discord community in the About screen and project documentation.

### 📱 Device Compatibility & Architecture
- **Expanded Android 6.0+ (API 23) Support**: Lowered minimum supported Android SDK to API 23 (Marshmallow), enabling support for legacy devices and tablets without sacrificing modern Jetpack Compose Material 3 features.


## [1.2.0] - 2026-08-14

### 🔄 RootFS Incremental Upgrades & Container Versioning
- **Container Version Tracking**: Automatically write and monitor container build versions in `/etc/linuxonandroid_version`.
- **1-Tap "RootFS Upgrade" Manager**: Apply incremental system improvements, PAM permit updates, APT sandboxing rules, and configuration fixes to existing containers without wiping data or resetting user environments.
- **Smart Upgrade Availability**: Identifies when an app build contains rootfs improvements vs when the container is already up to date.

### 📦 1-Click Package Upgrade & Manifest-Based Tracking
- **Authoritative Manifest Tracking**: 1-click packages now record install states and versions to `/etc/linuxonandroid_packages`, eliminating false-positive binary detections.
- **1-Click Software Upgrades**: Added 1-tap upgrade actions for installed software stacks directly in the Software & Packages Hub.
- **Balanced Hub Action Layout**: Streamlined card actions with equal 3-way distribution for Upgrade, Start/Stop, and View Logs.

### 🌐 Custom DNS Server Configuration
- **Network & DNS Settings**: Configure and persist custom `/etc/resolv.conf` nameservers directly from Settings.
- **Quick DNS Presets**: 1-tap presets for Google (8.8.8.8), Cloudflare (1.1.1.1), Quad9 (9.9.9.9), AdGuard (94.140.14.14), and OpenDNS (208.67.222.222), plus custom IP inputs.

### 🎛️ Settings UI Overhaul & Scannability
- **Collapsible Cards**: Settings cards are collapsed by default with unified card colors matching Dashboard and About screens.
- **Category Filter Tabs**: Quick-filter by `All`, `Container`, `Network & DNS`, `Terminal`, `Security`, and `Storage & Reset`.
- **Expand All / Collapse All**: 1-tap header toggle for rapid settings management.

### 🔤 Terminal Typography & CyberGlyphs
- **Horizontal Font Family Selector**: Converted font picker into a smooth horizontal scroll chip row, preventing button squishing.
- **Streamlined Monospace Fonts**: Default Monospace and JetBrains Mono (Bold).
- **Playful Fonts & CyberGlyphs**: Added Cursive, Casual, and high-performance, zero-allocation CyberGlyphs symbol typography.

### ⚡ Performance, Speed & Architecture Improvements
- **Asynchronous IO Refreshes**: Shifted all container filesystem inspection and status polling to background IO dispatchers, eliminating UI frame drops.
- **64KB High-Throughput Stream Buffers**: Quadrupled I/O throughput on flash storage for rootfs downloads, extractions, and backups.
- **Modernized Compose APIs**: Migrated deprecated `ClickableText` and `LocalClipboardManager` APIs.

## [1.1.1] - 2026-08-12

### 👤 Terminal User & Session Control
- **Default Session User Selector**: Added setting in Settings menu to select default terminal session user (Root or non-root User), defaulting to your created regular user account.
- **Custom User First-Launch Setup**: First-launch setup wizard now configures your custom user account directly on initial installation and cleans up generic default fallback users.

### 🔤 Terminal Customization & Hotkeys
- **Terminal Font Family & Size Selector**: Added font size adjustment slider and monospace font family selection (Roboto Mono, Fira Code, Source Code Pro, JetBrains Mono, Default Monospace).
- **Interactive Hotkey Editor & Reordering**: Edit, add, remove, and drag-and-drop reorder terminal quick-access hotkey buttons with support for special key combinations.

### 🔑 Standard Ubuntu Sudo & User Privilege Restoration
- **Native Interactive Ubuntu `sudo`**: Restored standard Ubuntu `/usr/bin/sudo` with user-space `setuid` syscall interception (`PROOT_FORCE_SETID=1`) and PAM permit configuration (`pam_permit.so`), supporting interactive prompts (`sudo apt upgrade`, `sudo nano`, `sudo su`).
- **Sudo Ownership & Setuid Safeguards**: Fixed package installer pre-flight hooks to prevent recursive `chmod 777` over `/usr` and `/etc`, automatically preserving `4755` setuid permissions and `0:0` root ownership for standard `sudo`.

### ⌨️ Terminal IME & Keyboard Enhancements
- **Soft Keyboard Autocorrect & Suggestion Disabling**: Configured terminal input as `Password`-style IME stream with `autoCorrectEnabled = false`, preventing software keyboards (Gboard, SwiftKey, etc.) from auto-correcting CLI commands like `usr` to `use`.
- **Composition Double Typing Fix**: Fixed Compose `BasicTextField` composition diff calculation to eliminate double-character inputs during soft keyboard typing.

### 🌐 Networking & Storage Improvements
- **SSH Service & Remote Login Configuration**: Fixed OpenSSH Server setup (`Port 2222`) with password authentication, pam_loginuid bypass, and SFTP subsystem support.
- **Scoped Storage & SAF Compliance**: Full Play Store policy compliance with Android Scoped Storage (`getExternalFilesDir`) and Storage Access Framework (SAF) document pickers.

## [1.1.0] - 2026-08-10

### 💾 RootFS Container Backup & Restore
- **1-Tap Export Container**: Create `.tar.gz` compressed rootfs backups of your entire Ubuntu environment directly to device storage.
- **1-Tap Import Container**: Restore existing container backup archives with 1-click under Settings.
- **Real-Time Extraction & Compression Progress Bar**: Visual progress tracking during container backup creation and extraction.

### 🎨 Terminal Color Theme Packs & Custom Palette Creator
- **5 Standard Color Theme Presets**: Added Dracula, Solarized Dark, Monokai, One Dark, and Cyberpunk ANSI palettes.
- **Custom Theme Creator**: Edit Foreground, Background, Cursor, Selection Highlight, and 16 individual ANSI colors with live terminal preview.
- **Hex Color Picker**: Edit color hex values with real-time preview and quick color swatches.
- **Theme Persistence**: Choice of theme and custom colors persist across app restarts.

### 📜 Terminal UX & Scrollback Enhancements
- **Scrollback History**: Full drag-scroll support up and down through terminal output buffer without triggering text selection.
- **Maximize Screen Space**: Streamlined screen headers to eliminate wasted vertical space and maximize terminal canvas.

### 📁 Storage & Mounting Improvements
- **Storage Permissions Request**: Explanatory permission cards in both the Setup Wizard and Settings menu with 1-tap grant buttons for `MANAGE_EXTERNAL_STORAGE` and `READ_EXTERNAL_STORAGE`.
- **Host-to-Guest Bind Mounts**: Mount host `/sdcard`, `/storage/emulated/0`, `/mnt/sdcard`, and `~/Downloads` automatically into the Linux container.

### 🚀 Build & Packaging Automation
- **Unified Release Build Script**: `./build_release.sh` builds both signed `.aab` for Google Play Console and signed `.apk` for GitHub Releases and F-Droid in one command.

---

## [1.0.0] - 2026-08-06
- Initial release of LinuxOnAndroid PRoot environment installer.
- Supported Ubuntu ARM64/x86_64 rootfs setups.
- Software Hub with 1-click packages (XFCE Desktop, Python, Node.js, Nginx, OpenSSH).
