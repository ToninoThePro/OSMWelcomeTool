package com.antoninofaro.welcometool.ui.screens.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.antoninofaro.welcometool.BuildConfig
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.ui.components.fadingEdge

// Hoisted so the list is allocated once instead of on every recomposition.
private val AUTO_DISMISS_OPTIONS = listOf(0, 1, 6, 12, 24, 48)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(viewModel: SettingsViewModel, onNavigateUp: () -> Unit) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.updateShowNotifications(true)
        }
    }

    val requestPermissionIfNeeded = { onGranted: () -> Unit ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val isGranted = context.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!isGranted) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onGranted()
            }
        } else {
            onGranted()
        }
    }

    // areNotificationsEnabled() is a binder call into system_server; caching it avoids one IPC per
    // recomposition (the screen recomposes on every settings emission). Refreshed on resume so a
    // change made in system settings is picked up when the user comes back.
    var isOsNotificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isOsNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun openSystemNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            fallback.data = Uri.parse("package:${context.packageName}")
            try {
                context.startActivity(fallback)
            } catch (_: Exception) {}
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.notification_settings_title),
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
                .fillMaxSize()
                .padding(paddingValues)
                .fadingEdge(40.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val anyNotificationsEnabled =
                settings.showNotifications || settings.showNewChangesetNotifications
            if (anyNotificationsEnabled) {
                if (!isOsNotificationsEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).clickable {
                            openSystemNotificationSettings()
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp).defaultMinSize(minHeight = 72.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                stringResource(R.string.os_notifications_disabled_warning),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.notifications_screen_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Text(
                text = stringResource(R.string.notif_section_users).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            // Master Toggles
            SettingsToggleItem(
                icon = Icons.Default.PersonAdd,
                title = stringResource(R.string.new_mappers_notif_title),
                description = stringResource(R.string.new_mappers_notif_desc),
                checked = settings.showNotifications,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        requestPermissionIfNeeded { viewModel.updateShowNotifications(true) }
                    } else {
                        viewModel.updateShowNotifications(false)
                    }
                }
            )

            // Rules below only run while the master toggle is on; their values stay saved.
            AnimatedVisibility(visible = settings.showNotifications) {
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    Spacer(modifier = Modifier.height(8.dp))

                    SettingsToggleItem(
                        icon = Icons.Default.PersonAdd,
                        title = stringResource(R.string.notif_rule_any_user_title),
                        description = stringResource(R.string.notif_rule_any_user_desc),
                        checked = settings.notifyOnFirstUserSighting,
                        onCheckedChange = viewModel::updateNotifyOnFirstUserSighting
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsToggleItem(
                        icon = Icons.Default.PersonAdd,
                        title = stringResource(R.string.notif_rule_new_user_area_title),
                        description = stringResource(R.string.notif_rule_new_user_area_desc),
                        checked = settings.notifyOnNewUserAreaActivity,
                        onCheckedChange = viewModel::updateNotifyOnNewUserAreaActivity
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.notif_section_changesets).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            SettingsToggleItem(
                icon = Icons.Default.Notifications,
                title = stringResource(R.string.new_changesets_notif_title),
                description = stringResource(R.string.new_changesets_notif_desc),
                checked = settings.showNewChangesetNotifications,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        requestPermissionIfNeeded {
                            viewModel.updateShowNewChangesetNotifications(true)
                        }
                    } else {
                        viewModel.updateShowNewChangesetNotifications(false)
                    }
                }
            )

            AnimatedVisibility(visible = settings.showNewChangesetNotifications) {
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    Spacer(modifier = Modifier.height(8.dp))

                    SettingsToggleItem(
                        icon = Icons.Default.FilterList,
                        title = stringResource(R.string.notif_rule_novice_changesets_title),
                        description = stringResource(R.string.notif_rule_novice_changesets_desc),
                        checked = settings.notifyOnNoviceChangesetsOnly,
                        onCheckedChange = viewModel::updateNotifyOnNoviceChangesetsOnly
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingsToggleItem(
                        icon = Icons.Default.Notifications,
                        title = stringResource(R.string.individual_changeset_notif_title),
                        description = stringResource(R.string.individual_changeset_notif_desc),
                        checked = settings.individualChangesetNotifications,
                        onCheckedChange = viewModel::updateIndividualChangesetNotifications
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Editor exclusions apply to changeset notifications only.
                    // Not keyed on settings: the echoed DataStore value used to recreate this state
                    // (and the text field) on every keystroke.
                    var filterQueryText by remember {
                        mutableStateOf(settings.filterEditorQuery)
                    }
                    var isEditorDropdownExpanded by remember { mutableStateOf(false) }
                    // Suggestions are parsed once in the ViewModel; this is just the display list.
                    val editorSuggestions by viewModel.editorSuggestions.collectAsState()

                    val currentWord = filterQueryText.substringAfterLast(",").trim()
                    val filteredSuggestions = remember(currentWord, editorSuggestions) {
                        if (currentWord.isEmpty()) {
                            emptyList()
                        } else {
                            editorSuggestions
                                .filter { it.contains(currentWord, ignoreCase = true) }
                                .take(6)
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = isEditorDropdownExpanded,
                        onExpandedChange = { isEditorDropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = filterQueryText,
                            onValueChange = { text ->
                                filterQueryText = text
                                viewModel.updateFilterEditorQuery(text)
                                isEditorDropdownExpanded = true
                            },
                            label = { Text(stringResource(R.string.exclude_editors_label)) },
                            placeholder = { Text("Es: StreetComplete, JOSM") },
                            modifier = Modifier.fillMaxWidth().menuAnchor(
                                type = ExposedDropdownMenuAnchorType.PrimaryEditable,
                                enabled = true
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        ExposedDropdownMenu(
                            expanded = isEditorDropdownExpanded && filteredSuggestions.isNotEmpty(),
                            onDismissRequest = { isEditorDropdownExpanded = false }
                        ) {
                            filteredSuggestions.forEach { suggestion: String ->
                                DropdownMenuItem(
                                    text = { Text(suggestion) },
                                    onClick = {
                                        val prefix = if (filterQueryText.contains(",")) {
                                            filterQueryText.substringBeforeLast(",") +
                                                ", "
                                        } else {
                                            ""
                                        }
                                        filterQueryText = prefix + suggestion + ", "
                                        viewModel.updateFilterEditorQuery(filterQueryText)
                                        isEditorDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            androidx.compose.material3.OutlinedButton(
                onClick = { openSystemNotificationSettings() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Settings, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.personalize_os_notifications_title))
            }

            AnimatedVisibility(visible = anyNotificationsEnabled) {
                Column {
                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = stringResource(R.string.notif_section_general).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    Text(
                        text = stringResource(R.string.notification_auto_dismiss_title).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(AUTO_DISMISS_OPTIONS.size) { index ->
                            val hours = AUTO_DISMISS_OPTIONS[index]
                            val label = when (hours) {
                                0 -> stringResource(R.string.notification_auto_dismiss_never)

                                1 -> stringResource(R.string.notification_auto_dismiss_hour)

                                else -> stringResource(
                                    R.string.notification_auto_dismiss_hours,
                                    hours
                                )
                            }
                            FilterChip(
                                selected = settings.notificationAutoDismissHours == hours,
                                onClick = { viewModel.updateNotificationAutoDismissHours(hours) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            if (BuildConfig.DEBUG) {
                DebugNotificationTools(viewModel)
            }
        }
    }
}

@Composable
private fun DebugNotificationTools(viewModel: SettingsViewModel) {
    Spacer(modifier = Modifier.height(32.dp))

    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STRUMENTI DI DEBUG",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.tertiary,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        "DEBUG",
                        color = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.debug_notif_preview_title).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DebugPreviewButton(
                    R.string.debug_notif_changesets_single,
                    viewModel::previewSingleChangeset
                )
                DebugPreviewButton(
                    R.string.debug_notif_changesets_group,
                    viewModel::previewGroupedChangesets
                )
                DebugPreviewButton(R.string.debug_notif_newcomer, viewModel::previewNewcomer)
                DebugPreviewButton(
                    R.string.debug_notif_first_sighting,
                    viewModel::previewFirstSighting
                )
                DebugPreviewButton(R.string.send_test_notif, viewModel::sendTestNotification)
            }
        }
    }
}

@Composable
private fun DebugPreviewButton(@StringRes labelRes: Int, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(stringResource(labelRes))
    }
}
