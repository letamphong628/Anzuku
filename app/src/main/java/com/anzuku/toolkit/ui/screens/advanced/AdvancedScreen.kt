package com.anzuku.toolkit.ui.screens.advanced

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anzuku.toolkit.BuildConfig
import com.anzuku.toolkit.R
import com.anzuku.toolkit.core.locale.AppLanguage
import com.anzuku.toolkit.core.locale.LocaleManager
import com.anzuku.toolkit.domain.model.AnimationScales
import com.anzuku.toolkit.domain.model.AppChoiceItem
import com.anzuku.toolkit.domain.model.AppOpEntry
import com.anzuku.toolkit.domain.model.AppOpMode
import com.anzuku.toolkit.domain.model.AppThemeMode
import com.anzuku.toolkit.domain.model.CpuPolicyInfo
import com.anzuku.toolkit.domain.model.DisplayDensityInfo
import com.anzuku.toolkit.domain.model.GamingAction
import com.anzuku.toolkit.domain.model.ManagedAppOp
import com.anzuku.toolkit.domain.model.RefreshRateInfo
import com.anzuku.toolkit.domain.model.ZramInfo
import com.anzuku.toolkit.ui.components.AppIconImage
import com.anzuku.toolkit.ui.components.TermsOfServiceDialog
import java.util.Locale
import kotlin.math.roundToInt

private data class PendingAdvancedConfirmation(
    val commandPreview: String,
    val onConfirm: () -> Unit
)

/**
 * Tab 5: Advanced system tweaks separated into Shizuku (Non-Root) and Root sections.
 * Every sensitive modification or reset requires explicit dialog confirmation.
 */
@Composable
fun AdvancedScreen(
    modifier: Modifier = Modifier,
    viewModel: AdvancedViewModel = viewModel(factory = AdvancedViewModel.Factory(LocalContext.current))
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentLanguage = remember(context.resources.configuration) {
        LocaleManager.getCurrentLanguage(context)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                AdvancedUiEvent.Applied -> context.getString(R.string.adv_msg_success)
                is AdvancedUiEvent.Failed -> context.getString(R.string.adv_msg_failed, event.reason)
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    AdvancedScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onResetAllShizuku = viewModel::resetAllShizukuTweaks,
        onApplyDpi = viewModel::applyDpi,
        onResetDpi = viewModel::resetDpi,
        onApplyAnimationScales = viewModel::applyAnimationScales,
        onResetAnimationScales = viewModel::resetAnimationScales,
        onApplyRefreshRate = viewModel::applyLockedRefreshRate,
        onResetRefreshRate = viewModel::resetRefreshRate,
        onSelectAppForOps = viewModel::selectAppForOps,
        onSetAppOp = viewModel::setAppOp,
        onResetSelectedAppOps = viewModel::resetSelectedAppOps,
        onSetCpuGovernor = viewModel::setCpuGovernor,
        onResetCpuGovernors = viewModel::resetCpuGovernors,
        onPropKeyChange = viewModel::updatePropKey,
        onPropValueChange = viewModel::updatePropValue,
        onReadProp = viewModel::readProp,
        onApplyProp = viewModel::applyProp,
        onResetProp = viewModel::resetProp,
        onApplySwappiness = viewModel::applySwappiness,
        onResetSwappiness = viewModel::resetSwappiness,
        currentLanguage = currentLanguage,
        versionName = BuildConfig.VERSION_NAME,
        onSelectLanguage = { LocaleManager.setLanguage(it) },
        onSelectThemeMode = viewModel::setThemeMode,
        onToggleDynamicColor = viewModel::setDynamicColor,
        onApplyResolutionScale = viewModel::applyResolutionScale,
        onResetResolution = viewModel::resetResolution,
        onRequestGamingAction = viewModel::requestGamingAction,
        onConfirmGamingAction = viewModel::confirmGamingAction,
        onDismissGamingConfirm = viewModel::dismissGamingConfirm,
        modifier = modifier
    )
}

@Composable
internal fun AdvancedScreenContent(
    uiState: AdvancedUiState,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onResetAllShizuku: () -> Unit = {},
    onApplyDpi: (Int) -> Unit = {},
    onResetDpi: () -> Unit = {},
    onApplyAnimationScales: (AnimationScales) -> Unit = {},
    onResetAnimationScales: () -> Unit = {},
    onApplyRefreshRate: (Float, Boolean) -> Unit = { _, _ -> },
    onResetRefreshRate: () -> Unit = {},
    onSelectAppForOps: (AppChoiceItem) -> Unit = {},
    onSetAppOp: (ManagedAppOp, AppOpMode) -> Unit = { _, _ -> },
    onResetSelectedAppOps: () -> Unit = {},
    onSetCpuGovernor: (CpuPolicyInfo, String) -> Unit = { _, _ -> },
    onResetCpuGovernors: () -> Unit = {},
    onPropKeyChange: (String) -> Unit = {},
    onPropValueChange: (String) -> Unit = {},
    onReadProp: () -> Unit = {},
    onApplyProp: () -> Unit = {},
    onResetProp: () -> Unit = {},
    onApplySwappiness: (Int) -> Unit = {},
    onResetSwappiness: () -> Unit = {},
    currentLanguage: AppLanguage = AppLanguage.VI,
    versionName: String = "r1.2",
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onApplyResolutionScale: (Int) -> Unit = {},
    onResetResolution: () -> Unit = {},
    onRequestGamingAction: (GamingAction) -> Unit = {},
    onConfirmGamingAction: () -> Unit = {},
    onDismissGamingConfirm: () -> Unit = {}
) {
    var pendingConfirm by remember { mutableStateOf<PendingAdvancedConfirmation?>(null) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showGamingSheet by rememberSaveable { mutableStateOf(false) }
    var showTerms by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val githubUrl = stringResource(R.string.about_github_url)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (uiState.isLoading || uiState.isExecuting) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // =================================================================
            // SECTION 0: APP PREFERENCES + GAMING OPTIMIZATION (BETA)
            // =================================================================
            SectionTitle(text = stringResource(R.string.adv_section_app_prefs))
            AppPreferencesCard(
                currentLanguage = currentLanguage,
                themeSettings = uiState.themeSettings,
                onSelectLanguage = onSelectLanguage,
                onSelectThemeMode = onSelectThemeMode,
                onToggleDynamicColor = onToggleDynamicColor
            )
            GamingEntryCard(
                state = uiState.gamingState,
                enabled = uiState.hasShizukuOrRoot,
                onOpen = { showGamingSheet = true }
            )

            SectionTitle(text = stringResource(R.string.adv_section_display))
            DisplayResolutionCard(
                info = uiState.resolutionInfo,
                physicalDensity = uiState.densityInfo.physicalDensity,
                enabled = uiState.hasShizukuOrRoot && !uiState.isExecuting,
                onApply = { percent ->
                    val res = uiState.resolutionInfo
                    val preview = if (percent >= 100 || !res.isAvailable) {
                        "wm size reset && wm density reset"
                    } else {
                        val w = (res.physicalWidth * percent / 100f).roundToInt().let { it - it % 2 }
                        val h = (res.physicalHeight * percent / 100f).roundToInt().let { it - it % 2 }
                        val dpi = (uiState.densityInfo.physicalDensity * percent / 100f).roundToInt()
                        "wm size ${w}x$h && wm density $dpi"
                    }
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = preview,
                        onConfirm = { onApplyResolutionScale(percent) }
                    )
                },
                onReset = {
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = "wm size reset && wm density reset",
                        onConfirm = onResetResolution
                    )
                }
            )

            // =================================================================
            // SECTION 1: SHIZUKU (NON-ROOT)
            // =================================================================
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.adv_section_shizuku),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = {
                        pendingConfirm = PendingAdvancedConfirmation(
                            commandPreview = "wm density reset && settings put global *_animation_scale 1.0 && settings delete system peak_refresh_rate",
                            onConfirm = onResetAllShizuku
                        )
                    },
                    enabled = uiState.hasShizukuOrRoot && !uiState.isExecuting
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.adv_btn_reset_all_shizuku),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (!uiState.hasShizukuOrRoot) {
                LockedBanner(
                    icon = Icons.Rounded.WarningAmber,
                    title = stringResource(R.string.debloat_privilege_warning_title),
                    body = stringResource(R.string.adv_shizuku_locked_msg),
                    tint = MaterialTheme.colorScheme.error
                )
            }

            DisplayDensityCard(
                info = uiState.densityInfo,
                enabled = uiState.hasShizukuOrRoot && !uiState.isExecuting,
                onApply = { dpi ->
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = "wm density $dpi",
                        onConfirm = { onApplyDpi(dpi) }
                    )
                },
                onReset = {
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = "wm density reset",
                        onConfirm = onResetDpi
                    )
                }
            )

            AnimationScalesCard(
                scales = uiState.animationScales,
                enabled = uiState.hasShizukuOrRoot && !uiState.isExecuting,
                onApply = { newScales ->
                    val w = formatScaleLabel(newScales.windowScale)
                    val t = formatScaleLabel(newScales.transitionScale)
                    val a = formatScaleLabel(newScales.animatorScale)
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = "settings put global window_animation_scale $w && " +
                            "transition_animation_scale $t && animator_duration_scale $a",
                        onConfirm = { onApplyAnimationScales(newScales) }
                    )
                },
                onReset = {
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = "settings put global window/transition/animator_scale 1.0",
                        onConfirm = onResetAnimationScales
                    )
                }
            )

            RefreshRateCard(
                info = uiState.refreshRateInfo,
                enabled = uiState.hasShizukuOrRoot && !uiState.isExecuting,
                onApplyRate = { hz, lock ->
                    val hzText = String.format(Locale.US, "%.1f", hz)
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = if (lock) {
                            "settings put system peak_refresh_rate $hzText && settings put system min_refresh_rate $hzText"
                        } else {
                            "settings put system peak_refresh_rate $hzText"
                        },
                        onConfirm = { onApplyRefreshRate(hz, lock) }
                    )
                },
                onReset = {
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = "settings delete system peak_refresh_rate; settings delete system min_refresh_rate",
                        onConfirm = onResetRefreshRate
                    )
                }
            )

            AppOpsCard(
                selectedApp = uiState.selectedApp,
                entries = uiState.appOpsEntries,
                enabled = uiState.hasShizukuOrRoot && !uiState.isExecuting,
                onPickApp = { showAppPicker = true },
                onSetOp = { op, mode ->
                    val pkg = uiState.selectedApp?.packageName ?: return@AppOpsCard
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = "appops set $pkg ${op.opName} ${mode.cliValue}",
                        onConfirm = { onSetAppOp(op, mode) }
                    )
                },
                onResetApp = {
                    val pkg = uiState.selectedApp?.packageName ?: return@AppOpsCard
                    pendingConfirm = PendingAdvancedConfirmation(
                        commandPreview = "appops reset $pkg",
                        onConfirm = onResetSelectedAppOps
                    )
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // =================================================================
            // SECTION 2: ROOT ONLY
            // =================================================================
            Text(
                text = stringResource(R.string.adv_section_root),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )

            if (!uiState.hasRootAccess) {
                LockedBanner(
                    icon = Icons.Outlined.Lock,
                    title = stringResource(R.string.adv_root_locked_title),
                    body = stringResource(R.string.adv_root_locked_msg),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                CpuGovernorCard(
                    policies = uiState.cpuPolicies,
                    enabled = !uiState.isExecuting,
                    onSelectGovernor = { policy, governor ->
                        pendingConfirm = PendingAdvancedConfirmation(
                            commandPreview = "echo '$governor' > /sys/devices/system/cpu/cpufreq/${policy.policyName}/scaling_governor",
                            onConfirm = { onSetCpuGovernor(policy, governor) }
                        )
                    },
                    onReset = {
                        pendingConfirm = PendingAdvancedConfirmation(
                            commandPreview = "Restore initial CPU governors (${uiState.cpuPolicies.joinToString { "${it.policyName}=${it.initialGovernor}" }})",
                            onConfirm = onResetCpuGovernors
                        )
                    }
                )

                SystemPropertyCard(
                    keyInput = uiState.propKeyInput,
                    valueInput = uiState.propValueInput,
                    canResetProp = uiState.propKeyInput.trim() in uiState.originalPropValues,
                    enabled = !uiState.isExecuting,
                    onKeyChange = onPropKeyChange,
                    onValueChange = onPropValueChange,
                    onRead = onReadProp,
                    onApply = {
                        val k = uiState.propKeyInput.trim()
                        val v = uiState.propValueInput.trim()
                        if (k.isNotEmpty()) {
                            pendingConfirm = PendingAdvancedConfirmation(
                                commandPreview = "setprop '$k' '$v'",
                                onConfirm = onApplyProp
                            )
                        }
                    },
                    onReset = {
                        val k = uiState.propKeyInput.trim()
                        val orig = uiState.originalPropValues[k]
                        if (k.isNotEmpty() && orig != null) {
                            pendingConfirm = PendingAdvancedConfirmation(
                                commandPreview = "setprop '$k' '$orig'",
                                onConfirm = onResetProp
                            )
                        }
                    }
                )

                ZramSwappinessCard(
                    info = uiState.zramInfo,
                    enabled = !uiState.isExecuting,
                    onApplySwappiness = { value ->
                        pendingConfirm = PendingAdvancedConfirmation(
                            commandPreview = "sysctl -w vm.swappiness=$value",
                            onConfirm = { onApplySwappiness(value) }
                        )
                    },
                    onReset = {
                        val target = uiState.zramInfo.initialSwappiness ?: 60
                        pendingConfirm = PendingAdvancedConfirmation(
                            commandPreview = "sysctl -w vm.swappiness=$target",
                            onConfirm = onResetSwappiness
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // =================================================================
            // ABOUT ANZUKU R1 (bottom of the screen)
            // =================================================================
            AboutAnzukuCard(
                versionName = versionName,
                onOpenGithub = { runCatching { uriHandler.openUri(githubUrl) } },
                onOpenTerms = { showTerms = true }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showGamingSheet) {
        GamingOptimizationSheet(
            uiState = uiState,
            onAction = onRequestGamingAction,
            onDismiss = { showGamingSheet = false }
        )
    }

    uiState.pendingGamingConfirm?.let { pending ->
        GamingConfirmDialog(
            pending = pending,
            onConfirm = onConfirmGamingAction,
            onDismiss = onDismissGamingConfirm
        )
    }

    if (showTerms) {
        TermsOfServiceDialog(
            requireAcceptance = false,
            currentLanguage = currentLanguage,
            onSelectLanguage = onSelectLanguage,
            onAccept = { showTerms = false },
            onDismiss = { showTerms = false }
        )
    }

    pendingConfirm?.let { pending ->
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            title = { Text(text = stringResource(R.string.adv_confirm_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.adv_confirm_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Text(
                            text = pending.commandPreview,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirm = null
                        pending.onConfirm()
                    }
                ) {
                    Text(text = stringResource(R.string.debloat_action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }) {
                    Text(text = stringResource(R.string.debloat_action_cancel))
                }
            }
        )
    }

    if (showAppPicker) {
        AppPickerDialog(
            apps = uiState.appChoices,
            onDismiss = { showAppPicker = false },
            onSelect = { chosen ->
                showAppPicker = false
                onSelectAppForOps(chosen)
            }
        )
    }
}

@Composable
private fun DisplayDensityCard(
    info: DisplayDensityInfo,
    enabled: Boolean,
    onApply: (Int) -> Unit,
    onReset: () -> Unit
) {
    val baseDpi = if (info.activeDensity in 200..640) info.activeDensity else 420
    var targetDpi by remember(info.activeDensity) { mutableIntStateOf(baseDpi) }

    TweakCardShell(
        icon = Icons.Rounded.AspectRatio,
        title = stringResource(R.string.adv_dpi_title)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.adv_dpi_physical, info.physicalDensity),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (info.overrideDensity != null) {
                    stringResource(R.string.adv_dpi_override, info.overrideDensity)
                } else {
                    stringResource(R.string.adv_dpi_no_override)
                },
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = { targetDpi = (targetDpi - 20).coerceIn(200, 640) },
                enabled = enabled
            ) {
                Icon(imageVector = Icons.Rounded.Remove, contentDescription = null)
            }
            Slider(
                value = targetDpi.toFloat(),
                onValueChange = { targetDpi = it.roundToInt() },
                valueRange = 200f..640f,
                enabled = enabled,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { targetDpi = (targetDpi + 20).coerceIn(200, 640) },
                enabled = enabled
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
            }
        }

        Text(
            text = stringResource(R.string.adv_dpi_selected, targetDpi),
            style = MaterialTheme.typography.labelLarge
        )

        ApplyResetRow(
            enabled = enabled,
            onApply = { onApply(targetDpi) },
            onReset = onReset
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimationScalesCard(
    scales: AnimationScales,
    enabled: Boolean,
    onApply: (AnimationScales) -> Unit,
    onReset: () -> Unit
) {
    var windowScale by remember(scales.windowScale) { mutableFloatStateOf(scales.windowScale) }
    var transitionScale by remember(scales.transitionScale) { mutableFloatStateOf(scales.transitionScale) }
    var animatorScale by remember(scales.animatorScale) { mutableFloatStateOf(scales.animatorScale) }

    TweakCardShell(
        icon = Icons.Rounded.Animation,
        title = stringResource(R.string.adv_anim_title)
    ) {
        Text(
            text = stringResource(R.string.adv_anim_presets),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0f, 0.5f, 0.75f, 1.0f, 1.5f).forEach { preset ->
                val isMatch = kotlin.math.abs(windowScale - preset) < 0.05f &&
                    kotlin.math.abs(transitionScale - preset) < 0.05f &&
                    kotlin.math.abs(animatorScale - preset) < 0.05f
                FilterChip(
                    selected = isMatch,
                    onClick = {
                        windowScale = preset
                        transitionScale = preset
                        animatorScale = preset
                    },
                    enabled = enabled,
                    label = { Text(text = "${formatScaleLabel(preset)}x") }
                )
            }
        }

        ScaleSliderRow(
            label = stringResource(R.string.adv_anim_window),
            value = windowScale,
            enabled = enabled,
            onValueChange = { windowScale = it }
        )
        ScaleSliderRow(
            label = stringResource(R.string.adv_anim_transition),
            value = transitionScale,
            enabled = enabled,
            onValueChange = { transitionScale = it }
        )
        ScaleSliderRow(
            label = stringResource(R.string.adv_anim_animator),
            value = animatorScale,
            enabled = enabled,
            onValueChange = { animatorScale = it }
        )

        ApplyResetRow(
            enabled = enabled,
            onApply = {
                onApply(
                    AnimationScales(
                        windowScale = windowScale,
                        transitionScale = transitionScale,
                        animatorScale = animatorScale
                    )
                )
            },
            onReset = onReset
        )
    }
}

@Composable
private fun ScaleSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall)
            Text(
                text = "${formatScaleLabel(value)}x",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }
        Slider(
            value = value.coerceIn(0f, 2f),
            onValueChange = { raw ->
                val stepped = (raw * 4f).roundToInt() / 4f
                onValueChange(stepped)
            },
            valueRange = 0f..2f,
            steps = 7,
            enabled = enabled
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RefreshRateCard(
    info: RefreshRateInfo,
    enabled: Boolean,
    onApplyRate: (Float, Boolean) -> Unit,
    onReset: () -> Unit
) {
    var selectedRate by remember(info.peakRefreshRate, info.supportedRates) {
        mutableFloatStateOf(info.peakRefreshRate ?: info.supportedRates.maxOrNull() ?: 60f)
    }
    var lockRate by remember(info.peakRefreshRate, info.minRefreshRate) {
        mutableStateOf(info.minRefreshRate != null && info.minRefreshRate == info.peakRefreshRate)
    }

    TweakCardShell(
        icon = Icons.Rounded.Speed,
        title = stringResource(R.string.adv_refresh_title)
    ) {
        val peakText = info.peakRefreshRate?.let { "${it.roundToInt()} Hz" }
            ?: stringResource(R.string.adv_refresh_default)
        Text(
            text = stringResource(R.string.adv_refresh_current_peak, peakText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            info.supportedRates.forEach { rate ->
                FilterChip(
                    selected = kotlin.math.abs(selectedRate - rate) < 1f,
                    onClick = { selectedRate = rate },
                    enabled = enabled,
                    label = { Text(text = "${rate.roundToInt()} Hz") }
                )
            }
        }

        Text(
            text = stringResource(
                R.string.adv_fps_supported,
                info.supportedRates.joinToString(" / ") { "${it.roundToInt()}Hz" }
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.adv_fps_lock_title),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                )
                Text(
                    text = stringResource(R.string.adv_fps_lock_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = lockRate,
                onCheckedChange = { lockRate = it },
                enabled = enabled
            )
        }

        ApplyResetRow(
            enabled = enabled,
            onApply = { onApplyRate(selectedRate, lockRate) },
            onReset = onReset
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppOpsCard(
    selectedApp: AppChoiceItem?,
    entries: List<AppOpEntry>,
    enabled: Boolean,
    onPickApp: () -> Unit,
    onSetOp: (ManagedAppOp, AppOpMode) -> Unit,
    onResetApp: () -> Unit
) {
    TweakCardShell(
        icon = Icons.Rounded.AdminPanelSettings,
        title = stringResource(R.string.adv_appops_title)
    ) {
        Surface(
            onClick = onPickApp,
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedApp != null) {
                    AppIconImage(
                        packageName = selectedApp.packageName,
                        contentDescription = selectedApp.appName,
                        size = 38.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedApp.appName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedApp.packageName,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.adv_appops_no_app),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = stringResource(R.string.adv_appops_choose_app),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (selectedApp != null && entries.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = entry.op.opName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(
                                    text = entry.currentMode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppOpModeButton(
                                    label = stringResource(R.string.adv_appops_mode_allow),
                                    selected = entry.currentMode.equals("allow", ignoreCase = true),
                                    enabled = enabled,
                                    onClick = { onSetOp(entry.op, AppOpMode.ALLOW) }
                                )
                                AppOpModeButton(
                                    label = stringResource(R.string.adv_appops_mode_ignore),
                                    selected = entry.currentMode.equals("ignore", ignoreCase = true),
                                    enabled = enabled,
                                    onClick = { onSetOp(entry.op, AppOpMode.IGNORE) }
                                )
                                AppOpModeButton(
                                    label = stringResource(R.string.adv_appops_mode_default),
                                    selected = entry.currentMode.equals("default", ignoreCase = true),
                                    enabled = enabled,
                                    onClick = { onSetOp(entry.op, AppOpMode.DEFAULT) }
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onResetApp,
                enabled = enabled,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.adv_btn_reset))
            }
        }
    }
}

@Composable
private fun AppOpModeButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall
            )
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CpuGovernorCard(
    policies: List<CpuPolicyInfo>,
    enabled: Boolean,
    onSelectGovernor: (CpuPolicyInfo, String) -> Unit,
    onReset: () -> Unit
) {
    TweakCardShell(
        icon = Icons.Rounded.Memory,
        title = stringResource(R.string.adv_cpu_title)
    ) {
        if (policies.isEmpty()) {
            Text(
                text = stringResource(R.string.adv_cpu_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            policies.forEach { policy ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = policy.policyName,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace)
                        )
                        Text(
                            text = stringResource(R.string.adv_cpu_current, policy.currentGovernor),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        policy.availableGovernors.forEach { gov ->
                            FilterChip(
                                selected = gov == policy.currentGovernor,
                                onClick = { if (gov != policy.currentGovernor) onSelectGovernor(policy, gov) },
                                enabled = enabled,
                                label = { Text(text = gov, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onReset,
                enabled = enabled,
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.adv_btn_reset))
            }
        }
    }
}

@Composable
private fun SystemPropertyCard(
    keyInput: String,
    valueInput: String,
    canResetProp: Boolean,
    enabled: Boolean,
    onKeyChange: (String) -> Unit,
    onValueChange: (String) -> Unit,
    onRead: () -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit
) {
    TweakCardShell(
        icon = Icons.Rounded.Terminal,
        title = stringResource(R.string.adv_prop_title)
    ) {
        Text(
            text = stringResource(R.string.adv_prop_ro_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = keyInput,
                onValueChange = onKeyChange,
                placeholder = { Text(text = stringResource(R.string.adv_prop_key_hint)) },
                singleLine = true,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onRead,
                enabled = enabled && keyInput.isNotBlank(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = stringResource(R.string.adv_prop_btn_read))
            }
        }

        OutlinedTextField(
            value = valueInput,
            onValueChange = onValueChange,
            placeholder = { Text(text = stringResource(R.string.adv_prop_val_hint)) },
            singleLine = true,
            enabled = enabled,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onReset,
                enabled = enabled && canResetProp,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = stringResource(R.string.adv_btn_reset))
            }
            Button(
                onClick = onApply,
                enabled = enabled && keyInput.isNotBlank() && !keyInput.trim().startsWith("ro.", ignoreCase = true),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = stringResource(R.string.adv_btn_apply))
            }
        }
    }
}

@Composable
private fun ZramSwappinessCard(
    info: ZramInfo,
    enabled: Boolean,
    onApplySwappiness: (Int) -> Unit,
    onReset: () -> Unit
) {
    val context = LocalContext.current
    var targetSwappiness by remember(info.swappiness) {
        mutableIntStateOf((info.swappiness ?: 60).coerceIn(0, 100))
    }

    TweakCardShell(
        icon = Icons.Rounded.Storage,
        title = stringResource(R.string.adv_zram_title)
    ) {
        if (info.swappiness == null && info.zramDiskSizeBytes == null) {
            Text(
                text = stringResource(R.string.adv_zram_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            info.zramDiskSizeBytes?.let { size ->
                val formatted = Formatter.formatShortFileSize(context, size)
                Text(
                    text = stringResource(R.string.adv_zram_disk, formatted),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            info.compAlgorithm?.let { algo ->
                Text(
                    text = stringResource(R.string.adv_zram_algo, algo),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (info.swappiness != null) {
                Text(
                    text = stringResource(R.string.adv_zram_swappiness, targetSwappiness),
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = targetSwappiness.toFloat(),
                    onValueChange = { targetSwappiness = it.roundToInt() },
                    valueRange = 0f..100f,
                    enabled = enabled
                )
                ApplyResetRow(
                    enabled = enabled,
                    onApply = { onApplySwappiness(targetSwappiness) },
                    onReset = onReset
                )
            }
        }
    }
}

@Composable
internal fun TweakCardShell(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
            content()
        }
    }
}

@Composable
internal fun ApplyResetRow(
    enabled: Boolean,
    onApply: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onReset,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.adv_btn_reset), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
            onClick = onApply,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(text = stringResource(R.string.adv_btn_apply), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun LockedBanner(
    icon: ImageVector,
    title: String,
    body: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AppPickerDialog(
    apps: List<AppChoiceItem>,
    onDismiss: () -> Unit,
    onSelect: (AppChoiceItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter {
            it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.adv_appops_picker_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(text = stringResource(R.string.adv_appops_search_hint)) },
                    leadingIcon = { Icon(imageVector = Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(
                        items = filtered,
                        key = { it.packageName }
                    ) { app ->
                        Surface(
                            onClick = { onSelect(app) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppIconImage(
                                    packageName = app.packageName,
                                    contentDescription = app.appName,
                                    size = 32.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_close))
            }
        }
    )
}

private fun formatScaleLabel(value: Float): String {
    return String.format(Locale.US, "%.2f", value)
        .trimEnd('0')
        .trimEnd('.')
        .ifEmpty { "0" }
}
