package lt.cekiukas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.data.local.CategoryEntity
import lt.cekiukas.app.data.local.ReceiptItemEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.model.ProductDictionary
import lt.cekiukas.app.ui.components.CategoryChipBadge
import lt.cekiukas.app.ui.components.CategoryPickerDialog
import lt.cekiukas.app.ui.components.ForestDateField
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRecurringDialog(
    isIncome: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, amount: Double, dayOfMonth: Int, category: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var category by remember {
        mutableStateOf(
            if (isIncome) CategoryCatalog.KITA else CategoryCatalog.BUSTAS_IR_KOMUNALINES
        )
    }
    var catExpanded by remember { mutableStateOf(false) }

    val parsedAmount = Formatters.parseDecimalInput(amountText)
    val parsedDay = selectedDate.dayOfMonth
    val isValid = parsedAmount != null && parsedAmount > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isIncome) "Naujos pasikartojančios pajamos" else "Naujas pasikartojantis mokėjimas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Pavadinimas") },
                    placeholder = { Text(if (isIncome) "pvz., Atlyginimas" else "pvz., Nuoma, Internetas, Netflix") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Suma (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                ForestDateField(
                    value = "${Formatters.formatDateLt(selectedDate.toString())} (kiekvieno mėn. $parsedDay d.)",
                    label = "Data",
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isIncome) {
                    ExposedDropdownMenuBox(
                        expanded = catExpanded,
                        onExpandedChange = { catExpanded = !catExpanded }
                    ) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Kategorija") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = catExpanded,
                            onDismissRequest = { catExpanded = false }
                        ) {
                            CategoryCatalog.categories.forEach { def ->
                                DropdownMenuItem(
                                    text = { Text(def.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = def.icon,
                                            contentDescription = null,
                                            tint = def.color,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    onClick = {
                                        category = def.name
                                        catExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsedAmount != null) {
                        onSave(
                            title.trim().ifBlank { if (isIncome) "Pajamos" else "Mokėjimas" },
                            parsedAmount,
                            parsedDay,
                            category
                        )
                    }
                },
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
        ForestDatePickerDialog(
            initialDate = selectedDate,
            onDateSelected = { picked ->
                selectedDate = picked
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun UnrecognizedItemsDialog(
    receipts: List<ReceiptWithItems>,
    onAssignCategory: (item: ReceiptItemEntity, newCategory: String) -> Unit,
    onDismiss: () -> Unit
) {
    val unrecognized = remember(receipts) {
        receipts.flatMap { r ->
            r.items.filter { item ->
                val cat = CategoryCatalog.normalizeCategory(item.category)
                cat == CategoryCatalog.KITA || ProductDictionary.lookup(item.name) == null
            }
        }.distinctBy { it.id }.take(60)
    }

    var itemPendingCategory by remember { mutableStateOf<ReceiptItemEntity?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Neatpažintos prekės (${unrecognized.size})") },
        text = {
            if (unrecognized.isEmpty()) {
                Text(
                    text = "Visos jūsų čekių prekės jau atpažintos ir suskirstytos!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ForestColors.TextSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paspauskite prekę, kad priskirtumėte kategoriją – programėlė ją įsimins ateičiai.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )
                    HorizontalDivider(color = ForestColors.CardBorder)
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(unrecognized, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { itemPendingCategory = item }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ForestColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = Formatters.formatEur(item.price),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ForestColors.TextSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                CategoryChipBadge(
                                    category = CategoryCatalog.normalizeCategory(item.category),
                                    onClick = { itemPendingCategory = item }
                                )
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

    itemPendingCategory?.let { target ->
        CategoryPickerDialog(
            selectedCategory = target.category,
            onSelect = { newCat ->
                onAssignCategory(target, newCat)
                itemPendingCategory = null
            },
            onDismiss = { itemPendingCategory = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorDialog(
    title: String,
    initialName: String = "",
    initialIconKey: String = "shopping_cart",
    initialColorHex: Long = CategoryCatalog.colorPalette.first(),
    showIconAndColor: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, colorHex: Long) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedIconKey by remember { mutableStateOf(initialIconKey) }
    var selectedColorHex by remember { mutableStateOf(initialColorHex) }

    val previewColor = Color(selectedColorHex)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(previewColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CategoryCatalog.iconForKey(selectedIconKey),
                            contentDescription = null,
                            tint = previewColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Pavadinimas") },
                        placeholder = { Text("pvz., Kava, Sportas, Hobis") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (showIconAndColor) {
                    Text(
                        text = "Spalva",
                        style = MaterialTheme.typography.labelLarge,
                        color = ForestColors.TextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryCatalog.colorPalette.forEach { hex ->
                            val isSelected = hex == selectedColorHex
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (isSelected) Modifier.border(2.5.dp, ForestColors.TextPrimary, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { selectedColorHex = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Ikona",
                        style = MaterialTheme.typography.labelLarge,
                        color = ForestColors.TextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryCatalog.iconChoices.forEach { choice ->
                            val isSelected = choice.key == selectedIconKey
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) previewColor.copy(alpha = 0.25f)
                                        else ForestColors.Background
                                    )
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) previewColor else ForestColors.CardBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedIconKey = choice.key },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = choice.icon,
                                    contentDescription = choice.label,
                                    tint = if (isSelected) previewColor else ForestColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), selectedIconKey, selectedColorHex) },
                enabled = name.trim().isNotEmpty(),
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
