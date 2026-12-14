package com.anzuku.toolkit.ui.screens.debloat

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anzuku.toolkit.R
import com.anzuku.toolkit.data.debloat.DebloatSafetyCatalog
import com.anzuku.toolkit.domain.model.AppInstallState
import com.anzuku.toolkit.domain.model.DebloatAppItem
import com.anzuku.toolkit.domain.model.DebloatBackupFile
import com.anzuku.toolkit.domain.model.DebloatFilter
import com.anzuku.toolkit.domain.model.DebloatSafetyLevel
import com.anzuku.toolkit.ui.components.AppIconImage
import com.anzuku.toolkit.ui.theme.AnzukuStatusColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PendingDebloatActionType {
    UNINSTALL,
    DISABLE,
    RESTORE
}

private data class PendingDebloatConfirmation(
    val item: DebloatAppItem,
    val actionType: PendingDebloatActionType
)

/**
 * Tab 2: Package manager for system/user debloating via Shizuku or Root, with safety tags
 * and JSON backup export/import.
 */
@Composable
fun DebloatScreen(
    modifier: Modifier = Modifier,
    viewModel: DebloatViewModel = viewModel(factory = DebloatViewModel.Factory(LocalContext.current))
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadBackupPreview(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val message = when (event) {
                is DebloatUiEvent.Exported -> context.getString(R.string.debloat_msg_backup_exported, event.count)
                DebloatUiEvent.ExportEmpty -> context.getString(R.string.debloat_msg_backup_empty)
                is DebloatUiEvent.BackupError -> context.getString(R.string.debloat_msg_backup_failed, event.reason)
                is DebloatUiEvent.ActionSuccess -> context.getString(R.string.debloat_msg_action_ok, event.appName)
                is DebloatUiEvent.ActionFailed -> context.getString(R.string.debloat_msg_action_failed, event.appName, event.reason)
                is DebloatUiEvent.BatchCompleted -> context.getString(R.string.debloat_msg_batch_result, event.succeeded, event.failed)
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    DebloatScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSelectFilter = viewModel::selectFilter,
        onRefreshApps = viewModel::refreshApps,
        onExportBackupClick = {
            if (viewModel.hasExportableApps()) {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                exportLauncher.launch("anzuku_debloat_$stamp.json")
            } else {
                viewModel.notifyNoExportableApps()
            }
        },
        onImportBackupClick = {
            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        },
        onUninstall = viewModel::uninstallForUser,
        onDisable = viewModel::disablePackage,
        onRestore = viewModel::restorePackage,
        onDismissBackupPreview = viewModel::dismissBackupPreview,
        onRestoreAllBackup = viewModel::restoreFromPreviewBackup,
        onReapplyDebloatBackup = viewModel::reapplyDebloatFromPreviewBackup,
        modifier = modifier
    )
}

@Composable
internal fun DebloatScreenContent(
    uiState: DebloatUiState,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSearchQueryChange: (String) -> Unit = {},
    onSelectFilter: (DebloatFilter) -> Unit = {},
    onRefreshApps: () -> Unit = {},
    onExportBackupClick: () -> Unit = {},
    onImportBackupClick: () -> Unit = {},
    onUninstall: (DebloatAppItem) -> Unit = {},
    onDisable: (DebloatAppItem) -> Unit = {},
    onRestore: (DebloatAppItem) -> Unit = {},
    onDismissBackupPreview: () -> Unit = {},
    onRestoreAllBackup: () -> Unit = {},
    onReapplyDebloatBackup: () -> Unit = {}
) {
    val context = LocalContext.current
    var pendingConfirmation by remember { mutableStateOf<PendingDebloatConfirmation?>(null) }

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
        ) {
            // Search + Backup/Restore toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.debloat_search_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.debloat_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onExportBackupClick,
                            enabled = !uiState.isLoading && !uiState.isBatchRunning
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileUpload,
                                contentDescription = stringResource(R.string.debloat_action_backup)
                            )
                        }
                        IconButton(
                            onClick = onImportBackupClick,
                            enabled = !uiState.isLoading && !uiState.isBatchRunning
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = stringResource(R.string.debloat_action_restore_file)
                            )
                        }
                        IconButton(
                            onClick = onRefreshApps,
                            enabled = !uiState.isLoading && !uiState.isBatchRunning
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.debloat_action_refresh)
                            )
                        }
                    }
                }
            }

            // Filter Chips
            DebloatFilterRow(
                selectedFilter = uiState.selectedFilter,
                counts = uiState.filterCounts,
                onSelectFilter = onSelectFilter
            )

            if (uiState.isBatchRunning) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (!uiState.canExecutePrivilegedActions) {
                PrivilegeRequiredBanner(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.filteredApps.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.debloat_empty_list),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = uiState.filteredApps,
                            key = { it.packageName }
                        ) { item ->
                            DebloatAppCard(
                                item = item,
                                canExecute = uiState.canExecutePrivilegedActions,
                                isBusy = uiState.busyPackageName == item.packageName,
                                formattedSize = remember(item.apkSizeBytes) {
                                    Formatter.formatShortFileSize(context, item.apkSizeBytes)
                                },
                                onUninstall = {
                                    pendingConfirmation = PendingDebloatConfirmation(
                                        item = item,
                                        actionType = PendingDebloatActionType.UNINSTALL
                                    )
                                },
                                onDisable = {
                                    pendingConfirmation = PendingDebloatConfirmation(
                                        item = item,
                                        actionType = PendingDebloatActionType.DISABLE
                                    )
                                },
                                onRestore = {
                                    pendingConfirmation = PendingDebloatConfirmation(
                                        item = item,
                                        actionType = PendingDebloatActionType.RESTORE
                                    )
                                }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(8.dp)) }
                    }
                }
            }
        }
    }

    pendingConfirmation?.let { pending ->
        DebloatConfirmDialog(
            pending = pending,
            onDismiss = { pendingConfirmation = null },
            onConfirm = {
                pendingConfirmation = null
                when (pending.actionType) {
                    PendingDebloatActionType.UNINSTALL -> onUninstall(pending.item)
                    PendingDebloatActionType.DISABLE -> onDisable(pending.item)
                    PendingDebloatActionType.RESTORE -> onRestore(pending.item)
                }
            }
        )
    }

    uiState.pendingBackupPreview?.let { backup ->
        BackupPreviewDialog(
            backup = backup,
            canExecute = uiState.canExecutePrivilegedActions,
            onDismiss = onDismissBackupPreview,
            onRestoreAll = onRestoreAllBackup,
            onReapplyDebloat = onReapplyDebloatBackup
        )
    }
}

@Composable
private fun DebloatFilterRow(
    selectedFilter: DebloatFilter,
    counts: Map<DebloatFilter, Int>,
    onSelectFilter: (DebloatFilter) -> Unit
) {
    val filters = listOf(
        DebloatFilter.ALL to R.string.debloat_filter_all,
        DebloatFilter.SYSTEM to R.string.debloat_filter_system,
        DebloatFilter.RECOMMENDED to R.string.debloat_filter_recommended,
        DebloatFilter.CAUTION to R.string.debloat_filter_caution,
        DebloatFilter.REMOVED_OR_DISABLED to R.string.debloat_filter_removed
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        filters.forEach { (filter, labelRes) ->
            val count = counts[filter]
            val baseLabel = stringResource(labelRes)
            val fullLabel = if (count != null) "$baseLabel ($count)" else baseLabel

            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) },
                label = {
                    Text(
                        text = fullLabel,
                        maxLines = 1,
                        softWrap = false
                    )
                },
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}

@Composable
private fun PrivilegeRequiredBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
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
            Column {
                Text(
                    text = stringResource(R.string.debloat_privilege_warning_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.debloat_privilege_warning_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DebloatAppCard(
    item: DebloatAppItem,
    canExecute: Boolean,
    isBusy: Boolean,
    formattedSize: String,
    onUninstall: () -> Unit,
    onDisable: () -> Unit,
    onRestore: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val isProtected = DebloatSafetyCatalog.isSelfProtected(item.packageName)

    val (safetyColor, safetyLabelRes) = when (item.safetyLevel) {
        DebloatSafetyLevel.RECOMMENDED -> (
            if (isDark) AnzukuStatusColors.RootDark else AnzukuStatusColors.RootLight
            ) to R.string.debloat_safety_recommended
        DebloatSafetyLevel.CAUTION -> (
            if (isDark) AnzukuStatusColors.TempRootDark else AnzukuStatusColors.TempRootLight
            ) to R.string.debloat_safety_caution
        DebloatSafetyLevel.EXPERT -> MaterialTheme.colorScheme.error to R.string.debloat_safety_expert
        DebloatSafetyLevel.USER -> (
            if (isDark) AnzukuStatusColors.ShizukuDark else AnzukuStatusColors.ShizukuLight
            ) to R.string.debloat_safety_user
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconImage(
                    packageName = item.packageName,
                    contentDescription = item.appName,
                    size = 44.dp
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.appName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.packageName,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = buildString {
                        if (item.versionName.isNotBlank()) {
                            append("v${item.versionName}")
                            append(" • ")
                        }
                        append(formattedSize)
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TagBadge(
                    text = stringResource(safetyLabelRes),
                    tint = safetyColor
                )
                if (item.isSystemApp) {
                    TagBadge(
                        text = stringResource(R.string.debloat_badge_system),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                if (isProtected) {
                    TagBadge(
                        text = stringResource(R.string.debloat_badge_protected),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                when (item.installState) {
                    AppInstallState.DISABLED -> TagBadge(
                        text = stringResource(R.string.debloat_state_disabled),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    AppInstallState.UNINSTALLED_FOR_USER -> TagBadge(
                        text = stringResource(R.string.debloat_state_uninstalled),
                        tint = MaterialTheme.colorScheme.error
                    )
                    AppInstallState.ENABLED -> Unit
                }
            }

            if (!isProtected) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.installState == AppInstallState.ENABLED) {
                        OutlinedButton(
                            onClick = onDisable,
                            enabled = canExecute && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Block,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.debloat_btn_disable),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onUninstall,
                            enabled = canExecute && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.debloat_btn_uninstall),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onRestore,
                            enabled = canExecute && !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.debloat_btn_restore),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TagBadge(
    text: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.13f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun DebloatConfirmDialog(
    pending: PendingDebloatConfirmation,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val item = pending.item
    val titleRes = when (pending.actionType) {
        PendingDebloatActionType.UNINSTALL -> R.string.debloat_confirm_uninstall_title
        PendingDebloatActionType.DISABLE -> R.string.debloat_confirm_disable_title
        PendingDebloatActionType.RESTORE -> R.string.debloat_confirm_restore_title
    }

    val commandPreview = when (pending.actionType) {
        PendingDebloatActionType.UNINSTALL -> "pm uninstall -k --user 0 ${item.packageName}"
        PendingDebloatActionType.DISABLE -> "pm disable-user --user 0 ${item.packageName}"
        PendingDebloatActionType.RESTORE -> if (item.installState == AppInstallState.UNINSTALLED_FOR_USER) {
            "cmd package install-existing ${item.packageName} && pm enable ${item.packageName}"
        } else {
            "pm enable ${item.packageName}"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(titleRes)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${item.appName} (${item.packageName})",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                if (pending.actionType != PendingDebloatActionType.RESTORE) {
                    if (item.safetyLevel == DebloatSafetyLevel.EXPERT) {
                        Text(
                            text = stringResource(R.string.debloat_confirm_expert_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (item.safetyLevel == DebloatSafetyLevel.CAUTION) {
                        Text(
                            text = stringResource(R.string.debloat_confirm_caution_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest
                ) {
                    Text(
                        text = commandPreview,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(text = stringResource(R.string.debloat_action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.debloat_action_cancel))
            }
        }
    )
}

@Composable
private fun BackupPreviewDialog(
    backup: DebloatBackupFile,
    canExecute: Boolean,
    onDismiss: () -> Unit,
    onRestoreAll: () -> Unit,
    onReapplyDebloat: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.debloat_backup_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(
                        R.string.debloat_backup_dialog_meta,
                        backup.entries.size,
                        backup.deviceModel,
                        backup.androidSdk
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (backup.entries.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            backup.entries.take(6).forEach { entry ->
                                Text(
                                    text = "• ${entry.appName} (${entry.packageName})",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (backup.entries.size > 6) {
                                Text(
                                    text = "+${backup.entries.size - 6}…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onReapplyDebloat,
                        enabled = canExecute && backup.entries.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.debloat_backup_btn_reapply),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onRestoreAll,
                        enabled = canExecute && backup.entries.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.debloat_backup_btn_restore_all),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.debloat_action_cancel))
            }
        }
    )
}
