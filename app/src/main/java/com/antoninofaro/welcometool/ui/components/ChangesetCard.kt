package com.antoninofaro.welcometool.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.data.entity.ChangesetEntity
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.ui.theme.WelcomeToolTheme
import com.antoninofaro.welcometool.utils.formatRelativeTime

fun isSuspectReason(reason: String): Boolean {
    val r = reason.lowercase()
    if (r == "new mapper" || r.contains("user block")) return false
    if (r.contains("severity: low") || r.contains("intentional") || r == "resolved") return false
    return r.contains("critical") ||
        r.contains("suspect") ||
        r.contains("harmful") ||
        r.contains("unresolved") ||
        r.contains("vandal") ||
        r.contains("illegal") ||
        r.contains("mass modification") ||
        r.contains("dwg")
}

/**
 * Compact Changeset Card:
 * Line 1: #id • User name                                time
 * Line 2: Comment (left)                                  +X ~Y -Z (right)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChangesetCard(uiModel: ChangesetUiModel, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val entity = uiModel.entity
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            // Line 1: #12345678 • User                       time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "#${entity.id}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = " • ",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = entity.user,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val timestamp =
                    com.antoninofaro.welcometool.utils.parseIsoToMillis(entity.createdAt)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (entity.open) {
                        PulsingLiveDot()
                    }
                    Text(
                        text = formatRelativeTime(
                            timestamp,
                            "now",
                            "%d min ago",
                            "%d h ago"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Line 2: Comment on left (weighted), Badges on right
            val comment = entity.tagsJson?.let {
                val match = "\"comment\":\"(.*?)\"".toRegex().find(it)
                match?.groups?.get(1)?.value
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (!comment.isNullOrBlank()) comment else "No comment",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!comment.isNullOrBlank()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val createCount = maxOf(entity.createCount, 0)
                    val modifyCount = maxOf(entity.modifyCount, 0)
                    val deleteCount = maxOf(entity.deleteCount, 0)
                    val hasDiffs = createCount > 0 || modifyCount > 0 || deleteCount > 0

                    if (hasDiffs) {
                        if (createCount > 0) {
                            DiffBadge(
                                text = "+$createCount",
                                color = Color(0xFF436900),
                                contentColor = Color.White
                            )
                        }
                        if (modifyCount > 0) {
                            DiffBadge(
                                text = "~$modifyCount",
                                color = Color(0xFF8A6500),
                                contentColor = Color.White
                            )
                        }
                        if (deleteCount > 0) {
                            DiffBadge(
                                text = "-$deleteCount",
                                color = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        }
                    } else {
                        val totalChanges = if (entity.numChanges > 0) {
                            entity.numChanges
                        } else {
                            createCount + modifyCount + deleteCount
                        }
                        val countText =
                            if (totalChanges > 0) "$totalChanges changes" else "0 changes"
                        DiffBadge(
                            text = countText,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    if (entity.commentsCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Comment,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${entity.commentsCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    val isReviewedGood = entity.osmchaHarmful == false
                    val isSuspect = !isReviewedGood &&
                        (
                            entity.osmchaHarmful == true ||
                                uiModel.reasons.any { isSuspectReason(it) }
                            )

                    if (isSuspect) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Sospetto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    } else if (entity.osmchaCheckUser != null) {
                        val isBad = entity.osmchaHarmful == true
                        val isGood = entity.osmchaHarmful == false
                        Surface(
                            color = when {
                                isBad -> MaterialTheme.colorScheme.errorContainer
                                isGood -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = when {
                                isBad -> MaterialTheme.colorScheme.onErrorContainer
                                isGood -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = when {
                                    isBad -> "👎 Harmful"
                                    isGood -> "👍 Good"
                                    else -> "Reviewed"
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PulsingLiveDot(modifier: Modifier = Modifier, color: Color = Color(0xFF00B0FF)) {
    val infiniteTransition = rememberInfiniteTransition(label = "LiveAuraTransition")

    val auraScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "AuraScale"
    )

    val auraAlpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "AuraAlpha"
    )

    Box(
        modifier = modifier.size(16.dp),
        contentAlignment = Alignment.Center
    ) {
        // Expanding aura
        Box(
            modifier = Modifier
                .size(7.dp)
                .graphicsLayer {
                    scaleX = auraScale
                    scaleY = auraScale
                    alpha = auraAlpha
                }
                .background(
                    color = color,
                    shape = CircleShape
                )
        )

        // Solid central dot
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(
                    color = color,
                    shape = CircleShape
                )
        )
    }
}

@Composable
fun DiffBadge(text: String, color: Color, contentColor: Color) {
    Surface(
        color = color,
        contentColor = contentColor,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun sampleEntity(
    id: Long = 12345678L,
    user: String = "Mapper01",
    open: Boolean = false,
    comment: String? = "Added new road and buildings",
    createCount: Int = 5,
    modifyCount: Int = 2,
    deleteCount: Int = 1,
    numChanges: Int = 8,
    osmchaIsSuspect: Boolean = false,
    osmchaHarmful: Boolean? = null,
    osmchaCheckUser: String? = null
) = ChangesetEntity(
    id = id,
    bbox = "10.0,45.0,11.0,46.0",
    createdAt = "2023-10-25T12:34:56Z",
    closedAt = if (open) null else "2023-10-25T12:40:00Z",
    open = open,
    user = user,
    uid = 987654L,
    minLat = 45.1,
    minLon = 10.1,
    maxLat = 45.2,
    maxLon = 10.2,
    numChanges = numChanges,
    commentsCount = 1,
    tagsJson = comment?.let { "{\"comment\":\"$it\",\"created_by\":\"JOSM/1.6.1\"}" },
    osmchaScore = 0,
    osmchaIsSuspect = osmchaIsSuspect,
    osmchaHarmful = osmchaHarmful,
    createCount = createCount,
    modifyCount = modifyCount,
    deleteCount = deleteCount,
    isOsmchaChecked = osmchaCheckUser != null,
    osmchaCheckUser = osmchaCheckUser
)

@Preview(showBackground = true, name = "1. Live / Open Changeset")
@Composable
fun ChangesetCardOpenPreview() {
    WelcomeToolTheme {
        ChangesetCard(
            uiModel = ChangesetUiModel(
                entity = sampleEntity(open = true),
                reasons = emptyList(),
                isOnline = true
            ),
            onClick = {},
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Preview(showBackground = true, name = "2. Normal Closed Changeset")
@Composable
fun ChangesetCardClosedPreview() {
    WelcomeToolTheme {
        ChangesetCard(
            uiModel = ChangesetUiModel(
                entity = sampleEntity(open = false),
                reasons = emptyList(),
                isOnline = true
            ),
            onClick = {},
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Preview(showBackground = true, name = "3. Suspect Changeset")
@Composable
fun ChangesetCardSuspectPreview() {
    WelcomeToolTheme {
        ChangesetCard(
            uiModel = ChangesetUiModel(
                entity = sampleEntity(open = false),
                reasons = listOf("Mass modification", "Vandalism suspect"),
                isOnline = true
            ),
            onClick = {},
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Preview(showBackground = true, name = "4. Reviewed (Good / Harmful)")
@Composable
fun ChangesetCardReviewedPreview() {
    WelcomeToolTheme {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChangesetCard(
                uiModel = ChangesetUiModel(
                    entity = sampleEntity(
                        open = false,
                        user = "GoodMapper",
                        osmchaHarmful = false,
                        osmchaCheckUser = "validator"
                    ),
                    reasons = emptyList(),
                    isOnline = true
                ),
                onClick = {}
            )
            ChangesetCard(
                uiModel = ChangesetUiModel(
                    entity = sampleEntity(
                        open = false,
                        user = "BadMapper",
                        osmchaHarmful = true,
                        osmchaCheckUser = "validator"
                    ),
                    reasons = emptyList(),
                    isOnline = true
                ),
                onClick = {}
            )
        }
    }
}

@Preview(showBackground = true, name = "5. No Comment & Total Changes Only")
@Composable
fun ChangesetCardNoCommentPreview() {
    WelcomeToolTheme {
        ChangesetCard(
            uiModel = ChangesetUiModel(
                entity = sampleEntity(
                    open = false,
                    comment = null,
                    createCount = 0,
                    modifyCount = 0,
                    deleteCount = 0,
                    numChanges = 42
                ),
                reasons = emptyList(),
                isOnline = true
            ),
            onClick = {},
            modifier = Modifier.padding(8.dp)
        )
    }
}

@Preview(showBackground = true, name = "6. All Cases Showcase")
@Composable
fun ChangesetCardAllCasesPreview() {
    WelcomeToolTheme {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChangesetCard(
                uiModel = ChangesetUiModel(
                    entity = sampleEntity(open = true, user = "LiveMapper"),
                    reasons = emptyList(),
                    isOnline = true
                ),
                onClick = {}
            )
            ChangesetCard(
                uiModel = ChangesetUiModel(
                    entity = sampleEntity(open = false, user = "RegularUser"),
                    reasons = emptyList(),
                    isOnline = true
                ),
                onClick = {}
            )
            ChangesetCard(
                uiModel = ChangesetUiModel(
                    entity = sampleEntity(open = false, user = "SuspectUser"),
                    reasons = listOf("Mass modification"),
                    isOnline = true
                ),
                onClick = {}
            )
            ChangesetCard(
                uiModel = ChangesetUiModel(
                    entity = sampleEntity(
                        open = false,
                        user = "GoodUser",
                        osmchaHarmful = false,
                        osmchaCheckUser = "validator"
                    ),
                    reasons = emptyList(),
                    isOnline = true
                ),
                onClick = {}
            )
        }
    }
}
