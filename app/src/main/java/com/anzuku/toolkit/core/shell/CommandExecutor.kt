package com.anzuku.toolkit.core.shell

import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.ExecutionBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Unified command execution engine shared across all Anzuku tabs.
 * Enforces strict backend priority: Root (su) -> Shizuku -> Normal Shell.
 */
class CommandExecutor(
    private val rootDetector: RootDetector,
    private val shizukuManager: ShizukuManager
) {

    fun resolveActiveBackend(): ExecutionBackend {
        return when {
            rootDetector.rootInfo.value.hasRoot -> ExecutionBackend.ROOT
            shizukuManager.shizukuInfo.value.isReady -> ExecutionBackend.SHIZUKU
            else -> ExecutionBackend.NORMAL
        }
    }

    suspend fun execute(
        command: String,
        preferredBackend: ExecutionBackend? = null,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): CommandResult {
        val backend = preferredBackend ?: resolveActiveBackend()
        return when (backend) {
            ExecutionBackend.ROOT -> executeAsRoot(command, timeoutMs)
            ExecutionBackend.SHIZUKU -> executeViaShizuku(command, timeoutMs)
            ExecutionBackend.NORMAL -> executeNormal(command, timeoutMs)
        }
    }

    suspend fun executeAsRoot(
        command: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): CommandResult {
        var rootState = rootDetector.rootInfo.value
        if (!rootState.hasRoot) {
            rootState = rootDetector.refresh()
        }
        val suExecutable = rootState.suBinaryPath
        if (!rootState.hasRoot || suExecutable.isNullOrBlank()) {
            return CommandResult(
                command = command,
                exitCode = -1,
                stdout = "",
                stderr = "Root privilege is not available on this device",
                backend = ExecutionBackend.ROOT
            )
        }
        return runLocalProcess(
            argv = listOf(suExecutable, "-c", command),
            displayCommand = command,
            backend = ExecutionBackend.ROOT,
            timeoutMs = timeoutMs
        )
    }

    suspend fun executeViaShizuku(
        command: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): CommandResult {
        return shizukuManager.execViaShizuku(command, timeoutMs)
    }

    suspend fun executeNormal(
        command: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): CommandResult {
        return runLocalProcess(
            argv = listOf("sh", "-c", command),
            displayCommand = command,
            backend = ExecutionBackend.NORMAL,
            timeoutMs = timeoutMs
        )
    }

    fun executeStreaming(
        command: String,
        preferredBackend: ExecutionBackend? = null
    ): Flow<String> = channelFlow {
        val backend = preferredBackend ?: resolveActiveBackend()
        when (backend) {
            ExecutionBackend.ROOT -> {
                val rootState = if (rootDetector.rootInfo.value.hasRoot) {
                    rootDetector.rootInfo.value
                } else {
                    rootDetector.refresh()
                }
                val suExecutable = rootState.suBinaryPath
                if (!rootState.hasRoot || suExecutable.isNullOrBlank()) {
                    send("[error] Root privilege is not available")
                    return@channelFlow
                }
                streamLocalProcess(listOf(suExecutable, "-c", command)) { line -> send(line) }
            }

            ExecutionBackend.NORMAL -> {
                streamLocalProcess(listOf("sh", "-c", command)) { line -> send(line) }
            }

            ExecutionBackend.SHIZUKU -> {
                val remoteProcess = shizukuManager.createStreamingRemoteProcess(command)
                if (remoteProcess != null) {
                    try {
                        remoteProcess.inputStream.bufferedReader().useLines { lines ->
                            for (line in lines) {
                                send(line)
                            }
                        }
                        remoteProcess.errorStream.bufferedReader().useLines { lines ->
                            for (line in lines) {
                                send(line)
                            }
                        }
                        remoteProcess.waitFor()
                    } finally {
                        runCatching { remoteProcess.destroy() }
                    }
                } else {
                    val result = shizukuManager.execViaShizuku(command, STREAM_FALLBACK_TIMEOUT_MS)
                    result.combinedOutput
                        .lineSequence()
                        .filter { it.isNotEmpty() }
                        .forEach { send(it) }
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun streamLocalProcess(
        argv: List<String>,
        onLine: suspend (String) -> Unit
    ) {
        val process = ProcessBuilder(argv)
            .redirectErrorStream(true)
            .start()
        try {
            process.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    onLine(line)
                }
            }
            process.waitFor()
        } finally {
            runCatching { process.destroyForcibly() }
        }
    }

    private suspend fun runLocalProcess(
        argv: List<String>,
        displayCommand: String,
        backend: ExecutionBackend,
        timeoutMs: Long
    ): CommandResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val effectiveTimeout = timeoutMs.coerceAtLeast(200L)

        runCatching {
            coroutineScope {
                val process = ProcessBuilder(argv).start()
                val stdoutDeferred = async(Dispatchers.IO) {
                    process.inputStream.bufferedReader().use { it.readText() }
                }
                val stderrDeferred = async(Dispatchers.IO) {
                    process.errorStream.bufferedReader().use { it.readText() }
                }

                val finished = process.waitFor(effectiveTimeout, TimeUnit.MILLISECONDS)
                if (!finished) {
                    process.destroyForcibly()
                }

                val stdout = stdoutDeferred.await()
                val stderr = stderrDeferred.await()
                val exitCode = if (finished) {
                    runCatching { process.exitValue() }.getOrDefault(-1)
                } else {
                    -1
                }

                CommandResult(
                    command = displayCommand,
                    exitCode = exitCode,
                    stdout = stdout,
                    stderr = stderr,
                    backend = backend,
                    durationMs = System.currentTimeMillis() - startMs,
                    timedOut = !finished
                )
            }
        }.getOrElse { error ->
            CommandResult(
                command = displayCommand,
                exitCode = -1,
                stdout = "",
                stderr = error.message ?: error.javaClass.simpleName,
                backend = backend,
                durationMs = System.currentTimeMillis() - startMs
            )
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 30_000L
        private const val STREAM_FALLBACK_TIMEOUT_MS = 120_000L
    }
}
