package com.antoninofaro.welcometool.ui.screens.userlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import com.antoninofaro.welcometool.ui.components.ProfileAvatar
import com.antoninofaro.welcometool.ui.theme.WelcomeToolTheme
import com.antoninofaro.welcometool.utils.formatRelativeTime
import androidx.compose.ui.tooling.preview.Preview
import com.antoninofaro.welcometool.data.model.CountWrapper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UserListItem(
    user: OsmUser,
    analysis: UserAnalysis,
    osmchaLastChecked: Long,
    onClick: (OsmUser, UserAnalysis) -> Unit
) {
    val datePattern = stringResource(R.string.date_format_pattern)
    Card(
        onClick = { onClick(user, analysis) },
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar with profile image or placeholder
            ProfileAvatar(
                displayName = user.displayName,
                imageUrl = user.img?.href,
                modifier = Modifier.size(56.dp),
                contentDescription = stringResource(R.string.profile_photo_desc, user.displayName),
                size = 56
            )

            Spacer(modifier = Modifier.width(20.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.edits_label, user.changesets?.count ?: 0),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (osmchaLastChecked > 0L) {
                    Text(
                        text = stringResource(
                            R.string.osmcha_summary,
                            analysis.osmchaLikes,
                            analysis.osmchaDislikes,
                            formatRelativeTime(
                                osmchaLastChecked,
                                stringResource(R.string.time_now),
                                stringResource(R.string.time_minutes_ago),
                                stringResource(R.string.time_hours_ago),
                                datePattern
                            )
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val (statusRes, statusColor, statusOnColor) = when {
                        analysis.isPowerUser -> Triple(
                            R.string.status_power_user,
                            MaterialTheme.colorScheme.tertiaryContainer,
                            MaterialTheme.colorScheme.onTertiaryContainer
                        )

                        analysis.isNewcomer -> Triple(
                            R.string.status_newcomer,
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.onPrimaryContainer
                        )

                        analysis.isReturning -> Triple(
                            R.string.status_returning,
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer
                        )

                        else -> Triple(
                            R.string.status_regular,
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                stringResource(statusRes),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = statusColor,
                            labelColor = statusOnColor,
                            disabledContainerColor = statusColor,
                            disabledLabelColor = statusOnColor
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = true,
                            borderColor = Color.Transparent
                        )
                    )

                    if (analysis.isWelcomed) {
                        AssistChip(
                            onClick = {},
                            label = {
                                Text(
                                    stringResource(R.string.welcomed_chip),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                leadingIconContentColor = MaterialTheme.colorScheme.primary,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }
            }

            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = stringResource(R.string.view_details_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@Preview(name = "Newcomer User", showBackground = true)
@Composable
fun UserListItemPreview_Newcomer() {
    WelcomeToolTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            UserListItem(
                user = OsmUser(
                    id = 1,
                    displayName = "NewMapper",
                    accountCreated = "2024-01-01T00:00:00Z",
                    description = null,
                    img = null,
                    roles = emptyList(),
                    changesets = CountWrapper(count = 5),
                    traces = null,
                    blocks = null,
                ),
                analysis = UserAnalysis(
                    isNewcomer = true,
                    isPowerUser = false,
                    isReturning = false,
                    isWelcomed = false,
                    isRegular = false,
                    osmchaLikes = 0,
                    osmchaDislikes = 0,
                    totalEdits = 5,
                    firstChangesetDate = null,
                    lastActiveDate = null,
                    blocksReceived = 0,
                    accountAge = 30
                ),
                osmchaLastChecked = 0L,
                onClick = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Returning User", showBackground = true)
@Composable
fun UserListItemPreview_Returning() {
    WelcomeToolTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            UserListItem(
                user = OsmUser(
                    id = 2,
                    displayName = "OldMapper",
                    accountCreated = "2020-01-01T00:00:00Z",
                    description = null,
                    img = null,
                    roles = emptyList(),
                    changesets = CountWrapper(count = 250),
                    traces = null,
                    blocks = null,
                ),
                analysis = UserAnalysis(
                    isNewcomer = false,
                    isPowerUser = false,
                    isReturning = true,
                    isWelcomed = true,
                    isRegular = false,
                    osmchaLikes = 2,
                    osmchaDislikes = 0,
                    totalEdits = 250,
                    firstChangesetDate = null,
                    lastActiveDate = null,
                    blocksReceived = 0,
                    accountAge = 1500
                ),
                osmchaLastChecked = System.currentTimeMillis() - 1000 * 60 * 5, // 5 mins ago
                onClick = { _, _ -> }
            )
        }
    }
}

@Preview(name = "Power User", showBackground = true)
@Composable
fun UserListItemPreview_PowerUser() {
    WelcomeToolTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            UserListItem(
                user = OsmUser(
                    id = 3,
                    displayName = "SuperMapper",
                    accountCreated = "2015-01-01T00:00:00Z",
                    description = null,
                    img = null,
                    roles = emptyList(),
                    changesets = CountWrapper(count = 5000),
                    traces = null,
                    blocks = null,
                ),
                analysis = UserAnalysis(
                    isNewcomer = false,
                    isPowerUser = true,
                    isReturning = false,
                    isWelcomed = false,
                    isRegular = false,
                    osmchaLikes = 10,
                    osmchaDislikes = 1,
                    totalEdits = 5000,
                    firstChangesetDate = null,
                    lastActiveDate = null,
                    blocksReceived = 0,
                    accountAge = 3500
                ),
                osmchaLastChecked = System.currentTimeMillis() - 1000 * 60 * 60 * 2, // 2 hours ago
                onClick = { _, _ -> }
            )
        }
    }
}

