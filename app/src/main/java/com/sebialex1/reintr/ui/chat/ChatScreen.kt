package com.sebialex1.reintr.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.sebialex1.reintr.data.ChatRepository
import com.sebialex1.reintr.data.PackageRepository
import com.sebialex1.reintr.model.BundleResult
import com.sebialex1.reintr.model.ChatMessage
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(bundle: BundleResult?, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val app = context.applicationContext as ReIntrApp
    val repo = remember { ChatRepository(app.settings) }
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var activeModel by remember { mutableStateOf(app.settings.model) }
    var keyDraft by remember { mutableStateOf(app.settings.apiKey) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        repo.detectModel()?.let { activeModel = it }
    }

    LaunchedEffect(bundle?.bundlePath) {
        bundle?.let {
            messages.add(
                ChatMessage(
                    "user",
                    "Bundle: ${it.bundlePath}. ${it.eventCount} trace events. Explain the app and propose exact modifications.",
                )
            )
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Analysis chat", style = MaterialTheme.typography.headlineMedium)
            Text(activeModel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }

        if (!app.settings.hasApiKey()) {
            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                label = { Text("Provider key") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    androidx.compose.material3.TextButton(onClick = {
                        app.settings.apiKey = keyDraft
                        scope.launch { repo.detectModel()?.let { activeModel = it } }
                    }) { Text("Use") }
                },
            )
        }

        LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages) { message ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (message.role == "user")
                            MaterialTheme.colorScheme.surfaceVariant
                        else MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            label = { Text("Ask about the trace or target app") },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 4,
            enabled = !busy,
        )

        Button(
            onClick = {
                val text = draft.trim()
                if (text.isBlank()) return@Button
                messages.add(ChatMessage("user", text))
                draft = ""
                busy = true
                scope.launch {
                    val result = repo.send(messages.toList())
                    result.onSuccess { messages.add(ChatMessage("assistant", it)) }
                        .onFailure { snackbar.showSnackbar(it.message ?: "Request failed") }
                    busy = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy && app.settings.hasApiKey(),
        ) { Text(if (busy) "Thinking…" else "Send") }

        if (bundle != null) {
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        PackageRepository(context).reinstallSigned(bundle)
                            .onSuccess { snackbar.showSnackbar("Reinstalled with same key") }
                            .onFailure { snackbar.showSnackbar(it.message ?: "Reinstall failed") }
                        busy = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
            ) { Text("Reinstall signed bundle") }
        }
    }
}
