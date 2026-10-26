package com.antoninofaro.welcometool.ui.screens.changesets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.entity.ChangesetEntity
import com.antoninofaro.welcometool.data.model.ChangedElement
import com.antoninofaro.welcometool.data.model.ChangedElementGroup
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.ui.components.BBoxMiniMap
import com.antoninofaro.welcometool.ui.components.PulsingLiveDot
import com.antoninofaro.welcometool.ui.components.fadingEdge
import com.antoninofaro.welcometool.ui.components.isSuspectReason
import com.antoninofaro.welcometool.ui.theme.WelcomeToolTheme
import com.antoninofaro.welcometool.utils.formatRelativeTime
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChangesetDetailScreen(
    uiModel: ChangesetUiModel,
    elements: ChangedElementGroup?,
    isElementsLoading: Boolean,
    onNavigateUp: () -> Unit,
    onUserClick: (Long) -> Unit,
    onExpandElements: () -> Unit,
    onOsmchaRefresh: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {}
) {
    val entity = uiModel.entity
    var activeFilter by remember { mutableStateOf<DiffFilter?>(null) }
    val uriHandler = LocalUriHandler.current

    val createCount = maxOf(entity.createCount, elements?.creates?.size ?: 0)
    val modifyCount = maxOf(entity.modifyCount, elements?.modifies?.size ?: 0)
    val deleteCount = maxOf(entity.deleteCount, elements?.deletes?.size ?: 0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("#${entity.id} Changeset") },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .fadingEdge()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                if (entity.open) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PulsingLiveDot(modifier = Modifier.size(10.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.changeset_open_banner),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // 1. Header Card
                ChangesetHeaderCard(
                    uiModel = uiModel,
                    onUserClick = onUserClick
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 2. Map Area Card
                ChangesetMapAreaCard(
                    uiModel = uiModel
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 3. OSMCha Analysis Card
                ChangesetOsmchaCard(
                    uiModel = uiModel,
                    onOsmchaRefresh = onOsmchaRefresh
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 4. Merged Diff Summary & Changed Elements
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            "Diff Summary & Elements",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            DiffStatButton(
                                label = "Added",
                                count = createCount,
                                color = Color(0xFF436900),
                                contentColor = Color.White,
                                isSelected = activeFilter == DiffFilter.ADDED,
                                onClick = {
                                    if (activeFilter == DiffFilter.ADDED) {
                                        activeFilter = null
                                    } else {
                                        activeFilter = DiffFilter.ADDED
                                        if (elements == null) onExpandElements()
                                    }
                                }
                            )
                            DiffStatButton(
                                label = "Modified",
                                count = modifyCount,
                                color = Color(0xFF8A6500),
                                contentColor = Color.White,
                                isSelected = activeFilter == DiffFilter.MODIFIED,
                                onClick = {
                                    if (activeFilter == DiffFilter.MODIFIED) {
                                        activeFilter = null
                                    } else {
                                        activeFilter = DiffFilter.MODIFIED
                                        if (elements == null) onExpandElements()
                                    }
                                }
                            )
                            DiffStatButton(
                                label = "Deleted",
                                count = deleteCount,
                                color = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                                isSelected = activeFilter == DiffFilter.DELETED,
                                onClick = {
                                    if (activeFilter == DiffFilter.DELETED) {
                                        activeFilter = null
                                    } else {
                                        activeFilter = DiffFilter.DELETED
                                        if (elements == null) onExpandElements()
                                    }
                                }
                            )
                        }

                        AnimatedVisibility(
                            visible = activeFilter != null,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                if (isElementsLoading) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator()
                                    }
                                } else if (elements != null) {
                                    when (activeFilter) {
                                        DiffFilter.ADDED -> ElementGroupSection(
                                            title = "Added Elements ($createCount)",
                                            elements = elements.creates,
                                            color = Color(0xFF436900),
                                            onElementClick = { el ->
                                                uriHandler.openUri(
                                                    "https://www.openstreetmap.org/${el.type.lowercase()}/${el.id}"
                                                )
                                            }
                                        )

                                        DiffFilter.MODIFIED -> ElementGroupSection(
                                            title = "Modified Elements ($modifyCount)",
                                            elements = elements.modifies,
                                            color = Color(0xFF8A6500),
                                            onElementClick = { el ->
                                                uriHandler.openUri(
                                                    "https://www.openstreetmap.org/${el.type.lowercase()}/${el.id}"
                                                )
                                            }
                                        )

                                        DiffFilter.DELETED -> ElementGroupSection(
                                            title = "Deleted Elements ($deleteCount)",
                                            elements = elements.deletes,
                                            color = MaterialTheme.colorScheme.error,
                                            onElementClick = { el ->
                                                uriHandler.openUri(
                                                    "https://www.openstreetmap.org/${el.type.lowercase()}/${el.id}"
                                                )
                                            }
                                        )

                                        null -> {}
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
