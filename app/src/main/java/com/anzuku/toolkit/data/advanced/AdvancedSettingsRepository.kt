package com.anzuku.toolkit.data.advanced

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.domain.model.AnimationScales
import com.anzuku.toolkit.domain.model.AppChoiceItem
import com.anzuku.toolkit.domain.model.AppOpEntry
import com.anzuku.toolkit.domain.model.AppOpMode
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.CpuPolicyInfo
import com.anzuku.toolkit.domain.model.DisplayDensityInfo
import com.anzuku.toolkit.domain.model.DisplayResolutionInfo
import com.anzuku.toolkit.domain.model.ExecutionBackend
import com.anzuku.toolkit.domain.model.ManagedAppOp
import com.anzuku.toolkit.domain.model.RefreshRateInfo
import com.anzuku.toolkit.domain.model.ZramInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Manages Shizuku-level system tweaks (DPI, animation scales, refresh rate, appops)
 * and Root-level tweaks (CPU governor, safe system properties, ZRAM / swappiness).
 */
class AdvancedSettingsRepository(private val appContext: Context) {

    // -------------------------------------------------------------------------
    // Shizuku / ADB Shell Tier
    // -------------------------------------------------------------------------

    suspend fun loadDisplayDensity(): DisplayDensityInfo = withContext(Dispatchers.IO) {
        val fallbackDpi = appContext.resources.displayMetrics.densityDpi
        val result = AnzukuCore.commandExecutor.execute("wm density", timeoutMs = 4_000L)
        if (!result.isSuccess) {
            return@withContext DisplayDensityInfo(physicalDensity = fallbackDpi)
        }
        val physical = PHYSICAL_DENSITY_REGEX.find(result.stdout)?.groupValues?.get(1)?.toIntOrNull()
            ?: fallbackDpi
        val overrideDpi = OVERRIDE_DENSITY_REGEX.find(result.stdout)?.groupValues?.get(1)?.toIntOrNull()
        DisplayDensityInfo(
            physicalDensity = physical,
            overrideDensity = overrideDpi
        )
    }

    suspend fun setDisplayDensity(dpi: Int): CommandResult {
        val safeDpi = dpi.coerceIn(200, 640)
        return AnzukuCore.commandExecutor.execute("wm density $safeDpi")
    }

    suspend fun resetDisplayDensity(): CommandResult {
        return AnzukuCore.commandExecutor.execute("wm density reset")
    }

    // ---- Built-in display resolution (default display only, no external display detection) ----

    suspend fun loadDisplayResolution(): DisplayResolutionInfo = withContext(Dispatchers.IO) {
        val result = AnzukuCore.commandExecutor.execute("wm size", timeoutMs = 4_000L)
        val physical = PHYSICAL_SIZE_REGEX.find(result.stdout)
        val override = OVERRIDE_SIZE_REGEX.find(result.stdout)
        if (physical != null) {
            return@withContext DisplayResolutionInfo(
                physicalWidth = physical.groupValues[1].toInt(),
                physicalHeight = physical.groupValues[2].toInt(),
                overrideWidth = override?.groupValues?.get(1)?.toIntOrNull(),
                overrideHeight = override?.groupValues?.get(2)?.toIntOrNull()
            )
        }
        // Fallback without privilege: read the built-in display mode via DisplayManager.
        val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val mode = runCatching { displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.mode }.getOrNull()
        if (mode != null) {
            DisplayResolutionInfo(
                physicalWidth = minOf(mode.physicalWidth, mode.physicalHeight),
                physicalHeight = maxOf(mode.physicalWidth, mode.physicalHeight)
            )
        } else {
            DisplayResolutionInfo()
        }
    }

    /**
     * Scales the built-in display to [percent] of its physical size, preserving aspect ratio,
     * and scales DPI proportionally so UI elements keep the same physical size.
     */
    suspend fun setDisplayResolution(
        percent: Int,
        resolution: DisplayResolutionInfo,
        physicalDensity: Int
    ): CommandResult {
        if (!resolution.isAvailable || percent >= 100) return resetDisplayResolution()
        val safePercent = percent.coerceIn(50, 99)
        val width = evenScaled(resolution.physicalWidth, safePercent)
        val height = evenScaled(resolution.physicalHeight, safePercent)
        val dpiPart = if (physicalDensity > 0) {
            " && wm density ${(physicalDensity * safePercent / 100f).roundToInt().coerceIn(120, 640)}"
        } else {
            ""
        }
        return AnzukuCore.commandExecutor.execute("wm size ${width}x$height$dpiPart")
    }

    suspend fun resetDisplayResolution(): CommandResult {
        return AnzukuCore.commandExecutor.execute("wm size reset && wm density reset")
    }

    private fun evenScaled(value: Int, percent: Int): Int {
        val scaled = (value * percent / 100f).roundToInt()
        return if (scaled % 2 == 0) scaled else scaled - 1
    }

    suspend fun loadAnimationScales(): AnimationScales = withContext(Dispatchers.IO) {
        val cmd = """
            echo "W=$(settings get global window_animation_scale 2>/dev/null)"
            echo "T=$(settings get global transition_animation_scale 2>/dev/null)"
            echo "A=$(settings get global animator_duration_scale 2>/dev/null)"
        """.trimIndent()
        val result = AnzukuCore.commandExecutor.execute(cmd, timeoutMs = 4_000L)
        val kv = parseKeyValues(result.stdout)
        AnimationScales(
            windowScale = parseScaleOrDefault(kv["W"]),
            transitionScale = parseScaleOrDefault(kv["T"]),
            animatorScale = parseScaleOrDefault(kv["A"])
        )
    }

    suspend fun setAnimationScales(scales: AnimationScales): CommandResult {
        val w = formatScale(scales.windowScale.coerceIn(0f, 3f))
        val t = formatScale(scales.transitionScale.coerceIn(0f, 3f))
        val a = formatScale(scales.animatorScale.coerceIn(0f, 3f))
        val cmd = "settings put global window_animation_scale $w && " +
            "settings put global transition_animation_scale $t && " +
            "settings put global animator_duration_scale $a"
        return AnzukuCore.commandExecutor.execute(cmd)
    }

    suspend fun resetAnimationScales(): CommandResult {
        return setAnimationScales(AnimationScales(1.0f, 1.0f, 1.0f))
    }

    suspend fun loadRefreshRateInfo(): RefreshRateInfo = withContext(Dispatchers.IO) {
        val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val supported = runCatching {
            display?.supportedModes
                ?.map { it.refreshRate.roundToInt().toFloat() }
                ?.filter { it >= 30f }
                ?.distinct()
                ?.sorted()
                ?.takeIf { it.isNotEmpty() }
        }.getOrNull() ?: listOf(60f)

        val cmd = """
            echo "PEAK=$(settings get system peak_refresh_rate 2>/dev/null)"
            echo "MIN=$(settings get system min_refresh_rate 2>/dev/null)"
        """.trimIndent()
        val res = AnzukuCore.commandExecutor.execute(cmd, timeoutMs = 4_000L)
        val kv = parseKeyValues(res.stdout)

        RefreshRateInfo(
            supportedRates = supported,
            peakRefreshRate = parseNullableFloat(kv["PEAK"]),
            minRefreshRate = parseNullableFloat(kv["MIN"])
        )
    }

    suspend fun setPeakRefreshRate(hz: Float): CommandResult {
        val safeHz = hz.coerceIn(30f, 240f)
        val formatted = String.format(Locale.US, "%.1f", safeHz)
        return AnzukuCore.commandExecutor.execute("settings put system peak_refresh_rate $formatted")
    }

    suspend fun resetRefreshRate(): CommandResult {
        return AnzukuCore.commandExecutor.execute(
            "settings delete system peak_refresh_rate; settings delete system min_refresh_rate"
        )
    }

    /** Sets peak refresh rate and, when [lock] is true, also pins min_refresh_rate to the same value. */
    suspend fun setLockedRefreshRate(hz: Float, lock: Boolean): CommandResult {
        val safeHz = hz.coerceIn(30f, 240f)
        val formatted = String.format(Locale.US, "%.1f", safeHz)
        val cmd = if (lock) {
            "settings put system peak_refresh_rate $formatted && settings put system min_refresh_rate $formatted"
        } else {
            "settings put system peak_refresh_rate $formatted && (settings delete system min_refresh_rate; true)"
        }
        return AnzukuCore.commandExecutor.execute(cmd)
    }

    suspend fun loadInstalledAppChoices(): List<AppChoiceItem> = withContext(Dispatchers.IO) {
        val pm = appContext.packageManager
        val packages = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        packages.mapNotNull { info ->
            val pkg = info.packageName ?: return@mapNotNull null
            val label = runCatching { info.loadLabel(pm).toString().trim() }
                .getOrNull()
                .takeUnless { it.isNullOrEmpty() } ?: pkg
            AppChoiceItem(packageName = pkg, appName = label)
        }.sortedWith(compareBy<AppChoiceItem> { it.appName.lowercase() }.thenBy { it.packageName })
    }

    suspend fun loadAppOps(packageName: String): List<AppOpEntry> = withContext(Dispatchers.IO) {
        if (!PACKAGE_REGEX.matches(packageName)) {
            return@withContext ManagedAppOp.entries.map { AppOpEntry(it, "default") }
        }
        val res = AnzukuCore.commandExecutor.execute("appops get $packageName", timeoutMs = 5_000L)
        val output = res.stdout

        ManagedAppOp.entries.map { op ->
            val line = output.lineSequence().firstOrNull { lineText ->
                lineText.trim().startsWith("${op.opName}:", ignoreCase = true) ||
                    lineText.trim().startsWith("${op.opName} ", ignoreCase = true)
            }
            val parsedMode = if (line != null) {
                val afterColon = line.substringAfter(':', missingDelimiterValue = line).trim()
                afterColon.substringBefore(';').substringBefore(' ').trim()
                    .takeIf { it.isNotBlank() } ?: "default"
            } else {
                "default"
            }
            AppOpEntry(op = op, currentMode = parsedMode)
        }
    }

    suspend fun setAppOp(
        packageName: String,
        op: ManagedAppOp,
        mode: AppOpMode
    ): CommandResult {
        if (!PACKAGE_REGEX.matches(packageName)) {
            return rejectedResult("appops set $packageName", ExecutionBackend.SHIZUKU)
        }
        return AnzukuCore.commandExecutor.execute(
            "appops set $packageName ${op.opName} ${mode.cliValue}"
        )
    }

    suspend fun resetAppOps(packageName: String): CommandResult {
        if (!PACKAGE_REGEX.matches(packageName)) {
            return rejectedResult("appops reset $packageName", ExecutionBackend.SHIZUKU)
        }
        return AnzukuCore.commandExecutor.execute("appops reset $packageName")
    }

    suspend fun resetAllShizukuTweaks(): CommandResult {
        val cmd = "wm density reset && " +
            "wm size reset && " +
            "settings put global window_animation_scale 1.0 && " +
            "settings put global transition_animation_scale 1.0 && " +
            "settings put global animator_duration_scale 1.0 && " +
            "(settings delete system peak_refresh_rate; settings delete system min_refresh_rate; true)"
        return AnzukuCore.commandExecutor.execute(cmd)
    }

    // -------------------------------------------------------------------------
    // Root-Only Tier
    // -------------------------------------------------------------------------

    suspend fun loadCpuPolicies(
        existingInitials: Map<String, String> = emptyMap()
    ): List<CpuPolicyInfo> = withContext(Dispatchers.IO) {
        val script = """
            if ls -d /sys/devices/system/cpu/cpufreq/policy* >/dev/null 2>&1; then
              for d in /sys/devices/system/cpu/cpufreq/policy*; do
                [ -d "${'$'}d" ] || continue
                echo "---POL---"
                echo "NAME=${'$'}(basename "${'$'}d")"
                echo "CUR=${'$'}(cat "${'$'}d/scaling_governor" 2>/dev/null)"
                echo "AVAIL=${'$'}(cat "${'$'}d/scaling_available_governors" 2>/dev/null)"
              done
            elif [ -d /sys/devices/system/cpu/cpu0/cpufreq ]; then
              echo "---POL---"
              echo "NAME=cpu0"
              echo "CUR=${'$'}(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null)"
              echo "AVAIL=${'$'}(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors 2>/dev/null)"
            fi
        """.trimIndent()

        val result = AnzukuCore.commandExecutor.executeAsRoot(script, timeoutMs = 5_000L)
        if (!result.isSuccess || result.stdout.isBlank()) {
            return@withContext emptyList()
        }

        result.stdout
            .split("---POL---")
            .mapNotNull { block ->
                val trimmed = block.trim()
                if (trimmed.isEmpty()) return@mapNotNull null
                val kv = parseKeyValues(trimmed)
                val name = kv["NAME"]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val cur = kv["CUR"].orEmpty().trim()
                val avail = kv["AVAIL"].orEmpty()
                    .split(Regex("\\s+"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                if (cur.isEmpty() && avail.isEmpty()) return@mapNotNull null
                CpuPolicyInfo(
                    policyName = name,
                    currentGovernor = cur,
                    availableGovernors = avail,
                    initialGovernor = existingInitials[name] ?: cur
                )
            }
    }

    suspend fun setCpuGovernor(
        policyName: String,
        governor: String,
        allowedGovernors: List<String>
    ): CommandResult {
        if (!POLICY_NAME_REGEX.matches(policyName) ||
            !GOVERNOR_REGEX.matches(governor) ||
            governor !in allowedGovernors
        ) {
            return rejectedResult("set governor $policyName=$governor", ExecutionBackend.ROOT)
        }
        val path = if (policyName == "cpu0") {
            "/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor"
        } else {
            "/sys/devices/system/cpu/cpufreq/$policyName/scaling_governor"
        }
        return AnzukuCore.commandExecutor.executeAsRoot("echo '$governor' > '$path'")
    }

    suspend fun resetCpuGovernors(policies: List<CpuPolicyInfo>): CommandResult {
        if (policies.isEmpty()) {
            return rejectedResult("reset governors (none)", ExecutionBackend.ROOT)
        }
        val statements = policies.mapNotNull { policy ->
            val target = when {
                policy.initialGovernor.isNotBlank() && policy.initialGovernor in policy.availableGovernors ->
                    policy.initialGovernor
                "schedutil" in policy.availableGovernors -> "schedutil"
                else -> null
            } ?: return@mapNotNull null

            if (!POLICY_NAME_REGEX.matches(policy.policyName) || !GOVERNOR_REGEX.matches(target)) {
                return@mapNotNull null
            }
            val path = if (policy.policyName == "cpu0") {
                "/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor"
            } else {
                "/sys/devices/system/cpu/cpufreq/${policy.policyName}/scaling_governor"
            }
            "echo '$target' > '$path'"
        }
        if (statements.isEmpty()) {
            return rejectedResult("reset governors", ExecutionBackend.ROOT)
        }
        return AnzukuCore.commandExecutor.executeAsRoot(statements.joinToString(" && "))
    }

    suspend fun readSystemProperty(key: String): CommandResult {
        if (!PROP_KEY_REGEX.matches(key)) {
            return rejectedResult("getprop $key", ExecutionBackend.ROOT)
        }
        return AnzukuCore.commandExecutor.executeAsRoot("getprop '$key'")
    }

    suspend fun setSystemProperty(key: String, value: String): CommandResult {
        if (!PROP_KEY_REGEX.matches(key)) {
            return rejectedResult("setprop $key", ExecutionBackend.ROOT)
        }
        if (key.startsWith("ro.", ignoreCase = true)) {
            return CommandResult(
                command = "setprop $key $value",
                exitCode = -1,
                stdout = "",
                stderr = "Read-only property (ro.*) cannot be modified safely via setprop",
                backend = ExecutionBackend.ROOT
            )
        }
        if (!PROP_VALUE_REGEX.matches(value)) {
            return rejectedResult("setprop $key <invalid-value>", ExecutionBackend.ROOT)
        }
        return AnzukuCore.commandExecutor.executeAsRoot("setprop '$key' '$value'")
    }

    suspend fun loadZramInfo(existingInitialSwappiness: Int? = null): ZramInfo =
        withContext(Dispatchers.IO) {
            val script = """
                echo "SWAP=${'$'}(cat /proc/sys/vm/swappiness 2>/dev/null)"
                echo "DISK=${'$'}(cat /sys/block/zram0/disksize 2>/dev/null)"
                echo "ALGO=${'$'}(cat /sys/block/zram0/comp_algorithm 2>/dev/null)"
                echo "SWAPS=${'$'}(grep -v '^Filename' /proc/swaps 2>/dev/null | head -n 1)"
            """.trimIndent()

            val res = AnzukuCore.commandExecutor.executeAsRoot(script, timeoutMs = 4_000L)
            val kv = parseKeyValues(res.stdout)
            val currentSwap = kv["SWAP"]?.trim()?.toIntOrNull()
            val diskBytes = kv["DISK"]?.trim()?.toLongOrNull()
            val rawAlgo = kv["ALGO"]?.trim()?.takeIf { it.isNotEmpty() }
            val activeAlgo = rawAlgo?.let { text ->
                BRACKET_REGEX.find(text)?.groupValues?.get(1) ?: text
            }
            val swapsLine = kv["SWAPS"]?.trim()?.takeIf { it.isNotEmpty() }

            ZramInfo(
                swappiness = currentSwap,
                initialSwappiness = existingInitialSwappiness ?: currentSwap,
                zramDiskSizeBytes = diskBytes,
                compAlgorithm = activeAlgo,
                activeSwapSummary = swapsLine
            )
        }

    suspend fun setSwappiness(value: Int): CommandResult {
        val clamped = value.coerceIn(0, 100)
        return AnzukuCore.commandExecutor.executeAsRoot(
            "sysctl -w vm.swappiness=$clamped >/dev/null 2>&1 || echo $clamped > /proc/sys/vm/swappiness"
        )
    }

    suspend fun resetSwappiness(initialValue: Int?): CommandResult {
        return setSwappiness(initialValue ?: 60)
    }

    private fun parseKeyValues(text: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        for (line in text.lineSequence()) {
            val idx = line.indexOf('=')
            if (idx > 0) {
                map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }
        return map
    }

    private fun parseScaleOrDefault(raw: String?): Float {
        if (raw.isNullOrBlank() || raw.equals("null", ignoreCase = true)) return 1.0f
        return raw.trim().toFloatOrNull() ?: 1.0f
    }

    private fun parseNullableFloat(raw: String?): Float? {
        if (raw.isNullOrBlank() || raw.equals("null", ignoreCase = true)) return null
        return raw.trim().toFloatOrNull()
    }

    private fun formatScale(value: Float): String {
        return String.format(Locale.US, "%.2f", value)
            .trimEnd('0')
            .let { if (it.endsWith('.')) "${it}0" else it }
    }

    private fun rejectedResult(cmd: String, backend: ExecutionBackend): CommandResult {
        return CommandResult(
            command = cmd,
            exitCode = -1,
            stdout = "",
            stderr = "Parameter validation failed",
            backend = backend
        )
    }

    companion object {
        private val PHYSICAL_SIZE_REGEX = Regex("Physical size:\\s*(\\d+)x(\\d+)")
        private val OVERRIDE_SIZE_REGEX = Regex("Override size:\\s*(\\d+)x(\\d+)")
        private val PHYSICAL_DENSITY_REGEX = Regex("Physical density:\\s*(\\d+)")
        private val OVERRIDE_DENSITY_REGEX = Regex("Override density:\\s*(\\d+)")
        private val BRACKET_REGEX = Regex("\\[([^\\]]+)]")
        private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
        private val POLICY_NAME_REGEX = Regex("^(policy\\d+|cpu0)$")
        private val GOVERNOR_REGEX = Regex("^[a-zA-Z0-9_-]+$")
        private val PROP_KEY_REGEX = Regex("^[a-zA-Z0-9._-]+$")
        private val PROP_VALUE_REGEX = Regex("^[a-zA-Z0-9._:/ -]{0,90}$")
    }
}
