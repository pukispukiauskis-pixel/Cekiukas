package lt.cekiukas.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "receipts")
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val storeName: String,
    /** ISO date format YYYY-MM-DD */
    val dateIso: String,
    val totalAmount: Double,
    val imagePath: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0.0")
    val discountSaved: Double = 0.0,
    @ColumnInfo(defaultValue = "0.0")
    val loyaltyUsed: Double = 0.0,
    @ColumnInfo(defaultValue = "0.0")
    val loyaltyEarned: Double = 0.0,
    @ColumnInfo(defaultValue = "0")
    val isWarranty: Boolean = false,
    val warrantyMonths: Int? = null,
    val warrantyImagePath: String? = null,
    @ColumnInfo(defaultValue = "0.0")
    val depositAmount: Double = 0.0,
    @ColumnInfo(defaultValue = "0")
    val isWithoutReceipt: Boolean = false,
    val attachmentImagePath: String? = null,
    @ColumnInfo(defaultValue = "0")
    val warrantyNotified: Boolean = false
)

@Entity(
    tableName = "receipt_items",
    foreignKeys = [
        ForeignKey(
            entity = ReceiptEntity::class,
            parentColumns = ["id"],
            childColumns = ["receiptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["receiptId"]), Index(value = ["category"])]
)
data class ReceiptItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val receiptId: Long = 0,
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

data class ReceiptWithItems(
    @Embedded val receipt: ReceiptEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "receiptId"
    )
    val items: List<ReceiptItemEntity>
)

data class CategorySpendingRow(
    val category: String,
    val subcategory: String,
    val totalAmount: Double,
    val itemCount: Int
)
