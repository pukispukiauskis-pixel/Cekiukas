package lt.cekiukas.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import lt.cekiukas.app.data.local.CategoryNode
import lt.cekiukas.app.data.local.GeminiModelOption
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.data.model.CategoryCatalog
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

sealed class GeminiReceiptResult {
    data class Success(val draft: ReceiptDraft) : GeminiReceiptResult()
    data class Error(val message: String, val isMissingApiKey: Boolean = false) : GeminiReceiptResult()
}

sealed class GeminiModelsResult {
    data class Success(val models: List<GeminiModelOption>) : GeminiModelsResult()
    data class Error(val message: String) : GeminiModelsResult()
}

class GeminiReceiptService(
    private val context: Context,
    private val securePreferences: SecurePreferences,
    private val receiptsImageDir: File,
    private val categoriesProvider: suspend () -> List<CategoryNode> = { emptyList() }
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    /**
     * Queries Google Gemini API ListModels (GET /v1beta/models), filters active Flash models
     * supporting generateContent, strips any "models/" prefix, and sorts newest stable Flash first.
     */
    suspend fun fetchAvailableFlashModels(overrideApiKey: String? = null): GeminiModelsResult =
        withContext(Dispatchers.IO) {
            val apiKey = (overrideApiKey ?: securePreferences.getApiKey()).trim()
            if (apiKey.isBlank()) {
                return@withContext GeminiModelsResult.Error(
                    "Nenurodytas „Gemini API“ raktas."
                )
            }

            val url = "$BASE_V1BETA_URL/models?pageSize=100"
            val request = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey)
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val apiErr = extractApiErrorMessage(rawBody) ?: rawBody.take(250).ifBlank { "Nežinoma klaida" }
                        return@withContext GeminiModelsResult.Error(
                            "Nepavyko gauti modelių sąrašo (HTTP ${response.code}).\n" +
                                "Klaida: $apiErr"
                        )
                    }

                    val root = json.parseToJsonElement(rawBody).jsonObject
                    val modelsArray = root["models"]?.jsonArray ?: return@withContext GeminiModelsResult.Error(
                        "API grąžino tuščią modelių sąrašą."
                    )

                    val excludedKeywords = listOf(
                        "tts", "audio", "live", "embedding", "imagen", "veo", "aqa", "robotics", "computer-use"
                    )

                    val flashModels = modelsArray.mapNotNull { element ->
                        val obj = element.jsonObject
                        val rawName = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val cleanId = SecurePreferences.normalizeModelId(rawName)
                        if (cleanId.isBlank()) return@mapNotNull null

                        val methods = obj["supportedGenerationMethods"]?.jsonArray
                            ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                            .orEmpty()
                        val supportsGenerate = methods.any { it.equals("generateContent", ignoreCase = true) }
                        if (!supportsGenerate) return@mapNotNull null

                        val lowerId = cleanId.lowercase()
                        if (!lowerId.contains("flash")) return@mapNotNull null
                        if (excludedKeywords.any { lowerId.contains(it) }) return@mapNotNull null

                        val displayName = obj["displayName"]?.jsonPrimitive?.contentOrNull
                            ?.trim()
                            ?.ifBlank { cleanId }
                            ?: cleanId

                        GeminiModelOption(
                            id = cleanId,
                            displayName = displayName,
                            isDynamic = true
                        )
                    }.distinctBy { it.id }
                        .sortedWith(flashModelComparator)

                    if (flashModels.isEmpty()) {
                        return@withContext GeminiModelsResult.Error(
                            "Nerasta aktyvių „Flash“ modelių, palaikančių generateContent."
                        )
                    }

                    GeminiModelsResult.Success(flashModels)
                }
            } catch (e: Exception) {
                GeminiModelsResult.Error(
                    "Nepavyko prisijungti prie Google API: ${e.localizedMessage ?: "patikrinkite interneto ryšį"}"
                )
            }
        }

    suspend fun analyzeReceiptImage(imageUri: Uri): GeminiReceiptResult = withContext(Dispatchers.IO) {
        val apiKey = securePreferences.getApiKey()
        if (apiKey.isBlank()) {
            return@withContext GeminiReceiptResult.Error(
                message = "Nenurodytas „Gemini API“ raktas. Eikite į „Nustatymai“ ir įklijuokite savo API raktą.",
                isMissingApiKey = true
            )
        }

        val prepared = try {
            prepareInput(imageUri)
        } catch (e: Exception) {
            return@withContext GeminiReceiptResult.Error(
                message = "Nepavyko nuskaityti nuotraukos: ${e.localizedMessage ?: "nežinoma klaida"}"
            )
        }

        var modelId = SecurePreferences.normalizeModelId(securePreferences.getModel())
            .ifBlank { SecurePreferences.DEFAULT_MODEL }

        val liveCategoryTree = runCatching { categoriesProvider() }.getOrDefault(emptyList())
        val requestPayload = buildRequestJson(prepared.base64Data, prepared.mimeType, liveCategoryTree)
        val firstAttempt = executeGenerateContent(apiKey, modelId, requestPayload)

        // If 404 Model Not Found, dynamically query ListModels, pick newest active Flash model, and retry once!
        val finalAttempt = if (firstAttempt is RawApiAttempt.HttpError && firstAttempt.code == 404) {
            val dynamicModels = fetchAvailableFlashModels(apiKey)
            val fallbackModel = (dynamicModels as? GeminiModelsResult.Success)
                ?.models
                ?.firstOrNull { it.id != modelId }
                ?: (dynamicModels as? GeminiModelsResult.Success)?.models?.firstOrNull()

            if (fallbackModel != null && fallbackModel.id != modelId) {
                modelId = fallbackModel.id
                securePreferences.saveModel(modelId)
                executeGenerateContent(apiKey, modelId, requestPayload)
            } else {
                firstAttempt
            }
        } else {
            firstAttempt
        }

        when (finalAttempt) {
            is RawApiAttempt.NetworkError -> {
                GeminiReceiptResult.Error(
                    message = "Nepavyko susisiekti su „Gemini API“.\n" +
                        "Modelis: $modelId\n" +
                        "Klaida: ${finalAttempt.message}"
                )
            }

            is RawApiAttempt.HttpError -> {
                val hint = when (finalAttempt.code) {
                    400 -> "Patikrinkite užklausą arba API raktą."
                    401, 403 -> "Neteisingas arba neaktyvus „Gemini API“ raktas."
                    404 -> "Modelis nerastas – atidarykite „Nustatymai“ ir atnaujinkite modelių sąrašą."
                    429 -> "Viršytas užklausų limitas. Pabandykite po kelių akimirkų."
                    else -> "API serverio klaida."
                }
                val details = finalAttempt.apiMessage.ifBlank { "Nėra papildomo klaidos aprašymo" }
                GeminiReceiptResult.Error(
                    message = "HTTP ${finalAttempt.code} • $hint\n" +
                        "Modelis: $modelId\n" +
                        "Klaidos tekstas: $details"
                )
            }

            is RawApiAttempt.Success -> {
                val textPayload = extractCandidateText(finalAttempt.body)
                    ?: return@withContext GeminiReceiptResult.Error(
                        "DI negrąžino čekio duomenų (Modelis: $modelId). Pabandykite nufotografuoti ryškesnę nuotrauką."
                    )

                try {
                    val cleanedJson = stripMarkdownFences(textPayload)
                    val parsed = json.decodeFromString<ParsedReceiptResponse>(cleanedJson)
                    GeminiReceiptResult.Success(buildDraftFromParsed(parsed, prepared.savedImagePath))
                } catch (e: Exception) {
                    GeminiReceiptResult.Error(
                        "Nepavyko apdoroti DI JSON atsakymo.\n" +
                            "Modelis: $modelId\n" +
                            "Klaida: ${e.localizedMessage ?: "neteisingas JSON formatas"}"
                    )
                }
            }
        }
    }

    private sealed class RawApiAttempt {
        data class Success(val body: String) : RawApiAttempt()
        data class HttpError(val code: Int, val apiMessage: String) : RawApiAttempt()
        data class NetworkError(val message: String) : RawApiAttempt()
    }

    private fun executeGenerateContent(
        apiKey: String,
        cleanModelId: String,
        requestPayload: JsonObject
    ): RawApiAttempt {
        val safeModel = SecurePreferences.normalizeModelId(cleanModelId)
        val url = "$BASE_V1BETA_URL/models/$safeModel:generateContent"
        val requestBody = requestPayload.toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .post(requestBody)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    RawApiAttempt.Success(rawBody)
                } else {
                    val apiMsg = extractApiErrorMessage(rawBody) ?: rawBody.take(300)
                    RawApiAttempt.HttpError(response.code, apiMsg)
                }
            }
        } catch (e: Exception) {
            RawApiAttempt.NetworkError(e.localizedMessage ?: "patikrinkite interneto ryšį")
        }
    }

    private fun buildDraftFromParsed(
        parsed: ParsedReceiptResponse,
        savedImagePath: String?
    ): ReceiptDraft {
        val normalizedDate = normalizeDate(parsed.date)
        val receiptPrimaryCategory = CategoryCatalog.normalizeCategory(parsed.category)
        val storeName = parsed.storeName.trim().ifBlank { "Nežinoma parduotuvė" }

        val rawItems = parsed.items.map { item ->
            val normalizedCategory = CategoryCatalog.normalizeCategory(item.category)
            val normalizedSubcategory = item.subcategory.trim().ifBlank {
                CategoryCatalog.defaultSubcategoryFor(normalizedCategory)
            }
            val qty = if (item.quantity > 0.0) item.quantity else 1.0
            val linePrice = when {
                item.price > 0.0 -> item.price
                item.unitPrice > 0.0 -> item.unitPrice * qty
                else -> 0.0
            }
            ReceiptItemDraft(
                name = item.name.trim().ifBlank { "Prekė" },
                price = round2(linePrice.coerceAtLeast(0.0)),
                quantity = qty,
                category = normalizedCategory,
                subcategory = normalizedSubcategory
            )
        }

        val computedSum = round2(rawItems.sumOf { it.price })
        val total = if (parsed.totalAmount > 0.0) round2(parsed.totalAmount) else computedSum

        val finalItems = if (rawItems.isEmpty() && total > 0.0) {
            listOf(
                ReceiptItemDraft(
                    name = storeName,
                    price = total,
                    quantity = 1.0,
                    category = receiptPrimaryCategory,
                    subcategory = CategoryCatalog.defaultSubcategoryFor(receiptPrimaryCategory)
                )
            )
        } else {
            rawItems
        }

        val resolvedPrimaryCategory = if (parsed.category.isNotBlank()) {
            receiptPrimaryCategory
        } else {
            finalItems
                .groupBy { it.category }
                .maxByOrNull { (_, group) -> group.sumOf { it.price } }
                ?.key
                ?: CategoryCatalog.KITA
        }

        return ReceiptDraft(
            storeName = storeName,
            dateIso = normalizedDate,
            totalAmount = total,
            discountSaved = round2(parsed.discountSaved.coerceAtLeast(0.0)),
            loyaltyUsed = round2(parsed.loyaltyUsed.coerceAtLeast(0.0)),
            loyaltyEarned = round2(parsed.loyaltyEarned.coerceAtLeast(0.0)),
            primaryCategory = resolvedPrimaryCategory,
            imagePath = savedImagePath,
            items = finalItems
        )
    }

    private data class PreparedInput(
        val base64Data: String,
        val mimeType: String,
        val savedImagePath: String?
    )

    /** Nuotraukos (JPEG/PNG/HEIC...) arba PDF failai (pvz., elektroninės sąskaitos). */
    private fun prepareInput(uri: Uri): PreparedInput {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        val isPdf = mime == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")
        return if (isPdf) preparePdf(uri) else prepareImageAndSaveCopy(uri)
    }

    private fun preparePdf(uri: Uri): PreparedInput {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Nepavyko atidaryti PDF failo")
        if (bytes.size > MAX_PDF_BYTES) {
            throw IllegalStateException("PDF failas per didelis (daugiau nei 15 MB)")
        }
        return PreparedInput(
            base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
            mimeType = "application/pdf",
            savedImagePath = null
        )
    }

    private fun prepareImageAndSaveCopy(uri: Uri): PreparedInput {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Nepavyko atidaryti nuotraukos srauto")

        val rotationDegrees = try {
            val exif = ExifInterface(rawBytes.inputStream())
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Exception) {
            0f
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)

        val maxDim = 1600
        var inSampleSize = 1
        val longest = max(boundsOpts.outWidth, boundsOpts.outHeight)
        if (longest > maxDim) {
            while ((longest / inSampleSize) > maxDim * 2) {
                inSampleSize *= 2
            }
        }

        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        var bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: throw IllegalStateException("Nepavyko dekoduoti nuotraukos")

        if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) bitmap.recycle()
            bitmap = rotated
        }

        val currentLongest = max(bitmap.width, bitmap.height)
        if (currentLongest > maxDim) {
            val scale = maxDim.toFloat() / currentLongest.toFloat()
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                true
            )
            if (scaled != bitmap) bitmap.recycle()
            bitmap = scaled
        }

        val jpegStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, jpegStream)
        val jpegBytes = jpegStream.toByteArray()
        bitmap.recycle()

        if (!receiptsImageDir.exists()) receiptsImageDir.mkdirs()
        val savedFile = File(receiptsImageDir, "cekis_${System.currentTimeMillis()}.jpg")
        FileOutputStream(savedFile).use { it.write(jpegBytes) }

        val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        return PreparedInput(
            base64Data = base64,
            mimeType = "image/jpeg",
            savedImagePath = savedFile.absolutePath
        )
    }

    private fun buildRequestJson(
        base64Data: String,
        mimeType: String,
        categoryTree: List<CategoryNode>
    ): JsonObject {
        val today = LocalDate.now().toString()
        val activeMainNames = categoryTree.map { it.category.name }.ifEmpty { CategoryCatalog.categoryNames }
        val allowedCategories = activeMainNames.joinToString(", ") { "„$it“" }
        val taxonomy = CategoryCatalog.buildPromptTaxonomy(categoryTree)

        val systemPrompt = """
            Tu esi tikslus šeimos biudžeto ir čekių atpažinimo asistentas programėlei „Cekiukas“.
            Visada privalai grąžinti TIK struktūrizuotą JSON lietuvių kalba ir griežtai laikytis žemiau pateikto vartotojo aktyvių kategorijų ir subkategorijų medžio (${activeMainNames.size} pagrindinės kategorijos).

            GRIEŽTAS LEIDŽIAMŲ PAGRINDINIŲ KATEGORIJŲ SĄRAŠAS (tik šios tikslios reikšmės, jokių kitų):
            $allowedCategories

            Kategorijų ir subkategorijų medis (naudok tikslų pagrindinės kategorijos ir jos subkategorijos derinį, įskaitant vartotojo pridėtas kategorijas):
            $taxonomy

            Tiek viso čekio laukui `category`, tiek kiekvienos prekės laukui `category` PRIVALOMA priskirti TIK vieną tikslų pavadinimą iš šio aktyvių kategorijų sąrašo.
        """.trimIndent()

        val userPrompt = """
            Išanalizuok šią čekio arba sąskaitos nuotrauką ir grąžink TIK struktūrizuotą JSON pagal schemą.
            Papildomos taisyklės:
            1. Visi tekstai privalo būti LIETUVIŲ kalba. Išskleisk trumpinius į aiškius lietuviškus pavadinimus (pvz., „PIEN. DVARO 2.5%“ -> „Dvaro pienas 2,5%“).
            2. Lauke `category` nurodyk vieną pagrindinę viso čekio kategoriją iš leidžiamų kategorijų sąrašo.
            3. `totalAmount` – galutinė faktiškai sumokėta pinigų suma eurais (kortele arba grynaisiais, jau atėmus nuolaidas ir panaudotus lojalumo pinigus).
            4. `discountSaved` – bendra nuolaidų suma eurais (kiek sutaupyta nuolaidomis; jei nėra – 0).
            5. `loyaltyUsed` – kiek eurų sumokėta lojalumo pinigais (MAXIMOS Ačiū, NORFOS, Rimi, Lidl Plus kuponai ir pan.; jei nėra – 0).
            6. `loyaltyEarned` – kiek eurų lojalumo pinigų sukaupta už šį čekį (jei nėra – 0).
            7. Jei prie prekės taikyta nuolaida, atimk ją iš atitinkamos prekės kainos, kad `price` būtų galutinė tos eilutės suma eurais (EUR). Neįtrauk nuolaidos kaip atskiros neigiamos prekės.
            8. Kiekvienai prekei pateik `quantity` (kiekis vnt., kg ar l), `price` (bendra eilutės kaina EUR) ir `unitPrice` (vieneto kaina = price / quantity, reikalinga infliacijos skaičiavimui).
            9. `date` privalo būti YYYY-MM-DD formato. Jei data neįskaitoma, naudok: $today.
            10. Kiekvienai prekei priskirk TIK vieną pagrindinę kategoriją (`category`) ir jos subkategoriją (`subcategory`) iš aktyvaus medžio viršuje.
        """.trimIndent()

        val categoryEnumArray = JsonArray(activeMainNames.map { JsonPrimitive(it) })

        val responseSchema = buildJsonObject {
            put("type", "OBJECT")
            put("properties", buildJsonObject {
                put("storeName", buildJsonObject {
                    put("type", "STRING")
                    put("description", "Parduotuvės, degalinės ar paslaugos tiekėjo pavadinimas")
                })
                put("date", buildJsonObject {
                    put("type", "STRING")
                    put("description", "Pirkimo arba sąskaitos data YYYY-MM-DD formatu")
                })
                put("totalAmount", buildJsonObject {
                    put("type", "NUMBER")
                    put("description", "Bendra faktiškai sumokėta suma eurais")
                })
                put("discountSaved", buildJsonObject {
                    put("type", "NUMBER")
                    put("description", "Sutaupyta suma nuolaidomis eurais (0 jei nėra)")
                })
                put("loyaltyUsed", buildJsonObject {
                    put("type", "NUMBER")
                    put("description", "Panaudota lojalumo pinigų suma eurais (0 jei nėra)")
                })
                put("loyaltyEarned", buildJsonObject {
                    put("type", "NUMBER")
                    put("description", "Sukaupta lojalumo pinigų už šį čekį eurais (0 jei nėra)")
                })
                put("category", buildJsonObject {
                    put("type", "STRING")
                    put("enum", categoryEnumArray)
                    put("description", "Viena tiksli pagrindinė čekio kategorija iš griežto 16 kategorijų sąrašo")
                })
                put("items", buildJsonObject {
                    put("type", "ARRAY")
                    put("items", buildJsonObject {
                        put("type", "OBJECT")
                        put("properties", buildJsonObject {
                            put("name", buildJsonObject { put("type", "STRING") })
                            put("price", buildJsonObject { put("type", "NUMBER") })
                            put("unitPrice", buildJsonObject { put("type", "NUMBER") })
                            put("quantity", buildJsonObject { put("type", "NUMBER") })
                            put("category", buildJsonObject {
                                put("type", "STRING")
                                put("enum", categoryEnumArray)
                            })
                            put("subcategory", buildJsonObject { put("type", "STRING") })
                        })
                        put("required", buildJsonArray {
                            add(JsonPrimitive("name"))
                            add(JsonPrimitive("price"))
                            add(JsonPrimitive("unitPrice"))
                            add(JsonPrimitive("quantity"))
                            add(JsonPrimitive("category"))
                            add(JsonPrimitive("subcategory"))
                        })
                    })
                })
            })
            put("required", buildJsonArray {
                add(JsonPrimitive("storeName"))
                add(JsonPrimitive("date"))
                add(JsonPrimitive("totalAmount"))
                add(JsonPrimitive("discountSaved"))
                add(JsonPrimitive("loyaltyUsed"))
                add(JsonPrimitive("loyaltyEarned"))
                add(JsonPrimitive("category"))
                add(JsonPrimitive("items"))
            })
        }

        return buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemPrompt) })
                })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", userPrompt) })
                        add(buildJsonObject {
                            put("inlineData", buildJsonObject {
                                put("mimeType", mimeType)
                                put("data", base64Data)
                            })
                        })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.1)
                put("responseMimeType", "application/json")
                put("responseSchema", responseSchema)
            })
        }
    }

    private fun extractCandidateText(rawBody: String): String? {
        return try {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val candidates = root["candidates"]?.jsonArray ?: return null
            val first = candidates.firstOrNull()?.jsonObject ?: return null
            val parts = first["content"]?.jsonObject?.get("parts")?.jsonArray ?: return null
            parts.firstNotNullOfOrNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractApiErrorMessage(rawBody: String): String? {
        return try {
            val root = json.parseToJsonElement(rawBody).jsonObject
            root["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        } catch (_: Exception) {
            null
        }
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("```")) {
            return trimmed
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        }
        return trimmed
    }

    private fun normalizeDate(raw: String): String {
        val cleaned = raw.trim()
        val regex = Regex("""\d{4}-\d{2}-\d{2}""")
        val match = regex.find(cleaned)?.value
        if (match != null) {
            return runCatching { LocalDate.parse(match).toString() }.getOrElse { LocalDate.now().toString() }
        }
        return LocalDate.now().toString()
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    companion object {
        private const val BASE_V1BETA_URL = "https://generativelanguage.googleapis.com/v1beta"
        private const val MAX_PDF_BYTES = 15 * 1024 * 1024

        private val versionRegex = Regex("""gemini-(\d+)(?:\.(\d+))?""")

        private fun modelScore(id: String): Triple<Int, Int, Int> {
            val lower = id.lowercase()
            val match = versionRegex.find(lower)
            val major = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val minor = match?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
            val versionScore = major * 100 + minor

            // Prefer stable (no preview/exp/dated suffix) and standard flash over flash-lite/8b
            val stabilityScore = when {
                lower.contains("exp") -> 0
                lower.contains("preview") -> 1
                Regex("""-\d{3,}$""").containsMatchIn(lower) -> 2
                lower.endsWith("-latest") -> 3
                else -> 4
            }

            val tierScore = when {
                lower.contains("8b") -> 0
                lower.contains("lite") -> 1
                else -> 2
            }

            return Triple(versionScore, stabilityScore, tierScore)
        }

        private val flashModelComparator = Comparator<GeminiModelOption> { a, b ->
            val sa = modelScore(a.id)
            val sb = modelScore(b.id)
            when {
                sb.first != sa.first -> sb.first.compareTo(sa.first)
                sb.second != sa.second -> sb.second.compareTo(sa.second)
                sb.third != sa.third -> sb.third.compareTo(sa.third)
                else -> a.id.compareTo(b.id)
            }
        }
    }
}
