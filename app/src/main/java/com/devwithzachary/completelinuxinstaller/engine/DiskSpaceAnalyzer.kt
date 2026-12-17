package com.devwithzachary.completelinuxinstaller.engine

import android.annotation.SuppressLint
import android.system.Os
import android.system.OsConstants
import com.devwithzachary.completelinuxinstaller.model.PackageManagerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.util.Locale

data class DiskCategoryBreakdown(
    val id: String,
    val label: String,
    val pathsSummary: String,
    val bytes: Long
)

data class CacheCleanupTarget(
    val id: String,
    val title: String,
    val subtitle: String,
    val bytes: Long,
    val defaultSelected: Boolean = true
)

data class DiskSpaceReport(
    val totalBytes: Long,
    val categories: List<DiskCategoryBreakdown>,
    val cacheTargets: List<CacheCleanupTarget>
) {
    val totalReclaimableBytes: Long get() = cacheTargets.sumOf { it.bytes }
}

data class CacheCleanupResult(
    val bytesReclaimed: Long,
    val filesRemoved: Int,
    val updatedReport: DiskSpaceReport
)

/**
 * Symlink-safe container storage analyzer and package/user cache cleaner.
 */
object DiskSpaceAnalyzer {

    private val VIRTUAL_ROOT_DIRS = setOf("proc", "sys", "dev", "sdcard", "storage", "mnt")
    private val SYSTEM_ROOT_DIRS = setOf("usr", "lib", "lib64", "bin", "sbin")
    private val HOME_ROOT_DIRS = setOf("home", "root")

    private val useAndroidOs: Boolean by lazy {
        try {
            Os.lstat("/")
            true
        } catch (_: Throwable) {
            false
        }
    }

    @SuppressLint("NewApi")
    private fun isSymlink(file: File): Boolean {
        return if (useAndroidOs) {
            try {
                OsConstants.S_ISLNK(Os.lstat(file.absolutePath).st_mode)
            } catch (_: Throwable) {
                false
            }
        } else {
            try {
                Files.isSymbolicLink(file.toPath())
            } catch (_: Throwable) {
                false
            }
        }
    }

    private fun isRegularFileNoFollow(file: File): Boolean {
        if (isSymlink(file)) return false
        return if (useAndroidOs) {
            try {
                OsConstants.S_ISREG(Os.lstat(file.absolutePath).st_mode)
            } catch (_: Throwable) {
                false
            }
        } else {
            file.isFile
        }
    }

    private fun isDirectoryNoFollow(file: File): Boolean {
        if (isSymlink(file)) return false
        return if (useAndroidOs) {
            try {
                OsConstants.S_ISDIR(Os.lstat(file.absolutePath).st_mode)
            } catch (_: Throwable) {
                false
            }
        } else {
            file.isDirectory
        }
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
            safe >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            safe >= 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            else -> "$safe B"
        }
    }

    suspend fun analyze(
        rootfsDir: File,
        packageManager: PackageManagerType
    ): DiskSpaceReport = withContext(Dispatchers.IO) {
        if (!rootfsDir.exists() || !rootfsDir.isDirectory) {
            return@withContext DiskSpaceReport(0L, emptyList(), emptyList())
        }

        // Measure cache targets
        val aptBytes = measureAptCache(rootfsDir)
        val pacmanBytes = measureDirectoryContents(File(rootfsDir, "var/cache/pacman/pkg"))
        val dnfBytes = measureDirectoryContents(File(rootfsDir, "var/cache/dnf")) +
            measureDirectoryContents(File(rootfsDir, "var/cache/libdnf5")) +
            measureDirectoryContents(File(rootfsDir, "var/cache/yum"))
        val xbpsBytes = measureDirectoryContents(File(rootfsDir, "var/cache/xbps"))
        val apkBytes = measureDirectoryContents(File(rootfsDir, "var/cache/apk")) +
            measureDirectoryContents(File(rootfsDir, "etc/apk/cache"))
        val userCacheBytes = measureUserCaches(rootfsDir)
        val logsAndTmpBytes = measureFilesRecursively(File(rootfsDir, "var/log")) +
            measureDirectoryContents(File(rootfsDir, "var/tmp"))

        val targets = mutableListOf<CacheCleanupTarget>()
        if (packageManager == PackageManagerType.APT || aptBytes > 0L) {
            targets.add(
                CacheCleanupTarget(
                    id = "apt_cache",
                    title = "APT Package Cache",
                    subtitle = "/var/cache/apt/archives (*.deb & index caches)",
                    bytes = aptBytes,
                    defaultSelected = aptBytes > 0L
                )
            )
        }
        if (packageManager == PackageManagerType.PACMAN || pacmanBytes > 0L) {
            targets.add(
                CacheCleanupTarget(
                    id = "pacman_cache",
                    title = "Pacman Package Cache",
                    subtitle = "/var/cache/pacman/pkg",
                    bytes = pacmanBytes,
                    defaultSelected = pacmanBytes > 0L
                )
            )
        }
        if (packageManager == PackageManagerType.DNF || dnfBytes > 0L) {
            targets.add(
                CacheCleanupTarget(
                    id = "dnf_cache",
                    title = "DNF / YUM Cache",
                    subtitle = "/var/cache/dnf & /var/cache/libdnf5",
                    bytes = dnfBytes,
                    defaultSelected = dnfBytes > 0L
                )
            )
        }
        if (packageManager == PackageManagerType.XBPS || xbpsBytes > 0L) {
            targets.add(
                CacheCleanupTarget(
                    id = "xbps_cache",
                    title = "XBPS Package Cache",
                    subtitle = "/var/cache/xbps",
                    bytes = xbpsBytes,
                    defaultSelected = xbpsBytes > 0L
                )
            )
        }
        if (packageManager == PackageManagerType.APK || apkBytes > 0L) {
            targets.add(
                CacheCleanupTarget(
                    id = "apk_cache",
                    title = "APK Package Cache",
                    subtitle = "/var/cache/apk & /etc/apk/cache",
                    bytes = apkBytes,
                    defaultSelected = apkBytes > 0L
                )
            )
        }

        targets.add(
            CacheCleanupTarget(
                id = "user_caches",
                title = "User & App Caches",
                subtitle = "~/.cache (pip, npm, cargo, mesa, thumbnails)",
                bytes = userCacheBytes,
                defaultSelected = userCacheBytes > 0L
            )
        )
        targets.add(
            CacheCleanupTarget(
                id = "logs_and_tmp",
                title = "System Logs & Temp Files",
                subtitle = "/var/log/* & /var/tmp/*",
                bytes = logsAndTmpBytes,
                defaultSelected = logsAndTmpBytes > 0L
            )
        )

        // Compute top-level breakdown without double-counting symlinks or caches
        var systemBytes = 0L
        var homeRawBytes = 0L
        var varRawBytes = 0L
        var optBytes = 0L
        var otherBytes = 0L

        val topChildren = rootfsDir.listFiles() ?: emptyArray()
        for (child in topChildren) {
            if (isSymlink(child)) continue
            val name = child.name
            if (name in VIRTUAL_ROOT_DIRS) continue

            val size = measureNodeNoFollow(child)
            when {
                name in SYSTEM_ROOT_DIRS -> systemBytes += size
                name in HOME_ROOT_DIRS -> homeRawBytes += size
                name == "var" -> varRawBytes += size
                name == "opt" -> optBytes += size
                else -> otherBytes += size
            }
        }

        val varCacheAndLogsBytes = aptBytes + pacmanBytes + dnfBytes + xbpsBytes + logsAndTmpBytes
        val apkVarBytes = measureDirectoryContents(File(rootfsDir, "var/cache/apk"))
        val totalVarCacheDeduct = varCacheAndLogsBytes + apkVarBytes
        val apkEtcBytes = (apkBytes - apkVarBytes).coerceAtLeast(0L)

        val homeNetBytes = (homeRawBytes - userCacheBytes).coerceAtLeast(0L)
        val varNetBytes = (varRawBytes - totalVarCacheDeduct).coerceAtLeast(0L)
        val otherNetBytes = (otherBytes - apkEtcBytes).coerceAtLeast(0L)
        val totalCachesBytes = aptBytes + pacmanBytes + dnfBytes + xbpsBytes + apkBytes + userCacheBytes + logsAndTmpBytes

        val totalBytes = systemBytes + homeNetBytes + totalCachesBytes + varNetBytes + optBytes + otherNetBytes

        val categories = listOf(
            DiskCategoryBreakdown("system", "System & Packages", "/usr, /lib, /bin, /sbin", systemBytes),
            DiskCategoryBreakdown("home", "User Data & Home", "/home, /root", homeNetBytes),
            DiskCategoryBreakdown("caches", "Reclaimable Caches & Logs", "/var/cache, ~/.cache, /var/log", totalCachesBytes),
            DiskCategoryBreakdown("var_data", "Package Databases & State", "/var/lib, /var/spool", varNetBytes),
            DiskCategoryBreakdown("opt", "Optional Software", "/opt", optBytes),
            DiskCategoryBreakdown("other", "Config & Other", "/etc, /.l2s", otherNetBytes)
        ).filter { it.bytes > 0L }.sortedByDescending { it.bytes }

        DiskSpaceReport(
            totalBytes = totalBytes,
            categories = categories,
            cacheTargets = targets
        )
    }

    suspend fun cleanCaches(
        rootfsDir: File,
        packageManager: PackageManagerType,
        targetIds: Set<String>
    ): CacheCleanupResult = withContext(Dispatchers.IO) {
        var bytesReclaimed = 0L
        var filesRemoved = 0

        fun record(pair: Pair<Long, Int>) {
            bytesReclaimed += pair.first
            filesRemoved += pair.second
        }

        if ("apt_cache" in targetIds) {
            record(cleanAptCache(rootfsDir))
        }
        if ("pacman_cache" in targetIds) {
            record(cleanDirectoryContents(File(rootfsDir, "var/cache/pacman/pkg")))
        }
        if ("dnf_cache" in targetIds) {
            record(cleanDirectoryContents(File(rootfsDir, "var/cache/dnf")))
            record(cleanDirectoryContents(File(rootfsDir, "var/cache/libdnf5")))
            record(cleanDirectoryContents(File(rootfsDir, "var/cache/yum")))
        }
        if ("xbps_cache" in targetIds) {
            record(cleanDirectoryContents(File(rootfsDir, "var/cache/xbps")))
        }
        if ("apk_cache" in targetIds) {
            record(cleanDirectoryContents(File(rootfsDir, "var/cache/apk")))
            record(cleanDirectoryContents(File(rootfsDir, "etc/apk/cache")))
        }
        if ("user_caches" in targetIds) {
            record(cleanDirectoryContents(File(rootfsDir, "root/.cache")))
            val homeDir = File(rootfsDir, "home")
            if (isDirectoryNoFollow(homeDir)) {
                homeDir.listFiles()?.forEach { userDir ->
                    if (isDirectoryNoFollow(userDir)) {
                        record(cleanDirectoryContents(File(userDir, ".cache")))
                    }
                }
            }
        }
        if ("logs_and_tmp" in targetIds) {
            record(cleanFilesKeepingDirs(File(rootfsDir, "var/log")))
            record(cleanDirectoryContents(File(rootfsDir, "var/tmp")))
        }

        val updated = analyze(rootfsDir, packageManager)
        CacheCleanupResult(
            bytesReclaimed = bytesReclaimed,
            filesRemoved = filesRemoved,
            updatedReport = updated
        )
    }

    private fun measureAptCache(rootfsDir: File): Long {
        var total = 0L
        val aptDir = File(rootfsDir, "var/cache/apt")
        if (!isDirectoryNoFollow(aptDir)) return 0L

        aptDir.listFiles()?.forEach { entry ->
            if (!isSymlink(entry) && isRegularFileNoFollow(entry) && entry.name.endsWith(".bin")) {
                total += entry.length()
            }
        }

        val archivesDir = File(aptDir, "archives")
        if (isDirectoryNoFollow(archivesDir)) {
            archivesDir.listFiles()?.forEach { entry ->
                if (isSymlink(entry)) return@forEach
                if (entry.name == "lock") return@forEach
                total += measureNodeNoFollow(entry)
            }
        }
        return total
    }

    private fun cleanAptCache(rootfsDir: File): Pair<Long, Int> {
        var bytes = 0L
        var count = 0
        val aptDir = File(rootfsDir, "var/cache/apt")
        if (!isDirectoryNoFollow(aptDir)) return 0L to 0

        aptDir.listFiles()?.forEach { entry ->
            if (!isSymlink(entry) && isRegularFileNoFollow(entry) && entry.name.endsWith(".bin")) {
                val len = entry.length()
                if (entry.delete()) {
                    bytes += len
                    count++
                }
            }
        }

        val archivesDir = File(aptDir, "archives")
        if (isDirectoryNoFollow(archivesDir)) {
            archivesDir.listFiles()?.forEach { entry ->
                if (entry.name == "lock") return@forEach
                if (entry.name == "partial" && isDirectoryNoFollow(entry)) {
                    val (b, c) = cleanDirectoryContents(entry)
                    bytes += b
                    count += c
                } else {
                    val (b, c) = deleteNodeNoFollow(entry)
                    bytes += b
                    count += c
                }
            }
        }
        return bytes to count
    }

    private fun measureUserCaches(rootfsDir: File): Long {
        var total = measureDirectoryContents(File(rootfsDir, "root/.cache"))
        val homeDir = File(rootfsDir, "home")
        if (isDirectoryNoFollow(homeDir)) {
            homeDir.listFiles()?.forEach { userDir ->
                if (isDirectoryNoFollow(userDir)) {
                    total += measureDirectoryContents(File(userDir, ".cache"))
                }
            }
        }
        return total
    }

    private fun measureDirectoryContents(dir: File): Long {
        if (!isDirectoryNoFollow(dir)) return 0L
        var total = 0L
        dir.listFiles()?.forEach { child ->
            total += measureNodeNoFollow(child)
        }
        return total
    }

    private fun measureFilesRecursively(dir: File): Long {
        if (!isDirectoryNoFollow(dir)) return 0L
        var total = 0L
        dir.listFiles()?.forEach { child ->
            if (isSymlink(child)) return@forEach
            if (isDirectoryNoFollow(child)) {
                total += measureFilesRecursively(child)
            } else if (isRegularFileNoFollow(child)) {
                total += child.length()
            }
        }
        return total
    }

    private fun measureNodeNoFollow(file: File): Long {
        if (isSymlink(file)) return 0L
        if (isRegularFileNoFollow(file)) return file.length()
        if (isDirectoryNoFollow(file)) {
            var total = 0L
            file.listFiles()?.forEach { child ->
                total += measureNodeNoFollow(child)
            }
            return total
        }
        return 0L
    }

    private fun cleanDirectoryContents(dir: File): Pair<Long, Int> {
        if (!isDirectoryNoFollow(dir)) return 0L to 0
        var bytes = 0L
        var count = 0
        dir.listFiles()?.forEach { child ->
            val (b, c) = deleteNodeNoFollow(child)
            bytes += b
            count += c
        }
        return bytes to count
    }

    private fun cleanFilesKeepingDirs(dir: File): Pair<Long, Int> {
        if (!isDirectoryNoFollow(dir)) return 0L to 0
        var bytes = 0L
        var count = 0
        dir.listFiles()?.forEach { child ->
            if (isSymlink(child)) return@forEach
            if (isDirectoryNoFollow(child)) {
                val (b, c) = cleanFilesKeepingDirs(child)
                bytes += b
                count += c
            } else if (isRegularFileNoFollow(child)) {
                val len = child.length()
                if (child.delete()) {
                    bytes += len
                    count++
                }
            }
        }
        return bytes to count
    }

    private fun deleteNodeNoFollow(node: File): Pair<Long, Int> {
        if (isSymlink(node)) {
            return if (node.delete()) 0L to 1 else 0L to 0
        }
        if (isDirectoryNoFollow(node)) {
            var bytes = 0L
            var count = 0
            node.listFiles()?.forEach { child ->
                val (b, c) = deleteNodeNoFollow(child)
                bytes += b
                count += c
            }
            node.delete()
            return bytes to count
        }
        if (isRegularFileNoFollow(node)) {
            val len = node.length()
            return if (node.delete()) len to 1 else 0L to 0
        }
        return 0L to 0
    }
}
