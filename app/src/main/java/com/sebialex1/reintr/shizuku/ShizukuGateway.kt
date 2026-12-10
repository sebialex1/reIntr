package com.sebialex1.reintr.shizuku

import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.shizuku.server.IRemoteProcess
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
    private const val TRANSACTION_NEW_PROCESS = 7

    fun status(): ShizukuStatus = try {
        if (!Shizuku.pingBinder()) {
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
        if (!Shizuku.pingBinder()) return
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return
        if (!Shizuku.shouldShowRequestPermissionRationale()) {
            Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        }
    }

    /**
     * `Shizuku.newProcess` is private in current API, so call IShizukuService
     * transaction 7 directly with the same parcel layout. This stays compatible
     * with AIDL-generated IRemoteProcess from app/src/main/aidl.
     */
    suspend fun shell(command: String): ShellResult = withContext(Dispatchers.IO) {
        if (!status().permissionGranted) {
            return@withContext ShellResult(false, "", "Shizuku permission not granted")
        }
        try {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            val binder = IRemoteProcess.Stub.asInterface(newProcessBinder(data, reply, command))
            val output = readStream(binder.outputStream)
            val error = readStream(binder.errorStream)
            val code = binder.waitFor()
            ShellResult(code == 0, output, error)
        } catch (t: Throwable) {
            Log.w(TAG, "shell: ${t.message}")
            ShellResult(false, "", t.message ?: "unknown error")
        }
    }

    private fun newProcessBinder(data: Parcel, reply: Parcel, command: String): android.os.IBinder {
        try {
            data.writeInterfaceToken("moe.shizuku.server.IShizukuService")
            data.writeStringArray(arrayOf("sh", "-c", command))
            data.writeStringArray(null)
            data.writeString(null)
            Shizuku.transactRemote(data, reply, 0)
            reply.readException()
            return reply.readStrongBinder()
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private fun readStream(pfd: ParcelFileDescriptor?): String {
        if (pfd == null) return ""
        return InputStreamReader(ParcelFileDescriptor.AutoCloseInputStream(pfd)).use { reader ->
            BufferedReader(reader).readText()
        }
    }

    data class ShellResult(val ok: Boolean, val stdout: String, val stderr: String)
}
