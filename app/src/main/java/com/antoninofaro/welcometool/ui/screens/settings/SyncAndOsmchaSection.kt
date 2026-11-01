package com.antoninofaro.welcometool.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.repository.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncAndOsmchaSection(
    viewModel: SettingsViewModel,
    settings: AppSettings,
    tokenVerification: TokenVerificationState,
    expandedSections: Set<String>,
    onToggle: (String) -> Unit,
    onShowOsmchaTokenDialog: () -> Unit,
    onShowRemoveTokenDialog: () -> Unit
) {
    val isExpanded = "sync" in expandedSections
    val context = LocalContext.current

    val hasTokenSaved = settings.osmchaToken.isNotBlank()
    val hasVerifiedUsername = settings.verifiedOsmchaUsername.isNotBlank()
    val isVerifying = tokenVerification is TokenVerificationState.Verifying
    val tokenLast4 = remember(settings.osmchaToken) {
        if (settings.osmchaToken.length >= 4) settings.osmchaToken.takeLast(4) else ""
    }

    ExpandableSettingsSection(
        icon = Icons.Default.Sync,
        title = stringResource(R.string.data_sync_section) + " & OSMCha",
        isExpanded = isExpanded,
        onToggle = { onToggle("sync") }
    ) {
        // --- DATA SYNC ---
        SettingsToggleItem(
            icon = Icons.Default.Refresh,
            title = stringResource(R.string.auto_refresh_title),
            description = stringResource(R.string.auto_refresh_desc),
            checked = settings.autoRefresh,
            onCheckedChange = viewModel::updateAutoRefresh
        )

        AnimatedVisibility(visible = settings.autoRefresh) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                var intervalText by remember(settings.autoRefreshInterval) {
                    mutableStateOf(settings.autoRefreshInterval.toString())
                }
                val interval = intervalText.toIntOrNull()
                ValidatedSettingsTextField(
                    value = intervalText,
                    onValueChange = { text ->
                        intervalText = text
                        text.toIntOrNull()
                            ?.let { v -> if (v in 15..120) viewModel.updateAutoRefreshInterval(v) }
                    },
                    label = { Text(stringResource(R.string.refresh_interval_label)) },
                    isError = interval?.let { it !in 15..120 } ?: (intervalText.isNotEmpty()),
                    supportingText = {
                        Text(
                            interval?.let {
                                if (it in 15..120) {
                                    stringResource(
                                        R.string.interval_minutes,
                                        it
                                    )
                                } else {
                                    stringResource(R.string.min_interval_hint)
                                }
                            } ?: stringResource(R.string.min_interval_hint)
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        FilledTonalButton(
            onClick = { viewModel.triggerManualSync(context) },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.sync_now_btn))
        }

        Spacer(modifier = Modifier.height(12.dp))

        SettingsToggleItem(
            icon = Icons.Default.CloudDownload,
            title = stringResource(R.string.fetch_changeset_diffs_title),
            description = stringResource(R.string.fetch_changeset_diffs_desc),
            checked = settings.fetchChangesetDiffs,
            onCheckedChange = viewModel::updateFetchChangesetDiffs
        )

        // --- OSMCHA INTEGRATION ---
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 16.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        Text(
            text = "INTEGRAZIONE OSMCHA",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (!hasTokenSaved) {
            Text(
                text = stringResource(R.string.osmcha_details_toggle_disabled_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            FilledTonalButton(
                onClick = onShowOsmchaTokenDialog,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.VpnKey, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.osmcha_token_label))
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                if (hasVerifiedUsername) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Column {
                        Text(
                            stringResource(
                                R.string.osmcha_connected_as,
                                settings.verifiedOsmchaUsername
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (tokenLast4.isNotBlank()) {
                            Text(
                                stringResource(R.string.osmcha_token_masked, tokenLast4),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        stringResource(R.string.osmcha_token_saved_unverified),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                }
                FilledTonalButton(
                    onClick = { viewModel.reverifyOsmchaToken() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    enabled = !isVerifying,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.verify_btn))
                }
                FilledTonalButton(
                    onClick = onShowRemoveTokenDialog,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.remove_btn))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            var autoRefreshDaysText by remember(settings.osmchaAutoRefreshDays) {
                mutableStateOf(settings.osmchaAutoRefreshDays.toString())
            }
            val autoRefreshDays = autoRefreshDaysText.toIntOrNull()
            ValidatedSettingsTextField(
                value = autoRefreshDaysText,
                onValueChange = { text ->
                    autoRefreshDaysText = text
                    text.toIntOrNull()
                        ?.let { v -> if (v in 1..30) viewModel.updateOsmchaAutoRefreshDays(v) }
                },
                label = { Text(stringResource(R.string.osmcha_auto_refresh_label)) },
                isError = autoRefreshDays?.let { it !in 1..30 }
                    ?: (autoRefreshDaysText.isNotEmpty()),
                supportingText = {
                    Text(
                        autoRefreshDays?.let {
                            if (it in 1..30) {
                                stringResource(
                                    R.string.osmcha_auto_days,
                                    it
                                )
                            } else {
                                stringResource(R.string.osmcha_range_hint)
                            }
                        } ?: stringResource(R.string.osmcha_range_hint)
                    )
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            val canEnableOsmchaDiffs = hasTokenSaved && hasVerifiedUsername

            SettingsToggleItem(
                icon = Icons.Default.Check,
                title = stringResource(R.string.osmcha_details_toggle_title),
                description = if (canEnableOsmchaDiffs) {
                    stringResource(R.string.osmcha_details_toggle_subtitle)
                } else {
                    stringResource(R.string.osmcha_details_toggle_disabled_hint)
                },
                checked = settings.fetchChangesetDetailsFromOsmcha && canEnableOsmchaDiffs,
                onCheckedChange = { enabled ->
                    if (canEnableOsmchaDiffs) {
                        viewModel.updateFetchChangesetDetailsFromOsmcha(enabled)
                    }
                },
                enabled = canEnableOsmchaDiffs
            )
        }
    }
}
