package com.sebialex1.reintr.ui.trace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sebialex1.reintr.ReIntrApp
import com.sebialex1.reintr.model.TraceKind
import com.sebialex1.reintr.shizuku.ShizukuGateway
import com.sebialex1.reintr.tracer.FridaTracer
import kotlinx.coroutines.launch

@Composable
fun TraceScreen(snackbar: SnackbarHostState) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as ReIntrApp
    val tracer = remember { FridaTracer(app) }
    val events by tracer.events.collectAsState()
    val status = remember { ShizukuGateway.status() }
    var target by remember { mutableStateOf("com.example.app") }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Runtime trace", style = MaterialTheme.typography.headlineMedium)

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Shizuku", style = MaterialTheme.typography.titleMedium)
                val state = when {
                    !status.available -> "Not detected — install Shizuku and start it"
                    !status.permissionGranted -> "Detected — permission not granted"
                    status.isRoot -> "Connected as root (uid 0)"
                    else -> "Connected as adb shell (uid ${status.uid})"
                }
                Text(state, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (status.available && !status.permissionGranted) {
                    Button(onClick = { ShizukuGateway.requestPermission() }) { Text("Grant permission") }
                }
            }
        }

        OutlinedTextField(
            value = target,
            onValueChange = { target = it },
            label = { Text("Target package") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch {
                    val result = tracer.probe(FridaTracer.Target(target, "Selected app"))
                    snackbar.showSnackbar(result.exceptionOrNull()?.message ?: "Probe complete")
                }
            }) { Text("Probe") }
            Button(onClick = { tracer.clear() }) { Text("Clear") }
        }

        if (events.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No events yet. Grant Shizuku access and probe a package.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(events, key = { it.id }) { event ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    event.kind.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (event.kind == TraceKind.ERROR) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary,
                                )
                                Text(event.scope, style = MaterialTheme.typography.labelMedium)
                            }
                            Text(event.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            event.detail?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
                            }
                        }
                    }
                }
            }
        }
    }
}
