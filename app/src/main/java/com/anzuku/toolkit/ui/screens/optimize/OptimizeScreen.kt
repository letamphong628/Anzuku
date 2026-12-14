package com.anzuku.toolkit.ui.screens.optimize

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anzuku.toolkit.R
import com.anzuku.toolkit.domain.model.DeviceHardwareInfo
import com.anzuku.toolkit.domain.model.HardwareRecommendation
import com.anzuku.toolkit.domain.model.OptimizationProfile
import com.anzuku.toolkit.domain.model.RecommendationReason
import kotlinx.coroutines.launch

private enum class PendingOptimizeConfirm {
    APPLY_PROFILE,
    DEXOPT_COMPILE
}

/**
 * Tab 4: Device hardware profile analyzer, smart optimization presets, dexopt compilation,
 * cache trimming, and background app cleanup.
 */
@Composable
fun OptimizeScreen(
    modifier: Modifier = Modifier,
    viewModel: OptimizeViewModel = viewModel(factory = OptimizeViewModel.Factory(LocalContext.current))
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    val msgLogCopied = stringResource(R.string.opt_msg_log_copied)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                OptimizeUiEvent.TaskCompleted -> context.getString(R.string.opt_msg_task_done)
                is OptimizeUiEvent.TaskWarning -> context.getString(R.string.opt_msg_task_failed, event.detail)
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    OptimizeScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onRefreshHardware = viewModel::refreshHardwareInfo,
        onSelectProfile = viewModel::selectProfile,
        onApplyProfile = viewModel::applySelectedProfile,
        onRunDexopt = viewModel::runDexoptCompile,
        onTrimCache = viewModel::runTrimCaches,
        onKillBackground = viewModel::runKillBackground,
        onStopTask = viewModel::cancelRunningTask,
        onClearLog = viewModel::clearLog,
        onCopyLog = {
            val joined = uiState.logLines.joinToString("\n")
            clipboardManager.setText(AnnotatedString(joined))
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msgLogCopied)
            }
        },
        modifier = modifier
    )
}

@Composable
internal fun OptimizeScreenContent(
    uiState: OptimizeUiState,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onRefreshHardware: () -> Unit = {},
    onSelectProfile: (OptimizationProfile) -> Unit = {},
    onApplyProfile: () -> Unit = {},
    onRunDexopt: () -> Unit = {},
    onTrimCache: () -> Unit = {},
    onKillBackground: () -> Unit = {},
    onStopTask: () -> Unit = {},
    onClearLog: () -> Unit = {},
    onCopyLog: () -> Unit = {}
) {
    var pendingConfirm by remember { mutableStateOf<PendingOptimizeConfirm?>(null) }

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
            if (!uiState.canExecutePrivilegedActions) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.opt_privilege_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            HardwareProfileCard(
                info = uiState.hardwareInfo,
                recommendation = uiState.recommendation,
                isLoading = uiState.isLoadingHardware,
                onRefresh = onRefreshHardware
            )

            OptimizationProfilesCard(
                selectedProfile = uiState.selectedProfile,
                recommendation = uiState.recommendation,
                canExecute = uiState.canExecutePrivilegedActions,
                isBusy = uiState.runningTask != null,
                onSelectProfile = onSelectProfile,
                onApplyProfile = { pendingConfirm = PendingOptimizeConfirm.APPLY_PROFILE }
            )

            QuickMaintenanceCard(
                canExecute = uiState.canExecutePrivilegedActions,
                isBusy = uiState.runningTask != null,
                onRunDexopt = { pendingConfirm = PendingOptimizeConfirm.DEXOPT_COMPILE },
                onTrimCache = onTrimCache,
                onKillBackground = onKillBackground
            )

            ExecutionLogCard(
                isRunning = uiState.runningTask != null,
                progressFraction = uiState.progressFraction,
                logLines = uiState.logLines,
                onStop = onStopTask,
                onClear = onClearLog,
                onCopy = onCopyLog
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    pendingConfirm?.let { confirmType ->
        val profileTitle = when (uiState.selectedProfile) {
            OptimizationProfile.BALANCED -> stringResource(R.string.opt_profile_balanced)
            OptimizationProfile.BATTERY -> stringResource(R.string.opt_profile_battery)
            OptimizationProfile.PERFORMANCE -> stringResource(R.string.opt_profile_performance)
        }
        val title = when (confirmType) {
            PendingOptimizeConfirm.APPLY_PROFILE -> stringResource(R.string.opt_confirm_profile_title, profileTitle)
            PendingOptimizeConfirm.DEXOPT_COMPILE -> stringResource(R.string.opt_confirm_dexopt_title)
        }
        val body = when (confirmType) {
            PendingOptimizeConfirm.APPLY_PROFILE -> when (uiState.selectedProfile) {
                OptimizationProfile.BALANCED -> stringResource(R.string.opt_profile_balanced_desc)
                OptimizationProfile.BATTERY -> stringResource(R.string.opt_profile_battery_desc)
                OptimizationProfile.PERFORMANCE -> stringResource(R.string.opt_profile_performance_desc)
            }
            PendingOptimizeConfirm.DEXOPT_COMPILE -> stringResource(R.string.opt_confirm_dexopt_body)
        }

        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            title = { Text(text = title) },
            text = { Text(text = body, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirm = null
                        when (confirmType) {
                            PendingOptimizeConfirm.APPLY_PROFILE -> onApplyProfile()
                            PendingOptimizeConfirm.DEXOPT_COMPILE -> onRunDexopt()
                        }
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HardwareProfileCard(
    info: DeviceHardwareInfo,
    recommendation: HardwareRecommendation?,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val usedRamStr = remember(info.usedRamBytes) {
        Formatter.formatShortFileSize(context, info.usedRamBytes)
    }
    val totalRamStr = remember(info.totalRamBytes) {
        Formatter.formatShortFileSize(context, info.totalRamBytes)
    }
    val freeStorageStr = remember(info.availableStorageBytes) {
        Formatter.formatShortFileSize(context, info.availableStorageBytes)
    }
    val totalStorageStr = remember(info.totalStorageBytes) {
        Formatter.formatShortFileSize(context, info.totalStorageBytes)
    }

    ElevatedCard(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(12.dp)
                            .fillMaxSize()
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${info.manufacturer} ${info.model}".trim().ifBlank {
                            stringResource(R.string.opt_hardware_card_title)
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp
                        )
                    )
                    Text(
                        text = stringResource(R.string.opt_hardware_card_title),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.opt_action_refresh_hw),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val chipText = buildString {
                    append(recommendation?.detectedChipFamily ?: info.socName)
                    if (info.boardPlatform.isNotBlank()) {
                        append(" (${info.boardPlatform})")
                    }
                }.ifBlank { "—" }

                HardwareBadge(
                    label = stringResource(R.string.opt_label_chipset),
                    value = chipText
                )
                HardwareBadge(
                    label = stringResource(R.string.opt_label_android),
                    value = "${info.androidRelease} (API ${info.sdkInt})"
                )
                HardwareBadge(
                    label = stringResource(R.string.opt_label_abi_cores),
                    value = "${info.primaryAbi} • ${info.cpuCores} cores"
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.opt_label_ram),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.opt_ram_usage_format, usedRamStr, totalRamStr),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                LinearProgressIndicator(
                    progress = { info.ramUsageFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.opt_label_storage),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.opt_storage_free_format, freeStorageStr, totalStorageStr),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

@Composable
private fun OptimizationProfilesCard(
    selectedProfile: OptimizationProfile,
    recommendation: HardwareRecommendation?,
    canExecute: Boolean,
    isBusy: Boolean,
    onSelectProfile: (OptimizationProfile) -> Unit,
    onApplyProfile: () -> Unit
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.opt_profiles_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            recommendation?.let { rec ->
                val reasonText = when (rec.reason) {
                    RecommendationReason.FLAGSHIP_HIGH_RAM ->
                        stringResource(R.string.opt_reason_flagship, rec.detectedChipFamily)
                    RecommendationReason.LOW_RAM_EFFICIENCY ->
                        stringResource(R.string.opt_reason_low_ram, rec.detectedChipFamily)
                    RecommendationReason.MIDRANGE_BALANCED ->
                        stringResource(R.string.opt_reason_balanced, rec.detectedChipFamily)
                }
                Text(
                    text = reasonText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ProfileOptionRow(
                title = stringResource(R.string.opt_profile_balanced),
                description = stringResource(R.string.opt_profile_balanced_desc),
                icon = Icons.Rounded.Tune,
                selected = selectedProfile == OptimizationProfile.BALANCED,
                recommended = recommendation?.recommendedProfile == OptimizationProfile.BALANCED,
                onClick = { onSelectProfile(OptimizationProfile.BALANCED) }
            )
            ProfileOptionRow(
                title = stringResource(R.string.opt_profile_battery),
                description = stringResource(R.string.opt_profile_battery_desc),
                icon = Icons.Rounded.BatterySaver,
                selected = selectedProfile == OptimizationProfile.BATTERY,
                recommended = recommendation?.recommendedProfile == OptimizationProfile.BATTERY,
                onClick = { onSelectProfile(OptimizationProfile.BATTERY) }
            )
            ProfileOptionRow(
                title = stringResource(R.string.opt_profile_performance),
                description = stringResource(R.string.opt_profile_performance_desc),
                icon = Icons.Rounded.Bolt,
                selected = selectedProfile == OptimizationProfile.PERFORMANCE,
                recommended = recommendation?.recommendedProfile == OptimizationProfile.PERFORMANCE,
                onClick = { onSelectProfile(OptimizationProfile.PERFORMANCE) }
            )

            Button(
                onClick = onApplyProfile,
                enabled = canExecute && !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.opt_btn_apply_profile))
            }
        }
    }
}

@Composable
private fun ProfileOptionRow(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    recommended: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 0.5.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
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
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    if (recommended) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = stringResource(R.string.opt_profile_recommended_badge),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuickMaintenanceCard(
    canExecute: Boolean,
    isBusy: Boolean,
    onRunDexopt: () -> Unit,
    onTrimCache: () -> Unit,
    onKillBackground: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.opt_quick_actions_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )

            MaintenanceActionTile(
                icon = Icons.Rounded.Speed,
                title = stringResource(R.string.opt_action_dexopt),
                subtitle = stringResource(R.string.opt_action_dexopt_desc),
                enabled = canExecute && !isBusy,
                onClick = onRunDexopt
            )
            MaintenanceActionTile(
                icon = Icons.Outlined.CleaningServices,
                title = stringResource(R.string.opt_action_trim_cache),
                subtitle = stringResource(R.string.opt_action_trim_cache_desc),
                enabled = canExecute && !isBusy,
                onClick = onTrimCache
            )
            MaintenanceActionTile(
                icon = Icons.Rounded.Memory,
                title = stringResource(R.string.opt_action_kill_bg),
                subtitle = stringResource(R.string.opt_action_kill_bg_desc),
                enabled = canExecute && !isBusy,
                onClick = onKillBackground
            )
        }
    }
}

@Composable
private fun MaintenanceActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ExecutionLogCard(
    isRunning: Boolean,
    progressFraction: Float?,
    logLines: List<String>,
    onStop: () -> Unit,
    onClear: () -> Unit,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.opt_log_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isRunning) {
                        OutlinedButton(
                            onClick = onStop,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = stringResource(R.string.opt_btn_stop), style = MaterialTheme.typography.labelSmall)
                        }
                    } else if (logLines.isNotEmpty()) {
                        IconButton(onClick = onCopy) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.opt_btn_copy_log),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onClear) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = stringResource(R.string.opt_btn_clear_log),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (isRunning) {
                Text(
                    text = stringResource(R.string.opt_log_running),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (progressFraction != null) {
                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 240.dp)
            ) {
                val logScroll = rememberScrollState()
                LaunchedEffect(logLines.size) {
                    if (logLines.isNotEmpty()) {
                        logScroll.animateScrollTo(logScroll.maxValue)
                    }
                }
                SelectionContainer(
                    modifier = Modifier
                        .padding(12.dp)
                        .verticalScroll(logScroll)
                ) {
                    Text(
                        text = if (logLines.isEmpty()) {
                            stringResource(R.string.opt_log_empty)
                        } else {
                            logLines.joinToString("\n")
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 17.sp
                        ),
                        color = if (logLines.isEmpty()) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun HardwareBadge(
    label: String,
    value: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
