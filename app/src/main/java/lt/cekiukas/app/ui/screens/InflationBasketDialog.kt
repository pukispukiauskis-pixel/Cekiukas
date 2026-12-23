package lt.cekiukas.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import lt.cekiukas.app.data.local.InflationItemEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.ProductDictionary
import lt.cekiukas.app.ui.InflationBasketItemUi
import lt.cekiukas.app.ui.InflationStats
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun InflationBasketDialog(
    stats: InflationStats,
    allReceipts: List<ReceiptWithItems>,
    onUpsertItem: (id: Long, name: String, basePrice: Double, currentPrice: Double, monthlyQty: Double) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onSaveExpectedPercent: (Double?) -> Unit,
    onDismiss: () -> Unit
) {
    var expectedInput by remember(stats.expectedInflationPercent) {
        mutableStateOf(
            stats.expectedInflationPercent?.let {
                String.format(Locale.US, "%.1f", it)
            }.orEmpty()
        )
    }
    var showAddManual by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<InflationItemEntity?>(null) }
    var showReceiptPicker by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ForestColors.Card,
            border = BorderStroke(1.dp, ForestColors.CardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Infliacijos krepšelis",
                        style = MaterialTheme.typography.titleLarge,
                        color = ForestColors.TextPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Uždaryti",
                            tint = ForestColors.TextSecondary
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Bendras poveikio skydelis
                    item(key = "impact_summary") {
                        val headlinePct = stats.headlinePercent
                        val monthlyImpact = stats.monthlyImpactEur
                        val yearlyImpact = stats.yearlyImpactEur

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(ForestColors.Background)
                                .padding(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (headlinePct != null && monthlyImpact != null && yearlyImpact != null) {
                                    val impactColor = when {
                                        monthlyImpact > 0.0 -> ForestColors.Coral
                                        monthlyImpact < 0.0 -> ForestColors.Mint
                                        else -> ForestColors.TextPrimary
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        AutoResizeAmountText(
                                            text = formatSignedPct(headlinePct),
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = impactColor
                                        )
                                        if (stats.basketItems.isNotEmpty()) {
                                            AutoResizeAmountText(
                                                text = "${Formatters.formatEur(stats.basketOldMonthlyTotal)} → ${Formatters.formatEur(stats.basketNewMonthlyTotal)}/mėn.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ForestColors.TextSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Poveikis: ${formatSignedEur(monthlyImpact)}/mėn. (${formatSignedEur(yearlyImpact)}/metus)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = impactColor
                                    )
                                } else {
                                    Text(
                                        text = "Pridėkite bent 1 prekę arba įveskite numatomą infliaciją (%)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ForestColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Greitas bendros infliacijos įvedimo laukelis
                    item(key = "quick_expected") {
                        val liveParsed = Formatters.parseDecimalInput(expectedInput)
                        val base = stats.monthlyExpenseBase
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = expectedInput,
                                    onValueChange = { expectedInput = it },
                                    label = { Text("Numatoma infliacija, %") },
                                    placeholder = { Text("pvz., 5,0") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    trailingIcon = {
                                        if (expectedInput.isNotEmpty()) {
                                            IconButton(
                                                onClick = {
                                                    expectedInput = ""
                                                    onSaveExpectedPercent(null)
                                                }
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = "Išvalyti")
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        onSaveExpectedPercent(Formatters.parseDecimalInput(expectedInput))
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ForestColors.Mint,
                                        contentColor = ForestColors.OnAccent
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.height(52.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = "Pritaikyti")
                                }
                            }

                            if (liveParsed != null && base > 0.0) {
                                val projMonth = ((base * (liveParsed / 100.0)) * 100.0).roundToInt() / 100.0
                                val projYear = ((projMonth * 12.0) * 100.0).roundToInt() / 100.0
                                val projColor = if (projMonth > 0.0) ForestColors.Coral else ForestColors.Mint
                                Text(
                                    text = "Poveikis bendroms mėn. išlaidoms (${Formatters.formatEur(base)}): " +
                                        "${formatSignedEur(projMonth)}/mėn. (${formatSignedEur(projYear)}/metus)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = projColor
                                )
                            }
                        }
                    }

                    // Mygtukai: + Pridėti prekę | Iš čekių
                    item(key = "actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showAddManual = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ForestColors.Mint,
                                    contentColor = ForestColors.OnAccent
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pridėti prekę", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showReceiptPicker = true },
                                enabled = allReceipts.any { it.items.isNotEmpty() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Iš čekių", maxLines = 1)
                            }
                        }
                    }

                    // Vartotojo krepšelio prekių sąrašas
                    if (stats.basketItems.isNotEmpty()) {
                        item(key = "basket_header") {
                            Text(
                                text = "Jūsų krepšelio prekės (${stats.basketItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = ForestColors.TextSecondary
                            )
                        }
                        items(stats.basketItems, key = { it.entity.id }) { itemUi ->
                            InflationBasketItemRow(
                                item = itemUi,
                                onEdit = { editingItem = itemUi.entity },
                                onDelete = { onDeleteItem(itemUi.entity.id) }
                            )
                        }
                    }

                    // Automatiškai palygintos čekių prekės (jei jų yra)
                    if (stats.allMovers.isNotEmpty()) {
                        item(key = "receipt_movers_header") {
                            HorizontalDivider(color = ForestColors.CardBorder)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Sutampančios prekių kainos iš čekių (${stats.allMovers.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = ForestColors.TextSecondary
                            )
                        }
                        items(stats.allMovers) { mover ->
                            val color = if (mover.changePercent > 0.0) ForestColors.Coral else ForestColors.Mint
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mover.productName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ForestColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.formatEur(mover.previousUnitPrice)} → ${Formatters.formatEur(mover.currentUnitPrice)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ForestColors.TextSecondary
                                    )
                                }
                                Text(
                                    text = formatSignedPct(mover.changePercent),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = color
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddManual) {
        InflationItemEditorDialog(
            initial = null,
            onDismiss = { showAddManual = false },
            onSave = { name, basePrice, currentPrice, qty ->
                onUpsertItem(0L, name, basePrice, currentPrice, qty)
                showAddManual = false
            }
        )
    }

    editingItem?.let { item ->
        InflationItemEditorDialog(
            initial = item,
            onDismiss = { editingItem = null },
            onSave = { name, basePrice, currentPrice, qty ->
                onUpsertItem(item.id, name, basePrice, currentPrice, qty)
                editingItem = null
            }
        )
    }

    if (showReceiptPicker) {
        PickFromReceiptsDialog(
            receipts = allReceipts,
            onPick = { name, basePrice, currentPrice, monthlyQty ->
                showReceiptPicker = false
                editingItem = InflationItemEntity(
                    id = 0L,
                    name = name,
                    basePrice = basePrice,
                    currentPrice = currentPrice,
                    monthlyQuantity = monthlyQty
                )
            },
            onDismiss = { showReceiptPicker = false }
        )
    }
}

@Composable
private fun InflationBasketItemRow(
    item: InflationBasketItemUi,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val diffColor = when {
        item.monthlyImpactEur > 0.0 -> ForestColors.Coral
        item.monthlyImpactEur < 0.0 -> ForestColors.Mint
        else -> ForestColors.TextSecondary
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ForestColors.Background)
            .clickable(onClick = onEdit)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.entity.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = ForestColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = diffColor.copy(alpha = 0.16f)
                    ) {
                        AutoResizeAmountText(
                            text = formatSignedPct(item.changePercent),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = diffColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${Formatters.formatEur(item.entity.basePrice)} → ${Formatters.formatEur(item.entity.currentPrice)} · " +
                        "${Formatters.formatQuantity(item.entity.monthlyQuantity)} vnt./mėn.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                Text(
                    text = "${formatSignedEur(item.unitDiffEur)}/vnt. · ${formatSignedEur(item.monthlyImpactEur)}/mėn.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = diffColor
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Redaguoti",
                    tint = ForestColors.TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Ištrinti",
                    tint = ForestColors.Coral,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun InflationItemEditorDialog(
    initial: InflationItemEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, basePrice: Double, currentPrice: Double, monthlyQty: Double) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var basePriceText by remember {
        mutableStateOf(initial?.basePrice?.takeIf { it > 0.0 }?.let(Formatters::formatPriceInput).orEmpty())
    }
    var currentPriceText by remember {
        mutableStateOf(initial?.currentPrice?.takeIf { it > 0.0 }?.let(Formatters::formatPriceInput).orEmpty())
    }
    var qtyText by remember {
        mutableStateOf(Formatters.formatQuantity(initial?.monthlyQuantity ?: 1.0))
    }

    val base = Formatters.parseDecimalInput(basePriceText)
    val curr = Formatters.parseDecimalInput(currentPriceText)
    val qty = Formatters.parseDecimalInput(qtyText) ?: 1.0
    val valid = name.trim().isNotEmpty() && base != null && base > 0.0 && curr != null && curr >= 0.0 && qty > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial == null || initial.id == 0L) "Pridėti į infliacijos krepšelį" else "Redaguoti prekę")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Prekė arba išlaida") },
                    placeholder = { Text("pvz., Pienas, Kava, Dyzelinas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = basePriceText,
                        onValueChange = { basePriceText = it },
                        label = { Text("Ankstesnė €") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currentPriceText,
                        onValueChange = { currentPriceText = it },
                        label = { Text("Dabartinė €") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Perkamas kiekis per mėnesį (pvz., 4)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                if (base != null && base > 0.0 && curr != null && qty > 0.0) {
                    val unitDiff = ((curr - base) * 100.0).roundToInt() / 100.0
                    val monthDiff = ((unitDiff * qty) * 100.0).roundToInt() / 100.0
                    val pct = (((curr - base) / base) * 1000.0).roundToInt() / 10.0
                    val color = if (monthDiff > 0.0) ForestColors.Coral else ForestColors.Mint
                    Text(
                        text = "${formatSignedPct(pct)} · ${formatSignedEur(unitDiff)}/vnt. · ${formatSignedEur(monthDiff)}/mėn.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = color
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val b = base
                    val c = curr
                    if (b != null && b > 0.0 && c != null && c >= 0.0 && qty > 0.0 && name.trim().isNotEmpty()) {
                        onSave(name.trim(), b, c, qty)
                    }
                },
                enabled = valid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestColors.Mint,
                    contentColor = ForestColors.OnAccent
                )
            ) {
                Text("Išsaugoti", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Atšaukti")
            }
        }
    )
}

private data class ReceiptProductCandidate(
    val name: String,
    val earliestUnitPrice: Double,
    val latestUnitPrice: Double,
    val purchaseCount: Int
)

@Composable
private fun PickFromReceiptsDialog(
    receipts: List<ReceiptWithItems>,
    onPick: (name: String, basePrice: Double, currentPrice: Double, monthlyQty: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val candidates = remember(receipts) {
        receipts
            .sortedBy { it.receipt.dateIso }
            .flatMap { r ->
                r.items.mapNotNull { item ->
                    if (item.name.isBlank() || item.price <= 0.0) return@mapNotNull null
                    val qty = if (item.quantity > 0.0) item.quantity else 1.0
                    val unitPrice = ((item.price / qty) * 100.0).roundToInt() / 100.0
                    Triple(ProductDictionary.normalizeProductKey(item.name), item.name.trim(), unitPrice)
                }
            }
            .groupBy { it.first }
            .map { (_, entries) ->
                ReceiptProductCandidate(
                    name = entries.last().second,
                    earliestUnitPrice = entries.first().third,
                    latestUnitPrice = entries.last().third,
                    purchaseCount = entries.size
                )
            }
            .sortedByDescending { it.purchaseCount }
    }

    val filtered = remember(candidates, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) candidates.take(40)
        else candidates.filter { it.name.lowercase().contains(q) }.take(40)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pasirinkti prekę iš čekių") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Ieškoti prekės…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "Prekių nerasta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(filtered, key = { it.name.lowercase() }) { cand ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onPick(
                                            cand.name,
                                            cand.earliestUnitPrice,
                                            cand.latestUnitPrice,
                                            cand.purchaseCount.toDouble().coerceAtMost(8.0)
                                        )
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cand.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ForestColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Pirkta ${cand.purchaseCount} k. · ${Formatters.formatEur(cand.earliestUnitPrice)} → ${Formatters.formatEur(cand.latestUnitPrice)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ForestColors.TextSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Pridėti",
                                    tint = ForestColors.Mint
                                )
                            }
                            HorizontalDivider(color = ForestColors.CardBorder)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Uždaryti")
            }
        }
    )
}

private fun formatSignedPct(value: Double): String {
    val sign = if (value > 0.0) "+" else ""
    return "$sign${String.format(Locale.forLanguageTag("lt-LT"), "%.1f", value)} %"
}

private fun formatSignedEur(value: Double): String {
    val sign = if (value > 0.0) "+" else ""
    return "$sign${Formatters.formatEur(value)}"
}
