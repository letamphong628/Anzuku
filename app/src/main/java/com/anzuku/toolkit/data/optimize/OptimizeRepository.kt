package com.anzuku.toolkit.data.optimize

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.DeviceHardwareInfo
import com.anzuku.toolkit.domain.model.HardwareRecommendation
import com.anzuku.toolkit.domain.model.OptimizationProfile
import com.anzuku.toolkit.domain.model.RecommendationReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Reads device hardware specifications, recommends an optimization profile, and executes
 * ART dexopt compilation, cache trimming, and background process cleanup via [AnzukuCore.commandExecutor].
 */
class OptimizeRepository(private val appContext: Context) {

    suspend fun readDeviceHardwareInfo(): DeviceHardwareInfo = withContext(Dispatchers.IO) {
        val propResult = AnzukuCore.commandExecutor.executeNormal(
            command = "echo \"PLATFORM=$(getprop ro.board.platform)\"; " +
                "echo \"CHIP=$(getprop ro.hardware.chipname)\"; " +
                "echo \"SOC=$(getprop ro.soc.model)\"",
            timeoutMs = 3_000L
        )
        val props = parseKeyValues(propResult.stdout)

        val apiSocModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty().takeUnless { it.equals("unknown", ignoreCase = true) }.orEmpty()
        } else {
            ""
        }

        val boardPlatform = props["PLATFORM"].orEmpty().ifBlank { Build.BOARD.orEmpty() }
        val socName = props["SOC"].orEmpty()
            .ifBlank { apiSocModel }
            .ifBlank { props["CHIP"].orEmpty() }
            .ifBlank { Build.HARDWARE.orEmpty() }

        val memInfo = ActivityManager.MemoryInfo()
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        activityManager?.getMemoryInfo(memInfo)

        val (totalStorage, availStorage) = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.totalBytes to stat.availableBytes
        }.getOrDefault(0L to 0L)

        DeviceHardwareInfo(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            boardPlatform = boardPlatform,
            socName = socName,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            primaryAbi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            totalStorageBytes = totalStorage,
            availableStorageBytes = availStorage
        )
    }

    fun computeRecommendation(info: DeviceHardwareInfo): HardwareRecommendation {
        val fingerprint = "${info.boardPlatform} ${info.socName} ${info.hardware}".lowercase()

        val chipFamily = when {
            listOf("qcom", "qualcomm", "snapdragon", "sm", "sdm", "msm", "kalama", "pineapple", "taro", "lahaina", "kona").any {
                fingerprint.contains(it)
            } -> "Qualcomm Snapdragon"
            listOf("mt", "mediatek", "dimensity", "helio").any { fingerprint.contains(it) } -> "MediaTek"
            listOf("exynos", "s5e", "universal").any { fingerprint.contains(it) } -> "Samsung Exynos"
            listOf("tensor", "gs101", "gs201", "zuma", "ripcurrent").any { fingerprint.contains(it) } -> "Google Tensor"
            listOf("kirin", "hi36", "hi62").any { fingerprint.contains(it) } -> "HiSilicon Kirin"
            info.socName.isNotBlank() -> info.socName
            info.boardPlatform.isNotBlank() -> info.boardPlatform
            else -> "ARM"
        }

        val totalRamGb = info.totalRamBytes / (1024.0 * 1024.0 * 1024.0)
        val isFlagshipSoC = listOf(
            "sm8", "pineapple", "kalama", "taro", "lahaina", "kona",
            "mt698", "mt689", "tensor", "zuma", "s5e99", "s5e98"
        ).any { fingerprint.contains(it) }

        return when {
            totalRamGb in 0.1..4.5 -> HardwareRecommendation(
                recommendedProfile = OptimizationProfile.BATTERY,
                reason = RecommendationReason.LOW_RAM_EFFICIENCY,
                detectedChipFamily = chipFamily
            )
            totalRamGb >= 7.5 && (isFlagshipSoC || info.cpuCores >= 8) -> HardwareRecommendation(
                recommendedProfile = OptimizationProfile.PERFORMANCE,
                reason = RecommendationReason.FLAGSHIP_HIGH_RAM,
                detectedChipFamily = chipFamily
            )
            else -> HardwareRecommendation(
                recommendedProfile = OptimizationProfile.BALANCED,
                reason = RecommendationReason.MIDRANGE_BALANCED,
                detectedChipFamily = chipFamily
            )
        }
    }

    fun streamDexoptCompile(mode: String = "speed-profile"): Flow<String> {
        val safeMode = if (mode in ALLOWED_DEXOPT_MODES) mode else "speed-profile"
        return channelFlow {
            send("$ cmd package compile -m $safeMode -a")
            AnzukuCore.commandExecutor.executeStreaming("cmd package compile -m $safeMode -a")
                .collect { line -> send(line) }
        }.flowOn(Dispatchers.IO)
    }

    suspend fun trimSystemCaches(sizeArg: String = "999999999999"): CommandResult {
        val safeArg = if (CACHE_ARG_REGEX.matches(sizeArg)) sizeArg else "999999999999"
        return AnzukuCore.commandExecutor.execute("pm trim-caches $safeArg")
    }

    suspend fun killBackgroundApps(): CommandResult {
        return AnzukuCore.commandExecutor.execute("am kill-all")
    }

    fun streamApplyProfile(profile: OptimizationProfile): Flow<String> = channelFlow {
        send("=== Profile: ${profile.name} ===")
        when (profile) {
            OptimizationProfile.BALANCED -> {
                send("[1/3] $ pm trim-caches 512M")
                val trimRes = AnzukuCore.commandExecutor.execute("pm trim-caches 512M")
                emitCommandSummary(trimRes) { send(it) }

                send("[2/3] $ am kill-all")
                val killRes = AnzukuCore.commandExecutor.execute("am kill-all")
                emitCommandSummary(killRes) { send(it) }

                send("[3/3] $ cmd package compile -m speed-profile -a")
                AnzukuCore.commandExecutor.executeStreaming("cmd package compile -m speed-profile -a")
                    .collect { send(it) }
            }

            OptimizationProfile.BATTERY -> {
                send("[1/4] $ settings put global cached_apps_freezer enabled")
                val freezerRes = AnzukuCore.commandExecutor.execute(
                    "settings put global cached_apps_freezer enabled"
                )
                emitCommandSummary(freezerRes) { send(it) }

                send("[2/4] $ pm trim-caches 1G")
                val trimRes = AnzukuCore.commandExecutor.execute("pm trim-caches 1G")
                emitCommandSummary(trimRes) { send(it) }

                send("[3/4] $ am kill-all")
                val killRes = AnzukuCore.commandExecutor.execute("am kill-all")
                emitCommandSummary(killRes) { send(it) }

                send("[4/4] $ cmd package compile -m verify -a")
                AnzukuCore.commandExecutor.executeStreaming("cmd package compile -m verify -a")
                    .collect { send(it) }
            }

            OptimizationProfile.PERFORMANCE -> {
                send("[1/3] $ pm trim-caches 2G")
                val trimRes = AnzukuCore.commandExecutor.execute("pm trim-caches 2G")
                emitCommandSummary(trimRes) { send(it) }

                send("[2/3] $ am kill-all")
                val killRes = AnzukuCore.commandExecutor.execute("am kill-all")
                emitCommandSummary(killRes) { send(it) }

                send("[3/3] $ cmd package compile -m speed-profile -a")
                AnzukuCore.commandExecutor.executeStreaming("cmd package compile -m speed-profile -a")
                    .collect { send(it) }
            }
        }
        send("=== Done ===")
    }.flowOn(Dispatchers.IO)

    private suspend fun emitCommandSummary(
        result: CommandResult,
        emit: suspend (String) -> Unit
    ) {
        val text = result.combinedOutput
        if (text.isNotBlank()) {
            text.lineSequence().forEach { emit(it) }
        } else {
            emit("exit=${result.exitCode} (${result.durationMs} ms)")
        }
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

    companion object {
        private val ALLOWED_DEXOPT_MODES = setOf("speed-profile", "speed", "verify")
        private val CACHE_ARG_REGEX = Regex("^[0-9]+[KMG]?$")
    }
}
