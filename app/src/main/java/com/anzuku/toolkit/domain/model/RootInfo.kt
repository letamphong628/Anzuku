package com.anzuku.toolkit.domain.model

/**
 * Root implementation flavor detected on the device.
 */
enum class RootType {
    NONE,
    KERNELSU,
    MAGISK,
    APATCH,
    GENERIC_SU,
    TEMP_ROOT
}

/**
 * Snapshot of verified root / temp-root state and binary metadata.
 */
data class RootInfo(
    val hasRoot: Boolean = false,
    val isTempRoot: Boolean = false,
    val rootType: RootType = RootType.NONE,
    val suBinaryPath: String? = null,
    val suVersion: String? = null,
    val ksudPath: String? = null,
    val kernelSuVersion: String? = null,
    val uidOutput: String? = null
) {
    val privilegeMode: PrivilegeMode
        get() = when {
            !hasRoot -> PrivilegeMode.NONE
            isTempRoot -> PrivilegeMode.TEMP_ROOT
            else -> PrivilegeMode.ROOT
        }
}
