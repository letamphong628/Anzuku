package com.anzuku.toolkit.core.shell

import android.content.Context
import android.os.Bundle
import android.os.Process
import androidx.annotation.Keep
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Remote privileged shell service hosted in Shizuku's UserService process (ADB shell or Root).
 * Completely self-contained so it never initializes Application/UI state inside the remote process.
 */
@Keep
class ShizukuShellUserService : IShellService.Stub {

    constructor() : super()

    constructor(@Suppress("UNUSED_PARAMETER") context: Context) : super()

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun exec(command: String, timeoutMs: Long): Bundle {
        val startMs = System.currentTimeMillis()
        val effectiveTimeoutMs = timeoutMs.coerceIn(200L, MAX_TIMEOUT_MS)

        return try {
            val process = ProcessBuilder("sh", "-c", command).start()
            val stdoutHolder = StreamBuffer(MAX_OUTPUT_BYTES)
            val stderrHolder = StreamBuffer(MAX_OUTPUT_BYTES)

            val outThread = Thread({ stdoutHolder.drain(process.inputStream) }, "shizuku-stdout").apply {
                isDaemon = true
                start()
            }
            val errThread = Thread({ stderrHolder.drain(process.errorStream) }, "shizuku-stderr").apply {
                isDaemon = true
                start()
            }

            val finished = process.waitFor(effectiveTimeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
            }
            outThread.join(1_000L)
            errThread.join(1_000L)

            val exitCode = if (finished) {
                runCatching { process.exitValue() }.getOrDefault(-1)
            } else {
                -1
            }

            Bundle().apply {
                putInt(KEY_EXIT_CODE, exitCode)
                putString(KEY_STDOUT, stdoutHolder.asString())
                putString(KEY_STDERR, stderrHolder.asString())
                putBoolean(KEY_TIMED_OUT, !finished)
                putLong(KEY_DURATION_MS, System.currentTimeMillis() - startMs)
            }
        } catch (t: Throwable) {
            Bundle().apply {
                putInt(KEY_EXIT_CODE, -1)
                putString(KEY_STDOUT, "")
                putString(KEY_STDERR, t.message ?: t.javaClass.simpleName)
                putBoolean(KEY_TIMED_OUT, false)
                putLong(KEY_DURATION_MS, System.currentTimeMillis() - startMs)
            }
        }
    }

    private class StreamBuffer(private val maxBytes: Int) {
        private val out = ByteArrayOutputStream()
        private var truncated = false

        fun drain(stream: InputStream) {
            val buffer = ByteArray(8192)
            stream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    val remaining = maxBytes - out.size()
                    if (remaining > 0) {
                        out.write(buffer, 0, minOf(read, remaining))
                    }
                    if (read > remaining) {
                        truncated = true
                    }
                }
            }
        }

        fun asString(): String {
            val text = String(out.toByteArray(), StandardCharsets.UTF_8)
            return if (truncated) "$text\n[output truncated at 512 KB]" else text
        }
    }

    companion object {
        const val KEY_EXIT_CODE = "exit_code"
        const val KEY_STDOUT = "stdout"
        const val KEY_STDERR = "stderr"
        const val KEY_TIMED_OUT = "timed_out"
        const val KEY_DURATION_MS = "duration_ms"

        private const val MAX_OUTPUT_BYTES = 512 * 1024
        private const val MAX_TIMEOUT_MS = 10 * 60 * 1000L
    }
}
