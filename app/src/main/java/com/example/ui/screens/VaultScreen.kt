package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkAsset
import com.example.data.AppRelease
import com.example.data.AxisAppEntry
import com.example.data.HandoffRecord
import com.example.data.InstalledAppStatus
import com.example.ui.components.AxisAppCard
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberEmptyState
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.CyberPanelCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.CyberSectionHeader
import com.example.ui.viewmodel.AxisUiState
import com.example.util.AxisFormatters
import java.io.File

@Composable
fun VaultScreen(
    uiState: AxisUiState,
    isSplitPane: Boolean,
    onOpenDetail: (AxisAppEntry) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onDownloadApk: (AxisAppEntry, AppRelease, ApkAsset) -> Unit,
    onUpgradeApk: (AxisAppEntry, AppRelease, ApkAsset) -> Unit,
    onOpenInstalledApp: (String) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onInstallOrRedownloadRecord: (HandoffRecord) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val bookmarkedApps = uiState.bookmarkedApps
    val handoffHistory = uiState.handoffHistory

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("vault_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "vault_header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.vault_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    VaultSegmentButton(
                        title = "${stringResource(R.string.vault_tab_bookmarks)} (${bookmarkedApps.size})",
                        icon = Icons.Filled.Bookmark,
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_tab_bookmarks"),
                    )
                    VaultSegmentButton(
                        title = "${stringResource(R.string.vault_tab_history)} (${handoffHistory.size})",
                        icon = Icons.Filled.History,
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_tab_history"),
                    )
                }
            }
        }

        if (selectedTab == 0) {
            if (bookmarkedApps.isEmpty()) {
                item(key = "empty_bookmarks") {
                    CyberEmptyState(
                        title = stringResource(R.string.vault_empty_bookmarks_title),
                        description = stringResource(R.string.vault_empty_bookmarks_desc),
                    )
                }
            } else {
                items(
                    items = bookmarkedApps,
                    key = { "bm_${it.repoId}" },
                ) { app ->
                    AxisAppCard(
                        app = app,
                        isBookmarked = true,
                        isNewRelease = uiState.isNewRelease(app),
                        isSelected = isSplitPane && uiState.selectedRepoName == app.name,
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
        } else {
            if (handoffHistory.isEmpty()) {
                item(key = "empty_history") {
                    CyberEmptyState(
                        title = stringResource(R.string.vault_empty_history_title),
                        description = stringResource(R.string.vault_empty_history_desc),
                    )
                }
            } else {
                item(key = "history_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        CyberSectionHeader(
                            title = "DOWNLOADED BUILDS",
                            modifier = Modifier.weight(1f),
                        )
                        CyberOutlinedButton(
                            text = stringResource(R.string.action_clear_history),
                            icon = Icons.Filled.DeleteSweep,
                            onClick = onClearHistory,
                            accentColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("clear_history_button"),
                        )
                    }
                }
                items(
                    items = handoffHistory,
                    key = { "${it.id}_${it.timestampMillis}" },
                ) { record ->
                    HandoffHistoryCard(
                        record = record,
                        installedStatus = uiState.installedStatusFor(record.repoName),
                        onAction = { onInstallOrRedownloadRecord(record) },
                    )
                }
            }
        }

        item(key = "vault_bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VaultSegmentButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(
            width = if (selected) 1.25.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HandoffHistoryCard(
    record: HandoffRecord,
    installedStatus: InstalledAppStatus,
    onAction: () -> Unit,
) {
    val isLocalReady = !record.localFilePath.isNullOrBlank() && File(record.localFilePath).exists()

    CyberPanelCard(
        highlighted = isLocalReady || installedStatus is InstalledAppStatus.UpdateAvailable || record.isPrerelease,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = record.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    CyberBadge(label = record.tagName, isAccent = true)
                    when {
                        installedStatus is InstalledAppStatus.UpToDate -> {
                            CyberBadge(label = stringResource(R.string.badge_installed), isAccent = true)
                        }
                        isLocalReady -> {
                            CyberBadge(label = "READY", isAccent = true)
                        }
                    }
                }
                Text(
                    text = record.apkFileName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${AxisFormatters.formatBytes(record.sizeBytes)}  •  ${AxisFormatters.formatRelativeMillis(record.timestampMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            when {
                installedStatus is InstalledAppStatus.UpToDate -> {
                    CyberPrimaryButton(
                        text = stringResource(R.string.action_upgrade),
                        onClick = {},
                        enabled = false,
                    )
                }
                installedStatus is InstalledAppStatus.UpdateAvailable -> {
                    CyberPrimaryButton(
                        text = stringResource(R.string.action_upgrade),
                        onClick = onAction,
                    )
                }
                isLocalReady -> {
                    CyberPrimaryButton(
                        text = stringResource(R.string.action_install_short),
                        icon = Icons.Filled.InstallMobile,
                        onClick = onAction,
                    )
                }
                else -> {
                    CyberOutlinedButton(
                        text = stringResource(R.string.action_get_apk),
                        icon = Icons.Filled.Download,
                        onClick = onAction,
                    )
                }
            }
        }
    }
}
