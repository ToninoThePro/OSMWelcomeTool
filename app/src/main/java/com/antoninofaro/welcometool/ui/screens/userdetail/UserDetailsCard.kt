package com.antoninofaro.welcometool.ui.screens.userdetail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbsUpDown
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.domain.UserAnalysis
import com.antoninofaro.welcometool.ui.screens.userlist.OsmchaState
import com.antoninofaro.welcometool.utils.formatRelativeTime
import androidx.compose.ui.tooling.preview.Preview
import com.antoninofaro.welcometool.ui.theme.WelcomeToolTheme
import com.antoninofaro.welcometool.data.model.CountWrapper

@Composable
internal fun UserDetailsCard(
    user: OsmUser,
    analysis: UserAnalysis,
    osmchaState: OsmchaState,
    osmchaLikes: Int,
    osmchaDislikes: Int,
    osmchaLastChecked: Long,
    lastUpdated: Long,
    onOsmchaRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val datePattern = stringResource(R.string.date_format_pattern)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column {
            ListItem(
                headlineContent = {
                    Text(
                        stringResource(R.string.registration_date),
                        fontWeight = FontWeight.Medium
                    )
                },
                supportingContent = { Text(user.accountCreated.take(10)) },
                leadingContent = {
                    Icon(
                        Icons.Default.DateRange,
                        contentDescription = stringResource(R.string.registration_date),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            HorizontalDivider(
                Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            ListItem(
                headlineContent = {
                    Text(
                        stringResource(R.string.total_edits),
                        fontWeight = FontWeight.Medium
                    )
                },
                supportingContent = { Text(analysis.totalEdits.toString()) },
                leadingContent = {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = stringResource(R.string.edits_icon_desc),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            HorizontalDivider(
                Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            when (osmchaState) {
                OsmchaState.NoToken -> ListItem(
                    headlineContent = { Text("OSMCHA", fontWeight = FontWeight.Medium) },
                    supportingContent = { Text(stringResource(R.string.osmcha_no_token)) },
                    leadingContent = {
                        Icon(
                            Icons.Default.ThumbsUpDown,
                            null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )

                OsmchaState.Loading -> {
                    val isRefresh = osmchaLikes > 0 || osmchaDislikes > 0
                    ListItem(
                        headlineContent = {
                            Text(
                                "OSMCHA",
                                fontWeight = FontWeight.Medium
                            )
                        },
                        supportingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                if (isRefresh) {
                                    Text(
                                        stringResource(
                                            R.string.osmcha_updating,
                                            osmchaLikes,
                                            osmchaDislikes
                                        )
                                    )
                                } else {
                                    Text(stringResource(R.string.osmcha_searching))
                                }
                            }
                        },
                        leadingContent = {
                            Icon(
                                Icons.Default.ThumbsUpDown,
                                null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }

                OsmchaState.Loaded -> ListItem(
                    headlineContent = { Text("OSMCHA", fontWeight = FontWeight.Medium) },
                    supportingContent = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(
                                        "$osmchaLikes",
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = { Text("👍") },
                                shape = RoundedCornerShape(12.dp),
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor =
                                        MaterialTheme.colorScheme.primaryContainer,
                                    labelColor =
                                        MaterialTheme.colorScheme.onPrimaryContainer,
                                    disabledContainerColor =
                                        MaterialTheme.colorScheme.primaryContainer,
                                    disabledLabelColor =
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                border = AssistChipDefaults.assistChipBorder(
                                    enabled = true,
                                    borderColor = Color.Transparent
                                )
                            )
                            AssistChip(
                                onClick = {},
                                label = {
                                    Text(
                                        "$osmchaDislikes",
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = { Text("👎") },
                                shape = RoundedCornerShape(12.dp),
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor =
                                        MaterialTheme.colorScheme.errorContainer,
                                    labelColor =
                                        MaterialTheme.colorScheme.onErrorContainer,
                                    disabledContainerColor =
                                        MaterialTheme.colorScheme.errorContainer,
                                    disabledLabelColor =
                                        MaterialTheme.colorScheme.onErrorContainer
                                ),
                                border = AssistChipDefaults.assistChipBorder(
                                    enabled = true,
                                    borderColor = Color.Transparent
                                )
                            )
                        }
                    },
                    leadingContent = {
                        Icon(
                            Icons.Default.ThumbsUpDown,
                            null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    },
                    trailingContent = {
                        IconButton(onClick = onOsmchaRefresh) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.refresh_desc),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )

                OsmchaState.Error -> ListItem(
                    headlineContent = { Text("OSMCHA", fontWeight = FontWeight.Medium) },
                    supportingContent = { Text(stringResource(R.string.osmcha_error)) },
                    leadingContent = {
                        Icon(
                            Icons.Default.ThumbsUpDown,
                            null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    },
                    modifier = Modifier.clickable { onOsmchaRefresh() },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
            if (osmchaLastChecked > 0L) {
                HorizontalDivider(
                    Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.last_osmcha_check),
                            fontWeight = FontWeight.Medium
                        )
                    },
                    supportingContent = {
                        Text(
                            formatRelativeTime(
                                osmchaLastChecked,
                                stringResource(R.string.time_now),
                                stringResource(R.string.time_minutes_ago),
                                stringResource(R.string.time_hours_ago),
                                datePattern
                            )
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Default.ThumbsUpDown,
                            contentDescription = stringResource(R.string.last_osmcha_check),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
            HorizontalDivider(
                Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            ListItem(
                headlineContent = {
                    Text(
                        stringResource(R.string.last_activity),
                        fontWeight = FontWeight.Medium
                    )
                },
                supportingContent = {
                    Text(
                        analysis.lastActiveDate?.take(10)
                            ?: stringResource(R.string.not_available)
                    )
                },
                leadingContent = {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.last_activity),
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            if (lastUpdated > 0L) {
                HorizontalDivider(
                    Modifier.padding(horizontal = 20.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.last_data_sync),
                            fontWeight = FontWeight.Medium
                        )
                    },
                    supportingContent = {
                        Text(
                            formatRelativeTime(
                                lastUpdated,
                                stringResource(R.string.time_now),
                                stringResource(R.string.time_minutes_ago),
                                stringResource(R.string.time_hours_ago),
                                datePattern
                            )
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = stringResource(R.string.last_data_sync),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                )
            }
        }
    }
}

@Preview(name = "UserDetailsCard Preview", showBackground = true)
@Composable
fun UserDetailsCardPreview() {
    WelcomeToolTheme {
        UserDetailsCard(
            user = OsmUser(
                id = 1,
                displayName = "Mapper",
                accountCreated = "2024-01-01T00:00:00Z",
                description = "Hi there",
                img = null,
                roles = emptyList(),
                changesets = CountWrapper(count = 5),
                traces = null,
                blocks = null
            ),
            analysis = UserAnalysis(
                isNewcomer = true,
                isPowerUser = false,
                isReturning = false,
                isWelcomed = false,
                isRegular = false,
                osmchaLikes = 1,
                osmchaDislikes = 0,
                totalEdits = 5,
                firstChangesetDate = null,
                lastActiveDate = null,
                blocksReceived = 0,
                accountAge = 30
            ),
            osmchaState = OsmchaState.Loaded,
            osmchaLikes = 1,
            osmchaDislikes = 0,
            osmchaLastChecked = System.currentTimeMillis() - 1000 * 60,
            lastUpdated = System.currentTimeMillis() - 1000 * 30,
            onOsmchaRefresh = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
