package com.devwithzachary.completelinuxinstaller.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Paths
import java.nio.file.attribute.PosixFilePermission

class RootfsClonerTest {

    @Test
    fun suggestCloneNameDeduplicatesExistingNamesCaseInsensitively() {
        assertEquals(
            "Ubuntu Copy",
            RootfsCloner.suggestCloneName("Ubuntu", listOf("Ubuntu", "Debian"))
        )
        assertEquals(
            "Ubuntu Copy 2",
            RootfsCloner.suggestCloneName("Ubuntu", listOf("Ubuntu", "ubuntu copy"))
        )
        assertEquals(
            "Ubuntu Copy 3",
            RootfsCloner.suggestCloneName("Ubuntu", listOf("Ubuntu", "Ubuntu Copy", "Ubuntu Copy 2"))
        )
    }

    @Test
    fun cloneRootfsPreservesSymlinksPermissionsSkipsVirtualDirsAndUpdatesHostname() = runBlocking {
        val tempRoot = Files.createTempDirectory("rootfs_cloner_test").toFile()
        try {
            val src = File(tempRoot, "src").apply { mkdirs() }
            val dst = File(tempRoot, "dst")

            // Regular files with 0755 and 0644 permissions
            val binDir = File(src, "bin").apply { mkdirs() }
            val busybox = File(binDir, "busybox").apply { writeText("#!/bin/sh\necho hi\n") }
            Files.setPosixFilePermissions(
                busybox.toPath(),
                setOf(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.OWNER_EXECUTE,
                    PosixFilePermission.GROUP_READ,
                    PosixFilePermission.GROUP_EXECUTE,
                    PosixFilePermission.OTHERS_READ,
                    PosixFilePermission.OTHERS_EXECUTE
                )
            )

            // Relative symlink (bin/sh -> busybox)
            Files.createSymbolicLink(File(binDir, "sh").toPath(), Paths.get("busybox"))

            // Config files and dangling symlink (etc/mtab -> /proc/self/mounts)
            val etcDir = File(src, "etc").apply { mkdirs() }
            File(etcDir, "os-release").writeText("ID=ubuntu\nPRETTY_NAME=\"Ubuntu 26.04 LTS\"\n")
            File(etcDir, "hostname").writeText("OldHost\n")
            Files.createSymbolicLink(File(etcDir, "mtab").toPath(), Paths.get("/proc/self/mounts"))

            // Ephemeral/virtual root directories with stale contents that must NOT be copied
            File(src, "proc/1").apply { mkdirs() }
            File(src, "proc/1/status").writeText("Name: init\n")
            File(src, "tmp").apply { mkdirs() }
            File(src, "tmp/.X11-lock").writeText("1234\n")

            val result = RootfsCloner.cloneRootfs(
                sourceDir = src,
                destDir = dst,
                newContainerName = "Dev Clone 1"
            )

            assertTrue(result.filesCopied >= 3)
            assertEquals(2, result.symlinksCopied)

            // Symlinks preserved as symlinks (not dereferenced)
            val clonedSh = File(dst, "bin/sh").toPath()
            assertTrue(Files.isSymbolicLink(clonedSh))
            assertEquals("busybox", Files.readSymbolicLink(clonedSh).toString())

            val clonedMtab = File(dst, "etc/mtab").toPath()
            assertTrue(Files.isSymbolicLink(clonedMtab))
            assertEquals("/proc/self/mounts", Files.readSymbolicLink(clonedMtab).toString())

            // Execute bit preserved on regular file
            val clonedBusyboxPerms = Files.getPosixFilePermissions(
                File(dst, "bin/busybox").toPath(),
                LinkOption.NOFOLLOW_LINKS
            )
            assertTrue(PosixFilePermission.OWNER_EXECUTE in clonedBusyboxPerms)

            // Ephemeral directories created empty without copying contents
            assertTrue(File(dst, "proc").isDirectory)
            assertFalse(File(dst, "proc/1").exists())
            assertTrue(File(dst, "tmp").isDirectory)
            assertFalse(File(dst, "tmp/.X11-lock").exists())

            // Hostname updated for clone while os-release stays intact
            assertEquals("DevClone1\n", File(dst, "etc/hostname").readText())
            assertTrue(File(dst, "etc/hosts").readText().contains("DevClone1"))
            assertEquals("export HOSTNAME=\"DevClone1\"\n", File(dst, "etc/profile.d/00-hostname.sh").readText())
            assertTrue(File(dst, "etc/os-release").readText().contains("Ubuntu 26.04 LTS"))
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
