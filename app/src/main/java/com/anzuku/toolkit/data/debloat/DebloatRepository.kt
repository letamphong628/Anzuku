package com.anzuku.toolkit.data.debloat

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.domain.model.AppInstallState
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.DebloatAppItem
import com.anzuku.toolkit.domain.model.DebloatBackupEntry
import com.anzuku.toolkit.domain.model.DebloatBackupFile
import com.anzuku.toolkit.domain.model.ExecutionBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Loads installed/disabled/uninstalled packages and executes debloat, restore, and JSON backup actions.
 */
class DebloatRepository(private val appContext: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun loadAllPackages(): List<DebloatAppItem> = withContext(Dispatchers.IO) {
        val pm = appContext.packageManager
        val flags = PackageManager.MATCH_UNINSTALLED_PACKAGES or PackageManager.MATCH_DISABLED_COMPONENTS
        val rawPackages: List<PackageInfo> = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(flags)
            }
        }.getOrDefault(emptyList())

        val canQueryPmShell = AnzukuCore.commandExecutor.resolveActiveBackend() != ExecutionBackend.NORMAL
        val activeUserSet = if (canQueryPmShell) queryPackageSet("pm list packages") else null
        val disabledSet = if (canQueryPmShell) queryPackageSet("pm list packages -d") else null

        rawPackages.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            val packageName = pkgInfo.packageName ?: return@mapNotNull null

            val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 || isUpdatedSystem
            val isInstalledFlag = (appInfo.flags and ApplicationInfo.FLAG_INSTALLED) != 0

            val installState = when {
                !isInstalledFlag -> AppInstallState.UNINSTALLED_FOR_USER
                activeUserSet != null && packageName !in activeUserSet -> AppInstallState.UNINSTALLED_FOR_USER
                (disabledSet != null && packageName in disabledSet) || !appInfo.enabled -> AppInstallState.DISABLED
                else -> AppInstallState.ENABLED
            }

            // Skip completely purged non-system remnants that have no APK left to restore
            if (!isSystem && installState == AppInstallState.UNINSTALLED_FOR_USER) {
                return@mapNotNull null
            }

            val label = runCatching {
                appInfo.loadLabel(pm).toString().trim()
            }.getOrNull().takeUnless { it.isNullOrEmpty() } ?: packageName

            val apkSize = calculateApkSizeBytes(appInfo)
            val safety = DebloatSafetyCatalog.classify(packageName, isSystem)

            DebloatAppItem(
                packageName = packageName,
                appName = label,
                versionName = pkgInfo.versionName ?: "",
                isSystemApp = isSystem,
                isUpdatedSystemApp = isUpdatedSystem,
                installState = installState,
                safetyLevel = safety,
                apkSizeBytes = apkSize
            )
        }.sortedWith(
            compareBy<DebloatAppItem> { it.appName.lowercase() }
                .thenBy { it.packageName }
        )
    }

    suspend fun uninstallForUser(packageName: String): CommandResult {
        if (!isValidPackageName(packageName) || DebloatSafetyCatalog.isSelfProtected(packageName)) {
            return invalidPackageResult("pm uninstall -k --user 0 $packageName")
        }
        return AnzukuCore.commandExecutor.execute("pm uninstall -k --user 0 $packageName")
    }

    suspend fun disablePackage(packageName: String): CommandResult {
        if (!isValidPackageName(packageName) || DebloatSafetyCatalog.isSelfProtected(packageName)) {
            return invalidPackageResult("pm disable-user --user 0 $packageName")
        }
        return AnzukuCore.commandExecutor.execute("pm disable-user --user 0 $packageName")
    }

    suspend fun restorePackage(packageName: String, wasUninstalled: Boolean): CommandResult {
        if (!isValidPackageName(packageName)) {
            return invalidPackageResult("restore $packageName")
        }
        val cmd = if (wasUninstalled) {
            "cmd package install-existing $packageName && pm enable $packageName"
        } else {
            "pm enable $packageName"
        }
        return AnzukuCore.commandExecutor.execute(cmd)
    }

    suspend fun exportBackupToUri(
        uri: Uri,
        items: List<DebloatAppItem>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = items
                .filter { it.installState != AppInstallState.ENABLED }
                .map { item ->
                    DebloatBackupEntry(
                        packageName = item.packageName,
                        appName = item.appName,
                        action = item.installState.name,
                        isSystemApp = item.isSystemApp
                    )
                }

            val backupFile = DebloatBackupFile(
                schemaVersion = 1,
                exportedAtEpochMs = System.currentTimeMillis(),
                deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                androidSdk = Build.VERSION.SDK_INT,
                entries = entries
            )

            val payload = json.encodeToString(backupFile)
            val stream = appContext.contentResolver.openOutputStream(uri)
                ?: error("Unable to open output stream for backup file")
            stream.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            entries.size
        }
    }

    suspend fun parseBackupFromUri(uri: Uri): Result<DebloatBackupFile> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = appContext.contentResolver.openInputStream(uri)
                ?: error("Unable to read selected backup file")
            val content = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            json.decodeFromString<DebloatBackupFile>(content)
        }
    }

    suspend fun restoreBackup(backup: DebloatBackupFile): Pair<Int, Int> {
        var successCount = 0
        var failCount = 0
        for (entry in backup.entries) {
            if (!isValidPackageName(entry.packageName)) {
                failCount++
                continue
            }
            val wasUninstalled = entry.action == AppInstallState.UNINSTALLED_FOR_USER.name
            val res = restorePackage(entry.packageName, wasUninstalled = wasUninstalled)
            if (res.isSuccess) successCount++ else failCount++
        }
        return successCount to failCount
    }

    suspend fun applyDebloatBackup(backup: DebloatBackupFile): Pair<Int, Int> {
        var successCount = 0
        var failCount = 0
        for (entry in backup.entries) {
            if (!isValidPackageName(entry.packageName) || DebloatSafetyCatalog.isSelfProtected(entry.packageName)) {
                failCount++
                continue
            }
            val res = when (entry.action) {
                AppInstallState.DISABLED.name -> disablePackage(entry.packageName)
                else -> uninstallForUser(entry.packageName)
            }
            if (res.isSuccess) successCount++ else failCount++
        }
        return successCount to failCount
    }

    private suspend fun queryPackageSet(command: String): Set<String>? {
        val result = AnzukuCore.commandExecutor.execute(command, timeoutMs = 10_000L)
        if (!result.isSuccess) return null
        return result.stdout
            .lineSequence()
            .mapNotNull { line ->
                line.trim().takeIf { it.startsWith("package:") }?.removePrefix("package:")?.trim()
            }
            .toSet()
    }

    private fun calculateApkSizeBytes(appInfo: ApplicationInfo): Long {
        var total = 0L
        runCatching {
            appInfo.sourceDir?.let { path -> total += File(path).length() }
            appInfo.splitSourceDirs?.forEach { splitPath -> total += File(splitPath).length() }
        }
        return total
    }

    private fun isValidPackageName(packageName: String): Boolean {
        return PACKAGE_NAME_REGEX.matches(packageName)
    }

    private fun invalidPackageResult(cmd: String): CommandResult {
        return CommandResult(
            command = cmd,
            exitCode = -1,
            stdout = "",
            stderr = "Package name rejected or protected",
            backend = AnzukuCore.commandExecutor.resolveActiveBackend()
        )
    }

    companion object {
        private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z0-9._]+$")
    }
}
