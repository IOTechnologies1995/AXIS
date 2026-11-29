package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkAsset
import com.example.data.ApkDownloadState
import com.example.data.AppRelease
import com.example.data.AxisAppEntry
import com.example.data.InstalledAppStatus
import com.example.ui.components.AxisAppCard
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberEmptyState
import com.example.ui.components.CyberLoadingRadar
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.CyberPanelCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.CyberSectionHeader
import com.example.ui.viewmodel.AxisUiState
import com.example.ui.viewmodel.CatalogFilter
import com.example.ui.viewmodel.SortMode
import com.example.ui.viewmodel.SyncStatus
import com.example.util.AxisFormatters
import kotlin.math.roundToInt

@Composable
fun StoreScreen(
    uiState: AxisUiState,
    isSplitPane: Boolean,
    onRefresh: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterSelected: (CatalogFilter) -> Unit,
    onSortModeSelected: (SortMode) -> Unit,
    onOpenDetail: (AxisAppEntry) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onDownloadApk: (AxisAppEntry, AppRelease, ApkAsset) -> Unit,
    onUpgradeApk: (AxisAppEntry, AppRelease, ApkAsset) -> Unit,
    onOpenInstalledApp: (String) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filteredApps = uiState.filteredApps
    val isLoading = uiState.syncStatus is SyncStatus.Loading

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("store_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Brand HUD Header
        item(key = "hud_header") {
            AxisHudHeader(
                ownerHandle = uiState.githubOwner,
                isSyncing = isLoading,
                lastSyncedMillis = uiState.lastSyncedMillis,
                onRefresh = onRefresh,
            )
        }

        // Sync Progress Strip
        if (isLoading && uiState.apps.isNotEmpty()) {
            item(key = "sync_bar") {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        }

        // Error Banner (if error occurred)
        val errorStatus = uiState.syncStatus as? SyncStatus.Error
        if (errorStatus != null) {
            item(key = "error_banner") {
                SyncErrorBanner(
                    error = errorStatus,
                    onRetry = onRefresh,
                )
            }
        }

        // Futuristic Hero Showcase Banner
        item(key = "hero_banner") {
            AxisHeroBanner(
                uiState = uiState,
                onDownloadFeatured = { app, release, apk ->
                    onDownloadApk(app, release, apk)
                },
                onUpgradeFeatured = { app, release, apk ->
                    onUpgradeApk(app, release, apk)
                },
                onOpenInstalledApp = onOpenInstalledApp,
                onCancelDownload = onCancelDownload,
                onOpenFeaturedDetail = { app -> onOpenDetail(app) },
                onOpenGitHubProfile = {
                    onOpenExternalUrl("https://github.com/${uiState.githubOwner}?tab=repositories")
                },
            )
        }

        // Telemetry Stats Row
        item(key = "telemetry_strip") {
            TelemetryMetricsRow(uiState = uiState)
        }

        // Search + Sort Row
        item(key = "search_bar") {
            SearchAndSortBar(
                query = uiState.searchQuery,
                sortMode = uiState.sortMode,
                onQueryChange = onSearchQueryChange,
                onSortSelected = onSortModeSelected,
            )
        }

        // Channel Filter Chips
        item(key = "filter_chips") {
            ChannelFilterRow(
                selectedFilter = uiState.selectedFilter,
                uiState = uiState,
                onFilterSelected = onFilterSelected,
            )
        }

        // Section Header
        item(key = "catalog_header") {
            CyberSectionHeader(
                title = when (uiState.selectedFilter) {
                    CatalogFilter.ALL_REPOS -> stringResource(R.string.filter_all_repos)
                    CatalogFilter.APK_READY -> stringResource(R.string.filter_apk_builds)
                    CatalogFilter.UPDATES -> stringResource(R.string.filter_updates)
                    CatalogFilter.EXPERIMENTAL -> stringResource(R.string.filter_experimental)
                    CatalogFilter.STABLE -> stringResource(R.string.filter_stable)
                },
                trailingText = "${filteredApps.size} NODES",
            )
        }

        // Content State
        when {
            isLoading && uiState.apps.isEmpty() -> {
                item(key = "loading_radar") {
                    CyberLoadingRadar(statusText = stringResource(R.string.status_syncing))
                }
            }

            filteredApps.isEmpty() -> {
                item(key = "empty_state") {
                    CyberEmptyState(
                        title = stringResource(R.string.status_empty_filter_title),
                        description = stringResource(R.string.status_empty_filter_desc),
                        actionLabel = if (uiState.selectedFilter != CatalogFilter.ALL_REPOS || uiState.searchQuery.isNotBlank()) {
                            stringResource(R.string.action_view_all_repos)
                        } else {
                            stringResource(R.string.action_retry)
                        },
                        onAction = {
                            if (uiState.selectedFilter != CatalogFilter.ALL_REPOS || uiState.searchQuery.isNotBlank()) {
                                onSearchQueryChange("")
                                onFilterSelected(CatalogFilter.ALL_REPOS)
                            } else {
                                onRefresh()
                            }
                        },
                    )
                }
            }

            else -> {
                items(
                    items = filteredApps,
                    key = { it.repoId },
                ) { app ->
                    AxisAppCard(
                        app = app,
                        isBookmarked = app.name in uiState.bookmarkedRepos,
                        isNewRelease = uiState.isNewRelease(app),
                        isSelected = isSplitPane && uiState.selectedRepoName == app.name,
                        preferExperimental = uiState.selectedFilter == CatalogFilter.EXPERIMENTAL,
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

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AxisHudHeader(
    ownerHandle: String,
    isSyncing: Boolean,
    lastSyncedMillis: Long,
    onRefresh: () -> Unit,
) {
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
            Image(
                painter = painterResource(id = R.drawable.img_axis_launcher_fg_1795909449459),
                contentDescription = stringResource(R.string.cd_brand_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp))
                    .border(
                        1.2.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                        CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                    ),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.brand_wordmark),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                color = if (isSyncing) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                            )
                    )
                }
                Text(
                    text = "@$ownerHandle // ${AxisFormatters.formatRelativeMillis(lastSyncedMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Surface(
            shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        ) {
            IconButton(
                onClick = onRefresh,
                enabled = !isSyncing,
                modifier = Modifier.testTag("sync_refresh_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.action_sync),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun AxisHeroBanner(
    uiState: AxisUiState,
    onDownloadFeatured: (AxisAppEntry, AppRelease, ApkAsset) -> Unit,
    onUpgradeFeatured: (AxisAppEntry, AppRelease, ApkAsset) -> Unit,
    onOpenInstalledApp: (String) -> Unit,
    onCancelDownload: (Long) -> Unit,
    onOpenFeaturedDetail: (AxisAppEntry) -> Unit,
    onOpenGitHubProfile: () -> Unit,
) {
    val featured = uiState.featuredApp
    val featuredRelease = featured?.latestExperimentalApkRelease ?: featured?.latestApkRelease
    val featuredApk = featuredRelease?.primaryApk
    val featuredDownloadState = featuredApk?.let { uiState.downloadStateFor(it.id) } ?: ApkDownloadState.Idle
    val featuredInstalledStatus = featured?.let { uiState.installedStatusFor(it.name) } ?: InstalledAppStatus.NotInstalled
    val shape = CutCornerShape(topStart = 18.dp, bottomEnd = 18.dp, topEnd = 4.dp, bottomStart = 4.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .testTag("hero_banner_card"),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.4.dp,
            Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.outlineVariant,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                )
            ),
        ),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_axis_hero_banner_1795909450655),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize(),
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.35f),
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (featured != null && featuredRelease != null && featuredApk != null) {
                    CyberBadge(
                        label = when {
                            featuredInstalledStatus is InstalledAppStatus.UpdateAvailable -> "UPGRADE DETECTED"
                            featuredRelease.isPrerelease -> stringResource(R.string.hero_featured_tag)
                            else -> stringResource(R.string.hero_latest_tag)
                        },
                        isAccent = true,
                    )
                    Text(
                        text = featured.displayName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${featuredRelease.tagName}  •  ${AxisFormatters.formatBytes(featuredApk.sizeBytes)}  •  ${AxisFormatters.formatRelativeIsoDate(featuredRelease.publishedAt)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = featured.description.ifBlank { stringResource(R.string.hero_hub_desc) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (featuredDownloadState is ApkDownloadState.Downloading) {
                        LinearProgressIndicator(
                            progress = { featuredDownloadState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when {
                            featuredDownloadState is ApkDownloadState.Downloading -> {
                                CyberOutlinedButton(
                                    text = "CANCEL (${(featuredDownloadState.progress * 100f).roundToInt()}%)",
                                    icon = Icons.Filled.Close,
                                    onClick = { onCancelDownload(featuredApk.id) },
                                    accentColor = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("hero_cancel_button"),
                                )
                            }

                            featuredInstalledStatus is InstalledAppStatus.UpdateAvailable -> {
                                CyberPrimaryButton(
                                    text = stringResource(R.string.action_upgrade),
                                    icon = Icons.Filled.SystemUpdate,
                                    onClick = { onUpgradeFeatured(featured, featuredRelease, featuredApk) },
                                    modifier = Modifier.testTag("hero_upgrade_button"),
                                )
                            }

                            featuredInstalledStatus is InstalledAppStatus.UpToDate -> {
                                CyberOutlinedButton(
                                    text = stringResource(R.string.action_open_app),
                                    icon = Icons.AutoMirrored.Filled.Launch,
                                    onClick = { onOpenInstalledApp(featuredInstalledStatus.packageName) },
                                    modifier = Modifier.testTag("hero_open_button"),
                                )
                            }

                            featuredDownloadState is ApkDownloadState.Downloaded -> {
                                CyberPrimaryButton(
                                    text = stringResource(R.string.action_install_apk),
                                    icon = Icons.Filled.InstallMobile,
                                    onClick = { onDownloadFeatured(featured, featuredRelease, featuredApk) },
                                    modifier = Modifier.testTag("hero_install_button"),
                                )
                            }

                            else -> {
                                CyberPrimaryButton(
                                    text = stringResource(R.string.action_get_apk),
                                    icon = Icons.Filled.Download,
                                    onClick = { onDownloadFeatured(featured, featuredRelease, featuredApk) },
                                    modifier = Modifier.testTag("hero_download_button"),
                                )
                            }
                        }
                        CyberOutlinedButton(
                            text = "DETAILS",
                            onClick = { onOpenFeaturedDetail(featured) },
                            modifier = Modifier.testTag("hero_details_button"),
                        )
                    }
                } else {
                    CyberBadge(
                        label = stringResource(R.string.hero_hub_tag),
                        isAccent = true,
                    )
                    Text(
                        text = uiState.githubOwner,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.hero_hub_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                    CyberOutlinedButton(
                        text = stringResource(R.string.action_open_github_profile),
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        onClick = onOpenGitHubProfile,
                        modifier = Modifier.testTag("hero_github_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetricsRow(uiState: AxisUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MetricTile(
            value = uiState.totalRepoCount.toString(),
            label = stringResource(R.string.metric_repos),
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            value = uiState.apkReadyCount.toString(),
            label = stringResource(R.string.metric_apks),
            highlight = uiState.apkReadyCount > 0,
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            value = uiState.experimentalCount.toString(),
            label = stringResource(R.string.metric_experimental),
            highlight = uiState.experimentalCount > 0,
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            value = AxisFormatters.formatCompactCount(uiState.totalApkDownloads),
            label = stringResource(R.string.metric_downloads),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MetricTile(
    value: String,
    label: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    CyberPanelCard(
        modifier = modifier,
        highlighted = highlight,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SearchAndSortBar(
    query: String,
    sortMode: SortMode,
    onQueryChange: (String) -> Unit,
    onSortSelected: (SortMode) -> Unit,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = stringResource(R.string.search_placeholder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 2.dp, bottomStart = 2.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                cursorColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("store_search_input"),
        )

        Box {
            Surface(
                shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                IconButton(
                    onClick = { sortMenuExpanded = true },
                    modifier = Modifier.testTag("sort_menu_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sort,
                        contentDescription = "Sort builds",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                SortMode.entries.forEach { mode ->
                    val label = when (mode) {
                        SortMode.RECENT -> stringResource(R.string.sort_recent)
                        SortMode.DOWNLOADS -> stringResource(R.string.sort_downloads)
                        SortMode.STARS -> stringResource(R.string.sort_stars)
                        SortMode.NAME -> stringResource(R.string.sort_name)
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (mode == sortMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        },
                        onClick = {
                            sortMenuExpanded = false
                            onSortSelected(mode)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelFilterRow(
    selectedFilter: CatalogFilter,
    uiState: AxisUiState,
    onFilterSelected: (CatalogFilter) -> Unit,
) {
    val filters = listOf(
        Triple(CatalogFilter.ALL_REPOS, stringResource(R.string.filter_all_repos), uiState.totalRepoCount),
        Triple(CatalogFilter.UPDATES, stringResource(R.string.filter_updates), uiState.updatesAvailableCount),
        Triple(CatalogFilter.APK_READY, stringResource(R.string.filter_apk_builds), uiState.apkReadyCount),
        Triple(CatalogFilter.EXPERIMENTAL, stringResource(R.string.filter_experimental), uiState.experimentalCount),
        Triple(
            CatalogFilter.STABLE,
            stringResource(R.string.filter_stable),
            uiState.apps.count { it.hasStableApk },
        ),
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        filters.forEach { (filter, label, count) ->
            val selected = filter == selectedFilter
            FilterChip(
                selected = selected,
                onClick = { onFilterSelected(filter) },
                label = {
                    Text(
                        text = "$label ($count)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
            )
        }
    }
}

@Composable
private fun SyncErrorBanner(
    error: SyncStatus.Error,
    onRetry: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = error.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                if (error.hasCachedData) {
                    Text(
                        text = stringResource(R.string.status_offline_cache),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f),
                    )
                }
            }
            CyberOutlinedButton(
                text = stringResource(R.string.action_retry),
                onClick = onRetry,
                accentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.testTag("retry_sync_button"),
            )
        }
    }
}
