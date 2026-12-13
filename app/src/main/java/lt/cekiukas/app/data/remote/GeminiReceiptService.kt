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
import lt.cekiukas.app.data.local.AiProvider
import lt.cekiukas.app.data.local.CategoryNode
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.model.ProductPriceNormalizer
import okhttp3.OkHttpClient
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
    data class Error(
        val message: String,
        val isMissingApiKey: Boolean = false,
        val isNetworkError: Boolean = false
    ) : GeminiReceiptResult()
}

/**
 * Bendras čekių DI analizės servisas, vienodai ruošiantis nuotraukas, dinaminį promptą
 * bei JSON atsakymų apdorojimą visiems 3 tiekėjams (Gemini, ChatGPT, Claude).
 */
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

    private val providers: Map<AiProvider, ReceiptAiProvider> = mapOf(
        AiProvider.GEMINI to GeminiAiProvider(client, json),
        AiProvider.CHATGPT to ChatGptAiProvider(client, json),
        AiProvider.CLAUDE to ClaudeAiProvider(client, json)
    )

    suspend fun analyzeReceiptImage(
        imageUri: Uri,
        onProgress: (String) -> Unit = {}
    ): GeminiReceiptResult = withContext(Dispatchers.IO) {
        if (!securePreferences.isAiEnabled()) {
            return@withContext GeminiReceiptResult.Error(
                message = "DI čekių atpažinimas išjungtas. Įjunkite „Naudoti AI“ skiltyje „Daugiau“ → „Dirbtinis intelektas“.",
                isMissingApiKey = true
            )
        }

        val activeProviderType = securePreferences.getAiProvider()
        val apiKey = securePreferences.getApiKey(activeProviderType)
        if (apiKey.isBlank()) {
            return@withContext GeminiReceiptResult.Error(
                message = "Nenurodytas ${activeProviderType.label} API raktas. Eikite į „Daugiau“ → „Dirbtinis intelektas“ ir įveskite raktą.",
                isMissingApiKey = true
            )
        }

        onProgress("Analizuojamas čekis…")
        val prepared = try {
            prepareInput(imageUri)
        } catch (t: Throwable) {
            return@withContext GeminiReceiptResult.Error(
                message = "Nepavyko perskaityti nuotraukos: ${t.localizedMessage ?: t.javaClass.simpleName}"
            )
        }

        val liveCategoryTree = runCatching { categoriesProvider() }.getOrDefault(emptyList())
        val prompt = buildSharedPrompt(liveCategoryTree)
        val providerImpl = providers[activeProviderType] ?: providers.getValue(AiProvider.GEMINI)

        val startTimeMs = System.currentTimeMillis()
        val response = providerImpl.analyze(
            prepared = prepared,
            prompt = prompt,
            apiKey = apiKey,
            onProgress = onProgress
        )

        when (response) {
            is RawAiResponse.NetworkError -> {
                val msg = if (response.isTimeout) {
                    "Serveris laikinai neatsakė per nustatytą laiką. Bandykite dar kartą arba išsaugokite į eilę."
                } else {
                    "Nėra interneto ryšio arba nepavyko prisijungti prie ${activeProviderType.label}. Galite išsaugoti čekį į eilę ir išanalizuoti vėliau."
                }
                GeminiReceiptResult.Error(message = msg, isNetworkError = true)
            }

            is RawAiResponse.HttpError -> {
                val isAuthErr = response.code == 401 || response.code == 403
                val humanMessage = when {
                    isAuthErr ->
                        "Neteisingas ${activeProviderType.label} API raktas. Patikrinkite jį skiltyje „Daugiau“ → „Dirbtinis intelektas“."
                    response.code == 429 ->
                        "Baigėsi ${activeProviderType.label} API limitas. Palaukite akimirką arba pasirinkite kitą tiekėją."
                    response.code == 503 || response.code == 529 || response.code >= 500 ->
                        "Serveris laikinai užimtas, bandykite dar kartą."
                    response.apiMessage.isNotBlank() ->
                        response.apiMessage
                    else ->
                        "Nepavyko išanalizuoti čekio (HTTP ${response.code}). Bandykite dar kartą."
                }
                GeminiReceiptResult.Error(message = humanMessage, isMissingApiKey = isAuthErr)
            }

            is RawAiResponse.Success -> {
                try {
                    val cleanedJson = cleanJsonResponse(response.text)
                    val parsed = json.decodeFromString<ParsedReceiptResponse>(cleanedJson)
                    val durationMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(100L)
                    securePreferences.recordAiScanDuration(durationMs)
                    GeminiReceiptResult.Success(buildDraftFromParsed(parsed, prepared.savedImagePath))
                } catch (_: Exception) {
                    GeminiReceiptResult.Error(
                        "Nepavyko atpažinti čekio struktūros. Pabandykite dar kartą arba nufotografuokite ryškiau."
                    )
                }
            }
        }
    }

    private fun buildSharedPrompt(categoryTree: List<CategoryNode>): ReceiptPromptBundle {
        val today = LocalDate.now().toString()
        val taxonomy = CategoryCatalog.buildPromptTaxonomy(categoryTree)

        val systemPrompt = """
            Esi „Čekiukas“ čekių OCR asistentas. Grąžink TIK kompaktišką JSON objektą be jokio papildomo teksto ar markdown blokų, lietuvių kalba.
            Aktyvios kategorijos ir subkategorijos (naudok TIK šiuos pavadinimus):
            $taxonomy
        """.trimIndent()

        val userPrompt = """
            Išanalizuok čekį/sąskaitą ir grąžink TIK galiojantį JSON objektą šios struktūros:
            {"storeName":"...","date":"YYYY-MM-DD","totalAmount":0.0,"discountSaved":0.0,"loyaltyUsed":0.0,"loyaltyEarned":0.0,"depositAmount":0.0,"category":"Maistas","items":[{"name":"...","price":0.0,"unitPrice":0.0,"quantity":1.0,"category":"Maistas","subcategory":"...","genericName":"Pienas","packageSize":1.0,"baseUnit":"l"}]}
            Taisyklės:
            - Visus pavadinimus rašyk lietuviškai, išskleisk trumpinius (pvz., „PIEN. DVARO 2.5%“ -> „Dvaro pienas 2,5%“).
            - `totalAmount`: galutinė faktiškai sumokėta suma EUR (jau atėmus nuolaidas ir panaudotus lojalumo pinigus).
            - `discountSaved`: bendra nuolaidų suma EUR (0 jei nėra); `loyaltyUsed`: sumokėta lojalumo pinigais EUR (0); `loyaltyEarned`: sukaupta lojalumo pinigų EUR (0).
            - `depositAmount`: bendra grąžinamos taros/užstato suma EUR (pvz., 0,10 € eilutės „Užstatas“, „Tara“, „Depozitas“). Taros/užstato eilučių NEĮTRAUK į `items` sąrašą (jos neturi iškreipti maisto kainų).
            - Prekės nuolaidą atimk iš tos prekės `price` (nenaudok neigiamų nuolaidos eilučių). `unitPrice` = price / quantity.
            - `date`: YYYY-MM-DD (jei neįskaitoma: $today).
            - Kiekvienai prekei parink `genericName` – trumpą bendrinį produkto pavadinimą BE gamintojo, procentų ir svorio (pvz., „Pienas“, „Kiaušiniai“, „Sviestas“).
            - Kiekvienai prekei parink `packageSize` ir `baseUnit` (tik `"kg"`, `"l"` arba `"vnt"`: pvz. `180g` -> `0.18` ir `"kg"`, `900ml` -> `0.9` ir `"l"`, `10 vnt.` -> `10.0` ir `"vnt"`).
        """.trimIndent()

        return ReceiptPromptBundle(systemPrompt = systemPrompt, userPrompt = userPrompt)
    }

    private fun buildDraftFromParsed(
        parsed: ParsedReceiptResponse,
        savedImagePath: String?
    ): ReceiptDraft {
        val normalizedDate = normalizeDate(parsed.date.orEmpty())
        val rawCategory = parsed.category.orEmpty()
        val receiptPrimaryCategory = CategoryCatalog.normalizeCategory(rawCategory)
        val storeName = parsed.storeName?.trim().orEmpty().ifBlank { "Nežinoma parduotuvė" }

        var extractedDeposit = (parsed.depositAmount ?: 0.0).coerceAtLeast(0.0)
        val rawItems = mutableListOf<ReceiptItemDraft>()
        parsed.items.orEmpty().forEach { item ->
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

            // Atskiriame taros/užstato eilutes (pvz. 0,10 € Užstatas / Tara / Depozitas), jei DI jas vis dar įtraukė
            if (isDepositLine(cleanName, cleanPrice, qty)) {
                extractedDeposit += cleanPrice
                return@forEach
            }

            val normalizedCategory = CategoryCatalog.normalizeCategory(item.category.orEmpty())
            val normalizedSubcategory = item.subcategory?.trim().orEmpty().ifBlank {
                CategoryCatalog.defaultSubcategoryFor(normalizedCategory)
            }
            val normalized = ProductPriceNormalizer.resolve(
                rawName = cleanName,
                linePrice = cleanPrice,
                quantity = qty,
                storedGenericName = item.genericName,
                storedPackageSize = item.packageSize,
                storedBaseUnit = item.baseUnit
            )
            rawItems += ReceiptItemDraft(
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

        val computedSum = round2(rawItems.sumOf { it.price } + extractedDeposit)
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
            depositAmount = round2(extractedDeposit),
            primaryCategory = resolvedPrimaryCategory,
            imagePath = savedImagePath,
            items = finalItems
        )
    }

    private fun isDepositLine(name: String, linePrice: Double, quantity: Double): Boolean {
        val lower = name.lowercase()
        val hasDepositKeyword = lower.contains("užstat") ||
            lower.contains("uzstat") ||
            lower.contains("depozit") ||
            lower.contains("taromat") ||
            lower == "tara" ||
            lower.startsWith("tara ") ||
            lower.endsWith(" tara") ||
            lower.contains("taros ")
        if (!hasDepositKeyword) return false
        val unit = if (quantity > 0.0) linePrice / quantity else linePrice
        return unit <= 0.50 || lower.contains("užstat") || lower.contains("uzstat") || lower.contains("depozit")
    }

    private fun prepareInput(uri: Uri): PreparedReceiptInput {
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

    private fun preparePdf(uri: Uri): PreparedReceiptInput {
        val bytes = openUriStream(uri).use { it.readBytes() }
        if (bytes.size > MAX_PDF_BYTES) {
            throw IllegalStateException("PDF failas per didelis (daugiau nei 15 MB)")
        }
        return PreparedReceiptInput(
            base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
            mimeType = "application/pdf",
            savedImagePath = null,
            sizeKb = (bytes.size / 1024).coerceAtLeast(1)
        )
    }

    /**
     * Bendras greitas nuotraukos suspaudimas visiems 3 tiekėjams (Galaxy A10 RAM riboms):
     * max 1400 px ilgesnė kraštinė, max 1080 px plotis, EXIF pasukimas, JPEG 75 % (~150–280 KB).
     */
    private fun prepareImageAndSaveCopy(uri: Uri): PreparedReceiptInput {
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
            return PreparedReceiptInput(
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
        val qualities = intArrayOf(75, 68, 60)
        var bestBytes = ByteArray(0)
        val out = ByteArrayOutputStream(180 * 1024)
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

    private fun cleanJsonResponse(raw: String): String {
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
        private const val MAX_PDF_BYTES = 15 * 1024 * 1024
        private const val MAX_IMAGE_LONGEST_PX = 1400
        private const val MAX_IMAGE_SHORTEST_PX = 1080
        private const val TARGET_MAX_JPEG_BYTES = 280 * 1024
    }
}
