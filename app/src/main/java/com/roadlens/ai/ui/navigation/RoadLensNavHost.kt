package com.roadlens.ai.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.roadlens.ai.feature.camera.CameraScreen
import com.roadlens.ai.feature.history.HistoryScreen
import com.roadlens.ai.feature.home.HomeScreen
import com.roadlens.ai.feature.settings.SettingsScreen
import com.roadlens.ai.feature.vehicles.VehicleDetailsScreen
import com.roadlens.ai.feature.vehicles.VehicleExplorerScreen
import com.roadlens.ai.feature.video.VideoLabScreen

object RoadLensRoutes {
    const val HOME = "home"
    const val CAMERA = "camera"
    const val VIDEO_LAB = "video_lab"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val VEHICLES = "vehicles/{sessionId}"
    const val VEHICLE_DETAILS = "vehicle/{sessionId}/{trackId}"

    fun vehicles(sessionId: String) = "vehicles/$sessionId"
    fun vehicleDetails(sessionId: String, trackId: Int) = "vehicle/$sessionId/$trackId"
}

@Composable
fun RoadLensNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = RoadLensRoutes.HOME) {
        composable(RoadLensRoutes.HOME) {
            HomeScreen(
                onLiveDetection = { navController.navigate(RoadLensRoutes.CAMERA) },
                onAnalyseVideo = { navController.navigate(RoadLensRoutes.VIDEO_LAB) },
                onSessions = { navController.navigate(RoadLensRoutes.HISTORY) },
                onSettings = { navController.navigate(RoadLensRoutes.SETTINGS) },
                onOpenSession = { id -> navController.navigate(RoadLensRoutes.vehicles(id)) },
            )
        }

        composable(RoadLensRoutes.CAMERA) {
            CameraScreen(
                onBack = { navController.popBackStack() },
                onSessionSaved = { id ->
                    navController.navigate(RoadLensRoutes.vehicles(id)) {
                        popUpTo(RoadLensRoutes.HOME)
                    }
                },
            )
        }

        composable(RoadLensRoutes.VIDEO_LAB) {
            VideoLabScreen(
                onBack = { navController.popBackStack() },
                onOpenSession = { id -> navController.navigate(RoadLensRoutes.vehicles(id)) },
            )
        }

        composable(RoadLensRoutes.HISTORY) {
            HistoryScreen(
                onBack = { navController.popBackStack() },
                onOpenSession = { id -> navController.navigate(RoadLensRoutes.vehicles(id)) },
            )
        }

        composable(RoadLensRoutes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = RoadLensRoutes.VEHICLES,
            arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
        ) { entry ->
            val sessionId = entry.arguments?.getString("sessionId").orEmpty()
            VehicleExplorerScreen(
                sessionId = sessionId,
                onBack = { navController.popBackStack() },
                onOpenVehicle = { trackId ->
                    navController.navigate(RoadLensRoutes.vehicleDetails(sessionId, trackId))
                },
            )
        }

        composable(
            route = RoadLensRoutes.VEHICLE_DETAILS,
            arguments = listOf(
                navArgument("sessionId") { type = NavType.StringType },
                navArgument("trackId") { type = NavType.IntType },
            ),
        ) { entry ->
            VehicleDetailsScreen(
                sessionId = entry.arguments?.getString("sessionId").orEmpty(),
                trackId = entry.arguments?.getInt("trackId") ?: -1,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
