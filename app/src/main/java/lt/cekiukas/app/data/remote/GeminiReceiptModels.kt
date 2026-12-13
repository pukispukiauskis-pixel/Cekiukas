package lt.cekiukas.app.data.remote

import kotlinx.serialization.Serializable
import lt.cekiukas.app.data.model.CategoryCatalog
import java.time.LocalDate
import java.util.UUID

@Serializable
data class ParsedReceiptResponse(
    val storeName: String = "",
    val date: String = "",
    val totalAmount: Double = 0.0,
    val discountSaved: Double = 0.0,
    val loyaltyUsed: Double = 0.0,
    val loyaltyEarned: Double = 0.0,
    val category: String = CategoryCatalog.KITA,
    val items: List<ParsedReceiptItem> = emptyList()
)

@Serializable
data class ParsedReceiptItem(
    val name: String = "",
    val price: Double = 0.0,
    val unitPrice: Double = 0.0,
    val quantity: Double = 1.0,
    val category: String = CategoryCatalog.KITA,
    val subcategory: String = "Kita"
)

data class ReceiptDraft(
    val existingReceiptId: Long = 0L,
    val storeName: String = "",
    val dateIso: String = LocalDate.now().toString(),
    val totalAmount: Double = 0.0,
    val discountSaved: Double = 0.0,
    val loyaltyUsed: Double = 0.0,
    val loyaltyEarned: Double = 0.0,
    val primaryCategory: String = CategoryCatalog.MAISTAS,
    val imagePath: String? = null,
    val items: List<ReceiptItemDraft> = emptyList()
)

data class ReceiptItemDraft(
    val localId: String = UUID.randomUUID().toString(),
    val name: String = "",
    val price: Double = 0.0,
    val quantity: Double = 1.0,
    val category: String = CategoryCatalog.MAISTAS,
    val subcategory: String = "Kita (maistas)"
)
