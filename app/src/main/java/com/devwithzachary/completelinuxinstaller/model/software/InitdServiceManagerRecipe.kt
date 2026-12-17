package com.devwithzachary.completelinuxinstaller.model.software

import com.devwithzachary.completelinuxinstaller.model.PackageManagerType
import com.devwithzachary.completelinuxinstaller.model.SoftwareCategory

/**
 * Addresses #20: systemd cannot run in proot, so applications that call `systemctl`
 * either hit a stub that exits 0 (and fail silently) or fail outright. This recipe
 * installs EdwardLab/initd, a lightweight systemd-compatible init system, together
 * with a `systemctl` shim that starts the daemon on first use.
 *
 * Alpine (OpenRC) and Void (runit) already ship a working service manager, so the
 * preset is hidden there via [SoftwareRecipe.unsupportedDistros].
 */
internal const val INITD_VERSION = "0.0.2"

private const val INITD_SHA256_ARM64 = "0484f46990bf48b7b46223064d79c029d2a6789aa24e7fd7b82efea0e3d4634e"
private const val INITD_SHA256_AMD64 = "0dcd1f33ee224ab1f70d264db9378c434cde9bd8c82abba4009e008c5d85c801"

private const val INITD_SYSTEMCTL_PATH = "/usr/local/bin/systemctl"
private const val INITD_STUB_BACKUP_PATH = "/usr/bin/systemctl.loa-stub"

/**
 * POSIX sh client wrapper: starts the daemon on demand, blocks unsafe power actions,
 * and otherwise defers to initd's own client so state is never faked.
 */
fun buildInitdShim(): String = listOf(
    "#!/bin/sh",
    "# LinuxOnAndroid shim: initd-backed systemctl with automatic daemon recovery",
    "CLIENT=/usr/local/lib/initd/systemctl",
    "DAEMON=/usr/local/lib/initd/initd",
    "SOCK=/run/initd.sock",
    "LOCK=/run/.initd-start.lock",
    "LOG=/var/log/initd.log",
    "",
    "case \"\$1\" in",
    "    reboot|poweroff|halt)",
    "        echo \"systemctl \$1 is not supported in LinuxOnAndroid.\" >&2",
    "        exit 1",
    "        ;;",
    "esac",
    "",
    "alive() {",
    "    [ -S \"\$SOCK\" ] && \"\$CLIENT\" list-units >/dev/null 2>&1",
    "}",
    "",
    "clear_stale_lock() {",
    "    if [ -d \"\$LOCK\" ] && ! find \"\$LOCK\" -maxdepth 0 -newermt '-10 seconds' >/dev/null 2>&1; then",
    "        rmdir \"\$LOCK\" 2>/dev/null",
    "    fi",
    "}",
    "",
    "wait_alive() {",
    "    i=0",
    "    while [ \"\$i\" -lt 30 ]; do",
    "        if alive; then return 0; fi",
    "        sleep 0.1",
    "        i=\$((i + 1))",
    "    done",
    "    return 1",
    "}",
    "",
    "start_daemon() {",
    "    clear_stale_lock",
    "    if mkdir \"\$LOCK\" 2>/dev/null; then",
    "        ( umask 000; nohup \"\$DAEMON\" --socket >\"\$LOG\" 2>&1 & sleep 1; rmdir \"\$LOCK\" 2>/dev/null ) &",
    "    fi",
    "    wait_alive",
    "}",
    "",
    "if alive; then",
    "    exec \"\$CLIENT\" \"\$@\"",
    "fi",
    "",
    "# Avoid spawning a lingering initd daemon inside one-shot package installer PRoot processes.",
    "if [ \"\${LOA_NO_INITD_AUTOSTART:-0}\" = \"1\" ]; then",
    "    exit 0",
    "fi",
    "",
    "start_daemon",
    "",
    "if alive; then",
    "    exec \"\$CLIENT\" \"\$@\"",
    "fi",
    "",
    "# daemon-reload has nothing to reload while the daemon is down; treat it as a no-op.",
    "if [ \"\$1\" = \"daemon-reload\" ]; then",
    "    exit 0",
    "fi",
    "",
    "echo \"initd service manager is not running and 'systemctl \$1' requires the daemon.\" >&2",
    "exit 1"
).joinToString("\n")

/**
 * Download, verify, unpack and install steps. Identical on every supported package
 * manager: initd ships prebuilt binaries, so only the bootstrap differs.
 */
private fun initdInstallSteps(): String = listOf(
    "INITD_ARCH=\$(uname -m) && \\",
    "INITD_VERSION=$INITD_VERSION && \\",
    "if [ \"\$INITD_ARCH\" = \"aarch64\" ] || [ \"\$INITD_ARCH\" = \"arm64\" ]; then INITD_ARCH=arm64; INITD_SHA=$INITD_SHA256_ARM64; elif [ \"\$INITD_ARCH\" = \"x86_64\" ]; then INITD_ARCH=amd64; INITD_SHA=$INITD_SHA256_AMD64; else echo \"ERROR: initd requires arm64 or x86_64 (detected: \$INITD_ARCH).\" >&2; exit 1; fi && \\",
    "rm -rf /tmp/initd-pkg /tmp/initd-pkg.zip && mkdir -p /tmp/initd-pkg /usr/local/lib/initd /usr/local/bin /var/log && \\",
    "curl -fSL --retry 3 --connect-timeout 20 -o /tmp/initd-pkg.zip \"https://github.com/EdwardLab/initd/releases/download/$INITD_VERSION/initd-v$INITD_VERSION-linux-\${INITD_ARCH}.zip\" && \\",
    "echo \"\$INITD_SHA  /tmp/initd-pkg.zip\" | sha256sum -c - && \\",
    "python3 -m zipfile -e /tmp/initd-pkg.zip /tmp/initd-pkg && \\",
    "[ -f /tmp/initd-pkg/initd ] && [ -f /tmp/initd-pkg/systemctl ] && \\",
    "install -m 755 /tmp/initd-pkg/initd /usr/local/lib/initd/initd && \\",
    "install -m 755 /tmp/initd-pkg/systemctl /usr/local/lib/initd/systemctl && \\",
    "{ [ ! -e /usr/bin/systemctl ] || { [ -e $INITD_STUB_BACKUP_PATH ] || mv /usr/bin/systemctl $INITD_STUB_BACKUP_PATH; }; } && \\",
    "ln -sf $INITD_SYSTEMCTL_PATH /usr/bin/systemctl && \\",
    "cat << 'SHIMEOF' > $INITD_SYSTEMCTL_PATH",
    buildInitdShim(),
    "SHIMEOF",
    "chmod 755 $INITD_SYSTEMCTL_PATH && \\",
    "rm -rf /tmp/initd-pkg /tmp/initd-pkg.zip && \\",
    "echo \"initd v$INITD_VERSION (\$INITD_ARCH) installed successfully.\""
).joinToString("\n")

/**
 * Full install command for [packageManager], or null on package managers whose
 * distros already ship a service manager (Alpine/OpenRC, Void/runit).
 */
fun buildInitdInstallCommand(packageManager: PackageManagerType): String? {
    val bootstrap = when (packageManager) {
        PackageManagerType.APT ->
            "export DEBIAN_FRONTEND=noninteractive && (dpkg --configure -a 2>/dev/null || true) && apt-get update && apt-get install -y --no-install-recommends curl python3 ca-certificates && \\"
        PackageManagerType.DNF ->
            "{ command -v curl >/dev/null 2>&1 && command -v python3 >/dev/null 2>&1 || dnf install -y curl python3; } && \\"
        PackageManagerType.PACMAN ->
            "{ command -v curl >/dev/null 2>&1 && command -v python3 >/dev/null 2>&1 || pacman -Sy --noconfirm --overwrite \"*\" --needed curl python3; } && \\"
        PackageManagerType.APK, PackageManagerType.XBPS -> return null
    }
    return bootstrap + "\n" + initdInstallSteps()
}

private const val INITD_UNINSTALL_COMMAND =
    "rm -f $INITD_SYSTEMCTL_PATH; " +
        "rm -rf /usr/local/lib/initd; " +
        "if [ -e $INITD_STUB_BACKUP_PATH ]; then mv -f $INITD_STUB_BACKUP_PATH /usr/bin/systemctl; " +
        "else rm -f /usr/bin/systemctl; fi; true"

private const val INITD_STOP_DAEMON = "pkill -x initd 2>/dev/null || killall -9 initd 2>/dev/null || true"

private val INITD_INSTALL_COMMANDS: Map<PackageManagerType, String> =
    listOf(
        PackageManagerType.APT,
        PackageManagerType.DNF,
        PackageManagerType.PACMAN
    ).associateWith { buildInitdInstallCommand(it)!! }

val InitdServiceManagerRecipe = SoftwareRecipe(
    id = "initd_service_manager",
    name = "initd Service Manager",
    description = "Lightweight systemd-compatible init system. Enables systemctl start/stop/enable for services in proot where systemd cannot run.",
    category = SoftwareCategory.UTILITIES,
    iconName = "Tune",
    expectedBinaries = listOf(
        "usr/local/lib/initd/initd",
        "usr/local/lib/initd/systemctl",
        "usr/local/bin/systemctl",
        "usr/bin/systemctl"
    ),
    customInstallCommands = INITD_INSTALL_COMMANDS,
    customUninstallCommands = INITD_INSTALL_COMMANDS.keys.associateWith { INITD_UNINSTALL_COMMAND },
    preUninstallCommand = INITD_STOP_DAEMON,
    unsupportedDistros = setOf("alpine_3_24", "void_rolling"),
    launchCommand = "systemctl list-units",
    postInstallNotes = "The service manager starts on your first systemctl command. Manage services with 'systemctl start/stop/enable <unit>'. 'systemctl reboot/poweroff/halt' is disabled."
)
