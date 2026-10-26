package com.antoninofaro.welcometool.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.antoninofaro.welcometool.BuildConfig
import com.antoninofaro.welcometool.R
import com.antoninofaro.welcometool.ui.components.fadingEdge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateUp: () -> Unit
) {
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

    val isOsNotificationsEnabled = remember {
        androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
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
            if (settings.showNotifications || settings.showNewChangesetNotifications) {
                if (!isOsNotificationsEnabled) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).clickable {
                            val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                val fallback = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                fallback.data = android.net.Uri.parse("package:${context.packageName}")
                                try { context.startActivity(fallback) } catch (_: Exception) {}
                            }
                        }
                    ) {
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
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

            FilledTonalButton(
                onClick = {
                    val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        val fallback = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        fallback.data = android.net.Uri.parse("package:${context.packageName}")
                        try { context.startActivity(fallback) } catch (_: Exception) {}
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(bottom = 16.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Build, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.open_system_settings_title))
            }

            Text(
                text = stringResource(R.string.notifications_screen_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // Master Toggles
            SettingsToggleItem(
                icon = Icons.Default.Notifications,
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

            Spacer(modifier = Modifier.height(12.dp))

            SettingsToggleItem(
                icon = Icons.Default.Notifications,
                title = stringResource(R.string.new_changesets_notif_title),
                description = stringResource(R.string.new_changesets_notif_desc),
                checked = settings.showNewChangesetNotifications,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        requestPermissionIfNeeded { viewModel.updateShowNewChangesetNotifications(true) }
                    } else {
                        viewModel.updateShowNewChangesetNotifications(false)
                    }
                }
            )

            AnimatedVisibility(visible = settings.showNotifications || settings.showNewChangesetNotifications) {
                Column {
                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "REGOLE DI NOTIFICA",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    // Fine-grained Rules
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

                    Spacer(modifier = Modifier.height(12.dp))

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

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = stringResource(R.string.quiet_hours_title).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    SettingsToggleItem(
                        icon = Icons.Default.Nightlight,
                        title = stringResource(R.string.quiet_hours_title),
                        description = stringResource(R.string.quiet_hours_desc),
                        checked = settings.quietHoursEnabled,
                        onCheckedChange = viewModel::updateQuietHoursEnabled
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = stringResource(R.string.exclude_editors_title).uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    var filterQueryText by remember(settings.filterEditorQuery) {
                        mutableStateOf(settings.filterEditorQuery)
                    }
                    var isEditorDropdownExpanded by remember { mutableStateOf(false) }
                    val editorTags by viewModel.knownEditorTags.collectAsState()
                    val fallbackEditors = listOf("StreetComplete", "JOSM", "iD", "Vespucci", "Every Door", "Rapid", "Go Map!!", "OsmAnd", "Maps.me")
                    
                    val combinedSuggestions = remember(editorTags) {
                        val parsed = editorTags.flatMap { tagJson ->
                            val match = "\"created_by\":\"(.*?)\"".toRegex().find(tagJson)
                            val createdBy = match?.groups?.get(1)?.value
                            if (createdBy != null) {
                                val base = createdBy.substringBefore("/").substringBefore(" ").trim()
                                listOf(createdBy, base)
                            } else emptyList()
                        }
                        (fallbackEditors + parsed).distinct().sorted()
                    }
                    
                    val currentWord = filterQueryText.substringAfterLast(",").trim()
                    val filteredSuggestions = remember(currentWord, combinedSuggestions) {
                        if (currentWord.isEmpty()) emptyList()
                        else combinedSuggestions.filter { it.contains(currentWord, ignoreCase = true) }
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
                            filteredSuggestions.take(6).forEach { suggestion: String ->
                                DropdownMenuItem(
                                    text = { Text(suggestion) },
                                    onClick = {
                                        val prefix = if (filterQueryText.contains(",")) filterQueryText.substringBeforeLast(",") + ", " else ""
                                        filterQueryText = prefix + suggestion + ", "
                                        viewModel.updateFilterEditorQuery(filterQueryText)
                                        isEditorDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = stringResource(R.string.notification_auto_dismiss_title).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    val options = listOf(0, 1, 6, 12, 24, 48)
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(options.size) { index ->
                            val hours = options[index]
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
                Spacer(modifier = Modifier.height(32.dp))
                
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        androidx.compose.foundation.layout.Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            Text(
                                text = "STRUMENTI DI DEBUG",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(color = MaterialTheme.colorScheme.tertiary, shape = RoundedCornerShape(4.dp)) {
                                Text("DEBUG", color = MaterialTheme.colorScheme.onTertiary, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        FilledTonalButton(
                            onClick = { viewModel.sendTestNotification() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.send_test_notif))
                        }
                    }
                }
            }
        }
    }
}
