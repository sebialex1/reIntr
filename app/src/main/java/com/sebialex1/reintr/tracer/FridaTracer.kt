package com.sebialex1.reintr.tracer

import android.content.Context
import com.sebialex1.reintr.model.TraceEvent
import com.sebialex1.reintr.model.TraceKind
import com.sebialex1.reintr.shizuku.ShizukuGateway
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * MVP tracing engine.
 *
 * The full design is: start a Frida server as a Shizuku UserService, attach to
 * the target process, load a compact script that emits one JSON line per event,
 * and fold those lines into [TraceEvent]s. This scaffold implements the event
 * model and a safe "probe" that uses Shizuku shell only to inspect the target;
 * no hooking or code injection happens yet.
 */
class FridaTracer(private val context: Context) {
    private val _events = MutableStateFlow<List<TraceEvent>>(emptyList())
    val events: StateFlow<List<TraceEvent>> = _events.asStateFlow()

    private var sequence = 0L

    data class Target(val packageName: String, val label: String)

    suspend fun probe(target: Target): Result<Unit> {
        emit(TraceKind.HOOK, "probe", "Target selected: ${target.packageName}", target.label)
        val apkPath = try {
            context.packageManager.getApplicationInfo(target.packageName, 0).sourceDir
        } catch (t: Throwable) {
            null
        }
        if (!apkPath.isNullOrBlank()) {
            emit(TraceKind.FILE, "apk", "APK located", apkPath)
        } else {
            emit(TraceKind.ERROR, "apk", "APK not visible", "PackageManager returned no sourceDir for ${target.packageName}")
        }
        val shizuku = ShizukuGateway.status()
        emit(
            TraceKind.HOOK,
            "shizuku",
            if (shizuku.available) "Shizuku detected" else "Shizuku not detected",
            if (shizuku.permissionGranted) "Permission granted · uid ${shizuku.uid}" else "Optional: grant for shell actions",
        )
        emit(TraceKind.HOOK, "frida", "Engine ready (scaffold)", "Frida attach is implemented in the next phase")
        return Result.success(Unit)
    }

    fun clear() {
        sequence = 0
        _events.value = emptyList()
    }

    fun export(dir: File): File {
        val file = File(dir, "trace-${System.currentTimeMillis()}.jsonl")
        file.writeText(_events.value.joinToString("\n") { event ->
            "{\"t\":${event.timeMs},\"k\":\"${event.kind}\",\"s\":\"${escape(event.scope)}\",\"m\":\"${escape(event.summary)}\"}"
        })
        return file
    }

    private fun emit(kind: TraceKind, scope: String, summary: String, detail: String? = null) {
        sequence += 1
        _events.value = _events.value + TraceEvent(
            id = sequence,
            timeMs = System.currentTimeMillis(),
            kind = kind,
            scope = scope,
            summary = summary,
            detail = detail,
        )
    }

    private fun escape(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"")
}
