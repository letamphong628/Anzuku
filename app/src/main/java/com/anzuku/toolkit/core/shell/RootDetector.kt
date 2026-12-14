package com.anzuku.toolkit.core.shell

import com.anzuku.toolkit.domain.model.RootInfo
import com.anzuku.toolkit.domain.model.RootType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Safely detects persistent Root (KernelSU, Magisk, APatch, generic su) and Temp Root
 * without ever crashing or hanging on unrooted devices.
 */
class RootDetector {

    private val _rootInfo = MutableStateFlow(RootInfo())
    val rootInfo: StateFlow<RootInfo> = _rootInfo.asStateFlow()

    suspend fun refresh(): RootInfo = withContext(Dispatchers.IO) {
        val detected = detectInternal()
        _rootInfo.value = detected
        detected
    }

    private suspend fun detectInternal(): RootInfo {
        val pathDirs = System.getenv("PATH")
            ?.split(File.pathSeparatorChar)
            ?.filter { it.isNotBlank() }
            .orEmpty()

        val hasVisibleKsuArtifact = ksudCandidatePaths.any { existsSafe(it) } ||
            existsSafe("/data/adb/ksu") ||
            existsSafe("/sys/module/kernelsu")

        val hasVisiblePersistentSu = persistentSuPaths.any { canExecuteOrExistsSafe(it) }

        val suCandidates = buildList {
            add("su")
            persistentSuPaths.forEach { add(it) }
            tempSuPaths.forEach { add(it) }
            pathDirs.forEach { dir -> add("$dir/su") }
        }.distinct()

        for (candidate in suCandidates) {
            if (candidate != "su" && !canExecuteOrExistsSafe(candidate)) {
                continue
            }

            val idOutput = runSuProbe(candidate, "id")
            if (idOutput != null && idOutput.contains("uid=0")) {
                val suVersion = runSuVersionProbe(candidate)
                val probeLine = runSuProbe(
                    candidate,
                    "echo \"KSU=\$( [ -d /data/adb/ksu ] || [ -d /sys/module/kernelsu ] && echo 1 || echo 0 );" +
                        "KSUD=\$(command -v ksud 2>/dev/null || ls /data/adb/ksud /data/adb/ksu/bin/ksud 2>/dev/null | head -n 1);" +
                        "MAGISK=\$( [ -d /data/adb/magisk ] || [ -d /sbin/.magisk ] && echo 1 || echo 0 );" +
                        "APATCH=\$( [ -d /data/adb/ap ] || [ -f /data/adb/apd ] && echo 1 || echo 0 )\""
                ).orEmpty()

                val isKsuRoot = hasVisibleKsuArtifact ||
                    probeLine.contains("KSU=1") ||
                    suVersion?.contains("KernelSU", ignoreCase = true) == true ||
                    candidate.contains("ksu", ignoreCase = true)

                val detectedKsudPath = extractValue(probeLine, "KSUD=")
                    ?: ksudCandidatePaths.firstOrNull { existsSafe(it) }

                val ksuVersion = if (isKsuRoot) {
                    probeKernelSuVersion(candidate, detectedKsudPath)
                } else {
                    null
                }

                val isMagisk = !isKsuRoot && (
                    probeLine.contains("MAGISK=1") ||
                        suVersion?.contains("MAGISK", ignoreCase = true) == true ||
                        existsSafe("/data/adb/magisk") ||
                        existsSafe("/sbin/.magisk")
                    )

                val isAPatch = !isKsuRoot && !isMagisk && (
                    probeLine.contains("APATCH=1") ||
                        suVersion?.contains("APatch", ignoreCase = true) == true ||
                        existsSafe("/data/adb/ap")
                    )

                val isPersistent = isKsuRoot ||
                    isMagisk ||
                    isAPatch ||
                    hasVisiblePersistentSu ||
                    candidate in persistentSuPaths ||
                    (candidate == "su" && pathDirs.any { dir ->
                        existsSafe("$dir/su") && !dir.startsWith("/data/local/tmp")
                    })

                val rootType = when {
                    isKsuRoot -> RootType.KERNELSU
                    isMagisk -> RootType.MAGISK
                    isAPatch -> RootType.APATCH
                    isPersistent -> RootType.GENERIC_SU
                    else -> RootType.TEMP_ROOT
                }

                return RootInfo(
                    hasRoot = true,
                    isTempRoot = !isPersistent,
                    rootType = rootType,
                    suBinaryPath = candidate,
                    suVersion = suVersion,
                    ksudPath = detectedKsudPath,
                    kernelSuVersion = ksuVersion,
                    uidOutput = idOutput.trim()
                )
            }
        }

        return RootInfo()
    }

    private suspend fun probeKernelSuVersion(
        suExecutable: String,
        ksudPath: String?
    ): String? {
        val ksudCmd = if (!ksudPath.isNullOrBlank()) "$ksudPath -V" else "ksud -V"
        val versionOut = runSuProbe(suExecutable, "$ksudCmd 2>/dev/null || cat /sys/module/kernelsu/version 2>/dev/null")
        return versionOut?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()
    }

    private suspend fun runSuVersionProbe(suExecutable: String): String? {
        return runQuickCommand(listOf(suExecutable, "-v"))?.trim()?.takeIf { it.isNotEmpty() }
    }

    private suspend fun runSuProbe(suExecutable: String, shellCommand: String): String? {
        return runQuickCommand(listOf(suExecutable, "-c", shellCommand))
    }

    private suspend fun runQuickCommand(cmd: List<String>): String? = coroutineScope {
        runCatching {
            val process = ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start()
            val outputDeferred = async(Dispatchers.IO) {
                process.inputStream.bufferedReader().use { it.readText() }
            }
            val finished = process.waitFor(PROBE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                outputDeferred.cancel()
                return@runCatching null
            }
            val output = outputDeferred.await()
            if (process.exitValue() == 0) output else null
        }.getOrNull()
    }

    private fun extractValue(text: String, prefix: String): String? {
        return text.split(';')
            .firstOrNull { it.startsWith(prefix) }
            ?.removePrefix(prefix)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    private fun existsSafe(path: String): Boolean {
        return runCatching { File(path).exists() }.getOrDefault(false)
    }

    private fun canExecuteOrExistsSafe(path: String): Boolean {
        return runCatching {
            val f = File(path)
            f.exists() && f.canExecute()
        }.getOrDefault(false)
    }

    companion object {
        private const val PROBE_TIMEOUT_MS = 1800L

        private val persistentSuPaths = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/vendor/bin/su",
            "/su/bin/su",
            "/magisk/.core/bin/su",
            "/debug_ramdisk/su",
            "/data/adb/ksu/bin/su",
            "/data/adb/ap/bin/su"
        )

        private val tempSuPaths = listOf(
            "/data/local/tmp/su"
        )

        private val ksudCandidatePaths = listOf(
            "/data/adb/ksu/bin/ksud",
            "/data/adb/ksud"
        )
    }
}
