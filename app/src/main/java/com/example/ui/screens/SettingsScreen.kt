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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AxisPreferences
import com.example.ui.components.CyberBadge
import com.example.ui.components.CyberOutlinedButton
import com.example.ui.components.CyberPanelCard
import com.example.ui.components.CyberPrimaryButton
import com.example.ui.components.CyberSectionHeader
import com.example.ui.viewmodel.AxisUiState
import com.example.util.AxisFormatters

@Composable
fun SettingsScreen(
    uiState: AxisUiState,
    onUpdateOwner: (String) -> Unit,
    onSaveToken: (String) -> Unit,
    onForceSync: () -> Unit,
    onPurgeCache: () -> Unit,
    onConfigureInstallPermission: () -> Unit,
    onClearDownloadedApks: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var ownerInput by rememberSaveable { mutableStateOf(uiState.githubOwner) }
    var tokenInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(uiState.githubOwner) {
        ownerInput = uiState.githubOwner
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "settings_title") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Terminal,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Source GitHub Node
        item(key = "source_node_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CyberSectionHeader(
                    title = stringResource(R.string.settings_source_section),
                    trailingText = "ACTIVE",
                )
                CyberPanelCard(
                    highlighted = true,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "https://github.com/${uiState.githubOwner}?tab=repositories",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        OutlinedTextField(
                            value = ownerInput,
                            onValueChange = { ownerInput = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.settings_owner_label)) },
                            shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_owner_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CyberPrimaryButton(
                                text = stringResource(R.string.action_save),
                                onClick = { onUpdateOwner(ownerInput) },
                                enabled = ownerInput.isNotBlank() && ownerInput.trim() != uiState.githubOwner,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_save_owner_button"),
                            )
                            CyberOutlinedButton(
                                text = stringResource(R.string.action_reset_default),
                                onClick = {
                                    ownerInput = AxisPreferences.DEFAULT_GITHUB_OWNER
                                    onUpdateOwner(AxisPreferences.DEFAULT_GITHUB_OWNER)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_reset_owner_button"),
                            )
                        }
                        CyberOutlinedButton(
                            text = stringResource(R.string.action_open_github_profile),
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            onClick = {
                                onOpenExternalUrl("https://github.com/${uiState.githubOwner}?tab=repositories")
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Sync Telemetry
        item(key = "telemetry_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CyberSectionHeader(title = stringResource(R.string.settings_telemetry_section))
                CyberPanelCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TelemetryKeyValue(
                            label = stringResource(R.string.settings_rate_limit),
                            value = "${uiState.rateLimit.remaining} / ${uiState.rateLimit.limit}",
                            accent = uiState.rateLimit.remaining > 10,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        TelemetryKeyValue(
                            label = stringResource(R.string.settings_last_sync),
                            value = AxisFormatters.formatRelativeMillis(uiState.lastSyncedMillis),
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        TelemetryKeyValue(
                            label = "Indexed Repositories",
                            value = "${uiState.totalRepoCount} (${uiState.apkReadyCount} APK ready)",
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CyberPrimaryButton(
                                text = "SYNC NOW",
                                icon = Icons.Filled.Refresh,
                                onClick = onForceSync,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_sync_button"),
                            )
                            CyberOutlinedButton(
                                text = stringResource(R.string.action_clear_cache),
                                icon = Icons.Filled.DeleteOutline,
                                onClick = onPurgeCache,
                                accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_purge_cache_button"),
                            )
                        }
                    }
                }
            }
        }

        // Optional GitHub Token
        item(key = "token_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CyberSectionHeader(
                    title = stringResource(R.string.settings_token_section),
                    trailingText = if (uiState.hasToken) "AUTH" else "PUBLIC",
                )
                CyberPanelCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            CyberBadge(
                                label = if (uiState.hasToken) {
                                    stringResource(R.string.settings_token_configured)
                                } else {
                                    stringResource(R.string.settings_token_not_set)
                                },
                                isAccent = uiState.hasToken,
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_token_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            placeholder = { Text(stringResource(R.string.settings_token_placeholder)) },
                            shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_token_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CyberPrimaryButton(
                                text = stringResource(R.string.action_save),
                                onClick = {
                                    onSaveToken(tokenInput)
                                    tokenInput = ""
                                },
                                enabled = tokenInput.isNotBlank(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_save_token_button"),
                            )
                            if (uiState.hasToken) {
                                CyberOutlinedButton(
                                    text = "REMOVE",
                                    onClick = {
                                        tokenInput = ""
                                        onSaveToken("")
                                    },
                                    accentColor = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_remove_token_button"),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Direct APK Installer Protocol & Storage
        item(key = "delivery_protocol_card") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CyberSectionHeader(
                    title = stringResource(R.string.settings_delivery_section),
                    trailingText = if (uiState.canInstallPackages) "READY" else "SETUP",
                )
                CyberPanelCard(
                    highlighted = !uiState.canInstallPackages,
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = stringResource(R.string.settings_delivery_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.settings_install_perm_label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            CyberBadge(
                                label = if (uiState.canInstallPackages) {
                                    stringResource(R.string.settings_install_perm_granted)
                                } else {
                                    stringResource(R.string.settings_install_perm_needed)
                                },
                                isAccent = uiState.canInstallPackages,
                                isAlert = !uiState.canInstallPackages,
                            )
                        }

                        TelemetryKeyValue(
                            label = stringResource(R.string.settings_apk_storage_label),
                            value = AxisFormatters.formatBytes(uiState.downloadedStorageBytes),
                            accent = uiState.downloadedStorageBytes > 0L,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CyberPrimaryButton(
                                text = stringResource(R.string.action_configure_install_perm),
                                icon = Icons.Filled.InstallMobile,
                                onClick = onConfigureInstallPermission,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_install_perm_button"),
                            )
                            CyberOutlinedButton(
                                text = stringResource(R.string.action_clear_apks),
                                icon = Icons.Filled.DeleteOutline,
                                onClick = onClearDownloadedApks,
                                accentColor = if (uiState.downloadedStorageBytes > 0L) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_clear_apks_button"),
                            )
                        }
                    }
                }
            }
        }

        item(key = "settings_bottom_spacer") {
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TelemetryKeyValue(
    label: String,
    value: String,
    accent: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
