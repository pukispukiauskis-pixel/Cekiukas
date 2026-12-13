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
import kotlinx.serialization.json.booleanOrNull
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
import lt.cekiukas.app.data.model.ProductPriceNormalizer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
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
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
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

    suspend fun analyzeReceiptImage(
        imageUri: Uri,
        onProgress: (String) -> Unit = {}
    ): GeminiReceiptResult = withContext(Dispatchers.IO) {
        val apiKey = securePreferences.getApiKey()
        if (apiKey.isBlank()) {
            return@withContext GeminiReceiptResult.Error(
                message = "Nenurodytas „Gemini API“ raktas. Eikite į „Nustatymai“ ir įklijuokite savo API raktą.",
                isMissingApiKey = true
            )
        }

        onProgress("Ruošiama nuotrauka…")
        val prepared = try {
            prepareInput(imageUri)
        } catch (t: Throwable) {
            return@withContext GeminiReceiptResult.Error(
                message = "Nepavyko perskaityti nuotraukos: ${t.localizedMessage ?: t.javaClass.simpleName}"
            )
        }

        val prepLabel = if (prepared.mimeType == "application/pdf") {
            "Ruošiamas PDF (${prepared.sizeKb} KB)…"
        } else {
            "Ruošiama nuotrauka (${prepared.sizeKb} KB)…"
        }
        onProgress(prepLabel)

        var modelId = SecurePreferences.normalizeModelId(securePreferences.getModel())
            .ifBlank { SecurePreferences.DEFAULT_MODEL }

        val liveCategoryTree = runCatching { categoriesProvider() }.getOrDefault(emptyList())
        var requestPayload = buildRequestJson(
            base64Data = prepared.base64Data,
            mimeType = prepared.mimeType,
            categoryTree = liveCategoryTree,
            useStructuredJsonConfig = true
        )

        onProgress("Analizuoja Gemini…")
        var attempt = executeGenerateContent(apiKey, modelId, requestPayload)

        // Saugiklis: jei modelis grąžina HTTP 400 (pvz., nepalaiko responseSchema / responseMimeType),
        // automatiškai pakartojame užklausą universaliu režimu (be thinkingConfig ir be responseMimeType/schema).
        if (attempt is RawApiAttempt.HttpError && attempt.code == 400) {
            requestPayload = buildRequestJson(
                base64Data = prepared.base64Data,
                mimeType = prepared.mimeType,
                categoryTree = liveCategoryTree,
                useStructuredJsonConfig = false
            )
            attempt = executeGenerateContent(apiKey, modelId, requestPayload)
        }

        // If 404 Model Not Found, dynamically query ListModels, pick newest active Flash model, and retry once!
        val finalAttempt = if (attempt is RawApiAttempt.HttpError && attempt.code == 404) {
            onProgress("Parenkamas aktyvus modelis…")
            val dynamicModels = fetchAvailableFlashModels(apiKey)
            val fallbackModel = (dynamicModels as? GeminiModelsResult.Success)
                ?.models
                ?.firstOrNull { it.id != modelId }
                ?: (dynamicModels as? GeminiModelsResult.Success)?.models?.firstOrNull()

            if (fallbackModel != null && fallbackModel.id != modelId) {
                modelId = fallbackModel.id
                securePreferences.saveModel(modelId)
                onProgress("Analizuoja Gemini…")
                var retryAttempt = executeGenerateContent(apiKey, modelId, requestPayload)
                if (retryAttempt is RawApiAttempt.HttpError && retryAttempt.code == 400) {
                    val plainPayload = buildRequestJson(
                        base64Data = prepared.base64Data,
                        mimeType = prepared.mimeType,
                        categoryTree = liveCategoryTree,
                        useStructuredJsonConfig = false
                    )
                    retryAttempt = executeGenerateContent(apiKey, modelId, plainPayload)
                }
                retryAttempt
            } else {
                attempt
            }
        } else {
            attempt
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
                onProgress("Apdorojami rezultatai…")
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
        val normalizedDate = normalizeDate(parsed.date.orEmpty())
        val rawCategory = parsed.category.orEmpty()
        val receiptPrimaryCategory = CategoryCatalog.normalizeCategory(rawCategory)
        val storeName = parsed.storeName?.trim().orEmpty().ifBlank { "Nežinoma parduotuvė" }

        val rawItems = parsed.items.orEmpty().map { item ->
            val normalizedCategory = CategoryCatalog.normalizeCategory(item.category.orEmpty())
            val normalizedSubcategory = item.subcategory?.trim().orEmpty().ifBlank {
                CategoryCatalog.defaultSubcategoryFor(normalizedCategory)
            }
            val rawQty = item.quantity ?: 1.0
            val qty = if (rawQty > 0.0) rawQty else 1.0
            val itemPrice = item.price ?: 0.0
            val itemUnitPrice = item.unitPrice ?: 0.0
            val linePrice = when {
                itemPrice > 0.0 -> itemPrice
                itemUnitPrice > 0.0 -> itemUnitPrice * qty
                else -> 0.0
            }
            val cleanName = item.name?.trim().orEmpty().ifBlank { "Prekė" }
            val cleanPrice = round2(linePrice.coerceAtLeast(0.0))
            val normalized = ProductPriceNormalizer.resolve(
                rawName = cleanName,
                linePrice = cleanPrice,
                quantity = qty,
                storedGenericName = item.genericName,
                storedPackageSize = item.packageSize,
                storedBaseUnit = item.baseUnit
            )
            ReceiptItemDraft(
                name = cleanName,
                price = cleanPrice,
                quantity = qty,
                category = normalizedCategory,
                subcategory = normalizedSubcategory,
                genericName = normalized.genericName,
                packageSize = normalized.packageSize,
                baseUnit = normalized.baseUnit,
                normalizedPrice = normalized.normalizedPrice
            )
        }

        val computedSum = round2(rawItems.sumOf { it.price })
        val parsedTotal = parsed.totalAmount ?: 0.0
        val total = if (parsedTotal > 0.0) round2(parsedTotal) else computedSum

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

        val resolvedPrimaryCategory = if (rawCategory.isNotBlank()) {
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
            discountSaved = round2((parsed.discountSaved ?: 0.0).coerceAtLeast(0.0)),
            loyaltyUsed = round2((parsed.loyaltyUsed ?: 0.0).coerceAtLeast(0.0)),
            loyaltyEarned = round2((parsed.loyaltyEarned ?: 0.0).coerceAtLeast(0.0)),
            primaryCategory = resolvedPrimaryCategory,
            imagePath = savedImagePath,
            items = finalItems
        )
    }

    private data class PreparedInput(
        val base64Data: String,
        val mimeType: String,
        val savedImagePath: String?,
        val sizeKb: Int
    )

    /** Nuotraukos (JPEG/PNG/HEIC...) arba PDF failai (pvz., elektroninės sąskaitos). */
    private fun prepareInput(uri: Uri): PreparedInput {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        val isPdf = mime == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")
        return if (isPdf) preparePdf(uri) else prepareImageAndSaveCopy(uri)
    }

    private fun openUriStream(uri: Uri): InputStream {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path ?: throw IllegalStateException("Neteisingas failo kelias")
            return FileInputStream(File(path))
        }
        return context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Nepavyko atidaryti nuotraukos srauto")
    }

    private fun preparePdf(uri: Uri): PreparedInput {
        val bytes = openUriStream(uri).use { it.readBytes() }
        if (bytes.size > MAX_PDF_BYTES) {
            throw IllegalStateException("PDF failas per didelis (daugiau nei 15 MB)")
        }
        return PreparedInput(
            base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
            mimeType = "application/pdf",
            savedImagePath = null,
            sizeKb = (bytes.size / 1024).coerceAtLeast(1)
        )
    }

    /**
     * Patikimas ir atmintį taupantis nuotraukos paruošimas (Galaxy A10 / Android 8–11 suderinamumui):
     * 1. VIENĄ kartą nukopijuoja URI srautą į laikiną failą `cacheDir` (8 KB buferis, beveik 0 RAM).
     *    Taip išvengiama `ContentResolver` vienkartinių srautų klaidų su galerija ir FileProvider URI.
     * 2. Nuskaito EXIF orientaciją ir matmenis iš vietinio failo, dekoduoja su `inSampleSize` (ARGB_8888).
     * 3. Pasuka pagal EXIF, sumažina iki max 1600 px (siauresnė kraštinė <= 1080 px), suspaudžia į JPEG (~150–350 KB)
     *    ir tik PO `compress()` saugiai iškviečia `Bitmap.recycle()`.
     */
    private fun prepareImageAndSaveCopy(uri: Uri): PreparedInput {
        val tempFile = File(context.cacheDir, "tmp_scan_${System.currentTimeMillis()}.img")
        try {
            openUriStream(uri).use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output, bufferSize = 8 * 1024)
                }
            }
            if (!tempFile.exists() || tempFile.length() == 0L) {
                throw IllegalStateException("Nuotraukos failas tuščias arba nepasiekiamas")
            }

            val rotationDegrees = runCatching {
                val exif = ExifInterface(tempFile.absolutePath)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrNull() ?: 0f

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, boundsOpts)

            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) {
                throw IllegalStateException("Nepalaikomas arba pažeistas nuotraukos formatas")
            }

            val rotatedSwap = rotationDegrees == 90f || rotationDegrees == 270f
            val orientedW = if (rotatedSwap) rawH else rawW
            val orientedH = if (rotatedSwap) rawW else rawH

            var inSampleSize = 1
            while (
                (max(orientedW, orientedH) / (inSampleSize * 2)) >= MAX_IMAGE_LONGEST_PX &&
                (min(orientedW, orientedH) / (inSampleSize * 2)) >= MAX_IMAGE_SHORTEST_PX
            ) {
                inSampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                this.inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bitmap = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts)
                ?: throw IllegalStateException("Nepavyko dekoduoti nuotraukos")

            val jpegBytes = try {
                if (rotationDegrees != 0f) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees) }
                    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                    if (rotated !== bitmap) {
                        bitmap.recycle()
                        bitmap = rotated
                    }
                }

                val curW = bitmap.width
                val curH = bitmap.height
                val longest = max(curW, curH)
                val shortest = min(curW, curH)
                val scaleLongest = if (longest > MAX_IMAGE_LONGEST_PX) MAX_IMAGE_LONGEST_PX.toFloat() / longest else 1f
                val scaleShortest = if (shortest > MAX_IMAGE_SHORTEST_PX) MAX_IMAGE_SHORTEST_PX.toFloat() / shortest else 1f
                val scale = min(scaleLongest, scaleShortest)

                if (scale < 0.999f) {
                    val targetW = (curW * scale).roundToInt().coerceAtLeast(1)
                    val targetH = (curH * scale).roundToInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
                    if (scaled !== bitmap) {
                        bitmap.recycle()
                        bitmap = scaled
                    }
                }

                compressToTargetJpeg(bitmap)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }

            if (jpegBytes.isEmpty()) {
                throw IllegalStateException("Nepavyko suspausti nuotraukos į JPEG")
            }

            if (!receiptsImageDir.exists()) receiptsImageDir.mkdirs()
            val savedFile = File(receiptsImageDir, "cekis_${System.currentTimeMillis()}.jpg")
            FileOutputStream(savedFile).use { it.write(jpegBytes) }

            val base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            return PreparedInput(
                base64Data = base64,
                mimeType = "image/jpeg",
                savedImagePath = savedFile.absolutePath,
                sizeKb = (jpegBytes.size / 1024).coerceAtLeast(1)
            )
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    private fun compressToTargetJpeg(bitmap: Bitmap): ByteArray {
        val qualities = intArrayOf(80, 72, 65)
        var bestBytes = ByteArray(0)
        val out = ByteArrayOutputStream(200 * 1024)
        for (q in qualities) {
            out.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
            bestBytes = out.toByteArray()
            if (bestBytes.size <= TARGET_MAX_JPEG_BYTES) {
                return bestBytes
            }
        }
        return bestBytes
    }

    private fun buildRequestJson(
        base64Data: String,
        mimeType: String,
        categoryTree: List<CategoryNode>,
        useStructuredJsonConfig: Boolean
    ): JsonObject {
        val today = LocalDate.now().toString()
        val activeMainNames = categoryTree.map { it.category.name }.ifEmpty { CategoryCatalog.categoryNames }
        val taxonomy = CategoryCatalog.buildPromptTaxonomy(categoryTree)

        val systemPrompt = """
            Esi „Čekiukas“ čekių OCR asistentas. Grąžink TIK kompaktišką JSON be markdown blokų, lietuvių kalba.
            Kategorijos ir subkategorijos (naudok TIK šiuos pavadinimus):
            $taxonomy
        """.trimIndent()

        val schemaHint = if (useStructuredJsonConfig) {
            "Nuskaityk čekį/sąskaitą į JSON pagal schemą."
        } else {
            """
            Grąžink TIK galiojantį JSON objektą tokios struktūros (be jokio papildomo teksto):
            {"storeName":"...","date":"YYYY-MM-DD","totalAmount":0.0,"discountSaved":0.0,"loyaltyUsed":0.0,"loyaltyEarned":0.0,"category":"Maistas","items":[{"name":"...","price":0.0,"unitPrice":0.0,"quantity":1.0,"category":"Maistas","subcategory":"...","genericName":"Pienas","packageSize":1.0,"baseUnit":"l"}]}
            """.trimIndent()
        }

        val userPrompt = """
            $schemaHint
            Taisyklės:
            - Pavadinimus išskleisk lietuviškai (pvz. „PIEN. DVARO 2.5%“ -> „Dvaro pienas 2,5%“).
            - `totalAmount`: faktiškai sumokėta suma EUR (po nuolaidų ir lojalumo pinigų).
            - `discountSaved`: nuolaidų suma EUR (0 jei nėra); `loyaltyUsed`: sumokėta lojalumo pinigais EUR (0); `loyaltyEarned`: sukaupta lojalumo pinigų EUR (0).
            - Prekės nuolaidą atimk iš tos prekės `price` (nenaudok neigiamų eilučių). `unitPrice` = price / quantity.
            - `date`: YYYY-MM-DD (jei neįskaitoma: $today).
            - Čekiui ir kiekvienai prekei parink tikslią `category` ir `subcategory` iš sąrašo.
            - Kiekvienai prekei pridėk `genericName` – trumpą bendrinį produkto pavadinimą lietuvių kalba BE gamintojo, procentų ir svorio (pvz., „Dvaro pienas 2.5% 1L“ -> „Pienas“, „Rimi kiaušiniai M 10 vnt.“ -> „Kiaušiniai“, „Sviestas 82% 180g“ -> „Sviestas“).
            - Kiekvienai prekei pridėk `packageSize` ir `baseUnit` (tik `"kg"`, `"l"` arba `"vnt"`): pvz., `180g` -> `0.18` ir `"kg"`, `900ml` -> `0.9` ir `"l"`, `10 vnt.` -> `10.0` ir `"vnt"`.
        """.trimIndent()

        val categoryEnumArray = JsonArray(activeMainNames.map { JsonPrimitive(it) })

        val responseSchema = buildJsonObject {
            put("type", "OBJECT")
            put("properties", buildJsonObject {
                put("storeName", buildJsonObject { put("type", "STRING") })
                put("date", buildJsonObject { put("type", "STRING") })
                put("totalAmount", buildJsonObject { put("type", "NUMBER") })
                put("discountSaved", buildJsonObject { put("type", "NUMBER") })
                put("loyaltyUsed", buildJsonObject { put("type", "NUMBER") })
                put("loyaltyEarned", buildJsonObject { put("type", "NUMBER") })
                put("category", buildJsonObject {
                    put("type", "STRING")
                    put("enum", categoryEnumArray)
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
                            put("genericName", buildJsonObject { put("type", "STRING") })
                            put("packageSize", buildJsonObject { put("type", "NUMBER") })
                            put("baseUnit", buildJsonObject { put("type", "STRING") })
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
                if (useStructuredJsonConfig) {
                    put("responseMimeType", "application/json")
                    put("responseSchema", responseSchema)
                }
            })
        }
    }

    private fun extractCandidateText(rawBody: String): String? {
        return try {
            val root = json.parseToJsonElement(rawBody).jsonObject
            val candidates = root["candidates"]?.jsonArray ?: return null
            val first = candidates.firstOrNull()?.jsonObject ?: return null
            val parts = first["content"]?.jsonObject?.get("parts")?.jsonArray ?: return null
            // Praleidžiame „thought“ dalis, jei modelis jas grąžina, ir paimame tik atsakymo tekstą
            val nonThoughtTexts = parts.mapNotNull { elem ->
                val obj = elem.jsonObject
                val isThought = obj["thought"]?.jsonPrimitive?.booleanOrNull == true
                if (isThought) null else obj["text"]?.jsonPrimitive?.contentOrNull
            }
            if (nonThoughtTexts.isNotEmpty()) {
                nonThoughtTexts.joinToString("\n")
            } else {
                parts.firstNotNullOfOrNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
            }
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
        var cleaned = raw.trim()
        if (cleaned.startsWith("```")) {
            cleaned = cleaned
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        }
        val firstBrace = cleaned.indexOf('{')
        val lastBrace = cleaned.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return cleaned.substring(firstBrace, lastBrace + 1).trim()
        }
        return cleaned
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
        private const val MAX_IMAGE_LONGEST_PX = 1600
        private const val MAX_IMAGE_SHORTEST_PX = 1080
        private const val TARGET_MAX_JPEG_BYTES = 350 * 1024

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
