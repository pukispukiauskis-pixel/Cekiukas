package lt.cekiukas.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.input.KeyboardType
import lt.cekiukas.app.data.local.RecurringEntryEntity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import lt.cekiukas.app.ui.components.InteractiveReceiptCalendarDialog
import lt.cekiukas.app.ui.components.ReceiptStoreAvatar
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.data.local.CategoryNode
import lt.cekiukas.app.data.local.IncomeEntity
import lt.cekiukas.app.data.local.PendingReceiptEntity
import lt.cekiukas.app.data.local.ReceiptWithItems
import lt.cekiukas.app.ui.BudgetSummary
import lt.cekiukas.app.ui.CategoryLimitAlert
import lt.cekiukas.app.ui.DayGroup
import lt.cekiukas.app.ui.HomeUiState
import lt.cekiukas.app.ui.TimelineEntry
import lt.cekiukas.app.ui.components.ForestCard
import lt.cekiukas.app.ui.components.ForestDatePickerDialog
import lt.cekiukas.app.ui.components.Hourglass
import lt.cekiukas.app.ui.components.PeriodSwitcher
import lt.cekiukas.app.ui.components.SpeedDialAction
import lt.cekiukas.app.ui.components.SpeedDialFab
import lt.cekiukas.app.ui.components.StoreBadge
import lt.cekiukas.app.ui.resolvePrimaryCategory
import lt.cekiukas.app.ui.theme.ForestColors
import lt.cekiukas.app.ui.theme.LocalAppStrings
import lt.cekiukas.app.util.Formatters
import java.time.LocalDate

data class RecurringConfirmItem(
    val entry: RecurringEntryEntity,
    val dueDateIso: String,
    val amount: Double
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    allReceipts: List<ReceiptWithItems>,
    categoryTree: List<CategoryNode> = emptyList(),
    defaultNoReceiptCategory: String? = null,
    defaultNoReceiptSubcategory: String? = null,
    recurringEntries: List<RecurringEntryEntity> = emptyList(),
    pendingReceipts: List<PendingReceiptEntity>,
    isProcessingQueue: Boolean,
    showBackupReminder: Boolean = false,
    onOpenBackupSettings: () -> Unit = {},
    onProcessPendingQueue: () -> Unit,
    onConfirmRecurringExpenses: (List<RecurringConfirmItem>) -> Unit = {},
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onJumpToDate: (LocalDate) -> Unit,
    onReceiptClick: (Long) -> Unit,
    onDeleteReceipt: (Long) -> Unit = {},
    onOpenCamera: () -> Unit = {},
    onOpenUtilityBill: () -> Unit = {},
    openExpenseWithoutReceiptSignal: Int = 0,
    onImageSelected: (Uri) -> Unit,
    onManualExpense: () -> Unit,
    onAddExpenseWithoutReceipt: (
        title: String,
        amount: Double,
        category: String,
        subcategory: String,
        dateIso: String,
        attachmentImagePath: String?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onAddIncome: (title: String, amount: Double, dateIso: String) -> Unit,
    onDeleteIncome: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    var backupBannerDismissed by rememberSaveable { mutableStateOf(false) }
    var recurringBannerDismissed by rememberSaveable { mutableStateOf(false) }
    var showRecurringConfirmDialog by remember { mutableStateOf(false) }
    var showIncomeDialog by remember { mutableStateOf(false) }
    var showExpenseWithoutReceiptDialog by remember { mutableStateOf(false) }
    var showPriceCheck by remember { mutableStateOf(false) }
    var showReceiptCalendar by remember { mutableStateOf(false) }
    var incomePendingDelete by remember { mutableStateOf<IncomeEntity?>(null) }
    var pendingDeleteReceiptIds by remember { mutableStateOf(setOf<Long>()) }

    val selectedFilterDate = remember(selectedFilterDateIso) {
        selectedFilterDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }

    val receiptDates = remember(allReceipts, pendingDeleteReceiptIds) {
        allReceipts
            .filter { it.receipt.id !in pendingDeleteReceiptIds }
            .mapNotNull { runCatching { LocalDate.parse(it.receipt.dateIso) }.getOrNull() }
            .toSet()
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> uri?.let(onImageSelected) }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImageSelected) }

    LaunchedEffect(openExpenseWithoutReceiptSignal) {
        if (openExpenseWithoutReceiptSignal > 0) {
            showExpenseWithoutReceiptDialog = true
        }
    }

    BackHandler(enabled = fabExpanded) { fabExpanded = false }

    val today = LocalDate.now()

    val dueRecurringExpenses = remember(recurringEntries, allReceipts, state.periodStart, state.periodEnd, today) {
        computeDueRecurringExpenses(
            recurringEntries = recurringEntries,
            allReceipts = allReceipts,
            periodStart = state.periodStart,
            periodEnd = state.periodEnd,
            today = today
        )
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
            searchAcrossAllReceipts(visibleReceipts, state.dayGroups, searchQuery)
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
                message = "Čekis ištrintas (${receipt.storeName} · ${Formatters.formatEur(receipt.totalAmount)})",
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

    val speedDialActions = listOf(
        SpeedDialAction("Galerija", Icons.Default.Image) {
            runCatching { galleryLauncher.launch("image/*") }
        },
        SpeedDialAction("PDF / Failas", Icons.Default.AttachFile) {
            runCatching { fileLauncher.launch(arrayOf("image/*", "application/pdf")) }
        },
        SpeedDialAction("Komunaliniai", Icons.Default.Bolt) { onOpenUtilityBill() },
        SpeedDialAction("Be čekio", Icons.Default.Edit) { showExpenseWithoutReceiptDialog = true },
        SpeedDialAction(strings.speedDialIncome, Icons.Default.Savings) { showIncomeDialog = true }
    )

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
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

            if (pendingReceipts.isNotEmpty()) {
                item(key = "pending_queue") {
                    PendingQueueBanner(
                        count = pendingReceipts.size,
                        isProcessing = isProcessingQueue,
                        onAnalyzeAll = onProcessPendingQueue
                    )
                }
            }

            if (showBackupReminder && !backupBannerDismissed) {
                item(key = "backup_reminder") {
                    BackupReminderBanner(
                        onBackupClick = onOpenBackupSettings,
                        onDismiss = { backupBannerDismissed = true }
                    )
                }
            }

            item(key = "budget") {
                BudgetCard(
                    budget = state.budget,
                    onAddIncomeClick = { showIncomeDialog = true }
                )
            }

            if (state.limitAlerts.isNotEmpty()) {
                item(key = "limit_alerts") {
                    LimitAlertBanner(alerts = state.limitAlerts)
                }
            }

            if (dueRecurringExpenses.isNotEmpty() && !recurringBannerDismissed) {
                item(key = "due_recurring_banner") {
                    DueRecurringBanner(
                        count = dueRecurringExpenses.size,
                        onOpen = { showRecurringConfirmDialog = true },
                        onDismiss = { recurringBannerDismissed = true }
                    )
                }
            }

            // Kompaktiškas greitosios paieškos laukelis virš čekių sąrašo
            if (allReceipts.isNotEmpty() || searchQuery.isNotEmpty()) {
                item(key = "quick_search_bar") {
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
            }

            if (selectedFilterDate != null) {
                item(key = "day_filter_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ForestColors.Mint.copy(alpha = 0.14f),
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
                    EmptyTimelineCard(isSearching = searchQuery.isNotBlank() || selectedFilterDate != null)
                }
            } else {
                filteredGroups.forEach { group ->
                    item(key = "day-${group.date}") {
                        DayGroupSection(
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

        AnimatedVisibility(
            visible = fabExpanded,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { fabExpanded = false }
            )
        }

        SpeedDialFab(
            expanded = fabExpanded,
            onExpandedChange = { fabExpanded = it },
            actions = speedDialActions,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 8.dp)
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

    if (showExpenseWithoutReceiptDialog) {
        ExpenseWithoutReceiptDialog(
            categoryTree = categoryTree,
            defaultCategory = defaultNoReceiptCategory,
            defaultSubcategory = defaultNoReceiptSubcategory,
            onDismiss = { showExpenseWithoutReceiptDialog = false },
            onSave = { title, amount, category, subcategory, dateIso, attachmentPath ->
                onAddExpenseWithoutReceipt(title, amount, category, subcategory, dateIso, attachmentPath)
                showExpenseWithoutReceiptDialog = false
            }
        )
    }

    if (showRecurringConfirmDialog && dueRecurringExpenses.isNotEmpty()) {
        RecurringExpensesConfirmDialog(
            items = dueRecurringExpenses,
            onConfirm = { chosen ->
                showRecurringConfirmDialog = false
                onConfirmRecurringExpenses(chosen)
            },
            onDismiss = { showRecurringConfirmDialog = false }
        )
    }

    if (showPriceCheck) {
        PriceCheckDialog(
            receipts = allReceipts,
            onDismiss = { showPriceCheck = false }
        )
    }

    incomePendingDelete?.let { income ->
        AlertDialog(
            onDismissRequest = { incomePendingDelete = null },
            title = { Text(income.title) },
            text = {
                Text(
                    "${strings.incomeLabel}: +${Formatters.formatEur(income.amount)}\n" +
                        "${Formatters.formatDateLt(income.dateIso)}\n\n" +
                        strings.deleteIncomeQuestion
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

private fun matchesAmount(amount: Double, rawQuery: String): Boolean {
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

private fun searchAcrossAllReceipts(
    allReceipts: List<ReceiptWithItems>,
    currentGroups: List<DayGroup>,
    query: String
): List<DayGroup> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return currentGroups

    val matchingReceipts = allReceipts.filter { rwi ->
        rwi.receipt.storeName.lowercase().contains(q) ||
            rwi.items.any { it.name.lowercase().contains(q) } ||
            matchesAmount(rwi.receipt.totalAmount, q)
    }

    val matchingIncomes = currentGroups.flatMap { it.entries }
        .filterIsInstance<TimelineEntry.Income>()
        .filter { inc ->
            inc.data.title.lowercase().contains(q) || matchesAmount(inc.data.amount, q)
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

// ---------- Biudžeto kortelė ----------

@Composable
private fun BudgetCard(
    budget: BudgetSummary,
    onAddIncomeClick: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val isNegative = budget.remaining < 0.0
    val remainingText = Formatters.formatEur(budget.remaining)

    val today = remember { LocalDate.now() }
    val totalDays = remember(budget.periodStart, budget.periodEnd) {
        (ChronoUnit.DAYS.between(budget.periodStart, budget.periodEnd).toInt() + 1).coerceAtLeast(1)
    }
    val elapsedDays = remember(budget.periodStart, budget.periodEnd, today, totalDays) {
        when {
            today.isBefore(budget.periodStart) -> 0
            today.isAfter(budget.periodEnd) -> totalDays
            else -> (ChronoUnit.DAYS.between(budget.periodStart, today).toInt() + 1).coerceIn(1, totalDays)
        }
    }
    val elapsedFraction = (elapsedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        isNegative || budget.spentFraction > elapsedFraction + 0.12f -> ForestColors.Coral
        budget.spentFraction > elapsedFraction -> ForestColors.Amber
        else -> ForestColors.Mint
    }
    val trackColor = ForestColors.CardBorder
    val markerColor = ForestColors.TextPrimary

    ForestCard(contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Hourglass(
                remainingFraction = budget.remainingFraction,
                modifier = Modifier.size(width = 58.dp, height = 92.dp)
            )
            Spacer(modifier = Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${strings.leftUntilPrefix} ${Formatters.formatDayMonthLt(budget.periodEnd)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ForestColors.TextSecondary
                )
                Text(
                    text = remainingText,
                    style = if (remainingText.length > 11) {
                        MaterialTheme.typography.headlineMedium
                    } else {
                        MaterialTheme.typography.displaySmall
                    },
                    color = if (isNegative) ForestColors.Coral else ForestColors.TextPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${strings.spentWord} ${Formatters.formatEur(budget.spent)} · ${budget.daysLeft} ${strings.daysShort} · " +
                        "~${Formatters.formatEur(budget.perDay)}${strings.perDayShort}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                if (budget.reservedForBills > 0.0) {
                    Text(
                        text = "Rezervuota sąskaitoms: ${Formatters.formatEur(budget.reservedForBills)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ForestColors.Amber
                    )
                }
                if (budget.carryOver != 0.0) {
                    Text(
                        text = "${strings.carryOverPrefix} ${Formatters.formatEur(budget.carryOver)} ${strings.carryOverSuffix}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (budget.carryOver < 0.0) ForestColors.Coral else ForestColors.TextSecondary
                    )
                }
                val forecastLine: Pair<String, Color>? = when {
                    budget.runsOutDaysEarly != null && budget.runsOutDaysEarly > 0 ->
                        "Biudžetas baigsis ${budget.runsOutDaysEarly} d. anksčiau" to ForestColors.Coral
                    budget.projectedEndBalance != null && budget.projectedEndBalance >= 0.0 ->
                        "Šiuo tempu ciklo pabaigoje liks +${Formatters.formatEur(budget.projectedEndBalance)}" to ForestColors.Mint
                    budget.projectedEndBalance != null && budget.projectedEndBalance < 0.0 ->
                        "Šiuo tempu ciklo pabaigoje trūks ${Formatters.formatEur(-budget.projectedEndBalance)}" to ForestColors.Coral
                    else -> null
                }
                if (forecastLine != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = forecastLine.first,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = forecastLine.second
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Biudžeto juosta su vertikaliu dienos žymekliu (marker)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
        ) {
            val barH = 6.dp.toPx()
            val barTop = (size.height - barH) / 2f
            val corner = CornerRadius(barH / 2f, barH / 2f)

            // Fono juosta
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barH),
                cornerRadius = corner
            )

            // Išlaidų užpildas
            val fillW = (size.width * budget.spentFraction.coerceIn(0f, 1f))
            if (fillW > 0f) {
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(fillW.coerceAtLeast(barH), barH),
                    cornerRadius = corner
                )
            }

            // Vertikali punktyrinė / balta dienos žyma
            val markerX = (size.width * elapsedFraction).coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
            drawLine(
                color = markerColor.copy(alpha = 0.92f),
                start = Offset(markerX, 0f),
                end = Offset(markerX, size.height),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Šiandien ($elapsedDays d. / $totalDays d.)",
                style = MaterialTheme.typography.labelSmall,
                color = ForestColors.TextSecondary
            )
            Text(
                text = "Išleista ${(budget.spentFraction * 100f).roundToInt()} %",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = barColor
            )
        }

        if (!budget.hasAnyIncome) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = strings.addIncomeHint,
                style = MaterialTheme.typography.bodySmall,
                color = ForestColors.Amber,
                modifier = Modifier.clickable(onClick = onAddIncomeClick)
            )
        }
    }
}

// ---------- Dienų sąrašas ----------

@Composable
private fun DayGroupSection(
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
                modifier = Modifier.weight(1f)
            )
            val (sumText, sumColor) = if (group.expenseTotal > 0.0 || group.incomeTotal == 0.0) {
                Formatters.formatEur(group.expenseTotal) to ForestColors.TextPrimary
            } else {
                "+${Formatters.formatEur(group.incomeTotal)}" to ForestColors.Mint
            }
            Text(
                text = sumText,
                style = MaterialTheme.typography.titleSmall,
                color = sumColor
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        ForestCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            group.entries.forEachIndexed { index, entry ->
                if (index > 0) {
                    HorizontalDivider(
                        color = ForestColors.CardBorder,
                        modifier = Modifier.padding(start = 68.dp)
                    )
                }
                when (entry) {
                    is TimelineEntry.Receipt -> {
                        key(entry.data.receipt.id) {
                            SwipeableReceiptRow(
                                entry = entry,
                                onClick = { onReceiptClick(entry.data.receipt.id) },
                                onSwipeDelete = { onSwipeDeleteReceipt(entry.data) }
                            )
                        }
                    }
                    is TimelineEntry.Income -> IncomeRow(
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
private fun SwipeableReceiptRow(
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
                ReceiptRow(entry = entry, onClick = onClick)
            }
        }
    )
}

@Composable
private fun ReceiptRow(entry: TimelineEntry.Receipt, onClick: () -> Unit) {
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
        ReceiptStoreAvatar(
            storeName = receipt.storeName,
            primaryCategory = entry.data.resolvePrimaryCategory(),
            isWithoutReceipt = receipt.isWithoutReceipt
        )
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
        Spacer(modifier = Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = Formatters.formatEur(receipt.totalAmount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ForestColors.TextPrimary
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
private fun IncomeRow(entry: TimelineEntry.Income, onClick: () -> Unit) {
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
            color = ForestColors.Mint,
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
        Spacer(modifier = Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "+${Formatters.formatEur(income.amount)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ForestColors.Mint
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
private fun LimitAlertBanner(alerts: List<CategoryLimitAlert>) {
    val hasExceeded = alerts.any { it.isExceeded }
    val accent = if (hasExceeded) ForestColors.Coral else ForestColors.Amber
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.45f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (hasExceeded) "Viršytas mėnesio limitas" else "Artėja mėnesio limito riba",
                style = MaterialTheme.typography.titleSmall,
                color = accent
            )
        }
        alerts.forEach { alert ->
            val itemAccent = if (alert.isExceeded) ForestColors.Coral else ForestColors.Amber
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${alert.categoryName} (${alert.percent} %)",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextPrimary
                )
                Text(
                    text = "${Formatters.formatEur(alert.spent)} / ${Formatters.formatEur(alert.limit)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = itemAccent
                )
            }
        }
    }
}

@Composable
private fun PendingQueueBanner(
    count: Int,
    isProcessing: Boolean,
    onAnalyzeAll: () -> Unit
) {
    val label = when {
        count % 100 in 11..19 -> "Laukia analizės: $count čekių"
        count % 10 == 1 -> "Laukia analizės: $count čekis"
        count % 10 in 2..9 -> "Laukia analizės: $count čekiai"
        else -> "Laukia analizės: $count čekių"
    }
    ForestCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ScheduleSend,
                contentDescription = null,
                tint = ForestColors.Amber,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = ForestColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onAnalyzeAll,
                enabled = !isProcessing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestColors.Mint,
                    contentColor = ForestColors.OnAccent
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = ForestColors.OnAccent
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isProcessing) "Analizuojama…" else "Analizuoti visus",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DueRecurringBanner(
    count: Int,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    ForestCard(
        onClick = onOpen,
        contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Repeat,
                contentDescription = null,
                tint = ForestColors.Mint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Patvirtinti šio mėnesio pastovias išlaidas ($count)",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = ForestColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onOpen,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Atidaryti",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.Mint
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Uždaryti",
                    tint = ForestColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun RecurringExpensesConfirmDialog(
    items: List<RecurringConfirmItem>,
    onConfirm: (List<RecurringConfirmItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedMap = remember(items) {
        androidx.compose.runtime.mutableStateMapOf<Long, Boolean>().apply {
            items.forEach { put(it.entry.id, true) }
        }
    }
    val amountTextMap = remember(items) {
        androidx.compose.runtime.mutableStateMapOf<Long, String>().apply {
            items.forEach { put(it.entry.id, Formatters.formatPriceInput(it.amount)) }
        }
    }
    val selectedCount = items.count { selectedMap[it.entry.id] == true }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForestColors.Card,
        title = {
            Text(
                text = "Šio mėnesio pastovios išlaidos",
                color = ForestColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pažymėkite ir, jei reikia, patikslinkite sumas. Patvirtintos išlaidos bus įrašytos kaip „Išlaidos be čekio“.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ForestColors.TextSecondary
                )
                items.forEach { item ->
                    val checked = selectedMap[item.entry.id] ?: true
                    val amtText = amountTextMap[item.entry.id] ?: Formatters.formatPriceInput(item.amount)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { selectedMap[item.entry.id] = it }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.entry.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ForestColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.entry.category} · ${item.entry.dayOfMonth} d.",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForestColors.TextSecondary
                            )
                        }
                        OutlinedTextField(
                            value = amtText,
                            onValueChange = { amountTextMap[item.entry.id] = it },
                            singleLine = true,
                            suffix = { Text("€") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.width(104.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val confirmed = items.mapNotNull { item ->
                        if (selectedMap[item.entry.id] != true) return@mapNotNull null
                        val parsed = Formatters.parseDecimalInput(amountTextMap[item.entry.id].orEmpty())
                            ?.takeIf { it > 0.0 }
                            ?: item.amount
                        item.copy(amount = parsed)
                    }
                    if (confirmed.isNotEmpty()) {
                        onConfirm(confirmed)
                    } else {
                        onDismiss()
                    }
                },
                enabled = selectedCount > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ForestColors.Mint,
                    contentColor = ForestColors.OnAccent
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Įtraukti pasirinktas ($selectedCount)", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Atšaukti")
            }
        }
    )
}

private fun computeDueRecurringExpenses(
    recurringEntries: List<RecurringEntryEntity>,
    allReceipts: List<ReceiptWithItems>,
    periodStart: LocalDate,
    periodEnd: LocalDate,
    today: LocalDate
): List<RecurringConfirmItem> {
    if (recurringEntries.isEmpty() || periodStart.isAfter(today)) return emptyList()

    val existingTitlesInPeriod = allReceipts
        .filter { rwi ->
            val d = runCatching { LocalDate.parse(rwi.receipt.dateIso) }.getOrNull()
            d != null && !d.isBefore(periodStart) && !d.isAfter(periodEnd)
        }
        .map { it.receipt.storeName.trim().lowercase() }
        .toSet()

    return recurringEntries
        .filter { !it.isIncome && it.amount > 0.0 }
        .mapNotNull { entry ->
            if (entry.title.trim().lowercase() in existingTitlesInPeriod) return@mapNotNull null
            val dueDate = findDueDateInPeriod(periodStart, periodEnd, entry.dayOfMonth) ?: return@mapNotNull null
            if (dueDate.isAfter(today)) return@mapNotNull null
            RecurringConfirmItem(
                entry = entry,
                dueDateIso = dueDate.toString(),
                amount = entry.amount
            )
        }
}

private fun findDueDateInPeriod(
    periodStart: LocalDate,
    periodEnd: LocalDate,
    dayOfMonth: Int
): LocalDate? {
    val startYm = YearMonth.of(periodStart.year, periodStart.month)
    val endYm = YearMonth.of(periodEnd.year, periodEnd.month)
    val candidate1 = startYm.atDay(dayOfMonth.coerceIn(1, startYm.lengthOfMonth()))
    if (!candidate1.isBefore(periodStart) && !candidate1.isAfter(periodEnd)) return candidate1
    if (endYm != startYm) {
        val candidate2 = endYm.atDay(dayOfMonth.coerceIn(1, endYm.lengthOfMonth()))
        if (!candidate2.isBefore(periodStart) && !candidate2.isAfter(periodEnd)) return candidate2
    }
    return periodStart
}

@Composable
private fun BackupReminderBanner(
    onBackupClick: () -> Unit,
    onDismiss: () -> Unit
) {
    ForestCard(contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CloudUpload,
                contentDescription = null,
                tint = ForestColors.Amber,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Paskutinė atsarginė kopija daryta prieš 30+ d.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = ForestColors.TextPrimary
                )
            }
            TextButton(
                onClick = onBackupClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Padaryti kopiją",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = ForestColors.Mint
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Uždaryti priminimą",
                    tint = ForestColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyTimelineCard(isSearching: Boolean) {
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
