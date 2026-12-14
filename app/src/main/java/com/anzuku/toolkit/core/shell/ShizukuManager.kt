package com.anzuku.toolkit.core.shell

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import com.anzuku.toolkit.BuildConfig
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.ExecutionBackend
import com.anzuku.toolkit.domain.model.ShizukuInfo
import com.anzuku.toolkit.domain.model.ShizukuStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.lang.reflect.Method
import java.util.concurrent.TimeUnit

/**
 * Manages Shizuku lifecycle listeners, permission requests, UserService binding, and
 * shell command execution over Shizuku Binder.
 */
class ShizukuManager(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bindMutex = Mutex()

    private val _shizukuInfo = MutableStateFlow(ShizukuInfo())
    val shizukuInfo: StateFlow<ShizukuInfo> = _shizukuInfo.asStateFlow()

    @Volatile
    private var shellService: IShellService? = null

    @Volatile
    private var pendingServiceDeferred: CompletableDeferred<IShellService?>? = null

    @Volatile
    private var listenersRegistered = false

    private val userServiceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, ShizukuShellUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val bound = service?.takeIf { it.pingBinder() }?.let { IShellService.Stub.asInterface(it) }
            shellService = bound
            pendingServiceDeferred?.complete(bound)
            pendingServiceDeferred = null
            _shizukuInfo.value = _shizukuInfo.value.copy(isUserServiceBound = bound != null)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
            pendingServiceDeferred?.complete(null)
            pendingServiceDeferred = null
            _shizukuInfo.value = _shizukuInfo.value.copy(isUserServiceBound = false)
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        scope.launch {
            val info = refreshStatus()
            if (info.isReady) {
                getOrBindShellService()
            }
        }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        clearShellService()
        scope.launch { refreshStatus() }
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
                scope.launch {
                    val info = refreshStatus()
                    if (grantResult == PackageManager.PERMISSION_GRANTED && info.isReady) {
                        getOrBindShellService()
                    }
                }
            }
        }

    private val reflectedNewProcess: Method? by lazy {
        runCatching {
            Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply {
                isAccessible = true
            }
        }.getOrNull()
    }

    fun registerListeners() {
        if (listenersRegistered) return
        listenersRegistered = true
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
    }

    fun unregisterListeners() {
        if (!listenersRegistered) return
        listenersRegistered = false
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
            unbindShellService()
        }
    }

    suspend fun refreshStatus(): ShizukuInfo = withContext(Dispatchers.IO) {
        val installed = isShizukuPackageInstalled()
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

        if (!binderAlive) {
            clearShellService()
            val status = if (installed) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
            val info = ShizukuInfo(
                status = status,
                isInstalled = installed,
                isBinderAlive = false
            )
            _shizukuInfo.value = info
            return@withContext info
        }

        val isPreV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
        if (isPreV11) {
            val info = ShizukuInfo(
                status = ShizukuStatus.PRE_V11_UNSUPPORTED,
                isInstalled = installed,
                isBinderAlive = true
            )
            _shizukuInfo.value = info
            return@withContext info
        }

        val permissionGranted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        val shouldShowRationale = if (!permissionGranted) {
            runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)
        } else {
            false
        }

        val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
        val apiVersion = runCatching { Shizuku.getVersion() }.getOrDefault(-1)
        val patchVersion = runCatching { Shizuku.getServerPatchVersion() }.getOrDefault(-1)
        val seLinux = runCatching { Shizuku.getSELinuxContext() }.getOrNull()
        val isServiceAlive = shellService?.asBinder()?.isBinderAlive == true

        val status = when {
            !permissionGranted -> ShizukuStatus.PERMISSION_DENIED
            uid == 0 -> ShizukuStatus.RUNNING_ROOT
            else -> ShizukuStatus.RUNNING_ADB
        }

        val info = ShizukuInfo(
            status = status,
            isInstalled = installed || binderAlive,
            isBinderAlive = true,
            isPermissionGranted = permissionGranted,
            uid = uid,
            apiVersion = apiVersion,
            patchVersion = patchVersion,
            seLinuxContext = seLinux,
            isUserServiceBound = isServiceAlive,
            shouldShowRationale = shouldShowRationale
        )
        _shizukuInfo.value = info
        info
    }

    fun requestPermission(): Boolean {
        val canRequest = runCatching {
            Shizuku.pingBinder() && !Shizuku.isPreV11()
        }.getOrDefault(false)
        if (!canRequest) return false

        return runCatching {
            Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            true
        }.getOrDefault(false)
    }

    suspend fun getOrBindShellService(timeoutMs: Long = BIND_TIMEOUT_MS): IShellService? {
        val current = shellService
        if (current != null && runCatching { current.asBinder().isBinderAlive }.getOrDefault(false)) {
            return current
        }

        if (!_shizukuInfo.value.isReady) {
            val refreshed = refreshStatus()
            if (!refreshed.isReady) return null
        }

        return bindMutex.withLock {
            val rechecked = shellService
            if (rechecked != null && runCatching { rechecked.asBinder().isBinderAlive }.getOrDefault(false)) {
                return@withLock rechecked
            }

            val deferred = CompletableDeferred<IShellService?>()
            pendingServiceDeferred = deferred

            val bindStarted = withContext(Dispatchers.Main.immediate) {
                runCatching {
                    Shizuku.bindUserService(userServiceArgs, userServiceConnection)
                    true
                }.getOrDefault(false)
            }

            if (!bindStarted) {
                pendingServiceDeferred = null
                return@withLock null
            }

            val boundService = withTimeoutOrNull(timeoutMs) { deferred.await() }
            if (boundService == null) {
                pendingServiceDeferred = null
            }
            boundService
        }
    }

    fun unbindShellService() {
        runCatching {
            Shizuku.unbindUserService(userServiceArgs, userServiceConnection, true)
        }
        clearShellService()
    }

    suspend fun execViaShizuku(
        command: String,
        timeoutMs: Long = DEFAULT_COMMAND_TIMEOUT_MS
    ): CommandResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        val currentStatus = if (_shizukuInfo.value.isReady) _shizukuInfo.value else refreshStatus()
        if (!currentStatus.isReady) {
            return@withContext CommandResult(
                command = command,
                exitCode = -1,
                stdout = "",
                stderr = "Shizuku is not ready (${currentStatus.status.name})",
                backend = ExecutionBackend.SHIZUKU,
                durationMs = System.currentTimeMillis() - startMs
            )
        }

        // Primary path: bound ShizukuShellUserService AIDL bridge
        val service = getOrBindShellService()
        if (service != null) {
            val bundle = runCatching { service.exec(command, timeoutMs) }
                .onFailure { clearShellService() }
                .getOrNull()

            if (bundle != null) {
                return@withContext CommandResult(
                    command = command,
                    exitCode = bundle.getInt(ShizukuShellUserService.KEY_EXIT_CODE, -1),
                    stdout = bundle.getString(ShizukuShellUserService.KEY_STDOUT).orEmpty(),
                    stderr = bundle.getString(ShizukuShellUserService.KEY_STDERR).orEmpty(),
                    backend = ExecutionBackend.SHIZUKU,
                    durationMs = bundle.getLong(
                        ShizukuShellUserService.KEY_DURATION_MS,
                        System.currentTimeMillis() - startMs
                    ),
                    timedOut = bundle.getBoolean(ShizukuShellUserService.KEY_TIMED_OUT, false)
                )
            }
        }

        // Secondary fallback path: Shizuku.newProcess (API 13.x internal method)
        execViaShizukuRemoteProcess(command, timeoutMs, startMs)
    }

    internal fun createStreamingRemoteProcess(command: String): ShizukuRemoteProcess? {
        val method = reflectedNewProcess ?: return null
        return runCatching {
            method.invoke(null, arrayOf("sh", "-c", command), null, null) as? ShizukuRemoteProcess
        }.getOrNull()
    }

    private suspend fun execViaShizukuRemoteProcess(
        command: String,
        timeoutMs: Long,
        startMs: Long
    ): CommandResult = coroutineScope {
        val process = createStreamingRemoteProcess(command)
            ?: return@coroutineScope CommandResult(
                command = command,
                exitCode = -1,
                stdout = "",
                stderr = "Unable to bind Shizuku UserService or start ShizukuRemoteProcess",
                backend = ExecutionBackend.SHIZUKU,
                durationMs = System.currentTimeMillis() - startMs
            )

        runCatching {
            val stdoutDeferred = async(Dispatchers.IO) {
                process.inputStream.bufferedReader().use { it.readText() }
            }
            val stderrDeferred = async(Dispatchers.IO) {
                process.errorStream.bufferedReader().use { it.readText() }
            }

            val finished = process.waitForTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                runCatching { process.destroy() }
            }
            val stdout = stdoutDeferred.await()
            val stderr = stderrDeferred.await()
            val exitCode = if (finished) runCatching { process.exitValue() }.getOrDefault(-1) else -1

            CommandResult(
                command = command,
                exitCode = exitCode,
                stdout = stdout,
                stderr = stderr,
                backend = ExecutionBackend.SHIZUKU,
                durationMs = System.currentTimeMillis() - startMs,
                timedOut = !finished
            )
        }.getOrElse { error ->
            runCatching { process.destroy() }
            CommandResult(
                command = command,
                exitCode = -1,
                stdout = "",
                stderr = error.message ?: error.javaClass.simpleName,
                backend = ExecutionBackend.SHIZUKU,
                durationMs = System.currentTimeMillis() - startMs
            )
        }
    }

    private fun clearShellService() {
        shellService = null
        _shizukuInfo.value = _shizukuInfo.value.copy(isUserServiceBound = false)
    }

    private fun isShizukuPackageInstalled(): Boolean {
        return runCatching {
            val pm = appContext.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(SHIZUKU_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SHIZUKU_DOWNLOAD_URL = "https://shizuku.rikka.app/download/"
        const val ADB_START_COMMAND =
            "adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh"
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 1001
        private const val BIND_TIMEOUT_MS = 3_000L
        private const val DEFAULT_COMMAND_TIMEOUT_MS = 30_000L

        fun openShizukuApp(context: Context): Boolean {
            val launchIntent = context.packageManager
                .getLaunchIntentForPackage(SHIZUKU_PACKAGE)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                ?: return false
            return runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }

        fun openShizukuDownloadPage(context: Context): Boolean {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SHIZUKU_DOWNLOAD_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        fun openDeveloperOptions(context: Context): Boolean {
            val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launchedDev = runCatching {
                context.startActivity(devIntent)
                true
            }.getOrDefault(false)
            if (launchedDev) return true

            val settingsIntent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(settingsIntent)
                true
            }.getOrDefault(false)
        }
    }
}
