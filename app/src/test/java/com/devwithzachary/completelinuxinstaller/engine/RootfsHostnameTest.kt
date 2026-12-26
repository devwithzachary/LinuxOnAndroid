package com.devwithzachary.completelinuxinstaller.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RootfsHostnameTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testWriteHostnameFiles_writesHostnameHostsAndProfile() {
        val rootfs = tempFolder.newFolder("rootfs")
        RootfsManager.writeHostnameFiles(rootfs, "NewServer")

        assertEquals("NewServer\n", File(rootfs, "etc/hostname").readText())
        assertTrue(
            File(rootfs, "etc/hosts").readText()
                .contains("127.0.0.1   localhost localhost.localdomain NewServer")
        )
        assertEquals(
            "export HOSTNAME=\"NewServer\"\n",
            File(rootfs, "etc/profile.d/00-hostname.sh").readText()
        )
    }

    @Test
    fun testWriteHostnameFiles_replacesExistingHostnameLineInBashrc() {
        val rootfs = tempFolder.newFolder("rootfs")
        val bashrc = File(rootfs, "etc/bash.bashrc")
        bashrc.parentFile.mkdirs()
        bashrc.writeText("export PATH=\$PATH\nexport HOSTNAME=\"OldName\"\n")

        RootfsManager.writeHostnameFiles(rootfs, "NewName")

        val content = bashrc.readText()
        assertFalse(content.contains("OldName"))
        assertTrue(content.contains("export HOSTNAME=\"NewName\""))
        assertTrue(content.contains("export PATH="))
    }

    @Test
    fun testWriteHostnameFiles_appendsHostnameLineWhenMissing() {
        val rootfs = tempFolder.newFolder("rootfs")
        val bashrc = File(rootfs, "etc/bash.bashrc")
        bashrc.parentFile.mkdirs()
        bashrc.writeText("export PATH=\$PATH\n")

        RootfsManager.writeHostnameFiles(rootfs, "NewName")

        assertTrue(bashrc.readText().contains("export HOSTNAME=\"NewName\""))
    }

    @Test
    fun testWriteHostnameFiles_doesNotCreateBashrc() {
        val rootfs = tempFolder.newFolder("rootfs")
        RootfsManager.writeHostnameFiles(rootfs, "NewName")
        assertFalse(File(rootfs, "etc/bash.bashrc").exists())
    }
}
