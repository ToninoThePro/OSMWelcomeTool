package com.antoninofaro.welcometool

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antoninofaro.welcometool.ui.navigation.AppNavigation
import com.antoninofaro.welcometool.ui.screens.changesets.ChangesetsViewModel
import com.antoninofaro.welcometool.ui.screens.settings.SettingsViewModel
import com.antoninofaro.welcometool.ui.screens.userlist.MainViewModel
import com.antoninofaro.welcometool.ui.theme.WelcomeToolTheme
import com.antoninofaro.welcometool.utils.WorkerUtils
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val changesetsViewModel: ChangesetsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val deepLinkChangesetId = intent?.getStringExtra("DEEP_LINK_CHANGESET_ID")
        val deepLinkChangesetsTab =
            intent?.getBooleanExtra("DEEP_LINK_CHANGESETS_TAB", false) ?: false
        val deepLinkUserId = intent?.getStringExtra("DEEP_LINK_USER_ID")

        setContent {
            val context = LocalContext.current
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }

            WelcomeToolTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColor
            ) {

                LaunchedEffect(
                    settings.isOnboardingCompleted,
                    settings.autoRefresh,
                    settings.autoRefreshInterval
                ) {
                    WorkerUtils.scheduleOsmSyncWorker(
                        context,
                        settings.autoRefreshInterval,
                        settings.autoRefresh && settings.isOnboardingCompleted
                    )
                }

                LaunchedEffect(settings.isLoaded, settings.defaultBBox) {
                    if (settings.isLoaded) {
                        viewModel.updateBBox(settings.defaultBBox)
                    }
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    var showRationale by remember { mutableStateOf(false) }
                    var permissionRequestAttempted by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(settings.isOnboardingCompleted, settings.showNotifications) {
                        val isGranted = context.checkSelfPermission(
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!permissionRequestAttempted &&
                            settings.isOnboardingCompleted &&
                            settings.showNotifications &&
                            !isGranted
                        ) {
                            showRationale = true
                            permissionRequestAttempted = true
                        }
                    }
                    if (showRationale) {
                        AlertDialog(
                            onDismissRequest = { showRationale = false },
                            title = { Text(stringResource(R.string.notification_rationale_title)) },
                            text = { Text(stringResource(R.string.notification_rationale_desc)) },
                            confirmButton = {
                                TextButton(onClick = {
                                    showRationale = false
                                    permissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }) { Text(stringResource(R.string.ok_btn)) }
                            },
                            dismissButton = {
                                TextButton(onClick = { showRationale = false }) {
                                    Text(stringResource(R.string.not_now_btn))
                                }
                            }
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (settings.isLoaded) {
                        AppNavigation(
                            viewModel,
                            settingsViewModel,
                            changesetsViewModel,
                            settings.isOnboardingCompleted,
                            deepLinkChangesetId,
                            deepLinkChangesetsTab,
                            deepLinkUserId
                        )
                    }
                }
            }
        }
    }
}

