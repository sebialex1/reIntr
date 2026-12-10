package com.sebialex1.reintr.shizuku

import android.content.pm.PackageManager
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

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
    private const val NEW_PROCESS_TRANSACTION = 7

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

    suspend fun shell(command: String): ShellResult = withContext(Dispatchers.IO) {
        if (!status().permissionGranted) {
            return@withContext ShellResult(false, "", "Shizuku permission not granted")
        }
        val binder = Shizuku.getBinder()
        if (binder == null || !binder.isBinderAlive) {
            return@withContext ShellResult(false, "", "Shizuku binder unavailable")
        }
        try {
            val process = newProcess(binder, command)
                ?: return@withContext ShellResult(false, "", "Shizuku returned no process")
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val error = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            val code = process.waitFor()
            ShellResult(code == 0, output, error)
        } catch (t: Throwable) {
            Log.w(TAG, "shell: ${t.message}")
            ShellResult(false, "", t.message ?: "unknown error")
        }
    }

    private fun newProcess(binder: IBinder, command: String): Process? {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken("moe.shizuku.server.IShizukuService")
            data.writeStringArray(arrayOf("sh", "-c", command))
            data.writeStringArray(null)
            data.writeString(null)
            binder.transact(NEW_PROCESS_TRANSACTION, data, reply, 0)
            reply.readException()
            val remote = reply.readStrongBinder() ?: return null
            val clazz = Class.forName("rikka.shizuku.ShizukuRemoteProcess")
            val ctor = clazz.getDeclaredConstructor(IBinder::class.java)
            ctor.isAccessible = true
            return ctor.newInstance(remote) as? Process
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    data class ShellResult(val ok: Boolean, val stdout: String, val stderr: String)
}
