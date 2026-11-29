package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApkAsset
import com.example.data.ApkDownloadManager
import com.example.data.ApkDownloadState
import com.example.data.AppRelease
import com.example.data.AxisAppEntry
import com.example.data.AxisPreferences
import com.example.data.AxisRepository
import com.example.data.GitHubApiService
import com.example.data.HandoffRecord
import com.example.data.InstallLaunchResult
import com.example.data.InstalledAppStatus
import com.example.data.InstalledAppTracker
import com.example.data.RepoPackageLink
import com.example.data.SyncResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class PendingInstallTag(
    val repoName: String,
    val packageName: String,
    val tagName: String,
)

class AxisViewModel(application: Application) : AndroidViewModel(application) {

    private val moshi = GitHubApiService.createMoshi()
    private val api = GitHubApiService.create(moshi)
    private val repository = AxisRepository(application.applicationContext, api, moshi)
    private val preferences = AxisPreferences(application.applicationContext, moshi)
    private val downloadManager = ApkDownloadManager(application.applicationContext)
    private val installedTracker = InstalledAppTracker(application.applicationContext)

    private val _uiState = MutableStateFlow(
        AxisUiState(
            downloads = downloadManager.findDownloadedApks(),
            downloadedStorageBytes = downloadManager.totalDownloadedBytes(),
            canInstallPackages = downloadManager.canRequestPackageInstalls(),
        )
    )
    val uiState: StateFlow<AxisUiState> = _uiState.asStateFlow()

    private var currentToken: String = ""
    private val activeDownloadJobs = mutableMapOf<Long, Job>()
    private var pendingInstallTag: PendingInstallTag? = null

    init {
        observePreferences()
        initialBootstrap()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferences.settingsFlow.collect { snapshot ->
                currentToken = snapshot.githubToken
                _uiState.update { state ->
                    val updated = state.copy(
                        githubOwner = snapshot.githubOwner,
                        hasToken = snapshot.githubToken.isNotBlank(),
                        bookmarkedRepos = snapshot.bookmarkedRepos,
                        seenTags = snapshot.seenTags,
                        handoffHistory = snapshot.handoffHistory,
                        repoPackageLinks = snapshot.repoPackageLinks,
                    )
                    updated.copy(
                        installedStatusByRepo = installedTracker.evaluateStatuses(
                            repos = updated.apps,
                            installedApps = updated.installedApps,
                            savedLinks = updated.repoPackageLinks,
                            downloads = updated.downloads,
                        )
                    )
                }
            }
        }
    }

    private fun initialBootstrap() {
        viewModelScope.launch {
            refreshInstalledApps()
            val prefs = preferences.settingsFlow.first()
            currentToken = prefs.githubToken
            val owner = prefs.githubOwner

            val cached = repository.loadCachedCatalog(owner)
            if (cached != null) {
                _uiState.update { state ->
                    val updated = state.copy(
                        apps = cached.apps,
                        lastSyncedMillis = cached.syncedAtMillis,
                        rateLimit = cached.rateLimit,
                        selectedRepoName = state.selectedRepoName ?: cached.apps.firstOrNull()?.name,
                    )
                    updated.copy(
                        installedStatusByRepo = installedTracker.evaluateStatuses(
                            repos = updated.apps,
                            installedApps = updated.installedApps,
                            savedLinks = updated.repoPackageLinks,
                            downloads = updated.downloads,
                        )
                    )
                }
            }

            syncNow(ownerOverride = owner, tokenOverride = prefs.githubToken)
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            val installed = withContext(Dispatchers.IO) {
                installedTracker.queryInstalledLaunchableApps()
            }
            _uiState.update { state ->
                val statuses = installedTracker.evaluateStatuses(
                    repos = state.apps,
                    installedApps = installed,
                    savedLinks = state.repoPackageLinks,
                    downloads = state.downloads,
                )
                state.copy(
                    installedApps = installed,
                    installedStatusByRepo = statuses,
                )
            }
        }
    }

    fun onAppResumed() {
        viewModelScope.launch {
            val granted = downloadManager.canRequestPackageInstalls()
            val installed = withContext(Dispatchers.IO) {
                installedTracker.queryInstalledLaunchableApps()
            }

            // Record installed tag if a recently launched install succeeded
            pendingInstallTag?.let { meta ->
                val nowInstalled = installedTracker.getInstalledApp(meta.packageName)
                if (nowInstalled != null) {
                    preferences.saveRepoPackageLink(
                        RepoPackageLink(
                            repoName = meta.repoName,
                            packageName = meta.packageName,
                            lastInstalledTag = meta.tagName,
                            lastInstalledVersionCode = nowInstalled.versionCode,
                            lastInstalledVersionName = nowInstalled.versionName,
                        )
                    )
                    pendingInstallTag = null
                }
            }

            val currentPendingUpgrade = _uiState.value.pendingUpgrade
            val pendingFile = _uiState.value.pendingInstallFilePath

            _uiState.update { state ->
                val updatedLinks = state.repoPackageLinks
                val statuses = installedTracker.evaluateStatuses(
                    repos = state.apps,
                    installedApps = installed,
                    savedLinks = updatedLinks,
                    downloads = state.downloads,
                )
                state.copy(
                    canInstallPackages = granted,
                    showInstallPermissionDialog = if (granted) false else state.showInstallPermissionDialog,
                    installedApps = installed,
                    installedStatusByRepo = statuses,
                )
            }

            // Step 2 -> Step 3 of Upgrade flow: after returning from system uninstaller
            if (currentPendingUpgrade != null && currentPendingUpgrade.uninstallLaunched) {
                val stillInstalled = installedTracker.isPackageInstalled(currentPendingUpgrade.packageName)
                _uiState.update { it.copy(pendingUpgrade = null) }
                if (!stillInstalled) {
                    pendingInstallTag = PendingInstallTag(
                        repoName = currentPendingUpgrade.repoName,
                        packageName = currentPendingUpgrade.packageName,
                        tagName = currentPendingUpgrade.targetTagName,
                    )
                    installApkFromPath(
                        filePath = currentPendingUpgrade.apkFilePath,
                        customLaunchMessage = "Old version removed. Launching installer for new build…",
                    )
                } else {
                    postMessage("Upgrade cancelled — current version is still installed")
                }
                return@launch
            }

            if (granted && !pendingFile.isNullOrBlank()) {
                _uiState.update { it.copy(pendingInstallFilePath = null) }
                installApkFromPath(pendingFile)
            }
        }
    }

    fun syncNow(
        ownerOverride: String? = null,
        tokenOverride: String? = null,
    ) {
        viewModelScope.launch {
            val owner = ownerOverride ?: _uiState.value.githubOwner
            val token = tokenOverride ?: currentToken

            _uiState.update { it.copy(syncStatus = SyncStatus.Loading) }

            val installed = withContext(Dispatchers.IO) {
                installedTracker.queryInstalledLaunchableApps()
            }

            when (val result = repository.syncCatalog(owner = owner, personalAccessToken = token)) {
                is SyncResult.Success -> {
                    val snapshot = result.snapshot
                    _uiState.update { state ->
                        val keepSelected = state.selectedRepoName?.takeIf { selected ->
                            snapshot.apps.any { it.name == selected }
                        }
                        val statuses = installedTracker.evaluateStatuses(
                            repos = snapshot.apps,
                            installedApps = installed,
                            savedLinks = state.repoPackageLinks,
                            downloads = state.downloads,
                        )
                        state.copy(
                            apps = snapshot.apps,
                            lastSyncedMillis = snapshot.syncedAtMillis,
                            rateLimit = snapshot.rateLimit,
                            syncStatus = SyncStatus.Success,
                            installedApps = installed,
                            installedStatusByRepo = statuses,
                            selectedRepoName = keepSelected ?: snapshot.apps.firstOrNull()?.name,
                        )
                    }
                }
                is SyncResult.Failure -> {
                    _uiState.update { state ->
                        state.copy(
                            rateLimit = result.rateLimit ?: state.rateLimit,
                            installedApps = installed,
                            syncStatus = SyncStatus.Error(
                                message = result.message,
                                isRateLimited = result.isRateLimited,
                                hasCachedData = state.apps.isNotEmpty(),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun openInstallPermissionSettings() {
        _uiState.update { it.copy(showInstallPermissionDialog = false) }
        val opened = downloadManager.openUnknownSourcesSettings()
        if (!opened) {
            postMessage("Unable to open system install settings.")
        }
    }

    fun dismissInstallPermissionDialog() {
        _uiState.update {
            it.copy(
                showInstallPermissionDialog = false,
                pendingInstallFilePath = null,
            )
        }
    }

    fun downloadOrInstallApk(
        app: AxisAppEntry,
        release: AppRelease,
        asset: ApkAsset,
    ) {
        val status = _uiState.value.installedStatusFor(app.name)
        val isLatestRelease = release.id == app.latestApkRelease?.id

        // Prevent duplicate downloads when latest build is already installed
        if (isLatestRelease && status is InstalledAppStatus.UpToDate) {
            postMessage("Latest version is already installed")
            return
        }

        // If a newer version is detected for an installed app, route through Upgrade (uninstall -> install)
        if (isLatestRelease && status is InstalledAppStatus.UpdateAvailable) {
            upgradeApp(app, release, asset)
            return
        }

        val existingState = _uiState.value.downloadStateFor(asset.id)
        if (existingState is ApkDownloadState.Downloading) return

        // If already downloaded locally on disk, inspect & launch installer immediately
        if (existingState is ApkDownloadState.Downloaded && File(existingState.filePath).exists()) {
            val archiveInfo = installedTracker.inspectApkFile(existingState.filePath)
            if (archiveInfo != null) {
                pendingInstallTag = PendingInstallTag(app.name, archiveInfo.packageName, release.tagName)
                viewModelScope.launch {
                    saveLearnedPackageLink(app.name, archiveInfo.packageName)
                }
            }
            installApkFromPath(existingState.filePath)
            return
        }

        startApkDownload(app = app, release = release, asset = asset, upgradePackageName = null)
    }

    /**
     * Upgrade flow: ONLY executes when a newer version is detected for an already-installed app.
     * Downloads the new APK first (if not already cached), then uninstalls the current version,
     * and automatically installs the new APK when the user returns to AXIS.
     */
    fun upgradeApp(
        app: AxisAppEntry,
        release: AppRelease,
        asset: ApkAsset,
    ) {
        val status = _uiState.value.installedStatusFor(app.name)
        if (status !is InstalledAppStatus.UpdateAvailable) {
            return
        }

        val existingState = _uiState.value.downloadStateFor(asset.id)
        if (existingState is ApkDownloadState.Downloading) return

        if (existingState is ApkDownloadState.Downloaded && File(existingState.filePath).exists()) {
            beginUninstallThenInstall(
                repoName = app.name,
                packageName = status.packageName,
                targetTagName = release.tagName,
                apkFilePath = existingState.filePath,
                assetId = asset.id,
            )
            return
        }

        startApkDownload(
            app = app,
            release = release,
            asset = asset,
            upgradePackageName = status.packageName,
        )
    }

    private fun startApkDownload(
        app: AxisAppEntry,
        release: AppRelease,
        asset: ApkAsset,
        upgradePackageName: String?,
    ) {
        val job = viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    downloads = state.downloads + (
                        asset.id to ApkDownloadState.Downloading(
                            downloadedBytes = 0L,
                            totalBytes = asset.sizeBytes,
                            progress = 0f,
                        )
                    ),
                )
            }

            try {
                val apkFile = downloadManager.downloadApk(asset) { downloaded, total, progress ->
                    _uiState.update { state ->
                        state.copy(
                            downloads = state.downloads + (
                                asset.id to ApkDownloadState.Downloading(
                                    downloadedBytes = downloaded,
                                    totalBytes = total,
                                    progress = progress,
                                )
                            ),
                        )
                    }
                }

                val archiveInfo = withContext(Dispatchers.IO) {
                    installedTracker.inspectApkFile(apkFile.absolutePath)
                }
                if (archiveInfo != null) {
                    saveLearnedPackageLink(app.name, archiveInfo.packageName)
                }

                preferences.markTagSeen(app.name, release.tagName)
                preferences.addHandoffRecord(
                    HandoffRecord(
                        id = "${app.name}_${release.tagName}_${asset.id}",
                        assetId = asset.id,
                        repoName = app.name,
                        displayName = app.displayName,
                        tagName = release.tagName,
                        apkFileName = asset.fileName,
                        sizeBytes = apkFile.length(),
                        downloadUrl = asset.downloadUrl,
                        localFilePath = apkFile.absolutePath,
                        isPrerelease = release.isPrerelease,
                        timestampMillis = System.currentTimeMillis(),
                    )
                )

                _uiState.update { state ->
                    val newDownloads = state.downloads + (
                        asset.id to ApkDownloadState.Downloaded(
                            filePath = apkFile.absolutePath,
                            sizeBytes = apkFile.length(),
                        )
                    )
                    state.copy(
                        downloads = newDownloads,
                        downloadedStorageBytes = downloadManager.totalDownloadedBytes(),
                        installedStatusByRepo = installedTracker.evaluateStatuses(
                            repos = state.apps,
                            installedApps = state.installedApps,
                            savedLinks = state.repoPackageLinks,
                            downloads = newDownloads,
                        ),
                    )
                }

                val pkgToUninstall = upgradePackageName
                    ?: archiveInfo?.packageName?.takeIf { installedTracker.isPackageInstalled(it) }

                if (upgradePackageName != null && pkgToUninstall != null) {
                    beginUninstallThenInstall(
                        repoName = app.name,
                        packageName = pkgToUninstall,
                        targetTagName = release.tagName,
                        apkFilePath = apkFile.absolutePath,
                        assetId = asset.id,
                    )
                } else {
                    if (archiveInfo != null) {
                        pendingInstallTag = PendingInstallTag(app.name, archiveInfo.packageName, release.tagName)
                    }
                    installApkFromPath(apkFile.absolutePath)
                }
            } catch (ce: CancellationException) {
                _uiState.update { state ->
                    state.copy(downloads = state.downloads - asset.id)
                }
            } catch (e: Exception) {
                val errorMsg = e.localizedMessage ?: "Failed to download APK."
                _uiState.update { state ->
                    state.copy(
                        downloads = state.downloads + (asset.id to ApkDownloadState.Failed(errorMsg)),
                        snackbarMessage = errorMsg,
                    )
                }
            } finally {
                activeDownloadJobs.remove(asset.id)
            }
        }
        activeDownloadJobs[asset.id] = job
    }

    private fun beginUninstallThenInstall(
        repoName: String,
        packageName: String,
        targetTagName: String,
        apkFilePath: String,
        assetId: Long,
    ) {
        val launched = installedTracker.launchUninstall(packageName)
        if (launched) {
            _uiState.update {
                it.copy(
                    pendingUpgrade = PendingUpgrade(
                        repoName = repoName,
                        packageName = packageName,
                        targetTagName = targetTagName,
                        apkFilePath = apkFilePath,
                        assetId = assetId,
                        uninstallLaunched = true,
                    ),
                    snackbarMessage = "Uninstall the current version to install the new release…",
                )
            }
        } else {
            postMessage("Unable to launch Android uninstaller for $packageName")
        }
    }

    private suspend fun saveLearnedPackageLink(repoName: String, packageName: String) {
        val existing = _uiState.value.repoPackageLinks[repoName]
        val installedInfo = installedTracker.getInstalledApp(packageName)
        preferences.saveRepoPackageLink(
            RepoPackageLink(
                repoName = repoName,
                packageName = packageName,
                lastInstalledTag = existing?.takeIf { it.packageName == packageName }?.lastInstalledTag.orEmpty(),
                lastInstalledVersionCode = installedInfo?.versionCode ?: existing?.lastInstalledVersionCode ?: 0L,
                lastInstalledVersionName = installedInfo?.versionName ?: existing?.lastInstalledVersionName.orEmpty(),
            )
        )
    }

    fun linkRepoToInstalledApp(repoName: String, packageName: String, confirmMessage: String) {
        viewModelScope.launch {
            val installedInfo = installedTracker.getInstalledApp(packageName)
            preferences.saveRepoPackageLink(
                RepoPackageLink(
                    repoName = repoName,
                    packageName = packageName,
                    lastInstalledTag = "",
                    lastInstalledVersionCode = installedInfo?.versionCode ?: 0L,
                    lastInstalledVersionName = installedInfo?.versionName.orEmpty(),
                )
            )
            postMessage(confirmMessage)
        }
    }

    fun unlinkRepoPackage(repoName: String, confirmMessage: String) {
        viewModelScope.launch {
            preferences.removeRepoPackageLink(repoName)
            postMessage(confirmMessage)
        }
    }

    fun openInstalledApp(packageName: String, errorMessage: String) {
        if (!installedTracker.launchInstalledApp(packageName)) {
            postMessage(errorMessage)
        }
    }

    fun cancelDownload(assetId: Long, cancelledMessage: String) {
        activeDownloadJobs.remove(assetId)?.cancel()
        _uiState.update { state ->
            state.copy(
                downloads = state.downloads - assetId,
                snackbarMessage = cancelledMessage,
            )
        }
    }

    fun installApkFromPath(
        filePath: String,
        customLaunchMessage: String = "Launching Android package installer…",
    ) {
        when (val result = downloadManager.launchApkInstaller(filePath)) {
            InstallLaunchResult.Launched -> {
                _uiState.update {
                    it.copy(
                        canInstallPackages = true,
                        snackbarMessage = customLaunchMessage,
                    )
                }
            }
            InstallLaunchResult.NeedsUnknownSourcesPermission -> {
                _uiState.update {
                    it.copy(
                        canInstallPackages = false,
                        pendingInstallFilePath = filePath,
                        showInstallPermissionDialog = true,
                    )
                }
            }
            is InstallLaunchResult.Error -> {
                _uiState.update { state ->
                    state.copy(
                        downloads = downloadManager.findDownloadedApks(),
                        downloadedStorageBytes = downloadManager.totalDownloadedBytes(),
                        snackbarMessage = result.message,
                    )
                }
            }
        }
    }

    fun installOrRedownloadRecord(record: HandoffRecord) {
        val status = _uiState.value.installedStatusFor(record.repoName)
        if (status is InstalledAppStatus.UpToDate) {
            postMessage("Latest version is already installed")
            return
        }

        val localPath = record.localFilePath
        if (!localPath.isNullOrBlank() && File(localPath).exists()) {
            if (status is InstalledAppStatus.UpdateAvailable) {
                beginUninstallThenInstall(
                    repoName = record.repoName,
                    packageName = status.packageName,
                    targetTagName = record.tagName,
                    apkFilePath = localPath,
                    assetId = record.assetId,
                )
            } else {
                installApkFromPath(localPath)
            }
            return
        }

        val app = _uiState.value.apps.firstOrNull { it.name == record.repoName }
        val release = app?.releases?.firstOrNull { it.tagName == record.tagName }
        val asset = release?.apkAssets?.firstOrNull { it.id == record.assetId || it.downloadUrl == record.downloadUrl }
        if (app != null && release != null && asset != null) {
            downloadOrInstallApk(app, release, asset)
        } else {
            val syntheticAsset = ApkAsset(
                id = if (record.assetId != 0L) record.assetId else record.id.hashCode().toLong(),
                fileName = record.apkFileName,
                sizeBytes = record.sizeBytes,
                downloadCount = 0,
                downloadUrl = record.downloadUrl,
                updatedAt = "",
            )
            val syntheticRelease = AppRelease(
                id = syntheticAsset.id,
                tagName = record.tagName,
                title = record.tagName,
                changelog = "",
                isPrerelease = record.isPrerelease,
                publishedAt = "",
                htmlUrl = record.downloadUrl,
                apkAssets = listOf(syntheticAsset),
            )
            val syntheticApp = AxisAppEntry(
                repoId = syntheticAsset.id,
                name = record.repoName,
                displayName = record.displayName,
                ownerLogin = _uiState.value.githubOwner,
                ownerAvatarUrl = "",
                description = "",
                repoUrl = "",
                language = "",
                stars = 0,
                forks = 0,
                updatedAt = "",
                topics = emptyList(),
                isArchived = false,
                releases = listOf(syntheticRelease),
            )
            downloadOrInstallApk(syntheticApp, syntheticRelease, syntheticAsset)
        }
    }

    fun deleteDownloadedApk(assetId: Long, filePath: String, deletedMessage: String) {
        downloadManager.deleteApkFile(filePath)
        _uiState.update { state ->
            val updatedDownloads = state.downloads - assetId
            state.copy(
                downloads = updatedDownloads,
                downloadedStorageBytes = downloadManager.totalDownloadedBytes(),
                installedStatusByRepo = installedTracker.evaluateStatuses(
                    repos = state.apps,
                    installedApps = state.installedApps,
                    savedLinks = state.repoPackageLinks,
                    downloads = updatedDownloads,
                ),
                snackbarMessage = deletedMessage,
            )
        }
    }

    fun clearAllDownloadedApks(clearedMessage: String) {
        activeDownloadJobs.values.forEach { it.cancel() }
        activeDownloadJobs.clear()
        downloadManager.clearAllApks()
        _uiState.update { state ->
            state.copy(
                downloads = emptyMap(),
                downloadedStorageBytes = 0L,
                installedStatusByRepo = installedTracker.evaluateStatuses(
                    repos = state.apps,
                    installedApps = state.installedApps,
                    savedLinks = state.repoPackageLinks,
                    downloads = emptyMap(),
                ),
                snackbarMessage = clearedMessage,
            )
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onFilterSelected(filter: CatalogFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun onSortModeSelected(sortMode: SortMode) {
        _uiState.update { it.copy(sortMode = sortMode) }
    }

    fun onSelectApp(app: AxisAppEntry) {
        _uiState.update { it.copy(selectedRepoName = app.name) }
        app.latestApkRelease?.tagName?.let { tag ->
            viewModelScope.launch {
                preferences.markTagSeen(app.name, tag)
            }
        }
    }

    fun toggleBookmark(repoName: String) {
        viewModelScope.launch {
            preferences.toggleBookmark(repoName)
        }
    }

    fun updateGithubOwner(newOwner: String, confirmMessage: String) {
        val cleaned = newOwner.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .substringBefore("/")
            .substringBefore("?")
        if (cleaned.isBlank()) return

        viewModelScope.launch {
            preferences.setGithubOwner(cleaned)
            _uiState.update {
                it.copy(
                    githubOwner = cleaned,
                    apps = emptyList(),
                    selectedRepoName = null,
                    snackbarMessage = confirmMessage,
                )
            }
            syncNow(ownerOverride = cleaned)
        }
    }

    fun saveGithubToken(token: String, savedMessage: String, removedMessage: String) {
        viewModelScope.launch {
            val trimmed = token.trim()
            preferences.setGithubToken(trimmed)
            currentToken = trimmed
            _uiState.update {
                it.copy(
                    hasToken = trimmed.isNotEmpty(),
                    snackbarMessage = if (trimmed.isNotEmpty()) savedMessage else removedMessage,
                )
            }
            syncNow(tokenOverride = trimmed)
        }
    }

    fun clearDownloadHistory(message: String) {
        viewModelScope.launch {
            preferences.clearHandoffHistory()
            _uiState.update { it.copy(snackbarMessage = message) }
        }
    }

    fun purgeLocalCache(message: String) {
        viewModelScope.launch {
            repository.clearCache()
            _uiState.update {
                it.copy(
                    lastSyncedMillis = 0L,
                    snackbarMessage = message,
                )
            }
            syncNow()
        }
    }

    fun postMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
