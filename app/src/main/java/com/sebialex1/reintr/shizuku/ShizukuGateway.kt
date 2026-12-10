package com.sebialex1.reintr.shizuku

import android.content.pm.PackageManager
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

    /** Uses Shizuku's own newProcess implementation via reflection (private in API 13). */
    suspend fun shell(command: String): ShellResult = withContext(Dispatchers.IO) {
        if (!status().permissionGranted) {
            return@withContext ShellResult(false, "", "Shizuku permission not granted")
        }
        try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
            method.isAccessible = true
            val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
            val output = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val error = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            val code = process.waitFor()
            ShellResult(code == 0, output, error)
        } catch (t: Throwable) {
            Log.w(TAG, "shell: ${t.message}")
            ShellResult(false, "", t.message ?: "unknown error")
        }
    }

    data class ShellResult(val ok: Boolean, val stdout: String, val stderr: String)
}
