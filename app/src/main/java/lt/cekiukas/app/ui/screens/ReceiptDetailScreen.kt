package lt.cekiukas.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.ui.components.CategoryChipBadge
import lt.cekiukas.app.ui.components.CategoryIconCircle
import lt.cekiukas.app.ui.components.CategoryPickerDialog
import lt.cekiukas.app.ui.components.StoreLogoAvatar
import lt.cekiukas.app.ui.resolvePrimaryCategory
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.util.Formatters
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptDetailScreen(
    receiptWithItems: ReceiptWithItems?,
    onBack: () -> Unit,
    onEdit: (ReceiptWithItems) -> Unit,
    onChangeCategory: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    onSplitCopied: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showFullImage by remember { mutableStateOf(false) }
    var splitMode by remember { mutableStateOf(false) }
    var selectedItemIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val splitAdjustedTotal = remember(receiptWithItems, selectedItemIds) {
        if (receiptWithItems == null || selectedItemIds.isEmpty()) 0.0
        else {
            val allItemsSum = receiptWithItems.items.sumOf { it.price }
            val selectedRaw = receiptWithItems.items
                .filter { it.id in selectedItemIds }
                .sumOf { it.price }
            val receiptPaid = receiptWithItems.receipt.totalAmount
            val adjusted = if (allItemsSum > 0.0 && receiptPaid > 0.0 && receiptPaid < allItemsSum) {
                // Proporcingai pritaikome čekio nuolaidą pasirinktoms prekėms
                selectedRaw * (receiptPaid / allItemsSum)
            } else {
                selectedRaw
            }
            (adjusted * 100.0).roundToInt() / 100.0
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(receiptWithItems?.receipt?.storeName ?: "Čekio detalės") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atgal")
                    }
                },
                actions = {
                    if (receiptWithItems != null) {
                        IconButton(onClick = { onEdit(receiptWithItems) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Redaguoti")
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Ištrinti",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (splitMode && receiptWithItems != null) {
                Surface(
                    color = ForestColors.Card,
                    tonalElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pažymėta: ${selectedItemIds.size} prek.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary
                            )
                            Text(
                                text = Formatters.formatEur(splitAdjustedTotal),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.Mint
                            )
                        }
                        Button(
                            onClick = {
                                val textToCopy = Formatters.formatEur(splitAdjustedTotal)
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Čekio dalis", textToCopy))
                                onSplitCopied("Nukopijuota suma: $textToCopy")
                            },
                            enabled = selectedItemIds.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestColors.Mint,
                                contentColor = ForestColors.OnAccent
                            ),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kopijuoti sumą", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (receiptWithItems == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Čekis nerastas")
            }
            return@Scaffold
        }

        val receipt = receiptWithItems.receipt
        val primaryCategory = receiptWithItems.resolvePrimaryCategory()
        val catDef = CategoryCatalog.definitionFor(primaryCategory)
        val imageFile = (receipt.imagePath ?: receipt.attachmentImagePath ?: receipt.warrantyImagePath)
            ?.let { File(it) }
            ?.takeIf { it.exists() }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StoreLogoAvatar(
                                storeName = receipt.storeName,
                                categoryIcon = catDef.icon,
                                size = 46.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = receipt.storeName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (receipt.isWithoutReceipt) {
                                        "${Formatters.formatDateLt(receipt.dateIso)} · Išlaida be čekio"
                                    } else {
                                        Formatters.formatDateLt(receipt.dateIso)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = "${receiptWithItems.items.size} prekės",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Text(
                                text = Formatters.formatEur(receipt.totalAmount),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Quick category view & manual override card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showCategoryPicker = true },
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
                            size = 40.dp,
                            iconSize = 20.dp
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
                        FilledTonalButton(onClick = { showCategoryPicker = true }) {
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

            if (imageFile != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clickable { showFullImage = true }
                    ) {
                        AsyncImage(
                            model = imageFile,
                            contentDescription = "Čekio nuotrauka",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Prekių sąrašas",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = {
                            splitMode = !splitMode
                            if (!splitMode) selectedItemIds = emptySet()
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallSplit,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (splitMode) "Baigti dalinimą" else "Pasidalinti čekį (Split)",
                            style = MaterialTheme.typography.labelMedium,
                            color = ForestColors.Mint
                        )
                    }
                }
            }

            items(receiptWithItems.items, key = { it.id }) { item ->
                val normalizedCat = CategoryCatalog.normalizeCategory(item.category)
                val isChecked = item.id in selectedItemIds
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .then(
                            if (splitMode) {
                                Modifier.clickable {
                                    selectedItemIds = if (isChecked) {
                                        selectedItemIds - item.id
                                    } else {
                                        selectedItemIds + item.id
                                    }
                                }
                            } else Modifier
                        ),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (splitMode) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selectedItemIds = if (checked) {
                                        selectedItemIds + item.id
                                    } else {
                                        selectedItemIds - item.id
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        CategoryIconCircle(
                            category = normalizedCat,
                            size = 34.dp,
                            iconSize = 18.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CategoryChipBadge(category = normalizedCat)
                                Text(
                                    text = item.subcategory,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (receipt.isWithoutReceipt && item.packageSize != null && item.packageSize > 0.0 && !item.baseUnit.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                val unitPart = "${Formatters.formatQuantity(item.packageSize)} ${item.baseUnit}"
                                val unitPricePart = item.normalizedPrice?.takeIf { it > 0.0 }?.let {
                                    " · ${Formatters.formatEur(it)} / ${item.baseUnit}"
                                }.orEmpty()
                                Text(
                                    text = "Kiekis: $unitPart$unitPricePart",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ForestColors.Mint
                                )
                            } else if (item.quantity != 1.0) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Kiekis: ${Formatters.formatQuantity(item.quantity)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatEur(item.price),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Skaitmeninio čekio apatinė suvestinė su punktyrinėmis linijomis ir subtiliu dantytu krašteliu
            item(key = "digital_receipt_footer") {
                DigitalReceiptFooterCard(
                    receiptWithItems = receiptWithItems
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }

        if (showCategoryPicker) {
            CategoryPickerDialog(
                selectedCategory = primaryCategory,
                onSelect = { newCat ->
                    showCategoryPicker = false
                    onChangeCategory(receipt.id, newCat)
                },
                onDismiss = { showCategoryPicker = false }
            )
        }

        if (showFullImage && imageFile != null) {
            Dialog(
                onDismissRequest = { showFullImage = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Black
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = imageFile,
                            contentDescription = "Čekio nuotrauka",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        IconButton(
                            onClick = { showFullImage = false },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Uždaryti",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteDialog && receiptWithItems != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Ištrinti čekį?") },
            text = {
                Text("Ar tikrai norite ištrinti šį čekį ir visas jo prekes?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(receiptWithItems.receipt.id)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Ištrinti")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Atšaukti")
                }
            }
        )
    }
}

/**
 * Skaitmeninio čekio apatinė suvestinės kortelė su punktyrinėmis linijomis,
 * tarpinės sumos, nuolaidų (mėtine spalva su „-“), taros ir galutinės sumos eilutėmis
 * bei subtiliu dantytu popierinio čekio užbaigimu apačioje.
 */
@Composable
private fun DigitalReceiptFooterCard(receiptWithItems: ReceiptWithItems) {
    val receipt = receiptWithItems.receipt
    val itemsSubtotal = receiptWithItems.items.sumOf { it.price }
    val totalDiscounts = receipt.discountSaved + receipt.loyaltyUsed
    val hasDeposit = receipt.depositAmount > 0.0
    val dashColor = ForestColors.TextSecondary.copy(alpha = 0.45f)
    val cardColor = ForestColors.Card
    val bgColor = ForestColors.Background

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
            .background(cardColor)
            .border(
                width = 1.dp,
                color = ForestColors.CardBorder,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Viršutinė punktyrinė linija
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            ) {
                drawLine(
                    color = dashColor,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Tarpinė prekių suma
            ReceiptSummaryLine(
                label = "Tarpinė prekių suma",
                value = Formatters.formatEur(if (itemsSubtotal > 0.0) itemsSubtotal else receipt.totalAmount),
                valueColor = ForestColors.TextPrimary
            )

            // Nuolaidos (mėtine spalva su „-“)
            if (totalDiscounts > 0.0) {
                ReceiptSummaryLine(
                    label = if (receipt.loyaltyUsed > 0.0 && receipt.discountSaved > 0.0) {
                        "Nuolaidos ir lojalumas"
                    } else if (receipt.loyaltyUsed > 0.0) {
                        "Lojalumo nuolaida"
                    } else {
                        "Nuolaidos"
                    },
                    value = "-${Formatters.formatEur(totalDiscounts)}",
                    valueColor = ForestColors.Mint,
                    boldValue = true
                )
            }

            // Tara (jei yra)
            if (hasDeposit) {
                ReceiptSummaryLine(
                    label = "Tara (užstatas)",
                    value = "+${Formatters.formatEur(receipt.depositAmount)}",
                    valueColor = ForestColors.Amber,
                    boldValue = true
                )
            }

            if (receipt.loyaltyEarned > 0.0) {
                ReceiptSummaryLine(
                    label = "Sukaupta lojalumo",
                    value = "+${Formatters.formatEur(receipt.loyaltyEarned)}",
                    valueColor = ForestColors.Mint
                )
            }

            // Punktyrinė linija prieš galutinę sumą
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .height(2.dp)
            ) {
                drawLine(
                    color = dashColor,
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            // Paryškinta galutinė suma
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GALUTINĖ SUMA",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.TextPrimary
                )
                Text(
                    text = Formatters.formatEur(receipt.totalAmount),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = ForestColors.Mint
                )
            }
        }

        // Subtilus dantytas popierinio čekio užbaigimas apačioje
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val toothWidth = 14.dp.toPx()
            val count = (size.width / toothWidth).toInt().coerceAtLeast(8)
            val actualW = size.width / count
            val cutoutPath = Path().apply {
                moveTo(0f, size.height)
                for (i in 0 until count) {
                    val startX = i * actualW
                    lineTo(startX + actualW / 2f, 0f)
                    lineTo(startX + actualW, size.height)
                }
                close()
            }
            drawPath(path = cutoutPath, color = bgColor)
        }
    }
}

@Composable
private fun ReceiptSummaryLine(
    label: String,
    value: String,
    valueColor: Color,
    boldValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ForestColors.TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}
