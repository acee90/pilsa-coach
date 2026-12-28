package com.pilsacoach.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pilsacoach.app.ui.practice.PracticePrototypeScreen
import com.pilsacoach.app.ui.settings.SettingsScreen

object NavRoutes {
    const val PRACTICE_PROTOTYPE = "practice_prototype"
    const val SETTINGS = "settings"
}

@Composable
fun PilsaNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = NavRoutes.PRACTICE_PROTOTYPE,
    ) {
        composable(NavRoutes.PRACTICE_PROTOTYPE) {
            PracticePrototypeScreen(
                onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) },
            )
        }
        composable(NavRoutes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}
