package com.sebialex1.reintr.ui.settings

import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sebialex1.reintr.BuildConfig
import com.sebialex1.reintr.ReIntrApp
import com.sebialex1.reintr.data.UpdateRepository
import com.sebialex1.reintr.shizuku.ShizukuGateway
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val app = context.applicationContext as ReIntrApp
    val settings = app.settings
    val scope = rememberCoroutineScope()

    var baseUrl by remember { mutableStateOf(settings.providerBaseUrl) }
    var model by remember { mutableStateOf(settings.model) }
    var apiKey by remember { mutableStateOf(settings.apiKey) }
    var keyPath by remember { mutableStateOf(settings.keystorePath) }
    var alias by remember { mutableStateOf(settings.keyAlias) }
    var storePass by remember { mutableStateOf(settings.storePassword) }
    var keyPass by remember { mutableStateOf(settings.keyPassword) }
    var updateText by remember { mutableStateOf("Build ${BuildConfig.VERSION_NAME}") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        Text("Provider", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(baseUrl, { baseUrl = it }, label = { Text("Base URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(model, { model = it }, label = { Text("Model") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(apiKey, { apiKey = it }, label = { Text("API key (stored encrypted, never committed)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

        Text("Signing", style = MaterialTheme.typography.titleMedium)
        Text(
            "Keystore stays outside the app (e.g. /sdcard/reIntr/signing/reintr.jks). CI uses the same key from GitHub Secrets.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(keyPath, { keyPath = it }, label = { Text("Keystore path") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(alias, { alias = it }, label = { Text("Key alias") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(storePass, { storePass = it }, label = { Text("Store password") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(keyPass, { keyPass = it }, label = { Text("Key password") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

        Button(onClick = {
            settings.providerBaseUrl = baseUrl
            settings.model = model
            settings.apiKey = apiKey
            settings.keystorePath = keyPath
            settings.keyAlias = alias
            settings.storePassword = storePass
            settings.keyPassword = keyPass
            scope.launch { snackbar.showSnackbar("Saved locally") }
        }, modifier = Modifier.fillMaxWidth()) { Text("Save") }

        Text("Diagnostics", style = MaterialTheme.typography.titleMedium)
        val granted = context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED
        Text("Notifications: ${if (granted) "granted" else "not granted"}")
        Button(onClick = { ShizukuGateway.requestPermission() }, modifier = Modifier.fillMaxWidth()) {
            Text("Request Shizuku permission")
        }
        Button(onClick = {
            scope.launch {
                val repo = UpdateRepository(BuildConfig.VERSION_NAME)
                val result = repo.latest()
                updateText = result.fold(
                    onSuccess = {
                        if (repo.isNewer(it)) "Update available: ${it.tag_name} — ${it.html_url}"
                        else "You are on the latest release (${it.tag_name})"
                    },
                    onFailure = { "Update check failed: ${it.message}" },
                )
                snackbar.showSnackbar(updateText)
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Check for updates") }
        Text(updateText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
