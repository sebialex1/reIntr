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

    /**
     * Runs a command with Shizuku's identity via the deprecated but widely used
     * newProcess path. For long-lived work (a real Frida server), migrate to a
     * Shizuku UserService — see README "Tracing roadmap".
     */
    suspend fun shell(command: String): ShellResult = withContext(Dispatchers.IO) {
        if (!status().permissionGranted) {
            return@withContext ShellResult(false, "", "Shizuku permission not granted")
        }
        try {
            val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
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
