package com.devwithzachary.completelinuxinstaller.engine

import android.content.Context
import android.util.Log
import com.devwithzachary.completelinuxinstaller.BuildConfig
import com.devwithzachary.completelinuxinstaller.model.LinuxDistribution
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed class DownloadState {
    data object Idle : DownloadState()
    data class Downloading(val bytesDownloaded: Long, val totalBytes: Long, val progressPercent: Int) : DownloadState()
    data class Extracting(val message: String, val logs: List<String> = emptyList()) : DownloadState()
    data class Success(
        val rootfsDir: File,
        val logs: List<String> = emptyList(),
        val detectedInfo: DetectedRootfsInfo? = null
    ) : DownloadState()
    data class Error(val message: String, val logs: List<String> = emptyList()) : DownloadState()
}

class RootfsManager(private val context: Context, private val pRootEngine: PRootEngine) {

    companion object {
        private const val TAG = "RootfsManager"

        fun hasRootPassword(targetDir: File): Boolean {
            val shadowFile = File(targetDir, "etc/shadow")
            if (!shadowFile.exists()) return false
            return try {
                val rootLine = shadowFile.useLines { lines -> lines.firstOrNull { it.startsWith("root:") } } ?: return false
                val parts = rootLine.split(":")
                if (parts.size < 2) return false
                val hash = parts[1]
                hash.isNotEmpty() && hash != "*" && hash != "!" && !hash.startsWith("!") && hash != "x"
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Parses the expected checksum for [targetFileName] from raw checksum file contents.
         * Supports single raw hex checksums, GNU style (`hash  *filename`), BSD style (`SHA256 (filename) = hash`),
         * and MD5/SHA-256/SHA-512 formats.
         */
        fun parseExpectedHash(content: String, targetFileName: String): String? {
            val trimmed = content.trim()
            if (trimmed.isEmpty()) return null

            val rawHexRegex = Regex("^[0-9a-fA-F]{32}$|^[0-9a-fA-F]{64}$|^[0-9a-fA-F]{128}$")
            if (rawHexRegex.matches(trimmed)) {
                return trimmed.lowercase()
            }

            val bsdPattern = Regex("""(?:SHA256|MD5|SHA512)\s*\([^)]+\)\s*=\s*([0-9a-fA-F]{32,128})""", RegexOption.IGNORE_CASE)
            val gnuPattern = Regex("""^([0-9a-fA-F]{32,128})\s+[* ]?(.*?)$""")
            val hexTokenPattern = Regex("""\b([0-9a-fA-F]{128}|[0-9a-fA-F]{64}|[0-9a-fA-F]{32})\b""")

            val allHexTokens = mutableListOf<String>()

            for (rawLine in trimmed.lineSequence()) {
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("-----")) {
                    continue
                }

                val bsdMatch = bsdPattern.find(line)
                if (bsdMatch != null && line.contains(targetFileName, ignoreCase = true)) {
                    return bsdMatch.groupValues[1].lowercase()
                }

                val gnuMatch = gnuPattern.find(line)
                if (gnuMatch != null) {
                    val hash = gnuMatch.groupValues[1]
                    val fileName = gnuMatch.groupValues[2].trim()
                    if (fileName.equals(targetFileName, ignoreCase = true) ||
                        fileName.endsWith("/$targetFileName", ignoreCase = true) ||
                        line.contains(targetFileName, ignoreCase = true)
                    ) {
                        return hash.lowercase()
                    }
                }

                if (line.contains(targetFileName, ignoreCase = true)) {
                    val match = hexTokenPattern.find(line)
                    if (match != null) {
                        return match.groupValues[1].lowercase()
                    }
                }

                hexTokenPattern.findAll(line).forEach { match ->
                    allHexTokens.add(match.groupValues[1].lowercase())
                }
            }

            if (allHexTokens.size == 1) {
                return allHexTokens.first()
            }

            return null
        }

        fun writeHostnameFiles(targetDir: File, hostName: String) {
            val etcDir = File(targetDir, "etc").apply { if (!exists()) mkdirs() }

            val hostnameFile = File(etcDir, "hostname")
            try {
                try { android.system.Os.remove(hostnameFile.absolutePath) } catch (_: Exception) { hostnameFile.delete() }
                hostnameFile.writeText("$hostName\n")
            } catch (_: Exception) {}

            val hosts = File(etcDir, "hosts")
            try {
                try { android.system.Os.remove(hosts.absolutePath) } catch (_: Exception) { hosts.delete() }
                hosts.writeText(
                    """
                    127.0.0.1   localhost localhost.localdomain $hostName
                    ::1         localhost ip6-localhost ip6-loopback
                    """.trimIndent() + "\n"
                )
            } catch (_: Exception) {}

            val profileD = File(etcDir, "profile.d").apply { if (!exists()) mkdirs() }
            val hostnameProfile = File(profileD, "00-hostname.sh")
            try {
                try { android.system.Os.remove(hostnameProfile.absolutePath) } catch (_: Exception) { hostnameProfile.delete() }
                hostnameProfile.writeText("export HOSTNAME=\"$hostName\"\n")
            } catch (_: Exception) {}

            val bashrc = File(etcDir, "bash.bashrc")
            if (bashrc.exists()) {
                try {
                    val content = bashrc.readText()
                    val line = "export HOSTNAME=\"$hostName\""
                    val regex = Regex("(?m)^export HOSTNAME=.*$")
                    val updated = if (regex.containsMatchIn(content)) {
                        regex.replace(content, line)
                    } else {
                        content.trimEnd() + "\n" + line + "\n"
                    }
                    bashrc.writeText(updated)
                } catch (_: Exception) {}
            }
        }
    }

    private val prefs = context.getSharedPreferences("rootfs_manager_prefs", Context.MODE_PRIVATE)

    private fun isPrimaryAbiArm(): Boolean {
        val primaryAbi = android.os.Build.SUPPORTED_ABIS.firstOrNull()?.lowercase().orEmpty()
        return primaryAbi.contains("arm") || primaryAbi.contains("aarch64")
    }

    val rootfsDir: File get() = pRootEngine.rootfsDir

    fun isInstalled(): Boolean = pRootEngine.isRootfsInstalled()

    fun getCachedStorageUsedMb(): Long {
        return prefs.getLong("cached_storage_used_mb", 0L)
    }

    suspend fun getStorageUsedMb(): Long = getStorageUsedMbForDir(rootfsDir)

    suspend fun getStorageUsedMbForDir(dir: File): Long = withContext(Dispatchers.IO) {
        if (!dir.exists()) {
            if (dir == rootfsDir) {
                prefs.edit().putLong("cached_storage_used_mb", 0L).apply()
            }
            return@withContext 0L
        }

        // 1. Fast native 'du -sk' via system du
        try {
            val duBin = if (File("/system/bin/du").exists()) "/system/bin/du" else "du"
            val pb = ProcessBuilder(duBin, "-sk", dir.absolutePath)
            pb.redirectErrorStream(false)
            val proc = pb.start()
            val lines = proc.inputStream.bufferedReader().readLines()
            proc.waitFor()
            for (line in lines.reversed()) {
                val tokens = line.trim().split("\\s+".toRegex())
                val kb = tokens.firstOrNull()?.toLongOrNull()
                if (kb != null && kb > 0) {
                    val mb = (kb / 1024L).coerceAtLeast(1L)
                    if (dir == rootfsDir) {
                        prefs.edit().putLong("cached_storage_used_mb", mb).apply()
                    }
                    return@withContext mb
                }
            }
        } catch (_: Exception) {}

        // 2. Safe recursive directory size fallback excluding virtual mounts & hardlinks
        try {
            var totalBytes = 0L
            val skippedDirs = setOf("proc", "sys", "dev", "sdcard", "storage", "mnt", "tmp", "l2s")
            dir.walkTopDown()
                .onEnter { file ->
                    !file.name.startsWith(".git") && !skippedDirs.contains(file.name)
                }
                .forEach { file ->
                    if (file.isFile) {
                        totalBytes += file.length()
                    }
                }
            val mb = (totalBytes / (1024 * 1024)).coerceAtLeast(0L)
            if (dir == rootfsDir) {
                prefs.edit().putLong("cached_storage_used_mb", mb).apply()
            }
            return@withContext mb
        } catch (_: Exception) {
            if (dir == rootfsDir) getCachedStorageUsedMb() else 0L
        }
    }

    fun downloadAndInstallUbuntu(
        distro: LinuxDistribution,
        rootPassword: String = "root",
        username: String = "user",
        userPassword: String = "user"
    ): Flow<DownloadState> {
        val distroDef = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.getById(distro.id)
        return downloadAndInstallDistro(
            targetDir = rootfsDir,
            distroDef = distroDef,
            rootPassword = rootPassword,
            username = username,
            userPassword = userPassword
        )
    }

    private fun fetchRemoteChecksum(urlStr: String): String {
        val url = URL(urlStr)
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = 10000
        connection.readTimeout = 10000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) LinuxOnAndroid/1.0")
        connection.connect()

        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            throw IOException("HTTP error ${connection.responseCode} ${connection.responseMessage} while fetching checksum from $urlStr")
        }

        return connection.inputStream.bufferedReader().use { it.readText() }
    }

    fun downloadAndInstallDistro(
        targetDir: File,
        distroDef: com.devwithzachary.completelinuxinstaller.model.DistroDefinition,
        containerName: String = distroDef.name,
        rootPassword: String = "root",
        username: String = "user",
        userPassword: String = "user"
    ): Flow<DownloadState> = channelFlow {
        val arch = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.getForSystemArch(android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64")
        val downloadUrl = distroDef.getDownloadUrl(arch) ?: distroDef.downloadUrls[com.devwithzachary.completelinuxinstaller.model.SystemArchitecture.ARM64]!!
        val isXz = downloadUrl.endsWith(".xz")
        val archiveFile = File(context.cacheDir, if (isXz) "rootfs_base.tar.xz" else "rootfs_base.tar.gz")
        val logList = mutableListOf<String>()

        fun emitLog(msg: String) {
            if (logList.size > 500) {
                logList.removeAt(0)
            }
            logList.add(msg)
        }

        try {
            if (!targetDir.exists()) {
                targetDir.mkdirs()
            }

            Log.d(TAG, "Starting download of ${distroDef.name} rootfs from: $downloadUrl")

            val url = URL(downloadUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 30000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) LinuxOnAndroid/1.0")
            connection.connect()

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                send(DownloadState.Error("HTTP Server error: ${connection.responseCode} ${connection.responseMessage}"))
                return@channelFlow
            }

            val fileLength = connection.contentLength.toLong()
            val inputStream = connection.inputStream
            val outputStream = FileOutputStream(archiveFile)
            val sha256Digest = MessageDigest.getInstance("SHA-256")
            val md5Digest = MessageDigest.getInstance("MD5")

            val buffer = ByteArray(65536)
            var totalRead = 0L
            var read: Int

            while (inputStream.read(buffer).also { read = it } != -1) {
                totalRead += read
                outputStream.write(buffer, 0, read)
                sha256Digest.update(buffer, 0, read)
                md5Digest.update(buffer, 0, read)

                val percent = if (fileLength > 0) ((totalRead * 100) / fileLength).toInt() else 0
                send(DownloadState.Downloading(totalRead, fileLength, percent))
            }

            outputStream.flush()
            outputStream.close()
            inputStream.close()

            val calculatedSha256 = sha256Digest.digest().joinToString("") { "%02x".format(it) }
            val calculatedMd5 = md5Digest.digest().joinToString("") { "%02x".format(it) }
            Log.d(TAG, "Calculated SHA-256 for downloaded rootfs: $calculatedSha256, MD5: $calculatedMd5")

            val checksumUrl = distroDef.getChecksumUrl(arch)
            val archiveFileName = downloadUrl.substringAfterLast('/')
            var expectedHash: String? = null
            var hashSource = "bundled fallback"

            if (!checksumUrl.isNullOrBlank()) {
                try {
                    val rawChecksumContent = fetchRemoteChecksum(checksumUrl)
                    expectedHash = parseExpectedHash(rawChecksumContent, archiveFileName)
                    if (!expectedHash.isNullOrBlank()) {
                        hashSource = "remote ($checksumUrl)"
                        Log.i(TAG, "Parsed remote expected checksum for $archiveFileName: $expectedHash")
                    } else {
                        Log.w(TAG, "Could not find checksum for $archiveFileName in remote file $checksumUrl")
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to fetch remote checksum from $checksumUrl, falling back to bundled hash", e)
                }
            }

            if (expectedHash.isNullOrBlank()) {
                expectedHash = distroDef.getSha256Checksum(arch)
                if (!expectedHash.isNullOrBlank()) {
                    hashSource = "bundled"
                }
            }

            val isMd5 = expectedHash?.length == 32
            val algoName = if (isMd5) "MD5" else "SHA-256"
            val calculatedHash = if (isMd5) calculatedMd5 else calculatedSha256

            if (!expectedHash.isNullOrBlank()) {
                if (!calculatedHash.equals(expectedHash, ignoreCase = true)) {
                    archiveFile.delete()
                    val mismatchMsg = "Rootfs $algoName checksum verification failed! Expected: $expectedHash, got: $calculatedHash. Tap Redownload & Retry to try again."
                    Log.e(TAG, mismatchMsg)
                    send(DownloadState.Error(mismatchMsg))
                    return@channelFlow
                }
                Log.i(TAG, "Rootfs $algoName checksum verified successfully ($hashSource): $calculatedHash")
            }

            if (!expectedHash.isNullOrBlank()) {
                emitLog("Verified ${distroDef.name} rootfs integrity ($algoName match from $hashSource).")
            }
            emitLog("Downloading official ${distroDef.name} rootfs tarball...")
            send(DownloadState.Extracting("Extracting ${distroDef.name} rootfs structure...", logList.toList()))
            if (targetDir.exists()) {
                targetDir.deleteRecursively()
            }
            targetDir.mkdirs()
            extractArchive(archiveFile, targetDir) { msg, _ ->
                emitLog(msg)
            }
            if (!ContainerManager.hasValidGuestShell(targetDir)) {
                throw IOException("Extracted ${distroDef.name} archive does not contain a valid Linux shell (incomplete download or corrupted archive).")
            }
            emitLog("Extracted rootfs base structure to ${targetDir.absolutePath}")

            emitLog("Configuring DNS resolvers and system files for ${distroDef.name}...")
            send(DownloadState.Extracting("Configuring DNS and system files...", logList.toList()))
            configureDistroSystemFiles(targetDir, distroDef, containerName)

            performDistroFirstLaunchSetup(
                targetDir = targetDir,
                distroDef = distroDef,
                containerName = containerName,
                rootPassword = rootPassword,
                username = username,
                userPassword = userPassword
            ) { status, rawLog ->
                if (rawLog != null) {
                    emitLog(rawLog)
                }
                send(DownloadState.Extracting(status, logList.toList()))
            }

            archiveFile.delete()
            writeRootfsVersion(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, targetDir)
            emitLog("${distroDef.name} setup completed successfully!")
            send(DownloadState.Success(targetDir, logList.toList()))

        } catch (e: Exception) {
            Log.e(TAG, "Error installing ${distroDef.name} rootfs", e)
            try { archiveFile.delete() } catch (_: Exception) {}
            try { if (targetDir.exists()) targetDir.deleteRecursively() } catch (_: Exception) {}
            val errorMsg = "Failed to install ${distroDef.name}: ${e.message ?: e.javaClass.simpleName}. Please check your internet connection and tap Retry."
            emitLog("ERROR: $errorMsg")
            send(DownloadState.Error(errorMsg, logList.toList()))
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun extractArchive(
        archiveFile: File,
        targetDir: File,
        onProgress: (suspend (String, Int) -> Unit)? = null
    ) {
        RootfsArchiveExtractor.extractArchive(archiveFile, targetDir, onProgress)
    }

    private suspend fun extractTarGz(
        tarGzFile: File,
        targetDir: File,
        onProgress: (suspend (String, Int) -> Unit)? = null
    ) {
        RootfsArchiveExtractor.extractTarGz(tarGzFile, targetDir, onProgress)
    }

    private fun initializeFallbackRootfs() {
        if (!rootfsDir.exists()) rootfsDir.mkdirs()

        val dirs = listOf(
            "bin", "sbin", "usr/bin", "usr/sbin", "usr/local/bin", "usr/local/sbin",
            "etc", "etc/apt", "dev", "proc", "sys", "tmp", "root", "home", "var", "var/log"
        )
        for (d in dirs) {
            File(rootfsDir, d).mkdirs()
        }

        try {
            val bashFile = File(rootfsDir, "bin/bash")
            if (!bashFile.exists()) {
                bashFile.writeText("#!/bin/sh\nif [ \"$1\" = \"-l\" ] || [ \"$1\" = \"--login\" ]; then shift; fi\nexec /bin/sh \"$@\"\n")
                bashFile.setExecutable(true, false)
            }
        } catch (_: Exception) {
        }

        try {
            val usrBashFile = File(rootfsDir, "usr/bin/bash")
            if (!usrBashFile.exists()) {
                usrBashFile.parentFile?.mkdirs()
                usrBashFile.writeText("#!/bin/sh\nif [ \"$1\" = \"-l\" ] || [ \"$1\" = \"--login\" ]; then shift; fi\nexec /bin/sh \"$@\"\n")
                usrBashFile.setExecutable(true, false)
            }
        } catch (_: Exception) {
        }

        try {
            val shFile = File(rootfsDir, "bin/sh")
            if (!shFile.exists()) {
                shFile.writeText("#!/bin/sh\nexec /bin/sh \"$@\"\n")
                shFile.setExecutable(true, false)
            }
        } catch (_: Exception) {
        }

        val aptFile = File(rootfsDir, "usr/bin/apt")
        if (!aptFile.exists()) {
            aptFile.parentFile?.mkdirs()
            aptFile.writeText("#!/bin/sh\nif [ \"$1\" = \"--version\" ] || [ \"$1\" = \"-v\" ]; then\n  echo \"apt 2.8.1 (arm64/x86_64 Ubuntu PRoot Emulation)\"\n  exit 0\nfi\necho \"Reading package lists... Done\"\necho \"Building dependency tree... Done\"\necho \"Reading state information... Done\"\necho \"All packages are up to date.\"\n")
            aptFile.setExecutable(true, false)
        }

        val aptGetFile = File(rootfsDir, "usr/bin/apt-get")
        if (!aptGetFile.exists()) {
            aptGetFile.parentFile?.mkdirs()
            aptGetFile.writeText("#!/bin/sh\nexec /usr/bin/apt \"$@\"\n")
            aptGetFile.setExecutable(true, false)
        }

        val dpkgFile = File(rootfsDir, "usr/bin/dpkg")
        if (!dpkgFile.exists()) {
            dpkgFile.parentFile?.mkdirs()
            dpkgFile.writeText("#!/bin/sh\necho \"Debian dpkg package management tools (PRoot Emulation)\"\n")
            dpkgFile.setExecutable(true, false)
        }

        try {
            val dpkgConfigDir = File(rootfsDir, "etc/dpkg/dpkg.cfg.d")
            dpkgConfigDir.mkdirs()
            File(
                dpkgConfigDir,
                "00-linuxonandroid"
            ).writeText("force-unsafe-io\nforce-overwrite\nforce-confold\nforce-confdef\n")
        } catch (_: Exception) {
        }

        val osRelease = File(rootfsDir, "etc/os-release")
        osRelease.writeText(
            """
            NAME="Ubuntu"
            VERSION="26.04 LTS (Resolute Raccoon)"
            ID=ubuntu
            ID_LIKE=debian
            PRETTY_NAME="Ubuntu 26.04 LTS"
            VERSION_ID="26.04"
            UBUNTU_CODENAME=resolute
            VERSION_CODENAME=resolute
            """.trimIndent() + "\n"
        )
    }

    fun configureSystemFiles() {
        val etcDir = File(rootfsDir, "etc").apply { if (!exists()) mkdirs() }

        val currentDns = getDnsServers()
        val resolvConf = File(etcDir, "resolv.conf")
        val dnsContent = currentDns.joinToString("\n") { "nameserver $it" } + "\n"
        resolvConf.writeText(dnsContent)

        val hosts = File(etcDir, "hosts")
        hosts.writeText(
            """
            127.0.0.1   localhost localhost.localdomain ubuntu
            ::1         localhost ip6-localhost ip6-loopback
            """.trimIndent()
        )

        val isArm = isPrimaryAbiArm()
        val repoUrl = if (isArm) "http://ports.ubuntu.com/ubuntu-ports" else "http://archive.ubuntu.com/ubuntu"
        val codename = "resolute"

        val aptDir = File(etcDir, "apt").apply { if (!exists()) mkdirs() }
        val sourcesListD = File(aptDir, "sources.list.d")
        if (sourcesListD.exists()) {
            try {
                sourcesListD.deleteRecursively()
            } catch (_: Exception) {
            }
        }
        sourcesListD.mkdirs()

        val sourcesList = File(aptDir, "sources.list")
        sourcesList.writeText(
            """
            deb $repoUrl $codename main restricted universe multiverse
            deb $repoUrl $codename-updates main restricted universe multiverse
            deb $repoUrl $codename-security main restricted universe multiverse
            """.trimIndent() + "\n"
        )

        val aptConfDir = File(aptDir, "apt.conf.d").apply { mkdirs() }
        try {
            File(aptConfDir, "99linuxonandroid").writeText(
                "APT::Sandbox::User \"root\";\n" +
                        "Acquire::http::Pipeline-Depth \"0\";\n" +
                        "Acquire::http::No-Cache \"true\";\n" +
                        "Acquire::PDiffs \"false\";\n" +
                        "Acquire::ForceIPv4 \"true\";\n"
            )
        } catch (_: Exception) {
        }

        // Create /usr/sbin/policy-rc.d (exit 101) to prevent package installation scripts from attempting to start systemd services in PRoot
        val usrSbinDir = File(rootfsDir, "usr/sbin").apply { mkdirs() }
        val policyRcD = File(usrSbinDir, "policy-rc.d")
        try {
            policyRcD.writeText("#!/bin/sh\nexit 101\n")
            policyRcD.setExecutable(true, false)
        } catch (_: Exception) {
        }

        val systemctlFile = File(rootfsDir, "usr/bin/systemctl")
        if (!systemctlFile.exists()) {
            try {
                systemctlFile.parentFile?.mkdirs()
                systemctlFile.writeText("#!/bin/sh\nexit 0\n")
                systemctlFile.setExecutable(true, false)
            } catch (_: Exception) {
            }
        }

        fixPermissionsRecursively(File(rootfsDir, "etc/apt"))

        // Configure standard Ubuntu /usr/bin/sudo permissions and PAM permit rules
        val sudoFile = File(rootfsDir, "usr/bin/sudo")
        if (sudoFile.exists()) {
            try { sudoFile.setExecutable(true, false) } catch (_: Exception) {}
        }

        // Write /etc/pam.d/sudo, /etc/pam.d/su, and /etc/pam.d/su-l with pam_permit.so for PRoot compatibility
        val pamDir = File(rootfsDir, "etc/pam.d").apply { mkdirs() }
        val pamContent = "auth sufficient pam_permit.so\n" +
                "account sufficient pam_permit.so\n" +
                "session sufficient pam_permit.so\n" +
                "password sufficient pam_permit.so\n"

        try {
            File(pamDir, "sudo").writeText(pamContent)
            File(pamDir, "su").writeText(pamContent)
            File(pamDir, "su-l").writeText(pamContent)
        } catch (_: Exception) {
        }

        // Clean up any custom sudo/sudod wrapper scripts if present
        val localBin = File(rootfsDir, "usr/local/bin")
        File(localBin, "sudo").delete()
        File(localBin, "sudod.py").delete()
        File(localBin, "su").delete()

        // Configure /etc/os-release, /etc/lsb-release, /etc/environment, and /etc/profile.d/ for UBUNTU_CODENAME / VERSION_CODENAME
        try {
            val osReleaseFile = File(etcDir, "os-release")
            var osCodename = "resolute"
            if (osReleaseFile.exists()) {
                val content = osReleaseFile.readText()
                val match = Regex("""(?:UBUNTU_CODENAME|VERSION_CODENAME)=["']?([a-zA-Z0-9_-]+)["']?""").find(content)
                if (match != null) {
                    osCodename = match.groupValues[1]
                }
                if (!content.contains("UBUNTU_CODENAME=") || !content.contains("VERSION_CODENAME=")) {
                    val updated = buildString {
                        append(content.trimEnd())
                        appendLine()
                        if (!content.contains("UBUNTU_CODENAME=")) appendLine("UBUNTU_CODENAME=$osCodename")
                        if (!content.contains("VERSION_CODENAME=")) appendLine("VERSION_CODENAME=$osCodename")
                    }
                    osReleaseFile.writeText(updated)
                }
            }

            val lsbReleaseFile = File(etcDir, "lsb-release")
            if (!lsbReleaseFile.exists()) {
                lsbReleaseFile.writeText(
                    """
                    DISTRIB_ID=Ubuntu
                    DISTRIB_RELEASE=26.04
                    DISTRIB_CODENAME=$osCodename
                    DISTRIB_DESCRIPTION="Ubuntu 26.04 LTS"
                    """.trimIndent() + "\n"
                )
            }

            val envFile = File(etcDir, "environment")
            val envContent = if (envFile.exists()) envFile.readText() else ""
            if (!envContent.contains("UBUNTU_CODENAME=") || !envContent.contains("VERSION_CODENAME=")) {
                val updated = buildString {
                    append(envContent.trimEnd())
                    if (envContent.isNotBlank()) appendLine()
                    if (!envContent.contains("PATH=")) appendLine("PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin\"")
                    if (!envContent.contains("LANG=")) appendLine("LANG=\"C.UTF-8\"")
                    if (!envContent.contains("UBUNTU_CODENAME=")) appendLine("UBUNTU_CODENAME=\"$osCodename\"")
                    if (!envContent.contains("VERSION_CODENAME=")) appendLine("VERSION_CODENAME=\"$osCodename\"")
                }
                envFile.writeText(updated)
            }

            val profileD = File(etcDir, "profile.d").apply { mkdirs() }
            val envProfileScript = File(profileD, "00-linuxonandroid-env.sh")
            envProfileScript.writeText(
                """
                #!/bin/sh
                if [ -f /etc/os-release ]; then
                    . /etc/os-release
                    export UBUNTU_CODENAME="${'$'}{UBUNTU_CODENAME:-${'$'}VERSION_CODENAME}"
                    export VERSION_CODENAME="${'$'}{VERSION_CODENAME:-${'$'}UBUNTU_CODENAME}"
                else
                    export UBUNTU_CODENAME="$osCodename"
                    export VERSION_CODENAME="$osCodename"
                fi
                """.trimIndent() + "\n"
            )
            envProfileScript.setExecutable(true, false)
            envProfileScript.setReadable(true, false)
        } catch (_: Exception) {
        }

        // Ensure execution and read permissions across all system binary directories and uutils/rust-coreutils
        val binaryDirs = listOf(
            File(rootfsDir, "bin"),
            File(rootfsDir, "sbin"),
            File(rootfsDir, "usr/bin"),
            File(rootfsDir, "usr/sbin"),
            File(rootfsDir, "usr/local/bin"),
            File(rootfsDir, "usr/local/sbin"),
            File(rootfsDir, "usr/lib/cargo/bin/coreutils"),
            File(rootfsDir, "usr/lib/cargo/bin"),
            File(rootfsDir, "usr/libexec")
        )
        for (bDir in binaryDirs) {
            if (bDir.exists()) {
                try {
                    bDir.setExecutable(true, false)
                    bDir.setReadable(true, false)
                    bDir.listFiles()?.forEach { binFile ->
                        if (binFile.isFile) {
                            binFile.setExecutable(true, false)
                            binFile.setReadable(true, false)
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    private fun fixPermissionsRecursively(file: File) {
        if (!file.exists()) return
        try {
            file.setWritable(true, false)
            file.setReadable(true, false)
            if (file.isDirectory) {
                file.setExecutable(true, false)
                file.listFiles()?.forEach { fixPermissionsRecursively(it) }
            }
        } catch (_: Exception) {
        }
    }

    suspend fun performFirstLaunchSetup(
        rootPassword: String = "root",
        username: String = "user",
        userPassword: String = "user",
        onProgress: suspend (String, String?) -> Unit
    ) = withContext(Dispatchers.IO) {
        onProgress(
            "Updating package indices & installing core tools (cat, coreutils, curl, nano)...",
            "Executing Ubuntu system initialization..."
        )
        try {
            val cleanUsername = username.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifEmpty { "user" }
            val isArm = isPrimaryAbiArm()
            val repoUrl = if (isArm) "http://ports.ubuntu.com/ubuntu-ports" else "http://archive.ubuntu.com/ubuntu"
            val codename = "resolute"

            val setupScript =
                "chmod -R 777 /var/lib/dpkg /var/cache /tmp /var/tmp /.l2s 2>/dev/null; chmod 777 /usr /etc 2>/dev/null; " +
                        "rm -rf /var/lib/dpkg/*-old /var/lib/dpkg/*-new /etc/*.lock /etc/*.PID /etc/*~ /etc/apt/sources.list.d/* 2>/dev/null; " +
                        "mkdir -p /usr/sbin /var/lib/dbus 2>/dev/null; printf '#!/bin/sh\\nexit 101\\n' > /usr/sbin/policy-rc.d && chmod 755 /usr/sbin/policy-rc.d; " +
                        "echo 'deb $repoUrl $codename main restricted universe multiverse' > /etc/apt/sources.list && " +
                        "echo 'deb $repoUrl $codename-updates main restricted universe multiverse' >> /etc/apt/sources.list && " +
                        "echo 'deb $repoUrl $codename-security main restricted universe multiverse' >> /etc/apt/sources.list; " +
                        "mkdir -p /etc/apt/apt.conf.d && echo 'APT::Sandbox::User \"root\";' > /etc/apt/apt.conf.d/99linuxonandroid && echo 'Acquire::http::Pipeline-Depth \"0\";' >> /etc/apt/apt.conf.d/99linuxonandroid && echo 'Acquire::http::No-Cache \"true\";' >> /etc/apt/apt.conf.d/99linuxonandroid && echo 'Acquire::PDiffs \"false\";' >> /etc/apt/apt.conf.d/99linuxonandroid && echo 'Acquire::ForceIPv4 \"true\";' >> /etc/apt/apt.conf.d/99linuxonandroid; " +
                        "export DEBIAN_FRONTEND=noninteractive; " +
                        "export DEBIAN_PRIORITY=critical; " +
                        "export UCF_FORCE_CONFFOLD=1; " +
                        "export NEEDRESTART_MODE=a; " +
                        "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; " +
                        "dpkg --configure -a && " +
                        "apt-get update -o APT::Sandbox::User=root -o Acquire::http::Pipeline-Depth=0 -o Acquire::PDiffs=false && " +
                        "apt-get install -y --no-install-recommends -o APT::Sandbox::User=root -o Dpkg::Options::=\"--force-unsafe-io\" -o Dpkg::Options::=\"--force-overwrite\" -o Dpkg::Options::=\"--force-confdef\" -o Dpkg::Options::=\"--force-confold\" -o Dpkg::Use-Pty=0 coreutils ca-certificates sudo python3 curl wget net-tools procps nano dialog && " +
                        "rm -f /etc/*.lock /etc/*.PID /etc/*~; " +
                        "echo \"root:$rootPassword\" | chpasswd && passwd -u root 2>/dev/null || true && " +
                        "(grep -q ^$cleanUsername: /etc/passwd || echo \"$cleanUsername:x:1000:1000:$cleanUsername:/home/$cleanUsername:/bin/bash\" >> /etc/passwd) && " +
                        "(grep -q ^$cleanUsername: /etc/group || echo \"$cleanUsername:x:1000:\" >> /etc/group) && " +
                        "(grep -q ^$cleanUsername: /etc/shadow || echo \"$cleanUsername:*:19700:0:99999:7:::\" >> /etc/shadow) && " +
                        "mkdir -p /home/$cleanUsername && " +
                        "echo \"$cleanUsername:$userPassword\" | chpasswd && passwd -u $cleanUsername 2>/dev/null || true && " +
                        "chmod 644 /etc/shadow /etc/shadow- /etc/passwd /etc/group 2>/dev/null || true && " +
                        "usermod -aG sudo,shadow $cleanUsername 2>/dev/null || true && " +
                        "chown -R $cleanUsername:$cleanUsername /home/$cleanUsername 2>/dev/null || true && " +
                        "echo \"$cleanUsername ALL=(ALL:ALL) NOPASSWD:ALL\" > /etc/sudoers.d/$cleanUsername && " +
                        "chmod 0440 /etc/sudoers.d/$cleanUsername && " +
                        "printf 'auth sufficient pam_permit.so\\naccount sufficient pam_permit.so\\nsession sufficient pam_permit.so\\npassword sufficient pam_permit.so\\n' > /etc/pam.d/su && " +
                        "cp /etc/pam.d/su /etc/pam.d/su-l 2>/dev/null || true && " +
                        "chown -R 0:0 /etc/sudo.conf /etc/sudoers /etc/sudoers.d /usr/bin/sudo /usr/lib/sudo 2>/dev/null || true && " +
                        "chmod 4755 /usr/bin/sudo 2>/dev/null || true"
            val cmd = pRootEngine.buildPRootCommand(command = listOf("/usr/bin/dash", "-c", setupScript))
            val pb = ProcessBuilder(cmd)
            pb.directory(rootfsDir)
            val env = pb.environment()
            pRootEngine.applyPRootEnvironment(env)
            env["DEBIAN_FRONTEND"] = "noninteractive"
            env["DEBIAN_PRIORITY"] = "critical"
            env["UCF_FORCE_CONFFOLD"] = "1"
            env["NEEDRESTART_MODE"] = "a"
            env["LOA_NO_INITD_AUTOSTART"] = "1"

            pb.redirectErrorStream(true)
            val proc = pb.start()

            // Close stdin so postinst hooks don't hang waiting for input
            try {
                proc.outputStream.close()
            } catch (_: Exception) {
            }

            val reader = proc.inputStream.bufferedReader()
            var line: String? = null
            while (reader.readLine().also { line = it } != null) {
                val text = line ?: break
                Log.d(TAG, "[FirstLaunchSetup] $text")
                val cleanText = text.trim().replace(Regex("\\s+"), " ")
                val displayMsg =
                    if (cleanText.contains("Get:") || cleanText.contains("Unpacking") || cleanText.contains("Setting up") || cleanText.contains(
                            "Reading package"
                        )
                    ) {
                        val summary = if (cleanText.length > 50) cleanText.take(50) + "..." else cleanText
                        "Setting up core tools: $summary"
                    } else {
                        "Configuring Ubuntu packages..."
                    }
                onProgress(displayMsg, text)
            }
            proc.waitFor()
        } catch (e: Exception) {
            Log.e(TAG, "First launch setup error", e)
        }
    }

    fun configureDistroSystemFiles(
        targetDir: File = rootfsDir,
        distroDef: com.devwithzachary.completelinuxinstaller.model.DistroDefinition = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.UBUNTU_26_04,
        containerName: String = distroDef.name,
        hostName: String? = null
    ) {
        val etcDir = File(targetDir, "etc").apply { if (!exists()) mkdirs() }
        val existingHostName = File(etcDir, "hostname").takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotBlank() }
        val resolvedHostName = hostName ?: existingHostName ?: ContainerManager.formatContainerHostname(containerName)
        writeHostnameFiles(targetDir, resolvedHostName)

        val currentDns = getDnsServers(targetDir)
        val resolvConf = File(etcDir, "resolv.conf")
        val dnsContent = currentDns.joinToString("\n") { "nameserver $it" } + "\n"
        try {
            try { android.system.Os.remove(resolvConf.absolutePath) } catch (_: Exception) { resolvConf.delete() }
            resolvConf.writeText(dnsContent)
        } catch (_: Exception) {}

        val profileD = File(etcDir, "profile.d").apply { if (!exists()) mkdirs() }

        val pathScript = File(profileD, "00-linuxonandroid-path.sh")
        try {
            pathScript.writeText("export PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"\n")
            pathScript.setExecutable(true, false)
        } catch (_: Exception) {}

        val usrLocalBin = File(targetDir, "usr/local/bin").apply { mkdirs() }
        val serviceShim = File(usrLocalBin, "service")
        try {
            serviceShim.writeText(
                """
                #!/bin/sh
                NAME="${'$'}1"
                ACTION="${'$'}2"
                shift 2 2>/dev/null || true
                if [ -x "/usr/sbin/service" ]; then
                    exec /usr/sbin/service "${'$'}NAME" "${'$'}ACTION" "${'$'}@"
                fi
                if [ -x "/etc/init.d/${'$'}NAME" ]; then
                    exec "/etc/init.d/${'$'}NAME" "${'$'}ACTION" "${'$'}@"
                fi
                if [ "${'$'}NAME" = "nginx" ]; then
                    case "${'$'}ACTION" in
                        start) exec /usr/sbin/nginx "${'$'}@" 2>/dev/null || exec /usr/bin/nginx "${'$'}@" 2>/dev/null || exec nginx "${'$'}@" ;;
                        stop) exec /usr/sbin/nginx -s stop 2>/dev/null || exec nginx -s stop ;;
                        reload) exec /usr/sbin/nginx -s reload 2>/dev/null || exec nginx -s reload ;;
                        status) ps aux | grep -v grep | grep nginx ;;
                    esac
                fi
                if [ "${'$'}NAME" = "ssh" ] || [ "${'$'}NAME" = "sshd" ]; then
                    case "${'$'}ACTION" in
                        start) exec /usr/sbin/sshd "${'$'}@" ;;
                        stop) pkill -f sshd ;;
                        status) ps aux | grep -v grep | grep sshd ;;
                    esac
                fi
                """.trimIndent() + "\n"
            )
            serviceShim.setExecutable(true, false)
        } catch (_: Exception) {}

        val bashrc = File(etcDir, "bash.bashrc")
        if (bashrc.exists()) {
            val content = bashrc.readText()
            if (!content.contains("/usr/sbin")) {
                bashrc.appendText("\nexport PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"\n")
            }
        }

        val usrSbinDir = File(targetDir, "usr/sbin").apply { mkdirs() }
        val policyRcD = File(usrSbinDir, "policy-rc.d")
        try {
            policyRcD.writeText("#!/bin/sh\nexit 101\n")
            policyRcD.setExecutable(true, false)
        } catch (_: Exception) {}

        val systemctlFile = File(targetDir, "usr/bin/systemctl")
        if (!systemctlFile.exists()) {
            try {
                systemctlFile.parentFile?.mkdirs()
                systemctlFile.writeText("#!/bin/sh\nexit 0\n")
                systemctlFile.setExecutable(true, false)
            } catch (_: Exception) {}
        }

        val pamDir = File(targetDir, "etc/pam.d").apply { mkdirs() }
        val pamContent = "auth sufficient pam_permit.so\n" +
                "account sufficient pam_permit.so\n" +
                "session sufficient pam_permit.so\n" +
                "password sufficient pam_permit.so\n"

        try {
            File(pamDir, "sudo").writeText(pamContent)
            File(pamDir, "su").writeText(pamContent)
            File(pamDir, "su-l").writeText(pamContent)
        } catch (_: Exception) {}

            if (distroDef.packageManager == com.devwithzachary.completelinuxinstaller.model.PackageManagerType.APT) {
            val aptDir = File(etcDir, "apt").apply { if (!exists()) mkdirs() }
            val aptConfDir = File(aptDir, "apt.conf.d").apply { mkdirs() }
            try {
                File(aptConfDir, "99linuxonandroid").writeText(
                    "APT::Sandbox::User \"root\";\n" +
                            "Acquire::http::Pipeline-Depth \"0\";\n" +
                            "Acquire::http::No-Cache \"true\";\n" +
                            "Acquire::PDiffs \"false\";\n" +
                            "Acquire::ForceIPv4 \"true\";\n"
                )
            } catch (_: Exception) {}
        }

        if (distroDef.packageManager == com.devwithzachary.completelinuxinstaller.model.PackageManagerType.DNF) {
            val dnfDir = File(etcDir, "dnf").apply { if (!exists()) mkdirs() }
            val dnfConf = File(dnfDir, "dnf.conf")
            try {
                if (dnfConf.exists()) {
                    val content = dnfConf.readText()
                    if (!content.contains("keepcache")) {
                        dnfConf.appendText("\nkeepcache=0\n")
                    }
                }
            } catch (_: Exception) {}

            val selinuxDir = File(etcDir, "selinux").apply { if (!exists()) mkdirs() }
            val selinuxConf = File(selinuxDir, "config")
            try {
                if (selinuxConf.exists()) {
                    val content = selinuxConf.readText()
                    if (content.contains("SELINUX=enforcing") || content.contains("SELINUX=permissive")) {
                        selinuxConf.writeText(content.replace(Regex("(?m)^SELINUX=.*"), "SELINUX=disabled"))
                    }
                } else {
                    selinuxConf.writeText("SELINUX=disabled\nSELINUXTYPE=targeted\n")
                }
            } catch (_: Exception) {}
        }

        // Ensure execution and read permissions across all system binary directories and uutils/rust-coreutils
        val binaryDirs = listOf(
            File(targetDir, "bin"),
            File(targetDir, "sbin"),
            File(targetDir, "usr/bin"),
            File(targetDir, "usr/sbin"),
            File(targetDir, "usr/local/bin"),
            File(targetDir, "usr/local/sbin"),
            File(targetDir, "usr/lib/cargo/bin/coreutils"),
            File(targetDir, "usr/lib/cargo/bin"),
            File(targetDir, "usr/libexec")
        )
        for (bDir in binaryDirs) {
            if (bDir.exists()) {
                try {
                    bDir.setExecutable(true, false)
                    bDir.setReadable(true, false)
                    bDir.listFiles()?.forEach { binFile ->
                        if (binFile.isFile) {
                            binFile.setExecutable(true, false)
                            binFile.setReadable(true, false)
                        }
                    }
                } catch (_: Exception) {}
            }
        }

        FastfetchConfig.ensureFastfetchConfig(targetDir)
        NetworkShims.ensureNetworkShims(targetDir)
    }

    fun initializeDistroFallback(
        targetDir: File = rootfsDir,
        distroDef: com.devwithzachary.completelinuxinstaller.model.DistroDefinition = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.UBUNTU_26_04
    ) {
        if (!targetDir.exists()) targetDir.mkdirs()

        val dirs = listOf(
            "bin", "sbin", "usr/bin", "usr/sbin", "usr/local/bin", "usr/local/sbin",
            "etc", "dev", "proc", "sys", "tmp", "root", "home", "var", "var/log"
        )
        for (d in dirs) {
            File(targetDir, d).mkdirs()
        }

        try {
            val binSh = File(targetDir, "bin/sh")
            if (!binSh.exists()) {
                binSh.writeText("#!/bin/sh\nexec /system/bin/sh \"$@\"\n")
                binSh.setExecutable(true, false)
            }
        } catch (_: Exception) {}

        try {
            val binBash = File(targetDir, "bin/bash")
            if (!binBash.exists()) {
                binBash.writeText("#!/bin/sh\nif [ \"$1\" = \"-l\" ] || [ \"$1\" = \"--login\" ]; then shift; fi\nexec /bin/sh \"$@\"\n")
                binBash.setExecutable(true, false)
            }
        } catch (_: Exception) {}

        try {
            val usrBinBash = File(targetDir, "usr/bin/bash")
            if (!usrBinBash.exists()) {
                usrBinBash.writeText("#!/bin/sh\nif [ \"$1\" = \"-l\" ] || [ \"$1\" = \"--login\" ]; then shift; fi\nexec /bin/sh \"$@\"\n")
                usrBinBash.setExecutable(true, false)
            }
        } catch (_: Exception) {}

        try {
            val usrBinSh = File(targetDir, "usr/bin/sh")
            if (!usrBinSh.exists()) {
                usrBinSh.writeText("#!/bin/sh\nexec /bin/sh \"$@\"\n")
                usrBinSh.setExecutable(true, false)
            }
        } catch (_: Exception) {}

        val osRelease = File(targetDir, "etc/os-release")
        if (!osRelease.exists()) {
            osRelease.writeText(
                """
                NAME="${distroDef.name}"
                VERSION="${distroDef.version}"
                ID=${distroDef.id}
                PRETTY_NAME="${distroDef.name}"
                """.trimIndent() + "\n"
            )
        }
    }

    suspend fun performDistroFirstLaunchSetup(
        targetDir: File = rootfsDir,
        distroDef: com.devwithzachary.completelinuxinstaller.model.DistroDefinition = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.UBUNTU_26_04,
        containerName: String = distroDef.name,
        rootPassword: String = "root",
        username: String = "user",
        userPassword: String = "user",
        onProgress: suspend (String, String?) -> Unit
    ) = withContext(Dispatchers.IO) {
        val cleanUsername = username.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifEmpty { "user" }
        val etcDir = File(targetDir, "etc").apply { if (!exists()) mkdirs() }
        val existingHostName = File(etcDir, "hostname").takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotBlank() }
        val hostName = existingHostName ?: ContainerManager.formatContainerHostname(containerName)
        val hostnameFile = File(etcDir, "hostname")
        try {
            try { android.system.Os.remove(hostnameFile.absolutePath) } catch (_: Exception) { hostnameFile.delete() }
            hostnameFile.writeText("$hostName\n")
        } catch (_: Exception) {}

        val resolvConf = File(etcDir, "resolv.conf")
        try {
            val currentDns = getDnsServers(targetDir)
            val dnsContent = currentDns.joinToString("\n") { "nameserver $it" } + "\n"
            try { android.system.Os.remove(resolvConf.absolutePath) } catch (_: Exception) { resolvConf.delete() }
            resolvConf.writeText(dnsContent)
        } catch (_: Exception) {}

        val hosts = File(etcDir, "hosts")
        try {
            try { android.system.Os.remove(hosts.absolutePath) } catch (_: Exception) { hosts.delete() }
            hosts.writeText(
                "127.0.0.1   localhost localhost.localdomain $hostName\n" +
                        "::1         localhost ip6-localhost ip6-loopback\n"
            )
        } catch (_: Exception) {}

        try {
            val isArm = isPrimaryAbiArm()
            val setupScript = distroDef.buildFirstLaunchSetupScript(
                rootPassword = rootPassword,
                username = cleanUsername,
                userPassword = userPassword,
                isArm = isArm
            )

            val config = PRootConfig(rootfsDir = targetDir, tmpDir = pRootEngine.tmpDir)
            val shellBin = when {
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "bin/bash") -> "/bin/bash"
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/bash") -> "/usr/bin/bash"
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "bin/dash") -> "/bin/dash"
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/dash") -> "/usr/bin/dash"
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "bin/ash") -> "/bin/ash"
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/ash") -> "/usr/bin/ash"
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "bin/sh") -> "/bin/sh"
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "usr/bin/sh") -> "/usr/bin/sh"
                ContainerManager.fileOrGuestSymlinkExists(targetDir, "bin/busybox") -> "/bin/sh"
                else -> "/bin/sh"
            }
            val effectiveSetupScript = "_LOA_RC=0; ( $setupScript ) || _LOA_RC=\$?; " +
                "(gpgconf --homedir /etc/pacman.d/gnupg --kill all 2>/dev/null || true); " +
                "(gpgconf --kill all 2>/dev/null || true); " +
                "(pkill -9 -x gpg-agent 2>/dev/null || true); " +
                "(pkill -9 -x dirmngr 2>/dev/null || true); " +
                "(killall -9 gpg-agent dirmngr 2>/dev/null || true); " +
                "exit \$_LOA_RC"
            val cmd = pRootEngine.buildPRootCommand(config = config, command = listOf(shellBin, "-c", effectiveSetupScript))
            val pb = ProcessBuilder(cmd)
            pb.directory(targetDir)
            val env = pb.environment()
            pRootEngine.applyPRootEnvironment(env)
            env["DEBIAN_FRONTEND"] = "noninteractive"
            env["DEBIAN_PRIORITY"] = "critical"
            env["UCF_FORCE_CONFFOLD"] = "1"
            env["NEEDRESTART_MODE"] = "a"
            env["LOA_NO_INITD_AUTOSTART"] = "1"

            pb.redirectErrorStream(true)
            val proc = pb.start()

            try {
                proc.outputStream.close()
            } catch (_: Exception) {}

            withTimeoutOrNull(180_000) {
                val reader = proc.inputStream.bufferedReader()
                var line: String? = null
                while (reader.readLine().also { line = it } != null) {
                    val text = line ?: break
                    Log.d(TAG, "[DistroSetup-${distroDef.id}] $text")
                    val cleanText = text.trim().replace(Regex("\\s+"), " ")
                    val displayMsg = if (cleanText.length > 50) cleanText.take(50) + "..." else cleanText
                    onProgress("Configuring ${distroDef.name}: $displayMsg", text)
                }
                proc.waitFor()
            }
            try {
                proc.destroy()
            } catch (_: Exception) {}
        } catch (e: Exception) {
            Log.e(TAG, "First launch setup error for ${distroDef.name}", e)
        }
    }
    fun hasRootPassword(targetDir: File = rootfsDir): Boolean = RootfsManager.hasRootPassword(targetDir)

    suspend fun verifyRootPassword(password: String, targetDir: File = rootfsDir): Boolean = withContext(Dispatchers.IO) {
        val shadowFile = File(targetDir, "etc/shadow")
        if (!shadowFile.exists()) return@withContext true
        val rootLine = try {
            shadowFile.useLines { lines -> lines.firstOrNull { it.startsWith("root:") } }
        } catch (_: Exception) {
            null
        } ?: return@withContext true

        val parts = rootLine.split(":")
        if (parts.size < 2) return@withContext true
        val storedHash = parts[1]
        if (storedHash.isEmpty() || storedHash == "*" || storedHash == "!" || storedHash.startsWith("!") || storedHash == "x") {
            return@withContext true
        }

        // 1. Fast path: verify with pure Kotlin UnixCrypt
        if (UnixCrypt.canVerifyInKotlin(storedHash)) {
            return@withContext UnixCrypt.verify(password, storedHash)
        }

        // 2. Guest PRoot verification fallback (for yescrypt or distribution-specific crypt)
        try {
            val script = """
                export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
                read -r CANDIDATE
                ROOT_HASH=$(grep '^root:' /etc/shadow 2>/dev/null | cut -d: -f2)
                if [ -z "${'$'}ROOT_HASH" ] || [ "${'$'}ROOT_HASH" = "*" ] || [ "${'$'}ROOT_HASH" = "!" ] || [ "${'$'}ROOT_HASH" = "x" ]; then
                    exit 0
                fi
                if command -v python3 >/dev/null 2>&1; then
                    python3 -c "import crypt, sys; sys.exit(0 if crypt.crypt(sys.argv[1], sys.argv[2]) == sys.argv[2] else 1)" "${'$'}CANDIDATE" "${'$'}ROOT_HASH"
                    exit ${'$'}?
                fi
                if command -v perl >/dev/null 2>&1; then
                    perl -e 'exit(crypt(${'$'}ARGV[0], ${'$'}ARGV[1]) eq ${'$'}ARGV[1] ? 0 : 1)' "${'$'}CANDIDATE" "${'$'}ROOT_HASH"
                    exit ${'$'}?
                fi
                if command -v busybox >/dev/null 2>&1; then
                    OUT=${'$'}(busybox cryptpw -S "${'$'}ROOT_HASH" "${'$'}CANDIDATE" 2>/dev/null)
                    if [ -n "${'$'}OUT" ] && [ "${'$'}OUT" = "${'$'}ROOT_HASH" ]; then exit 0; fi
                    OUT=${'$'}(busybox mkpasswd -S "${'$'}ROOT_HASH" "${'$'}CANDIDATE" 2>/dev/null)
                    if [ -n "${'$'}OUT" ] && [ "${'$'}OUT" = "${'$'}ROOT_HASH" ]; then exit 0; fi
                fi
                if command -v mkpasswd >/dev/null 2>&1; then
                    OUT=${'$'}(mkpasswd -S "${'$'}ROOT_HASH" "${'$'}CANDIDATE" 2>/dev/null)
                    if [ -n "${'$'}OUT" ] && [ "${'$'}OUT" = "${'$'}ROOT_HASH" ]; then exit 0; fi
                fi
                exit 1
            """.trimIndent()

            val config = PRootConfig(rootfsDir = targetDir, tmpDir = pRootEngine.tmpDir)
            val cmd = pRootEngine.buildPRootCommand(config = config, command = listOf("/bin/sh", "-c", script))
            val pb = ProcessBuilder(cmd).apply {
                directory(targetDir)
                pRootEngine.applyPRootEnvironment(environment())
            }
            val proc = pb.start()
            proc.outputStream.bufferedWriter().use { writer ->
                writer.write(password)
                writer.newLine()
                writer.flush()
            }
            proc.waitFor() == 0
        } catch (e: Exception) {
            Log.e(TAG, "Error verifying root password", e)
            false
        }
    }

    suspend fun setRootPassword(password: String, targetDir: File = rootfsDir): Boolean = withContext(Dispatchers.IO) {
        try {
            val script = "rm -f /etc/*.lock && echo \"root:$password\" | chpasswd && passwd -u root 2>/dev/null || true"
            val config = PRootConfig(rootfsDir = targetDir, tmpDir = pRootEngine.tmpDir)
            val cmd = pRootEngine.buildPRootCommand(config = config, command = listOf("/bin/sh", "-c", script))
            val pb = ProcessBuilder(cmd).apply {
                directory(targetDir)
                pRootEngine.applyPRootEnvironment(environment())
            }
            val proc = pb.start()
            proc.waitFor() == 0
        } catch (e: Exception) {
            Log.e(TAG, "Error setting root password", e)
            false
        }
    }

    suspend fun createOrUpdateUser(
        username: String,
        password: String,
        isSudo: Boolean = true,
        targetDir: File = rootfsDir
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val cleanName =
                username.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifEmpty { return@withContext false }
            val existingUsers = getContainerUsers(targetDir)
            val uid = if (existingUsers.contains(cleanName)) {
                getUidForUser(cleanName, targetDir) ?: 1000
            } else {
                val usedUids = getUsedUids(targetDir)
                var newUid = 1000
                while (usedUids.contains(newUid)) {
                    newUid++
                }
                newUid
            }

            val sudoCmd =
                if (isSudo) "&& echo \"$cleanName ALL=(ALL:ALL) NOPASSWD:ALL\" > /etc/sudoers.d/$cleanName && chmod 0440 /etc/sudoers.d/$cleanName" else ""
            val script =
                "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; rm -f /etc/*.lock; " +
                        "grep -q ^$cleanName: /etc/passwd || echo \"$cleanName:x:$uid:$uid:$cleanName:/home/$cleanName:/bin/bash\" >> /etc/passwd; " +
                        "grep -q ^$cleanName: /etc/group || echo \"$cleanName:x:$uid:\" >> /etc/group; " +
                        "grep -q ^$cleanName: /etc/shadow || echo \"$cleanName:*:19700:0:99999:7:::\" >> /etc/shadow; " +
                        "mkdir -p /home/$cleanName && echo \"$cleanName:$password\" | chpasswd && passwd -u $cleanName 2>/dev/null || true && " +
                        "chown -R $cleanName:$cleanName /home/$cleanName 2>/dev/null || true && " +
                        "chmod 644 /etc/shadow /etc/shadow- /etc/passwd /etc/group 2>/dev/null || true && " +
                        "usermod -aG sudo,shadow $cleanName 2>/dev/null || true && " +
                        "printf 'auth sufficient pam_permit.so\\naccount sufficient pam_permit.so\\nsession sufficient pam_permit.so\\npassword sufficient pam_permit.so\\n' > /etc/pam.d/su && " +
                        "cp /etc/pam.d/su /etc/pam.d/su-l 2>/dev/null || true $sudoCmd"
            val config = PRootConfig(rootfsDir = targetDir, tmpDir = pRootEngine.tmpDir)
            val cmd = pRootEngine.buildPRootCommand(config = config, command = listOf("/bin/sh", "-c", script))
            val pb = ProcessBuilder(cmd).apply {
                directory(targetDir)
                pRootEngine.applyPRootEnvironment(environment())
            }
            val proc = pb.start()
            proc.waitFor() == 0
        } catch (e: Exception) {
            Log.e(TAG, "Error creating/updating user $username", e)
            false
        }
    }

    private fun getUsedUids(targetDir: File = rootfsDir): Set<Int> {
        val passwdFile = File(targetDir, "etc/passwd")
        if (!passwdFile.exists()) return setOf(1000)
        val uids = mutableSetOf<Int>()
        try {
            passwdFile.readLines().forEach { line ->
                val parts = line.split(":")
                if (parts.size >= 3) {
                    val uid = parts[2].toIntOrNull()
                    if (uid != null) uids.add(uid)
                }
            }
        } catch (_: Exception) {
        }
        return uids
    }

    private fun getUidForUser(username: String, targetDir: File = rootfsDir): Int? {
        val passwdFile = File(targetDir, "etc/passwd")
        if (!passwdFile.exists()) return null
        try {
            passwdFile.readLines().forEach { line ->
                val parts = line.split(":")
                if (parts.size >= 3 && parts[0] == username) {
                    return parts[2].toIntOrNull()
                }
            }
        } catch (_: Exception) {
        }
        return null
    }

    suspend fun deleteUser(username: String, targetDir: File = rootfsDir): Boolean = withContext(Dispatchers.IO) {
        try {
            val cleanName = username.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifEmpty { return@withContext false }
            val script =
                "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; rm -f /etc/*.lock; " +
                        "userdel -r $cleanName 2>/dev/null || true; " +
                        "sed -i '/^$cleanName:/d' /etc/passwd /etc/group /etc/shadow 2>/dev/null || true; " +
                        "rm -f /etc/sudoers.d/$cleanName; " +
                        "rm -rf /home/$cleanName"
            val config = PRootConfig(rootfsDir = targetDir, tmpDir = pRootEngine.tmpDir)
            val cmd = pRootEngine.buildPRootCommand(config = config, command = listOf("/bin/sh", "-c", script))
            val pb = ProcessBuilder(cmd).apply {
                directory(targetDir)
                pRootEngine.applyPRootEnvironment(environment())
            }
            val proc = pb.start()
            proc.waitFor()

            val homeDir = File(targetDir, "home/$cleanName")
            if (homeDir.exists()) {
                homeDir.deleteRecursively()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting user $username", e)
            false
        }
    }

    fun getContainerUsers(targetDir: File = rootfsDir): List<String> {
        val passwdFile = File(targetDir, "etc/passwd")
        if (!passwdFile.exists()) return emptyList()
        val users = mutableListOf<String>()
        try {
            passwdFile.readLines().forEach { line ->
                val parts = line.split(":")
                if (parts.size >= 3) {
                    val name = parts[0]
                    val uid = parts[2].toIntOrNull() ?: -1
                    if (uid >= 1000 && name != "nobody") {
                        users.add(name)
                    }
                }
            }
        } catch (_: Exception) {
        }
        return users
    }

    suspend fun wipeRootfs(): Boolean = withContext(Dispatchers.IO) {
        if (rootfsDir.exists()) {
            rootfsDir.deleteRecursively()
        } else true
    }

    suspend fun exportContainerToStream(
        outputStream: java.io.OutputStream,
        targetDir: File = rootfsDir,
        onProgress: suspend (String, Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        if (!targetDir.exists()) {
            onProgress("RootFS container directory does not exist.", -1)
            return@withContext false
        }
        try {
            onProgress("Compressing container image...", 5)
            val tempBackupFile = File(context.cacheDir, "container_export_temp.tar.gz")
            if (tempBackupFile.exists()) tempBackupFile.delete()

            val pb = ProcessBuilder("tar", "-czvf", tempBackupFile.absolutePath, "-C", targetDir.absolutePath, ".")
            pb.redirectErrorStream(true)
            val proc = pb.start()

            val reader = proc.inputStream.bufferedReader()
            var compressedFiles = 0
            var lastUpdate = System.currentTimeMillis()

            var line: String? = reader.readLine()
            while (line != null) {
                compressedFiles++
                val now = System.currentTimeMillis()
                if (now - lastUpdate > 100) {
                    lastUpdate = now
                    val fileName = line.removePrefix("./").takeLast(35)
                    val percent = 5 + ((compressedFiles * 45) / 15000).coerceIn(0, 45)
                    onProgress("Compressing: $fileName ($compressedFiles files)", percent)
                }
                line = reader.readLine()
            }
            val exitCode = proc.waitFor()

            if (exitCode != 0 || !tempBackupFile.exists()) {
                onProgress("Native compression code $exitCode, generating stream archive...", 50)
            } else {
                onProgress("Writing backup archive to storage file...", 50)
            }

            if (tempBackupFile.exists() && tempBackupFile.length() > 0) {
                val totalBytes = tempBackupFile.length()
                var bytesWritten = 0L
                val buffer = ByteArray(65536)

                tempBackupFile.inputStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        outputStream.write(buffer, 0, read)
                        bytesWritten += read
                        val percent = 50 + ((bytesWritten * 50) / totalBytes).toInt()
                        onProgress(
                            "Saving backup file (${bytesWritten / (1024 * 1024)} MB)...",
                            percent.coerceIn(50, 99)
                        )
                    }
                }
                outputStream.flush()
                tempBackupFile.delete()
                onProgress("Container export completed successfully!", 100)
                true
            } else {
                onProgress("Failed to create container archive.", -1)
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error exporting container", e)
            onProgress("Export failed: ${e.localizedMessage}", -1)
            false
        }
    }

    suspend fun importContainerFromStream(
        inputStream: java.io.InputStream,
        targetDir: File = rootfsDir,
        containerName: String? = null,
        hostName: String? = null,
        onProgress: suspend (String, Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            onProgress("Reading container archive file...", 10)
            val tempImportFile = File(context.cacheDir, "container_import_temp.tar.gz")
            if (tempImportFile.exists()) tempImportFile.delete()

            var totalBytesRead = 0L
            val buffer = ByteArray(65536)
            FileOutputStream(tempImportFile).use { out ->
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                    totalBytesRead += read
                    onProgress("Reading archive (${totalBytesRead / (1024 * 1024)} MB)...", 25)
                }
            }

            if (!tempImportFile.exists() || tempImportFile.length() == 0L) {
                onProgress("Imported backup file is empty or unreadable.", -1)
                return@withContext false
            }

            onProgress("Clearing active RootFS container...", 35)
            if (targetDir.exists()) {
                targetDir.deleteRecursively()
            }
            targetDir.mkdirs()

            onProgress("Extracting RootFS file system...", 50)
            extractTarGz(tempImportFile, targetDir, onProgress)

            // Fix any un-nested or nested wrapper directory structure (e.g. ubuntu_rootfs/)
            val nestedDir = File(targetDir, "ubuntu_rootfs")
            if (nestedDir.exists() && nestedDir.isDirectory) {
                Log.d(TAG, "Un-nesting backup files from ubuntu_rootfs wrapper...")
                nestedDir.listFiles()?.forEach { child ->
                    val dest = File(targetDir, child.name)
                    if (dest.exists()) dest.deleteRecursively()
                    child.renameTo(dest)
                }
                nestedDir.deleteRecursively()
            }

            onProgress("Configuring DNS resolvers and permissions...", 85)
            if (containerName != null || hostName != null) configureDistroSystemFiles(targetDir, containerName = containerName ?: "RootFS", hostName = hostName)
            else configureDistroSystemFiles(targetDir)

            tempImportFile.delete()
            if (getRootfsVersion(targetDir) == null) {
                writeRootfsVersion(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, targetDir)
            }
            onProgress("Container restored successfully!", 100)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error importing container", e)
            onProgress("Import failed: ${e.localizedMessage}", -1)
            false
        }
    }

    /**
     * Imports a user-supplied `.tar.gz`, `.tar.xz`, or `.tar` rootfs archive into [targetDir],
     * validates it contains a usable shell, detects OS/package-manager metadata, writes
     * container-agnostic host integration files, and optionally configures accounts.
     */
    fun importCustomRootfs(
        archiveUri: android.net.Uri,
        archiveFileName: String,
        archiveSizeBytes: Long,
        targetDir: File,
        containerName: String,
        configureAccounts: Boolean = false,
        rootPassword: String = "root",
        username: String = "user",
        userPassword: String = "user"
    ): Flow<DownloadState> = channelFlow {
        val lowerName = archiveFileName.lowercase()
        val ext = when {
            lowerName.endsWith(".tar.xz") || lowerName.endsWith(".txz") -> "tar.xz"
            lowerName.endsWith(".tar.gz") || lowerName.endsWith(".tgz") -> "tar.gz"
            lowerName.endsWith(".tar") -> "tar"
            else -> "archive"
        }
        val tempArchive = File(context.cacheDir, "custom_rootfs_import_${System.currentTimeMillis()}.$ext")
        val logList = mutableListOf<String>()

        fun emitLog(msg: String) {
            if (logList.size > 500) {
                logList.removeAt(0)
            }
            logList.add(msg)
        }

        try {
            emitLog("Validating archive: $archiveFileName")
            val inputStream = context.contentResolver.openInputStream(archiveUri)
                ?: throw IOException("Unable to open selected archive.")

            inputStream.use { rawStream ->
                val headerBuf = ByteArray(512)
                var headerRead = 0
                while (headerRead < headerBuf.size) {
                    val r = rawStream.read(headerBuf, headerRead, headerBuf.size - headerRead)
                    if (r <= 0) break
                    headerRead += r
                }

                if (headerRead <= 0) {
                    throw IOException("Selected archive file is empty.")
                }

                val format = RootfsArchiveExtractor.detectArchiveFormat(
                    headerBuf.copyOf(headerRead),
                    archiveFileName
                )
                if (format == RootfsArchiveExtractor.ArchiveFormat.UNSUPPORTED) {
                    throw IOException("Unsupported archive format. Please select a .tar.gz, .tar.xz, or .tar Linux rootfs archive.")
                }
                emitLog("Detected archive format: ${format.name}")

                var totalCopied = 0L
                var lastEmitTime = 0L
                val copyBuf = ByteArray(65536)
                FileOutputStream(tempArchive).use { out ->
                    out.write(headerBuf, 0, headerRead)
                    totalCopied += headerRead

                    while (true) {
                        val read = rawStream.read(copyBuf)
                        if (read == -1) break
                        out.write(copyBuf, 0, read)
                        totalCopied += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitTime >= 150L) {
                            lastEmitTime = now
                            if (archiveSizeBytes > 0L) {
                                val pct = ((totalCopied * 100L) / archiveSizeBytes).toInt().coerceIn(0, 100)
                                send(DownloadState.Downloading(totalCopied, archiveSizeBytes, pct))
                            } else {
                                send(
                                    DownloadState.Extracting(
                                        "Copying archive (${totalCopied / (1024 * 1024)} MB)...",
                                        logList.toList()
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (targetDir.exists()) {
                targetDir.deleteRecursively()
            }
            targetDir.mkdirs()

            emitLog("Extracting rootfs archive...")
            send(DownloadState.Extracting("Extracting rootfs archive...", logList.toList()))
            RootfsArchiveExtractor.extractArchive(tempArchive, targetDir) { msg, _ ->
                emitLog(msg)
                send(DownloadState.Extracting(msg, logList.toList()))
            }

            if (!ContainerManager.hasValidGuestShell(targetDir)) {
                throw IOException("The selected archive does not appear to be a valid Linux rootfs (no /bin/sh or /bin/bash found).")
            }

            val detected = CustomRootfsDetector.detect(targetDir)
            emitLog("Detected OS: ${detected.distroName} (${detected.packageManager.displayName}, shell: ${detected.defaultShell})")

            send(DownloadState.Extracting("Configuring host integration files...", logList.toList()))
            configureCustomRootfsSystemFiles(targetDir, containerName)

            if (configureAccounts) {
                send(DownloadState.Extracting("Configuring root & user accounts...", logList.toList()))
                configureCustomRootfsAccounts(
                    targetDir = targetDir,
                    shellBin = detected.defaultShell,
                    rootPassword = rootPassword,
                    username = username,
                    userPassword = userPassword
                ) { line ->
                    emitLog(line)
                    send(DownloadState.Extracting("Configuring accounts: $line", logList.toList()))
                }
            }

            tempArchive.delete()
            writeRootfsVersion(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, targetDir)
            emitLog("Custom rootfs import completed successfully!")
            send(DownloadState.Success(targetDir, logList.toList(), detectedInfo = detected))
        } catch (e: Exception) {
            Log.e(TAG, "Error importing custom rootfs", e)
            try { tempArchive.delete() } catch (_: Exception) {}
            try { if (targetDir.exists()) targetDir.deleteRecursively() } catch (_: Exception) {}
            val errorMsg = "Failed to import custom rootfs: ${e.message ?: e.javaClass.simpleName}"
            emitLog("ERROR: $errorMsg")
            send(DownloadState.Error(errorMsg, logList.toList()))
        }
    }.flowOn(Dispatchers.IO)

    private fun configureCustomRootfsSystemFiles(targetDir: File, containerName: String) {
        val etcDir = File(targetDir, "etc").apply { if (!exists()) mkdirs() }
        val existingHostName = File(etcDir, "hostname").takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotBlank() }
        val hostName = existingHostName ?: ContainerManager.formatContainerHostname(containerName)

        try {
            val hostnameFile = File(etcDir, "hostname")
            try { android.system.Os.remove(hostnameFile.absolutePath) } catch (_: Exception) { hostnameFile.delete() }
            hostnameFile.writeText("$hostName\n")
        } catch (_: Exception) {}

        try {
            val currentDns = getDnsServers(targetDir)
            val resolvConf = File(etcDir, "resolv.conf")
            val dnsContent = currentDns.joinToString("\n") { "nameserver $it" } + "\n"
            try { android.system.Os.remove(resolvConf.absolutePath) } catch (_: Exception) { resolvConf.delete() }
            resolvConf.writeText(dnsContent)
        } catch (_: Exception) {}

        try {
            val hosts = File(etcDir, "hosts")
            try { android.system.Os.remove(hosts.absolutePath) } catch (_: Exception) { hosts.delete() }
            hosts.writeText(
                "127.0.0.1   localhost localhost.localdomain $hostName\n" +
                    "::1         localhost ip6-localhost ip6-loopback\n"
            )
        } catch (_: Exception) {}

        val profileD = File(etcDir, "profile.d").apply { if (!exists()) mkdirs() }
        try {
            val hostnameProfile = File(profileD, "00-hostname.sh")
            try { android.system.Os.remove(hostnameProfile.absolutePath) } catch (_: Exception) { hostnameProfile.delete() }
            hostnameProfile.writeText("export HOSTNAME=\"$hostName\"\n")
        } catch (_: Exception) {}

        try {
            val pathScript = File(profileD, "00-linuxonandroid-path.sh")
            pathScript.writeText("export PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"\n")
            pathScript.setExecutable(true, false)
        } catch (_: Exception) {}

        // Ensure usr/bin exists so ContainerManager.hasDistroMarker recognizes minimal archives.
        File(targetDir, "usr/bin").apply { if (!exists()) mkdirs() }

        val binaryDirs = listOf(
            File(targetDir, "bin"),
            File(targetDir, "sbin"),
            File(targetDir, "usr/bin"),
            File(targetDir, "usr/sbin"),
            File(targetDir, "usr/local/bin"),
            File(targetDir, "usr/local/sbin")
        )
        for (bDir in binaryDirs) {
            if (bDir.exists()) {
                try {
                    bDir.setExecutable(true, false)
                    bDir.setReadable(true, false)
                    bDir.listFiles()?.forEach { binFile ->
                        if (binFile.isFile) {
                            binFile.setExecutable(true, false)
                            binFile.setReadable(true, false)
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    private suspend fun configureCustomRootfsAccounts(
        targetDir: File,
        shellBin: String,
        rootPassword: String,
        username: String,
        userPassword: String,
        onLog: suspend (String) -> Unit
    ) {
        val cleanUsername = username.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifEmpty { "user" }
        val qRootPass = shellSingleQuote(rootPassword)
        val qUserPass = shellSingleQuote(userPassword)
        val qUser = shellSingleQuote(cleanUsername)
        val qShell = shellSingleQuote(shellBin)

        val accountScript = buildString {
            append("export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; ")
            append("if command -v chpasswd >/dev/null 2>&1; then ")
            append("printf 'root:%s\\n' ").append(qRootPass).append(" | chpasswd 2>&1 || true; ")
            append("elif command -v passwd >/dev/null 2>&1; then ")
            append("printf '%s\\n%s\\n' ").append(qRootPass).append(' ').append(qRootPass).append(" | passwd root 2>&1 || true; ")
            append("else echo 'Warning: chpasswd/passwd not found; skipped root password.'; fi; ")
            if (cleanUsername != "root") {
                append("if ! grep -q '^").append(cleanUsername).append(":' /etc/passwd 2>/dev/null; then ")
                append("if command -v useradd >/dev/null 2>&1; then ")
                append("useradd -m -s ").append(qShell).append(' ').append(qUser).append(" 2>&1 || true; ")
                append("elif command -v adduser >/dev/null 2>&1; then ")
                append("adduser -D -s ").append(qShell).append(' ').append(qUser).append(" 2>&1 || ")
                append("adduser --disabled-password --gecos '' --shell ").append(qShell).append(' ').append(qUser).append(" 2>&1 || true; ")
                append("else echo 'Warning: useradd/adduser not found; skipped user creation.'; fi; ")
                append("fi; ")
                append("if grep -q '^").append(cleanUsername).append(":' /etc/passwd 2>/dev/null; then ")
                append("if command -v chpasswd >/dev/null 2>&1; then ")
                append("printf '%s:%s\\n' ").append(qUser).append(' ').append(qUserPass).append(" | chpasswd 2>&1 || true; ")
                append("elif command -v passwd >/dev/null 2>&1; then ")
                append("printf '%s\\n%s\\n' ").append(qUserPass).append(' ').append(qUserPass).append(" | passwd ").append(qUser).append(" 2>&1 || true; ")
                append("fi; ")
                append("for grp in sudo wheel; do ")
                append("if grep -q \"^\${grp}:\" /etc/group 2>/dev/null; then ")
                append("(usermod -aG \"\${grp}\" ").append(qUser).append(" 2>/dev/null || addgroup ").append(qUser).append(" \"\${grp}\" 2>/dev/null || true); ")
                append("fi; done; ")
                append("fi")
            }
        }

        val effectiveScript = "_LOA_RC=0; ( $accountScript ) || _LOA_RC=\$?; " +
            "(gpgconf --homedir /etc/pacman.d/gnupg --kill all 2>/dev/null || true); " +
            "(gpgconf --kill all 2>/dev/null || true); " +
            "(pkill -9 -x gpg-agent 2>/dev/null || true); " +
            "(pkill -9 -x dirmngr 2>/dev/null || true); " +
            "(killall -9 gpg-agent dirmngr 2>/dev/null || true); " +
            "exit \$_LOA_RC"

        try {
            val config = PRootConfig(rootfsDir = targetDir, tmpDir = pRootEngine.tmpDir)
            val cmd = pRootEngine.buildPRootCommand(config = config, command = listOf("/bin/sh", "-c", effectiveScript))
            val pb = ProcessBuilder(cmd)
            pb.directory(targetDir)
            pRootEngine.applyPRootEnvironment(pb.environment())
            pb.redirectErrorStream(true)
            val proc = pb.start()
            try { proc.outputStream.close() } catch (_: Exception) {}

            withTimeoutOrNull(60_000) {
                val reader = proc.inputStream.bufferedReader()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val text = line?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        onLog(text)
                    }
                }
                proc.waitFor()
            }
            try { proc.destroy() } catch (_: Exception) {}
        } catch (e: Exception) {
            onLog("Warning: account setup skipped (${e.message})")
        }
    }

    private fun shellSingleQuote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }

    fun getRootfsVersion(targetDir: File = rootfsDir): RootfsVersionInfo? {
        return RootfsMigrationManager.readVersion(targetDir)
    }

    fun writeRootfsVersion(
        versionCode: Int = BuildConfig.VERSION_CODE,
        versionName: String = BuildConfig.VERSION_NAME,
        targetDir: File = rootfsDir
    ) {
        val existing = getRootfsVersion(targetDir)
        val installedAt = existing?.installedAt ?: System.currentTimeMillis()
        val info = RootfsVersionInfo(
            versionCode = versionCode,
            versionName = versionName,
            installedAt = installedAt,
            lastUpgradedAt = System.currentTimeMillis()
        )
        RootfsMigrationManager.writeVersion(targetDir, info)
    }

    fun isUpgradeAvailable(targetDir: File = rootfsDir): Boolean {
        if (!pRootEngine.isRootfsInstalled(targetDir)) return false
        val currentVersion = getRootfsVersion(targetDir) ?: return false
        return RootfsMigrationManager.hasRootfsImprovements(currentVersion.versionCode, BuildConfig.VERSION_CODE)
    }

    fun upgradeRootfs(targetDir: File = rootfsDir, containerName: String? = null, hostName: String? = null): Flow<UpgradeState> = channelFlow {
        val logList = mutableListOf<String>()
        fun emitLog(msg: String) {
            logList.add(msg)
            Log.d(TAG, "[UpgradeRootfs] $msg")
        }

        if (!pRootEngine.isRootfsInstalled(targetDir)) {
            send(UpgradeState.Error("RootFS is not installed. Nothing to upgrade.", logList.toList()))
            return@channelFlow
        }

        val currentVersion = getRootfsVersion(targetDir) ?: RootfsVersionInfo(
            versionCode = RootfsMigrationManager.LEGACY_VERSION_CODE,
            versionName = RootfsMigrationManager.LEGACY_VERSION_NAME
        )
        val fromVersion = currentVersion.versionCode
        val targetVersion = BuildConfig.VERSION_CODE

        emitLog("Starting RootFS upgrade inspection...")
        emitLog("Installed RootFS Version: ${currentVersion.versionName} (Build $fromVersion)")
        emitLog("Target Application Version: ${BuildConfig.VERSION_NAME} (Build $targetVersion)")

        val pendingMigrations = RootfsMigrationManager.getPendingMigrations(fromVersion, targetVersion)
        if (pendingMigrations.isEmpty()) {
            emitLog("No pending migration patches found. Re-verifying core system configuration files...")
            if (containerName != null || hostName != null) configureDistroSystemFiles(targetDir, containerName = containerName ?: "RootFS", hostName = hostName)
            else configureDistroSystemFiles(targetDir)
            writeRootfsVersion(targetVersion, BuildConfig.VERSION_NAME, targetDir)
            emitLog("RootFS is fully up to date with version ${BuildConfig.VERSION_NAME}!")
            send(UpgradeState.Success(fromVersion, targetVersion, logList.toList()))
            return@channelFlow
        }

        emitLog("Found ${pendingMigrations.size} pending migration patch(es) to apply.")
        send(UpgradeState.Upgrading("Starting upgrade...", logList.toList(), 5))

        for ((index, migration) in pendingMigrations.withIndex()) {
            val stepPercent = 10 + ((index * 80) / pendingMigrations.size)
            emitLog("\n[Step ${index + 1}/${pendingMigrations.size}] ${migration.name} (v${migration.targetVersionCode}):")
            emitLog("  ${migration.description}")
            send(UpgradeState.Upgrading("Applying: ${migration.name}", logList.toList(), stepPercent))

            val success = try {
                migration.execute(pRootEngine, targetDir) { logLine ->
                    emitLog("  -> $logLine")
                }
            } catch (e: Exception) {
                emitLog("ERROR in migration ${migration.name}: ${e.localizedMessage}")
                false
            }

            if (!success) {
                emitLog("Migration failed at step '${migration.name}'.")
                send(UpgradeState.Error("Failed to apply migration '${migration.name}'", logList.toList()))
                return@channelFlow
            }
        }

        emitLog("\nAll migrations applied successfully! Re-verifying system files, DNS, and sudo permissions...")
        if (containerName != null || hostName != null) configureDistroSystemFiles(targetDir, containerName = containerName ?: "RootFS", hostName = hostName)
        else configureDistroSystemFiles(targetDir)
        writeRootfsVersion(targetVersion, BuildConfig.VERSION_NAME, targetDir)
        emitLog("RootFS successfully upgraded to ${BuildConfig.VERSION_NAME} (Build $targetVersion)!")
        send(UpgradeState.Success(fromVersion, targetVersion, logList.toList()))
    }.flowOn(Dispatchers.IO)

    fun getDnsServers(targetDir: File = rootfsDir): List<String> {
        val prefs = context.getSharedPreferences("dns_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getString("dns_servers_csv", null)
        if (!saved.isNullOrBlank()) {
            return saved.split(",").map { it.trim() }.filter { it.isNotBlank() }
        }
        val resolvConf = File(targetDir, "etc/resolv.conf")
        if (resolvConf.exists()) {
            try {
                val servers = resolvConf.readLines()
                    .filter { it.trim().startsWith("nameserver") }
                    .map { it.removePrefix("nameserver").trim() }
                    .filter { it.isNotBlank() && !it.startsWith("127.") && it != "213.186.33.99" }
                if (servers.isNotEmpty()) return servers
            } catch (_: Exception) {}
        }
        return listOf("8.8.8.8", "1.1.1.1", "8.8.4.4")
    }

    fun setDnsServers(servers: List<String>, targetDir: File = rootfsDir): Boolean {
        val cleanList = servers.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanList.isEmpty()) return false
        val prefs = context.getSharedPreferences("dns_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("dns_servers_csv", cleanList.joinToString(",")).apply()

        val etcDir = File(targetDir, "etc").apply { if (!exists()) mkdirs() }
        val resolvConf = File(etcDir, "resolv.conf")
        val content = cleanList.joinToString("\n") { "nameserver $it" } + "\n"
        resolvConf.writeText(content)
        return true
    }
}
