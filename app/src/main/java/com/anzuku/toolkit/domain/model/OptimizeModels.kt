package com.anzuku.toolkit.domain.model

enum class OptimizationProfile {
    BALANCED,
    BATTERY,
    PERFORMANCE
}

enum class OptimizeTaskType {
    DEXOPT_COMPILE,
    TRIM_CACHES,
    KILL_BACKGROUND,
    APPLY_PROFILE
}

enum class RecommendationReason {
    FLAGSHIP_HIGH_RAM,
    LOW_RAM_EFFICIENCY,
    MIDRANGE_BALANCED
}

data class DeviceHardwareInfo(
    val manufacturer: String = "",
    val model: String = "",
    val hardware: String = "",
    val boardPlatform: String = "",
    val socName: String = "",
    val androidRelease: String = "",
    val sdkInt: Int = 0,
    val primaryAbi: String = "",
    val cpuCores: Int = 1,
    val totalRamBytes: Long = 0L,
    val availableRamBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val availableStorageBytes: Long = 0L
) {
    val usedRamBytes: Long
        get() = (totalRamBytes - availableRamBytes).coerceAtLeast(0L)

    val ramUsageFraction: Float
        get() = if (totalRamBytes > 0L) {
            (usedRamBytes.toFloat() / totalRamBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class HardwareRecommendation(
    val recommendedProfile: OptimizationProfile,
    val reason: RecommendationReason,
    val detectedChipFamily: String
)
