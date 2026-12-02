# Complete Linux Installer (Linux on Android)

<div align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="96" height="96" alt="Complete Linux Installer Icon" />
  <h3>Complete Linux Installer</h3>
  <p><strong>Run full-featured, rootless Linux distributions natively on Android.</strong></p>

  <p>
    <a href="https://f-droid.org/packages/com.devwithzachary.completelinuxinstaller/"><img src="https://img.shields.io/f-droid/v/com.devwithzachary.completelinuxinstaller.svg?logo=f-droid&logoColor=white" alt="F-Droid" /></a>
    <a href="https://play.google.com/store/apps/details?id=com.devwithzachary.completelinuxinstaller"><img src="https://img.shields.io/badge/Google%20Play-Download-brightgreen.svg?logo=googleplay" alt="Google Play Store" /></a>
    <a href="https://play.google.com/apps/testing/com.devwithzachary.completelinuxinstaller"><img src="https://img.shields.io/badge/Google%20Play-Open%20Beta-blue.svg?logo=googleplay" alt="Google Play Open Testing" /></a>
    <a href="https://discord.gg/QdT9yCrKmV"><img src="https://img.shields.io/badge/Discord-Join%20Community-5865F2.svg?logo=discord&logoColor=white" alt="Discord Community" /></a>
    <a href="https://developer.android.com/about/versions/nougat"><img src="https://img.shields.io/badge/Min%20SDK-24%20%28Android%207.0%2B%29-brightgreen.svg" alt="Android MinSDK" /></a>
    <a href="https://kotlinlang.org/"><img src="https://img.shields.io/badge/Language-Kotlin-blue.svg" alt="Kotlin" /></a>
    <a href="https://developer.android.com/jetpack/compose"><img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20Material3-purple.svg" alt="UI Framework" /></a>
    <a href="#multi-architecture-support"><img src="https://img.shields.io/badge/Architecture-ARM64%20%7C%20x86__64%20%7C%20ARMv7-orange.svg" alt="Architecture" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPL--2.0--or--later-blue.svg" alt="License" /></a>
  </p>
</div>

**Complete Linux Installer** is an open-source Android application designed to download, provision, and run full-featured Linux distributions (including Ubuntu 26.04 LTS, Debian 13, Fedora 45, Alpine Linux 3.24, Arch Linux ARM, Kali Linux, Void Linux, and Trisquel 11 LTS) natively on Android devices **without requiring root permissions**.

> [!TIP]
> 📲 **Now Live on F-Droid & Google Play!**  
> **[Get it on F-Droid](https://f-droid.org/packages/com.devwithzachary.completelinuxinstaller/)** | **[Download on Google Play](https://play.google.com/store/apps/details?id=com.devwithzachary.completelinuxinstaller)** | **[Join Beta Testing Track](https://play.google.com/apps/testing/com.devwithzachary.completelinuxinstaller)**

Powered by a native **PRoot** user-space engine, a multi-session **POSIX PTY terminal bridge**, and a modern **Jetpack Compose Material 3** interface, Complete Linux Installer transforms your Android phone or tablet into a portable Linux workstation, server host, desktop environment, and development platform.

> [!NOTE]
> **Active Development & Community Support**: Complete Linux Installer is actively developed and maintained. Join our [Discord Community](https://discord.gg/QdT9yCrKmV) for announcements and discussion, or [submit an issue on GitHub](https://github.com/devwithzachary/LinuxOnAndroid/issues) if you discover any bugs!

---

## 📱 Screenshots

<div align="center">
  <table>
    <tr>
      <td align="center" width="33%">
        <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_dashboard.png" width="100%" alt="Dashboard" /><br />
        <b>Containers Dashboard</b>
      </td>
      <td align="center" width="33%">
        <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_terminal.png" width="100%" alt="Terminal" /><br />
        <b>Multi-Tab Terminal & Hotkeys</b>
      </td>
    <tr>
      <td align="center" width="33%">
        <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_desktop.png" width="100%" alt="Built-in Graphical Desktop" /><br />
        <b>Built-in Graphical Desktop</b>
      </td>
      <td align="center" width="33%">
        <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_software_hub.png" width="100%" alt="Software Center" /><br />
        <b>1-Click Software Center</b>
      </td>
      <td align="center" width="33%">
        <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5_container_overview.png" width="100%" alt="Container Overview" /><br />
        <b>Container Overview &amp; Monitor</b>
      </td>
    </tr>
    <tr>
      <td align="center" width="33%">
        <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6_distro_wizard.png" width="100%" alt="Distro Setup Wizard" /><br />
        <b>Distro Setup Wizard</b>
      </td>
      <td align="center" width="33%">
        <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7_settings_themes.png" width="100%" alt="Appearance &amp; Themes" /><br />
        <b>Material 3 &amp; Terminal Themes</b>
      </td>
      <td align="center" width="33%">
        <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/8_welcome_onboarding.png" width="100%" alt="Welcome &amp; Onboarding" /><br />
        <b>Architecture &amp; Onboarding</b>
      </td>
    </tr>
  </table>
</div>

---

## 🚀 Key Features

* **🔒 100% Rootless & Completely Isolated**: Runs entirely in Android user-space using PRoot ptrace system call interception. Zero root access, unlocked bootloaders, or Android system partition modifications required. Safe and sandboxed without touching your personal files or host OS.
* **🐧 Multi-Distribution Linux Catalog**: Install and switch between 7 distinct Linux distributions tailored for different performance profiles and use cases:
  * **Ubuntu 26.04 LTS**: Official base LTS environment with APT package management.
  * **Debian 13**: Ultra-stable lightweight alternative (Trixie) with vast software repositories.
  * **Fedora 45**: Modern Red Hat-family distribution powered by the `dnf` package manager.
  * **Alpine Linux 3.24**: Minimalist musl/busybox environment (~10MB rootfs) with instant boot times and tiny memory footprint.
  * **Arch Linux ARM**: Bleeding-edge rolling release environment powered by the `pacman` package manager.
  * **Kali Linux CLI Tools**: Specialized security auditing and penetration testing tools environment.
  * **Void Linux**: Independent general-purpose distribution with the blazing-fast `xbps` package manager.
  * **Trisquel 11 LTS**: 100% free GNU FSDG-compliant distribution based on Ubuntu LTS with APT.
* **📑 Concurrent Multi-Tab Terminal**: Run, switch, and manage multiple independent interactive terminal sessions simultaneously with isolated PTY subprocesses, custom tab titles, session indicators, and container-specific terminal sessions.
* **⌨️ Termux-Style Grid Hotkeys & Session Safety**: Aligned equal-width 7-column extra keys grid modeled after Termux for consistent muscle memory, custom hotkey editor, and a safety confirmation prompt before stopping active terminal sessions.
* **🎛️ Installed Containers Dashboard**: Manage multiple Linux distributions installed side-by-side on disk. Includes per-container storage tracking, live RAM and storage gauge dials, isolated process monitoring (`ps aux`), open TCP port listeners with 1-tap browser launcher, and 1-touch service quick-launchers (VNC, Web Terminal, NGINX, SSH).
* **🖥️ Full Graphical Desktop Access (GUI)**: One-click installation of a complete **XFCE4 Desktop Environment** with TigerVNC support. Launch and interact directly inside the app's **built-in VNC viewer** (with touch gestures, virtual keyboard toolbar, and PC Mode / external display support) or connect from an external VNC client.
* **🌐 Web Terminal & Remote VS Code**:
  * **Browser Web Terminal (ttyd)**: Access full interactive shells from any local browser over Wi-Fi without SSH clients.
  * **VS Code Server (code-server)**: Run full Visual Studio Code in your browser with extensions and syntax highlighting.
* **🐳 1-Click Docker & Container Tools**: Pull and run containers from Docker Hub in user space without root or cgroup requirements via `udocker`, with official Docker CLI and Docker Compose wrappers.
* **🛠️ 1-Click Software Center (33 Packages) & Full Uninstall Support**: Searchable, filterable Software Center with native package manager integration (`apt`, `dnf`, `apk`, `pacman`, `xbps`) and full 1-click install, launch, upgrade, and uninstall lifecycle support:
  * **Desktop Environments**: XFCE4 Desktop, XFCE Terminal, TigerVNC Server.
  * **Developer Tools**: VS Code (Desktop), VS Code Server (`code-server`), Python 3, Node.js, Android Dev Tools (OpenJDK, ADB, Gradle), C/C++ (Clang, CMake, GDB), Go, Rust & Cargo, PHP CLI, Ruby, and Docker/udocker.
  * **Creative & Media**: Blender, Kdenlive Video Editor, GIMP, and FFmpeg.
  * **Apps & Productivity**: LibreOffice, Geany IDE, and Mozilla Firefox.
  * **Web & Database**: NGINX HTTP server + SQLite3, PostgreSQL, MariaDB (MySQL), and Redis.
  * **CLI, Remote & Networking**: OpenSSH Server, Web Terminal (`ttyd`), CLI Power Tools (`tmux`, `htop`, `jq`), `btop` & Fastfetch, Zsh, `aria2`, Rclone, iPerf3, Nmap, and Wireshark CLI (`tshark`).
* **👋 First-Launch Onboarding & Welcome Guide**: Integrated introduction screen detailing container architecture, sandboxing safety, and multi-container capabilities before entering the setup wizard.
* **🗑️ Safe Container Deletion Feedback**: Dedicated full-screen deletion view with animated feedback, real-time step progress, and back-gesture protection during storage purging.
* **🛡️ Background Execution & WakeLock**: Android Foreground Service with CPU WakeLock keeping long compilation tasks, downloads, SSH sessions, and background web servers alive when the app is minimized.
* **💾 RootFS Backup, Restore & Incremental Upgrades**: 1-tap `.tar.gz` container backup export/import and schema upgrades without wiping user files.
* **🌐 Multi-Architecture Support**: Native architecture detection and rootfs support for **ARM64 (aarch64)**, **x86_64 (amd64)**, and **ARMv7 (armhf)**.
* **📁 Storage & Device Binding**: Automatic mounting of Android storage (`/sdcard`) and key system file descriptors (`/proc`, `/sys`, `/dev`).

---

## 🛠️ How It Works (Technical Architecture)

```
+-------------------------------------------------------------------------------+
|                      Android UI Layer (Jetpack Compose Material 3)            |
|  WelcomeScreen | DashboardScreen | ContainerDetail (3 Tabs) | TerminalScreen  |
|  (Onboarding)  | (Multi-Distro)  | Overview / Software / Set| Multi-Tab Strip |
+-------------------------------------------------------------------------------+
                                       |
                                       v
+-------------------------------------------------------------------------------+
|                            Kotlin Engine Core                                 |
|  ContainerManager | PRootEngine | TerminalManager & Session | SoftwareInstaller|
+-------------------------------------------------------------------------------+
             |                                             |
             v                                             v
+-----------------------------+           +-------------------------------------+
|      Native JNI Layer       |           |           PRoot Subsystem           |
|    pty.cpp (POSIX PTY)      |           |           libproot.so               |
|    - Concurrent PTYs        |           |           - ptrace syscall intercept|
|    - posix_openpt()         |           |           - Rootfs isolation (-r)   |
|    - TIOCSWINSZ resize      |           |           - Fake root mapping (-0)  |
|    - fork() & execve()      |           |           - Bind mounts (/sdcard)   |
+-----------------------------+           +-------------------------------------+
             |                                             |
             +----------------------+----------------------+
                                    |
                                    v
+-------------------------------------------------------------------------------+
|             Guest Linux Rootfs (Ubuntu / Debian / Fedora / Alpine / etc)      |
|   apt / dnf / apk / pacman / xbps, shells (/bin/bash, /bin/sh), XFCE, VNC     |
|   Isolated per-container rootfs folders, process trees, and ports             |
+-------------------------------------------------------------------------------+
```

### 1. PRoot Engine (`libproot.so`) & SELinux Hard-Link Emulation
PRoot uses the `ptrace` system call mechanism to bind system calls made by guest Linux binaries. It translates paths and file operations on-the-fly, creating the illusion that guest binaries are running with root privileges (`-0`) inside a standard Linux filesystem layout (`/`), even though everything resides inside the app's internal private storage directory (`context.filesDir`).

* **Link2Symlink (`PROOT_LINK2SYMLINK`) Support**: Android SELinux policies restrict native hard-link creation on internal storage for untrusted app UIDs. The app manages a dedicated `l2s` store bound into PRoot via `-b`, translating hard-link requests (`link`/`linkat`) into transparent relative symlinks for package managers like `dpkg`, `apt`, `dnf`, `pacman`, and `xbps`.

### 2. Multi-Session Native PTY Bridge (`pty.cpp` & `TerminalSession.kt`)
Interactive terminal applications (like `vim`, `htop`, `tmux`, `bash`) require a Unix pseudo-terminal (PTY) to handle window dimensions, signals (`SIGINT`, `SIGTSTP`), and line buffering. The native C++ layer (`pty.cpp`) allocates a POSIX PTY per tab via `posix_openpt()`, configures window size (`TIOCSWINSZ`), and spawns PRoot child processes via `fork()` and `execve()`. Each tab runs an independent, isolated session that buffers output in the background.

### 3. Multi-Container Rootfs Provisioning & Management (`ContainerManager.kt`)
* Provisions and manages multiple independent container directories side-by-side.
* Extracts minimal distribution archives (Ubuntu, Debian, Fedora, Alpine, Arch, Kali, Void) using native streaming extractors with hard-link translation.
* Automatically configures guest networking, public DNS resolvers (`/etc/resolv.conf`), hostname binding (`user@ContainerName`), and cross-distribution user provisioning (`/etc/passwd`, `/etc/group`, `/etc/shadow`).
* Accurately tracks per-container disk consumption across hard links (`du -sk`) and scopes process monitoring and active port detection strictly to each container.

---

## 📦 Upstream Distribution RootFS & Component Credits

Complete Linux Installer provisions environments using official root filesystem images directly from upstream Linux distribution project maintainers. We gratefully acknowledge the developers and maintainers of these projects:

| Linux Distribution | Maintainer / Project | Description | Source / Reference |
| :--- | :--- | :--- | :--- |
| **Ubuntu Base** | **Canonical Ltd.** | Official minimal base rootfs tarballs for Ubuntu Linux. | [Ubuntu Base Releases](https://cdimage.ubuntu.com/ubuntu-base/) |
| **Debian** | **Debian Project / debuerreotype** | Reproducible, official Debian container rootfs pipeline maintained by the Debian cloud team. | [debuerreotype Releases](https://github.com/debuerreotype/docker-debian-artifacts) / [Debian](https://www.debian.org/) |
| **Fedora Linux** | **Fedora Project** | Official minimal container base rootfs images powered by the DNF package manager. | [Fedora Container Base](https://fedoraproject.org/) |
| **Alpine Linux** | **Alpine Linux Development Team** | Official ultra-lightweight Alpine Linux minirootfs tarballs. | [Alpine Linux Releases](https://alpinelinux.org/downloads/) |
| **Arch Linux ARM** | **Arch Linux ARM Project** | Official rolling base rootfs images for ARM architectures. | [Arch Linux ARM](https://archlinuxarm.org/) |
| **Kali Linux** | **Offensive Security / Kali Linux Team** | Official NetHunter minimal rootfs images with Kali Linux repositories. | [Kali Linux](https://www.kali.org/) / [Kali NetHunter Images](https://kali.download/nethunter-images/) |
| **Void Linux** | **Void Linux Project** | Official independent rootfs tarballs featuring the XBPS package system. | [Void Linux Downloads](https://voidlinux.org/download/) |
| **Trisquel 11 LTS** | **Trisquel Project / proot-distro** | GNU FSDG-compliant free software distribution based on Ubuntu LTS. | [Trisquel](https://trisquel.info/) / [proot-distro](https://github.com/termux/proot-distro) |

### Open-Source Libraries & Subsystems

| Component | Description & Purpose | License / Upstream |
| :--- | :--- | :--- |
| **PRoot (`libproot.so`)** | User-space implementation of `chroot`, `mount --bind`, and root emulation using `ptrace`. | [PRoot Project](https://proot-me.github.io/) / [GPL-2.0](https://www.gnu.org/licenses/gpl-2.0.html) |
| **libandroid-shmem (`libandroid-shmem.so`)** | System V shared memory emulation wrapper for Android ashmem/memfd kernel interfaces. | [libandroid-shmem](https://github.com/termux/libandroid-shmem) |
| **talloc (`libtalloc.so`)** | Hierarchical pool-based memory allocator developed by the Samba project, required by PRoot. | [Samba talloc](https://talloc.samba.org/) / [LGPL-3.0](https://www.gnu.org/licenses/lgpl-3.0.html) |
| **Termux Project** | Architectural references for PRoot execution and PTY subprocess management on Android. | [Termux](https://github.com/termux) / [GPL-3.0](https://www.gnu.org/licenses/gpl-3.0.html) |
| **Termux:X11 / Lorie (`libXlorie.so`)** | Embedded X.Org display server (`xserver`, `pixman`, `xkbcomp`, and `Lorie` Android renderer) maintained by the Termux Team, Oleg Oshmyanko (`twaik`), X.Org Foundation, and contributors. | [Termux:X11](https://github.com/termux/termux-x11) / [GPL-3.0](x11/LICENSE) |
| **JetBrains Mono** | Bundled monospace font used in the terminal renderer. | [JetBrains/JetBrainsMono](https://github.com/JetBrains/JetBrainsMono) / [SIL OFL 1.1](licenses/fonts/JetBrainsMono-OFL-1.1.txt) |
| **Plus Jakarta Sans** | Bundled geometric sans-serif font used for UI display headlines. | [tokotype/PlusJakartaSans](https://github.com/tokotype/PlusJakartaSans) / [SIL OFL 1.1](licenses/fonts/PlusJakartaSans-OFL-1.1.txt) |
| **Ubuntu Mono** | Bundled monospace font option for the terminal. | [Ubuntu Font Family](https://design.ubuntu.com/font/) / [Ubuntu Font Licence](licenses/fonts/UbuntuFontLicence.txt) |

---

## 📲 Downloads & Installation

Complete Linux Installer is distributed across multiple official channels:

* **[F-Droid](https://f-droid.org/packages/com.devwithzachary.completelinuxinstaller/)**: Built directly from source and signed with official keys by F-Droid. Recommended for users prioritizing fully audited, open-source distribution.
* **[Google Play Store](https://play.google.com/store/apps/details?id=com.devwithzachary.completelinuxinstaller)**: Standard production release channel for Android devices.
* **[Google Play Open Beta](https://play.google.com/apps/testing/com.devwithzachary.completelinuxinstaller)**: Opt-in early testing track for previewing upcoming features.
* **[GitHub Releases](https://github.com/devwithzachary/LinuxOnAndroid/releases)**: Direct signed `.apk` downloads for each release.

---

## 🛠️ Building from Source

### Prerequisites
* **Android Studio**: Ladybug (2024.2.1) or newer recommended.
* **JDK**: Java 21 (matching the Gradle JVM toolchain).
* **Android NDK**: Version 28.2.13676358 (configured for C++ CMake compilation of `pty.cpp` and `:x11` `libXlorie.so`).
* **Native Build Tools**: `bison`, `patch`, `cmake`, `ninja`, and `python3` (required by the `:x11` `libXlorie.so` CMake build).

### Build Steps

1. **Clone the repository**:
   ```bash
   git clone https://github.com/devwithzachary/LinuxOnAndroid.git
   cd LinuxOnAndroid
   ```

2. **(Optional) Rebuild Native Libraries**:
   Pre-compiled binaries are maintained under `app/src/main/jniLibs/` for rapid daily builds. To recompile `libproot.so`, `libproot_loader.so`, `libproot_loader32.so`, `libtalloc.so`, and `libandroid-shmem.so` from source across all target architectures (`arm64-v8a`, `armeabi-v7a`, `x86_64`):
   ```bash
   ./scripts/build_native_libs.sh
   ```
   *Note: This script compiles all native components strictly from source across all supported architectures.*

3. **Run Unit Tests**:
   ```bash
   ./gradlew testDebugUnitTest
   ```

4. **Build Debug APK**:
   ```bash
   ./gradlew assembleDebug
   ```

5. **Install on connected device via ADB**:
   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

### 🧪 Multi-Distro Validation Suite

To verify that download mirrors, archive hashes, and PRoot runtime execution remain fully functional across all 7 supported distributions, run the automated installation test script:
```bash
./scripts/test_distro_installations.sh
```

---

## 📖 Quick Usage Guide

### 1. First-Launch Welcome & Distro Setup Wizard
1. On first launch, the **Welcome Screen** introduces the container architecture, rootless virtualization, and multi-container capabilities.
2. Tap **Get Started** to enter the **Setup Wizard**.
3. Choose your distribution from the catalog (Ubuntu 26.04 LTS, Debian 13, Fedora 45, Alpine Linux 3.24, Arch Linux ARM, Kali Linux CLI, or Void Linux) and select your target architecture.
4. Tap **Download & Install RootFS** to automatically stream, verify, unpack, and provision your initial container.

### 2. Concurrent Multi-Tab Terminal Workflows
* Navigate to the **Terminal** tab to interact with your environment.
* Tap the `+` button in the top tab strip to launch additional concurrent terminal sessions.
* Long-press any tab chip to give it a custom name (e.g. "Server", "Python", "Compiler").
* Use the pinned extra-keys toolbar for fast access to `Ctrl`, `Alt`, `Esc`, `Tab`, `Paste`, and directional navigation arrows.
* Tap the sliders icon to customize your hotkey layout or add custom key shortcuts.

### 3. Running Desktops, Web Services & Cloud IDEs
1. Tap into any container from the Dashboard and navigate to the **Software** tab.
2. Select any desired service and tap **Install**:
   * **XFCE4 Desktop + VNC Server**: Start from the **Desktop** tab to use the built-in VNC viewer, or optionally connect with an external Android VNC viewer at `127.0.0.1:5901`.
   * **Web Terminal (ttyd)**: Open in your device's browser at `http://localhost:8080` (falls back to `7681` if busy), or `http://<device_ip>:8080` when LAN access is enabled.
   * **VS Code Server (code-server)**: Access full VS Code in your browser at `http://localhost:8080` (falls back to `8443` if busy), or `http://<device_ip>:8080` when LAN access is enabled.
   * **Docker Tools (udocker)**: Run containers with standard `docker` and `docker-compose` commands.
   * **NGINX Web Server** / **OpenSSH Server**: Host local websites and connect securely over LAN.
3. Once installed, launch the service with a single tap directly from the **Overview** tab service card (or the **Desktop** tab for VNC).

### 4. Multi-Container Management & Backups
* **Install More Containers**: Add additional distinct Linux distributions anytime from the Dashboard.
* **Per-Container Isolation**: Each container runs isolated filesystem mounts, independent process trees (`ps aux`), and separate TCP port listeners.
* **Backup & Restore**: Export and import full `.tar.gz` container snapshots under **Settings > Backup & Restore**.
* **Safe Container Deletion**: Remove unwanted containers safely with real-time progress feedback and storage purging.

---

## 🔧 Troubleshooting & Reporting Bugs

* **Background Process Termination (Android 12+)**: Android's *Phantom Process Killer* or aggressive OEM battery optimization can terminate PRoot/VNC processes in the background. Disable battery optimization for **Linux Installer** in Android Settings if long-running sessions stop unexpectedly.
* **Generating a Debug Report**: Before opening a bug report on [GitHub Issues](https://github.com/devwithzachary/LinuxOnAndroid/issues) or asking in [Discord](https://discord.gg/QdT9yCrKmV), open **Settings -> Diagnostics & Debug Report -> Generate Debug Report** in the app and paste the output into your report.

---

## 🤝 Contributing, Security & AI Policy

Contributions, bug reports, and feature requests are welcome! Please read our **[Contributing Guide](CONTRIBUTING.md)** before opening a pull request, and see **[SECURITY.md](SECURITY.md)** for reporting security vulnerabilities privately.

Please also review our **[AI Usage Policy](AI.md)** for guidelines on using AI coding assistants when contributing to this project. All code submitted must be thoroughly reviewed and personally owned by the human author; automated bot PRs are not accepted.

---

## ☕ Support the Project

If Complete Linux Installer (LinuxOnAndroid) has been useful to you, consider supporting continued development:

<div align="center">
  <a href="https://www.patreon.com/DevWithZachary"><img src="https://img.shields.io/badge/Patreon-Become%20a%20Patron-F96854.svg?logo=patreon&logoColor=white&style=for-the-badge" alt="Patreon" /></a>
  &nbsp;
  <a href="https://www.buymeacoffee.com/devwithzachary"><img src="https://img.shields.io/badge/Buy%20Me%20a%20Coffee-Tip%20the%20Dev-FFDD00.svg?logo=buymeacoffee&logoColor=black&style=for-the-badge" alt="Buy Me a Coffee" /></a>
</div>

---

## 📄 License

This project is licensed under the **GNU General Public License v2.0 (GPL-2.0-or-later)** - see the [LICENSE](LICENSE) file for details. Included binaries (PRoot, talloc, libandroid-shmem) remain under their respective open-source licenses.
