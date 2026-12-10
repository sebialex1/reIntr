package com.sebialex1.reintr.shizuku

import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.util.Log
import com.sebialex1.reintr.BuildConfig
import com.sebialex1.reintr.IShellService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import rikka.shizuku.Shizuku

data class ShizukuStatus(
    val available: Boolean,
    val permissionGranted: Boolean,
    val uid: Int,
    val version: Int,
    val isRoot: Boolean,
)

object ShizukuGateway {
    private const val TAG = "reIntr-Shizuku"
    const val PERMISSION_REQUEST_CODE = 9137

    private val mutex = Mutex()

    @Volatile
    private var shellService: IShellService? = null

    @Volatile
    private var pending: CompletableDeferred<IShellService?>? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val service = binder?.let { IShellService.Stub.asInterface(it) }
            shellService = service
            pending?.complete(service)
            pending = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
        }
    }

    fun status(): ShizukuStatus = try {
        val binder = Shizuku.getBinder()
        if (binder == null || !binder.pingBinder()) {
            ShizukuStatus(false, false, -1, -1, false)
        } else {
            val uid = Shizuku.getUid()
            ShizukuStatus(
                available = true,
                permissionGranted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED,
                uid = uid,
                version = Shizuku.getVersion(),
                isRoot = uid == 0,
            )
        }
    } catch (t: Throwable) {
        Log.w(TAG, "status: ${t.message}")
        ShizukuStatus(false, false, -1, -1, false)
    }

    fun requestPermission() {
        val binder = Shizuku.getBinder() ?: return
        if (!binder.pingBinder()) return
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return
        if (!Shizuku.shouldShowRequestPermissionRationale()) {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        }
    }

    private suspend fun ensureService(): IShellService? {
        shellService?.let { return it }
        return mutex.withLock {
            shellService?.let { return@withLock it }
            if (!status().permissionGranted) return@withLock null

            val deferred = CompletableDeferred<IShellService?>()
            pending = deferred
            val args = Shizuku.UserServiceArgs(
                ComponentName(BuildConfig.APPLICATION_ID, ShellUserService::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("shell")
                .version(BuildConfig.VERSION_CODE)
                .tag("reintr-shell")

            try {
                Shizuku.bindUserService(args, connection)
                withTimeoutOrNull(15_000) { deferred.await() }
            } catch (t: Throwable) {
                Log.w(TAG, "bind: ${t.message}")
                pending = null
                null
            }
        }
    }

    suspend fun shell(command: String): ShellResult = withContext(Dispatchers.IO) {
        val service = ensureService()
            ?: return@withContext ShellResult(false, "", "Shizuku shell service unavailable")

        try {
            val json = JSONObject(service.exec(command))
            ShellResult(json.optInt("code") == 0, json.optString("out"), json.optString("err"))
        } catch (t: Throwable) {
            Log.w(TAG, "exec: ${t.message}")
            shellService = null
            ShellResult(false, "", t.message ?: "exec failed")
        }
    }

    data class ShellResult(val ok: Boolean, val stdout: String, val stderr: String)
}
