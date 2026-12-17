package com.devwithzachary.completelinuxinstaller.engine

import com.devwithzachary.completelinuxinstaller.engine.RootfsArchiveExtractor.ArchiveFormat
import com.devwithzachary.completelinuxinstaller.model.PackageManagerType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.tukaani.xz.LZMA2Options
import org.tukaani.xz.XZOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.GZIPOutputStream

class CustomRootfsImportTest {

    @Test
    fun detectArchiveFormatIdentifiesMagicBytesAndRejectsNonTar() {
        assertEquals(
            ArchiveFormat.GZIP,
            RootfsArchiveExtractor.detectArchiveFormat(byteArrayOf(0x1F, 0x8B.toByte(), 0x08, 0x00), "archive.bin")
        )
        assertEquals(
            ArchiveFormat.XZ,
            RootfsArchiveExtractor.detectArchiveFormat(
                byteArrayOf(0xFD.toByte(), 0x37, 0x7A, 0x58, 0x5A, 0x00),
                "archive.bin"
            )
        )

        val tarHeader = ByteArray(512)
        "ustar".toByteArray(Charsets.US_ASCII).copyInto(tarHeader, destinationOffset = 257)
        assertEquals(ArchiveFormat.PLAIN_TAR, RootfsArchiveExtractor.detectArchiveFormat(tarHeader, "rootfs.bin"))

        // Reject ZIP / APK / PNG / ELF even if renamed to .tar.gz
        assertEquals(
            ArchiveFormat.UNSUPPORTED,
            RootfsArchiveExtractor.detectArchiveFormat(byteArrayOf(0x50, 0x4B, 0x03, 0x04), "fake.tar.gz")
        )
        assertEquals(
            ArchiveFormat.UNSUPPORTED,
            RootfsArchiveExtractor.detectArchiveFormat(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47), "image.tar")
        )
        assertEquals(
            ArchiveFormat.UNSUPPORTED,
            RootfsArchiveExtractor.detectArchiveFormat(byteArrayOf(0x7F, 0x45, 0x4C, 0x46), "bin.tar.xz")
        )

        // Extension fallback when header is empty/inconclusive
        assertEquals(ArchiveFormat.GZIP, RootfsArchiveExtractor.detectArchiveFormat(ByteArray(0), "my-rootfs.tar.gz"))
        assertEquals(ArchiveFormat.XZ, RootfsArchiveExtractor.detectArchiveFormat(ByteArray(0), "my-rootfs.txz"))
        assertEquals(ArchiveFormat.PLAIN_TAR, RootfsArchiveExtractor.detectArchiveFormat(ByteArray(0), "my-rootfs.tar"))
        assertEquals(ArchiveFormat.UNSUPPORTED, RootfsArchiveExtractor.detectArchiveFormat(ByteArray(0), "notes.txt"))
    }

    @Test
    fun extractArchiveSupportsTarGzTarXzAndPlainTar() = runBlocking {
        val tempRoot = Files.createTempDirectory("custom_rootfs_extract_test").toFile()
        try {
            val tarBytes = buildSimpleTar(
                listOf(
                    "bin/sh" to "#!/bin/sh\necho ok\n",
                    "etc/os-release" to "ID=alpine\nPRETTY_NAME=\"Alpine Linux 3.21\"\n"
                )
            )

            // 1. Plain .tar
            val tarFile = File(tempRoot, "plain.tar")
            tarFile.writeBytes(tarBytes)
            val tarDest = File(tempRoot, "out_tar")
            RootfsArchiveExtractor.extractArchive(tarFile, tarDest)
            assertTrue(File(tarDest, "bin/sh").exists())
            assertTrue(File(tarDest, "etc/os-release").exists())

            // 2. .tar.gz
            val gzFile = File(tempRoot, "rootfs.tar.gz")
            GZIPOutputStream(FileOutputStream(gzFile)).use { it.write(tarBytes) }
            val gzDest = File(tempRoot, "out_gz")
            RootfsArchiveExtractor.extractArchive(gzFile, gzDest)
            assertTrue(File(gzDest, "bin/sh").exists())

            // 3. .tar.xz
            val xzFile = File(tempRoot, "rootfs.tar.xz")
            XZOutputStream(FileOutputStream(xzFile), LZMA2Options(1)).use { it.write(tarBytes) }
            val xzDest = File(tempRoot, "out_xz")
            RootfsArchiveExtractor.extractArchive(xzFile, xzDest)
            assertTrue(File(xzDest, "bin/sh").exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun detectorIdentifiesOsPackageManagerAndShell() {
        val tempRoot = Files.createTempDirectory("custom_rootfs_detect_test").toFile()
        try {
            // Alpine with ash
            val alpineDir = File(tempRoot, "alpine").apply { mkdirs() }
            File(alpineDir, "etc").mkdirs()
            File(alpineDir, "bin").mkdirs()
            File(alpineDir, "etc/os-release").writeText("ID=alpine\nPRETTY_NAME=\"Alpine Linux v3.21\"\n")
            File(alpineDir, "bin/ash").writeText("#!/bin/sh")
            val alpineInfo = CustomRootfsDetector.detect(alpineDir)
            assertEquals("alpine_3_24", alpineInfo.distroId)
            assertEquals("Alpine Linux v3.21", alpineInfo.distroName)
            assertEquals(PackageManagerType.APK, alpineInfo.packageManager)
            assertEquals("/bin/ash", alpineInfo.defaultShell)

            // Arch derivative via ID_LIKE with bash
            val archDir = File(tempRoot, "arch").apply { mkdirs() }
            File(archDir, "etc").mkdirs()
            File(archDir, "bin").mkdirs()
            File(archDir, "etc/os-release").writeText("ID=endeavouros\nID_LIKE=arch\nPRETTY_NAME=\"EndeavourOS ARM\"\n")
            File(archDir, "bin/bash").writeText("#!/bin/sh")
            val archInfo = CustomRootfsDetector.detect(archDir)
            assertEquals("arch_arm", archInfo.distroId)
            assertEquals("EndeavourOS ARM", archInfo.distroName)
            assertEquals(PackageManagerType.PACMAN, archInfo.packageManager)
            assertEquals("/bin/bash", archInfo.defaultShell)

            // Binary-only fallback (no /etc/os-release, only usr/bin/dnf and bin/sh)
            val fedoraDir = File(tempRoot, "fedora").apply { mkdirs() }
            File(fedoraDir, "usr/bin").mkdirs()
            File(fedoraDir, "bin").mkdirs()
            File(fedoraDir, "usr/bin/dnf").writeText("#!/bin/sh")
            File(fedoraDir, "bin/sh").writeText("#!/bin/sh")
            val fedoraInfo = CustomRootfsDetector.detect(fedoraDir)
            assertEquals("fedora_45", fedoraInfo.distroId)
            assertEquals(PackageManagerType.DNF, fedoraInfo.packageManager)
            assertEquals("/bin/sh", fedoraInfo.defaultShell)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun suggestContainerNameStripsExtensionsAndArchTokens() {
        assertEquals(
            "Ubuntu 24.04",
            CustomRootfsDetector.suggestContainerNameFromFileName("ubuntu-base-24.04-base-arm64.tar.gz")
        )
        assertEquals(
            "Alpine Minirootfs 3.21.0",
            CustomRootfsDetector.suggestContainerNameFromFileName("alpine-minirootfs-3.21.0-aarch64.tar.gz")
        )
        assertEquals(
            "Archlinux",
            CustomRootfsDetector.suggestContainerNameFromFileName("archlinux-aarch64.tar.xz")
        )
        assertEquals(
            "Custom Linux",
            CustomRootfsDetector.suggestContainerNameFromFileName("rootfs.tar")
        )
    }

    private fun buildSimpleTar(entries: List<Pair<String, String>>): ByteArray {
        val out = ByteArrayOutputStream()
        for ((path, content) in entries) {
            val contentBytes = content.toByteArray(Charsets.UTF_8)
            val header = ByteArray(512)
            path.toByteArray(Charsets.US_ASCII).copyInto(header, 0)
            "0000755\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 100)
            "0000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 108)
            "0000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 116)
            String.format("%011o\u0000", contentBytes.size).toByteArray(Charsets.US_ASCII).copyInto(header, 124)
            "00000000000\u0000".toByteArray(Charsets.US_ASCII).copyInto(header, 136)
            for (i in 148 until 156) header[i] = ' '.code.toByte()
            header[156] = '0'.code.toByte()
            "ustar".toByteArray(Charsets.US_ASCII).copyInto(header, 257)
            header[262] = '0'.code.toByte()
            header[263] = '0'.code.toByte()

            var checksum = 0
            for (b in header) checksum += (b.toInt() and 0xFF)
            String.format("%06o\u0000 ", checksum).toByteArray(Charsets.US_ASCII).copyInto(header, 148)

            out.write(header)
            out.write(contentBytes)
            val remainder = (512 - (contentBytes.size % 512)) % 512
            if (remainder > 0) out.write(ByteArray(remainder))
        }
        // Two 512-byte zero blocks at EOF
        out.write(ByteArray(1024))
        return out.toByteArray()
    }
}
