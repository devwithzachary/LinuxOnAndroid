package com.devwithzachary.completelinuxinstaller.engine

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tukaani.xz.XZInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.GZIPInputStream

object RootfsArchiveExtractor {
    private const val TAG = "RootfsArchiveExtractor"

    private fun safeLogD(msg: String) {
        try { Log.d(TAG, msg) } catch (_: Throwable) {}
    }

    private fun safeLogW(msg: String, tr: Throwable? = null) {
        try {
            if (tr != null) Log.w(TAG, msg, tr) else Log.w(TAG, msg)
        } catch (_: Throwable) {}
    }

    enum class ArchiveFormat {
        GZIP,
        XZ,
        PLAIN_TAR,
        UNSUPPORTED
    }

    fun detectArchiveFormat(headerBytes: ByteArray, fileName: String = ""): ArchiveFormat {
        // 1. GZIP magic: 1F 8B
        if (headerBytes.size >= 2 &&
            (headerBytes[0].toInt() and 0xFF) == 0x1F &&
            (headerBytes[1].toInt() and 0xFF) == 0x8B
        ) {
            return ArchiveFormat.GZIP
        }

        // 2. XZ magic: FD 37 7A 58 5A 00
        if (headerBytes.size >= 6 &&
            (headerBytes[0].toInt() and 0xFF) == 0xFD &&
            headerBytes[1] == 0x37.toByte() &&
            headerBytes[2] == 0x7A.toByte() &&
            headerBytes[3] == 0x58.toByte() &&
            headerBytes[4] == 0x5A.toByte() &&
            headerBytes[5] == 0x00.toByte()
        ) {
            return ArchiveFormat.XZ
        }

        // 3. POSIX / GNU tar "ustar" signature at offset 257..261
        if (headerBytes.size >= 262 &&
            headerBytes[257] == 'u'.code.toByte() &&
            headerBytes[258] == 's'.code.toByte() &&
            headerBytes[259] == 't'.code.toByte() &&
            headerBytes[260] == 'a'.code.toByte() &&
            headerBytes[261] == 'r'.code.toByte()
        ) {
            return ArchiveFormat.PLAIN_TAR
        }

        // 4. Reject known non-tar formats (ZIP/APK/JAR, 7z, RAR, PNG, ELF)
        if (headerBytes.size >= 4) {
            val b0 = headerBytes[0].toInt() and 0xFF
            val b1 = headerBytes[1].toInt() and 0xFF
            val b2 = headerBytes[2].toInt() and 0xFF
            val b3 = headerBytes[3].toInt() and 0xFF
            val isZip = b0 == 0x50 && b1 == 0x4B && (b2 == 0x03 || b2 == 0x05 || b2 == 0x07)
            val is7z = b0 == 0x37 && b1 == 0x7A && b2 == 0xBC && b3 == 0xAF
            val isRar = b0 == 0x52 && b1 == 0x61 && b2 == 0x72 && b3 == 0x21
            val isPng = b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47
            val isElf = b0 == 0x7F && b1 == 0x45 && b2 == 0x4C && b3 == 0x46
            if (isZip || is7z || isRar || isPng || isElf) {
                return ArchiveFormat.UNSUPPORTED
            }
        }

        // 5. Fallback to filename extension when header is inconclusive (e.g., old V7 tar without ustar)
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> ArchiveFormat.XZ
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> ArchiveFormat.GZIP
            lower.endsWith(".tar") -> ArchiveFormat.PLAIN_TAR
            else -> ArchiveFormat.UNSUPPORTED
        }
    }

    fun detectArchiveFormat(file: File): ArchiveFormat {
        if (!file.exists() || !file.isFile) return ArchiveFormat.UNSUPPORTED
        val header = ByteArray(512)
        val read = try {
            FileInputStream(file).use { it.read(header) }
        } catch (_: Exception) {
            -1
        }
        val slice = if (read > 0) header.copyOf(read) else ByteArray(0)
        return detectArchiveFormat(slice, file.name)
    }

    suspend fun extractArchive(
        archiveFile: File,
        targetDir: File,
        onProgress: (suspend (String, Int) -> Unit)? = null
    ) {
        val format = detectArchiveFormat(archiveFile)
        if (format == ArchiveFormat.UNSUPPORTED) {
            throw IOException("Unsupported archive format. Please choose a .tar.gz, .tar.xz, or .tar Linux rootfs archive.")
        }
        extractArchiveInJava(archiveFile, targetDir, format = format, onProgress = onProgress)
        unwrapNestedRootfsIfNeeded(targetDir)
    }

    suspend fun extractTarGz(
        tarGzFile: File,
        targetDir: File,
        onProgress: (suspend (String, Int) -> Unit)? = null
    ) {
        extractArchive(tarGzFile, targetDir, onProgress)
    }

    private fun unwrapNestedRootfsIfNeeded(targetDir: File) {
        if (!targetDir.exists()) return
        val hasDirectRootfs = File(targetDir, "bin").exists() || File(targetDir, "usr").exists() || File(targetDir, "etc").exists()
        if (!hasDirectRootfs) {
            val children = targetDir.listFiles() ?: emptyArray()
            val singleDir = children.firstOrNull { it.isDirectory && (File(it, "bin").exists() || File(it, "usr").exists() || File(it, "etc").exists()) }
            if (singleDir != null) {
                safeLogD("Detected nested rootfs directory ${singleDir.name}, unwrapping into ${targetDir.absolutePath}...")
                val nestedItems = singleDir.listFiles() ?: emptyArray()
                for (item in nestedItems) {
                    val dest = File(targetDir, item.name)
                    if (dest.exists()) {
                        try { android.system.Os.remove(dest.absolutePath) } catch (_: Exception) { dest.delete() }
                    }
                    if (!item.renameTo(dest)) {
                        try {
                            item.copyRecursively(dest, overwrite = true)
                            item.deleteRecursively()
                        } catch (e: Exception) {
                            safeLogW("Failed copying nested item ${item.name}", e)
                        }
                    }
                }
                singleDir.deleteRecursively()
            }
        }
    }

    private suspend fun extractArchiveInJava(
        archiveFile: File,
        targetDir: File,
        format: ArchiveFormat,
        onProgress: (suspend (String, Int) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }

        val rawIn = BufferedInputStream(archiveFile.inputStream(), 65536)
        val tarIn: java.io.InputStream = when (format) {
            ArchiveFormat.XZ -> XZInputStream(rawIn)
            ArchiveFormat.GZIP -> GZIPInputStream(rawIn, 65536)
            ArchiveFormat.PLAIN_TAR -> rawIn
            ArchiveFormat.UNSUPPORTED -> throw IOException("Unsupported archive format")
        }

        val buffer = ByteArray(512)
        var longName: String? = null
        var longLink: String? = null
        var extractedFiles = 0
        var lastUpdate = System.currentTimeMillis()

        tarIn.use { stream ->
            while (true) {
                var bytesRead = 0
                while (bytesRead < 512) {
                    val r = stream.read(buffer, bytesRead, 512 - bytesRead)
                    if (r == -1) break
                    bytesRead += r
                }
                if (bytesRead < 512) break

                var isEmpty = true
                for (i in 0 until 512) {
                    if (buffer[i] != 0.toByte()) {
                        isEmpty = false
                        break
                    }
                }
                if (isEmpty) break

                val rawName = String(buffer, 0, 100, Charsets.US_ASCII).trimEnd('\u0000', ' ')
                val mode = parseOctal(buffer, 100, 8)
                val size = parseOctal(buffer, 124, 12)
                val typeFlag = buffer[156].toInt().toChar()
                val rawLink = String(buffer, 157, 100, Charsets.US_ASCII).trimEnd('\u0000', ' ')
                val prefix = String(buffer, 345, 155, Charsets.US_ASCII).trimEnd('\u0000', ' ')

                // Handle GNU Long Name
                if (typeFlag == 'L') {
                    val nameBytes = ByteArray(size.toInt())
                    readFully(stream, nameBytes)
                    longName = String(nameBytes, Charsets.UTF_8).trimEnd('\u0000', ' ', '\n', '\r')
                    val remainder = (512 - (size % 512)) % 512
                    if (remainder > 0) skipBytes(stream, remainder)
                    continue
                }

                // Handle GNU Long Link
                if (typeFlag == 'K') {
                    val linkBytes = ByteArray(size.toInt())
                    readFully(stream, linkBytes)
                    longLink = String(linkBytes, Charsets.UTF_8).trimEnd('\u0000', ' ', '\n', '\r')
                    val remainder = (512 - (size % 512)) % 512
                    if (remainder > 0) skipBytes(stream, remainder)
                    continue
                }

                // Handle PAX Extended Headers
                if (typeFlag == 'x' || typeFlag == 'g') {
                    val paxBytes = ByteArray(size.toInt())
                    readFully(stream, paxBytes)
                    val paxString = String(paxBytes, Charsets.UTF_8)
                    for (paxLine in paxString.lines()) {
                        val spaceIdx = paxLine.indexOf(' ')
                        if (spaceIdx != -1) {
                            val eqIdx = paxLine.indexOf('=', spaceIdx)
                            if (eqIdx != -1) {
                                val key = paxLine.substring(spaceIdx + 1, eqIdx)
                                val value = paxLine.substring(eqIdx + 1)
                                if (key == "path") longName = value
                                else if (key == "linkpath") longLink = value
                            }
                        }
                    }
                    val remainder = (512 - (size % 512)) % 512
                    if (remainder > 0) skipBytes(stream, remainder)
                    continue
                }

                var entryName = longName ?: if (prefix.isNotEmpty()) "$prefix/$rawName" else rawName
                val finalLink = longLink ?: rawLink
                longName = null
                longLink = null

                if (entryName.isEmpty() || entryName == "." || entryName == "./") {
                    val remainder = (512 - (size % 512)) % 512
                    skipBytes(stream, size + remainder)
                    continue
                }

                if (entryName.startsWith("./")) {
                    entryName = entryName.substring(2)
                } else if (entryName.startsWith("/")) {
                    entryName = entryName.substring(1)
                }

                val destFile = File(targetDir, entryName)

                try {
                    when (typeFlag) {
                        '5' -> {
                            destFile.mkdirs()
                            val remainder = (512 - (size % 512)) % 512
                            if (remainder > 0) skipBytes(stream, remainder)
                        }

                        '0', '\u0000' -> {
                            destFile.parentFile?.mkdirs()
                            try {
                                android.system.Os.remove(destFile.absolutePath)
                            } catch (_: Exception) {
                                destFile.delete()
                            }
                            FileOutputStream(destFile).use { out ->
                                copyBytes(stream, out, size)
                            }
                            val isExec = (mode and 0x49L) != 0L || entryName.contains("bin/") || entryName.endsWith(".sh")
                            if (isExec) {
                                destFile.setExecutable(true, false)
                            }
                            val remainder = (512 - (size % 512)) % 512
                            if (remainder > 0) skipBytes(stream, remainder)
                        }

                        '1' -> {
                            // Hard Link
                            destFile.parentFile?.mkdirs()
                            val sourceFile = File(targetDir, finalLink.removePrefix("/"))
                            if (sourceFile.exists()) {
                                try {
                                    android.system.Os.remove(destFile.absolutePath)
                                } catch (_: Exception) {
                                    destFile.delete()
                                }
                                var linked = false
                                try {
                                    android.system.Os.link(sourceFile.absolutePath, destFile.absolutePath)
                                    linked = true
                                } catch (_: Exception) {
                                    // Hard links fail on Android due to SELinux restrictions.
                                    // Create a relative symlink first to avoid duplicating large multicall binaries (e.g. uutils/rust-coreutils)
                                    try {
                                        val parent = destFile.parentFile ?: targetDir
                                        val relPath = sourceFile.relativeTo(parent).path
                                        android.system.Os.symlink(relPath, destFile.absolutePath)
                                        linked = true
                                    } catch (_: Exception) {
                                        try {
                                            sourceFile.copyTo(destFile, overwrite = true)
                                        } catch (_: Exception) {}
                                    }
                                }
                                val isExec = (mode and 0x49L) != 0L || entryName.contains("bin/") || entryName.endsWith(".sh") || sourceFile.canExecute()
                                if (isExec) {
                                    destFile.setExecutable(true, false)
                                }
                                destFile.setReadable(true, false)
                            }
                            val remainder = (512 - (size % 512)) % 512
                            if (remainder > 0) skipBytes(stream, remainder)
                        }

                        '2' -> {
                            // Symbolic Link
                            destFile.parentFile?.mkdirs()
                            if (finalLink.isNotEmpty()) {
                                val isTopLevel = (destFile.parentFile?.absolutePath == targetDir.absolutePath)
                                val isAbsoluteRootfsPath =
                                    finalLink.startsWith("usr/") || finalLink.startsWith("etc/") || finalLink.startsWith("var/") || finalLink.startsWith("opt/")
                                val linkTarget = if (!isTopLevel && isAbsoluteRootfsPath) {
                                    "/$finalLink"
                                } else {
                                    finalLink
                                }
                                try {
                                    try {
                                        android.system.Os.remove(destFile.absolutePath)
                                    } catch (_: Exception) {
                                        destFile.delete()
                                    }
                                    android.system.Os.symlink(linkTarget, destFile.absolutePath)
                                } catch (e: Exception) {
                                    safeLogW("Symlink creation failed for ${destFile.name} -> $linkTarget: ${e.message}")
                                }
                            }
                            val remainder = (512 - (size % 512)) % 512
                            if (remainder > 0) skipBytes(stream, remainder)
                        }

                        else -> {
                            val remainder = (512 - (size % 512)) % 512
                            skipBytes(stream, size + remainder)
                        }
                    }
                } catch (e: Exception) {
                    safeLogW("Error extracting entry $entryName: ${e.message}")
                    val remainder = (512 - (size % 512)) % 512
                    skipBytes(stream, size + remainder)
                }

                extractedFiles++
                val now = System.currentTimeMillis()
                if (onProgress != null && (now - lastUpdate > 250 || extractedFiles % 500 == 0)) {
                    lastUpdate = now
                    val fName = entryName.substringAfterLast('/')
                    val percent = 50 + ((extractedFiles * 35) / 50000).coerceIn(0, 35)
                    onProgress("Extracting: $fName ($extractedFiles files)", percent)
                }
            }
        }
        safeLogD("Java archive extraction completed: $extractedFiles total files extracted to ${targetDir.absolutePath}")
    }

    private fun parseOctal(buffer: ByteArray, offset: Int, length: Int): Long {
        var result = 0L
        val end = offset + length
        for (i in offset until end) {
            val b = buffer[i].toInt() and 0xFF
            if (b == 0 || b == ' '.code) continue
            if (b in '0'.code..'7'.code) {
                result = (result shl 3) + (b - '0'.code)
            }
        }
        return result
    }

    private fun readFully(input: java.io.InputStream, buffer: ByteArray) {
        var read = 0
        while (read < buffer.size) {
            val r = input.read(buffer, read, buffer.size - read)
            if (r == -1) break
            read += r
        }
    }

    private fun copyBytes(input: java.io.InputStream, output: FileOutputStream, count: Long) {
        var remaining = count
        val buf = ByteArray(65536)
        while (remaining > 0) {
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val r = input.read(buf, 0, toRead)
            if (r == -1) break
            output.write(buf, 0, r)
            remaining -= r
        }
    }

    private fun skipBytes(input: java.io.InputStream, count: Long) {
        var remaining = count
        val buf = ByteArray(65536)
        while (remaining > 0) {
            val toRead = minOf(buf.size.toLong(), remaining).toInt()
            val r = input.read(buf, 0, toRead)
            if (r == -1) break
            remaining -= r
        }
    }
}
