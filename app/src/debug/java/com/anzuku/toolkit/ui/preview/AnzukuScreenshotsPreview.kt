package com.anzuku.toolkit.ui.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.anzuku.toolkit.core.locale.AppLanguage
import com.anzuku.toolkit.domain.model.AnimationScales
import com.anzuku.toolkit.domain.model.AppChoiceItem
import com.anzuku.toolkit.domain.model.AppInstallState
import com.anzuku.toolkit.domain.model.AppOpEntry
import com.anzuku.toolkit.domain.model.AppOpMode
import com.anzuku.toolkit.domain.model.AppThemeMode
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.CpuPolicyInfo
import com.anzuku.toolkit.domain.model.DebloatAppItem
import com.anzuku.toolkit.domain.model.DebloatFilter
import com.anzuku.toolkit.domain.model.DebloatSafetyLevel
import com.anzuku.toolkit.domain.model.DeviceHardwareInfo
import com.anzuku.toolkit.domain.model.DisplayDensityInfo
import com.anzuku.toolkit.domain.model.DisplayResolutionInfo
import com.anzuku.toolkit.domain.model.ExecutionBackend
import com.anzuku.toolkit.domain.model.GamingAction
import com.anzuku.toolkit.domain.model.GamingActionReport
import com.anzuku.toolkit.domain.model.GamingBoostState
import com.anzuku.toolkit.domain.model.GamingStepResult
import com.anzuku.toolkit.domain.model.HardwareRecommendation
import com.anzuku.toolkit.domain.model.KernelSuModule
import com.anzuku.toolkit.domain.model.KernelSystemInfo
import com.anzuku.toolkit.domain.model.ManagedAppOp
import com.anzuku.toolkit.domain.model.OptimizationProfile
import com.anzuku.toolkit.domain.model.PrivilegeMode
import com.anzuku.toolkit.domain.model.QuickSnippet
import com.anzuku.toolkit.domain.model.RecommendationReason
import com.anzuku.toolkit.domain.model.RefreshRateInfo
import com.anzuku.toolkit.domain.model.RootInfo
import com.anzuku.toolkit.domain.model.RootType
import com.anzuku.toolkit.domain.model.ShizukuInfo
import com.anzuku.toolkit.domain.model.ShizukuStatus
import com.anzuku.toolkit.domain.model.SuperuserApp
import com.anzuku.toolkit.domain.model.TerminalColorTheme
import com.anzuku.toolkit.domain.model.TerminalFontOption
import com.anzuku.toolkit.domain.model.TerminalSettings
import com.anzuku.toolkit.domain.model.TerminalShellMode
import com.anzuku.toolkit.domain.model.ThemeSettings
import com.anzuku.toolkit.domain.model.ZramInfo
import com.anzuku.toolkit.ui.components.TermsOfServiceContent
import com.anzuku.toolkit.ui.navigation.AnzukuBottomBar
import com.anzuku.toolkit.ui.navigation.AnzukuDestination
import com.anzuku.toolkit.ui.navigation.AnzukuTopBar
import com.anzuku.toolkit.ui.screens.advanced.AboutAnzukuCard
import com.anzuku.toolkit.ui.screens.advanced.AdvancedScreenContent
import com.anzuku.toolkit.ui.screens.advanced.AdvancedUiState
import com.anzuku.toolkit.ui.screens.advanced.GamingOptimizationSheetContent
import com.anzuku.toolkit.ui.screens.debloat.DebloatScreenContent
import com.anzuku.toolkit.ui.screens.debloat.DebloatUiState
import com.anzuku.toolkit.ui.screens.kernelsu.KernelSuScreenContent
import com.anzuku.toolkit.ui.screens.kernelsu.KernelSuUiState
import com.anzuku.toolkit.ui.screens.optimize.OptimizeScreenContent
import com.anzuku.toolkit.ui.screens.optimize.OptimizeUiState
import com.anzuku.toolkit.ui.screens.shizuku.ShizukuScreenContent
import com.anzuku.toolkit.ui.screens.shizuku.ShizukuUiState
import com.anzuku.toolkit.ui.screens.terminal.TerminalScreenContent
import com.anzuku.toolkit.ui.screens.terminal.TerminalUiState
import com.anzuku.toolkit.ui.theme.AnzukuTheme

private const val PHONE_SPEC = "spec:width=412dp,height=915dp,dpi=420"

@Composable
private fun AnzukuPreviewFrame(
    themeMode: AppThemeMode,
    language: AppLanguage,
    privilegeMode: PrivilegeMode,
    currentDestination: AnzukuDestination,
    content: @Composable (Modifier) -> Unit
) {
    AnzukuTheme(
        themeSettings = ThemeSettings(
            themeMode = themeMode,
            dynamicColor = false
        )
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                AnzukuTopBar(
                    currentLanguage = language,
                    privilegeMode = privilegeMode,
                    isCheckingPrivilege = false,
                    onToggleLanguage = {},
                    onOpenThemeSheet = {},
                    onPrivilegeBadgeClick = {}
                )
            },
            bottomBar = {
                AnzukuBottomBar(
                    destinations = AnzukuDestination.visibleTabs(privilegeMode.hasRootAccess),
                    currentRoute = currentDestination.route,
                    onNavigate = {}
                )
            }
        ) { innerPadding ->
            content(Modifier.padding(innerPadding))
        }
    }
}

private fun sampleShizukuAdbState() = ShizukuUiState(
    shizukuInfo = ShizukuInfo(
        status = ShizukuStatus.RUNNING_ADB,
        isInstalled = true,
        isBinderAlive = true,
        isPermissionGranted = true,
        uid = 2000,
        apiVersion = 13,
        patchVersion = 5,
        seLinuxContext = "u:r:shell:s0",
        isUserServiceBound = true
    ),
    rootInfo = RootInfo(hasRoot = false),
    activeBackend = ExecutionBackend.SHIZUKU,
    lastTestResult = CommandResult(
        command = "id && uname -rs",
        exitCode = 0,
        stdout = "uid=2000(shell) gid=2000(shell) context=u:r:shell:s0\nLinux 6.1.75-android14-11",
        stderr = "",
        backend = ExecutionBackend.SHIZUKU,
        durationMs = 18L
    )
)

private fun sampleShizukuRootState() = ShizukuUiState(
    shizukuInfo = ShizukuInfo(
        status = ShizukuStatus.RUNNING_ROOT,
        isInstalled = true,
        isBinderAlive = true,
        isPermissionGranted = true,
        uid = 0,
        apiVersion = 13,
        patchVersion = 5,
        seLinuxContext = "u:r:su:s0",
        isUserServiceBound = true
    ),
    rootInfo = RootInfo(
        hasRoot = true,
        isTempRoot = false,
        rootType = RootType.KERNELSU,
        suBinaryPath = "/data/adb/ksu/bin/su",
        suVersion = "v1.0.2 (11986)",
        ksudPath = "/data/adb/ksud",
        kernelSuVersion = "v1.0.2 (11986)"
    ),
    activeBackend = ExecutionBackend.ROOT,
    lastTestResult = CommandResult(
        command = "id && uname -rs",
        exitCode = 0,
        stdout = "uid=0(root) gid=0(root) groups=0(root) context=u:r:su:s0\nLinux 6.1.75-android14-11",
        stderr = "",
        backend = ExecutionBackend.ROOT,
        durationMs = 9L
    )
)

private fun sampleDebloatApps(): List<DebloatAppItem> = listOf(
    DebloatAppItem(
        packageName = "com.miui.msa.global",
        appName = "MSA (MIUI System Ads)",
        versionName = "14.2.0",
        isSystemApp = true,
        isUpdatedSystemApp = false,
        installState = AppInstallState.UNINSTALLED_FOR_USER,
        safetyLevel = DebloatSafetyLevel.RECOMMENDED,
        apkSizeBytes = 14_820_000L
    ),
    DebloatAppItem(
        packageName = "com.miui.analytics",
        appName = "Analytics",
        versionName = "2.9.8",
        isSystemApp = true,
        isUpdatedSystemApp = false,
        installState = AppInstallState.DISABLED,
        safetyLevel = DebloatSafetyLevel.RECOMMENDED,
        apkSizeBytes = 6_450_000L
    ),
    DebloatAppItem(
        packageName = "com.facebook.system",
        appName = "Meta App Installer",
        versionName = "112.0.1",
        isSystemApp = true,
        isUpdatedSystemApp = false,
        installState = AppInstallState.ENABLED,
        safetyLevel = DebloatSafetyLevel.RECOMMENDED,
        apkSizeBytes = 4_120_000L
    ),
    DebloatAppItem(
        packageName = "com.miui.cloudservice",
        appName = "Xiaomi Cloud",
        versionName = "1.12.0",
        isSystemApp = true,
        isUpdatedSystemApp = true,
        installState = AppInstallState.ENABLED,
        safetyLevel = DebloatSafetyLevel.CAUTION,
        apkSizeBytes = 29_500_000L
    ),
    DebloatAppItem(
        packageName = "com.anzuku.toolkit",
        appName = "Anzuku",
        versionName = "1.0.0",
        isSystemApp = false,
        isUpdatedSystemApp = false,
        installState = AppInstallState.ENABLED,
        safetyLevel = DebloatSafetyLevel.EXPERT,
        apkSizeBytes = 18_400_000L
    )
)

private fun sampleKernelSuState() = KernelSuUiState(
    kernelInfo = KernelSystemInfo(
        unameFull = "Linux localhost 6.1.75-android14-11-g9a8c32f #1 SMP PREEMPT arm64",
        kernelRelease = "6.1.75-android14-11-g9a8c32f",
        seLinuxStatus = "Enforcing",
        rootType = RootType.KERNELSU,
        rootVersion = "v1.0.2 (11986)",
        suBinaryPath = "/data/adb/ksu/bin/su",
        ksudPath = "/data/adb/ksud",
        hasKsud = true,
        moduleDirExists = true
    ),
    modules = listOf(
        KernelSuModule(
            id = "zygisk_next",
            name = "Zygisk Next",
            version = "v1.2.5",
            versionCode = "452",
            author = "Dr-TSNG",
            description = "Standalone Zygisk implementation providing Zygisk API support for KernelSU.",
            isEnabled = true,
            isMarkedForRemoval = false,
            isUpdatedPendingReboot = false
        ),
        KernelSuModule(
            id = "playintegrityfix",
            name = "Play Integrity Fix",
            version = "v18.4",
            versionCode = "18400",
            author = "chiteroman",
            description = "Fix Play Integrity device & basic verdicts on custom kernels.",
            isEnabled = true,
            isMarkedForRemoval = false,
            isUpdatedPendingReboot = true
        ),
        KernelSuModule(
            id = "systemless_hosts",
            name = "Systemless Hosts",
            version = "v1.0",
            versionCode = "10",
            author = "tiann",
            description = "Mounts custom /system/etc/hosts overlay for AdAway.",
            isEnabled = false,
            isMarkedForRemoval = false,
            isUpdatedPendingReboot = false
        )
    ),
    superuserApps = listOf(
        SuperuserApp("com.anzuku.toolkit", "Anzuku", 10284, "KernelSU Profile"),
        SuperuserApp("moe.shizuku.privileged.api", "Shizuku", 10212, "KernelSU"),
        SuperuserApp("com.termux", "Termux", 10265, "KernelSU")
    ),
    isLoading = false,
    needsRebootHint = true
)

private fun sampleOptimizeState() = OptimizeUiState(
    hardwareInfo = DeviceHardwareInfo(
        manufacturer = "Xiaomi",
        model = "23116PN5BC (Xiaomi 14)",
        hardware = "qcom",
        boardPlatform = "pineapple",
        socName = "SM8650-AB Snapdragon 8 Gen 3",
        androidRelease = "15",
        sdkInt = 35,
        primaryAbi = "arm64-v8a",
        cpuCores = 8,
        totalRamBytes = 12L * 1024 * 1024 * 1024,
        availableRamBytes = 5_200_000_000L,
        totalStorageBytes = 256L * 1024 * 1024 * 1024,
        availableStorageBytes = 142L * 1024 * 1024 * 1024
    ),
    recommendation = HardwareRecommendation(
        recommendedProfile = OptimizationProfile.PERFORMANCE,
        reason = RecommendationReason.FLAGSHIP_HIGH_RAM,
        detectedChipFamily = "Qualcomm Snapdragon"
    ),
    selectedProfile = OptimizationProfile.PERFORMANCE,
    canExecutePrivilegedActions = true,
    isLoadingHardware = false,
    logLines = listOf(
        "=== Profile: PERFORMANCE ===",
        "[1/3] $ pm trim-caches 2G",
        "exit=0 (184 ms)",
        "[2/3] $ am kill-all",
        "exit=0 (62 ms)",
        "[3/3] $ cmd package compile -m speed-profile -a",
        "Success (214 packages compiled)"
    )
)

private fun sampleAdvancedState(hasRoot: Boolean) = AdvancedUiState(
    hasShizukuOrRoot = true,
    hasRootAccess = hasRoot,
    isLoading = false,
    densityInfo = DisplayDensityInfo(physicalDensity = 480, overrideDensity = 420),
    animationScales = AnimationScales(windowScale = 0.5f, transitionScale = 0.5f, animatorScale = 0.5f),
    refreshRateInfo = RefreshRateInfo(
        supportedRates = listOf(60f, 90f, 120f),
        peakRefreshRate = 120f,
        minRefreshRate = 120f
    ),
    themeSettings = ThemeSettings(
        themeMode = if (hasRoot) AppThemeMode.DARK else AppThemeMode.LIGHT,
        dynamicColor = true
    ),
    resolutionInfo = DisplayResolutionInfo(
        physicalWidth = 1080,
        physicalHeight = 2400,
        overrideWidth = 864,
        overrideHeight = 1920
    ),
    gamingState = GamingBoostState(
        maxPowerActive = true,
        gameOptimizationActive = true,
        highFpsActive = true,
        hardwareAccelerationActive = false
    ),
    gamingBackend = if (hasRoot) ExecutionBackend.ROOT else ExecutionBackend.SHIZUKU,
    gamingReports = listOf(
        GamingActionReport(
            action = GamingAction.MAX_POWER,
            backend = if (hasRoot) ExecutionBackend.ROOT else ExecutionBackend.SHIZUKU,
            steps = listOf(
                GamingStepResult("cmd power set-fixed-performance-mode-enabled true", true, ""),
                GamingStepResult("cmd power set-mode 0", true, ""),
                GamingStepResult("cmd thermalservice override-status 0", true, ""),
                GamingStepResult("settings put global low_power 0", true, "")
            )
        )
    ),
    selectedApp = AppChoiceItem("com.facebook.katana", "Facebook"),
    appOpsEntries = listOf(
        AppOpEntry(ManagedAppOp.RUN_IN_BACKGROUND, "ignore"),
        AppOpEntry(ManagedAppOp.RUN_ANY_IN_BACKGROUND, "ignore"),
        AppOpEntry(ManagedAppOp.WAKE_LOCK, "allow"),
        AppOpEntry(ManagedAppOp.START_FOREGROUND, "default")
    ),
    cpuPolicies = if (hasRoot) {
        listOf(
            CpuPolicyInfo(
                policyName = "policy0",
                currentGovernor = "schedutil",
                availableGovernors = listOf("schedutil", "performance", "powersave", "walt"),
                initialGovernor = "schedutil"
            ),
            CpuPolicyInfo(
                policyName = "policy7",
                currentGovernor = "performance",
                availableGovernors = listOf("schedutil", "performance", "walt"),
                initialGovernor = "schedutil"
            )
        )
    } else {
        emptyList()
    },
    zramInfo = if (hasRoot) {
        ZramInfo(
            swappiness = 60,
            initialSwappiness = 60,
            zramDiskSizeBytes = 4L * 1024 * 1024 * 1024,
            compAlgorithm = "lz4"
        )
    } else {
        ZramInfo()
    },
    propKeyInput = "persist.sys.fflag.override.settings_fuse",
    propValueInput = "true",
    originalPropValues = mapOf("persist.sys.fflag.override.settings_fuse" to "false")
)

private fun sampleTerminalState(
    mode: TerminalShellMode,
    theme: TerminalColorTheme
) = TerminalUiState(
    shellMode = mode,
    settings = TerminalSettings(
        colorTheme = theme,
        fontSizeSp = 13,
        fontOption = TerminalFontOption.JETBRAINS_MONO,
        showExtraKeys = true
    ),
    snippets = listOf(
        QuickSnippet("1", "List Packages", "pm list packages"),
        QuickSnippet("2", "Reset DPI", "wm density reset")
    ),
    hasRootAccess = true,
    isShizukuReady = true,
    isTermuxInstalled = true,
    ctrlArmed = mode == TerminalShellMode.SHIZUKU
)

// =============================================================================
// FULL-SCREEN APP PREVIEWS FOR SCREENSHOT GENERATION
// =============================================================================

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview00_TermsOfServiceVi() {
    AnzukuTheme(themeSettings = ThemeSettings(AppThemeMode.LIGHT, dynamicColor = false)) {
        TermsOfServiceContent(
            requireAcceptance = true,
            currentLanguage = AppLanguage.VI,
            onSelectLanguage = {},
            onAccept = {},
            onExit = {},
            onClose = {},
            initiallyChecked = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        )
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "en")
@Composable
fun Preview01_ShizukuLightEn() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.LIGHT,
        language = AppLanguage.EN,
        privilegeMode = PrivilegeMode.SHIZUKU,
        currentDestination = AnzukuDestination.Shizuku
    ) { mod ->
        ShizukuScreenContent(uiState = sampleShizukuAdbState(), modifier = mod)
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview02_ShizukuDarkRootVi() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.DARK,
        language = AppLanguage.VI,
        privilegeMode = PrivilegeMode.ROOT,
        currentDestination = AnzukuDestination.Shizuku
    ) { mod ->
        ShizukuScreenContent(uiState = sampleShizukuRootState(), modifier = mod)
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview03_DebloatVi() {
    val apps = sampleDebloatApps()
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.LIGHT,
        language = AppLanguage.VI,
        privilegeMode = PrivilegeMode.SHIZUKU,
        currentDestination = AnzukuDestination.Debloat
    ) { mod ->
        DebloatScreenContent(
            uiState = DebloatUiState(
                allApps = apps,
                filteredApps = apps,
                selectedFilter = DebloatFilter.ALL,
                filterCounts = mapOf(
                    DebloatFilter.ALL to 184,
                    DebloatFilter.SYSTEM to 132,
                    DebloatFilter.RECOMMENDED to 24,
                    DebloatFilter.CAUTION to 108,
                    DebloatFilter.REMOVED_OR_DISABLED to 12
                ),
                isLoading = false,
                canExecutePrivilegedActions = true
            ),
            modifier = mod
        )
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview04_KernelSuModulesVi() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.DARK,
        language = AppLanguage.VI,
        privilegeMode = PrivilegeMode.ROOT,
        currentDestination = AnzukuDestination.KernelSu
    ) { mod ->
        KernelSuScreenContent(
            uiState = sampleKernelSuState(),
            initialSection = 0,
            modifier = mod
        )
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "en")
@Composable
fun Preview05_KernelSuSuperuserEn() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.LIGHT,
        language = AppLanguage.EN,
        privilegeMode = PrivilegeMode.ROOT,
        currentDestination = AnzukuDestination.KernelSu
    ) { mod ->
        KernelSuScreenContent(
            uiState = sampleKernelSuState(),
            initialSection = 1,
            modifier = mod
        )
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview06_OptimizeVi() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.LIGHT,
        language = AppLanguage.VI,
        privilegeMode = PrivilegeMode.SHIZUKU,
        currentDestination = AnzukuDestination.Optimize
    ) { mod ->
        OptimizeScreenContent(uiState = sampleOptimizeState(), modifier = mod)
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview07_AdvancedShizukuVi() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.LIGHT,
        language = AppLanguage.VI,
        privilegeMode = PrivilegeMode.SHIZUKU,
        currentDestination = AnzukuDestination.Advanced
    ) { mod ->
        AdvancedScreenContent(uiState = sampleAdvancedState(hasRoot = false), modifier = mod)
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview08_AdvancedRootDarkVi() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.DARK,
        language = AppLanguage.VI,
        privilegeMode = PrivilegeMode.ROOT,
        currentDestination = AnzukuDestination.Advanced
    ) { mod ->
        AdvancedScreenContent(uiState = sampleAdvancedState(hasRoot = true), modifier = mod)
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview08b_GamingOptimizationBetaVi() {
    val state = sampleAdvancedState(hasRoot = false)
    AnzukuTheme(themeSettings = ThemeSettings(AppThemeMode.DARK, dynamicColor = false)) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            GamingOptimizationSheetContent(
                enabled = true,
                backend = ExecutionBackend.SHIZUKU,
                state = state.gamingState,
                runningAction = null,
                reports = state.gamingReports,
                onAction = {},
                modifier = Modifier.padding(top = 24.dp)
            )
        }
    }
}

@Preview(device = "spec:width=412dp,height=480dp,dpi=420", showBackground = true, locale = "vi")
@Composable
fun Preview08c_AboutAnzukuR1Vi() {
    AnzukuTheme(themeSettings = ThemeSettings(AppThemeMode.LIGHT, dynamicColor = false)) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                AboutAnzukuCard(
                    versionName = "r1.2",
                    onOpenGithub = {},
                    onOpenTerms = {}
                )
            }
        }
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview09_TerminalDraculaVi() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.DARK,
        language = AppLanguage.VI,
        privilegeMode = PrivilegeMode.ROOT,
        currentDestination = AnzukuDestination.Terminal
    ) { mod ->
        TerminalScreenContent(
            uiState = sampleTerminalState(
                mode = TerminalShellMode.SHIZUKU,
                theme = TerminalColorTheme.DRACULA
            ),
            modifier = mod
        )
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "en")
@Composable
fun Preview10_TerminalAmoledEn() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.AMOLED,
        language = AppLanguage.EN,
        privilegeMode = PrivilegeMode.ROOT,
        currentDestination = AnzukuDestination.Terminal
    ) { mod ->
        TerminalScreenContent(
            uiState = sampleTerminalState(
                mode = TerminalShellMode.ROOT,
                theme = TerminalColorTheme.AMOLED_BLACK
            ),
            modifier = mod
        )
    }
}

@Preview(device = PHONE_SPEC, showBackground = true, locale = "vi")
@Composable
fun Preview11_AmoledShizukuVi() {
    AnzukuPreviewFrame(
        themeMode = AppThemeMode.AMOLED,
        language = AppLanguage.VI,
        privilegeMode = PrivilegeMode.ROOT,
        currentDestination = AnzukuDestination.Shizuku
    ) { mod ->
        ShizukuScreenContent(uiState = sampleShizukuRootState(), modifier = mod)
    }
}

@Preview(device = "spec:width=412dp,height=420dp,dpi=420", showBackground = true, locale = "vi")
@Composable
fun Preview12_BottomBarShowcase() {
    Column(
        modifier = Modifier.padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AnzukuTheme(themeSettings = ThemeSettings(AppThemeMode.LIGHT, dynamicColor = false)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Light — 5 Tabs (KernelSU hidden)",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                AnzukuBottomBar(
                    destinations = AnzukuDestination.visibleTabs(hasRootAccess = false),
                    currentRoute = AnzukuDestination.Shizuku.route,
                    onNavigate = {}
                )
            }
        }
        AnzukuTheme(themeSettings = ThemeSettings(AppThemeMode.DARK, dynamicColor = false)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Dark — 6 Tabs (KernelSU visible)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                AnzukuBottomBar(
                    destinations = AnzukuDestination.visibleTabs(hasRootAccess = true),
                    currentRoute = AnzukuDestination.KernelSu.route,
                    onNavigate = {}
                )
            }
        }
        AnzukuTheme(themeSettings = ThemeSettings(AppThemeMode.AMOLED, dynamicColor = false)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "AMOLED — 6 Tabs (Terminal selected)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                AnzukuBottomBar(
                    destinations = AnzukuDestination.visibleTabs(hasRootAccess = true),
                    currentRoute = AnzukuDestination.Terminal.route,
                    onNavigate = {}
                )
            }
        }
    }
}
