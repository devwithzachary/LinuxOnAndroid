package com.devwithzachary.completelinuxinstaller.engine

import android.content.Context
import android.util.Log
import com.devwithzachary.completelinuxinstaller.BuildConfig
import com.devwithzachary.completelinuxinstaller.model.ContainerInstance
import com.devwithzachary.completelinuxinstaller.model.DistroCatalog
import com.devwithzachary.completelinuxinstaller.model.PackageManagerType
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class ContainerManager(private val context: Context) {

    companion object {
        private const val TAG = "ContainerManager"
        private const val PREFS_NAME = "containers_prefs"
        private const val KEY_CONTAINERS_JSON = "installed_containers_json"
        private const val KEY_DEFAULT_CONTAINER_ID = "default_container_id"
        const val DEFAULT_CONTAINER_ID = "ubuntu_default"
        const val MAX_HOSTNAME_LENGTH = 63

        fun generateSecurePassword(length: Int = 12): String {
            val chars = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val random = java.security.SecureRandom()
            return (1..length).map { chars[random.nextInt(chars.length)] }.joinToString("")
        }

        @android.annotation.SuppressLint("NewApi")
        fun readSymlinkTarget(file: File): String? {
            try {
                return android.system.Os.readlink(file.absolutePath)
            } catch (_: Throwable) {}
            try {
                val path = file.toPath()
                if (java.nio.file.Files.isSymbolicLink(path)) {
                    return java.nio.file.Files.readSymbolicLink(path).toString()
                }
            } catch (_: Throwable) {}
            return null
        }

        fun fileOrGuestSymlinkExists(dir: File, relPath: String): Boolean {
            val file = File(dir, relPath.removePrefix("/"))
            if (file.exists()) return true
            return try {
                val linkTarget = readSymlinkTarget(file) ?: return false

                val targetFile = if (linkTarget.startsWith("/")) {
                    File(dir, linkTarget.removePrefix("/"))
                } else {
                    File(file.parentFile ?: dir, linkTarget)
                }
                targetFile.exists() || (readSymlinkTarget(targetFile) != null)
            } catch (_: Exception) {
                false
            }
        }

        fun hasValidGuestShell(dir: File): Boolean {
            val candidateShells = listOf(
                "bin/bash",
                "usr/bin/bash",
                "bin/sh",
                "usr/bin/sh",
                "bin/ash",
                "usr/bin/ash",
                "bin/dash",
                "usr/bin/dash",
                "bin/zsh",
                "usr/bin/zsh",
                "bin/busybox",
                "usr/bin/busybox"
            )
            return candidateShells.any { fileOrGuestSymlinkExists(dir, it) }
        }

        fun hasDistroMarker(dir: File): Boolean {
            val candidateMarkers = listOf(
                "etc/os-release",
                "usr/lib/os-release",
                "etc/alpine-release",
                "etc/arch-release",
                "etc/fedora-release",
                "etc/debian_version",
                "etc/issue",
                "sbin/apk",
                "lib/apk",
                "etc/apk",
                "usr/bin/pacman",
                "var/lib/pacman",
                "usr/bin/dnf",
                "etc/dnf",
                "usr/bin/apt",
                "var/lib/dpkg",
                "usr/bin/xbps-install",
                "var/db/xbps",
                "usr/bin",
                "usr/lib"
            )
            return candidateMarkers.any { fileOrGuestSymlinkExists(dir, it) }
        }

        fun isRealRootfs(dir: File): Boolean {
            if (!dir.exists() || !dir.isDirectory) return false
            return hasValidGuestShell(dir) && hasDistroMarker(dir)
        }

        fun formatContainerHostname(containerName: String): String {
            val tokens = containerName.split(Regex("[^a-zA-Z0-9]+")).filter { it.isNotEmpty() }
            val result = tokens.joinToString("") { token ->
                token.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            return result.ifEmpty { "localhost" }.take(MAX_HOSTNAME_LENGTH)
        }

        fun uniqueContainerHostname(containerName: String, existingHostnames: Set<String>): String {
            val base = formatContainerHostname(containerName)
            val taken = existingHostnames.map { it.lowercase() }.toSet()
            if (base.lowercase() !in taken) return base
            var suffix = 2
            while (true) {
                val tag = suffix.toString()
                val candidate = base.take(MAX_HOSTNAME_LENGTH - tag.length) + tag
                if (candidate.lowercase() !in taken) return candidate
                suffix++
            }
        }

        fun renameContainerIn(
            list: List<ContainerInstance>,
            containerId: String,
            newName: String
        ): List<ContainerInstance> {
            val clean = newName.trim()
            if (clean.isEmpty()) return list
            return list.map { if (it.id == containerId) it.copy(name = clean) else it }
        }

        fun formatExternalFolderName(containerName: String, existingFolderNames: Set<String> = emptySet()): String {
            val tokens = containerName.trim().split(Regex("[^a-zA-Z0-9]+")).filter { it.isNotEmpty() }
            val base = if (tokens.isEmpty()) {
                "container"
            } else {
                val first = tokens.first().lowercase()
                val rest = tokens.drop(1).joinToString("") { token ->
                    token.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                }
                (first + rest).ifEmpty { "container" }
            }

            if (!existingFolderNames.contains(base)) {
                return base
            }
            var suffix = 2
            while (existingFolderNames.contains("$base$suffix")) {
                suffix++
            }
            return "$base$suffix"
        }
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val filesDir: File get() = context.filesDir
    val containersBaseDir: File get() = File(filesDir, "containers").apply { if (!exists()) mkdirs() }
    val legacyUbuntuRootfsDir: File get() = File(filesDir, "ubuntu_rootfs")

    private val _containers = MutableStateFlow<List<ContainerInstance>>(emptyList())
    val containers: StateFlow<List<ContainerInstance>> = _containers.asStateFlow()

    private val _defaultContainerId = MutableStateFlow(loadDefaultContainerId())
    val defaultContainerId: StateFlow<String> = _defaultContainerId.asStateFlow()

    init {
        loadAndMigrateContainers()
    }

    private fun loadDefaultContainerId(): String {
        return prefs.getString(KEY_DEFAULT_CONTAINER_ID, DEFAULT_CONTAINER_ID) ?: DEFAULT_CONTAINER_ID
    }

    fun loadAndMigrateContainers() {
        val loaded = loadContainersFromPrefs().toMutableList()
        val assignedFolders = loaded.mapNotNull { it.externalFolderName.takeIf { f -> f.isNotBlank() } }.toMutableSet()

        // Automatic legacy migration:
        // If legacy ubuntu_rootfs exists and contains a real valid installation with an executable shell, register it
        if (legacyUbuntuRootfsDir.exists() && legacyUbuntuRootfsDir.isDirectory) {
            val isRealLegacy = isRealRootfs(legacyUbuntuRootfsDir)
            val alreadyRegistered = loaded.any { it.id == DEFAULT_CONTAINER_ID || it.rootDirPath == legacyUbuntuRootfsDir.absolutePath }
            if (isRealLegacy && !alreadyRegistered) {
                Log.d(TAG, "Discovered legacy rootfs at ${legacyUbuntuRootfsDir.absolutePath}. Registering as $DEFAULT_CONTAINER_ID...")
                val legacyFolder = formatExternalFolderName("Ubuntu 26.04", assignedFolders)
                assignedFolders.add(legacyFolder)
                val legacyContainer = ContainerInstance(
                    id = DEFAULT_CONTAINER_ID,
                    name = "Ubuntu 26.04",
                    distroId = DistroCatalog.UBUNTU_26_04.id,
                    distroName = DistroCatalog.UBUNTU_26_04.name,
                    rootDirPath = legacyUbuntuRootfsDir.absolutePath,
                    installedAt = System.currentTimeMillis(),
                    isDefault = true,
                    storageUsedMb = calculateFastDiskUsageMb(legacyUbuntuRootfsDir),
                    defaultUser = "ubuntu",
                    defaultShell = "/bin/bash",
                    packageManager = PackageManagerType.APT,
                    colorHex = DistroCatalog.UBUNTU_26_04.colorHex,
                    externalFolderName = legacyFolder
                )
                try {
                    legacyContainer.getExternalDirectory(context)
                } catch (_: Exception) {}
                loaded.add(0, legacyContainer)
                saveContainersToPrefs(loaded)
            }
        }

        // Clean up any phantom uninstalled containers (e.g. empty directories without shells)
        // and populate real storage sizes if previously 0
        var needsSave = false
        val now = System.currentTimeMillis()
        val validContainers = loaded.filter { container ->
            val isRecent = (now - container.installedAt) < 30 * 60 * 1000L
            isRealRootfs(container.rootDir) || isRecent
        }.map { container ->
            // Migration for older containers without externalFolderName:
            val containerWithExternal = if (container.externalFolderName.isBlank()) {
                needsSave = true
                val newFolder = formatExternalFolderName(container.name, assignedFolders)
                assignedFolders.add(newFolder)
                container.copy(externalFolderName = newFolder)
            } else {
                container
            }
            try {
                containerWithExternal.getExternalDirectory(context)
            } catch (_: Exception) {}

            // If the container is a real rootfs but is missing the version marker, stamp it with the current app build version
            val versionFile = File(containerWithExternal.rootDir, RootfsMigrationManager.VERSION_FILE_PATH)
            if (!versionFile.exists()) {
                RootfsMigrationManager.writeVersion(
                    containerWithExternal.rootDir,
                    RootfsVersionInfo(
                        versionCode = BuildConfig.VERSION_CODE,
                        versionName = BuildConfig.VERSION_NAME,
                        installedAt = containerWithExternal.installedAt,
                        lastUpgradedAt = System.currentTimeMillis()
                    )
                )
            }
            if (containerWithExternal.storageUsedMb <= 0L) {
                val computed = calculateFastDiskUsageMb(containerWithExternal.rootDir)
                if (computed > 0L) {
                    needsSave = true
                    containerWithExternal.copy(storageUsedMb = computed)
                } else {
                    containerWithExternal
                }
            } else {
                containerWithExternal
            }
        }

        if (validContainers.size != loaded.size || needsSave) {
            Log.d(TAG, "Updating ${validContainers.size} containers in prefs with storage sizes and external folders.")
            saveContainersToPrefs(validContainers)
        } else {
            _containers.value = validContainers
        }

        if (_containers.value.isNotEmpty() && _containers.value.none { it.id == _defaultContainerId.value }) {
            val firstId = _containers.value.first().id
            setDefaultContainer(firstId)
        }

        // Ensure network shims are up-to-date across all registered containers
        for (container in validContainers) {
            val rootfs = File(container.rootDirPath)
            if (rootfs.exists()) {
                try {
                    NetworkShims.ensureNetworkShims(rootfs, context)
                } catch (_: Exception) {}
            }
        }

        // Clean up any orphaned container directories on disk (from aborted/crashed installs or previous uninstalls)
        try {
            val registeredContainerDirPaths = _containers.value.mapNotNull {
                val root = File(it.rootDirPath)
                if (root.parentFile?.parentFile == containersBaseDir) root.parentFile?.absolutePath else root.absolutePath
            }.toSet()
            val allLoadedDirPaths = loaded.mapNotNull {
                val root = File(it.rootDirPath)
                if (root.parentFile?.parentFile == containersBaseDir) root.parentFile?.absolutePath else root.absolutePath
            }.toSet()

            val onDiskDirs = containersBaseDir.listFiles() ?: emptyArray()
            for (dir in onDiskDirs) {
                val isRecentDir = (now - dir.lastModified()) < 30 * 60 * 1000L
                if (dir.isDirectory && !allLoadedDirPaths.contains(dir.absolutePath) && !registeredContainerDirPaths.contains(dir.absolutePath) && !isRecentDir) {
                    Log.d(TAG, "Purging orphaned container directory on disk: ${dir.name}")
                    try {
                        val chmodBin = if (File("/system/bin/chmod").exists()) "/system/bin/chmod" else "chmod"
                        ProcessBuilder(chmodBin, "-R", "777", dir.absolutePath).start().waitFor()
                    } catch (_: Exception) {}
                    dir.deleteRecursively()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error cleaning orphaned container directories", e)
        }
    }

    private fun loadContainersFromPrefs(): List<ContainerInstance> {
        val jsonStr = prefs.getString(KEY_CONTAINERS_JSON, null) ?: return emptyList()
        val list = mutableListOf<ContainerInstance>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.getString("id")
                val name = obj.getString("name")
                val distroId = obj.getString("distroId")
                val distroName = obj.optString("distroName", DistroCatalog.getById(distroId).name)
                val rootDirPath = obj.getString("rootDirPath")
                val installedAt = obj.optLong("installedAt", System.currentTimeMillis())
                val isDefault = obj.optBoolean("isDefault", false)
                val storageUsedMb = obj.optLong("storageUsedMb", 0L)
                val defaultUser = obj.optString("defaultUser", "root")
                val defaultShell = obj.optString("defaultShell", "/bin/bash")
                val pmName = obj.optString("packageManager", "APT")
                val packageManager = try { PackageManagerType.valueOf(pmName) } catch (_: Exception) { PackageManagerType.APT }
                val colorHex = obj.optLong("colorHex", DistroCatalog.getById(distroId).colorHex)
                val externalFolderName = obj.optString("externalFolderName", "")
                val userPassword = obj.optString("userPassword", "user")
                val webTerminalLanAccess = obj.optBoolean("webTerminalLanAccess", false)
                val codeServerLanAccess = obj.optBoolean("codeServerLanAccess", false)
                val codeServerPassword = obj.optString("codeServerPassword", "")
                val vncLanAccess = obj.optBoolean("vncLanAccess", false)
                val vncPassword = obj.optString("vncPassword", "")
                val autoStartServices = mutableListOf<String>()
                val autoStartArray = obj.optJSONArray("autoStartServices")
                if (autoStartArray != null) {
                    for (j in 0 until autoStartArray.length()) {
                        val svcId = autoStartArray.optString(j, "").trim()
                        if (svcId.isNotEmpty()) autoStartServices.add(svcId)
                    }
                }
                val autoStartCustomCommand = obj.optString("autoStartCustomCommand", "")

                list.add(
                    ContainerInstance(
                        id = id,
                        name = name,
                        distroId = distroId,
                        distroName = distroName,
                        rootDirPath = rootDirPath,
                        installedAt = installedAt,
                        isDefault = isDefault,
                        storageUsedMb = storageUsedMb,
                        defaultUser = defaultUser,
                        defaultShell = defaultShell,
                        packageManager = packageManager,
                        colorHex = colorHex,
                        externalFolderName = externalFolderName,
                        userPassword = userPassword,
                        webTerminalLanAccess = webTerminalLanAccess,
                        codeServerLanAccess = codeServerLanAccess,
                        codeServerPassword = codeServerPassword,
                        vncLanAccess = vncLanAccess,
                        vncPassword = vncPassword,
                        autoStartServices = autoStartServices,
                        autoStartCustomCommand = autoStartCustomCommand
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing containers JSON", e)
        }
        return list
    }

    private fun saveContainersToPrefs(list: List<ContainerInstance>) {
        try {
            val array = JSONArray()
            val currentDefault = _defaultContainerId.value
            for (c in list) {
                val obj = JSONObject()
                obj.put("id", c.id)
                obj.put("name", c.name)
                obj.put("distroId", c.distroId)
                obj.put("distroName", c.distroName)
                obj.put("rootDirPath", c.rootDirPath)
                obj.put("installedAt", c.installedAt)
                obj.put("isDefault", c.id == currentDefault)
                obj.put("storageUsedMb", c.storageUsedMb)
                obj.put("defaultUser", c.defaultUser)
                obj.put("defaultShell", c.defaultShell)
                obj.put("packageManager", c.packageManager.name)
                obj.put("colorHex", c.colorHex)
                obj.put("externalFolderName", c.externalFolderName)
                obj.put("userPassword", c.userPassword)
                obj.put("webTerminalLanAccess", c.webTerminalLanAccess)
                obj.put("codeServerLanAccess", c.codeServerLanAccess)
                obj.put("codeServerPassword", c.codeServerPassword)
                obj.put("vncLanAccess", c.vncLanAccess)
                obj.put("vncPassword", c.vncPassword)
                val autoStartArray = JSONArray()
                c.autoStartServices.forEach { autoStartArray.put(it) }
                obj.put("autoStartServices", autoStartArray)
                obj.put("autoStartCustomCommand", c.autoStartCustomCommand)

                array.put(obj)
            }
            prefs.edit().putString(KEY_CONTAINERS_JSON, array.toString()).apply()
            _containers.value = list
        } catch (e: Exception) {
            Log.e(TAG, "Error saving containers to prefs", e)
        }
    }

    fun getAllContainers(): List<ContainerInstance> = _containers.value

    fun getDefaultContainer(): ContainerInstance? {
        val list = _containers.value
        val defaultId = _defaultContainerId.value
        return list.find { it.id == defaultId } ?: list.firstOrNull()
    }

    fun getContainer(id: String): ContainerInstance? {
        return _containers.value.find { it.id == id }
    }

    fun setDefaultContainer(id: String) {
        prefs.edit().putString(KEY_DEFAULT_CONTAINER_ID, id).apply()
        _defaultContainerId.value = id
        val updated = _containers.value.map { it.copy(isDefault = it.id == id) }
        saveContainersToPrefs(updated)
    }

    fun getContainerRootfsDir(containerId: String): File {
        val existing = getContainer(containerId)
        if (existing != null) {
            return File(existing.rootDirPath)
        }
        if (containerId == DEFAULT_CONTAINER_ID && legacyUbuntuRootfsDir.exists()) {
            return legacyUbuntuRootfsDir
        }
        return File(File(containersBaseDir, containerId), "rootfs")
    }

    fun createContainerEntry(
        id: String,
        name: String,
        distroId: String,
        defaultUser: String = "root",
        defaultShell: String? = null,
        userPassword: String = "user"
    ): ContainerInstance {
        val distro = DistroCatalog.getById(distroId)
        val containerDir = File(containersBaseDir, id)
        val rootfsDir = File(containerDir, "rootfs").apply { mkdirs() }
        val effectiveShell = defaultShell ?: distro.defaultShell

        val assignedFolders = _containers.value.mapNotNull { it.externalFolderName.takeIf { f -> f.isNotBlank() } }.toSet()
        val effectiveName = name.ifBlank { distro.name }
        val externalFolder = formatExternalFolderName(effectiveName, assignedFolders)

        val newInstance = ContainerInstance(
            id = id,
            name = effectiveName,
            distroId = distroId,
            distroName = distro.name,
            rootDirPath = rootfsDir.absolutePath,
            installedAt = System.currentTimeMillis(),
            isDefault = _containers.value.isEmpty(),
            storageUsedMb = 0L,
            defaultUser = defaultUser,
            defaultShell = effectiveShell,
            packageManager = distro.packageManager,
            colorHex = distro.colorHex,
            externalFolderName = externalFolder,
            userPassword = userPassword
        )
        try {
            newInstance.getExternalDirectory(context)
        } catch (_: Exception) {}

        val updated = _containers.value.toMutableList()
        updated.removeAll { it.id == id }
        updated.add(newInstance)
        saveContainersToPrefs(updated)

        if (_containers.value.size == 1 || _defaultContainerId.value.isEmpty()) {
            setDefaultContainer(id)
        }

        return newInstance
    }

    fun updateContainer(container: ContainerInstance) {
        val updated = _containers.value.map { if (it.id == container.id) container else it }
        saveContainersToPrefs(updated)
    }

    fun createClonedContainerEntry(
        source: ContainerInstance,
        newId: String,
        newName: String
    ): ContainerInstance {
        val containerDir = File(containersBaseDir, newId)
        val rootfsDir = File(containerDir, "rootfs").apply { mkdirs() }

        val assignedFolders = _containers.value
            .mapNotNull { it.externalFolderName.takeIf { f -> f.isNotBlank() } }
            .toSet()
        val effectiveName = newName.trim().ifBlank { "${source.name} Copy" }
        val externalFolder = formatExternalFolderName(effectiveName, assignedFolders)

        val cloned = ContainerInstance(
            id = newId,
            name = effectiveName,
            distroId = source.distroId,
            distroName = source.distroName,
            rootDirPath = rootfsDir.absolutePath,
            installedAt = System.currentTimeMillis(),
            isDefault = false,
            storageUsedMb = source.storageUsedMb,
            defaultUser = source.defaultUser,
            defaultShell = source.defaultShell,
            packageManager = source.packageManager,
            colorHex = source.colorHex,
            externalFolderName = externalFolder,
            userPassword = source.userPassword,
            webTerminalLanAccess = source.webTerminalLanAccess,
            codeServerLanAccess = source.codeServerLanAccess,
            codeServerPassword = source.codeServerPassword,
            vncLanAccess = source.vncLanAccess,
            vncPassword = source.vncPassword,
            autoStartServices = source.autoStartServices,
            autoStartCustomCommand = source.autoStartCustomCommand
        )
        try {
            cloned.getExternalDirectory(context)
        } catch (_: Exception) {}

        val updated = _containers.value.toMutableList()
        updated.removeAll { it.id == newId }
        updated.add(cloned)
        saveContainersToPrefs(updated)
        return cloned
    }

    fun renameContainer(containerId: String, newName: String): ContainerInstance? {
        val clean = newName.trim()
        if (clean.isEmpty()) return null
        val target = getContainer(containerId) ?: return null
        if (target.name == clean) return target
        saveContainersToPrefs(renameContainerIn(_containers.value, containerId, clean))
        return getContainer(containerId)
    }

    fun hostnameForContainer(containerId: String): String? {
        val target = getContainer(containerId) ?: return null
        val taken = _containers.value
            .filter { it.id != containerId }
            .map { formatContainerHostname(it.name) }
            .toSet()
        return uniqueContainerHostname(target.name, taken)
    }

    fun setContainerDefaultUser(containerId: String, username: String) {
        val target = getContainer(containerId) ?: return
        val updated = target.copy(defaultUser = username)
        updateContainer(updated)
    }

    fun setWebTerminalLanAccess(containerId: String, enabled: Boolean) {
        val target = getContainer(containerId) ?: return
        updateContainer(target.copy(webTerminalLanAccess = enabled))
    }

    fun setCodeServerLanAccess(containerId: String, enabled: Boolean, customPassword: String? = null) {
        val target = getContainer(containerId) ?: return
        val pass = customPassword ?: if (target.codeServerPassword.isBlank()) generateSecurePassword() else target.codeServerPassword
        updateContainer(target.copy(codeServerLanAccess = enabled, codeServerPassword = pass))
    }

    fun setCodeServerPassword(containerId: String, password: String) {
        val target = getContainer(containerId) ?: return
        updateContainer(target.copy(codeServerPassword = password))
    }

    fun regenerateCodeServerPassword(containerId: String): String {
        val target = getContainer(containerId) ?: return ""
        val newPass = generateSecurePassword()
        updateContainer(target.copy(codeServerPassword = newPass))
        return newPass
    }

    fun setVncLanAccess(containerId: String, enabled: Boolean) {
        val target = getContainer(containerId) ?: return
        updateContainer(target.copy(vncLanAccess = enabled))
    }

    fun setVncPassword(containerId: String, password: String) {
        val target = getContainer(containerId) ?: return
        updateContainer(target.copy(vncPassword = password))
    }

    fun setAutoStartProfile(containerId: String, serviceIds: List<String>, customCommand: String) {
        val target = getContainer(containerId) ?: return
        val normalizedIds = serviceIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        updateContainer(
            target.copy(
                autoStartServices = normalizedIds,
                autoStartCustomCommand = customCommand.trim()
            )
        )
    }

    fun regenerateVncPassword(containerId: String): String {
        val target = getContainer(containerId) ?: return ""
        val newPass = generateSecurePassword().take(8)
        updateContainer(target.copy(vncPassword = newPass))
        return newPass
    }

    fun setContainerUserPassword(containerId: String, password: String) {
        val target = getContainer(containerId) ?: return
        updateContainer(target.copy(userPassword = password))
    }

    suspend fun deleteContainer(id: String, onProgress: ((String) -> Unit)? = null): Boolean = withContext(Dispatchers.IO) {
        val container = getContainer(id) ?: return@withContext false
        try {
            val rootDir = File(container.rootDirPath)
            val containerFolder = if (rootDir.parentFile?.parentFile == containersBaseDir) {
                rootDir.parentFile
            } else {
                rootDir
            }

            // Ensure full write permissions before recursive deletion
            if (containerFolder != null && containerFolder.exists()) {
                onProgress?.invoke("Preparing filesystem permissions...")
                try {
                    val chmodBin = if (File("/system/bin/chmod").exists()) "/system/bin/chmod" else "chmod"
                    ProcessBuilder(chmodBin, "-R", "777", containerFolder.absolutePath).start().waitFor()
                } catch (_: Exception) {}
                onProgress?.invoke("Purging rootfs files, packages, and storage...")
                containerFolder.deleteRecursively()
            }

            onProgress?.invoke("Updating container configuration...")
            val updated = _containers.value.filter { it.id != id }
            saveContainersToPrefs(updated)

            if (_defaultContainerId.value == id) {
                val nextDefault = updated.firstOrNull()?.id ?: DEFAULT_CONTAINER_ID
                setDefaultContainer(nextDefault)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting container $id", e)
            false
        }
    }

    fun getContainers(): List<ContainerInstance> = _containers.value

    fun calculateFastDiskUsageMb(dir: File): Long {
        if (!dir.exists() || !dir.isDirectory) return 0L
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
                    return (kb / 1024L).coerceAtLeast(1L)
                }
            }
        } catch (_: Exception) {}
        return 0L
    }

    suspend fun refreshContainerStorage(rootfsManager: RootfsManager) = withContext(Dispatchers.IO) {
        val currentContainers = _containers.value
        if (currentContainers.isEmpty()) return@withContext

        var hasChanges = false
        val updated = currentContainers.map { container ->
            val dir = File(container.rootDirPath)
            if (dir.exists() && dir.isDirectory) {
                val sizeMb = rootfsManager.getStorageUsedMbForDir(dir)
                if (sizeMb != container.storageUsedMb && sizeMb > 0L) {
                    hasChanges = true
                    container.copy(storageUsedMb = sizeMb)
                } else {
                    container
                }
            } else {
                if (container.storageUsedMb != 0L) {
                    hasChanges = true
                    container.copy(storageUsedMb = 0L)
                } else {
                    container
                }
            }
        }
        if (hasChanges) {
            saveContainersToPrefs(updated)
        }
    }
}
