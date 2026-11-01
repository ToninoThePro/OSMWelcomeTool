package com.antoninofaro.welcometool.ui.screens.changesets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.data.entity.ChangesetEntity
import com.antoninofaro.welcometool.data.model.ChangedElement
import com.antoninofaro.welcometool.data.model.ChangedElementGroup
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.ui.theme.WelcomeToolTheme
import java.util.Locale

enum class DiffFilter {
    ADDED,
    MODIFIED,
    DELETED
}

fun formatElementName(el: ChangedElement): String {
    val name = el.tags["name"]
    val primaryVal = el.tags.entries.firstOrNull {
        it.key != "created_by" && it.key != "source" && it.key != "name"
    }?.value
    val prefix = name
        ?: primaryVal?.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
        ?: el.type.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
    return "$prefix ${el.type.lowercase()}:${el.id}"
}

@Composable
fun DiffStatButton(
    label: String,
    count: Int,
    color: Color,
    contentColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isSelected) color else color.copy(alpha = 0.15f),
            contentColor = if (isSelected) contentColor else color,
            border = if (isSelected) {
                androidx.compose.foundation.BorderStroke(
                    2.dp,
                    color
                )
            } else {
                null
            },
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) color else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ElementGroupSection(
    title: String,
    elements: List<ChangedElement>,
    color: Color,
    onElementClick: (ChangedElement) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (elements.isEmpty()) {
            Text(
                text = "No elements recorded",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                elements.take(50).forEach { el ->
                    val displayName = formatElementName(el)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onElementClick(el) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (el.tags.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = el.tags.entries.joinToString(", ") {
                                            "${it.key}=${it.value}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "View on OSM",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                if (elements.size > 50) {
                    Text(
                        text = "...and ${elements.size - 50} more",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ChangesetDetailScreenPreview() {
    WelcomeToolTheme {
        val sampleEntity = ChangesetEntity(
            id = 12345678L,
            bbox = "10.0,45.0,11.0,46.0",
            createdAt = "2023-10-25T12:34:56Z",
            closedAt = "2023-10-25T12:40:00Z",
            open = false,
            user = "MappingNewbie99",
            uid = 987654L,
            minLat = 45.1,
            minLon = 10.1,
            maxLat = 45.2,
            maxLon = 10.2,
            numChanges = 15,
            commentsCount = 1,
            tagsJson = "{\"comment\":\"Added new residential road and buildings\",\"created_by\":\"JOSM/1.6.1\"}",
            osmchaScore = 0,
            osmchaIsSuspect = false,
            osmchaHarmful = false,
            createCount = 10,
            modifyCount = 3,
            deleteCount = 2,
            isOsmchaChecked = true,
            osmchaCheckUser = "ReviewerName"
        )
        val sampleUiModel = ChangesetUiModel(
            entity = sampleEntity,
            reasons = listOf("New mapper", "First changeset"),
            isOnline = true
        )
        val sampleElements = ChangedElementGroup(
            creates = listOf(
                ChangedElement(
                    "way",
                    101L,
                    "create",
                    mapOf(
                        "highway" +
                            "" to "residential",
                        "name" to "Via Roma"
                    )
                ),
                ChangedElement("node", 102L, "create", mapOf("amenity" to "bench"))
            ),
            modifies = listOf(
                ChangedElement("node", 103L, "modify", mapOf("natural" to "tree"))
            ),
            deletes = emptyList()
        )
        ChangesetDetailScreen(
            uiModel = sampleUiModel,
            elements = sampleElements,
            isElementsLoading = false,
            onNavigateUp = {},
            onUserClick = {},
            onExpandElements = {}
        )
    }
}
