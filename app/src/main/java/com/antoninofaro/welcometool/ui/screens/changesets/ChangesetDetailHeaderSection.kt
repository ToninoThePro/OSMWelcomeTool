package com.antoninofaro.welcometool.ui.screens.changesets

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.ui.components.BBoxMiniMap
import com.antoninofaro.welcometool.utils.formatRelativeTime
import com.antoninofaro.welcometool.utils.parseIsoToMillis
import androidx.compose.ui.tooling.preview.Preview
import com.antoninofaro.welcometool.ui.theme.WelcomeToolTheme
import com.antoninofaro.welcometool.data.entity.ChangesetEntity

@Composable
internal fun ChangesetHeaderCard(
    uiModel: ChangesetUiModel,
    onUserClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val entity = uiModel.entity
    val uriHandler = LocalUriHandler.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            val comment = entity.tagsJson?.let {
                val match = "\"comment\":\"(.*?)\"".toRegex().find(it)
                match?.groups?.get(1)?.value
            } ?: "No comment"

            val editor = entity.tagsJson?.let {
                val match = "\"created_by\":\"(.*?)\"".toRegex().find(it)
                match?.groups?.get(1)?.value
            }

            Text(
                text = comment,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (editor != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Editor: $editor",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            val timestamp = parseIsoToMillis(entity.createdAt)
            Text(
                text = "#${entity.id} • ${
                    formatRelativeTime(
                        timestamp,
                        "now",
                        "%d min ago",
                        "%d hours ago"
                    )
                }",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUserClick(entity.uid) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "By ${entity.user}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (entity.commentsCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Comment,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${entity.commentsCount} ${if (entity.commentsCount == 1) "commento nella discussione OSM" else "commenti nella discussione OSM"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    uriHandler.openUri("https://www.openstreetmap.org/changeset/${entity.id}")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "VEDI SU OSM",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
internal fun ChangesetMapAreaCard(
    uiModel: ChangesetUiModel,
    modifier: Modifier = Modifier
) {
    val entity = uiModel.entity
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Map Area",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            BBoxMiniMap(
                minLon = entity.minLon,
                minLat = entity.minLat,
                maxLon = entity.maxLon,
                maxLat = entity.maxLat
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "BBox: ${entity.minLon}, ${entity.minLat}, ${entity.maxLon}, ${entity.maxLat}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Preview(name = "ChangesetHeaderCard Preview", showBackground = true)
@Composable
fun ChangesetHeaderCardPreview() {
    WelcomeToolTheme {
        ChangesetHeaderCard(
            uiModel = ChangesetUiModel(
                entity = ChangesetEntity(
                    id = 123456,
                    uid = 111,
                    user = "Mapper",
                    createdAt = "2023-01-01T12:00:00Z",
                    closedAt = "2023-01-01T12:05:00Z",
                    open = false,
                    numChanges = 15,
                    commentsCount = 0,
                    minLon = 12.0,
                    minLat = 41.0,
                    maxLon = 12.1,
                    maxLat = 41.1,
                    tagsJson = "{\"comment\":\"Added some buildings\",\"created_by\":\"iD 2.22.0\"}",
                    bbox = "12.0,41.0,12.1,41.1"
                ),
                reasons = listOf("Suspicious edits"),
                isOnline = true
            ),
            onUserClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

