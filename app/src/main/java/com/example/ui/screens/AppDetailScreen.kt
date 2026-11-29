package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ForkRight
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.ui.components.AppMonogramEmblem
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberEmptyState
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.CyberPanelCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.CyberSectionHeader
import com.example.util.AxisFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppDetailScreen(
    app: AxisAppEntry?,
    isBookmarked: Boolean,
    showBackButton: Boolean,
    downloadStateFor: (Long) -> ApkDownloadState,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onDownloadApk: (AppRelease, ApkAsset) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onDeleteApk: (Long, String) -> Unit,
    onCopyApkUrl: (String) -> Unit,
    onShareBuild: (AppRelease, ApkAsset) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (app == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CyberEmptyState(
                title = "Select a Repository Node",
                description = "Choose any build from the AXIS catalog to inspect release notes, APK variants, and version history.",
            )
        }
        return
    }

    val latestApkRelease = app.latestApkRelease
    val archiveReleases = app.releases.filter { it.id != latestApkRelease?.id }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("app_detail_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top Action Row
        item(key = "detail_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (showBackButton) {
                    Surface(
                        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("detail_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                } else {
                    CyberBadge(label = "NODE INSPECTOR", isAccent = true)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.testTag("detail_bookmark_button"),
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(R.string.action_bookmark),
                                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Surface(
                        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    ) {
                        IconButton(
                            onClick = { onOpenExternalUrl(app.repoUrl) },
                            modifier = Modifier.testTag("detail_open_github_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = stringResource(R.string.action_open_repo),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // App Header Identity Card
        item(key = "detail_identity") {
            CyberPanelCard(
                highlighted = app.hasAnyApk,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        AppMonogramEmblem(
                            repoName = app.name,
                            hasApk = app.hasAnyApk,
                            size = 64.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = app.displayName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${app.ownerLogin}/${app.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (latestApkRelease != null) {
                                    CyberBadge(
                                        label = if (latestApkRelease.isPrerelease) {
                                            stringResource(R.string.badge_experimental)
                                        } else {
                                            stringResource(R.string.badge_stable)
                                        },
                                        isAccent = true,
                                    )
                                }
                                if (app.language.isNotBlank()) {
                                    CyberBadge(label = app.language.uppercase())
                                }
                                if (app.isArchived) {
                                    CyberBadge(
                                        label = stringResource(R.string.badge_archived),
                                        isAlert = true,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = app.description.ifBlank { stringResource(R.string.detail_no_description) },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (app.topics.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            app.topics.take(6).forEach { topic ->
                                CyberBadge(label = "#${topic.uppercase()}")
                            }
                        }
                    }
                }
            }
        }

        // Latest APK Release Section
        if (latestApkRelease != null) {
            item(key = "latest_build_section") {
                CyberSectionHeader(
                    title = stringResource(R.string.detail_latest_build),
                    trailingText = latestApkRelease.tagName,
                )
            }

            item(key = "latest_build_card") {
                LatestApkReleaseCard(
                    release = latestApkRelease,
                    downloadStateFor = downloadStateFor,
                    onDownloadApk = { apk -> onDownloadApk(latestApkRelease, apk) },
                    onCancelDownload = onCancelDownload,
                    onDeleteApk = onDeleteApk,
                    onCopyUrl = onCopyApkUrl,
                    onShare = { apk -> onShareBuild(latestApkRelease, apk) },
                    onOpenReleasePage = { onOpenExternalUrl(latestApkRelease.htmlUrl) },
                )
            }

            // Release Notes
            item(key = "changelog_header") {
                CyberSectionHeader(title = stringResource(R.string.detail_changelog))
            }

            item(key = "changelog_card") {
                val cleanedNotes = AxisFormatters.cleanChangelogMarkdown(latestApkRelease.changelog)
                CyberPanelCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = cleanedNotes.ifBlank { stringResource(R.string.detail_no_changelog) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        } else {
            item(key = "no_apk_card") {
                CyberEmptyState(
                    title = stringResource(R.string.detail_no_apk_title),
                    description = stringResource(R.string.detail_no_apk_desc),
                    actionLabel = stringResource(R.string.action_open_repo),
                    onAction = { onOpenExternalUrl("${app.repoUrl}/releases") },
                )
            }
        }

        // Build Archive (Older Releases)
        if (archiveReleases.isNotEmpty()) {
            item(key = "archive_header") {
                CyberSectionHeader(
                    title = stringResource(R.string.detail_build_archive),
                    trailingText = "${archiveReleases.size} VERSIONS",
                )
            }

            items(
                items = archiveReleases,
                key = { it.id },
            ) { release ->
                ArchiveReleaseRow(
                    release = release,
                    downloadStateFor = downloadStateFor,
                    onDownloadApk = { apk -> onDownloadApk(release, apk) },
                    onCancelDownload = onCancelDownload,
                    onOpenReleasePage = { onOpenExternalUrl(release.htmlUrl) },
                )
            }
        }

        // Repository Telemetry Footer
        item(key = "repo_telemetry_header") {
            CyberSectionHeader(title = stringResource(R.string.detail_about_repo))
        }

        item(key = "repo_telemetry_card") {
            CyberPanelCard(contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        RepoStatCell(
                            icon = Icons.Filled.Star,
                            value = AxisFormatters.formatCompactCount(app.stars),
                            label = "STARS",
                        )
                        RepoStatCell(
                            icon = Icons.Filled.ForkRight,
                            value = AxisFormatters.formatCompactCount(app.forks),
                            label = "FORKS",
                        )
                        RepoStatCell(
                            icon = Icons.Filled.Download,
                            value = AxisFormatters.formatCompactCount(app.totalApkDownloads),
                            label = "APK PULLS",
                        )
                        RepoStatCell(
                            icon = Icons.Filled.Code,
                            value = app.releases.size.toString(),
                            label = "RELEASES",
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Updated ${AxisFormatters.formatAbsoluteDate(app.updatedAt)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        CyberOutlinedButton(
                            text = stringResource(R.string.action_open_repo),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = { onOpenExternalUrl(app.repoUrl) },
                        )
                    }
                }
            }
        }

        item(key = "detail_bottom_spacer") {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun LatestApkReleaseCard(
    release: AppRelease,
    downloadStateFor: (Long) -> ApkDownloadState,
    onDownloadApk: (ApkAsset) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onDeleteApk: (Long, String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onShare: (ApkAsset) -> Unit,
    onOpenReleasePage: () -> Unit,
) {
    val primaryApk = release.primaryApk ?: return

    CyberPanelCard(
        highlighted = true,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = release.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Published ${AxisFormatters.formatAbsoluteDate(release.publishedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                CyberBadge(
                    label = if (release.isPrerelease) "EXPERIMENTAL" else "RELEASE",
                    isAccent = true,
                )
            }

            // Individual APK Packages
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                release.apkAssets.forEachIndexed { index, apk ->
                    val downloadState = downloadStateFor(apk.id)

                    Surface(
                        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (index == 0 || downloadState is ApkDownloadState.Downloaded) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = apk.fileName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${AxisFormatters.formatBytes(apk.sizeBytes)}  •  ${AxisFormatters.formatCompactCount(apk.downloadCount)} downloads",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Row {
                                    if (downloadState is ApkDownloadState.Downloaded) {
                                        IconButton(
                                            onClick = { onDeleteApk(apk.id, downloadState.filePath) },
                                            modifier = Modifier.testTag("delete_apk_${apk.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = stringResource(R.string.action_delete_apk),
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onCopyUrl(apk.downloadUrl) },
                                        modifier = Modifier.testTag("copy_apk_url_${apk.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = stringResource(R.string.action_copy_url),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            when (downloadState) {
                                is ApkDownloadState.Downloading -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        LinearProgressIndicator(
                                            progress = { downloadState.progress },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "${AxisFormatters.formatBytes(downloadState.downloadedBytes)} / ${AxisFormatters.formatBytes(downloadState.totalBytes)} (${(downloadState.progress * 100f).roundToInt()}%)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            CyberOutlinedButton(
                                                text = stringResource(R.string.action_cancel),
                                                icon = Icons.Filled.Close,
                                                onClick = { onCancelDownload(apk.id) },
                                                accentColor = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.testTag("detail_cancel_apk_${apk.id}"),
                                            )
                                        }
                                    }
                                }

                                is ApkDownloadState.Downloaded -> {
                                    CyberPrimaryButton(
                                        text = stringResource(R.string.action_install_apk),
                                        icon = Icons.Filled.InstallMobile,
                                        onClick = { onDownloadApk(apk) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("detail_install_apk_${apk.id}"),
                                    )
                                }

                                else -> {
                                    if (downloadState is ApkDownloadState.Failed) {
                                        Text(
                                            text = downloadState.message,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    CyberPrimaryButton(
                                        text = stringResource(R.string.action_download_apk),
                                        icon = Icons.Filled.Download,
                                        onClick = { onDownloadApk(apk) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("detail_download_apk_${apk.id}"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Secondary actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CyberOutlinedButton(
                    text = stringResource(R.string.action_open_release),
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    onClick = onOpenReleasePage,
                    modifier = Modifier.weight(1f),
                )
                CyberOutlinedButton(
                    text = stringResource(R.string.action_share),
                    icon = Icons.Filled.Share,
                    onClick = { onShare(primaryApk) },
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                text = stringResource(R.string.detail_handoff_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ArchiveReleaseRow(
    release: AppRelease,
    downloadStateFor: (Long) -> ApkDownloadState,
    onDownloadApk: (ApkAsset) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onOpenReleasePage: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    CyberPanelCard(
        onClick = { expanded = !expanded },
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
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
                            text = release.tagName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (release.isPrerelease) {
                            CyberBadge(label = "EXP", isAccent = true)
                        }
                        if (release.hasApk) {
                            CyberBadge(label = "${release.apkAssets.size} APK", isAccent = true)
                        }
                    }
                    Text(
                        text = AxisFormatters.formatAbsoluteDate(release.publishedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse release" else "Expand release",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val notes = AxisFormatters.cleanChangelogMarkdown(release.changelog)
                    if (notes.isNotBlank()) {
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    release.apkAssets.forEach { apk ->
                        val state = downloadStateFor(apk.id)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = apk.fileName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = AxisFormatters.formatBytes(apk.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                when (state) {
                                    is ApkDownloadState.Downloading -> {
                                        CyberOutlinedButton(
                                            text = "${(state.progress * 100f).roundToInt()}%",
                                            icon = Icons.Filled.Close,
                                            onClick = { onCancelDownload(apk.id) },
                                            accentColor = MaterialTheme.colorScheme.error,
                                        )
                                    }

                                    is ApkDownloadState.Downloaded -> {
                                        CyberPrimaryButton(
                                            text = stringResource(R.string.action_install_short),
                                            icon = Icons.Filled.InstallMobile,
                                            onClick = { onDownloadApk(apk) },
                                        )
                                    }

                                    else -> {
                                        CyberOutlinedButton(
                                            text = stringResource(R.string.action_get_apk),
                                            icon = Icons.Filled.Download,
                                            onClick = { onDownloadApk(apk) },
                                        )
                                    }
                                }
                            }
                            if (state is ApkDownloadState.Downloading) {
                                LinearProgressIndicator(
                                    progress = { state.progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                )
                            }
                        }
                    }
                    if (!release.hasApk) {
                        CyberOutlinedButton(
                            text = stringResource(R.string.action_open_release),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = onOpenReleasePage,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoStatCell(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
