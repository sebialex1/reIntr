package com.sebialex1.reintr.data

import android.content.Context
import android.content.pm.PackageManager
import com.sebialex1.reintr.model.BundleResult
import com.sebialex1.reintr.model.TraceEvent
import com.sebialex1.reintr.shizuku.ShizukuGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class PackageRepository(private val context: Context) {
    data class AppInfo(val packageName: String, val label: String, val versionName: String?)

    suspend fun installedApps(includeSystem: Boolean = false): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { includeSystem || (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { app ->
                val version = try {
                    pm.getPackageInfo(app.packageName, 0).versionName
                } catch (_: Exception) {
                    null
                }
                AppInfo(app.packageName, pm.getApplicationLabel(app).toString(), version)
            }
            .sortedBy { it.label.lowercase() }
    }

    suspend fun bundleForAnalysis(packageName: String, events: List<TraceEvent>): Result<BundleResult> =
        withContext(Dispatchers.IO) {
            if (!ShizukuGateway.status().permissionGranted) {
                return@withContext Result.failure(IllegalStateException("Shizuku permission required"))
            }

            val outDir = File(context.getExternalFilesDir(null), "bundles/$packageName").apply { mkdirs() }
            val apkResponse = ShizukuGateway.shell("pm path $packageName")
            if (!apkResponse.ok || apkResponse.stdout.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Could not locate APK for $packageName"))
            }

            val sourcePath = apkResponse.stdout.lineSequence().first().removePrefix("package:").trim()
            val apkCopy = File(outDir, "base.apk")
            val copy = ShizukuGateway.shell("cp \"$sourcePath\" \"${apkCopy.absolutePath}\"")
            if (!copy.ok) {
                return@withContext Result.failure(IllegalStateException("APK copy failed: ${copy.stderr}"))
            }

            val traceFile = File(outDir, "trace.jsonl")
            traceFile.writeText(events.joinToString("\n") { e ->
                "{\"t\":${e.timeMs},\"k\":\"${e.kind}\",\"s\":\"${escape(e.scope)}\",\"m\":\"${escape(e.summary)}\"}"
            })

            val bundle = File(outDir, "README.md")
            bundle.writeText(
                """
                # reIntr analysis bundle — $packageName

                - APK: `base.apk`
                - Trace: `trace.jsonl` (${events.size} events)
                - Created: ${System.currentTimeMillis()}

                This bundle is plain input for your own decompiler/agent workflow.
                reIntr does not modify or repackage third-party apps automatically.
                Only analyse apps you own or are authorised to inspect.
                """.trimIndent()
            )

            Result.success(BundleResult(sourcePath, traceFile.absolutePath, bundle.absolutePath, events.size))
        }

    private fun escape(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"")
}
