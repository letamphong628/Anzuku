package com.anzuku.toolkit.ui.screens.kernelsu

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.KernelSuModule
import com.anzuku.toolkit.domain.model.KernelSystemInfo
import com.anzuku.toolkit.domain.model.RootType
import com.anzuku.toolkit.domain.model.SuperuserApp
import com.anzuku.toolkit.ui.components.AppIconImage
import com.anzuku.toolkit.ui.theme.AnzukuStatusColors

/**
 * Tab 3: KernelSU / Root inspection, Superuser allowlist viewer, and `/data/adb/modules`
 * module manager with `ksud` `.zip` installer.
 */
@Composable
fun KernelSuScreen(
    modifier: Modifier = Modifier,
    viewModel: KernelSuViewModel = viewModel(factory = KernelSuViewModel.Factory(LocalContext.current))
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.installModuleZip(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                is KernelSuUiEvent.ModuleToggled -> context.getString(R.string.ksu_msg_module_toggled, event.moduleName)
                is KernelSuUiEvent.ActionFailed -> context.getString(R.string.ksu_msg_action_failed, event.reason)
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    KernelSuScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onRescan = { viewModel.loadAll(rescanPrivilege = true) },
        onInstallZipClick = {
            zipPickerLauncher.launch(
                arrayOf("application/zip", "application/octet-stream", "*/*")
            )
        },
        onToggleModuleEnabled = viewModel::toggleModule,
        onToggleModuleRemoval = viewModel::toggleModuleRemoval,
        onDismissInstallLog = viewModel::dismissInstallLog,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KernelSuScreenContent(
    uiState: KernelSuUiState,
    modifier: Modifier = Modifier,
    initialSection: Int = 0,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onRescan: () -> Unit = {},
    onInstallZipClick: () -> Unit = {},
    onToggleModuleEnabled: (KernelSuModule, Boolean) -> Unit = { _, _ -> },
    onToggleModuleRemoval: (KernelSuModule) -> Unit = {},
    onDismissInstallLog: () -> Unit = {}
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(initialSection) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "kernel_hero") {
                KernelInfoHeroCard(
                    info = uiState.kernelInfo,
                    isLoading = uiState.isLoading,
                    onRescan = onRescan
                )
            }

            if (uiState.needsRebootHint) {
                item(key = "reboot_banner") {
                    NoticeBanner(
                        icon = Icons.Rounded.RestartAlt,
                        text = stringResource(R.string.ksu_reboot_banner),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            item(key = "section_switcher") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedSection == 0,
                        onClick = { selectedSection = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text(
                            text = "${stringResource(R.string.ksu_tab_modules)} (${uiState.modules.size})",
                            maxLines = 1
                        )
                    }
                    SegmentedButton(
                        selected = selectedSection == 1,
                        onClick = { selectedSection = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text(
                            text = "${stringResource(R.string.ksu_tab_superuser)} (${uiState.superuserApps.size})",
                            maxLines = 1
                        )
                    }
                }
            }

            if (uiState.isLoading) {
                item(key = "loading_indicator") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (selectedSection == 0) {
                item(key = "install_module_action") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onInstallZipClick,
                            enabled = !uiState.isInstallingZip,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 13.dp)
                        ) {
                            if (uiState.isInstallingZip) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AddCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (uiState.isInstallingZip) {
                                        R.string.ksu_installing_zip
                                    } else {
                                        R.string.ksu_action_install_zip
                                    }
                                )
                            )
                        }

                        if (!uiState.kernelInfo.hasKsud) {
                            NoticeBanner(
                                icon = Icons.Rounded.Info,
                                text = stringResource(R.string.ksu_no_ksud_banner),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                when {
                    !uiState.kernelInfo.moduleDirExists -> {
                        item(key = "no_modules_dir") {
                            EmptyStateCard(text = stringResource(R.string.ksu_no_modules_dir))
                        }
                    }
                    uiState.modules.isEmpty() -> {
                        item(key = "empty_modules") {
                            EmptyStateCard(text = stringResource(R.string.ksu_empty_modules))
                        }
                    }
                    else -> {
                        items(
                            items = uiState.modules,
                            key = { "mod_${it.id}" }
                        ) { module ->
                            ModuleItemCard(
                                module = module,
                                isBusy = uiState.busyModuleId == module.id,
                                onToggleEnabled = { enabled -> onToggleModuleEnabled(module, enabled) },
                                onToggleRemoval = { onToggleModuleRemoval(module) }
                            )
                        }
                    }
                }
            } else {
                if (uiState.superuserApps.isEmpty()) {
                    item(key = "empty_superuser") {
                        EmptyStateCard(text = stringResource(R.string.ksu_empty_superuser))
                    }
                } else {
                    items(
                        items = uiState.superuserApps,
                        key = { "su_${it.packageName}" }
                    ) { suApp ->
                        SuperuserAppCard(app = suApp)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    uiState.installLogResult?.let { logResult ->
        InstallResultDialog(
            result = logResult,
            onDismiss = onDismissInstallLog
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KernelInfoHeroCard(
    info: KernelSystemInfo,
    isLoading: Boolean,
    onRescan: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var showFullUname by rememberSaveable { mutableStateOf(false) }

    val rootLabel = buildString {
        append(
            when (info.rootType) {
                RootType.KERNELSU -> "KernelSU"
                RootType.MAGISK -> "Magisk"
                RootType.APATCH -> "APatch"
                RootType.TEMP_ROOT -> "Temp Root"
                RootType.GENERIC_SU -> "Root (su)"
                RootType.NONE -> "None"
            }
        )
        if (!info.rootVersion.isNullOrBlank()) {
            append(" • ${info.rootVersion}")
        }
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
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(12.dp)
                            .fillMaxSize()
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ksu_card_kernel_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp
                        )
                    )
                    Text(
                        text = info.kernelRelease.ifBlank { "—" },
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = onRescan,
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
                        text = stringResource(R.string.ksu_action_rescan),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoPill(
                    label = stringResource(R.string.ksu_label_root),
                    value = rootLabel,
                    accent = if (isDark) AnzukuStatusColors.RootDark else AnzukuStatusColors.RootLight
                )
                InfoPill(
                    label = stringResource(R.string.ksu_label_selinux),
                    value = info.seLinuxStatus,
                    accent = MaterialTheme.colorScheme.primary
                )
                InfoPill(
                    label = stringResource(R.string.ksu_label_ksud),
                    value = stringResource(
                        if (info.hasKsud) R.string.ksu_ksud_available else R.string.ksu_ksud_missing
                    ),
                    accent = if (info.hasKsud) {
                        if (isDark) AnzukuStatusColors.ShizukuDark else AnzukuStatusColors.ShizukuLight
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (info.unameFull.isNotBlank()) {
                TextButton(
                    onClick = { showFullUname = !showFullUname },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ksu_toggle_full_uname),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (showFullUname) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer {
                            Text(
                                text = info.unameFull,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 17.sp
                                ),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleItemCard(
    module: KernelSuModule,
    isBusy: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleRemoval: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val activeColor = if (isDark) AnzukuStatusColors.RootDark else AnzukuStatusColors.RootLight

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = module.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        if (module.version.isNotBlank()) {
                            append(module.version)
                        } else {
                            append(module.id)
                        }
                        if (module.author.isNotBlank()) {
                            append(" • ${module.author}")
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    IconButton(onClick = onToggleRemoval) {
                        Icon(
                            imageVector = if (module.isMarkedForRemoval) {
                                Icons.AutoMirrored.Rounded.Undo
                            } else {
                                Icons.Outlined.DeleteOutline
                            },
                            contentDescription = stringResource(
                                if (module.isMarkedForRemoval) {
                                    R.string.ksu_module_undo_remove
                                } else {
                                    R.string.ksu_module_mark_remove
                                }
                            ),
                            tint = if (module.isMarkedForRemoval) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Switch(
                        checked = module.isEnabled,
                        onCheckedChange = onToggleEnabled
                    )
                }
            }

            if (module.description.isNotBlank()) {
                Text(
                    text = module.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusChip(
                    text = stringResource(
                        if (module.isEnabled) R.string.ksu_module_state_enabled else R.string.ksu_module_state_disabled
                    ),
                    color = if (module.isEnabled) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (module.isMarkedForRemoval) {
                    StatusChip(
                        text = stringResource(R.string.ksu_module_state_remove),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (module.isUpdatedPendingReboot) {
                    StatusChip(
                        text = stringResource(R.string.ksu_module_state_update),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun SuperuserAppCard(app: SuperuserApp) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconImage(
                packageName = app.packageName,
                contentDescription = app.appName,
                size = 42.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip(
                        text = stringResource(R.string.ksu_superuser_uid, app.uid),
                        color = MaterialTheme.colorScheme.primary
                    )
                    StatusChip(
                        text = app.source,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.AdminPanelSettings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun InfoPill(
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.12f)
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun StatusChip(
    text: String,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.13f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun NoticeBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.32f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun EmptyStateCard(text: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}

@Composable
private fun InstallResultDialog(
    result: CommandResult,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.ksu_install_log_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Exit ${result.exitCode} • ${result.durationMs} ms",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (result.isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SelectionContainer(
                        modifier = Modifier
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = result.combinedOutput.ifBlank { "(no output)" },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                        )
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
