package com.anzuku.toolkit.domain.model

/**
 * Execution backend used by [com.anzuku.toolkit.core.shell.CommandExecutor].
 */
enum class ExecutionBackend {
    ROOT,
    SHIZUKU,
    NORMAL
}

/**
 * Result of executing a shell command through Root, Shizuku, or Normal Shell.
 */
data class CommandResult(
    val command: String,
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val backend: ExecutionBackend,
    val durationMs: Long = 0L,
    val timedOut: Boolean = false
) {
    val isSuccess: Boolean
        get() = !timedOut && exitCode == 0

    val combinedOutput: String
        get() = buildString {
            if (stdout.isNotBlank()) append(stdout.trimEnd())
            if (stderr.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append(stderr.trimEnd())
            }
        }
}
