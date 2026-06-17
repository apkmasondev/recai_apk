package com.example.recai.presentation.common

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.recai.presentation.library.LibraryScreen
import com.example.recai.presentation.library.DetailScreen
import com.example.recai.presentation.recording.RecordingScreen

@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = "recording") {
        composable("recording") {
            RecordingScreen(
                onNavigateToLibrary = { navController.navigate("library") }
            )
        }
        composable("library") {
            LibraryScreen(
                onBackToRecord = { navController.popBackStack() },
                onRecordingClick = { id -> navController.navigate("detail/$id") },
                onSettingsClick = { navController.navigate("settings") }
            )
        }
        composable("settings") {
            com.example.recai.presentation.settings.SettingsScreen(
                onBack = { navController.popBackStack() },
                onNavigateToTagsSettings = { navController.navigate("tags_settings") }
            )
        }
        composable("tags_settings") {
            com.example.recai.presentation.settings.TagsSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(
            route = "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getLong("id") ?: 0L
            DetailScreen(
                recordingId = id,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
