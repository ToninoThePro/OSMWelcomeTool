package com.antoninofaro.welcometool.ui.screens.userdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.ui.components.ChangesetCard

@Composable
internal fun UserRecentChangesetsSection(
    user: OsmUser,
    recentChangesets: List<ChangesetUiModel>,
    onChangesetClick: (ChangesetUiModel) -> Unit,
    onViewMoreChangesets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current

    Column(modifier = modifier) {
        // External Tools
        Text(
            text = stringResource(R.string.external_tools_section).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.2.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExternalLinkButton(
                text = stringResource(R.string.hdyc_stats),
                icon = Icons.Default.Info,
                onClick = {
                    uriHandler.openUri("https://hdyc.neis-one.org/?${user.displayName}")
                }
            )

            ExternalLinkButton(
                text = stringResource(R.string.osmcha_history),
                icon = Icons.Default.AccountCircle,
                onClick = {
                    val osmchaUrl =
                        "https://osmcha.org/?filters={\"users\":[\"${user.displayName}\"]}"
                    uriHandler.openUri(osmchaUrl)
                }
            )

            ExternalLinkButton(
                text = stringResource(R.string.osm_profile),
                icon = Icons.Default.Person,
                onClick = {
                    uriHandler.openUri(
                        "https://www.openstreetmap.org/user/${user.displayName}"
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Recent Changesets
        Text(
            text = stringResource(R.string.recent_changesets_section).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            color = MaterialTheme.colorScheme.primary,
            letterSpacing = 1.2.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                recentChangesets.forEach { changeset ->
                    ChangesetCard(
                        uiModel = changeset,
                        onClick = { onChangesetClick(changeset) }
                    )
                }

                Button(
                    onClick = onViewMoreChangesets,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Text(stringResource(R.string.view_more_changesets))
                }
            }
        }
    }
}
