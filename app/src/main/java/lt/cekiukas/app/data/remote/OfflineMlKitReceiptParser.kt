package lt.cekiukas.app.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.model.ProductDictionary
import lt.cekiukas.app.data.model.ProductPriceNormalizer
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 3 pakopos 100 % autonominis (Offline) ML Kit + lietuviškų čekių erdvinis X/Y parseris.
 * Veikia be interneto ir be jokių DI API raktų, palaiko tiek nuotraukas, tiek PDF failus.
 */
class OfflineMlKitReceiptParser(
    private val context: Context,
    private val receiptsImageDir: File
) {
    private data class SpatialFragment(
        val text: String,
        val box: Rect
    ) {
        val centerY: Float get() = (box.top + box.bottom) / 2f
        val height: Float get() = (box.bottom - box.top).coerceAtLeast(10).toFloat()
        val left: Int get() = box.left
    }

    private data class SpatialRow(
        val fragments: MutableList<SpatialFragment>
    ) {
        val avgCenterY: Float get() = fragments.map { it.centerY }.average().toFloat()
        val avgHeight: Float get() = fragments.map { it.height }.average().toFloat()

        fun joinedText(): String = fragments
            .sortedBy { it.left }
            .joinToString(" ") { it.text.trim() }
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    suspend fun parseReceipts(
        uris: List<Uri>,
        onProgress: (String) -> Unit = {}
    ): Result<ReceiptDraft> = withContext(Dispatchers.IO) {
        runCatching {
            if (uris.isEmpty()) error("Nepasirinkta nė viena čekio nuotrauka.")
            onProgress("Nuskaitoma autonomiškai (Offline OCR)…")

            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val allLogicalLines = mutableListOf<String>()
            var savedPreviewPath: String? = null

            try {
                uris.take(4).forEachIndexed { uriIdx, uri ->
                    val bitmaps = loadOrientedBitmaps(uri)
                    try {
                        bitmaps.forEachIndexed { pageIdx, bmp ->
                            if (savedPreviewPath == null && uriIdx == 0 && pageIdx == 0) {
                                savedPreviewPath = savePreviewBitmap(bmp)
                            }
                            val mlText = recognizeBitmap(recognizer, bmp)
                            val pageLines = reconstructSpatialLines(mlText)
                            allLogicalLines.addAll(pageLines)
                        }
                    } finally {
                        bitmaps.forEach { if (!it.isRecycled) it.recycle() }
                    }
                }
            } finally {
                runCatching { recognizer.close() }
            }

            // Nuimame paprastus persidengiančių dalių dublikatus iš eilės
            val dedupedLines = deduplicateAdjacentOverlap(allLogicalLines)
            parseSpatialLithuanianReceipt(
                lines = dedupedLines,
                savedImagePath = savedPreviewPath
            )
        }
    }

    private suspend fun recognizeBitmap(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        bitmap: Bitmap
    ): Text = suspendCancellableCoroutine { cont ->
        val input = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(input)
            .addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }
            .addOnFailureListener { err ->
                if (cont.isActive) cont.resumeWithException(err)
            }
    }

    /**
     * Erdvinis X/Y sujungimo algoritmas:
     * 1) Iš ML Kit TextBlock -> Line paima tekstą ir boundingBox.
     * 2) Sugrupuoja į logines eilutes pagal Y centro koordinatę (~50 % eilutės aukščio paklaida).
     * 3) Kiekvienos eilutės viduje surikiuoja fragmentus pagal X (left) iš kairės į dešinę.
     */
    private fun reconstructSpatialLines(mlText: Text): List<String> {
        val fragments = mutableListOf<SpatialFragment>()
        mlText.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                val text = line.text.trim()
                val box = line.boundingBox
                if (text.isNotBlank() && box != null) {
                    fragments += SpatialFragment(text = text, box = box)
                }
            }
        }
        if (fragments.isEmpty()) {
            return mlText.text
                .lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }

        val sortedByY = fragments.sortedWith(compareBy<SpatialFragment> { it.centerY }.thenBy { it.left })
        val rows = mutableListOf<SpatialRow>()

        for (frag in sortedByY) {
            val matchingRow = rows.minByOrNull { row ->
                val diffY = abs(frag.centerY - row.avgCenterY)
                val tolerance = max(row.avgHeight, frag.height) * 0.50f
                if (diffY <= tolerance) diffY else Float.MAX_VALUE
            }
            val matchedTolerance = matchingRow?.let { max(it.avgHeight, frag.height) * 0.50f } ?: -1f
            if (matchingRow != null && abs(frag.centerY - matchingRow.avgCenterY) <= matchedTolerance) {
                matchingRow.fragments += frag
            } else {
                rows += SpatialRow(mutableListOf(frag))
            }
        }

        return rows
            .sortedBy { it.avgCenterY }
            .map { it.joinedText() }
            .filter { it.isNotBlank() }
    }

    private fun deduplicateAdjacentOverlap(lines: List<String>): List<String> {
        if (lines.size <= 1) return lines
        val out = mutableListOf<String>()
        for (line in lines) {
            val norm = line.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
            if (out.isNotEmpty()) {
                val prevNorm = out.last().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
                if (norm == prevNorm) continue
            }
            out += line
        }
        return out
    }

    internal fun parseSpatialLithuanianReceipt(
        lines: List<String>,
        savedImagePath: String?
    ): ReceiptDraft {
        val storeMatch = detectStore(lines)
        val storeName = storeMatch.first
        val storeDefaultCategory = storeMatch.second
        val dateIso = detectDateIso(lines)

        var detectedTotal: Double? = null
        var discountSaved = 0.0
        var explicitTotalDiscount: Double? = null
        var loyaltyUsed = 0.0
        var loyaltyEarned = 0.0
        var depositAmount = 0.0

        val parsedItems = mutableListOf<ReceiptItemDraft>()
        var pendingQuantity: Double? = null
        var pendingNameOnly: String? = null
        var reachedFooterSummary = false

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.length < 2) continue
            val upper = line.uppercase(Locale.forLanguageTag("lt-LT"))

            // 1. PVM / tarpinės mokesčių ar tarnybinės eilutės – ignoruojame
            if (isTechnicalOrVatLine(upper)) {
                pendingNameOnly = null
                continue
            }

            // 2. Bendra nuolaidų santraukos eilutė („SUTAUPĖTE“, „BENDRA NUOLAIDA“)
            if (isSummaryDiscountLine(upper)) {
                val amt = extractTrailingAmount(line)?.let { abs(it) }
                if (amt != null && amt in 0.01..9999.0) {
                    explicitTotalDiscount = max(explicitTotalDiscount ?: 0.0, amt)
                }
                continue
            }

            // 3. Sukaupti lojalumo pinigai
            if (isLoyaltyEarnedLine(upper)) {
                val amt = extractTrailingAmount(line)?.let { abs(it) }
                if (amt != null && amt in 0.01..500.0) {
                    loyaltyEarned = round2(loyaltyEarned + amt)
                }
                continue
            }

            // 4. Panaudoti lojalumo pinigai
            if (isLoyaltyUsedLine(upper)) {
                val amt = extractTrailingAmount(line)?.let { abs(it) }
                if (amt != null && amt in 0.01..5000.0) {
                    loyaltyUsed = round2(loyaltyUsed + amt)
                }
                continue
            }

            // 5. Galutinė mokėtina suma („MOKĖTI“, „IŠ VISO“, „VISO“, „SUMA“, „KORTELĖ“, „GRYNIEJI“)
            if (isFinalTotalLine(upper)) {
                val amt = extractTrailingAmount(line)
                if (amt != null && amt > 0.0) {
                    detectedTotal = round2(amt)
                    reachedFooterSummary = true
                }
                pendingQuantity = null
                pendingNameOnly = null
                continue
            }

            if (reachedFooterSummary) {
                // Po galutinės sumos ieškome tik galimų nuolaidų/lojalumo (jau apdorota aukščiau), prekių nebepridedame
                continue
            }

            // 6. Kiekio eilutė („2 x 1,49“, „0,542 kg x 3,99“)
            val qtyFromStandalone = extractStandaloneQuantityLine(line)
            if (qtyFromStandalone != null) {
                val (qty, lineTotalIfPresent) = qtyFromStandalone
                if (lineTotalIfPresent != null && !pendingNameOnly.isNullOrBlank()) {
                    val itemName = pendingNameOnly!!
                    pendingNameOnly = null
                    pendingQuantity = null
                    appendParsedItemOrDeposit(
                        rawName = itemName,
                        price = lineTotalIfPresent,
                        quantity = qty,
                        storeDefaultCategory = storeDefaultCategory,
                        items = parsedItems,
                        onDeposit = { depositAmount = round2(depositAmount + it) }
                    )
                } else {
                    pendingQuantity = qty
                }
                continue
            }

            // 7. Nuolaidos eilutė (neigiama kaina arba raktinis žodis „NUOLAIDA“/„AKCIJA“/„AČIŪ“/„LIDL PLUS“)
            val trailingAmt = extractTrailingAmount(line)
            if (isDiscountItemLine(upper, trailingAmt)) {
                val discAbs = abs(trailingAmt ?: 0.0)
                if (discAbs in 0.01..9999.0) {
                    discountSaved = round2(discountSaved + discAbs)
                    // Atimame nuolaidą iš paskutinės prekės kainos, kad suma atitiktų faktiškai sumokėtą
                    if (parsedItems.isNotEmpty()) {
                        val lastIdx = parsedItems.lastIndex
                        val prev = parsedItems[lastIdx]
                        if (prev.price >= discAbs) {
                            val newPrice = round2((prev.price - discAbs).coerceAtLeast(0.0))
                            val reNorm = ProductPriceNormalizer.resolve(
                                rawName = prev.name,
                                linePrice = newPrice,
                                quantity = prev.quantity
                            )
                            parsedItems[lastIdx] = prev.copy(
                                price = newPrice,
                                normalizedPrice = reNorm.normalizedPrice
                            )
                        }
                    }
                }
                pendingQuantity = null
                pendingNameOnly = null
                continue
            }

            // 8. Įprasta prekės eilutė su kaina dešinėje
            if (trailingAmt != null && trailingAmt > 0.0 && trailingAmt < 50000.0) {
                val (cleanedName, inlineQty) = stripTrailingPriceAndExtractQty(line)
                val finalName = when {
                    cleanedName.length >= 2 && cleanedName.any { it.isLetter() } -> cleanedName
                    !pendingNameOnly.isNullOrBlank() -> pendingNameOnly!!
                    else -> ""
                }
                val qty = inlineQty ?: pendingQuantity ?: 1.0
                pendingQuantity = null
                pendingNameOnly = null

                if (finalName.length >= 2 && !isStoreHeaderOrAddressLine(finalName.uppercase(Locale.forLanguageTag("lt-LT")))) {
                    appendParsedItemOrDeposit(
                        rawName = finalName,
                        price = round2(trailingAmt),
                        quantity = qty,
                        storeDefaultCategory = storeDefaultCategory,
                        items = parsedItems,
                        onDeposit = { depositAmount = round2(depositAmount + it) }
                    )
                }
                continue
            }

            // 9. Eilutė be kainos – gali būti prekės pavadinimas, po kurio eis kiekio/kainos eilutė
            if (line.length in 3..64 &&
                line.any { it.isLetter() } &&
                !isStoreHeaderOrAddressLine(upper)
            ) {
                pendingNameOnly = line
            }
        }

        val finalDiscountSaved = round2(max(discountSaved, explicitTotalDiscount ?: 0.0))
        val itemsSum = round2(parsedItems.sumOf { it.price } + depositAmount)
        val finalTotal = when {
            detectedTotal != null && detectedTotal > 0.0 -> detectedTotal
            itemsSum > 0.0 -> itemsSum
            else -> 0.0
        }

        val finalItems = if (parsedItems.isEmpty() && finalTotal > 0.0) {
            listOf(
                ReceiptItemDraft(
                    name = storeName,
                    price = finalTotal,
                    quantity = 1.0,
                    category = storeDefaultCategory,
                    subcategory = CategoryCatalog.defaultSubcategoryFor(storeDefaultCategory)
                )
            )
        } else {
            parsedItems
        }

        val primaryCategory = finalItems
            .groupBy { it.category }
            .maxByOrNull { (_, grp) -> grp.sumOf { it.price } }
            ?.key
            ?: storeDefaultCategory

        return ReceiptDraft(
            storeName = storeName,
            dateIso = dateIso,
            totalAmount = finalTotal,
            discountSaved = finalDiscountSaved,
            loyaltyUsed = round2(loyaltyUsed),
            loyaltyEarned = round2(loyaltyEarned),
            depositAmount = round2(depositAmount),
            primaryCategory = primaryCategory,
            imagePath = savedImagePath,
            scanEngineLabel = OFFLINE_ENGINE_LABEL,
            isOfflineScan = true,
            items = finalItems
        )
    }

    private fun appendParsedItemOrDeposit(
        rawName: String,
        price: Double,
        quantity: Double,
        storeDefaultCategory: String,
        items: MutableList<ReceiptItemDraft>,
        onDeposit: (Double) -> Unit
    ) {
        val cleanName = rawName
            .replace(Regex("""^\d{1,2}[.)]\s+"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleanName.length < 2) return

        if (isDepositItem(cleanName, price, quantity)) {
            onDeposit(price)
            return
        }

        val (category, subcategory) = classifyOfflineItem(cleanName, storeDefaultCategory)
        val normalized = ProductPriceNormalizer.resolve(
            rawName = cleanName,
            linePrice = price,
            quantity = quantity
        )

        items += ReceiptItemDraft(
            name = cleanName,
            price = round2(price),
            quantity = if (quantity > 0.0) quantity else 1.0,
            category = category,
            subcategory = subcategory,
            genericName = normalized.genericName,
            specificName = normalized.specificName,
            packageSize = normalized.packageSize,
            baseUnit = normalized.baseUnit,
            normalizedPrice = normalized.normalizedPrice
        )
    }

    private fun detectStore(lines: List<String>): Pair<String, String> {
        val topLines = lines.take(12)
        val joinedTop = topLines.joinToString(" \n ").uppercase(Locale.forLanguageTag("lt-LT"))

        for ((pattern, displayName, defaultCat) in KNOWN_LT_STORES) {
            if (joinedTop.contains(pattern)) {
                return displayName to defaultCat
            }
        }

        // Ieškome UAB / MB / AB įmonės pavadinimo viršutinėse eilutėse
        val companyRegex = Regex("""(?i)\b(UAB|MB|AB|IĮ|VŠĮ)\s+["„']?([A-ZĄČĘĖĮŠŲŪŽa-ząčęėįšųūž0-9&\-. ]{2,34})["“']?""")
        for (line in topLines) {
            val match = companyRegex.find(line)
            if (match != null) {
                val raw = match.groupValues[2].trim().trimEnd('.', ',', '"', '“', '„')
                if (raw.length >= 2) {
                    val pretty = raw.lowercase(Locale.forLanguageTag("lt-LT"))
                        .split(" ")
                        .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
                    val cat = guessCategoryByStoreName(pretty)
                    return pretty to cat
                }
            }
        }

        return "Nežinoma parduotuvė" to CategoryCatalog.MAISTAS
    }

    private fun guessCategoryByStoreName(name: String): String {
        val lower = name.lowercase(Locale.forLanguageTag("lt-LT"))
        return when {
            lower.contains("vaistin") || lower.contains("pharma") -> CategoryCatalog.SVEIKATA
            lower.contains("degal") || lower.contains("oil") || lower.contains("kuras") -> CategoryCatalog.DEGALAI
            lower.contains("auto") || lower.contains("servis") -> CategoryCatalog.AUTOMOBILIS
            lower.contains("statyb") || lower.contains("baldai") || lower.contains("senuk") -> CategoryCatalog.BUITIS
            lower.contains("kavin") || lower.contains("restoran") || lower.contains("picerij") -> CategoryCatalog.KAVINES_RESTORANAI
            else -> CategoryCatalog.MAISTAS
        }
    }

    private fun detectDateIso(lines: List<String>): String {
        val fullText = lines.joinToString("\n")
        val ymdRegex = Regex("""\b(20\d{2})[.\-/](\d{1,2})[.\-/](\d{1,2})\b""")
        ymdRegex.findAll(fullText).forEach { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@forEach
            val mo = m.groupValues[2].toIntOrNull() ?: return@forEach
            val d = m.groupValues[3].toIntOrNull() ?: return@forEach
            val parsed = runCatching { LocalDate.of(y, mo, d) }.getOrNull()
            if (parsed != null && y in 2018..2035) return parsed.toString()
        }

        val dmyRegex = Regex("""\b(\d{1,2})[.\-/](\d{1,2})[.\-/](20\d{2})\b""")
        dmyRegex.findAll(fullText).forEach { m ->
            val d = m.groupValues[1].toIntOrNull() ?: return@forEach
            val mo = m.groupValues[2].toIntOrNull() ?: return@forEach
            val y = m.groupValues[3].toIntOrNull() ?: return@forEach
            val parsed = runCatching { LocalDate.of(y, mo, d) }.getOrNull()
            if (parsed != null && y in 2018..2035) return parsed.toString()
        }

        return LocalDate.now().toString()
    }

    private fun classifyOfflineItem(name: String, storeDefaultCategory: String): Pair<String, String> {
        ProductDictionary.lookup(name)?.let { return it }
        val lower = name.lowercase(Locale.forLanguageTag("lt-LT"))
        return when {
            lower.contains("varžt") || lower.contains("varzt") || lower.contains("dažai") || lower.contains("dazai") ||
                lower.contains("grąžt") || lower.contains("įrank") || lower.contains("irank") || lower.contains("klijai") ||
                lower.contains("silikon") || lower.contains("kabel") || lower.contains("rozet") ->
                CategoryCatalog.BUITIS to "Namų apyvoka"
            lower.contains("kava ") || lower.contains("latte") || lower.contains("cappuccino") || lower.contains("pica") ->
                CategoryCatalog.MAISTAS to "Kita (maistas)"
            else -> storeDefaultCategory to CategoryCatalog.defaultSubcategoryFor(storeDefaultCategory)
        }
    }

    private fun isDepositItem(name: String, price: Double, quantity: Double): Boolean {
        val lower = name.lowercase(Locale.forLanguageTag("lt-LT"))
        val hasKw = lower.contains("užstat") ||
            lower.contains("uzstat") ||
            lower.contains("depozit") ||
            lower.contains("taromat") ||
            lower == "tara" ||
            lower.startsWith("tara ") ||
            lower.endsWith(" tara") ||
            lower.contains("taros ") ||
            lower.contains("pakuotės užst") ||
            lower.contains("pakuotes uzst")
        if (!hasKw) return false
        val unit = if (quantity > 0.0) price / quantity else price
        return abs(unit - 0.10) <= 0.02 || unit <= 0.50 || lower.contains("užstat") || lower.contains("uzstat") || lower.contains("depozit")
    }

    private fun isTechnicalOrVatLine(upper: String): Boolean {
        val blocked = listOf(
            "PVM", "BE PVM", "TARIFAS", "ĮM. K", "IM. K", "ĮMONĖS KOD", "IMONES KOD",
            "KASOS AP", "KVITAS", "KVITO NR", "DOK.", "KASININK", "GRĄŽA", "GRAZA",
            "ATIDUOTA", "TERMINAL", "AUTH", "MASTERCARD", "VISA", "CONTACTLESS", "APPROVAL",
            "AČIŪ, KAD", "ACIU, KAD", "WWW.", "HTTP", "TEL.", "EL. PAŠT", "DARBO LAIK",
            "FISKALIN", "EKA ", "KASA NR", "PARDAVĖJ", "PARDAVEJ", "STORN", "ANULIUOT",
            "PREKIŲ KIEKIS", "PREKIU KIEKIS", "EILUČIŲ", "EILUCIU"
        )
        return blocked.any { upper.contains(it) }
    }

    private fun isStoreHeaderOrAddressLine(upper: String): Boolean {
        return upper.startsWith("UAB ") ||
            upper.startsWith("MB ") ||
            upper.startsWith("AB ") ||
            upper.contains(" G. ") ||
            upper.contains(" PR. ") ||
            upper.contains(" PL. ") ||
            upper.contains("AL.") ||
            upper.startsWith("LT-") ||
            KNOWN_LT_STORES.any { (pat, _, _) -> upper == pat || upper.startsWith("$pat ") && upper.length < 22 }
    }

    private fun isFinalTotalLine(upper: String): Boolean {
        if (upper.contains("PVM") || upper.contains("NUOLAID") || upper.contains("SUTAUP") || upper.contains("GRĄŽA") || upper.contains("GRAZA")) {
            return false
        }
        return upper.contains("MOKĖTI") ||
            upper.contains("MOKETI") ||
            upper.contains("IŠ VISO") ||
            upper.contains("IS VISO") ||
            upper.startsWith("VISO") ||
            upper.contains(" VISO ") ||
            upper.contains("GALUTIN") ||
            upper.contains("BANKO KORT") ||
            upper.startsWith("KORTEL") ||
            upper.startsWith("GRYNIEJI") ||
            upper.startsWith("SUMA")
    }

    private fun isSummaryDiscountLine(upper: String): Boolean {
        return upper.contains("SUTAUPĖTE") ||
            upper.contains("SUTAUPETE") ||
            upper.contains("SUTAUPYTA") ||
            upper.contains("BENDRA NUOLAID") ||
            upper.contains("IŠ VISO NUOLAID") ||
            upper.contains("IS VISO NUOLAID") ||
            upper.contains("VISO NUOLAID")
    }

    private fun isLoyaltyEarnedLine(upper: String): Boolean {
        return (upper.contains("SUKAUPT") || upper.contains("UŽDIRBT") || upper.contains("UZDIRBT") || upper.contains("PRIDĖTA")) &&
            (upper.contains("AČIŪ") || upper.contains("ACIU") || upper.contains("LOJALUM") || upper.contains("PREMIJ") || upper.contains("RIMI") || upper.contains("TAŠK") || upper.contains("EUR"))
    }

    private fun isLoyaltyUsedLine(upper: String): Boolean {
        return (upper.contains("PANAUDOT") || upper.contains("ATSISKAITYTA")) &&
            (upper.contains("AČIŪ") || upper.contains("ACIU") || upper.contains("LOJALUM") || upper.contains("PREMIJ") || upper.contains("RIMI") || upper.contains("TAŠK"))
    }

    private fun isDiscountItemLine(upper: String, trailingAmt: Double?): Boolean {
        if (trailingAmt != null && trailingAmt < 0.0) return true
        val hasDiscountKw = upper.contains("NUOLAID") ||
            upper.contains("AKCIJ") ||
            upper.contains("LIDL PLUS") ||
            upper.contains("IKI PREMIJ") ||
            upper.contains("MANO RIMI") ||
            upper.contains("AČIŪ") ||
            upper.contains("ACIU")
        return hasDiscountKw && trailingAmt != null
    }

    private fun extractTrailingAmount(line: String): Double? {
        val m = TRAILING_PRICE_REGEX.find(line.trim()) ?: return null
        val sign = if (m.groupValues[1] == "-") -1.0 else 1.0
        val value = m.groupValues[2].replace(',', '.').toDoubleOrNull() ?: return null
        return sign * value
    }

    private fun extractStandaloneQuantityLine(line: String): Pair<Double, Double?>? {
        val m = QUANTITY_EXPR_REGEX.find(line.trim()) ?: return null
        val qty = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        if (qty <= 0.0 || qty > 500.0) return null
        // Jei eilutės pradžioje yra ilgas tekstas (prekės pavadinimas), tai inline eilutė, ne standalone
        val beforeExpr = line.substring(0, m.range.first).trim()
        if (beforeExpr.count { it.isLetter() } >= 3) return null
        val afterExpr = line.substring(m.range.last + 1).trim()
        val trailing = extractTrailingAmount(afterExpr)
        return qty to trailing?.takeIf { it > 0.0 }
    }

    private fun stripTrailingPriceAndExtractQty(line: String): Pair<String, Double?> {
        var working = line.trim()
        val priceMatch = TRAILING_PRICE_REGEX.find(working)
        if (priceMatch != null) {
            working = working.substring(0, priceMatch.range.first).trim()
        }
        var extractedQty: Double? = null
        val qtyMatch = QUANTITY_EXPR_REGEX.find(working)
        if (qtyMatch != null) {
            val q = qtyMatch.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (q != null && q > 0.0 && q <= 500.0) {
                extractedQty = q
                working = working.removeRange(qtyMatch.range).trim()
            }
        }
        working = working
            .replace(Regex("""\s+[A-Z]$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', '*', ':')
        return working to extractedQty
    }

    private fun loadOrientedBitmaps(uri: Uri): List<Bitmap> {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        val isPdf = mime == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")
        return if (isPdf) renderPdfToBitmaps(uri) else listOf(decodeOrientedImageBitmap(uri))
    }

    private fun openStream(uri: Uri): InputStream {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path ?: error("Neteisingas failo kelias")
            return FileInputStream(File(path))
        }
        return context.contentResolver.openInputStream(uri) ?: error("Nepavyko atidaryti failo")
    }

    private fun renderPdfToBitmaps(uri: Uri): List<Bitmap> {
        val tempPdf = File(context.cacheDir, "tmp_ml_pdf_${System.currentTimeMillis()}.pdf")
        val bitmaps = mutableListOf<Bitmap>()
        try {
            openStream(uri).use { input ->
                FileOutputStream(tempPdf).use { output -> input.copyTo(output, 8 * 1024) }
            }
            ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pageCount = renderer.pageCount.coerceAtMost(4)
                    for (i in 0 until pageCount) {
                        renderer.openPage(i).use { page ->
                            val targetW = 1400
                            val scale = targetW.toFloat() / page.width.coerceAtLeast(1).toFloat()
                            val targetH = (page.height * scale).roundToInt().coerceIn(1, 3600)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            canvas.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps += bmp
                        }
                    }
                }
            }
        } finally {
            runCatching { if (tempPdf.exists()) tempPdf.delete() }
        }
        if (bitmaps.isEmpty()) error("PDF faile nerasta puslapių")
        return bitmaps
    }

    private fun decodeOrientedImageBitmap(uri: Uri): Bitmap {
        val tempFile = File(context.cacheDir, "tmp_ml_img_${System.currentTimeMillis()}.img")
        try {
            openStream(uri).use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output, 8 * 1024) }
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

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var inSample = 1
            while ((maxDim / (inSample * 2)) >= 1800) {
                inSample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bmp = BitmapFactory.decodeFile(tempFile.absolutePath, opts)
                ?: error("Nepavyko dekoduoti nuotraukos")
            if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                if (rotated !== bmp) {
                    bmp.recycle()
                    bmp = rotated
                }
            }
            return bmp
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    private fun savePreviewBitmap(bitmap: Bitmap): String? = runCatching {
        if (!receiptsImageDir.exists()) receiptsImageDir.mkdirs()
        val out = ByteArrayOutputStream(200 * 1024)
        bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
        val file = File(receiptsImageDir, "cekis_offline_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { it.write(out.toByteArray()) }
        file.absolutePath
    }.getOrNull()

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    companion object {
        const val OFFLINE_ENGINE_LABEL = "Nuskaityta autonomiškai (Offline OCR) – patikrinkite sumas"

        private val TRAILING_PRICE_REGEX = Regex("""(-?)\s*(\d{1,5}[.,]\d{2})\s*(?:€|EUR)?\s*[A-Z]?\s*$""")
        private val QUANTITY_EXPR_REGEX = Regex("""(?i)(\d+(?:[.,]\d{1,3})?)\s*(?:kg|g|l|ml|vnt\.?|pak\.?)?\s*[x×*]\s*(\d+(?:[.,]\d{2,3}))""")

        private val KNOWN_LT_STORES = listOf(
            Triple("MAXIMA", "Maxima", CategoryCatalog.MAISTAS),
            Triple("LIDL", "Lidl", CategoryCatalog.MAISTAS),
            Triple("NORFA", "Norfa", CategoryCatalog.MAISTAS),
            Triple("RIMI", "Rimi", CategoryCatalog.MAISTAS),
            Triple("EXPRESS MARKET", "Express Market", CategoryCatalog.MAISTAS),
            Triple("IKI", "IKI", CategoryCatalog.MAISTAS),
            Triple("AIBĖ", "Aibė", CategoryCatalog.MAISTAS),
            Triple("AIBE", "Aibė", CategoryCatalog.MAISTAS),
            Triple("ŠILAS", "Šilas", CategoryCatalog.MAISTAS),
            Triple("SILAS", "Šilas", CategoryCatalog.MAISTAS),
            Triple("DEPO", "DEPO", CategoryCatalog.BUITIS),
            Triple("SENUKAI", "Senukai", CategoryCatalog.BUITIS),
            Triple("KESKO", "Senukai", CategoryCatalog.BUITIS),
            Triple("ERMITAŽAS", "Ermitažas", CategoryCatalog.BUITIS),
            Triple("ERMITAZAS", "Ermitažas", CategoryCatalog.BUITIS),
            Triple("CIRCLE K", "Circle K", CategoryCatalog.DEGALAI),
            Triple("VIADA", "Viada", CategoryCatalog.DEGALAI),
            Triple("ORLEN", "Orlen", CategoryCatalog.DEGALAI),
            Triple("NESTE", "Neste", CategoryCatalog.DEGALAI),
            Triple("ELESEN", "Elesen", CategoryCatalog.BUITIS),
            Triple("H&M", "H&M", CategoryCatalog.DRABUZIAI_IR_AVALYNE),
            Triple("EUROVAISTIN", "Eurovaistinė", CategoryCatalog.SVEIKATA),
            Triple("GINTARINĖ VAIST", "Gintarinė vaistinė", CategoryCatalog.SVEIKATA),
            Triple("GINTARINE VAIST", "Gintarinė vaistinė", CategoryCatalog.SVEIKATA),
            Triple("CAMELIA", "Camelia", CategoryCatalog.SVEIKATA),
            Triple("BENU", "Benu", CategoryCatalog.SVEIKATA)
        )
    }
}
