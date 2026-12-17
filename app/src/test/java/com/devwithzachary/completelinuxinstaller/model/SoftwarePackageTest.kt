package com.devwithzachary.completelinuxinstaller.model

import com.devwithzachary.completelinuxinstaller.model.software.INITD_VERSION
import com.devwithzachary.completelinuxinstaller.model.software.SoftwareRecipeCatalog
import com.devwithzachary.completelinuxinstaller.model.software.buildInitdInstallCommand
import com.devwithzachary.completelinuxinstaller.model.software.buildInitdShim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftwarePackageTest {

    @Test
    fun testGetPresets_returnsNonEmptyList() {
        val presets = SoftwarePackage.getPresets()
        assertTrue("Preset package list should not be empty", presets.isNotEmpty())
        assertEquals(37, presets.size)
    }

    @Test
    fun testPresets_haveUniqueIds() {
        val presets = SoftwarePackage.getPresets()
        val ids = presets.map { it.id }
        assertEquals("Package IDs must all be unique", ids.size, ids.toSet().size)
    }

    @Test
    fun testPresets_containRequiredNonInteractiveFlags() {
        val presets = SoftwarePackage.getPresets()
        for (pkg in presets) {
            assertTrue("Package ${pkg.id} must include DEBIAN_FRONTEND=noninteractive in install command", pkg.installCommand.contains("DEBIAN_FRONTEND=noninteractive"))
            assertTrue("Package ${pkg.id} must include non-interactive apt options", pkg.installCommand.contains("apt-get install -y"))
            if (SoftwareRecipeCatalog.getById(pkg.id) == null) {
                assertTrue("Package ${pkg.id} must include dpkg recovery flag", pkg.installCommand.contains("dpkg --configure -a"))
                assertTrue("Package ${pkg.id} must include policy-rc.d service block", pkg.installCommand.contains("policy-rc.d"))
                assertTrue("Package ${pkg.id} must include messagebus system user initialization", pkg.installCommand.contains("messagebus:"))
                assertTrue("Package ${pkg.id} must include cargo/libexec permission fixes", pkg.installCommand.contains("chmod -R 755 /usr/lib/cargo /usr/libexec"))
            }
        }
    }

    @Test
    fun testPresets_defineExpectedBinaries() {
        val presets = SoftwarePackage.getPresets()
        for (pkg in presets) {
            assertNotNull("Package ${pkg.id} should have a non-null expectedBinaries list", pkg.expectedBinaries)
            assertFalse("Package ${pkg.id} must define at least 1 expected binary", pkg.expectedBinaries.isEmpty())
            for (binPath in pkg.expectedBinaries) {
                assertFalse("Binary path '$binPath' should not start with a leading slash", binPath.startsWith("/"))
            }
        }
    }

    @Test
    fun testPreset_openssh_server_configuresSecurityAndForeground() {
        val openssh = SoftwarePackage.getPresets().find { it.id == "openssh_server" }
        assertNotNull("openssh_server preset must exist", openssh)
        openssh?.let {
            assertFalse("installCommand must not start sshd in foreground", it.installCommand.contains("(/usr/sbin/sshd -p 2222 2>/dev/null || true)"))
            assertTrue("launchCommand must exist for openssh_server", it.launchCommand != null && it.launchCommand.contains("sshd -p 2222"))
            assertTrue("installCommand must configure UsePAM no", it.installCommand.contains("UsePAM no"))
            assertTrue("installCommand must configure StrictModes no", it.installCommand.contains("StrictModes no"))
        }
    }

    @Test
    fun testBuildSshLaunchCommand_defaultAndCustomPorts() {
        val defaultCmd = SoftwarePackage.buildSshLaunchCommand()
        assertTrue("Default SSH launch command must contain port 2222", defaultCmd.contains("/usr/sbin/sshd -p 2222"))

        val customCmd = SoftwarePackage.buildSshLaunchCommand(8022)
        assertTrue("Custom SSH launch command must contain port 8022", customCmd.contains("/usr/sbin/sshd -p 8022"))
        assertFalse("Custom SSH launch command must not contain port 2222", customCmd.contains("/usr/sbin/sshd -p 2222"))

        val invalidPortCmd = SoftwarePackage.buildSshLaunchCommand(999999)
        assertTrue("Invalid port should fall back to 2222", invalidPortCmd.contains("/usr/sbin/sshd -p 2222"))

        val zeroPortCmd = SoftwarePackage.buildSshLaunchCommand(0)
        assertTrue("Zero port should fall back to 2222", zeroPortCmd.contains("/usr/sbin/sshd -p 2222"))
    }

    @Test
    fun testBuildSshPostInstallNotes_customPorts() {
        val defaultNotes = SoftwarePackage.buildSshPostInstallNotes()
        assertTrue("Default notes must mention port 2222", defaultNotes.contains("-p 2222"))

        val customNotes = SoftwarePackage.buildSshPostInstallNotes(2022)
        assertTrue("Custom notes must mention port 2022", customNotes.contains("-p 2022"))
    }

    @Test
    fun testGetPresets_customSshPort() {
        val presets = SoftwarePackage.getPresets(sshPort = 8022)
        val sshPkg = presets.find { it.id == "openssh_server" }
        assertNotNull("openssh_server must exist", sshPkg)
        sshPkg?.let {
            assertTrue("launchCommand must reflect custom port 8022", it.launchCommand != null && it.launchCommand.contains("/usr/sbin/sshd -p 8022"))
            assertTrue("postInstallNotes must reflect custom port 8022", it.postInstallNotes != null && it.postInstallNotes.contains("-p 8022"))
        }
    }

    @Test
    fun testPreset_xfce_desktop_configuresVncAndStartup() {
        val xfce = SoftwarePackage.getPresets().find { it.id == "xfce_desktop" }
        assertNotNull("xfce_desktop preset must exist", xfce)
        xfce?.let {
            assertTrue("installCommand must configure xstartup", it.installCommand.contains("/etc/vnc/xstartup"))
            assertTrue("installCommand must configure startxfce4", it.installCommand.contains("startxfce4"))
            assertTrue("installCommand must configure dbus-launch", it.installCommand.contains("dbus-launch"))
            assertTrue("installCommand must configure bwrap stub", it.installCommand.contains("/usr/bin/bwrap"))
            assertTrue("launchCommand must exist for xfce_desktop", it.launchCommand != null)
            assertTrue("launchCommand must start display :1", it.launchCommand?.contains("vncserver :1") == true)
            assertTrue("launchCommand must specify SecurityTypes VncAuth", it.launchCommand?.contains("-SecurityTypes VncAuth") == true)
            assertTrue("launchCommand must specify -localhost by default", it.launchCommand?.contains("-localhost") == true)
            assertFalse("launchCommand must not allow None security type", it.launchCommand?.contains("None") == true)
            assertFalse("launchCommand must not include --I-KNOW-THIS-IS-INSECURE", it.launchCommand?.contains("--I-KNOW-THIS-IS-INSECURE") == true)
            assertTrue("launchCommand must specify -UseBlacklist=0", it.launchCommand?.contains("-UseBlacklist=0") == true)
        }
    }

    @Test
    fun testPreset_web_terminal_definedAndValid() {
        val presets = SoftwarePackage.getPresets()
        val webPkg = presets.find { it.id == "web_terminal" }
        assertNotNull("web_terminal preset must exist", webPkg)
        webPkg?.let {
            assertEquals("Browser Web Terminal (ttyd)", it.name)
            assertEquals(SoftwareCategory.NETWORKING, it.category)
            assertEquals("Terminal", it.iconName)
            assertTrue("Expected binaries must include usr/bin/ttyd", it.expectedBinaries.contains("usr/bin/ttyd"))
            val cmd = it.launchCommand
            assertNotNull("launchCommand must exist for web_terminal", cmd)
            assertTrue("launchCommand must use writable flag -W", cmd?.contains("-W") == true)
            assertTrue("launchCommand must bind to loopback 127.0.0.1 by default", cmd?.contains("-i 127.0.0.1") == true)
            assertTrue("launchCommand must support fallback to 7681", cmd?.contains("PORT=7681") == true)
            assertTrue("launchCommand must setup ptmx permissions", cmd?.contains("/dev/ptmx") == true)
            assertNotNull("postInstallNotes must exist for web_terminal", it.postInstallNotes)
        }
    }

    @Test
    fun testWebTerminal_lanAccessToggle() {
        val localContainer = ContainerInstance(id = "c1", name = "Test", distroId = "ubuntu", distroName = "Ubuntu", rootDirPath = "/tmp/c1", webTerminalLanAccess = false)
        val lanContainer = ContainerInstance(id = "c2", name = "Test", distroId = "ubuntu", distroName = "Ubuntu", rootDirPath = "/tmp/c2", webTerminalLanAccess = true, userPassword = "mysecretpassword", defaultUser = "customuser")

        val localPresets = SoftwarePackage.getPresetsForContainer(localContainer)
        val lanPresets = SoftwarePackage.getPresetsForContainer(lanContainer)

        val localWeb = localPresets.find { it.id == "web_terminal" }!!
        val lanWeb = lanPresets.find { it.id == "web_terminal" }!!

        assertTrue("Local web terminal must bind to 127.0.0.1", localWeb.launchCommand!!.contains("-i 127.0.0.1"))
        assertFalse("Local web terminal must not require password", localWeb.launchCommand.contains("-c "))

        assertFalse("LAN web terminal must not bind only to 127.0.0.1", lanWeb.launchCommand!!.contains("-i 127.0.0.1"))
        assertTrue("LAN web terminal must configure credentials", lanWeb.launchCommand.contains("-c customuser:mysecretpassword"))
    }

    @Test
    fun testCodeServer_lanAccessToggle() {
        val localContainer = ContainerInstance(id = "c1", name = "Test", distroId = "ubuntu", distroName = "Ubuntu", rootDirPath = "/tmp/c1", codeServerLanAccess = false)
        val lanContainer = ContainerInstance(id = "c2", name = "Test", distroId = "ubuntu", distroName = "Ubuntu", rootDirPath = "/tmp/c2", codeServerLanAccess = true, codeServerPassword = "token12345678")

        val localPresets = SoftwarePackage.getPresetsForContainer(localContainer)
        val lanPresets = SoftwarePackage.getPresetsForContainer(lanContainer)

        val localCode = localPresets.find { it.id == "code_server" }!!
        val lanCode = lanPresets.find { it.id == "code_server" }!!

        assertTrue("Local code-server must bind to 127.0.0.1", localCode.launchCommand!!.contains("--bind-addr 127.0.0.1:"))
        assertTrue("Local code-server must use --auth none", localCode.launchCommand.contains("--auth none"))

        assertTrue("LAN code-server must bind to 0.0.0.0", lanCode.launchCommand!!.contains("--bind-addr 0.0.0.0:"))
        assertTrue("LAN code-server must use --auth password", lanCode.launchCommand.contains("--auth password"))
        assertTrue("LAN code-server must export PASSWORD", lanCode.launchCommand.contains("export PASSWORD='token12345678'"))
    }

    @Test
    fun testVncServer_lanAccessToggle() {
        val localContainer = ContainerInstance(id = "c1", name = "Test", distroId = "ubuntu", distroName = "Ubuntu", rootDirPath = "/tmp/c1", vncLanAccess = false)
        val lanContainer = ContainerInstance(id = "c2", name = "Test", distroId = "ubuntu", distroName = "Ubuntu", rootDirPath = "/tmp/c2", vncLanAccess = true)

        val localPresets = SoftwarePackage.getPresetsForContainer(localContainer)
        val lanPresets = SoftwarePackage.getPresetsForContainer(lanContainer)

        val localVnc = localPresets.find { it.id == "xfce_desktop" }!!
        val lanVnc = lanPresets.find { it.id == "xfce_desktop" }!!

        assertTrue("Local VNC must use -localhost", localVnc.launchCommand!!.contains("-localhost"))
        assertFalse("Local VNC must not use -nolocalhost", localVnc.launchCommand.contains("-nolocalhost"))

        assertTrue("LAN VNC must use -nolocalhost", lanVnc.launchCommand!!.contains("-nolocalhost"))
        assertFalse("LAN VNC must not use -localhost ", lanVnc.launchCommand.contains("-localhost "))
    }

    @Test
    fun testVncServer_customPassword() {
        val containerWithCustomVnc = ContainerInstance(
            id = "c1",
            name = "Test",
            distroId = "ubuntu",
            distroName = "Ubuntu",
            rootDirPath = "/tmp/c1",
            userPassword = "userPass",
            vncPassword = "vncSecret"
        )
        val presets = SoftwarePackage.getPresetsForContainer(containerWithCustomVnc)
        val vnc = presets.find { it.id == "xfce_desktop" }!!
        assertTrue("VNC launch command must use custom vncPassword", vnc.launchCommand!!.contains("vncSecret"))
    }

    @Test
    fun testPreset_docker_tools_definedAndValid() {
        val presets = SoftwarePackage.getPresets()
        val dockerPkg = presets.find { it.id == "docker_tools" }
        assertNotNull("docker_tools preset must exist", dockerPkg)
        dockerPkg?.let {
            assertEquals("Docker & Container Tools", it.name)
            assertEquals(SoftwareCategory.DEVELOPMENT, it.category)
            assertEquals("Apps", it.iconName)
            assertTrue("Expected binaries must include usr/bin/docker", it.expectedBinaries.contains("usr/bin/docker"))
            val cmd = it.launchCommand
            assertNotNull("launchCommand must exist for docker_tools", cmd)
            assertTrue("launchCommand must check udocker and docker", cmd?.contains("udocker") == true && cmd.contains("docker"))
            assertTrue("postInstallNotes must explain udocker and DOCKER_HOST", it.postInstallNotes?.contains("udocker") == true && it.postInstallNotes.contains("DOCKER_HOST"))
        }
    }

    @Test
    fun testIsBinaryPresent_regularFileAndAliases() {
        val tempDir = java.io.File(System.getProperty("java.io.tmpdir"), "test_rootfs_bin_" + System.currentTimeMillis()).apply { mkdirs() }
        try {
            val usrBin = java.io.File(tempDir, "usr/bin").apply { mkdirs() }
            val usrLocalBin = java.io.File(tempDir, "usr/local/bin").apply { mkdirs() }
            val startxfce4 = java.io.File(usrBin, "startxfce4").apply { createNewFile() }
            val tigervncserver = java.io.File(usrBin, "tigervncserver").apply { createNewFile() }
            val ttydBinary = java.io.File(usrLocalBin, "ttyd").apply { createNewFile() }
            val udockerBinary = java.io.File(usrLocalBin, "udocker").apply { createNewFile() }

            // startxfce4 should be detected directly
            assertTrue("startxfce4 must be present", SoftwarePackage.isBinaryPresent(tempDir, "usr/bin/startxfce4"))

            // vncserver should be detected via tigervncserver alias
            assertTrue("vncserver must be detected via tigervncserver alias", SoftwarePackage.isBinaryPresent(tempDir, "usr/bin/vncserver"))

            // ttyd at usr/local/bin/ttyd should be detected when checking usr/bin/ttyd alias
            assertTrue("ttyd must be detected via alias", SoftwarePackage.isBinaryPresent(tempDir, "usr/bin/ttyd"))
            assertTrue("ttyd direct usr/local/bin check must be true", SoftwarePackage.isBinaryPresent(tempDir, "usr/local/bin/ttyd"))

            // udocker at usr/local/bin/udocker should be detected when checking usr/bin/docker alias
            assertTrue("docker alias must detect udocker", SoftwarePackage.isBinaryPresent(tempDir, "usr/bin/docker"))
            assertTrue("udocker direct usr/local/bin check must be true", SoftwarePackage.isBinaryPresent(tempDir, "usr/local/bin/udocker"))

            // Non-existent binary returns false
            assertFalse("nonexistent binary must return false", SoftwarePackage.isBinaryPresent(tempDir, "usr/bin/nonexistent_xyz"))
            assertFalse("nonexistent code-server binary must safely return false without recursion", SoftwarePackage.isBinaryPresent(tempDir, "usr/bin/code-server"))
            assertFalse("nonexistent code-server usr/local/bin must safely return false without recursion", SoftwarePackage.isBinaryPresent(tempDir, "usr/local/bin/code-server"))
            assertFalse("nonexistent ttyd in other dir must return false", SoftwarePackage.isBinaryPresent(tempDir, "usr/bin/missing-ttyd"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun testIsBinaryPresent_containerRelativeSymlink() {
        val tempDir = java.io.File(System.getProperty("java.io.tmpdir"), "test_rootfs_symlink_" + System.currentTimeMillis()).apply { mkdirs() }
        try {
            val usrBin = java.io.File(tempDir, "usr/bin").apply { mkdirs() }
            val etcAlt = java.io.File(tempDir, "etc/alternatives").apply { mkdirs() }
            val realTarget = java.io.File(usrBin, "tigervncserver").apply { createNewFile() }

            // Create absolute symlink etc/alternatives/vncserver -> /usr/bin/tigervncserver
            val altLink = java.io.File(etcAlt, "vncserver")
            java.nio.file.Files.createSymbolicLink(altLink.toPath(), java.nio.file.Paths.get("/usr/bin/tigervncserver"))

            // Create absolute symlink usr/bin/vncserver -> /etc/alternatives/vncserver
            val binLink = java.io.File(usrBin, "vncserver")
            java.nio.file.Files.createSymbolicLink(binLink.toPath(), java.nio.file.Paths.get("/etc/alternatives/vncserver"))

            // Standard File.exists() fails on host because /etc/alternatives does not exist on host
            // But SoftwarePackage.isBinaryPresent must resolve the container-relative symlink chain!
            assertTrue("isBinaryPresent must resolve container-relative symlink chains", SoftwarePackage.isBinaryPresent(tempDir, "usr/bin/vncserver"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun testPreset_initd_service_manager_pinsVersionAndHashes() {
        val recipe = SoftwareRecipeCatalog.getById("initd_service_manager")
        assertNotNull("initd_service_manager recipe must exist", recipe)
        val initd = recipe!!
        val cmd = buildInitdInstallCommand(PackageManagerType.APT)
        assertNotNull("initd must install on APT distros", cmd)
        cmd?.let {
            assertTrue(
                "installCommand must pin the release tag and asset version",
                it.contains("releases/download/$INITD_VERSION/initd-v$INITD_VERSION-linux-")
            )
            assertTrue(
                "installCommand must contain the amd64 SHA256 hash",
                it.contains("0dcd1f33ee224ab1f70d264db9378c434cde9bd8c82abba4009e008c5d85c801")
            )
            assertTrue(
                "installCommand must contain the arm64 SHA256 hash",
                it.contains("0484f46990bf48b7b46223064d79c029d2a6789aa24e7fd7b82efea0e3d4634e")
            )
            assertTrue("installCommand must verify SHA256 with sha256sum -c", it.contains("sha256sum -c"))
            assertTrue("installCommand must install initd to /usr/local/lib/initd/initd", it.contains("/usr/local/lib/initd/initd"))
            assertTrue("installCommand must install systemctl client to /usr/local/lib/initd/systemctl", it.contains("/usr/local/lib/initd/systemctl"))
            assertTrue("installCommand must create /usr/local/bin before writing the shim", it.contains("/usr/local/bin"))
            assertFalse("installCommand must not ship a session hook (the shim starts the daemon lazily)", it.contains("/etc/profile.d"))
            assertTrue("installCommand must guard armv7 with uname -m arch check", it.contains("uname -m"))
            assertTrue("installCommand must reject non-arm64/amd64 architectures", it.contains("x86_64"))
            assertTrue("installCommand must use python3 to extract the zip (unzip absent in ubuntu base)", it.contains("python3 -m zipfile"))
            assertTrue("installCommand must back up the original systemctl stub", it.contains("systemctl.loa-stub"))
        }
        assertEquals(
            "expectedBinaries must match installed artifacts",
            setOf(
                "usr/local/lib/initd/initd",
                "usr/local/lib/initd/systemctl",
                "usr/local/bin/systemctl",
                "usr/bin/systemctl"
            ),
            initd.expectedBinaries.toSet()
        )
        assertEquals("systemctl list-units", initd.toSoftwarePackage().launchCommand)
    }

    @Test
    fun testPreset_initd_hiddenOnDistrosWithNativeServiceManagers() {
        val pkg = SoftwarePackage.getPresets().find { it.id == "initd_service_manager" }
        assertNotNull("initd_service_manager preset must be registered in SoftwareRecipeCatalog", pkg)
        pkg?.let {
            assertTrue("initd must be hidden on Alpine (OpenRC)", "alpine_3_24" in it.unsupportedDistros)
            assertTrue("initd must be hidden on Void (runit)", "void_rolling" in it.unsupportedDistros)
            assertEquals("initd must stay visible on Debian-family distros", 2, it.unsupportedDistros.size)
            assertEquals(SoftwareCategory.UTILITIES, it.category)
            assertEquals("Tune", it.iconName)
        }
    }

    @Test
    fun testBuildInitdInstallCommand_bootstrapsWithEachSupportedPackageManager() {
        val aptCmd = buildInitdInstallCommand(PackageManagerType.APT)
        assertNotNull("initd must support APT distros", aptCmd)
        assertTrue("APT bootstrap must install curl non-interactively", aptCmd!!.contains("apt-get install -y"))
        assertTrue("APT bootstrap must be non-interactive", aptCmd.contains("DEBIAN_FRONTEND=noninteractive"))
        assertTrue("APT bootstrap must repair an interrupted dpkg state", aptCmd.contains("dpkg --configure -a"))

        val dnfCmd = buildInitdInstallCommand(PackageManagerType.DNF)
        assertNotNull("initd must support DNF distros", dnfCmd)
        assertTrue("DNF bootstrap must use dnf", dnfCmd!!.contains("dnf install -y"))

        val pacmanCmd = buildInitdInstallCommand(PackageManagerType.PACMAN)
        assertNotNull("initd must support Pacman distros", pacmanCmd)
        assertTrue("Pacman bootstrap must use pacman", pacmanCmd!!.contains("pacman -Sy --noconfirm"))
        assertTrue("Pacman bootstrap must pass --overwrite \"*\"", pacmanCmd.contains("--overwrite \"*\""))

        assertNull("initd must not install on APK distros", buildInitdInstallCommand(PackageManagerType.APK))
        assertNull("initd must not install on XBPS distros", buildInitdInstallCommand(PackageManagerType.XBPS))
    }

    @Test
    fun testPreset_initd_shimInterceptsReboot() {
        val shim = buildInitdShim()
        assertTrue("shim must intercept reboot", shim.contains("reboot|poweroff|halt"))
        assertFalse("shim must be POSIX sh (no bashisms)", shim.contains("[["))
        assertTrue("shim must be POSIX sh shebang", shim.startsWith("#!/bin/sh"))
        assertTrue("shim must retry the daemon before giving up", shim.contains("start_daemon"))
        assertTrue("shim must respect LOA_NO_INITD_AUTOSTART", shim.contains("LOA_NO_INITD_AUTOSTART"))
    }

    @Test
    fun testPreset_initd_shimNeverFakesServiceState() {
        val shim = buildInitdShim()
        // The whole point of #20 is that the old stub lied. The shim must not grow its
        // own idea of "enabled" that initd never reads.
        assertFalse("shim must not emulate enable state with .wants symlinks", shim.contains(".wants"))
        assertFalse("shim must not emulate enable/disable", shim.contains("enable)"))
        // daemon-reload is safe to no-op, but commands that mutate state must fail loudly.
        assertTrue("shim must tolerate daemon-reload while the daemon is down", shim.contains("daemon-reload"))
        assertTrue("shim must fail loudly for everything else", shim.contains("is not running"))
    }

    @Test
    fun testPreset_initd_uninstallRestoresSystemctlStub() {
        val pkg = SoftwarePackage.getPresets().find { it.id == "initd_service_manager" }!!
        val uninstall = pkg.uninstallCommand
        assertTrue("uninstall must not be blank", uninstall.isNotBlank())
        assertFalse("uninstall must never use pkill -f", uninstall.contains("pkill -f"))
        assertTrue("uninstall must stop the daemon", uninstall.contains("pkill -x initd"))
        assertTrue("uninstall must restore the backed up systemctl stub", uninstall.contains("mv -f /usr/bin/systemctl.loa-stub /usr/bin/systemctl"))
        assertTrue("uninstall must remove the installed binaries", uninstall.contains("rm -rf /usr/local/lib/initd"))
    }
}
