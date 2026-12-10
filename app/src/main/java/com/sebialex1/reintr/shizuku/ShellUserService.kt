package com.sebialex1.reintr.shizuku

import com.sebialex1.reintr.IShellService
import org.json.JSONObject

/**
 * Runs in a Shizuku-managed process with shell (ADB) or root identity.
 * The app talks to it through IShellService instead of spawning processes
 * from the app process, which is the supported Shizuku path.
 */
class ShellUserService : IShellService.Stub() {
    override fun exec(command: String): String = try {
        val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
        val out = process.inputStream.bufferedReader().use { it.readText() }
        val err = process.errorStream.bufferedReader().use { it.readText() }
        val code = process.waitFor()
        JSONObject().put("code", code).put("out", out).put("err", err).toString()
    } catch (t: Throwable) {
        JSONObject().put("code", -1).put("out", "").put("err", t.message ?: "exec failed").toString()
    }
}
