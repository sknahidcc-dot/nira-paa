package com.nira.assistant.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nira.assistant.ui.NiraViewModel
import com.nira.assistant.ui.screens.AboutScreen
import com.nira.assistant.ui.screens.HistoryScreen
import com.nira.assistant.ui.screens.MainAssistantScreen
import com.nira.assistant.ui.screens.MemoryScreen
import com.nira.assistant.ui.screens.OnboardingScreen
import com.nira.assistant.ui.screens.PermissionsGuideScreen
import com.nira.assistant.ui.screens.PrivacySecurityScreen
import com.nira.assistant.ui.screens.ProviderSettingsScreen
import com.nira.assistant.ui.screens.SettingsHubScreen
import com.nira.assistant.ui.screens.SplashScreen
import com.nira.assistant.ui.screens.VoiceSettingsScreen

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val MAIN = "main"
    const val HISTORY = "history"
    const val MEMORY = "memory"
    const val SETTINGS_HUB = "settings_hub"
    const val PROVIDERS = "providers"
    const val VOICE = "voice"
    const val PERMISSIONS = "permissions"
    const val PRIVACY = "privacy"
    const val ABOUT = "about"
}

@Composable
fun NiraNavHost(viewModel: NiraViewModel) {
    val navController = rememberNavController()
    val settings by viewModel.settings.collectAsState()

    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onboardingCompleted = settings.onboardingCompleted,
                onNavigateNext = { done ->
                    navController.navigate(if (done) Routes.MAIN else Routes.ONBOARDING) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                viewModel = viewModel,
                onFinish = {
                    navController.navigate(Routes.MAIN) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.MAIN) {
            MainAssistantScreen(
                viewModel = viewModel,
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenMemory = { navController.navigate(Routes.MEMORY) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS_HUB) }
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onConversationOpened = {
                    navController.popBackStack(Routes.MAIN, inclusive = false)
                }
            )
        }
        composable(Routes.MEMORY) {
            MemoryScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SETTINGS_HUB) {
            SettingsHubScreen(
                onBack = { navController.popBackStack() },
                onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                onOpenVoice = { navController.navigate(Routes.VOICE) },
                onOpenPermissions = { navController.navigate(Routes.PERMISSIONS) },
                onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) }
            )
        }
        composable(Routes.PROVIDERS) {
            ProviderSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(Routes.VOICE) {
            VoiceSettingsScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(Routes.PERMISSIONS) {
            PermissionsGuideScreen(viewModel = viewModel, onBack = { navController.popBackStack() })
        }
        composable(Routes.PRIVACY) {
            PrivacySecurityScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
