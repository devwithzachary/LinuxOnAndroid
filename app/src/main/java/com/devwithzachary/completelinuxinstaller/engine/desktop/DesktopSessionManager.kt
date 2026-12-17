package com.devwithzachary.completelinuxinstaller.engine.desktop

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import android.view.KeyEvent
import com.devwithzachary.completelinuxinstaller.x11.IX11ServerInterface
import com.devwithzachary.completelinuxinstaller.x11.X11ServerService
import com.devwithzachary.completelinuxinstaller.x11.X11SurfaceView
import com.devwithzachary.completelinuxinstaller.model.ContainerInstance
import com.devwithzachary.completelinuxinstaller.engine.ContainerManager
import com.devwithzachary.completelinuxinstaller.engine.InstallStepState
import com.devwithzachary.completelinuxinstaller.engine.PRootConfig
import com.devwithzachary.completelinuxinstaller.engine.PRootEngine
import com.devwithzachary.completelinuxinstaller.engine.RootfsMigrationManager
import com.devwithzachary.completelinuxinstaller.engine.SoftwareInstaller
import com.devwithzachary.completelinuxinstaller.model.DistroCatalog
import com.devwithzachary.completelinuxinstaller.model.SoftwarePackage
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket

class DesktopSessionManager(
    private val context: Context,
    private val pRootEngine: PRootEngine,
    private val containerManager: ContainerManager,
    private val softwareInstaller: SoftwareInstaller
) {
    companion object {
        private const val TAG = "DesktopSessionManager"
        private const val PREFS_NAME = "desktop_session_prefs"
        private const val KEY_UI_SCALE_PERCENT = "ui_scale_percent"
        private const val KEY_TOUCH_MODE = "touch_mode"
        private const val KEY_DESKTOP_BACKEND = "desktop_backend"
        private const val KEY_AUDIO_ENABLED = "audio_enabled"
        private const val KEY_DESKTOP_ENV = "desktop_environment"
        private const val KEY_LAYOUT_PRESET = "layout_preset"
        private const val KEY_TOOLBAR_SHORTCUTS = "toolbar_shortcuts"
        private const val KEY_SHOW_QUICK_KEYS_RIBBON = "show_quick_keys_ribbon"
        private const val KEY_CORNER_BUFFER = "corner_buffer"
        const val DEFAULT_VNC_PORT = 5901
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val savedUiScale = prefs.getInt(KEY_UI_SCALE_PERCENT, 100).coerceIn(75, 300)
    private val savedAudioEnabled = prefs.getBoolean(KEY_AUDIO_ENABLED, true)
    private val savedDesktopEnv = try {
        DesktopEnvironment.valueOf(prefs.getString(KEY_DESKTOP_ENV, DesktopEnvironment.XFCE.name) ?: DesktopEnvironment.XFCE.name)
    } catch (_: Exception) {
        DesktopEnvironment.XFCE
    }
    private val savedLayoutPreset = try {
        DesktopLayoutPreset.valueOf(prefs.getString(KEY_LAYOUT_PRESET, DesktopLayoutPreset.DESKTOP_CLASSIC.name) ?: DesktopLayoutPreset.DESKTOP_CLASSIC.name)
    } catch (_: Exception) {
        DesktopLayoutPreset.DESKTOP_CLASSIC
    }
    private val savedToolbarShortcuts = DesktopToolbarShortcut.deserialize(
        prefs.getString(KEY_TOOLBAR_SHORTCUTS, null)
    )
    private val savedQuickKeysRibbonVisible = prefs.getBoolean(KEY_SHOW_QUICK_KEYS_RIBBON, true)
    private val savedCornerBuffer = try {
        DesktopCornerBuffer.valueOf(prefs.getString(KEY_CORNER_BUFFER, DesktopCornerBuffer.AUTO.name) ?: DesktopCornerBuffer.AUTO.name)
    } catch (_: Exception) {
        DesktopCornerBuffer.AUTO
    }
    private val savedTouchModeName = prefs.getString(KEY_TOUCH_MODE, DesktopTouchMode.TRACKPAD.name)
    private val initialTouchMode = try {
        DesktopTouchMode.valueOf(savedTouchModeName ?: DesktopTouchMode.TRACKPAD.name)
    } catch (_: Exception) {
        DesktopTouchMode.TRACKPAD
    }
    private val savedBackendName = prefs.getString(KEY_DESKTOP_BACKEND, DesktopBackend.NATIVE_X11.name)
    private val initialBackend = try {
        DesktopBackend.valueOf(savedBackendName ?: DesktopBackend.NATIVE_X11.name)
    } catch (_: Exception) {
        DesktopBackend.NATIVE_X11
    }

    private val managerScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var sessionJob: Job? = null
    private var vncServerProcess: Process? = null
    private var x11ServiceConnection: ServiceConnection? = null
    private var x11ServiceBound = false
    private var activeX11SurfaceView: X11SurfaceView? = null
    private val pulseAudioServer = PulseAudioTcpServer(DesktopConfigHelper.DEFAULT_PULSE_AUDIO_PORT)

    private val _x11Server = MutableStateFlow<IX11ServerInterface?>(null)
    val x11Server: StateFlow<IX11ServerInterface?> = _x11Server.asStateFlow()

    val vncClient = VncClient()

    private val _desktopState = MutableStateFlow(
        DesktopUiState(
            resolution = DesktopResolution.AUTO.copy(scalePercent = savedUiScale),
            uiScalePercent = savedUiScale,
            touchMode = initialTouchMode,
            backend = initialBackend,
            isAudioEnabled = savedAudioEnabled,
            desktopEnvironment = savedDesktopEnv,
            layoutPreset = savedLayoutPreset,
            toolbarShortcuts = savedToolbarShortcuts,
            isQuickKeysRibbonVisible = savedQuickKeysRibbonVisible,
            cornerBuffer = savedCornerBuffer
        )
    )
    val desktopState: StateFlow<DesktopUiState> = _desktopState.asStateFlow()

    private val _isDesktopRunning = MutableStateFlow(false)
    val isDesktopRunning: StateFlow<Boolean> = _isDesktopRunning.asStateFlow()

    init {
        // Synchronize VNC connection state with desktop state
        managerScope.launch {
            vncClient.connectionState.collect { vncState ->
                when (vncState) {
                    is VncConnectionState.Connected -> {
                        _isDesktopRunning.value = true
                        _desktopState.update { it.copy(sessionStatus = DesktopStatus.RUNNING, errorMessage = null) }
                    }
                    is VncConnectionState.Disconnected -> {
                        if (_desktopState.value.sessionStatus == DesktopStatus.RUNNING) {
                            _desktopState.update { it.copy(sessionStatus = DesktopStatus.IDLE) }
                            _isDesktopRunning.value = false
                        }
                    }
                    is VncConnectionState.Error -> {
                        if (_desktopState.value.sessionStatus == DesktopStatus.RUNNING || _desktopState.value.sessionStatus == DesktopStatus.STARTING_SERVER) {
                            val wasRunning = _desktopState.value.sessionStatus == DesktopStatus.RUNNING
                            _desktopState.update { it.copy(sessionStatus = DesktopStatus.ERROR, errorMessage = vncState.message) }
                            _isDesktopRunning.value = false
                            if (wasRunning) {
                                pulseAudioServer.stop()
                                vncServerProcess?.let { proc ->
                                    if (isProcessAlive(proc)) terminateProcess(proc)
                                }
                                vncServerProcess = null
                                managerScope.launch(Dispatchers.IO) {
                                    DesktopConfigHelper.killOrphanedDesktopProcesses()
                                }
                            }
                        }
                    }
                    is VncConnectionState.Connecting -> {
                        // Keep current starting state
                    }
                }
            }
        }

        val defaultContainer = containerManager.getDefaultContainer()
        if (defaultContainer != null) {
            updateSelectedContainer(defaultContainer.id)
        }
    }

    private var availableCanvasWidth: Int = 1280
    private var availableCanvasHeight: Int = 720

    fun updateAvailableScreenSpace(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            val clampedW = ((width / 2) * 2).coerceIn(320, 3840)
            val clampedH = ((height / 2) * 2).coerceIn(320, 3840)
            availableCanvasWidth = clampedW
            availableCanvasHeight = clampedH
        }
    }

    fun getEffectiveResolution(
        resolution: DesktopResolution = _desktopState.value.resolution,
        scalePercent: Int = _desktopState.value.uiScalePercent
    ): DesktopResolution {
        if (resolution.isAutomatic) {
            val scaleFactor = (scalePercent.coerceIn(75, 300)) / 100f
            val rawW = (availableCanvasWidth / scaleFactor).toInt()
            val rawH = (availableCanvasHeight / scaleFactor).toInt()
            val effW = ((rawW / 2) * 2).coerceIn(320, 3840)
            val effH = ((rawH / 2) * 2).coerceIn(320, 3840)
            val scaleSuffix = if (scalePercent != 100) " @ ${scalePercent}%" else ""
            return DesktopResolution(
                width = effW,
                height = effH,
                label = "Automatic (${effW}x${effH}$scaleSuffix)",
                isAutomatic = true,
                scalePercent = scalePercent
            )
        }
        return resolution
    }

    fun isDesktopEnvironmentInstalled(
        env: DesktopEnvironment,
        containerId: String? = null
    ): Boolean {
        val container = resolveContainer(containerId) ?: return false
        val rootfsDir = container.rootDir
        if (!container.isInstalled || !rootfsDir.exists()) return false

        val hasVnc = SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/vncserver") ||
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/tigervncserver") ||
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/Xvnc") ||
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/Xtigervnc")
        val hasDeBinary = when (env) {
            DesktopEnvironment.XFCE -> SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/startxfce4") ||
                SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/xfce4-session") ||
                SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/xfwm4")
            DesktopEnvironment.LXQT -> SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/lxqt-session") ||
                SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/startlxqt")
            DesktopEnvironment.OPENBOX -> SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/openbox") ||
                SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/openbox-session")
            DesktopEnvironment.I3 -> SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/i3")
        }

        val packageVersions = RootfsMigrationManager.readPackageVersions(rootfsDir)
        val hasDe = hasDeBinary || packageVersions.containsKey(env.packageId)
        val backend = _desktopState.value.backend
        return if (backend == DesktopBackend.NATIVE_X11) {
            hasDe
        } else {
            hasVnc && hasDe
        }
    }

    fun getInstalledDesktopEnvironments(containerId: String? = null): Set<DesktopEnvironment> {
        return DesktopEnvironment.entries.filterTo(mutableSetOf()) { env ->
            isDesktopEnvironmentInstalled(env, containerId)
        }
    }

    fun isDesktopInstalled(containerId: String? = null): Boolean {
        return isDesktopEnvironmentInstalled(_desktopState.value.desktopEnvironment, containerId)
    }

    fun isDesktopUpgradeAvailable(containerId: String? = null): Boolean {
        val container = resolveContainer(containerId) ?: return false
        val rootfsDir = container.rootDir
        if (!container.isInstalled || !rootfsDir.exists()) return false

        val pkgId = _desktopState.value.desktopEnvironment.packageId
        val packageVersions = RootfsMigrationManager.readPackageVersions(rootfsDir)
        val installedVersion = packageVersions[pkgId] ?: return false
        val distroDef = DistroCatalog.getById(container.distroId.ifBlank { container.distroName })
        val effectiveVersion = distroDef.getSoftwarePackageVersion(pkgId)
            ?: SoftwarePackage.getPresets().find { it.id == pkgId }?.version ?: 1
        return installedVersion < effectiveVersion
    }

    fun resolveContainer(containerId: String? = null): ContainerInstance? {
        return if (!containerId.isNullOrBlank()) {
            containerManager.getContainer(containerId)
        } else {
            containerManager.getDefaultContainer()
        }
    }

    fun getContainerUsers(container: ContainerInstance): List<String> {
        val rootDir = container.rootDir
        val passwdFile = File(rootDir, "etc/passwd")
        val normalUsers = mutableListOf<String>()
        if (passwdFile.exists()) {
            try {
                passwdFile.readLines().forEach { line ->
                    val parts = line.split(":")
                    if (parts.size >= 3) {
                        val name = parts[0]
                        val uid = parts[2].toIntOrNull() ?: -1
                        if (uid >= 1000 && name != "nobody" && name.isNotBlank()) {
                            normalUsers.add(name)
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        val result = mutableListOf<String>()
        if (container.defaultUser.isNotBlank() && container.defaultUser != "root") {
            result.add(container.defaultUser)
        }
        normalUsers.forEach { if (!result.contains(it)) result.add(it) }
        if (!result.contains("root")) {
            result.add("root")
        }
        return result
    }

    fun updateSelectedContainer(containerId: String) {
        val container = containerManager.getContainer(containerId) ?: return
        val installedEnvs = getInstalledDesktopEnvironments(containerId)
        val installed = _desktopState.value.desktopEnvironment in installedEnvs
        val upgradeAvailable = isDesktopUpgradeAvailable(containerId)
        val users = getContainerUsers(container)
        val defaultUser = container.defaultUser.ifBlank { users.firstOrNull { it != "root" } ?: "root" }
        _desktopState.update {
            it.copy(
                activeContainerId = container.id,
                activeContainerName = container.name,
                isPackagesInstalled = installed,
                installedEnvironments = installedEnvs,
                hasUpgradeAvailable = upgradeAvailable,
                availableUsers = users,
                selectedUser = if (users.contains(it.selectedUser)) it.selectedUser else defaultUser
            )
        }
    }

    fun setSelectedUser(username: String) {
        if (_desktopState.value.availableUsers.contains(username) || username == "root") {
            _desktopState.update { it.copy(selectedUser = username) }
        }
    }

    fun setResolution(resolution: DesktopResolution) {
        if (resolution.isAutomatic && resolution.scalePercent > 0 && resolution != DesktopResolution.AUTO) {
            val clamped = resolution.scalePercent.coerceIn(75, 300)
            prefs.edit().putInt(KEY_UI_SCALE_PERCENT, clamped).apply()
            _desktopState.update {
                it.copy(
                    resolution = resolution,
                    uiScalePercent = clamped
                )
            }
        } else if (resolution.isAutomatic) {
            val activeScale = _desktopState.value.uiScalePercent
            _desktopState.update {
                it.copy(
                    resolution = resolution.copy(scalePercent = activeScale)
                )
            }
        } else {
            _desktopState.update { it.copy(resolution = resolution) }
        }
    }

    fun setUiScalePercent(percent: Int) {
        val clamped = percent.coerceIn(75, 300)
        prefs.edit().putInt(KEY_UI_SCALE_PERCENT, clamped).apply()
        _desktopState.update {
            it.copy(
                uiScalePercent = clamped,
                resolution = if (it.resolution.isAutomatic) it.resolution.copy(scalePercent = clamped) else it.resolution
            )
        }
        if (_desktopState.value.sessionStatus == DesktopStatus.RUNNING &&
            _desktopState.value.resolution.isAutomatic &&
            _desktopState.value.backend == DesktopBackend.VNC
        ) {
            restartDesktopSessionWithResolution(getEffectiveResolution(scalePercent = clamped))
        }
    }

    fun setTouchMode(mode: DesktopTouchMode) {
        prefs.edit().putString(KEY_TOUCH_MODE, mode.name).apply()
        _desktopState.update { it.copy(touchMode = mode) }
    }

    fun setDesktopBackend(backend: DesktopBackend) {
        prefs.edit().putString(KEY_DESKTOP_BACKEND, backend.name).apply()
        _desktopState.update { it.copy(backend = backend) }
        val containerId = _desktopState.value.activeContainerId
        if (containerId != null) {
            val installedEnvs = getInstalledDesktopEnvironments(containerId)
            _desktopState.update {
                it.copy(
                    installedEnvironments = installedEnvs,
                    isPackagesInstalled = it.desktopEnvironment in installedEnvs
                )
            }
        }
    }

    fun setDesktopEnvironment(env: DesktopEnvironment) {
        prefs.edit().putString(KEY_DESKTOP_ENV, env.name).apply()
        val containerId = _desktopState.value.activeContainerId
        val installedEnvs = if (containerId != null) getInstalledDesktopEnvironments(containerId) else emptySet()
        _desktopState.update {
            it.copy(
                desktopEnvironment = env,
                installedEnvironments = installedEnvs,
                isPackagesInstalled = env in installedEnvs
            )
        }
        if (containerId != null) {
            _desktopState.update { it.copy(hasUpgradeAvailable = isDesktopUpgradeAvailable(containerId)) }
        }
    }

    fun setLayoutPreset(preset: DesktopLayoutPreset) {
        prefs.edit()
            .putString(KEY_LAYOUT_PRESET, preset.name)
            .putInt(KEY_UI_SCALE_PERCENT, preset.recommendedScalePercent)
            .apply()
        _desktopState.update {
            it.copy(
                layoutPreset = preset,
                uiScalePercent = preset.recommendedScalePercent,
                resolution = if (it.resolution.isAutomatic) {
                    it.resolution.copy(scalePercent = preset.recommendedScalePercent)
                } else {
                    it.resolution
                }
            )
        }
        if (_desktopState.value.sessionStatus == DesktopStatus.RUNNING &&
            _desktopState.value.resolution.isAutomatic &&
            _desktopState.value.backend == DesktopBackend.VNC
        ) {
            restartDesktopSessionWithResolution(getEffectiveResolution(scalePercent = preset.recommendedScalePercent))
        }
    }

    fun setAudioEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUDIO_ENABLED, enabled).apply()
        _desktopState.update { it.copy(isAudioEnabled = enabled) }
        if (_desktopState.value.sessionStatus == DesktopStatus.RUNNING ||
            _desktopState.value.sessionStatus == DesktopStatus.STARTING_SERVER
        ) {
            if (enabled) {
                pulseAudioServer.start()
                pulseAudioServer.setMuted(_desktopState.value.isAudioMuted)
            } else {
                pulseAudioServer.stop()
            }
        }
    }

    fun toggleAudioMute() {
        val nextMuted = !_desktopState.value.isAudioMuted
        _desktopState.update { it.copy(isAudioMuted = nextMuted) }
        pulseAudioServer.setMuted(nextMuted)
    }

    private fun prepareAudioServerForSession(env: MutableMap<String, String>) {
        if (_desktopState.value.isAudioEnabled) {
            pulseAudioServer.start()
            pulseAudioServer.setMuted(_desktopState.value.isAudioMuted)
            env["PULSE_SERVER"] = "tcp:127.0.0.1:${DesktopConfigHelper.DEFAULT_PULSE_AUDIO_PORT}"
            env["PULSE_LATENCY_MSEC"] = "60"
        } else {
            pulseAudioServer.stop()
            env.remove("PULSE_SERVER")
            env.remove("PULSE_LATENCY_MSEC")
        }
    }

    fun attachX11SurfaceView(view: X11SurfaceView?) {
        activeX11SurfaceView = view
    }

    fun dismissStartupOverlay() {
        if (_desktopState.value.sessionStatus == DesktopStatus.STARTING_SERVER && _x11Server.value != null) {
            _isDesktopRunning.value = true
            _desktopState.update {
                it.copy(
                    sessionStatus = DesktopStatus.RUNNING,
                    errorMessage = null,
                    startupStatusMessage = null
                )
            }
        }
    }


    fun toggleFitToScreen() {
        _desktopState.update { it.copy(isFitToScreen = !it.isFitToScreen) }
    }

    fun toggleCtrl() {
        val next = !_desktopState.value.isCtrlActive
        _desktopState.update { it.copy(isCtrlActive = next) }
        if (_desktopState.value.backend == DesktopBackend.NATIVE_X11) {
            activeX11SurfaceView?.sendHardwareKey(0, KeyEvent.KEYCODE_CTRL_LEFT, next)
        } else {
            vncClient.sendKeyEvent(VncKeyMapper.KEY_CONTROL_LEFT, next)
        }
    }

    fun toggleAlt() {
        val next = !_desktopState.value.isAltActive
        _desktopState.update { it.copy(isAltActive = next) }
        if (_desktopState.value.backend == DesktopBackend.NATIVE_X11) {
            activeX11SurfaceView?.sendHardwareKey(0, KeyEvent.KEYCODE_ALT_LEFT, next)
        } else {
            vncClient.sendKeyEvent(VncKeyMapper.KEY_ALT_LEFT, next)
        }
    }

    fun toggleShift() {
        val next = !_desktopState.value.isShiftActive
        _desktopState.update { it.copy(isShiftActive = next) }
        if (_desktopState.value.backend == DesktopBackend.NATIVE_X11) {
            activeX11SurfaceView?.sendHardwareKey(0, KeyEvent.KEYCODE_SHIFT_LEFT, next)
        } else {
            vncClient.sendKeyEvent(VncKeyMapper.KEY_SHIFT_LEFT, next)
        }
    }

    fun setQuickKeysRibbonVisible(visible: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_QUICK_KEYS_RIBBON, visible).apply()
        _desktopState.update { it.copy(isQuickKeysRibbonVisible = visible) }
    }

    fun setCornerBuffer(buffer: DesktopCornerBuffer) {
        prefs.edit().putString(KEY_CORNER_BUFFER, buffer.name).apply()
        _desktopState.update { it.copy(cornerBuffer = buffer) }
    }

    fun toggleToolbarShortcut(shortcut: DesktopToolbarShortcut) {
        val current = _desktopState.value.toolbarShortcuts.toMutableList()
        if (shortcut in current) {
            current.remove(shortcut)
        } else {
            current.add(shortcut)
        }
        prefs.edit().putString(KEY_TOOLBAR_SHORTCUTS, DesktopToolbarShortcut.serialize(current)).apply()
        _desktopState.update { it.copy(toolbarShortcuts = current) }
    }

    fun moveToolbarShortcut(shortcut: DesktopToolbarShortcut, delta: Int) {
        val current = _desktopState.value.toolbarShortcuts.toMutableList()
        val index = current.indexOf(shortcut)
        val target = index + delta
        if (index < 0 || target !in current.indices) return
        current[index] = current[target]
        current[target] = shortcut
        prefs.edit().putString(KEY_TOOLBAR_SHORTCUTS, DesktopToolbarShortcut.serialize(current)).apply()
        _desktopState.update { it.copy(toolbarShortcuts = current) }
    }

    fun resetToolbarShortcuts() {
        val defaults = DesktopToolbarShortcut.DEFAULT_SHORTCUTS
        prefs.edit().putString(KEY_TOOLBAR_SHORTCUTS, DesktopToolbarShortcut.serialize(defaults)).apply()
        _desktopState.update { it.copy(toolbarShortcuts = defaults) }
    }

    fun sendKeyCombo(modifierKeysyms: List<Int>, keySym: Int) {
        managerScope.launch {
            if (_desktopState.value.backend == DesktopBackend.NATIVE_X11) {
                val view = activeX11SurfaceView ?: return@launch
                val modCodes = modifierKeysyms.mapNotNull { keysymToAndroidKeyCode(it) }
                val keyCode = keysymToAndroidKeyCode(keySym) ?: return@launch
                modCodes.forEach { view.sendHardwareKey(0, it, true) }
                view.sendHardwareKey(0, keyCode, true)
                delay(40)
                view.sendHardwareKey(0, keyCode, false)
                modCodes.asReversed().forEach { view.sendHardwareKey(0, it, false) }
            } else {
                modifierKeysyms.forEach { vncClient.sendKeyEvent(it, down = true) }
                vncClient.sendKeyEvent(keySym, down = true)
                delay(40)
                vncClient.sendKeyEvent(keySym, down = false)
                modifierKeysyms.asReversed().forEach { vncClient.sendKeyEvent(it, down = false) }
            }
        }
    }

    fun sendRightClick() {
        if (_desktopState.value.backend == DesktopBackend.NATIVE_X11) {
            activeX11SurfaceView?.let { v ->
                v.sendPointerButton(0f, 0f, 3, true, true)
                v.sendPointerButton(0f, 0f, 3, false, true)
            }
        } else {
            val cx = (vncClient.desktopWidth / 2).coerceAtLeast(0)
            val cy = (vncClient.desktopHeight / 2).coerceAtLeast(0)
            vncClient.sendPointerEvent(cx, cy, 4)
            vncClient.sendPointerEvent(cx, cy, 0)
        }
    }

    fun triggerToolbarShortcut(shortcut: DesktopToolbarShortcut) {
        when (shortcut) {
            DesktopToolbarShortcut.CTRL -> toggleCtrl()
            DesktopToolbarShortcut.ALT -> toggleAlt()
            DesktopToolbarShortcut.SHIFT -> toggleShift()
            DesktopToolbarShortcut.ESC -> sendSpecialKey(VncKeyMapper.KEY_ESCAPE)
            DesktopToolbarShortcut.TAB -> sendSpecialKey(VncKeyMapper.KEY_TAB)
            DesktopToolbarShortcut.SUPER -> sendSpecialKey(VncKeyMapper.KEY_SUPER_LEFT)
            DesktopToolbarShortcut.DEL -> sendSpecialKey(VncKeyMapper.KEY_DELETE)
            DesktopToolbarShortcut.ENTER -> sendSpecialKey(VncKeyMapper.KEY_RETURN)
            DesktopToolbarShortcut.F11 -> sendSpecialKey(VncKeyMapper.KEY_F11)
            DesktopToolbarShortcut.F5 -> sendSpecialKey(VncKeyMapper.KEY_F5)
            DesktopToolbarShortcut.CTRL_C -> sendKeyCombo(listOf(VncKeyMapper.KEY_CONTROL_LEFT), 'c'.code)
            DesktopToolbarShortcut.CTRL_V -> sendKeyCombo(listOf(VncKeyMapper.KEY_CONTROL_LEFT), 'v'.code)
            DesktopToolbarShortcut.CTRL_Z -> sendKeyCombo(listOf(VncKeyMapper.KEY_CONTROL_LEFT), 'z'.code)
            DesktopToolbarShortcut.CTRL_S -> sendKeyCombo(listOf(VncKeyMapper.KEY_CONTROL_LEFT), 's'.code)
            DesktopToolbarShortcut.ALT_TAB -> sendKeyCombo(listOf(VncKeyMapper.KEY_ALT_LEFT), VncKeyMapper.KEY_TAB)
            DesktopToolbarShortcut.ALT_F4 -> sendKeyCombo(listOf(VncKeyMapper.KEY_ALT_LEFT), VncKeyMapper.KEY_F4)
            DesktopToolbarShortcut.CTRL_ALT_T -> sendKeyCombo(
                listOf(VncKeyMapper.KEY_CONTROL_LEFT, VncKeyMapper.KEY_ALT_LEFT),
                't'.code
            )
            DesktopToolbarShortcut.RIGHT_CLICK -> sendRightClick()
            DesktopToolbarShortcut.ARROWS,
            DesktopToolbarShortcut.HOME_END,
            DesktopToolbarShortcut.PAGE_UP_DOWN -> Unit
        }
    }

    fun sendSpecialKey(keysym: Int) {
        managerScope.launch {
            if (_desktopState.value.backend == DesktopBackend.NATIVE_X11) {
                val view = activeX11SurfaceView
                val keyCode = keysymToAndroidKeyCode(keysym)
                if (view != null && keyCode != null) {
                    view.sendHardwareKey(0, keyCode, true)
                    delay(50)
                    view.sendHardwareKey(0, keyCode, false)
                } else if (view != null && keysym in 0x20..0x7E) {
                    view.sendUtf8Text(keysym.toChar().toString())
                }
            } else {
                vncClient.sendKeyEvent(keysym, down = true)
                delay(50)
                vncClient.sendKeyEvent(keysym, down = false)
            }

            // Auto-release modifier keys if pressed
            if (_desktopState.value.isCtrlActive) {
                toggleCtrl()
            }
            if (_desktopState.value.isAltActive) {
                toggleAlt()
            }
            if (_desktopState.value.isShiftActive) {
                toggleShift()
            }
        }
    }

    fun sendTextString(text: String) {
        managerScope.launch {
            if (_desktopState.value.backend == DesktopBackend.NATIVE_X11) {
                activeX11SurfaceView?.sendUtf8Text(text)
            } else {
                for (char in text) {
                    val keysym = VncKeyMapper.charToKeysym(char)
                    vncClient.sendKeyEvent(keysym, down = true)
                    delay(10)
                    vncClient.sendKeyEvent(keysym, down = false)
                    delay(10)
                }
            }
        }
    }

    private fun keysymToAndroidKeyCode(keysym: Int): Int? {
        return when (keysym) {
            VncKeyMapper.KEY_RETURN -> KeyEvent.KEYCODE_ENTER
            VncKeyMapper.KEY_TAB -> KeyEvent.KEYCODE_TAB
            VncKeyMapper.KEY_ESCAPE -> KeyEvent.KEYCODE_ESCAPE
            VncKeyMapper.KEY_BACKSPACE -> KeyEvent.KEYCODE_DEL
            VncKeyMapper.KEY_DELETE -> KeyEvent.KEYCODE_FORWARD_DEL
            VncKeyMapper.KEY_HOME -> KeyEvent.KEYCODE_MOVE_HOME
            VncKeyMapper.KEY_END -> KeyEvent.KEYCODE_MOVE_END
            VncKeyMapper.KEY_PAGE_UP -> KeyEvent.KEYCODE_PAGE_UP
            VncKeyMapper.KEY_PAGE_DOWN -> KeyEvent.KEYCODE_PAGE_DOWN
            VncKeyMapper.KEY_LEFT -> KeyEvent.KEYCODE_DPAD_LEFT
            VncKeyMapper.KEY_UP -> KeyEvent.KEYCODE_DPAD_UP
            VncKeyMapper.KEY_RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT
            VncKeyMapper.KEY_DOWN -> KeyEvent.KEYCODE_DPAD_DOWN
            VncKeyMapper.KEY_F1 -> KeyEvent.KEYCODE_F1
            VncKeyMapper.KEY_F2 -> KeyEvent.KEYCODE_F2
            VncKeyMapper.KEY_F3 -> KeyEvent.KEYCODE_F3
            VncKeyMapper.KEY_F4 -> KeyEvent.KEYCODE_F4
            VncKeyMapper.KEY_F5 -> KeyEvent.KEYCODE_F5
            VncKeyMapper.KEY_F6 -> KeyEvent.KEYCODE_F6
            VncKeyMapper.KEY_F7 -> KeyEvent.KEYCODE_F7
            VncKeyMapper.KEY_F8 -> KeyEvent.KEYCODE_F8
            VncKeyMapper.KEY_F9 -> KeyEvent.KEYCODE_F9
            VncKeyMapper.KEY_F10 -> KeyEvent.KEYCODE_F10
            VncKeyMapper.KEY_F11 -> KeyEvent.KEYCODE_F11
            VncKeyMapper.KEY_F12 -> KeyEvent.KEYCODE_F12
            VncKeyMapper.KEY_CONTROL_LEFT -> KeyEvent.KEYCODE_CTRL_LEFT
            VncKeyMapper.KEY_ALT_LEFT -> KeyEvent.KEYCODE_ALT_LEFT
            VncKeyMapper.KEY_SHIFT_LEFT -> KeyEvent.KEYCODE_SHIFT_LEFT
            VncKeyMapper.KEY_SUPER_LEFT -> KeyEvent.KEYCODE_META_LEFT
            in 'a'.code..'z'.code -> KeyEvent.KEYCODE_A + (keysym - 'a'.code)
            in 'A'.code..'Z'.code -> KeyEvent.KEYCODE_A + (keysym - 'A'.code)
            in '0'.code..'9'.code -> KeyEvent.KEYCODE_0 + (keysym - '0'.code)
            ' '.code -> KeyEvent.KEYCODE_SPACE
            else -> null
        }
    }

    fun startDesktopSession(
        containerId: String? = null,
        resolution: DesktopResolution? = null,
        loginUser: String? = null
    ) {
        val container = resolveContainer(containerId)
        if (container == null) {
            _desktopState.update {
                it.copy(
                    sessionStatus = DesktopStatus.ERROR,
                    errorMessage = "No Linux container is installed. Install a distribution first."
                )
            }
            return
        }

        val users = getContainerUsers(container)
        val userToUse = loginUser?.ifBlank { null }
            ?: if (_desktopState.value.selectedUser.isNotBlank() && users.contains(_desktopState.value.selectedUser)) {
                _desktopState.value.selectedUser
            } else {
                container.defaultUser.ifBlank { users.firstOrNull { it != "root" } ?: "root" }
            }

        val chosenRes = resolution ?: _desktopState.value.resolution
        val effectiveRes = getEffectiveResolution(chosenRes)
        _desktopState.update {
            it.copy(
                activeContainerId = container.id,
                activeContainerName = container.name,
                resolution = chosenRes,
                selectedUser = userToUse,
                availableUsers = users,
                errorMessage = null
            )
        }

        val installed = isDesktopInstalled(container.id)
        if (!installed) {
            // Automatically run package installation pipeline first
            installDesktopPackages(container.id, autoStartSessionAfter = true)
            return
        }

        launchServerAndConnect(container, effectiveRes, userToUse)
    }

    fun installDesktopPackages(
        containerId: String,
        autoStartSessionAfter: Boolean = true,
        environment: DesktopEnvironment = _desktopState.value.desktopEnvironment
    ) {
        val container = resolveContainer(containerId) ?: return
        val targetDir = container.rootDir
        val distroDef = DistroCatalog.getById(container.distroId.ifBlank { container.distroName })
        val dePreset = SoftwarePackage.getPresetsForContainer(container).find { it.id == environment.packageId }
            ?: SoftwarePackage.getPresets().find { it.id == environment.packageId }!!

        _desktopState.update {
            it.copy(
                activeContainerId = container.id,
                activeContainerName = container.name,
                desktopEnvironment = environment,
                sessionStatus = DesktopStatus.INSTALLING_PACKAGES,
                packageInstallProgress = "Preparing ${environment.label} desktop installation...",
                packageInstallLogs = "Starting ${environment.label} installation into ${container.name}...\n",
                errorMessage = null
            )
        }

        managerScope.launch {
            try {
                softwareInstaller.installPackage(dePreset, targetDir, distroDef).collect { step ->
                    when (step) {
                        is InstallStepState.Progress -> {
                            _desktopState.update { state ->
                                state.copy(
                                    packageInstallProgress = step.logLine,
                                    packageInstallLogs = DesktopConfigHelper.appendBoundedLog(state.packageInstallLogs, step.logLine)
                                )
                            }
                        }
                        is InstallStepState.Success -> {
                            val installedEnvs = getInstalledDesktopEnvironments(container.id)
                            _desktopState.update { state ->
                                state.copy(
                                    isPackagesInstalled = environment in installedEnvs,
                                    installedEnvironments = installedEnvs,
                                    packageInstallProgress = "Installation completed successfully!",
                                    packageInstallLogs = DesktopConfigHelper.appendBoundedLog(state.packageInstallLogs, "Installation completed successfully!")
                                )
                            }
                            if (autoStartSessionAfter) {
                                delay(1000)
                                launchServerAndConnect(container, getEffectiveResolution(_desktopState.value.resolution), _desktopState.value.selectedUser)
                            } else {
                                val upgradeAvailable = isDesktopUpgradeAvailable(container.id)
                                _desktopState.update { it.copy(sessionStatus = DesktopStatus.IDLE, hasUpgradeAvailable = upgradeAvailable) }
                            }
                        }
                        is InstallStepState.Error -> {
                            _desktopState.update { state ->
                                state.copy(
                                    sessionStatus = DesktopStatus.ERROR,
                                    errorMessage = "Package installation failed: ${step.errorMessage}",
                                    packageInstallLogs = DesktopConfigHelper.appendBoundedLog(state.packageInstallLogs, "ERROR: ${step.errorMessage}")
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed installing desktop packages", e)
                _desktopState.update {
                    it.copy(
                        sessionStatus = DesktopStatus.ERROR,
                        errorMessage = "Installation error: ${e.message}"
                    )
                }
            }
        }
    }

    private suspend fun prepareVncEnvironment(container: ContainerInstance, cleanPass: String, targetUser: String) {
        withContext(Dispatchers.IO) {
            DesktopConfigHelper.killOrphanedDesktopProcesses()
            pRootEngine.ensureSeccompProbeCompleted(container.rootDir)
        }
        val userHome = if (targetUser == "root") "/root" else "/home/$targetUser"
        val prepScript = buildString {
            append("([ -f /usr/bin/vncserver ] && grep -q 'VNC_LOG=' /usr/bin/vncserver 2>/dev/null || (${DesktopConfigHelper.COMMON_VNCSERVER_WRAPPER})); ")
            append("rm -f /etc/tigervnc/vncserver-config-defaults 2>/dev/null || true; ")
            append("mkdir -p /tmp/.X11-unix /tmp/.ICE-unix /root/.vnc /etc/skel/.vnc 2>/dev/null || true; ")
            append("chmod 1777 /tmp/.X11-unix /tmp/.ICE-unix 2>/dev/null || true; ")
            append("vncserver -kill :1 2>/dev/null || true; ")
            append("pkill -9 -x Xvnc 2>/dev/null || pkill -9 -x Xtigervnc 2>/dev/null || true; ")
            append("rm -f /tmp/.X1-lock /tmp/.X11-unix/X1 /tmp/.X11-unix/X* /root/.vnc/*.pid /home/*/.vnc/*.pid 2>/dev/null || true; ")
            append("for u in /home/*; do if [ -d \"\$u\" ]; then mkdir -p \"\$u/.vnc\" \"\$u/.config/tigervnc\" && chmod -R 777 \"\$u/.vnc\" \"\$u/.config\" 2>/dev/null || true; (echo '$cleanPass' | vncpasswd -f > \"\$u/.config/tigervnc/passwd\" 2>/dev/null || true); (echo '$cleanPass' | vncpasswd -f > \"\$u/.vnc/passwd\" 2>/dev/null || true); chmod 600 \"\$u/.vnc/passwd\" \"\$u/.config/tigervnc/passwd\" 2>/dev/null || true; fi; done; ")
            append("(echo '$cleanPass' | vncpasswd -f > /root/.vnc/passwd 2>/dev/null || echo '$cleanPass' | tigervncpasswd -f > /root/.vnc/passwd 2>/dev/null || true); ")
            append("chmod 600 /root/.vnc/passwd 2>/dev/null || true; ")
            append("mkdir -p $userHome/.vnc $userHome/.config/tigervnc 2>/dev/null || true; ")
            append("[ -f /etc/vnc/xstartup ] && cp /etc/vnc/xstartup $userHome/.vnc/xstartup 2>/dev/null || true; ")
            append("chmod 755 $userHome/.vnc/xstartup 2>/dev/null || true; ")
            if (targetUser != "root") {
                append("chown -R $targetUser:$targetUser $userHome/.vnc $userHome/.config 2>/dev/null || true")
            }
        }
        executeOneShotCommand(container, prepScript, timeoutMs = 8000L)
    }

    private fun launchServerAndConnect(
        container: ContainerInstance,
        resolution: DesktopResolution,
        loginUser: String = _desktopState.value.selectedUser
    ) {
        sessionJob?.cancel()
        sessionJob = managerScope.launch {
            try {
                _desktopState.update { it.copy(sessionStatus = DesktopStatus.STARTING_SERVER, errorMessage = null) }

                val backend = _desktopState.value.backend
                if (backend == DesktopBackend.NATIVE_X11) {
                    launchNativeX11AndConnect(container, loginUser)
                    return@launch
                }

                val cleanPass = container.effectiveVncPassword.ifBlank { "user" }
                val width = resolution.width
                val height = resolution.height

                Log.d(TAG, "Preparing VNC environment for ${container.name} (user: $loginUser)...")
                prepareVncEnvironment(container, cleanPass, loginUser)

                val vncBaseCommand = "vncserver :1 -xstartup /etc/vnc/xstartup -geometry ${width}x${height} -depth 24 -SecurityTypes VncAuth,None -UseBlacklist=0 -localhost"
                Log.d(TAG, "Starting VNC server process as $loginUser: $vncBaseCommand")

                val targetDir = container.rootDir
                val shellPath = when {
                    File(targetDir, "usr/bin/bash").exists() || File(targetDir, "bin/bash").exists() -> "/bin/bash"
                    File(targetDir, "usr/bin/dash").exists() || File(targetDir, "bin/dash").exists() -> "/usr/bin/dash"
                    else -> "/bin/sh"
                }
                val suBin = PRootEngine.resolveSuBinary(targetDir)
                val audioEnabled = _desktopState.value.isAudioEnabled
                val selectedDe = _desktopState.value.desktopEnvironment
                val selectedLayout = _desktopState.value.layoutPreset
                val audioPrefix = if (audioEnabled) {
                    "export PULSE_SERVER=tcp:127.0.0.1:${DesktopConfigHelper.DEFAULT_PULSE_AUDIO_PORT}; export PULSE_LATENCY_MSEC=60; "
                } else {
                    ""
                }
                val dePrefix = "export LOA_DESKTOP_ENV=${selectedDe.envValue}; export LOA_LAYOUT_PRESET=${selectedLayout.envValue}; "
                val fullCommand = if (loginUser != "root") {
                    val innerCmd = "cd /home/$loginUser && export USER=$loginUser && export LOGNAME=$loginUser && export HOME=/home/$loginUser && ${dePrefix}${audioPrefix}$vncBaseCommand"
                    if (suBin != null) {
                        "$suBin -s $shellPath $loginUser -c \"$innerCmd\""
                    } else {
                        innerCmd
                    }
                } else {
                    vncBaseCommand
                }

                val cmdList = pRootEngine.buildPRootCommand(
                    config = PRootConfig(
                        rootfsDir = targetDir,
                        tmpDir = pRootEngine.tmpDir,
                        workingDir = if (loginUser == "root") "/root" else "/home/$loginUser"
                    ),
                    command = listOf(shellPath, "-c", fullCommand)
                )

                val pb = ProcessBuilder(cmdList)
                pb.directory(pRootEngine.tmpDir)
                pRootEngine.applyPRootEnvironment(pb.environment(), loginUser = loginUser, targetRootfs = targetDir)
                pb.environment()["LOA_DESKTOP_ENV"] = selectedDe.envValue
                pb.environment()["LOA_LAYOUT_PRESET"] = selectedLayout.envValue
                prepareAudioServerForSession(pb.environment())
                pb.redirectErrorStream(true)
                val proc = pb.start()
                vncServerProcess = proc

                val capturedLogs = mutableListOf<String>()
                val logJob = launch(Dispatchers.IO) {
                    try {
                        proc.inputStream.bufferedReader().useLines { lines ->
                            lines.forEach { line ->
                                Log.d(TAG, "[TigerVNC] $line")
                                synchronized(capturedLogs) {
                                    if (capturedLogs.size > 50) capturedLogs.removeAt(0)
                                    capturedLogs.add(line)
                                }
                            }
                        }
                    } catch (_: Exception) {}
                }

                // Poll for port 5901 to become available (up to 15 seconds)
                var isPortOpen = false
                val startTime = System.currentTimeMillis()
                while (System.currentTimeMillis() - startTime < 15000L) {
                    if (isTcpPortOpen("127.0.0.1", DEFAULT_VNC_PORT)) {
                        isPortOpen = true
                        break
                    }
                    if (!isProcessAlive(proc) && proc.exitValue() != 0) {
                        Log.w(TAG, "PRoot VNC process exited early with failure code: ${proc.exitValue()}")
                        break
                    }
                    delay(250)
                }

                if (!isPortOpen) {
                    val recent = synchronized(capturedLogs) { capturedLogs.joinToString("\n") }
                    val errorDetails = if (!isProcessAlive(proc) && proc.exitValue() != 0) {
                        "VNC server exited with code ${proc.exitValue()}.\n$recent"
                    } else {
                        "VNC server did not start on port $DEFAULT_VNC_PORT within 15 seconds.\n$recent"
                    }
                    throw IllegalStateException(errorDetails.trim())
                }

                Log.i(TAG, "VNC server is ready on port $DEFAULT_VNC_PORT! Connecting VncClient...")
                delay(300)
                vncClient.connect("127.0.0.1", DEFAULT_VNC_PORT, cleanPass)

            } catch (e: CancellationException) {
                Log.d(TAG, "Launch session cancelled")
            } catch (e: Exception) {
                Log.e(TAG, "Failed starting desktop session", e)
                pulseAudioServer.stop()
                _desktopState.update {
                    it.copy(
                        sessionStatus = DesktopStatus.ERROR,
                        errorMessage = e.message ?: "Failed starting desktop server",
                        startupStatusMessage = null
                    )
                }
                _isDesktopRunning.value = false
            }
        }
    }

    private suspend fun bindX11ServerService(xkbConfigRoot: String): IX11ServerInterface {
        unbindX11ServerService()
        val deferred = CompletableDeferred<IX11ServerInterface>()
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val iface = IX11ServerInterface.Stub.asInterface(service)
                if (!deferred.isCompleted && iface != null) {
                    deferred.complete(iface)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                _x11Server.value = null
            }
        }
        x11ServiceConnection = conn
        val intent = Intent(context, X11ServerService::class.java).apply {
            putExtra(X11ServerService.EXTRA_TMP_DIR, pRootEngine.tmpDir.absolutePath)
            putExtra(X11ServerService.EXTRA_DISPLAY_NUMBER, 0)
            putExtra(X11ServerService.EXTRA_XKB_CONFIG_ROOT, xkbConfigRoot)
        }
        val bound = context.bindService(intent, conn, Context.BIND_AUTO_CREATE)
        x11ServiceBound = bound
        if (!bound) {
            throw IllegalStateException("Failed to bind X11ServerService")
        }
        return withTimeout(10_000L) { deferred.await() }
    }

    private fun unbindX11ServerService() {
        val server = _x11Server.value
        _x11Server.value = null
        if (server != null) {
            runCatching {
                server.windowChanged(null)
                server.stopServer()
            }
        }
        val conn = x11ServiceConnection
        x11ServiceConnection = null
        if (conn != null && x11ServiceBound) {
            x11ServiceBound = false
            runCatching { context.unbindService(conn) }
        }
    }

    private suspend fun launchNativeX11AndConnect(
        container: ContainerInstance,
        loginUser: String
    ) {
        withContext(Dispatchers.IO) {
            DesktopConfigHelper.killOrphanedDesktopProcesses()
            pRootEngine.ensureSeccompProbeCompleted(container.rootDir)
        }

        val xkbDir = DesktopConfigHelper.resolveXkbConfigRoot(container.rootDir)
            ?: throw IllegalStateException(
                "XKB keyboard data was not found in ${container.name} (/usr/share/X11/xkb). Install xkb-data / xkeyboard-config or switch to VNC (Legacy)."
            )

        _desktopState.update {
            it.copy(startupStatusMessage = "Starting Native X11 display server (:0)...")
        }
        val binder = bindX11ServerService(xkbDir.absolutePath)
        var ready = false
        val startMs = System.currentTimeMillis()
        while (System.currentTimeMillis() - startMs < 10_000L) {
            if (!binder.asBinder().isBinderAlive) {
                unbindX11ServerService()
                throw IllegalStateException("Embedded X11 service (:x11) terminated unexpectedly.")
            }
            val startupErr = runCatching { binder.startupError }.getOrNull()
            if (!startupErr.isNullOrBlank()) {
                unbindX11ServerService()
                throw IllegalStateException(startupErr)
            }
            if (runCatching { binder.isServerReady }.getOrDefault(false)) {
                ready = true
                break
            }
            delay(100)
        }
        if (!ready) {
            unbindX11ServerService()
            throw IllegalStateException("Embedded X11 server (:0) did not become ready within 10 seconds.")
        }

        _x11Server.value = binder
        _desktopState.update {
            it.copy(startupStatusMessage = "Starting XFCE desktop environment...")
        }

        val targetDir = container.rootDir
        val userHome = if (loginUser == "root") "/root" else "/home/$loginUser"
        withContext(Dispatchers.IO) {
            val standardXstartup = DesktopConfigHelper.buildStandardXstartupScript()
            val xstartupFile = File(targetDir, "etc/vnc/xstartup")
            val etcContent = runCatching { if (xstartupFile.exists()) xstartupFile.readText() else "" }.getOrDefault("")
            if (!xstartupFile.exists() || !etcContent.contains("loa-xstartup-v3")) {
                xstartupFile.parentFile?.mkdirs()
                xstartupFile.writeText(standardXstartup)
                runCatching {
                    xstartupFile.setReadable(true, false)
                    xstartupFile.setExecutable(true, false)
                }
            }
            val userVncDir = File(targetDir, "${userHome.removePrefix("/")}/.vnc").apply { mkdirs() }
            val userXstartup = File(userVncDir, "xstartup")
            val userContent = runCatching { if (userXstartup.exists()) userXstartup.readText() else "" }.getOrDefault("")
            if (!userXstartup.exists() || (userContent.contains("DesktopConfigHelper") || userContent.contains("startxfce4") && !userContent.contains("loa-xstartup-v3"))) {
                userXstartup.writeText(xstartupFile.readText())
                runCatching {
                    userXstartup.setReadable(true, false)
                    userXstartup.setExecutable(true, false)
                }
            }
        }

        val audioEnabled = _desktopState.value.isAudioEnabled
        val selectedDe = _desktopState.value.desktopEnvironment
        val selectedLayout = _desktopState.value.layoutPreset
        val x11Cmd = DesktopConfigHelper.buildNativeX11SessionCommand(
            displayNum = 0,
            userHome = userHome,
            targetUser = loginUser,
            audioEnabled = audioEnabled,
            desktopEnv = selectedDe,
            layoutPreset = selectedLayout
        )
        val shellPath = when {
            File(targetDir, "usr/bin/bash").exists() || File(targetDir, "bin/bash").exists() -> "/bin/bash"
            File(targetDir, "usr/bin/dash").exists() || File(targetDir, "bin/dash").exists() -> "/bin/dash"
            else -> "/bin/sh"
        }
        val suBin = PRootEngine.resolveSuBinary(targetDir)
        val fullCommand = if (loginUser != "root" && suBin != null) {
            "$suBin -s $shellPath $loginUser -c '$x11Cmd'"
        } else {
            x11Cmd
        }

        val cmdList = pRootEngine.buildPRootCommand(
            config = PRootConfig(
                rootfsDir = targetDir,
                tmpDir = pRootEngine.tmpDir,
                workingDir = userHome
            ),
            command = listOf(shellPath, "-c", fullCommand)
        )
        val pb = ProcessBuilder(cmdList)
        pb.directory(pRootEngine.tmpDir)
        pRootEngine.applyPRootEnvironment(pb.environment(), loginUser = loginUser, targetRootfs = targetDir)
        pb.environment()["LOA_DESKTOP_ENV"] = selectedDe.envValue
        pb.environment()["LOA_LAYOUT_PRESET"] = selectedLayout.envValue
        prepareAudioServerForSession(pb.environment())
        pb.redirectErrorStream(true)
        val proc = pb.start()
        vncServerProcess = proc

        managerScope.launch(Dispatchers.IO) {
            try {
                proc.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> Log.d(TAG, "[NativeX11] $line") }
                }
            } catch (_: Exception) {}
        }

        val x11LogFile = File(targetDir, "${userHome.removePrefix("/")}/.vnc/x11_display_0.log")
        val xfceStartMs = System.currentTimeMillis()
        while (System.currentTimeMillis() - xfceStartMs < 45_000L) {
            if (_desktopState.value.sessionStatus == DesktopStatus.RUNNING) {
                return
            }
            if (!isProcessAlive(proc) && proc.exitValue() != 0) {
                val logTail = runCatching {
                    if (x11LogFile.exists()) x11LogFile.readLines().takeLast(12).joinToString("\n") else ""
                }.getOrDefault("")
                unbindX11ServerService()
                throw IllegalStateException("XFCE session exited with code ${proc.exitValue()}.\n$logTail".trim())
            }
            val stage = withContext(Dispatchers.IO) {
                DesktopConfigHelper.detectDesktopStartupStage()
            }
            val stageMsg = when (stage) {
                DesktopConfigHelper.DesktopStartupStage.STARTING_SESSION -> "Starting XFCE desktop session..."
                DesktopConfigHelper.DesktopStartupStage.WINDOW_MANAGER_READY -> "Loading window manager & panels..."
                DesktopConfigHelper.DesktopStartupStage.PANEL_READY -> "Loading desktop background & icons..."
                DesktopConfigHelper.DesktopStartupStage.DESKTOP_READY -> "Finishing desktop startup..."
            }
            _desktopState.update { it.copy(startupStatusMessage = stageMsg) }
            if (stage == DesktopConfigHelper.DesktopStartupStage.DESKTOP_READY) {
                delay(1000)
                break
            }
            delay(300)
        }

        _isDesktopRunning.value = true
        _desktopState.update {
            it.copy(
                sessionStatus = DesktopStatus.RUNNING,
                errorMessage = null,
                startupStatusMessage = null
            )
        }
    }

    fun stopDesktopSession() {
        val container = resolveContainer(_desktopState.value.activeContainerId)
        val wasVnc = _desktopState.value.backend == DesktopBackend.VNC
        vncClient.disconnect()
        sessionJob?.cancel()

        managerScope.launch {
            _desktopState.update { it.copy(sessionStatus = DesktopStatus.STOPPING) }
            if (container != null) {
                val stopScript = if (wasVnc) {
                    "vncserver -kill :1 2>/dev/null || true; pkill -9 -x Xvnc 2>/dev/null || pkill -9 -x Xtigervnc 2>/dev/null || true; rm -f /tmp/.X1-lock /tmp/.X11-unix/X1 /tmp/.X11-unix/X* /root/.vnc/*.pid /home/*/.vnc/*.pid 2>/dev/null || true"
                } else {
                    "pkill -9 -x xfce4-session 2>/dev/null || true; pkill -9 -x xfwm4 2>/dev/null || true; pkill -9 -x xfdesktop 2>/dev/null || true; pkill -9 -x lxqt-session 2>/dev/null || true; pkill -9 -x lxqt-panel 2>/dev/null || true; pkill -9 -x openbox 2>/dev/null || true; pkill -9 -x tint2 2>/dev/null || true; pkill -9 -x i3 2>/dev/null || true; pkill -9 -x i3bar 2>/dev/null || true; pkill -9 -x i3status 2>/dev/null || true; rm -f /tmp/.X0-lock /tmp/.X11-unix/X0 2>/dev/null || true"
                }
                executeOneShotCommand(container, stopScript, timeoutMs = 5000L)
            }
            vncServerProcess?.let { proc ->
                if (isProcessAlive(proc)) {
                    terminateProcess(proc)
                }
            }
            vncServerProcess = null
            pulseAudioServer.stop()
            unbindX11ServerService()
            withContext(Dispatchers.IO) {
                DesktopConfigHelper.killOrphanedDesktopProcesses()
            }
            _isDesktopRunning.value = false
            _desktopState.update {
                it.copy(
                    sessionStatus = DesktopStatus.IDLE,
                    errorMessage = null,
                    startupStatusMessage = null
                )
            }
        }
    }

    fun restartDesktopSession() {
        val container = resolveContainer(_desktopState.value.activeContainerId) ?: return
        val currentRes = getEffectiveResolution(_desktopState.value.resolution)
        val user = _desktopState.value.selectedUser
        managerScope.launch {
            stopDesktopSession()
            delay(800)
            launchServerAndConnect(container, currentRes, user)
        }
    }

    fun restartDesktopSessionWithResolution(resolution: DesktopResolution) {
        val container = resolveContainer(_desktopState.value.activeContainerId) ?: return
        setResolution(resolution)
        updateAvailableScreenSpace(resolution.width, resolution.height)
        val targetRes = getEffectiveResolution(resolution)
        val user = _desktopState.value.selectedUser
        managerScope.launch {
            stopDesktopSession()
            delay(800)
            launchServerAndConnect(container, targetRes, user)
        }
    }

    fun restartDesktopSessionWithUser(username: String) {
        val container = resolveContainer(_desktopState.value.activeContainerId) ?: return
        setSelectedUser(username)
        val currentRes = getEffectiveResolution(_desktopState.value.resolution)
        managerScope.launch {
            stopDesktopSession()
            delay(800)
            launchServerAndConnect(container, currentRes, username)
        }
    }

    private suspend fun executeOneShotCommand(
        container: ContainerInstance,
        command: String,
        timeoutMs: Long = 8000L
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        try {
            val targetDir = container.rootDir
            val shellPath = when {
                File(targetDir, "usr/bin/bash").exists() || File(targetDir, "bin/bash").exists() -> "/bin/bash"
                File(targetDir, "usr/bin/dash").exists() || File(targetDir, "bin/dash").exists() -> "/usr/bin/dash"
                else -> "/bin/sh"
            }
            val cmdList = pRootEngine.buildPRootCommand(
                config = PRootConfig(rootfsDir = targetDir, tmpDir = pRootEngine.tmpDir),
                command = listOf(shellPath, "-c", command)
            )
            val pb = ProcessBuilder(cmdList)
            pb.directory(pRootEngine.tmpDir)
            pRootEngine.applyPRootEnvironment(pb.environment())
            pb.redirectErrorStream(true)
            val proc = pb.start()

            val outputBuilder = StringBuilder()
            val readerJob = launch {
                try {
                    proc.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { line ->
                            outputBuilder.appendLine(line)
                        }
                    }
                } catch (_: Exception) {}
            }

            val completed = withTimeoutOrNull(timeoutMs) {
                val exit = proc.waitFor()
                readerJob.join()
                exit
            }

            if (completed == null) {
                proc.destroy()
                readerJob.cancel()
                Pair(-1, "Command timed out after ${timeoutMs}ms:\n$outputBuilder")
            } else {
                Pair(completed, outputBuilder.toString().trim())
            }
        } catch (e: java.io.IOException) {
            Log.e(TAG, "Failed to start one-shot PRoot process: ${e.message}", e)
            Pair(-1, "Process execution failed: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "One-shot PRoot command failed: ${e.message}", e)
            Pair(-1, "Command failed: ${e.message}")
        }
    }

    private fun isTcpPortOpen(host: String, port: Int): Boolean {
        return try {
            Socket().use { s ->
                s.connect(InetSocketAddress(host, port), 200)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isProcessAlive(proc: Process): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            proc.isAlive
        } else {
            try {
                proc.exitValue()
                false
            } catch (_: IllegalThreadStateException) {
                true
            }
        }
    }

    private fun terminateProcess(proc: Process) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            proc.destroyForcibly()
        } else {
            proc.destroy()
        }
    }
}
