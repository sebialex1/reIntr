package com.sebialex1.reintr.ui.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sebialex1.reintr.BuildConfig
import com.sebialex1.reintr.data.PackageRepository
import com.sebialex1.reintr.data.UpdateRepository
import com.sebialex1.reintr.model.BundleResult
import com.sebialex1.reintr.model.GitHubRelease
import com.sebialex1.reintr.shizuku.ShizukuGateway
import com.sebialex1.reintr.tracer.FridaTracer
import kotlinx.coroutines.launch

private data class UpdateState(
    val label: String,
    val release: GitHubRelease? = null,
    val busy: Boolean = false,
    val done: Boolean = false,
)

@Composable
fun AppsScreen(tracer: FridaTracer, snackbar: SnackbarHostState, onBundle: (BundleResult) -> Unit) {
    val context = LocalContext.current
    val repo = remember { PackageRepository(context) }
    val updater = remember { UpdateRepository(BuildConfig.VERSION_NAME) }
    val apps = remember { mutableStateListOf<PackageRepository.AppInfo>() }
    var filter by remember { mutableStateOf("") }
    var busyPackage by remember { mutableStateOf<String?>(null) }
    var update by remember { mutableStateOf(UpdateState("Checking…", busy = true)) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        apps.addAll(repo.installedApps())
        updater.latest()
            .onSuccess { release ->
                update = if (updater.isNewer(release)) {
                    UpdateState("Install update", release)
                } else {
                    UpdateState("Latest", done = true)
                }
            }
            .onFailure { update = UpdateState("Update check failed") }
    }

    val shown = apps.filter { it.label.contains(filter, true) || it.packageName.contains(filter, true) }
    val shizuku = ShizukuGateway.status()

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("reIntr", style = MaterialTheme.typography.displaySmall)
                Text("runtime analysis", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            AssistChip(
                onClick = {
                    val release = update.release ?: return@AssistChip
                    if (update.busy) return@AssistChip
                    update = update.copy(label = "Installing…", busy = true)
                    scope.launch {
                        updater.downloadAndInstall(context, release)
                            .onSuccess { silent ->
                                update = UpdateState(if (silent) "Installed" else "Confirm install", done = true)
                                if (!silent) snackbar.showSnackbar("System installer opened")
                            }
                            .onFailure {
                                update = UpdateState("Install failed", release = release)
                                snackbar.showSnackbar(it.message ?: "Install failed")
                            }
                    }
                },
                enabled = !update.busy && (update.release != null),
                label = { Text(update.label) },
                leadingIcon = {
                    when {
                        update.busy -> CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        update.done -> Icon(Icons.Default.CheckCircle, null, Modifier.size(16.dp))
                        else -> Icon(Icons.Default.Download, null, Modifier.size(16.dp))
                    }
                },
                colors = AssistChipDefaults.assistChipColors(
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    leadingIconContentColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }

        val shizukuLabel = when {
            !shizuku.available -> "Shizuku not detected"
            !shizuku.permissionGranted -> "Tap to grant Shizuku"
            shizuku.isRoot -> "Shizuku · root"
            else -> "Shizuku · adb"
        }
        AssistChip(
            onClick = { ShizukuGateway.requestPermission() },
            enabled = shizuku.available && !shizuku.permissionGranted,
            label = { Text(shizukuLabel) },
            leadingIcon = {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(
                    if (shizuku.permissionGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ))
            },
            colors = AssistChipDefaults.assistChipColors(
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                leadingIconContentColor = MaterialTheme.colorScheme.primary,
            ),
        )

        OutlinedTextField(filter, { filter = it }, label = { Text("Filter installed apps") }, singleLine = true, modifier = Modifier.fillMaxWidth())

        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(shown, key = { it.packageName }) { info ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(info.icon.asImageBitmap(), null, Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.weight(1f)) {
                            Text(info.label, style = MaterialTheme.typography.titleMedium)
                            Text(info.versionName ?: info.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        IconButton(onClick = {
                            busyPackage = info.packageName
                            scope.launch {
                                tracer.clear()
                                val probed = tracer.probe(FridaTracer.Target(info.packageName, info.label))
                                if (probed.isSuccess) {
                                    repo.bundleForAnalysis(info.packageName, tracer.events.value)
                                        .onSuccess(onBundle)
                                        .onFailure { snackbar.showSnackbar(it.message ?: "Bundle failed") }
                                } else {
                                    snackbar.showSnackbar(probed.exceptionOrNull()?.message ?: "Probe failed")
                                }
                                busyPackage = null
                            }
                        }, enabled = busyPackage == null) {
                            if (busyPackage == info.packageName) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Bolt, "Scan ${info.label}")
                            }
                        }
                    }
                }
            }
        }
    }
}
