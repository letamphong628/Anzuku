package com.anzuku.toolkit.ui.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.anzuku.toolkit.core.locale.LocaleManager
import com.anzuku.toolkit.ui.components.TermsOfServiceDialog
import com.anzuku.toolkit.ui.components.ThemePickerSheet
import com.anzuku.toolkit.ui.navigation.AnzukuBottomBar
import com.anzuku.toolkit.ui.navigation.AnzukuDestination
import com.anzuku.toolkit.ui.navigation.AnzukuNavHost
import com.anzuku.toolkit.ui.navigation.AnzukuTopBar
import com.anzuku.toolkit.ui.theme.AnzukuTheme

/**
 * Root Compose shell hosting TopAppBar, NavHost, dynamic 5/6-tab BottomNavigationBar, and ThemePickerSheet.
 */
@Composable
fun AnzukuApp(
    viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(LocalContext.current))
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    var showThemeSheet by rememberSaveable { mutableStateOf(false) }
    val currentLanguage = remember(context.resources.configuration) {
        LocaleManager.getCurrentLanguage(context)
    }

    val visibleDestinations = remember(uiState.isKernelSuVisible) {
        AnzukuDestination.visibleTabs(hasRootAccess = uiState.isKernelSuVisible)
    }

    AnzukuTheme(themeSettings = uiState.themeSettings) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                AnzukuTopBar(
                    currentLanguage = currentLanguage,
                    privilegeMode = uiState.privilegeMode,
                    isCheckingPrivilege = uiState.isCheckingPrivilege,
                    onToggleLanguage = { LocaleManager.toggleLanguage(context) },
                    onOpenThemeSheet = { showThemeSheet = true },
                    onPrivilegeBadgeClick = { viewModel.refreshPrivileges() }
                )
            },
            bottomBar = {
                AnzukuBottomBar(
                    destinations = visibleDestinations,
                    currentRoute = currentRoute,
                    onNavigate = { destination ->
                        navController.navigate(destination.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        ) { innerPadding ->
            AnzukuNavHost(
                navController = navController,
                currentRoute = currentRoute,
                isKernelSuVisible = uiState.isKernelSuVisible,
                modifier = Modifier.padding(innerPadding)
            )
        }

        if (showThemeSheet) {
            ThemePickerSheet(
                themeSettings = uiState.themeSettings,
                onSelectThemeMode = viewModel::setThemeMode,
                onToggleDynamicColor = viewModel::setDynamicColor,
                onDismiss = { showThemeSheet = false }
            )
        }

        if (uiState.tosState == TosAcceptanceState.REQUIRED) {
            TermsOfServiceDialog(
                requireAcceptance = true,
                currentLanguage = currentLanguage,
                onSelectLanguage = { LocaleManager.setLanguage(it) },
                onAccept = viewModel::acceptTermsOfService,
                onDismiss = {}
            )
        }
    }
}
