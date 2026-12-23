package lt.cekiukas.app.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import lt.cekiukas.app.BuildConfig
import lt.cekiukas.app.data.local.AppLanguage
import lt.cekiukas.app.data.local.AppThemeMode
import lt.cekiukas.app.data.local.CategoryEntity
import lt.cekiukas.app.data.local.CategoryRuleEntity
import lt.cekiukas.app.data.local.CekiukasDatabase
import lt.cekiukas.app.data.local.IncomeEntity
import lt.cekiukas.app.data.local.InflationItemEntity
import lt.cekiukas.app.data.local.ReceiptEntity
import lt.cekiukas.app.data.local.ReceiptItemEntity
import lt.cekiukas.app.data.local.RecurringEntryEntity
import lt.cekiukas.app.data.local.SafeVaultEntry
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.data.local.ShoppingListItemEntity
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.ui.resolvePrimaryCategory
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

// ---------- Čekiukas Backup Schema (v1 & v2 – pilnas suderinamumas atgal) ----------

@Serializable
data class CekiukasBackupV1(
    val schemaVersion: Int = 2,
    val app: String = "Cekiukas",
    val appVersion: String = BuildConfig.VERSION_NAME,
    val exportedAt: String = Instant.now().toString(),
    val settings: BackupSettings = BackupSettings(),
    val categories: List<BackupCategory> = emptyList(),
    val receipts: List<BackupReceipt> = emptyList(),
    val incomes: List<BackupIncome> = emptyList(),
    val recurringEntries: List<BackupRecurringEntry> = emptyList(),
    val categoryRules: List<BackupCategoryRule> = emptyList(),
    val inflationItems: List<BackupInflationItem> = emptyList(),
    val shoppingListItems: List<BackupShoppingListItem> = emptyList()
)

/**
 * SAUGUMAS: API raktai (Gemini, ChatGPT, Claude) NIEKADA neįtraukiami į šį modelį.
 */
@Serializable
data class BackupSettings(
    val periodStartDay: Int = 1,
    val includeLoyaltyInSpending: Boolean = false,
    val showBasketComposition: Boolean = true,
    val officialAnnualInflationPercent: Double? = null,
    val expectedInflationPercent: Double? = null,
    val languageCode: String = AppLanguage.SYSTEM.code,
    val themeMode: String = AppThemeMode.DARK.id,
    val notifyMonthlyOverview: Boolean = true,
    val notifyLimitThreshold: Boolean = true,
    val notifyWeeklyReminder: Boolean = false,
    val accumulatedDeposit: Double = 0.0,
    val reserveRecurringBills: Boolean = true,
    val pinnedShelfProducts: List<String> = emptyList(),
    val categoryLimits: Map<String, Double> = emptyMap(),
    val safeVaultEntries: List<BackupSafeVaultEntry> = emptyList()
)

@Serializable
data class BackupSafeVaultEntry(
    val id: String = "",
    val monthKey: String,
    val title: String,
    val amount: Double,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class BackupCategory(
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val monthlyLimit: Double? = null,
    val isSystem: Boolean = false,
    val subcategories: List<BackupSubcategory> = emptyList()
)

@Serializable
data class BackupSubcategory(
    val name: String,
    val iconKey: String,
    val colorHex: Long,
    val isSystem: Boolean = false
)

@Serializable
data class BackupReceipt(
    val storeName: String,
    val dateIso: String,
    val totalAmount: Double,
    val discountSaved: Double = 0.0,
    val loyaltyUsed: Double = 0.0,
    val loyaltyEarned: Double = 0.0,
    val depositAmount: Double = 0.0,
    val isWarranty: Boolean = false,
    val warrantyMonths: Int? = null,
    val isWithoutReceipt: Boolean = false,
    val imageArchivePath: String? = null,
    val warrantyImageArchivePath: String? = null,
    val attachmentImageArchivePath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val items: List<BackupReceiptItem> = emptyList()
)

@Serializable
data class BackupReceiptItem(
    val name: String,
    val price: Double,
    val quantity: Double = 1.0,
    val category: String,
    val subcategory: String,
    val genericName: String? = null,
    val specificName: String? = null,
    val packageSize: Double? = null,
    val baseUnit: String? = null,
    val normalizedPrice: Double? = null
)

@Serializable
data class BackupIncome(
    val title: String,
    val amount: Double,
    val dateIso: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class BackupRecurringEntry(
    val title: String,
    val amount: Double,
    val isIncome: Boolean,
    val dayOfMonth: Int,
    val category: String
)

@Serializable
data class BackupCategoryRule(
    val normalizedName: String,
    val originalName: String,
    val category: String,
    val subcategory: String
)

@Serializable
data class BackupInflationItem(
    val name: String,
    val basePrice: Double,
    val currentPrice: Double,
    val monthlyQuantity: Double = 1.0
)

@Serializable
data class BackupShoppingListItem(
    val name: String,
    val quantity: Double = 1.0,
    val estimatedPrice: Double? = null,
    val cheapestStore: String? = null,
    val isChecked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

enum class BackupRestoreMode {
    REPLACE,
    MERGE
}

enum class CsvExportType(val title: String, val subtitle: String, val filePrefix: String) {
    EXPENSES_AND_INCOMES(
        title = "Išlaidos ir pajamos",
        subtitle = "Data; Tipas; Parduotuvė/Pavadinimas; Kategorija; Suma €; Nuolaida €; Lojalumo pinigai €; Pastabos/Prekės",
        filePrefix = "cekiukas_islaidos_pajamos"
    ),
    DETAILED_ITEMS(
        title = "Detalus prekių sąrašas",
        subtitle = "Data; Parduotuvė; Kategorija; Prekė; Kiekis; Kaina €; Nuolaida €; Galutinė suma €",
        filePrefix = "cekiukas_prekes"
    )
}

data class ParsedBackupPackage(
    val backup: CekiukasBackupV1,
    val isZipArchive: Boolean,
    val stagedImagesDir: File? = null,
    val imageEntryCount: Int = 0
)

data class BackupSummary(
    val schemaVersion: Int,
    val exportedAt: String,
    val isZipArchive: Boolean = false,
    val receiptCount: Int,
    val itemCount: Int,
    val incomeCount: Int,
    val categoryCount: Int,
    val recurringCount: Int,
    val rulesCount: Int,
    val inflationItemCount: Int,
    val shoppingItemCount: Int = 0,
    val imageCount: Int = 0
)

data class RestoreResultReport(
    val receiptsAdded: Int,
    val receiptsSkipped: Int,
    val itemsRestored: Int,
    val incomesAdded: Int,
    val incomesSkipped: Int,
    val categoriesAffected: Int,
    val rulesRestored: Int,
    val shoppingItemsAdded: Int,
    val imagesRestored: Int
)

class BackupExportService(
    private val context: Context,
    private val database: CekiukasDatabase,
    private val securePreferences: SecurePreferences
) {
    private val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun defaultBackupFileName(): String = "cekiukas_kopija_${LocalDate.now()}.zip"

    fun defaultCsvFileName(type: CsvExportType): String = "${type.filePrefix}_${LocalDate.now()}.csv"

    // ---------- Pilnos ZIP atsarginės kopijos kūrimas (backup.json + images/, BE API raktų) ----------

    private data class PreparedBackupArchive(
        val jsonContent: String,
        val imageEntries: List<Pair<String, File>> // archiveEntryPath ("images/...") -> local File
    )

    private suspend fun prepareBackupArchive(): PreparedBackupArchive = withContext(Dispatchers.IO) {
        val receiptsWithItems = database.receiptDao().getAllReceiptsWithItems()
        val incomes = database.incomeDao().getAll()
        val flatCategories = database.categoryDao().getAll()
        val categoryTree = CategoryCatalog.buildTree(flatCategories)
        val recurring = database.recurringEntryDao().getAll()
        val rules = database.categoryRuleDao().getAll()
        val inflationItems = database.inflationItemDao().getAll()
        val shoppingItems = database.shoppingListDao().getAll()
        val s = securePreferences.settingsFlow.value

        val collectedImages = LinkedHashMap<String, Pair<String, File>>() // canonicalPath -> (archivePath, File)
        val usedArchiveNames = HashSet<String>()

        fun registerImage(rawPath: String?, prefix: String, receiptId: Long): String? {
            if (rawPath.isNullOrBlank()) return null
            val file = File(rawPath)
            if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L) return null
            val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
            collectedImages[canonical]?.let { return it.first }

            val ext = file.extension.lowercase(Locale.ROOT)
                .takeIf { it in setOf("jpg", "jpeg", "png", "webp", "pdf") } ?: "jpg"
            var candidate = "images/${prefix}_${receiptId}.$ext"
            var suffix = 1
            while (candidate in usedArchiveNames) {
                candidate = "images/${prefix}_${receiptId}_${suffix}.$ext"
                suffix++
            }
            usedArchiveNames.add(candidate)
            collectedImages[canonical] = candidate to file
            return candidate
        }

        val backupReceipts = receiptsWithItems.map { entry ->
            val r = entry.receipt
            val imgArchive = registerImage(r.imagePath, "receipt", r.id)
            val warrantyImgArchive = registerImage(r.warrantyImagePath, "warranty", r.id)
            val attachmentImgArchive = registerImage(r.attachmentImagePath, "attachment", r.id)
            BackupReceipt(
                storeName = r.storeName,
                dateIso = r.dateIso,
                totalAmount = r.totalAmount,
                discountSaved = r.discountSaved,
                loyaltyUsed = r.loyaltyUsed,
                loyaltyEarned = r.loyaltyEarned,
                depositAmount = r.depositAmount,
                isWarranty = r.isWarranty,
                warrantyMonths = r.warrantyMonths,
                isWithoutReceipt = r.isWithoutReceipt,
                imageArchivePath = imgArchive,
                warrantyImageArchivePath = warrantyImgArchive,
                attachmentImageArchivePath = attachmentImgArchive,
                createdAt = r.createdAt,
                items = entry.items.map { item ->
                    BackupReceiptItem(
                        name = item.name,
                        price = item.price,
                        quantity = item.quantity,
                        category = item.category,
                        subcategory = item.subcategory,
                        genericName = item.genericName,
                        specificName = item.specificName,
                        packageSize = item.packageSize,
                        baseUnit = item.baseUnit,
                        normalizedPrice = item.normalizedPrice
                    )
                }
            )
        }

        val backup = CekiukasBackupV1(
            schemaVersion = 2,
            app = "Cekiukas",
            appVersion = BuildConfig.VERSION_NAME,
            exportedAt = Instant.now().toString(),
            settings = BackupSettings(
                periodStartDay = s.periodStartDay,
                includeLoyaltyInSpending = s.includeLoyaltyInSpending,
                showBasketComposition = s.showBasketComposition,
                officialAnnualInflationPercent = s.officialAnnualInflationPercent,
                expectedInflationPercent = s.expectedInflationPercent,
                languageCode = s.language.code,
                themeMode = s.themeMode.id,
                notifyMonthlyOverview = s.notifyMonthlyOverview,
                notifyLimitThreshold = s.notifyLimitThreshold,
                notifyWeeklyReminder = s.notifyWeeklyReminder,
                accumulatedDeposit = s.accumulatedDeposit,
                reserveRecurringBills = s.reserveRecurringBills,
                pinnedShelfProducts = s.pinnedShelfProducts.sorted(),
                categoryLimits = s.categoryLimits,
                safeVaultEntries = securePreferences.safeVaultEntriesFlow.value.map { entry ->
                    BackupSafeVaultEntry(
                        id = entry.id,
                        monthKey = entry.monthKey,
                        title = entry.title,
                        amount = entry.amount,
                        createdAt = entry.createdAt
                    )
                }
            ),
            categories = categoryTree.map { node ->
                BackupCategory(
                    name = node.category.name,
                    iconKey = node.category.iconKey,
                    colorHex = node.category.colorHex,
                    monthlyLimit = node.category.monthlyLimit,
                    isSystem = node.category.isSystem,
                    subcategories = node.subcategories.map { sub ->
                        BackupSubcategory(
                            name = sub.name,
                            iconKey = sub.iconKey,
                            colorHex = sub.colorHex,
                            isSystem = sub.isSystem
                        )
                    }
                )
            },
            receipts = backupReceipts,
            incomes = incomes.map { inc ->
                BackupIncome(
                    title = inc.title,
                    amount = inc.amount,
                    dateIso = inc.dateIso,
                    createdAt = inc.createdAt
                )
            },
            recurringEntries = recurring.map { rec ->
                BackupRecurringEntry(
                    title = rec.title,
                    amount = rec.amount,
                    isIncome = rec.isIncome,
                    dayOfMonth = rec.dayOfMonth,
                    category = rec.category
                )
            },
            categoryRules = rules.map { rule ->
                BackupCategoryRule(
                    normalizedName = rule.normalizedName,
                    originalName = rule.originalName,
                    category = rule.category,
                    subcategory = rule.subcategory
                )
            },
            inflationItems = inflationItems.map { inf ->
                BackupInflationItem(
                    name = inf.name,
                    basePrice = inf.basePrice,
                    currentPrice = inf.currentPrice,
                    monthlyQuantity = inf.monthlyQuantity
                )
            },
            shoppingListItems = shoppingItems.map { shop ->
                BackupShoppingListItem(
                    name = shop.name,
                    quantity = shop.quantity,
                    estimatedPrice = shop.estimatedPrice,
                    cheapestStore = shop.cheapestStore,
                    isChecked = shop.isChecked,
                    createdAt = shop.createdAt
                )
            }
        )

        PreparedBackupArchive(
            jsonContent = prettyJson.encodeToString(backup),
            imageEntries = collectedImages.values.toList()
        )
    }

    private fun writeZipArchiveToStream(prepared: PreparedBackupArchive, rawOut: OutputStream) {
        ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
            // 1) backup.json
            val jsonEntry = ZipEntry("backup.json")
            zos.putNextEntry(jsonEntry)
            zos.write(prepared.jsonContent.toByteArray(StandardCharsets.UTF_8))
            zos.closeEntry()

            // 2) images/*
            val buffer = ByteArray(8 * 1024)
            for ((archivePath, file) in prepared.imageEntries) {
                if (!file.exists() || !file.canRead()) continue
                zos.putNextEntry(ZipEntry(archivePath))
                file.inputStream().use { input ->
                    var read = input.read(buffer)
                    while (read != -1) {
                        zos.write(buffer, 0, read)
                        read = input.read(buffer)
                    }
                }
                zos.closeEntry()
            }
            zos.finish()
        }
    }

    suspend fun writeBackupToUri(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val prepared = prepareBackupArchive()
            val out = context.contentResolver.openOutputStream(targetUri, "wt")
                ?: context.contentResolver.openOutputStream(targetUri)
                ?: throw IllegalStateException("Nepavyko atidaryti failo rašymui.")
            out.use { stream ->
                writeZipArchiveToStream(prepared, stream)
            }
            Result.success(prepared.imageEntries.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun createShareableBackupFile(): Result<Pair<File, Int>> = withContext(Dispatchers.IO) {
        try {
            val prepared = prepareBackupArchive()
            val dir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
            val file = File(dir, defaultBackupFileName())
            file.outputStream().use { stream ->
                writeZipArchiveToStream(prepared, stream)
            }
            Result.success(file to prepared.imageEntries.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    // ---------- ZIP ir seno JSON kopijos nuskaitymas bei atkūrimas ----------

    fun summarizeBackup(pkg: ParsedBackupPackage): BackupSummary {
        val backup = pkg.backup
        return BackupSummary(
            schemaVersion = backup.schemaVersion,
            exportedAt = backup.exportedAt,
            isZipArchive = pkg.isZipArchive,
            receiptCount = backup.receipts.size,
            itemCount = backup.receipts.sumOf { it.items.size },
            incomeCount = backup.incomes.size,
            categoryCount = backup.categories.size,
            recurringCount = backup.recurringEntries.size,
            rulesCount = backup.categoryRules.size,
            inflationItemCount = backup.inflationItems.size,
            shoppingItemCount = backup.shoppingListItems.size,
            imageCount = pkg.imageEntryCount
        )
    }

    fun cleanupStagedBackup(pkg: ParsedBackupPackage?) {
        val dir = pkg?.stagedImagesDir ?: return
        runCatching { dir.deleteRecursively() }
    }

    fun isZipUri(uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(4)
                val read = stream.read(header)
                read >= 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    (header[2] == 0x03.toByte() || header[2] == 0x05.toByte())
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun parseCekiukasBackupFromUri(uri: Uri): Result<ParsedBackupPackage> = withContext(Dispatchers.IO) {
        try {
            val pkg = if (isZipUri(uri)) {
                parseZipBackupFromUri(uri)
            } else {
                val raw = readTextFromUri(uri)
                val parsed = parseCekiukasBackupText(raw)
                    ?: throw IllegalArgumentException(
                        "Failas nėra galiojanti „Čekiukas“ atsarginė kopija (.zip arba .json). Jei tai kitos programėlės failas, naudokite „Importuoti iš CSV / kitos programėlės“."
                    )
                ParsedBackupPackage(
                    backup = parsed,
                    isZipArchive = false,
                    stagedImagesDir = null,
                    imageEntryCount = 0
                )
            }
            Result.success(pkg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    private fun parseZipBackupFromUri(uri: Uri): ParsedBackupPackage {
        val stagingRoot = File(context.cacheDir, "restore_staging_${System.currentTimeMillis()}").apply {
            mkdirs()
        }
        val stagingCanonical = stagingRoot.canonicalPath
        var backupJsonText: String? = null
        var extractedImages = 0

        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Nepavyko atidaryti ZIP archyvo.")
            ZipInputStream(BufferedInputStream(stream)).use { zis ->
                val buffer = ByteArray(8 * 1024)
                var entry = zis.nextEntry
                while (entry != null) {
                    val rawName = entry.name.replace('\\', '/').trimStart('/')
                    if (!entry.isDirectory && !rawName.contains("..")) {
                        val lower = rawName.lowercase(Locale.ROOT)
                        if (lower == "backup.json" || lower.endsWith("/backup.json")) {
                            val baos = ByteArrayOutputStream()
                            var read = zis.read(buffer)
                            while (read != -1) {
                                baos.write(buffer, 0, read)
                                read = zis.read(buffer)
                            }
                            backupJsonText = baos.toString(StandardCharsets.UTF_8.name())
                        } else if (lower.startsWith("images/")) {
                            val baseName = File(rawName).name
                            if (baseName.isNotBlank()) {
                                val outFile = File(File(stagingRoot, "images").apply { mkdirs() }, baseName)
                                if (outFile.canonicalPath.startsWith(stagingCanonical)) {
                                    outFile.outputStream().use { out ->
                                        var read = zis.read(buffer)
                                        while (read != -1) {
                                            out.write(buffer, 0, read)
                                            read = zis.read(buffer)
                                        }
                                    }
                                    extractedImages++
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            val jsonRaw = backupJsonText
                ?: throw IllegalArgumentException("ZIP archyve nerastas „backup.json“ failas.")
            val parsed = parseCekiukasBackupText(jsonRaw)
                ?: throw IllegalArgumentException("ZIP archyve esantis „backup.json“ neatitinka „Čekiukas“ kopijos formato.")

            return ParsedBackupPackage(
                backup = parsed,
                isZipArchive = true,
                stagedImagesDir = stagingRoot,
                imageEntryCount = extractedImages
            )
        } catch (e: Exception) {
            runCatching { stagingRoot.deleteRecursively() }
            throw e
        }
    }

    fun parseCekiukasBackupText(rawText: String): CekiukasBackupV1? {
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        if (!cleaned.startsWith("{") || !cleaned.contains("\"schemaVersion\"")) return null
        return runCatching {
            val parsed = prettyJson.decodeFromString<CekiukasBackupV1>(cleaned)
            if (parsed.schemaVersion >= 1) parsed else null
        }.getOrNull()
    }

    private fun restoreStagedImageToInternal(
        stagedDir: File?,
        archivePath: String?,
        targetSubdir: String,
        restoredCache: MutableMap<String, String>
    ): String? {
        if (stagedDir == null || archivePath.isNullOrBlank()) return null
        val fileName = File(archivePath.replace('\\', '/')).name
        if (fileName.isBlank()) return null

        val cacheKey = "$targetSubdir/$fileName"
        restoredCache[cacheKey]?.let { return it }

        val sourceFile = File(File(stagedDir, "images"), fileName)
        if (!sourceFile.exists() || !sourceFile.isFile || sourceFile.length() <= 0L) return null

        val destDir = File(context.filesDir, targetSubdir).apply { if (!exists()) mkdirs() }
        var destFile = File(destDir, fileName)
        if (destFile.exists()) {
            val nameWithoutExt = destFile.nameWithoutExtension
            val ext = destFile.extension.ifBlank { "jpg" }
            destFile = File(destDir, "${nameWithoutExt}_${System.currentTimeMillis()}.$ext")
        }
        sourceFile.copyTo(destFile, overwrite = true)
        val localPath = destFile.absolutePath
        restoredCache[cacheKey] = localPath
        return localPath
    }

    suspend fun restoreBackup(
        pkg: ParsedBackupPackage,
        mode: BackupRestoreMode
    ): Result<RestoreResultReport> = withContext(Dispatchers.IO) {
        try {
            val backup = pkg.backup
            var receiptsAdded = 0
            var receiptsSkipped = 0
            var itemsRestored = 0
            var incomesAdded = 0
            var incomesSkipped = 0
            var categoriesAffected = 0
            var rulesRestored = 0
            var shoppingItemsAdded = 0
            val restoredImageCache = HashMap<String, String>()

            fun restoreReceiptPhotos(rec: BackupReceipt): Triple<String?, String?, String?> {
                val localImage = restoreStagedImageToInternal(
                    stagedDir = pkg.stagedImagesDir,
                    archivePath = rec.imageArchivePath,
                    targetSubdir = "receipt_images",
                    restoredCache = restoredImageCache
                )
                val localWarranty = if (rec.warrantyImageArchivePath != null &&
                    rec.warrantyImageArchivePath == rec.imageArchivePath &&
                    localImage != null
                ) {
                    restoreStagedImageToInternal(
                        stagedDir = pkg.stagedImagesDir,
                        archivePath = rec.warrantyImageArchivePath,
                        targetSubdir = "warranties",
                        restoredCache = restoredImageCache
                    ) ?: localImage
                } else {
                    restoreStagedImageToInternal(
                        stagedDir = pkg.stagedImagesDir,
                        archivePath = rec.warrantyImageArchivePath,
                        targetSubdir = "warranties",
                        restoredCache = restoredImageCache
                    )
                }
                val localAttachment = restoreStagedImageToInternal(
                    stagedDir = pkg.stagedImagesDir,
                    archivePath = rec.attachmentImageArchivePath,
                    targetSubdir = "expense_attachments",
                    restoredCache = restoredImageCache
                )
                return Triple(localImage, localWarranty, localAttachment)
            }

            fun mapReceiptItems(rec: BackupReceipt): List<ReceiptItemEntity> = rec.items.map { item ->
                ReceiptItemEntity(
                    name = item.name.trim().ifBlank { "Prekė" },
                    price = round2(item.price),
                    quantity = if (item.quantity > 0.0) item.quantity else 1.0,
                    category = item.category.trim().ifBlank { CategoryCatalog.KITA },
                    subcategory = item.subcategory.trim().ifBlank { "Kita" },
                    genericName = item.genericName?.trim()?.takeIf { it.isNotEmpty() },
                    specificName = item.specificName?.trim()?.takeIf { it.isNotEmpty() },
                    packageSize = item.packageSize,
                    baseUnit = item.baseUnit?.trim()?.takeIf { it.isNotEmpty() },
                    normalizedPrice = item.normalizedPrice
                )
            }

            database.withTransaction {
                val receiptDao = database.receiptDao()
                val incomeDao = database.incomeDao()
                val categoryDao = database.categoryDao()
                val recurringDao = database.recurringEntryDao()
                val ruleDao = database.categoryRuleDao()
                val inflationDao = database.inflationItemDao()
                val shoppingDao = database.shoppingListDao()

                if (mode == BackupRestoreMode.REPLACE) {
                    receiptDao.deleteAllReceipts()
                    incomeDao.deleteAll()
                    categoryDao.deleteAll()
                    recurringDao.deleteAll()
                    ruleDao.deleteAll()
                    inflationDao.deleteAll()
                    shoppingDao.deleteAll()

                    // Išvalome senas nuotraukas vidinėje atmintyje prieš atkuriant naujas iš archyvo
                    listOf("receipt_images", "warranties", "expense_attachments").forEach { dirName ->
                        runCatching { File(context.filesDir, dirName).deleteRecursively() }
                    }

                    // Categories & subcategories
                    if (backup.categories.isNotEmpty()) {
                        for (cat in backup.categories) {
                            val parentId = categoryDao.insert(
                                CategoryEntity(
                                    name = cat.name.trim(),
                                    iconKey = cat.iconKey,
                                    colorHex = cat.colorHex,
                                    parentId = null,
                                    monthlyLimit = cat.monthlyLimit?.takeIf { it > 0.0 },
                                    isSystem = cat.isSystem
                                )
                            )
                            categoriesAffected++
                            for (sub in cat.subcategories) {
                                categoryDao.insert(
                                    CategoryEntity(
                                        name = sub.name.trim(),
                                        iconKey = sub.iconKey,
                                        colorHex = sub.colorHex,
                                        parentId = parentId,
                                        monthlyLimit = null,
                                        isSystem = sub.isSystem
                                    )
                                )
                            }
                        }
                    } else {
                        for (seed in CategoryCatalog.defaultSeeds) {
                            val parentId = categoryDao.insert(
                                CategoryEntity(
                                    name = seed.name,
                                    iconKey = seed.iconKey,
                                    colorHex = seed.colorHex,
                                    parentId = null,
                                    monthlyLimit = null,
                                    isSystem = true
                                )
                            )
                            categoriesAffected++
                            for (sub in seed.subcategories) {
                                categoryDao.insert(
                                    CategoryEntity(
                                        name = sub,
                                        iconKey = seed.iconKey,
                                        colorHex = seed.colorHex,
                                        parentId = parentId,
                                        monthlyLimit = null,
                                        isSystem = true
                                    )
                                )
                            }
                        }
                    }

                    // Receipts + items + restored local images
                    for (rec in backup.receipts) {
                        val (localImg, localWarrantyImg, localAttachmentImg) = restoreReceiptPhotos(rec)
                        val entity = ReceiptEntity(
                            storeName = rec.storeName.trim().ifBlank { "Parduotuvė" },
                            dateIso = rec.dateIso.ifBlank { LocalDate.now().toString() },
                            totalAmount = round2(rec.totalAmount),
                            imagePath = localImg,
                            createdAt = rec.createdAt,
                            discountSaved = round2(rec.discountSaved),
                            loyaltyUsed = round2(rec.loyaltyUsed),
                            loyaltyEarned = round2(rec.loyaltyEarned),
                            isWarranty = rec.isWarranty,
                            warrantyMonths = rec.warrantyMonths,
                            warrantyImagePath = localWarrantyImg,
                            depositAmount = round2(rec.depositAmount),
                            isWithoutReceipt = rec.isWithoutReceipt,
                            attachmentImagePath = localAttachmentImg
                        )
                        val items = mapReceiptItems(rec)
                        receiptDao.saveReceiptWithItems(entity, items)
                        receiptsAdded++
                        itemsRestored += items.size
                    }

                    // Incomes
                    for (inc in backup.incomes) {
                        incomeDao.insert(
                            IncomeEntity(
                                title = inc.title.trim().ifBlank { "Pajamos" },
                                amount = round2(inc.amount),
                                dateIso = inc.dateIso.ifBlank { LocalDate.now().toString() },
                                createdAt = inc.createdAt
                            )
                        )
                        incomesAdded++
                    }

                    // Recurring
                    for (r in backup.recurringEntries) {
                        recurringDao.insert(
                            RecurringEntryEntity(
                                title = r.title.trim(),
                                amount = round2(r.amount),
                                isIncome = r.isIncome,
                                dayOfMonth = r.dayOfMonth.coerceIn(1, 31),
                                category = r.category.trim().ifBlank { CategoryCatalog.KITA }
                            )
                        )
                    }

                    // Category rules
                    if (backup.categoryRules.isNotEmpty()) {
                        ruleDao.upsertAll(
                            backup.categoryRules.map { rule ->
                                CategoryRuleEntity(
                                    normalizedName = rule.normalizedName,
                                    originalName = rule.originalName,
                                    category = rule.category,
                                    subcategory = rule.subcategory
                                )
                            }
                        )
                        rulesRestored = backup.categoryRules.size
                    }

                    // Inflation basket
                    for (inf in backup.inflationItems) {
                        inflationDao.insert(
                            InflationItemEntity(
                                name = inf.name.trim(),
                                basePrice = round2(inf.basePrice),
                                currentPrice = round2(inf.currentPrice),
                                monthlyQuantity = inf.monthlyQuantity.coerceAtLeast(0.01)
                            )
                        )
                    }

                    // Shopping list
                    for (shop in backup.shoppingListItems) {
                        if (shop.name.isNotBlank()) {
                            shoppingDao.insert(
                                ShoppingListItemEntity(
                                    name = shop.name.trim(),
                                    quantity = shop.quantity.coerceAtLeast(0.01),
                                    estimatedPrice = shop.estimatedPrice,
                                    cheapestStore = shop.cheapestStore,
                                    isChecked = shop.isChecked,
                                    createdAt = shop.createdAt
                                )
                            )
                            shoppingItemsAdded++
                        }
                    }
                } else {
                    // MERGE mode: add missing records without deleting existing data
                    val existingTree = CategoryCatalog.buildTree(categoryDao.getAll())
                    val existingMainByName = existingTree.associateBy { it.category.name.trim().lowercase() }

                    for (cat in backup.categories) {
                        val key = cat.name.trim().lowercase()
                        val existingNode = existingMainByName[key]
                        if (existingNode == null) {
                            val parentId = categoryDao.insert(
                                CategoryEntity(
                                    name = cat.name.trim(),
                                    iconKey = cat.iconKey,
                                    colorHex = cat.colorHex,
                                    parentId = null,
                                    monthlyLimit = cat.monthlyLimit?.takeIf { it > 0.0 },
                                    isSystem = cat.isSystem
                                )
                            )
                            categoriesAffected++
                            for (sub in cat.subcategories) {
                                categoryDao.insert(
                                    CategoryEntity(
                                        name = sub.name.trim(),
                                        iconKey = sub.iconKey,
                                        colorHex = sub.colorHex,
                                        parentId = parentId,
                                        monthlyLimit = null,
                                        isSystem = sub.isSystem
                                    )
                                )
                            }
                        } else {
                            if (existingNode.category.monthlyLimit == null && cat.monthlyLimit != null && cat.monthlyLimit > 0.0) {
                                categoryDao.updateMonthlyLimit(existingNode.category.id, cat.monthlyLimit)
                                categoriesAffected++
                            }
                            val existingSubNames = existingNode.subcategories.map { it.name.trim().lowercase() }.toSet()
                            for (sub in cat.subcategories) {
                                if (sub.name.trim().lowercase() !in existingSubNames) {
                                    categoryDao.insert(
                                        CategoryEntity(
                                            name = sub.name.trim(),
                                            iconKey = sub.iconKey,
                                            colorHex = sub.colorHex,
                                            parentId = existingNode.category.id,
                                            monthlyLimit = null,
                                            isSystem = sub.isSystem
                                        )
                                    )
                                }
                            }
                        }
                    }

                    val existingReceiptKeys = receiptDao.getAllReceiptsWithItems()
                        .map { receiptDedupKey(it.receipt.dateIso, it.receipt.totalAmount, it.receipt.storeName) }
                        .toMutableSet()

                    for (rec in backup.receipts) {
                        val key = receiptDedupKey(rec.dateIso, rec.totalAmount, rec.storeName)
                        if (key in existingReceiptKeys) {
                            receiptsSkipped++
                        } else {
                            val (localImg, localWarrantyImg, localAttachmentImg) = restoreReceiptPhotos(rec)
                            val entity = ReceiptEntity(
                                storeName = rec.storeName.trim().ifBlank { "Parduotuvė" },
                                dateIso = rec.dateIso.ifBlank { LocalDate.now().toString() },
                                totalAmount = round2(rec.totalAmount),
                                imagePath = localImg,
                                createdAt = rec.createdAt,
                                discountSaved = round2(rec.discountSaved),
                                loyaltyUsed = round2(rec.loyaltyUsed),
                                loyaltyEarned = round2(rec.loyaltyEarned),
                                isWarranty = rec.isWarranty,
                                warrantyMonths = rec.warrantyMonths,
                                warrantyImagePath = localWarrantyImg,
                                depositAmount = round2(rec.depositAmount),
                                isWithoutReceipt = rec.isWithoutReceipt,
                                attachmentImagePath = localAttachmentImg
                            )
                            val items = mapReceiptItems(rec)
                            receiptDao.saveReceiptWithItems(entity, items)
                            existingReceiptKeys.add(key)
                            receiptsAdded++
                            itemsRestored += items.size
                        }
                    }

                    val existingIncomeKeys = incomeDao.getAll()
                        .map { receiptDedupKey(it.dateIso, it.amount, it.title) }
                        .toMutableSet()

                    for (inc in backup.incomes) {
                        val key = receiptDedupKey(inc.dateIso, inc.amount, inc.title)
                        if (key in existingIncomeKeys) {
                            incomesSkipped++
                        } else {
                            incomeDao.insert(
                                IncomeEntity(
                                    title = inc.title.trim().ifBlank { "Pajamos" },
                                    amount = round2(inc.amount),
                                    dateIso = inc.dateIso.ifBlank { LocalDate.now().toString() },
                                    createdAt = inc.createdAt
                                )
                            )
                            existingIncomeKeys.add(key)
                            incomesAdded++
                        }
                    }

                    val existingRecKeys = recurringDao.getAll()
                        .map { "${it.title.trim().lowercase()}|${round2(it.amount)}|${it.isIncome}|${it.dayOfMonth}" }
                        .toMutableSet()
                    for (r in backup.recurringEntries) {
                        val key = "${r.title.trim().lowercase()}|${round2(r.amount)}|${r.isIncome}|${r.dayOfMonth}"
                        if (key !in existingRecKeys) {
                            recurringDao.insert(
                                RecurringEntryEntity(
                                    title = r.title.trim(),
                                    amount = round2(r.amount),
                                    isIncome = r.isIncome,
                                    dayOfMonth = r.dayOfMonth.coerceIn(1, 31),
                                    category = r.category.trim().ifBlank { CategoryCatalog.KITA }
                                )
                            )
                            existingRecKeys.add(key)
                        }
                    }

                    if (backup.categoryRules.isNotEmpty()) {
                        ruleDao.upsertAll(
                            backup.categoryRules.map { rule ->
                                CategoryRuleEntity(
                                    normalizedName = rule.normalizedName,
                                    originalName = rule.originalName,
                                    category = rule.category,
                                    subcategory = rule.subcategory
                                )
                            }
                        )
                        rulesRestored = backup.categoryRules.size
                    }

                    val existingInfNames = inflationDao.getAll().map { it.name.trim().lowercase() }.toMutableSet()
                    for (inf in backup.inflationItems) {
                        if (inf.name.trim().lowercase() !in existingInfNames) {
                            inflationDao.insert(
                                InflationItemEntity(
                                    name = inf.name.trim(),
                                    basePrice = round2(inf.basePrice),
                                    currentPrice = round2(inf.currentPrice),
                                    monthlyQuantity = inf.monthlyQuantity.coerceAtLeast(0.01)
                                )
                            )
                            existingInfNames.add(inf.name.trim().lowercase())
                        }
                    }

                    val existingShopNames = shoppingDao.getAll().map { it.name.trim().lowercase() }.toMutableSet()
                    for (shop in backup.shoppingListItems) {
                        val lower = shop.name.trim().lowercase()
                        if (lower.isNotEmpty() && lower !in existingShopNames) {
                            shoppingDao.insert(
                                ShoppingListItemEntity(
                                    name = shop.name.trim(),
                                    quantity = shop.quantity.coerceAtLeast(0.01),
                                    estimatedPrice = shop.estimatedPrice,
                                    cheapestStore = shop.cheapestStore,
                                    isChecked = shop.isChecked,
                                    createdAt = shop.createdAt
                                )
                            )
                            existingShopNames.add(lower)
                            shoppingItemsAdded++
                        }
                    }
                }

                // Sync live catalog right after transaction writes
                val freshTree = CategoryCatalog.buildTree(categoryDao.getAll())
                CategoryCatalog.syncFromDatabase(freshTree)
            }

            // Restore non-secret settings (NIEKADA neliečia API raktų!)
            val bs = backup.settings
            val currentSettings = securePreferences.settingsFlow.value
            if (mode == BackupRestoreMode.REPLACE) {
                securePreferences.savePeriodStartDay(bs.periodStartDay)
                securePreferences.setIncludeLoyaltyInSpending(bs.includeLoyaltyInSpending)
                securePreferences.setShowBasketComposition(bs.showBasketComposition)
                securePreferences.saveOfficialAnnualInflationPercent(
                    bs.officialAnnualInflationPercent?.let { BigDecimal.valueOf(it).setScale(2, RoundingMode.HALF_UP) }
                )
                securePreferences.saveExpectedInflationPercent(bs.expectedInflationPercent)
                securePreferences.setLanguage(AppLanguage.fromCode(bs.languageCode))
                securePreferences.setThemeMode(AppThemeMode.fromId(bs.themeMode))
                securePreferences.setNotifyMonthlyOverview(bs.notifyMonthlyOverview)
                securePreferences.setNotifyLimitThreshold(bs.notifyLimitThreshold)
                securePreferences.setNotifyWeeklyReminder(bs.notifyWeeklyReminder)
                securePreferences.setAccumulatedDeposit(bs.accumulatedDeposit)
                securePreferences.setReserveRecurringBills(bs.reserveRecurringBills)
                securePreferences.setPinnedShelfProducts(bs.pinnedShelfProducts.toSet())
                securePreferences.replaceSafeVaultEntries(
                    bs.safeVaultEntries.map { entry ->
                        SafeVaultEntry(
                            id = entry.id,
                            monthKey = entry.monthKey,
                            title = entry.title,
                            amount = entry.amount,
                            createdAt = entry.createdAt
                        )
                    }
                )
                if (bs.categoryLimits.isNotEmpty()) {
                    securePreferences.saveCategoryLimits(bs.categoryLimits)
                } else {
                    val limitsFromCategories = backup.categories
                        .mapNotNull { c -> c.monthlyLimit?.takeIf { it > 0.0 }?.let { c.name to it } }
                        .toMap()
                    securePreferences.saveCategoryLimits(limitsFromCategories)
                }
            } else {
                if (currentSettings.officialAnnualInflationPercent == null && bs.officialAnnualInflationPercent != null) {
                    securePreferences.saveOfficialAnnualInflationPercent(
                        BigDecimal.valueOf(bs.officialAnnualInflationPercent).setScale(2, RoundingMode.HALF_UP)
                    )
                }
                if (currentSettings.accumulatedDeposit <= 0.0 && bs.accumulatedDeposit > 0.0) {
                    securePreferences.setAccumulatedDeposit(bs.accumulatedDeposit)
                }
                if (bs.pinnedShelfProducts.isNotEmpty()) {
                    securePreferences.setPinnedShelfProducts(
                        currentSettings.pinnedShelfProducts + bs.pinnedShelfProducts
                    )
                }
                if (bs.safeVaultEntries.isNotEmpty()) {
                    securePreferences.mergeSafeVaultEntries(
                        bs.safeVaultEntries.map { entry ->
                            SafeVaultEntry(
                                id = entry.id,
                                monthKey = entry.monthKey,
                                title = entry.title,
                                amount = entry.amount,
                                createdAt = entry.createdAt
                            )
                        }
                    )
                }
                if (bs.categoryLimits.isNotEmpty()) {
                    val mergedLimits = currentSettings.categoryLimits.toMutableMap()
                    bs.categoryLimits.forEach { (k, v) ->
                        if (k !in mergedLimits && v > 0.0) mergedLimits[k] = v
                    }
                    securePreferences.saveCategoryLimits(mergedLimits)
                }
            }

            Result.success(
                RestoreResultReport(
                    receiptsAdded = receiptsAdded,
                    receiptsSkipped = receiptsSkipped,
                    itemsRestored = itemsRestored,
                    incomesAdded = incomesAdded,
                    incomesSkipped = incomesSkipped,
                    categoriesAffected = categoriesAffected,
                    rulesRestored = rulesRestored,
                    shoppingItemsAdded = shoppingItemsAdded,
                    imagesRestored = restoredImageCache.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            cleanupStagedBackup(pkg)
        }
    }

    // ---------- Finansinių duomenų išvalymas (Reset) – neliečiant nustatymų ----------

    suspend fun resetFinancialData(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val pendingFiles = database.pendingReceiptDao().getAll().map { it.filePath }
            val receiptImagePaths = database.receiptDao().getAllReceiptsWithItems().flatMap { entry ->
                listOfNotNull(
                    entry.receipt.imagePath,
                    entry.receipt.warrantyImagePath,
                    entry.receipt.attachmentImagePath
                )
            }

            // Viena saugi Room DB transakcija – ištrinamos tik finansinės operacijos ir offline eilė
            database.withTransaction {
                database.receiptDao().deleteAllReceipts() // CASCADE ištrina ir receipt_items
                database.incomeDao().deleteAll()
                database.pendingReceiptDao().deleteAll()
            }

            // Išvalome susijusius nuotraukų aplankus vidinėje atmintyje
            listOf("warranties", "expense_attachments", "receipt_images", "pending_receipts").forEach { dirName ->
                runCatching { File(context.filesDir, dirName).deleteRecursively() }
            }
            (pendingFiles + receiptImagePaths).forEach { path ->
                runCatching {
                    val f = File(path)
                    if (f.exists() && f.isFile) f.delete()
                }
            }

            // Nunuliname sukauptos taros likutį ir užrakintus „Apsaugoto seifo“ tikslus – kiti nustatymai, API raktai, kategorijos ir taisyklės lieka nepaliesti
            securePreferences.resetAccumulatedDeposit()
            securePreferences.clearSafeVaultEntries()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    // ---------- MS Excel CSV eksportas (UTF-8 BOM + kabliataškis `;`) ----------

    suspend fun buildCsvString(type: CsvExportType): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        when (type) {
            CsvExportType.EXPENSES_AND_INCOMES -> {
                sb.appendLine("Data;Tipas;Parduotuvė/Pavadinimas;Kategorija;Suma €;Nuolaida €;Lojalumo pinigai €;Pastabos/Prekės")
                val receipts = database.receiptDao().getAllReceiptsWithItems()
                val incomes = database.incomeDao().getAll()

                data class RowEntry(val dateIso: String, val line: String)
                val rows = mutableListOf<RowEntry>()

                for (entry in receipts) {
                    val r = entry.receipt
                    val notes = entry.items.joinToString(", ") { item ->
                        if (item.quantity != 1.0) "${item.name} ×${formatCsvQty(item.quantity)}" else item.name
                    }
                    val line = listOf(
                        r.dateIso,
                        "Išlaida",
                        r.storeName,
                        entry.resolvePrimaryCategory(),
                        formatCsvAmount(r.totalAmount),
                        formatCsvAmount(r.discountSaved),
                        formatCsvAmount(r.loyaltyUsed),
                        notes
                    ).joinToString(";") { csvEscape(it) }
                    rows.add(RowEntry(r.dateIso, line))
                }

                for (inc in incomes) {
                    val line = listOf(
                        inc.dateIso,
                        "Pajamos",
                        inc.title,
                        "Pajamos",
                        formatCsvAmount(inc.amount),
                        formatCsvAmount(0.0),
                        formatCsvAmount(0.0),
                        ""
                    ).joinToString(";") { csvEscape(it) }
                    rows.add(RowEntry(inc.dateIso, line))
                }

                rows.sortedByDescending { it.dateIso }.forEach { sb.appendLine(it.line) }
            }

            CsvExportType.DETAILED_ITEMS -> {
                sb.appendLine("Data;Parduotuvė;Kategorija;Prekė;Kiekis;Kaina €;Nuolaida €;Galutinė suma €;Subkategorija")
                val receipts = database.receiptDao().getAllReceiptsWithItems()
                for (entry in receipts) {
                    val r = entry.receipt
                    val itemsGrossSum = entry.items.sumOf { it.price }.coerceAtLeast(0.01)
                    for (item in entry.items) {
                        val qty = if (item.quantity > 0.0) item.quantity else 1.0
                        val itemShare = (item.price / itemsGrossSum).coerceIn(0.0, 1.0)
                        val itemDiscount = round2(r.discountSaved * itemShare)
                        val finalAmount = round2((item.price - itemDiscount).coerceAtLeast(0.0))
                        val line = listOf(
                            r.dateIso,
                            r.storeName,
                            item.category,
                            item.name,
                            formatCsvQty(qty),
                            formatCsvAmount(item.price),
                            formatCsvAmount(itemDiscount),
                            formatCsvAmount(finalAmount),
                            item.subcategory
                        ).joinToString(";") { csvEscape(it) }
                        sb.appendLine(line)
                    }
                }
            }
        }
        sb.toString()
    }

    suspend fun writeCsvToUri(targetUri: Uri, type: CsvExportType): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val csv = buildCsvString(type)
            writeUtf8ToUri(targetUri, csv, includeBom = true)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    suspend fun createShareableCsvFile(type: CsvExportType): Result<File> = withContext(Dispatchers.IO) {
        try {
            val csv = buildCsvString(type)
            Result.success(writeExportCacheFile(defaultCsvFileName(type), csv, includeBom = true))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    // ---------- Bendrinimas (ShareSheet per FileProvider) ----------

    fun launchShareFile(file: File, mimeType: String, chooserTitle: String): Result<Unit> {
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun isPdfUri(uri: Uri): Boolean {
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        if (mime.contains("pdf", ignoreCase = true)) return true
        return uri.toString().lowercase(Locale.ROOT).endsWith(".pdf")
    }

    fun refreshHomeWidget() {
        lt.cekiukas.app.widget.CekiukasAppWidgetProvider.requestUpdate(context)
    }

    fun syncLocalNotifications(enabled: Boolean) {
        if (enabled) {
            lt.cekiukas.app.notifications.CekiukasNotifications.schedulePeriodic(context)
            lt.cekiukas.app.notifications.CekiukasNotifications.triggerImmediateCheck(context)
        } else {
            lt.cekiukas.app.notifications.CekiukasNotifications.cancelAll(context)
        }
    }

    fun triggerNotificationCheckIfEnabled() {
        if (securePreferences.settingsFlow.value.notificationsEnabled) {
            lt.cekiukas.app.notifications.CekiukasNotifications.triggerImmediateCheck(context)
        }
    }

    // ---------- Pagalbinės funkcijos ----------

    fun readTextFromUri(uri: Uri): String {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Nepavyko atidaryti pasirinkto failo.")
        return stream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
    }

    private fun writeUtf8ToUri(uri: Uri, content: String, includeBom: Boolean) {
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Nepavyko atidaryti failo rašymui.")
        stream.use { out ->
            if (includeBom) {
                out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            }
            OutputStreamWriter(out, StandardCharsets.UTF_8).use { writer ->
                writer.write(content)
                writer.flush()
            }
        }
    }

    private fun writeExportCacheFile(fileName: String, content: String, includeBom: Boolean): File {
        val dir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val file = File(dir, fileName)
        file.outputStream().use { out ->
            if (includeBom) {
                out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
            }
            OutputStreamWriter(out, StandardCharsets.UTF_8).use { writer ->
                writer.write(content)
                writer.flush()
            }
        }
        return file
    }

    private fun csvEscape(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        return if (cleaned.contains(';') || cleaned.contains('"') || cleaned.contains(',')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    private fun formatCsvAmount(value: Double): String =
        String.format(Locale.forLanguageTag("lt-LT"), "%.2f", value)

    private fun formatCsvQty(value: Double): String =
        BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros()
            .toPlainString().replace('.', ',')

    companion object {
        fun receiptDedupKey(dateIso: String, amount: Double, name: String): String {
            val rounded = ((amount * 100.0).roundToInt())
            return "${dateIso.trim()}|$rounded|${name.trim().lowercase()}"
        }

        private fun round2(value: Double): Double = (value * 100.0).roundToInt() / 100.0
    }
}
