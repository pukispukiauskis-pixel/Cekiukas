package lt.cekiukas.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.ScreenHeader
import lt.cekiukas.app.ui.components.StoreBadge
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters

private data class ShelfProduct(
    val name: String,
    val category: String,
    val purchaseCount: Int,
    val lastUnitPrice: Double,
    val lastStore: String,
    val lastDateIso: String
)

/** „Lentyna“ – karkasas 2-ajam etapui: kol kas rodo dažniausiai perkamas prekes. */
@Composable
fun ShelfScreen(
    receipts: List<ReceiptWithItems>,
    modifier: Modifier = Modifier
) {
    val products = remember(receipts) { buildShelf(receipts) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "Lentyna",
                subtitle = "Jūsų dažniausiai perkamos prekės"
            )
        }

        item {
            ForestCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Storefront,
                        contentDescription = null,
                        tint = ForestColors.Amber,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Netrukus daugiau",
                            style = MaterialTheme.typography.titleSmall,
                            color = ForestColors.TextPrimary
                        )
                        Text(
                            text = "Kainų palyginimas tarp parduotuvių, mėgstamos prekės ir pirkinių sąrašai atsiras kitame etape.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary
                        )
                    }
                }
            }
        }

        if (products.isEmpty()) {
            item {
                ForestCard(contentPadding = PaddingValues(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Lentyna dar tuščia",
                            style = MaterialTheme.typography.titleMedium,
                            color = ForestColors.TextPrimary
                        )
                        Text(
                            text = "Nuskenuokite kelis čekius – čia atsiras dažniausiai perkamos prekės ir paskutinės jų kainos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "Dažniausiai perkamos",
                    style = MaterialTheme.typography.titleMedium,
                    color = ForestColors.TextPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(products, key = { it.name.lowercase() }) { product ->
                ForestCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StoreBadge(
                            name = product.name,
                            size = 38.dp,
                            color = CategoryCatalog.colorFor(product.category)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = ForestColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Pirkta ${product.purchaseCount} k. · ${product.lastStore}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatEur(product.lastUnitPrice),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary
                        )
                    }
                }
            }
        }
    }
}

private fun buildShelf(receipts: List<ReceiptWithItems>): List<ShelfProduct> {
    data class Purchase(val name: String, val category: String, val unitPrice: Double, val store: String, val dateIso: String)

    return receipts
        .flatMap { r ->
            r.items.map { item ->
                Purchase(
                    name = item.name.trim(),
                    category = CategoryCatalog.normalizeCategory(item.category),
                    unitPrice = if (item.quantity > 0.0) item.price / item.quantity else item.price,
                    store = r.receipt.storeName,
                    dateIso = r.receipt.dateIso
                )
            }
        }
        .filter { it.name.isNotBlank() }
        .groupBy { it.name.lowercase() }
        .map { (_, purchases) ->
            val last = purchases.maxBy { it.dateIso }
            ShelfProduct(
                name = last.name,
                category = last.category,
                purchaseCount = purchases.size,
                lastUnitPrice = last.unitPrice,
                lastStore = last.store,
                lastDateIso = last.dateIso
            )
        }
        .sortedWith(compareByDescending<ShelfProduct> { it.purchaseCount }.thenByDescending { it.lastDateIso })
        .take(25)
}
