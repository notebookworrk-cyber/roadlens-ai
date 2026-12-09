package ai.roadlens.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ai.roadlens.data.model.ModelStatusProvider
import ai.roadlens.data.session.SessionRepository
import ai.roadlens.data.settings.SettingsRepository
import ai.roadlens.ui.details.VehicleDetailsScreen
import ai.roadlens.ui.explorer.ExplorerScreen
import ai.roadlens.ui.history.HistoryScreen
import ai.roadlens.ui.history.HistoryViewModel
import ai.roadlens.ui.home.HomeScreen
import ai.roadlens.ui.home.HomeViewModel
import ai.roadlens.ui.live.LiveCameraScreen
import ai.roadlens.ui.live.LiveCameraViewModel
import ai.roadlens.ui.settings.SettingsScreen
import ai.roadlens.ui.settings.SettingsViewModel
import ai.roadlens.ui.videolab.VideoLabScreen

object Routes {
    const val HOME = "home"
    const val LIVE = "live"
    const val VIDEO_LAB = "video_lab"
    const val EXPLORER = "explorer"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val DETAILS = "vehicle_details/{trackId}"
    fun details(trackId: Int) = "vehicle_details/$trackId"
}

private data class BottomNavItem(val route: String, val label: String, val icon: ImageVector)

private val bottomNavItems = listOf(
    BottomNavItem(Routes.HOME, "Home", Icons.Filled.Home),
    BottomNavItem(Routes.LIVE, "Live", Icons.Filled.Videocam),
    BottomNavItem(Routes.VIDEO_LAB, "Video Lab", Icons.Filled.Movie),
    BottomNavItem(Routes.EXPLORER, "Vehicles", Icons.Filled.DirectionsCar),
    BottomNavItem(Routes.SETTINGS, "Settings", Icons.Filled.Settings)
)

/** Small factory helper — no DI framework in Phase 03 (kept explicit). */
inline fun <reified T : ViewModel> vmFactory(crossinline create: () -> T): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T2 : ViewModel> create(modelClass: Class<T2>): T2 = create() as T2
    }

/**
 * Navigation for all 7 screens (mission brief Part 4):
 * Home, Live Camera, Video Lab, Vehicle Explorer, Vehicle Details,
 * Session History, Settings. History is reached from Home (no bottom tab).
 */
@Composable
fun RoadLensNavGraph(
    sessionRepository: SessionRepository,
    settingsRepository: SettingsRepository,
    modelStatusProvider: ModelStatusProvider
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                bottomNavItems.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(Routes.HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding)
        ) {
            composable(Routes.HOME) {
                val vm: HomeViewModel = viewModel(
                    factory = vmFactory { HomeViewModel(sessionRepository, modelStatusProvider) }
                )
                HomeScreen(
                    viewModel = vm,
                    onOpenLive = { navController.navigate(Routes.LIVE) },
                    onOpenVideoLab = { navController.navigate(Routes.VIDEO_LAB) },
                    onOpenHistory = { navController.navigate(Routes.HISTORY) }
                )
            }
            composable(Routes.LIVE) {
                val vm: LiveCameraViewModel = viewModel(
                    factory = vmFactory { LiveCameraViewModel(sessionRepository) }
                )
                LiveCameraScreen(viewModel = vm, settingsRepository = settingsRepository)
            }
            composable(Routes.VIDEO_LAB) {
                VideoLabScreen()
            }
            composable(Routes.EXPLORER) {
                ExplorerScreen(onOpenLive = { navController.navigate(Routes.LIVE) })
            }
            composable(
                route = Routes.DETAILS,
                arguments = listOf(navArgument("trackId") { type = NavType.IntType })
            ) { entry ->
                VehicleDetailsScreen(trackId = entry.arguments?.getInt("trackId") ?: -1)
            }
            composable(Routes.HISTORY) {
                val vm: HistoryViewModel = viewModel(
                    factory = vmFactory { HistoryViewModel(sessionRepository) }
                )
                HistoryScreen(viewModel = vm)
            }
            composable(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(
                    factory = vmFactory { SettingsViewModel(settingsRepository, sessionRepository) }
                )
                SettingsScreen(viewModel = vm)
            }
        }
    }
}
