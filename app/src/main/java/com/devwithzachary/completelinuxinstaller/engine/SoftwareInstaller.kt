package com.devwithzachary.completelinuxinstaller.engine

import android.util.Log
import com.devwithzachary.completelinuxinstaller.model.SoftwarePackage
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

sealed class InstallStepState {
    data class Progress(val packageId: String, val logLine: String) : InstallStepState()
    data class Success(val packageId: String, val notes: String?) : InstallStepState()
    data class Error(val packageId: String, val errorMessage: String) : InstallStepState()
}

class SoftwareInstaller(private val pRootEngine: PRootEngine) {

    companion object {
        private const val TAG = "SoftwareInstaller"
    }

    fun installPackage(
        pkg: SoftwarePackage,
        targetDir: java.io.File = pRootEngine.rootfsDir,
        distroDef: com.devwithzachary.completelinuxinstaller.model.DistroDefinition? = null,
        sshPort: Int = 2222
    ): Flow<InstallStepState> {
        val effectiveCommand = distroDef?.getSoftwarePackageInstallCommand(pkg.id, sshPort) ?: pkg.installCommand
        return executePackageCommand(
            pkg = pkg,
            effectiveCommand = effectiveCommand,
            actionLabel = "installation",
            targetDir = targetDir,
            distroDef = distroDef,
            isUninstall = false
        )
    }

    fun uninstallPackage(
        pkg: SoftwarePackage,
        targetDir: java.io.File = pRootEngine.rootfsDir,
        distroDef: com.devwithzachary.completelinuxinstaller.model.DistroDefinition? = null
    ): Flow<InstallStepState> {
        val effectiveCommand = distroDef?.getSoftwarePackageUninstallCommand(pkg.id)
            ?: pkg.uninstallCommand.ifBlank {
                com.devwithzachary.completelinuxinstaller.model.DistroCatalog.buildDefaultUninstallCommand(
                    pkg.id,
                    com.devwithzachary.completelinuxinstaller.model.PackageManagerType.APT
                )
            }
        return executePackageCommand(
            pkg = pkg,
            effectiveCommand = effectiveCommand,
            actionLabel = "uninstallation",
            targetDir = targetDir,
            distroDef = distroDef,
            isUninstall = true
        )
    }

    private fun executePackageCommand(
        pkg: SoftwarePackage,
        effectiveCommand: String,
        actionLabel: String,
        targetDir: java.io.File,
        distroDef: com.devwithzachary.completelinuxinstaller.model.DistroDefinition?,
        isUninstall: Boolean
    ): Flow<InstallStepState> = flow {
        emit(InstallStepState.Progress(pkg.id, "Starting $actionLabel of ${pkg.name}..."))
        emit(InstallStepState.Progress(pkg.id, "Executing script: $effectiveCommand"))

        try {
            val policyRcd = java.io.File(targetDir, "usr/sbin/policy-rc.d")
            if (!policyRcd.exists()) {
                try {
                    policyRcd.parentFile?.mkdirs()
                    policyRcd.writeText("#!/bin/sh\nexit 101\n")
                    policyRcd.setExecutable(true, false)
                    policyRcd.setReadable(true, false)
                } catch (_: Exception) {}
            }

            // Clean up legacy systemd-sysusers stub if present: stubbing it to `exit 0` causes
            // Debian/Ubuntu postinst scripts (e.g. polkitd) to skip their `adduser` fallback,
            // leaving system users uncreated and failing dpkg configuration.
            for (sysusersPath in listOf("usr/bin/systemd-sysusers", "bin/systemd-sysusers")) {
                val sysusersFile = java.io.File(targetDir, sysusersPath)
                try {
                    if (sysusersFile.exists() && sysusersFile.length() <= 64 &&
                        sysusersFile.readText().trim() == "#!/bin/sh\nexit 0"
                    ) {
                        sysusersFile.delete()
                    }
                } catch (_: Exception) {}
            }

            val systemdStubs = listOf(
                "usr/bin/systemd-tmpfiles",
                "usr/bin/systemd-detect-virt"
            )
            for (stubPath in systemdStubs) {
                val stubFile = java.io.File(targetDir, stubPath)
                if (!stubFile.exists()) {
                    try {
                        stubFile.parentFile?.mkdirs()
                        stubFile.writeText("#!/bin/sh\nexit 0\n")
                        stubFile.setExecutable(true, false)
                        stubFile.setReadable(true, false)
                    } catch (_: Exception) {}
                }
            }

            val dpkgPreconfigure = java.io.File(targetDir, "usr/sbin/dpkg-preconfigure")
            if (!dpkgPreconfigure.exists()) {
                try {
                    dpkgPreconfigure.parentFile?.mkdirs()
                    dpkgPreconfigure.writeText("#!/bin/sh\nexit 0\n")
                    dpkgPreconfigure.setExecutable(true, false)
                    dpkgPreconfigure.setReadable(true, false)
                } catch (_: Exception) {}
            }

            val isApt = (distroDef?.packageManager == com.devwithzachary.completelinuxinstaller.model.PackageManagerType.APT) || (distroDef == null)
            if (isApt) {
                PRootEngine.healUbuntuRustCoreutilsSymlinks(targetDir)
            }
            val postSudoFix = "chown -R 0:0 /etc/sudoers /etc/sudoers.d /etc/sudo.conf /usr/bin/sudo /usr/lib/sudo 2>/dev/null || true; chmod 4755 /usr/bin/sudo 2>/dev/null || true; chmod 0440 /etc/sudoers /etc/sudoers.d/* 2>/dev/null || true"
            val daemonCleanup = "(gpgconf --homedir /etc/pacman.d/gnupg --kill all 2>/dev/null || true); " +
                "(gpgconf --kill all 2>/dev/null || true); " +
                "(pkill -9 -x gpg-agent 2>/dev/null || true); " +
                "(pkill -9 -x dirmngr 2>/dev/null || true); " +
                "(killall -9 gpg-agent dirmngr 2>/dev/null || true)"
            val ubuntuGnuCoreutilsFix = "if dpkg-query -W -f='\${Status}' coreutils-from-uutils 2>/dev/null | grep -q 'install ok installed'; then apt-get update -qq 2>/dev/null; apt-get install -y --no-install-recommends --allow-remove-essential -o APT::Sandbox::User=root -o Dpkg::Options::=\"--force-unsafe-io\" -o Dpkg::Options::=\"--force-overwrite\" -o Dpkg::Options::=\"--force-confdef\" -o Dpkg::Options::=\"--force-confold\" coreutils-from-gnu coreutils-from-uutils- 2>/dev/null || true; fi; "
            val sanitizedCommand = if (isApt) {
                "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; " +
                        "chmod 755 /usr /usr/local /usr/bin /usr/sbin /etc 2>/dev/null; " +
                        "chmod -R 755 /usr/lib/cargo /usr/libexec 2>/dev/null; " +
                        "chmod -R 777 /var/lib/dpkg /var/cache /tmp /var/tmp /.l2s 2>/dev/null; " +
                        "rm -rf /var/lib/dpkg/*-old /var/lib/dpkg/*-new /var/lib/dpkg/lock* /usr/bin/*.dpkg-new /usr/lib/*.dpkg-new 2>/dev/null; " +
                        "mkdir -p /etc/dpkg/dpkg.cfg.d && echo force-unsafe-io > /etc/dpkg/dpkg.cfg.d/00-linuxonandroid && echo force-overwrite >> /etc/dpkg/dpkg.cfg.d/00-linuxonandroid && echo force-confold >> /etc/dpkg/dpkg.cfg.d/00-linuxonandroid && echo force-confdef >> /etc/dpkg/dpkg.cfg.d/00-linuxonandroid; " +
                        "mkdir -p /etc/apt/apt.conf.d && echo 'APT::Sandbox::User \"root\";' > /etc/apt/apt.conf.d/99linuxonandroid && echo 'APT::Sandbox::Seccomp \"false\";' >> /etc/apt/apt.conf.d/99linuxonandroid && echo 'Acquire::http::Pipeline-Depth \"0\";' >> /etc/apt/apt.conf.d/99linuxonandroid && echo 'Acquire::http::No-Cache \"true\";' >> /etc/apt/apt.conf.d/99linuxonandroid && echo 'Acquire::PDiffs \"false\";' >> /etc/apt/apt.conf.d/99linuxonandroid && echo 'Acquire::ForceIPv4 \"true\";' >> /etc/apt/apt.conf.d/99linuxonandroid; " +
                        "chmod 666 /var/lib/dpkg/status* 2>/dev/null; " +
                        ubuntuGnuCoreutilsFix +
                        "_LOA_ERR=0; ( " + effectiveCommand + " ) || _LOA_ERR=\$?; " +
                        postSudoFix + "; " + daemonCleanup + "; exit \$_LOA_ERR;"
            } else {
                "export PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin; " +
                        "chmod 755 /usr /usr/local /usr/bin /usr/sbin /etc 2>/dev/null; " +
                        "chmod -R 755 /usr/lib/cargo /usr/libexec 2>/dev/null; " +
                        "mkdir -p /etc/sudoers.d /etc/pam.d /tmp 2>/dev/null; " +
                        "_LOA_ERR=0; ( " + effectiveCommand + " ) || _LOA_ERR=\$?; " +
                        postSudoFix + "; " + daemonCleanup + "; exit \$_LOA_ERR;"
            }

            val shellPath = when {
                java.io.File(targetDir, "usr/bin/dash").exists() || java.io.File(targetDir, "bin/dash").exists() -> "/usr/bin/dash"
                java.io.File(targetDir, "usr/bin/bash").exists() || java.io.File(targetDir, "bin/bash").exists() -> "/bin/bash"
                else -> "/bin/sh"
            }

            val cmd = pRootEngine.buildPRootCommand(
                config = PRootConfig(rootfsDir = targetDir, tmpDir = pRootEngine.tmpDir),
                command = listOf(shellPath, "-c", sanitizedCommand)
            )

            val pb = ProcessBuilder(cmd)
            pb.directory(targetDir)
            
            val env = pb.environment()
            pRootEngine.applyPRootEnvironment(env, targetRootfs = targetDir)
            env["PROOT_FORCE_SETID"] = "1"
            env["PROOT_LINK2SYMLINK"] = "1"
            env["HOSTNAME"] = ContainerManager.formatContainerHostname(distroDef?.name ?: "Linux")
            env["TMPDIR"] = "/tmp"
            env["TMP"] = "/tmp"
            env["DEBIAN_FRONTEND"] = "noninteractive"
            env["DEBIAN_PRIORITY"] = "critical"
            env["UCF_FORCE_CONFFOLD"] = "1"
            env["NEEDRESTART_MODE"] = "a"
            env["PYTHONUNBUFFERED"] = "1"
            env["LOA_NO_INITD_AUTOSTART"] = "1"

            pb.redirectErrorStream(true)
            val process = pb.start()

            // Close stdin immediately so subprocesses don't wait for input on interactive prompts
            try {
                process.outputStream.close()
            } catch (_: Exception) {}

            val reader = BufferedReader(InputStreamReader(process.inputStream))
            var line: String?

            while (reader.readLine().also { line = it } != null) {
                val currentLine = line ?: break
                Log.d(TAG, "[Install ${pkg.id}] $currentLine")
                emit(InstallStepState.Progress(pkg.id, currentLine))
            }

            val exitCode = process.waitFor()
            reader.close()

            if (exitCode == 0) {
                if (isUninstall) {
                    RootfsMigrationManager.removePackageVersion(targetDir, pkg.id)
                    emit(InstallStepState.Progress(pkg.id, "Uninstallation completed successfully!"))
                    emit(InstallStepState.Success(pkg.id, null))
                } else {
                    val effectiveVersion = distroDef?.getSoftwarePackageVersion(pkg.id) ?: pkg.version
                    RootfsMigrationManager.writePackageVersion(targetDir, pkg.id, effectiveVersion)
                    emit(InstallStepState.Progress(pkg.id, "Installation completed successfully!"))
                    emit(InstallStepState.Success(pkg.id, pkg.postInstallNotes))
                }
            } else {
                emit(InstallStepState.Progress(pkg.id, "Process finished with exit code $exitCode"))
                emit(InstallStepState.Error(pkg.id, "${actionLabel.replaceFirstChar { it.uppercase() }} failed with exit code $exitCode. See terminal logs."))
            }

        } catch (e: Exception) {
            Log.e(TAG, "Failed $actionLabel for package ${pkg.id}", e)
            emit(InstallStepState.Error(pkg.id, e.localizedMessage ?: "Unknown $actionLabel error"))
        }
    }.flowOn(Dispatchers.IO)
}
