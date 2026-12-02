package com.devwithzachary.completelinuxinstaller.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PRootEngineSupplementaryGroupsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun parseSupplementaryGids_extractsPositiveDistinctGids() {
        val procStatus = """
            Name:	sh
            Uid:	10266	10266	10266	10266
            Gid:	10266	10266	10266	10266
            Groups:	0 1004 3003 9997 20266 50266 3003
        """.trimIndent()

        val gids = PRootEngine.parseSupplementaryGids(procStatus)
        assertEquals(listOf(1004, 3003, 9997, 20266, 50266), gids)
    }

    @Test
    fun ensureAndroidSupplementaryGroups_appendsMissingGidsAndIsIdempotent() {
        val rootfs = tempFolder.newFolder("rootfs")
        val etcDir = File(rootfs, "etc").apply { mkdirs() }
        val etcGroup = File(etcDir, "group")
        // Deliberately omit trailing newline to test newline normalization.
        etcGroup.writeText("root:x:0:\nsudo:x:27:user\nuser:x:1000:")

        val added = PRootEngine.ensureAndroidSupplementaryGroups(
            rootfs,
            listOf(3003, 9997, 20266, 50266, 1000)
        )
        assertEquals(4, added)

        val content = etcGroup.readText()
        assertTrue(content.contains("user:x:1000:\naid_inet:x:3003:"))
        assertTrue(content.contains("aid_everybody:x:9997:"))
        assertTrue(content.contains("aid_20266:x:20266:"))
        assertTrue(content.contains("aid_50266:x:50266:"))
        assertFalse(content.contains("aid_1000"))

        val secondRunAdded = PRootEngine.ensureAndroidSupplementaryGroups(
            rootfs,
            listOf(3003, 9997, 20266, 50266)
        )
        assertEquals(0, secondRunAdded)
        assertEquals(content, etcGroup.readText())
    }

    @Test
    fun ensureAndroidSupplementaryGroups_noOpWhenEtcGroupMissing() {
        val rootfs = tempFolder.newFolder("empty_rootfs")
        val added = PRootEngine.ensureAndroidSupplementaryGroups(rootfs, listOf(3003, 9997))
        assertEquals(0, added)
    }
}
