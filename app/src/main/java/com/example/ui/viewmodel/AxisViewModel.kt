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
import com.example.data.SyncResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class AxisViewModel(application: Application) : AndroidViewModel(application) {

    private val moshi = GitHubApiService.createMoshi()
    private val api = GitHubApiService.create(moshi)
    private val repository = AxisRepository(application.applicationContext, api, moshi)
    private val preferences = AxisPreferences(application.applicationContext, moshi)
    private val downloadManager = ApkDownloadManager(application.applicationContext)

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

    init {
        observePreferences()
        initialBootstrap()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferences.settingsFlow.collect { snapshot ->
                currentToken = snapshot.githubToken
                _uiState.update { state ->
                    state.copy(
                        githubOwner = snapshot.githubOwner,
                        hasToken = snapshot.githubToken.isNotBlank(),
                        bookmarkedRepos = snapshot.bookmarkedRepos,
                        seenTags = snapshot.seenTags,
                        handoffHistory = snapshot.handoffHistory,
                    )
                }
            }
        }
    }

    private fun initialBootstrap() {
        viewModelScope.launch {
            val prefs = preferences.settingsFlow.first()
            currentToken = prefs.githubToken
            val owner = prefs.githubOwner

            val cached = repository.loadCachedCatalog(owner)
            if (cached != null) {
                _uiState.update { state ->
                    state.copy(
                        apps = cached.apps,
                        lastSyncedMillis = cached.syncedAtMillis,
                        rateLimit = cached.rateLimit,
                        selectedRepoName = state.selectedRepoName ?: cached.apps.firstOrNull()?.name,
                    )
                }
            }

            syncNow(ownerOverride = owner, tokenOverride = prefs.githubToken)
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

            when (val result = repository.syncCatalog(owner = owner, personalAccessToken = token)) {
                is SyncResult.Success -> {
                    val snapshot = result.snapshot
                    _uiState.update { state ->
                        val keepSelected = state.selectedRepoName?.takeIf { selected ->
                            snapshot.apps.any { it.name == selected }
                        }
                        state.copy(
                            apps = snapshot.apps,
                            lastSyncedMillis = snapshot.syncedAtMillis,
                            rateLimit = snapshot.rateLimit,
                            syncStatus = SyncStatus.Success,
                            selectedRepoName = keepSelected ?: snapshot.apps.firstOrNull()?.name,
                        )
                    }
                }
                is SyncResult.Failure -> {
                    _uiState.update { state ->
                        state.copy(
                            rateLimit = result.rateLimit ?: state.rateLimit,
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

    fun refreshInstallPermissionStatus() {
        val granted = downloadManager.canRequestPackageInstalls()
        val pendingFile = _uiState.value.pendingInstallFilePath
        _uiState.update {
            it.copy(
                canInstallPackages = granted,
                showInstallPermissionDialog = if (granted) false else it.showInstallPermissionDialog,
            )
        }
        if (granted && !pendingFile.isNullOrBlank()) {
            _uiState.update { it.copy(pendingInstallFilePath = null) }
            installApkFromPath(pendingFile)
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
        val existingState = _uiState.value.downloadStateFor(asset.id)
        if (existingState is ApkDownloadState.Downloading) return

        // If already downloaded locally on disk, launch installer immediately
        if (existingState is ApkDownloadState.Downloaded && File(existingState.filePath).exists()) {
            installApkFromPath(existingState.filePath)
            return
        }

        // Start in-app streaming download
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
                    state.copy(
                        downloads = state.downloads + (
                            asset.id to ApkDownloadState.Downloaded(
                                filePath = apkFile.absolutePath,
                                sizeBytes = apkFile.length(),
                            )
                        ),
                        downloadedStorageBytes = downloadManager.totalDownloadedBytes(),
                    )
                }

                installApkFromPath(apkFile.absolutePath)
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

    fun cancelDownload(assetId: Long, cancelledMessage: String) {
        activeDownloadJobs.remove(assetId)?.cancel()
        _uiState.update { state ->
            state.copy(
                downloads = state.downloads - assetId,
                snackbarMessage = cancelledMessage,
            )
        }
    }

    fun installApkFromPath(filePath: String) {
        when (val result = downloadManager.launchApkInstaller(filePath)) {
            InstallLaunchResult.Launched -> {
                _uiState.update {
                    it.copy(
                        canInstallPackages = true,
                        snackbarMessage = "Launching Android package installer…",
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
        val localPath = record.localFilePath
        if (!localPath.isNullOrBlank() && File(localPath).exists()) {
            installApkFromPath(localPath)
            return
        }
        // Locate matching app/release/asset in catalog and re-download in-app
        val app = _uiState.value.apps.firstOrNull { it.name == record.repoName }
        val release = app?.releases?.firstOrNull { it.tagName == record.tagName }
        val asset = release?.apkAssets?.firstOrNull { it.id == record.assetId || it.downloadUrl == record.downloadUrl }
        if (app != null && release != null && asset != null) {
            downloadOrInstallApk(app, release, asset)
        } else {
            // Direct download from stored URL using synthetic metadata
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
            state.copy(
                downloads = state.downloads - assetId,
                downloadedStorageBytes = downloadManager.totalDownloadedBytes(),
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
