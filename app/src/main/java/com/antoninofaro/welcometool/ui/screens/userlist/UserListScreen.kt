package com.antoninofaro.welcometool.ui.screens.userlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.data.model.OsmUser
import com.antoninofaro.welcometool.domain.UserAnalysis
import com.antoninofaro.welcometool.ui.components.ProfileAvatar
import com.antoninofaro.welcometool.ui.components.VerticalScrollbar
import com.antoninofaro.welcometool.ui.components.fadingEdge
import com.antoninofaro.welcometool.utils.formatRelativeTime
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserListScreen(
    viewModel: MainViewModel,
    onUserClick: (OsmUser, UserAnalysis) -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isSearchVisible by rememberSaveable { mutableStateOf(false) }

    var showWelcomedDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showAdvancedDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }

    var shouldScrollToTopOnRefresh by remember { mutableStateOf(false) }

    LaunchedEffect(
        uiState.searchTerm,
        uiState.minChanges,
        uiState.filterIsNewcomer,
        uiState.filterIsReturning,
        uiState.filterIsPowerUser,
        uiState.selectedBBox
    ) {
        shouldScrollToTopOnRefresh = true
        listState.scrollToItem(0)
    }

    LaunchedEffect(uiState.isRefreshing) {
        if (!uiState.isRefreshing && shouldScrollToTopOnRefresh) {
            if (uiState.users.isNotEmpty()) {
                listState.scrollToItem(0)
            }
            shouldScrollToTopOnRefresh = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.app_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = {
                        isSearchVisible = !isSearchVisible
                        if (!isSearchVisible && uiState.searchTerm.isNotEmpty()) {
                            viewModel.updateSearchTerm("")
                        }
                    }) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = stringResource(R.string.search_icon_desc)
                        )
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = showScrollToTop,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                FloatingActionButton(
                    onClick = {
                        coroutineScope.launch {
                            listState.animateScrollToItem(0)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.scroll_to_top_desc)
                    )
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Search & Filters
            UserListSearchBarAndFilters(
                uiState = uiState,
                isSearchVisible = isSearchVisible,
                onSearchTermChange = viewModel::updateSearchTerm,
                onSearchOnline = viewModel::searchOsmUserOnline,
                onOpenWelcomedDialog = { showWelcomedDialog = true },
                onOpenCategoryDialog = { showCategoryDialog = true },
                onOpenAdvancedDialog = { showAdvancedDialog = true }
            )

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::onPullToRefresh,
                modifier = Modifier
                    .fillMaxSize()
                    .fadingEdge()
            ) {
                if (uiState.isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    val isSearchingByName = uiState.searchTerm.trim().isNotBlank()
                    val isEmpty = uiState.users.isEmpty() && !uiState.isLoading && !uiState.isRefreshing

                    when {
                        uiState.errorMessage != null || isEmpty -> {
                            UserListEmptyOrErrorState(
                                uiState = uiState,
                                onSearchOnline = viewModel::searchOsmUserOnline,
                                onFetchNextWindow = viewModel::fetchNextWindowFromNetwork
                            )
                        }

                        else -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(
                                        count = uiState.users.size,
                                        key = { index -> uiState.users[index].user.id }
                                    ) { index ->
                                        val userModel = uiState.users[index]
                                        UserListItem(
                                            user = userModel.user,
                                            analysis = userModel.analysis,
                                            osmchaLastChecked = userModel.osmchaLastChecked,
                                            onClick = onUserClick
                                        )
                                    }

                                    item(key = "users_footer") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (uiState.isPaging) {
                                                CircularProgressIndicator()
                                            } else {
                                                if (!uiState.hasReachedEnd) {
                                                    Button(onClick = viewModel::loadMoreLocalUsers) {
                                                        Text(stringResource(R.string.users_load_more))
                                                    }
                                                } else if (!uiState.isHistoricalExhausted && !isSearchingByName) {
                                                    Button(onClick = viewModel::fetchNextWindowFromNetwork) {
                                                        Text(
                                                            stringResource(
                                                                R.string.history_download_previous
                                                            )
                                                        )
                                                    }
                                                } else if (uiState.isHistoricalExhausted && !isSearchingByName) {
                                                    Text(
                                                        stringResource(
                                                            R.string.users_history_exhausted
                                                        ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                VerticalScrollbar(
                                    listState = listState,
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .fillMaxHeight()
                                        .padding(end = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWelcomedDialog) {
        val currentOption = when {
            uiState.filterOnlyNotWelcomed -> WelcomedFilterOption.ONLY_NOT_WELCOMED
            uiState.filterOnlyWelcomed -> WelcomedFilterOption.ONLY_WELCOMED
            else -> WelcomedFilterOption.ALL
        }
        WelcomedFilterDialog(
            initialOption = currentOption,
            onDismiss = { showWelcomedDialog = false },
            onApplyOption = { option ->
                when (option) {
                    WelcomedFilterOption.ALL -> {
                        if (uiState.filterOnlyNotWelcomed) viewModel.toggleNotWelcomedFilter()
                        if (uiState.filterOnlyWelcomed) viewModel.toggleWelcomedFilter()
                    }
                    WelcomedFilterOption.ONLY_NOT_WELCOMED -> {
                        if (!uiState.filterOnlyNotWelcomed) viewModel.toggleNotWelcomedFilter()
                    }
                    WelcomedFilterOption.ONLY_WELCOMED -> {
                        if (!uiState.filterOnlyWelcomed) viewModel.toggleWelcomedFilter()
                    }
                }
            }
        )
    }

    if (showCategoryDialog) {
        UserCategoryFilterDialog(
            initialState = UserCategoriesState(
                isNewcomer = uiState.filterIsNewcomer,
                isRegular = uiState.filterIsRegular,
                isReturning = uiState.filterIsReturning,
                isPowerUser = uiState.filterIsPowerUser
            ),
            onDismiss = { showCategoryDialog = false },
            onApplyCategories = { state ->
                if (state.isNewcomer != uiState.filterIsNewcomer) viewModel.toggleNewcomerFilter()
                if (state.isRegular != uiState.filterIsRegular) viewModel.toggleRegularFilter()
                if (state.isReturning != uiState.filterIsReturning) viewModel.toggleReturningFilter()
                if (state.isPowerUser != uiState.filterIsPowerUser) viewModel.togglePowerUserFilter()
            }
        )
    }

    if (showAdvancedDialog) {
        AdvancedUserFiltersDialog(
            initialMinChanges = uiState.minChanges,
            onDismiss = { showAdvancedDialog = false },
            onApplyMinChanges = { min -> viewModel.updateMinChanges(min) }
        )
    }
}
