package com.sebialex1.reintr.data

import com.sebialex1.reintr.model.ChatMessage
import com.sebialex1.reintr.model.ChatRequest
import com.sebialex1.reintr.model.ChatResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class ChatRepository(private val settings: SettingsStore) {
    // Long-context models reason for a while before the first token, and we
    // are not streaming yet, so OkHttp's 10s default read timeout cuts them off.
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
        .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(5, java.util.concurrent.TimeUnit.MINUTES)
        .callTimeout(10, java.util.concurrent.TimeUnit.MINUTES)
        .build()
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /** Scans /v1/models and picks tinsel if present, else the 4M savant, else largest context. */
    suspend fun detectModel(): String? = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url("${settings.providerBaseUrl.trimEnd('/')}/models")
        if (settings.apiKey.isNotBlank()) builder.header("Authorization", "Bearer ${settings.apiKey}")
        try {
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val root = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
                val models = (root["data"] ?: return@withContext null).jsonArray.mapNotNull { it as? JsonObject }
                fun id(m: JsonObject) = m["id"]?.jsonPrimitive?.content.orEmpty()
                fun ctx(m: JsonObject) = m["context_window"]?.jsonPrimitive?.content?.toLongOrNull()
                    ?: m["context_length"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L

                val chosen = models.firstOrNull { id(it).contains("tinsel", true) }
                    ?: models.filter { id(it).contains("savant", true) }.maxByOrNull { ctx(it) }
                    ?: models.maxByOrNull { ctx(it) }

                chosen?.let { id(it).takeIf { s -> s.isNotBlank() } }?.also { settings.model = it }
            }
        } catch (_: Throwable) {
            null
        }
    }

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
                val message = parsed.choices.firstOrNull()?.message
                val text = message?.content?.takeIf { it.isNotBlank() } ?: message?.reasoning.orEmpty()
                if (text.isBlank()) {
                    Result.failure(IllegalStateException("Model returned an empty response"))
                } else {
                    Result.success(text)
                }
            }
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
