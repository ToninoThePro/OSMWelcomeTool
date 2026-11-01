package com.antoninofaro.welcometool.ui.screens.userdetail

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.domain.UserAnalysis
import com.antoninofaro.welcometool.ui.components.ProfileAvatar
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography

@Composable
internal fun UserProfileHeaderCard(
    user: OsmUser,
    analysis: UserAnalysis,
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    var isBioExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        ProfileAvatar(
            displayName = user.displayName,
            imageUrl = user.img?.href,
            modifier = Modifier.size(120.dp),
            contentDescription = stringResource(R.string.profile_photo_desc, user.displayName),
            size = 120
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = user.displayName,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = {},
                label = { Text(stringResource(R.string.user_id_chip, user.id)) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = AssistChipDefaults.assistChipColors(
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    leadingIconContentColor = MaterialTheme.colorScheme.primary
                )
            )

            val (statusRes, statusColor, statusOnColor) = when {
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

                analysis.isPowerUser -> Triple(
                    R.string.status_power_user,
                    MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer
                )

                else -> Triple(
                    R.string.status_regular,
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AssistChip(
                onClick = {},
                label = { Text(stringResource(statusRes), fontWeight = FontWeight.Bold) },
                shape = RoundedCornerShape(12.dp),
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
        }

        if (!user.description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(20.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (!isBioExpanded) Modifier.height(50.dp) else Modifier
                            )
                            .animateContentSize()
                    ) {
                        Markdown(
                            content = user.description,
                            modifier = Modifier.fillMaxWidth(),
                            colors = markdownColor(
                                text = MaterialTheme.colorScheme.onSurface
                            ),
                            typography = markdownTypography(
                                h1 = MaterialTheme.typography.headlineLarge,
                                h2 = MaterialTheme.typography.headlineMedium,
                                h3 = MaterialTheme.typography.titleLarge,
                                h4 = MaterialTheme.typography.titleMedium,
                                h5 = MaterialTheme.typography.titleSmall,
                                h6 = MaterialTheme.typography.labelLarge
                            )
                        )
                    }

                    TextButton(
                        onClick = { isBioExpanded = !isBioExpanded },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(
                            if (isBioExpanded) {
                                stringResource(R.string.show_less)
                            } else {
                                stringResource(R.string.show_more)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Blocks warning banner
        if (analysis.blocksReceived > 0) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            R.string.user_blocks_received,
                            analysis.blocksReceived
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        // Offline banner
        if (!isOnline) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.offline_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }
    }
}

@Composable
internal fun UserActionsRow(
    user: OsmUser,
    analysis: UserAnalysis,
    onToggleWelcome: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val btnColor = if (analysis.isWelcomed) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
    ) {
        Button(
            onClick = onToggleWelcome,
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                bottomStart = 16.dp,
                topEnd = if (analysis.isWelcomed) 16.dp else 0.dp,
                bottomEnd = if (analysis.isWelcomed) 16.dp else 0.dp
            ),
            colors = ButtonDefaults.buttonColors(containerColor = btnColor)
        ) {
            Icon(
                imageVector = if (analysis.isWelcomed) {
                    Icons.Default.Check
                } else {
                    Icons.AutoMirrored.Filled.Send
                },
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (analysis.isWelcomed) {
                    stringResource(R.string.already_welcomed_btn)
                } else {
                    stringResource(R.string.mark_welcomed_btn)
                },
                fontWeight = FontWeight.Bold
            )
        }
        if (!analysis.isWelcomed) {
            Box {
                Button(
                    onClick = { expanded = true },
                    modifier = Modifier
                        .height(56.dp)
                        .width(48.dp),
                    shape = RoundedCornerShape(
                        topStart = 0.dp,
                        bottomStart = 0.dp,
                        topEnd = 16.dp,
                        bottomEnd = 16.dp
                    ),
                    colors = ButtonDefaults.buttonColors(containerColor = btnColor),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.options_desc)
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.send_and_welcome)) },
                        onClick = {
                            expanded = false
                            uriHandler.openUri(
                                "https://www.openstreetmap.org/message/new/${user.displayName}"
                            )
                            onToggleWelcome()
                        },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Send, null) }
                    )
                }
            }
        }
    }
}
