package com.devwithzachary.completelinuxinstaller.engine

import android.annotation.SuppressLint
import android.system.Os
import android.system.OsConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.PosixFileAttributes
import java.nio.file.attribute.PosixFilePermission

/**
 * Symlink- and permission-preserving rootfs cloner.
 *
 * Uses `lstat` before any directory/file check so symlinks (including relative,
 * absolute, dangling, and PRoot `--link2symlink` links) are never dereferenced.
 */
object RootfsCloner {

    private val EPHEMERAL_ROOT_DIRS = setOf("proc", "sys", "dev", "tmp", "sdcard", "storage", "mnt")

    enum class EntryType {
        SYMLINK,
        DIRECTORY,
        REGULAR_FILE,
        SPECIAL
    }

    data class EntryStat(
        val type: EntryType,
        val mode: Int,
        val sizeBytes: Long
    )

    data class CloneResult(
        val filesCopied: Int,
        val symlinksCopied: Int,
        val bytesCopied: Long
    )

    internal interface PosixFsOps {
        fun lstat(file: File): EntryStat?
        fun readlink(file: File): String
        fun symlink(target: String, link: File)
        fun chmod(file: File, mode: Int)
    }

    private object AndroidOsPosixFsOps : PosixFsOps {
        override fun lstat(file: File): EntryStat? {
            return try {
                val st = Os.lstat(file.absolutePath)
                val type = when {
                    OsConstants.S_ISLNK(st.st_mode) -> EntryType.SYMLINK
                    OsConstants.S_ISDIR(st.st_mode) -> EntryType.DIRECTORY
                    OsConstants.S_ISREG(st.st_mode) -> EntryType.REGULAR_FILE
                    else -> EntryType.SPECIAL
                }
                EntryStat(type = type, mode = st.st_mode, sizeBytes = st.st_size)
            } catch (_: Throwable) {
                null
            }
        }

        override fun readlink(file: File): String = Os.readlink(file.absolutePath)

        override fun symlink(target: String, link: File) {
            Os.symlink(target, link.absolutePath)
        }

        override fun chmod(file: File, mode: Int) {
            try {
                Os.chmod(file.absolutePath, mode)
            } catch (_: Throwable) {
            }
        }
    }

    @SuppressLint("NewApi")
    private object JvmNioPosixFsOps : PosixFsOps {
        override fun lstat(file: File): EntryStat? {
            return try {
                val path = file.toPath()
                if (Files.isSymbolicLink(path)) {
                    EntryStat(type = EntryType.SYMLINK, mode = 0b111111111, sizeBytes = 0L)
                } else if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                    val mode = readPosixMode(path, defaultMode = 0b111101101)
                    EntryStat(type = EntryType.DIRECTORY, mode = mode, sizeBytes = 0L)
                } else if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                    val mode = readPosixMode(path, defaultMode = 0b110100100)
                    EntryStat(type = EntryType.REGULAR_FILE, mode = mode, sizeBytes = Files.size(path))
                } else if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
                    EntryStat(type = EntryType.SPECIAL, mode = 0, sizeBytes = 0L)
                } else {
                    null
                }
            } catch (_: Throwable) {
                null
            }
        }

        private fun readPosixMode(path: java.nio.file.Path, defaultMode: Int): Int {
            return try {
                val attrs = Files.readAttributes(path, PosixFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
                var mode = 0
                for (perm in attrs.permissions()) {
                    mode = mode or when (perm) {
                        PosixFilePermission.OWNER_READ -> 0x100
                        PosixFilePermission.OWNER_WRITE -> 0x080
                        PosixFilePermission.OWNER_EXECUTE -> 0x040
                        PosixFilePermission.GROUP_READ -> 0x020
                        PosixFilePermission.GROUP_WRITE -> 0x010
                        PosixFilePermission.GROUP_EXECUTE -> 0x008
                        PosixFilePermission.OTHERS_READ -> 0x004
                        PosixFilePermission.OTHERS_WRITE -> 0x002
                        PosixFilePermission.OTHERS_EXECUTE -> 0x001
                    }
                }
                mode
            } catch (_: Throwable) {
                defaultMode
            }
        }

        override fun readlink(file: File): String = Files.readSymbolicLink(file.toPath()).toString()

        override fun symlink(target: String, link: File) {
            Files.createSymbolicLink(link.toPath(), java.nio.file.Paths.get(target))
        }

        override fun chmod(file: File, mode: Int) {
            try {
                val perms = HashSet<PosixFilePermission>()
                if ((mode and 0x100) != 0) perms.add(PosixFilePermission.OWNER_READ)
                if ((mode and 0x080) != 0) perms.add(PosixFilePermission.OWNER_WRITE)
                if ((mode and 0x040) != 0) perms.add(PosixFilePermission.OWNER_EXECUTE)
                if ((mode and 0x020) != 0) perms.add(PosixFilePermission.GROUP_READ)
                if ((mode and 0x010) != 0) perms.add(PosixFilePermission.GROUP_WRITE)
                if ((mode and 0x008) != 0) perms.add(PosixFilePermission.GROUP_EXECUTE)
                if ((mode and 0x004) != 0) perms.add(PosixFilePermission.OTHERS_READ)
                if ((mode and 0x002) != 0) perms.add(PosixFilePermission.OTHERS_WRITE)
                if ((mode and 0x001) != 0) perms.add(PosixFilePermission.OTHERS_EXECUTE)
                Files.setPosixFilePermissions(file.toPath(), perms)
            } catch (_: Throwable) {
            }
        }
    }

    private val defaultFsOps: PosixFsOps by lazy {
        try {
            Os.lstat("/")
            AndroidOsPosixFsOps
        } catch (_: Throwable) {
            JvmNioPosixFsOps
        }
    }

    fun suggestCloneName(sourceName: String, existingNames: Collection<String>): String {
        val base = sourceName.trim().ifEmpty { "Container" }
        val normalizedExisting = existingNames.map { it.trim().lowercase() }.toSet()
        val firstCandidate = "$base Copy"
        if (firstCandidate.lowercase() !in normalizedExisting) {
            return firstCandidate
        }
        var index = 2
        while (true) {
            val candidate = "$base Copy $index"
            if (candidate.lowercase() !in normalizedExisting) {
                return candidate
            }
            index++
        }
    }

    suspend fun cloneRootfs(
        sourceDir: File,
        destDir: File,
        newContainerName: String,
        expectedTotalBytes: Long = 0L,
        onProgress: (suspend (String, Int) -> Unit)? = null
    ): CloneResult = withContext(Dispatchers.IO) {
        if (!sourceDir.exists() || !sourceDir.isDirectory) {
            throw IOException("Source container rootfs does not exist: ${sourceDir.absolutePath}")
        }

        if (destDir.exists()) {
            destDir.deleteRecursively()
        }
        if (!destDir.mkdirs() && !destDir.isDirectory) {
            throw IOException("Failed to create destination directory: ${destDir.absolutePath}")
        }

        val fsOps = defaultFsOps
        val copyBuffer = ByteArray(65536)
        var filesCopied = 0
        var symlinksCopied = 0
        var bytesCopied = 0L
        var lastProgressEmitMs = 0L

        suspend fun emitProgressIfNeeded(force: Boolean = false) {
            if (onProgress == null) return
            val now = System.currentTimeMillis()
            if (!force && now - lastProgressEmitMs < 150L) return
            lastProgressEmitMs = now
            val pct = if (expectedTotalBytes > 0L) {
                ((bytesCopied * 95L) / expectedTotalBytes).toInt().coerceIn(1, 95)
            } else {
                -1
            }
            val copiedMb = bytesCopied / (1024L * 1024L)
            onProgress("Cloning files ($filesCopied files, $copiedMb MB)...", pct)
        }

        suspend fun copyTree(src: File, dst: File, depth: Int) {
            val children = src.listFiles() ?: return
            for (child in children) {
                val stat = fsOps.lstat(child) ?: continue
                val dstChild = File(dst, child.name)

                if (depth == 0 && stat.type == EntryType.DIRECTORY && child.name in EPHEMERAL_ROOT_DIRS) {
                    dstChild.mkdirs()
                    val dirMode = if (child.name == "tmp") 0x1FF else 0x1ED
                    fsOps.chmod(dstChild, dirMode)
                    continue
                }

                when (stat.type) {
                    EntryType.SPECIAL -> Unit
                    EntryType.SYMLINK -> {
                        val target = fsOps.readlink(child)
                        if (dstChild.exists() || fsOps.lstat(dstChild) != null) {
                            dstChild.delete()
                        }
                        fsOps.symlink(target, dstChild)
                        symlinksCopied++
                    }
                    EntryType.DIRECTORY -> {
                        if (!dstChild.exists()) {
                            dstChild.mkdirs()
                        }
                        copyTree(child, dstChild, depth + 1)
                        val restoredMode = (stat.mode and 0x0FFF) or 0x1C0
                        fsOps.chmod(dstChild, restoredMode)
                    }
                    EntryType.REGULAR_FILE -> {
                        dstChild.parentFile?.let { if (!it.exists()) it.mkdirs() }
                        FileInputStream(child).use { input ->
                            FileOutputStream(dstChild).use { output ->
                                while (true) {
                                    val read = input.read(copyBuffer)
                                    if (read == -1) break
                                    output.write(copyBuffer, 0, read)
                                    bytesCopied += read
                                }
                            }
                        }
                        val restoredMode = (stat.mode and 0x0FFF) or 0x180
                        fsOps.chmod(dstChild, restoredMode)
                        filesCopied++
                        emitProgressIfNeeded()
                    }
                }
            }
        }

        copyTree(sourceDir, destDir, depth = 0)
        emitProgressIfNeeded(force = true)
        onProgress?.invoke("Updating cloned hostname...", 97)
        updateCloneHostname(destDir, newContainerName, fsOps)
        onProgress?.invoke("Container cloned successfully!", 100)

        CloneResult(
            filesCopied = filesCopied,
            symlinksCopied = symlinksCopied,
            bytesCopied = bytesCopied
        )
    }

    private fun updateCloneHostname(destDir: File, newContainerName: String, fsOps: PosixFsOps) {
        val etcDir = File(destDir, "etc").apply { if (!exists()) mkdirs() }
        val hostName = ContainerManager.formatContainerHostname(newContainerName)

        fun overwritePlainFile(file: File, content: String) {
            try {
                if (fsOps.lstat(file) != null) {
                    file.delete()
                }
                file.writeText(content)
            } catch (_: Exception) {
            }
        }

        overwritePlainFile(File(etcDir, "hostname"), "$hostName\n")
        overwritePlainFile(
            File(etcDir, "hosts"),
            "127.0.0.1   localhost localhost.localdomain $hostName\n" +
                "::1         localhost ip6-localhost ip6-loopback\n"
        )
        val profileD = File(etcDir, "profile.d").apply { if (!exists()) mkdirs() }
        overwritePlainFile(File(profileD, "00-hostname.sh"), "export HOSTNAME=\"$hostName\"\n")
    }
}
