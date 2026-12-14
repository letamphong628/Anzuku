package com.anzuku.toolkit

import android.app.Application
import android.os.Build
import com.anzuku.toolkit.core.shell.AnzukuCore
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Application entry point for Anzuku.
 * Initializes hidden API exemptions and the core shell/Shizuku/root subsystem.
 */
class AnzukuApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                HiddenApiBypass.addHiddenApiExemptions("L")
            }
        }
        AnzukuCore.init(this)
    }
}
