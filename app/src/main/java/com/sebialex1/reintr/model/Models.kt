package com.sebialex1.reintr.model

import kotlinx.serialization.Serializable

@Serializable
data class ChatMessage(val role: String, val content: String)

@Serializable
data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val stream: Boolean = false,
)

@Serializable
data class ApiMessage(
    val role: String = "assistant",
    val content: String? = null,
    val reasoning: String? = null,
)

@Serializable
data class ChatResponse(val choices: List<ChatChoice> = emptyList())

@Serializable
data class ChatChoice(val message: ApiMessage = ApiMessage())

@Serializable
data class GitHubRelease(
    val tag_name: String,
    val name: String? = null,
    val html_url: String,
    val published_at: String? = null,
    val assets: List<ReleaseAsset> = emptyList(),
    val body: String? = null,
)

@Serializable
data class ReleaseAsset(val name: String, val browser_download_url: String, val size: Long = 0)

enum class TraceKind { HOOK, CALL, LOG, NETWORK, FILE, NATIVE, ERROR }

data class TraceEvent(
    val id: Long,
    val timeMs: Long,
    val kind: TraceKind,
    val scope: String,
    val summary: String,
    val detail: String? = null,
)

data class BundleResult(
    val apkPath: String,
    val tracePath: String,
    val bundlePath: String,
    val eventCount: Int,
)
