package com.anzuku.toolkit.domain.model

import kotlinx.serialization.Serializable

enum class DebloatSafetyLevel {
    RECOMMENDED,
    CAUTION,
    EXPERT,
    USER
}

enum class AppInstallState {
    ENABLED,
    DISABLED,
    UNINSTALLED_FOR_USER
}

enum class DebloatFilter {
    ALL,
    SYSTEM,
    RECOMMENDED,
    CAUTION,
    REMOVED_OR_DISABLED
}

data class DebloatAppItem(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val isUpdatedSystemApp: Boolean,
    val installState: AppInstallState,
    val safetyLevel: DebloatSafetyLevel,
    val apkSizeBytes: Long
)

@Serializable
data class DebloatBackupEntry(
    val packageName: String,
    val appName: String,
    val action: String,
    val isSystemApp: Boolean = true
)

@Serializable
data class DebloatBackupFile(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val deviceModel: String,
    val androidSdk: Int,
    val entries: List<DebloatBackupEntry>
)
