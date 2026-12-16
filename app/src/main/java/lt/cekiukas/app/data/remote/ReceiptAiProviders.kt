package lt.cekiukas.app.data.remote

import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import lt.cekiukas.app.data.local.AiProvider
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.SocketTimeoutException

data class PreparedMediaPart(
    val base64Data: String,
    val mimeType: String
)

data class PreparedReceiptInput(
    val mediaParts: List<PreparedMediaPart>,
    val savedImagePath: String?,
    val totalSizeKb: Int
)

data class ReceiptPromptBundle(
    val systemPrompt: String,
    val userPrompt: String
)

sealed class RawAiResponse {
    data class Success(val text: String) : RawAiResponse()
    data class HttpError(val code: Int, val apiMessage: String) : RawAiResponse()
    data class NetworkError(val message: String, val isTimeout: Boolean = false) : RawAiResponse()
}

/**
 * Bendra sąsaja visiems 3 DI tiekėjams (Gemini, ChatGPT, Claude).
 * Palaiko kelis vaizdo blokus (padalintus ilgus čekius) ir natyvų PDF siuntimą.
 */
interface ReceiptAiProvider {
    val provider: AiProvider
    suspend fun analyze(
        prepared: PreparedReceiptInput,
        prompt: ReceiptPromptBundle,
        apiKey: String,
        onProgress: (String) -> Unit
    ): RawAiResponse
}

internal const val RETRY_PROGRESS_MSG = "Dar akimirką, tikslinami duomenys…"
internal const val RETRY_DELAY_MS = 1_500L
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

private fun executeJsonPost(
    client: OkHttpClient,
    json: Json,
    request: Request
): RawAiResponse {
    return try {
        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (response.isSuccessful) {
                RawAiResponse.Success(rawBody)
            } else {
                val msg = extractErrorMsg(json, rawBody) ?: rawBody.take(300)
                RawAiResponse.HttpError(response.code, msg)
            }
        }
    } catch (e: SocketTimeoutException) {
        RawAiResponse.NetworkError(e.localizedMessage ?: "užklausos laikas baigėsi", isTimeout = true)
    } catch (e: Exception) {
        val isTimeout = e.message?.contains("timeout", ignoreCase = true) == true
        RawAiResponse.NetworkError(e.localizedMessage ?: "patikrinkite interneto ryšį", isTimeout = isTimeout)
    }
}

private fun extractErrorMsg(json: Json, rawBody: String): String? {
    return runCatching {
        val root = json.parseToJsonElement(rawBody).jsonObject
        root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
            ?: root["message"]?.jsonPrimitive?.contentOrNull
    }.getOrNull()
}

private fun RawAiResponse.isRetryableLoadIssue(): Boolean = when (this) {
    is RawAiResponse.HttpError -> code == 503 || code == 429 || code == 529 || code == 502 || code == 504
    is RawAiResponse.NetworkError -> isTimeout
    is RawAiResponse.Success -> false
}

// =========================================================================
// 1. GEMINI (Google)
// =========================================================================

class GeminiAiProvider(
    private val client: OkHttpClient,
    private val json: Json
) : ReceiptAiProvider {

    override val provider: AiProvider = AiProvider.GEMINI

    override suspend fun analyze(
        prepared: PreparedReceiptInput,
        prompt: ReceiptPromptBundle,
        apiKey: String,
        onProgress: (String) -> Unit
    ): RawAiResponse {
        var usedModel = PRIMARY_MODEL
        var attempt = callModelWith400Guard(PRIMARY_MODEL, prepared, prompt, apiKey)

        // 503 / 429 / timeout -> palaukiame 1,5 s ir pakartojame kartą su pagrindiniu modeliu
        if (attempt.isRetryableLoadIssue()) {
            onProgress(RETRY_PROGRESS_MSG)
            delay(RETRY_DELAY_MS)
            attempt = callModelWith400Guard(PRIMARY_MODEL, prepared, prompt, apiKey)
        }

        // Jei vis dar perkrautas arba 404 -> pereiname prie atsarginio gemini-2.5-flash-lite
        if (attempt.isRetryableLoadIssue() || (attempt is RawAiResponse.HttpError && attempt.code == 404)) {
            onProgress(RETRY_PROGRESS_MSG)
            usedModel = FALLBACK_MODEL
            attempt = callModelWith400Guard(FALLBACK_MODEL, prepared, prompt, apiKey)
        }

        // Jei abu numatytieji modeliai grąžino 404 -> automatiškai randame aktyvų Flash modelį per ListModels
        if (attempt is RawAiResponse.HttpError && attempt.code == 404) {
            val discovered = discoverWorkingFlashModel(apiKey)
            if (discovered != null && discovered != PRIMARY_MODEL && discovered != FALLBACK_MODEL) {
                onProgress(RETRY_PROGRESS_MSG)
                usedModel = discovered
                attempt = callModelWith400Guard(discovered, prepared, prompt, apiKey)
            }
        }

        return when (attempt) {
            is RawAiResponse.Success -> {
                val text = extractGeminiText(attempt.text)
                if (text != null) RawAiResponse.Success(text)
                else RawAiResponse.HttpError(500, "Gemini ($usedModel) negrąžino čekio duomenų.")
            }
            is RawAiResponse.HttpError -> attempt.copy(
                apiMessage = "[Gemini · $usedModel] ${attempt.apiMessage}".trim()
            )
            else -> attempt
        }
    }

    private fun callModelWith400Guard(
        modelId: String,
        prepared: PreparedReceiptInput,
        prompt: ReceiptPromptBundle,
        apiKey: String
    ): RawAiResponse {
        var res = callModel(modelId, prepared, prompt, apiKey, includeThinkingZero = true, includeJsonMime = true)
        if (res is RawAiResponse.HttpError && res.code == 400) {
            res = callModel(modelId, prepared, prompt, apiKey, includeThinkingZero = false, includeJsonMime = true)
            if (res is RawAiResponse.HttpError && res.code == 400) {
                res = callModel(modelId, prepared, prompt, apiKey, includeThinkingZero = false, includeJsonMime = false)
            }
        }
        return res
    }

    private fun discoverWorkingFlashModel(apiKey: String): String? {
        return runCatching {
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models")
                .header("x-goog-api-key", apiKey)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val models = root["models"]?.jsonArray ?: return@runCatching null
                val candidates = models.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val rawName = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val id = rawName.removePrefix("models/").trim()
                    val methods = obj["supportedGenerationMethods"]?.jsonArray
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                        .orEmpty()
                    if ("generateContent" in methods && id.contains("flash", ignoreCase = true) && !id.contains("tts", ignoreCase = true)) {
                        id
                    } else {
                        null
                    }
                }
                candidates.firstOrNull { it == PRIMARY_MODEL }
                    ?: candidates.firstOrNull { it == FALLBACK_MODEL }
                    ?: candidates.firstOrNull { it.startsWith("gemini-2.5-flash") }
                    ?: candidates.firstOrNull { it.startsWith("gemini-2.0-flash") }
                    ?: candidates.firstOrNull()
            }
        }.getOrNull()
    }

    private fun callModel(
        modelId: String,
        prepared: PreparedReceiptInput,
        prompt: ReceiptPromptBundle,
        apiKey: String,
        includeThinkingZero: Boolean,
        includeJsonMime: Boolean
    ): RawAiResponse {
        val payload = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", prompt.systemPrompt) })
                })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", prompt.userPrompt) })
                        prepared.mediaParts.forEach { part ->
                            add(buildJsonObject {
                                put("inlineData", buildJsonObject {
                                    put("mimeType", part.mimeType)
                                    put("data", part.base64Data)
                                })
                            })
                        }
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.1)
                if (includeJsonMime) {
                    put("responseMimeType", "application/json")
                }
                if (includeThinkingZero) {
                    put("thinkingConfig", buildJsonObject {
                        put("thinkingBudget", 0)
                    })
                }
            })
        }

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return executeJsonPost(client, json, request)
    }

    private fun extractGeminiText(rawBody: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val candidates = root["candidates"]?.jsonArray ?: return null
            val first = candidates.firstOrNull()?.jsonObject ?: return null
            val parts = first["content"]?.jsonObject?.get("parts")?.jsonArray ?: return null
            val nonThought = parts.mapNotNull { elem ->
                val obj = elem.jsonObject
                if (obj["thought"]?.jsonPrimitive?.booleanOrNull == true) null
                else obj["text"]?.jsonPrimitive?.contentOrNull
            }
            if (nonThought.isNotEmpty()) nonThought.joinToString("\n")
            else parts.firstNotNullOfOrNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
        }.getOrNull()
    }

    companion object {
        private const val PRIMARY_MODEL = "gemini-2.5-flash"
        private const val FALLBACK_MODEL = "gemini-2.5-flash-lite"
    }
}

// =========================================================================
// 2. CHATGPT (OpenAI)
// =========================================================================

class ChatGptAiProvider(
    private val client: OkHttpClient,
    private val json: Json
) : ReceiptAiProvider {

    override val provider: AiProvider = AiProvider.CHATGPT

    override suspend fun analyze(
        prepared: PreparedReceiptInput,
        prompt: ReceiptPromptBundle,
        apiKey: String,
        onProgress: (String) -> Unit
    ): RawAiResponse {
        var attempt = callChatCompletions(prepared, prompt, apiKey)
        if (attempt.isRetryableLoadIssue()) {
            onProgress(RETRY_PROGRESS_MSG)
            delay(RETRY_DELAY_MS)
            attempt = callChatCompletions(prepared, prompt, apiKey)
        }

        return when (attempt) {
            is RawAiResponse.Success -> {
                val text = extractOpenAiText(attempt.text)
                if (text != null) RawAiResponse.Success(text)
                else RawAiResponse.HttpError(500, "ChatGPT negrąžino čekio duomenų.")
            }
            else -> attempt
        }
    }

    private fun callChatCompletions(
        prepared: PreparedReceiptInput,
        prompt: ReceiptPromptBundle,
        apiKey: String
    ): RawAiResponse {
        val payload = buildJsonObject {
            put("model", MODEL_ID)
            put("temperature", 0.1)
            put("response_format", buildJsonObject {
                put("type", "json_object")
            })
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", prompt.systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", prompt.userPrompt)
                        })
                        prepared.mediaParts.forEach { part ->
                            val dataUrl = "data:${part.mimeType};base64,${part.base64Data}"
                            add(buildJsonObject {
                                put("type", "image_url")
                                put("image_url", buildJsonObject {
                                    put("url", dataUrl)
                                    put("detail", "high")
                                })
                            })
                        }
                    })
                })
            })
        }

        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return executeJsonPost(client, json, request)
    }

    private fun extractOpenAiText(rawBody: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val choices = root["choices"]?.jsonArray ?: return null
            val first = choices.firstOrNull()?.jsonObject ?: return null
            first["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
        }.getOrNull()
    }

    companion object {
        private const val MODEL_ID = "gpt-4o-mini"
    }
}

// =========================================================================
// 3. CLAUDE (Anthropic) — natyvus PDF, keli vaizdo blokai, max_tokens=8192, Assistant Prefill
// =========================================================================

class ClaudeAiProvider(
    private val client: OkHttpClient,
    private val json: Json
) : ReceiptAiProvider {

    override val provider: AiProvider = AiProvider.CLAUDE

    override suspend fun analyze(
        prepared: PreparedReceiptInput,
        prompt: ReceiptPromptBundle,
        apiKey: String,
        onProgress: (String) -> Unit
    ): RawAiResponse {
        var usedPrefill = true
        var attempt = callMessages(PRIMARY_MODEL, prepared, prompt, apiKey, useAssistantPrefill = true)

        // Jei konkretus modelis nepriima assistant prefill (HTTP 400), iškart tyliai pakartojame be jo
        if (attempt is RawAiResponse.HttpError && attempt.code == 400 &&
            attempt.apiMessage.contains("prefill", ignoreCase = true)
        ) {
            usedPrefill = false
            attempt = callMessages(PRIMARY_MODEL, prepared, prompt, apiKey, useAssistantPrefill = false)
        }

        // Jei 404, 529 ar 503 -> tyliai pakartojame su atsarginiu modeliu (claude-sonnet-5-5)
        if (attempt is RawAiResponse.HttpError && (attempt.code == 404 || attempt.code == 529 || attempt.code == 503)) {
            onProgress(RETRY_PROGRESS_MSG)
            if (attempt.code != 404) delay(RETRY_DELAY_MS)
            attempt = callMessages(FALLBACK_MODEL, prepared, prompt, apiKey, useAssistantPrefill = usedPrefill)
            if (usedPrefill && attempt is RawAiResponse.HttpError && attempt.code == 400 &&
                attempt.apiMessage.contains("prefill", ignoreCase = true)
            ) {
                usedPrefill = false
                attempt = callMessages(FALLBACK_MODEL, prepared, prompt, apiKey, useAssistantPrefill = false)
            }
        } else if (attempt.isRetryableLoadIssue()) {
            onProgress(RETRY_PROGRESS_MSG)
            delay(RETRY_DELAY_MS)
            attempt = callMessages(PRIMARY_MODEL, prepared, prompt, apiKey, useAssistantPrefill = usedPrefill)
            if (attempt is RawAiResponse.HttpError && (attempt.code == 404 || attempt.code == 529 || attempt.code == 503)) {
                attempt = callMessages(FALLBACK_MODEL, prepared, prompt, apiKey, useAssistantPrefill = usedPrefill)
            }
        }

        return when (attempt) {
            is RawAiResponse.Success -> {
                val rawText = extractClaudeText(attempt.text)
                if (rawText != null) {
                    val trimmed = rawText.trimStart()
                    val fullJsonText = if (usedPrefill && !trimmed.startsWith("{")) "{$trimmed" else trimmed
                    RawAiResponse.Success(fullJsonText)
                } else {
                    RawAiResponse.HttpError(500, "Claude negrąžino čekio duomenų.")
                }
            }
            else -> attempt
        }
    }

    private fun callMessages(
        modelId: String,
        prepared: PreparedReceiptInput,
        prompt: ReceiptPromptBundle,
        apiKey: String,
        useAssistantPrefill: Boolean
    ): RawAiResponse {
        val payload = buildJsonObject {
            put("model", modelId)
            put("max_tokens", MAX_TOKENS)
            put("system", prompt.systemPrompt)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", buildJsonArray {
                        prepared.mediaParts.forEach { part ->
                            val mediaBlock: JsonObject = if (part.mimeType == "application/pdf") {
                                buildJsonObject {
                                    put("type", "document")
                                    put("source", buildJsonObject {
                                        put("type", "base64")
                                        put("media_type", "application/pdf")
                                        put("data", part.base64Data)
                                    })
                                }
                            } else {
                                buildJsonObject {
                                    put("type", "image")
                                    put("source", buildJsonObject {
                                        put("type", "base64")
                                        put("media_type", part.mimeType)
                                        put("data", part.base64Data)
                                    })
                                }
                            }
                            add(mediaBlock)
                        }
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", prompt.userPrompt)
                        })
                    })
                })
                if (useAssistantPrefill) {
                    add(buildJsonObject {
                        put("role", "assistant")
                        put("content", "{")
                    })
                }
            })
        }

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return executeJsonPost(client, json, request)
    }

    private fun extractClaudeText(rawBody: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val content = root["content"]?.jsonArray ?: return null
            content.mapNotNull { elem ->
                val obj = elem.jsonObject
                if (obj["type"]?.jsonPrimitive?.contentOrNull == "text") {
                    obj["text"]?.jsonPrimitive?.contentOrNull
                } else null
            }.joinToString("").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    companion object {
        private const val PRIMARY_MODEL = "claude-haiku-5-5"
        private const val FALLBACK_MODEL = "claude-sonnet-5-5"
        private const val MAX_TOKENS = 8192
    }
}
