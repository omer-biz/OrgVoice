package com.orgvoice.app.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.orgvoice.app.audio.AudioPlayerManager
import com.orgvoice.app.data.local.CaptureEntry
import com.orgvoice.app.ui.screens.HistoryScreen
import com.orgvoice.app.ui.screens.OnboardingScreen
import com.orgvoice.app.ui.screens.RecordScreen
import com.orgvoice.app.ui.screens.SettingsScreen
import com.orgvoice.app.data.local.ThemeMode

sealed class Route(val route: String, val label: String, val icon: ImageVector) {
    object Record : Route("record", "Record", Icons.Rounded.Mic)
    object History : Route("history", "History", Icons.Rounded.History)
    object Settings : Route("settings", "Settings", Icons.Rounded.Settings)
}

val bottomNavRoutes = listOf(Route.Record, Route.History, Route.Settings)

@Composable
fun OrgVoiceApp(
    isOnboardingCompleted: Boolean,
    
    // Record Screen Args
    isRecording: Boolean,
    isProcessing: Boolean,
    amplitudes: List<Float>,
    recordingDurationMs: Long,
    liveTranscription: String,
    onRecordStart: () -> Unit,
    onRecordStop: () -> Unit,
    onRecordCancel: () -> Unit,
    
    // History Screen Args
    captures: List<CaptureEntry>,
    playerManager: AudioPlayerManager,
    onDeleteCapture: (String) -> Unit,
    onPauseCapture: (String) -> Unit,
    onResumeCapture: (String) -> Unit,
    
    // Settings & Onboarding Args
    folderUri: String?,
    targetFilename: String,
    apiKeyExists: Boolean,
    themeMode: ThemeMode,
    llmModel: String,
    isOrgzlyInstalled: Boolean,
    onSelectFolder: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onTargetFilenameChanged: (String) -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onLlmModelChanged: (String) -> Unit,
    onCompleteOnboarding: () -> Unit
) {
    if (!isOnboardingCompleted) {
        OnboardingScreen(
            onSelectFolder = onSelectFolder,
            folderSelected = folderUri != null,
            onSaveApiKey = onSaveApiKey,
            onComplete = onCompleteOnboarding
        )
        return
    }

    val navController = rememberNavController()

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
            ) {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                bottomNavRoutes.forEach { screen ->
                    val selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = screen.label) },
                        label = { Text(screen.label) },
                        selected = selected,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Route.Record.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() },
            popEnterTransition = { fadeIn() },
            popExitTransition = { fadeOut() }
        ) {
            composable(Route.Record.route) {
                RecordScreen(
                    isRecording = isRecording,
                    isProcessing = isProcessing,
                    amplitudes = amplitudes,
                    recordingDurationMs = recordingDurationMs,
                    liveTranscription = liveTranscription,
                    onRecordStart = onRecordStart,
                    onRecordStop = onRecordStop,
                    onRecordCancel = onRecordCancel
                )
            }
            composable(Route.History.route) {
                HistoryScreen(
                    captures = captures,
                    playerManager = playerManager,
                    onDeleteCapture = onDeleteCapture,
                    onPauseCapture = onPauseCapture,
                    onResumeCapture = onResumeCapture
                )
            }
            composable(Route.Settings.route) {
                SettingsScreen(
                    folderUri = folderUri,
                    targetFilename = targetFilename,
                    apiKeyExists = apiKeyExists,
                    themeMode = themeMode,
                    llmModel = llmModel,
                    isOrgzlyInstalled = isOrgzlyInstalled,
                    onSelectFolder = onSelectFolder,
                    onSaveApiKey = onSaveApiKey,
                    onTargetFilenameChanged = onTargetFilenameChanged,
                    onThemeModeChanged = onThemeModeChanged,
                    onLlmModelChanged = onLlmModelChanged
                )
            }
        }
    }
}
