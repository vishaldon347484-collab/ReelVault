package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Downloading
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Downloading
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.LibraryItemEntity
import com.example.ui.components.MediaPlayerOverlay
import com.example.ui.screens.FetchScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.SettingsScreen

object ReelVaultRoutes {
    const val FETCH = "fetch"
    const val QUEUE = "queue"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
}

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val destinations = listOf(
    NavDestination(
        route = ReelVaultRoutes.FETCH,
        label = "Fetch",
        selectedIcon = Icons.Filled.CloudDownload,
        unselectedIcon = Icons.Outlined.CloudDownload,
        testTag = "nav_fetch"
    ),
    NavDestination(
        route = ReelVaultRoutes.QUEUE,
        label = "Queue",
        selectedIcon = Icons.Filled.Downloading,
        unselectedIcon = Icons.Outlined.Downloading,
        testTag = "nav_queue"
    ),
    NavDestination(
        route = ReelVaultRoutes.LIBRARY,
        label = "Library",
        selectedIcon = Icons.Filled.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "nav_library"
    ),
    NavDestination(
        route = ReelVaultRoutes.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
fun ReelVaultNavShell(
    viewModel: ReelVaultViewModel,
    navigateToFetchTrigger: Int
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ReelVaultRoutes.FETCH

    val fetchState by viewModel.fetchState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val queueTasks by viewModel.queueTasks.collectAsStateWithLifecycle()
    val activeQueueCount by viewModel.activeQueueCount.collectAsStateWithLifecycle()
    val recentItems by viewModel.recentLibraryItems.collectAsStateWithLifecycle()
    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val playerItem by viewModel.playerItem.collectAsStateWithLifecycle()
    val isExtractingAudio by viewModel.isExtractingAudio.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(navigateToFetchTrigger) {
        if (navigateToFetchTrigger > 0 && currentRoute != ReelVaultRoutes.FETCH) {
            navController.navigate(ReelVaultRoutes.FETCH) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    fun navigateTo(route: String) {
        if (route == currentRoute) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    androidx.compose.material3.Surface(
                        shadowElevation = 12.dp,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        NavIconWithBadge(
                                            icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            label = dest.label,
                                            badgeCount = if (dest.route == ReelVaultRoutes.QUEUE) activeQueueCount else 0
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelMedium) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    NavIconWithBadge(
                                        icon = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        label = dest.label,
                                        badgeCount = if (dest.route == ReelVaultRoutes.QUEUE) activeQueueCount else 0
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ReelVaultRoutes.FETCH
                    ) {
                        composable(ReelVaultRoutes.FETCH) {
                            FetchScreen(
                                uiState = fetchState,
                                preferences = preferences,
                                recentItems = recentItems,
                                onUrlChange = viewModel::onUrlInputChange,
                                onClearUrl = viewModel::clearUrlInput,
                                onInspect = { viewModel.inspectLink() },
                                onApplyClipboard = viewModel::applyClipboardUrl,
                                onDismissClipboard = viewModel::dismissClipboardBanner,
                                onToggleSlide = viewModel::toggleSlideSelection,
                                onSelectAllSlides = viewModel::selectAllSlides,
                                onSelectPhotoSlides = viewModel::selectPhotoSlidesOnly,
                                onSelectVideoSlides = viewModel::selectVideoSlidesOnly,
                                onClearSlideSelection = viewModel::clearSlideSelection,
                                onDownloadSelected = viewModel::downloadSelected,
                                onDownloadCover = viewModel::downloadCoverThumbnail,
                                onToggleProfilePost = viewModel::toggleProfilePost,
                                onInspectProfilePost = viewModel::inspectSingleFromProfile,
                                onSelectAllProfilePosts = viewModel::selectAllProfilePosts,
                                onSelectProfileVideos = viewModel::selectProfileVideosOnly,
                                onSelectProfileImages = viewModel::selectProfileImagesOnly,
                                onSelectProfileCarousels = viewModel::selectProfileCarouselsOnly,
                                onClearProfileSelection = viewModel::clearProfileSelection,
                                onLoadMoreProfilePosts = viewModel::loadMoreProfilePosts,
                                onBatchDownloadProfile = {
                                    viewModel.batchDownloadSelectedProfilePosts { navigateTo(ReelVaultRoutes.QUEUE) }
                                },
                                onOpenSettings = { navigateTo(ReelVaultRoutes.SETTINGS) },
                                onOpenQueue = { navigateTo(ReelVaultRoutes.QUEUE) },
                                onOpenLibrary = { navigateTo(ReelVaultRoutes.LIBRARY) },
                                onOpenPlayer = viewModel::openPlayer
                            )
                        }

                        composable(ReelVaultRoutes.QUEUE) {
                            QueueScreen(
                                tasks = queueTasks,
                                onCancelTask = viewModel::cancelTask,
                                onRetryTask = viewModel::retryTask,
                                onRemoveTask = viewModel::removeTask,
                                onClearFinished = viewModel::clearFinishedTasks,
                                onGoToFetch = { navigateTo(ReelVaultRoutes.FETCH) }
                            )
                        }

                        composable(ReelVaultRoutes.LIBRARY) {
                            LibraryScreen(
                                uiState = libraryState,
                                onSearchChange = viewModel::onSearchQueryChange,
                                onFilterSelected = viewModel::onLibraryFilterSelected,
                                onToggleLayout = viewModel::toggleLibraryLayout,
                                onOpenItem = viewModel::openPlayer,
                                onExtractAudio = viewModel::extractAudioFromLibraryItem,
                                onShareItem = { shareMediaItem(context, it) },
                                onDeleteItem = viewModel::deleteLibraryItem,
                                onGoToFetch = { navigateTo(ReelVaultRoutes.FETCH) }
                            )
                        }

                        composable(ReelVaultRoutes.SETTINGS) {
                            SettingsScreen(
                                uiState = settingsState,
                                onSelectExtractionMode = viewModel::setExtractionMode,
                                onApiDraftChange = viewModel::onApiDraftUrlChange,
                                onSaveApiUrl = viewModel::saveCustomApiUrl,
                                onTestApiEndpoint = viewModel::testCustomApiEndpoint,
                                onToggleAutoPaste = viewModel::setAutoPasteClipboard,
                                onToggleWifiOnly = viewModel::setWifiOnlyDownloads,
                                onClearHistory = viewModel::clearHistoryRecordsOnly
                            )
                        }
                    }
                }
            }
        }

        val currentPlayerItem = playerItem
        if (currentPlayerItem != null) {
            MediaPlayerOverlay(
                item = currentPlayerItem,
                isExtractingAudio = isExtractingAudio,
                onDismiss = viewModel::closePlayer,
                onExtractAudio = viewModel::extractAudioFromLibraryItem,
                onShare = { shareMediaItem(context, it) },
                onDelete = viewModel::deleteLibraryItem
            )
        }
    }
}

@Composable
private fun NavIconWithBadge(
    icon: ImageVector,
    label: String,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Text(text = badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}

private fun shareMediaItem(context: Context, item: LibraryItemEntity) {
    runCatching {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, Uri.parse(item.mediaStoreUri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share ${item.displayName}"))
    }
}
