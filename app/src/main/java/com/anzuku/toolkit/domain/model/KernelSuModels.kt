package com.anzuku.toolkit.domain.model

data class KernelSystemInfo(
    val unameFull: String = "",
    val kernelRelease: String = "",
    val seLinuxStatus: String = "Unknown",
    val rootType: RootType = RootType.NONE,
    val rootVersion: String? = null,
    val suBinaryPath: String? = null,
    val ksudPath: String? = null,
    val hasKsud: Boolean = false,
    val moduleDirExists: Boolean = false
)

data class SuperuserApp(
    val packageName: String,
    val appName: String,
    val uid: Int,
    val source: String
)

data class KernelSuModule(
    val id: String,
    val name: String,
    val version: String,
    val versionCode: String,
    val author: String,
    val description: String,
    val isEnabled: Boolean,
    val isMarkedForRemoval: Boolean,
    val isUpdatedPendingReboot: Boolean
)
