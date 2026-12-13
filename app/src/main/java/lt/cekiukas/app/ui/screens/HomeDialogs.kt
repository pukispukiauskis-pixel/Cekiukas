package lt.cekiukas.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import lt.cekiukas.app.ui.components.ForestDateField
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate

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

// ---------- Kainos patikrinimas ----------

private data class PriceMatch(
    val name: String,
    val storeName: String,
    val dateIso: String,
    val quantity: Double,
    val totalPrice: Double,
    val unitPrice: Double
)

/** Paieška per visus anksčiau nuskenuotus čekius: kiek prekė kainavo ir kur pigiausia. */
@Composable
fun PriceCheckDialog(
    receipts: List<ReceiptWithItems>,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val matches = remember(query, receipts) {
        val q = query.trim().lowercase()
        if (q.length < 2) {
            emptyList()
        } else {
            receipts.flatMap { r ->
                r.items
                    .filter { it.name.lowercase().contains(q) }
                    .map { item ->
                        PriceMatch(
                            name = item.name,
                            storeName = r.receipt.storeName,
                            dateIso = r.receipt.dateIso,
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Patikrinti kainą") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Prekės pavadinimas…") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                when {
                    query.trim().length < 2 -> Text(
                        text = "Įveskite bent 2 raides – parodysime, kiek ši prekė kainavo anksčiau ir kur buvo pigiausia.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )

                    matches.isEmpty() -> Text(
                        text = "Tokios prekės jūsų čekiuose dar nėra.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )

                    else -> {
                        val cheapest = matches.minBy { it.unitPrice }
                        val average = matches.map { it.unitPrice }.average()
                        Text(
                            text = "Pigiausia: ${Formatters.formatEur(cheapest.unitPrice)} · ${cheapest.storeName}, " +
                                Formatters.formatDateLt(cheapest.dateIso),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ForestColors.Mint
                        )
                        Text(
                            text = "Vidutinė kaina: ${Formatters.formatEur(average)} · ${matches.size} pirk.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary
                        )
                        HorizontalDivider(color = ForestColors.CardBorder)
                        LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                            items(matches) { match ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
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
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = Formatters.formatEur(match.unitPrice),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = ForestColors.TextPrimary
                                        )
                                        if (match.quantity != 1.0) {
                                            Text(
                                                text = "${Formatters.formatQuantity(match.quantity)} × = " +
                                                    Formatters.formatEur(match.totalPrice),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ForestColors.TextSecondary
                                            )
                                        }
                                    }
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
