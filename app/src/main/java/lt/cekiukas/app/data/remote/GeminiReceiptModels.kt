package lt.cekiukas.app.data.remote

import kotlinx.serialization.Serializable
import lt.cekiukas.app.data.model.CategoryCatalog
import java.time.LocalDate
import java.util.UUID

@Serializable
data class ParsedReceiptResponse(
    val storeName: String? = null,
    val date: String? = null,
    val totalAmount: Double? = null,
    val discountSaved: Double? = null,
    val loyaltyUsed: Double? = null,
    val loyaltyEarned: Double? = null,
    val depositAmount: Double? = null,
    val category: String? = null,
    val items: List<ParsedReceiptItem>? = null
)

@Serializable
data class ParsedReceiptItem(
    val name: String? = null,
    val price: Double? = null,
    val unitPrice: Double? = null,
    val quantity: Double? = null,
    val category: String? = null,
    val subcategory: String? = null,
    val genericName: String? = null,
    val specificName: String? = null,
    val packageSize: Double? = null,
    val baseUnit: String? = null
)

data class ReceiptDraft(
    val existingReceiptId: Long = 0L,
    val storeName: String = "",
    val dateIso: String = LocalDate.now().toString(),
    val totalAmount: Double = 0.0,
    val discountSaved: Double = 0.0,
    val loyaltyUsed: Double = 0.0,
    val loyaltyEarned: Double = 0.0,
    val depositAmount: Double = 0.0,
    val isWarranty: Boolean = false,
    val warrantyMonths: Int = 24,
    val warrantyImagePath: String? = null,
    val primaryCategory: String = CategoryCatalog.MAISTAS,
    val imagePath: String? = null,
    val scanEngineLabel: String? = null,
    val isOfflineScan: Boolean = false,
    val items: List<ReceiptItemDraft> = emptyList()
)

data class ReceiptItemDraft(
    val localId: String = UUID.randomUUID().toString(),
    val name: String = "",
    val price: Double = 0.0,
    val quantity: Double = 1.0,
    val category: String = CategoryCatalog.MAISTAS,
    val subcategory: String = "Kita (maistas)",
    val genericName: String? = null,
    val specificName: String? = null,
    val packageSize: Double? = null,
    val baseUnit: String? = null,
    val normalizedPrice: Double? = null,
    val priceSpikePercent: Int? = null
)
