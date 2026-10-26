package com.antoninofaro.welcometool.ui.screens.userdetail

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbsUpDown
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.domain.UserAnalysis
import com.antoninofaro.welcometool.ui.screens.userlist.OsmchaState
import com.antoninofaro.welcometool.ui.components.ChangesetCard
import com.antoninofaro.welcometool.ui.components.ProfileAvatar
import com.antoninofaro.welcometool.utils.formatRelativeTime
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserDetailScreen(
    user: OsmUser,
    analysis: UserAnalysis,
    osmchaState: OsmchaState,
    osmchaLikes: Int,
    osmchaDislikes: Int,
    osmchaLastChecked: Long,
    lastUpdated: Long = 0L,
    isOnline: Boolean = true,
    recentChangesets: List<ChangesetUiModel> = emptyList(),
    onOsmchaRefresh: () -> Unit,
    onNavigateUp: () -> Unit,
    onToggleWelcome: () -> Unit,
    onChangesetClick: (ChangesetUiModel) -> Unit = {},
    onViewMoreChangesets: () -> Unit = {},
    onLoadMoreChangesets: () -> Unit = {}
) {
    val scrollState = rememberScrollState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.user_detail_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_desc)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header: Avatar, Name, Chips, Bio Markdown, Warning banners
            UserProfileHeaderCard(
                user = user,
                analysis = analysis,
                isOnline = isOnline
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Action Button Row
            UserActionsRow(
                user = user,
                analysis = analysis,
                onToggleWelcome = onToggleWelcome
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Details List Card
            UserDetailsCard(
                user = user,
                analysis = analysis,
                osmchaState = osmchaState,
                osmchaLikes = osmchaLikes,
                osmchaDislikes = osmchaDislikes,
                osmchaLastChecked = osmchaLastChecked,
                lastUpdated = lastUpdated,
                onOsmchaRefresh = onOsmchaRefresh
            )

            Spacer(modifier = Modifier.height(32.dp))

            // External Tools and Recent Changesets
            UserRecentChangesetsSection(
                user = user,
                recentChangesets = recentChangesets,
                onChangesetClick = onChangesetClick,
                onViewMoreChangesets = onViewMoreChangesets
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
