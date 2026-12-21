package lt.cekiukas.app.data.repository

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import lt.cekiukas.app.data.local.CategoryDao
import lt.cekiukas.app.data.local.CategoryEntity
import lt.cekiukas.app.data.local.CategoryNode
import lt.cekiukas.app.data.local.CategoryRuleDao
import lt.cekiukas.app.data.local.CategoryRuleEntity
import lt.cekiukas.app.data.local.CategorySpendingRow
import lt.cekiukas.app.data.local.IncomeDao
import lt.cekiukas.app.data.local.IncomeEntity
import lt.cekiukas.app.data.local.InflationItemDao
import lt.cekiukas.app.data.local.InflationItemEntity
import lt.cekiukas.app.data.local.PendingReceiptDao
import lt.cekiukas.app.data.local.PendingReceiptEntity
import lt.cekiukas.app.data.local.ReceiptDao
import lt.cekiukas.app.data.local.ReceiptEntity
import lt.cekiukas.app.data.local.ReceiptItemEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.local.RecurringEntryDao
import lt.cekiukas.app.data.local.RecurringEntryEntity
import lt.cekiukas.app.data.local.ShoppingListDao
import lt.cekiukas.app.data.local.ShoppingListItemEntity
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.model.ProductDictionary
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class ReceiptRepository(
    private val receiptDao: ReceiptDao,
    private val incomeDao: IncomeDao,
    private val recurringEntryDao: RecurringEntryDao,
    private val categoryRuleDao: CategoryRuleDao,
    private val categoryDao: CategoryDao,
    private val inflationItemDao: InflationItemDao,
    private val pendingReceiptDao: PendingReceiptDao,
    private val shoppingListDao: ShoppingListDao,
    private val context: Context
) {

    // ---------- Infliacijos krepšelis ----------

    fun observeInflationItems(): Flow<List<InflationItemEntity>> = inflationItemDao.observeAll()

    suspend fun upsertInflationItem(item: InflationItemEntity): Long = withContext(Dispatchers.IO) {
        if (item.id == 0L) {
            inflationItemDao.insert(item)
        } else {
            inflationItemDao.update(item)
            item.id
        }
    }

    suspend fun deleteInflationItem(id: Long) = withContext(Dispatchers.IO) {
        inflationItemDao.deleteById(id)
    }

    // ---------- Dinaminės kategorijos ir subkategorijos ----------

    fun observeCategoryTree(): Flow<List<CategoryNode>> =
        categoryDao.observeAll().map { flat ->
            val tree = CategoryCatalog.buildTree(flat)
            CategoryCatalog.syncFromDatabase(tree)
            tree
        }

    suspend fun getCategoryTree(): List<CategoryNode> = withContext(Dispatchers.IO) {
        val tree = CategoryCatalog.buildTree(categoryDao.getAll())
        if (tree.isNotEmpty()) {
            CategoryCatalog.syncFromDatabase(tree)
        }
        tree
    }

    /**
     * Užtikrina, kad švariai įdiegtoje DB būtų užpildytos numatytosios kategorijos,
     * o seni limitai iš nustatymų saugiai persikeltų į Room `categories.monthlyLimit`.
     */
    suspend fun ensureCategoriesSeeded(legacyLimits: Map<String, Double>) = withContext(Dispatchers.IO) {
        if (categoryDao.countAll() == 0) {
            for (seed in CategoryCatalog.defaultSeeds) {
                val limit = legacyLimits[seed.name]?.takeIf { it > 0.0 }
                val parentId = categoryDao.insert(
                    CategoryEntity(
                        name = seed.name,
                        iconKey = seed.iconKey,
                        colorHex = seed.colorHex,
                        parentId = null,
                        monthlyLimit = limit,
                        isSystem = true
                    )
                )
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
        } else {
            val allExisting = categoryDao.getAll()
            val mains = allExisting.filter { it.parentId == null }

            if (legacyLimits.isNotEmpty()) {
                // Migrate any previously stored limits into Room rows that still have null monthlyLimit
                for (main in mains) {
                    if (main.monthlyLimit == null) {
                        val legacy = legacyLimits[main.name]?.takeIf { it > 0.0 }
                        if (legacy != null) {
                            categoryDao.updateMonthlyLimit(main.id, legacy)
                        }
                    }
                }
            }

            // Užtikriname, kad esamiems vartotojams po atnaujinimo būtų pridėtos naujos sisteminės kategorijos
            val requiredNewCategories = listOf(
                CategoryCatalog.KURAS_IR_SILDYMAS,
                CategoryCatalog.KAVINES_RESTORANAI,
                CategoryCatalog.APGYVENDINIMAS_IR_KELIONES,
                CategoryCatalog.TURGUS_UKININKAI,
                CategoryCatalog.PASLAUGOS_IR_MEISTRAI,
                CategoryCatalog.PRENUMERATOS_IR_RYSYS
            )
            for (requiredName in requiredNewCategories) {
                val alreadyExists = mains.any { it.name.equals(requiredName, ignoreCase = true) }
                if (!alreadyExists) {
                    val seed = CategoryCatalog.defaultSeeds.firstOrNull { it.name == requiredName }
                    if (seed != null) {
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
            }
        }
        val tree = CategoryCatalog.buildTree(categoryDao.getAll())
        CategoryCatalog.syncFromDatabase(tree)
    }

    suspend fun addCategory(
        name: String,
        iconKey: String,
        colorHex: Long,
        parentId: Long? = null
    ): Long = withContext(Dispatchers.IO) {
        val cleaned = name.trim()
        require(cleaned.isNotBlank()) { "Kategorijos pavadinimas negali būti tuščias" }
        val newId = categoryDao.insert(
            CategoryEntity(
                name = cleaned,
                iconKey = iconKey,
                colorHex = colorHex,
                parentId = parentId,
                monthlyLimit = null,
                isSystem = false
            )
        )
        // Sync immediately
        CategoryCatalog.syncFromDatabase(CategoryCatalog.buildTree(categoryDao.getAll()))
        newId
    }

    suspend fun updateCategory(
        category: CategoryEntity,
        newName: String,
        newIconKey: String,
        newColorHex: Long
    ) = withContext(Dispatchers.IO) {
        val cleaned = newName.trim()
        if (cleaned.isBlank()) return@withContext
        val oldName = category.name
        categoryDao.update(
            category.copy(
                name = cleaned,
                iconKey = newIconKey,
                colorHex = newColorHex
            )
        )
        if (!oldName.equals(cleaned, ignoreCase = false)) {
            if (category.parentId == null) {
                receiptDao.renameItemCategory(oldName, cleaned)
                categoryRuleDao.renameRuleCategory(oldName, cleaned)
            } else {
                val parent = categoryDao.getById(category.parentId)
                if (parent != null) {
                    receiptDao.renameItemSubcategory(parent.name, oldName, cleaned)
                }
            }
        }
        CategoryCatalog.syncFromDatabase(CategoryCatalog.buildTree(categoryDao.getAll()))
    }

    /**
     * Saugiai ištrina vartotojo sukurtą kategoriją arba subkategoriją:
     * - Ištrynus pagrindinę kategoriją: susieti prekių įrašai ir taisyklės perkeliami į „Kita“.
     * - Ištrynus subkategoriją: susieti prekių įrašai perkeliami į tėvinės kategorijos numatytąją subkategoriją.
     */
    suspend fun deleteCategorySafely(category: CategoryEntity) = withContext(Dispatchers.IO) {
        if (category.isSystem) return@withContext
        if (category.parentId == null) {
            receiptDao.reassignDeletedCategory(
                deletedCategory = category.name,
                fallbackCategory = CategoryCatalog.KITA,
                fallbackSubcategory = "Kita"
            )
            categoryRuleDao.reassignRuleCategory(
                deletedCategory = category.name,
                fallbackCategory = CategoryCatalog.KITA,
                fallbackSubcategory = "Kita"
            )
            categoryDao.deleteByParentId(category.id)
            categoryDao.deleteById(category.id)
        } else {
            val parent = categoryDao.getById(category.parentId)
            val fallbackSub = parent?.name?.let { CategoryCatalog.defaultSubcategoryFor(it) } ?: "Kita"
            if (parent != null) {
                receiptDao.reassignDeletedSubcategory(
                    parentCategory = parent.name,
                    deletedSubcategory = category.name,
                    fallbackSubcategory = fallbackSub
                )
            }
            categoryDao.deleteById(category.id)
        }
        CategoryCatalog.syncFromDatabase(CategoryCatalog.buildTree(categoryDao.getAll()))
    }

    suspend fun saveCategoryMonthlyLimits(limitsByCategoryId: Map<Long, Double?>) = withContext(Dispatchers.IO) {
        for ((catId, limit) in limitsByCategoryId) {
            categoryDao.updateMonthlyLimit(catId, limit?.takeIf { it > 0.0 })
        }
    }

    // ---------- Pajamos, pasikartojantys mokėjimai, mokymasis ----------

    fun observeAllIncomes(): Flow<List<IncomeEntity>> = incomeDao.observeAll()

    suspend fun addIncome(income: IncomeEntity): Long = incomeDao.insert(income)

    suspend fun deleteIncome(incomeId: Long) = incomeDao.deleteById(incomeId)

    fun observeRecurringEntries(): Flow<List<RecurringEntryEntity>> = recurringEntryDao.observeAll()

    suspend fun addRecurringEntry(entry: RecurringEntryEntity): Long = recurringEntryDao.insert(entry)

    suspend fun deleteRecurringEntry(id: Long) = recurringEntryDao.deleteById(id)

    fun observeCategoryRules(): Flow<List<CategoryRuleEntity>> = categoryRuleDao.observeAll()

    suspend fun getAllCategoryRules(): List<CategoryRuleEntity> = categoryRuleDao.getAll()

    suspend fun learnCategoryRule(itemName: String, category: String, subcategory: String) {
        val key = ProductDictionary.normalizeProductKey(itemName)
        if (key.length < 2) return
        val normalizedCat = CategoryCatalog.normalizeCategory(category)
        categoryRuleDao.upsert(
            CategoryRuleEntity(
                normalizedName = key,
                originalName = itemName.trim(),
                category = normalizedCat,
                subcategory = subcategory.trim().ifBlank { CategoryCatalog.defaultSubcategoryFor(normalizedCat) }
            )
        )
    }

    suspend fun deleteCategoryRule(normalizedName: String) = categoryRuleDao.deleteByKey(normalizedName)

    suspend fun clearAllCategoryRules() = categoryRuleDao.deleteAll()

    // ---------- Pirkinių sąrašas ----------

    fun observeShoppingList(): Flow<List<ShoppingListItemEntity>> = shoppingListDao.observeAll()

    suspend fun addShoppingListItem(item: ShoppingListItemEntity): Long = shoppingListDao.insert(item)

    suspend fun setShoppingItemChecked(id: Long, checked: Boolean) = shoppingListDao.setChecked(id, checked)

    suspend fun deleteShoppingListItem(id: Long) = shoppingListDao.deleteById(id)

    suspend fun clearCheckedShoppingItems() = shoppingListDao.deleteChecked()

    suspend fun updateSingleItemAndLearn(itemId: Long, itemName: String, newCategory: String) {
        val normalized = CategoryCatalog.normalizeCategory(newCategory)
        val defaultSub = CategoryCatalog.defaultSubcategoryFor(normalized)
        receiptDao.updateSingleItemCategory(itemId, normalized, defaultSub)
        learnCategoryRule(itemName, normalized, defaultSub)
    }

    suspend fun updateItemGenericName(itemId: Long, newGenericName: String) {
        val cleaned = newGenericName.trim()
        if (cleaned.isNotBlank()) {
            receiptDao.updateItemGenericName(itemId, cleaned)
        }
    }

    suspend fun updateItemsGenericName(itemIds: List<Long>, newGenericName: String) {
        val cleaned = newGenericName.trim()
        if (cleaned.isNotBlank() && itemIds.isNotEmpty()) {
            receiptDao.updateItemsGenericName(itemIds, cleaned)
        }
    }

    suspend fun updateItemSpecificName(itemId: Long, newSpecificName: String) {
        val cleaned = newSpecificName.trim()
        if (cleaned.isNotBlank()) {
            receiptDao.updateItemSpecificName(itemId, cleaned)
        }
    }

    suspend fun updateItemsSpecificName(itemIds: List<Long>, newSpecificName: String) {
        val cleaned = newSpecificName.trim()
        if (cleaned.isNotBlank() && itemIds.isNotEmpty()) {
            receiptDao.updateItemsSpecificName(itemIds, cleaned)
        }
    }

    suspend fun recategorizeAllItemsByDictionary(): Int = withContext(Dispatchers.IO) {
        val rulesByKey = categoryRuleDao.getAll().associateBy { it.normalizedName }
        val items = receiptDao.getAllItems()
        var updatedCount = 0
        for (item in items) {
            val key = ProductDictionary.normalizeProductKey(item.name)
            val learned = rulesByKey[key]
            val target: Pair<String, String>? = when {
                learned != null -> learned.category to learned.subcategory
                else -> ProductDictionary.lookup(item.name)
            }
            if (target != null && target.first != CategoryCatalog.normalizeCategory(item.category)) {
                receiptDao.updateSingleItemCategory(item.id, target.first, target.second)
                updatedCount++
            }
        }
        updatedCount
    }

    // ---------- Čekiai ----------

    fun observeAllReceipts(): Flow<List<ReceiptWithItems>> =
        receiptDao.observeAllReceiptsWithItems()

    fun observeReceipt(receiptId: Long): Flow<ReceiptWithItems?> =
        receiptDao.observeReceiptWithItems(receiptId)

    fun observeMonthlyBreakdown(yearMonthPrefix: String): Flow<List<CategorySpendingRow>> =
        receiptDao.observeMonthlyCategoryBreakdown(yearMonthPrefix)

    fun observeMonthlyTotal(yearMonthPrefix: String): Flow<Double> =
        receiptDao.observeMonthlyTotal(yearMonthPrefix)

    fun observeMonthlyReceiptCount(yearMonthPrefix: String): Flow<Int> =
        receiptDao.observeMonthlyReceiptCount(yearMonthPrefix)

    suspend fun getReceipt(receiptId: Long): ReceiptWithItems? =
        receiptDao.getReceiptWithItems(receiptId)

    suspend fun getAllReceiptsOnce(): List<ReceiptWithItems> =
        receiptDao.getAllReceiptsWithItems()

    suspend fun saveReceipt(receipt: ReceiptEntity, items: List<ReceiptItemEntity>): Long =
        receiptDao.saveReceiptWithItems(receipt, items)

    suspend fun updateReceiptCategory(receiptId: Long, newCategory: String) {
        val normalized = CategoryCatalog.normalizeCategory(newCategory)
        val defaultSub = CategoryCatalog.defaultSubcategoryFor(normalized)
        val existing = receiptDao.getReceiptWithItems(receiptId)
        receiptDao.updateReceiptCategorySafely(receiptId, normalized, defaultSub)
        if (existing != null && existing.items.size == 1) {
            learnCategoryRule(existing.items.first().name, normalized, defaultSub)
        }
    }

    suspend fun deleteReceipt(receiptId: Long) {
        val existing = receiptDao.getReceiptWithItems(receiptId)
        receiptDao.deleteReceiptById(receiptId)
        withContext(Dispatchers.IO) {
            existing?.receipt?.imagePath?.let { path -> runCatching { File(path).delete() } }
            existing?.receipt?.warrantyImagePath?.let { path -> runCatching { File(path).delete() } }
        }
    }

    // ---------- Offline laukimo eilė ----------

    fun observePendingReceipts(): Flow<List<PendingReceiptEntity>> = pendingReceiptDao.observeAll()

    suspend fun getAllPendingReceipts(): List<PendingReceiptEntity> = pendingReceiptDao.getAll()

    suspend fun enqueuePendingReceipt(uri: Uri): Result<PendingReceiptEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
            val isPdf = mime == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")
            val ext = if (isPdf) "pdf" else "jpg"
            val queueDir = File(context.filesDir, "pending_queue").apply { if (!exists()) mkdirs() }
            val targetFile = File(queueDir, "queue_${System.currentTimeMillis()}.$ext")

            val inputStream = if (uri.scheme.equals("file", ignoreCase = true)) {
                FileInputStream(File(uri.path ?: throw IllegalStateException("Neteisingas failo kelias")))
            } else {
                context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Nepavyko nuskaityti pasirinkto failo")
            }
            inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output, bufferSize = 8 * 1024)
                }
            }
            val entity = PendingReceiptEntity(
                filePath = targetFile.absolutePath,
                mimeType = if (isPdf) "application/pdf" else "image/jpeg",
                status = PendingReceiptEntity.STATUS_PENDING
            )
            val id = pendingReceiptDao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun updatePendingReceiptStatus(id: Long, status: String, errorMessage: String?) {
        pendingReceiptDao.updateStatus(id, status, errorMessage)
    }

    suspend fun deletePendingReceipt(entity: PendingReceiptEntity) = withContext(Dispatchers.IO) {
        pendingReceiptDao.deleteById(entity.id)
        runCatching { File(entity.filePath).delete() }
    }

    // ---------- Garantijų seifas (filesDir/warranties/) ----------

    suspend fun copyImageToWarrantyVault(sourceImagePath: String?): String? = withContext(Dispatchers.IO) {
        if (sourceImagePath.isNullOrBlank()) return@withContext null
        val src = File(sourceImagePath)
        if (!src.exists()) return@withContext null
        val warrantiesDir = File(context.filesDir, "warranties").apply { if (!exists()) mkdirs() }
        if (src.parentFile?.absolutePath == warrantiesDir.absolutePath) {
            return@withContext src.absolutePath
        }
        val dest = File(warrantiesDir, "warranty_${System.currentTimeMillis()}.jpg")
        runCatching {
            src.copyTo(dest, overwrite = true)
            dest.absolutePath
        }.getOrNull()
    }

    fun getReceiptsImageDir(): File {
        return File(context.filesDir, "receipt_images").apply {
            if (!exists()) mkdirs()
        }
    }
}
