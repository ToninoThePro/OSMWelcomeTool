package com.antoninofaro.welcometool.ui.screens.userlist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.utils.formatRelativeTime

@Composable
internal fun UserListSearchBarAndFilters(
    uiState: MainUiState,
    isSearchVisible: Boolean,
    onSearchTermChange: (String) -> Unit,
    onSearchOnline: () -> Unit,
    onOpenWelcomedDialog: () -> Unit,
    onOpenCategoryDialog: () -> Unit,
    onOpenAdvancedDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Search TextField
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
                onValueChange = onSearchTermChange,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_mapper)) },
                leadingIcon = {
                    IconButton(onClick = {
                        if (uiState.searchTerm.isNotBlank()) {
                            onSearchOnline()
                        }
                    }) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = stringResource(R.string.search_icon_desc)
                        )
                    }
                },
                trailingIcon = {
                    if (uiState.searchTerm.isNotEmpty()) {
                        IconButton(onClick = { onSearchTermChange("") }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.clear_search_desc)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (uiState.searchTerm.isNotBlank()) {
                            onSearchOnline()
                        }
                    }
                )
            )
        }

        // Compact Filter Chips Row (3 main chips)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Accoglienza Chip
            val welcomedLabel = when {
                uiState.filterOnlyNotWelcomed -> "Da accogliere"
                uiState.filterOnlyWelcomed -> "Già accolti"
                else -> "Accoglienza"
            }
            FilterChip(
                selected = uiState.filterOnlyNotWelcomed || uiState.filterOnlyWelcomed,
                onClick = onOpenWelcomedDialog,
                label = { Text(welcomedLabel) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )

            // 2. Categoria Chip
            val categoriesCount = listOf(
                uiState.filterIsNewcomer,
                uiState.filterIsRegular,
                uiState.filterIsReturning,
                uiState.filterIsPowerUser
            ).count { it }

            val categoryLabel = when {
                categoriesCount == 0 -> "Categoria"
                categoriesCount == 1 -> when {
                    uiState.filterIsNewcomer -> stringResource(R.string.novices)
                    uiState.filterIsRegular -> "Regolari"
                    uiState.filterIsReturning -> stringResource(R.string.returning_filter)
                    else -> stringResource(R.string.power_users)
                }
                else -> "Categoria ($categoriesCount)"
            }

            FilterChip(
                selected = categoriesCount > 0,
                onClick = onOpenCategoryDialog,
                label = { Text(categoryLabel) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )

            // 3. Filtri Avanzati ⚙️ Chip
            val isAdvancedActive = uiState.minChanges > 0
            val advancedLabel = if (isAdvancedActive) "Filtri (1)" else "Filtri"

            FilterChip(
                selected = isAdvancedActive,
                onClick = onOpenAdvancedDialog,
                label = { Text(advancedLabel) },
                leadingIcon = {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = stringResource(R.string.advanced_filters),
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }

        // Last sync timestamp
        if (uiState.lastSyncTimestamp > 0L) {
            Text(
                text = stringResource(
                    R.string.data_freshness_label, formatRelativeTime(
                        uiState.lastSyncTimestamp,
                        stringResource(R.string.time_now),
                        stringResource(R.string.time_minutes_ago),
                        stringResource(R.string.time_hours_ago)
                    )
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // Offline banner
        if (!uiState.isOnline) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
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
internal fun UserListEmptyOrErrorState(
    uiState: MainUiState,
    onSearchOnline: () -> Unit,
    onFetchNextWindow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when {
            uiState.errorMessage != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = uiState.errorMessage
                            ?: stringResource(R.string.search_error_fallback),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    if (uiState.searchTerm.isNotBlank()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onSearchOnline) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                stringResource(
                                    R.string.search_osm_online_btn,
                                    uiState.searchTerm.trim()
                                )
                            )
                        }
                    }
                }
            }

            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        val hasActiveFilters = uiState.searchTerm.isNotBlank() ||
                            uiState.minChanges > 0 ||
                            uiState.filterIsNewcomer ||
                            uiState.filterIsReturning ||
                            uiState.filterIsPowerUser
                        Text(
                            text = if (hasActiveFilters) {
                                stringResource(
                                    R.string.no_results_msg,
                                    uiState.searchTerm.trim()
                                )
                            } else {
                                stringResource(R.string.empty_users_msg)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (uiState.searchTerm.isNotBlank()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = onSearchOnline) {
                                Icon(
                                    Icons.Default.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    stringResource(
                                        R.string.search_osm_online_btn,
                                        uiState.searchTerm.trim()
                                    )
                                )
                            }
                        } else if (!uiState.hasReachedEnd) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = onFetchNextWindow) {
                                Text("Cerca altri utenti")
                            }
                        }
                    }
                }
            }
        }
    }
}
