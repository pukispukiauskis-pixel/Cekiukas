package lt.cekiukas.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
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
import kotlin.math.ceil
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
 * Bendras čekių DI analizės servisas:
 * - Ilgiems skaitmeniniams čekiams riboja TIK plotį (max 1024 px) ir dalija aukštį (>2400 px) į 2–3 dalis su 80 px persidengimu.
 * - PDF failams (<= 5 MB) su Claude/Gemini siunčia natyvų PDF dokumento bloką, o > 5 MB arba ChatGPT – renderina per PdfRenderer.
 * - Automatiškai taiso nukirstą ar smulkiai pažeistą JSON prieš pranešdamas tikslią klaidą.
 */
class GeminiReceiptService(
    private val context: Context,
    private val securePreferences: SecurePreferences,
    private val receiptsImageDir: File,
    private val categoriesProvider: suspend () -> List<CategoryNode> = { emptyList() }
) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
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

    private val offlineParser = OfflineMlKitReceiptParser(context, receiptsImageDir)

    suspend fun analyzeReceiptImage(
        imageUri: Uri,
        onProgress: (String) -> Unit = {}
    ): GeminiReceiptResult = analyzeReceiptImages(listOf(imageUri), onProgress)

    /**
     * 3 pakopų patikima čekio nuskaitymo grandinė:
     * 1) Pagrindinis DI (vartotojo pasirinktas tiekėjas, pvz., Gemini);
     * 2) Atsarginis DI (jei nustatymuose yra išsaugotas papildomas raktas, pvz., Claude / ChatGPT);
     * 3) 100 % autonominis Offline ML Kit + lietuviškų čekių erdvinis X/Y parseris.
     */
    suspend fun analyzeReceiptImages(
        imageUris: List<Uri>,
        onProgress: (String) -> Unit = {}
    ): GeminiReceiptResult = withContext(Dispatchers.IO) {
        if (imageUris.isEmpty()) {
            return@withContext GeminiReceiptResult.Error(message = "Nepasirinkta nė viena čekio nuotrauka.")
        }

        // Jei vartotojas nustatymuose išjungė DI (Offline režimas) – iškart 3 pakopa (Offline ML Kit)
        if (!securePreferences.isAiEnabled()) {
            return@withContext runOfflineTier3(imageUris, onProgress)
        }

        val primaryProvider = securePreferences.settingsFlow.value.aiProvider
        val fallbackProviders = listOf(AiProvider.GEMINI, AiProvider.CLAUDE, AiProvider.CHATGPT)
            .filter { it != primaryProvider && securePreferences.getApiKey(it).isNotBlank() }

        val liveCategoryTree = try {
            categoriesProvider()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            emptyList()
        }

        // 1 PAKOPA: Pagrindinis DI (pvz., Gemini)
        val primaryKey = securePreferences.getApiKey(primaryProvider)
        if (primaryKey.isNotBlank()) {
            onProgress("Nuskaitomas čekis su ${primaryProvider.label} DI…")
            val tier1 = tryAiProvider(
                providerType = primaryProvider,
                apiKey = primaryKey,
                imageUris = imageUris,
                categoryTree = liveCategoryTree,
                engineLabel = "Nuskaityta su ${primaryProvider.label} DI",
                onProgress = onProgress
            )
            if (tier1 != null) {
                return@withContext GeminiReceiptResult.Success(tier1)
            }
        }

        // 2 PAKOPA: Atsarginis DI (jei nustatymuose įvestas papildomas raktas, pvz., Claude / ChatGPT)
        for (backupProvider in fallbackProviders) {
            val backupKey = securePreferences.getApiKey(backupProvider)
            if (backupKey.isBlank()) continue
            onProgress("Jungiamas atsarginis DI (${backupProvider.label})…")
            val tier2 = tryAiProvider(
                providerType = backupProvider,
                apiKey = backupKey,
                imageUris = imageUris,
                categoryTree = liveCategoryTree,
                engineLabel = "Nuskaityta su ${backupProvider.label} DI (atsarginis)",
                onProgress = onProgress
            )
            if (tier2 != null) {
                return@withContext GeminiReceiptResult.Success(tier2)
            }
        }

        // 3 PAKOPA: 100 % autonominis Offline ML Kit + lietuviškų čekių erdvinis parseris
        onProgress("DI nepasiekiamas – jungiamas Offline OCR…")
        runOfflineTier3(imageUris, onProgress)
    }

    private suspend fun tryAiProvider(
        providerType: AiProvider,
        apiKey: String,
        imageUris: List<Uri>,
        categoryTree: List<CategoryNode>,
        engineLabel: String,
        onProgress: (String) -> Unit
    ): ReceiptDraft? {
        val prepared = runCatching {
            if (imageUris.size == 1) {
                prepareInput(imageUris.first(), providerType)
            } else {
                val allMediaParts = mutableListOf<PreparedMediaPart>()
                var firstSavedPath: String? = null
                var totalKb = 0
                imageUris.take(4).forEach { uri ->
                    val single = prepareInput(uri, providerType)
                    allMediaParts.addAll(single.mediaParts)
                    if (firstSavedPath == null && single.savedImagePath != null) {
                        firstSavedPath = single.savedImagePath
                    }
                    totalKb += single.totalSizeKb
                }
                PreparedReceiptInput(
                    mediaParts = allMediaParts,
                    savedImagePath = firstSavedPath,
                    totalSizeKb = totalKb.coerceAtLeast(1)
                )
            }
        }.getOrNull() ?: return null

        val prompt = buildSharedPrompt(
            categoryTree = categoryTree,
            sliceCount = prepared.mediaParts.size,
            isMultiPhotoCapture = imageUris.size > 1
        )
        val providerImpl = providers[providerType] ?: providers.getValue(AiProvider.GEMINI)
        val startTimeMs = System.currentTimeMillis()
        val response = providerImpl.analyze(
            prepared = prepared,
            prompt = prompt,
            apiKey = apiKey,
            onProgress = onProgress
        )

        if (response !is RawAiResponse.Success) {
            deleteTempSavedPreview(prepared.savedImagePath)
            return null
        }
        val parsed = parseReceiptJsonWithRepair(response.text).getOrNull()
        if (parsed == null) {
            deleteTempSavedPreview(prepared.savedImagePath)
            return null
        }
        val durationMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(100L)
        securePreferences.recordAiScanDuration(durationMs)
        return buildDraftFromParsed(parsed, prepared.savedImagePath).copy(
            scanEngineLabel = engineLabel,
            isOfflineScan = false
        )
    }

    private fun deleteTempSavedPreview(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val f = File(path)
            if (f.exists() && f.isFile) f.delete()
        }
    }

    private suspend fun runOfflineTier3(
        imageUris: List<Uri>,
        onProgress: (String) -> Unit
    ): GeminiReceiptResult {
        return offlineParser.parseReceipts(imageUris, onProgress).fold(
            onSuccess = { draft -> GeminiReceiptResult.Success(draft) },
            onFailure = { err ->
                GeminiReceiptResult.Error(
                    message = "Nepavyko nuskaityti čekio net autonominiu (Offline OCR) režimu: ${err.localizedMessage ?: err.javaClass.simpleName}"
                )
            }
        )
    }

    private fun buildSharedPrompt(
        categoryTree: List<CategoryNode>,
        sliceCount: Int,
        isMultiPhotoCapture: Boolean = false
    ): ReceiptPromptBundle {
        val today = LocalDate.now().toString()
        val taxonomy = CategoryCatalog.buildPromptTaxonomy(categoryTree)

        val multiPhotoSystemInstruction = if (isMultiPhotoCapture || sliceCount > 1) {
            "\nTai yra vieno ilgo čekio nuoseklios nuotraukos. Sujunk jas į vieną čekį ir neįtrauk dubliuotų eilučių, jei dalys šiek tiek persidengia."
        } else {
            ""
        }

        val systemPrompt = """
            Esi „Čekiukas“ OCR. Grąžink TIK kompaktišką (minified) JSON vienoje eilutėje be tarpų, be naujų eilučių ir be markdown. Visi tekstai lietuviškai.$multiPhotoSystemInstruction
            Kategorijos ir subkategorijos (tik šios):
            $taxonomy
        """.trimIndent()

        val multiPartNote = if (sliceCount > 1) {
            "- Čekis padalintas į $sliceCount nuoseklias dalis su persidengimu – sujunk prekes ir nedubliuok pasikartojančių eilučių.\n"
        } else ""

        val userPrompt = """
            Nuskaityk čekį į minified JSON:
            {"storeName":"","date":"YYYY-MM-DD","totalAmount":0.0,"discountSaved":0.0,"loyaltyUsed":0.0,"loyaltyEarned":0.0,"depositAmount":0.0,"category":"Maistas","items":[{"name":"","price":0.0,"unitPrice":0.0,"quantity":1.0,"category":"Maistas","subcategory":"","specificName":"","genericName":"","packageSize":1.0,"baseUnit":"vnt"}]}
            $multiPartNote- `totalAmount`: faktiškai sumokėta EUR (po nuolaidų/lojalumo). `discountSaved`, `loyaltyUsed`, `loyaltyEarned`: EUR (0 jei nėra).
            - `depositAmount`: taros/užstato suma EUR (0,10 € eilutės); taros NEĮTRAUK į `items`.
            - Prekės nuolaidą atimk iš jos `price` (be neigiamų eilučių). `unitPrice` = price / quantity. `date`: YYYY-MM-DD (atsarginė: $today).
            - `specificName`: švarus suvienodintas konkrečios prekės pavadinimas su gamintoju ir rūšimi BE parduotuvės sutrumpinimų, svorio/tūrio/kiekio (pvz. „ALUS KALNAPILIS ORIGINAL 5% 0.5L SK.“ -> „Kalnapilis Original“, „ŠVYTURYS EKSTRA 0.568L“ -> „Švyturys Ekstra“, „PIENAS DVARO 2.5% 1L“ / „Dvaro pienas 2,5% 0,9l“ -> „Dvaro pienas 2,5%“, „KIAUŠINIAI RIMI M 10VNT“ -> „Rimi kiaušiniai M“).
            - `genericName`: bendras produktas (pvz. „Pienas“, „Alus“, „Kiaušiniai“). `packageSize` + `baseUnit` (`"kg"`, `"l"`, `"vnt"`).
        """.trimIndent()

        return ReceiptPromptBundle(systemPrompt = systemPrompt, userPrompt = userPrompt)
    }

    private fun parseReceiptJsonWithRepair(rawText: String): Result<ParsedReceiptResponse> {
        val cleaned = cleanJsonResponse(rawText)
        val firstTry = runCatching { json.decodeFromString<ParsedReceiptResponse>(cleaned) }
        if (firstTry.isSuccess) return firstTry

        val repaired = repairJson(cleaned)
        val secondTry = runCatching { json.decodeFromString<ParsedReceiptResponse>(repaired) }
        return if (secondTry.isSuccess) secondTry else firstTry
    }

    /**
     * Automatinis JSON taisymas, jei atsakymo gale trūksta uždarančių skliaustų,
     * yra kabliataškis/kablelis prieš `}`/`]` arba nukirsta paskutinė nebaigta eilutė.
     */
    private fun repairJson(input: String): String {
        var s = input.trim()
        val firstBrace = s.indexOf('{')
        if (firstBrace > 0) s = s.substring(firstBrace)

        // Pašaliname perteklinius kablelius prieš uždarančius skliaustus
        s = s.replace(Regex(""",\s*([}\]])"""), "$1")

        val stack = ArrayDeque<Char>()
        var inString = false
        var escaped = false
        var lastCompleteObjectOrValueEnd = -1

        for (i in s.indices) {
            val ch = s[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }
            when (ch) {
                '"' -> inString = true
                '{', '[' -> stack.addLast(ch)
                '}' -> {
                    if (stack.lastOrNull() == '{') {
                        stack.removeLast()
                        lastCompleteObjectOrValueEnd = i
                    }
                }
                ']' -> {
                    if (stack.lastOrNull() == '[') {
                        stack.removeLast()
                        lastCompleteObjectOrValueEnd = i
                    }
                }
            }
        }

        if (stack.isEmpty() && !inString) return s

        // Jei nutraukta viduryje eilutės ar paskutinio nebaigto elemento – apkerpame iki paskutinio uždaryto `}`
        var repaired = if (inString && lastCompleteObjectOrValueEnd > 0) {
            s.substring(0, lastCompleteObjectOrValueEnd + 1)
        } else {
            s.trimEnd(',', ':', ' ', '\n', '\r', '\t')
        }

        // Perskaičiuojame likusius neuždarytus skliaustus ant apkarpytos eilutės
        val remainingStack = ArrayDeque<Char>()
        var inStr2 = false
        var esc2 = false
        for (ch in repaired) {
            if (inStr2) {
                if (esc2) esc2 = false
                else if (ch == '\\') esc2 = true
                else if (ch == '"') inStr2 = false
                continue
            }
            when (ch) {
                '"' -> inStr2 = true
                '{', '[' -> remainingStack.addLast(ch)
                '}' -> if (remainingStack.lastOrNull() == '{') remainingStack.removeLast()
                ']' -> if (remainingStack.lastOrNull() == '[') remainingStack.removeLast()
            }
        }
        if (inStr2) repaired += "\""
        repaired = repaired.trimEnd(',', ':', ' ', '\n', '\r', '\t')

        val closing = StringBuilder(repaired)
        while (remainingStack.isNotEmpty()) {
            val open = remainingStack.removeLast()
            closing.append(if (open == '{') '}' else ']')
        }
        return closing.toString().replace(Regex(""",\s*([}\]])"""), "$1")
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
                storedSpecificName = item.specificName,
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
                specificName = normalized.specificName,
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

    private fun prepareInput(uri: Uri, provider: AiProvider): PreparedReceiptInput {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        val isPdf = mime == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")
        return if (isPdf) preparePdf(uri, provider) else prepareImageAndSaveCopy(uri)
    }

    private fun openUriStream(uri: Uri): InputStream {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path ?: throw IllegalStateException("Neteisingas failo kelias")
            return FileInputStream(File(path))
        }
        return context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Nepavyko atidaryti failo srauto")
    }

    /**
     * Tiesioginis PDF siuntimas į Claude / Gemini (kai <= 5 MB – jokių Bitmap konvertavimų, 100 % ryškumas),
     * arba atsarginis `PdfRenderer` kelias, jei PDF > 5 MB arba pasirinktas ChatGPT.
     */
    private fun preparePdf(uri: Uri, provider: AiProvider): PreparedReceiptInput {
        val tempPdf = File(context.cacheDir, "tmp_pdf_${System.currentTimeMillis()}.pdf")
        try {
            openUriStream(uri).use { input ->
                FileOutputStream(tempPdf).use { output ->
                    input.copyTo(output, bufferSize = 8 * 1024)
                }
            }
            val fileSize = tempPdf.length()
            if (fileSize <= 0L) throw IllegalStateException("PDF failas tuščias")
            if (fileSize > MAX_PDF_BYTES) {
                throw IllegalStateException("PDF failas per didelis (daugiau nei 15 MB)")
            }

            val canSendNativePdf = (provider == AiProvider.CLAUDE || provider == AiProvider.GEMINI) &&
                fileSize <= NATIVE_PDF_MAX_BYTES

            if (canSendNativePdf) {
                val bytes = tempPdf.readBytes()
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                return PreparedReceiptInput(
                    mediaParts = listOf(PreparedMediaPart(base64Data = base64, mimeType = "application/pdf")),
                    savedImagePath = null,
                    totalSizeKb = (bytes.size / 1024).coerceAtLeast(1)
                )
            }

            // Atsarginis PdfRenderer kelias (ChatGPT arba PDF > 5 MB)
            return renderPdfPagesToImages(tempPdf)
        } finally {
            runCatching { if (tempPdf.exists()) tempPdf.delete() }
        }
    }

    private fun renderPdfPagesToImages(pdfFile: File): PreparedReceiptInput {
        val parts = mutableListOf<PreparedMediaPart>()
        var totalBytes = 0
        var savedFirstPagePath: String? = null

        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val pageCount = renderer.pageCount.coerceAtMost(MAX_RENDERED_PDF_PAGES)
                if (pageCount <= 0) throw IllegalStateException("PDF faile nerasta puslapių")

                for (pageIndex in 0 until pageCount) {
                    renderer.openPage(pageIndex).use { page ->
                        val targetW = MAX_RECEIPT_WIDTH_PX
                        val scale = targetW.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val targetH = (page.height * scale).roundToInt().coerceIn(1, MAX_SINGLE_SLICE_HEIGHT_PX)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        try {
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val jpegBytes = compressReceiptJpeg(bmp)
                            totalBytes += jpegBytes.size
                            if (pageIndex == 0) {
                                savedFirstPagePath = saveReceiptPreviewFile(jpegBytes)
                            }
                            parts += PreparedMediaPart(
                                base64Data = Base64.encodeToString(jpegBytes, Base64.NO_WRAP),
                                mimeType = "image/jpeg"
                            )
                        } finally {
                            if (!bmp.isRecycled) bmp.recycle()
                        }
                    }
                }
            }
        }

        return PreparedReceiptInput(
            mediaParts = parts,
            savedImagePath = savedFirstPagePath,
            totalSizeKb = (totalBytes / 1024).coerceAtLeast(1)
        )
    }

    /**
     * Ilgų skaitmeninių čekių ir kameros nuotraukų apdorojimas (`Dispatchers.IO`):
     * - Ribojamas TIK plotis (max 1024 px portretiniams/ilgiems čekiams), NIEKADA nesuspaudžiant pločio dėl aukščio!
     * - Jei aukštis > 2400 px, čekis automatiškai padalijamas į 2–3 vertikalias dalis su 80 px persidengimu.
     * - Išsaugomas ryškus kontrastas (JPEG 78 %), saugiai atlaisvinant `Bitmap.recycle()` Galaxy A10 RAM riboms.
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
            val isPortraitOrTall = orientedH >= orientedW
            val maxAllowedWidth = if (isPortraitOrTall) MAX_RECEIPT_WIDTH_PX else MAX_LANDSCAPE_WIDTH_PX

            // Mažiname dekodavimo metu pagal plotį ir bendrą pikselių biudžetą (RAM apsauga Galaxy A10),
            // kad ilgi siauri čekiai neišnaudotų atminties ir neprarastų skaitomumo
            var inSampleSize = 1
            while ((orientedW / (inSampleSize * 2)) >= maxAllowedWidth ||
                ((orientedW.toLong() / inSampleSize) * (orientedH.toLong() / inSampleSize) > MAX_DECODE_PIXELS)
            ) {
                inSampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                this.inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bitmap = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts)
                ?: throw IllegalStateException("Nepavyko dekoduoti nuotraukos")

            val parts = mutableListOf<PreparedMediaPart>()
            var totalBytes = 0
            var savedPreviewPath: String? = null

            try {
                if (rotationDegrees != 0f) {
                    val matrix = Matrix().apply { postRotate(rotationDegrees) }
                    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                    if (rotated !== bitmap) {
                        bitmap.recycle()
                        bitmap = rotated
                    }
                }

                // Ribojame tik plotį (max 1024 px portretiniam čekiui), nekeisdami proporcijų ir nesuspausdami dėl aukščio
                val curW = bitmap.width
                val curH = bitmap.height
                val widthCap = if (curH >= curW) MAX_RECEIPT_WIDTH_PX else MAX_LANDSCAPE_WIDTH_PX
                if (curW > widthCap) {
                    val scale = widthCap.toFloat() / curW.toFloat()
                    val targetW = widthCap
                    val targetH = (curH * scale).roundToInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
                    if (scaled !== bitmap) {
                        bitmap.recycle()
                        bitmap = scaled
                    }
                }

                if (bitmap.height <= MAX_SINGLE_SLICE_HEIGHT_PX) {
                    val jpegBytes = compressReceiptJpeg(bitmap)
                    totalBytes += jpegBytes.size
                    savedPreviewPath = saveReceiptPreviewFile(jpegBytes)
                    parts += PreparedMediaPart(
                        base64Data = Base64.encodeToString(jpegBytes, Base64.NO_WRAP),
                        mimeType = "image/jpeg"
                    )
                } else {
                    // Ilgas čekis (> 2400 px): dalijame į 2–3 vertikalias dalis su 80 px persidengimu
                    val fullH = bitmap.height
                    val effectiveStep = TARGET_SLICE_HEIGHT_PX - SLICE_OVERLAP_PX
                    val sliceCount = ceil((fullH - SLICE_OVERLAP_PX).toDouble() / effectiveStep.toDouble())
                        .toInt()
                        .coerceIn(2, MAX_VERTICAL_SLICES)
                    val baseChunkH = ceil((fullH + (sliceCount - 1) * SLICE_OVERLAP_PX).toDouble() / sliceCount.toDouble())
                        .toInt()

                    for (i in 0 until sliceCount) {
                        val yStart = (i * (baseChunkH - SLICE_OVERLAP_PX)).coerceIn(0, fullH - 1)
                        val yEnd = if (i == sliceCount - 1) fullH else min(fullH, yStart + baseChunkH)
                        val sliceH = (yEnd - yStart).coerceAtLeast(1)

                        val sliceBmp = Bitmap.createBitmap(bitmap, 0, yStart, bitmap.width, sliceH)
                        val jpegBytes = try {
                            compressReceiptJpeg(sliceBmp)
                        } finally {
                            if (!sliceBmp.isRecycled) sliceBmp.recycle()
                        }
                        totalBytes += jpegBytes.size
                        if (i == 0) {
                            savedPreviewPath = saveReceiptPreviewFile(jpegBytes)
                        }
                        parts += PreparedMediaPart(
                            base64Data = Base64.encodeToString(jpegBytes, Base64.NO_WRAP),
                            mimeType = "image/jpeg"
                        )
                    }
                }
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }

            if (parts.isEmpty()) {
                throw IllegalStateException("Nepavyko paruošti čekio nuotraukos")
            }

            return PreparedReceiptInput(
                mediaParts = parts,
                savedImagePath = savedPreviewPath,
                totalSizeKb = (totalBytes / 1024).coerceAtLeast(1)
            )
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    private fun compressReceiptJpeg(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream(220 * 1024)
        bitmap.compress(Bitmap.CompressFormat.JPEG, DIGITAL_JPEG_QUALITY, out)
        return out.toByteArray()
    }

    private fun saveReceiptPreviewFile(jpegBytes: ByteArray): String {
        if (!receiptsImageDir.exists()) receiptsImageDir.mkdirs()
        val savedFile = File(receiptsImageDir, "cekis_${System.currentTimeMillis()}.jpg")
        FileOutputStream(savedFile).use { it.write(jpegBytes) }
        return savedFile.absolutePath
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
        private const val MAX_PDF_BYTES = 15 * 1024 * 1024L
        private const val NATIVE_PDF_MAX_BYTES = 5 * 1024 * 1024L
        private const val MAX_RENDERED_PDF_PAGES = 4
        private const val MAX_RECEIPT_WIDTH_PX = 1024
        private const val MAX_LANDSCAPE_WIDTH_PX = 1400
        private const val MAX_SINGLE_SLICE_HEIGHT_PX = 2400
        private const val TARGET_SLICE_HEIGHT_PX = 2000
        private const val SLICE_OVERLAP_PX = 80
        private const val MAX_VERTICAL_SLICES = 5
        private const val MAX_DECODE_PIXELS = 6_000_000L
        private const val DIGITAL_JPEG_QUALITY = 78
    }
}
