package com.sebialex1.reintr.data

import android.content.Context
import com.sebialex1.reintr.model.GitHubRelease
import com.sebialex1.reintr.shizuku.ShizukuGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

class UpdateRepository(private val buildVersion: String) {
    private val client = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latest(): Result<GitHubRelease> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/sebialex1/reIntr/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "reIntr/$buildVersion")
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("GitHub returned ${response.code}"))
                }
                Result.success(json.decodeFromString<GitHubRelease>(response.body!!.string()))
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun downloadAndInstall(context: Context, release: GitHubRelease): Result<Unit> = withContext(Dispatchers.IO) {
        val asset = release.assets.firstOrNull { it.name.endsWith(".apk") }
            ?: return@withContext Result.failure(IllegalStateException("No APK asset in release"))
        return@withContext try {
            val file = java.io.File(context.getExternalFilesDir(null), "update.apk")
            client.newCall(Request.Builder().url(asset.browser_download_url).build()).execute().use { response ->
                if (!response.isSuccessful) throw IllegalStateException("Download failed: ${response.code}")
                response.body!!.byteStream().use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
            }
            val install = ShizukuGateway.shell("chmod 644 \"${file.absolutePath}\" && pm install -r \"${file.absolutePath}\"")
            if (!install.ok && !install.stdout.contains("Success", true)) {
                throw IllegalStateException(install.stderr.ifBlank { install.stdout }.take(300))
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun isNewer(release: GitHubRelease): Boolean {
        val latest = release.tag_name.trimStart('v').substringBefore('-')
        val current = buildVersion.substringBefore('-')
        val a = latest.split('.').mapNotNull { it.toIntOrNull() }
        val b = current.split('.').mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(a.size, b.size)) {
            val av = a.getOrNull(i) ?: 0
            val bv = b.getOrNull(i) ?: 0
            if (av != bv) return av > bv
        }
        return false
    }
}
