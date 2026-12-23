package lt.cekiukas.app.data.backup

import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import lt.cekiukas.app.data.local.CekiukasDatabase
import lt.cekiukas.app.data.local.IncomeEntity
import lt.cekiukas.app.data.local.ReceiptEntity
import lt.cekiukas.app.data.local.ReceiptItemEntity
import lt.cekiukas.app.data.model.CategoryCatalog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------- CSV importo modeliai ----------

data class CsvColumnMapping(
    val dateCol: Int = -1,
    val amountCol: Int = -1,
    val nameCol: Int = -1,
    val categoryCol: Int = -1,
    val typeCol: Int = -1,
    val notesCol: Int = -1
)

data class ParsedCsvTable(
    val delimiter: Char,
    val headers: List<String>,
    val rows: List<List<String>>,
    val suggestedMapping: CsvColumnMapping
)

// ---------- Lankstaus JSON / CSV bendras importo įrašas ----------

data class ImportedItemRecord(
    val name: String,
    val price: Double,
    val quantity: Double = 1.0,
    val category: String = CategoryCatalog.KITA,
    val subcategory: String = "Kita"
)

data class ImportedTransactionRecord(
    val dateIso: String,
    val isIncome: Boolean,
    val titleOrStore: String,
    val amount: Double,
    val category: String,
    val notes: String = "",
    val items: List<ImportedItemRecord> = emptyList()
)

sealed class ExternalFileInspection {
    data class NativeCekiukasBackup(
        val backupPackage: ParsedBackupPackage,
        val summary: BackupSummary
    ) : ExternalFileInspection()

    data class CsvReadyForMapping(
        val table: ParsedCsvTable
    ) : ExternalFileInspection()

    data class ForeignJsonReady(
        val records: List<ImportedTransactionRecord>
    ) : ExternalFileInspection()

    data class Unrecognized(
        val message: String
    ) : ExternalFileInspection()
}

data class ExternalImportReport(
    val receiptsAdded: Int,
    val incomesAdded: Int,
    val duplicatesSkipped: Int,
    val invalidRowsSkipped: Int
)

class ExternalImportParser(
    private val backupExportService: BackupExportService,
    private val database: CekiukasDatabase
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun inspectFile(uri: Uri): ExternalFileInspection = withContext(Dispatchers.IO) {
        // 0) Patikriname, ar tai „Čekiuko“ .zip atsarginė kopija
        if (backupExportService.isZipUri(uri)) {
            return@withContext backupExportService.parseCekiukasBackupFromUri(uri).fold(
                onSuccess = { pkg ->
                    ExternalFileInspection.NativeCekiukasBackup(
                        backupPackage = pkg,
                        summary = backupExportService.summarizeBackup(pkg)
                    )
                },
                onFailure = { err ->
                    ExternalFileInspection.Unrecognized(
                        err.localizedMessage ?: "Nepavyko nuskaityti ZIP archyvo."
                    )
                }
            )
        }

        val raw = try {
            backupExportService.readTextFromUri(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext ExternalFileInspection.Unrecognized(
                "Nepavyko perskaityti pasirinkto failo: ${e.localizedMessage ?: "nežinoma klaida"}"
            )
        }

        val cleaned = raw.removePrefix("\uFEFF").trim()
        if (cleaned.isBlank()) {
            return@withContext ExternalFileInspection.Unrecognized("Pasirinktas failas yra tuščias.")
        }

        // 1) Native Cekiukas JSON backup?
        backupExportService.parseCekiukasBackupText(cleaned)?.let { nativeBackup ->
            val pkg = ParsedBackupPackage(backup = nativeBackup, isZipArchive = false)
            return@withContext ExternalFileInspection.NativeCekiukasBackup(
                backupPackage = pkg,
                summary = backupExportService.summarizeBackup(pkg)
            )
        }

        // 2) Foreign-app JSON?
        if (cleaned.startsWith("{") || cleaned.startsWith("[")) {
            val records = parseForeignJson(cleaned)
            return@withContext if (records.isNotEmpty()) {
                ExternalFileInspection.ForeignJsonReady(records)
            } else {
                ExternalFileInspection.Unrecognized(
                    "JSON faile nepavyko atpažinti čekių ar išlaidų įrašų.\n\n" +
                        "Tikimasi JSON masyvo arba objekto su sąrašu (pvz., „receipts“, „transactions“, „expenses“, „items“), kur kiekvienas įrašas turi bent sumą („amount“ / „total“ / „sum“) ir datą („date“ / „timestamp“) arba pavadinimą („store“ / „merchant“ / „description“)."
                )
            }
        }

        // 3) CSV file (Excel / bank / other budget app)
        val csvTable = parseCsv(cleaned)
        if (csvTable == null || csvTable.headers.isEmpty() || csvTable.rows.isEmpty()) {
            return@withContext ExternalFileInspection.Unrecognized(
                "Nepavyko atpažinti CSV struktūros.\n\n" +
                    "Įsitikinkite, kad failas yra UTF-8 koduotės CSV su stulpelių antraštėmis (pvz., Data; Suma; Parduotuvė; Kategorija), atskirtas kabliataškiu (;) arba kableliu (,)."
            )
        }

        ExternalFileInspection.CsvReadyForMapping(csvTable)
    }

    // ---------- CSV analizė ----------

    fun parseCsv(cleanedText: String): ParsedCsvTable? {
        val rawLines = cleanedText.lines().filter { it.isNotBlank() }
        if (rawLines.size < 2) return null

        val delimiter = detectDelimiter(rawLines.take(10))
        val parsedLines = parseCsvRecords(cleanedText, delimiter).filter { row ->
            row.any { it.isNotBlank() }
        }
        if (parsedLines.size < 2) return null

        val headers = parsedLines.first().mapIndexed { idx, h ->
            h.trim().ifBlank { "Stulpelis ${idx + 1}" }
        }
        val dataRows = parsedLines.drop(1)
        val mapping = suggestCsvMapping(headers)

        return ParsedCsvTable(
            delimiter = delimiter,
            headers = headers,
            rows = dataRows,
            suggestedMapping = mapping
        )
    }

    fun convertCsvWithMapping(
        table: ParsedCsvTable,
        mapping: CsvColumnMapping
    ): Pair<List<ImportedTransactionRecord>, Int> {
        val records = mutableListOf<ImportedTransactionRecord>()
        var invalidCount = 0

        // Jei tipo stulpelio nėra, patikriname ar CSV turi tiek teigiamų, tiek neigiamų sumų (pvz. banko išrašas)
        val hasMixedSigns = if (mapping.typeCol < 0) {
            var hasPos = false
            var hasNeg = false
            for (row in table.rows) {
                val amt = parseFlexibleNumber(row.getOrNull(mapping.amountCol)?.trim().orEmpty()) ?: continue
                if (amt > 0.0) hasPos = true else if (amt < 0.0) hasNeg = true
                if (hasPos && hasNeg) break
            }
            hasPos && hasNeg
        } else {
            false
        }

        for (row in table.rows) {
            val rawAmount = row.getOrNull(mapping.amountCol)?.trim().orEmpty()
            val signedAmount = parseFlexibleNumber(rawAmount)
            if (signedAmount == null || signedAmount == 0.0) {
                invalidCount++
                continue
            }

            val rawDate = row.getOrNull(mapping.dateCol)?.trim().orEmpty()
            val dateIso = parseFlexibleDate(rawDate) ?: LocalDate.now().toString()

            val rawType = row.getOrNull(mapping.typeCol)?.trim()?.lowercase().orEmpty()
            val isIncome = when {
                rawType.contains("pajam") || rawType.contains("income") || rawType == "credit" || rawType == "+" -> true
                rawType.contains("išlaid") || rawType.contains("islaid") || rawType.contains("expense") || rawType == "debit" || rawType == "-" -> false
                hasMixedSigns -> signedAmount > 0.0
                else -> false
            }

            val absAmount = round2(abs(signedAmount))
            val title = row.getOrNull(mapping.nameCol)?.trim()?.ifBlank { null }
                ?: if (isIncome) "Pajamos" else "Importuota išlaida"

            val rawCat = row.getOrNull(mapping.categoryCol)?.trim().orEmpty()
            val normalizedCat = if (rawCat.isNotBlank()) CategoryCatalog.normalizeCategory(rawCat) else CategoryCatalog.KITA
            val notes = row.getOrNull(mapping.notesCol)?.trim().orEmpty()

            records.add(
                ImportedTransactionRecord(
                    dateIso = dateIso,
                    isIncome = isIncome,
                    titleOrStore = title,
                    amount = absAmount,
                    category = normalizedCat,
                    notes = notes
                )
            )
        }
        return records to invalidCount
    }

    // ---------- Importavimas į Room DB (tik sujungiant, neištrinant esamų) ----------

    suspend fun importRecordsMerging(
        records: List<ImportedTransactionRecord>,
        invalidRowsSkipped: Int = 0
    ): Result<ExternalImportReport> = withContext(Dispatchers.IO) {
        try {
            var receiptsAdded = 0
            var incomesAdded = 0
            var duplicatesSkipped = 0

            database.withTransaction {
                val receiptDao = database.receiptDao()
                val incomeDao = database.incomeDao()

                val existingReceiptKeys = receiptDao.getAllReceiptsWithItems()
                    .map { BackupExportService.receiptDedupKey(it.receipt.dateIso, it.receipt.totalAmount, it.receipt.storeName) }
                    .toMutableSet()

                val existingIncomeKeys = incomeDao.getAll()
                    .map { BackupExportService.receiptDedupKey(it.dateIso, it.amount, it.title) }
                    .toMutableSet()

                for (rec in records) {
                    if (rec.isIncome) {
                        val key = BackupExportService.receiptDedupKey(rec.dateIso, rec.amount, rec.titleOrStore)
                        if (key in existingIncomeKeys) {
                            duplicatesSkipped++
                        } else {
                            incomeDao.insert(
                                IncomeEntity(
                                    title = rec.titleOrStore,
                                    amount = round2(rec.amount),
                                    dateIso = rec.dateIso
                                )
                            )
                            existingIncomeKeys.add(key)
                            incomesAdded++
                        }
                    } else {
                        val key = BackupExportService.receiptDedupKey(rec.dateIso, rec.amount, rec.titleOrStore)
                        if (key in existingReceiptKeys) {
                            duplicatesSkipped++
                        } else {
                            val entity = ReceiptEntity(
                                storeName = rec.titleOrStore,
                                dateIso = rec.dateIso,
                                totalAmount = round2(rec.amount)
                            )
                            val items = if (rec.items.isNotEmpty()) {
                                rec.items.map { it ->
                                    val cat = CategoryCatalog.normalizeCategory(it.category)
                                    ReceiptItemEntity(
                                        name = it.name.trim().ifBlank { rec.titleOrStore },
                                        price = round2(it.price),
                                        quantity = if (it.quantity > 0.0) it.quantity else 1.0,
                                        category = cat,
                                        subcategory = it.subcategory.trim().ifBlank { CategoryCatalog.defaultSubcategoryFor(cat) }
                                    )
                                }
                            } else {
                                val cat = CategoryCatalog.normalizeCategory(rec.category)
                                listOf(
                                    ReceiptItemEntity(
                                        name = rec.notes.ifBlank { rec.titleOrStore },
                                        price = round2(rec.amount),
                                        quantity = 1.0,
                                        category = cat,
                                        subcategory = CategoryCatalog.defaultSubcategoryFor(cat)
                                    )
                                )
                            }
                            receiptDao.saveReceiptWithItems(entity, items)
                            existingReceiptKeys.add(key)
                            receiptsAdded++
                        }
                    }
                }
            }

            Result.success(
                ExternalImportReport(
                    receiptsAdded = receiptsAdded,
                    incomesAdded = incomesAdded,
                    duplicatesSkipped = duplicatesSkipped,
                    invalidRowsSkipped = invalidRowsSkipped
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    // ---------- Lankstus kitos programėlės JSON parseris ----------

    private fun parseForeignJson(cleanedJson: String): List<ImportedTransactionRecord> {
        val root = runCatching { json.parseToJsonElement(cleanedJson) }.getOrNull() ?: return emptyList()
        val candidateArrays = mutableListOf<JsonArray>()

        when (root) {
            is JsonArray -> candidateArrays.add(root)
            is JsonObject -> {
                val priorityKeys = listOf("receipts", "transactions", "expenses", "records", "entries", "data", "items", "incomes")
                for (key in priorityKeys) {
                    val el = root.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value
                    if (el is JsonArray) candidateArrays.add(el)
                }
                if (candidateArrays.isEmpty()) {
                    root.values.filterIsInstance<JsonArray>().forEach { candidateArrays.add(it) }
                }
            }
            else -> return emptyList()
        }

        val parsed = mutableListOf<ImportedTransactionRecord>()
        for (arr in candidateArrays) {
            for (el in arr) {
                val obj = el as? JsonObject ?: continue
                parseForeignObject(obj)?.let { parsed.add(it) }
            }
        }
        return parsed
    }

    private fun parseForeignObject(obj: JsonObject): ImportedTransactionRecord? {
        val rawAmount = findDouble(obj, listOf("totalAmount", "total", "amount", "sum", "price", "value", "suma", "kaina"))
        val rawStore = findString(obj, listOf("storeName", "store", "shop", "merchant", "vendor", "payee", "title", "name", "description", "parduotuve", "pavadinimas"))
        val rawDate = findStringOrLong(obj, listOf("dateIso", "date", "purchaseDate", "timestamp", "createdAt", "time", "data"))
        val rawCat = findString(obj, listOf("category", "categoryName", "group", "kategorija"))
        val rawType = findString(obj, listOf("type", "kind", "tipas"))?.lowercase().orEmpty()
        val rawNotes = findString(obj, listOf("notes", "note", "memo", "comment", "pastabos")).orEmpty()

        val nestedItems = extractNestedItems(obj, rawCat)
        val resolvedAmount = rawAmount ?: nestedItems.sumOf { it.price }.takeIf { it > 0.0 }
        if (resolvedAmount == null || resolvedAmount == 0.0) return null

        val isIncome = rawType.contains("income") || rawType.contains("pajam") || rawType == "credit"
        val dateIso = rawDate?.let(::parseFlexibleDate) ?: LocalDate.now().toString()
        val store = rawStore?.trim()?.ifBlank { null } ?: if (isIncome) "Pajamos" else "Importuota išlaida"
        val category = rawCat?.let(CategoryCatalog::normalizeCategory)
            ?: nestedItems.firstOrNull()?.category
            ?: CategoryCatalog.KITA

        return ImportedTransactionRecord(
            dateIso = dateIso,
            isIncome = isIncome,
            titleOrStore = store,
            amount = round2(abs(resolvedAmount)),
            category = category,
            notes = rawNotes,
            items = nestedItems
        )
    }

    private fun extractNestedItems(obj: JsonObject, fallbackCategory: String?): List<ImportedItemRecord> {
        val arr = listOf("items", "products", "lines", "prekes")
            .firstNotNullOfOrNull { key ->
                obj.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value as? JsonArray
            } ?: return emptyList()

        return arr.mapNotNull { el ->
            val itemObj = el as? JsonObject ?: return@mapNotNull null
            val name = findString(itemObj, listOf("name", "title", "product", "description", "pavadinimas")) ?: return@mapNotNull null
            val price = findDouble(itemObj, listOf("price", "total", "amount", "sum", "kaina", "suma")) ?: return@mapNotNull null
            val qty = findDouble(itemObj, listOf("quantity", "qty", "count", "kiekis")) ?: 1.0
            val catRaw = findString(itemObj, listOf("category", "kategorija")) ?: fallbackCategory
            val cat = catRaw?.let(CategoryCatalog::normalizeCategory) ?: CategoryCatalog.KITA
            val sub = findString(itemObj, listOf("subcategory", "subCategory", "subkategorija"))
                ?: CategoryCatalog.defaultSubcategoryFor(cat)
            ImportedItemRecord(
                name = name.trim(),
                price = round2(abs(price)),
                quantity = if (qty > 0.0) qty else 1.0,
                category = cat,
                subcategory = sub
            )
        }
    }

    private fun findString(obj: JsonObject, keys: List<String>): String? {
        for (k in keys) {
            val v = obj.entries.firstOrNull { it.key.equals(k, ignoreCase = true) }?.value
            val prim = v as? JsonPrimitive ?: continue
            val str = prim.contentOrNull?.trim()
            if (!str.isNullOrEmpty()) return str
        }
        return null
    }

    private fun findStringOrLong(obj: JsonObject, keys: List<String>): String? {
        for (k in keys) {
            val v = obj.entries.firstOrNull { it.key.equals(k, ignoreCase = true) }?.value
            val prim = v as? JsonPrimitive ?: continue
            prim.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
            prim.longOrNull?.let { return it.toString() }
        }
        return null
    }

    private fun findDouble(obj: JsonObject, keys: List<String>): Double? {
        for (k in keys) {
            val v = obj.entries.firstOrNull { it.key.equals(k, ignoreCase = true) }?.value
            val prim = v as? JsonPrimitive ?: continue
            prim.doubleOrNull?.let { return it }
            prim.contentOrNull?.let(::parseFlexibleNumber)?.let { return it }
        }
        return null
    }

    // ---------- CSV ir datų/skaičių pagalbinės funkcijos ----------

    private fun detectDelimiter(sampleLines: List<String>): Char {
        val candidates = listOf(';', ',', '\t')
        return candidates.maxByOrNull { delim ->
            sampleLines.sumOf { line -> countOutsideQuotes(line, delim) }
        }?.takeIf { delim ->
            sampleLines.first().let { countOutsideQuotes(it, delim) } > 0
        } ?: ';'
    }

    private fun countOutsideQuotes(line: String, target: Char): Int {
        var inQuotes = false
        var count = 0
        for (ch in line) {
            if (ch == '"') inQuotes = !inQuotes
            else if (ch == target && !inQuotes) count++
        }
        return count
    }

    private fun parseCsvRecords(text: String, delimiter: Char): List<List<String>> {
        val result = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    delimiter -> {
                        currentRow.add(cell.toString().trim())
                        cell.clear()
                    }
                    '\r' -> { /* skip CR */ }
                    '\n' -> {
                        currentRow.add(cell.toString().trim())
                        cell.clear()
                        result.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString().trim())
            result.add(currentRow.toList())
        }
        return result
    }

    private fun suggestCsvMapping(headers: List<String>): CsvColumnMapping {
        val lower = headers.map { it.lowercase() }
        fun findIndex(vararg keywords: String): Int =
            lower.indexOfFirst { h -> keywords.any { kw -> h.contains(kw) } }

        val dateIdx = findIndex("data", "date", "laikas", "time", "created")
        val amountIdx = findIndex("suma", "amount", "total", "kaina", "price", "sum", "vertė", "value")
        val nameIdx = findIndex("parduotuv", "pavadinim", "merchant", "store", "shop", "description", "title", "payee", "vendor", "aprašym")
        val catIdx = findIndex("kategorij", "category", "group", "grup")
        val typeIdx = findIndex("tipas", "type", "kind", "kryptis")
        val notesIdx = findIndex("pastab", "prek", "notes", "note", "items", "memo", "comment")

        return CsvColumnMapping(
            dateCol = dateIdx,
            amountCol = amountIdx,
            nameCol = nameIdx,
            categoryCol = catIdx,
            typeCol = typeIdx,
            notesCol = notesIdx
        )
    }

    private fun parseFlexibleNumber(raw: String): Double? {
        val cleaned = raw
            .replace("€", "")
            .replace("EUR", "", ignoreCase = true)
            .replace("\u00A0", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isBlank()) return null

        // Handle both "1.234,56" and "1,234.56" and "12,34"
        val normalized = when {
            cleaned.contains(',') && cleaned.contains('.') -> {
                if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                    cleaned.replace(".", "").replace(',', '.')
                } else {
                    cleaned.replace(",", "")
                }
            }
            cleaned.contains(',') -> cleaned.replace(',', '.')
            else -> cleaned
        }
        return normalized.toDoubleOrNull()
    }

    private fun parseFlexibleDate(raw: String): String? {
        val s = raw.trim()
        if (s.isBlank()) return null

        // ISO YYYY-MM-DD prefix
        Regex("""(\d{4}-\d{2}-\d{2})""").find(s)?.groupValues?.get(1)?.let { iso ->
            runCatching { return LocalDate.parse(iso).toString() }
        }

        // Epoch millis / seconds
        s.toLongOrNull()?.let { num ->
            val millis = if (num > 10_000_000_000L) num else num * 1000L
            runCatching {
                return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toString()
            }
        }

        val patterns = listOf(
            "dd.MM.yyyy",
            "dd/MM/yyyy",
            "yyyy.MM.dd",
            "yyyy/MM/dd",
            "MM/dd/yyyy",
            "d.M.yyyy"
        )
        val dateToken = s.substringBefore(' ').substringBefore('T')
        for (p in patterns) {
            runCatching {
                return LocalDate.parse(dateToken, DateTimeFormatter.ofPattern(p)).toString()
            }
        }
        return null
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
}
