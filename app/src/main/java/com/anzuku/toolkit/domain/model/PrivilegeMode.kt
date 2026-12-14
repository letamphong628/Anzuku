package com.anzuku.toolkit.domain.model

/**
 * Active privilege tier detected or authorized for Anzuku shell operations.
 */
enum class PrivilegeMode(val hasRootAccess: Boolean) {
    ROOT(hasRootAccess = true),
    TEMP_ROOT(hasRootAccess = true),
    SHIZUKU(hasRootAccess = false),
    NONE(hasRootAccess = false)
}
