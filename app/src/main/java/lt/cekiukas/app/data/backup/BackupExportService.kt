package lt.cekiukas.app.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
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
import lt.cekiukas.app.data.local.SecurePreferences
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.ui.resolvePrimaryCategory
import java.io.File
import java.io.OutputStreamWriter
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

// ---------- Cekiukas JSON Backup Schema (v1) ----------

@Serializable
data class CekiukasBackupV1(
    val schemaVersion: Int = 1,
    val app: String = "Cekiukas",
    val appVersion: String = BuildConfig.VERSION_NAME,
    val exportedAt: String = Instant.now().toString(),
    val settings: BackupSettings = BackupSettings(),
    val categories: List<BackupCategory> = emptyList(),
    val receipts: List<BackupReceipt> = emptyList(),
    val incomes: List<BackupIncome> = emptyList(),
    val recurringEntries: List<BackupRecurringEntry> = emptyList(),
    val categoryRules: List<BackupCategoryRule> = emptyList(),
    val inflationItems: List<BackupInflationItem> = emptyList()
)

/**
 * Svarbu: Gemini API raktas NIEKADA neįtraukiamas į šį modelį.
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
    val notifyWeeklyReminder: Boolean = false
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
    val createdAt: Long = System.currentTimeMillis(),
    val items: List<BackupReceiptItem> = emptyList()
)

@Serializable
data class BackupReceiptItem(
    val name: String,
    val price: Double,
    val quantity: Double = 1.0,
    val category: String,
    val subcategory: String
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
        subtitle = "Data; Parduotuvė; Prekė; Kiekis; Vnt. kaina €; Suma €; Kategorija; Subkategorija",
        filePrefix = "cekiukas_prekes"
    )
}

data class BackupSummary(
    val schemaVersion: Int,
    val exportedAt: String,
    val receiptCount: Int,
    val itemCount: Int,
    val incomeCount: Int,
    val categoryCount: Int,
    val recurringCount: Int,
    val rulesCount: Int,
    val inflationItemCount: Int
)

data class RestoreResultReport(
    val receiptsAdded: Int,
    val receiptsSkipped: Int,
    val incomesAdded: Int,
    val incomesSkipped: Int,
    val categoriesAffected: Int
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

    fun defaultBackupFileName(): String = "cekiukas_kopija_${LocalDate.now()}.json"

    fun defaultCsvFileName(type: CsvExportType): String = "${type.filePrefix}_${LocalDate.now()}.csv"

    // ---------- Pilnos JSON atsarginės kopijos generavimas (BE Gemini API rakto) ----------

    suspend fun buildBackupJsonString(): String = withContext(Dispatchers.IO) {
        val receiptsWithItems = database.receiptDao().getAllReceiptsWithItems()
        val incomes = database.incomeDao().getAll()
        val flatCategories = database.categoryDao().getAll()
        val categoryTree = CategoryCatalog.buildTree(flatCategories)
        val recurring = database.recurringEntryDao().getAll()
        val rules = database.categoryRuleDao().getAll()
        val inflationItems = database.inflationItemDao().getAll()
        val s = securePreferences.settingsFlow.value

        val backup = CekiukasBackupV1(
            schemaVersion = 1,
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
                notifyWeeklyReminder = s.notifyWeeklyReminder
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
            receipts = receiptsWithItems.map { entry ->
                BackupReceipt(
                    storeName = entry.receipt.storeName,
                    dateIso = entry.receipt.dateIso,
                    totalAmount = entry.receipt.totalAmount,
                    discountSaved = entry.receipt.discountSaved,
                    loyaltyUsed = entry.receipt.loyaltyUsed,
                    loyaltyEarned = entry.receipt.loyaltyEarned,
                    createdAt = entry.receipt.createdAt,
                    items = entry.items.map { item ->
                        BackupReceiptItem(
                            name = item.name,
                            price = item.price,
                            quantity = item.quantity,
                            category = item.category,
                            subcategory = item.subcategory
                        )
                    }
                )
            },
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
            }
        )

        prettyJson.encodeToString(backup)
    }

    suspend fun writeBackupToUri(targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val content = buildBackupJsonString()
            writeUtf8ToUri(targetUri, content, includeBom = false)
        }
    }

    suspend fun createShareableBackupFile(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val content = buildBackupJsonString()
            writeExportCacheFile(defaultBackupFileName(), content, includeBom = false)
        }
    }

    // ---------- JSON kopijos nuskaitymas ir atkūrimas ----------

    fun summarizeBackup(backup: CekiukasBackupV1): BackupSummary = BackupSummary(
        schemaVersion = backup.schemaVersion,
        exportedAt = backup.exportedAt,
        receiptCount = backup.receipts.size,
        itemCount = backup.receipts.sumOf { it.items.size },
        incomeCount = backup.incomes.size,
        categoryCount = backup.categories.size,
        recurringCount = backup.recurringEntries.size,
        rulesCount = backup.categoryRules.size,
        inflationItemCount = backup.inflationItems.size
    )

    suspend fun parseCekiukasBackupFromUri(uri: Uri): Result<CekiukasBackupV1> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = readTextFromUri(uri)
            parseCekiukasBackupText(raw)
                ?: throw IllegalArgumentException(
                    "Failas nėra galiojanti „Čekiukas“ atsarginė kopija (.json). Jei tai kitos programėlės failas, naudokite „Importuoti iš CSV / kitos programėlės“."
                )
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

    suspend fun restoreBackup(
        backup: CekiukasBackupV1,
        mode: BackupRestoreMode
    ): Result<RestoreResultReport> = withContext(Dispatchers.IO) {
        runCatching {
            var receiptsAdded = 0
            var receiptsSkipped = 0
            var incomesAdded = 0
            var incomesSkipped = 0
            var categoriesAffected = 0

            database.withTransaction {
                val receiptDao = database.receiptDao()
                val incomeDao = database.incomeDao()
                val categoryDao = database.categoryDao()
                val recurringDao = database.recurringEntryDao()
                val ruleDao = database.categoryRuleDao()
                val inflationDao = database.inflationItemDao()

                if (mode == BackupRestoreMode.REPLACE) {
                    receiptDao.deleteAllReceipts()
                    incomeDao.deleteAll()
                    categoryDao.deleteAll()
                    recurringDao.deleteAll()
                    ruleDao.deleteAll()
                    inflationDao.deleteAll()

                    // Restore categories & subcategories preserving hierarchy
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
                        // Seed defaults if backup had no category entries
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

                    // Receipts + items
                    for (rec in backup.receipts) {
                        val entity = ReceiptEntity(
                            storeName = rec.storeName.trim().ifBlank { "Parduotuvė" },
                            dateIso = rec.dateIso.ifBlank { LocalDate.now().toString() },
                            totalAmount = round2(rec.totalAmount),
                            discountSaved = round2(rec.discountSaved),
                            loyaltyUsed = round2(rec.loyaltyUsed),
                            loyaltyEarned = round2(rec.loyaltyEarned),
                            createdAt = rec.createdAt
                        )
                        val items = rec.items.map { item ->
                            ReceiptItemEntity(
                                name = item.name.trim().ifBlank { "Prekė" },
                                price = round2(item.price),
                                quantity = if (item.quantity > 0.0) item.quantity else 1.0,
                                category = item.category.trim().ifBlank { CategoryCatalog.KITA },
                                subcategory = item.subcategory.trim().ifBlank { "Kita" }
                            )
                        }
                        receiptDao.saveReceiptWithItems(entity, items)
                        receiptsAdded++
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

                    // Rules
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
                } else {
                    // MERGE mode: add missing records, skip duplicates by (date + amount + store/title)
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
                            val entity = ReceiptEntity(
                                storeName = rec.storeName.trim().ifBlank { "Parduotuvė" },
                                dateIso = rec.dateIso.ifBlank { LocalDate.now().toString() },
                                totalAmount = round2(rec.totalAmount),
                                discountSaved = round2(rec.discountSaved),
                                loyaltyUsed = round2(rec.loyaltyUsed),
                                loyaltyEarned = round2(rec.loyaltyEarned),
                                createdAt = rec.createdAt
                            )
                            val items = rec.items.map { item ->
                                ReceiptItemEntity(
                                    name = item.name.trim().ifBlank { "Prekė" },
                                    price = round2(item.price),
                                    quantity = if (item.quantity > 0.0) item.quantity else 1.0,
                                    category = item.category.trim().ifBlank { CategoryCatalog.KITA },
                                    subcategory = item.subcategory.trim().ifBlank { "Kita" }
                                )
                            }
                            receiptDao.saveReceiptWithItems(entity, items)
                            existingReceiptKeys.add(key)
                            receiptsAdded++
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
                }

                // Sync live catalog right after transaction writes
                val freshTree = CategoryCatalog.buildTree(categoryDao.getAll())
                CategoryCatalog.syncFromDatabase(freshTree)
            }

            // Restore non-secret settings (never touches Gemini API key!)
            val bs = backup.settings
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
            } else if (securePreferences.settingsFlow.value.officialAnnualInflationPercent == null && bs.officialAnnualInflationPercent != null) {
                securePreferences.saveOfficialAnnualInflationPercent(
                    BigDecimal.valueOf(bs.officialAnnualInflationPercent).setScale(2, RoundingMode.HALF_UP)
                )
            }

            RestoreResultReport(
                receiptsAdded = receiptsAdded,
                receiptsSkipped = receiptsSkipped,
                incomesAdded = incomesAdded,
                incomesSkipped = incomesSkipped,
                categoriesAffected = categoriesAffected
            )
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
        runCatching {
            val csv = buildCsvString(type)
            writeUtf8ToUri(targetUri, csv, includeBom = true)
        }
    }

    suspend fun createShareableCsvFile(type: CsvExportType): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val csv = buildCsvString(type)
            writeExportCacheFile(defaultCsvFileName(type), csv, includeBom = true)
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
