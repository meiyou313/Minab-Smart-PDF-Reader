package com.minab.smartpdf.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.minab.smartpdf.core.UriRouteCodec
import com.minab.smartpdf.ui.screens.flashcards.FlashcardsScreen
import com.minab.smartpdf.ui.screens.library.LibraryScreen
import com.minab.smartpdf.ui.screens.logs.BugLogScreen
import com.minab.smartpdf.ui.screens.onboarding.OnboardingScreen
import com.minab.smartpdf.ui.screens.providers.ProvidersScreen
import com.minab.smartpdf.ui.screens.reader.ReaderScreen
import com.minab.smartpdf.ui.screens.settings.AboutScreen
import com.minab.smartpdf.ui.screens.settings.SelectionMenuManagerScreen
import com.minab.smartpdf.ui.screens.settings.SettingsScreen
import kotlinx.coroutines.flow.SharedFlow

object Routes {
    const val ONBOARDING = "onboarding"
    const val LIBRARY = "library"
    const val READER = "reader/{uri}"
    const val FLASHCARDS = "flashcards"
    const val PROVIDERS = "providers"
    const val SETTINGS = "settings"
    const val SELECTION_MENU = "selection_menu"
    const val ABOUT = "about"
    const val LOGS = "logs"

    fun reader(uriString: String): String = "reader/${UriRouteCodec.encode(uriString)}"
}

@Composable
fun MinabNavGraph(
    navController: NavHostController,
    startDestination: String,
    externalPdfUri: String?,
    onExternalPdfHandled: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    volumeKeyEvents: SharedFlow<Int>
) {
    LaunchedEffect(externalPdfUri) {
        if (!externalPdfUri.isNullOrBlank()) {
            navController.navigate(Routes.reader(externalPdfUri)) {
                launchSingleTop = true
            }
            onExternalPdfHandled()
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onFinishToLibrary = {
                    onCompleteOnboarding()
                    navController.navigate(Routes.LIBRARY) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                },
                onFinishToProviders = {
                    onCompleteOnboarding()
                    navController.navigate(Routes.LIBRARY) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                    navController.navigate(Routes.PROVIDERS)
                }
            )
        }

        composable(Routes.LIBRARY) {
            LibraryScreen(
                onOpenDocument = { uri -> navController.navigate(Routes.reader(uri)) },
                onOpenFlashcards = { navController.navigate(Routes.FLASHCARDS) },
                onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(
            route = Routes.READER,
            arguments = listOf(navArgument("uri") { type = NavType.StringType })
        ) {
            ReaderScreen(
                onBack = { navController.popBackStack() },
                onOpenLogs = { navController.navigate(Routes.LOGS) },
                volumeKeyEvents = volumeKeyEvents
            )
        }

        composable(Routes.FLASHCARDS) {
            FlashcardsScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.PROVIDERS) {
            ProvidersScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenSelectionMenuManager = { navController.navigate(Routes.SELECTION_MENU) },
                onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                onOpenLogs = { navController.navigate(Routes.LOGS) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) }
            )
        }

        composable(Routes.SELECTION_MENU) {
            SelectionMenuManagerScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.ABOUT) {
            AboutScreen(
                onBack = { navController.popBackStack() },
                onOpenLogs = { navController.navigate(Routes.LOGS) }
            )
        }

        composable(Routes.LOGS) {
            BugLogScreen(onBack = { navController.popBackStack() })
        }
    }
}
