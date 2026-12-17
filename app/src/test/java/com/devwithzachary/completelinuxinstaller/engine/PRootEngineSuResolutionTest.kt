package com.devwithzachary.completelinuxinstaller.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths

class PRootEngineSuResolutionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun resolveSuBinary_prefersUsrBinSuWhenPresent() {
        val rootfs = tempFolder.newFolder("rootfs_usr_bin")
        File(rootfs, "usr/bin").mkdirs()
        File(rootfs, "bin").mkdirs()
        File(rootfs, "usr/bin/su").writeText("su")
        File(rootfs, "bin/su").writeText("su")

        assertEquals("/usr/bin/su", PRootEngine.resolveSuBinary(rootfs))
    }

    @Test
    fun resolveSuBinary_resolvesGuestAbsoluteSymlinkInBin() {
        val rootfs = tempFolder.newFolder("rootfs_symlink")
        val binDir = File(rootfs, "bin").apply { mkdirs() }
        File(binDir, "busybox").writeText("busybox")
        Files.createSymbolicLink(File(binDir, "su").toPath(), Paths.get("/bin/busybox"))

        assertEquals("/bin/su", PRootEngine.resolveSuBinary(rootfs))
    }

    @Test
    fun resolveSuBinary_returnsNullWhenMissing() {
        val rootfs = tempFolder.newFolder("rootfs_missing")
        File(rootfs, "bin").mkdirs()

        assertNull(PRootEngine.resolveSuBinary(rootfs))
    }

    @Test
    fun resolveEffectiveShellCommand_usesSuWhenPresentForNonRootUser() {
        val rootfs = tempFolder.newFolder("rootfs_cmd_su")
        File(rootfs, "usr/bin").mkdirs()
        File(rootfs, "usr/bin/su").writeText("su")

        val cmd = PRootEngine.resolveEffectiveShellCommand(
            targetRootfs = rootfs,
            targetUser = "user",
            command = listOf("/bin/bash"),
            guestShell = "/bin/bash",
            isValidShell = { it == "/bin/bash" }
        )

        assertEquals(listOf("/usr/bin/su", "-s", "/bin/bash", "-", "user"), cmd)
    }

    @Test
    fun resolveEffectiveShellCommand_fallsBackToGuestShellWhenSuMissing() {
        val rootfs = tempFolder.newFolder("rootfs_cmd_no_su")
        File(rootfs, "bin").mkdirs()

        val cmd = PRootEngine.resolveEffectiveShellCommand(
            targetRootfs = rootfs,
            targetUser = "user",
            command = listOf("/bin/bash"),
            guestShell = "/bin/bash",
            isValidShell = { it == "/bin/bash" }
        )

        assertEquals(listOf("/bin/bash"), cmd)
    }

    @Test
    fun resolveEffectiveShellCommand_preservesCommandForRootUser() {
        val rootfs = tempFolder.newFolder("rootfs_cmd_root")
        File(rootfs, "bin").mkdirs()

        val cmd = PRootEngine.resolveEffectiveShellCommand(
            targetRootfs = rootfs,
            targetUser = "root",
            command = listOf("/bin/bash", "-l"),
            guestShell = "/bin/bash",
            isValidShell = { it == "/bin/bash" }
        )

        assertEquals(listOf("/bin/bash", "-l"), cmd)
    }
}
