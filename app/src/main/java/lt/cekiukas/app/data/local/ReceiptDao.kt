package lt.cekiukas.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReceiptDao {

    @Transaction
    @Query("SELECT * FROM receipts ORDER BY dateIso DESC, createdAt DESC")
    fun observeAllReceiptsWithItems(): Flow<List<ReceiptWithItems>>

    @Transaction
    @Query("SELECT * FROM receipts WHERE id = :receiptId")
    fun observeReceiptWithItems(receiptId: Long): Flow<ReceiptWithItems?>

    @Transaction
    @Query("SELECT * FROM receipts WHERE id = :receiptId")
    suspend fun getReceiptWithItems(receiptId: Long): ReceiptWithItems?

    @Query("SELECT * FROM receipts WHERE dateIso LIKE :yearMonthPrefix || '%' ORDER BY dateIso DESC, createdAt DESC")
    fun observeReceiptsByMonth(yearMonthPrefix: String): Flow<List<ReceiptEntity>>

    @Query(
        """
        SELECT ri.category AS category,
               ri.subcategory AS subcategory,
               SUM(ri.price) AS totalAmount,
               COUNT(ri.id) AS itemCount
        FROM receipt_items ri
        INNER JOIN receipts r ON r.id = ri.receiptId
        WHERE r.dateIso LIKE :yearMonthPrefix || '%'
        GROUP BY ri.category, ri.subcategory
        ORDER BY totalAmount DESC
        """
    )
    fun observeMonthlyCategoryBreakdown(yearMonthPrefix: String): Flow<List<CategorySpendingRow>>

    @Query("SELECT COALESCE(SUM(totalAmount), 0.0) FROM receipts WHERE dateIso LIKE :yearMonthPrefix || '%'")
    fun observeMonthlyTotal(yearMonthPrefix: String): Flow<Double>

    @Query("SELECT COUNT(*) FROM receipts WHERE dateIso LIKE :yearMonthPrefix || '%'")
    fun observeMonthlyReceiptCount(yearMonthPrefix: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: ReceiptEntity): Long

    @Update
    suspend fun updateReceipt(receipt: ReceiptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ReceiptItemEntity>)

    @Query("UPDATE receipt_items SET category = :newCategory, subcategory = :newSubcategory WHERE receiptId = :receiptId")
    suspend fun updateItemsCategory(receiptId: Long, newCategory: String, newSubcategory: String)

    @Query("UPDATE receipt_items SET category = :newCategory, subcategory = :newSubcategory WHERE id = :itemId")
    suspend fun updateSingleItemCategory(itemId: Long, newCategory: String, newSubcategory: String)

    @Query("UPDATE receipt_items SET genericName = :genericName WHERE id = :itemId")
    suspend fun updateItemGenericName(itemId: Long, genericName: String)

    @Query("UPDATE receipt_items SET genericName = :genericName WHERE id IN (:itemIds)")
    suspend fun updateItemsGenericName(itemIds: List<Long>, genericName: String)

    @Query("UPDATE receipt_items SET specificName = :specificName WHERE id = :itemId")
    suspend fun updateItemSpecificName(itemId: Long, specificName: String)

    @Query("UPDATE receipt_items SET specificName = :specificName WHERE id IN (:itemIds)")
    suspend fun updateItemsSpecificName(itemIds: List<Long>, specificName: String)

    @Query("UPDATE receipt_items SET category = :newName WHERE category = :oldName")
    suspend fun renameItemCategory(oldName: String, newName: String)

    @Query("UPDATE receipt_items SET subcategory = :newSub WHERE category = :categoryName AND subcategory = :oldSub")
    suspend fun renameItemSubcategory(categoryName: String, oldSub: String, newSub: String)

    @Query("UPDATE receipt_items SET category = :fallbackCategory, subcategory = :fallbackSubcategory WHERE category = :deletedCategory")
    suspend fun reassignDeletedCategory(
        deletedCategory: String,
        fallbackCategory: String,
        fallbackSubcategory: String
    )

    @Query("UPDATE receipt_items SET subcategory = :fallbackSubcategory WHERE category = :parentCategory AND subcategory = :deletedSubcategory")
    suspend fun reassignDeletedSubcategory(
        parentCategory: String,
        deletedSubcategory: String,
        fallbackSubcategory: String
    )

    @Transaction
    @Query("SELECT * FROM receipts ORDER BY dateIso DESC, createdAt DESC")
    suspend fun getAllReceiptsWithItems(): List<ReceiptWithItems>

    @Query("DELETE FROM receipts")
    suspend fun deleteAllReceipts()

    @Query("SELECT * FROM receipt_items")
    suspend fun getAllItems(): List<ReceiptItemEntity>

    @Query("DELETE FROM receipt_items WHERE receiptId = :receiptId")
    suspend fun deleteItemsByReceiptId(receiptId: Long)

    @Query("DELETE FROM receipts WHERE id = :receiptId")
    suspend fun deleteReceiptById(receiptId: Long)

    @Query("UPDATE receipts SET warrantyNotified = 1 WHERE id = :receiptId")
    suspend fun markWarrantyNotified(receiptId: Long)

    @Transaction
    suspend fun saveReceiptWithItems(receipt: ReceiptEntity, items: List<ReceiptItemEntity>): Long {
        val receiptId = if (receipt.id == 0L) {
            insertReceipt(receipt)
        } else {
            updateReceipt(receipt)
            deleteItemsByReceiptId(receipt.id)
            receipt.id
        }
        val itemsWithParent = items.map { it.copy(id = 0, receiptId = receiptId) }
        insertItems(itemsWithParent)
        return receiptId
    }

    @Transaction
    suspend fun updateReceiptCategorySafely(
        receiptId: Long,
        newCategory: String,
        newSubcategory: String
    ) {
        val existing = getReceiptWithItems(receiptId) ?: return
        if (existing.items.isEmpty()) {
            insertItems(
                listOf(
                    ReceiptItemEntity(
                        receiptId = receiptId,
                        name = existing.receipt.storeName.ifBlank { "Išlaidos" },
                        price = existing.receipt.totalAmount,
                        quantity = 1.0,
                        category = newCategory,
                        subcategory = newSubcategory
                    )
                )
            )
        } else {
            updateItemsCategory(receiptId, newCategory, newSubcategory)
        }
    }
}
