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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lt.cekiukas.app.data.local.IncomeEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.data.model.CategoryCatalog
import lt.cekiukas.app.data.model.StoreBrandResolver
import lt.cekiukas.app.ui.DayGroup
import lt.cekiukas.app.ui.HomeUiState
import lt.cekiukas.app.ui.TimelineEntry
import lt.cekiukas.app.ui.components.AutoResizeAmountText
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.InteractiveReceiptCalendarDialog
import lt.cekiukas.app.ui.components.PeriodSwitcher
import lt.cekiukas.app.ui.components.ReceiptStoreAvatar
import lt.cekiukas.app.ui.components.StoreBadge
import lt.cekiukas.app.ui.components.StoreLogoAvatar
import lt.cekiukas.app.ui.resolvePrimaryCategory
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate
import java.time.YearMonth

/**
 * „Čekiai“ skiltis – pilnas visų laikotarpio ir visos istorijos čekių, komunalinių,
 * išlaidų be čekio bei pajamų sąrašas su paieška, kalendoriumi ir Swipe-to-Delete.
 */
@Composable
fun ReceiptsScreen(
    state: HomeUiState,
    allReceipts: List<ReceiptWithItems>,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    onReceiptClick: (Long) -> Unit,
    onDeleteReceipt: (Long) -> Unit,
    onAddIncome: (title: String, amount: Double, dateIso: String) -> Unit,
    onDeleteIncome: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    var showReceiptCalendar by remember { mutableStateOf(false) }
    var showIncomeDialog by remember { mutableStateOf(false) }
    var incomePendingDelete by remember { mutableStateOf<IncomeEntity?>(null) }
    var pendingDeleteReceiptIds by remember { mutableStateOf(setOf<Long>()) }

    val today = remember { LocalDate.now() }
    val selectedFilterDate = remember(selectedFilterDateIso) {
        selectedFilterDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }

    val receiptDates = remember(allReceipts, pendingDeleteReceiptIds) {
        allReceipts
            .filter { it.receipt.id !in pendingDeleteReceiptIds }
            .mapNotNull { runCatching { LocalDate.parse(it.receipt.dateIso) }.getOrNull() }
            .toSet()
    }

    val filteredGroups = remember(
        state.dayGroups,
        allReceipts,
        searchQuery,
        selectedFilterDate,
        pendingDeleteReceiptIds
    ) {
        val visibleReceipts = allReceipts.filter { it.receipt.id !in pendingDeleteReceiptIds }
        val baseGroups = if (searchQuery.isNotBlank()) {
            searchReceiptsList(visibleReceipts, state.dayGroups, searchQuery)
        } else {
            state.dayGroups
        }
        baseGroups.mapNotNull { group ->
            if (selectedFilterDate != null && group.date != selectedFilterDate) {
                return@mapNotNull null
            }
            val remainingEntries = group.entries.filter { entry ->
                entry !is TimelineEntry.Receipt || entry.data.receipt.id !in pendingDeleteReceiptIds
            }
            if (remainingEntries.isEmpty()) {
                null
            } else {
                group.copy(
                    entries = remainingEntries,
                    expenseTotal = remainingEntries.filterIsInstance<TimelineEntry.Receipt>()
                        .sumOf { it.data.receipt.totalAmount },
                    incomeTotal = remainingEntries.filterIsInstance<TimelineEntry.Income>()
                        .sumOf { it.data.amount }
                )
            }
        }
    }

    fun handleSwipeDeleteReceipt(receiptWithItems: ReceiptWithItems) {
        val receipt = receiptWithItems.receipt
        pendingDeleteReceiptIds = pendingDeleteReceiptIds + receipt.id
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val timeoutJob = launch {
                delay(5_000L)
                snackbarHostState.currentSnackbarData?.dismiss()
            }
            val result = snackbarHostState.showSnackbar(
                message = "Ištrinta (${receipt.storeName} · ${Formatters.formatEur(receipt.totalAmount)})",
                actionLabel = "Atšaukti",
                duration = SnackbarDuration.Indefinite
            )
            timeoutJob.cancel()
            if (result == SnackbarResult.ActionPerformed) {
                pendingDeleteReceiptIds = pendingDeleteReceiptIds - receipt.id
            } else {
                onDeleteReceipt(receipt.id)
                pendingDeleteReceiptIds = pendingDeleteReceiptIds - receipt.id
            }
        }
    }

    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 114.dp + navBarBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Čekiai",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ForestColors.TextPrimary
                        )
                        Text(
                            text = "Visi čekiai, sąskaitos ir pajamos",
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestColors.TextSecondary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(ForestColors.Emerald.copy(alpha = 0.16f))
                            .border(1.dp, ForestColors.Emerald.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                            .clickable { showIncomeDialog = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = ForestColors.Mint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Pajamos",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = ForestColors.Mint
                        )
                    }
                }
            }

            item(key = "period") {
                PeriodSwitcher(
                    label = Formatters.formatPeriodLt(state.periodStart, state.periodEnd),
                    onPrevious = {
                        selectedFilterDateIso = null
                        onPreviousPeriod()
                    },
                    onNext = {
                        selectedFilterDateIso = null
                        onNextPeriod()
                    },
                    onDateClick = { showReceiptCalendar = true },
                    trailing = {
                        IconButton(onClick = { showReceiptCalendar = true }) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Čekių kalendorius",
                                tint = if (selectedFilterDate != null) ForestColors.Mint else ForestColors.TextPrimary
                            )
                        }
                    }
                )
            }

            item(key = "search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Ieškoti parduotuvės, prekės ar sumos…",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = ForestColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Išvalyti")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (selectedFilterDate != null) {
                item(key = "day_filter_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ForestColors.Emerald.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = ForestColors.Mint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = Formatters.formatDateLt(selectedFilterDate.toString()),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ForestColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { selectedFilterDateIso = null },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Rodyti visą mėnesį",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ForestColors.Mint
                                )
                            }
                        }
                    }
                }
            }

            if (filteredGroups.isEmpty()) {
                item(key = "empty") {
                    ReceiptsEmptyCard(isSearching = searchQuery.isNotBlank() || selectedFilterDate != null)
                }
            } else {
                filteredGroups.forEach { group ->
                    item(key = "day-${group.date}") {
                        ReceiptsDayGroupSection(
                            group = group,
                            today = today,
                            onReceiptClick = onReceiptClick,
                            onSwipeDeleteReceipt = ::handleSwipeDeleteReceipt,
                            onIncomeClick = { incomePendingDelete = it }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 12.dp, end = 12.dp, bottom = 96.dp + navBarBottomPadding)
        )
    }

    if (showReceiptCalendar) {
        val initialMonth = remember(selectedFilterDate, state.periodStart) {
            val ref = selectedFilterDate ?: state.periodStart
            YearMonth.of(ref.year, ref.month)
        }
        InteractiveReceiptCalendarDialog(
            initialMonth = initialMonth,
            selectedDate = selectedFilterDate,
            receiptDates = receiptDates,
            onSelectDate = { picked ->
                selectedFilterDateIso = picked.toString()
                onJumpToDate(picked)
                showReceiptCalendar = false
            },
            onClearFilter = {
                selectedFilterDateIso = null
                showReceiptCalendar = false
            },
            onDismiss = { showReceiptCalendar = false }
        )
    }

    if (showIncomeDialog) {
        IncomeDialog(
            onDismiss = { showIncomeDialog = false },
            onSave = { title, amount, dateIso ->
                onAddIncome(title, amount, dateIso)
                showIncomeDialog = false
            }
        )
    }

    incomePendingDelete?.let { income ->
        AlertDialog(
            onDismissRequest = { incomePendingDelete = null },
            containerColor = ForestColors.Card,
            title = { Text(income.title, color = ForestColors.TextPrimary) },
            text = {
                Text(
                    "${strings.incomeLabel}: +${Formatters.formatEur(income.amount)}\n" +
                        "${Formatters.formatDateLt(income.dateIso)}\n\n" +
                        strings.deleteIncomeQuestion,
                    color = ForestColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteIncome(income.id)
                        incomePendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = ForestColors.Coral)
                ) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { incomePendingDelete = null }) {
                    Text(strings.close)
                }
            }
        )
    }
}

@Composable
private fun ReceiptsDayGroupSection(
    group: DayGroup,
    today: LocalDate,
    onReceiptClick: (Long) -> Unit,
    onSwipeDeleteReceipt: (ReceiptWithItems) -> Unit,
    onIncomeClick: (IncomeEntity) -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = Formatters.formatDayHeader(group.date, today),
                style = MaterialTheme.typography.titleSmall,
                color = ForestColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            val (sumText, sumColor) = if (group.expenseTotal > 0.0 || group.incomeTotal == 0.0) {
                "-${Formatters.formatEur(group.expenseTotal)}" to ForestColors.TextPrimary
            } else {
                "+${Formatters.formatEur(group.incomeTotal)}" to ForestColors.Mint
            }
            AutoResizeAmountText(
                text = sumText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = sumColor,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .widthIn(max = 116.dp)
                    .wrapContentWidth(Alignment.End)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        ForestCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            group.entries.forEachIndexed { index, entry ->
                if (index > 0) {
                    HorizontalDivider(
                        color = ForestColors.CardBorder,
                        modifier = Modifier.padding(start = 66.dp)
                    )
                }
                when (entry) {
                    is TimelineEntry.Receipt -> {
                        key(entry.data.receipt.id) {
                            ReceiptsSwipeableRow(
                                entry = entry,
                                onClick = { onReceiptClick(entry.data.receipt.id) },
                                onSwipeDelete = { onSwipeDeleteReceipt(entry.data) }
                            )
                        }
                    }
                    is TimelineEntry.Income -> ReceiptsIncomeRow(
                        entry = entry,
                        onClick = { onIncomeClick(entry.data) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReceiptsSwipeableRow(
    entry: TimelineEntry.Receipt,
    onClick: () -> Unit,
    onSwipeDelete: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            if (target == SwipeToDismissBoxValue.EndToStart) {
                onSwipeDelete()
                true
            } else {
                false
            }
        }
    )

    LaunchedEffect(dismissState.targetValue) {
        if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ForestColors.Coral)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Ištrinti čekį",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        content = {
            Box(modifier = Modifier.background(ForestColors.Card)) {
                ReceiptsItemRow(entry = entry, onClick = onClick)
            }
        }
    )
}

@Composable
private fun ReceiptsItemRow(entry: TimelineEntry.Receipt, onClick: () -> Unit) {
    val receipt = entry.data.receipt
    val items = entry.data.items
    val itemsSummary = if (items.isEmpty()) {
        entry.data.resolvePrimaryCategory()
    } else {
        val parts = items.take(3).map { item ->
            val shortName = item.name.trim()
            if (item.quantity != 1.0) {
                "$shortName ×${Formatters.formatQuantity(item.quantity)}"
            } else {
                shortName
            }
        }
        val joined = parts.joinToString(" · ")
        if (items.size > 3) "$joined · +${items.size - 3}" else joined
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val primaryCat = entry.data.resolvePrimaryCategory()
        val hasBrand = remember(receipt.storeName) { StoreBrandResolver.resolve(receipt.storeName) != null }
        if (hasBrand || !receipt.isWithoutReceipt) {
            StoreLogoAvatar(
                storeName = receipt.storeName,
                categoryIcon = CategoryCatalog.definitionFor(primaryCat).icon,
                size = 40.dp
            )
        } else {
            ReceiptStoreAvatar(
                storeName = receipt.storeName,
                primaryCategory = primaryCat,
                isWithoutReceipt = receipt.isWithoutReceipt
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = receipt.storeName,
                style = MaterialTheme.typography.titleSmall,
                color = ForestColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = itemsSummary,
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            AutoResizeAmountText(
                text = "-${Formatters.formatEur(receipt.totalAmount)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ForestColors.TextPrimary,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .widthIn(max = 116.dp)
                    .wrapContentWidth(Alignment.End)
            )
            Text(
                text = Formatters.formatShortDate(entry.date),
                style = MaterialTheme.typography.labelSmall,
                color = ForestColors.TextSecondary
            )
        }
    }
}

@Composable
private fun ReceiptsIncomeRow(entry: TimelineEntry.Income, onClick: () -> Unit) {
    val income = entry.data
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StoreBadge(
            name = income.title,
            color = ForestColors.Emerald,
            overrideText = "+"
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = income.title,
                style = MaterialTheme.typography.titleSmall,
                color = ForestColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Pajamos",
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            AutoResizeAmountText(
                text = "+${Formatters.formatEur(income.amount)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ForestColors.Mint,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .widthIn(max = 116.dp)
                    .wrapContentWidth(Alignment.End)
            )
            Text(
                text = Formatters.formatShortDate(entry.date),
                style = MaterialTheme.typography.labelSmall,
                color = ForestColors.TextSecondary
            )
        }
    }
}

@Composable
private fun ReceiptsEmptyCard(isSearching: Boolean) {
    val strings = LocalAppStrings.current
    ForestCard(contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = if (isSearching) Icons.Default.SearchOff else Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = ForestColors.Mint,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isSearching) strings.noSearchResultsTitle else strings.noEntriesTitle,
                style = MaterialTheme.typography.titleMedium,
                color = ForestColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isSearching) strings.noSearchResultsSubtitle else strings.noEntriesSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun matchesReceiptAmount(amount: Double, rawQuery: String): Boolean {
    val cleanQuery = rawQuery.replace("€", "").replace(" ", "").trim()
    if (cleanQuery.isEmpty() || !cleanQuery.any { it.isDigit() }) return false
    val qDot = cleanQuery.replace(',', '.')
    val qComma = cleanQuery.replace('.', ',')
    val formattedComma = Formatters.formatPriceInput(amount)
    val formattedDot = formattedComma.replace(',', '.')
    val eurString = Formatters.formatEur(amount).lowercase()
    return formattedComma.contains(qComma) ||
        formattedDot.contains(qDot) ||
        eurString.contains(rawQuery)
}

private fun searchReceiptsList(
    allReceipts: List<ReceiptWithItems>,
    currentGroups: List<DayGroup>,
    query: String
): List<DayGroup> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return currentGroups

    val matchingReceipts = allReceipts.filter { rwi ->
        rwi.receipt.storeName.lowercase().contains(q) ||
            rwi.items.any { it.name.lowercase().contains(q) } ||
            matchesReceiptAmount(rwi.receipt.totalAmount, q)
    }

    val matchingIncomes = currentGroups.flatMap { it.entries }
        .filterIsInstance<TimelineEntry.Income>()
        .filter { inc ->
            inc.data.title.lowercase().contains(q) || matchesReceiptAmount(inc.data.amount, q)
        }

    val entries = buildList<TimelineEntry> {
        matchingReceipts.forEach { rwi ->
            val date = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrElse { LocalDate.now() }
            add(TimelineEntry.Receipt(rwi, date))
        }
        addAll(matchingIncomes)
    }

    return entries
        .groupBy { it.date }
        .entries
        .sortedByDescending { it.key }
        .map { (date, dayEntries) ->
            val sorted = dayEntries.sortedByDescending { it.sortKey }
            DayGroup(
                date = date,
                expenseTotal = sorted.filterIsInstance<TimelineEntry.Receipt>()
                    .sumOf { it.data.receipt.totalAmount },
                incomeTotal = sorted.filterIsInstance<TimelineEntry.Income>()
                    .sumOf { it.data.amount },
                entries = sorted
            )
        }
}
