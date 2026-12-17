package com.devwithzachary.completelinuxinstaller.engine

import com.devwithzachary.completelinuxinstaller.model.PackageManagerType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.Paths

class DiskSpaceAnalyzerTest {

    @Test
    fun formatBytesFormatsAllUnits() {
        assertEquals("0 B", DiskSpaceAnalyzer.formatBytes(0))
        assertEquals("512 B", DiskSpaceAnalyzer.formatBytes(512))
        assertEquals("2.0 KB", DiskSpaceAnalyzer.formatBytes(2048))
        assertEquals("1.5 MB", DiskSpaceAnalyzer.formatBytes(1572864))
        assertEquals("2.00 GB", DiskSpaceAnalyzer.formatBytes(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun analyzeAndCleanCachesRespectsSymlinksLockFilesLogDirsAndUserData() = runBlocking {
        val tempRoot = Files.createTempDirectory("disk_analyzer_test").toFile()
        try {
            // System file + symlinked /bin -> usr/bin (must NOT be double-counted)
            File(tempRoot, "usr/bin").mkdirs()
            File(tempRoot, "usr/bin/app").writeBytes(ByteArray(1000))
            Files.createSymbolicLink(File(tempRoot, "bin").toPath(), Paths.get("usr/bin"))

            // APT caches + lock file
            File(tempRoot, "var/cache/apt/archives/partial").mkdirs()
            File(tempRoot, "var/cache/apt/archives/pkg1.deb").writeBytes(ByteArray(400))
            File(tempRoot, "var/cache/apt/archives/partial/tmp.deb").writeBytes(ByteArray(100))
            File(tempRoot, "var/cache/apt/archives/lock").writeBytes(ByteArray(0))
            File(tempRoot, "var/cache/apt/pkgcache.bin").writeBytes(ByteArray(50))

            // User & root caches + real user data
            File(tempRoot, "root/.cache/pip").mkdirs()
            File(tempRoot, "root/.cache/pip/wheel.whl").writeBytes(ByteArray(200))
            File(tempRoot, "home/user/.cache/npm").mkdirs()
            File(tempRoot, "home/user/.cache/npm/cache.tgz").writeBytes(ByteArray(150))
            File(tempRoot, "home/user/notes.txt").writeBytes(ByteArray(300))

            // Logs & tmp
            File(tempRoot, "var/log/nginx").mkdirs()
            File(tempRoot, "var/log/nginx/access.log").writeBytes(ByteArray(120))
            File(tempRoot, "var/tmp").mkdirs()
            File(tempRoot, "var/tmp/junk.tmp").writeBytes(ByteArray(80))

            val report = DiskSpaceAnalyzer.analyze(tempRoot, PackageManagerType.APT)

            // Total must be exact sum without double counting /bin -> usr/bin:
            // 1000 + 400 + 100 + 50 + 200 + 150 + 300 + 120 + 80 = 2400
            assertEquals(2400L, report.totalBytes)
            assertEquals(1100L, report.totalReclaimableBytes)

            val aptTarget = report.cacheTargets.first { it.id == "apt_cache" }
            assertEquals(550L, aptTarget.bytes)
            val userCacheTarget = report.cacheTargets.first { it.id == "user_caches" }
            assertEquals(350L, userCacheTarget.bytes)
            val logsTarget = report.cacheTargets.first { it.id == "logs_and_tmp" }
            assertEquals(200L, logsTarget.bytes)

            // Clean all three targets
            val cleanup = DiskSpaceAnalyzer.cleanCaches(
                rootfsDir = tempRoot,
                packageManager = PackageManagerType.APT,
                targetIds = setOf("apt_cache", "user_caches", "logs_and_tmp")
            )

            assertEquals(1100L, cleanup.bytesReclaimed)
            assertTrue(cleanup.filesRemoved >= 6)
            assertEquals(0L, cleanup.updatedReport.totalReclaimableBytes)
            assertEquals(1300L, cleanup.updatedReport.totalBytes)

            // Critical invariants preserved
            assertTrue(File(tempRoot, "var/cache/apt/archives/lock").exists())
            assertTrue(File(tempRoot, "var/cache/apt/archives/partial").isDirectory)
            assertTrue(File(tempRoot, "var/log/nginx").isDirectory)
            assertFalse(File(tempRoot, "var/log/nginx/access.log").exists())
            assertTrue(File(tempRoot, "home/user/notes.txt").exists())
            assertEquals(300L, File(tempRoot, "home/user/notes.txt").length())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun analyzeIncludesPacmanTargetForPacmanContainers() = runBlocking {
        val tempRoot = Files.createTempDirectory("disk_analyzer_pacman_test").toFile()
        try {
            File(tempRoot, "var/cache/pacman/pkg").mkdirs()
            File(tempRoot, "var/cache/pacman/pkg/nano.pkg.tar.zst").writeBytes(ByteArray(500))

            val report = DiskSpaceAnalyzer.analyze(tempRoot, PackageManagerType.PACMAN)
            val pacmanTarget = report.cacheTargets.first { it.id == "pacman_cache" }
            assertEquals(500L, pacmanTarget.bytes)
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}
