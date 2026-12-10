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
            val outDir = File(context.getExternalFilesDir(null), "bundles/$packageName").apply { mkdirs() }
            val info = try {
                context.packageManager.getApplicationInfo(packageName, 0)
            } catch (t: Throwable) {
                return@withContext Result.failure(IllegalStateException("Package not found: ${t.message}"))
            }
            val paths = listOf(info.sourceDir) + (info.splitSourceDirs?.toList().orEmpty())
            val sourcePath = paths.firstOrNull().orEmpty()
            if (sourcePath.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Could not locate APK for $packageName"))
            }

            paths.forEachIndexed { index, path ->
                val name = if (index == 0) "base.apk" else "split-$index.apk"
                val dest = File(outDir, name)
                val direct = runCatching {
                    File(path).inputStream().use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                if (direct.isFailure) {
                    val copy = ShizukuGateway.shell("cp -f \"$path\" \"${dest.absolutePath}\"")
                    if (!copy.ok) {
                        return@withContext Result.failure(
                            IllegalStateException(
                                "APK copy failed for $name: ${direct.exceptionOrNull()?.message ?: copy.stderr.ifBlank { copy.stdout }}"
                            )
                        )
                    }
                }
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
        val key = ApkSigning.loadKey(context)
            ?: return@withContext Result.failure(
                IllegalStateException(
                    "Add reintr.jks and credentials.txt to ${ApkSigning.signingDir(context).absolutePath}"
                )
            )

        val apks = listOf(java.io.File(dir, "base.apk")) +
            generateSequence(1) { it + 1 }.map { java.io.File(dir, "split-$it.apk") }.takeWhile { it.exists() }.toList()

        return@withContext try {
            val signed = apks.map { source ->
                val patched = java.io.File(dir, "patched-${source.name}")
                ApkSigning.sign(source, patched, key)
                patched
            }

            if (signed.size == 1) {
                val result = ShizukuGateway.shell("pm install -r \"${signed.first().absolutePath}\"")
                if (!result.ok && !result.stdout.contains("Success", true)) {
                    throw IllegalStateException((result.stderr.ifBlank { result.stdout }).take(300))
                }
            } else {
                val total = signed.sumOf { it.length() }
                val create = ShizukuGateway.shell("pm install-create -r -S $total")
                val session = Regex("\\[(\\d+)]").find(create.stdout)?.groupValues?.get(1)
                    ?: throw IllegalStateException("Install session failed: ${create.stderr.ifBlank { create.stdout }}")
                signed.forEachIndexed { index, apk ->
                    val write = ShizukuGateway.shell("pm install-write $session $index \"${apk.absolutePath}\"")
                    if (!write.ok && !write.stdout.contains("Success", true)) {
                        throw IllegalStateException((write.stderr.ifBlank { write.stdout }).take(300))
                    }
                }
                val commit = ShizukuGateway.shell("pm install-commit $session")
                if (!commit.ok && !commit.stdout.contains("Success", true)) {
                    throw IllegalStateException((commit.stderr.ifBlank { commit.stdout }).take(300))
                }
            }
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun escape(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"")
}
