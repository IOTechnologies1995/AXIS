package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkAsset
import com.example.data.ApkDownloadState
import com.example.data.AppRelease
import com.example.data.AxisAppEntry
import com.example.data.InstalledAppStatus
import com.example.util.AxisFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AxisAppCard(
    app: AxisAppEntry,
    isBookmarked: Boolean,
    isNewRelease: Boolean,
    isSelected: Boolean = false,
    preferExperimental: Boolean = false,
    installedStatus: InstalledAppStatus = InstalledAppStatus.NotInstalled,
    downloadStateFor: (Long) -> ApkDownloadState = { ApkDownloadState.Idle },
    onOpenDetail: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDownloadApk: (AppRelease, ApkAsset) -> Unit,
    onUpgradeApk: (AppRelease, ApkAsset) -> Unit = onDownloadApk,
    onOpenInstalledApp: (String) -> Unit = {},
    onCancelDownload: (Long) -> Unit = {},
    onOpenRepo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetRelease = if (preferExperimental) {
        app.latestExperimentalApkRelease ?: app.latestApkRelease
    } else {
        app.latestApkRelease
    }
    val primaryApk = targetRelease?.primaryApk
    val primaryDownloadState = primaryApk?.let { downloadStateFor(it.id) } ?: ApkDownloadState.Idle

    CyberPanelCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_card_${app.name}"),
        highlighted = isSelected || installedStatus is InstalledAppStatus.UpdateAvailable || app.hasAnyApk,
        onClick = onOpenDetail,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppMonogramEmblem(
                    repoName = app.name,
                    hasApk = app.hasAnyApk,
                    size = 52.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = app.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        when (installedStatus) {
                            is InstalledAppStatus.UpdateAvailable -> {
                                CyberBadge(
                                    label = stringResource(R.string.badge_update_available),
                                    isAccent = true,
                                )
                            }
                            is InstalledAppStatus.UpToDate -> {
                                CyberBadge(
                                    label = stringResource(R.string.badge_installed),
                                    isAccent = true,
                                )
                            }
                            InstalledAppStatus.NotInstalled -> {
                                if (isNewRelease) {
                                    CyberBadge(
                                        label = stringResource(R.string.badge_new),
                                        isAccent = true,
                                    )
                                }
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (targetRelease != null) {
                            CyberBadge(
                                label = targetRelease.tagName,
                                isAccent = true,
                            )
                            if (targetRelease.isPrerelease) {
                                CyberBadge(
                                    label = stringResource(R.string.badge_experimental),
                                    isAccent = true,
                                )
                            } else {
                                CyberBadge(
                                    label = stringResource(R.string.badge_stable),
                                    isAccent = false,
                                )
                            }
                        } else {
                            CyberBadge(
                                label = stringResource(R.string.badge_source_only),
                                isAccent = false,
                            )
                        }

                        if (installedStatus is InstalledAppStatus.UpdateAvailable) {
                            CyberBadge(
                                label = "v${installedStatus.installedVersionName.removePrefix("v")} -> ${installedStatus.availableTagName}",
                                isAccent = true,
                            )
                        } else if (app.language.isNotBlank()) {
                            CyberBadge(
                                label = app.language.uppercase(),
                                isAccent = false,
                            )
                        }

                        if (app.isArchived) {
                            CyberBadge(
                                label = stringResource(R.string.badge_archived),
                                isAlert = true,
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("bookmark_button_${app.name}"),
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = stringResource(R.string.action_bookmark),
                        tint = if (isBookmarked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Text(
                text = app.description.ifBlank { stringResource(R.string.detail_no_description) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (primaryApk != null) {
                        TelemetryChip(
                            icon = if (targetRelease.isPrerelease) Icons.Filled.Science else Icons.Filled.Download,
                            text = AxisFormatters.formatBytes(primaryApk.sizeBytes),
                            highlight = true,
                        )
                        TelemetryChip(
                            icon = Icons.Filled.Download,
                            text = AxisFormatters.formatCompactCount(app.totalApkDownloads),
                        )
                    } else {
                        TelemetryChip(
                            icon = Icons.Filled.Star,
                            text = AxisFormatters.formatCompactCount(app.stars),
                        )
                        Text(
                            text = AxisFormatters.formatRelativeIsoDate(app.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (targetRelease != null && primaryApk != null) {
                    when {
                        primaryDownloadState is ApkDownloadState.Downloading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${(primaryDownloadState.progress * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                IconButton(
                                    onClick = { onCancelDownload(primaryApk.id) },
                                    modifier = Modifier.testTag("cancel_apk_button_${app.name}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.action_cancel_download),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }

                        installedStatus is InstalledAppStatus.UpdateAvailable -> {
                            CyberPrimaryButton(
                                text = stringResource(R.string.action_upgrade),
                                icon = Icons.Filled.SystemUpdate,
                                onClick = { onUpgradeApk(targetRelease, primaryApk) },
                                enabled = true,
                                modifier = Modifier.testTag("upgrade_apk_button_${app.name}"),
                            )
                        }

                        installedStatus is InstalledAppStatus.UpToDate -> {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CyberOutlinedButton(
                                    text = stringResource(R.string.action_open_app),
                                    icon = Icons.AutoMirrored.Filled.Launch,
                                    onClick = { onOpenInstalledApp(installedStatus.packageName) },
                                    modifier = Modifier.testTag("open_installed_button_${app.name}"),
                                )
                                CyberPrimaryButton(
                                    text = stringResource(R.string.action_upgrade),
                                    onClick = {},
                                    enabled = false,
                                    modifier = Modifier.testTag("upgrade_disabled_button_${app.name}"),
                                )
                            }
                        }

                        primaryDownloadState is ApkDownloadState.Downloaded -> {
                            CyberPrimaryButton(
                                text = stringResource(R.string.action_install_short),
                                icon = Icons.Filled.InstallMobile,
                                onClick = { onDownloadApk(targetRelease, primaryApk) },
                                modifier = Modifier.testTag("install_apk_button_${app.name}"),
                            )
                        }

                        else -> {
                            CyberPrimaryButton(
                                text = stringResource(R.string.action_get_apk),
                                icon = Icons.Filled.Download,
                                onClick = { onDownloadApk(targetRelease, primaryApk) },
                                modifier = Modifier.testTag("get_apk_button_${app.name}"),
                            )
                        }
                    }
                } else {
                    CyberOutlinedButton(
                        text = stringResource(R.string.action_open_repo),
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = onOpenRepo,
                        modifier = Modifier.testTag("open_repo_button_${app.name}"),
                    )
                }
            }

            if (primaryDownloadState is ApkDownloadState.Downloading) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { primaryDownloadState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    Text(
                        text = "${AxisFormatters.formatBytes(primaryDownloadState.downloadedBytes)} / ${AxisFormatters.formatBytes(primaryDownloadState.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    highlight: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
