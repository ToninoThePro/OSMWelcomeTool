package com.antoninofaro.welcometool.ui.screens.changesets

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import com.antoninofaro.welcometool.data.model.ChangesetUiModel
import com.antoninofaro.welcometool.ui.components.ChangesetCard
import com.antoninofaro.welcometool.ui.components.VerticalScrollbar
import com.antoninofaro.welcometool.ui.components.fadingEdge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangesetListScreen(
    viewModel: ChangesetsViewModel,
    initialUserFilter: String? = null,
    onChangesetClick: (ChangesetUiModel) -> Unit,
    onClearUserFilter: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isSearchVisible by rememberSaveable { mutableStateOf(false) }

    var showUserFilterDialog by remember { mutableStateOf(false) }
    var showEditorFilterDialog by remember { mutableStateOf(false) }
    var showAdvancedFiltersDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.onChangesetListOpened()
    }

    LaunchedEffect(initialUserFilter) {
        if (initialUserFilter != null) {
            viewModel.updateUserFilter(initialUserFilter)
        }
    }

    LaunchedEffect(uiState.searchTerm) {
        val rawTerm = uiState.searchTerm.trim()
        if (rawTerm.isEmpty()) return@LaunchedEffect

        delay(500)
        if (uiState.isSearchingById) return@LaunchedEffect

        when {
            rawTerm.startsWith("#") &&
                rawTerm.drop(1)
                    .all { it.isDigit() } &&
                rawTerm.length > 1 -> {
                val id = rawTerm.drop(1).toLongOrNull()
                if (id != null) viewModel.searchChangesetById(id) {}
            }

            rawTerm.startsWith("id:", ignoreCase = true) &&
                rawTerm.substring(3)
                    .all { it.isDigit() } &&
                rawTerm.length > 3 -> {
                val id = rawTerm.substring(3).toLongOrNull()
                if (id != null) viewModel.searchChangesetById(id) {}
            }

            rawTerm.startsWith("uid:", ignoreCase = true) ||
                rawTerm.startsWith(
                    "idu:",
                    ignoreCase = true
                ) -> {
                val digits = rawTerm.substring(4)
                if (digits.all { it.isDigit() } && digits.isNotEmpty()) {
                    val uid = digits.toLongOrNull()
                    if (uid != null) viewModel.fetchUserChangesetsByUid(uid)
                }
            }

            rawTerm.all { it.isDigit() } -> {
                val id = rawTerm.toLongOrNull()
                if (id != null) viewModel.searchChangesetById(id) {}
            }
        }
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }

    var shouldScrollToTopOnRefresh by remember { mutableStateOf(false) }

    LaunchedEffect(
        uiState.selectedBBox,
        uiState.userFilter,
        uiState.searchTerm,
        uiState.filterReviewRequested,
        uiState.filterAnomalies,
        uiState.selectedEditors,
        uiState.filterOnlyOpen,
        uiState.filterHasComments,
        uiState.osmchaReviewFilter
    ) {
        shouldScrollToTopOnRefresh = true
        listState.scrollToItem(0)
    }

    LaunchedEffect(uiState.isRefreshing) {
        if (!uiState.isRefreshing && shouldScrollToTopOnRefresh) {
            if (uiState.changesets.isNotEmpty()) {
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
                        "Changesets",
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
                }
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
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Scroll to top")
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = !uiState.isOnline,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "Offline. Showing cached changesets.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isSearchVisible,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    OutlinedTextField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        value = uiState.searchTerm,
                        onValueChange = { viewModel.updateSearchTerm(it) },
                        placeholder = { Text("Search by user, comment or id...") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = "Search"
                            )
                        },
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search
                        ),
                        trailingIcon = {
                            val isDigitSearch = uiState.searchTerm.all { it.isDigit() } &&
                                uiState.searchTerm.isNotEmpty()
                            if (isDigitSearch) {
                                if (uiState.isSearchingById) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    IconButton(onClick = { viewModel.updateSearchTerm("") }) {
                                        Icon(
                                            Icons.Default.Clear,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                            } else if (uiState.searchTerm.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateSearchTerm("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        }
                    )
                }

                // Filter Chips Row
                val isUserFilterActive = uiState.userFilter.isNotEmpty() || uiState.uidFilter > 0L

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. User Filter Chip
                    if (uiState.userFilter.isNotEmpty()) {
                        InputChip(
                            selected = true,
                            onClick = {
                                viewModel.updateUserFilter(null)
                                onClearUserFilter()
                            },
                            label = {
                                Text("Utente: ${uiState.userFilter}")
                            },
                            trailingIcon = {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "Remove filter",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    } else if (uiState.uidFilter > 0L) {
                        InputChip(
                            selected = true,
                            onClick = {
                                viewModel.clearUidFilter()
                            },
                            label = { Text("User ID: ${uiState.uidFilter}") },
                            trailingIcon = {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "Remove filter",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    } else {
                        FilterChip(
                            selected = false,
                            onClick = { showUserFilterDialog = true },
                            label = { Text("Filtra Utente") },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }

                    if (isUserFilterActive) {
                        val areaLabel = if (uiState.selectedAreaName.isNotBlank()) {
                            uiState.selectedAreaName
                        } else {
                            stringResource(R.string.default_area)
                        }
                        FilterChip(
                            selected = uiState.includeOutsideBBox,
                            onClick = { viewModel.toggleIncludeOutsideBBox() },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.include_outside_bbox,
                                        areaLabel
                                    )
                                )
                            },
                            leadingIcon = if (uiState.includeOutsideBBox) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            }
                        )
                    }

                    // 2. Editor Filter Chip
                    val selectedEditorsCount = uiState.selectedEditors.size
                    val editorChipLabel = when (selectedEditorsCount) {
                        0 -> "Editor"
                        1 -> uiState.selectedEditors.first()
                        else -> "Editor ($selectedEditorsCount)"
                    }
                    FilterChip(
                        selected = selectedEditorsCount > 0,
                        onClick = { showEditorFilterDialog = true },
                        label = { Text(editorChipLabel) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Build,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )

                    // 3. Advanced Filters Chip
                    var activeAdvancedCount = 0
                    if (uiState.filterReviewRequested) activeAdvancedCount++
                    if (uiState.filterOnlyOpen) activeAdvancedCount++
                    if (uiState.filterHasComments) activeAdvancedCount++
                    if (uiState.isOsmchaEnabled) {
                        if (uiState.filterAnomalies) activeAdvancedCount++
                        if (uiState.osmchaReviewFilter !=
                            OsmchaReviewFilterOption.ALL
                        ) {
                            activeAdvancedCount++
                        }
                    }

                    val advancedLabel = if (activeAdvancedCount ==
                        0
                    ) {
                        "Filtri"
                    } else {
                        "Filtri ($activeAdvancedCount)"
                    }
                    FilterChip(
                        selected = activeAdvancedCount > 0,
                        onClick = { showAdvancedFiltersDialog = true },
                        label = { Text(advancedLabel) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.FilterList,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = viewModel::refreshChangesets,
                    modifier = Modifier
                        .fillMaxSize()
                        .fadingEdge()
                ) {
                    if (uiState.isLoading && uiState.changesets.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else if (uiState.changesets.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Nessun changeset trovato con i filtri correnti.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(uiState.changesets) { changeset ->
                                    ChangesetCard(
                                        uiModel = changeset,
                                        onClick = { onChangesetClick(changeset) }
                                    )
                                }

                                if (uiState.isPaging) {
                                    item(key = "changesets_footer_paging") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                    }
                                } else {
                                    item(key = "changesets_footer_actions") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val error = uiState.errorMessage
                                            if (error != null) {
                                                Text(
                                                    text = error,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            } else if (!uiState.hasReachedEnd) {
                                                androidx.compose.material3.Button(
                                                    onClick = {
                                                        viewModel.loadLocalChangesets(reset = false)
                                                    }
                                                ) {
                                                    Text(
                                                        stringResource(
                                                            R.string.changesets_load_more
                                                        )
                                                    )
                                                }
                                            } else {
                                                val isSearchingByNumber =
                                                    uiState.searchTerm.all { it.isDigit() } &&
                                                        uiState.searchTerm.isNotEmpty()
                                                if (!isSearchingByNumber) {
                                                    androidx.compose.material3.Button(
                                                        onClick = {
                                                            viewModel.loadMoreFromNetwork()
                                                        }
                                                    ) {
                                                        Text(
                                                            stringResource(
                                                                R.string.history_download_previous
                                                            )
                                                        )
                                                    }
                                                }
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

    if (showUserFilterDialog) {
        UserFilterDialog(
            initialUsername = uiState.userFilter,
            onDismiss = { showUserFilterDialog = false },
            onApplyUserFilter = { username -> viewModel.updateUserFilter(username) }
        )
    }

    if (showEditorFilterDialog) {
        EditorFilterDialog(
            selectedEditors = uiState.selectedEditors,
            onDismiss = { showEditorFilterDialog = false },
            onApplyEditors = { editors -> viewModel.updateSelectedEditors(editors) }
        )
    }

    if (showAdvancedFiltersDialog) {
        AdvancedChangesetFiltersDialog(
            initialState = AdvancedFiltersState(
                filterReviewRequested = uiState.filterReviewRequested,
                filterOnlyOpen = uiState.filterOnlyOpen,
                filterHasComments = uiState.filterHasComments,
                filterAnomalies = uiState.filterAnomalies,
                osmchaReviewFilter = uiState.osmchaReviewFilter
            ),
            isOsmchaEnabled = uiState.isOsmchaEnabled,
            onDismiss = { showAdvancedFiltersDialog = false },
            onApplyFilters = { newState -> viewModel.updateAdvancedFilters(newState) }
        )
    }
}
