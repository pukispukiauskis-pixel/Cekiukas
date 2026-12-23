package lt.cekiukas.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.ui.text.style.TextDecoration
import lt.cekiukas.app.data.local.ShoppingListItemEntity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import java.io.File
import java.time.temporal.ChronoUnit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import lt.cekiukas.app.ui.ShelfInsightsEngine
import lt.cekiukas.app.ui.ShelfInsightsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.ProductPriceNormalizer
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.ScreenHeader
import lt.cekiukas.app.ui.components.StoreLogoAvatar
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ShelfSection {
    PRICES, SHOPPING_LIST, WARRANTIES, DEPOSIT
}

private enum class ShelfFilter {
    PINNED, FREQUENT, ALL
}

private enum class ShelfChartRange {
    THREE_MONTHS, SIX_MONTHS, YEAR, ALL
}

private enum class ShelfPriceMode {
    PER_UNIT, PER_PACK
}

private data class ShelfPurchasePoint(
    val itemId: Long,
    val date: LocalDate,
    val dateIso: String,
    val storeName: String,
    val rawName: String,
    val genericName: String,
    val packPrice: Double,
    val normalizedPrice: Double,
    val displayUnitLabel: String,
    val category: String
)

private data class ShelfProductGroup(
    val genericName: String,
    val isPinned: Boolean,
    val purchases: List<ShelfPurchasePoint>, // chronologiškai (seniausi -> naujausi)
    val latestNormalizedPrice: Double,
    val displayUnitLabel: String,
    val changePercent: Double? // pokytis nuo pirmos (arba vidutinės) kainos
) {
    val purchaseCount: Int get() = purchases.size
    val sparklineValues: List<Double> get() = purchases.takeLast(12).map { it.normalizedPrice }
}

/**
 * „Lentyna“ – pasikartojančių prekių kainų kreivių statistika (nepriklausomai nuo gamintojo,
 * su vieneto kainos suvienodinimu €/l, €/kg, €/10 vnt., €/vnt.).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShelfScreen(
    receipts: List<ReceiptWithItems>,
    pinnedProducts: Set<String>,
    accumulatedDeposit: Double,
    shoppingList: List<ShoppingListItemEntity> = emptyList(),
    onAddShoppingItem: (name: String, quantity: Double) -> Unit = { _, _ -> },
    onToggleShoppingChecked: (id: Long, isChecked: Boolean) -> Unit = { _, _ -> },
    onDeleteShoppingItem: (id: Long) -> Unit = {},
    onClearCheckedShopping: () -> Unit = {},
    onReturnDeposit: (Double) -> Unit,
    onResetDeposit: () -> Unit,
    onTogglePin: (String) -> Unit,
    onUpdateItemSpecificName: (itemId: Long, newSpecificName: String) -> Unit,
    onUpdateItemsSpecificName: (itemIds: List<Long>, newSpecificName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeSection by rememberSaveable { mutableStateOf(ShelfSection.PRICES) }
    var activeFilter by rememberSaveable { mutableStateOf(ShelfFilter.ALL) }
    var selectedGroupName by rememberSaveable { mutableStateOf<String?>(null) }
    var viewingWarrantyImagePath by remember { mutableStateOf<String?>(null) }
    var showDepositReturnDialog by remember { mutableStateOf(false) }
    var newShoppingItemName by rememberSaveable { mutableStateOf("") }

    val warrantyReceipts = remember(receipts) {
        receipts.filter { it.receipt.isWarranty }.sortedByDescending { it.receipt.dateIso }
    }

    val depositReceipts = remember(receipts) {
        receipts.filter { it.receipt.depositAmount > 0.0 }.sortedByDescending { it.receipt.dateIso }
    }

    // Fone (Dispatchers.Default) skaičiuojamos 3 „Lentynos“ apžvalgos kortelės
    val insights by produceState(initialValue = ShelfInsightsState(), key1 = receipts) {
        value = ShelfInsightsEngine.compute(receipts)
    }

    val allGroups = remember(receipts, pinnedProducts) {
        buildShelfGroups(receipts, pinnedProducts)
    }

    val allGenericNames = remember(allGroups) {
        allGroups.map { it.genericName }
    }

    val selectedGroup = remember(allGroups, selectedGroupName) {
        selectedGroupName?.let { name -> allGroups.firstOrNull { it.genericName == name } }
    }

    if (selectedGroup != null) {
        BackHandler { selectedGroupName = null }
        ShelfDetailScreen(
            group = selectedGroup,
            existingGroupNames = allGenericNames,
            onBack = { selectedGroupName = null },
            onTogglePin = { onTogglePin(selectedGroup.genericName) },
            onUpdateItemSpecificName = onUpdateItemSpecificName,
            onUpdateItemsSpecificName = { ids, newName ->
                onUpdateItemsSpecificName(ids, newName)
                selectedGroupName = newName
            },
            modifier = modifier
        )
        return
    }

    val filteredGroups = remember(allGroups, activeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allGroups.filter { group ->
            val matchesFilter = when (activeFilter) {
                ShelfFilter.PINNED -> group.isPinned
                ShelfFilter.FREQUENT -> group.purchaseCount >= 2
                ShelfFilter.ALL -> true
            }
            val matchesSearch = q.isEmpty() ||
                group.genericName.lowercase().contains(q) ||
                group.purchases.any { it.rawName.lowercase().contains(q) }
            matchesFilter && matchesSearch
        }
    }

    val uncheckedShoppingCount = remember(shoppingList) { shoppingList.count { !it.isChecked } }
    val checkedShoppingCount = remember(shoppingList) { shoppingList.count { it.isChecked } }
    val uncheckedEstimatedTotal = remember(shoppingList) {
        shoppingList.filter { !it.isChecked }.sumOf { (it.estimatedPrice ?: 0.0) * it.quantity }
    }
    val shoppingSuggestions = remember(allGroups, newShoppingItemName, shoppingList) {
        val q = newShoppingItemName.trim().lowercase()
        val existingNames = shoppingList.map { it.name.trim().lowercase() }.toSet()
        allGroups
            .filter { group ->
                val lower = group.genericName.lowercase()
                lower !in existingNames && (q.isEmpty() || lower.contains(q) || group.purchases.any { it.rawName.lowercase().contains(q) })
            }
            .sortedByDescending { it.purchaseCount }
            .take(6)
    }

    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 114.dp + navBarBottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            ScreenHeader(
                title = strings.shelfTitle,
                subtitle = strings.shelfSubtitle
            )
        }

        // 4 „Lentynos“ skirtukai: Kainos | Pirkinių sąrašas | Garantijos | Tara
        item(key = "section_tabs") {
            val tabShape = RoundedCornerShape(20.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(tabShape)
                    .background(ForestColors.Card)
                    .border(1.dp, ForestColors.CardBorder, tabShape)
                    .horizontalScroll(rememberScrollState())
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val depositLabel = if (accumulatedDeposit > 0.0) {
                    "Tara (${Formatters.formatEur(accumulatedDeposit)})"
                } else {
                    "Tara"
                }
                listOf(
                    ShelfSection.PRICES to "Kainos",
                    ShelfSection.SHOPPING_LIST to if (uncheckedShoppingCount > 0) "Pirkinių sąrašas ($uncheckedShoppingCount)" else "Pirkinių sąrašas",
                    ShelfSection.WARRANTIES to if (warrantyReceipts.isNotEmpty()) "Garantijos (${warrantyReceipts.size})" else "Garantijos",
                    ShelfSection.DEPOSIT to depositLabel
                ).forEach { (section, label) ->
                    val isActive = activeSection == section
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isActive) ForestColors.Mint else Color.Transparent)
                            .clickable { activeSection = section }
                            .padding(vertical = 9.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (isActive) ForestColors.OnAccent else ForestColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (activeSection == ShelfSection.SHOPPING_LIST) {
            // Įvedimo kortelė + pasiūlymai iš Lentynos istorijos
            item(key = "shopping_input") {
                ForestCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newShoppingItemName,
                            onValueChange = { newShoppingItemName = it },
                            placeholder = { Text("Pridėti prekę (pvz., Pienas)…") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val trimmed = newShoppingItemName.trim()
                                if (trimmed.isNotEmpty()) {
                                    onAddShoppingItem(trimmed, 1.0)
                                    newShoppingItemName = ""
                                }
                            },
                            enabled = newShoppingItemName.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestColors.Mint,
                                contentColor = ForestColors.OnAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Pridėti")
                        }
                    }

                    if (shoppingSuggestions.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (newShoppingItemName.isBlank()) "Dažniausios prekės iš jūsų čekių:" else "Pasiūlymai iš istorijos:",
                            style = MaterialTheme.typography.labelSmall,
                            color = ForestColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            shoppingSuggestions.forEach { suggestion ->
                                SuggestionChip(
                                    onClick = {
                                        onAddShoppingItem(suggestion.genericName, 1.0)
                                        newShoppingItemName = ""
                                    },
                                    label = {
                                        Text(
                                            text = "+ ${suggestion.genericName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (shoppingList.isEmpty()) {
                item(key = "shopping_empty") {
                    ForestCard(contentPadding = PaddingValues(24.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.ShoppingCart,
                                contentDescription = null,
                                tint = ForestColors.Mint,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Pirkinių sąrašas tuščias",
                                style = MaterialTheme.typography.titleMedium,
                                color = ForestColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Pridėkite prekes – „Čekiukas“ pagal jūsų čekius automatiškai apskaičiuos orientacinę kainą ir nurodys pigiausią parduotuvę.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(shoppingList, key = { "shop-${it.id}" }) { item ->
                    ShoppingListRowCard(
                        item = item,
                        onToggleChecked = { checked -> onToggleShoppingChecked(item.id, checked) },
                        onDelete = { onDeleteShoppingItem(item.id) }
                    )
                }

                // Orientacinės krepšelio sumos ir išvalymo kortelė apačioje
                item(key = "shopping_summary") {
                    ForestCard(contentPadding = PaddingValues(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Orientacinė likusių prekių suma",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestColors.TextSecondary
                                )
                                AutoResizeAmountText(
                                    text = "~${Formatters.formatEur(uncheckedEstimatedTotal)}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ForestColors.Mint,
                                    minFontSize = 14.sp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (checkedShoppingCount > 0) {
                                OutlinedButton(
                                    onClick = onClearCheckedShopping,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Išvalyti pažymėtas ($checkedShoppingCount)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ForestColors.Coral
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (activeSection == ShelfSection.WARRANTIES) {
            if (warrantyReceipts.isEmpty()) {
                item(key = "empty_warranties") {
                    ForestCard(contentPadding = PaddingValues(24.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = ForestColors.Mint,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Garantijų seifas tuščias",
                                style = MaterialTheme.typography.titleMedium,
                                color = ForestColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Išsaugodami čekį įjunkite „Išsaugoti kaip garantiją“ (12 / 24 / 36 mėn.) – čia matysite likusį galiojimą ir čekio nuotrauką.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(warrantyReceipts, key = { "warranty-${it.receipt.id}" }) { entry ->
                    WarrantyVaultCard(
                        receiptWithItems = entry,
                        onOpenPhoto = { path -> viewingWarrantyImagePath = path }
                    )
                }
            }
        } else if (activeSection == ShelfSection.DEPOSIT) {
            item(key = "deposit_tab_card") {
                val estUnits = (accumulatedDeposit / 0.10).roundToInt().coerceAtLeast(0)
                ForestCard(contentPadding = PaddingValues(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Recycling,
                            contentDescription = null,
                            tint = if (accumulatedDeposit > 0.0) ForestColors.Mint else ForestColors.TextSecondary,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sukaupta taros",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary
                            )
                            AutoResizeAmountText(
                                text = "${Formatters.formatEur(accumulatedDeposit)} ($estUnits vnt.)",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (accumulatedDeposit > 0.0) ForestColors.Mint else ForestColors.TextPrimary,
                                minFontSize = 13.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Taros užstatas (0,10 €) atskiriamas nuo maisto kainų ir neiškreipia infliacijos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary
                            )
                        }
                    }
                    if (accumulatedDeposit > 0.0) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showDepositReturnDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestColors.Mint,
                                contentColor = ForestColors.OnAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Pristačiau į taromatą", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (depositReceipts.isNotEmpty()) {
                item(key = "deposit_history_title") {
                    Text(
                        text = "Naujausi čekiai su užstatu",
                        style = MaterialTheme.typography.titleSmall,
                        color = ForestColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
                items(depositReceipts.take(20), key = { "dep-${it.receipt.id}" }) { entry ->
                    ForestCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StoreLogoAvatar(
                                storeName = entry.receipt.storeName,
                                size = 34.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.receipt.storeName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ForestColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = Formatters.formatDateLt(entry.receipt.dateIso),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestColors.TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoResizeAmountText(
                                text = "+${Formatters.formatEur(entry.receipt.depositAmount)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.Mint,
                                textAlign = TextAlign.End,
                                modifier = Modifier
                                    .widthIn(max = 104.dp)
                                    .wrapContentWidth(Alignment.End)
                            )
                        }
                    }
                }
            }
        } else {
            // 3 naujos modernios „Lentynos“ apžvalgos kortelės
            item(key = "insight_inflation") {
                ShelfInflationCard(insight = insights.inflation)
            }

            item(key = "insight_cheapest_store") {
                ShelfCheapestStoreCard(duels = insights.storeDuels)
            }

            item(key = "insight_purchase_rhythm") {
                ShelfPurchaseRhythmCard(
                    rhythms = insights.purchaseRhythms,
                    onAddToShoppingList = { productName ->
                        onAddShoppingItem(productName, 1.0)
                    }
                )
            }

            // Paieškos laukas
            item(key = "search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.shelfSearchPlaceholder) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = ForestColors.TextSecondary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Greiti filtrai: Sekamos / Dažniausios / Visos
            item(key = "filters") {
                val pillShape = RoundedCornerShape(20.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(pillShape)
                        .background(ForestColors.Card)
                        .border(1.dp, ForestColors.CardBorder, pillShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        ShelfFilter.PINNED to strings.shelfFilterPinned,
                        ShelfFilter.FREQUENT to strings.shelfFilterFrequent,
                        ShelfFilter.ALL to strings.shelfFilterAll
                    ).forEach { (filter, label) ->
                        val isActive = activeFilter == filter
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isActive) ForestColors.Mint else Color.Transparent)
                                .clickable { activeFilter = filter }
                                .padding(vertical = 8.dp, horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isActive) ForestColors.OnAccent else ForestColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (filteredGroups.isEmpty()) {
                item(key = "empty") {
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
                                text = if (allGroups.isEmpty()) strings.shelfEmptyTitle else strings.noSearchResultsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = ForestColors.TextPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when {
                                    allGroups.isEmpty() -> strings.shelfEmptyDesc
                                    activeFilter == ShelfFilter.PINNED -> strings.shelfNoPinnedEmpty
                                    else -> strings.noSearchResultsSubtitle
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredGroups, key = { it.genericName }) { group ->
                    ShelfProductCard(
                        group = group,
                        onClick = { selectedGroupName = group.genericName },
                        onTogglePin = { onTogglePin(group.genericName) }
                    )
                }
            }
        }
    }

    if (showDepositReturnDialog) {
        DepositReturnDialog(
            accumulatedDeposit = accumulatedDeposit,
            onConfirmReturn = { amount ->
                onReturnDeposit(amount)
                showDepositReturnDialog = false
            },
            onWriteOffZero = {
                onResetDeposit()
                showDepositReturnDialog = false
            },
            onDismiss = { showDepositReturnDialog = false }
        )
    }

    viewingWarrantyImagePath?.let { path ->
        val file = File(path)
        if (file.exists()) {
            Dialog(
                onDismissRequest = { viewingWarrantyImagePath = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.92f))
                        .clickable { viewingWarrantyImagePath = null },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = file,
                        contentDescription = "Garantinis čekis",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                    )
                    IconButton(
                        onClick = { viewingWarrantyImagePath = null },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Uždaryti",
                            tint = Color.White
                        )
                    }
                }
            }
        } else {
            viewingWarrantyImagePath = null
        }
    }
}

@Composable
private fun WarrantyVaultCard(
    receiptWithItems: ReceiptWithItems,
    onOpenPhoto: (String) -> Unit
) {
    val receipt = receiptWithItems.receipt
    val months = receipt.warrantyMonths ?: 24
    val purchaseDate = runCatching { LocalDate.parse(receipt.dateIso) }.getOrElse { LocalDate.now() }
    val expiryDate = purchaseDate.plusMonths(months.toLong())
    val today = LocalDate.now()
    val daysLeft = ChronoUnit.DAYS.between(today, expiryDate)
    val isExpired = daysLeft < 0
    val statusColor = if (isExpired) ForestColors.Coral else ForestColors.Mint
    val statusText = when {
        isExpired -> "Garantija pasibaigė (${Formatters.formatDateLt(expiryDate.toString())})"
        daysLeft >= 60 -> "Liko ${daysLeft / 30} mėn. (iki ${Formatters.formatDateLt(expiryDate.toString())})"
        else -> "Liko $daysLeft d. (iki ${Formatters.formatDateLt(expiryDate.toString())})"
    }
    val photoPath = receipt.warrantyImagePath?.takeIf { File(it).exists() }
        ?: receipt.imagePath?.takeIf { File(it).exists() }

    ForestCard(
        onClick = photoPath?.let { p -> { onOpenPhoto(p) } },
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = receipt.storeName,
                    style = MaterialTheme.typography.titleMedium,
                    color = ForestColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val mainItem = receiptWithItems.items.firstOrNull()?.name.orEmpty()
                if (mainItem.isNotBlank()) {
                    Text(
                        text = mainItem,
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                AutoResizeAmountText(
                    text = Formatters.formatEur(receipt.totalAmount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.TextPrimary,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .widthIn(max = 108.dp)
                        .wrapContentWidth(Alignment.End)
                )
                if (photoPath != null) {
                    Text(
                        text = "Nuotrauka ›",
                        style = MaterialTheme.typography.labelSmall,
                        color = ForestColors.Mint
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfProductCard(
    group: ShelfProductGroup,
    onClick: () -> Unit,
    onTogglePin: () -> Unit
) {
    val strings = LocalAppStrings.current
    val pct = group.changePercent
    val trendColor = when {
        pct == null -> ForestColors.Mint
        pct > 0.5 -> ForestColors.Coral
        pct < -0.5 -> ForestColors.Mint
        else -> ForestColors.TextSecondary
    }

    ForestCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Kairė: pavadinimas, pirkimų skaičius ir sparkline
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = group.genericName,
                        style = MaterialTheme.typography.titleMedium,
                        color = ForestColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (group.isPinned) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = ForestColors.Amber,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${group.purchaseCount} ${strings.shelfPurchasesWord}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                if (group.sparklineValues.size >= 2) {
                    Spacer(modifier = Modifier.height(6.dp))
                    MiniSparkline(
                        values = group.sparklineValues,
                        lineColor = trendColor,
                        modifier = Modifier
                            .width(108.dp)
                            .height(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Dešinė: paskutinė bazinė kaina ir % pokytis
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.widthIn(max = 114.dp)
            ) {
                AutoResizeAmountText(
                    text = formatUnitPrice(group.latestNormalizedPrice, group.displayUnitLabel),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.TextPrimary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.wrapContentWidth(Alignment.End)
                )
                if (pct != null) {
                    val sign = if (pct > 0.0) "+" else ""
                    val pctText = String.format(Locale.forLanguageTag("lt-LT"), "%s%.1f %%", sign, pct)
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = trendColor.copy(alpha = 0.14f)
                    ) {
                        AutoResizeAmountText(
                            text = pctText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = trendColor,
                            modifier = Modifier
                                .wrapContentWidth()
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Žvaigždutės mygtukas prisegimui
            IconButton(
                onClick = onTogglePin,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = if (group.isPinned) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = null,
                    tint = if (group.isPinned) ForestColors.Amber else ForestColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniSparkline(
    values: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val minVal = values.minOrNull() ?: 0.0
        val maxVal = values.maxOrNull() ?: 1.0
        val range = (maxVal - minVal).takeIf { it > 0.0001 } ?: 1.0
        val padY = 3.dp.toPx()
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - padY - (((v - minVal) / range).toFloat() * usableH)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

// ---------- Detalus kainos kreivės ekranas ----------

@Composable
private fun ShelfDetailScreen(
    group: ShelfProductGroup,
    existingGroupNames: List<String>,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onUpdateItemSpecificName: (itemId: Long, newSpecificName: String) -> Unit,
    onUpdateItemsSpecificName: (itemIds: List<Long>, newSpecificName: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var selectedRange by rememberSaveable { mutableStateOf(ShelfChartRange.ALL) }
    var priceMode by rememberSaveable { mutableStateOf(ShelfPriceMode.PER_UNIT) }
    var editingPoint by remember { mutableStateOf<ShelfPurchasePoint?>(null) }
    var showMergeGroupDialog by remember { mutableStateOf(false) }

    val filteredPoints = remember(group.purchases, selectedRange) {
        val today = LocalDate.now()
        val cutoff = when (selectedRange) {
            ShelfChartRange.THREE_MONTHS -> today.minusMonths(3)
            ShelfChartRange.SIX_MONTHS -> today.minusMonths(6)
            ShelfChartRange.YEAR -> today.minusYears(1)
            ShelfChartRange.ALL -> null
        }
        val list = if (cutoff == null) group.purchases else group.purchases.filter { !it.date.isBefore(cutoff) }
        list.ifEmpty { group.purchases }
    }

    var selectedIndex by remember(filteredPoints) {
        mutableStateOf((filteredPoints.size - 1).coerceAtLeast(0))
    }
    val safeSelectedIdx = selectedIndex.coerceIn(0, (filteredPoints.size - 1).coerceAtLeast(0))
    val activePoint = filteredPoints.getOrNull(safeSelectedIdx)

    val activeValues = remember(filteredPoints, priceMode) {
        filteredPoints.map { pt ->
            if (priceMode == ShelfPriceMode.PER_UNIT) pt.normalizedPrice else pt.packPrice
        }
    }
    val activeUnit = if (priceMode == ShelfPriceMode.PER_UNIT) group.displayUnitLabel else "€"

    val cheapestPoint = remember(filteredPoints, priceMode) {
        filteredPoints.minByOrNull { if (priceMode == ShelfPriceMode.PER_UNIT) it.normalizedPrice else it.packPrice }
    }
    val expensivePoint = remember(filteredPoints, priceMode) {
        filteredPoints.maxByOrNull { if (priceMode == ShelfPriceMode.PER_UNIT) it.normalizedPrice else it.packPrice }
    }
    val averageValue = remember(activeValues) {
        if (activeValues.isEmpty()) 0.0 else activeValues.average()
    }

    val detailNavBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 114.dp + detailNavBarBottom
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Viršutinė juosta su atgal ir žvaigždute
        item(key = "detail_top") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = ForestColors.TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.genericName,
                        style = MaterialTheme.typography.titleLarge,
                        color = ForestColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${group.purchaseCount} ${strings.shelfPurchasesWord}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )
                }
                IconButton(onClick = { showMergeGroupDialog = true }) {
                    Icon(
                        imageVector = Icons.Default.MergeType,
                        contentDescription = "Sujungti su kita preke",
                        tint = ForestColors.Mint
                    )
                }
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = if (group.isPinned) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = null,
                        tint = if (group.isPinned) ForestColors.Amber else ForestColors.TextSecondary
                    )
                }
            }
        }

        // Laikotarpio piliulės: 3 mėn. / 6 mėn. / Metai / Viskas
        item(key = "range_pills") {
            val pillShape = RoundedCornerShape(20.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(pillShape)
                    .background(ForestColors.Card)
                    .border(1.dp, ForestColors.CardBorder, pillShape)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    ShelfChartRange.THREE_MONTHS to strings.shelfRange3m,
                    ShelfChartRange.SIX_MONTHS to strings.shelfRange6m,
                    ShelfChartRange.YEAR to strings.shelfRangeYear,
                    ShelfChartRange.ALL to strings.shelfRangeAll
                ).forEach { (range, label) ->
                    val isActive = selectedRange == range
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isActive) ForestColors.Mint else Color.Transparent)
                            .clickable { selectedRange = range }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (isActive) ForestColors.OnAccent else ForestColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Režimo perjungiklis: Už vienetą / Už pakuotę
        item(key = "mode_toggle") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    ShelfPriceMode.PER_UNIT to strings.shelfModePerUnit,
                    ShelfPriceMode.PER_PACK to strings.shelfModePerPack
                ).forEach { (mode, label) ->
                    val isActive = priceMode == mode
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(if (isActive) ForestColors.AmberDark else ForestColors.Card)
                            .border(
                                1.dp,
                                if (isActive) ForestColors.Amber else ForestColors.CardBorder,
                                shape
                            )
                            .clickable { priceMode = mode }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (isActive) ForestColors.TextPrimary else ForestColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Interaktyvus linijinis grafikas su pasirinkto taško info
        item(key = "chart_card") {
            ForestCard(contentPadding = PaddingValues(16.dp)) {
                if (activePoint != null) {
                    val activeVal = if (priceMode == ShelfPriceMode.PER_UNIT) activePoint.normalizedPrice else activePoint.packPrice
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${Formatters.formatDateLt(activePoint.dateIso)} · ${activePoint.storeName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ForestColors.Mint,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = activePoint.rawName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ForestColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.widthIn(max = 124.dp)
                        ) {
                            AutoResizeAmountText(
                                text = formatUnitPrice(activeVal, activeUnit),
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                                fontWeight = FontWeight.Bold,
                                color = ForestColors.TextPrimary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.wrapContentWidth(Alignment.End)
                            )
                            if (priceMode == ShelfPriceMode.PER_UNIT && activePoint.displayUnitLabel != "€/vnt.") {
                                AutoResizeAmountText(
                                    text = Formatters.formatEur(activePoint.packPrice),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ForestColors.TextSecondary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.wrapContentWidth(Alignment.End)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                InteractivePriceLineChart(
                    points = filteredPoints,
                    values = activeValues,
                    unitLabel = activeUnit,
                    selectedIndex = safeSelectedIdx,
                    onSelectIndex = { selectedIndex = it }
                )

                if (filteredPoints.size > 1) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = strings.shelfTapPointHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = ForestColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 3 statistikos kortelės: Pigiausia / Vidurkis / Brangiausia
        item(key = "stat_cards") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val cheapestVal = cheapestPoint?.let {
                    if (priceMode == ShelfPriceMode.PER_UNIT) it.normalizedPrice else it.packPrice
                } ?: 0.0
                val expensiveVal = expensivePoint?.let {
                    if (priceMode == ShelfPriceMode.PER_UNIT) it.normalizedPrice else it.packPrice
                } ?: 0.0

                StatMiniCard(
                    label = strings.shelfCheapest,
                    value = formatUnitPrice(cheapestVal, activeUnit),
                    subtitle = cheapestPoint?.storeName.orEmpty(),
                    valueColor = ForestColors.Mint,
                    modifier = Modifier.weight(1f)
                )
                StatMiniCard(
                    label = strings.shelfAverage,
                    value = formatUnitPrice(averageValue, activeUnit),
                    subtitle = "${filteredPoints.size} ${strings.shelfPurchasesWord}",
                    valueColor = ForestColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatMiniCard(
                    label = strings.shelfMostExpensive,
                    value = formatUnitPrice(expensiveVal, activeUnit),
                    subtitle = expensivePoint?.storeName.orEmpty(),
                    valueColor = ForestColors.Coral,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Chronologinis pirkimų sąrašas su rankiniu genericName koregavimu
        item(key = "history_heading") {
            Text(
                text = strings.shelfHistoryHeading,
                style = MaterialTheme.typography.titleSmall,
                color = ForestColors.TextSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        val newestFirst = filteredPoints.asReversed()
        items(newestFirst, key = { it.itemId }) { point ->
            val shownPrice = if (priceMode == ShelfPriceMode.PER_UNIT) point.normalizedPrice else point.packPrice
            ForestCard(
                onClick = { editingPoint = point },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoreLogoAvatar(
                        storeName = point.storeName,
                        size = 34.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = point.rawName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = ForestColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${Formatters.formatDateLt(point.dateIso)} · ${point.storeName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.widthIn(max = 112.dp)
                    ) {
                        AutoResizeAmountText(
                            text = formatUnitPrice(shownPrice, activeUnit),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.TextPrimary,
                            textAlign = TextAlign.End,
                            modifier = Modifier.wrapContentWidth(Alignment.End)
                        )
                        if (priceMode == ShelfPriceMode.PER_UNIT && point.displayUnitLabel != "€/vnt.") {
                            AutoResizeAmountText(
                                text = Formatters.formatEur(point.packPrice),
                                style = MaterialTheme.typography.labelSmall,
                                color = ForestColors.TextSecondary,
                                textAlign = TextAlign.End,
                                modifier = Modifier.wrapContentWidth(Alignment.End)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = ForestColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

    editingPoint?.let { target ->
        EditGenericNameDialog(
            point = target,
            groupSize = group.purchases.size,
            defaultApplyToAll = false,
            suggestions = existingGroupNames.filter { it != target.genericName }.take(10),
            onDismiss = { editingPoint = null },
            onSave = { newName, applyToAll ->
                if (applyToAll) {
                    onUpdateItemsSpecificName(group.purchases.map { it.itemId }, newName)
                } else {
                    onUpdateItemSpecificName(target.itemId, newName)
                }
                editingPoint = null
            }
        )
    }

    if (showMergeGroupDialog) {
        val representative = group.purchases.lastOrNull()
        if (representative != null) {
            EditGenericNameDialog(
                point = representative,
                groupSize = group.purchases.size,
                defaultApplyToAll = true,
                dialogTitle = "Sujungti su kita preke / pervadinti",
                suggestions = existingGroupNames.filter { it != group.genericName }.take(12),
                onDismiss = { showMergeGroupDialog = false },
                onSave = { newName, applyToAll ->
                    if (applyToAll) {
                        onUpdateItemsSpecificName(group.purchases.map { it.itemId }, newName)
                    } else {
                        onUpdateItemSpecificName(representative.itemId, newName)
                    }
                    showMergeGroupDialog = false
                }
            )
        } else {
            showMergeGroupDialog = false
        }
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    ForestCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ForestColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        AutoResizeAmountText(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            minFontSize = 10.sp,
            modifier = Modifier.fillMaxWidth()
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = ForestColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InteractivePriceLineChart(
    points: List<ShelfPurchasePoint>,
    values: List<Double>,
    unitLabel: String,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit
) {
    val gridColor = ForestColors.CardBorder
    val lineColor = ForestColors.Mint
    val selectedColor = ForestColors.Amber
    val cardFillColor = ForestColors.Card

    val minVal = values.minOrNull() ?: 0.0
    val maxVal = values.maxOrNull() ?: 1.0
    val padSpan = ((maxVal - minVal) * 0.15).coerceAtLeast(0.05)
    val axisMin = (minVal - padSpan).coerceAtLeast(0.0)
    val axisMax = maxVal + padSpan
    val axisRange = (axisMax - axisMin).coerceAtLeast(0.01)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Y ašies kainų etiketės
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .height(168.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                val midVal = (axisMin + axisMax) / 2.0
                Text(
                    text = formatCompactPrice(axisMax),
                    fontSize = 10.sp,
                    color = ForestColors.TextSecondary,
                    maxLines = 1
                )
                Text(
                    text = formatCompactPrice(midVal),
                    fontSize = 10.sp,
                    color = ForestColors.TextSecondary,
                    maxLines = 1
                )
                Text(
                    text = formatCompactPrice(axisMin),
                    fontSize = 10.sp,
                    color = ForestColors.TextSecondary,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(168.dp)
                    .pointerInput(values) {
                        detectTapGestures { tapOffset ->
                            if (values.isEmpty()) return@detectTapGestures
                            val padX = 12.dp.toPx()
                            val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                            val closestIdx = if (values.size == 1) {
                                0
                            } else {
                                values.indices.minByOrNull { idx ->
                                    val px = padX + (idx.toFloat() / (values.size - 1)) * usableW
                                    abs(tapOffset.x - px)
                                } ?: 0
                            }
                            onSelectIndex(closestIdx)
                        }
                    }
            ) {
                val padX = 12.dp.toPx()
                val padY = 12.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

                // Subtilus tinklelis (3 horizontalios linijos)
                for (step in 0..2) {
                    val y = padY + (step / 2f) * usableH
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                if (values.isEmpty()) return@Canvas

                val coords = values.mapIndexed { idx, v ->
                    val x = if (values.size == 1) {
                        size.width / 2f
                    } else {
                        padX + (idx.toFloat() / (values.size - 1)) * usableW
                    }
                    val y = padY + (1f - ((v - axisMin) / axisRange).toFloat().coerceIn(0f, 1f)) * usableH
                    Offset(x, y)
                }

                if (coords.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 1 until coords.size) {
                            val prev = coords[i - 1]
                            val curr = coords[i]
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, size.height - padY)
                        lineTo(coords.first().x, size.height - padY)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(lineColor.copy(alpha = 0.22f), Color.Transparent),
                            startY = padY,
                            endY = size.height - padY
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // Vertikali pagalbinė linija pasirinktam taškui
                coords.getOrNull(selectedIndex)?.let { sel ->
                    drawLine(
                        color = selectedColor.copy(alpha = 0.45f),
                        start = Offset(sel.x, padY),
                        end = Offset(sel.x, size.height - padY),
                        strokeWidth = 1.2.dp.toPx()
                    )
                }

                // Taškai kiekvienam pirkimui
                coords.forEachIndexed { idx, pt ->
                    val isSel = idx == selectedIndex
                    if (isSel) {
                        drawCircle(color = selectedColor.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = pt)
                        drawCircle(color = selectedColor, radius = 5.5.dp.toPx(), center = pt)
                        drawCircle(color = cardFillColor, radius = 2.2.dp.toPx(), center = pt)
                    } else {
                        drawCircle(color = lineColor, radius = 4.dp.toPx(), center = pt)
                        drawCircle(color = cardFillColor, radius = 1.6.dp.toPx(), center = pt)
                    }
                }
            }
        }

        // X ašies datų etiketės
        if (points.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 62.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Formatters.formatShortDate(points.first().date),
                    fontSize = 10.sp,
                    color = ForestColors.TextSecondary
                )
                if (points.size >= 3) {
                    Text(
                        text = Formatters.formatShortDate(points[points.size / 2].date),
                        fontSize = 10.sp,
                        color = ForestColors.TextSecondary
                    )
                }
                if (points.size >= 2) {
                    Text(
                        text = Formatters.formatShortDate(points.last().date),
                        fontSize = 10.sp,
                        color = ForestColors.TextSecondary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditGenericNameDialog(
    point: ShelfPurchasePoint,
    groupSize: Int,
    defaultApplyToAll: Boolean = false,
    dialogTitle: String? = null,
    suggestions: List<String>,
    onDismiss: () -> Unit,
    onSave: (newName: String, applyToAllInGroup: Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    var input by remember(point.itemId, defaultApplyToAll) { mutableStateOf(point.genericName) }
    var applyToAll by remember(point.itemId, defaultApplyToAll) { mutableStateOf(defaultApplyToAll) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle ?: strings.shelfEditGenericTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${point.rawName} (${point.storeName})",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Konkretus prekės pavadinimas (gamintojas + rūšis)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (groupSize > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { applyToAll = !applyToAll }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = applyToAll, onCheckedChange = { applyToAll = it })
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Pritaikyti visiems $groupSize šios grupės pirkimams",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextPrimary
                        )
                    }
                }
                if (suggestions.isNotEmpty()) {
                    HorizontalDivider(color = ForestColors.CardBorder)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        suggestions.forEach { existing ->
                            SuggestionChip(
                                onClick = { input = existing },
                                label = { Text(existing, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleaned = input.trim()
                    if (cleaned.isNotBlank()) onSave(cleaned, applyToAll)
                },
                enabled = input.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestColors.Mint,
                    contentColor = ForestColors.OnAccent
                )
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

@Composable
private fun DepositReturnDialog(
    accumulatedDeposit: Double,
    onConfirmReturn: (Double) -> Unit,
    onWriteOffZero: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val bottleCount = (accumulatedDeposit / 0.10).roundToInt().coerceAtLeast(0)
    var amountInput by remember(accumulatedDeposit) {
        mutableStateOf(Formatters.formatPriceInput(accumulatedDeposit))
    }

    val parsedAmount = (Formatters.parseDecimalInput(amountInput) ?: 0.0).coerceAtLeast(0.0)
    val remainingAfter = ((accumulatedDeposit - parsedAmount).coerceAtLeast(0.0) * 100.0).roundToInt() / 100.0

    fun adjustBy(delta: Double) {
        val next = ((parsedAmount + delta).coerceIn(0.0, accumulatedDeposit) * 100.0).roundToInt() / 100.0
        amountInput = Formatters.formatPriceInput(next)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Taros grąžinimas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sukaupta: ${Formatters.formatEur(accumulatedDeposit)} ($bottleCount vnt.)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.Mint
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Grąžinta suma (€)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { adjustBy(-0.10) },
                        enabled = parsedAmount > 0.0,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("-0,10 €", color = ForestColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { adjustBy(+0.10) },
                        enabled = parsedAmount < accumulatedDeposit,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("+0,10 €", color = ForestColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }

                Text(
                    text = "Liks namie: ${Formatters.formatEur(remainingAfter)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ForestColors.TextPrimary
                )

                HorizontalDivider(color = ForestColors.CardBorder)

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = onWriteOffZero,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Nurašyti likutį (0,00 €)",
                            color = ForestColors.Coral,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Jei dalis taros pasimetė ar sulūžo – nustato realų likutį į 0,00 €.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.TextSecondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsedAmount > 0.0) onConfirmReturn(parsedAmount) },
                enabled = parsedAmount > 0.0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestColors.Mint,
                    contentColor = ForestColors.OnAccent
                )
            ) {
                Text("Patvirtinti grąžinimą", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

// ---------- Grupavimas ir formatavimas ----------

private fun buildShelfGroups(
    receipts: List<ReceiptWithItems>,
    pinnedProducts: Set<String>
): List<ShelfProductGroup> {
    val points = mutableListOf<ShelfPurchasePoint>()

    receipts.forEach { receiptWithItems ->
        val receipt = receiptWithItems.receipt
        // Išlaidos be čekio (komunalinės, šildymo kuras ir kt.) neįtraukiamos į prekių kainų kreives
        if (receipt.isWithoutReceipt) return@forEach
        val parsedDate = runCatching { LocalDate.parse(receipt.dateIso) }.getOrElse { LocalDate.now() }
        receiptWithItems.items.forEach { item ->
            if (item.name.isBlank() || item.price <= 0.0) return@forEach
            val qty = if (item.quantity > 0.0) item.quantity else 1.0
            val packPrice = ((item.price / qty) * 100.0).roundToInt() / 100.0
            val info = ProductPriceNormalizer.resolve(
                rawName = item.name,
                linePrice = item.price,
                quantity = qty,
                storedGenericName = item.genericName,
                storedSpecificName = item.specificName,
                storedPackageSize = item.packageSize,
                storedBaseUnit = item.baseUnit,
                storedNormalizedPrice = item.normalizedPrice
            )
            points += ShelfPurchasePoint(
                itemId = item.id,
                date = parsedDate,
                dateIso = receipt.dateIso,
                storeName = receipt.storeName,
                rawName = item.name.trim(),
                genericName = info.specificName,
                packPrice = packPrice,
                normalizedPrice = info.normalizedPrice,
                displayUnitLabel = info.displayUnitLabel,
                category = item.category
            )
        }
    }

    return points
        .groupBy { it.genericName.lowercase(Locale.getDefault()) }
        .values
        .map { groupPoints ->
            val sorted = groupPoints.sortedWith(compareBy<ShelfPurchasePoint> { it.date }.thenBy { it.itemId })
            val displayName = sorted.last().genericName
            val latest = sorted.last()
            val firstPrice = sorted.first().normalizedPrice
            val changePct = if (sorted.size >= 2 && firstPrice > 0.0) {
                ((latest.normalizedPrice - firstPrice) / firstPrice) * 100.0
            } else {
                null
            }
            val isPinned = pinnedProducts.any { it.equals(displayName, ignoreCase = true) }
            ShelfProductGroup(
                genericName = displayName,
                isPinned = isPinned,
                purchases = sorted,
                latestNormalizedPrice = latest.normalizedPrice,
                displayUnitLabel = latest.displayUnitLabel,
                changePercent = changePct
            )
        }
        .sortedWith(
            compareByDescending<ShelfProductGroup> { it.isPinned }
                .thenByDescending { it.purchaseCount }
                .thenBy { it.genericName }
        )
}

@Composable
private fun ShoppingListRowCard(
    item: ShoppingListItemEntity,
    onToggleChecked: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    ForestCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleChecked(!item.isChecked) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isChecked,
                onCheckedChange = onToggleChecked
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.quantity != 1.0) {
                        "${item.name} ×${Formatters.formatQuantity(item.quantity)}"
                    } else {
                        item.name
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = if (item.isChecked) ForestColors.TextSecondary else ForestColors.TextPrimary,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val metaParts = buildList {
                    item.estimatedPrice?.takeIf { it > 0.0 }?.let { price ->
                        add("~${Formatters.formatEur(price * item.quantity)}")
                    }
                    item.cheapestStore?.takeIf { it.isNotBlank() }?.let { store ->
                        add("pigiausiai $store")
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.isChecked) ForestColors.TextSecondary else ForestColors.Mint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Ištrinti",
                    tint = ForestColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun formatUnitPrice(value: Double, unitLabel: String): String {
    val num = String.format(Locale.forLanguageTag("lt-LT"), "%.2f", value)
    return "$num $unitLabel"
}

private fun formatCompactPrice(value: Double): String {
    return String.format(Locale.forLanguageTag("lt-LT"), "%.2f €", value)
}
