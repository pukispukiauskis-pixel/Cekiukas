package lt.cekiukas.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.ProductPriceNormalizer
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.components.ForestDateField
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate
import kotlin.math.roundToInt

// ---------- Pajamų įvedimas ----------

@Composable
fun IncomeDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, amount: Double, dateIso: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(LocalDate.now().toString()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedAmount = Formatters.parseDecimalInput(amountText)
    val isValid = parsedAmount != null && parsedAmount > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Naujos pajamos") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Suma (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Aprašymas") },
                    placeholder = { Text("pvz., Atlyginimas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ForestDateField(
                    value = Formatters.formatDateLt(dateIso),
                    label = "Data",
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedAmount?.let { onSave(title.trim().ifBlank { "Pajamos" }, it, dateIso) } },
                enabled = isValid
            ) {
                Text("Išsaugoti")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Atšaukti")
            }
        }
    )

    if (showDatePicker) {
        val currentLocal = runCatching { LocalDate.parse(dateIso) }.getOrElse { LocalDate.now() }
        ForestDatePickerDialog(
            initialDate = currentLocal,
            onDateSelected = { picked ->
                dateIso = picked.toString()
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

// ---------- Kainos patikrinimas („Ar čia tikrai akcija?“) ----------

private data class PriceMatch(
    val name: String,
    val genericName: String,
    val storeName: String,
    val dateIso: String,
    val date: LocalDate,
    val quantity: Double,
    val totalPrice: Double,
    val unitPrice: Double
)

/** „Ar čia tikrai akcija?“ – palygina parduotuvės kainą su paskutiniu pirkimu ir 6 mėn. vidurkiu Room DB. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PriceCheckDialog(
    receipts: List<ReceiptWithItems>,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var currentStorePriceText by remember { mutableStateOf("") }

    val quickSuggestions = remember(receipts) {
        receipts.flatMap { it.items }
            .mapNotNull { item ->
                if (item.name.isBlank()) null
                else item.genericName?.takeIf { it.isNotBlank() } ?: ProductPriceNormalizer.inferGenericName(item.name)
            }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key }
    }

    val matches = remember(query, receipts) {
        val q = query.trim().lowercase()
        if (q.length < 2) {
            emptyList()
        } else {
            receipts.flatMap { r ->
                val date = runCatching { LocalDate.parse(r.receipt.dateIso) }.getOrElse { LocalDate.now() }
                r.items
                    .mapNotNull { item ->
                        val generic = item.genericName?.takeIf { it.isNotBlank() }
                            ?: ProductPriceNormalizer.inferGenericName(item.name)
                        if (!item.name.lowercase().contains(q) && !generic.lowercase().contains(q)) {
                            return@mapNotNull null
                        }
                        PriceMatch(
                            name = item.name,
                            genericName = generic,
                            storeName = r.receipt.storeName,
                            dateIso = r.receipt.dateIso,
                            date = date,
                            quantity = item.quantity,
                            totalPrice = item.price,
                            unitPrice = if (item.quantity > 0.0) item.price / item.quantity else item.price
                        )
                    }
            }
                .sortedByDescending { it.dateIso }
                .take(40)
        }
    }

    val currentStorePrice = Formatters.parseDecimalInput(currentStorePriceText)?.takeIf { it > 0.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ar čia tikrai akcija?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Prekė") },
                    placeholder = { Text("pvz., Pienas, Kiaušiniai…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = currentStorePriceText,
                    onValueChange = { currentStorePriceText = it },
                    label = { Text("Dabartinė kaina parduotuvėje (€)") },
                    placeholder = { Text("pvz., 1,29") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (query.trim().length < 2 && quickSuggestions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickSuggestions.forEach { name ->
                            SuggestionChip(
                                onClick = { query = name },
                                label = { Text(name, maxLines = 1) }
                            )
                        }
                    }
                }

                when {
                    query.trim().length < 2 -> Text(
                        text = "Įveskite prekės pavadinimą arba pasirinkite iš sąrašo – palyginsime su jūsų 6 mėn. vidurkiu.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )

                    matches.isEmpty() -> Text(
                        text = "Tokios prekės jūsų čekiuose dar nėra.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )

                    else -> {
                        val latest = matches.first()
                        val cutoff6m = LocalDate.now().minusMonths(6)
                        val sixMonthMatches = matches.filter { !it.date.isBefore(cutoff6m) }.ifEmpty { matches }
                        val avg6m = sixMonthMatches.map { it.unitPrice }.average()

                        if (currentStorePrice != null && avg6m > 0.0) {
                            val diffPct = (((currentStorePrice - avg6m) / avg6m) * 100.0).roundToInt()
                            val isCheaper = diffPct <= 0
                            val verdictColor = if (isCheaper) ForestColors.Mint else ForestColors.Coral
                            val verdictText = when {
                                diffPct < 0 -> "$diffPct % · Gera kaina! Pigiau nei 6 mėn. vidurkis"
                                diffPct == 0 -> "0 % · Atitinka 6 mėn. vidurkį"
                                else -> "+$diffPct % · Brangiau nei 6 mėn. vidurkis"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = verdictColor.copy(alpha = 0.16f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = verdictText,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = verdictColor,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Text(
                            text = "Paskutinį kartą: ${Formatters.formatEur(latest.unitPrice)} · ${latest.storeName} (${Formatters.formatDateLt(latest.dateIso)})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ForestColors.TextPrimary
                        )
                        Text(
                            text = "6 mėn. vidurkis: ${Formatters.formatEur(avg6m)} · ${sixMonthMatches.size} pirk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.Mint
                        )
                        HorizontalDivider(color = ForestColors.CardBorder)
                        LazyColumn(modifier = Modifier.heightIn(max = 220.dp)) {
                            items(matches) { match ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = match.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ForestColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${match.storeName} · ${Formatters.formatDateLt(match.dateIso)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ForestColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    AutoResizeAmountText(
                                        text = Formatters.formatEur(match.unitPrice),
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Uždaryti")
            }
        }
    )
}
