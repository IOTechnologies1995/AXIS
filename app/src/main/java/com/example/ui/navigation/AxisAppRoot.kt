package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.ApkAsset
import com.example.data.AppRelease
import com.example.data.AxisAppEntry
import com.example.data.InstalledAppStatus
import com.example.ui.components.CyberGridBackdrop
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.screens.AppDetailScreen
import com.example.ui.screens.LabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoreScreen
import com.example.ui.screens.VaultScreen
import com.example.ui.viewmodel.AxisViewModel
import com.example.util.AxisIntents

const val ROUTE_STORE = "store"
const val ROUTE_LAB = "lab"
const val ROUTE_VAULT = "vault"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_DETAIL = "detail/{repoName}"

private data class AxisNavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val axisDestinations = listOf(
    AxisNavDestination(ROUTE_STORE, R.string.nav_store, Icons.Filled.GridView, Icons.Outlined.GridView),
    AxisNavDestination(ROUTE_LAB, R.string.nav_experimental, Icons.Filled.Science, Icons.Outlined.Science),
    AxisNavDestination(ROUTE_VAULT, R.string.nav_vault, Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks),
    AxisNavDestination(ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
)

@Composable
fun AxisAppRoot(
    viewModel: AxisViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val browserErrorMsg = stringResource(R.string.snackbar_browser_error)
    val urlCopiedMsg = stringResource(R.string.snackbar_url_copied)
    val ownerUpdatedMsg = stringResource(R.string.snackbar_owner_updated)
    val tokenSavedMsg = stringResource(R.string.snackbar_token_saved)
    val tokenRemovedMsg = stringResource(R.string.snackbar_token_removed)
    val cacheClearedMsg = stringResource(R.string.snackbar_cache_cleared)
    val historyClearedMsg = stringResource(R.string.snackbar_history_cleared)
    val downloadCancelledMsg = stringResource(R.string.snackbar_download_cancelled)
    val apkDeletedMsg = stringResource(R.string.snackbar_apk_deleted)
    val apksClearedMsg = stringResource(R.string.snackbar_apks_cleared)
    val appLinkedMsg = stringResource(R.string.snackbar_app_linked)
    val appUnlinkedMsg = stringResource(R.string.snackbar_app_unlinked)
    val openAppErrorMsg = stringResource(R.string.snackbar_open_app_error)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onAppResumed()
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    val handleOpenExternalUrl: (String) -> Unit = { url ->
        val launched = AxisIntents.openExternalUrl(context, url)
        if (!launched) {
            viewModel.postMessage(browserErrorMsg)
        }
    }

    val handleDownloadOrInstallApk: (AxisAppEntry, AppRelease, ApkAsset) -> Unit = { app, release, asset ->
        viewModel.downloadOrInstallApk(app, release, asset)
    }

    val handleUpgradeApk: (AxisAppEntry, AppRelease, ApkAsset) -> Unit = { app, release, asset ->
        viewModel.upgradeApp(app, release, asset)
    }

    val handleOpenInstalledApp: (String) -> Unit = { packageName ->
        viewModel.openInstalledApp(packageName, openAppErrorMsg)
    }

    val handleCancelDownload: (Long) -> Unit = { assetId ->
        viewModel.cancelDownload(assetId, downloadCancelledMsg)
    }

    val handleDeleteApk: (Long, String) -> Unit = { assetId, filePath ->
        viewModel.deleteDownloadedApk(assetId, filePath, apkDeletedMsg)
    }

    val handleCopyUrl: (String) -> Unit = { url ->
        AxisIntents.copyToClipboard(context, "AXIS APK URL", url)
        viewModel.postMessage(urlCopiedMsg)
    }

    val handleShareBuild: (AxisAppEntry, AppRelease, ApkAsset) -> Unit = { app, release, asset ->
        AxisIntents.shareBuildLink(context, app.displayName, release.tagName, asset.downloadUrl)
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_STORE
    val isDetailRoute = currentRoute.startsWith("detail/")

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        val navigateToTab: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        val handleOpenDetail: (AxisAppEntry) -> Unit = { app ->
            viewModel.onSelectApp(app)
            if (!isExpanded) {
                navController.navigate("detail/${Uri.encode(app.name)}")
            }
        }

        CyberGridBackdrop {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                bottomBar = {
                    if (!isExpanded && !isDetailRoute) {
                        AxisBottomNavBar(
                            currentRoute = currentRoute,
                            onSelectRoute = navigateToTab,
                        )
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isExpanded) {
                        AxisSideNavRail(
                            currentRoute = currentRoute,
                            onSelectRoute = navigateToTab,
                        )
                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(if (isExpanded && currentRoute != ROUTE_SETTINGS) 0.52f else 1f)
                            .fillMaxHeight(),
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_STORE,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            composable(ROUTE_STORE) {
                                StoreScreen(
                                    uiState = uiState,
                                    isSplitPane = isExpanded,
                                    onRefresh = { viewModel.syncNow() },
                                    onSearchQueryChange = viewModel::onSearchQueryChanged,
                                    onFilterSelected = viewModel::onFilterSelected,
                                    onSortModeSelected = viewModel::onSortModeSelected,
                                    onOpenDetail = handleOpenDetail,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onDownloadApk = handleDownloadOrInstallApk,
                                    onUpgradeApk = handleUpgradeApk,
                                    onOpenInstalledApp = handleOpenInstalledApp,
                                    onCancelDownload = handleCancelDownload,
                                    onOpenExternalUrl = handleOpenExternalUrl,
                                )
                            }

                            composable(ROUTE_LAB) {
                                LabScreen(
                                    uiState = uiState,
                                    isSplitPane = isExpanded,
                                    onRefresh = { viewModel.syncNow() },
                                    onOpenDetail = handleOpenDetail,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onDownloadApk = handleDownloadOrInstallApk,
                                    onUpgradeApk = handleUpgradeApk,
                                    onOpenInstalledApp = handleOpenInstalledApp,
                                    onCancelDownload = handleCancelDownload,
                                    onOpenExternalUrl = handleOpenExternalUrl,
                                )
                            }

                            composable(ROUTE_VAULT) {
                                VaultScreen(
                                    uiState = uiState,
                                    isSplitPane = isExpanded,
                                    onOpenDetail = handleOpenDetail,
                                    onToggleBookmark = viewModel::toggleBookmark,
                                    onDownloadApk = handleDownloadOrInstallApk,
                                    onUpgradeApk = handleUpgradeApk,
                                    onOpenInstalledApp = handleOpenInstalledApp,
                                    onCancelDownload = handleCancelDownload,
                                    onInstallOrRedownloadRecord = viewModel::installOrRedownloadRecord,
                                    onOpenExternalUrl = handleOpenExternalUrl,
                                    onClearHistory = { viewModel.clearDownloadHistory(historyClearedMsg) },
                                )
                            }

                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    uiState = uiState,
                                    onUpdateOwner = { newOwner ->
                                        viewModel.updateGithubOwner(newOwner, ownerUpdatedMsg)
                                    },
                                    onSaveToken = { token ->
                                        viewModel.saveGithubToken(token, tokenSavedMsg, tokenRemovedMsg)
                                    },
                                    onForceSync = { viewModel.syncNow() },
                                    onPurgeCache = { viewModel.purgeLocalCache(cacheClearedMsg) },
                                    onConfigureInstallPermission = { viewModel.openInstallPermissionSettings() },
                                    onClearDownloadedApks = { viewModel.clearAllDownloadedApks(apksClearedMsg) },
                                    onOpenExternalUrl = handleOpenExternalUrl,
                                )
                            }

                            composable(
                                route = ROUTE_DETAIL,
                                arguments = listOf(navArgument("repoName") { type = NavType.StringType }),
                            ) { entry ->
                                val repoName = entry.arguments?.getString("repoName")?.let { Uri.decode(it) }
                                val app = uiState.apps.firstOrNull { it.name == repoName } ?: uiState.selectedApp
                                val status = app?.let { uiState.installedStatusFor(it.name) }
                                    ?: InstalledAppStatus.NotInstalled
                                AppDetailScreen(
                                    app = app,
                                    isBookmarked = app != null && app.name in uiState.bookmarkedRepos,
                                    showBackButton = true,
                                    installedStatus = status,
                                    installedApps = uiState.installedApps,
                                    hasManualPackageLink = app != null && app.name in uiState.repoPackageLinks,
                                    downloadStateFor = uiState::downloadStateFor,
                                    onBack = { navController.popBackStack() },
                                    onToggleBookmark = { app?.let { viewModel.toggleBookmark(it.name) } },
                                    onDownloadApk = { release, asset ->
                                        app?.let { handleDownloadOrInstallApk(it, release, asset) }
                                    },
                                    onUpgradeApk = { release, asset ->
                                        app?.let { handleUpgradeApk(it, release, asset) }
                                    },
                                    onOpenInstalledApp = handleOpenInstalledApp,
                                    onLinkInstalledApp = { pkgName ->
                                        app?.let { viewModel.linkRepoToInstalledApp(it.name, pkgName, appLinkedMsg) }
                                    },
                                    onUnlinkInstalledApp = {
                                        app?.let { viewModel.unlinkRepoPackage(it.name, appUnlinkedMsg) }
                                    },
                                    onCancelDownload = handleCancelDownload,
                                    onDeleteApk = handleDeleteApk,
                                    onCopyApkUrl = handleCopyUrl,
                                    onShareBuild = { release, asset ->
                                        app?.let { handleShareBuild(it, release, asset) }
                                    },
                                    onOpenExternalUrl = handleOpenExternalUrl,
                                )
                            }
                        }
                    }

                    // Expanded Tablet Split-Pane Detail Inspector
                    if (isExpanded && currentRoute != ROUTE_SETTINGS) {
                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                        val selectedApp = uiState.selectedApp
                        val selectedStatus = selectedApp?.let { uiState.installedStatusFor(it.name) }
                            ?: InstalledAppStatus.NotInstalled
                        AppDetailScreen(
                            app = selectedApp,
                            isBookmarked = selectedApp != null && selectedApp.name in uiState.bookmarkedRepos,
                            showBackButton = false,
                            installedStatus = selectedStatus,
                            installedApps = uiState.installedApps,
                            hasManualPackageLink = selectedApp != null && selectedApp.name in uiState.repoPackageLinks,
                            downloadStateFor = uiState::downloadStateFor,
                            onBack = {},
                            onToggleBookmark = { selectedApp?.let { viewModel.toggleBookmark(it.name) } },
                            onDownloadApk = { release, asset ->
                                selectedApp?.let { handleDownloadOrInstallApk(it, release, asset) }
                            },
                            onUpgradeApk = { release, asset ->
                                selectedApp?.let { handleUpgradeApk(it, release, asset) }
                            },
                            onOpenInstalledApp = handleOpenInstalledApp,
                            onLinkInstalledApp = { pkgName ->
                                selectedApp?.let { viewModel.linkRepoToInstalledApp(it.name, pkgName, appLinkedMsg) }
                            },
                            onUnlinkInstalledApp = {
                                selectedApp?.let { viewModel.unlinkRepoPackage(it.name, appUnlinkedMsg) }
                            },
                            onCancelDownload = handleCancelDownload,
                            onDeleteApk = handleDeleteApk,
                            onCopyApkUrl = handleCopyUrl,
                            onShareBuild = { release, asset ->
                                selectedApp?.let { handleShareBuild(it, release, asset) }
                            },
                            onOpenExternalUrl = handleOpenExternalUrl,
                            modifier = Modifier
                                .weight(0.48f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }

    if (uiState.showInstallPermissionDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissInstallPermissionDialog() },
            shape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Filled.InstallMobile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.dialog_install_perm_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_install_perm_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                CyberPrimaryButton(
                    text = stringResource(R.string.dialog_install_perm_confirm),
                    onClick = { viewModel.openInstallPermissionSettings() },
                    modifier = Modifier.testTag("dialog_open_install_settings_button"),
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.dismissInstallPermissionDialog() },
                    modifier = Modifier.testTag("dialog_cancel_install_settings_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun AxisBottomNavBar(
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
) {
    Column {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
        ) {
            axisDestinations.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectRoute(dest.route) },
                    icon = {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = stringResource(dest.labelRes),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(dest.labelRes).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("nav_${dest.route}"),
                )
            }
        }
    }
}

@Composable
private fun AxisSideNavRail(
    currentRoute: String,
    onSelectRoute: (String) -> Unit,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.width(84.dp),
    ) {
        axisDestinations.forEach { dest ->
            val selected = currentRoute == dest.route
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectRoute(dest.route) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = stringResource(dest.labelRes),
                    )
                },
                label = {
                    Text(
                        text = stringResource(dest.labelRes).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier.testTag("rail_${dest.route}"),
            )
        }
    }
}
