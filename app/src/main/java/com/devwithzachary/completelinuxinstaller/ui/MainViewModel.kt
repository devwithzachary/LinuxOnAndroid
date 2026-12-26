package com.devwithzachary.completelinuxinstaller.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devwithzachary.completelinuxinstaller.BuildConfig
import com.devwithzachary.completelinuxinstaller.billing.DonationBillingClient
import com.devwithzachary.completelinuxinstaller.billing.DonationBillingState
import com.devwithzachary.completelinuxinstaller.billing.DonationPreferences
import com.devwithzachary.completelinuxinstaller.billing.DonationTier
import com.devwithzachary.completelinuxinstaller.billing.PlayBillingManager
import com.devwithzachary.completelinuxinstaller.engine.DownloadState
import com.devwithzachary.completelinuxinstaller.engine.DiagnosticsManager
import com.devwithzachary.completelinuxinstaller.engine.GitHubRelease
import com.devwithzachary.completelinuxinstaller.engine.GitHubReleaseManager
import com.devwithzachary.completelinuxinstaller.engine.InstallStepState
import com.devwithzachary.completelinuxinstaller.engine.PRootEngine
import com.devwithzachary.completelinuxinstaller.engine.RootfsManager
import com.devwithzachary.completelinuxinstaller.engine.SoftwareInstaller
import com.devwithzachary.completelinuxinstaller.engine.SystemMonitorManager
import com.devwithzachary.completelinuxinstaller.engine.SystemResourceMetrics
import com.devwithzachary.completelinuxinstaller.engine.TerminalBridge
import com.devwithzachary.completelinuxinstaller.engine.UpdateCheckResult
import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopConfigHelper
import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopSessionManager
import com.devwithzachary.completelinuxinstaller.engine.desktop.DesktopUiState
import com.devwithzachary.completelinuxinstaller.model.InstallStatus
import com.devwithzachary.completelinuxinstaller.model.LinuxDistribution
import com.devwithzachary.completelinuxinstaller.model.SoftwareCategory
import com.devwithzachary.completelinuxinstaller.model.SoftwarePackage
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.core.content.FileProvider
import com.devwithzachary.completelinuxinstaller.theme.TerminalTheme
import com.devwithzachary.completelinuxinstaller.theme.TerminalThemeCodec
import java.io.File
import java.io.InputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

import com.devwithzachary.completelinuxinstaller.R
import com.devwithzachary.completelinuxinstaller.engine.ContainerManager
import com.devwithzachary.completelinuxinstaller.engine.RootfsMigrationManager
import com.devwithzachary.completelinuxinstaller.engine.RootfsVersionInfo
import com.devwithzachary.completelinuxinstaller.engine.UpgradeState
import com.devwithzachary.completelinuxinstaller.model.ContainerInstance
import com.devwithzachary.completelinuxinstaller.model.DistroCatalog
import com.devwithzachary.completelinuxinstaller.service.PRootForegroundService
import com.devwithzachary.completelinuxinstaller.ui.screens.terminal.TerminalFonts
import com.devwithzachary.completelinuxinstaller.ui.theme.AppColorTheme
import com.devwithzachary.completelinuxinstaller.ui.theme.AppIconManager
import com.devwithzachary.completelinuxinstaller.ui.theme.AppThemeMode

enum class InitStep(val stringResId: Int) {
    VERIFYING_BINARIES(R.string.splash_init_verifying_binaries),
    CHECKING_FILESYSTEM(R.string.splash_init_checking_filesystem),
    PREPARING_ENVIRONMENT(R.string.splash_init_preparing)
}

private const val INIT_SLOW_THRESHOLD_MS = 10_000L
private const val TAG = "MainViewModel"

data class DashboardUiState(
    val isInitializing: Boolean = true,
    val initStep: InitStep = InitStep.VERIFYING_BINARIES,
    val initElapsedMs: Long = 0L,
    val splashDismissed: Boolean = false,
    val isInstalled: Boolean = false,
    val storageUsedMb: Long = 0L,
    val distroName: String = "Ubuntu 26.04 LTS (ARM64/x86_64)",
    val bindSdCard: Boolean = true,
    val isRunning: Boolean = false,
    val isVncInstalled: Boolean = false,
    val isNginxInstalled: Boolean = false,
    val isSshInstalled: Boolean = false,
    val isCodeServerInstalled: Boolean = false,
    val isWebTerminalInstalled: Boolean = false,
    val sshPort: Int = 2222,
    val rootfsVersion: RootfsVersionInfo? = null,
    val isUpgradeAvailable: Boolean = false,
    val dnsServers: List<String> = listOf("8.8.8.8", "1.1.1.1", "8.8.4.4"),
    val containerUsers: List<String> = emptyList(),
    val containers: List<com.devwithzachary.completelinuxinstaller.model.ContainerInstance> = emptyList(),
    val defaultContainerId: String = com.devwithzachary.completelinuxinstaller.engine.ContainerManager.DEFAULT_CONTAINER_ID
) {
    val isInitSlow: Boolean get() = initElapsedMs >= INIT_SLOW_THRESHOLD_MS
}

sealed class BackupState {
    data object Idle : BackupState()
    data class Processing(val message: String, val progressPercent: Int = -1) : BackupState()
    data class Success(val message: String) : BackupState()
    data class Error(val message: String) : BackupState()
}

sealed class DeleteContainerState {
    data object Idle : DeleteContainerState()
    data class Deleting(
        val containerId: String,
        val containerName: String,
        val distroName: String? = null,
        val statusMessage: String = "Deleting container..."
    ) : DeleteContainerState()
    data class Error(val containerName: String, val errorMessage: String) : DeleteContainerState()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val pRootEngine = PRootEngine(application)
    val rootfsManager = RootfsManager(application, pRootEngine)
    val containerManager = ContainerManager(application)
    val softwareInstaller = SoftwareInstaller(pRootEngine)
    val terminalBridge = TerminalBridge(pRootEngine)
    val diagnosticsManager = DiagnosticsManager(application, pRootEngine, rootfsManager, containerManager)
    val systemMonitorManager = SystemMonitorManager(application, pRootEngine, rootfsManager, containerManager, terminalBridge)
    val gitHubReleaseManager = GitHubReleaseManager(application)
    val desktopSessionManager = DesktopSessionManager(application, pRootEngine, containerManager, softwareInstaller)

    val containers: StateFlow<List<com.devwithzachary.completelinuxinstaller.model.ContainerInstance>> = containerManager.containers
    val defaultContainerId: StateFlow<String> = containerManager.defaultContainerId
    val sessions: StateFlow<List<com.devwithzachary.completelinuxinstaller.engine.TerminalSession>> = terminalBridge.sessions
    val activeSessionId: StateFlow<String?> = terminalBridge.activeSessionId
    val desktopState: StateFlow<DesktopUiState> = desktopSessionManager.desktopState
    val isDesktopRunning: StateFlow<Boolean> = desktopSessionManager.isDesktopRunning

    private val _isGitHubUpdateCheckEnabled = MutableStateFlow(gitHubReleaseManager.isUpdateCheckEnabled())
    val isGitHubUpdateCheckEnabled: StateFlow<Boolean> = _isGitHubUpdateCheckEnabled.asStateFlow()

    private val _updateCheckResult = MutableStateFlow<UpdateCheckResult?>(null)
    val updateCheckResult: StateFlow<UpdateCheckResult?> = _updateCheckResult.asStateFlow()

    private val _isCheckingForUpdates = MutableStateFlow(false)
    val isCheckingForUpdates: StateFlow<Boolean> = _isCheckingForUpdates.asStateFlow()

    fun setGitHubUpdateCheckEnabled(enabled: Boolean) {
        gitHubReleaseManager.setUpdateCheckEnabled(enabled)
        _isGitHubUpdateCheckEnabled.value = enabled
        if (!enabled) {
            _updateCheckResult.value = null
        }
    }

    fun checkForGitHubUpdates(manual: Boolean = false) {
        if (BuildConfig.IS_PLAY_STORE) return
        viewModelScope.launch {
            _isCheckingForUpdates.value = true
            try {
                val result = gitHubReleaseManager.checkForUpdates(force = manual)
                _updateCheckResult.value = result
            } catch (e: Exception) {
                Log.e(TAG, "Error checking for GitHub updates", e)
                if (manual) {
                    _updateCheckResult.value = UpdateCheckResult.Error(e.localizedMessage ?: "Network error")
                }
            } finally {
                _isCheckingForUpdates.value = false
            }
        }
    }

    fun dismissGitHubUpdate(dontAskAgain: Boolean = false, releaseTag: String? = null) {
        if (dontAskAgain) {
            setGitHubUpdateCheckEnabled(false)
        } else if (releaseTag != null) {
            gitHubReleaseManager.dismissRelease(releaseTag)
        }
        _updateCheckResult.value = null
    }

    fun clearUpdateCheckResult() {
        _updateCheckResult.value = null
    }

    private val _systemMetrics = MutableStateFlow(SystemResourceMetrics())
    val systemMetrics: StateFlow<SystemResourceMetrics> = _systemMetrics.asStateFlow()

    private val _containerMetrics = MutableStateFlow<Map<String, SystemResourceMetrics>>(emptyMap())
    val containerMetrics: StateFlow<Map<String, SystemResourceMetrics>> = _containerMetrics.asStateFlow()

    fun killProcess(pid: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            systemMonitorManager.killProcess(pid)
            refreshSystemMetrics()
        }
    }

    suspend fun refreshSystemMetrics() {
        val globalMetrics = systemMonitorManager.collectMetrics(terminalBridge.isRunning.value, null)
        _systemMetrics.value = globalMetrics

        val allContainers = containerManager.getAllContainers()
        val cMap = mutableMapOf<String, SystemResourceMetrics>()
        for (container in allContainers) {
            val isContainerTerminalRunning = terminalBridge.sessions.value.any { 
                it.containerId == container.id && it.isRunning.value 
            }
            val metrics = systemMonitorManager.collectMetrics(
                isSessionRunning = isContainerTerminalRunning,
                targetRootDir = container.rootDir
            )
            cMap[container.id] = metrics
        }
        if (allContainers.isEmpty() && rootfsManager.isInstalled()) {
            val metrics = systemMonitorManager.collectMetrics(
                isSessionRunning = terminalBridge.isRunning.value,
                targetRootDir = pRootEngine.rootfsDir
            )
            cMap[com.devwithzachary.completelinuxinstaller.engine.ContainerManager.DEFAULT_CONTAINER_ID] = metrics
        }
        _containerMetrics.value = cMap
    }

    fun getMetricsForContainer(containerId: String): SystemResourceMetrics {
        return _containerMetrics.value[containerId] ?: run {
            val container = containerManager.getContainer(containerId)
            SystemResourceMetrics(storageUsedMb = container?.storageUsedMb ?: 0L)
        }
    }

    fun triggerMetricsRefresh() {
        viewModelScope.launch(Dispatchers.IO) {
            refreshSystemMetrics()
        }
    }

    private fun startSystemMonitorLoop() {
        viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                try {
                    refreshSystemMetrics()
                } catch (_: Exception) {}
                kotlinx.coroutines.delay(2500)
            }
        }
    }

    private val prefs = application.getSharedPreferences("terminal_theme_prefs", Context.MODE_PRIVATE)

    private fun loadSshPort(): Int {
        val port = prefs.getInt("ssh_port", 2222)
        return if (port in 1..65535) port else 2222
    }

    private val _sshPort = MutableStateFlow(loadSshPort())
    val sshPort: StateFlow<Int> = _sshPort.asStateFlow()

    private val _dnsServers = MutableStateFlow(rootfsManager.getDnsServers())
    val dnsServers: StateFlow<List<String>> = _dnsServers.asStateFlow()

    private val _upgradeState = MutableStateFlow<UpgradeState>(UpgradeState.Idle)
    val upgradeState: StateFlow<UpgradeState> = _upgradeState.asStateFlow()

    private val _customThemes = MutableStateFlow(loadCustomThemes())
    val customThemes: StateFlow<List<TerminalTheme>> = _customThemes.asStateFlow()

    private val _terminalTheme = MutableStateFlow(loadTerminalTheme())
    val terminalTheme: StateFlow<TerminalTheme> = _terminalTheme.asStateFlow()

    private val _terminalFontSize = MutableStateFlow(loadTerminalFontSize())
    val terminalFontSize: StateFlow<Int> = _terminalFontSize.asStateFlow()

    private val _terminalFontFamily = MutableStateFlow(loadTerminalFontFamily())
    val terminalFontFamily: StateFlow<String> = _terminalFontFamily.asStateFlow()

    private val _nerdFontFallbackEnabled = MutableStateFlow(loadNerdFontFallbackEnabled())
    val nerdFontFallbackEnabled: StateFlow<Boolean> = _nerdFontFallbackEnabled.asStateFlow()

    private val _customFonts = MutableStateFlow(TerminalFonts.listCustomFonts(application))
    val customFonts: StateFlow<List<TerminalFonts.CustomFontEntry>> = _customFonts.asStateFlow()

    private val _appThemeMode = MutableStateFlow(loadAppThemeMode())
    val appThemeMode: StateFlow<AppThemeMode> = _appThemeMode.asStateFlow()

    private val _useDynamicColor = MutableStateFlow(loadUseDynamicColor())
    val useDynamicColor: StateFlow<Boolean> = _useDynamicColor.asStateFlow()

    private val donationPreferences = DonationPreferences(prefs)
    private val billingManager: DonationBillingClient = PlayBillingManager(
        context = application,
        preferences = donationPreferences,
        onTierUnlocked = { tier -> onDonationTierUnlocked(tier) }
    ).also {
        if (BuildConfig.IS_PLAY_STORE) {
            it.startConnection()
        }
    }
    val donationBillingState: StateFlow<DonationBillingState> = billingManager.state

    private val _appColorTheme = MutableStateFlow(loadAppColorTheme())
    val appColorTheme: StateFlow<AppColorTheme> = _appColorTheme.asStateFlow()

    private val _dashboardState = MutableStateFlow(
        DashboardUiState(
            sshPort = loadSshPort(),
            dnsServers = rootfsManager.getDnsServers(),
            storageUsedMb = rootfsManager.getCachedStorageUsedMb()
        )
    )
    val dashboardState: StateFlow<DashboardUiState> = _dashboardState.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    private val _backupState = MutableStateFlow<BackupState>(BackupState.Idle)
    val backupState: StateFlow<BackupState> = _backupState.asStateFlow()

    private val _deleteContainerState = MutableStateFlow<DeleteContainerState>(DeleteContainerState.Idle)
    val deleteContainerState: StateFlow<DeleteContainerState> = _deleteContainerState.asStateFlow()

    fun dismissDeleteContainerError() {
        _deleteContainerState.value = DeleteContainerState.Idle
    }

    private val _packages = MutableStateFlow(SoftwarePackage.getPresets(loadSshPort()))
    val packages: StateFlow<List<SoftwarePackage>> = _packages.asStateFlow()

    private val _defaultTerminalUser = MutableStateFlow(loadDefaultTerminalUser())
    val defaultTerminalUser: StateFlow<String> = _defaultTerminalUser.asStateFlow()

    private fun loadKeepAliveEnabled(): Boolean {
        return prefs.getBoolean("keep_alive_enabled", true)
    }

    private val _isKeepAliveEnabled = MutableStateFlow(loadKeepAliveEnabled())
    val isKeepAliveEnabled: StateFlow<Boolean> = _isKeepAliveEnabled.asStateFlow()

    private fun loadHasSeenWelcome(): Boolean {
        return prefs.getBoolean("has_seen_welcome", false)
    }

    private val _hasSeenWelcome = MutableStateFlow(loadHasSeenWelcome())
    val hasSeenWelcome: StateFlow<Boolean> = _hasSeenWelcome.asStateFlow()

    fun completeWelcome() {
        prefs.edit().putBoolean("has_seen_welcome", true).apply()
        _hasSeenWelcome.value = true
        markWhatsNewSeen()
    }

    private val whatsNewPrefs = application.getSharedPreferences("whats_new_prefs", Context.MODE_PRIVATE)
    private val _isShowWhatsNewOnUpdateEnabled = MutableStateFlow(
        whatsNewPrefs.getBoolean("show_whats_new_on_update", true)
    )
    val isShowWhatsNewOnUpdateEnabled: StateFlow<Boolean> = _isShowWhatsNewOnUpdateEnabled.asStateFlow()

    fun setShowWhatsNewOnUpdateEnabled(enabled: Boolean) {
        whatsNewPrefs.edit().putBoolean("show_whats_new_on_update", enabled).apply()
        _isShowWhatsNewOnUpdateEnabled.value = enabled
    }

    fun markWhatsNewSeen(
        versionKey: String = com.devwithzachary.completelinuxinstaller.ui.screens.whatsnew.CURRENT_WHATS_NEW_RELEASE.versionKey
    ) {
        whatsNewPrefs.edit().putString("last_seen_whats_new_version", versionKey).apply()
    }

    fun shouldAutoShowWhatsNew(
        versionKey: String = com.devwithzachary.completelinuxinstaller.ui.screens.whatsnew.CURRENT_WHATS_NEW_RELEASE.versionKey
    ): Boolean {
        val lastSeen = whatsNewPrefs.getString("last_seen_whats_new_version", "") ?: ""
        return com.devwithzachary.completelinuxinstaller.ui.screens.whatsnew.WhatsNewLogic.shouldAutoShowWhatsNew(
            isEnabled = _isShowWhatsNewOnUpdateEnabled.value,
            lastSeenVersion = lastSeen,
            currentVersionKey = versionKey
        )
    }

    fun resetWelcome() {
        prefs.edit().putBoolean("has_seen_welcome", false).apply()
        _hasSeenWelcome.value = false
    }

    fun toggleKeepAlive() {
        val next = !_isKeepAliveEnabled.value
        prefs.edit().putBoolean("keep_alive_enabled", next).apply()
        _isKeepAliveEnabled.value = next
        if (!next) {
            PRootForegroundService.stop(getApplication())
        } else if (terminalBridge.isRunning.value) {
            PRootForegroundService.start(getApplication())
        }
    }

    private fun loadKeepScreenOnEnabled(): Boolean {
        return prefs.getBoolean("terminal_keep_screen_on", true)
    }

    private val _isKeepScreenOnEnabled = MutableStateFlow(loadKeepScreenOnEnabled())
    val isKeepScreenOnEnabled: StateFlow<Boolean> = _isKeepScreenOnEnabled.asStateFlow()

    fun setKeepScreenOnEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("terminal_keep_screen_on", enabled).apply()
        _isKeepScreenOnEnabled.value = enabled
    }

    private val _requestedScreen = MutableStateFlow<AppScreen?>(null)
    val requestedScreen: StateFlow<AppScreen?> = _requestedScreen.asStateFlow()

    fun navigateToScreen(screen: AppScreen) {
        _requestedScreen.value = screen
    }

    fun clearRequestedScreen() {
        _requestedScreen.value = null
    }

    val isSessionRunning = terminalBridge.isRunning

    fun setDnsServers(servers: List<String>, containerId: String? = null) {
        setContainerDns(servers, containerId)
    }

    fun upgradeRootfs(containerId: String? = null) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        viewModelScope.launch {
            rootfsManager.upgradeRootfs(targetDir, containerName = container?.name, hostName = container?.let { containerManager.hostnameForContainer(it.id) }).collect { state ->
                _upgradeState.value = state
                if (state is UpgradeState.Success) {
                    refreshStatus()
                }
            }
        }
    }

    fun dismissUpgradeState() {
        _upgradeState.value = UpgradeState.Idle
    }

    suspend fun generateDebugReport(): String {
        val info = diagnosticsManager.collect(sessionRunning = terminalBridge.isRunning.value)
        return DiagnosticsManager.buildReport(info)
    }

    fun setSshPort(port: Int) {
        val validPort = if (port in 1..65535) port else 2222
        prefs.edit().putInt("ssh_port", validPort).apply()
        _sshPort.value = validPort

        val currentPackages = _packages.value.map { pkg ->
            if (pkg.id == "openssh_server") {
                pkg.copy(
                    launchCommand = SoftwarePackage.buildSshLaunchCommand(validPort),
                    postInstallNotes = SoftwarePackage.buildSshPostInstallNotes(validPort)
                )
            } else {
                pkg
            }
        }
        _packages.value = currentPackages
        _dashboardState.value = _dashboardState.value.copy(sshPort = validPort)
    }

    private fun loadTerminalFontSize(): Int {
        return prefs.getInt("terminal_font_size", 13)
    }

    private fun loadTerminalFontFamily(): String {
        val saved = prefs.getString("terminal_font_family", TerminalFonts.DEFAULT_FONT)
        return TerminalFonts.normalizeFontName(saved)
    }

    fun setTerminalFontSize(size: Int) {
        val clampedSize = size.coerceIn(10, 24)
        prefs.edit().putInt("terminal_font_size", clampedSize).apply()
        _terminalFontSize.value = clampedSize
    }

    fun setTerminalFontFamily(family: String) {
        val normalized = TerminalFonts.normalizeFontName(family)
        prefs.edit().putString("terminal_font_family", normalized).apply()
        _terminalFontFamily.value = normalized
    }

    private fun loadNerdFontFallbackEnabled(): Boolean {
        return prefs.getBoolean("terminal_nerd_font_fallback", true)
    }

    fun setNerdFontFallbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("terminal_nerd_font_fallback", enabled).apply()
        _nerdFontFallbackEnabled.value = enabled
    }

    fun importCustomFont(fileName: String, inputStream: InputStream): Result<TerminalFonts.CustomFontEntry> {
        val result = TerminalFonts.importCustomFont(getApplication(), fileName, inputStream)
        result.onSuccess { entry ->
            _customFonts.value = TerminalFonts.listCustomFonts(getApplication())
            setTerminalFontFamily(entry.id)
        }
        return result
    }

    fun deleteCustomFont(fontId: String) {
        TerminalFonts.deleteCustomFont(getApplication(), fontId)
        _customFonts.value = TerminalFonts.listCustomFonts(getApplication())
        if (_terminalFontFamily.value == fontId) {
            setTerminalFontFamily(TerminalFonts.DEFAULT_FONT)
        }
    }

    private fun loadAppThemeMode(): AppThemeMode {
        return AppThemeMode.fromStorageKey(prefs.getString("app_theme_mode", AppThemeMode.SYSTEM.storageKey))
    }

    fun setAppThemeMode(mode: AppThemeMode) {
        prefs.edit().putString("app_theme_mode", mode.storageKey).apply()
        _appThemeMode.value = mode
    }

    private fun loadUseDynamicColor(): Boolean {
        return prefs.getBoolean("use_dynamic_color", true)
    }

    fun setUseDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean("use_dynamic_color", enabled).apply()
        _useDynamicColor.value = enabled
        if (enabled && _appColorTheme.value != AppColorTheme.CLASSIC) {
            setAppColorTheme(AppColorTheme.CLASSIC)
        }
    }

    private fun loadAppColorTheme(): AppColorTheme {
        if (!BuildConfig.IS_PLAY_STORE) return AppColorTheme.CLASSIC
        val saved = donationPreferences.getActiveColorTheme()
        val requiredTier = DonationTier.fromTheme(saved)
        return if (requiredTier == null || requiredTier in donationPreferences.getUnlockedTiers()) {
            saved
        } else {
            AppColorTheme.CLASSIC
        }
    }

    fun setAppColorTheme(theme: AppColorTheme) {
        val targetTheme = if (theme == AppColorTheme.CLASSIC) {
            AppColorTheme.CLASSIC
        } else {
            val requiredTier = DonationTier.fromTheme(theme)
            if (BuildConfig.IS_PLAY_STORE && requiredTier != null && requiredTier in donationPreferences.getUnlockedTiers()) {
                theme
            } else {
                AppColorTheme.CLASSIC
            }
        }
        donationPreferences.setActiveColorTheme(targetTheme)
        _appColorTheme.value = targetTheme
        if (targetTheme != AppColorTheme.CLASSIC && _useDynamicColor.value) {
            prefs.edit().putBoolean("use_dynamic_color", false).apply()
            _useDynamicColor.value = false
        }
        AppIconManager.applyAppIcon(getApplication(), targetTheme)
    }

    private fun onDonationTierUnlocked(tier: DonationTier) {
        setAppColorTheme(tier.colorTheme)
    }

    fun launchDonationPurchase(activity: Activity, tier: DonationTier) {
        if (!BuildConfig.IS_PLAY_STORE) return
        billingManager.launchDonationPurchase(activity, tier)
    }

    fun simulateDebugDonation(tier: DonationTier) {
        if (!BuildConfig.IS_PLAY_STORE || !BuildConfig.DEBUG) return
        billingManager.simulateDebugDonation(tier)
    }

    fun clearDonationMessages() {
        billingManager.clearMessages()
    }

    private fun loadDefaultTerminalUser(): String {
        val savedUser = prefs.getString("default_terminal_user", null)
        if (!savedUser.isNullOrBlank()) {
            return savedUser
        }
        val users = rootfsManager.getContainerUsers()
        return users.firstOrNull() ?: "root"
    }

    fun setDefaultTerminalUser(username: String) {
        prefs.edit().putString("default_terminal_user", username).apply()
        _defaultTerminalUser.value = username
    }

    private var initJob: kotlinx.coroutines.Job? = null
    private var initGeneration = 0

    fun dismissSplash() {
        initGeneration++
        _dashboardState.value = _dashboardState.value.copy(
            isInitializing = false,
            splashDismissed = true
        )
    }

    fun retryInit() {
        _dashboardState.value = _dashboardState.value.copy(
            isInitializing = true,
            splashDismissed = false,
            initElapsedMs = 0L
        )
        startInitialization()
    }

    private fun startInitialization() {
        val gen = ++initGeneration
        val startMs = System.currentTimeMillis()
        initJob?.cancel()
        initJob = viewModelScope.launch {
            val watchdog = launch {
                while (isActive && _dashboardState.value.isInitializing) {
                    kotlinx.coroutines.delay(1000)
                    val elapsed = System.currentTimeMillis() - startMs
                    if (!_dashboardState.value.isInitializing) break
                    _dashboardState.value = _dashboardState.value.copy(
                        initElapsedMs = elapsed
                    )
                }
            }
            try {
                _dashboardState.value = _dashboardState.value.copy(initStep = InitStep.VERIFYING_BINARIES)
                pRootEngine.ensurePRootExecutable()
                kotlinx.coroutines.delay(200)

                _dashboardState.value = _dashboardState.value.copy(initStep = InitStep.CHECKING_FILESYSTEM)
                refreshStatusInternal()
                kotlinx.coroutines.delay(250)

                _dashboardState.value = _dashboardState.value.copy(initStep = InitStep.PREPARING_ENVIRONMENT)
                kotlinx.coroutines.delay(250)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Startup initialization failed", e)
            } finally {
                watchdog.cancel()
                if (gen == initGeneration) {
                    _dashboardState.value = _dashboardState.value.copy(
                        isInitializing = false,
                        initElapsedMs = System.currentTimeMillis() - startMs
                    )

                    // Check for GitHub updates in background (throttled to once every 24h)
                    if (!BuildConfig.IS_PLAY_STORE) {
                        viewModelScope.launch {
                            kotlinx.coroutines.delay(1500)
                            if (gitHubReleaseManager.isUpdateCheckEnabled()) {
                                checkForGitHubUpdates(manual = false)
                            }
                        }
                    }
                }
            }
        }
    }

    init {
        PRootForegroundService.isTerminalActiveProvider = { terminalBridge.isRunning.value }
        PRootForegroundService.rootfsDirProvider = { pRootEngine.rootfsDir }
        PRootForegroundService.sshPortProvider = { _sshPort.value }
        PRootForegroundService.onStopSessionRequested = { stopTerminalSession() }

        startInitialization()
        startSystemMonitorLoop()
    }

    private fun loadCustomThemes(): List<TerminalTheme> {
        val savedJson = prefs.getString("custom_themes_json", null)
        if (!savedJson.isNullOrBlank()) {
            return TerminalThemeCodec.deserializeList(savedJson)
        }
        // Migrate legacy single custom theme if it was previously saved
        if (prefs.contains("custom_fg") || prefs.contains("custom_bg") || prefs.contains("custom_ansi")) {
            val legacy = loadLegacyCustomTheme()
            persistCustomThemes(listOf(legacy))
            return listOf(legacy)
        }
        return emptyList()
    }

    private fun persistCustomThemes(list: List<TerminalTheme>) {
        prefs.edit()
            .putString("custom_themes_json", TerminalThemeCodec.serializeList(list))
            .apply()
    }

    private fun loadTerminalTheme(): TerminalTheme {
        val themeId = prefs.getString("theme_id", TerminalTheme.DEFAULT.id) ?: TerminalTheme.DEFAULT.id
        val theme = (_customThemes.value.firstOrNull { it.id == themeId }
            ?: if (themeId == "custom") _customThemes.value.firstOrNull() else null)
            ?: TerminalTheme.getById(themeId)
        terminalBridge.applyTheme(theme)
        return theme
    }

    private fun loadLegacyCustomTheme(): TerminalTheme {
        val defaultCustom = TerminalTheme.DEFAULT.copy(id = "custom", name = "Custom", isCustom = true)
        val fgHex = prefs.getString("custom_fg", TerminalTheme.colorToHex(defaultCustom.defaultFg)) ?: ""
        val bgHex = prefs.getString("custom_bg", TerminalTheme.colorToHex(defaultCustom.defaultBg)) ?: ""
        val cursorHex = prefs.getString("custom_cursor", TerminalTheme.colorToHex(defaultCustom.cursorColor)) ?: ""
        val selHex = prefs.getString("custom_selection", TerminalTheme.colorToHex(defaultCustom.selectionColor)) ?: ""
        val ansiHexStr = prefs.getString("custom_ansi", "") ?: ""

        val fg = TerminalTheme.hexToColor(fgHex, defaultCustom.defaultFg)
        val bg = TerminalTheme.hexToColor(bgHex, defaultCustom.defaultBg)
        val cursor = TerminalTheme.hexToColor(cursorHex, defaultCustom.cursorColor)
        val sel = TerminalTheme.hexToColor(selHex, defaultCustom.selectionColor)

        val ansiList = if (ansiHexStr.isNotBlank()) {
            val parts = ansiHexStr.split(",")
            if (parts.size >= 16) {
                parts.take(16).mapIndexed { idx, hex ->
                    TerminalTheme.hexToColor(hex, defaultCustom.ansiColors.getOrElse(idx) { Color.White })
                }
            } else defaultCustom.ansiColors
        } else defaultCustom.ansiColors

        return TerminalTheme(
            id = "custom",
            name = "Custom",
            defaultFg = fg,
            defaultBg = bg,
            cursorColor = cursor,
            selectionColor = sel,
            ansiColors = ansiList,
            isCustom = true
        )
    }

    fun setTerminalTheme(themeId: String) {
        val theme = _customThemes.value.firstOrNull { it.id == themeId }
            ?: TerminalTheme.getById(themeId)
        prefs.edit().putString("theme_id", theme.id).apply()
        terminalBridge.applyTheme(theme)
        _terminalTheme.value = theme
    }

    fun saveCustomTheme(
        themeId: String?,
        name: String,
        fg: Color,
        bg: Color,
        cursorColor: Color,
        selectionColor: Color,
        ansiColors: List<Color>
    ): TerminalTheme {
        val cleanName = name.trim().ifEmpty { "Custom Theme" }
        val normalizedId = if (!themeId.isNullOrBlank() && _customThemes.value.any { it.id == themeId }) {
            themeId
        } else {
            "custom_${UUID.randomUUID().toString().take(8)}"
        }

        val savedTheme = TerminalTheme(
            id = normalizedId,
            name = cleanName,
            defaultFg = fg,
            defaultBg = bg,
            cursorColor = cursorColor,
            selectionColor = selectionColor,
            ansiColors = ansiColors.take(16),
            isCustom = true
        )

        val existingIdx = _customThemes.value.indexOfFirst { it.id == normalizedId }
        val updatedList = if (existingIdx >= 0) {
            _customThemes.value.toMutableList().apply { set(existingIdx, savedTheme) }
        } else {
            _customThemes.value + savedTheme
        }

        _customThemes.value = updatedList
        persistCustomThemes(updatedList)
        prefs.edit().putString("theme_id", savedTheme.id).apply()
        terminalBridge.applyTheme(savedTheme)
        _terminalTheme.value = savedTheme
        return savedTheme
    }

    fun deleteCustomTheme(themeId: String) {
        val updated = _customThemes.value.filterNot { it.id == themeId }
        _customThemes.value = updated
        persistCustomThemes(updated)
        if (_terminalTheme.value.id == themeId) {
            setTerminalTheme(TerminalTheme.DEFAULT.id)
        }
    }

    fun importCustomTheme(rawText: String): Result<TerminalTheme> {
        val existingNames = _customThemes.value.map { it.name.lowercase() }.toSet()
        val parsed = TerminalThemeCodec.importTheme(rawText)
        return parsed.map { imported ->
            var candidateName = imported.name
            var suffix = 2
            while (candidateName.lowercase() in existingNames) {
                candidateName = "${imported.name} ($suffix)"
                suffix++
            }
            saveCustomTheme(
                themeId = null,
                name = candidateName,
                fg = imported.defaultFg,
                bg = imported.defaultBg,
                cursorColor = imported.cursorColor,
                selectionColor = imported.selectionColor,
                ansiColors = imported.ansiColors
            )
        }
    }

    fun updateCustomTheme(
        fg: Color,
        bg: Color,
        cursorColor: Color,
        selectionColor: Color,
        ansiColors: List<Color>
    ) {
        val activeCustom = _terminalTheme.value.takeIf { it.isCustom }
            ?: _customThemes.value.firstOrNull { it.id == "custom" }
        saveCustomTheme(
            themeId = activeCustom?.id,
            name = activeCustom?.name ?: "Custom",
            fg = fg,
            bg = bg,
            cursorColor = cursorColor,
            selectionColor = selectionColor,
            ansiColors = ansiColors
        )
    }

    suspend fun refreshStatusInternal() = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        containerManager.loadAndMigrateContainers()
        val allContainers = containerManager.getAllContainers()
        val defaultContainer = containerManager.getDefaultContainer()
        val defaultDir = defaultContainer?.rootDir ?: pRootEngine.rootfsDir
        val installed = (allContainers.any { it.isInstalled }) || rootfsManager.isInstalled()
        val rootfsDir = defaultDir

        // Sync individual package states against rootfs file system package tracking file and binaries
        val packageVersions = if (installed) RootfsMigrationManager.readPackageVersions(rootfsDir) else emptyMap()

        val hasVnc = installed && (
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/vncserver") ||
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/tigervncserver") ||
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/startxfce4") ||
            packageVersions.containsKey("xfce_desktop")
        )
        val hasNginx = installed && (
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/sbin/nginx") ||
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/nginx") ||
            packageVersions.containsKey("nginx_web")
        )
        val hasSsh = installed && (
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/sbin/sshd") ||
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/sshd") ||
            packageVersions.containsKey("openssh_server")
        )
        val hasCodeServer = installed && (
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/code-server") ||
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/local/bin/code-server") ||
            packageVersions.containsKey("code_server")
        )
        val hasTtyd = installed && (
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/ttyd") ||
            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/local/bin/ttyd") ||
            packageVersions.containsKey("web_terminal")
        )
        val users = if (installed) rootfsManager.getContainerUsers() else emptyList()

        val syncedPackages = _packages.value.map { pkg ->
            if (pkg.status == InstallStatus.INSTALLING || pkg.status == InstallStatus.UNINSTALLING) {
                pkg
            } else if (!installed) {
                pkg.copy(
                    status = InstallStatus.NOT_INSTALLED,
                    hasUpgradeAvailable = false,
                    progressMessage = "",
                    installLogs = ""
                )
            } else {
                val hasExpectedBinaries = pkg.expectedBinaries.isNotEmpty() &&
                        pkg.expectedBinaries.all { SoftwarePackage.isBinaryPresent(rootfsDir, it) }
                val hasAnyExpectedBinary = pkg.expectedBinaries.isEmpty() ||
                        pkg.expectedBinaries.any { SoftwarePackage.isBinaryPresent(rootfsDir, it) }

                val isPkgInstalled = (packageVersions.containsKey(pkg.id) && hasAnyExpectedBinary) ||
                        hasExpectedBinaries ||
                        (pkg.id.startsWith("custom_") && run {
                            val binaryName = pkg.id.removePrefix("custom_")
                            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/$binaryName") ||
                            SoftwarePackage.isBinaryPresent(rootfsDir, "usr/sbin/$binaryName") ||
                            SoftwarePackage.isBinaryPresent(rootfsDir, "bin/$binaryName")
                        })
                val actualStatus = if (isPkgInstalled) InstallStatus.INSTALLED else pkg.status.takeIf { it == InstallStatus.FAILED } ?: InstallStatus.NOT_INSTALLED
                val installedVer = if (isPkgInstalled) (packageVersions[pkg.id] ?: 1) else pkg.version
                val hasUpgrade = isPkgInstalled && (installedVer < pkg.version)

                pkg.copy(status = actualStatus, hasUpgradeAvailable = hasUpgrade)
            }
        }
        _packages.value = syncedPackages

        val defaultUserForContainer = defaultContainer?.defaultUser ?: users.firstOrNull() ?: "root"
        val savedUser = prefs.getString("default_terminal_user", null)
        if (savedUser.isNullOrBlank() || (savedUser != "root" && !users.contains(savedUser))) {
            prefs.edit().putString("default_terminal_user", defaultUserForContainer).apply()
            _defaultTerminalUser.value = defaultUserForContainer
        } else if (defaultContainer != null && defaultContainer.defaultUser.isNotBlank()) {
            _defaultTerminalUser.value = defaultContainer.defaultUser
        }

        val rootfsVersion = if (installed) rootfsManager.getRootfsVersion() else null
        val isUpgradeAvail = if (installed) rootfsManager.isUpgradeAvailable() else false
        val currentDns = rootfsManager.getDnsServers()
        _dnsServers.value = currentDns

        val totalContainerStorage = allContainers.sumOf { it.storageUsedMb }.takeIf { it > 0L }
            ?: defaultContainer?.storageUsedMb?.takeIf { it > 0L }
            ?: (if (installed) rootfsManager.getCachedStorageUsedMb() else 0L)

        _dashboardState.value = _dashboardState.value.copy(
            isInstalled = installed,
            isRunning = terminalBridge.isRunning.value,
            isVncInstalled = hasVnc,
            isNginxInstalled = hasNginx,
            isSshInstalled = hasSsh,
            isCodeServerInstalled = hasCodeServer,
            isWebTerminalInstalled = hasTtyd,
            sshPort = _sshPort.value,
            rootfsVersion = rootfsVersion,
            isUpgradeAvailable = isUpgradeAvail,
            dnsServers = currentDns,
            containerUsers = users,
            storageUsedMb = totalContainerStorage,
            containers = allContainers,
            defaultContainerId = containerManager.defaultContainerId.value,
            distroName = defaultContainer?.distroName ?: "Ubuntu 26.04 LTS"
        )

        if (installed) {
            triggerAsyncStorageCalculation()
        }
    }

    fun getPackagesForContainer(containerId: String): List<SoftwarePackage> {
        val container = containerManager.getContainer(containerId)
        val rootfsDir = container?.rootDir ?: return _packages.value
        val installed = container.isInstalled && rootfsDir.exists()
        val packageVersions = if (installed) RootfsMigrationManager.readPackageVersions(rootfsDir) else emptyMap()
        val distroDef = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.getById(container.distroId.ifBlank { container.distroName })
        val containerPresets = SoftwarePackage.getPresetsForContainer(container, _sshPort.value).associateBy { it.id }

        val supportedPackages = _packages.value.filter { pkg -> distroDef.id !in pkg.unsupportedDistros }

        return supportedPackages.map { pkg ->
            val basePkg = containerPresets[pkg.id] ?: pkg
            val effectiveLaunchCommand = distroDef.getSoftwarePackageLaunchCommand(pkg.id, _sshPort.value, container) ?: basePkg.launchCommand
            val effectiveBinaries = distroDef.getSoftwarePackageExpectedBinaries(pkg.id) ?: basePkg.expectedBinaries
            val effectiveVersion = distroDef.getSoftwarePackageVersion(pkg.id) ?: basePkg.version
            val hasDistroSpecificBinaries = distroDef.getSoftwarePackageExpectedBinaries(pkg.id) != null

            if (pkg.status == InstallStatus.INSTALLING || pkg.status == InstallStatus.UNINSTALLING) {
                pkg.copy(
                    launchCommand = effectiveLaunchCommand,
                    postInstallNotes = basePkg.postInstallNotes,
                    expectedBinaries = effectiveBinaries,
                    isBeta = basePkg.isBeta,
                    version = effectiveVersion
                )
            } else if (!installed) {
                pkg.copy(
                    status = InstallStatus.NOT_INSTALLED,
                    hasUpgradeAvailable = false,
                    launchCommand = effectiveLaunchCommand,
                    postInstallNotes = basePkg.postInstallNotes,
                    expectedBinaries = effectiveBinaries,
                    isBeta = basePkg.isBeta,
                    version = effectiveVersion
                )
            } else {
                val hasExpectedBinaries = effectiveBinaries.isNotEmpty() &&
                        effectiveBinaries.all { SoftwarePackage.isBinaryPresent(rootfsDir, it) }
                val hasAnyExpectedBinary = effectiveBinaries.isEmpty() ||
                        effectiveBinaries.any { SoftwarePackage.isBinaryPresent(rootfsDir, it) }

                val isPkgInstalled = if (hasDistroSpecificBinaries) {
                    hasExpectedBinaries
                } else {
                    (packageVersions.containsKey(pkg.id) && hasAnyExpectedBinary) ||
                            hasExpectedBinaries ||
                            (pkg.id.startsWith("custom_") && run {
                                val binaryName = pkg.id.removePrefix("custom_")
                                SoftwarePackage.isBinaryPresent(rootfsDir, "usr/bin/$binaryName") ||
                                SoftwarePackage.isBinaryPresent(rootfsDir, "usr/sbin/$binaryName") ||
                                SoftwarePackage.isBinaryPresent(rootfsDir, "bin/$binaryName")
                            })
                }
                val actualStatus = if (isPkgInstalled) InstallStatus.INSTALLED else pkg.status.takeIf { it == InstallStatus.FAILED } ?: InstallStatus.NOT_INSTALLED
                val installedVer = if (isPkgInstalled) (packageVersions[pkg.id] ?: 1) else effectiveVersion
                val hasUpgrade = isPkgInstalled && (installedVer < effectiveVersion)

                pkg.copy(
                    status = actualStatus,
                    hasUpgradeAvailable = hasUpgrade,
                    launchCommand = effectiveLaunchCommand,
                    postInstallNotes = basePkg.postInstallNotes,
                    expectedBinaries = effectiveBinaries,
                    isBeta = basePkg.isBeta,
                    version = effectiveVersion
                )
            }
        }
    }

    private var storageCalculationJob: kotlinx.coroutines.Job? = null

    private fun triggerAsyncStorageCalculation() {
        storageCalculationJob?.cancel()
        storageCalculationJob = viewModelScope.launch(Dispatchers.IO) {
            containerManager.refreshContainerStorage(rootfsManager)
            val updatedContainers = containerManager.getAllContainers()
            val totalFreshStorageMb = updatedContainers.sumOf { it.storageUsedMb }.takeIf { it > 0L }
                ?: (containerManager.getDefaultContainer()?.storageUsedMb ?: 0L)
            _dashboardState.value = _dashboardState.value.copy(
                containers = updatedContainers,
                storageUsedMb = totalFreshStorageMb
            )
            refreshSystemMetrics()
        }
    }

    fun refreshStatus() {
        viewModelScope.launch {
            refreshStatusInternal()
        }
    }

    fun installUbuntu() {
        viewModelScope.launch {
            val distro = LinuxDistribution.defaultForArch(android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "")
            rootfsManager.downloadAndInstallUbuntu(distro).collect { state ->
                _downloadState.value = state
                if (state is DownloadState.Success) {
                    refreshStatus()
                }
            }
        }
    }

    fun installDistro(
        distroDef: com.devwithzachary.completelinuxinstaller.model.DistroDefinition,
        containerName: String = "",
        rootPassword: String = "root",
        username: String = "user",
        userPassword: String = "user"
    ) {
        viewModelScope.launch {
            val containerId = "container_" + System.currentTimeMillis()
            val finalName = containerName.ifBlank { distroDef.name }
            val container = containerManager.createContainerEntry(
                id = containerId,
                name = finalName,
                distroId = distroDef.id,
                defaultUser = username.ifBlank { "user" },
                defaultShell = distroDef.defaultShell,
                userPassword = userPassword
            )
            rootfsManager.downloadAndInstallDistro(
                targetDir = container.rootDir,
                distroDef = distroDef,
                containerName = finalName,
                rootPassword = rootPassword,
                username = username,
                userPassword = userPassword
            ).collect { state ->
                _downloadState.value = state
                if (state is DownloadState.Success) {
                    containerManager.setDefaultContainer(containerId)
                    refreshStatus()
                } else if (state is DownloadState.Error) {
                    containerManager.deleteContainer(containerId)
                    refreshStatus()
                }
            }
        }
    }

    fun installCustomRootfs(
        archiveUri: Uri,
        archiveFileName: String,
        archiveSizeBytes: Long,
        containerName: String,
        configureAccounts: Boolean,
        rootPassword: String = "root",
        username: String = "user",
        userPassword: String = "user"
    ) {
        viewModelScope.launch {
            val containerId = "container_" + System.currentTimeMillis()
            val finalName = containerName.ifBlank { "Custom Linux" }
            val cleanUser = username.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifEmpty { "user" }
            val initialUser = if (configureAccounts) cleanUser else "root"
            val initialUserPass = if (configureAccounts) userPassword else ""

            val container = containerManager.createContainerEntry(
                id = containerId,
                name = finalName,
                distroId = "ubuntu_26_04",
                defaultUser = initialUser,
                defaultShell = "/bin/sh",
                userPassword = initialUserPass
            )

            rootfsManager.importCustomRootfs(
                archiveUri = archiveUri,
                archiveFileName = archiveFileName,
                archiveSizeBytes = archiveSizeBytes,
                targetDir = container.rootDir,
                containerName = finalName,
                configureAccounts = configureAccounts,
                rootPassword = rootPassword,
                username = cleanUser,
                userPassword = userPassword
            ).collect { state ->
                _downloadState.value = state
                if (state is DownloadState.Success) {
                    val info = state.detectedInfo
                    if (info != null) {
                        val current = containerManager.getContainer(containerId) ?: container
                        val matchedColor = DistroCatalog.getById(info.distroId).colorHex
                        containerManager.updateContainer(
                            current.copy(
                                distroId = info.distroId,
                                distroName = info.distroName,
                                packageManager = info.packageManager,
                                defaultShell = info.defaultShell,
                                colorHex = matchedColor
                            )
                        )
                    }
                    containerManager.setDefaultContainer(containerId)
                    refreshStatus()
                } else if (state is DownloadState.Error) {
                    containerManager.deleteContainer(containerId)
                    refreshStatus()
                }
            }
        }
    }

    fun resetWizardState() {
        _downloadState.value = DownloadState.Idle
    }

    fun configureWizardAccounts(rootPassword: String, username: String, userPassword: String) {
        viewModelScope.launch {
            val cleanUsername = username.lowercase().replace(Regex("[^a-z0-9_-]"), "").ifEmpty { "ubuntu" }
            rootfsManager.setRootPassword(rootPassword)
            if (cleanUsername != "ubuntu") {
                rootfsManager.deleteUser("ubuntu")
            }
            rootfsManager.createOrUpdateUser(cleanUsername, userPassword, isSudo = true)
            val defaultCont = containerManager.getDefaultContainer()
            if (defaultCont != null) {
                containerManager.updateContainer(
                    defaultCont.copy(
                        defaultUser = cleanUsername,
                        userPassword = userPassword
                    )
                )
            }
            setDefaultTerminalUser(cleanUsername)
            refreshStatus()
            terminalBridge.startSession(loginUser = cleanUsername)
        }
    }

    fun hasRootPassword(containerId: String? = null): Boolean {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        return rootfsManager.hasRootPassword(targetDir)
    }

    suspend fun verifyRootPassword(currentPassword: String, containerId: String? = null): Boolean {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        return rootfsManager.verifyRootPassword(currentPassword, targetDir)
    }

    fun changeRootPassword(newPassword: String, containerId: String? = null) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        viewModelScope.launch {
            rootfsManager.setRootPassword(newPassword, targetDir)
            refreshStatus()
        }
    }

    fun createUser(username: String, password: String, isSudo: Boolean = true, containerId: String? = null) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        viewModelScope.launch {
            rootfsManager.createOrUpdateUser(username, password, isSudo, targetDir)
            refreshStatus()
        }
    }

    fun deleteUser(username: String, containerId: String? = null) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        viewModelScope.launch {
            rootfsManager.deleteUser(username, targetDir)
            if (_defaultTerminalUser.value == username) {
                val remainingUsers = rootfsManager.getContainerUsers(targetDir).filter { it != username }
                setDefaultTerminalUser(remainingUsers.firstOrNull() ?: "root")
            }
            refreshStatus()
        }
    }

    fun setContainerDefaultUser(username: String, containerId: String? = null) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val cId = container?.id ?: containerId ?: return
        containerManager.setContainerDefaultUser(cId, username)
        if (container?.isDefault == true || cId == _dashboardState.value.defaultContainerId) {
            _defaultTerminalUser.value = username
            prefs.edit().putString("default_terminal_user", username).apply()
        }
        refreshStatus()
    }

    fun setWebTerminalLanAccess(containerId: String, enabled: Boolean) {
        containerManager.setWebTerminalLanAccess(containerId, enabled)
        refreshStatus()
    }

    fun setCodeServerLanAccess(containerId: String, enabled: Boolean, customPassword: String? = null) {
        containerManager.setCodeServerLanAccess(containerId, enabled, customPassword)
        refreshStatus()
    }

    fun setCodeServerPassword(containerId: String, password: String) {
        containerManager.setCodeServerPassword(containerId, password)
        refreshStatus()
    }

    fun regenerateCodeServerPassword(containerId: String): String {
        val pass = containerManager.regenerateCodeServerPassword(containerId)
        refreshStatus()
        return pass
    }

    fun setVncLanAccess(containerId: String, enabled: Boolean) {
        containerManager.setVncLanAccess(containerId, enabled)
        refreshStatus()
    }

    fun setVncPassword(containerId: String, password: String) {
        containerManager.setVncPassword(containerId, password)
        refreshStatus()
    }

    fun regenerateVncPassword(containerId: String): String {
        val pass = containerManager.regenerateVncPassword(containerId)
        refreshStatus()
        return pass
    }

    fun setContainerUserPassword(containerId: String, password: String) {
        containerManager.setContainerUserPassword(containerId, password)
        refreshStatus()
    }

    fun getContainerUsers(containerId: String? = null): List<String> {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        return rootfsManager.getContainerUsers(targetDir)
    }

    fun getContainerDns(containerId: String? = null): List<String> {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        return rootfsManager.getDnsServers(targetDir)
    }

    fun setContainerDns(servers: List<String>, containerId: String? = null) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        rootfsManager.setDnsServers(servers, targetDir)
        _dnsServers.value = rootfsManager.getDnsServers(targetDir)
        _dashboardState.value = _dashboardState.value.copy(dnsServers = _dnsServers.value)
    }

    fun createNewTab(
        containerId: String? = null,
        loginUser: String? = null,
        title: String? = null
    ) {
        val targetContainer = if (containerId != null) {
            containerManager.getContainer(containerId)
        } else {
            containerManager.getDefaultContainer()
        }
        val targetId = targetContainer?.id ?: com.devwithzachary.completelinuxinstaller.engine.ContainerManager.DEFAULT_CONTAINER_ID
        val targetName = targetContainer?.name ?: "Ubuntu"
        val rootDir = targetContainer?.rootDir ?: pRootEngine.rootfsDir
        val user = loginUser ?: targetContainer?.defaultUser ?: _defaultTerminalUser.value
        val shell = targetContainer?.defaultShell
        val distro = targetContainer?.let { DistroCatalog.getById(it.distroId) }
        val candidateShells = distro?.candidateShells
        val hadRunningSession = terminalBridge.sessions.value.any { it.containerId == targetId && it.isRunning.value }

        val session = terminalBridge.createSession(
            containerId = targetId,
            containerName = targetName,
            loginUser = user,
            title = title,
            rootfsDir = rootDir,
            defaultShell = shell,
            autoStart = true,
            candidateShells = candidateShells
        )

        if (!hadRunningSession && targetContainer != null) {
            maybeTriggerAutoStartProfile(targetContainer, session)
        }

        if (_isKeepAliveEnabled.value) {
            PRootForegroundService.start(getApplication())
        }
        refreshStatus()
    }

    fun switchTab(sessionId: String) {
        terminalBridge.switchActiveSession(sessionId)
        refreshStatus()
    }

    fun nextTab() {
        val list = sessions.value
        if (list.size <= 1) return
        val currentIdx = list.indexOfFirst { it.id == activeSessionId.value }
        val nextIdx = if (currentIdx == -1) 0 else (currentIdx + 1) % list.size
        switchTab(list[nextIdx].id)
    }

    fun prevTab() {
        val list = sessions.value
        if (list.size <= 1) return
        val currentIdx = list.indexOfFirst { it.id == activeSessionId.value }
        val prevIdx = if (currentIdx <= 0) list.size - 1 else currentIdx - 1
        switchTab(list[prevIdx].id)
    }

    fun closeActiveTab() {
        val activeId = activeSessionId.value ?: return
        closeTab(activeId)
    }

    fun closeTab(sessionId: String) {
        terminalBridge.closeSession(sessionId)
        if (!terminalBridge.isAnySessionRunning.value) {
            PRootForegroundService.stop(getApplication())
        }
        refreshStatus()
    }

    fun renameTab(sessionId: String, newTitle: String) {
        terminalBridge.renameSession(sessionId, newTitle)
    }

    fun setDefaultContainer(containerId: String) {
        containerManager.setDefaultContainer(containerId)
        refreshStatus()
    }

    fun setContainerAutoStartProfile(
        containerId: String,
        serviceIds: List<String>,
        customCommand: String
    ) {
        containerManager.setAutoStartProfile(containerId, serviceIds, customCommand)
        refreshStatus()
    }

    fun runContainerAutoStartProfileNow(containerId: String) {
        val container = containerManager.getContainer(containerId) ?: return
        val existingSession = terminalBridge.sessions.value.find { it.containerId == container.id }
        val distro = DistroCatalog.getById(container.distroId)
        val session = if (existingSession != null) {
            terminalBridge.switchActiveSession(existingSession.id)
            if (!existingSession.isRunning.value) {
                existingSession.startSession(pRootEngine, container.rootDir, container.defaultShell, distro.candidateShells)
            }
            existingSession
        } else {
            terminalBridge.createSession(
                containerId = container.id,
                containerName = container.name,
                loginUser = container.defaultUser,
                rootfsDir = container.rootDir,
                defaultShell = container.defaultShell,
                autoStart = true,
                candidateShells = distro.candidateShells
            )
        }
        if (_isKeepAliveEnabled.value) {
            PRootForegroundService.start(getApplication())
        }
        maybeTriggerAutoStartProfile(container, session)
        refreshStatus()
    }

    private fun maybeTriggerAutoStartProfile(
        container: ContainerInstance,
        session: com.devwithzachary.completelinuxinstaller.engine.TerminalSession
    ) {
        if (!container.hasAutoStartProfile) return
        val script = com.devwithzachary.completelinuxinstaller.model.ServiceAutoStartCatalog.buildAutoStartScript(
            container = container,
            sshPort = _sshPort.value
        )
        if (script.isBlank()) return
        try {
            val etcDir = File(container.rootDir, "etc").apply { if (!exists()) mkdirs() }
            val scriptFile = File(etcDir, "loa_autostart.sh")
            scriptFile.writeText(script)
            scriptFile.setExecutable(true, false)
            scriptFile.setReadable(true, false)
            session.queueCommand("sh /etc/loa_autostart.sh")
        } catch (e: Exception) {
            Log.e(TAG, "Failed writing auto-start script for ${container.name}", e)
        }
    }

    fun renameContainer(containerId: String, newName: String) {
        val renamed = containerManager.renameContainer(containerId, newName) ?: return
        val updated = containerManager.getAllContainers()
        _dashboardState.value = _dashboardState.value.copy(containers = updated)
        val hostname = containerManager.hostnameForContainer(containerId) ?: return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            RootfsManager.writeHostnameFiles(renamed.rootDir, hostname)
        }

        val container = containerManager.getContainer(containerId) ?: renamed
        val distro = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.getById(container.distroId.ifBlank { container.distroName })
        val shell = container.defaultShell
        val candidateShells = distro.candidateShells
        val rootDir = container.rootDir
        val sessionsToRestart = terminalBridge.sessions.value.filter { it.containerId == containerId }
        for (session in sessionsToRestart) {
            val wasRunning = session.isRunning.value
            session.stopSession()
            session.containerName = container.name
            if (wasRunning) {
                session.startSession(pRootEngine, rootDir, shell, candidateShells)
            }
        }
    }

    fun deleteContainer(containerId: String, onDeleted: (() -> Unit)? = null) {
        val container = containerManager.getContainer(containerId)
        val containerName = container?.name ?: "Container"
        val distro = container?.let { DistroCatalog.getById(it.distroId) }

        _deleteContainerState.value = DeleteContainerState.Deleting(
            containerId = containerId,
            containerName = containerName,
            distroName = distro?.name,
            statusMessage = "Closing active terminal sessions..."
        )

        viewModelScope.launch {
            val tabs = terminalBridge.sessions.value.filter { it.containerId == containerId }
            tabs.forEach { terminalBridge.closeSession(it.id) }

            val success = containerManager.deleteContainer(containerId) { progress ->
                _deleteContainerState.value = DeleteContainerState.Deleting(
                    containerId = containerId,
                    containerName = containerName,
                    distroName = distro?.name,
                    statusMessage = progress
                )
            }

            refreshStatus()

            if (!success) {
                _deleteContainerState.value = DeleteContainerState.Error(
                    containerName = containerName,
                    errorMessage = "Failed to completely remove container files."
                )
            } else {
                _deleteContainerState.value = DeleteContainerState.Idle
                onDeleted?.invoke()
            }
        }
    }

    fun startTerminalSessionForContainer(containerId: String, loginUser: String? = null) {
        val container = containerManager.getContainer(containerId) ?: containerManager.getDefaultContainer()
        val targetId = container?.id ?: com.devwithzachary.completelinuxinstaller.engine.ContainerManager.DEFAULT_CONTAINER_ID
        val targetName = container?.name ?: "Ubuntu"
        val rootDir = container?.rootDir ?: pRootEngine.rootfsDir
        val user = loginUser ?: container?.defaultUser ?: _defaultTerminalUser.value
        val shell = container?.defaultShell
        val distro = container?.let { DistroCatalog.getById(it.distroId) }
        val candidateShells = distro?.candidateShells

        val existingSession = terminalBridge.sessions.value.find { it.containerId == targetId }
        val hadRunningSession = terminalBridge.sessions.value.any { it.containerId == targetId && it.isRunning.value }
        val activeSession = if (existingSession != null) {
            terminalBridge.switchActiveSession(existingSession.id)
            if (!existingSession.isRunning.value) {
                existingSession.startSession(pRootEngine, rootDir, shell, candidateShells)
            }
            existingSession
        } else {
            terminalBridge.createSession(
                containerId = targetId,
                containerName = targetName,
                loginUser = user,
                rootfsDir = rootDir,
                defaultShell = shell,
                autoStart = true,
                candidateShells = candidateShells
            )
        }

        if (!hadRunningSession && container != null) {
            maybeTriggerAutoStartProfile(container, activeSession)
        }

        if (_isKeepAliveEnabled.value) {
            PRootForegroundService.start(getApplication())
        }
        refreshStatus()
    }

    fun startTerminalSession() {
        val defaultContainer = containerManager.getDefaultContainer()
        val targetUser = defaultContainer?.defaultUser ?: _defaultTerminalUser.value
        if (defaultContainer != null) {
            startTerminalSessionForContainer(defaultContainer.id, targetUser)
        } else {
            terminalBridge.startSession(loginUser = targetUser)
            if (_isKeepAliveEnabled.value) {
                PRootForegroundService.start(getApplication())
            }
            refreshStatus()
        }
    }

    fun stopTerminalSession() {
        terminalBridge.stopSession()
        if (!terminalBridge.isAnySessionRunning.value && !desktopSessionManager.isDesktopRunning.value) {
            PRootForegroundService.stop(getApplication())
        }
        refreshStatus()
    }

    fun startDesktopSession(containerId: String? = null, loginUser: String? = null) {
        val target = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        if (_isKeepAliveEnabled.value) {
            PRootForegroundService.start(getApplication())
        }
        desktopSessionManager.startDesktopSession(target?.id, loginUser = loginUser)
        refreshStatus()
    }

    fun startDesktopSessionForContainer(containerId: String, loginUser: String? = null) {
        desktopSessionManager.updateSelectedContainer(containerId)
        startDesktopSession(containerId, loginUser = loginUser)
    }

    fun isContainerDesktopSetup(containerId: String): Boolean {
        return desktopSessionManager.isDesktopInstalled(containerId)
    }

    fun stopDesktopSession() {
        desktopSessionManager.stopDesktopSession()
        if (!terminalBridge.isAnySessionRunning.value) {
            PRootForegroundService.stop(getApplication())
        }
        refreshStatus()
    }

    fun restartDesktopSession() {
        desktopSessionManager.restartDesktopSession()
    }

    fun sendTerminalCommand(command: String, containerId: String? = null) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetId = container?.id ?: com.devwithzachary.completelinuxinstaller.engine.ContainerManager.DEFAULT_CONTAINER_ID
        val targetName = container?.name ?: "Ubuntu"
        val rootDir = container?.rootDir ?: pRootEngine.rootfsDir
        val user = container?.defaultUser ?: _defaultTerminalUser.value
        val shell = container?.defaultShell
        val distro = container?.let { DistroCatalog.getById(it.distroId) }
        val candidateShells = distro?.candidateShells

        val existingSession = terminalBridge.sessions.value.find { it.containerId == targetId }
        if (existingSession != null) {
            terminalBridge.switchActiveSession(existingSession.id)
            existingSession.queueCommand(command)
            if (!existingSession.isRunning.value) {
                existingSession.startSession(pRootEngine, rootDir, shell, candidateShells)
            }
        } else {
            val session = terminalBridge.createSession(
                containerId = targetId,
                containerName = targetName,
                loginUser = user,
                rootfsDir = rootDir,
                defaultShell = shell,
                autoStart = false,
                candidateShells = candidateShells
            )
            session.queueCommand(command)
            session.startSession(pRootEngine, rootDir, shell, candidateShells)
        }

        if (_isKeepAliveEnabled.value) {
            PRootForegroundService.start(getApplication())
        }
        refreshStatus()
    }

    fun sendCtrlC() {
        terminalBridge.sendCtrlC()
    }

    fun installCustomPackage(packageName: String, containerId: String? = null) {
        val cleanName = packageName.trim()
        if (cleanName.isEmpty()) return

        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val pm = container?.packageManager ?: com.devwithzachary.completelinuxinstaller.model.PackageManagerType.APT

        val pkgId = "custom_" + cleanName.lowercase().replace(" ", "_")
        val currentList = _packages.value.toMutableList()

        val existingIdx = currentList.indexOfFirst { it.id == pkgId }
        val installCmd = when (pm) {
            com.devwithzachary.completelinuxinstaller.model.PackageManagerType.APK -> "apk update && apk add $cleanName"
            com.devwithzachary.completelinuxinstaller.model.PackageManagerType.PACMAN -> "pacman -Sy --noconfirm --overwrite \"*\" $cleanName"
            com.devwithzachary.completelinuxinstaller.model.PackageManagerType.DNF -> "dnf install -y $cleanName"
            com.devwithzachary.completelinuxinstaller.model.PackageManagerType.XBPS -> "xbps-install -S && xbps-install -y $cleanName"
            com.devwithzachary.completelinuxinstaller.model.PackageManagerType.APT -> "export DEBIAN_FRONTEND=noninteractive && dpkg --configure -a && apt-get update && apt-get install -y -o Dpkg::Options::=\"--force-overwrite\" $cleanName"
        }

        val customPkg = SoftwarePackage(
            id = pkgId,
            name = "${pm.name} Package: $cleanName",
            category = SoftwareCategory.UTILITIES,
            description = "Custom ${container?.distroName ?: "Linux"} package '$cleanName' installed via ${pm.name.lowercase()}.",
            iconName = "Terminal",
            installCommand = installCmd
        )

        if (existingIdx != -1) {
            currentList[existingIdx] = customPkg
        } else {
            currentList.add(0, customPkg)
        }

        _packages.value = currentList
        installSoftwarePackage(pkgId, containerId)
    }

    fun installSoftwarePackage(packageId: String, containerId: String? = null) {
        val currentSshPort = _sshPort.value
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        val distroDef = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.getById(container?.distroId ?: container?.distroName ?: "")
        runSoftwarePackageAction(
            packageId = packageId,
            container = container,
            activeStatus = InstallStatus.INSTALLING,
            initMessage = "Initializing installation...",
            startLogLine = { pkg ->
                val effectiveCommand = distroDef.getSoftwarePackageInstallCommand(pkg.id, currentSshPort) ?: pkg.installCommand
                "Starting installation of ${pkg.name} into ${container?.name ?: "container"}...\nExecuting script: $effectiveCommand\n"
            },
            successStatus = InstallStatus.INSTALLED,
            successLogMarker = "Installation completed successfully!",
            successMessage = { step -> "Installed! " + (step.notes ?: "") },
            flowProvider = { targetPkg ->
                softwareInstaller.installPackage(targetPkg, targetDir, distroDef, currentSshPort)
            }
        )
    }

    fun uninstallSoftwarePackage(packageId: String, containerId: String? = null) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        val distroDef = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.getById(container?.distroId ?: container?.distroName ?: "")
        runSoftwarePackageAction(
            packageId = packageId,
            container = container,
            activeStatus = InstallStatus.UNINSTALLING,
            initMessage = "Initializing uninstallation...",
            startLogLine = { pkg ->
                val effectiveCommand = distroDef.getSoftwarePackageUninstallCommand(pkg.id)
                "Starting uninstallation of ${pkg.name} from ${container?.name ?: "container"}...\nExecuting script: $effectiveCommand\n"
            },
            successStatus = InstallStatus.NOT_INSTALLED,
            successLogMarker = "Uninstallation completed successfully!",
            successMessage = { "Uninstalled" },
            flowProvider = { targetPkg ->
                softwareInstaller.uninstallPackage(targetPkg, targetDir, distroDef)
            }
        )
    }

    private fun runSoftwarePackageAction(
        packageId: String,
        container: ContainerInstance?,
        activeStatus: InstallStatus,
        initMessage: String,
        startLogLine: (SoftwarePackage) -> String,
        successStatus: InstallStatus,
        successLogMarker: String,
        successMessage: (InstallStepState.Success) -> String,
        flowProvider: (SoftwarePackage) -> kotlinx.coroutines.flow.Flow<InstallStepState>
    ) {
        if (_isKeepAliveEnabled.value) {
            PRootForegroundService.start(getApplication())
        }
        val currentPackages = _packages.value.toMutableList()
        val index = currentPackages.indexOfFirst { it.id == packageId }
        if (index == -1) return

        val distroDef = com.devwithzachary.completelinuxinstaller.model.DistroCatalog.getById(container?.distroId ?: container?.distroName ?: "")
        val pkg = currentPackages[index]
        val effectiveVersion = distroDef.getSoftwarePackageVersion(pkg.id) ?: pkg.version
        val targetPkg = pkg.copy(version = effectiveVersion)
        currentPackages[index] = targetPkg.copy(
            status = activeStatus,
            progressMessage = initMessage,
            installLogs = startLogLine(pkg)
        )
        _packages.value = currentPackages

        viewModelScope.launch {
            flowProvider(targetPkg).collect { step ->
                val list = _packages.value.toMutableList()
                val idx = list.indexOfFirst { it.id == packageId }
                if (idx != -1) {
                    when (step) {
                        is InstallStepState.Progress -> {
                            val newLogs = DesktopConfigHelper.appendBoundedLog(list[idx].installLogs, step.logLine)
                            list[idx] = list[idx].copy(
                                status = activeStatus,
                                progressMessage = step.logLine,
                                installLogs = newLogs
                            )
                        }

                        is InstallStepState.Success -> {
                            val currentLogs = list[idx].installLogs
                            val newLogs = if (!currentLogs.trimEnd().endsWith(successLogMarker)) {
                                DesktopConfigHelper.appendBoundedLog(currentLogs, successLogMarker)
                            } else {
                                currentLogs
                            }
                            list[idx] = list[idx].copy(
                                status = successStatus,
                                hasUpgradeAvailable = if (successStatus == InstallStatus.NOT_INSTALLED) false else list[idx].hasUpgradeAvailable,
                                progressMessage = successMessage(step),
                                installLogs = newLogs
                            )
                            refreshStatus()
                        }

                        is InstallStepState.Error -> {
                            val newLogs = DesktopConfigHelper.appendBoundedLog(list[idx].installLogs, "ERROR: ${step.errorMessage}")
                            list[idx] = list[idx].copy(
                                status = InstallStatus.FAILED,
                                progressMessage = "Failed: " + step.errorMessage,
                                installLogs = newLogs
                            )
                        }
                    }
                    _packages.value = list
                }
            }
        }
    }

    fun toggleBindSdCard() {
        val current = _dashboardState.value.bindSdCard
        _dashboardState.value = _dashboardState.value.copy(bindSdCard = !current)
    }

    fun getExternalFiles(containerId: String): List<File> {
        val container = containerManager.getContainer(containerId) ?: return emptyList()
        val dir = container.getExternalDirectory(getApplication())
        return dir.listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase() } ?: emptyList()
    }

    fun importFilesToContainer(
        contentResolver: ContentResolver,
        uris: List<Uri>,
        containerId: String,
        onComplete: ((Int) -> Unit)? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val container = containerManager.getContainer(containerId)
            if (container == null) {
                withContext(Dispatchers.Main) { onComplete?.invoke(0) }
                return@launch
            }
            val targetDir = container.getExternalDirectory(getApplication())
            var count = 0
            for (uri in uris) {
                try {
                    var fileName: String? = null
                    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) fileName = cursor.getString(idx)
                        }
                    }
                    val safeName = (fileName ?: "imported_file_${System.currentTimeMillis()}").replace("/", "_")
                    val dest = File(targetDir, safeName)
                    contentResolver.openInputStream(uri)?.use { input ->
                        dest.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    count++
                } catch (e: Exception) {
                    Log.e("MainViewModel", "Error importing file $uri", e)
                }
            }
            withContext(Dispatchers.Main) {
                onComplete?.invoke(count)
            }
        }
    }

    fun exportFileFromContainer(
        contentResolver: ContentResolver,
        sourceFile: File,
        targetUri: Uri,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            var success = false
            try {
                sourceFile.inputStream().use { input ->
                    contentResolver.openOutputStream(targetUri)?.use { output ->
                        input.copyTo(output)
                        success = true
                    }
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error exporting file ${sourceFile.name}", e)
            }
            withContext(Dispatchers.Main) {
                onComplete?.invoke(success)
            }
        }
    }

    fun openExternalDirectoryInFileManager(context: Context, containerId: String) {
        val container = containerManager.getContainer(containerId) ?: return
        val dir = container.getExternalDirectory(context)
        val displayPath = container.getExternalDisplayPath(context)

        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dir)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dir)
                val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "*/*")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
            } catch (_: Exception) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                val clip = ClipData.newPlainText("Folder Path", displayPath)
                clipboard?.setPrimaryClip(clip)
                Toast.makeText(context, "Copied folder path to clipboard:\n$displayPath", Toast.LENGTH_LONG).show()
            }
        }
    }


    fun wipeRootfs() {
        viewModelScope.launch {
            terminalBridge.stopSession()
            rootfsManager.wipeRootfs()
            _downloadState.value = DownloadState.Idle
            _packages.value = SoftwarePackage.getPresets(_sshPort.value)
            refreshStatus()
        }
    }

    fun exportContainer(
        contentResolver: android.content.ContentResolver,
        uri: android.net.Uri,
        containerId: String? = null
    ) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        val name = container?.name ?: "RootFS"
        viewModelScope.launch {
            _backupState.value = BackupState.Processing("Exporting $name container archive...", 0)
            try {
                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    val success = rootfsManager.exportContainerToStream(outputStream, targetDir) { msg, percent ->
                        _backupState.value = BackupState.Processing(msg, percent)
                    }
                    if (success) {
                        _backupState.value = BackupState.Success("$name container exported successfully!")
                    } else {
                        _backupState.value = BackupState.Error("Failed to export $name container archive.")
                    }
                } ?: run {
                    _backupState.value = BackupState.Error("Unable to open destination file stream.")
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error exporting container", e)
                _backupState.value = BackupState.Error("Export failed: ${e.localizedMessage}")
            }
        }
    }

    fun importContainer(
        contentResolver: android.content.ContentResolver,
        uri: android.net.Uri,
        containerId: String? = null
    ) {
        val container = containerId?.let { containerManager.getContainer(it) } ?: containerManager.getDefaultContainer()
        val targetDir = container?.rootDir ?: pRootEngine.rootfsDir
        val name = container?.name ?: "RootFS"
        viewModelScope.launch {
            terminalBridge.stopSession()
            _backupState.value = BackupState.Processing("Importing archive into $name container...", 0)
            try {
                contentResolver.openInputStream(uri)?.use { inputStream ->
                    val success = rootfsManager.importContainerFromStream(inputStream, targetDir, containerName = container?.name, hostName = container?.let { containerManager.hostnameForContainer(it.id) }) { msg, percent ->
                        _backupState.value = BackupState.Processing(msg, percent)
                    }
                    if (success) {
                        refreshStatus()
                        _backupState.value = BackupState.Success("$name container restored successfully!")
                    } else {
                        _backupState.value = BackupState.Error("Failed to import container archive.")
                    }
                } ?: run {
                    _backupState.value = BackupState.Error("Unable to read backup file stream.")
                }
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error importing container", e)
                _backupState.value = BackupState.Error("Import failed: ${e.localizedMessage}")
            }
        }
    }

    fun dismissBackupStatus() {
        _backupState.value = BackupState.Idle
    }

    suspend fun analyzeContainerStorage(containerId: String): com.devwithzachary.completelinuxinstaller.engine.DiskSpaceReport {
        val container = containerManager.getContainer(containerId)
            ?: containerManager.getDefaultContainer()
            ?: return com.devwithzachary.completelinuxinstaller.engine.DiskSpaceReport(0L, emptyList(), emptyList())
        return com.devwithzachary.completelinuxinstaller.engine.DiskSpaceAnalyzer.analyze(
            rootfsDir = container.rootDir,
            packageManager = container.packageManager
        )
    }

    suspend fun cleanContainerCaches(
        containerId: String,
        targetIds: Set<String>
    ): com.devwithzachary.completelinuxinstaller.engine.CacheCleanupResult {
        val container = containerManager.getContainer(containerId)
            ?: containerManager.getDefaultContainer()
            ?: return com.devwithzachary.completelinuxinstaller.engine.CacheCleanupResult(
                bytesReclaimed = 0L,
                filesRemoved = 0,
                updatedReport = com.devwithzachary.completelinuxinstaller.engine.DiskSpaceReport(0L, emptyList(), emptyList())
            )
        val result = com.devwithzachary.completelinuxinstaller.engine.DiskSpaceAnalyzer.cleanCaches(
            rootfsDir = container.rootDir,
            packageManager = container.packageManager,
            targetIds = targetIds
        )
        val newMb = rootfsManager.getStorageUsedMbForDir(container.rootDir)
        containerManager.updateContainer(container.copy(storageUsedMb = newMb))
        refreshStatus()
        return result
    }

    fun cloneContainer(
        sourceContainerId: String,
        requestedName: String = "",
        onCloned: ((ContainerInstance) -> Unit)? = null
    ) {
        val source = containerManager.getContainer(sourceContainerId) ?: return
        val existingNames = containerManager.getAllContainers().map { it.name }
        val cloneName = requestedName.trim().ifBlank {
            com.devwithzachary.completelinuxinstaller.engine.RootfsCloner.suggestCloneName(source.name, existingNames)
        }

        viewModelScope.launch {
            _backupState.value = BackupState.Processing("Checking storage space for $cloneName...", 0)
            var newId: String? = null
            try {
                val sourceMb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    rootfsManager.getStorageUsedMbForDir(source.rootDir).coerceAtLeast(source.storageUsedMb)
                }
                val statPath = source.rootDir.parentFile?.absolutePath ?: getApplication<Application>().filesDir.absolutePath
                val availableBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    android.os.StatFs(statPath).availableBytes
                }
                val requiredBytes = sourceMb * 1024L * 1024L + 128L * 1024L * 1024L
                if (availableBytes < requiredBytes) {
                    val availMb = availableBytes / (1024L * 1024L)
                    _backupState.value = BackupState.Error(
                        "Not enough free storage to clone ${source.name} (needs ~${sourceMb} MB, $availMb MB available)."
                    )
                    return@launch
                }

                val createdId = "container_" + System.currentTimeMillis()
                newId = createdId
                val cloned = containerManager.createClonedContainerEntry(source, createdId, cloneName)

                com.devwithzachary.completelinuxinstaller.engine.RootfsCloner.cloneRootfs(
                    sourceDir = source.rootDir,
                    destDir = cloned.rootDir,
                    newContainerName = cloneName,
                    expectedTotalBytes = sourceMb * 1024L * 1024L
                ) { msg, pct ->
                    _backupState.value = BackupState.Processing(msg, pct)
                }

                val actualMb = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    rootfsManager.getStorageUsedMbForDir(cloned.rootDir)
                }
                val updatedClone = cloned.copy(storageUsedMb = actualMb)
                containerManager.updateContainer(updatedClone)
                refreshStatus()
                _backupState.value = BackupState.Success("Cloned \"${source.name}\" to \"$cloneName\"!")
                onCloned?.invoke(updatedClone)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error cloning container $sourceContainerId", e)
                val failedId = newId
                if (failedId != null) {
                    try {
                        containerManager.deleteContainer(failedId)
                        refreshStatus()
                    } catch (_: Exception) {}
                }
                _backupState.value = BackupState.Error("Clone failed: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        billingManager.destroy()
        desktopSessionManager.stopDesktopSession()
    }
}
