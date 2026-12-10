package com.sebialex1.reintr.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import com.sebialex1.reintr.model.BundleResult
import com.sebialex1.reintr.model.TraceEvent
import com.sebialex1.reintr.shizuku.ShizukuGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class PackageRepository(private val context: Context) {
    data class AppInfo(
        val packageName: String,
        val label: String,
        val versionName: String?,
        val icon: Bitmap,
    )

    suspend fun installedApps(includeSystem: Boolean = false): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { includeSystem || (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
            .map { info ->
                val version = try {
                    pm.getPackageInfo(info.packageName, 0).versionName
                } catch (_: Exception) {
                    null
                }
                AppInfo(info.packageName, pm.getApplicationLabel(info).toString(), version, iconOf(pm, info.packageName))
            }
            .sortedBy { it.label.lowercase() }
    }

    private fun iconOf(pm: PackageManager, packageName: String): Bitmap {
        val drawable = pm.getApplicationIcon(packageName)
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val size = drawable.intrinsicWidth.coerceAtLeast(48).coerceAtMost(192)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bitmap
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

                Plain input for your decompiler/agent. Analyse only apps you are authorised to inspect.
                """.trimIndent()
            )

            Result.success(BundleResult(sourcePath, traceFile.absolutePath, bundle.absolutePath, events.size))
        }

    suspend fun reinstallSigned(bundle: BundleResult): Result<Unit> = withContext(Dispatchers.IO) {
        val dir = java.io.File(bundle.bundlePath).parentFile ?: return@withContext Result.failure(
            IllegalStateException("Bundle directory missing")
        )
        val source = java.io.File(dir, "base.apk")
        val patched = java.io.File(dir, "patched.apk")
        val ks = "/sdcard/reIntr/signing/reintr.jks"
        val pass = "/sdcard/reIntr/signing/reintr.pass"
        val chain = listOf(
            "cp \"${source.absolutePath}\" \"${patched.absolutePath}\"",
            "chmod 644 \"${patched.absolutePath}\"",
            "apksigner sign --ks \"$ks\" --ks-key-alias reintr --ks-pass file:\"$pass\" --key-pass file:\"$pass\" \"${patched.absolutePath}\"",
            "pm install -r \"${patched.absolutePath}\"",
        )
        return@withContext try {
            for (command in chain) {
                val result = ShizukuGateway.shell(command)
                if (!result.ok && !result.stdout.contains("Success", true)) {
                    return@withContext Result.failure(
                        IllegalStateException((result.stderr.ifBlank { result.stdout }).take(300))
                    )
                }
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun escape(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"")
}
