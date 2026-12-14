package com.anzuku.toolkit.domain.model

/**
 * Lifecycle state of the Shizuku service and binder authorization.
 */
enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_DENIED,
    RUNNING_ADB,
    RUNNING_ROOT,
    PRE_V11_UNSUPPORTED
}

/**
 * Snapshot of Shizuku binder, authorization, and UserService shell bridge metadata.
 */
data class ShizukuInfo(
    val status: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    val isInstalled: Boolean = false,
    val isBinderAlive: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val uid: Int = -1,
    val apiVersion: Int = -1,
    val patchVersion: Int = -1,
    val seLinuxContext: String? = null,
    val isUserServiceBound: Boolean = false,
    val shouldShowRationale: Boolean = false
) {
    val isReady: Boolean
        get() = (status == ShizukuStatus.RUNNING_ADB || status == ShizukuStatus.RUNNING_ROOT) &&
            isBinderAlive &&
            isPermissionGranted
}
