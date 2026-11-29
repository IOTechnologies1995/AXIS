package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkAsset
import com.example.data.AppRelease
import com.example.data.AxisAppEntry
import com.example.ui.components.AxisAppCard
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberEmptyState
import com.example.ui.components.CyberLoadingRadar
import com.example.ui.components.CyberPanelCard
import com.example.ui.components.CyberSectionHeader
import com.example.ui.viewmodel.AxisUiState
import com.example.ui.viewmodel.SyncStatus

@Composable
fun LabScreen(
    uiState: AxisUiState,
    isSplitPane: Boolean,
    onRefresh: () -> Unit,
    onOpenDetail: (AxisAppEntry) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onDownloadApk: (AxisAppEntry, AppRelease, ApkAsset) -> Unit,
    onUpgradeApk: (AxisAppEntry, AppRelease, ApkAsset) -> Unit,
    onOpenInstalledApp: (String) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val experimentalApps = uiState.experimentalApps
    val otherApkApps = uiState.apkBearingApps.filter { !it.hasExperimentalApk }
    val isLoading = uiState.syncStatus is SyncStatus.Loading

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("lab_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "lab_header") {
            CyberPanelCard(
                highlighted = true,
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.lab_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            CyberBadge(label = "PRE-RELEASE", isAccent = true)
                        }
                        Text(
                            text = stringResource(R.string.lab_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (isLoading && uiState.apps.isEmpty()) {
            item(key = "lab_loading") {
                CyberLoadingRadar(statusText = stringResource(R.string.status_syncing))
            }
        } else if (experimentalApps.isEmpty() && otherApkApps.isEmpty()) {
            item(key = "lab_empty") {
                CyberEmptyState(
                    title = stringResource(R.string.lab_empty_title),
                    description = stringResource(R.string.lab_empty_desc),
                    actionLabel = stringResource(R.string.action_open_github_profile),
                    onAction = {
                        onOpenExternalUrl("https://github.com/${uiState.githubOwner}?tab=repositories")
                    },
                )
            }
        } else {
            if (experimentalApps.isNotEmpty()) {
                item(key = "exp_header") {
                    CyberSectionHeader(
                        title = "PRE-RELEASE EXPERIMENTAL APKS",
                        trailingText = "${experimentalApps.size} ACTIVE",
                    )
                }
                items(
                    items = experimentalApps,
                    key = { "exp_${it.repoId}" },
                ) { app ->
                    AxisAppCard(
                        app = app,
                        isBookmarked = app.name in uiState.bookmarkedRepos,
                        isNewRelease = uiState.isNewRelease(app),
                        isSelected = isSplitPane && uiState.selectedRepoName == app.name,
                        preferExperimental = true,
                        installedStatus = uiState.installedStatusFor(app.name),
                        downloadStateFor = uiState::downloadStateFor,
                        onOpenDetail = { onOpenDetail(app) },
                        onToggleBookmark = { onToggleBookmark(app.name) },
                        onDownloadApk = { release, asset -> onDownloadApk(app, release, asset) },
                        onUpgradeApk = { release, asset -> onUpgradeApk(app, release, asset) },
                        onOpenInstalledApp = onOpenInstalledApp,
                        onCancelDownload = onCancelDownload,
                        onOpenRepo = { onOpenExternalUrl(app.repoUrl) },
                    )
                }
            } else {
                item(key = "no_prerelease_banner") {
                    CyberPanelCard(contentPadding = PaddingValues(14.dp)) {
                        Text(
                            text = stringResource(R.string.lab_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (otherApkApps.isNotEmpty()) {
                item(key = "latest_apk_header") {
                    CyberSectionHeader(
                        title = "LATEST RELEASE APKS",
                        trailingText = "${otherApkApps.size} READY",
                    )
                }
                items(
                    items = otherApkApps,
                    key = { "rel_${it.repoId}" },
                ) { app ->
                    AxisAppCard(
                        app = app,
                        isBookmarked = app.name in uiState.bookmarkedRepos,
                        isNewRelease = uiState.isNewRelease(app),
                        isSelected = isSplitPane && uiState.selectedRepoName == app.name,
                        preferExperimental = false,
                        installedStatus = uiState.installedStatusFor(app.name),
                        downloadStateFor = uiState::downloadStateFor,
                        onOpenDetail = { onOpenDetail(app) },
                        onToggleBookmark = { onToggleBookmark(app.name) },
                        onDownloadApk = { release, asset -> onDownloadApk(app, release, asset) },
                        onUpgradeApk = { release, asset -> onUpgradeApk(app, release, asset) },
                        onOpenInstalledApp = onOpenInstalledApp,
                        onCancelDownload = onCancelDownload,
                        onOpenRepo = { onOpenExternalUrl(app.repoUrl) },
                    )
                }
            }
        }

        item(key = "lab_bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
