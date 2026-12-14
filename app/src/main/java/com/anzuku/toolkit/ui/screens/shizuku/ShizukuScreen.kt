package com.anzuku.toolkit.ui.screens.shizuku

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.DeveloperMode
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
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
import com.anzuku.toolkit.core.shell.ShizukuManager
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.ExecutionBackend
import com.anzuku.toolkit.domain.model.RootInfo
import com.anzuku.toolkit.domain.model.RootType
import com.anzuku.toolkit.domain.model.ShizukuInfo
import com.anzuku.toolkit.domain.model.ShizukuStatus
import com.anzuku.toolkit.ui.theme.AnzukuStatusColors
import kotlinx.coroutines.launch

/**
 * Tab 1: Shizuku status dashboard, authorization controls, activation guide,
 * and unified [com.anzuku.toolkit.core.shell.CommandExecutor] self-test console.
 */
@Composable
fun ShizukuScreen(
    modifier: Modifier = Modifier,
    viewModel: ShizukuViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val msgCopied = stringResource(R.string.msg_copied_adb_cmd)
    val msgOpenFailed = stringResource(R.string.msg_shizuku_open_failed)
    val msgBrowserFailed = stringResource(R.string.msg_browser_open_failed)
    val msgDevOptionsFailed = stringResource(R.string.msg_dev_options_open_failed)
    val msgPermUnavailable = stringResource(R.string.msg_shizuku_perm_unavailable)

    fun showToastMessage(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    ShizukuScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onCheckConnection = { viewModel.refreshStatus() },
        onRequestPermission = {
            if (!viewModel.requestShizukuPermission()) {
                showToastMessage(msgPermUnavailable)
            }
        },
        onOpenShizuku = {
            if (!ShizukuManager.openShizukuApp(context)) {
                showToastMessage(msgOpenFailed)
            }
        },
        onDownloadShizuku = {
            if (!ShizukuManager.openShizukuDownloadPage(context)) {
                showToastMessage(msgBrowserFailed)
            }
        },
        onRunSelfTest = { viewModel.runShellSelfTest() },
        onOpenDeveloperOptions = {
            if (!ShizukuManager.openDeveloperOptions(context)) {
                showToastMessage(msgDevOptionsFailed)
            }
        },
        onCopyAdbCommand = {
            clipboardManager.setText(AnnotatedString(ShizukuManager.ADB_START_COMMAND))
            showToastMessage(msgCopied)
        },
        modifier = modifier
    )
}

@Composable
internal fun ShizukuScreenContent(
    uiState: ShizukuUiState,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onCheckConnection: () -> Unit = {},
    onRequestPermission: () -> Unit = {},
    onOpenShizuku: () -> Unit = {},
    onDownloadShizuku: () -> Unit = {},
    onRunSelfTest: () -> Unit = {},
    onOpenDeveloperOptions: () -> Unit = {},
    onCopyAdbCommand: () -> Unit = {}
) {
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
            ShizukuStatusCard(
                info = uiState.shizukuInfo,
                isRefreshing = uiState.isRefreshing,
                onCheckConnection = onCheckConnection,
                onRequestPermission = onRequestPermission,
                onOpenShizuku = onOpenShizuku,
                onDownloadShizuku = onDownloadShizuku
            )

            CommandExecutorCard(
                rootInfo = uiState.rootInfo,
                shizukuInfo = uiState.shizukuInfo,
                activeBackend = uiState.activeBackend,
                isTesting = uiState.isTestingCommand,
                lastResult = uiState.lastTestResult,
                onRunSelfTest = onRunSelfTest
            )

            ActivationGuideCard(
                onOpenDeveloperOptions = onOpenDeveloperOptions,
                onOpenShizuku = onOpenShizuku,
                onCopyAdbCommand = onCopyAdbCommand
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShizukuStatusCard(
    info: ShizukuInfo,
    isRefreshing: Boolean,
    onCheckConnection: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenShizuku: () -> Unit,
    onDownloadShizuku: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val (accentColor, iconVector, titleRes, descRes) = when (info.status) {
        ShizukuStatus.RUNNING_ROOT -> StatusPresentation(
            color = if (isDark) AnzukuStatusColors.RootDark else AnzukuStatusColors.RootLight,
            icon = Icons.Rounded.CheckCircle,
            titleRes = R.string.shizuku_status_running_root,
            descRes = R.string.shizuku_desc_running_root
        )
        ShizukuStatus.RUNNING_ADB -> StatusPresentation(
            color = if (isDark) AnzukuStatusColors.ShizukuDark else AnzukuStatusColors.ShizukuLight,
            icon = Icons.Rounded.CheckCircle,
            titleRes = R.string.shizuku_status_running_adb,
            descRes = R.string.shizuku_desc_running_adb
        )
        ShizukuStatus.PERMISSION_DENIED -> StatusPresentation(
            color = if (isDark) AnzukuStatusColors.TempRootDark else AnzukuStatusColors.TempRootLight,
            icon = Icons.Rounded.WarningAmber,
            titleRes = R.string.shizuku_status_permission_denied,
            descRes = R.string.shizuku_desc_permission_denied
        )
        ShizukuStatus.NOT_RUNNING -> StatusPresentation(
            color = MaterialTheme.colorScheme.error,
            icon = Icons.Rounded.ErrorOutline,
            titleRes = R.string.shizuku_status_not_running,
            descRes = R.string.shizuku_desc_not_running
        )
        ShizukuStatus.NOT_INSTALLED -> StatusPresentation(
            color = if (isDark) AnzukuStatusColors.NoneDark else AnzukuStatusColors.NoneLight,
            icon = Icons.Rounded.Shield,
            titleRes = R.string.shizuku_status_not_installed,
            descRes = R.string.shizuku_desc_not_installed
        )
        ShizukuStatus.PRE_V11_UNSUPPORTED -> StatusPresentation(
            color = MaterialTheme.colorScheme.error,
            icon = Icons.Rounded.ErrorOutline,
            titleRes = R.string.shizuku_status_pre_v11,
            descRes = R.string.shizuku_desc_pre_v11
        )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accentColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(13.dp)
                            .fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = stringResource(titleRes),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(descRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (info.isBinderAlive) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (info.apiVersion >= 0) {
                        MetadataChip(text = stringResource(R.string.shizuku_meta_api, info.apiVersion))
                    }
                    if (info.uid >= 0) {
                        MetadataChip(text = stringResource(R.string.shizuku_meta_uid, info.uid))
                    }
                    if (info.isPermissionGranted) {
                        MetadataChip(
                            text = stringResource(
                                if (info.isUserServiceBound) {
                                    R.string.shizuku_meta_bridge_bound
                                } else {
                                    R.string.shizuku_meta_bridge_idle
                                }
                            )
                        )
                    }
                    info.seLinuxContext?.takeIf { it.isNotBlank() }?.let { seContext ->
                        MetadataChip(text = stringResource(R.string.shizuku_meta_selinux, seContext))
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (info.status == ShizukuStatus.PERMISSION_DENIED) {
                    Button(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.shizuku_action_grant))
                    }
                }

                FilledTonalButton(
                    onClick = onCheckConnection,
                    enabled = !isRefreshing,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isRefreshing) R.string.shizuku_action_checking else R.string.shizuku_action_check
                        )
                    )
                }

                if (info.status == ShizukuStatus.NOT_INSTALLED) {
                    OutlinedButton(
                        onClick = onDownloadShizuku,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.shizuku_action_install))
                    }
                } else {
                    OutlinedButton(
                        onClick = onOpenShizuku,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.shizuku_action_open_app))
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandExecutorCard(
    rootInfo: RootInfo,
    shizukuInfo: ShizukuInfo,
    activeBackend: ExecutionBackend,
    isTesting: Boolean,
    lastResult: CommandResult?,
    onRunSelfTest: () -> Unit
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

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
                    imageVector = Icons.Rounded.Terminal,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.executor_card_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Text(
                        text = stringResource(R.string.executor_card_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val rootDetail = if (rootInfo.hasRoot) {
                    buildString {
                        append(
                            when (rootInfo.rootType) {
                                RootType.KERNELSU -> "KernelSU"
                                RootType.MAGISK -> "Magisk"
                                RootType.APATCH -> "APatch"
                                RootType.TEMP_ROOT -> "Temp Root"
                                RootType.GENERIC_SU -> "su"
                                RootType.NONE -> ""
                            }
                        )
                        val version = rootInfo.kernelSuVersion ?: rootInfo.suVersion
                        if (!version.isNullOrBlank()) {
                            append(" ($version)")
                        }
                    }
                } else {
                    null
                }

                BackendPriorityRow(
                    priorityIndex = 1,
                    title = stringResource(R.string.executor_backend_root),
                    detail = rootDetail,
                    isActive = activeBackend == ExecutionBackend.ROOT,
                    isAvailable = rootInfo.hasRoot,
                    activeColor = if (isDark) AnzukuStatusColors.RootDark else AnzukuStatusColors.RootLight
                )

                val shizukuDetail = if (shizukuInfo.isReady) {
                    "UID ${shizukuInfo.uid}"
                } else {
                    null
                }
                BackendPriorityRow(
                    priorityIndex = 2,
                    title = stringResource(R.string.executor_backend_shizuku),
                    detail = shizukuDetail,
                    isActive = activeBackend == ExecutionBackend.SHIZUKU,
                    isAvailable = shizukuInfo.isReady,
                    activeColor = if (isDark) AnzukuStatusColors.ShizukuDark else AnzukuStatusColors.ShizukuLight
                )

                BackendPriorityRow(
                    priorityIndex = 3,
                    title = stringResource(R.string.executor_backend_normal),
                    detail = "sh",
                    isActive = activeBackend == ExecutionBackend.NORMAL,
                    isAvailable = true,
                    activeColor = MaterialTheme.colorScheme.secondary
                )
            }

            FilledTonalButton(
                onClick = onRunSelfTest,
                enabled = !isTesting,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (isTesting) R.string.executor_testing_button else R.string.executor_test_button
                    )
                )
            }

            lastResult?.let { result ->
                CommandOutputConsole(result = result)
            }
        }
    }
}

@Composable
private fun BackendPriorityRow(
    priorityIndex: Int,
    title: String,
    detail: String?,
    isActive: Boolean,
    isAvailable: Boolean,
    activeColor: Color
) {
    val stateLabel = when {
        isActive -> stringResource(R.string.executor_state_active)
        isAvailable -> stringResource(R.string.executor_state_ready)
        else -> stringResource(R.string.executor_state_unavailable)
    }

    val badgeColor = when {
        isActive -> activeColor
        isAvailable -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) {
            activeColor.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (isActive) {
            BorderStroke(1.dp, activeColor.copy(alpha = 0.45f))
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = priorityIndex.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeColor
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!detail.isNullOrBlank()) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = badgeColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = stateLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CommandOutputConsole(result: CommandResult) {
    val backendName = when (result.backend) {
        ExecutionBackend.ROOT -> stringResource(R.string.executor_backend_root)
        ExecutionBackend.SHIZUKU -> stringResource(R.string.executor_backend_shizuku)
        ExecutionBackend.NORMAL -> stringResource(R.string.executor_backend_normal)
    }

    val outputBody = when {
        result.timedOut -> stringResource(R.string.executor_result_timeout)
        result.combinedOutput.isNotBlank() -> result.combinedOutput
        else -> stringResource(R.string.executor_result_empty)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(
                    R.string.executor_result_meta,
                    backendName,
                    result.exitCode,
                    result.durationMs
                ),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (result.isSuccess) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
            SelectionContainer {
                Text(
                    text = "$ ${result.command}\n$outputBody",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 18.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActivationGuideCard(
    onOpenDeveloperOptions: () -> Unit,
    onOpenShizuku: () -> Unit,
    onCopyAdbCommand: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.shizuku_guide_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text(
                        text = stringResource(R.string.shizuku_guide_tab_wireless),
                        maxLines = 1
                    )
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text(
                        text = stringResource(R.string.shizuku_guide_tab_adb),
                        maxLines = 1
                    )
                }
            }

            if (selectedTab == 0) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideStepRow(number = 1, text = stringResource(R.string.shizuku_guide_wireless_step1))
                    GuideStepRow(number = 2, text = stringResource(R.string.shizuku_guide_wireless_step2))
                    GuideStepRow(number = 3, text = stringResource(R.string.shizuku_guide_wireless_step3))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onOpenDeveloperOptions,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeveloperMode,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.shizuku_action_open_dev_options))
                    }
                    OutlinedButton(
                        onClick = onOpenShizuku,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.shizuku_action_open_app))
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuideStepRow(number = 1, text = stringResource(R.string.shizuku_guide_adb_step1))
                    GuideStepRow(number = 2, text = stringResource(R.string.shizuku_guide_adb_step2))
                    GuideStepRow(number = 3, text = stringResource(R.string.shizuku_guide_adb_step3))
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SelectionContainer(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = ShizukuManager.ADB_START_COMMAND,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = onCopyAdbCommand) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.shizuku_action_copy_cmd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideStepRow(
    number: Int,
    text: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MetadataChip(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private data class StatusPresentation(
    val color: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val titleRes: Int,
    val descRes: Int
)
