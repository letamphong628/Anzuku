package com.anzuku.toolkit.domain.model

data class DisplayDensityInfo(
    val physicalDensity: Int = 0,
    val overrideDensity: Int? = null
) {
    val activeDensity: Int
        get() = overrideDensity ?: physicalDensity
}

data class AnimationScales(
    val windowScale: Float = 1.0f,
    val transitionScale: Float = 1.0f,
    val animatorScale: Float = 1.0f
)

data class RefreshRateInfo(
    val supportedRates: List<Float> = listOf(60f),
    val peakRefreshRate: Float? = null,
    val minRefreshRate: Float? = null
)

enum class ManagedAppOp(val opName: String) {
    RUN_IN_BACKGROUND("RUN_IN_BACKGROUND"),
    RUN_ANY_IN_BACKGROUND("RUN_ANY_IN_BACKGROUND"),
    WAKE_LOCK("WAKE_LOCK"),
    START_FOREGROUND("START_FOREGROUND"),
    SYSTEM_ALERT_WINDOW("SYSTEM_ALERT_WINDOW"),
    WRITE_SETTINGS("WRITE_SETTINGS")
}

enum class AppOpMode(val cliValue: String) {
    ALLOW("allow"),
    IGNORE("ignore"),
    DEFAULT("default")
}

data class AppOpEntry(
    val op: ManagedAppOp,
    val currentMode: String
)

data class AppChoiceItem(
    val packageName: String,
    val appName: String
)

data class CpuPolicyInfo(
    val policyName: String,
    val currentGovernor: String,
    val availableGovernors: List<String>,
    val initialGovernor: String
)

data class ZramInfo(
    val swappiness: Int? = null,
    val initialSwappiness: Int? = null,
    val zramDiskSizeBytes: Long? = null,
    val compAlgorithm: String? = null,
    val activeSwapSummary: String? = null
)

/**
 * Resolution of the built-in (default) display only. External/secondary displays are never queried.
 */
data class DisplayResolutionInfo(
    val physicalWidth: Int = 0,
    val physicalHeight: Int = 0,
    val overrideWidth: Int? = null,
    val overrideHeight: Int? = null
) {
    val isAvailable: Boolean
        get() = physicalWidth > 0 && physicalHeight > 0

    val physicalLabel: String
        get() = "${physicalWidth}x$physicalHeight"

    val overrideLabel: String?
        get() = if (overrideWidth != null && overrideHeight != null) "${overrideWidth}x$overrideHeight" else null

    /** Current scale in percent relative to the physical width (100 when no override). */
    val activeScalePercent: Int
        get() {
            val ow = overrideWidth ?: return 100
            if (physicalWidth <= 0) return 100
            return ((ow * 100f) / physicalWidth).let { kotlin.math.round(it).toInt() }
        }

    companion object {
        val SCALE_PRESETS = listOf(100, 90, 80, 75)
    }
}

enum class GamingAction {
    MAX_POWER,
    GAME_OPTIMIZATION,
    HIGH_FPS,
    HARDWARE_ACCELERATION,
    FREE_RAM,
    RESET
}

data class GamingStepResult(
    val command: String,
    val applied: Boolean,
    val output: String
)

data class GamingActionReport(
    val action: GamingAction,
    val backend: ExecutionBackend,
    val steps: List<GamingStepResult>
) {
    val appliedCount: Int get() = steps.count { it.applied }
    val skippedCount: Int get() = steps.count { !it.applied }
}

/** Persisted on/off state of the toggleable Gaming Optimization (Beta) profiles. */
data class GamingBoostState(
    val maxPowerActive: Boolean = false,
    val gameOptimizationActive: Boolean = false,
    val highFpsActive: Boolean = false,
    val hardwareAccelerationActive: Boolean = false
) {
    val anyActive: Boolean
        get() = maxPowerActive || gameOptimizationActive || highFpsActive || hardwareAccelerationActive
}

data class SafePropEntry(
    val key: String,
    val value: String,
    val originalValue: String? = null
)
