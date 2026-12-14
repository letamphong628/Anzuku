package com.anzuku.toolkit.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.anzuku.toolkit.R

/**
 * Top-level navigation destinations for Anzuku.
 * Displays 6 tabs when Root/Temp Root is detected, and dynamically hides KernelSU (5 tabs) otherwise.
 */
enum class AnzukuDestination(
    val route: String,
    @StringRes val labelRes: Int,
    @StringRes val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val requiresRoot: Boolean = false
) {
    Shizuku(
        route = "shizuku",
        labelRes = R.string.nav_shizuku,
        titleRes = R.string.title_shizuku,
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        requiresRoot = false
    ),
    Debloat(
        route = "debloat",
        labelRes = R.string.nav_debloat,
        titleRes = R.string.title_debloat,
        selectedIcon = Icons.Rounded.DeleteSweep,
        unselectedIcon = Icons.Outlined.DeleteSweep,
        requiresRoot = false
    ),
    KernelSu(
        route = "kernelsu",
        labelRes = R.string.nav_kernelsu,
        titleRes = R.string.title_kernelsu,
        selectedIcon = Icons.Rounded.Memory,
        unselectedIcon = Icons.Outlined.Memory,
        requiresRoot = true
    ),
    Optimize(
        route = "optimize",
        labelRes = R.string.nav_optimize,
        titleRes = R.string.title_optimize,
        selectedIcon = Icons.Rounded.Speed,
        unselectedIcon = Icons.Outlined.Speed,
        requiresRoot = false
    ),
    Advanced(
        route = "advanced",
        labelRes = R.string.nav_advanced,
        titleRes = R.string.title_advanced,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        requiresRoot = false
    ),
    Terminal(
        route = "terminal",
        labelRes = R.string.nav_terminal,
        titleRes = R.string.title_terminal,
        selectedIcon = Icons.Rounded.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        requiresRoot = false
    );

    companion object {
        fun visibleTabs(hasRootAccess: Boolean): List<AnzukuDestination> {
            return if (hasRootAccess) {
                entries
            } else {
                entries.filterNot { it.requiresRoot }
            }
        }
    }
}
