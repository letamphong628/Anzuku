package com.anzuku.toolkit.data.advanced

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.provider.Settings
import android.view.Display
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.domain.model.ExecutionBackend
import com.anzuku.toolkit.domain.model.GamingAction
import com.anzuku.toolkit.domain.model.GamingActionReport
import com.anzuku.toolkit.domain.model.GamingBoostState
import com.anzuku.toolkit.domain.model.GamingStepResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Gaming Optimization (Beta).
 *
 * Every profile is a list of real Android shell commands executed through the unified
 * [com.anzuku.toolkit.core.shell.CommandExecutor] (Root -> Shizuku/ADB Wireless). Commands are run one
 * by one: a command that the current ROM does not support (OEM differences on ColorOS, Realme UI,
 * One UI, HyperOS...) is reported as "skipped" instead of aborting the whole profile.
 */
class GamingBoostRepository(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(): GamingBoostState {
        val bootCount = currentBootCount()
        // Fixed-performance mode and thermal override are NOT persistent across reboots.
        val maxPowerStillValid = prefs.getInt(KEY_MAX_POWER_BOOT, -1) == bootCount && bootCount >= 0
        return GamingBoostState(
            maxPowerActive = prefs.getBoolean(KEY_MAX_POWER, false) && maxPowerStillValid,
            gameOptimizationActive = prefs.getBoolean(KEY_GAME_OPT, false),
            highFpsActive = prefs.getBoolean(KEY_HIGH_FPS, false),
            hardwareAccelerationActive = prefs.getBoolean(KEY_HW_ACCEL, false)
        )
    }

    /** Returns the exact commands a profile will execute (shown in the confirmation dialog). */
    suspend fun commandsFor(action: GamingAction): List<String> = withContext(Dispatchers.IO) {
        when (action) {
            GamingAction.MAX_POWER -> maxPowerCommands()
            GamingAction.GAME_OPTIMIZATION -> gameOptimizationCommands(installedGames())
            GamingAction.HIGH_FPS -> highFpsCommands(maxSupportedRefreshRate())
            GamingAction.HARDWARE_ACCELERATION -> hardwareAccelerationCommands()
            GamingAction.FREE_RAM -> freeRamCommands(isRoot = resolveBackend() == ExecutionBackend.ROOT)
            GamingAction.RESET -> resetCommands(installedGames())
        }
    }

    suspend fun execute(action: GamingAction): GamingActionReport = withContext(Dispatchers.IO) {
        val backend = resolveBackend()
        val commands = commandsFor(action)
        val steps = commands.map { cmd -> runStep(cmd) }
        val report = GamingActionReport(action = action, backend = backend, steps = steps)
        if (report.appliedCount > 0) persistState(action)
        report
    }

    // -------------------------------------------------------------------------
    // Profiles
    // -------------------------------------------------------------------------

    private fun maxPowerCommands(): List<String> = buildList {
        // Android 12+: PowerHAL fixed performance mode (sustained max clocks, no DVFS ramp-down).
        add("cmd power set-fixed-performance-mode-enabled true")
        // Turn off Battery Saver + adaptive battery saver so the CPU/GPU are not capped.
        add("cmd power set-mode 0")
        add("cmd power set-adaptive-power-saver-enabled false")
        add("settings put global low_power 0")
        // Report thermal status NONE to apps/games so they do not self-throttle (ADPF / Thermal API).
        add("cmd thermalservice override-status 0")
    }

    private fun gameOptimizationCommands(games: List<String>): List<String> = buildList {
        if (games.isEmpty()) {
            add("cmd game list-configs android")
            return@buildList
        }
        for (pkg in games) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Android 12+ GameManager: request performance mode for this game.
                add("cmd game mode performance $pkg")
            }
            // Exempt from Doze / App Standby so it is not frozen or restricted in background.
            add("dumpsys deviceidle whitelist +$pkg")
            add("cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow")
            add("am set-standby-bucket $pkg active")
        }
    }

    private fun highFpsCommands(maxHz: Float): List<String> {
        val hz = String.format(Locale.US, "%.1f", maxHz)
        return listOf(
            "settings put system peak_refresh_rate $hz",
            "settings put system min_refresh_rate $hz",
            "settings put global window_animation_scale 0.5",
            "settings put global transition_animation_scale 0.5",
            "settings put global animator_duration_scale 0.5"
        )
    }

    private fun hardwareAccelerationCommands(): List<String> = buildList {
        // Android 12+: skip expensive cross-window blur composition on the GPU.
        add("settings put global disable_window_blurs 1")
        // Use the updatable (game) GPU driver for all apps when the device ships one.
        add("settings put global updatable_driver_all_apps 1")
        // Ensure GPU debug layers / HWUI profiling overhead are off.
        add("settings put global enable_gpu_debug_layers 0")
        add("setprop debug.hwui.profile false")
        add("setprop debug.hwui.overdraw false")
        // HWUI ADPF hints: lets the renderer request CPU boosts for each frame (Android 12+).
        add("setprop debug.hwui.use_hint_manager true")
    }

    private fun freeRamCommands(isRoot: Boolean): List<String> = buildList {
        add("am kill-all")
        add("pm trim-caches 999G")
        add("device_config put activity_manager max_cached_processes 24")
        if (isRoot) {
            add("sync && echo 3 > /proc/sys/vm/drop_caches")
        }
    }

    private fun resetCommands(games: List<String>): List<String> = buildList {
        add("cmd power set-fixed-performance-mode-enabled false")
        add("cmd power set-adaptive-power-saver-enabled true")
        add("cmd thermalservice reset")
        add("settings delete system peak_refresh_rate")
        add("settings delete system min_refresh_rate")
        add("settings put global window_animation_scale 1.0")
        add("settings put global transition_animation_scale 1.0")
        add("settings put global animator_duration_scale 1.0")
        add("settings put global disable_window_blurs 0")
        add("settings delete global updatable_driver_all_apps")
        add("setprop debug.hwui.use_hint_manager ''")
        add("device_config delete activity_manager max_cached_processes")
        for (pkg in games) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add("cmd game mode standard $pkg")
            }
            add("dumpsys deviceidle whitelist -$pkg")
            add("cmd appops set $pkg RUN_ANY_IN_BACKGROUND default")
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private suspend fun runStep(cmd: String): GamingStepResult {
        val result = AnzukuCore.commandExecutor.execute(cmd, timeoutMs = 20_000L)
        val output = result.combinedOutput.trim()
        val unsupported = !result.isSuccess || UNSUPPORTED_MARKERS.any { output.contains(it, ignoreCase = true) }
        return GamingStepResult(
            command = cmd,
            applied = !unsupported,
            output = output.lineSequence().firstOrNull { it.isNotBlank() }?.take(160).orEmpty()
        )
    }

    private suspend fun resolveBackend(): ExecutionBackend =
        runCatching { AnzukuCore.commandExecutor.resolveActiveBackend() }.getOrDefault(ExecutionBackend.NORMAL)

    private fun persistState(action: GamingAction) {
        val editor = prefs.edit()
        when (action) {
            GamingAction.MAX_POWER -> editor
                .putBoolean(KEY_MAX_POWER, true)
                .putInt(KEY_MAX_POWER_BOOT, currentBootCount())
            GamingAction.GAME_OPTIMIZATION -> editor.putBoolean(KEY_GAME_OPT, true)
            GamingAction.HIGH_FPS -> editor.putBoolean(KEY_HIGH_FPS, true)
            GamingAction.HARDWARE_ACCELERATION -> editor.putBoolean(KEY_HW_ACCEL, true)
            GamingAction.FREE_RAM -> Unit
            GamingAction.RESET -> editor.clear()
        }
        editor.apply()
    }

    private fun currentBootCount(): Int = runCatching {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
    }.getOrDefault(-1)

    private fun maxSupportedRefreshRate(): Float {
        val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        return runCatching {
            displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
                ?.supportedModes
                ?.maxOfOrNull { it.refreshRate.roundToInt() }
                ?.toFloat()
        }.getOrNull()?.coerceIn(60f, 240f) ?: 60f
    }

    /** Installed user apps declared as games (category GAME or legacy FLAG_IS_GAME). */
    @Suppress("DEPRECATION")
    private fun installedGames(): List<String> = runCatching {
        appContext.packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .asSequence()
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .filter { it.category == ApplicationInfo.CATEGORY_GAME || it.flags and ApplicationInfo.FLAG_IS_GAME != 0 }
            .map { it.packageName }
            .filter { PACKAGE_REGEX.matches(it) }
            .sorted()
            .take(MAX_GAMES)
            .toList()
    }.getOrDefault(emptyList())

    companion object {
        private const val PREFS_NAME = "anzuku_gaming_boost"
        private const val KEY_MAX_POWER = "max_power"
        private const val KEY_MAX_POWER_BOOT = "max_power_boot"
        private const val KEY_GAME_OPT = "game_opt"
        private const val KEY_HIGH_FPS = "high_fps"
        private const val KEY_HW_ACCEL = "hw_accel"
        private const val MAX_GAMES = 30
        private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
        private val UNSUPPORTED_MARKERS = listOf(
            "Unknown command",
            "Unknown option",
            "No shell command implementation",
            "Can't find service",
            "not found",
            "Exception",
            "Error:",
            "Permission denial",
            "not supported"
        )
    }
}
