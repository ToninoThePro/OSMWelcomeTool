package com.antoninofaro.welcometool.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antoninofaro.welcometool.BuildConfig
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.repository.AppSettings
import com.antoninofaro.welcometool.utils.NetworkStats

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutAndDebugSection(
    viewModel: SettingsViewModel,
    settings: AppSettings,
    expandedSections: Set<String>,
    onToggle: (String) -> Unit,
    onNavigateToLicenses: () -> Unit,
    appVersionName: String
) {
    val isExpanded = "info" in expandedSections

    val title = if (BuildConfig.DEBUG) {
        stringResource(R.string.other_info_section) + " & " + stringResource(R.string.debug_section)
    } else {
        stringResource(R.string.other_info_section)
    }

    ExpandableSettingsSection(
        icon = Icons.Default.Info,
        title = title,
        isExpanded = isExpanded,
        onToggle = { onToggle("info") }
    ) {
        SettingsInfoItem(
            icon = Icons.Default.Info,
            title = stringResource(R.string.app_version),
            description = appVersionName
        )

        Spacer(modifier = Modifier.height(8.dp))

        ListItem(
            headlineContent = {
                Text(
                    stringResource(R.string.licenses_btn),
                    fontWeight = FontWeight.Medium
                )
            },
            supportingContent = { Text(stringResource(R.string.licenses_desc)) },
            leadingContent = {
                Icon(
                    Icons.Default.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onNavigateToLicenses)
                .padding(vertical = 4.dp)
        )

        if (BuildConfig.DEBUG) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Text(
                text = "DEBUG",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            SettingsInfoItem(
                icon = Icons.Default.BugReport,
                title = stringResource(R.string.debug_changeset_title),
                description = stringResource(
                    R.string.debug_changeset_id,
                    settings.lastKnownChangesetId
                )
            )
            Text(
                text = stringResource(
                    R.string.debug_changeset_date,
                    settings.lastKnownChangesetDate.ifBlank {
                        stringResource(R.string.not_available)
                    }
                ),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 56.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            val networkRequests by NetworkStats.requests.collectAsStateWithLifecycle()
            SettingsInfoItem(
                icon = Icons.Default.BugReport,
                title = stringResource(R.string.debug_network_title),
                description = stringResource(
                    R.string.debug_network_total,
                    networkRequests.values.sum()
                )
            )
            val networkText = if (networkRequests.isEmpty()) {
                stringResource(R.string.debug_network_empty)
            } else {
                networkRequests.entries.joinToString("\n") { (host, count) -> "$host: $count" }
            }
            Text(
                text = networkText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(start = 56.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            FilledTonalButton(
                onClick = { viewModel.sendTestNotification() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Notifications, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.send_test_notif))
            }
        }
    }
}
