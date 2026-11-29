package com.example.ui.viewmodel

import com.example.data.ApiRateLimitInfo
import com.example.data.ApkDownloadState
import com.example.data.AxisAppEntry
import com.example.data.AxisPreferences
import com.example.data.HandoffRecord
import com.example.data.InstalledAppInfo
import com.example.data.InstalledAppStatus
import com.example.data.RepoPackageLink

enum class CatalogFilter {
    ALL_REPOS,
    APK_READY,
    UPDATES,
    EXPERIMENTAL,
    STABLE,
}

enum class SortMode {
    RECENT,
    DOWNLOADS,
    STARS,
    NAME,
}

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Loading : SyncStatus
    data object Success : SyncStatus
    data class Error(
        val message: String,
        val isRateLimited: Boolean = false,
        val hasCachedData: Boolean = false,
    ) : SyncStatus
}

data class PendingUpgrade(
    val repoName: String,
    val packageName: String,
    val targetTagName: String,
    val apkFilePath: String,
    val assetId: Long,
    val uninstallLaunched: Boolean = false,
)

data class AxisUiState(
    val githubOwner: String = AxisPreferences.DEFAULT_GITHUB_OWNER,
    val hasToken: Boolean = false,
    val apps: List<AxisAppEntry> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: CatalogFilter = CatalogFilter.ALL_REPOS,
    val sortMode: SortMode = SortMode.RECENT,
    val syncStatus: SyncStatus = SyncStatus.Loading,
    val lastSyncedMillis: Long = 0L,
    val rateLimit: ApiRateLimitInfo = ApiRateLimitInfo(),
    val bookmarkedRepos: Set<String> = emptySet(),
    val seenTags: Map<String, String> = emptyMap(),
    val handoffHistory: List<HandoffRecord> = emptyList(),
    val downloads: Map<Long, ApkDownloadState> = emptyMap(),
    val downloadedStorageBytes: Long = 0L,
    val canInstallPackages: Boolean = true,
    val showInstallPermissionDialog: Boolean = false,
    val pendingInstallFilePath: String? = null,
    val pendingUpgrade: PendingUpgrade? = null,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val repoPackageLinks: Map<String, RepoPackageLink> = emptyMap(),
    val installedStatusByRepo: Map<String, InstalledAppStatus> = emptyMap(),
    val selectedRepoName: String? = null,
    val snackbarMessage: String? = null,
) {
    fun downloadStateFor(assetId: Long): ApkDownloadState =
        downloads[assetId] ?: ApkDownloadState.Idle

    fun installedStatusFor(repoName: String): InstalledAppStatus =
        installedStatusByRepo[repoName] ?: InstalledAppStatus.NotInstalled

    val totalRepoCount: Int get() = apps.size
    val apkReadyCount: Int get() = apps.count { it.hasAnyApk }
    val experimentalCount: Int get() = apps.count { it.hasExperimentalApk }
    val updatesAvailableCount: Int
        get() = installedStatusByRepo.values.count { it is InstalledAppStatus.UpdateAvailable }
    val totalApkDownloads: Int get() = apps.sumOf { it.totalApkDownloads }

    val featuredApp: AxisAppEntry?
        get() = apps.firstOrNull { installedStatusFor(it.name) is InstalledAppStatus.UpdateAvailable }
            ?: apps.firstOrNull { it.hasExperimentalApk }
            ?: apps.firstOrNull { it.hasAnyApk }

    val experimentalApps: List<AxisAppEntry>
        get() = apps.filter { it.hasExperimentalApk }

    val apkBearingApps: List<AxisAppEntry>
        get() = apps.filter { it.hasAnyApk }

    val bookmarkedApps: List<AxisAppEntry>
        get() = apps.filter { it.name in bookmarkedRepos }

    val selectedApp: AxisAppEntry?
        get() = selectedRepoName?.let { name -> apps.firstOrNull { it.name == name } }

    val filteredApps: List<AxisAppEntry>
        get() {
            val byFilter = when (selectedFilter) {
                CatalogFilter.ALL_REPOS -> apps
                CatalogFilter.APK_READY -> apps.filter { it.hasAnyApk }
                CatalogFilter.UPDATES -> apps.filter { installedStatusFor(it.name) is InstalledAppStatus.UpdateAvailable }
                CatalogFilter.EXPERIMENTAL -> apps.filter { it.hasExperimentalApk }
                CatalogFilter.STABLE -> apps.filter { it.hasStableApk }
            }

            val query = searchQuery.trim()
            val bySearch = if (query.isEmpty()) {
                byFilter
            } else {
                byFilter.filter { app ->
                    app.displayName.contains(query, ignoreCase = true) ||
                        app.name.contains(query, ignoreCase = true) ||
                        app.description.contains(query, ignoreCase = true) ||
                        app.language.contains(query, ignoreCase = true) ||
                        app.topics.any { it.contains(query, ignoreCase = true) } ||
                        app.releases.any { it.tagName.contains(query, ignoreCase = true) }
                }
            }

            return when (sortMode) {
                SortMode.RECENT -> bySearch.sortedWith(
                    compareByDescending<AxisAppEntry> { installedStatusFor(it.name) is InstalledAppStatus.UpdateAvailable }
                        .thenByDescending { it.hasAnyApk }
                        .thenByDescending { it.latestApkRelease?.publishedAt ?: it.updatedAt }
                )
                SortMode.DOWNLOADS -> bySearch.sortedWith(
                    compareByDescending<AxisAppEntry> { it.totalApkDownloads }
                        .thenByDescending { it.hasAnyApk }
                        .thenByDescending { it.stars }
                )
                SortMode.STARS -> bySearch.sortedByDescending { it.stars }
                SortMode.NAME -> bySearch.sortedBy { it.displayName.lowercase() }
            }
        }

    fun isNewRelease(app: AxisAppEntry): Boolean {
        if (installedStatusFor(app.name) is InstalledAppStatus.UpdateAvailable) return true
        val latestTag = app.latestApkRelease?.tagName ?: return false
        val seen = seenTags[app.name] ?: return false
        return seen != latestTag
    }
}
