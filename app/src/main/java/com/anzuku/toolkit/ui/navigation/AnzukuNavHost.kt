package com.anzuku.toolkit.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.anzuku.toolkit.ui.screens.advanced.AdvancedScreen
import com.anzuku.toolkit.ui.screens.debloat.DebloatScreen
import com.anzuku.toolkit.ui.screens.kernelsu.KernelSuScreen
import com.anzuku.toolkit.ui.screens.optimize.OptimizeScreen
import com.anzuku.toolkit.ui.screens.shizuku.ShizukuScreen
import com.anzuku.toolkit.ui.screens.terminal.TerminalScreen

/**
 * Main navigation host across all 6 Anzuku feature tabs.
 * Automatically returns to Shizuku if the dynamic KernelSU tab becomes unavailable.
 */
@Composable
fun AnzukuNavHost(
    navController: NavHostController,
    currentRoute: String?,
    isKernelSuVisible: Boolean,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(isKernelSuVisible, currentRoute) {
        if (!isKernelSuVisible && currentRoute == AnzukuDestination.KernelSu.route) {
            navController.navigate(AnzukuDestination.Shizuku.route) {
                popUpTo(AnzukuDestination.KernelSu.route) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = AnzukuDestination.Shizuku.route,
        modifier = modifier,
        enterTransition = { fadeIn(animationSpec = tween(180)) },
        exitTransition = { fadeOut(animationSpec = tween(140)) },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable(route = AnzukuDestination.Shizuku.route) {
            ShizukuScreen()
        }

        composable(route = AnzukuDestination.Debloat.route) {
            DebloatScreen()
        }

        composable(route = AnzukuDestination.KernelSu.route) {
            KernelSuScreen()
        }

        composable(route = AnzukuDestination.Optimize.route) {
            OptimizeScreen()
        }

        composable(route = AnzukuDestination.Advanced.route) {
            AdvancedScreen()
        }

        composable(route = AnzukuDestination.Terminal.route) {
            TerminalScreen()
        }
    }
}
