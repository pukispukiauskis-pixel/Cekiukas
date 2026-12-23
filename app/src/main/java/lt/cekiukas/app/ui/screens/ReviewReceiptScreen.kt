package lt.cekiukas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import lt.cekiukas.app.data.local.ReceiptWithItems
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.remote.ReceiptDraft
import lt.cekiukas.app.data.remote.ReceiptItemDraft
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.components.CategoryChipBadge
import lt.cekiukas.app.ui.components.CategoryIconCircle
import lt.cekiukas.app.ui.components.CategoryPickerDialog
import lt.cekiukas.app.ui.components.ForestDateField
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.io.File
import java.time.LocalDate
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewReceiptScreen(
    draft: ReceiptDraft,
    duplicateCandidate: ReceiptWithItems? = null,
    onStoreNameChange: (String) -> Unit,
    onDateChange: (String) -> Unit,
    onTotalChange: (Double) -> Unit,
    onDiscountSavedChange: (Double) -> Unit,
    onLoyaltyUsedChange: (Double) -> Unit,
    onLoyaltyEarnedChange: (Double) -> Unit,
    onDepositAmountChange: (Double) -> Unit,
    onWarrantyChange: (Boolean, Int) -> Unit,
    onPrimaryCategoryChange: (String) -> Unit,
    onRecalculateTotal: () -> Unit,
    onUpsertItem: (ReceiptItemDraft) -> Unit,
    onLearnCategoryRule: (itemName: String, category: String, subcategory: String) -> Unit = { _, _, _ -> },
    onDeleteItem: (String) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var editingItem by remember { mutableStateOf<ReceiptItemDraft?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showReceiptCategoryPicker by remember { mutableStateOf(false) }
    var showDuplicateDialog by remember { mutableStateOf(false) }
    var totalText by remember(draft.totalAmount) {
        mutableStateOf(Formatters.formatPriceInput(draft.totalAmount))
    }
    var discountText by remember(draft.discountSaved) {
        mutableStateOf(if (draft.discountSaved > 0.0) Formatters.formatPriceInput(draft.discountSaved) else "")
    }
    var loyaltyUsedText by remember(draft.loyaltyUsed) {
        mutableStateOf(if (draft.loyaltyUsed > 0.0) Formatters.formatPriceInput(draft.loyaltyUsed) else "")
    }
    var loyaltyEarnedText by remember(draft.loyaltyEarned) {
        mutableStateOf(if (draft.loyaltyEarned > 0.0) Formatters.formatPriceInput(draft.loyaltyEarned) else "")
    }
    var depositText by remember(draft.depositAmount) {
        mutableStateOf(if (draft.depositAmount > 0.0) Formatters.formatPriceInput(draft.depositAmount) else "")
    }

    val itemsSum = draft.items.sumOf { it.price }
    val sumDiffers = abs(itemsSum - draft.totalAmount) > 0.015

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (draft.existingReceiptId == 0L) "Patikrinkite čekį" else "Redaguoti čekį"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atgal")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Iš viso (${draft.items.size} prek.)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AutoResizeAmountText(
                            text = Formatters.formatEur(draft.totalAmount),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = {
                            if (duplicateCandidate != null) {
                                showDuplicateDialog = true
                            } else {
                                onSave()
                            }
                        },
                        enabled = draft.items.isNotEmpty() || draft.totalAmount > 0.0,
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Išsaugoti čekį")
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Skaidrus pranešimo ženkliukas apie suveikusį nuskaitymo variklį (DI arba Offline OCR)
            if (!draft.scanEngineLabel.isNullOrBlank()) {
                item(key = "scan_engine_badge") {
                    val accent = if (draft.isOfflineScan) ForestColors.ChampagneGold else ForestColors.Mint
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (draft.isOfflineScan) Icons.Default.DocumentScanner else Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = draft.scanEngineLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accent
                        )
                    }
                }
            }

            // Optional receipt thumbnail
            if (!draft.imagePath.isNullOrBlank()) {
                item {
                    val file = File(draft.imagePath)
                    if (file.exists()) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        ) {
                            AsyncImage(
                                model = file,
                                contentDescription = "Nufotografuotas čekis",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            // Prominent Receipt Category Card (1-tap override if AI misclassified)
            item {
                val catDef = CategoryCatalog.definitionFor(draft.primaryCategory)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showReceiptCategoryPicker = true },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = catDef.color.copy(alpha = 0.12f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryIconCircle(
                            category = catDef.name,
                            size = 42.dp,
                            iconSize = 22.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Čekio kategorija",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = catDef.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = catDef.color
                            )
                        }
                        FilledTonalButton(onClick = { showReceiptCategoryPicker = true }) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Keisti")
                        }
                    }
                }
            }

            // Receipt metadata card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.storeName,
                            onValueChange = onStoreNameChange,
                            label = { Text("Parduotuvė / tiekėjas") },
                            placeholder = { Text("pvz., Maxima, Circle K, Ignitis") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ForestDateField(
                                value = Formatters.formatDateLt(draft.dateIso),
                                label = "Data",
                                onClick = { showDatePicker = true },
                                modifier = Modifier.weight(1.25f)
                            )

                            OutlinedTextField(
                                value = totalText,
                                onValueChange = { input ->
                                    totalText = input
                                    Formatters.parseDecimalInput(input)?.let(onTotalChange)
                                },
                                label = { Text("Suma (€)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(0.85f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = discountText,
                                onValueChange = { input ->
                                    discountText = input
                                    onDiscountSavedChange(Formatters.parseDecimalInput(input) ?: 0.0)
                                },
                                label = { Text("Nuolaida €") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = loyaltyUsedText,
                                onValueChange = { input ->
                                    loyaltyUsedText = input
                                    onLoyaltyUsedChange(Formatters.parseDecimalInput(input) ?: 0.0)
                                },
                                label = { Text("Panaud. loj.") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = loyaltyEarnedText,
                                onValueChange = { input ->
                                    loyaltyEarnedText = input
                                    onLoyaltyEarnedChange(Formatters.parseDecimalInput(input) ?: 0.0)
                                },
                                label = { Text("Sukaup. loj.") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = depositText,
                            onValueChange = { input ->
                                depositText = input
                                onDepositAmountChange(Formatters.parseDecimalInput(input) ?: 0.0)
                            },
                            label = { Text("Taros užstatas (€)") },
                            placeholder = { Text("pvz., 0,20") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (sumDiffers) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Prekių suma: ${Formatters.formatEur(itemsSum)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(onClick = onRecalculateTotal) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Sulyginti sumą")
                                }
                            }
                        }
                    }
                }
            }

            // Garantijų seifo jungiklis (12 / 24 / 36 mėn.)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = if (draft.isWarranty) ForestColors.Mint else ForestColors.TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Išsaugoti kaip garantiją",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ForestColors.TextPrimary
                                )
                                Text(
                                    text = "Čekio nuotrauka bus išsaugota garantijų seife",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestColors.TextSecondary
                                )
                            }
                            Switch(
                                checked = draft.isWarranty,
                                onCheckedChange = { checked -> onWarrantyChange(checked, draft.warrantyMonths) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ForestColors.OnAccent,
                                    checkedTrackColor = ForestColors.Mint
                                )
                            )
                        }

                        if (draft.isWarranty) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(12, 24, 36).forEach { months ->
                                    val selected = draft.warrantyMonths == months
                                    val shape = RoundedCornerShape(12.dp)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(shape)
                                            .background(if (selected) ForestColors.Mint else Color.Transparent)
                                            .border(
                                                1.dp,
                                                if (selected) ForestColors.Mint else ForestColors.CardBorder,
                                                shape
                                            )
                                            .clickable { onWarrantyChange(true, months) }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$months mėn.",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) ForestColors.OnAccent else ForestColors.TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Prekės (${draft.items.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    FilledTonalButton(
                        onClick = {
                            editingItem = ReceiptItemDraft(
                                name = "",
                                price = 0.0,
                                quantity = 1.0,
                                category = draft.primaryCategory,
                                subcategory = CategoryCatalog.subcategoriesFor(draft.primaryCategory).first()
                            )
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pridėti prekę")
                    }
                }
            }

            items(draft.items, key = { it.localId }) { item ->
                DraftItemCard(
                    item = item,
                    onEdit = { editingItem = item },
                    onDelete = { onDeleteItem(item.localId) }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showReceiptCategoryPicker) {
        CategoryPickerDialog(
            selectedCategory = draft.primaryCategory,
            onSelect = { newCat ->
                onPrimaryCategoryChange(newCat)
                showReceiptCategoryPicker = false
            },
            onDismiss = { showReceiptCategoryPicker = false }
        )
    }

    if (showDatePicker) {
        val currentLocal = runCatching { LocalDate.parse(draft.dateIso) }.getOrElse { LocalDate.now() }
        ForestDatePickerDialog(
            initialDate = currentLocal,
            onDateSelected = { picked ->
                onDateChange(picked.toString())
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    editingItem?.let { itemToEdit ->
        ItemEditDialog(
            item = itemToEdit,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                val categoryChanged = !updated.category.equals(itemToEdit.category, ignoreCase = true) ||
                    !updated.subcategory.equals(itemToEdit.subcategory, ignoreCase = true)
                onUpsertItem(updated)
                editingItem = null
                if (categoryChanged && updated.name.isNotBlank()) {
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = "Visada priskirti „${updated.name}“ kategorijai „${updated.category}“?",
                            actionLabel = "Prisiminti",
                            withDismissAction = true,
                            duration = SnackbarDuration.Long
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            onLearnCategoryRule(updated.name, updated.category, updated.subcategory)
                        }
                    }
                }
            }
        )
    }

    if (showDuplicateDialog && duplicateCandidate != null) {
        val dup = duplicateCandidate.receipt
        AlertDialog(
            onDismissRequest = { showDuplicateDialog = false },
            title = { Text("Galimas dublikatas") },
            text = {
                Text(
                    "Panašus ${dup.storeName} čekis (${Formatters.formatDateLt(dup.dateIso)} · ${Formatters.formatEur(dup.totalAmount)}) jau išsaugotas. Ar tikrai pridėti dar kartą?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDuplicateDialog = false
                        onSave()
                    }
                ) {
                    Text("Pridėti vis tiek")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDuplicateDialog = false }) {
                    Text("Atšaukti")
                }
            }
        )
    }
}

@Composable
private fun DraftItemCard(
    item: ReceiptItemDraft,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIconCircle(
                category = item.category,
                size = 34.dp,
                iconSize = 18.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name.ifBlank { "Neįvardinta prekė" },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CategoryChipBadge(category = item.category)
                    Text(
                        text = "${item.subcategory} • ${Formatters.formatQuantity(item.quantity)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                AutoResizeAmountText(
                    text = Formatters.formatEur(item.price),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                item.priceSpikePercent?.takeIf { it > 15 }?.let { spike ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ForestColors.Amber.copy(alpha = 0.2f)
                    ) {
                        AutoResizeAmountText(
                            text = "↑ +$spike %",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.Amber,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Redaguoti",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Ištrinti",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemEditDialog(
    item: ReceiptItemDraft,
    onDismiss: () -> Unit,
    onSave: (ReceiptItemDraft) -> Unit
) {
    var name by remember { mutableStateOf(item.name) }
    var priceText by remember { mutableStateOf(if (item.price > 0) Formatters.formatPriceInput(item.price) else "") }
    var quantityText by remember { mutableStateOf(Formatters.formatQuantity(item.quantity)) }
    var category by remember { mutableStateOf(CategoryCatalog.normalizeCategory(item.category)) }
    var subcategory by remember { mutableStateOf(item.subcategory) }

    var catExpanded by remember { mutableStateOf(false) }
    var subExpanded by remember { mutableStateOf(false) }

    val availableSubcategories = CategoryCatalog.subcategoriesFor(category)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Prekės redagavimas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Prekės pavadinimas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Kaina (€)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text("Kiekis") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.8f)
                    )
                }

                // Category dropdown (strict 8 categories)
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
                        CategoryCatalog.categories.forEach { catDef ->
                            DropdownMenuItem(
                                text = { Text(catDef.name) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = catDef.icon,
                                        contentDescription = null,
                                        tint = catDef.color,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    category = catDef.name
                                    val subs = CategoryCatalog.subcategoriesFor(catDef.name)
                                    if (subcategory !in subs) {
                                        subcategory = subs.first()
                                    }
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }

                // Subcategory dropdown
                ExposedDropdownMenuBox(
                    expanded = subExpanded,
                    onExpandedChange = { subExpanded = !subExpanded }
                ) {
                    OutlinedTextField(
                        value = subcategory,
                        onValueChange = { subcategory = it },
                        label = { Text("Subkategorija") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subExpanded) },
                        singleLine = true,
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = subExpanded,
                        onDismissRequest = { subExpanded = false }
                    ) {
                        availableSubcategories.forEach { subOption ->
                            DropdownMenuItem(
                                text = { Text(subOption) },
                                onClick = {
                                    subcategory = subOption
                                    subExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedPrice = Formatters.parseDecimalInput(priceText) ?: 0.0
                    val parsedQty = Formatters.parseDecimalInput(quantityText) ?: 1.0
                    onSave(
                        item.copy(
                            name = name.trim().ifBlank { "Prekė" },
                            price = parsedPrice.coerceAtLeast(0.0),
                            quantity = if (parsedQty > 0.0) parsedQty else 1.0,
                            category = CategoryCatalog.normalizeCategory(category),
                            subcategory = subcategory.trim().ifBlank {
                                CategoryCatalog.defaultSubcategoryFor(category)
                            }
                        )
                    )
                }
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
}
