package com.anzuku.toolkit.core.shell

import android.content.Context
import com.anzuku.toolkit.domain.model.PrivilegeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Shared singleton holder for Anzuku's core shell services initialized in [com.anzuku.toolkit.AnzukuApplication].
 */
object AnzukuCore {

    private val coreScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var initialized = false

    lateinit var rootDetector: RootDetector
        private set

    lateinit var shizukuManager: ShizukuManager
        private set

    lateinit var commandExecutor: CommandExecutor
        private set

    lateinit var activePrivilegeMode: StateFlow<PrivilegeMode>
        private set

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appContext = context.applicationContext
            rootDetector = RootDetector()
            shizukuManager = ShizukuManager(appContext).apply {
                registerListeners()
            }
            commandExecutor = CommandExecutor(
                rootDetector = rootDetector,
                shizukuManager = shizukuManager
            )
            activePrivilegeMode = combine(
                rootDetector.rootInfo,
                shizukuManager.shizukuInfo
            ) { root, shizuku ->
                when {
                    root.hasRoot -> root.privilegeMode
                    shizuku.isReady -> PrivilegeMode.SHIZUKU
                    else -> PrivilegeMode.NONE
                }
            }.stateIn(
                scope = coreScope,
                started = SharingStarted.Eagerly,
                initialValue = PrivilegeMode.NONE
            )
            initialized = true
        }
    }

    suspend fun refreshAllPrivileges() = coroutineScope {
        val rootDeferred = async { rootDetector.refresh() }
        val shizukuDeferred = async { shizukuManager.refreshStatus() }
        rootDeferred.await()
        shizukuDeferred.await()
    }
}
