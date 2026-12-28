package com.pilsacoach.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pilsacoach.app.ui.analytics.AnalyticsScreen
import com.pilsacoach.app.ui.practice.PracticePrototypeScreen
import com.pilsacoach.app.ui.settings.SettingsScreen

object NavRoutes {
    const val PRACTICE_PROTOTYPE = "practice_prototype"
    const val PRACTICE_WITH_FOCUS = "practice_prototype?focusStructure={focusStructure}"
    const val ANALYTICS = "analytics"
    const val SETTINGS = "settings"

    fun practiceRoute(focusStructure: String? = null): String =
        if (focusStructure != null) {
            "$PRACTICE_PROTOTYPE?focusStructure=$focusStructure"
        } else {
            PRACTICE_PROTOTYPE
        }
}

@Composable
fun PilsaNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = NavRoutes.PRACTICE_WITH_FOCUS,
    ) {
        composable(
            route = NavRoutes.PRACTICE_WITH_FOCUS,
            arguments = listOf(
                navArgument("focusStructure") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            PracticePrototypeScreen(
                onOpenAnalytics = { navController.navigate(NavRoutes.ANALYTICS) },
                onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) },
            )
        }
        composable(NavRoutes.ANALYTICS) {
            AnalyticsScreen(
                onNavigateBack = { navController.popBackStack() },
                onPracticeStructure = { structure ->
                    navController.navigate(NavRoutes.practiceRoute(structure.name)) {
                        popUpTo(NavRoutes.PRACTICE_WITH_FOCUS) { inclusive = true }
                    }
                },
            )
        }
        composable(NavRoutes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}
