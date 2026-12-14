package com.anzuku.toolkit.data.kernelsu

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.ExecutionBackend
import com.anzuku.toolkit.domain.model.KernelSuModule
import com.anzuku.toolkit.domain.model.KernelSystemInfo
import com.anzuku.toolkit.domain.model.SuperuserApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Provides KernelSU / Root inspection, Superuser allowlist parsing, and module management
 * under `/data/adb/modules` with graceful fallbacks when `ksud` is absent.
 */
class KernelSuRepository(private val appContext: Context) {

    suspend fun loadKernelSystemInfo(): KernelSystemInfo = withContext(Dispatchers.IO) {
        var rootState = AnzukuCore.rootDetector.rootInfo.value
        if (!rootState.hasRoot) {
            rootState = AnzukuCore.rootDetector.refresh()
        }

        val cmd = """
            echo "UNAME_A=$(uname -a 2>/dev/null)"
            echo "UNAME_R=$(uname -r 2>/dev/null)"
            echo "SELINUX=$(getenforce 2>/dev/null || echo Unknown)"
            echo "MODDIR=$([ -d /data/adb/modules ] && echo 1 || echo 0)"
            echo "KSUD=$(command -v ksud 2>/dev/null || ls /data/adb/ksud /data/adb/ksu/bin/ksud 2>/dev/null | head -n 1)"
        """.trimIndent()

        val result = if (rootState.hasRoot) {
            AnzukuCore.commandExecutor.executeAsRoot(cmd, timeoutMs = 6_000L)
        } else {
            AnzukuCore.commandExecutor.executeNormal(cmd, timeoutMs = 4_000L)
        }

        val kv = parseKeyValueLines(result.stdout)
        val detectedKsud = kv["KSUD"]?.takeIf { it.isNotBlank() } ?: rootState.ksudPath

        KernelSystemInfo(
            unameFull = kv["UNAME_A"].orEmpty(),
            kernelRelease = kv["UNAME_R"].orEmpty(),
            seLinuxStatus = kv["SELINUX"]?.ifBlank { "Unknown" } ?: "Unknown",
            rootType = rootState.rootType,
            rootVersion = rootState.kernelSuVersion ?: rootState.suVersion,
            suBinaryPath = rootState.suBinaryPath,
            ksudPath = detectedKsud,
            hasKsud = !detectedKsud.isNullOrBlank(),
            moduleDirExists = kv["MODDIR"] == "1"
        )
    }

    suspend fun loadModules(): List<KernelSuModule> = withContext(Dispatchers.IO) {
        val script = """
            if [ -d /data/adb/modules ]; then
              for dir in /data/adb/modules/*; do
                [ -d "${'$'}dir" ] || continue
                id=${'$'}(basename "${'$'}dir")
                dis=0; [ -f "${'$'}dir/disable" ] && dis=1
                rem=0; [ -f "${'$'}dir/remove" ] && rem=1
                upd=0; [ -f "${'$'}dir/update" ] && upd=1
                echo "---ANZUKU_MOD---"
                echo "__DIR_ID__=${'$'}id"
                echo "__DISABLE__=${'$'}dis"
                echo "__REMOVE__=${'$'}rem"
                echo "__UPDATE__=${'$'}upd"
                [ -f "${'$'}dir/module.prop" ] && cat "${'$'}dir/module.prop"
              done
            fi
        """.trimIndent()

        val result = AnzukuCore.commandExecutor.executeAsRoot(script, timeoutMs = 8_000L)
        if (!result.isSuccess || result.stdout.isBlank()) {
            return@withContext emptyList()
        }

        result.stdout
            .split("---ANZUKU_MOD---")
            .mapNotNull { block -> parseModuleBlock(block) }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun setModuleEnabled(moduleId: String, enabled: Boolean): CommandResult {
        if (!isValidModuleId(moduleId)) {
            return invalidModuleResult("toggle $moduleId")
        }
        val cmd = if (enabled) {
            "rm -f '/data/adb/modules/$moduleId/disable'"
        } else {
            "touch '/data/adb/modules/$moduleId/disable'"
        }
        return AnzukuCore.commandExecutor.executeAsRoot(cmd)
    }

    suspend fun setModuleMarkedForRemoval(moduleId: String, markRemove: Boolean): CommandResult {
        if (!isValidModuleId(moduleId)) {
            return invalidModuleResult("remove $moduleId")
        }
        val cmd = if (markRemove) {
            "touch '/data/adb/modules/$moduleId/remove'"
        } else {
            "rm -f '/data/adb/modules/$moduleId/remove'"
        }
        return AnzukuCore.commandExecutor.executeAsRoot(cmd)
    }

    suspend fun installModuleZip(zipUri: Uri, ksudPath: String?): CommandResult =
        withContext(Dispatchers.IO) {
            val tempZip = File(appContext.cacheDir, "anzuku_ksu_module.zip")
            try {
                val inputStream = appContext.contentResolver.openInputStream(zipUri)
                    ?: return@withContext CommandResult(
                        command = "ksud module install",
                        exitCode = -1,
                        stdout = "",
                        stderr = "Unable to open selected ZIP file",
                        backend = ExecutionBackend.ROOT
                    )

                inputStream.use { input ->
                    tempZip.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                if (!hasZipMagicBytes(tempZip)) {
                    return@withContext CommandResult(
                        command = "ksud module install",
                        exitCode = -1,
                        stdout = "",
                        stderr = "Selected file is not a valid ZIP archive",
                        backend = ExecutionBackend.ROOT
                    )
                }

                val safeZipPath = tempZip.absolutePath.replace("'", "'\"'\"'")
                val resolvedKsud = ksudPath?.takeIf { it.isNotBlank() }?.replace("'", "'\"'\"'")

                val installScript = if (resolvedKsud != null) {
                    "'$resolvedKsud' module install '$safeZipPath'"
                } else {
                    """
                        KSUD=${'$'}(command -v ksud 2>/dev/null || ls /data/adb/ksud /data/adb/ksu/bin/ksud 2>/dev/null | head -n 1)
                        if [ -n "${'$'}KSUD" ]; then
                          "${'$'}KSUD" module install '$safeZipPath'
                        elif command -v magisk >/dev/null 2>&1; then
                          magisk --install-module '$safeZipPath'
                        else
                          echo "ksud daemon not found (/data/adb/ksud missing)" >&2
                          exit 127
                        fi
                    """.trimIndent()
                }

                AnzukuCore.commandExecutor.executeAsRoot(
                    command = installScript,
                    timeoutMs = 120_000L
                )
            } finally {
                runCatching { tempZip.delete() }
            }
        }

    suspend fun loadSuperuserApps(): List<SuperuserApp> = withContext(Dispatchers.IO) {
        val probeCmd = """
            if [ -d /data/adb/ksu/profile ]; then
              for f in /data/adb/ksu/profile/*; do
                [ -e "${'$'}f" ] && echo "KSU_PROFILE:${'$'}(basename "${'$'}f")"
              done
            fi
            if [ -f /data/adb/ksu/.allowlist ]; then
              strings /data/adb/ksu/.allowlist 2>/dev/null | grep -E '^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+${'$'}' | while read -r p; do
                echo "KSU_ALLOW:${'$'}p"
              done
            fi
            if [ -f /data/adb/ap/package_config ]; then
              cut -d',' -f1 /data/adb/ap/package_config 2>/dev/null | while read -r p; do
                echo "APATCH:${'$'}p"
              done
            fi
            if [ -f /data/adb/magisk.db ] && command -v sqlite3 >/dev/null 2>&1; then
              sqlite3 /data/adb/magisk.db "SELECT uid FROM policies WHERE policy=2;" 2>/dev/null | while read -r u; do
                echo "MAGISK_UID:${'$'}u"
              done
            fi
        """.trimIndent()

        val result = AnzukuCore.commandExecutor.executeAsRoot(probeCmd, timeoutMs = 8_000L)
        val pm = appContext.packageManager
        val found = linkedMapOf<String, SuperuserApp>()

        for (rawLine in result.stdout.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            when {
                line.startsWith("KSU_PROFILE:") -> {
                    val pkg = line.removePrefix("KSU_PROFILE:").trim()
                    if (PACKAGE_REGEX.matches(pkg)) {
                        resolvePackageEntry(pm, pkg, "KernelSU Profile")?.let {
                            found.putIfAbsent(pkg, it)
                        }
                    }
                }
                line.startsWith("KSU_ALLOW:") -> {
                    val pkg = line.removePrefix("KSU_ALLOW:").trim()
                    if (PACKAGE_REGEX.matches(pkg)) {
                        resolvePackageEntry(pm, pkg, "KernelSU")?.let {
                            found.putIfAbsent(pkg, it)
                        }
                    }
                }
                line.startsWith("APATCH:") -> {
                    val pkg = line.removePrefix("APATCH:").trim()
                    if (PACKAGE_REGEX.matches(pkg)) {
                        resolvePackageEntry(pm, pkg, "APatch")?.let {
                            found.putIfAbsent(pkg, it)
                        }
                    }
                }
                line.startsWith("MAGISK_UID:") -> {
                    val uid = line.removePrefix("MAGISK_UID:").trim().toIntOrNull() ?: continue
                    pm.getPackagesForUid(uid)?.forEach { pkg ->
                        resolvePackageEntry(pm, pkg, "Magisk")?.let {
                            found.putIfAbsent(pkg, it)
                        }
                    }
                }
            }
        }

        if (found.isEmpty() && AnzukuCore.rootDetector.rootInfo.value.hasRoot) {
            resolvePackageEntry(pm, appContext.packageName, "Active Session")?.let {
                found[appContext.packageName] = it
            }
        }

        found.values.sortedBy { it.appName.lowercase() }
    }

    private fun resolvePackageEntry(
        pm: PackageManager,
        packageName: String,
        source: String
    ): SuperuserApp? {
        return runCatching {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            val label = appInfo.loadLabel(pm).toString().trim().ifEmpty { packageName }
            SuperuserApp(
                packageName = packageName,
                appName = label,
                uid = appInfo.uid,
                source = source
            )
        }.getOrNull()
    }

    private fun parseModuleBlock(block: String): KernelSuModule? {
        val trimmed = block.trim()
        if (trimmed.isEmpty()) return null
        val props = parseKeyValueLines(trimmed)
        val dirId = props["__DIR_ID__"]?.takeIf { it.isNotBlank() } ?: return null
        val id = props["id"]?.takeIf { it.isNotBlank() } ?: dirId

        return KernelSuModule(
            id = id,
            name = props["name"]?.takeIf { it.isNotBlank() } ?: id,
            version = props["version"].orEmpty(),
            versionCode = props["versionCode"].orEmpty(),
            author = props["author"].orEmpty(),
            description = props["description"].orEmpty(),
            isEnabled = props["__DISABLE__"] != "1",
            isMarkedForRemoval = props["__REMOVE__"] == "1",
            isUpdatedPendingReboot = props["__UPDATE__"] == "1"
        )
    }

    private fun parseKeyValueLines(text: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        for (line in text.lineSequence()) {
            val idx = line.indexOf('=')
            if (idx > 0) {
                val key = line.substring(0, idx).trim()
                val value = line.substring(idx + 1).trim()
                map[key] = value
            }
        }
        return map
    }

    private fun hasZipMagicBytes(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            file.inputStream().use { stream ->
                val b0 = stream.read()
                val b1 = stream.read()
                b0 == 0x50 && b1 == 0x4B
            }
        }.getOrDefault(false)
    }

    private fun isValidModuleId(id: String): Boolean {
        return MODULE_ID_REGEX.matches(id) && !id.contains("..")
    }

    private fun invalidModuleResult(cmd: String): CommandResult {
        return CommandResult(
            command = cmd,
            exitCode = -1,
            stdout = "",
            stderr = "Invalid module identifier",
            backend = ExecutionBackend.ROOT
        )
    }

    companion object {
        private val MODULE_ID_REGEX = Regex("^[a-zA-Z0-9._-]+$")
        private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    }
}
