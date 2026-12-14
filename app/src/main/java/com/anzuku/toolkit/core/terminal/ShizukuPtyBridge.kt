package com.anzuku.toolkit.core.terminal

import android.content.Context
import android.system.Os
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.domain.model.ExecutionBackend
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * Interactive PTY-to-Shizuku bridge backed by private FIFO pipes inside app cache.
 * Allows [com.termux.view.TerminalSession] to render ANSI output and stream commands
 * over Shizuku Binder (UID 2000) without requiring INTERNET permission.
 */
class ShizukuPtyBridge(
    appContext: Context,
    private val initialCwd: String = "/sdcard"
) {

    private val bridgeDir = File(appContext.cacheDir, "shizuku_pty_${UUID.randomUUID()}")
    private val inFifo = File(bridgeDir, "in.fifo")
    private val outFifo = File(bridgeDir, "out.fifo")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var outStream: OutputStream? = null

    @Volatile
    private var inStream: FileInputStream? = null

    @Volatile
    private var activeCommandJob: Job? = null

    @Volatile
    private var closed = false

    @Volatile
    private var currentCwd: String = initialCwd

    fun prepareShellScript(): String {
        bridgeDir.mkdirs()
        runCatching {
            if (!inFifo.exists()) Os.mkfifo(inFifo.absolutePath, 384)
            if (!outFifo.exists()) Os.mkfifo(outFifo.absolutePath, 384)
        }
        val safeIn = shellQuote(inFifo.absolutePath)
        val safeOut = shellQuote(outFifo.absolutePath)
        return "stty -isig 2>/dev/null; cat $safeOut & ANZ_CAT_PID=\$!; cat > $safeIn; kill \$ANZ_CAT_PID 2>/dev/null"
    }

    fun startIoLoop(onBridgeClosed: () -> Unit) {
        scope.launch {
            runCatching {
                val writer = FileOutputStream(outFifo)
                outStream = writer

                val uid = AnzukuCore.shizukuManager.shizukuInfo.value.uid
                writeAnsi(
                    writer,
                    "\u001b[36;1m[Anzuku Shizuku Shell • UID $uid]\u001b[0m\r\n"
                )
                writePrompt(writer)

                val reader = FileInputStream(inFifo)
                inStream = reader

                val lineBuffer = StringBuilder()
                val byteBuf = ByteArray(1024)

                while (!closed) {
                    val read = reader.read(byteBuf)
                    if (read <= 0) break

                    for (i in 0 until read) {
                        val b = byteBuf[i].toInt() and 0xFF
                        when (b) {
                            3 -> { // Ctrl+C
                                activeCommandJob?.cancel()
                                activeCommandJob = null
                                lineBuffer.clear()
                                writeAnsi(writer, "^C\r\n")
                                writePrompt(writer)
                            }
                            4 -> { // Ctrl+D
                                if (lineBuffer.isEmpty()) {
                                    closed = true
                                    break
                                }
                            }
                            10, 13 -> { // LF or CR
                                val cmd = lineBuffer.toString().trim()
                                lineBuffer.clear()
                                if (cmd.isEmpty()) {
                                    writePrompt(writer)
                                } else {
                                    handleUserCommand(writer, cmd, onBridgeClosed)
                                }
                            }
                            8, 127 -> { // Backspace / DEL
                                if (lineBuffer.isNotEmpty()) {
                                    lineBuffer.deleteCharAt(lineBuffer.length - 1)
                                }
                            }
                            else -> {
                                if (b >= 32 || b == 9) {
                                    lineBuffer.append(b.toChar())
                                }
                            }
                        }
                    }
                }
            }
            close()
            onBridgeClosed()
        }
    }

    private fun handleUserCommand(
        writer: OutputStream,
        command: String,
        onBridgeClosed: () -> Unit
    ) {
        when {
            command == "exit" || command == "quit" -> {
                writeAnsi(writer, "[Shizuku session exited]\r\n")
                closed = true
                close()
                onBridgeClosed()
                return
            }
            command == "clear" -> {
                writeAnsi(writer, "\u001b[2J\u001b[H")
                writePrompt(writer)
                return
            }
        }

        activeCommandJob?.cancel()
        activeCommandJob = scope.launch {
            try {
                if (command == "cd" || command.startsWith("cd ")) {
                    val targetArg = command.removePrefix("cd").trim().ifEmpty { "/sdcard" }
                    val cdCmd = "cd ${shellQuote(currentCwd)} 2>/dev/null; cd $targetArg && pwd"
                    val res = AnzukuCore.shizukuManager.execViaShizuku(cdCmd, timeoutMs = 5_000L)
                    if (res.isSuccess && res.stdout.isNotBlank()) {
                        currentCwd = res.stdout.trim().lineSequence().last()
                    } else if (res.stderr.isNotBlank()) {
                        writeAnsi(writer, "${res.stderr.trimEnd().replace("\n", "\r\n")}\r\n")
                    }
                } else {
                    val wrapped = "cd ${shellQuote(currentCwd)} 2>/dev/null; $command"
                    AnzukuCore.commandExecutor
                        .executeStreaming(wrapped, preferredBackend = ExecutionBackend.SHIZUKU)
                        .collect { line ->
                            writeAnsi(writer, "$line\r\n")
                        }
                }
            } catch (_: CancellationException) {
                // Handled by Ctrl+C or new command
            } catch (t: Throwable) {
                writeAnsi(writer, "\u001b[31m${t.message ?: t.javaClass.simpleName}\u001b[0m\r\n")
            } finally {
                if (!closed) {
                    writePrompt(writer)
                }
            }
        }
    }

    private fun writePrompt(writer: OutputStream) {
        writeAnsi(writer, "\u001b[34;1mshizuku\u001b[0m:\u001b[33m$currentCwd\u001b[0m $ ")
    }

    @Synchronized
    private fun writeAnsi(writer: OutputStream, text: String) {
        runCatching {
            writer.write(text.toByteArray(StandardCharsets.UTF_8))
            writer.flush()
        }
    }

    fun close() {
        closed = true
        activeCommandJob?.cancel()
        runCatching { inStream?.close() }
        runCatching { outStream?.close() }
        inStream = null
        outStream = null
        scope.cancel()
        runCatching { bridgeDir.deleteRecursively() }
    }

    private fun shellQuote(value: String): String {
        return "'" + value.replace("'", "'\"'\"'") + "'"
    }
}
