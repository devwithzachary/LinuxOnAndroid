package com.devwithzachary.completelinuxinstaller.engine

import com.devwithzachary.completelinuxinstaller.model.DistroCatalog
import com.devwithzachary.completelinuxinstaller.model.DistroDefinition
import com.devwithzachary.completelinuxinstaller.model.PackageManagerType
import java.io.File
import java.util.Locale

data class DetectedRootfsInfo(
    val distroId: String,
    val distroName: String,
    val packageManager: PackageManagerType,
    val defaultShell: String,
    val osPrettyName: String? = null
)

/**
 * Inspects an extracted rootfs directory to detect its OS identity, package manager,
 * and best available interactive login shell.
 */
object CustomRootfsDetector {

    private val SHELL_PRIORITY = listOf(
        "/bin/bash" to "bin/bash",
        "/usr/bin/bash" to "usr/bin/bash",
        "/bin/zsh" to "bin/zsh",
        "/usr/bin/zsh" to "usr/bin/zsh",
        "/bin/ash" to "bin/ash",
        "/bin/dash" to "bin/dash",
        "/bin/sh" to "bin/sh",
        "/usr/bin/sh" to "usr/bin/sh"
    )

    private val ARCH_TOKENS = setOf(
        "aarch64", "arm64", "x86_64", "amd64", "armv7", "armv7l", "armhf", "i386", "i686", "rootfs", "base"
    )

    fun detect(targetDir: File): DetectedRootfsInfo {
        val osRelease = readOsRelease(targetDir)
        val rawId = osRelease["ID"]?.lowercase(Locale.US).orEmpty()
        val rawIdLike = osRelease["ID_LIKE"]?.lowercase(Locale.US).orEmpty()
        val prettyName = osRelease["PRETTY_NAME"]?.takeIf { it.isNotBlank() }
        val name = osRelease["NAME"]?.takeIf { it.isNotBlank() }

        val tokens = (listOf(rawId) + rawIdLike.split(Regex("\\s+"))).filter { it.isNotBlank() }
        val matchedDistro = matchDistroFromTokens(tokens) ?: detectDistroFromBinaries(targetDir) ?: DistroCatalog.DEBIAN_13

        val shell = SHELL_PRIORITY
            .firstOrNull { (_, relPath) -> ContainerManager.fileOrGuestSymlinkExists(targetDir, relPath) }
            ?.first
            ?: "/bin/sh"

        val distroName = prettyName ?: name ?: "Custom RootFS"

        return DetectedRootfsInfo(
            distroId = matchedDistro.id,
            distroName = distroName,
            packageManager = matchedDistro.packageManager,
            defaultShell = shell,
            osPrettyName = prettyName
        )
    }

    fun suggestContainerNameFromFileName(fileName: String): String {
        val base = fileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .let { raw ->
                val lower = raw.lowercase(Locale.US)
                when {
                    lower.endsWith(".tar.gz") -> raw.dropLast(7)
                    lower.endsWith(".tar.xz") -> raw.dropLast(7)
                    lower.endsWith(".tgz") -> raw.dropLast(4)
                    lower.endsWith(".txz") -> raw.dropLast(4)
                    lower.endsWith(".tar") -> raw.dropLast(4)
                    else -> raw.substringBeforeLast('.')
                }
            }

        val words = base
            .split('-', '_')
            .map { it.trim() }
            .filter { token ->
                token.isNotEmpty() && token.lowercase(Locale.US) !in ARCH_TOKENS
            }
            .map { token ->
                token.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }

        return words.joinToString(" ").ifBlank { "Custom Linux" }
    }

    private fun readOsRelease(targetDir: File): Map<String, String> {
        val candidates = listOf(
            File(targetDir, "etc/os-release"),
            File(targetDir, "usr/lib/os-release")
        )
        val file = candidates.firstOrNull { it.exists() && it.isFile } ?: return emptyMap()
        val result = mutableMapOf<String, String>()
        try {
            file.forEachLine { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEachLine
                val eq = line.indexOf('=')
                if (eq <= 0) return@forEachLine
                val key = line.substring(0, eq).trim()
                var value = line.substring(eq + 1).trim()
                if ((value.startsWith("\"") && value.endsWith("\"")) ||
                    (value.startsWith("'") && value.endsWith("'"))
                ) {
                    if (value.length >= 2) {
                        value = value.substring(1, value.length - 1)
                    }
                }
                result[key] = value
            }
        } catch (_: Exception) {
        }
        return result
    }

    private fun matchDistroFromTokens(tokens: List<String>): DistroDefinition? {
        for (token in tokens) {
            when (token) {
                "ubuntu", "pop", "linuxmint", "elementary", "zorin" -> return DistroCatalog.UBUNTU_26_04
                "kali" -> return DistroCatalog.KALI_ROLLING
                "trisquel" -> return DistroCatalog.TRISQUEL_11
                "debian", "raspbian", "devuan", "parrot" -> return DistroCatalog.DEBIAN_13
                "alpine", "postmarketos" -> return DistroCatalog.ALPINE_3_24
                "arch", "archarm", "manjaro", "endeavouros", "cachyos", "artix" -> return DistroCatalog.ARCH_ARM
                "fedora", "rhel", "centos", "rocky", "almalinux", "nobara" -> return DistroCatalog.FEDORA_45
                "void" -> return DistroCatalog.VOID_ROLLING
            }
        }
        return null
    }

    private fun detectDistroFromBinaries(targetDir: File): DistroDefinition? {
        return when {
            ContainerManager.fileOrGuestSymlinkExists(targetDir, "sbin/apk") ||
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/apk") -> DistroCatalog.ALPINE_3_24
            ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/pacman") -> DistroCatalog.ARCH_ARM
            ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/dnf") -> DistroCatalog.FEDORA_45
            ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/xbps-install") -> DistroCatalog.VOID_ROLLING
            ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/apt-get") ||
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/apt") -> DistroCatalog.DEBIAN_13
            else -> null
        }
    }
}
