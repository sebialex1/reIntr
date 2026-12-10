package com.sebialex1.reintr.ui.apps

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sebialex1.reintr.ReIntrApp
import com.sebialex1.reintr.data.PackageRepository
import com.sebialex1.reintr.model.BundleResult
import com.sebialex1.reintr.tracer.FridaTracer
import kotlinx.coroutines.launch

@Composable
fun AppsScreen(tracer: FridaTracer, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val app = context.applicationContext as ReIntrApp
    val repo = remember { PackageRepository(context) }
    val apps = remember { mutableStateListOf<PackageRepository.AppInfo>() }
    var filter by remember { mutableStateOf("") }
    var bundle by remember { mutableStateOf<BundleResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        apps.addAll(repo.installedApps())
    }

    val shown = apps.filter {
        it.label.contains(filter, true) || it.packageName.contains(filter, true)
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Installed apps", style = MaterialTheme.typography.headlineMedium)
            Text("${apps.size} found", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        OutlinedTextField(filter, { filter = it }, label = { Text("Filter apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        bundle?.let { b ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Bundle ready", style = MaterialTheme.typography.titleMedium)
                    Text("${b.eventCount} events → ${b.bundlePath}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(shown, key = { it.packageName }) { info ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(info.label, style = MaterialTheme.typography.titleMedium)
                        Text(info.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            onClick = {
                                busy = true
                                scope.launch {
                                    tracer.clear()
                                    val probed = tracer.probe(FridaTracer.Target(info.packageName, info.label))
                                    if (probed.isSuccess) {
                                        repo.bundleForAnalysis(info.packageName, tracer.events.value)
                                            .onSuccess { bundle = it }
                                            .onFailure { snackbar.showSnackbar(it.message ?: "Bundle failed") }
                                    } else {
                                        snackbar.showSnackbar(probed.exceptionOrNull()?.message ?: "Probe failed")
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                        ) { Text(if (busy) "Scanning…" else "Auto scan + bundle") }
                    }
                }
            }
        }
    }
}
