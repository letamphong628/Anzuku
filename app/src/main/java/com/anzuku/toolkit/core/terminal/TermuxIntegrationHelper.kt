package com.anzuku.toolkit.core.terminal

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Safely detects Termux installation and forwards commands via Termux's RUN_COMMAND API.
 */
object TermuxIntegrationHelper {

    const val TERMUX_PACKAGE = "com.termux"
    private const val TERMUX_RUN_COMMAND_SERVICE = "com.termux.app.RunCommandService"
    private const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    private const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
    private const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
    private const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
    private const val EXTRA_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"
    private const val TERMUX_SH_PATH = "/data/data/com.termux/files/usr/bin/sh"

    sealed interface TermuxRunOutcome {
        data object Launched : TermuxRunOutcome
        data object NotInstalled : TermuxRunOutcome
        data object PermissionDenied : TermuxRunOutcome
        data class Error(val message: String) : TermuxRunOutcome
    }

    fun isTermuxInstalled(context: Context): Boolean {
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(TERMUX_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(TERMUX_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun openTermuxApp(context: Context): Boolean {
        val intent = context.packageManager
            .getLaunchIntentForPackage(TERMUX_PACKAGE)
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ?: return false
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun runCommandInTermux(context: Context, command: String): TermuxRunOutcome {
        if (!isTermuxInstalled(context)) {
            return TermuxRunOutcome.NotInstalled
        }

        val intent = Intent(ACTION_RUN_COMMAND).apply {
            component = ComponentName(TERMUX_PACKAGE, TERMUX_RUN_COMMAND_SERVICE)
            putExtra(EXTRA_COMMAND_PATH, TERMUX_SH_PATH)
            putExtra(EXTRA_ARGUMENTS, arrayOf("-c", command))
            putExtra(EXTRA_BACKGROUND, false)
            putExtra(EXTRA_SESSION_ACTION, "0")
        }

        return try {
            context.startService(intent)
            TermuxRunOutcome.Launched
        } catch (_: SecurityException) {
            TermuxRunOutcome.PermissionDenied
        } catch (t: Throwable) {
            TermuxRunOutcome.Error(t.message ?: t.javaClass.simpleName)
        }
    }
}
