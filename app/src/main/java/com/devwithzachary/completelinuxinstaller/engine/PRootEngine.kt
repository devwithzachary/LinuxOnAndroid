package com.devwithzachary.completelinuxinstaller.engine

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Looper
import android.util.Log
import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopConfigHelper
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PRootConfig(
    val rootfsDir: File,
    val tmpDir: File,
    val bindSdCard: Boolean = true,
    val externalDirectory: File? = null,
    val workingDir: String = "/root",
    val defaultShell: String = "/bin/bash"
)

class PRootEngine(val context: Context) {

    companion object {
        private const val TAG = "PRootEngine"
        private const val PROOT_BIN_NAME = "proot"
        private const val RUNTIME_PREFS_NAME = "proot_runtime_prefs"
        private const val SECCOMP_PREF_KEY_PREFIX = "seccomp_supported_"

        /**
         * Resolves the guest path to `su` using guest-aware symlink checking, or `null` if absent.
         */
        internal fun resolveSuBinary(targetRootfs: File): String? = when {
            ContainerManager.fileOrGuestSymlinkExists(targetRootfs, "usr/bin/su") -> "/usr/bin/su"
            ContainerManager.fileOrGuestSymlinkExists(targetRootfs, "bin/su") -> "/bin/su"
            else -> null
        }

        /**
         * Builds the effective shell command for a PRoot invocation, falling back to the guest shell
         * directly when `su` is unavailable so PRoot does not fail with `'/bin/su' not found`.
         */
        internal fun resolveEffectiveShellCommand(
            targetRootfs: File,
            targetUser: String?,
            command: List<String>,
            guestShell: String,
            isValidShell: (String) -> Boolean
        ): List<String> {
            return if (targetUser != null && targetUser != "root") {
                val requestedShell = command.firstOrNull()?.takeIf {
                    it.startsWith("/") && isValidShell(it)
                }
                val shellToUse = requestedShell ?: guestShell
                val suBin = resolveSuBinary(targetRootfs)
                if (suBin != null) {
                    listOf(suBin, "-s", shellToUse, "-", targetUser)
                } else {
                    listOf(shellToUse)
                }
            } else if (command.isNotEmpty() && command[0].startsWith("/") && !isValidShell(command[0])) {
                listOf(guestShell) + command.drop(1)
            } else {
                command
            }
        }

        internal fun parseSupplementaryGids(procStatusText: String): List<Int> {
            val groupsLine = procStatusText.lineSequence()
                .firstOrNull { it.startsWith("Groups:") }
                ?: return emptyList()
            return groupsLine.removePrefix("Groups:")
                .trim()
                .split(Regex("\\s+"))
                .mapNotNull { it.toIntOrNull() }
                .filter { it > 0 }
                .distinct()
        }

        internal fun readHostSupplementaryGids(): List<Int> {
            return try {
                val statusFile = File("/proc/self/status")
                if (!statusFile.exists()) emptyList() else parseSupplementaryGids(statusFile.readText())
            } catch (_: Throwable) {
                emptyList()
            }
        }

        /**
         * PRoot `-0` spoofs `uid=0`/`gid=0`, but `/proc/self/status` `Groups:` / `getgroups()`
         * still exposes Android's host supplementary GIDs (such as `3003` inet, `9997` everybody,
         * and per-app `20xxx`/`50xxx`). Appending missing GIDs to `/etc/group` prevents guest
         * login shells (`groups` in `/etc/bash.bashrc` or `id`) from printing
         * `cannot find name for group ID ...`.
         */
        internal fun ensureAndroidSupplementaryGroups(
            targetRootfs: File,
            hostGids: Collection<Int> = readHostSupplementaryGids()
        ): Int {
            val gids = hostGids.filter { it > 0 }.distinct()
            if (gids.isEmpty()) return 0

            val etcGroup = File(targetRootfs, "etc/group")
            if (!etcGroup.exists() || !etcGroup.isFile) return 0

            return try {
                val existingContent = etcGroup.readText()
                val existingNames = HashSet<String>()
                val existingGids = HashSet<Int>()
                existingContent.lineSequence().forEach { line ->
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
                    val parts = trimmed.split(":")
                    if (parts.size >= 3) {
                        existingNames.add(parts[0])
                        parts[2].toIntOrNull()?.let { existingGids.add(it) }
                    }
                }

                val additions = StringBuilder()
                var addedCount = 0
                for (gid in gids) {
                    if (gid in existingGids) continue
                    val preferredName = when (gid) {
                        3003 -> "aid_inet"
                        3004 -> "aid_net_raw"
                        3005 -> "aid_net_admin"
                        9997 -> "aid_everybody"
                        else -> "aid_$gid"
                    }
                    val groupName = if (preferredName !in existingNames) {
                        preferredName
                    } else {
                        "aid_gid_$gid"
                    }
                    if (groupName in existingNames) continue
                    existingNames.add(groupName)
                    existingGids.add(gid)
                    additions.append(groupName).append(":x:").append(gid).append(":\n")
                    addedCount++
                }

                if (addedCount > 0) {
                    val prefix = if (existingContent.isNotEmpty() && !existingContent.endsWith("\n")) "\n" else ""
                    etcGroup.appendText(prefix + additions.toString())
                }
                addedCount
            } catch (_: Throwable) {
                0
            }
        }

        /**
         * Ubuntu 26.04 switched default coreutils to Rust (`uutils`), which rejects PRoot's
         * `--link2symlink` (`.l2s.*`) hardlink paths with `Security violation`. When GNU
         * replacements (`gnu<util>`) exist in `/usr/bin`, repoint Rust/l2s coreutils symlinks
         * to their GNU counterparts so `dpkg` and shell scripts keep working.
         */
        internal fun healUbuntuRustCoreutilsSymlinks(targetRootfs: File): Int {
            val usrBin = File(targetRootfs, "usr/bin")
            if (!usrBin.exists() || !usrBin.isDirectory) return 0
            val files = usrBin.listFiles() ?: return 0
            var healed = 0
            for (gnuFile in files) {
                val name = gnuFile.name
                if (!name.startsWith("gnu") || name.length <= 3) continue
                if (gnuFile.isDirectory) continue
                val utilName = name.removePrefix("gnu")
                val utilFile = File(usrBin, utilName)
                val linkTarget = readSymlinkTarget(utilFile) ?: continue
                val pointsToRustCoreutils = linkTarget.contains("cargo/bin/coreutils") ||
                    linkTarget.contains("uutils") ||
                    (linkTarget.contains(".l2s.") && linkTarget.contains("coreutils"))
                if (!pointsToRustCoreutils) continue

                if (replaceWithRelativeSymlink(utilFile, name)) {
                    healed++
                }
            }
            return healed
        }

        private fun readSymlinkTarget(file: File): String? {
            return try {
                val path = file.toPath()
                if (java.nio.file.Files.isSymbolicLink(path)) {
                    java.nio.file.Files.readSymbolicLink(path).toString()
                } else {
                    null
                }
            } catch (_: Throwable) {
                try {
                    android.system.Os.readlink(file.absolutePath)
                } catch (_: Throwable) {
                    null
                }
            }
        }

        private fun replaceWithRelativeSymlink(linkFile: File, targetName: String): Boolean {
            return try {
                val path = linkFile.toPath()
                java.nio.file.Files.deleteIfExists(path)
                java.nio.file.Files.createSymbolicLink(path, java.nio.file.Paths.get(targetName))
                true
            } catch (_: Throwable) {
                try {
                    linkFile.delete()
                    android.system.Os.symlink(targetName, linkFile.absolutePath)
                    true
                } catch (_: Throwable) {
                    false
                }
            }
        }
    }

    private val filesDir: File get() = context.filesDir
    private val binDir: File get() = File(filesDir, "bin").apply { if (!exists()) mkdirs() }
    val rootfsDir: File get() {
        val legacy = File(filesDir, "ubuntu_rootfs")
        if (ContainerManager.isRealRootfs(legacy)) {
            return legacy
        }
        val containersDir = File(filesDir, "containers")
        if (containersDir.exists() && containersDir.isDirectory) {
            val prefs = context.getSharedPreferences("containers_prefs", Context.MODE_PRIVATE)
            val defaultId = prefs.getString("default_container_id", null)
            if (defaultId != null) {
                val defaultDir = File(containersDir, defaultId)
                val defaultRootfs = File(defaultDir, "rootfs")
                if (ContainerManager.isRealRootfs(defaultRootfs)) return defaultRootfs
                if (ContainerManager.isRealRootfs(defaultDir)) return defaultDir
            }
            val subdirs = containersDir.listFiles()
            if (subdirs != null) {
                for (sub in subdirs) {
                    val candidate = File(sub, "rootfs")
                    if (ContainerManager.isRealRootfs(candidate)) return candidate
                    if (ContainerManager.isRealRootfs(sub)) return sub
                }
            }
        }
        return legacy
    }

    val tmpDir: File get() = File(filesDir, "tmp").apply { if (!exists()) mkdirs() }
    val prootBinary: File get() {
        val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
        val libProot = File(nativeLibDir, "libproot.so")
        if (libProot.exists() && libProot.length() > 0L) {
            return libProot
        }
        val downloadedProot = File(binDir, "proot.native")
        if (downloadedProot.exists() && downloadedProot.length() > 0L) {
            return downloadedProot
        }
        return File(binDir, PROOT_BIN_NAME)
    }

    fun isRootfsInstalled(dir: File = rootfsDir): Boolean {
        if (ContainerManager.isRealRootfs(dir)) return true
        if (dir == rootfsDir) {
            val containersDir = File(filesDir, "containers")
            if (containersDir.exists() && containersDir.isDirectory) {
                val subdirs = containersDir.listFiles()
                if (subdirs != null) {
                    for (sub in subdirs) {
                        if (ContainerManager.isRealRootfs(sub) || ContainerManager.isRealRootfs(File(sub, "rootfs"))) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    suspend fun ensurePRootExecutable(): File = withContext(Dispatchers.IO) {
        val oldProot = File(binDir, "proot")
        if (oldProot.exists()) {
            oldProot.delete()
        }
        val prootExec = prootBinary
        Log.d(TAG, "Using bundled native library proot executable at: ${prootExec.absolutePath}")
        return@withContext prootExec
    }

    private fun addBindMount(cmdList: MutableList<String>, path: String) {
        val file = File(path)
        if (file.exists()) {
            cmdList.add("-b")
            cmdList.add(file.absolutePath)
        }
    }

    private fun ensureFakeProcFiles(): File {
        val fakeProcDir = File(filesDir, "fake_proc").apply { if (!exists()) mkdirs() }
        val numCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val statFile = File(fakeProcDir, "stat")
        val statContent = buildString {
            appendLine("cpu  2000 0 2000 200000 0 0 0 0 0 0")
            for (i in 0 until numCores) {
                appendLine("cpu$i ${2000 / numCores} 0 ${2000 / numCores} ${200000 / numCores} 0 0 0 0 0 0")
            }
            appendLine("intr 1000 0 0")
            appendLine("ctxt 5000")
            appendLine("btime ${System.currentTimeMillis() / 1000 - 86400}")
            appendLine("processes 1000")
            appendLine("procs_running 1")
            appendLine("procs_blocked 0")
            appendLine("softirq 1000 0 0 0 0 0 0 0 0 0")
        }
        statFile.writeText(statContent)

        val versionFile = File(fakeProcDir, "version")
        if (!versionFile.exists() || versionFile.length() == 0L) {
            versionFile.writeText("Linux version 6.1.0-android-proot (gcc version 11.4.0) #1 SMP PREEMPT\n")
        }

        val vmstatFile = File(fakeProcDir, "vmstat")
        if (!vmstatFile.exists() || vmstatFile.length() == 0L) {
            vmstatFile.writeText("nr_free_pages 100000\nnr_alloc_batch 1000\npgpgin 50000\npgpgout 50000\npswpin 0\npswpout 0\n")
        }

        return fakeProcDir
    }

    fun buildPRootCommand(
        config: PRootConfig = PRootConfig(rootfsDir = rootfsDir, tmpDir = tmpDir),
        command: List<String> = listOf("/bin/bash", "-l"),
        loginUser: String? = null,
        candidateShells: List<String>? = null
    ): List<String> {
        val cmdList = mutableListOf<String>()
        val prootExec = prootBinary
        val hostFallbackPath = "${config.rootfsDir.absolutePath}/usr/local/sbin:${config.rootfsDir.absolutePath}/usr/local/bin:${config.rootfsDir.absolutePath}/usr/sbin:${config.rootfsDir.absolutePath}/usr/bin:${config.rootfsDir.absolutePath}/sbin:${config.rootfsDir.absolutePath}/bin:/system/bin"

        val usePRoot = prootExec.exists() && prootExec.length() > 0L

        val targetRootfs = config.rootfsDir
        val targetUser = loginUser?.takeIf { it.isNotBlank() }

        // Heal stale /usr/bin/bash -> /bin/sh symlinks if real GNU bash is present at /bin/bash
        val binBash = File(targetRootfs, "bin/bash")
        val usrBinBash = File(targetRootfs, "usr/bin/bash")
        if (binBash.exists() && binBash.length() > 10000L) {
            try {
                val canonical = if (usrBinBash.exists()) usrBinBash.canonicalPath else ""
                if (!usrBinBash.exists() || canonical.endsWith("/sh") || canonical.endsWith("/busybox")) {
                    usrBinBash.delete()
                    android.system.Os.symlink("/bin/bash", usrBinBash.absolutePath)
                }
            } catch (_: Exception) {}
        }

        fun isValidShell(relPath: String): Boolean {
            val file = File(targetRootfs, relPath.removePrefix("/"))
            if (!ContainerManager.fileOrGuestSymlinkExists(targetRootfs, relPath)) return false
            if (relPath.contains("bash")) {
                try {
                    val canonical = if (file.exists()) file.canonicalPath else ""
                    if (canonical.endsWith("/busybox") || canonical.endsWith("/sh")) {
                        return false
                    }
                } catch (_: Exception) {}
            }
            return true
        }

        val defaultCandidates = candidateShells ?: listOf(
            "/bin/bash",
            "/usr/bin/bash",
            "/bin/dash",
            "/usr/bin/dash",
            "/bin/ash",
            "/usr/bin/ash",
            "/bin/sh",
            "/usr/bin/sh"
        )
        val guestShell = defaultCandidates.firstOrNull { isValidShell(it) } ?: "/bin/sh"

        val etcDir = File(targetRootfs, "etc").apply { if (!exists()) mkdirs() }
        val profileD = File(etcDir, "profile.d").apply { if (!exists()) mkdirs() }
        val pathScript = File(profileD, "00-linuxonandroid-path.sh")
        if (!pathScript.exists() || !pathScript.readText().contains("/usr/sbin")) {
            try {
                pathScript.writeText("export PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"\n")
                pathScript.setExecutable(true, false)
            } catch (_: Exception) {}
        }
        FastfetchConfig.ensureFastfetchConfig(targetRootfs)
        NetworkShims.ensureNetworkShims(targetRootfs, context)
        ensureContainerIntegrity(targetRootfs)
        val loginDefs = File(etcDir, "login.defs")
        if (loginDefs.exists()) {
            try {
                val content = loginDefs.readText()
                if (content.contains("ENV_PATH") && !content.contains("ENV_PATH\tPATH=/usr/local/sbin")) {
                    loginDefs.writeText(content.replace(Regex("ENV_PATH\\s+PATH=[^\n]+"), "ENV_PATH\tPATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"))
                }
            } catch (_: Exception) {}
        }
        val bashrc = File(etcDir, "bash.bashrc")
        if (bashrc.exists()) {
            try {
                val content = bashrc.readText()
                if (!content.contains("/usr/sbin")) {
                    bashrc.appendText("\nexport PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"\n")
                }
            } catch (_: Exception) {}
        }

        val usrLocalBin = File(targetRootfs, "usr/local/bin").apply { if (!exists()) mkdirs() }
        val serviceShim = File(usrLocalBin, "service")
        if (!serviceShim.exists() || serviceShim.length() == 0L) {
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
                            start)
                                sed -i 's/^Subsystem.*sftp/#&/' /etc/ssh/sshd_config 2>/dev/null || true
                                exec /usr/sbin/sshd "${'$'}@"
                                ;;
                            stop) pkill -f sshd ;;
                            status) ps aux | grep -v grep | grep sshd ;;
                        esac
                    fi
                    """.trimIndent() + "\n"
                )
                serviceShim.setExecutable(true, false)
            } catch (_: Exception) {}
        }

        val sshConfigFile = File(targetRootfs, "etc/ssh/sshd_config")
        if (sshConfigFile.exists()) {
            try {
                val content = sshConfigFile.readText()
                if (content.contains(Regex("(?m)^Subsystem\\s+sftp"))) {
                    sshConfigFile.writeText(content.replace(Regex("(?m)^Subsystem\\s+sftp"), "#Subsystem sftp"))
                }
            } catch (_: Exception) {}
        }

        if (File(targetRootfs, "usr/sbin/service").exists() && !File(targetRootfs, "usr/bin/service").exists()) {
            try {
                android.system.Os.symlink(
                    "/usr/sbin/service",
                    File(targetRootfs, "usr/bin/service").absolutePath
                )
            } catch (_: Exception) {
                try {
                    File(targetRootfs, "usr/sbin/service").copyTo(File(targetRootfs, "usr/bin/service"), overwrite = true)
                    File(targetRootfs, "usr/bin/service").setExecutable(true, false)
                } catch (_: Exception) {}
            }
        }

        if (targetUser != null && targetUser != "root") {
            val passwdFile = File(etcDir, "passwd")
            val groupFile = File(etcDir, "group")
            val shadowFile = File(etcDir, "shadow")
            val homeDir = File(targetRootfs, "home/$targetUser").apply { if (!exists()) mkdirs() }
            val passwdContent = if (passwdFile.exists()) try { passwdFile.readText() } catch (_: Exception) { "" } else ""
            if (!passwdContent.lines().any { it.startsWith("$targetUser:") }) {
                try {
                    passwdFile.appendText("$targetUser:x:1000:1000:$targetUser:/home/$targetUser:$guestShell\n")
                    if (!groupFile.exists() || !groupFile.readText().lines().any { it.startsWith("$targetUser:") }) {
                        groupFile.appendText("$targetUser:x:1000:\n")
                    }
                    if (!shadowFile.exists() || !shadowFile.readText().lines().any { it.startsWith("$targetUser:") }) {
                        shadowFile.appendText("$targetUser:*:19700:0:99999:7:::\n")
                    }
                } catch (_: Exception) {}
            }

            val userBashrc = File(homeDir, ".bashrc")
            if (!userBashrc.exists()) {
                try {
                    val skelBashrc = File(targetRootfs, "etc/skel/.bashrc")
                    if (skelBashrc.exists()) {
                        skelBashrc.copyTo(userBashrc, overwrite = true)
                    } else {
                        userBashrc.writeText("export PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"\n")
                    }
                } catch (_: Exception) {}
            }
            if (userBashrc.exists()) {
                try {
                    val content = userBashrc.readText()
                    if (!content.contains("/usr/sbin")) {
                        userBashrc.appendText("\nexport PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"\n")
                    }
                } catch (_: Exception) {}
            }

            val userProfile = File(homeDir, ".profile")
            if (!userProfile.exists()) {
                try {
                    val skelProfile = File(targetRootfs, "etc/skel/.profile")
                    if (skelProfile.exists()) {
                        skelProfile.copyTo(userProfile, overwrite = true)
                    } else {
                        userProfile.writeText("export PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"\n")
                    }
                } catch (_: Exception) {}
            }
            if (userProfile.exists()) {
                try {
                    val content = userProfile.readText()
                    if (!content.contains("/usr/sbin")) {
                        userProfile.appendText("\nexport PATH=\"/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:\$PATH\"\n")
                    }
                } catch (_: Exception) {}
            }
        }

        val suBin = resolveSuBinary(targetRootfs)
        if (targetUser != null && targetUser != "root" && suBin == null) {
            Log.w(TAG, "No su binary found in ${targetRootfs.absolutePath}; launching $guestShell directly instead of failing with /bin/su not found")
        }

        val effectiveCommand = resolveEffectiveShellCommand(
            targetRootfs = targetRootfs,
            targetUser = targetUser,
            command = command,
            guestShell = guestShell,
            isValidShell = ::isValidShell
        )

        val targetWorkDir = if (config.workingDir == "/root" && targetUser != null && targetUser != "root") {
            "/home/$targetUser"
        } else {
            config.workingDir
        }

        if (usePRoot) {
            val workDirFile = File(config.rootfsDir, targetWorkDir.removePrefix("/"))
            if (!workDirFile.exists()) {
                workDirFile.mkdirs()
            }

            cmdList.add(prootExec.absolutePath)
            cmdList.add("-0")
            cmdList.add("-l")
            cmdList.add("-r")
            cmdList.add(config.rootfsDir.absolutePath)

            val mounts = mutableListOf(
                "/proc", "/sys", "/dev", "/dev/pts",
                "/proc/self/fd:/dev/fd",
                "/proc/self/fd/0:/dev/stdin",
                "/proc/self/fd/1:/dev/stdout",
                "/proc/self/fd/2:/dev/stderr",
                "/proc/self:/proc/1"
            )
            val emptySelinuxDir = File(filesDir, "empty_selinux").apply { if (!exists()) mkdirs() }
            if (File("/sys/fs/selinux").exists()) {
                mounts.add("${emptySelinuxDir.absolutePath}:/sys/fs/selinux")
            }
            val devShmDir = File(filesDir, "dev_shm").apply {
                if (!exists()) mkdirs()
                setReadable(true, false)
                setWritable(true, false)
                setExecutable(true, false)
            }
            mounts.add("${devShmDir.absolutePath}:/dev/shm")
            if (config.bindSdCard) {
                val appExternalFilesDir = context.getExternalFilesDir(null)
                val appSdcard = if (appExternalFilesDir != null) {
                    File(appExternalFilesDir, "sdcard").apply { if (!exists()) mkdirs() }
                } else null

                try {
                    File(config.rootfsDir, "sdcard").mkdirs()
                    File(config.rootfsDir, "mnt/sdcard").mkdirs()
                    File(config.rootfsDir, "storage/emulated/0").mkdirs()
                    File(config.rootfsDir, "root/Downloads").mkdirs()
                    File(config.rootfsDir, "sdcard/AppStorage").mkdirs()
                    File(config.rootfsDir, "sdcard/Download").mkdirs()
                    File(config.rootfsDir, "sdcard/Documents").mkdirs()
                } catch (_: Exception) {}

                if (appSdcard != null) {
                    mounts.add("${appSdcard.absolutePath}:/sdcard")
                    mounts.add("${appSdcard.absolutePath}:/mnt/sdcard")
                } else if (appExternalFilesDir != null) {
                    mounts.add("${appExternalFilesDir.absolutePath}:/sdcard")
                    mounts.add("${appExternalFilesDir.absolutePath}:/mnt/sdcard")
                }

                val hostSdcard = Environment.getExternalStorageDirectory()
                if (hostSdcard.exists()) {
                    mounts.add("${hostSdcard.absolutePath}:/storage/emulated/0")
                }

                val downloadsHost = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (downloadsHost.exists()) {
                    mounts.add("${downloadsHost.absolutePath}:/root/Downloads")
                    mounts.add("${downloadsHost.absolutePath}:/sdcard/Download")
                }

                val documentsHost = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
                if (documentsHost.exists()) {
                    mounts.add("${documentsHost.absolutePath}:/sdcard/Documents")
                }

                if (appExternalFilesDir != null) {
                    mounts.add("${appExternalFilesDir.absolutePath}:/sdcard/AppStorage")
                }
                val storageDir = File("/storage")
                if (storageDir.exists()) {
                    mounts.add("/storage")
                }
            }

            // Auto-mount container's dedicated external files directory at /external
            val effectiveExternalDir = config.externalDirectory ?: run {
                try {
                    val cm = ContainerManager(context)
                    val container = cm.containers.value.find { it.rootDirPath == config.rootfsDir.absolutePath }
                    if (container != null && container.externalFolderName.isNotBlank()) {
                        container.getExternalDirectory(context)
                    } else null
                } catch (_: Exception) { null }
            }
            if (effectiveExternalDir != null && effectiveExternalDir.exists()) {
                val guestExternal = File(config.rootfsDir, "external")
                if (!guestExternal.exists()) {
                    try { guestExternal.mkdirs() } catch (_: Exception) {}
                }
                mounts.add("${effectiveExternalDir.absolutePath}:/external")
            }

            for (m in mounts) {
                if (m.contains(":")) {
                    val parts = m.split(":", limit = 2)
                    val hostPath = parts[0].trim()
                    val guestPath = parts[1].trim()
                    val hostFile = File(hostPath)
                    // If host directory does not exist, attempt to create it if within external storage
                    if (!hostFile.exists() && (hostPath.startsWith("/sdcard") || hostPath.startsWith("/storage"))) {
                        try { hostFile.mkdirs() } catch (_: Exception) {}
                    }
                    if (hostFile.exists()) {
                        // Ensure guest mountpoint exists inside rootfs to prevent PRoot ENOENT startup errors
                        val guestMountpoint = File(config.rootfsDir, guestPath.removePrefix("/"))
                        if (!guestMountpoint.exists()) {
                            try { guestMountpoint.mkdirs() } catch (_: Exception) {}
                        }
                        cmdList.add("-b")
                        cmdList.add("$hostPath:$guestPath")
                    } else {
                        Log.w(TAG, "Skipping custom bind mount; host path does not exist: $hostPath")
                    }
                } else {
                    addBindMount(cmdList, m)
                }
            }

            val nativeLibDir = File(context.applicationInfo.nativeLibraryDir)
            if (nativeLibDir.exists()) {
                addBindMount(cmdList, nativeLibDir.absolutePath)
                val loaderFile = File(nativeLibDir, "libproot_loader.so")
                if (loaderFile.exists() && loaderFile.length() > 0L) {
                    try {
                        val guestUsrLocalLib = File(config.rootfsDir, "usr/local/lib").apply { mkdirs() }
                        val guestLoader = File(guestUsrLocalLib, "libproot_loader.so")
                        if (!guestLoader.exists() || guestLoader.length() != loaderFile.length()) {
                            loaderFile.copyTo(guestLoader, overwrite = true)
                            guestLoader.setExecutable(true, false)
                            guestLoader.setReadable(true, false)
                        }
                    } catch (_: Exception) {}
                }
            }

            // Bind-mount synthetic /proc files to bypass Android 10+ SELinux restrictions for htop/top/free
            val fakeProcDir = ensureFakeProcFiles()
            val fakeStat = File(fakeProcDir, "stat")
            if (fakeStat.exists()) {
                cmdList.add("-b")
                cmdList.add("${fakeStat.absolutePath}:/proc/stat")
            }
            val fakeVersion = File(fakeProcDir, "version")
            if (fakeVersion.exists()) {
                cmdList.add("-b")
                cmdList.add("${fakeVersion.absolutePath}:/proc/version")
            }
            val fakeVmstat = File(fakeProcDir, "vmstat")
            if (fakeVmstat.exists()) {
                cmdList.add("-b")
                cmdList.add("${fakeVmstat.absolutePath}:/proc/vmstat")
            }

            if (config.tmpDir.exists()) {
                cmdList.add("-b")
                cmdList.add("${config.tmpDir.absolutePath}:/tmp")
            }

            val hostCache = context.cacheDir
            if (hostCache.exists()) {
                cmdList.add("-b")
                cmdList.add(hostCache.absolutePath)
            }

            val l2sDir = File(filesDir, "l2s").apply { mkdirs() }
            if (l2sDir.exists()) {
                cmdList.add("-b")
                cmdList.add(l2sDir.absolutePath)
                val dataDataL2s = File(l2sDir.absolutePath.replace("/data/user/0/", "/data/data/"))
                if (dataDataL2s.exists() && dataDataL2s.absolutePath != l2sDir.absolutePath) {
                    cmdList.add("-b")
                    cmdList.add(dataDataL2s.absolutePath)
                }
                val user0L2s = File(l2sDir.absolutePath.replace("/data/data/", "/data/user/0/"))
                if (user0L2s.exists() && user0L2s.absolutePath != l2sDir.absolutePath) {
                    cmdList.add("-b")
                    cmdList.add(user0L2s.absolutePath)
                }
            }

            cmdList.add("-w")
            cmdList.add(targetWorkDir)

            cmdList.addAll(effectiveCommand)
        } else {
            cmdList.add("/system/bin/sh")
            cmdList.add("-c")
            val execCmd = if (command.size >= 3 && (command[0] == "/bin/sh" || command[0] == "/bin/bash") && command[1] == "-c") {
                command[2]
            } else if (command.isNotEmpty()) {
                command.joinToString(" ")
            } else {
                "/system/bin/sh"
            }
            val userHomeDir = if (targetUser != null && targetUser != "root") "/home/$targetUser" else config.workingDir
            val chrootCmd = buildString {
                append("export PROOT_TMP_DIR='${config.tmpDir.absolutePath}'; ")
                append("export PROOT_NO_SECCOMP='1'; ")
                append("export PROOT_FORCE_SETID='1'; ")
                append("export HOME='$userHomeDir'; ")
                append("export PATH='$hostFallbackPath'; ")
                append("export TERM='xterm-256color'; ")
                append("export LANG='C.UTF-8'; ")
                append("export TMPDIR='/tmp'; ")
                append("export TMP='/tmp'; ")
                append("cd '${config.rootfsDir.absolutePath}' 2>/dev/null; ")
                append("exec $execCmd")
            }
            cmdList.add(chrootCmd)
        }

        return cmdList
    }

    @Volatile
    private var cachedSeccompSupported: Boolean? = null
    private val seccompProbeLock = Any()

    private fun seccompPrefKey(): String {
        val fingerprint = try {
            Build.FINGERPRINT?.takeIf { it.isNotBlank() } ?: "unknown"
        } catch (_: Throwable) {
            "unknown"
        }
        return "$SECCOMP_PREF_KEY_PREFIX$fingerprint"
    }

    fun isSeccompAccelerationSupported(targetRootfs: File? = null): Boolean {
        cachedSeccompSupported?.let { return it }

        val prefKey = seccompPrefKey()
        try {
            val prefs = context.getSharedPreferences(RUNTIME_PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.contains(prefKey)) {
                val saved = prefs.getBoolean(prefKey, false)
                cachedSeccompSupported = saved
                return saved
            }
        } catch (_: Throwable) {}

        val isMainThread = try {
            Looper.getMainLooper()?.thread == Thread.currentThread()
        } catch (_: Throwable) {
            false
        }
        if (isMainThread) {
            return false
        }

        synchronized(seccompProbeLock) {
            cachedSeccompSupported?.let { return it }

            val rootfs = targetRootfs ?: rootfsDir
            val proot = prootBinary
            if (!ContainerManager.isRealRootfs(rootfs) || !proot.exists() || !proot.canExecute()) {
                return false
            }

            val nativeLibDir = context.applicationInfo.nativeLibraryDir
            val loaderFile = File(nativeLibDir, "libproot_loader.so")
            val loader32File = File(nativeLibDir, "libproot_loader32.so")
            val l2sDir = File(filesDir, "l2s").apply { mkdirs() }

            val supported = try {
                val cmd = listOf(
                    proot.absolutePath,
                    "-0",
                    "-l",
                    "-r",
                    rootfs.absolutePath,
                    "-b",
                    "/proc",
                    "-b",
                    "/dev",
                    "-w",
                    "/root",
                    "/bin/sh",
                    "-c",
                    "true && [ -d /etc ]"
                )
                val pb = ProcessBuilder(cmd)
                pb.directory(tmpDir)
                val env = pb.environment()
                env.remove("PROOT_NO_SECCOMP")
                env["LD_LIBRARY_PATH"] = nativeLibDir
                env["PROOT_TMP_DIR"] = tmpDir.absolutePath
                env["PROOT_L2S_DIR"] = l2sDir.absolutePath
                env["PROOT_FORCE_SETID"] = "1"
                env["PROOT_LINK2SYMLINK"] = "1"
                if (loaderFile.exists() && loaderFile.length() > 0L) {
                    env["PROOT_LOADER"] = loaderFile.absolutePath
                }
                if (loader32File.exists() && loader32File.length() > 0L) {
                    env["PROOT_LOADER32"] = loader32File.absolutePath
                }
                pb.redirectErrorStream(true)
                val proc = pb.start()
                try { proc.outputStream.close() } catch (_: Exception) {}
                val finished = proc.waitFor(3, TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    false
                } else {
                    proc.exitValue() == 0
                }
            } catch (t: Throwable) {
                Log.w(TAG, "PRoot seccomp-bpf probe failed; falling back to PROOT_NO_SECCOMP=1", t)
                false
            }

            cachedSeccompSupported = supported
            try {
                context.getSharedPreferences(RUNTIME_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(prefKey, supported)
                    .apply()
            } catch (_: Throwable) {}
            Log.i(TAG, "PRoot seccomp-bpf acceleration supported=$supported")
            return supported
        }
    }

    fun ensureSeccompProbeCompleted(targetRootfs: File): Boolean {
        return isSeccompAccelerationSupported(targetRootfs)
    }

    fun getEnvironmentVariables(loginUser: String? = null, targetRootfs: File? = null): Map<String, String> {
        val nativeLibDir = context.applicationInfo.nativeLibraryDir
        val loaderFile = File(nativeLibDir, "libproot_loader.so")
        val loader32File = File(nativeLibDir, "libproot_loader32.so")
        val l2sDir = File(filesDir, "l2s").apply {
            mkdirs()
            try {
                setWritable(true, false)
                setReadable(true, false)
                setExecutable(true, false)
            } catch (_: Exception) {}
        }

        val guestPath = "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
        val targetUser = loginUser?.takeIf { it.isNotBlank() } ?: "root"
        val userHome = if (targetUser == "root") "/root" else "/home/$targetUser"

        val codename = try {
            val osReleaseFile = File(rootfsDir, "etc/os-release")
            if (osReleaseFile.exists()) {
                val match = Regex("""(?:UBUNTU_CODENAME|VERSION_CODENAME)=["']?([a-zA-Z0-9_-]+)["']?""").find(osReleaseFile.readText())
                match?.groupValues?.get(1) ?: "resolute"
            } else "resolute"
        } catch (_: Exception) {
            "resolute"
        }

        val env = mutableMapOf(
            "LD_LIBRARY_PATH" to nativeLibDir,
            "PROOT_TMP_DIR" to tmpDir.absolutePath,
            "PROOT_L2S_DIR" to l2sDir.absolutePath,
            "PROOT_UNSETENV" to "LD_LIBRARY_PATH:TMPDIR:TMP",
            "PROOT_FORCE_SETID" to "1",
            "PROOT_LINK2SYMLINK" to "1",
            "USER" to targetUser,
            "LOGNAME" to targetUser,
            "HOME" to userHome,
            "PYTHONPATH" to "/usr/lib/python3/dist-packages",
            "PATH" to guestPath,
            "TERM" to "xterm-256color",
            "LANG" to "C.UTF-8",
            "TMPDIR" to "/tmp",
            "TMP" to "/tmp",
            "UBUNTU_CODENAME" to codename,
            "VERSION_CODENAME" to codename,
            "GLYCIN_DISABLE_SANDBOX" to "1",
            "GLYCIN_ENABLE_SANDBOX" to "0",
            "GLYCIN_SANDBOX" to "disable",
            "LIBGL_ALWAYS_SOFTWARE" to "1"
        )

        if (!isSeccompAccelerationSupported(targetRootfs)) {
            env["PROOT_NO_SECCOMP"] = "1"
        }

        if (loaderFile.exists() && loaderFile.length() > 0L) {
            env["PROOT_LOADER"] = loaderFile.absolutePath
        }
        if (loader32File.exists() && loader32File.length() > 0L) {
            env["PROOT_LOADER32"] = loader32File.absolutePath
        }

        return env
    }

    fun applyPRootEnvironment(
        env: MutableMap<String, String>,
        loginUser: String? = null,
        targetRootfs: File? = null
    ) {
        env.remove("LD_PRELOAD")
        env.remove("PROOT_NO_SECCOMP")
        env.putAll(getEnvironmentVariables(loginUser = loginUser, targetRootfs = targetRootfs))
    }

    private fun ensureContainerIntegrity(targetRootfs: File) {
        try {
            healUbuntuRustCoreutilsSymlinks(targetRootfs)
            ensureAndroidSupplementaryGroups(targetRootfs)
            val etcDir = File(targetRootfs, "etc").apply { if (!exists()) mkdirs() }

            // 1. D-Bus Machine ID (must be valid 32-char hex string, not empty or "uninitialized")
            val machineIdFile = File(etcDir, "machine-id")
            val dbusDir = File(targetRootfs, "var/lib/dbus").apply { if (!exists()) mkdirs() }
            val dbusMachineIdFile = File(dbusDir, "machine-id")
            val currentId = if (machineIdFile.exists()) {
                try { machineIdFile.readText().trim() } catch (_: Exception) { "" }
            } else ""
            val isValid = currentId.length == 32 &&
                    currentId != "uninitialized" &&
                    currentId.all { it in "0123456789abcdefABCDEF" }

            val effectiveId = if (isValid) currentId else java.util.UUID.randomUUID().toString().replace("-", "").lowercase()
            if (!isValid) {
                try {
                    machineIdFile.writeText("$effectiveId\n")
                    dbusMachineIdFile.writeText("$effectiveId\n")
                } catch (_: Exception) {}
            } else if (!dbusMachineIdFile.exists() || dbusMachineIdFile.readText().trim() != effectiveId) {
                try {
                    dbusMachineIdFile.writeText("$effectiveId\n")
                } catch (_: Exception) {}
            }

            // 2. Fedora / RPM SELinux configuration and plugin removal (SELinux syscalls fail inside PRoot)
            val selinuxConfigFile = File(targetRootfs, "etc/selinux/config")
            if (!selinuxConfigFile.exists() || !selinuxConfigFile.readText().contains("SELINUX=disabled")) {
                try {
                    selinuxConfigFile.parentFile?.mkdirs()
                    selinuxConfigFile.writeText("SELINUX=disabled\nSELINUXTYPE=targeted\n")
                } catch (_: Exception) {}
            }
            try {
                File(targetRootfs, "sys/fs/selinux").mkdirs()
            } catch (_: Exception) {}

            val selinuxRpmPlugins = listOf(
                File(targetRootfs, "usr/lib64/rpm-plugins/selinux.so"),
                File(targetRootfs, "usr/lib/rpm-plugins/selinux.so")
            )
            for (so in selinuxRpmPlugins) {
                if (so.exists()) {
                    try { so.delete() } catch (_: Exception) {}
                }
            }

            // 3. Bubblewrap (bwrap) bypass shim for Glycin / GTK SVG loaders in PRoot
            val usrBin = File(targetRootfs, "usr/bin")
            val usrLocalBin = File(targetRootfs, "usr/local/bin").apply { if (!exists()) mkdirs() }
            val bwrapFile = File(usrBin, "bwrap")
            val bwrapReal = File(usrBin, "bwrap.real")
            val bwrapLocalFile = File(usrLocalBin, "bwrap")

            if (bwrapFile.exists() && !bwrapReal.exists()) {
                try {
                    if (DesktopConfigHelper.isElfBinary(bwrapFile)) {
                        bwrapFile.renameTo(bwrapReal)
                    }
                } catch (_: Exception) {}
            }

            val bwrapShimScript = """
                #!/bin/sh
                # Bubblewrap bypass shim for PRoot environments
                if [ "${'$'}1" = "--version" ] || [ "${'$'}1" = "-v" ]; then
                    echo "bubblewrap 0.11.0 (PRoot shim)"
                    exit 0
                fi

                while [ ${'$'}# -gt 0 ]; do
                    case "${'$'}1" in
                        --)
                            shift
                            if [ -n "${'$'}1" ]; then
                                exec "${'$'}@"
                            fi
                            exit 0
                            ;;
                        /*|./*)
                            if [ -x "${'$'}1" ] && [ ! -d "${'$'}1" ]; then
                                exec "${'$'}@"
                            fi
                            ;;
                    esac
                    shift
                done
                exit 0
            """.trimIndent() + "\n"

            if (!bwrapLocalFile.exists() || !bwrapLocalFile.readText().contains("Bubblewrap bypass shim")) {
                try {
                    bwrapLocalFile.writeText(bwrapShimScript)
                    bwrapLocalFile.setExecutable(true, false)
                } catch (_: Exception) {}
            }

            if (usrBin.exists() && (!bwrapFile.exists() || !bwrapFile.readText().contains("Bubblewrap bypass shim"))) {
                try {
                    bwrapFile.writeText(bwrapShimScript)
                    bwrapFile.setExecutable(true, false)
                } catch (_: Exception) {}
            }

            // 4. Heal vncserver executable if corrupted, 0-byte, or missing VNC_LOG support
            val usrBinVnc = File(targetRootfs, "usr/bin/vncserver")
            val usrLocalBinVnc = File(targetRootfs, "usr/local/bin/vncserver")
            val binVncContent = try {
                if (usrBinVnc.exists()) usrBinVnc.readText() else ""
            } catch (_: Exception) {
                ""
            }
            val needsVncLogUpgrade = usrBinVnc.exists() &&
                binVncContent.contains("LinuxOnAndroid") &&
                !binVncContent.contains("VNC_LOG=")
            if (needsVncLogUpgrade) {
                try {
                    val updatedWrapper = DesktopConfigHelper.buildVncServerScript()
                    usrBinVnc.writeText(updatedWrapper)
                    usrBinVnc.setExecutable(true, false)
                    if (usrLocalBinVnc.parentFile?.exists() == true) {
                        usrLocalBinVnc.writeText(updatedWrapper)
                        usrLocalBinVnc.setExecutable(true, false)
                    }
                } catch (_: Exception) {}
            } else if (usrLocalBinVnc.exists() && usrLocalBinVnc.length() > 0L && (!usrBinVnc.exists() || usrBinVnc.length() == 0L)) {
                try {
                    usrLocalBinVnc.copyTo(usrBinVnc, overwrite = true)
                    usrBinVnc.setExecutable(true, false)
                } catch (_: Exception) {}
            }

            // 5. VNC xstartup validation: if xstartup exists and lacks sandbox overrides or uses startxfce4, heal it
            val vncXstartup = File(targetRootfs, "etc/vnc/xstartup")
            val hasVnc = vncXstartup.exists() || usrBinVnc.exists() || usrLocalBinVnc.exists()
            if (hasVnc) {
                val content = try { vncXstartup.readText() } catch (_: Exception) { "" }
                if (!content.contains("loa-xstartup-v4") || !content.contains("GLYCIN_DISABLE_SANDBOX") || !content.contains("GLYCIN_SANDBOX=disable") || !content.contains("GIO_USE_VFS=local") || !content.contains("GTK_A11Y=none") || !content.contains("/startup/gpg-agent/enabled") || content.contains("--exit-with-session") || content.contains("exec xfdesktop") || !content.contains("export PATH=") || !content.contains("command -v startxfce4") || !content.contains("xfconfd")) {
                    val standardXstartup = DesktopConfigHelper.buildStandardXstartupScript()

                    try {
                        vncXstartup.parentFile?.mkdirs()
                        vncXstartup.writeText(standardXstartup)
                        vncXstartup.setExecutable(true, false)

                        val x11Session = File(targetRootfs, "etc/X11/Xtigervnc-session")
                        if (x11Session.parentFile?.exists() == true) {
                            x11Session.writeText(standardXstartup)
                            x11Session.setExecutable(true, false)
                        }

                        val rootVncDir = File(targetRootfs, "root/.vnc").apply { if (!exists()) mkdirs() }
                        val rootXstartup = File(rootVncDir, "xstartup")
                        rootXstartup.writeText(standardXstartup)
                        rootXstartup.setExecutable(true, false)

                        val skelVncDir = File(targetRootfs, "etc/skel/.vnc").apply { if (!exists()) mkdirs() }
                        val skelXstartup = File(skelVncDir, "xstartup")
                        skelXstartup.writeText(standardXstartup)
                        skelXstartup.setExecutable(true, false)

                        val homeDir = File(targetRootfs, "home")
                        if (homeDir.exists()) {
                            homeDir.listFiles()?.filter { it.isDirectory }?.forEach { userDir ->
                                val uVncDir = File(userDir, ".vnc").apply { if (!exists()) mkdirs() }
                                val uXstartup = File(uVncDir, "xstartup")
                                uXstartup.writeText(standardXstartup)
                                uXstartup.setExecutable(true, false)
                            }
                        }
                    } catch (_: Exception) {}
                }
            }
        } catch (_: Exception) {}
    }
}
