package com.anzuku.toolkit.ui.screens.advanced

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anzuku.toolkit.R
import com.anzuku.toolkit.domain.model.ExecutionBackend
import com.anzuku.toolkit.domain.model.GamingAction
import com.anzuku.toolkit.domain.model.GamingActionReport
import com.anzuku.toolkit.domain.model.GamingBoostState

/** Gaming Optimization (Beta) panel opened from Advanced Settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamingOptimizationSheet(
    uiState: AdvancedUiState,
    onAction: (GamingAction) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        GamingOptimizationSheetContent(
            enabled = uiState.hasShizukuOrRoot,
            backend = uiState.gamingBackend,
            state = uiState.gamingState,
            runningAction = uiState.gamingRunningAction,
            reports = uiState.gamingReports,
            onAction = onAction,
            modifier = Modifier.navigationBarsPadding()
        )
    }
}

internal fun gamingActionTitle(action: GamingAction): Int = when (action) {
    GamingAction.MAX_POWER -> R.string.gaming_max_power_title
    GamingAction.GAME_OPTIMIZATION -> R.string.gaming_game_opt_title
    GamingAction.HIGH_FPS -> R.string.gaming_fps_title
    GamingAction.HARDWARE_ACCELERATION -> R.string.gaming_hw_title
    GamingAction.FREE_RAM -> R.string.gaming_ram_title
    GamingAction.RESET -> R.string.gaming_reset_title
}

private fun gamingActionDesc(action: GamingAction): Int = when (action) {
    GamingAction.MAX_POWER -> R.string.gaming_max_power_desc
    GamingAction.GAME_OPTIMIZATION -> R.string.gaming_game_opt_desc
    GamingAction.HIGH_FPS -> R.string.gaming_fps_desc
    GamingAction.HARDWARE_ACCELERATION -> R.string.gaming_hw_desc
    GamingAction.FREE_RAM -> R.string.gaming_ram_desc
    GamingAction.RESET -> R.string.gaming_reset_desc
}

private fun gamingActionIcon(action: GamingAction): ImageVector = when (action) {
    GamingAction.MAX_POWER -> Icons.Rounded.Bolt
    GamingAction.GAME_OPTIMIZATION -> Icons.Rounded.SportsEsports
    GamingAction.HIGH_FPS -> Icons.Rounded.Speed
    GamingAction.HARDWARE_ACCELERATION -> Icons.Rounded.DeveloperBoard
    GamingAction.FREE_RAM -> Icons.Rounded.CleaningServices
    GamingAction.RESET -> Icons.Rounded.RestartAlt
}

private fun backendLabel(backend: ExecutionBackend): String = when (backend) {
    ExecutionBackend.ROOT -> "Root (su)"
    ExecutionBackend.SHIZUKU -> "Shizuku (ADB Wireless)"
    ExecutionBackend.NORMAL -> "Normal shell"
}

private fun GamingBoostState.isActive(action: GamingAction): Boolean = when (action) {
    GamingAction.MAX_POWER -> maxPowerActive
    GamingAction.GAME_OPTIMIZATION -> gameOptimizationActive
    GamingAction.HIGH_FPS -> highFpsActive
    GamingAction.HARDWARE_ACCELERATION -> hardwareAccelerationActive
    GamingAction.FREE_RAM, GamingAction.RESET -> false
}

/** Stateless sheet body (also rendered by @Preview screenshots). */
@Composable
internal fun GamingOptimizationSheetContent(
    enabled: Boolean,
    backend: ExecutionBackend,
    state: GamingBoostState,
    runningAction: GamingAction?,
    reports: List<GamingActionReport>,
    onAction: (GamingAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.gaming_card_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                    BetaBadge()
                }
                Text(
                    text = stringResource(R.string.gaming_backend, backendLabel(backend)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Text(
            text = stringResource(R.string.gaming_sheet_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Heat warning
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.gaming_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        if (!enabled) {
            LockedBanner(
                icon = Icons.Rounded.Lock,
                title = stringResource(R.string.debloat_privilege_warning_title),
                body = stringResource(R.string.gaming_locked),
                tint = MaterialTheme.colorScheme.error
            )
        }

        listOf(
            GamingAction.MAX_POWER,
            GamingAction.GAME_OPTIMIZATION,
            GamingAction.HIGH_FPS,
            GamingAction.HARDWARE_ACCELERATION,
            GamingAction.FREE_RAM
        ).forEach { action ->
            GamingActionTile(
                action = action,
                active = state.isActive(action),
                running = runningAction == action,
                enabled = enabled && runningAction == null,
                onClick = { onAction(action) }
            )
        }

        OutlinedButton(
            onClick = { onAction(GamingAction.RESET) },
            enabled = enabled && runningAction == null,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (runningAction == GamingAction.RESET) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.gaming_reset_title))
        }

        // Execution log
        Text(
            text = stringResource(R.string.gaming_log_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (reports.isEmpty()) {
                    Text(
                        text = stringResource(R.string.gaming_log_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                reports.forEach { report ->
                    Text(
                        text = stringResource(gamingActionTitle(report.action)),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = stringResource(R.string.gaming_summary, report.appliedCount, report.skippedCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    report.steps.forEach { step ->
                        Text(
                            text = (if (step.applied) "[OK]   " else "[SKIP] ") + step.command +
                                if (!step.applied && step.output.isNotBlank()) "\n       ↳ ${step.output}" else "",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = if (step.applied) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GamingActionTile(
    action: GamingAction,
    active: Boolean,
    running: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val container = if (active) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = container,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = gamingActionIcon(action),
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(gamingActionTitle(action)),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = stringResource(gamingActionDesc(action)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (active) {
                    Text(
                        text = "● " + stringResource(R.string.gaming_status_active),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(
                onClick = onClick,
                enabled = enabled,
                shape = RoundedCornerShape(14.dp)
            ) {
                if (running) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.Unspecified.takeOrElse { MaterialTheme.colorScheme.primary }
                    )
                } else {
                    Text(
                        text = stringResource(
                            if (action == GamingAction.FREE_RAM) R.string.gaming_btn_run else R.string.gaming_btn_enable
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private inline fun Color.takeOrElse(block: () -> Color): Color = if (this == Color.Unspecified) block() else this
