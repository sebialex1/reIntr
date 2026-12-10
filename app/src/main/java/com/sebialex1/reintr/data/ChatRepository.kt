package com.sebialex1.reintr.data

import com.sebialex1.reintr.model.ChatMessage
import com.sebialex1.reintr.model.ChatRequest
import com.sebialex1.reintr.model.ChatResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class ChatRepository(private val settings: SettingsStore) {
    private val client = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun send(messages: List<ChatMessage>): Result<String> = withContext(Dispatchers.IO) {
        val key = settings.apiKey
        if (key.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Set the provider key in Settings first"))
        }

        val body = json.encodeToString(ChatRequest(model = settings.model, messages = messages))
        val request = Request.Builder()
            .url("${settings.providerBaseUrl.trimEnd('/')}/chat/completions")
            .header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("HTTP ${response.code}: ${payload.take(400)}")
                    )
                }
                val parsed = json.decodeFromString<ChatResponse>(payload)
                val text = parsed.choices.firstOrNull()?.message?.content.orEmpty()
                Result.success(text)
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
