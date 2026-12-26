package com.devwithzachary.completelinuxinstaller.engine

import com.devwithzachary.completelinuxinstaller.model.ContainerInstance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContainerRenameTest {

    private fun container(id: String, name: String) = ContainerInstance(
        id = id,
        name = name,
        distroId = "ubuntu_26_04",
        distroName = "Ubuntu 26.04 LTS",
        rootDirPath = "/tmp/$id/rootfs",
        externalFolderName = "ubuntuContainer"
    )

    @Test
    fun testFormatContainerHostname_capsAt63Chars() {
        assertEquals(63, ContainerManager.formatContainerHostname("a".repeat(80)).length)
    }

    @Test
    fun testUniqueContainerHostname_noCollisionKeepsBase() {
        assertEquals(
            "MyUbuntu",
            ContainerManager.uniqueContainerHostname("My Ubuntu", setOf("Debian12"))
        )
    }

    @Test
    fun testUniqueContainerHostname_appendsSuffixOnCollision() {
        assertEquals(
            "MyUbuntu2",
            ContainerManager.uniqueContainerHostname("My Ubuntu", setOf("MyUbuntu"))
        )
        assertEquals(
            "MyUbuntu3",
            ContainerManager.uniqueContainerHostname("my-ubuntu", setOf("MyUbuntu", "MyUbuntu2"))
        )
    }

    @Test
    fun testUniqueContainerHostname_collisionIsCaseInsensitive() {
        assertEquals(
            "MyUbuntu2",
            ContainerManager.uniqueContainerHostname("My Ubuntu", setOf("myubuntu"))
        )
    }

    @Test
    fun testUniqueContainerHostname_keeps63CharLimitWithSuffix() {
        val base = "a".repeat(80)
        val result = ContainerManager.uniqueContainerHostname(
            base,
            setOf(ContainerManager.formatContainerHostname(base))
        )
        assertEquals(63, result.length)
        assertTrue(result.endsWith("2"))
    }

    @Test
    fun testUniqueContainerHostname_blankNameFallsBackToLocalhost() {
        assertEquals("localhost", ContainerManager.uniqueContainerHostname("!!!", emptySet()))
        assertEquals("localhost2", ContainerManager.uniqueContainerHostname("!!!", setOf("localhost")))
    }

    @Test
    fun testRenameContainerIn_trimsAndRenamesOnlyTarget() {
        val list = listOf(container("a", "Ubuntu"), container("b", "Debian"))
        val updated = ContainerManager.renameContainerIn(list, "a", "  My Server  ")
        assertEquals("My Server", updated.first { it.id == "a" }.name)
        assertEquals("Debian", updated.first { it.id == "b" }.name)
        val renamed = updated.first { it.id == "a" }
        assertEquals("ubuntuContainer", renamed.externalFolderName)
        assertEquals("/tmp/a/rootfs", renamed.rootDirPath)
    }

    @Test
    fun testRenameContainerIn_blankNameLeavesListUnchanged() {
        val list = listOf(container("a", "Ubuntu"))
        val updated = ContainerManager.renameContainerIn(list, "a", "   ")
        assertEquals("Ubuntu", updated.first().name)
    }

    @Test
    fun testRenameContainerIn_unknownIdLeavesListUnchanged() {
        val list = listOf(container("a", "Ubuntu"))
        val updated = ContainerManager.renameContainerIn(list, "missing", "New")
        assertFalse(updated.any { it.name == "New" })
        assertEquals("Ubuntu", updated.first().name)
    }
}
