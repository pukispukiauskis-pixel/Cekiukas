package lt.cekiukas.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import lt.cekiukas.app.data.local.AiProvider
import lt.cekiukas.app.data.local.SecurePreferences
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

/**
 * Lengvas DI finansų asistento servisas, naudojantis TIK esamą vartotojo išsaugotą
 * Gemini API konfigūraciją (raktą ir v1beta Flash modelį su saugiu fallback).
 * Neliečia čekių OCR/skenavimo logikos.
 */
class GeminiFinanceAssistantService(
    private val securePreferences: SecurePreferences
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun askQuestion(
        question: String,
        financialContext: String,
        history: List<Pair<Boolean, String>> = emptyList()
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanedQuestion = question.trim()
        if (cleanedQuestion.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Įveskite arba pasakykite klausimą."))
        }

        val apiKey = securePreferences.getApiKey(AiProvider.GEMINI)
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Nenurodytas Gemini API raktas. Įveskite jį skiltyje „Nustatymai“ → „Dirbtinis intelektas“."
                )
            )
        }

        val systemPrompt = """
            Tu esi „Čekiukas“ programėlės asmeninis finansų asistentas.
            Atsakyk TIK taisyklinga lietuvių kalba, trumpai, aiškiai ir praktiškai (2–5 sakiniai arba trumpi punktai).
            Remkis TIK žemiau pateikta realia vartotojo mėnesio finansų suvestine – neišgalvok parduotuvių, čekių ar sumų.
            Jei vartotojas klausia apie parduotuvę ar prekę, kurios nėra duomenyse, aiškiai pasakyk, kad šį laikotarpį tokių įrašų nerasta.
            Sumas rašyk lietuvišku formatu (pvz., 42,50 €). Nenaudok sudėtingo Markdown žymėjimo (jokių lentelių ar # antraščių), kad tekstas būtų lengvai skaitomas ir balsu (TTS).

            VARTOTOJO FINANSŲ KONTEKSTAS:
            $financialContext
        """.trimIndent()

        var modelId = PRIMARY_MODEL
        var attempt = callGeminiWithGuards(modelId, systemPrompt, history, cleanedQuestion, apiKey)

        if (attempt.isRetryable()) {
            delay(1_200L)
            attempt = callGeminiWithGuards(modelId, systemPrompt, history, cleanedQuestion, apiKey)
        }

        if (attempt.isRetryable() || (attempt is RawAiResponse.HttpError && attempt.code == 404)) {
            val discovered = discoverWorkingFlashModel(apiKey)
            if (discovered != null && discovered != modelId) {
                modelId = discovered
                attempt = callGeminiWithGuards(modelId, systemPrompt, history, cleanedQuestion, apiKey)
            }
        }

        when (attempt) {
            is RawAiResponse.Success -> {
                val text = extractText(attempt.text)?.trim()
                if (!text.isNullOrBlank()) {
                    Result.success(text)
                } else {
                    Result.failure(IllegalStateException("Gemini negrąžino atsakymo. Bandykite dar kartą."))
                }
            }
            is RawAiResponse.HttpError -> {
                val msg = when (attempt.code) {
                    401, 403 -> "Neteisingas Gemini API raktas (HTTP ${attempt.code}). Patikrinkite nustatymuose."
                    429 -> "Pasiektas Gemini API užklausų limitas (HTTP 429). Bandykite po kelių sekundžių."
                    503, 529 -> "Gemini serveris laikinai užimtas (HTTP ${attempt.code}). Bandykite dar kartą."
                    else -> "Gemini klaida (HTTP ${attempt.code}): ${attempt.apiMessage.take(180)}"
                }
                Result.failure(IllegalStateException(msg))
            }
            is RawAiResponse.NetworkError -> {
                val msg = if (attempt.isTimeout) {
                    "Gemini serveris neatsakė per nustatytą laiką. Bandykite dar kartą."
                } else {
                    "Nėra interneto ryšio arba nepavyko pasiekti Gemini API."
                }
                Result.failure(IllegalStateException(msg))
            }
        }
    }

    private fun callGeminiWithGuards(
        modelId: String,
        systemPrompt: String,
        history: List<Pair<Boolean, String>>,
        question: String,
        apiKey: String
    ): RawAiResponse {
        var res = callGemini(modelId, systemPrompt, history, question, apiKey, includeThinkingZero = true)
        if (res is RawAiResponse.HttpError && res.code == 400) {
            res = callGemini(modelId, systemPrompt, history, question, apiKey, includeThinkingZero = false)
        }
        return res
    }

    private fun callGemini(
        modelId: String,
        systemPrompt: String,
        history: List<Pair<Boolean, String>>,
        question: String,
        apiKey: String,
        includeThinkingZero: Boolean
    ): RawAiResponse {
        val payload = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemPrompt) })
                })
            })
            put("contents", buildJsonArray {
                history.takeLast(6).forEach { (isUser, msgText) ->
                    add(buildJsonObject {
                        put("role", if (isUser) "user" else "model")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", msgText) })
                        })
                    })
                }
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", question) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.35)
                put("maxOutputTokens", 512)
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

        return try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    RawAiResponse.Success(rawBody)
                } else {
                    val errMsg = runCatching {
                        val root = json.parseToJsonElement(rawBody).jsonObject
                        root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                    }.getOrNull() ?: rawBody.take(240)
                    RawAiResponse.HttpError(response.code, errMsg)
                }
            }
        } catch (e: SocketTimeoutException) {
            RawAiResponse.NetworkError(e.localizedMessage ?: "timeout", isTimeout = true)
        } catch (e: Exception) {
            val isTimeout = e.message?.contains("timeout", ignoreCase = true) == true
            RawAiResponse.NetworkError(e.localizedMessage ?: "network error", isTimeout = isTimeout)
        }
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
                    ?: candidates.firstOrNull { it.startsWith("gemini-3.5-flash") }
                    ?: candidates.firstOrNull { it.startsWith("gemini-2.5-flash") }
                    ?: candidates.firstOrNull { it.contains("flash", ignoreCase = true) }
            }
        }.getOrNull()
    }

    private fun extractText(rawBody: String): String? {
        return runCatching {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val first = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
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

    private fun RawAiResponse.isRetryable(): Boolean = when (this) {
        is RawAiResponse.HttpError -> code == 503 || code == 429 || code == 529 || code == 502 || code == 504
        is RawAiResponse.NetworkError -> isTimeout
        is RawAiResponse.Success -> false
    }

    companion object {
        private const val PRIMARY_MODEL = "gemini-3.5-flash-lite"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
