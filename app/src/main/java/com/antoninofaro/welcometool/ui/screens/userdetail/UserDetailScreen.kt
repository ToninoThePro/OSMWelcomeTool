package com.antoninofaro.welcometool.ui.screens.userdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.domain.UserAnalysis
import com.antoninofaro.welcometool.ui.screens.userlist.OsmchaState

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
