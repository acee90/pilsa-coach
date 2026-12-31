package com.pilsacoach.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pilsacoach.app.core.database.UserPreferencesRepository
import com.pilsacoach.app.ui.analytics.AnalyticsScreen
import com.pilsacoach.app.ui.analytics.DailyRecordScreen
import com.pilsacoach.app.ui.analytics.RewritePracticeScreen
import com.pilsacoach.app.ui.customtext.CustomTextScreen
import com.pilsacoach.app.ui.home.HomeScreen
import com.pilsacoach.app.ui.onboarding.OnboardingScreen
import com.pilsacoach.app.ui.practice.PracticePrototypeScreen
import com.pilsacoach.app.ui.practice.PracticeSessionScreen
import com.pilsacoach.app.ui.report.SessionReportScreen
import com.pilsacoach.app.ui.settings.SettingsScreen
import com.pilsacoach.app.ui.theme.CanvasPaper
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

object NavRoutes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val PRACTICE_SESSION = "practice/{sessionId}"
    const val REPORT = "report/{sessionId}"
    const val PRACTICE_SANDBOX = "practice_sandbox"
    const val PRACTICE_SANDBOX_WITH_FOCUS = "practice_sandbox?focusStructure={focusStructure}"
    const val ANALYTICS = "analytics"
    const val DAY_RECORD = "day_record/{epochDay}"
    const val REWRITE = "rewrite?attemptIds={attemptIds}"
    const val CUSTOM_TEXT_LIST = "custom_text_list"
    const val SETTINGS = "settings"

    fun practiceSessionRoute(sessionId: Long): String = "practice/$sessionId"

    fun reportRoute(sessionId: Long): String = "report/$sessionId"

    fun dayRecordRoute(epochDay: Long): String = "day_record/$epochDay"

    fun rewriteRoute(attemptIds: List<Long>): String = "rewrite?attemptIds=${attemptIds.joinToString(",")}"

    fun practiceSandboxRoute(focusStructure: String? = null): String =
        if (focusStructure != null) {
            "$PRACTICE_SANDBOX?focusStructure=$focusStructure"
        } else {
            PRACTICE_SANDBOX
        }
}

@HiltViewModel
class AppStartViewModel @Inject constructor(
    preferencesRepository: UserPreferencesRepository,
) : ViewModel() {
    private val _onboardingCompleted = MutableStateFlow<Boolean?>(null)
    val onboardingCompleted: StateFlow<Boolean?> = _onboardingCompleted.asStateFlow()

    init {
        viewModelScope.launch {
            _onboardingCompleted.value = preferencesRepository.preferences.first().onboardingCompleted
        }
    }
}

@Composable
fun PilsaNavHost(
    startViewModel: AppStartViewModel = hiltViewModel(),
) {
    val onboardingCompleted by startViewModel.onboardingCompleted.collectAsStateWithLifecycle()
    val startDestination = when (onboardingCompleted) {
        null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CanvasPaper),
            )
            return
        }
        true -> NavRoutes.HOME
        false -> NavRoutes.ONBOARDING
    }

    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable(NavRoutes.ONBOARDING) {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(NavRoutes.HOME) {
                        popUpTo(NavRoutes.ONBOARDING) { inclusive = true }
                    }
                },
                onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) },
            )
        }
        composable(NavRoutes.HOME) {
            HomeScreen(
                onOpenSession = { sessionId ->
                    navController.navigate(NavRoutes.practiceSessionRoute(sessionId))
                },
                onOpenAnalytics = { navController.navigate(NavRoutes.ANALYTICS) },
                onOpenDayRecord = { epochDay ->
                    navController.navigate(NavRoutes.dayRecordRoute(epochDay))
                },
                onOpenCustomTexts = { navController.navigate(NavRoutes.CUSTOM_TEXT_LIST) },
                onOpenSandbox = { navController.navigate(NavRoutes.practiceSandboxRoute()) },
                onOpenSettings = { navController.navigate(NavRoutes.SETTINGS) },
            )
        }
        composable(
            route = NavRoutes.PRACTICE_SESSION,
            arguments = listOf(
                navArgument("sessionId") {
                    type = NavType.LongType
                },
            ),
        ) {
            PracticeSessionScreen(
                onExitToHome = {
                    val popped = navController.popBackStack(NavRoutes.HOME, inclusive = false)
                    if (!popped) {
                        navController.navigate(NavRoutes.HOME) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                },
                onSessionCompleted = { sessionId ->
                    navController.navigate(NavRoutes.reportRoute(sessionId)) {
                        popUpTo(NavRoutes.PRACTICE_SESSION) { inclusive = true }
                    }
                },
            )
        }
        composable(
            route = NavRoutes.REPORT,
            arguments = listOf(
                navArgument("sessionId") {
                    type = NavType.LongType
                },
            ),
        ) {
            SessionReportScreen(
                onGoHome = {
                    navController.navigate(NavRoutes.HOME) {
                        popUpTo(NavRoutes.HOME) { inclusive = true }
                    }
                },
                onOpenAnalytics = { navController.navigate(NavRoutes.ANALYTICS) },
            )
        }
        composable(
            route = NavRoutes.PRACTICE_SANDBOX_WITH_FOCUS,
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
                onOpenSession = { sessionId ->
                    navController.navigate(NavRoutes.practiceSessionRoute(sessionId))
                },
                onOpenDayRecord = { epochDay ->
                    navController.navigate(NavRoutes.dayRecordRoute(epochDay))
                },
            )
        }
        composable(
            route = NavRoutes.DAY_RECORD,
            arguments = listOf(
                navArgument("epochDay") {
                    type = NavType.LongType
                },
            ),
        ) {
            DailyRecordScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenReport = { sessionId ->
                    navController.navigate(NavRoutes.reportRoute(sessionId))
                },
                onStartRewrite = { ids ->
                    if (ids.isNotEmpty()) {
                        navController.navigate(NavRoutes.rewriteRoute(ids))
                    }
                },
            )
        }
        composable(
            route = NavRoutes.REWRITE,
            arguments = listOf(
                navArgument("attemptIds") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) {
            RewritePracticeScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(NavRoutes.CUSTOM_TEXT_LIST) {
            CustomTextScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenSession = { sessionId ->
                    navController.navigate(NavRoutes.practiceSessionRoute(sessionId))
                },
            )
        }
        composable(NavRoutes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onRetakeDiagnostic = {
                    navController.navigate(NavRoutes.ONBOARDING) {
                        launchSingleTop = true
                    }
                },
            )
        }
    }
}
